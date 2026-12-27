package eu.kanade.presentation.library.anime

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.presentation.components.AuroraCard
import eu.kanade.presentation.library.AURORA_LARGE_GRID_PERFORMANCE_THRESHOLD
import eu.kanade.presentation.library.anime.components.SeriesStackedCoverCard
import eu.kanade.presentation.library.components.AuroraLibraryListBadgeData
import eu.kanade.presentation.library.components.AuroraLibraryListRow
import eu.kanade.presentation.library.components.AuroraLibraryListRowDivider
import eu.kanade.presentation.library.components.GlobalSearchItem
import eu.kanade.presentation.library.components.GlowContourLibraryGridItem
import eu.kanade.presentation.library.components.LazyLibraryGrid
import eu.kanade.presentation.library.components.PinnedBadge
import eu.kanade.presentation.library.components.PinnedSectionHeader
import eu.kanade.presentation.library.components.containsAtLeastMatches
import eu.kanade.presentation.library.components.globalSearchItem
import eu.kanade.presentation.library.components.hasVisibleAuroraLibraryBadge
import eu.kanade.presentation.library.components.idsToHashSet
import eu.kanade.presentation.library.components.resolveGlowContourCornerIndicatorState
import eu.kanade.presentation.library.components.resolveGlowContourLibraryTextSpec
import eu.kanade.presentation.library.components.shouldShowContinueViewingAction
import eu.kanade.presentation.library.resolveAnimeLibraryCardProgressPercent
import eu.kanade.presentation.library.resolveAuroraLibraryListRowMetrics
import eu.kanade.presentation.theme.AuroraTheme
import eu.kanade.presentation.theme.aurora.adaptive.auroraCenteredMaxWidth
import eu.kanade.presentation.theme.aurora.adaptive.rememberAuroraAdaptiveSpec
import eu.kanade.presentation.util.formatRecognizedEpisodeNumberOrNull
import eu.kanade.tachiyomi.animesource.model.SAnime
import eu.kanade.tachiyomi.ui.library.anime.AnimeLibraryItem
import tachiyomi.domain.entries.anime.model.AnimeCover
import tachiyomi.domain.library.anime.LibraryAnime
import tachiyomi.domain.library.model.AuroraLibraryCardStyle
import tachiyomi.domain.library.model.AuroraLibraryListStyle
import tachiyomi.domain.library.model.LibraryDisplayMode
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.series.model.SeriesCoverMode
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.components.Badge
import tachiyomi.presentation.core.components.BadgeGroup
import tachiyomi.presentation.core.components.FastScrollLazyColumn
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.EmptyScreen
import tachiyomi.presentation.core.util.collectAsState
import tachiyomi.presentation.core.util.plus
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.itemsIndexed as listItemsIndexed

