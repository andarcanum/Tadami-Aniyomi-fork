package eu.kanade.presentation.seasonal.winter.treasury

import android.graphics.Bitmap
import android.graphics.RadialGradient
import android.graphics.Shader
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import coil3.compose.AsyncImage
import com.tadami.aurora.R
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.presentation.components.AuroraFrostDialog
import eu.kanade.presentation.seasonal.winter.NengajoEdition
import eu.kanade.presentation.seasonal.winter.WinterCrystalArchetype
import eu.kanade.presentation.seasonal.winter.WinterLauncherIconManager
import eu.kanade.presentation.seasonal.winter.drawCrystalSprite
import eu.kanade.presentation.seasonal.winter.emitWinterSecretFeature
import eu.kanade.presentation.seasonal.winter.isWinterRussianLocale
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import tachiyomi.domain.achievement.model.AchievementEvent
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.LocalAppHaptics
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint as AndroidPaint

private const val MAX_PHYSICS_DT = 0.033f
private const val WHISPER_AUTO_DISMISS_MS = 3200L
private const val FLAKE_COUNT = 84
private const val STATIC_EINK_FLAKE_COUNT = 42
private const val MAX_SPARKLES = 96
private const val GARLAND_SAMPLE_COUNT = 48
private const val GARLAND_BULB_COUNT = 14
private const val GRAVITY_ACCEL = 34f
private const val MAX_PENDULUM_ANGLE_RAD = 0.82f

private enum class WhisperSpeaker {
    DED,
    SNEG,
}

private data class ActiveWhisper(
    val speaker: WhisperSpeaker,
    val text: String,
    val token: Long,
)

@Stable
private class PendulumState(
    val relic: WinterTreasuryRelic,
    var angle: Float = 0f,
    var velocity: Float = 0f,
    var dragging: Boolean = false,
) {
    var angleState by mutableFloatStateOf(0f)
    var isDraggingState by mutableStateOf(false)

    fun syncToCompose() {
        angleState = angle
        isDraggingState = dragging
    }
}

private class StageSnowflake(
    val layer: Int,
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    val radius: Float,
    val alpha: Float,
    val phase: Float,
    val archetype: WinterCrystalArchetype,
    var rotationDeg: Float,
    val rotSpeedDeg: Float,
)

private class StageSparkle(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var life: Float,
    val decay: Float,
    val radius: Float,
    val isGold: Boolean,
)

private data class GarlandPaletteColors(
    val core: Color,
    val mid: Color,
)

private fun editionGarlandColors(edition: NengajoEdition): GarlandPaletteColors = when (edition) {
    NengajoEdition.FUSHIMI -> GarlandPaletteColors(
        core = Color(0xFFFFE0A8),
        mid = Color(0xFFF27E4E),
    )
    NengajoEdition.KINTSUGI -> GarlandPaletteColors(
        core = Color(0xFFFFF4C2),
        mid = Color(0xFFEEBC4E),
    )
    NengajoEdition.HOKKAIDO -> GarlandPaletteColors(
        core = Color(0xFFE2F4FF),
        mid = Color(0xFF82C0F6),
    )
    NengajoEdition.TEAHOUSE -> GarlandPaletteColors(
        core = Color(0xFFFFF0C4),
        mid = Color(0xFF80C4A2),
    )
    NengajoEdition.CRANES -> GarlandPaletteColors(
        core = Color(0xFFFFE8D6),
        mid = Color(0xFFF09082),
    )
    NengajoEdition.OBSERVATORY -> GarlandPaletteColors(
        core = Color(0xFFD6FFF0),
        mid = Color(0xFF72D8BE),
    )
    NengajoEdition.ONSEN -> GarlandPaletteColors(
        core = Color(0xFFEAF6FF),
        mid = Color(0xFF7AB8DA),
    )
    NengajoEdition.BAMBOO_MOON -> GarlandPaletteColors(
        core = Color(0xFFE2FFF4),
        mid = Color(0xFF6BC4A2),
    )
    NengajoEdition.DARUMA_CRAFT -> GarlandPaletteColors(
        core = Color(0xFFFFE6B8),
        mid = Color(0xFFE0524E),
    )
    NengajoEdition.SHRINE_BELL -> GarlandPaletteColors(
        core = Color(0xFFFFEBC0),
        mid = Color(0xFFD4A254),
    )
    NengajoEdition.KOTATSU_CAT -> GarlandPaletteColors(
        core = Color(0xFFFFE7B8),
        mid = Color(0xFFF09848),
    )
    NengajoEdition.PAPER_LANTERN -> GarlandPaletteColors(
        core = Color(0xFFFFE9B4),
        mid = Color(0xFFF2B652),
    )
    NengajoEdition.LIBRARY_SNOW -> GarlandPaletteColors(
        core = Color(0xFFFFEACC),
        mid = Color(0xFFCFA268),
    )
    NengajoEdition.FUJI_DAWN -> GarlandPaletteColors(
        core = Color(0xFFFFE2D4),
        mid = Color(0xFFEC8474),
    )
}

private data class EditionAtmosphere(
    val aurora1: Color,
    val aurora2: Color,
    val skyTint: Color,
    val glow: Color,
)

private fun editionAtmosphere(edition: NengajoEdition): EditionAtmosphere = when (edition) {
    NengajoEdition.FUSHIMI -> EditionAtmosphere(
        aurora1 = Color(0x57E86242),
        aurora2 = Color(0x3DFFC670),
        skyTint = Color(0x47EE8056),
        glow = Color(0x75E8724C),
    )
    NengajoEdition.KINTSUGI -> EditionAtmosphere(
        aurora1 = Color(0x5CF6CC6C),
        aurora2 = Color(0x3DCC8E34),
        skyTint = Color(0x47F2C868),
        glow = Color(0x70E5BD60),
    )
    NengajoEdition.HOKKAIDO -> EditionAtmosphere(
        aurora1 = Color(0x6166A8EB),
        aurora2 = Color(0x3DBCE0FF),
        skyTint = Color(0x5774B2EC),
        glow = Color(0x66A8CBE6),
    )
    NengajoEdition.TEAHOUSE -> EditionAtmosphere(
        aurora1 = Color(0x575CA886),
        aurora2 = Color(0x3DEEC676),
        skyTint = Color(0x4774B898),
        glow = Color(0x66E8C070),
    )
    NengajoEdition.CRANES -> EditionAtmosphere(
        aurora1 = Color(0x61F2928C),
        aurora2 = Color(0x42FFD6BA),
        skyTint = Color(0x57F49E92),
        glow = Color(0x6BE6826C),
    )
    NengajoEdition.OBSERVATORY -> EditionAtmosphere(
        aurora1 = Color(0x6658E0BA),
        aurora2 = Color(0x4DA484E6),
        skyTint = Color(0x5762E0BE),
        glow = Color(0x6B7ED6BC),
    )
    NengajoEdition.ONSEN -> EditionAtmosphere(
        aurora1 = Color(0x5C6CB4DC),
        aurora2 = Color(0x40E8BE7A),
        skyTint = Color(0x4F78B2D4),
        glow = Color(0x6692CBE6),
    )
    NengajoEdition.BAMBOO_MOON -> EditionAtmosphere(
        aurora1 = Color(0x6160C8A4),
        aurora2 = Color(0x42D2F0E4),
        skyTint = Color(0x5264BE9E),
        glow = Color(0x668CDCC0),
    )
    NengajoEdition.DARUMA_CRAFT -> EditionAtmosphere(
        aurora1 = Color(0x5CD64848),
        aurora2 = Color(0x42F2C670),
        skyTint = Color(0x4CC84246),
        glow = Color(0x6CE2685E),
    )
    NengajoEdition.SHRINE_BELL -> EditionAtmosphere(
        aurora1 = Color(0x5C788ED6),
        aurora2 = Color(0x42E2B262),
        skyTint = Color(0x4F6C7EC4),
        glow = Color(0x6AE0B46A),
    )
    NengajoEdition.KOTATSU_CAT -> EditionAtmosphere(
        aurora1 = Color(0x5CE89C4E),
        aurora2 = Color(0x40F8CE8C),
        skyTint = Color(0x4CD68C48),
        glow = Color(0x6CF2A858),
    )
    NengajoEdition.PAPER_LANTERN -> EditionAtmosphere(
        aurora1 = Color(0x614A7AE0),
        aurora2 = Color(0x47F6C868),
        skyTint = Color(0x545478CC),
        glow = Color(0x6EF4C66E),
    )
    NengajoEdition.LIBRARY_SNOW -> EditionAtmosphere(
        aurora1 = Color(0x54C89E68),
        aurora2 = Color(0x3D6C8EB8),
        skyTint = Color(0x47A8845A),
        glow = Color(0x66D8B078),
    )
    NengajoEdition.FUJI_DAWN -> EditionAtmosphere(
        aurora1 = Color(0x66F08A7C),
        aurora2 = Color(0x48F6C67E),
        skyTint = Color(0x57DC7E78),
        glow = Color(0x6EF0A484),
    )
}

private fun buildRadialGlowSprite(sizePx: Int, coreArgb: Int, midArgb: Int): ImageBitmap {
    val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bmp)
    val c = sizePx / 2f
    val transparentMid = (midArgb and 0x00FFFFFF)
    val paint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
        shader = RadialGradient(
            c,
            c,
            c,
            intArrayOf(coreArgb, midArgb, transparentMid),
            floatArrayOf(0f, 0.44f, 1f),
            Shader.TileMode.CLAMP,
        )
    }
    canvas.drawRect(0f, 0f, sizePx.toFloat(), sizePx.toFloat(), paint)
    return bmp.asImageBitmap()
}

private fun colorToArgbInt(color: Color, alphaOverride: Float = color.alpha): Int {
    val a = (alphaOverride.coerceIn(0f, 1f) * 255f).roundToInt()
    val r = (color.red * 255f).roundToInt()
    val g = (color.green * 255f).roundToInt()
    val b = (color.blue * 255f).roundToInt()
    return (a shl 24) or (r shl 16) or (g shl 8) or b
}

private fun buildGrayscaleColorFilter(contrast: Float = 1.18f, brightness: Float = 0f): ColorFilter {
    val t = 128f * (1f - contrast) + brightness
    val matrix = ColorMatrix(
        floatArrayOf(
            0.299f * contrast, 0.587f * contrast, 0.114f * contrast, 0f, t,
            0.299f * contrast, 0.587f * contrast, 0.114f * contrast, 0f, t,
            0.299f * contrast, 0.587f * contrast, 0.114f * contrast, 0f, t,
            0f, 0f, 0f, 1f, 0f,
        ),
    )
    return ColorFilter.colorMatrix(matrix)
}

private fun buildModeArtFilter(palette: WinterTreasuryPalette, isBg: Boolean): ColorFilter? {
    return when {
        palette.isEInk -> buildGrayscaleColorFilter(
            contrast = if (isBg) 1.16f else 1.22f,
            brightness = if (isBg) 28f else 0f,
        )
        palette.isAmoled && isBg -> {
            val c = 0.78f
            val t = -8f
            ColorFilter.colorMatrix(
                ColorMatrix(
                    floatArrayOf(
                        c, 0f, 0f, 0f, t,
                        0f, c, 0f, 0f, t,
                        0f, 0f, c, 0f, t,
                        0f, 0f, 0f, 1f, 0f,
                    ),
                ),
            )
        }
        !palette.isDark && isBg -> {
            val c = 0.94f
            val t = 22f
            ColorFilter.colorMatrix(
                ColorMatrix(
                    floatArrayOf(
                        c, 0f, 0f, 0f, t,
                        0f, c, 0f, 0f, t,
                        0f, 0f, c, 0f, t,
                        0f, 0f, 0f, 1f, 0f,
                    ),
                ),
            )
        }
        else -> null
    }
}

/**
 * Interactive diorama scene inside the Winter Treasury snow globe.
 *
 * Guarantees subpixel wire-to-pin alignment by deriving both the Canvas garland curves and
 * the five hanging ornament pivots from [WinterTreasuryGeometry] and translating both layers
 * by the exact same parallax offset. Freezes physics and animations at 0 FPS on E-Ink, when
 * a sheet is open, or when the lifecycle is not [Lifecycle.State.RESUMED].
 */
