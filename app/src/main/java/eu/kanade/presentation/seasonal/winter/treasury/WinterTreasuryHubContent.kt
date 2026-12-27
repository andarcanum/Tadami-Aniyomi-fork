package eu.kanade.presentation.seasonal.winter.treasury

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.RadioButtonChecked
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import coil3.compose.AsyncImage
import com.tadami.aurora.R
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.presentation.seasonal.winter.WinterChimeTimbre
import eu.kanade.presentation.seasonal.winter.WinterCrystalArchetype
import eu.kanade.presentation.seasonal.winter.drawCrystalSprite
import eu.kanade.presentation.seasonal.winter.emitWinterSecretFeature
import eu.kanade.presentation.seasonal.winter.isWinterRussianLocale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import tachiyomi.domain.achievement.model.AchievementEvent
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.LocalAppHaptics
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

internal val EInkGrayscaleFilter: ColorFilter = ColorFilter.colorMatrix(
    ColorMatrix().apply { setToSaturation(0f) },
)

private const val HUB_MIN_FRAME_NANOS = 31_000_000L // ~30 FPS LTPO cap

private class HubSnowFlake(
    var x: Float,
    var y: Float,
    val radiusFrac: Float,
    val vy: Float,
    val phase: Float,
    val alpha: Float,
    val archetype: WinterCrystalArchetype,
    var rotation: Float,
    val vRotation: Float,
)

private class HubDustMote(
    val xFrac: Float,
    var yFrac: Float,
    val radiusDp: Float,
    val phase: Float,
    val vy: Float,
)

@Composable
fun WinterTreasuryHubContent(
    snapshot: WinterTreasurySnapshot,
    palette: WinterTreasuryPalette,
    onBack: () -> Unit,
    onOpenScene: () -> Unit,
    onOpenRelic: (WinterTreasuryRelic) -> Unit,
    modifier: Modifier = Modifier,
    isPaused: Boolean = false,
    onOpenTrophy: (WinterSecretTrophy) -> Unit = {},
    onOpenRewind: (() -> Unit)? = null,
) {
    val isRussian = isWinterRussianLocale()
    val editionMeta = remember(snapshot.edition, isRussian) { winterEditionMeta(snapshot.edition, isRussian) }
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val shouldAnimate = !palette.isEInk && !isPaused && lifecycleState == Lifecycle.State.RESUMED

    val dustMotes = remember {
        val rng = Random(2026)
        List(28) {
            HubDustMote(
                xFrac = rng.nextFloat(),
                yFrac = 0.08f + rng.nextFloat() * 0.56f,
                radiusDp = 0.8f + rng.nextFloat() * 1.4f,
                phase = rng.nextFloat() * (2f * PI.toFloat()),
                vy = 0.012f + rng.nextFloat() * 0.022f,
            )
        }
    }

    var animTick by remember { mutableLongStateOf(0L) }
    var elapsedSec by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(shouldAnimate) {
        if (!shouldAnimate) return@LaunchedEffect
        var lastFrameNanos = 0L
        var lastDrawNanos = 0L
        while (true) {
            withFrameNanos { frameNanos ->
                if (lastFrameNanos == 0L) {
                    lastFrameNanos = frameNanos
                    lastDrawNanos = frameNanos
                    return@withFrameNanos
                }
                if (frameNanos - lastDrawNanos < HUB_MIN_FRAME_NANOS) {
                    return@withFrameNanos
                }
                val dt = ((frameNanos - lastFrameNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                lastFrameNanos = frameNanos
                lastDrawNanos = frameNanos
                elapsedSec += dt
                for (m in dustMotes) {
                    m.yFrac -= m.vy * dt
                    if (m.yFrac < 0.04f) m.yFrac = 0.58f
                }
                animTick++
            }
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(palette.bg),
    ) {
        val isCompact = maxWidth < 375.dp
        val horizontalPadding = if (isCompact) 16.dp else 20.dp
        val globeScale = if (isCompact) (maxWidth / 390.dp).coerceIn(0.84f, 1f) else 1f

        // Serene anime winter pines + moon + lanterns backdrop (hidden on E-Ink)
        if (!palette.isEInk) {
            Image(
                painter = painterResource(R.drawable.winter_treasury_hub_bg),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            val scrimBrush = when {
                palette.isAmoled -> Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.0f to Color(0xFF000000).copy(alpha = 0.30f),
                        0.45f to Color(0xFF000000).copy(alpha = 0.72f),
                        0.78f to Color(0xFF000000).copy(alpha = 0.96f),
                        1.0f to Color(0xFF000000),
                    ),
                )
                palette.isDark -> Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF0A0E0C).copy(alpha = 0.28f),
                        Color(0xFF0A0E0C).copy(alpha = 0.56f),
                        Color(0xFF0A0E0C).copy(alpha = 0.72f),
                    ),
                )
                else -> Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFFF4F5F0).copy(alpha = 0.78f),
                        Color(0xFFF4F5F0).copy(alpha = 0.84f),
                    ),
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(scrimBrush),
            )
        }

        // Subtle floating warm brass motes in Dark/AMOLED only
        if (palette.isDark && !palette.isEInk) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                @Suppress("UNUSED_EXPRESSION")
                animTick
                val modeScale = if (palette.isAmoled) 0.52f else 0.9f
                val t = elapsedSec
                for (m in dustMotes) {
                    val alpha = ((0.22f + 0.36f * sin(t * 1.6f + m.phase)) * modeScale).coerceIn(0f, 1f)
                    if (alpha > 0.02f) {
                        val dx = sin(t * 0.7f + m.phase) * 4.dp.toPx()
                        drawCircle(
                            color = palette.brassMuted.copy(alpha = alpha),
                            radius = m.radiusDp.dp.toPx(),
                            center = Offset(m.xFrac * size.width + dx, m.yFrac * size.height),
                        )
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = horizontalPadding)
                .padding(top = 10.dp, bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(if (isCompact) 10.dp else 14.dp),
        ) {
            HubHeader(
                editionName = editionMeta.nameRu,
                ringDrawableRes = if (snapshot.triptychRingUnlocked && snapshot.triptychRingEquipped) {
                    R.drawable.winter_ring_triptych_aurora
                } else {
                    editionMeta.ringDrawableRes
                },
                profileAvatarUrl = snapshot.profileAvatarUrl,
                ringEnabled = snapshot.ringEnabled,
                palette = palette,
                onBack = onBack,
                onAvatarClick = { onOpenRelic(WinterTreasuryRelic.RING) },
            )

            // Sculptural Snow Globe + Engraved Pedestal (3 quick taps wake golden bokeh chime)
            HubSnowGlobe(
                scale = globeScale,
                palette = palette,
                shouldAnimate = shouldAnimate,
                onClick = onOpenScene,
            )

            // Hero copy & Crimson primary CTA
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = stringResource(AYMR.strings.winter_hearth_title),
                    color = palette.text,
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 32.sp,
                    lineHeight = 34.sp,
                    letterSpacing = (-0.5).sp,
                )
                Text(
                    text = stringResource(AYMR.strings.winter_m_hub_001),
                    color = palette.textMuted,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.widthIn(max = 264.dp),
                )
                Spacer(modifier = Modifier.height(4.dp))
                HubPrimaryCtaButton(
                    text = stringResource(AYMR.strings.winter_hub_enter_globe),
                    palette = palette,
                    onClick = onOpenScene,
                )
            }

            // Collection block
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(AYMR.strings.winter_hub_collection_title),
                        color = palette.text,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    val countColor = when {
                        palette.isEInk -> palette.text
                        palette.isDark -> palette.spruceHi
                        else -> palette.spruce
                    }
                    Text(
                        text = buildAnnotatedString {
                            withStyle(SpanStyle(color = palette.textMuted, fontWeight = FontWeight.Medium)) {
                                append(stringResource(AYMR.strings.winter_active_prefix))
                            }
                            withStyle(SpanStyle(color = countColor, fontWeight = FontWeight.SemiBold)) {
                                append(snapshot.activeCount.toString())
                            }
                            withStyle(SpanStyle(color = palette.textMuted, fontWeight = FontWeight.Medium)) {
                                append(stringResource(AYMR.strings.winter_of_five_suffix))
                            }
                        },
                        style = TextStyle(
                            fontSize = 12.sp,
                            fontFeatureSettings = "tnum",
                        ),
                    )
                }

                // Nengajō postcard fan card
                HubNengajoFanCard(
                    editionMeta = editionMeta,
                    palette = palette,
                    onClick = { onOpenRelic(WinterTreasuryRelic.NENGAJO) },
                )

                if (onOpenRewind != null) {
                    HubWinterRewindEntryRow(
                        palette = palette,
                        year = snapshot.year - 1,
                        onClick = onOpenRewind,
                    )
                }

                // Unified segmented 5-relic spatial rail
                HubRelicRail(
                    snapshot = snapshot,
                    palette = palette,
                    isCompact = isCompact,
                    onOpenRelic = onOpenRelic,
                )

                Spacer(modifier = Modifier.height(6.dp))
                WinterTreasuryOrnamentalDivider(palette = palette)
                HubSecretTrophiesShelf(
                    snapshot = snapshot,
                    palette = palette,
                    onOpenTrophy = onOpenTrophy,
                )

                Text(
                    text = stringResource(AYMR.strings.winter_m_hub_002, editionMeta.nameRu),
                    color = palette.textSubtle,
                    fontSize = 11.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp),
                )
            }
        }
    }
}

