package eu.kanade.tachiyomi.ui.reader.novel.tts

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.graphics.BitmapFactory
import android.os.Binder
import android.os.IBinder
import android.support.v4.media.MediaMetadataCompat
import android.support.v4.media.session.MediaSessionCompat
import android.support.v4.media.session.PlaybackStateCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.media.session.MediaButtonReceiver.handleIntent
import com.tadami.aurora.R
import eu.kanade.presentation.reader.novel.NovelReaderTtsChapterHandoffPolicy
import eu.kanade.tachiyomi.data.notification.Notifications
import eu.kanade.tachiyomi.util.system.notificationBuilder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import logcat.LogPriority
import logcat.logcat
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.i18n.MR

enum class NovelTtsTransportAction {
    PREVIOUS,
    PLAY,
    PAUSE,
    NEXT,
    STOP,
}

data class NovelTtsForegroundNotificationState(
    val title: String,
    val text: String,
    val isPlaying: Boolean,
)

class NovelTtsPlaybackServiceRuntime(
    private val controller: NovelTtsPlaybackController,
    private val audioFocusManager: NovelTtsAudioFocusController,
) {
    fun playbackState() = controller.state

    fun notificationState(): NovelTtsForegroundNotificationState {
        val currentState = controller.state.value
        val session = currentState.session
        return NovelTtsForegroundNotificationState(
            title = session?.model?.chapterTitle?.takeIf { it.isNotBlank() }.orEmpty(),
            text = session?.utterance?.text.orEmpty(),
            isPlaying = currentState.playbackState == NovelTtsPlaybackState.PLAYING,
        )
    }

    fun transportActions(): List<NovelTtsTransportAction> {
        val playbackState = controller.state.value.playbackState
        val playPauseAction = when (playbackState) {
            NovelTtsPlaybackState.PLAYING -> NovelTtsTransportAction.PAUSE
            else -> NovelTtsTransportAction.PLAY
        }
        return listOf(
            NovelTtsTransportAction.PREVIOUS,
            playPauseAction,
            NovelTtsTransportAction.NEXT,
            NovelTtsTransportAction.STOP,
        )
    }

    suspend fun requestPlaybackStart(): Boolean {
        val granted = audioFocusManager.requestPlaybackFocus()
        if (granted) {
            controller.resume()
        }
        return granted
    }

    suspend fun handleTransportAction(action: NovelTtsTransportAction) {
        when (action) {
            NovelTtsTransportAction.PREVIOUS -> {
                // Skip restarts speech even from a paused state, so it must hold focus first.
                if (audioFocusManager.requestPlaybackFocus()) controller.skipPrevious()
            }
            NovelTtsTransportAction.PLAY -> requestPlaybackStart()
            NovelTtsTransportAction.PAUSE -> controller.pause()
            NovelTtsTransportAction.NEXT -> {
                if (audioFocusManager.requestPlaybackFocus()) controller.skipNext()
            }
            NovelTtsTransportAction.STOP -> {
                audioFocusManager.abandonPlaybackFocus()
                controller.stop()
            }
        }
    }
}

internal fun isActiveTtsPlaybackState(state: NovelTtsPlaybackState?): Boolean =
    state == NovelTtsPlaybackState.PLAYING || state == NovelTtsPlaybackState.PAUSED

class NovelTtsPlaybackService : Service() {
    companion object {
        private const val MAX_COMPACT_ACTIONS = 3
        internal const val PENDING_BIND_WATCHDOG_MS = 3_000L
        private const val ACTION_PREVIOUS = "eu.kanade.tachiyomi.ui.reader.novel.tts.action.PREVIOUS"
        private const val ACTION_PLAY = "eu.kanade.tachiyomi.ui.reader.novel.tts.action.PLAY"
        private const val ACTION_PAUSE = "eu.kanade.tachiyomi.ui.reader.novel.tts.action.PAUSE"
        private const val ACTION_NEXT = "eu.kanade.tachiyomi.ui.reader.novel.tts.action.NEXT"
        private const val ACTION_STOP = "eu.kanade.tachiyomi.ui.reader.novel.tts.action.STOP"
    }

