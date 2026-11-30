package eu.kanade.tachiyomi.ui.reels

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cafe.adriel.voyager.core.model.rememberScreenModel
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import coil3.compose.AsyncImage
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.theme.AuroraTheme
import eu.kanade.tachiyomi.animesource.model.ShortVideoItem
import eu.kanade.tachiyomi.ui.browse.anime.source.browse.SourceFilterAnimeDialog
import eu.kanade.tachiyomi.ui.reels.components.ReelsErrorState
import eu.kanade.tachiyomi.ui.reels.components.ReelsLocalFilterSheet
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.material.PullRefresh
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.EmptyScreen
import java.util.Locale
import kotlin.math.roundToInt

/**
 * One saved album's content (device feature, sign-off prototype): a 3-column preview grid of
 * the category feed with per-item progress bars (watch history fraction) and watched badges
 * (manual mark or >=90% progress); the search field filters the loaded pages client-side;
 * a tap opens the regular reels feed in niche mode at that clip; a long press offers the
 * manual watched mark toggle.
 */
data class ReelsAlbumScreen(
    val sourceId: Long,
    val albumId: String,
    val albumName: String,
) : Screen {

    @OptIn(ExperimentalFoundationApi::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val screenModel = rememberScreenModel { ReelsAlbumScreenModel(sourceId, albumId, albumName) }
        val state by screenModel.state.collectAsStateWithLifecycle()
        var query by remember { mutableStateOf("") }
        var showSearch by remember { mutableStateOf(false) }
        var showFilterSheet by remember { mutableStateOf(false) }
        var showSourceFilterDialog by remember { mutableStateOf(false) }
        var menuItem by remember { mutableStateOf<ShortVideoItem?>(null) }

        val availableTags = remember(state.items) {
            extractAvailableTags(state.items)
        }
        val filtered = remember(state.items, state.localFilter, query, state.watched, state.progress) {
            applyReelsLocalFilter(
                items = state.items,
                filter = state.localFilter,
                query = query,
                watchedIds = state.watched,
                progressMap = state.progress,
            )
        }
        val hasLocalConstraint = query.isNotBlank() || state.localFilter.isActive
        val isSorted = state.localFilter.sort != ReelsVideoSort.Default

        val gridState = rememberLazyGridState()
        val lifecycleOwner = LocalLifecycleOwner.current
        var isLifecycleStarted by remember(lifecycleOwner) {
            mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
        }
        androidx.compose.runtime.DisposableEffect(lifecycleOwner) {
            val observer = LifecycleEventObserver { _, event ->
                isLifecycleStarted = event.targetState.isAtLeast(Lifecycle.State.STARTED)
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
        }
        var initialPreloadTriggered by remember(state.resetCount) { mutableStateOf(false) }
        LaunchedEffect(
            isLifecycleStarted,
            initialPreloadTriggered,
            state.resetCount,
            state.items.size,
            state.isLoading,
            state.isBatchLoading,
            state.canLoadMore,
            state.unsupported,
        ) {
            if (
                isLifecycleStarted &&
                !initialPreloadTriggered &&
                state.items.isNotEmpty() &&
                !state.isLoading &&
                !state.isBatchLoading &&
                state.canLoadMore &&
                !state.unsupported
            ) {
                initialPreloadTriggered = true
                val remaining = ALBUM_INITIAL_PRELOAD_TARGET - state.items.size
                if (remaining > 0) {
                    screenModel.loadMoreBatch(
                        targetAdditionalItems = remaining,
                        maxPages = ALBUM_INITIAL_PRELOAD_MAX_PAGES,
                        silentErrors = true,
                        highlightNew = false,
                        scrollToNew = false,
                    )
                }
            }
        }
        // F03: local search/filters must paginate in FILTERED coordinates. Auto-fill is capped per
        // constraint; beyond the cap the user pulls more pages explicitly, so a miss cannot chain
        // request after request through the whole album.
        var searchAutoPages by remember(query, state.localFilter) { mutableIntStateOf(0) }
        var targetFilteredCount by remember(query, state.localFilter) {
            mutableIntStateOf(ALBUM_FILTER_MIN_VISIBLE_ITEMS)
        }
        LaunchedEffect(
            isLifecycleStarted,
            hasLocalConstraint,
            filtered.size,
            state.items.size,
            state.canLoadMore,
            state.isLoading,
            state.isBatchLoading,
            query,
            state.localFilter,
            targetFilteredCount,
            searchAutoPages,
        ) {
            if (
                isLifecycleStarted &&
                hasLocalConstraint &&
                filtered.size < targetFilteredCount &&
                state.canLoadMore &&
                !state.isLoading &&
                !state.isBatchLoading &&
                searchAutoPages < ALBUM_SEARCH_AUTO_PAGES
            ) {
                searchAutoPages++
                screenModel.loadMore()
            }
        }
        LaunchedEffect(gridState, state.items.size, filtered.size, query, state.localFilter, isSorted, state.isBatchLoading) {
            snapshotFlow { gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0 }
                .collect { lastVisible ->
                    if (lastVisible < filtered.size - 6) return@collect
                    if (isSorted || state.isBatchLoading) return@collect
                    if (!hasLocalConstraint) {
                        screenModel.loadMore()
                    } else if (
                        state.canLoadMore &&
                        !state.isLoading &&
                        searchAutoPages < ALBUM_SEARCH_AUTO_PAGES
                    ) {
                        searchAutoPages++
                        screenModel.loadMore()
                    }
                }
        }
        val context = LocalContext.current
        val snackbarHostState = remember { SnackbarHostState() }
        val retryLabel = stringResource(MR.strings.action_retry)
        val noNewVideosLabel = stringResource(MR.strings.reels_album_refresh_no_new)
        val refreshErrorFallback = stringResource(MR.strings.reels_album_refresh_error)
        // Append failures keep the loaded grid: they surface transiently with an explicit
        // retry of the SAME page/cursor (pagination inputs were not advanced).
        LaunchedEffect(state.pageError) {
            state.pageError?.let { message ->
                val result = snackbarHostState.showSnackbar(
                    message = message,
                    actionLabel = retryLabel,
                    duration = SnackbarDuration.Long,
                )
                screenModel.onPageErrorShown()
                if (result == SnackbarResult.ActionPerformed) screenModel.loadMore()
            }
        }
        LaunchedEffect(state.refreshResult) {
            state.refreshResult?.let { result ->
                try {
                    if (result.addedCount > 0) {
                        if (filtered.isNotEmpty()) {
                            gridState.animateScrollToItem(0)
                        }
                        snackbarHostState.showSnackbar(
                            message = context.stringResource(MR.strings.reels_album_refresh_added, result.addedCount),
                            duration = SnackbarDuration.Short,
                        )
                    } else {
                        snackbarHostState.showSnackbar(
                            message = noNewVideosLabel,
                            duration = SnackbarDuration.Short,
                        )
                    }
                } finally {
                    screenModel.onRefreshResultShown()
                }
            }
        }
        LaunchedEffect(state.refreshError) {
            state.refreshError?.let { message ->
                val result = snackbarHostState.showSnackbar(
                    message = message.ifBlank { refreshErrorFallback },
                    actionLabel = retryLabel,
                    duration = SnackbarDuration.Long,
                )
                screenModel.onRefreshErrorShown()
                if (result == SnackbarResult.ActionPerformed) screenModel.refresh()
            }
        }
        LaunchedEffect(state.batchLoadResult) {
            state.batchLoadResult?.let { result ->
                try {
                    if (result.addedCount > 0) {
                        if (result.scrollToNew && filtered.isNotEmpty()) {
                            val firstNewIndex = filtered.indexOfFirst { it.id in state.newlyLoadedIds }
                            val visibleIndices = gridState.layoutInfo.visibleItemsInfo.map { it.index }
                            if (firstNewIndex >= 0 && firstNewIndex !in visibleIndices) {
                                gridState.animateScrollToItem(firstNewIndex)
                            }
                        }
                        snackbarHostState.showSnackbar(
                            message = context.stringResource(MR.strings.reels_album_batch_loaded, result.addedCount),
                            duration = SnackbarDuration.Short,
                        )
                    }
                } finally {
                    screenModel.onBatchLoadResultShown()
                }
            }
        }

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                Column {
                    AppBar(
                        title = albumName,
                        navigateUp = navigator::pop,
                        actions = {
                            // Report fix: save/unsave this album straight from the AppBar.
                            IconButton(onClick = { screenModel.toggleAlbumSaved() }) {
                                Icon(
                                    imageVector = if (state.isAlbumSaved) {
                                        Icons.Filled.Bookmark
                                    } else {
                                        Icons.Outlined.BookmarkBorder
                                    },
                                    contentDescription = stringResource(MR.strings.reels_albums),
                                    tint = if (state.isAlbumSaved) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                )
                            }
                            // Report fix: start the album as a reels feed from the first video.
                            IconButton(
                                onClick = {
                                    val seedItems = if (filtered.isNotEmpty()) filtered else state.items
                                    if (seedItems.isNotEmpty()) {
                                        ReelsAlbumFeedSeedStore.pending = ReelsAlbumFeedSeed(
                                            albumId = albumId,
                                            items = seedItems,
                                            targetVideoId = null,
                                            nextPage = state.nextPage,
                                            nextCursor = state.nextCursor,
                                            cursorMode = state.cursorMode,
                                            canLoadMore = state.canLoadMore,
                                            sourceId = sourceId,
                                            rawItems = state.items,
                                            localFilter = state.localFilter,
                                        )
                                    }
                                    navigator.push(
                                        ReelsFeedScreen(
                                            sourceId = sourceId,
                                            nicheId = albumId,
                                            nicheName = albumName,
                                        ),
                                    )
                                },
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.PlayArrow,
                                    contentDescription = stringResource(MR.strings.reels_album_play_as_feed),
                                    tint = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                            IconButton(onClick = { showFilterSheet = true }) {
                                Icon(
                                    imageVector = Icons.Outlined.FilterList,
                                    contentDescription = stringResource(MR.strings.reels_filter_title),
                                    tint = if (state.localFilter.isActive) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                )
                            }
                            IconButton(onClick = { showSearch = !showSearch }) {
                                Icon(
                                    imageVector = Icons.Outlined.Search,
                                    contentDescription = stringResource(MR.strings.reels_album_search),
                                    tint = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        },
                    )
                    if (showSearch) {
                        OutlinedTextField(
                            value = query,
                            onValueChange = { query = it },
                            placeholder = { Text(stringResource(MR.strings.reels_album_search)) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                        )
                    }
                    if (state.items.isNotEmpty()) {
                        AlbumBatchControlBar(
                            loadedCount = state.items.size,
                            filteredCount = filtered.size,
                            canLoadMore = state.canLoadMore,
                            isBatchLoading = state.isBatchLoading,
                            onLoadBatch = {
                                screenModel.loadMoreBatch(
                                    targetAdditionalItems = ALBUM_BATCH_LOAD_TARGET,
                                    maxPages = ALBUM_BATCH_MAX_PAGES,
                                    silentErrors = false,
                                    highlightNew = true,
                                    scrollToNew = isSorted,
                                )
                            },
                            onCancelBatch = screenModel::cancelBatchLoad,
                        )
                    }
                }
            },
        ) { paddingValues ->
            when {
                state.items.isEmpty() && state.isLoading -> Box(
                    modifier = Modifier.fillMaxSize().padding(paddingValues),
                    contentAlignment = Alignment.Center,
                ) { CircularProgressIndicator() }
                state.items.isEmpty() && state.unsupported -> EmptyScreen(
                    stringRes = MR.strings.reels_album_unavailable,
                    modifier = Modifier.fillMaxSize(),
                )
                state.items.isEmpty() && state.error != null -> ReelsErrorState(
                    message = state.error.orEmpty(),
                    onRetry = screenModel::loadMore,
                    modifier = Modifier.padding(paddingValues),
                )
                state.items.isEmpty() -> PullRefresh(
                    refreshing = state.isRefreshing,
                    enabled = !state.unsupported,
                    onRefresh = screenModel::refresh,
                    modifier = Modifier.fillMaxSize().padding(paddingValues),
                ) {
                    EmptyScreen(
                        stringRes = MR.strings.reels_feed_empty,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                else -> PullRefresh(
                    refreshing = state.isRefreshing,
                    enabled = !state.unsupported,
                    onRefresh = screenModel::refresh,
                    modifier = Modifier.fillMaxSize().padding(paddingValues),
                ) {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(3),
                        state = gridState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(filtered, key = { it.id }) { item ->
                            val progress = state.progress[item.id] ?: 0f
                            val watched = item.id in state.watched || progress >= 0.9f
                            val durationSec = item.durationSec?.takeIf { it.isFinite() && it > 0f }
                                ?: state.watchDurations[item.id]
                            val isNew = item.id in state.newlyLoadedIds
                            AlbumItemCard(
                                item = item,
                                progress = progress,
                                watched = watched,
                                durationSec = durationSec,
                                isNew = isNew,
                                onClick = {
                                    screenModel.markNewItemSeen(item.id)
                                    ReelsAlbumFeedSeedStore.pending = ReelsAlbumFeedSeed(
                                        albumId = albumId,
                                        items = filtered,
                                        targetVideoId = item.id,
                                        nextPage = state.nextPage,
                                        nextCursor = state.nextCursor,
                                        cursorMode = state.cursorMode,
                                        canLoadMore = state.canLoadMore,
                                        sourceId = sourceId,
                                        rawItems = state.items,
                                        localFilter = state.localFilter,
                                    )
                                    navigator.push(
                                        ReelsFeedScreen(
                                            sourceId = sourceId,
                                            nicheId = albumId,
                                            nicheName = albumName,
                                            initialVideoId = item.id,
                                            // Report fix: resume the saved watch position of the
                                            // tapped clip inside the album feed.
                                            resumeVideoId = item.id,
                                        ),
                                    )
                                },
                                onLongClick = { menuItem = item },
                            )
                        }
                        if (state.isLoading && !state.isBatchLoading) {
                            item {
                                Box(
                                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                                    contentAlignment = Alignment.Center,
                                ) { CircularProgressIndicator() }
                            }
                        }
                        if (hasLocalConstraint && filtered.isEmpty() && !state.isLoading) {
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                Box(
                                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = stringResource(MR.strings.reels_album_search_empty),
                                        style = MaterialTheme.typography.bodyMedium,
                                    )
                                }
                            }
                        }
                        if (state.canLoadMore && !state.isLoading && !state.isBatchLoading && (hasLocalConstraint || isSorted)) {
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                Box(
                                    modifier = Modifier.fillMaxWidth().padding(4.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    TextButton(
                                        onClick = {
                                            if (hasLocalConstraint) {
                                                targetFilteredCount = filtered.size + ALBUM_FILTER_MIN_VISIBLE_ITEMS
                                                searchAutoPages = 0
                                            }
                                            screenModel.loadMoreBatch(
                                                targetAdditionalItems = ALBUM_BATCH_LOAD_TARGET,
                                                maxPages = ALBUM_BATCH_MAX_PAGES,
                                                silentErrors = false,
                                                highlightNew = true,
                                                scrollToNew = isSorted,
                                            )
                                        },
                                    ) {
                                        Text(
                                            stringResource(
                                                MR.strings.reels_album_load_more_batch,
                                                ALBUM_BATCH_LOAD_TARGET,
                                            ),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        menuItem?.let { item ->
            val watched = item.id in state.watched
            AlertDialog(
                onDismissRequest = { menuItem = null },
                confirmButton = {
                    TextButton(
                        onClick = {
                            if (watched) {
                                screenModel.unmarkWatched(item.id)
                            } else {
                                screenModel.markWatched(item.id)
                            }
                            menuItem = null
                        },
                    ) {
                        Text(
                            stringResource(
                                if (watched) {
                                    MR.strings.reels_album_unmark_watched
                                } else {
                                    MR.strings.reels_album_mark_watched
                                },
                            ),
                        )
                    }
                },
                dismissButton = {
                    TextButton(onClick = { menuItem = null }) {
                        Text(stringResource(MR.strings.action_cancel))
                    }
                },
                title = {
                    Text(text = item.title.orEmpty(), maxLines = 2, overflow = TextOverflow.Ellipsis)
                },
            )
        }

        if (showFilterSheet) {
            ReelsLocalFilterSheet(
                currentFilter = state.localFilter,
                availableTags = availableTags,
                showWatchFilter = true,
                showSourceFiltersAction = state.isCategoryOrderCapable,
                onOpenSourceFilters = {
                    showFilterSheet = false
                    showSourceFilterDialog = true
                },
                onApply = { next ->
                    screenModel.setLocalFilter(next)
                    showFilterSheet = false
                },
                onReset = {
                    screenModel.resetLocalFilter()
                    showFilterSheet = false
                },
                onDismiss = { showFilterSheet = false },
            )
        }

        if (showSourceFilterDialog) {
            SourceFilterAnimeDialog(
                onDismissRequest = { showSourceFilterDialog = false },
                filters = state.sourceFilters,
                onReset = {
                    screenModel.resetSourceFilters()
                    showSourceFilterDialog = false
                },
                onFilter = {
                    screenModel.applySourceFilters()
                    showSourceFilterDialog = false
                },
                onUpdate = screenModel::setSourceFilters,
            )
        }
    }

    @Composable
    private fun AlbumBatchControlBar(
        loadedCount: Int,
        filteredCount: Int,
        canLoadMore: Boolean,
        isBatchLoading: Boolean,
        onLoadBatch: () -> Unit,
        onCancelBatch: () -> Unit,
    ) {
        val auroraColors = AuroraTheme.colors
        val countText = if (filteredCount != loadedCount) {
            "$filteredCount / ${stringResource(MR.strings.reels_album_loaded_count, loadedCount)}"
        } else {
            stringResource(MR.strings.reels_album_loaded_count, loadedCount)
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = countText,
                style = MaterialTheme.typography.labelMedium,
                color = auroraColors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (isBatchLoading) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(14.dp),
                        strokeWidth = 2.dp,
                        color = if (auroraColors.isEInk) auroraColors.textPrimary else auroraColors.accent,
                    )
                    TextButton(
                        onClick = onCancelBatch,
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = stringResource(MR.strings.reels_album_stop_loading),
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
            } else if (canLoadMore) {
                val pillBg = if (auroraColors.isEInk) {
                    auroraColors.surface
                } else {
                    auroraColors.accent.copy(alpha = 0.14f)
                }
                val pillBorder = if (auroraColors.isEInk) {
                    auroraColors.divider
                } else {
                    auroraColors.accent.copy(alpha = 0.45f)
                }
                val pillText = if (auroraColors.isEInk) {
                    auroraColors.textPrimary
                } else {
                    auroraColors.accent
                }
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(pillBg)
                        .border(1.dp, pillBorder, CircleShape)
                        .clickable(onClick = onLoadBatch)
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = stringResource(MR.strings.reels_album_load_batch, ALBUM_BATCH_LOAD_TARGET),
                        color = pillText,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
    }

    @OptIn(ExperimentalFoundationApi::class)
    @Composable
    private fun AlbumItemCard(
        item: ShortVideoItem,
        progress: Float,
        watched: Boolean,
        durationSec: Float?,
        isNew: Boolean,
        onClick: () -> Unit,
        onLongClick: () -> Unit,
    ) {
        val auroraColors = AuroraTheme.colors
        val durationLabel = remember(durationSec) { formatReelsDuration(durationSec) }
        val cardShape = RoundedCornerShape(10.dp)
        val newAccent = if (auroraColors.isEInk) auroraColors.textPrimary else auroraColors.accent
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(cardShape)
                .combinedClickable(onClick = onClick, onLongClick = onLongClick),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(3f / 4f)
                    .clip(cardShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .then(
                        if (isNew) {
                            Modifier.border(1.5.dp, newAccent, cardShape)
                        } else {
                            Modifier
                        },
                    ),
            ) {
                AsyncImage(
                    model = item.posterUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                if (isNew) {
                    val newBadgeShape = RoundedCornerShape(6.dp)
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(4.dp)
                            .clip(newBadgeShape)
                            .background(newAccent)
                            .padding(horizontal = 5.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = stringResource(MR.strings.reels_album_badge_new),
                            color = auroraColors.textOnAccent,
                            fontSize = 9.sp,
                            lineHeight = 11.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
                if (watched) {
                    Icon(
                        imageVector = Icons.Filled.Done,
                        contentDescription = stringResource(MR.strings.reels_album_mark_watched),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.align(Alignment.TopEnd).padding(4.dp),
                    )
                }
                if (durationLabel != null) {
                    val badgeShape = RoundedCornerShape(6.dp)
                    val badgeBg = if (auroraColors.isEInk) {
                        auroraColors.surface
                    } else {
                        Color.Black.copy(alpha = 0.72f)
                    }
                    val badgeText = if (auroraColors.isEInk) {
                        auroraColors.textPrimary
                    } else {
                        Color.White
                    }
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 4.dp, bottom = 7.dp)
                            .clip(badgeShape)
                            .background(badgeBg)
                            .then(
                                if (auroraColors.isEInk) {
                                    Modifier.border(1.dp, auroraColors.divider, badgeShape)
                                } else {
                                    Modifier
                                },
                            )
                            .padding(horizontal = 5.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = durationLabel,
                            color = badgeText,
                            fontSize = 10.sp,
                            lineHeight = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .height(3.dp)
                        .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.25f)),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progress)
                            .fillMaxHeight()
                            .background(MaterialTheme.colorScheme.primary),
                    )
                }
            }
            Text(
                text = item.title.orEmpty(),
                style = MaterialTheme.typography.bodySmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}

internal fun formatReelsDuration(durationSec: Float?): String? {
    if (durationSec == null || !durationSec.isFinite() || durationSec <= 0f) return null
    val totalSeconds = durationSec.roundToInt().coerceAtLeast(1)
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        "%d:%02d:%02d".format(Locale.US, hours, minutes, seconds)
    } else {
        "%d:%02d".format(Locale.US, minutes, seconds)
    }
}

// F03: pages auto-appended per local-search/filter constraint before the explicit "load more" action.
private const val ALBUM_SEARCH_AUTO_PAGES = 15
private const val ALBUM_FILTER_MIN_VISIBLE_ITEMS = 21