@Composable
fun AnimeLibraryAuroraContent(
    items: List<AnimeLibraryItem>,
    selection: List<AnimeLibraryItem>,
    selectedIds: Set<Long> = selection.idsToHashSet { it.id },
    searchQuery: String?,
    hasActiveFilters: Boolean,
    displayMode: LibraryDisplayMode,
    columns: Int,
    onAnimeClicked: (Long) -> Unit,
    onSeriesClicked: (Long) -> Unit = {},
    onToggleSelection: (AnimeLibraryItem) -> Unit,
    onToggleRangeSelection: (AnimeLibraryItem) -> Unit,
    onTogglePinned: (AnimeLibraryItem) -> Unit,
    onContinueWatchingClicked: ((LibraryAnime) -> Unit)?,
    onGlobalSearchClicked: () -> Unit,
    contentPadding: PaddingValues,
    libraryPreferences: LibraryPreferences,
    // H15: caller-retained scroll states (the Aurora pager disposes pages beyond ±1).
    listState: LazyListState = rememberLazyListState(),
    gridState: LazyGridState = rememberLazyGridState(),
) {
    val auroraAdaptiveSpec = rememberAuroraAdaptiveSpec()
    val auroraCardStyle by remember(libraryPreferences) { libraryPreferences.auroraLibraryCardStyle() }.collectAsState()
    val auroraListStyle by remember(libraryPreferences) { libraryPreferences.auroraLibraryListStyle() }.collectAsState()
    val auroraListSize by remember(libraryPreferences) { libraryPreferences.auroraLibraryListSize() }.collectAsState()
    val showUnreadBadge by remember(libraryPreferences) { libraryPreferences.unreadBadge() }.collectAsState()
    val uiPreferences = remember { Injekt.get<UiPreferences>() }
    val enabledAuras by uiPreferences.enabledAuras().collectAsState()
    val useGlowContourCards = auroraCardStyle == AuroraLibraryCardStyle.GlowContour
    val useLargeGridPerformanceMode = items.size > AURORA_LARGE_GRID_PERFORMANCE_THRESHOLD

    if (items.isEmpty()) {
        AnimeLibraryAuroraEmptyScreen(
            searchQuery = searchQuery,
            hasActiveFilters = hasActiveFilters,
            contentPadding = contentPadding,
            onGlobalSearchClicked = onGlobalSearchClicked,
        )
        return
    }

    val safeColumns = columns.coerceAtLeast(0)
    val isSelectionMode = selection.isNotEmpty()
    val onClickAnime = { item: AnimeLibraryItem ->
        if (isSelectionMode) {
            onToggleSelection(item)
        } else {
            when (item) {
                is AnimeLibraryItem.Single -> onAnimeClicked(item.libraryAnime.anime.id)
                is AnimeLibraryItem.Series -> onSeriesClicked(item.librarySeries.id)
            }
        }
    }

    when (displayMode) {
        LibraryDisplayMode.List -> {
            AnimeLibraryAuroraList(
                items = items,
                contentPadding = contentPadding,
                selection = selection,
                selectedIds = selectedIds,
                searchQuery = searchQuery,
                onGlobalSearchClicked = onGlobalSearchClicked,
                onClick = onClickAnime,
                onSeriesClicked = onSeriesClicked,
                onLongClick = onToggleRangeSelection,
                onTogglePinned = onTogglePinned,
                onClickContinueWatching = onContinueWatchingClicked,
                listMaxWidthDp = auroraAdaptiveSpec.listMaxWidthDp,
                horizontalPaddingDp = auroraAdaptiveSpec.contentHorizontalPaddingDp,
                listStyle = auroraListStyle,
                listSize = auroraListSize,
                showUnreadBadge = showUnreadBadge,
                state = listState,
            )
        }

        LibraryDisplayMode.CompactGrid,
        -> {
            if (useGlowContourCards) {
                AnimeLibraryAuroraCardGrid(
                    items = items,
                    columns = safeColumns,
                    contentPadding = contentPadding,
                    selection = selection,
                    selectedIds = selectedIds,
                    searchQuery = searchQuery,
                    onGlobalSearchClicked = onGlobalSearchClicked,
                    showMetadata = true,
                    onClick = onClickAnime,
                    onSeriesClicked = onSeriesClicked,
                    onLongClick = onToggleRangeSelection,
                    onTogglePinned = onTogglePinned,
                    onClickContinueWatching = onContinueWatchingClicked,
                    listMaxWidthDp = auroraAdaptiveSpec.listMaxWidthDp,
                    adaptiveMinCellDp = auroraAdaptiveSpec.compactGridAdaptiveMinCellDp,
                    cardStyle = auroraCardStyle,
                    glowDisplayMode = LibraryDisplayMode.CompactGrid,
                    showUnreadBadge = showUnreadBadge,
                    enabledAuras = enabledAuras,
                    performanceMode = useLargeGridPerformanceMode,
                    state = gridState,
                )
            } else {
                AnimeLibraryCompactGrid(
                    items = items,
                    showTitle = true,
                    columns = safeColumns,
                    contentPadding = contentPadding,
                    selection = selection,
                    selectedIds = selectedIds,
                    onClick = onClickAnime,
                    onSeriesClicked = onSeriesClicked,
                    onLongClick = onToggleRangeSelection,
                    onTogglePinned = onTogglePinned,
                    onClickContinueWatching = onContinueWatchingClicked,
                    searchQuery = searchQuery,
                    onGlobalSearchClicked = onGlobalSearchClicked,
                    state = gridState,
                )
            }
        }

        LibraryDisplayMode.CoverOnlyGrid -> {
            AnimeLibraryAuroraCardGrid(
                items = items,
                columns = safeColumns,
                contentPadding = contentPadding,
                selection = selection,
                selectedIds = selectedIds,
                searchQuery = searchQuery,
                onGlobalSearchClicked = onGlobalSearchClicked,
                showMetadata = false,
                onClick = onClickAnime,
                onSeriesClicked = onSeriesClicked,
                onLongClick = onToggleRangeSelection,
                onTogglePinned = onTogglePinned,
                onClickContinueWatching = onContinueWatchingClicked,
                listMaxWidthDp = auroraAdaptiveSpec.listMaxWidthDp,
                adaptiveMinCellDp = auroraAdaptiveSpec.coverOnlyGridAdaptiveMinCellDp,
                cardStyle = auroraCardStyle,
                glowDisplayMode = LibraryDisplayMode.CoverOnlyGrid,
                showUnreadBadge = showUnreadBadge,
                enabledAuras = enabledAuras,
                performanceMode = useLargeGridPerformanceMode,
                state = gridState,
            )
        }

        LibraryDisplayMode.ComfortableGrid -> {
            AnimeLibraryAuroraCardGrid(
                items = items,
                columns = safeColumns,
                contentPadding = contentPadding,
                selection = selection,
                selectedIds = selectedIds,
                searchQuery = searchQuery,
                onGlobalSearchClicked = onGlobalSearchClicked,
                showMetadata = true,
                onClick = onClickAnime,
                onSeriesClicked = onSeriesClicked,
                onLongClick = onToggleRangeSelection,
                onTogglePinned = onTogglePinned,
                onClickContinueWatching = onContinueWatchingClicked,
                listMaxWidthDp = auroraAdaptiveSpec.listMaxWidthDp,
                adaptiveMinCellDp = auroraAdaptiveSpec.comfortableGridAdaptiveMinCellDp,
                cardStyle = auroraCardStyle,
                glowDisplayMode = LibraryDisplayMode.ComfortableGrid,
                showUnreadBadge = showUnreadBadge,
                enabledAuras = enabledAuras,
                performanceMode = useLargeGridPerformanceMode,
                state = gridState,
            )
        }
    }
}

