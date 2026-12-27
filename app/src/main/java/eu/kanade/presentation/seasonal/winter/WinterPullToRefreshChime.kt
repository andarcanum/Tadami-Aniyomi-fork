package eu.kanade.presentation.seasonal.winter

import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.presentation.theme.AuroraColors
import eu.kanade.presentation.theme.AuroraTheme
import kotlinx.coroutines.delay
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import kotlin.math.sin

private const val CHIME_FRAME_INTERVAL_MS = 33L
private const val CHIME_RIPPLE_DURATION_MS = 420
private const val CHIME_TWO_PI = 6.2831855f

/**
 * Whether the Furin pull-to-refresh indicator should replace the stock M3 indicator.
 * Off-season, hidden/special backgrounds, static-off and E-Ink always keep the stock UI.
 */
fun isWinterChimeActive(winterState: WinterSeasonState, isEInk: Boolean): Boolean {
    return !isEInk &&
        winterState.seasonalEnabled &&
        winterState.act != WinterAct.OFF &&
        !winterState.suppressAtmosphere &&
        winterState.renderTier != WinterRenderTier.OFF
}

/**
 * Brass Furin pull-to-refresh indicator for [PullRefresh]'s `indicator` slot.
 *
 * Draws a delicate brass catenary cord with hanging crystals and a translucent
 * frosted-glass Furin wind-chime: brass clapper, crimson Tanzaku strip ("27" in Act II)
 * and a threshold chime ripple when the pull crosses the refresh threshold.
 *
 * Strictly 0 FPS when `state.distanceFraction <= 0f && !isRefreshing`: the composable
 * returns before any animation state or [LaunchedEffect] is created, and the 30 FPS
 * swing loop only exists while the user is pulling or a refresh is running. On E-Ink,
 * off-season or when suppressed it falls back to the stock M3 indicator.
 */