@Composable
private fun HubWinterRewindEntryRow(
    palette: WinterTreasuryPalette,
    year: Int,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(palette.surface, shape)
            .border(
                if (palette.isEInk) 1.5.dp else 1.dp,
                if (palette.isEInk) palette.einkBorder else palette.divider,
                shape,
            )
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = stringResource(AYMR.strings.winter_rewind_hub_entry_eyebrow, year.toString()),
                color = if (palette.isEInk) palette.text else palette.crimson,
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.8.sp,
                maxLines = 1,
            )
            Text(
                text = stringResource(AYMR.strings.winter_rewind_hub_entry_title, year),
                color = palette.text,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = stringResource(AYMR.strings.winter_rewind_hub_entry_sub),
                color = palette.textMuted,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = palette.textMuted,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun HubHeader(
    editionName: String,
    ringDrawableRes: Int,
    profileAvatarUrl: String?,
    ringEnabled: Boolean,
    palette: WinterTreasuryPalette,
    onBack: () -> Unit,
    onAvatarClick: () -> Unit,
) {
    val isRussian = isWinterRussianLocale()
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val backFillBrush = when {
                palette.isEInk -> null
                palette.isDark -> Brush.verticalGradient(
                    listOf(Color(0xFF242E2A).copy(alpha = 0.72f), Color(0xFF101613).copy(alpha = 0.84f)),
                )
                else -> Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = 0.9f), Color(0xFFECECE5).copy(alpha = 0.9f)),
                )
            }
            val backToTreasuryCd = stringResource(AYMR.strings.winter_back_to_treasury)
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onBack)
                    .semantics {
                        role = Role.Button
                        contentDescription = backToTreasuryCd
                    },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .winterOpticalRim(
                            shape = CircleShape,
                            fillBrush = backFillBrush,
                            fillColor = if (palette.isEInk) palette.surface else Color.Unspecified,
                            rimTop = palette.rimTop,
                            rimMid = palette.rimMid,
                            rimBot = palette.rimBot,
                            isEInk = palette.isEInk,
                            einkBorderColor = palette.einkBorder,
                            borderWidth = if (palette.isEInk) 1.5.dp else 1.dp,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        contentDescription = null,
                        tint = palette.text,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }

            Column(
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = stringResource(AYMR.strings.winter_hub_header_title),
                    color = palette.text,
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 21.sp,
                    lineHeight = 24.sp,
                    letterSpacing = (-0.3).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(AYMR.strings.winter_hub_header_sub, editionName),
                    color = palette.textMuted,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        val avatarCd = stringResource(AYMR.strings.winter_m_hub_003)
        Box(
            modifier = Modifier
                .size(54.dp)
                .clip(CircleShape)
                .clickable(onClick = onAvatarClick)
                .semantics {
                    role = Role.Button
                    contentDescription = avatarCd
                },
            contentAlignment = Alignment.Center,
        ) {
            WinterFiligreeAvatar(
                size = 54.dp,
                ringDrawableRes = ringDrawableRes,
                avatarUrl = profileAvatarUrl,
                ringEnabled = ringEnabled,
                palette = palette,
                showHalo = false,
            )
        }
    }
}

