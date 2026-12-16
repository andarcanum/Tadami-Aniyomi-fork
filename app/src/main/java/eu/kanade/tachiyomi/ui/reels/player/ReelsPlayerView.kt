package eu.kanade.tachiyomi.ui.reels.player

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.os.Process
import android.os.SystemClock
import android.view.PixelCopy
import android.view.Surface
import android.view.TextureView
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.common.TrackSelectionParameters
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.text.Cue
import androidx.media3.common.text.CueGroup
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.cache.Cache
import androidx.media3.datasource.cache.CacheDataSink
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.ContentMetadata
import androidx.media3.datasource.cache.ContentMetadataMutations
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.SeekParameters
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.LoadEventInfo
import androidx.media3.exoplayer.source.MediaLoadData
import androidx.media3.extractor.DefaultExtractorsFactory
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import coil3.request.transformations
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.tachiyomi.network.NetworkHelper
import eu.kanade.tachiyomi.ui.reels.ReelsHlsDownloader
import eu.kanade.tachiyomi.ui.reels.components.ReelsSubtitleOverlay
import eu.kanade.tachiyomi.ui.reels.components.computeScrubThumbnailSize
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import logcat.LogPriority
import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.OkHttpClient
import tachiyomi.core.common.util.system.logcat
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Vertical-feed video player backed by a pooled [ExoPlayer] and [ReelsDynamicLoadControl].
 *
 * - [isActive]: the settled page. The player renders video, unlocks the 50 s buffer ceiling, and
 *   follows [isPlaying] gated by foreground lifecycle / PiP.
 * - [isPreload]: an adjacent (next) page. A pooled player + pre-attached [TextureView] prepare
 *   with `playWhenReady = false` and a 15 s preload buffer cap so frame-0 is already decoded on
 *   the surface the moment the user starts swiping.
 *
 * Switching [videoUrl] / [mediaIdentity] (quality toggle or expired-URL refresh) swaps the
 * [MediaSource] in-place on the live player with `seekTo(currentPos)` — zero decoder teardown and
 * zero poster flash.
 */
