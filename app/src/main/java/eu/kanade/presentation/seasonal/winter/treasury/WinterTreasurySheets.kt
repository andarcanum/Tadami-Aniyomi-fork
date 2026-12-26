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
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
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
import dev.icerock.moko.resources.StringResource
import eu.kanade.domain.ui.model.ThemeMode
import eu.kanade.presentation.seasonal.winter.NengajoEdition
import eu.kanade.presentation.seasonal.winter.WinterChimeTimbre
import eu.kanade.presentation.seasonal.winter.isWinterRussianLocale
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.i18n.stringResource
import kotlin.math.roundToInt

private enum class ThemePreviewVariant(
    val mode: ThemeMode,
    val amoled: Boolean,
) {
    DARK(ThemeMode.DARK, false),
    LIGHT(ThemeMode.LIGHT, false),
    AMOLED(ThemeMode.DARK, true),
    ;

    @Composable fun label(isRussian: Boolean): String = when (this) {
        DARK -> stringResource(AYMR.strings.winter_theme_var_dark)
        LIGHT -> stringResource(AYMR.strings.winter_theme_var_light)
        AMOLED -> "AMOLED"
    }

    @Composable fun cta(isRussian: Boolean): String = when (this) {
        DARK -> stringResource(AYMR.strings.winter_theme_apply_dark)
        LIGHT -> stringResource(AYMR.strings.winter_theme_apply_light)
        AMOLED -> stringResource(AYMR.strings.winter_m_sheets_001)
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
    onPinHatsuyomiTitle: (String) -> Unit = {},
    onResetHatsuyomi: () -> Unit,
    onSelectChimeTimbre: (String) -> Unit = {},
    onToggleAuroraSky: (Boolean) -> Unit = {},
    onToggleTriptychRing: (Boolean) -> Unit = {},
    onToggleLauncherIcon: (Boolean) -> Unit = {},
    activeTrophy: WinterSecretTrophy? = null,
    onDismissTrophy: () -> Unit = {},
    onToggleKotatsuPreset: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val visibleRelic = activeRelic?.takeIf { it != WinterTreasuryRelic.NENGAJO }
    val visibleTrophy = activeTrophy
    val closeActive: () -> Unit = {
        if (visibleTrophy != null) onDismissTrophy() else onDismiss()
    }
    BackHandler(enabled = visibleRelic != null || visibleTrophy != null, onBack = closeActive)

    var lastRelic by remember { mutableStateOf<WinterTreasuryRelic?>(visibleRelic) }
    var lastTrophy by remember { mutableStateOf<WinterSecretTrophy?>(visibleTrophy) }
    if (visibleTrophy != null) {
        lastTrophy = visibleTrophy
        lastRelic = null
    } else if (visibleRelic != null) {
        lastRelic = visibleRelic
        lastTrophy = null
    }
    val displayedTrophy = visibleTrophy ?: lastTrophy
    val displayedRelic = visibleRelic ?: lastRelic
    val visible = visibleRelic != null || visibleTrophy != null

    val density = LocalDensity.current
    val dismissThresholdPx = with(density) { 76.dp.toPx() }
    var dragOffsetY by remember(activeRelic, activeTrophy) { mutableFloatStateOf(0f) }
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
                        onClick = closeActive,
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
                    .then(
                        if (palette.isEInk) {
                            Modifier.border(width = 2.dp, color = topBorderColor, shape = sheetShape)
                        } else {
                            Modifier.background(
                                Brush.verticalGradient(
                                    0.00f to Color.White.copy(alpha = if (palette.isDark) 0.08f else 0.65f),
                                    0.10f to Color.Transparent,
                                ),
                                sheetShape,
                            )
                        },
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
                                    closeActive()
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

                    if (displayedTrophy != null) {
                        TrophySheetHeader(
                            trophy = displayedTrophy,
                            palette = palette,
                            onDismiss = closeActive,
                        )
                    } else if (displayedRelic != null) {
                        SheetHeader(
                            relic = displayedRelic,
                            editionName = editionMeta.nameRu,
                            year = snapshot.year,
                            palette = palette,
                            onDismiss = closeActive,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                WinterTreasuryOrnamentalDivider(palette = palette)
                Spacer(modifier = Modifier.height(14.dp))

                // Scrollable Body
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                ) {
                    if (displayedTrophy != null) {
                        when (displayedTrophy) {
                            WinterSecretTrophy.KOTATSU -> KotatsuTrophySheetBody(
                                enabled = snapshot.kotatsuPresetEnabled,
                                palette = palette,
                                onToggle = onToggleKotatsuPreset,
                                onClose = closeActive,
                            )
                            WinterSecretTrophy.ICON_2027 -> Icon2027TrophySheetBody(
                                enabled = snapshot.launcherIconEnabled,
                                palette = palette,
                                onToggle = onToggleLauncherIcon,
                                onClose = closeActive,
                            )
                            WinterSecretTrophy.AURORA_SKY -> AuroraTrophySheetBody(
                                enabled = snapshot.auroraSkyEnabled,
                                palette = palette,
                                onToggle = onToggleAuroraSky,
                                onClose = closeActive,
                            )
                            WinterSecretTrophy.FURIN_CHIME -> ChimeTrophySheetBody(
                                activeTimbre = snapshot.secretChimeTimbre,
                                palette = palette,
                                onSelectTimbre = onSelectChimeTimbre,
                                onClose = closeActive,
                            )
                        }
                    } else {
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
                                triptychRingUnlocked = snapshot.triptychRingUnlocked,
                                triptychRingEquipped = snapshot.triptychRingEquipped,
                                palette = palette,
                                onToggleRing = onToggleRing,
                                onToggleTriptychRing = onToggleTriptychRing,
                            )
                            WinterTreasuryRelic.HATSUYOMI -> HatsuyomiSheetBody(
                                editionName = editionMeta.nameRu,
                                year = snapshot.year,
                                title = snapshot.hatsuyomiTitle,
                                date = snapshot.hatsuyomiDate,
                                snapshot = snapshot,
                                palette = palette,
                                canPinFromStats = !snapshot.stats?.topTitle.isNullOrBlank() ||
                                    snapshot.triptychCompleteCount > 0,
                                onPinDemo = onPinHatsuyomiDemo,
                                onPinTitle = onPinHatsuyomiTitle,
                                onReset = onResetHatsuyomi,
                            )
                        }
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
    val (kicker, title) = when (relic) {
        WinterTreasuryRelic.NENGAJO -> Pair(
            stringResource(AYMR.strings.winter_m_sheets_002, editionName),
            stringResource(AYMR.strings.winter_m_sheets_003, (year).toString()),
        )
        WinterTreasuryRelic.THEME -> Pair(
            stringResource(AYMR.strings.winter_m_sheets_004),
            stringResource(AYMR.strings.winter_hearth_title),
        )
        WinterTreasuryRelic.WASHI -> Pair(
            stringResource(AYMR.strings.winter_m_sheets_005),
            stringResource(AYMR.strings.winter_relic_washi_full),
        )
        WinterTreasuryRelic.RING -> Pair(
            stringResource(AYMR.strings.winter_m_sheets_006, editionName),
            stringResource(AYMR.strings.winter_m_sheets_007),
        )
        WinterTreasuryRelic.HATSUYOMI -> Pair(
            stringResource(AYMR.strings.winter_m_sheets_008),
            stringResource(AYMR.strings.winter_m_sheets_009, (year).toString()),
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
            Text(
                text = kicker,
                color = if (palette.isEInk) palette.textMuted else palette.brassMuted,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = title,
                color = palette.text,
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.SemiBold,
                fontSize = 24.sp,
                lineHeight = 28.sp,
                letterSpacing = (-0.4).sp,
            )
        }

        val closeBrush = when {
            palette.isEInk -> null
            palette.isDark -> Brush.verticalGradient(
                listOf(Color(0xFF242E2A).copy(alpha = 0.72f), Color(0xFF121815).copy(alpha = 0.88f)),
            )
            else -> null
        }
        val closeCd = stringResource(AYMR.strings.winter_m_sheets_010)
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .clickable(onClick = onDismiss)
                .semantics {
                    role = Role.Button
                    contentDescription = closeCd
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
internal fun SheetCtaButton(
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
                when {
                    palette.isEInk && isDestructive && !isConfirming ->
                        Modifier
                            .clip(CircleShape)
                            .background(fillColor)
                            .border(2.dp, palette.einkBorder, CircleShape)
                    palette.isEInk -> Modifier.winterOpticalRim(
                        shape = CircleShape,
                        fillBrush = fillBrush,
                        fillColor = fillColor,
                        rimTop = rimTop,
                        rimMid = rimMid,
                        rimBot = rimBot,
                        isEInk = true,
                        einkBorderColor = palette.einkBorder,
                        borderWidth = 1.5.dp,
                    )
                    fillBrush != null ->
                        Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(fillBrush, RoundedCornerShape(14.dp))
                    else ->
                        Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(fillColor, RoundedCornerShape(14.dp))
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
                .then(
                    if (palette.isEInk) {
                        Modifier.border(1.5.dp, previewBorder, RoundedCornerShape(20.dp))
                    } else {
                        Modifier
                    },
                )
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = stringResource(AYMR.strings.winter_m_sheets_011),
                        color = previewInk,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (!palette.isEInk && !(themeApplied && selected == initialVariant)) {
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (themeApplied && selected == initialVariant) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(
                                    if (palette.isEInk) palette.einkBorder else palette.spruceSoft,
                                    CircleShape,
                                )
                                .border(
                                    width = 1.dp,
                                    color = if (palette.isEInk) {
                                        palette.einkBorder
                                    } else {
                                        palette.spruce.copy(
                                            alpha = 0.55f,
                                        )
                                    },
                                    shape = CircleShape,
                                )
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                        ) {
                            Text(
                                text = stringResource(AYMR.strings.winter_m_sheets_012),
                                color = if (palette.isEInk) palette.bg else palette.spruceInk,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                            )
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
                            maxLines = 1,
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(
                    (stringResource(AYMR.strings.winter_m_sheets_013)) to hokkaidoMeta.frontRes,
                    (stringResource(AYMR.strings.winter_triptych_slot_manga)) to editionMeta.frontRes,
                    (stringResource(AYMR.strings.winter_triptych_slot_anime)) to observatoryMeta.frontRes,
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
                    stringResource(AYMR.strings.winter_m_sheets_014),
                    color = previewPrimary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    stringResource(AYMR.strings.winter_m_sheets_015),
                    color = previewInk.copy(alpha = 0.7f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    stringResource(AYMR.strings.winter_m_sheets_016),
                    color = previewInk.copy(alpha = 0.7f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        // 3-variant segmented selector
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(
                    if (palette.isEInk) palette.surface else palette.text.copy(alpha = 0.06f),
                    RoundedCornerShape(14.dp),
                )
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            ThemePreviewVariant.entries.forEach { variant ->
                val isSelected = selected == variant
                val bg = when {
                    palette.isEInk && isSelected -> palette.einkBorder
                    palette.isEInk -> palette.surface
                    isSelected -> palette.brassMuted.copy(alpha = 0.22f)
                    else -> Color.Transparent
                }
                val fg = when {
                    palette.isEInk && isSelected -> palette.bg
                    palette.isEInk -> palette.einkBorder
                    isSelected -> palette.text
                    else -> palette.textMuted
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(bg, RoundedCornerShape(10.dp))
                        .then(
                            if (palette.isEInk) {
                                Modifier.border(1.dp, palette.einkBorder, RoundedCornerShape(10.dp))
                            } else if (isSelected) {
                                Modifier.border(1.dp, palette.brassMuted.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                            } else {
                                Modifier
                            },
                        )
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
                stringResource(AYMR.strings.winter_m_sheets_017)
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
                    text = stringResource(AYMR.strings.winter_m_sheets_018),
                    color = if (palette.isEInk) palette.textMuted else Color(0xFF7C6A54),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = buildAnnotatedString {
                        append(stringResource(AYMR.strings.winter_washi_sample_p1))
                        withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                            append(stringResource(AYMR.strings.winter_washi_sample_word))
                        }
                        append(stringResource(AYMR.strings.winter_washi_sample_p2))
                    },
                    color = if (palette.isEInk) palette.einkBorder else Color(0xFF272018),
                    fontFamily = FontFamily.Serif,
                    fontSize = 18.sp,
                    lineHeight = 26.sp,
                )
            }
        }

        // Desk lamp toggle row
        WinterTreasuryOrnamentalDivider(palette = palette)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onToggleLamp(!lampEnabled) }
                .padding(vertical = 10.dp)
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
                    text = stringResource(AYMR.strings.winter_m_sheets_019),
                    color = palette.text,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = stringResource(AYMR.strings.winter_m_sheets_020),
                    color = palette.textMuted,
                    fontSize = 11.sp,
                )
            }

            WinterTactileSwitch(checked = lampEnabled, palette = palette)
        }
        WinterSheetHairline(palette = palette)

        SheetCtaButton(
            text = stringResource(
                if (washiApplied) AYMR.strings.winter_washi_disable else AYMR.strings.winter_washi_enable,
            ),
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
    triptychRingUnlocked: Boolean,
    triptychRingEquipped: Boolean,
    palette: WinterTreasuryPalette,
    onToggleRing: (Boolean) -> Unit,
    onToggleTriptychRing: (Boolean) -> Unit,
) {
    val isRussian = isWinterRussianLocale()
    val activeRingRes = if (triptychRingUnlocked && triptychRingEquipped) {
        R.drawable.winter_ring_triptych_aurora
    } else {
        editionMeta.ringDrawableRes
    }
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        WinterFiligreeAvatar(
            size = 180.dp,
            ringDrawableRes = activeRingRes,
            avatarUrl = avatarUrl,
            ringEnabled = ringEnabled,
            palette = palette,
            showHalo = true,
        )

        Text(
            text = if (triptychRingUnlocked && triptychRingEquipped) {
                stringResource(AYMR.strings.winter_triptych_ring_caption)
            } else {
                stringResource(AYMR.strings.winter_m_sheets_021, editionMeta.nameRu)
            },
            color = palette.textMuted,
            fontSize = 13.sp,
            lineHeight = 18.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 12.dp),
        )

        WinterTreasuryOrnamentalDivider(palette = palette)

        if (triptychRingUnlocked) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        if (palette.isEInk) palette.surface else palette.text.copy(alpha = 0.06f),
                        RoundedCornerShape(14.dp),
                    )
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                val options = listOf(
                    false to (stringResource(AYMR.strings.winter_m_sheets_022)),
                    true to stringResource(AYMR.strings.winter_triptych_ring_title),
                )
                options.forEach { (isTriptych, optLabel) ->
                    val active = triptychRingEquipped == isTriptych
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                when {
                                    palette.isEInk && active -> palette.einkBorder
                                    active -> palette.brassMuted.copy(alpha = 0.22f)
                                    else -> Color.Transparent
                                },
                                RoundedCornerShape(10.dp),
                            )
                            .then(
                                if (palette.isEInk) {
                                    Modifier.border(1.dp, palette.einkBorder, RoundedCornerShape(10.dp))
                                } else {
                                    Modifier
                                },
                            )
                            .clickable { if (!active) onToggleTriptychRing(isTriptych) }
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = optLabel,
                            color = when {
                                palette.isEInk && active -> palette.bg
                                active -> palette.text
                                else -> palette.textMuted
                            },
                            fontSize = 12.sp,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        SheetCtaButton(
            text = stringResource(
                if (ringEnabled) AYMR.strings.winter_ring_remove else AYMR.strings.winter_ring_wear,
            ),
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
    snapshot: WinterTreasurySnapshot,
    palette: WinterTreasuryPalette,
    canPinFromStats: Boolean,
    onPinDemo: () -> Unit,
    onPinTitle: (String) -> Unit,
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
                    text = stringResource(AYMR.strings.winter_scene_issue_sub, editionName),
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
                    stringResource(AYMR.strings.winter_m_sheets_023)
                },
                color = palette.text,
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.SemiBold,
                fontSize = 26.sp,
                lineHeight = 29.sp,
            )

            Text(
                text = if (pinned) {
                    stringResource(AYMR.strings.winter_m_sheets_024, (year).toString())
                } else {
                    stringResource(AYMR.strings.winter_m_sheets_025)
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
                        text = stringResource(AYMR.strings.winter_m_sheets_026),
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
                        text = stringResource(AYMR.strings.winter_m_sheets_027),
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
        val candidateTitles =
            remember(
                snapshot.stats?.topTitle,
                snapshot.triptychMangaTitle,
                snapshot.triptychAnimeTitle,
                snapshot.triptychNovelTitle,
            ) {
                buildList {
                    snapshot.stats?.topTitle?.trim()?.takeIf { it.isNotBlank() }?.let(::add)
                    snapshot.triptychMangaTitle.trim().takeIf { it.isNotBlank() }?.let(::add)
                    snapshot.triptychAnimeTitle.trim().takeIf { it.isNotBlank() }?.let(::add)
                    snapshot.triptychNovelTitle.trim().takeIf { it.isNotBlank() }?.let(::add)
                }.distinct()
            }
        if (!pinned && canPinFromStats) {
            SheetCtaButton(
                text = stringResource(AYMR.strings.winter_m_sheets_028),
                palette = palette,
                isPrimary = true,
                modifier = Modifier.fillMaxWidth(),
                onClick = onPinDemo,
            )
        } else if (pinned && candidateTitles.size > 1) {
            SheetCtaButton(
                text = stringResource(AYMR.strings.winter_m_sheets_029),
                palette = palette,
                isPrimary = false,
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    val idx = candidateTitles.indexOf(title.trim())
                    val next = candidateTitles[(idx + 1) % candidateTitles.size]
                    onPinTitle(next)
                },
            )
        }
        if (pinned && com.tadami.aurora.BuildConfig.WINTER_LAB_ENABLED) {
            SheetCtaButton(
                text = stringResource(
                    if (confirmReset) {
                        AYMR.strings.winter_hatsuyomi_reset_confirm
                    } else {
                        AYMR.strings.winter_hatsuyomi_reset_debug
                    },
                ),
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

        // Triptych of First Snow: 3 optional cross-media slots (Manga / Anime / Novel)
        WinterTreasuryOrnamentalDivider(palette = palette)
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(AYMR.strings.winter_triptych_title),
                    color = palette.text,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = stringResource(AYMR.strings.winter_triptych_progress, snapshot.triptychCompleteCount),
                    color = if (palette.isEInk) palette.text else palette.brassMuted,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            val slots = listOf(
                stringResource(AYMR.strings.winter_triptych_slot_manga) to snapshot.triptychMangaTitle,
                stringResource(AYMR.strings.winter_triptych_slot_anime) to snapshot.triptychAnimeTitle,
                stringResource(AYMR.strings.winter_triptych_slot_novel) to snapshot.triptychNovelTitle,
            )
            slots.forEachIndexed { idx, (slotLabel, slotTitle) ->
                val filled = slotTitle.isNotBlank()
                val isSelected = filled && title == slotTitle
                if (idx > 0) {
                    WinterSheetHairline(palette = palette)
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (filled) {
                                Modifier.clickable { onPinTitle(slotTitle) }
                            } else {
                                Modifier
                            },
                        )
                        .padding(vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (isSelected) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .background(
                                        if (palette.isEInk) palette.einkBorder else palette.brassMuted,
                                        CircleShape,
                                    ),
                            )
                        }
                        Text(
                            text = slotLabel,
                            color = if (isSelected) palette.text else palette.textMuted,
                            fontSize = 12.sp,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        )
                    }
                    Text(
                        text = if (filled) slotTitle else stringResource(AYMR.strings.winter_triptych_empty, slotLabel),
                        color = when {
                            isSelected -> palette.text
                            filled -> palette.crimson
                            else -> palette.textMuted
                        },
                        fontSize = 12.sp,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(start = 12.dp),
                    )
                }
            }
        }
    }
}

@Composable
internal fun WinterTreasuryOrnamentalDivider(palette: WinterTreasuryPalette) {
    Spacer(
        modifier = Modifier
            .fillMaxWidth()
            .height(6.dp)
            .drawWithCache {
                val cy = size.height / 2f
                val mid = size.width / 2f
                if (palette.isEInk) {
                    val start = Offset(0f, cy)
                    val end = Offset(size.width, cy)
                    val sw = 1.dp.toPx()
                    return@drawWithCache onDrawBehind {
                        drawLine(palette.einkBorder, start, end, strokeWidth = sw)
                    }
                }
                val lineColor = palette.brassMuted.copy(alpha = 0.34f)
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
                val diamondColor = palette.brassMuted.copy(alpha = 0.70f)
                val diamondStroke = Stroke(width = 0.85.dp.toPx())
                onDrawBehind {
                    drawLine(leftBrush, leftStart, leftEnd, strokeWidth = lineSw)
                    drawLine(rightBrush, rightStart, rightEnd, strokeWidth = lineSw)
                    drawPath(diamond, diamondColor, style = diamondStroke)
                }
            },
    )
}

@Composable
private fun WinterSheetHairline(palette: WinterTreasuryPalette) {
    HorizontalDivider(
        thickness = if (palette.isEInk) 1.dp else 0.75.dp,
        color = if (palette.isEInk) palette.einkBorder else palette.text.copy(alpha = 0.09f),
    )
}

@Composable
private fun WinterTactileSwitch(
    checked: Boolean,
    palette: WinterTreasuryPalette,
) {
    val thumbOffset by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = if (palette.isEInk) {
            tween(0)
        } else {
            spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium)
        },
        label = "winter_tactile_switch",
    )
    Box(
        modifier = Modifier
            .size(width = 46.dp, height = 26.dp)
            .clip(CircleShape)
            .background(
                when {
                    palette.isEInk && checked -> palette.einkBorder
                    palette.isEInk -> palette.surface
                    checked -> palette.spruce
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
                        palette.isEInk && checked -> palette.bg
                        palette.isEInk -> palette.einkBorder
                        else -> Color.White
                    },
                    shape = CircleShape,
                ),
        )
    }
}

