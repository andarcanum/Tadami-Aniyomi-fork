package eu.kanade.presentation.seasonal.winter.rewind

import android.os.Build
import android.provider.Settings
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.tadami.aurora.R
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private val DustSeeds = floatArrayOf(
    0.05f, 0.14f, 0.94f, 0.20f, 0.07f, 0.76f, 0.92f, 0.68f,
    0.06f, 0.44f, 0.95f, 0.48f, 0.10f, 0.09f, 0.89f, 0.86f,
    0.04f, 0.30f, 0.93f, 0.12f,
)

@Composable
fun rememberRewindReduceMotion(isEInk: Boolean): Boolean {
    val context = LocalContext.current
    val isInspection = LocalInspectionMode.current
    return remember(context, isEInk, isInspection) {
        if (isEInk || isInspection) {
            true
        } else {
            runCatching {
                Settings.Global.getFloat(
                    context.contentResolver,
                    Settings.Global.ANIMATOR_DURATION_SCALE,
                    1f,
                ) == 0f
            }.getOrDefault(false)
        }
    }
}

fun slideKineticKanji(slide: WinterRewindSlideId): String = when (slide) {
    WinterRewindSlideId.COVER -> "物語"
    WinterRewindSlideId.SPECIALIZATION -> "特化"
    WinterRewindSlideId.CHAMPION -> "頂点"
    WinterRewindSlideId.TOP5 -> "五選"
    WinterRewindSlideId.RHYTHM -> "鼓動"
    WinterRewindSlideId.CHARACTER -> "本質"
    WinterRewindSlideId.LICENSE -> "免許"
}

/**
 * Staggered top-to-bottom cascade entrance reading Animatable strictly inside graphicsLayer.
 */
fun Modifier.rewindCascade(
    stepIndex: Int,
    isActivePage: Boolean,
    reduceMotion: Boolean,
    riseDp: Dp = 24.dp,
): Modifier = composed {
    if (reduceMotion) return@composed this
    val progress = remember(stepIndex) { Animatable(if (isActivePage) 1f else 0f) }
    LaunchedEffect(isActivePage, stepIndex) {
        if (isActivePage) {
            progress.snapTo(0f)
            delay(stepIndex * 50L)
            progress.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = 0.78f,
                    stiffness = Spring.StiffnessMediumLow,
                ),
            )
        } else {
            progress.snapTo(0f)
        }
    }
    this.graphicsLayer {
        val p = progress.value
        alpha = p.coerceIn(0f, 1f)
        translationY = (1f - p) * riseDp.toPx()
    }
}

/**
 * Horizontal parallax driven strictly by pager offset inside graphicsLayer (zero recompositions).
 */
fun Modifier.rewindParallax(
    pageOffsetProvider: () -> Float,
    factor: Float,
    reduceMotion: Boolean,
): Modifier = if (reduceMotion) {
    this
} else {
    this.graphicsLayer {
        translationX = -pageOffsetProvider() * factor * size.width
    }
}

/**
 * Smooth vertical micro-float (+/- amplitudeDp) with phase offset; completely skipped on E-Ink / reduceMotion.
 */
fun Modifier.rewindBreathingFloat(
    enabled: Boolean,
    phaseOffsetRad: Float = 0f,
    amplitudeDp: Dp = 3.dp,
    durationMs: Int = 3400,
): Modifier = composed {
    if (!enabled) return@composed this
    val infinite = rememberInfiniteTransition(label = "rewindFloat")
    val phaseState = infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = durationMs, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "rewindFloatPhase",
    )
    this.graphicsLayer {
        translationY = sin(phaseState.value + phaseOffsetRad) * amplitudeDp.toPx()
    }
}

/**
 * Rare diagonal specular sheen sweeping once every ~4.5s inside drawWithContent.
 */