@Composable
fun WinterTreasurySceneContent(
    snapshot: WinterTreasurySnapshot,
    palette: WinterTreasuryPalette,
    editionMeta: WinterEditionMeta,
    activeSheet: WinterTreasuryRelic?,
    trayOpen: Boolean,
    onTrayOpenChange: (Boolean) -> Unit,
    onBackToHub: () -> Unit,
    onOpenRelic: (WinterTreasuryRelic) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isRussianScene = isWinterRussianLocale()
    val fallbackLockLabel = stringResource(AYMR.strings.winter_ornament_unlocks_later)
    val haptics = LocalAppHaptics.current
    val context = LocalContext.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    var showFarewellDialog by remember { mutableStateOf(false) }
    val sceneUiPrefs = remember { runCatching { Injekt.get<UiPreferences>() }.getOrNull() }
    val lifecycleOwner = LocalLifecycleOwner.current
    val lifecycleState by lifecycleOwner.lifecycle.currentStateAsState()
    val isResumed = lifecycleState.isAtLeast(Lifecycle.State.RESUMED)
    val shouldAnimate = !palette.isEInk && activeSheet == null && isResumed

    val garlandColors = remember(snapshot.edition) { editionGarlandColors(snapshot.edition) }
    val atmosphere = remember(snapshot.edition) { editionAtmosphere(snapshot.edition) }
    val bulbGlowSprite = remember(garlandColors) {
        buildRadialGlowSprite(
            sizePx = 64,
            coreArgb = colorToArgbInt(garlandColors.core, 0.96f),
            midArgb = colorToArgbInt(garlandColors.mid, 0.50f),
        )
    }
    val bgFilter = remember(palette.isDark, palette.isAmoled, palette.isEInk) {
        buildModeArtFilter(palette, isBg = true)
    }
    val artFilter = remember(palette.isDark, palette.isAmoled, palette.isEInk) {
        buildModeArtFilter(palette, isBg = false)
    }

    var lightsBright by remember { mutableStateOf(false) }
    var hapticsEnabled by remember { mutableStateOf(true) }
    var hintVisible by remember { mutableStateOf(true) }
    var lockHintText by remember { mutableStateOf<String?>(null) }
    var lockHintToken by remember { mutableLongStateOf(0L) }
    var activeWhisper by remember { mutableStateOf<ActiveWhisper?>(null) }
    var dedLineIdx by remember { mutableIntStateOf(0) }
    var snegLineIdx by remember { mutableIntStateOf(0) }
    var whisperToken by remember { mutableLongStateOf(0L) }

    // Auto-hide initial scene hint after 4.5s per visit (never persisted, so returning users get a soft reminder).
    LaunchedEffect(Unit) {
        delay(4_500L)
        hintVisible = false
    }

    // Auto-clear locked ornament hint after 2.5s.
    LaunchedEffect(lockHintToken) {
        if (lockHintText == null) return@LaunchedEffect
        val token = lockHintToken
        delay(2_500L)
        if (lockHintToken == token) {
            lockHintText = null
        }
    }

    val dedBounce = remember { Animatable(0f) }
    val snegBounce = remember { Animatable(0f) }
    val starBurst = remember { Animatable(0f) }
    val shakeAnim = remember { Animatable(0f) }

    // Auto-dismiss whisper after 3.2s.
    LaunchedEffect(activeWhisper?.token) {
        val current = activeWhisper ?: return@LaunchedEffect
        delay(WHISPER_AUTO_DISMISS_MS)
        if (activeWhisper?.token == current.token) {
            activeWhisper = null
        }
    }

    // Parallax and physics state stored in mutable holders so 60/30 FPS updates avoid recomposing chrome.
    var pointerActive by remember { mutableStateOf(false) }
    var pointerX by remember { mutableFloatStateOf(0f) }
    var pointerY by remember { mutableFloatStateOf(0f) }
    var pointerVx by remember { mutableFloatStateOf(0f) }
    var pointerVy by remember { mutableFloatStateOf(0f) }
    var pointerNormX by remember { mutableFloatStateOf(0f) }
    var pointerNormY by remember { mutableFloatStateOf(0f) }

    var parX by remember { mutableFloatStateOf(0f) }
    var parY by remember { mutableFloatStateOf(0f) }
    var timeSec by remember { mutableFloatStateOf(0f) }
    var blizzardEnergy by remember { mutableFloatStateOf(0f) }
    var garlandWave by remember { mutableFloatStateOf(0f) }
    var canvasTick by remember { mutableIntStateOf(0) }

    val pendulums = remember {
        WinterTreasuryRelic.entries.associateWith { PendulumState(it) }
    }
    val sparkles = remember { mutableListOf<StageSparkle>() }
    val rng = remember { Random(2027) }

    fun spawnBurst(x: Float, y: Float, count: Int, isGold: Boolean) {
        if (palette.isEInk) return
        repeat(count) { i ->
            if (sparkles.size >= MAX_SPARKLES) sparkles.removeAt(0)
            val ang = (2.0 * PI * i / count).toFloat() + (rng.nextFloat() - 0.5f) * 0.45f
            val spd = 1.4f + rng.nextFloat() * 3.8f
            sparkles.add(
                StageSparkle(
                    x = x,
                    y = y,
                    vx = cos(ang) * spd,
                    vy = sin(ang) * spd - if (isGold) 1.0f else 0.5f,
                    life = 1f,
                    decay = 0.018f + rng.nextFloat() * 0.020f,
                    radius = (1.6f + rng.nextFloat() * 2.5f) * density.density,
                    isGold = isGold,
                ),
            )
        }
    }

    val updatedLightsBright by rememberUpdatedState(lightsBright)
    val updatedHapticsEnabled by rememberUpdatedState(hapticsEnabled)

    fun fireHaptic(strong: Boolean = false) {
        if (!updatedHapticsEnabled || palette.isEInk) return
        // AppHaptics respects the user's HapticFeedbackMode and E-Ink setting.
        haptics.tap()
    }

    // Zero out parallax and motion immediately when entering E-Ink mode.
    LaunchedEffect(palette.isEInk) {
        if (palette.isEInk) {
            parX = 0f
            parY = 0f
            pointerActive = false
            pointerNormX = 0f
            pointerNormY = 0f
            blizzardEnergy = 0f
            garlandWave = 0f
            sparkles.clear()
            pendulums.values.forEach { p ->
                p.angle = 0f
                p.velocity = 0f
                p.dragging = false
                p.syncToCompose()
            }
            canvasTick++
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(palette.bg)
            .graphicsLayer {
                if (!palette.isEInk) {
                    val s = shakeAnim.value
                    translationX = s * 7.dp.toPx()
                    rotationZ = s * 1.1f
                }
            },
    ) {
        val stageWidthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val stageHeightPx = constraints.maxHeight.toFloat().coerceAtLeast(1f)
        val widthDp = maxWidth
        val isCompact = widthDp < 375.dp
        val anchors = remember(stageWidthPx, stageHeightPx) {
            resolveOrnamentAnchors(stageWidthPx, stageHeightPx)
        }

        val flakes = remember(stageWidthPx, stageHeightPx) {
            List(FLAKE_COUNT) { i ->
                val layer = when {
                    i < 46 -> 0
                    i < 72 -> 1
                    else -> 2
                }
                val rDp = when (layer) {
                    0 -> 4.8f + rng.nextFloat() * 2.6f
                    1 -> 7.8f + rng.nextFloat() * 3.4f
                    else -> 12.2f + rng.nextFloat() * 4.2f
                }
                StageSnowflake(
                    layer = layer,
                    x = rng.nextFloat() * stageWidthPx,
                    y = rng.nextFloat() * stageHeightPx,
                    vx = (rng.nextFloat() - 0.5f) * (0.28f + layer * 0.2f),
                    vy = 0.40f + layer * 0.48f + rng.nextFloat() * 0.48f,
                    radius = rDp * density.density,
                    alpha = when (layer) {
                        0 -> 0.42f
                        1 -> 0.78f
                        else -> 0.56f
                    },
                    phase = rng.nextFloat() * (2f * PI.toFloat()),
                    archetype = WinterCrystalArchetype.entries[i % WinterCrystalArchetype.entries.size],
                    rotationDeg = rng.nextFloat() * 360f,
                    rotSpeedDeg = (rng.nextFloat() - 0.5f) * (36f + layer * 24f),
                )
            }
        }

        // Unified frame loop paused automatically on E-Ink, open sheet, or non-RESUMED lifecycle.
        LaunchedEffect(shouldAnimate, stageWidthPx, stageHeightPx) {
            if (!shouldAnimate) return@LaunchedEffect
            var lastNanos = 0L
            while (true) {
                withFrameNanos { frameNanos ->
                    if (lastNanos == 0L) {
                        lastNanos = frameNanos
                        return@withFrameNanos
                    }
                    val dt = ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0.001f, MAX_PHYSICS_DT)
                    lastNanos = frameNanos
                    timeSec += dt

                    val maxParX = 6.5f * density.density
                    val maxParY = 4.5f * density.density
                    val targetX = -pointerNormX * maxParX + sin(timeSec * 0.45f) * 1.2f * density.density
                    val targetY = -pointerNormY * maxParY + cos(timeSec * 0.35f) * 0.9f * density.density
                    val smooth = 1f - 0.01f.pow(dt)
                    parX += (targetX - parX) * smooth
                    parY += (targetY - parY) * smooth

                    // Damped harmonic pendulum integration for all 5 ornaments.
                    val damping = 0.28f.pow(dt)
                    for (anchor in anchors) {
                        val p = pendulums.getValue(anchor.relic)
                        if (!p.dragging) {
                            val normLen = (anchor.cordLengthDp / 28f).coerceAtLeast(0.5f)
                            val accel = -(GRAVITY_ACCEL / normLen) * sin(p.angle) / anchor.mass
                            val breeze = sin(timeSec * 1.25f + anchor.xPx * 0.02f) * 0.045f
                            p.velocity += (accel + breeze) * dt
                            p.velocity *= damping
                            p.angle =
                                (p.angle + p.velocity * dt).coerceIn(-MAX_PENDULUM_ANGLE_RAD, MAX_PENDULUM_ANGLE_RAD)
                            p.syncToCompose()
                        }
                    }

                    garlandWave = (garlandWave - dt * 0.72f).coerceAtLeast(0f)
                    blizzardEnergy = (blizzardEnergy - dt * 0.48f).coerceAtLeast(0f)

                    // Update snow crystals with vortex + blizzard impulse.
                    val pxScale = density.density * (dt * 60f)
                    val vortexRadius = 88f * density.density
                    for (f in flakes) {
                        if (blizzardEnergy > 0.02f) {
                            f.vx += sin(f.y * 0.015f + timeSec * 7f) * blizzardEnergy * 0.32f
                            f.vy += (cos(f.x * 0.012f + timeSec * 5f) - 0.15f) * blizzardEnergy * 0.36f
                        }
                        if (pointerActive) {
                            val dx = f.x - pointerX
                            val dy = f.y - pointerY
                            val dist = hypot(dx, dy)
                            if (dist < vortexRadius && dist > 1f) {
                                val pull = (1f - dist / vortexRadius) * 0.48f * (f.layer + 1)
                                f.vx += (pointerVx * 0.025f - (dy / dist) * 0.18f) * pull
                                f.vy += (pointerVy * 0.025f + (dx / dist) * 0.18f) * pull
                            }
                        }
                        val tvx = sin(timeSec * 0.8f + f.phase) * (0.28f + f.layer * 0.16f) +
                            pointerNormX * (f.layer + 1) * 0.22f
                        val tvy = 0.40f + f.layer * 0.48f
                        f.vx += (tvx - f.vx) * 0.08f
                        f.vy += (tvy - f.vy) * 0.08f
                        f.x += f.vx * pxScale
                        f.y += f.vy * pxScale
                        if (f.y > stageHeightPx + 12f * density.density) {
                            f.y = -10f * density.density
                            f.x = rng.nextFloat() * stageWidthPx
                        }
                        if (f.y < -16f * density.density) f.y = stageHeightPx + 8f * density.density
                        if (f.x < -12f * density.density) f.x = stageWidthPx + 10f * density.density
                        if (f.x > stageWidthPx + 12f * density.density) f.x = -10f * density.density
                        f.rotationDeg += (f.rotSpeedDeg + blizzardEnergy * 110f) * dt
                    }

                    // Update sparkle bursts.
                    var idx = sparkles.size - 1
                    while (idx >= 0) {
                        val s = sparkles[idx]
                        s.x += s.vx * pxScale
                        s.y += s.vy * pxScale
                        s.vx *= 0.94f
                        s.vy *= 0.94f
                        s.vy += if (s.isGold) 0.03f * dt * 60f else 0.05f * dt * 60f
                        s.life -= s.decay * (dt * 60f)
                        if (s.life <= 0f) {
                            sparkles.removeAt(idx)
                        }
                        idx--
                    }
                    pointerVx *= 0.7f
                    pointerVy *= 0.7f
                    canvasTick++
                }
            }
        }

        fun triggerShake() {
            hintVisible = false
            if (trayOpen) onTrayOpenChange(false)
            fireHaptic(strong = true)
            if (palette.isEInk) return
            blizzardEnergy = 1f
            garlandWave = 1f
            anchors.forEachIndexed { idx, anchor ->
                val p = pendulums.getValue(anchor.relic)
                p.velocity += (if (idx % 2 == 0) 1f else -1f) * (5.0f + rng.nextFloat() * 2.5f)
            }
            spawnBurst(stageWidthPx * 0.5f, stageHeightPx * 0.50f, 28, isGold = false)
            spawnBurst(stageWidthPx * 0.5f, stageHeightPx * 0.30f, 14, isGold = true)
            scope.launch {
                shakeAnim.snapTo(0f)
                val keyframes = listOf(-1f, 0.9f, -0.65f, 0.45f, -0.22f, 0f)
                for (target in keyframes) {
                    shakeAnim.animateTo(target, tween(durationMillis = 72))
                }
            }
        }

        fun triggerStarTap() {
            hintVisible = false
            if (trayOpen) onTrayOpenChange(false)
            fireHaptic(strong = false)
            if (palette.isEInk) return
            garlandWave = 1f
            spawnBurst(stageWidthPx * 0.5f, stageHeightPx * 0.285f, 28, isGold = true)
            anchors.forEachIndexed { idx, anchor ->
                val p = pendulums.getValue(anchor.relic)
                p.velocity += (if (idx % 2 == 0) 1f else -1f) * 1.4f
            }
            scope.launch {
                starBurst.snapTo(0f)
                starBurst.animateTo(1f, tween(durationMillis = 150))
                starBurst.animateTo(0f, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMediumLow))
            }
        }

        // Dimensions for grounded cast (proportionally matched to 390×844 reference).
        val treeWidthDp = (284f * (widthDp.value / WINTER_TREASURY_REF_WIDTH)).coerceIn(244f, 332f).dp
        val treeBottomDp = (182f * (stageHeightPx / density.density / WINTER_TREASURY_REF_HEIGHT))
            .coerceIn(144f, 222f).dp
        val dedWidthDp = (146f * (widthDp.value / WINTER_TREASURY_REF_WIDTH)).coerceIn(124f, 170f).dp
        val snegWidthDp = (102f * (widthDp.value / WINTER_TREASURY_REF_WIDTH)).coerceIn(88f, 120f).dp
        val charBottomDp = (148f * (stageHeightPx / density.density / WINTER_TREASURY_REF_HEIGHT))
            .coerceIn(118f, 184f).dp
        val dedLeftDp = if (isCompact) 4.dp else 6.dp
        val snegRightDp = if (isCompact) 10.dp else 12.dp

        val statusBarTopPx = with(density) {
            WindowInsets.statusBars.asPaddingValues().calculateTopPadding().toPx()
        }
        val topSafeWhisperInsetPx = statusBarTopPx + with(density) { 68.dp.toPx() }

        // Pre-allocate Canvas paths outside draw lambdas.
        val upperGarlandPath = remember { Path() }
        val lowerWirePath = remember { Path() }
        val domeOuterPath = remember { Path().apply { fillType = PathFillType.EvenOdd } }
        val domeRimPath = remember { Path() }
        val domeLeftSheenWide = remember { Path() }
        val domeLeftSheenThin = remember { Path() }
        val domeRightSheenWide = remember { Path() }
        val domeRightSheenThin = remember { Path() }

        // Parallax tracking & tap-outside dismissal container.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(palette.isEInk, trayOpen) {
                    if (palette.isEInk) return@pointerInput
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        pointerX = down.position.x
                        pointerY = down.position.y
                        pointerNormX = (down.position.x / size.width.toFloat()) * 2f - 1f
                        pointerNormY = (down.position.y / size.height.toFloat()) * 2f - 1f
                        pointerActive = true
                        while (true) {
                            val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) {
                                pointerActive = false
                                pointerNormX = 0f
                                pointerNormY = 0f
                                break
                            }
                            val delta = change.positionChange()
                            pointerVx = delta.x.coerceIn(-28f, 28f)
                            pointerVy = delta.y.coerceIn(-28f, 28f)
                            pointerX = change.position.x
                            pointerY = change.position.y
                            pointerNormX = (change.position.x / size.width.toFloat()) * 2f - 1f
                            pointerNormY = (change.position.y / size.height.toFloat()) * 2f - 1f
                        }
                    }
                }
                .pointerInput(trayOpen) {
                    detectTapGestures(
                        onTap = {
                            if (trayOpen) onTrayOpenChange(false)
                        },
                        onDoubleTap = {
                            if (!trayOpen) triggerShake()
                        },
                    )
                },
        ) {
            // ── Layer 1: Background stage (1.0x parallax) ──
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        if (!palette.isEInk) {
                            translationX = parX
                            translationY = parY
                            scaleX = 1.045f
                            scaleY = 1.045f
                        }
                    },
            ) {
                Image(
                    painter = painterResource(R.drawable.winter_treasury_stage_bg),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    alignment = Alignment.Center,
                    colorFilter = bgFilter,
                    modifier = Modifier.fillMaxSize(),
                )
                val showAuroraArt = snapshot.auroraSkyUnlocked && snapshot.auroraSkyEnabled
                val auroraArtAlpha by animateFloatAsState(
                    targetValue = if (showAuroraArt) 1f else 0f,
                    animationSpec = if (palette.isEInk) tween(0) else tween(durationMillis = 900),
                    label = "auroraArtAlpha",
                )
                if (auroraArtAlpha > 0.005f) {
                    Image(
                        painter = painterResource(R.drawable.winter_treasury_stage_bg_aurora),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        alignment = Alignment.Center,
                        colorFilter = bgFilter,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer { alpha = auroraArtAlpha },
                    )
                }

                // Edition atmosphere tint & festive bloom (hidden in E-Ink).
                if (!palette.isEInk) {
                    val bloomAlpha by animateFloatAsState(
                        targetValue = if (lightsBright) 1f else 0.46f,
                        animationSpec = tween(durationMillis = 420),
                        label = "festiveBloom",
                    )
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        if (palette.isAmoled) {
                            drawCircle(
                                brush = Brush.radialGradient(
                                    0f to atmosphere.skyTint,
                                    0.68f to Color.Transparent,
                                    center = Offset(size.width * 0.5f, size.height * 0.2f),
                                    radius = size.width * 0.85f,
                                ),
                                center = Offset(size.width * 0.5f, size.height * 0.2f),
                                radius = size.width * 0.85f,
                            )
                            drawRect(
                                brush = Brush.verticalGradient(
                                    0f to Color.Black.copy(alpha = 0.74f),
                                    0.44f to Color.Black.copy(alpha = 0.16f),
                                    1f to Color.Black.copy(alpha = 0.80f),
                                ),
                            )
                        } else if (!palette.isDark) {
                            drawCircle(
                                brush = Brush.radialGradient(
                                    0f to atmosphere.aurora1.copy(alpha = 0.30f),
                                    0.65f to Color.Transparent,
                                    center = Offset(size.width * 0.25f, size.height * 0.20f),
                                    radius = size.width * 0.7f,
                                ),
                                center = Offset(size.width * 0.25f, size.height * 0.20f),
                                radius = size.width * 0.7f,
                            )
                            drawRect(
                                brush = Brush.verticalGradient(
                                    0f to Color(0x42F6F2EB),
                                    0.55f to Color(0x1EF4F2EC),
                                    1f to Color(0x70F6F2EB),
                                ),
                            )
                        } else {
                            drawCircle(
                                brush = Brush.radialGradient(
                                    0f to atmosphere.aurora1,
                                    0.66f to Color.Transparent,
                                    center = Offset(size.width * 0.24f, size.height * 0.18f),
                                    radius = size.width * 0.72f,
                                ),
                                center = Offset(size.width * 0.24f, size.height * 0.18f),
                                radius = size.width * 0.72f,
                            )
                            drawCircle(
                                brush = Brush.radialGradient(
                                    0f to atmosphere.aurora2,
                                    0.64f to Color.Transparent,
                                    center = Offset(size.width * 0.78f, size.height * 0.26f),
                                    radius = size.width * 0.68f,
                                ),
                                center = Offset(size.width * 0.78f, size.height * 0.26f),
                                radius = size.width * 0.68f,
                            )
                            drawRect(
                                brush = Brush.verticalGradient(
                                    0f to Color(0x47060A12),
                                    0.40f to Color.Transparent,
                                    1f to Color(0x4D080C14),
                                ),
                            )
                        }
                        // Warm festive hearth bloom behind the spruce.
                        drawCircle(
                            brush = Brush.radialGradient(
                                0f to Color(0x38FFCE78).copy(alpha = 0.24f * bloomAlpha),
                                0.72f to Color.Transparent,
                                center = Offset(size.width * 0.5f, size.height * 0.54f),
                                radius = size.width * 0.68f,
                            ),
                            center = Offset(size.width * 0.5f, size.height * 0.54f),
                            radius = size.width * 0.68f,
                        )
                    }
                }
            }

            // ── Layer 2: Spruce Tree + its ground shadow inside ONE wrapper (0.38x / 0.24x) ──
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = treeBottomDp)
                    .width(treeWidthDp)
                    .graphicsLayer {
                        if (!palette.isEInk) {
                            translationX = parX * 0.38f
                            translationY = parY * 0.24f
                        }
                    },
                contentAlignment = Alignment.BottomCenter,
            ) {
                // Ground shadow anchored inside the same wrapper as the tree.
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .width(treeWidthDp * 0.48f)
                        .height(22.dp)
                        .background(
                            brush = Brush.radialGradient(
                                0f to if (palette.isEInk) Color(0x47111111) else Color(0x9E0C1626),
                                0.52f to if (palette.isEInk) Color.Transparent else Color(0x47101C30),
                                1f to Color.Transparent,
                            ),
                            shape = CircleShape,
                        ),
                )

                // Breathing star flare on the treetop (hidden in E-Ink).
                if (!palette.isEInk) {
                    val pulse = 0.94f + 0.14f * sin(timeSec * 2.15f)
                    val flareScale = pulse + starBurst.value * 0.85f
                    val flareAlpha = (0.72f + 0.28f * sin(timeSec * 2.15f)).coerceAtMost(1f) + starBurst.value * 0.3f
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .offset(y = (-6).dp)
                            .size(104.dp)
                            .graphicsLayer {
                                scaleX = flareScale
                                scaleY = flareScale
                                alpha = flareAlpha.coerceIn(0f, 1f)
                            }
                            .background(
                                brush = Brush.radialGradient(
                                    0f to Color(0xEBFFE898),
                                    0.38f to Color(0x5CFFC456),
                                    0.72f to Color.Transparent,
                                ),
                                shape = CircleShape,
                            ),
                    )
                }

                Image(
                    painter = painterResource(R.drawable.winter_treasury_tree),
                    contentDescription = stringResource(AYMR.strings.winter_scene_tree_cd),
                    contentScale = ContentScale.FillWidth,
                    colorFilter = artFilter,
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            if (!palette.isEInk && lightsBright) {
                                alpha = 1f
                            }
                        },
                )

                // Invisible tap zone for the treetop star.
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .offset(y = 2.dp)
                        .size(72.dp)
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClickLabel = stringResource(AYMR.strings.winter_scene_star_cd),
                        ) { triggerStarTap() },
                )
            }

            // ── Layer 3: Ded Moroz + Snegurochka + their ground shadows in ONE wrapper (-0.18x / -0.10x) ──
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        if (!palette.isEInk) {
                            translationX = parX * -0.18f
                            translationY = parY * -0.10f
                        }
                    },
            ) {
                val isRussian = isWinterRussianLocale()
                if (snapshot.isFarewell) {
                    // Act IV Farewell (Jan 13–14): Ded Moroz & Snegurochka depart, leaving only the Last Ember
                    // brazier grounded cleanly on the open snow below the tree trunk.
                    val emberBottomDp = (charBottomDp - 52.dp).coerceAtLeast(86.dp)
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = emberBottomDp)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClickLabel = stringResource(AYMR.strings.winter_farewell_title),
                            ) {
                                fireHaptic(strong = false)
                                showFarewellDialog = true
                            },
                        contentAlignment = Alignment.BottomCenter,
                    ) {
                        // Crisp snow-contact shadow anchored directly beneath the brazier's ceramic feet.
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .offset(y = 6.dp)
                                .width(102.dp)
                                .height(20.dp)
                                .background(
                                    brush = Brush.radialGradient(
                                        0f to if (palette.isEInk) Color(0x55111111) else Color(0xB8090D16),
                                        0.55f to if (palette.isEInk) Color.Transparent else Color(0x4D0D1420),
                                        1f to Color.Transparent,
                                    ),
                                    shape = CircleShape,
                                ),
                        )
                        if (!palette.isEInk) {
                            val emberPulse = 0.72f + 0.28f * sin(timeSec * 1.9f)
                            // Warm orange bounce light spilling onto the surrounding snow.
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .offset(y = 14.dp)
                                    .width(196.dp)
                                    .height(54.dp)
                                    .graphicsLayer { alpha = emberPulse.coerceIn(0f, 1f) }
                                    .background(
                                        brush = Brush.radialGradient(
                                            0f to Color(0x88FF9642),
                                            0.48f to Color(0x36C85224),
                                            0.82f to Color.Transparent,
                                        ),
                                        shape = CircleShape,
                                    ),
                            )
                            // Soft upward hearth bloom cradling the glowing coal.
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .offset(y = (-14).dp)
                                    .size(136.dp)
                                    .graphicsLayer { alpha = (emberPulse * 0.85f).coerceIn(0f, 1f) }
                                    .background(
                                        brush = Brush.radialGradient(
                                            0f to Color(0x88FFAC58),
                                            0.45f to Color(0x2EC84E24),
                                            0.78f to Color.Transparent,
                                        ),
                                        shape = CircleShape,
                                    ),
                            )
                        }
                        Image(
                            painter = painterResource(R.drawable.winter_treasury_last_ember),
                            contentDescription = stringResource(AYMR.strings.winter_farewell_title),
                            contentScale = ContentScale.Fit,
                            colorFilter = artFilter,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .size(98.dp),
                        )
                    }
                } else {
                    // Ground shadow under Ded Moroz.
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(start = dedLeftDp + 14.dp, bottom = charBottomDp - 4.dp)
                            .width(dedWidthDp * 0.80f)
                            .height(20.dp)
                            .background(
                                brush = Brush.radialGradient(
                                    0f to if (palette.isEInk) Color(0x47111111) else Color(0x9E0C1626),
                                    0.52f to if (palette.isEInk) Color.Transparent else Color(0x47101C30),
                                    1f to Color.Transparent,
                                ),
                                shape = CircleShape,
                            ),
                    )

                    // Ground shadow under Snegurochka.
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = snegRightDp + 10.dp, bottom = charBottomDp - 4.dp)
                            .width(snegWidthDp * 0.86f)
                            .height(20.dp)
                            .background(
                                brush = Brush.radialGradient(
                                    0f to if (palette.isEInk) Color(0x47111111) else Color(0x9E0C1626),
                                    0.52f to if (palette.isEInk) Color.Transparent else Color(0x47101C30),
                                    1f to Color.Transparent,
                                ),
                                shape = CircleShape,
                            ),
                    )

                    val dedLines = DED_WHISPER_LINE_RES.map { stringResource(it) }
                    val snegLines = SNEG_WHISPER_LINE_RES.map { stringResource(it) }
                    // Ded Moroz (left hero).
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(start = dedLeftDp, bottom = charBottomDp)
                            .width(dedWidthDp)
                            .graphicsLayer {
                                transformOrigin = TransformOrigin(0.5f, 0.96f)
                                if (!palette.isEInk) {
                                    val b = dedBounce.value
                                    scaleX = 1f + b * 0.055f
                                    scaleY = 1f - b * 0.035f
                                    translationY = -b * 8.dp.toPx()
                                    rotationZ = -b * 2.2f
                                }
                            }
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClickLabel = stringResource(AYMR.strings.winter_scene_ded_moroz),
                            ) {
                                hintVisible = false
                                if (trayOpen) onTrayOpenChange(false)
                                fireHaptic(strong = false)
                                val line = dedLines[dedLineIdx % dedLines.size]
                                dedLineIdx++
                                whisperToken++
                                activeWhisper = ActiveWhisper(WhisperSpeaker.DED, line, whisperToken)
                                spawnBurst(stageWidthPx * 0.30f, stageHeightPx * 0.58f, 22, isGold = true)
                                if (!palette.isEInk) {
                                    scope.launch {
                                        dedBounce.snapTo(0f)
                                        dedBounce.animateTo(1f, tween(durationMillis = 120))
                                        dedBounce.animateTo(
                                            0f,
                                            spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMediumLow),
                                        )
                                    }
                                }
                            },
                    ) {
                        if (!palette.isEInk) {
                            val flicker = 0.74f + 0.26f * sin(timeSec * 2.5f)
                            val lgScale = 0.96f + 0.12f * sin(timeSec * 2.5f) + dedBounce.value * 0.55f
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .offset(x = (-10).dp, y = 20.dp)
                                    .size(66.dp)
                                    .graphicsLayer {
                                        scaleX = lgScale
                                        scaleY = lgScale
                                        alpha = flicker.coerceIn(0f, 1f)
                                    }
                                    .background(
                                        brush = Brush.radialGradient(
                                            0f to Color(0xE6FFD678),
                                            0.44f to Color(0x4DFFA23E),
                                            0.72f to Color.Transparent,
                                        ),
                                        shape = CircleShape,
                                    ),
                            )
                        }
                        Image(
                            painter = painterResource(R.drawable.winter_treasury_ded_moroz),
                            contentDescription = stringResource(AYMR.strings.winter_scene_ded_moroz),
                            contentScale = ContentScale.FillWidth,
                            colorFilter = artFilter,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    // Snegurochka (right hero).
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = snegRightDp, bottom = charBottomDp)
                            .width(snegWidthDp)
                            .graphicsLayer {
                                transformOrigin = TransformOrigin(0.5f, 0.96f)
                                if (!palette.isEInk) {
                                    val b = snegBounce.value
                                    scaleX = 1f + b * 0.05f
                                    scaleY = 1f + b * 0.03f
                                    translationY = -b * 9.dp.toPx()
                                    rotationZ = b * 3.0f
                                }
                            }
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClickLabel = stringResource(AYMR.strings.winter_scene_snegurochka),
                            ) {
                                hintVisible = false
                                if (trayOpen) onTrayOpenChange(false)
                                fireHaptic(strong = false)
                                val line = snegLines[snegLineIdx % snegLines.size]
                                snegLineIdx++
                                whisperToken++
                                activeWhisper = ActiveWhisper(WhisperSpeaker.SNEG, line, whisperToken)
                                spawnBurst(stageWidthPx * 0.74f, stageHeightPx * 0.63f, 24, isGold = false)
                                if (!palette.isEInk) {
                                    scope.launch {
                                        snegBounce.snapTo(0f)
                                        snegBounce.animateTo(1f, tween(durationMillis = 120))
                                        snegBounce.animateTo(
                                            0f,
                                            spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMediumLow),
                                        )
                                    }
                                }
                            },
                    ) {
                        if (!palette.isEInk) {
                            val shimmer = 0.65f + 0.35f * sin(timeSec * 2.24f)
                            val cgScale = 0.94f + 0.16f * sin(timeSec * 2.24f) + snegBounce.value * 0.55f
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .offset(x = (-4).dp, y = 74.dp)
                                    .size(64.dp)
                                    .graphicsLayer {
                                        scaleX = cgScale
                                        scaleY = cgScale
                                        alpha = shimmer.coerceIn(0f, 1f)
                                    }
                                    .background(
                                        brush = Brush.radialGradient(
                                            0f to Color(0xE6FFF2C8),
                                            0.42f to Color(0x52B8E6FF),
                                            0.72f to Color.Transparent,
                                        ),
                                        shape = CircleShape,
                                    ),
                            )
                        }
                        Image(
                            painter = painterResource(R.drawable.winter_treasury_snegurochka),
                            contentDescription = stringResource(AYMR.strings.winter_scene_snegurochka),
                            contentScale = ContentScale.FillWidth,
                            colorFilter = artFilter,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                // Subtle foreground snow drift nestling boots into the snowbank (hidden in E-Ink).
                if (!palette.isEInk) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(172.dp)
                            .background(
                                brush = Brush.verticalGradient(
                                    0f to Color.Transparent,
                                    0.42f to if (palette.isDark) Color(0x240E1622) else Color(0x2ED7E2EE),
                                    1f to if (palette.isAmoled) {
                                        Color(0xC2000000)
                                    } else if (palette.isDark) {
                                        Color(0x9E080C14)
                                    } else {
                                        Color(0x3D1E2630)
                                    },
                                ),
                            ),
                    )
                }
            }

            // ── Layer 4A: Unified Garland Wires + Snowflakes + Sparkles Canvas ──
            // Uses EXACT same (ornOffX, ornOffY) as the ornaments layer so pins NEVER drift!
            Canvas(modifier = Modifier.fillMaxSize()) {
                // Consume tick so Canvas redraws on physics ticks without recomposing the screen.
                val tick = canvasTick
                val ornOffX = if (palette.isEInk) 0f else parX * -0.26f
                val ornOffY = if (palette.isEInk) 0f else parY * -0.15f

                // Draw garland curves and glowing bulbs with exact WinterTreasuryGeometry math.
                translate(left = ornOffX, top = ornOffY) {
                    drawGarlandCurves(
                        widthPx = size.width,
                        heightPx = size.height,
                        upperPath = upperGarlandPath,
                        lowerPath = lowerWirePath,
                        anchors = anchors,
                        bulbGlowSprite = bulbGlowSprite,
                        timeSec = timeSec,
                        garlandWave = if (snapshot.isTriptychComplete && !palette.isEInk) {
                            garlandWave.coerceAtLeast(0.32f)
                        } else {
                            garlandWave
                        },
                        lightsBright = updatedLightsBright,
                        pointerActive = pointerActive,
                        pointerX = pointerX - ornOffX,
                        pointerY = pointerY - ornOffY,
                        isEInk = palette.isEInk,
                    )
                }

                // Draw faceted 6-pointed crystal snowflakes.
                val drawCount = if (palette.isEInk) STATIC_EINK_FLAKE_COUNT else flakes.size
                val snowTint = if (palette.isEInk) {
                    Color(0xFF111111)
                } else if (!palette.isDark) {
                    Color(0xFFFFFFFF)
                } else {
                    Color(0xFFF4F8FF)
                }
                for (i in 0 until drawCount) {
                    val f = flakes[i]
                    val drawSize = if (palette.isEInk) {
                        (f.radius * 0.9f).coerceAtLeast(
                            6f * density.density,
                        )
                    } else {
                        f.radius
                    }
                    val drawAlpha = if (palette.isEInk) 0.34f else f.alpha
                    drawCrystalSprite(
                        archetype = f.archetype,
                        topLeft = Offset(f.x - drawSize / 2f, f.y - drawSize / 2f),
                        sizePx = drawSize,
                        tint = snowTint,
                        alpha = drawAlpha,
                        rotationDegrees = f.rotationDeg,
                    )
                }

                // Draw burst sparkles (skipped in E-Ink).
                if (!palette.isEInk && tick >= 0) {
                    for (s in sparkles) {
                        val color = if (s.isGold) {
                            Color(0xFFFFE086).copy(alpha = s.life.coerceIn(0f, 1f))
                        } else {
                            Color(0xFFCDF0FF).copy(alpha = s.life.coerceIn(0f, 1f))
                        }
                        drawCircle(
                            color = color,
                            radius = (s.radius * s.life).coerceAtLeast(0.5f),
                            center = Offset(s.x, s.y),
                        )
                    }
                }
            }

            // ── Layer 4B: 5 Physics-Driven Hanging Ornaments (EXACT same ornOffX/ornOffY) ──
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        if (!palette.isEInk) {
                            translationX = parX * -0.26f
                            translationY = parY * -0.15f
                        }
                    },
            ) {
                for (anchor in anchors) {
                    val p = pendulums.getValue(anchor.relic)
                    val availability = snapshot.availabilityOf(anchor.relic)
                    val locked = availability.isLockedState()
                    val equipped = !locked && when (anchor.relic) {
                        WinterTreasuryRelic.NENGAJO -> true
                        WinterTreasuryRelic.THEME -> snapshot.themeApplied
                        WinterTreasuryRelic.WASHI -> snapshot.washiApplied
                        WinterTreasuryRelic.RING -> snapshot.ringEnabled
                        WinterTreasuryRelic.HATSUYOMI -> snapshot.hatsuyomiTitle.isNotBlank()
                    }
                    HangingOrnament(
                        anchor = anchor,
                        pendulum = p,
                        equipped = equipped,
                        locked = locked,
                        editionMeta = editionMeta,
                        snapshot = snapshot,
                        palette = palette,
                        artFilter = artFilter,
                        onDragStarted = {
                            hintVisible = false
                            if (trayOpen) onTrayOpenChange(false)
                        },
                        onShortTap = {
                            fireHaptic(strong = false)
                            if (!palette.isEInk) {
                                p.velocity += if (rng.nextBoolean()) 1.6f else -1.6f
                            }
                            if (locked) {
                                hintVisible = false
                                if (trayOpen) onTrayOpenChange(false)
                                lockHintText = availability.shortLockLabel(isRussianScene) ?: fallbackLockLabel
                                lockHintToken += 1L
                            } else {
                                onOpenRelic(anchor.relic)
                            }
                        },
                        onReleaseSwing = {
                            if (!palette.isEInk) fireHaptic(strong = false)
                        },
                    )
                }
            }

            // ── Layer 5: Curved Bell-Dome Glass Overlay (hidden on E-Ink) ──
            if (!palette.isEInk) {
                val domeShadeColor = when {
                    palette.isAmoled -> Color(0xE0000000)
                    palette.isDark -> Color(0x8004090A)
                    else -> Color(0x70EBEAE2)
                }
                val domeRimColor = if (palette.isDark) {
                    Color(0x3DF4F2EC)
                } else {
                    Color(0x2E161B18)
                }
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawBellDomeOverlay(
                        outerPath = domeOuterPath,
                        rimPath = domeRimPath,
                        leftSheenWide = domeLeftSheenWide,
                        leftSheenThin = domeLeftSheenThin,
                        rightSheenWide = domeRightSheenWide,
                        rightSheenThin = domeRightSheenThin,
                        shadeColor = domeShadeColor,
                        rimColor = domeRimColor,
                    )
                }
            }

            // ── Layer 6: Polished Character Whisper Speech Bubble ──
            var lastWhisper by remember { mutableStateOf<ActiveWhisper?>(null) }
            if (activeWhisper != null) {
                lastWhisper = activeWhisper
            }
            lastWhisper?.let { whisper ->
                var measuredBubbleSize by remember(whisper.token) { mutableStateOf(IntSize.Zero) }
                val marginPx = with(density) { 12.dp.toPx() }
                val maxBubbleWidthPx = with(density) { 154.dp.toPx() }
                val estWidthPx = if (measuredBubbleSize.width > 0) {
                    measuredBubbleSize.width.toFloat()
                } else {
                    maxBubbleWidthPx
                }
                val estHeightPx = if (measuredBubbleSize.height > 0) {
                    measuredBubbleSize.height.toFloat()
                } else {
                    with(density) { 64.dp.toPx() }
                }
                val anchorX = if (whisper.speaker == WhisperSpeaker.DED) {
                    with(density) { dedLeftDp.toPx() + dedWidthDp.toPx() * 0.46f }
                } else {
                    // Nudged slightly right toward kokoshnik crown so 3-line quotes never graze the 初読 seal.
                    stageWidthPx - with(density) { snegRightDp.toPx() + snegWidthDp.toPx() * 0.38f }
                }
                val charHeightPx = if (whisper.speaker == WhisperSpeaker.DED) {
                    with(density) { dedWidthDp.toPx() * (1024f / 553f) }
                } else {
                    with(density) { snegWidthDp.toPx() * (1024f / 371f) }
                }
                val charTopY = stageHeightPx - with(density) { charBottomDp.toPx() } - charHeightPx
                val ornamentRelic = if (whisper.speaker == WhisperSpeaker.DED) {
                    WinterTreasuryRelic.WASHI
                } else {
                    WinterTreasuryRelic.RING
                }
                val ornamentAnchor = anchors.firstOrNull { it.relic == ornamentRelic }
                val ornamentBottomPx = if (ornamentAnchor != null) {
                    val bodyHeightDp = if (ornamentRelic == WinterTreasuryRelic.WASHI) 60f else 58f
                    ornamentAnchor.yPx + with(density) { (ornamentAnchor.cordLengthDp + bodyHeightDp).dp.toPx() }
                } else {
                    0f
                }
                val desiredAnchorTopY = if (whisper.speaker == WhisperSpeaker.DED) {
                    // Sit slightly lower than the outer PNG bound so the bubble stays cleanly clear of the washi lantern.
                    val minClear = ornamentBottomPx + with(density) { 8.dp.toPx() } + estHeightPx
                    maxOf(charTopY + with(density) { 6.dp.toPx() }, minClear)
                        .coerceAtMost(charTopY + with(density) { 26.dp.toPx() })
                } else {
                    // Keep Snegurochka's bubble cleanly below the filigree ring ornament without covering her eyes.
                    val minClear = ornamentBottomPx + with(density) { 8.dp.toPx() } + estHeightPx
                    maxOf(charTopY + with(density) { 14.dp.toPx() }, minClear)
                        .coerceAtMost(charTopY + with(density) { 32.dp.toPx() })
                }
                val placement = resolveWhisperBubbleBounds(
                    anchorX = anchorX,
                    anchorTopY = desiredAnchorTopY,
                    bubbleWidth = estWidthPx,
                    bubbleHeight = estHeightPx,
                    stageWidth = stageWidthPx,
                    topSafeInset = topSafeWhisperInsetPx,
                    horizontalMarginPx = marginPx,
                )

                AnimatedVisibility(
                    visible = activeWhisper != null,
                    enter = if (palette.isEInk) {
                        fadeIn(tween(0))
                    } else {
                        fadeIn(tween(220)) + scaleIn(
                            initialScale = 0.90f,
                            animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMediumLow),
                        )
                    },
                    exit = if (palette.isEInk) {
                        fadeOut(tween(0))
                    } else {
                        fadeOut(tween(180)) +
                            scaleOut(targetScale = 0.92f)
                    },
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                x = placement.leftPx.roundToInt(),
                                y = placement.topPx.roundToInt(),
                            )
                        }
                        .onSizeChanged { measuredBubbleSize = it },
                ) {
                    WhisperSpeechBubble(
                        text = whisper.text,
                        pointerFraction = placement.pointerOffsetXFraction,
                        palette = palette,
                    )
                }
            }

            // ── Layer 7: Top Bar (3-column dead-center title pill, statusBarsPadding) ──
            SceneTopBar(
                editionName = editionMeta.nameRu,
                palette = palette,
                lightsBright = lightsBright,
                hapticsEnabled = hapticsEnabled,
                onBack = onBackToHub,
                onToggleLights = {
                    hintVisible = false
                    lightsBright = !lightsBright
                    garlandWave = 1f
                    fireHaptic(strong = false)
                },
                onToggleHaptics = {
                    hapticsEnabled = !hapticsEnabled
                    if (hapticsEnabled) haptics.tap()
                },
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = if (isCompact) 10.dp else 16.dp, vertical = 8.dp),
            )

            // ── Subtle Interaction Hint Pill above Bottom Dock ──
            AnimatedVisibility(
                visible = (hintVisible || lockHintText != null) && !trayOpen && activeSheet == null,
                enter = fadeIn(tween(if (palette.isEInk) 0 else 280)),
                exit = fadeOut(tween(if (palette.isEInk) 0 else 240)),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 84.dp),
            ) {
                Box(
                    modifier = Modifier
                        .winterOpticalRim(
                            shape = CircleShape,
                            fillBrush = null,
                            fillColor = if (palette.isEInk) {
                                palette.surface
                            } else if (palette.isDark) {
                                Color(0xB80E1311)
                            } else {
                                Color(0xEBFFFFFD)
                            },
                            rimTop = palette.rimTop.copy(alpha = if (palette.isDark) 0.16f else 0.85f),
                            rimMid = palette.rimMid,
                            rimBot = palette.rimBot,
                            isEInk = palette.isEInk,
                            einkBorderColor = palette.einkBorder,
                            borderWidth = 1.dp,
                        )
                        .padding(horizontal = 13.dp, vertical = 6.dp),
                ) {
                    Text(
                        text = lockHintText ?: if (snapshot.isFarewell) {
                            stringResource(AYMR.strings.winter_farewell_hint)
                        } else {
                            stringResource(AYMR.strings.winter_scene_drag_hint)
                        },
                        color = if (palette.isEInk) palette.text else palette.text.copy(alpha = 0.88f),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                    )
                }
            }

            // ── Layer 8: Expanding Подарки Frosted Tray ──
            AnimatedVisibility(
                visible = trayOpen,
                enter = if (palette.isEInk) {
                    fadeIn(tween(0))
                } else {
                    fadeIn(tween(220)) + slideInVertically(
                        initialOffsetY = { it / 6 },
                        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
                    )
                },
                exit = if (palette.isEInk) {
                    fadeOut(tween(0))
                } else {
                    fadeOut(tween(180)) + slideOutVertically(
                        targetOffsetY = { it / 6 },
                        animationSpec = tween(180),
                    )
                },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = if (isCompact) 12.dp else 14.dp)
                    .padding(bottom = 84.dp),
            ) {
                SceneRewardsTray(
                    snapshot = snapshot,
                    editionMeta = editionMeta,
                    palette = palette,
                    artFilter = artFilter,
                    onSelectRelic = { relic ->
                        fireHaptic(strong = false)
                        onOpenRelic(relic)
                    },
                )
            }

            // ── Layer 9: Bottom 2-Pill Dock (360dp-safe, 48dp height) ──
            SceneBottomDock(
                activeCount = snapshot.activeCount,
                trayOpen = trayOpen,
                palette = palette,
                onShake = ::triggerShake,
                onToggleTray = {
                    hintVisible = false
                    fireHaptic(strong = false)
                    onTrayOpenChange(!trayOpen)
                },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = if (isCompact) 12.dp else 14.dp)
                    .padding(bottom = 16.dp),
            )
        }
        if (showFarewellDialog) {
            AuroraFrostDialog(
                onDismiss = { showFarewellDialog = false },
                title = stringResource(AYMR.strings.winter_farewell_title),
                closeLabel = stringResource(AYMR.strings.winter_farewell_close),
                contentSpacing = 14.dp,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF141B1A))
                            .border(1.dp, Color(0x55E6B66A), RoundedCornerShape(14.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Image(
                            painter = painterResource(R.drawable.ic_launcher_winter_2027_fg),
                            contentDescription = null,
                            modifier = Modifier.size(48.dp),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(AYMR.strings.winter_launcher_icon_title),
                            color = palette.text,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = stringResource(AYMR.strings.winter_launcher_icon_desc),
                            color = palette.textMuted,
                            fontSize = 11.5.sp,
                        )
                    }
                }
                Text(
                    text = if (snapshot.hearthPreserved) {
                        stringResource(AYMR.strings.winter_farewell_preserved)
                    } else {
                        stringResource(AYMR.strings.winter_farewell_body)
                    },
                    color = palette.textMuted,
                    fontSize = 13.5.sp,
                    lineHeight = 19.sp,
                )
                if (!snapshot.hearthPreserved) {
                    SheetCtaButton(
                        text = stringResource(AYMR.strings.winter_farewell_preserve),
                        palette = palette,
                        isPrimary = true,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            runCatching {
                                sceneUiPrefs?.winterHearthPreserved()?.set(true)
                            }
                            emitWinterSecretFeature(AchievementEvent.Feature.WINTER_HEARTH_PRESERVED)
                            showFarewellDialog = false
                        },
                    )
                } else {
                    val nextEnabled = !snapshot.launcherIconEnabled
                    SheetCtaButton(
                        text = stringResource(
                            if (snapshot.launcherIconEnabled) {
                                AYMR.strings.winter_launcher_icon_disable
                            } else {
                                AYMR.strings.winter_launcher_icon_enable
                            },
                        ),
                        palette = palette,
                        isPrimary = !snapshot.launcherIconEnabled,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            showFarewellDialog = false
                            scope.launch {
                                delay(180)
                                runCatching {
                                    WinterLauncherIconManager.setWinterIconEnabled(context, nextEnabled)
                                    sceneUiPrefs?.winterLauncherIconEnabled()?.set(nextEnabled)
                                }
                            }
                        },
                    )
                    Text(
                        text = stringResource(AYMR.strings.winter_launcher_icon_restart_note),
                        color = palette.textMuted.copy(alpha = 0.78f),
                        fontSize = 11.sp,
                        lineHeight = 15.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                SheetCtaButton(
                    text = stringResource(AYMR.strings.winter_farewell_close),
                    palette = palette,
                    isPrimary = false,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { showFarewellDialog = false },
                )
            }
        }
    }
}