    private val binder = LocalBinder()
    private val serviceJob = SupervisorJob()
    private val serviceScope = CoroutineScope(serviceJob + Dispatchers.Main.immediate)
    private var runtime: NovelTtsPlaybackServiceRuntime? = null
    private var stateCollectionJob: Job? = null
    private var pendingBindWatchdogJob: Job? = null
    private var isForegroundActive: Boolean = false
    private lateinit var mediaSession: MediaSessionCompat

    override fun onCreate() {
        super.onCreate()
        mediaSession = MediaSessionCompat(this, "NovelTtsPlaybackService").apply {
            setCallback(
                object : MediaSessionCompat.Callback() {
                    override fun onPlay() {
                        dispatchTransportAction(NovelTtsTransportAction.PLAY)
                    }

                    override fun onPause() {
                        dispatchTransportAction(NovelTtsTransportAction.PAUSE)
                    }

                    override fun onSkipToPrevious() {
                        dispatchTransportAction(NovelTtsTransportAction.PREVIOUS)
                    }

                    override fun onSkipToNext() {
                        dispatchTransportAction(NovelTtsTransportAction.NEXT)
                    }

                    override fun onStop() {
                        dispatchTransportAction(NovelTtsTransportAction.STOP)
                    }
                },
            )
            isActive = true
        }
    }

    override fun onBind(intent: Intent?): IBinder = binder

    override fun onUnbind(intent: Intent?): Boolean {
        val currentState = runtime?.playbackState()?.value?.playbackState
        if (!isActiveTtsPlaybackState(currentState)) {
            stateCollectionJob?.cancel()
            stateCollectionJob = null
            runtime = null
            stopForegroundPlayback()
        }
        return super.onUnbind(intent)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        handleIntent(mediaSession, intent)
        val action = resolveTransportAction(intent?.action)
        if (action == NovelTtsTransportAction.STOP) {
            // Swipe-to-dismiss (deleteIntent) or Stop button may deliver ACTION_STOP even after
            // TTS is already idle or unbound; never re-enter startForeground or re-post a
            // notification on STOP.
            dispatchTransportAction(NovelTtsTransportAction.STOP)
            return START_NOT_STICKY
        }
        action?.let(::dispatchTransportAction)
        val currentState = runtime?.playbackState()?.value?.playbackState
        val isActivePlayback = isActiveTtsPlaybackState(currentState) ||
            (action == NovelTtsTransportAction.PLAY && runtime != null)
        if (isActivePlayback) {
            pendingBindWatchdogJob?.cancel()
            pendingBindWatchdogJob = null
            mediaSession.isActive = true
            enterForegroundOrNotify(buildNotification())
        } else if (action == null && runtime == null) {
            // startForegroundService can arrive before async bindService delivers bindRuntime().
            // Enter foreground to satisfy API 26+ and wait briefly for the runtime to attach
            // instead of tearing down immediately.
            enterForegroundOrNotify(buildNotification())
            schedulePendingBindWatchdog()
        } else {
            if (action == null) {
                enterForegroundOrNotify(buildNotification())
            }
            stopForegroundPlayback()
        }
        return START_NOT_STICKY
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        stateCollectionJob?.cancel()
        stateCollectionJob = null
        runtime = null
        stopForegroundPlayback()
        super.onTaskRemoved(rootIntent)
    }

    fun bindRuntime(runtime: NovelTtsPlaybackServiceRuntime) {
        this.runtime = runtime
        pendingBindWatchdogJob?.cancel()
        pendingBindWatchdogJob = null
        stateCollectionJob?.cancel()
        stateCollectionJob = serviceScope.launch {
            runtime.playbackState().collectLatest { state ->
                if (isActiveTtsPlaybackState(state.playbackState)) {
                    pendingBindWatchdogJob?.cancel()
                    pendingBindWatchdogJob = null
                    mediaSession.isActive = true
                    updateMediaSessionState()
                    val notification = buildNotification()
                    if (!isForegroundActive) {
                        enterForegroundOrNotify(notification)
                    } else {
                        NotificationManagerCompat.from(this@NovelTtsPlaybackService)
                            .notify(Notifications.ID_NOVEL_TTS_PLAYBACK, notification)
                    }
                } else if (NovelReaderTtsChapterHandoffPolicy.hasAnyPendingRestore()) {
                    // During a fallback navigator.replace the incoming ScreenModel binds before
                    // restoreTtsAfterChapterHandoff finishes; keep the notification briefly alive.
                    schedulePendingBindWatchdog()
                } else {
                    stopForegroundPlayback()
                }
            }
        }
    }

