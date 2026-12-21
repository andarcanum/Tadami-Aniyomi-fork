package eu.kanade.presentation.seasonal.winter.treasury

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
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
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tadami.aurora.R
import eu.kanade.domain.ui.model.ThemeMode
import eu.kanade.presentation.seasonal.winter.NengajoEdition
import eu.kanade.presentation.seasonal.winter.isWinterRussianLocale
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private enum class ThemePreviewVariant(
    val mode: ThemeMode,
    val amoled: Boolean,
) {
    DARK(ThemeMode.DARK, false),
    LIGHT(ThemeMode.LIGHT, false),
    AMOLED(ThemeMode.DARK, true),
    ;

    fun label(isRussian: Boolean): String = when (this) {
        DARK -> if (isRussian) "Тёмная" else "Dark"
        LIGHT -> if (isRussian) "Светлая" else "Light"
        AMOLED -> "AMOLED"
    }

    fun cta(isRussian: Boolean): String = when (this) {
        DARK -> if (isRussian) "Применить тёмную тему" else "Apply dark theme"
        LIGHT -> if (isRussian) "Применить светлую тему" else "Apply light theme"
        AMOLED -> if (isRussian) "Применить AMOLED-тему" else "Apply AMOLED theme"
    }
}

@Composable
fun WinterTreasurySheets(
    activeRelic: WinterTreasuryRelic?,
    snapshot: WinterTreasurySnapshot,
    palette: WinterTreasuryPalette,
    onDismiss: () -> Unit,
    onOpenFullNengajo: () -> Unit = {},
    onApplyTheme: (ThemeMode, Boolean) -> Unit,
    onDisableTheme: () -> Unit,
    onToggleWashi: (Boolean) -> Unit,
    onToggleNovelLamp: (Boolean) -> Unit,
    onToggleRing: (Boolean) -> Unit,
    onPinHatsuyomiDemo: () -> Unit,
    onResetHatsuyomi: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val visibleRelic = activeRelic?.takeIf { it != WinterTreasuryRelic.NENGAJO }
    BackHandler(enabled = visibleRelic != null, onBack = onDismiss)

    var lastRelic by remember { mutableStateOf<WinterTreasuryRelic?>(visibleRelic) }
    if (visibleRelic != null) {
        lastRelic = visibleRelic
    }
    val displayedRelic = visibleRelic ?: lastRelic
    val visible = visibleRelic != null

    val density = LocalDensity.current
    val dismissThresholdPx = with(density) { 76.dp.toPx() }
    var dragOffsetY by remember(activeRelic) { mutableFloatStateOf(0f) }
    val animatedDragY by animateFloatAsState(
        targetValue = dragOffsetY,
        animationSpec = if (palette.isEInk) {
            tween(0)
        } else {
            spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = 0.86f)
        },
        label = "sheet_drag_y",
    )

    val isRussian = isWinterRussianLocale()
    val editionMeta = remember(snapshot.edition, isRussian) { winterEditionMeta(snapshot.edition, isRussian) }

    Box(modifier = modifier.fillMaxSize()) {
        // Scrim backdrop
        AnimatedVisibility(
            visible = visible,
            enter = if (palette.isEInk) EnterTransition.None else fadeIn(tween(220)),
            exit = if (palette.isEInk) ExitTransition.None else fadeOut(tween(180)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        if (palette.isEInk) palette.bg.copy(alpha = 0.92f) else Color(0xFF060504).copy(alpha = 0.62f),
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismiss,
                    ),
            )
        }

        // Bottom Sheet Panel
        AnimatedVisibility(
            visible = visible,
            enter = if (palette.isEInk) {
                EnterTransition.None
            } else {
                slideInVertically(
                    animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow),
                    initialOffsetY = { it },
                )
            },
            exit = if (palette.isEInk) {
                ExitTransition.None
            } else {
                slideOutVertically(
                    animationSpec = tween(220),
                    targetOffsetY = { it },
                )
            },
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            val sheetShape = RoundedCornerShape(
                topStart = if (palette.isEInk) 18.dp else 32.dp,
                topEnd = if (palette.isEInk) 18.dp else 32.dp,
            )
            val sheetBg = when {
                palette.isEInk -> Color(0xFFF7F7F5)
                palette.isAmoled -> Color(0xFF060807)
                palette.isDark -> Color(0xFF0F1412)
                else -> Color(0xFFFCFCF9)
            }
            val topBorderColor = when {
                palette.isEInk -> palette.einkBorder
                palette.isDark -> Color.White.copy(alpha = 0.16f)
                else -> Color(0xFF161B18).copy(alpha = 0.10f)
            }

            val draggableState = rememberDraggableState { delta ->
                dragOffsetY = (dragOffsetY + delta).coerceAtLeast(0f)
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp)
                    .offset { IntOffset(0, animatedDragY.roundToInt()) }
                    .clip(sheetShape)
                    .background(sheetBg, sheetShape)
                    .border(
                        width = if (palette.isEInk) 2.dp else 1.dp,
                        color = topBorderColor,
                        shape = sheetShape,
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    )
                    .navigationBarsPadding()
                    .padding(horizontal = 22.dp)
                    .padding(top = 12.dp, bottom = 22.dp),
            ) {
                // Drag Handle + Header swipe zone
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .draggable(
                            state = draggableState,
                            orientation = Orientation.Vertical,
                            onDragStopped = { velocity ->
                                if (dragOffsetY > dismissThresholdPx || velocity > 1100f) {
                                    onDismiss()
                                } else {
                                    dragOffsetY = 0f
                                }
                            },
                        ),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 36.dp, height = 4.dp)
                            .background(
                                color = when {
                                    palette.isEInk -> palette.einkBorder
                                    palette.isDark -> Color.White.copy(alpha = 0.24f)
                                    else -> Color(0xFF161B18).copy(alpha = 0.18f)
                                },
                                shape = CircleShape,
                            ),
                    )
                    Spacer(modifier = Modifier.height(16.dp))

                    if (displayedRelic != null) {
                        SheetHeader(
                            relic = displayedRelic,
                            editionName = editionMeta.nameRu,
                            year = snapshot.year,
                            palette = palette,
                            onDismiss = onDismiss,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Scrollable Body
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                ) {
                    when (displayedRelic) {
                        WinterTreasuryRelic.NENGAJO, null -> Unit
                        WinterTreasuryRelic.THEME -> ThemeSheetBody(
                            editionMeta = editionMeta,
                            themeApplied = snapshot.themeApplied,
                            palette = palette,
                            onApplyTheme = onApplyTheme,
                            onDisableTheme = onDisableTheme,
                        )
                        WinterTreasuryRelic.WASHI -> WashiSheetBody(
                            washiApplied = snapshot.washiApplied,
                            lampEnabled = snapshot.novelLampEnabled,
                            palette = palette,
                            onToggleLamp = onToggleNovelLamp,
                            onToggleWashi = onToggleWashi,
                        )
                        WinterTreasuryRelic.RING -> RingSheetBody(
                            editionMeta = editionMeta,
                            avatarUrl = snapshot.profileAvatarUrl,
                            ringEnabled = snapshot.ringEnabled,
                            palette = palette,
                            onToggleRing = onToggleRing,
                        )
                        WinterTreasuryRelic.HATSUYOMI -> HatsuyomiSheetBody(
                            editionName = editionMeta.nameRu,
                            year = snapshot.year,
                            title = snapshot.hatsuyomiTitle,
                            date = snapshot.hatsuyomiDate,
                            palette = palette,
                            canPinFromStats = !snapshot.stats?.topTitle.isNullOrBlank(),
                            onPinDemo = onPinHatsuyomiDemo,
                            onReset = onResetHatsuyomi,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SheetHeader(
    relic: WinterTreasuryRelic,
    editionName: String,
    year: Int,
    palette: WinterTreasuryPalette,
    onDismiss: () -> Unit,
) {
    val isRussian = isWinterRussianLocale()
    val (kicker, title, showLantern) = when (relic) {
        WinterTreasuryRelic.NENGAJO -> Triple(
            if (isRussian) "Коллекционная открытка · $editionName" else "Collectible postcard · $editionName",
            if (isRussian) "Нэнгадзё $year" else "Nengajō $year",
            true,
        )
        WinterTreasuryRelic.THEME -> Triple(
            if (isRussian) "Оформление приложения · Постоянная тема" else "App appearance · Permanent theme",
            if (isRussian) "Зимний очаг" else "Winter Hearth",
            false,
        )
        WinterTreasuryRelic.WASHI -> Triple(
            if (isRussian) "Фон читалки ранобэ · Текстура бумаги" else "Novel reader background · Paper texture",
            if (isRussian) "Бумага васи" else "Washi paper",
            false,
        )
        WinterTreasuryRelic.RING -> Triple(
            if (isRussian) "Живое кольцо профиля · $editionName" else "Profile avatar ring · $editionName",
            if (isRussian) "Ободок издания" else "Edition wreath",
            true,
        )
        WinterTreasuryRelic.HATSUYOMI -> Triple(
            if (isRussian) "Памятная запись · Первая книга года" else "Keepsake note · First read of the year",
            if (isRussian) "Первое чтение $year" else "First Read $year",
            false,
        )
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Text(
                    text = kicker,
                    color = palette.textMuted,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (showLantern) {
                    Icon(
                        imageVector = Icons.Outlined.AutoAwesome,
                        contentDescription = null,
                        tint = if (palette.isEInk) palette.text else palette.brassMuted,
                        modifier = Modifier.size(13.dp),
                    )
                }
            }
            Text(
                text = title,
                color = palette.text,
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.SemiBold,
                fontSize = 30.sp,
                lineHeight = 32.sp,
                letterSpacing = (-0.5).sp,
            )
        }

        val closeBrush = when {
            palette.isEInk -> null
            palette.isDark -> Brush.verticalGradient(
                listOf(Color(0xFF242E2A).copy(alpha = 0.72f), Color(0xFF121815).copy(alpha = 0.88f)),
            )
            else -> null
        }
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .clickable(onClick = onDismiss)
                .semantics {
                    role = Role.Button
                    contentDescription = if (isRussian) "Закрыть" else "Close"
                },
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .winterOpticalRim(
                        shape = CircleShape,
                        fillBrush = closeBrush,
                        fillColor = when {
                            palette.isEInk -> palette.surface
                            palette.isDark -> Color.Unspecified
                            else -> Color(0xFFF0EFEA)
                        },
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
                    imageVector = Icons.Rounded.Close,
                    contentDescription = null,
                    tint = palette.text,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
private fun SheetCtaButton(
    text: String,
    palette: WinterTreasuryPalette,
    modifier: Modifier = Modifier,
    isPrimary: Boolean = false,
    isDestructive: Boolean = false,
    isConfirming: Boolean = false,
    onClick: () -> Unit,
) {
    val fillBrush = when {
        palette.isEInk -> null
        isConfirming -> Brush.verticalGradient(listOf(Color(0xFFE5484D), Color(0xFFB82930)))
        isDestructive -> null
        isPrimary -> Brush.verticalGradient(listOf(palette.crimsonHi, palette.crimson, palette.crimsonLo))
        palette.isDark -> Brush.verticalGradient(listOf(Color(0xFF222C28).copy(alpha = 0.88f), Color(0xFF121815)))
        else -> Brush.verticalGradient(listOf(Color.White, Color(0xFFECECE4)))
    }
    val fillColor = when {
        palette.isEInk && isConfirming -> palette.einkBorder
        palette.isEInk && isDestructive -> palette.surface
        palette.isEInk && isPrimary -> palette.einkBorder
        palette.isEInk -> palette.surface
        isDestructive && !isConfirming -> Color(0xFFE5484D).copy(alpha = if (palette.isDark) 0.16f else 0.10f)
        else -> Color.Unspecified
    }
    val textColor = when {
        palette.isEInk && (isPrimary || isConfirming) -> palette.bg
        palette.isEInk -> palette.einkBorder
        isConfirming -> Color.White
        isDestructive -> if (palette.isDark) Color(0xFFFF9A9E) else Color(0xFF9E1C1C)
        isPrimary -> palette.onCrimson
        else -> palette.text
    }
    val rimTop = when {
        isPrimary -> Color(0xFFFFE0E4).copy(alpha = 0.48f)
        isDestructive -> Color(0xFFE5484D).copy(alpha = 0.44f)
        else -> palette.rimTop
    }
    val rimMid = when {
        isPrimary -> Color(0xFFFFD2D8).copy(alpha = 0.16f)
        isDestructive -> Color(0xFFE5484D).copy(alpha = 0.44f)
        else -> palette.rimMid
    }
    val rimBot = when {
        isDestructive -> Color(0xFFE5484D).copy(alpha = 0.44f)
        else -> palette.rimBot
    }

    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .height(50.dp)
            .then(
                if (palette.isEInk && isDestructive && !isConfirming) {
                    Modifier
                        .clip(CircleShape)
                        .background(fillColor)
                        .border(2.dp, palette.einkBorder, CircleShape)
                } else {
                    Modifier.winterOpticalRim(
                        shape = CircleShape,
                        fillBrush = fillBrush,
                        fillColor = fillColor,
                        rimTop = rimTop,
                        rimMid = rimMid,
                        rimBot = rimBot,
                        isEInk = palette.isEInk,
                        einkBorderColor = palette.einkBorder,
                        borderWidth = if (palette.isEInk) 1.5.dp else 1.dp,
                    )
                },
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp)
            .semantics { role = Role.Button },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = textColor,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

/* ── Sheet: Theme Preview (Тёмная / Светлая / AMOLED) ── */

@Composable
private fun ThemeSheetBody(
    editionMeta: WinterEditionMeta,
    themeApplied: Boolean,
    palette: WinterTreasuryPalette,
    onApplyTheme: (ThemeMode, Boolean) -> Unit,
    onDisableTheme: () -> Unit,
) {
    val initialVariant = remember(palette.isDark, palette.isAmoled) {
        when {
            palette.isAmoled -> ThemePreviewVariant.AMOLED
            palette.isDark -> ThemePreviewVariant.DARK
            else -> ThemePreviewVariant.LIGHT
        }
    }
    var selected by remember { mutableStateOf(initialVariant) }

    val previewBg = when {
        palette.isEInk -> Color(0xFFF7F7F5)
        selected == ThemePreviewVariant.DARK -> Color(0xFF0B100E)
        selected == ThemePreviewVariant.LIGHT -> Color(0xFFF4F5F0)
        else -> Color(0xFF000000)
    }
    val previewInk = when {
        palette.isEInk -> Color(0xFF111111)
        selected == ThemePreviewVariant.LIGHT -> Color(0xFF151C18)
        else -> Color(0xFFECEFE9)
    }
    val previewPrimary = when {
        palette.isEInk -> Color(0xFF111111)
        selected == ThemePreviewVariant.LIGHT -> Color(0xFF1F5E47)
        else -> Color(0xFF3E8E72)
    }
    val previewSecondary = when {
        palette.isEInk -> Color(0xFF111111)
        selected == ThemePreviewVariant.LIGHT -> Color(0xFFA82C3C)
        else -> Color(0xFFD14B5A)
    }
    val previewTertiary = when {
        palette.isEInk -> Color(0xFF111111)
        selected == ThemePreviewVariant.LIGHT -> Color(0xFF9E6B1E)
        else -> Color(0xFFE5B869)
    }
    val previewBorder = when {
        palette.isEInk -> palette.einkBorder
        selected == ThemePreviewVariant.LIGHT -> Color(0xFFCDD4CB)
        else -> Color(0xFF3D4E46)
    }
    val isRussian = isWinterRussianLocale()
    val imageFilter = if (palette.isEInk) EInkGrayscaleFilter else null
    val hokkaidoMeta = remember(isRussian) { winterEditionMeta(NengajoEdition.HOKKAIDO, isRussian) }
    val observatoryMeta = remember(isRussian) { winterEditionMeta(NengajoEdition.OBSERVATORY, isRussian) }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(previewBg)
                .border(if (palette.isEInk) 1.5.dp else 1.dp, previewBorder, RoundedCornerShape(20.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = if (isRussian) "Моя библиотека" else "My Library",
                        color = previewInk,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    if (!palette.isEInk) {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            listOf(previewPrimary, previewSecondary, previewTertiary).forEach { swatch ->
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .background(swatch, CircleShape)
                                        .border(0.8.dp, Color.White.copy(alpha = 0.28f), CircleShape),
                                )
                            }
                        }
                    }
                }
                Box(
                    modifier = Modifier
                        .background(previewSecondary, CircleShape)
                        .padding(horizontal = 10.dp, vertical = 3.dp),
                ) {
                    Text(
                        text = editionMeta.nameRu,
                        color = if (palette.isEInk) Color(0xFFF7F7F5) else Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(
                    (if (isRussian) "Ранобэ" else "Novels") to hokkaidoMeta.frontRes,
                    (if (isRussian) "Манга" else "Manga") to editionMeta.frontRes,
                    (if (isRussian) "Аниме" else "Anime") to observatoryMeta.frontRes,
                ).forEach { (label, resId) ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(108.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .border(
                                width = 1.dp,
                                color = if (palette.isEInk) palette.einkBorder else previewBorder.copy(alpha = 0.7f),
                                shape = RoundedCornerShape(11.dp),
                            ),
                    ) {
                        Image(
                            painter = painterResource(resId),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            colorFilter = imageFilter,
                            modifier = Modifier.fillMaxSize(),
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .background(
                                    Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.74f))),
                                )
                                .padding(horizontal = 6.dp, vertical = 5.dp),
                        ) {
                            Text(
                                text = label,
                                color = Color.White,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = if (palette.isEInk) palette.einkBorder else previewBorder.copy(alpha = 0.65f))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceAround,
            ) {
                Text(
                    if (isRussian) "Библиотека" else "Library",
                    color = previewPrimary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    if (isRussian) "Обзор" else "Browse",
                    color = previewInk.copy(alpha = 0.7f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    if (isRussian) "Сокровища" else "Treasury",
                    color = previewInk.copy(alpha = 0.7f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        // 3-variant segmented selector
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            ThemePreviewVariant.entries.forEach { variant ->
                val isSelected = selected == variant
                val bg = when {
                    palette.isEInk && isSelected -> palette.einkBorder
                    palette.isEInk -> palette.surface
                    isSelected -> palette.crimson.copy(alpha = 0.18f)
                    else -> Color(0xFFEBBF6E).copy(alpha = 0.06f)
                }
                val border = when {
                    palette.isEInk -> palette.einkBorder
                    isSelected -> palette.crimson
                    else -> palette.divider
                }
                val fg = when {
                    palette.isEInk && isSelected -> palette.bg
                    palette.isEInk -> palette.einkBorder
                    else -> palette.text
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(bg)
                        .border(if (isSelected || palette.isEInk) 1.5.dp else 1.dp, border, RoundedCornerShape(12.dp))
                        .clickable { selected = variant }
                        .semantics { role = Role.Tab },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = variant.label(isRussian),
                        color = fg,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                    )
                }
            }
        }

        val matchesCurrent = themeApplied && selected == initialVariant
        SheetCtaButton(
            text = if (matchesCurrent) {
                if (isRussian) "Отключить тему" else "Disable theme"
            } else {
                selected.cta(isRussian)
            },
            palette = palette,
            isPrimary = !matchesCurrent,
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                if (matchesCurrent) {
                    onDisableTheme()
                } else {
                    onApplyTheme(selected.mode, selected.amoled)
                }
            },
        )
    }
}

/* ── Sheet 3: Washi Paper + Desk Lamp Toggle ── */

@Composable
private fun WashiSheetBody(
    washiApplied: Boolean,
    lampEnabled: Boolean,
    palette: WinterTreasuryPalette,
    onToggleLamp: (Boolean) -> Unit,
    onToggleWashi: (Boolean) -> Unit,
) {
    val lampAlpha by animateFloatAsState(
        targetValue = if (lampEnabled && !palette.isEInk) 1f else 0f,
        animationSpec = if (palette.isEInk) tween(0) else tween(320),
        label = "washi_lamp_alpha",
    )

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(if (palette.isEInk) Color(0xFFF7F7F5) else Color(0xFFEFE7D8))
                .border(
                    width = if (palette.isEInk) 1.5.dp else 1.dp,
                    color = if (palette.isEInk) palette.einkBorder else Color(0xFFB08648).copy(alpha = 0.36f),
                    shape = RoundedCornerShape(20.dp),
                ),
        ) {
            if (!palette.isEInk) {
                Image(
                    painter = painterResource(R.drawable.winter_washi_paper_texture),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize(),
                )
                Canvas(modifier = Modifier.matchParentSize()) {
                    if (lampAlpha > 0.01f) {
                        drawRect(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    Color(0xFFFFCE76).copy(alpha = 0.50f * lampAlpha),
                                    Color(0xFFFFC05C).copy(alpha = 0.16f * lampAlpha),
                                    Color.Transparent,
                                ),
                                center = Offset(size.width * 0.86f, size.height * 0.10f),
                                radius = size.width * 0.90f,
                            ),
                        )
                    }
                }
            }

            val isRussian = isWinterRussianLocale()
            Column(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 22.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = if (isRussian) {
                        "Глава 1 · Ночь у бумажного окна"
                    } else {
                        "Chapter 1 · Night by the paper window"
                    },
                    color = if (palette.isEInk) palette.textMuted else Color(0xFF7C6A54),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = buildAnnotatedString {
                        if (isRussian) {
                            append(
                                "Снаружи тихо ложился январский снег. " +
                                    "Настольная лампа отбрасывала тёплый круг света на шероховатые волокна ",
                            )
                            withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { append("васи") }
                            append(" — ровно настолько яркий, чтобы сохранить зимнюю тишину комнаты.")
                        } else {
                            append(
                                "Outside, January snow fell softly. " +
                                    "The desk lamp cast a warm pool of light over the textured fibers of ",
                            )
                            withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { append("washi") }
                            append(" — just bright enough to preserve the quiet stillness of winter.")
                        }
                    },
                    color = if (palette.isEInk) palette.einkBorder else Color(0xFF272018),
                    fontFamily = FontFamily.Serif,
                    fontSize = 18.sp,
                    lineHeight = 26.sp,
                )
            }
        }

        // Desk lamp toggle row
        val thumbOffset by animateFloatAsState(
            targetValue = if (lampEnabled) 1f else 0f,
            animationSpec = if (palette.isEInk) tween(0) else spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium),
            label = "washi_switch_thumb",
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(
                    when {
                        palette.isEInk -> palette.surface
                        palette.isDark -> Color(0xFF181411).copy(alpha = 0.72f)
                        else -> Color.White
                    },
                )
                .border(
                    width = if (palette.isEInk) 1.5.dp else 1.dp,
                    color = if (palette.isEInk) palette.einkBorder else palette.divider,
                    shape = RoundedCornerShape(16.dp),
                )
                .clickable { onToggleLamp(!lampEnabled) }
                .padding(horizontal = 15.dp, vertical = 13.dp)
                .semantics { role = Role.Switch },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            val isRussian = isWinterRussianLocale()
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 12.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = if (isRussian) "Свет настольной лампы" else "Desk lamp light",
                    color = palette.text,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = if (isRussian) {
                        "Мягкое тёплое свечение в углу страницы"
                    } else {
                        "Soft warm glow from the corner of the page"
                    },
                    color = palette.textMuted,
                    fontSize = 11.sp,
                )
            }

            Box(
                modifier = Modifier
                    .size(width = 46.dp, height = 26.dp)
                    .clip(CircleShape)
                    .background(
                        when {
                            palette.isEInk && lampEnabled -> palette.einkBorder
                            palette.isEInk -> palette.surface
                            lampEnabled -> palette.spruce
                            else -> Color(0xFF8C8072).copy(alpha = 0.34f)
                        },
                    )
                    .then(
                        if (palette.isEInk) {
                            Modifier.border(1.5.dp, palette.einkBorder, CircleShape)
                        } else {
                            Modifier
                        },
                    )
                    .padding(3.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .offset(x = (20.dp * thumbOffset))
                        .background(
                            color = when {
                                palette.isEInk && lampEnabled -> palette.bg
                                palette.isEInk -> palette.einkBorder
                                else -> Color.White
                            },
                            shape = CircleShape,
                        ),
                )
            }
        }

        SheetCtaButton(
            text = if (isWinterRussianLocale()) {
                if (washiApplied) "Убрать из читалки" else "Включить в читалке"
            } else {
                if (washiApplied) "Remove from reader" else "Enable in reader"
            },
            palette = palette,
            isPrimary = !washiApplied,
            modifier = Modifier.fillMaxWidth(),
            onClick = { onToggleWashi(!washiApplied) },
        )
    }
}

