package eu.kanade.presentation.library.manga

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
import eu.kanade.presentation.library.manga.components.SeriesStackedCoverCard
import eu.kanade.presentation.library.resolveAuroraLibraryListRowMetrics
import eu.kanade.presentation.library.resolveMangaLibraryCardProgressPercent
import eu.kanade.presentation.theme.AuroraTheme
import eu.kanade.presentation.theme.aurora.adaptive.auroraCenteredMaxWidth
import eu.kanade.presentation.theme.aurora.adaptive.rememberAuroraAdaptiveSpec
import eu.kanade.presentation.util.formatRecognizedChapterNumberOrNull
import eu.kanade.tachiyomi.source.model.SManga
import eu.kanade.tachiyomi.ui.library.manga.MangaLibraryItem
import tachiyomi.domain.entries.manga.model.MangaCover
import tachiyomi.domain.library.manga.LibraryManga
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
fun MangaLibraryAuroraContent(
    items: List<MangaLibraryItem>,
    selection: List<MangaLibraryItem>,
    selectedIds: Set<Long> = selection.idsToHashSet { it.id },
    searchQuery: String?,
    hasActiveFilters: Boolean,
    displayMode: LibraryDisplayMode,
    columns: Int,
    onMangaClicked: (Long) -> Unit,
    onSeriesClicked: (Long) -> Unit,
    onToggleSelection: (MangaLibraryItem) -> Unit,
    onToggleRangeSelection: (MangaLibraryItem) -> Unit,
    onTogglePinned: (MangaLibraryItem) -> Unit,
    onContinueReadingClicked: ((LibraryManga) -> Unit)?,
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
        MangaLibraryAuroraEmptyScreen(
            searchQuery = searchQuery,
            hasActiveFilters = hasActiveFilters,
            contentPadding = contentPadding,
            onGlobalSearchClicked = onGlobalSearchClicked,
        )
        return
    }

    val safeColumns = columns.coerceAtLeast(0)
    val isSelectionMode = selection.isNotEmpty()
    val onClickManga = { item: MangaLibraryItem ->
        if (isSelectionMode) {
            onToggleSelection(item)
        } else {
            when (item) {
                is MangaLibraryItem.Single -> onMangaClicked(item.libraryManga.manga.id)
                is MangaLibraryItem.Series -> onSeriesClicked(item.librarySeries.id)
            }
        }
    }

    when (displayMode) {
        LibraryDisplayMode.List -> {
            MangaLibraryAuroraList(
                items = items,
                contentPadding = contentPadding,
                selection = selection,
                selectedIds = selectedIds,
                searchQuery = searchQuery,
                onGlobalSearchClicked = onGlobalSearchClicked,
                onClick = onClickManga,
                onSeriesClicked = onSeriesClicked,
                onLongClick = onToggleRangeSelection,
                onTogglePinned = onTogglePinned,
                onClickContinueReading = onContinueReadingClicked,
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
                MangaLibraryAuroraCardGrid(
                    items = items,
                    columns = safeColumns,
                    contentPadding = contentPadding,
                    selection = selection,
                    selectedIds = selectedIds,
                    searchQuery = searchQuery,
                    onGlobalSearchClicked = onGlobalSearchClicked,
                    showMetadata = true,
                    onClick = onClickManga,
                    onSeriesClicked = onSeriesClicked,
                    onLongClick = onToggleRangeSelection,
                    onTogglePinned = onTogglePinned,
                    onClickContinueReading = onContinueReadingClicked,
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
                MangaLibraryCompactGrid(
                    items = items,
                    showTitle = true,
                    columns = safeColumns,
                    contentPadding = contentPadding,
                    selection = selection,
                    selectedIds = selectedIds,
                    onClick = onClickManga,
                    onSeriesClicked = onSeriesClicked,
                    onLongClick = onToggleRangeSelection,
                    onTogglePinned = onTogglePinned,
                    onClickContinueReading = onContinueReadingClicked,
                    searchQuery = searchQuery,
                    onGlobalSearchClicked = onGlobalSearchClicked,
                    state = gridState,
                )
            }
        }

        LibraryDisplayMode.CoverOnlyGrid -> {
            MangaLibraryAuroraCardGrid(
                items = items,
                columns = safeColumns,
                contentPadding = contentPadding,
                selection = selection,
                selectedIds = selectedIds,
                searchQuery = searchQuery,
                onGlobalSearchClicked = onGlobalSearchClicked,
                showMetadata = false,
                onClick = onClickManga,
                onSeriesClicked = onSeriesClicked,
                onLongClick = onToggleRangeSelection,
                onTogglePinned = onTogglePinned,
                onClickContinueReading = onContinueReadingClicked,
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
            MangaLibraryAuroraCardGrid(
                items = items,
                columns = safeColumns,
                contentPadding = contentPadding,
                selection = selection,
                selectedIds = selectedIds,
                searchQuery = searchQuery,
                onGlobalSearchClicked = onGlobalSearchClicked,
                showMetadata = true,
                onClick = onClickManga,
                onSeriesClicked = onSeriesClicked,
                onLongClick = onToggleRangeSelection,
                onTogglePinned = onTogglePinned,
                onClickContinueReading = onContinueReadingClicked,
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
private fun MangaLibraryAuroraList(
    items: List<MangaLibraryItem>,
    contentPadding: PaddingValues,
    selection: List<MangaLibraryItem>,
    selectedIds: Set<Long>,
    searchQuery: String?,
    onGlobalSearchClicked: () -> Unit,
    onClick: (MangaLibraryItem) -> Unit,
    onSeriesClicked: (Long) -> Unit,
    onLongClick: (MangaLibraryItem) -> Unit,
    onTogglePinned: (MangaLibraryItem) -> Unit,
    onClickContinueReading: ((LibraryManga) -> Unit)?,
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
            contentType = { _, _ -> "manga_library_aurora_list_${listStyle.name}" },
        ) { index, libraryItem ->
            val isSeries = libraryItem is MangaLibraryItem.Series
            val libraryManga = libraryItem.libraryManga
            val targetManga = if (isSeries) {
                libraryItem.librarySeries.entries.firstOrNull {
                    it.manga.id == libraryItem.librarySeries.activeManga?.id
                } ?: libraryManga
            } else {
                libraryManga
            }
            val manga = libraryItem.coverManga ?: targetManga.manga
            val title = if (isSeries) libraryItem.title else manga.displayTitle
            val activeChapterText = formatRecognizedChapterNumberOrNull(targetManga.activeChapterNumber)?.let {
                stringResource(AYMR.strings.aurora_library_reading_chapter, it)
            }
            val subtitle = when {
                activeChapterText != null && libraryItem.totalChapters > 0 ->
                    "$activeChapterText · ${libraryItem.readCount}/${libraryItem.totalChapters}"
                activeChapterText != null -> activeChapterText
                libraryItem.totalChapters > 0 -> stringResource(
                    AYMR.strings.manga_series_chapters_progress,
                    libraryItem.readCount,
                    libraryItem.totalChapters,
                )
                else -> null
            }
            val visibleUnreadCount = libraryItem.unreadCount.takeIf { showUnreadBadge && it > 0 }
            val hasBadge = libraryItem.downloadCount > 0 ||
                visibleUnreadCount != null ||
                libraryItem.isLocal ||
                libraryItem.sourceLanguage.isNotBlank()
            val seriesHeaderText = if (isSeries) {
                stringResource(AYMR.strings.manga_series_caption_label)
            } else {
                null
            }

            val coverData = remember(manga) {
                MangaCover(
                    mangaId = manga.id,
                    sourceId = manga.source,
                    isMangaFavorite = manga.favorite,
                    url = manga.thumbnailUrl,
                    lastModified = manga.coverLastModified,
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
                    hasContinueAction = onClickContinueReading != null,
                    remainingCount = libraryItem.unreadCount,
                )
            ) {
                { onClickContinueReading?.invoke(targetManga) }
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
                                if (visibleUnreadCount != null) {
                                    Badge(
                                        text = visibleUnreadCount.toString(),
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
                            resolveMangaLibraryCardProgressPercent(
                                readCount = libraryItem.readCount,
                                totalCount = libraryItem.totalChapters,
                                lastPageRead = targetManga.lastReadChapterLastPage,
                                isActiveUnread = targetManga.activeChapterNumber != null,
                            )
                        } else {
                            null
                        },
                        badgeData = AuroraLibraryListBadgeData(
                            downloadLabel = libraryItem.downloadCount.takeIf { it > 0 }?.toString(),
                            unreadCount = visibleUnreadCount,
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
private fun MangaLibraryAuroraCardGrid(
    items: List<MangaLibraryItem>,
    columns: Int,
    contentPadding: PaddingValues,
    selection: List<MangaLibraryItem>,
    selectedIds: Set<Long>,
    searchQuery: String?,
    onGlobalSearchClicked: () -> Unit,
    showMetadata: Boolean,
    onClick: (MangaLibraryItem) -> Unit,
    onSeriesClicked: (Long) -> Unit,
    onLongClick: (MangaLibraryItem) -> Unit,
    onTogglePinned: (MangaLibraryItem) -> Unit,
    onClickContinueReading: ((LibraryManga) -> Unit)?,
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
                    "manga_library_aurora_comfortable_grid_item"
                } else {
                    "manga_library_aurora_cover_only_grid_item"
                }
            },
        ) { libraryItem ->
            val isSeries = libraryItem is MangaLibraryItem.Series
            val libraryManga = libraryItem.libraryManga
            val targetManga = if (isSeries) {
                libraryItem.librarySeries.entries.firstOrNull {
                    it.manga.id == libraryItem.librarySeries.activeManga?.id
                } ?: libraryManga
            } else {
                libraryManga
            }
            val manga = libraryItem.coverManga ?: targetManga.manga
            val title = if (isSeries) libraryItem.title else manga.displayTitle
            val activeChapterText = formatRecognizedChapterNumberOrNull(targetManga.activeChapterNumber)?.let {
                stringResource(AYMR.strings.aurora_library_reading_chapter, it)
            }
            val subtitle = when {
                !showMetadata -> null
                activeChapterText != null -> activeChapterText
                libraryItem.totalChapters > 0 -> stringResource(
                    AYMR.strings.manga_series_chapters_progress,
                    libraryItem.readCount,
                    libraryItem.totalChapters,
                )
                else -> null
            }
            val seriesHeaderText = if (isSeries) {
                stringResource(AYMR.strings.manga_series_caption_label)
            } else {
                null
            }
            val hasBadge = hasVisibleAuroraLibraryBadge(
                downloadCount = libraryItem.downloadCount,
                remainingCount = libraryItem.unreadCount,
                showUnreadBadge = showUnreadBadge,
                isLocal = libraryItem.isLocal,
                sourceLanguage = libraryItem.sourceLanguage,
            )
            val progressPercent = resolveMangaLibraryCardProgressPercent(
                readCount = libraryItem.readCount,
                totalCount = libraryItem.totalChapters,
                lastPageRead = targetManga.lastReadChapterLastPage,
                isActiveUnread = targetManga.activeChapterNumber != null,
            )
            val cornerIndicatorState = resolveGlowContourCornerIndicatorState(
                hasContinueAction = onClickContinueReading != null,
                remainingCount = libraryItem.unreadCount,
                isFinished = manga.status == SManga.COMPLETED.toLong() ||
                    manga.status == SManga.PUBLISHING_FINISHED.toLong() ||
                    manga.status == SManga.CANCELLED.toLong(),
            )

            val coverData = remember(manga) {
                MangaCover(
                    mangaId = manga.id,
                    sourceId = manga.source,
                    isMangaFavorite = manga.favorite,
                    url = manga.thumbnailUrl,
                    lastModified = manga.coverLastModified,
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
                            MangaAuroraBadgeGroup(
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
                            hasContinueAction = onClickContinueReading != null,
                            remainingCount = libraryItem.unreadCount,
                        )
                    ) {
                        { onClickContinueReading?.invoke(targetManga) }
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
                            MangaAuroraBadgeGroup(
                                item = libraryItem,
                                showUnreadBadge = showUnreadBadge,
                                glowStyle = false,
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
                            hasContinueAction = onClickContinueReading != null,
                            remainingCount = libraryItem.unreadCount,
                        )
                    ) {
                        { onClickContinueReading?.invoke(targetManga) }
                    } else {
                        null
                    },
                    isSelected = selectedIds.contains(libraryItem.id),
                    isSelectionActive = selectedIds.isNotEmpty(),
                    performanceMode = performanceMode,

                    coverHeightFraction = if (showMetadata) 0.68f else 1f,
                    titleMaxLines = if (showMetadata) 1 else 2,
                    gridColumns = columns,
                )
            }
        }
    }
}

@Composable
private fun MangaAuroraBadgeGroup(
    item: MangaLibraryItem,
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
        if (showUnreadBadge && item.unreadCount > 0) {
            Badge(
                text = item.unreadCount.toString(),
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
                text = item.sourceLanguage.uppercase(java.util.Locale.ROOT),
                color = badgeContainerColor,
                textColor = badgeTextColor,
                shape = RoundedCornerShape(4.dp),
            )
        }
    }
}

@Composable
private fun MangaLibraryAuroraEmptyScreen(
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
            eu.kanade.presentation.library.components.GlobalSearchItem(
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
