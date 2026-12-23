package eu.kanade.presentation.reader.novel

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import eu.kanade.tachiyomi.ui.reader.novel.NovelRichContentBlock
import eu.kanade.tachiyomi.ui.reader.novel.PageReaderProgress
import eu.kanade.tachiyomi.ui.reader.novel.decodeNativeScrollProgress
import eu.kanade.tachiyomi.ui.reader.novel.decodePageReaderProgress
import eu.kanade.tachiyomi.ui.reader.novel.decodeWebScrollProgressPercent
import eu.kanade.tachiyomi.ui.reader.novel.setting.NovelBookFlipAnimationSpeed
import eu.kanade.tachiyomi.ui.reader.novel.setting.NovelPageTransitionStyle
import eu.kanade.tachiyomi.ui.reader.novel.setting.NovelPageTurnIntensity
import eu.kanade.tachiyomi.ui.reader.novel.setting.NovelPageTurnShadowIntensity
import eu.kanade.tachiyomi.ui.reader.novel.setting.NovelPageTurnSpeed
import eu.kanade.tachiyomi.ui.reader.novel.setting.NovelReaderBackgroundTexture
import eu.kanade.tachiyomi.ui.reader.novel.setting.NovelReaderTapZoneAction
import eu.kanade.tachiyomi.ui.reader.novel.setting.resolveConfiguredNovelReaderTapAction
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt

internal data class ReaderAtmosphereRadialLayer(
    val centerXFraction: Float,
    val centerYFraction: Float,
    val colorStops: List<Pair<Float, Color>>,
)

internal fun buildReaderAtmosphereRadialLayers(
    backgroundTexture: NovelReaderBackgroundTexture,
    oledEdgeGradient: Boolean,
    isDarkTheme: Boolean,
    intensityFactor: Float,
    winterNovelLampEnabled: Boolean = false,
    isPureBlackBackground: Boolean = false,
): List<ReaderAtmosphereRadialLayer> {
    val layers = mutableListOf<ReaderAtmosphereRadialLayer>()

    if (backgroundTexture == NovelReaderBackgroundTexture.WINTER_PAPER &&
        winterNovelLampEnabled &&
        !isPureBlackBackground
    ) {
        // Static desk-lamp mood for the winter washi paper: a warm top-center glow and a
        // soft corner vignette. Never animated and never applied to pure AMOLED black.
        val lampHighlightAlpha = if (isDarkTheme) 0.16f else 0.09f
        val vignetteAlpha = if (isDarkTheme) 0.14f else 0.07f
        // Draw order mirrors CSS stacking (bottom -> top on Canvas): vignette first, glow above it.
        layers += ReaderAtmosphereRadialLayer(
            centerXFraction = 0.5f,
            centerYFraction = 0.48f,
            colorStops = listOf(
                0f to Color.Transparent,
                0.55f to Color.Transparent,
                1f to Color(0xFF1C1208).copy(alpha = vignetteAlpha),
            ),
        )
        layers += ReaderAtmosphereRadialLayer(
            centerXFraction = 0.5f,
            centerYFraction = 0.12f,
            colorStops = listOf(
                0f to Color(0xFFFFD9A0).copy(alpha = lampHighlightAlpha),
                0.35f to Color(0xFFFFD9A0).copy(alpha = lampHighlightAlpha * 0.45f),
                0.7f to Color.Transparent,
                1f to Color.Transparent,
            ),
        )
    }

    if (backgroundTexture == NovelReaderBackgroundTexture.PARCHMENT) {
        val parchmentDarkAlpha = (0.12f * intensityFactor).coerceIn(0f, 0.48f)
        val parchmentLightAlpha = (0.14f * intensityFactor).coerceIn(0f, 0.56f)
        // Draw order must follow CSS background layering (bottom -> top on Canvas).
        // CSS for parchment: white highlight is listed before dark stain, so it is above it.
        // Canvas paints later layers on top, therefore we add dark first, then white.
        layers += ReaderAtmosphereRadialLayer(
            centerXFraction = 0.8f,
            centerYFraction = 0.75f,
            colorStops = listOf(
                0f to Color.Black.copy(alpha = parchmentDarkAlpha),
                0.42f to Color.Transparent,
                1f to Color.Transparent,
            ),
        )
        layers += ReaderAtmosphereRadialLayer(
            centerXFraction = 0.2f,
            centerYFraction = 0.2f,
            colorStops = listOf(
                0f to Color.White.copy(alpha = parchmentLightAlpha),
                0.45f to Color.Transparent,
                1f to Color.Transparent,
            ),
        )
    }

    if (oledEdgeGradient && isDarkTheme) {
        val oledBlendT = ((intensityFactor - 1f) / 3f).coerceIn(0f, 1f)
        val oledEdgeAlpha = 0.36f - (0.08f * oledBlendT)
        layers += ReaderAtmosphereRadialLayer(
            centerXFraction = 0.5f,
            centerYFraction = 0.5f,
            colorStops = listOf(
                0f to Color.Transparent,
                0.38f to Color.Transparent,
                1f to Color.Black.copy(alpha = oledEdgeAlpha),
            ),
        )
    }

    return layers
}

internal fun resolveNativeTextureIntensityFactor(strengthPercent: Int): Float {
    val clamped = strengthPercent.coerceIn(0, 200)
    return clamped / 50f
}

internal fun calculateRadialGradientFarthestCornerRadius(
    size: Size,
    center: Offset,
): Float {
    val topLeft = hypot(center.x.toDouble(), center.y.toDouble()).toFloat()
    val topRight = hypot((size.width - center.x).toDouble(), center.y.toDouble()).toFloat()
    val bottomLeft = hypot(center.x.toDouble(), (size.height - center.y).toDouble()).toFloat()
    val bottomRight = hypot((size.width - center.x).toDouble(), (size.height - center.y).toDouble()).toFloat()
    return max(max(topLeft, topRight), max(bottomLeft, bottomRight))
}

internal fun shouldShowBottomInfoOverlay(
    showReaderUi: Boolean,
    showBatteryAndTime: Boolean,
    showKindleInfoBlock: Boolean,
    showTimeToEnd: Boolean,
    showWordCount: Boolean,
): Boolean {
    val kindleInfoVisible = showKindleInfoBlock && (showTimeToEnd || showWordCount)
    return showReaderUi && (showBatteryAndTime || kindleInfoVisible)
}

internal fun shouldShowPersistentProgressLine(
    showReaderUi: Boolean,
): Boolean {
    return !showReaderUi
}

internal fun resolveParagraphSpacingDp(
    spacing: Int,
): androidx.compose.ui.unit.Dp {
    return spacing.coerceIn(0, 32).dp
}

internal enum class VerticalChapterSwipeAction {
    NONE,
    NEXT,
    PREVIOUS,
}

