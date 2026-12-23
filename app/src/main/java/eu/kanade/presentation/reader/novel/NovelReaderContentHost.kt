package eu.kanade.presentation.reader.novel

import android.content.Context
import android.os.SystemClock
import android.text.TextPaint
import android.util.Log
import android.view.GestureDetector
import android.view.KeyEvent
import android.view.MotionEvent
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.TextView
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SettingsVoice
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.surfaceColorAtElevation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import coil3.compose.AsyncImage
import com.tadami.aurora.BuildConfig
import eu.kanade.domain.easteregg.lattice.LatticeCarrier
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.domain.ui.model.EInkProfile
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.easteregg.lattice.LatticeCarrierSlot
import eu.kanade.presentation.library.novel.quotes.NovelQuoteCardShareSheet
import eu.kanade.presentation.reader.DisplayRefreshHost
import eu.kanade.presentation.reader.components.AutoScrollActionFab
import eu.kanade.presentation.theme.AuroraTheme
import eu.kanade.tachiyomi.data.coil.NovelReaderRefererImage
import eu.kanade.tachiyomi.source.novel.NovelPluginImage
import eu.kanade.tachiyomi.source.novel.NovelPluginImageResolver
import eu.kanade.tachiyomi.source.novel.NovelSiteSource
import eu.kanade.tachiyomi.ui.reader.novel.BookSeekRequest
import eu.kanade.tachiyomi.ui.reader.novel.NovelBlockAnchor
import eu.kanade.tachiyomi.ui.reader.novel.NovelBookEngineFlow
import eu.kanade.tachiyomi.ui.reader.novel.NovelBookLocation
import eu.kanade.tachiyomi.ui.reader.novel.NovelBookSpine
import eu.kanade.tachiyomi.ui.reader.novel.NovelBookWindowState
import eu.kanade.tachiyomi.ui.reader.novel.NovelReaderScreenModel
import eu.kanade.tachiyomi.ui.reader.novel.NovelRichContentBlock
import eu.kanade.tachiyomi.ui.reader.novel.NovelSelectedTextRenderer
import eu.kanade.tachiyomi.ui.reader.novel.NovelSelectedTextSelection
import eu.kanade.tachiyomi.ui.reader.novel.encodeNativeScrollProgress
import eu.kanade.tachiyomi.ui.reader.novel.encodePageReaderProgress
import eu.kanade.tachiyomi.ui.reader.novel.encodeWebScrollProgressPercent
import eu.kanade.tachiyomi.ui.reader.novel.setting.GeminiPromptMode
import eu.kanade.tachiyomi.ui.reader.novel.setting.NovelAutoScrollChapterEndBehavior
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
import eu.kanade.tachiyomi.ui.reader.novel.setting.NovelReaderTapZoneAction
import eu.kanade.tachiyomi.ui.reader.novel.setting.NovelReaderTheme
import eu.kanade.tachiyomi.ui.reader.novel.setting.NovelTranslationProvider
import eu.kanade.tachiyomi.ui.reader.novel.setting.NovelTranslationStylePreset
import eu.kanade.tachiyomi.ui.reader.novel.setting.NovelTtsHighlightMode
import eu.kanade.tachiyomi.ui.reader.novel.setting.TextAlign
import eu.kanade.tachiyomi.ui.reader.novel.setting.parseNovelReaderTapZoneActions
import eu.kanade.tachiyomi.ui.reader.novel.setting.resolveConfiguredNovelReaderTapAction
import eu.kanade.tachiyomi.ui.reader.novel.tts.NativeScrollTtsNavigationAdapter
import eu.kanade.tachiyomi.ui.reader.novel.tts.NativeScrollTtsNavigator
import eu.kanade.tachiyomi.ui.reader.novel.tts.NovelTtsNavigationAnchor
import eu.kanade.tachiyomi.ui.reader.novel.tts.NovelTtsPageReaderPosition
import eu.kanade.tachiyomi.ui.reader.novel.tts.NovelTtsPageSlice
import eu.kanade.tachiyomi.ui.reader.novel.tts.NovelTtsPlaybackStartRequest
import eu.kanade.tachiyomi.ui.reader.novel.tts.PageReaderTtsNavigationAdapter
import eu.kanade.tachiyomi.ui.reader.novel.tts.PageReaderTtsNavigator
import eu.kanade.tachiyomi.ui.reader.novel.tts.WebViewTtsNavigationAdapter
import eu.kanade.tachiyomi.ui.reader.novel.tts.WebViewTtsNavigator
import eu.kanade.tachiyomi.ui.reader.novel.tts.resolvePlainPageReaderTtsAnchors
import eu.kanade.tachiyomi.ui.reader.setting.ReaderPreferences
import eu.kanade.tachiyomi.ui.webview.WebViewActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import tachiyomi.domain.book.novel.model.NovelHighlight
import tachiyomi.domain.book.novel.model.NovelHighlightWithChapter
import tachiyomi.domain.source.novel.service.NovelSourceManager
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.AppHaptics
import tachiyomi.presentation.core.util.LocalAppHaptics
import tachiyomi.presentation.core.util.collectAsState
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.io.ByteArrayInputStream
import java.io.File
import java.util.concurrent.atomic.AtomicReference
import kotlin.coroutines.resume
import kotlin.math.abs
import kotlin.math.roundToInt
import androidx.compose.runtime.collectAsState as androidxCollectAsState

@Suppress("ktlint:standard:max-line-length", "UNNECESSARY_SAFE_CALL", "USELESS_ELVIS")
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun NovelReaderContentHost(
    rawState: NovelReaderScreenModel.State.Success,
    showReaderUi: Boolean,
    bookEngineSpine: NovelBookSpine = NovelBookSpine.EMPTY,
    // Where the book opens. The renderer owns the position afterwards: it is never pushed back down.
    bookInitialLocation: NovelBookLocation = NovelBookLocation.START,
    // Explicit move requested by the core (resume, seek bar, chapter picker, TTS, search).
    bookSeekRequest: BookSeekRequest? = null,
    bookWindow: NovelBookWindowState = NovelBookWindowState.EMPTY,
    chapterHighlights: Flow<List<NovelHighlight>> = emptyFlow(),
    // Novel-wide highlight items (joined with chapter names) for the panel/quotes surfaces.
    highlightItems: Flow<List<NovelHighlightWithChapter>> = emptyFlow(),
    defaultHighlightColor: Long = 0L,
    actions: NovelReaderScreenActions,
) {
    val onReadingProgress = actions.onReadingProgress
    val onSeekBookModeProgress = actions.onSeekBookModeProgress
    val onStartGeminiTranslation = actions.onStartGeminiTranslation
    val onStartGeminiTranslationForProfile = actions.onStartGeminiTranslationForProfile
    val onStopGeminiTranslation = actions.onStopGeminiTranslation
    val onToggleGeminiTranslationVisibility = actions.onToggleGeminiTranslationVisibility
    val onStartGoogleTranslation = actions.onStartGoogleTranslation
    val onStopGoogleTranslation = actions.onStopGoogleTranslation
    val onToggleGoogleTranslationVisibility = actions.onToggleGoogleTranslationVisibility
    val onPauseTtsForManualNavigation = actions.onPauseTtsForManualNavigation
    val onOpenPreviousChapter = actions.onOpenPreviousChapter
    val onOpenNextChapter = actions.onOpenNextChapter
    val onSyncTtsChapter = actions.onSyncTtsChapter ?: actions.onOpenNextChapter
    val onPrepareAutoScrollHandoff = actions.onPrepareAutoScrollHandoff
    val onConsumeAutoScrollHandoff = actions.onConsumeAutoScrollHandoff
    val onCancelAutoScrollHandoff = actions.onCancelAutoScrollHandoff
    val onRequestAutoScrollNextChapterPrefetch = actions.onRequestAutoScrollNextChapterPrefetch
    val onSetShowReaderUi = actions.onSetShowReaderUi
    val onSelectedTextSelectionChanged = actions.onSelectedTextSelectionChanged
    val sanitizedSettings = remember(rawState.readerSettings) {
        sanitizeNovelReaderSettings(rawState.readerSettings)
    }
    val state = remember(rawState, sanitizedSettings) {
        rawState.copy(readerSettings = sanitizedSettings)
    }
    val isBookMode = state.bookMode.isEnabled
    // Sub-object selectors: derivedStateOf prevents recomposition of translation/gemini
    // panels when unrelated state (scroll progress) changes.
    val readerSettings by remember(state) { derivedStateOf { state.readerSettings } }
    val geminiTranslation by remember(state) { derivedStateOf { state.geminiTranslation } }
    val googleTranslation by remember(state) { derivedStateOf { state.googleTranslation } }
    val aiProviders by remember(state) { derivedStateOf { state.aiProviders } }
    val progress by remember(state) { derivedStateOf { state.progress } }

    var showSettings by remember { mutableStateOf(false) }
    var showChapterList by remember { mutableStateOf(false) }
    var showTtsBehaviorSettings by remember { mutableStateOf(false) }
    var selectedTextSelectionSessionId by remember(state.chapter.id) {
        mutableIntStateOf(0)
    }
    val appHaptics = LocalAppHaptics.current
    val ttsPlacement = remember(state.readerSettings.ttsEnabled) {
        resolveNovelReaderTtsSettingsPlacementSnapshot(state.readerSettings.ttsEnabled)
    }
    LaunchedEffect(ttsPlacement.showFooterEntry) {
        if (!ttsPlacement.showFooterEntry) {
            showTtsBehaviorSettings = false
        }
    }
    val hasCustomWebCode = state.readerSettings.customCSS.isNotBlank() ||
        state.readerSettings.customJS.isNotBlank()
    var lastCustomJsError by remember { mutableStateOf<String?>(null) }
    var customJsRunNonce by remember { mutableIntStateOf(0) }
    LaunchedEffect(state.readerSettings.customJS) {
        if (state.readerSettings.customJS.isBlank()) {
            lastCustomJsError = null
        }
    }
    val onCustomJsStatusCallback: (Boolean, String?) -> Unit = remember {
        { ok, errorMessage ->
            lastCustomJsError = if (ok) null else errorMessage?.takeIf { it.isNotBlank() }
        }
    }
    // A seamless in-place chapter switch reuses this composition, so the renderer that is already
    // mounted must not change while the chapter content is swapped: detaching the reader WebView in
    // the same pass that mounts the native lazy list makes Android restart a focus search from the
    // window root, and Compose then disposes lazy subcompositions in the middle of that layout pass
    // ("Cannot start a writer when another writer is pending"). Keep the mounted renderer until the
    // reader screen itself is recreated or the reader settings change.
    val mountedReaderRenderer = remember { arrayOfNulls<Boolean>(1) }
    val mountedRendererSwitchToken = remember { longArrayOf(state.seamlessSwitchToken) }
    val settingsRoutingKey = remember(
        state.readerSettings.preferWebViewRenderer,
        state.readerSettings.richNativeRendererExperimental,
        state.readerSettings.pageReader,
        hasCustomWebCode,
        isBookMode,
    ) {
        listOf(
            state.readerSettings.preferWebViewRenderer,
            state.readerSettings.richNativeRendererExperimental,
            state.readerSettings.pageReader,
            hasCustomWebCode,
            isBookMode,
        )
    }
    val mountedSettingsRoutingKey = remember { arrayOf<Any?>(settingsRoutingKey) }
    val settingsRoutingChanged = mountedSettingsRoutingKey[0] != settingsRoutingKey
    val seamlessRendererSwap = mountedReaderRenderer[0] != null &&
        !settingsRoutingChanged &&
        state.seamlessSwitchToken != mountedRendererSwitchToken[0]
    var requestedShowWebView by remember(
        state.chapter.id,
        state.readerSettings.preferWebViewRenderer,
        state.readerSettings.richNativeRendererExperimental,
        state.readerSettings.pageReader,
        state.contentBlocks.size,
        state.richContentUnsupportedFeaturesDetected,
        hasCustomWebCode,
        isBookMode,
    ) {
        val resolvedShowWebView = shouldStartInWebView(
            preferWebViewRenderer = state.readerSettings.preferWebViewRenderer,
            richNativeRendererExperimentalEnabled = state.readerSettings.richNativeRendererExperimental,
            pageReaderEnabled = state.readerSettings.pageReader,
            contentBlocksCount = state.contentBlocks.size,
            richContentUnsupportedFeaturesDetected = state.richContentUnsupportedFeaturesDetected,
            bookModeEnabled = isBookMode,
            hasCustomStylesOrScripts = hasCustomWebCode,
        )
        mutableStateOf(
            if (seamlessRendererSwap) {
                mountedReaderRenderer[0] ?: resolvedShowWebView
            } else {
                resolvedShowWebView
            },
        )
    }
    val nextSelectedTextSelectionSessionId = remember(state.chapter.id) {
        {
            selectedTextSelectionSessionId += 1
            selectedTextSelectionSessionId.toLong()
        }
    }
    LaunchedEffect(
        state.chapter.id,
        state.readerSettings.preferWebViewRenderer,
        state.readerSettings.richNativeRendererExperimental,
        state.readerSettings.pageReader,
        state.contentBlocks.size,
        state.richContentUnsupportedFeaturesDetected,
        hasCustomWebCode,
        isBookMode,
    ) {
        mountedSettingsRoutingKey[0] = settingsRoutingKey
        // Never flip the mounted renderer as part of a seamless chapter swap (see comment above).
        if (seamlessRendererSwap) return@LaunchedEffect
        requestedShowWebView = syncShowWebViewWithReaderSettings(
            currentShowWebView = requestedShowWebView,
            preferWebViewRenderer = state.readerSettings.preferWebViewRenderer,
            richNativeRendererExperimentalEnabled = state.readerSettings.richNativeRendererExperimental,
            pageReaderEnabled = state.readerSettings.pageReader,
            contentBlocksCount = state.contentBlocks.size,
            richContentUnsupportedFeaturesDetected = state.richContentUnsupportedFeaturesDetected,
            bookModeEnabled = isBookMode,
            hasCustomStylesOrScripts = hasCustomWebCode,
        )
    }
    val readerPreferences = remember { Injekt.get<NovelReaderPreferences>() }
    // Opt-in experimental chapter handoff: respects per-source overrides resolved into readerSettings.
    val seamlessChapterTransitionEnabled = state.readerSettings.seamlessChapterTransition
    val displayRefreshPreferences = remember { Injekt.get<ReaderPreferences>() }
    val uiPreferences = remember { Injekt.get<UiPreferences>() }
    val flashOnPageChange by displayRefreshPreferences.flashOnPageChange().collectAsState()
    val eInkProfile by uiPreferences.eInkProfile().collectAsState()
    val displayRefreshHost = remember { DisplayRefreshHost() }
    val sourceId = state.novel.source
    // Reactive on purpose: toggling "For this source" in the settings dialog must immediately
    // redirect the auto-scroll preference writer below. A remember(sourceId) snapshot went stale
    // for the whole session, writing per-source changes into the global prefs (and recreating a
    // just-deleted override through updateSourceOverride's empty-default branch).
    val hasSourceOverrideFlow = remember(sourceId) {
        readerPreferences.sourceOverrides().changes().map { it.containsKey(sourceId) }
    }
    val hasSourceOverride by hasSourceOverrideFlow.androidxCollectAsState(
        initial = readerPreferences.getSourceOverride(sourceId) != null,
    )
    val documentOwnerKey: Any = if (isBookMode) {
        "book-${state.novel.id}"
    } else {
        state.chapter.id
    }
    // Viewport dimensions belong to the host container, not the chapter ID; resetting them on
    // seamless in-place chapter switches leaves IntSize.Zero active if onSizeChanged does not fire.
    var pageViewportSize by remember { mutableStateOf(IntSize.Zero) }
    var hasCompletedInitialReaderLayout by remember { mutableStateOf(false) }
    val autoScrollHandoff = remember(documentOwnerKey) {
        onConsumeAutoScrollHandoff(state.chapter.id)
    }
    var autoScrollEnabled by remember(documentOwnerKey, autoScrollHandoff) {
        mutableStateOf(
            resolveInitialAutoScrollEnabled(
                savedPreferenceEnabled = state.readerSettings.autoScroll,
                handoff = autoScrollHandoff,
            ),
        )
    }
    var autoScrollSpeed by remember(documentOwnerKey, state.readerSettings.autoScrollInterval, autoScrollHandoff) {
        mutableIntStateOf(
            autoScrollHandoff?.speed ?: intervalToAutoScrollSpeed(state.readerSettings.autoScrollInterval),
        )
    }
    var autoScrollExpanded by remember(documentOwnerKey) { mutableStateOf(false) }
    var autoScrollWasUsed by remember(documentOwnerKey) { mutableStateOf(false) }
    var touchCooldownUntilNanos by remember(documentOwnerKey) { mutableLongStateOf(0L) }
    var speedFactor by remember(documentOwnerKey) { mutableFloatStateOf(1f) }
    var autoScrollEndStableFrames by remember(documentOwnerKey) { mutableIntStateOf(0) }
    var autoScrollEndDwellActive by remember(documentOwnerKey) { mutableStateOf(false) }
    var autoScrollEndDwellRemainingSeconds by remember(documentOwnerKey) { mutableIntStateOf(0) }
    var showGeminiDialog by remember(state.chapter.id) { mutableStateOf(false) }
    var showGoogleDialog by remember(state.chapter.id) { mutableStateOf(false) }
    var activeImageActionsUrl by remember(state.chapter.id) { mutableStateOf<String?>(null) }
    var activeImageViewerUrl by remember(state.chapter.id) { mutableStateOf<String?>(null) }
    var activeFootnoteDialog by remember(state.chapter.id) { mutableStateOf<NovelFootnoteDialogData?>(null) }
    var translationSwitchRequest by remember(state.chapter.id) {
        mutableStateOf<TranslationSwitchRequest?>(null)
    }
    var webViewInstance by remember { mutableStateOf<WebView?>(null) }
    // The chapter WebView must not leave the composition in the same frame the renderer decision
    // flips: removing the focused WebView re-focuses the window root, and that cascade re-enters
    // Compose layout inside applyChanges ("Cannot start a writer when another writer is pending").
    // The unmount lags one focus-safe frame; the mount direction stays immediate.
    val showWebView = rememberFocusSafeInteropUnmount(
        unmountRequested = !requestedShowWebView,
        prepareUnmount = { webViewInstance?.prepareForFocusSafeUnmount() },
        cancelPrepare = { webViewInstance?.cancelFocusSafeUnmount() },
    ).not()
    mountedReaderRenderer[0] = showWebView
    mountedRendererSwitchToken[0] = state.seamlessSwitchToken

    // Paint saved highlights into whichever WebView is mounted: re-applied when the WebView
    // becomes ready, when the highlight list changes, and after each document load from
    // onPageFinished.
    val chapterHighlightList by chapterHighlights.androidxCollectAsState(emptyList())
    val highlightItemList by highlightItems.androidxCollectAsState(emptyList())
    var editingHighlightId by remember { mutableStateOf<Long?>(null) }
    var showHighlightsPanel by remember { mutableStateOf(false) }
    LaunchedEffect(webViewInstance, chapterHighlightList) {
        webViewInstance?.applyNovelHighlightsToPage(chapterHighlightList)
    }

    NovelReaderHighlightsHost(
        showHighlightsPanel = showHighlightsPanel,
        novelTitle = state.novel.title,
        highlightItemList = highlightItemList,
        defaultHighlightColor = defaultHighlightColor,
        editingHighlightId = editingHighlightId,
        actions = actions,
        onDismissHighlightsPanel = { showHighlightsPanel = false },
        onEditingHighlightIdChange = { editingHighlightId = it },
    )
    val chapterHandoffTarget = remember(state.chapter.id) {
        NovelReaderChapterHandoffPolicy.consumeInternalChapterHandoff()
    }
    val initialWebRestoreProgressPercent = resolveInitialWebViewProgressPercent(
        savedWebProgressPercent = state.lastSavedWebProgressPercent,
        chapterHandoffTarget = chapterHandoffTarget,
        savedRawProgress = state.lastSavedRawProgress,
    )
    val shouldHideWebViewUntilReveal = state.enableJs
    // Keep WebView progress/restore holders at composition lifetime (not keyed on state.chapter.id)
    // because the AndroidView factory reuses a single WebViewClient and layout listener across
    // seamless in-place chapter switches.
    var webProgressPercent by remember {
        mutableIntStateOf(initialWebRestoreProgressPercent)
    }
    var webAutoScrollNearEnd by remember { mutableStateOf(false) }
    val shouldRestoreWebScrollRef = remember { booleanArrayOf(true) }

    /** Relative scroll percent (0-100) to restore after WebView reload when only settings/content of the same chapter changed (no chapter switch). -1 = no restore needed. Stored in a plain int array instead of Compose state because it is written from the AndroidView update block, where a snapshot state write would schedule recomposition during a layout pass. */
    val scrollTargetPercentAfterReload = remember { intArrayOf(-1) }
    val lastWebScrollFraction = remember { floatArrayOf(-1f) }
    val anchoredWebViewWidthPx = remember { intArrayOf(0) }
    var webViewPageReadyForAutoScroll by remember { mutableStateOf(false) }
    val appliedWebCssFingerprintRef = remember { arrayOfNulls<String>(1) }
    LaunchedEffect(state.chapter.id) {
        webProgressPercent = initialWebRestoreProgressPercent
        webAutoScrollNearEnd = false
        webViewPageReadyForAutoScroll = false
        lastWebScrollFraction[0] = -1f
    }
    // Deliberately a plain holder instead of Compose state: it has to survive an in-place chapter
    // switch (so it cannot be keyed on the chapter id) and it is written from the AndroidView update
    // block, where a snapshot state write would schedule recomposition during a layout pass.
    val appliedSeamlessSwitchToken = remember { longArrayOf(state.seamlessSwitchToken) }
    var hasReportedReadingProgress by remember(state.chapter.id, showWebView, state.readerSettings.pageReader) {
        mutableStateOf(false)
    }
    val autoScrollPreferenceWriter = remember(readerPreferences, sourceId, hasSourceOverride) {
        NovelReaderAutoScrollPreferenceWriter(
            readerPreferences = readerPreferences,
            sourceId = sourceId,
            hasSourceOverride = hasSourceOverride,
        )
    }
    fun persistAutoScrollEnabledPreference(enabled: Boolean) =
        autoScrollPreferenceWriter.persistAutoScrollEnabledPreference(enabled)

    fun persistAutoScrollIntervalPreference(interval: Int) =
        autoScrollPreferenceWriter.persistAutoScrollIntervalPreference(interval)

    fun persistAutoScrollAdaptiveDelayPreference(enabled: Boolean) =
        autoScrollPreferenceWriter.persistAutoScrollAdaptiveDelayPreference(enabled)

    fun persistAutoScrollChapterEndBehaviorPreference(behavior: NovelAutoScrollChapterEndBehavior) =
        autoScrollPreferenceWriter.persistAutoScrollChapterEndBehaviorPreference(behavior)

    fun persistAutoScrollEndPauseMsPreference(pauseMs: Long) =
        autoScrollPreferenceWriter.persistAutoScrollEndPauseMsPreference(pauseMs)

    fun reportReadingProgress(
        currentIndex: Int,
        totalItems: Int,
        persistedProgress: Long?,
        flashDisplay: Boolean = false,
        isInitialPositionRestored: Boolean = true,
    ) {
        // Book mode keeps progress in its own domain (spine section + fraction, persisted as an
        // encoded book location). The classic per-chapter reporters (web scroll listener, paginated
        // and native readers) stay wired up for the normal reader, so ignore them while book mode is
        // active instead of letting a per-chapter percentage overwrite the book location.
        if (isBookMode) return
        if (flashDisplay && flashOnPageChange && eInkProfile.isEnabled && hasReportedReadingProgress) {
            displayRefreshHost.flash()
        }
        hasReportedReadingProgress = true
        onReadingProgress(state.chapter.id, currentIndex, totalItems, persistedProgress, isInitialPositionRestored)
    }
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val viewConfiguration = LocalViewConfiguration.current
    val batteryLevel by rememberBatteryLevel(context)
    val timeText by rememberCurrentTimeText(context)
    val geminiTranslationLabel = stringResource(AYMR.strings.novel_reader_gemini_button)
    val googleTranslationLabel = stringResource(AYMR.strings.novel_reader_google_translate)
    val disableGeminiForGoogleMessage = stringResource(
        AYMR.strings.novel_reader_google_translate_disable_other_first,
        geminiTranslationLabel,
    )
    val disableGoogleForGeminiMessage = stringResource(
        AYMR.strings.novel_reader_google_translate_disable_other_first,
        googleTranslationLabel,
    )
    fun requestGoogleTranslationStart() {
        when {
            state.isGeminiTranslating -> {
                Toast.makeText(
                    context,
                    disableGeminiForGoogleMessage,
                    Toast.LENGTH_SHORT,
                ).show()
            }
            state.isGeminiTranslationVisible || state.hasGeminiTranslationCache -> {
                translationSwitchRequest = TranslationSwitchRequest(
                    from = TranslationKind.Gemini,
                    to = TranslationKind.Google,
                )
            }
            else -> onStartGoogleTranslation()
        }
    }
    fun requestGeminiTranslationStart(
        profileId: String? = null,
        forceRetranslate: Boolean = false,
    ) {
        when {
            state.isGoogleTranslating -> {
                Toast.makeText(
                    context,
                    disableGoogleForGeminiMessage,
                    Toast.LENGTH_SHORT,
                ).show()
            }
            state.isGoogleTranslationVisible || state.hasGoogleTranslationCache -> {
                translationSwitchRequest = TranslationSwitchRequest(
                    from = TranslationKind.Google,
                    to = TranslationKind.Gemini,
                    profileId = profileId,
                    forceRetranslate = forceRetranslate,
                )
            }
            profileId != null || forceRetranslate -> onStartGeminiTranslationForProfile(profileId, forceRetranslate)
            else -> onStartGeminiTranslation()
        }
    }
    val appearance = rememberNovelReaderAppearanceState(
        state = state,
        readerSettings = readerSettings,
        context = context,
    )
    val initialNativeReaderIndex = remember(
        state.chapter.id,
        state.lastSavedIndex,
        state.lastSavedPageReaderProgress,
        state.contentBlocks.size,
        chapterHandoffTarget,
    ) {
        resolveInitialNativeReaderIndex(
            nativeLastSavedIndex = state.lastSavedIndex,
            savedPageReaderProgress = state.lastSavedPageReaderProgress,
            itemCount = state.contentBlocks.size,
            chapterHandoffTarget = chapterHandoffTarget,
        )
    }
    // Keyed by the novel while book mode is active: over a book the chapter anchor follows the
    // text, so keying the list state on it would recreate the list — and reset the scroll to the
    // book start — every time the reader crosses into another chapter and updateContent re-runs.
    val textListState = key(if (isBookMode) state.novel.id else state.chapter.id) {
        rememberLazyListState(
            initialFirstVisibleItemIndex = initialNativeReaderIndex
                .coerceIn(0, (state.contentBlocks.lastIndex).coerceAtLeast(0)),
            initialFirstVisibleItemScrollOffset = if (
                chapterHandoffTarget != NovelReaderPageReaderHandoffTarget.SAVED ||
                state.lastSavedPageReaderProgress != null
            ) {
                0
            } else {
                state.lastSavedScrollOffsetPx.coerceAtLeast(0)
            },
        )
    }

    // РџРѕР»СѓС‡Р°РµРј СЂР°Р·РјРµСЂС‹ system bars
    val view = LocalView.current
    val layout = rememberNovelReaderLayoutAndPaginationState(
        state = state,
        showReaderUi = showReaderUi,
        isBookMode = isBookMode,
        showWebView = showWebView,
        seamlessChapterTransitionEnabled = seamlessChapterTransitionEnabled,
        documentOwnerKey = documentOwnerKey,
        pageViewportSize = pageViewportSize,
        appearance = appearance,
        view = view,
        configuration = configuration,
        context = context,
    )
    // Book mode streams the whole novel into one document, so the per-chapter content blocks stay
    // empty and readiness has to come from the book session instead. Otherwise auto-scroll and the
    // reader chrome wait forever for a chapter payload that book mode never loads.
    // Surface published by the mounted book renderer, see NovelBookScrollSurface. Declared here,
    // above auto-scroll readiness, because readiness has to know whether the book renderer is
    // mounted: book mode has no chapter WebView to ask.
    val bookContentHandle = remember(state.novel.id) { NovelBookContentHandle() }
    val autoScrollContentReady = when {
        // `webViewPageReadyForAutoScroll` is only ever set by the chapter WebView, which book mode
        // never mounts, so requiring it here kept readiness false forever and auto-scroll could
        // never evaluate the end of the document.
        isBookMode -> bookContentHandle.isReady
        showWebView -> webViewPageReadyForAutoScroll && layout.scrollContentBlocks.isNotEmpty()
        else -> layout.scrollContentBlocks.isNotEmpty() || layout.richScrollBlocks.isNotEmpty()
    }
    val autoScrollHasRenderableItems = when {
        // Same reason: `webViewInstance` is the chapter WebView and stays null over a book. What is
        // renderable there is the book surface, or the native list that hosts the book sections.
        isBookMode -> bookContentHandle.hasRenderableItems
        showWebView -> webViewInstance != null
        layout.usePageReader -> layout.pageReaderItemsCount > 0
        else -> layout.nativeScrollItemsCount > 0
    }
    val bookRendererDecision = remember(
        state.readerSettings.pageReader,
        state.readerSettings.richNativeRendererExperimental,
        state.readerSettings.bionicReading,
        state.readerSettings.preferWebViewRenderer,
        state.readerSettings.customCSS,
        state.readerSettings.customJS,
        state.richContentUnsupportedFeaturesDetected,
    ) {
        resolveNovelBookRendererDecision(
            pageReaderEnabled = state.readerSettings.pageReader,
            richNativeRendererExperimentalEnabled = state.readerSettings.richNativeRendererExperimental,
            bionicReadingEnabled = state.readerSettings.bionicReading,
            preferWebViewRenderer = state.readerSettings.preferWebViewRenderer,
            customStylesPresent = hasCustomWebCode,
            richContentUnsupportedFeaturesDetected = state.richContentUnsupportedFeaturesDetected,
        )
    }
    val useNativeBookScroll = isBookMode && !bookRendererDecision.renderer.usesWebView
    val position = rememberNovelReaderPositionAndReflowState(
        state = state,
        isBookMode = isBookMode,
        showWebView = showWebView,
        documentOwnerKey = documentOwnerKey,
        pageViewportSize = pageViewportSize,
        hasCompletedInitialReaderLayout = hasCompletedInitialReaderLayout,
        chapterHandoffTarget = chapterHandoffTarget,
        textListState = textListState,
        layout = layout,
    )
    val ttsAndProgress = rememberNovelReaderTtsAndProgressState(
        state = state,
        showReaderUi = showReaderUi,
        isBookMode = isBookMode,
        showWebView = showWebView,
        webViewInstance = webViewInstance,
        webProgressPercent = webProgressPercent,
        textListState = textListState,
        bookContentHandle = bookContentHandle,
        appearance = appearance,
        layout = layout,
        position = position,
        onSyncTtsChapter = onSyncTtsChapter,
        onPauseTtsForManualNavigation = onPauseTtsForManualNavigation,
    )
    val minVerticalChapterSwipeDistancePx = with(layout.density) { 120.dp.toPx() }
    val verticalChapterSwipeHorizontalTolerancePx = with(layout.density) { 20.dp.toPx() }
    val minVerticalChapterSwipeHoldDurationMillis = 180L

    LaunchedEffect(state.chapter.id) {
        if (state.readerSettings.autoScroll) {
            persistAutoScrollEnabledPreference(enabled = true)
        }
    }

    LaunchedEffect(state.chapter.id, layout.usePageReader) {
        onSetShowReaderUi(
            resolveReaderUiAfterChapterChange(
                currentShowReaderUi = showReaderUi,
                usePageReader = layout.usePageReader,
            ),
        )
    }

    // Volume Buttons Handler
    val coroutineScope = rememberCoroutineScope()
    val latestShowReaderUi by rememberUpdatedState(showReaderUi)
    val latestTapToScrollEnabled by rememberUpdatedState(state.readerSettings.tapToScroll)
    val bookFlipPageAnimationDurationMillis = resolveComposePagerPageTurnAnimationDurationMillis(
        transitionStyle = layout.activePageTransitionStyle,
        bookFlipAnimationSpeed = state.readerSettings.bookFlipAnimationSpeed,
        pageTurnSpeed = state.readerSettings.pageTurnSpeed,
    )

    // Chapter navigation and auto-scroll end handling live in a plain class constructed per
    // composition (deliberately NOT wrapped in remember{}): on a seamless in-place chapter switch
    // `state`, `onOpen*Chapter`, and every `remember(state.chapter.id)` state delegate are
    // replaced, so remembering this object would leave it pinned to the first chapter's state.
    val chapterNavigator = NovelReaderChapterNavigator(
        state = { state },
        isBookMode = { isBookMode },
        webViewInstance = { webViewInstance },
        onOpenPreviousChapter = onOpenPreviousChapter,
        onOpenNextChapter = onOpenNextChapter,
        onPrepareAutoScrollHandoff = onPrepareAutoScrollHandoff,
        onCancelAutoScrollHandoff = onCancelAutoScrollHandoff,
        bookContentHandle = { bookContentHandle },
        showReaderUi = { latestShowReaderUi },
        autoScrollEnabled = { autoScrollEnabled },
        setAutoScrollEnabled = { autoScrollEnabled = it },
        autoScrollSpeed = { autoScrollSpeed },
        setAutoScrollEndStableFrames = { autoScrollEndStableFrames = it },
        autoScrollEndDwellActive = { autoScrollEndDwellActive },
        setAutoScrollEndDwellActive = { autoScrollEndDwellActive = it },
        setAutoScrollEndDwellRemainingSeconds = { autoScrollEndDwellRemainingSeconds = it },
        pageTurnChapterNavigationRequest = { position.pageTurnChapterNavigationRequest },
        setPageTurnChapterNavigationRequest = { position.pageTurnChapterNavigationRequest = it },
        pageTurnChapterNavigationRequestToken = { position.pageTurnChapterNavigationRequestToken },
        setPageTurnChapterNavigationRequestToken = { position.pageTurnChapterNavigationRequestToken = it },
    )
    fun requestPageTurnChapterNavigation(direction: PageTurnChapterNavigationDirection) =
        chapterNavigator.requestPageTurnChapterNavigation(direction)

    fun openPreviousChapterFromReader() {
        clearFocusedNovelReaderTextView(view)
        chapterNavigator.openPreviousChapterFromReader()
    }

    fun isAtEndOfBook(): Boolean =
        chapterNavigator.isAtEndOfBook()

    fun openNextChapterFromReader() {
        clearFocusedNovelReaderTextView(view)
        chapterNavigator.openNextChapterFromReader()
    }

    fun handleAutoScrollChapterEnd() =
        chapterNavigator.handleAutoScrollChapterEnd()

    suspend fun handleAutoScrollStableChapterEndAfterDwell() =
        chapterNavigator.handleAutoScrollStableChapterEndAfterDwell()

    suspend fun moveBackwardByReaderActionWithAnimation(pageAnimationDurationMillis: Int?) {
        clearFocusedNovelReaderTextView(view)
        if (isBookMode) {
            // The book is one continuous document, so stepping backwards never leaves it and chapter
            // navigation must not kick in. The mounted book surface knows whether a step is a page
            // (paginated flow) or a viewport of scroll; before it is mounted there is nothing to move.
            val surface = bookContentHandle.surface ?: return
            if (surface.isPaginated()) {
                surface.step(forward = false)
            } else {
                surface.scrollBy(-layout.volumeScrollStepPx.roundToInt())
            }
            return
        }
        if (showWebView) {
            val webView = webViewInstance
            if (webView != null && webView.canScrollVertically(-1)) {
                webView.scrollBy(0, -layout.volumeScrollStepPx.roundToInt())
            } else if (state.readerSettings.swipeToPrevChapter && state.previousChapterId != null) {
                openPreviousChapterFromReader()
            }
        } else if (layout.usePageReader) {
            if (layout.pageReaderRendererRoute == NovelPageReaderRendererRoute.PAGE_TURN_RENDERER) {
                requestPageTurnChapterNavigation(PageTurnChapterNavigationDirection.PREVIOUS)
            } else {
                val currentSpreadSlot = resolveSpreadSlotForPageIndex(
                    position.pageReaderProgressPageIndex,
                    layout.novelSpreadColumns,
                )
                val currentVirtualPage = resolveComposePagerVirtualPageIndex(
                    actualPageIndex = currentSpreadSlot,
                    hasPreviousChapter = layout.composePagerHasPreviousChapter,
                )
                if (currentVirtualPage > 0) {
                    val targetVirtualPage = currentVirtualPage - 1
                    val targetSpreadSlot = resolveComposePagerActualPageIndex(
                        currentPage = targetVirtualPage,
                        contentPageCount = layout.pageReaderSpreadSlotCount,
                        hasPreviousChapter = layout.composePagerHasPreviousChapter,
                    )
                    position.pageTurnCurrentPage = resolveSpreadSlotFirstPageIndex(
                        targetSpreadSlot,
                        layout.novelSpreadColumns,
                    )
                    if (layout.activePageTransitionStyle == NovelPageTransitionStyle.INSTANT) {
                        position.pagerState.scrollToPage(targetVirtualPage)
                    } else if (pageAnimationDurationMillis != null) {
                        position.pagerState.animateScrollToPage(
                            targetVirtualPage,
                            animationSpec = tween(durationMillis = pageAnimationDurationMillis),
                        )
                    } else {
                        position.pagerState.animateScrollToPage(targetVirtualPage)
                    }
                } else if (state.readerSettings.swipeToPrevChapter && state.previousChapterId != null) {
                    openPreviousChapterFromReader()
                }
            }
        } else if (textListState.canScrollBackward) {
            textListState.scrollBy(-layout.volumeScrollStepPx)
        } else if (state.readerSettings.swipeToPrevChapter && state.previousChapterId != null) {
            openPreviousChapterFromReader()
        }
    }

    suspend fun moveForwardByReaderActionWithAnimation(pageAnimationDurationMillis: Int?) {
        clearFocusedNovelReaderTextView(view)
        if (isBookMode) {
            val surface = bookContentHandle.surface ?: return
            if (surface.isPaginated()) {
                surface.step(forward = true)
            } else {
                surface.scrollBy(layout.volumeScrollStepPx.roundToInt())
            }
            return
        }
        if (showWebView) {
            val webView = webViewInstance
            if (webView != null && webView.canScrollVertically(1)) {
                webView.scrollBy(0, layout.volumeScrollStepPx.roundToInt())
            } else if (state.readerSettings.swipeToNextChapter && state.nextChapterId != null) {
                openNextChapterFromReader()
            }
        } else if (layout.usePageReader) {
            if (layout.pageReaderRendererRoute == NovelPageReaderRendererRoute.PAGE_TURN_RENDERER) {
                requestPageTurnChapterNavigation(PageTurnChapterNavigationDirection.NEXT)
            } else {
                val currentSpreadSlot = resolveSpreadSlotForPageIndex(
                    position.pageReaderProgressPageIndex,
                    layout.novelSpreadColumns,
                )
                val currentVirtualPage = resolveComposePagerVirtualPageIndex(
                    actualPageIndex = currentSpreadSlot,
                    hasPreviousChapter = layout.composePagerHasPreviousChapter,
                )
                val virtualLastPage = layout.composePagerVirtualPageCount - 1
                if (currentVirtualPage < virtualLastPage) {
                    val targetVirtualPage = currentVirtualPage + 1
                    val targetSpreadSlot = resolveComposePagerActualPageIndex(
                        currentPage = targetVirtualPage,
                        contentPageCount = layout.pageReaderSpreadSlotCount,
                        hasPreviousChapter = layout.composePagerHasPreviousChapter,
                    )
                    position.pageTurnCurrentPage = resolveSpreadSlotFirstPageIndex(
                        targetSpreadSlot,
                        layout.novelSpreadColumns,
                    )
                    if (layout.activePageTransitionStyle == NovelPageTransitionStyle.INSTANT) {
                        position.pagerState.scrollToPage(targetVirtualPage)
                    } else if (pageAnimationDurationMillis != null) {
                        position.pagerState.animateScrollToPage(
                            targetVirtualPage,
                            animationSpec = tween(durationMillis = pageAnimationDurationMillis),
                        )
                    } else {
                        position.pagerState.animateScrollToPage(targetVirtualPage)
                    }
                } else if (state.readerSettings.swipeToNextChapter && state.nextChapterId != null) {
                    openNextChapterFromReader()
                }
            }
        } else if (textListState.canScrollForward) {
            textListState.scrollBy(layout.volumeScrollStepPx)
        } else if (state.readerSettings.swipeToNextChapter && state.nextChapterId != null) {
            openNextChapterFromReader()
        }
    }

    suspend fun moveBackwardByReaderAction() {
        moveBackwardByReaderActionWithAnimation(bookFlipPageAnimationDurationMillis)
    }

    suspend fun moveForwardByReaderAction() {
        moveForwardByReaderActionWithAnimation(bookFlipPageAnimationDurationMillis)
    }

    val latestCustomTapZonesEnabled by rememberUpdatedState(state.readerSettings.customTapZones)
    val latestTapZoneActions by rememberUpdatedState(
        parseNovelReaderTapZoneActions(state.readerSettings.tapZoneActions),
    )
    val latestReaderShortTapHandler by rememberUpdatedState<(Float, Float, Float, Float) -> Unit> {
            tapX,
            tapY,
            width,
            height,
        ->
        dispatchConfiguredReaderTapAction(
            tapX = tapX,
            tapY = tapY,
            width = width,
            height = height,
            customTapZonesEnabled = latestCustomTapZonesEnabled,
            tapZoneActions = latestTapZoneActions,
            tapToScrollEnabled = latestTapToScrollEnabled,
            onToggleUi = { onSetShowReaderUi(!latestShowReaderUi) },
            onBackward = { coroutineScope.launch { moveBackwardByReaderAction() } },
            onForward = { coroutineScope.launch { moveForwardByReaderAction() } },
            onNextChapter = { openNextChapterFromReader() },
            onPrevChapter = { openPreviousChapterFromReader() },
        )
    }

    fun handleVolumeKey(event: KeyEvent): Boolean {
        return when (
            resolveVolumeKeyAction(
                keyCode = event.keyCode,
                action = event.action,
                useVolumeButtons = state.readerSettings.useVolumeButtons,
                showReaderUi = { latestShowReaderUi },
            )
        ) {
            VolumeKeyAction.BACKWARD -> {
                coroutineScope.launch { moveBackwardByReaderAction() }
                true
            }
            VolumeKeyAction.FORWARD -> {
                coroutineScope.launch { moveForwardByReaderAction() }
                true
            }
            VolumeKeyAction.CONSUME -> true
            VolumeKeyAction.NONE -> false
        }
    }

    LaunchedEffect(view, showReaderUi) {
        if (showReaderUi) {
            clearFocusedNovelReaderTextView(view)
        }
    }

    LaunchedEffect(view, textListState) {
        snapshotFlow { textListState.isScrollInProgress }
            .distinctUntilChanged()
            .collect { isScrolling ->
                if (isScrolling) {
                    clearFocusedNovelReaderTextView(view)
                }
            }
    }

    val latestHandleVolumeKey by rememberUpdatedState(::handleVolumeKey)
    DisposableEffect(
        view,
        state.readerSettings.useVolumeButtons,
    ) {
        val listener = ViewCompat.OnUnhandledKeyEventListenerCompat { _, event ->
            latestHandleVolumeKey(event)
        }
        view.isFocusableInTouchMode = true
        // A synchronous focus request here runs a focus search during composition apply,
        // force-remeasuring Lazy subcompositions while the outer composition still has pending
        // modifications — crashing with ComposeRuntimeError. Defer it to the next main-loop pass.
        view.post { view.requestFocus() }
        view.setOnKeyListener { _, _, event -> latestHandleVolumeKey(event) }
        ViewCompat.addOnUnhandledKeyEventListener(view, listener)
        onDispose {
            view.setOnKeyListener(null)
            ViewCompat.removeOnUnhandledKeyEventListener(view, listener)
        }
    }

    // The auto-scroll state machine lives outside the effect, so the touch cooldown, the speed ramp
    // and the sub-pixel remainder survive the effect restarting on a settings or surface change.
    val autoScrollController = remember { NovelAutoScrollController() }

    NovelReaderAutoScrollEffect(
        NovelAutoScrollEffectParams(
            autoScrollController = autoScrollController,
            autoScrollEnabled = autoScrollEnabled,
            autoScrollSpeed = autoScrollSpeed,
            state = state,
            usePageReader = layout.usePageReader,
            showReaderUi = showReaderUi,
            showWebView = showWebView,
            webViewInstance = webViewInstance,
            isBookMode = isBookMode,
            useNativeBookScroll = useNativeBookScroll,
            bookContentHandle = bookContentHandle,
            getWebAutoScrollNearEnd = { webAutoScrollNearEnd },
            getPageReaderProgressPageIndex = { position.pageReaderProgressPageIndex },
            pageReaderItemsCount = layout.pageReaderItemsCount,
            pageReaderCharacterCounts = layout.pageReaderCharacterCounts,
            novelSpreadColumns = layout.novelSpreadColumns,
            onStepPageForward = {
                moveForwardByReaderActionWithAnimation(bookFlipPageAnimationDurationMillis)
            },
            textListState = textListState,
            nativeScrollItemsCount = layout.nativeScrollItemsCount,
            autoScrollContentReady = autoScrollContentReady,
            autoScrollHasRenderableItems = autoScrollHasRenderableItems,
            hasCompletedInitialReaderLayout = hasCompletedInitialReaderLayout,
            getReadingProgressPercent = { ttsAndProgress.readingProgressPercent },
            onRequestAutoScrollNextChapterPrefetch = onRequestAutoScrollNextChapterPrefetch,
            onSpeedFactorChanged = { speedFactor = it },
            onAutoScrollEndStableFramesChanged = { autoScrollEndStableFrames = it },
            onStableChapterEndAfterDwell = { handleAutoScrollStableChapterEndAfterDwell() },
        ),
    )

    val sourceManager = remember { Injekt.get<NovelSourceManager>() }
    val refererUrl = remember(sourceId) {
        (sourceManager.get(sourceId) as? NovelSiteSource)?.siteUrl
    }

    val useNativeOrBookContent = !showWebView &&
        (layout.scrollContentBlocks.isNotEmpty() || layout.richScrollBlocks.isNotEmpty())
    val nativeAndBookReaderParams = if (useNativeOrBookContent) {
        NovelNativeAndBookReaderParams(
            state = state,
            actions = actions,
            refererUrl = refererUrl,
            hasCompletedInitialReaderLayout = hasCompletedInitialReaderLayout,
            reportReadingProgress = { currentIndex, totalItems, persistedProgress, flashDisplay, restored ->
                reportReadingProgress(
                    currentIndex = currentIndex,
                    totalItems = totalItems,
                    persistedProgress = persistedProgress,
                    flashDisplay = flashDisplay,
                    isInitialPositionRestored = restored,
                )
            },
            textListState = textListState,
            showReaderUi = showReaderUi,
            appearance = appearance,
            layout = layout,
            position = position,
            ttsAndProgress = ttsAndProgress,
            onOpenFootnoteDialog = { activeFootnoteDialog = it },
            onOpenImageViewer = { activeImageViewerUrl = it },
            onOpenImageActions = { activeImageActionsUrl = it },
            customJsRunNonce = customJsRunNonce,
            onCustomJsStatus = onCustomJsStatusCallback,
            onReaderShortTap = { tapX, tapY, width, height ->
                latestReaderShortTapHandler(tapX, tapY, width, height)
            },
            isBookMode = isBookMode,
            bookEngineSpine = bookEngineSpine,
            bookInitialLocation = bookInitialLocation,
            bookSeekRequest = bookSeekRequest,
            bookWindow = bookWindow,
            bookContentHandle = bookContentHandle,
            bookRendererDecision = bookRendererDecision,
            nextSelectedTextSelectionSessionId = nextSelectedTextSelectionSessionId,
            seamlessChapterTransitionEnabled = seamlessChapterTransitionEnabled,
            showWebView = showWebView,
            onMoveBackwardWithAnimation = {
                coroutineScope.launch {
                    moveBackwardByReaderActionWithAnimation(bookFlipPageAnimationDurationMillis)
                }
            },
            onMoveForwardWithAnimation = {
                coroutineScope.launch {
                    moveForwardByReaderActionWithAnimation(bookFlipPageAnimationDurationMillis)
                }
            },
            onMoveBackward = { coroutineScope.launch { moveBackwardByReaderAction() } },
            onMoveForward = { coroutineScope.launch { moveForwardByReaderAction() } },
            onOpenPreviousChapterFromReader = { openPreviousChapterFromReader() },
            onOpenNextChapterFromReader = { openNextChapterFromReader() },
            onConsumePageTurnRequestedPage = {
                position.pageTurnRequestedPage = -1
                if (position.appliedPagerRestoreChapterId == state.chapter.id && !position.isInitialPositionRestored) {
                    position.isInitialPositionRestored = true
                }
            },
            onPageTurnCurrentPageChange = { position.pageTurnCurrentPage = it },
            onConsumePageTurnChapterNavigationRequest = { position.pageTurnChapterNavigationRequest = null },
        )
    } else {
        null
    }
    val webViewReaderParams = if (!useNativeOrBookContent) {
        NovelWebViewReaderParams(
            state = state,
            showReaderUi = showReaderUi,
            appearance = appearance,
            layout = layout,
            shouldHideWebViewUntilReveal = shouldHideWebViewUntilReveal,
            initialWebRestoreProgressPercent = initialWebRestoreProgressPercent,
            chapterHighlightList = chapterHighlightList,
            nextSelectedTextSelectionSessionId = nextSelectedTextSelectionSessionId,
            onSelectedTextSelectionChanged = onSelectedTextSelectionChanged,
            onHighlightClicked = { editingHighlightId = it },
            customJsRunNonce = customJsRunNonce,
            onCustomJsStatus = onCustomJsStatusCallback,
            getWebViewInstance = { webViewInstance },
            setWebViewInstance = { webViewInstance = it },
            getWebProgressPercent = { webProgressPercent },
            setWebProgressPercent = { webProgressPercent = it },
            setWebAutoScrollNearEnd = { webAutoScrollNearEnd = it },
            webViewPageReadyForAutoScroll = webViewPageReadyForAutoScroll,
            setWebViewPageReadyForAutoScroll = { webViewPageReadyForAutoScroll = it },
            shouldRestoreWebScrollRef = shouldRestoreWebScrollRef,
            scrollTargetPercentAfterReload = scrollTargetPercentAfterReload,
            lastWebScrollFraction = lastWebScrollFraction,
            anchoredWebViewWidthPx = anchoredWebViewWidthPx,
            appliedWebCssFingerprintRef = appliedWebCssFingerprintRef,
            appliedSeamlessSwitchToken = appliedSeamlessSwitchToken,
            getLatestShowReaderUi = { latestShowReaderUi },
            getLatestCustomTapZonesEnabled = { latestCustomTapZonesEnabled },
            getLatestTapZoneActions = { latestTapZoneActions },
            getLatestTapToScrollEnabled = { latestTapToScrollEnabled },
            minVerticalChapterSwipeDistancePx = minVerticalChapterSwipeDistancePx,
            verticalChapterSwipeHorizontalTolerancePx = verticalChapterSwipeHorizontalTolerancePx,
            minVerticalChapterSwipeHoldDurationMillis = minVerticalChapterSwipeHoldDurationMillis,
            coroutineScope = coroutineScope,
            onSetShowReaderUi = onSetShowReaderUi,
            onMoveBackward = { moveBackwardByReaderAction() },
            onMoveForward = { moveForwardByReaderAction() },
            onOpenPreviousChapterFromReader = { openPreviousChapterFromReader() },
            onOpenNextChapterFromReader = { openNextChapterFromReader() },
            reportReadingProgress = { currentIndex, totalItems, persistedProgress ->
                reportReadingProgress(
                    currentIndex = currentIndex,
                    totalItems = totalItems,
                    persistedProgress = persistedProgress,
                )
            },
        )
    } else {
        null
    }

    CompositionLocalProvider(LocalNovelReaderReferer provides refererUrl) {
        androidx.compose.foundation.layout.Box(
            modifier = Modifier
                .fillMaxSize()
                .background(appearance.textBackground)
                .onSizeChanged { size ->
                    pageViewportSize = size
                    if (size.width > 0 && size.height > 0) {
                        hasCompletedInitialReaderLayout = true
                    }
                }
                .pointerInput(autoScrollEnabled) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        val touchNanos = System.nanoTime()
                        touchCooldownUntilNanos = touchNanos + AUTO_SCROLL_COOLDOWN_MS * 1_000_000L
                        // The controller owns the cooldown the auto-scroll loop reads now; the
                        // field stays in sync for the rest of the reader that still observes it.
                        autoScrollController.noteTouch(
                            nowNanos = touchNanos,
                            cooldownMs = AUTO_SCROLL_COOLDOWN_MS,
                        )
                    }
                },
        ) {
            if (
                shouldShowNovelAtmosphereBackground(
                    usePageReader = layout.usePageReader,
                    activePageTransitionStyle = layout.activePageTransitionStyle,
                    isBookMode = state.bookMode.isEnabled,
                )
            ) {
                NovelAtmosphereBackground(
                    backgroundColor = appearance.textBackground,
                    backgroundTexture = appearance.activeBackgroundTexture,
                    nativeTextureStrengthPercent = if (appearance.isBackgroundMode) {
                        0
                    } else {
                        state.readerSettings.nativeTextureStrengthPercent
                    },
                    oledEdgeGradient = appearance.activeOledEdgeGradient,
                    isDarkTheme = appearance.isDarkTheme,
                    pageEdgeShadow = state.readerSettings.pageEdgeShadow,
                    pageEdgeShadowAlpha = state.readerSettings.pageEdgeShadowAlpha,
                    backgroundImageModel = if (appearance.isBackgroundMode) appearance.backgroundImageModel else null,
                )
            }
            // Контент главы занимает весь экран; padding уже учтён в contentPadding.
            androidx.compose.foundation.layout.Box(
                modifier = Modifier.fillMaxSize(),
            ) {
                if (nativeAndBookReaderParams != null) {
                    NovelNativeAndBookReaderContent(nativeAndBookReaderParams)
                } else if (webViewReaderParams != null) {
                    NovelWebViewReaderContent(webViewReaderParams)
                }
            }

            // UI overlay above the content.
            NovelReaderInfoOverlay(
                visible = ttsAndProgress.showBottomInfoOverlay,
                settings = state.readerSettings,
                batteryLevel = batteryLevel,
                timeText = timeText,
                remainingMinutes = ttsAndProgress.remainingMinutes,
                readWords = ttsAndProgress.readWords,
                totalWords = ttsAndProgress.totalWords,
                bottomBarHeightPx = layout.bottomBarHeight,
                density = layout.density,
                modifier = Modifier.align(androidx.compose.ui.Alignment.BottomCenter),
            )

            val seekbarItemsCount = if (showWebView) {
                101
            } else if (layout.usePageReader) {
                layout.pageReaderItemsCount
            } else {
                layout.nativeScrollItemsCount
            }
            NovelReaderVerticalSeekbar(
                showReaderUi = showReaderUi,
                settings = state.readerSettings,
                showWebView = showWebView,
                usePageReader = layout.usePageReader,
                webProgressPercent = webProgressPercent,
                pagerCurrentPage = position.pagerState.currentPage,
                pageTurnCurrentPage = position.pageTurnCurrentPage,
                firstVisibleItemIndex = textListState.firstVisibleItemIndex,
                canScrollForward = textListState.canScrollForward,
                seekbarItemsCount = seekbarItemsCount,
                readingProgressPercent = ttsAndProgress.readingProgressPercent,
                isBookMode = isBookMode,
                pageReaderRendererRoute = layout.pageReaderRendererRoute,
                pageReaderItemsCount = layout.pageReaderItemsCount,
                pageReaderSpreadSlotCount = layout.pageReaderSpreadSlotCount,
                spreadColumns = layout.novelSpreadColumns,
                composePagerHasPreviousChapter = layout.composePagerHasPreviousChapter,
                nativeScrollItemsCount = layout.nativeScrollItemsCount,
                pageReaderProgressPageIndex = position.pageReaderProgressPageIndex,
                isGeminiTranslating = state.isGeminiTranslating,
                hasGeminiTranslationCache = state.hasGeminiTranslationCache,
                isGeminiTranslationVisible = state.isGeminiTranslationVisible,
                geminiTranslationProgress = state.geminiTranslationProgress,
                backgroundTranslatingChapterCount = state.backgroundTranslatingChapterCount(state.chapter.id),
                isGoogleTranslating = state.isGoogleTranslating,
                hasGoogleTranslationCache = state.hasGoogleTranslationCache,
                isGoogleTranslationVisible = state.isGoogleTranslationVisible,
                googleTranslationProgress = state.googleTranslationProgress,
                onSetShowReaderUi = onSetShowReaderUi,
                onSeekBookModeProgress = onSeekBookModeProgress,
                onSeekWebProgress = { clampedValue, isFinal ->
                    val targetPercent = (clampedValue * 100f).roundToInt().coerceIn(0, 100)
                    webProgressPercent = targetPercent
                    val webView = webViewInstance
                    if (webView != null) {
                        val totalScrollable = resolveWebViewTotalScrollablePx(
                            contentHeightPx = webView.resolveWebViewContentHeightPx(),
                            viewHeightPx = webView.height,
                        )
                        val targetY = if (totalScrollable > 0) {
                            ((targetPercent.toFloat() / 100f) * totalScrollable.toFloat())
                                .roundToInt()
                                .coerceIn(0, totalScrollable)
                        } else {
                            0
                        }
                        webView.scrollTo(0, targetY)
                        if (isFinal) {
                            webView.post {
                                val finalTotalScrollable = resolveWebViewTotalScrollablePx(
                                    contentHeightPx = webView.resolveWebViewContentHeightPx(),
                                    viewHeightPx = webView.height,
                                )
                                val finalPercent = resolveWebViewScrollProgressPercent(
                                    scrollY = webView.scrollY,
                                    totalScrollable = finalTotalScrollable,
                                )
                                webProgressPercent = finalPercent
                                reportReadingProgress(
                                    finalPercent,
                                    100,
                                    encodeWebScrollProgressPercent(finalPercent),
                                )
                            }
                        }
                    }
                    reportReadingProgress(
                        targetPercent,
                        100,
                        encodeWebScrollProgressPercent(targetPercent),
                    )
                },
                onSeekPage = { target ->
                    position.pageTurnCurrentPage = target
                    if (target in layout.pageReaderContentPages.indices) {
                        position.currentPageAnchor = capturePageReaderAnchor(layout.pageReaderContentPages, target)
                    }
                    if (layout.pageReaderRendererRoute == NovelPageReaderRendererRoute.PAGE_TURN_RENDERER) {
                        position.pageTurnRequestedPage = target
                    } else {
                        val targetSpreadSlot = resolveSpreadSlotForPageIndex(target, layout.novelSpreadColumns)
                        val virtualTarget = resolveComposePagerVirtualPageIndex(
                            actualPageIndex = targetSpreadSlot,
                            hasPreviousChapter = layout.composePagerHasPreviousChapter,
                        )
                        coroutineScope.launch {
                            position.pagerState.scrollToPage(
                                virtualTarget.coerceIn(0, (position.pagerState.pageCount - 1).coerceAtLeast(0)),
                            )
                        }
                    }
                },
                onScrollToNativeIndex = { target ->
                    coroutineScope.launch {
                        textListState.scrollToItem(target)
                    }
                },
                onScrollToPagerPage = { target ->
                    coroutineScope.launch {
                        position.pagerState.scrollToPage(target)
                    }
                },
                onStopGeminiTranslation = onStopGeminiTranslation,
                onToggleGeminiTranslationVisibility = onToggleGeminiTranslationVisibility,
                onStartGeminiTranslation = { requestGeminiTranslationStart() },
                onStopGoogleTranslation = onStopGoogleTranslation,
                onToggleGoogleTranslationVisibility = onToggleGoogleTranslationVisibility,
                onStartGoogleTranslation = { requestGoogleTranslationStart() },
                modifier = Modifier.align(androidx.compose.ui.Alignment.CenterEnd),
            )

            if (autoScrollEnabled) {
                autoScrollWasUsed = true
            }

            NovelReaderChromeAndAutoScrollOverlays(
                state = state,
                showReaderUi = showReaderUi,
                readingProgressPercent = ttsAndProgress.readingProgressPercent,
                usePageReader = layout.usePageReader,
                eInkProfile = eInkProfile,
                isEInkMode = appearance.isEInkMode,
                flashOnPageChange = flashOnPageChange,
                displayRefreshHost = displayRefreshHost,
                autoScrollEnabled = autoScrollEnabled,
                autoScrollSpeed = autoScrollSpeed,
                autoScrollExpanded = autoScrollExpanded,
                autoScrollEndDwellActive = autoScrollEndDwellActive,
                autoScrollEndDwellRemainingSeconds = autoScrollEndDwellRemainingSeconds,
                pageReaderCharacterCounts = layout.pageReaderCharacterCounts,
                pageReaderProgressPageIndex = position.pageReaderProgressPageIndex,
                ttsPlacement = ttsPlacement,
                currentTtsStartRequest = ttsAndProgress.currentTtsStartRequest,
                navigationBarHeight = layout.navigationBarHeight,
                density = layout.density,
                appHaptics = appHaptics,
                actions = actions,
                autoScrollPreferenceWriter = autoScrollPreferenceWriter,
                onOpenHighlights = { showHighlightsPanel = true },
                onAutoScrollSpeedChange = { newSpeed ->
                    autoScrollSpeed = newSpeed
                    persistAutoScrollIntervalPreference(
                        interval = autoScrollSpeedToInterval(newSpeed),
                    )
                },
                onAutoScrollToggleFromTopBar = {
                    val nextState = resolveAutoScrollUiStateOnToggle(
                        currentEnabled = autoScrollEnabled,
                        showReaderUi = showReaderUi,
                        autoScrollExpanded = autoScrollExpanded,
                    )
                    autoScrollEnabled = nextState.autoScrollEnabled
                    if (!nextState.autoScrollEnabled) {
                        onCancelAutoScrollHandoff()
                        autoScrollEndStableFrames = 0
                        autoScrollEndDwellActive = false
                    }
                    onSetShowReaderUi(nextState.showReaderUi)
                    autoScrollExpanded = nextState.autoScrollExpanded
                },
                onAutoScrollToggleFromFab = {
                    autoScrollEnabled = !autoScrollEnabled
                    if (autoScrollEnabled) {
                        onSetShowReaderUi(false)
                    } else {
                        onCancelAutoScrollHandoff()
                        autoScrollEndStableFrames = 0
                        autoScrollEndDwellActive = false
                    }
                },
                onAutoScrollToggleExpanded = { autoScrollExpanded = !autoScrollExpanded },
                onAutoScrollGoNow = {
                    autoScrollEndDwellActive = false
                    handleAutoScrollChapterEnd()
                },
                onAutoScrollStop = {
                    autoScrollEnabled = false
                    autoScrollEndDwellActive = false
                    autoScrollEndStableFrames = 0
                    onCancelAutoScrollHandoff()
                },
                onAutoScrollStay = {
                    autoScrollEnabled = false
                    autoScrollEndDwellActive = false
                    autoScrollEndStableFrames = 0
                    onCancelAutoScrollHandoff()
                },
                onOpenChapterList = {
                    appHaptics.tap()
                    showChapterList = true
                },
                onOpenWebView = { url ->
                    if (url.isNotBlank()) {
                        context.startActivity(
                            WebViewActivity.newIntent(
                                context = context,
                                url = url,
                                sourceId = state.novel.source,
                                title = state.novel.title,
                            ),
                        )
                    }
                },
                onScrollToTop = {
                    coroutineScope.launch {
                        if (showWebView) {
                            webViewInstance?.scrollTo(0, 0)
                        } else if (layout.usePageReader) {
                            position.pageTurnCurrentPage = 0
                            if (layout.pageReaderContentPages.isNotEmpty()) {
                                position.currentPageAnchor = capturePageReaderAnchor(layout.pageReaderContentPages, 0)
                            }
                            if (layout.pageReaderRendererRoute == NovelPageReaderRendererRoute.PAGE_TURN_RENDERER) {
                                position.pageTurnRequestedPage = 0
                            } else {
                                val firstVirtualPage = resolveComposePagerVirtualPageIndex(
                                    actualPageIndex = 0,
                                    hasPreviousChapter = layout.composePagerHasPreviousChapter,
                                ).coerceIn(0, (position.pagerState.pageCount - 1).coerceAtLeast(0))
                                position.pagerState.animateScrollToPage(firstVirtualPage)
                            }
                        } else {
                            textListState.animateScrollToItem(0)
                        }
                    }
                },
                onOpenSettings = { showSettings = true },
                onOpenTtsBehaviorSettings = { showTtsBehaviorSettings = true },
                onOpenGeminiDialog = { showGeminiDialog = true },
                onOpenGoogleDialog = { showGoogleDialog = true },
                onOpenPreviousChapterFromReader = { openPreviousChapterFromReader() },
                onOpenNextChapterFromReader = { openNextChapterFromReader() },
            )

            NovelReaderOverlaysDialogHost(
                state = state,
                actions = actions,
                showWebView = showWebView,
                usePageReader = layout.usePageReader,
                ttsPlacement = ttsPlacement,
                showSettings = showSettings,
                onDismissSettings = { showSettings = false },
                showChapterList = showChapterList,
                onDismissChapterList = { showChapterList = false },
                showTtsBehaviorSettings = showTtsBehaviorSettings,
                onDismissTtsBehaviorSettings = { showTtsBehaviorSettings = false },
                showGeminiDialog = showGeminiDialog,
                onDismissGeminiDialog = { showGeminiDialog = false },
                showGoogleDialog = showGoogleDialog,
                onDismissGoogleDialog = { showGoogleDialog = false },
                translationSwitchRequest = translationSwitchRequest,
                onDismissTranslationSwitchRequest = { translationSwitchRequest = null },
                onRequestGeminiTranslationStart = { profileId, forceRetranslate ->
                    requestGeminiTranslationStart(profileId, forceRetranslate)
                },
                onRequestGoogleTranslationStart = { requestGoogleTranslationStart() },
                activeImageActionsUrl = activeImageActionsUrl,
                onDismissImageActions = { activeImageActionsUrl = null },
                activeImageViewerUrl = activeImageViewerUrl,
                onDismissImageViewer = { activeImageViewerUrl = null },
                activeFootnoteDialog = activeFootnoteDialog,
                onDismissFootnoteDialog = { activeFootnoteDialog = null },
                lastCustomJsError = lastCustomJsError,
                onDismissCustomJsError = { lastCustomJsError = null },
                onReRunCustomJs = {
                    lastCustomJsError = null
                    customJsRunNonce++
                },
                coroutineScope = coroutineScope,
            )
        }
    }
}