/* ── Sheet: Edition Wreath Avatar Ring ── */

@Composable
private fun RingSheetBody(
    editionMeta: WinterEditionMeta,
    avatarUrl: String?,
    ringEnabled: Boolean,
    palette: WinterTreasuryPalette,
    onToggleRing: (Boolean) -> Unit,
) {
    val isRussian = isWinterRussianLocale()
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        WinterFiligreeAvatar(
            size = 180.dp,
            ringDrawableRes = editionMeta.ringDrawableRes,
            avatarUrl = avatarUrl,
            ringEnabled = ringEnabled,
            palette = palette,
            showHalo = true,
        )

        Text(
            text = if (isRussian) {
                "Новогодний венок издания «${editionMeta.nameRu}» вокруг вашего аватара"
            } else {
                "Holiday wreath of the ${editionMeta.nameRu} edition around your avatar"
            },
            color = palette.textMuted,
            fontSize = 13.sp,
            lineHeight = 18.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 12.dp),
        )

        SheetCtaButton(
            text = if (isRussian) {
                if (ringEnabled) "Снять ободок" else "Надеть ободок"
            } else {
                if (ringEnabled) "Remove wreath" else "Equip wreath"
            },
            palette = palette,
            isPrimary = !ringEnabled,
            modifier = Modifier.fillMaxWidth(),
            onClick = { onToggleRing(!ringEnabled) },
        )
    }
}