internal enum class HorizontalChapterSwipeAction {
    NONE,
    NEXT,
    PREVIOUS,
}

internal fun resolveHorizontalChapterSwipeAction(
    swipeGesturesEnabled: Boolean,
    deltaX: Float,
    deltaY: Float,
    thresholdPx: Float,
    hasPreviousChapter: Boolean,
    hasNextChapter: Boolean,
): HorizontalChapterSwipeAction {
    if (!swipeGesturesEnabled) return HorizontalChapterSwipeAction.NONE
    if (abs(deltaX) <= abs(deltaY)) return HorizontalChapterSwipeAction.NONE
    if (deltaX > thresholdPx && hasPreviousChapter) return HorizontalChapterSwipeAction.PREVIOUS
    if (deltaX < -thresholdPx && hasNextChapter) return HorizontalChapterSwipeAction.NEXT
    return HorizontalChapterSwipeAction.NONE
}

internal fun resolveVerticalChapterSwipeAction(
    swipeToNextChapter: Boolean,
    swipeToPrevChapter: Boolean,
    deltaX: Float,
    deltaY: Float,
    minSwipeDistancePx: Float,
    horizontalTolerancePx: Float,
    gestureDurationMillis: Long,
    minHoldDurationMillis: Long,
    wasNearChapterEndAtDown: Boolean,
    wasNearChapterStartAtDown: Boolean,
    isNearChapterEnd: Boolean,
    isNearChapterStart: Boolean,
): VerticalChapterSwipeAction {
    if (gestureDurationMillis < minHoldDurationMillis) return VerticalChapterSwipeAction.NONE

    val absX = abs(deltaX)
    val absY = abs(deltaY)
    if (absY < minSwipeDistancePx) return VerticalChapterSwipeAction.NONE
    if (absY <= absX + horizontalTolerancePx) return VerticalChapterSwipeAction.NONE

    if (swipeToNextChapter && deltaY < 0f && wasNearChapterEndAtDown && isNearChapterEnd) {
        return VerticalChapterSwipeAction.NEXT
    }
    if (swipeToPrevChapter && deltaY > 0f && wasNearChapterStartAtDown && isNearChapterStart) {
        return VerticalChapterSwipeAction.PREVIOUS
    }
    return VerticalChapterSwipeAction.NONE
}

internal fun resolveWebViewVerticalChapterSwipeAction(
    swipeToNextChapter: Boolean,
    swipeToPrevChapter: Boolean,
    deltaX: Float,
    deltaY: Float,
    minSwipeDistancePx: Float,
    horizontalTolerancePx: Float,
    gestureDurationMillis: Long,
    minHoldDurationMillis: Long,
    wasNearChapterEndAtDown: Boolean,
    wasNearChapterStartAtDown: Boolean,
    isNearChapterEnd: Boolean,
    isNearChapterStart: Boolean,
): VerticalChapterSwipeAction {
    if (gestureDurationMillis < minHoldDurationMillis) return VerticalChapterSwipeAction.NONE

    val absX = abs(deltaX)
    val absY = abs(deltaY)
    if (absY < minSwipeDistancePx) return VerticalChapterSwipeAction.NONE
    if (absY <= absX + horizontalTolerancePx) return VerticalChapterSwipeAction.NONE

    if (swipeToNextChapter && deltaY < 0f && wasNearChapterEndAtDown && isNearChapterEnd) {
        return VerticalChapterSwipeAction.NEXT
    }
    if (swipeToPrevChapter && deltaY > 0f && wasNearChapterStartAtDown && isNearChapterStart) {
        return VerticalChapterSwipeAction.PREVIOUS
    }
    return VerticalChapterSwipeAction.NONE
}

internal data class NovelReaderReadingPaceState(
    val lastProgressPercent: Int? = null,
    val lastTimestampMs: Long? = null,
    val smoothedProgressPerMinute: Float? = null,
)

internal fun updateNovelReaderReadingPace(
    paceState: NovelReaderReadingPaceState,
    readingProgressPercent: Int,
    timestampMs: Long,
): NovelReaderReadingPaceState {
    val clampedProgress = readingProgressPercent.coerceIn(0, 100)
    val lastProgress = paceState.lastProgressPercent
    val lastTimestamp = paceState.lastTimestampMs
    if (lastProgress == null || lastTimestamp == null || timestampMs <= lastTimestamp) {
        return paceState.copy(lastProgressPercent = clampedProgress, lastTimestampMs = timestampMs)
    }

    val deltaProgress = (clampedProgress - lastProgress).toFloat()
    val deltaMs = timestampMs - lastTimestamp
    val sampled = if (deltaProgress > 0f && deltaMs in 5_000L..600_000L) {
        val rawPerMinute = deltaProgress / (deltaMs.toFloat() / 60_000f)
        when (val existing = paceState.smoothedProgressPerMinute) {
            null -> rawPerMinute
            else -> (existing * 0.7f) + (rawPerMinute * 0.3f)
        }
    } else {
        paceState.smoothedProgressPerMinute
    }

    return paceState.copy(
        lastProgressPercent = clampedProgress,
        lastTimestampMs = timestampMs,
        smoothedProgressPerMinute = sampled,
    )
}

internal fun estimateNovelReaderRemainingMinutes(
    paceState: NovelReaderReadingPaceState,
    readingProgressPercent: Int,
): Int? {
    val remaining = (100 - readingProgressPercent.coerceIn(0, 100)).toFloat()
    if (remaining <= 0f) return 0
    val speed = paceState.smoothedProgressPerMinute ?: return null
    if (speed <= 0.01f) return null
    return ceil(remaining / speed).toInt().coerceAtLeast(1)
}

internal fun resolvePageReaderReadingProgressPercent(
    pageIndex: Int,
    pageCount: Int,
): Int {
    val safePageCount = pageCount.coerceAtLeast(0)
    if (safePageCount <= 0) return 0
    if (safePageCount == 1) return 100

    val safePageIndex = pageIndex.coerceIn(0, safePageCount - 1)
    return ((safePageIndex.toFloat() / (safePageCount - 1).toFloat()) * 100f)
        .roundToInt()
        .coerceIn(0, 100)
}

internal fun resolveReaderPageRailLabels(
    pageIndex: Int,
    pageCount: Int,
): Pair<String?, String?> {
    val safePageCount = pageCount.coerceAtLeast(0)
    if (safePageCount <= 0) return null to null
    val currentPage = pageIndex.coerceIn(0, safePageCount - 1) + 1
    return currentPage.toString() to safePageCount.toString()
}

internal fun resolveReaderVerticalSeekbarTickFractions(pageCount: Int): List<Float> {
    val safePageCount = pageCount.coerceAtLeast(0)
    if (safePageCount <= 1) return emptyList()
    val denominator = (safePageCount - 1).toFloat()
    return List(safePageCount) { index -> index.toFloat() / denominator }
}