private fun sanitizeNovelReaderSettings(
    settings: eu.kanade.tachiyomi.ui.reader.novel.setting.NovelReaderSettings,
): eu.kanade.tachiyomi.ui.reader.novel.setting.NovelReaderSettings {
    return settings.copy(
        theme = safeEnum(settings.theme, NovelReaderTheme.SYSTEM),
        appearanceMode = safeEnum(settings.appearanceMode, NovelReaderAppearanceMode.THEME),
        backgroundSource = safeEnum(settings.backgroundSource, NovelReaderBackgroundSource.PRESET),
        backgroundTexture = safeEnum(settings.backgroundTexture, NovelReaderBackgroundTexture.NONE),
        textAlign = safeEnum(settings.textAlign, TextAlign.SOURCE),
        pageTransitionStyle = safeEnum(settings.pageTransitionStyle, NovelPageTransitionStyle.SLIDE),
        bookFlipAnimationSpeed = safeEnum(
            settings.bookFlipAnimationSpeed,
            NovelBookFlipAnimationSpeed.SLOW,
        ),
        pageTurnSpeed = safeEnum(settings.pageTurnSpeed, NovelPageTurnSpeed.NORMAL),
        pageTurnIntensity = safeEnum(settings.pageTurnIntensity, NovelPageTurnIntensity.MEDIUM),
        pageTurnShadowIntensity = safeEnum(
            settings.pageTurnShadowIntensity,
            NovelPageTurnShadowIntensity.MEDIUM,
        ),
        pageTurnActivationZone = safeEnum(
            settings.pageTurnActivationZone,
            NovelPageTurnActivationZone.WIDE,
        ),
        translationProvider = safeEnum(
            settings.translationProvider,
            NovelTranslationProvider.GEMINI,
        ),
        geminiPromptMode = safeEnum(settings.geminiPromptMode, GeminiPromptMode.ADULT_18),
        geminiStylePreset = safeEnum(
            settings.geminiStylePreset,
            NovelTranslationStylePreset.PROFESSIONAL,
        ),
        ttsHighlightMode = safeEnum(settings.ttsHighlightMode, NovelTtsHighlightMode.AUTO),
    )
}

private class NovelReaderAppearanceState(
    val backgroundSelection: ReaderBackgroundSelection,
    val backgroundImageModel: Any?,
    val backgroundModeWebImageUrl: String?,
    val backgroundModeIdentity: String,
    val isEInkMode: Boolean,
    val appearanceMode: NovelReaderAppearanceMode,
    val isBackgroundMode: Boolean,
    val activeBackgroundTexture: NovelReaderBackgroundTexture,
    val activeOledEdgeGradient: Boolean,
    val isDarkTheme: Boolean,
    val textColor: Color,
    val chapterTitleTextColor: Color,
    val textBackground: Color,
    val selectedReaderFont: NovelReaderFontOption,
    val composeTypeface: android.graphics.Typeface?,
    val chapterTitleTypeface: android.graphics.Typeface?,
    val paragraphSpacing: androidx.compose.ui.unit.Dp,
)

@Composable
private fun rememberNovelReaderAppearanceState(
    state: NovelReaderScreenModel.State.Success,
    readerSettings: eu.kanade.tachiyomi.ui.reader.novel.setting.NovelReaderSettings,
    context: Context,
): NovelReaderAppearanceState {
    val missingCustomBackgroundMessage =
        stringResource(AYMR.strings.novel_reader_background_custom_missing_fallback)
    val customBackgroundId = state.readerSettings.customBackgroundId
    val customBackgroundPath = state.readerSettings.customBackgroundPath
    val customBackgroundItems = remember(
        customBackgroundId,
        customBackgroundPath,
    ) {
        if (
            customBackgroundPath.isNotBlank() &&
            customBackgroundId.isNotBlank() &&
            customBackgroundId == customBackgroundPath
        ) {
            ensureLegacyNovelReaderBackgroundItem(
                context = context,
                legacyPath = customBackgroundPath,
                preferredId = customBackgroundId,
            )
        }

        readNovelReaderCustomBackgroundItems(context)
    }
    val customBackgroundExists = remember(
        customBackgroundId,
        customBackgroundPath,
        customBackgroundItems,
    ) {
        val selectedPathFromCatalog = customBackgroundItems
            .firstOrNull { it.id == customBackgroundId }
            ?.absolutePath
        val candidatePath = selectedPathFromCatalog ?: customBackgroundPath
        candidatePath.isNotBlank() && File(candidatePath).exists()
    }
    val backgroundSource = readerSettings.backgroundSource
    val backgroundSelection = remember(
        backgroundSource,
        readerSettings.backgroundPresetId,
        customBackgroundId,
        customBackgroundPath,
        customBackgroundItems,
        customBackgroundExists,
    ) {
        resolveReaderBackgroundSelection(
            backgroundSource = backgroundSource,
            backgroundPresetId = readerSettings.backgroundPresetId,
            customBackgroundId = customBackgroundId,
            customBackgroundItems = customBackgroundItems,
            customBackgroundPath = customBackgroundPath,
            customBackgroundExists = customBackgroundExists,
        )
    }
    val backgroundImageModel = remember(backgroundSelection) {
        resolveReaderBackgroundImageModel(backgroundSelection)
    }
    val customBackgroundLuminance = remember(backgroundSelection.customPath) {
        backgroundSelection.customPath?.let(::sampleReaderBackgroundLuminance)
    }
    val effectiveBackgroundLuminance = remember(
        backgroundSelection.source,
        backgroundSelection.preset.isDarkPreferred,
        customBackgroundLuminance,
    ) {
        when (backgroundSelection.source) {
            NovelReaderBackgroundSource.PRESET -> {
                if (backgroundSelection.preset.isDarkPreferred) {
                    0.2f
                } else {
                    0.8f
                }
            }
            NovelReaderBackgroundSource.CUSTOM -> {
                customBackgroundLuminance ?: when (backgroundSelection.customIsDarkHint) {
                    true -> 0.2f
                    false -> 0.8f
                    null -> if (backgroundSelection.preset.isDarkPreferred) 0.2f else 0.8f
                }
            }
        }
    }
    val backgroundModeTextColor = remember(effectiveBackgroundLuminance) {
        resolveReaderTextColorForBackgroundMode(effectiveBackgroundLuminance)
    }
    val backgroundModeBaseColor = remember(backgroundSelection) {
        resolveReaderBackgroundBackdropColor(backgroundSelection)
    }
    val backgroundModeWebImageUrl = remember(backgroundSelection) {
        resolveReaderBackgroundWebImageUrl(backgroundSelection)
    }
    val backgroundModeIdentity = remember(backgroundSelection) {
        resolveReaderBackgroundIdentity(backgroundSelection)
    }
    val isEInkMode = AuroraTheme.colors.isEInk
    val appearanceMode = readerSettings.appearanceMode
    val isBackgroundMode = appearanceMode == NovelReaderAppearanceMode.BACKGROUND
    val activeBackgroundTexture = if (isBackgroundMode || isEInkMode) {
        NovelReaderBackgroundTexture.NONE
    } else {
        readerSettings.backgroundTexture
    }
    val activeOledEdgeGradient = if (isBackgroundMode || isEInkMode) {
        false
    } else {
        state.readerSettings.oledEdgeGradient == true
    }
    val theme = readerSettings.theme
    val isDarkTheme = when {
        isEInkMode -> AuroraTheme.colors.isDark
        else -> when (theme) {
            NovelReaderTheme.SYSTEM -> MaterialTheme.colorScheme.background.luminance() < 0.5f
            NovelReaderTheme.DARK -> true
            NovelReaderTheme.LIGHT -> false
        }
    }
    val fallbackTextColor = if (isEInkMode) {
        AuroraTheme.colors.textPrimary
    } else if (isDarkTheme) {
        androidx.compose.ui.graphics.Color(0xFFEDEDED)
    } else {
        androidx.compose.ui.graphics.Color(0xFF1A1A1A)
    }
    val fallbackBackground = if (isEInkMode) {
        AuroraTheme.colors.background
    } else if (isDarkTheme) {
        androidx.compose.ui.graphics.Color(0xFF121212)
    } else {
        androidx.compose.ui.graphics.Color.White
    }
    val themeModeTextColor = parseReaderColor(state.readerSettings.textColor)
        .takeIf { state.readerSettings.textColor?.isNotBlank() == true }
        ?: fallbackTextColor
    val themeModeBackground = parseReaderColor(state.readerSettings.backgroundColor)
        .takeIf { state.readerSettings.backgroundColor?.isNotBlank() == true }
        ?: fallbackBackground
    val globalTextColorOverride = parseReaderColor(state.readerSettings.globalTextColor)
    val textColor = when {
        isEInkMode -> AuroraTheme.colors.textPrimary
        else -> resolveEffectiveReaderTextColor(
            globalTextColor = globalTextColorOverride,
            isBackgroundMode = isBackgroundMode,
            backgroundModeTextColor = backgroundModeTextColor,
            themeModeTextColor = themeModeTextColor,
        )
    }
    val chapterTitleTextColor = textColor
    val textBackground = when {
        isEInkMode -> AuroraTheme.colors.background
        isBackgroundMode -> backgroundModeBaseColor
        else -> themeModeBackground
    }

    SideEffect {
        NovelReaderBackdropSession.update(textBackground)
    }

    LaunchedEffect(
        isBackgroundMode,
        isEInkMode,
        backgroundSource,
        customBackgroundPath,
        customBackgroundExists,
    ) {
        if (isBackgroundMode &&
            !isEInkMode &&
            backgroundSource == NovelReaderBackgroundSource.CUSTOM &&
            customBackgroundPath.isNotBlank() &&
            !customBackgroundExists
        ) {
            Toast.makeText(context, missingCustomBackgroundMessage, Toast.LENGTH_SHORT).show()
        }
    }
    val readerFontCatalog = remember(context) {
        buildNovelReaderFontCatalog(context)
    }
    val selectedReaderFont = remember(state.readerSettings.fontFamily, readerFontCatalog) {
        resolveNovelReaderSelectedFont(
            fonts = readerFontCatalog,
            selectedFontId = state.readerSettings.fontFamily,
        )
    }
    val composeTypeface = remember(
        selectedReaderFont.id,
        state.readerSettings.forceBoldText,
        state.readerSettings.forceItalicText,
        context,
    ) {
        loadNovelReaderTypeface(
            context = context,
            font = selectedReaderFont,
            forceBoldText = state.readerSettings.forceBoldText,
            forceItalicText = state.readerSettings.forceItalicText,
        )
    }
    val chapterTitleTypeface = remember(
        context,
        state.readerSettings.forceBoldText,
        state.readerSettings.forceItalicText,
    ) {
        novelReaderBuiltInFonts.firstOrNull { it.id == "domine" }?.let { font ->
            loadNovelReaderTypeface(
                context = context,
                font = font,
                forceBoldText = state.readerSettings.forceBoldText,
                forceItalicText = state.readerSettings.forceItalicText,
            )
        }
    }
    val paragraphSpacing = remember(state.readerSettings.paragraphSpacing) {
        resolveParagraphSpacingDp(state.readerSettings.paragraphSpacing)
    }

    return NovelReaderAppearanceState(
        backgroundSelection = backgroundSelection,
        backgroundImageModel = backgroundImageModel,
        backgroundModeWebImageUrl = backgroundModeWebImageUrl,
        backgroundModeIdentity = backgroundModeIdentity,
        isEInkMode = isEInkMode,
        appearanceMode = appearanceMode,
        isBackgroundMode = isBackgroundMode,
        activeBackgroundTexture = activeBackgroundTexture,
        activeOledEdgeGradient = activeOledEdgeGradient,
        isDarkTheme = isDarkTheme,
        textColor = textColor,
        chapterTitleTextColor = chapterTitleTextColor,
        textBackground = textBackground,
        selectedReaderFont = selectedReaderFont,
        composeTypeface = composeTypeface,
        chapterTitleTypeface = chapterTitleTypeface,
        paragraphSpacing = paragraphSpacing,
    )
}

