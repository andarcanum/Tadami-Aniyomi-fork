package eu.kanade.tachiyomi.ui.browse.novel.source.browse

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.cachedIn
import androidx.paging.filter
import androidx.paging.map
import cafe.adriel.voyager.core.model.StateScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import eu.kanade.core.preference.asState
import eu.kanade.domain.entries.novel.interactor.UpdateNovel
import eu.kanade.domain.entries.novel.model.toDomainNovel
import eu.kanade.domain.source.novel.interactor.GetNovelIncognitoState
import eu.kanade.presentation.util.ioCoroutineScope
import eu.kanade.tachiyomi.extension.novel.runtime.hasVisiblePluginSettings
import eu.kanade.tachiyomi.network.NetworkHelper
import eu.kanade.tachiyomi.novelsource.ConfigurableNovelSource
import eu.kanade.tachiyomi.novelsource.NovelCatalogueSource
import eu.kanade.tachiyomi.novelsource.model.NovelFilter
import eu.kanade.tachiyomi.novelsource.model.NovelFilterList
import eu.kanade.tachiyomi.novelsource.model.SNovel
import eu.kanade.tachiyomi.novelsource.online.NovelHttpSource
import eu.kanade.tachiyomi.source.novel.NovelSiteSource
import eu.kanade.tachiyomi.ui.browse.search.SavedSearchFilterSerializer
import eu.kanade.tachiyomi.util.removeCovers
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import tachiyomi.core.common.preference.CheckboxState
import tachiyomi.core.common.preference.mapAsCheckboxState
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.data.achievement.handler.AchievementHandler
import tachiyomi.domain.achievement.model.AchievementEvent
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.category.novel.interactor.GetNovelCategories
import tachiyomi.domain.category.novel.interactor.SetNovelCategories
import tachiyomi.domain.entries.novel.interactor.GetDuplicateLibraryNovel
import tachiyomi.domain.entries.novel.interactor.GetNovel
import tachiyomi.domain.entries.novel.interactor.GetNovelByUrlAndSourceId
import tachiyomi.domain.entries.novel.interactor.GetNovelFavorites
import tachiyomi.domain.entries.novel.interactor.NetworkToLocalNovel
import tachiyomi.domain.entries.novel.model.Novel
import tachiyomi.domain.entries.novel.model.NovelUpdate
import tachiyomi.domain.items.novelchapter.interactor.SetNovelDefaultChapterFlags
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.source.interactor.DeleteSavedSearchById
import tachiyomi.domain.source.interactor.GetSavedSearchById
import tachiyomi.domain.source.interactor.GetSavedSearchBySourceId
import tachiyomi.domain.source.interactor.InsertSavedSearch
import tachiyomi.domain.source.model.SavedSearch
import tachiyomi.domain.source.model.SourceType
import tachiyomi.domain.source.novel.interactor.GetRemoteNovel
import tachiyomi.domain.source.novel.service.NovelSourceManager
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.time.Instant

internal fun copyNovelFilterState(source: NovelFilterList, destination: NovelFilterList) {
    copyNovelFilterState(source.toList(), destination.toList())
}

private fun copyNovelFilterState(source: List<NovelFilter<*>>, destination: List<NovelFilter<*>>) {
    val matchedIndices = mutableSetOf<Int>()
    source.forEach { sourceFilter ->
        val destinationIndex = destination
            .asSequence()
            .withIndex()
            .firstOrNull { (index, destinationFilter) ->
                index !in matchedIndices && sourceFilter.isStateCompatibleWith(destinationFilter)
            }
            ?.index
            ?: return@forEach
        sourceFilter.copyStateTo(destination[destinationIndex])
        matchedIndices.add(destinationIndex)
    }
}

private fun NovelFilter<*>.isStateCompatibleWith(other: NovelFilter<*>): Boolean {
    if (name != other.name) return false
    return when (this) {
        is NovelFilter.CheckBox -> other is NovelFilter.CheckBox
        is NovelFilter.Switch -> other is NovelFilter.Switch
        is NovelFilter.XCheckBox -> other is NovelFilter.XCheckBox || other is NovelFilter.TriState
        is NovelFilter.TriState -> other is NovelFilter.TriState
        is NovelFilter.Text -> other is NovelFilter.Text
        is NovelFilter.Select<*> -> other is NovelFilter.Select<*>
        is NovelFilter.Sort -> other is NovelFilter.Sort
        is NovelFilter.Group<*> -> other is NovelFilter.Group<*>
        is NovelFilter.Header -> other is NovelFilter.Header
        is NovelFilter.Separator -> other is NovelFilter.Separator
    }
}

