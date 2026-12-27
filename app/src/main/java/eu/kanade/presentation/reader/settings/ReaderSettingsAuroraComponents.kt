package eu.kanade.presentation.reader.settings

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForwardIos
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.components.AuroraCapsuleTabs
import eu.kanade.presentation.theme.AuroraTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.toggle
import tachiyomi.presentation.core.util.collectAsState
import kotlin.math.roundToInt

internal data class ReaderSettingHelp(
    val title: String,
    val body: String,
)

internal val LocalReaderSettingHelp = compositionLocalOf<((ReaderSettingHelp) -> Unit)?> { null }

/**
 * Coordinates Variant A ("drag-to-peek") across reader settings sliders without unmounting
 * the dragged [Slider], preventing Compose pointer-gesture cancellation and window blur flash.
 */
internal class ReaderSliderPeekController(
    private val scope: CoroutineScope,
) {
    var activeDragId by mutableStateOf<Any?>(null)
        private set

    var isPeeking by mutableStateOf(false)
        private set

    private var restoreJob: Job? = null

    fun beginDrag(id: Any) {
        restoreJob?.cancel()
        activeDragId = id
        isPeeking = true
    }

    fun endDrag(id: Any) {
        if (activeDragId != id) return
        restoreJob?.cancel()
        restoreJob = scope.launch {
            delay(220L)
            isPeeking = false
            activeDragId = null
        }
    }

    fun clear() {
        restoreJob?.cancel()
        isPeeking = false
        activeDragId = null
    }
}

internal val LocalReaderSliderPeek = compositionLocalOf<ReaderSliderPeekController?> { null }

@Composable
internal fun rememberPeekChromeAlpha(): Float {
    val peeking = LocalReaderSliderPeek.current?.isPeeking == true
    val alpha by animateFloatAsState(
        targetValue = if (peeking) 0f else 1f,
        animationSpec = tween(durationMillis = 150),
        label = "readerPeekChromeAlpha",
    )
    return alpha
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun Modifier.readerHelpLongPress(
    title: String,
    helpText: String?,
): Modifier {
    val showHelp = LocalReaderSettingHelp.current
    if (helpText.isNullOrBlank() || showHelp == null) return this
    val haptics = LocalHapticFeedback.current
    return this.combinedClickable(
        interactionSource = remember { MutableInteractionSource() },
        indication = null,
        onClick = {},
        onLongClick = {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            showHelp(ReaderSettingHelp(title = title, body = helpText))
        },
    )
}

// Aurora building blocks for the manga reader quick settings sheet:
// glass section cards, flat toggle rows, segmented controls, visual mode
// cards and an Aurora tab row. Same glass language as import/nickname
// surfaces; used only by the manga ReaderSettingsDialog pages.

/** Glass section card: translucent frost (lets window blur show through), 1dp rim. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun AuroraGlassSection(
    modifier: Modifier = Modifier,
    title: String? = null,
    // B-A10: the component is aurora-styled but its default title color came from the raw
    // Material scheme; default to the aurora text color so e-ink/aurora palettes stay coherent.
    titleColor: Color = AuroraTheme.colors.textPrimary,
    helpText: String? = null,
    headerAction: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = AuroraTheme.colors
    val chromeAlpha = rememberPeekChromeAlpha()
    val shape = RoundedCornerShape(16.dp)
    // Section lift over the sheet — enough contrast, still translucent.
    val frostBase = when {
        colors.isEInk -> colors.surface
        colors.isDark -> Color.White.copy(alpha = 0.055f)
        else -> Color.Black.copy(alpha = 0.04f)
    }
    val rimColor = auroraRimColor()
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 5.dp)
            .clip(shape)
            .then(if (onClick != null && chromeAlpha > 0.5f) Modifier.clickable(onClick = onClick) else Modifier)
            .background(frostBase.copy(alpha = frostBase.alpha * chromeAlpha))
            .border(width = 1.dp, color = rimColor.copy(alpha = rimColor.alpha * chromeAlpha), shape = shape)
            .padding(vertical = 8.dp),
    ) {
        if (title != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer { alpha = chromeAlpha }
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = titleColor,
                    modifier = Modifier
                        .weight(1f)
                        .readerHelpLongPress(title = title, helpText = helpText),
                )
                headerAction?.invoke()
            }
            HorizontalDivider(
                modifier = Modifier
                    .graphicsLayer { alpha = chromeAlpha }
                    .padding(start = 16.dp, end = 16.dp, bottom = 4.dp),
                color = rimColor,
            )
        }
        content()
    }
}

/** 1dp rim color shared by glass surfaces. */
@Composable
internal fun auroraRimColor(): Color {
    val colors = AuroraTheme.colors
    return if (colors.isDark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.08f)
}

/** Small secondary label for a field group inside a glass section. */
@Composable
internal fun AuroraFieldLabel(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = AuroraTheme.colors.textSecondary,
    helpText: String? = null,
) {
    val chromeAlpha = rememberPeekChromeAlpha()
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = color,
        modifier = modifier
            .graphicsLayer { alpha = chromeAlpha }
            .readerHelpLongPress(title = text, helpText = helpText)
            .padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 2.dp),
    )
}

