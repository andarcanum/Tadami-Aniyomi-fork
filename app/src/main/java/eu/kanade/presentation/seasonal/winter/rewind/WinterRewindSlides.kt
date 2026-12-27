package eu.kanade.presentation.seasonal.winter.rewind

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.MailOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil3.compose.AsyncImage
import com.tadami.aurora.R
import eu.kanade.presentation.seasonal.winter.isWinterRussianLocale
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.i18n.stringResource
import java.util.Locale
import kotlin.math.roundToInt

private val GrayscaleFilter: ColorFilter = ColorFilter.colorMatrix(
    ColorMatrix().apply { setToSaturation(0f) },
)

@Composable
private fun rememberHeroDrawableRes(palette: WinterRewindPalette): Int =
    if (palette.isLight || palette.isEInk) {
        R.drawable.winter_rewind_jump_spread
    } else {
        R.drawable.winter_rewind_yorknew_eyes
    }

private fun extractMonogram(title: String?): String {
    val words = title.orEmpty()
        .trim()
        .split(Regex("[\\s·:!?«»\"'()\\-—]+"))
        .filter { it.any(Char::isLetterOrDigit) }
    return when {
        words.isEmpty() -> "TD"
        words.size == 1 -> words[0].take(2).uppercase(Locale.ROOT)
        else -> "${words[0].first()}${words[1].first()}".uppercase(Locale.ROOT)
    }
}

@Composable
private fun CoverOrFallbackImage(
    model: Any?,
    fallbackRes: Int,
    palette: WinterRewindPalette,
    contentDescription: String? = null,
    alignment: Alignment = Alignment.Center,
    titleForFallback: String? = null,
    mediaKey: WinterRewindMediaKey? = null,
    modifier: Modifier = Modifier,
) {
    val cleanModel = when (model) {
        is String -> model.takeIf { it.isNotBlank() }
        else -> model
    }
    var loadFailed by remember(cleanModel) { mutableStateOf(false) }
    if (!titleForFallback.isNullOrBlank() && (cleanModel == null || loadFailed)) {
        val accent = mediaKey?.let { resolveRewindMediaAccent(it, palette) } ?: palette.gold
        val bg = if (palette.isEInk) palette.surface else palette.tileBg
        val fg = if (palette.isEInk) palette.text else accent
        Box(
            modifier = modifier.background(bg),
            contentAlignment = Alignment.Center,
        ) {
            if (!palette.isEInk) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.linearGradient(
                                listOf(accent.copy(alpha = 0.22f), Color.Transparent),
                            ),
                        ),
                )
            }
            Text(
                text = extractMonogram(titleForFallback),
                color = fg,
                fontSize = 18.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 1.sp,
                maxLines = 1,
            )
        }
        return
    }
    AsyncImage(
        model = cleanModel ?: fallbackRes,
        placeholder = if (titleForFallback.isNullOrBlank()) painterResource(fallbackRes) else null,
        error = if (titleForFallback.isNullOrBlank()) painterResource(fallbackRes) else null,
        onError = { loadFailed = true },
        contentDescription = contentDescription,
        contentScale = ContentScale.Crop,
        alignment = alignment,
        colorFilter = if (palette.isEInkMono) GrayscaleFilter else null,
        modifier = modifier,
    )
}

