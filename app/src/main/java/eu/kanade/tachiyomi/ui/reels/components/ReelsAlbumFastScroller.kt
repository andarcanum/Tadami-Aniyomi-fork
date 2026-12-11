package eu.kanade.tachiyomi.ui.reels.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import eu.kanade.presentation.browse.components.chromeAccentDetails
import eu.kanade.presentation.theme.AuroraTheme
import eu.kanade.tachiyomi.animesource.model.ShortVideoItem
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.LocalAppHaptics
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.roundToInt

@Immutable
internal data class AlbumWatchTrackMarkers(
    val watchedFractions: List<Float>,
    val lastVisitedFraction: Float?,
)

/**
 * Resolves the most recently visited item index in [items] by comparing durable watch timestamps
 * (`ReelsWatchEntry.watchedAt`) and the album's last tapped item (`lastOpenedVideoId`/`lastOpenedAtMs`),
 * falling back to the last manually watched item in list order if no timestamp exists.
 */
internal fun resolveAlbumLastVisitedIndex(
    items: List<ShortVideoItem>,
    watchTimestamps: Map<String, Long>,
    lastOpenedVideoId: String?,
    lastOpenedAtMs: Long,
    watchedIds: Set<String>,
): Int? {
    if (items.isEmpty()) return null
    var bestIdx: Int? = null
    var bestTs = Long.MIN_VALUE

    items.forEachIndexed { index, item ->
        val watchTs = watchTimestamps[item.id]
        if (watchTs != null && watchTs > bestTs) {
            bestTs = watchTs
            bestIdx = index
        }
        if (lastOpenedVideoId != null && item.id == lastOpenedVideoId && lastOpenedAtMs >= bestTs) {
            bestTs = lastOpenedAtMs
            bestIdx = index
        }
    }
    if (bestIdx != null) return bestIdx

    // Fallback when only manual watched marks exist without timestamps.
    for (index in items.lastIndex downTo 0) {
        if (items[index].id in watchedIds) return index
    }
    return null
}

/**
 * Quantizes watched indices into at most [maxBuckets] vertical track fractions (`0f..1f`)
 * so thousands of watched clips render cleanly as crisp tick marks on the fast-scroller track.
 */
internal fun computeAlbumWatchTrackMarkers(
    totalItems: Int,
    watchedIndices: List<Int>,
    lastVisitedIndex: Int?,
    maxBuckets: Int = 72,
): AlbumWatchTrackMarkers {
    if (totalItems <= 1) {
        return AlbumWatchTrackMarkers(emptyList(), null)
    }
    val denom = (totalItems - 1).toFloat()
    val buckets = maxBuckets.coerceAtLeast(8)
    val seenBuckets = LinkedHashSet<Int>()
    val watchedFractions = ArrayList<Float>()
    for (idx in watchedIndices) {
        if (idx !in 0 until totalItems) continue
        val fraction = (idx / denom).coerceIn(0f, 1f)
        val bucket = (fraction * buckets).roundToInt().coerceIn(0, buckets)
        if (seenBuckets.add(bucket)) {
            watchedFractions.add(bucket.toFloat() / buckets.toFloat())
        }
    }
    val lastFraction = lastVisitedIndex
        ?.takeIf { it in 0 until totalItems }
        ?.let { (it / denom).coerceIn(0f, 1f) }
    return AlbumWatchTrackMarkers(
        watchedFractions = watchedFractions,
        lastVisitedFraction = lastFraction,
    )
}

/**
 * Aurora vertical fast-scroller for Reels albums: renders a draggable right-edge thumb + track
 * with subtle tick marks at watched items and a highlighted accent marker at the last-visited item.
 */
@Composable
internal fun ReelsAlbumFastScroller(
    gridState: LazyGridState,
    totalItems: Int,
    columns: Int,
    watchedIndices: List<Int>,
    lastVisitedIndex: Int?,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Box(modifier = modifier.fillMaxSize()) {
        content()
        ReelsAlbumFastScrollerOverlay(
            gridState = gridState,
            totalItems = totalItems,
            columns = columns,
            watchedIndices = watchedIndices,
            lastVisitedIndex = lastVisitedIndex,
        )
    }
}