@Composable
fun BoxScope.WinterPullToRefreshChime(
    state: PullToRefreshState,
    isRefreshing: Boolean,
    modifier: Modifier = Modifier,
    indicatorPadding: PaddingValues = PaddingValues(0.dp),
    winterState: WinterSeasonState = LocalWinterSeasonState.current,
    colors: AuroraColors = AuroraTheme.colors,
) {
    if (!isWinterChimeActive(winterState, colors.isEInk)) {
        PullToRefreshDefaults.Indicator(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(indicatorPadding),
            isRefreshing = isRefreshing,
            state = state,
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }

    val pull = state.distanceFraction.coerceAtLeast(0f)
    val visible = isRefreshing || pull > 0.001f
    if (!visible) return

    val fraction = if (isRefreshing) 1f else pull.coerceIn(0f, 1.35f)
    val reveal = if (isRefreshing) 1f else ((pull - 0.02f) / 0.42f).coerceIn(0f, 1f)
    val rippleTrigger = isRefreshing || pull >= 1f

    var phase by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(visible) {
        if (!visible) return@LaunchedEffect
        var lastMillis = SystemClock.uptimeMillis()
        while (true) {
            val now = SystemClock.uptimeMillis()
            phase = (phase + (now - lastMillis).coerceIn(0L, 100L) / 1000f) % 1000f
            lastMillis = now
            delay(CHIME_FRAME_INTERVAL_MS)
        }
    }

    val ripple = remember { Animatable(0f) }
    LaunchedEffect(rippleTrigger) {
        if (rippleTrigger) {
            ripple.snapTo(0f)
            ripple.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = CHIME_RIPPLE_DURATION_MS, easing = LinearEasing),
            )
        } else {
            ripple.snapTo(0f)
        }
    }

    val activeTimbre = remember {
        val raw = runCatching { Injekt.get<UiPreferences>().winterSecretChimeTimbre().get() }.getOrNull()
        WinterChimeTimbre.fromId(raw)
    }
    val gold = when (activeTimbre) {
        WinterChimeTimbre.CRYSTAL -> Color(0xFFE9C36F)
        WinterChimeTimbre.BELL -> Color(0xFFF0CF7A)
        WinterChimeTimbre.HEARTH -> Color(0xFFF2A45A)
    }
    val goldLight = when (activeTimbre) {
        WinterChimeTimbre.CRYSTAL -> Color(0xFFFFE9B0)
        WinterChimeTimbre.BELL -> Color(0xFFFFF4C8)
        WinterChimeTimbre.HEARTH -> Color(0xFFFFD8A8)
    }
    val goldDark = when (activeTimbre) {
        WinterChimeTimbre.CRYSTAL -> Color(0xFF9A7436)
        WinterChimeTimbre.BELL -> Color(0xFF8C6B2C)
        WinterChimeTimbre.HEARTH -> Color(0xFF8E4D22)
    }
    val crimson = Color(0xFFB5122B)
    val crimsonDark = Color(0xFF7C0C1C)
    val glass = when (activeTimbre) {
        WinterChimeTimbre.CRYSTAL -> Color(0xFFD7ECFF)
        WinterChimeTimbre.BELL -> Color(0xFFF5EFE0)
        WinterChimeTimbre.HEARTH -> Color(0xFFFFE6CC)
    }
    val textMeasurer = rememberTextMeasurer()
    val digitLayouts = remember(textMeasurer) {
        listOf("2", "7").map { digit ->
            textMeasurer.measure(
                text = digit,
                style = TextStyle(
                    color = goldLight,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Serif,
                ),
                maxLines = 1,
                softWrap = false,
            )
        }
    }
    val showTanzakuYear = winterState.act == WinterAct.ACT2_NEW_YEARS_EVE

    Box(
        modifier = modifier
            .align(Alignment.TopCenter)
            .padding(indicatorPadding)
            .size(width = 132.dp, height = 112.dp),
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val width = size.width
            val height = size.height
            if (width <= 0f || height <= 0f) return@Canvas
            val u = 1.dp.toPx()
            val cx = width / 2f
            val revealScale = 0.82f + 0.18f * reveal
            val totalAlpha = reveal.coerceIn(0f, 1f)
            if (totalAlpha <= 0.01f) return@Canvas

            val rippleValue = ripple.value
            if (rippleValue > 0f && rippleValue < 1f) {
                val rippleCenter = Offset(cx, 48f * u)
                when (activeTimbre) {
                    WinterChimeTimbre.CRYSTAL -> {
                        val ringRadius = (18f + rippleValue * 22f) * u
                        val ringAlpha = (1f - rippleValue) * 0.55f
                        drawCircle(
                            color = glass,
                            radius = ringRadius,
                            center = rippleCenter,
                            alpha = ringAlpha,
                            style = Stroke(width = 1.2f * u),
                        )
                        drawCircle(
                            color = goldLight,
                            radius = ringRadius * 0.72f,
                            center = rippleCenter,
                            alpha = ringAlpha * 0.65f,
                            style = Stroke(width = 0.9f * u),
                        )
                    }
                    WinterChimeTimbre.BELL -> {
                        val slow = rippleValue * rippleValue
                        val haloR = (16f + rippleValue * 34f) * u
                        drawCircle(
                            color = gold,
                            radius = haloR,
                            center = rippleCenter,
                            alpha = (1f - slow) * 0.45f,
                            style = Stroke(width = 2.0f * u),
                        )
                        drawCircle(
                            color = goldLight,
                            radius = haloR * 0.62f,
                            center = rippleCenter,
                            alpha = (1f - rippleValue) * 0.35f,
                            style = Stroke(width = 1.2f * u),
                        )
                    }
                    WinterChimeTimbre.HEARTH -> {
                        val sparkAlpha = (1f - rippleValue) * 0.85f
                        val angles = floatArrayOf(-1.1f, -0.55f, 0f, 0.55f, 1.1f)
                        angles.forEachIndexed { i, ang ->
                            val sx = cx + kotlin.math.sin(ang) * (14f + rippleValue * 26f) * u
                            val sy = (48f - rippleValue * (22f + (i % 3) * 8f)) * u
                            drawCircle(
                                color = if (i % 2 == 0) Color(0xFFFFB25A) else goldLight,
                                radius = (2.2f - rippleValue * 1.1f).coerceAtLeast(0.6f) * u,
                                center = Offset(sx, sy),
                                alpha = sparkAlpha,
                            )
                        }
                    }
                }
            }

            val anchorY = 6f * u
            val cordLeft = Offset(cx - 54f * u, anchorY)
            val cordRight = Offset(cx + 54f * u, anchorY)
            val sag = (22f + 10f * fraction) * u
            val cordControl = Offset(cx, anchorY + sag * 2f)
            val cordLow = Offset(cx, anchorY + sag)

            scale(scaleX = revealScale, scaleY = revealScale, pivot = Offset(cx, 0f)) {
                val cordBrush = Brush.horizontalGradient(
                    colors = listOf(goldDark, goldLight, gold, goldLight, goldDark),
                    startX = cordLeft.x,
                    endX = cordRight.x,
                )
                val cord = Path().apply {
                    moveTo(cordLeft.x, cordLeft.y)
                    quadraticTo(cordControl.x, cordControl.y, cordRight.x, cordRight.y)
                }
                drawPath(cord, brush = cordBrush, style = Stroke(width = 1.6f * u, cap = StrokeCap.Round))
                drawCircle(color = gold, radius = 2f * u, center = cordLeft)
                drawCircle(color = goldLight, radius = 1.4f * u, center = cordLeft)
                drawCircle(color = gold, radius = 2f * u, center = cordRight)
                drawCircle(color = goldLight, radius = 1.4f * u, center = cordRight)

                // Hanging crystals along the catenary cord.
                val hangingCrystals = listOf(
                    0.2f to 10f,
                    0.8f to 10f,
                    0.34f to 7f,
                    0.66f to 7f,
                )
                hangingCrystals.forEachIndexed { index, (t, drop) ->
                    val attach = quadraticPoint(cordLeft, cordControl, cordRight, t)
                    val swingDegrees = sin(phase * 2f * CHIME_TWO_PI * 0.55f + index * 1.3f) * (4f + 4f * fraction)
                    rotate(degrees = swingDegrees, pivot = attach) {
                        val tip = Offset(attach.x, attach.y + drop * u)
                        drawLine(
                            color = gold.copy(alpha = 0.85f),
                            start = attach,
                            end = tip,
                            strokeWidth = 0.9f * u,
                            cap = StrokeCap.Round,
                        )
                        val center = Offset(tip.x, tip.y + 4f * u)
                        val diamond = Path().apply {
                            moveTo(center.x, center.y - 4.5f * u)
                            lineTo(center.x + 3f * u, center.y)
                            lineTo(center.x, center.y + 4.5f * u)
                            lineTo(center.x - 3f * u, center.y)
                            close()
                        }
                        drawPath(
                            path = diamond,
                            brush = Brush.verticalGradient(
                                colors = listOf(Color.White.copy(alpha = 0.88f), glass.copy(alpha = 0.65f)),
                                startY = center.y - 4.5f * u,
                                endY = center.y + 4.5f * u,
                            ),
                        )
                        drawPath(
                            path = diamond,
                            color = Color.White.copy(alpha = 0.7f),
                            style = Stroke(width = 0.7f * u),
                        )
                    }
                }

                // Translucent frosted-glass Furin, threaded from the cord's lowest point.
                val swingDegrees = sin(phase * CHIME_TWO_PI / 1.7f) * (2.5f + 4f * fraction)
                rotate(degrees = swingDegrees, pivot = cordLow) {
                    val bellTopY = cordLow.y + 5f * u
                    val rimY = bellTopY + 24f * u
                    val bellHalfWidth = 15f * u

                    drawLine(
                        color = gold.copy(alpha = 0.9f),
                        start = cordLow,
                        end = Offset(cx, bellTopY),
                        strokeWidth = 1f * u,
                        cap = StrokeCap.Round,
                    )

                    val dome = Path().apply {
                        moveTo(cx - bellHalfWidth, rimY)
                        cubicTo(
                            cx - bellHalfWidth - 1f * u,
                            rimY - 15f * u,
                            cx - 9f * u,
                            bellTopY + 3f * u,
                            cx,
                            bellTopY,
                        )
                        cubicTo(
                            cx + 9f * u,
                            bellTopY + 3f * u,
                            cx + bellHalfWidth + 1f * u,
                            rimY - 15f * u,
                            cx + bellHalfWidth,
                            rimY,
                        )
                        close()
                    }
                    drawPath(
                        path = dome,
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                glass.copy(alpha = 0.48f),
                                glass.copy(alpha = 0.22f),
                                Color(0xFF8FBFEA).copy(alpha = 0.40f),
                            ),
                            startY = bellTopY,
                            endY = rimY,
                        ),
                    )
                    drawPath(
                        path = dome,
                        color = Color.White.copy(alpha = 0.74f),
                        style = Stroke(width = 1.2f * u),
                    )
                    drawOval(
                        color = Color.White.copy(alpha = 0.55f),
                        topLeft = Offset(cx - bellHalfWidth, rimY - 2.2f * u),
                        size = Size(bellHalfWidth * 2f, 4.4f * u),
                        style = Stroke(width = 1.1f * u),
                    )
                    val highlight = Path().apply {
                        moveTo(cx - 9f * u, bellTopY + 8f * u)
                        quadraticTo(cx - 11.5f * u, rimY - 8f * u, cx - 8f * u, rimY - 4f * u)
                    }
                    drawPath(
                        path = highlight,
                        color = Color.White.copy(alpha = 0.66f),
                        style = Stroke(width = 1.6f * u, cap = StrokeCap.Round),
                    )

                    // Brass clapper and its thread.
                    drawLine(
                        color = gold,
                        start = Offset(cx, bellTopY + 5f * u),
                        end = Offset(cx, rimY + 9f * u),
                        strokeWidth = 1.2f * u,
                    )
                    val clapperCenter = Offset(cx, rimY + 9f * u)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(goldLight, gold, goldDark),
                            center = Offset(clapperCenter.x - 1f * u, clapperCenter.y - 1f * u),
                            radius = 4f * u,
                        ),
                        radius = 2.7f * u,
                        center = clapperCenter,
                    )

                    // Crimson Tanzaku strip; carries the vertical "27" in Act II.
                    val stripWidth = 10f * u
                    val stripHeight = 27f * u
                    val stripTop = rimY + 11f * u
                    val stripTopLeft = Offset(cx - stripWidth / 2f, stripTop)
                    val stripSize = Size(stripWidth, stripHeight)
                    val stripCorner = CornerRadius(2f * u, 2f * u)
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(crimson.copy(alpha = 0.96f), crimsonDark),
                            startY = stripTop,
                            endY = stripTop + stripHeight,
                        ),
                        topLeft = stripTopLeft,
                        size = stripSize,
                        cornerRadius = stripCorner,
                    )
                    drawRoundRect(
                        color = gold.copy(alpha = 0.62f),
                        topLeft = stripTopLeft,
                        size = stripSize,
                        cornerRadius = stripCorner,
                        style = Stroke(width = 0.8f * u),
                    )
                    if (showTanzakuYear) {
                        val spacing = 1.5f * u
                        val digitsHeight = digitLayouts.fold(0f) { acc, layout -> acc + layout.size.height } + spacing
                        var digitTop = stripTop + (stripHeight - digitsHeight) / 2f
                        digitLayouts.forEach { layout ->
                            drawText(
                                textLayoutResult = layout,
                                topLeft = Offset(cx - layout.size.width / 2f, digitTop),
                            )
                            digitTop += layout.size.height + spacing
                        }
                    } else {
                        val center = Offset(cx, stripTop + stripHeight / 2f)
                        val diamond = Path().apply {
                            moveTo(center.x, center.y - 3f * u)
                            lineTo(center.x + 2.2f * u, center.y)
                            lineTo(center.x, center.y + 3f * u)
                            lineTo(center.x - 2.2f * u, center.y)
                            close()
                        }
                        drawPath(path = diamond, color = gold.copy(alpha = 0.9f))
                    }
                }
            }
        }
    }
}

private fun quadraticPoint(p0: Offset, p1: Offset, p2: Offset, t: Float): Offset {
    val mt = 1f - t
    return Offset(
        x = mt * mt * p0.x + 2f * mt * t * p1.x + t * t * p2.x,
        y = mt * mt * p0.y + 2f * mt * t * p1.y + t * t * p2.y,
    )
}