internal fun countNovelWords(blocks: List<String>): Int {
    if (blocks.isEmpty()) return 0
    return blocks.sumOf { block -> novelWordRegex.findAll(block).count() }
}

internal fun estimateNovelReadWords(
    totalWords: Int,
    readingProgressPercent: Int,
): Int {
    if (totalWords <= 0) return 0
    val clampedPercent = readingProgressPercent.coerceIn(0, 100)
    return ((totalWords.toFloat() * clampedPercent.toFloat()) / 100f).roundToInt().coerceIn(0, totalWords)
}

internal fun shouldShowVerticalSeekbar(
    showReaderUi: Boolean,
    verticalSeekbarEnabled: Boolean,
    @Suppress("UNUSED_PARAMETER") showWebView: Boolean,
    usePageReader: Boolean,
    textBlocksCount: Int,
): Boolean {
    return showReaderUi &&
        verticalSeekbarEnabled &&
        if (usePageReader) {
            textBlocksCount > 0
        } else {
            textBlocksCount > 1
        }
}

internal fun shouldPaginateForPageReader(
    pageReaderEnabled: Boolean,
    contentBlocksCount: Int,
): Boolean {
    return pageReaderEnabled && contentBlocksCount > 0
}

/**
 * Minimum viewport width, in px, a two-page spread is allowed to activate at. Below this, a
 * half-width column would squeeze text too narrow to read comfortably — manga art tolerates a
 * narrow half, running text does not, so unlike the manga pager this needs a width floor and not
 * just an orientation check. 600dp mirrors Android's own sw600dp tablet breakpoint.
 */
internal const val NOVEL_SPREAD_MIN_WIDTH_DP = 600

/**
 * Extra vertical breathing room (dp) added above and below the text in a spread, so the first and
 * last lines stay clear of a device's rounded screen corners. Single page mode keeps the existing
 * (portrait-tuned) insets untouched.
 */
internal const val NOVEL_SPREAD_VERTICAL_SAFE_DP = 24

/**
 * Text width of one spread column, in px.
 *
 * Spread columns keep the same horizontal page margin the single-page reader applies, so a
 * column's text width is the half-slot width minus both margins. The renderers lay full-width
 * columns (screen/columns) with the margin applied inside each, so this must match exactly:
 * paginating wider than the rendered text makes the text reflow narrower and overflow the page
 * bottom. The visible "spine" is the two margins meeting at the screen center.
 */
internal fun resolveNovelSpreadColumnTextWidth(
    screenWidthPx: Int,
    horizontalPaddingPx: Int,
    columns: Int,
    cutoutLeftPx: Int = 0,
    cutoutRightPx: Int = 0,
): Int {
    val safeColumns = columns.coerceAtLeast(1)
    val reservedCutout = (cutoutLeftPx + cutoutRightPx).coerceAtLeast(0)
    return if (safeColumns > 1) {
        ((screenWidthPx - reservedCutout) / safeColumns - horizontalPaddingPx).coerceAtLeast(1)
    } else {
        (screenWidthPx - horizontalPaddingPx - reservedCutout).coerceAtLeast(1)
    }
}

/**
 * Vertical padding (px) subtracted from the page height when paginating a spread.
 *
 * Landscape spreads live on the short side of the screen: the status bar and the system
 * navigation bar usually are not present, so what looked fine in portrait single-page mode
 * (double-counted inset + navigation bar + a full extra page-turn bottom inset) simply wastes
 * vertical room and shrinks the text to ~60% of the screen. Compact spread keeps a single
 * [contentPaddingPx] breathing margin plus the anti-clip [pageFitSafetyPx], dropping the status
 * bar, navigation bar and the book bottom inset so the text gets nearly the full height back.
 */
internal fun resolveNovelSpreadPageVerticalPadding(
    contentPaddingPx: Int,
    pageFitSafetyPx: Int,
    bookBottomInsetPx: Int = 0,
): Int {
    // The rendered spread page reserves contentPadding on top and contentPadding + bookBottomInset
    // on the bottom (the vertical-safe dp is folded into contentPaddingPx by the caller, so it
    // counts on both edges evenly). Pagination must subtract the same total or the last line clips.
    return (contentPaddingPx * 2 + pageFitSafetyPx + bookBottomInsetPx).coerceAtLeast(1)
}

/** How many text columns one pager slot should show side by side. */
internal fun resolveNovelSpreadColumns(
    twoPageLandscapeEnabled: Boolean,
    viewportWidthPx: Int,
    viewportHeightPx: Int,
    minSpreadWidthPx: Int,
): Int {
    val isLandscape = viewportWidthPx > viewportHeightPx
    val isWideEnough = viewportWidthPx >= minSpreadWidthPx
    return if (twoPageLandscapeEnabled && isLandscape && isWideEnough) 2 else 1
}

internal fun shouldShowPageReaderDismissLayer(
    showReaderUi: Boolean,
    usePageReader: Boolean,
): Boolean {
    return showReaderUi && usePageReader
}

internal fun shouldStartInWebView(
    preferWebViewRenderer: Boolean,
    richNativeRendererExperimentalEnabled: Boolean,
    pageReaderEnabled: Boolean,
    contentBlocksCount: Int,
    richContentUnsupportedFeaturesDetected: Boolean,
    bookModeEnabled: Boolean = false,
    hasCustomStylesOrScripts: Boolean = false,
): Boolean {
    // Book mode renders through the book engine (NovelBookReader), which owns its own WebView for
    // both the scrolled and the paged flow, so the legacy reader WebView must stay off. In book
    // mode that WebView is fed an empty document, and the book renderer is composed only in the
    // !showWebView branch: letting the paged flow switch it on is what produced a blank screen.
    if (bookModeEnabled) return false
    if (contentBlocksCount <= 0) return true
    if (pageReaderEnabled) return false
    if (hasCustomStylesOrScripts) return true
    if (richNativeRendererExperimentalEnabled && richContentUnsupportedFeaturesDetected) return true
    return preferWebViewRenderer
}

internal fun syncShowWebViewWithReaderSettings(
    currentShowWebView: Boolean,
    preferWebViewRenderer: Boolean,
    richNativeRendererExperimentalEnabled: Boolean,
    pageReaderEnabled: Boolean,
    contentBlocksCount: Int,
    richContentUnsupportedFeaturesDetected: Boolean,
    bookModeEnabled: Boolean = false,
    hasCustomStylesOrScripts: Boolean = false,
): Boolean {
    val expectedShowWebView = shouldStartInWebView(
        preferWebViewRenderer = preferWebViewRenderer,
        richNativeRendererExperimentalEnabled = richNativeRendererExperimentalEnabled,
        pageReaderEnabled = pageReaderEnabled,
        contentBlocksCount = contentBlocksCount,
        richContentUnsupportedFeaturesDetected = richContentUnsupportedFeaturesDetected,
        bookModeEnabled = bookModeEnabled,
        hasCustomStylesOrScripts = hasCustomStylesOrScripts,
    )
    return if (currentShowWebView == expectedShowWebView) {
        currentShowWebView
    } else {
        expectedShowWebView
    }
}