    override fun onDestroy() {
        pendingBindWatchdogJob?.cancel()
        pendingBindWatchdogJob = null
        isForegroundActive = false
        stateCollectionJob?.cancel()
        stateCollectionJob = null
        runtime = null
        clearMediaSessionAndNotification()
        mediaSession.release()
        serviceJob.cancel()
        super.onDestroy()
    }

    private fun dispatchTransportAction(action: NovelTtsTransportAction) {
        serviceScope.launch {
            runtime?.handleTransportAction(action)
            if (action == NovelTtsTransportAction.STOP) {
                stopForegroundPlayback()
                return@launch
            }
            val currentState = runtime?.playbackState()?.value?.playbackState
            if (
                currentState == NovelTtsPlaybackState.PLAYING ||
                currentState == NovelTtsPlaybackState.PAUSED
            ) {
                mediaSession.isActive = true
                updateMediaSessionState()
                NotificationManagerCompat.from(this@NovelTtsPlaybackService)
                    .notify(Notifications.ID_NOVEL_TTS_PLAYBACK, buildNotification())
            } else {
                stopForegroundPlayback()
            }
        }
    }

    private fun resolveTransportAction(action: String?): NovelTtsTransportAction? {
        return when (action) {
            ACTION_PREVIOUS -> NovelTtsTransportAction.PREVIOUS
            ACTION_PLAY -> NovelTtsTransportAction.PLAY
            ACTION_PAUSE -> NovelTtsTransportAction.PAUSE
            ACTION_NEXT -> NovelTtsTransportAction.NEXT
            ACTION_STOP -> NovelTtsTransportAction.STOP
            else -> null
        }
    }

    private fun updateMediaSessionState() {
        val notificationState = runtime?.notificationState()
            ?: NovelTtsForegroundNotificationState(title = "", text = "", isPlaying = false)
        val playbackState = PlaybackStateCompat.Builder()
            .setActions(
                PlaybackStateCompat.ACTION_PLAY or
                    PlaybackStateCompat.ACTION_PAUSE or
                    PlaybackStateCompat.ACTION_SKIP_TO_PREVIOUS or
                    PlaybackStateCompat.ACTION_SKIP_TO_NEXT or
                    PlaybackStateCompat.ACTION_STOP,
            )
            .setState(
                if (notificationState.isPlaying) {
                    PlaybackStateCompat.STATE_PLAYING
                } else {
                    PlaybackStateCompat.STATE_PAUSED
                },
                PlaybackStateCompat.PLAYBACK_POSITION_UNKNOWN,
                1f,
            )
            .build()
        mediaSession.setMetadata(
            MediaMetadataCompat.Builder()
                .putString(MediaMetadataCompat.METADATA_KEY_TITLE, notificationState.title.ifBlank(::defaultTitle))
                .putString(MediaMetadataCompat.METADATA_KEY_ARTIST, notificationState.text)
                .build(),
        )
        mediaSession.setPlaybackState(playbackState)
    }

    private fun defaultTitle(): String = stringResource(MR.strings.novel_tts_notification_title)

    private fun buildNotification() = notificationBuilder(Notifications.CHANNEL_COMMON) {
        val notificationState = runtime?.notificationState()
            ?: NovelTtsForegroundNotificationState(
                title = "",
                text = "",
                isPlaying = false,
            )
        val transportActions = runtime?.transportActions().orEmpty()
        transportActions.forEach { action ->
            addAction(buildNotificationAction(action))
        }
        setSmallIcon(R.drawable.ic_play_arrow_24dp)
        setLargeIcon(BitmapFactory.decodeResource(resources, R.mipmap.ic_launcher))
        setContentTitle(notificationState.title.ifBlank(::defaultTitle))
        setContentText(notificationState.text)
        setOngoing(notificationState.isPlaying)
        setOnlyAlertOnce(true)
        setCategory(NotificationCompat.CATEGORY_TRANSPORT)
        setStyle(
            androidx.media.app.NotificationCompat.MediaStyle()
                .setMediaSession(mediaSession.sessionToken)
                .setShowCancelButton(true)
                .setCancelButtonIntent(createServicePendingIntent(ACTION_STOP))
                .setShowActionsInCompactView(*transportActions.indices.take(MAX_COMPACT_ACTIONS).toIntArray()),
        )
        setDeleteIntent(createServicePendingIntent(ACTION_STOP))
    }.build()