@Composable
fun WinterRewindCoverSlide(
    snapshot: WinterRewindSnapshot,
    rank: WinterRewindRankInfo,
    rankLabels: WinterRewindRankLabels,
    palette: WinterRewindPalette,
    isActivePage: Boolean = true,
    pageOffsetProvider: () -> Float = { 0f },
    reduceMotion: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val isRu = isWinterRussianLocale()
    val heroRes = rememberHeroDrawableRes(palette)
    val fanFallback = heroRes
    val topCoverModels = remember(snapshot.top5) {
        listOf(
            snapshot.top5.getOrNull(1)?.toCoilCoverModel(),
            snapshot.top5.getOrNull(0)?.toCoilCoverModel(),
            snapshot.top5.getOrNull(2)?.toCoilCoverModel(),
        )
    }
    var poppedCard by remember { mutableIntStateOf(-1) }
    LaunchedEffect(poppedCard) {
        if (poppedCard >= 0) {
            delay(420L)
            poppedCard = -1
        }
    }

    val displayedHours = rememberAnimatedInt(
        target = if (snapshot.isNewbie) 0 else snapshot.hoursCount,
        isActive = isActivePage,
        reduceMotion = reduceMotion || palette.isEInk,
        delayMs = 140L,
    )
    val displayedDays = rememberAnimatedInt(
        target = snapshot.activeDays,
        isActive = isActivePage,
        reduceMotion = reduceMotion || palette.isEInk,
        delayMs = 240L,
    )
    val displayedTitles = rememberAnimatedInt(
        target = snapshot.titlesCount,
        isActive = isActivePage,
        reduceMotion = reduceMotion || palette.isEInk,
        delayMs = 280L,
    )
    val displayedUnits = rememberAnimatedInt(
        target = snapshot.unitsCount,
        isActive = isActivePage,
        reduceMotion = reduceMotion || palette.isEInk,
        delayMs = 320L,
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(bottom = 4.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .rewindCascade(0, isActivePage, reduceMotion),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(AYMR.strings.winter_rewind_eyebrow).uppercase(),
                color = palette.crimsonFg,
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 1.sp,
            )
            Text(
                text = if (snapshot.isNewbie) {
                    stringResource(AYMR.strings.winter_rewind_prologue)
                } else {
                    "${rankLabels.badge} · ${snapshot.year}"
                },
                color = if (palette.isEInk) palette.text else palette.gold,
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 1.sp,
            )
        }

        // Borderless hero visual smoothly fading into the living backdrop + breathing 3-cover collector fan
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .rewindCascade(1, isActivePage, reduceMotion)
                .rewindParallax(pageOffsetProvider, factor = 0.22f, reduceMotion = reduceMotion),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(244.dp)
                    .clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp))
                    .then(
                        if (palette.isEInk) {
                            Modifier.border(1.5.dp, palette.cardBorder, RoundedCornerShape(12.dp))
                        } else {
                            Modifier
                        },
                    ),
            ) {
                Image(
                    painter = painterResource(heroRes),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    colorFilter = if (palette.isEInkMono) GrayscaleFilter else null,
                    modifier = Modifier
                        .fillMaxSize()
                        .then(
                            if (palette.isEInk) {
                                Modifier
                            } else {
                                Modifier
                                    .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                                    .drawWithContent {
                                        drawContent()
                                        drawRect(
                                            brush = Brush.verticalGradient(
                                                0.0f to Color.Black,
                                                0.52f to Color.Black,
                                                0.82f to Color.Black.copy(alpha = 0.25f),
                                                1.0f to Color.Transparent,
                                            ),
                                            blendMode = BlendMode.DstIn,
                                        )
                                    }
                            },
                        ),
                )
                if (snapshot.nickname.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(start = 12.dp, top = 12.dp)
                            .background(palette.nickBadgeBg, RoundedCornerShape(4.dp))
                            .border(
                                if (palette.isEInk) 1.5.dp else 1.dp,
                                palette.cardFrameBorder,
                                RoundedCornerShape(4.dp),
                            )
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = snapshot.nickname,
                            color = palette.nickBadgeFg,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Black,
                            maxLines = 1,
                        )
                    }
                }
            }

            // Overlapped 3-cover fan with staggered breathing float + tap-to-pop + shimmer on #1
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(top = if (palette.isEInk) 202.dp else 188.dp),
                horizontalArrangement = Arrangement.spacedBy((-14).dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                FanCoverCard(
                    coverModel = topCoverModels[0],
                    fallbackRes = fanFallback,
                    palette = palette,
                    isCenter = false,
                    reduceMotion = reduceMotion,
                    floatPhaseRad = 0f,
                    isPopped = poppedCard == 0,
                    onClick = { poppedCard = 0 },
                    modifier = Modifier
                        .zIndex(if (poppedCard == 0) 5f else 1f)
                        .graphicsLayer {
                            if (!palette.isEInk) {
                                rotationZ = -6f
                                translationY = 8.dp.toPx()
                            }
                        },
                )
                FanCoverCard(
                    coverModel = topCoverModels[1],
                    fallbackRes = fanFallback,
                    palette = palette,
                    isCenter = true,
                    reduceMotion = reduceMotion,
                    floatPhaseRad = 1.8f,
                    isPopped = poppedCard == 1,
                    onClick = { poppedCard = 1 },
                    modifier = Modifier.zIndex(if (poppedCard == 1) 6f else 3f),
                )
                FanCoverCard(
                    coverModel = topCoverModels[2],
                    fallbackRes = fanFallback,
                    palette = palette,
                    isCenter = false,
                    reduceMotion = reduceMotion,
                    floatPhaseRad = 3.4f,
                    isPopped = poppedCard == 2,
                    onClick = { poppedCard = 2 },
                    modifier = Modifier
                        .zIndex(if (poppedCard == 2) 5f else 2f)
                        .graphicsLayer {
                            if (!palette.isEInk) {
                                rotationZ = 6f
                                translationY = 8.dp.toPx()
                            }
                        },
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 4.dp)
                .rewindCascade(2, isActivePage, reduceMotion),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (snapshot.isNewbie) {
                Text(
                    text = stringResource(AYMR.strings.winter_rewind_newbie_title, snapshot.year + 1),
                    color = palette.text,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Black,
                    textAlign = TextAlign.Center,
                )
                Box(
                    modifier = Modifier
                        .width(72.dp)
                        .height(2.dp)
                        .background(if (palette.isEInk) palette.text else palette.gold, CircleShape),
                )
                Text(
                    text = stringResource(AYMR.strings.winter_rewind_newbie_thesis),
                    color = palette.textMuted,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                ) {
                    OpenMetricCell(
                        value = displayedTitles.toString(),
                        label = stringResource(AYMR.strings.winter_rewind_newbie_planned),
                        palette = palette,
                        showEndDivider = true,
                        modifier = Modifier.weight(1f),
                    )
                    OpenMetricCell(
                        value = stringResource(AYMR.strings.winter_rewind_newbie_nengajo_date),
                        label = stringResource(AYMR.strings.winter_rewind_newbie_nengajo_sub),
                        palette = palette,
                        showEndDivider = false,
                        modifier = Modifier.weight(1f),
                    )
                }
            } else {
                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(
                        text = displayedHours.toString(),
                        color = palette.text,
                        fontSize = 56.sp,
                        fontWeight = FontWeight.Black,
                        lineHeight = 52.sp,
                        letterSpacing = (-2).sp,
                    )
                    Text(
                        text = stringResource(AYMR.strings.winter_rewind_cover_unit_h),
                        color = if (palette.isEInk) palette.text else palette.crimsonFg,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Black,
                        modifier = Modifier.padding(bottom = 6.dp),
                    )
                }
                Box(
                    modifier = Modifier
                        .width(72.dp)
                        .height(2.dp)
                        .background(if (palette.isEInk) palette.text else palette.gold, CircleShape),
                )
                Text(
                    text = stringResource(AYMR.strings.winter_rewind_cover_thesis),
                    color = palette.textMuted,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(palette.hairline),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp),
                ) {
                    OpenMetricCell(
                        value = formatRewindInt(displayedDays, isRu),
                        label = stringResource(AYMR.strings.winter_rewind_cover_days),
                        palette = palette,
                        showEndDivider = true,
                        modifier = Modifier.weight(1f),
                    )
                    OpenMetricCell(
                        value = formatRewindInt(displayedTitles, isRu),
                        label = stringResource(AYMR.strings.winter_rewind_cover_titles),
                        palette = palette,
                        showEndDivider = true,
                        modifier = Modifier.weight(1f),
                    )
                    OpenMetricCell(
                        value = formatRewindInt(displayedUnits, isRu),
                        label = stringResource(AYMR.strings.winter_rewind_cover_units),
                        palette = palette,
                        showEndDivider = false,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun FanCoverCard(
    coverModel: Any?,
    fallbackRes: Int,
    palette: WinterRewindPalette,
    isCenter: Boolean,
    reduceMotion: Boolean,
    floatPhaseRad: Float,
    isPopped: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val w = if (isCenter) 102.dp else 84.dp
    val h = if (isCenter) 144.dp else 118.dp
    val shape = RoundedCornerShape(10.dp)
    val outerBorder = when {
        palette.isEInk && isCenter -> 2.5.dp
        palette.isEInk -> 2.dp
        isCenter -> 1.5.dp
        else -> 1.dp
    }
    val popLift = remember { Animatable(0f) }
    LaunchedEffect(isPopped, reduceMotion) {
        if (!reduceMotion) {
            popLift.animateTo(
                targetValue = if (isPopped) -12f else 0f,
                animationSpec = spring(dampingRatio = 0.58f, stiffness = Spring.StiffnessMediumLow),
            )
        }
    }
    Box(
        modifier = modifier
            .rewindBreathingFloat(
                enabled = !palette.isEInk && !reduceMotion,
                phaseOffsetRad = floatPhaseRad,
                amplitudeDp = 3.dp,
                durationMs = if (isCenter) 3400 else 4100,
            )
            .graphicsLayer { translationY += popLift.value.dp.toPx() }
            .rewindTactilePress(
                reduceMotion = reduceMotion,
                rimFlashColor = if (isCenter) palette.gold else palette.text,
                onClick = onClick,
            )
            .width(w)
            .height(h)
            .background(palette.haloRing, shape)
            .padding(if (palette.isLight || palette.isEInk) 2.dp else 0.dp)
            .clip(shape)
            .background(palette.tileBg, shape)
            .border(
                outerBorder,
                if (isCenter && !palette.isLight && !palette.isEInk) palette.gold else palette.cardBorder,
                shape,
            )
            .rewindSpecularSweep(
                enabled = isCenter && !palette.isEInk && !reduceMotion,
                tint = palette.licensePaper.copy(alpha = 0.36f),
                periodMs = 4500,
            ),
    ) {
        CoverOrFallbackImage(
            model = coverModel,
            fallbackRes = fallbackRes,
            palette = palette,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Composable
private fun OpenMetricCell(
    value: String,
    label: String,
    palette: WinterRewindPalette,
    showEndDivider: Boolean,
    modifier: Modifier = Modifier,
) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = value,
                color = palette.text,
                fontSize = 18.sp,
                fontWeight = FontWeight.Black,
                maxLines = 1,
            )
            Text(
                text = label,
                color = palette.textMuted,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (showEndDivider) {
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(28.dp)
                    .background(palette.hairline),
            )
        }
    }
}

@Composable
fun WinterRewindSpecializationSlide(
    snapshot: WinterRewindSnapshot,
    palette: WinterRewindPalette,
    isActivePage: Boolean = true,
    pageOffsetProvider: () -> Float = { 0f },
    reduceMotion: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val isRu = isWinterRussianLocale()
    val (specTitle, specNote) = specializationCopy(snapshot)
    val shares = snapshot.mediaShares
    val ratioTag = if (shares.size >= 3) "3/3" else "${shares.size.coerceAtLeast(1)}/3"
    val fallbackRes = rememberHeroDrawableRes(palette)

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(bottom = 6.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(
            modifier = Modifier.rewindCascade(0, isActivePage, reduceMotion),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = stringResource(AYMR.strings.winter_rewind_spec_eyebrow, ratioTag).uppercase(),
                color = palette.crimsonFg,
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 1.sp,
            )
            Text(
                text = specTitle,
                color = palette.text,
                fontSize = 26.sp,
                fontWeight = FontWeight.Black,
                lineHeight = 28.sp,
                letterSpacing = (-0.8).sp,
            )
            Text(
                text = stringResource(
                    AYMR.strings.winter_rewind_spec_lead,
                    formatRewindInt(snapshot.unitsCount, isRu),
                ),
                color = palette.textMuted,
                fontSize = 13.sp,
            )
        }

        if (shares.size == 1) {
            val solo = shares.first()
            val accent = resolveRewindMediaAccent(solo.key, palette)
            val soloCoverModel = remember(solo) { solo.toCoilCoverModel() }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .rewindCascade(1, isActivePage, reduceMotion)
                    .rewindParallax(pageOffsetProvider, factor = 0.22f, reduceMotion = reduceMotion),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(148.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .border(1.dp, palette.cardBorder, RoundedCornerShape(12.dp))
                        .rewindSpecularSweep(
                            enabled = !palette.isEInk && !reduceMotion,
                            tint = palette.licensePaper.copy(alpha = 0.30f),
                        ),
                ) {
                    CoverOrFallbackImage(
                        model = solo.bannerUrl ?: soloCoverModel,
                        fallbackRes = fallbackRes,
                        palette = palette,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = stringResource(AYMR.strings.winter_rewind_spec_solo_100).uppercase(),
                            color = if (palette.isEInk) palette.text else palette.gold,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        Text(
                            text = mediaUnitLabel(solo.key, solo.count),
                            color = palette.text,
                            fontSize = 36.sp,
                            fontWeight = FontWeight.Black,
                        )
                    }
                    CoverOrFallbackImage(
                        model = soloCoverModel,
                        fallbackRes = fallbackRes,
                        palette = palette,
                        modifier = Modifier
                            .width(82.dp)
                            .height(120.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .border(1.dp, palette.cardBorder, RoundedCornerShape(10.dp)),
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(CircleShape)
                        .background(accent),
                )
                Row(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(AYMR.strings.winter_rewind_unit_hours, solo.hours),
                            color = palette.text,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Black,
                        )
                        Text(
                            text = stringResource(AYMR.strings.winter_rewind_spec_solo_hours),
                            color = palette.textMuted,
                            fontSize = 12.sp,
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(AYMR.strings.winter_rewind_unit_days, snapshot.longestStreak),
                            color = palette.text,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Black,
                        )
                        Text(
                            text = stringResource(AYMR.strings.winter_rewind_spec_solo_streak),
                            color = palette.textMuted,
                            fontSize = 12.sp,
                        )
                    }
                }
            }
        } else {
            val hero = shares.first()
            val rest = shares.drop(1)
            val hasTinySibling = shares.size > 1 && shares.any { it.count > 0 && it.pct <= 0 }
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SpecializationHeroCard(
                    share = hero,
                    fallbackRes = fallbackRes,
                    palette = palette,
                    isActivePage = isActivePage,
                    reduceMotion = reduceMotion,
                    hasSubOnePercentSibling = hasTinySibling,
                    modifier = Modifier
                        .rewindCascade(1, isActivePage, reduceMotion)
                        .rewindParallax(pageOffsetProvider, factor = 0.22f, reduceMotion = reduceMotion),
                )
                if (rest.size >= 2) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .rewindCascade(2, isActivePage, reduceMotion),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        SpecializationCompactCard(
                            share = rest[0],
                            fallbackRes = fallbackRes,
                            palette = palette,
                            reduceMotion = reduceMotion,
                            modifier = Modifier.weight(1f),
                        )
                        SpecializationCompactCard(
                            share = rest[1],
                            fallbackRes = fallbackRes,
                            palette = palette,
                            reduceMotion = reduceMotion,
                            modifier = Modifier.weight(1f),
                        )
                    }
                } else if (rest.size == 1) {
                    val secondary = rest[0]
                    val isCompactSecondary = secondary.pct < 2 ||
                        (secondary.bannerUrl.isNullOrBlank() && secondary.coverUrl.isNullOrBlank())
                    if (isCompactSecondary) {
                        SpecializationCompactRow(
                            share = secondary,
                            fallbackRes = fallbackRes,
                            palette = palette,
                            reduceMotion = reduceMotion,
                            modifier = Modifier.rewindCascade(2, isActivePage, reduceMotion),
                        )
                    } else {
                        SpecializationHeroCard(
                            share = secondary,
                            fallbackRes = fallbackRes,
                            palette = palette,
                            compactHeight = true,
                            isActivePage = isActivePage,
                            reduceMotion = reduceMotion,
                            modifier = Modifier.rewindCascade(2, isActivePage, reduceMotion),
                        )
                    }
                }
            }
        }

        Text(
            text = specNote,
            color = palette.textMuted,
            fontSize = 13.sp,
            maxLines = 2,
            modifier = Modifier.rewindCascade(3, isActivePage, reduceMotion),
        )
    }
}

