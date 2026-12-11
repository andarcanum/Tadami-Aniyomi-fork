package eu.kanade.tachiyomi.ui.reels.components

import android.os.SystemClock
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import eu.kanade.presentation.theme.AuroraTheme
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun ReelsProgressBar(
    progressState: State<Float>,
    durationSec: Float,
    onSeek: (Float) -> Unit,
    onScrubPreview: ((Float) -> Unit)? = null,
    onScrubStart: () -> Unit = {},
    onScrubStateChange: ((ReelsScrubUiState) -> Unit)? = null,
    externalScrubFraction: Float? = null,
    chromeVisible: Boolean = true,
    bufferFraction: Float = 0f,
    bufferFractionState: State<Float>? = null,
    posterUrl: String? = null,
    fineScrubEnabled: Boolean = true,
    isBuffering: Boolean = false,
    playbackSpeed: Float = 1f,
    isIncognito: Boolean = false,
    isPaused: Boolean = false,
    modifier: Modifier = Modifier,
) {
    var isDragging by remember { mutableStateOf(false) }
    var dragProgress by remember { mutableFloatStateOf(0f) }
    var barWidthPx by remember { mutableFloatStateOf(1f) }
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val fineEnterLiftPx = with(density) { 32.dp.toPx() }
    val fineExitLiftPx = with(density) { 10.dp.toPx() }
    val currentOnSeek by rememberUpdatedState(onSeek)
    val currentOnScrubPreview by rememberUpdatedState(onScrubPreview)
    val currentOnScrubStart by rememberUpdatedState(onScrubStart)
    val currentOnScrubStateChange by rememberUpdatedState(onScrubStateChange)
    val currentDurationSec by rememberUpdatedState(durationSec)
    val currentFineScrubEnabled by rememberUpdatedState(fineScrubEnabled)

    val colors = AuroraTheme.colors
    val isEInk = colors.isEInk
    val accentColor = colors.accent
    val textPrimaryColor = colors.textPrimary
    val textSecondaryColor = colors.textSecondary
    val dividerColor = colors.divider
    val surfaceColor = colors.surface

    val effectiveDragging = isDragging || externalScrubFraction != null
    val isScrubbing = effectiveDragging
    val hasSpeedAccent = abs(playbackSpeed - 1f) > 0.05f && !effectiveDragging
    val barHeight by animateDpAsState(
        targetValue = when {
            effectiveDragging -> 6.dp
            chromeVisible -> 4.dp
            hasSpeedAccent -> 3.dp
            else -> 2.dp
        },
        animationSpec = if (isEInk) snap() else tween(durationMillis = 150),
        label = "progress_bar_height",
    )

    // Mount the buffering shimmer transition strictly while actively buffering on non-E-Ink displays.
    val showBufferingShimmer = isBuffering && !isEInk && !effectiveDragging
    val shimmerSweepState: State<Float>? = if (showBufferingShimmer) {
        val transition = rememberInfiniteTransition(label = "reels_hairline_buffering")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "reels_hairline_shimmer_sweep",
        )
    } else {
        null
    }
    val shimmerColors = remember(accentColor) {
        listOf(
            accentColor.copy(alpha = 0f),
            accentColor,
            Color.White.copy(alpha = 0.85f),
            accentColor.copy(alpha = 0f),
        )
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            // 48dp interactive height (invisible — the track anchors to the bottom edge);
            // keeps the gesture area above the a11y minimum without changing the visuals.
            .height(48.dp)
            .onSizeChanged { barWidthPx = it.width.toFloat().coerceAtLeast(1f) }
            .pointerInput(fineEnterLiftPx, fineExitLiftPx) {
                // One recognizer arbitrates tap-seek, horizontal scrub and the vertical pager:
                // competing detectors used to commit a seek even after the scroll consumed the
                // press (tryAwaitRelease() returned false and its result was ignored).
                // Once horizontal scrub locks, ReelsFineScrubController handles pull-up fine mode.
                val gesture = ReelsScrubGesture(touchSlop = viewConfiguration.touchSlop)
                val fineController = ReelsFineScrubController(
                    fineEnterLiftPx = fineEnterLiftPx,
                    fineExitLiftPx = fineExitLiftPx,
                )
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    // Own the down so the page-level tap does not also toggle playback; the
                    // pager still tracks it and takes over once the movement turns vertical.
                    down.consume()
                    val startProgress = progressState.value.coerceIn(0f, 1f)
                    gesture.start(down.position.x, barWidthPx)
                    isDragging = true
                    dragProgress = gesture.progress
                    currentOnScrubStart()
                    currentOnScrubStateChange?.invoke(
                        ReelsScrubUiState(
                            isActive = true,
                            progress = gesture.progress,
                            startProgress = startProgress,
                            isFineMode = false,
                            fromScreenGesture = false,
                            barWidthPx = barWidthPx,
                        ),
                    )
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    var fineStarted = false
                    var lastLiveSeekAtMs = 0L
                    var lastFineTickSec = (gesture.progress * currentDurationSec).roundToInt()
                    try {
                        while (true) {
                            val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) break
                            val delta = change.positionChange()
                            val outcome = gesture.move(delta.x, delta.y, consumedByOther = change.isConsumed)
                            if (outcome == ReelsScrubOutcome.Cancelled) {
                                fineController.cancel()
                                break
                            }
                            if (outcome == ReelsScrubOutcome.Owned) {
                                change.consume()
                                if (!fineStarted) {
                                    fineStarted = true
                                    fineController.start(
                                        initialProgress = gesture.progress,
                                        barWidthPx = barWidthPx,
                                        durationSec = currentDurationSec,
                                        startProgress = startProgress,
                                    )
                                    lastFineTickSec = (fineController.progress * currentDurationSec).roundToInt()
                                } else {
                                    val modeToggled = fineController.move(
                                        dx = delta.x,
                                        dy = delta.y,
                                        allowFineMode = currentFineScrubEnabled,
                                    )
                                    if (modeToggled) {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        lastFineTickSec = (fineController.progress * currentDurationSec).roundToInt()
                                    }
                                    if (fineController.isFineMode && currentDurationSec > 0f) {
                                        val tickSec = (fineController.progress * currentDurationSec).roundToInt()
                                        if (tickSec != lastFineTickSec) {
                                            lastFineTickSec = tickSec
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                    }
                                }
                            }
                            val effectiveProgress = if (fineStarted) fineController.progress else gesture.progress
                            dragProgress = effectiveProgress
                            isDragging = gesture.isActive
                            if (gesture.isActive) {
                                currentOnScrubStateChange?.invoke(
                                    ReelsScrubUiState(
                                        isActive = true,
                                        progress = effectiveProgress,
                                        startProgress = startProgress,
                                        isFineMode = fineController.isFineMode,
                                        fromScreenGesture = false,
                                        barWidthPx = barWidthPx,
                                    ),
                                )
                            }
                            if (outcome == ReelsScrubOutcome.Owned) {
                                val now = SystemClock.elapsedRealtime()
                                if (now - lastLiveSeekAtMs >= LIVE_SCRUB_THROTTLE_MS) {
                                    lastLiveSeekAtMs = now
                                    currentOnScrubPreview?.invoke(effectiveProgress)
                                }
                            }
                        }
                        gesture.end()?.let { gestureTarget ->
                            val target = if (fineStarted) {
                                fineController.end() ?: gestureTarget
                            } else {
                                gestureTarget
                            }
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            currentOnSeek(target)
                        }
                    } finally {
                        fineController.cancel()
                        isDragging = false
                        currentOnScrubStateChange?.invoke(ReelsScrubUiState())
                    }
                }
            },
        contentAlignment = Alignment.BottomCenter,
    ) {
        // Compact Time Badge visible only when paused or actively scrubbing so normal playback
        // keeps the cinema frame clean. Recomposes at most once per second (integer-second derivedStateOf).
        AnimatedVisibility(
            visible = (isPaused || isScrubbing) && durationSec > 0f,
            enter = if (isEInk) EnterTransition.None else fadeIn() + slideInVertically { it },
            exit = if (isEInk) ExitTransition.None else fadeOut() + slideOutVertically { it },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(bottom = 12.dp, end = 12.dp),
        ) {
            ReelsProgressTimeBadge(
                progressState = progressState,
                isDragging = isDragging,
                dragProgress = dragProgress,
                externalScrubFraction = externalScrubFraction,
                durationSec = durationSec,
            )
        }

        // Preview card is rendered unclipped by ReelsScrubPreviewOverlay in ReelsVideoPage.
        // Draw-phase track: reads progressState and bufferFractionState strictly in DrawScope
        // so playback progress updates cause zero Compose recompositions or layout passes.
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(barHeight)
                // TalkBack: expose the scrubber on the leaf Canvas and read progressState.value
                // inside semantics so playback ticks never recompose the parent Composable.
                .semantics {
                    val raw = when {
                        isDragging -> dragProgress
                        externalScrubFraction != null -> externalScrubFraction.coerceIn(0f, 1f)
                        else -> progressState.value.coerceIn(0f, 1f)
                    }
                    val quantized = (raw * 100f).roundToInt() / 100f
                    progressBarRangeInfo = ProgressBarRangeInfo(quantized, 0f..1f)
                    setProgress { target: Float ->
                        currentOnSeek(target.coerceIn(0f, 1f))
                        true
                    }
                },
        ) {
            val corner = CornerRadius(size.height / 2f, size.height / 2f)
            val trackAlpha = if (chromeVisible || effectiveDragging) 0.22f else 0.14f
            val fillAlpha = if (isEInk) {
                1f
            } else if (chromeVisible || effectiveDragging) {
                1f
            } else {
                0.78f
            }
            val indicatorColor = if (isEInk) textPrimaryColor else accentColor

            // Base Track
            drawRoundRect(
                color = if (isEInk) dividerColor else Color.White.copy(alpha = trackAlpha),
                cornerRadius = corner,
            )

            val dashWidthPx = 6.dp.toPx()
            val dashGapPx = 3.dp.toPx()
            val dashStepPx = dashWidthPx + dashGapPx
            val incognitoMotifEndPx = 3f * dashStepPx

            // Buffered Progress Fill
            val effectiveBufferFraction = (bufferFractionState?.value ?: bufferFraction).coerceIn(0f, 1f)
            if (effectiveBufferFraction > 0f) {
                val bufferWidth = size.width * effectiveBufferFraction
                val bufferStart = if (isIncognito) incognitoMotifEndPx else 0f
                if (bufferWidth > bufferStart) {
                    drawRoundRect(
                        color = if (isEInk) {
                            textSecondaryColor
                        } else {
                            Color.White.copy(alpha = if (chromeVisible || effectiveDragging) 0.35f else 0.22f)
                        },
                        topLeft = Offset(bufferStart, 0f),
                        size = Size(bufferWidth - bufferStart, size.height),
                        cornerRadius = corner,
                    )
                }
            }

            // Active Progress Fill (using dynamic Aurora Theme Accent or E-Ink textPrimary)
            val currentFraction = when {
                isDragging -> dragProgress
                externalScrubFraction != null -> externalScrubFraction.coerceIn(0f, 1f)
                else -> progressState.value.coerceIn(0f, 1f)
            }
            val progressWidth = size.width * currentFraction
            val activeFillColor = indicatorColor.copy(alpha = fillAlpha)
            if (isIncognito) {
                // Quiet, always-honest leading dash motif indicating history/likes are suppressed.
                for (i in 0 until 3) {
                    val dashStart = i * dashStepPx
                    if (dashStart + dashWidthPx <= size.width) {
                        drawRoundRect(
                            color = activeFillColor,
                            topLeft = Offset(dashStart, 0f),
                            size = Size(dashWidthPx, size.height),
                            cornerRadius = corner,
                        )
                    }
                }
                if (progressWidth > incognitoMotifEndPx) {
                    drawRoundRect(
                        color = activeFillColor,
                        topLeft = Offset(incognitoMotifEndPx, 0f),
                        size = Size(progressWidth - incognitoMotifEndPx, size.height),
                        cornerRadius = corner,
                    )
                }
            } else if (progressWidth > 0f) {
                drawRoundRect(
                    color = activeFillColor,
                    size = Size(progressWidth, size.height),
                    cornerRadius = corner,
                )
            }

            // Buffering Shimmer Pulse (draw-phase only; never mounted when idle or on E-Ink)
            val sweep = shimmerSweepState?.value
            if (sweep != null && size.width > 0f) {
                val pulseWidth = (size.width * 0.28f).coerceAtLeast(48.dp.toPx())
                val pulseStart = -pulseWidth + sweep * (size.width + pulseWidth)
                val pulseEnd = pulseStart + pulseWidth
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        colors = shimmerColors,
                        startX = pulseStart,
                        endX = pulseEnd,
                    ),
                    cornerRadius = corner,
                )
            }

            // Playback Speed Accent: 2 crisp micro-chevrons right ahead of the playhead tip
            if (hasSpeedAccent && size.width > 0f) {
                val chevronW = 2.5.dp.toPx()
                val chevronHalfH = 2.dp.toPx()
                val chevronGap = 1.5.dp.toPx()
                val strokeW = 1.25.dp.toPx()
                val totalChevronW = chevronW * 2f + chevronGap
                val leadOffset = 4.dp.toPx()
                val anchorX = if (isIncognito) {
                    maxOf(progressWidth, incognitoMotifEndPx - dashGapPx)
                } else {
                    progressWidth
                }
                val startX = anchorX + leadOffset
                if (startX + totalChevronW <= size.width) {
                    val centerY = size.height / 2f
                    val isFast = playbackSpeed > 1f
                    for (i in 0 until 2) {
                        val x = startX + i * (chevronW + chevronGap)
                        if (isFast) {
                            drawLine(
                                color = activeFillColor,
                                start = Offset(x, centerY - chevronHalfH),
                                end = Offset(x + chevronW, centerY),
                                strokeWidth = strokeW,
                                cap = StrokeCap.Round,
                            )
                            drawLine(
                                color = activeFillColor,
                                start = Offset(x, centerY + chevronHalfH),
                                end = Offset(x + chevronW, centerY),
                                strokeWidth = strokeW,
                                cap = StrokeCap.Round,
                            )
                        } else {
                            drawLine(
                                color = activeFillColor,
                                start = Offset(x + chevronW, centerY - chevronHalfH),
                                end = Offset(x, centerY),
                                strokeWidth = strokeW,
                                cap = StrokeCap.Round,
                            )
                            drawLine(
                                color = activeFillColor,
                                start = Offset(x + chevronW, centerY + chevronHalfH),
                                end = Offset(x, centerY),
                                strokeWidth = strokeW,
                                cap = StrokeCap.Round,
                            )
                        }
                    }
                }
            }

            // Scrubber Thumb on Drag
            if (effectiveDragging) {
                val thumbRadius = 7.dp.toPx()
                val strokeWidth = 2.5.dp.toPx()
                val centerX = progressWidth
                    .coerceIn(thumbRadius, (size.width - thumbRadius).coerceAtLeast(thumbRadius))
                val center = Offset(centerX, size.height / 2f)
                drawCircle(
                    color = if (isEInk) surfaceColor else Color.White,
                    radius = thumbRadius,
                    center = center,
                )
                drawCircle(
                    color = indicatorColor,
                    radius = (thumbRadius - strokeWidth / 2f).coerceAtLeast(0f),
                    center = center,
                    style = Stroke(width = strokeWidth),
                )
            }
        }
    }
}

