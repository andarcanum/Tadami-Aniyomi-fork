package eu.kanade.presentation.seasonal.winter

import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import eu.kanade.presentation.theme.AuroraColors
import eu.kanade.presentation.theme.AuroraTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Process-scoped reference counter so ambient snowfall pauses cleanly whenever a
 * full-screen winter Dialog, video overlay, or Treasury screen is on top.
 */
object WinterAmbientSuppressor {
    private val activeCount = AtomicInteger(0)
    private val _isSuppressed = MutableStateFlow(false)
    val isSuppressed: StateFlow<Boolean> = _isSuppressed.asStateFlow()

    fun acquire() {
        if (activeCount.incrementAndGet() > 0) {
            _isSuppressed.value = true
        }
    }

    fun release() {
        val next = activeCount.decrementAndGet().coerceAtLeast(0)
        if (next == 0) {
            activeCount.set(0)
            _isSuppressed.value = false
        }
    }
}

@Composable
fun RememberWinterAmbientSuppression(active: Boolean = true) {
    if (!active) return
    DisposableEffect(Unit) {
        WinterAmbientSuppressor.acquire()
        onDispose { WinterAmbientSuppressor.release() }
    }
}

private val StatusBarSafeZone = 34.dp
private val SnowTopFadeLength = 30.dp
private val SnowBottomFadeLength = 56.dp
private const val SNOW_PARTICLE_SEED = 0x57494E54
private const val SNOW_CRYSTAL_COUNT = 36
private const val CHAMPAGNE_SPARK_COUNT = 14
private const val TWO_PI = 6.2831855f

/**
 * Full-screen ambient winter snowfall drifting continuously behind overlays across tabs.
 *
 * Strictly throttled to 30 FPS via `delay(33L)` and physically cancelled on E-Ink,
 * reduced-motion/low-power tiers, modal overlays, or non-RESUMED lifecycle states.
 * Never freezes during scrolling or tab switches so the sky feels alive and cohesive.
 *
 * @param isScrollInProgress retained for source compatibility; scrolling no longer freezes snow.
 * @param isModalOpen suppresses the animation while a dialog/overlay is on top.
 */
