package eu.kanade.tachiyomi.ui.reels.components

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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import eu.kanade.presentation.components.AuroraFrostCancel
import eu.kanade.presentation.components.AuroraFrostDialog
import eu.kanade.presentation.theme.AuroraColors
import eu.kanade.presentation.theme.AuroraTheme
import eu.kanade.tachiyomi.ui.reels.ReelsDurationFilter
import eu.kanade.tachiyomi.ui.reels.ReelsLocalFilterState
import eu.kanade.tachiyomi.ui.reels.ReelsMediaTypeFilter
import eu.kanade.tachiyomi.ui.reels.ReelsVideoSort
import eu.kanade.tachiyomi.ui.reels.ReelsWatchFilter
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableSet
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.LocalAppHaptics

/**
 * Aurora Frost dialog for client-side Reels filtering & sorting (media type, threshold-based
 * duration, sort order, optional watch status, tags/categories), plus an entry point to
 * source-defined server filters when the plugin implements `AnimeCategoryFeedOrderSource`.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReelsLocalFilterSheet(
    currentFilter: ReelsLocalFilterState,
    availableTags: ImmutableList<String> = persistentListOf(),
    showWatchFilter: Boolean = false,
    showSourceFiltersAction: Boolean = false,
    onOpenSourceFilters: () -> Unit = {},
    onApply: (ReelsLocalFilterState) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit,
    matchCountProvider: ((ReelsLocalFilterState) -> Int)? = null,
) {
    var draft by remember(currentFilter) { mutableStateOf(currentFilter) }
    val colors = AuroraTheme.colors
    val isEInk = colors.isEInk
    val isAmoled = colors.isDark && colors.isAmoled
    val appHaptics = LocalAppHaptics.current
    val matchCount = remember(draft, matchCountProvider) {
        matchCountProvider?.invoke(draft)
    }

    AuroraFrostDialog(
        onDismiss = onDismiss,
        title = stringResource(MR.strings.reels_filter_title),
        contentSpacing = 14.dp,
        footer = {
            if (draft.isActive || currentFilter.isActive) {
                AuroraFrostCancel(
                    label = stringResource(MR.strings.action_reset),
                    onClick = {
                        appHaptics.tap()
                        draft = ReelsLocalFilterState()
                        onReset()
                    },
                )
            } else {
                AuroraFrostCancel(
                    label = stringResource(MR.strings.action_cancel),
                    onClick = {
                        appHaptics.tap()
                        onDismiss()
                    },
                )
            }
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
                            Modifier.border(1.5.dp, colors.textPrimary, applyShape)
                        } else {
                            Modifier
                        },
                    )
                    .clickable(
                        interactionSource = applyInteraction,
                        indication = if (isEInk) null else LocalIndication.current,
                    ) {
                        appHaptics.tap()
                        onApply(draft)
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
                if (matchCount != null) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(
                                applyFg.copy(alpha = if (isEInk) 0.22f else 0.18f),
                                CircleShape,
                            )
                            .padding(horizontal = 7.dp, vertical = 2.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = matchCount.toString(),
                            style = TextStyle(
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                                fontFeatureSettings = "tnum",
                            ),
                            color = applyFg,
                        )
                    }
                }
            }
        },
    ) {
        // Quick 1-tap instrument preset row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            QuickPresetChip(
                label = stringResource(MR.strings.reels_filter_media_video_only),
                icon = Icons.Filled.PlayArrow,
                selected = draft.mediaType == ReelsMediaTypeFilter.VideoOnly,
                colors = colors,
                onClick = {
                    draft = draft.copy(
                        mediaType = if (draft.mediaType == ReelsMediaTypeFilter.VideoOnly) {
                            ReelsMediaTypeFilter.All
                        } else {
                            ReelsMediaTypeFilter.VideoOnly
                        },
                    )
                },
                modifier = Modifier.weight(1f),
            )
            QuickPresetChip(
                label = stringResource(MR.strings.reels_filter_duration_gte_5m),
                icon = Icons.Outlined.Timer,
                selected = draft.duration == ReelsDurationFilter.AtLeast5m,
                colors = colors,
                onClick = {
                    draft = draft.copy(
                        duration = if (draft.duration == ReelsDurationFilter.AtLeast5m) {
                            ReelsDurationFilter.All
                        } else {
                            ReelsDurationFilter.AtLeast5m
                        },
                    )
                },
                modifier = Modifier.weight(1f),
            )
            if (showWatchFilter) {
                QuickPresetChip(
                    label = stringResource(MR.strings.reels_filter_watch_unwatched),
                    icon = Icons.Filled.VisibilityOff,
                    selected = draft.watchFilter == ReelsWatchFilter.Unwatched,
                    colors = colors,
                    onClick = {
                        draft = draft.copy(
                            watchFilter = if (draft.watchFilter == ReelsWatchFilter.Unwatched) {
                                ReelsWatchFilter.All
                            } else {
                                ReelsWatchFilter.Unwatched
                            },
                        )
                    },
                    modifier = Modifier.weight(1f),
                )
            } else {
                QuickPresetChip(
                    label = stringResource(MR.strings.reels_filter_sort_popular),
                    icon = Icons.Filled.FilterList,
                    selected = draft.sort == ReelsVideoSort.Popular,
                    colors = colors,
                    onClick = {
                        draft = draft.copy(
                            sort = if (draft.sort == ReelsVideoSort.Popular) {
                                ReelsVideoSort.Default
                            } else {
                                ReelsVideoSort.Popular
                            },
                        )
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        if (showSourceFiltersAction) {
            val sourceFilterInteraction = remember { MutableInteractionSource() }
            val shape = RoundedCornerShape(14.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .reelsTactileSpringPress(
                        interactionSource = sourceFilterInteraction,
                        isEInk = isEInk,
                    )
                    .clip(shape)
                    .background(
                        color = when {
                            isEInk -> colors.surface
                            isAmoled -> colors.background
                            else -> colors.accent.copy(alpha = if (colors.isDark) 0.14f else 0.10f)
                        },
                        shape = shape,
                    )
                    .then(
                        when {
                            isEInk -> Modifier.border(1.5.dp, colors.textPrimary, shape)
                            isAmoled -> Modifier.border(1.dp, colors.accent.copy(alpha = 0.45f), shape)
                            else -> Modifier
                        },
                    )
                    .clickable(
                        interactionSource = sourceFilterInteraction,
                        indication = if (isEInk) null else LocalIndication.current,
                    ) {
                        appHaptics.tap()
                        onOpenSourceFilters()
                    }
                    .padding(horizontal = 14.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.Tune,
                    contentDescription = null,
                    tint = if (isEInk) colors.textPrimary else colors.accent,
                    modifier = Modifier
                        .padding(end = 8.dp)
                        .size(18.dp),
                )
                Text(
                    text = stringResource(MR.strings.reels_filter_source_filters),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isEInk) colors.textPrimary else colors.accent,
                )
            }
        }

        // Media type section (All / Videos only / Photos only)
        FilterSectionBlock(stringResource(MR.strings.reels_filter_section_media)) {
            val mediaOptions = listOf(
                ReelsMediaTypeFilter.All to stringResource(MR.strings.reels_filter_media_all),
                ReelsMediaTypeFilter.VideoOnly to stringResource(MR.strings.reels_filter_media_video_only),
                ReelsMediaTypeFilter.PhotoOnly to stringResource(MR.strings.reels_filter_media_photo_only),
            )
            mediaOptions.forEach { (option, label) ->
                ReelsAuroraChip(
                    label = label,
                    selected = draft.mediaType == option,
                    onClick = { draft = draft.copy(mediaType = option) },
                )
            }
        }

        // Duration threshold section (All / < 1m / >= 30s / >= 1m / >= 3m / >= 5m / >= 10m)
        FilterSectionBlock(stringResource(MR.strings.reels_filter_section_duration)) {
            val durationOptions = listOf(
                ReelsDurationFilter.All to stringResource(MR.strings.reels_filter_duration_all),
                ReelsDurationFilter.Short to stringResource(MR.strings.reels_filter_duration_short),
                ReelsDurationFilter.AtLeast30s to stringResource(MR.strings.reels_filter_duration_gte_30s),
                ReelsDurationFilter.AtLeast1m to stringResource(MR.strings.reels_filter_duration_gte_1m),
                ReelsDurationFilter.AtLeast3m to stringResource(MR.strings.reels_filter_duration_gte_3m),
                ReelsDurationFilter.AtLeast5m to stringResource(MR.strings.reels_filter_duration_gte_5m),
                ReelsDurationFilter.AtLeast10m to stringResource(MR.strings.reels_filter_duration_gte_10m),
            )
            durationOptions.forEach { (option, label) ->
                ReelsAuroraChip(
                    label = label,
                    selected = draft.duration == option,
                    onClick = { draft = draft.copy(duration = option) },
                )
            }
        }

        // Sort section
        FilterSectionBlock(stringResource(MR.strings.reels_filter_section_sort)) {
            val sortOptions = listOf(
                ReelsVideoSort.Default to stringResource(MR.strings.reels_filter_sort_default),
                ReelsVideoSort.Newest to stringResource(MR.strings.reels_filter_sort_newest),
                ReelsVideoSort.Longest to stringResource(MR.strings.reels_filter_sort_longest),
                ReelsVideoSort.Shortest to stringResource(MR.strings.reels_filter_sort_shortest),
                ReelsVideoSort.Popular to stringResource(MR.strings.reels_filter_sort_popular),
            )
            sortOptions.forEach { (option, label) ->
                ReelsAuroraChip(
                    label = label,
                    selected = draft.sort == option,
                    onClick = { draft = draft.copy(sort = option) },
                )
            }
        }

        // Watch status section (album grid)
        if (showWatchFilter) {
            FilterSectionBlock(stringResource(MR.strings.reels_filter_section_watch)) {
                val watchOptions = listOf(
                    ReelsWatchFilter.All to stringResource(MR.strings.reels_filter_watch_all),
                    ReelsWatchFilter.Unwatched to stringResource(MR.strings.reels_filter_watch_unwatched),
                    ReelsWatchFilter.Watched to stringResource(MR.strings.reels_filter_watch_watched),
                )
                watchOptions.forEach { (option, label) ->
                    ReelsAuroraChip(
                        label = label,
                        selected = draft.watchFilter == option,
                        onClick = { draft = draft.copy(watchFilter = option) },
                    )
                }
            }
        }

        // Tags / categories section
        if (availableTags.isNotEmpty()) {
            FilterSectionBlock(stringResource(MR.strings.reels_filter_section_tags)) {
                availableTags.forEach { tag ->
                    val selected = draft.selectedTags.any { it.equals(tag, ignoreCase = true) }
                    ReelsAuroraChip(
                        label = "#$tag",
                        selected = selected,
                        onClick = {
                            val next = if (selected) {
                                draft.selectedTags.filterNot { it.equals(tag, ignoreCase = true) }
                            } else {
                                draft.selectedTags + tag
                            }
                            draft = draft.copy(selectedTags = next.toImmutableSet())
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickPresetChip(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    colors: AuroraColors,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isEInk = colors.isEInk
    val isAmoled = colors.isDark && colors.isAmoled
    val appHaptics = LocalAppHaptics.current
    val interactionSource = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(14.dp)

    val bgColor = when {
        isEInk && selected -> colors.textPrimary
        isEInk -> colors.surface
        isAmoled && selected -> colors.accent.copy(alpha = 0.16f)
        isAmoled -> colors.background
        selected -> colors.accent.copy(alpha = if (colors.isDark) 0.20f else 0.14f)
        else -> colors.textPrimary.copy(alpha = if (colors.isDark) 0.065f else 0.05f)
    }
    val contentColor = when {
        isEInk && selected -> colors.textOnAccent
        isEInk -> colors.textPrimary
        selected -> colors.accent
        else -> colors.textSecondary
    }

    Row(
        modifier = modifier
            .height(38.dp)
            .reelsTactileSpringPress(
                interactionSource = interactionSource,
                isEInk = isEInk,
            )
            .clip(shape)
            .background(bgColor, shape)
            .then(
                when {
                    isEInk -> Modifier.border(1.5.dp, colors.textPrimary, shape)
                    isAmoled -> Modifier.border(
                        1.dp,
                        if (selected) colors.accent.copy(alpha = 0.50f) else colors.textPrimary.copy(alpha = 0.12f),
                        shape,
                    )
                    else -> Modifier
                },
            )
            .clickable(
                interactionSource = interactionSource,
                indication = if (isEInk) null else LocalIndication.current,
            ) {
                appHaptics.tap()
                onClick()
            }
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(14.dp),
        )
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FilterSectionBlock(
    title: String,
    content: @Composable () -> Unit,
) {
    val colors = AuroraTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Text(
            text = title.uppercase(),
            fontSize = 11.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 0.6.sp,
            color = colors.textSecondary,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp),
            content = { content() },
        )
    }
}