@Composable
private fun SpecializationHeroCard(
    share: WinterRewindMediaShare,
    fallbackRes: Int,
    palette: WinterRewindPalette,
    compactHeight: Boolean = false,
    isActivePage: Boolean = true,
    reduceMotion: Boolean = false,
    hasSubOnePercentSibling: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val accent = resolveRewindMediaAccent(share.key, palette)
    val shape = RoundedCornerShape(12.dp)
    val coverModel = remember(share) { share.toCoilCoverModel() }
    val barFraction = when {
        share.pct > 0 -> (share.pct / 100f).coerceIn(0.02f, 1f)
        share.count > 0 -> 0.01f
        else -> 0f
    }
    val pctTarget = if (share.pct >= 100 && hasSubOnePercentSibling) 99 else share.pct
    val pctLabel = when {
        share.count > 0 && share.pct <= 0 -> "<1%"
        else -> "${rememberAnimatedInt(
            target = pctTarget,
            isActive = isActivePage,
            reduceMotion = reduceMotion || palette.isEInk,
            delayMs = 160L,
        )}%"
    }
    val barProgress = remember(share.pct, palette.isEInk) { Animatable(if (palette.isEInk) 1f else 0f) }
    LaunchedEffect(share.pct, isActivePage, palette.isEInk, reduceMotion) {
        if (palette.isEInk || reduceMotion) {
            barProgress.snapTo(1f)
        } else if (isActivePage) {
            barProgress.snapTo(0f)
            delay(180L)
            barProgress.animateTo(1f, spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow))
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .rewindTactilePress(reduceMotion = reduceMotion, rimFlashColor = accent, onClick = {})
            .clip(shape)
            .background(palette.surface, shape)
            .border(1.dp, palette.cardBorder, shape),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (compactHeight) 104.dp else 132.dp)
                .rewindSpecularSweep(
                    enabled = !compactHeight && !palette.isEInk && !reduceMotion,
                    tint = palette.licensePaper.copy(alpha = 0.24f),
                    periodMs = 4900,
                ),
        ) {
            CoverOrFallbackImage(
                model = share.bannerUrl ?: coverModel,
                fallbackRes = fallbackRes,
                palette = palette,
                alignment = Alignment.TopCenter,
                titleForFallback = share.topTitle.ifBlank { mediaLabel(share.key) },
                mediaKey = share.key,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(palette.heroBandBg)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = mediaLabel(share.key),
                            color = palette.text,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Black,
                            maxLines = 1,
                        )
                        Text(
                            text = share.key.jpLabel,
                            color = palette.gold,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                        )
                    }
                    Text(
                        text = "${mediaUnitLabel(
                            share.key,
                            share.count,
                        )} · ${stringResource(AYMR.strings.winter_rewind_unit_hours, share.hours)}",
                        color = palette.textMuted,
                        fontSize = 12.sp,
                        maxLines = 1,
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = pctLabel,
                    color = palette.text,
                    fontSize = if (pctLabel == "<1%") 30.sp else 38.sp,
                    fontWeight = FontWeight.Black,
                    lineHeight = 38.sp,
                )
            }
            if (share.topTitle.isNotBlank()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .background(accent, CircleShape),
                    )
                    Text(
                        text = stringResource(AYMR.strings.winter_rewind_spec_your_no1, share.topTitle),
                        color = palette.textMuted,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(CircleShape)
                    .background(palette.progressInactive),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction = barFraction)
                        .fillMaxHeight()
                        .graphicsLayer {
                            transformOrigin = TransformOrigin(0f, 0.5f)
                            scaleX = barProgress.value
                        }
                        .background(accent, CircleShape),
                )
            }
        }
    }
}