private fun DrawScope.drawGarlandCurves(
    widthPx: Float,
    heightPx: Float,
    upperPath: Path,
    lowerPath: Path,
    anchors: List<WinterOrnamentAnchor>,
    bulbGlowSprite: ImageBitmap,
    timeSec: Float,
    garlandWave: Float,
    lightsBright: Boolean,
    pointerActive: Boolean,
    pointerX: Float,
    pointerY: Float,
    isEInk: Boolean,
) {
    val sx = widthPx / WINTER_TREASURY_REF_WIDTH
    val ux0 = UPPER_GARLAND_X0 * sx
    val ux1 = UPPER_GARLAND_X1 * sx
    val lx0 = LOWER_WIRE_X0 * sx
    val lx1 = LOWER_WIRE_X1 * sx

    // Build upper path directly from upperGarlandY for exact pin parity.
    upperPath.reset()
    for (i in 0..GARLAND_SAMPLE_COUNT) {
        val t = i.toFloat() / GARLAND_SAMPLE_COUNT
        val x = ux0 + (ux1 - ux0) * t
        val y = upperGarlandY(x, widthPx, heightPx)
        if (i == 0) upperPath.moveTo(x, y) else upperPath.lineTo(x, y)
    }

    // Build lower branch wire path directly from lowerWireY.
    lowerPath.reset()
    for (i in 0..GARLAND_SAMPLE_COUNT) {
        val t = i.toFloat() / GARLAND_SAMPLE_COUNT
        val x = lx0 + (lx1 - lx0) * t
        val y = lowerWireY(x, widthPx, heightPx)
        if (i == 0) lowerPath.moveTo(x, y) else lowerPath.lineTo(x, y)
    }

    drawPath(
        path = upperPath,
        color = if (isEInk) Color(0xFF111111) else Color(0x94E8C886),
        style = Stroke(width = if (isEInk) 1.5.dp.toPx() else 1.25.dp.toPx(), cap = StrokeCap.Round),
    )
    drawPath(
        path = lowerPath,
        color = if (isEInk) Color(0xFF111111) else Color(0x5CE8C886),
        style = Stroke(width = if (isEInk) 1.2.dp.toPx() else 1.0.dp.toPx(), cap = StrokeCap.Round),
    )

    // Twinkling garland bulbs along the upper curve.
    val proxRadius = 86.dp.toPx()
    val bulbOffsetY = 4.dp.toPx()
    val bulbCoreR = 2.5.dp.toPx()
    val bulbEInkR = 3.0.dp.toPx()
    for (i in 1 until GARLAND_BULB_COUNT) {
        val t = i.toFloat() / GARLAND_BULB_COUNT
        val bx = ux0 + (ux1 - ux0) * t
        val by = upperGarlandY(bx, widthPx, heightPx) + bulbOffsetY
        if (isEInk) {
            drawCircle(color = Color(0xFFF7F7F5), radius = bulbEInkR, center = Offset(bx, by))
            drawCircle(
                color = Color(0xFF111111),
                radius = bulbEInkR,
                center = Offset(bx, by),
                style = Stroke(width = 1.2.dp.toPx()),
            )
            continue
        }
        val twinkle = 0.64f + 0.36f * sin(timeSec * 2.1f + i * 0.6f)
        val prox = if (pointerActive) {
            (1f - hypot(pointerX - bx, pointerY - by) / proxRadius).coerceAtLeast(0f)
        } else {
            0f
        }
        val wave = garlandWave * sin((1f - garlandWave) * 14f - i * 0.45f).coerceAtLeast(0f)
        val bright = (twinkle + prox * 0.75f + wave * 0.7f + if (lightsBright) 0.35f else 0f).coerceAtMost(1.5f)
        val glowRad = (11f + bright * 10f).dp.toPx()
        val dstSize = (glowRad * 2f).roundToInt().coerceAtLeast(2)
        drawImage(
            image = bulbGlowSprite,
            dstOffset = IntOffset((bx - glowRad).roundToInt(), (by - glowRad).roundToInt()),
            dstSize = IntSize(dstSize, dstSize),
            alpha = (0.62f * bright).coerceIn(0f, 1f),
            filterQuality = FilterQuality.Low,
        )
        drawCircle(
            color = Color(0xFFFFF8E0).copy(alpha = (0.85f * bright).coerceIn(0f, 1f)),
            radius = bulbCoreR,
            center = Offset(bx, by),
        )
    }

    // Draw pin dots right on the exact anchor coordinates inside the same Float canvas.
    val pinOuterR = 6.dp.toPx()
    val pinCoreR = 3.dp.toPx()
    for (anchor in anchors) {
        if (!anchor.showPin) continue
        val center = Offset(anchor.xPx, anchor.yPx)
        if (isEInk) {
            drawCircle(color = Color(0xFF111111), radius = pinCoreR, center = center)
        } else {
            drawCircle(color = Color(0x52F6D88C), radius = pinOuterR, center = center)
            drawCircle(color = Color(0xFFF6D88C), radius = pinCoreR, center = center)
        }
    }
}