@Suppress("UNCHECKED_CAST")
private fun NovelFilter<*>.copyStateTo(destination: NovelFilter<*>) {
    when {
        this is NovelFilter.CheckBox && destination is NovelFilter.CheckBox -> destination.state = state
        this is NovelFilter.Switch && destination is NovelFilter.Switch -> destination.state = state
        this is NovelFilter.TriState && destination is NovelFilter.TriState -> destination.state = state
        this is NovelFilter.Text && destination is NovelFilter.Text -> destination.state = state
        this is NovelFilter.Select<*> && destination is NovelFilter.Select<*> -> destination.state = state
        this is NovelFilter.Sort && destination is NovelFilter.Sort -> destination.state = state
        this is NovelFilter.Group<*> && destination is NovelFilter.Group<*> -> {
            val sourceChildren = state.filterIsInstance<NovelFilter<*>>()
            val destinationChildren = destination.state.filterIsInstance<NovelFilter<*>>()
            copyNovelFilterState(sourceChildren, destinationChildren)
        }
    }
}

internal fun BrowseNovelSourceScreenModel.Listing.withAppliedNovelFilters(
    filters: NovelFilterList,
): BrowseNovelSourceScreenModel.Listing.Search {
    return when (this) {
        is BrowseNovelSourceScreenModel.Listing.Search -> copy(filters = filters)
        else -> BrowseNovelSourceScreenModel.Listing.Search(query = null, filters = filters)
    }
}

