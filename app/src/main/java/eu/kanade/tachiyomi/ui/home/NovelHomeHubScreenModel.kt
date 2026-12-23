package eu.kanade.tachiyomi.ui.home

import cafe.adriel.voyager.core.model.screenModelScope
import eu.kanade.domain.entries.novel.LocalNovelVisibility
import eu.kanade.domain.source.novel.interactor.GetEnabledNovelSources
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.domain.ui.UserProfilePreferences
import eu.kanade.tachiyomi.ui.novel.resolveNovelResumeChapter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.yield
import logcat.LogPriority
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.category.novel.interactor.GetNovelCategories
import tachiyomi.domain.entries.novel.interactor.GetLibraryNovel
import tachiyomi.domain.entries.novel.interactor.GetNovel
import tachiyomi.domain.entries.novel.interactor.GetNovelWithChapters
import tachiyomi.domain.entries.novel.model.NovelCover
import tachiyomi.domain.history.novel.model.NovelHistoryWithRelations
import tachiyomi.domain.history.novel.repository.NovelHistoryRepository
import tachiyomi.domain.library.novel.LibraryNovel
import tachiyomi.domain.source.novel.service.NovelSourceManager
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.source.local.io.novel.LocalNovelSourceFileSystem
import tachiyomi.source.local.io.novel.hasSupportedLocalNovelContent
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import uy.kohesive.injekt.injectLazy

