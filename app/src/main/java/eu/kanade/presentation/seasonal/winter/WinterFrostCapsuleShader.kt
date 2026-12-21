package eu.kanade.presentation.seasonal.winter

import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.theme.AuroraColors
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

private val WarmHearthFrostColor = Color(0xFFFFE3BC)
private val CoolAuroraFrostColor = Color(0xFFC7E6FF)

/**
 * API-agnostic handle for the frosted-capsule renderer.
 *
 * The composable/draw paths only ever see this interface, so no `RuntimeShader` type is
 * ever resolved on API 26-32 devices.
 */
internal interface WinterFrostPass {
    fun DrawScope.drawFrost(
        size: Size,
        radiusPx: Float,
        thaw: Float,
        vertical: Boolean,
        frostColor: Color,
        specColor: Color,
        intensity: Float,
    )
}

/**
 * Single-pass AGSL frosted-capsule renderer (API 33+).
 *
 * One [RuntimeShader] + [ShaderBrush] draws the 35-degree anisotropic frost glaze,
 * the top-left specular bevel and the thermal thaw melt line over the already drawn
 * capsule content. All [RuntimeShader] references live in this class; never mention
 * them inside a composable body, otherwise ART fails to verify the composable on
 * pre-Android-13 devices.
 */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
internal class WinterFrostCapsuleShader : WinterFrostPass {
    private val shader = RuntimeShader(WINTER_FROST_CAPSULE_AGSL)
    private val brush = ShaderBrush(shader)

    override fun DrawScope.drawFrost(
        size: Size,
        radiusPx: Float,
        thaw: Float,
        vertical: Boolean,
        frostColor: Color,
        specColor: Color,
        intensity: Float,
    ) {
        shader.setFloatUniform("uSize", size.width, size.height)
        shader.setFloatUniform("uRadius", radiusPx)
        shader.setFloatUniform("uThaw", thaw)
        shader.setFloatUniform("uVertical", if (vertical) 1f else 0f)
        shader.setFloatUniform("uIntensity", intensity)
        shader.setColorUniform("uFrost", frostColor.toArgb())
        shader.setColorUniform("uSpec", specColor.toArgb())
        drawRect(brush = brush, size = size)
    }
}

/**
 * Cached per-capsule winter state.
 *
 * Kept as its own `@Stable` holder in this file so callers (for example
 * `TabbedScreenAurora`'s tab row) can remember it without pulling the AGSL types or
 * their register pressure into their own composable bodies.
 */
@Stable
class WinterTabCapsuleState internal constructor(
    internal val frostPass: WinterFrostPass?,
) {
    internal companion object {
        fun create(): WinterTabCapsuleState {
            val pass: WinterFrostPass? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                WinterFrostCapsuleShader()
            } else {
                null
            }
            return WinterTabCapsuleState(frostPass = pass)
        }
    }
}

/**
 * Frosted-capsule treatment for Aurora glass surfaces (navigation bar, rail, tab capsules).
 *
 * Returns `this` unchanged when the treatment is suppressed, the season is off, the
 * atmosphere is replaced by a hidden/special background, or the theme is E-Ink. On
 * API 33+ a single AGSL pass adds 35-degree anisotropic frost and thaws it with
 * [WinterSeasonState.thawScale]; API 26-32 uses a lightweight Canvas fallback with a
 * top-left specular bevel and a feathered frost glaze.
 */