class BrowseNovelSourceScreenModel(
    private val sourceId: Long,
    listingQuery: String?,
    private val savedSearchId: Long? = null,
    sourceManager: NovelSourceManager = Injekt.get(),
    getRemoteNovel: GetRemoteNovel = Injekt.get(),
    sourcePreferences: eu.kanade.domain.source.service.SourcePreferences = Injekt.get(),
    private val getIncognitoState: GetNovelIncognitoState = Injekt.get(),
    private val getNovelByUrlAndSourceId: GetNovelByUrlAndSourceId = Injekt.get(),
    private val getNovelInteractor: GetNovel? = null,
    private val networkToLocalNovel: NetworkToLocalNovel = Injekt.get(),
    private val updateNovel: UpdateNovel? = null,
    private val libraryPrefs: LibraryPreferences? = null,
    private val getNovelFavoritesInteractor: GetNovelFavorites? = null,
    private val getNovelCategoriesInteractor: GetNovelCategories? = null,
    private val setNovelCategoriesInteractor: SetNovelCategories? = null,
    private val setNovelDefaultChapterFlagsInteractor: SetNovelDefaultChapterFlags? = null,
    private val getSavedSearchByIdInteractor: GetSavedSearchById? = null,
    private val getSavedSearchBySourceIdInteractor: GetSavedSearchBySourceId? = null,
    private val insertSavedSearchInteractor: InsertSavedSearch? = null,
    private val deleteSavedSearchByIdInteractor: DeleteSavedSearchById? = null,
    private val achievementHandler: AchievementHandler = Injekt.get(),
    private val networkHelper: NetworkHelper? = runCatching { Injekt.get<NetworkHelper>() }.getOrNull(),
) : StateScreenModel<BrowseNovelSourceScreenModel.State>(State(Listing.valueOf(listingQuery))) {

    var displayMode by sourcePreferences.sourceDisplayMode().asState(screenModelScope)

    // BRN-2: written from IO (loadSourceFilters), read on main (search heuristic).
    @Volatile
    private var defaultFiltersSerialized: String? = null

    val source = sourceManager.getOrStub(sourceId)

    init {
        prewarmSourceDns()
        if (source is NovelCatalogueSource) {
            mutableState.update {
                val query = (it.listing as? Listing.Search)?.query

                it.copy(
                    toolbarQuery = query,
                )
            }
        }

        if (!getIncognitoState.await(source.id)) {
            sourcePreferences.lastUsedNovelSource().set(source.id)
        }

        loadSavedSearches()

        mutableState.update {
            it.copy(isSourceConfigurable = source is ConfigurableNovelSource || source.hasVisiblePluginSettings())
        }

        if (savedSearchId == null && source is NovelCatalogueSource) {
            screenModelScope.launch {
                val initialFilters = loadSourceFilters()
                mutableState.update { current ->
                    val currentListing = current.listing
                    val updatedListing = when {
                        currentListing is Listing.Search && currentListing.filters.isEmpty() -> {
                            val q = currentListing.query
                            if (!q.isNullOrBlank()) {
                                // Try to match genre name in source filters
                                var genreFound = false
                                filter@ for (sourceFilter in initialFilters) {
                                    if (sourceFilter is NovelFilter.Group<*>) {
                                        for (filter in sourceFilter.state) {
                                            if (filter is NovelFilter<*> && filter.name.equals(q, true)) {
                                                when (filter) {
                                                    is NovelFilter.TriState ->
                                                        filter.state =
                                                            NovelFilter.TriState.STATE_INCLUDE
                                                    is NovelFilter.CheckBox -> filter.state = true
                                                    is NovelFilter.XCheckBox ->
                                                        filter.state =
                                                            NovelFilter.XCheckBox.STATE_INCLUDE
                                                    else -> {}
                                                }
                                                genreFound = true
                                                break@filter
                                            }
                                        }
                                    } else if (sourceFilter is NovelFilter.Select<*>) {
                                        val idx = sourceFilter.values.filterIsInstance<String>()
                                            .indexOfFirst { it.equals(q, true) }
                                        if (idx != -1) {
                                            sourceFilter.state = idx
                                            genreFound = true
                                            break
                                        }
                                    }
                                }
                                if (genreFound) {
                                    currentListing.copy(query = null, filters = initialFilters)
                                } else {
                                    currentListing.copy(filters = initialFilters)
                                }
                            } else {
                                currentListing.copy(filters = initialFilters)
                            }
                        }
                        else -> current.listing
                    }
                    current.copy(
                        listing = updatedListing,
                        filters = if (current.filters.isEmpty()) initialFilters else current.filters,
                        filtersLoaded = true,
                        toolbarQuery = (updatedListing as? Listing.Search)?.query,
                    )
                }
            }
        }

        if (savedSearchId != null && source is NovelCatalogueSource) {
            screenModelScope.launch {
                val getSavedSearchById = resolveGetSavedSearchById() ?: return@launch
                val savedSearch = getSavedSearchById.await(savedSearchId) ?: return@launch
                val baseFilters = loadSourceFilters()
                val filtersJson = savedSearch.filtersJson
                if (filtersJson != null) {
                    SavedSearchFilterSerializer.deserialize(filtersJson, baseFilters)
                }
                mutableState.update {
                    it.copy(
                        listing = Listing.Search(savedSearch.sanitizedQuery(), baseFilters),
                        filters = baseFilters,
                        toolbarQuery = savedSearch.sanitizedQuery(),
                        filterVersion = it.filterVersion + 1,
                        filtersLoaded = true,
                    )
                }
            }
        }
    }

    private fun prewarmSourceDns() {
        runCatching {
            val rawUrl = (source as? NovelHttpSource)?.baseUrl?.takeIf { it.isNotBlank() }
                ?: (source as? NovelSiteSource)?.siteUrl
            val host = rawUrl?.trim()?.toHttpUrlOrNull()?.host
            if (host != null) {
                networkHelper?.smartDns?.preResolveAsync(host)
            }
        }
    }

    private suspend fun loadSourceFilters(): NovelFilterList {
        val filters = runCatching {
            withContext(ioCoroutineScope.coroutineContext) {
                (source as NovelCatalogueSource).getFilterList()
            }
        }.getOrElse { NovelFilterList() }
        defaultFiltersSerialized = serializeFilters(filters)
        return filters
    }

    private fun serializeFilters(filters: NovelFilterList): String? {
        return runCatching { SavedSearchFilterSerializer.serialize(filters) }.getOrNull()
    }

    fun loadSavedSearches() {
        screenModelScope.launch {
            val getSavedSearchBySourceId = resolveGetSavedSearchBySourceId() ?: return@launch
            val searches = getSavedSearchBySourceId.await(sourceId, SourceType.NOVEL)
            val currentActiveId = mutableState.value.savedSearches.find { it.second }?.first?.id
            mutableState.update {
                it.copy(
                    savedSearches = searches.map { search ->
                        search to (search.id == currentActiveId)
                    }.toImmutableList(),
                )
            }
        }
    }

    fun openSaveSearchDialog() {
        mutableState.update { it.copy(dialog = Dialog.CreateSavedSearch) }
    }

    fun saveSearch(name: String) {
        screenModelScope.launch {
            val insertSavedSearch = resolveInsertSavedSearch() ?: return@launch
            val state = mutableState.value
            val filtersJson = SavedSearchFilterSerializer.serialize(state.filters)
            val savedSearch = SavedSearch(
                id = -1,
                source = sourceId,
                sourceType = SourceType.NOVEL,
                name = name,
                // BRN-10b/BRM-2: never persist the Popular/Latest SENTINEL query strings (see
                // the manga SM comment) - null keeps the filters-only semantics.
                query = state.listing.query?.takeUnless { q ->
                    q == GetRemoteNovel.QUERY_POPULAR || q == GetRemoteNovel.QUERY_LATEST
                },
                filtersJson = filtersJson,
            )
            insertSavedSearch.await(savedSearch)
            dismissDialog()
            loadSavedSearches()
        }
    }

    /** BRN-10b: legacy rows may still hold sentinel strings - map them to "no query". */
    private fun SavedSearch.sanitizedQuery(): String? = query?.takeUnless { q ->
        q == GetRemoteNovel.QUERY_POPULAR || q == GetRemoteNovel.QUERY_LATEST
    }

    fun deleteSearch(savedSearch: SavedSearch) {
        screenModelScope.launch {
            val deleteSavedSearchById = resolveDeleteSavedSearchById() ?: return@launch
            deleteSavedSearchById.await(savedSearch.id)
            loadSavedSearches()
            dismissDialog()
        }
    }

    fun openSavedSearch(savedSearch: SavedSearch) {
        if (source !is NovelCatalogueSource) return
        screenModelScope.launch {
            val baseFilters = loadSourceFilters()
            val filtersJson = savedSearch.filtersJson
            if (filtersJson != null) {
                SavedSearchFilterSerializer.deserialize(filtersJson, baseFilters)
            }
            mutableState.update {
                it.copy(
                    listing = Listing.Search(savedSearch.sanitizedQuery(), baseFilters),
                    filters = baseFilters,
                    toolbarQuery = savedSearch.sanitizedQuery(),
                    filterVersion = it.filterVersion + 1,
                    filtersLoaded = true,
                    savedSearches = it.savedSearches.map { (s, _) -> s to (s.id == savedSearch.id) }.toImmutableList(),
                )
            }
        }
    }

    fun dismissDialog() {
        setDialog(null)
    }

    // BRN-16/РЕШ-B5: the autoFavoriteLocalNovels field was read once and never used (removed).

    val favoriteNovelUrls = resolveGetNovelFavorites()?.subscribe(sourceId)
        ?.map { list -> list.mapTo(HashSet(list.size)) { it.url } }
        ?.distinctUntilChanged()
        ?.stateIn(screenModelScope, SharingStarted.Lazily, emptySet())
        ?: MutableStateFlow(emptySet())

    val novelPagerFlowFlow = state
        .map { state ->
            val listing = state.listing
            PagingRequest(
                query = listing.query.orEmpty(),
                isSearch = listing is Listing.Search,
                filterVersion = state.filterVersion,
                filters = state.filters,
            )
        }
        .distinctUntilChanged { old, new ->
            old.query == new.query &&
                old.isSearch == new.isSearch &&
                old.filterVersion == new.filterVersion
        }
        .map { request ->
            Pager(
                PagingConfig(
                    pageSize = 25,
                    initialLoadSize = 25,
                    prefetchDistance = 3,
                ),
            ) {
                getRemoteNovel.subscribe(sourceId, request.query, request.filters)
            }.flow
                .cachedIn(ioCoroutineScope)
                .combine(favoriteNovelUrls) { pagingData, favorites ->
                    pagingData.map { novel ->
                        val isFavorite = novel.url in favorites
                        if (novel.favorite != isFavorite) {
                            novel.copy(favorite = isFavorite)
                        } else {
                            novel
                        }
                    }
                }
                .map { pagingData ->
                    // BRN-7 (РЕШ-10 port): the pref was snapshotted once in the constructor -
                    // toggling the setting did not affect the open browse screen. Read it live
                    // per emission (manga etalon).
                    if (sourcePreferences.hideInNovelLibraryItems().get()) {
                        pagingData.filter { !it.favorite }
                    } else {
                        pagingData
                    }
                }
                .cachedIn(ioCoroutineScope)
        }
        .stateIn(ioCoroutineScope, SharingStarted.Lazily, emptyFlow())

    fun resetFilters() {
        if (source !is NovelCatalogueSource) return

        screenModelScope.launch {
            val resetFilters = loadSourceFilters()

            mutableState.update { state ->
                state.copy(
                    filters = resetFilters,
                    filtersLoaded = true,
                    // BRN-4: bump filterVersion - the pager flow's distinctUntilChanged does not
                    // compare filters, so a chip switch (async resetFilters + sync setListing
                    // with the same query) used to keep the OLD Pager running with the stale
                    // user filters instead of re-triggering with the reset ones.
                    filterVersion = state.filterVersion + 1,
                )
            }
        }
    }

    fun setListing(listing: Listing) {
        mutableState.update { it.copy(listing = listing, toolbarQuery = null) }
    }

    // РЕШ-9 (novel mirror): the filter sheet mutates the same FilterList instance the state
    // holds, so the self-comparison was always equal and browse never tracked FILTER.
    private var appliedFiltersSnapshot: String? = null

    fun setFilters(filters: NovelFilterList) {
        if (source !is NovelCatalogueSource) return

        val newSnapshot = runCatching { SavedSearchFilterSerializer.serialize(filters) }.getOrNull()
        val changed = newSnapshot != appliedFiltersSnapshot
        appliedFiltersSnapshot = newSnapshot

        mutableState.update { current ->
            val updatedFilters = if (current.listing == Listing.Latest && filters !== current.filters) {
                current.filters.also { copyNovelFilterState(filters, it) }
            } else {
                filters
            }
            current.copy(filters = updatedFilters)
        }
        if (changed) {
            achievementHandler.trackFeatureUsed(AchievementEvent.Feature.FILTER)
        }
    }

    fun search(query: String? = null, filters: NovelFilterList? = null) {
        if (source !is NovelCatalogueSource) return

        val currentState = state.value
        val updatedFilters = filters ?: currentState.filters
        val input = currentState.listing as? Listing.Search
            ?: Listing.Search(query = null, filters = updatedFilters)

        val q = query ?: input.query
        if (!q.isNullOrBlank()) {
            val f = filters ?: input.filters
            // BRN-2: getFilterList() used to run SYNCHRONOUSLY on the caller thread here (toolbar
            // IME / queryEvent paths = main) while every other call site treats it as IO-bound
            // (loadSourceFilters) - a plugin doing IO there meant NetworkOnMainThreadException/
            // ANR. It only feeds the achievement heuristic: warm the baseline on IO instead and
            // fall back to "filters non-empty" until it is ready.
            if (defaultFiltersSerialized == null) {
                screenModelScope.launchIO { loadSourceFilters() }
            }
            val baseline = defaultFiltersSerialized
            val hasActiveFilters = if (baseline != null) {
                serializeFilters(f)?.let { it != baseline } ?: f.isNotEmpty()
            } else {
                f.isNotEmpty()
            }
            if (hasActiveFilters) {
                achievementHandler.trackFeatureUsed(AchievementEvent.Feature.ADVANCED_SEARCH)
            } else {
                achievementHandler.trackFeatureUsed(AchievementEvent.Feature.SEARCH)
            }
        }

        mutableState.update {
            it.copy(
                listing = input.copy(
                    query = query ?: input.query,
                    filters = updatedFilters,
                ),
                filters = updatedFilters,
                toolbarQuery = query ?: input.query,
            )
        }
    }

    private var initialGenreSearchPerformed = false

    fun initGenreSearch(genre: String?, genres: List<String>?) {
        if (initialGenreSearchPerformed) return
        if (genre == null && genres.isNullOrEmpty()) return
        initialGenreSearchPerformed = true
        genre?.let { searchGenre(it) }
        genres?.let { searchGenres(it) }
    }

    fun searchGenre(genreName: String) {
        if (source !is NovelCatalogueSource) return

        screenModelScope.launch {
            val defaultFilters = loadSourceFilters()
            var genreExists = false

            filter@ for (sourceFilter in defaultFilters) {
                if (sourceFilter is NovelFilter.Group<*>) {
                    for (filter in sourceFilter.state) {
                        if (filter is NovelFilter<*> && filter.name.equals(genreName, true)) {
                            when (filter) {
                                is NovelFilter.TriState -> filter.state = NovelFilter.TriState.STATE_INCLUDE
                                is NovelFilter.CheckBox -> filter.state = true
                                is NovelFilter.XCheckBox -> filter.state = NovelFilter.XCheckBox.STATE_INCLUDE
                                else -> {}
                            }
                            genreExists = true
                            break@filter
                        }
                    }
                } else if (sourceFilter is NovelFilter.Select<*>) {
                    val index = sourceFilter.values.filterIsInstance<String>()
                        .indexOfFirst { it.equals(genreName, true) }

                    if (index != -1) {
                        sourceFilter.state = index
                        genreExists = true
                        break
                    }
                }
            }

            mutableState.update {
                val listing = if (genreExists) {
                    Listing.Search(query = null, filters = defaultFilters)
                } else {
                    Listing.Search(query = genreName, filters = defaultFilters)
                }
                it.copy(
                    filters = defaultFilters,
                    listing = listing,
                    toolbarQuery = listing.query,
                    // Without the bump a second genre search produced an identical-looking state
                    // and the results list never re-ran (UI keys the fetch on filterVersion).
                    filterVersion = it.filterVersion + 1,
                )
            }
        }
    }

    fun searchGenres(genres: List<String>) {
        if (source !is NovelCatalogueSource || genres.isEmpty()) return

        screenModelScope.launch {
            val defaultFilters = loadSourceFilters()
            var anyExists = false

            for (genreName in genres) {
                filter@ for (sourceFilter in defaultFilters) {
                    if (sourceFilter is NovelFilter.Group<*>) {
                        for (filter in sourceFilter.state) {
                            if (filter is NovelFilter<*> && filter.name.equals(genreName, true)) {
                                when (filter) {
                                    is NovelFilter.TriState -> filter.state = NovelFilter.TriState.STATE_INCLUDE
                                    is NovelFilter.CheckBox -> filter.state = true
                                    is NovelFilter.XCheckBox -> filter.state = NovelFilter.XCheckBox.STATE_INCLUDE
                                    else -> {}
                                }
                                anyExists = true
                                break@filter
                            }
                        }
                    } else if (sourceFilter is NovelFilter.Select<*>) {
                        val index = sourceFilter.values.filterIsInstance<String>()
                            .indexOfFirst { it.equals(genreName, true) }
                        if (index != -1) {
                            sourceFilter.state = index
                            anyExists = true
                            break@filter
                        }
                    }
                }
            }

            mutableState.update {
                val listing = if (anyExists) {
                    Listing.Search(query = null, filters = defaultFilters)
                } else {
                    // BRN-8 (B4 port): the fallback used only the FIRST genre, silently
                    // dropping the rest; search with all of them (manga etalon :518-520).
                    Listing.Search(query = genres.joinToString(" "), filters = defaultFilters)
                }
                it.copy(
                    filters = defaultFilters,
                    listing = listing,
                    toolbarQuery = listing.query,
                    // Same re-run guarantee as searchGenre.
                    filterVersion = it.filterVersion + 1,
                )
            }
        }
    }

    fun applyFilters() {
        if (source !is NovelCatalogueSource) return
        mutableState.update { state ->
            val appliedFilters = state.filters
            val updatedListing = state.listing.withAppliedNovelFilters(appliedFilters)
            state.copy(
                listing = updatedListing,
                filters = appliedFilters,
                toolbarQuery = updatedListing.query,
                filterVersion = state.filterVersion + 1,
            )
        }
    }

    fun openFilterSheet() {
        if (source !is NovelCatalogueSource) return
        setDialog(Dialog.Filter)
    }

    fun setDialog(dialog: Dialog?) {
        mutableState.update { it.copy(dialog = dialog) }
    }

    fun setToolbarQuery(query: String?) {
        mutableState.update { it.copy(toolbarQuery = query) }
    }

    suspend fun getLocalNovel(novel: SNovel): Novel {
        return networkToLocalNovel.await(novel.toDomainNovel(source.id))
    }

    suspend fun openNovel(novel: SNovel): Long {
        return getLocalNovel(novel).id
    }

    suspend fun addNovelToLibrary(novel: SNovel): Boolean {
        val localNovel = getLocalNovel(novel)
        if (localNovel.favorite) return false

        val updateNovelInteractor = resolveUpdateNovel()
            ?: return false

        return updateNovelInteractor.await(
            NovelUpdate(
                id = localNovel.id,
                favorite = true,
                dateAdded = Instant.now().toEpochMilli(),
            ),
        )
    }

    fun changeNovelFavorite(novel: Novel) {
        screenModelScope.launch {
            val updateNovelInteractor = resolveUpdateNovel() ?: return@launch

            val toggled = !novel.favorite
            // BRN-12: removing from the library left the covers in the cache forever
            // (manga/anime browse SMs call removeCovers - orphaned custom covers piled up
            // on disk with every unfavorite).
            val updated = if (!toggled) novel.removeCovers() else novel
            val added = updateNovelInteractor.await(
                NovelUpdate(
                    id = novel.id,
                    favorite = toggled,
                    dateAdded = if (toggled) Instant.now().toEpochMilli() else 0L,
                    coverLastModified = updated.coverLastModified.takeIf { it != novel.coverLastModified },
                ),
            )

            if (added && toggled) {
                resolveSetNovelDefaultChapterFlags()?.await(novel)
            }
        }
    }

    fun addFavorite(novel: Novel) {
        screenModelScope.launch {
            val prefs = resolveLibraryPreferences() ?: run {
                changeNovelFavorite(novel)
                return@launch
            }
            val categoriesInteractor = resolveGetNovelCategories() ?: run {
                changeNovelFavorite(novel)
                return@launch
            }

            val categories = getCategories(categoriesInteractor)
            val defaultCategoryId = prefs.defaultNovelCategory().get().toLong()
            val defaultCategory = categories.find { it.id == defaultCategoryId }

            when {
                defaultCategory != null -> {
                    moveNovelToCategories(novel, defaultCategory)
                    changeNovelFavorite(novel)
                }
                defaultCategoryId == 0L || categories.isEmpty() -> {
                    moveNovelToCategories(novel)
                    changeNovelFavorite(novel)
                }
                else -> {
                    val preselectedIds = categoriesInteractor.await(novel.id).map { it.id }
                    setDialog(
                        Dialog.ChangeNovelCategory(
                            novel = novel,
                            initialSelection = categories
                                .mapAsCheckboxState { it.id in preselectedIds }
                                .toImmutableList(),
                        ),
                    )
                }
            }
        }
    }

    suspend fun getDuplicateLibraryNovel(novel: Novel): Novel? {
        // BRN-11: targeted DB query (manga/anime etalon GetDuplicateLibraryManga) - the
        // full-favorites in-memory scan was O(library) on every long-press.
        resolveGetDuplicateLibraryNovel()?.let { interactor ->
            return interactor.await(novel).firstOrNull()
        }
        val favoritesInteractor = resolveGetNovelFavorites() ?: return null
        return favoritesInteractor.await()
            .firstOrNull { duplicate ->
                duplicate.id != novel.id &&
                    duplicate.title.equals(novel.title, ignoreCase = true)
            }
    }

    private fun resolveGetDuplicateLibraryNovel(): GetDuplicateLibraryNovel? {
        return runCatching { Injekt.get<GetDuplicateLibraryNovel>() }.getOrNull()
    }

    private suspend fun getCategories(
        interactor: GetNovelCategories,
    ): List<Category> {
        return interactor.await()
            .map {
                Category(
                    id = it.id,
                    name = it.name,
                    order = it.order,
                    flags = it.flags,
                    hidden = it.hidden,
                    hiddenFromHomeHub = false,
                )
            }
            .filterNot(Category::isSystemCategory)
    }

    private fun moveNovelToCategories(novel: Novel, vararg categories: Category) {
        moveNovelToCategories(novel, categories.filter { it.id != 0L }.map { it.id })
    }

    fun moveNovelToCategories(novel: Novel, categoryIds: List<Long>) {
        val setCategoriesInteractor = resolveSetNovelCategories() ?: return
        screenModelScope.launchIO {
            setCategoriesInteractor.await(
                novelId = novel.id,
                categoryIds = categoryIds.toList(),
            )
        }
    }

    private fun resolveUpdateNovel(): UpdateNovel? {
        return updateNovel
            ?: runCatching { Injekt.get<UpdateNovel>() }.getOrNull()
    }

    private fun resolveLibraryPreferences(): LibraryPreferences? {
        return libraryPrefs
            ?: runCatching { Injekt.get<LibraryPreferences>() }.getOrNull()
    }

    private fun resolveGetNovelFavorites(): GetNovelFavorites? {
        return getNovelFavoritesInteractor
            ?: runCatching { Injekt.get<GetNovelFavorites>() }.getOrNull()
    }

    private fun resolveGetNovelCategories(): GetNovelCategories? {
        return getNovelCategoriesInteractor
            ?: runCatching { Injekt.get<GetNovelCategories>() }.getOrNull()
    }

    private fun resolveSetNovelCategories(): SetNovelCategories? {
        return setNovelCategoriesInteractor
            ?: runCatching { Injekt.get<SetNovelCategories>() }.getOrNull()
    }

    private fun resolveSetNovelDefaultChapterFlags(): SetNovelDefaultChapterFlags? {
        return setNovelDefaultChapterFlagsInteractor
            ?: runCatching { Injekt.get<SetNovelDefaultChapterFlags>() }.getOrNull()
    }

    private fun resolveGetNovel(): GetNovel? {
        return getNovelInteractor
            ?: runCatching { Injekt.get<GetNovel>() }.getOrNull()
    }

    private fun resolveGetSavedSearchById(): GetSavedSearchById? {
        return getSavedSearchByIdInteractor
            ?: runCatching { Injekt.get<GetSavedSearchById>() }.getOrNull()
    }

    private fun resolveGetSavedSearchBySourceId(): GetSavedSearchBySourceId? {
        return getSavedSearchBySourceIdInteractor
            ?: runCatching { Injekt.get<GetSavedSearchBySourceId>() }.getOrNull()
    }

    private fun resolveInsertSavedSearch(): InsertSavedSearch? {
        return insertSavedSearchInteractor
            ?: runCatching { Injekt.get<InsertSavedSearch>() }.getOrNull()
    }

    private fun resolveDeleteSavedSearchById(): DeleteSavedSearchById? {
        return deleteSavedSearchByIdInteractor
            ?: runCatching { Injekt.get<DeleteSavedSearchById>() }.getOrNull()
    }

    sealed class Listing(open val query: String?, open val filters: NovelFilterList) {
        data object Popular : Listing(
            query = GetRemoteNovel.QUERY_POPULAR,
            filters = NovelFilterList(),
        )
        data object Latest : Listing(
            query = GetRemoteNovel.QUERY_LATEST,
            filters = NovelFilterList(),
        )
        data class Search(override val query: String?, override val filters: NovelFilterList) : Listing(
            query = query,
            filters = filters,
        )

        companion object {
            fun valueOf(query: String?): Listing {
                return when (query) {
                    null -> Popular
                    GetRemoteNovel.QUERY_POPULAR -> Popular
                    GetRemoteNovel.QUERY_LATEST -> Latest
                    else -> Search(query = query, filters = NovelFilterList())
                }
            }
        }
    }

    sealed interface Dialog {
        data object Filter : Dialog
        data object CreateSavedSearch : Dialog
        data class DeleteSavedSearch(val savedSearch: SavedSearch) : Dialog
        data class RemoveNovel(val novel: Novel) : Dialog
        data class AddDuplicateNovel(val novel: Novel, val duplicate: Novel) : Dialog
        data class Migrate(val newNovel: Novel, val oldNovel: Novel) : Dialog
        data class ChangeNovelCategory(
            val novel: Novel,
            val initialSelection: ImmutableList<CheckboxState<Category>>,
        ) : Dialog
    }

    @Immutable
    data class State(
        val listing: Listing,
        val filters: NovelFilterList = NovelFilterList(),
        val toolbarQuery: String? = null,
        val dialog: Dialog? = null,
        val filterVersion: Int = 0,
        val filtersLoaded: Boolean = false,
        val savedSearches: ImmutableList<Pair<SavedSearch, Boolean>> = persistentListOf(),
        val isSourceConfigurable: Boolean = false,
    ) {
        val isUserQuery get() = listing is Listing.Search && !listing.query.isNullOrEmpty()
        // РЕШ-B5: `filterable` removed - zero production readers.
    }

    private data class PagingRequest(
        val query: String,
        val isSearch: Boolean,
        val filterVersion: Int,
        val filters: NovelFilterList,
    )
}