@OptIn(UnstableApi::class)
@Composable
fun ReelsPlayerView(
    videoUrl: String,
    posterUrl: String,
    isActive: Boolean,
    isPreload: Boolean,
    isMuted: Boolean,
    isPlaying: Boolean,
    isAutoAdvance: Boolean,
    isCropMode: Boolean,
    // Contract v25 media descriptor: true/false is the source's authoritative media kind;
    // null keeps the legacy URL-extension inference below.
    isStill: Boolean? = null,
    // The page knows no stream can arrive (blank URL without a usable resolver): keep the
    // poster but drop the loading spinner that would otherwise spin forever.
    isMediaUnplayable: Boolean = false,
    seekToFraction: Float? = null,
    seekRequest: ReelsSeekRequest? = null,
    seekToPositionMs: Long? = null,
    onSeekPositionConsumed: () -> Unit = {},
    isScrubbing: Boolean = false,
    onScrubFrameCaptured: ((fraction: Float, bitmap: ImageBitmap) -> Unit)? = null,
    onRenderedFirstFrame: () -> Unit = {},
    onProgressUpdate: (Float) -> Unit,
    onBufferUpdate: (Float) -> Unit = {},
    onVideoCompleted: () -> Unit,
    // Increment to re-prepare the current media from 0 after a playback error (retry action).
    retrySignal: Int = 0,
    // The last feed page loops instead of ending (auto-advance has nowhere to go).
    isLastPage: Boolean = false,
    // Stable progressive-stream cache key (sourceId:videoId:quality) so re-watches hit the
    // disk cache even after signed CDN URLs rotate.
    cacheKey: String? = null,
    // Contract v29: identity of the clip (dwell/visit) and of the actual media bytes. A
    // quality switch must replace the player source even when the URL string is unchanged;
    // the clip identity keeps dwell/visit scoped to the item, not the rendition.
    clipIdentity: String? = null,
    mediaIdentity: String? = null,
    // TalkBack description of the playing video (title/author from the item).
    videoDescription: String? = null,
    // Feed metadata duration in seconds, used as fallback when ExoPlayer reports C.TIME_UNSET.
    knownDurationSec: Float = 0f,
    onDurationKnown: (Float) -> Unit = {},
    // Fired from onVideoSizeChanged once real dimensions are known: true for
    // landscape reels (the only ones offered the landscape-fullscreen affordance).
    onVideoLandscapeKnown: (Boolean) -> Unit = {},
    // Measured frame dimensions for the PiP window shape (audit C03); zero-sized/unknown
    // frames never fire.
    onVideoSizeKnown: (Int, Int) -> Unit = { _, _ -> },
    onPlaybackError: (String) -> Unit = {},
    onBufferingChanged: (Boolean) -> Unit = {},
    // Actual Player.isPlaying changes of this player (buffering, audio-focus loss, lifecycle
    // pause, end): the feed needs the REAL playback state, not only the play intent.
    onPlaybackRunningChanged: (Boolean) -> Unit = {},
    // Smart self-recovery hooks: silent URL re-signing on 401/403/410 and SD/H.264 fallback on
    // hardware decoder errors. Return true when recovery was initiated (suppresses error toast).
    onRefreshExpiredUrl: (() -> Boolean)? = null,
    onCodecFallback: (() -> Boolean)? = null,
    isInPictureInPicture: Boolean = false,
    isMeteredNetwork: Boolean = false,
    playbackSpeed: Float = 1f,
    zoomScale: Float = 1f,
    zoomOffsetX: Float = 0f,
    zoomOffsetY: Float = 0f,
    zoomScaleProvider: (() -> Float)? = null,
    zoomOffsetXProvider: (() -> Float)? = null,
    zoomOffsetYProvider: (() -> Float)? = null,
    headers: Map<String, String> = emptyMap(),
    playbackHeadersProvider: (() -> Map<String, String>)? = null,
    // Item page URL (e.g. https://fikfap.com/post/123): origin used as the Referer fallback
    // when the feed source exposes no headers of its own.
    webUrl: String? = null,
    isLandscape: Boolean = false,
    preferredAudioLanguage: String = SourcePreferences.REELS_TRACK_AUTO,
    preferredSubtitleMode: String = SourcePreferences.REELS_TRACK_AUTO,
    trackSelectionCommand: ReelsTrackSelectionCommand? = null,
    onTrackCommandConsumed: (Long) -> Unit = {},
    onTracksChanged: (ReelsTracksSnapshot) -> Unit = {},
    subtitleBottomPadding: Dp = 24.dp,
    subtitleEndPadding: Dp = 16.dp,
    modifier: Modifier = Modifier,
) {
    // Per-clip recovery and resume state MUST live above the blank-URL spinner return so
    // transient URL clearing during codec fallback or quality switches keeps position & flags.
    val recoveryScopeKey = clipIdentity ?: videoUrl.takeIf { it.isNotBlank() } ?: ""
    var expiredUrlRefreshAttempted by remember(recoveryScopeKey) { mutableStateOf(false) }
    var codecFallbackAttempted by remember(recoveryScopeKey) { mutableStateOf(false) }
    var lastSafePositionMs by remember(recoveryScopeKey) { mutableLongStateOf(0L) }
    var isFirstFrameRendered by remember(recoveryScopeKey) { mutableStateOf(false) }
    var firstFrameReportedForActive by remember(recoveryScopeKey) { mutableStateOf(false) }
    val dwellClock = remember(recoveryScopeKey) { ReelsWatchClock() }
    var endHold by remember(recoveryScopeKey) { mutableStateOf<ReelsEndHold?>(null) }
    var videoWidth by remember(recoveryScopeKey) { mutableIntStateOf(0) }
    var videoHeight by remember(recoveryScopeKey) { mutableIntStateOf(0) }
    var videoPixelRatio by remember(recoveryScopeKey) { mutableFloatStateOf(1f) }
    var restorePositionMs by remember(recoveryScopeKey) { mutableLongStateOf(0L) }
    val seekScopeKey = clipIdentity?.substringAfterLast(':') ?: recoveryScopeKey
    var pendingSeekFraction by remember(seekScopeKey) { mutableFloatStateOf(-1f) }
    var pendingSeekPositionMs by remember(seekScopeKey) { mutableLongStateOf(-1L) }

    // Lazy signing (balbums v6+): a blank url means the stream is signed just-in-time by the
    // page; show the poster layer with a spinner until the resolved url arrives instead of
    // building a player around an empty MediaItem (which would surface a playback error).
    if (videoUrl.isBlank()) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(Color.Black),
            contentAlignment = androidx.compose.ui.Alignment.Center,
        ) {
            AsyncImage(
                model = posterUrl,
                contentDescription = null,
                contentScale = if (isCropMode) ContentScale.Crop else ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
            )
            if (!isMediaUnplayable) {
                androidx.compose.material3.CircularProgressIndicator(
                    color = Color.White,
                )
            }
        }
        return
    }
    val context = LocalContext.current
    // Live state snapshots: Player.Listener and surface callbacks are attached once per pooled
    // player instance and MUST read current composition values, never stale preload-time captures.
    val currentIsActive by rememberUpdatedState(isActive)
    val currentIsPreload by rememberUpdatedState(isPreload)
    val currentIsPlaying by rememberUpdatedState(isPlaying)
    val currentIsMuted by rememberUpdatedState(isMuted)
    val currentIsAutoAdvance by rememberUpdatedState(isAutoAdvance)
    val currentIsLastPage by rememberUpdatedState(isLastPage)
    val currentCropMode by rememberUpdatedState(isCropMode)
    val currentZoomScale by rememberUpdatedState(zoomScale)
    val currentZoomOffsetX by rememberUpdatedState(zoomOffsetX)
    val currentZoomOffsetY by rememberUpdatedState(zoomOffsetY)
    val currentZoomScaleProvider by rememberUpdatedState(zoomScaleProvider)
    val currentZoomOffsetXProvider by rememberUpdatedState(zoomOffsetXProvider)
    val currentZoomOffsetYProvider by rememberUpdatedState(zoomOffsetYProvider)
    val currentPlaybackSpeed by rememberUpdatedState(playbackSpeed)
    val currentPlaybackHeadersProvider by rememberUpdatedState(playbackHeadersProvider)
    val currentInPip by rememberUpdatedState(isInPictureInPicture)
    val currentIsMeteredNetwork by rememberUpdatedState(isMeteredNetwork)
    val currentVideoUrl by rememberUpdatedState(videoUrl)
    val currentPreferredAudio by rememberUpdatedState(preferredAudioLanguage)
    val currentPreferredSub by rememberUpdatedState(preferredSubtitleMode)
    val currentOnTrackCommandConsumed by rememberUpdatedState(onTrackCommandConsumed)
    val currentOnTracksChanged by rememberUpdatedState(onTracksChanged)
    val currentOnSeekPositionConsumed by rememberUpdatedState(onSeekPositionConsumed)
    val currentOnRenderedFirstFrame by rememberUpdatedState(onRenderedFirstFrame)
    val currentOnProgressUpdate by rememberUpdatedState(onProgressUpdate)
    val currentOnBufferUpdate by rememberUpdatedState(onBufferUpdate)
    val currentOnVideoCompleted by rememberUpdatedState(onVideoCompleted)
    val currentKnownDurationSec by rememberUpdatedState(knownDurationSec)
    val currentOnDurationKnown by rememberUpdatedState(onDurationKnown)
    val currentOnVideoLandscapeKnown by rememberUpdatedState(onVideoLandscapeKnown)
    val currentOnVideoSizeKnown by rememberUpdatedState(onVideoSizeKnown)
    val currentOnPlaybackError by rememberUpdatedState(onPlaybackError)
    val currentOnBufferingChanged by rememberUpdatedState(onBufferingChanged)
    val currentOnPlaybackRunningChanged by rememberUpdatedState(onPlaybackRunningChanged)
    val currentOnRefreshExpiredUrl by rememberUpdatedState(onRefreshExpiredUrl)
    val currentOnCodecFallback by rememberUpdatedState(onCodecFallback)
    val currentIsScrubbing by rememberUpdatedState(isScrubbing)
    val currentOnScrubFrameCaptured by rememberUpdatedState(onScrubFrameCaptured)
    var lastScrubCaptureAtMs by remember { mutableLongStateOf(0L) }
    var lastRequestedScrubFraction by remember { mutableFloatStateOf(0f) }
    val pixelCopyInFlight = remember { AtomicBoolean(false) }

    val lifecycleOwner = LocalLifecycleOwner.current
    var isLifecycleStarted by remember(lifecycleOwner) {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
    }
    val currentLifecycleStarted by rememberUpdatedState(isLifecycleStarted)
    var pooledPlayer by remember { mutableStateOf<PooledReelsPlayer?>(null) }
    var attachedListener by remember { mutableStateOf<Player.Listener?>(null) }
    var attachedAnalyticsListener by remember { mutableStateOf<AnalyticsListener?>(null) }
    // Keep failure/recovery delegates unkeyed so long-lived pooled listeners never write to orphaned states on URL change.
    var lastFailedLoadKeys by remember { mutableStateOf<Set<String>>(emptySet()) }
    var manifestEvictionRetried by remember { mutableStateOf(false) }
    var pendingManifestEvictRetry by remember { mutableStateOf<List<String>?>(null) }
    var hasManualAudioOverrideForMedia by remember { mutableStateOf(false) }
    var hasManualTextOverrideForMedia by remember { mutableStateOf(false) }
    var activeCues by remember { mutableStateOf<List<Cue>>(emptyList()) }
    LaunchedEffect(recoveryScopeKey) {
        activeCues = emptyList()
    }
    val player: ExoPlayer? = pooledPlayer?.player

    // P01: a real background stop clears the play intent even while BUFFERING, where
    // Player.isPlaying is false but playWhenReady is still true. PiP is the one stop state
    // that keeps playing; ON_START restores the current page's intent from live values.
    // P04: registered for stills too — their dwell must freeze in the background exactly
    // like a video's playback.
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            isLifecycleStarted = event.targetState.isAtLeast(Lifecycle.State.STARTED)
            when (event) {
                Lifecycle.Event.ON_STOP -> {
                    val inPip = currentInPip || (context as? Activity)?.isInPictureInPictureMode == true
                    if (reelsShouldPauseOnStop(inPictureInPicture = inPip)) {
                        dwellClock.stop(SystemClock.elapsedRealtime())
                        pooledPlayer?.loadControl?.isBackgrounded = true
                        pooledPlayer?.player?.let { p ->
                            val pos = p.currentPosition
                            val effDur = resolveReelDurationMs(p.duration, currentKnownDurationSec)
                            if (shouldResetReelRestorePosition(p.playbackState, endHold != null, pos, effDur)) {
                                restorePositionMs = 0L
                                lastSafePositionMs = 0L
                            } else if (pos > 0L) {
                                lastSafePositionMs = pos
                                restorePositionMs = pos
                            }
                            p.pause()
                            p.stop()
                        }
                    }
                }
                Lifecycle.Event.ON_START -> {
                    pooledPlayer?.loadControl?.isBackgrounded = false
                    pooledPlayer?.player?.let { p ->
                        if (p.playbackState == Player.STATE_IDLE && p.mediaItemCount > 0) {
                            val resumeTargetMs = when {
                                restorePositionMs > 0L -> restorePositionMs
                                lastSafePositionMs > 0L -> lastSafePositionMs
                                else -> 0L
                            }
                            if (resumeTargetMs > 0L) {
                                p.seekTo(resumeTargetMs)
                            }
                            p.prepare()
                        }
                        p.playWhenReady = reelsShouldRunPlayback(
                            isActive = currentIsActive,
                            isPlaying = currentIsPlaying,
                            lifecycleStarted = true,
                        )
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Photo reels (mixed albums): ExoPlayer cannot decode stills — render the image and
    // drive the minimum-dwell progress/advance ourselves (device fix for photo albums).
    // v25: a declared STILL kind covers opaque/extensionless photo URLs.
    if (isStill ?: isReelImageUrl(videoUrl)) {
        val photoClock = remember(videoUrl) { ReelsWatchClock() }
        var photoCompleted by remember(videoUrl) { mutableStateOf(false) }
        var photoReady by remember(videoUrl) { mutableStateOf(false) }
        LaunchedEffect(videoUrl) {
            if (!photoReady) {
                delay(STILL_READY_GRACE_MS)
                photoReady = true
            }
        }
        val photoEligible = reelsStillDwellEligible(
            isActive = isActive,
            isPlaying = isPlaying,
            lifecycleStarted = isLifecycleStarted || isInPictureInPicture,
            completed = photoCompleted,
            mediaReady = photoReady,
        )
        Box(
            modifier = modifier
                .fillMaxSize()
                .clipToBounds()
                .background(Color.Black),
            contentAlignment = androidx.compose.ui.Alignment.Center,
        ) {
            val stillScale = if (isCropMode) ContentScale.Crop else ContentScale.Fit
            val stillZoomMod = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val resolvedScale = currentZoomScaleProvider?.invoke() ?: currentZoomScale
                    scaleX = resolvedScale
                    scaleY = resolvedScale
                    translationX = currentZoomOffsetXProvider?.invoke() ?: currentZoomOffsetX
                    translationY = currentZoomOffsetYProvider?.invoke() ?: currentZoomOffsetY
                    clip = true
                }
            if (posterUrl.isNotBlank()) {
                AsyncImage(
                    model = posterUrl,
                    contentDescription = null,
                    contentScale = stillScale,
                    modifier = stillZoomMod,
                )
            }
            AsyncImage(
                model = videoUrl,
                contentDescription = videoDescription,
                contentScale = stillScale,
                modifier = stillZoomMod,
                onSuccess = { photoReady = true },
                onError = { photoReady = true },
            )
        }
        LaunchedEffect(photoEligible) {
            val now = SystemClock.elapsedRealtime()
            if (!photoEligible) {
                photoClock.stop(now)
                currentOnPlaybackRunningChanged(false)
                currentOnBufferingChanged(false)
                return@LaunchedEffect
            }
            currentOnBufferingChanged(false)
            currentOnPlaybackRunningChanged(true)
            currentOnRenderedFirstFrame()
            photoClock.start(now)
            while (true) {
                val dwellMs = photoClock.elapsedMs(SystemClock.elapsedRealtime())
                currentOnProgressUpdate((dwellMs.toFloat() / REELS_MIN_DWELL_MS).coerceIn(0f, 1f))
                if (dwellMs >= REELS_MIN_DWELL_MS) break
                delay(STILL_PROGRESS_POLL_MS)
            }
            photoClock.stop(SystemClock.elapsedRealtime())
            currentOnProgressUpdate(1f)
            photoCompleted = true
        }
        LaunchedEffect(photoCompleted, isActive, isLifecycleStarted, isAutoAdvance, isLastPage) {
            if (photoCompleted && isActive && isLifecycleStarted && isAutoAdvance && !isLastPage) {
                currentOnVideoCompleted()
            }
        }
        LaunchedEffect(isActive) {
            if (!isActive) {
                photoCompleted = false
                photoClock.reset()
            }
        }
        return
    }

    val networkClient = ReelsPlayerPool.sharedNetworkClient
    val blurTransformation = remember { ReelsBlurTransformation() }

    // Per-clip retry budgets; unkeyed so pooled listeners always target live delegates (reset explicitly on URL change).
    var autoRetry429Count by remember { mutableIntStateOf(0) }
    var pending429Retry by remember { mutableIntStateOf(0) }
    var autoRetryIoCount by remember { mutableIntStateOf(0) }
    var pendingIoRetry by remember { mutableIntStateOf(0) }
    var textureViewRef by remember { mutableStateOf<TextureView?>(null) }
    var currentSurface by remember { mutableStateOf<Surface?>(null) }

    var createdForUrl by remember { mutableStateOf<String?>(null) }
    var createdForMediaIdentity by remember { mutableStateOf<String?>(null) }

    fun updateMatrix(
        tv: TextureView?,
        vw: Int,
        vh: Int,
        crop: Boolean,
        viewWOverride: Float? = null,
        viewHOverride: Float? = null,
        pixelRatio: Float = videoPixelRatio,
        userZoom: Float = currentZoomScaleProvider?.invoke() ?: currentZoomScale,
        panX: Float = currentZoomOffsetXProvider?.invoke() ?: currentZoomOffsetX,
        panY: Float = currentZoomOffsetYProvider?.invoke() ?: currentZoomOffsetY,
    ) {
        if (tv == null) return
        val fallbackSize = pooledPlayer?.player?.videoSize
        val resolvedVw = if (vw > 0) vw else (fallbackSize?.width ?: 0)
        val resolvedVh = if (vh > 0) vh else (fallbackSize?.height ?: 0)
        if (resolvedVw <= 0 || resolvedVh <= 0) return
        val resolvedPixelRatio = pixelRatio.takeIf { it.isFinite() && it > 0f }
            ?: fallbackSize?.pixelWidthHeightRatio?.takeIf { it.isFinite() && it > 0f }
            ?: 1f

        val viewW = (viewWOverride?.takeIf { it > 0f } ?: tv.width.toFloat())
        val viewH = (viewHOverride?.takeIf { it > 0f } ?: tv.height.toFloat())
        val (sx, sy) = calculateReelTextureScale(
            vw = resolvedVw,
            vh = resolvedVh,
            viewW = viewW,
            viewH = viewH,
            crop = crop,
            pixelRatio = resolvedPixelRatio,
        ) ?: return

        val safeZoom = ReelsZoom.normalizeScale(userZoom)
        val matrix = Matrix()
        matrix.setScale(sx * safeZoom, sy * safeZoom, viewW / 2f, viewH / 2f)
        if (ReelsZoom.isZoomed(safeZoom)) {
            val (clampedX, clampedY) = ReelsZoom.clampOffset(panX, panY, safeZoom, viewW, viewH)
            matrix.postTranslate(clampedX, clampedY)
        }
        tv.setTransform(matrix)
        tv.invalidate()
        (tv.parent as? android.view.View)?.invalidate()
        tv.postInvalidateOnAnimation()
    }

    fun buildMediaSource(url: String, key: String?) = run {
        // Re-read cheap v30 context at media-source construction, after any JIT resolution,
        // rather than retaining the composition snapshot from before account/UA import.
        val requestHeaders = reelsRequestHeaders(headers, webUrl, currentPlaybackHeadersProvider)
        val loopback = isLoopbackReelUrl(url)
        val dataSourceFactory: DataSource.Factory = if (loopback) {
            // Tag loopback proxy requests with the reel's live role (active vs preload) so
            // Telegram's download coordinator prioritizes the focused stream over +1 preload.
            val appCtx = context.applicationContext
            DataSource.Factory {
                val role = if (currentIsActive) "active" else "preload"
                val httpFactory = OkHttpDataSource.Factory(networkClient)
                    .setDefaultRequestProperties(requestHeaders + ("X-Reels-Role" to role))
                DefaultDataSource.Factory(appCtx, httpFactory).createDataSource()
            }
        } else {
            val upstream = DefaultDataSource.Factory(
                context.applicationContext,
                OkHttpDataSource.Factory(networkClient)
                    .setDefaultRequestProperties(requestHeaders),
            )
            CacheDataSource.Factory()
                .setCache(getReelsVideoCache(context.applicationContext))
                .setUpstreamDataSourceFactory(upstream)
                .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
        }
        val isProgressiveContainer = isProgressiveReelUrl(url)
        val mediaItem = MediaItem.Builder()
            .setUri(url)
            .apply {
                if (key != null && isProgressiveContainer && !loopback) {
                    setCustomCacheKey(key)
                }
            }
            .build()
        val extractorsFactory = DefaultExtractorsFactory()
            .setConstantBitrateSeekingEnabled(true)
        DefaultMediaSourceFactory(dataSourceFactory, extractorsFactory).createMediaSource(mediaItem)
    }

    // Player lifecycle: acquire from pool for active or preloaded pages, return to pool otherwise.
    LaunchedEffect(videoUrl, isActive, isPreload, mediaIdentity) {
        val needed = isActive || isPreload
        if (!needed) {
            dwellClock.stop(SystemClock.elapsedRealtime())
            pooledPlayer?.let { entry ->
                val p = entry.player
                val pos = p.currentPosition
                val effDur = resolveReelDurationMs(p.duration, currentKnownDurationSec)
                if (shouldResetReelRestorePosition(p.playbackState, endHold != null, pos, effDur)) {
                    restorePositionMs = 0L
                    lastSafePositionMs = 0L
                } else if (pos > 0L) {
                    restorePositionMs = pos
                }
                ReelsPlayerPool.release(entry, attachedListener, attachedAnalyticsListener)
            }
            dwellClock.reset()
            pooledPlayer = null
            attachedListener = null
            attachedAnalyticsListener = null
            pendingManifestEvictRetry = null
            manifestEvictionRetried = false
            lastFailedLoadKeys = emptySet()
            hasManualAudioOverrideForMedia = false
            hasManualTextOverrideForMedia = false
            pending429Retry = 0
            pendingIoRetry = 0
            activeCues = emptyList()
            currentOnTracksChanged(ReelsTracksSnapshot())
            createdForUrl = null
            createdForMediaIdentity = null
            isFirstFrameRendered = false
            firstFrameReportedForActive = false
            endHold = null
            return@LaunchedEffect
        }
        if (videoUrl.isBlank()) {
            return@LaunchedEffect
        }

        val existingEntry = pooledPlayer
        if (existingEntry == null) {
            autoRetry429Count = 0
            pending429Retry = 0
            autoRetryIoCount = 0
            pendingIoRetry = 0
            manifestEvictionRetried = false
            pendingManifestEvictRetry = null
            lastFailedLoadKeys = emptySet()
            hasManualAudioOverrideForMedia = false
            hasManualTextOverrideForMedia = false

            val entry = ReelsPlayerPool.acquire(
                context = context,
                isActive = isActive,
                isMuted = currentIsMuted,
            )
            entry.loadControl.isMeteredNetwork = currentIsMeteredNetwork
            entry.loadControl.isBackgrounded = !(currentLifecycleStarted || currentInPip)
            val exoPlayer = entry.player
            val owner = exoPlayer
            val listener = object : Player.Listener {
                private var lastReportedDurationMs = C.TIME_UNSET

                private fun syncDurationAndPendingSeeks() {
                    val playerDurationMs = owner.duration
                    if (playerDurationMs > 0L && playerDurationMs != lastReportedDurationMs) {
                        lastReportedDurationMs = playerDurationMs
                        currentOnDurationKnown(playerDurationMs.toFloat() / 1000f)
                    }
                    if (owner.playbackState != Player.STATE_READY) return
                    val effectiveDurationMs = resolveReelDurationMs(playerDurationMs, currentKnownDurationSec)
                    if (restorePositionMs > 0L) {
                        if (shouldResetReelRestorePosition(
                                Player.STATE_READY,
                                false,
                                restorePositionMs,
                                effectiveDurationMs,
                            )
                        ) {
                            restorePositionMs = 0L
                        } else {
                            val targetPos = if (effectiveDurationMs > 0L) {
                                restorePositionMs.coerceIn(0L, effectiveDurationMs)
                            } else {
                                restorePositionMs
                            }
                            owner.seekTo(targetPos)
                            restorePositionMs = 0L
                        }
                    }
                    if (pendingSeekPositionMs >= 0L && effectiveDurationMs > 0L) {
                        owner.seekTo(pendingSeekPositionMs.coerceIn(0L, effectiveDurationMs))
                        pendingSeekPositionMs = -1L
                        currentOnSeekPositionConsumed()
                    } else if (pendingSeekFraction >= 0f && effectiveDurationMs > 0L) {
                        val targetMs = resolveReelSeekPositionMs(pendingSeekFraction, effectiveDurationMs)
                        pendingSeekFraction = -1f
                        if (kotlin.math.abs(owner.currentPosition - targetMs) > 250L) {
                            owner.seekTo(targetMs)
                        }
                    }
                }

                override fun onTimelineChanged(timeline: Timeline, reason: Int) {
                    if (pooledPlayer?.player !== owner) return
                    syncDurationAndPendingSeeks()
                }

                override fun onPlaybackStateChanged(playbackState: Int) {
                    if (pooledPlayer?.player !== owner) return
                    currentOnBufferingChanged(playbackState == Player.STATE_BUFFERING)
                    when (playbackState) {
                        Player.STATE_READY -> {
                            autoRetry429Count = 0
                            autoRetryIoCount = 0
                            if (owner.currentPosition > 0) {
                                lastSafePositionMs = owner.currentPosition
                            }
                            syncDurationAndPendingSeeks()
                        }
                        Player.STATE_ENDED -> {
                            activeCues = emptyList()
                            val dwellMs = dwellClock.elapsedMs(SystemClock.elapsedRealtime())
                            val hold = reelsEndHold(
                                durationMs = resolveReelDurationMs(owner.duration, currentKnownDurationSec),
                                dwellMs = dwellMs,
                                minDwellMs = REELS_MIN_DWELL_MS,
                            )
                            if (hold == null) {
                                restorePositionMs = 0L
                                lastSafePositionMs = 0L
                                dwellClock.reset()
                                currentOnVideoCompleted()
                            } else {
                                if (hold.loop) owner.repeatMode = Player.REPEAT_MODE_ONE
                                endHold = hold
                            }
                        }
                    }
                }

                override fun onVideoSizeChanged(videoSize: VideoSize) {
                    if (pooledPlayer?.player !== owner) return
                    videoWidth = videoSize.width
                    videoHeight = videoSize.height
                    videoPixelRatio = videoSize.pixelWidthHeightRatio.takeIf { it.isFinite() && it > 0f } ?: 1f
                    updateMatrix(
                        tv = textureViewRef,
                        vw = videoSize.width,
                        vh = videoSize.height,
                        crop = currentCropMode,
                        pixelRatio = videoPixelRatio,
                    )
                    if (videoSize.width > 0 && videoSize.height > 0) {
                        currentOnVideoSizeKnown(videoSize.width, videoSize.height)
                        currentOnVideoLandscapeKnown(videoSize.width > videoSize.height)
                    }
                }

                override fun onRenderedFirstFrame() {
                    if (pooledPlayer?.player !== owner) return
                    isFirstFrameRendered = true
                    if (currentIsActive) {
                        firstFrameReportedForActive = true
                        if (owner.isPlaying) dwellClock.start(SystemClock.elapsedRealtime())
                        currentOnRenderedFirstFrame()
                    } else if (currentIsPreload) {
                        // Hold decoded frame-0 without running an active playback clock during preload.
                        owner.playWhenReady = false
                        owner.pause()
                    }
                }

                override fun onIsPlayingChanged(playing: Boolean) {
                    if (pooledPlayer?.player !== owner) return
                    if (playing && isFirstFrameRendered && currentIsActive) {
                        dwellClock.start(SystemClock.elapsedRealtime())
                        if (owner.currentPosition > 0) {
                            lastSafePositionMs = owner.currentPosition
                        }
                    } else {
                        dwellClock.stop(SystemClock.elapsedRealtime())
                    }
                    currentOnPlaybackRunningChanged(playing)
                }

                override fun onTracksChanged(tracks: Tracks) {
                    if (pooledPlayer?.player !== owner) return
                    currentOnTracksChanged(extractReelsTracksSnapshot(tracks, owner.trackSelectionParameters))
                }

                override fun onTrackSelectionParametersChanged(parameters: TrackSelectionParameters) {
                    if (pooledPlayer?.player !== owner) return
                    if (parameters.disabledTrackTypes.contains(C.TRACK_TYPE_TEXT)) {
                        activeCues = emptyList()
                    }
                    currentOnTracksChanged(extractReelsTracksSnapshot(owner.currentTracks, parameters))
                }

                override fun onCues(cueGroup: CueGroup) {
                    if (pooledPlayer?.player !== owner) return
                    val textDisabled = owner.trackSelectionParameters.disabledTrackTypes.contains(C.TRACK_TYPE_TEXT)
                    activeCues = if (currentIsActive && !currentInPip && !textDisabled) cueGroup.cues else emptyList()
                }

                override fun onPlayerError(error: PlaybackException) {
                    if (pooledPlayer?.player !== owner) return
                    val activeUrl = currentVideoUrl
                    logcat(LogPriority.ERROR) {
                        "Reels player error ${error.errorCodeName} on $activeUrl"
                    }
                    if (isMalformedManifestError(error) && !manifestEvictionRetried) {
                        manifestEvictionRetried = true
                        val targets = (
                            lastFailedLoadKeys +
                                listOfNotNull(activeUrl.takeIf { it.isNotBlank() })
                            ).toList()
                        if (targets.isNotEmpty()) {
                            val pos = owner.currentPosition.coerceAtLeast(0L)
                            if (pos > 0L) restorePositionMs = pos
                            pendingManifestEvictRetry = targets
                            currentOnBufferingChanged(true)
                            return
                        }
                    }
                    val category = classifyPlaybackError(error)
                    if (category == PlaybackErrorCategory.CODEC_ERROR && !codecFallbackAttempted) {
                        val fallback = currentOnCodecFallback
                        if (fallback != null) {
                            codecFallbackAttempted = true
                            val pos = owner.currentPosition.coerceAtLeast(0L)
                            if (pos > 0L) restorePositionMs = pos
                            if (fallback.invoke()) {
                                currentOnBufferingChanged(true)
                                return
                            }
                        }
                    }
                    if (category == PlaybackErrorCategory.EXPIRED_URL && !expiredUrlRefreshAttempted) {
                        val refresher = currentOnRefreshExpiredUrl
                        if (refresher != null) {
                            expiredUrlRefreshAttempted = true
                            val pos = owner.currentPosition.coerceAtLeast(0L)
                            if (pos > 0L) restorePositionMs = pos
                            if (refresher.invoke()) {
                                currentOnBufferingChanged(true)
                                return
                            }
                        }
                    }
                    if (category == PlaybackErrorCategory.RATE_LIMITED &&
                        autoRetry429Count < MAX_PLAYBACK_429_RETRIES
                    ) {
                        autoRetry429Count++
                        pending429Retry = autoRetry429Count
                        currentOnBufferingChanged(true)
                        return
                    }
                    if (category == PlaybackErrorCategory.TRANSIENT_IO ||
                        (category == PlaybackErrorCategory.EXPIRED_URL && isHttp403(error))
                    ) {
                        if (autoRetryIoCount < MAX_PLAYBACK_IO_RETRIES) {
                            autoRetryIoCount++
                            pendingIoRetry = autoRetryIoCount
                            currentOnBufferingChanged(true)
                            return
                        }
                        val currentPos = owner.currentPosition
                        val fallback = calculateIoFallbackPosition(currentPos, lastSafePositionMs)
                        if (fallback != null) {
                            logcat(LogPriority.WARN) {
                                "Reels player IO error exhausted at ${currentPos}ms on $videoUrl; falling back to ${fallback}ms"
                            }
                            autoRetryIoCount = 0
                            pendingIoRetry = 0
                            evictConnectionsAsync(networkClient)
                            owner.seekTo(fallback)
                            owner.prepare()
                            owner.playWhenReady = reelsShouldRunPlayback(
                                isActive = currentIsActive,
                                isPlaying = currentIsPlaying,
                                lifecycleStarted = currentLifecycleStarted || currentInPip,
                            )
                            currentOnBufferingChanged(true)
                            return
                        }
                    }
                    currentOnPlaybackError(error.localizedMessage ?: error.errorCodeName)
                }
            }
            val analyticsListener = object : AnalyticsListener {
                override fun onLoadError(
                    eventTime: AnalyticsListener.EventTime,
                    loadEventInfo: LoadEventInfo,
                    mediaLoadData: MediaLoadData,
                    error: IOException,
                    wasCanceled: Boolean,
                ) {
                    if (pooledPlayer?.player !== owner) return
                    if (mediaLoadData.dataType != C.DATA_TYPE_MANIFEST) return
                    val specKey = loadEventInfo.dataSpec.key?.takeIf { it.isNotBlank() }
                        ?: loadEventInfo.dataSpec.uri.toString().takeIf { it.isNotBlank() }
                    val resolvedUri = loadEventInfo.uri.toString().takeIf { it.isNotBlank() }
                    val additions = listOfNotNull(specKey, resolvedUri)
                    if (additions.isNotEmpty()) {
                        lastFailedLoadKeys = lastFailedLoadKeys + additions
                    }
                }
            }
            exoPlayer.apply {
                repeatMode = if (currentIsAutoAdvance && !currentIsLastPage) {
                    Player.REPEAT_MODE_OFF
                } else {
                    Player.REPEAT_MODE_ONE
                }
                volume = if (currentIsMuted) 0f else 1f
                setAudioAttributes(ReelsPlayerPool.reelsAudioAttributes(), /* handleAudioFocus = */ !currentIsMuted)
                setPlaybackSpeed(currentPlaybackSpeed)
                trackSelectionParameters = entry.defaultTrackParameters
                applyReelsAudioPreference(this, currentPreferredAudio, clearOverrides = true)
                applyReelsTextPreference(this, currentPreferredSub, clearOverrides = true)
                setMediaSource(buildMediaSource(videoUrl, cacheKey))
                playWhenReady = false
                addListener(listener)
                addAnalyticsListener(analyticsListener)
                currentSurface?.takeIf { it.isValid }?.let { setVideoSurface(it) }
                prepare()
            }
            attachedListener = listener
            attachedAnalyticsListener = analyticsListener
            pooledPlayer = entry
            createdForUrl = videoUrl
            createdForMediaIdentity = mediaIdentity
            currentOnPlaybackRunningChanged(false)
        } else if (
            createdForUrl != null &&
            (createdForUrl != videoUrl || createdForMediaIdentity != mediaIdentity)
        ) {
            // In-place quality switch / expired-URL refresh: keep the live ExoPlayer and its
            // rendered frame (no poster flash, no MediaCodec teardown) and seek seamlessly.
            autoRetry429Count = 0
            pending429Retry = 0
            autoRetryIoCount = 0
            pendingIoRetry = 0
            manifestEvictionRetried = false
            pendingManifestEvictRetry = null
            lastFailedLoadKeys = emptySet()
            hasManualAudioOverrideForMedia = false
            hasManualTextOverrideForMedia = false
            activeCues = emptyList()
            currentOnTracksChanged(ReelsTracksSnapshot())
            val p = existingEntry.player
            val currentPos = p.currentPosition.coerceAtLeast(0L)
            if (currentPos > 0L) restorePositionMs = currentPos
            p.setMediaSource(buildMediaSource(videoUrl, cacheKey))
            p.trackSelectionParameters = existingEntry.defaultTrackParameters
            applyReelsAudioPreference(p, currentPreferredAudio, clearOverrides = true)
            applyReelsTextPreference(p, currentPreferredSub, clearOverrides = true)
            if (restorePositionMs > 0L) p.seekTo(restorePositionMs)
            p.prepare()
            createdForUrl = videoUrl
            createdForMediaIdentity = mediaIdentity
        }

        // Update dynamic buffer ceiling & playback state on active <-> preload transitions.
        pooledPlayer?.let { entry ->
            entry.loadControl.isActivePage = isActive
            val p = entry.player
            currentSurface?.takeIf { it.isValid }?.let { p.setVideoSurface(it) }
            val vs = p.videoSize
            if (vs.width > 0 && vs.height > 0) {
                videoWidth = vs.width
                videoHeight = vs.height
                videoPixelRatio = vs.pixelWidthHeightRatio.takeIf { it.isFinite() && it > 0f } ?: 1f
                updateMatrix(textureViewRef, vs.width, vs.height, currentCropMode, pixelRatio = videoPixelRatio)
            }
            if (isActive) {
                // If frame-0 was already pre-decoded during preload, report firstFrame now.
                if (isFirstFrameRendered && !firstFrameReportedForActive) {
                    firstFrameReportedForActive = true
                    currentOnRenderedFirstFrame()
                }
                if (p.playbackState == Player.STATE_ENDED) {
                    restorePositionMs = 0L
                    lastSafePositionMs = 0L
                    dwellClock.reset()
                    p.seekTo(0)
                }
                val shouldRun = reelsShouldRunPlayback(
                    isActive = true,
                    isPlaying = currentIsPlaying,
                    lifecycleStarted = currentLifecycleStarted || currentInPip,
                )
                p.playWhenReady = shouldRun
                if (p.isPlaying && isFirstFrameRendered) {
                    dwellClock.start(SystemClock.elapsedRealtime())
                }
                currentOnPlaybackRunningChanged(p.isPlaying)
            } else {
                // Preload: keep surface attached so frame-0 pre-decodes, never play audio.
                p.playWhenReady = false
                firstFrameReportedForActive = false
                dwellClock.stop(SystemClock.elapsedRealtime())
            }
        }
    }

    // Minimum-dwell hold for finished short clips.
    endHold?.let { hold ->
        LaunchedEffect(hold, isAutoAdvance, isPlaying, isActive, isLifecycleStarted) {
            if (isAutoAdvance && isPlaying && isActive && isLifecycleStarted) {
                delay(hold.remainingMs)
                endHold = null
                restorePositionMs = 0L
                lastSafePositionMs = 0L
                dwellClock.reset()
                currentOnVideoCompleted()
            }
        }
    }

    // React to Surface becoming available or updated (for BOTH active and preload pages).
    LaunchedEffect(currentSurface, player, isActive, isPreload) {
        val s = currentSurface
        if (s != null && s.isValid && (isActive || isPreload)) {
            player?.let { p ->
                p.setVideoSurface(s)
                val vs = p.videoSize
                if (vs.width > 0 && vs.height > 0) {
                    videoWidth = vs.width
                    videoHeight = vs.height
                    videoPixelRatio = vs.pixelWidthHeightRatio.takeIf { it.isFinite() && it > 0f } ?: 1f
                }
                updateMatrix(textureViewRef, videoWidth, videoHeight, currentCropMode, pixelRatio = videoPixelRatio)
            }
        }
    }

    // React to crop mode, manual zoom/pan (via zero-recomposition providers or fallback values),
    // and video size changes.
    LaunchedEffect(
        textureViewRef,
        videoWidth,
        videoHeight,
        videoPixelRatio,
        isCropMode,
        zoomScaleProvider,
        zoomOffsetXProvider,
        zoomOffsetYProvider,
    ) {
        val tv = textureViewRef ?: return@LaunchedEffect
        snapshotFlow {
            Triple(
                zoomScaleProvider?.invoke() ?: currentZoomScale,
                zoomOffsetXProvider?.invoke() ?: currentZoomOffsetX,
                zoomOffsetYProvider?.invoke() ?: currentZoomOffsetY,
            )
        }.collect { (scale, offsetX, offsetY) ->
            updateMatrix(
                tv = tv,
                vw = videoWidth,
                vh = videoHeight,
                crop = isCropMode,
                pixelRatio = videoPixelRatio,
                userZoom = scale,
                panX = offsetX,
                panY = offsetY,
            )
        }
    }

    fun captureScrubFrame(tv: TextureView?, force: Boolean = false) {
        val callback = currentOnScrubFrameCaptured ?: return
        if (tv == null || !tv.isAvailable) return
        val now = SystemClock.elapsedRealtime()
        if (!force && now - lastScrubCaptureAtMs < SCRUB_FRAME_CAPTURE_INTERVAL_MS) return
        val (targetW, targetH) = computeScrubThumbnailSize(
            videoWidth = videoWidth.takeIf { it > 0 } ?: tv.width,
            videoHeight = videoHeight.takeIf { it > 0 } ?: tv.height,
        )
        val p = pooledPlayer?.player
        val effectiveDurationMs = p?.let { resolveReelDurationMs(it.duration, currentKnownDurationSec) } ?: 0L
        val capturedFraction = if (p != null && effectiveDurationMs > 0L) {
            (p.currentPosition.toFloat() / effectiveDurationMs.toFloat()).coerceIn(0f, 1f)
        } else {
            lastRequestedScrubFraction
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            if (!pixelCopyInFlight.compareAndSet(false, true)) return
            val st = tv.surfaceTexture ?: run {
                pixelCopyInFlight.set(false)
                return
            }
            val destBitmap = try {
                Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
            } catch (_: Throwable) {
                pixelCopyInFlight.set(false)
                return
            }
            val surface = try {
                Surface(st)
            } catch (_: Throwable) {
                destBitmap.recycle()
                pixelCopyInFlight.set(false)
                return
            }
            if (!surface.isValid) {
                runCatching { surface.release() }
                destBitmap.recycle()
                pixelCopyInFlight.set(false)
                return
            }
            try {
                PixelCopy.request(
                    surface,
                    destBitmap,
                    { copyResult ->
                        runCatching { surface.release() }
                        pixelCopyInFlight.set(false)
                        if (copyResult == PixelCopy.SUCCESS) {
                            pixelCopyMainHandler.post {
                                currentOnScrubFrameCaptured?.invoke(capturedFraction, destBitmap.asImageBitmap())
                            }
                        } else {
                            destBitmap.recycle()
                        }
                    },
                    pixelCopyHandler,
                )
                lastScrubCaptureAtMs = now
            } catch (_: Throwable) {
                runCatching { surface.release() }
                destBitmap.recycle()
                pixelCopyInFlight.set(false)
            }
        } else {
            val bitmap = runCatching { tv.getBitmap(targetW, targetH) }.getOrNull() ?: return
            lastScrubCaptureAtMs = now
            callback(capturedFraction, bitmap.asImageBitmap())
        }
    }

    LaunchedEffect(isScrubbing, textureViewRef) {
        if (isScrubbing) {
            captureScrubFrame(textureViewRef, force = true)
        }
    }

    // React to monotonic seek requests (double-tap ±10s, live keyframe scrub, final commit).
    LaunchedEffect(seekRequest?.id, player) {
        val req = seekRequest ?: return@LaunchedEffect
        val frac = req.fraction.coerceIn(0f, 1f)
        if (req.liveScrub) {
            lastRequestedScrubFraction = frac
        }
        val p = player
        if (p == null) {
            if (!req.liveScrub) {
                pendingSeekFraction = frac
            }
            return@LaunchedEffect
        }
        p.setSeekParameters(if (req.liveScrub) SeekParameters.CLOSEST_SYNC else SeekParameters.DEFAULT)
        val effectiveDurationMs = resolveReelDurationMs(p.duration, currentKnownDurationSec)
        if (p.playbackState == Player.STATE_READY && effectiveDurationMs > 0L) {
            pendingSeekFraction = -1f
            p.seekTo(resolveReelSeekPositionMs(frac, effectiveDurationMs))
        } else {
            // While the clip is still loading/buffering (before STATE_READY), keep
            // pendingSeekFraction armed even if metadata duration is already known:
            // otherwise an early seek before the container moov/timeline is ready
            // gets overwritten by 0 when STATE_READY arrives.
            if (!req.liveScrub) {
                pendingSeekFraction = frac
            }
            if (effectiveDurationMs > 0L) {
                p.seekTo(resolveReelSeekPositionMs(frac, effectiveDurationMs))
            }
        }
    }

    // Backward-compatible seekToFraction support for callers not using seekRequest.
    LaunchedEffect(seekToFraction, player) {
        seekToFraction?.let { frac ->
            val clamped = frac.coerceIn(0f, 1f)
            val p = player
            if (p == null) {
                pendingSeekFraction = clamped
                return@LaunchedEffect
            }
            p.setSeekParameters(SeekParameters.DEFAULT)
            val effectiveDurationMs = resolveReelDurationMs(p.duration, currentKnownDurationSec)
            if (p.playbackState == Player.STATE_READY && effectiveDurationMs > 0L) {
                pendingSeekFraction = -1f
                p.seekTo(resolveReelSeekPositionMs(clamped, effectiveDurationMs))
            } else {
                pendingSeekFraction = clamped
                if (effectiveDurationMs > 0L) {
                    p.seekTo(resolveReelSeekPositionMs(clamped, effectiveDurationMs))
                }
            }
        }
    }

    LaunchedEffect(seekToPositionMs, player) {
        seekToPositionMs?.let { ms ->
            player?.let { p ->
                val effectiveDurationMs = resolveReelDurationMs(p.duration, currentKnownDurationSec)
                if (p.playbackState == Player.STATE_READY && effectiveDurationMs > 0L) {
                    p.seekTo(ms.coerceIn(0L, effectiveDurationMs))
                    currentOnSeekPositionConsumed()
                } else {
                    pendingSeekPositionMs = ms
                }
            }
        }
    }

    // React to auto-advance / last-page changes dynamically — bound to player instance!
    LaunchedEffect(isAutoAdvance, isLastPage, player) {
        player?.repeatMode = if (isAutoAdvance && !isLastPage) Player.REPEAT_MODE_OFF else Player.REPEAT_MODE_ONE
    }

    // Manual retry after a surfaced playback error: explicit restart from 0.
    LaunchedEffect(retrySignal) {
        if (retrySignal > 0 && currentIsActive) {
            autoRetry429Count = 0
            pending429Retry = 0
            autoRetryIoCount = 0
            pendingIoRetry = 0
            expiredUrlRefreshAttempted = false
            codecFallbackAttempted = false
            player?.apply {
                seekTo(0)
                prepare()
                playWhenReady = reelsShouldRunPlayback(
                    isActive = currentIsActive,
                    isPlaying = currentIsPlaying,
                    lifecycleStarted = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED) ||
                        currentInPip,
                )
            }
        }
    }

    // 429 backoff: re-prepare WITHOUT resetting the position and WITHOUT forcing playback.
    LaunchedEffect(pending429Retry, player, isActive, isPlaying, isLifecycleStarted) {
        val attempt = pending429Retry
        val retryPlayer = player
        if (attempt <= 0 || retryPlayer == null) return@LaunchedEffect
        if (!reelsShouldRunPlayback(isActive, isPlaying, isLifecycleStarted || isInPictureInPicture)) {
            currentOnBufferingChanged(false)
            return@LaunchedEffect
        }
        delay(PLAYBACK_429_BACKOFF_MS * attempt)
        val stillStarted = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED) || currentInPip
        if (player !== retryPlayer || !reelsShouldRunPlayback(currentIsActive, currentIsPlaying, stillStarted)) {
            return@LaunchedEffect
        }
        retryPlayer.prepare()
        retryPlayer.playWhenReady = true
        pending429Retry = 0
    }

    // Transient IO / seek error recovery: re-prepare WITHOUT resetting the position.
    LaunchedEffect(pendingIoRetry, player, isActive, isPlaying, isLifecycleStarted) {
        val attempt = pendingIoRetry
        val retryPlayer = player
        if (attempt <= 0 || retryPlayer == null) return@LaunchedEffect
        if (!reelsShouldRunPlayback(isActive, isPlaying, isLifecycleStarted || isInPictureInPicture)) {
            currentOnBufferingChanged(false)
            return@LaunchedEffect
        }
        evictConnectionsAsync(networkClient)
        delay(PLAYBACK_IO_BACKOFF_MS * attempt)
        val stillStarted = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED) || currentInPip
        if (player !== retryPlayer || !reelsShouldRunPlayback(currentIsActive, currentIsPlaying, stillStarted)) {
            return@LaunchedEffect
        }
        retryPlayer.prepare()
        retryPlayer.playWhenReady = true
        pendingIoRetry = 0
    }

    // Corrupt/stale manifest recovery: evict poisoned SimpleCache entries off-main-thread, then retry once.
    LaunchedEffect(pendingManifestEvictRetry, pooledPlayer) {
        val uris = pendingManifestEvictRetry ?: return@LaunchedEffect
        val retryPlayer = pooledPlayer?.player ?: return@LaunchedEffect
        val appContext = context.applicationContext
        withContext(Dispatchers.IO) {
            val cache = getReelsVideoCache(appContext)
            uris.forEach { key -> runCatching { cache.removeResource(key) } }
            runCatching { networkClient.connectionPool.evictAll() }
        }
        if (pooledPlayer?.player !== retryPlayer) return@LaunchedEffect
        pendingManifestEvictRetry = null
        if (restorePositionMs > 0L) {
            retryPlayer.seekTo(restorePositionMs)
            restorePositionMs = 0L
        }
        retryPlayer.prepare()
        retryPlayer.playWhenReady = reelsShouldRunPlayback(
            isActive = currentIsActive,
            isPlaying = currentIsPlaying,
            lifecycleStarted = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED) || currentInPip,
        )
    }

    // Apply per-source audio and subtitle preferences independently without wiping the sibling track's override.
    LaunchedEffect(preferredAudioLanguage, pooledPlayer) {
        val entry = pooledPlayer ?: return@LaunchedEffect
        applyReelsAudioPreference(
            player = entry.player,
            audioPref = preferredAudioLanguage,
            clearOverrides = false,
            preserveManualOverrideIfAuto = hasManualAudioOverrideForMedia,
        )
    }

    LaunchedEffect(preferredSubtitleMode, pooledPlayer) {
        val entry = pooledPlayer ?: return@LaunchedEffect
        if (preferredSubtitleMode == SourcePreferences.REELS_TRACK_OFF) {
            activeCues = emptyList()
        }
        applyReelsTextPreference(
            player = entry.player,
            textPref = preferredSubtitleMode,
            clearOverrides = false,
            preserveManualOverrideIfAuto = hasManualTextOverrideForMedia,
        )
    }

    // Execute explicit track selection overrides issued from track dialogs and consume command immediately.
    LaunchedEffect(trackSelectionCommand?.version, pooledPlayer, videoUrl) {
        val command = trackSelectionCommand ?: return@LaunchedEffect
        val entry = pooledPlayer ?: run {
            if (videoUrl.isBlank()) {
                currentOnTrackCommandConsumed(command.version)
            }
            return@LaunchedEffect
        }
        when (command) {
            is ReelsTrackSelectionCommand.SelectAudioTrack -> hasManualAudioOverrideForMedia = true
            is ReelsTrackSelectionCommand.SelectAudioAuto -> hasManualAudioOverrideForMedia = false
            is ReelsTrackSelectionCommand.SelectTextTrack -> hasManualTextOverrideForMedia = true
            is ReelsTrackSelectionCommand.SelectTextAuto -> hasManualTextOverrideForMedia = false
            is ReelsTrackSelectionCommand.DisableText -> {
                hasManualTextOverrideForMedia = false
                activeCues = emptyList()
            }
        }
        applyReelsTrackCommand(entry.player, command)
        currentOnTrackCommandConsumed(command.version)
    }

    // Hydrate current cues when becoming active/returning from PiP; clear when inactive, in PiP, or text disabled.
    LaunchedEffect(isActive, isInPictureInPicture, pooledPlayer) {
        val p = pooledPlayer?.player
        if (!isActive || isInPictureInPicture) {
            activeCues = emptyList()
        } else if (p != null) {
            val textDisabled = p.trackSelectionParameters.disabledTrackTypes.contains(C.TRACK_TYPE_TEXT)
            activeCues = if (textDisabled) emptyList() else p.currentCues.cues
        }
    }

    // React to play / pause / lifecycle changes — ALWAYS gated by lifecycleStarted / PiP!
    LaunchedEffect(isPlaying, isActive, isLifecycleStarted, isInPictureInPicture, player) {
        player?.let { p ->
            if (isActive) {
                p.playWhenReady = reelsShouldRunPlayback(
                    isActive = true,
                    isPlaying = isPlaying,
                    lifecycleStarted = isLifecycleStarted || isInPictureInPicture,
                )
            } else {
                p.playWhenReady = false
            }
        }
    }

    // React to mute / unmute changes — bound to player instance!
    LaunchedEffect(isMuted, player) {
        player?.apply {
            volume = if (isMuted) 0f else 1f
            setAudioAttributes(ReelsPlayerPool.reelsAudioAttributes(), /* handleAudioFocus = */ !isMuted)
        }
    }

    // React to speed changes (long-press 2x, drawer speed) — bound to player instance!
    LaunchedEffect(playbackSpeed, player) {
        player?.setPlaybackSpeed(playbackSpeed)
    }

    LaunchedEffect(isMeteredNetwork, pooledPlayer) {
        pooledPlayer?.loadControl?.isMeteredNetwork = isMeteredNetwork
    }

    // ~30fps playback progress tracking while actively playing in foreground/PiP; 4Hz when paused; completely stopped in background.
    LaunchedEffect(isActive, player, isLifecycleStarted, isInPictureInPicture) {
        if (!isActive || player == null || (!isLifecycleStarted && !isInPictureInPicture)) {
            return@LaunchedEffect
        }
        while (isActive) {
            val p = player
            val isActivelyRunning = p.isPlaying
            val effectiveDurationMs = resolveReelDurationMs(p.duration, currentKnownDurationSec)
            if (effectiveDurationMs > 0L) {
                if (isActivelyRunning && p.currentPosition > 0) {
                    lastSafePositionMs = p.currentPosition
                }
                currentOnBufferUpdate(
                    (p.bufferedPosition.toFloat() / effectiveDurationMs.toFloat()).coerceIn(0f, 1f),
                )
            }
            val progress = if (pendingSeekFraction >= 0f) {
                pendingSeekFraction.coerceIn(0f, 1f)
            } else {
                resolveReelPlaybackProgress(
                    currentPositionMs = p.currentPosition,
                    effectiveDurationMs = effectiveDurationMs,
                    isFirstFrameRendered = isFirstFrameRendered,
                    isEndedOrHolding = endHold != null || p.playbackState == Player.STATE_ENDED,
                    dwellMs = dwellClock.elapsedMs(SystemClock.elapsedRealtime()),
                )
            }
            if (progress != null) {
                currentOnProgressUpdate(progress)
            }
            if (isActivelyRunning) {
                delay(ACTIVE_PROGRESS_POLL_MS)
            } else {
                delay(PAUSED_PROGRESS_POLL_MS)
            }
        }
    }

    // Unmount-only release back to pool.
    DisposableEffect(Unit) {
        onDispose {
            dwellClock.stop(SystemClock.elapsedRealtime())
            pooledPlayer?.let { entry ->
                val p = entry.player
                val pos = p.currentPosition
                val effDur = resolveReelDurationMs(p.duration, currentKnownDurationSec)
                if (shouldResetReelRestorePosition(p.playbackState, endHold != null, pos, effDur)) {
                    restorePositionMs = 0L
                    lastSafePositionMs = 0L
                } else if (pos > 0L) {
                    restorePositionMs = pos
                }
                ReelsPlayerPool.release(entry, attachedListener, attachedAnalyticsListener)
            }
            pooledPlayer = null
            attachedListener = null
            attachedAnalyticsListener = null
            pendingManifestEvictRetry = null
            manifestEvictionRetried = false
            lastFailedLoadKeys = emptySet()
            hasManualAudioOverrideForMedia = false
            hasManualTextOverrideForMedia = false
            activeCues = emptyList()
            currentOnTracksChanged(ReelsTracksSnapshot())
        }
    }

    Box(modifier = modifier.fillMaxSize().clipToBounds().background(Color.Black)) {
        // 1. Ambient Blurred Background (Coil downsampled StackBlur cached once off-main-thread).
        // Zero per-frame GPU RenderEffect overhead on scroll, consistent look on API 26–35+.
        if (posterUrl.isNotBlank()) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(posterUrl)
                    .size(ReelsBlurTransformation.DEFAULT_MAX_DIMENSION, ReelsBlurTransformation.DEFAULT_MAX_DIMENSION)
                    .transformations(blurTransformation)
                    .crossfade(true)
                    .build(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(0.45f),
            )
        }

        // 2. Video Surface Layer — mounted for BOTH active AND preload cards so frame-0 is already
        // decoded onto the TextureView surface before the user starts swiping.
        if (isActive || isPreload) {
            AndroidView(
                factory = { ctx ->
                    TextureView(ctx).apply {
                        textureViewRef = this
                        addOnLayoutChangeListener {
                                view,
                                left,
                                top,
                                right,
                                bottom,
                                oldLeft,
                                oldTop,
                                oldRight,
                                oldBottom,
                            ->
                            val newW = (right - left).toFloat()
                            val newH = (bottom - top).toFloat()
                            val oldW = (oldRight - oldLeft).toFloat()
                            val oldH = (oldBottom - oldTop).toFloat()
                            if (newW > 0f && newH > 0f && (newW != oldW || newH != oldH)) {
                                updateMatrix(
                                    tv = view as? TextureView,
                                    vw = videoWidth,
                                    vh = videoHeight,
                                    crop = currentCropMode,
                                    viewWOverride = newW,
                                    viewHOverride = newH,
                                    pixelRatio = videoPixelRatio,
                                )
                            }
                        }
                        surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                            override fun onSurfaceTextureAvailable(st: SurfaceTexture, width: Int, height: Int) {
                                val s = Surface(st)
                                currentSurface = s
                                if (currentIsActive || currentIsPreload) {
                                    pooledPlayer?.player?.setVideoSurface(s)
                                }
                                updateMatrix(
                                    tv = this@apply,
                                    vw = videoWidth,
                                    vh = videoHeight,
                                    crop = currentCropMode,
                                    viewWOverride = width.toFloat(),
                                    viewHOverride = height.toFloat(),
                                    pixelRatio = videoPixelRatio,
                                )
                            }

                            override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, width: Int, height: Int) {
                                updateMatrix(
                                    tv = this@apply,
                                    vw = videoWidth,
                                    vh = videoHeight,
                                    crop = currentCropMode,
                                    viewWOverride = width.toFloat(),
                                    viewHOverride = height.toFloat(),
                                    pixelRatio = videoPixelRatio,
                                )
                            }

                            override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
                                pooledPlayer?.player?.setVideoSurface(null)
                                currentSurface?.release()
                                currentSurface = null
                                textureViewRef = null
                                isFirstFrameRendered = false
                                firstFrameReportedForActive = false
                                dwellClock.stop(SystemClock.elapsedRealtime())
                                return true
                            }

                            override fun onSurfaceTextureUpdated(st: SurfaceTexture) {
                                isFirstFrameRendered = true
                                if (currentIsActive && pooledPlayer?.player?.isPlaying == true) {
                                    dwellClock.start(SystemClock.elapsedRealtime())
                                }
                                if (currentIsScrubbing) {
                                    captureScrubFrame(this@apply)
                                }
                            }
                        }
                    }
                },
                update = { tv ->
                    textureViewRef = tv
                    updateMatrix(
                        tv = tv,
                        vw = videoWidth,
                        vh = videoHeight,
                        crop = isCropMode,
                        pixelRatio = videoPixelRatio,
                        userZoom = zoomScaleProvider?.invoke() ?: zoomScale,
                        panX = zoomOffsetXProvider?.invoke() ?: zoomOffsetX,
                        panY = zoomOffsetYProvider?.invoke() ?: zoomOffsetY,
                    )
                },
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (videoDescription != null) {
                            Modifier.semantics { contentDescription = videoDescription }
                        } else {
                            Modifier
                        },
                    ),
            )
        }

        // 3. Poster / Thumbnail placeholder overlay (hides once frame-0 renders, even during preload)
        AnimatedVisibility(
            visible = !isFirstFrameRendered && posterUrl.isNotBlank(),
            enter = fadeIn(tween(100)),
            exit = fadeOut(tween(180)),
            modifier = Modifier.fillMaxSize(),
        ) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(posterUrl)
                    .size(POSTER_DECODE_SIZE, POSTER_DECODE_SIZE)
                    .crossfade(true)
                    .build(),
                contentDescription = null,
                contentScale = if (isCropMode) ContentScale.Crop else ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
            )
        }

        // 4. Spatial Subtitle Overlay (independent of TextureView crop/zoom transform and HUD animation)
        if (isActive && !isInPictureInPicture && !isMediaUnplayable && activeCues.isNotEmpty()) {
            ReelsSubtitleOverlay(
                cues = activeCues,
                isLandscape = isLandscape,
                bottomPadding = subtitleBottomPadding,
                endPadding = subtitleEndPadding,
            )
        }
    }
}

