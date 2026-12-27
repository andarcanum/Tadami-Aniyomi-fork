package eu.kanade.tachiyomi.ui.reader.novel

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.IBinder
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cafe.adriel.voyager.core.model.rememberScreenModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.domain.source.interactor.NovelReaderIncognitoState
import eu.kanade.presentation.reader.novel.LocalNovelChapterHighlights
import eu.kanade.presentation.reader.novel.NovelAtmosphereBackground
import eu.kanade.presentation.reader.novel.NovelFinaleOverlay
import eu.kanade.presentation.reader.novel.NovelReaderBackdropSession
import eu.kanade.presentation.reader.novel.NovelReaderChapterHandoffPolicy
import eu.kanade.presentation.reader.novel.NovelReaderPageReaderHandoffTarget
import eu.kanade.presentation.reader.novel.NovelReaderScreen
import eu.kanade.presentation.reader.novel.NovelReaderScreenActions
import eu.kanade.presentation.reader.novel.NovelReaderSystemUiSession
import eu.kanade.presentation.reader.novel.NovelReaderTtsChapterHandoffPolicy
import eu.kanade.presentation.reader.novel.SeriesInterstitialOverlay
import eu.kanade.presentation.reader.novel.SystemUIController
import eu.kanade.presentation.reader.novel.readNovelReaderCustomBackgroundItems
import eu.kanade.presentation.reader.novel.resolveNovelReaderBackdropColor
import eu.kanade.presentation.reader.novel.resolveReaderBackgroundBackdropColor
import eu.kanade.presentation.reader.novel.resolveReaderBackgroundImageModel
import eu.kanade.presentation.reader.novel.resolveReaderBackgroundSelection
import eu.kanade.presentation.reader.novel.resolveReaderKeepScreenOn
import eu.kanade.presentation.reader.novel.resolveReaderSystemUiFlag
import eu.kanade.presentation.reader.novel.safeEnum
import eu.kanade.presentation.theme.AuroraTheme
import eu.kanade.tachiyomi.data.discord.DiscordPresenceInfo
import eu.kanade.tachiyomi.data.discord.DiscordPresenceManager
import eu.kanade.tachiyomi.ui.reader.novel.dictionary.NovelDictionaryHistoryScreen
import eu.kanade.tachiyomi.ui.reader.novel.setting.GeminiPromptMode
import eu.kanade.tachiyomi.ui.reader.novel.setting.NovelBookFlipAnimationSpeed
import eu.kanade.tachiyomi.ui.reader.novel.setting.NovelPageTransitionStyle
import eu.kanade.tachiyomi.ui.reader.novel.setting.NovelPageTurnActivationZone
import eu.kanade.tachiyomi.ui.reader.novel.setting.NovelPageTurnIntensity
import eu.kanade.tachiyomi.ui.reader.novel.setting.NovelPageTurnShadowIntensity
import eu.kanade.tachiyomi.ui.reader.novel.setting.NovelPageTurnSpeed
import eu.kanade.tachiyomi.ui.reader.novel.setting.NovelReaderAppearanceMode
import eu.kanade.tachiyomi.ui.reader.novel.setting.NovelReaderBackgroundSource
import eu.kanade.tachiyomi.ui.reader.novel.setting.NovelReaderBackgroundTexture
import eu.kanade.tachiyomi.ui.reader.novel.setting.NovelReaderPreferences
import eu.kanade.tachiyomi.ui.reader.novel.setting.NovelReaderSettings
import eu.kanade.tachiyomi.ui.reader.novel.setting.NovelReaderTheme
import eu.kanade.tachiyomi.ui.reader.novel.setting.NovelTranslationProvider
import eu.kanade.tachiyomi.ui.reader.novel.setting.NovelTranslationStylePreset
import eu.kanade.tachiyomi.ui.reader.novel.setting.NovelTtsHighlightMode
import eu.kanade.tachiyomi.ui.reader.novel.setting.TextAlign
import eu.kanade.tachiyomi.ui.reader.novel.tts.NovelTtsPlaybackService
import eu.kanade.tachiyomi.ui.reader.novel.tts.NovelTtsPlaybackState
import eu.kanade.tachiyomi.util.system.isNightMode
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.launch
import logcat.LogPriority
import logcat.logcat
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.EmptyScreen
import tachiyomi.presentation.core.screens.EmptyScreenAction
import tachiyomi.presentation.core.screens.LoadingScreen
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.io.File