@Composable
private fun AnimeLibraryAuroraList(
    items: List<AnimeLibraryItem>,
    contentPadding: PaddingValues,
    selection: List<AnimeLibraryItem>,
    selectedIds: Set<Long>,
    searchQuery: String?,
    onGlobalSearchClicked: () -> Unit,
    onClick: (AnimeLibraryItem) -> Unit,
    onSeriesClicked: (Long) -> Unit,
    onLongClick: (AnimeLibraryItem) -> Unit,
    onTogglePinned: (AnimeLibraryItem) -> Unit,
    onClickContinueWatching: ((LibraryAnime) -> Unit)?,
    listMaxWidthDp: Int?,
    horizontalPaddingDp: Int,
    listStyle: AuroraLibraryListStyle,
    listSize: Int,
    showUnreadBadge: Boolean,
    state: LazyListState,
) {
    val colors = AuroraTheme.colors
    val showPinnedSection = remember(items) { items.containsAtLeastMatches(requiredCount = 2) { it.pinned } }
    val isBanner = listStyle == AuroraLibraryListStyle.Banner
    val rowMetrics = remember(listStyle, listSize) {
        resolveAuroraLibraryListRowMetrics(style = listStyle, sizeSetting = listSize)
    }

    FastScrollLazyColumn(
        state = state,
        modifier = Modifier.fillMaxSize(),
        contentPadding = if (isBanner) {
            contentPadding + PaddingValues(horizontal = horizontalPaddingDp.dp, vertical = 12.dp)
        } else {
            contentPadding + PaddingValues(vertical = 8.dp)
        },
        verticalArrangement = if (isBanner) Arrangement.spacedBy(12.dp) else Arrangement.Top,
    ) {
        item {
            if (!searchQuery.isNullOrEmpty()) {
                GlobalSearchItem(
                    modifier = Modifier
                        .fillMaxWidth()
                        .auroraCenteredMaxWidth(listMaxWidthDp)
                        .then(
                            if (isBanner) Modifier else Modifier.padding(horizontal = horizontalPaddingDp.dp),
                        ),
                    searchQuery = searchQuery,
                    onClick = onGlobalSearchClicked,
                )
            }
        }

        if (showPinnedSection) {
            item {
                PinnedSectionHeader(
                    modifier = Modifier
                        .fillMaxWidth()
                        .auroraCenteredMaxWidth(listMaxWidthDp)
                        .then(
                            if (isBanner) Modifier else Modifier.padding(horizontal = horizontalPaddingDp.dp),
                        ),
                )
            }
        }

        listItemsIndexed(
            items = items,
            key = { _, item -> item.id },
            contentType = { _, _ -> "anime_library_aurora_list_${listStyle.name}" },
        ) { index, libraryItem ->
            val isSeries = libraryItem is AnimeLibraryItem.Series
            val libraryAnime = libraryItem.libraryAnime
            val targetAnime = if (isSeries) {
                libraryItem.librarySeries.entries.firstOrNull {
                    it.anime.id == libraryItem.librarySeries.activeAnime?.id
                } ?: libraryAnime
            } else {
                libraryAnime
            }
            val anime = libraryItem.coverAnime ?: targetAnime.anime
            val title = if (isSeries) libraryItem.title else anime.displayTitle
            val activeEpisodeText = formatRecognizedEpisodeNumberOrNull(targetAnime.activeEpisodeNumber)?.let {
                stringResource(AYMR.strings.aurora_library_watching_episode, it)
            }
            val subtitle = when {
                activeEpisodeText != null && libraryItem.totalEpisodes > 0 ->
                    "$activeEpisodeText · ${libraryItem.seenCount}/${libraryItem.totalEpisodes}"
                activeEpisodeText != null -> activeEpisodeText
                libraryItem.totalEpisodes > 0 -> stringResource(
                    AYMR.strings.anime_series_episodes_progress,
                    libraryItem.seenCount,
                    libraryItem.totalEpisodes,
                )
                else -> null
            }
            val visibleUnseenCount = libraryItem.unseenCount.takeIf { showUnreadBadge && it > 0 }
            val hasBadge = libraryItem.downloadCount > 0 ||
                visibleUnseenCount != null ||
                libraryItem.isLocal ||
                libraryItem.sourceLanguage.isNotBlank()
            val seriesHeaderText = if (isSeries) {
                stringResource(AYMR.strings.anime_series_caption_label)
            } else {
                null
            }

            val coverData = remember(anime) {
                AnimeCover(
                    animeId = anime.id,
                    sourceId = anime.source,
                    isAnimeFavorite = anime.favorite,
                    url = anime.thumbnailUrl,
                    lastModified = anime.coverLastModified,
                )
            }
            val onItemClick = {
                if (isSeries && selection.isEmpty()) {
                    onSeriesClicked(libraryItem.librarySeries.id)
                } else {
                    onClick(libraryItem)
                }
            }
            val continueAction: (() -> Unit)? = if (
                shouldShowContinueViewingAction(
                    hasContinueAction = onClickContinueWatching != null,
                    remainingCount = libraryItem.unseenCount,
                )
            ) {
                { onClickContinueWatching?.invoke(targetAnime) }
            } else {
                null
            }

            if (isBanner) {
                AuroraCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .auroraCenteredMaxWidth(listMaxWidthDp)
                        .aspectRatio(2.2f),
                    title = title,
                    coverData = coverData,
                    subtitle = subtitle,
                    seriesHeaderText = seriesHeaderText,
                    customCover = if (isSeries && libraryItem.librarySeries.series.coverMode == SeriesCoverMode.AUTO) {
                        {
                            SeriesStackedCoverCard(
                                covers = libraryItem.covers,
                                isSelected = selectedIds.contains(libraryItem.id),
                            )
                        }
                    } else {
                        null
                    },
                    badge = if (hasBadge) {
                        {
                            BadgeGroup {
                                if (libraryItem.downloadCount > 0) {
                                    Badge(
                                        text = libraryItem.downloadCount.toString(),
                                        color = colors.accent,
                                        textColor = colors.textOnAccent,
                                        shape = RoundedCornerShape(4.dp),
                                    )
                                }
                                if (visibleUnseenCount != null) {
                                    Badge(
                                        text = visibleUnseenCount.toString(),
                                        color = colors.accent,
                                        textColor = colors.textOnAccent,
                                        shape = RoundedCornerShape(4.dp),
                                    )
                                }
                                if (libraryItem.isLocal) {
                                    Badge(
                                        text = stringResource(AYMR.strings.aurora_local),
                                        color = colors.accent,
                                        textColor = colors.textOnAccent,
                                        shape = RoundedCornerShape(4.dp),
                                    )
                                } else if (libraryItem.sourceLanguage.isNotBlank()) {
                                    Badge(
                                        // H12: locale-sensitive uppercase() mangled ISO language codes.
                                        text = libraryItem.sourceLanguage.uppercase(java.util.Locale.ROOT),
                                        color = colors.accent,
                                        textColor = colors.textOnAccent,
                                        shape = RoundedCornerShape(4.dp),
                                    )
                                }
                            }
                        }
                    } else {
                        null
                    },
                    topEndBadge = if (libraryItem.pinned) {
                        { PinnedBadge() }
                    } else {
                        null
                    },
                    menuContent = null,
                    onClick = onItemClick,
                    onLongClick = { onLongClick(libraryItem) },
                    onClickContinueViewing = continueAction,
                    isSelected = selectedIds.contains(libraryItem.id),
                    isSelectionActive = selectedIds.isNotEmpty(),
                    coverHeightFraction = 0.62f,
                    titleMaxLines = 1,
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .auroraCenteredMaxWidth(listMaxWidthDp),
                ) {
                    if (index > 0) {
                        AuroraLibraryListRowDivider()
                    }
                    AuroraLibraryListRow(
                        title = title,
                        coverData = coverData,
                        metrics = rowMetrics,
                        seriesHeaderText = seriesHeaderText,
                        subtitle = subtitle,
                        progressPercent = if (rowMetrics.showProgressBar) {
                            resolveAnimeLibraryCardProgressPercent(
                                seenCount = libraryItem.seenCount,
                                totalCount = libraryItem.totalEpisodes,
                                lastSecondSeen = targetAnime.lastSeenEpisodeLastSecond,
                                totalSeconds = targetAnime.lastSeenEpisodeTotalSeconds,
                                isActiveUnseen = targetAnime.activeEpisodeNumber != null,
                            )
                        } else {
                            null
                        },
                        badgeData = AuroraLibraryListBadgeData(
                            downloadLabel = libraryItem.downloadCount.takeIf { it > 0 }?.toString(),
                            unreadCount = visibleUnseenCount,
                            isLocal = libraryItem.isLocal,
                            language = libraryItem.sourceLanguage.takeIf { !libraryItem.isLocal && it.isNotBlank() },
                        ),
                        isPinned = libraryItem.pinned,
                        isSelected = selectedIds.contains(libraryItem.id),
                        isSelectionActive = selectedIds.isNotEmpty(),
                        onClick = onItemClick,
                        onLongClick = { onLongClick(libraryItem) },
                        onClickContinueViewing = continueAction,
                    )
                }
            }
        }
    }
}