@Composable
internal fun WinterFiligreeAvatar(
    size: Dp,
    ringDrawableRes: Int,
    avatarUrl: String?,
    ringEnabled: Boolean,
    palette: WinterTreasuryPalette,
    modifier: Modifier = Modifier,
    showHalo: Boolean = false,
) {
    // Give the wider 15th Aurora Triptych wreath a smaller disc so its 3 stars & cabin stay visible.
    val photoFrac = if (ringDrawableRes == R.drawable.winter_ring_triptych_aurora) 0.56f else 0.66f
    val photoSize = size * photoFrac
    val imageFilter = if (palette.isEInk) EInkGrayscaleFilter else null
    val model = avatarUrl?.takeIf { it.isNotBlank() }

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center,
    ) {
        if (showHalo && ringEnabled && !palette.isEInk) {
            val haloAlpha = if (palette.isAmoled) {
                0.34f
            } else if (palette.isDark) {
                0.56f
            } else {
                0.28f
            }
            Box(
                modifier = Modifier
                    .size(size * 1.24f)
                    .background(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                palette.brassMuted.copy(alpha = haloAlpha),
                                palette.spruce.copy(alpha = haloAlpha * 0.35f),
                                Color.Transparent,
                            ),
                        ),
                        shape = CircleShape,
                    ),
            )
        }

        val avatarBorder = if (!ringEnabled) {
            Modifier.border(
                width = 1.5.dp,
                color = if (palette.isEInk) palette.einkBorder else palette.divider,
                shape = CircleShape,
            )
        } else {
            Modifier
        }

        val discBg = when {
            palette.isEInk -> palette.surface
            palette.isDark -> palette.surfaceElevated
            else -> Color(0xFFE4E8DF)
        }
        val iconTint = when {
            palette.isEInk -> palette.einkBorder
            palette.isDark -> palette.spruceHi
            else -> palette.spruce
        }

        // Real default profile avatar disc (never hardcoded illustration placeholder)
        Box(
            modifier = Modifier
                .size(photoSize)
                .clip(CircleShape)
                .background(discBg)
                .then(avatarBorder),
            contentAlignment = Alignment.Center,
        ) {
            val avatarDesc = stringResource(AYMR.strings.winter_hub_avatar_cd)
            Icon(
                imageVector = Icons.Rounded.Person,
                contentDescription = avatarDesc,
                tint = iconTint,
                modifier = Modifier.size(photoSize * 0.58f),
            )
            if (model != null) {
                AsyncImage(
                    model = model,
                    contentDescription = avatarDesc,
                    contentScale = ContentScale.Crop,
                    colorFilter = imageFilter,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        if (ringEnabled) {
            Image(
                painter = painterResource(ringDrawableRes),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                colorFilter = imageFilter,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun HubSnowGlobe(
    scale: Float,
    palette: WinterTreasuryPalette,
    shouldAnimate: Boolean,
    onClick: () -> Unit,
) {
    val globeHeight = 286.dp * scale
    val imageFilter = if (palette.isEInk) EInkGrayscaleFilter else null

    val flakes = remember {
        val rng = Random(2027)
        val archetypes = WinterCrystalArchetype.entries
        List(36) { idx ->
            HubSnowFlake(
                x = rng.nextFloat(),
                y = rng.nextFloat(),
                radiusFrac = 0.024f + rng.nextFloat() * 0.026f,
                vy = 0.085f + rng.nextFloat() * 0.115f,
                phase = rng.nextFloat() * (2f * PI.toFloat()),
                alpha = 0.45f + rng.nextFloat() * 0.45f,
                archetype = archetypes[idx % archetypes.size],
                rotation = rng.nextFloat() * 360f,
                vRotation = (rng.nextFloat() - 0.5f) * 32f,
            )
        }
    }

    var snowTick by remember { mutableLongStateOf(0L) }
    var snowTime by remember { mutableFloatStateOf(0f) }

    // Act II secret: 3 quick taps on the snow globe wake luminous golden swirl bokeh + Furin chime.
    val globeContext = LocalContext.current
    val bokehParticles = remember {
        val rng = Random(202702)
        List(32) {
            HubSnowFlake(
                x = 0.08f + rng.nextFloat() * 0.84f,
                y = rng.nextFloat(),
                radiusFrac = 0.032f + rng.nextFloat() * 0.056f,
                vy = 0.036f + rng.nextFloat() * 0.044f,
                phase = rng.nextFloat() * (2f * PI.toFloat()),
                alpha = 0.62f + rng.nextFloat() * 0.36f,
                archetype = WinterCrystalArchetype.entries.first(),
                rotation = 0f,
                vRotation = 0f,
            )
        }
    }
    val bokehScope = rememberCoroutineScope()
    val chimePulse = remember { Animatable(0f) }
    var tapCount by remember { mutableIntStateOf(0) }
    var lastTapMs by remember { mutableLongStateOf(0L) }
    var singleTapJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    var whisperVisible by remember { mutableStateOf(false) }
    var bokehAlpha by remember { mutableFloatStateOf(0f) }
    var bokehActive by remember { mutableStateOf(false) }
    val bokehUiPrefs = remember { runCatching { Injekt.get<UiPreferences>() }.getOrNull() }
    val globeHaptics = LocalAppHaptics.current
    val tapRipple = remember { Animatable(0f) }

    LaunchedEffect(bokehActive, shouldAnimate) {
        if (!bokehActive) {
            bokehAlpha = 0f
            return@LaunchedEffect
        }
        whisperVisible = true
        if (shouldAnimate) {
            val startMs = System.currentTimeMillis()
            while (true) {
                val elapsed = System.currentTimeMillis() - startMs
                when {
                    elapsed < 600L -> bokehAlpha = (elapsed / 600f).coerceIn(0f, 1f)
                    elapsed < 4_600L -> bokehAlpha = 1f
                    elapsed < 6_200L -> bokehAlpha = (1f - (elapsed - 4_600f) / 1_600f).coerceIn(0f, 1f)
                    else -> break
                }
                delay(32L)
            }
        } else {
            delay(4_500L)
        }
        bokehAlpha = 0f
        whisperVisible = false
        bokehActive = false
    }

    LaunchedEffect(shouldAnimate) {
        if (!shouldAnimate) return@LaunchedEffect
        var lastFrameNanos = 0L
        var lastDrawNanos = 0L
        while (true) {
            withFrameNanos { frameNanos ->
                if (lastFrameNanos == 0L) {
                    lastFrameNanos = frameNanos
                    lastDrawNanos = frameNanos
                    return@withFrameNanos
                }
                if (frameNanos - lastDrawNanos < HUB_MIN_FRAME_NANOS) {
                    return@withFrameNanos
                }
                val dt = ((frameNanos - lastFrameNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                lastFrameNanos = frameNanos
                lastDrawNanos = frameNanos
                snowTime += dt
                for (f in flakes) {
                    f.y += f.vy * dt
                    f.rotation = (f.rotation + f.vRotation * dt) % 360f
                    if (f.y > 1.06f) {
                        f.y = -0.05f
                        f.x = (f.x + 0.37f) % 1f
                    }
                }
                if (bokehActive) {
                    for (b in bokehParticles) {
                        b.y -= b.vy * dt
                        if (b.y < -0.06f) {
                            b.y = 1.06f
                        }
                    }
                }
                snowTick++
            }
        }
    }

    val domeClipPath = remember { Path() }
    val isRussian = isWinterRussianLocale()
    val whisperText = stringResource(AYMR.strings.winter_globe_whisper)
    val globeCd = stringResource(AYMR.strings.winter_hub_globe_cd)

    Box(
        contentAlignment = Alignment.BottomCenter,
    ) {
        Box(
            modifier = Modifier
                .height(globeHeight + 10.dp * scale)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {
                        val now = System.currentTimeMillis()
                        if (now - lastTapMs <= 1_500L) {
                            tapCount++
                        } else {
                            tapCount = 1
                        }
                        lastTapMs = now
                        singleTapJob?.cancel()
                        globeHaptics.tap()
                        if (shouldAnimate) {
                            bokehScope.launch {
                                tapRipple.snapTo(0f)
                                tapRipple.animateTo(1f, tween(520, easing = FastOutSlowInEasing))
                            }
                        }
                        if (tapCount >= 3) {
                            tapCount = 0
                            bokehActive = true
                            if (shouldAnimate) {
                                bokehScope.launch {
                                    chimePulse.snapTo(0f)
                                    chimePulse.animateTo(1f, tween(980, easing = FastOutSlowInEasing))
                                }
                            }
                            val timbreId = runCatching {
                                bokehUiPrefs?.winterSecretChimeTimbre()?.get()
                            }.getOrNull() ?: "crystal"
                            bokehScope.launch {
                                playWinterFurinChime(globeContext, timbreId)
                            }
                            runCatching { bokehUiPrefs?.winterSecretChimeUnlocked()?.set(true) }
                            emitWinterSecretFeature(AchievementEvent.Feature.WINTER_GLOBE_CHIME)
                        } else {
                            val expectedTap = tapCount
                            singleTapJob = bokehScope.launch {
                                delay(420L)
                                if (tapCount == expectedTap) {
                                    tapCount = 0
                                    onClick()
                                }
                            }
                        }
                    },
                )
                .semantics {
                    role = Role.Button
                    contentDescription = globeCd
                },
            contentAlignment = Alignment.TopCenter,
        ) {
            // Subtle pine/frost floor aura underneath (hidden on E-Ink)
            if (!palette.isEInk) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .size(width = 236.dp * scale, height = 42.dp * scale)
                        .background(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    (if (palette.isDark) palette.spruce else Color(0xFF161B18))
                                        .copy(
                                            alpha = when {
                                                palette.isAmoled -> 0.14f
                                                palette.isDark -> 0.24f
                                                else -> 0.14f
                                            },
                                        ),
                                    Color.Transparent,
                                ),
                            ),
                            shape = CircleShape,
                        ),
                )
            }

            // Anime Tadami snow globe with live falling snow clipped strictly inside the glass wall
            Box(
                modifier = Modifier
                    .height(globeHeight)
                    .aspectRatio(671f / 800f),
            ) {
                // Soft outer halo behind the glass dome (Dark/AMOLED only)
                if (palette.isDark && !palette.isEInk) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val cx = size.width * 0.5000f
                        val cy = size.height * 0.4191f
                        val r = min(size.width * 0.58f, size.height * 0.50f)
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    Color(0xFFC4E0D6).copy(alpha = if (palette.isAmoled) 0.08f else 0.14f),
                                    palette.spruce.copy(alpha = if (palette.isAmoled) 0.05f else 0.10f),
                                    Color.Transparent,
                                ),
                                center = Offset(cx, cy),
                                radius = r,
                            ),
                            center = Offset(cx, cy),
                            radius = r,
                        )
                    }
                }

                Image(
                    painter = painterResource(R.drawable.winter_treasury_anime_globe),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    colorFilter = imageFilter,
                    modifier = Modifier.fillMaxSize(),
                )

                // Live falling snow clipped inside the exact glass dome bounds (0 FPS when E-Ink / paused / non-RESUMED)
                Canvas(modifier = Modifier.fillMaxSize()) {
                    @Suppress("UNUSED_EXPRESSION")
                    snowTick
                    val w = size.width
                    val h = size.height
                    val cx = w * 0.5000f
                    val cy = h * 0.4191f
                    val r = min(w * 0.455f, h * 0.382f)
                    val domeLeft = cx - r
                    val domeTop = cy - r
                    val domeDiameter = r * 2f

                    domeClipPath.reset()
                    domeClipPath.addOval(Rect(center = Offset(cx, cy), radius = r))

                    val tint = if (palette.isEInk) palette.einkBorder else Color(0xFFF4F8FF)
                    val count = if (palette.isEInk) 16 else flakes.size
                    clipPath(domeClipPath) {
                        for (i in 0 until count) {
                            val f = flakes[i]
                            val sway = if (palette.isEInk) {
                                0f
                            } else {
                                sin(snowTime * 0.9f + f.phase) * domeDiameter * 0.020f
                            }
                            val px = (domeLeft + f.x * domeDiameter + sway)
                                .coerceIn(domeLeft, domeLeft + domeDiameter)
                            val py = domeTop + f.y * domeDiameter
                            val sz = (f.radiusFrac * domeDiameter).coerceAtLeast(4f)
                            drawCrystalSprite(
                                archetype = f.archetype,
                                topLeft = Offset(px - sz / 2f, py - sz / 2f),
                                sizePx = sz,
                                tint = tint,
                                alpha = if (palette.isEInk) 0.34f else f.alpha,
                                rotationDegrees = f.rotation,
                            )
                        }
                        if (!palette.isEInk && bokehAlpha > 0.01f) {
                            // Subtle warm golden aura inside the dome when awakened.
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        Color(0xFFFFE6A8).copy(alpha = 0.24f * bokehAlpha),
                                        Color(0xFF66E2C0).copy(alpha = 0.08f * bokehAlpha),
                                        Color.Transparent,
                                    ),
                                    center = Offset(cx, cy),
                                    radius = r * 1.05f,
                                ),
                                radius = r * 1.05f,
                                center = Offset(cx, cy),
                            )
                            bokehParticles.forEachIndexed { idx, b ->
                                val orbit = sin(snowTime * 1.35f + b.phase) * domeDiameter * 0.09f
                                val bx = (domeLeft + b.x * domeDiameter + orbit)
                                    .coerceIn(domeLeft, domeLeft + domeDiameter)
                                val by = domeTop + b.y * domeDiameter
                                val br = (b.radiusFrac * domeDiameter).coerceAtLeast(8f)
                                val ba = (b.alpha * bokehAlpha).coerceIn(0f, 0.96f)
                                val coreColor = if (idx % 3 == 0) Color(0xFFE8FAFF) else Color(0xFFFFE9AE)
                                val rimColor = if (idx % 3 == 0) Color(0xFF7BE4C8) else Color(0xFFF3C05E)
                                drawCircle(
                                    brush = Brush.radialGradient(
                                        colors = listOf(
                                            coreColor.copy(alpha = ba),
                                            rimColor.copy(alpha = ba * 0.56f),
                                            Color.Transparent,
                                        ),
                                        center = Offset(bx, by),
                                        radius = br,
                                    ),
                                    radius = br,
                                    center = Offset(bx, by),
                                )
                                if (idx % 4 == 0) {
                                    val arm = br * 0.62f
                                    val sc = coreColor.copy(alpha = ba * 0.92f)
                                    drawLine(
                                        sc,
                                        Offset(bx - arm, by),
                                        Offset(bx + arm, by),
                                        strokeWidth = 1.4.dp.toPx(),
                                    )
                                    drawLine(
                                        sc,
                                        Offset(bx, by - arm),
                                        Offset(bx, by + arm),
                                        strokeWidth = 1.4.dp.toPx(),
                                    )
                                }
                            }
                        }
                        if (!palette.isEInk && chimePulse.value > 0.01f && chimePulse.value < 0.99f) {
                            val pv = chimePulse.value
                            val pRad = r * (0.28f + 0.95f * pv)
                            drawCircle(
                                color = Color(0xFFFFE59E).copy(alpha = (1f - pv) * 0.72f),
                                radius = pRad,
                                center = Offset(cx, cy),
                                style = androidx.compose.ui.graphics.drawscope.Stroke(
                                    width = 3.dp.toPx() * (1f - pv * 0.5f),
                                ),
                            )
                        }
                        if (!palette.isEInk && tapRipple.value > 0.01f && tapRipple.value < 0.99f) {
                            val rv = tapRipple.value
                            val rRad = r * (0.20f + 0.78f * rv)
                            drawCircle(
                                color = Color(0xFFFFF0C8).copy(alpha = (1f - rv) * 0.52f),
                                radius = rRad,
                                center = Offset(cx, cy),
                                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.dp.toPx()),
                            )
                        }
                    }
                }
            }
        }
        // Floating whisper caption above the top rim of the glass dome: zero layout shift,
        // and keeps the engraved 2026-2027 pedestal plaque 100% unobstructed.
        AnimatedVisibility(
            visible = whisperVisible,
            enter = fadeIn(tween(if (palette.isEInk) 0 else 420)),
            exit = fadeOut(tween(if (palette.isEInk) 0 else 600)),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 12.dp, start = 24.dp, end = 24.dp),
        ) {
            Text(
                text = whisperText,
                color = if (palette.isEInk) palette.text else Color(0xFFFDF3E1),
                fontFamily = if (palette.isEInk) FontFamily.Default else FontFamily.Serif,
                fontStyle = FontStyle.Italic,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        if (palette.isEInk) palette.surface else Color(0xB80E161C),
                        RoundedCornerShape(14.dp),
                    )
                    .border(
                        width = 0.8.dp,
                        color = if (palette.isEInk) palette.einkBorder else Color(0x48F3C669),
                        shape = RoundedCornerShape(14.dp),
                    )
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            )
        }
    }
}