/** Wrapping chip container inside a glass section. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AuroraChipFlow(content: @Composable () -> Unit) {
    val chromeAlpha = rememberPeekChromeAlpha()
    FlowRow(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer { alpha = chromeAlpha }
            .padding(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        content()
    }
}

/** Pill chip: solid accent fill + contrast text when selected. */
@Composable
internal fun AuroraChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: String,
    icon: ImageVector? = null,
) {
    val colors = AuroraTheme.colors
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(
                when {
                    selected -> colors.accent
                    colors.isDark -> Color.White.copy(alpha = 0.07f)
                    else -> Color.Black.copy(alpha = 0.05f)
                },
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) colors.background else colors.textSecondary,
                modifier = Modifier.size(16.dp),
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) colors.background else colors.textPrimary,
            maxLines = 1,
        )
    }
}

/** Flat toggle row: label left, switch right. No full-width M3 list chrome. */
@Composable
internal fun AuroraToggleRow(
    label: String,
    pref: Preference<Boolean>,
    helpText: String? = null,
) {
    val checked by pref.collectAsState()
    AuroraToggleRow(
        label = label,
        checked = checked,
        onClick = { pref.toggle() },
        helpText = helpText,
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun AuroraToggleRow(
    label: String,
    checked: Boolean,
    onClick: () -> Unit,
    enabled: Boolean = true,
    subtitle: String? = null,
    helpText: String? = null,
) {
    val colors = AuroraTheme.colors
    val chromeAlpha = rememberPeekChromeAlpha()
    val showHelp = LocalReaderSettingHelp.current
    val haptics = LocalHapticFeedback.current
    val contentAlpha = if (enabled) 1f else 0.38f
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer { alpha = chromeAlpha }
            .combinedClickable(
                enabled = (enabled || (!helpText.isNullOrBlank() && showHelp != null)) && chromeAlpha > 0.5f,
                onClick = { if (enabled) onClick() },
                onLongClick = if (!helpText.isNullOrBlank() && showHelp != null) {
                    {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        showHelp(ReaderSettingHelp(title = label, body = helpText))
                    }
                } else {
                    null
                },
            )
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textPrimary.copy(alpha = contentAlpha),
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary.copy(alpha = contentAlpha),
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = null,
            enabled = enabled,
            modifier = Modifier.scale(0.85f),
        )
    }
}