private class NovelReaderLayoutState(
    val density: Density,
    val statusBarHeight: Int,
    val navigationBarHeight: Int,
    val appBarHeight: Int,
    val bottomBarHeight: Int,
    val statusBarTopPadding: androidx.compose.ui.unit.Dp,
    val volumeScrollStepPx: Float,
    val contentPaddingPx: androidx.compose.ui.unit.Dp,
    val ttsScrollTopPadding: androidx.compose.ui.unit.Dp,
    val scrollContentBlocks: List<NovelReaderScreenModel.ContentBlock>,
    val pageReaderTextBlocks: List<PlainPageReaderTextBlock>,
    val plainPageReaderTextBlocks: List<PlainPageReaderTextBlock>,
    val richScrollBlocks: List<NovelRichContentBlock>,
    val effectivePageViewportSize: IntSize,
    val novelSpreadColumns: Int,
    val spreadCutoutLeftPx: Int,
    val spreadCutoutRightPx: Int,
    val scrollCutoutLeftDp: androidx.compose.ui.unit.Dp,
    val scrollCutoutRightDp: androidx.compose.ui.unit.Dp,
    val spreadContentPadding: androidx.compose.ui.unit.Dp,
    val pageReaderStatusBarTopPadding: androidx.compose.ui.unit.Dp,
    val activePageTransitionStyle: NovelPageTransitionStyle,
    val pageReaderPages: List<List<PlainPageSlice>>,
    val richPageReaderBlockTexts: List<RichPageBlockText>,
    val richPageReaderPages: List<List<RichPageSlice>>,
    val usePageReader: Boolean,
    val useRichPageReader: Boolean,
    val pageReaderCharacterCounts: List<Int>,
    val pageReaderContentPages: List<NovelPageContentPage>,
    val nextChapterSeamlessPreview: SeamlessAdjacentPagesSlice,
    val previousChapterSeamlessPreview: SeamlessAdjacentPagesSlice,
    val pageReaderRendererRoute: NovelPageReaderRendererRoute,
    val pagedLayoutIdentity: NovelPageReaderLayoutIdentity,
    val pageReaderItemsCount: Int,
    val pageReaderSpreadSlotCount: Int,
    val composePagerHasPreviousChapter: Boolean,
    val composePagerHasNextChapter: Boolean,
    val composePagerVirtualPageCount: Int,
    val useRichNativeScroll: Boolean,
    val nativeScrollItemsCount: Int,
)

@Composable
private fun rememberNovelReaderLayoutAndPaginationState(
    state: NovelReaderScreenModel.State.Success,
    showReaderUi: Boolean,
    isBookMode: Boolean,
    showWebView: Boolean,
    seamlessChapterTransitionEnabled: Boolean,
    documentOwnerKey: Any,
    pageViewportSize: IntSize,
    appearance: NovelReaderAppearanceState,
    view: android.view.View,
    configuration: android.content.res.Configuration,
    context: Context,
): NovelReaderLayoutState {
    val density = LocalDensity.current
    val rootInsets = ViewCompat.getRootWindowInsets(view)
    val statusBarHeight = rootInsets
        ?.getInsetsIgnoringVisibility(WindowInsetsCompat.Type.statusBars())
        ?.top
        ?: rootInsets?.getInsets(WindowInsetsCompat.Type.statusBars())?.top
        ?: 0
    val navigationBarHeight = rootInsets
        ?.getInsetsIgnoringVisibility(WindowInsetsCompat.Type.navigationBars())
        ?.bottom
        ?: rootInsets?.getInsets(WindowInsetsCompat.Type.navigationBars())?.bottom
        ?: 0

    val appBarHeight = with(density) { (64.dp + statusBarHeight.toDp()).toPx().toInt() }
    val bottomBarHeight = with(density) { (80.dp + navigationBarHeight.toDp()).toPx().toInt() }
    val statusBarTopPadding = with(density) { statusBarHeight.toDp() }
    val volumeScrollStepPx = with(density) { (configuration.screenHeightDp.dp * 0.25f).toPx() }
    val baseContentPadding = MaterialTheme.padding.small
    val contentPaddingPx = with(density) {
        resolveReaderContentPaddingPx(
            showReaderUi = showReaderUi,
            basePaddingPx = baseContentPadding.roundToPx(),
        ).toDp()
    }
    val ttsScrollTopPadding = resolveNovelReaderTtsScrollTopPadding(
        hasActiveTtsSession = state.ttsUiState.activeSession != null,
        statusBarTopPadding = statusBarTopPadding,
    )
    val scrollContentBlocks = remember(state.chapter.id, state.contentBlocks) {
        state.contentBlocks.takeIf { it.isNotEmpty() }
            ?: state.textBlocks.map { NovelReaderScreenModel.ContentBlock.Text(it) }
    }
    val showPageChapterTitle = state.readerSettings.showPageChapterTitle
    val pageReaderTextBlocks = remember(state.chapter.id, scrollContentBlocks, showPageChapterTitle) {
        stripPageReaderChapterTitleBlocks(
            textBlocks = scrollContentBlocks
                .mapIndexedNotNull { index, block ->
                    val text = (block as? NovelReaderScreenModel.ContentBlock.Text)?.text
                        ?.takeIf { it.isNotBlank() }
                        ?: return@mapIndexedNotNull null
                    PlainPageReaderTextBlock(
                        sourceBlockIndex = index,
                        text = text,
                    )
                },
            chapterTitle = resolvePageReaderChapterTitleForFiltering(
                showPageChapterTitle = showPageChapterTitle,
                chapterTitle = state.chapter.name,
            ),
        )
    }
    val pageReaderImageBlocks = remember(state.chapter.id, scrollContentBlocks) {
        scrollContentBlocks.mapIndexedNotNull { index, block ->
            (block as? NovelReaderScreenModel.ContentBlock.Image)?.let { image ->
                PlainPageImageBlock(
                    sourceBlockIndex = index,
                    imageUrl = image.url,
                    contentDescription = image.alt,
                )
            }
        }
    }
    val richScrollBlocks = remember(state.chapter.id, state.richContentBlocks) {
        state.richContentBlocks
    }
    val pageReaderRichBlocks = remember(state.chapter.id, richScrollBlocks, showPageChapterTitle) {
        stripPageReaderChapterTitleRichBlocks(
            richBlocks = richScrollBlocks.withIndex().toList(),
            chapterTitle = resolvePageReaderChapterTitleForFiltering(
                showPageChapterTitle = showPageChapterTitle,
                chapterTitle = state.chapter.name,
            ),
        )
    }
    val shouldPaginatePageReader = shouldPaginateForPageReader(
        pageReaderEnabled = state.readerSettings.pageReader,
        contentBlocksCount = state.contentBlocks.size,
    )
    val pageReaderLayoutTextAlign = remember(
        state.readerSettings.textAlign,
        state.readerSettings.preserveSourceTextAlignInNative,
    ) {
        resolvePageReaderLayoutTextAlign(
            globalTextAlign = state.readerSettings.textAlign,
            preserveSourceTextAlignInNative = state.readerSettings.preserveSourceTextAlignInNative,
        )
    }
    val novelSpreadMinWidthPx = with(density) { NOVEL_SPREAD_MIN_WIDTH_DP.dp.roundToPx() }
    val configWidthPx = with(density) { configuration.screenWidthDp.dp.roundToPx() }
    val configHeightPx = with(density) { configuration.screenHeightDp.dp.roundToPx() }
    val effectivePageViewportSize = resolveEffectivePageReaderViewportSize(
        measuredWidthPx = pageViewportSize.width,
        measuredHeightPx = pageViewportSize.height,
        configWidthPx = configWidthPx,
        configHeightPx = configHeightPx,
    )
    val novelSpreadColumns = resolveNovelSpreadColumns(
        twoPageLandscapeEnabled = state.readerSettings.twoPageLandscape,
        viewportWidthPx = effectivePageViewportSize.width,
        viewportHeightPx = effectivePageViewportSize.height,
        minSpreadWidthPx = novelSpreadMinWidthPx,
    )
    val pageHorizontalSafeInsets = rememberNovelHorizontalSafeInsets(
        includeDisplayCutout = novelSpreadColumns <= 1 || state.readerSettings.spreadCutoutGuard,
    )
    val spreadCutoutLeftPx = with(density) { pageHorizontalSafeInsets.left.roundToPx() }
    val spreadCutoutRightPx = with(density) { pageHorizontalSafeInsets.right.roundToPx() }
    val scrollHorizontalSafeInsets = rememberNovelHorizontalSafeInsets()
    val scrollCutoutLeftDp = scrollHorizontalSafeInsets.left
    val scrollCutoutRightDp = scrollHorizontalSafeInsets.right
    val spreadContentPadding = if (novelSpreadColumns > 1) {
        contentPaddingPx + with(density) { NOVEL_SPREAD_VERTICAL_SAFE_DP.dp }
    } else {
        contentPaddingPx
    }
    val spreadContentPaddingPx = with(density) { spreadContentPadding.roundToPx() }
    val pageReaderCutoutTopPx = rootInsets
        ?.getInsetsIgnoringVisibility(WindowInsetsCompat.Type.displayCutout())
        ?.top ?: 0
    val pageReaderCutoutTop = with(density) { pageReaderCutoutTopPx.toDp() }
    val pageReaderCutoutBottomPx = rootInsets
        ?.getInsetsIgnoringVisibility(WindowInsetsCompat.Type.displayCutout())
        ?.bottom ?: 0
    val isReaderFullScreen = state.readerSettings.fullScreenMode
    val pageReaderStatusBarTopPadding = resolvePageReaderStableTopPadding(
        isFullScreen = isReaderFullScreen,
        cutoutTopDp = pageReaderCutoutTop,
        statusBarTopPaddingDp = statusBarTopPadding,
    )
    val pageReaderNavigationBarHeightPx = resolvePageReaderStableNavigationBarHeightPx(
        isFullScreen = isReaderFullScreen,
        cutoutBottomPx = pageReaderCutoutBottomPx,
        navigationBarHeightPx = navigationBarHeight,
    )
    val shouldPaginateRichForPageReader = shouldUseRichNativePageRenderer(
        richNativeRendererExperimentalEnabled = state.readerSettings.richNativeRendererExperimental,
        pageReaderEnabled = shouldPaginatePageReader,
        bionicReadingEnabled = state.readerSettings.bionicReading,
        richContentBlocks = state.richContentBlocks,
        richContentUnsupportedFeaturesDetected = state.richContentUnsupportedFeaturesDetected,
    )
    val shouldPaginatePlainForPageReader = shouldPaginatePageReader && !shouldPaginateRichForPageReader
    val baseMeasurementTextPaint = remember(context) {
        TextPaint().apply {
            set(TextView(context).paint)
        }
    }
    val activePageTransitionStyle = remember(
        state.readerSettings.pageTransitionStyle,
        appearance.isEInkMode,
    ) {
        resolveActivePageTransitionStyle(
            requestedStyle = state.readerSettings.pageTransitionStyle,
            pageTurnRendererSupported = true,
            isEInkMode = appearance.isEInkMode,
        )
    }
    val pageReaderTextSelectable =
        state.readerSettings.textSelectionEnabled ||
            state.readerSettings.selectedTextTranslationEnabled ||
            state.readerSettings.novelDictionaryEnabled
    val currentPaginationLayoutKey = PagePaginationLayoutKey(
        showPageChapterTitle = showPageChapterTitle,
        fontSize = state.readerSettings.fontSize,
        lineHeight = state.readerSettings.lineHeight,
        margin = state.readerSettings.margin,
        textAlign = state.readerSettings.textAlign,
        preserveSourceTextAlignInNative = state.readerSettings.preserveSourceTextAlignInNative,
        paragraphSpacing = state.readerSettings.paragraphSpacing,
        forceParagraphIndent = state.readerSettings.forceParagraphIndent,
        bionicReading = state.readerSettings.bionicReading,
        forceBoldText = state.readerSettings.forceBoldText,
        forceItalicText = state.readerSettings.forceItalicText,
        richNativeRendererExperimental = state.readerSettings.richNativeRendererExperimental,
        hyphenationEnabled = state.readerSettings.hyphenationEnabled,
        layoutTextAlign = pageReaderLayoutTextAlign,
        composeTypeface = appearance.composeTypeface,
        chapterTitleTypeface = appearance.chapterTitleTypeface,
        viewportSize = effectivePageViewportSize,
        contentPaddingPx = contentPaddingPx,
        spreadContentPaddingPx = spreadContentPaddingPx,
        statusBarTopPadding = pageReaderStatusBarTopPadding,
        navigationBarHeightPx = pageReaderNavigationBarHeightPx,
        spreadColumns = novelSpreadColumns,
        spreadCutoutLeftPx = spreadCutoutLeftPx,
        spreadCutoutRightPx = spreadCutoutRightPx,
        densityScale = density.density,
        fontScale = density.fontScale,
        textSelectable = pageReaderTextSelectable,
        readerTextColorArgb = if (appearance.isEInkMode) 0 else appearance.textColor.toArgb(),
        readerBackgroundColorArgb = if (appearance.isEInkMode) 0 else appearance.textBackground.toArgb(),
        isEInkMode = appearance.isEInkMode,
    )
    val chapterPaginationCache = remember { NovelPagePaginationCache() }

    val chapterPagination = rememberNovelChapterPagination(
        NovelChapterPaginationParams(
            state = state,
            pageReaderTextBlocks = pageReaderTextBlocks,
            pageReaderImageBlocks = pageReaderImageBlocks,
            pageReaderRichBlocks = pageReaderRichBlocks,
            shouldPaginatePageReader = shouldPaginatePageReader,
            shouldPaginatePlainForPageReader = shouldPaginatePlainForPageReader,
            shouldPaginateRichForPageReader = shouldPaginateRichForPageReader,
            currentPaginationLayoutKey = currentPaginationLayoutKey,
            baseMeasurementTextPaint = baseMeasurementTextPaint,
            chapterPaginationCache = chapterPaginationCache,
            effectivePageViewportSize = effectivePageViewportSize,
            density = density,
            contentPaddingPx = contentPaddingPx,
            spreadContentPaddingPx = spreadContentPaddingPx,
            pageReaderStatusBarTopPadding = pageReaderStatusBarTopPadding,
            pageReaderNavigationBarHeightPx = pageReaderNavigationBarHeightPx,
            pageReaderCutoutBottomPx = pageReaderCutoutBottomPx,
            novelSpreadColumns = novelSpreadColumns,
            spreadCutoutLeftPx = spreadCutoutLeftPx,
            spreadCutoutRightPx = spreadCutoutRightPx,
            showPageChapterTitle = showPageChapterTitle,
            isReaderFullScreen = isReaderFullScreen,
            composeTypeface = appearance.composeTypeface,
            chapterTitleTypeface = appearance.chapterTitleTypeface,
            pageReaderLayoutTextAlign = pageReaderLayoutTextAlign,
            pageReaderTextSelectable = pageReaderTextSelectable,
        ),
    )

    val seamlessAdjacentPreviews = rememberNovelSeamlessAdjacentPreviews(
        NovelSeamlessAdjacentPreviewsParams(
            state = state,
            usePageReader = chapterPagination.usePageReader,
            seamlessChapterTransitionEnabled = seamlessChapterTransitionEnabled,
            isBookMode = isBookMode,
            currentPaginationLayoutKey = currentPaginationLayoutKey,
            baseMeasurementTextPaint = baseMeasurementTextPaint,
            chapterPaginationCache = chapterPaginationCache,
            effectivePageViewportSize = effectivePageViewportSize,
            density = density,
            contentPaddingPx = contentPaddingPx,
            spreadContentPaddingPx = spreadContentPaddingPx,
            pageReaderStatusBarTopPadding = pageReaderStatusBarTopPadding,
            pageReaderNavigationBarHeightPx = pageReaderNavigationBarHeightPx,
            novelSpreadColumns = novelSpreadColumns,
            spreadCutoutLeftPx = spreadCutoutLeftPx,
            spreadCutoutRightPx = spreadCutoutRightPx,
            showPageChapterTitle = showPageChapterTitle,
            composeTypeface = appearance.composeTypeface,
            chapterTitleTypeface = appearance.chapterTitleTypeface,
            pageReaderLayoutTextAlign = pageReaderLayoutTextAlign,
            pageReaderTextSelectable = pageReaderTextSelectable,
        ),
    )

    val pageReaderRendererRoute = remember(chapterPagination.usePageReader, activePageTransitionStyle) {
        resolvePageReaderRendererRoute(
            usePageReader = chapterPagination.usePageReader,
            activeStyle = activePageTransitionStyle,
        )
    }
    val pagedLayoutIdentity = rememberNovelPageReaderLayoutIdentity(
        ownerKey = documentOwnerKey,
        contentPages = chapterPagination.pageReaderContentPages,
        viewportSize = effectivePageViewportSize,
        spreadColumns = novelSpreadColumns,
        rendererRoute = pageReaderRendererRoute,
    )
    val pageReaderItemsCount = chapterPagination.pageReaderContentPages.size
    val pageReaderSpreadSlotCount = resolveSpreadSlotCount(pageReaderItemsCount, novelSpreadColumns)
    val composePagerBoundaryPagesEnabled = resolveComposePagerBoundaryPagesEnabled(
        seamlessChapterTransitionEnabled = seamlessChapterTransitionEnabled,
        activePageTransitionStyle = activePageTransitionStyle,
    )
    val composePagerHasPreviousChapter = state.previousChapterId != null && composePagerBoundaryPagesEnabled
    val composePagerHasNextChapter = state.nextChapterId != null && composePagerBoundaryPagesEnabled
    val composePagerVirtualPageCount = remember(
        pageReaderSpreadSlotCount,
        composePagerHasPreviousChapter,
        composePagerHasNextChapter,
    ) {
        resolveComposePagerVirtualPageCount(
            contentPageCount = pageReaderSpreadSlotCount,
            hasPreviousChapter = composePagerHasPreviousChapter,
            hasNextChapter = composePagerHasNextChapter,
        )
    }
    val useRichNativeScroll = shouldUseRichNativeScrollRenderer(
        richNativeRendererExperimentalEnabled = state.readerSettings.richNativeRendererExperimental,
        showWebView = showWebView,
        usePageReader = chapterPagination.usePageReader,
        bionicReadingEnabled = state.readerSettings.bionicReading,
        richContentBlocks = richScrollBlocks,
        richContentUnsupportedFeaturesDetected = state.richContentUnsupportedFeaturesDetected,
        hasCustomStylesOrScripts = state.readerSettings.customCSS.isNotBlank() ||
            state.readerSettings.customJS.isNotBlank(),
    )
    val nativeScrollItemsCount = if (useRichNativeScroll) richScrollBlocks.size else scrollContentBlocks.size

    return NovelReaderLayoutState(
        density = density,
        statusBarHeight = statusBarHeight,
        navigationBarHeight = navigationBarHeight,
        appBarHeight = appBarHeight,
        bottomBarHeight = bottomBarHeight,
        statusBarTopPadding = statusBarTopPadding,
        volumeScrollStepPx = volumeScrollStepPx,
        contentPaddingPx = contentPaddingPx,
        ttsScrollTopPadding = ttsScrollTopPadding,
        scrollContentBlocks = scrollContentBlocks,
        pageReaderTextBlocks = pageReaderTextBlocks,
        plainPageReaderTextBlocks = chapterPagination.plainPageReaderTextBlocks,
        richScrollBlocks = richScrollBlocks,
        effectivePageViewportSize = effectivePageViewportSize,
        novelSpreadColumns = novelSpreadColumns,
        spreadCutoutLeftPx = spreadCutoutLeftPx,
        spreadCutoutRightPx = spreadCutoutRightPx,
        scrollCutoutLeftDp = scrollCutoutLeftDp,
        scrollCutoutRightDp = scrollCutoutRightDp,
        spreadContentPadding = spreadContentPadding,
        pageReaderStatusBarTopPadding = pageReaderStatusBarTopPadding,
        activePageTransitionStyle = activePageTransitionStyle,
        pageReaderPages = chapterPagination.pageReaderPages,
        richPageReaderBlockTexts = chapterPagination.richPageReaderBlockTexts,
        richPageReaderPages = chapterPagination.richPageReaderPages,
        usePageReader = chapterPagination.usePageReader,
        useRichPageReader = chapterPagination.useRichPageReader,
        pageReaderCharacterCounts = chapterPagination.pageReaderCharacterCounts,
        pageReaderContentPages = chapterPagination.pageReaderContentPages,
        nextChapterSeamlessPreview = seamlessAdjacentPreviews.next,
        previousChapterSeamlessPreview = seamlessAdjacentPreviews.previous,
        pageReaderRendererRoute = pageReaderRendererRoute,
        pagedLayoutIdentity = pagedLayoutIdentity,
        pageReaderItemsCount = pageReaderItemsCount,
        pageReaderSpreadSlotCount = pageReaderSpreadSlotCount,
        composePagerHasPreviousChapter = composePagerHasPreviousChapter,
        composePagerHasNextChapter = composePagerHasNextChapter,
        composePagerVirtualPageCount = composePagerVirtualPageCount,
        useRichNativeScroll = useRichNativeScroll,
        nativeScrollItemsCount = nativeScrollItemsCount,
    )
}

private class NovelReaderPositionState(
    val pagerState: androidx.compose.foundation.pager.PagerState,
    val pageTurnCurrentPageState: androidx.compose.runtime.MutableIntState,
    val pageTurnRequestedPageState: androidx.compose.runtime.MutableIntState,
    val appliedPagerRestoreChapterIdState: androidx.compose.runtime.MutableLongState,
    val pageTurnChapterNavigationRequestState: androidx.compose.runtime.MutableState<PageTurnChapterNavigationRequest?>,
    val pageTurnChapterNavigationRequestTokenState: androidx.compose.runtime.MutableState<Long>,
    val currentPageAnchorState: androidx.compose.runtime.MutableState<NovelPageReaderAnchor?>,
    val isInitialPositionRestoredState: androidx.compose.runtime.MutableState<Boolean>,
    val appliedNativeScrollRestoreChapterId: LongArray,
    val pageReaderProgressPageIndexState: State<Int>,
    val isPagedReflowPending: Boolean,
    val syncedPagedReflowTargetPage: Int?,
    val suppressBoundaryChapterNavigation: Boolean,
    val getLatestPageReaderProgressPageIndex: () -> Int,
    val getLatestPageReaderItemsCount: () -> Int,
    val getLatestHasCompletedInitialReaderLayout: () -> Boolean,
    val getLatestIsInitialPositionRestored: () -> Boolean,
    val getLatestIsPagedReflowPending: () -> Boolean,
    val getLatestPageTurnRequestedPage: () -> Int,
) {
    var pageTurnCurrentPage: Int by pageTurnCurrentPageState
    var pageTurnRequestedPage: Int by pageTurnRequestedPageState
    var appliedPagerRestoreChapterId: Long by appliedPagerRestoreChapterIdState
    var pageTurnChapterNavigationRequest: PageTurnChapterNavigationRequest?
        by pageTurnChapterNavigationRequestState
    var pageTurnChapterNavigationRequestToken: Long by pageTurnChapterNavigationRequestTokenState
    var currentPageAnchor: NovelPageReaderAnchor? by currentPageAnchorState
    var isInitialPositionRestored: Boolean by isInitialPositionRestoredState
    val pageReaderProgressPageIndex: Int by pageReaderProgressPageIndexState
}

@Composable
private fun rememberNovelReaderPositionAndReflowState(
    state: NovelReaderScreenModel.State.Success,
    isBookMode: Boolean,
    showWebView: Boolean,
    documentOwnerKey: Any,
    pageViewportSize: IntSize,
    hasCompletedInitialReaderLayout: Boolean,
    chapterHandoffTarget: NovelReaderPageReaderHandoffTarget,
    textListState: androidx.compose.foundation.lazy.LazyListState,
    layout: NovelReaderLayoutState,
): NovelReaderPositionState {
    val usePageReader = layout.usePageReader
    val pageReaderRendererRoute = layout.pageReaderRendererRoute
    val pagedLayoutIdentity = layout.pagedLayoutIdentity
    val pageReaderContentPages = layout.pageReaderContentPages
    val pageReaderItemsCount = layout.pageReaderItemsCount
    val pageReaderSpreadSlotCount = layout.pageReaderSpreadSlotCount
    val novelSpreadColumns = layout.novelSpreadColumns
    val composePagerHasPreviousChapter = layout.composePagerHasPreviousChapter
    val composePagerHasNextChapter = layout.composePagerHasNextChapter
    val composePagerVirtualPageCount = layout.composePagerVirtualPageCount
    val nativeScrollItemsCount = layout.nativeScrollItemsCount

    val initialSavedRawProgress = remember(state.chapter.id, usePageReader) {
        state.lastSavedRawProgress
    }
    val initialContentPage = resolveInitialPageReaderPage(
        savedRawProgress = initialSavedRawProgress,
        pageCount = pageReaderItemsCount.coerceAtLeast(1),
        chapterHandoffTarget = chapterHandoffTarget,
    )
    val initialContentSpreadSlot = resolveSpreadSlotForPageIndex(initialContentPage, novelSpreadColumns)
    val initialPagerPage = if (pageReaderRendererRoute == NovelPageReaderRendererRoute.COMPOSE_PAGER) {
        resolveComposePagerVirtualPageIndex(
            actualPageIndex = initialContentSpreadSlot,
            hasPreviousChapter = composePagerHasPreviousChapter,
        )
    } else {
        initialContentSpreadSlot
    }
    val pagerState = key(state.chapter.id) {
        rememberPagerState(
            initialPage = initialPagerPage,
            pageCount = {
                if (pageReaderRendererRoute == NovelPageReaderRendererRoute.COMPOSE_PAGER) {
                    composePagerVirtualPageCount.coerceAtLeast(1)
                } else {
                    pageReaderSpreadSlotCount.coerceAtLeast(1)
                }
            },
        )
    }
    val pageTurnCurrentPageState = remember(state.chapter.id) {
        mutableIntStateOf(resolveSpreadSlotFirstPageIndex(initialContentSpreadSlot, novelSpreadColumns))
    }
    var pageTurnCurrentPage by pageTurnCurrentPageState
    val pageTurnRequestedPageState = remember(state.chapter.id) {
        mutableIntStateOf(-1)
    }
    var pageTurnRequestedPage by pageTurnRequestedPageState
    val appliedPagerRestoreChapterIdState = remember { mutableLongStateOf(-1L) }
    var appliedPagerRestoreChapterId by appliedPagerRestoreChapterIdState
    val pageTurnChapterNavigationRequestState = remember(state.chapter.id) {
        mutableStateOf<PageTurnChapterNavigationRequest?>(null)
    }
    val pageTurnChapterNavigationRequestTokenState = remember(state.chapter.id) {
        mutableStateOf(0L)
    }
    val currentPageAnchorState = remember(state.chapter.id) {
        mutableStateOf<NovelPageReaderAnchor?>(null)
    }
    var currentPageAnchor by currentPageAnchorState
    var acknowledgedPagedLayoutIdentity by remember(state.chapter.id) {
        mutableStateOf<Any?>(null)
    }
    var anchoredSpreadColumns by remember(state.chapter.id) {
        mutableIntStateOf(novelSpreadColumns)
    }
    var anchoredRendererRoute by remember(state.chapter.id) {
        mutableStateOf(pageReaderRendererRoute)
    }
    val isInitialPositionRestoredState = remember(state.chapter.id, usePageReader) {
        mutableStateOf(false)
    }
    var isInitialPositionRestored by isInitialPositionRestoredState

    val expectedInitialRestoredPage = resolveSpreadSlotFirstPageIndex(
        initialContentSpreadSlot,
        novelSpreadColumns,
    )
    LaunchedEffect(
        state.chapter.id,
        usePageReader,
        hasCompletedInitialReaderLayout,
        pageReaderRendererRoute,
        pageReaderItemsCount,
        composePagerHasPreviousChapter,
        composePagerHasNextChapter,
        initialPagerPage,
        expectedInitialRestoredPage,
    ) {
        if (!usePageReader) {
            if (appliedPagerRestoreChapterId == state.chapter.id) {
                appliedPagerRestoreChapterId = -1L
            }
            return@LaunchedEffect
        }
        if (appliedPagerRestoreChapterId == state.chapter.id) return@LaunchedEffect
        if (isBookMode) {
            appliedPagerRestoreChapterId = state.chapter.id
            return@LaunchedEffect
        }
        if (!hasCompletedInitialReaderLayout || pageReaderItemsCount <= 0) return@LaunchedEffect
        val restoredRealPage = initialContentPage.coerceIn(0, pageReaderItemsCount - 1)
        currentPageAnchor = capturePageReaderAnchor(pageReaderContentPages, restoredRealPage)
        if (pageReaderRendererRoute == NovelPageReaderRendererRoute.COMPOSE_PAGER) {
            val restoreWon = pagerState.currentPage == initialPagerPage ||
                restoreNovelPagerPageAfterUserInput(pagerState, initialPagerPage)
            val settledRealPage = if (restoreWon) {
                expectedInitialRestoredPage
            } else {
                val settledSlot = resolveComposePagerActualPageIndex(
                    currentPage = pagerState.currentPage,
                    contentPageCount = pageReaderSpreadSlotCount,
                    hasPreviousChapter = composePagerHasPreviousChapter,
                ).coerceIn(0, (pageReaderSpreadSlotCount - 1).coerceAtLeast(0))
                resolveSpreadSlotFirstPageIndex(settledSlot, novelSpreadColumns)
                    .coerceIn(0, pageReaderItemsCount - 1)
            }
            if (!restoreWon) {
                currentPageAnchor = capturePageReaderAnchor(pageReaderContentPages, settledRealPage)
            }
            pageTurnCurrentPage = settledRealPage
            isInitialPositionRestored = true
        } else {
            val needsPageTurnSnap = pageTurnCurrentPage != expectedInitialRestoredPage
            pageTurnCurrentPage = expectedInitialRestoredPage
            if (needsPageTurnSnap) {
                pageTurnRequestedPage = expectedInitialRestoredPage
            } else {
                isInitialPositionRestored = true
            }
        }
        appliedPagerRestoreChapterId = state.chapter.id
        acknowledgedPagedLayoutIdentity = pagedLayoutIdentity
        anchoredSpreadColumns = novelSpreadColumns
        anchoredRendererRoute = pageReaderRendererRoute
    }

    val appliedNativeScrollRestoreChapterId = remember { longArrayOf(-1L) }
    LaunchedEffect(
        state.chapter.id,
        usePageReader,
        showWebView,
        nativeScrollItemsCount,
        chapterHandoffTarget,
    ) {
        if (usePageReader || showWebView) {
            if (appliedNativeScrollRestoreChapterId[0] == state.chapter.id) {
                appliedNativeScrollRestoreChapterId[0] = -1L
            }
            return@LaunchedEffect
        }
        if (appliedNativeScrollRestoreChapterId[0] == state.chapter.id) return@LaunchedEffect
        if (isBookMode) {
            appliedNativeScrollRestoreChapterId[0] = state.chapter.id
            return@LaunchedEffect
        }
        if (nativeScrollItemsCount <= 0) return@LaunchedEffect
        appliedNativeScrollRestoreChapterId[0] = state.chapter.id
        val targetIndex = resolveInitialNativeReaderIndex(
            nativeLastSavedIndex = state.lastSavedIndex,
            savedPageReaderProgress = state.lastSavedPageReaderProgress,
            itemCount = nativeScrollItemsCount,
            chapterHandoffTarget = chapterHandoffTarget,
            savedWebProgressPercent = state.lastSavedWebProgressPercent,
        ).coerceIn(0, (nativeScrollItemsCount - 1).coerceAtLeast(0))
        val targetOffset = if (
            chapterHandoffTarget != NovelReaderPageReaderHandoffTarget.SAVED ||
            state.lastSavedPageReaderProgress != null ||
            (state.lastSavedIndex <= 0 && state.lastSavedWebProgressPercent > 0)
        ) {
            0
        } else {
            state.lastSavedScrollOffsetPx.coerceAtLeast(0)
        }
        textListState.scrollToItem(targetIndex, targetOffset)
    }

    var anchoredNativeScrollState by remember(documentOwnerKey) {
        mutableStateOf<NovelNativeScrollViewportAnchor?>(null)
    }
    LaunchedEffect(
        documentOwnerKey,
        textListState,
        nativeScrollItemsCount,
        usePageReader,
        showWebView,
        isBookMode,
        pageViewportSize.width,
    ) {
        if (isBookMode || usePageReader || showWebView || nativeScrollItemsCount <= 0) {
            return@LaunchedEffect
        }
        val targetWidthPx = pageViewportSize.width
        if (targetWidthPx <= 0) return@LaunchedEffect

        val previousAnchor = anchoredNativeScrollState
        if (
            previousAnchor != null &&
            previousAnchor.viewportWidthPx > 0 &&
            previousAnchor.viewportWidthPx != targetWidthPx &&
            appliedNativeScrollRestoreChapterId[0] == state.chapter.id
        ) {
            val safeIndex = previousAnchor.firstVisibleItemIndex.coerceIn(0, nativeScrollItemsCount - 1)
            val restored = restoreNovelNativeScrollViewportAnchor(
                listState = textListState,
                anchor = previousAnchor,
                targetItemIndex = safeIndex,
            )
            if (restored) {
                anchoredNativeScrollState = previousAnchor.copy(
                    firstVisibleItemIndex = safeIndex,
                    viewportWidthPx = targetWidthPx,
                )
            }
        }

        snapshotFlow {
            val visibleItem = textListState.layoutInfo.visibleItemsInfo.firstOrNull {
                it.index == textListState.firstVisibleItemIndex
            } ?: textListState.layoutInfo.visibleItemsInfo.firstOrNull()
            val fraction = visibleItem?.let {
                resolveNativeScrollItemFraction(
                    scrollOffsetPx = textListState.firstVisibleItemScrollOffset,
                    itemHeightPx = it.size,
                )
            } ?: 0f
            textListState.firstVisibleItemIndex to fraction
        }
            .distinctUntilChanged()
            .collectLatest { (index, fraction) ->
                if (appliedNativeScrollRestoreChapterId[0] == state.chapter.id) {
                    anchoredNativeScrollState = NovelNativeScrollViewportAnchor(
                        firstVisibleItemIndex = index,
                        withinItemFraction = fraction,
                        viewportWidthPx = targetWidthPx,
                    )
                }
            }
    }

    val pageReaderProgressPageIndexState = remember(
        pageReaderRendererRoute,
        pagerState.currentPage,
        pageTurnCurrentPage,
        composePagerHasPreviousChapter,
        pageReaderSpreadSlotCount,
        pageReaderItemsCount,
        novelSpreadColumns,
    ) {
        derivedStateOf {
            val slotOrRealIndex = resolvePageReaderCurrentPage(
                pageReaderRendererRoute = pageReaderRendererRoute,
                pagerCurrentPage = pagerState.currentPage,
                pageTurnCurrentPage = pageTurnCurrentPage,
                composePagerContentPageCount = pageReaderSpreadSlotCount,
                composePagerHasPreviousChapter = composePagerHasPreviousChapter,
                pageTurnContentPageCount = pageReaderItemsCount,
                pageTurnHasPreviousChapter = composePagerHasPreviousChapter,
            )
            if (pageReaderRendererRoute == NovelPageReaderRendererRoute.COMPOSE_PAGER) {
                resolveSpreadSlotFirstPageIndex(slotOrRealIndex, novelSpreadColumns)
            } else {
                slotOrRealIndex
            }
        }
    }
    val pageReaderProgressPageIndex by pageReaderProgressPageIndexState

    val isPagedReflowPending = usePageReader &&
        !isBookMode &&
        hasCompletedInitialReaderLayout &&
        isInitialPositionRestored &&
        appliedPagerRestoreChapterId == state.chapter.id &&
        pageReaderItemsCount > 0 &&
        (
            acknowledgedPagedLayoutIdentity !== pagedLayoutIdentity ||
                anchoredSpreadColumns != novelSpreadColumns ||
                anchoredRendererRoute != pageReaderRendererRoute
            )
    val syncedPagedReflowTargetPage = if (isPagedReflowPending) {
        val anchor = currentPageAnchor
        if (anchor != null) {
            resolveAnchoredPageReaderPageIndex(anchor, pageReaderContentPages)
        } else {
            pageReaderProgressPageIndex.coerceIn(0, (pageReaderItemsCount - 1).coerceAtLeast(0))
        }
    } else {
        null
    }
    val suppressBoundaryChapterNavigation = !hasCompletedInitialReaderLayout ||
        !isInitialPositionRestored ||
        isPagedReflowPending ||
        pageTurnRequestedPage >= 0

    LaunchedEffect(
        state.chapter.id,
        usePageReader,
        hasCompletedInitialReaderLayout,
        isInitialPositionRestored,
        pagedLayoutIdentity,
        novelSpreadColumns,
        pageReaderRendererRoute,
        composePagerHasPreviousChapter,
    ) {
        if (!usePageReader || isBookMode) return@LaunchedEffect
        if (
            !hasCompletedInitialReaderLayout ||
            !isInitialPositionRestored ||
            appliedPagerRestoreChapterId != state.chapter.id ||
            pageReaderItemsCount <= 0
        ) {
            return@LaunchedEffect
        }
        val reflowNeeded = acknowledgedPagedLayoutIdentity !== pagedLayoutIdentity ||
            anchoredSpreadColumns != novelSpreadColumns ||
            anchoredRendererRoute != pageReaderRendererRoute
        if (!reflowNeeded) return@LaunchedEffect

        val targetRealPage = (
            syncedPagedReflowTargetPage
                ?: pageReaderProgressPageIndex.coerceIn(0, pageReaderItemsCount - 1)
            ).coerceIn(0, pageReaderItemsCount - 1)
        val targetSlot = resolveSpreadSlotForPageIndex(targetRealPage, novelSpreadColumns)
        val slotFirstPage = resolveSpreadSlotFirstPageIndex(targetSlot, novelSpreadColumns)
        val maxVirtualPage = if (pageReaderRendererRoute == NovelPageReaderRendererRoute.COMPOSE_PAGER) {
            (composePagerVirtualPageCount - 1).coerceAtLeast(0)
        } else {
            (pageReaderSpreadSlotCount - 1).coerceAtLeast(0)
        }
        val targetVirtualPage = if (pageReaderRendererRoute == NovelPageReaderRendererRoute.COMPOSE_PAGER) {
            resolveComposePagerVirtualPageIndex(
                actualPageIndex = targetSlot,
                hasPreviousChapter = composePagerHasPreviousChapter,
            )
        } else {
            targetSlot
        }.coerceIn(0, maxVirtualPage)

        currentPageAnchor = resolvePageReaderAnchorAfterReflow(
            existingAnchor = currentPageAnchor,
            contentPages = pageReaderContentPages,
            targetPageIndex = targetRealPage,
        )
        if (pageReaderRendererRoute == NovelPageReaderRendererRoute.COMPOSE_PAGER) {
            val restoreWon = pagerState.currentPage == targetVirtualPage ||
                restoreNovelPagerPageAfterUserInput(pagerState, targetVirtualPage)
            val settledRealPage = if (restoreWon) {
                slotFirstPage
            } else {
                val settledSlot = resolveComposePagerActualPageIndex(
                    currentPage = pagerState.currentPage,
                    contentPageCount = pageReaderSpreadSlotCount,
                    hasPreviousChapter = composePagerHasPreviousChapter,
                ).coerceIn(0, (pageReaderSpreadSlotCount - 1).coerceAtLeast(0))
                resolveSpreadSlotFirstPageIndex(settledSlot, novelSpreadColumns)
                    .coerceIn(0, pageReaderItemsCount - 1)
            }
            if (!restoreWon) {
                currentPageAnchor = capturePageReaderAnchor(pageReaderContentPages, settledRealPage)
            }
            pageTurnCurrentPage = settledRealPage
            acknowledgedPagedLayoutIdentity = pagedLayoutIdentity
            anchoredSpreadColumns = novelSpreadColumns
            anchoredRendererRoute = pageReaderRendererRoute
        } else {
            pageTurnCurrentPage = slotFirstPage
            pageTurnRequestedPage = slotFirstPage
            acknowledgedPagedLayoutIdentity = pagedLayoutIdentity
            anchoredSpreadColumns = novelSpreadColumns
            anchoredRendererRoute = pageReaderRendererRoute
        }
    }

    LaunchedEffect(
        state.chapter.id,
        appliedPagerRestoreChapterId,
        hasCompletedInitialReaderLayout,
        pageReaderItemsCount,
        expectedInitialRestoredPage,
        pageReaderProgressPageIndex,
        pageTurnRequestedPage,
    ) {
        if (
            hasCompletedInitialReaderLayout &&
            appliedPagerRestoreChapterId == state.chapter.id &&
            pageReaderItemsCount > 0 &&
            pageTurnRequestedPage < 0 &&
            pageReaderProgressPageIndex == expectedInitialRestoredPage
        ) {
            isInitialPositionRestored = true
        }
    }

    LaunchedEffect(
        state.chapter.id,
        usePageReader,
        hasCompletedInitialReaderLayout,
        isInitialPositionRestored,
        isPagedReflowPending,
        pageTurnRequestedPage,
        pageReaderProgressPageIndex,
        pageReaderItemsCount,
    ) {
        if (
            !usePageReader ||
            isBookMode ||
            !hasCompletedInitialReaderLayout ||
            !isInitialPositionRestored ||
            isPagedReflowPending ||
            pageTurnRequestedPage >= 0 ||
            pageReaderItemsCount <= 0
        ) {
            return@LaunchedEffect
        }
        currentPageAnchor = resolveNextPageReaderAnchor(
            existingAnchor = currentPageAnchor,
            contentPages = pageReaderContentPages,
            settledPageIndex = pageReaderProgressPageIndex,
            spreadColumns = novelSpreadColumns,
        )
    }

    val latestPageReaderProgressPageIndex by rememberUpdatedState(pageReaderProgressPageIndex)
    val latestPageReaderItemsCount by rememberUpdatedState(pageReaderItemsCount)
    val latestHasCompletedInitialReaderLayout by rememberUpdatedState(hasCompletedInitialReaderLayout)
    val latestIsInitialPositionRestored by rememberUpdatedState(isInitialPositionRestored)
    val latestIsPagedReflowPending by rememberUpdatedState(isPagedReflowPending)
    val latestPageTurnRequestedPage by rememberUpdatedState(pageTurnRequestedPage)

    return NovelReaderPositionState(
        pagerState = pagerState,
        pageTurnCurrentPageState = pageTurnCurrentPageState,
        pageTurnRequestedPageState = pageTurnRequestedPageState,
        appliedPagerRestoreChapterIdState = appliedPagerRestoreChapterIdState,
        pageTurnChapterNavigationRequestState = pageTurnChapterNavigationRequestState,
        pageTurnChapterNavigationRequestTokenState = pageTurnChapterNavigationRequestTokenState,
        currentPageAnchorState = currentPageAnchorState,
        isInitialPositionRestoredState = isInitialPositionRestoredState,
        appliedNativeScrollRestoreChapterId = appliedNativeScrollRestoreChapterId,
        pageReaderProgressPageIndexState = pageReaderProgressPageIndexState,
        isPagedReflowPending = isPagedReflowPending,
        syncedPagedReflowTargetPage = syncedPagedReflowTargetPage,
        suppressBoundaryChapterNavigation = suppressBoundaryChapterNavigation,
        getLatestPageReaderProgressPageIndex = { latestPageReaderProgressPageIndex },
        getLatestPageReaderItemsCount = { latestPageReaderItemsCount },
        getLatestHasCompletedInitialReaderLayout = { latestHasCompletedInitialReaderLayout },
        getLatestIsInitialPositionRestored = { latestIsInitialPositionRestored },
        getLatestIsPagedReflowPending = { latestIsPagedReflowPending },
        getLatestPageTurnRequestedPage = { latestPageTurnRequestedPage },
    )
}