fun Modifier.rewindSpecularSweep(
    enabled: Boolean,
    tint: Color,
    periodMs: Int = 4500,
): Modifier = composed {
    if (!enabled || tint == Color.Transparent) return@composed this
    val infinite = rememberInfiniteTransition(label = "rewindSpecular")
    val progressState = infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = periodMs, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "rewindSpecularProgress",
    )
    this.drawWithContent {
        drawContent()
        // Sweep across during [0.68..0.94] of the cycle, quiet the rest of the time.
        val local = ((progressState.value - 0.68f) / 0.26f)
        if (local in 0f..1f) {
            val w = size.width
            val h = size.height
            val sweepW = w * 0.42f
            val x = -sweepW + (w + sweepW * 2.2f) * local
            val path = Path().apply {
                moveTo(x, 0f)
                lineTo(x + sweepW, 0f)
                lineTo(x + sweepW - h * 0.36f, h)
                lineTo(x - h * 0.36f, h)
                close()
            }
            val bandAlpha = sin(local * PI.toFloat()).coerceIn(0f, 1f)
            drawPath(
                path = path,
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color.Transparent,
                        tint.copy(alpha = tint.alpha * bandAlpha),
                        Color.Transparent,
                    ),
                    startX = x - h * 0.36f,
                    endX = x + sweepW,
                ),
            )
        }
    }
}

/**
 * Tactile spring scale (0.97f) with soft haptic tick and optional rim flash on press.
 */
fun Modifier.rewindTactilePress(
    enabled: Boolean = true,
    reduceMotion: Boolean = false,
    rimFlashColor: Color = Color.Transparent,
    onClick: () -> Unit,
): Modifier = composed {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val haptic = LocalHapticFeedback.current
    val scaleState = animateFloatAsState(
        targetValue = if (pressed && !reduceMotion) 0.97f else 1f,
        animationSpec = spring(dampingRatio = 0.68f, stiffness = Spring.StiffnessMedium),
        label = "rewindPressScale",
    )
    val flashAlphaState = animateFloatAsState(
        targetValue = if (pressed && !reduceMotion && rimFlashColor != Color.Transparent) 0.28f else 0f,
        animationSpec = tween(durationMillis = if (pressed) 70 else 220),
        label = "rewindPressFlash",
    )
    this
        .graphicsLayer {
            val s = scaleState.value
            scaleX = s
            scaleY = s
        }
        .drawWithContent {
            drawContent()
            val fa = flashAlphaState.value
            if (fa > 0.01f) {
                drawRect(color = rimFlashColor.copy(alpha = fa))
            }
        }
        .clickable(
            interactionSource = source,
            indication = null,
            enabled = enabled,
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            },
        )
}

@Composable
fun rememberAnimatedInt(
    target: Int,
    isActive: Boolean,
    reduceMotion: Boolean,
    delayMs: Long = 80L,
    steps: Int = 16,
): Int {
    var displayed by remember(target, reduceMotion) {
        mutableIntStateOf(if (reduceMotion || target <= 0) target else 0)
    }
    LaunchedEffect(target, isActive, reduceMotion) {
        if (reduceMotion || target <= 0) {
            displayed = target
            return@LaunchedEffect
        }
        if (!isActive) {
            displayed = 0
            return@LaunchedEffect
        }
        displayed = 0
        delay(delayMs)
        repeat(steps) { idx ->
            val t = (idx + 1).toFloat() / steps
            val eased = 1f - (1f - t) * (1f - t) * (1f - t)
            displayed = (target * eased).roundToInt()
            delay(26L)
        }
        displayed = target
    }
    return displayed
}

/**
 * Hybrid A+B living multi-layer backdrop:
 * 1. Rich animated per-slide gradient (never dead #000000).
 * 2. Blurred cover-driven ambient bleed (API 31+ true blur, subtle alpha + scrim).
 * 3. Large kinetic kanji + episode watermark shifting at 0.25x parallax.
 * 4. Diagonal OP light beams, subtle corner halftone raster, and sparse drifting gold dust.
 */