@Composable
private fun SpecializationCompactRow(
    share: WinterRewindMediaShare,
    fallbackRes: Int,
    palette: WinterRewindPalette,
    reduceMotion: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(12.dp)
    val accent = resolveRewindMediaAccent(share.key, palette)
    val coverModel = remember(share) { share.toCoilCoverModel() }
    val pctLabel = formatRewindSharePct(share)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .rewindTactilePress(reduceMotion = reduceMotion, rimFlashColor = accent, onClick = {})
            .clip(shape)
            .background(palette.heroBandBg, shape)
            .border(1.dp, palette.cardBorder, shape)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CoverOrFallbackImage(
                model = coverModel,
                fallbackRes = fallbackRes,
                palette = palette,
                titleForFallback = share.topTitle.ifBlank { mediaLabel(share.key) },
                mediaKey = share.key,
                modifier = Modifier
                    .width(44.dp)
                    .height(60.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .border(1.dp, palette.hairline, RoundedCornerShape(8.dp)),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = mediaLabel(share.key),
                        color = palette.text,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Black,
                        maxLines = 1,
                    )
                    Text(
                        text = share.key.jpLabel,
                        color = palette.gold,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                    )
                }
                Text(
                    text = "${mediaUnitLabel(
                        share.key,
                        share.count,
                    )} · ${stringResource(AYMR.strings.winter_rewind_unit_hours, share.hours)}",
                    color = palette.textMuted,
                    fontSize = 12.sp,
                    maxLines = 1,
                )
                if (share.topTitle.isNotBlank()) {
                    Text(
                        text = stringResource(AYMR.strings.winter_rewind_spec_your_no1, share.topTitle),
                        color = palette.textMuted,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Text(
                text = pctLabel,
                color = palette.text,
                fontSize = if (pctLabel == "<1%") 22.sp else 26.sp,
                fontWeight = FontWeight.Black,
                maxLines = 1,
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(CircleShape)
                .background(palette.progressInactive),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(
                        fraction = if (share.pct > 0) (share.pct / 100f).coerceIn(0.02f, 1f) else 0.015f,
                    )
                    .fillMaxHeight()
                    .background(accent, CircleShape),
            )
        }
    }
}

@Composable
private fun SpecializationCompactCard(
    share: WinterRewindMediaShare,
    fallbackRes: Int,
    palette: WinterRewindPalette,
    reduceMotion: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(12.dp)
    val coverModel = remember(share) { share.toCoilCoverModel() }
    val accent = resolveRewindMediaAccent(share.key, palette)
    Box(
        modifier = modifier
            .height(142.dp)
            .rewindTactilePress(reduceMotion = reduceMotion, rimFlashColor = accent, onClick = {})
            .clip(shape)
            .background(palette.surface, shape)
            .border(1.dp, palette.cardBorder, shape),
    ) {
        if (!palette.isEInk) {
            CoverOrFallbackImage(
                model = share.bannerUrl ?: coverModel,
                fallbackRes = fallbackRes,
                palette = palette,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.0f to palette.scrimmedDarkTop,
                            0.54f to palette.scrimmedDarkMid,
                            1.0f to palette.scrimmedDarkEnd,
                        ),
                    ),
            )
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.Bottom,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                Text(
                    text = mediaLabel(share.key),
                    color = palette.text,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Black,
                    maxLines = 1,
                )
                Text(
                    text = share.key.jpLabel,
                    color = palette.gold,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                )
            }
            Text(
                text = "${share.pct}%",
                color = palette.text,
                fontSize = 28.sp,
                fontWeight = FontWeight.Black,
                lineHeight = 32.sp,
            )
            Text(
                text = "${mediaUnitLabel(
                    share.key,
                    share.count,
                )} · ${stringResource(AYMR.strings.winter_rewind_unit_hours, share.hours)}",
                color = palette.textMuted,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (share.topTitle.isNotBlank()) {
                Text(
                    text = stringResource(AYMR.strings.winter_rewind_spec_top_prefix, share.topTitle),
                    color = palette.textMuted,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun WinterRewindChampionSlide(
    snapshot: WinterRewindSnapshot,
    palette: WinterRewindPalette,
    isActivePage: Boolean = true,
    pageOffsetProvider: () -> Float = { 0f },
    reduceMotion: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val fallbackRes = rememberHeroDrawableRes(palette)
    if (snapshot.isNewbie) {
        val picks = snapshot.top5.take(2)
        Column(
            modifier = modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(
                modifier = Modifier.rewindCascade(0, isActivePage, reduceMotion),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = stringResource(AYMR.strings.winter_rewind_champ_eyebrow).uppercase(),
                    color = palette.crimsonFg,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.sp,
                )
                Text(
                    text = stringResource(AYMR.strings.winter_rewind_champ_newbie_title, snapshot.year + 1),
                    color = palette.text,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Black,
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .rewindCascade(1, isActivePage, reduceMotion)
                    .rewindParallax(pageOffsetProvider, factor = 0.22f, reduceMotion = reduceMotion),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                picks.forEach { entry ->
                    Column(modifier = Modifier.weight(1f)) {
                        CoverOrFallbackImage(
                            model = entry.toCoilCoverModel(),
                            fallbackRes = fallbackRes,
                            palette = palette,
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(2f / 3f)
                                .clip(RoundedCornerShape(12.dp))
                                .border(1.dp, palette.cardBorder, RoundedCornerShape(12.dp)),
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = entry.title,
                            color = palette.text,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = entry.genres,
                            color = palette.textMuted,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            Text(
                text = stringResource(AYMR.strings.winter_rewind_champ_newbie_note),
                color = palette.textMuted,
                fontSize = 13.sp,
                modifier = Modifier.rewindCascade(2, isActivePage, reduceMotion),
            )
        }
        return
    }

    val champion = snapshot.top5.firstOrNull() ?: return
    val champCoverModel = remember(champion) { champion.toCoilCoverModel() }
    val displayedChampHours = rememberAnimatedInt(
        target = champion.hours,
        isActive = isActivePage,
        reduceMotion = reduceMotion || palette.isEInk,
        delayMs = 200L,
    )
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = stringResource(AYMR.strings.winter_rewind_champ_eyebrow).uppercase(),
                color = palette.crimsonFg,
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 1.sp,
                modifier = Modifier.rewindCascade(0, isActivePage, reduceMotion),
            )
            Box(
                modifier = Modifier
                    .rewindCascade(1, isActivePage, reduceMotion)
                    .rewindParallax(pageOffsetProvider, factor = 0.24f, reduceMotion = reduceMotion)
                    .rewindBreathingFloat(
                        enabled = !palette.isEInk && !reduceMotion,
                        amplitudeDp = 3.5.dp,
                        durationMs = 3600,
                    )
                    .rewindTactilePress(
                        reduceMotion = reduceMotion,
                        rimFlashColor = palette.gold,
                        onClick = {},
                    )
                    .height(332.dp)
                    .aspectRatio(2f / 3f)
                    .clip(RoundedCornerShape(12.dp))
                    .border(
                        if (palette.isEInk) 2.dp else 1.5.dp,
                        if (palette.isLight || palette.isEInk) palette.cardFrameBorder else palette.gold,
                        RoundedCornerShape(12.dp),
                    )
                    .rewindSpecularSweep(
                        enabled = !palette.isEInk && !reduceMotion,
                        tint = palette.licensePaper.copy(alpha = 0.36f),
                        periodMs = 4500,
                    ),
            ) {
                CoverOrFallbackImage(
                    model = champCoverModel,
                    fallbackRes = fallbackRes,
                    palette = palette,
                    titleForFallback = champion.title,
                    mediaKey = champion.mediaKey,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(palette.badgeGoldBg, RoundedCornerShape(6.dp))
                        .border(
                            if (palette.isLight || palette.isEInk) 1.5.dp else 0.dp,
                            palette.cardFrameBorder,
                            RoundedCornerShape(6.dp),
                        )
                        .rewindSpecularSweep(
                            enabled = !palette.isEInk && !reduceMotion,
                            tint = palette.licensePaper.copy(alpha = 0.55f),
                            periodMs = 4200,
                        )
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = "№ 01",
                        color = palette.badgeGoldFg,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Black,
                    )
                }
            }
            // Open frameless typography directly over the living cover-driven stage
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .rewindCascade(2, isActivePage, reduceMotion),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = champion.title,
                    color = palette.text,
                    fontSize = if (champion.title.length > 26) 22.sp else 26.sp,
                    fontWeight = FontWeight.Black,
                    lineHeight = if (champion.title.length > 26) 25.sp else 28.sp,
                    letterSpacing = (-0.6).sp,
                    textAlign = TextAlign.Center,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                val metaLine = listOf(champion.subtitle, champion.genres)
                    .filter { it.isNotBlank() }
                    .joinToString(" · ")
                if (metaLine.isNotBlank()) {
                    Text(
                        text = metaLine,
                        color = palette.textMuted,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "${stringResource(
                        AYMR.strings.winter_rewind_unit_hours,
                        displayedChampHours,
                    )} · ${mediaUnitLabel(champion.mediaKey, champion.unitCount)}",
                    color = when {
                        palette.isEInk -> palette.text
                        palette.isLight -> palette.crimsonFg
                        else -> palette.gold
                    },
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Black,
                )
            }
        }
    }
}