internal class NovelHomeHubScreenModel private constructor(
    context: android.content.Context,
    userProfilePreferences: UserProfilePreferences,
    private val discoveryPreferences: eu.kanade.domain.discovery.service.DiscoveryPreferences,
    private val fastCache: HomeHubFastCache,
    cached: CachedHomeState,
) : BaseHomeHubScreenModel(
    context = context,
    initialState = createNovelInitialState(cached, userProfilePreferences, discoveryPreferences),
    userProfilePreferences = userProfilePreferences,
) {

    constructor(
        context: android.content.Context = Injekt.get<android.app.Application>(),
        userProfilePreferences: UserProfilePreferences = Injekt.get(),
        discoveryPreferences: eu.kanade.domain.discovery.service.DiscoveryPreferences = Injekt.get(),
    ) : this(
        context = context,
        userProfilePreferences = userProfilePreferences,
        discoveryPreferences = discoveryPreferences,
        fastCache = HomeHubFastCache(context, HomeHubSection.Novel),
    )

    private constructor(
        context: android.content.Context,
        userProfilePreferences: UserProfilePreferences,
        discoveryPreferences: eu.kanade.domain.discovery.service.DiscoveryPreferences,
        fastCache: HomeHubFastCache,
    ) : this(
        context = context,
        userProfilePreferences = userProfilePreferences,
        discoveryPreferences = discoveryPreferences,
        fastCache = fastCache,
        cached = fastCache.loadCachedState(),
    )

    private val historyRepository: NovelHistoryRepository by injectLazy()
    private val getLibraryNovel: GetLibraryNovel by injectLazy()
    private val getNovel: GetNovel by injectLazy()
    private val getNovelWithChapters: GetNovelWithChapters by injectLazy()
    private val getNovelBookState: tachiyomi.domain.book.novel.interactor.GetNovelBookState by injectLazy()
    private val getNovelCategories: GetNovelCategories by injectLazy()
    private val getEnabledNovelSources: GetEnabledNovelSources by injectLazy()
    private val sourcePreferences: SourcePreferences by injectLazy()
    private val sourceManager: NovelSourceManager by injectLazy()
    private val novelExtensionManager: eu.kanade.tachiyomi.extension.novel.NovelExtensionManager by injectLazy()
    private val localNovelSourceFileSystem: LocalNovelSourceFileSystem by injectLazy()
    private val discoveryRepository: tachiyomi.domain.discovery.repository.DiscoveryRepository by injectLazy()

    override val discoveryController: HomeDiscoveryController by lazy {
        HomeDiscoveryController(
            mediaType = tachiyomi.domain.discovery.model.DiscoveryMediaType.NOVEL,
            repository = discoveryRepository,
            preferences = discoveryPreferences,
            context = context,
            scope = screenModelScope,
            onStateUpdate = { update -> mutableState.update(update) },
            currentState = { state.value },
            onEmitEffect = { emitEffect(it) },
            trendingSource = eu.kanade.tachiyomi.data.discovery.CompositeTrendingSource(),
            onTeaserPersisted = { items ->
                fastCache.updateDiscovery(items.map { it.toCachedDiscoveryItem() })
            },
        )
    }

    override val avatarFileName: String = "user_avatar_novel.jpg"

    @Volatile
    private var liveUpdatesStarted = false

    @Volatile
    private var fastCacheInitialized = false

    @Volatile
    private var lastResolvedHeroChapterId: Long? = null

    @Volatile
    private var originalHeroChapterId: Long? = null

    @Volatile
    private var lastHeroReloadKey: String? = null

    @Volatile
    private var lastResolvedHeroProgressNumber: Double? = null

    private var heroLoadJob: Job? = null

    override fun updateCacheUserName(name: String) {
        fastCache.updateUserName(name)
    }

    override fun updateCacheUserAvatar(path: String) {
        fastCache.updateUserAvatar(path)
    }

    init {
        observeDiscoveryRefreshFailure(
            discoveryPreferences,
            tachiyomi.domain.discovery.model.DiscoveryMediaType.NOVEL,
        )
        discoveryController.startObserving()

        fastCacheInitialized = cached.isInitialized
        val hadCache = !cached.isEmpty || cached.isInitialized

        if (hadCache) {
            originalHeroChapterId = cached.hero?.subId
        }

        // PERF: Defer expensive DB work until after first frame
        initializeGreetingDeferred()

        cached.hero?.let { hero ->
            heroLoadJob?.cancel()
            heroLoadJob = screenModelScope.launchIO {
                loadHeroChapterId(hero.entryId, hero.subId)
            }
        }
    }

    fun startLiveUpdates() {
        if (liveUpdatesStarted) return

        // Защита от NPE «kotlin.Lazy.getValue() on a null object reference»:
        // если injectLazy()-делегат ещё не проинициализирован (DI не готов),
        // любой доступ к injectLazy-полю внутри combine/collectLatest уронит процесс.
        // Проверяем готовность DI до установки liveUpdatesStarted, чтобы при
        // неудаче метод можно было вызвать повторно.
        if (!runCatching {
                getNovelCategories
                Unit
            }.isSuccess
        ) {
            return
        }

        liveUpdatesStarted = true

        // PERF: Defer extension-backed source enumeration until this section is active and
        // past the first frame so cold start does not load novel plugins during composeInitial.
        screenModelScope.launchIO {
            yield()
            getEnabledNovelSources.subscribe().conflate().collectLatest { sources ->
                val mappedSources = sources.distinctBy { it.id }.map { s ->
                    HomeSourceItem(
                        id = s.id,
                        name = s.name,
                        lang = s.lang,
                        isLocal = s.id == tachiyomi.source.local.entries.novel.LocalNovelSource.ID,
                        iconUrl = novelExtensionManager.getPluginIconUrlForSource(s.id),
                    )
                }
                mutableState.update { it.copy(availableSources = mappedSources) }
            }
        }

        screenModelScope.launchIO {
            combine(
                userProfilePreferences.name().changes(),
                userProfilePreferences.avatarUrl().changes(),
                getNovelCategories.subscribe(),
                historyRepository.getNovelHistory(""),
                getLibraryNovel.subscribe(),
            ) { name, avatar, categories, historyList, novelList ->
                LiveData(name, avatar, categories, historyList, novelList)
            }.conflate().collectLatest { data ->
                try {
                    val hiddenCategoryIds = hiddenHomeHubCategoryIds(
                        categories = data.categories,
                        isHiddenFromHomeHub = { it.hiddenFromHomeHub },
                        idSelector = { it.id },
                    )
                    val novelCategoryIdsByNovelId = if (hiddenCategoryIds.isEmpty()) {
                        emptyMap()
                    } else {
                        homeHubCategoryIdsByEntryId(
                            items = data.novelList,
                            entryIdSelector = { it.novel.id },
                            categoryIdSelector = { it.category },
                        )
                    }

                    val categoryFilteredHistory = filterHomeHubEntriesBy(
                        items = data.historyList,
                        keySelector = { it.novelId },
                        entryCategoryIds = novelCategoryIdsByNovelId,
                        hiddenCategoryIds = hiddenCategoryIds,
                    )
                    val filteredHistory = filterGhostLocalNovelHistory(categoryFilteredHistory)

                    val categoryFilteredNovel = filterHomeHubEntriesByDistinct(
                        items = data.novelList,
                        keySelector = { it.novel.id },
                        entryCategoryIds = novelCategoryIdsByNovelId,
                        hiddenCategoryIds = hiddenCategoryIds,
                    )
                    val filteredNovel = categoryFilteredNovel.filter { item ->
                        LocalNovelVisibility.shouldShowLocalNovelEntry(
                            sourceId = item.novel.source,
                            url = item.novel.url,
                            coverUrl = item.novel.thumbnailUrl,
                            hasSupportedContent = localNovelSourceFileSystem::hasSupportedLocalNovelContent,
                        )
                    }

                    val hero = filteredHistory.firstOrNull()
                    val history = takeHomeHubHistoryExcluding(
                        items = filteredHistory,
                        limit = 6,
                        excludedEntryId = hero?.novelId,
                        entryIdSelector = { it.novelId },
                    )

                    val hasData = hero != null || history.isNotEmpty() || filteredNovel.isNotEmpty()
                    val isInitialized = hasData ||
                        (
                            state.value.showFilteredEmpty ||
                                (state.value.showWelcome.not() && state.value.isLoading.not())
                            )

                    val novelRecommendations = takeTopKDescendingByLong(
                        items = filteredNovel,
                        limit = 10,
                        keySelector = { it.novel.dateAdded },
                    )

                    val previousHero = state.value.hero
                    val previousHeroChapterId = originalHeroChapterId
                    val historyByNovelId = filteredHistory.associateBy { it.novelId }
                    val heroLibraryEntry = hero?.let { h ->
                        filteredNovel.firstOrNull { it.novel.id == h.novelId }
                    }
                    val currentHeroReloadKey = hero?.let { h ->
                        "${h.novelId}:${h.chapterId}:${heroLibraryEntry?.readCount ?: -1}:${heroLibraryEntry?.inProgressCount ?: -1}:${heroLibraryEntry?.bookChapterId ?: -1}"
                    }
                    val shouldReloadHero = hero != null && (
                        shouldReloadNovelHomeHeroChapterId(
                            previousHeroNovelId = previousHero?.entryId,
                            previousHeroChapterId = previousHeroChapterId,
                            currentHeroNovelId = hero.novelId,
                            currentHeroChapterId = hero.chapterId,
                        ) || lastHeroReloadKey != currentHeroReloadKey
                        )
                    val displayedHeroProgressNumber = when {
                        hero != null &&
                            !shouldReloadHero &&
                            lastHeroReloadKey == currentHeroReloadKey &&
                            lastResolvedHeroProgressNumber != null -> lastResolvedHeroProgressNumber!!
                        hero != null &&
                            hero.novelId == previousHero?.entryId &&
                            previousHero.progressNumber.isFinite() -> previousHero.progressNumber
                        else -> hero?.chapterNumber ?: 0.0
                    }

                    originalHeroChapterId = hero?.chapterId

                    val isEmpty = hero == null && history.isEmpty() && novelRecommendations.isEmpty()
                    val showWelcome = !isInitialized && isEmpty
                    val showFilteredEmpty = isInitialized && isEmpty

                    mutableState.update {
                        it.copy(
                            hero = hero?.let { h ->
                                HomeHubHero(
                                    entryId = h.novelId,
                                    title = h.title,
                                    progressNumber = displayedHeroProgressNumber,
                                    coverData = h.coverData,
                                )
                            },
                            history = history.map { h ->
                                HomeHubHistory(
                                    entryId = h.novelId,
                                    title = h.title,
                                    progressNumber = h.chapterNumber,
                                    coverData = h.coverData,
                                    section = HomeHubSection.Novel,
                                )
                            },
                            recommendations = novelRecommendations.map { n ->
                                val activeNumber = n.activeChapterNumber
                                    ?: historyByNovelId[n.novel.id]
                                        ?.takeIf { n.lastReadChapterRead.not() }
                                        ?.chapterNumber
                                        ?.takeIf { it.isFinite() && it >= 0.0 }
                                HomeHubRecommendation(
                                    entryId = n.novel.id,
                                    title = n.novel.title,
                                    coverData = NovelCover(
                                        novelId = n.novel.id,
                                        sourceId = n.novel.source,
                                        isNovelFavorite = n.novel.favorite,
                                        url = n.novel.thumbnailUrl,
                                        lastModified = n.novel.coverLastModified,
                                    ),
                                    section = HomeHubSection.Novel,
                                    progressNumerator = n.readCount,
                                    progressDenominator = n.totalChapters,
                                    activeNumber = activeNumber,
                                )
                            },
                            userName = data.name,
                            userAvatar = data.avatar,
                            isLoading = false,
                            showWelcome = showWelcome,
                            showFilteredEmpty = showFilteredEmpty,
                        )
                    }

                    if (hasData && !fastCacheInitialized) {
                        fastCacheInitialized = true
                        fastCache.markInitialized()
                    }

                    if (hero == null) {
                        heroLoadJob?.cancel()
                        heroLoadJob = null
                        lastResolvedHeroChapterId = null
                        lastHeroReloadKey = null
                        lastResolvedHeroProgressNumber = null
                    } else if (shouldReloadHero) {
                        if (hero.novelId != previousHero?.entryId) {
                            lastResolvedHeroChapterId = null
                            lastResolvedHeroProgressNumber = null
                        }
                        lastHeroReloadKey = currentHeroReloadKey
                        heroLoadJob?.cancel()
                        heroLoadJob = screenModelScope.launchIO {
                            loadHeroChapterId(hero.novelId, hero.chapterId)
                        }
                    }

                    saveCache()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Throwable) {
                    logcat(LogPriority.ERROR, e) { "Failed to update novel home hub data" }
                }
            }
        }
    }

    private suspend fun loadHeroChapterId(novelId: Long, fromChapterId: Long) {
        val chapters = getNovelWithChapters.awaitChapters(novelId, applyScanlatorFilter = true)
        currentCoroutineContext().ensureActive()
        // The hero card must resume a book-mode title at its stored book position, not at the
        // per-chapter heuristic result.
        val bookState = getNovelBookState.await(novelId)
        currentCoroutineContext().ensureActive()
        val resolvedId = resolveNovelHomeHeroChapterId(chapters, fromChapterId, bookState)
        val resolved = resolvedId?.let { id -> chapters.firstOrNull { it.id == id } }
        if (state.value.hero?.entryId == novelId) {
            lastResolvedHeroChapterId = resolvedId
            if (resolved != null) {
                lastResolvedHeroProgressNumber = resolved.chapterNumber
                val updated = state.value.hero?.progressNumber != resolved.chapterNumber
                if (updated) {
                    mutableState.update { current ->
                        val h = current.hero ?: return@update current
                        if (h.entryId != novelId) return@update current
                        current.copy(hero = h.copy(progressNumber = resolved.chapterNumber))
                    }
                    saveCache()
                }
            }
        }
    }

    fun getHeroChapterId(): Long? {
        return lastResolvedHeroChapterId ?: originalHeroChapterId
    }

    fun saveCache() {
        val currentState = state.value
        val changed = fastCache.save(
            CachedHomeState(
                hero = currentState.hero?.let { hero ->
                    CachedHeroItem(
                        entryId = hero.entryId,
                        title = hero.title,
                        progressNumber = hero.progressNumber,
                        coverUrl = (hero.coverData as? NovelCover)?.url,
                        coverLastModified = (hero.coverData as? NovelCover)?.lastModified ?: 0L,
                        sourceId = (hero.coverData as? NovelCover)?.sourceId ?: -1L,
                        favorite = (hero.coverData as? NovelCover)?.isNovelFavorite ?: false,
                        subId = originalHeroChapterId ?: 0L,
                    )
                },
                history = currentState.history.map { h ->
                    CachedHistoryItem(
                        entryId = h.entryId,
                        title = h.title,
                        progressNumber = h.progressNumber,
                        coverUrl = (h.coverData as? NovelCover)?.url,
                        coverLastModified = (h.coverData as? NovelCover)?.lastModified ?: 0L,
                        sourceId = (h.coverData as? NovelCover)?.sourceId ?: -1L,
                        favorite = (h.coverData as? NovelCover)?.isNovelFavorite ?: false,
                    )
                },
                recommendations = currentState.recommendations.map { r ->
                    CachedRecommendationItem(
                        entryId = r.entryId,
                        title = r.title,
                        coverUrl = (r.coverData as? NovelCover)?.url,
                        coverLastModified = (r.coverData as? NovelCover)?.lastModified ?: 0L,
                        sourceId = (r.coverData as? NovelCover)?.sourceId ?: -1L,
                        favorite = (r.coverData as? NovelCover)?.isNovelFavorite ?: false,
                        totalCount = r.progressDenominator,
                        progressCount = r.progressNumerator,
                        activeNumber = r.activeNumber,
                    )
                },
                discovery = currentState.discovery.map { it.toCachedDiscoveryItem() },
                userName = currentState.userName,
                userAvatar = currentState.userAvatar,
                isInitialized =
                currentState.showFilteredEmpty || (currentState.showWelcome.not() && currentState.isLoading.not()),
            ),
        )
        if (changed) {
            prefetchHomeHubCovers(
                buildList {
                    add(currentState.hero?.coverData)
                    currentState.history.forEach { add(it.coverData) }
                    currentState.recommendations.forEach { add(it.coverData) }
                },
            )
        }
    }

    fun getLastUsedNovelSourceId(): Long = sourcePreferences.lastUsedNovelSource().get()

    fun setLastUsedNovelSourceId(sourceId: Long) {
        sourcePreferences.lastUsedNovelSource().set(sourceId)
    }

    fun getLastUsedNovelSourceName(): String? {
        val sourceId = sourcePreferences.lastUsedNovelSource().get()
        if (sourceId == -1L) return null
        return sourceManager.get(sourceId)?.name
    }

    private suspend fun filterGhostLocalNovelHistory(
        items: List<NovelHistoryWithRelations>,
    ): List<NovelHistoryWithRelations> {
        if (items.isEmpty()) return items
        val localItems = items.filter { LocalNovelVisibility.isLocalSource(it.coverData.sourceId) }
        if (localItems.isEmpty()) return items

        val urlByNovelId = HashMap<Long, String?>(localItems.size)
        for (item in localItems) {
            if (item.novelId in urlByNovelId) continue
            if (LocalNovelVisibility.shouldHideLocalHistoryByCover(item.coverData.sourceId, item.coverData.url)) {
                urlByNovelId[item.novelId] = null
                continue
            }
            urlByNovelId[item.novelId] = getNovel.await(item.novelId)?.url
        }

        return items.filter { item ->
            if (!LocalNovelVisibility.isLocalSource(item.coverData.sourceId)) return@filter true
            LocalNovelVisibility.shouldShowLocalNovelEntry(
                sourceId = item.coverData.sourceId,
                url = urlByNovelId[item.novelId],
                coverUrl = item.coverData.url,
                hasSupportedContent = localNovelSourceFileSystem::hasSupportedLocalNovelContent,
            )
        }
    }

    private data class LiveData(
        val name: String,
        val avatar: String,
        val categories: List<tachiyomi.domain.category.novel.model.NovelCategory>,
        val historyList: List<NovelHistoryWithRelations>,
        val novelList: List<LibraryNovel>,
    )

    companion object {
        @Volatile
        private var instance: NovelHomeHubScreenModel? = null

        fun saveOnExit() {
            instance?.saveCache()
        }

        internal fun setInstance(model: NovelHomeHubScreenModel) {
            instance = model
        }
    }
}