@Composable
fun Modifier.winterFrostedCapsule(
    winterState: WinterSeasonState,
    colors: AuroraColors,
    shape: Shape,
    orientation: Orientation = Orientation.Horizontal,
    suppress: Boolean = false,
): Modifier {
    if (
        suppress ||
        !winterState.seasonalEnabled ||
        winterState.act == WinterAct.OFF ||
        winterState.suppressCapsuleFrost ||
        winterState.renderTier == WinterRenderTier.OFF ||
        colors.isEInk
    ) {
        return this
    }

    val capsuleState = remember { WinterTabCapsuleState.create() }
    val frostColor = if (winterState.thermalProfile == WinterThermalProfile.WARM_HEARTH) {
        WarmHearthFrostColor
    } else {
        CoolAuroraFrostColor
    }
    val specColor = Color.White
    val intensity = when {
        colors.isAmoled -> 0.42f
        colors.isDark -> 0.36f
        else -> 0.26f
    }
    val vertical = orientation == Orientation.Vertical
    val starPositions = remember(vertical) {
        if (vertical) emptyList() else buildWinterCapsuleStars(count = 28, seed = 20261221)
    }

    return this.drawWithCache {
        val (path, radiusPx) = shape.buildCapsulePath(size = size, layoutDirection = layoutDirection, density = this)
        onDrawWithContent {
            drawContent()

            // WinterSeasonPolicy.thawScale is 1.0 in full winter and 0.0 when melted/off,
            // while the shader/fallback expect 0.0 = full frost and 1.0 = fully melted.
            val meltProgress = 1f - winterState.thawScale.coerceIn(0f, 1f)
            val pass = capsuleState.frostPass
            if (pass != null) {
                with(pass) {
                    clipPath(path) {
                        drawFrost(
                            size = size,
                            radiusPx = radiusPx,
                            thaw = meltProgress,
                            vertical = vertical,
                            frostColor = frostColor,
                            specColor = specColor,
                            intensity = intensity,
                        )
                    }
                }
            } else {
                drawWinterFrostFallback(
                    path = path,
                    thaw = meltProgress,
                    vertical = vertical,
                    frostColor = frostColor,
                    specColor = specColor,
                    intensity = intensity,
                )
            }

            // Quiet static starlight speckles inside horizontal winter capsules (0 FPS at rest).
            val keep = winterState.thawScale.coerceIn(0f, 1f)
            if (starPositions.isNotEmpty() && keep > 0.02f) {
                val starScale = if (colors.isDark) 0.72f else 0.34f
                val warm = winterState.thermalProfile == WinterThermalProfile.WARM_HEARTH
                clipPath(path) {
                    starPositions.forEach { st ->
                        val alpha = st.alpha * starScale * keep
                        if (alpha > 0.02f) {
                            val tint = if (warm && st.warm) {
                                Color(0xFFFFE2A6)
                            } else if (colors.isDark) {
                                Color(0xFFDAEEFF)
                            } else {
                                Color(0xFF5D89B8)
                            }
                            drawCircle(
                                color = tint.copy(alpha = alpha),
                                radius = st.radiusDp.dp.toPx(),
                                center = Offset(st.x * size.width, st.y * size.height),
                            )
                        }
                    }
                }
            }
        }
    }
}

private data class WinterCapsuleStar(
    val x: Float,
    val y: Float,
    val radiusDp: Float,
    val alpha: Float,
    val warm: Boolean,
)

private fun buildWinterCapsuleStars(count: Int, seed: Int): List<WinterCapsuleStar> {
    val rng = Random(seed)
    return List(count) {
        WinterCapsuleStar(
            x = 0.04f + rng.nextFloat() * 0.92f,
            y = 0.14f + rng.nextFloat() * 0.72f,
            radiusDp = 0.65f + rng.nextFloat() * 0.95f,
            alpha = 0.18f + rng.nextFloat() * 0.42f,
            warm = rng.nextFloat() > 0.65f,
        )
    }
}

/**
 * Sculpted icy snowdrift cap hugging the upper rounded crown of a floating capsule bar
 * (top tab bar or bottom navigation bar), inspired by Antigravity's subtle top-edge snow.
 *
 * Attach this to an UNCLIPPED wrapper `Box` around the capsule so the drift sits naturally
 * above the upper border and tapers smoothly to zero before the corner arcs.
 * Melts progressively with [WinterSeasonState.thawScale] and yields on E-Ink or when suppressed.
 */