@Composable
fun WinterRewindTop5Slide(
    snapshot: WinterRewindSnapshot,
    palette: WinterRewindPalette,
    isActivePage: Boolean = true,
    pageOffsetProvider: () -> Float = { 0f },
    reduceMotion: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val fallbackRes = rememberHeroDrawableRes(palette)
    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(
            modifier = Modifier.rewindCascade(0, isActivePage, reduceMotion),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = stringResource(AYMR.strings.winter_rewind_top5_eyebrow).uppercase(),
                color = palette.crimsonFg,
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 1.sp,
            )
            Text(
                text = stringResource(AYMR.strings.winter_rewind_top5_title),
                color = palette.text,
                fontSize = 26.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = (-0.8).sp,
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .rewindParallax(pageOffsetProvider, factor = 0.14f, reduceMotion = reduceMotion),
        ) {
            snapshot.top5.take(5).forEachIndexed { index, entry ->
                val isFirst = index == 0
                val coverModel = remember(entry) { entry.toCoilCoverModel() }
                val rankColor = when {
                    palette.isEInk -> palette.text
                    isFirst -> palette.crimsonFg
                    index <= 2 -> palette.gold
                    else -> palette.rankMuted
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .rewindCascade(index + 1, isActivePage, reduceMotion, riseDp = 18.dp)
                        .rewindTactilePress(
                            reduceMotion = reduceMotion,
                            rimFlashColor = if (isFirst) palette.gold else palette.text,
                            onClick = {},
                        )
                        .then(
                            if (isFirst) {
                                Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(palette.top1RowTint)
                                    .then(
                                        if (palette.isEInkMono) {
                                            Modifier.border(1.5.dp, palette.cardBorder, RoundedCornerShape(10.dp))
                                        } else {
                                            Modifier
                                        },
                                    )
                            } else {
                                Modifier
                            },
                        )
                        // Identical horizontal padding across ALL 5 rows keeps posters strictly aligned
                        .padding(horizontal = 8.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = (index + 1).toString().padStart(2, '0'),
                        color = rankColor,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Black,
                        modifier = Modifier.width(26.dp),
                    )
                    CoverOrFallbackImage(
                        model = coverModel,
                        fallbackRes = fallbackRes,
                        palette = palette,
                        titleForFallback = entry.title,
                        mediaKey = entry.mediaKey,
                        modifier = Modifier
                            .width(42.dp)
                            .height(62.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .border(
                                1.dp,
                                if (isFirst && !palette.isEInk) palette.gold else palette.hairline,
                                RoundedCornerShape(8.dp),
                            ),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = entry.title,
                            color = palette.text,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            lineHeight = 16.sp,
                        )
                        val rowSub = listOf(mediaLabel(entry.mediaKey), entry.subtitle)
                            .filter { it.isNotBlank() }
                            .joinToString(" · ")
                        Text(
                            text = rowSub,
                            color = palette.textMuted,
                            fontSize = 11.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        text = stringResource(AYMR.strings.winter_rewind_unit_hours, entry.hours),
                        color = palette.text,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Black,
                        maxLines = 1,
                    )
                }
                if (index < snapshot.top5.lastIndex && index < 4) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(palette.hairline),
                    )
                }
            }
        }

        Text(
            text = stringResource(AYMR.strings.winter_rewind_top5_footer),
            color = palette.textMuted,
            fontSize = 13.sp,
            modifier = Modifier.rewindCascade(6, isActivePage, reduceMotion),
        )
    }
}

