package eu.kanade.presentation.seasonal.winter

import android.content.Context
import android.graphics.Bitmap
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.ui.zIndex
import com.tadami.aurora.R
import eu.kanade.domain.ui.model.AppTheme
import eu.kanade.domain.ui.model.EInkProfile
import eu.kanade.presentation.theme.AuroraTheme
import eu.kanade.tachiyomi.ui.reader.novel.setting.NovelReaderBackgroundTexture
import eu.kanade.tachiyomi.ui.reader.novel.setting.NovelReaderPreferences
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import tachiyomi.domain.achievement.model.AchievementEvent
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.LocalAppHaptics
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.time.LocalDate
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Collectible Nengajō v7.2 host: sealed Mizuhiki envelope -> true 3D card flip ->
 * Omikuji scratch -> PNG export preview -> share/save.
 *
 * [visible] alone decides whether the dialog is shown; the act is read from
 * [LocalWinterSeasonState] only to choose Act I ("Успеть до курантов") vs the
 * Act II/III collectible. [forceAct1] forces Act I (always Teahouse artwork, never
 * the legendary Kintsugi), [forceEnvelope] replays the unboxing even when this
 * year's envelope was already unsealed, and [overrideStats] feeds previews/tests.
 *
 * Window effects follow [AuroraFrostDialog] exactly: API 31+ background blur with
 * blurBehindRadius, zero Haze, no shadow on semi-transparent surfaces, and a fully
 * opaque solid backdrop on E-Ink.
 */