internal fun resolveInitialPageReaderPage(
    savedRawProgress: Long,
    pageCount: Int,
    chapterHandoffTarget: NovelReaderPageReaderHandoffTarget = NovelReaderPageReaderHandoffTarget.SAVED,
): Int {
    val safePageCount = pageCount.coerceAtLeast(1)
    val lastPageIndex = safePageCount - 1
    when (chapterHandoffTarget) {
        NovelReaderPageReaderHandoffTarget.START -> return 0
        NovelReaderPageReaderHandoffTarget.END -> return lastPageIndex
        NovelReaderPageReaderHandoffTarget.SAVED -> Unit
    }
    if (!shouldRestoreSavedPageReaderProgress(chapterHandoffTarget)) return 0
    // Saved progress comes from whichever renderer was used last (see NovelReaderProgressCodec),
    // and every format has its own scale: a native block index or a web percent must be restored
    // by fraction, never reused as a raw page index (that clamps onto the last page and falsely
    // trips the read threshold on the first progress report).
    decodePageReaderProgress(savedRawProgress)?.let { saved ->
        if (safePageCount == 1 || saved.totalItems <= 1) return 0
        val sourceLastPageIndex = (saved.totalItems - 1).coerceAtLeast(1)
        val normalizedProgress = saved.index.toFloat() / sourceLastPageIndex.toFloat()
        return (normalizedProgress * lastPageIndex.toFloat()).roundToInt().coerceIn(0, lastPageIndex)
    }
    decodeNativeScrollProgress(savedRawProgress)?.let { saved ->
        // The legacy no-total native format carries no scale, so the fraction is unrecoverable;
        // start from the beginning instead of landing on a foreign-scale position.
        val totalItems = saved.totalItems ?: return 0
        if (safePageCount == 1 || totalItems <= 1) return 0
        val sourceLastIndex = (totalItems - 1).coerceAtLeast(1)
        val normalizedProgress = saved.index.toFloat() / sourceLastIndex.toFloat()
        return (normalizedProgress * lastPageIndex.toFloat()).roundToInt().coerceIn(0, lastPageIndex)
    }
    decodeWebScrollProgressPercent(savedRawProgress)?.let { percent ->
        if (safePageCount == 1) return 0
        val normalizedProgress = percent.coerceIn(0, 100) / 100f
        return (normalizedProgress * lastPageIndex.toFloat()).roundToInt().coerceIn(0, lastPageIndex)
    }
    // Pre-codec saves stored a plain page index in lastPageRead.
    val legacyIndex = savedRawProgress.coerceAtLeast(0L).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
    return legacyIndex.coerceIn(0, lastPageIndex)
}

internal fun resolveInitialNativeReaderIndex(
    nativeLastSavedIndex: Int,
    savedPageReaderProgress: PageReaderProgress?,
    itemCount: Int,
    chapterHandoffTarget: NovelReaderPageReaderHandoffTarget = NovelReaderPageReaderHandoffTarget.SAVED,
    savedWebProgressPercent: Int? = null,
): Int {
    val safeItemCount = itemCount.coerceAtLeast(1)
    val lastItemIndex = safeItemCount - 1
    when (chapterHandoffTarget) {
        NovelReaderPageReaderHandoffTarget.START -> return 0
        NovelReaderPageReaderHandoffTarget.END -> return lastItemIndex
        NovelReaderPageReaderHandoffTarget.SAVED -> Unit
    }
    savedPageReaderProgress?.let { savedProgress ->
        if (safeItemCount == 1 || savedProgress.totalItems <= 1) return 0
        val sourceLastPageIndex = (savedProgress.totalItems - 1).coerceAtLeast(1)
        val normalizedProgress = savedProgress.index.toFloat() / sourceLastPageIndex.toFloat()
        return (normalizedProgress * lastItemIndex.toFloat()).roundToInt().coerceIn(0, lastItemIndex)
    }
    if (nativeLastSavedIndex <= 0 && savedWebProgressPercent != null && savedWebProgressPercent > 0) {
        if (safeItemCount == 1) return 0
        val normalizedProgress = savedWebProgressPercent.coerceIn(0, 100) / 100f
        return (normalizedProgress * lastItemIndex.toFloat()).roundToInt().coerceIn(0, lastItemIndex)
    }
    return nativeLastSavedIndex.coerceIn(0, lastItemIndex)
}

internal fun resolveInitialWebViewProgressPercent(
    savedWebProgressPercent: Int,
    chapterHandoffTarget: NovelReaderPageReaderHandoffTarget = NovelReaderPageReaderHandoffTarget.SAVED,
    savedRawProgress: Long? = null,
): Int {
    when (chapterHandoffTarget) {
        NovelReaderPageReaderHandoffTarget.START -> return 0
        NovelReaderPageReaderHandoffTarget.END -> return 100
        NovelReaderPageReaderHandoffTarget.SAVED -> Unit
    }
    if (savedWebProgressPercent > 0 || savedRawProgress == null) {
        return savedWebProgressPercent.coerceIn(0, 100)
    }
    decodeWebScrollProgressPercent(savedRawProgress)?.let { return it.coerceIn(0, 100) }
    decodePageReaderProgress(savedRawProgress)?.let { saved ->
        if (saved.totalItems <= 1) return 0
        return ((saved.index.toFloat() / (saved.totalItems - 1).toFloat()) * 100f)
            .roundToInt()
            .coerceIn(0, 100)
    }
    decodeNativeScrollProgress(savedRawProgress)?.let { saved ->
        val totalItems = saved.totalItems ?: return 0
        if (totalItems <= 1) return 0
        return ((saved.index.toFloat() / (totalItems - 1).toFloat()) * 100f)
            .roundToInt()
            .coerceIn(0, 100)
    }
    return savedWebProgressPercent.coerceIn(0, 100)
}

internal fun shouldUseRichNativeScrollRenderer(
    richNativeRendererExperimentalEnabled: Boolean,
    showWebView: Boolean,
    usePageReader: Boolean,
    bionicReadingEnabled: Boolean,
    richContentBlocks: List<NovelRichContentBlock>,
    richContentUnsupportedFeaturesDetected: Boolean,
    hasCustomStylesOrScripts: Boolean = false,
): Boolean {
    if (!richNativeRendererExperimentalEnabled) return false
    if (showWebView || usePageReader || bionicReadingEnabled) return false
    if (hasCustomStylesOrScripts) return false
    if (richContentUnsupportedFeaturesDetected) return false
    return richContentBlocks.isNotEmpty()
}