/* ── Sheet 5: Hatsuyomi Keepsake + Animated Wax Seal + 2-Step Safe Reset ── */

@Composable
private fun HatsuyomiSheetBody(
    editionName: String,
    year: Int,
    title: String,
    date: String,
    palette: WinterTreasuryPalette,
    canPinFromStats: Boolean,
    onPinDemo: () -> Unit,
    onReset: () -> Unit,
) {
    val pinned = title.isNotBlank()
    var confirmReset by remember(pinned) { mutableStateOf(false) }

    LaunchedEffect(confirmReset) {
        if (confirmReset) {
            delay(3500L)
            confirmReset = false
        }
    }

    val sealScale by animateFloatAsState(
        targetValue = if (pinned) 1f else 0.78f,
        animationSpec = if (palette.isEInk) {
            tween(0)
        } else {
            spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMediumLow)
        },
        label = "hatsuyomi_seal_scale",
    )
    val sealAlpha by animateFloatAsState(
        targetValue = if (pinned) 1f else 0.34f,
        animationSpec = if (palette.isEInk) tween(0) else tween(260),
        label = "hatsuyomi_seal_alpha",
    )

    val cardShape = RoundedCornerShape(20.dp)
    val cardBrush = when {
        palette.isEInk -> null
        palette.isDark -> Brush.verticalGradient(listOf(Color(0xFF19221E), Color(0xFF121815)))
        else -> Brush.verticalGradient(listOf(Color.White, Color(0xFFF4F3EE)))
    }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .winterOpticalRim(
                    shape = cardShape,
                    fillBrush = cardBrush,
                    fillColor = if (palette.isEInk) palette.surface else Color.Unspecified,
                    rimTop = palette.rimTop,
                    rimMid = palette.rimMid,
                    rimBot = palette.rimBot,
                    isEInk = palette.isEInk,
                    einkBorderColor = palette.einkBorder,
                    borderWidth = if (palette.isEInk) 2.dp else 1.dp,
                )
                .padding(horizontal = 20.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val isRussian = isWinterRussianLocale()
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (isRussian) "Выпуск I · $editionName" else "Issue I · $editionName",
                    color = palette.textMuted,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "初読",
                    color = if (palette.isEInk) palette.einkBorder else palette.crimsonHi,
                    fontFamily = FontFamily.Serif,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            Text(
                text = if (pinned) {
                    title
                } else {
                    if (isRussian) "Запись ещё не закреплена" else "No entry pinned yet"
                },
                color = palette.text,
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.SemiBold,
                fontSize = 26.sp,
                lineHeight = 29.sp,
            )

            Text(
                text = if (pinned) {
                    if (isRussian) {
                        "Первое прочитанное произведение $year года навсегда сохранено в вашей Сокровищнице."
                    } else {
                        "Your first read of $year is permanently kept in your Treasury."
                    }
                } else {
                    if (isRussian) {
                        "Откройте первую главу нового года — запись закрепится здесь вместе с оттиском печати."
                    } else {
                        "Open your first chapter of the new year to pin it here with a wax seal."
                    }
                },
                color = palette.textMuted,
                fontSize = 12.5.sp,
                lineHeight = 18.sp,
            )

            Spacer(modifier = Modifier.height(4.dp))
            HorizontalDivider(color = palette.divider)
            Spacer(modifier = Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = if (pinned && date.isNotBlank()) date else "—",
                        color = palette.text,
                        style = TextStyle(
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = "tnum",
                        ),
                    )
                    Text(
                        text = if (isRussian) "Дата чтения" else "Read date",
                        color = palette.textMuted,
                        fontSize = 11.sp,
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = editionName,
                        color = palette.text,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = if (isRussian) "Издание" else "Edition",
                        color = palette.textMuted,
                        fontSize = 11.sp,
                    )
                }

                // Animated crimson wax seal "27"
                Box(
                    modifier = Modifier
                        .size(60.dp)
                        .graphicsLayer {
                            scaleX = sealScale
                            scaleY = sealScale
                            rotationZ = if (pinned) -6f else -14f
                            alpha = sealAlpha
                        }
                        .clip(CircleShape)
                        .background(
                            brush = if (palette.isEInk) {
                                Brush.radialGradient(
                                    listOf(
                                        if (pinned) palette.einkBorder else palette.surface,
                                        if (pinned) palette.einkBorder else palette.surface,
                                    ),
                                )
                            } else {
                                Brush.radialGradient(
                                    colors = listOf(Color(0xFFE6765E), palette.crimson, Color(0xFF4D1914)),
                                )
                            },
                        )
                        .border(
                            width = 2.dp,
                            color = if (palette.isEInk) palette.einkBorder else Color(0xFFFFE0B9).copy(alpha = 0.56f),
                            shape = CircleShape,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    if (!palette.isEInk) {
                        Canvas(modifier = Modifier.fillMaxSize().padding(4.dp)) {
                            drawCircle(
                                color = Color(0xFFFFE0B9).copy(alpha = 0.42f),
                                style = Stroke(
                                    width = 1.dp.toPx(),
                                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 5f)),
                                ),
                            )
                        }
                    }
                    Text(
                        text = "27",
                        color = when {
                            palette.isEInk && pinned -> palette.bg
                            palette.isEInk -> palette.einkBorder
                            else -> Color(0xFFF9EBCE)
                        },
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                    )
                }
            }
        }

        val isRussian = isWinterRussianLocale()
        if (!pinned && canPinFromStats) {
            SheetCtaButton(
                text = if (isRussian) "Закрепить первое чтение" else "Pin first read",
                palette = palette,
                isPrimary = true,
                modifier = Modifier.fillMaxWidth(),
                onClick = onPinDemo,
            )
        } else if (pinned && com.tadami.aurora.BuildConfig.WINTER_LAB_ENABLED) {
            SheetCtaButton(
                text = if (isRussian) {
                    if (confirmReset) "Нажмите ещё раз для сброса" else "Сбросить запись (debug)"
                } else {
                    if (confirmReset) "Tap again to reset" else "Reset entry (debug)"
                },
                palette = palette,
                isDestructive = true,
                isConfirming = confirmReset,
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    if (confirmReset) {
                        confirmReset = false
                        onReset()
                    } else {
                        confirmReset = true
                    }
                },
            )
        }
    }
}