@Composable
fun WinterNengajoDialogHost(
    visible: Boolean,
    onDismiss: () -> Unit,
    forceAct1: Boolean = false,
    forceEnvelope: Boolean = false,
    overrideStats: WinterReaderStats? = null,
) {
    if (!visible) return

    val colors = AuroraTheme.colors
    val seasonState = LocalWinterSeasonState.current
    RememberWinterAmbientSuppression()
    val isEInk = colors.isEInk
    val isEInkColor = colors.eInkProfile == EInkProfile.COLOR
    val today = seasonState.effectiveDate
    val year = remember(today) { resolveWinterYearForSeason(today) }
    val isAct1 = forceAct1 || (!forceEnvelope && isWinterAct1View(seasonState))

    val loadedStats = rememberWinterReaderStatsOrNull(overrideStats = overrideStats, year = year)
    if (loadedStats == null && !isAct1) {
        Dialog(
            onDismissRequest = onDismiss,
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false,
            ),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(if (colors.isDark) Color(0x8F060506) else Color(0x5C181210)),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(
                    color = Color(0xFFF6DFA2),
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(32.dp),
                )
            }
        }
        return
    }
    val stats = loadedStats ?: emptyWinterReaderStats()

    val uiPreferences = remember { winterUiPreferencesOrNull() }
    val prefUnsealedYear = remember(uiPreferences) { uiPreferences?.winterEnvelopeUnsealedYear() }
    val prefOmikujiYear = remember(uiPreferences) { uiPreferences?.winterOmikujiYearRevealed() }
    val prefOmikujiMask = remember(uiPreferences) { uiPreferences?.winterOmikujiScratchMask() }
    val prefRelicRing = remember(uiPreferences) { uiPreferences?.winterRelicRingEnabled() }
    val prefHatsuyomiTitle = remember(uiPreferences) { uiPreferences?.winterHatsuyomiTitle() }
    val prefHatsuyomiDate = remember(uiPreferences) { uiPreferences?.winterHatsuyomiDate() }
    val prefHatsuyomiEpochDay = remember(uiPreferences) { uiPreferences?.winterHatsuyomiEpochDay() }
    val prefHatsuyomiYear = remember(uiPreferences) { uiPreferences?.winterHatsuyomiYear() }
    val prefPinnedSeed = remember(uiPreferences) { uiPreferences?.winterPinnedEditionSeed() }
    val prefDebugEdition = remember(uiPreferences) { uiPreferences?.winterDebugEditionOverride() }
    val prefDebugRarity = remember(uiPreferences) { uiPreferences?.winterDebugRarityOverride() }
    val prefDebugProfile = remember(uiPreferences) { uiPreferences?.winterDebugProfileOverride() }
    val prefAppTheme = remember(uiPreferences) { uiPreferences?.appTheme() }

    val unsealedYear = rememberWinterPreference(prefUnsealedYear) ?: 0
    val omikujiYear = rememberWinterPreference(prefOmikujiYear) ?: 0
    val omikujiMaskPref = rememberWinterPreference(prefOmikujiMask) ?: ""
    val relicRingPref = rememberWinterPreference(prefRelicRing) ?: true
    val hatsuyomiTitlePref = rememberWinterPreference(prefHatsuyomiTitle) ?: ""
    val hatsuyomiDatePref = rememberWinterPreference(prefHatsuyomiDate) ?: ""
    val hatsuyomiEpochDayPref = rememberWinterPreference(prefHatsuyomiEpochDay) ?: 0L
    val hatsuyomiYearPref = rememberWinterPreference(prefHatsuyomiYear) ?: 0
    val pinnedSeed = rememberWinterPreference(prefPinnedSeed) ?: 0
    val debugEdition = sanitizeWinterDebugOverride(rememberWinterPreference(prefDebugEdition) ?: "AUTO")
    val debugRarity = sanitizeWinterDebugOverride(rememberWinterPreference(prefDebugRarity) ?: "AUTO")
    val debugProfile = sanitizeWinterDebugOverride(rememberWinterPreference(prefDebugProfile) ?: "AUTO")
    val appTheme = rememberWinterPreference(prefAppTheme)

    // The yearly draw is pinned once with cryptographic entropy so every user gets their own card.
    val fallbackSeed = remember(year) { generateWinterPinnedSeed() }
    val drawSeed = if (pinnedSeed != 0) pinnedSeed else fallbackSeed
    LaunchedEffect(uiPreferences, drawSeed, pinnedSeed) {
        if (pinnedSeed == 0) {
            runCatching { uiPreferences?.winterPinnedEditionSeed()?.set(drawSeed) }
        }
    }

    val draw = remember(stats, year, drawSeed, debugEdition, debugRarity, debugProfile, isAct1) {
        if (isAct1) {
            null
        } else {
            resolveNengajoDraw(
                stats = stats,
                year = year,
                userSeed = drawSeed,
                editionOverride = debugEdition,
                rarityOverride = debugRarity,
                profileOverride = debugProfile,
            )
        }
    }
    // Act I always uses the cozy Teahouse print and never reveals a merit/legendary edition.
    val activeEdition = if (isAct1 || draw == null) NengajoEdition.TEAHOUSE else draw.edition
    val palette = rememberWinterNengajoPalette(activeEdition)

    val cozyThemeAlreadyOn = appTheme == AppTheme.WINTER_HEARTH
    val liveMotion = !isEInk &&
        seasonState.renderTier != WinterRenderTier.STATIC_EINK &&
        seasonState.renderTier != WinterRenderTier.STATIC_LOW_POWER

    var envelopeVisible by remember {
        mutableStateOf(!isEInk && !isAct1 && (forceEnvelope || unsealedYear != year))
    }
    var envelopeOpening by remember { mutableStateOf(false) }
    var cardRevealing by remember { mutableStateOf(!envelopeVisible) }
    var dialogEntered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { dialogEntered = true }
    var admire by remember { mutableStateOf(false) }
    var flipped by remember { mutableStateOf(false) }
    var letterOpen by remember { mutableStateOf(false) }
    var previewOpen by remember { mutableStateOf(false) }
    var previewMode by remember { mutableStateOf(PostcardExportMode.MY_YEAR) }
    var friendWishIndex by remember { mutableIntStateOf(0) }
    var ownerName by remember { mutableStateOf<String?>(null) }

    // Local fallbacks keep the UI functional if preferences are unavailable.
    var fallbackOmikujiYear by remember { mutableIntStateOf(0) }
    var fallbackOmikujiMask by remember { mutableStateOf("") }
    var fallbackHatsuyomiTitle by remember { mutableStateOf("") }
    var fallbackHatsuyomiDate by remember { mutableStateOf("") }
    var fallbackRelicRing by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        ownerName = loadWinterReaderName()
    }

    val omikujiRevealed = omikujiYear == year || fallbackOmikujiYear == year
    val effectiveOmikujiMask = if (uiPreferences != null) omikujiMaskPref else fallbackOmikujiMask
    val effectiveHatsuyomiTitle = when {
        uiPreferences == null -> fallbackHatsuyomiTitle
        hatsuyomiYearPref == 0 || hatsuyomiYearPref == year -> hatsuyomiTitlePref
        else -> ""
    }
    val effectiveHatsuyomiDate = when {
        effectiveHatsuyomiTitle.isBlank() -> ""
        uiPreferences != null -> resolveWinterHatsuyomiDisplayDate(
            epochDay = hatsuyomiEpochDayPref,
            fallbackFormatted = hatsuyomiDatePref,
            isRussian = isWinterRussianLocale(),
        )
        else -> fallbackHatsuyomiDate
    }
    val effectiveRelicRing = if (uiPreferences != null) relicRingPref else fallbackRelicRing

    val flipRotationState = animateFloatAsState(
        targetValue = if (flipped) 180f else 0f,
        animationSpec = tween(
            durationMillis = if (isEInk) 0 else 820,
            easing = FastOutSlowInEasing,
        ),
        label = "nengajoFlip",
    )
    // Drive zIndex & semantics from target state so the 90° midpoint never recomposes
    // the dialog host or rebuilds the semantics tree mid-animation.
    val isFrontSide = !flipped
    fun isFlippingNow(): Boolean {
        val v = flipRotationState.value
        return v > 0.05f && v < 179.95f
    }
    fun flipTiltDamp(): Float =
        abs(cos(flipRotationState.value * (PI / 180.0))).toFloat()

    val dialogFadeInState = animateFloatAsState(
        targetValue = if (dialogEntered || isEInk) 1f else 0f,
        animationSpec = tween(
            durationMillis = if (isEInk) 0 else 360,
            easing = FastOutSlowInEasing,
        ),
        label = "nengajoDialogFadeIn",
    )

    // Smooth unhurried card emergence overlapping the final golden burst of the envelope video.
    val cardRevealProgressState = animateFloatAsState(
        targetValue = if (cardRevealing) 1f else 0f,
        animationSpec = tween(
            durationMillis = if (isEInk) 0 else 820,
            easing = FastOutSlowInEasing,
        ),
        label = "nengajoCardReveal",
    )

    // Live 3D tilt (device gravity/accelerometer parallax + non-consuming touch drag).
    // Stored as State objects and read strictly inside graphicsLayer / drawWithCache
    // so zero frames recompose the dialog tree during envelope video, sway, or 3D flip.
    val context = LocalContext.current
    val envelopeOpaque = envelopeVisible && !cardRevealing
    val sensorTiltXState = remember { mutableFloatStateOf(0f) }
    val sensorTiltYState = remember { mutableFloatStateOf(0f) }
    var dragTiltTargetX by remember { mutableFloatStateOf(0f) }
    var dragTiltTargetY by remember { mutableFloatStateOf(0f) }

    DisposableEffect(context, liveMotion, isEInk, envelopeOpaque, previewOpen, letterOpen) {
        if (!liveMotion || isEInk || envelopeOpaque || previewOpen || letterOpen) {
            sensorTiltXState.floatValue = 0f
            sensorTiltYState.floatValue = 0f
            return@DisposableEffect onDispose { }
        }
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val sensor = sensorManager?.getDefaultSensor(Sensor.TYPE_GRAVITY)
            ?: sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        if (sensorManager == null || sensor == null) {
            return@DisposableEffect onDispose { }
        }
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                if (isFlippingNow()) return
                val gx = (event.values.getOrNull(0) ?: 0f).coerceIn(-6f, 6f)
                val gy = (event.values.getOrNull(1) ?: 0f).coerceIn(-6f, 6f)
                val targetY = (-gx * 1.15f).coerceIn(-6f, 6f)
                val targetX = ((gy - 3.5f) * 0.9f).coerceIn(-5f, 5f)
                sensorTiltXState.floatValue += (targetX - sensorTiltXState.floatValue) * 0.08f
                sensorTiltYState.floatValue += (targetY - sensorTiltYState.floatValue) * 0.08f
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        runCatching {
            sensorManager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_GAME)
        }
        onDispose {
            runCatching { sensorManager.unregisterListener(listener) }
        }
    }

    val dragTiltXState = animateFloatAsState(
        targetValue = dragTiltTargetX,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "nengajoDragTiltX",
    )
    val dragTiltYState = animateFloatAsState(
        targetValue = dragTiltTargetY,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "nengajoDragTiltY",
    )

    // Slow breathing holographic light sweep + subtle organic 3D floating sway.
    // Paused while the opaque full-screen envelope video plays or export preview is open.
    val idleTransitionActive = liveMotion && !isEInk && !envelopeOpaque && !previewOpen && !letterOpen
    val staticFoilPhase = remember { mutableFloatStateOf(0.35f) }
    val staticIdlePhase = remember { mutableFloatStateOf(0f) }
    val foilPhaseState: androidx.compose.runtime.State<Float>
    val idlePhaseRadState: androidx.compose.runtime.State<Float>
    if (idleTransitionActive) {
        val infiniteTransition = rememberInfiniteTransition(label = "nengajoFoil")
        foilPhaseState = infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 9000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "nengajoFoilPhase",
        )
        idlePhaseRadState = infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = (PI * 2.0).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 10500, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "nengajoIdleSwayPhase",
        )
    } else {
        foilPhaseState = staticFoilPhase
        idlePhaseRadState = staticIdlePhase
    }

    val dragActive = abs(dragTiltTargetX) > 0.1f || abs(dragTiltTargetY) > 0.1f
    val idleScale = if (!idleTransitionActive) {
        0f
    } else if (dragActive) {
        0.35f
    } else {
        1f
    }
    fun currentTiltX(): Float {
        val phase = idlePhaseRadState.value
        val idleTiltX = (cos(phase * 2f) * 1.4f + sin(phase) * 1.6f + 1.2f) * idleScale
        return ((idleTiltX + sensorTiltXState.floatValue + dragTiltXState.value) * flipTiltDamp())
            .coerceIn(-10f, 10f)
    }
    fun currentTiltY(): Float {
        val idleTiltY = sin(idlePhaseRadState.value) * 4.2f * idleScale
        return ((idleTiltY + sensorTiltYState.floatValue + dragTiltYState.value) * flipTiltDamp())
            .coerceIn(-12f, 12f)
    }
    fun currentFloatYDp(): Float = sin(idlePhaseRadState.value) * 4f * idleScale * flipTiltDamp()

    fun unsealEnvelope() {
        cardRevealing = true
        envelopeVisible = false
        runCatching { uiPreferences?.winterEnvelopeUnsealedYear()?.set(year) }
        addOwnedWinterRelics(uiPreferences, WinterRelicKey.NENGAJO, WinterRelicKey.RING)
    }

    fun revealOmikuji() {
        fallbackOmikujiYear = year
        runCatching { uiPreferences?.winterOmikujiYearRevealed()?.set(year) }
    }

    fun updateOmikujiMask(mask: String) {
        fallbackOmikujiMask = mask
        runCatching { uiPreferences?.winterOmikujiScratchMask()?.set(mask) }
    }

    val isRussian = isWinterRussianLocale()
    fun pinHatsuyomi() {
        val candidates = buildList {
            stats.topTitle.trim().takeIf { it.isNotBlank() }?.let(::add)
            uiPreferences?.winterTriptychMangaTitle()?.get()?.trim()?.takeIf { it.isNotBlank() }?.let(::add)
            uiPreferences?.winterTriptychAnimeTitle()?.get()?.trim()?.takeIf { it.isNotBlank() }?.let(::add)
            uiPreferences?.winterTriptychNovelTitle()?.get()?.trim()?.takeIf { it.isNotBlank() }?.let(::add)
        }.distinct()
        val current = fallbackHatsuyomiTitle.ifBlank {
            uiPreferences?.winterHatsuyomiTitle()?.get().orEmpty()
        }.trim()
        val title = when {
            candidates.isEmpty() -> resolveWinterMoko(AYMR.strings.winter_m_dialog_001, (year).toString())
            candidates.size == 1 -> candidates.first()
            else -> {
                val idx = candidates.indexOf(current)
                candidates[(idx + 1) % candidates.size]
            }
        }
        val date = formatWinterHatsuyomiDate(today, isRussian = isRussian)
        fallbackHatsuyomiTitle = title
        fallbackHatsuyomiDate = date
        runCatching { uiPreferences?.winterHatsuyomiTitle()?.set(title) }
        runCatching { uiPreferences?.winterHatsuyomiDate()?.set(date) }
        runCatching { uiPreferences?.winterHatsuyomiEpochDay()?.set(today.toEpochDay()) }
        runCatching { uiPreferences?.winterHatsuyomiYear()?.set(year) }
        addOwnedWinterRelics(uiPreferences, WinterRelicKey.HATSUYOMI)
    }

    fun setRelicRing(enabled: Boolean) {
        fallbackRelicRing = enabled
        runCatching { uiPreferences?.winterRelicRingEnabled()?.set(enabled) }
    }

    fun enableCozyEvening() {
        runCatching { uiPreferences?.appTheme()?.set(AppTheme.WINTER_HEARTH) }
        val actOverride = sanitizeWinterDebugOverride(uiPreferences?.winterDebugActOverride()?.get() ?: "AUTO")
        if (isWashiDateUnlocked(today, actOverride)) {
            runCatching {
                Injekt.get<NovelReaderPreferences>()
                    .backgroundTexture()
                    .set(NovelReaderBackgroundTexture.WINTER_PAPER)
            }
        }
    }

    fun enableWinterTheme() {
        runCatching { uiPreferences?.appTheme()?.set(AppTheme.WINTER_HEARTH) }
    }

    Dialog(
        onDismissRequest = {
            when {
                letterOpen -> letterOpen = false
                previewOpen -> previewOpen = false
                admire -> admire = false
                envelopeVisible && envelopeOpening -> unsealEnvelope()
                else -> onDismiss()
            }
        },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        val dialogWindow = (LocalView.current.parent as? DialogWindowProvider)?.window
        DisposableEffect(dialogWindow, isEInk, colors.isDark, envelopeOpaque) {
            dialogWindow?.setWindowAnimations(0)
            dialogWindow?.setGravity(Gravity.CENTER)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                dialogWindow?.let { window ->
                    // Avoid double-blurring with both setBackgroundBlurRadius and FLAG_BLUR_BEHIND.
                    runCatching { window.setBackgroundBlurRadius(0) }
                    val params = window.attributes
                    if (!isEInk && !envelopeOpaque) {
                        params.blurBehindRadius = 32
                        params.flags = params.flags or WindowManager.LayoutParams.FLAG_BLUR_BEHIND
                    } else {
                        params.blurBehindRadius = 0
                        params.flags = params.flags and WindowManager.LayoutParams.FLAG_BLUR_BEHIND.inv()
                    }
                    window.attributes = params
                }
            }
            @Suppress("DEPRECATION")
            dialogWindow?.setDimAmount(
                if (isEInk || envelopeOpaque) {
                    0f
                } else if (colors.isDark) {
                    0.35f
                } else {
                    0.45f
                },
            )
            onDispose { }
        }

        val backdropColor = when {
            isEInk && isEInkColor -> Color(0xFFFAF7F2)
            isEInk -> if (colors.isDark) Color.Black else Color.White
            colors.isDark -> Color(0x8F060506)
            else -> Color(0x5C181210)
        }
        val backdropInteraction = remember { MutableInteractionSource() }
        val cardShape = remember { RoundedCornerShape(26.dp) }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = dialogFadeInState.value }
                .background(backdropColor)
                .clickable(
                    interactionSource = backdropInteraction,
                    indication = null,
                ) {
                    when {
                        letterOpen -> letterOpen = false
                        previewOpen -> previewOpen = false
                        admire -> admire = false
                        else -> onDismiss()
                    }
                },
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                // Soft dynamic floating 3D shadow plane behind the card (shifts opposite to tilt).
                if (!isEInk) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.95f)
                            .widthIn(max = 420.dp)
                            .fillMaxHeight(0.96f)
                            .graphicsLayer {
                                val reveal = cardRevealProgressState.value
                                val tiltX = currentTiltX()
                                val tiltY = currentTiltY()
                                val damp = flipTiltDamp()
                                alpha = reveal * 0.72f
                                translationX = (-tiltY * 1.8f).dp.toPx()
                                translationY = (14f + tiltX * 1.2f + currentFloatYDp()).dp.toPx()
                                val s = 0.90f + 0.08f * reveal
                                scaleX = s * (0.28f + 0.72f * damp)
                                scaleY = s
                            }
                            .drawWithCache {
                                val brush = Brush.radialGradient(
                                    colors = listOf(
                                        Color.Black.copy(alpha = 0.62f),
                                        Color.Black.copy(alpha = 0.24f),
                                        Color.Transparent,
                                    ),
                                    center = Offset(size.width * 0.5f, size.height * 0.52f),
                                    radius = size.maxDimension * 0.68f,
                                )
                                val corner = CornerRadius(30.dp.toPx())
                                onDrawBehind {
                                    drawRoundRect(brush = brush, cornerRadius = corner)
                                }
                            },
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.95f)
                        .widthIn(max = 420.dp)
                        .fillMaxHeight(0.96f)
                        .then(
                            if (isEInk) {
                                Modifier
                            } else {
                                Modifier.graphicsLayer {
                                    val reveal = cardRevealProgressState.value
                                    rotationX = if (envelopeOpaque) 0f else currentTiltX()
                                    rotationY = if (envelopeOpaque) 0f else (flipRotationState.value + currentTiltY())
                                    translationY = if (cardRevealing) currentFloatYDp().dp.toPx() else 0f
                                    cameraDistance = 12f * density
                                    alpha = reveal
                                    val s = 0.92f + 0.08f * reveal
                                    scaleX = s
                                    scaleY = s
                                }
                            },
                        )
                        // Non-consuming observer drives subtle 3D drag tilt only after touchSlop,
                        // so button taps (e.g. Flip) never snap tilt or start competing springs.
                        .pointerInput(liveMotion, isEInk, envelopeVisible) {
                            if (!liveMotion || isEInk || envelopeVisible) return@pointerInput
                            val touchSlopSq = viewConfiguration.touchSlop * viewConfiguration.touchSlop
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                                var dragging = false
                                do {
                                    val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                                    val activePointer = event.changes.firstOrNull { it.pressed }
                                    if (activePointer != null && !isFlippingNow() && size.width > 0 &&
                                        size.height > 0
                                    ) {
                                        if (!dragging) {
                                            val dx = activePointer.position.x - down.position.x
                                            val dy = activePointer.position.y - down.position.y
                                            if (dx * dx + dy * dy > touchSlopSq) {
                                                dragging = true
                                            }
                                        }
                                        if (dragging) {
                                            val nx = ((activePointer.position.x / size.width.toFloat()) - 0.5f) * 2f
                                            val ny = ((activePointer.position.y / size.height.toFloat()) - 0.5f) * 2f
                                            dragTiltTargetY = (nx * 9.5f).coerceIn(-10f, 10f)
                                            dragTiltTargetX = (-ny * 7.5f).coerceIn(-8f, 8f)
                                        }
                                    }
                                } while (event.changes.any { it.pressed })
                                if (dragging) {
                                    dragTiltTargetX = 0f
                                    dragTiltTargetY = 0f
                                }
                            }
                        }
                        // Taps on the card itself must never dismiss through the backdrop.
                        .pointerInput(Unit) { detectTapGestures { } }
                        .then(
                            if ((previewOpen || letterOpen) && draw != null) {
                                Modifier.clearAndSetSemantics { }
                            } else {
                                Modifier
                            },
                        ),
                ) {
                    if (!isEInk && draw != null) {
                        // Keep both faces mounted so the 90° midpoint never inflates layout or decodes WebP.
                        // Promote to offscreen GPU textures only while flipping so Skia rotates a flat quad
                        // instead of re-rasterizing text shadows, canvases, and nested layers every angle.
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .zIndex(if (isFrontSide) 1f else 0f)
                                .graphicsLayer {
                                    val angle = flipRotationState.value
                                    alpha = if (angle <= 90f) 1f else 0f
                                    compositingStrategy = if (angle > 0.05f && angle < 179.95f) {
                                        CompositingStrategy.Offscreen
                                    } else {
                                        CompositingStrategy.Auto
                                    }
                                }
                                .then(if (isFrontSide) Modifier else Modifier.clearAndSetSemantics {})
                                .pointerInput(isFrontSide) {
                                    if (!isFrontSide) {
                                        awaitEachGesture {
                                            val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                                            event.changes.forEach { it.consume() }
                                        }
                                    } else {
                                        detectTapGestures { }
                                    }
                                },
                        ) {
                            WinterNengajoFrontFace(
                                palette = palette,
                                isEInk = false,
                                isAct1 = isAct1,
                                year = year,
                                today = today,
                                stats = stats,
                                draw = draw,
                                omikujiRevealed = omikujiRevealed,
                                omikujiScratchMask = effectiveOmikujiMask,
                                onOmikujiScratchMaskChange = { updateOmikujiMask(it) },
                                onOmikujiReveal = { revealOmikuji() },
                                onSavePostcard = {
                                    previewMode = PostcardExportMode.MY_YEAR
                                    previewOpen = true
                                },
                                onTryWinterTheme = { enableWinterTheme() },
                                onEnableCozyEvening = { enableCozyEvening() },
                                showTryWinterTheme = !isAct1 && !cozyThemeAlreadyOn,
                                cozyThemeAlreadyOn = cozyThemeAlreadyOn,
                                onFlip = {
                                    admire = false
                                    dragTiltTargetX = 0f
                                    dragTiltTargetY = 0f
                                    flipped = true
                                },
                                onDismiss = onDismiss,
                                admire = admire,
                                onToggleAdmire = { admire = !admire },
                                liveMotion = liveMotion,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .zIndex(if (!isFrontSide) 1f else 0f)
                                .graphicsLayer {
                                    val angle = flipRotationState.value
                                    rotationY = 180f
                                    alpha = if (angle > 90f) 1f else 0f
                                    compositingStrategy = if (angle > 0.05f && angle < 179.95f) {
                                        CompositingStrategy.Offscreen
                                    } else {
                                        CompositingStrategy.Auto
                                    }
                                }
                                .then(if (!isFrontSide) Modifier else Modifier.clearAndSetSemantics {})
                                .pointerInput(isFrontSide) {
                                    if (isFrontSide) {
                                        awaitEachGesture {
                                            val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                                            event.changes.forEach { it.consume() }
                                        }
                                    } else {
                                        detectTapGestures { }
                                    }
                                },
                        ) {
                            WinterNengajoBackFace(
                                palette = palette,
                                isEInk = false,
                                stats = stats,
                                draw = draw,
                                year = year,
                                ownerName = ownerName,
                                hatsuyomiTitle = effectiveHatsuyomiTitle,
                                hatsuyomiDate = effectiveHatsuyomiDate,
                                onPinHatsuyomi = { pinHatsuyomi() },
                                relicRing = effectiveRelicRing,
                                onRelicRingChange = { setRelicRing(it) },
                                onBack = {
                                    admire = false
                                    dragTiltTargetX = 0f
                                    dragTiltTargetY = 0f
                                    flipped = false
                                },
                                onGreetFriend = {
                                    previewMode = PostcardExportMode.GREET_FRIEND
                                    previewOpen = true
                                },
                                onOpenLetter = { letterOpen = true },
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    } else if (isFrontSide) {
                        WinterNengajoFrontFace(
                            palette = palette,
                            isEInk = isEInk,
                            isAct1 = isAct1,
                            year = year,
                            today = today,
                            stats = stats,
                            draw = draw,
                            omikujiRevealed = omikujiRevealed,
                            omikujiScratchMask = effectiveOmikujiMask,
                            onOmikujiScratchMaskChange = { updateOmikujiMask(it) },
                            onOmikujiReveal = { revealOmikuji() },
                            onSavePostcard = {
                                previewMode = PostcardExportMode.MY_YEAR
                                previewOpen = true
                            },
                            onTryWinterTheme = { enableWinterTheme() },
                            onEnableCozyEvening = { enableCozyEvening() },
                            showTryWinterTheme = !isAct1 && !cozyThemeAlreadyOn,
                            cozyThemeAlreadyOn = cozyThemeAlreadyOn,
                            onFlip = {
                                admire = false
                                dragTiltTargetX = 0f
                                dragTiltTargetY = 0f
                                flipped = true
                            },
                            onDismiss = onDismiss,
                            admire = admire,
                            onToggleAdmire = { if (!isEInk) admire = !admire },
                            liveMotion = liveMotion,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else if (draw != null) {
                        WinterNengajoBackFace(
                            palette = palette,
                            isEInk = isEInk,
                            stats = stats,
                            draw = draw,
                            year = year,
                            ownerName = ownerName,
                            hatsuyomiTitle = effectiveHatsuyomiTitle,
                            hatsuyomiDate = effectiveHatsuyomiDate,
                            onPinHatsuyomi = { pinHatsuyomi() },
                            relicRing = effectiveRelicRing,
                            onRelicRingChange = { setRelicRing(it) },
                            onBack = {
                                admire = false
                                dragTiltTargetX = 0f
                                dragTiltTargetY = 0f
                                flipped = false
                            },
                            onGreetFriend = {
                                previewMode = PostcardExportMode.GREET_FRIEND
                                previewOpen = true
                            },
                            onOpenLetter = { letterOpen = true },
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        // Act I has no back face; keep the cozy front visible if a stale
                        // toggle ever asks for it.
                        WinterNengajoFrontFace(
                            palette = palette,
                            isEInk = isEInk,
                            isAct1 = true,
                            year = year,
                            today = today,
                            stats = stats,
                            draw = null,
                            omikujiRevealed = omikujiRevealed,
                            omikujiScratchMask = effectiveOmikujiMask,
                            onOmikujiScratchMaskChange = { updateOmikujiMask(it) },
                            onOmikujiReveal = { revealOmikuji() },
                            onSavePostcard = {
                                previewMode = PostcardExportMode.MY_YEAR
                                previewOpen = true
                            },
                            onTryWinterTheme = { enableWinterTheme() },
                            onEnableCozyEvening = { enableCozyEvening() },
                            showTryWinterTheme = false,
                            cozyThemeAlreadyOn = cozyThemeAlreadyOn,
                            onFlip = { },
                            onDismiss = onDismiss,
                            admire = admire,
                            onToggleAdmire = { if (!isEInk) admire = !admire },
                            liveMotion = liveMotion,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    // Dedicated glare/sheen overlay with cached brushes: avoids re-recording faces
                    // at 120Hz and skips BlendMode.Screen passes completely during the middle of a flip.
                    if (!isEInk && cardRevealing) {
                        Spacer(
                            modifier = Modifier
                                .zIndex(2f)
                                .fillMaxSize()
                                .drawWithCache {
                                    val glareAlpha = if (palette.isLight) 0.16f else 0.18f
                                    val glareRadius = size.width * 0.72f
                                    val glareBrush = Brush.radialGradient(
                                        colors = listOf(
                                            palette.glare.copy(alpha = glareAlpha),
                                            palette.foilSheen.copy(alpha = glareAlpha * 0.42f),
                                            Color.Transparent,
                                        ),
                                        center = Offset.Zero,
                                        radius = glareRadius,
                                    )
                                    val bandW = size.width * 0.34f
                                    val sheenBrush = Brush.linearGradient(
                                        colors = listOf(
                                            Color.Transparent,
                                            palette.foilSheen.copy(alpha = if (palette.isLight) 0.08f else 0.09f),
                                            Color.Transparent,
                                        ),
                                        start = Offset(-bandW, 0f),
                                        end = Offset(bandW, size.height),
                                    )
                                    val cornerPx = 26.dp.toPx()
                                    val cornerRadius = CornerRadius(cornerPx, cornerPx)
                                    onDrawBehind {
                                        val angle = flipRotationState.value
                                        val glareWeight = ((abs(angle - 90f) - 25f) / 65f).coerceIn(0f, 1f)
                                        if (glareWeight <= 0.01f) return@onDrawBehind
                                        val phaseRad = foilPhaseState.value * PI.toFloat() * 2f
                                        val tiltX = currentTiltX()
                                        val tiltY = currentTiltY()
                                        val gx = (0.5f + sin(phaseRad) * 0.28f + tiltY / 26f).coerceIn(0.08f, 0.92f) *
                                            size.width
                                        val gy = (0.30f + cos(phaseRad) * 0.20f - tiltX / 24f).coerceIn(0.08f, 0.88f) *
                                            size.height
                                        translate(left = gx, top = gy) {
                                            drawRoundRect(
                                                brush = glareBrush,
                                                topLeft = Offset(-gx, -gy),
                                                size = size,
                                                cornerRadius = cornerRadius,
                                                alpha = glareWeight,
                                                blendMode = BlendMode.Screen,
                                            )
                                        }
                                        val sheenShift = (sin(phaseRad * 0.7f) * 0.5f + 0.5f) * 0.85f + (tiltY / 35f)
                                        val sx = size.width * (sheenShift - 0.15f)
                                        translate(left = sx, top = 0f) {
                                            drawRoundRect(
                                                brush = sheenBrush,
                                                topLeft = Offset(-sx, 0f),
                                                size = size,
                                                cornerRadius = cornerRadius,
                                                alpha = glareWeight,
                                                blendMode = BlendMode.Screen,
                                            )
                                        }
                                    }
                                },
                        )
                    }
                }
            }

            // Full-screen edge-to-edge Mizuhiki envelope overlaid above the pre-composed 3D card.
            if (envelopeVisible) {
                WinterMizuhikiEnvelope(
                    palette = palette,
                    year = year,
                    onRevealCard = { cardRevealing = true },
                    onOpeningChange = { envelopeOpening = it },
                    onUnsealed = {
                        envelopeOpening = false
                        unsealEnvelope()
                    },
                    modifier = Modifier.fillMaxSize(),
                    motionEnabled = liveMotion,
                )
            }

            if (previewOpen && draw != null) {
                WinterPostcardPreviewLayer(
                    palette = palette,
                    edition = draw.edition,
                    rarity = draw.rarity,
                    stats = stats,
                    fortuneIndex = draw.fortuneIndex,
                    year = year,
                    mode = previewMode,
                    onModeChange = { previewMode = it },
                    wishIndex = friendWishIndex,
                    onNextWish = { friendWishIndex = (friendWishIndex + 1) % winterFriendWishes.size },
                    ownerName = ownerName,
                    isAmoled = colors.isAmoled,
                    onClose = { previewOpen = false },
                    modifier = Modifier.fillMaxSize(),
                )
            }

            if (draw != null) {
                WinterUnfoldedLetterOverlay(
                    visible = letterOpen,
                    palette = palette,
                    edition = draw.edition,
                    year = year,
                    ownerName = ownerName,
                    isEInk = isEInk,
                    onClose = { letterOpen = false },
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}

/** Full-bleed artwork + lower scrim shown under the envelope while it unboxes. */
@Composable
private fun WinterArtBackdrop(
    palette: WinterNengajoPalette,
    modifier: Modifier = Modifier,
) {
    Box(modifier.background(palette.surface)) {
        Image(
            painter = painterResource(id = palette.edition.drawableRes),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            alignment = Alignment.TopCenter,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(winterArtScrimBrush(palette)),
        )
    }
}

private fun winterArtScrimBrush(palette: WinterNengajoPalette): Brush = Brush.verticalGradient(
    colorStops = arrayOf(
        0f to palette.scrim.copy(alpha = 0.14f),
        0.10f to palette.scrim.copy(alpha = 0f),
        0.40f to palette.scrim.copy(alpha = 0f),
        0.48f to palette.scrim.copy(alpha = 0.70f),
        0.55f to palette.scrim.copy(alpha = 0.92f),
        0.66f to palette.scrim.copy(alpha = 0.97f),
        1f to palette.scrim,
    ),
)

@Composable
private fun rememberWinterInkFilter(isEInk: Boolean, isEInkColor: Boolean): ColorFilter? =
    remember(isEInk, isEInkColor) {
        when {
            !isEInk -> null
            isEInkColor -> ColorFilter.colorMatrix(
                ColorMatrix().apply { setToSaturation(0.86f) },
            )
            else -> ColorFilter.colorMatrix(
                ColorMatrix().apply { setToSaturation(0f) },
            )
        }
    }

@Composable
private fun WinterNengajoFrontFace(
    palette: WinterNengajoPalette,
    isEInk: Boolean,
    isAct1: Boolean,
    year: Int,
    today: LocalDate,
    stats: WinterReaderStats,
    draw: NengajoDrawResult?,
    omikujiRevealed: Boolean,
    omikujiScratchMask: String = "",
    onOmikujiScratchMaskChange: (String) -> Unit = {},
    onOmikujiReveal: () -> Unit,
    onSavePostcard: () -> Unit,
    onTryWinterTheme: () -> Unit,
    onEnableCozyEvening: () -> Unit,
    showTryWinterTheme: Boolean,
    cozyThemeAlreadyOn: Boolean,
    onFlip: () -> Unit,
    onDismiss: () -> Unit,
    admire: Boolean,
    onToggleAdmire: () -> Unit,
    liveMotion: Boolean,
    modifier: Modifier = Modifier,
) {
    val cardShape = RoundedCornerShape(26.dp)
    val scrollState = rememberScrollState()

    if (isEInk) {
        // E-Ink: solid paper, a crisp 186 dp artwork strip with a hairline, then text.
        val inkFilter = rememberWinterInkFilter(isEInk = true, isEInkColor = palette.isEInkColor)
        Column(
            modifier = modifier
                .clip(cardShape)
                .background(palette.surface)
                .border(1.dp, palette.frame, cardShape),
        ) {
            val einkUiPrefs = remember { winterUiPreferencesOrNull() }
            val einkAlreadyPeeked = remember(einkUiPrefs) {
                runCatching { einkUiPrefs?.winterFrostPeekUnlocked()?.get() == true }.getOrDefault(false)
            }
            var einkPeek by remember { mutableStateOf(einkAlreadyPeeked) }
            val einkTeaser = if (isAct1 && einkPeek) {
                when (remember(stats) { resolveWinterProfile(stats) }) {
                    WinterReaderProfile.LEGEND -> stringResource(
                        AYMR.strings.winter_frost_peek_teaser_legend,
                        stats.chaptersAndEpisodes.toString(),
                    )
                    WinterReaderProfile.ACTIVE -> stringResource(AYMR.strings.winter_frost_peek_teaser_active)
                    WinterReaderProfile.CASUAL,
                    WinterReaderProfile.NEWBIE,
                    -> stringResource(AYMR.strings.winter_frost_peek_teaser_casual)
                }
            } else {
                ""
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(186.dp)
                    .then(
                        if (isAct1) {
                            Modifier.clickable(role = Role.Button) {
                                einkPeek = !einkPeek
                                if (einkPeek) {
                                    runCatching { einkUiPrefs?.winterFrostPeekUnlocked()?.set(true) }
                                    emitWinterSecretFeature(AchievementEvent.Feature.WINTER_FROST_PEEK)
                                }
                            }
                        } else {
                            Modifier
                        },
                    ),
            ) {
                Image(
                    painter = painterResource(id = palette.edition.drawableRes),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    alignment = Alignment.TopCenter,
                    colorFilter = inkFilter,
                    modifier = Modifier.fillMaxSize(),
                )
                if (isAct1 && einkPeek && einkTeaser.isNotBlank()) {
                    Text(
                        text = einkTeaser,
                        color = palette.title,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .background(palette.surface.copy(alpha = 0.92f))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
                WinterTopBar(
                    palette = palette,
                    isEInk = true,
                    isAct1 = isAct1,
                    admire = false,
                    onToggleAdmire = { },
                    onFlip = onFlip,
                    onDismiss = onDismiss,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 6.dp, start = 6.dp, end = 6.dp),
                )
                WinterHankoButton(
                    edition = palette.edition,
                    isAct1 = isAct1,
                    palette = palette,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 10.dp, bottom = 8.dp),
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.5.dp)
                    .background(palette.title),
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(scrollState)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                WinterFrontBody(
                    palette = palette,
                    isEInk = true,
                    isAct1 = isAct1,
                    year = year,
                    today = today,
                    stats = stats,
                    draw = draw,
                    omikujiRevealed = omikujiRevealed,
                    omikujiScratchMask = omikujiScratchMask,
                    onOmikujiScratchMaskChange = onOmikujiScratchMaskChange,
                    onOmikujiReveal = onOmikujiReveal,
                    onSavePostcard = onSavePostcard,
                    onTryWinterTheme = onTryWinterTheme,
                    onEnableCozyEvening = onEnableCozyEvening,
                    showTryWinterTheme = showTryWinterTheme,
                    cozyThemeAlreadyOn = cozyThemeAlreadyOn,
                    frostThawed = einkPeek,
                    motionEnabled = liveMotion,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        return
    }

    val artScale by animateFloatAsState(
        targetValue = if (admire) 1.035f else 1f,
        animationSpec = tween(durationMillis = 750, easing = FastOutSlowInEasing),
        label = "artScale",
    )

    // Act I "Warm Breath": the teaser quote rests strictly behind a 100% opaque frosted artwork layer.
    // Once ~30% of the frosted pane (10×6 grid) is wiped, the remaining frost melts automatically and unlocks the achievement.
    val frostHaptics = LocalAppHaptics.current
    val frostUiPrefs = remember { winterUiPreferencesOrNull() }
    val frostAlreadyUnlocked = remember(frostUiPrefs) {
        runCatching { frostUiPrefs?.winterFrostPeekUnlocked()?.get() == true }.getOrDefault(false)
    }
    var frostWipePoints by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var frostWipedCells by remember { mutableStateOf<Set<Int>>(emptySet()) }
    var frostAutoThawing by remember { mutableStateOf(frostAlreadyUnlocked) }
    val frostAutoMelt = remember { Animatable(if (frostAlreadyUnlocked) 1f else 0f) }

    LaunchedEffect(frostAutoThawing) {
        if (frostAutoThawing && !frostAlreadyUnlocked) {
            frostHaptics.tap()
            runCatching { frostUiPrefs?.winterFrostPeekUnlocked()?.set(true) }
            emitWinterSecretFeature(AchievementEvent.Feature.WINTER_FROST_PEEK)
            frostAutoMelt.animateTo(1f, animationSpec = tween(1_100, easing = FastOutSlowInEasing))
        }
    }

    val frostTeaserText = if (isAct1) {
        val profile = remember(stats) { resolveWinterProfile(stats) }
        when (profile) {
            WinterReaderProfile.LEGEND -> stringResource(
                AYMR.strings.winter_frost_peek_teaser_legend,
                stats.chaptersAndEpisodes.toString(),
            )
            WinterReaderProfile.ACTIVE -> stringResource(AYMR.strings.winter_frost_peek_teaser_active)
            WinterReaderProfile.CASUAL,
            WinterReaderProfile.NEWBIE,
            -> stringResource(AYMR.strings.winter_frost_peek_teaser_casual)
        }
    } else {
        ""
    }

    Box(
        modifier = modifier
            .clip(cardShape)
            .background(palette.surface)
            .border(1.dp, palette.frame, cardShape),
    ) {
        Image(
            painter = painterResource(id = palette.edition.drawableRes),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            alignment = Alignment.TopCenter,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = artScale
                    scaleY = artScale
                },
        )

        if (isAct1 && !admire && frostTeaserText.isNotBlank()) {
            // Quote sits inside the upper 48% so the opaque frost pane (0..54%) conceals it 100% before wiping.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.48f)
                    .padding(horizontal = 22.dp, vertical = 24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            Brush.radialGradient(
                                0.0f to Color(0xC20B1011),
                                0.68f to Color(0x6C0B1011),
                                1.0f to Color.Transparent,
                            ),
                        )
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                ) {
                    Text(
                        text = frostTeaserText,
                        style = TextStyle(
                            color = Color(0xFFFFF6E6),
                            fontFamily = FontFamily.Serif,
                            fontStyle = FontStyle.Italic,
                            fontSize = 13.5.sp,
                            lineHeight = 19.sp,
                            shadow = Shadow(color = Color(0xEE0B0E14), blurRadius = 12f),
                        ),
                        textAlign = TextAlign.Center,
                    )
                }
            }
            if (frostAutoMelt.value < 0.995f) {
                WinterAct1FrostCanvas(
                    editionDrawableRes = palette.edition.drawableRes,
                    wipePoints = frostWipePoints,
                    autoMeltFraction = frostAutoMelt.value,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        if (admire) {
            WinterAdmireAura(
                palette = palette,
                animate = liveMotion,
                modifier = Modifier.fillMaxSize(),
            )
        }

        val bodyScrimBrush = remember(palette.scrim) {
            Brush.verticalGradient(
                colorStops = arrayOf(
                    0.00f to Color.Transparent,
                    0.18f to palette.scrim.copy(alpha = 0.72f),
                    0.34f to palette.scrim.copy(alpha = 0.92f),
                    1.00f to palette.scrim.copy(alpha = 0.98f),
                ),
            )
        }
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val availableHeight = maxHeight
            val useScrollFallback = availableHeight < 540.dp
            val contentModifier = if (useScrollFallback) {
                Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
            } else {
                Modifier.fillMaxSize()
            }
            val admireGestureModifier = if (admire) {
                Modifier
            } else if (isAct1) {
                Modifier.pointerInput(isAct1) {
                    val cols = 10
                    val rows = 6
                    fun markCells(pt: Offset, widthPx: Float, frostHPx: Float, target: MutableSet<Int>) {
                        if (widthPx <= 0f || frostHPx <= 0f) return
                        val cx = ((pt.x / widthPx) * cols).toInt().coerceIn(0, cols - 1)
                        val cy = ((pt.y / frostHPx) * rows).toInt().coerceIn(0, rows - 1)
                        for (dx in -1..1) {
                            for (dy in -1..1) {
                                val nx = cx + dx
                                val ny = cy + dy
                                if (nx in 0 until cols && ny in 0 until rows) {
                                    target.add(ny * cols + nx)
                                }
                            }
                        }
                    }
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        down.consume()
                        val yOff = 52.dp.toPx()
                        val cardW = size.width.toFloat().coerceAtLeast(1f)
                        val frostH = (size.height + yOff) * 0.56f
                        var lastPt = Offset(down.position.x, down.position.y + yOff)
                        val stepPx = 10.dp.toPx()
                        frostHaptics.tap()
                        val updatedPts = frostWipePoints.toMutableList()
                        val updatedCells = frostWipedCells.toMutableSet()
                        if (updatedPts.size < 260) updatedPts.add(lastPt)
                        markCells(lastPt, cardW, frostH, updatedCells)
                        frostWipePoints = updatedPts
                        frostWipedCells = updatedCells
                        if (!frostAutoThawing && (updatedCells.size >= 18 || updatedPts.size >= 16)) {
                            frostAutoThawing = true
                        }
                        do {
                            val event = awaitPointerEvent()
                            val activeChange = event.changes.firstOrNull { it.pressed }
                            if (activeChange != null) {
                                activeChange.consume()
                                val nextPt = Offset(activeChange.position.x, activeChange.position.y + yOff)
                                val dist = kotlin.math.hypot(nextPt.x - lastPt.x, nextPt.y - lastPt.y)
                                if (dist >= stepPx * 0.45f) {
                                    val steps = (dist / stepPx).toInt().coerceAtLeast(1)
                                    val buf = frostWipePoints.toMutableList()
                                    val cellBuf = frostWipedCells.toMutableSet()
                                    for (i in 1..steps) {
                                        val frac = i.toFloat() / steps
                                        val interp = Offset(
                                            lastPt.x + (nextPt.x - lastPt.x) * frac,
                                            lastPt.y + (nextPt.y - lastPt.y) * frac,
                                        )
                                        if (buf.size < 260) buf.add(interp)
                                        markCells(interp, cardW, frostH, cellBuf)
                                    }
                                    lastPt = nextPt
                                    frostWipePoints = buf
                                    frostWipedCells = cellBuf
                                    if (!frostAutoThawing && (cellBuf.size >= 18 || buf.size >= 16)) {
                                        frostAutoThawing = true
                                    }
                                }
                            }
                        } while (event.changes.any { it.pressed })
                    }
                }
            } else {
                Modifier.pointerInput(Unit) {
                    val toggleAdmire = onToggleAdmire
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        var finishedEarly = false
                        withTimeoutOrNull(420L) {
                            waitForUpOrCancellation()
                            finishedEarly = true
                        }
                        if (!finishedEarly) {
                            val released = waitForUpOrCancellation()
                            if (released != null) toggleAdmire()
                        }
                    }
                }
            }

            Column(modifier = contentModifier) {
                Spacer(Modifier.height(52.dp))
                // Clear artwork window flexes to fill all spare height so CTAs never scroll off-screen.
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (useScrollFallback) {
                                Modifier.height((availableHeight * 0.28f).coerceAtLeast(110.dp))
                            } else {
                                Modifier.weight(1f)
                            },
                        )
                        .then(admireGestureModifier),
                ) {
                    // Compact thaw progress pill shown strictly during Act I wiping (never overlaps the teaser quote).
                    val thawProgress = maxOf(
                        frostWipedCells.size / 18f,
                        frostWipePoints.size / 16f,
                    ).coerceIn(0f, 1f)
                    val thawPct = (thawProgress * 100f).toInt().coerceIn(0, 100)
                    androidx.compose.animation.AnimatedVisibility(
                        visible = isAct1 && !admire && frostWipePoints.isNotEmpty() && frostAutoMelt.value < 0.995f,
                        enter = fadeIn(tween(180)),
                        exit = fadeOut(tween(260)),
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 6.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color(0xB80E1418), CircleShape)
                                .border(0.8.dp, Color(0x55FFD898), CircleShape)
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(44.dp)
                                    .height(3.dp)
                                    .clip(CircleShape)
                                    .background(Color(0x40FFFFFF), CircleShape),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(thawProgress)
                                        .height(3.dp)
                                        .background(Color(0xFFFFD898), CircleShape),
                                )
                            }
                            Text(
                                text = "$thawPct%",
                                color = Color(0xFFFFF2D8),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                style = TextStyle(fontFeatureSettings = "tnum"),
                            )
                        }
                    }
                }
                AnimatedVisibility(
                    visible = !admire,
                    enter = fadeIn(tween(520, easing = FastOutSlowInEasing)),
                    exit = fadeOut(tween(380, easing = FastOutSlowInEasing)),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(bodyScrimBrush)
                            .padding(start = 18.dp, end = 18.dp, top = 40.dp, bottom = 14.dp),
                    ) {
                        WinterFrontBody(
                            palette = palette,
                            isEInk = false,
                            isAct1 = isAct1,
                            year = year,
                            today = today,
                            stats = stats,
                            draw = draw,
                            omikujiRevealed = omikujiRevealed,
                            omikujiScratchMask = omikujiScratchMask,
                            onOmikujiScratchMaskChange = onOmikujiScratchMaskChange,
                            onOmikujiReveal = onOmikujiReveal,
                            onSavePostcard = onSavePostcard,
                            onTryWinterTheme = onTryWinterTheme,
                            onEnableCozyEvening = onEnableCozyEvening,
                            showTryWinterTheme = showTryWinterTheme,
                            cozyThemeAlreadyOn = cozyThemeAlreadyOn,
                            frostThawed = frostAutoMelt.value >= 0.995f || frostAutoThawing,
                            motionEnabled = liveMotion,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            if (admire) {
                // Tap anywhere (except the top-bar chips and the hanko) to bring the text back.
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onToggleAdmire,
                        ),
                )
            }

            if (!isEInk && !admire) {
                // Soft top dim behind the action pills instead of a heavy full outline border.
                val topDimBrush = remember(palette.isLight) {
                    Brush.verticalGradient(
                        listOf(
                            Color.Black.copy(alpha = if (palette.isLight) 0.28f else 0.56f),
                            Color.Black.copy(alpha = if (palette.isLight) 0.10f else 0.22f),
                            Color.Transparent,
                        ),
                    )
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .height(82.dp)
                        .background(topDimBrush),
                )
            }

            WinterTopBar(
                palette = palette,
                isEInk = false,
                isAct1 = isAct1,
                admire = admire,
                onToggleAdmire = onToggleAdmire,
                onFlip = onFlip,
                onDismiss = onDismiss,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 8.dp, start = 10.dp, end = 10.dp),
            )
            WinterHankoButton(
                edition = palette.edition,
                isAct1 = isAct1,
                palette = palette,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 72.dp, end = 14.dp),
            )
        }

        if (admire) {
            val isRussian = isWinterRussianLocale()
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = palette.editionName,
                    color = Color(0xFFFFF7E8),
                    fontFamily = FontFamily.Serif,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                    style = TextStyle(
                        shadow = Shadow(
                            color = Color.Black.copy(alpha = 0.6f),
                            offset = Offset(0f, 2f),
                            blurRadius = 14f,
                        ),
                    ),
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = stringResource(AYMR.strings.winter_m_dialog_002, palette.admireSubtitle),
                    color = Color(0xFFFFF2DE).copy(alpha = 0.88f),
                    fontSize = 11.sp,
                    lineHeight = 15.sp,
                    textAlign = TextAlign.Center,
                    style = TextStyle(
                        shadow = Shadow(
                            color = Color.Black.copy(alpha = 0.55f),
                            offset = Offset(0f, 1f),
                            blurRadius = 10f,
                        ),
                    ),
                )
            }
        }
    }
}