class NovelReaderScreen(
    private val chapterId: Long,
    private val sourceId: Long? = null,
    private val seriesId: Long? = null,
    private val autoStartGeminiTranslation: Boolean = false,
) : eu.kanade.presentation.util.Screen() {
    fun resolveInitialBackdropColor(): Color? {
        val initialReaderSettings = sourceId?.let { id ->
            Injekt.get<NovelReaderPreferences>().resolveSettings(id)
        } ?: return null
        return resolveNovelReaderBackdropColor(
            settings = initialReaderSettings,
            isSystemDark = Injekt.get<android.app.Application>().isNightMode(),
        )
    }

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        var activeChapterId by rememberSaveable { mutableStateOf(chapterId) }
        val screenModel = rememberScreenModel {
            NovelReaderScreenModel(
                chapterId = activeChapterId,
                seriesId = seriesId,
                autoStartGeminiTranslation = autoStartGeminiTranslation,
                translationProfiles =
                eu.kanade.tachiyomi.data.translation.profile.TranslationProfileServices.repository,
            )
        }
        val state by screenModel.state.collectAsStateWithLifecycle()
        val currentState = state
        val coroutineScope = rememberCoroutineScope()
        // The book position is written with a 1.5s debounce while reading. Backgrounding the reader
        // is the last moment before the process can be killed, so it is flushed synchronously here.
        val lifecycleOwner = LocalLifecycleOwner.current
        DisposableEffect(lifecycleOwner, screenModel) {
            val observer = LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_STOP -> {
                        screenModel.flushBookModeProgress()
                        // Bank elapsed reading duration synchronously before launching async
                        // exit persistence so a quick ON_RESUME cannot reset the timer first.
                        screenModel.captureCurrentChapterReadDuration()
                        // Per-chapter progress has the same debounce tail: a reader recreated after the
                        // process is killed restores from the last flushed row, so an unflushed tail
                        // shows up as a jump back, a jump to the chapter start, or a resume on the
                        // previous chapter (its history snapshot was flushed, the current one was not).
                        coroutineScope.launch {
                            screenModel.persistCurrentChapterExitState()
                        }
                    }
                    Lifecycle.Event.ON_RESUME -> {
                        // Discard time spent stopped/backgrounded so returning later does not
                        // inflate novel reading duration statistics.
                        screenModel.resetSessionReadTimer()
                    }
                    else -> Unit
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
        }
        if (currentState is NovelReaderScreenModel.State.Success) {
            LaunchedEffect(currentState.chapter.id) {
                activeChapterId = currentState.chapter.id
            }
            val presenceManager = remember { Injekt.get<DiscordPresenceManager>() }
            val presenceHandle = remember { Any() }
            val presenceStartedAt = remember { System.currentTimeMillis() }
            DisposableEffect(presenceManager, presenceHandle) {
                onDispose { presenceManager.clearSession(presenceHandle) }
            }
            LaunchedEffect(currentState.chapter.id) {
                if (!NovelReaderIncognitoState.active.value) {
                    presenceManager.setSession(
                        presenceHandle,
                        DiscordPresenceInfo(
                            mediaKind = DiscordPresenceInfo.MediaKind.NOVEL,
                            title = currentState.novel.title,
                            primaryNumber = currentState.chapter.chapterNumber,
                            secondaryLine = currentState.chapter.name,
                            startedAt = presenceStartedAt,
                        ),
                    )
                }
            }
        }
        var showReaderUi by remember { mutableStateOf(false) }
        val context = LocalContext.current
        var ttsPlaybackService by remember { mutableStateOf<NovelTtsPlaybackService?>(null) }
        val initialReaderSettings = remember(sourceId) {
            sourceId?.let { id ->
                Injekt.get<NovelReaderPreferences>().resolveSettings(id)
            }
        }
        val initialBackdropColor = remember(initialReaderSettings) {
            resolveInitialBackdropColor()
        }

        val activeReaderSettings = (currentState as? NovelReaderScreenModel.State.Success)?.readerSettings
        val loadingReaderSettings = (currentState as? NovelReaderScreenModel.State.Loading)
            ?.readerSettings
            ?: initialReaderSettings
        val fullScreenMode = resolveReaderSystemUiFlag(
            activeValue = activeReaderSettings?.fullScreenMode,
            loadingValue = loadingReaderSettings?.fullScreenMode,
            initialValue = initialReaderSettings?.fullScreenMode,
        )
        val keepScreenOn = resolveReaderSystemUiFlag(
            activeValue = activeReaderSettings?.keepScreenOn,
            loadingValue = loadingReaderSettings?.keepScreenOn,
            initialValue = initialReaderSettings?.keepScreenOn,
        )

        SystemUIController(
            fullScreenMode = fullScreenMode,
            keepScreenOn = resolveReaderKeepScreenOn(
                keepScreenOn = keepScreenOn,
                ttsKeepScreenOnDuringPlayback = activeReaderSettings?.ttsKeepScreenOnDuringPlayback == true,
                ttsPlaybackState = (currentState as? NovelReaderScreenModel.State.Success)
                    ?.ttsUiState
                    ?.playbackState
                    ?: NovelTtsPlaybackState.IDLE,
            ),
            showReaderUi = showReaderUi,
        )

        val loadingBackdropColor = loadingReaderSettings
            ?.let {
                resolveNovelReaderBackdropColor(
                    it,
                    isSystemDark =
                    MaterialTheme.colorScheme.background.luminance() < 0.5f,
                )
            }
            ?: initialBackdropColor
            ?: MaterialTheme.colorScheme.background
        val activeBackdropColor = when (currentState) {
            is NovelReaderScreenModel.State.Loading -> loadingBackdropColor
            is NovelReaderScreenModel.State.Success -> initialBackdropColor ?: loadingBackdropColor
            is NovelReaderScreenModel.State.Error -> null
        }

        SideEffect {
            NovelReaderBackdropSession.update(activeBackdropColor)
        }

        when (currentState) {
            is NovelReaderScreenModel.State.Loading -> Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(loadingBackdropColor),
            ) {
                loadingReaderSettings?.let { settings ->
                    NovelReaderLoadingBackdrop(
                        settings = settings,
                        fallbackBackdropColor = loadingBackdropColor,
                    )
                }
                LoadingScreen()
            }
            is NovelReaderScreenModel.State.Error -> {
                val message = currentState.message ?: stringResource(MR.strings.unknown_error)
                EmptyScreen(
                    message = message,
                    actions = persistentListOf(
                        EmptyScreenAction(
                            stringRes = MR.strings.action_retry,
                            icon = Icons.Outlined.Refresh,
                            onClick = screenModel::retryCurrentChapter,
                        ),
                    ),
                )
            }
            is NovelReaderScreenModel.State.Success -> {
                val successState = currentState
                var isExiting by remember { mutableStateOf(false) }
                val exitReader: () -> Unit = {
                    if (!isExiting) {
                        isExiting = true
                        coroutineScope.launch {
                            var completedNormally = false
                            try {
                                // Leaving the reader is a flush point: the debounced book position
                                // is written through before this screen goes away.
                                screenModel.flushBookModeProgress()
                                screenModel.persistCurrentChapterExitState()
                                // A true exit (unlike an internal chapter replace) ends playback:
                                // the session goes IDLE, which is the emission the foreground
                                // service self-stops on. Without it the service, media session
                                // and an ongoing "playing" notification outlive the dead engine.
                                screenModel.stopTtsPlaybackAndAwait()
                                completedNormally = true
                            } finally {
                                isExiting = false
                            }
                            if (completedNormally) {
                                navigator.pop()
                            }
                        }
                    }
                }
                BackHandler {
                    if (showReaderUi) {
                        showReaderUi = false
                    } else {
                        exitReader()
                    }
                }
                DisposableEffect(screenModel, successState.readerSettings.ttsEnabled) {
                    var isBound = false
                    val connection = object : ServiceConnection {
                        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
                            val binder = service as? NovelTtsPlaybackService.LocalBinder ?: return
                            ttsPlaybackService = binder.service().also { playbackService ->
                                playbackService.bindRuntime(screenModel.createTtsPlaybackServiceRuntime())
                            }
                        }

                        override fun onServiceDisconnected(name: ComponentName?) {
                            ttsPlaybackService = null
                        }
                    }

                    if (successState.readerSettings.ttsEnabled) {
                        val serviceIntent = Intent(context, NovelTtsPlaybackService::class.java)
                        context.bindService(serviceIntent, connection, Context.BIND_AUTO_CREATE)
                        isBound = true
                    }

                    onDispose {
                        if (isBound) {
                            runCatching { context.unbindService(connection) }
                            ttsPlaybackService = null
                        }
                    }
                }
                var hadActiveTtsPlayback by remember(screenModel) { mutableStateOf(false) }
                DisposableEffect(
                    screenModel,
                    successState.ttsUiState.playbackState,
                    successState.readerSettings.ttsEnabled,
                ) {
                    val shouldRunService =
                        successState.readerSettings.ttsEnabled &&
                            (
                                successState.ttsUiState.playbackState == NovelTtsPlaybackState.PLAYING ||
                                    successState.ttsUiState.playbackState == NovelTtsPlaybackState.PAUSED
                                )
                    val serviceIntent = Intent(context, NovelTtsPlaybackService::class.java)
                    if (shouldRunService) {
                        hadActiveTtsPlayback = true
                        runCatching { ContextCompat.startForegroundService(context, serviceIntent) }
                            .onFailure { error ->
                                logcat(LogPriority.WARN) {
                                    "Failed to start TTS foreground service: $error"
                                }
                            }
                    } else if (
                        hadActiveTtsPlayback &&
                        !NovelReaderTtsChapterHandoffPolicy.hasAnyPendingRestore()
                    ) {
                        hadActiveTtsPlayback = false
                        context.stopService(serviceIntent)
                        androidx.core.app.NotificationManagerCompat.from(context)
                            .cancel(eu.kanade.tachiyomi.data.notification.Notifications.ID_NOVEL_TTS_PLAYBACK)
                    }
                    onDispose { }
                }
                DisposableEffect(successState.readerSettings.ttsEnabled) {
                    onDispose {
                        if (!successState.readerSettings.ttsEnabled) {
                            context.stopService(Intent(context, NovelTtsPlaybackService::class.java))
                        }
                    }
                }
                val chapterHighlightsFlow = remember(successState.chapter.id) {
                    screenModel.subscribeChapterHighlights(successState.chapter.id)
                }
                val novelHighlightItemsFlow = remember {
                    screenModel.subscribeNovelHighlightItems()
                }
                val defaultHighlightColor by remember {
                    screenModel.defaultHighlightColorChanges()
                }.collectAsState(initial = screenModel.getDefaultHighlightColor())
                val chapterHighlightsForPainting by chapterHighlightsFlow.collectAsState(initial = emptyList())
                CompositionLocalProvider(LocalNovelChapterHighlights provides chapterHighlightsForPainting) {
                    NovelReaderScreen(
                        rawState = successState,
                        showReaderUi = showReaderUi,
                        bookEngineSpine = screenModel.bookEngineSpine,
                        bookInitialLocation = screenModel.bookEngineLocation,
                        bookSeekRequest = screenModel.bookSeekRequests.collectAsState().value,
                        bookWindow = screenModel.bookWindow.collectAsState().value,
                        chapterHighlights = chapterHighlightsFlow,
                        highlightItems = novelHighlightItemsFlow,
                        defaultHighlightColor = defaultHighlightColor,
                        actions = NovelReaderScreenActions(
                            nativeBookBlocksForSection = screenModel::nativeBookBlocksForSection,
                            onSetShowReaderUi = { showReaderUi = it },
                            onOpenBottomSheet = screenModel::loadFullChapterOrderList,
                            onBack = exitReader,
                            onReadingProgress = screenModel::updateReadingProgressForChapter,
                            onSeekBookModeProgress = screenModel::seekBookModeToProgress,
                            onToggleBookmark = screenModel::toggleChapterBookmark,
                            onOpenDictionaryHistory = { navigator.push(NovelDictionaryHistoryScreen()) },
                            onStartGeminiTranslation = screenModel::startGeminiTranslation,
                            onStartGeminiTranslationForProfile = screenModel::startGeminiTranslationForProfile,
                            onClearSuppressedGeminiCompletion = screenModel::clearSuppressedGeminiCompletion,
                            onStopGeminiTranslation = screenModel::stopGeminiTranslation,
                            onToggleGeminiTranslationVisibility = screenModel::toggleGeminiTranslationVisibility,
                            onClearGeminiTranslation = screenModel::clearGeminiTranslation,
                            onClearGeminiTranslationForSwitch = screenModel::clearGeminiTranslationForSwitch,
                            onClearAllGeminiTranslationCache = screenModel::clearAllGeminiTranslationCache,
                            onAddAiTranslationLog = screenModel::addAiTranslationLog,
                            onClearGeminiLogs = screenModel::clearGeminiLogs,
                            onSetGeminiApiKey = screenModel::setGeminiApiKey,
                            onSetGeminiModel = screenModel::setGeminiModel,
                            onRefreshGeminiModels = screenModel::refreshGeminiModels,
                            onSetGeminiBatchSize = screenModel::setGeminiBatchSize,
                            onSetGeminiConcurrency = screenModel::setGeminiConcurrency,
                            onSetGeminiRelaxedMode = screenModel::setGeminiRelaxedMode,
                            onSetGeminiDisableCache = screenModel::setGeminiDisableCache,
                            onSetGeminiReasoningEffort = screenModel::setGeminiReasoningEffort,
                            onSetGeminiBudgetTokens = screenModel::setGeminiBudgetTokens,
                            onSetGeminiTemperature = screenModel::setGeminiTemperature,
                            onSetGeminiTopP = screenModel::setGeminiTopP,
                            onSetGeminiTopK = screenModel::setGeminiTopK,
                            onSetGeminiPromptMode = screenModel::setGeminiPromptMode,
                            onSetGeminiSourceLang = screenModel::setGeminiSourceLang,
                            onSetGeminiTargetLang = screenModel::setGeminiTargetLang,
                            onSetGeminiStylePreset = screenModel::setGeminiStylePreset,
                            onSetGeminiEnabledPromptModifiers = screenModel::setGeminiEnabledPromptModifiers,
                            onSetGeminiCustomPromptModifier = screenModel::setGeminiCustomPromptModifier,
                            onSetGeminiAutoTranslateEnglishSource = screenModel::setGeminiAutoTranslateEnglishSource,
                            onSetGeminiPrefetchNextChapterTranslation =
                            screenModel::setGeminiPrefetchNextChapterTranslation,
                            onSetGeminiPrivateUnlocked = screenModel::setGeminiPrivateUnlocked,
                            onSetGeminiPrivatePythonLikeMode = screenModel::setGeminiPrivatePythonLikeMode,
                            onSetTranslationProvider = screenModel::setTranslationProvider,
                            onSetOpenRouterBaseUrl = screenModel::setOpenRouterBaseUrl,
                            onSetOpenRouterApiKey = screenModel::setOpenRouterApiKey,
                            onSetOpenRouterModel = screenModel::setOpenRouterModel,
                            onRefreshOpenRouterModels = screenModel::refreshOpenRouterModels,
                            onTestOpenRouterConnection = screenModel::testOpenRouterConnection,
                            onSetDeepSeekBaseUrl = screenModel::setDeepSeekBaseUrl,
                            onSetDeepSeekApiKey = screenModel::setDeepSeekApiKey,
                            onSetDeepSeekModel = screenModel::setDeepSeekModel,
                            onRefreshDeepSeekModels = screenModel::refreshDeepSeekModels,
                            onTestDeepSeekConnection = screenModel::testDeepSeekConnection,
                            onSetMistralBaseUrl = screenModel::setMistralBaseUrl,
                            onSetMistralApiKey = screenModel::setMistralApiKey,
                            onSetMistralModel = screenModel::setMistralModel,
                            onRefreshMistralModels = screenModel::refreshMistralModels,
                            onTestMistralConnection = screenModel::testMistralConnection,
                            onSetNvidiaBaseUrl = screenModel::setNvidiaBaseUrl,
                            onSetNvidiaApiKey = screenModel::setNvidiaApiKey,
                            onSetNvidiaModel = screenModel::setNvidiaModel,
                            onRefreshNvidiaModels = screenModel::refreshNvidiaModels,
                            onTestNvidiaConnection = screenModel::testNvidiaConnection,
                            onSetOllamaCloudBaseUrl = screenModel::setOllamaCloudBaseUrl,
                            onSetOllamaCloudApiKey = screenModel::setOllamaCloudApiKey,
                            onSetOllamaCloudModel = screenModel::setOllamaCloudModel,
                            onRefreshOllamaCloudModels = screenModel::refreshOllamaCloudModels,
                            onTestOllamaCloudConnection = screenModel::testOllamaCloudConnection,
                            onStartGoogleTranslation = screenModel::startGoogleTranslation,
                            onStopGoogleTranslation = screenModel::stopGoogleTranslation,
                            onResumeGoogleTranslation = screenModel::resumeGoogleTranslation,
                            onToggleGoogleTranslationVisibility = screenModel::toggleGoogleTranslationVisibility,
                            onClearGoogleTranslation = screenModel::clearGoogleTranslation,
                            onSetGoogleTranslationEnabled = screenModel::setGoogleTranslationEnabled,
                            onSetGoogleTranslationAutoStart = screenModel::setGoogleTranslationAutoStart,
                            onSetGoogleTranslationSourceLang = screenModel::setGoogleTranslationSourceLang,
                            onSetGoogleTranslationTargetLang = screenModel::setGoogleTranslationTargetLang,
                            onToggleTtsPlayback = screenModel::toggleTtsPlayback,
                            onStopTtsPlayback = screenModel::stopTtsPlayback,
                            onSkipPreviousTts = screenModel::skipToPreviousTtsSegment,
                            onSkipNextTts = screenModel::skipToNextTtsSegment,
                            onPauseTtsForManualNavigation = screenModel::pauseTtsForManualNavigation,
                            onSetTtsEnginePackage = screenModel::setTtsEnginePackage,
                            onSetTtsVoiceId = screenModel::setTtsVoiceId,
                            onSetTtsLocaleTag = screenModel::setTtsLocaleTag,
                            onSetTtsSpeechRate = screenModel::setTtsSpeechRate,
                            onSetTtsPitch = screenModel::setTtsPitch,
                            onDisableTts = screenModel::disableTts,
                            onPreviewTtsVoice = screenModel::previewTtsVoice,
                            onStopTtsVoicePreview = screenModel::stopTtsVoicePreview,
                            onSetTtsSleepTimer = screenModel::setTtsSleepTimer,
                            onSetTtsSleepTimerEndOfChapter = screenModel::setTtsSleepTimerEndOfChapter,
                            onSelectedTextSelectionChanged = screenModel::updateSelectedTextSelection,
                            onUpdateHighlight = screenModel::updateHighlight,
                            onDeleteHighlight = screenModel::deleteHighlight,
                            onDefaultHighlightColorChanged = screenModel::setDefaultHighlightColor,
                            onTranslateSelectedText = screenModel::translateSelectedText,
                            onRetrySelectedTextTranslation = screenModel::retrySelectedTextTranslation,
                            onDismissSelectedTextTranslation = screenModel::dismissSelectedTextTranslation,
                            onLookupSelectedTextDefinition = screenModel::lookupSelectedTextDefinition,
                            onRetryNovelDictionary = screenModel::retryNovelDictionary,
                            onDismissNovelDictionary = screenModel::dismissNovelDictionary,
                            onPlaySelectedTextPronunciation = screenModel::playSelectedTextPronunciation,
                            loadBookEngineDocument = screenModel::loadBookEngineDocument,
                            onBookEngineLocationChanged = screenModel::onBookEngineLocationChanged,
                            onBookSeekApplied = screenModel::onBookSeekApplied,
                            loadBookSectionHtml = screenModel::loadBookSectionHtml,
                            onBookModeScroll = screenModel::onBookModeScroll,
                            onBookModeRetrySection = screenModel::onBookModeRetrySection,
                            onPrepareWholeBook = screenModel::prepareWholeBook,
                            onPrepareAutoScrollHandoff = screenModel::prepareAutoScrollHandoff,
                            onConsumeAutoScrollHandoff = screenModel::consumeAutoScrollHandoffIfMatches,
                            onCancelAutoScrollHandoff = screenModel::cancelAutoScrollHandoff,
                            onRequestAutoScrollNextChapterPrefetch = screenModel::requestAutoScrollNextChapterPrefetch,
                            onOpenPreviousChapter = { previousChapterId ->
                                screenModel.clearPendingTtsChapterHandoff()
                                // In book mode the whole novel is one continuous document, so moving to
                                // the previous chapter only seeks within the book instead of replacing
                                // the reader screen.
                                if (successState.bookMode.isEnabled &&
                                    screenModel.onBookModeChapterSelected(previousChapterId)
                                ) {
                                    return@NovelReaderScreenActions
                                }
                                if (screenModel.isSeamlessChapterSwitchInProgress()) {
                                    return@NovelReaderScreenActions
                                }
                                // A seamless in-place switch keeps this screen and its live document
                                // alive, so the reader never shows the chapter loading screen.
                                NovelReaderChapterHandoffPolicy.markInternalChapterHandoff(
                                    NovelReaderPageReaderHandoffTarget.END,
                                )
                                if (screenModel.openChapterInPlace(previousChapterId)) {
                                    return@NovelReaderScreenActions
                                }
                                coroutineScope.launch {
                                    screenModel.persistCurrentChapterExitState()
                                    NovelReaderSystemUiSession.markInternalChapterReplace()
                                    NovelReaderChapterHandoffPolicy.markInternalChapterHandoff(
                                        NovelReaderPageReaderHandoffTarget.END,
                                    )
                                    navigator.replace(
                                        NovelReaderScreen(
                                            previousChapterId,
                                            sourceId = successState.novel.source,
                                            seriesId = seriesId,
                                        ),
                                    )
                                }
                            },
                            onOpenNextChapter = { nextChapterId ->
                                screenModel.clearPendingTtsChapterHandoff()
                                // In book mode the whole novel is one continuous document, so moving to
                                // the next chapter only seeks within the book instead of replacing the
                                // reader screen.
                                if (successState.bookMode.isEnabled &&
                                    screenModel.onBookModeChapterSelected(nextChapterId)
                                ) {
                                    return@NovelReaderScreenActions
                                }
                                if (screenModel.isSeamlessChapterSwitchInProgress()) {
                                    return@NovelReaderScreenActions
                                }
                                NovelReaderChapterHandoffPolicy.markInternalChapterHandoff(
                                    NovelReaderPageReaderHandoffTarget.START,
                                )
                                if (screenModel.openChapterInPlace(nextChapterId)) {
                                    return@NovelReaderScreenActions
                                }
                                coroutineScope.launch {
                                    screenModel.persistCurrentChapterExitState()
                                    NovelReaderSystemUiSession.markInternalChapterReplace()
                                    NovelReaderChapterHandoffPolicy.markInternalChapterHandoff(
                                        NovelReaderPageReaderHandoffTarget.START,
                                    )
                                    navigator.replace(
                                        NovelReaderScreen(
                                            nextChapterId,
                                            sourceId = successState.novel.source,
                                            seriesId = seriesId,
                                        ),
                                    )
                                }
                            },
                            onSyncTtsChapter = { targetChapterId ->
                                if (successState.bookMode.isEnabled) {
                                    return@NovelReaderScreenActions
                                }
                                if (screenModel.openChapterInPlaceForTts(targetChapterId)) {
                                    return@NovelReaderScreenActions
                                }
                                NovelReaderTtsChapterHandoffPolicy.markPendingRestore(targetChapterId)
                                coroutineScope.launch {
                                    screenModel.persistCurrentChapterExitState()
                                    NovelReaderSystemUiSession.markInternalChapterReplace()
                                    NovelReaderChapterHandoffPolicy.markInternalChapterHandoff(
                                        NovelReaderPageReaderHandoffTarget.START,
                                    )
                                    navigator.replace(
                                        NovelReaderScreen(
                                            targetChapterId,
                                            sourceId = successState.novel.source,
                                            seriesId = seriesId,
                                        ),
                                    )
                                }
                            },
                            onOpenChapter = { chapterId ->
                                screenModel.clearPendingTtsChapterHandoff()
                                // In book mode the whole novel is one continuous document, so jumping to a
                                // chapter only moves the reading position instead of reloading the screen.
                                if (successState.bookMode.isEnabled &&
                                    screenModel.onBookModeChapterSelected(chapterId)
                                ) {
                                    return@NovelReaderScreenActions
                                }
                                if (chapterId == successState.chapter.id ||
                                    screenModel.isSeamlessChapterSwitchInProgress()
                                ) {
                                    return@NovelReaderScreenActions
                                }
                                NovelReaderChapterHandoffPolicy.markInternalChapterHandoff(
                                    NovelReaderPageReaderHandoffTarget.START,
                                )
                                if (screenModel.openChapterInPlace(chapterId)) {
                                    return@NovelReaderScreenActions
                                }
                                coroutineScope.launch {
                                    screenModel.persistCurrentChapterExitState()
                                    NovelReaderSystemUiSession.markInternalChapterReplace()
                                    NovelReaderChapterHandoffPolicy.markInternalChapterHandoff(
                                        NovelReaderPageReaderHandoffTarget.START,
                                    )
                                    navigator.replace(
                                        NovelReaderScreen(
                                            chapterId,
                                            sourceId = successState.novel.source,
                                            seriesId = seriesId,
                                        ),
                                    )
                                }
                            },
                            onDownloadChapter = { chapterId ->
                                coroutineScope.launch {
                                    screenModel.downloadChapter(chapterId)
                                }
                            },
                        ),
                    )
                }
                successState.finaleState?.let { finaleState ->
                    NovelFinaleOverlay(
                        state = finaleState,
                        reducedMotion = eu.kanade.presentation.theme.AuroraTheme.colors.isEInk,
                        onBackToNovel = {
                            screenModel.clearFinale()
                            exitReader()
                        },
                        onStay = screenModel::clearFinale,
                    )
                }
                if (successState.finaleState == null) {
                    successState.seriesInterstitialState?.let { seriesInterstitialState ->
                        val continueAction: (() -> Unit)? = seriesInterstitialState.nextNovel?.let { nextNovel ->
                            seriesInterstitialState.nextChapterId?.let { nextChapterId ->
                                {
                                    coroutineScope.launch {
                                        screenModel.persistCurrentChapterExitState()
                                        screenModel.clearSeriesInterstitial()
                                        NovelReaderSystemUiSession.markInternalChapterReplace()
                                        NovelReaderChapterHandoffPolicy.markInternalChapterHandoff(
                                            NovelReaderPageReaderHandoffTarget.START,
                                        )
                                        navigator.replace(
                                            NovelReaderScreen(
                                                nextChapterId,
                                                sourceId = nextNovel.source,
                                                seriesId = seriesId,
                                            ),
                                        )
                                    }
                                }
                            }
                        }
                        SeriesInterstitialOverlay(
                            state = seriesInterstitialState,
                            onBackToSeries = {
                                screenModel.clearSeriesInterstitial()
                                exitReader()
                            },
                            onContinue = continueAction,
                            onDismissRequest = screenModel::clearSeriesInterstitial,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NovelReaderLoadingBackdrop(
    settings: eu.kanade.tachiyomi.ui.reader.novel.setting.NovelReaderSettings,
    fallbackBackdropColor: Color,
) {
    val safeSettings = remember(settings) {
        settings.copy(
            theme = safeEnum(settings.theme, NovelReaderTheme.SYSTEM),
            appearanceMode = safeEnum(settings.appearanceMode, NovelReaderAppearanceMode.THEME),
            backgroundSource = safeEnum(settings.backgroundSource, NovelReaderBackgroundSource.PRESET),
            backgroundTexture = safeEnum(settings.backgroundTexture, NovelReaderBackgroundTexture.NONE),
            textAlign = safeEnum(settings.textAlign, TextAlign.SOURCE),
            pageTransitionStyle = safeEnum(settings.pageTransitionStyle, NovelPageTransitionStyle.SLIDE),
            bookFlipAnimationSpeed = safeEnum(settings.bookFlipAnimationSpeed, NovelBookFlipAnimationSpeed.SLOW),
            pageTurnSpeed = safeEnum(settings.pageTurnSpeed, NovelPageTurnSpeed.NORMAL),
            pageTurnIntensity = safeEnum(settings.pageTurnIntensity, NovelPageTurnIntensity.MEDIUM),
            pageTurnShadowIntensity = safeEnum(settings.pageTurnShadowIntensity, NovelPageTurnShadowIntensity.MEDIUM),
            pageTurnActivationZone = safeEnum(settings.pageTurnActivationZone, NovelPageTurnActivationZone.WIDE),
            translationProvider = safeEnum(settings.translationProvider, NovelTranslationProvider.GEMINI),
            geminiPromptMode = safeEnum(settings.geminiPromptMode, GeminiPromptMode.ADULT_18),
            geminiStylePreset = safeEnum(settings.geminiStylePreset, NovelTranslationStylePreset.PROFESSIONAL),
            ttsHighlightMode = safeEnum(settings.ttsHighlightMode, NovelTtsHighlightMode.AUTO),
        )
    }
    val isEInkMode = AuroraTheme.colors.isEInk
    val isBackgroundMode = safeSettings.appearanceMode == NovelReaderAppearanceMode.BACKGROUND

    if (!isBackgroundMode) {
        val themeBackground = if (isEInkMode) AuroraTheme.colors.background else fallbackBackdropColor
        val activeTexture = if (isEInkMode) NovelReaderBackgroundTexture.NONE else safeSettings.backgroundTexture
        val activeOled = !isEInkMode && safeSettings.oledEdgeGradient == true
        val isDark = if (isEInkMode) {
            AuroraTheme.colors.isDark
        } else {
            when (safeSettings.theme) {
                NovelReaderTheme.SYSTEM -> MaterialTheme.colorScheme.background.luminance() < 0.5f
                NovelReaderTheme.DARK -> true
                NovelReaderTheme.LIGHT -> false
            }
        }
        NovelAtmosphereBackground(
            backgroundColor = themeBackground,
            backgroundTexture = activeTexture,
            nativeTextureStrengthPercent = safeSettings.nativeTextureStrengthPercent,
            oledEdgeGradient = activeOled,
            isDarkTheme = isDark,
            pageEdgeShadow = safeSettings.pageEdgeShadow,
            pageEdgeShadowAlpha = safeSettings.pageEdgeShadowAlpha,
            backgroundImageModel = null,
        )
        return
    }

    val context = LocalContext.current
    val customBackgroundItems = remember(context) {
        readNovelReaderCustomBackgroundItems(context)
    }

    val customBackgroundExists = remember(
        safeSettings.customBackgroundId,
        safeSettings.customBackgroundPath,
        customBackgroundItems,
    ) {
        val selectedPathFromCatalog = customBackgroundItems
            .firstOrNull { it.id == safeSettings.customBackgroundId }
            ?.absolutePath
        val candidatePath = selectedPathFromCatalog ?: safeSettings.customBackgroundPath
        candidatePath.isNotBlank() && File(candidatePath).exists()
    }
    val backgroundSelection = remember(
        safeSettings.backgroundSource,
        safeSettings.backgroundPresetId,
        safeSettings.customBackgroundId,
        safeSettings.customBackgroundPath,
        customBackgroundItems,
        customBackgroundExists,
    ) {
        resolveReaderBackgroundSelection(
            backgroundSource = safeSettings.backgroundSource,
            backgroundPresetId = safeSettings.backgroundPresetId,
            customBackgroundId = safeSettings.customBackgroundId,
            customBackgroundItems = customBackgroundItems,
            customBackgroundPath = safeSettings.customBackgroundPath,
            customBackgroundExists = customBackgroundExists,
        )
    }
    val backgroundColor = if (isEInkMode) {
        AuroraTheme.colors.background
    } else {
        remember(backgroundSelection) {
            resolveReaderBackgroundBackdropColor(backgroundSelection)
        }
    }
    val backgroundImageModel = if (isEInkMode) {
        null
    } else {
        remember(backgroundSelection) {
            resolveReaderBackgroundImageModel(backgroundSelection)
        }
    }

    NovelAtmosphereBackground(
        backgroundColor = backgroundColor,
        backgroundTexture = NovelReaderBackgroundTexture.NONE,
        nativeTextureStrengthPercent = safeSettings.nativeTextureStrengthPercent,
        oledEdgeGradient = false,
        isDarkTheme = backgroundColor.luminance() < 0.5f,
        pageEdgeShadow = safeSettings.pageEdgeShadow,
        pageEdgeShadowAlpha = safeSettings.pageEdgeShadowAlpha,
        backgroundImageModel = backgroundImageModel,
    )
}