@Composable
private fun HubPrimaryCtaButton(
    text: String,
    palette: WinterTreasuryPalette,
    onClick: () -> Unit,
) {
    val fillBrush = if (palette.isEInk) {
        null
    } else {
        Brush.verticalGradient(
            colors = listOf(palette.crimsonHi, palette.crimson, palette.crimsonLo),
        )
    }
    Box(
        modifier = Modifier
            .height(48.dp)
            .winterOpticalRim(
                shape = CircleShape,
                fillBrush = fillBrush,
                fillColor = if (palette.isEInk) palette.einkBorder else Color.Unspecified,
                rimTop = Color(0xFFFFE0E4).copy(alpha = 0.48f),
                rimMid = Color(0xFFFFD2D8).copy(alpha = 0.16f),
                rimBot = Color.Black.copy(alpha = 0.20f),
                isEInk = palette.isEInk,
                einkBorderColor = palette.einkBorder,
                borderWidth = if (palette.isEInk) 1.5.dp else 1.dp,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 28.dp)
            .semantics { role = Role.Button },
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = text,
                color = if (palette.isEInk) palette.bg else palette.onCrimson,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = null,
                tint = if (palette.isEInk) palette.bg else palette.onCrimson,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun HubNengajoFanCard(
    editionMeta: WinterEditionMeta,
    palette: WinterTreasuryPalette,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(if (palette.isEInk) 12.dp else 20.dp)
    val fillBrush = when {
        palette.isEInk -> null
        palette.isAmoled -> Brush.verticalGradient(listOf(Color(0xFF0D1210), Color(0xFF070908)))
        palette.isDark -> Brush.verticalGradient(listOf(Color(0xFF19221E), Color(0xFF121815)))
        else -> Brush.verticalGradient(listOf(Color.White, Color(0xFFF5F4EF)))
    }
    val imageFilter = if (palette.isEInk) EInkGrayscaleFilter else null
    val isRussian = isWinterRussianLocale()

    val nengajoCd = stringResource(AYMR.strings.winter_hub_nengajo_cd)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .winterOpticalRim(
                shape = shape,
                fillBrush = fillBrush,
                fillColor = if (palette.isEInk) palette.surface else Color.Unspecified,
                rimTop = palette.rimTop,
                rimMid = palette.rimMid,
                rimBot = palette.rimBot,
                isEInk = palette.isEInk,
                einkBorderColor = palette.einkBorder,
                borderWidth = if (palette.isEInk) 1.5.dp else 1.dp,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .semantics {
                role = Role.Button
                contentDescription = nengajoCd
            },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(modifier = Modifier.size(width = 82.dp, height = 98.dp)) {
            Image(
                painter = painterResource(editionMeta.backRes),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                colorFilter = imageFilter,
                modifier = Modifier
                    .offset(x = 17.dp, y = 8.dp)
                    .size(width = 62.dp, height = 86.dp)
                    .graphicsLayer {
                        rotationZ = 9f
                        alpha = 0.90f
                    }
                    .clip(RoundedCornerShape(9.dp))
                    .border(
                        width = if (palette.isEInk) 1.5.dp else 1.dp,
                        color = if (palette.isEInk) palette.einkBorder else Color.White.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(9.dp),
                    ),
            )
            Image(
                painter = painterResource(editionMeta.frontRes),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                colorFilter = imageFilter,
                modifier = Modifier
                    .offset(x = 2.dp, y = 3.dp)
                    .size(width = 62.dp, height = 86.dp)
                    .graphicsLayer { rotationZ = -6f }
                    .clip(RoundedCornerShape(9.dp))
                    .border(
                        width = if (palette.isEInk) 1.5.dp else 1.dp,
                        color = if (palette.isEInk) palette.einkBorder else palette.brassMuted.copy(alpha = 0.48f),
                        shape = RoundedCornerShape(9.dp),
                    ),
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = stringResource(AYMR.strings.winter_hub_nengajo_title),
                color = palette.text,
                fontSize = 14.5.sp,
                lineHeight = 19.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = stringResource(AYMR.strings.winter_hub_nengajo_desc, editionMeta.nameRu, editionMeta.noteRu),
                color = palette.textMuted,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = palette.text.copy(alpha = 0.55f),
            modifier = Modifier.size(20.dp),
        )
    }
}

private data class RailItemSpec(
    val relic: WinterTreasuryRelic,
    val label: String,
    val icon: ImageVector,
    val active: Boolean,
    val locked: Boolean = false,
)

@Composable
private fun HubRelicRail(
    snapshot: WinterTreasurySnapshot,
    palette: WinterTreasuryPalette,
    isCompact: Boolean,
    onOpenRelic: (WinterTreasuryRelic) -> Unit,
) {
    val isRussian = isWinterRussianLocale()
    val nengajoLocked = snapshot.availabilityOf(WinterTreasuryRelic.NENGAJO).isLockedState()
    val themeLocked = snapshot.availabilityOf(WinterTreasuryRelic.THEME).isLockedState()
    val washiLocked = snapshot.availabilityOf(WinterTreasuryRelic.WASHI).isLockedState()
    val ringLocked = snapshot.availabilityOf(WinterTreasuryRelic.RING).isLockedState()
    val hatsuLocked = snapshot.availabilityOf(WinterTreasuryRelic.HATSUYOMI).isLockedState()
    val items = listOf(
        RailItemSpec(
            WinterTreasuryRelic.NENGAJO,
            stringResource(AYMR.strings.winter_relic_short_nengajo),
            if (nengajoLocked) Icons.Rounded.Lock else Icons.Outlined.Book,
            !nengajoLocked,
            locked = nengajoLocked,
        ),
        RailItemSpec(
            WinterTreasuryRelic.THEME,
            stringResource(AYMR.strings.winter_relic_short_theme),
            if (themeLocked) Icons.Rounded.Lock else Icons.Outlined.DarkMode,
            !themeLocked && snapshot.themeApplied,
            locked = themeLocked,
        ),
        RailItemSpec(
            WinterTreasuryRelic.WASHI,
            stringResource(AYMR.strings.winter_relic_short_washi),
            if (washiLocked) Icons.Rounded.Lock else Icons.Outlined.Lightbulb,
            !washiLocked && snapshot.washiApplied,
            locked = washiLocked,
        ),
        RailItemSpec(
            WinterTreasuryRelic.RING,
            stringResource(AYMR.strings.winter_relic_short_ring),
            if (ringLocked) Icons.Rounded.Lock else Icons.Outlined.RadioButtonChecked,
            !ringLocked && snapshot.ringEnabled,
            locked = ringLocked,
        ),
        RailItemSpec(
            WinterTreasuryRelic.HATSUYOMI,
            stringResource(AYMR.strings.winter_relic_short_hatsuyomi),
            when {
                hatsuLocked -> Icons.Rounded.Lock
                snapshot.hatsuyomiTitle.isNotBlank() -> Icons.AutoMirrored.Outlined.MenuBook
                else -> Icons.Outlined.Circle
            },
            !hatsuLocked && snapshot.hatsuyomiTitle.isNotBlank(),
            locked = hatsuLocked,
        ),
    )

    val outerShape = RoundedCornerShape(if (palette.isEInk) 12.dp else 16.dp)
    val railBg = when {
        palette.isEInk -> palette.surface
        palette.isAmoled -> Color(0xFF070908)
        palette.isDark -> Color(0xFF0E1311).copy(alpha = 0.82f)
        else -> Color(0xFFEAEAE2)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .winterOpticalRim(
                shape = outerShape,
                fillBrush = null,
                fillColor = railBg,
                rimTop = if (palette.isDark) Color.White.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.65f),
                rimMid = if (palette.isDark) Color.White.copy(alpha = 0.05f) else Color(0xFF161B18).copy(alpha = 0.08f),
                rimBot = if (palette.isDark) Color.White.copy(alpha = 0.01f) else Color(0xFF161B18).copy(alpha = 0.06f),
                isEInk = palette.isEInk,
                einkBorderColor = palette.einkBorder,
                borderWidth = if (palette.isEInk) 1.5.dp else 1.dp,
            )
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        items.forEach { item ->
            val innerShape = RoundedCornerShape(if (palette.isEInk) 8.dp else 12.dp)
            val activeBrush = when {
                !item.active || palette.isEInk -> null
                palette.isDark -> Brush.verticalGradient(
                    listOf(
                        palette.spruce.copy(alpha = 0.36f),
                        Color(0xFF1C4231).copy(alpha = 0.24f),
                    ),
                )
                else -> null
            }
            val activeColor = when {
                !item.active -> Color.Transparent
                palette.isEInk -> palette.einkBorder
                palette.isDark -> Color.Unspecified
                else -> Color.White
            }
            val contentColor = when {
                item.active && palette.isEInk -> palette.bg
                item.active -> palette.text
                item.locked && palette.isEInk -> Color(0xFF777777)
                item.locked -> palette.textMuted.copy(alpha = 0.50f)
                palette.isEInk -> Color(0xFF333333)
                else -> palette.textMuted
            }
            val barColor = when {
                palette.isEInk -> palette.bg
                palette.isDark -> palette.spruceHi
                else -> palette.spruce
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .then(
                        if (item.active && !palette.isEInk) {
                            Modifier.winterOpticalRim(
                                shape = innerShape,
                                fillBrush = activeBrush,
                                fillColor = activeColor,
                                rimTop = if (palette.isDark) {
                                    Color(0xFFC4F0DA).copy(alpha = 0.30f)
                                } else {
                                    Color.White.copy(alpha = 0.90f)
                                },
                                rimMid = if (palette.isDark) palette.spruce.copy(alpha = 0.14f) else Color.Transparent,
                                rimBot = Color.Transparent,
                                isEInk = false,
                                einkBorderColor = palette.einkBorder,
                                borderWidth = 1.dp,
                            )
                        } else if (item.active) {
                            Modifier
                                .clip(innerShape)
                                .background(activeColor)
                        } else {
                            Modifier.clip(innerShape)
                        },
                    )
                    .clickable { onOpenRelic(item.relic) }
                    .padding(horizontal = 1.dp, vertical = 6.dp)
                    .semantics {
                        role = Role.Button
                        contentDescription = item.label
                    },
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Icon(
                        imageVector = item.icon,
                        contentDescription = null,
                        tint = contentColor,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = item.label,
                        color = contentColor,
                        fontSize = if (isCompact) 9.5.sp else 10.sp,
                        fontWeight = if (item.active) FontWeight.SemiBold else FontWeight.Medium,
                        lineHeight = 11.sp,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Visible,
                    )
                }

                if (item.active) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .offset(y = 2.dp)
                            .size(width = 16.dp, height = 2.dp)
                            .background(barColor, CircleShape),
                    )
                }
            }
        }
    }
}