@Composable
fun WinterRewindRhythmSlide(
    snapshot: WinterRewindSnapshot,
    palette: WinterRewindPalette,
    isActivePage: Boolean = true,
    pageOffsetProvider: () -> Float = { 0f },
    reduceMotion: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val isRu = isWinterRussianLocale()
    val months = if (snapshot.monthlyCounts.size == 12) snapshot.monthlyCounts else List(12) { 0 }
    val maxVal = (months.maxOrNull() ?: 1).coerceAtLeast(1)
    val avg = (months.sum() / 12f).roundToInt()
    val avgFrac = (avg.toFloat() / maxVal).coerceIn(0f, 1f)
    val peakVal = months.getOrElse(snapshot.peakMonthIndex) { 0 }
    val abovePct = if (avg > 0) ((peakVal - avg) * 100f / avg).roundToInt() else 0
    val monthLetters = rewindMonthLetters()
    val haptic = LocalHapticFeedback.current
    var selectedMonthIdx by remember(snapshot.peakMonthIndex) { mutableIntStateOf(snapshot.peakMonthIndex) }
    val selectedMonthVal = months.getOrElse(selectedMonthIdx) { 0 }
    val selectedMonthTag = monthLetters.getOrElse(selectedMonthIdx) { "" }
    val barScales = remember(snapshot.year, palette.isEInk) {
        List(12) { Animatable(if (palette.isEInk || reduceMotion) 1f else 0f) }
    }
    val displayedStreak = rememberAnimatedInt(
        target = snapshot.longestStreak,
        isActive = isActivePage,
        reduceMotion = reduceMotion || palette.isEInk,
        delayMs = 220L,
    )

    LaunchedEffect(snapshot.year, isActivePage, palette.isEInk, reduceMotion) {
        if (palette.isEInk || reduceMotion) {
            barScales.forEach { it.snapTo(1f) }
        } else if (isActivePage) {
            barScales.forEach { it.snapTo(0f) }
            barScales.forEachIndexed { idx, anim ->
                launch {
                    delay(90L + idx * 28L)
                    anim.animateTo(
                        targetValue = 1f,
                        animationSpec = spring(
                            dampingRatio = 0.62f,
                            stiffness = Spring.StiffnessMediumLow,
                        ),
                    )
                }
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(bottom = 8.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(
            modifier = Modifier.rewindCascade(0, isActivePage, reduceMotion),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = stringResource(AYMR.strings.winter_rewind_rhythm_eyebrow).uppercase(),
                color = palette.crimsonFg,
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 1.sp,
            )
            Text(
                text = stringResource(AYMR.strings.winter_rewind_rhythm_title, snapshot.peakMonthName.lowercase()),
                color = palette.text,
                fontSize = 26.sp,
                fontWeight = FontWeight.Black,
                lineHeight = 28.sp,
                letterSpacing = (-0.8).sp,
            )
            Text(
                text = stringResource(
                    AYMR.strings.winter_rewind_rhythm_sub,
                    formatRewindInt(peakVal, isRu),
                    abovePct,
                ),
                color = palette.textMuted,
                fontSize = 13.sp,
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(268.dp)
                .rewindCascade(1, isActivePage, reduceMotion)
                .rewindParallax(pageOffsetProvider, factor = 0.18f, reduceMotion = reduceMotion),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            ) {
                val chartTopPad = 36.dp
                val usableH = (maxHeight - chartTopPad).coerceAtLeast(48.dp)
                val avgLineFromTop = chartTopPad + usableH * (1f - avgFrac)
                val avgPillTop = (avgLineFromTop - 26.dp).coerceIn(
                    chartTopPad,
                    (maxHeight - 24.dp).coerceAtLeast(chartTopPad),
                )

                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = chartTopPad),
                ) {
                    val y = size.height * (1f - avgFrac)
                    drawLine(
                        color = if (palette.isEInk) palette.text else palette.gold,
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1.5.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f)),
                    )
                    drawLine(
                        color = palette.hairline,
                        start = Offset(0f, size.height),
                        end = Offset(size.width, size.height),
                        strokeWidth = 1.5.dp.toPx(),
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = chartTopPad),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    months.forEachIndexed { idx, value ->
                        val isPeak = idx == snapshot.peakMonthIndex
                        val isSelected = idx == selectedMonthIdx
                        val hFrac = (value.toFloat() / maxVal).coerceIn(0.06f, 1f)
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clickable {
                                    selectedMonthIdx = idx
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                },
                            verticalArrangement = Arrangement.Bottom,
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .fillMaxHeight(fraction = hFrac)
                                    .graphicsLayer {
                                        transformOrigin = TransformOrigin(0.5f, 1f)
                                        scaleY = barScales[idx].value
                                    }
                                    .clip(
                                        RoundedCornerShape(
                                            topStart = 4.dp,
                                            topEnd = 4.dp,
                                            bottomStart = 2.dp,
                                            bottomEnd = 2.dp,
                                        ),
                                    )
                                    .then(
                                        when {
                                            (isPeak || isSelected) && palette.isEInkMono ->
                                                Modifier.background(palette.text)
                                            (isPeak || isSelected) && palette.isEInkColor ->
                                                Modifier.background(palette.crimson)
                                            isPeak && palette.isLight -> Modifier.background(
                                                Brush.verticalGradient(listOf(palette.crimson, palette.crimsonFg)),
                                            )
                                            isPeak -> Modifier.background(
                                                Brush.verticalGradient(listOf(palette.gold, palette.crimson)),
                                            )
                                            isSelected -> Modifier.background(
                                                Brush.verticalGradient(listOf(palette.gold, palette.crimsonFg)),
                                            )
                                            palette.isEInk ->
                                                Modifier
                                                    .background(palette.barInactive)
                                                    .border(
                                                        1.dp,
                                                        palette.cardBorder,
                                                        RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp),
                                                    )
                                            else -> Modifier.background(palette.barInactive)
                                        },
                                    ),
                            )
                        }
                    }
                }
                // Selected / peak value pill in unrestricted top-right lane (never clips 4-5 digit counts)
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .background(
                            if (palette.isEInk) palette.surface else palette.glassBg,
                            RoundedCornerShape(6.dp),
                        )
                        .border(
                            1.dp,
                            if (palette.isEInk) palette.cardBorder else palette.gold.copy(alpha = 0.55f),
                            RoundedCornerShape(6.dp),
                        )
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                ) {
                    Text(
                        text = "$selectedMonthTag · ${formatRewindInt(selectedMonthVal, isRu)}",
                        color = if (palette.isEInk) palette.text else palette.gold,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Black,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
                // Average pill anchored directly above the dashed average line
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .offset(y = avgPillTop)
                        .background(palette.glassBg, RoundedCornerShape(5.dp))
                        .then(
                            if (palette.isEInk) {
                                Modifier.border(
                                    1.dp,
                                    palette.cardBorder,
                                    RoundedCornerShape(5.dp),
                                )
                            } else {
                                Modifier
                            },
                        )
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = stringResource(AYMR.strings.winter_rewind_rhythm_avg, avg),
                        color = if (palette.isEInk) palette.text else palette.gold,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                monthLetters.forEachIndexed { idx, letter ->
                    val active = idx == selectedMonthIdx || idx == snapshot.peakMonthIndex
                    Text(
                        text = letter,
                        color = if (active) palette.crimsonFg else palette.textSubtle,
                        fontSize = 10.sp,
                        fontWeight = if (active) FontWeight.Black else FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .rewindCascade(2, isActivePage, reduceMotion),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text(
                        text = displayedStreak.toString(),
                        color = palette.text,
                        fontSize = 38.sp,
                        fontWeight = FontWeight.Black,
                        lineHeight = 36.sp,
                    )
                    Text(
                        text = stringResource(AYMR.strings.winter_rewind_rhythm_streak_unit),
                        color = when {
                            palette.isEInk -> palette.text
                            palette.isLight -> palette.crimsonFg
                            else -> palette.gold
                        },
                        fontSize = 17.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(bottom = 3.dp),
                    )
                }
                Text(
                    text = stringResource(AYMR.strings.winter_rewind_rhythm_streak_sub),
                    color = palette.textMuted,
                    fontSize = 11.5.sp,
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(palette.hairline),
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RhythmSubStat(
                    value = if (snapshot.marathonCount > 0) {
                        formatRewindInt(snapshot.marathonCount, isRu)
                    } else {
                        formatRewindInt(avg, isRu)
                    },
                    label = if (snapshot.marathonCount > 0) {
                        stringResource(AYMR.strings.winter_rewind_rhythm_max_day, snapshot.marathonDateLabel)
                    } else if (isRu) {
                        "ср. в месяц"
                    } else {
                        "avg / month"
                    },
                    palette = palette,
                    modifier = Modifier.weight(1f),
                )
                RhythmSubStat(
                    value = snapshot.peakHourLabel,
                    label = stringResource(AYMR.strings.winter_rewind_rhythm_night_peak),
                    palette = palette,
                    modifier = Modifier.weight(1f),
                )
                RhythmSubStat(
                    value = formatRewindInt(snapshot.activeDays, isRu),
                    label = stringResource(AYMR.strings.winter_rewind_rhythm_active_days),
                    palette = palette,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun RhythmSubStat(
    value: String,
    label: String,
    palette: WinterRewindPalette,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        Text(
            text = value,
            color = palette.text,
            fontSize = 20.sp,
            fontWeight = FontWeight.Black,
            maxLines = 1,
        )
        Text(
            text = label,
            color = palette.textMuted,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun WinterRewindCharacterSlide(
    snapshot: WinterRewindSnapshot,
    rankLabels: WinterRewindRankLabels,
    palette: WinterRewindPalette,
    isActivePage: Boolean = true,
    pageOffsetProvider: () -> Float = { 0f },
    reduceMotion: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val bannerChoice = remember(snapshot) { resolveDnaBannerChoice(snapshot) }
    val bannerCoverModel = remember(snapshot, bannerChoice) {
        snapshot.top5.firstOrNull { it.title == bannerChoice.sourceTitle }?.toCoilCoverModel()
            ?: bannerChoice.imageUrl
    }
    val fallbackRes = rememberHeroDrawableRes(palette)
    val topGenre = snapshot.genres.firstOrNull()
    val segColors = remember(palette) {
        listOf(palette.crimson, palette.gold, palette.genreThird, palette.genreFourth)
    }
    val segScale = remember(snapshot.year, palette.isEInk) {
        Animatable(
            if (palette.isEInk ||
                reduceMotion
            ) {
                1f
            } else {
                0f
            },
        )
    }
    LaunchedEffect(snapshot.year, isActivePage, palette.isEInk, reduceMotion) {
        if (palette.isEInk || reduceMotion) {
            segScale.snapTo(1f)
        } else if (isActivePage) {
            segScale.snapTo(0f)
            delay(200L)
            segScale.animateTo(1f, spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow))
        }
    }
    val bannerSourceLabel = when (bannerChoice.sourceKind) {
        WinterRewindDnaSourceKind.ACTION_MATCH -> stringResource(
            AYMR.strings.winter_rewind_dna_src_action,
            bannerChoice.sourceTitle,
        )
        WinterRewindDnaSourceKind.NUMBER_ONE -> stringResource(
            AYMR.strings.winter_rewind_dna_src_no1,
            bannerChoice.sourceTitle,
        )
        WinterRewindDnaSourceKind.GENRE_FALLBACK -> stringResource(
            AYMR.strings.winter_rewind_dna_src_genre,
            bannerChoice.sourceTitle,
        )
    }

    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(
            modifier = Modifier.rewindCascade(0, isActivePage, reduceMotion),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = stringResource(AYMR.strings.winter_rewind_dna_eyebrow).uppercase(),
                color = palette.crimsonFg,
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 1.sp,
            )
            Text(
                text = rankLabels.title,
                color = palette.text,
                fontSize = 26.sp,
                fontWeight = FontWeight.Black,
                lineHeight = 28.sp,
                letterSpacing = (-0.8).sp,
            )
            if (topGenre != null) {
                Text(
                    text = stringResource(AYMR.strings.winter_rewind_dna_lead, topGenre.name, topGenre.pct),
                    color = palette.textMuted,
                    fontSize = 13.sp,
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(204.dp)
                .rewindCascade(1, isActivePage, reduceMotion)
                .rewindParallax(pageOffsetProvider, factor = 0.22f, reduceMotion = reduceMotion)
                .clip(RoundedCornerShape(12.dp))
                .background(palette.surface, RoundedCornerShape(12.dp))
                .border(1.dp, palette.cardBorder, RoundedCornerShape(12.dp)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .rewindSpecularSweep(
                        enabled = !palette.isEInk && !reduceMotion,
                        tint = palette.licensePaper.copy(alpha = 0.28f),
                        periodMs = 4700,
                    ),
            ) {
                CoverOrFallbackImage(
                    model = bannerCoverModel,
                    fallbackRes = fallbackRes,
                    palette = palette,
                    alignment = Alignment.TopCenter,
                    titleForFallback = bannerChoice.sourceTitle,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.heroBandBg)
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(AYMR.strings.winter_rewind_dna_achievements, snapshot.achievementsCount),
                        color = palette.text,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Black,
                        maxLines = 1,
                    )
                    Text(
                        text = bannerSourceLabel,
                        color = palette.textMuted,
                        fontSize = 10.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(5.dp))
                        .background(palette.crimson, RoundedCornerShape(5.dp))
                        .rewindSpecularSweep(
                            enabled = !palette.isEInk && !reduceMotion,
                            tint = palette.licensePaper.copy(alpha = 0.45f),
                            periodMs = 4200,
                        )
                        .padding(horizontal = 9.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = rankLabels.badge,
                        color = palette.onScrimDark,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black,
                        maxLines = 1,
                    )
                }
            }
        }

        // Single segmented genre distribution bar
        if (snapshot.genres.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (palette.isEInk) 10.dp else 8.dp)
                    .rewindCascade(2, isActivePage, reduceMotion)
                    .graphicsLayer {
                        transformOrigin = TransformOrigin(0f, 0.5f)
                        scaleX = segScale.value
                    }
                    .clip(CircleShape)
                    .then(if (palette.isEInk) Modifier.border(1.5.dp, palette.cardBorder, CircleShape) else Modifier),
                horizontalArrangement = Arrangement.spacedBy(if (palette.isEInk) 0.dp else 2.dp),
            ) {
                snapshot.genres.take(4).forEachIndexed { idx, genre ->
                    Box(
                        modifier = Modifier
                            .weight(genre.pct.coerceAtLeast(1).toFloat())
                            .fillMaxHeight()
                            .background(segColors[idx % segColors.size]),
                    )
                }
            }
        }

        // Open frameless editorial genre list (zero box-soup, zero duplicate mini bars)
        Column(modifier = Modifier.fillMaxWidth()) {
            snapshot.genres.take(4).forEachIndexed { idx, genre ->
                val isLead = idx == 0
                val dotColor = segColors[idx % segColors.size]
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .rewindCascade(idx + 3, isActivePage, reduceMotion, riseDp = 16.dp)
                        .padding(vertical = if (isLead) 14.dp else 12.dp, horizontal = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(if (isLead) 8.dp else 7.dp)
                                .background(dotColor, CircleShape)
                                .then(
                                    if (palette.isEInk) {
                                        Modifier.border(
                                            1.dp,
                                            palette.cardBorder,
                                            CircleShape,
                                        )
                                    } else {
                                        Modifier
                                    },
                                ),
                        )
                        Text(
                            text = genre.name,
                            color = when {
                                palette.isEInk -> palette.text
                                idx >= 2 -> palette.textMuted
                                else -> palette.text
                            },
                            fontSize = if (isLead) 19.sp else 15.sp,
                            fontWeight = if (isLead) FontWeight.Black else FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        text = "${genre.pct}%",
                        color = when {
                            palette.isEInk -> palette.text
                            isLead -> palette.crimsonFg
                            idx == 1 -> palette.text
                            else -> palette.textMuted
                        },
                        fontSize = if (isLead) 21.sp else 15.sp,
                        fontWeight = if (isLead) FontWeight.Black else FontWeight.ExtraBold,
                        maxLines = 1,
                    )
                }
                if (idx < snapshot.genres.lastIndex && idx < 3) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(if (palette.isEInk) 1.5.dp else 1.dp)
                            .background(palette.hairline),
                    )
                }
            }
        }
    }
}