@Composable
private fun WinterFrontBody(
    palette: WinterNengajoPalette,
    isEInk: Boolean,
    isAct1: Boolean,
    year: Int,
    today: LocalDate,
    stats: WinterReaderStats,
    draw: NengajoDrawResult?,
    omikujiRevealed: Boolean,
    omikujiScratchMask: String = "",
    onOmikujiScratchMaskChange: (String) -> Unit = {},
    onOmikujiReveal: () -> Unit,
    onSavePostcard: () -> Unit,
    onTryWinterTheme: () -> Unit,
    onEnableCozyEvening: () -> Unit,
    showTryWinterTheme: Boolean,
    cozyThemeAlreadyOn: Boolean,
    frostThawed: Boolean = false,
    motionEnabled: Boolean,
    modifier: Modifier = Modifier,
) {
    val isRussian = isWinterRussianLocale()
    val days = remember(today, year) { winterDaysUntilNewYear(today, year) }
    val kicker = if (isAct1) {
        if (days > 0) {
            pluralStringResource(AYMR.plurals.winter_days_until_new_year, days, days)
        } else {
            // Forced Act I previews outside December have no countdown; keep the copy warm.
            stringResource(AYMR.strings.winter_m_dialog_003)
        }
    } else {
        winterYearKicker(year, isRussian = isRussian)
    }
    val title = if (isAct1) {
        stringResource(AYMR.strings.winter_m_dialog_003)
    } else {
        winterYearTitle(stats, isRussian = isRussian)
    }
    val subtitle = if (isAct1) {
        stringResource(AYMR.strings.winter_m_dialog_004)
    } else {
        winterYearSubtitle(stats, isRussian = isRussian)
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        WinterTitleBlock(
            kicker = kicker,
            title = title,
            subtitle = subtitle,
            palette = palette,
            isEInk = isEInk,
        )

        if (isAct1) {
            WinterActOneCard(
                stats = stats,
                year = year,
                today = today,
                palette = palette,
                isEInk = isEInk,
            )
            val washiUnlocked = isWashiDateUnlocked(today, LocalWinterSeasonState.current.debugActOverride)
            Text(
                text = stringResource(
                    if (washiUnlocked) {
                        AYMR.strings.winter_act1_cozy_desc_washi
                    } else {
                        AYMR.strings.winter_act1_cozy_desc_no_washi
                    },
                ),
                color = palette.muted,
                fontSize = 12.sp,
                lineHeight = 17.sp,
            )
            if (cozyThemeAlreadyOn) {
                // Dignified borderless tonal status strip (no hollow 1.dp outline box).
                val statusShape = RoundedCornerShape(12.dp)
                val statusBg = when {
                    isEInk -> palette.surfaceRaised
                    palette.isLight -> palette.title.copy(alpha = 0.06f)
                    else -> Color(0xFFFFF8EC).copy(alpha = 0.07f)
                }
                val dotColor = if (isEInk) palette.title else Color(0xFFD97643)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 44.dp)
                        .clip(statusShape)
                        .background(statusBg, statusShape)
                        .padding(horizontal = 16.dp, vertical = 11.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .background(dotColor, CircleShape),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(AYMR.strings.winter_m_dialog_005),
                        color = if (isEInk || palette.isLight) palette.title else Color(0xFFF6EFE2),
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            } else {
                WinterPrimaryButton(
                    text = stringResource(AYMR.strings.winter_m_dialog_006),
                    palette = palette,
                    onClick = onEnableCozyEvening,
                )
            }
        } else {
            // Newcomer First Read already lives interactively on the back face; omit duplicate box on front.
            if (stats.chaptersAndEpisodes > 0) {
                WinterStatsRibbon(stats = stats, palette = palette)
            }

            if (draw != null) {
                WinterOmikujiScratch(
                    rarity = draw.rarity,
                    fortune = omikujiFortune(draw.rarity, draw.fortuneIndex, year, isRussian = isRussian),
                    year = year,
                    palette = palette,
                    revealed = omikujiRevealed,
                    onReveal = onOmikujiReveal,
                    motionEnabled = motionEnabled,
                    scratchMask = omikujiScratchMask,
                    onScratchMaskChange = onOmikujiScratchMaskChange,
                )
            }

            if (showTryWinterTheme) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    WinterPrimaryButton(
                        text = stringResource(AYMR.strings.winter_m_dialog_007),
                        palette = palette,
                        onClick = onSavePostcard,
                        modifier = Modifier.weight(1.05f),
                    )
                    WinterSecondaryButton(
                        text = stringResource(AYMR.strings.winter_hearth_title),
                        palette = palette,
                        onClick = onTryWinterTheme,
                        modifier = Modifier.weight(1f),
                    )
                }
            } else {
                WinterPrimaryButton(
                    text = stringResource(AYMR.strings.winter_nengajo_save_postcard),
                    palette = palette,
                    onClick = onSavePostcard,
                )
            }
        }

        val editionName = palette.editionName
        WinterColophon(
            left = stringResource(AYMR.strings.winter_m_dialog_008, editionName),
            right = if (isAct1 && frostThawed) {
                stringResource(AYMR.strings.winter_frost_peek_thawed)
            } else if (isEInk) {
                stringResource(AYMR.strings.winter_m_dialog_009)
            } else if (isAct1) {
                stringResource(AYMR.strings.winter_frost_peek_hint)
            } else {
                stringResource(AYMR.strings.winter_m_dialog_010)
            },
            showTouchHint = !isEInk && !(isAct1 && frostThawed),
            showCheckIcon = isAct1 && frostThawed,
            palette = palette,
        )
    }
}