private class NovelReaderTtsAndProgressState(
    val ttsHighlightPalette: NovelTtsHighlightPalette,
    val ttsHighlightState: NovelReaderTtsHighlightState?,
    val ttsHighlightColor: Color,
    val currentTtsStartRequestState: State<NovelTtsPlaybackStartRequest>,
    val readingProgressPercentState: State<Int>,
    val totalWords: Int,
    val readWordsState: State<Int>,
    val remainingMinutes: Int?,
    val showBottomInfoOverlay: Boolean,
) {
    val currentTtsStartRequest: NovelTtsPlaybackStartRequest by currentTtsStartRequestState
    val readingProgressPercent: Int by readingProgressPercentState
    val readWords: Int by readWordsState
}

@Composable
private fun rememberNovelReaderTtsAndProgressState(
    state: NovelReaderScreenModel.State.Success,
    showReaderUi: Boolean,
    isBookMode: Boolean,
    showWebView: Boolean,
    webViewInstance: WebView?,
    webProgressPercent: Int,
    textListState: androidx.compose.foundation.lazy.LazyListState,
    bookContentHandle: NovelBookContentHandle,
    appearance: NovelReaderAppearanceState,
    layout: NovelReaderLayoutState,
    position: NovelReaderPositionState,
    onSyncTtsChapter: ((Long) -> Unit)?,
    onPauseTtsForManualNavigation: (NovelTtsPlaybackStartRequest) -> Unit,
): NovelReaderTtsAndProgressState {
    val latestWebView by rememberUpdatedState(webViewInstance)
    val usePageReader = layout.usePageReader
    val useRichPageReader = layout.useRichPageReader
    val pageReaderPages = layout.pageReaderPages
    val richPageReaderPages = layout.richPageReaderPages
    val pageReaderTextBlocks = layout.plainPageReaderTextBlocks
    val richPageReaderBlockTexts = layout.richPageReaderBlockTexts
    val scrollContentBlocks = layout.scrollContentBlocks
    val richScrollBlocks = layout.richScrollBlocks
    val pageReaderItemsCount = layout.pageReaderItemsCount
    val nativeScrollItemsCount = layout.nativeScrollItemsCount
    val useRichNativeScroll = layout.useRichNativeScroll
    val pageReaderProgressPageIndex = position.pageReaderProgressPageIndex

    var requestedTtsChapterSyncTarget by remember(state.chapter.id) { mutableStateOf<Long?>(null) }
    var pendingProgrammaticTtsBlockIndex by remember(state.chapter.id) { mutableStateOf<Int?>(null) }
    var suppressManualTtsPauseUntilMs by remember(state.chapter.id) { mutableLongStateOf(0L) }

    val pageReaderTtsNavigationAdapter = remember(
        position.pagerState,
        layout.pageReaderRendererRoute,
        layout.composePagerHasPreviousChapter,
        layout.novelSpreadColumns,
        pageReaderItemsCount,
    ) {
        PageReaderTtsNavigationAdapter(
            navigator = object : PageReaderTtsNavigator {
                override suspend fun scrollToPage(pageIndex: Int) {
                    val spreadSlot = resolveSpreadSlotForPageIndex(pageIndex, layout.novelSpreadColumns)
                    val slotFirstPage = resolveSpreadSlotFirstPageIndex(spreadSlot, layout.novelSpreadColumns)
                        .coerceIn(0, (pageReaderItemsCount - 1).coerceAtLeast(0))
                    position.pageTurnCurrentPage = slotFirstPage
                    if (layout.pageReaderRendererRoute == NovelPageReaderRendererRoute.PAGE_TURN_RENDERER) {
                        position.pageTurnRequestedPage = slotFirstPage
                    } else {
                        val targetPage = resolveComposePagerVirtualPageIndex(
                            actualPageIndex = spreadSlot,
                            hasPreviousChapter = layout.composePagerHasPreviousChapter,
                        ).coerceIn(0, (position.pagerState.pageCount - 1).coerceAtLeast(0))
                        position.pagerState.scrollToPage(targetPage)
                    }
                }
            },
        )
    }
    val nativeScrollTtsNavigationAdapter = remember(textListState) {
        NativeScrollTtsNavigationAdapter(
            navigator = object : NativeScrollTtsNavigator {
                override suspend fun scrollToBlock(blockIndex: Int, scrollOffsetPx: Int) {
                    textListState.scrollToItem(blockIndex, scrollOffsetPx)
                }
            },
        )
    }
    val ttsHighlightPalette = resolveNovelTtsHighlightPalette(
        accent = MaterialTheme.colorScheme.primary,
        backgroundColor = appearance.textBackground,
    )
    val latestTtsHighlightPalette by rememberUpdatedState(ttsHighlightPalette)
    val webViewTtsNavigationAdapter = remember(state.chapter.id, scrollContentBlocks.size) {
        WebViewTtsNavigationAdapter(
            navigator = object : WebViewTtsNavigator {
                override suspend fun evaluateJavascript(script: String): String? {
                    val view = latestWebView ?: return null
                    if (!view.settings.javaScriptEnabled) return null
                    return suspendCancellableCoroutine { continuation ->
                        view.post {
                            view.evaluateJavascript(script) { result ->
                                if (continuation.isActive) {
                                    continuation.resume(result)
                                }
                            }
                        }
                    }
                }
            },
            totalBlocks = scrollContentBlocks.size.coerceAtLeast(1),
            highlightCss = { latestTtsHighlightPalette.toChapterWebViewCss() },
        )
    }
    val bookTtsBlockAnchor = bookContentHandle.ttsBlockAnchor
    val bookTtsNavigationAdapter = bookContentHandle.ttsNavigationAdapter
    SideEffect {
        pageReaderTtsNavigationAdapter.hashCode()
        nativeScrollTtsNavigationAdapter.hashCode()
        webViewTtsNavigationAdapter.hashCode()
        bookTtsNavigationAdapter?.hashCode()
    }

    val pageReaderTtsPosition = remember(
        usePageReader,
        useRichPageReader,
        pageReaderProgressPageIndex,
        pageReaderPages,
        richPageReaderPages,
        pageReaderTextBlocks,
        richPageReaderBlockTexts,
    ) {
        if (!usePageReader) {
            null
        } else {
            val blockTexts = if (useRichPageReader) {
                buildSourceIndexedPageReaderTextList(
                    richPageReaderBlockTexts.map {
                        PlainPageReaderTextBlock(
                            sourceBlockIndex = it.sourceBlockIndex,
                            text = it.text.text,
                        )
                    },
                )
            } else {
                buildSourceIndexedPageReaderTextList(pageReaderTextBlocks)
            }
            val pages = if (useRichPageReader) {
                richPageReaderPages.map { page ->
                    page.filterIsInstance<RichPageSlice.Text>().map { slice ->
                        NovelTtsPageSlice(
                            blockIndex = slice.blockIndex,
                            start = slice.range.start,
                            endExclusive = slice.range.endExclusive,
                        )
                    }
                }
            } else {
                pageReaderPages.map { page ->
                    page.filterIsInstance<PlainPageSlice.Text>().map { slice ->
                        NovelTtsPageSlice(
                            blockIndex = slice.blockIndex,
                            start = slice.range.start,
                            endExclusive = slice.range.endExclusive,
                        )
                    }
                }
            }
            NovelTtsPageReaderPosition(
                pageIndex = pageReaderProgressPageIndex,
                blockTexts = blockTexts,
                pages = pages,
            )
        }
    }
    val currentTtsBlockIndex by remember(
        showWebView,
        usePageReader,
        pageReaderProgressPageIndex,
        pageReaderPages,
        richPageReaderPages,
        textListState,
        scrollContentBlocks.size,
        richScrollBlocks.size,
        webProgressPercent,
    ) {
        derivedStateOf {
            when {
                showWebView -> {
                    val targetBlockCount = scrollContentBlocks.size.coerceAtLeast(1)
                    (((webProgressPercent.coerceIn(0, 100) / 100f) * (targetBlockCount - 1)).roundToInt())
                        .coerceIn(0, targetBlockCount - 1)
                }
                usePageReader -> {
                    if (useRichPageReader) {
                        richPageReaderPages
                            .getOrNull(pageReaderProgressPageIndex)
                            ?.filterIsInstance<RichPageSlice.Text>()
                            ?.firstOrNull()
                            ?.blockIndex
                            ?: 0
                    } else {
                        pageReaderPages
                            .getOrNull(pageReaderProgressPageIndex)
                            ?.firstOrNull()
                            ?.blockIndex
                            ?: 0
                    }
                }
                useRichNativeScroll -> textListState.firstVisibleItemIndex.coerceIn(
                    0,
                    richScrollBlocks.lastIndex.coerceAtLeast(0),
                )
                else -> textListState.firstVisibleItemIndex.coerceIn(
                    0,
                    scrollContentBlocks.lastIndex.coerceAtLeast(0),
                )
            }
        }
    }
    val currentTtsStartRequestState = remember(
        currentTtsBlockIndex,
        pageReaderTtsPosition,
        usePageReader,
    ) {
        derivedStateOf {
            NovelTtsPlaybackStartRequest(
                fallbackBlockIndex = currentTtsBlockIndex,
                pageReaderPosition = if (usePageReader) pageReaderTtsPosition else null,
            )
        }
    }
    val currentTtsStartRequest by currentTtsStartRequestState

    LaunchedEffect(
        state.chapter.id,
        state.nextChapterId,
        state.ttsUiState.pendingChapterHandoffId,
        state.ttsUiState.activeSession?.chapterId,
    ) {
        val targetChapterId = resolveTtsChapterNavigationTarget(
            pendingChapterHandoffId = state.ttsUiState.pendingChapterHandoffId,
            currentChapterId = state.chapter.id,
            activeTtsChapterId = state.ttsUiState.activeSession?.chapterId,
            nextChapterId = state.nextChapterId,
        ) ?: return@LaunchedEffect
        if (requestedTtsChapterSyncTarget == targetChapterId) return@LaunchedEffect
        requestedTtsChapterSyncTarget = targetChapterId
        if (isBookMode) return@LaunchedEffect
        latestWebView?.clearFocus()
        onSyncTtsChapter?.invoke(targetChapterId)
    }

    val activePageReaderTtsAnchors = remember(
        usePageReader,
        pageReaderTtsPosition,
        state.ttsUiState.activeSession?.model,
    ) {
        val sessionModel = state.ttsUiState.activeSession?.model
        val ttsPosition = pageReaderTtsPosition
        if (!usePageReader || sessionModel == null || ttsPosition == null) {
            emptyMap()
        } else {
            resolvePlainPageReaderTtsAnchors(
                textBlocks = ttsPosition.blockTexts,
                pages = ttsPosition.pages,
                chapterModel = sessionModel,
            )
        }
    }
    LaunchedEffect(
        state.chapter.id,
        state.ttsUiState.activeSession?.chapterId,
        state.ttsUiState.activeSession?.utterance?.id,
        state.ttsUiState.activeSourceBlockIndex,
        state.readerSettings.ttsFollowAlong,
        showWebView,
        usePageReader,
        pageReaderProgressPageIndex,
        activePageReaderTtsAnchors,
        isBookMode,
        bookContentHandle.surface,
    ) {
        if (!state.readerSettings.ttsFollowAlong) return@LaunchedEffect
        val session = state.ttsUiState.activeSession ?: return@LaunchedEffect
        if (!isBookMode && session.chapterId != state.chapter.id) return@LaunchedEffect
        val segment = session.model.findSegmentForUtterance(session.utterance.id) ?: return@LaunchedEffect
        pendingProgrammaticTtsBlockIndex = segment.sourceBlockIndex
        suppressManualTtsPauseUntilMs = SystemClock.elapsedRealtime() + 1_500L
        when {
            isBookMode -> bookTtsNavigationAdapter?.syncToSegment(segment)
            showWebView -> webViewTtsNavigationAdapter.syncToSegment(segment)
            usePageReader -> {
                val anchor = activePageReaderTtsAnchors[session.utterance.id]
                val targetPage = when {
                    anchor == null -> segment.pageCandidates.firstOrNull()
                    anchor.pageCandidates.contains(pageReaderProgressPageIndex) -> pageReaderProgressPageIndex
                    else -> anchor.pageIndex
                } ?: return@LaunchedEffect
                pageReaderTtsNavigationAdapter.restorePosition(
                    NovelTtsNavigationAnchor(pageIndex = targetPage),
                )
            }
            else -> nativeScrollTtsNavigationAdapter.syncToSegment(segment)
        }
    }
    LaunchedEffect(currentTtsBlockIndex, pendingProgrammaticTtsBlockIndex, suppressManualTtsPauseUntilMs) {
        val pendingBlockIndex = pendingProgrammaticTtsBlockIndex ?: return@LaunchedEffect
        if (currentTtsBlockIndex == pendingBlockIndex ||
            SystemClock.elapsedRealtime() >= suppressManualTtsPauseUntilMs
        ) {
            pendingProgrammaticTtsBlockIndex = null
            suppressManualTtsPauseUntilMs = 0L
        }
    }

    val ttsHighlightState = remember(
        usePageReader,
        pageReaderProgressPageIndex,
        activePageReaderTtsAnchors,
        state.ttsUiState.activeSession?.utterance?.id,
        state.ttsUiState.activeSourceBlockIndex,
        state.ttsUiState.activeUtteranceText,
        state.ttsUiState.activeWordRange,
        state.ttsUiState.activeHighlightMode,
        bookTtsBlockAnchor,
        isBookMode,
        richScrollBlocks,
    ) {
        buildNovelReaderTtsHighlightState(
            activeUtterance = state.ttsUiState.activeSession?.utterance,
            activeSourceBlockIndex = state.ttsUiState.activeSourceBlockIndex,
            activeUtteranceText = state.ttsUiState.activeUtteranceText,
            activeWordRange = state.ttsUiState.activeWordRange,
            activeHighlightMode = state.ttsUiState.activeHighlightMode,
            isBookMode = isBookMode,
            usePageReader = usePageReader,
            pageReaderProgressPageIndex = pageReaderProgressPageIndex,
            activePageReaderTtsAnchors = activePageReaderTtsAnchors,
            bookTtsBlockAnchor = bookTtsBlockAnchor,
            richScrollBlocks = richScrollBlocks,
        )
    }
    val ttsHighlightColor = ttsHighlightPalette.paragraphBackground

    val readingProgressPercentState = remember(
        showWebView,
        webProgressPercent,
        nativeScrollItemsCount,
        pageReaderItemsCount,
        pageReaderProgressPageIndex,
        textListState,
        usePageReader,
        isBookMode,
        state.bookMode.bookProgressFraction,
    ) {
        derivedStateOf {
            when {
                isBookMode -> {
                    (state.bookMode.bookProgressFraction * 100f).roundToInt().coerceIn(0, 100)
                }
                showWebView -> webProgressPercent
                usePageReader -> {
                    resolvePageReaderReadingProgressPercent(
                        pageIndex = pageReaderProgressPageIndex,
                        pageCount = pageReaderItemsCount,
                    )
                }
                nativeScrollItemsCount <= 0 -> 0
                !textListState.canScrollForward -> 100
                else -> {
                    (((textListState.firstVisibleItemIndex + 1).toFloat() / nativeScrollItemsCount.toFloat()) * 100f)
                        .roundToInt()
                        .coerceIn(0, 100)
                }
            }
        }
    }
    val readingProgressPercent by readingProgressPercentState
    val totalWords = remember(state.chapter.id, pageReaderTextBlocks) {
        countNovelWords(pageReaderTextBlocks.map { it.text })
    }
    val readWordsState = remember(totalWords, readingProgressPercent) {
        derivedStateOf {
            estimateNovelReadWords(
                totalWords = totalWords,
                readingProgressPercent = readingProgressPercent,
            )
        }
    }
    LaunchedEffect(
        state.ttsUiState.isPlaying,
        state.readerSettings.ttsPauseOnManualNavigation,
        usePageReader,
        currentTtsBlockIndex,
        pageReaderProgressPageIndex,
        state.ttsUiState.activeSourceBlockIndex,
        state.ttsUiState.activeSession?.utterance?.id,
        activePageReaderTtsAnchors,
    ) {
        val activePageCandidates = if (usePageReader) {
            state.ttsUiState.activeSession
                ?.utterance
                ?.id
                ?.let(activePageReaderTtsAnchors::get)
                ?.pageCandidates
                ?.toSet()
        } else {
            null
        }
        val shouldPauseForManualNavigation = resolveShouldPauseTtsForManualNavigation(
            isPlaying = state.ttsUiState.isPlaying,
            pauseOnManualNavigation = state.readerSettings.ttsPauseOnManualNavigation,
            nowMs = SystemClock.elapsedRealtime(),
            suppressUntilMs = suppressManualTtsPauseUntilMs,
            usePageReader = usePageReader,
            currentBlockIndex = currentTtsBlockIndex,
            activeSourceBlockIndex = state.ttsUiState.activeSourceBlockIndex,
            currentPageIndex = if (usePageReader) pageReaderProgressPageIndex else null,
            activePageCandidates = activePageCandidates,
        )
        if (shouldPauseForManualNavigation) {
            onPauseTtsForManualNavigation(currentTtsStartRequest)
        }
    }
    var readingPaceState by remember(state.chapter.id) {
        mutableStateOf(NovelReaderReadingPaceState())
    }
    LaunchedEffect(state.chapter.id, readingProgressPercent) {
        readingPaceState = updateNovelReaderReadingPace(
            paceState = readingPaceState,
            readingProgressPercent = readingProgressPercent,
            timestampMs = SystemClock.elapsedRealtime(),
        )
    }
    val remainingMinutes = remember(readingPaceState, readingProgressPercent) {
        estimateNovelReaderRemainingMinutes(
            paceState = readingPaceState,
            readingProgressPercent = readingProgressPercent,
        )
    }
    val showBottomInfoOverlay = shouldShowBottomInfoOverlay(
        showReaderUi = showReaderUi,
        showBatteryAndTime = state.readerSettings.showBatteryAndTime,
        showKindleInfoBlock = state.readerSettings.showKindleInfoBlock,
        showTimeToEnd = state.readerSettings.showTimeToEnd,
        showWordCount = state.readerSettings.showWordCount,
    )

    return NovelReaderTtsAndProgressState(
        ttsHighlightPalette = ttsHighlightPalette,
        ttsHighlightState = ttsHighlightState,
        ttsHighlightColor = ttsHighlightColor,
        currentTtsStartRequestState = currentTtsStartRequestState,
        readingProgressPercentState = readingProgressPercentState,
        totalWords = totalWords,
        readWordsState = readWordsState,
        remainingMinutes = remainingMinutes,
        showBottomInfoOverlay = showBottomInfoOverlay,
    )
}

/** Paints [highlights] into the reader WebView; idempotent, safe to call repeatedly. */
private fun WebView.applyNovelHighlightsToPage(highlights: List<NovelHighlight>) {
    evaluateJavascript(buildApplyNovelHighlightsJs(buildNovelHighlightsPayloadJson(highlights)), null)
}

@Composable
private fun NovelReaderHighlightsHost(
    showHighlightsPanel: Boolean,
    novelTitle: String,
    highlightItemList: List<NovelHighlightWithChapter>,
    defaultHighlightColor: Long,
    editingHighlightId: Long?,
    actions: NovelReaderScreenActions,
    onDismissHighlightsPanel: () -> Unit,
    onEditingHighlightIdChange: (Long?) -> Unit,
) {
    val panelContext = LocalContext.current
    NovelHighlightsPanel(
        visible = showHighlightsPanel,
        novelTitle = novelTitle,
        items = highlightItemList,
        defaultColorArgb = defaultHighlightColor,
        onDefaultColorChange = actions.onDefaultHighlightColorChanged,
        onDismiss = onDismissHighlightsPanel,
        onEdit = { highlightId ->
            onDismissHighlightsPanel()
            onEditingHighlightIdChange(highlightId)
        },
        onDelete = { highlightId -> actions.onDeleteHighlight(highlightId) },
        onCopy = { text ->
            val clipboard = panelContext.getSystemService(Context.CLIPBOARD_SERVICE)
                as android.content.ClipboardManager
            clipboard.setPrimaryClip(android.content.ClipData.newPlainText("highlight", text))
            android.widget.Toast.makeText(
                panelContext,
                panelContext.getString(AYMR.strings.novel_highlight_action_copy.resourceId),
                android.widget.Toast.LENGTH_SHORT,
            ).show()
        },
    )

    val editingHighlightItem = editingHighlightId?.let { id ->
        highlightItemList.firstOrNull { it.highlight.id == id }
    }
    var cardShareItem by remember { mutableStateOf<NovelHighlightWithChapter?>(null) }
    if (editingHighlightItem != null) {
        val context = LocalContext.current
        NovelHighlightEditorSheet(
            item = editingHighlightItem,
            onDismiss = { onEditingHighlightIdChange(null) },
            onSave = { note, colorArgb ->
                actions.onUpdateHighlight(editingHighlightItem.highlight.id, note, colorArgb)
                // Выбранный цвет запоминается как последний использованный для новых выделений.
                actions.onDefaultHighlightColorChanged(colorArgb)
                onEditingHighlightIdChange(null)
            },
            onDelete = {
                actions.onDeleteHighlight(editingHighlightItem.highlight.id)
                onEditingHighlightIdChange(null)
            },
            onCopy = { text ->
                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE)
                    as android.content.ClipboardManager
                clipboard.setPrimaryClip(android.content.ClipData.newPlainText("highlight", text))
                Toast.makeText(
                    context,
                    context.getString(AYMR.strings.novel_highlight_action_copy.resourceId),
                    Toast.LENGTH_SHORT,
                ).show()
            },
            onShare = { text ->
                val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(android.content.Intent.EXTRA_TEXT, text)
                }
                context.startActivity(android.content.Intent.createChooser(intent, null))
            },
            onShareCard = { note, colorArgb ->
                cardShareItem = editingHighlightItem.copy(
                    highlight = editingHighlightItem.highlight.copy(note = note, colorArgb = colorArgb),
                )
                onEditingHighlightIdChange(null)
            },
        )
    }
    cardShareItem?.let { item ->
        NovelQuoteCardShareSheet(
            item = item,
            onDismiss = { cardShareItem = null },
        )
    }
}

private class NovelChapterPaginationParams(
    val state: NovelReaderScreenModel.State.Success,
    val pageReaderTextBlocks: List<PlainPageReaderTextBlock>,
    val pageReaderImageBlocks: List<PlainPageImageBlock>,
    val pageReaderRichBlocks: List<IndexedValue<NovelRichContentBlock>>,
    val shouldPaginatePageReader: Boolean,
    val shouldPaginatePlainForPageReader: Boolean,
    val shouldPaginateRichForPageReader: Boolean,
    val currentPaginationLayoutKey: PagePaginationLayoutKey,
    val baseMeasurementTextPaint: TextPaint,
    val chapterPaginationCache: NovelPagePaginationCache,
    val effectivePageViewportSize: IntSize,
    val density: Density,
    val contentPaddingPx: androidx.compose.ui.unit.Dp,
    val spreadContentPaddingPx: Int,
    val pageReaderStatusBarTopPadding: androidx.compose.ui.unit.Dp,
    val pageReaderNavigationBarHeightPx: Int,
    val pageReaderCutoutBottomPx: Int,
    val novelSpreadColumns: Int,
    val spreadCutoutLeftPx: Int,
    val spreadCutoutRightPx: Int,
    val showPageChapterTitle: Boolean,
    val isReaderFullScreen: Boolean,
    val composeTypeface: android.graphics.Typeface?,
    val chapterTitleTypeface: android.graphics.Typeface?,
    val pageReaderLayoutTextAlign: TextAlign,
    val pageReaderTextSelectable: Boolean,
)

private data class NovelChapterPaginationOutput(
    val pageReaderPages: List<List<PlainPageSlice>>,
    val plainPageReaderTextBlocks: List<PlainPageReaderTextBlock>,
    val richPageReaderBlockTexts: List<RichPageBlockText>,
    val richPageReaderPages: List<List<RichPageSlice>>,
    val isPageReaderPaginationCompleted: Boolean,
    val usePageReader: Boolean,
    val useRichPageReader: Boolean,
    val pageReaderCharacterCounts: List<Int>,
    val pageReaderContentPages: List<NovelPageContentPage>,
)

@Composable
private fun rememberNovelChapterPagination(
    params: NovelChapterPaginationParams,
): NovelChapterPaginationOutput {
    val state = params.state
    val pageReaderTextBlocks = params.pageReaderTextBlocks
    val pageReaderImageBlocks = params.pageReaderImageBlocks
    val pageReaderRichBlocks = params.pageReaderRichBlocks
    val shouldPaginatePageReader = params.shouldPaginatePageReader
    val shouldPaginatePlainForPageReader = params.shouldPaginatePlainForPageReader
    val shouldPaginateRichForPageReader = params.shouldPaginateRichForPageReader
    val currentPaginationLayoutKey = params.currentPaginationLayoutKey
    val baseMeasurementTextPaint = params.baseMeasurementTextPaint
    val chapterPaginationCache = params.chapterPaginationCache
    val effectivePageViewportSize = params.effectivePageViewportSize
    val density = params.density
    val contentPaddingPx = params.contentPaddingPx
    val spreadContentPaddingPx = params.spreadContentPaddingPx
    val pageReaderStatusBarTopPadding = params.pageReaderStatusBarTopPadding
    val pageReaderNavigationBarHeightPx = params.pageReaderNavigationBarHeightPx
    val pageReaderCutoutBottomPx = params.pageReaderCutoutBottomPx
    val novelSpreadColumns = params.novelSpreadColumns
    val spreadCutoutLeftPx = params.spreadCutoutLeftPx
    val spreadCutoutRightPx = params.spreadCutoutRightPx
    val showPageChapterTitle = params.showPageChapterTitle
    val isReaderFullScreen = params.isReaderFullScreen
    val composeTypeface = params.composeTypeface
    val chapterTitleTypeface = params.chapterTitleTypeface
    val pageReaderLayoutTextAlign = params.pageReaderLayoutTextAlign
    val pageReaderTextSelectable = params.pageReaderTextSelectable

    var plainPaginationState by remember {
        mutableStateOf(PlainPagePaginationResult())
    }
    LaunchedEffect(
        state.chapter.id,
        pageReaderTextBlocks,
        pageReaderImageBlocks,
        state.chapter.name,
        shouldPaginatePlainForPageReader,
        currentPaginationLayoutKey,
        baseMeasurementTextPaint,
    ) {
        val targetChapterId = state.chapter.id
        if (!shouldPaginatePlainForPageReader) {
            plainPaginationState = PlainPagePaginationResult()
            return@LaunchedEffect
        }
        if (pageReaderTextBlocks.isEmpty() && pageReaderImageBlocks.isEmpty()) {
            plainPaginationState = PlainPagePaginationResult(
                chapterId = targetChapterId,
                textBlocks = pageReaderTextBlocks,
                pages = emptyList(),
                completed = true,
            )
            return@LaunchedEffect
        }
        val cachedPlain = chapterPaginationCache.getPlain(
            chapterId = targetChapterId,
            chapterName = state.chapter.name,
            layoutKey = currentPaginationLayoutKey,
            textBlocks = pageReaderTextBlocks,
            imageBlocks = pageReaderImageBlocks,
        )
        if (cachedPlain != null) {
            plainPaginationState = PlainPagePaginationResult(
                chapterId = targetChapterId,
                textBlocks = cachedPlain.textBlocks,
                pages = cachedPlain.pages,
                completed = true,
            )
            return@LaunchedEffect
        }
        // Clear stale pages from a different chapter immediately, but retain the last valid
        // pagination result for the same chapter while reflow runs on rotation/font changes.
        if (plainPaginationState.chapterId != targetChapterId || plainPaginationState.pages.isEmpty()) {
            plainPaginationState = PlainPagePaginationResult()
        }
        val budget = resolveNovelPageReaderPageBudget(
            screenWidthPx = effectivePageViewportSize.width,
            screenHeightPx = effectivePageViewportSize.height,
            density = density,
            fontSize = state.readerSettings.fontSize,
            lineHeight = state.readerSettings.lineHeight,
            marginDp = state.readerSettings.margin,
            contentPaddingDp = contentPaddingPx,
            spreadContentPaddingPx = spreadContentPaddingPx,
            statusBarTopPaddingDp = pageReaderStatusBarTopPadding,
            navigationBarHeightPx = pageReaderNavigationBarHeightPx,
            spreadColumns = novelSpreadColumns,
            cutoutLeftPx = spreadCutoutLeftPx,
            cutoutRightPx = spreadCutoutRightPx,
        )
        val paragraphSpacingPx = with(density) { state.readerSettings.paragraphSpacing.dp.roundToPx() }
        val textSizePx = with(density) { state.readerSettings.fontSize.sp.toPx() }
        val lineHeightMultiplier = state.readerSettings.lineHeight.coerceAtLeast(1f)
        val forceParagraphIndent = state.readerSettings.forceParagraphIndent
        val chapterTitle = if (showPageChapterTitle) state.chapter.name else null
        val bionicReadingEnabled = state.readerSettings.bionicReading
        val forcedTypefaceStyle = resolveForcedReaderTypefaceStyle(
            forceBoldText = state.readerSettings.forceBoldText,
            forceItalicText = state.readerSettings.forceItalicText,
        )
        val densityScale = density.density
        val hyphenationEnabled = state.readerSettings.hyphenationEnabled
        val paintTemplate = TextPaint(baseMeasurementTextPaint)
        if (BuildConfig.DEBUG) {
            Log.d(
                PLAIN_PAGE_PAGINATION_LOG_TAG,
                buildString {
                    append("input")
                    append(" full=").append(isReaderFullScreen)
                    append(" viewport=").append(effectivePageViewportSize.width)
                        .append('x').append(effectivePageViewportSize.height)
                    append(" width=").append(budget.widthPx)
                    append(" spread=").append(novelSpreadColumns)
                    append(" top=").append(budget.topPaddingPx)
                    append(" bottom=").append(budget.bottomPaddingPx)
                    append(" bookInset=").append(budget.bookBottomInsetPx)
                    append(" fitSafety=0")
                    append(" navbar=").append(pageReaderNavigationBarHeightPx)
                    append(" cutoutBottom=").append(pageReaderCutoutBottomPx)
                    append(" budget=").append(budget.heightPx)
                    append(" textSizePx=").append(textSizePx)
                    append(" density=").append(densityScale)
                    append(" fontScale=").append(density.fontScale)
                    append(" bionic=").append(bionicReadingEnabled)
                    append(" forceBold=").append(state.readerSettings.forceBoldText)
                    append(" forceItalic=").append(state.readerSettings.forceItalicText)
                    append(" selectable=").append(pageReaderTextSelectable)
                    append(" hyphen=").append(hyphenationEnabled)
                },
            )
        }
        val computedPages = withContext(Dispatchers.Default) {
            coroutineContext.ensureActive()
            val workerPaint = TextPaint(paintTemplate)
            val result = paginatePlainPageBlocksWithImages(
                textBlocks = pageReaderTextBlocks,
                imageBlocks = pageReaderImageBlocks,
                paragraphSpacingPx = paragraphSpacingPx,
                widthPx = budget.widthPx,
                heightPx = budget.heightPx,
                textSizePx = textSizePx,
                lineHeightMultiplier = lineHeightMultiplier,
                typeface = composeTypeface,
                chapterTitleTypeface = chapterTitleTypeface,
                textAlign = pageReaderLayoutTextAlign,
                forceParagraphIndent = forceParagraphIndent,
                chapterTitle = chapterTitle,
                bionicReadingEnabled = bionicReadingEnabled,
                forcedTypefaceStyle = forcedTypefaceStyle,
                density = densityScale,
                measurementPaint = workerPaint,
                preferDynamicLayout = pageReaderTextSelectable,
                hyphenationEnabled = hyphenationEnabled,
            )
            coroutineContext.ensureActive()
            result
        }
        chapterPaginationCache.put(
            CachedChapterPagePagination.Plain(
                chapterId = targetChapterId,
                chapterName = state.chapter.name,
                layoutKey = currentPaginationLayoutKey,
                textBlocks = pageReaderTextBlocks,
                imageBlocks = pageReaderImageBlocks,
                pages = computedPages,
            ),
        )
        plainPaginationState = PlainPagePaginationResult(
            chapterId = targetChapterId,
            textBlocks = pageReaderTextBlocks,
            pages = computedPages,
            completed = true,
        )
    }

    var richPaginationState by remember {
        mutableStateOf(RichPagePaginationResult())
    }
    LaunchedEffect(
        state.chapter.id,
        pageReaderRichBlocks,
        shouldPaginateRichForPageReader,
        state.chapter.name,
        currentPaginationLayoutKey,
        baseMeasurementTextPaint,
    ) {
        val targetChapterId = state.chapter.id
        if (!shouldPaginateRichForPageReader) {
            richPaginationState = RichPagePaginationResult()
            return@LaunchedEffect
        }
        val cachedRich = chapterPaginationCache.getRich(
            chapterId = targetChapterId,
            chapterName = state.chapter.name,
            layoutKey = currentPaginationLayoutKey,
            richBlocks = pageReaderRichBlocks,
        )
        if (cachedRich != null) {
            richPaginationState = RichPagePaginationResult(
                chapterId = targetChapterId,
                pagination = cachedRich.pagination,
                completed = true,
            )
            return@LaunchedEffect
        }
        if (richPaginationState.chapterId != targetChapterId || richPaginationState.pagination.pages.isEmpty()) {
            richPaginationState = RichPagePaginationResult()
        }
        val budget = resolveNovelPageReaderPageBudget(
            screenWidthPx = effectivePageViewportSize.width,
            screenHeightPx = effectivePageViewportSize.height,
            density = density,
            fontSize = state.readerSettings.fontSize,
            lineHeight = state.readerSettings.lineHeight,
            marginDp = state.readerSettings.margin,
            contentPaddingDp = contentPaddingPx,
            spreadContentPaddingPx = spreadContentPaddingPx,
            statusBarTopPaddingDp = pageReaderStatusBarTopPadding,
            navigationBarHeightPx = pageReaderNavigationBarHeightPx,
            spreadColumns = novelSpreadColumns,
            cutoutLeftPx = spreadCutoutLeftPx,
            cutoutRightPx = spreadCutoutRightPx,
        )
        val paragraphSpacingPx = with(density) { state.readerSettings.paragraphSpacing.dp.roundToPx() }
        val textSizePx = with(density) { state.readerSettings.fontSize.sp.toPx() }
        val lineHeightMultiplier = state.readerSettings.lineHeight.coerceAtLeast(1f)
        val textAlign = state.readerSettings.textAlign
        val preserveSourceTextAlignInNative = state.readerSettings.preserveSourceTextAlignInNative
        val forceParagraphIndent = state.readerSettings.forceParagraphIndent
        val chapterTitle = if (showPageChapterTitle) state.chapter.name else null
        val forcedTypefaceStyle = resolveForcedReaderTypefaceStyle(
            forceBoldText = state.readerSettings.forceBoldText,
            forceItalicText = state.readerSettings.forceItalicText,
        )
        val densityScale = density.density
        val hyphenationEnabled = state.readerSettings.hyphenationEnabled
        val paintTemplate = TextPaint(baseMeasurementTextPaint)
        if (BuildConfig.DEBUG) {
            Log.d(
                PLAIN_PAGE_PAGINATION_LOG_TAG,
                buildString {
                    append("richInput")
                    append(" blocks=").append(pageReaderRichBlocks.size)
                    append(" full=").append(isReaderFullScreen)
                    append(" viewport=").append(effectivePageViewportSize.width)
                        .append('x').append(effectivePageViewportSize.height)
                    append(" width=").append(budget.widthPx)
                    append(" budget=").append(budget.heightPx)
                    append(" textSizePx=").append(textSizePx)
                    append(" selectable=").append(pageReaderTextSelectable)
                    append(" hyphen=").append(hyphenationEnabled)
                },
            )
        }
        val computedPagination = withContext(Dispatchers.Default) {
            coroutineContext.ensureActive()
            val workerPaint = TextPaint(paintTemplate)
            val result = paginateMixedRichPageBlocks(
                richBlocks = pageReaderRichBlocks,
                paragraphSpacingPx = paragraphSpacingPx,
                widthPx = budget.widthPx,
                heightPx = budget.heightPx,
                textSizePx = textSizePx,
                lineHeightMultiplier = lineHeightMultiplier,
                typeface = composeTypeface,
                chapterTitleTypeface = chapterTitleTypeface,
                textAlign = textAlign,
                preserveSourceTextAlignInNative = preserveSourceTextAlignInNative,
                forceParagraphIndent = forceParagraphIndent,
                chapterTitle = chapterTitle,
                forcedTypefaceStyle = forcedTypefaceStyle,
                density = densityScale,
                measurementPaint = workerPaint,
                preferDynamicLayout = pageReaderTextSelectable,
                hyphenationEnabled = hyphenationEnabled,
                readerTextColor = currentPaginationLayoutKey.readerTextColorArgb.takeIf { it != 0 }?.let(::Color),
                readerBackgroundColor = currentPaginationLayoutKey.readerBackgroundColorArgb
                    .takeIf { it != 0 }
                    ?.let(::Color),
                isEInkMode = currentPaginationLayoutKey.isEInkMode,
            )
            coroutineContext.ensureActive()
            result
        }
        chapterPaginationCache.put(
            CachedChapterPagePagination.Rich(
                chapterId = targetChapterId,
                chapterName = state.chapter.name,
                layoutKey = currentPaginationLayoutKey,
                richBlocks = pageReaderRichBlocks,
                pagination = computedPagination,
            ),
        )
        richPaginationState = RichPagePaginationResult(
            chapterId = targetChapterId,
            pagination = computedPagination,
            completed = true,
        )
    }

    val plainStateMatchesCurrentContent =
        plainPaginationState.chapterId == state.chapter.id &&
            plainPaginationState.textBlocks == pageReaderTextBlocks
    val promotedPlainPagination = if (
        shouldPaginatePlainForPageReader &&
        !plainStateMatchesCurrentContent
    ) {
        chapterPaginationCache.getPlain(
            chapterId = state.chapter.id,
            chapterName = state.chapter.name,
            layoutKey = currentPaginationLayoutKey,
            textBlocks = pageReaderTextBlocks,
            imageBlocks = pageReaderImageBlocks,
        )
    } else {
        null
    }
    val promotedRichPagination = if (
        shouldPaginateRichForPageReader &&
        richPaginationState.chapterId != state.chapter.id
    ) {
        chapterPaginationCache.getRich(
            chapterId = state.chapter.id,
            chapterName = state.chapter.name,
            layoutKey = currentPaginationLayoutKey,
            richBlocks = pageReaderRichBlocks,
        )
    } else {
        null
    }

    val resolvedPlainPagination = resolveActivePlainPagePagination(
        state = plainPaginationState,
        currentChapterId = state.chapter.id,
        currentTextBlocks = pageReaderTextBlocks,
        promotedFromCache = promotedPlainPagination,
    )
    val pageReaderPages: List<List<PlainPageSlice>> = resolvedPlainPagination.pages
    val plainPageReaderTextBlocks: List<PlainPageReaderTextBlock> = resolvedPlainPagination.textBlocks
    val richPageReaderPagination = when {
        richPaginationState.chapterId == state.chapter.id -> richPaginationState.pagination
        promotedRichPagination != null -> promotedRichPagination.pagination
        else -> MixedRichPagePagination(blockTexts = emptyList(), pages = emptyList())
    }
    val richPageReaderBlockTexts = richPageReaderPagination.blockTexts
    val richPageReaderPages = richPageReaderPagination.pages
    val isPageReaderPaginationCompleted = if (shouldPaginateRichForPageReader) {
        (richPaginationState.chapterId == state.chapter.id && richPaginationState.completed) ||
            promotedRichPagination != null
    } else {
        resolvedPlainPagination.completed
    }
    val usePageReader = shouldPaginatePageReader &&
        (!isPageReaderPaginationCompleted || pageReaderPages.isNotEmpty() || richPageReaderPages.isNotEmpty())
    val useRichPageReader = usePageReader && richPageReaderPages.isNotEmpty()
    val pageReaderCharacterCounts = remember(
        useRichPageReader,
        pageReaderPages,
        richPageReaderPages,
        plainPageReaderTextBlocks,
        richPageReaderBlockTexts,
    ) {
        if (useRichPageReader) {
            richPageReaderPages.map { page ->
                richPageReaderCharacterCount(page, richPageReaderBlockTexts)
            }
        } else {
            pageReaderPages.map { page ->
                plainPageReaderCharacterCount(page, plainPageReaderTextBlocks)
            }
        }
    }
    val pageReaderContentPages = remember(
        useRichPageReader,
        pageReaderPages,
        richPageReaderPages,
        plainPageReaderTextBlocks,
        richPageReaderBlockTexts,
        state.readerSettings.paragraphSpacing,
        state.readerSettings.forceParagraphIndent,
        showPageChapterTitle,
        state.chapter.name,
    ) {
        normalizePageReaderContentPages(
            useRichPageReader = useRichPageReader,
            plainPages = pageReaderPages,
            richPages = richPageReaderPages,
            plainTextBlocks = plainPageReaderTextBlocks,
            richBlockTexts = richPageReaderBlockTexts,
            paragraphSpacingPx = with(density) { state.readerSettings.paragraphSpacing.dp.roundToPx() },
            forceParagraphIndent = state.readerSettings.forceParagraphIndent,
            chapterTitle = if (showPageChapterTitle) state.chapter.name else null,
        )
    }

    return NovelChapterPaginationOutput(
        pageReaderPages = pageReaderPages,
        plainPageReaderTextBlocks = plainPageReaderTextBlocks,
        richPageReaderBlockTexts = richPageReaderBlockTexts,
        richPageReaderPages = richPageReaderPages,
        isPageReaderPaginationCompleted = isPageReaderPaginationCompleted,
        usePageReader = usePageReader,
        useRichPageReader = useRichPageReader,
        pageReaderCharacterCounts = pageReaderCharacterCounts,
        pageReaderContentPages = pageReaderContentPages,
    )
}