internal fun shouldUseRichNativePageRenderer(
    richNativeRendererExperimentalEnabled: Boolean,
    pageReaderEnabled: Boolean,
    bionicReadingEnabled: Boolean,
    richContentBlocks: List<NovelRichContentBlock>,
    richContentUnsupportedFeaturesDetected: Boolean,
): Boolean {
    if (!pageReaderEnabled) return false
    if (!richNativeRendererExperimentalEnabled) return false
    if (bionicReadingEnabled) return false
    if (richContentUnsupportedFeaturesDetected) return false
    return richContentBlocks.isNotEmpty()
}

internal enum class NovelPageTransitionEngine {
    COMPOSE_PAGER,
    PAGE_TURN_RENDERER,
}

internal fun resolvePageTransitionEngine(
    style: NovelPageTransitionStyle,
): NovelPageTransitionEngine {
    return when (style) {
        NovelPageTransitionStyle.INSTANT,
        NovelPageTransitionStyle.SLIDE,
        NovelPageTransitionStyle.DEPTH,
        NovelPageTransitionStyle.BOOK_FLIP,
        -> NovelPageTransitionEngine.COMPOSE_PAGER
        NovelPageTransitionStyle.BOOK,
        NovelPageTransitionStyle.CURL,
        -> NovelPageTransitionEngine.PAGE_TURN_RENDERER
    }
}

internal fun shouldUseComposePagerBoundaryPreview(
    style: NovelPageTransitionStyle,
): Boolean {
    return when (style) {
        NovelPageTransitionStyle.SLIDE,
        NovelPageTransitionStyle.DEPTH,
        NovelPageTransitionStyle.BOOK_FLIP,
        -> true
        NovelPageTransitionStyle.INSTANT,
        NovelPageTransitionStyle.BOOK,
        NovelPageTransitionStyle.CURL,
        -> false
    }
}

internal fun resolveComposePagerBoundaryPagesEnabled(
    @Suppress("UNUSED_PARAMETER") seamlessChapterTransitionEnabled: Boolean,
    activePageTransitionStyle: NovelPageTransitionStyle,
): Boolean {
    // Keep the virtual boundary slots active for all animated pager styles (SLIDE, DEPTH,
    // BOOK_FLIP) in seamless mode as well: they render the preloaded adjacent chapter page (or a
    // clean paper surface) instead of the interstitial card, so the transition animates smoothly
    // rather than stalling behind overscroll and snapping abruptly.
    return shouldUseComposePagerBoundaryPreview(activePageTransitionStyle)
}

internal fun resolvePageTurnBoundarySlotsEnabled(
    showBoundaryChapterPages: Boolean,
    seamlessBoundaryPages: Boolean,
): Boolean {
    return showBoundaryChapterPages || seamlessBoundaryPages
}

internal fun resolvePageTurnAnimateBoundaryTransition(
    transitionStyle: NovelPageTransitionStyle,
    showBoundaryChapterPages: Boolean,
    seamlessBoundaryPages: Boolean,
): Boolean {
    if (!resolvePageTurnBoundarySlotsEnabled(showBoundaryChapterPages, seamlessBoundaryPages)) {
        return false
    }
    return transitionStyle == NovelPageTransitionStyle.CURL || seamlessBoundaryPages
}

internal fun resolveEffectivePageReaderViewportSize(
    measuredWidthPx: Int,
    measuredHeightPx: Int,
    configWidthPx: Int,
    configHeightPx: Int,
): IntSize {
    val safeConfigWidth = configWidthPx.coerceAtLeast(1)
    val safeConfigHeight = configHeightPx.coerceAtLeast(1)
    if (measuredWidthPx <= 0 || measuredHeightPx <= 0) {
        return IntSize(safeConfigWidth, safeConfigHeight)
    }
    if (safeConfigWidth == safeConfigHeight || measuredWidthPx == measuredHeightPx) {
        return IntSize(measuredWidthPx, measuredHeightPx)
    }
    val measuredIsLandscape = measuredWidthPx > measuredHeightPx
    val configIsLandscape = safeConfigWidth > safeConfigHeight
    return if (measuredIsLandscape == configIsLandscape) {
        IntSize(measuredWidthPx, measuredHeightPx)
    } else {
        // Configuration flips orientation one frame before `.onSizeChanged` runs; swap the measured
        // dimensions so pagination and spread column count immediately match the new orientation.
        IntSize(measuredHeightPx, measuredWidthPx)
    }
}

internal fun resolvePageTurnRendererSyncedSlot(
    syncedContentPageIndex: Int?,
    contentPageCount: Int,
    spreadColumns: Int,
): Int {
    val safePageCount = contentPageCount.coerceAtLeast(1)
    val slotCount = resolveSpreadSlotCount(safePageCount, spreadColumns)
    val safePageIndex = (syncedContentPageIndex ?: 0).coerceIn(0, safePageCount - 1)
    return resolveSpreadSlotForPageIndex(safePageIndex, spreadColumns).coerceIn(0, slotCount - 1)
}

/**
 * Number of pager slots [contentPageCount] single-column pages collapse into when every slot
 * shows [columnsPerSpread] of them side by side. A trailing odd page still gets its own slot
 * (rendered with an empty second column), the same way a physical book's last page can be a
 * lone right-hand page facing nothing.
 */
internal fun resolveSpreadSlotCount(contentPageCount: Int, columnsPerSpread: Int): Int {
    val safeColumns = columnsPerSpread.coerceAtLeast(1)
    return ceil(contentPageCount.coerceAtLeast(1).toDouble() / safeColumns).toInt().coerceAtLeast(1)
}

/** First single-column page index shown in spread slot [spreadSlot]. */
internal fun resolveSpreadSlotFirstPageIndex(spreadSlot: Int, columnsPerSpread: Int): Int {
    return spreadSlot.coerceAtLeast(0) * columnsPerSpread.coerceAtLeast(1)
}

/** Which spread slot [pageIndex] (a single-column page index) is shown in. */
internal fun resolveSpreadSlotForPageIndex(pageIndex: Int, columnsPerSpread: Int): Int {
    val safeColumns = columnsPerSpread.coerceAtLeast(1)
    return pageIndex.coerceAtLeast(0) / safeColumns
}

internal fun resolveComposePagerVirtualPageCount(
    contentPageCount: Int,
    hasPreviousChapter: Boolean,
    hasNextChapter: Boolean,
): Int {
    return contentPageCount.coerceAtLeast(1) +
        (if (hasPreviousChapter) 1 else 0) +
        (if (hasNextChapter) 1 else 0)
}