@Composable
private fun WinterTopBar(
    palette: WinterNengajoPalette,
    isEInk: Boolean,
    isAct1: Boolean,
    admire: Boolean,
    onToggleAdmire: () -> Unit,
    onFlip: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isRussian = isWinterRussianLocale()
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        if (!isEInk) {
            WinterIconAction(
                icon = if (admire) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                contentDescription = if (admire) {
                    stringResource(AYMR.strings.winter_m_dialog_011)
                } else {
                    stringResource(AYMR.strings.winter_m_dialog_012)
                },
                tint = if (admire) palette.accent else palette.title,
                isEInk = false,
                onClick = onToggleAdmire,
            )
            if (!isAct1) {
                WinterIconAction(
                    icon = Icons.Outlined.Refresh,
                    contentDescription = stringResource(AYMR.strings.winter_m_dialog_013),
                    tint = palette.title,
                    isEInk = false,
                    onClick = onFlip,
                )
            }
        } else if (!isAct1) {
            WinterIconAction(
                icon = Icons.Outlined.Refresh,
                contentDescription = stringResource(AYMR.strings.winter_m_dialog_013),
                tint = palette.title,
                isEInk = true,
                onClick = onFlip,
            )
        }
        Spacer(Modifier.weight(1f))
        WinterIconAction(
            icon = Icons.Outlined.Close,
            contentDescription = stringResource(AYMR.strings.winter_m_sheets_010),
            tint = palette.title,
            isEInk = isEInk,
            onClick = onDismiss,
        )
    }
}

/**
 * Tadami official volumetric optical surface recipe (mirrors `spatialOpticalSurface` in
 * `ReelsCinemaTokens.kt` / `tadami-spatial-ui-craft`):
 * - Top-down depth gradient (`lerp(base, highlight, 0.16f)` -> `base` -> `lerp(base, Black, 0.14f)`)
 * - Vertical specular rim border strongest at the top edge (`rimTopAlpha` -> `0.30x` -> `rimBottomAlpha`)
 * - Strict solid high-contrast E-Ink fallback with `1.5.dp` border and zero glow/blur.
 */
private fun Modifier.winterSpatialRimSurface(
    shape: Shape,
    baseColor: Color,
    isEInk: Boolean,
    eInkBorderColor: Color,
    topHighlightColor: Color = Color.White,
    rimTopAlpha: Float = 0.34f,
    rimBottomAlpha: Float = 0.04f,
): Modifier {
    if (isEInk) {
        return this
            .clip(shape)
            .background(baseColor, shape)
            .border(1.5.dp, eInkBorderColor, shape)
    }
    val topShade = lerp(baseColor, topHighlightColor, 0.18f)
    val bottomShade = lerp(baseColor, Color.Black, 0.16f)
    val rimBrush = Brush.verticalGradient(
        colorStops = arrayOf(
            0.0f to topHighlightColor.copy(alpha = rimTopAlpha),
            0.35f to topHighlightColor.copy(alpha = rimTopAlpha * 0.30f),
            1.0f to topHighlightColor.copy(alpha = rimBottomAlpha),
        ),
    )
    return this
        .clip(shape)
        .background(
            brush = Brush.verticalGradient(listOf(topShade, baseColor, bottomShade)),
            shape = shape,
        )
        .border(width = 1.dp, brush = rimBrush, shape = shape)
}

@Composable
private fun WinterIconAction(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    isEInk: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalAppHaptics.current
    Box(
        modifier = modifier
            .size(48.dp)
            .clip(CircleShape)
            .then(
                if (isEInk) {
                    Modifier
                } else {
                    // Subtle soft radial halo behind the bare icon for legibility over bright moons/snow (no pill/border).
                    Modifier.drawWithCache {
                        val radius = size.minDimension * 0.42f
                        val haloCenter = Offset(size.width / 2f, size.height / 2f)
                        val haloBrush = Brush.radialGradient(
                            colors = listOf(Color.Black.copy(alpha = 0.28f), Color.Transparent),
                            center = haloCenter,
                            radius = radius,
                        )
                        onDrawBehind {
                            drawCircle(brush = haloBrush, radius = radius)
                        }
                    }
                },
            )
            .clickable(role = Role.Button) {
                haptics.tap()
                onClick()
            }
            .semantics {
                role = Role.Button
                this.contentDescription = contentDescription
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(22.dp),
        )
    }
}

@Composable
private fun WinterHankoButton(
    edition: NengajoEdition,
    isAct1: Boolean,
    palette: WinterNengajoPalette,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val haptics = LocalAppHaptics.current
    val isRussian = isWinterRussianLocale()
    val scale = remember { Animatable(1f) }
    val top = if (isAct1) "冬" else edition.hankoTop
    val bottom = if (isAct1) "夜" else edition.hankoBottom
    val hankoCd = stringResource(AYMR.strings.winter_m_dialog_014, palette.editionName)
    Box(
        modifier = modifier
            .size(width = 48.dp, height = 58.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(role = Role.Button) {
                haptics.tap()
                scope.launch {
                    scale.animateTo(1.16f, tween(120))
                    scale.animateTo(1f, tween(220))
                }
            }
            .semantics {
                role = Role.Button
                contentDescription = hankoCd
            },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .graphicsLayer {
                    scaleX = scale.value
                    scaleY = scale.value
                    rotationZ = -4f
                }
                .clip(RoundedCornerShape(5.dp))
                .background(palette.hankoBg)
                .border(1.5.dp, palette.hankoBorder, RoundedCornerShape(5.dp))
                .padding(horizontal = 6.dp, vertical = 5.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = top,
                color = palette.hankoText,
                fontFamily = FontFamily.Serif,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                lineHeight = 13.sp,
            )
            Text(
                text = bottom,
                color = palette.hankoText,
                fontFamily = FontFamily.Serif,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                lineHeight = 13.sp,
            )
        }
    }
}

