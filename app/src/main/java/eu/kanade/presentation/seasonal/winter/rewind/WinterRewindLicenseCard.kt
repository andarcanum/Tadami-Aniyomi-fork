package eu.kanade.presentation.seasonal.winter.rewind

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.tadami.aurora.R
import eu.kanade.presentation.seasonal.winter.isWinterRussianLocale
import kotlinx.coroutines.launch
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.i18n.stringResource
import kotlin.math.abs

private fun Modifier.rotate90ClockwiseLayout(): Modifier = this.layout { measurable, constraints ->
    val placeable = measurable.measure(
        constraints.copy(
            minWidth = constraints.minHeight,
            maxWidth = constraints.maxHeight,
            minHeight = constraints.minWidth,
            maxHeight = constraints.maxWidth,
        ),
    )
    layout(placeable.height, placeable.width) {
        placeable.placeWithLayer(
            x = -(placeable.width - placeable.height) / 2,
            y = (placeable.width - placeable.height) / 2,
        ) {
            rotationZ = 90f
        }
    }
}

private val LicenseGrayscaleFilter: ColorFilter = ColorFilter.colorMatrix(
    ColorMatrix().apply { setToSaturation(0f) },
)

private fun Modifier.mangaHalftoneOverlay(
    enabled: Boolean,
    inkColor: Color,
): Modifier = if (!enabled) {
    this
} else {
    this.drawWithCache {
        val w = size.width
        val h = size.height
        val step = 7.dp.toPx()
        val r = 0.85.dp.toPx()
        val pts = buildList<Triple<Float, Float, Float>> {
            for (row in 0..5) {
                for (col in 0..10) {
                    val x = w - (col + 0.5f) * step
                    val y = h - (row + 0.5f) * step
                    val fade = (1f - (row + col * 0.55f) / 7f).coerceIn(0f, 1f)
                    if (fade > 0.1f && x > 0f && y > 0f) add(Triple(x, y, fade))
                }
            }
        }
        onDrawWithContent {
            drawContent()
            pts.forEach { (x, y, fade) ->
                drawCircle(
                    color = inkColor.copy(alpha = 0.16f * fade),
                    radius = r,
                    center = Offset(x, y),
                )
            }
        }
    }
}