@Composable
fun Modifier.winterSnowCap(
    winterState: WinterSeasonState,
    colors: AuroraColors,
    horizontalInset: Dp = 22.dp,
    capHeight: Dp = 6.dp,
    suppress: Boolean = false,
): Modifier {
    val keep = winterState.thawScale.coerceIn(0f, 1f)
    if (
        suppress ||
        !winterState.seasonalEnabled ||
        winterState.act == WinterAct.OFF ||
        winterState.suppressCapsuleFrost ||
        winterState.renderTier == WinterRenderTier.OFF ||
        colors.isEInk ||
        keep <= 0.02f
    ) {
        return this
    }
    val warm = winterState.thermalProfile == WinterThermalProfile.WARM_HEARTH
    val topColor = when {
        warm && colors.isDark -> Color(0xFFF9F3E8)
        warm -> Color(0xFFFFFDF8)
        colors.isDark -> Color(0xFFEDF4FC)
        else -> Color(0xFFFFFFFF)
    }
    val midColor = when {
        warm && colors.isDark -> Color(0xFFE6D8C3)
        warm -> Color(0xFFF2E8D6)
        colors.isDark -> Color(0xFFCDDFF2)
        else -> Color(0xFFE6F0FA)
    }
    val edgeColor = when {
        warm && colors.isDark -> Color(0xFFBFA98B)
        warm -> Color(0xFFCBB38E)
        colors.isDark -> Color(0xFF9EB7D2)
        else -> Color(0xFFB4CBE0)
    }
    val rimColor = Color.White.copy(alpha = (if (colors.isDark) 0.68f else 0.90f) * keep)

    return this.drawWithCache {
        val insetPx = horizontalInset.toPx()
        val driftW = (size.width - insetPx * 2f).coerceAtLeast(0f)
        val effectiveH = (capHeight.toPx() * (0.45f + 0.55f * keep)).coerceAtLeast(0f)
        val baseY = 1.dp.toPx()
        val topY = baseY - effectiveH

        val driftPath = Path()
        val rimPath = Path()
        if (driftW > 20f && effectiveH > 0.5f) {
            fun px(t: Float) = insetPx + driftW * t
            fun py(f: Float) = baseY - effectiveH * f
            driftPath.moveTo(px(0f), baseY)
            driftPath.cubicTo(px(0.036f), py(0.24f), px(0.067f), py(0.56f), px(0.115f), py(0.54f))
            driftPath.cubicTo(px(0.164f), py(0.52f), px(0.200f), py(0.78f), px(0.267f), py(0.72f))
            driftPath.cubicTo(px(0.321f), py(0.67f), px(0.358f), py(0.46f), px(0.418f), py(0.56f))
            driftPath.cubicTo(px(0.479f), py(0.66f), px(0.527f), py(0.84f), px(0.594f), py(0.76f))
            driftPath.cubicTo(px(0.648f), py(0.70f), px(0.691f), py(0.50f), px(0.752f), py(0.62f))
            driftPath.cubicTo(px(0.812f), py(0.74f), px(0.867f), py(0.64f), px(0.915f), py(0.48f))
            driftPath.cubicTo(px(0.952f), py(0.36f), px(0.976f), py(0.20f), px(1f), baseY)
            driftPath.close()

            rimPath.moveTo(px(0.012f), py(0.09f))
            rimPath.cubicTo(px(0.048f), py(0.32f), px(0.073f), py(0.54f), px(0.115f), py(0.52f))
            rimPath.cubicTo(px(0.164f), py(0.50f), px(0.200f), py(0.75f), px(0.267f), py(0.69f))
            rimPath.cubicTo(px(0.321f), py(0.64f), px(0.358f), py(0.44f), px(0.418f), py(0.54f))
            rimPath.cubicTo(px(0.479f), py(0.64f), px(0.527f), py(0.81f), px(0.594f), py(0.73f))
            rimPath.cubicTo(px(0.648f), py(0.67f), px(0.691f), py(0.48f), px(0.752f), py(0.60f))
            rimPath.cubicTo(px(0.812f), py(0.71f), px(0.867f), py(0.61f), px(0.915f), py(0.45f))
            rimPath.cubicTo(px(0.948f), py(0.33f), px(0.970f), py(0.20f), px(0.988f), py(0.09f))
        }
        val driftBrush = Brush.verticalGradient(
            colorStops = arrayOf(
                0.0f to topColor.copy(alpha = 0.94f * keep),
                0.62f to midColor.copy(alpha = 0.92f * keep),
                1.0f to edgeColor.copy(alpha = 0.86f * keep),
            ),
            startY = topY,
            endY = baseY,
        )
        val rimStroke = Stroke(width = 0.85.dp.toPx(), cap = StrokeCap.Round)
        onDrawWithContent {
            drawContent()
            if (!driftPath.isEmpty) {
                drawPath(path = driftPath, brush = driftBrush)
                drawPath(path = rimPath, color = rimColor, style = rimStroke)
            }
        }
    }
}

