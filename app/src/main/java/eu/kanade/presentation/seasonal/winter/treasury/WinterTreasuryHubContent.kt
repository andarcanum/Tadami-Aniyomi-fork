package eu.kanade.presentation.seasonal.winter.treasury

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
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.RadioButtonChecked
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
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
import eu.kanade.presentation.seasonal.winter.WinterCrystalArchetype
import eu.kanade.presentation.seasonal.winter.drawCrystalSprite
import eu.kanade.presentation.seasonal.winter.isWinterRussianLocale
import kotlin.math.PI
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
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = horizontalPadding)
                .padding(top = 10.dp, bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(if (isCompact) 10.dp else 14.dp),
        ) {
            HubHeader(
                editionName = editionMeta.nameRu,
                ringDrawableRes = editionMeta.ringDrawableRes,
                profileAvatarUrl = snapshot.profileAvatarUrl,
                ringEnabled = snapshot.ringEnabled,
                palette = palette,
                onBack = onBack,
                onAvatarClick = { onOpenRelic(WinterTreasuryRelic.RING) },
            )

            // Sculptural Snow Globe + Engraved Pedestal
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
                    text = if (isRussian) "Зимний очаг" else "Winter Hearth",
                    color = palette.text,
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 32.sp,
                    lineHeight = 34.sp,
                    letterSpacing = (-0.5).sp,
                )
                Text(
                    text = if (isRussian) {
                        "Пять памятных наград внутри живого новогоднего шара"
                    } else {
                        "Five keepsake rewards inside a living snow\u00A0globe"
                    },
                    color = palette.textMuted,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.widthIn(max = 264.dp),
                )
                Spacer(modifier = Modifier.height(4.dp))
                HubPrimaryCtaButton(
                    text = if (isRussian) "Открыть сцену" else "Enter globe",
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
                        text = if (isRussian) "Коллекция выпуска" else "Issue collection",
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
                            withStyle(SpanStyle(color = countColor, fontWeight = FontWeight.SemiBold)) {
                                append(snapshot.activeCount.toString())
                            }
                            withStyle(SpanStyle(color = palette.textMuted, fontWeight = FontWeight.Medium)) {
                                append(if (isRussian) " из 5 активны" else " of 5 active")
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

                // Unified segmented 5-relic spatial rail
                HubRelicRail(
                    snapshot = snapshot,
                    palette = palette,
                    isCompact = isCompact,
                    onOpenRelic = onOpenRelic,
                )

                Text(
                    text = if (isRussian) {
                        "Закреплено за профилем · издание «${editionMeta.nameRu}»"
                    } else {
                        "Bound to your profile · ${editionMeta.nameRu} edition"
                    },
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
            horizontalArrangement = Arrangement.spacedBy(10.dp),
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
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onBack)
                    .semantics {
                        role = Role.Button
                        contentDescription = if (isRussian) "Назад в Сокровищницу" else "Back to Treasury"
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
                    text = if (isRussian) "Зимний выпуск" else "Winter Issue",
                    color = palette.text,
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 27.sp,
                    lineHeight = 29.sp,
                    letterSpacing = (-0.4).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AutoAwesome,
                        contentDescription = null,
                        tint = if (palette.isEInk) palette.text else palette.brassMuted,
                        modifier = Modifier.size(13.dp),
                    )
                    Text(
                        text = if (isRussian) "Сокровища · $editionName" else "Treasury · $editionName",
                        color = palette.textMuted,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .size(62.dp)
                .clip(CircleShape)
                .clickable(onClick = onAvatarClick)
                .semantics {
                    role = Role.Button
                    contentDescription = if (isRussian) {
                        "Открыть предпросмотр ободка аватара"
                    } else {
                        "Preview avatar wreath"
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            WinterFiligreeAvatar(
                size = 60.dp,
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
    val photoSize = size * 0.66f
    val imageFilter = if (palette.isEInk) EInkGrayscaleFilter else null
    val model = avatarUrl?.takeIf { it.isNotBlank() }

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center,
    ) {
        if (showHalo && ringEnabled && !palette.isEInk) {
            val haloAlpha = if (palette.isAmoled) 0.34f else if (palette.isDark) 0.56f else 0.28f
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
            val avatarDesc = if (isWinterRussianLocale()) "Аватар читателя" else "Reader avatar"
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
                snowTick++
            }
        }
    }

    val domeClipPath = remember { Path() }
    val isRussian = isWinterRussianLocale()

    Box(
        modifier = Modifier
            .height(globeHeight + 10.dp * scale)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            )
            .semantics {
                role = Role.Button
                contentDescription = if (isRussian) {
                    "Открыть интерактивную сцену Зимний очаг"
                } else {
                    "Open interactive Winter Hearth scene"
                }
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
                                    .copy(alpha = if (palette.isAmoled) 0.14f else if (palette.isDark) 0.24f else 0.14f),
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
                        val sway = if (palette.isEInk) 0f else sin(snowTime * 0.9f + f.phase) * domeDiameter * 0.020f
                        val px = (domeLeft + f.x * domeDiameter + sway).coerceIn(domeLeft, domeLeft + domeDiameter)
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
                }
            }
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
                contentDescription = if (isRussian) {
                    "Открыть коллекцию Нэнгадзё 2027"
                } else {
                    "Open Nengajō 2027 collection"
                }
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
                text = if (isRussian) "Открытка Нэнгадзё 2027" else "Nengajō 2027 postcard",
                color = palette.text,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = if (isRussian) {
                    "${editionMeta.nameRu} · ${editionMeta.noteRu}. Нажмите, чтобы покрутить в\u00A03D."
                } else {
                    "${editionMeta.nameRu} · ${editionMeta.noteRu}. Tap to view in\u00A03D."
                },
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
            if (isRussian) "Нэнгадзё" else "Nengajō",
            if (nengajoLocked) Icons.Rounded.Lock else Icons.Outlined.Book,
            !nengajoLocked,
            locked = nengajoLocked,
        ),
        RailItemSpec(
            WinterTreasuryRelic.THEME,
            if (isRussian) "Тема" else "Theme",
            if (themeLocked) Icons.Rounded.Lock else Icons.Outlined.DarkMode,
            !themeLocked && snapshot.themeApplied,
            locked = themeLocked,
        ),
        RailItemSpec(
            WinterTreasuryRelic.WASHI,
            if (isRussian) "Васи" else "Washi",
            if (washiLocked) Icons.Rounded.Lock else Icons.Outlined.Lightbulb,
            !washiLocked && snapshot.washiApplied,
            locked = washiLocked,
        ),
        RailItemSpec(
            WinterTreasuryRelic.RING,
            if (isRussian) "Ободок" else "Wreath",
            if (ringLocked) Icons.Rounded.Lock else Icons.Outlined.RadioButtonChecked,
            !ringLocked && snapshot.ringEnabled,
            locked = ringLocked,
        ),
        RailItemSpec(
            WinterTreasuryRelic.HATSUYOMI,
            if (isRussian) "Чтение" else "Read",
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
                                rimTop = if (palette.isDark) Color(0xFFC4F0DA).copy(alpha = 0.30f) else Color.White.copy(alpha = 0.90f),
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