    private fun buildNotificationAction(action: NovelTtsTransportAction): NotificationCompat.Action {
        return NotificationCompat.Action(
            resolveNotificationActionIcon(action),
            resolveNotificationActionTitle(action),
            createServicePendingIntent(resolveNotificationActionIntent(action)),
        )
    }

    private fun resolveNotificationActionIcon(action: NovelTtsTransportAction): Int {
        return when (action) {
            NovelTtsTransportAction.PREVIOUS -> R.drawable.ic_skip_previous_24dp
            NovelTtsTransportAction.PLAY -> R.drawable.ic_play_arrow_24dp
            NovelTtsTransportAction.PAUSE -> R.drawable.ic_pause_24dp
            NovelTtsTransportAction.NEXT -> R.drawable.ic_skip_next_24dp
            NovelTtsTransportAction.STOP -> R.drawable.ic_close_24dp
        }
    }

    private fun resolveNotificationActionTitle(action: NovelTtsTransportAction): String {
        return when (action) {
            NovelTtsTransportAction.PREVIOUS -> stringResource(MR.strings.novel_tts_action_previous)
            NovelTtsTransportAction.PLAY -> stringResource(MR.strings.novel_tts_action_play)
            NovelTtsTransportAction.PAUSE -> stringResource(MR.strings.novel_tts_action_pause)
            NovelTtsTransportAction.NEXT -> stringResource(MR.strings.novel_tts_action_next)
            NovelTtsTransportAction.STOP -> stringResource(MR.strings.novel_tts_action_stop)
        }
    }

    private fun resolveNotificationActionIntent(action: NovelTtsTransportAction): String {
        return when (action) {
            NovelTtsTransportAction.PREVIOUS -> ACTION_PREVIOUS
            NovelTtsTransportAction.PLAY -> ACTION_PLAY
            NovelTtsTransportAction.PAUSE -> ACTION_PAUSE
            NovelTtsTransportAction.NEXT -> ACTION_NEXT
            NovelTtsTransportAction.STOP -> ACTION_STOP
        }
    }

    private fun createServicePendingIntent(action: String): PendingIntent {
        val intent = Intent(this, NovelTtsPlaybackService::class.java).setAction(action)
        return PendingIntent.getService(
            this,
            action.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun clearMediaSessionAndNotification() {
        mediaSession.setPlaybackState(
            PlaybackStateCompat.Builder()
                .setState(
                    PlaybackStateCompat.STATE_STOPPED,
                    PlaybackStateCompat.PLAYBACK_POSITION_UNKNOWN,
                    0f,
                )
                .build(),
        )
        mediaSession.isActive = false
        NotificationManagerCompat.from(this).cancel(Notifications.ID_NOVEL_TTS_PLAYBACK)
    }

    private fun enterForegroundOrNotify(notification: Notification) {
        runCatching { startForeground(Notifications.ID_NOVEL_TTS_PLAYBACK, notification) }
            .onSuccess { isForegroundActive = true }
            .onFailure { error ->
                logcat(LogPriority.WARN) { "Failed to start TTS foreground notification: $error" }
                NotificationManagerCompat.from(this)
                    .notify(Notifications.ID_NOVEL_TTS_PLAYBACK, notification)
            }
    }

    private fun schedulePendingBindWatchdog() {
        pendingBindWatchdogJob?.cancel()
        pendingBindWatchdogJob = serviceScope.launch {
            delay(PENDING_BIND_WATCHDOG_MS)
            val state = runtime?.playbackState()?.value?.playbackState
            if (!isActiveTtsPlaybackState(state)) {
                stopForegroundPlayback()
            }
        }
    }

    private fun stopForegroundPlayback() {
        pendingBindWatchdogJob?.cancel()
        pendingBindWatchdogJob = null
        isForegroundActive = false
        clearMediaSessionAndNotification()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    inner class LocalBinder : Binder() {
        fun service(): NovelTtsPlaybackService = this@NovelTtsPlaybackService
    }
}