@Composable
private fun WinterTitleBlock(
    kicker: String,
    title: String,
    subtitle: String,
    palette: WinterNengajoPalette,
    isEInk: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = kicker,
                color = palette.accent,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.3.sp,
            )
            if (!isEInk) {
                WinterWaveOrnament(
                    color = palette.accent.copy(alpha = 0.72f),
                    modifier = Modifier.size(width = 30.dp, height = 12.dp),
                )
            }
        }
        Text(
            text = title,
            color = palette.title,
            fontFamily = if (isEInk) FontFamily.Default else FontFamily.Serif,
            fontSize = 25.sp,
            fontWeight = FontWeight.Bold,
            lineHeight = 28.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (subtitle.isNotBlank()) {
            Text(
                text = subtitle,
                color = palette.muted,
                fontSize = 12.5.sp,
                lineHeight = 16.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun WinterWaveOrnament(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Spacer(
        modifier = modifier.drawWithCache {
            val w = size.width
            val h = size.height
            val stroke = Stroke(width = 1.dp.toPx(), cap = StrokeCap.Round)
            val arcPath = Path().apply {
                for (i in 0..2) {
                    val r = (h * 0.48f) + i * h * 0.28f
                    val left = w * 0.32f - r
                    val top = h * 0.95f - r
                    arcTo(Rect(left, top, left + r * 2f, top + r * 2f), 205f, 130f, forceMoveTo = true)
                }
                for (i in 0..1) {
                    val r = (h * 0.42f) + i * h * 0.28f
                    val left = w * 0.72f - r
                    val top = h * 1.0f - r
                    arcTo(Rect(left, top, left + r * 2f, top + r * 2f), 215f, 115f, forceMoveTo = true)
                }
            }
            onDrawBehind {
                drawPath(path = arcPath, color = color, style = stroke)
            }
        },
    )
}

@Composable
private fun WinterCrestOrnament(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val r = size.minDimension * 0.26f
        for (i in 0 until 4) {
            rotate(degrees = i * 90f, pivot = Offset(cx, cy)) {
                drawCircle(
                    color = color.copy(alpha = 0.85f),
                    radius = r,
                    center = Offset(cx, cy - r * 1.05f),
                )
            }
        }
        drawCircle(color = color, radius = r * 0.55f, center = Offset(cx, cy))
    }
}

@Composable
private fun WinterPrimaryButton(
    text: String,
    palette: WinterNengajoPalette,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val haptics = LocalAppHaptics.current
    val shape = CircleShape
    val baseColor = when {
        palette.isEInk -> palette.ctaSolid
        palette.isLight -> palette.ctaSolid
        else -> lerp(palette.surfaceRaised, palette.accent, 0.24f)
    }
    val topHighlight = when {
        palette.isEInk -> palette.ctaSolid
        palette.isLight -> Color.White
        else -> lerp(Color.White, palette.accent, 0.45f)
    }
    val fgColor = when {
        palette.isEInk -> palette.ctaInk
        palette.isLight -> palette.ctaInk
        else -> palette.title
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .winterSpatialRimSurface(
                shape = shape,
                baseColor = baseColor,
                isEInk = palette.isEInk,
                eInkBorderColor = palette.ctaSolid,
                topHighlightColor = topHighlight,
                rimTopAlpha = if (palette.isLight) 0.45f else 0.42f,
                rimBottomAlpha = 0.06f,
            )
            .clickable(enabled = enabled, role = Role.Button) {
                haptics.tap()
                onClick()
            }
            .semantics { role = Role.Button }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = if (enabled) fgColor else fgColor.copy(alpha = 0.45f),
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun WinterSecondaryButton(
    text: String,
    palette: WinterNengajoPalette,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val haptics = LocalAppHaptics.current
    val shape = CircleShape
    TextButton(
        onClick = {
            haptics.tap()
            onClick()
        },
        enabled = enabled,
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(shape)
            .background(palette.surfaceRaised, shape)
            .border(1.dp, palette.divider, shape),
        shape = shape,
        colors = androidx.compose.material3.ButtonDefaults.textButtonColors(
            contentColor = palette.title,
            disabledContentColor = palette.title.copy(alpha = 0.45f),
        ),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
    ) {
        Text(
            text = text,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun WinterStatsRibbon(
    stats: WinterReaderStats,
    palette: WinterNengajoPalette,
) {
    val labels = winterStatLabels(stats)
    val titlesDescription = pluralStringResource(
        AYMR.plurals.winter_stat_titles,
        stats.titlesCount,
        stats.titlesCount,
    )
    val chaptersDescription = pluralStringResource(
        AYMR.plurals.winter_stat_chapters_episodes,
        stats.chaptersAndEpisodes,
        stats.chaptersAndEpisodes,
    )
    val streakDescription = pluralStringResource(
        AYMR.plurals.winter_stat_streak_days,
        stats.longestStreak,
        stats.longestStreak,
    )
    // Open 3-metric strip directly on the artwork scrim with subtle dot separators.
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 2.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        WinterStatColumn(
            value = stats.titlesCount.toString(),
            label = labels.titles,
            description = titlesDescription,
            palette = palette,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = "•",
            color = palette.muted.copy(alpha = 0.5f),
            fontSize = 12.sp,
            modifier = Modifier.padding(horizontal = 2.dp),
        )
        WinterStatColumn(
            value = stats.chaptersAndEpisodes.toString(),
            label = labels.chapters,
            description = chaptersDescription,
            palette = palette,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = "•",
            color = palette.muted.copy(alpha = 0.5f),
            fontSize = 12.sp,
            modifier = Modifier.padding(horizontal = 2.dp),
        )
        WinterStatColumn(
            value = stats.longestStreak.toString(),
            label = labels.streak,
            description = streakDescription,
            palette = palette,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun WinterStatColumn(
    value: String,
    label: String,
    description: String,
    palette: WinterNengajoPalette,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.semantics(mergeDescendants = true) {
            contentDescription = description
        },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = value,
            color = palette.accent,
            fontSize = 23.sp,
            fontWeight = FontWeight.Bold,
            lineHeight = 26.sp,
        )
        Text(
            text = label,
            color = palette.title.copy(alpha = 0.85f),
            fontSize = 11.sp,
            lineHeight = 14.sp,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun WinterActOneCard(
    stats: WinterReaderStats,
    year: Int,
    today: LocalDate,
    palette: WinterNengajoPalette,
    isEInk: Boolean,
) {
    val isRussian = isWinterRussianLocale()
    val daysRemaining = remember(today, year) { winterDaysUntilNewYear(today, year) }
    val countdownProgress = remember(today, year) { winterNewYearCountdownProgress(today, year) }
    val progressShape = CircleShape
    Column(modifier = Modifier.fillMaxWidth()) {
        WinterOrnamentalDivider(palette = palette, isEInk = isEInk)
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
        ) {
            Box(
                modifier = Modifier
                    .width(2.dp)
                    .fillMaxHeight()
                    .background(if (isEInk) palette.title else palette.accent, CircleShape),
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(AYMR.strings.winter_m_dialog_015),
                    color = palette.muted,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = stats.topTitle.takeIf { it.isNotBlank() }
                        ?: stringResource(AYMR.strings.winter_m_dialog_016),
                    color = palette.title,
                    fontFamily = if (isEInk) FontFamily.Default else FontFamily.Serif,
                    fontSize = 16.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    lineHeight = 20.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(AYMR.strings.winter_m_dialog_017),
                        color = palette.muted,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(
                        text = if (daysRemaining > 0) {
                            pluralStringResource(AYMR.plurals.winter_days_until_new_year, daysRemaining, daysRemaining)
                        } else {
                            stringResource(AYMR.strings.winter_m_dialog_018)
                        },
                        color = if (isEInk) palette.title else palette.accent,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                    )
                }
                Spacer(Modifier.height(4.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp)
                        .clip(progressShape)
                        .background(
                            if (isEInk) palette.surface else palette.title.copy(alpha = 0.10f),
                            progressShape,
                        ),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(countdownProgress)
                            .height(2.dp)
                            .background(if (isEInk) palette.title else palette.accent, progressShape),
                    )
                }
            }
        }
    }
}

/**
 * Renders the real fractal frost windowpane overlay over the Act I hero artwork.
 * Each finger drag point erases a soft circular hole (DstOut) so the sharp Teahouse
 * and hidden teaser quote emerge physically word-by-word.
 */
@Composable
private fun WinterAct1FrostCanvas(
    editionDrawableRes: Int,
    wipePoints: List<Offset>,
    autoMeltFraction: Float,
    modifier: Modifier = Modifier,
) {
    val frostBitmap = ImageBitmap.imageResource(R.drawable.winter_frost_window_overlay)
    val artBitmap = ImageBitmap.imageResource(editionDrawableRes)
    val icyFilter = remember {
        val sat = ColorMatrix().apply { setToSaturation(0.20f) }
        val lift = ColorMatrix(
            floatArrayOf(
                0.80f, 0f, 0f, 0f, 34f,
                0f, 0.86f, 0f, 0f, 44f,
                0f, 0f, 0.94f, 0f, 56f,
                0f, 0f, 0f, 1f, 0f,
            ),
        )
        sat.timesAssign(lift)
        ColorFilter.colorMatrix(sat)
    }
    val eraseRadiusPx = with(androidx.compose.ui.platform.LocalDensity.current) { 44.dp.toPx() }
    Canvas(
        modifier = modifier.graphicsLayer {
            compositingStrategy = CompositingStrategy.Offscreen
            alpha = (1f - autoMeltFraction).coerceIn(0f, 1f)
        },
    ) {
        val frostH = size.height * 0.64f
        val dstW = size.width.toInt().coerceAtLeast(1)
        val dstH = size.height.toInt().coerceAtLeast(1)
        val frostDstH = frostH.toInt().coerceAtLeast(1)
        // Compute exact ContentScale.Crop + Alignment.TopCenter source crop so the frost matches the hero art 1:1.
        val srcRatio = artBitmap.width.toFloat() / artBitmap.height.toFloat().coerceAtLeast(1f)
        val dstRatio = size.width / size.height.coerceAtLeast(1f)
        val srcCropW: Int
        val srcCropH: Int
        val srcCropX: Int
        if (srcRatio > dstRatio) {
            srcCropH = artBitmap.height
            srcCropW = (artBitmap.height * dstRatio).toInt().coerceIn(1, artBitmap.width)
            srcCropX = ((artBitmap.width - srcCropW) / 2).coerceAtLeast(0)
        } else {
            srcCropW = artBitmap.width
            srcCropH = (artBitmap.width / dstRatio).toInt().coerceIn(1, artBitmap.height)
            srcCropX = 0
        }
        // 1) 100% OPAQUE icy-desaturated copy of the artwork conceals the teaser quote completely (0% bleed-through).
        drawImage(
            image = artBitmap,
            srcOffset = androidx.compose.ui.unit.IntOffset(srcCropX, 0),
            srcSize = IntSize(srcCropW, srcCropH),
            dstOffset = androidx.compose.ui.unit.IntOffset.Zero,
            dstSize = IntSize(dstW, dstH),
            alpha = 1f,
            colorFilter = icyFilter,
        )
        // 2) Cold milky ice haze over the frosted glass pane.
        drawRect(
            brush = Brush.verticalGradient(
                0.00f to Color(0xBCD4E6F6),
                0.50f to Color(0x9CB8D4EC),
                1.00f to Color(0x66A8C4DC),
                startY = 0f,
                endY = frostH,
            ),
            topLeft = Offset.Zero,
            size = Size(size.width, frostH),
        )
        // 3) User's real fractal fern frost texture stretched organically across the windowpane.
        drawImage(
            image = frostBitmap,
            srcOffset = androidx.compose.ui.unit.IntOffset.Zero,
            srcSize = IntSize(frostBitmap.width, frostBitmap.height),
            dstOffset = androidx.compose.ui.unit.IntOffset.Zero,
            dstSize = IntSize(dstW, frostDstH),
            alpha = 0.96f,
        )
        // 4) Feather ONLY the lower seam below the teaser quote (0..54% stays 100% opaque).
        drawRect(
            brush = Brush.verticalGradient(
                0.00f to Color.Black,
                0.54f to Color.Black,
                0.64f to Color.Transparent,
                1.00f to Color.Transparent,
                startY = 0f,
                endY = size.height,
            ),
            size = size,
            blendMode = BlendMode.DstIn,
        )
        // 5) Physical erase holes carved straight through opaque frost at the user's drag path.
        for (pt in wipePoints) {
            drawCircle(
                brush = Brush.radialGradient(
                    0.00f to Color.Black,
                    0.56f to Color.Black,
                    1.00f to Color.Transparent,
                    center = pt,
                    radius = eraseRadiusPx,
                ),
                radius = eraseRadiusPx,
                center = pt,
                blendMode = BlendMode.DstOut,
            )
        }
        // 6) Soft warm golden breath rim on the wet edge of the newest wipe points (no heavy droplets).
        val tailStart = (wipePoints.size - 16).coerceAtLeast(0)
        for (i in tailStart until wipePoints.size) {
            val pt = wipePoints[i]
            val ageFraction = (i - tailStart + 1).toFloat() / (wipePoints.size - tailStart).coerceAtLeast(1)
            drawCircle(
                brush = Brush.radialGradient(
                    0.62f to Color.Transparent,
                    0.82f to Color(0xFFFFD68A).copy(alpha = 0.26f * ageFraction),
                    1.00f to Color.Transparent,
                    center = pt,
                    radius = eraseRadiusPx * 1.18f,
                ),
                radius = eraseRadiusPx * 1.18f,
                center = pt,
                blendMode = BlendMode.SrcAtop,
            )
        }
    }
}

@Composable
private fun WinterColophon(
    left: String,
    right: String,
    palette: WinterNengajoPalette,
    modifier: Modifier = Modifier,
    showTouchHint: Boolean = false,
    showCheckIcon: Boolean = false,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = left,
            color = palette.muted,
            fontSize = 10.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (showTouchHint) {
                Icon(
                    imageVector = Icons.Outlined.TouchApp,
                    contentDescription = null,
                    tint = palette.muted.copy(alpha = 0.85f),
                    modifier = Modifier.size(13.dp),
                )
            } else if (showCheckIcon) {
                Icon(
                    imageVector = Icons.Outlined.Check,
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(13.dp),
                )
            }
            Text(
                text = right,
                color = palette.muted,
                fontSize = 10.5.sp,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun WinterAdmireAura(
    palette: WinterNengajoPalette,
    animate: Boolean,
    modifier: Modifier = Modifier,
) {
    var time by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(animate) {
        if (!animate) {
            time = 0f
            return@LaunchedEffect
        }
        val start = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            time = (now - start) / 1_000_000_000f
        }
    }
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val t = time
        val aura = palette.edition.aura
        val accent = palette.auraAccent
        when (aura) {
            WinterNengajoAura.KINTSUGI -> {
                val sweepX = ((t * 0.42f) % 1.6f - 0.3f) * w
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(Color.Transparent, accent.copy(alpha = 0.26f), Color.Transparent),
                        start = Offset(sweepX - 70.dp.toPx(), 0f),
                        end = Offset(sweepX + 70.dp.toPx(), h * 0.9f),
                    ),
                    blendMode = BlendMode.Screen,
                )
            }
            WinterNengajoAura.AURORA -> {
                val wave = sin(t * 1.4f) * 28.dp.toPx()
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0x3D8AF6EE),
                            Color(0x1F9486F8),
                            Color.Transparent,
                        ),
                        center = Offset(w * 0.55f + wave, h * 0.24f),
                        radius = w * 0.72f,
                    ),
                    blendMode = BlendMode.Screen,
                )
            }
            WinterNengajoAura.LANTERNS, WinterNengajoAura.TEAHOUSE -> {
                val pulse = 0.14f + 0.08f * sin(t * 2.2f)
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            accent.copy(alpha = pulse.coerceAtLeast(0.02f)),
                            accent.copy(alpha = 0.04f),
                            Color.Transparent,
                        ),
                        center = Offset(w * 0.5f, h * 0.42f),
                        radius = w * 0.68f,
                    ),
                    blendMode = BlendMode.Screen,
                )
            }
            WinterNengajoAura.FROST_MIST, WinterNengajoAura.SUNRISE -> {
                val pulse = 0.14f + 0.06f * sin(t * 1.8f)
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            accent.copy(alpha = pulse.coerceAtLeast(0.02f)),
                            accent.copy(alpha = 0.03f),
                            Color.Transparent,
                        ),
                        center = Offset(w * 0.5f, h * 0.30f),
                        radius = w * 0.65f,
                    ),
                    blendMode = BlendMode.Screen,
                )
            }
        }
        for (index in 0 until 16) {
            val px = positiveMod(index * 53.7f + sin(t * 0.7f + index) * 18f, w)
            val fall = positiveMod(t * (14f + (index % 4) * 5f) + index * 37f, h + 20f)
            val py = positiveMod(h - fall, h)
            val alpha = 0.25f + 0.45f * abs(sin(t * 1.8f + index * 1.3f))
            drawCircle(
                color = if (palette.isLight) palette.accent else accent,
                radius = 1.3.dp.toPx() + (index % 3) * 0.55.dp.toPx(),
                center = Offset(px, py),
                alpha = alpha,
            )
        }
    }
}

private fun positiveMod(value: Float, modulus: Float): Float {
    if (modulus <= 0f) return 0f
    val remainder = value % modulus
    return if (remainder < 0f) remainder + modulus else remainder
}

private data class WinterBackEditionMeta(
    val serial: String,
    val serialCode: String,
    val sealLine: String,
    val glowTag: String,
    val rhythmPrefix: String,
    val wish: String,
    val letterNote: String,
)

private fun winterBackEditionMeta(
    edition: NengajoEdition,
    year: Int,
    isRussian: Boolean = isWinterRussianDefaultLocale(),
): WinterBackEditionMeta = when (edition) {
    NengajoEdition.KINTSUGI -> WinterBackEditionMeta(
        serial = "№ 001 / $year",
        serialCode = "001",
        sealLine = "KINTSUGI EDITION",
        glowTag = resolveWinterMoko(AYMR.strings.winter_m_dialog_019),
        rhythmPrefix = "Night Owl",
        wish = resolveWinterMoko(AYMR.strings.winter_m_dialog_020),
        letterNote = resolveWinterMoko(AYMR.strings.winter_m_dialog_021),
    )
    NengajoEdition.HOKKAIDO -> WinterBackEditionMeta(
        serial = "№ 002 / $year",
        serialCode = "002",
        sealLine = "HOKKAIDO STATION",
        glowTag = resolveWinterMoko(AYMR.strings.winter_m_dialog_022),
        rhythmPrefix = "Late Express",
        wish = resolveWinterMoko(AYMR.strings.winter_m_dialog_023),
        letterNote = resolveWinterMoko(AYMR.strings.winter_m_dialog_024, (year).toString()),
    )
    NengajoEdition.FUSHIMI -> WinterBackEditionMeta(
        serial = "№ 003 / $year",
        serialCode = "003",
        sealLine = "FUSHIMI SHRINE",
        glowTag = resolveWinterMoko(AYMR.strings.winter_m_dialog_025),
        rhythmPrefix = "Evening Light",
        wish = resolveWinterMoko(AYMR.strings.winter_m_dialog_026),
        letterNote = resolveWinterMoko(AYMR.strings.winter_m_dialog_027, (year).toString()),
    )
    NengajoEdition.CRANES -> WinterBackEditionMeta(
        serial = "№ 004 / $year",
        serialCode = "004",
        sealLine = "WINTER HEARTH POST",
        glowTag = resolveWinterMoko(AYMR.strings.winter_m_dialog_028),
        rhythmPrefix = "Dawn Reader",
        wish = resolveWinterMoko(AYMR.strings.winter_m_dialog_029),
        letterNote = resolveWinterMoko(AYMR.strings.winter_m_dialog_030, (year).toString()),
    )
    NengajoEdition.TEAHOUSE -> WinterBackEditionMeta(
        serial = "№ 005 / $year",
        serialCode = "005",
        sealLine = "TEAHOUSE GARDEN",
        glowTag = resolveWinterMoko(AYMR.strings.winter_m_dialog_031),
        rhythmPrefix = "Quiet Hour",
        wish = resolveWinterMoko(AYMR.strings.winter_m_dialog_032),
        letterNote = resolveWinterMoko(AYMR.strings.winter_m_dialog_033, (year).toString()),
    )
    NengajoEdition.OBSERVATORY -> WinterBackEditionMeta(
        serial = "№ 006 / $year",
        serialCode = "006",
        sealLine = "MOON OBSERVATORY",
        glowTag = resolveWinterMoko(AYMR.strings.winter_m_dialog_034),
        rhythmPrefix = "Stargazer",
        wish = resolveWinterMoko(AYMR.strings.winter_m_dialog_035),
        letterNote = resolveWinterMoko(AYMR.strings.winter_m_dialog_036, (year).toString()),
    )
    NengajoEdition.ONSEN -> WinterBackEditionMeta(
        serial = "№ 007 / $year",
        serialCode = "007",
        sealLine = "SNOWY ONSEN",
        glowTag = resolveWinterMoko(AYMR.strings.winter_m_dialog_037),
        rhythmPrefix = "Warm Spring",
        wish = resolveWinterMoko(AYMR.strings.winter_m_dialog_038),
        letterNote = resolveWinterMoko(AYMR.strings.winter_m_dialog_039, (year).toString()),
    )
    NengajoEdition.BAMBOO_MOON -> WinterBackEditionMeta(
        serial = "№ 008 / $year",
        serialCode = "008",
        sealLine = "ARASHIYAMA MOON",
        glowTag = resolveWinterMoko(AYMR.strings.winter_m_dialog_040),
        rhythmPrefix = "Silver Grove",
        wish = resolveWinterMoko(AYMR.strings.winter_m_dialog_041),
        letterNote = resolveWinterMoko(AYMR.strings.winter_m_dialog_042, (year).toString()),
    )
    NengajoEdition.DARUMA_CRAFT -> WinterBackEditionMeta(
        serial = "№ 009 / $year",
        serialCode = "009",
        sealLine = "DARUMA ATELIER",
        glowTag = resolveWinterMoko(AYMR.strings.winter_m_dialog_043),
        rhythmPrefix = "Brush & Gold",
        wish = resolveWinterMoko(AYMR.strings.winter_m_dialog_044),
        letterNote = resolveWinterMoko(AYMR.strings.winter_m_dialog_045, (year).toString()),
    )
    NengajoEdition.SHRINE_BELL -> WinterBackEditionMeta(
        serial = "№ 010 / $year",
        serialCode = "010",
        sealLine = "JOYA NO KANE",
        glowTag = resolveWinterMoko(AYMR.strings.winter_m_dialog_046),
        rhythmPrefix = "Marathon Bell",
        wish = resolveWinterMoko(AYMR.strings.winter_m_dialog_047),
        letterNote = resolveWinterMoko(AYMR.strings.winter_m_dialog_048, (year).toString()),
    )
    NengajoEdition.KOTATSU_CAT -> WinterBackEditionMeta(
        serial = "№ 011 / $year",
        serialCode = "011",
        sealLine = "KOTATSU CORNER",
        glowTag = resolveWinterMoko(AYMR.strings.winter_m_dialog_049),
        rhythmPrefix = "Manga Cozy",
        wish = resolveWinterMoko(AYMR.strings.winter_m_dialog_050),
        letterNote = resolveWinterMoko(AYMR.strings.winter_m_dialog_051, (year).toString()),
    )
    NengajoEdition.PAPER_LANTERN -> WinterBackEditionMeta(
        serial = "№ 012 / $year",
        serialCode = "012",
        sealLine = "SKY LANTERNS",
        glowTag = resolveWinterMoko(AYMR.strings.winter_m_dialog_052),
        rhythmPrefix = "Night Viewer",
        wish = resolveWinterMoko(AYMR.strings.winter_m_dialog_053),
        letterNote = resolveWinterMoko(AYMR.strings.winter_m_dialog_054, (year).toString()),
    )
    NengajoEdition.LIBRARY_SNOW -> WinterBackEditionMeta(
        serial = "№ 013 / $year",
        serialCode = "013",
        sealLine = "WINTER LIBRARY",
        glowTag = resolveWinterMoko(AYMR.strings.winter_m_dialog_055),
        rhythmPrefix = "Novel Keeper",
        wish = resolveWinterMoko(AYMR.strings.winter_m_dialog_056),
        letterNote = resolveWinterMoko(AYMR.strings.winter_m_dialog_057, (year).toString()),
    )
    NengajoEdition.FUJI_DAWN -> WinterBackEditionMeta(
        serial = "№ 014 / $year",
        serialCode = "014",
        sealLine = "FUJI HATSUHINODE",
        glowTag = resolveWinterMoko(AYMR.strings.winter_m_dialog_058),
        rhythmPrefix = "First Dawn",
        wish = resolveWinterMoko(AYMR.strings.winter_m_dialog_059),
        letterNote = resolveWinterMoko(AYMR.strings.winter_m_dialog_060),
    )
}