private const val REELS_CACHE_BYTES = 1024L * 1024 * 1024

// Container suffixes the stable progressive cache key is safe for: adaptive manifests and
// unknown containers keep the URL-derived key (media3 validates setCustomCacheKey usage).
private val PROGRESSIVE_CONTAINER_EXTENSIONS = setOf("mp4", "m4v", "webm", "mov", "mkv", "ts", "m2ts", "3gp")

private const val REELS_CACHE_DIR = "reels_video"

// One decode size for the placeholder overlay.
private const val POSTER_DECODE_SIZE = 480

/** 429 auto-recovery: this many silent backoff re-prepares before the error surfaces. */
private const val MAX_PLAYBACK_429_RETRIES = 3
private const val PLAYBACK_429_BACKOFF_MS = 3_000L

/** Transient IO / seek auto-recovery. */
private const val MAX_PLAYBACK_IO_RETRIES = 3
private const val PLAYBACK_IO_BACKOFF_MS = 1_000L

/** ConnectionPool.evictAll() closes sockets (network IO): never call it on the main thread. */
private fun evictConnectionsAsync(client: OkHttpClient) {
    Thread { client.connectionPool.evictAll() }.start()
}

enum class PlaybackErrorCategory {
    RATE_LIMITED,
    EXPIRED_URL,
    CODEC_ERROR,
    TRANSIENT_IO,
    FATAL,
}