private class NovelSeamlessAdjacentPreviewsParams(
    val state: NovelReaderScreenModel.State.Success,
    val usePageReader: Boolean,
    val seamlessChapterTransitionEnabled: Boolean,
    val isBookMode: Boolean,
    val currentPaginationLayoutKey: PagePaginationLayoutKey,
    val baseMeasurementTextPaint: TextPaint,
    val chapterPaginationCache: NovelPagePaginationCache,
    val effectivePageViewportSize: IntSize,
    val density: Density,
    val contentPaddingPx: androidx.compose.ui.unit.Dp,
    val spreadContentPaddingPx: Int,
    val pageReaderStatusBarTopPadding: androidx.compose.ui.unit.Dp,
    val pageReaderNavigationBarHeightPx: Int,
    val novelSpreadColumns: Int,
    val spreadCutoutLeftPx: Int,
    val spreadCutoutRightPx: Int,
    val showPageChapterTitle: Boolean,
    val composeTypeface: android.graphics.Typeface?,
    val chapterTitleTypeface: android.graphics.Typeface?,
    val pageReaderLayoutTextAlign: TextAlign,
    val pageReaderTextSelectable: Boolean,
)

private data class NovelSeamlessAdjacentPreviews(
    val previous: SeamlessAdjacentPagesSlice,
    val next: SeamlessAdjacentPagesSlice,
)

private fun buildSeamlessAdjacentPagesSlice(
    previewPages: List<NovelPageContentPage>,
    novelSpreadColumns: Int,
    takeLastSpread: Boolean,
): SeamlessAdjacentPagesSlice {
    if (previewPages.isEmpty()) return SeamlessAdjacentPagesSlice()
    val targetSlot = if (takeLastSpread) {
        (resolveSpreadSlotCount(previewPages.size, novelSpreadColumns) - 1).coerceAtLeast(0)
    } else {
        0
    }
    val firstIndex = resolveSpreadSlotFirstPageIndex(targetSlot, novelSpreadColumns)
    val slicePages = (firstIndex until (firstIndex + novelSpreadColumns)).map { idx ->
        previewPages.getOrElse(idx) { NovelPageContentPage(emptyList()) }
    }
    return SeamlessAdjacentPagesSlice(
        pages = slicePages,
        firstPageNumber = firstIndex + 1,
        totalPages = previewPages.size,
    )
}

private fun tryBuildSeamlessSliceFromCache(
    preview: NovelReaderScreenModel.AdjacentChapterPreview,
    takeLastSpread: Boolean,
    layoutKey: PagePaginationLayoutKey,
    paragraphSpacingPx: Int,
    forceParagraphIndent: Boolean,
    novelSpreadColumns: Int,
    chapterPaginationCache: NovelPagePaginationCache,
): SeamlessAdjacentPagesSlice? {
    val previewScrollBlocks = preview.contentBlocks
    if (previewScrollBlocks.isEmpty()) return null
    val useRichForPreview = shouldUseRichNativePageRenderer(
        richNativeRendererExperimentalEnabled = layoutKey.richNativeRendererExperimental,
        pageReaderEnabled = true,
        bionicReadingEnabled = layoutKey.bionicReading,
        richContentBlocks = preview.richContentBlocks,
        richContentUnsupportedFeaturesDetected = preview.richContentUnsupportedFeaturesDetected,
    )
    val titleForFiltering = resolvePageReaderChapterTitleForFiltering(
        showPageChapterTitle = layoutKey.showPageChapterTitle,
        chapterTitle = preview.chapterName,
    )
    val chapterTitle = if (layoutKey.showPageChapterTitle) preview.chapterName else null
    return if (useRichForPreview) {
        val filteredRich = stripPageReaderChapterTitleRichBlocks(
            richBlocks = preview.richContentBlocks.withIndex().toList(),
            chapterTitle = titleForFiltering,
        )
        val cached = chapterPaginationCache.getRich(
            chapterId = preview.chapterId,
            chapterName = preview.chapterName,
            layoutKey = layoutKey,
            richBlocks = filteredRich,
        ) ?: return null
        val pages = normalizePageReaderContentPages(
            useRichPageReader = true,
            plainPages = emptyList(),
            richPages = cached.pagination.pages,
            plainTextBlocks = emptyList(),
            richBlockTexts = cached.pagination.blockTexts,
            paragraphSpacingPx = paragraphSpacingPx,
            forceParagraphIndent = forceParagraphIndent,
            chapterTitle = chapterTitle,
        )
        buildSeamlessAdjacentPagesSlice(pages, novelSpreadColumns, takeLastSpread)
    } else {
        val plainTextBlocks = stripPageReaderChapterTitleBlocks(
            textBlocks = previewScrollBlocks.mapIndexedNotNull { index, block ->
                val text = (block as? NovelReaderScreenModel.ContentBlock.Text)?.text?.takeIf { it.isNotBlank() }
                    ?: return@mapIndexedNotNull null
                PlainPageReaderTextBlock(sourceBlockIndex = index, text = text)
            },
            chapterTitle = titleForFiltering,
        )
        val plainImageBlocks = previewScrollBlocks.mapIndexedNotNull { index, block ->
            (block as? NovelReaderScreenModel.ContentBlock.Image)?.let { image ->
                PlainPageImageBlock(
                    sourceBlockIndex = index,
                    imageUrl = image.url,
                    contentDescription = image.alt,
                )
            }
        }
        val cached = chapterPaginationCache.getPlain(
            chapterId = preview.chapterId,
            chapterName = preview.chapterName,
            layoutKey = layoutKey,
            textBlocks = plainTextBlocks,
            imageBlocks = plainImageBlocks,
        ) ?: return null
        val pages = normalizePageReaderContentPages(
            useRichPageReader = false,
            plainPages = cached.pages,
            richPages = emptyList(),
            plainTextBlocks = plainTextBlocks,
            richBlockTexts = emptyList(),
            paragraphSpacingPx = paragraphSpacingPx,
            forceParagraphIndent = forceParagraphIndent,
            chapterTitle = chapterTitle,
        )
        buildSeamlessAdjacentPagesSlice(pages, novelSpreadColumns, takeLastSpread)
    }
}

private fun paginateAdjacentPreviewSlice(
    preview: NovelReaderScreenModel.AdjacentChapterPreview?,
    takeLastSpread: Boolean,
    layoutKey: PagePaginationLayoutKey,
    budget: NovelPageReaderPageBudget,
    paragraphSpacingPx: Int,
    textSizePx: Float,
    lineHeightMultiplier: Float,
    textAlign: TextAlign,
    pageReaderLayoutTextAlign: TextAlign,
    preserveSourceTextAlignInNative: Boolean,
    forceParagraphIndent: Boolean,
    showPageChapterTitle: Boolean,
    bionicReadingEnabled: Boolean,
    forcedTypefaceStyle: Int,
    richNativeRendererExperimental: Boolean,
    hyphenationEnabled: Boolean,
    composeTypeface: android.graphics.Typeface?,
    chapterTitleTypeface: android.graphics.Typeface?,
    densityScale: Float,
    pageReaderTextSelectable: Boolean,
    novelSpreadColumns: Int,
    measurementPaint: TextPaint,
): AdjacentPreviewPaginationOutput {
    if (preview == null) return AdjacentPreviewPaginationOutput()
    val previewScrollBlocks = preview.contentBlocks
    if (previewScrollBlocks.isEmpty()) return AdjacentPreviewPaginationOutput()
    val useRichForPreview = shouldUseRichNativePageRenderer(
        richNativeRendererExperimentalEnabled = richNativeRendererExperimental,
        pageReaderEnabled = true,
        bionicReadingEnabled = bionicReadingEnabled,
        richContentBlocks = preview.richContentBlocks,
        richContentUnsupportedFeaturesDetected = preview.richContentUnsupportedFeaturesDetected,
    )
    val titleForFiltering = resolvePageReaderChapterTitleForFiltering(
        showPageChapterTitle = showPageChapterTitle,
        chapterTitle = preview.chapterName,
    )
    var cachedPagination: CachedChapterPagePagination? = null
    val previewPages = if (useRichForPreview) {
        val filteredRich = stripPageReaderChapterTitleRichBlocks(
            richBlocks = preview.richContentBlocks.withIndex().toList(),
            chapterTitle = titleForFiltering,
        )
        val richPagination = paginateMixedRichPageBlocks(
            richBlocks = filteredRich,
            paragraphSpacingPx = paragraphSpacingPx,
            widthPx = budget.widthPx,
            heightPx = budget.heightPx,
            textSizePx = textSizePx,
            lineHeightMultiplier = lineHeightMultiplier,
            typeface = composeTypeface,
            chapterTitleTypeface = chapterTitleTypeface,
            textAlign = textAlign,
            preserveSourceTextAlignInNative = preserveSourceTextAlignInNative,
            forceParagraphIndent = forceParagraphIndent,
            chapterTitle = if (showPageChapterTitle) preview.chapterName else null,
            forcedTypefaceStyle = forcedTypefaceStyle,
            density = densityScale,
            measurementPaint = measurementPaint,
            preferDynamicLayout = pageReaderTextSelectable,
            hyphenationEnabled = hyphenationEnabled,
            maxPages = null,
            readerTextColor = layoutKey.readerTextColorArgb.takeIf { it != 0 }?.let(::Color),
            readerBackgroundColor = layoutKey.readerBackgroundColorArgb.takeIf { it != 0 }?.let(::Color),
            isEInkMode = layoutKey.isEInkMode,
        )
        cachedPagination = CachedChapterPagePagination.Rich(
            chapterId = preview.chapterId,
            chapterName = preview.chapterName,
            layoutKey = layoutKey,
            richBlocks = filteredRich,
            pagination = richPagination,
        )
        normalizePageReaderContentPages(
            useRichPageReader = true,
            plainPages = emptyList(),
            richPages = richPagination.pages,
            plainTextBlocks = emptyList(),
            richBlockTexts = richPagination.blockTexts,
            paragraphSpacingPx = paragraphSpacingPx,
            forceParagraphIndent = forceParagraphIndent,
            chapterTitle = if (showPageChapterTitle) preview.chapterName else null,
        )
    } else {
        val plainTextBlocks = stripPageReaderChapterTitleBlocks(
            textBlocks = previewScrollBlocks.mapIndexedNotNull { index, block ->
                val text = (block as? NovelReaderScreenModel.ContentBlock.Text)?.text?.takeIf { it.isNotBlank() }
                    ?: return@mapIndexedNotNull null
                PlainPageReaderTextBlock(sourceBlockIndex = index, text = text)
            },
            chapterTitle = titleForFiltering,
        )
        val plainImageBlocks = previewScrollBlocks.mapIndexedNotNull { index, block ->
            (block as? NovelReaderScreenModel.ContentBlock.Image)?.let { image ->
                PlainPageImageBlock(
                    sourceBlockIndex = index,
                    imageUrl = image.url,
                    contentDescription = image.alt,
                )
            }
        }
        if (plainTextBlocks.isEmpty() && plainImageBlocks.isEmpty()) {
            emptyList()
        } else {
            val plainPages = paginatePlainPageBlocksWithImages(
                textBlocks = plainTextBlocks,
                imageBlocks = plainImageBlocks,
                paragraphSpacingPx = paragraphSpacingPx,
                widthPx = budget.widthPx,
                heightPx = budget.heightPx,
                textSizePx = textSizePx,
                lineHeightMultiplier = lineHeightMultiplier,
                typeface = composeTypeface,
                chapterTitleTypeface = chapterTitleTypeface,
                textAlign = pageReaderLayoutTextAlign,
                forceParagraphIndent = forceParagraphIndent,
                chapterTitle = if (showPageChapterTitle) preview.chapterName else null,
                bionicReadingEnabled = bionicReadingEnabled,
                forcedTypefaceStyle = forcedTypefaceStyle,
                density = densityScale,
                measurementPaint = measurementPaint,
                preferDynamicLayout = pageReaderTextSelectable,
                hyphenationEnabled = hyphenationEnabled,
                maxPages = null,
            )
            cachedPagination = CachedChapterPagePagination.Plain(
                chapterId = preview.chapterId,
                chapterName = preview.chapterName,
                layoutKey = layoutKey,
                textBlocks = plainTextBlocks,
                imageBlocks = plainImageBlocks,
                pages = plainPages,
            )
            normalizePageReaderContentPages(
                useRichPageReader = false,
                plainPages = plainPages,
                richPages = emptyList(),
                plainTextBlocks = plainTextBlocks,
                richBlockTexts = emptyList(),
                paragraphSpacingPx = paragraphSpacingPx,
                forceParagraphIndent = forceParagraphIndent,
                chapterTitle = if (showPageChapterTitle) preview.chapterName else null,
            )
        }
    }
    return AdjacentPreviewPaginationOutput(
        slice = buildSeamlessAdjacentPagesSlice(previewPages, novelSpreadColumns, takeLastSpread),
        cachedPagination = cachedPagination,
    )
}

@Composable
private fun rememberNovelSeamlessAdjacentPreviews(
    params: NovelSeamlessAdjacentPreviewsParams,
): NovelSeamlessAdjacentPreviews {
    val state = params.state
    val usePageReader = params.usePageReader
    val seamlessChapterTransitionEnabled = params.seamlessChapterTransitionEnabled
    val isBookMode = params.isBookMode
    val currentPaginationLayoutKey = params.currentPaginationLayoutKey
    val baseMeasurementTextPaint = params.baseMeasurementTextPaint
    val chapterPaginationCache = params.chapterPaginationCache
    val effectivePageViewportSize = params.effectivePageViewportSize
    val density = params.density
    val contentPaddingPx = params.contentPaddingPx
    val spreadContentPaddingPx = params.spreadContentPaddingPx
    val pageReaderStatusBarTopPadding = params.pageReaderStatusBarTopPadding
    val pageReaderNavigationBarHeightPx = params.pageReaderNavigationBarHeightPx
    val novelSpreadColumns = params.novelSpreadColumns
    val spreadCutoutLeftPx = params.spreadCutoutLeftPx
    val spreadCutoutRightPx = params.spreadCutoutRightPx
    val showPageChapterTitle = params.showPageChapterTitle
    val composeTypeface = params.composeTypeface
    val chapterTitleTypeface = params.chapterTitleTypeface
    val pageReaderLayoutTextAlign = params.pageReaderLayoutTextAlign
    val pageReaderTextSelectable = params.pageReaderTextSelectable

    val activeNextPreview = state.nextChapterPreview?.takeIf { it.chapterId == state.nextChapterId }
    var nextSeamlessPreviewState by remember {
        mutableStateOf(SeamlessPreviewPaginationResult())
    }
    LaunchedEffect(
        activeNextPreview,
        usePageReader,
        seamlessChapterTransitionEnabled,
        isBookMode,
        currentPaginationLayoutKey,
        baseMeasurementTextPaint,
    ) {
        if (
            activeNextPreview == null ||
            !usePageReader ||
            !seamlessChapterTransitionEnabled ||
            isBookMode ||
            activeNextPreview.contentBlocks.isEmpty()
        ) {
            nextSeamlessPreviewState = SeamlessPreviewPaginationResult()
            return@LaunchedEffect
        }
        val paragraphSpacingPx = with(density) { state.readerSettings.paragraphSpacing.dp.roundToPx() }
        val forceParagraphIndent = state.readerSettings.forceParagraphIndent
        val cachedSlice = tryBuildSeamlessSliceFromCache(
            preview = activeNextPreview,
            takeLastSpread = false,
            layoutKey = currentPaginationLayoutKey,
            paragraphSpacingPx = paragraphSpacingPx,
            forceParagraphIndent = forceParagraphIndent,
            novelSpreadColumns = novelSpreadColumns,
            chapterPaginationCache = chapterPaginationCache,
        )
        if (cachedSlice != null) {
            nextSeamlessPreviewState = SeamlessPreviewPaginationResult(
                chapterId = activeNextPreview.chapterId,
                slice = cachedSlice,
            )
            return@LaunchedEffect
        }
        if (nextSeamlessPreviewState.chapterId != activeNextPreview.chapterId) {
            nextSeamlessPreviewState = SeamlessPreviewPaginationResult()
        }
        val budget = resolveNovelPageReaderPageBudget(
            screenWidthPx = effectivePageViewportSize.width,
            screenHeightPx = effectivePageViewportSize.height,
            density = density,
            fontSize = state.readerSettings.fontSize,
            lineHeight = state.readerSettings.lineHeight,
            marginDp = state.readerSettings.margin,
            contentPaddingDp = contentPaddingPx,
            spreadContentPaddingPx = spreadContentPaddingPx,
            statusBarTopPaddingDp = pageReaderStatusBarTopPadding,
            navigationBarHeightPx = pageReaderNavigationBarHeightPx,
            spreadColumns = novelSpreadColumns,
            cutoutLeftPx = spreadCutoutLeftPx,
            cutoutRightPx = spreadCutoutRightPx,
        )
        val textSizePx = with(density) { state.readerSettings.fontSize.sp.toPx() }
        val lineHeightMultiplier = state.readerSettings.lineHeight.coerceAtLeast(1f)
        val textAlign = state.readerSettings.textAlign
        val preserveSourceTextAlignInNative = state.readerSettings.preserveSourceTextAlignInNative
        val bionicReading = state.readerSettings.bionicReading
        val forcedTypefaceStyle = resolveForcedReaderTypefaceStyle(
            forceBoldText = state.readerSettings.forceBoldText,
            forceItalicText = state.readerSettings.forceItalicText,
        )
        val richNativeRendererExperimental = state.readerSettings.richNativeRendererExperimental
        val hyphenationEnabled = state.readerSettings.hyphenationEnabled
        val paintTemplate = TextPaint(baseMeasurementTextPaint)
        val output = withContext(Dispatchers.Default) {
            coroutineContext.ensureActive()
            val workerPaint = TextPaint(paintTemplate)
            val result = paginateAdjacentPreviewSlice(
                preview = activeNextPreview,
                takeLastSpread = false,
                layoutKey = currentPaginationLayoutKey,
                budget = budget,
                paragraphSpacingPx = paragraphSpacingPx,
                textSizePx = textSizePx,
                lineHeightMultiplier = lineHeightMultiplier,
                textAlign = textAlign,
                pageReaderLayoutTextAlign = pageReaderLayoutTextAlign,
                preserveSourceTextAlignInNative = preserveSourceTextAlignInNative,
                forceParagraphIndent = forceParagraphIndent,
                showPageChapterTitle = showPageChapterTitle,
                bionicReadingEnabled = bionicReading,
                forcedTypefaceStyle = forcedTypefaceStyle,
                richNativeRendererExperimental = richNativeRendererExperimental,
                hyphenationEnabled = hyphenationEnabled,
                composeTypeface = composeTypeface,
                chapterTitleTypeface = chapterTitleTypeface,
                densityScale = density.density,
                pageReaderTextSelectable = pageReaderTextSelectable,
                novelSpreadColumns = novelSpreadColumns,
                measurementPaint = workerPaint,
            )
            coroutineContext.ensureActive()
            result
        }
        output.cachedPagination?.let(chapterPaginationCache::put)
        nextSeamlessPreviewState = SeamlessPreviewPaginationResult(
            chapterId = activeNextPreview.chapterId,
            slice = output.slice,
        )
    }
    val nextChapterSeamlessPreview = if (
        activeNextPreview != null &&
        nextSeamlessPreviewState.chapterId == activeNextPreview.chapterId
    ) {
        nextSeamlessPreviewState.slice
    } else {
        SeamlessAdjacentPagesSlice()
    }

    val activePrevPreview = state.previousChapterPreview?.takeIf { it.chapterId == state.previousChapterId }
    var prevSeamlessPreviewState by remember {
        mutableStateOf(SeamlessPreviewPaginationResult())
    }
    LaunchedEffect(
        activePrevPreview,
        usePageReader,
        seamlessChapterTransitionEnabled,
        isBookMode,
        currentPaginationLayoutKey,
        baseMeasurementTextPaint,
    ) {
        if (
            activePrevPreview == null ||
            !usePageReader ||
            !seamlessChapterTransitionEnabled ||
            isBookMode ||
            activePrevPreview.contentBlocks.isEmpty()
        ) {
            prevSeamlessPreviewState = SeamlessPreviewPaginationResult()
            return@LaunchedEffect
        }
        val paragraphSpacingPx = with(density) { state.readerSettings.paragraphSpacing.dp.roundToPx() }
        val forceParagraphIndent = state.readerSettings.forceParagraphIndent
        val cachedSlice = tryBuildSeamlessSliceFromCache(
            preview = activePrevPreview,
            takeLastSpread = true,
            layoutKey = currentPaginationLayoutKey,
            paragraphSpacingPx = paragraphSpacingPx,
            forceParagraphIndent = forceParagraphIndent,
            novelSpreadColumns = novelSpreadColumns,
            chapterPaginationCache = chapterPaginationCache,
        )
        if (cachedSlice != null) {
            prevSeamlessPreviewState = SeamlessPreviewPaginationResult(
                chapterId = activePrevPreview.chapterId,
                slice = cachedSlice,
            )
            return@LaunchedEffect
        }
        if (prevSeamlessPreviewState.chapterId != activePrevPreview.chapterId) {
            prevSeamlessPreviewState = SeamlessPreviewPaginationResult()
        }
        val budget = resolveNovelPageReaderPageBudget(
            screenWidthPx = effectivePageViewportSize.width,
            screenHeightPx = effectivePageViewportSize.height,
            density = density,
            fontSize = state.readerSettings.fontSize,
            lineHeight = state.readerSettings.lineHeight,
            marginDp = state.readerSettings.margin,
            contentPaddingDp = contentPaddingPx,
            spreadContentPaddingPx = spreadContentPaddingPx,
            statusBarTopPaddingDp = pageReaderStatusBarTopPadding,
            navigationBarHeightPx = pageReaderNavigationBarHeightPx,
            spreadColumns = novelSpreadColumns,
            cutoutLeftPx = spreadCutoutLeftPx,
            cutoutRightPx = spreadCutoutRightPx,
        )
        val textSizePx = with(density) { state.readerSettings.fontSize.sp.toPx() }
        val lineHeightMultiplier = state.readerSettings.lineHeight.coerceAtLeast(1f)
        val textAlign = state.readerSettings.textAlign
        val preserveSourceTextAlignInNative = state.readerSettings.preserveSourceTextAlignInNative
        val bionicReading = state.readerSettings.bionicReading
        val forcedTypefaceStyle = resolveForcedReaderTypefaceStyle(
            forceBoldText = state.readerSettings.forceBoldText,
            forceItalicText = state.readerSettings.forceItalicText,
        )
        val richNativeRendererExperimental = state.readerSettings.richNativeRendererExperimental
        val hyphenationEnabled = state.readerSettings.hyphenationEnabled
        val paintTemplate = TextPaint(baseMeasurementTextPaint)
        val output = withContext(Dispatchers.Default) {
            coroutineContext.ensureActive()
            val workerPaint = TextPaint(paintTemplate)
            val result = paginateAdjacentPreviewSlice(
                preview = activePrevPreview,
                takeLastSpread = true,
                layoutKey = currentPaginationLayoutKey,
                budget = budget,
                paragraphSpacingPx = paragraphSpacingPx,
                textSizePx = textSizePx,
                lineHeightMultiplier = lineHeightMultiplier,
                textAlign = textAlign,
                pageReaderLayoutTextAlign = pageReaderLayoutTextAlign,
                preserveSourceTextAlignInNative = preserveSourceTextAlignInNative,
                forceParagraphIndent = forceParagraphIndent,
                showPageChapterTitle = showPageChapterTitle,
                bionicReadingEnabled = bionicReading,
                forcedTypefaceStyle = forcedTypefaceStyle,
                richNativeRendererExperimental = richNativeRendererExperimental,
                hyphenationEnabled = hyphenationEnabled,
                composeTypeface = composeTypeface,
                chapterTitleTypeface = chapterTitleTypeface,
                densityScale = density.density,
                pageReaderTextSelectable = pageReaderTextSelectable,
                novelSpreadColumns = novelSpreadColumns,
                measurementPaint = workerPaint,
            )
            coroutineContext.ensureActive()
            result
        }
        output.cachedPagination?.let(chapterPaginationCache::put)
        prevSeamlessPreviewState = SeamlessPreviewPaginationResult(
            chapterId = activePrevPreview.chapterId,
            slice = output.slice,
        )
    }
    val previousChapterSeamlessPreview = if (
        activePrevPreview != null &&
        prevSeamlessPreviewState.chapterId == activePrevPreview.chapterId
    ) {
        prevSeamlessPreviewState.slice
    } else {
        SeamlessAdjacentPagesSlice()
    }

    return NovelSeamlessAdjacentPreviews(
        previous = previousChapterSeamlessPreview,
        next = nextChapterSeamlessPreview,
    )
}

private class NovelAutoScrollEffectParams(
    val autoScrollController: NovelAutoScrollController,
    val autoScrollEnabled: Boolean,
    val autoScrollSpeed: Int,
    val state: NovelReaderScreenModel.State.Success,
    val usePageReader: Boolean,
    val showReaderUi: Boolean,
    val showWebView: Boolean,
    val webViewInstance: WebView?,
    val isBookMode: Boolean,
    val useNativeBookScroll: Boolean,
    val bookContentHandle: NovelBookContentHandle,
    val getWebAutoScrollNearEnd: () -> Boolean,
    val getPageReaderProgressPageIndex: () -> Int,
    val pageReaderItemsCount: Int,
    val pageReaderCharacterCounts: List<Int>,
    val novelSpreadColumns: Int,
    val onStepPageForward: suspend () -> Unit,
    val textListState: androidx.compose.foundation.lazy.LazyListState,
    val nativeScrollItemsCount: Int,
    val autoScrollContentReady: Boolean,
    val autoScrollHasRenderableItems: Boolean,
    val hasCompletedInitialReaderLayout: Boolean,
    val getReadingProgressPercent: () -> Int,
    val onRequestAutoScrollNextChapterPrefetch: () -> Unit,
    val onSpeedFactorChanged: (Float) -> Unit,
    val onAutoScrollEndStableFramesChanged: (Int) -> Unit,
    val onStableChapterEndAfterDwell: suspend () -> Unit,
)

@Composable
private fun NovelReaderAutoScrollEffect(params: NovelAutoScrollEffectParams) {
    val latestParams by rememberUpdatedState(params)
    LaunchedEffect(
        params.autoScrollEnabled,
        params.autoScrollSpeed,
        params.state.readerSettings.autoScrollInterval,
        params.state.readerSettings.autoScrollAdaptiveDelay,
        params.usePageReader,
        params.showReaderUi,
        params.showWebView,
        params.webViewInstance,
        if (params.isBookMode) Unit else params.state.nextChapterId,
        params.state.readerSettings.autoScrollChapterEndBehavior,
        if (params.isBookMode) Unit else params.pageReaderItemsCount,
        params.autoScrollContentReady,
        params.autoScrollHasRenderableItems,
        params.hasCompletedInitialReaderLayout,
        params.isBookMode,
        params.bookContentHandle.surface,
    ) {
        val controller = latestParams.autoScrollController
        if (!latestParams.autoScrollEnabled) {
            controller.stop()
            // The WebView book runs auto-scroll as a rAF loop inside its document; the loop has no
            // other way to learn that the chrome stopped asking for frames.
            latestParams.bookContentHandle.surface?.stopAutoScroll()
            return@LaunchedEffect
        }
        controller.start()
        // One target per surface, resolved once per effect run: every input that can change the
        // surface is already a key of this effect, so the loop below never branches per surface.
        val target: NovelAutoScrollTarget? = when {
            latestParams.isBookMode &&
                (latestParams.bookContentHandle.surface != null || !latestParams.useNativeBookScroll) ->
                latestParams.bookContentHandle.surface?.let { surface ->
                    BookSurfaceAutoScrollTarget(
                        surface = surface,
                        hasSectionsLeft = {
                            val bookModeState = latestParams.state.bookMode
                            resolveBookAutoScrollHasSectionsLeft(
                                sectionCount = bookModeState.sectionCount,
                                currentSectionIndex = bookModeState.currentSectionIndex,
                                renderedSectionIndices = bookModeState.renderedSectionIndices,
                                preparingSectionIndices = bookModeState.preparingSectionIndices,
                                failedSectionIndices = bookModeState.failedSectionIndices,
                                isReady = bookModeState.isReady,
                            )
                        },
                    )
                }
            latestParams.showWebView -> latestParams.webViewInstance?.let { webView ->
                WebViewAutoScrollTarget(
                    webView = webView,
                    reachedProgressThreshold = { latestParams.getWebAutoScrollNearEnd() },
                )
            }
            latestParams.usePageReader -> PageReaderAutoScrollTarget(
                currentPageIndex = { latestParams.getPageReaderProgressPageIndex() },
                pageCount = { latestParams.pageReaderItemsCount },
                characterCount = {
                    val pageIndex = latestParams.getPageReaderProgressPageIndex()
                    val characterCounts = latestParams.pageReaderCharacterCounts
                    val endExclusive = (pageIndex + latestParams.novelSpreadColumns)
                        .coerceAtMost(characterCounts.size)
                    (pageIndex until endExclusive).sumOf { index ->
                        characterCounts.getOrElse(index) { 0 }
                    }
                },
                onStepPage = {
                    latestParams.onStepPageForward()
                },
                spreadColumns = { latestParams.novelSpreadColumns },
            )
            else -> LazyListAutoScrollTarget(
                listState = latestParams.textListState,
                nearConfiguredEnd = {
                    val listState = latestParams.textListState
                    val layoutInfo = listState.layoutInfo
                    val lastVisibleItem = layoutInfo.visibleItemsInfo.lastOrNull()
                    val offsetThreshold = latestParams.state.readerSettings.autoScrollOffset
                    offsetThreshold > 0 &&
                        lastVisibleItem != null &&
                        lastVisibleItem.index >= latestParams.nativeScrollItemsCount - 1 &&
                        lastVisibleItem.offset + lastVisibleItem.size <=
                        layoutInfo.viewportEndOffset + offsetThreshold
                },
            )
        }
        while (isActive && latestParams.autoScrollEnabled) {
            if (latestParams.showReaderUi) {
                controller.pause()
                target?.syncAutoScrollSpeed(0f)
                // Pausing must stop the in-document loop too: it would otherwise keep advancing the
                // viewport while the reader UI is visible and the chrome is not asking for frames.
                latestParams.bookContentHandle.surface?.stopAutoScroll()
                delay(120)
                continue
            }
            controller.resume()

            // The surface this run belongs to is not mounted yet (book renderer or chapter WebView
            // still attaching). Every input that can produce it is a key of this effect, so idling
            // here is enough: the effect restarts once it exists.
            if (target == null) {
                controller.resetFrameState()
                latestParams.onAutoScrollEndStableFramesChanged(0)
                delay(120)
                continue
            }

            if (resolveAutoScrollPrefetchNeededByPercent(
                    progressPercent = latestParams.getReadingProgressPercent(),
                    behavior = latestParams.state.readerSettings.autoScrollChapterEndBehavior,
                )
            ) {
                latestParams.onRequestAutoScrollNextChapterPrefetch()
            }

            if (!controller.tickSpeedFactor(
                    nowNanos = System.nanoTime(),
                    delta = AUTO_SCROLL_SPEED_FACTOR_DELTA,
                )
            ) {
                target.syncAutoScrollSpeed(0f)
                delay(100)
                continue
            }
            val currentSpeedFactor = controller.speedFactor
            latestParams.onSpeedFactorChanged(currentSpeedFactor)

            if (target.isPaginated()) {
                controller.resetFrameState()
                latestParams.onAutoScrollEndStableFramesChanged(0)
                // Only the page reader counts characters; continuous-but-paginated surfaces report
                // 0, which keeps the delay at the plain interval exactly as before.
                val pageCharacterCount = target.pageDelayCharacterCount()
                delay(
                    autoScrollPageDelayMsForCharacterCount(
                        intervalSeconds = latestParams.state.readerSettings.autoScrollInterval,
                        characterCount = pageCharacterCount,
                        adaptiveEnabled = latestParams.state.readerSettings.autoScrollAdaptiveDelay &&
                            pageCharacterCount > 0,
                    ),
                )
                if (latestParams.showReaderUi || !latestParams.autoScrollEnabled) continue
                if (target.canScrollForward()) {
                    target.stepPage(forward = true)
                } else if (
                    latestParams.autoScrollContentReady &&
                    latestParams.hasCompletedInitialReaderLayout &&
                    latestParams.autoScrollHasRenderableItems
                ) {
                    latestParams.onStableChapterEndAfterDwell()
                }
                continue
            }

            val basePhysicalRate = autoScrollPixelsPerSecond(latestParams.autoScrollSpeed)
            val physicalRate = basePhysicalRate * currentSpeedFactor
            if (target.syncAutoScrollSpeed(physicalRate)) {
                controller.resetFrameState()
                delay(16)
                val canForward = target.canScrollForward()
                val frameResult = controller.onScrolled(
                    canScrollForward = canForward,
                    scrollConsumedPx = if (canForward) 1f else 0f,
                    isContentReady = latestParams.autoScrollContentReady,
                    hasCompletedInitialLayout = latestParams.hasCompletedInitialReaderLayout,
                    hasRenderableItems = latestParams.autoScrollHasRenderableItems,
                )
                latestParams.onAutoScrollEndStableFramesChanged(controller.stableEndFrames)
                if (frameResult == NovelAutoScrollFrameResult.ReachedEnd) {
                    target.syncAutoScrollSpeed(0f)
                    latestParams.onStableChapterEndAfterDwell()
                }
                continue
            }

            val stepPx = controller.frameStepPx(
                speed = latestParams.autoScrollSpeed,
                frameTimeNanos = withFrameNanos { it },
            )
            if (stepPx == 0) continue
            val consumedPx = target.scrollBy(stepPx)
            val frameResult = controller.onScrolled(
                canScrollForward = target.canScrollForward(),
                scrollConsumedPx = consumedPx,
                isContentReady = latestParams.autoScrollContentReady,
                hasCompletedInitialLayout = latestParams.hasCompletedInitialReaderLayout,
                hasRenderableItems = latestParams.autoScrollHasRenderableItems,
            )
            latestParams.onAutoScrollEndStableFramesChanged(controller.stableEndFrames)
            if (frameResult == NovelAutoScrollFrameResult.ReachedEnd) {
                latestParams.onStableChapterEndAfterDwell()
            }
        }
    }
}