private fun DrawScope.drawBellDomeOverlay(
    outerPath: Path,
    rimPath: Path,
    leftSheenWide: Path,
    leftSheenThin: Path,
    rightSheenWide: Path,
    rightSheenThin: Path,
    shadeColor: Color,
    rimColor: Color,
) {
    val sx = size.width / WINTER_TREASURY_REF_WIDTH
    val sy = size.height / WINTER_TREASURY_REF_HEIGHT

    fun buildDomeArch(target: Path) {
        target.moveTo(195f * sx, 82f * sy)
        target.cubicTo(78f * sx, 82f * sy, 8f * sx, 166f * sy, 8f * sx, 284f * sy)
        target.lineTo(8f * sx, 718f * sy)
        target.cubicTo(8f * sx, 766f * sy, 48f * sx, 808f * sy, 195f * sx, 808f * sy)
        target.cubicTo(342f * sx, 808f * sy, 382f * sx, 766f * sy, 382f * sx, 718f * sy)
        target.lineTo(382f * sx, 284f * sy)
        target.cubicTo(382f * sx, 166f * sy, 312f * sx, 82f * sy, 195f * sx, 82f * sy)
        target.close()
    }

    outerPath.reset()
    outerPath.moveTo(0f, 0f)
    outerPath.lineTo(size.width, 0f)
    outerPath.lineTo(size.width, size.height)
    outerPath.lineTo(0f, size.height)
    outerPath.close()
    buildDomeArch(outerPath)
    drawPath(path = outerPath, color = shadeColor)

    rimPath.reset()
    buildDomeArch(rimPath)
    drawPath(path = rimPath, color = rimColor, style = Stroke(width = 1.6.dp.toPx()))

    // Curved specular sheen arcs along the left and right glass walls.
    leftSheenWide.reset()
    leftSheenWide.moveTo(148f * sx, 96f * sy)
    leftSheenWide.cubicTo(66f * sx, 118f * sy, 22f * sx, 188f * sy, 22f * sx, 292f * sy)
    leftSheenWide.lineTo(22f * sx, 460f * sy)
    drawPath(
        path = leftSheenWide,
        brush = Brush.horizontalGradient(
            0f to Color.White.copy(alpha = 0.24f),
            0.4f to Color(0xFFFFF2D6).copy(alpha = 0.08f),
            1f to Color.Transparent,
            startX = 14f * sx,
            endX = 148f * sx,
        ),
        style = Stroke(width = 12.dp.toPx(), cap = StrokeCap.Round),
    )

    leftSheenThin.reset()
    leftSheenThin.moveTo(142f * sx, 92f * sy)
    leftSheenThin.cubicTo(60f * sx, 114f * sy, 14f * sx, 186f * sy, 14f * sx, 290f * sy)
    leftSheenThin.lineTo(14f * sx, 520f * sy)
    drawPath(
        path = leftSheenThin,
        color = Color.White.copy(alpha = 0.36f),
        style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round),
    )

    rightSheenWide.reset()
    rightSheenWide.moveTo(266f * sx, 102f * sy)
    rightSheenWide.cubicTo(332f * sx, 130f * sy, 370f * sx, 196f * sy, 370f * sx, 294f * sy)
    rightSheenWide.lineTo(370f * sx, 480f * sy)
    drawPath(
        path = rightSheenWide,
        brush = Brush.horizontalGradient(
            0f to Color.Transparent,
            1f to Color(0xFFFFF6E0).copy(alpha = 0.20f),
            startX = 266f * sx,
            endX = 374f * sx,
        ),
        style = Stroke(width = 6.5.dp.toPx(), cap = StrokeCap.Round),
    )

    rightSheenThin.reset()
    rightSheenThin.moveTo(260f * sx, 96f * sy)
    rightSheenThin.cubicTo(332f * sx, 126f * sy, 376f * sx, 194f * sy, 376f * sx, 292f * sy)
    rightSheenThin.lineTo(376f * sx, 540f * sy)
    drawPath(
        path = rightSheenThin,
        color = Color(0xFFFFF0D2).copy(alpha = 0.28f),
        style = Stroke(width = 1.2.dp.toPx(), cap = StrokeCap.Round),
    )
}

