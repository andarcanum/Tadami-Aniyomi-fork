package eu.kanade.tachiyomi.ui.reels

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.History
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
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
import coil3.request.ImageRequest
import coil3.request.crossfade
import coil3.request.transformations
import eu.kanade.presentation.components.AuroraFrostCancel
import eu.kanade.presentation.components.AuroraFrostConfirm
import eu.kanade.presentation.components.AuroraFrostDialog
import eu.kanade.presentation.theme.AuroraTheme
import eu.kanade.presentation.theme.auroraHeaderIconSurface
import eu.kanade.presentation.theme.resolveAuroraHeaderIconTint
import eu.kanade.tachiyomi.animesource.model.ShortVideoItem
import eu.kanade.tachiyomi.ui.browse.anime.source.browse.SourceFilterAnimeDialog
import eu.kanade.tachiyomi.ui.home.LocalHomeHazeState
import eu.kanade.tachiyomi.ui.reels.components.ReelsAlbumFastScroller
import eu.kanade.tachiyomi.ui.reels.components.ReelsAuroraChip
import eu.kanade.tachiyomi.ui.reels.components.ReelsAuroraGlowDivider
import eu.kanade.tachiyomi.ui.reels.components.ReelsAuroraSearchField
import eu.kanade.tachiyomi.ui.reels.components.ReelsErrorState
import eu.kanade.tachiyomi.ui.reels.components.ReelsLocalFilterSheet
import eu.kanade.tachiyomi.ui.reels.components.reelsAuroraBackdrop
import eu.kanade.tachiyomi.ui.reels.components.resolveAlbumLastVisitedIndex
import eu.kanade.tachiyomi.ui.reels.player.ReelsBlurTransformation
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.domain.source.anime.service.AnimeSourceManager
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.material.PullRefresh
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.EmptyScreen
import tachiyomi.presentation.core.util.LocalAppHaptics
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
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
        val screenModel = rememberScreenModel {
            ReelsAlbumScreenModel(
                sourceId = sourceId,
                albumId = albumId,
                albumName = albumName,
                sessionCache = ReelsAlbumSessionCache.shared,
            )
        }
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
                isStillMedia = screenModel::isStillItem,
            )
        }
        val hasLocalConstraint = query.isNotBlank() || state.localFilter.isActive
        val isSorted = state.localFilter.sort != ReelsVideoSort.Default

        val gridState = rememberLazyGridState()
        val scope = rememberCoroutineScope()
        val appHaptics = LocalAppHaptics.current
        val watchedIndices = remember(filtered, state.watched, state.progress) {
            buildList {
                filtered.forEachIndexed { idx, item ->
                    if (item.id in state.watched || (state.progress[item.id] ?: 0f) > 0f) {
                        add(idx)
                    }
                }
            }
        }
        val lastVisitedIndex = remember(
            filtered,
            state.watchTimestamps,
            state.lastOpenedVideoId,
            state.lastOpenedAtMs,
            state.watched,
        ) {
            resolveAlbumLastVisitedIndex(
                items = filtered,
                watchTimestamps = state.watchTimestamps,
                lastOpenedVideoId = state.lastOpenedVideoId,
                lastOpenedAtMs = state.lastOpenedAtMs,
                watchedIds = state.watched,
            )
        }
        val isLastVisitedVisible by remember(gridState, lastVisitedIndex) {
            derivedStateOf {
                val target = lastVisitedIndex ?: return@derivedStateOf true
                val targetGridIndex = target + ALBUM_GRID_HEADER_COUNT
                gridState.layoutInfo.visibleItemsInfo.any { it.index == targetGridIndex }
            }
        }
        val showContinuePill = lastVisitedIndex != null && lastVisitedIndex >= 6 && !isLastVisitedVisible
        var pillTargetIndex by remember { mutableIntStateOf(0) }
        LaunchedEffect(lastVisitedIndex) {
            if (lastVisitedIndex != null) {
                pillTargetIndex = lastVisitedIndex
            }
        }
        val displayPillIndex = lastVisitedIndex ?: pillTargetIndex
        val isPillTargetBelow by remember(gridState, displayPillIndex) {
            derivedStateOf {
                val targetGridIndex = displayPillIndex + ALBUM_GRID_HEADER_COUNT
                targetGridIndex > gridState.firstVisibleItemIndex
            }
        }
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
        // Viewport-driven lazy metadata enrichment (contract v33): resolves per-clip posters
        // and durations for visible tiles + a small buffer around the viewport.
        LaunchedEffect(gridState, filtered, isLifecycleStarted) {
            if (!isLifecycleStarted || filtered.isEmpty()) return@LaunchedEffect
            snapshotFlow {
                val visibleItemIndices = gridState.layoutInfo.visibleItemsInfo
                    .map { it.index - ALBUM_GRID_HEADER_COUNT }
                    .filter { it in filtered.indices }
                if (visibleItemIndices.isEmpty()) {
                    emptyList()
                } else {
                    val first = (visibleItemIndices.min() - 3).coerceAtLeast(0)
                    val last = (visibleItemIndices.max() + 6).coerceAtMost(filtered.lastIndex)
                    (first..last).mapNotNull { idx -> filtered.getOrNull(idx)?.id }
                }
            }
                .distinctUntilChanged()
                .collect { windowIds ->
                    if (windowIds.isNotEmpty()) {
                        screenModel.requestVisibleMetadataEnrichment(windowIds)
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
        LaunchedEffect(
            gridState,
            state.items.size,
            filtered.size,
            query,
            state.localFilter,
            isSorted,
            state.isBatchLoading,
        ) {
            snapshotFlow {
                val lastGridIdx = gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
                (lastGridIdx - ALBUM_GRID_HEADER_COUNT).coerceAtLeast(0)
            }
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
                            if (firstNewIndex >= 0) {
                                val targetGridIndex = firstNewIndex + ALBUM_GRID_HEADER_COUNT
                                val visibleIndices = gridState.layoutInfo.visibleItemsInfo.map { it.index }
                                if (targetGridIndex !in visibleIndices) {
                                    gridState.animateScrollToItem(targetGridIndex)
                                }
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

        val auroraColors = AuroraTheme.colors
        val density = LocalDensity.current
        val sourceName = remember(sourceId) {
            runCatching { Injekt.get<AnimeSourceManager>().get(sourceId)?.name }.getOrNull()
        }
        val heroPosterUrl = remember(state.items) {
            state.items.firstOrNull { it.posterUrl.isNotBlank() }?.posterUrl.orEmpty()
        }
        val heroCollapseThresholdPx = with(density) { 128.dp.toPx() }
        val isScrolledPastHero by remember(gridState, heroCollapseThresholdPx) {
            derivedStateOf {
                gridState.firstVisibleItemIndex > 0 ||
                    gridState.firstVisibleItemScrollOffset > heroCollapseThresholdPx
            }
        }
        val hasHeroContent = state.items.isNotEmpty()
        val openAlbumFeed: (ShortVideoItem?) -> Unit = { targetItem ->
            val seedItems = if (filtered.isNotEmpty()) filtered else state.items
            if (targetItem != null) {
                screenModel.markNewItemSeen(targetItem.id)
                screenModel.recordOpenedVideo(targetItem.id)
            }
            if (seedItems.isNotEmpty()) {
                ReelsAlbumFeedSeedStore.pending = ReelsAlbumFeedSeed(
                    albumId = albumId,
                    items = seedItems,
                    targetVideoId = targetItem?.id,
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
                    initialVideoId = targetItem?.id,
                    // Report fix: resume the saved watch position of the
                    // tapped clip inside the album feed.
                    resumeVideoId = targetItem?.id,
                ),
            )
        }

        Scaffold(
            containerColor = Color.Transparent,
            modifier = Modifier
                .fillMaxSize()
                .reelsAuroraBackdrop(auroraColors),
            snackbarHost = { SnackbarHost(snackbarHostState) },
        ) { paddingValues ->
            val bottomPadding = paddingValues.calculateBottomPadding()
            Box(modifier = Modifier.fillMaxSize()) {
                when {
                    state.items.isEmpty() && state.isLoading -> Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .statusBarsPadding()
                            .padding(top = 64.dp, bottom = bottomPadding),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(
                            color = if (auroraColors.isEInk) auroraColors.textPrimary else auroraColors.accent,
                        )
                    }
                    state.items.isEmpty() && state.unsupported -> EmptyScreen(
                        stringRes = MR.strings.reels_album_unavailable,
                        modifier = Modifier
                            .fillMaxSize()
                            .statusBarsPadding()
                            .padding(top = 64.dp, bottom = bottomPadding),
                    )
                    state.items.isEmpty() && state.error != null -> ReelsErrorState(
                        message = state.error.orEmpty(),
                        onRetry = screenModel::loadMore,
                        modifier = Modifier
                            .statusBarsPadding()
                            .padding(top = 64.dp, bottom = bottomPadding),
                    )
                    state.items.isEmpty() -> PullRefresh(
                        refreshing = state.isRefreshing,
                        enabled = !state.unsupported,
                        onRefresh = screenModel::refresh,
                        indicatorPadding = WindowInsets.statusBars.asPaddingValues(),
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(bottom = bottomPadding),
                    ) {
                        EmptyScreen(
                            stringRes = MR.strings.reels_feed_empty,
                            modifier = Modifier
                                .fillMaxSize()
                                .statusBarsPadding()
                                .padding(top = 64.dp),
                        )
                    }
                    else -> PullRefresh(
                        refreshing = state.isRefreshing,
                        enabled = !state.unsupported,
                        onRefresh = screenModel::refresh,
                        indicatorPadding = WindowInsets.statusBars.asPaddingValues(),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        val isContactSheet = state.gridColumns == 3
                        val gridSpacing = if (isContactSheet) 2.dp else 8.dp
                        Box(modifier = Modifier.fillMaxSize()) {
                            ReelsAlbumFastScroller(
                                gridState = gridState,
                                totalItems = filtered.size,
                                columns = state.gridColumns,
                                watchedIndices = watchedIndices,
                                lastVisitedIndex = lastVisitedIndex,
                                modifier = Modifier.fillMaxSize(),
                            ) {
                                LazyVerticalGrid(
                                    columns = GridCells.Fixed(state.gridColumns),
                                    state = gridState,
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(bottom = 20.dp + bottomPadding),
                                    horizontalArrangement = Arrangement.spacedBy(gridSpacing),
                                    verticalArrangement = Arrangement.spacedBy(gridSpacing),
                                ) {
                                    item(
                                        key = "album_hero",
                                        span = { GridItemSpan(maxLineSpan) },
                                    ) {
                                        val continueTarget = lastVisitedIndex?.let { filtered.getOrNull(it) }
                                        val ctaLabel = if (lastVisitedIndex != null && continueTarget != null) {
                                            stringResource(MR.strings.reels_album_continue_from, lastVisitedIndex + 1)
                                        } else {
                                            stringResource(MR.strings.reels_album_play_as_feed)
                                        }
                                        AlbumHeroHeader(
                                            albumName = albumName,
                                            sourceName = sourceName,
                                            heroPosterUrl = heroPosterUrl,
                                            loadedCount = state.items.size,
                                            filteredCount = filtered.size,
                                            watchedCount = watchedIndices.size,
                                            ctaLabel = ctaLabel,
                                            canLoadMore = state.canLoadMore,
                                            isBatchLoading = state.isBatchLoading,
                                            jumpToLastIndex = lastVisitedIndex?.takeUnless { isLastVisitedVisible },
                                            gridState = gridState,
                                            onPrimaryPlayClick = {
                                                appHaptics.tap()
                                                openAlbumFeed(continueTarget)
                                            },
                                            onJumpToLast = { targetIdx ->
                                                scope.launch {
                                                    gridState.animateScrollToItem(targetIdx + ALBUM_GRID_HEADER_COUNT)
                                                }
                                            },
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

                                    itemsIndexed(
                                        items = filtered,
                                        key = { _, item -> item.id },
                                    ) { index, item ->
                                        val progress = state.progress[item.id] ?: 0f
                                        val watched = item.id in state.watched || progress >= 0.9f
                                        val durationSec = item.durationSec?.takeIf { it.isFinite() && it > 0f }
                                            ?: state.watchDurations[item.id]
                                        val isNew = item.id in state.newlyLoadedIds
                                        val isPhoto = remember(item.id, item.videoUrl) {
                                            screenModel.isStillItem(item)
                                        }
                                        AlbumItemCard(
                                            item = item,
                                            index = index,
                                            progress = progress,
                                            watched = watched,
                                            durationSec = durationSec,
                                            isNew = isNew,
                                            isPhoto = isPhoto,
                                            isContactSheet = isContactSheet,
                                            showTitleBelow = state.gridColumns == 2,
                                            onClick = { openAlbumFeed(item) },
                                            onLongClick = { menuItem = item },
                                        )
                                    }
                                    if (state.isLoading && !state.isBatchLoading) {
                                        item(span = { GridItemSpan(maxLineSpan) }) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(16.dp),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                CircularProgressIndicator(
                                                    color = if (auroraColors.isEInk) {
                                                        auroraColors.textPrimary
                                                    } else {
                                                        auroraColors.accent
                                                    },
                                                )
                                            }
                                        }
                                    }
                                    if (hasLocalConstraint && filtered.isEmpty() && !state.isLoading) {
                                        item(span = { GridItemSpan(maxLineSpan) }) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(20.dp),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Text(
                                                    text = stringResource(MR.strings.reels_album_search_empty),
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = auroraColors.textSecondary,
                                                )
                                            }
                                        }
                                    }
                                    if (state.canLoadMore && !state.isLoading && !state.isBatchLoading &&
                                        (hasLocalConstraint || isSorted)
                                    ) {
                                        item(span = { GridItemSpan(maxLineSpan) }) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(vertical = 10.dp),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                ReelsAuroraChip(
                                                    label = stringResource(
                                                        MR.strings.reels_album_load_more_batch,
                                                        ALBUM_BATCH_LOAD_TARGET,
                                                    ),
                                                    selected = false,
                                                    onClick = {
                                                        if (hasLocalConstraint) {
                                                            targetFilteredCount =
                                                                filtered.size + ALBUM_FILTER_MIN_VISIBLE_ITEMS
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
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            ContinueFromLastPill(
                                visible = showContinuePill,
                                targetIndex = displayPillIndex,
                                isTargetBelow = isPillTargetBelow,
                                onClick = {
                                    val target = lastVisitedIndex ?: return@ContinueFromLastPill
                                    appHaptics.tap()
                                    scope.launch {
                                        gridState.animateScrollToItem(target + ALBUM_GRID_HEADER_COUNT)
                                    }
                                },
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .navigationBarsPadding()
                                    .padding(bottom = 16.dp),
                            )
                        }
                    }
                }

                AlbumStickyTopBar(
                    title = albumName,
                    isHeroPresent = hasHeroContent,
                    isScrolledPastHero = isScrolledPastHero,
                    isAlbumSaved = state.isAlbumSaved,
                    gridColumns = state.gridColumns,
                    hasActiveFilter = state.localFilter.isActive,
                    activeFilterCount = state.localFilter.activeCount,
                    showSearch = showSearch,
                    query = query,
                    localFilter = state.localFilter,
                    onNavigateUp = navigator::pop,
                    onToggleSaved = { screenModel.toggleAlbumSaved() },
                    onCycleGridColumns = screenModel::cycleGridColumns,
                    onOpenFilterSheet = { showFilterSheet = true },
                    onToggleSearch = { showSearch = !showSearch },
                    onQueryChange = { query = it },
                    onClearMedia = {
                        screenModel.setLocalFilter(state.localFilter.copy(mediaType = ReelsMediaTypeFilter.All))
                    },
                    onClearDuration = {
                        screenModel.setLocalFilter(state.localFilter.copy(duration = ReelsDurationFilter.All))
                    },
                    onClearSort = {
                        screenModel.setLocalFilter(state.localFilter.copy(sort = ReelsVideoSort.Default))
                    },
                    onClearWatch = {
                        screenModel.setLocalFilter(state.localFilter.copy(watchFilter = ReelsWatchFilter.All))
                    },
                    modifier = Modifier.align(Alignment.TopCenter),
                )
            }
        }

        menuItem?.let { item ->
            val watched = item.id in state.watched
            AuroraFrostDialog(
                onDismiss = { menuItem = null },
                title = item.title.orEmpty().ifBlank { albumName },
                footer = {
                    AuroraFrostCancel(
                        label = stringResource(MR.strings.action_cancel),
                        onClick = { menuItem = null },
                    )
                    AuroraFrostConfirm(
                        label = stringResource(
                            if (watched) {
                                MR.strings.reels_album_unmark_watched
                            } else {
                                MR.strings.reels_album_mark_watched
                            },
                        ),
                        onClick = {
                            if (watched) {
                                screenModel.unmarkWatched(item.id)
                            } else {
                                screenModel.markWatched(item.id)
                            }
                            menuItem = null
                        },
                    )
                },
            ) {
                Text(
                    text = stringResource(
                        if (watched) {
                            MR.strings.reels_album_unmark_watched
                        } else {
                            MR.strings.reels_album_mark_watched
                        },
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = auroraColors.textSecondary,
                )
            }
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
    private fun AlbumStickyTopBar(
        title: String,
        isHeroPresent: Boolean,
        isScrolledPastHero: Boolean,
        isAlbumSaved: Boolean,
        gridColumns: Int,
        hasActiveFilter: Boolean,
        activeFilterCount: Int,
        showSearch: Boolean,
        query: String,
        localFilter: ReelsLocalFilterState,
        onNavigateUp: () -> Unit,
        onToggleSaved: () -> Unit,
        onCycleGridColumns: () -> Unit,
        onOpenFilterSheet: () -> Unit,
        onToggleSearch: () -> Unit,
        onQueryChange: (String) -> Unit,
        onClearMedia: () -> Unit,
        onClearDuration: () -> Unit,
        onClearSort: () -> Unit,
        onClearWatch: () -> Unit,
        modifier: Modifier = Modifier,
    ) {
        val auroraColors = AuroraTheme.colors
        val isEInk = auroraColors.isEInk
        val isAmoled = auroraColors.isDark && auroraColors.isAmoled
        val showBarBackdrop = !isHeroPresent || isScrolledPastHero || showSearch || hasActiveFilter
        val showBarTitle = !isHeroPresent || isScrolledPastHero

        val barProgress by animateFloatAsState(
            targetValue = if (showBarBackdrop) 1f else 0f,
            animationSpec = if (isEInk) snap() else tween(durationMillis = 180),
            label = "album_sticky_topbar_progress",
        )

        val backdropColor = when {
            isEInk -> if (showBarBackdrop) auroraColors.surface else Color.Transparent
            isAmoled -> auroraColors.background.copy(alpha = 0.94f * barProgress)
            auroraColors.isDark -> auroraColors.surface.copy(alpha = 0.88f * barProgress)
            else -> auroraColors.surface.copy(alpha = 0.92f * barProgress)
        }
        val usePosterModeLenses = isHeroPresent && !showBarBackdrop

        Column(
            modifier = modifier
                .fillMaxWidth()
                .background(backdropColor),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AlbumHeaderIconButton(
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = null,
                    scrollProgress = barProgress,
                    isPosterMode = usePosterModeLenses,
                    onClick = onNavigateUp,
                )

                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    androidx.compose.animation.AnimatedVisibility(
                        visible = showBarTitle,
                        enter = if (isEInk) EnterTransition.None else fadeIn(tween(180)),
                        exit = if (isEInk) ExitTransition.None else fadeOut(tween(140)),
                    ) {
                        Text(
                            text = title,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = auroraColors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AlbumHeaderIconButton(
                        icon = if (isAlbumSaved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                        contentDescription = stringResource(MR.strings.reels_albums),
                        active = isAlbumSaved,
                        scrollProgress = barProgress,
                        isPosterMode = usePosterModeLenses,
                        onClick = onToggleSaved,
                    )
                    AlbumHeaderIconButton(
                        icon = Icons.Outlined.GridView,
                        contentDescription = stringResource(MR.strings.reels_album_grid_columns, gridColumns),
                        badgeCount = gridColumns,
                        scrollProgress = barProgress,
                        isPosterMode = usePosterModeLenses,
                        onClick = onCycleGridColumns,
                    )
                    AlbumHeaderIconButton(
                        icon = Icons.Outlined.FilterList,
                        contentDescription = stringResource(MR.strings.reels_filter_title),
                        active = hasActiveFilter,
                        badgeCount = activeFilterCount,
                        scrollProgress = barProgress,
                        isPosterMode = usePosterModeLenses,
                        onClick = onOpenFilterSheet,
                    )
                    AlbumHeaderIconButton(
                        icon = Icons.Outlined.Search,
                        contentDescription = stringResource(MR.strings.reels_album_search),
                        active = showSearch || query.isNotBlank(),
                        scrollProgress = barProgress,
                        isPosterMode = usePosterModeLenses,
                        onClick = onToggleSearch,
                    )
                }
            }

            if (showSearch) {
                ReelsAuroraSearchField(
                    query = query,
                    onQueryChange = onQueryChange,
                    placeholder = stringResource(MR.strings.reels_album_search),
                    clearContentDescription = stringResource(MR.strings.action_clear),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                )
            }

            if (hasActiveFilter) {
                ActiveFilterSummaryRow(
                    filter = localFilter,
                    onClearMedia = onClearMedia,
                    onClearDuration = onClearDuration,
                    onClearSort = onClearSort,
                    onClearWatch = onClearWatch,
                )
            }

            if (showBarBackdrop) {
                when {
                    isEInk -> Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.5.dp)
                            .background(auroraColors.textPrimary),
                    )
                    isAmoled -> Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(auroraColors.textPrimary.copy(alpha = 0.12f)),
                    )
                    else -> ReelsAuroraGlowDivider(
                        modifier = Modifier.graphicsLayer { alpha = barProgress },
                    )
                }
            }
        }
    }

    @Composable
    private fun AlbumHeaderIconButton(
        icon: ImageVector,
        contentDescription: String?,
        scrollProgress: Float,
        isPosterMode: Boolean,
        onClick: () -> Unit,
        active: Boolean = false,
        badgeCount: Int = 0,
    ) {
        val auroraColors = AuroraTheme.colors
        val appHaptics = LocalAppHaptics.current
        val interactionSource = remember { MutableInteractionSource() }
        val tint = resolveAuroraHeaderIconTint(colors = auroraColors, isActive = active)

        Box {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .albumTactileSpringPress(interactionSource, auroraColors.isEInk)
                    .auroraHeaderIconSurface(
                        colors = auroraColors,
                        hazeState = LocalHomeHazeState.current,
                        scrollProgress = scrollProgress,
                        isPosterMode = isPosterMode,
                        isActive = active,
                    )
                    .then(
                        if (auroraColors.isEInk) {
                            Modifier.border(1.5.dp, auroraColors.textPrimary, CircleShape)
                        } else {
                            Modifier
                        },
                    )
                    .clickable(
                        interactionSource = interactionSource,
                        indication = if (auroraColors.isEInk) null else LocalIndication.current,
                        onClick = {
                            appHaptics.tap()
                            onClick()
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                    tint = tint,
                    modifier = Modifier.size(18.dp),
                )
            }
            if (badgeCount > 0) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 3.dp, y = (-3).dp)
                        .size(17.dp)
                        .clip(CircleShape)
                        .background(
                            if (auroraColors.isEInk) auroraColors.textPrimary else auroraColors.accent,
                            CircleShape,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (badgeCount > 9) "9+" else badgeCount.toString(),
                        fontSize = 9.5.sp,
                        lineHeight = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (auroraColors.isEInk) auroraColors.background else auroraColors.textOnAccent,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                        maxLines = 1,
                    )
                }
            }
        }
    }

    @Composable
    private fun AlbumHeroHeader(
        albumName: String,
        sourceName: String?,
        heroPosterUrl: String,
        loadedCount: Int,
        filteredCount: Int,
        watchedCount: Int,
        ctaLabel: String,
        canLoadMore: Boolean,
        isBatchLoading: Boolean,
        jumpToLastIndex: Int?,
        gridState: LazyGridState,
        onPrimaryPlayClick: () -> Unit,
        onJumpToLast: (Int) -> Unit,
        onLoadBatch: () -> Unit,
        onCancelBatch: () -> Unit,
    ) {
        val auroraColors = AuroraTheme.colors
        val context = LocalContext.current
        val density = LocalDensity.current
        val isEInk = auroraColors.isEInk
        val isAmoled = auroraColors.isDark && auroraColors.isAmoled
        val maxParallaxPx = with(density) { ALBUM_HERO_MAX_PARALLAX_DP.toPx() }
        val blurTransformation = remember { ReelsBlurTransformation(radius = 14, maxDimension = 64) }
        val ctaInteractionSource = remember { MutableInteractionSource() }
        val ctaShape = RoundedCornerShape(14.dp)

        val countLabel = if (filteredCount != loadedCount) {
            "$filteredCount / ${stringResource(MR.strings.reels_albums_items_count, loadedCount)}"
        } else {
            stringResource(MR.strings.reels_albums_items_count, loadedCount)
        }
        val metaParts = remember(sourceName, countLabel, watchedCount) {
            buildList {
                if (!sourceName.isNullOrBlank()) add(sourceName)
                add(countLabel)
                if (watchedCount > 0) add("$watchedCount ✓")
            }.joinToString("  •  ")
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clipToBounds()
                .then(
                    if (isEInk) {
                        Modifier.background(auroraColors.surface)
                    } else {
                        Modifier
                    },
                ),
        ) {
            if (!isEInk) {
                if (heroPosterUrl.isNotBlank()) {
                    val washAlpha = when {
                        isAmoled -> 0.16f
                        auroraColors.isDark -> 0.34f
                        else -> 0.24f
                    }
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(heroPosterUrl)
                            .size(
                                ReelsBlurTransformation.DEFAULT_MAX_DIMENSION,
                                ReelsBlurTransformation.DEFAULT_MAX_DIMENSION,
                            )
                            .transformations(blurTransformation)
                            .crossfade(true)
                            .build(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .matchParentSize()
                            .graphicsLayer {
                                val rawScroll = if (gridState.firstVisibleItemIndex == 0) {
                                    gridState.firstVisibleItemScrollOffset.toFloat()
                                } else {
                                    maxParallaxPx
                                }
                                val clampedScroll = rawScroll.coerceIn(0f, maxParallaxPx)
                                translationY = clampedScroll * 0.35f
                            }
                            .alpha(washAlpha),
                    )
                }

                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.verticalGradient(
                                0f to auroraColors.background.copy(alpha = if (isAmoled) 0.28f else 0.16f),
                                0.55f to auroraColors.background.copy(alpha = if (isAmoled) 0.78f else 0.58f),
                                1f to auroraColors.background,
                            ),
                        ),
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(top = 60.dp, start = 16.dp, end = 16.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = metaParts,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum",
                    ),
                    color = auroraColors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                Text(
                    text = albumName,
                    fontSize = 24.sp,
                    lineHeight = 29.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = auroraColors.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .albumTactileSpringPress(ctaInteractionSource, isEInk)
                        .clip(ctaShape)
                        .background(auroraColors.accent, ctaShape)
                        .then(
                            when {
                                isEInk -> Modifier.border(1.5.dp, auroraColors.textPrimary, ctaShape)
                                isAmoled -> Modifier.border(
                                    1.dp,
                                    auroraColors.textOnAccent.copy(alpha = 0.18f),
                                    ctaShape,
                                )
                                else -> Modifier
                            },
                        )
                        .clickable(
                            interactionSource = ctaInteractionSource,
                            indication = if (isEInk) null else LocalIndication.current,
                            onClick = onPrimaryPlayClick,
                        )
                        .padding(horizontal = 16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PlayArrow,
                            contentDescription = null,
                            tint = auroraColors.textOnAccent,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = ctaLabel,
                            color = auroraColors.textOnAccent,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum",
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                AlbumBatchControlBar(
                    loadedCount = loadedCount,
                    filteredCount = filteredCount,
                    canLoadMore = canLoadMore,
                    isBatchLoading = isBatchLoading,
                    jumpToLastIndex = jumpToLastIndex,
                    onJumpToLast = onJumpToLast,
                    onLoadBatch = onLoadBatch,
                    onCancelBatch = onCancelBatch,
                    horizontalPadding = 0.dp,
                )
            }

            if (isEInk) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(1.5.dp)
                        .background(auroraColors.textPrimary),
                )
            } else if (isAmoled) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(auroraColors.textPrimary.copy(alpha = 0.10f)),
                )
            }
        }
    }

    @Composable
    private fun AlbumBatchControlBar(
        loadedCount: Int,
        filteredCount: Int,
        canLoadMore: Boolean,
        isBatchLoading: Boolean,
        jumpToLastIndex: Int? = null,
        onJumpToLast: (Int) -> Unit = {},
        onLoadBatch: () -> Unit,
        onCancelBatch: () -> Unit,
        horizontalPadding: androidx.compose.ui.unit.Dp = 12.dp,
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
                .padding(horizontal = horizontalPadding, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = countText,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFeatureSettings = "tnum",
                ),
                color = auroraColors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (jumpToLastIndex != null) {
                ReelsAuroraChip(
                    label = stringResource(MR.strings.reels_album_jump_last, jumpToLastIndex + 1),
                    icon = Icons.Outlined.History,
                    selected = false,
                    onClick = { onJumpToLast(jumpToLastIndex) },
                )
            }
            if (isBatchLoading) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(14.dp),
                        strokeWidth = 2.dp,
                        color = if (auroraColors.isEInk) auroraColors.textPrimary else auroraColors.accent,
                    )
                    ReelsAuroraChip(
                        label = stringResource(MR.strings.reels_album_stop_loading),
                        selected = false,
                        onClick = onCancelBatch,
                    )
                }
            } else if (canLoadMore) {
                ReelsAuroraChip(
                    label = stringResource(MR.strings.reels_album_load_batch, ALBUM_BATCH_LOAD_TARGET),
                    selected = true,
                    onClick = onLoadBatch,
                )
            }
        }
    }

    @Composable
    private fun ActiveFilterSummaryRow(
        filter: ReelsLocalFilterState,
        onClearMedia: () -> Unit,
        onClearDuration: () -> Unit,
        onClearSort: () -> Unit,
        onClearWatch: () -> Unit,
    ) {
        val mediaLabel = when (filter.mediaType) {
            ReelsMediaTypeFilter.All -> null
            ReelsMediaTypeFilter.VideoOnly -> stringResource(MR.strings.reels_filter_media_video_only)
            ReelsMediaTypeFilter.PhotoOnly -> stringResource(MR.strings.reels_filter_media_photo_only)
        }
        val durationLabel = when (filter.duration) {
            ReelsDurationFilter.All -> null
            ReelsDurationFilter.Short -> stringResource(MR.strings.reels_filter_duration_short)
            ReelsDurationFilter.AtLeast30s -> stringResource(MR.strings.reels_filter_duration_gte_30s)
            ReelsDurationFilter.AtLeast1m -> stringResource(MR.strings.reels_filter_duration_gte_1m)
            ReelsDurationFilter.AtLeast3m -> stringResource(MR.strings.reels_filter_duration_gte_3m)
            ReelsDurationFilter.AtLeast5m -> stringResource(MR.strings.reels_filter_duration_gte_5m)
            ReelsDurationFilter.AtLeast10m -> stringResource(MR.strings.reels_filter_duration_gte_10m)
        }
        val sortLabel = when (filter.sort) {
            ReelsVideoSort.Default -> null
            ReelsVideoSort.Newest -> stringResource(MR.strings.reels_filter_sort_newest)
            ReelsVideoSort.Longest -> stringResource(MR.strings.reels_filter_sort_longest)
            ReelsVideoSort.Shortest -> stringResource(MR.strings.reels_filter_sort_shortest)
            ReelsVideoSort.Popular -> stringResource(MR.strings.reels_filter_sort_popular)
        }
        val watchLabel = when (filter.watchFilter) {
            ReelsWatchFilter.All -> null
            ReelsWatchFilter.Unwatched -> stringResource(MR.strings.reels_filter_watch_unwatched)
            ReelsWatchFilter.Watched -> stringResource(MR.strings.reels_filter_watch_watched)
        }
        if (mediaLabel == null && durationLabel == null && sortLabel == null && watchLabel == null) return
        LazyRow(
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            if (mediaLabel != null) {
                item(key = "media") {
                    ReelsAuroraChip(label = "$mediaLabel ×", selected = true, onClick = onClearMedia)
                }
            }
            if (durationLabel != null) {
                item(key = "duration") {
                    ReelsAuroraChip(label = "$durationLabel ×", selected = true, onClick = onClearDuration)
                }
            }
            if (sortLabel != null) {
                item(key = "sort") {
                    ReelsAuroraChip(label = "$sortLabel ×", selected = true, onClick = onClearSort)
                }
            }
            if (watchLabel != null) {
                item(key = "watch") {
                    ReelsAuroraChip(label = "$watchLabel ×", selected = true, onClick = onClearWatch)
                }
            }
        }
    }

    @OptIn(ExperimentalFoundationApi::class)
    @Composable
    private fun AlbumItemCard(
        item: ShortVideoItem,
        index: Int,
        progress: Float,
        watched: Boolean,
        durationSec: Float?,
        isNew: Boolean,
        isPhoto: Boolean,
        isContactSheet: Boolean,
        showTitleBelow: Boolean,
        onClick: () -> Unit,
        onLongClick: () -> Unit,
    ) {
        val auroraColors = AuroraTheme.colors
        val isEInk = auroraColors.isEInk
        val isAmoled = auroraColors.isDark && auroraColors.isAmoled
        val durationLabel = remember(durationSec) { formatReelsDuration(durationSec) }
        val cardShape = if (isContactSheet) RoundedCornerShape(4.dp) else RoundedCornerShape(12.dp)
        val badgeShape = if (isContactSheet) RoundedCornerShape(4.dp) else RoundedCornerShape(6.dp)
        val newAccent = if (isEInk) auroraColors.textPrimary else auroraColors.accent
        val interactionSource = remember { MutableInteractionSource() }

        val badgeBg = if (isEInk) {
            auroraColors.surface
        } else {
            Color.Black.copy(alpha = 0.68f)
        }
        val badgeText = if (isEInk) {
            auroraColors.textPrimary
        } else {
            Color.White
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .albumTactileSpringPress(interactionSource, isEInk)
                .combinedClickable(
                    interactionSource = interactionSource,
                    indication = if (isEInk) null else LocalIndication.current,
                    onClick = onClick,
                    onLongClick = onLongClick,
                ),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(3f / 4f)
                    .clip(cardShape)
                    .background(if (isAmoled) auroraColors.background else auroraColors.cardBackground)
                    .then(
                        when {
                            isEInk -> Modifier.border(1.5.dp, auroraColors.textPrimary, cardShape)
                            isAmoled -> Modifier.border(1.dp, auroraColors.textPrimary.copy(alpha = 0.10f), cardShape)
                            else -> Modifier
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
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(4.dp)
                            .clip(badgeShape)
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
                } else if (isPhoto) {
                    val photoBg = if (isEInk) {
                        auroraColors.surface
                    } else {
                        auroraColors.gradientPurple.copy(alpha = 0.88f)
                    }
                    val photoText = if (isEInk) {
                        auroraColors.textPrimary
                    } else {
                        auroraColors.textOnAccent
                    }
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(4.dp)
                            .clip(badgeShape)
                            .background(photoBg)
                            .then(
                                if (isEInk) {
                                    Modifier.border(1.dp, auroraColors.textPrimary, badgeShape)
                                } else {
                                    Modifier
                                },
                            )
                            .padding(horizontal = 5.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = stringResource(MR.strings.reels_media_badge_photo),
                            color = photoText,
                            fontSize = 9.sp,
                            lineHeight = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
                if (watched) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(4.dp)
                            .size(19.dp)
                            .clip(CircleShape)
                            .background(if (isEInk) auroraColors.textPrimary else auroraColors.accent),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Done,
                            contentDescription = stringResource(MR.strings.reels_album_mark_watched),
                            tint = if (isEInk) auroraColors.background else auroraColors.textOnAccent,
                            modifier = Modifier.size(12.dp),
                        )
                    }
                }
                // Tabular index badge at bottom-start above the watch-progress hairline.
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 4.dp, bottom = 5.dp)
                        .clip(badgeShape)
                        .background(badgeBg)
                        .then(
                            if (isEInk) {
                                Modifier.border(1.dp, auroraColors.divider, badgeShape)
                            } else {
                                Modifier
                            },
                        )
                        .padding(horizontal = 4.dp, vertical = 1.5.dp),
                ) {
                    Text(
                        text = "#${index + 1}",
                        color = badgeText,
                        style = TextStyle(
                            fontSize = 9.5.sp,
                            lineHeight = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = "tnum",
                        ),
                        maxLines = 1,
                        softWrap = false,
                    )
                }
                if (durationLabel != null && !isPhoto) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 4.dp, bottom = 5.dp)
                            .clip(badgeShape)
                            .background(badgeBg)
                            .then(
                                if (isEInk) {
                                    Modifier.border(1.dp, auroraColors.divider, badgeShape)
                                } else {
                                    Modifier
                                },
                            )
                            .padding(horizontal = 5.dp, vertical = 1.5.dp),
                    ) {
                        Text(
                            text = durationLabel,
                            color = badgeText,
                            style = TextStyle(
                                fontSize = 9.5.sp,
                                lineHeight = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum",
                            ),
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .height(2.5.dp)
                        .background(
                            if (isEInk) auroraColors.divider else Color.Black.copy(alpha = 0.35f),
                        ),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progress)
                            .fillMaxHeight()
                            .background(
                                if (isEInk) auroraColors.textPrimary else auroraColors.progressCyan,
                            ),
                    )
                }
            }
            if (showTitleBelow && !item.title.isNullOrBlank()) {
                Text(
                    text = item.title.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = auroraColors.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 5.dp, start = 4.dp, end = 4.dp, bottom = 2.dp),
                )
            }
        }
    }

    @Composable
    private fun ContinueFromLastPill(
        visible: Boolean,
        targetIndex: Int,
        isTargetBelow: Boolean,
        onClick: () -> Unit,
        modifier: Modifier = Modifier,
    ) {
        val auroraColors = AuroraTheme.colors
        val label = stringResource(MR.strings.reels_album_continue_from, targetIndex + 1)
        val pillShape = RoundedCornerShape(999.dp)
        val interactionSource = remember { MutableInteractionSource() }

        AnimatedVisibility(
            visible = visible,
            enter = if (auroraColors.isEInk) {
                EnterTransition.None
            } else {
                fadeIn(tween(180)) + slideInVertically(tween(200)) { it / 2 }
            },
            exit = if (auroraColors.isEInk) {
                ExitTransition.None
            } else {
                fadeOut(tween(150)) + slideOutVertically(tween(160)) { it / 2 }
            },
            modifier = modifier,
        ) {
            val containerColor = if (auroraColors.isEInk) {
                auroraColors.surface
            } else {
                auroraColors.accent
            }
            val contentColor = if (auroraColors.isEInk) {
                auroraColors.textPrimary
            } else {
                auroraColors.textOnAccent
            }
            val borderColor = if (auroraColors.isEInk) {
                auroraColors.textPrimary
            } else {
                auroraColors.textOnAccent.copy(alpha = 0.22f)
            }
            val borderWidth = if (auroraColors.isEInk) 1.5.dp else 1.dp

            Box(
                modifier = Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .albumTactileSpringPress(interactionSource, auroraColors.isEInk)
                    .semantics {
                        role = Role.Button
                        contentDescription = label
                    }
                    .clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = onClick,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Row(
                    modifier = Modifier
                        .then(
                            if (auroraColors.isEInk) {
                                Modifier
                            } else {
                                Modifier.shadow(
                                    elevation = 8.dp,
                                    shape = pillShape,
                                    ambientColor = auroraColors.accent.copy(alpha = 0.35f),
                                    spotColor = auroraColors.accent.copy(alpha = 0.35f),
                                )
                            },
                        )
                        .clip(pillShape)
                        .background(containerColor, pillShape)
                        .border(borderWidth, borderColor, pillShape)
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = if (isTargetBelow) {
                            Icons.Rounded.ArrowDownward
                        } else {
                            Icons.Rounded.History
                        },
                        contentDescription = null,
                        tint = contentColor,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = label,
                        color = contentColor,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum",
                        ),
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
    }
}

@Composable
private fun Modifier.albumTactileSpringPress(
    interactionSource: MutableInteractionSource,
    isEInk: Boolean,
): Modifier {
    if (isEInk) return this
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) ALBUM_TACTILE_PRESS_SCALE else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "album_tactile_spring_press",
    )
    return this.graphicsLayer {
        scaleX = scale
        scaleY = scale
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

private const val ALBUM_GRID_HEADER_COUNT = 1
private val ALBUM_HERO_MAX_PARALLAX_DP = 140.dp
private const val ALBUM_TACTILE_PRESS_SCALE = 0.968f

// F03: pages auto-appended per local-search/filter constraint before the explicit "load more" action.
private const val ALBUM_SEARCH_AUTO_PAGES = 15
private const val ALBUM_FILTER_MIN_VISIBLE_ITEMS = 21