/**
 * Draws a winter specular sheen sweep strictly clipped to the REAL moving tab pill or
 * bottom-nav icon oval so the highlight rides with the spring stretch instead of firing
 * prematurely on an empty slot or wrapping text labels.
 */
fun DrawScope.drawWinterPillGlint(
    left: Float,
    top: Float,
    width: Float,
    height: Float,
    cornerRadiusPx: Float,
    progress: Float,
    warm: Boolean,
    isDark: Boolean,
    clipPathCache: Path? = null,
) {
    if (progress <= 0f || progress >= 1f || width <= 2f || height <= 2f) return
    val fade = sin(progress * PI.toFloat()).coerceIn(0f, 1f)
    if (fade <= 0.01f) return
    val core = if (warm) Color(0xFFFFF2D6) else Color(0xFFEBF6FF)
    val glow = if (warm) Color(0xFFE5B869) else Color(0xFF82C6FF)
    val peak = if (isDark) 0.42f else 0.34f
    val bandW = maxOf(width * 0.55f, height * 0.85f)
    val centerX = left + width * (-0.35f + progress * 1.70f)
    val path = (clipPathCache ?: Path()).apply {
        rewind()
        addRoundRect(
            RoundRect(
                left = left,
                top = top,
                right = left + width,
                bottom = top + height,
                radiusX = cornerRadiusPx,
                radiusY = cornerRadiusPx,
            ),
        )
    }
    clipPath(path) {
        drawRect(
            brush = Brush.linearGradient(
                colorStops = arrayOf(
                    0.00f to Color.Transparent,
                    0.35f to glow.copy(alpha = peak * 0.55f * fade),
                    0.50f to core.copy(alpha = peak * fade),
                    0.65f to glow.copy(alpha = peak * 0.55f * fade),
                    1.00f to Color.Transparent,
                ),
                start = Offset(centerX - bandW, top),
                end = Offset(centerX + bandW, top + height),
            ),
            topLeft = Offset(left, top),
            size = Size(width, height),
        )
    }
}

private fun Shape.buildCapsulePath(
    size: Size,
    layoutDirection: LayoutDirection,
    density: Density,
): Pair<Path, Float> {
    val outline = createOutline(size, layoutDirection, density)
    return when (outline) {
        is Outline.Rectangle -> Path().apply { addRect(outline.rect) } to 0f
        is Outline.Rounded -> {
            Path().apply { addRoundRect(outline.roundRect) } to outline.roundRect.topLeftCornerRadius.x
        }
        is Outline.Generic -> outline.path to 0f
    }
}

/**
 * API 26-32 Canvas fallback: a feathered 35-degree frost glaze plus a crisp top-left
 * specular bevel. No shader, no allocation per frame; it simply fades with the thaw.
 */
