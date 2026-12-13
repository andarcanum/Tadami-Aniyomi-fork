package eu.kanade.tachiyomi.ui.reels.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import eu.kanade.presentation.components.AuroraCheckboxItem
import eu.kanade.presentation.components.AuroraFrostCancel
import eu.kanade.presentation.components.AuroraFrostDialog
import eu.kanade.presentation.components.AuroraHeadingItem
import eu.kanade.presentation.components.AuroraRadioItem
import eu.kanade.presentation.components.AuroraSortItem
import eu.kanade.presentation.components.AuroraTriStateItem
import eu.kanade.presentation.theme.AuroraColors
import eu.kanade.presentation.theme.AuroraTheme
import eu.kanade.tachiyomi.animesource.model.AnimeFilter
import eu.kanade.tachiyomi.animesource.model.AnimeFilterList
import tachiyomi.core.common.preference.TriState
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.LocalAppHaptics

private const val SELECT_INLINE_CHIP_LIMIT = 8

/**
 * Aurora Frost sheet for source-defined [AnimeFilterList] in Reels (global feed & albums).
 * Replaces legacy Material 3 `SourceFilterAnimeDialog` so all Reels filter flows share the same
 * visual language, AMOLED/E-Ink tokens, and tactile press feedback.
 */
@Composable
fun ReelsSourceFilterSheet(
    onDismissRequest: () -> Unit,
    filters: AnimeFilterList,
    onReset: () -> Unit,
    onFilter: () -> Unit,
    onUpdate: (AnimeFilterList) -> Unit,
) {
    val colors = AuroraTheme.colors
    val isEInk = colors.isEInk
    val appHaptics = LocalAppHaptics.current
    // AnimeFilter.state is a mutable var inside the same AnimeFilterList instance; bumping a
    // local revision forces immediate recomposition on every filter toggle/selection.
    var revision by remember(filters) { mutableIntStateOf(0) }
    val notifyUpdate = {
        revision++
        onUpdate(filters)
    }

    AuroraFrostDialog(
        onDismiss = onDismissRequest,
        title = stringResource(MR.strings.reels_filter_title),
        innerScroll = false,
        bottomAligned = true,
        contentSpacing = 12.dp,
        footer = {
            AuroraFrostCancel(
                label = stringResource(MR.strings.action_reset),
                onClick = {
                    appHaptics.tap()
                    onReset()
                    revision++
                },
            )
            val applyInteraction = remember { MutableInteractionSource() }
            val applyShape = CircleShape
            val applyBg = if (isEInk) colors.textPrimary else colors.accent
            val applyFg = colors.textOnAccent
            Row(
                modifier = Modifier
                    .height(44.dp)
                    .reelsTactileSpringPress(
                        interactionSource = applyInteraction,
                        isEInk = isEInk,
                    )
                    .clip(applyShape)
                    .background(applyBg, applyShape)
                    .then(
                        if (isEInk) {
                            Modifier.border(1.dp, colors.textPrimary, applyShape)
                        } else {
                            Modifier
                        },
                    )
                    .clickable(
                        interactionSource = applyInteraction,
                        indication = LocalIndication.current,
                    ) {
                        appHaptics.tap()
                        onFilter()
                        onDismissRequest()
                    }
                    .padding(horizontal = 22.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                Text(
                    text = stringResource(MR.strings.reels_filter_apply),
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = applyFg,
                )
            }
        },
    ) {
        // Read revision in composition scope so mutations to AnimeFilter.state recompose items.
        val currentRevision = revision
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = 4.dp),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false),
        ) {
            itemsIndexed(
                items = filters,
                key = { index, filter -> "${index}_${filter::class.simpleName}_${filter.name}" },
            ) { _, filter ->
                ReelsSourceFilterItem(
                    filter = filter,
                    revision = currentRevision,
                    colors = colors,
                    onUpdate = notifyUpdate,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReelsSourceFilterItem(
    filter: AnimeFilter<*>,
    revision: Int,
    colors: AuroraColors,
    onUpdate: () -> Unit,
) {
    // Keep revision referenced so nested rows also recompose on state changes.
    @Suppress("UNUSED_VARIABLE")
    val rev = revision
    when (filter) {
        is AnimeFilter.Header -> {
            if (filter.name.isNotBlank()) {
                AuroraHeadingItem(filter.name)
            }
        }
        is AnimeFilter.Separator -> {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
                    .height(1.dp)
                    .background(colors.divider),
            )
        }
        is AnimeFilter.CheckBox -> {
            AuroraCheckboxItem(
                label = filter.name,
                checked = filter.state,
                onClick = {
                    filter.state = !filter.state
                    onUpdate()
                },
            )
        }
        is AnimeFilter.TriState -> {
            AuroraTriStateItem(
                label = filter.name,
                state = filter.state.toReelsTriState(),
                onClick = { next ->
                    filter.state = next.toReelsTriStateInt()
                    onUpdate()
                },
            )
        }
        is AnimeFilter.Text -> {
            ReelsSourceFilterTextInput(
                label = filter.name,
                value = filter.state,
                colors = colors,
                onValueChange = {
                    filter.state = it
                    onUpdate()
                },
            )
        }
        is AnimeFilter.Select<*> -> {
            ReelsSourceFilterSelect(
                label = filter.name,
                options = filter.values,
                selectedIndex = filter.state,
                colors = colors,
                onSelect = {
                    filter.state = it
                    onUpdate()
                },
            )
        }
        is AnimeFilter.Sort -> {
            val activeLabel = filter.state?.let { sel ->
                filter.values.getOrNull(sel.index)
            }
            ReelsFilterCollapsibleSection(
                heading = filter.name,
                badgeText = activeLabel,
                colors = colors,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    filter.values.forEachIndexed { index, item ->
                        AuroraSortItem(
                            label = item,
                            sortDescending = filter.state?.ascending?.not()
                                ?.takeIf { index == filter.state?.index },
                            onClick = {
                                val ascending = if (index == filter.state?.index) {
                                    !(filter.state?.ascending ?: true)
                                } else {
                                    filter.state?.ascending ?: true
                                }
                                filter.state = AnimeFilter.Sort.Selection(
                                    index = index,
                                    ascending = ascending,
                                )
                                onUpdate()
                            },
                        )
                    }
                }
            }
        }
        is AnimeFilter.Group<*> -> {
            val children = filter.state.filterIsInstance<AnimeFilter<*>>()
            val activeCount = children.count { child ->
                when (child) {
                    is AnimeFilter.CheckBox -> child.state
                    is AnimeFilter.TriState -> child.state != AnimeFilter.TriState.STATE_IGNORE
                    is AnimeFilter.Text -> child.state.isNotBlank()
                    is AnimeFilter.Select<*> -> child.state != 0
                    is AnimeFilter.Sort -> child.state != null
                    else -> false
                }
            }
            ReelsFilterCollapsibleSection(
                heading = filter.name,
                badgeText = activeCount.takeIf { it > 0 }?.toString(),
                colors = colors,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    children.forEach { child ->
                        ReelsSourceFilterItem(
                            filter = child,
                            revision = revision,
                            colors = colors,
                            onUpdate = onUpdate,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReelsSourceFilterTextInput(
    label: String,
    value: String,
    colors: AuroraColors,
    onValueChange: (String) -> Unit,
) {
    val isEInk = colors.isEInk
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(14.dp)
    val bgColor = when {
        isEInk -> colors.surface
        else -> colors.textPrimary.copy(alpha = if (colors.isDark) 0.07f else 0.05f)
    }
    val borderColor = when {
        focused -> if (isEInk) colors.textPrimary else colors.accent
        isEInk -> colors.textPrimary.copy(alpha = 0.35f)
        else -> colors.divider
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (label.isNotBlank()) {
            Text(
                text = label,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(bgColor, shape)
                .border(1.dp, borderColor, shape)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(modifier = Modifier.weight(1f)) {
                if (value.isEmpty()) {
                    Text(
                        text = label,
                        fontSize = 13.sp,
                        color = colors.textSecondary.copy(alpha = 0.65f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    textStyle = TextStyle(
                        color = colors.textPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                    cursorBrush = SolidColor(if (isEInk) colors.textPrimary else colors.accent),
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { focused = it.isFocused },
                )
            }
            if (value.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .clickable { onValueChange("") },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = null,
                        tint = colors.textSecondary,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReelsSourceFilterSelect(
    label: String,
    options: Array<out Any?>,
    selectedIndex: Int,
    colors: AuroraColors,
    onSelect: (Int) -> Unit,
) {
    val optionLabels = remember(options) { options.map { it?.toString().orEmpty() } }
    if (optionLabels.isEmpty()) return

    if (optionLabels.size <= SELECT_INLINE_CHIP_LIMIT) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (label.isNotBlank()) {
                Text(
                    text = label,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                optionLabels.forEachIndexed { index, optionLabel ->
                    ReelsAuroraChip(
                        label = optionLabel,
                        selected = index == selectedIndex,
                        onClick = { onSelect(index) },
                    )
                }
            }
        }
    } else {
        val selectedLabel = optionLabels.getOrNull(selectedIndex).orEmpty()
        ReelsFilterCollapsibleSection(
            heading = label,
            badgeText = selectedLabel.takeIf { it.isNotBlank() },
            colors = colors,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                optionLabels.forEachIndexed { index, optionLabel ->
                    AuroraRadioItem(
                        label = optionLabel,
                        selected = index == selectedIndex,
                        onClick = { onSelect(index) },
                    )
                }
            }
        }
    }
}

@Composable
private fun ReelsFilterCollapsibleSection(
    heading: String,
    badgeText: String?,
    colors: AuroraColors,
    content: @Composable () -> Unit,
) {
    val isEInk = colors.isEInk
    val appHaptics = LocalAppHaptics.current
    var expanded by remember(heading) { mutableStateOf(false) }
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        label = "filter_section_chevron",
    )
    val shape = RoundedCornerShape(14.dp)
    val containerBg = when {
        isEInk -> colors.surface
        expanded -> colors.accent.copy(alpha = if (colors.isDark) 0.10f else 0.07f)
        else -> colors.textPrimary.copy(alpha = if (colors.isDark) 0.06f else 0.04f)
    }
    val containerBorder = when {
        isEInk -> colors.textPrimary.copy(alpha = 0.3f)
        expanded -> colors.accent.copy(alpha = 0.28f)
        else -> colors.divider
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(containerBg, shape)
            .border(1.dp, containerBorder, shape),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable {
                    appHaptics.tap()
                    expanded = !expanded
                }
                .padding(horizontal = 12.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = heading,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (!badgeText.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(
                            if (isEInk) {
                                colors.textPrimary.copy(alpha = 0.12f)
                            } else {
                                colors.accent.copy(alpha = 0.16f)
                            },
                            CircleShape,
                        )
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = badgeText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isEInk) colors.textPrimary else colors.accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = 140.dp),
                    )
                }
            }
            Icon(
                imageVector = Icons.Filled.KeyboardArrowDown,
                contentDescription = null,
                tint = colors.textSecondary,
                modifier = Modifier
                    .size(18.dp)
                    .rotate(chevronRotation),
            )
        }
        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 6.dp, end = 6.dp, bottom = 10.dp),
            ) {
                content()
            }
        }
    }
}

private fun Int.toReelsTriState(): TriState {
    return when (this) {
        AnimeFilter.TriState.STATE_IGNORE -> TriState.DISABLED
        AnimeFilter.TriState.STATE_INCLUDE -> TriState.ENABLED_IS
        AnimeFilter.TriState.STATE_EXCLUDE -> TriState.ENABLED_NOT
        else -> TriState.DISABLED
    }
}

private fun TriState.toReelsTriStateInt(): Int {
    return when (this) {
        TriState.DISABLED -> AnimeFilter.TriState.STATE_IGNORE
        TriState.ENABLED_IS -> AnimeFilter.TriState.STATE_INCLUDE
        TriState.ENABLED_NOT -> AnimeFilter.TriState.STATE_EXCLUDE
    }
}