@Composable
private fun HangingOrnament(
    anchor: WinterOrnamentAnchor,
    pendulum: PendulumState,
    equipped: Boolean,
    locked: Boolean = false,
    editionMeta: WinterEditionMeta,
    snapshot: WinterTreasurySnapshot,
    palette: WinterTreasuryPalette,
    artFilter: ColorFilter?,
    onDragStarted: () -> Unit,
    onShortTap: () -> Unit,
    onReleaseSwing: () -> Unit,
) {
    val density = LocalDensity.current
    val containerWidthDp = 82.dp
    val containerWidthPx = with(density) { containerWidthDp.toPx() }
    val cordPx = with(density) { anchor.cordLengthDp.dp.toPx() }
    val tapSlopPx = with(density) { 8.dp.toPx() }
    val latestOnDragStarted by rememberUpdatedState(onDragStarted)
    val latestOnShortTap by rememberUpdatedState(onShortTap)
    val latestOnReleaseSwing by rememberUpdatedState(onReleaseSwing)

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(containerWidthDp)
            .graphicsLayer {
                // Exact Float placement so pivot (containerWidthPx / 2, 0) equals (anchor.xPx, anchor.yPx).
                translationX = anchor.xPx - containerWidthPx * 0.5f
                translationY = anchor.yPx
                transformOrigin = TransformOrigin(0.5f, 0f)
                rotationZ = if (palette.isEInk) 0f else Math.toDegrees(pendulum.angleState.toDouble()).toFloat()
            },
    ) {
        // Cord from pin to crown cap.
        Box(
            modifier = Modifier
                .width(if (anchor.relic == WinterTreasuryRelic.HATSUYOMI) 2.dp else 1.5.dp)
                .height(anchor.cordLengthDp.dp)
                .background(
                    brush = when {
                        palette.isEInk && anchor.relic == WinterTreasuryRelic.HATSUYOMI -> Brush.verticalGradient(
                            0f to Color.Transparent,
                            0.6f to Color(0xFF111111),
                        )
                        palette.isEInk -> Brush.verticalGradient(
                            0f to Color(0xFF111111),
                            1f to Color(0xFF111111),
                        )
                        anchor.relic == WinterTreasuryRelic.HATSUYOMI -> Brush.verticalGradient(
                            0f to Color.Transparent,
                            0.55f to Color(0xEBC85468),
                            1f to Color(0xB8C85468),
                        )
                        else -> Brush.verticalGradient(
                            0f to Color(0xE6F6D68C),
                            1f to Color(0x73E0B260),
                        )
                    },
                ),
        )

        val isRussian = isWinterRussianLocale()
        val label = when (anchor.relic) {
            WinterTreasuryRelic.NENGAJO -> stringResource(AYMR.strings.winter_relic_short_nengajo)
            WinterTreasuryRelic.THEME -> stringResource(AYMR.strings.winter_relic_short_theme)
            WinterTreasuryRelic.WASHI -> stringResource(AYMR.strings.winter_relic_washi_full)
            WinterTreasuryRelic.RING -> stringResource(AYMR.strings.winter_relic_short_ring)
            WinterTreasuryRelic.HATSUYOMI -> stringResource(AYMR.strings.winter_relic_hatsuyomi_full)
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .offset(y = (-2).dp)
                .semantics {
                    role = Role.Button
                    contentDescription = label
                }
                .pointerInput(anchor.relic, palette.isEInk) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = true)
                        down.consume()
                        latestOnDragStarted()
                        pendulum.dragging = true
                        pendulum.syncToCompose()
                        var totalDrag = 0f
                        var lastX = down.position.x
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) {
                                break
                            }
                            val dx = change.position.x - lastX
                            lastX = change.position.x
                            totalDrag += abs(dx)
                            if (!palette.isEInk && totalDrag >= 2f) {
                                val arm = (cordPx + 24f * density.density).coerceAtLeast(36f)
                                val nextAngle = (pendulum.angle - dx / arm)
                                    .coerceIn(-MAX_PENDULUM_ANGLE_RAD, MAX_PENDULUM_ANGLE_RAD)
                                pendulum.angle = nextAngle
                                pendulum.velocity = (-dx * 0.16f).coerceIn(-9f, 9f)
                                pendulum.syncToCompose()
                            }
                            change.consume()
                        }
                        pendulum.dragging = false
                        pendulum.syncToCompose()
                        if (totalDrag < tapSlopPx) {
                            latestOnShortTap()
                        } else {
                            latestOnReleaseSwing()
                        }
                    }
                },
        ) {
            // Scalloped metallic crown cap + suspension ring.
            Box(contentAlignment = Alignment.TopCenter) {
                Box(
                    modifier = Modifier
                        .offset(y = (-4).dp)
                        .size(7.dp)
                        .border(
                            width = 1.3.dp,
                            color = if (palette.isEInk) Color(0xFF111111) else Color(0xFFF6DA92),
                            shape = CircleShape,
                        ),
                )
                Box(
                    modifier = Modifier
                        .width(if (anchor.relic == WinterTreasuryRelic.HATSUYOMI) 11.dp else 15.dp)
                        .height(if (anchor.relic == WinterTreasuryRelic.HATSUYOMI) 6.dp else 9.dp)
                        .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp, bottomStart = 2.dp, bottomEnd = 2.dp))
                        .background(
                            brush = if (palette.isEInk) {
                                Brush.horizontalGradient(listOf(Color(0xFF111111), Color(0xFF111111)))
                            } else {
                                Brush.horizontalGradient(
                                    0f to Color(0xFF7E561C),
                                    0.46f to Color(0xFFFCE29D),
                                    0.76f to Color(0xFFB47E28),
                                    1f to Color(0xFFF3D181),
                                )
                            },
                        )
                        .border(
                            width = 0.6.dp,
                            color = if (palette.isEInk) Color(0xFF111111) else Color(0xA6FFF0C6),
                            shape = RoundedCornerShape(
                                topStart = 4.dp,
                                topEnd = 4.dp,
                                bottomStart = 2.dp,
                                bottomEnd = 2.dp,
                            ),
                        ),
                )
            }

            // Relic ornament body.
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .offset(y = (-2).dp)
                    .graphicsLayer { alpha = if (locked) 0.56f else 1f },
            ) {
                when (anchor.relic) {
                    WinterTreasuryRelic.NENGAJO -> NengajoOrnamentBody(
                        frontRes = editionMeta.frontRes,
                        palette = palette,
                        artFilter = artFilter,
                    )
                    WinterTreasuryRelic.THEME -> ThemeCrescentOrnamentBody(palette = palette)
                    WinterTreasuryRelic.WASHI -> WashiLanternOrnamentBody(palette = palette)
                    WinterTreasuryRelic.RING -> RingLocketOrnamentBody(
                        avatarUrl = snapshot.profileAvatarUrl,
                        ringDrawableRes = if (snapshot.triptychRingUnlocked && snapshot.triptychRingEquipped) {
                            R.drawable.winter_ring_triptych_aurora
                        } else {
                            editionMeta.ringDrawableRes
                        },
                        palette = palette,
                        artFilter = artFilter,
                    )
                    WinterTreasuryRelic.HATSUYOMI -> HatsuyomiSealOrnamentBody(palette = palette)
                }

                if (locked) {
                    LockedPip(
                        palette = palette,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .offset(x = 2.dp, y = 2.dp),
                    )
                } else if (equipped) {
                    EquippedCheckPip(
                        palette = palette,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .offset(x = 2.dp, y = 2.dp),
                    )
                }
            }

            // Show label pill while dragging or statically in E-Ink mode.
            if (palette.isEInk || pendulum.isDraggingState) {
                Spacer(Modifier.height(4.dp))
                Box(
                    modifier = Modifier
                        .winterOpticalRim(
                            shape = CircleShape,
                            fillBrush = null,
                            fillColor = when {
                                palette.isEInk -> palette.surface
                                !palette.isDark -> Color(0xF0FFFCF6)
                                else -> Color(0xDB100C0A)
                            },
                            rimTop = palette.rimTop,
                            rimMid = palette.rimMid,
                            rimBot = palette.rimBot,
                            isEInk = palette.isEInk,
                            einkBorderColor = palette.einkBorder,
                            borderWidth = if (palette.isEInk) 1.5.dp else 1.dp,
                        )
                        .padding(horizontal = 7.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = if (anchor.relic == WinterTreasuryRelic.HATSUYOMI) {
                            stringResource(AYMR.strings.winter_relic_short_hatsuyomi)
                        } else {
                            label
                        },
                        color = if (palette.isEInk || !palette.isDark) palette.text else Color(0xFFF5EADA),
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun NengajoOrnamentBody(
    frontRes: Int,
    palette: WinterTreasuryPalette,
    artFilter: ColorFilter?,
) {
    Box(
        modifier = Modifier
            .size(58.dp)
            .clip(CircleShape)
            .background(
                brush = if (palette.isEInk) {
                    Brush.sweepGradient(listOf(Color(0xFFF7F7F5), Color(0xFFF7F7F5)))
                } else {
                    Brush.sweepGradient(
                        listOf(
                            Color(0xFF9C6E24),
                            Color(0xFFFCE4A2),
                            Color(0xFFC48A34),
                            Color(0xFFFFF0C4),
                            Color(0xFF9C6E24),
                        ),
                    )
                },
            )
            .then(
                if (palette.isEInk) Modifier.border(2.dp, Color(0xFF111111), CircleShape) else Modifier,
            )
            .padding(3.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(if (palette.isEInk) Color(0xFFF7F7F5) else Color(0xFF101620))
                .border(
                    width = 1.dp,
                    color = if (palette.isEInk) Color(0xFF111111) else Color(0x59FFF0C8),
                    shape = CircleShape,
                ),
        ) {
            Image(
                painter = painterResource(frontRes),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                colorFilter = artFilter,
                modifier = Modifier.fillMaxSize(),
            )
            if (!palette.isEInk) {
                // Soft snow crescent inside bottom of locket.
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(14.dp)
                        .background(
                            brush = Brush.verticalGradient(
                                0f to Color.White.copy(alpha = 0.0f),
                                0.35f to Color.White.copy(alpha = 0.85f),
                                1f to Color(0xEBD4E4F2),
                            ),
                        ),
                )
                OrnamentGlassSheen(CircleShape)
            }
        }
    }
}

@Composable
private fun ThemeCrescentOrnamentBody(palette: WinterTreasuryPalette) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(52.dp)
            .clip(CircleShape)
            .border(
                width = if (palette.isEInk) 2.dp else 1.5.dp,
                color = if (palette.isEInk) Color(0xFF111111) else Color(0xADF6CE80),
                shape = CircleShape,
            ),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (palette.isEInk) {
                drawCircle(color = Color(0xFFF7F7F5))
            } else {
                drawCircle(
                    brush = Brush.radialGradient(
                        0f to Color(0xFFE3788A),
                        0.48f to Color(0xFF9C2438),
                        1f to Color(0xFF410D16),
                        center = Offset(size.width * 0.32f, size.height * 0.28f),
                        radius = size.maxDimension * 0.72f,
                    ),
                )
            }
            drawCircle(
                color = if (palette.isEInk) Color(0xFF111111) else Color(0x80F8D68A),
                radius = size.minDimension * 0.42f,
                style = Stroke(
                    width = 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx())),
                ),
            )
        }
        Icon(
            imageVector = Icons.Rounded.DarkMode,
            contentDescription = null,
            tint = if (palette.isEInk) Color(0xFF111111) else Color(0xFFFBE3A6),
            modifier = Modifier.size(21.dp),
        )
        if (!palette.isEInk) {
            OrnamentGlassSheen(CircleShape)
        }
    }
}