/** Slider row with label + value pill, sized for glass sections. */
@Composable
internal fun AuroraSliderRow(
    label: String,
    value: Int,
    valueRange: IntRange,
    onChange: (Int) -> Unit,
    valueText: String = value.toString(),
    enabled: Boolean = true,
    helpText: String? = null,
) {
    val colors = AuroraTheme.colors
    val peek = LocalReaderSliderPeek.current
    val dragId = remember { Any() }
    val interactionSource = remember { MutableInteractionSource() }
    val isDragged by interactionSource.collectIsDraggedAsState()

    LaunchedEffect(isDragged) {
        if (isDragged) {
            peek?.beginDrag(dragId)
        } else {
            peek?.endDrag(dragId)
        }
    }
    DisposableEffect(Unit) {
        onDispose { peek?.endDrag(dragId) }
    }

    val isActivePeek = peek?.isPeeking == true && peek.activeDragId == dragId
    val isHiddenByOtherPeek = peek?.isPeeking == true && peek.activeDragId != dragId
    val rowAlpha by animateFloatAsState(
        targetValue = if (isHiddenByOtherPeek) 0f else 1f,
        animationSpec = tween(durationMillis = 150),
        label = "sliderRowPeekAlpha",
    )
    val pillAlpha by animateFloatAsState(
        targetValue = if (isActivePeek) 1f else 0f,
        animationSpec = tween(durationMillis = 160),
        label = "sliderPeekPillAlpha",
    )
    val pillShape = RoundedCornerShape(18.dp)
    val pillBg = when {
        colors.isEInk -> colors.surface
        colors.isDark -> colors.surface.copy(alpha = 0.88f)
        else -> colors.surface.copy(alpha = 0.94f)
    }
    val rimColor = auroraRimColor()
    val contentAlpha = if (enabled) 1f else 0.38f

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer { alpha = rowAlpha }
            .padding(horizontal = 4.dp, vertical = 2.dp)
            .clip(pillShape)
            .background(pillBg.copy(alpha = pillBg.alpha * pillAlpha))
            .border(
                width = 1.dp,
                color = rimColor.copy(alpha = rimColor.alpha * pillAlpha),
                shape = pillShape,
            )
            // Keep total horizontal inset constant (4 + 12 = 16dp) so Slider width never shifts mid-drag
            // and the thumb stays cleanly framed inside the glass pill at 0% and 100%.
            .padding(horizontal = 12.dp, vertical = 4.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .readerHelpLongPress(title = label, helpText = helpText),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textPrimary.copy(alpha = contentAlpha),
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 12.dp),
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelMedium,
                color = if (isActivePeek) colors.accent else colors.textSecondary.copy(alpha = contentAlpha),
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(
                        if (isActivePeek) {
                            colors.accent.copy(alpha = 0.16f)
                        } else if (colors.isDark) {
                            Color.White.copy(alpha = 0.08f)
                        } else {
                            Color.Black.copy(alpha = 0.05f)
                        },
                    )
                    .padding(horizontal = 10.dp, vertical = 3.dp),
            )
        }
        Slider(
            value = value.toFloat(),
            onValueChange = {
                peek?.beginDrag(dragId)
                onChange(it.roundToInt())
            },
            onValueChangeFinished = { peek?.endDrag(dragId) },
            valueRange = valueRange.first.toFloat()..valueRange.last.toFloat(),
            enabled = enabled,
            interactionSource = interactionSource,
        )
    }
}