private fun DrawScope.drawWinterFrostFallback(
    path: Path,
    thaw: Float,
    vertical: Boolean,
    frostColor: Color,
    specColor: Color,
    intensity: Float,
) {
    val keep = 1f - thaw.coerceIn(0f, 1f)
    if (keep <= 0.001f) return
    val width = size.width
    val height = size.height
    if (width <= 0f || height <= 0f) return

    val angle = Math.toRadians(35.0)
    val direction = if (vertical) {
        Offset(sin(angle).toFloat(), cos(angle).toFloat())
    } else {
        Offset(cos(angle).toFloat(), sin(angle).toFloat())
    }
    val glaze = Brush.linearGradient(
        colorStops = arrayOf(
            0f to specColor.copy(alpha = 0.20f * intensity * keep),
            0.28f to frostColor.copy(alpha = 0.16f * intensity * keep),
            0.70f to frostColor.copy(alpha = 0.04f * intensity * keep),
            1f to Color.Transparent,
        ),
        start = Offset.Zero,
        end = Offset(direction.x * width, direction.y * height),
    )

    clipPath(path) {
        drawRect(brush = glaze, size = size)

        val inset = 1.2.dp.toPx()
        val bevelLength = minOf(width, height) * 0.55f
        val bevelStart = Offset(inset, inset)
        val bevelEnd = Offset(inset + direction.x * bevelLength, inset + direction.y * bevelLength)
        val bevelBrush = Brush.linearGradient(
            colors = listOf(
                specColor.copy(alpha = 0.55f * intensity + 0.10f * keep),
                specColor.copy(alpha = 0f),
            ),
            start = bevelStart,
            end = bevelEnd,
        )
        drawLine(
            brush = bevelBrush,
            start = bevelStart,
            end = bevelEnd,
            strokeWidth = 1.1.dp.toPx(),
            cap = StrokeCap.Round,
        )

        val bloomRadius = minOf(width, height) * 0.35f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    specColor.copy(alpha = 0.16f * intensity * keep),
                    Color.Transparent,
                ),
                center = Offset(inset, inset),
                radius = bloomRadius,
            ),
            radius = bloomRadius,
            center = Offset(inset, inset),
        )
    }
}

private data class CapsuleWakeSnowflake(
    val startXFraction: Float,
    val startYFraction: Float,
    val vxDp: Float,
    val vyDp: Float,
    val sizeDp: Float,
    val rotStart: Float,
    val rotSpeed: Float,
    val tiltStart: Float,
    val tiltSpeed: Float,
    val archetype: WinterCrystalArchetype,
    val delay: Float,
)

/**
 * Unclipped snowflake wake + diagonal frost glint emitted on tab / bottom-nav switches.
 *
 * Attach this to an unclipped wrapper around `AuroraTabRow`'s `Card` or the floating
 * bottom `NavigationBar` so tumbling 6-pointed snowflakes visibly burst over and outside
 * the capsule bounds (matching `prototype_new_year_ui_v6_living.html`). Runs strictly on
 * switch transitions and drops to 0 FPS when idle.
 */