@Composable
private fun WashiLanternOrnamentBody(palette: WinterTreasuryPalette) {
    val lanternShape = RoundedCornerShape(18.dp)
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.size(width = 44.dp, height = 56.dp),
    ) {
        Box(
            modifier = Modifier
                .size(width = 44.dp, height = 52.dp)
                .clip(lanternShape)
                .background(
                    brush = if (palette.isEInk) {
                        Brush.verticalGradient(listOf(Color(0xFFF7F7F5), Color(0xFFF7F7F5)))
                    } else {
                        Brush.radialGradient(
                            0f to Color(0xFFFFF7DC),
                            0.52f to Color(0xFFF5C974),
                            1f to Color(0xFFB56E22),
                        )
                    },
                )
                .border(
                    width = if (palette.isEInk) 2.dp else 1.5.dp,
                    color = if (palette.isEInk) Color(0xFF111111) else Color(0xD1FCE0A2),
                    shape = lanternShape,
                ),
        ) {
            // Horizontal bamboo ribs across the lantern.
            Canvas(modifier = Modifier.fillMaxSize()) {
                val ribColor = if (palette.isEInk) Color(0x59111111) else Color(0x3DA4601C)
                val step = 9.dp.toPx()
                var y = step
                while (y < size.height) {
                    drawLine(
                        color = ribColor,
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1.dp.toPx(),
                    )
                    y += step
                }
            }
            if (!palette.isEInk) {
                OrnamentGlassSheen(lanternShape)
            }
        }
        // Dark wooden bottom rim.
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .size(width = 22.dp, height = 4.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(if (palette.isEInk) Color(0xFF111111) else Color(0xFF6A411A)),
        )
    }
}