@Composable
fun WinterSnowOverlay(
    modifier: Modifier = Modifier,
    isScrollInProgress: () -> Boolean = { false },
    isModalOpen: Boolean = false,
    winterState: WinterSeasonState = LocalWinterSeasonState.current,
) {
    val colors = AuroraTheme.colors
    val active = winterState.seasonalEnabled &&
        winterState.snowEnabled &&
        winterState.act != WinterAct.OFF &&
        !winterState.suppressAtmosphere &&
        winterState.renderTier != WinterRenderTier.OFF &&
        winterState.renderTier != WinterRenderTier.STATIC_EINK &&
        !colors.isEInk
    if (!active) return

    val globalModalSuppressed by WinterAmbientSuppressor.isSuppressed.collectAsState()
    val effectiveModalOpen = isModalOpen || globalModalSuppressed
    val isFullAnimated = winterState.renderTier == WinterRenderTier.FULL_ANIMATED

    val lifecycleOwner = LocalLifecycleOwner.current
    var isLifecycleResumed by remember(lifecycleOwner) {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, _ ->
            isLifecycleResumed = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val animationAllowed = isFullAnimated && !effectiveModalOpen && isLifecycleResumed

    val timeSeconds = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(animationAllowed) {
        if (!animationAllowed) return@LaunchedEffect
        var lastMillis = SystemClock.uptimeMillis()
        while (true) {
            val now = SystemClock.uptimeMillis()
            val deltaSeconds = (now - lastMillis).coerceIn(0L, 100L) / 1000f
            lastMillis = now
            timeSeconds.floatValue += deltaSeconds
            delay(33L)
        }
    }

    val crystals = remember { createSnowCrystals() }
    val sparks = remember { createChampagneSparks() }
    val sparkPath = remember { Path() }
    val palette = resolveSnowPalette(winterState = winterState, colors = colors)
    val crystalFilter = remember(palette.crystal) {
        ColorFilter.tint(color = palette.crystal, blendMode = BlendMode.SrcIn)
    }

    val density = LocalDensity.current
    val statusInsetDp = with(density) { WindowInsets.statusBars.getTop(this).toDp() }
    val statusSafeZone = maxOf(StatusBarSafeZone, statusInsetDp + 6.dp)

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .clipToBounds(),
    ) {
        val width = size.width
        val height = size.height
        if (width <= 0f || height <= 0f) return@Canvas

        val statusPx = statusSafeZone.toPx()
        val topFadeEnd = statusPx + SnowTopFadeLength.toPx()
        val bottomFadeStart = (height - SnowBottomFadeLength.toPx()).coerceAtLeast(topFadeEnd)
        val time = timeSeconds.floatValue

        fun bandMask(y: Float): Float {
            return smoothstep(statusPx, topFadeEnd, y) * (1f - smoothstep(bottomFadeStart, height, y))
        }

        // Hard clip keeps the status bar completely clean; soft top/bottom alpha fades
        // let snowflakes enter and exit gently across the entire screen height.
        clipRect(top = statusPx) {
            val crystalStep = if (winterState.softenedSnow) 2 else 1
            for (index in crystals.indices step crystalStep) {
                val crystal = crystals[index]
                val spriteSize = crystal.sizeDp.dp.toPx()
                val speedYPx = crystal.speedDpPerSec.dp.toPx()
                val driftXPx = crystal.driftDpPerSec.dp.toPx()
                val swayAmpPx = crystal.swayAmpDp.dp.toPx()
                val yCycle = height + spriteSize * 1.4f
                val xCycle = width + spriteSize * 2f
                val y = floatMod(
                    crystal.yOffset * yCycle + time * speedYPx,
                    yCycle,
                ) - spriteSize * 0.7f
                if (y + spriteSize * 0.5f < statusPx || y - spriteSize * 0.5f > height) continue
                val x = floatMod(
                    crystal.x * xCycle +
                        time * driftXPx +
                        sin(time * crystal.swayFreqRad + crystal.swayPhase) * swayAmpPx,
                    xCycle,
                ) - spriteSize
                val half = spriteSize * 0.5f
                val visible = bandMask(y)
                if (visible <= 0.01f) continue
                val alpha = crystal.alpha * visible * palette.alphaScale
                if (alpha <= 0.004f) continue
                val tiltScaleY = 0.42f + 0.58f * abs(cos(time * crystal.tiltSpeed + crystal.swayPhase))
                drawCrystalSprite(
                    archetype = crystal.archetype,
                    topLeft = Offset(x - half, y - half),
                    sizePx = spriteSize,
                    tint = palette.crystal,
                    alpha = alpha,
                    rotationDegrees = crystal.rotationOffset + time * crystal.spinDegrees,
                    tiltScaleY = tiltScaleY,
                    cachedColorFilter = crystalFilter,
                )
            }

            // Act II: subtle rising sharp 4-point champagne sparks (zero blurry circular halos).
            if (palette.showSparks && winterState.act == WinterAct.ACT2_NEW_YEARS_EVE) {
                val zoneTop = statusPx + 10.dp.toPx()
                val zoneBottom = height - 24.dp.toPx()
                val zoneHeight = (zoneBottom - zoneTop).coerceAtLeast(1f)
                sparks.forEach { spark ->
                    val r = spark.sizeDp.dp.toPx()
                    val y = zoneBottom - floatMod(spark.y * zoneHeight + time * 14.dp.toPx(), zoneHeight)
                    val x = floatMod(
                        spark.x * width + sin(time * 0.9f + spark.phase) * spark.driftDp.dp.toPx(),
                        width,
                    )
                    val visible = bandMask(y)
                    if (visible <= 0.01f) return@forEach
                    val twinkle = 0.34f + 0.66f * (0.5f + 0.5f * sin(time * spark.twinkleSpeed * 1.4f + spark.phase))
                    val alpha = visible * twinkle * 0.85f
                    if (alpha <= 0.01f) return@forEach
                    val waist = r * 0.28f
                    sparkPath.reset()
                    sparkPath.moveTo(x, y - r)
                    sparkPath.lineTo(x + waist, y - waist)
                    sparkPath.lineTo(x + r, y)
                    sparkPath.lineTo(x + waist, y + waist)
                    sparkPath.lineTo(x, y + r)
                    sparkPath.lineTo(x - waist, y + waist)
                    sparkPath.lineTo(x - r, y)
                    sparkPath.lineTo(x - waist, y - waist)
                    sparkPath.close()
                    drawPath(path = sparkPath, color = palette.spark, alpha = alpha)
                }
            }
        }
    }
}

private data class SnowCrystalParticle(
    val x: Float,
    val yOffset: Float,
    val speedDpPerSec: Float,
    val driftDpPerSec: Float,
    val swayAmpDp: Float,
    val swayFreqRad: Float,
    val swayPhase: Float,
    val sizeDp: Float,
    val archetype: WinterCrystalArchetype,
    val spinDegrees: Float,
    val tiltSpeed: Float,
    val rotationOffset: Float,
    val alpha: Float,
)

private data class ChampagneSpark(
    val x: Float,
    val y: Float,
    val phase: Float,
    val twinkleSpeed: Float,
    val driftDp: Float,
    val sizeDp: Float,
)

private data class WinterSnowPalette(
    val crystal: Color,
    val spark: Color,
    val alphaScale: Float,
    val showSparks: Boolean,
)