@Composable
private fun WinterNengajoBackFace(
    palette: WinterNengajoPalette,
    isEInk: Boolean,
    stats: WinterReaderStats,
    draw: NengajoDrawResult,
    year: Int,
    ownerName: String?,
    hatsuyomiTitle: String,
    hatsuyomiDate: String,
    onPinHatsuyomi: () -> Unit,
    relicRing: Boolean,
    onRelicRingChange: (Boolean) -> Unit,
    onBack: () -> Unit,
    onGreetFriend: () -> Unit,
    onOpenLetter: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val haptics = LocalAppHaptics.current
    val isRussian = isWinterRussianLocale()
    val shape = remember { RoundedCornerShape(26.dp) }
    val meta = remember(palette.edition, year, isRussian) {
        winterBackEditionMeta(palette.edition, year, isRussian = isRussian)
    }
    val textShadow = remember(isEInk, palette.isLight) {
        if (isEInk || palette.isLight) {
            Shadow.None
        } else {
            Shadow(color = Color.Black.copy(alpha = 0.48f), offset = Offset(0f, 1f), blurRadius = 6f)
        }
    }
    val cleanOwner = ownerName?.trim().orEmpty()
    val isolatedOwner = if (cleanOwner.isNotEmpty()) "\u2068$cleanOwner\u2069" else ""
    val greeting = if (cleanOwner.isBlank()) {
        stringResource(
            AYMR.strings.winter_letter_greeting_default_b,
        )
    } else {
        stringResource(AYMR.strings.winter_letter_greeting_for_b, isolatedOwner)
    }
    val isLongName = cleanOwner.length > 10 || greeting.length > 15
    val isNewcomer = stats.chaptersAndEpisodes <= 0
    val isSingleAnime = !isNewcomer && stats.animePct >= 95 && stats.mangaPct == 0 && stats.novelPct == 0

    val newcomerAtogaki = stringResource(AYMR.strings.winter_m_dialog_061, year.toString())
    val animeLeadStr = stringResource(AYMR.strings.winter_atogaki_anime_lead, stats.chaptersAndEpisodes.toString())
    val animeWithStr = stringResource(AYMR.strings.winter_atogaki_anime_with)
    val hoursStr = stringResource(AYMR.strings.winter_atogaki_hours, stats.totalHours.toString())
    val itemsStr = stringResource(AYMR.strings.winter_atogaki_items, stats.chaptersAndEpisodes.toString())
    val withStr = stringResource(AYMR.strings.winter_atogaki_with)
    val tailStr = stringResource(AYMR.strings.winter_atogaki_tail)
    val atogakiText = remember(
        stats, isRussian, palette.accent, isNewcomer, isSingleAnime, year,
        newcomerAtogaki, animeLeadStr, animeWithStr, hoursStr, itemsStr, withStr, tailStr,
    ) {
        fun cleanTop(raw: String): String =
            raw.trim().removeSurrounding("«", "»").removeSurrounding("“", "”").removeSurrounding("\"", "\"")
        val openQ = if (isRussian) "«" else "“"
        val closeQ = if (isRussian) "»" else "”"
        buildAnnotatedString {
            when {
                isNewcomer -> append(newcomerAtogaki)
                isSingleAnime -> {
                    val top = stats.topTitle.takeIf { it.isNotBlank() }?.let(::cleanTop)?.takeIf { it.isNotBlank() }
                    append(animeLeadStr)
                    if (top != null) {
                        append(animeWithStr)
                        withStyle(SpanStyle(color = palette.accent, fontStyle = FontStyle.Italic)) {
                            append("$openQ\u2068$top\u2069$closeQ")
                        }
                    }
                    append(".")
                }
                else -> {
                    val top = stats.topTitle.takeIf { it.isNotBlank() }?.let(::cleanTop)?.takeIf { it.isNotBlank() }
                    val hours = stats.totalHours.takeIf { it > 0 }
                    append(if (hours != null) hoursStr else itemsStr)
                    if (top != null) {
                        append(withStr)
                        withStyle(SpanStyle(color = palette.accent, fontStyle = FontStyle.Italic)) {
                            append("$openQ\u2068$top\u2069$closeQ")
                        }
                    } else {
                        append(tailStr)
                    }
                    append(".")
                }
            }
        }
    }
    Box(
        modifier = modifier
            .clip(shape)
            .background(palette.surface)
            .border(1.dp, palette.accent.copy(alpha = if (isEInk) 1f else 0.28f), shape),
    ) {
        // Full-bleed Nano Banana handmade washi back-face artwork.
        if (!isEInk) {
            Image(
                painter = painterResource(id = palette.edition.backDrawableRes),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alpha = if (palette.isLight) 0.14f else 1f,
                modifier = Modifier.fillMaxSize(),
            )
            if (!palette.isLight) {
                // Gentle upper/middle veil keeps V3-B typography crisp while bottom crane sky breathes.
                val backVeilBrush = remember {
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.00f to Color.Black.copy(alpha = 0.28f),
                            0.28f to Color.Black.copy(alpha = 0.42f),
                            0.58f to Color.Black.copy(alpha = 0.46f),
                            0.78f to Color.Black.copy(alpha = 0.18f),
                            1.00f to Color.Black.copy(alpha = 0.54f),
                        ),
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(backVeilBrush),
                )
            }
            // Delicate museum passe-partout frame + 4 corner ticks (cached).
            Spacer(
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithCache {
                        val inset = 11.dp.toPx()
                        val r = 21.dp.toPx()
                        val frameTopLeft = Offset(inset, inset)
                        val frameSize = Size(size.width - inset * 2f, size.height - inset * 2f)
                        val frameCorner = CornerRadius(r, r)
                        val frameColor = palette.accent.copy(alpha = 0.16f)
                        val frameStroke = Stroke(width = 0.75.dp.toPx())
                        val cInset = 10.dp.toPx()
                        val tick = 11.dp.toPx()
                        val innerTick = 4.dp.toPx()
                        val cColor = palette.accent.copy(alpha = 0.58f)
                        val sw = 1.4.dp.toPx()
                        val tl1 = Offset(cInset, cInset + tick)
                        val tl2 = Offset(cInset, cInset + innerTick)
                        val tl3 = Offset(cInset + innerTick, cInset)
                        val tl4 = Offset(cInset + tick, cInset)
                        val tr1 = Offset(size.width - cInset - tick, cInset)
                        val tr2 = Offset(size.width - cInset - innerTick, cInset)
                        val tr3 = Offset(size.width - cInset, cInset + innerTick)
                        val tr4 = Offset(size.width - cInset, cInset + tick)
                        val bl1 = Offset(cInset, size.height - cInset - tick)
                        val bl2 = Offset(cInset, size.height - cInset - innerTick)
                        val bl3 = Offset(cInset + innerTick, size.height - cInset)
                        val bl4 = Offset(cInset + tick, size.height - cInset)
                        val br1 = Offset(size.width - cInset - tick, size.height - cInset)
                        val br2 = Offset(size.width - cInset - innerTick, size.height - cInset)
                        val br3 = Offset(size.width - cInset, size.height - cInset - tick)
                        val br4 = Offset(size.width - cInset, size.height - cInset - innerTick)
                        onDrawBehind {
                            drawRoundRect(
                                color = frameColor,
                                topLeft = frameTopLeft,
                                size = frameSize,
                                cornerRadius = frameCorner,
                                style = frameStroke,
                            )
                            drawLine(cColor, tl1, tl2, sw, cap = StrokeCap.Round)
                            drawLine(cColor, tl3, tl4, sw, cap = StrokeCap.Round)
                            drawLine(cColor, tr1, tr2, sw, cap = StrokeCap.Round)
                            drawLine(cColor, tr3, tr4, sw, cap = StrokeCap.Round)
                            drawLine(cColor, bl1, bl2, sw, cap = StrokeCap.Round)
                            drawLine(cColor, bl3, bl4, sw, cap = StrokeCap.Round)
                            drawLine(cColor, br1, br2, sw, cap = StrokeCap.Round)
                            drawLine(cColor, br3, br4, sw, cap = StrokeCap.Round)
                        }
                    },
            )
        }

        val backScrollState = rememberScrollState()
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val compactBack = maxHeight < 600.dp
            val medallionSize = if (compactBack) 86.dp else 104.dp
            val columnModifier = Modifier
                .fillMaxSize()
                .then(if (compactBack) Modifier.verticalScroll(backScrollState) else Modifier)
                .padding(horizontal = 20.dp, vertical = 14.dp)
            Column(
                modifier = columnModifier,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // Top row: bare back arrow + clean clickable perforated mini-postcard (no ПОЧТА pill!).
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                ) {
                    WinterIconAction(
                        icon = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(AYMR.strings.winter_m_dialog_062),
                        tint = palette.title,
                        isEInk = isEInk,
                        onClick = onBack,
                        modifier = Modifier.offset(x = (-10).dp, y = (-4).dp),
                    )
                    Spacer(Modifier.weight(1f))
                    WinterPostalStamp(
                        palette = palette,
                        isEInk = isEInk,
                        isEInkColor = palette.isEInkColor,
                        edition = draw.edition,
                        year = year,
                        wreathActive = relicRing,
                        onClick = {
                            haptics.tap()
                            onOpenLetter()
                        },
                        modifier = Modifier.offset(y = 2.dp),
                    )
                }

                // Centerpiece V3-B medallion: edition-tinted metallic Fire Goat 2027 emblem + single 未 glyph.
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.offset(y = (-18).dp),
                ) {
                    Text(
                        text = "未",
                        color = palette.accent.copy(alpha = 0.90f),
                        style = TextStyle(
                            fontFamily = FontFamily.Serif,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium,
                            shadow = textShadow,
                        ),
                    )
                    Text(
                        text = stringResource(AYMR.strings.winter_m_dialog_063, (year).toString()),
                        color = palette.accent.copy(alpha = 0.90f),
                        style = TextStyle(
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.Medium,
                            letterSpacing = 1.8.sp,
                            shadow = textShadow,
                        ),
                        maxLines = 1,
                    )
                }
                WinterGoat2027Medallion(
                    palette = palette,
                    isEInk = isEInk,
                    modifier = Modifier
                        .offset(y = (-10).dp)
                        .size(medallionSize),
                )

                // Personalized salutation + edition serial (generous air, lighter editorial serif).
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(top = 2.dp),
                ) {
                    Text(
                        text = greeting,
                        color = palette.title,
                        style = TextStyle(
                            fontFamily = if (isEInk) FontFamily.Default else FontFamily.Serif,
                            fontSize = if (isLongName) 19.sp else 23.sp,
                            lineHeight = if (isLongName) 22.sp else 26.sp,
                            fontWeight = FontWeight.Medium,
                            letterSpacing = 0.25.sp,
                            textAlign = TextAlign.Center,
                            shadow = textShadow,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${palette.editionName} · ${meta.serial}",
                        color = palette.muted.copy(alpha = 0.85f),
                        style = TextStyle(
                            fontSize = 9.8.sp,
                            letterSpacing = 0.6.sp,
                            textAlign = TextAlign.Center,
                            shadow = textShadow,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Spacer(Modifier.height(10.dp))

                // Heartfelt adaptive atogaki prose line (clean sans-serif contrast, zero truncation).
                Text(
                    text = atogakiText,
                    color = palette.title.copy(alpha = 0.82f),
                    style = TextStyle(
                        fontFamily = FontFamily.SansSerif,
                        fontSize = 11.8.sp,
                        lineHeight = 17.sp,
                        textAlign = TextAlign.Center,
                        shadow = textShadow,
                    ),
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp),
                )

                // 3-value airy horizontal ledger (honest newcomer vs reader states).
                val trio = if (isNewcomer) {
                    listOf(
                        (stringResource(AYMR.strings.winter_m_dialog_064)) to
                            (stringResource(AYMR.strings.winter_m_dialog_065)),
                        year.toString() to (stringResource(AYMR.strings.winter_m_dialog_066)),
                        (stringResource(AYMR.strings.winter_m_dialog_067)) to
                            (stringResource(AYMR.strings.winter_m_dialog_068)),
                    )
                } else {
                    val firstMetric = if (stats.totalHours > 0) {
                        (stringResource(AYMR.strings.winter_m_dialog_069, (stats.totalHours).toString())) to
                            (stringResource(AYMR.strings.winter_m_dialog_070))
                    } else {
                        stats.titlesCount.toString() to (stringResource(AYMR.strings.winter_m_dialog_071))
                    }
                    listOf(
                        firstMetric,
                        stats.chaptersAndEpisodes.toString() to stringResource(
                            if (isSingleAnime) AYMR.strings.winter_unit_episodes else AYMR.strings.winter_unit_ch_ep,
                        ),
                        (stringResource(AYMR.strings.winter_m_dialog_072, (stats.activeDays).toString())) to
                            (stringResource(AYMR.strings.winter_m_dialog_073)),
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 14.dp, bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    trio.forEachIndexed { idx, (value, label) ->
                        if (idx > 0) {
                            Box(
                                modifier = Modifier
                                    .width(0.6.dp)
                                    .height(22.dp)
                                    .background(
                                        if (isEInk) palette.divider else palette.accent.copy(alpha = 0.22f),
                                    ),
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = value,
                                color = if (isEInk) palette.title else palette.accent,
                                style = TextStyle(
                                    fontFamily = if (isEInk) FontFamily.Default else FontFamily.Serif,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Medium,
                                    shadow = textShadow,
                                ),
                                maxLines = 1,
                            )
                            Text(
                                text = label,
                                color = palette.muted.copy(alpha = 0.85f),
                                fontSize = 8.8.sp,
                                letterSpacing = 0.4.sp,
                                maxLines = 1,
                            )
                        }
                    }
                }

                // Quiet poetic wish quote (ample breathing room above the divider).
                Text(
                    text = meta.wish,
                    color = palette.muted.copy(alpha = 0.94f),
                    style = TextStyle(
                        fontFamily = if (isEInk) FontFamily.Default else FontFamily.Serif,
                        fontStyle = FontStyle.Italic,
                        fontSize = 12.sp,
                        lineHeight = 16.5.sp,
                        textAlign = TextAlign.Center,
                        shadow = textShadow,
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 2.dp, bottom = 14.dp),
                )

                WinterOrnamentalDivider(palette = palette, isEInk = isEInk)

                // Shiori silk-ribbon First Read row.
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(11.dp),
                ) {
                    WinterShioriBookmark(
                        filled = hatsuyomiTitle.isNotBlank(),
                        accent = palette.accent,
                        isEInk = isEInk,
                        eInkColor = palette.title,
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = stringResource(AYMR.strings.winter_m_dialog_074),
                            color = palette.muted.copy(alpha = 0.82f),
                            fontSize = 8.2.sp,
                            fontWeight = FontWeight.Medium,
                            letterSpacing = 1.2.sp,
                            maxLines = 1,
                        )
                        Text(
                            text = hatsuyomiTitle.ifBlank {
                                stringResource(AYMR.strings.winter_m_dialog_075)
                            },
                            color = palette.title,
                            style = TextStyle(
                                fontFamily = if (isEInk) FontFamily.Default else FontFamily.Serif,
                                fontSize = 13.8.sp,
                                lineHeight = 17.sp,
                                fontWeight = FontWeight.Medium,
                                shadow = textShadow,
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        text = if (hatsuyomiTitle.isBlank()) {
                            stringResource(AYMR.strings.winter_m_dialog_076)
                        } else {
                            stringResource(AYMR.strings.winter_m_dialog_077)
                        },
                        color = palette.accent,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable(role = Role.Button) {
                                haptics.tap()
                                onPinHatsuyomi()
                            }
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                    )
                }

                HorizontalDivider(
                    modifier = Modifier.fillMaxWidth(),
                    thickness = 0.5.dp,
                    color = if (isEInk) palette.divider else palette.accent.copy(alpha = 0.14f),
                )

                // Bespoke slim Mizuhiki bead-cord wreath toggle row (zero orphan wrap).
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = stringResource(AYMR.strings.winter_m_dialog_078),
                            color = palette.title,
                            style = TextStyle(
                                fontFamily = if (isEInk) FontFamily.Default else FontFamily.Serif,
                                fontSize = 13.8.sp,
                                lineHeight = 17.sp,
                                fontWeight = FontWeight.Medium,
                                shadow = textShadow,
                            ),
                            maxLines = 1,
                        )
                        Text(
                            text = stringResource(AYMR.strings.winter_m_dialog_079, meta.glowTag),
                            color = palette.muted,
                            fontSize = 10.5.sp,
                            lineHeight = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    WinterMizuhikiToggle(
                        checked = relicRing,
                        palette = palette,
                        isEInk = isEInk,
                        onCheckedChange = {
                            haptics.tap()
                            onRelicRingChange(it)
                        },
                    )
                }

                // Flexible sky window lets the flying cranes breathe unobstructed.
                if (!compactBack) {
                    Spacer(Modifier.weight(1f))
                } else {
                    Spacer(Modifier.height(10.dp))
                }

                WinterPrimaryButton(
                    text = stringResource(AYMR.strings.winter_nengajo_greet_friend),
                    palette = palette,
                    onClick = onGreetFriend,
                    modifier = Modifier.fillMaxWidth(),
                )

                Spacer(Modifier.height(6.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(role = Role.Button) { onBack() }
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(AYMR.strings.winter_m_dialog_080, (year).toString(), meta.serialCode),
                        color = palette.muted,
                        style = TextStyle(fontSize = 9.sp, letterSpacing = 0.6.sp, shadow = textShadow),
                        maxLines = 1,
                    )
                    Text(
                        text = stringResource(AYMR.strings.winter_m_dialog_081),
                        color = palette.muted,
                        style = TextStyle(fontSize = 9.5.sp, shadow = textShadow),
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/**
 * Dynamic edition-tinted 2027 Fire Goat medallion backed by a single lossless `512×512`
 * white-alpha WebP woodblock mask (`winter_goat_2027_seal.webp`), tinted live to match
 * every edition palette (`palette.accent` metallic gradient, or solid ink on E-Ink).
 */
@Composable
private fun WinterGoat2027Medallion(
    palette: WinterNengajoPalette,
    isEInk: Boolean,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalAppHaptics.current
    val scope = rememberCoroutineScope()
    val pressScale = remember { Animatable(1f) }
    val ripple = remember { Animatable(1f) }
    val goatMask = ImageBitmap.imageResource(R.drawable.winter_goat_2027_seal)
    val accent = if (isEInk) palette.title else palette.accent

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = pressScale.value
                scaleY = pressScale.value
            }
            .clip(CircleShape)
            .drawWithCache {
                val r = size.minDimension / 2f
                val bgBrush = if (isEInk) {
                    null
                } else {
                    Brush.radialGradient(
                        colors = listOf(
                            accent.copy(alpha = 0.16f),
                            palette.surface.copy(alpha = 0.62f),
                        ),
                        center = Offset(r, r * 0.85f),
                        radius = r,
                    )
                }
                val outerStroke = Stroke(width = if (isEInk) 1.5.dp.toPx() else 1.2.dp.toPx())
                val innerStroke = Stroke(width = 0.75.dp.toPx())
                val outerColor = accent.copy(alpha = if (isEInk) 1f else 0.70f)
                val innerColor = accent.copy(alpha = if (isEInk) 0.65f else 0.34f)
                onDrawBehind {
                    if (bgBrush != null) {
                        drawCircle(brush = bgBrush, radius = r)
                    } else {
                        drawCircle(color = palette.surface, radius = r)
                    }
                    drawCircle(color = outerColor, radius = r - 1.dp.toPx(), style = outerStroke)
                    drawCircle(color = innerColor, radius = r - 5.dp.toPx(), style = innerStroke)
                    val rp = ripple.value
                    if (rp < 1f && !isEInk) {
                        drawCircle(
                            color = accent.copy(alpha = (1f - rp) * 0.55f),
                            radius = r * (0.85f + rp * 0.25f),
                            style = outerStroke,
                        )
                    }
                }
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
            ) {
                haptics.tap()
                scope.launch {
                    ripple.snapTo(0f)
                    launch { ripple.animateTo(1f, tween(500, easing = FastOutSlowInEasing)) }
                    pressScale.animateTo(0.89f, tween(100))
                    pressScale.animateTo(1.06f, tween(120))
                    pressScale.animateTo(1f, tween(160))
                }
            }
            .padding(14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Spacer(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithCache {
                    val goatBrush = Brush.verticalGradient(
                        colors = listOf(
                            lerp(accent, Color.White, 0.40f),
                            accent,
                            lerp(accent, Color.Black, 0.20f),
                        ),
                    )
                    val inkFilter = ColorFilter.tint(palette.title, BlendMode.SrcIn)
                    val dst = IntSize(size.width.toInt().coerceAtLeast(1), size.height.toInt().coerceAtLeast(1))
                    onDrawBehind {
                        if (isEInk) {
                            drawImage(image = goatMask, dstSize = dst, colorFilter = inkFilter)
                        } else {
                            drawImage(image = goatMask, dstSize = dst)
                            drawRect(brush = goatBrush, blendMode = BlendMode.SrcIn)
                        }
                    }
                },
        )
    }
}

@Composable
private fun WinterShioriBookmark(
    filled: Boolean,
    accent: Color,
    isEInk: Boolean,
    eInkColor: Color,
) {
    Spacer(
        modifier = Modifier
            .size(width = 16.dp, height = 34.dp)
            .drawWithCache {
                val w = size.width
                val h = size.height
                val path = Path().apply {
                    moveTo(2.dp.toPx(), 4.dp.toPx())
                    lineTo(w - 2.dp.toPx(), 4.dp.toPx())
                    lineTo(w - 2.dp.toPx(), h)
                    lineTo(w * 0.5f, h * 0.78f)
                    lineTo(2.dp.toPx(), h)
                    close()
                }
                val color = if (isEInk) eInkColor else accent
                val cordStroke = Stroke(width = 1.dp.toPx(), cap = StrokeCap.Round)
                val outlineStroke = Stroke(
                    width = 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(2.5.dp.toPx(), 2.dp.toPx())),
                )
                onDrawBehind {
                    drawCircle(
                        color = color.copy(alpha = 0.85f),
                        radius = 2.2.dp.toPx(),
                        center = Offset(w * 0.5f, 2.5.dp.toPx()),
                        style = cordStroke,
                    )
                    if (filled) {
                        drawPath(path = path, color = color.copy(alpha = 0.92f))
                    } else {
                        drawPath(path = path, color = color.copy(alpha = 0.55f), style = outlineStroke)
                    }
                }
            },
    )
}

@Composable
private fun WinterMizuhikiToggle(
    checked: Boolean,
    palette: WinterNengajoPalette,
    isEInk: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val thumbProgress by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMedium),
        label = "mizuhikiToggle",
    )
    val trackColor = when {
        isEInk -> if (checked) palette.title else palette.surface
        checked -> palette.accent.copy(alpha = 0.28f)
        else -> Color.White.copy(alpha = 0.08f)
    }
    val borderColor = when {
        isEInk -> palette.title
        checked -> palette.accent.copy(alpha = 0.82f)
        else -> palette.muted.copy(alpha = 0.45f)
    }
    val beadColor = when {
        isEInk -> if (checked) palette.surface else palette.title
        checked -> palette.accent
        else -> palette.muted
    }
    Box(
        modifier = Modifier
            .size(width = 40.dp, height = 22.dp)
            .clip(CircleShape)
            .background(trackColor, CircleShape)
            .border(if (isEInk) 1.4.dp else 1.dp, borderColor, CircleShape)
            .clickable(role = Role.Switch) { onCheckedChange(!checked) }
            .padding(3.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .size(16.dp)
                .graphicsLayer {
                    translationX = thumbProgress * 18.dp.toPx()
                }
                .clip(CircleShape)
                .background(beadColor, CircleShape),
        )
    }
}

@Composable
private fun WinterUnfoldedLetterOverlay(
    visible: Boolean,
    palette: WinterNengajoPalette,
    edition: NengajoEdition,
    year: Int,
    ownerName: String?,
    isEInk: Boolean,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isRussian = isWinterRussianLocale()
    val meta = remember(edition, year, isRussian) {
        winterBackEditionMeta(edition, year, isRussian = isRussian)
    }
    val letterIndex = remember(edition, year, ownerName) {
        resolveWinterLetterIndex(edition = edition, year = year, ownerName = ownerName)
    }
    val letterBody = stringResource(winterLetterStringResource(letterIndex))
    val cleanOwner = ownerName?.trim().orEmpty()
    val isolatedOwner = if (cleanOwner.isNotEmpty()) "\u2068$cleanOwner\u2069" else ""
    val greeting = if (cleanOwner.isBlank()) {
        stringResource(AYMR.strings.winter_letter_greeting_default)
    } else {
        stringResource(AYMR.strings.winter_letter_greeting_for, isolatedOwner)
    }
    val postmarkLabel = stringResource(AYMR.strings.winter_letter_postmark)
    val useLightStationery = palette.isLight
    val stationeryRes = if (useLightStationery) {
        R.drawable.winter_letter_stationery_light
    } else {
        R.drawable.winter_letter_stationery_dark
    }
    val inkTitle = when {
        isEInk -> palette.title
        useLightStationery -> Color(0xFF231814)
        else -> Color(0xFFF6EFE4)
    }
    val inkBody = when {
        isEInk -> palette.title
        useLightStationery -> Color(0xFF2F211B)
        else -> Color(0xFFECE3D4)
    }
    val inkMuted = when {
        isEInk -> palette.muted
        useLightStationery -> Color(0xFF6B5950)
        else -> Color(0xFFC3B7A8)
    }
    val inkAccent = when {
        isEInk -> palette.title
        useLightStationery -> Color(0xFFA83A2F)
        else -> Color(0xFFE6B66A)
    }
    val goatMask = ImageBitmap.imageResource(R.drawable.winter_goat_2027_seal)
    val cardShape = RoundedCornerShape(22.dp)
    val letterScrollState = rememberScrollState()

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(if (isEInk) 0 else 220)),
        exit = fadeOut(tween(if (isEInk) 0 else 180)),
        modifier = modifier,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(if (isEInk) palette.surface.copy(alpha = 0.94f) else Color.Black.copy(alpha = 0.72f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onClose,
                )
                .padding(horizontal = 20.dp, vertical = 24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .animateEnterExit(
                        enter = scaleIn(
                            tween(if (isEInk) 0 else 280, easing = FastOutSlowInEasing),
                            initialScale = 0.90f,
                        ),
                        exit = scaleOut(tween(if (isEInk) 0 else 180), targetScale = 0.94f),
                    )
                    .widthIn(max = 360.dp)
                    .fillMaxWidth()
                    .aspectRatio(9f / 16f, matchHeightConstraintsFirst = false)
                    .heightIn(max = 640.dp)
                    .clip(cardShape)
                    .background(
                        if (isEInk) {
                            palette.surface
                        } else if (useLightStationery) {
                            Color(0xFFF6EFE4)
                        } else {
                            Color(0xFF1A2632)
                        },
                        cardShape,
                    )
                    .border(
                        width = if (isEInk) 1.5.dp else 1.dp,
                        color = if (isEInk) palette.title else inkAccent.copy(alpha = 0.38f),
                        shape = cardShape,
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    ),
            ) {
                if (!isEInk) {
                    Image(
                        painter = painterResource(id = stationeryRes),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                // Keep all copy strictly inside the unobstructed central canvas below the
                // top-left goat/postbox vignette (~0..35%) and above the bottom-right kotatsu.
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(letterScrollState)
                        .padding(
                            start = 28.dp,
                            end = 30.dp,
                            top = if (isEInk) 48.dp else 190.dp,
                            bottom = if (isEInk) 28.dp else 128.dp,
                        ),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = postmarkLabel,
                            color = inkAccent,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium,
                            letterSpacing = 1.1.sp,
                            maxLines = 1,
                        )
                        Text(
                            text = meta.serial,
                            color = inkMuted,
                            fontSize = 10.sp,
                            letterSpacing = 0.5.sp,
                            maxLines = 1,
                        )
                    }
                    Text(
                        text = greeting,
                        color = inkTitle,
                        fontFamily = if (isEInk) FontFamily.Default else FontFamily.Serif,
                        fontSize = 23.sp,
                        lineHeight = 27.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    HorizontalDivider(
                        thickness = 0.6.dp,
                        color = inkAccent.copy(alpha = 0.30f),
                    )
                    Text(
                        text = letterBody,
                        color = inkBody,
                        fontFamily = if (isEInk) FontFamily.Default else FontFamily.Serif,
                        fontSize = 14.5.sp,
                        lineHeight = 22.sp,
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Image(
                            bitmap = goatMask,
                            contentDescription = null,
                            colorFilter = ColorFilter.tint(inkAccent, BlendMode.SrcIn),
                            modifier = Modifier.size(30.dp),
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = palette.editionName,
                                color = inkTitle,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = stringResource(AYMR.strings.winter_letter_seal_subtitle, year),
                                color = inkMuted,
                                fontSize = 10.sp,
                                maxLines = 1,
                            )
                        }
                    }
                }

                // Placed AFTER the full-size scrollable column with higher zIndex so taps always close.
                WinterIconAction(
                    icon = Icons.Outlined.Close,
                    contentDescription = stringResource(AYMR.strings.winter_m_sheets_010),
                    tint = inkTitle,
                    isEInk = isEInk,
                    onClick = onClose,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .zIndex(2f)
                        .padding(14.dp),
                )
            }
        }
    }
}