private fun isHttp403(error: Throwable?): Boolean {
    var cause: Throwable? = error
    while (cause != null) {
        if (cause is HttpDataSource.InvalidResponseCodeException && cause.responseCode == 403) return true
        cause = cause.cause
    }
    return false
}

internal fun classifyPlaybackError(error: Throwable?): PlaybackErrorCategory {
    if (error is PlaybackException) {
        when (error.errorCode) {
            PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
            PlaybackException.ERROR_CODE_DECODER_QUERY_FAILED,
            PlaybackException.ERROR_CODE_DECODING_FAILED,
            PlaybackException.ERROR_CODE_DECODING_FORMAT_EXCEEDS_CAPABILITIES,
            PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED,
            -> return PlaybackErrorCategory.CODEC_ERROR
        }
    }
    var cause: Throwable? = error
    while (cause != null) {
        if (cause is HttpDataSource.InvalidResponseCodeException) {
            return when (cause.responseCode) {
                429 -> PlaybackErrorCategory.RATE_LIMITED
                401, 403, 410 -> PlaybackErrorCategory.EXPIRED_URL
                408, 416, 500, 502, 503, 504 -> PlaybackErrorCategory.TRANSIENT_IO
                else -> PlaybackErrorCategory.FATAL
            }
        } else if (cause is java.io.IOException || cause is HttpDataSource.HttpDataSourceException) {
            return PlaybackErrorCategory.TRANSIENT_IO
        }
        cause = cause.cause
    }
    return PlaybackErrorCategory.FATAL
}