internal fun resolveNovelHomeHeroChapterId(
    chapters: List<tachiyomi.domain.items.novelchapter.model.NovelChapter>,
    fromChapterId: Long,
    bookState: tachiyomi.domain.book.novel.model.NovelBookState? = null,
): Long? {
    return resolveNovelResumeChapter(chapters, fromChapterId, bookState)?.id
}

internal fun shouldReloadNovelHomeHeroChapterId(
    previousHeroNovelId: Long?,
    previousHeroChapterId: Long?,
    currentHeroNovelId: Long,
    currentHeroChapterId: Long,
): Boolean {
    return previousHeroNovelId != currentHeroNovelId ||
        previousHeroChapterId != currentHeroChapterId
}

private fun createNovelInitialState(
    cached: CachedHomeState,
    userProfilePreferences: UserProfilePreferences,
    discoveryPreferences: eu.kanade.domain.discovery.service.DiscoveryPreferences,
): HomeHubUiState {
    val hadCache = !cached.isEmpty || cached.isInitialized
    return if (hadCache) {
        HomeHubUiState(
            hero = cached.hero
                ?.takeUnless {
                    LocalNovelVisibility.shouldHideLocalHistoryByCover(it.sourceId, it.coverUrl)
                }
                ?.let { h ->
                    HomeHubHero(
                        entryId = h.entryId,
                        title = h.title,
                        progressNumber = h.progressNumber,
                        coverData = NovelCover(h.entryId, h.sourceId, h.favorite, h.coverUrl, h.coverLastModified),
                    )
                },
            history = cached.history
                .filterNot {
                    LocalNovelVisibility.shouldHideLocalHistoryByCover(it.sourceId, it.coverUrl)
                }
                .map { h ->
                    HomeHubHistory(
                        entryId = h.entryId,
                        title = h.title,
                        progressNumber = h.progressNumber,
                        coverData = NovelCover(h.entryId, h.sourceId, h.favorite, h.coverUrl, h.coverLastModified),
                        section = HomeHubSection.Novel,
                    )
                },
            recommendations = cached.recommendations
                .filterNot {
                    LocalNovelVisibility.shouldHideLocalHistoryByCover(it.sourceId, it.coverUrl)
                }
                .map { r ->
                    HomeHubRecommendation(
                        entryId = r.entryId,
                        title = r.title,
                        coverData = NovelCover(r.entryId, r.sourceId, r.favorite, r.coverUrl, r.coverLastModified),
                        section = HomeHubSection.Novel,
                        progressNumerator = r.progressNumerator,
                        progressDenominator = r.totalCount,
                        activeNumber = r.activeNumber,
                    )
                },
            userName = cached.userName,
            userAvatar = cached.userAvatar,
            greeting = GreetingProvider.getInitialGreeting(userProfilePreferences),
            greetingReady = true,
            isLoading = false,
            showWelcome = !cached.isInitialized && cached.isEmpty,
            showFilteredEmpty = cached.isInitialized && cached.isEmpty,
        )
    } else {
        HomeHubUiState(
            userName = userProfilePreferences.name().get(),
            userAvatar = userProfilePreferences.avatarUrl().get(),
            greeting = AYMR.strings.aurora_welcome_back,
            greetingReady = false,
            isLoading = true,
            showWelcome = true,
        )
    }.withInitialDiscoveryPreferences(
        preferences = discoveryPreferences,
        mediaType = tachiyomi.domain.discovery.model.DiscoveryMediaType.NOVEL,
        cachedDiscovery = cached.discovery,
    )
}