@Composable
fun TadamiLicenseCardFront(
    snapshot: WinterRewindSnapshot,
    rank: WinterRewindRankInfo,
    rankLabels: WinterRewindRankLabels,
    palette: WinterRewindPalette,
    modifier: Modifier = Modifier,
    mood: WinterRewindExportMood? = null,
    width: Dp = 218.dp,
    height: Dp = 328.dp,
) {
    val licPal = remember(rank.tier, palette, mood) { resolveLicensePaletteForMood(rank.tier, palette, mood) }
    val isMangaMood = mood == WinterRewindExportMood.MANGA
    val isEInkMood = palette.isEInkMono || mood == WinterRewindExportMood.EINK
    val outerShape = RoundedCornerShape(15.dp)
    val innerShape = RoundedCornerShape(9.dp)
    val rimBrush = remember(licPal) {
        Brush.linearGradient(listOf(licPal.rimStart, licPal.rimMid, licPal.rimEnd))
    }
    val metalBrush = remember(licPal) {
        Brush.horizontalGradient(listOf(licPal.metalStart, licPal.metalMid1, licPal.metalMid2, licPal.metalEnd))
    }
    val borderWidth = if (isMangaMood || isEInkMood) 2.dp else 1.5.dp
    val isRu = isWinterRussianLocale()
    val mediaCount = snapshot.mediaShares.count { it.count > 0 || it.pct > 0 }
    val formatTag = when {
        snapshot.isNewbie -> "${snapshot.titlesCount} ${stringResource(AYMR.strings.winter_rewind_cover_titles)}"
        mediaCount == 1 -> "100% ${mediaLabel(snapshot.mediaShares.first().key).lowercase()}"
        isRu -> "$mediaCount из 3 форматов"
        else -> "$mediaCount of 3 formats"
    }
    val statsLine = if (snapshot.isNewbie) {
        "01.01.${snapshot.year + 1}"
    } else if (isRu) {
        "${formatRewindInt(snapshot.hoursCount, true)} ч · ${formatRewindInt(snapshot.activeDays, true)} дн · " +
            "${snapshot.longestStreak} дн"
    } else {
        "${formatRewindInt(snapshot.hoursCount, false)} h · ${formatRewindInt(snapshot.activeDays, false)} d · " +
            "${snapshot.longestStreak} d"
    }
    val topTitle = snapshot.top5.firstOrNull()?.title ?: "Sousou no Frieren"
    val rankCode = if (rank.tier == WinterRewindRankTier.STAR) rankLabels.badge else rank.tier.code

    Box(
        modifier = modifier
            .width(width)
            .height(height)
            .clip(outerShape)
            .background(rimBrush, outerShape)
            .border(borderWidth, licPal.frameInk, outerShape)
            .padding(7.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .clip(innerShape)
                .background(palette.licensePaper, innerShape)
                .border(borderWidth, licPal.frameInk, innerShape)
                .mangaHalftoneOverlay(enabled = isMangaMood && !isEInkMood, inkColor = licPal.frameInk),
        ) {
            // Upper dark frame with emblem window + hatched title window
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.56f)
                    .background(licPal.frameInk)
                    .padding(horizontal = 7.dp, vertical = 7.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .background(palette.licensePaper)
                        .padding(horizontal = 6.dp, vertical = 5.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = rank.tier.stars,
                            color = licPal.frameInk,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 0.6.sp,
                        )
                        Text(
                            text = snapshot.year.toString(),
                            color = licPal.frameInk,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 0.6.sp,
                        )
                    }
                    TadamiMonogramCanvas(
                        frameInk = licPal.frameInk,
                        gemColor = licPal.gem,
                        highlightColor = palette.licensePaper,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(top = 10.dp)
                            .fillMaxWidth(0.84f)
                            .fillMaxHeight(0.76f),
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(30.dp)
                        .background(palette.licensePaper),
                    contentAlignment = Alignment.Center,
                ) {
                    SteppedHatchingCanvas(
                        inkColor = licPal.frameInk,
                        modifier = Modifier.fillMaxSize(),
                    )
                    Text(
                        text = "${stringResource(
                            AYMR.strings.winter_rewind_lic_license,
                        )}\n${stringResource(AYMR.strings.winter_rewind_lic_brand)}",
                        color = licPal.frameInk,
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.Black,
                        lineHeight = 9.sp,
                        letterSpacing = 1.sp,
                        textAlign = TextAlign.Center,
                    )
                }
            }

            // Lower metallic panel
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.44f)
                    .background(metalBrush)
                    .padding(horizontal = 8.dp, vertical = 7.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(palette.licensePaper, RoundedCornerShape(3.dp))
                        .border(
                            if (isMangaMood || isEInkMood) 1.5.dp else 1.dp,
                            if (isMangaMood || isEInkMood) licPal.frameInk else licPal.frameInk.copy(alpha = 0.35f),
                            RoundedCornerShape(3.dp),
                        )
                        .padding(horizontal = 6.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = snapshot.nickname.ifBlank { "TADAMI" },
                        color = licPal.frameInk,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Black,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(4.dp))
                    Box(
                        modifier = Modifier
                            .background(licPal.frameInk, RoundedCornerShape(2.dp))
                            .padding(horizontal = 4.dp, vertical = 1.dp),
                    ) {
                        Text(
                            text = rankCode,
                            color = palette.licensePaper,
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.Black,
                            maxLines = 1,
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = rankLabels.title,
                        color = licPal.frameInk,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Black,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = statsLine,
                        color = licPal.frameInk,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "#1 · $topTitle",
                        color = licPal.frameInk,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 8.sp,
                        lineHeight = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "$formatTag · ${snapshot.year}",
                        color = licPal.frameInk,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
fun TadamiLicenseCardBack(
    snapshot: WinterRewindSnapshot,
    rank: WinterRewindRankInfo,
    rankLabels: WinterRewindRankLabels,
    palette: WinterRewindPalette,
    modifier: Modifier = Modifier,
    mood: WinterRewindExportMood? = null,
    width: Dp = 244.dp,
    height: Dp = 368.dp,
) {
    val licPal = remember(rank.tier, palette, mood) { resolveLicensePaletteForMood(rank.tier, palette, mood) }
    val isMangaMood = mood == WinterRewindExportMood.MANGA
    val isEInkMood = palette.isEInkMono || mood == WinterRewindExportMood.EINK
    val outerShape = RoundedCornerShape(15.dp)
    val innerShape = RoundedCornerShape(9.dp)
    val rimBrush = remember(licPal) {
        Brush.linearGradient(listOf(licPal.rimStart, licPal.rimMid, licPal.rimEnd))
    }
    val metalBrush = remember(licPal) {
        Brush.horizontalGradient(listOf(licPal.metalStart, licPal.metalMid1, licPal.metalMid2, licPal.metalEnd))
    }
    val borderWidth = if (isMangaMood || isEInkMood) 2.dp else 1.5.dp
    val isRu = isWinterRussianLocale()
    val hrs4 = snapshot.hoursCount.coerceAtLeast(0).toString().padStart(4, '0')
    val vertSerial = "${snapshot.year} $hrs4 ${rank.serialSuffix}"
    val firstCoverModel = remember(snapshot.top5) { snapshot.top5.firstOrNull()?.toCoilCoverModel() }
    val genreShort = snapshot.genres.firstOrNull()?.let { "${it.name.substringBefore(" и ")} · ${it.pct}%" } ?: "—"
    val peakText = if (snapshot.isNewbie) "—" else snapshot.peakHourLabel
    val peakMonthVal = snapshot.monthlyCounts.maxOrNull() ?: 0
    val recText = when {
        snapshot.isNewbie -> "${snapshot.year + 1}"
        snapshot.marathonCount > 0 -> "${formatRewindInt(snapshot.marathonCount, isRu)} · ${snapshot.marathonDateLabel}"
        peakMonthVal > 0 && snapshot.peakMonthName.isNotBlank() ->
            "${formatRewindInt(peakMonthVal, isRu)} · ${snapshot.peakMonthName.lowercase()}"
        peakMonthVal > 0 -> formatRewindInt(peakMonthVal, isRu)
        else -> "${snapshot.year}"
    }
    val rarityText = if (isRu) {
        "${rankLabels.rarity} · ${snapshot.achievementsCount} дост."
    } else {
        "${rankLabels.rarity} · ${snapshot.achievementsCount} ach."
    }

    Box(
        modifier = modifier
            .width(width)
            .height(height)
            .clip(outerShape)
            .background(rimBrush, outerShape)
            .border(borderWidth, licPal.frameInk, outerShape)
            .padding(7.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(innerShape)
                .background(metalBrush, innerShape)
                .border(borderWidth, licPal.frameInk, innerShape)
                .mangaHalftoneOverlay(enabled = isMangaMood && !isEInkMood, inkColor = licPal.frameInk),
        ) {
            // Vertical magnetic stripe on the right
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 12.dp)
                    .width(22.dp)
                    .fillMaxHeight()
                    .background(licPal.frameInk),
            )

            // Vertical serial rail on left edge (swap measure constraints before 90deg rotation)
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 7.dp, bottom = 18.dp),
            ) {
                Text(
                    text = vertSerial,
                    color = licPal.frameInk,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.1.sp,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.rotate90ClockwiseLayout(),
                )
            }

            // L-bracket callout aligned to last 4 digits
            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 24.dp, bottom = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Canvas(modifier = Modifier.width(8.dp).height(34.dp)) {
                    val stroke = 1.5.dp.toPx()
                    drawLine(licPal.frameInk, Offset(0f, 0f), Offset(size.width, 0f), strokeWidth = stroke)
                    drawLine(
                        licPal.frameInk,
                        Offset(size.width, 0f),
                        Offset(size.width, size.height),
                        strokeWidth = stroke,
                    )
                    drawLine(
                        licPal.frameInk,
                        Offset(0f, size.height),
                        Offset(size.width, size.height),
                        strokeWidth = stroke,
                    )
                }
                Box(
                    modifier = Modifier
                        .width(10.dp)
                        .height(1.5.dp)
                        .background(licPal.frameInk),
                )
                Text(
                    text = stringResource(AYMR.strings.winter_rewind_lic_season_no),
                    color = licPal.frameInk,
                    fontSize = 7.5.sp,
                    fontWeight = FontWeight.Black,
                    lineHeight = 8.5.sp,
                    letterSpacing = 0.6.sp,
                )
            }

            // Center dossier column (compact so all 4 facts clear the bottom L-bracket)
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 34.dp, end = 40.dp, top = 10.dp, bottom = 56.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Box(
                    modifier = Modifier
                        .width(50.dp)
                        .height(70.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(licPal.frameInk)
                        .border(1.5.dp, licPal.frameInk, RoundedCornerShape(4.dp)),
                ) {
                    AsyncImage(
                        model = firstCoverModel ?: R.drawable.winter_rewind_yorknew_eyes,
                        placeholder = painterResource(R.drawable.winter_rewind_yorknew_eyes),
                        error = painterResource(R.drawable.winter_rewind_yorknew_eyes),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        colorFilter = if (isEInkMood) LicenseGrayscaleFilter else null,
                        modifier = Modifier.fillMaxSize(),
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .background(licPal.frameInk)
                            .padding(vertical = 1.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "ID #1",
                            color = palette.licensePaper,
                            fontSize = 7.5.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 0.6.sp,
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(palette.licensePaper, RoundedCornerShape(2.dp))
                        .border(1.2.dp, licPal.frameInk, RoundedCornerShape(2.dp))
                        .padding(horizontal = 6.dp, vertical = 3.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = snapshot.nickname.ifBlank { "TADAMI" },
                        color = licPal.frameInk,
                        fontFamily = FontFamily.Serif,
                        fontStyle = FontStyle.Italic,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = stringResource(AYMR.strings.winter_rewind_lic_sig_sub, snapshot.year.toString()),
                        color = palette.licenseMutedInk,
                        fontSize = 7.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    BackDossierFact(
                        stringResource(AYMR.strings.winter_rewind_lic_fact_peak),
                        peakText,
                        licPal.frameInk,
                        palette.licenseMutedInk,
                        palette.licenseLineAlpha,
                    )
                    BackDossierFact(
                        stringResource(AYMR.strings.winter_rewind_lic_fact_record),
                        recText,
                        licPal.frameInk,
                        palette.licenseMutedInk,
                        palette.licenseLineAlpha,
                    )
                    BackDossierFact(
                        stringResource(AYMR.strings.winter_rewind_lic_fact_genre),
                        genreShort,
                        licPal.frameInk,
                        palette.licenseMutedInk,
                        palette.licenseLineAlpha,
                    )
                    BackDossierFact(
                        stringResource(AYMR.strings.winter_rewind_lic_fact_rarity),
                        rarityText,
                        licPal.frameInk,
                        palette.licenseMutedInk,
                        palette.licenseLineAlpha,
                        showDivider = false,
                    )
                }
            }
        }
    }
}

@Composable
private fun BackDossierFact(
    label: String,
    value: String,
    inkColor: Color,
    mutedColor: Color,
    dividerColor: Color,
    showDivider: Boolean = true,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label.uppercase(),
            color = mutedColor,
            fontSize = 7.5.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.6.sp,
            maxLines = 1,
        )
        Text(
            text = value,
            color = inkColor,
            fontSize = 10.sp,
            fontWeight = FontWeight.Black,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (showDivider) {
            Spacer(Modifier.height(2.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(dividerColor),
            )
        }
    }
}

@Composable
fun Interactive3DLicenseCard(
    snapshot: WinterRewindSnapshot,
    rank: WinterRewindRankInfo,
    rankLabels: WinterRewindRankLabels,
    palette: WinterRewindPalette,
    showBack: Boolean,
    onToggleFace: () -> Unit,
    modifier: Modifier = Modifier,
    mood: WinterRewindExportMood = WinterRewindExportMood.YORKNEW,
    reduceMotion: Boolean = false,
) {
    val density = LocalDensity.current.density
    val scope = rememberCoroutineScope()
    val rotY = remember { Animatable(if (showBack) 180f else 0f) }
    val rotX = remember { Animatable(0f) }
    val disableMotion = palette.isEInk || reduceMotion || mood == WinterRewindExportMood.EINK
    val cardShape = RoundedCornerShape(15.dp)

    LaunchedEffect(showBack, disableMotion) {
        val targetY = if (showBack) 180f else 0f
        if (disableMotion) {
            rotY.snapTo(targetY)
            rotX.snapTo(0f)
        } else {
            rotY.animateTo(
                targetValue = targetY,
                animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow),
            )
            rotX.animateTo(0f, spring(dampingRatio = 1f, stiffness = Spring.StiffnessMedium))
        }
    }

    val gestureMod = if (palette.isEInk) {
        Modifier.clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = onToggleFace,
        )
    } else {
        Modifier
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onToggleFace,
            )
            .pointerInput(showBack) {
                var dragSumX = 0f
                detectDragGestures(
                    onDragStart = { dragSumX = 0f },
                    onDragEnd = {
                        val baseY = if (showBack) 180f else 0f
                        if (abs(dragSumX) > 120f) {
                            onToggleFace()
                        } else {
                            scope.launch {
                                rotY.animateTo(
                                    baseY,
                                    spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow),
                                )
                            }
                            scope.launch {
                                rotX.animateTo(0f, spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow))
                            }
                        }
                    },
                    onDragCancel = {
                        val baseY = if (showBack) 180f else 0f
                        scope.launch { rotY.animateTo(baseY) }
                        scope.launch { rotX.animateTo(0f) }
                    },
                ) { change, dragAmount ->
                    change.consume()
                    dragSumX += dragAmount.x
                    val baseY = if (showBack) 180f else 0f
                    scope.launch {
                        rotY.snapTo((baseY + dragSumX * 0.24f).coerceIn(baseY - 32f, baseY + 32f))
                    }
                    scope.launch {
                        rotX.snapTo((rotX.value - dragAmount.y * 0.14f).coerceIn(-18f, 18f))
                    }
                }
            }
    }

    val displayBack by remember(showBack, palette.isEInk) {
        derivedStateOf {
            if (palette.isEInk) showBack else abs(rotY.value) > 90f
        }
    }

    val sheenTint = palette.licensePaper

    Box(
        modifier = modifier
            .rewindBreathingFloat(enabled = !disableMotion, amplitudeDp = 3.dp, durationMs = 3800)
            .then(gestureMod)
            .graphicsLayer {
                if (!palette.isEInk) {
                    cameraDistance = 12f * density
                    rotationY = rotY.value
                    rotationX = rotX.value
                }
            }
            .clip(cardShape)
            .rewindSpecularSweep(
                enabled = !disableMotion && mood == WinterRewindExportMood.YORKNEW,
                tint = sheenTint.copy(alpha = 0.24f),
                periodMs = 4800,
            )
            .drawWithContent {
                drawContent()
                if (!disableMotion) {
                    val tilt = ((rotY.value % 180f).let { if (it > 90f) it - 180f else it }) / 32f
                    val strength = (abs(tilt) * 0.22f + abs(rotX.value / 18f) * 0.12f).coerceIn(0f, 0.30f)
                    if (strength > 0.01f) {
                        val center = size.width * (0.5f + tilt * 0.42f)
                        drawRect(
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    sheenTint.copy(alpha = strength),
                                    Color.Transparent,
                                ),
                                start = Offset(center - size.width * 0.28f, 0f),
                                end = Offset(center + size.width * 0.28f, size.height),
                            ),
                        )
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        if (displayBack) {
            Box(
                modifier = Modifier.graphicsLayer {
                    if (!palette.isEInk) rotationY = 180f
                },
            ) {
                TadamiLicenseCardBack(
                    snapshot = snapshot,
                    rank = rank,
                    rankLabels = rankLabels,
                    palette = palette,
                    mood = mood,
                    width = 244.dp,
                    height = 368.dp,
                )
            }
        } else {
            TadamiLicenseCardFront(
                snapshot = snapshot,
                rank = rank,
                rankLabels = rankLabels,
                palette = palette,
                mood = mood,
                width = 244.dp,
                height = 368.dp,
            )
        }
    }
}