/**
 * Isolated reader chrome, auto-scroll overlays, and selection translation overlay extracted from
 * [NovelReaderContentHost] to keep the outer root Box lambda well below Dalvik's register limits
 * and prevent R8 register-allocation aliasing on boolean/constant registers in release builds.
 */
@Composable
private fun BoxScope.NovelReaderChromeAndAutoScrollOverlays(
    state: NovelReaderScreenModel.State.Success,
    showReaderUi: Boolean,
    readingProgressPercent: Int,
    usePageReader: Boolean,
    eInkProfile: EInkProfile,
    isEInkMode: Boolean,
    flashOnPageChange: Boolean,
    displayRefreshHost: DisplayRefreshHost,
    autoScrollEnabled: Boolean,
    autoScrollSpeed: Int,
    autoScrollExpanded: Boolean,
    autoScrollEndDwellActive: Boolean,
    autoScrollEndDwellRemainingSeconds: Int,
    pageReaderCharacterCounts: List<Int>,
    pageReaderProgressPageIndex: Int,
    ttsPlacement: NovelReaderTtsSettingsPlacementSnapshot,
    currentTtsStartRequest: NovelTtsPlaybackStartRequest,
    navigationBarHeight: Int,
    density: Density,
    appHaptics: AppHaptics,
    actions: NovelReaderScreenActions,
    autoScrollPreferenceWriter: NovelReaderAutoScrollPreferenceWriter,
    onOpenHighlights: () -> Unit,
    onAutoScrollSpeedChange: (Int) -> Unit,
    onAutoScrollToggleFromTopBar: () -> Unit,
    onAutoScrollToggleFromFab: () -> Unit,
    onAutoScrollToggleExpanded: () -> Unit,
    onAutoScrollGoNow: () -> Unit,
    onAutoScrollStop: () -> Unit,
    onAutoScrollStay: () -> Unit,
    onOpenChapterList: () -> Unit,
    onOpenWebView: (String) -> Unit,
    onScrollToTop: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenTtsBehaviorSettings: () -> Unit,
    onOpenGeminiDialog: () -> Unit,
    onOpenGoogleDialog: () -> Unit,
    onOpenPreviousChapterFromReader: () -> Unit,
    onOpenNextChapterFromReader: () -> Unit,
) {
    if (shouldShowPersistentProgressLine(showReaderUi = showReaderUi)) {
        val lineColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(2.dp)
                .background(lineColor.copy(alpha = 0.18f)),
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth(readingProgressPercent.coerceIn(0, 100) / 100f)
                .height(2.dp)
                .background(lineColor),
        )
    }

    NovelReaderTopBarPanel(
        visible = showReaderUi,
        novelTitle = state.novel.title,
        chapterName = state.chapter.name,
        chapterBookmarked = state.chapter.bookmark,
        autoScrollExpanded = autoScrollExpanded,
        usePageReader = usePageReader,
        autoScrollIntervalSeconds = state.readerSettings.autoScrollInterval,
        autoScrollAdaptiveDelay = state.readerSettings.autoScrollAdaptiveDelay,
        autoScrollSpeed = autoScrollSpeed,
        chapterEndBehavior = state.readerSettings.autoScrollChapterEndBehavior,
        autoScrollEndPauseMs = state.readerSettings.autoScrollEndPauseMs,
        autoScrollEnabled = autoScrollEnabled,
        showFloatingButton = state.readerSettings.showAutoScrollFloatingButton,
        adaptiveDelayCharacterCount = {
            pageReaderCharacterCounts.getOrNull(pageReaderProgressPageIndex) ?: 0
        },
        modifier = Modifier.align(Alignment.TopCenter),
        onBack = actions.onBack,
        onToggleBookmark = actions.onToggleBookmark,
        onOpenHighlights = onOpenHighlights,
        onHapticTap = { appHaptics.tap() },
        onIntervalChange = { autoScrollPreferenceWriter.persistAutoScrollIntervalPreference(it) },
        onAdaptiveDelayChange = { autoScrollPreferenceWriter.persistAutoScrollAdaptiveDelayPreference(it) },
        onSpeedChange = onAutoScrollSpeedChange,
        onChapterEndBehaviorChange = { autoScrollPreferenceWriter.persistAutoScrollChapterEndBehaviorPreference(it) },
        onEndPauseMsChange = { autoScrollPreferenceWriter.persistAutoScrollEndPauseMsPreference(it) },
        onToggleAutoScroll = onAutoScrollToggleFromTopBar,
        onShowFloatingButtonChange = {
            autoScrollPreferenceWriter.persistShowFloatingButtonPreference(it)
        },
        onToggleExpanded = onAutoScrollToggleExpanded,
    )

    NovelReaderBottomPanel(
        visible = showReaderUi,
        ttsEnabled = state.readerSettings.ttsEnabled,
        ttsUiState = state.ttsUiState,
        ttsStartRequest = currentTtsStartRequest,
        previousChapterId = state.previousChapterId,
        nextChapterId = state.nextChapterId,
        chapterWebUrl = state.chapterWebUrl,
        chapterUrl = state.chapter.url,
        novelUrl = state.novel.url,
        ttsPlacement = ttsPlacement,
        geminiEnabled =
        state.readerSettings.geminiEnabled || state.readerSettings.aiTranslationProfileNeedsConfiguration,
        isGeminiTranslating = state.isGeminiTranslating,
        geminiButtonActiveLabel = stringResource(AYMR.strings.novel_reader_gemini_button_active),
        geminiButtonLabel = stringResource(AYMR.strings.novel_reader_gemini_button),
        googleTranslationEnabled = state.readerSettings.googleTranslationEnabled,
        isGoogleTranslating = state.isGoogleTranslating,
        hasGoogleTranslationCache = state.hasGoogleTranslationCache,
        isGoogleTranslationVisible = state.isGoogleTranslationVisible,
        dictionaryQuickAccessEnabled = actions.onOpenDictionaryHistory != null &&
            remember { Injekt.get<NovelReaderPreferences>().novelDictionaryQuickAccess() }
                .collectAsState().value,
        onOpenDictionaryHistory = actions.onOpenDictionaryHistory,
        onOpenPreviousChapter = actions.onOpenPreviousChapter,
        onOpenNextChapter = actions.onOpenNextChapter,
        onOpenChapterList = onOpenChapterList,
        onOpenWebView = onOpenWebView,
        onScrollToTop = onScrollToTop,
        onOpenSettings = onOpenSettings,
        onOpenTtsBehaviorSettings = onOpenTtsBehaviorSettings,
        onOpenGeminiDialog = onOpenGeminiDialog,
        onOpenGoogleDialog = onOpenGoogleDialog,
        onToggleTtsPlayback = { actions.onToggleTtsPlayback(currentTtsStartRequest) },
        onStopTtsPlayback = actions.onStopTtsPlayback,
        onSkipPreviousTts = actions.onSkipPreviousTts,
        onSkipNextTts = actions.onSkipNextTts,
        onSetTtsEnginePackage = actions.onSetTtsEnginePackage,
        onSetTtsVoiceId = actions.onSetTtsVoiceId,
        onSetTtsLocaleTag = actions.onSetTtsLocaleTag,
        onSetTtsSpeechRate = actions.onSetTtsSpeechRate,
        onSetTtsPitch = actions.onSetTtsPitch,
        onDisableTts = actions.onDisableTts,
        onPreviewTtsVoice = actions.onPreviewTtsVoice,
        onStopTtsVoicePreview = actions.onStopTtsVoicePreview,
        onSetTtsSleepTimer = actions.onSetTtsSleepTimer,
        onSetTtsSleepTimerEndOfChapter = actions.onSetTtsSleepTimerEndOfChapter,
        onOpenPreviousChapterFromReader = onOpenPreviousChapterFromReader,
        onOpenNextChapterFromReader = onOpenNextChapterFromReader,
        navigationBarHeightPx = navigationBarHeight,
        density = density,
        modifier = Modifier.align(Alignment.BottomCenter),
    )

    SelectedTextTranslationOverlay(
        state = state,
        onTranslate = actions.onTranslateSelectedText,
        onRetry = actions.onRetrySelectedTextTranslation,
        onDismiss = actions.onDismissSelectedTextTranslation,
        onLookupDefinition = actions.onLookupSelectedTextDefinition,
        onRetryDictionary = actions.onRetryNovelDictionary,
        onDismissDictionary = actions.onDismissNovelDictionary,
        onPlayPronunciation = actions.onPlaySelectedTextPronunciation,
        modifier = Modifier.align(Alignment.BottomEnd),
    )

    if (flashOnPageChange && eInkProfile.isEnabled) {
        DisplayRefreshHost(
            hostState = displayRefreshHost,
        )
    }

    NovelReaderAutoScrollEndOverlay(
        visible = autoScrollEndDwellActive && autoScrollEnabled && !showReaderUi,
        nextChapterName = state.nextChapterName,
        remainingSeconds = autoScrollEndDwellRemainingSeconds,
        isEInkMode = eInkProfile.isEnabled || isEInkMode,
        onGoNow = onAutoScrollGoNow,
        onStop = onAutoScrollStop,
        onStay = onAutoScrollStay,
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .padding(horizontal = 16.dp, vertical = 72.dp),
    )

    AutoScrollActionFab(
        autoScrollEnabled = autoScrollEnabled,
        showFab = state.readerSettings.showAutoScrollFloatingButton && !showReaderUi,
        contentDescription = stringResource(
            if (autoScrollEnabled) {
                AYMR.strings.novel_reader_auto_scroll_pause_description
            } else {
                AYMR.strings.novel_reader_auto_scroll_play_description
            },
        ),
        longClickLabel = stringResource(AYMR.strings.novel_reader_auto_scroll_settings_description),
        onClick = onAutoScrollToggleFromFab,
        onLongClick = onAutoScrollToggleExpanded,
        modifier = Modifier
            .align(Alignment.BottomEnd)
            .padding(16.dp),
    )
}

/**
 * Isolated dialogs and media sheets host extracted from [NovelReaderContentHost] so the outer
 * root Box lambda does not capture ~55 individual callback fields from [NovelReaderScreenActions].
 */
@Composable
private fun NovelReaderOverlaysDialogHost(
    state: NovelReaderScreenModel.State.Success,
    actions: NovelReaderScreenActions,
    showWebView: Boolean,
    usePageReader: Boolean,
    ttsPlacement: NovelReaderTtsSettingsPlacementSnapshot,
    showSettings: Boolean,
    onDismissSettings: () -> Unit,
    showChapterList: Boolean,
    onDismissChapterList: () -> Unit,
    showTtsBehaviorSettings: Boolean,
    onDismissTtsBehaviorSettings: () -> Unit,
    showGeminiDialog: Boolean,
    onDismissGeminiDialog: () -> Unit,
    showGoogleDialog: Boolean,
    onDismissGoogleDialog: () -> Unit,
    translationSwitchRequest: TranslationSwitchRequest?,
    onDismissTranslationSwitchRequest: () -> Unit,
    onRequestGeminiTranslationStart: (profileId: String?, forceRetranslate: Boolean) -> Unit,
    onRequestGoogleTranslationStart: () -> Unit,
    activeImageActionsUrl: String?,
    onDismissImageActions: () -> Unit,
    activeImageViewerUrl: String?,
    onDismissImageViewer: () -> Unit,
    activeFootnoteDialog: NovelFootnoteDialogData?,
    onDismissFootnoteDialog: () -> Unit,
    lastCustomJsError: String? = null,
    onDismissCustomJsError: () -> Unit = {},
    onReRunCustomJs: () -> Unit = {},
    coroutineScope: CoroutineScope,
) {
    NovelReaderDialogHost(
        showSettings = showSettings,
        showChapterList = showChapterList,
        showTtsBehaviorSettings = showTtsBehaviorSettings,
        showGeminiDialog = showGeminiDialog,
        showGoogleDialog = showGoogleDialog,
        translationSwitchRequest = translationSwitchRequest,
        state = state,
        showWebView = showWebView,
        usePageReader = usePageReader,
        ttsPlacement = ttsPlacement,
        lastCustomJsError = lastCustomJsError,
        onDismissCustomJsError = onDismissCustomJsError,
        onReRunCustomJs = onReRunCustomJs,
        actions = NovelReaderDialogActions(
            onDismissSettings = onDismissSettings,
            onDismissChapterList = onDismissChapterList,
            onOpenBottomSheet = actions.onOpenBottomSheet,
            onOpenChapter = actions.onOpenChapter,
            onDownloadChapter = actions.onDownloadChapter,
            onDismissTtsBehaviorSettings = onDismissTtsBehaviorSettings,
            onDismissGeminiDialog = onDismissGeminiDialog,
            onDismissGoogleDialog = onDismissGoogleDialog,
            onDismissTranslationSwitchRequest = onDismissTranslationSwitchRequest,
            requestGeminiTranslationStart = { onRequestGeminiTranslationStart(null, false) },
            requestGeminiTranslationStartForProfile = onRequestGeminiTranslationStart,
            onClearSuppressedGeminiCompletion = actions.onClearSuppressedGeminiCompletion,
            requestGoogleTranslationStart = onRequestGoogleTranslationStart,
            onPrepareWholeBook = actions.onPrepareWholeBook,
            onStopGeminiTranslation = actions.onStopGeminiTranslation,
            onToggleGeminiTranslationVisibility = actions.onToggleGeminiTranslationVisibility,
            onClearGeminiTranslation = actions.onClearGeminiTranslation,
            onClearGeminiTranslationForSwitch = actions.onClearGeminiTranslationForSwitch,
            onClearAllGeminiTranslationCache = actions.onClearAllGeminiTranslationCache,
            onAddAiTranslationLog = actions.onAddAiTranslationLog,
            onClearGeminiLogs = actions.onClearGeminiLogs,
            onSetGeminiApiKey = actions.onSetGeminiApiKey,
            onSetGeminiModel = actions.onSetGeminiModel,
            onRefreshGeminiModels = actions.onRefreshGeminiModels,
            onSetGeminiBatchSize = actions.onSetGeminiBatchSize,
            onSetGeminiConcurrency = actions.onSetGeminiConcurrency,
            onSetGeminiRelaxedMode = actions.onSetGeminiRelaxedMode,
            onSetGeminiDisableCache = actions.onSetGeminiDisableCache,
            onSetGeminiReasoningEffort = actions.onSetGeminiReasoningEffort,
            onSetGeminiBudgetTokens = actions.onSetGeminiBudgetTokens,
            onSetGeminiTemperature = actions.onSetGeminiTemperature,
            onSetGeminiTopP = actions.onSetGeminiTopP,
            onSetGeminiTopK = actions.onSetGeminiTopK,
            onSetGeminiPromptMode = actions.onSetGeminiPromptMode,
            onSetGeminiSourceLang = actions.onSetGeminiSourceLang,
            onSetGeminiTargetLang = actions.onSetGeminiTargetLang,
            onSetGeminiStylePreset = actions.onSetGeminiStylePreset,
            onSetGeminiEnabledPromptModifiers = actions.onSetGeminiEnabledPromptModifiers,
            onSetGeminiCustomPromptModifier = actions.onSetGeminiCustomPromptModifier,
            onSetGeminiAutoTranslateEnglishSource = actions.onSetGeminiAutoTranslateEnglishSource,
            onSetGeminiPrefetchNextChapterTranslation = actions.onSetGeminiPrefetchNextChapterTranslation,
            onSetGeminiPrivateUnlocked = actions.onSetGeminiPrivateUnlocked,
            onSetGeminiPrivatePythonLikeMode = actions.onSetGeminiPrivatePythonLikeMode,
            onSetTranslationProvider = actions.onSetTranslationProvider,
            onSetOpenRouterBaseUrl = actions.onSetOpenRouterBaseUrl,
            onSetOpenRouterApiKey = actions.onSetOpenRouterApiKey,
            onSetOpenRouterModel = actions.onSetOpenRouterModel,
            onRefreshOpenRouterModels = actions.onRefreshOpenRouterModels,
            onTestOpenRouterConnection = actions.onTestOpenRouterConnection,
            onSetDeepSeekBaseUrl = actions.onSetDeepSeekBaseUrl,
            onSetDeepSeekApiKey = actions.onSetDeepSeekApiKey,
            onSetDeepSeekModel = actions.onSetDeepSeekModel,
            onRefreshDeepSeekModels = actions.onRefreshDeepSeekModels,
            onTestDeepSeekConnection = actions.onTestDeepSeekConnection,
            onSetMistralBaseUrl = actions.onSetMistralBaseUrl,
            onSetMistralApiKey = actions.onSetMistralApiKey,
            onSetMistralModel = actions.onSetMistralModel,
            onRefreshMistralModels = actions.onRefreshMistralModels,
            onTestMistralConnection = actions.onTestMistralConnection,
            onSetNvidiaBaseUrl = actions.onSetNvidiaBaseUrl,
            onSetNvidiaApiKey = actions.onSetNvidiaApiKey,
            onSetNvidiaModel = actions.onSetNvidiaModel,
            onRefreshNvidiaModels = actions.onRefreshNvidiaModels,
            onTestNvidiaConnection = actions.onTestNvidiaConnection,
            onSetOllamaCloudBaseUrl = actions.onSetOllamaCloudBaseUrl,
            onSetOllamaCloudApiKey = actions.onSetOllamaCloudApiKey,
            onSetOllamaCloudModel = actions.onSetOllamaCloudModel,
            onRefreshOllamaCloudModels = actions.onRefreshOllamaCloudModels,
            onTestOllamaCloudConnection = actions.onTestOllamaCloudConnection,
            onStopGoogleTranslation = actions.onStopGoogleTranslation,
            onResumeGoogleTranslation = actions.onResumeGoogleTranslation,
            onToggleGoogleTranslationVisibility = actions.onToggleGoogleTranslationVisibility,
            onClearGoogleTranslation = actions.onClearGoogleTranslation,
            onSetGoogleTranslationAutoStart = actions.onSetGoogleTranslationAutoStart,
            onSetGoogleTranslationSourceLang = actions.onSetGoogleTranslationSourceLang,
            onSetGoogleTranslationTargetLang = actions.onSetGoogleTranslationTargetLang,
            onStartGeminiTranslation = actions.onStartGeminiTranslation,
            onStartGeminiTranslationForProfile = actions.onStartGeminiTranslationForProfile,
            onStartGoogleTranslation = actions.onStartGoogleTranslation,
        ),
    )

    val imageActionContext = LocalContext.current
    fun saveReaderImage(targetUrl: String) {
        coroutineScope.launch {
            val file = NovelImageActionHelper.resolveImageFile(imageActionContext, targetUrl)
            if (file != null) {
                val imageSaver = eu.kanade.tachiyomi.data.saver.ImageSaver(imageActionContext)
                val uri = runCatching {
                    imageSaver.save(
                        eu.kanade.tachiyomi.data.saver.Image.Page(
                            inputStream = { file.inputStream() },
                            name = "novel_${state.chapter.name}_${file.nameWithoutExtension}",
                            location = eu.kanade.tachiyomi.data.saver.Location.Pictures("Novel"),
                        ),
                    )
                }.getOrDefault(android.net.Uri.fromFile(file))
                val notifier = eu.kanade.tachiyomi.ui.reader.SaveImageNotifier(imageActionContext)
                notifier.onComplete(uri)
            } else {
                val notifier = eu.kanade.tachiyomi.ui.reader.SaveImageNotifier(imageActionContext)
                notifier.onError("Failed to resolve image")
            }
        }
    }

    fun shareReaderImage(targetUrl: String) {
        coroutineScope.launch {
            val file = NovelImageActionHelper.resolveImageFile(imageActionContext, targetUrl)
            NovelImageActionHelper.shareImage(imageActionContext, targetUrl, file)
        }
    }

    fun copyReaderImageLink(targetUrl: String) {
        NovelImageActionHelper.copyToClipboard(imageActionContext, "Image Link", targetUrl)
    }

    activeImageActionsUrl?.let { imageUrl ->
        NovelImageActionsDialog(
            imageUrl = imageUrl,
            onDismissRequest = onDismissImageActions,
            onSaveImage = { saveReaderImage(imageUrl) },
            onShareImage = { shareReaderImage(imageUrl) },
            onCopyLink = { copyReaderImageLink(imageUrl) },
        )
    }

    activeImageViewerUrl?.let { imageUrl ->
        NovelImageViewerDialog(
            imageUrl = imageUrl,
            onDismiss = onDismissImageViewer,
            onSaveImage = { saveReaderImage(imageUrl) },
            onShareImage = { shareReaderImage(imageUrl) },
            onCopyLink = { copyReaderImageLink(imageUrl) },
        )
    }

    activeFootnoteDialog?.let { footnote ->
        NovelFootnoteDialog(
            footnote = footnote,
            onDismiss = onDismissFootnoteDialog,
            onOpenExternalUrl = { externalUrl ->
                imageActionContext.startActivity(
                    WebViewActivity.newIntent(
                        context = imageActionContext,
                        url = externalUrl,
                        sourceId = state.novel.source,
                        title = state.novel.title,
                    ),
                )
            },
        )
    }
}

private class NovelNativeAndBookReaderParams(
    val state: NovelReaderScreenModel.State.Success,
    val actions: NovelReaderScreenActions,
    val refererUrl: String?,
    val hasCompletedInitialReaderLayout: Boolean,
    val reportReadingProgress: (Int, Int, Long?, Boolean, Boolean) -> Unit,
    val textListState: androidx.compose.foundation.lazy.LazyListState,
    val showReaderUi: Boolean,
    val appearance: NovelReaderAppearanceState,
    val layout: NovelReaderLayoutState,
    val position: NovelReaderPositionState,
    val ttsAndProgress: NovelReaderTtsAndProgressState,
    val onOpenFootnoteDialog: (NovelFootnoteDialogData) -> Unit,
    val onOpenImageViewer: (String) -> Unit,
    val onOpenImageActions: (String) -> Unit,
    val customJsRunNonce: Int,
    val onCustomJsStatus: (Boolean, String?) -> Unit,
    val onReaderShortTap: (Float, Float, Float, Float) -> Unit,
    val isBookMode: Boolean,
    val bookEngineSpine: NovelBookSpine,
    val bookInitialLocation: NovelBookLocation,
    val bookSeekRequest: BookSeekRequest?,
    val bookWindow: NovelBookWindowState,
    val bookContentHandle: NovelBookContentHandle,
    val bookRendererDecision: NovelBookRendererDecision,
    val nextSelectedTextSelectionSessionId: () -> Long,
    val seamlessChapterTransitionEnabled: Boolean,
    val showWebView: Boolean,
    val onMoveBackwardWithAnimation: () -> Unit,
    val onMoveForwardWithAnimation: () -> Unit,
    val onMoveBackward: () -> Unit,
    val onMoveForward: () -> Unit,
    val onOpenPreviousChapterFromReader: () -> Unit,
    val onOpenNextChapterFromReader: () -> Unit,
    val onConsumePageTurnRequestedPage: () -> Unit,
    val onPageTurnCurrentPageChange: (Int) -> Unit,
    val onConsumePageTurnChapterNavigationRequest: () -> Unit,
)

/**
 * Isolated native-scroll, paged, and book content renderers extracted from [NovelReaderContentHost]
 * so the root Box lambda stays well below Dalvik's 255-register boundary.
 */