@Composable
private fun AnimeLibraryAuroraCardGrid(
    items: List<AnimeLibraryItem>,
    columns: Int,
    contentPadding: PaddingValues,
    selection: List<AnimeLibraryItem>,
    selectedIds: Set<Long>,
    searchQuery: String?,
    onGlobalSearchClicked: () -> Unit,
    showMetadata: Boolean,
    onClick: (AnimeLibraryItem) -> Unit,
    onSeriesClicked: (Long) -> Unit,
    onLongClick: (AnimeLibraryItem) -> Unit,
    onTogglePinned: (AnimeLibraryItem) -> Unit,
    onClickContinueWatching: ((LibraryAnime) -> Unit)?,
    listMaxWidthDp: Int?,
    adaptiveMinCellDp: Int,
    cardStyle: AuroraLibraryCardStyle,
    glowDisplayMode: LibraryDisplayMode,
    showUnreadBadge: Boolean,
    enabledAuras: Set<String> = emptySet(),
    performanceMode: Boolean = false,
    state: LazyGridState,
) {
    val useGlowContourCards = cardStyle == AuroraLibraryCardStyle.GlowContour
    val showPinnedSection = remember(items) { items.containsAtLeastMatches(requiredCount = 2) { it.pinned } }
    val textSpec = resolveGlowContourLibraryTextSpec(glowDisplayMode)

    LazyLibraryGrid(
        state = state,
        modifier = Modifier
            .fillMaxSize()
            .auroraCenteredMaxWidth(listMaxWidthDp),
        columns = columns,
        adaptiveMinCellDp = adaptiveMinCellDp,
        contentPadding = contentPadding,
    ) {
        globalSearchItem(searchQuery, onGlobalSearchClicked)

        if (showPinnedSection) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                PinnedSectionHeader(
                    modifier = Modifier
                        .fillMaxWidth()
                        .auroraCenteredMaxWidth(listMaxWidthDp),
                )
            }
        }

        gridItems(
            items = items,
            key = { it.id },
            contentType = {
                if (showMetadata) {
                    "anime_library_aurora_comfortable_grid_item"
                } else {
                    "anime_library_aurora_cover_only_grid_item"
                }
            },
        ) { libraryItem ->
            val isSeries = libraryItem is AnimeLibraryItem.Series
            val libraryAnime = libraryItem.libraryAnime
            val targetAnime = if (isSeries) {
                libraryItem.librarySeries.entries.firstOrNull {
                    it.anime.id == libraryItem.librarySeries.activeAnime?.id
                } ?: libraryAnime
            } else {
                libraryAnime
            }
            val anime = libraryItem.coverAnime ?: targetAnime.anime
            val title = if (isSeries) libraryItem.title else anime.displayTitle
            val activeEpisodeText = formatRecognizedEpisodeNumberOrNull(targetAnime.activeEpisodeNumber)?.let {
                stringResource(AYMR.strings.aurora_library_watching_episode, it)
            }
            val subtitle = when {
                !showMetadata -> null
                activeEpisodeText != null -> activeEpisodeText
                libraryItem.totalEpisodes > 0 -> stringResource(
                    AYMR.strings.anime_series_episodes_progress,
                    libraryItem.seenCount,
                    libraryItem.totalEpisodes,
                )
                else -> null
            }
            val seriesHeaderText = if (isSeries) {
                stringResource(AYMR.strings.anime_series_caption_label)
            } else {
                null
            }
            val hasBadge = hasVisibleAuroraLibraryBadge(
                downloadCount = libraryItem.downloadCount,
                remainingCount = libraryItem.unseenCount,
                showUnreadBadge = showUnreadBadge,
                isLocal = libraryItem.isLocal,
                sourceLanguage = libraryItem.sourceLanguage,
            )
            val progressPercent = resolveAnimeLibraryCardProgressPercent(
                seenCount = libraryItem.seenCount,
                totalCount = libraryItem.totalEpisodes,
                lastSecondSeen = targetAnime.lastSeenEpisodeLastSecond,
                totalSeconds = targetAnime.lastSeenEpisodeTotalSeconds,
                isActiveUnseen = targetAnime.activeEpisodeNumber != null,
            )
            val cornerIndicatorState = resolveGlowContourCornerIndicatorState(
                hasContinueAction = onClickContinueWatching != null,
                remainingCount = libraryItem.unseenCount,
                isFinished = anime.status == SAnime.COMPLETED.toLong() ||
                    anime.status == SAnime.PUBLISHING_FINISHED.toLong() ||
                    anime.status == SAnime.CANCELLED.toLong(),
            )

            val coverData = remember(anime) {
                AnimeCover(
                    animeId = anime.id,
                    sourceId = anime.source,
                    isAnimeFavorite = anime.favorite,
                    url = anime.thumbnailUrl,
                    lastModified = anime.coverLastModified,
                )
            }

            if (useGlowContourCards) {
                GlowContourLibraryGridItem(
                    modifier = Modifier,
                    title = title,
                    subtitle = subtitle,
                    coverData = coverData,
                    progressPercent = progressPercent,
                    cardAspectRatio = 0.76f,
                    cornerIndicatorState = cornerIndicatorState,
                    seriesHeaderText = seriesHeaderText,
                    enabledAuras = enabledAuras,
                    performanceMode = performanceMode,
                    customCover = if (isSeries && libraryItem.librarySeries.series.coverMode == SeriesCoverMode.AUTO) {
                        {
                            SeriesStackedCoverCard(
                                covers = libraryItem.covers,
                                isSelected = selectedIds.contains(libraryItem.id),
                            )
                        }
                    } else {
                        null
                    },
                    textSpec = textSpec,
                    badge = if (hasBadge) {
                        {
                            AnimeAuroraBadgeGroup(
                                item = libraryItem,
                                showUnreadBadge = showUnreadBadge,
                                glowStyle = true,
                            )
                        }
                    } else {
                        null
                    },
                    topEndBadge = if (libraryItem.pinned) {
                        { PinnedBadge() }
                    } else {
                        null
                    },
                    menuContent = null,
                    onClick = {
                        if (isSeries && selection.isEmpty()) {
                            onSeriesClicked(libraryItem.librarySeries.id)
                        } else {
                            onClick(libraryItem)
                        }
                    },
                    onLongClick = { onLongClick(libraryItem) },
                    onClickContinueViewing = if (
                        shouldShowContinueViewingAction(
                            hasContinueAction = onClickContinueWatching != null,
                            remainingCount = libraryItem.unseenCount,
                        )
                    ) {
                        { onClickContinueWatching?.invoke(targetAnime) }
                    } else {
                        null
                    },
                    isSelected = selectedIds.contains(libraryItem.id),
                    isSelectionActive = selectedIds.isNotEmpty(),
                    gridColumns = columns,
                )
            } else {
                AuroraCard(
                    modifier = Modifier.aspectRatio(if (showMetadata) 0.66f else 0.6f),
                    title = title,
                    coverData = coverData,
                    subtitle = subtitle,
                    seriesHeaderText = seriesHeaderText,
                    customCover = if (isSeries && libraryItem.librarySeries.series.coverMode == SeriesCoverMode.AUTO) {
                        {
                            SeriesStackedCoverCard(
                                covers = libraryItem.covers,
                                isSelected = selectedIds.contains(libraryItem.id),
                            )
                        }
                    } else {
                        null
                    },
                    badge = if (hasBadge) {
                        {
                            AnimeAuroraBadgeGroup(
                                item = libraryItem,
                                showUnreadBadge = showUnreadBadge,
                                glowStyle = false,
                            )
                        }
                    } else {
                        null
                    },
                    onClick = {
                        if (isSeries && selection.isEmpty()) {
                            onSeriesClicked(libraryItem.librarySeries.id)
                        } else {
                            onClick(libraryItem)
                        }
                    },
                    onLongClick = { onLongClick(libraryItem) },
                    onClickContinueViewing = if (
                        shouldShowContinueViewingAction(
                            hasContinueAction = onClickContinueWatching != null,
                            remainingCount = libraryItem.unseenCount,
                        )
                    ) {
                        { onClickContinueWatching?.invoke(targetAnime) }
                    } else {
                        null
                    },
                    isSelected = selectedIds.contains(libraryItem.id),
                    isSelectionActive = selectedIds.isNotEmpty(),
                    performanceMode = performanceMode,
                    coverHeightFraction = if (showMetadata) 0.68f else 1f,
                    titleMaxLines = if (showMetadata) 1 else 2,
                    gridColumns = columns,
                    topEndBadge = if (libraryItem.pinned) {
                        { PinnedBadge() }
                    } else {
                        null
                    },
                    menuContent = null,
                )
            }
        }
    }
}