/** Single-choice segmented control with strong accent fill for the selected cell. */
@Composable
internal fun AuroraSegmentedRow(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
) {
    val colors = AuroraTheme.colors
    val chromeAlpha = rememberPeekChromeAlpha()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer { alpha = chromeAlpha }
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(
                if (colors.isDark) Color.White.copy(alpha = 0.04f) else Color.Black.copy(alpha = 0.05f),
            )
            .padding(3.dp),
    ) {
        options.forEachIndexed { index, label ->
            val selected = index == selectedIndex
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(999.dp))
                    .background(if (selected) colors.accent else Color.Transparent)
                    .clickable { onSelect(index) }
                    .padding(vertical = 8.dp, horizontal = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (selected) colors.background else colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** Visual mode card (icon + label) for the reading mode grid — selected = solid accent. */
@Composable
internal fun AuroraModeCard(
    selected: Boolean,
    onClick: () -> Unit,
    label: String,
    painter: Painter,
    modifier: Modifier = Modifier,
) {
    val colors = AuroraTheme.colors
    val chromeAlpha = rememberPeekChromeAlpha()
    val shape = RoundedCornerShape(16.dp)
    // Fixed height so 1-line and 2-line labels produce identical tiles in the grid.
    Column(
        modifier = modifier
            .height(ModeCardHeight)
            .graphicsLayer { alpha = chromeAlpha }
            .clip(shape)
            .background(
                when {
                    selected -> colors.accent.copy(alpha = if (colors.isDark) 0.16f else 0.12f)
                    colors.isDark -> Color.White.copy(alpha = 0.07f)
                    else -> Color.Black.copy(alpha = 0.05f)
                },
            )
            .border(
                width = 1.dp,
                color = when {
                    selected -> colors.accent.copy(alpha = 0.55f)
                    colors.isDark -> Color.White.copy(alpha = 0.10f)
                    else -> Color.Black.copy(alpha = 0.06f)
                },
                shape = shape,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
    ) {
        Icon(
            painter = painter,
            contentDescription = null,
            tint = if (selected) colors.accent else colors.textSecondary,
            modifier = Modifier.size(26.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = colors.textPrimary,
            textAlign = TextAlign.Center,
            minLines = 2,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            lineHeight = MaterialTheme.typography.labelSmall.lineHeight,
        )
    }
}

/** Shared tile height for the reading-mode grid (icon + 2-line label). */
private val ModeCardHeight = 96.dp

/** Compact option tile for orientation grid — 2-line labels, no ellipsis mid-word. */
@Composable
internal fun AuroraMiniOption(
    selected: Boolean,
    onClick: () -> Unit,
    label: String,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier,
) {
    val colors = AuroraTheme.colors
    val chromeAlpha = rememberPeekChromeAlpha()
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = modifier
            .heightIn(min = 44.dp)
            .graphicsLayer { alpha = chromeAlpha }
            .clip(shape)
            .background(
                when {
                    selected -> colors.accent.copy(alpha = if (colors.isDark) 0.16f else 0.12f)
                    colors.isDark -> Color.White.copy(alpha = 0.07f)
                    else -> Color.Black.copy(alpha = 0.05f)
                },
            )
            .border(
                width = 1.dp,
                color = when {
                    selected -> colors.accent.copy(alpha = 0.55f)
                    colors.isDark -> Color.White.copy(alpha = 0.10f)
                    else -> Color.Black.copy(alpha = 0.06f)
                },
                shape = shape,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) colors.accent else colors.textSecondary,
                modifier = Modifier.size(16.dp),
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = colors.textPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
    }
}

/** Aurora tab row: shared capsule selector, same style as the library sheet tabs. */
@Composable
internal fun AuroraTabRow(
    titles: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
) {
    // Delegates to the app-wide capsule selector so every sheet shares one tab style.
    AuroraCapsuleTabs(
        titles = titles,
        selectedIndex = selectedIndex,
        onSelect = onSelect,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
    )
}

/** Navigation row with trailing chevron for sub-dialogs. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun AuroraNavRow(
    label: String,
    onClick: () -> Unit,
    helpText: String? = null,
) {
    val colors = AuroraTheme.colors
    val chromeAlpha = rememberPeekChromeAlpha()
    val showHelp = LocalReaderSettingHelp.current
    val haptics = LocalHapticFeedback.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer { alpha = chromeAlpha }
            .combinedClickable(
                enabled = chromeAlpha > 0.5f,
                onClick = onClick,
                onLongClick = if (!helpText.isNullOrBlank() && showHelp != null) {
                    {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        showHelp(ReaderSettingHelp(title = label, body = helpText))
                    }
                } else {
                    null
                },
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textPrimary,
            modifier = Modifier.weight(1f),
        )
        Icon(
            imageVector = Icons.AutoMirrored.Outlined.ArrowForwardIos,
            contentDescription = null,
            tint = colors.textSecondary,
            modifier = Modifier.size(14.dp),
        )
    }
}