internal fun calculateIoFallbackPosition(
    currentPositionMs: Long,
    lastSafePositionMs: Long,
): Long? {
    if (currentPositionMs <= 0L) return null
    return if (lastSafePositionMs in 1L until (currentPositionMs - 5_000L)) {
        lastSafePositionMs
    } else {
        0L
    }
}

/** Minimum time a reel stays on screen before auto-advance moves on (stills/short clips). */
const val REELS_MIN_DWELL_MS = 5_000L

/**
 * After this long a still's poster counts as the visible media even if the full-size photo
 * request has not completed: a hung CDN call must not stall the feed's auto-advance.
 */
internal const val STILL_READY_GRACE_MS = 6_000L

data class ReelsEndHold(val remainingMs: Long, val loop: Boolean)

internal fun reelsEndHold(durationMs: Long, dwellMs: Long, minDwellMs: Long = REELS_MIN_DWELL_MS): ReelsEndHold? {
    val remainingMs = minDwellMs - dwellMs
    if (remainingMs <= 0) return null
    return ReelsEndHold(remainingMs = remainingMs, loop = durationMs > 0)
}

/**
 * True when a finished (or near-EOF) clip must reset its saved resume offset to 0:00 so
 * swiping back to it replays from the start instead of seeking to EOF and immediately
 * auto-advancing forward again.
 */
