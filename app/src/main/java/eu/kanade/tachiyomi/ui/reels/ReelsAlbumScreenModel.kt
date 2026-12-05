package eu.kanade.tachiyomi.ui.reels

import androidx.compose.runtime.Immutable
import cafe.adriel.voyager.core.model.StateScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.tachiyomi.animesource.AnimeCategoryFeedOrderSource
import eu.kanade.tachiyomi.animesource.AnimeCreatorFeedSource
import eu.kanade.tachiyomi.animesource.AnimeFeedBrowseSource
import eu.kanade.tachiyomi.animesource.AnimeFeedErrorClassifierSource
import eu.kanade.tachiyomi.animesource.AnimeFeedItemMetadataResolverSource
import eu.kanade.tachiyomi.animesource.model.AnimeFilterList
import eu.kanade.tachiyomi.animesource.model.FeedError
import eu.kanade.tachiyomi.animesource.model.FeedItemMetadataPatch
import eu.kanade.tachiyomi.animesource.model.FeedPage
import eu.kanade.tachiyomi.animesource.model.ShortVideoItem
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.reels.anime.model.ReelsAlbum
import tachiyomi.domain.reels.anime.repository.ReelsAlbumRepository
import tachiyomi.domain.reels.anime.repository.ReelsWatchRepository
import tachiyomi.domain.source.anime.service.AnimeSourceManager
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.util.Date
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

/**
 * One saved album's content (device feature, sign-off prototype): paged items of the source's
 * category feed rendered as a preview grid; progress bars and watched badges come from the
 * watch history (positionMs/durationSec) plus the manual watched marks; the search field is a
 * client-side filter over the loaded pages (the site offers no server-side album search).
 * Tapping an item opens the regular reels feed in niche mode at that clip.
 */