@Composable
private fun ReelsProgressTimeBadge(
    progressState: State<Float>,
    isDragging: Boolean,
    dragProgress: Float,
    externalScrubFraction: Float?,
    durationSec: Float,
) {
    val totalSec = durationSec.coerceAtLeast(0f).roundToInt()
    val currentSec by remember(durationSec, isDragging, externalScrubFraction) {
        derivedStateOf {
            val frac = when {
                isDragging -> dragProgress
                externalScrubFraction != null -> externalScrubFraction.coerceIn(0f, 1f)
                else -> progressState.value.coerceIn(0f, 1f)
            }
            (frac * durationSec).coerceAtLeast(0f).roundToInt()
        }
    }
    val colors = AuroraTheme.colors
    val isEInk = colors.isEInk
    val timeText = "${formatSeconds(currentSec)} / ${formatSeconds(totalSec)}"
    if (isEInk) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(colors.surface)
                .border(
                    width = 1.dp,
                    color = colors.textPrimary,
                    shape = RoundedCornerShape(8.dp),
                )
                .padding(horizontal = 8.dp, vertical = 3.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = timeText,
                color = colors.textPrimary,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                style = TextStyle(fontFeatureSettings = "tnum"),
            )
        }
    } else {
        Text(
            text = timeText,
            color = Color.White.copy(alpha = 0.78f),
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            style = TextStyle(
                fontFeatureSettings = "tnum",
                shadow = Shadow(
                    color = Color.Black.copy(alpha = 0.70f),
                    offset = Offset(0f, 1f),
                    blurRadius = 4f,
                ),
            ),
        )
    }
}