internal fun shouldResetReelRestorePosition(
    playbackState: Int,
    hasEndHold: Boolean,
    positionMs: Long,
    effectiveDurationMs: Long,
): Boolean {
    if (playbackState == Player.STATE_ENDED || hasEndHold) return true
    if (effectiveDurationMs <= 0L) return false
    return if (effectiveDurationMs > 2_000L) {
        positionMs >= effectiveDurationMs - 1_000L
    } else {
        positionMs >= effectiveDurationMs
    }
}

/**
 * Resolves the effective playback duration in milliseconds.
 *
 * ExoPlayer's [playerDurationMs] is authoritative whenever positive (not [C.TIME_UNSET] or 0).
 * When ExoPlayer cannot determine duration upfront (e.g. fragmented/streamed long videos without
 * header duration), falls back to the feed item's [fallbackDurationSec] so progress and seeking
 * remain functional instead of dropping into the 5-second still-dwell timer.
 */
internal fun resolveReelDurationMs(
    playerDurationMs: Long,
    fallbackDurationSec: Float,
): Long {
    if (playerDurationMs > 0L) return playerDurationMs
    if (fallbackDurationSec.isFinite() && fallbackDurationSec > 0f) {
        return (fallbackDurationSec * 1000f).toLong().coerceAtLeast(1L)
    }
    return 0L
}