@Composable
private fun TrophySheetHeader(
    trophy: WinterSecretTrophy,
    palette: WinterTreasuryPalette,
    onDismiss: () -> Unit,
) {
    val isRussian = isWinterRussianLocale()
    val (kicker, title) = when (trophy) {
        WinterSecretTrophy.KOTATSU -> (stringResource(AYMR.strings.winter_m_sheets_030)) to
            (stringResource(AYMR.strings.winter_trophy_kotatsu_title))
        WinterSecretTrophy.ICON_2027 -> (stringResource(AYMR.strings.winter_m_sheets_031)) to
            (stringResource(AYMR.strings.winter_launcher_icon_title))
        WinterSecretTrophy.AURORA_SKY -> (stringResource(AYMR.strings.winter_m_sheets_032)) to
            stringResource(AYMR.strings.winter_aurora_sky_title)
        WinterSecretTrophy.FURIN_CHIME -> (stringResource(AYMR.strings.winter_m_sheets_033)) to
            (stringResource(AYMR.strings.winter_trophy_chime_title))
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = kicker,
                color = if (palette.isEInk) palette.textMuted else palette.brassMuted,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = title,
                color = palette.text,
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.SemiBold,
                fontSize = 24.sp,
                lineHeight = 28.sp,
                letterSpacing = (-0.4).sp,
            )
        }
        val closeBrush = when {
            palette.isEInk -> null
            palette.isDark -> Brush.verticalGradient(
                listOf(Color(0xFF242E2A).copy(alpha = 0.72f), Color(0xFF121815).copy(alpha = 0.88f)),
            )
            else -> null
        }
        val closeCd = stringResource(AYMR.strings.winter_m_sheets_010)
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .clickable(onClick = onDismiss)
                .semantics {
                    role = Role.Button
                    contentDescription = closeCd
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
private fun KotatsuTrophySheetBody(
    enabled: Boolean,
    palette: WinterTreasuryPalette,
    onToggle: (Boolean) -> Unit,
    onClose: () -> Unit,
) {
    val isRussian = isWinterRussianLocale()
    var splitFraction by remember { mutableFloatStateOf(0.42f) }
    var previewWidthPx by remember { mutableFloatStateOf(1f) }
    val splitShape = RoundedCornerShape(18.dp)
    val splitSliderCd = stringResource(AYMR.strings.winter_m_sheets_034)

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(248.dp)
                .clip(splitShape)
                .background(if (palette.isEInk) palette.surface else Color(0xFF141816))
                .then(
                    if (palette.isEInk) {
                        Modifier.border(1.5.dp, palette.einkBorder, splitShape)
                    } else {
                        Modifier
                            .onSizeChanged { previewWidthPx = it.width.toFloat().coerceAtLeast(1f) }
                            .pointerInput(Unit) {
                                awaitEachGesture {
                                    val down = awaitFirstDown(requireUnconsumed = false)
                                    val dragStart = awaitHorizontalTouchSlopOrCancellation(down.id) { change, over ->
                                        change.consume()
                                        splitFraction = (splitFraction + over / previewWidthPx).coerceIn(0.06f, 0.94f)
                                    }
                                    if (dragStart != null) {
                                        horizontalDrag(dragStart.id) { change ->
                                            val delta = change.position.x - change.previousPosition.x
                                            change.consume()
                                            splitFraction =
                                                (splitFraction + delta / previewWidthPx).coerceIn(0.06f, 0.94f)
                                        }
                                    } else {
                                        // Pure tap jumps the split cleanly without fighting drag slop.
                                        splitFraction = (down.position.x / previewWidthPx).coerceIn(0.06f, 0.94f)
                                    }
                                }
                            }
                            .semantics {
                                contentDescription = splitSliderCd
                                progressBarRangeInfo = ProgressBarRangeInfo(splitFraction, 0f..1f)
                                setProgress { target ->
                                    splitFraction = target.coerceIn(0.06f, 0.94f)
                                    true
                                }
                            }
                    },
                ),
        ) {
            // Base layer: original monochrome manga ink.
            Image(
                painter = painterResource(R.drawable.winter_kotatsu_manga_preview),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                colorFilter = if (palette.isEInk) EInkGrayscaleFilter else null,
                modifier = Modifier.fillMaxSize(),
            )
            if (!palette.isEInk) {
                // Right clipped layer: warm amber Kotatsu Light multiply tint + gentle lamp glow.
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .drawWithContent {
                            val splitX = size.width * splitFraction
                            clipRect(left = splitX) {
                                this@drawWithContent.drawContent()
                            }
                        },
                ) {
                    Image(
                        painter = painterResource(R.drawable.winter_kotatsu_manga_preview),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawRect(
                            color = Color(0xFFEFD7B4).copy(alpha = 0.92f),
                            blendMode = BlendMode.Multiply,
                        )
                        drawCircle(
                            brush = Brush.radialGradient(
                                0f to Color(0xFFFFCA6E).copy(alpha = 0.28f),
                                1f to Color.Transparent,
                                center = Offset(size.width * 0.34f, size.height * 0.16f),
                                radius = size.width * 0.72f,
                            ),
                            center = Offset(size.width * 0.34f, size.height * 0.16f),
                            radius = size.width * 0.72f,
                        )
                    }
                }
                // Vertical brass divider line + tactile 44dp hit-zone handle.
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val splitX = size.width * splitFraction
                    val cy = size.height * 0.5f
                    drawLine(
                        color = palette.brassMuted.copy(alpha = 0.92f),
                        start = Offset(splitX, 0f),
                        end = Offset(splitX, size.height),
                        strokeWidth = 1.6.dp.toPx(),
                    )
                    drawCircle(
                        color = Color(0xDD101613),
                        radius = 15.dp.toPx(),
                        center = Offset(splitX, cy),
                    )
                    drawCircle(
                        color = palette.brassMuted,
                        radius = 15.dp.toPx(),
                        center = Offset(splitX, cy),
                        style = Stroke(width = 1.4.dp.toPx()),
                    )
                    val chev = 4.dp.toPx()
                    val gap = 4.dp.toPx()
                    val arrowPath = Path().apply {
                        moveTo(splitX - gap, cy - chev)
                        lineTo(splitX - gap - chev, cy)
                        lineTo(splitX - gap, cy + chev)
                        moveTo(splitX + gap, cy - chev)
                        lineTo(splitX + gap + chev, cy)
                        lineTo(splitX + gap, cy + chev)
                    }
                    drawPath(
                        path = arrowPath,
                        color = Color(0xFFF6F1E6),
                        style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round),
                    )
                }
                Text(
                    text = stringResource(AYMR.strings.winter_m_sheets_035),
                    color = Color(0xFFF6F1E6),
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(10.dp)
                        .clip(CircleShape)
                        .background(Color(0xB80C1211), CircleShape)
                        .padding(horizontal = 9.dp, vertical = 4.dp),
                )
                Text(
                    text = stringResource(AYMR.strings.winter_m_sheets_036),
                    color = Color(0xFFF6F1E6),
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(10.dp)
                        .clip(CircleShape)
                        .background(Color(0xB80C1211), CircleShape)
                        .padding(horizontal = 9.dp, vertical = 4.dp),
                )
            } else {
                Text(
                    text = if (enabled) {
                        stringResource(AYMR.strings.winter_m_sheets_037)
                    } else {
                        stringResource(AYMR.strings.winter_m_sheets_038)
                    },
                    color = palette.bg,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(10.dp)
                        .clip(CircleShape)
                        .background(palette.einkBorder, CircleShape)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
        }
        WinterSheetHairline(palette = palette)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onToggle(!enabled) }
                .padding(vertical = 8.dp)
                .semantics { role = Role.Switch },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                Text(
                    text = stringResource(AYMR.strings.winter_kotatsu_title),
                    color = palette.text,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = stringResource(AYMR.strings.winter_kotatsu_desc),
                    color = palette.textMuted,
                    fontSize = 11.sp,
                )
            }
            WinterTactileSwitch(checked = enabled, palette = palette)
        }
        SheetCtaButton(
            text = stringResource(AYMR.strings.winter_m_sheets_039),
            palette = palette,
            isPrimary = true,
            modifier = Modifier.fillMaxWidth(),
            onClick = onClose,
        )
    }
}