@Composable
private fun WinterOrnamentalDivider(
    palette: WinterNengajoPalette,
    isEInk: Boolean,
) {
    Spacer(
        modifier = Modifier
            .fillMaxWidth()
            .height(6.dp)
            .drawWithCache {
                val cy = size.height / 2f
                val mid = size.width / 2f
                if (isEInk) {
                    val start = Offset(0f, cy)
                    val end = Offset(size.width, cy)
                    val sw = 1.dp.toPx()
                    return@drawWithCache onDrawBehind {
                        drawLine(palette.divider, start, end, strokeWidth = sw)
                    }
                }
                val lineColor = palette.accent.copy(alpha = 0.28f)
                val gap = 8.dp.toPx()
                val leftBrush = Brush.horizontalGradient(
                    listOf(Color.Transparent, lineColor),
                    startX = 0f,
                    endX = mid - gap,
                )
                val rightBrush = Brush.horizontalGradient(
                    listOf(lineColor, Color.Transparent),
                    startX = mid + gap,
                    endX = size.width,
                )
                val leftStart = Offset(0f, cy)
                val leftEnd = Offset(mid - gap, cy)
                val rightStart = Offset(mid + gap, cy)
                val rightEnd = Offset(size.width, cy)
                val lineSw = 0.75.dp.toPx()
                val d = 2.5.dp.toPx()
                val diamond = Path().apply {
                    moveTo(mid, cy - d)
                    lineTo(mid + d, cy)
                    lineTo(mid, cy + d)
                    lineTo(mid - d, cy)
                    close()
                }
                val diamondColor = palette.accent.copy(alpha = 0.65f)
                val diamondStroke = Stroke(width = 0.85.dp.toPx())
                onDrawBehind {
                    drawLine(brush = leftBrush, start = leftStart, end = leftEnd, strokeWidth = lineSw)
                    drawLine(brush = rightBrush, start = rightStart, end = rightEnd, strokeWidth = lineSw)
                    drawPath(diamond, diamondColor, style = diamondStroke)
                }
            },
    )
}

@Composable
private fun WinterSilkRibbonMark(
    filled: Boolean,
    accent: Color,
    border: Color,
) {
    Spacer(
        modifier = Modifier
            .size(width = 14.dp, height = 36.dp)
            .drawWithCache {
                if (filled) {
                    val path = Path().apply {
                        moveTo(0f, 0f)
                        lineTo(size.width, 0f)
                        lineTo(size.width, size.height)
                        lineTo(size.width * 0.5f, size.height * 0.80f)
                        lineTo(0f, size.height)
                        close()
                    }
                    val fillColor = accent.copy(alpha = 0.92f)
                    onDrawBehind {
                        drawPath(path, fillColor)
                    }
                } else {
                    val corner = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                    val stroke = Stroke(
                        width = 1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 2.5.dp.toPx())),
                    )
                    onDrawBehind {
                        drawRoundRect(color = border, cornerRadius = corner, style = stroke)
                    }
                }
            },
    )
}