internal fun resolveComposePagerVirtualPageIndex(
    actualPageIndex: Int,
    hasPreviousChapter: Boolean,
): Int {
    return actualPageIndex.coerceAtLeast(0) + if (hasPreviousChapter) 1 else 0
}

internal fun resolveComposePagerActualPageIndex(
    currentPage: Int,
    contentPageCount: Int,
    hasPreviousChapter: Boolean,
): Int {
    val safeContentPageCount = contentPageCount.coerceAtLeast(1)
    val offset = if (hasPreviousChapter) 1 else 0
    return (currentPage - offset).coerceIn(0, safeContentPageCount - 1)
}

internal fun resolveComposePagerBoundaryChapterTarget(
    currentPage: Int,
    contentPageCount: Int,
    hasPreviousChapter: Boolean,
    hasNextChapter: Boolean,
): HorizontalChapterSwipeAction {
    val virtualPageCount = resolveComposePagerVirtualPageCount(
        contentPageCount = contentPageCount,
        hasPreviousChapter = hasPreviousChapter,
        hasNextChapter = hasNextChapter,
    )
    return when {
        hasPreviousChapter && currentPage <= 0 -> HorizontalChapterSwipeAction.PREVIOUS
        hasNextChapter && currentPage >= virtualPageCount - 1 -> HorizontalChapterSwipeAction.NEXT
        else -> HorizontalChapterSwipeAction.NONE
    }
}

internal fun resolveComposePagerSettledBoundaryChapterTarget(
    currentPage: Int,
    progress: Float,
    contentPageCount: Int,
    hasPreviousChapter: Boolean,
    hasNextChapter: Boolean,
): HorizontalChapterSwipeAction {
    val boundaryTarget = resolveComposePagerBoundaryChapterTarget(
        currentPage = currentPage,
        contentPageCount = contentPageCount,
        hasPreviousChapter = hasPreviousChapter,
        hasNextChapter = hasNextChapter,
    )
    return if (boundaryTarget != HorizontalChapterSwipeAction.NONE && abs(progress) <= 0.001f) {
        boundaryTarget
    } else {
        HorizontalChapterSwipeAction.NONE
    }
}

internal fun resolveActivePageTransitionStyle(
    requestedStyle: NovelPageTransitionStyle,
    pageTurnRendererSupported: Boolean,
    isEInkMode: Boolean = false,
): NovelPageTransitionStyle {
    if (isEInkMode) {
        return NovelPageTransitionStyle.INSTANT
    }
    val requestedEngine = resolvePageTransitionEngine(requestedStyle)
    if (requestedEngine == NovelPageTransitionEngine.PAGE_TURN_RENDERER && !pageTurnRendererSupported) {
        return NovelPageTransitionStyle.SLIDE
    }
    return requestedStyle
}

@Suppress("UNUSED_PARAMETER")
internal fun shouldShowNovelAtmosphereBackground(
    usePageReader: Boolean,
    activePageTransitionStyle: NovelPageTransitionStyle,
    isBookMode: Boolean = false,
): Boolean {
    // Moving page surfaces carry their own paper, but resize/remount/fold gaps must expose the
    // same full-viewport background, never just the solid window fallback. Keep it in every route.
    return true
}

internal fun shouldReportPageReaderProgressOnDispose(
    hasCompletedInitialLayout: Boolean,
    isInitialPositionRestored: Boolean,
    isPagedReflowPending: Boolean,
    requestedPage: Int,
    totalItems: Int,
): Boolean {
    return hasCompletedInitialLayout &&
        isInitialPositionRestored &&
        !isPagedReflowPending &&
        requestedPage < 0 &&
        totalItems > 0
}

internal enum class NovelPageReaderRendererRoute {
    NONE,
    COMPOSE_PAGER,
    PAGE_TURN_RENDERER,
}

internal fun resolvePageReaderRendererRoute(
    usePageReader: Boolean,
    activeStyle: NovelPageTransitionStyle,
): NovelPageReaderRendererRoute {
    if (!usePageReader) return NovelPageReaderRendererRoute.NONE
    return when (resolvePageTransitionEngine(activeStyle)) {
        NovelPageTransitionEngine.COMPOSE_PAGER -> NovelPageReaderRendererRoute.COMPOSE_PAGER
        NovelPageTransitionEngine.PAGE_TURN_RENDERER -> NovelPageReaderRendererRoute.PAGE_TURN_RENDERER
    }
}

internal fun resolvePageReaderCurrentPage(
    pageReaderRendererRoute: NovelPageReaderRendererRoute,
    pagerCurrentPage: Int,
    pageTurnCurrentPage: Int,
    composePagerContentPageCount: Int,
    composePagerHasPreviousChapter: Boolean,
    pageTurnContentPageCount: Int = composePagerContentPageCount,
    pageTurnHasPreviousChapter: Boolean = composePagerHasPreviousChapter,
): Int {
    return when (pageReaderRendererRoute) {
        NovelPageReaderRendererRoute.NONE ->
            pagerCurrentPage.coerceAtLeast(0)
        NovelPageReaderRendererRoute.PAGE_TURN_RENDERER ->
            pageTurnCurrentPage.coerceAtLeast(0)
        NovelPageReaderRendererRoute.COMPOSE_PAGER ->
            resolveComposePagerActualPageIndex(
                currentPage = pagerCurrentPage,
                contentPageCount = composePagerContentPageCount,
                hasPreviousChapter = composePagerHasPreviousChapter,
            )
    }
}