@Composable
fun Modifier.winterTabSwitchWake(
    selectedIndex: Int,
    tabCount: Int,
    winterState: WinterSeasonState,
    colors: AuroraColors,
    horizontalInset: Dp = 0.dp,
    suppress: Boolean = false,
    drawGlint: Boolean = false,
): Modifier {
    val active = !suppress &&
        tabCount > 1 &&
        selectedIndex in 0 until tabCount &&
        winterState.seasonalEnabled &&
        winterState.act != WinterAct.OFF &&
        !winterState.suppressCapsuleFrost &&
        winterState.renderTier == WinterRenderTier.FULL_ANIMATED &&
        !colors.isEInk

    val isRtl = androidx.compose.ui.platform.LocalLayoutDirection.current == LayoutDirection.Rtl
    val progress = remember { Animatable(1f) }
    var particles by remember { mutableStateOf<List<CapsuleWakeSnowflake>>(emptyList()) }
    var previousIndex by remember { mutableIntStateOf(selectedIndex) }
    var glintToIdx by remember { mutableIntStateOf(selectedIndex) }

    LaunchedEffect(selectedIndex, active, tabCount, isRtl) {
        if (!active) {
            particles = emptyList()
            previousIndex = selectedIndex
            return@LaunchedEffect
        }
        if (selectedIndex == previousIndex) return@LaunchedEffect
        val fromIdx = previousIndex.coerceIn(0, tabCount - 1)
        val toIdx = selectedIndex.coerceIn(0, tabCount - 1)
        previousIndex = toIdx
        glintToIdx = toIdx

        val logicalMovingRight = toIdx > fromIdx
        val movingRight = if (isRtl) !logicalMovingRight else logicalMovingRight
        val dir = if (movingRight) -1f else 1f
        val rawFromEdge = if (logicalMovingRight) {
            (fromIdx + 0.88f) / tabCount.toFloat()
        } else {
            (fromIdx + 0.12f) / tabCount.toFloat()
        }
        val rawToCenter = (toIdx + 0.5f) / tabCount.toFloat()
        val fromEdgeFraction = if (isRtl) 1f - rawFromEdge else rawFromEdge
        val toCenterFraction = if (isRtl) 1f - rawToCenter else rawToCenter
        val rng = Random(toIdx * 997 + fromIdx * 31 + System.nanoTime().toInt())
        val archetypes = arrayOf(
            WinterCrystalArchetype.Dendrite,
            WinterCrystalArchetype.FacetedPlate,
            WinterCrystalArchetype.OpticalDiamond,
        )
        particles = List(10) { i ->
            val burstNearEdge = i < 7
            val startX = if (burstNearEdge) {
                fromEdgeFraction + (rng.nextFloat() - 0.5f) * 0.08f
            } else {
                fromEdgeFraction + (toCenterFraction - fromEdgeFraction) * (0.35f + rng.nextFloat() * 0.55f)
            }.coerceIn(0.04f, 0.96f)
            val verticalDir = if (i % 2 == 0) -1f else 1f
            CapsuleWakeSnowflake(
                startXFraction = startX,
                startYFraction = 0.25f + rng.nextFloat() * 0.50f,
                vxDp = dir * (22f + rng.nextFloat() * 38f) + (rng.nextFloat() - 0.5f) * 14f,
                vyDp = verticalDir * (14f + rng.nextFloat() * 24f) - 8f,
                sizeDp = 11f + rng.nextFloat() * 6f,
                rotStart = rng.nextFloat() * 360f,
                rotSpeed = (rng.nextFloat() - 0.5f) * 260f,
                tiltStart = rng.nextFloat() * PI.toFloat(),
                tiltSpeed = 3.2f + rng.nextFloat() * 3.0f,
                archetype = archetypes[i % archetypes.size],
                delay = (i * 0.025f).coerceAtMost(0.18f),
            )
        }
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 850, easing = LinearEasing),
        )
        particles = emptyList()
    }

    if (!active) return this

    val flakeTint = if (colors.isDark) {
        if (winterState.thermalProfile == WinterThermalProfile.WARM_HEARTH) {
            Color(0xFFFFF0D8)
        } else {
            Color(0xFFE6F4FF)
        }
    } else {
        if (winterState.thermalProfile == WinterThermalProfile.WARM_HEARTH) {
            Color(0xFF9C6D32)
        } else {
            Color(0xFF4B77A8)
        }
    }
    val flakeFilter = remember(flakeTint) {
        androidx.compose.ui.graphics.ColorFilter.tint(
            color = flakeTint,
            blendMode = androidx.compose.ui.graphics.BlendMode.SrcIn,
        )
    }

    return this.drawWithContent {
        drawContent()
        val p = progress.value
        if (p >= 1f) return@drawWithContent

        val insetPx = horizontalInset.toPx()
        val barLeft = insetPx
        val barWidth = (size.width - insetPx * 2f).coerceAtLeast(1f)
        val slotWidth = barWidth / tabCount.toFloat()

        // Subtle unclipped glint only when explicitly requested (top tabs & bottom nav now draw
        // glints directly inside the real moving pill / icon-only oval).
        if (drawGlint) {
            val slotLeft = barLeft + glintToIdx.coerceIn(0, tabCount - 1) * slotWidth
            val topY = 6.dp.toPx()
            val barH = (size.height - topY * 2f).coerceAtLeast(1f)
            drawWinterPillGlint(
                left = slotLeft,
                top = topY,
                width = slotWidth,
                height = barH,
                cornerRadiusPx = barH * 0.5f,
                progress = p,
                warm = winterState.thermalProfile == WinterThermalProfile.WARM_HEARTH,
                isDark = colors.isDark,
            )
        }

        // Unclipped tumbling 3D snowflakes with horizontal drag & gentle gravity.
        val durationSec = 0.85f
        particles.forEach { flake ->
            val local = ((p - flake.delay) / (1f - flake.delay)).coerceIn(0f, 1f)
            if (local <= 0f || local >= 1f) return@forEach
            val t = local * durationSec
            // Closed-form drag: x(t) = x0 + vx * (1 - e^(-k*t)) / k
            val dragK = 1.6f
            val dragFactor = (1f - exp(-dragK * t)) / dragK
            val px = barLeft + flake.startXFraction * barWidth + flake.vxDp.dp.toPx() * dragFactor
            val gravityDp = 36f
            val py = flake.startYFraction * size.height + (flake.vyDp * t + 0.5f * gravityDp * t * t).dp.toPx()
            val fadeIn = (local / 0.14f).coerceIn(0f, 1f)
            val fadeOut = (1f - local).coerceIn(0f, 1f)
            val alpha = fadeIn * fadeOut * 0.94f
            val sz = flake.sizeDp.dp.toPx() * (0.85f + 0.25f * (1f - local * 0.5f))
            val tilt = 0.36f + 0.64f * abs(cos(flake.tiltStart + flake.tiltSpeed * t))
            drawCrystalSprite(
                archetype = flake.archetype,
                topLeft = Offset(px - sz * 0.5f, py - sz * 0.5f),
                sizePx = sz,
                tint = flakeTint,
                alpha = alpha,
                rotationDegrees = flake.rotStart + flake.rotSpeed * t,
                tiltScaleY = tilt,
                cachedColorFilter = flakeFilter,
            )
        }
    }
}