/**
 * Converts a normalized seek [fraction] (`0f..1f`) into a safe target position in milliseconds.
 *
 * Clamps the upper bound [eofMarginMs] before the exact end of the container (`effectiveDurationMs`)
 * whenever the clip is longer than [eofMarginMs], so rapid `+10s` double-tap seeks or 100% scrubs
 * never seek to exact byte EOF (`offset == fileSize`), avoiding empty HTTP ranges and C++ stream
 * downloader assertions at the end boundary.
 */
internal fun resolveReelSeekPositionMs(
    fraction: Float,
    effectiveDurationMs: Long,
    eofMarginMs: Long = 250L,
): Long {
    if (effectiveDurationMs <= 0L) return 0L
    val clampedFraction = fraction.coerceIn(0f, 1f)
    val maxPositionMs = if (effectiveDurationMs > eofMarginMs) {
        effectiveDurationMs - eofMarginMs
    } else {
        effectiveDurationMs
    }
    return (clampedFraction * effectiveDurationMs).toLong().coerceIn(0L, maxPositionMs)
}

/**
 * Computes normalized `[0f, 1f]` progress for the seekbar.
 *
 * Only falls back to `dwellMs / minDwellMs` when duration is unknown AND the clip has ended or
 * is holding minimum dwell; an actively playing video with unknown duration stays at `0f`
 * instead of racing the bar to 100% in 5 seconds.
 */
internal fun resolveReelPlaybackProgress(
    currentPositionMs: Long,
    effectiveDurationMs: Long,
    isFirstFrameRendered: Boolean,
    isEndedOrHolding: Boolean,
    dwellMs: Long,
    minDwellMs: Long = REELS_MIN_DWELL_MS,
): Float? {
    if (effectiveDurationMs > 0L) {
        return (currentPositionMs.coerceAtLeast(0L).toFloat() / effectiveDurationMs.toFloat())
            .coerceIn(0f, 1f)
    }
    if (isFirstFrameRendered && isEndedOrHolding && minDwellMs > 0L) {
        return (dwellMs.coerceAtLeast(0L).toFloat() / minDwellMs.toFloat()).coerceIn(0f, 1f)
    }
    return if (isFirstFrameRendered) 0f else null
}

/** P01: a real background stop clears the play intent; PiP is the only exempt stop state. */
internal fun reelsShouldPauseOnStop(inPictureInPicture: Boolean): Boolean = !inPictureInPicture

/** P02: the single playback-eligibility gate every playback/retry path derives its intent from. */
internal fun reelsShouldRunPlayback(isActive: Boolean, isPlaying: Boolean, lifecycleStarted: Boolean): Boolean =
    isActive && isPlaying && lifecycleStarted

internal fun reelsStillDwellEligible(
    isActive: Boolean,
    isPlaying: Boolean,
    lifecycleStarted: Boolean,
    completed: Boolean,
    mediaReady: Boolean,
): Boolean = isActive && isPlaying && lifecycleStarted && !completed && mediaReady

private val reelsVideoCacheOwner = ReelsCacheOwner<SimpleCache>()

@OptIn(UnstableApi::class)
internal fun getReelsVideoCache(context: android.content.Context): SimpleCache {
    return reelsVideoCacheOwner.getOrCreate {
        SimpleCache(
            File(context.cacheDir, REELS_CACHE_DIR),
            LeastRecentlyUsedCacheEvictor(REELS_CACHE_BYTES),
            StandaloneDatabaseProvider(context),
        )
    }
}

/**
 * Opens a zero-network [InputStream] straight from the process-wide [SimpleCache] when 100% of a
 * progressive reel is already cached on disk. Returns null on cache miss or partial cache.
 */
internal data class CachedReelStream(
    val inputStream: InputStream,
    val contentLength: Long,
)

@OptIn(UnstableApi::class)
internal fun openCachedReelStreamIfComplete(
    context: android.content.Context,
    cacheKeys: List<String>,
): CachedReelStream? {
    val cache = reelsVideoCacheOwner.current() ?: return null
    for (key in cacheKeys) {
        if (key.isBlank()) continue
        val contentLength = ContentMetadata.getContentLength(cache.getContentMetadata(key))
        if (contentLength <= 0L) continue
        if (!cache.isCached(key, 0L, contentLength)) continue
        val dataSource = CacheDataSource.Factory()
            .setCache(cache)
            .setUpstreamDataSourceFactory(null)
            .setFlags(CacheDataSource.FLAG_BLOCK_ON_CACHE)
            .createDataSource()
        val spec = DataSpec.Builder()
            .setUri(Uri.EMPTY)
            .setKey(key)
            .setPosition(0L)
            .setLength(contentLength)
            .build()
        return try {
            dataSource.open(spec)
            CachedReelStream(
                inputStream = object : InputStream() {
                    private val oneByte = ByteArray(1)
                    override fun read(): Int {
                        val n = read(oneByte, 0, 1)
                        return if (n == -1) -1 else (oneByte[0].toInt() and 0xFF)
                    }

                    override fun read(b: ByteArray, off: Int, len: Int): Int {
                        val n = dataSource.read(b, off, len)
                        return if (n == C.RESULT_END_OF_INPUT) -1 else n
                    }

                    override fun close() {
                        runCatching { dataSource.close() }
                    }
                },
                contentLength = contentLength,
            )
        } catch (_: Exception) {
            runCatching { dataSource.close() }
            null
        }
    }
    return null
}

@OptIn(UnstableApi::class)
internal fun clearReelsVideoCache(context: android.content.Context): Long {
    val dir = File(context.cacheDir, REELS_CACHE_DIR)
    val freedWithoutCache = reelsVideoCacheOwner.clearIfAbsent {
        val freed = dir.walk().filter { it.isFile }.sumOf { it.length() }
        dir.deleteRecursively()
        freed
    }
    if (freedWithoutCache != null) return freedWithoutCache

    val cache = reelsVideoCacheOwner.current() ?: return 0L
    var freed = 0L
    for (key in cache.keys.toList()) {
        for (span in cache.getCachedSpans(key).toList()) {
            freed += span.length
            cache.removeSpan(span)
        }
    }
    return freed
}

internal fun reelsRequestHeaders(
    headers: Map<String, String>,
    webUrl: String?,
    playbackHeadersProvider: (() -> Map<String, String>)? = null,
): Map<String, String> {
    val currentHeaders = playbackHeadersProvider?.invoke() ?: headers
    if (currentHeaders.keys.any { it.equals("Referer", ignoreCase = true) }) return currentHeaders
    val referer = runCatching {
        val page = Uri.parse(webUrl)
        val host = page.host?.takeIf { it.isNotBlank() }
        if (host != null && (page.scheme == "http" || page.scheme == "https")) {
            val port = if (page.port != -1) ":${page.port}" else ""
            "${page.scheme}://$host$port/"
        } else {
            null
        }
    }.getOrNull() ?: return currentHeaders
    return currentHeaders + ("Referer" to referer)
}

/** The progressive-container whitelist check for a media URL (stable customCacheKey is safe). */
internal fun isProgressiveReelUrl(url: String): Boolean =
    Uri.parse(url).lastPathSegment
        ?.substringAfterLast('.', "")
        ?.lowercase() in PROGRESSIVE_CONTAINER_EXTENSIONS

/** Detects HLS playlists so head-prewarm can warm the manifest + first segment. */
internal fun isHlsReelUrl(url: String): Boolean =
    Uri.parse(url).lastPathSegment
        ?.substringAfterLast('.', "")
        ?.lowercase() == "m3u8"

/** Photo-reel detection: still-image containers ride the feed as dwell-held stills. */
internal fun isReelImageUrl(url: String): Boolean =
    Uri.parse(url).lastPathSegment
        ?.substringAfterLast('.', "")
        ?.lowercase() in STILL_IMAGE_EXTENSIONS

private val STILL_IMAGE_EXTENSIONS = setOf("jpg", "jpeg", "png", "webp", "gif", "avif")

/** Detects local loopback proxy URLs (127.0.0.1 / localhost / ::1) that manage their own cache. */
internal fun isLoopbackReelUrl(url: String): Boolean {
    val host = runCatching { java.net.URI(url).host }.getOrNull()?.lowercase() ?: return false
    return host == "localhost" ||
        host == "127.0.0.1" ||
        host.startsWith("127.") ||
        host == "::1" ||
        host == "[::1]"
}

/** Head-prewarm chunk: how many leading bytes of a reel are warmed ahead of the player window. */
internal const val HEAD_PREWARM_BYTES = 512L * 1024L

/**
 * Warms the first [HEAD_PREWARM_BYTES] of a progressive reel (under [cacheKey]) OR the manifest
 * and first segment of an HLS (.m3u8) reel (under URL-derived keys matching ExoPlayer) into the
 * shared [SimpleCache]. Best-effort; call from a background dispatcher.
 */
@OptIn(UnstableApi::class)
internal suspend fun prewarmReelHead(
    context: android.content.Context,
    url: String,
    cacheKey: String,
    headers: Map<String, String>,
    webUrl: String?,
    isCancelled: () -> Boolean = { false },
) {
    if (!url.startsWith("http://", ignoreCase = true) && !url.startsWith("https://", ignoreCase = true)) return
    // Never prewarm local streaming proxies (e.g. TDLib on 127.0.0.1): background head pulls
    // compete directly with the active video's download slots and hold proxy cache leases.
    if (isLoopbackReelUrl(url)) return
    val appContext = context.applicationContext
    val resolvedHeaders = reelsRequestHeaders(headers, webUrl)

    if (isHlsReelUrl(url)) {
        prewarmHlsHead(appContext, url, resolvedHeaders, isCancelled)
        return
    }
    if (!isProgressiveReelUrl(url)) return
    prewarmUrlBytes(
        appContext = appContext,
        url = url,
        cacheKey = cacheKey,
        headers = resolvedHeaders,
        maxBytes = HEAD_PREWARM_BYTES,
        isCancelled = isCancelled,
    )
}

@OptIn(UnstableApi::class)
private suspend fun prewarmHlsHead(
    appContext: android.content.Context,
    manifestUrl: String,
    headers: Map<String, String>,
    isCancelled: () -> Boolean,
) {
    if (isCancelled()) return
    // 1. Warm & validate the master/media manifest via a single non-Range GZIP-allowed fetch.
    val (resolvedRootUri, manifestText) = prewarmManifestToCache(
        appContext = appContext,
        url = manifestUrl,
        headers = headers,
        isCancelled = isCancelled,
    ) ?: return
    if (isCancelled()) return
    // 2. Parse using the final post-redirect URI, warm child media playlist if Master, then warm init/first segment.
    val parsedRoot = ReelsHlsDownloader.parsePlaylist(resolvedRootUri, manifestText)
    val mediaPlaylist = when (parsedRoot) {
        ReelsHlsDownloader.ParsedPlaylist.Unsupported -> return
        is ReelsHlsDownloader.ParsedPlaylist.Media -> ReelsHlsDownloader.ResolvedMediaPlaylist(
            mediaPlaylistUrl = resolvedRootUri,
            initSegmentUrl = parsedRoot.initSegmentUrl,
            segmentUrls = parsedRoot.segmentUrls,
            isFmp4 = parsedRoot.isFmp4,
        )
        is ReelsHlsDownloader.ParsedPlaylist.Master -> {
            val variantUrl = parsedRoot.bestVariantUrl
            if (isCancelled()) return
            val (resolvedVariantUri, variantText) = if (variantUrl == manifestUrl || variantUrl == resolvedRootUri) {
                resolvedRootUri to manifestText
            } else {
                prewarmManifestToCache(
                    appContext = appContext,
                    url = variantUrl,
                    headers = headers,
                    isCancelled = isCancelled,
                ) ?: return
            }
            when (val variantParsed = ReelsHlsDownloader.parsePlaylist(resolvedVariantUri, variantText)) {
                is ReelsHlsDownloader.ParsedPlaylist.Media -> ReelsHlsDownloader.ResolvedMediaPlaylist(
                    mediaPlaylistUrl = resolvedVariantUri,
                    initSegmentUrl = variantParsed.initSegmentUrl,
                    segmentUrls = variantParsed.segmentUrls,
                    isFmp4 = variantParsed.isFmp4,
                )
                else -> return
            }
        }
    }
    if (isCancelled()) return
    mediaPlaylist.initSegmentUrl?.let { initUrl ->
        prewarmUrlBytes(
            appContext = appContext,
            url = initUrl,
            cacheKey = null,
            headers = headers,
            maxBytes = 128L * 1024L,
            isCancelled = isCancelled,
        )
    }
    if (isCancelled()) return
    mediaPlaylist.segmentUrls.firstOrNull()?.let { firstSegUrl ->
        prewarmUrlBytes(
            appContext = appContext,
            url = firstSegUrl,
            cacheKey = null,
            headers = headers,
            maxBytes = HEAD_PREWARM_BYTES,
            isCancelled = isCancelled,
        )
    }
}

