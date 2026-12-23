package eu.kanade.tachiyomi.ui.library.manga

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.util.fastAny
import androidx.compose.ui.util.fastDistinctBy
import androidx.compose.ui.util.fastFilter
import androidx.compose.ui.util.fastMap
import androidx.compose.ui.util.fastMapNotNull
import cafe.adriel.voyager.core.model.StateScreenModel
import eu.kanade.core.preference.PreferenceMutableState
import eu.kanade.core.preference.asState
import eu.kanade.core.util.fastFilterNot
import eu.kanade.core.util.fastPartition
import eu.kanade.domain.base.BasePreferences
import eu.kanade.domain.entries.manga.interactor.UpdateManga
import eu.kanade.domain.items.chapter.interactor.SetReadStatus
import eu.kanade.domain.track.manga.MapMangaTrackStatusToLibrary
import eu.kanade.presentation.components.SEARCH_DEBOUNCE_MILLIS
import eu.kanade.presentation.entries.DownloadAction
import eu.kanade.presentation.library.components.LibraryToolbarTitle
import eu.kanade.presentation.series.manga.resolveMangaResumeChapter
import eu.kanade.tachiyomi.data.cache.MangaCoverCache
import eu.kanade.tachiyomi.data.download.manga.MangaDownloadCache
import eu.kanade.tachiyomi.data.download.manga.MangaDownloadManager
import eu.kanade.tachiyomi.data.track.TrackerManager
import eu.kanade.tachiyomi.source.model.SManga
import eu.kanade.tachiyomi.source.online.HttpSource
import eu.kanade.tachiyomi.ui.library.LibrarySearchQuery
import eu.kanade.tachiyomi.ui.library.leadingDebounce
import eu.kanade.tachiyomi.ui.library.resolveLibraryRangeSelectionAdditions
import eu.kanade.tachiyomi.ui.library.sortPinnedSeriesFirst
import eu.kanade.tachiyomi.util.removeCovers
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.mutate
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toPersistentList
import kotlinx.collections.immutable.toPersistentMap
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineName
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import tachiyomi.core.common.preference.CheckboxState
import tachiyomi.core.common.preference.TriState
import tachiyomi.core.common.util.lang.compareCollationKeys
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.core.common.util.lang.launchNonCancellable
import tachiyomi.core.common.util.lang.toCollationKey
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.domain.category.manga.interactor.GetMangaCategories
import tachiyomi.domain.category.manga.interactor.GetVisibleMangaCategories
import tachiyomi.domain.category.manga.interactor.SetMangaCategories
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.entries.applyFilter
import tachiyomi.domain.entries.manga.interactor.GetLibraryManga
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.domain.entries.manga.model.MangaUpdate
import tachiyomi.domain.history.manga.interactor.GetNextChapters
import tachiyomi.domain.history.manga.repository.MangaHistoryRepository
import tachiyomi.domain.items.chapter.interactor.GetChaptersByMangaId
import tachiyomi.domain.items.chapter.model.Chapter
import tachiyomi.domain.library.manga.LibraryManga
import tachiyomi.domain.library.manga.model.MangaLibrarySort
import tachiyomi.domain.library.manga.model.sort
import tachiyomi.domain.library.model.LibraryDisplayMode
import tachiyomi.domain.library.model.LibraryGroup
import tachiyomi.domain.library.model.LibraryTrackStatus
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.series.manga.interactor.AddMangasToSeries
import tachiyomi.domain.series.manga.interactor.CreateMangaSeries
import tachiyomi.domain.series.manga.interactor.DeleteMangaSeries
import tachiyomi.domain.series.manga.interactor.GetLibraryMangaSeries
import tachiyomi.domain.series.manga.interactor.GetMangaIdsInAnySeries
import tachiyomi.domain.series.manga.interactor.RemoveMangaFromSeries
import tachiyomi.domain.series.manga.interactor.UpdateMangaSeries
import tachiyomi.domain.series.manga.model.MangaSeries
import tachiyomi.domain.source.manga.service.MangaSourceManager
import tachiyomi.domain.track.manga.interactor.GetTracksPerManga
import tachiyomi.domain.track.manga.model.MangaTrack
import tachiyomi.source.local.entries.manga.isLocal
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.text.CollationKey
import kotlin.random.Random

/**
 * Typealias for the library manga, using the category as keys, and list of manga as values.
 */
typealias MangaLibraryMap = PersistentMap<Category, PersistentList<MangaLibraryItem>>