internal fun resolveReaderVerticalSeekbarValue(
    showWebView: Boolean,
    webProgressPercent: Int,
    usePageReader: Boolean,
    pageReaderRendererRoute: NovelPageReaderRendererRoute,
    pagerCurrentPage: Int,
    pageTurnCurrentPage: Int,
    composePagerContentPageCount: Int,
    composePagerHasPreviousChapter: Boolean,
    pageTurnContentPageCount: Int = composePagerContentPageCount,
    pageTurnHasPreviousChapter: Boolean = composePagerHasPreviousChapter,
    seekbarItemsCount: Int,
    readingProgressPercent: Int,
    nativeFirstVisibleItemIndex: Int = 0,
    nativeCanScrollForward: Boolean = true,
    bookModeEnabled: Boolean = false,
    spreadColumns: Int = 1,
): Float {
    return when {
        bookModeEnabled -> {
            readingProgressPercent.coerceIn(0, 100) / 100f
        }
        showWebView -> webProgressPercent.coerceIn(0, 100) / 100f
        usePageReader -> {
            val max = (seekbarItemsCount - 1).coerceAtLeast(1)
            // Only the compose-pager route addresses spread slots; pageTurnCurrentPage is already
            // a real page (PageTurnPageRenderer resolves it before reporting).
            val slotOrRealIndex = resolvePageReaderCurrentPage(
                pageReaderRendererRoute = pageReaderRendererRoute,
                pagerCurrentPage = pagerCurrentPage,
                pageTurnCurrentPage = pageTurnCurrentPage,
                composePagerContentPageCount = composePagerContentPageCount,
                composePagerHasPreviousChapter = composePagerHasPreviousChapter,
                pageTurnContentPageCount = pageTurnContentPageCount,
                pageTurnHasPreviousChapter = pageTurnHasPreviousChapter,
            )
            val current = if (pageReaderRendererRoute == NovelPageReaderRendererRoute.COMPOSE_PAGER) {
                resolveSpreadSlotFirstPageIndex(slotOrRealIndex, spreadColumns)
            } else {
                slotOrRealIndex
            }
            current.toFloat() / max.toFloat()
        }
        else -> {
            val max = (seekbarItemsCount - 1).coerceAtLeast(1)
            if (!nativeCanScrollForward) {
                1f
            } else {
                nativeFirstVisibleItemIndex.coerceIn(0, max).toFloat() / max.toFloat()
            }
        }
    }
}

internal enum class ReaderTapAction {
    TOGGLE_UI,
    BACKWARD,
    FORWARD,
}

internal fun resolveReaderTapAction(
    tapX: Float,
    width: Float,
    tapToScrollEnabled: Boolean,
): ReaderTapAction {
    val safeWidth = width.coerceAtLeast(1f)
    val leftBoundary = safeWidth * 0.3f
    val rightBoundary = safeWidth * 0.7f
    val clampedTapX = tapX.coerceIn(0f, safeWidth)
    val inCenter = clampedTapX > leftBoundary && clampedTapX < rightBoundary
    if (inCenter || !tapToScrollEnabled) return ReaderTapAction.TOGGLE_UI
    return if (clampedTapX <= leftBoundary) ReaderTapAction.BACKWARD else ReaderTapAction.FORWARD
}

internal fun dispatchReaderTapAction(
    tapX: Float,
    width: Float,
    tapToScrollEnabled: Boolean,
    onToggleUi: () -> Unit,
    onBackward: () -> Unit,
    onForward: () -> Unit,
): ReaderTapAction {
    return resolveReaderTapAction(
        tapX = tapX,
        width = width,
        tapToScrollEnabled = tapToScrollEnabled,
    ).also { action ->
        when (action) {
            ReaderTapAction.TOGGLE_UI -> onToggleUi()
            ReaderTapAction.BACKWARD -> onBackward()
            ReaderTapAction.FORWARD -> onForward()
        }
    }
}

internal fun dispatchConfiguredReaderTapAction(
    tapX: Float,
    tapY: Float,
    width: Float,
    height: Float,
    customTapZonesEnabled: Boolean,
    tapZoneActions: List<NovelReaderTapZoneAction>,
    tapToScrollEnabled: Boolean,
    onToggleUi: () -> Unit,
    onBackward: () -> Unit,
    onForward: () -> Unit,
    onNextChapter: () -> Unit,
    onPrevChapter: () -> Unit,
): NovelReaderTapZoneAction {
    return resolveConfiguredNovelReaderTapAction(
        tapX = tapX,
        tapY = tapY,
        width = width,
        height = height,
        customTapZonesEnabled = customTapZonesEnabled,
        tapZoneActions = tapZoneActions,
        tapToScrollEnabled = tapToScrollEnabled,
    ).also { action ->
        when (action) {
            NovelReaderTapZoneAction.NONE -> Unit
            NovelReaderTapZoneAction.TOGGLE_UI -> onToggleUi()
            NovelReaderTapZoneAction.BACKWARD -> onBackward()
            NovelReaderTapZoneAction.FORWARD -> onForward()
            NovelReaderTapZoneAction.NEXT_CHAPTER -> onNextChapter()
            NovelReaderTapZoneAction.PREV_CHAPTER -> onPrevChapter()
        }
    }
}

private const val BOOK_FLIP_EDGE_TAP_ANIMATION_DURATION_SLOW_MILLIS = 780
private const val BOOK_FLIP_EDGE_TAP_ANIMATION_DURATION_NORMAL_MILLIS = 520
private const val BOOK_FLIP_EDGE_TAP_ANIMATION_DURATION_FAST_MILLIS = 320

internal fun resolveBookFlipPageAnimationDurationMillis(
    transitionStyle: NovelPageTransitionStyle,
    animationSpeed: NovelBookFlipAnimationSpeed,
): Int? {
    if (transitionStyle != NovelPageTransitionStyle.BOOK_FLIP) return null
    return when (animationSpeed) {
        NovelBookFlipAnimationSpeed.SLOW -> BOOK_FLIP_EDGE_TAP_ANIMATION_DURATION_SLOW_MILLIS
        NovelBookFlipAnimationSpeed.NORMAL -> BOOK_FLIP_EDGE_TAP_ANIMATION_DURATION_NORMAL_MILLIS
        NovelBookFlipAnimationSpeed.FAST -> BOOK_FLIP_EDGE_TAP_ANIMATION_DURATION_FAST_MILLIS
    }
}

internal fun resolveComposePagerPageTurnAnimationDurationMillis(
    transitionStyle: NovelPageTransitionStyle,
    bookFlipAnimationSpeed: NovelBookFlipAnimationSpeed,
    pageTurnSpeed: NovelPageTurnSpeed,
): Int? {
    return when (transitionStyle) {
        NovelPageTransitionStyle.BOOK_FLIP -> resolveBookFlipPageAnimationDurationMillis(
            transitionStyle = transitionStyle,
            animationSpeed = bookFlipAnimationSpeed,
        )
        NovelPageTransitionStyle.SLIDE,
        NovelPageTransitionStyle.DEPTH,
        -> resolveNovelPageTurnPreset(
            style = transitionStyle,
            speed = pageTurnSpeed,
            intensity = NovelPageTurnIntensity.MEDIUM,
            shadowIntensity = NovelPageTurnShadowIntensity.MEDIUM,
        ).animationDurationMillis
        else -> null
    }
}

internal fun resolveBookFlipEdgeTapAnimationDurationMillis(
    transitionStyle: NovelPageTransitionStyle,
    animationSpeed: NovelBookFlipAnimationSpeed,
    tapToScrollEnabled: Boolean,
): Int? {
    if (!tapToScrollEnabled) return null
    return resolveBookFlipPageAnimationDurationMillis(
        transitionStyle = transitionStyle,
        animationSpeed = animationSpeed,
    )
}

internal data class NovelPageReaderAnchor(
    val sourceBlockIndex: Int?,
    val sourceTextStart: Int,
    val imageUrl: String? = null,
    val normalizedPageFraction: Float = 0f,
)