@Composable
fun WinterRewindLivingBackdrop(
    slide: WinterRewindSlideId,
    slideNumber: Int,
    coverModel: Any?,
    dominantMedia: WinterRewindMediaKey?,
    palette: WinterRewindPalette,
    pageOffsetProvider: () -> Float,
    isScrolling: Boolean,
    reduceMotion: Boolean,
    modifier: Modifier = Modifier,
) {
    val stage = remember(slide, dominantMedia, palette) {
        resolveSlideStageTheme(slide, dominantMedia, palette)
    }
    val animSpec = if (reduceMotion) tween<Color>(0) else tween(durationMillis = 480, easing = FastOutSlowInEasing)
    val topColor by animateColorAsState(stage.top, animSpec, label = "stageTop")
    val midColor by animateColorAsState(stage.mid, animSpec, label = "stageMid")
    val bottomColor by animateColorAsState(stage.bottom, animSpec, label = "stageBottom")
    val glowPrimary by animateColorAsState(stage.glowPrimary, animSpec, label = "stageGlow1")
    val glowSecondary by animateColorAsState(stage.glowSecondary, animSpec, label = "stageGlow2")

    val animateAmbient = !palette.isEInk && !reduceMotion && !isScrolling
    val ambientClockState: State<Float> = if (animateAmbient) {
        val infinite = rememberInfiniteTransition(label = "rewindAmbient")
        infinite.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 9200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "rewindAmbientPhase",
        )
    } else {
        remember { mutableFloatStateOf(0f) }
    }

    val kanji = remember(slide) { slideKineticKanji(slide) }
    val epLabel = remember(slideNumber) { "0$slideNumber" }
    val fallbackRes = if (palette.isLight || palette.isEInk) {
        R.drawable.winter_rewind_jump_spread
    } else {
        R.drawable.winter_rewind_yorknew_eyes
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .drawBehind {
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(topColor, midColor, bottomColor),
                    ),
                )
                if (!palette.isEInk) {
                    val phase = ambientClockState.value
                    val driftX = sin(phase) * size.width * 0.04f
                    val driftY = cos(phase) * size.height * 0.025f
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(glowPrimary, Color.Transparent),
                            center = Offset(size.width * 0.50f + driftX, size.height * 0.24f + driftY),
                            radius = size.width * 0.88f,
                        ),
                        radius = size.width * 0.88f,
                        center = Offset(size.width * 0.50f + driftX, size.height * 0.24f + driftY),
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(glowSecondary, Color.Transparent),
                            center = Offset(size.width * 0.82f - driftX, size.height * 0.78f - driftY),
                            radius = size.width * 0.72f,
                        ),
                        radius = size.width * 0.72f,
                        center = Offset(size.width * 0.82f - driftX, size.height * 0.78f - driftY),
                    )
                }
            },
    ) {
        if (!palette.isEInk && stage.bleedAlpha > 0f) {
            val bleedMod = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    alpha = stage.bleedAlpha
                    scaleX = 1.18f
                    scaleY = 1.18f
                    if (!reduceMotion) {
                        translationX = -pageOffsetProvider() * 0.14f * size.width
                    }
                }
                .then(if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Modifier.blur(26.dp) else Modifier)
            AsyncImage(
                model = coverModel ?: fallbackRes,
                placeholder = painterResource(fallbackRes),
                error = painterResource(fallbackRes),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = bleedMod,
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawBehind {
                        drawRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(stage.scrimTop, Color.Transparent, stage.scrimBottom),
                            ),
                        )
                    },
            )
        }

        // Diagonal OP light beams + subtle corner manga halftone + gentle golden dust motes
        if (!palette.isEInk) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithCache {
                        val w = size.width
                        val h = size.height
                        val beam1 = Path().apply {
                            moveTo(w * 0.12f, 0f)
                            lineTo(w * 0.34f, 0f)
                            lineTo(w * 0.04f, h)
                            lineTo(-w * 0.18f, h)
                            close()
                        }
                        val beam2 = Path().apply {
                            moveTo(w * 0.68f, 0f)
                            lineTo(w * 0.84f, 0f)
                            lineTo(w * 0.56f, h)
                            lineTo(w * 0.40f, h)
                            close()
                        }
                        val step = 11.dp.toPx()
                        val dotR = 1.3.dp.toPx()
                        val topRightDots = buildList {
                            for (row in 0..8) {
                                for (col in 0..8) {
                                    val dx = w - (col + 0.5f) * step
                                    val dy = (row + 0.5f) * step
                                    val fade = (1f - (row + col) / 14f).coerceIn(0f, 1f)
                                    if (fade > 0.08f) add(Triple(dx, dy, fade))
                                }
                            }
                        }
                        val bottomLeftDots = buildList {
                            for (row in 0..7) {
                                for (col in 0..7) {
                                    val dx = (col + 0.5f) * step
                                    val dy = h - (row + 0.5f) * step
                                    val fade = (1f - (row + col) / 12f).coerceIn(0f, 1f)
                                    if (fade > 0.08f) add(Triple(dx, dy, fade))
                                }
                            }
                        }
                        onDrawBehind {
                            drawPath(
                                path = beam1,
                                brush = Brush.verticalGradient(listOf(stage.beamTint, Color.Transparent)),
                            )
                            drawPath(
                                path = beam2,
                                brush = Brush.verticalGradient(
                                    listOf(Color.Transparent, stage.beamTint, Color.Transparent),
                                ),
                            )
                            topRightDots.forEach { (x, y, fade) ->
                                drawCircle(
                                    color = stage.dotTint.copy(alpha = stage.dotTint.alpha * fade),
                                    radius = dotR,
                                    center = Offset(x, y),
                                )
                            }
                            bottomLeftDots.forEach { (x, y, fade) ->
                                drawCircle(
                                    color = stage.dotTint.copy(alpha = stage.dotTint.alpha * fade),
                                    radius = dotR,
                                    center = Offset(x, y),
                                )
                            }
                            if (!reduceMotion) {
                                val clock = ambientClockState.value
                                for (i in 0 until 10) {
                                    val bx = DustSeeds[i * 2] * w
                                    val by = DustSeeds[i * 2 + 1] * h
                                    val phase = clock + i * 0.9f
                                    val dy = sin(phase) * 10.dp.toPx()
                                    val dx = cos(phase * 0.7f) * 5.dp.toPx()
                                    val a = (0.30f + 0.45f * (0.5f + 0.5f * sin(phase * 1.4f)))
                                    val r = (1.6f + (i % 3) * 0.7f).dp.toPx()
                                    drawCircle(
                                        color = stage.dustTint.copy(alpha = stage.dustTint.alpha * a),
                                        radius = r,
                                        center = Offset(bx + dx, by + dy),
                                    )
                                }
                            }
                        }
                    },
            )

            // Large semi-transparent kinetic kanji + EP watermark at 0.25x parallax
            Text(
                text = kanji,
                color = stage.kanjiColor,
                fontSize = 112.sp,
                fontWeight = FontWeight.Black,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 84.dp, end = 6.dp)
                    .graphicsLayer {
                        if (!reduceMotion) {
                            translationX = -pageOffsetProvider() * 0.25f * size.width
                        }
                    },
            )
            Text(
                text = epLabel,
                color = stage.kanjiColor.copy(alpha = stage.kanjiColor.alpha * 0.7f),
                fontSize = 96.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = (-4).sp,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(bottom = 86.dp, start = 8.dp)
                    .graphicsLayer {
                        if (!reduceMotion) {
                            translationX = -pageOffsetProvider() * 0.25f * size.width
                        }
                    },
            )
        }
    }
}