class MangaLibraryScreenModel(
    private val getLibraryManga: GetLibraryManga = Injekt.get(),
    private val getLibraryMangaSeries: GetLibraryMangaSeries = Injekt.get(),
    private val getMangaIdsInAnySeries: GetMangaIdsInAnySeries = Injekt.get(),
    private val getCategories: GetVisibleMangaCategories = Injekt.get(),
    private val getTracksPerManga: GetTracksPerManga = Injekt.get(),
    private val getNextChapters: GetNextChapters = Injekt.get(),
    private val getChaptersByMangaId: GetChaptersByMangaId = Injekt.get(),
    private val mangaHistoryRepository: MangaHistoryRepository = Injekt.get(),
    private val setReadStatus: SetReadStatus = Injekt.get(),
    private val updateManga: UpdateManga = Injekt.get(),
    private val setMangaCategories: SetMangaCategories = Injekt.get(),
    private val createMangaSeries: CreateMangaSeries = Injekt.get(),
    private val addMangasToSeries: AddMangasToSeries = Injekt.get(),
    private val updateMangaSeries: UpdateMangaSeries = Injekt.get(),
    private val deleteMangaSeries: DeleteMangaSeries = Injekt.get(),
    private val removeMangaFromSeries: RemoveMangaFromSeries = Injekt.get(),
    private val preferences: BasePreferences = Injekt.get(),
    val libraryPreferences: LibraryPreferences = Injekt.get(),
    private val coverCache: MangaCoverCache = Injekt.get(),
    private val sourceManager: MangaSourceManager = Injekt.get(),
    private val downloadManager: MangaDownloadManager = Injekt.get(),
    private val downloadCache: MangaDownloadCache = Injekt.get(),
    private val trackerManager: TrackerManager = Injekt.get(),
    private val startActive: Boolean = true,
    private val libraryDispatcher: CoroutineDispatcher = Dispatchers.Default,
) : StateScreenModel<MangaLibraryScreenModel.State>(
    State(
        groupType = if (libraryPreferences.globalGroupLibrary().get()) {
            libraryPreferences.globalGroupLibraryBy().get()
        } else {
            libraryPreferences.mangaGroupLibraryBy().get()
        },
    ),
) {

    /**
     * Owned process-lifetime scope - deliberately NOT Voyager's screenModelScope store
     * dependency. This model is held by tab data objects for the whole process (J1), but
     * ScreenModelStore keys the scope of an UNREGISTERED model under lastScreenModelKey -
     * whichever screen model was remembered last app-wide (e.g. a pushed MangaScreen). When
     * that screen pops, the store's prefix sweep cancels the borrowed scope: every pipeline
     * and preference collector of this model dies silently, later gate re-writes are no-ops
     * and the library section is stuck on LoadingScreen until a process restart (the v0.62.8
     * "Manga section spins forever after finishing a manhwa" report). This member shadows the
     * imported extension for the whole class; same pattern as ReaderSettingsScreenModel.
     * Regression net: LibrarySharedModelScopeTest.
     */
    private val screenModelScope: CoroutineScope = CoroutineScope(
        SupervisorJob() + Dispatchers.Main.immediate + CoroutineName("MangaLibraryScreenModel"),
    )

    override fun onDispose() {
        super.onDispose()
        screenModelScope.cancel()
    }

    var activeCategoryIndex: Int by libraryPreferences.lastUsedMangaCategory().asState(
        screenModelScope,
    )

    // F1: one shared instance - the raw factory was subscribed 6 times inside the same
    // pipeline, and each copy emitted independently into the top-level combine, so a single
    // preference toggle re-ran the full O(N log N) library recompute up to 4 times.
    private val sharedItemPreferencesFlow: Flow<ItemPreferences> =
        getLibraryItemPreferencesFlow()
            .distinctUntilChanged()
            .shareIn(screenModelScope, SharingStarted.Eagerly, replay = 1)

    // D-M3: all-categories interactor for membership edits (setMangaCategories). Lazy property
    // rather than a constructor default: the constructor injection list is pinned by the test
    // harnesses, and this dependency is only needed on the category-edit path.
    private val getAllCategories: GetMangaCategories by lazy { Injekt.get() }

    private val libraryPipelineActive = MutableStateFlow(startActive)

    fun setLibraryPipelineActive(active: Boolean) {
        libraryPipelineActive.value = active
    }

    init {
        screenModelScope.launch {
            libraryPipelineActive
                .flatMapLatest { active ->
                    if (!active) {
                        emptyFlow<Triple<MangaLibraryMap, List<String>, Int>>()
                    } else {
                        val baseLibraryFlow = combine(
                            getLibraryFlow(),
                            getTracksPerManga.subscribe(),
                            getTrackingFilterFlow(),
                            state.map { it.groupType }.distinctUntilChanged(),
                            getDownloadFilterInvalidationFlow(),
                            sharedItemPreferencesFlow,
                        ) { flowsArray ->
                            @Suppress("UNCHECKED_CAST")
                            val library = flowsArray[0] as MangaLibraryMap

                            @Suppress("UNCHECKED_CAST")
                            val tracks = flowsArray[1] as Map<Long, List<MangaTrack>>

                            @Suppress("UNCHECKED_CAST")
                            val trackingFilter = flowsArray[2] as Map<Long, TriState>
                            val groupType = flowsArray[3] as Int
                            val itemPreferences = flowsArray[5] as ItemPreferences
                            val hasActiveFilters = itemPreferences.hasActiveFilters(trackingFilter)
                            val sourceCategories = library.keys.toList()

                            val languageCache = HashMap<Long, String>()
                            // F4: collect the language set in place - the whole-library
                            // flatten+mapNotNull ran on every emission and allocated an
                            // item-sized list just to derive a tiny set.
                            val languageSet = HashSet<String>()
                            library.values.forEach { items ->
                                items.forEach { item ->
                                    val sourceId = (item as? MangaLibraryItem.Single)?.libraryManga?.manga?.source
                                        ?: (item as? MangaLibraryItem.Series)?.librarySeries?.entries
                                            ?.firstOrNull()?.manga?.source
                                    sourceId?.let {
                                        languageSet += languageCache.getOrPut(it) { sourceManager.getOrStub(it).lang }
                                    }
                                }
                            }
                            val libraryLanguages = languageSet.sorted()

                            MangaBaseLibraryResult(
                                groupType = groupType,
                                hasActiveFilters = hasActiveFilters,
                                libraryLanguages = libraryLanguages,
                                library = library
                                    .applyFilters(itemPreferences, tracks, trackingFilter)
                                    // E1: grouping BEFORE sorting - applySort sorts each map key's
                                    // list, and the pseudo-categories produced by applyGrouping
                                    // carry the effective global sort in their flags
                                    // (SetSortModeForMangaCategory persists it when grouping is
                                    // active). The old order sorted only within real categories,
                                    // so grouped views showed a concatenation of per-category runs
                                    // and the sort selection was silently ignored.
                                    .applyGrouping(groupType, tracks)
                                    .applySort(tracks, trackingFilter.keys)
                                    .withFilteredEmptyPlaceholder(sourceCategories, hasActiveFilters),
                            )
                        }

                        combine(
                            baseLibraryFlow,
                            state.map { it.searchQuery }.distinctUntilChanged().leadingDebounce(SEARCH_DEBOUNCE_MILLIS),
                        ) { baseLibrary, searchQuery ->
                            val librarySearchQuery = searchQuery?.let(::LibrarySearchQuery)
                            // F4: with no active query the per-category lists are unchanged -
                            // rebuilding the whole PersistentMap per emission was pure churn.
                            val searchedMap = if (librarySearchQuery == null) {
                                baseLibrary.library
                            } else {
                                baseLibrary.library
                                    .mapValues { (_, value) ->
                                        value.filter { it.matches(librarySearchQuery) }.toPersistentList()
                                    }
                                    .toPersistentMap()
                            }
                            val filteredMap = if (
                                baseLibrary.groupType == LibraryGroup.BY_DEFAULT ||
                                searchQuery != null ||
                                baseLibrary.hasActiveFilters
                            ) {
                                // Keep categories visible when searching so empty-result pages can
                                // still show the global search action.
                                searchedMap
                            } else {
                                searchedMap.filterValues { it.isNotEmpty() }.toPersistentMap()
                            }
                            // F2: deduped entry count computed here (background dispatcher) in a single
                            // pass without allocating intermediate flattened/deduped lists.
                            val seenEntryIds = HashSet<Long>()
                            filteredMap.values.forEach { items ->
                                items.forEach { item -> seenEntryIds.add(item.libraryManga.manga.id) }
                            }
                            val libraryCount = seenEntryIds.size
                            Triple(filteredMap, baseLibrary.libraryLanguages, libraryCount)
                        }
                    }
                }
                .flowOn(libraryDispatcher)
                .collectLatest { (libraryMap, libraryLanguages, libraryCount) ->
                    mutableState.update { state ->
                        state.copy(
                            isLoading = false,
                            library = libraryMap,
                            libraryLanguages = libraryLanguages,
                            libraryCount = libraryCount,
                        )
                    }
                }
        }

        combine(
            libraryPreferences.categoryTabs().changes(),
            libraryPreferences.categoryNumberOfItems().changes(),
            libraryPreferences.showContinueViewingButton().changes(),
        ) { a, b, c -> arrayOf(a, b, c) }
            .onEach { (showCategoryTabs, showMangaCount, showMangaContinueButton) ->
                mutableState.update { state ->
                    state.copy(
                        showCategoryTabs = showCategoryTabs,
                        showMangaCount = showMangaCount,
                        showMangaContinueButton = showMangaContinueButton,
                    )
                }
            }
            .launchIn(screenModelScope)

        combine(
            sharedItemPreferencesFlow,
            getTrackingFilterFlow(),
        ) { prefs, trackFilter ->
            prefs.hasActiveFilters(trackFilter)
        }
            .distinctUntilChanged()
            .onEach {
                mutableState.update { state ->
                    state.copy(hasActiveFilters = it)
                }
            }
            .launchIn(screenModelScope)

        sharedItemPreferencesFlow
            .onEach { prefs ->
                mutableState.update { state ->
                    state.copy(languageFilter = prefs.filterLanguages)
                }
            }
            .launchIn(screenModelScope)

        libraryPreferences.globalGroupLibrary().changes()
            .combine(libraryPreferences.globalGroupLibraryBy().changes()) { isGlobal, globalType ->
                isGlobal to globalType
            }
            .combine(libraryPreferences.mangaGroupLibraryBy().changes()) { (isGlobal, globalType), mediaType ->
                if (isGlobal) globalType else mediaType
            }
            .onEach { groupType ->
                // B1: the pref flows emit their current value at collection start. Resetting
                // activeCategoryIndex on that initial emission zeroed the persisted "last used
                // category" on every screen model creation (category restore was dead). React
                // only to an actual group type change.
                if (state.value.groupType == groupType) return@onEach
                mutableState.update { it.copy(groupType = groupType) }
                activeCategoryIndex = 0
            }
            .launchIn(screenModelScope)
    }

    private fun getDownloadFilterInvalidationFlow(): Flow<Unit> {
        return sharedItemPreferencesFlow
            // F1: gate on the CONDITION, not the whole prefs object - any unrelated preference
            // change used to restart this flow and re-emit into the pipeline.
            .map { it.globalFilterDownloaded || it.filterDownloaded != TriState.DISABLED }
            .distinctUntilChanged()
            .flatMapLatest { enabled ->
                if (enabled) {
                    downloadCache.changes.conflate()
                } else {
                    flowOf(Unit)
                }
            }
    }

    private fun getDownloadBadgeInvalidationFlow(): Flow<Unit> {
        return sharedItemPreferencesFlow
            .map { it.downloadBadge } // F1: see getDownloadFilterInvalidationFlow
            .distinctUntilChanged()
            .flatMapLatest { enabled ->
                if (enabled) {
                    downloadCache.changes.conflate()
                } else {
                    flowOf(Unit)
                }
            }
    }

    private suspend fun MangaLibraryMap.applyFilters(
        prefs: ItemPreferences,
        trackMap: Map<Long, List<MangaTrack>>,
        trackingFilter: Map<Long, TriState>,
    ): MangaLibraryMap {
        if (!prefs.globalFilterDownloaded && !prefs.hasActiveFilters(trackingFilter)) {
            return this
        }
        val downloadedOnly = prefs.globalFilterDownloaded
        val skipOutsideReleasePeriod = prefs.skipOutsideReleasePeriod
        val filterDownloaded = if (downloadedOnly) TriState.ENABLED_IS else prefs.filterDownloaded
        val filterUnread = prefs.filterUnread
        val filterStarted = prefs.filterStarted
        val filterBookmarked = prefs.filterBookmarked
        val filterCompleted = prefs.filterCompleted
        val filterIntervalCustom = prefs.filterIntervalCustom
        val filterLanguages = prefs.filterLanguages

        val languageBySourceId = HashMap<Long, String>()
        fun MangaLibraryItem.sourceLang(): String {
            val sourceId = when (this) {
                is MangaLibraryItem.Single -> libraryManga.manga.source
                // D-M4: the most recent volume represents the series (first volume's source can
                // differ in mixed-source series).
                is MangaLibraryItem.Series -> librarySeries.entries.lastOrNull()?.manga?.source
            } ?: return ""
            return languageBySourceId.getOrPut(sourceId) { sourceManager.getOrStub(sourceId).lang }
        }
        val filterFnLanguage: (MangaLibraryItem) -> Boolean = { item ->
            filterLanguages.isEmpty() || item.sourceLang() in filterLanguages
        }

        val isNotLoggedInAnyTrack = trackingFilter.isEmpty()

        val excludedTracks = trackingFilter.mapNotNullTo(HashSet()) {
            if (it.value ==
                TriState.ENABLED_NOT
            ) {
                it.key
            } else {
                null
            }
        }
        val includedTracks = trackingFilter.mapNotNullTo(HashSet()) {
            if (it.value ==
                TriState.ENABLED_IS
            ) {
                it.key
            } else {
                null
            }
        }
        val trackFiltersIsIgnored = includedTracks.isEmpty() && excludedTracks.isEmpty()

        fun MangaLibraryItem.matchesDownloaded(): Boolean {
            return when (this) {
                is MangaLibraryItem.Single -> {
                    libraryManga.manga.isLocal() ||
                        if (prefs.downloadBadge) {
                            // Reuse the count computed for the badge in the same pipeline pass
                            downloadCount > 0
                        } else {
                            downloadManager.getDownloadCount(libraryManga.manga) > 0
                        }
                }
                is MangaLibraryItem.Series -> {
                    if (prefs.downloadBadge) {
                        // Reuse the count computed for the badge in the same pipeline pass;
                        // local entries do not contribute to downloadCount, so check them too
                        librarySeries.entries.fastAny { entry -> entry.manga.isLocal() } || downloadCount > 0
                    } else {
                        librarySeries.entries.fastAny { entry ->
                            entry.manga.isLocal() || downloadManager.getDownloadCount(entry.manga) > 0
                        }
                    }
                }
            }
        }

        fun MangaLibraryItem.matchesBookmarked(): Boolean {
            return when (this) {
                is MangaLibraryItem.Single -> libraryManga.hasBookmarks
                is MangaLibraryItem.Series -> librarySeries.entries.fastAny { it.hasBookmarks }
            }
        }

        fun MangaLibraryItem.matchesCompleted(): Boolean {
            return when (this) {
                is MangaLibraryItem.Single -> libraryManga.manga.status.toInt() == SManga.COMPLETED
                is MangaLibraryItem.Series -> librarySeries.entries.all { it.manga.status.toInt() == SManga.COMPLETED }
            }
        }

        fun MangaLibraryItem.matchesIntervalCustom(): Boolean {
            return when (this) {
                is MangaLibraryItem.Single -> libraryManga.manga.fetchInterval < 0
                is MangaLibraryItem.Series -> librarySeries.entries.fastAny { it.manga.fetchInterval < 0 }
            }
        }

        fun MangaLibraryItem.matchesTrackingFilter(): Boolean {
            var hasIncluded = includedTracks.isEmpty()
            when (this) {
                is MangaLibraryItem.Single -> {
                    val tracks = trackMap[libraryManga.id] ?: return hasIncluded
                    for (track in tracks) {
                        val trackerId = track.trackerId
                        if (excludedTracks.isNotEmpty() && trackerId in excludedTracks) return false
                        if (!hasIncluded && trackerId in includedTracks) hasIncluded = true
                    }
                }
                is MangaLibraryItem.Series -> {
                    for (entry in librarySeries.entries) {
                        val tracks = trackMap[entry.id] ?: continue
                        for (track in tracks) {
                            val trackerId = track.trackerId
                            if (excludedTracks.isNotEmpty() && trackerId in excludedTracks) return false
                            if (!hasIncluded && trackerId in includedTracks) hasIncluded = true
                        }
                    }
                }
            }
            return hasIncluded
        }

        val filterFnDownloaded: (MangaLibraryItem) -> Boolean = {
            applyFilter(filterDownloaded) { it.matchesDownloaded() }
        }

        val filterFnUnread: (MangaLibraryItem) -> Boolean = {
            applyFilter(filterUnread) { it.unreadCount > 0 }
        }

        val filterFnStarted: (MangaLibraryItem) -> Boolean = {
            applyFilter(filterStarted) { it.hasStarted }
        }

        val filterFnBookmarked: (MangaLibraryItem) -> Boolean = {
            applyFilter(filterBookmarked) { it.matchesBookmarked() }
        }

        val filterFnCompleted: (MangaLibraryItem) -> Boolean = {
            applyFilter(filterCompleted) { it.matchesCompleted() }
        }

        val filterFnIntervalCustom: (MangaLibraryItem) -> Boolean = {
            if (skipOutsideReleasePeriod) {
                applyFilter(filterIntervalCustom) { it.matchesIntervalCustom() }
            } else {
                true
            }
        }

        val filterFnTracking: (MangaLibraryItem) -> Boolean = tracking@{ item ->
            if (isNotLoggedInAnyTrack || trackFiltersIsIgnored) return@tracking true
            item.matchesTrackingFilter()
        }

        val filterFn: (MangaLibraryItem) -> Boolean = {
            filterFnDownloaded(it) &&
                filterFnUnread(it) &&
                filterFnStarted(it) &&
                filterFnBookmarked(it) &&
                filterFnCompleted(it) &&
                filterFnIntervalCustom(it) &&
                filterFnLanguage(it) &&
                filterFnTracking(it)
        }

        return mapValues { (_, value) -> value.fastFilter(filterFn).toPersistentList() }
            .toPersistentMap()
    }

    private fun MangaLibraryMap.applySort(
        trackMap: Map<Long, List<MangaTrack>>,
        loggedInTrackerIds: Set<Long>,
    ): MangaLibraryMap {
        val alphabeticSortKeys = HashMap<Long, Pair<String, CollationKey?>>()
        fun MangaLibraryItem.alphabeticSortKey(): Pair<String, CollationKey?> {
            return alphabeticSortKeys.getOrPut(id) {
                val lowered = title.lowercase()
                lowered to lowered.toCollationKey()
            }
        }
        val sortAlphabetically: (MangaLibraryItem, MangaLibraryItem) -> Int = { i1, i2 ->
            val left = i1.alphabeticSortKey()
            val right = i2.alphabeticSortKey()
            compareCollationKeys(left.second, left.first, right.second, right.first)
        }
        val isPinned: (MangaLibraryItem) -> Boolean = {
            when (it) {
                is MangaLibraryItem.Single -> it.libraryManga.pinned
                is MangaLibraryItem.Series -> it.librarySeries.pinned
            }
        }
        val isSeries: (MangaLibraryItem) -> Boolean = { it is MangaLibraryItem.Series }

        val defaultTrackerScoreSortValue = -1.0
        val trackerMap = if (loggedInTrackerIds.isEmpty()) {
            emptyMap()
        } else {
            trackerManager.getAll(loggedInTrackerIds).associateBy { e -> e.id }
        }

        fun MangaLibraryItem.lastUpdateSortValue(): Long {
            return when (this) {
                is MangaLibraryItem.Single -> libraryManga.manga.lastUpdate
                is MangaLibraryItem.Series -> librarySeries.entries.maxOfOrNull { it.manga.lastUpdate } ?: 0L
            }
        }

        fun MangaLibraryItem.latestUploadSortValue(): Long {
            return when (this) {
                is MangaLibraryItem.Single -> libraryManga.latestUpload
                is MangaLibraryItem.Series -> librarySeries.latestUpload
            }
        }

        fun MangaLibraryItem.chapterFetchDateSortValue(): Long {
            return when (this) {
                is MangaLibraryItem.Single -> libraryManga.chapterFetchedAt
                is MangaLibraryItem.Series -> librarySeries.entries.maxOfOrNull { it.chapterFetchedAt } ?: 0L
            }
        }

        val trackerMeanScores = HashMap<Long, Double?>()
        fun MangaLibraryItem.trackerMeanScore(): Double? {
            return trackerMeanScores.getOrPut(id) {
                val trackerScoresForItem = when (this) {
                    is MangaLibraryItem.Single -> {
                        trackMap[libraryManga.id].orEmpty()
                    }
                    is MangaLibraryItem.Series -> {
                        librarySeries.entries.flatMap { entry ->
                            trackMap[entry.id].orEmpty()
                        }
                    }
                }

                val scores = trackerScoresForItem
                    .mapNotNull { trackerMap[it.trackerId]?.mangaService?.get10PointScore(it) }
                if (scores.isEmpty()) null else scores.average()
            }
        }

        fun MangaLibrarySort.comparator(): Comparator<MangaLibraryItem> = Comparator { i1, i2 ->
            when (this.type) {
                MangaLibrarySort.Type.Alphabetical -> {
                    sortAlphabetically(i1, i2)
                }
                MangaLibrarySort.Type.LastRead -> {
                    i1.lastRead.compareTo(i2.lastRead)
                }
                MangaLibrarySort.Type.LastUpdate -> {
                    i1.lastUpdateSortValue().compareTo(i2.lastUpdateSortValue())
                }
                MangaLibrarySort.Type.UnreadCount -> when {
                    // Ensure unread content comes first
                    i1.unreadCount == i2.unreadCount -> 0
                    i1.unreadCount == 0L -> if (this.isAscending) 1 else -1
                    i2.unreadCount == 0L -> if (this.isAscending) -1 else 1
                    else -> i1.unreadCount.compareTo(i2.unreadCount)
                }
                MangaLibrarySort.Type.TotalChapters -> {
                    i1.totalChapters.compareTo(i2.totalChapters)
                }
                MangaLibrarySort.Type.LatestChapter -> {
                    i1.latestUploadSortValue().compareTo(i2.latestUploadSortValue())
                }
                MangaLibrarySort.Type.ChapterFetchDate -> {
                    i1.chapterFetchDateSortValue().compareTo(i2.chapterFetchDateSortValue())
                }
                MangaLibrarySort.Type.DateAdded -> {
                    i1.dateAdded.compareTo(i2.dateAdded)
                }
                MangaLibrarySort.Type.TrackerMean -> {
                    val item1Score = i1.trackerMeanScore() ?: defaultTrackerScoreSortValue
                    val item2Score = i2.trackerMeanScore() ?: defaultTrackerScoreSortValue
                    item1Score.compareTo(item2Score)
                }
                MangaLibrarySort.Type.Random -> {
                    error("Why Are We Still Here? Just To Suffer?")
                }
            }
        }

        return mapValues { (key, value) ->
            if (key.sort.type == MangaLibrarySort.Type.Random) {
                return@mapValues value.sortPinnedSeriesFirst(
                    isPinned = isPinned,
                    isSeries = isSeries,
                    comparator = sortAlphabetically,
                    randomSeed = libraryPreferences.randomMangaSortSeed().get(),
                ).toPersistentList()
            }

            val comparator = key.sort.comparator()
                .let { if (key.sort.isAscending) it else it.reversed() }
                .thenComparator(sortAlphabetically)

            value.sortPinnedSeriesFirst(
                isPinned = isPinned,
                isSeries = isSeries,
                comparator = comparator,
            ).toPersistentList()
        }.toPersistentMap()
    }

    private fun MangaLibraryMap.applyGrouping(
        groupType: Int,
        tracks: Map<Long, List<MangaTrack>>,
    ): MangaLibraryMap {
        if (groupType == LibraryGroup.BY_DEFAULT) return this

        val items = this.values.flatten().distinctBy { it.id }
        val sortFlags = libraryPreferences.mangaSortingMode().get().flag

        val grouped = when (groupType) {
            LibraryGroup.UNGROUPED -> {
                val ungroupedCategory = Category(
                    id = -1L,
                    name = "Ungrouped",
                    order = 0,
                    flags = sortFlags,
                    hidden = false,
                    hiddenFromHomeHub = false,
                )
                mapOf(ungroupedCategory to items.toPersistentList())
            }
            LibraryGroup.BY_STATUS -> {
                val statusCategories = LinkedHashMap<Long, Pair<Category, MutableList<MangaLibraryItem>>>()
                items.forEach { item ->
                    // D-M4: series group by their MOST RECENT volume's status (entries are
                    // position-sorted); the first volume's status is often stale for the series.
                    val status = when (item) {
                        is MangaLibraryItem.Series -> item.latestManga.manga.status
                        is MangaLibraryItem.Single -> item.libraryManga.manga.status
                    }
                    val statusInt = status.toInt()
                    val (statusName, statusId) = when (statusInt) {
                        SManga.ONGOING -> "Ongoing" to -21L
                        SManga.COMPLETED -> "Completed" to -22L
                        SManga.LICENSED -> "Licensed" to -23L
                        SManga.PUBLISHING_FINISHED -> "Publishing Finished" to -24L
                        SManga.CANCELLED -> "Cancelled" to -25L
                        SManga.ON_HIATUS -> "On Hiatus" to -26L
                        else -> "Unknown" to -20L
                    }
                    val (_, list) = statusCategories.getOrPut(statusId) {
                        Category(
                            id = statusId,
                            name = statusName,
                            order = statusId,
                            flags = sortFlags,
                            hidden = false,
                            hiddenFromHomeHub = false,
                        ) to mutableListOf()
                    }
                    list.add(item)
                }
                statusCategories.entries.associate { (_, pair) ->
                    pair.first to pair.second.toPersistentList()
                }.toPersistentMap()
            }
            LibraryGroup.BY_SOURCE -> {
                val sourceCategories = LinkedHashMap<Long, Pair<Category, MutableList<MangaLibraryItem>>>()
                items.forEach { item ->
                    // D-M4: series group by their most recent volume's source (see BY_STATUS).
                    val sourceId = when (item) {
                        is MangaLibraryItem.Series -> item.latestManga.manga.source
                        is MangaLibraryItem.Single -> item.libraryManga.manga.source
                    }
                    val sourceName = sourceManager.getOrStub(sourceId).name
                    val categoryId = -sourceId - 1000L
                    val (_, list) = sourceCategories.getOrPut(categoryId) {
                        Category(
                            id = categoryId,
                            name = sourceName,
                            order = categoryId,
                            flags = sortFlags,
                            hidden = false,
                            hiddenFromHomeHub = false,
                        ) to mutableListOf()
                    }
                    list.add(item)
                }
                sourceCategories.entries.associate { (_, pair) ->
                    pair.first to pair.second.toPersistentList()
                }.toPersistentMap()
            }
            LibraryGroup.BY_TRACK_STATUS -> {
                val trackMapper = MapMangaTrackStatusToLibrary(trackerManager)
                val trackCategories = LinkedHashMap<Long, Pair<Category, MutableList<MangaLibraryItem>>>()
                items.forEach { item ->
                    // D-M4: a series is "tracked" when ANY of its volumes has tracks (was only
                    // the first volume, sending series with later-volume tracks to "Untracked").
                    val itemTracks = when (item) {
                        is MangaLibraryItem.Series ->
                            item.librarySeries.entries.flatMap { tracks[it.manga.id].orEmpty() }
                        is MangaLibraryItem.Single -> tracks[item.libraryManga.manga.id].orEmpty()
                    }
                    if (itemTracks.isEmpty()) {
                        val categoryId = -2L
                        val (_, list) = trackCategories.getOrPut(categoryId) {
                            Category(
                                id = categoryId,
                                name = "Untracked",
                                order = categoryId,
                                flags = sortFlags,
                                hidden = false,
                                hiddenFromHomeHub = false,
                            ) to mutableListOf()
                        }
                        list.add(item)
                    } else {
                        val statuses = itemTracks.map { track ->
                            trackMapper.map(track.trackerId, track.status)
                        }.distinct()
                        statuses.forEach { status ->
                            val statusName = when (status) {
                                LibraryTrackStatus.READING -> "Reading"
                                LibraryTrackStatus.REPEATING -> "Repeating"
                                LibraryTrackStatus.COMPLETED -> "Completed"
                                LibraryTrackStatus.ON_HOLD -> "On Hold"
                                LibraryTrackStatus.DROPPED -> "Dropped"
                                LibraryTrackStatus.PLAN_TO_READ -> "Plan to read"
                                LibraryTrackStatus.OTHER -> "Other"
                            }
                            val statusId = -(status.int + 10L)
                            val (_, list) = trackCategories.getOrPut(statusId) {
                                Category(
                                    id = statusId,
                                    name = statusName,
                                    order = statusId,
                                    flags = sortFlags,
                                    hidden = false,
                                    hiddenFromHomeHub = false,
                                ) to mutableListOf()
                            }
                            list.add(item)
                        }
                    }
                }
                trackCategories.entries.associate { (_, pair) ->
                    pair.first to pair.second.toPersistentList()
                }.toPersistentMap()
            }
            else -> this
        }

        return grouped.entries
            .sortedBy { entry -> entry.key.id }
            .associate { entry -> entry.key to entry.value }
            .toPersistentMap()
    }

    private fun MangaLibraryMap.withFilteredEmptyPlaceholder(
        sourceCategories: List<Category>,
        hasActiveFilters: Boolean,
    ): MangaLibraryMap {
        if (isNotEmpty() || !hasActiveFilters) return this
        val fallbackCategory = sourceCategories.firstOrNull() ?: return this
        return persistentMapOf(fallbackCategory to persistentListOf())
    }

    private fun ItemPreferences.hasActiveFilters(trackingFilter: Map<Long, TriState>): Boolean {
        return listOf(
            filterDownloaded,
            filterUnread,
            filterStarted,
            filterBookmarked,
            filterCompleted,
            filterIntervalCustom,
        ).any { it != TriState.DISABLED } ||
            filterLanguages.isNotEmpty() ||
            trackingFilter.values.any { it != TriState.DISABLED }
    }

    private fun getLibraryItemPreferencesFlow(): Flow<ItemPreferences> {
        return combine(
            libraryPreferences.downloadBadge().changes(),
            libraryPreferences.unreadBadge().changes(),
            libraryPreferences.localBadge().changes(),
            libraryPreferences.languageBadge().changes(),
            libraryPreferences.autoUpdateItemRestrictions().changes(),

            preferences.downloadedOnly().changes(),
            libraryPreferences.filterDownloadedManga().changes(),
            libraryPreferences.filterUnread().changes(),
            libraryPreferences.filterStartedManga().changes(),
            libraryPreferences.filterBookmarkedManga().changes(),
            libraryPreferences.filterCompletedManga().changes(),
            libraryPreferences.filterIntervalCustom().changes(),
            libraryPreferences.filterMangaLanguages().changes(),
        ) {
            @Suppress("UNCHECKED_CAST")
            val filterLanguages = it[12] as Set<String>
            ItemPreferences(
                downloadBadge = it[0] as Boolean,
                unreadBadge = it[1] as Boolean,
                localBadge = it[2] as Boolean,
                languageBadge = it[3] as Boolean,
                skipOutsideReleasePeriod = LibraryPreferences.ENTRY_OUTSIDE_RELEASE_PERIOD in (it[4] as Set<*>),
                globalFilterDownloaded = it[5] as Boolean,
                filterDownloaded = it[6] as TriState,
                filterUnread = it[7] as TriState,
                filterStarted = it[8] as TriState,
                filterBookmarked = it[9] as TriState,
                filterCompleted = it[10] as TriState,
                filterIntervalCustom = it[11] as TriState,
                filterLanguages = filterLanguages,
            )
        }
    }

    /**
     * Get the categories and all its manga from the database.
     */
    private fun getLibraryFlow(): Flow<MangaLibraryMap> {
        // Slice to badge-only preferences so toggling filter chips does not rebuild every
        // MangaLibraryItem and re-query downloadManager.getDownloadCount() across the library.
        val badgePreferencesFlow = sharedItemPreferencesFlow
            .map { Triple(it.downloadBadge, it.localBadge, it.languageBadge) }
            .distinctUntilChanged()
        val libraryMangasFlow = combine(
            getLibraryManga.subscribe(),
            getLibraryMangaSeries.subscribe(),
            badgePreferencesFlow,
            getDownloadBadgeInvalidationFlow(),
        ) { libraryMangaList, librarySeriesList, (downloadBadge, localBadge, languageBadge), _ ->
            // F6: membership ids derived from the already-loaded series entries - the extra
            // getMangaIdsInAnySeries subscription re-queried the same series-entries table on
            // every DB change.
            val idsInSeries = librarySeriesList.flatMapTo(HashSet()) { librarySeries ->
                librarySeries.entries.map { it.manga.id }
            }
            val languageCache = if (languageBadge) HashMap<Long, String>() else null
            fun resolveLang(sourceId: Long): String {
                return languageCache?.getOrPut(sourceId) { sourceManager.getOrStub(sourceId).lang }.orEmpty()
            }
            val singleItems = libraryMangaList
                .filterNot { it.manga.id in idsInSeries }
                .map { libraryManga ->
                    // Display mode based on user preference: take it from global library setting or category
                    MangaLibraryItem.Single(
                        libraryMangaValue = libraryManga,
                        downloadCountValue = if (downloadBadge) {
                            downloadManager.getDownloadCount(libraryManga.manga).toLong()
                        } else {
                            0
                        },
                        isLocalValue = if (localBadge) libraryManga.manga.isLocal() else false,
                        sourceLanguageValue = resolveLang(libraryManga.manga.source),
                        sourceManager = sourceManager,
                    )
                }
            val seriesItems = librarySeriesList
                .filter { it.entries.isNotEmpty() }
                .map { librarySeries ->
                    MangaLibraryItem.Series(
                        librarySeries = librarySeries,
                        downloadCountValue = if (downloadBadge) {
                            librarySeries.entries.sumOf { downloadManager.getDownloadCount(it.manga).toLong() }
                        } else {
                            0
                        },
                        isLocalValue = if (localBadge) {
                            librarySeries.entries.fastAny { it.manga.isLocal() }
                        } else {
                            false
                        },
                        sourceLanguageValue = librarySeries.entries.firstOrNull()?.manga?.source?.let(
                            ::resolveLang,
                        ).orEmpty(),
                        sourceManager = sourceManager,
                    )
                }

            (singleItems + seriesItems)
        }

        return combine(getCategories.subscribe(), libraryMangasFlow) { categories, libraryItems ->
            val displayCategories = if (libraryItems.isNotEmpty() && libraryItems.none { it.category == 0L }) {
                categories.fastFilterNot { it.isSystemCategory }
            } else {
                categories
            }

            // DECISION-3: a series is placed by its own category, but when that category is
            // hidden the whole series used to vanish (its volumes are suppressed as singles via
            // idsInSeries). Mirror the singles' survival rule: fall back to the first VISIBLE
            // category any of its volumes belongs to. Only a series with no visible category at
            // all disappears - that is the intended hiding.
            val visibleIds = displayCategories.fastMap { it.id }.toHashSet()
            val grouped = libraryItems.groupBy { item ->
                if (item is MangaLibraryItem.Series && item.category !in visibleIds) {
                    item.librarySeries.entries
                        .map { it.category }
                        .firstOrNull { it in visibleIds }
                        ?: item.category
                } else {
                    item.category
                }
            }

            displayCategories
                .associateWith { grouped[it.id].orEmpty().toPersistentList() }
                .toPersistentMap()
        }
    }

    /**
     * Flow of tracking filter preferences
     *
     * @return map of track id with the filter value
     */
    private fun getTrackingFilterFlow(): Flow<Map<Long, TriState>> {
        return trackerManager.loggedInTrackersFlow().flatMapLatest { loggedInTrackers ->
            if (loggedInTrackers.isEmpty()) return@flatMapLatest flowOf(emptyMap())

            val prefFlows = loggedInTrackers.map { tracker ->
                libraryPreferences.filterTrackedManga(tracker.id.toInt()).changes()
            }
            combine(prefFlows) {
                loggedInTrackers
                    .mapIndexed { index, tracker -> tracker.id to it[index] }
                    .toMap()
            }
        }
    }

    /**
     * Returns the common categories for the given list of manga.
     *
     * @param mangas the list of manga.
     */
    private suspend fun getCommonCategories(mangas: List<Manga>): Collection<Category> {
        if (mangas.isEmpty()) return emptyList()
        return mangas
            .map { getCategories.await(it.id).toSet() }
            .reduce { set1, set2 -> set1.intersect(set2) }
    }

    suspend fun getNextUnreadChapter(manga: Manga): Chapter? {
        val chapters = getChaptersByMangaId.await(manga.id, applyScanlatorFilter = true)
        val filteredChapters = if (preferences.downloadedOnly().get()) {
            chapters.filter { ch ->
                downloadManager.isChapterDownloaded(
                    chapterName = ch.name,
                    chapterScanlator = ch.scanlator,
                    mangaTitle = manga.title,
                    sourceId = manga.source,
                )
            }
        } else {
            chapters
        }
        val historyChapterId = mangaHistoryRepository.getHistoryByMangaId(manga.id)
            .filter { (it.readAt?.time ?: 0L) > 0L }
            .maxByOrNull { it.readAt?.time ?: 0L }
            ?.chapterId
        return resolveMangaResumeChapter(manga, filteredChapters, historyChapterId)
    }

    /**
     * Returns the mix (non-common) categories for the given list of manga.
     *
     * @param mangas the list of manga.
     */
    private suspend fun getMixCategories(mangas: List<Manga>): Collection<Category> {
        if (mangas.isEmpty()) return emptyList()
        val mangaCategories = mangas.map { getCategories.await(it.id).toSet() }
        val common = mangaCategories.reduce { set1, set2 -> set1.intersect(set2) }
        return mangaCategories.flatten().distinct().subtract(common)
    }

    fun runDownloadActionSelection(action: DownloadAction) {
        val selection = state.value.selection
        val mangas = selection.selectedMangaEntries().map { it.manga }
        when (action) {
            DownloadAction.NEXT_1_ITEM -> downloadUnreadChapters(mangas, 1)
            DownloadAction.NEXT_5_ITEMS -> downloadUnreadChapters(mangas, 5)
            DownloadAction.NEXT_10_ITEMS -> downloadUnreadChapters(mangas, 10)
            DownloadAction.NEXT_25_ITEMS -> downloadUnreadChapters(mangas, 25)
            DownloadAction.UNVIEWED_ITEMS -> downloadUnreadChapters(mangas, null)
        }
        clearSelection()
    }

    /**
     * Queues the amount specified of unread chapters from the list of mangas given.
     *
     * @param mangas the list of manga.
     * @param amount the amount to queue or null to queue all
     */
    private fun downloadUnreadChapters(mangas: List<Manga>, amount: Int?) {
        screenModelScope.launchNonCancellable {
            mangas.forEach { manga ->
                val chapters = getNextChapters.await(manga.id)
                    .fastFilterNot { chapter ->
                        downloadManager.getQueuedDownloadOrNull(chapter.id) != null ||
                            downloadManager.isChapterDownloaded(
                                chapter.name,
                                chapter.scanlator,
                                manga.title,
                                manga.source,
                                mangaId = manga.id,
                                chapterId = chapter.id,
                            )
                    }
                    .let { if (amount != null) it.take(amount) else it }

                downloadManager.downloadChapters(manga, chapters)
            }
        }
    }

    /**
     * Marks mangas' chapters read status.
     */
    fun markReadSelection(read: Boolean) {
        val mangas = state.value.selection.selectedMangaEntries()
        screenModelScope.launchNonCancellable {
            mangas.forEach { manga ->
                setReadStatus.await(
                    manga = manga.manga,
                    read = read,
                )
            }
        }
        clearSelection()
    }

    /**
     * Remove the selected manga.
     *
     * @param mangaList the list of manga to delete.
     * @param deleteFromLibrary whether to delete manga from library.
     * @param deleteChapters whether to delete downloaded chapters.
     */
    fun removeMangas(
        mangaList: List<Manga>,
        deleteFromLibrary: Boolean,
        deleteChapters: Boolean,
        seriesIds: List<Long> = emptyList(),
    ) {
        screenModelScope.launchNonCancellable {
            val mangaToDelete = mangaList.distinctBy { it.id }

            if (deleteFromLibrary) {
                val toDelete = mangaToDelete.map {
                    it.removeCovers(coverCache)
                    MangaUpdate(
                        favorite = false,
                        id = it.id,
                    )
                }
                updateManga.awaitAll(toDelete)
                mangaToDelete.forEach {
                    removeMangaFromSeries.await(it.id)
                }
                seriesIds.forEach {
                    deleteMangaSeries.await(it)
                }
            }

            if (deleteChapters) {
                mangaToDelete.forEach { manga ->
                    val source = sourceManager.get(manga.source) as? HttpSource
                    if (source != null) {
                        downloadManager.deleteManga(manga, source)
                    }
                }
            }
        }
    }

    /**
     * Bulk update categories of manga using old and new common categories.
     *
     * @param mangaList the list of manga to move.
     * @param addCategories the categories to add for all mangas.
     * @param removeCategories the categories to remove in all mangas.
     */
    fun setMangaCategories(
        mangaList: List<Manga>,
        addCategories: List<Long>,
        removeCategories: List<Long>,
    ) {
        screenModelScope.launchNonCancellable {
            mangaList.forEach { manga ->
                // D-M3: read ALL categories, not the visible ones - getCategories here is
                // GetVisibleMangaCategories (hidden=0), and setMangaCategories REPLACES the whole
                // membership set, so every category edit silently dropped hidden memberships.
                val categoryIds = getAllCategories.await(manga.id)
                    .map { it.id }
                    .subtract(removeCategories.toSet())
                    .plus(addCategories)
                    .toList()

                setMangaCategories.await(manga.id, categoryIds)
            }
        }
    }

    // G1: cache the preference-backed states per model - every asState() call registers a
    // permanent collector in screenModelScope, and callers (pager pages, dialogs) used to
    // create fresh instances per recomposition (unbounded leak).
    private val separateDisplayModeState by lazy {
        libraryPreferences.mangaDisplayMode().asState(screenModelScope)
    }
    private val sharedDisplayModeState by lazy {
        libraryPreferences.displayMode().asState(screenModelScope)
    }
    private val portraitColumnsState by lazy {
        libraryPreferences.mangaPortraitColumns().asState(screenModelScope)
    }
    private val landscapeColumnsState by lazy {
        libraryPreferences.mangaLandscapeColumns().asState(screenModelScope)
    }

    fun getDisplayMode(useSeparateDisplayModePerMedia: Boolean): PreferenceMutableState<LibraryDisplayMode> {
        return if (useSeparateDisplayModePerMedia) separateDisplayModeState else sharedDisplayModeState
    }

    fun getColumnsPreferenceForCurrentOrientation(isLandscape: Boolean): PreferenceMutableState<Int> {
        return if (isLandscape) landscapeColumnsState else portraitColumnsState
    }

    suspend fun getRandomLibraryItemForCurrentCategory(): MangaLibraryItem? {
        if (state.value.categories.isEmpty()) return null

        return withIOContext {
            // D-M8: activeCategoryIndex is a persistent pref that can go stale when categories
            // shrink - indexed access crashed with IOOB.
            state.value.categories
                .getOrNull(activeCategoryIndex)
                ?.let { state.value.getLibraryItemsByCategoryId(it.id) }
                ?.randomOrNull()
        }
    }

    fun showSettingsDialog() {
        mutableState.update { it.copy(dialog = Dialog.SettingsSheet) }
    }

    fun openCreateSeries() {
        mutableState.update { it.copy(dialog = Dialog.CreateSeries) }
    }

    fun openAddToSeries() {
        screenModelScope.launch {
            val allSeries = getLibraryMangaSeries.subscribe().first()
            // Empty (zombie) series must not be offered: the grid hides them, so listing them
            // here made the library look like it holds more series than it actually shows.
            val series = allSeries.filter { it.entries.isNotEmpty() }.map { it.series }
            mutableState.update { it.copy(dialog = Dialog.AddToSeries(series)) }
        }
    }

    fun clearSelection() {
        mutableState.update { it.copy(selection = persistentListOf()) }
    }

    fun toggleSelection(item: MangaLibraryItem) {
        mutableState.update { state ->
            val newSelection = state.selection.mutate { list ->
                if (list.fastAny { it.id == item.id }) {
                    list.removeAll { it.id == item.id }
                } else {
                    list.add(item)
                }
            }
            state.copy(selection = newSelection)
        }
    }

    /**
     * Selects all manga between and including the given manga and the last pressed manga from the
     * same visible library group.
     */
    fun toggleRangeSelection(item: MangaLibraryItem) {
        if (item is MangaLibraryItem.Series) {
            toggleSelection(item)
            return
        }
        mutableState.update { state ->
            val newSelection = state.selection.mutate { list ->
                // F5: only the group that actually contains the target can contribute - copying
                // EVERY visible group per long-press-drag event was an O(library) allocation
                // on the main thread.
                val targetGroup = state.library.values
                    .firstOrNull { items -> items.any { it.id == item.id } }
                val visibleGroups = targetGroup
                    ?.let { items -> listOf(items.filterIsInstance<MangaLibraryItem.Single>()) }
                    .orEmpty()
                val newSelections = resolveLibraryRangeSelectionAdditions(
                    selectedItems = list.filterIsInstance<MangaLibraryItem.Single>(),
                    targetItem = item,
                    visibleGroups = visibleGroups,
                    itemId = { it.id },
                )
                list.addAll(newSelections)
            }
            state.copy(selection = newSelection)
        }
    }

    fun selectAll(index: Int) {
        mutableState.update { state ->
            val newSelection = state.selection.mutate { list ->
                val categoryId = state.categories.getOrNull(index)?.id ?: -1
                val selectedIds = state.selectedIds
                state.getLibraryItemsByCategoryId(categoryId)
                    ?.filterIsInstance<MangaLibraryItem.Single>()
                    ?.fastMapNotNull { item -> item.takeUnless { it.id in selectedIds } }
                    ?.let { list.addAll(it) }
            }
            state.copy(selection = newSelection)
        }
    }

    fun deselectAll(index: Int) {
        mutableState.update { state ->
            val categoryId = state.categories.getOrNull(index)?.id ?: return@update state
            val categoryItemIds = state.getLibraryItemsByCategoryId(categoryId)
                ?.mapTo(HashSet()) { it.id }
                ?: return@update state
            val newSelection = state.selection.mutate { list ->
                list.removeAll { it.id in categoryItemIds }
            }
            state.copy(selection = newSelection)
        }
    }

    fun invertSelection(index: Int) {
        mutableState.update { state ->
            // D-M8: guard the stale index (selectAll already uses getOrNull; this sibling did
            // not) - invert from the toolbar crashed with IOOB after categories shrank.
            val categoryId = state.categories.getOrNull(index)?.id ?: return@update state
            val newSelection = state.selection.mutate { list ->
                val items = state.getLibraryItemsByCategoryId(categoryId)
                    ?.filterIsInstance<MangaLibraryItem.Single>()
                    .orEmpty()
                val selectedIds = state.selectedIds
                val (toRemove, toAdd) = items.fastPartition { it.id in selectedIds }
                val toRemoveIds = toRemove.mapTo(HashSet(toRemove.size)) { it.id }
                list.removeAll { it.id in toRemoveIds }
                list.addAll(toAdd)
            }
            state.copy(selection = newSelection)
        }
    }

    fun search(query: String?) {
        mutableState.update { it.copy(searchQuery = query) }
    }

    fun toggleLanguage(language: String) {
        val current = libraryPreferences.filterMangaLanguages().get()
        libraryPreferences.filterMangaLanguages().set(
            if (language in current) current - language else current + language,
        )
    }

    fun setAllLanguages(languages: Set<String>) {
        libraryPreferences.filterMangaLanguages().set(languages)
    }

    fun clearLanguageFilter() {
        libraryPreferences.filterMangaLanguages().set(emptySet())
    }

    fun openChangeCategoryDialog() {
        screenModelScope.launchIO {
            // Create a copy of selected manga
            val mangaList = state.value.selection
                .selectedMangaEntries()
                .map { it.manga }

            // Hide the default category because it has a different behavior than the ones from db.
            val categories = state.value.categories.filter { it.id != 0L }

            // Get indexes of the common categories to preselect.
            val common = getCommonCategories(mangaList)
            // Get indexes of the mix categories to preselect.
            val mix = getMixCategories(mangaList)
            val preselected = categories
                .map {
                    when (it) {
                        in common -> CheckboxState.State.Checked(it)
                        in mix -> CheckboxState.TriState.Exclude(it)
                        else -> CheckboxState.State.None(it)
                    }
                }
                .toImmutableList()
            mutableState.update { it.copy(dialog = Dialog.ChangeCategory(mangaList, preselected)) }
        }
    }

    fun openDeleteMangaDialog() {
        val mangaList = state.value.selection
            .selectedMangaEntries()
            .map { it.manga }
        val seriesIds = state.value.selection
            .filterIsInstance<MangaLibraryItem.Series>()
            .map { it.librarySeries.series.id }
        mutableState.update { it.copy(dialog = Dialog.DeleteManga(mangaList, seriesIds)) }
    }

    fun createSeries(name: String) {
        val selection = state.value.selection
        if (selection.isEmpty()) return

        // D3: capture the ids and clear the selection synchronously - clearing only after the
        // DB inserts left a window where a re-opened dialog passed the guard again and created
        // a duplicate series. D2: non-cancellable so navigation cannot cut the writes in half.
        val mangaIds = selection.selectedMangaEntries().map { it.manga.id }
        clearSelection()
        if (mangaIds.isEmpty()) return
        screenModelScope.launchNonCancellable {
            createMangaSeries.await(name, 0L, mangaIds)
        }
    }

    fun addSelectionToSeries(series: MangaSeries) {
        val selection = state.value.selection
        if (selection.isEmpty()) return

        // D3/D2: see createSeries.
        val mangaIds = selection.selectedMangaEntries().map { it.manga.id }
        clearSelection()
        if (mangaIds.isEmpty()) return
        screenModelScope.launchNonCancellable {
            addMangasToSeries.await(series.id, mangaIds)
        }
    }

    fun togglePinned(item: MangaLibraryItem) {
        setPinned(item, !item.pinned)
    }

    fun setPinned(item: MangaLibraryItem, pinned: Boolean) {
        // D1: non-cancellable - a tab switch mid-write used to silently drop the pin.
        screenModelScope.launchNonCancellable {
            setPinnedInternal(item, pinned)
        }
    }

    fun togglePinned(manga: LibraryManga) {
        setPinned(manga, !manga.pinned)
    }

    fun setPinned(manga: LibraryManga, pinned: Boolean) {
        screenModelScope.launchNonCancellable {
            val item = state.value.library.values
                .flatten()
                .firstOrNull { libraryItem ->
                    when (libraryItem) {
                        is MangaLibraryItem.Single -> libraryItem.libraryManga.id == manga.id
                        is MangaLibraryItem.Series -> libraryItem.librarySeries.entries.any { it.id == manga.id }
                    }
                } ?: return@launchNonCancellable
            setPinnedInternal(item, pinned)
        }
    }

    /**
     * D1: one non-cancellable batch for the bottom-menu pin action - the previous per-item
     * cancellable launches could be cut in half by a tab switch (partial pin application).
     */
    fun setPinnedSelection(pinned: Boolean) {
        val items = state.value.selection.toList()
        if (items.isEmpty()) return
        screenModelScope.launchNonCancellable {
            items.forEach { setPinnedInternal(it, pinned) }
        }
    }

    private suspend fun setPinnedInternal(item: MangaLibraryItem, pinned: Boolean) {
        when (item) {
            is MangaLibraryItem.Single -> updateManga.await(
                MangaUpdate(
                    id = item.libraryManga.id,
                    pinned = pinned,
                ),
            )
            is MangaLibraryItem.Series -> updateMangaSeries.await(
                item.librarySeries.series.copy(
                    pinned = pinned,
                ),
            )
        }
    }

    fun closeDialog() {
        mutableState.update { it.copy(dialog = null) }
    }

    sealed interface Dialog {
        data object SettingsSheet : Dialog
        data class ChangeCategory(
            val manga: List<Manga>,
            val initialSelection: ImmutableList<CheckboxState<Category>>,
        ) : Dialog
        data class DeleteManga(val manga: List<Manga>, val seriesIds: List<Long> = emptyList()) : Dialog
        data object CreateSeries : Dialog
        data class AddToSeries(val series: List<MangaSeries>) : Dialog
    }

    private data class MangaBaseLibraryResult(
        val groupType: Int,
        val hasActiveFilters: Boolean,
        val libraryLanguages: List<String>,
        val library: MangaLibraryMap,
    )

    @Immutable
    private data class ItemPreferences(
        val downloadBadge: Boolean,
        val unreadBadge: Boolean,
        val localBadge: Boolean,
        val languageBadge: Boolean,
        val skipOutsideReleasePeriod: Boolean,

        val globalFilterDownloaded: Boolean,
        val filterDownloaded: TriState,
        val filterUnread: TriState,
        val filterStarted: TriState,
        val filterBookmarked: TriState,
        val filterCompleted: TriState,
        val filterIntervalCustom: TriState,
        val filterLanguages: Set<String> = emptySet(),
    )

    @Immutable
    data class State(
        val isLoading: Boolean = true,
        val library: MangaLibraryMap = persistentMapOf(),
        val searchQuery: String? = null,
        val selection: PersistentList<MangaLibraryItem> = persistentListOf(),
        val hasActiveFilters: Boolean = false,
        val languageFilter: Set<String> = emptySet(),
        val libraryLanguages: List<String> = emptyList(),
        val libraryCount: Int = 0,
        val showCategoryTabs: Boolean = false,
        val showMangaCount: Boolean = false,
        val showMangaContinueButton: Boolean = false,
        val groupType: Int = LibraryGroup.BY_DEFAULT,
        val dialog: Dialog? = null,
    ) {
        val categories = library.keys.toList()
        private val pages = library.values.toList()

        val items: List<MangaLibraryItem> by lazy { pages.flatten() }

        val rawItems: List<MangaLibraryItem>
            get() = items

        // F2: libraryCount is a pipeline-computed field now (see the second combine) - the
        // per-State lazy recomputed flatten+distinctBy over the whole library on MAIN for
        // every selection/keystroke state copy that read isLibraryEmpty or the toolbar count.
        val isLibraryEmpty: Boolean
            get() = libraryCount == 0

        val selectionMode = selection.isNotEmpty()

        val selectedIds: ImmutableSet<Long> by lazy {
            persistentSetOf<Long>().mutate { ids ->
                selection.forEach { ids.add(it.id) }
            }
        }

        fun getLibraryItemsByCategoryId(categoryId: Long): List<MangaLibraryItem>? {
            val index = categories.indexOfFirst { it.id == categoryId }
            return pages.getOrNull(index)
        }

        fun getLibraryItemsByPage(page: Int): List<MangaLibraryItem> {
            return pages.getOrNull(page).orEmpty()
        }

        fun getMangaCountForCategory(category: Category): Int? {
            return if (showMangaCount || !searchQuery.isNullOrEmpty()) library[category]?.size else null
        }

        fun getToolbarTitle(
            defaultTitle: String,
            defaultCategoryTitle: String,
            page: Int,
        ): LibraryToolbarTitle {
            val category = categories.getOrNull(page) ?: return LibraryToolbarTitle(defaultTitle)
            val categoryName = category.let {
                if (it.isSystemCategory) defaultCategoryTitle else it.name
            }
            val title = if (showCategoryTabs) defaultTitle else categoryName
            val count = when {
                !showMangaCount -> null
                !showCategoryTabs -> getMangaCountForCategory(category)
                // Whole library count
                else -> libraryCount
            }

            return LibraryToolbarTitle(title, count)
        }
    }
}

private fun List<MangaLibraryItem>.selectedMangaEntries(): List<LibraryManga> {
    return asSequence()
        .flatMap { item ->
            when (item) {
                is MangaLibraryItem.Single -> sequenceOf(item.libraryManga)
                is MangaLibraryItem.Series -> item.librarySeries.entries.asSequence()
            }
        }
        .distinctBy { it.id }
        .toList()
}
