package eu.kanade.tachiyomi.ui.reels.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import eu.kanade.presentation.components.AuroraFrostCancel
import eu.kanade.presentation.components.AuroraFrostConfirm
import eu.kanade.presentation.components.AuroraFrostDialog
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
) {
    var draft by remember(currentFilter) { mutableStateOf(currentFilter) }
    val colors = AuroraTheme.colors

    AuroraFrostDialog(
        onDismiss = onDismiss,
        title = stringResource(MR.strings.reels_filter_title),
        contentSpacing = 14.dp,
        footer = {
            if (draft.isActive || currentFilter.isActive) {
                AuroraFrostCancel(
                    label = stringResource(MR.strings.action_reset),
                    onClick = {
                        draft = ReelsLocalFilterState()
                        onReset()
                    },
                )
            } else {
                AuroraFrostCancel(
                    label = stringResource(MR.strings.action_cancel),
                    onClick = onDismiss,
                )
            }
            AuroraFrostConfirm(
                label = stringResource(MR.strings.reels_filter_apply),
                onClick = { onApply(draft) },
            )
        },
    ) {
        if (showSourceFiltersAction) {
            val shape = RoundedCornerShape(14.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .background(
                        if (colors.isEInk) {
                            colors.surface
                        } else if (colors.isDark) {
                            Color.White.copy(alpha = 0.08f)
                        } else {
                            Color.White.copy(alpha = 0.72f)
                        },
                        shape,
                    )
                    .border(
                        1.dp,
                        if (colors.isEInk) colors.textPrimary else colors.accent.copy(alpha = 0.45f),
                        shape,
                    )
                    .clickable(onClick = onOpenSourceFilters)
                    .padding(horizontal = 14.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.Tune,
                    contentDescription = null,
                    tint = if (colors.isEInk) colors.textPrimary else colors.accent,
                    modifier = Modifier
                        .padding(end = 8.dp)
                        .size(18.dp),
                )
                Text(
                    text = stringResource(MR.strings.reels_filter_source_filters),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (colors.isEInk) colors.textPrimary else colors.accent,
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