@Composable
private fun NovelNativeAndBookReaderContent(params: NovelNativeAndBookReaderParams) {
    val state = params.state
    val actions = params.actions
    val context = LocalContext.current
    val chapterImageModels = remember(
        params.layout.scrollContentBlocks,
        params.layout.richScrollBlocks,
        params.refererUrl,
    ) {
        extractChapterImageModels(
            params.layout.scrollContentBlocks.ifEmpty { params.layout.richScrollBlocks },
            params.refererUrl,
        )
    }
    LaunchedEffect(state.chapter.id, chapterImageModels, params.position.pageReaderProgressPageIndex) {
        if (chapterImageModels.isNotEmpty()) {
            NovelChapterImagePrefetcher.prefetch(
                context = context,
                imageModels = chapterImageModels,
                activeImageIndex = params.position.pageReaderProgressPageIndex,
            )
        }
    }
    // Track progress according to the active reader mode.
    if (params.layout.usePageReader) {
        LaunchedEffect(
            params.position.pageReaderProgressPageIndex,
            params.layout.pageReaderItemsCount,
            params.position.isInitialPositionRestored,
            params.hasCompletedInitialReaderLayout,
            params.position.isPagedReflowPending,
            params.position.pageTurnRequestedPage,
        ) {
            if (
                !params.hasCompletedInitialReaderLayout ||
                !params.position.isInitialPositionRestored ||
                params.layout.pageReaderItemsCount <= 0 ||
                params.position.isPagedReflowPending ||
                params.position.pageTurnRequestedPage >= 0
            ) {
                return@LaunchedEffect
            }
            params.reportReadingProgress(
                params.position.pageReaderProgressPageIndex,
                params.layout.pageReaderItemsCount,
                encodePageReaderProgress(
                    index = params.position.pageReaderProgressPageIndex,
                    totalItems = params.layout.pageReaderItemsCount,
                ),
                true,
                params.position.isInitialPositionRestored,
            )
        }
        DisposableEffect(params.position.pagerState, state.chapter.id) {
            onDispose {
                val latestTotal = params.position.getLatestPageReaderItemsCount()
                val latestRestored = params.position.getLatestIsInitialPositionRestored()
                if (
                    shouldReportPageReaderProgressOnDispose(
                        hasCompletedInitialLayout = params.position.getLatestHasCompletedInitialReaderLayout(),
                        isInitialPositionRestored = latestRestored,
                        isPagedReflowPending = params.position.getLatestIsPagedReflowPending(),
                        requestedPage = params.position.getLatestPageTurnRequestedPage(),
                        totalItems = latestTotal,
                    )
                ) {
                    val latestIndex = params.position.getLatestPageReaderProgressPageIndex()
                    params.reportReadingProgress(
                        latestIndex,
                        latestTotal,
                        encodePageReaderProgress(
                            index = latestIndex,
                            totalItems = latestTotal,
                        ),
                        false,
                        latestRestored,
                    )
                }
            }
        }
    } else {
        LaunchedEffect(
            state.chapter.id,
            params.textListState,
            params.textListState.firstVisibleItemIndex,
            params.textListState.canScrollForward,
            params.layout.nativeScrollItemsCount,
        ) {
            if (
                !shouldTrackNativeScrollProgress(
                    totalItemsCount = params.textListState.layoutInfo.totalItemsCount,
                    hasVisibleItems = params.textListState.layoutInfo.visibleItemsInfo.isNotEmpty(),
                    restoredChapterId = params.position.appliedNativeScrollRestoreChapterId[0],
                    currentChapterId = state.chapter.id,
                )
            ) {
                return@LaunchedEffect
            }
            val (progressIndex, progressTotal) = resolveNativeScrollProgressForTracking(
                firstVisibleItemIndex = params.textListState.firstVisibleItemIndex,
                textBlocksCount = params.layout.nativeScrollItemsCount,
                canScrollForward = params.textListState.canScrollForward,
            )
            params.reportReadingProgress(
                progressIndex,
                progressTotal,
                encodeNativeScrollProgress(
                    index = params.textListState.firstVisibleItemIndex,
                    offsetPx = params.textListState.firstVisibleItemScrollOffset,
                    totalItems = params.layout.nativeScrollItemsCount,
                ),
                false,
                true,
            )
        }
        // Persist intra-block scroll offsets once scrolling settles so ON_STOP or
        // seamless chapter switches never drop mid-paragraph scroll positions.
        LaunchedEffect(state.chapter.id, params.textListState, params.layout.nativeScrollItemsCount) {
            snapshotFlow {
                Triple(
                    params.textListState.isScrollInProgress,
                    params.textListState.firstVisibleItemIndex,
                    params.textListState.firstVisibleItemScrollOffset,
                )
            }
                .distinctUntilChanged()
                .collectLatest { (isScrolling, itemIndex, scrollOffsetPx) ->
                    if (isScrolling) return@collectLatest
                    delay(250L)
                    if (
                        !shouldTrackNativeScrollProgress(
                            totalItemsCount = params.textListState.layoutInfo.totalItemsCount,
                            hasVisibleItems = params.textListState.layoutInfo.visibleItemsInfo.isNotEmpty(),
                            restoredChapterId = params.position.appliedNativeScrollRestoreChapterId[0],
                            currentChapterId = state.chapter.id,
                        )
                    ) {
                        return@collectLatest
                    }
                    val (progressIndex, progressTotal) = resolveNativeScrollProgressForTracking(
                        firstVisibleItemIndex = itemIndex,
                        textBlocksCount = params.layout.nativeScrollItemsCount,
                        canScrollForward = params.textListState.canScrollForward,
                    )
                    params.reportReadingProgress(
                        progressIndex,
                        progressTotal,
                        encodeNativeScrollProgress(
                            index = itemIndex,
                            offsetPx = scrollOffsetPx,
                            totalItems = params.layout.nativeScrollItemsCount,
                        ),
                        false,
                        true,
                    )
                }
        }
        DisposableEffect(state.chapter.id, params.textListState, params.layout.nativeScrollItemsCount) {
            onDispose {
                if (
                    !shouldTrackNativeScrollProgress(
                        totalItemsCount = params.textListState.layoutInfo.totalItemsCount,
                        hasVisibleItems = params.textListState.layoutInfo.visibleItemsInfo.isNotEmpty(),
                        restoredChapterId = params.position.appliedNativeScrollRestoreChapterId[0],
                        currentChapterId = state.chapter.id,
                    )
                ) {
                    return@onDispose
                }
                val (progressIndex, progressTotal) = resolveNativeScrollProgressForTracking(
                    firstVisibleItemIndex = params.textListState.firstVisibleItemIndex,
                    textBlocksCount = params.layout.nativeScrollItemsCount,
                    canScrollForward = params.textListState.canScrollForward,
                )
                params.reportReadingProgress(
                    progressIndex,
                    progressTotal,
                    encodeNativeScrollProgress(
                        index = params.textListState.firstVisibleItemIndex,
                        offsetPx = params.textListState.firstVisibleItemScrollOffset,
                        totalItems = params.layout.nativeScrollItemsCount,
                    ),
                    false,
                    true,
                )
            }
        }
    }

    // Page Reader Mode (постраничный режим)
    val bookReaderPaddingPx = with(params.layout.density) { 4.dp.roundToPx() }
    val bookReaderMaxStatusInsetPx = with(params.layout.density) { 16.dp.roundToPx() }
    val bookReaderPaddingTop = resolveWebViewPaddingTopPx(
        statusBarHeightPx = params.layout.statusBarHeight,
        showReaderUi = params.showReaderUi,
        appBarHeightPx = params.layout.appBarHeight,
        basePaddingPx = bookReaderPaddingPx,
        maxStatusBarInsetPx = bookReaderMaxStatusInsetPx,
    )
    val bookReaderPaddingBottom = resolveWebViewPaddingBottomPx(
        navigationBarHeightPx = params.layout.navigationBarHeight,
        showReaderUi = params.showReaderUi,
        bottomBarHeightPx = params.layout.bottomBarHeight,
        basePaddingPx = bookReaderPaddingPx,
    )
    // Raw dp -> CSS px (WebView scales CSS px by devicePixelRatio == density).
    val bookReaderPaddingHorizontal = state.readerSettings.margin
    val bookReaderParagraphSpacingPx = state.readerSettings.paragraphSpacing
    val bookHorizontalSafeInsets = rememberNovelHorizontalSafeInsets()
    val bookCutoutLeftCssPx = bookHorizontalSafeInsets.left.value.roundToInt().coerceAtLeast(0)
    val bookCutoutRightCssPx = bookHorizontalSafeInsets.right.value.roundToInt().coerceAtLeast(0)
    val bookHorizontalCutoutCss = if (bookCutoutLeftCssPx > 0 || bookCutoutRightCssPx > 0) {
        "\n#an-book-content { " +
            "padding-left: ${bookReaderPaddingHorizontal + bookCutoutLeftCssPx}px !important; " +
            "padding-right: ${bookReaderPaddingHorizontal + bookCutoutRightCssPx}px !important; }"
    } else {
        ""
    }
    val bookReaderTextAlignCss = resolveWebViewTextAlignCss(state.readerSettings.textAlign)
    val bookReaderFirstLineIndentCss = resolveWebViewFirstLineIndentCss(
        forceParagraphIndent = state.readerSettings.forceParagraphIndent,
    )
    val bookReaderTextShadowCss = resolveWebReaderTextShadowCss(
        textShadowEnabled = state.readerSettings.textShadow,
        textShadowColor = state.readerSettings.textShadowColor,
        textShadowBlur = state.readerSettings.textShadowBlur,
        textShadowX = state.readerSettings.textShadowX,
        textShadowY = state.readerSettings.textShadowY,
        textColor = params.appearance.textColor,
        backgroundColor = params.appearance.textBackground,
    )
    val useCascadeLayers = remember(context) { resolveUseCascadeLayers(context) }
    val bookReaderSelectedFontFamily = params.appearance.selectedReaderFont.id.takeIf { it.isNotBlank() }
    val bookReaderBaseCss = remember(
        params.appearance.selectedReaderFont,
        bookReaderPaddingTop,
        bookReaderPaddingBottom,
        bookReaderPaddingHorizontal,
        state.readerSettings.fontSize,
        state.readerSettings.lineHeight,
        bookReaderParagraphSpacingPx,
        bookReaderTextAlignCss,
        bookReaderFirstLineIndentCss,
        params.appearance.textColor,
        params.appearance.textBackground,
        params.appearance.appearanceMode,
        params.appearance.activeBackgroundTexture,
        params.appearance.activeOledEdgeGradient,
        params.appearance.isDarkTheme,
        params.appearance.isBackgroundMode,
        params.appearance.backgroundModeWebImageUrl,
        bookReaderSelectedFontFamily,
        bookReaderTextShadowCss,
        state.readerSettings.forceBoldText,
        state.readerSettings.forceItalicText,
        useCascadeLayers,
    ) {
        buildWebReaderCssText(
            fontFaceCss = buildNovelReaderFontFaceCss(params.appearance.selectedReaderFont),
            paddingTop = bookReaderPaddingTop,
            paddingBottom = bookReaderPaddingBottom,
            paddingHorizontal = bookReaderPaddingHorizontal,
            fontSizePx = state.readerSettings.fontSize,
            lineHeightMultiplier = state.readerSettings.lineHeight,
            paragraphSpacingPx = bookReaderParagraphSpacingPx,
            textAlignCss = bookReaderTextAlignCss,
            firstLineIndentCss = bookReaderFirstLineIndentCss,
            textColorHex = colorToCssHex(params.appearance.textColor),
            backgroundHex = colorToCssHex(params.appearance.textBackground),
            appearanceMode = params.appearance.appearanceMode,
            backgroundTexture = params.appearance.activeBackgroundTexture,
            oledEdgeGradient = params.appearance.activeOledEdgeGradient && params.appearance.isDarkTheme,
            backgroundImageUrl = if (params.appearance.isBackgroundMode) {
                params.appearance.backgroundModeWebImageUrl
            } else {
                null
            },
            fontFamilyName = bookReaderSelectedFontFamily,
            customCss = "",
            textShadowCss = bookReaderTextShadowCss,
            forceBoldText = state.readerSettings.forceBoldText,
            forceItalicText = state.readerSettings.forceItalicText,
            useCascadeLayers = useCascadeLayers,
        )
    }
    val bookReaderCss = remember(
        bookReaderBaseCss,
        params.ttsAndProgress.ttsHighlightPalette,
        bookHorizontalCutoutCss,
        useCascadeLayers,
    ) {
        withNovelBookReaderContentOverrides(bookReaderBaseCss, useCascadeLayers = useCascadeLayers) +
            "\n" + params.ttsAndProgress.ttsHighlightPalette.bookEngineOverrideCss() +
            bookHorizontalCutoutCss
    }

    val latestUrlLinkState by rememberUpdatedState(state)
    val latestOnOpenFootnoteDialog by rememberUpdatedState(params.onOpenFootnoteDialog)
    val onReaderUrlClick: (String) -> Unit = remember(context) {
        { rawUrl ->
            val currentState = latestUrlLinkState
            val footnote = resolveNovelFootnoteFromHtml(
                rawUrl = rawUrl,
                rawHtml = currentState.html,
                chapterWebUrl = currentState.chapterWebUrl,
                novelUrl = currentState.novel.url,
            )
            if (footnote != null) {
                latestOnOpenFootnoteDialog(footnote)
            } else {
                val resolvedUrl = resolveNovelReaderLinkUrl(
                    rawUrl = rawUrl,
                    chapterWebUrl = currentState.chapterWebUrl,
                    novelUrl = currentState.novel.url,
                )
                if (!resolvedUrl.isNullOrBlank()) {
                    context.startActivity(
                        WebViewActivity.newIntent(
                            context = context,
                            url = resolvedUrl,
                            sourceId = currentState.novel.source,
                            title = currentState.novel.title,
                        ),
                    )
                }
            }
        }
    }
    val latestOnOpenImageViewer by rememberUpdatedState(params.onOpenImageViewer)
    val latestOnOpenImageActions by rememberUpdatedState(params.onOpenImageActions)
    val onReaderImageClick: (String) -> Unit = remember {
        { url -> latestOnOpenImageViewer(url) }
    }
    val onReaderImageLongClick: (String) -> Unit = remember {
        { url -> latestOnOpenImageActions(url) }
    }

    val latestShortTap by rememberUpdatedState(params.onReaderShortTap)
    val stableReaderShortTapHandler = remember {
        { tapX: Float, tapY: Float, width: Float, height: Float ->
            latestShortTap(tapX, tapY, width, height)
        }
    }
    if (params.isBookMode) {
        NovelBookContentHost(
            state = state,
            spine = params.bookEngineSpine,
            initialLocation = params.bookInitialLocation,
            seekRequest = params.bookSeekRequest,
            window = params.bookWindow,
            textListState = params.textListState,
            handle = params.bookContentHandle,
            loadDocument = actions.loadBookEngineDocument,
            loadSectionHtml = actions.loadBookSectionHtml,
            nativeBookBlocksForSection = actions.nativeBookBlocksForSection,
            onSeekApplied = actions.onBookSeekApplied,
            onLocationChanged = actions.onBookEngineLocationChanged,
            onScroll = { sectionIndex, sectionFraction ->
                actions.onBookModeScroll(sectionIndex, sectionFraction)
            },
            onToggleReaderUi = { actions.onSetShowReaderUi(!params.showReaderUi) },
            onShortTap = stableReaderShortTapHandler,
            onSurfaceChanged = { surface -> params.bookContentHandle.surface = surface },
            readerCss = bookReaderCss,
            customCss = state.readerSettings.customCSS,
            customJs = state.readerSettings.customJS,
            customJsRunNonce = params.customJsRunNonce,
            onCustomJsStatus = params.onCustomJsStatus,
            resolveResource = { requestUrl ->
                resolveReaderBackgroundWebResourceResponse(
                    requestUrl = requestUrl,
                    context = context,
                    selection = params.appearance.backgroundSelection,
                ) ?: resolveReaderFontWebResourceResponse(
                    requestUrl = requestUrl,
                    selectedFont = params.appearance.selectedReaderFont,
                ) ?: resolveDownloadedChapterImageWebResourceResponse(requestUrl)
            },
            textColor = params.appearance.textColor,
            textBackground = params.appearance.textBackground,
            activeBackgroundTexture = params.appearance.activeBackgroundTexture,
            activeOledEdgeGradient = params.appearance.activeOledEdgeGradient,
            isDarkTheme = params.appearance.isDarkTheme,
            isBackgroundMode = params.appearance.isBackgroundMode,
            nativeTextureStrengthPercent = state.readerSettings.nativeTextureStrengthPercent,
            pageEdgeShadow = state.readerSettings.pageEdgeShadow,
            pageEdgeShadowAlpha = state.readerSettings.pageEdgeShadowAlpha,
            backgroundImageModel = params.appearance.backgroundImageModel,
            activePageTransitionStyle = params.layout.activePageTransitionStyle,
            statusBarTopPadding = params.layout.statusBarTopPadding,
            paragraphSpacing = params.appearance.paragraphSpacing,
            textTypeface = params.appearance.composeTypeface,
            chapterTitleTypeface = params.appearance.chapterTitleTypeface,
            ttsHighlightState = params.ttsAndProgress.ttsHighlightState,
            ttsHighlightColor = params.ttsAndProgress.ttsHighlightColor,
            selectionSessionIdProvider = params.nextSelectedTextSelectionSessionId,
            onSelectedTextSelectionChanged = actions.onSelectedTextSelectionChanged,
            onPlainTap = stableReaderShortTapHandler,
            onRetrySection = { sectionIndex ->
                actions.onBookModeRetrySection(sectionIndex)
            },
            contentPaddingTop = params.layout.contentPaddingPx + params.layout.ttsScrollTopPadding,
            contentPaddingBottom = params.layout.contentPaddingPx,
            bookRendererDecision = params.bookRendererDecision,
        )
    } else if (params.layout.usePageReader && params.layout.pageReaderItemsCount == 0) {
        // Clean matching backdrop is already painted by NovelAtmosphereBackground
        // while background pagination finishes on Dispatchers.Default.
        Box(modifier = Modifier.fillMaxSize())
    } else if (params.layout.pageReaderRendererRoute == NovelPageReaderRendererRoute.COMPOSE_PAGER) {
        ComposePagerPageRenderer(
            pagerState = params.position.pagerState,
            contentPages = params.layout.pageReaderContentPages,
            chapterId = state.chapter.id,
            spreadColumns = params.layout.novelSpreadColumns,
            transitionStyle = params.layout.activePageTransitionStyle,
            showBoundaryChapterPages = !params.seamlessChapterTransitionEnabled,
            seamlessBoundaryPages = params.seamlessChapterTransitionEnabled,
            previousChapterPreview = params.layout.previousChapterSeamlessPreview,
            nextChapterPreview = params.layout.nextChapterSeamlessPreview,
            suppressBoundaryChapterNavigation = params.position.suppressBoundaryChapterNavigation,
            readerSettings = state.readerSettings,
            textColor = params.appearance.textColor,
            textBackground = params.appearance.textBackground,
            chapterTitleTextColor = params.appearance.chapterTitleTextColor,
            backgroundTexture = params.appearance.activeBackgroundTexture,
            nativeTextureStrengthPercent = state.readerSettings.nativeTextureStrengthPercent,
            backgroundImageModel = if (params.appearance.isBackgroundMode) {
                params.appearance.backgroundImageModel
            } else {
                null
            },
            activeOledEdgeGradient = params.appearance.activeOledEdgeGradient,
            isDarkTheme = params.appearance.isDarkTheme,
            pageEdgeShadow = state.readerSettings.pageEdgeShadow,
            pageEdgeShadowAlpha = state.readerSettings.pageEdgeShadowAlpha,
            textTypeface = params.appearance.composeTypeface,
            chapterTitleTypeface = params.appearance.chapterTitleTypeface,
            contentPadding = params.layout.spreadContentPadding,
            statusBarTopPadding = params.layout.pageReaderStatusBarTopPadding,
            spreadCutoutLeftDp = with(params.layout.density) { params.layout.spreadCutoutLeftPx.toDp() },
            spreadCutoutRightDp = with(params.layout.density) { params.layout.spreadCutoutRightPx.toDp() },
            ttsHighlightState = params.ttsAndProgress.ttsHighlightState,
            ttsHighlightColor = params.ttsAndProgress.ttsHighlightColor,
            hasPreviousChapter = state.previousChapterId != null,
            previousChapterName = state.previousChapterName,
            hasNextChapter = state.nextChapterId != null,
            nextChapterName = state.nextChapterName,
            previousChapterLabel = stringResource(MR.strings.action_previous_chapter),
            nextChapterLabel = stringResource(MR.strings.action_next_chapter),
            boundaryChapterHint = stringResource(MR.strings.reader_boundary_release_to_open),
            onToggleUi = { actions.onSetShowReaderUi(!params.showReaderUi) },
            onMoveBackward = params.onMoveBackwardWithAnimation,
            onMoveForward = params.onMoveForwardWithAnimation,
            onOpenPreviousChapter = params.onOpenPreviousChapterFromReader,
            onOpenNextChapter = params.onOpenNextChapterFromReader,
            onTextTap = stableReaderShortTapHandler,
            onImageClick = onReaderImageClick,
            onImageLongClick = onReaderImageLongClick,
            onUrlClick = onReaderUrlClick,
            selectionSessionIdProvider = params.nextSelectedTextSelectionSessionId,
            onSelectedTextSelectionChanged = actions.onSelectedTextSelectionChanged,
        )
    } else if (params.layout.pageReaderRendererRoute == NovelPageReaderRendererRoute.PAGE_TURN_RENDERER &&
        params.layout.novelSpreadColumns > 1
    ) {
        // The curl library always folds across its own full measured width, so a
        // single wide PageCurl behind a two-column spread curls the whole spread as
        // one leaf, edge to edge, ignoring the spine. SpreadPageTurnPageRenderer runs
        // two half-width PageCurl surfaces instead, one per column, so the fold
        // anchors at the spine like a real book page.
        SpreadPageTurnPageRenderer(
            chapterId = state.chapter.id,
            layoutGeneration = params.layout.pagedLayoutIdentity.generation,
            contentPages = params.layout.pageReaderContentPages,
            transitionStyle = params.layout.activePageTransitionStyle,
            showBoundaryChapterPages = !params.seamlessChapterTransitionEnabled,
            seamlessBoundaryPages = params.seamlessChapterTransitionEnabled,
            previousChapterPreview = params.layout.previousChapterSeamlessPreview,
            nextChapterPreview = params.layout.nextChapterSeamlessPreview,
            suppressBoundaryChapterNavigation = params.position.suppressBoundaryChapterNavigation,
            syncedContentPageIndex = params.position.syncedPagedReflowTargetPage ?: params.position.pageTurnCurrentPage,
            readerSettings = state.readerSettings,
            textColor = params.appearance.textColor,
            textBackground = params.appearance.textBackground,
            chapterTitleTextColor = params.appearance.chapterTitleTextColor,
            backgroundTexture = params.appearance.activeBackgroundTexture,
            nativeTextureStrengthPercent = state.readerSettings.nativeTextureStrengthPercent,
            backgroundImageModel = if (params.appearance.isBackgroundMode) {
                params.appearance.backgroundImageModel
            } else {
                null
            },
            backgroundModeIdentity = if (params.appearance.isBackgroundMode) {
                params.appearance.backgroundModeIdentity
            } else {
                ""
            },
            isBackgroundMode = params.appearance.isBackgroundMode,
            activeBackgroundTexture = params.appearance.activeBackgroundTexture,
            activeOledEdgeGradient = params.appearance.activeOledEdgeGradient,
            isDarkTheme = params.appearance.isDarkTheme,
            pageEdgeShadow = state.readerSettings.pageEdgeShadow,
            pageEdgeShadowAlpha = state.readerSettings.pageEdgeShadowAlpha,
            textTypeface = params.appearance.composeTypeface,
            chapterTitleTypeface = params.appearance.chapterTitleTypeface,
            contentPadding = params.layout.spreadContentPadding,
            statusBarTopPadding = params.layout.pageReaderStatusBarTopPadding,
            spreadCutoutLeftDp = with(params.layout.density) { params.layout.spreadCutoutLeftPx.toDp() },
            spreadCutoutRightDp = with(params.layout.density) { params.layout.spreadCutoutRightPx.toDp() },
            ttsHighlightState = params.ttsAndProgress.ttsHighlightState,
            ttsHighlightColor = params.ttsAndProgress.ttsHighlightColor,
            hasPreviousChapter = state.previousChapterId != null,
            previousChapterName = state.previousChapterName,
            hasNextChapter = state.nextChapterId != null,
            nextChapterName = state.nextChapterName,
            previousChapterLabel = stringResource(MR.strings.action_previous_chapter),
            nextChapterLabel = stringResource(MR.strings.action_next_chapter),
            boundaryChapterHint = stringResource(MR.strings.reader_boundary_release_to_open),
            onToggleUi = { actions.onSetShowReaderUi(!params.showReaderUi) },
            requestedPage = params.position.pageTurnRequestedPage,
            onRequestedPageConsumed = params.onConsumePageTurnRequestedPage,
            onCurrentPageChange = params.onPageTurnCurrentPageChange,
            onOpenPreviousChapter = params.onOpenPreviousChapterFromReader,
            onOpenNextChapter = params.onOpenNextChapterFromReader,
            chapterNavigationRequest = params.position.pageTurnChapterNavigationRequest,
            onChapterNavigationRequestConsumed = params.onConsumePageTurnChapterNavigationRequest,
            onTextTap = stableReaderShortTapHandler,
            onImageClick = onReaderImageClick,
            onImageLongClick = onReaderImageLongClick,
            onUrlClick = onReaderUrlClick,
            selectionSessionIdProvider = params.nextSelectedTextSelectionSessionId,
            onSelectedTextSelectionChanged = actions.onSelectedTextSelectionChanged,
        )
    } else if (params.layout.pageReaderRendererRoute == NovelPageReaderRendererRoute.PAGE_TURN_RENDERER) {
        PageTurnPageRenderer(
            chapterId = state.chapter.id,
            layoutGeneration = params.layout.pagedLayoutIdentity.generation,
            contentPages = params.layout.pageReaderContentPages,
            spreadColumns = params.layout.novelSpreadColumns,
            transitionStyle = params.layout.activePageTransitionStyle,
            showBoundaryChapterPages = !params.seamlessChapterTransitionEnabled,
            seamlessBoundaryPages = params.seamlessChapterTransitionEnabled,
            previousChapterPreview = params.layout.previousChapterSeamlessPreview,
            nextChapterPreview = params.layout.nextChapterSeamlessPreview,
            suppressBoundaryChapterNavigation = params.position.suppressBoundaryChapterNavigation,
            syncedContentPageIndex = params.position.syncedPagedReflowTargetPage ?: params.position.pageTurnCurrentPage,
            readerSettings = state.readerSettings,
            textColor = params.appearance.textColor,
            textBackground = params.appearance.textBackground,
            chapterTitleTextColor = params.appearance.chapterTitleTextColor,
            backgroundTexture = params.appearance.activeBackgroundTexture,
            nativeTextureStrengthPercent = state.readerSettings.nativeTextureStrengthPercent,
            backgroundImageModel = if (params.appearance.isBackgroundMode) {
                params.appearance.backgroundImageModel
            } else {
                null
            },
            backgroundModeIdentity = if (params.appearance.isBackgroundMode) {
                params.appearance.backgroundModeIdentity
            } else {
                ""
            },
            isBackgroundMode = params.appearance.isBackgroundMode,
            activeBackgroundTexture = params.appearance.activeBackgroundTexture,
            activeOledEdgeGradient = params.appearance.activeOledEdgeGradient,
            isDarkTheme = params.appearance.isDarkTheme,
            pageEdgeShadow = state.readerSettings.pageEdgeShadow,
            pageEdgeShadowAlpha = state.readerSettings.pageEdgeShadowAlpha,
            textTypeface = params.appearance.composeTypeface,
            chapterTitleTypeface = params.appearance.chapterTitleTypeface,
            contentPadding = params.layout.spreadContentPadding,
            statusBarTopPadding = params.layout.pageReaderStatusBarTopPadding,
            spreadCutoutLeftDp = with(params.layout.density) { params.layout.spreadCutoutLeftPx.toDp() },
            spreadCutoutRightDp = with(params.layout.density) { params.layout.spreadCutoutRightPx.toDp() },
            ttsHighlightState = params.ttsAndProgress.ttsHighlightState,
            ttsHighlightColor = params.ttsAndProgress.ttsHighlightColor,
            hasPreviousChapter = state.previousChapterId != null,
            previousChapterName = state.previousChapterName,
            hasNextChapter = state.nextChapterId != null,
            nextChapterName = state.nextChapterName,
            previousChapterLabel = stringResource(MR.strings.action_previous_chapter),
            nextChapterLabel = stringResource(MR.strings.action_next_chapter),
            boundaryChapterHint = stringResource(MR.strings.reader_boundary_release_to_open),
            onToggleUi = { actions.onSetShowReaderUi(!params.showReaderUi) },
            requestedPage = params.position.pageTurnRequestedPage,
            onRequestedPageConsumed = params.onConsumePageTurnRequestedPage,
            onCurrentPageChange = params.onPageTurnCurrentPageChange,
            onMoveBackward = params.onMoveBackward,
            onMoveForward = params.onMoveForward,
            onOpenPreviousChapter = params.onOpenPreviousChapterFromReader,
            onOpenNextChapter = params.onOpenNextChapterFromReader,
            chapterNavigationRequest = params.position.pageTurnChapterNavigationRequest,
            onChapterNavigationRequestConsumed = params.onConsumePageTurnChapterNavigationRequest,
            onTextTap = stableReaderShortTapHandler,
            onImageClick = onReaderImageClick,
            onImageLongClick = onReaderImageLongClick,
            onUrlClick = onReaderUrlClick,
            selectionSessionIdProvider = params.nextSelectedTextSelectionSessionId,
            onSelectedTextSelectionChanged = actions.onSelectedTextSelectionChanged,
        )
    } else {
        NovelNativeScrollReaderContent(
            state = state,
            usePageReader = params.layout.usePageReader,
            showReaderUi = params.showReaderUi,
            showWebView = params.showWebView,
            useRichNativeScroll = params.layout.useRichNativeScroll,
            scrollContentBlocks = params.layout.scrollContentBlocks,
            richScrollBlocks = params.layout.richScrollBlocks,
            textListState = params.textListState,
            bookContentHandle = params.bookContentHandle,
            readingProgressPercent = params.ttsAndProgress.readingProgressPercent,
            viewportWidthPx = params.layout.effectivePageViewportSize.width,
            contentPaddingPx = params.layout.contentPaddingPx,
            statusBarTopPadding = params.layout.statusBarTopPadding,
            ttsScrollTopPadding = params.layout.ttsScrollTopPadding,
            scrollCutoutLeftDp = params.layout.scrollCutoutLeftDp,
            scrollCutoutRightDp = params.layout.scrollCutoutRightDp,
            paragraphSpacing = params.appearance.paragraphSpacing,
            textColor = params.appearance.textColor,
            textBackground = params.appearance.textBackground,
            composeTypeface = params.appearance.composeTypeface,
            chapterTitleTypeface = params.appearance.chapterTitleTypeface,
            ttsHighlightState = params.ttsAndProgress.ttsHighlightState,
            ttsHighlightColor = params.ttsAndProgress.ttsHighlightColor,
            nextSelectedTextSelectionSessionId = params.nextSelectedTextSelectionSessionId,
            onSelectedTextSelectionChanged = actions.onSelectedTextSelectionChanged,
            openPreviousChapterFromReader = params.onOpenPreviousChapterFromReader,
            openNextChapterFromReader = params.onOpenNextChapterFromReader,
            onReaderShortTap = stableReaderShortTapHandler,
            onUrlClick = onReaderUrlClick,
            onImageClick = onReaderImageClick,
            onImageLongClick = onReaderImageLongClick,
        )
    }
}

private class NovelWebViewReaderParams(
    val state: NovelReaderScreenModel.State.Success,
    val showReaderUi: Boolean,
    val appearance: NovelReaderAppearanceState,
    val layout: NovelReaderLayoutState,
    val shouldHideWebViewUntilReveal: Boolean,
    val initialWebRestoreProgressPercent: Int,
    val chapterHighlightList: List<NovelHighlight>,
    val nextSelectedTextSelectionSessionId: () -> Long,
    val onSelectedTextSelectionChanged: (NovelSelectedTextSelection?) -> Unit,
    val onHighlightClicked: (Long) -> Unit,
    val customJsRunNonce: Int,
    val onCustomJsStatus: (Boolean, String?) -> Unit,
    val getWebViewInstance: () -> WebView?,
    val setWebViewInstance: (WebView?) -> Unit,
    val getWebProgressPercent: () -> Int,
    val setWebProgressPercent: (Int) -> Unit,
    val setWebAutoScrollNearEnd: (Boolean) -> Unit,
    val webViewPageReadyForAutoScroll: Boolean,
    val setWebViewPageReadyForAutoScroll: (Boolean) -> Unit,
    val shouldRestoreWebScrollRef: BooleanArray,
    val scrollTargetPercentAfterReload: IntArray,
    val lastWebScrollFraction: FloatArray,
    val anchoredWebViewWidthPx: IntArray,
    val appliedWebCssFingerprintRef: Array<String?>,
    val appliedSeamlessSwitchToken: LongArray,
    val getLatestShowReaderUi: () -> Boolean,
    val getLatestCustomTapZonesEnabled: () -> Boolean,
    val getLatestTapZoneActions: () -> List<NovelReaderTapZoneAction>,
    val getLatestTapToScrollEnabled: () -> Boolean,
    val minVerticalChapterSwipeDistancePx: Float,
    val verticalChapterSwipeHorizontalTolerancePx: Float,
    val minVerticalChapterSwipeHoldDurationMillis: Long,
    val coroutineScope: CoroutineScope,
    val onSetShowReaderUi: (Boolean) -> Unit,
    val onMoveBackward: suspend () -> Unit,
    val onMoveForward: suspend () -> Unit,
    val onOpenPreviousChapterFromReader: () -> Unit,
    val onOpenNextChapterFromReader: () -> Unit,
    val reportReadingProgress: (Int, Int, Long?) -> Unit,
)

/**
 * Isolated chapter WebView renderer extracted from [NovelReaderContentHost] so the root Box
 * lambda stays well below Dalvik's 255-register boundary.
 */