@Composable
private fun RingLocketOrnamentBody(
    avatarUrl: String?,
    ringDrawableRes: Int,
    palette: WinterTreasuryPalette,
    artFilter: ColorFilter?,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(54.dp)
            .clip(CircleShape)
            .background(
                brush = if (palette.isEInk) {
                    Brush.radialGradient(listOf(Color(0xFFF7F7F5), Color(0xFFF7F7F5)))
                } else {
                    Brush.radialGradient(
                        0f to Color(0xEB1E2A25),
                        1f to Color(0xFF0E1412),
                    )
                },
            )
            .border(
                width = if (palette.isEInk) 2.dp else 1.dp,
                color = if (palette.isEInk) Color(0xFF111111) else Color(0x52F6D48C),
                shape = CircleShape,
            ),
    ) {
        if (!avatarUrl.isNullOrBlank()) {
            AsyncImage(
                model = avatarUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                colorFilter = artFilter,
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape),
            )
        } else {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(if (palette.isEInk) palette.surfaceElevated else palette.spruceSoft),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Person,
                    contentDescription = null,
                    tint = if (palette.isEInk) palette.text else palette.spruceInk,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        Image(
            painter = painterResource(ringDrawableRes),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            colorFilter = if (palette.isEInk) buildGrayscaleColorFilter(contrast = 1.6f) else null,
            modifier = Modifier.fillMaxSize(),
        )
        if (!palette.isEInk) {
            OrnamentGlassSheen(CircleShape)
        }
    }
}

@Composable
private fun HatsuyomiSealOrnamentBody(palette: WinterTreasuryPalette) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .border(
                width = if (palette.isEInk) 2.dp else 1.8.dp,
                color = if (palette.isEInk) Color(0xFF111111) else Color(0xD1FADA98),
                shape = CircleShape,
            ),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (palette.isEInk) {
                drawCircle(color = Color(0xFFF7F7F5))
            } else {
                drawCircle(
                    brush = Brush.radialGradient(
                        0f to Color(0xFFE57282),
                        0.56f to Color(0xFF9C2438),
                        1f to Color(0xFF4B111C),
                        center = Offset(size.width * 0.34f, size.height * 0.28f),
                        radius = size.maxDimension * 0.72f,
                    ),
                )
            }
            drawCircle(
                color = if (palette.isEInk) Color(0xFF111111) else Color(0x7AFADA98),
                radius = size.minDimension * 0.41f,
                style = Stroke(
                    width = 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 2.5.dp.toPx())),
                ),
            )
        }
        Text(
            text = "初読",
            color = if (palette.isEInk) Color(0xFF111111) else Color(0xFFFBE6B8),
            fontFamily = FontFamily.Serif,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.2.sp,
        )
    }
}

@Composable
private fun OrnamentGlassSheen(shape: androidx.compose.ui.graphics.Shape) {
    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .clip(shape),
    ) {
        drawRect(
            brush = Brush.radialGradient(
                0f to Color.White.copy(alpha = 0.48f),
                0.60f to Color.Transparent,
                center = Offset(size.width * 0.30f, size.height * 0.22f),
                radius = size.maxDimension * 0.46f,
            ),
        )
    }
}

@Composable
private fun EquippedCheckPip(
    palette: WinterTreasuryPalette,
    modifier: Modifier = Modifier,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(17.dp)
            .clip(CircleShape)
            .background(
                brush = if (palette.isEInk) {
                    Brush.verticalGradient(listOf(Color(0xFF111111), Color(0xFF111111)))
                } else {
                    Brush.verticalGradient(listOf(Color(0xFFFBE4A4), Color(0xFFD99E44)))
                },
            )
            .border(
                width = 1.5.dp,
                color = if (palette.isEInk) Color(0xFFF7F7F5) else Color(0xFF16110D),
                shape = CircleShape,
            ),
    ) {
        Icon(
            imageVector = Icons.Rounded.Check,
            contentDescription = null,
            tint = if (palette.isEInk) Color(0xFFF7F7F5) else Color(0xFF241606),
            modifier = Modifier.size(10.dp),
        )
    }
}

@Composable
private fun LockedPip(
    palette: WinterTreasuryPalette,
    modifier: Modifier = Modifier,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(20.dp)
            .clip(CircleShape)
            .background(if (palette.isEInk) Color(0xFF111111) else Color(0xEE141A18))
            .border(
                width = 1.4.dp,
                color = if (palette.isEInk) Color(0xFFF7F7F5) else Color(0xCCE6EFEA),
                shape = CircleShape,
            ),
    ) {
        Icon(
            imageVector = Icons.Rounded.Lock,
            contentDescription = null,
            tint = if (palette.isEInk) Color(0xFFF7F7F5) else Color(0xFFF4F8F6),
            modifier = Modifier.size(11.dp),
        )
    }
}

@Composable
private fun WhisperSpeechBubble(
    text: String,
    pointerFraction: Float,
    palette: WinterTreasuryPalette,
) {
    val bubbleShape = RoundedCornerShape(14.dp)
    val fillColor = when {
        palette.isEInk -> palette.surface
        !palette.isDark -> Color(0xF0FFFCF6)
        else -> palette.glassStrong
    }
    val borderColor = if (palette.isEInk) palette.einkBorder else palette.brassMuted.copy(alpha = 0.34f)
    val notchPath = remember { Path() }

    Column(
        horizontalAlignment = Alignment.Start,
        modifier = Modifier.widthIn(max = 154.dp),
    ) {
        Box(
            modifier = Modifier
                .winterOpticalRim(
                    shape = bubbleShape,
                    fillBrush = null,
                    fillColor = fillColor,
                    rimTop = if (palette.isEInk) palette.einkBorder else palette.rimTop,
                    rimMid = if (palette.isEInk) palette.einkBorder else palette.rimMid,
                    rimBot = if (palette.isEInk) palette.einkBorder else borderColor,
                    isEInk = palette.isEInk,
                    einkBorderColor = palette.einkBorder,
                    borderWidth = if (palette.isEInk) 1.5.dp else 1.dp,
                )
                .padding(horizontal = 11.dp, vertical = 8.dp),
        ) {
            Text(
                text = text,
                color = palette.text,
                fontSize = 12.sp,
                lineHeight = 15.5.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
            )
        }
        // Downward pointer notch aimed accurately toward the speaking character's head.
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp),
        ) {
            val tipX = (size.width * pointerFraction).coerceIn(
                14.dp.toPx(),
                (size.width - 14.dp.toPx()).coerceAtLeast(14.dp.toPx()),
            )
            val halfBase = 6.dp.toPx()
            notchPath.reset()
            notchPath.moveTo(tipX - halfBase, 0f)
            notchPath.lineTo(tipX, size.height)
            notchPath.lineTo(tipX + halfBase, 0f)
            notchPath.close()
            drawPath(path = notchPath, color = fillColor)
            drawLine(
                color = borderColor,
                start = Offset(tipX - halfBase, 0f),
                end = Offset(tipX, size.height),
                strokeWidth = if (palette.isEInk) 1.5.dp.toPx() else 1.dp.toPx(),
                cap = StrokeCap.Round,
            )
            drawLine(
                color = borderColor,
                start = Offset(tipX, size.height),
                end = Offset(tipX + halfBase, 0f),
                strokeWidth = if (palette.isEInk) 1.5.dp.toPx() else 1.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }
    }
}

@Composable
private fun SceneTopBar(
    editionName: String,
    palette: WinterTreasuryPalette,
    lightsBright: Boolean,
    hapticsEnabled: Boolean,
    onBack: () -> Unit,
    onToggleLights: () -> Unit,
    onToggleHaptics: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isRussian = isWinterRussianLocale()
    // Fixed-size side lenses + flexible centered title pill prevent button squishing & overlap on 360dp.
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier,
    ) {
        OpticalIconLens(
            icon = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
            contentDescription = stringResource(AYMR.strings.winter_m_scene_001),
            active = false,
            palette = palette,
            onClick = onBack,
        )

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 8.dp),
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .winterOpticalRim(
                        shape = CircleShape,
                        fillBrush = if (palette.isEInk) {
                            null
                        } else if (palette.isDark) {
                            Brush.verticalGradient(listOf(Color(0xB8242E2A), Color(0xD6101613)))
                        } else {
                            Brush.verticalGradient(listOf(Color(0xEBFFFFFD), Color(0xEBF0F0EA)))
                        },
                        fillColor = palette.surface,
                        rimTop = palette.rimTop,
                        rimMid = palette.rimMid,
                        rimBot = palette.rimBot,
                        isEInk = palette.isEInk,
                        einkBorderColor = palette.einkBorder,
                        borderWidth = if (palette.isEInk) 1.5.dp else 1.dp,
                    )
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            ) {
                Text(
                    text = stringResource(AYMR.strings.winter_hearth_title),
                    color = palette.text,
                    fontFamily = FontFamily.Serif,
                    fontSize = 16.sp,
                    lineHeight = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(AYMR.strings.winter_scene_issue_sub, editionName),
                    color = palette.textMuted,
                    fontSize = 10.sp,
                    lineHeight = 12.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OpticalIconLens(
                icon = Icons.Outlined.WbSunny,
                contentDescription = stringResource(AYMR.strings.winter_scene_lights_cd),
                active = lightsBright,
                palette = palette,
                onClick = onToggleLights,
            )
            OpticalIconLens(
                icon = Icons.Outlined.TouchApp,
                contentDescription = stringResource(
                    if (hapticsEnabled) {
                        AYMR.strings.winter_scene_haptics_mute_cd
                    } else {
                        AYMR.strings.winter_scene_haptics_enable_cd
                    },
                ),
                active = hapticsEnabled,
                palette = palette,
                onClick = onToggleHaptics,
            )
        }
    }
}

@Composable
private fun OpticalIconLens(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    active: Boolean,
    palette: WinterTreasuryPalette,
    onClick: () -> Unit,
) {
    val fillBrush = when {
        palette.isEInk -> null
        active && palette.isDark -> Brush.verticalGradient(listOf(Color(0xD83D4F45), Color(0xE8212C26)))
        active -> Brush.verticalGradient(listOf(Color(0xF0EEE6D3), Color(0xF0E2D6BA)))
        palette.isDark -> Brush.verticalGradient(listOf(Color(0xB8242E2A), Color(0xD6101613)))
        else -> Brush.verticalGradient(listOf(Color(0xEBFFFFFD), Color(0xEBF0F0EA)))
    }
    val fillColor = when {
        palette.isEInk && active -> palette.text
        palette.isEInk -> palette.surface
        else -> Color.Unspecified
    }
    val iconTint = when {
        palette.isEInk && active -> palette.bg
        palette.isEInk -> palette.text
        active -> palette.brassMuted
        palette.isDark -> Color(0xFFE6ECE8).copy(alpha = 0.62f)
        else -> palette.spruce.copy(alpha = 0.68f)
    }
    val rimTop = when {
        palette.isEInk -> palette.einkBorder
        active -> palette.brassMuted.copy(alpha = 0.65f)
        else -> palette.rimTop
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .requiredSize(42.dp)
            .winterOpticalRim(
                shape = CircleShape,
                fillBrush = fillBrush,
                fillColor = fillColor,
                rimTop = rimTop,
                rimMid = palette.rimMid,
                rimBot = palette.rimBot,
                isEInk = palette.isEInk,
                einkBorderColor = palette.einkBorder,
                borderWidth = if (palette.isEInk) 1.5.dp else 1.dp,
            )
            .clickable(onClick = onClick)
            .semantics {
                role = Role.Button
                this.contentDescription = contentDescription
            },
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(19.dp),
        )
    }
}