@Composable
private fun Icon2027TrophySheetBody(
    enabled: Boolean,
    palette: WinterTreasuryPalette,
    onToggle: (Boolean) -> Unit,
    onClose: () -> Unit,
) {
    val isRussian = isWinterRussianLocale()
    var iconSwitchPending by remember { mutableStateOf(false) }
    val maskFilter = if (palette.isEInk) EInkGrayscaleFilter else null
    val maskBg = if (palette.isEInk) palette.surfaceElevated else Color(0xFF141B1A)
    val maskBorder = if (palette.isEInk) palette.einkBorder else palette.brassMuted.copy(alpha = 0.28f)
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Status pill replaces redundant switch row so only one intentional CTA changes launcher alias.
        Box(
            modifier = Modifier
                .clip(CircleShape)
                .background(
                    when {
                        palette.isEInk && enabled -> palette.einkBorder
                        palette.isEInk -> palette.surface
                        enabled -> palette.spruceSoft
                        else -> palette.text.copy(alpha = 0.06f)
                    },
                    CircleShape,
                )
                .border(
                    width = 1.dp,
                    color = when {
                        palette.isEInk -> palette.einkBorder
                        enabled -> palette.spruce.copy(alpha = 0.55f)
                        else -> palette.divider
                    },
                    shape = CircleShape,
                )
                .padding(horizontal = 12.dp, vertical = 5.dp),
        ) {
            Text(
                text = stringResource(
                    if (enabled) {
                        AYMR.strings.winter_launcher_icon_active_status
                    } else {
                        AYMR.strings.winter_launcher_icon_inactive_status
                    },
                ),
                color = when {
                    palette.isEInk && enabled -> palette.bg
                    palette.isEInk -> palette.text
                    enabled -> palette.spruceInk
                    else -> palette.textMuted
                },
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(28.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(86.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(maskBg)
                        .border(if (palette.isEInk) 1.5.dp else 1.dp, maskBorder, RoundedCornerShape(22.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        painter = painterResource(R.drawable.ic_launcher_winter_2027_fg),
                        contentDescription = null,
                        colorFilter = maskFilter,
                        modifier = Modifier.size(70.dp),
                    )
                }
                Text(
                    text = stringResource(AYMR.strings.winter_m_sheets_040),
                    color = palette.textMuted,
                    fontSize = 11.sp,
                )
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(86.dp)
                        .clip(CircleShape)
                        .background(maskBg)
                        .border(if (palette.isEInk) 1.5.dp else 1.dp, maskBorder, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        painter = painterResource(R.drawable.ic_launcher_winter_2027_fg),
                        contentDescription = null,
                        colorFilter = maskFilter,
                        modifier = Modifier.size(70.dp),
                    )
                }
                Text(
                    text = stringResource(AYMR.strings.winter_m_sheets_041),
                    color = palette.textMuted,
                    fontSize = 11.sp,
                )
            }
        }
        Text(
            text = stringResource(AYMR.strings.winter_launcher_icon_masks_caption),
            color = palette.textMuted.copy(alpha = 0.85f),
            fontSize = 11.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        WinterTreasuryOrnamentalDivider(palette = palette)
        Text(
            text = stringResource(AYMR.strings.winter_launcher_icon_desc),
            color = palette.textMuted,
            fontSize = 12.5.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        SheetCtaButton(
            text = if (enabled) {
                stringResource(AYMR.strings.winter_launcher_icon_disable)
            } else {
                stringResource(AYMR.strings.winter_launcher_icon_enable)
            },
            palette = palette,
            isPrimary = !enabled,
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                if (!iconSwitchPending) {
                    iconSwitchPending = true
                    // Close first; screen-level coroutine delays alias switch so sheet dismisses cleanly.
                    onClose()
                    onToggle(!enabled)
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
}

@Composable
private fun AuroraTrophySheetBody(
    enabled: Boolean,
    palette: WinterTreasuryPalette,
    onToggle: (Boolean) -> Unit,
    onClose: () -> Unit,
) {
    val isRussian = isWinterRussianLocale()
    val auroraAlpha by animateFloatAsState(
        targetValue = if (enabled) 1f else 0f,
        animationSpec = if (palette.isEInk) tween(0) else tween(650),
        label = "aurora_trophy_alpha",
    )
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1.6f)
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xFF0B1118)),
        ) {
            Image(
                painter = painterResource(R.drawable.winter_treasury_stage_bg),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alignment = Alignment.TopCenter,
                colorFilter = if (palette.isEInk) EInkGrayscaleFilter else null,
                modifier = Modifier.fillMaxSize(),
            )
            if (auroraAlpha > 0.01f) {
                Image(
                    painter = painterResource(R.drawable.winter_treasury_stage_bg_aurora),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    alignment = Alignment.TopCenter,
                    colorFilter = if (palette.isEInk) EInkGrayscaleFilter else null,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { alpha = auroraAlpha },
                )
            }
        }
        WinterSheetHairline(palette = palette)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onToggle(!enabled) }
                .padding(vertical = 8.dp)
                .semantics { role = Role.Switch },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                Text(
                    text = stringResource(AYMR.strings.winter_aurora_sky_title),
                    color = palette.text,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = stringResource(AYMR.strings.winter_aurora_sky_desc),
                    color = palette.textMuted,
                    fontSize = 11.sp,
                )
            }
            WinterTactileSwitch(checked = enabled, palette = palette)
        }
        SheetCtaButton(
            text = stringResource(AYMR.strings.winter_m_sheets_039),
            palette = palette,
            isPrimary = true,
            modifier = Modifier.fillMaxWidth(),
            onClick = onClose,
        )
    }
}