class ReelsAlbumScreenModel(
    val sourceId: Long,
    val albumId: String,
    private val albumName: String = "",
    private val albumRepository: ReelsAlbumRepository = Injekt.get(),
    private val watchRepository: ReelsWatchRepository = Injekt.get(),
    private val sourceManager: AnimeSourceManager = Injekt.get(),
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val sourcePreferences: SourcePreferences? = runCatching { Injekt.get<SourcePreferences>() }.getOrNull(),
    private val sessionCache: ReelsAlbumSessionCache = ReelsAlbumSessionCache(),
    private val metadataNowMs: () -> Long = System::currentTimeMillis,
) : StateScreenModel<ReelsAlbumScreenModel.State>(
    ReelsAlbumScreenModel.State(
        localFilter = sourcePreferences?.reelsNicheLocalFilter(sourceId, albumId)?.get()
            ?.let(ReelsLocalFilterState::deserializePersistent)
            ?: ReelsLocalFilterState(),
        gridColumns = sourcePreferences?.reelsAlbumGridColumns()?.get()?.coerceIn(2, 4) ?: 3,
        lastOpenedVideoId = parseLastOpenedVideo(
            sourcePreferences?.reelsAlbumLastOpenedVideo(sourceId, albumId)?.get(),
        )?.second,
        lastOpenedAtMs = parseLastOpenedVideo(
            sourcePreferences?.reelsAlbumLastOpenedVideo(sourceId, albumId)?.get(),
        )?.first ?: 0L,
    ),
) {

    @Immutable
    data class RefreshResult(
        val eventId: Long,
        val addedCount: Int,
    )

    @Immutable
    data class BatchLoadResult(
        val eventId: Long,
        val addedCount: Int,
        val scrollToNew: Boolean,
    )

    @Immutable
    data class State(
        val items: ImmutableList<ShortVideoItem> = persistentListOf(),
        val isLoading: Boolean = false,
        val isBatchLoading: Boolean = false,
        val isRefreshing: Boolean = false,
        val canLoadMore: Boolean = true,
        // First-load failure: nothing is rendered yet, retry reloads the SAME page/cursor.
        val error: String? = null,
        // Append failure: the loaded grid stays usable and the error is transient.
        val pageError: String? = null,
        // Pull-to-refresh failure: keeps existing items & pagination intact.
        val refreshError: String? = null,
        val refreshResult: RefreshResult? = null,
        val batchLoadResult: BatchLoadResult? = null,
        val newlyLoadedIds: Set<String> = emptySet(),
        val resetCount: Int = 0,
        // The source lost the browse capability (or was uninstalled): not an empty album.
        val unsupported: Boolean = false,
        val nextPage: Int = 1,
        val nextCursor: String? = null,
        val cursorMode: Boolean = false,
        val watched: Set<String> = emptySet(),
        val progress: Map<String, Float> = emptyMap(),
        val watchDurations: Map<String, Float> = emptyMap(),
        val watchTimestamps: Map<String, Long> = emptyMap(),
        val lastOpenedVideoId: String? = null,
        val lastOpenedAtMs: Long = 0L,
        val gridColumns: Int = 3,
        // Report fix: the AppBar save toggle observes the collection reactively.
        val isAlbumSaved: Boolean = false,
        val localFilter: ReelsLocalFilterState = ReelsLocalFilterState(),
        val isCategoryOrderCapable: Boolean = false,
        val sourceFilters: AnimeFilterList = AnimeFilterList(),
    )

    private val resetGeneration = AtomicInteger(0)
    private val loadGeneration = AtomicInteger(0)
    private val refreshEventCounter = AtomicLong(0L)
    private val batchEventCounter = AtomicLong(0L)
    private val enrichedItemIds = ConcurrentHashMap.newKeySet<String>()
    private val inFlightEnrichIds = ConcurrentHashMap.newKeySet<String>()
    private val enrichSemaphore = Semaphore(1)

    @Volatile
    private var metadataCooldownUntilMs: Long = 0L
    private var loadJob: Job? = null
    private var batchJob: Job? = null
    private var refreshJob: Job? = null
    private var enrichDebounceJob: Job? = null

    init {
        screenModelScope.launch {
            albumRepository.subscribeBySource(sourceId).collectLatest { albums ->
                mutableState.update { it.copy(isAlbumSaved = albums.any { a -> a.albumId == albumId }) }
            }
        }
        screenModelScope.launch {
            albumRepository.subscribeWatched(sourceId).collectLatest { watched ->
                mutableState.update { it.copy(watched = watched) }
            }
        }
        screenModelScope.launch {
            watchRepository.subscribeAll().collectLatest { entries ->
                val sameSource = entries.filter { it.sourceId == sourceId }
                val progress = sameSource
                    .mapNotNull { entry ->
                        val durationMs = (entry.durationSec ?: 0.0) * 1000.0
                        if (durationMs <= 0.0) {
                            null
                        } else {
                            entry.videoId to (entry.positionMs / durationMs).toFloat().coerceIn(0f, 1f)
                        }
                    }
                    .toMap()
                val watchDurations = sameSource
                    .mapNotNull { entry ->
                        val dur = entry.durationSec
                        if (dur != null && dur.isFinite() && dur > 0.0) {
                            entry.videoId to dur.toFloat()
                        } else {
                            null
                        }
                    }
                    .toMap()
                val watchTimestamps = sameSource.associate { entry ->
                    entry.videoId to entry.watchedAt.time
                }
                mutableState.update {
                    it.copy(
                        progress = progress,
                        watchDurations = watchDurations,
                        watchTimestamps = watchTimestamps,
                    )
                }
            }
        }
        val rawSource = sourceManager.get(sourceId)
        val hasSupportedSource = rawSource is AnimeFeedBrowseSource || rawSource is AnimeCreatorFeedSource
        val orderCapable = rawSource as? AnimeCategoryFeedOrderSource
        if (orderCapable != null) {
            screenModelScope.launch(ioDispatcher) {
                val filters = runCatching { orderCapable.categoryFilters() }.getOrDefault(AnimeFilterList())
                syncCategoryFiltersWithLocalFilter(filters, state.value.localFilter)
                val restored = if (hasSupportedSource) {
                    sessionCache.getIfFresh(cacheKey(filters))
                } else {
                    null
                }
                mutableState.update { current ->
                    val base = current.copy(
                        isCategoryOrderCapable = filters.isNotEmpty(),
                        sourceFilters = filters,
                    )
                    if (restored != null && restored.items.isNotEmpty()) {
                        enrichedItemIds.addAll(restored.enrichedItemIds)
                        base.copy(
                            items = restored.items,
                            nextPage = restored.nextPage,
                            nextCursor = restored.nextCursor,
                            cursorMode = restored.cursorMode,
                            canLoadMore = restored.canLoadMore,
                        )
                    } else {
                        base
                    }
                }
                if (restored == null || restored.items.isEmpty()) {
                    loadMore()
                }
            }
        } else {
            val restored = if (hasSupportedSource) {
                sessionCache.getIfFresh(cacheKey(AnimeFilterList()))
            } else {
                null
            }
            if (restored != null && restored.items.isNotEmpty()) {
                enrichedItemIds.addAll(restored.enrichedItemIds)
                mutableState.update { current ->
                    current.copy(
                        items = restored.items,
                        nextPage = restored.nextPage,
                        nextCursor = restored.nextCursor,
                        cursorMode = restored.cursorMode,
                        canLoadMore = restored.canLoadMore,
                    )
                }
            } else {
                loadMore()
            }
        }
    }

    private fun cacheKey(filters: AnimeFilterList): ReelsAlbumSessionCache.Key =
        ReelsAlbumSessionCache.Key(
            sourceId = sourceId,
            albumId = albumId,
            filterSignature = ReelsAlbumSessionCache.filterSignature(filters),
        )

    private fun persistCacheSnapshot(snapshot: State) {
        if (snapshot.items.isEmpty() || snapshot.unsupported) return
        sessionCache.put(
            key = cacheKey(snapshot.sourceFilters),
            items = snapshot.items,
            nextPage = snapshot.nextPage,
            nextCursor = snapshot.nextCursor,
            cursorMode = snapshot.cursorMode,
            canLoadMore = snapshot.canLoadMore,
            enrichedItemIds = enrichedItemIds,
        )
    }

    fun setLocalFilter(filter: ReelsLocalFilterState) {
        sourcePreferences?.reelsNicheLocalFilter(sourceId, albumId)?.set(filter.serializePersistent())
        val syncedChanged = syncCategoryFiltersWithLocalFilter(state.value.sourceFilters, filter)
        mutableState.update {
            it.copy(
                localFilter = filter,
                sourceFilters = AnimeFilterList(it.sourceFilters.list),
            )
        }
        if (syncedChanged) {
            reloadFromStart()
        }
    }

    fun resetLocalFilter() {
        val reset = ReelsLocalFilterState()
        sourcePreferences?.reelsNicheLocalFilter(sourceId, albumId)?.set(reset.serializePersistent())
        val syncedChanged = syncCategoryFiltersWithLocalFilter(state.value.sourceFilters, reset)
        mutableState.update {
            it.copy(
                localFilter = reset,
                sourceFilters = AnimeFilterList(it.sourceFilters.list),
            )
        }
        if (syncedChanged) {
            reloadFromStart()
        }
    }

    fun setSourceFilters(filters: AnimeFilterList) {
        mutableState.update { it.copy(sourceFilters = filters) }
    }

    fun applySourceFilters() {
        reloadFromStart()
    }

    fun resetSourceFilters() {
        val orderCapable = sourceManager.get(sourceId) as? AnimeCategoryFeedOrderSource ?: return
        screenModelScope.launch(ioDispatcher) {
            val fresh = runCatching { orderCapable.categoryFilters() }.getOrDefault(AnimeFilterList())
            mutableState.update { it.copy(sourceFilters = fresh) }
            reloadFromStart()
        }
    }

    private fun reloadFromStart() {
        sessionCache.invalidate(sourceId, albumId)
        resetGeneration.incrementAndGet()
        loadGeneration.incrementAndGet()
        loadJob?.cancel()
        batchJob?.cancel()
        refreshJob?.cancel()
        enrichDebounceJob?.cancel()
        enrichedItemIds.clear()
        inFlightEnrichIds.clear()
        mutableState.update {
            it.copy(
                items = persistentListOf(),
                isLoading = false,
                isBatchLoading = false,
                isRefreshing = false,
                canLoadMore = true,
                error = null,
                pageError = null,
                refreshError = null,
                refreshResult = null,
                batchLoadResult = null,
                newlyLoadedIds = emptySet(),
                resetCount = it.resetCount + 1,
                nextPage = 1,
                nextCursor = null,
                cursorMode = false,
            )
        }
        loadMore()
    }

    private suspend fun fetchAlbumPage(
        browse: AnimeFeedBrowseSource?,
        creatorSource: AnimeCreatorFeedSource?,
        page: Int,
        cursor: String?,
        sourceFilters: AnimeFilterList,
    ): FeedPage {
        val categoryPage = when (browse) {
            is AnimeCategoryFeedOrderSource -> browse.getCategoryFeed(
                albumId,
                page,
                cursor,
                sourceFilters,
            )
            null -> null
            else -> browse.getCategoryFeed(albumId, page, cursor)
        }
        return if (
            (categoryPage == null || (categoryPage.videos.isEmpty() && !categoryPage.hasNextPage)) &&
            creatorSource != null
        ) {
            val creatorHandle = albumId.removePrefix("channel:").trim()
            val creatorPage = try {
                creatorSource.getCreatorFeed(creatorHandle, page, cursor)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                null
            }
            creatorPage?.takeIf { it.videos.isNotEmpty() || it.hasNextPage }
                ?: categoryPage
                ?: FeedPage(emptyList(), hasNextPage = false)
        } else {
            categoryPage ?: FeedPage(emptyList(), hasNextPage = false)
        }
    }

    /** Appends the next category-feed page; sticky-cursor protocol per contract v17. */
    fun loadMore() {
        val snapshot = state.value
        if (snapshot.isLoading || snapshot.isBatchLoading || !snapshot.canLoadMore || snapshot.unsupported) return
        if (snapshot.items.isEmpty() && snapshot.isRefreshing) return
        val rawSource = sourceManager.get(sourceId)
        val browse = rawSource as? AnimeFeedBrowseSource
        val creatorSource = rawSource as? AnimeCreatorFeedSource
        if (browse == null && creatorSource == null) {
            mutableState.update {
                it.copy(isLoading = false, canLoadMore = false, error = null, pageError = null, unsupported = true)
            }
            return
        }
        val generation = loadGeneration.incrementAndGet()
        mutableState.update { it.copy(isLoading = true, error = null) }
        loadJob = screenModelScope.launch(ioDispatcher) {
            try {
                // Contract v17: the token is authoritative only once cursor mode is locked;
                // before that the source always receives a null cursor.
                val cursor = if (snapshot.cursorMode) snapshot.nextCursor else null
                val page = fetchAlbumPage(browse, creatorSource, snapshot.nextPage, cursor, snapshot.sourceFilters)
                if (loadGeneration.get() != generation) return@launch
                val updated = mutableState.updateAndGet { current ->
                    if (loadGeneration.get() != generation) return@updateAndGet current
                    val existingIds = current.items.mapTo(HashSet(current.items.size)) { it.id }
                    val fresh = page.videos.filter { existingIds.add(it.id) }
                    val step = ReelsPagination(
                        nextPage = current.nextPage,
                        nextCursor = current.nextCursor,
                        cursorMode = current.cursorMode,
                        canLoadMore = current.canLoadMore,
                    ).advance(page.hasNextPage, page.nextCursor)
                    if (step.cursorLost) {
                        logcat(LogPriority.WARN) {
                            "Album $albumId dropped its cursor mid-feed; stopping pagination (contract v17)."
                        }
                    }
                    current.copy(
                        items = (current.items + fresh).toImmutableList(),
                        isLoading = false,
                        error = null,
                        pageError = null,
                        canLoadMore = step.pagination.canLoadMore,
                        nextPage = step.pagination.nextPage,
                        nextCursor = step.pagination.nextCursor,
                        cursorMode = step.pagination.cursorMode,
                    )
                }
                if (loadGeneration.get() == generation) {
                    persistCacheSnapshot(updated)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                if (loadGeneration.get() != generation) return@launch
                logcat(LogPriority.ERROR, throwable = t) { "Failed to load album $albumId page ${snapshot.nextPage}" }
                mutableState.update { current ->
                    if (loadGeneration.get() != generation) return@update current
                    // Pagination inputs were not advanced, so a retry repeats this page/cursor.
                    if (current.items.isEmpty()) {
                        current.copy(isLoading = false, error = t.localizedMessage.orEmpty())
                    } else {
                        current.copy(isLoading = false, pageError = t.localizedMessage.orEmpty())
                    }
                }
            }
        }
    }

    /**
     * Incrementally loads up to [targetAdditionalItems] new videos across at most [maxPages] pages.
     * Used both for smooth initial preload after page 1 and for explicit `+100` batch loads.
     */
    fun loadMoreBatch(
        targetAdditionalItems: Int = ALBUM_BATCH_LOAD_TARGET,
        maxPages: Int = ALBUM_BATCH_MAX_PAGES,
        silentErrors: Boolean = false,
        highlightNew: Boolean = true,
        scrollToNew: Boolean = false,
    ) {
        if (targetAdditionalItems <= 0 || maxPages <= 0) return
        val snapshot = state.value
        if (snapshot.isLoading || snapshot.isBatchLoading || !snapshot.canLoadMore || snapshot.unsupported) return
        val rawSource = sourceManager.get(sourceId)
        val browse = rawSource as? AnimeFeedBrowseSource
        val creatorSource = rawSource as? AnimeCreatorFeedSource
        if (browse == null && creatorSource == null) {
            mutableState.update {
                it.copy(
                    isLoading = false,
                    isBatchLoading = false,
                    canLoadMore = false,
                    error = null,
                    pageError = null,
                    unsupported = true,
                )
            }
            return
        }
        val gen = resetGeneration.get()
        val loadGen = loadGeneration.incrementAndGet()
        mutableState.update { it.copy(isLoading = true, isBatchLoading = true, error = null, pageError = null) }
        batchJob = screenModelScope.launch(ioDispatcher) {
            try {
                val batchAddedIds = LinkedHashSet<String>()
                var pagesFetched = 0

                while (batchAddedIds.size < targetAdditionalItems && pagesFetched < maxPages) {
                    val current = state.value
                    if (resetGeneration.get() != gen || loadGeneration.get() != loadGen || !current.canLoadMore) {
                        break
                    }
                    val cursor = if (current.cursorMode) current.nextCursor else null
                    val page = try {
                        fetchAlbumPage(browse, creatorSource, current.nextPage, cursor, current.sourceFilters)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (t: Throwable) {
                        if (resetGeneration.get() != gen || loadGeneration.get() != loadGen) return@launch
                        logcat(LogPriority.ERROR, throwable = t) {
                            "Batch load failed on album $albumId page ${current.nextPage}"
                        }
                        if (pagesFetched == 0 && !silentErrors) {
                            mutableState.update { st ->
                                if (resetGeneration.get() != gen || loadGeneration.get() != loadGen) return@update st
                                if (st.items.isEmpty()) {
                                    st.copy(
                                        isLoading = false,
                                        isBatchLoading = false,
                                        error = t.localizedMessage.orEmpty(),
                                    )
                                } else {
                                    st.copy(
                                        isLoading = false,
                                        isBatchLoading = false,
                                        pageError = t.localizedMessage.orEmpty(),
                                    )
                                }
                            }
                            return@launch
                        } else {
                            break
                        }
                    }

                    if (resetGeneration.get() != gen || loadGeneration.get() != loadGen) return@launch
                    pagesFetched++

                    val beforeIds = state.value.items.mapTo(HashSet(state.value.items.size)) { it.id }
                    val pageIdSet = page.videos.mapTo(HashSet(page.videos.size)) { it.id }

                    val updated = mutableState.updateAndGet { st ->
                        if (resetGeneration.get() != gen || loadGeneration.get() != loadGen) return@updateAndGet st
                        val existingIds = st.items.mapTo(HashSet(st.items.size)) { it.id }
                        val fresh = page.videos.filter { existingIds.add(it.id) }
                        val step = ReelsPagination(
                            nextPage = st.nextPage,
                            nextCursor = st.nextCursor,
                            cursorMode = st.cursorMode,
                            canLoadMore = st.canLoadMore,
                        ).advance(page.hasNextPage, page.nextCursor)
                        if (step.cursorLost) {
                            logcat(LogPriority.WARN) {
                                "Album $albumId dropped its cursor mid-feed; stopping pagination (contract v17)."
                            }
                        }
                        st.copy(
                            items = (st.items + fresh).toImmutableList(),
                            canLoadMore = step.pagination.canLoadMore,
                            nextPage = step.pagination.nextPage,
                            nextCursor = step.pagination.nextCursor,
                            cursorMode = step.pagination.cursorMode,
                        )
                    }
                    if (resetGeneration.get() == gen && loadGeneration.get() == loadGen) {
                        persistCacheSnapshot(updated)
                    }

                    page.videos.forEach { v ->
                        if (v.id !in beforeIds && v.id in pageIdSet) {
                            batchAddedIds.add(v.id)
                        }
                    }

                    if (page.videos.isEmpty()) break
                }

                if (resetGeneration.get() != gen || loadGeneration.get() != loadGen) return@launch
                val eventId = if (highlightNew) batchEventCounter.incrementAndGet() else 0L
                mutableState.update { st ->
                    if (resetGeneration.get() != gen || loadGeneration.get() != loadGen) return@update st
                    if (highlightNew) {
                        st.copy(
                            isLoading = false,
                            isBatchLoading = false,
                            newlyLoadedIds = if (batchAddedIds.isNotEmpty()) {
                                batchAddedIds.toSet()
                            } else {
                                st.newlyLoadedIds
                            },
                            batchLoadResult = BatchLoadResult(
                                eventId = eventId,
                                addedCount = batchAddedIds.size,
                                scrollToNew = scrollToNew,
                            ),
                        )
                    } else {
                        st.copy(
                            isLoading = false,
                            isBatchLoading = false,
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            }
        }
    }

    fun cancelBatchLoad() {
        loadGeneration.incrementAndGet()
        batchJob?.cancel()
        mutableState.update { it.copy(isLoading = false, isBatchLoading = false) }
    }

    fun onBatchLoadResultShown() {
        mutableState.update { it.copy(batchLoadResult = null) }
    }

    fun markNewItemSeen(videoId: String) {
        if (videoId !in state.value.newlyLoadedIds) return
        mutableState.update { it.copy(newlyLoadedIds = it.newlyLoadedIds - videoId) }
    }

    /**
     * Incrementally checks head pages for newly added videos and prepends them above existing
     * items without wiping already-loaded pages or resetting bottom pagination.
     */
    fun refresh() {
        val snapshot = state.value
        if (snapshot.isRefreshing || snapshot.unsupported) return
        if (snapshot.items.isEmpty() && (snapshot.isLoading || snapshot.isBatchLoading)) return
        val rawSource = sourceManager.get(sourceId)
        val browse = rawSource as? AnimeFeedBrowseSource
        val creatorSource = rawSource as? AnimeCreatorFeedSource
        if (browse == null && creatorSource == null) {
            mutableState.update {
                it.copy(
                    isRefreshing = false,
                    isLoading = false,
                    canLoadMore = false,
                    error = null,
                    pageError = null,
                    refreshError = null,
                    unsupported = true,
                )
            }
            return
        }
        val gen = resetGeneration.get()
        val hadItems = snapshot.items.isNotEmpty()
        val knownIds = snapshot.items.mapTo(HashSet(snapshot.items.size)) { it.id }
        val filtersSnapshot = snapshot.sourceFilters
        mutableState.update { it.copy(isRefreshing = true, refreshError = null) }
        refreshJob = screenModelScope.launch(ioDispatcher) {
            try {
                var walk = ReelsPagination()
                val collected = ArrayList<ShortVideoItem>()
                val batchSeen = HashSet<String>()
                var pagesFetched = 0
                var firstPageStep: ReelsPaginationStep? = null

                while (pagesFetched < ALBUM_REFRESH_MAX_PAGES && walk.canLoadMore) {
                    val cursor = if (walk.cursorMode) walk.nextCursor else null
                    val page = try {
                        fetchAlbumPage(browse, creatorSource, walk.nextPage, cursor, filtersSnapshot)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (t: Throwable) {
                        if (pagesFetched > 0) {
                            logcat(LogPriority.WARN, throwable = t) {
                                "Partial refresh failure on album $albumId page ${walk.nextPage}; keeping collected head items"
                            }
                            break
                        } else {
                            throw t
                        }
                    }
                    if (resetGeneration.get() != gen) return@launch
                    pagesFetched++
                    val step = walk.advance(page.hasNextPage, page.nextCursor)
                    if (pagesFetched == 1) {
                        firstPageStep = step
                    }
                    walk = step.pagination

                    if (page.videos.isEmpty()) break

                    var hitKnown = false
                    for (video in page.videos) {
                        if (video.id in knownIds) {
                            hitKnown = true
                        } else if (batchSeen.add(video.id)) {
                            collected.add(video)
                        }
                    }
                    if (!hadItems || hitKnown) break
                }

                if (resetGeneration.get() != gen) return@launch
                val eventId = refreshEventCounter.incrementAndGet()
                val updated = mutableState.updateAndGet { current ->
                    if (resetGeneration.get() != gen) return@updateAndGet current
                    val currentIds = current.items.mapTo(HashSet(current.items.size)) { it.id }
                    val fresh = collected.filter { currentIds.add(it.id) }
                    if (current.items.isEmpty()) {
                        val pagination = firstPageStep?.pagination
                        current.copy(
                            items = fresh.toImmutableList(),
                            isRefreshing = false,
                            error = null,
                            refreshError = null,
                            refreshResult = RefreshResult(eventId, fresh.size),
                            canLoadMore = pagination?.canLoadMore ?: current.canLoadMore,
                            nextPage = pagination?.nextPage ?: current.nextPage,
                            nextCursor = pagination?.nextCursor ?: current.nextCursor,
                            cursorMode = pagination?.cursorMode ?: current.cursorMode,
                        )
                    } else {
                        current.copy(
                            items = if (fresh.isEmpty()) {
                                current.items
                            } else {
                                (fresh + current.items).toImmutableList()
                            },
                            isRefreshing = false,
                            refreshError = null,
                            refreshResult = RefreshResult(eventId, fresh.size),
                            newlyLoadedIds = if (fresh.isNotEmpty()) {
                                fresh.mapTo(HashSet(fresh.size)) { it.id }
                            } else {
                                current.newlyLoadedIds
                            },
                        )
                    }
                }
                if (resetGeneration.get() == gen) {
                    persistCacheSnapshot(updated)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                if (resetGeneration.get() != gen) return@launch
                logcat(LogPriority.ERROR, throwable = t) { "Failed to refresh album $albumId" }
                mutableState.update { current ->
                    if (resetGeneration.get() != gen) return@update current
                    current.copy(
                        isRefreshing = false,
                        refreshError = t.localizedMessage.orEmpty(),
                    )
                }
            }
        }
    }

    fun onPageErrorShown() {
        mutableState.update { it.copy(pageError = null) }
    }

    fun onRefreshErrorShown() {
        mutableState.update { it.copy(refreshError = null) }
    }

    fun onRefreshResultShown() {
        mutableState.update { it.copy(refreshResult = null) }
    }

    fun markWatched(videoId: String) {
        screenModelScope.launch(ioDispatcher) { albumRepository.markWatched(sourceId, videoId) }
    }

    fun unmarkWatched(videoId: String) {
        screenModelScope.launch(ioDispatcher) { albumRepository.unmarkWatched(sourceId, videoId) }
    }

    fun cycleGridColumns() {
        val next = when (state.value.gridColumns) {
            2 -> 3
            3 -> 4
            else -> 2
        }
        sourcePreferences?.reelsAlbumGridColumns()?.set(next)
        mutableState.update { it.copy(gridColumns = next) }
    }

    fun recordOpenedVideo(videoId: String) {
        if (videoId.isBlank()) return
        val now = metadataNowMs()
        sourcePreferences?.reelsAlbumLastOpenedVideo(sourceId, albumId)?.set("$now|$videoId")
        mutableState.update {
            it.copy(
                lastOpenedVideoId = videoId,
                lastOpenedAtMs = now,
            )
        }
    }

    fun isStillItem(item: ShortVideoItem): Boolean =
        isReelsStillMedia(item, sourceManager.get(sourceId))

    /**
     * Viewport-driven lazy metadata enrichment (contract v33): resolves per-clip posters and
     * durations for currently visible placeholder items without triggering bulk network bursts.
     */
    fun requestVisibleMetadataEnrichment(visibleItemIds: List<String>) {
        if (visibleItemIds.isEmpty()) return
        val rawSource = sourceManager.get(sourceId)
        val resolver = rawSource as? AnimeFeedItemMetadataResolverSource ?: return
        if (metadataNowMs() < metadataCooldownUntilMs) return

        val itemsById = state.value.items.associateBy { it.id }
        val candidates = visibleItemIds
            .asSequence()
            .distinct()
            .filter { id ->
                id !in enrichedItemIds &&
                    id !in inFlightEnrichIds &&
                    itemsById[id]?.let { needsMetadataEnrichment(it, rawSource) } == true
            }
            .take(ALBUM_ENRICH_MAX_BATCH)
            .toList()
        if (candidates.isEmpty()) return

        val gen = resetGeneration.get()
        enrichDebounceJob?.cancel()
        enrichDebounceJob = screenModelScope.launch(ioDispatcher) {
            delay(ALBUM_ENRICH_DEBOUNCE_MS)
            if (resetGeneration.get() != gen || metadataNowMs() < metadataCooldownUntilMs) return@launch
            enrichSemaphore.withPermit {
                if (resetGeneration.get() != gen || metadataNowMs() < metadataCooldownUntilMs) return@withPermit
                val batch = candidates.filter { id ->
                    id !in enrichedItemIds && inFlightEnrichIds.add(id)
                }
                if (batch.isEmpty()) return@withPermit
                try {
                    val patches = resolver.resolveItemMetadata(batch)
                    if (resetGeneration.get() != gen) return@withPermit
                    enrichedItemIds.addAll(batch)
                    enrichedItemIds.addAll(patches.keys)
                    if (patches.isNotEmpty()) {
                        var changed = false
                        val updated = mutableState.updateAndGet { current ->
                            if (resetGeneration.get() != gen) return@updateAndGet current
                            val patchedItems = current.items.map { item ->
                                val patch = patches[item.id]
                                if (patch != null) {
                                    val patched = applyMetadataPatch(item, patch)
                                    if (patched != item) changed = true
                                    patched
                                } else {
                                    item
                                }
                            }
                            if (changed) {
                                current.copy(items = patchedItems.toImmutableList())
                            } else {
                                current
                            }
                        }
                        if (resetGeneration.get() == gen) {
                            persistCacheSnapshot(updated)
                        }
                    } else if (resetGeneration.get() == gen) {
                        persistCacheSnapshot(state.value)
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (t: Throwable) {
                    if (isRateLimitThrowable(t, rawSource)) {
                        metadataCooldownUntilMs = metadataNowMs() + ALBUM_ENRICH_RATE_LIMIT_COOLDOWN_MS
                    }
                    logcat(LogPriority.WARN, throwable = t) {
                        "Lazy metadata enrichment skipped for album $albumId (${batch.size} items)"
                    }
                } finally {
                    inFlightEnrichIds.removeAll(batch.toSet())
                }
            }
        }
    }

    private fun needsMetadataEnrichment(
        item: ShortVideoItem,
        rawSource: eu.kanade.tachiyomi.animesource.AnimeSource?,
    ): Boolean = item.videoUrl.isBlank() || (item.durationSec == null && !isReelsStillMedia(item, rawSource))

    private fun applyMetadataPatch(
        item: ShortVideoItem,
        patch: FeedItemMetadataPatch,
    ): ShortVideoItem = item.copy(
        posterUrl = patch.posterUrl?.takeIf { it.isNotBlank() } ?: item.posterUrl,
        posterUrlVertical = patch.posterUrlVertical?.takeIf { it.isNotBlank() } ?: item.posterUrlVertical,
        durationSec = patch.durationSec?.takeIf { it.isFinite() && it > 0f } ?: item.durationSec,
        title = patch.title?.takeIf { it.isNotBlank() } ?: item.title,
        viewsCount = patch.viewsCount ?: item.viewsCount,
    )

    private fun isRateLimitThrowable(
        error: Throwable,
        rawSource: eu.kanade.tachiyomi.animesource.AnimeSource?,
    ): Boolean {
        val classifier = rawSource as? AnimeFeedErrorClassifierSource
        if (classifier != null) {
            val classified = runCatching { classifier.classifyFeedError(error) }.getOrNull()
            if (classified is FeedError.RateLimited) return true
        }
        val msg = error.message.orEmpty()
        return msg.contains("429") || msg.contains("rate limit", ignoreCase = true)
    }

    /** AppBar save/unsave of this album (report fix); cover = first reel's poster. */
    fun toggleAlbumSaved() {
        screenModelScope.launch(ioDispatcher) {
            if (state.value.isAlbumSaved) {
                albumRepository.delete(sourceId, albumId)
            } else {
                albumRepository.insert(
                    ReelsAlbum(
                        sourceId = sourceId,
                        albumId = albumId,
                        name = albumName,
                        coverUrl = state.value.items.firstOrNull()?.posterUrl,
                        addedAt = Date(),
                    ),
                )
            }
        }
    }
}

private const val ALBUM_REFRESH_MAX_PAGES = 3
internal const val ALBUM_INITIAL_PRELOAD_TARGET = 100
internal const val ALBUM_INITIAL_PRELOAD_MAX_PAGES = 5
internal const val ALBUM_BATCH_LOAD_TARGET = 100
internal const val ALBUM_BATCH_MAX_PAGES = 5
private const val ALBUM_ENRICH_MAX_BATCH = 24
internal const val ALBUM_ENRICH_DEBOUNCE_MS = 180L
internal const val ALBUM_ENRICH_RATE_LIMIT_COOLDOWN_MS = 15_000L

private fun parseLastOpenedVideo(raw: String?): Pair<Long, String>? {
    if (raw.isNullOrBlank()) return null
    val sep = raw.indexOf('|')
    if (sep <= 0 || sep >= raw.lastIndex) return null
    val ts = raw.substring(0, sep).toLongOrNull() ?: return null
    val videoId = raw.substring(sep + 1)
    if (videoId.isBlank()) return null
    return ts to videoId
}