@Composable
private fun SceneRewardsTray(
    snapshot: WinterTreasurySnapshot,
    editionMeta: WinterEditionMeta,
    palette: WinterTreasuryPalette,
    artFilter: ColorFilter?,
    onSelectRelic: (WinterTreasuryRelic) -> Unit,
) {
    val listState = rememberLazyListState()
    val activeDot by remember {
        derivedStateOf {
            val info = listState.layoutInfo
            val total = info.totalItemsCount
            val visible = info.visibleItemsInfo.size
            if (total <= visible || visible == 0) {
                0
            } else {
                val maxIdx = (total - visible).coerceAtLeast(1)
                val first = listState.firstVisibleItemIndex.coerceIn(0, maxIdx)
                ((first.toFloat() / maxIdx) * 2f).roundToInt().coerceIn(0, 2)
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .winterOpticalRim(
                shape = RoundedCornerShape(24.dp),
                fillBrush = when {
                    palette.isEInk -> null
                    palette.isAmoled -> Brush.verticalGradient(listOf(Color(0xE60B0E0D), Color(0xF5050706)))
                    palette.isDark -> Brush.verticalGradient(listOf(Color(0xDB18201C), Color(0xEB0D1210)))
                    else -> Brush.verticalGradient(listOf(Color(0xF0FFFFFD), Color(0xF5F2F1EC)))
                },
                fillColor = palette.surface,
                rimTop = palette.rimTop,
                rimMid = palette.rimMid,
                rimBot = palette.rimBot,
                isEInk = palette.isEInk,
                einkBorderColor = palette.einkBorder,
                borderWidth = if (palette.isEInk) 1.5.dp else 1.dp,
            )
            // Swallow background taps inside the tray so they don't dismiss it.
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) {}
            .padding(horizontal = 13.dp, vertical = 13.dp),
    ) {
        val isRussian = isWinterRussianLocale()
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp),
        ) {
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = stringResource(AYMR.strings.winter_scene_gifts),
                    color = palette.text,
                    fontFamily = FontFamily.Serif,
                    fontSize = 20.sp,
                    lineHeight = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text(
                        text = stringResource(AYMR.strings.winter_active_prefix_label),
                        color = palette.textMuted,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(
                        text = "${snapshot.activeCount}",
                        color = if (palette.isEInk) palette.text else palette.spruceHi,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = stringResource(AYMR.strings.winter_of_five_label),
                        color = palette.textMuted,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }

            // Live scroll-synced pagination dots.
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                for (dot in 0..2) {
                    val selected = dot == activeDot
                    Box(
                        modifier = Modifier
                            .height(5.dp)
                            .width(if (selected) 12.dp else 5.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    palette.isEInk && selected -> palette.text
                                    palette.isEInk -> palette.text.copy(alpha = 0.28f)
                                    selected -> palette.spruceHi
                                    else -> palette.text.copy(alpha = 0.24f)
                                },
                            ),
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        LazyRow(
            state = listState,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(end = 2.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            items(WinterTreasuryRelic.entries, key = { it.name }) { relic ->
                val availability = snapshot.availabilityOf(relic)
                val locked = availability.isLockedState()
                val isEquipped = !locked && when (relic) {
                    WinterTreasuryRelic.NENGAJO -> true
                    WinterTreasuryRelic.THEME -> snapshot.themeApplied
                    WinterTreasuryRelic.WASHI -> snapshot.washiApplied
                    WinterTreasuryRelic.RING -> snapshot.ringEnabled
                    WinterTreasuryRelic.HATSUYOMI -> snapshot.hatsuyomiTitle.isNotBlank()
                }
                val title = when (relic) {
                    WinterTreasuryRelic.NENGAJO -> stringResource(AYMR.strings.winter_relic_short_nengajo)
                    WinterTreasuryRelic.THEME -> stringResource(AYMR.strings.winter_relic_short_theme)
                    WinterTreasuryRelic.WASHI -> stringResource(AYMR.strings.winter_relic_short_washi)
                    WinterTreasuryRelic.RING -> stringResource(AYMR.strings.winter_relic_short_ring)
                    WinterTreasuryRelic.HATSUYOMI -> stringResource(AYMR.strings.winter_relic_short_hatsuyomi)
                }
                val statusText = when {
                    locked -> availability.shortLockLabel(isRussian) ?: stringResource(AYMR.strings.winter_scene_locked)
                    relic == WinterTreasuryRelic.NENGAJO -> editionMeta.nameRu
                    isEquipped -> stringResource(AYMR.strings.winter_scene_status_active)
                    else -> stringResource(AYMR.strings.winter_scene_status_inactive)
                }
                TrayRelicCard(
                    relic = relic,
                    title = title,
                    statusText = statusText,
                    equipped = isEquipped,
                    locked = locked,
                    editionMeta = editionMeta,
                    ringDrawableRes = if (snapshot.triptychRingUnlocked && snapshot.triptychRingEquipped) {
                        R.drawable.winter_ring_triptych_aurora
                    } else {
                        editionMeta.ringDrawableRes
                    },
                    avatarUrl = snapshot.profileAvatarUrl,
                    palette = palette,
                    artFilter = artFilter,
                    onClick = { onSelectRelic(relic) },
                )
            }
        }
    }
}

@Composable
private fun TrayRelicCard(
    relic: WinterTreasuryRelic,
    title: String,
    statusText: String,
    equipped: Boolean,
    locked: Boolean = false,
    editionMeta: WinterEditionMeta,
    ringDrawableRes: Int = editionMeta.ringDrawableRes,
    avatarUrl: String?,
    palette: WinterTreasuryPalette,
    artFilter: ColorFilter?,
    onClick: () -> Unit,
) {
    val cardShape = RoundedCornerShape(if (palette.isEInk) 10.dp else 16.dp)
    val fillBrush = when {
        palette.isEInk -> null
        equipped && palette.isDark -> Brush.verticalGradient(listOf(Color(0x422E6F52), Color(0x8F121C17)))
        equipped && !palette.isDark -> Brush.verticalGradient(listOf(Color(0xFFFFFFFF), Color(0xFFEBF3EE)))
        palette.isDark -> Brush.verticalGradient(listOf(Color(0x0DFFFFFF), Color(0x6B0C100E)))
        else -> Brush.verticalGradient(listOf(Color(0xFFFFFFFF), Color(0xFFF2F1EC)))
    }
    val rimTop = when {
        palette.isEInk -> palette.einkBorder
        equipped && palette.isDark -> Color(0x57C4F0DA)
        equipped -> palette.spruce.copy(alpha = 0.34f)
        palette.isDark -> Color(0x24FFFFFF)
        else -> palette.rimTop
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(100.dp)
            .winterOpticalRim(
                shape = cardShape,
                fillBrush = fillBrush,
                fillColor = palette.surface,
                rimTop = rimTop,
                rimMid = if (equipped && !palette.isEInk) palette.spruce.copy(alpha = 0.14f) else palette.rimMid,
                rimBot = palette.rimBot,
                isEInk = palette.isEInk,
                einkBorderColor = palette.einkBorder,
                borderWidth = if (palette.isEInk) 1.5.dp else 1.dp,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 9.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(width = 74.dp, height = 62.dp)
                .graphicsLayer { alpha = if (locked) 0.48f else 1f },
        ) {
            when (relic) {
                WinterTreasuryRelic.NENGAJO -> {
                    Box(
                        modifier = Modifier
                            .size(width = 70.dp, height = 50.dp)
                            .graphicsLayer { rotationZ = -6f }
                            .clip(RoundedCornerShape(3.dp))
                            .background(Color(0xFFF4E9D2))
                            .border(1.dp, Color(0x523C2812), RoundedCornerShape(3.dp))
                            .padding(3.dp),
                    ) {
                        Image(
                            painter = painterResource(editionMeta.frontRes),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            colorFilter = artFilter,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(2.dp)),
                        )
                    }
                }
                WinterTreasuryRelic.THEME -> {
                    Image(
                        painter = painterResource(R.drawable.winter_treasury_anime_globe),
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        colorFilter = artFilter,
                        modifier = Modifier.size(66.dp),
                    )
                }
                WinterTreasuryRelic.WASHI -> {
                    val lanternShape = RoundedCornerShape(14.dp)
                    val capColor = if (palette.isEInk) Color(0xFF111111) else Color(0xFF5D3716)
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        // Wooden top cap.
                        Box(
                            modifier = Modifier
                                .size(width = 20.dp, height = 4.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(capColor),
                        )
                        // Golden washi paper body with subtle bamboo ribs and warm inner candle glow.
                        Box(
                            modifier = Modifier
                                .offset(y = (-1).dp)
                                .size(width = 34.dp, height = 44.dp)
                                .clip(lanternShape)
                                .border(
                                    width = if (palette.isEInk) 1.5.dp else 1.dp,
                                    color = if (palette.isEInk) Color(0xFF111111) else Color(0xD1FCE0A2),
                                    shape = lanternShape,
                                ),
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                if (palette.isEInk) {
                                    drawRect(color = Color(0xFFF7F7F5))
                                } else {
                                    drawRect(
                                        brush = Brush.radialGradient(
                                            0f to Color(0xFFFFF8DC),
                                            0.46f to Color(0xFFF7C768),
                                            1f to Color(0xFFB96D20),
                                            center = Offset(size.width * 0.5f, size.height * 0.48f),
                                            radius = size.maxDimension * 0.65f,
                                        ),
                                    )
                                    // Soft inner candle core glow.
                                    drawCircle(
                                        brush = Brush.radialGradient(
                                            0f to Color(0xE6FFFDF0),
                                            0.55f to Color(0x52FFE49E),
                                            1f to Color.Transparent,
                                            center = Offset(size.width * 0.5f, size.height * 0.5f),
                                            radius = size.minDimension * 0.42f,
                                        ),
                                        center = Offset(size.width * 0.5f, size.height * 0.5f),
                                        radius = size.minDimension * 0.42f,
                                    )
                                }
                                val ribColor = if (palette.isEInk) {
                                    Color(0x59111111)
                                } else {
                                    Color(0xFF945216).copy(alpha = 0.28f)
                                }
                                val ribStroke = 1.dp.toPx()
                                for (idx in 1..4) {
                                    val y = size.height * (idx / 5f)
                                    drawLine(
                                        color = ribColor,
                                        start = Offset(0f, y),
                                        end = Offset(size.width, y),
                                        strokeWidth = ribStroke,
                                    )
                                }
                            }
                        }
                        // Wooden bottom cap.
                        Box(
                            modifier = Modifier
                                .offset(y = (-2).dp)
                                .size(width = 20.dp, height = 4.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(capColor),
                        )
                    }
                }
                WinterTreasuryRelic.RING -> {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.size(54.dp),
                    ) {
                        if (!avatarUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = avatarUrl,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                colorFilter = artFilter,
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape),
                            )
                        } else {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(if (palette.isEInk) palette.surfaceElevated else palette.spruceSoft),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Person,
                                    contentDescription = null,
                                    tint = if (palette.isEInk) palette.text else palette.spruceInk,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                        Image(
                            painter = painterResource(ringDrawableRes),
                            contentDescription = null,
                            contentScale = ContentScale.Fit,
                            colorFilter = if (palette.isEInk) buildGrayscaleColorFilter(contrast = 1.6f) else null,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
                WinterTreasuryRelic.HATSUYOMI -> {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(
                                brush = if (palette.isEInk) {
                                    Brush.radialGradient(listOf(Color(0xFFF7F7F5), Color(0xFFF7F7F5)))
                                } else {
                                    Brush.radialGradient(
                                        0f to Color(0xFFDC5244),
                                        0.62f to Color(0xFF9E2620),
                                        1f to Color(0xFF5C1210),
                                    )
                                },
                            )
                            .border(
                                1.5.dp,
                                if (palette.isEInk) Color(0xFF111111) else Color(0x5CFFE0B4),
                                CircleShape,
                            ),
                    ) {
                        Text(
                            text = "初読",
                            color = if (palette.isEInk) Color(0xFF111111) else Color(0xFFF9DFB2),
                            fontFamily = FontFamily.Serif,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(6.dp))

        Text(
            text = title,
            color = palette.text,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(2.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            modifier = Modifier.heightIn(min = 14.dp),
        ) {
            if (locked) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = palette.textMuted,
                    modifier = Modifier.size(10.dp),
                )
            } else if (equipped) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(if (palette.isEInk) palette.text else palette.spruce),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = if (palette.isEInk) palette.bg else Color.White,
                        modifier = Modifier.size(8.dp),
                    )
                }
            }
            Text(
                text = statusText,
                color = palette.textMuted,
                fontSize = 9.sp,
                lineHeight = 10.5.sp,
                maxLines = 2,
                textAlign = TextAlign.Center,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun SceneBottomDock(
    activeCount: Int,
    trayOpen: Boolean,
    palette: WinterTreasuryPalette,
    onShake: () -> Unit,
    onToggleTray: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isRussian = isWinterRussianLocale()
    val dockShape = CircleShape
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .height(56.dp)
            .winterOpticalRim(
                shape = dockShape,
                fillBrush = null,
                fillColor = when {
                    palette.isEInk -> palette.surface
                    palette.isAmoled -> Color(0xBD080A09)
                    palette.isDark -> Color(0x8F0C110F)
                    else -> Color(0xC7FFFFFD)
                },
                rimTop = if (palette.isEInk) palette.einkBorder else palette.rimTop.copy(alpha = 0.18f),
                rimMid = palette.rimMid,
                rimBot = palette.rimBot,
                isEInk = palette.isEInk,
                einkBorderColor = palette.einkBorder,
                borderWidth = if (palette.isEInk) 2.dp else 1.dp,
            )
            .padding(4.dp),
    ) {
        // Primary Festive Crimson "Встряхнуть" pill.
        Row(
            horizontalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .winterOpticalRim(
                    shape = dockShape,
                    fillBrush = if (palette.isEInk) {
                        null
                    } else {
                        Brush.verticalGradient(listOf(palette.crimsonHi, palette.crimsonLo))
                    },
                    fillColor = if (palette.isEInk) palette.text else Color.Unspecified,
                    rimTop = if (palette.isEInk) palette.einkBorder else Color(0x7AFFE0E4),
                    rimMid = if (palette.isEInk) palette.einkBorder else Color(0x24FFD2D8),
                    rimBot = if (palette.isEInk) palette.einkBorder else Color(0x29000000),
                    isEInk = palette.isEInk,
                    einkBorderColor = palette.einkBorder,
                    borderWidth = if (palette.isEInk) 1.5.dp else 1.dp,
                )
                .clickable(onClick = onShake)
                .padding(horizontal = 12.dp)
                .semantics { role = Role.Button },
        ) {
            Icon(
                imageVector = Icons.Rounded.AcUnit,
                contentDescription = null,
                tint = if (palette.isEInk) palette.bg else palette.onCrimson,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = stringResource(AYMR.strings.winter_scene_shake),
                color = if (palette.isEInk) palette.bg else palette.onCrimson,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false,
            )
        }

        // Secondary "Подарки · X/5" pill (turns Deep Evergreen Spruce when tray is open).
        val giftsFillBrush = when {
            palette.isEInk -> null
            trayOpen && palette.isDark -> Brush.verticalGradient(listOf(Color(0xFF388060), Color(0xFF245740)))
            trayOpen -> Brush.verticalGradient(listOf(Color(0xFF2D7254), Color(0xFF1D523B)))
            palette.isDark -> Brush.verticalGradient(listOf(Color(0xC7242E2A), Color(0xE6121815)))
            else -> Brush.verticalGradient(listOf(Color(0xFFFFFFFF), Color(0xFFECECE4)))
        }
        val giftsTextColor = when {
            palette.isEInk && trayOpen -> palette.bg
            palette.isEInk -> palette.text
            trayOpen -> palette.onSpruce
            else -> palette.text
        }
        val giftsIconTint = when {
            palette.isEInk && trayOpen -> palette.bg
            palette.isEInk -> palette.text
            trayOpen -> Color(0xFFEAF9F1)
            else -> palette.spruceHi
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .weight(1.12f)
                .height(48.dp)
                .winterOpticalRim(
                    shape = dockShape,
                    fillBrush = giftsFillBrush,
                    fillColor = when {
                        palette.isEInk && trayOpen -> palette.text
                        palette.isEInk -> palette.surface
                        else -> Color.Unspecified
                    },
                    rimTop = when {
                        palette.isEInk -> palette.einkBorder
                        trayOpen -> Color(0x70CEF6E2)
                        else -> palette.rimTop
                    },
                    rimMid = if (trayOpen && !palette.isEInk) Color(0x24B4EED2) else palette.rimMid,
                    rimBot = palette.rimBot,
                    isEInk = palette.isEInk,
                    einkBorderColor = palette.einkBorder,
                    borderWidth = if (palette.isEInk) 1.5.dp else 1.dp,
                )
                .clickable(onClick = onToggleTray)
                .padding(horizontal = 12.dp)
                .semantics { role = Role.Button },
        ) {
            Icon(
                imageVector = Icons.Outlined.CardGiftcard,
                contentDescription = null,
                tint = giftsIconTint,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = stringResource(AYMR.strings.winter_m_scene_002, (activeCount).toString()),
                color = giftsTextColor,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}