private const val LIVE_SCRUB_THROTTLE_MS = 90L

private fun formatSeconds(totalSeconds: Int): String {
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return "%02d:%02d".format(Locale.getDefault(), minutes, seconds)
}

internal enum class ReelsScrubOutcome { Pending, Owned, Cancelled }

/**
 * Axis arbitration for the scrubber. A press seeks only when it ends on the bar (tap) or
 * turns into a horizontal drag; a vertical move hands the gesture to the pager and must
 * never commit the progress sampled at the down point.
 */
internal class ReelsScrubGesture(private val touchSlop: Float) {
    private var widthPx = 1f
    private var totalDx = 0f
    private var totalDy = 0f
    private var horizontal = false
    private var cancelled = false

    var isActive: Boolean = false
        private set
    var progress: Float = 0f
        private set

    fun start(x: Float, width: Float) {
        widthPx = width.coerceAtLeast(1f)
        progress = (x / widthPx).coerceIn(0f, 1f)
        totalDx = 0f
        totalDy = 0f
        horizontal = false
        cancelled = false
        isActive = true
    }

    fun move(dx: Float, dy: Float, consumedByOther: Boolean): ReelsScrubOutcome {
        if (!isActive) return ReelsScrubOutcome.Cancelled
        if (!horizontal && consumedByOther) return cancel()
        if (!horizontal) {
            totalDx += dx
            totalDy += dy
            if (abs(totalDy) > touchSlop && abs(totalDy) > abs(totalDx)) return cancel()
            if (abs(totalDx) <= touchSlop || abs(totalDx) < abs(totalDy)) {
                return ReelsScrubOutcome.Pending
            }
            horizontal = true
            // Include the travel accumulated before the axis was known.
            progress = (progress + totalDx / widthPx).coerceIn(0f, 1f)
            return ReelsScrubOutcome.Owned
        }
        progress = (progress + dx / widthPx).coerceIn(0f, 1f)
        return ReelsScrubOutcome.Owned
    }

    /** Returns the fraction to commit, or null when the gesture was cancelled. */
    fun end(): Float? {
        if (!isActive || cancelled) return null
        isActive = false
        return progress
    }

    private fun cancel(): ReelsScrubOutcome {
        cancelled = true
        isActive = false
        return ReelsScrubOutcome.Cancelled
    }
}