private fun floatMod(value: Float, max: Float): Float {
    val r = value % max
    return if (r < 0f) r + max else r
}

private fun createSnowCrystals(): List<SnowCrystalParticle> {
    val random = Random(SNOW_PARTICLE_SEED)
    return List(SNOW_CRYSTAL_COUNT) { index ->
        // 3 depth tiers matching prototype_new_year_ui_v6_living.html (zero bokeh blobs).
        val tier = when {
            index >= 28 -> 2
            index >= 16 -> 1
            else -> 0
        }
        val archetype = when (tier) {
            2 -> WinterCrystalArchetype.Dendrite
            1 -> WinterCrystalArchetype.FacetedPlate
            else -> WinterCrystalArchetype.OpticalDiamond
        }
        val x = random.nextFloat()
        val sizeDp = when (tier) {
            2 -> 18f + random.nextFloat() * 6f
            1 -> 13f + random.nextFloat() * 4.5f
            else -> 9f + random.nextFloat() * 3.5f
        }
        val speedDpPerSec = when (tier) {
            2 -> 34f + random.nextFloat() * 12f
            1 -> 26f + random.nextFloat() * 9f
            else -> 18f + random.nextFloat() * 7f
        }
        val swayAmpDp = when (tier) {
            2 -> 10f + random.nextFloat() * 4f
            1 -> 7.5f + random.nextFloat() * 3f
            else -> 5f + random.nextFloat() * 2.5f
        }
        val driftDpPerSec = when (tier) {
            2 -> 4.5f + random.nextFloat() * 2.0f
            1 -> 3.2f + random.nextFloat() * 1.4f
            else -> 2.4f + random.nextFloat() * 1.0f
        }
        SnowCrystalParticle(
            x = x,
            yOffset = index.toFloat() / SNOW_CRYSTAL_COUNT.toFloat(),
            speedDpPerSec = speedDpPerSec,
            driftDpPerSec = driftDpPerSec,
            swayAmpDp = swayAmpDp,
            swayFreqRad = 0.45f + random.nextFloat() * 0.30f,
            swayPhase = random.nextFloat() * TWO_PI,
            sizeDp = sizeDp,
            archetype = archetype,
            spinDegrees = -22f + random.nextFloat() * 44f,
            tiltSpeed = 0.42f + random.nextFloat() * 0.55f,
            rotationOffset = random.nextFloat() * 360f,
            alpha = when (tier) {
                2 -> 0.34f + random.nextFloat() * 0.12f
                1 -> 0.26f + random.nextFloat() * 0.12f
                else -> 0.18f + random.nextFloat() * 0.10f
            },
        )
    }
}

private fun createChampagneSparks(): List<ChampagneSpark> {
    val random = Random(SNOW_PARTICLE_SEED + 2)
    return List(CHAMPAGNE_SPARK_COUNT) { index ->
        ChampagneSpark(
            x = random.nextFloat(),
            y = random.nextFloat(),
            phase = index * 0.75f,
            twinkleSpeed = 1.6f + random.nextFloat() * 1.4f,
            driftDp = 5f + random.nextFloat() * 4f,
            sizeDp = 3.2f + random.nextFloat() * 2.0f,
        )
    }
}

private fun resolveSnowPalette(
    winterState: WinterSeasonState,
    colors: AuroraColors,
): WinterSnowPalette {
    if (colors.isEInk) {
        return WinterSnowPalette(
            crystal = colors.textSecondary,
            spark = colors.textSecondary,
            alphaScale = 0.55f,
            showSparks = false,
        )
    }

    val softenedScale = if (winterState.softenedSnow) 0.85f else 1f
    val warmHearth = winterState.thermalProfile == WinterThermalProfile.WARM_HEARTH
    return if (colors.isDark) {
        if (warmHearth) {
            WinterSnowPalette(
                crystal = Color(0xFFFFE9C6),
                spark = Color(0xFFE8C076),
                alphaScale = 1.12f * softenedScale,
                showSparks = true,
            )
        } else {
            WinterSnowPalette(
                crystal = Color(0xFFD9ECFF),
                spark = Color(0xFFFFD98A),
                alphaScale = 1.12f * softenedScale,
                showSparks = true,
            )
        }
    } else {
        if (warmHearth) {
            WinterSnowPalette(
                crystal = Color(0xFF9C6D32),
                spark = Color(0xFF9A6F26),
                alphaScale = 0.84f * softenedScale,
                showSparks = true,
            )
        } else {
            WinterSnowPalette(
                crystal = Color(0xFF547CA8),
                spark = Color(0xFF9A6F26),
                alphaScale = 0.84f * softenedScale,
                showSparks = true,
            )
        }
    }
}

private fun smoothstep(edge0: Float, edge1: Float, value: Float): Float {
    if (edge0 == edge1) return if (value < edge0) 0f else 1f
    val t = ((value - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}