/**
 * Lightweight synthesized Furin chime for Act II's 3-tap snow globe secret.
 * Plays on Dispatchers.Default via AudioTrack, strictly respecting ringer mode and media volume.
 */
internal suspend fun playWinterFurinChime(
    context: Context,
    timbreId: String,
) = withContext(Dispatchers.Default) {
    runCatching {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return@runCatching
        if (am.ringerMode != AudioManager.RINGER_MODE_NORMAL) return@runCatching
        if (am.getStreamVolume(AudioManager.STREAM_MUSIC) <= 0) return@runCatching

        val sampleRate = 22_050
        val durationSec = 0.55
        val numSamples = (sampleRate * durationSec).toInt()
        val pcm = ShortArray(numSamples)
        val freqs: List<Triple<Double, Double, Double>> = when (timbreId) {
            "bell" -> listOf(
                Triple(523.25, 0.42, 4.2),
                Triple(1046.5, 0.24, 5.8),
                Triple(1567.98, 0.14, 7.6),
            )
            "hearth" -> listOf(
                Triple(329.63, 0.36, 4.8),
                Triple(440.0, 0.28, 5.5),
                Triple(659.25, 0.18, 6.8),
            )
            else -> listOf( // crystal
                Triple(1318.5, 0.32, 5.4),
                Triple(1975.5, 0.22, 6.6),
                Triple(2637.0, 0.14, 8.2),
            )
        }
        for (i in 0 until numSamples) {
            val t = i.toDouble() / sampleRate
            val attack = (t / 0.008).coerceIn(0.0, 1.0)
            var sample = 0.0
            for ((f, amp, decay) in freqs) {
                sample += sin(2.0 * PI * f * t) * amp * exp(-decay * t)
            }
            val scaled = (sample * attack * 0.45 * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            pcm[i] = scaled.toShort()
        }
        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        )
        val byteLen = pcm.size * 2
        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build(),
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build(),
            )
            .setBufferSizeInBytes(maxOf(minBuf, byteLen))
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()
        try {
            track.write(pcm, 0, pcm.size)
            track.play()
            delay(620L)
        } finally {
            runCatching { track.stop() }
            runCatching { track.release() }
        }
    }
}