@Composable
private fun TadamiMonogramCanvas(
    frameInk: Color,
    gemColor: Color,
    highlightColor: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val sx = size.width / 140f
        val sy = size.height / 96f
        val pillar = Path().apply {
            moveTo(12f * sx, 12f * sy)
            lineTo(128f * sx, 12f * sy)
            lineTo(128f * sx, 22f * sy)
            lineTo(112f * sx, 22f * sy)
            lineTo(112f * sx, 82f * sy)
            lineTo(99f * sx, 82f * sy)
            lineTo(99f * sx, 22f * sy)
            lineTo(41f * sx, 22f * sy)
            lineTo(41f * sx, 82f * sy)
            lineTo(28f * sx, 82f * sy)
            lineTo(28f * sx, 22f * sy)
            lineTo(12f * sx, 22f * sy)
            close()
        }
        drawPath(pillar, color = frameInk)
        drawRect(
            frameInk,
            topLeft = Offset(12f * sx, 76f * sy),
            size = androidx.compose.ui.geometry.Size(
                34f * sx,
                8f * sy,
            ),
        )
        drawRect(
            frameInk,
            topLeft = Offset(94f * sx, 76f * sy),
            size = androidx.compose.ui.geometry.Size(
                34f * sx,
                8f * sy,
            ),
        )
        val gem = Path().apply {
            moveTo(70f * sx, 22f * sy)
            lineTo(92f * sx, 52f * sy)
            lineTo(70f * sx, 84f * sy)
            lineTo(48f * sx, 52f * sy)
            close()
        }
        drawPath(gem, color = gemColor)
        val facet = Path().apply {
            moveTo(70f * sx, 22f * sy)
            lineTo(78f * sx, 52f * sy)
            lineTo(70f * sx, 84f * sy)
        }
        drawPath(facet, color = highlightColor.copy(alpha = 0.34f), style = Stroke(width = 1.5f * sx))
        drawPath(gem, color = frameInk, style = Stroke(width = 2.5f * sx))
    }
}

@Composable
private fun SteppedHatchingCanvas(
    inkColor: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val barWidth = 1.4.dp.toPx()
        val step = 3.6.dp.toPx()
        val wingCount = 8
        for (k in 0 until wingCount) {
            val h = size.height * (1f - k * 0.11f).coerceAtLeast(0.08f)
            val lx = 2.dp.toPx() + k * step
            val rx = size.width - 2.dp.toPx() - k * step - barWidth
            drawRect(
                inkColor,
                topLeft = Offset(lx, size.height - h),
                size = androidx.compose.ui.geometry.Size(barWidth, h),
            )
            drawRect(
                inkColor,
                topLeft = Offset(rx, size.height - h),
                size = androidx.compose.ui.geometry.Size(barWidth, h),
            )
        }
    }
}