private const val WINTER_FROST_CAPSULE_AGSL = """
uniform float2 uSize;
uniform float uRadius;
uniform float uThaw;
uniform float uVertical;
uniform float uIntensity;
layout(color) uniform half4 uFrost;
layout(color) uniform half4 uSpec;

float sdRoundRect(float2 p, float2 b, float r) {
    float2 q = abs(p) - b + float2(r);
    return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - r;
}

half4 main(float2 fragCoord) {
    float2 sz = max(uSize, float2(1.0));
    float2 halfSize = sz * 0.5;
    float r = min(uRadius, min(halfSize.x, halfSize.y));
    float d = sdRoundRect(fragCoord - halfSize, halfSize, r);
    float aa = 0.75;
    float inside = 1.0 - smoothstep(-aa, aa, d);
    // Keep the outer 2px clear so the rim light stays crisp.
    float frostInside = 1.0 - smoothstep(-2.75, -1.25, d);

    float2 uv = fragCoord / sz;
    float2 q = uVertical > 0.5 ? float2(uv.y, uv.x) : uv;
    float2 dir = float2(0.81915204, 0.57357644);
    float2 perp = float2(-0.57357644, 0.81915204);
    float along = dot(q, dir);
    float across = dot(q, perp);

    // Silky top-down frosted glass sheen (no diagonal high-frequency stripe bands).
    float topSheen = (1.0 - smoothstep(0.0, 0.42, q.y)) * 0.72;
    float edgeGlow = (1.0 - smoothstep(0.0, 0.85, along * 0.45 + across * 0.55 + 0.20)) * 0.48;
    float frost = clamp(topSheen + edgeGlow, 0.0, 1.0);

    // Thermal thaw: the melt front travels from the far/bottom edge to the near edge.
    float thawFront = mix(-0.30, 1.30, clamp(uThaw, 0.0, 1.0));
    float meltLine = uVertical > 0.5 ? q.x : q.y;
    float keep = smoothstep(thawFront - 0.12, thawFront + 0.15, meltLine);
    float meltEdge = (1.0 - smoothstep(0.0, 0.16, abs(meltLine - thawFront)))
        * step(0.001, uThaw)
        * (1.0 - step(0.999, uThaw));

    // Soft top-edge specular rim highlight (no hard diagonal streak).
    float topBevel = exp(-abs(q.y) * 28.0) * 0.58;
    float corner = exp(-length(q * float2(0.85, 1.65)) * 5.0) * 0.42;
    float spec = clamp(topBevel + corner, 0.0, 1.0) * keep;

    float frostAlpha = (frost * 0.20 + spec * 0.34) * keep * frostInside * uIntensity;
    float meltAlpha = meltEdge * frostInside * uIntensity * 0.22;
    float alpha = clamp(frostAlpha + meltAlpha, 0.0, 1.0) * inside;

    half3 col = mix(uFrost.rgb, uSpec.rgb, clamp(spec * 1.15 + meltEdge * 0.30, 0.0, 1.0));
    return half4(col, alpha);
}
"""