internal fun capturePageReaderAnchor(
    contentPages: List<NovelPageContentPage>,
    pageIndex: Int,
): NovelPageReaderAnchor {
    if (contentPages.isEmpty()) {
        return NovelPageReaderAnchor(
            sourceBlockIndex = null,
            sourceTextStart = 0,
            normalizedPageFraction = 0f,
        )
    }
    val safeIndex = pageIndex.coerceIn(0, contentPages.lastIndex)
    val page = contentPages[safeIndex]
    val fraction = if (contentPages.size <= 1) {
        0f
    } else {
        safeIndex.toFloat() / (contentPages.size - 1).toFloat()
    }
    val firstTextBlock = page.blocks.firstNotNullOfOrNull { block ->
        when (block) {
            is NovelPageContentBlock.Plain ->
                block.sourceBlockIndex.takeIf { it >= 0 }?.let { idx -> idx to (block.sourceTextStart ?: 0) }
            is NovelPageContentBlock.Rich ->
                block.sourceBlockIndex.takeIf { it >= 0 }?.let { idx -> idx to (block.sourceTextStart ?: 0) }
            is NovelPageContentBlock.Image -> null
        }
    }
    if (firstTextBlock != null) {
        return NovelPageReaderAnchor(
            sourceBlockIndex = firstTextBlock.first,
            sourceTextStart = firstTextBlock.second.coerceAtLeast(0),
            normalizedPageFraction = fraction,
        )
    }
    val firstImage = page.blocks.filterIsInstance<NovelPageContentBlock.Image>().firstOrNull()
    return NovelPageReaderAnchor(
        sourceBlockIndex = null,
        sourceTextStart = 0,
        imageUrl = firstImage?.imageUrl,
        normalizedPageFraction = fraction,
    )
}

internal fun resolveAnchoredPageReaderPageIndex(
    anchor: NovelPageReaderAnchor,
    contentPages: List<NovelPageContentPage>,
): Int {
    if (contentPages.isEmpty()) return 0
    val targetBlockIndex = anchor.sourceBlockIndex
    if (targetBlockIndex != null) {
        var exactBlockLastMatch: Int? = null
        var firstLaterBlockMatch: Int? = null
        contentPages.forEachIndexed { index, page ->
            for (block in page.blocks) {
                val (blockIndex, start, endExclusive) = when (block) {
                    is NovelPageContentBlock.Plain -> Triple(
                        block.sourceBlockIndex,
                        block.sourceTextStart ?: 0,
                        block.sourceTextEndExclusive ?: Int.MAX_VALUE,
                    )
                    is NovelPageContentBlock.Rich -> Triple(
                        block.sourceBlockIndex,
                        block.sourceTextStart ?: 0,
                        block.sourceTextEndExclusive ?: Int.MAX_VALUE,
                    )
                    is NovelPageContentBlock.Image -> continue
                }
                if (blockIndex < 0) continue
                if (blockIndex == targetBlockIndex) {
                    exactBlockLastMatch = index
                    if (anchor.sourceTextStart in start until endExclusive || start > anchor.sourceTextStart) {
                        return index
                    }
                } else if (blockIndex > targetBlockIndex && firstLaterBlockMatch == null) {
                    firstLaterBlockMatch = index
                }
            }
        }
        exactBlockLastMatch?.let { return it }
        firstLaterBlockMatch?.let { return it }
    }
    val targetImageUrl = anchor.imageUrl
    if (!targetImageUrl.isNullOrBlank()) {
        val imagePageIndex = contentPages.indexOfFirst { page ->
            page.blocks.any { block ->
                block is NovelPageContentBlock.Image && block.imageUrl == targetImageUrl
            }
        }
        if (imagePageIndex >= 0) return imagePageIndex
    }
    return (anchor.normalizedPageFraction.coerceIn(0f, 1f) * (contentPages.size - 1))
        .roundToInt()
        .coerceIn(0, contentPages.lastIndex)
}

/**
 * Preserves the reader's existing fine-grained paragraph/offset anchor when pagination reflows
 * (for instance Portrait -> Landscape), only synthesizing an anchor if none exists yet.
 * Capturing the start of the new wider page would collapse a mid-page anchor back to page 0's
 * first paragraph and rewind on rotating back.
 */
internal fun resolvePageReaderAnchorAfterReflow(
    existingAnchor: NovelPageReaderAnchor?,
    contentPages: List<NovelPageContentPage>,
    targetPageIndex: Int,
): NovelPageReaderAnchor {
    return existingAnchor ?: capturePageReaderAnchor(contentPages, targetPageIndex)
}

/**
 * Updates [existingAnchor] only once the reader moves outside the spread slot that currently
 * contains [existingAnchor], preserving exact intra-page / intra-spread block offsets until the
 * user turns a page.
 */
internal fun resolveNextPageReaderAnchor(
    existingAnchor: NovelPageReaderAnchor?,
    contentPages: List<NovelPageContentPage>,
    settledPageIndex: Int,
    spreadColumns: Int,
): NovelPageReaderAnchor? {
    if (contentPages.isEmpty()) return existingAnchor
    val safeIndex = settledPageIndex.coerceIn(0, contentPages.lastIndex)
    if (existingAnchor != null) {
        val existingPageInCurrentLayout = resolveAnchoredPageReaderPageIndex(existingAnchor, contentPages)
        val existingSlot = resolveSpreadSlotForPageIndex(existingPageInCurrentLayout, spreadColumns)
        val currentSlot = resolveSpreadSlotForPageIndex(safeIndex, spreadColumns)
        if (existingSlot == currentSlot) {
            return existingAnchor
        }
    }
    return capturePageReaderAnchor(contentPages, safeIndex)
}

internal data class NovelNativeScrollViewportAnchor(
    val firstVisibleItemIndex: Int,
    val withinItemFraction: Float,
    val viewportWidthPx: Int,
)

internal fun resolveNativeScrollItemFraction(
    scrollOffsetPx: Int,
    itemHeightPx: Int,
): Float {
    if (scrollOffsetPx <= 0 || itemHeightPx <= 0) return 0f
    return (scrollOffsetPx.toFloat() / itemHeightPx.toFloat()).coerceIn(0f, 0.999f)
}

internal fun resolveAnchoredNativeScrollOffsetPx(
    withinItemFraction: Float,
    newItemHeightPx: Int,
): Int {
    if (withinItemFraction <= 0f || newItemHeightPx <= 0) return 0
    return (withinItemFraction.coerceIn(0f, 0.999f) * newItemHeightPx.toFloat())
        .roundToInt()
        .coerceIn(0, (newItemHeightPx - 1).coerceAtLeast(0))
}