@Composable
private fun AnimeAuroraBadgeGroup(
    item: AnimeLibraryItem,
    showUnreadBadge: Boolean,
    glowStyle: Boolean,
) {
    val colors = AuroraTheme.colors
    val badgeContainerColor = if (glowStyle) {
        colors.surface.copy(alpha = 0.82f)
    } else {
        colors.accent
    }
    val badgeTextColor = if (glowStyle) {
        colors.textPrimary
    } else {
        colors.textOnAccent
    }

    BadgeGroup {
        if (item.downloadCount > 0) {
            Badge(
                text = item.downloadCount.toString(),
                color = badgeContainerColor,
                textColor = badgeTextColor,
                shape = RoundedCornerShape(4.dp),
            )
        }
        if (showUnreadBadge && item.unseenCount > 0) {
            Badge(
                text = item.unseenCount.toString(),
                color = badgeContainerColor,
                textColor = badgeTextColor,
                shape = RoundedCornerShape(4.dp),
            )
        }
        if (item.isLocal) {
            Badge(
                text = stringResource(AYMR.strings.aurora_local),
                color = badgeContainerColor,
                textColor = badgeTextColor,
                shape = RoundedCornerShape(4.dp),
            )
        } else if (item.sourceLanguage.isNotBlank()) {
            Badge(
                // H12: locale-sensitive uppercase() mangled ISO language codes.
                text = item.sourceLanguage.uppercase(java.util.Locale.ROOT),
                color = badgeContainerColor,
                textColor = badgeTextColor,
                shape = RoundedCornerShape(4.dp),
            )
        }
    }
}

@Composable
private fun AnimeLibraryAuroraEmptyScreen(
    searchQuery: String?,
    hasActiveFilters: Boolean,
    contentPadding: PaddingValues,
    onGlobalSearchClicked: () -> Unit,
) {
    val message = when {
        !searchQuery.isNullOrEmpty() -> MR.strings.no_results_found
        hasActiveFilters -> MR.strings.error_no_match
        else -> MR.strings.information_no_manga_category
    }

    Column(
        modifier = Modifier
            .padding(contentPadding + PaddingValues(8.dp))
            .fillMaxSize(),
    ) {
        if (!searchQuery.isNullOrEmpty()) {
            GlobalSearchItem(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.CenterHorizontally),
                searchQuery = searchQuery,
                onClick = onGlobalSearchClicked,
            )
        }

        EmptyScreen(
            stringRes = message,
            modifier = Modifier.weight(1f),
        )
    }
}