@Composable
private fun WinterInteractiveHanko(
    palette: WinterNengajoPalette,
    isEInk: Boolean,
) {
    val haptics = LocalAppHaptics.current
    val scope = rememberCoroutineScope()
    val scale = remember { Animatable(1f) }
    Box(
        modifier = Modifier
            .rotate(-3f)
            .graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
            }
            .clip(RoundedCornerShape(4.dp))
            .background(if (isEInk) palette.surface else Color.Black.copy(alpha = 0.52f))
            .border(1.2.dp, if (isEInk) palette.title else palette.accent, RoundedCornerShape(4.dp))
            .clickable(role = Role.Button) {
                haptics.tap()
                scope.launch {
                    scale.animateTo(0.86f, tween(90))
                    scale.animateTo(1.06f, tween(110))
                    scale.animateTo(1f, tween(140))
                }
            }
            .padding(horizontal = 6.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "謹賀\n新年",
            color = if (isEInk) palette.title else palette.accent,
            fontFamily = FontFamily.Serif,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            lineHeight = 11.sp,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun WinterPostalStamp(
    palette: WinterNengajoPalette,
    isEInk: Boolean,
    isEInkColor: Boolean,
    edition: NengajoEdition,
    year: Int,
    wreathActive: Boolean = false,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val stampBackground = if (isEInk) palette.surface else Color(0xFFF6EFE4)
    val stampForeground = if (isEInk) palette.title else Color(0xFF1D1512)
    val cutColor = palette.surface
    val inkFilter = rememberWinterInkFilter(isEInk = isEInk, isEInkColor = isEInkColor)
    val previousYear = year - 1
    val shortYear = (year % 100).toString().padStart(2, '0')
    val ringModifier = if (wreathActive) {
        if (isEInk) {
            Modifier.border(1.8.dp, palette.title, RoundedCornerShape(3.dp))
        } else {
            Modifier.border(1.4.dp, palette.accent.copy(alpha = 0.85f), RoundedCornerShape(3.dp))
        }
    } else {
        Modifier
    }
    Box(
        modifier = modifier
            .rotate(3.5f)
            .width(62.dp)
            .height(80.dp)
            .then(ringModifier)
            .drawWithCache {
                val radius = 2.dp.toPx()
                val step = 7.5.dp.toPx()
                val perfPath = Path().apply {
                    var x = step / 2f
                    while (x < size.width) {
                        addOval(Rect(x - radius, -radius, x + radius, radius))
                        addOval(Rect(x - radius, size.height - radius, x + radius, size.height + radius))
                        x += step
                    }
                    var y = step / 2f
                    while (y < size.height) {
                        addOval(Rect(-radius, y - radius, radius, y + radius))
                        addOval(Rect(size.width - radius, y - radius, size.width + radius, y + radius))
                        y += step
                    }
                }
                val borderColor = stampForeground.copy(alpha = if (isEInk) 1f else 0.72f)
                val borderStroke = Stroke(
                    width = 0.85.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(
                        floatArrayOf(2.2.dp.toPx(), 2.2.dp.toPx()),
                    ),
                )
                onDrawBehind {
                    drawRect(stampBackground)
                    drawPath(perfPath, cutColor)
                    drawRect(color = borderColor, style = borderStroke)
                }
            }
            .then(
                if (onClick != null) {
                    Modifier.clickable(role = Role.Button, onClick = onClick)
                } else {
                    Modifier
                },
            )
            .padding(5.dp),
    ) {
        Column(Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(1.5.dp)),
            ) {
                Image(
                    painter = painterResource(id = edition.drawableRes),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    alignment = Alignment.TopCenter,
                    colorFilter = inkFilter,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Text(
                text = "$previousYear–$shortYear",
                color = stampForeground,
                fontSize = 6.sp,
                lineHeight = 7.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.4.sp,
                maxLines = 1,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp),
            )
        }
    }
}

@Composable
private fun WinterPostmark(
    palette: WinterNengajoPalette,
    top: String,
    middle: String,
    year: Int,
    modifier: Modifier = Modifier,
) {
    val previousYear = year - 1
    val shortYear = (year % 100).toString().padStart(2, '0')
    val inkColor = if (palette.isEInk) palette.title else palette.accent
    Box(
        modifier = modifier
            .size(48.dp)
            .rotate(-13f)
            .clip(CircleShape)
            .background(if (palette.isEInk) palette.surface else Color.Black.copy(alpha = 0.55f))
            .border(1.1.dp, inkColor.copy(alpha = 0.85f), CircleShape)
            .padding(3.dp)
            .border(0.6.dp, inkColor.copy(alpha = 0.55f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(0.5.dp),
            modifier = Modifier.padding(horizontal = 3.dp),
        ) {
            Text(
                text = top,
                color = inkColor,
                fontSize = 5.4.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.4.sp,
                maxLines = 1,
                overflow = TextOverflow.Clip,
            )
            Text(
                text = middle,
                color = inkColor,
                fontSize = 5.2.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.25.sp,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun WinterWashiFibers(
    palette: WinterNengajoPalette,
    modifier: Modifier = Modifier,
) {
    val dotColor = if (palette.isLight) Color(0xFF805E34) else Color(0xFFFFF0D4)
    Canvas(modifier) {
        val step = 18.dp.toPx()
        val radius = 0.7.dp.toPx()
        var y = step / 2f
        while (y < size.height) {
            var x = step / 2f
            while (x < size.width) {
                drawCircle(color = dotColor, radius = radius, center = Offset(x, y), alpha = 0.12f)
                x += step
            }
            y += step
        }
        // Subtle 6-branch decorative snowflakes in corners echoing reference mockup.
        val flakeColor = dotColor.copy(alpha = 0.10f)
        drawPostalSnowflake(Offset(size.width * 0.62f, size.height * 0.04f), 14.dp.toPx(), flakeColor)
        drawPostalSnowflake(Offset(size.width * 0.90f, size.height * 0.25f), 18.dp.toPx(), flakeColor)
        drawPostalSnowflake(Offset(size.width * 0.08f, size.height * 0.66f), 16.dp.toPx(), flakeColor)
        drawPostalSnowflake(Offset(size.width * 0.94f, size.height * 0.92f), 12.dp.toPx(), flakeColor)
    }
}

private fun DrawScope.drawPostalSnowflake(center: Offset, radius: Float, color: Color) {
    val stroke = Stroke(width = 1.dp.toPx(), cap = StrokeCap.Round)
    for (i in 0 until 6) {
        rotate(degrees = i * 60f, pivot = center) {
            drawLine(
                color,
                center,
                Offset(center.x, center.y - radius),
                strokeWidth = stroke.width,
                cap = StrokeCap.Round,
            )
            val branchY = center.y - radius * 0.6f
            val bLen = radius * 0.30f
            drawLine(
                color,
                Offset(center.x, branchY),
                Offset(center.x - bLen * 0.7f, branchY - bLen * 0.6f),
                strokeWidth =
                stroke.width * 0.8f,
                cap = StrokeCap.Round,
            )
            drawLine(
                color,
                Offset(center.x, branchY),
                Offset(center.x + bLen * 0.7f, branchY - bLen * 0.6f),
                strokeWidth =
                stroke.width * 0.8f,
                cap = StrokeCap.Round,
            )
        }
    }
}

@Composable
private fun WinterMediaBalance(
    stats: WinterReaderStats,
    palette: WinterNengajoPalette,
    year: Int,
    rhythmLabel: String = "",
    modifier: Modifier = Modifier,
) {
    val previousYear = year - 1
    val shortYear = (year % 100).toString().padStart(2, '0')
    val mono = palette.isEInk && !palette.isEInkColor
    val animeColor = when {
        mono -> if (palette.isLight) Color.Black else Color.White
        else -> palette.accent
    }
    val mangaColor = when {
        mono -> if (palette.isLight) Color(0xFF666666) else Color(0xFFBFBFBF)
        else -> palette.title.copy(alpha = 0.78f)
    }
    val novelColor = when {
        mono -> if (palette.isLight) Color(0xFF9A9A9A) else Color(0xFF808080)
        else -> lerp(palette.accent, palette.title, 0.45f).copy(alpha = 0.55f)
    }
    val isRussian = isWinterRussianLocale()
    val badgeText = rhythmLabel.ifBlank {
        if (stats.peakHourLabel.isNotBlank()) {
            stringResource(AYMR.strings.winter_m_dialog_082, stats.peakHourLabel)
        } else {
            "Winter $previousYear–$shortYear"
        }
    }
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(9.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(AYMR.strings.winter_m_dialog_083),
                color = palette.muted,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.1.sp,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = badgeText,
                color = palette.accent,
                style = TextStyle(
                    fontFamily = if (palette.isEInk) FontFamily.Default else FontFamily.Serif,
                    fontStyle = FontStyle.Italic,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        val total = stats.animePct + stats.mangaPct + stats.novelPct
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(5.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            if (total > 0) {
                if (stats.animePct > 0) {
                    Box(
                        Modifier
                            .weight(stats.animePct.toFloat())
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .background(animeColor, CircleShape),
                    )
                }
                if (stats.mangaPct > 0) {
                    Box(
                        Modifier
                            .weight(stats.mangaPct.toFloat())
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .background(mangaColor, CircleShape),
                    )
                }
                if (stats.novelPct > 0) {
                    Box(
                        Modifier
                            .weight(stats.novelPct.toFloat())
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .background(novelColor, CircleShape),
                    )
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            WinterBalanceLegendItem(
                stringResource(AYMR.strings.winter_triptych_slot_anime),
                stats.animePct,
                animeColor,
                palette,
            )
            WinterBalanceLegendItem(
                stringResource(AYMR.strings.winter_triptych_slot_manga),
                stats.mangaPct,
                mangaColor,
                palette,
            )
            WinterBalanceLegendItem(
                stringResource(AYMR.strings.winter_m_sheets_013),
                stats.novelPct,
                novelColor,
                palette,
            )
        }
    }
}

@Composable
private fun WinterBalanceLegendItem(
    label: String,
    pct: Int,
    color: Color,
    palette: WinterNengajoPalette,
    modifier: Modifier = Modifier,
) {
    // Keep label and percentage tightly paired so numbers never drift next to the neighbor label.
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(color),
        )
        Text(
            text = label,
            color = palette.muted,
            fontSize = 10.5.sp,
            maxLines = 1,
        )
        Text(
            text = "$pct%",
            color = palette.title,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
        )
    }
}

@Composable
private fun WinterPostcardPreviewLayer(
    palette: WinterNengajoPalette,
    edition: NengajoEdition,
    rarity: OmikujiRarity,
    stats: WinterReaderStats,
    fortuneIndex: Int,
    year: Int,
    mode: PostcardExportMode,
    onModeChange: (PostcardExportMode) -> Unit,
    wishIndex: Int,
    onNextWish: () -> Unit,
    ownerName: String?,
    isAmoled: Boolean,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val haptics = LocalAppHaptics.current
    val isEInk = palette.isEInk
    val isRussian = isWinterRussianLocale()
    val request = remember(
        edition,
        rarity,
        stats,
        fortuneIndex,
        year,
        mode,
        wishIndex,
        palette.isLight,
        palette.isEInk,
        palette.isEInkColor,
        isAmoled,
        ownerName,
        isRussian,
    ) {
        PostcardExportRequest(
            edition = edition,
            rarity = rarity,
            stats = stats,
            fortuneIndex = fortuneIndex,
            mode = mode,
            friendWishIndex = wishIndex,
            year = year,
            isLight = palette.isLight,
            isAmoled = isAmoled,
            isEInk = isEInk,
            isEInkColor = palette.isEInkColor,
            ownerName = ownerName,
            isRussian = isRussian,
        )
    }
    var preview by remember { mutableStateOf<Bitmap?>(null) }
    var loading by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val latestPreview by rememberUpdatedState(preview)

    // Release the last preview bitmap when the overlay closes.
    DisposableEffect(Unit) {
        onDispose {
            latestPreview?.let { if (!it.isRecycled) it.recycle() }
        }
    }

    LaunchedEffect(request) {
        loading = true
        val old = preview
        preview = null
        if (old != null && !old.isRecycled) old.recycle()
        busy = false
        status = null
        preview = WinterPostcardExporter.renderBitmap(context, request)
        loading = false
    }

    val overlayBackground = if (isEInk) palette.surface else Color(0xFF0B0909)
    val overlayMuted = if (isEInk) palette.muted else Color(0xFFB9AFA5)

    fun handleResult(result: WinterPostcardResult, fromShare: Boolean) {
        status = when (result) {
            is WinterPostcardResult.Saved -> resolveWinterMoko(AYMR.strings.winter_m_dialog_084)
            is WinterPostcardResult.ShareRequired -> {
                val launched = WinterPostcardExporter.launchShare(context, result.intent)
                when {
                    !launched -> resolveWinterMoko(AYMR.strings.winter_m_dialog_085)
                    fromShare -> resolveWinterMoko(AYMR.strings.winter_m_dialog_086)
                    else -> resolveWinterMoko(AYMR.strings.winter_m_dialog_087)
                }
            }
            is WinterPostcardResult.Failed -> result.message
        }
    }

    Box(
        modifier = modifier
            .background(overlayBackground)
            .pointerInput(Unit) { detectTapGestures { } },
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(Modifier.fillMaxWidth()) {
                WinterPostcardModeToggle(
                    mode = mode,
                    palette = palette,
                    isEInk = isEInk,
                    onModeChange = {
                        haptics.tap()
                        onModeChange(it)
                    },
                    modifier = Modifier.align(Alignment.Center),
                )
                WinterIconAction(
                    icon = Icons.Outlined.Close,
                    contentDescription = stringResource(AYMR.strings.winter_m_sheets_010),
                    tint = palette.title,
                    isEInk = isEInk,
                    onClick = onClose,
                    modifier = Modifier.align(Alignment.CenterEnd),
                )
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                val rendered = preview
                if (rendered != null && !rendered.isRecycled) {
                    Image(
                        bitmap = rendered.asImageBitmap(),
                        contentDescription = stringResource(AYMR.strings.winter_m_dialog_088),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .aspectRatio(4f / 5f)
                            .clip(RoundedCornerShape(18.dp))
                            .border(1.dp, palette.divider, RoundedCornerShape(18.dp)),
                    )
                } else if (loading) {
                    CircularProgressIndicator(color = if (isEInk) palette.title else palette.accent)
                }
            }
            if (mode == PostcardExportMode.GREET_FRIEND) {
                WinterSecondaryButton(
                    text = stringResource(AYMR.strings.winter_m_dialog_089),
                    palette = palette,
                    onClick = onNextWish,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                WinterSecondaryButton(
                    text = if (busy) {
                        stringResource(AYMR.strings.winter_m_dialog_090)
                    } else {
                        stringResource(AYMR.strings.winter_m_dialog_091)
                    },
                    palette = palette,
                    enabled = !busy,
                    onClick = {
                        if (!busy) {
                            busy = true
                            status = null
                            scope.launch {
                                val result = WinterPostcardExporter.prepareShare(context, request)
                                handleResult(result, fromShare = true)
                                busy = false
                            }
                        }
                    },
                    modifier = Modifier.weight(1f),
                )
                WinterPrimaryButton(
                    text = if (busy) {
                        stringResource(AYMR.strings.winter_m_dialog_090)
                    } else {
                        stringResource(AYMR.strings.winter_m_dialog_007)
                    },
                    palette = palette,
                    enabled = !busy,
                    onClick = {
                        if (!busy) {
                            busy = true
                            status = null
                            scope.launch {
                                val result = WinterPostcardExporter.saveToGallery(context, request)
                                handleResult(result, fromShare = false)
                                busy = false
                            }
                        }
                    },
                    modifier = Modifier.weight(1f),
                )
            }
            val statusText = status
            if (!statusText.isNullOrBlank()) {
                Text(
                    text = statusText,
                    color = overlayMuted,
                    fontSize = 10.5.sp,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun WinterPostcardModeToggle(
    mode: PostcardExportMode,
    palette: WinterNengajoPalette,
    isEInk: Boolean,
    onModeChange: (PostcardExportMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isRussian = isWinterRussianLocale()
    val shape = CircleShape
    val containerBackground = if (isEInk) palette.surfaceRaised else Color(0x1AFFF8EC)
    val containerBorder = if (isEInk) palette.title else Color(0x24FFF8EC)
    Row(
        modifier = modifier
            .clip(shape)
            .background(containerBackground, shape)
            .border(1.dp, containerBorder, shape)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        WinterModeTab(
            label = stringResource(AYMR.strings.winter_m_dialog_092),
            selected = mode == PostcardExportMode.MY_YEAR,
            palette = palette,
            isEInk = isEInk,
            onClick = { onModeChange(PostcardExportMode.MY_YEAR) },
        )
        WinterModeTab(
            label = stringResource(AYMR.strings.winter_nengajo_greet_friend),
            selected = mode == PostcardExportMode.GREET_FRIEND,
            palette = palette,
            isEInk = isEInk,
            onClick = { onModeChange(PostcardExportMode.GREET_FRIEND) },
        )
    }
}

@Composable
private fun WinterModeTab(
    label: String,
    selected: Boolean,
    palette: WinterNengajoPalette,
    isEInk: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = CircleShape
    val selectedForeground = palette.ctaInk
    val unselectedForeground = if (isEInk) palette.title else Color(0xD9F6EFE6)
    Box(
        modifier = modifier
            .clip(shape)
            .background(if (selected) palette.ctaSolid else Color.Transparent, shape)
            .selectable(selected = selected, role = Role.Tab, onClick = onClick)
            .heightIn(min = 44.dp)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = if (selected) selectedForeground else unselectedForeground,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}