@Composable
fun WinterRewindLicenseSlide(
    snapshot: WinterRewindSnapshot,
    rank: WinterRewindRankInfo,
    rankLabels: WinterRewindRankLabels,
    palette: WinterRewindPalette,
    isActivePage: Boolean = true,
    pageOffsetProvider: () -> Float = { 0f },
    reduceMotion: Boolean = false,
    onOpenStudio: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val isRu = isWinterRussianLocale()
    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .rewindCascade(0, isActivePage, reduceMotion),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(AYMR.strings.winter_rewind_lic_eyebrow, snapshot.year).uppercase(),
                color = palette.crimsonFg,
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 1.sp,
                maxLines = 1,
            )
            Text(
                text = rankLabels.editionName,
                color = palette.textMuted,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.End,
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(Modifier.height(14.dp))
        TadamiLicenseCardFront(
            snapshot = snapshot,
            rank = rank,
            rankLabels = rankLabels,
            palette = palette,
            modifier = Modifier
                .rewindCascade(1, isActivePage, reduceMotion)
                .rewindParallax(pageOffsetProvider, factor = 0.24f, reduceMotion = reduceMotion)
                .rewindBreathingFloat(
                    enabled = !palette.isEInk && !reduceMotion,
                    amplitudeDp = 3.5.dp,
                    durationMs = 3600,
                )
                .rewindTactilePress(
                    reduceMotion = reduceMotion,
                    rimFlashColor = palette.gold,
                    onClick = onOpenStudio,
                )
                .clip(RoundedCornerShape(15.dp))
                .rewindSpecularSweep(
                    enabled = !palette.isEInk && !reduceMotion,
                    tint = palette.licensePaper.copy(alpha = 0.24f),
                    periodMs = 4800,
                ),
        )
        Spacer(Modifier.height(16.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (palette.isEInk) 1.5.dp else 1.dp)
                .background(palette.hairline),
        )
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .rewindCascade(2, isActivePage, reduceMotion),
        ) {
            LicenseMetric(
                value = if (snapshot.isNewbie) {
                    formatRewindInt(snapshot.titlesCount, isRu)
                } else {
                    stringResource(
                        AYMR.strings.winter_rewind_unit_hours,
                        snapshot.hoursCount,
                    )
                },
                label = if (snapshot.isNewbie) {
                    stringResource(
                        AYMR.strings.winter_rewind_newbie_planned,
                    )
                } else {
                    stringResource(AYMR.strings.winter_rewind_spec_solo_hours)
                },
                palette = palette,
                modifier = Modifier.weight(1f),
            )
            LicenseMetric(
                value = if (snapshot.isNewbie) {
                    stringResource(
                        AYMR.strings.winter_rewind_newbie_nengajo_date,
                    )
                } else {
                    snapshot.activeDays.toString()
                },
                label = if (snapshot.isNewbie) {
                    stringResource(
                        AYMR.strings.winter_rewind_newbie_nengajo_sub,
                    )
                } else {
                    stringResource(AYMR.strings.winter_rewind_rhythm_active_days)
                },
                palette = palette,
                modifier = Modifier.weight(1f),
            )
            LicenseMetric(
                value = if (snapshot.isNewbie) {
                    (snapshot.year + 1).toString()
                } else {
                    stringResource(
                        AYMR.strings.winter_rewind_unit_days,
                        snapshot.longestStreak,
                    )
                },
                label = stringResource(AYMR.strings.winter_rewind_spec_solo_streak),
                palette = palette,
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .rewindCascade(3, isActivePage, reduceMotion),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = Icons.Outlined.MailOutline,
                contentDescription = null,
                tint = palette.textMuted,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = "${stringResource(
                    AYMR.strings.winter_rewind_lic_bridge_bold,
                )} ${stringResource(AYMR.strings.winter_rewind_lic_bridge_rest)}",
                color = palette.textMuted,
                fontSize = 12.sp,
                lineHeight = 16.sp,
            )
        }
    }
}