@Composable
private fun ChimeTrophySheetBody(
    activeTimbre: String,
    palette: WinterTreasuryPalette,
    onSelectTimbre: (String) -> Unit,
    onClose: () -> Unit,
) {
    val isRussian = isWinterRussianLocale()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(124.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(Color(0xFF141B1A)),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = painterResource(R.drawable.winter_furin_chime_trophy),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                colorFilter = if (palette.isEInk) EInkGrayscaleFilter else null,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Text(
            text = stringResource(AYMR.strings.winter_m_sheets_042),
            color = palette.textMuted,
            fontSize = 12.sp,
            textAlign = TextAlign.Center,
        )
        WinterTreasuryOrnamentalDivider(palette = palette)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(
                    if (palette.isEInk) palette.surface else palette.text.copy(alpha = 0.06f),
                    RoundedCornerShape(14.dp),
                )
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            listOf(
                WinterChimeTimbre.CRYSTAL to stringResource(AYMR.strings.winter_chime_crystal),
                WinterChimeTimbre.BELL to stringResource(AYMR.strings.winter_chime_bell),
                WinterChimeTimbre.HEARTH to stringResource(AYMR.strings.winter_chime_hearth),
            ).forEach { (timbre, label) ->
                val active = activeTimbre == timbre.id
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            when {
                                palette.isEInk && active -> palette.einkBorder
                                active -> palette.crimson.copy(alpha = 0.22f)
                                else -> Color.Transparent
                            },
                            RoundedCornerShape(10.dp),
                        )
                        .then(
                            if (palette.isEInk) {
                                Modifier.border(
                                    1.dp,
                                    if (active) palette.einkBorder else palette.divider,
                                    RoundedCornerShape(10.dp),
                                )
                            } else {
                                Modifier
                            },
                        )
                        .clickable {
                            onSelectTimbre(timbre.id)
                            scope.launch { playWinterFurinChime(context, timbre.id) }
                        }
                        .padding(vertical = 9.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        color = when {
                            palette.isEInk && active -> palette.bg
                            active -> palette.text
                            else -> palette.textMuted
                        },
                        fontSize = 12.sp,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1,
                    )
                }
            }
        }
        SheetCtaButton(
            text = stringResource(AYMR.strings.winter_m_sheets_039),
            palette = palette,
            isPrimary = true,
            modifier = Modifier.fillMaxWidth(),
            onClick = onClose,
        )
    }
}