@OptIn(UnstableApi::class)
private suspend fun prewarmManifestToCache(
    appContext: android.content.Context,
    url: String,
    headers: Map<String, String>,
    isCancelled: () -> Boolean,
): Pair<String, String>? {
    currentCoroutineContext().ensureActive()
    if (isCancelled()) return null
    val cache = getReelsVideoCache(appContext)
    readValidatedManifestFromCache(cache, url, isCancelled)?.let { return it }

    if (isCancelled()) return null

    // Fetch & validate completely in memory via OkHttpDataSource BEFORE touching SimpleCache, so an
    // aborted swipe never writes a partial span or collides with an active ExoPlayer cache write.
    val upstream = DefaultDataSource.Factory(
        appContext,
        OkHttpDataSource.Factory(prewarmNetworkClient)
            .setDefaultRequestProperties(headers),
    ).createDataSource()
    val spec = DataSpec.Builder()
        .setUri(url)
        .setFlags(DataSpec.FLAG_ALLOW_GZIP)
        .build()

    val out = ByteArrayOutputStream(16 * 1024)
    val fetched: Pair<String, ByteArray>? = try {
        upstream.open(spec)
        val buffer = ByteArray(16 * 1024)
        var result: Pair<String, ByteArray>? = null
        while (!isCancelled()) {
            currentCoroutineContext().ensureActive()
            val read = upstream.read(buffer, 0, buffer.size)
            if (read == C.RESULT_END_OF_INPUT) {
                val bytes = out.toByteArray()
                if (isValidHlsManifestBytes(bytes)) {
                    val resolvedUri = upstream.uri?.toString()?.takeIf { it.isNotBlank() } ?: url
                    result = resolvedUri to bytes
                }
                break
            }
            if (read > 0) {
                if (out.size() + read > MAX_PREWARM_MANIFEST_BYTES) break
                out.write(buffer, 0, read)
            }
        }
        result
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    } finally {
        runCatching { upstream.close() }
    }

    val (resolvedUri, manifestBytes) = fetched ?: return null
    if (isCancelled()) return null
    currentCoroutineContext().ensureActive()

    commitValidatedManifestToCache(
        cache = cache,
        url = url,
        resolvedUri = resolvedUri,
        manifestBytes = manifestBytes,
    )
    return resolvedUri to manifestBytes.toString(Charsets.UTF_8)
}

@OptIn(UnstableApi::class)
internal suspend fun readValidatedManifestFromCache(
    cache: Cache,
    url: String,
    isCancelled: () -> Boolean = { false },
): Pair<String, String>? {
    val metadata = cache.getContentMetadata(url)
    val cachedLength = ContentMetadata.getContentLength(metadata)
    if (cachedLength <= 0L || cachedLength > MAX_PREWARM_MANIFEST_BYTES || !cache.isCached(url, 0L, cachedLength)) {
        return null
    }
    val readCached = ByteArrayOutputStream(cachedLength.toInt().coerceAtLeast(1024))
    val cacheReadSource = CacheDataSource.Factory()
        .setCache(cache)
        .setUpstreamDataSourceFactory(null)
        .setFlags(CacheDataSource.FLAG_BLOCK_ON_CACHE)
        .createDataSource()
    val cacheSpec = DataSpec.Builder()
        .setUri(url)
        .setKey(url)
        .setPosition(0L)
        .setLength(cachedLength)
        .build()
    var abortedCacheRead = false
    val cacheValid = try {
        cacheReadSource.open(cacheSpec)
        val buf = ByteArray(16 * 1024)
        while (true) {
            if (isCancelled()) {
                abortedCacheRead = true
                break
            }
            currentCoroutineContext().ensureActive()
            val n = cacheReadSource.read(buf, 0, buf.size)
            if (n == C.RESULT_END_OF_INPUT) break
            if (n > 0) readCached.write(buf, 0, n)
        }
        if (abortedCacheRead) {
            false
        } else {
            isValidHlsManifestBytes(readCached.toByteArray())
        }
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        false
    } finally {
        runCatching { cacheReadSource.close() }
    }
    if (abortedCacheRead || isCancelled()) return null
    if (cacheValid) {
        val resolvedUri = ContentMetadata.getRedirectedUri(metadata)?.toString()
            ?.takeIf { it.isNotBlank() }
            ?: url
        return resolvedUri to readCached.toByteArray().toString(Charsets.UTF_8)
    }
    // Only evict if the completed cached manifest failed validation.
    runCatching { cache.removeResource(url) }
    return null
}

@OptIn(UnstableApi::class)
internal fun commitValidatedManifestToCache(
    cache: Cache,
    url: String,
    resolvedUri: String,
    manifestBytes: ByteArray,
): Boolean {
    val len = manifestBytes.size.toLong()
    if (len <= 0L || len > MAX_PREWARM_MANIFEST_BYTES || !isValidHlsManifestBytes(manifestBytes)) {
        return false
    }
    val span = try {
        cache.startReadWriteNonBlocking(url, 0L, len)
    } catch (_: Exception) {
        return false
    } ?: return false
    if (span.isCached) {
        // Already cached (or partially cached); never releaseHoleSpan on a cached span or evict concurrently.
        return false
    }
    if (span.length != C.LENGTH_UNSET.toLong() && span.length < len) {
        // A partial span exists at a later offset; release our hole span instead of hitting startFile ISE.
        runCatching { cache.releaseHoleSpan(span) }
        return false
    }
    val sink = CacheDataSink(cache, CacheDataSink.DEFAULT_FRAGMENT_SIZE)
    val writeSpec = DataSpec.Builder()
        .setUri(url)
        .setKey(url)
        .setPosition(0L)
        .setLength(len)
        .build()
    var sinkClosed = false
    var committed = false
    try {
        sink.open(writeSpec)
        sink.write(manifestBytes, 0, manifestBytes.size)
        // CacheDataSink commits the backing file inside close(); keep inside try so IO errors aren't swallowed.
        sink.close()
        sinkClosed = true
        val mutations = ContentMetadataMutations()
        ContentMetadataMutations.setContentLength(mutations, len)
        if (resolvedUri != url) {
            ContentMetadataMutations.setRedirectedUri(mutations, Uri.parse(resolvedUri))
        }
        cache.applyContentMetadataMutations(url, mutations)
        committed = true
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        committed = false
    } finally {
        if (!sinkClosed) {
            runCatching { sink.close() }
        }
        if (!committed) {
            // Remove any failed partial fragment while still holding the hole span lock.
            runCatching { cache.removeResource(url) }
        }
        runCatching { cache.releaseHoleSpan(span) }
    }
    return committed
}

@OptIn(UnstableApi::class)
private suspend fun prewarmUrlBytes(
    appContext: android.content.Context,
    url: String,
    cacheKey: String?,
    headers: Map<String, String>,
    maxBytes: Long,
    isCancelled: () -> Boolean,
) {
    currentCoroutineContext().ensureActive()
    val cache = getReelsVideoCache(appContext)
    val effectiveKey = cacheKey ?: url
    if (cache.isCached(effectiveKey, 0, maxBytes)) return
    val upstream = DefaultDataSource.Factory(
        appContext,
        OkHttpDataSource.Factory(prewarmNetworkClient)
            .setDefaultRequestProperties(headers),
    )
    val dataSource = CacheDataSource.Factory()
        .setCache(cache)
        .setUpstreamDataSourceFactory(upstream)
        .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
        .createDataSource()
    val spec = DataSpec.Builder()
        .setUri(url)
        .apply { if (cacheKey != null) setKey(cacheKey) }
        .setLength(maxBytes)
        .build()
    try {
        dataSource.open(spec)
        val buffer = ByteArray(64 * 1024)
        while (!isCancelled()) {
            currentCoroutineContext().ensureActive()
            if (dataSource.read(buffer, 0, buffer.size) == C.RESULT_END_OF_INPUT) break
        }
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        // Prewarm is best-effort; a failed chunk is simply a cache miss later.
    } finally {
        runCatching { dataSource.close() }
    }
}

private const val MAX_PREWARM_MANIFEST_BYTES = 2 * 1024 * 1024

private val prewarmNetworkClient: OkHttpClient by lazy {
    val prewarmDispatcher = Dispatcher().apply {
        maxRequests = 12
        maxRequestsPerHost = 4
    }
    Injekt.get<NetworkHelper>().client.newBuilder()
        .cache(null)
        .dispatcher(prewarmDispatcher)
        .connectionPool(ConnectionPool())
        .callTimeout(HEAD_PREWARM_TIMEOUT_MS, TimeUnit.MILLISECONDS)
        .build()
}

private const val HEAD_PREWARM_TIMEOUT_MS = 20_000L

internal fun calculateReelTextureScale(
    vw: Int,
    vh: Int,
    viewW: Float,
    viewH: Float,
    crop: Boolean,
    pixelRatio: Float = 1f,
): Pair<Float, Float>? {
    if (vw <= 0 || vh <= 0 || viewW <= 0f || viewH <= 0f) return null
    val safePixelRatio = pixelRatio.takeIf { it.isFinite() && it > 0f } ?: 1f
    val displayVw = vw.toFloat() * safePixelRatio
    val displayVh = vh.toFloat()
    val videoRatio = displayVw / displayVh
    val viewRatio = viewW / viewH

    return if (crop) {
        if (videoRatio > viewRatio) {
            ((viewH * displayVw / displayVh) / viewW) to 1f
        } else {
            1f to ((viewW * displayVh / displayVw) / viewH)
        }
    } else {
        if (videoRatio > viewRatio) {
            1f to ((viewW * displayVh / displayVw) / viewH)
        } else {
            ((viewH * displayVw / displayVh) / viewW) to 1f
        }
    }
}

private val pixelCopyHandlerThread: HandlerThread by lazy {
    HandlerThread("ReelsPixelCopy", Process.THREAD_PRIORITY_BACKGROUND).apply { start() }
}

private val pixelCopyHandler: Handler by lazy {
    Handler(pixelCopyHandlerThread.looper)
}

private val pixelCopyMainHandler: Handler by lazy {
    Handler(Looper.getMainLooper())
}

private const val SCRUB_FRAME_CAPTURE_INTERVAL_MS = 180L
private const val ACTIVE_PROGRESS_POLL_MS = 33L
private const val PAUSED_PROGRESS_POLL_MS = 250L
private const val STILL_PROGRESS_POLL_MS = 50L
