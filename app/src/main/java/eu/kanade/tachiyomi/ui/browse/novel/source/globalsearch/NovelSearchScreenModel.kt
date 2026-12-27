package eu.kanade.tachiyomi.ui.browse.novel.source.globalsearch

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.produceState
import cafe.adriel.voyager.core.model.StateScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import eu.kanade.domain.entries.novel.model.toDomainNovel
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.presentation.util.ioCoroutineScope
import eu.kanade.tachiyomi.novelsource.NovelCatalogueSource
import eu.kanade.tachiyomi.source.novel.OmniSource
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.mutate
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.collections.immutable.toPersistentMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import logcat.LogPriority
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import tachiyomi.core.common.preference.toggle
import tachiyomi.core.common.util.system.logcat
import tachiyomi.data.achievement.handler.AchievementHandler
import tachiyomi.domain.achievement.model.AchievementEvent
import tachiyomi.domain.entries.novel.interactor.GetNovel
import tachiyomi.domain.entries.novel.interactor.NetworkToLocalNovel
import tachiyomi.domain.entries.novel.model.Novel
import tachiyomi.domain.source.novel.service.NovelSourceManager
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

abstract class NovelSearchScreenModel(
    initialState: State = State(),
    sourcePreferences: SourcePreferences = Injekt.get(),
    private val sourceManager: NovelSourceManager = Injekt.get(),
    private val networkToLocalNovel: NetworkToLocalNovel = Injekt.get(),
    private val getNovel: GetNovel = Injekt.get(),
    private val preferences: SourcePreferences = Injekt.get(),
    private val achievementHandler: AchievementHandler = Injekt.get(),
) : StateScreenModel<NovelSearchScreenModel.State>(initialState) {

    private var searchJob: Job? = null

    companion object {
        // BRN-13/BGS-3: per-instance Executors.newFixedThreadPool(5) leaked 5 non-daemon threads
        // per screen visit - shared limited IO view instead (see the anime SM comment).
        private val searchDispatcher = Dispatchers.IO.limitedParallelism(10)
        private const val SOURCE_SEARCH_TIMEOUT_MS = 30_000L
    }

    private val enabledLanguages = sourcePreferences.enabledLanguages().get()
    private val disabledSources = sourcePreferences.disabledNovelSources().get()
    protected val pinnedSources = sourcePreferences.pinnedNovelSources().get()

    private var lastQuery: String? = null
    private var lastSourceFilter: NovelSourceFilter? = null

    @Volatile
    private var sourceOrder: Map<Long, Int> = emptyMap()

    private fun sortComparator(
        map: Map<NovelCatalogueSource, NovelSearchItemResult>,
    ): Comparator<NovelCatalogueSource> {
        val order = sourceOrder
        return compareBy<NovelCatalogueSource>(
            { (map[it] as? NovelSearchItemResult.Success)?.isEmpty ?: true },
            { order[it.id] ?: Int.MAX_VALUE },
            { it.id },
        )
    }

    init {
        screenModelScope.launch {
            preferences.globalSearchFilterState().changes().collectLatest { showOnlyWithResults ->
                mutableState.update { it.copy(onlyShowHasResults = showOnlyWithResults) }
            }
        }
        screenModelScope.launch {
            preferences.searchFilterNovelLanguages().changes().collectLatest { languages ->
                mutableState.update { it.copy(languageFilter = languages.toImmutableSet()) }
            }
        }
        screenModelScope.launch {
            preferences.enabledLanguages().changes().collectLatest { languages ->
                mutableState.update { it.copy(availableLanguages = languages.toImmutableSet()) }
            }
        }
    }

    @Composable
    fun getNovel(initialNovel: Novel): androidx.compose.runtime.State<Novel> {
        return produceState(initialValue = initialNovel, key1 = initialNovel.id) {
            getNovel.subscribe(initialNovel.url, initialNovel.source)
                .filterNotNull()
                .collectLatest { novel ->
                    value = novel
                }
        }
    }

    open fun getEnabledSources(): List<NovelCatalogueSource> {
        return sourceManager.getCatalogueSources()
            .filter {
                it.lang in enabledLanguages &&
                    "${it.id}" !in disabledSources &&
                    it.id != OmniSource.OMNI_SOURCE_ID
            }
            .sortedWith(
                compareBy(
                    { "${it.id}" !in pinnedSources },
                    { "${it.name.lowercase()} (${it.lang})" },
                ),
            )
    }

    fun updateSearchQuery(query: String?) {
        mutableState.update { it.copy(searchQuery = query) }
    }

    fun setSourceFilter(filter: NovelSourceFilter) {
        mutableState.update { it.copy(sourceFilter = filter) }
        search()
    }

    fun setLanguageFilter(languages: Set<String>) {
        preferences.searchFilterNovelLanguages().set(languages)
    }

    fun toggleFilterResults() {
        preferences.globalSearchFilterState().toggle()
    }

    fun search() {
        val query = state.value.searchQuery
        val sourceFilter = state.value.sourceFilter

        if (query.isNullOrBlank()) return

        runCatching {
            val manager = Injekt.get<eu.kanade.domain.easteregg.aurora.AuroraHeartManager>()
            if (!manager.state.value.unlocked) {
                screenModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                    manager.offer(query)
                }
            }
        }

        val sameQuery = this.lastQuery == query
        if (sameQuery && this.lastSourceFilter == sourceFilter) return

        this.lastQuery = query
        this.lastSourceFilter = sourceFilter
        achievementHandler.trackFeatureUsed(AchievementEvent.Feature.SEARCH)

        searchJob?.cancel()

        val isUrl = query.trim().toHttpUrlOrNull() != null
        val sources = if (isUrl) {
            val omni = sourceManager.get(OmniSource.OMNI_SOURCE_ID) as? NovelCatalogueSource
            if (omni != null) listOf(omni) else emptyList()
        } else {
            getEnabledSources()
                .filter { sourceFilter != NovelSourceFilter.PinnedOnly || "${it.id}" in pinnedSources }
        }
        sourceOrder = HashMap<Long, Int>(sources.size).apply {
            sources.forEachIndexed { index, source -> put(source.id, index) }
        }

        if (sameQuery) {
            val existingResults = state.value.items
            updateItems(
                sources
                    .associateWith { existingResults[it] ?: NovelSearchItemResult.Loading }
                    .toPersistentMap(),
            )
        } else {
            updateItems(
                sources
                    .associateWith { NovelSearchItemResult.Loading }
                    .toPersistentMap(),
            )
        }

        searchJob = ioCoroutineScope.launch {
            sources.map { source ->
                async {
                    if (state.value.items[source] !is NovelSearchItemResult.Loading) {
                        return@async
                    }
                    try {
                        val page = withContext(searchDispatcher) {
                            withTimeout(SOURCE_SEARCH_TIMEOUT_MS) {
                                source.getSearchNovels(1, query, source.getFilterList())
                            }
                        }

                        val titles = networkToLocalNovel.await(
                            page.novels.map { it.toDomainNovel(source.id) },
                        )

                        if (isActive) {
                            updateItem(source, NovelSearchItemResult.Success(titles))
                        }
                    } catch (e: TimeoutCancellationException) {
                        logcat(LogPriority.WARN) { "Global novel search timed out for ${source.name} (${source.id})" }
                        if (isActive) {
                            updateItem(source, NovelSearchItemResult.Error(e))
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        logcat(LogPriority.ERROR, e) { "Global novel search failed for ${source.name} (${source.id})" }
                        if (isActive) {
                            updateItem(source, NovelSearchItemResult.Error(e))
                        }
                    } catch (e: LinkageError) {
                        // Incompatible extension bytecode or missing ABI method should not crash global search
                        logcat(LogPriority.ERROR, e) {
                            "Global novel search ABI error for ${source.name} (${source.id})"
                        }
                        if (isActive) {
                            updateItem(source, NovelSearchItemResult.Error(e))
                        }
                    } catch (e: OutOfMemoryError) {
                        // OOM — это Error, не Exception: без этого catch «тяжёлый» источник
                        // (напр. Hitomi с in-memory индексом всех галерей) убивает весь процесс.
                        // Буферы источника становятся мусором здесь, поиск продолжается без него.
                        logcat(LogPriority.ERROR, e) { "Global novel search OOM for ${source.name} (${source.id})" }
                        if (isActive) {
                            updateItem(source, NovelSearchItemResult.Error(e))
                        }
                    }
                }
            }
                .awaitAll()
        }
    }

    private fun updateItems(items: PersistentMap<NovelCatalogueSource, NovelSearchItemResult>) {
        mutableState.update {
            it.copy(
                items = items
                    .toSortedMap(sortComparator(items))
                    .toPersistentMap(),
            )
        }
    }

    private fun updateItem(source: NovelCatalogueSource, result: NovelSearchItemResult) {
        // BGS-2: compute from the fresh state INSIDE mutableState.update (see the manga SM
        // comment) - CAS retries used to re-apply a stale map.
        mutableState.update { current ->
            val newItems = current.items.mutate { it[source] = result }
            current.copy(
                items = newItems
                    .toSortedMap(sortComparator(newItems))
                    .toPersistentMap(),
            )
        }
    }

    @Immutable
    data class State(
        val searchQuery: String? = null,
        val sourceFilter: NovelSourceFilter = NovelSourceFilter.All,
        val onlyShowHasResults: Boolean = false,
        val languageFilter: ImmutableSet<String> = persistentSetOf(),
        val availableLanguages: ImmutableSet<String> = persistentSetOf(),
        val items: PersistentMap<NovelCatalogueSource, NovelSearchItemResult> = persistentMapOf(),
    ) {
        val progress: Int = items.count { it.value !is NovelSearchItemResult.Loading }
        val total: Int = items.size
        val filteredItems = items.filter { (source, result) ->
            result.isVisible(onlyShowHasResults) &&
                (languageFilter.isEmpty() || source.lang in languageFilter)
        }
    }
}

enum class NovelSourceFilter {
    All,
    PinnedOnly,
}

sealed interface NovelSearchItemResult {
    data object Loading : NovelSearchItemResult

    data class Error(
        val throwable: Throwable,
    ) : NovelSearchItemResult

    data class Success(
        val result: List<Novel>,
    ) : NovelSearchItemResult {
        val isEmpty: Boolean
            get() = result.isEmpty()
    }

    fun isVisible(onlyShowHasResults: Boolean): Boolean {
        return !onlyShowHasResults || (this is Success && !this.isEmpty)
    }
}