@Composable
private fun NovelWebViewReaderContent(params: NovelWebViewReaderParams) {
    val state = params.state
    val appearanceMode = params.appearance.appearanceMode
    val backgroundColor = resolveReaderWebViewBackgroundColor(
        isBackgroundMode = params.appearance.isBackgroundMode,
        backgroundColor = params.appearance.textBackground,
    )
    val baseUrl = remember(state.chapterWebUrl) {
        state.chapterWebUrl
    }

    DisposableEffect(state.chapter.id) {
        onDispose {
            val webView = params.getWebViewInstance()
            val resolvedProgress = webView?.resolveCurrentWebViewProgressPercent()
            val finalProgress = resolveFinalWebViewProgressPercent(
                resolvedPercent = resolvedProgress,
                cachedPercent = params.getWebProgressPercent(),
            )
            params.reportReadingProgress(
                finalProgress,
                100,
                encodeWebScrollProgressPercent(finalProgress),
            )
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            val webView = params.getWebViewInstance()
            webView?.apply {
                setOnTouchListener(null)
                setOnScrollChangeListener(null)
                webViewClient = object : WebViewClient() {}
                stopLoading()
                destroy()
            }
            params.setWebViewInstance(null)
        }
    }

    val webReaderPaddingPx = with(params.layout.density) { 4.dp.roundToPx() }
    val maxWebViewStatusInsetPx = with(params.layout.density) { 16.dp.roundToPx() }
    val paddingTop = resolveWebViewPaddingTopPx(
        statusBarHeightPx = params.layout.statusBarHeight,
        showReaderUi = params.showReaderUi,
        appBarHeightPx = params.layout.appBarHeight,
        basePaddingPx = webReaderPaddingPx,
        maxStatusBarInsetPx = maxWebViewStatusInsetPx,
    )
    val paddingBottom = resolveWebViewPaddingBottomPx(
        navigationBarHeightPx = params.layout.navigationBarHeight,
        showReaderUi = params.showReaderUi,
        bottomBarHeightPx = params.layout.bottomBarHeight,
        basePaddingPx = webReaderPaddingPx,
    )
    // Canonical CSS unit for the chapter WebView is the density-independent px
    // (CSS px == dp under the WebView viewport), the same unit fontSize is passed
    // in on every path. Passing density-multiplied physical px here made the
    // horizontal margin ~density-times too wide and, for paragraph spacing,
    // visibly jump when onPageFinished re-applied the raw-dp value.
    val paddingHorizontal = state.readerSettings.margin
    val cssTextAlign = resolveWebViewTextAlignCss(state.readerSettings.textAlign)
    val cssFirstLineIndent = resolveWebViewFirstLineIndentCss(
        forceParagraphIndent = state.readerSettings.forceParagraphIndent,
    )
    val selectedFontFamily = params.appearance.selectedReaderFont.id.takeIf { it.isNotBlank() }
    val fontFaceCss = buildNovelReaderFontFaceCss(params.appearance.selectedReaderFont)
    val currentTextColorCss = colorToCssHex(params.appearance.textColor)
    val currentBackgroundCss = colorToCssHex(params.appearance.textBackground)
    val currentCustomCss = state.readerSettings.customCSS
    val currentCustomJs = state.readerSettings.customJS
    val currentTextShadowCss = resolveWebReaderTextShadowCss(
        textShadowEnabled = state.readerSettings.textShadow,
        textShadowColor = state.readerSettings.textShadowColor,
        textShadowBlur = state.readerSettings.textShadowBlur,
        textShadowX = state.readerSettings.textShadowX,
        textShadowY = state.readerSettings.textShadowY,
        textColor = params.appearance.textColor,
        backgroundColor = params.appearance.textBackground,
    )
    val context = LocalContext.current
    val useCascadeLayers = remember(context) { resolveUseCascadeLayers(context) }
    val paragraphSpacingCssUnits = state.readerSettings.paragraphSpacing
    val styleFingerprint = remember(
        state.chapter.id,
        paddingTop,
        paddingBottom,
        paddingHorizontal,
        state.readerSettings.fontSize,
        state.readerSettings.lineHeight,
        paragraphSpacingCssUnits,
        cssTextAlign,
        cssFirstLineIndent,
        currentTextColorCss,
        currentBackgroundCss,
        params.appearance.appearanceMode,
        params.appearance.activeBackgroundTexture,
        params.appearance.activeOledEdgeGradient,
        params.appearance.isDarkTheme,
        params.appearance.isBackgroundMode,
        params.appearance.backgroundModeIdentity,
        selectedFontFamily,
        currentCustomCss,
        currentTextShadowCss,
        state.readerSettings.forceBoldText,
        state.readerSettings.forceItalicText,
        state.readerSettings.bionicReading,
    ) {
        buildWebReaderCssFingerprint(
            chapterId = state.chapter.id,
            paddingTop = paddingTop,
            paddingBottom = paddingBottom,
            paddingHorizontal = paddingHorizontal,
            fontSizePx = state.readerSettings.fontSize,
            lineHeightMultiplier = state.readerSettings.lineHeight,
            paragraphSpacingPx = paragraphSpacingCssUnits,
            textAlignCss = cssTextAlign,
            firstLineIndentCss = cssFirstLineIndent,
            textColorHex = currentTextColorCss,
            backgroundHex = currentBackgroundCss,
            appearanceMode = params.appearance.appearanceMode,
            backgroundTexture = params.appearance.activeBackgroundTexture,
            oledEdgeGradient = params.appearance.activeOledEdgeGradient && params.appearance.isDarkTheme,
            backgroundImageIdentity = if (params.appearance.isBackgroundMode) {
                params.appearance.backgroundModeIdentity
            } else {
                null
            },
            fontFamilyName = selectedFontFamily,
            customCss = currentCustomCss,
            textShadowCss = currentTextShadowCss,
            forceBoldText = state.readerSettings.forceBoldText,
            forceItalicText = state.readerSettings.forceItalicText,
            bionicReadingEnabled = state.readerSettings.bionicReading,
        )
    }
    val webClientConfig = WebReaderClientConfig(
        chapterId = state.chapter.id,
        shouldEarlyRevealWebView = shouldUseEarlyWebViewReveal(state.html),
        shouldHideWebViewUntilReveal = params.shouldHideWebViewUntilReveal,
        backgroundSelection = params.appearance.backgroundSelection,
        selectedReaderFont = params.appearance.selectedReaderFont,
        fontFaceCss = fontFaceCss,
        paddingTop = paddingTop,
        paddingBottom = paddingBottom,
        paddingHorizontal = paddingHorizontal,
        fontSize = state.readerSettings.fontSize,
        lineHeight = state.readerSettings.lineHeight,
        paragraphSpacing = paragraphSpacingCssUnits,
        cssTextAlign = cssTextAlign,
        cssFirstLineIndent = cssFirstLineIndent,
        textColorCss = currentTextColorCss,
        backgroundColorCss = currentBackgroundCss,
        appearanceMode = params.appearance.appearanceMode,
        activeBackgroundTexture = params.appearance.activeBackgroundTexture,
        oledEdgeGradient = params.appearance.activeOledEdgeGradient && params.appearance.isDarkTheme,
        backgroundImageUrl = if (params.appearance.isBackgroundMode) {
            params.appearance.backgroundModeWebImageUrl
        } else {
            null
        },
        selectedFontFamily = selectedFontFamily,
        customCss = currentCustomCss,
        customJs = currentCustomJs,
        textShadowCss = currentTextShadowCss,
        forceBoldText = state.readerSettings.forceBoldText,
        forceItalicText = state.readerSettings.forceItalicText,
        bionicReading = state.readerSettings.bionicReading,
        styleFingerprint = styleFingerprint,
        restoreProgressPercent = params.initialWebRestoreProgressPercent,
        chapterHighlights = params.chapterHighlightList,
        isDarkTheme = params.appearance.isDarkTheme,
        useCascadeLayers = useCascadeLayers,
    )
    val clientConfigRef = remember { AtomicReference(webClientConfig) }
    SideEffect {
        clientConfigRef.set(webClientConfig)
    }
    val latestNextSelectionSessionId by rememberUpdatedState(params.nextSelectedTextSelectionSessionId)
    val latestOnSelectedTextSelectionChanged by rememberUpdatedState(params.onSelectedTextSelectionChanged)
    val latestOnHighlightClicked by rememberUpdatedState(params.onHighlightClicked)
    val latestOnCustomJsStatus by rememberUpdatedState(params.onCustomJsStatus)
    val latestSwipeGesturesEnabled by rememberUpdatedState(state.readerSettings.swipeGestures)
    val latestSwipeToNextChapter by rememberUpdatedState(state.readerSettings.swipeToNextChapter)
    val latestSwipeToPrevChapter by rememberUpdatedState(state.readerSettings.swipeToPrevChapter)
    val latestHasPreviousChapter by rememberUpdatedState(state.previousChapterId != null)
    val latestHasNextChapter by rememberUpdatedState(state.nextChapterId != null)
    val latestMinWebSwipeDistancePx by rememberUpdatedState(params.minVerticalChapterSwipeDistancePx)
    val latestWebSwipeHorizontalTolerancePx by rememberUpdatedState(
        params.verticalChapterSwipeHorizontalTolerancePx,
    )
    val latestMinWebSwipeHoldDurationMillis by rememberUpdatedState(
        params.minVerticalChapterSwipeHoldDurationMillis,
    )
    val latestOnSetShowReaderUi by rememberUpdatedState(params.onSetShowReaderUi)
    val latestMoveBackward by rememberUpdatedState(params.onMoveBackward)
    val latestMoveForward by rememberUpdatedState(params.onMoveForward)
    val latestOpenPreviousChapter by rememberUpdatedState(params.onOpenPreviousChapterFromReader)
    val latestOpenNextChapter by rememberUpdatedState(params.onOpenNextChapterFromReader)
    val latestReportWebReadingProgress by rememberUpdatedState(params.reportReadingProgress)
    val latestWebViewPageReady by rememberUpdatedState(params.webViewPageReadyForAutoScroll)
    val latestWebScrollProgressHandler by rememberUpdatedState<
        (
            WebView,
            Int,
        ) -> Unit,
        > { webView, scrollY ->
        if (!shouldTrackWebViewProgress(params.shouldRestoreWebScrollRef[0])) {
            return@rememberUpdatedState
        }
        val totalScrollable = resolveWebViewTotalScrollablePx(
            contentHeightPx = webView.resolveWebViewContentHeightPx(),
            viewHeightPx = webView.height,
        )
        if (params.anchoredWebViewWidthPx[0] <= 0 && webView.width > 0) {
            params.anchoredWebViewWidthPx[0] = webView.width
        }
        if (webView.width == params.anchoredWebViewWidthPx[0] && totalScrollable > 0) {
            params.lastWebScrollFraction[0] =
                (scrollY.toFloat() / totalScrollable.toFloat()).coerceIn(0f, 1f)
        }
        params.setWebAutoScrollNearEnd(
            resolveWebViewAutoScrollNearEnd(
                totalScrollablePx = totalScrollable,
                scrollYPx = scrollY,
                endOffsetPx = state.readerSettings.autoScrollOffset,
            ),
        )
        val newPercent = webView.resolveCurrentWebViewProgressPercent(scrollYOverride = scrollY)
        if (
            shouldDispatchWebProgressUpdate(
                params.shouldRestoreWebScrollRef[0],
                newPercent,
                params.getWebProgressPercent(),
            )
        ) {
            params.setWebProgressPercent(newPercent)
            latestReportWebReadingProgress(
                newPercent,
                100,
                encodeWebScrollProgressPercent(newPercent),
            )
        }
    }

    val webReaderDocumentTag: Any = listOf(state.chapter.id, state.html, currentCustomJs, params.customJsRunNonce)
    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { factoryContext ->
            val initialFactoryWebViewHtml = buildInitialWebReaderHtml(
                rawHtml = state.html,
                readerCss = buildWebReaderCssText(
                    fontFaceCss = fontFaceCss,
                    paddingTop = paddingTop,
                    paddingBottom = paddingBottom,
                    paddingHorizontal = paddingHorizontal,
                    fontSizePx = state.readerSettings.fontSize,
                    lineHeightMultiplier = state.readerSettings.lineHeight,
                    paragraphSpacingPx = paragraphSpacingCssUnits,
                    textAlignCss = cssTextAlign,
                    firstLineIndentCss = cssFirstLineIndent,
                    textColorHex = currentTextColorCss,
                    backgroundHex = currentBackgroundCss,
                    appearanceMode = appearanceMode,
                    backgroundTexture = params.appearance.activeBackgroundTexture,
                    oledEdgeGradient = params.appearance.activeOledEdgeGradient && params.appearance.isDarkTheme,
                    backgroundImageUrl = if (params.appearance.isBackgroundMode) {
                        params.appearance.backgroundModeWebImageUrl
                    } else {
                        null
                    },
                    fontFamilyName = selectedFontFamily,
                    customCss = "",
                    textShadowCss = currentTextShadowCss,
                    forceBoldText = state.readerSettings.forceBoldText,
                    forceItalicText = state.readerSettings.forceItalicText,
                    useCascadeLayers = useCascadeLayers,
                ),
                hideUntilReveal = params.shouldHideWebViewUntilReveal,
                customCss = currentCustomCss,
                isDarkTheme = params.appearance.isDarkTheme,
                mode = "chapter",
                useCascadeLayers = useCascadeLayers,
                sanitizePluginJs = !state.enableJs,
            )
            val singleWebViewClient = object : WebViewClient() {
                private var hasEarlyRevealedPage = false

                override fun onPageStarted(
                    view: WebView?,
                    url: String?,
                    favicon: android.graphics.Bitmap?,
                ) {
                    super.onPageStarted(view, url, favicon)
                    hasEarlyRevealedPage = false
                }

                override fun onPageCommitVisible(view: WebView?, url: String?) {
                    super.onPageCommitVisible(view, url)
                    val config = clientConfigRef.get()
                    if (!config.shouldEarlyRevealWebView || hasEarlyRevealedPage) return
                    hasEarlyRevealedPage = true
                    view?.revealReaderDocumentAndWebView(config.shouldHideWebViewUntilReveal)
                }

                override fun shouldInterceptRequest(
                    view: WebView?,
                    request: WebResourceRequest?,
                ): WebResourceResponse? {
                    val config = clientConfigRef.get()
                    val requestUrl = request?.url?.toString().orEmpty()
                    resolveReaderBackgroundWebResourceResponse(
                        requestUrl = requestUrl,
                        context = factoryContext,
                        selection = config.backgroundSelection,
                    )?.let { response ->
                        return response
                    }
                    resolveReaderFontWebResourceResponse(
                        requestUrl = requestUrl,
                        selectedFont = config.selectedReaderFont,
                    )?.let { response ->
                        return response
                    }
                    resolveDownloadedChapterImageWebResourceResponse(requestUrl)?.let { response ->
                        return response
                    }
                    if (!NovelPluginImage.isSupported(requestUrl)) {
                        return super.shouldInterceptRequest(view, request)
                    }

                    val image = NovelPluginImageResolver.resolveBlocking(requestUrl)
                        ?: return super.shouldInterceptRequest(view, request)
                    return WebResourceResponse(
                        image.mimeType,
                        null,
                        ByteArrayInputStream(image.bytes),
                    )
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    val config = clientConfigRef.get()
                    params.setWebViewPageReadyForAutoScroll(true)
                    // Order: (1) system CSS + single-pass plugin inline sanitization ->
                    //        (2) #tadami-custom-css ->
                    //        (3) Custom JS (on clean DOM before text splitting) ->
                    //        (4) Bionic Reading ->
                    //        (5) Highlights ->
                    //        (6) scroll restore & reveal.
                    view?.applyReaderCss(
                        fontFaceCss = config.fontFaceCss,
                        paddingTop = config.paddingTop,
                        paddingBottom = config.paddingBottom,
                        paddingHorizontal = config.paddingHorizontal,
                        fontSizePx = config.fontSize,
                        lineHeightMultiplier = config.lineHeight,
                        paragraphSpacingPx = config.paragraphSpacing,
                        textAlignCss = config.cssTextAlign,
                        firstLineIndentCss = config.cssFirstLineIndent,
                        textColorHex = config.textColorCss,
                        backgroundHex = config.backgroundColorCss,
                        appearanceMode = config.appearanceMode,
                        backgroundTexture = config.activeBackgroundTexture,
                        oledEdgeGradient = config.oledEdgeGradient,
                        backgroundImageUrl = config.backgroundImageUrl,
                        fontFamilyName = config.selectedFontFamily,
                        customCss = config.customCss,
                        textShadowCss = config.textShadowCss,
                        forceBoldText = config.forceBoldText,
                        forceItalicText = config.forceItalicText,
                        bionicReadingEnabled = config.bionicReading,
                        isDarkTheme = config.isDarkTheme,
                        mode = "chapter",
                        useCascadeLayers = config.useCascadeLayers,
                        runBionicReading = false,
                    )
                    params.appliedWebCssFingerprintRef[0] = config.styleFingerprint

                    if (config.customJs.isNotBlank()) {
                        view?.evaluateJavascript(
                            buildCustomJsRunnerScript(
                                customJs = config.customJs,
                                mode = "chapter",
                                bridgeName = WEB_READER_SELECTION_BRIDGE_NAME,
                                sectionIndex = -1,
                                chapterId = config.chapterId,
                            ),
                            null,
                        )
                    } else {
                        latestOnCustomJsStatus(true, null)
                    }

                    val bionicJs = buildWebReaderBionicJavascript(config.bionicReading)
                    view?.evaluateJavascript(
                        if (bionicJs.isBlank()) buildWebReaderBionicResetJavascript() else bionicJs,
                        null,
                    )

                    view?.applyNovelHighlightsToPage(config.chapterHighlights)

                    val targetRestorePercent = when {
                        params.scrollTargetPercentAfterReload[0] >= 0 -> {
                            // Restore to the live scroll percent that was current before
                            // WebView reload when only settings/content of the same chapter
                            // changed. Uses restoreWebViewScroll so it waits for Blink layout
                            // (up to 14 attempts), reveals only after positioning, and reports
                            // progress — avoiding the 0-clamp, flashing and desync bugs.
                            val target = params.scrollTargetPercentAfterReload[0]
                            params.scrollTargetPercentAfterReload[0] = -1
                            target
                        }
                        params.shouldRestoreWebScrollRef[0] -> config.restoreProgressPercent
                        else -> null
                    }

                    if (targetRestorePercent != null) {
                        view?.restoreWebViewScroll(
                            progressPercent = targetRestorePercent,
                            onComplete = { restored ->
                                params.shouldRestoreWebScrollRef[0] = resolveWebViewRestoreGate(restored)
                                if (restored) {
                                    if (view != null) {
                                        params.anchoredWebViewWidthPx[0] = view.width
                                        val total = resolveWebViewTotalScrollablePx(
                                            contentHeightPx = view.resolveWebViewContentHeightPx(),
                                            viewHeightPx = view.height,
                                        )
                                        params.lastWebScrollFraction[0] = if (total > 0) {
                                            (view.scrollY.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                                        } else {
                                            0f
                                        }
                                    }
                                    val settledProgress = view.resolveCurrentWebViewProgressPercent()
                                    if (shouldDispatchWebProgressUpdate(
                                            false,
                                            settledProgress,
                                            params.getWebProgressPercent(),
                                        )
                                    ) {
                                        params.setWebProgressPercent(settledProgress)
                                        params.setWebAutoScrollNearEnd(settledProgress >= 100)
                                        latestReportWebReadingProgress(
                                            settledProgress,
                                            100,
                                            encodeWebScrollProgressPercent(settledProgress),
                                        )
                                    }
                                }
                                view.revealReaderDocumentAndWebView(config.shouldHideWebViewUntilReveal)
                            },
                        )
                    } else {
                        if (view != null) {
                            params.anchoredWebViewWidthPx[0] = view.width
                            val total = resolveWebViewTotalScrollablePx(
                                contentHeightPx = view.resolveWebViewContentHeightPx(),
                                viewHeightPx = view.height,
                            )
                            params.lastWebScrollFraction[0] = if (total > 0) {
                                (view.scrollY.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                            } else {
                                0f
                            }
                        }
                        val settledProgress = view?.resolveCurrentWebViewProgressPercent()
                            ?: params.getWebProgressPercent()
                        if (shouldDispatchWebProgressUpdate(
                                false,
                                settledProgress,
                                params.getWebProgressPercent(),
                            )
                        ) {
                            params.setWebProgressPercent(settledProgress)
                            params.setWebAutoScrollNearEnd(settledProgress >= 100)
                            latestReportWebReadingProgress(
                                settledProgress,
                                100,
                                encodeWebScrollProgressPercent(settledProgress),
                            )
                        }
                        view?.revealReaderDocumentAndWebView(config.shouldHideWebViewUntilReveal)
                    }
                }
            }

            createNovelReaderWebView(factoryContext).apply {
                params.setWebViewInstance(this)
                setBackgroundColor(backgroundColor)
                alpha = if (params.shouldHideWebViewUntilReveal) 0f else 1f
                // Chapter WebView always enables JS so reader bridge (CSS, reveal, highlights,
                // Custom JS) works reliably; when plugin enableJs == false, plugin scripts/handlers
                // are stripped by sanitizePluginHtmlForDisabledJs before loading.
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = false
                webChromeClient = object : android.webkit.WebChromeClient() {
                    override fun onConsoleMessage(consoleMessage: android.webkit.ConsoleMessage?): Boolean {
                        val message = consoleMessage?.message() ?: return false
                        android.util.Log.i("NovelChapterWebView", message)
                        return true
                    }
                }
                registerWebReaderSelectionBridge(
                    selectionSessionIdProvider = { latestNextSelectionSessionId() },
                    onSelectedTextSelectionChanged = { selection ->
                        latestOnSelectedTextSelectionChanged(selection)
                    },
                    onHighlightClicked = { highlightId ->
                        latestOnHighlightClicked(highlightId)
                    },
                    onCustomJsStatus = { ok, errorMessage ->
                        latestOnCustomJsStatus(ok, errorMessage)
                    },
                )

                var touchStartX = 0f
                var touchStartY = 0f
                var touchStartEventTime = 0L
                var wasNearChapterEndAtDown = false
                var wasNearChapterStartAtDown = false
                var horizontalSwipeHandled = false
                val gestureDetector = GestureDetector(
                    factoryContext,
                    object : GestureDetector.SimpleOnGestureListener() {
                        override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
                            // Let the WebView open links itself: a tap on an anchor must
                            // not also run the configured tap zone action.
                            val hitResultType = hitTestResult?.type
                            if (
                                hitResultType == WebView.HitTestResult.SRC_ANCHOR_TYPE ||
                                hitResultType == WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE
                            ) {
                                return false
                            }
                            val viewWidth = width.takeIf { it > 0 } ?: return false
                            val viewHeight = height.takeIf { it > 0 } ?: return false
                            return when (
                                resolveConfiguredNovelReaderTapAction(
                                    tapX = e.x,
                                    tapY = e.y,
                                    width = viewWidth.toFloat(),
                                    height = viewHeight.toFloat(),
                                    customTapZonesEnabled = params.getLatestCustomTapZonesEnabled(),
                                    tapZoneActions = params.getLatestTapZoneActions(),
                                    tapToScrollEnabled = params.getLatestTapToScrollEnabled(),
                                )
                            ) {
                                NovelReaderTapZoneAction.TOGGLE_UI -> {
                                    latestOnSetShowReaderUi(!params.getLatestShowReaderUi())
                                    true
                                }
                                NovelReaderTapZoneAction.BACKWARD -> {
                                    params.coroutineScope.launch { latestMoveBackward() }
                                    true
                                }
                                NovelReaderTapZoneAction.FORWARD -> {
                                    params.coroutineScope.launch { latestMoveForward() }
                                    true
                                }
                                NovelReaderTapZoneAction.NEXT_CHAPTER -> {
                                    latestOpenNextChapter()
                                    true
                                }
                                NovelReaderTapZoneAction.PREV_CHAPTER -> {
                                    latestOpenPreviousChapter()
                                    true
                                }
                                NovelReaderTapZoneAction.NONE -> true
                            }
                        }
                    },
                )
                setOnTouchListener { _, event ->
                    when (event.actionMasked) {
                        MotionEvent.ACTION_DOWN -> {
                            touchStartX = event.x
                            touchStartY = event.y
                            touchStartEventTime = event.eventTime
                            wasNearChapterEndAtDown = !canScrollVertically(1)
                            wasNearChapterStartAtDown = !canScrollVertically(-1)
                            horizontalSwipeHandled = false
                        }
                        MotionEvent.ACTION_UP -> {
                            if (!params.getLatestShowReaderUi() && !horizontalSwipeHandled) {
                                when (
                                    resolveHorizontalChapterSwipeAction(
                                        swipeGesturesEnabled = latestSwipeGesturesEnabled,
                                        deltaX = event.x - touchStartX,
                                        deltaY = event.y - touchStartY,
                                        thresholdPx = 160f,
                                        hasPreviousChapter = latestHasPreviousChapter,
                                        hasNextChapter = latestHasNextChapter,
                                    )
                                ) {
                                    HorizontalChapterSwipeAction.PREVIOUS -> {
                                        horizontalSwipeHandled = true
                                        latestOpenPreviousChapter()
                                    }
                                    HorizontalChapterSwipeAction.NEXT -> {
                                        horizontalSwipeHandled = true
                                        latestOpenNextChapter()
                                    }
                                    HorizontalChapterSwipeAction.NONE -> Unit
                                }
                            }
                            if (!params.getLatestShowReaderUi() && !horizontalSwipeHandled) {
                                val deltaX = event.x - touchStartX
                                val deltaY = event.y - touchStartY
                                val gestureDurationMillis = (event.eventTime - touchStartEventTime)
                                    .coerceAtLeast(0L)
                                val isNearChapterEnd =
                                    wasNearChapterEndAtDown && !canScrollVertically(1)
                                val isNearChapterStart =
                                    wasNearChapterStartAtDown && !canScrollVertically(-1)

                                when (
                                    resolveWebViewVerticalChapterSwipeAction(
                                        swipeToNextChapter = latestSwipeToNextChapter,
                                        swipeToPrevChapter = latestSwipeToPrevChapter,
                                        deltaX = deltaX,
                                        deltaY = deltaY,
                                        minSwipeDistancePx = latestMinWebSwipeDistancePx,
                                        horizontalTolerancePx = latestWebSwipeHorizontalTolerancePx,
                                        gestureDurationMillis = gestureDurationMillis,
                                        minHoldDurationMillis = latestMinWebSwipeHoldDurationMillis,
                                        wasNearChapterEndAtDown = wasNearChapterEndAtDown,
                                        wasNearChapterStartAtDown = wasNearChapterStartAtDown,
                                        isNearChapterEnd = isNearChapterEnd,
                                        isNearChapterStart = isNearChapterStart,
                                    )
                                ) {
                                    VerticalChapterSwipeAction.NEXT -> {
                                        latestOpenNextChapter()
                                    }
                                    VerticalChapterSwipeAction.PREVIOUS -> {
                                        latestOpenPreviousChapter()
                                    }
                                    VerticalChapterSwipeAction.NONE -> Unit
                                }
                            }
                        }
                    }
                    if (!horizontalSwipeHandled) {
                        gestureDetector.onTouchEvent(event)
                    }
                    false
                }

                webViewClient = singleWebViewClient
                setOnScrollChangeListener { view, _, scrollY, _, _ ->
                    val webView = view as? WebView ?: return@setOnScrollChangeListener
                    latestWebScrollProgressHandler(webView, scrollY)
                }
                addOnLayoutChangeListener { view, left, _, right, _, oldLeft, _, oldRight, _ ->
                    val webView = view as? WebView ?: return@addOnLayoutChangeListener
                    val oldWidth = oldRight - oldLeft
                    val newWidth = right - left
                    if (
                        oldWidth <= 0 ||
                        newWidth <= 0 ||
                        newWidth == oldWidth ||
                        !latestWebViewPageReady ||
                        params.shouldRestoreWebScrollRef[0]
                    ) {
                        return@addOnLayoutChangeListener
                    }
                    val preservedFraction = params.lastWebScrollFraction[0]
                    if (preservedFraction < 0f) {
                        params.anchoredWebViewWidthPx[0] = newWidth
                        return@addOnLayoutChangeListener
                    }
                    // Wait two message-queue turns so Blink finishes re-layout for the rotated width
                    // before reading contentHeight and applying the fractional scroll offset.
                    webView.post {
                        webView.post {
                            val targetTotal = resolveWebViewTotalScrollablePx(
                                contentHeightPx = webView.resolveWebViewContentHeightPx(),
                                viewHeightPx = webView.height,
                            )
                            if (targetTotal > 0) {
                                val targetY = (preservedFraction * targetTotal.toFloat())
                                    .roundToInt()
                                    .coerceIn(0, targetTotal)
                                webView.scrollTo(0, targetY)
                                val updatedPercent = webView.resolveCurrentWebViewProgressPercent(
                                    scrollYOverride = targetY,
                                )
                                params.setWebProgressPercent(updatedPercent)
                            }
                            params.anchoredWebViewWidthPx[0] = newWidth
                        }
                    }
                }
                cancelReaderScrollRestore()
                loadDataWithBaseURL(baseUrl, initialFactoryWebViewHtml, "text/html", "utf-8", null)
                tag = webReaderDocumentTag
            }
        },
        update = { webView ->
            params.setWebViewInstance(webView)
            clientConfigRef.set(webClientConfig)
            if (webView is NovelReaderWebView) {
                webView.isDictionaryEnabled = state.novelDictionaryEnabled
                webView.isTranslationEnabled = state.readerSettings.selectedTextTranslationEnabled
            }
            webView.setBackgroundColor(backgroundColor)
            // Chapter WebView always keeps JS enabled for the reader bridge.
            if (!webView.settings.javaScriptEnabled) {
                webView.settings.javaScriptEnabled = true
            }

            if (webView.tag != webReaderDocumentTag) {
                val currentRestoreProgress = params.initialWebRestoreProgressPercent
                // A seamless chapter switch replaces the document inside the live
                // WebView. Keeping the old frame visible until the next document
                // paints removes the fade-to-background flash at the chapter seam.
                val isSeamlessChapterSwap =
                    state.seamlessSwitchToken != params.appliedSeamlessSwitchToken[0]
                params.appliedSeamlessSwitchToken[0] = state.seamlessSwitchToken
                val seamlessInstantSwap = isSeamlessChapterSwap &&
                    currentRestoreProgress <= 0
                val currentReaderCss = buildWebReaderCssText(
                    fontFaceCss = fontFaceCss,
                    paddingTop = paddingTop,
                    paddingBottom = paddingBottom,
                    paddingHorizontal = paddingHorizontal,
                    fontSizePx = state.readerSettings.fontSize,
                    lineHeightMultiplier = state.readerSettings.lineHeight,
                    paragraphSpacingPx = paragraphSpacingCssUnits,
                    textAlignCss = cssTextAlign,
                    firstLineIndentCss = cssFirstLineIndent,
                    textColorHex = currentTextColorCss,
                    backgroundHex = currentBackgroundCss,
                    appearanceMode = appearanceMode,
                    backgroundTexture = params.appearance.activeBackgroundTexture,
                    oledEdgeGradient = params.appearance.activeOledEdgeGradient && params.appearance.isDarkTheme,
                    backgroundImageUrl = if (params.appearance.isBackgroundMode) {
                        params.appearance.backgroundModeWebImageUrl
                    } else {
                        null
                    },
                    fontFamilyName = selectedFontFamily,
                    customCss = "",
                    textShadowCss = currentTextShadowCss,
                    forceBoldText = state.readerSettings.forceBoldText,
                    forceItalicText = state.readerSettings.forceItalicText,
                    useCascadeLayers = useCascadeLayers,
                )
                val initialWebViewHtml = buildInitialWebReaderHtml(
                    rawHtml = state.html,
                    readerCss = currentReaderCss,
                    hideUntilReveal = params.shouldHideWebViewUntilReveal && !seamlessInstantSwap,
                    customCss = currentCustomCss,
                    isDarkTheme = params.appearance.isDarkTheme,
                    mode = "chapter",
                    useCascadeLayers = useCascadeLayers,
                    sanitizePluginJs = !state.enableJs,
                )
                if (isSeamlessChapterSwap) {
                    // Chapter switch — restore the saved progress position.
                    params.scrollTargetPercentAfterReload[0] = -1
                    params.shouldRestoreWebScrollRef[0] = true
                } else {
                    // Only settings/content of the same chapter changed: save the
                    // current live scroll percent and restore it after loading via
                    // restoreWebViewScroll, instead of returning to the saved point
                    // (rubber-band scroll bug). Relative percent survives translation
                    // and reflow that change the document's pixel height.
                    params.scrollTargetPercentAfterReload[0] = params.getWebProgressPercent()
                    params.shouldRestoreWebScrollRef[0] = false
                }
                params.appliedWebCssFingerprintRef[0] = null
                webView.animate().cancel()
                webView.alpha = if (params.shouldHideWebViewUntilReveal && !seamlessInstantSwap) 0f else 1f
                webView.cancelReaderScrollRestore()
                webView.loadDataWithBaseURL(baseUrl, initialWebViewHtml, "text/html", "utf-8", null)
                webView.tag = webReaderDocumentTag
            } else if (params.appliedWebCssFingerprintRef[0] != styleFingerprint) {
                if (!webView.settings.javaScriptEnabled) {
                    // When JS is disabled, evaluateJavascript() cannot inject live CSS;
                    // reload the HTML with rebuilt inline CSS while preserving live scroll %.
                    val rebuiltCss = buildWebReaderCssText(
                        fontFaceCss = fontFaceCss,
                        paddingTop = paddingTop,
                        paddingBottom = paddingBottom,
                        paddingHorizontal = paddingHorizontal,
                        fontSizePx = state.readerSettings.fontSize,
                        lineHeightMultiplier = state.readerSettings.lineHeight,
                        paragraphSpacingPx = paragraphSpacingCssUnits,
                        textAlignCss = cssTextAlign,
                        firstLineIndentCss = cssFirstLineIndent,
                        textColorHex = currentTextColorCss,
                        backgroundHex = currentBackgroundCss,
                        appearanceMode = appearanceMode,
                        backgroundTexture = params.appearance.activeBackgroundTexture,
                        oledEdgeGradient = params.appearance.activeOledEdgeGradient && params.appearance.isDarkTheme,
                        backgroundImageUrl = if (params.appearance.isBackgroundMode) {
                            params.appearance.backgroundModeWebImageUrl
                        } else {
                            null
                        },
                        fontFamilyName = selectedFontFamily,
                        customCss = currentCustomCss,
                        textShadowCss = currentTextShadowCss,
                        forceBoldText = state.readerSettings.forceBoldText,
                        forceItalicText = state.readerSettings.forceItalicText,
                    )
                    val rebuiltHtml = buildInitialWebReaderHtml(
                        rawHtml = state.html,
                        readerCss = rebuiltCss,
                        hideUntilReveal = false,
                    )
                    params.scrollTargetPercentAfterReload[0] = params.getWebProgressPercent()
                    params.shouldRestoreWebScrollRef[0] = false
                    params.appliedWebCssFingerprintRef[0] = styleFingerprint
                    webView.cancelReaderScrollRestore()
                    webView.loadDataWithBaseURL(baseUrl, rebuiltHtml, "text/html", "utf-8", null)
                } else {
                    webView.applyReaderCss(
                        fontFaceCss = fontFaceCss,
                        paddingTop = paddingTop,
                        paddingBottom = paddingBottom,
                        paddingHorizontal = paddingHorizontal,
                        fontSizePx = state.readerSettings.fontSize,
                        lineHeightMultiplier = state.readerSettings.lineHeight,
                        paragraphSpacingPx = paragraphSpacingCssUnits,
                        textAlignCss = cssTextAlign,
                        firstLineIndentCss = cssFirstLineIndent,
                        textColorHex = currentTextColorCss,
                        backgroundHex = currentBackgroundCss,
                        appearanceMode = appearanceMode,
                        backgroundTexture = params.appearance.activeBackgroundTexture,
                        oledEdgeGradient = params.appearance.activeOledEdgeGradient && params.appearance.isDarkTheme,
                        backgroundImageUrl = if (params.appearance.isBackgroundMode) {
                            params.appearance.backgroundModeWebImageUrl
                        } else {
                            null
                        },
                        fontFamilyName = selectedFontFamily,
                        customCss = currentCustomCss,
                        textShadowCss = currentTextShadowCss,
                        forceBoldText = state.readerSettings.forceBoldText,
                        forceItalicText = state.readerSettings.forceItalicText,
                        bionicReadingEnabled = state.readerSettings.bionicReading,
                        preserveScrollFraction = params.webViewPageReadyForAutoScroll &&
                            !params.shouldRestoreWebScrollRef[0],
                        isDarkTheme = params.appearance.isDarkTheme,
                        mode = "chapter",
                        useCascadeLayers = useCascadeLayers,
                    )
                    params.appliedWebCssFingerprintRef[0] = styleFingerprint
                }
            }
        },
        onRelease = { webView ->
            webView.cancelReaderScrollRestore()
            webView.clearFocus()
        },
    )
}

/**
 * Isolated native Scroll-mode reader list extracted from [NovelReaderContentHost] to keep the
 * outer root Box lambda well below Dalvik's 255-argument capture limit in `invoke-direct/range`.
 */
@Composable
private fun NovelNativeScrollReaderContent(
    state: NovelReaderScreenModel.State.Success,
    usePageReader: Boolean,
    showReaderUi: Boolean,
    showWebView: Boolean,
    useRichNativeScroll: Boolean,
    scrollContentBlocks: List<NovelReaderScreenModel.ContentBlock>,
    richScrollBlocks: List<NovelRichContentBlock>,
    textListState: androidx.compose.foundation.lazy.LazyListState,
    bookContentHandle: NovelBookContentHandle,
    readingProgressPercent: Int,
    viewportWidthPx: Int,
    contentPaddingPx: androidx.compose.ui.unit.Dp,
    statusBarTopPadding: androidx.compose.ui.unit.Dp,
    ttsScrollTopPadding: androidx.compose.ui.unit.Dp,
    scrollCutoutLeftDp: androidx.compose.ui.unit.Dp,
    scrollCutoutRightDp: androidx.compose.ui.unit.Dp,
    paragraphSpacing: androidx.compose.ui.unit.Dp,
    textColor: Color,
    textBackground: Color,
    composeTypeface: android.graphics.Typeface?,
    chapterTitleTypeface: android.graphics.Typeface?,
    ttsHighlightState: NovelReaderTtsHighlightState?,
    ttsHighlightColor: Color,
    nextSelectedTextSelectionSessionId: () -> Long,
    onSelectedTextSelectionChanged: (NovelSelectedTextSelection?) -> Unit,
    openPreviousChapterFromReader: () -> Unit,
    openNextChapterFromReader: () -> Unit,
    onReaderShortTap: (Float, Float, Float, Float) -> Unit,
    onUrlClick: ((String) -> Unit)? = null,
    onImageClick: ((String) -> Unit)? = null,
    onImageLongClick: ((String) -> Unit)? = null,
) {
    val density = LocalDensity.current
    val viewConfiguration = LocalViewConfiguration.current
    val currentShortTapHandler by rememberUpdatedState(onReaderShortTap)
    val latestOpenPreviousChapterFromReader by rememberUpdatedState(openPreviousChapterFromReader)
    val latestOpenNextChapterFromReader by rememberUpdatedState(openNextChapterFromReader)
    val nativeScrollItemsCount = if (useRichNativeScroll) richScrollBlocks.size else scrollContentBlocks.size
    val minVerticalChapterSwipeDistancePx = with(density) { 120.dp.toPx() }
    val verticalChapterSwipeHorizontalTolerancePx = with(density) { 20.dp.toPx() }
    val minVerticalChapterSwipeHoldDurationMillis = 180L
    val scrollHorizontalPaddingPx = with(density) {
        (state.readerSettings.margin.dp + scrollCutoutLeftDp).roundToPx() +
            (state.readerSettings.margin.dp + scrollCutoutRightDp).roundToPx()
    }
    val scrollContentWidthPx = (viewportWidthPx - scrollHorizontalPaddingPx).coerceAtLeast(1)
    // Shared across the two chapter-swipe detectors below: a diagonal swipe can
    // satisfy both the horizontal and the vertical one. The horizontal detector
    // fires first, mid-drag; once it has handled the gesture the vertical one has
    // to stay silent, otherwise one gesture opens two chapters and — because the
    // seamless in-place switch has already advanced the chapter — skips one.
    // Mirrors the `horizontalSwipeHandled` guard the WebView touch listener uses.
    var horizontalChapterSwipeHandled by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(
                state.readerSettings.swipeToPrevChapter,
                state.readerSettings.swipeToNextChapter,
                state.previousChapterId,
                state.nextChapterId,
                nativeScrollItemsCount,
            ) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = true)
                    val up = waitForUpOrCancellation() ?: return@awaitEachGesture
                    val elapsedMillis = up.uptimeMillis - down.uptimeMillis
                    if (elapsedMillis >= viewConfiguration.longPressTimeoutMillis) {
                        return@awaitEachGesture
                    }
                    currentShortTapHandler(
                        up.position.x,
                        up.position.y,
                        size.width.toFloat(),
                        size.height.toFloat(),
                    )
                }
            }
            .then(
                if (state.readerSettings.swipeGestures) {
                    Modifier.pointerInput(
                        state.previousChapterId,
                        state.nextChapterId,
                    ) {
                        var totalDrag = 0f
                        var handled = false
                        detectHorizontalDragGestures(
                            onDragStart = {
                                totalDrag = 0f
                                handled = false
                                horizontalChapterSwipeHandled = false
                            },
                            onHorizontalDrag = { change, dragAmount ->
                                change.consume()
                                if (handled) return@detectHorizontalDragGestures
                                totalDrag += dragAmount
                                if (
                                    totalDrag > 160f &&
                                    state.previousChapterId != null
                                ) {
                                    handled = true
                                    horizontalChapterSwipeHandled = true
                                    latestOpenPreviousChapterFromReader()
                                } else if (
                                    totalDrag < -160f &&
                                    state.nextChapterId != null
                                ) {
                                    handled = true
                                    horizontalChapterSwipeHandled = true
                                    latestOpenNextChapterFromReader()
                                }
                            },
                        )
                    }
                } else {
                    Modifier
                },
            )
            .then(
                if (
                    state.readerSettings.swipeToNextChapter ||
                    state.readerSettings.swipeToPrevChapter
                ) {
                    val latestReadingProgressPercent by rememberUpdatedState(readingProgressPercent)
                    Modifier.pointerInput(
                        state.chapter.id,
                        state.readerSettings.swipeToNextChapter,
                        state.readerSettings.swipeToPrevChapter,
                        usePageReader,
                        showReaderUi,
                        showWebView,
                        state.previousChapterId,
                        state.nextChapterId,
                    ) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            horizontalChapterSwipeHandled = false
                            var currentPosition = down.position
                            var gestureEndUptime = down.uptimeMillis
                            val wasNearChapterEndAtDown =
                                !textListState.canScrollForward || latestReadingProgressPercent > 97
                            val wasNearChapterStartAtDown =
                                !textListState.canScrollBackward || latestReadingProgressPercent < 3

                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Final)
                                val change = event.changes.firstOrNull { it.id == down.id }
                                    ?: event.changes.firstOrNull()
                                    ?: break
                                currentPosition = change.position
                                gestureEndUptime = change.uptimeMillis
                                if (!change.pressed) break
                            }

                            if (showReaderUi || showWebView || usePageReader) {
                                return@awaitEachGesture
                            }

                            if (horizontalChapterSwipeHandled) {
                                return@awaitEachGesture
                            }

                            val deltaX = currentPosition.x - down.position.x
                            val deltaY = currentPosition.y - down.position.y
                            val isNearChapterEnd =
                                !textListState.canScrollForward || latestReadingProgressPercent > 97
                            val isNearChapterStart =
                                !textListState.canScrollBackward || latestReadingProgressPercent < 3
                            val gestureDurationMillis = (gestureEndUptime - down.uptimeMillis)
                                .coerceAtLeast(0L)
                            when (
                                resolveVerticalChapterSwipeAction(
                                    swipeToNextChapter = state.readerSettings.swipeToNextChapter,
                                    swipeToPrevChapter = state.readerSettings.swipeToPrevChapter,
                                    deltaX = deltaX,
                                    deltaY = deltaY,
                                    minSwipeDistancePx = minVerticalChapterSwipeDistancePx,
                                    horizontalTolerancePx = verticalChapterSwipeHorizontalTolerancePx,
                                    gestureDurationMillis = gestureDurationMillis,
                                    minHoldDurationMillis = minVerticalChapterSwipeHoldDurationMillis,
                                    wasNearChapterEndAtDown = wasNearChapterEndAtDown,
                                    wasNearChapterStartAtDown = wasNearChapterStartAtDown,
                                    isNearChapterEnd = isNearChapterEnd,
                                    isNearChapterStart = isNearChapterStart,
                                )
                            ) {
                                VerticalChapterSwipeAction.NEXT -> {
                                    if (state.nextChapterId != null) {
                                        latestOpenNextChapterFromReader()
                                    }
                                }
                                VerticalChapterSwipeAction.PREVIOUS -> {
                                    if (state.previousChapterId != null) {
                                        latestOpenPreviousChapterFromReader()
                                    }
                                }
                                VerticalChapterSwipeAction.NONE -> Unit
                            }
                        }
                    }
                } else {
                    Modifier
                },
            )
            .onGloballyPositioned { coordinates ->
                bookContentHandle.ttsBlockPositions.recordViewport(
                    topInWindow = coordinates.positionInWindow().y,
                    heightPx = coordinates.size.height.toFloat(),
                )
            },
        state = textListState,
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            top = contentPaddingPx + ttsScrollTopPadding,
            bottom = contentPaddingPx,
            start =
            state.readerSettings.margin.dp +
                if (LocalLayoutDirection.current ==
                    androidx.compose.ui.unit.LayoutDirection.Rtl
                ) {
                    scrollCutoutRightDp
                } else {
                    scrollCutoutLeftDp
                },
            end =
            state.readerSettings.margin.dp +
                if (LocalLayoutDirection.current ==
                    androidx.compose.ui.unit.LayoutDirection.Rtl
                ) {
                    scrollCutoutLeftDp
                } else {
                    scrollCutoutRightDp
                },
        ),
    ) {
        if (useRichNativeScroll) {
            itemsIndexed(
                richScrollBlocks,
                key = { index, _ -> "rich-${state.chapter.id}-$index" },
            ) { index, block ->
                NovelRichNativeScrollItem(
                    block = block,
                    index = index,
                    lastIndex = richScrollBlocks.lastIndex,
                    chapterTitle = state.chapter.name,
                    novelTitle = state.novel.title,
                    sourceId = state.novel.source,
                    chapterWebUrl = state.chapterWebUrl,
                    novelUrl = state.novel.url,
                    statusBarTopPadding = statusBarTopPadding,
                    textColor = textColor,
                    backgroundColor = textBackground,
                    readerSettings = state.readerSettings,
                    textTypeface = composeTypeface,
                    chapterTitleTypeface = chapterTitleTypeface,
                    paragraphSpacing = paragraphSpacing,
                    availableWidthPx = scrollContentWidthPx,
                    ttsHighlightState = ttsHighlightState,
                    ttsHighlightColor = ttsHighlightColor,
                    selectionSessionIdProvider = nextSelectedTextSelectionSessionId,
                    onSelectedTextSelectionChanged = onSelectedTextSelectionChanged,
                    onPlainTap = { tapX, tapY, width, height ->
                        currentShortTapHandler(tapX, tapY, width, height)
                    },
                    onUrlClick = onUrlClick,
                    onImageClick = onImageClick,
                    onImageLongClick = onImageLongClick,
                )
            }
        } else {
            itemsIndexed(
                scrollContentBlocks,
                key = { index, _ -> "plain-${state.chapter.id}-$index" },
            ) { index, block ->
                when (block) {
                    is NovelReaderScreenModel.ContentBlock.Text -> {
                        val isChapterTitle = index == 0 &&
                            isNativeChapterTitleText(block.text, state.chapter.name)
                        val baseTextContent = if (state.readerSettings.bionicReading) {
                            toBionicText(block.text)
                        } else {
                            AnnotatedString(block.text)
                        }
                        val textContent = applyNovelReaderTtsHighlight(
                            text = baseTextContent,
                            blockText = block.text,
                            sourceBlockIndex = index,
                            highlightState = ttsHighlightState,
                            highlightColor = ttsHighlightColor,
                        )
                        if (isChapterTitle) {
                            Column(
                                modifier = Modifier.padding(
                                    top = statusBarTopPadding + 10.dp,
                                    bottom = if (index == scrollContentBlocks.lastIndex) {
                                        0.dp
                                    } else {
                                        18.dp
                                    },
                                ),
                            ) {
                                NovelPageReaderTextBlock(
                                    text = textContent,
                                    isChapterTitle = true,
                                    firstLineIndentEm = null,
                                    readerSettings = state.readerSettings,
                                    textColor = textColor,
                                    textBackground = textBackground,
                                    textAlign = state.readerSettings.textAlign,
                                    textTypeface = composeTypeface,
                                    chapterTitleTypeface = chapterTitleTypeface,
                                    chapterTitleTextColor = MaterialTheme.colorScheme.primary,
                                    textShadowEnabled = state.readerSettings.textShadow,
                                    textShadowColor = state.readerSettings.textShadowColor,
                                    textShadowBlur = state.readerSettings.textShadowBlur,
                                    textShadowX = state.readerSettings.textShadowX,
                                    textShadowY = state.readerSettings.textShadowY,
                                    availableWidthPx = scrollContentWidthPx,
                                    layoutMode = NovelPageReaderLayoutMode.SCROLL,
                                    selectionRenderer = NovelSelectedTextRenderer.NATIVE_SCROLL,
                                    selectionSessionIdProvider = nextSelectedTextSelectionSessionId,
                                    selectionAnchorChapterId = state.chapter.id,
                                    selectionAnchorBlockIndex = index,
                                    onSelectedTextSelectionChanged = onSelectedTextSelectionChanged,
                                    onPlainTap = { tapX, tapY, width, height ->
                                        currentShortTapHandler(tapX, tapY, width, height)
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                Box(
                                    modifier = Modifier
                                        .padding(top = 8.dp)
                                        .fillMaxWidth(0.72f)
                                        .height(1.dp)
                                        .background(
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                                        ),
                                )
                            }
                        } else {
                            NovelPageReaderTextBlock(
                                text = textContent,
                                isChapterTitle = false,
                                firstLineIndentEm = if (state.readerSettings.forceParagraphIndent) {
                                    FORCED_PARAGRAPH_FIRST_LINE_INDENT_EM
                                } else {
                                    null
                                },
                                readerSettings = state.readerSettings,
                                textColor = textColor,
                                textBackground = textBackground,
                                textAlign = state.readerSettings.textAlign,
                                textTypeface = composeTypeface,
                                chapterTitleTypeface = chapterTitleTypeface,
                                chapterTitleTextColor = MaterialTheme.colorScheme.primary,
                                textShadowEnabled = state.readerSettings.textShadow,
                                textShadowColor = state.readerSettings.textShadowColor,
                                textShadowBlur = state.readerSettings.textShadowBlur,
                                textShadowX = state.readerSettings.textShadowX,
                                textShadowY = state.readerSettings.textShadowY,
                                availableWidthPx = scrollContentWidthPx,
                                layoutMode = NovelPageReaderLayoutMode.SCROLL,
                                selectionRenderer = NovelSelectedTextRenderer.NATIVE_SCROLL,
                                selectionSessionIdProvider = nextSelectedTextSelectionSessionId,
                                selectionAnchorChapterId = state.chapter.id,
                                selectionAnchorBlockIndex = index,
                                onSelectedTextSelectionChanged = onSelectedTextSelectionChanged,
                                onPlainTap = { tapX, tapY, width, height ->
                                    currentShortTapHandler(tapX, tapY, width, height)
                                },
                                modifier = Modifier.padding(
                                    top = if (index == 0) statusBarTopPadding else 0.dp,
                                    bottom = if (index == scrollContentBlocks.lastIndex) {
                                        0.dp
                                    } else {
                                        paragraphSpacing
                                    },
                                ),
                            )
                        }
                    }
                    is NovelReaderScreenModel.ContentBlock.Image -> {
                        val referer = LocalNovelReaderReferer.current
                        val imageModel = resolveChapterImageModel(block.url, referer) ?: block.url
                        AsyncImage(
                            model = imageModel,
                            contentDescription = block.alt,
                            contentScale = ContentScale.FillWidth,
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(
                                    if (onImageClick != null || onImageLongClick != null) {
                                        Modifier.pointerInput(block.url, onImageClick, onImageLongClick) {
                                            detectTapGestures(
                                                onTap = { onImageClick?.invoke(block.url) },
                                                onLongPress = { onImageLongClick?.invoke(block.url) },
                                            )
                                        }
                                    } else {
                                        Modifier
                                    },
                                )
                                .padding(
                                    top = if (index == 0) statusBarTopPadding else 0.dp,
                                    bottom = if (index ==
                                        scrollContentBlocks.lastIndex
                                    ) {
                                        0.dp
                                    } else {
                                        paragraphSpacing
                                    },
                                ),
                        )
                    }
                }
            }
        }
    }
}

internal fun shouldTrackNativeScrollProgress(
    totalItemsCount: Int,
    hasVisibleItems: Boolean,
    restoredChapterId: Long,
    currentChapterId: Long,
): Boolean {
    return totalItemsCount > 0 && hasVisibleItems && restoredChapterId == currentChapterId
}

internal data class PlainPagePaginationResult(
    val chapterId: Long = -1L,
    val textBlocks: List<PlainPageReaderTextBlock> = emptyList(),
    val pages: List<List<PlainPageSlice>> = emptyList(),
    val completed: Boolean = false,
)

internal data class ResolvedPlainPagePagination(
    val pages: List<List<PlainPageSlice>>,
    val textBlocks: List<PlainPageReaderTextBlock>,
    val completed: Boolean,
)

internal fun resolveActivePlainPagePagination(
    state: PlainPagePaginationResult,
    currentChapterId: Long,
    currentTextBlocks: List<PlainPageReaderTextBlock>,
    promotedFromCache: CachedChapterPagePagination.Plain?,
): ResolvedPlainPagePagination {
    val stateMatchesCurrentContent =
        state.chapterId == currentChapterId && state.textBlocks == currentTextBlocks
    return when {
        stateMatchesCurrentContent -> ResolvedPlainPagePagination(
            pages = state.pages,
            textBlocks = state.textBlocks,
            completed = state.completed,
        )
        promotedFromCache != null -> ResolvedPlainPagePagination(
            pages = promotedFromCache.pages,
            textBlocks = promotedFromCache.textBlocks,
            completed = true,
        )
        state.chapterId == currentChapterId -> ResolvedPlainPagePagination(
            pages = state.pages,
            textBlocks = state.textBlocks,
            completed = false,
        )
        else -> ResolvedPlainPagePagination(
            pages = emptyList(),
            textBlocks = currentTextBlocks,
            completed = false,
        )
    }
}

private data class RichPagePaginationResult(
    val chapterId: Long = -1L,
    val pagination: MixedRichPagePagination = MixedRichPagePagination(emptyList(), emptyList()),
    val completed: Boolean = false,
)

private data class SeamlessPreviewPaginationResult(
    val chapterId: Long = -1L,
    val slice: SeamlessAdjacentPagesSlice = SeamlessAdjacentPagesSlice(),
)

private data class AdjacentPreviewPaginationOutput(
    val slice: SeamlessAdjacentPagesSlice = SeamlessAdjacentPagesSlice(),
    val cachedPagination: CachedChapterPagePagination? = null,
)

private data class WebReaderClientConfig(
    val chapterId: Long,
    val shouldEarlyRevealWebView: Boolean,
    val shouldHideWebViewUntilReveal: Boolean,
    val backgroundSelection: ReaderBackgroundSelection,
    val selectedReaderFont: NovelReaderFontOption,
    val fontFaceCss: String,
    val paddingTop: Int,
    val paddingBottom: Int,
    val paddingHorizontal: Int,
    val fontSize: Float,
    val lineHeight: Float,
    val paragraphSpacing: Int,
    val cssTextAlign: String?,
    val cssFirstLineIndent: String?,
    val textColorCss: String,
    val backgroundColorCss: String,
    val appearanceMode: NovelReaderAppearanceMode,
    val activeBackgroundTexture: NovelReaderBackgroundTexture,
    val oledEdgeGradient: Boolean,
    val backgroundImageUrl: String?,
    val selectedFontFamily: String?,
    val customCss: String,
    val customJs: String,
    val textShadowCss: String?,
    val forceBoldText: Boolean,
    val forceItalicText: Boolean,
    val bionicReading: Boolean,
    val styleFingerprint: String,
    val restoreProgressPercent: Int,
    val chapterHighlights: List<NovelHighlight>,
    val isDarkTheme: Boolean = false,
    val useCascadeLayers: Boolean = true,
)