@Composable
private fun LicenseMetric(
    value: String,
    label: String,
    palette: WinterRewindPalette,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        Text(
            text = value,
            color = palette.text,
            fontSize = 17.sp,
            fontWeight = FontWeight.Black,
            maxLines = 1,
        )
        Text(
            text = label,
            color = palette.textMuted,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun WinterRewindStudioContent(
    snapshot: WinterRewindSnapshot,
    rank: WinterRewindRankInfo,
    rankLabels: WinterRewindRankLabels,
    palette: WinterRewindPalette,
    showBack: Boolean,
    mood: WinterRewindExportMood,
    isSaving: Boolean,
    reduceMotion: Boolean = false,
    onToggleFace: () -> Unit,
    onSelectFace: (Boolean) -> Unit,
    onSelectMood: (WinterRewindExportMood) -> Unit,
    onSavePng: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val stage = remember(mood, palette) { resolveStudioStageColors(mood, palette) }
    val effectiveMood = if (palette.isEInk) WinterRewindExportMood.EINK else mood
    val ctaBg by animateColorAsState(stage.accent, if (reduceMotion) tween(0) else tween(260), label = "studioCtaBg")
    val ctaFg by animateColorAsState(stage.onAccent, if (reduceMotion) tween(0) else tween(260), label = "studioCtaFg")

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Interactive3DLicenseCard(
                snapshot = snapshot,
                rank = rank,
                rankLabels = rankLabels,
                palette = palette,
                showBack = showBack,
                mood = effectiveMood,
                reduceMotion = reduceMotion,
                onToggleFace = onToggleFace,
            )
            Spacer(Modifier.height(14.dp))
            Text(
                text = if (palette.isEInk || effectiveMood == WinterRewindExportMood.EINK) {
                    stringResource(AYMR.strings.winter_rewind_studio_hint_eink)
                } else {
                    stringResource(AYMR.strings.winter_rewind_studio_hint)
                },
                color = stage.textMuted,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Compact segmented track for Front / Back
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(CircleShape)
                    .background(stage.surface.copy(alpha = if (stage.isMonochromeEInk) 1f else 0.72f), CircleShape)
                    .border(
                        if (stage.isMonochromeEInk || stage.isPaperManga) 1.5.dp else 1.dp,
                        stage.hairline,
                        CircleShape,
                    )
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                StudioSegmentButton(
                    label = stringResource(AYMR.strings.winter_rewind_studio_front),
                    selected = !showBack,
                    stage = stage,
                    onClick = { onSelectFace(false) },
                    modifier = Modifier.weight(1f),
                )
                StudioSegmentButton(
                    label = stringResource(AYMR.strings.winter_rewind_studio_back),
                    selected = showBack,
                    stage = stage,
                    onClick = { onSelectFace(true) },
                    modifier = Modifier.weight(1f),
                )
            }
            // Compact segmented track for Mood (Йоркнью / Манга-том / E-Ink)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(CircleShape)
                    .background(stage.surface.copy(alpha = if (stage.isMonochromeEInk) 1f else 0.72f), CircleShape)
                    .border(
                        if (stage.isMonochromeEInk || stage.isPaperManga) 1.5.dp else 1.dp,
                        stage.hairline,
                        CircleShape,
                    )
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                StudioSegmentButton(
                    label = stringResource(AYMR.strings.winter_rewind_studio_mood_yorknew),
                    selected = !palette.isEInk && mood == WinterRewindExportMood.YORKNEW,
                    enabled = !palette.isEInk,
                    stage = stage,
                    onClick = { onSelectMood(WinterRewindExportMood.YORKNEW) },
                    modifier = Modifier.weight(1f),
                )
                StudioSegmentButton(
                    label = stringResource(AYMR.strings.winter_rewind_studio_mood_manga),
                    selected = !palette.isEInk && mood == WinterRewindExportMood.MANGA,
                    enabled = !palette.isEInk,
                    stage = stage,
                    onClick = { onSelectMood(WinterRewindExportMood.MANGA) },
                    modifier = Modifier.weight(1f),
                )
                StudioSegmentButton(
                    label = stringResource(AYMR.strings.winter_rewind_studio_mood_eink),
                    selected = palette.isEInk || mood == WinterRewindExportMood.EINK,
                    enabled = !palette.isEInk,
                    stage = stage,
                    onClick = { onSelectMood(WinterRewindExportMood.EINK) },
                    modifier = Modifier.weight(1f),
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .rewindTactilePress(
                        enabled = !isSaving,
                        reduceMotion = reduceMotion,
                        rimFlashColor = ctaFg,
                        onClick = onSavePng,
                    )
                    .clip(CircleShape)
                    .background(ctaBg, CircleShape)
                    .then(
                        if (stage.isMonochromeEInk) {
                            Modifier.border(1.5.dp, stage.hairline, CircleShape)
                        } else {
                            Modifier
                        },
                    ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.Download,
                    contentDescription = null,
                    tint = ctaFg,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(AYMR.strings.winter_rewind_studio_save),
                    color = ctaFg,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun StudioSegmentButton(
    label: String,
    selected: Boolean,
    stage: WinterRewindStudioStageColors,
    onClick: () -> Unit,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
) {
    // Muted tonal thumb keeps Save PNG as the sole bright filled pill CTA
    val bg = when {
        selected && stage.isMonochromeEInk -> stage.accent
        selected -> stage.text.copy(alpha = 0.14f)
        else -> Color.Transparent
    }
    val fg = when {
        selected && stage.isMonochromeEInk -> stage.onAccent
        selected -> stage.text
        else -> stage.textMuted
    }
    Box(
        modifier = modifier
            .heightIn(min = 38.dp)
            .clip(CircleShape)
            .background(bg, CircleShape)
            .alpha(if (enabled || (stage.isMonochromeEInk && selected)) 1f else 0.45f)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = fg,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.Black else FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