private data class SecretTrophyTileModel(
    val trophy: WinterSecretTrophy,
    val title: String,
    val sub: String,
    val clue: String,
    val drawableRes: Int,
    val isIconFit: Boolean = false,
    val isKotatsuPreview: Boolean = false,
    val unlocked: Boolean,
    val active: Boolean,
)

@Composable
private fun HubSecretTrophiesShelf(
    snapshot: WinterTreasurySnapshot,
    palette: WinterTreasuryPalette,
    onOpenTrophy: (WinterSecretTrophy) -> Unit,
) {
    val isRussian = isWinterRussianLocale()
    val chimeSub = when (snapshot.secretChimeTimbre) {
        WinterChimeTimbre.BELL.id -> stringResource(AYMR.strings.winter_chime_bell)
        WinterChimeTimbre.HEARTH.id -> stringResource(AYMR.strings.winter_chime_hearth)
        else -> stringResource(AYMR.strings.winter_chime_crystal)
    }
    val tiles = listOf(
        SecretTrophyTileModel(
            trophy = WinterSecretTrophy.KOTATSU,
            title = stringResource(AYMR.strings.winter_trophy_kotatsu_title),
            sub = stringResource(AYMR.strings.winter_trophy_kotatsu_sub),
            clue = stringResource(AYMR.strings.winter_trophy_kotatsu_clue),
            drawableRes = R.drawable.winter_kotatsu_manga_preview,
            isKotatsuPreview = true,
            unlocked = snapshot.kotatsuPresetUnlocked,
            active = snapshot.kotatsuPresetEnabled,
        ),
        SecretTrophyTileModel(
            trophy = WinterSecretTrophy.ICON_2027,
            title = stringResource(AYMR.strings.winter_trophy_icon2027_title),
            sub = stringResource(AYMR.strings.winter_trophy_icon2027_sub),
            clue = stringResource(AYMR.strings.winter_trophy_icon2027_clue),
            drawableRes = R.drawable.ic_launcher_winter_2027_fg,
            isIconFit = true,
            unlocked = snapshot.hearthPreserved,
            active = snapshot.launcherIconEnabled,
        ),
        SecretTrophyTileModel(
            trophy = WinterSecretTrophy.AURORA_SKY,
            title = stringResource(AYMR.strings.winter_trophy_aurora_title),
            sub = stringResource(AYMR.strings.winter_trophy_aurora_sub),
            clue = stringResource(AYMR.strings.winter_trophy_aurora_clue),
            drawableRes = R.drawable.winter_treasury_stage_bg_aurora,
            unlocked = snapshot.auroraSkyUnlocked,
            active = snapshot.auroraSkyEnabled,
        ),
        SecretTrophyTileModel(
            trophy = WinterSecretTrophy.FURIN_CHIME,
            title = stringResource(AYMR.strings.winter_trophy_chime_title),
            sub = stringResource(AYMR.strings.winter_trophy_chime_sub, chimeSub),
            clue = stringResource(AYMR.strings.winter_trophy_chime_clue),
            drawableRes = R.drawable.winter_furin_chime_trophy,
            unlocked = snapshot.secretChimeUnlocked,
            active = snapshot.secretChimeUnlocked,
        ),
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 2.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(AYMR.strings.winter_hub_trophies_title),
                color = palette.text,
                fontFamily = FontFamily.Serif,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = stringResource(AYMR.strings.winter_m_hub_004, (snapshot.unlockedTrophyCount).toString()),
                color = if (palette.isEInk) palette.text else palette.brassMuted,
                style = TextStyle(
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum",
                ),
            )
        }
        for (row in tiles.chunked(2)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                for (tile in row) {
                    SecretTrophyCard(
                        tile = tile,
                        palette = palette,
                        onClick = { onOpenTrophy(tile.trophy) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun SecretTrophyCard(
    tile: SecretTrophyTileModel,
    palette: WinterTreasuryPalette,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isRussian = isWinterRussianLocale()
    val cardShape = RoundedCornerShape(16.dp)
    val cardBg = when {
        palette.isEInk -> palette.surface
        palette.isDark -> Color(0xFF161E1C).copy(alpha = 0.86f)
        else -> Color.White.copy(alpha = 0.88f)
    }
    Box(
        modifier = modifier
            .clip(cardShape)
            .background(cardBg, cardShape)
            .then(
                if (palette.isEInk) {
                    Modifier.border(1.5.dp, palette.einkBorder, cardShape)
                } else {
                    Modifier
                },
            )
            .clickable(enabled = tile.unlocked, onClick = onClick)
            .padding(10.dp)
            .graphicsLayer { alpha = if (tile.unlocked) 1f else 0.72f },
    ) {
        if (tile.unlocked && tile.active) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(6.dp)
                    .background(
                        color = if (palette.isEInk) palette.einkBorder else Color(0xFF46C49D),
                        shape = CircleShape,
                    ),
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(
                        if (tile.unlocked) {
                            Color(0xFF141B1A)
                        } else if (palette.isEInk) {
                            palette.bg
                        } else {
                            palette.text.copy(alpha = 0.06f)
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                if (tile.unlocked) {
                    Image(
                        painter = painterResource(tile.drawableRes),
                        contentDescription = tile.title,
                        contentScale = if (tile.isIconFit) ContentScale.Fit else ContentScale.Crop,
                        colorFilter = if (palette.isEInk) EInkGrayscaleFilter else null,
                        modifier = if (tile.isIconFit) Modifier.size(32.dp) else Modifier.fillMaxSize(),
                    )
                    if (tile.isKotatsuPreview && tile.active && !palette.isEInk) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            drawRect(color = Color(0xFFEFD7B4), blendMode = BlendMode.Multiply)
                        }
                    }
                } else {
                    Text(
                        text = "冬",
                        color = palette.textMuted,
                        fontFamily = FontFamily.Serif,
                        fontSize = 16.sp,
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (tile.unlocked) tile.title else stringResource(AYMR.strings.winter_hub_trophy_sealed),
                    color = palette.text,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = if (tile.unlocked) tile.sub else tile.clue,
                    color = palette.textMuted,
                    fontSize = 10.sp,
                    lineHeight = 13.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