@Composable
private fun ReelsAlbumFastScrollerOverlay(
    gridState: LazyGridState,
    totalItems: Int,
    columns: Int,
    watchedIndices: List<Int>,
    lastVisitedIndex: Int?,
) {
    val colors = AuroraTheme.colors
    val chrome = chromeAccentDetails()
    val appHaptics = LocalAppHaptics.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    val markers = remember(totalItems, watchedIndices, lastVisitedIndex) {
        computeAlbumWatchTrackMarkers(
            totalItems = totalItems,
            watchedIndices = watchedIndices,
            lastVisitedIndex = lastVisitedIndex,
        )
    }

    val safeCols = columns.coerceAtLeast(1)
    val totalRows = remember(totalItems, safeCols) {
        if (totalItems <= 0) 0 else ceil(totalItems / safeCols.toFloat()).toInt()
    }

    val canScroll by remember(gridState, totalItems, totalRows) {
        derivedStateOf {
            val info = gridState.layoutInfo
            val visibleCount = info.visibleItemsInfo.size
            totalItems > visibleCount && visibleCount > 0 && totalRows > 2
        }
    }
    if (!canScroll) return

    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }
    var recentlyScrolled by remember { mutableStateOf(false) }
    var inMagneticDetent by remember { mutableStateOf(false) }
    var wasInMagneticDetent by remember { mutableStateOf(false) }
    var scrollJob by remember { mutableStateOf<Job?>(null) }
    var lastRequestedIndex by remember { mutableIntStateOf(-1) }

    val currentLastVisitedFraction by rememberUpdatedState(markers.lastVisitedFraction)
    val currentLastVisitedIndex by rememberUpdatedState(lastVisitedIndex)

    val scrollFraction by remember(gridState, totalItems) {
        derivedStateOf {
            if (totalItems <= 1) return@derivedStateOf 0f
            val info = gridState.layoutInfo
            val visible = info.visibleItemsInfo
            if (visible.isEmpty()) return@derivedStateOf 0f
            val maxFirstIndex = (totalItems - visible.size).coerceAtLeast(1)
            (gridState.firstVisibleItemIndex.toFloat() / maxFirstIndex.toFloat()).coerceIn(0f, 1f)
        }
    }

    LaunchedEffect(gridState.isScrollInProgress, isDragging) {
        if (gridState.isScrollInProgress || isDragging) {
            recentlyScrolled = true
        } else {
            delay(2200L)
            recentlyScrolled = false
        }
    }

    val hasMarkers = markers.watchedFractions.isNotEmpty() || markers.lastVisitedFraction != null
    val activeFractionProvider: () -> Float = { if (isDragging) dragFraction else scrollFraction }
    val currentDisplayIndex by remember(totalItems) {
        derivedStateOf {
            val frac = activeFractionProvider()
            if (totalItems <= 0) 0 else (frac * (totalItems - 1)).roundToInt().coerceIn(0, totalItems - 1)
        }
    }
    val nearLastMarker by remember(markers.lastVisitedFraction, lastVisitedIndex, safeCols) {
        derivedStateOf {
            val lastFrac = markers.lastVisitedFraction
            val lastIdx = lastVisitedIndex
            if (lastFrac == null || lastIdx == null) {
                false
            } else {
                abs(activeFractionProvider() - lastFrac) <= 0.025f || abs(currentDisplayIndex - lastIdx) <= safeCols
            }
        }
    }

    LaunchedEffect(isDragging, inMagneticDetent) {
        if (isDragging && inMagneticDetent && !wasInMagneticDetent) {
            appHaptics.tap()
        }
        wasInMagneticDetent = isDragging && inMagneticDetent
    }

    val targetAlpha = when {
        isDragging -> 1f
        recentlyScrolled -> 0.92f
        hasMarkers -> 0.52f
        else -> 0.28f
    }
    val trackAlphaState = animateFloatAsState(
        targetValue = targetAlpha,
        animationSpec = if (colors.isEInk) snap() else tween(durationMillis = if (isDragging) 90 else 280),
        label = "ReelsFastScrollerAlpha",
    )

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val topInsetDp = 12.dp
        val bottomInsetDp = 16.dp
        val thumbHeightDp = 46.dp
        val trackHeightPx = with(density) {
            (maxHeight - topInsetDp - bottomInsetDp - thumbHeightDp).toPx().coerceAtLeast(1f)
        }
        val topInsetPx = with(density) { topInsetDp.toPx() }
        val thumbHeightPx = with(density) { thumbHeightDp.toPx() }

        fun scrollToFraction(rawY: Float) {
            if (totalItems <= 0) return
            val rawFraction = ((rawY - topInsetPx - thumbHeightPx / 2f) / trackHeightPx).coerceIn(0f, 1f)
            val lastFrac = currentLastVisitedFraction
            val inDetent = isDragging &&
                lastFrac != null &&
                abs(rawFraction - lastFrac) <= MAGNETIC_DETENT_THRESHOLD
            inMagneticDetent = inDetent
            val frac = if (inDetent) lastFrac else rawFraction
            dragFraction = frac
            val pinnedLastIdx = currentLastVisitedIndex
            val targetIndex = if (inDetent && pinnedLastIdx != null) {
                pinnedLastIdx.coerceIn(0, totalItems - 1)
            } else {
                (frac * (totalItems - 1).coerceAtLeast(0)).roundToInt().coerceIn(0, totalItems - 1)
            }
            if (targetIndex == lastRequestedIndex) return
            lastRequestedIndex = targetIndex
            scrollJob?.cancel()
            scrollJob = scope.launch {
                gridState.scrollToItem(targetIndex)
            }
        }

        // Floating Aurora scrub position pill next to the user's finger while dragging
        AnimatedVisibility(
            visible = isDragging,
            enter = if (colors.isEInk) EnterTransition.None else fadeIn(tween(100)),
            exit = if (colors.isEInk) ExitTransition.None else fadeOut(tween(180)),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(end = 38.dp)
                .offset {
                    val thumbCenterOffsetPx = topInsetPx + activeFractionProvider() * trackHeightPx
                    val y = (thumbCenterOffsetPx - 8f).roundToInt().coerceAtLeast(0)
                    IntOffset(0, y)
                },
        ) {
            val bubbleShape = RoundedCornerShape(999.dp)
            val bubbleBg = when {
                colors.isEInk -> colors.surface
                colors.isDark -> colors.cardBackground.compositeOver(colors.surface).copy(alpha = 0.92f)
                else -> colors.cardBackground.copy(alpha = 0.95f)
            }
            Column(
                modifier = Modifier
                    .clip(bubbleShape)
                    .background(bubbleBg, bubbleShape)
                    .border(
                        width = 1.dp,
                        color = when {
                            colors.isEInk -> colors.textPrimary
                            nearLastMarker -> colors.accent.copy(alpha = 0.85f)
                            colors.isDark -> Color.White.copy(alpha = 0.16f)
                            else -> Color.Black.copy(alpha = 0.10f)
                        },
                        shape = bubbleShape,
                    )
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.End,
            ) {
                Text(
                    text = "#${currentDisplayIndex + 1} / $totalItems",
                    color = colors.textPrimary,
                    style = TextStyle(
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFeatureSettings = "tnum",
                    ),
                    maxLines = 1,
                )
                if (nearLastMarker) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(if (colors.isEInk) colors.textPrimary else colors.accent),
                        )
                        Text(
                            text = stringResource(MR.strings.reels_album_last_visited_marker),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (colors.isEInk) colors.textPrimary else colors.accent,
                            maxLines = 1,
                        )
                    }
                }
            }
        }

        // Right-edge touch strip + track + watch tick marks + thumb
        val railColor = when {
            colors.isEInk -> colors.divider
            colors.isDark -> Color.White.copy(alpha = 0.12f)
            else -> Color.Black.copy(alpha = 0.10f)
        }
        val watchedTickColor = when {
            colors.isEInk -> colors.textSecondary
            colors.isDark -> colors.progressCyan.copy(alpha = 0.78f)
            else -> colors.accent.copy(alpha = 0.65f)
        }
        val lastMarkerColor = if (colors.isEInk) colors.textPrimary else colors.accent
        val thumbBrush = when {
            colors.isEInk -> Brush.verticalGradient(listOf(colors.textPrimary, colors.textPrimary))
            isDragging -> Brush.verticalGradient(listOf(chrome, colors.accent))
            else -> Brush.verticalGradient(
                listOf(
                    colors.accent.copy(alpha = 0.90f),
                    colors.accent.copy(alpha = 0.65f),
                ),
            )
        }

        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight()
                .width(30.dp)
                .graphicsLayer { alpha = if (colors.isEInk) 1f else trackAlphaState.value }
                .systemGestureExclusion()
                .pointerInput(totalItems, trackHeightPx, topInsetPx) {
                    detectTapGestures { offset ->
                        appHaptics.tap()
                        lastRequestedIndex = -1
                        scrollToFraction(offset.y)
                        recentlyScrolled = true
                    }
                }
                .pointerInput(totalItems, trackHeightPx, topInsetPx) {
                    detectVerticalDragGestures(
                        onDragStart = { startOffset ->
                            isDragging = true
                            lastRequestedIndex = -1
                            scrollToFraction(startOffset.y)
                            if (!inMagneticDetent) {
                                appHaptics.tap()
                            }
                        },
                        onDragEnd = {
                            isDragging = false
                            inMagneticDetent = false
                            lastRequestedIndex = -1
                        },
                        onDragCancel = {
                            isDragging = false
                            inMagneticDetent = false
                            lastRequestedIndex = -1
                        },
                        onVerticalDrag = { change, _ ->
                            change.consume()
                            scrollToFraction(change.position.y)
                        },
                    )
                },
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val railWidth = 3.dp.toPx()
                val railX = size.width - 7.dp.toPx() - railWidth / 2f
                val trackStartY = topInsetPx + thumbHeightPx / 2f
                val trackSpan = trackHeightPx

                // Subtle vertical rail
                drawRoundRect(
                    color = railColor,
                    topLeft = Offset(railX, topInsetPx),
                    size = Size(railWidth, trackSpan + thumbHeightPx),
                    cornerRadius = CornerRadius(railWidth / 2f, railWidth / 2f),
                )

                // Watched items tick marks
                val tickW = 9.dp.toPx()
                val tickH = 2.dp.toPx()
                val tickX = size.width - 4.dp.toPx() - tickW
                for (frac in markers.watchedFractions) {
                    val y = trackStartY + frac * trackSpan - tickH / 2f
                    drawRoundRect(
                        color = watchedTickColor,
                        topLeft = Offset(tickX, y),
                        size = Size(tickW, tickH),
                        cornerRadius = CornerRadius(tickH / 2f, tickH / 2f),
                    )
                }

                // Highlighted marker for the last-visited item
                markers.lastVisitedFraction?.let { lastFrac ->
                    val detentActive = isDragging && inMagneticDetent
                    val markW = if (detentActive) 16.dp.toPx() else 14.dp.toPx()
                    val markH = if (detentActive) 4.dp.toPx() else 3.5.dp.toPx()
                    val markX = size.width - 3.dp.toPx() - markW
                    val markY = trackStartY + lastFrac * trackSpan - markH / 2f
                    drawRoundRect(
                        color = lastMarkerColor,
                        topLeft = Offset(markX, markY),
                        size = Size(markW, markH),
                        cornerRadius = CornerRadius(markH / 2f, markH / 2f),
                    )
                }

                // Draggable Aurora thumb capsule
                val thumbW = if (isDragging) 8.dp.toPx() else 5.5.dp.toPx()
                val thumbX = size.width - 5.dp.toPx() - thumbW
                val thumbY = topInsetPx + activeFractionProvider() * trackSpan
                drawRoundRect(
                    brush = thumbBrush,
                    topLeft = Offset(thumbX, thumbY),
                    size = Size(thumbW, thumbHeightPx),
                    cornerRadius = CornerRadius(thumbW / 2f, thumbW / 2f),
                )
            }
        }
    }
}

private const val MAGNETIC_DETENT_THRESHOLD = 0.014f
