package eu.kanade.tachiyomi.ui.entries.novel

import android.app.Application
import android.net.Uri
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Immutable
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.flowWithLifecycle
import cafe.adriel.voyager.core.model.StateScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import eu.kanade.domain.base.BasePreferences
import eu.kanade.domain.entries.metadata.FetchEntryMetadataFromTracker
import eu.kanade.domain.entries.metadata.TrackerMetadataFetchOutcome
import eu.kanade.domain.entries.novel.LocalNovelIntegrity
import eu.kanade.domain.entries.novel.interactor.GetNovelExcludedScanlators
import eu.kanade.domain.entries.novel.interactor.NovelRatingFetcher
import eu.kanade.domain.entries.novel.interactor.SetNovelExcludedScanlators
import eu.kanade.domain.entries.novel.interactor.UpdateNovel
import eu.kanade.domain.entries.novel.model.chaptersFiltered
import eu.kanade.domain.entries.novel.model.effectiveDownloadedFilter
import eu.kanade.domain.entries.novel.model.normalizeNovelDescription
import eu.kanade.domain.entries.novel.model.toSNovel
import eu.kanade.domain.items.novelchapter.interactor.GetAvailableNovelScanlators
import eu.kanade.domain.items.novelchapter.interactor.GetNovelScanlatorChapterCounts
import eu.kanade.domain.items.novelchapter.interactor.SyncNovelChaptersWithSource
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.domain.track.model.AutoTrackState
import eu.kanade.domain.track.novel.interactor.RefreshNovelTracks
import eu.kanade.domain.track.novel.interactor.TrackNovelChapter
import eu.kanade.domain.track.service.TrackPreferences
import eu.kanade.presentation.util.TargetChapterCalculator
import eu.kanade.tachiyomi.data.download.novel.NovelDownloadCache
import eu.kanade.tachiyomi.data.download.novel.NovelDownloadCacheEvent
import eu.kanade.tachiyomi.data.download.novel.NovelDownloadManager
import eu.kanade.tachiyomi.data.download.novel.NovelDownloadQueueManager
import eu.kanade.tachiyomi.data.download.novel.NovelDownloadQueueState
import eu.kanade.tachiyomi.data.download.novel.NovelQueuedDownloadStatus
import eu.kanade.tachiyomi.data.download.novel.NovelQueuedDownloadType
import eu.kanade.tachiyomi.data.download.novel.NovelTranslatedDownloadFormat
import eu.kanade.tachiyomi.data.download.novel.NovelTranslatedDownloadManager
import eu.kanade.tachiyomi.data.export.novel.NovelEpubExportFailure
import eu.kanade.tachiyomi.data.export.novel.NovelEpubExportOptions
import eu.kanade.tachiyomi.data.export.novel.NovelEpubExportProgress
import eu.kanade.tachiyomi.data.export.novel.NovelEpubExportResult
import eu.kanade.tachiyomi.data.export.novel.NovelEpubExporter
import eu.kanade.tachiyomi.data.suggestions.SuggestionCoordinator
import eu.kanade.tachiyomi.data.suggestions.SuggestionItem
import eu.kanade.tachiyomi.data.suggestions.SuggestionSeed
import eu.kanade.tachiyomi.data.suggestions.SuggestionSourceWeight
import eu.kanade.tachiyomi.data.suggestions.SuggestionState
import eu.kanade.tachiyomi.data.suggestions.SuggestionTitleResolver
import eu.kanade.tachiyomi.data.suggestions.novel.NovelFallbackOutcome
import eu.kanade.tachiyomi.data.suggestions.novel.NovelRelatedSuggestionCoordinator
import eu.kanade.tachiyomi.data.suggestions.novel.NovelSearchFallbackEngine
import eu.kanade.tachiyomi.data.suggestions.sources.SuggestionMediaType
import eu.kanade.tachiyomi.data.suggestions.util.bestMatchScoreFor
import eu.kanade.tachiyomi.data.suggestions.util.dedupeByCleanTitle
import eu.kanade.tachiyomi.data.track.TrackerManager
import eu.kanade.tachiyomi.data.translation.TranslationBatchRequest
import eu.kanade.tachiyomi.data.translation.TranslationJob
import eu.kanade.tachiyomi.data.translation.TranslationQueueManager
import eu.kanade.tachiyomi.data.translation.TranslationStatus
import eu.kanade.tachiyomi.data.translation.profile.TranslationProfileServices
import eu.kanade.tachiyomi.data.translation.profile.readerProfileSettings
import eu.kanade.tachiyomi.data.translation.toTranslationQueueProfileSnapshot
import eu.kanade.tachiyomi.extension.novel.runtime.NovelJaomixPagedSource
import eu.kanade.tachiyomi.extension.novel.runtime.hasVisiblePluginSettings
import eu.kanade.tachiyomi.extension.novel.runtime.hasVisiblePluginSettingsByDiscovery
import eu.kanade.tachiyomi.novelsource.NovelCatalogueSource
import eu.kanade.tachiyomi.novelsource.NovelSource
import eu.kanade.tachiyomi.source.novel.NovelSiteSource
import eu.kanade.tachiyomi.source.novel.NovelWebUrlSource
import eu.kanade.tachiyomi.ui.entries.mergeNewItemIds
import eu.kanade.tachiyomi.ui.entries.novel.NovelChapterActionStateResolver
import eu.kanade.tachiyomi.ui.entries.novel.NovelChapterActionUiState
import eu.kanade.tachiyomi.ui.novel.resolveNovelResumeChapter
import eu.kanade.tachiyomi.ui.novel.sortedByNovelReadingOrder
import eu.kanade.tachiyomi.ui.reader.novel.replace.ReplaceRule
import eu.kanade.tachiyomi.ui.reader.novel.replace.replaceRulesFingerprint
import eu.kanade.tachiyomi.ui.reader.novel.setting.NovelReaderPreferences
import eu.kanade.tachiyomi.ui.reader.novel.setting.NovelReaderSettings
import eu.kanade.tachiyomi.ui.reader.novel.translation.NovelReaderTranslationDiskCacheStore
import eu.kanade.tachiyomi.ui.reader.novel.translation.toTranslationCacheRequirements
import eu.kanade.tachiyomi.util.TtlCache
import eu.kanade.tachiyomi.util.system.toast
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.dropWhile
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import logcat.LogPriority
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.core.common.preference.CheckboxState
import tachiyomi.core.common.preference.TriState
import tachiyomi.core.common.preference.mapAsCheckboxState
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.core.common.util.lang.launchNonCancellable
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.core.common.util.lang.withUIContext
import tachiyomi.core.common.util.system.logcat
import tachiyomi.data.achievement.handler.AchievementEventBus
import tachiyomi.data.handlers.novel.NovelDatabaseHandler
import tachiyomi.domain.achievement.model.AchievementEvent
import tachiyomi.domain.achievement.repository.ActivityDataRepository
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.category.novel.interactor.GetNovelCategories
import tachiyomi.domain.category.novel.interactor.SetNovelCategories
import tachiyomi.domain.entries.applyFilter
import tachiyomi.domain.entries.novel.interactor.GetNovelWithChapters
import tachiyomi.domain.entries.novel.interactor.SetNovelChapterFlags
import tachiyomi.domain.entries.novel.model.Novel
import tachiyomi.domain.entries.novel.model.NovelUpdate
import tachiyomi.domain.history.novel.repository.NovelHistoryRepository
import tachiyomi.domain.items.novelchapter.interactor.SetNovelDefaultChapterFlags
import tachiyomi.domain.items.novelchapter.model.NoChaptersException
import tachiyomi.domain.items.novelchapter.model.NovelChapter
import tachiyomi.domain.items.novelchapter.model.NovelChapterUpdate
import tachiyomi.domain.items.novelchapter.repository.NovelChapterRepository
import tachiyomi.domain.items.novelchapter.service.getNovelChapterSort
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.source.novel.service.NovelSourceManager
import tachiyomi.domain.track.novel.interactor.GetNovelTracks
import tachiyomi.domain.track.novel.model.NovelTrack
import tachiyomi.domain.translation.profile.TranslationProfileRepository
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.source.local.entries.novel.isLocal
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.time.Instant
import java.util.LinkedHashMap
import java.util.concurrent.atomic.AtomicLong
import kotlin.coroutines.cancellation.CancellationException
import kotlin.system.measureTimeMillis

enum class NovelDownloadAction {
    NEXT,
    UNREAD,
    ALL,
    NOT_DOWNLOADED,
}

enum class NovelDownloadDeletionMode { SELECTED, ALL, READ }

data class NovelEpubExportPreferencesState(
    val destinationTreeUri: String,
    val applyReaderTheme: Boolean,
    val includeCustomCss: Boolean,
    val includeCustomJs: Boolean,
    val includeCover: Boolean,
)

internal fun buildNovelChapterActionUiStates(
    geminiEnabled: Boolean,
    chapters: List<NovelChapter>,
    translatedDownloadFormat: NovelTranslatedDownloadFormat,
    hasTranslationCache: (NovelChapter) -> Boolean,
    isTranslatedDownloaded: (NovelChapter) -> Boolean,
    isTranslatedDownloading: (NovelChapter) -> Boolean,
    isTranslating: (NovelChapter) -> Boolean = { false },
): Map<Long, NovelChapterActionUiState> {
    return chapters.associate { chapter ->
        chapter.id to NovelChapterActionStateResolver.resolve(
            geminiEnabled = geminiEnabled,
            hasTranslationCache = hasTranslationCache(chapter),
            isTranslating = isTranslating(chapter),
            isTranslatedDownloaded = isTranslatedDownloaded(chapter),
            isTranslatedDownloading = isTranslatedDownloading(chapter),
            translatedDownloadFormat = translatedDownloadFormat,
        )
    }
}

/** How long the local-book compile waits for the chapter list of a freshly imported file. */
private const val LOCAL_BOOK_CHAPTERS_TIMEOUT_MS = 30_000L

class NovelScreenModel(
    private val lifecycle: Lifecycle,
    private val novelId: Long,
    private val context: Application = Injekt.get(),
    private val basePreferences: BasePreferences = Injekt.get(),
    private val novelRepository: tachiyomi.domain.entries.novel.repository.NovelRepository = Injekt.get(),
    private val libraryPreferences: LibraryPreferences = Injekt.get(),
    private val getNovelWithChapters: GetNovelWithChapters = Injekt.get(),
    private val updateNovel: UpdateNovel = Injekt.get(),
    private val syncNovelChaptersWithSource: SyncNovelChaptersWithSource = Injekt.get(),
    private val novelChapterRepository: NovelChapterRepository = Injekt.get(),
    private val novelHistoryRepository: NovelHistoryRepository = Injekt.get(),
    private val setNovelChapterFlags: SetNovelChapterFlags = Injekt.get(),
    private val setNovelDefaultChapterFlags: SetNovelDefaultChapterFlags = Injekt.get(),
    private val getAvailableNovelScanlators: GetAvailableNovelScanlators = Injekt.get(),
    private val getNovelScanlatorChapterCounts: GetNovelScanlatorChapterCounts = Injekt.get(),
    private val getNovelExcludedScanlators: GetNovelExcludedScanlators = Injekt.get(),
    private val setNovelExcludedScanlators: SetNovelExcludedScanlators = Injekt.get(),
    private val getNovelCategories: GetNovelCategories = Injekt.get(),
    private val setNovelCategories: SetNovelCategories = Injekt.get(),
    private val sourceManager: NovelSourceManager = Injekt.get(),
    private val novelRatingFetcher: NovelRatingFetcher = Injekt.get(),
    private val trackerManager: TrackerManager = Injekt.get(),
    private val getTracks: GetNovelTracks = Injekt.get(),
    private val fetchEntryMetadataFromTracker: FetchEntryMetadataFromTracker = Injekt.get(),
    private val refreshNovelTracks: RefreshNovelTracks = Injekt.get(),
    private val trackNovelChapter: TrackNovelChapter = Injekt.get(),
    private val trackPreferences: TrackPreferences = Injekt.get(),
    private val novelDownloadManager: NovelDownloadManager = NovelDownloadManager(),
    private val downloadPreferences: tachiyomi.domain.download.service.DownloadPreferences = Injekt.get(),
    private val novelTranslatedDownloadManager: NovelTranslatedDownloadManager = NovelTranslatedDownloadManager(),
    private val downloadCacheChanges: Flow<NovelDownloadCacheEvent> = runCatching {
        Injekt.get<NovelDownloadCache>().changes
    }.getOrElse { emptyFlow() },
    private val downloadQueueState:
    Flow<eu.kanade.tachiyomi.data.download.novel.NovelDownloadQueueState> = NovelDownloadQueueManager.state,
    private val downloadCache: NovelDownloadCache? = runCatching {
        Injekt.get<NovelDownloadCache>()
    }.getOrNull(),
    private val resolveDownloadedChapterIds: (Novel, List<NovelChapter>) -> Set<Long> = { novel, chapters ->
        novelDownloadManager.getDownloadedChapterIds(novel, chapters)
    },
    private val enqueueOriginal: (Novel, List<NovelChapter>) -> Int = { novel, chapters ->
        NovelDownloadQueueManager.enqueueOriginal(novel, chapters)
    },
    private val enqueueTranslated: (Novel, List<NovelChapter>, NovelTranslatedDownloadFormat) -> Int = {
            novel,
            chapters,
            format,
        ->
        NovelDownloadQueueManager.enqueueTranslated(novel, chapters, format)
    },
    private val novelEpubExporter: NovelEpubExporter = NovelEpubExporter(),
    private val novelBookBuilder: eu.kanade.tachiyomi.data.book.novel.NovelBookBuilder =
        eu.kanade.tachiyomi.data.book.novel.NovelBookBuilder(),
    private val localNovelBookArtifactBuilder: eu.kanade.tachiyomi.data.book.novel.LocalNovelBookArtifactBuilder =
        eu.kanade.tachiyomi.data.book.novel.LocalNovelBookArtifactBuilder(novelBookBuilder),
    private val getNovelBookState: tachiyomi.domain.book.novel.interactor.GetNovelBookState = Injekt.get(),
    private val setNovelBookEnabledInteractor: tachiyomi.domain.book.novel.interactor.SetNovelBookEnabled =
        Injekt.get(),
    private val novelReaderPreferences: NovelReaderPreferences = Injekt.get(),
    private val translationQueueManager: TranslationQueueManager = Injekt.get(),
    private val eventBus: AchievementEventBus? = runCatching { Injekt.get<AchievementEventBus>() }.getOrNull(),
    private val activityDataRepository: ActivityDataRepository = Injekt.get(),
    private val suggestionCoordinator: SuggestionCoordinator = Injekt.get(),
    private val sourcePreferences: SourcePreferences = Injekt.get(),
    val snackbarHostState: SnackbarHostState = SnackbarHostState(),
    private val translationProfiles: TranslationProfileRepository? = runCatching {
        Injekt.get<NovelDatabaseHandler>()
        Injekt.get<Json>()
        TranslationProfileServices.repository
    }.getOrNull(),
) : StateScreenModel<NovelScreenModel.State>(State.Loading) {

    private var hasVerifiedDiskDownloadsOnce = false
    private var downloadsCleanupOfferShown = false

    private val relatedCoordinator = NovelRelatedSuggestionCoordinator()
    private val searchFallbackEngine = NovelSearchFallbackEngine()

    private data class QueueNotifySummary(
        val pending: Int = 0,
        val active: Int = 0,
        val failed: Int = 0,
    ) {
        val activeTotal: Int
            get() = pending + active
    }

    private val downloadedStateVersion = AtomicLong(0L)
    private var downloadedStateJob: Job? = null
    private var chapterActionStatesJob: Job? = null
    private var queueSubscriptionJob: Job? = null

    @Volatile private var queuedChapterIds: Set<Long> = emptySet()
    internal var isFromChangeCategory: Boolean = false

    private val successState: State.Success?
        get() = state.value as? State.Success

    @Volatile private var readerSettingsCache: NovelReaderSettings? = null

    val novel: Novel?
        get() = successState?.novel

    val source: NovelSource?
        get() = successState?.source

    val isAnyChapterSelected: Boolean
        get() = successState?.selectedChapterIds?.isNotEmpty() ?: false

    val chapterSwipeStartAction = libraryPreferences.swipeNovelChapterEndAction().get()
    val chapterSwipeEndAction = libraryPreferences.swipeNovelChapterStartAction().get()
    var autoTrackState = trackPreferences.autoUpdateTrackOnMarkRead().get()

    private var scanlatorSelectionJob: Job? = null

    private val openTranslatedFolderChannel = kotlinx.coroutines.flow.MutableSharedFlow<android.net.Uri>()

    fun openTranslatedFolderEvents() = openTranslatedFolderChannel.asSharedFlow()

    fun isReadingStarted(): Boolean {
        val state = successState ?: return false
        return state.chapters.any { it.read || it.lastPageRead > 0L } ||
            state.resumeChapterId != null ||
            (state.bookState?.enabled == true && state.bookState.charOffset > 0L)
    }

    fun getResumeOrNextChapter(): NovelChapter? {
        val state = successState ?: return null
        return resolveNovelResumeChapter(state.chapters, state.resumeChapterId, state.bookState)
    }

    suspend fun getContinueChapter(): NovelChapter? = withIOContext {
        val state = successState ?: return@withIOContext null
        val historyChapterId = novelHistoryRepository.getHistoryByNovelId(novelId)
            .filter { (it.readAt?.time ?: 0L) > 0L }
            .maxByOrNull { it.readAt?.time ?: 0L }
            ?.chapterId
        resolveNovelResumeChapter(state.chapters, historyChapterId, state.bookState)
    }

    fun getNextUnreadChapter(): NovelChapter? {
        val state = successState ?: return null
        return resolveNovelResumeChapter(state.processedChapters, null, state.bookState)
    }

    // Declared above `init` on purpose: init assigns restoredDownloadedChapterIds synchronously
    // and launches IO coroutines (loadSuggestions, refreshChapters -> fetchNovelFromSource /
    // fetchChaptersFromSource, handleDownloadCacheEvent -> enqueueBatchDownloadEvent) that
    // read/write these fields. Kotlin runs property initializers in declaration order, so
    // declaring them after init either races the coroutines (null reads - the crash fixed in
    // MangaScreenModel) or silently wipes the init assignment with the initializer's null.
    // Guarded by ScreenModelInitOrderTest.

    private var suggestionSeedUsed: SuggestionSeed? = null
    private var suggestionsJob: Job? = null

    // Lightweight in-memory cache for recent chapter list responses from source.
    // Dramatically reduces re-parsing cost on repeated screen opens / process death recovery.
    // Keyed by novelId + very short TTL. Manual refresh always bypasses.
    private val recentChapterListCache =
        mutableMapOf<Long, Pair<Long, List<eu.kanade.tachiyomi.novelsource.model.SNovelChapter>>>()

    // Lightweight in-memory TTL cache for recent novel details responses from source.
    // Bypasses the network for re-opens within the TTL; manual refresh always bypasses the
    // read but overwrites the entry with the fresh response. Never persists to disk.
    private val recentNovelDetailsCache =
        TtlCache<Long, eu.kanade.tachiyomi.novelsource.model.SNovel>(ttlMs = 90_000L)

    /** Downloaded ids restored from the session state cache; consumed by the first InvalidateAll. */
    private var restoredDownloadedChapterIds: Set<Long>? = null

    private var downloadBatchCollectionJob: kotlinx.coroutines.Job? = null
    private val downloadBatchLock = Any()
    private val pendingDownloadBatchEvents = mutableListOf<NovelDownloadCacheEvent.ChaptersChanged>()

    init {
        val restoredState = restoreStateFromCache(novelId)
        restoredState?.let {
            mutableState.value = it
            // Remember the restored download ids: an InvalidateAll event arriving right after
            // open must not force a full filesystem fallback scan when we can reuse them.
            restoredDownloadedChapterIds = it.downloadedChapterIds.takeIf { ids -> ids.isNotEmpty() }
            // Refresh chapter action states (translate/download icons) asynchronously
            // to avoid blocking the main thread with SAF filesystem operations.
            refreshChapterActionStatesAsync()
        }

        screenModelScope.launchIO {
            getNovelWithChapters.subscribe(novelId, applyScanlatorFilter = true)
                .distinctUntilChanged()
                // collect, not collectLatest: the follow-up side effects (syncDownloadedState /
                // refreshChapterActionStatesAsync) must not be cancelled by a fast burst of DB
                // emissions. The body itself is cheap (guarded state copy + job restarts).
                .collect { (novel, chapters) ->
                    logcat(LogPriority.DEBUG) {
                        "Novel chapters flow emission id=${novel.id} source=${novel.source} " +
                            "count=${chapters.size}"
                    }
                    val chapterIds = chapters.mapTo(mutableSetOf()) { c -> c.id }
                    val chapterUrls = chapters.mapTo(mutableSetOf()) { c -> c.url }
                    val previousChapterIds = successState
                        ?.chapters
                        ?.let { existingChapters -> existingChapters.mapTo(mutableSetOf()) { it.id } }
                        ?: emptySet()
                    val chapterIdsChanged = previousChapterIds != chapterIds
                    val previousNovel = successState?.novel
                    val metadataChanged = previousNovel == null ||
                        previousNovel.initialized != novel.initialized ||
                        previousNovel.author != novel.author ||
                        previousNovel.genre != novel.genre
                    val resumeChapterId = novelHistoryRepository.getHistoryByNovelId(novelId)
                        .filter { (it.readAt?.time ?: 0L) > 0L }
                        .maxByOrNull { it.readAt?.time ?: 0L }
                        ?.chapterId

                    updateSuccessState {
                        it.copy(
                            novel = novel,
                            chapters = chapters,
                            resumeChapterId = resumeChapterId,
                            chapterSourcePreview = null,
                            selectedChapterIds = it.selectedChapterIds.intersect(
                                chapterIds,
                            ),
                            downloadedChapterIds = it.downloadedChapterIds.intersect(chapterIds),
                            downloadingChapterIds = it.downloadingChapterIds.intersect(chapterIds),
                            chapterPageVisibleUrls = if (it.chapterPageEnabled) {
                                it.chapterPageVisibleUrls.intersect(chapterUrls)
                            } else {
                                emptySet()
                            },
                        )
                    }
                    if (metadataChanged) {
                        loadSuggestions(buildSuggestionSeed(novel), novel = novel, source = novel.toCatalogueSource())
                    }
                    if (chapterIdsChanged) {
                        syncDownloadedState(deferFilesystemFallback = false)
                        refreshChapterActionStatesAsync(delayMs = 100L)
                    }
                }
        }

        screenModelScope.launchIO {
            getNovelExcludedScanlators.subscribe(novelId)
                .flowWithLifecycle(lifecycle)
                .distinctUntilChanged()
                .collectLatest { excludedScanlators ->
                    updateSuccessState {
                        it.copy(excludedScanlators = excludedScanlators)
                    }
                    maybeNormalizeNovelBranchSelection()
                }
        }

        screenModelScope.launchIO {
            getAvailableNovelScanlators.subscribe(novelId)
                .flowWithLifecycle(lifecycle)
                .distinctUntilChanged()
                .collectLatest { availableScanlators ->
                    updateSuccessState {
                        it.copy(availableScanlators = availableScanlators)
                    }
                    maybeNormalizeNovelBranchSelection()
                }
        }

        screenModelScope.launchIO {
            getNovelScanlatorChapterCounts.subscribe(novelId)
                .flowWithLifecycle(lifecycle)
                .distinctUntilChanged()
                .collectLatest { scanlatorChapterCounts ->
                    updateSuccessState {
                        it.copy(scanlatorChapterCounts = scanlatorChapterCounts)
                    }
                    maybeNormalizeNovelBranchSelection()
                }
        }

        // The subscriptions above may emit before the bootstrap publishes the first Success,
        // in which case updateSuccessState() drops the update. Watch the state flow and, on the
        // first Success, re-apply the latest values so the fields are never left empty. All
        // writers read from the same DB tables, so the copy is idempotent; the guard keeps it
        // from clobbering a selection the subscriptions already applied. The single-shot
        // getNovelBookState subscription is covered the same way (bootstrap awaits the same
        // value into initialState, but this closes any race in between).
        screenModelScope.launchIO {
            state.dropWhile { it !is State.Success }
                .take(1)
                .collectLatest {
                    val excludedScanlators = getNovelExcludedScanlators.await(novelId)
                    val availableScanlators = getAvailableNovelScanlators.await(novelId)
                    val scanlatorChapterCounts = getNovelScanlatorChapterCounts.await(novelId)
                    val bookState = getNovelBookState.await(novelId)
                    updateSuccessState { current ->
                        if (current.novel.id != novelId) {
                            current
                        } else {
                            var next = current
                            if (next.excludedScanlators.isEmpty()) {
                                next = next.copy(
                                    excludedScanlators = excludedScanlators,
                                    availableScanlators = availableScanlators,
                                    scanlatorChapterCounts = scanlatorChapterCounts,
                                )
                            }
                            if (next.bookState == null && bookState != null) {
                                next = next.copy(bookState = bookState)
                            }
                            next
                        }
                    }
                }
        }

        screenModelScope.launchIO {
            downloadCacheChanges
                .onStart { emit(NovelDownloadCacheEvent.InvalidateAll) }
                .flowWithLifecycle(lifecycle)
                .collectLatest(::handleDownloadCacheEvent)
        }

        screenModelScope.launchIO {
            getNovelBookState.subscribe(novelId)
                .flowWithLifecycle(lifecycle)
                .distinctUntilChanged()
                .collectLatest { bookState ->
                    updateSuccessState { it.copy(bookState = bookState) }
                    // Local .epub / .fb2 titles are compiled into the artifact on first open if auto-compile is enabled.
                    if (sourcePreferences.autoCompileLocalEpubBook().get()) {
                        ensureLocalBookArtifact()
                    }
                }
        }

        screenModelScope.launchIO {
            downloadQueueState.collectLatest { queueState ->
                updateSuccessState { current ->
                    val allNovelTasks = queueState.tasks.filter { task -> task.novel.id == current.novel.id }
                    val activeChapterIds = queueState.tasks
                        .asSequence()
                        .filter { task ->
                            task.novel.id == current.novel.id &&
                                task.type == NovelQueuedDownloadType.ORIGINAL &&
                                (
                                    task.status == NovelQueuedDownloadStatus.QUEUED ||
                                        task.status == NovelQueuedDownloadStatus.DOWNLOADING
                                    )
                        }
                        .map { it.chapter.id }
                        .toSet()

                    val queueSummary = QueueNotifySummary(
                        pending = allNovelTasks.count { it.status == NovelQueuedDownloadStatus.QUEUED },
                        active = allNovelTasks.count { it.status == NovelQueuedDownloadStatus.DOWNLOADING },
                        failed = allNovelTasks.count { it.status == NovelQueuedDownloadStatus.FAILED },
                    )
                    maybeNotifyQueueState(queueSummary)

                    if (activeChapterIds == current.downloadingChapterIds) {
                        current
                    } else {
                        current.copy(
                            downloadingChapterIds = activeChapterIds,
                        )
                    }
                }
                // Download queue changes may affect translated-download icon states.
                refreshChapterActionStatesAsync()
            }
        }

        screenModelScope.launchIO {
            // PERF: first frame. All critical-path DB reads run in parallel so the initial
            // State.Success is published as early as possible; default chapter flags are
            // applied after the first frame.
            val novelDeferred = async { getNovelWithChapters.awaitNovel(novelId) }
            val chaptersDeferred = async {
                getNovelWithChapters.awaitChapters(novelId, applyScanlatorFilter = true)
            }
            val resumeChapterIdDeferred = async {
                novelHistoryRepository.getHistoryByNovelId(novelId)
                    .filter { (it.readAt?.time ?: 0L) > 0L }
                    .maxByOrNull { it.readAt?.time ?: 0L }
                    ?.chapterId
            }
            val bookStateDeferred = async { getNovelBookState.await(novelId) }
            val novel = novelDeferred.await()
            val chapters = chaptersDeferred.await()
            val resumeChapterId = resumeChapterIdDeferred.await()
            val initialBookState = bookStateDeferred.await()
            val source = sourceManager.getOrStub(novel.source)
            val readerSettings = resolveProfileReaderSettings(novel.source)
            val translatedDownloadFormat = novelReaderPreferences.translatedDownloadFormat(novel.id)
            val isJaomixPagedSource = source.isJaomixPagedSource()
            val isLocalNovel = novel.isLocal()
            val hasForeignMangaLocalCover = isLocalNovel &&
                LocalNovelIntegrity.isMangaLocalStorageCoverUrl(novel.thumbnailUrl)
            // Local novels are filesystem-backed: always re-sync chapters so deleted/unsupported
            // files cannot leave ghost chapters that skip-source-refresh would otherwise keep.
            // Remote sources keep manga parity (open from cache; refresh via library/manual).
            val shouldAutoRefreshNovel = !novel.initialized ||
                chapters.isEmpty() ||
                hasForeignMangaLocalCover
            val shouldAutoRefreshChapters = chapters.isEmpty() ||
                isJaomixPagedSource ||
                LocalNovelIntegrity.shouldForceLocalChapterResync(isLocalNovel)
            val displayNovel = if (hasForeignMangaLocalCover) {
                logcat(LogPriority.WARN) {
                    "Local novel id=$novelId has manga-local cover URL; forcing refresh/sanitize"
                }
                val clearedAt = Instant.now().toEpochMilli()
                runCatching {
                    updateNovel.await(
                        NovelUpdate(
                            id = novelId,
                            thumbnailUrl = "",
                            coverLastModified = clearedAt,
                        ),
                    )
                }
                novel.copy(thumbnailUrl = null, coverLastModified = clearedAt)
            } else {
                novel
            }
            val currentDownloadedIds = (state.value as? State.Success)
                ?.downloadedChapterIds
                ?.intersect(chapters.mapTo(mutableSetOf()) { it.id })
                .orEmpty()
            // PERF: runtime discovery boots the plugin runtime (QuickJS) and must not delay
            // the first frame; run the cheap manifest check now and discover asynchronously.
            val isSourceConfigurable = source.hasVisiblePluginSettings()
            val initialState = State.Success(
                novel = displayNovel,
                source = source,
                isSourceConfigurable = isSourceConfigurable,
                rating = restoredState?.rating,
                chapters = chapters,
                // Populated by the scanlator subscription right after the first frame.
                availableScanlators = emptySet(),
                scanlatorChapterCounts = emptyMap(),
                excludedScanlators = emptySet(),
                downloadedOnly = basePreferences.downloadedOnly().get(),
                geminiEnabled = readerSettings.geminiEnabled,
                translatedDownloadFormat = translatedDownloadFormat,
                isRefreshingData = shouldAutoRefreshNovel || shouldAutoRefreshChapters,
                dialog = null,
                selectedChapterIds = emptySet(),
                downloadedChapterIds = currentDownloadedIds,
                downloadingChapterIds = emptySet(),
                chapterActionStates = buildNovelChapterActionUiStates(
                    geminiEnabled = readerSettings.geminiEnabled,
                    chapters = chapters,
                    translatedDownloadFormat = translatedDownloadFormat,
                    hasTranslationCache = { false },
                    isTranslatedDownloaded = { false },
                    isTranslatedDownloading = { false },
                    isTranslating = { false },
                ),
                chapterPageEnabled = false,
                chapterPageEstimatedTotal = 0,
                chapterPageNominalSize = 0,
                chapterPageVisibleUrls = emptySet(),
                resumeChapterId = resumeChapterId,
                hasCompletedChapterRefresh = chapters.isNotEmpty(),
                suggestions = if (sourcePreferences.entrySuggestionsEnabled().get()) {
                    NovelSuggestionsSessionCache.get(novelId) ?: SuggestionState.Loading
                } else {
                    SuggestionState.Disabled
                },
                bookState = initialBookState,
            )
            mutableState.update {
                initialState
            }

            // PERF: apply default chapter flags off the critical path. Scanlator branch data
            // (available/counts/excluded) is deliberately NOT resolved here: the scanlator
            // subscription above is the single writer of those state fields and applies the
            // same default-selection normalization, avoiding any second-writer race.
            screenModelScope.launchIO {
                if (shouldApplyDefaultChapterFlags(novel)) {
                    setNovelDefaultChapterFlags.await(novel)
                }
            }

            if (!isSourceConfigurable) {
                screenModelScope.launchIO {
                    if (source.hasVisiblePluginSettingsByDiscovery()) {
                        updateSuccessState { current -> current.copy(isSourceConfigurable = true) }
                    }
                }
            }

            // Fetch suggestions asynchronously
            if (!shouldAutoRefreshNovel) {
                loadSuggestions(
                    buildSuggestionSeed(displayNovel),
                    novel = displayNovel,
                    source = displayNovel.toCatalogueSource(),
                )
            }
            // Seed the UI with lightweight neutral Gemini actions immediately, then
            // resolve translated download and translation cache state in the background.
            queuedChapterIds = translationQueueManager.queue.value
                .filter { it.status != TranslationStatus.PAUSED }
                .mapTo(mutableSetOf()) { it.chapterId }
            refreshChapterActionStatesAsync(delayMs = 0L)
            screenModelScope.launchIO {
                basePreferences.downloadedOnly().changes()
                    .collectLatest { downloadedOnly ->
                        updateSuccessState { it.copy(downloadedOnly = downloadedOnly) }
                    }
            }

            screenModelScope.launchIO {
                novelReaderPreferences.geminiEnabled().changes()
                    .collectLatest {
                        readerSettingsCache = null
                        refreshChapterActionStatesAsync(delayMs = 100L)
                    }
            }

            translationProfiles?.let { profiles ->
                screenModelScope.launchIO {
                    var seenInitial = false
                    profiles.observeCatalog()
                        .collectLatest {
                            if (!seenInitial) {
                                seenInitial = true
                                return@collectLatest
                            }
                            readerSettingsCache = null
                            refreshChapterActionStatesAsync(delayMs = 100L)
                        }
                }
            }

            screenModelScope.launchIO {
                translationQueueManager.activeTranslation
                    .drop(1)
                    .collectLatest { activeItem ->
                        activeItem?.let { item ->
                            updateChapterTranslateStates(
                                chapterIds = setOf(item.chapterId),
                                isTranslating = true,
                            )
                        }
                    }
            }

            screenModelScope.launchIO {
                translationQueueManager.queue
                    .onEach { items ->
                        val previousQueuedChapterIds = queuedChapterIds
                        queuedChapterIds = items
                            .filter { it.status != TranslationStatus.PAUSED }
                            .mapTo(mutableSetOf()) { it.chapterId }
                        val addedChapterIds = queuedChapterIds - previousQueuedChapterIds
                        val removedChapterIds = previousQueuedChapterIds - queuedChapterIds
                        val activeChapterId = translationQueueManager.activeTranslation.value?.chapterId
                        if (addedChapterIds.isNotEmpty()) {
                            updateChapterTranslateStates(
                                chapterIds = addedChapterIds,
                                isTranslating = true,
                            )
                        }
                        val clearedChapterIds = if (activeChapterId == null) {
                            removedChapterIds
                        } else {
                            removedChapterIds - activeChapterId
                        }
                        if (clearedChapterIds.isNotEmpty()) {
                            updateChapterTranslateStates(
                                chapterIds = clearedChapterIds,
                                isTranslating = false,
                            )
                        }
                    }
                    .collect()
            }

            screenModelScope.launchIO {
                translationQueueManager.progressUpdates
                    .onEach { update ->
                        if (update.novelId == novelId) {
                            when (update.status) {
                                TranslationStatus.COMPLETED,
                                TranslationStatus.FAILED,
                                TranslationStatus.CANCELLED,
                                TranslationStatus.PAUSED,
                                -> updateChapterTranslateStates(
                                    chapterIds = setOf(update.chapterId),
                                    isTranslating = false,
                                )
                                TranslationStatus.IN_PROGRESS,
                                TranslationStatus.PENDING,
                                TranslationStatus.WAITING,
                                -> updateChapterTranslateStates(
                                    chapterIds = setOf(update.chapterId),
                                    isTranslating = true,
                                )
                            }
                        }
                    }
                    .collect()
            }

            logRefreshSnapshot(
                stage = "initial-state",
                source = source,
                novel = displayNovel,
                chapterCount = chapters.size,
                manualFetch = false,
            )

            // PERF instrumentation (TADAMI_PERF_NOVEL_TITLE) - removable after validation
            logcat(LogPriority.DEBUG) { "TADAMI_PERF_NOVEL_TITLE db-loaded id=$novelId chapters=${chapters.size}" }
            if (isLikelyWebViewLoginRequired(source, displayNovel, chapters.size)) {
                logcat(LogPriority.DEBUG) {
                    "Novel ${displayNovel.id} (${source.name}) may need WebView login (pre-refresh): " +
                        "chapters=0, descriptionBlank=true"
                }
            }
            cacheState(state.value as? State.Success)
            if (!(shouldAutoRefreshNovel || shouldAutoRefreshChapters)) {
                refreshNovelRating(
                    state = state.value as? State.Success,
                    forceRefresh = false,
                )
            }
            observeTrackers()
            screenModelScope.launchIO {
                refreshNovelTracks.await(novelId)
                    .forEach { (service, error) ->
                        logcat(LogPriority.WARN, error) {
                            "Failed to refresh novel track data id=$novelId service=${service?.name}"
                        }
                    }
            }
            syncDownloadedState(deferFilesystemFallback = true)

            if ((shouldAutoRefreshNovel || shouldAutoRefreshChapters) && screenModelScope.isActive) {
                logcat(LogPriority.DEBUG) {
                    "TADAMI_PERF_NOVEL_TITLE triggering-refresh id=$novelId staleChapters=${shouldAutoRefreshChapters && !chapters.isEmpty()}"
                }
                refreshChapters(
                    manualFetch = false,
                    refreshNovel = shouldAutoRefreshNovel,
                    refreshChapters = shouldAutoRefreshChapters,
                )
            } else {
                logcat(LogPriority.DEBUG) {
                    "TADAMI_PERF_NOVEL_TITLE skip-source-refresh id=$novelId (using cached chapters)"
                }
            }
        }
    }

    suspend fun fetchMetadataFromTracker(
        trackerId: Long? = null,
    ): TrackerMetadataFetchOutcome {
        val novel = successState?.novel
        val fallbackTitle = novel?.title?.takeIf { it.isNotBlank() }
            ?: novel?.displayTitle
            ?: ""
        return fetchEntryMetadataFromTracker.fetchNovel(
            novelId = novelId,
            trackerId = trackerId,
            fallbackTitle = fallbackTitle,
        )
    }

    fun updateNovelMetadata(
        customTitle: String?,
        customAuthor: String?,
        customDescription: String?,
        customGenre: List<String>?,
        customStatus: Long?,
    ) {
        screenModelScope.launchIO {
            if (updateNovel.awaitUpdateMetadata(
                    novelId = novelId,
                    customTitle = customTitle,
                    customAuthor = customAuthor,
                    customDescription = customDescription,
                    customGenre = customGenre,
                    customStatus = customStatus,
                )
            ) {
                val newNovel = novelRepository.getNovelById(novelId)
                updateSuccessState { it.copy(novel = newNovel) }
                loadSuggestions(buildSuggestionSeed(newNovel), novel = newNovel, source = newNovel.toCatalogueSource())
                screenModelScope.launch {
                    snackbarHostState.showSnackbar(
                        message = context.stringResource(MR.strings.metadata_saved_successfully),
                    )
                }
            }
        }
    }

    fun resetNovelMetadata() {
        screenModelScope.launchIO {
            if (updateNovel.awaitUpdateMetadata(
                    novelId = novelId,
                    customTitle = null,
                    customAuthor = null,
                    customDescription = null,
                    customGenre = null,
                    customStatus = null,
                )
            ) {
                val newNovel = novelRepository.getNovelById(novelId)
                updateSuccessState { it.copy(novel = newNovel) }
                loadSuggestions(buildSuggestionSeed(newNovel), novel = newNovel, source = newNovel.toCatalogueSource())
                screenModelScope.launch {
                    snackbarHostState.showSnackbar(
                        message = context.stringResource(MR.strings.metadata_saved_successfully),
                    )
                }
            }
        }
    }

    private fun buildSuggestionSeed(novel: Novel): SuggestionSeed {
        val displayTitle = novel.displayTitle
        val altTitles = listOfNotNull(novel.title, novel.customTitle)
        val candidates = SuggestionTitleResolver.resolveCandidates(
            title = displayTitle,
            description = novel.description,
            url = novel.url,
            metadataAlternativeTitles = altTitles,
        )
        return SuggestionSeed(
            mediaType = SuggestionMediaType.NOVEL,
            primaryTitle = displayTitle,
            candidateTitles = candidates,
            description = novel.displayDescription,
            author = novel.author,
            genres = novel.genre,
        )
    }

    private fun Novel.toCatalogueSource(): NovelCatalogueSource? =
        sourceManager.getOrStub(source) as? NovelCatalogueSource

    fun getSuggestionSeed(): SuggestionSeed? = suggestionSeedUsed

    fun retrySuggestions() {
        val success = successState ?: return
        val seed = buildSuggestionSeed(success.novel)
        eu.kanade.tachiyomi.data.suggestions.SuggestionCache.invalidateForSeed(seed, success.novel.url)
        screenModelScope.launchIO {
            loadSuggestions(
                seed,
                novel = success.novel,
                source = success.novel.toCatalogueSource(),
                force = true,
            )
        }
    }
    private fun emitProgressiveSuggestions(list: List<SuggestionItem>, currentNovel: Novel?) {
        val seed = suggestionSeedUsed ?: return
        val sorted = synchronized(list) {
            list.dedupeByCleanTitle(seed)
                .filter { item ->
                    val isSelf = SuggestionTitleResolver.isSameProviderEntry(item, currentNovel?.url)
                    val isFranchise = SuggestionTitleResolver.isFranchiseDuplicate(item.title, seed.primaryTitle)
                    !isSelf && !isFranchise
                }
                .sortedByDescending { SuggestionSourceWeight.finalScore(it.reason, it.bestMatchScoreFor(seed)) }
                .take(20)
        }
        if (sorted.isNotEmpty()) {
            updateSuccessState { it.copy(suggestions = SuggestionState.Success(sorted)) }
        }
    }

    private fun loadSuggestions(
        seed: SuggestionSeed,
        novel: Novel? = null,
        source: NovelCatalogueSource? = null,
        force: Boolean = false,
    ) {
        if (!sourcePreferences.entrySuggestionsEnabled().get()) {
            updateSuccessState { it.copy(suggestions = SuggestionState.Disabled) }
            return
        }
        if (!force && suggestionSeedUsed == seed) {
            return
        }
        if (!force) {
            NovelSuggestionsSessionCache.get(novelId, seed)?.let { cached ->
                suggestionSeedUsed = seed
                updateSuccessState { it.copy(suggestions = cached) }
                return
            }
        }
        suggestionSeedUsed = seed

        val currentNovel = novel ?: successState?.novel
        val currentSource =
            source ?: (currentNovel?.let { sourceManager.getOrStub(it.source) } as? NovelCatalogueSource)

        suggestionsJob?.cancel()
        suggestionsJob = screenModelScope.launchIO {
            updateSuccessState { it.copy(suggestions = SuggestionState.Loading) }
            try {
                val suggestionsList = java.util.Collections.synchronizedList(mutableListOf<SuggestionItem>())
                val externalMatchedBase = java.util.concurrent.atomic.AtomicBoolean(false)
                val pluginFetchedAny = java.util.concurrent.atomic.AtomicBoolean(false)

                coroutineScope {
                    // Task 1: External Suggestions (AniList/etc)
                    val externalJob = launch {
                        try {
                            val externalResult = suggestionCoordinator.fetchSuggestions(seed, limit = 40)
                            if (externalResult.items.isNotEmpty()) {
                                val externalFiltered = externalResult.items.filter { item ->
                                    val isSelf = SuggestionTitleResolver.isSameProviderEntry(item, currentNovel?.url)
                                    val isFranchise = eu.kanade.tachiyomi.data.suggestions
                                        .SuggestionTitleResolver.isFranchiseDuplicate(
                                            item.title,
                                            seed.primaryTitle,
                                        )
                                    !isSelf && !isFranchise
                                }
                                if (externalFiltered.isNotEmpty()) {
                                    externalMatchedBase.set(externalResult.matchedBase)
                                    synchronized(suggestionsList) {
                                        suggestionsList.addAll(externalFiltered)
                                    }
                                    emitProgressiveSuggestions(suggestionsList, currentNovel)
                                }
                            }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: OutOfMemoryError) {
                            logcat(LogPriority.WARN) {
                                "[NovelScreenModel] External suggestions aborted (out of memory): ${e.message}"
                            }
                        } catch (e: LinkageError) {
                            logcat {
                                "[NovelScreenModel] External suggestions failed (incompatible extension): ${e.message}"
                            }
                        } catch (e: Exception) {
                            logcat { "[NovelScreenModel] External suggestions failed: ${e.message}" }
                        }
                    }

                    // Task 2: Native Related suggestions
                    val relatedJob = if (currentNovel != null && currentSource != null &&
                        currentSource.supportsRelatedNovels
                    ) {
                        launch {
                            try {
                                val relatedOutcome = relatedCoordinator.fetchRelatedSuggestions(
                                    currentNovel,
                                    currentSource,
                                    seed,
                                )
                                if (relatedOutcome is NovelFallbackOutcome.Success &&
                                    relatedOutcome.items.isNotEmpty()
                                ) {
                                    pluginFetchedAny.set(true)
                                    synchronized(suggestionsList) {
                                        suggestionsList.addAll(relatedOutcome.items)
                                    }
                                    emitProgressiveSuggestions(suggestionsList, currentNovel)
                                }
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: OutOfMemoryError) {
                                logcat(LogPriority.WARN) {
                                    "[NovelScreenModel] Native related suggestions aborted (out of memory): ${e.message}"
                                }
                            } catch (e: LinkageError) {
                                logcat {
                                    "[NovelScreenModel] Native related suggestions failed (incompatible extension): ${e.message}"
                                }
                            } catch (e: Exception) {
                                logcat { "[NovelScreenModel] Native related suggestions failed: ${e.message}" }
                            }
                        }
                    } else {
                        null
                    }

                    externalJob.join()
                    relatedJob?.join()

                    // Task 3: Search Fallback suggestions only when external and related returned nothing
                    if (currentNovel != null && currentSource != null && suggestionsList.isEmpty()) {
                        launch {
                            try {
                                val searchOutcome = searchFallbackEngine.fetchSearchFallback(
                                    novel = currentNovel,
                                    source = currentSource,
                                    seed = seed,
                                    maxResults = 40,
                                    onProgress = { progressItems ->
                                        pluginFetchedAny.set(true)
                                        synchronized(suggestionsList) {
                                            val existingUrls = suggestionsList.map { it.providerUrl }.toSet()
                                            val newItems = progressItems.filter { it.providerUrl !in existingUrls }
                                            suggestionsList.addAll(newItems)
                                        }
                                        emitProgressiveSuggestions(suggestionsList, currentNovel)
                                    },
                                )
                                if (searchOutcome is NovelFallbackOutcome.Success && searchOutcome.items.isNotEmpty()) {
                                    pluginFetchedAny.set(true)
                                    synchronized(suggestionsList) {
                                        val existingUrls = suggestionsList.map { it.providerUrl }.toSet()
                                        val newItems = searchOutcome.items.filter { it.providerUrl !in existingUrls }
                                        suggestionsList.addAll(newItems)
                                    }
                                    emitProgressiveSuggestions(suggestionsList, currentNovel)
                                }
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: OutOfMemoryError) {
                                logcat(LogPriority.WARN) {
                                    "[NovelScreenModel] Native search suggestions aborted (out of memory): ${e.message}"
                                }
                            } catch (e: LinkageError) {
                                logcat {
                                    "[NovelScreenModel] Native search suggestions failed (incompatible extension): ${e.message}"
                                }
                            } catch (e: Exception) {
                                logcat { "[NovelScreenModel] Native search suggestions failed: ${e.message}" }
                            }
                        }
                    }
                }

                val finalCombined = synchronized(suggestionsList) {
                    suggestionsList.dedupeByCleanTitle(seed)
                        .filter { item ->
                            val isSelf = SuggestionTitleResolver.isSameProviderEntry(item, currentNovel?.url)
                            val isFranchise = eu.kanade.tachiyomi.data.suggestions
                                .SuggestionTitleResolver.isFranchiseDuplicate(
                                    item.title,
                                    seed.primaryTitle,
                                )
                            !isSelf && !isFranchise
                        }
                        .sortedByDescending { SuggestionSourceWeight.finalScore(it.reason, it.bestMatchScoreFor(seed)) }
                        .take(20)
                }

                val nextState = when {
                    finalCombined.isEmpty() -> {
                        val anyMatched = externalMatchedBase.get() || pluginFetchedAny.get()
                        val message = if (anyMatched) {
                            context.stringResource(MR.strings.suggestions_empty_state_novel)
                        } else {
                            context.stringResource(MR.strings.suggestions_no_match_novel)
                        }
                        SuggestionState.Empty(message)
                    }
                    else -> SuggestionState.Success(finalCombined)
                }
                if (nextState is SuggestionState.Success) {
                    NovelSuggestionsSessionCache.put(novelId, seed, nextState)
                }
                updateSuccessState { it.copy(suggestions = nextState) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: OutOfMemoryError) {
                // Suggestions are decorative: never let a source that exhausted the heap
                // take the whole process down while the user is merely reading an entry.
                logcat(LogPriority.WARN) {
                    "[NovelScreenModel] Suggestions aborted (out of memory): ${e.message}"
                }
                updateSuccessState { it.copy(suggestions = SuggestionState.Empty()) }
            } catch (e: LinkageError) {
                logcat { "NovelScreenModel suggestions fetch failed (incompatible extension): ${e.message}" }
                updateSuccessState {
                    it.copy(suggestions = SuggestionState.Error(e.message ?: "Incompatible extension"))
                }
            } catch (e: Exception) {
                logcat { "NovelScreenModel suggestions fetch failed: ${e.message}" }
                updateSuccessState { it.copy(suggestions = SuggestionState.Error(e.message ?: "Unknown error")) }
            }
        }
    }
    private inline fun updateSuccessState(
        func: (State.Success) -> State.Success,
    ) {
        mutableState.update {
            when (it) {
                State.Loading -> {
                    logcat(LogPriority.DEBUG) {
                        "Dropping updateSuccessState mutation before first Success novel=$novelId"
                    }
                    it
                }
                is State.Success -> func(it)
                    .also(::cacheState)
            }
        }
    }

    private var bookBuildJob: Job? = null

    /**
     * Compiles a local book (.epub / .fb2) into the artifact the moment the title is opened.
     *
     * Local files are finished books, so there is nothing to download and no reason to ask the
     * user: the artifact is built lazily on first open (this doubles as the migration for books
     * that were imported before the artifact existed) and reused afterwards.
     */
    fun ensureLocalBookArtifact(showProgress: Boolean = false) {
        val state = successState ?: return
        if (!localNovelBookArtifactBuilder.isLocalBook(state.novel)) return
        if (bookBuildJob?.isActive == true) return
        if (showProgress) {
            // The compile runs off the main thread and its first progress callback can be seconds
            // away, so the dialog is opened right away instead of leaving the screen silent.
            updateSuccessState {
                it.copy(
                    bookMissingChapterCount = null,
                    bookBuildProgress = eu.kanade.tachiyomi.data.book.novel.NovelBookBuildProgress(
                        phase = eu.kanade.tachiyomi.data.book.novel.NovelBookBuildProgress.Phase.MERGING,
                        done = 0,
                        total = state.chapters.size.coerceAtLeast(1),
                    ),
                )
            }
        }
        bookBuildJob = screenModelScope.launchIO {
            try {
                // The title screen is shown before the chapter list finished syncing. Bailing out on
                // an empty list meant an imported .epub only became a book on the second visit, so
                // the synced chapter flow is awaited here instead of busy-polling the UI state.
                val chapters = withTimeoutOrNull(LOCAL_BOOK_CHAPTERS_TIMEOUT_MS) {
                    getNovelWithChapters.subscribe(novelId)
                        // Reading order (chapterNumber first): raw sourceOrder is newest-first on
                        // sources with "0 = newest" numbering and compiled the book backwards.
                        .map { (_, chapters) -> chapters.sortedByNovelReadingOrder() }
                        .first { it.isNotEmpty() }
                }
                if (chapters == null || chapters.isEmpty()) return@launchIO
                val novel = successState?.novel ?: return@launchIO
                localNovelBookArtifactBuilder.ensureArtifact(
                    novel = novel,
                    chapters = chapters,
                    onProgress = { progress ->
                        updateSuccessState { it.copy(bookBuildProgress = progress) }
                    },
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logcat(LogPriority.ERROR, e) { "Local book artifact build failed for novel=$novelId" }
                // Surface the failure instead of silently leaving the screen without a book.
                screenModelScope.launch {
                    snackbarHostState.showSnackbar(
                        message = context.stringResource(AYMR.strings.novel_book_build_failed),
                    )
                }
            } finally {
                updateSuccessState { it.copy(bookBuildProgress = null) }
            }
        }
    }

    /**
     * Compiles every chapter of this title into a single book artifact.
     *
     * @param downloadMissing downloads the chapters that are not on disk yet instead of refusing.
     * @param deleteSourceChapters removes the per-chapter files once the book is ready.
     * @param buildPartial compiles only the already downloaded chapters up to the first gap.
     */
    fun buildBook(
        downloadMissing: Boolean = false,
        deleteSourceChapters: Boolean = false,
        buildPartial: Boolean = false,
    ) {
        val state = successState ?: return
        if (bookBuildJob?.isActive == true) return
        // Reading order, matching the reader and the exporters (see sortChaptersForExport).
        val sortedChapters = state.chapters.sortedByNovelReadingOrder()
        val chapters = if (buildPartial) {
            sortedChapters.takeWhile { it.id in state.downloadedChapterIds }
        } else {
            sortedChapters
        }
        if (chapters.isEmpty()) return
        // Reported before the job starts: enumerating and downloading chapters takes seconds, and
        // the screen used to stay completely silent until the first progress callback arrived.
        updateSuccessState {
            it.copy(
                bookMissingChapterCount = null,
                bookBuildProgress = eu.kanade.tachiyomi.data.book.novel.NovelBookBuildProgress(
                    phase = eu.kanade.tachiyomi.data.book.novel.NovelBookBuildProgress.Phase.DOWNLOADING,
                    done = 0,
                    total = chapters.size,
                ),
            )
        }
        bookBuildJob = screenModelScope.launchIO {
            try {
                val outcome = novelBookBuilder.build(
                    novel = state.novel,
                    chapters = chapters,
                    downloadMissing = downloadMissing,
                    onProgress = { progress ->
                        updateSuccessState { it.copy(bookBuildProgress = progress) }
                    },
                )
                when (outcome) {
                    is eu.kanade.tachiyomi.data.book.novel.NovelBookBuildOutcome.Built -> {
                        if (deleteSourceChapters) {
                            novelBookBuilder.deleteSourceChapters(state.novel, chapters.map { it.id })
                            syncDownloadedState(deferFilesystemFallback = false)
                        }
                    }
                    is eu.kanade.tachiyomi.data.book.novel.NovelBookBuildOutcome.MissingDownloads -> {
                        updateSuccessState {
                            it.copy(bookMissingChapterCount = outcome.missingChapters.size)
                        }
                    }
                    eu.kanade.tachiyomi.data.book.novel.NovelBookBuildOutcome.NothingToBuild -> Unit
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logcat(LogPriority.ERROR, e) { "Novel book build failed for novel=$novelId" }
            } finally {
                updateSuccessState { it.copy(bookBuildProgress = null) }
            }
        }
    }

    /**
     * Extends the compiled book with the chapters that appeared after the last build.
     *
     * A rebuild would reset every byte offset and therefore the saved position, so new chapters are
     * appended to the existing artifact and the reading position stays valid.
     */
    fun appendBookChapters(
        downloadMissing: Boolean = false,
        deleteSourceChapters: Boolean = false,
    ) {
        val state = successState ?: return
        if (bookBuildJob?.isActive == true) return
        val chapters = state.chapters.sortedByNovelReadingOrder()
        if (chapters.isEmpty()) return
        updateSuccessState {
            it.copy(
                bookMissingChapterCount = null,
                bookBuildProgress = eu.kanade.tachiyomi.data.book.novel.NovelBookBuildProgress(
                    phase = eu.kanade.tachiyomi.data.book.novel.NovelBookBuildProgress.Phase.DOWNLOADING,
                    done = 0,
                    total = chapters.size,
                ),
            )
        }
        bookBuildJob = screenModelScope.launchIO {
            try {
                val outcome = novelBookBuilder.appendNewChapters(
                    novel = state.novel,
                    chapters = chapters,
                    downloadMissing = downloadMissing,
                    onProgress = { progress ->
                        updateSuccessState { it.copy(bookBuildProgress = progress) }
                    },
                )
                when (outcome) {
                    is eu.kanade.tachiyomi.data.book.novel.NovelBookBuildOutcome.Built -> {
                        if (deleteSourceChapters) {
                            novelBookBuilder.deleteSourceChapters(state.novel, chapters.map { it.id })
                            syncDownloadedState(deferFilesystemFallback = false)
                        }
                    }
                    is eu.kanade.tachiyomi.data.book.novel.NovelBookBuildOutcome.MissingDownloads -> {
                        updateSuccessState {
                            it.copy(bookMissingChapterCount = outcome.missingChapters.size)
                        }
                    }
                    eu.kanade.tachiyomi.data.book.novel.NovelBookBuildOutcome.NothingToBuild -> Unit
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logcat(LogPriority.ERROR, e) { "Novel book append failed for novel=$novelId" }
            } finally {
                updateSuccessState { it.copy(bookBuildProgress = null) }
            }
        }
    }

    /** Deletes the per-chapter files the book was compiled from, keeping the artifact. */
    fun deleteBookSourceChapters() {
        val state = successState ?: return
        val chapterIds = state.chapters.map { it.id }
        if (chapterIds.isEmpty()) return
        screenModelScope.launchIO {
            novelBookBuilder.deleteSourceChapters(state.novel, chapterIds)
            syncDownloadedState(deferFilesystemFallback = false)
        }
    }

    fun cancelBookBuild() {
        bookBuildJob?.cancel()
        bookBuildJob = null
        updateSuccessState { it.copy(bookBuildProgress = null) }
    }

    fun dismissBookMissingPrompt() {
        updateSuccessState { it.copy(bookMissingChapterCount = null) }
    }

    /** Switches this title between reading the compiled book and reading single chapters. */
    fun setBookEnabled(enabled: Boolean) {
        val state = successState ?: return
        screenModelScope.launchIO {
            setNovelBookEnabledInteractor.await(state.novel.id, enabled)
        }
    }

    /** Drops the compiled book and returns the title to per-chapter reading. */
    fun deleteBook() {
        val state = successState ?: return
        screenModelScope.launchIO {
            novelBookBuilder.delete(state.novel)
        }
    }

    /**
     * Schedules a debounced, off-main-thread recomputation of chapter action
     * states (translate/download icons).  This is intentionally decoupled from
     * [updateSuccessState] because the resolution touches the filesystem
     * (translation cache + translated-download existence checks) for every
     * chapter, which is prohibitively expensive to run on every state update.
     */
    private fun refreshChapterActionStatesAsync(delayMs: Long = 300L) {
        chapterActionStatesJob?.cancel()
        chapterActionStatesJob = screenModelScope.launchIO {
            delay(delayMs)
            val current = successState ?: return@launchIO
            val readerSettings = resolveProfileReaderSettings(current.novel.source)
            val resolved = current.withResolvedChapterActionStates(readerSettings = readerSettings)
            if (resolved.chapterActionStates != current.chapterActionStates ||
                resolved.geminiEnabled != current.geminiEnabled ||
                resolved.translatedDownloadFormat != current.translatedDownloadFormat
            ) {
                mutableState.update {
                    when (it) {
                        State.Loading -> it
                        is State.Success -> it.copy(
                            geminiEnabled = resolved.geminiEnabled,
                            translatedDownloadFormat = resolved.translatedDownloadFormat,
                            chapterActionStates = resolved.chapterActionStates,
                        ).also(::cacheState)
                    }
                }
            }
        }
    }

    private fun updateChapterState(
        novel: Novel,
        chapters: List<NovelChapter>,
    ) {
        val chapterIds = chapters.mapTo(mutableSetOf()) { it.id }
        val chapterUrls = chapters.mapTo(mutableSetOf()) { it.url }
        updateSuccessState { current ->
            if (current.novel.id != novel.id) {
                current
            } else {
                current.copy(
                    novel = novel,
                    chapters = chapters,
                    selectedChapterIds = current.selectedChapterIds.intersect(chapterIds),
                    downloadedChapterIds = current.downloadedChapterIds.intersect(chapterIds),
                    downloadingChapterIds = current.downloadingChapterIds.intersect(chapterIds),
                    chapterPageVisibleUrls = if (current.chapterPageEnabled) {
                        current.chapterPageVisibleUrls.intersect(chapterUrls)
                    } else {
                        emptySet()
                    },
                    hasCompletedChapterRefresh = true,
                )
            }
        }
    }

    private fun maybeNormalizeNovelBranchSelection() {
        val state = successState ?: return
        val normalizedExcludedScanlators = resolveDeferredDefaultNovelExcludedScanlators(
            shouldAttemptAutoSelection = true,
            storedExcludedScanlators = state.excludedScanlators,
            availableScanlators = state.availableScanlators,
            scanlatorChapterCounts = state.scanlatorChapterCounts,
        ) ?: return
        if (normalizedExcludedScanlators == state.excludedScanlators) return
        applyNovelExcludedScanlators(normalizedExcludedScanlators)
    }

    private fun applyNovelExcludedScanlators(excludedScanlators: Set<String>) {
        val state = successState ?: return
        if (excludedScanlators == state.excludedScanlators) return

        updateSuccessState {
            it.copy(excludedScanlators = excludedScanlators)
        }

        scanlatorSelectionJob?.cancel()
        scanlatorSelectionJob = screenModelScope.launchIO {
            setNovelExcludedScanlators.await(novelId, excludedScanlators)

            // Refresh chapters immediately so branch switches don't wait for flow invalidation.
            val chapters = getNovelWithChapters.awaitChapters(novelId, applyScanlatorFilter = true)
            val chapterIds = chapters.mapTo(mutableSetOf()) { chapter -> chapter.id }
            val chapterUrls = chapters.mapTo(mutableSetOf()) { chapter -> chapter.url }
            updateSuccessState {
                it.copy(
                    chapters = chapters,
                    selectedChapterIds = it.selectedChapterIds.intersect(chapterIds),
                    downloadedChapterIds = it.downloadedChapterIds.intersect(chapterIds),
                    downloadingChapterIds = it.downloadingChapterIds.intersect(chapterIds),
                    chapterPageVisibleUrls = if (it.chapterPageEnabled) {
                        it.chapterPageVisibleUrls.intersect(chapterUrls)
                    } else {
                        emptySet()
                    },
                )
            }
            refreshChapterActionStatesAsync(delayMs = 100L)
        }
    }

    private fun resolveCachedReaderSettings(sourceId: Long): NovelReaderSettings {
        return readerSettingsCache ?: novelReaderPreferences.resolveSettings(sourceId).also { readerSettingsCache = it }
    }

    private suspend fun resolveProfileReaderSettings(
        sourceId: Long,
        rules: List<ReplaceRule>? = null,
        fallbackOnError: Boolean = true,
    ): NovelReaderSettings {
        val base = novelReaderPreferences.resolveSettings(sourceId)
        val enabledRules = rules ?: novelReaderPreferences.enabledReplaceRules()
        val resolved = if (fallbackOnError) {
            try {
                translationQueueManager.readerProfileSettings(base, novelId, enabledRules)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                base
            }
        } else {
            translationQueueManager.readerProfileSettings(base, novelId, enabledRules)
        }
        readerSettingsCache = resolved
        return resolved
    }

    private fun syncDownloadedState(deferFilesystemFallback: Boolean = true) {
        val state = successState ?: return
        val requestVersion = downloadedStateVersion.incrementAndGet()

        downloadedStateJob?.cancel()

        downloadedStateJob = screenModelScope.launchIO {
            if (deferFilesystemFallback) {
                delay(500)
            }

            var downloadedIds = emptySet<Long>()

            val cachedIds = if (deferFilesystemFallback) {
                downloadCache?.getDownloadedChapterIds(state.novel.id)
            } else {
                null
            }
            if (cachedIds != null && !hasVerifiedDiskDownloadsOnce) {
                // One cheap batch listing per screen open reconciles externally-deleted files
                // (manual deletion from a file manager) instead of trusting the persistent cache.
                hasVerifiedDiskDownloadsOnce = true
                val elapsed = measureTimeMillis {
                    downloadedIds = resolveDownloadedChapterIds(state.novel, state.chapters)
                }
                logcat(LogPriority.DEBUG) {
                    "Novel downloaded-state sync: novel=${state.novel.id}, revalidated=true, count=${downloadedIds.size}, elapsedMs=$elapsed"
                }
                downloadCache?.updateChapterIds(state.novel.id, downloadedIds)
            } else if (cachedIds != null) {
                downloadedIds = cachedIds.intersect(state.chapters.map { it.id }.toSet())
                logcat(LogPriority.DEBUG) {
                    "Novel downloaded-state sync: novel=${state.novel.id}, from_cache=true, count=${downloadedIds.size}"
                }
            } else {
                // Cache miss: always fall back to a filesystem scan so that downloads present on
                // disk (e.g. under legacy/STABLE_ID folder schemes) are re-indexed and synced into
                // the app instead of being silently skipped.
                logcat(LogPriority.DEBUG) {
                    "Novel downloaded-state sync: novel=${state.novel.id}, cache_miss=true, filesystem_fallback=true, deferred=$deferFilesystemFallback"
                }
                val elapsed = measureTimeMillis {
                    downloadedIds = resolveDownloadedChapterIds(state.novel, state.chapters)
                }
                if (downloadedStateVersion.get() != requestVersion) return@launchIO
                logcat(LogPriority.DEBUG) {
                    "Novel downloaded-state sync: novel=${state.novel.id}, from_fs=true, count=${downloadedIds.size}, elapsedMs=$elapsed"
                }
                downloadCache?.updateChapterIds(state.novel.id, downloadedIds)
            }

            if (downloadedStateVersion.get() != requestVersion) return@launchIO
            updateSuccessState {
                if (downloadedIds == it.downloadedChapterIds) {
                    it
                } else {
                    it.copy(downloadedChapterIds = downloadedIds)
                }
            }
            maybeOfferDownloadsCleanup()
        }
    }

    internal fun handleDownloadCacheEvent(event: NovelDownloadCacheEvent) {
        when (event) {
            is NovelDownloadCacheEvent.ChaptersChanged -> {
                enqueueBatchDownloadEvent(event)
            }
            NovelDownloadCacheEvent.InvalidateAll -> {
                val restoredIds = restoredDownloadedChapterIds
                if (restoredIds != null && successState != null) {
                    // Coalesce: the state was just restored from the session cache, so trust its
                    // downloaded ids instead of forcing a filesystem fallback scan on every open.
                    // The flag is one-shot: later genuine InvalidateAll events rescan as before.
                    restoredDownloadedChapterIds = null
                    updateSuccessState { current ->
                        val ids = restoredIds.intersect(current.chapters.mapTo(mutableSetOf()) { it.id })
                        if (ids == current.downloadedChapterIds) {
                            current
                        } else {
                            current.copy(downloadedChapterIds = ids)
                        }
                    }
                } else {
                    syncDownloadedState(deferFilesystemFallback = false)
                }
            }
            is NovelDownloadCacheEvent.NovelRemoved -> {
                updateDownloadedStateForRemovedNovel(event.novelId)
            }
        }
    }

    private fun updateDownloadedStateFromCacheEvent(event: NovelDownloadCacheEvent.ChaptersChanged) {
        val state = successState ?: return
        if (event.novelId != state.novel.id) return
        val knownChapterIds = state.chapters.asSequence().map { it.id }.toSet()
        val affectedChapterIds = event.chapterIds.intersect(knownChapterIds)
        if (affectedChapterIds.isEmpty()) return
        downloadedStateVersion.incrementAndGet()

        updateSuccessState {
            val downloadedChapterIds = if (event.downloaded) {
                it.downloadedChapterIds + affectedChapterIds
            } else {
                it.downloadedChapterIds - affectedChapterIds
            }
            if (downloadedChapterIds == it.downloadedChapterIds) {
                it
            } else {
                it.copy(downloadedChapterIds = downloadedChapterIds)
            }
        }
    }

    private fun updateDownloadedStateForRemovedNovel(novelId: Long) {
        val state = successState ?: return
        if (state.novel.id != novelId) return
        downloadedStateVersion.incrementAndGet()
        updateSuccessState {
            if (it.downloadedChapterIds.isEmpty()) {
                it
            } else {
                it.copy(downloadedChapterIds = emptySet())
            }
        }
    }

    private fun enqueueBatchDownloadEvent(event: NovelDownloadCacheEvent.ChaptersChanged) {
        val state = successState ?: return
        if (event.novelId != state.novel.id) return

        synchronized(downloadBatchLock) {
            pendingDownloadBatchEvents += event
        }

        downloadBatchCollectionJob?.cancel()
        downloadBatchCollectionJob = screenModelScope.launchIO {
            delay(200L) // coalesce rapid events within 200ms window

            val batch: List<NovelDownloadCacheEvent.ChaptersChanged>
            synchronized(downloadBatchLock) {
                batch = pendingDownloadBatchEvents.toList()
                pendingDownloadBatchEvents.clear()
            }

            if (batch.isEmpty()) return@launchIO
            val currentIds = successState?.downloadedChapterIds ?: return@launchIO
            val novelId = state.novel.id
            val mergedIds = mergeDownloadBatchEvents(novelId, currentIds, batch)

            downloadedStateVersion.incrementAndGet()
            updateSuccessState {
                if (mergedIds == it.downloadedChapterIds) {
                    it
                } else {
                    it.copy(downloadedChapterIds = mergedIds)
                }
            }
        }
    }

    private fun State.Success.withResolvedChapterActionStates(
        readerSettings: NovelReaderSettings = resolveCachedReaderSettings(novel.source),
        queueState: NovelDownloadQueueState = NovelDownloadQueueManager.state.value,
    ): State.Success {
        readerSettingsCache = readerSettings
        val translationCacheRequirements = readerSettings.toTranslationCacheRequirements(
            replaceRulesFingerprint = replaceRulesFingerprint(novelReaderPreferences.enabledReplaceRules()),
        )
        val translatedCacheChapterIds = NovelReaderTranslationDiskCacheStore.chapterIds(
            chapters.map { it.id },
            translationCacheRequirements,
        )
        val translatedDownloadFormat = novelReaderPreferences.translatedDownloadFormat(novel.id)
        val translatedQueueChapterIds = resolveTranslatedQueueChapterIds(
            queueState = queueState,
            novelId = novel.id,
            format = translatedDownloadFormat,
        )
        val translatedDownloadedIds = novelTranslatedDownloadManager.getTranslatedChapterIds(
            novel = novel,
            chapters = chapters,
            format = translatedDownloadFormat,
        )
        val translatingChapterId = translationQueueManager.activeTranslation.value?.chapterId

        return copy(
            geminiEnabled = readerSettings.geminiEnabled,
            translatedDownloadFormat = translatedDownloadFormat,
            chapterActionStates = buildNovelChapterActionUiStates(
                geminiEnabled = readerSettings.geminiEnabled,
                chapters = chapters,
                translatedDownloadFormat = translatedDownloadFormat,
                hasTranslationCache = { chapter ->
                    chapter.id in translatedCacheChapterIds
                },
                isTranslatedDownloaded = { chapter ->
                    chapter.id in translatedDownloadedIds
                },
                isTranslatedDownloading = { chapter ->
                    chapter.id in translatedQueueChapterIds
                },
                isTranslating = { chapter ->
                    chapter.id == translatingChapterId || chapter.id in queuedChapterIds
                },
            ),
        )
    }

    private fun resolveTranslatedQueueChapterIds(
        queueState: NovelDownloadQueueState,
        novelId: Long,
        format: NovelTranslatedDownloadFormat,
    ): Set<Long> {
        val queueFormat = when (format) {
            NovelTranslatedDownloadFormat.TXT -> eu.kanade.tachiyomi.data.download.novel.NovelQueuedDownloadFormat.TXT
            NovelTranslatedDownloadFormat.DOCX -> eu.kanade.tachiyomi.data.download.novel.NovelQueuedDownloadFormat.DOCX
        }
        return queueState.tasks
            .asSequence()
            .filter { task ->
                task.novel.id == novelId &&
                    task.type == NovelQueuedDownloadType.TRANSLATED &&
                    task.format == queueFormat &&
                    (
                        task.status == NovelQueuedDownloadStatus.QUEUED ||
                            task.status == NovelQueuedDownloadStatus.DOWNLOADING
                        )
            }
            .map { it.chapter.id }
            .toSet()
    }

    private fun updateNewChapterIds(
        addedIds: Iterable<Long> = emptyList(),
        clearedIds: Iterable<Long> = emptyList(),
    ) {
        updateSuccessState { successState ->
            successState.copy(
                newChapterIds = mergeNewItemIds(
                    existingNewItemIds = successState.newChapterIds,
                    addedItemIds = addedIds,
                    clearedItemIds = clearedIds,
                ),
            )
        }
    }

    private fun notifyQueueStarted(addedCount: Int) {
        if (addedCount <= 0) return
    }

    private fun maybeNotifyQueueState(summary: QueueNotifySummary) {
        return
    }

    fun toggleFavorite() {
        val novel = successState?.novel ?: return
        screenModelScope.launchIO {
            if (novel.favorite) {
                updateNovel.await(
                    NovelUpdate(
                        id = novel.id,
                        favorite = false,
                        dateAdded = 0L,
                    ),
                )
                return@launchIO
            }

            val added = updateNovel.await(
                NovelUpdate(
                    id = novel.id,
                    favorite = true,
                    dateAdded = Instant.now().toEpochMilli(),
                ),
            )
            if (!added) return@launchIO

            setNovelDefaultChapterFlags.await(novel)

            val categories = getCategories()
            val defaultCategoryId = libraryPreferences.defaultNovelCategory().get().toLong()
            val defaultCategory = categories.find { it.id == defaultCategoryId }
            when {
                defaultCategory != null -> moveNovelToCategories(novel.id, listOf(defaultCategory.id))
                defaultCategoryId == 0L || categories.isEmpty() -> moveNovelToCategories(novel.id, emptyList())
                else -> {
                    isFromChangeCategory = true
                    showChangeCategoryDialog()
                }
            }
        }
    }

    private suspend fun getCategories(): List<Category> {
        return getNovelCategories.await()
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

    private suspend fun moveNovelToCategories(novelId: Long, categoryIds: List<Long>) {
        setNovelCategories.await(novelId, categoryIds)
    }

    fun showChangeCategoryDialog() {
        val novel = successState?.novel ?: return
        screenModelScope.launchIO {
            val categories = getCategories()
            val selection = getNovelCategoryIds(novel)
            updateSuccessState { successState ->
                successState.copy(
                    dialog = Dialog.ChangeCategory(
                        novel = novel,
                        initialSelection = categories.mapAsCheckboxState { it.id in selection }.toImmutableList(),
                    ),
                )
            }
        }
    }

    private suspend fun getNovelCategoryIds(novel: Novel): List<Long> {
        return getNovelCategories.await(novel.id)
            .map { it.id }
    }

    fun moveNovelToCategoriesAndAddToLibrary(novel: Novel, categoryIds: List<Long>) {
        screenModelScope.launchIO {
            setNovelCategories.await(novel.id, categoryIds)
            if (!novel.favorite) {
                updateNovel.await(
                    NovelUpdate(
                        id = novel.id,
                        favorite = true,
                        dateAdded = Instant.now().toEpochMilli(),
                    ),
                )
            }
        }
    }

    private fun isLikelyWebViewLoginRequired(
        source: NovelSource,
        novel: Novel,
        chapterCount: Int,
    ): Boolean {
        val supportsWebLogin = source is NovelSiteSource || source is NovelWebUrlSource
        return supportsWebLogin &&
            chapterCount == 0 &&
            novel.description.isNullOrBlank() &&
            novel.url.isNotBlank()
    }

    private fun logRefreshSnapshot(
        stage: String,
        source: NovelSource,
        novel: Novel,
        chapterCount: Int,
        manualFetch: Boolean,
    ) {
        logcat {
            "Novel refresh snapshot stage=$stage id=${novel.id} source=${source.name} " +
                "manualFetch=$manualFetch chapters=$chapterCount initialized=${novel.initialized} " +
                "descriptionBlank=${novel.description.isNullOrBlank()}"
        }
    }

    fun refreshChapters(
        manualFetch: Boolean = true,
        refreshNovel: Boolean = true,
        refreshChapters: Boolean = true,
    ) {
        val state = successState ?: return
        screenModelScope.launchIO {
            logRefreshSnapshot(
                stage = "refresh-start",
                source = state.source,
                novel = state.novel,
                chapterCount = state.chapters.size,
                manualFetch = manualFetch,
            )
            updateSuccessState { it.copy(isRefreshingData = true) }
            try {
                supervisorScope {
                    val tasks = listOf(
                        async {
                            if (refreshNovel) {
                                runCatching {
                                    fetchNovelFromSource(state, manualFetch)
                                }.onFailure { error ->
                                    handleRefreshError(error, state)
                                }
                            }
                        },
                        async {
                            if (refreshChapters) {
                                runCatching {
                                    fetchChaptersFromSource(state, manualFetch)
                                }.onFailure { error ->
                                    handleRefreshError(error, state)
                                }
                            }
                        },
                    )
                    tasks.awaitAll()
                }
                successState?.let { latest ->
                    logRefreshSnapshot(
                        stage = "refresh-end",
                        source = latest.source,
                        novel = latest.novel,
                        chapterCount = latest.chapters.size,
                        manualFetch = manualFetch,
                    )
                }
            } finally {
                updateSuccessState { it.copy(isRefreshingData = false) }
            }
        }
    }

    private suspend fun handleRefreshError(
        error: Throwable,
        state: State.Success?,
    ) {
        if (error is CancellationException) throw error
        logcat(LogPriority.WARN, error) {
            "Novel refresh failed for novelId=$novelId"
        }
        val likelyWebViewLoginRequired = state?.let {
            isLikelyWebViewLoginRequired(
                source = it.source,
                novel = it.novel,
                chapterCount = it.chapters.size,
            )
        } ?: false
        val message = resolveNovelRefreshErrorMessage(
            error = error,
            likelyWebViewLoginRequired = likelyWebViewLoginRequired,
        )
        if (message == null) {
            logcat {
                "Suppressed refresh snackbar for novelId=$novelId due to likely WebView login requirement"
            }
            return
        }
        snackbarHostState.showSnackbar(message = message)
    }

    private suspend fun fetchNovelFromSource(
        state: State.Success,
        manualFetch: Boolean,
    ) {
        // PERF: resolve the rating concurrently with the details fetch instead of serializing
        // it behind the network round-trip + DB write below.
        refreshNovelRating(
            state = state,
            forceRefresh = manualFetch,
        )
        // PERF: short-lived details cache (mirrors recentChapterListCache) so re-opening a
        // title shortly after a refresh does not re-hit the network; manual refresh bypasses
        // the read but still refreshes the entry with the fresh response.
        val detailsCacheKey = state.novel.id
        val cachedNovel = if (!manualFetch) recentNovelDetailsCache[detailsCacheKey] else null
        val networkNovel = if (cachedNovel != null) {
            logcat(LogPriority.DEBUG) {
                "TADAMI_PERF_NOVEL_TITLE using-novel-details-cache id=$detailsCacheKey"
            }
            cachedNovel
        } else {
            val fresh = state.source.getNovelDetails(state.novel.toSNovel())
            // Only cache responses that actually carried details; failed/empty parses must
            // not poison the cache.
            if (fresh.initialized) {
                recentNovelDetailsCache.put(detailsCacheKey, fresh)
            }
            fresh
        }
        logcat {
            "Fetched novel details for id=${state.novel.id} source=${state.source.name}, " +
                "initialized=${networkNovel.initialized}, " +
                "descriptionBlank=${networkNovel.description.isNullOrBlank()}, " +
                "genreCount=${networkNovel.getGenres()?.size ?: 0}, manualFetch=$manualFetch"
        }
        updateNovel.awaitUpdateFromSource(
            localNovel = state.novel,
            remoteNovel = networkNovel,
            manualFetch = manualFetch,
        )
        // Sync in-memory state so the UI immediately reflects fetched details
        // (Fix: previously only the DB was updated, leaving the UI stale)
        val remoteTitle = try {
            networkNovel.title
        } catch (_: UninitializedPropertyAccessException) {
            ""
        }
        val resolvedTitle = if (remoteTitle.isEmpty() || state.novel.favorite) null else remoteTitle
        val shouldUpdateCover = manualFetch ||
            state.novel.thumbnailUrl.isNullOrEmpty() ||
            !state.novel.initialized ||
            (state.novel.isLocal() && LocalNovelIntegrity.isMangaLocalStorageCoverUrl(state.novel.thumbnailUrl))
        val remoteThumbnail = if (state.novel.isLocal()) {
            LocalNovelIntegrity.sanitizeLocalNovelThumbnailUrl(networkNovel.thumbnail_url)
                ?.takeIf { it.isNotEmpty() }
        } else {
            networkNovel.thumbnail_url?.takeIf { it.isNotEmpty() }
        }
        updateSuccessState { current ->
            if (current.novel.id != state.novel.id) return@updateSuccessState current
            current.copy(
                novel = current.novel.copy(
                    title = resolvedTitle ?: current.novel.title,
                    author = networkNovel.author,
                    description = normalizeNovelDescription(networkNovel.description),
                    genre = networkNovel.getGenres(),
                    status = networkNovel.status.toLong(),
                    thumbnailUrl = if (shouldUpdateCover) {
                        remoteThumbnail
                    } else {
                        current.novel.thumbnailUrl
                    },
                    initialized = true,
                    updateStrategy = networkNovel.update_strategy,
                    coverLastModified = if (shouldUpdateCover && !remoteThumbnail.isNullOrEmpty()) {
                        Instant.now().toEpochMilli()
                    } else {
                        current.novel.coverLastModified
                    },
                ),
                rating = current.rating,
            )
        }
    }

    private fun refreshNovelRating(
        state: State.Success?,
        forceRefresh: Boolean,
    ) {
        if (state == null) return
        screenModelScope.launchIO {
            val rating = novelRatingFetcher.await(
                source = state.source,
                novel = state.novel,
                forceRefresh = forceRefresh,
            )
            logcat {
                "Resolved novel rating for id=${state.novel.id} source=${state.source.name}, rating=$rating"
            }
            updateSuccessState { current ->
                if (current.novel.id != state.novel.id) current else current.copy(rating = rating)
            }
        }
    }

    private suspend fun fetchChaptersFromSource(
        state: State.Success,
        manualFetch: Boolean,
    ) {
        if (fetchChapterPageIfNeeded(state = state, page = state.chapterPageCurrent, manualFetch = manualFetch)) {
            return
        }

        // PERF instrumentation
        val getStart = System.currentTimeMillis()
        logcat(LogPriority.DEBUG) { "TADAMI_PERF_NOVEL_TITLE getChapterList-start id=${state.novel.id}" }

        // Use short-lived cache unless this is an explicit user refresh
        val cacheKey = state.novel.id
        val cached = if (!manualFetch) recentChapterListCache[cacheKey] else null
        val sourceChapters = if (cached != null && (System.currentTimeMillis() - cached.first) < 90_000L) {
            logcat(LogPriority.DEBUG) { "TADAMI_PERF_NOVEL_TITLE using-chapter-cache id=$cacheKey" }
            cached.second
        } else {
            val fresh = state.source.getChapterList(state.novel.toSNovel())
            if (!manualFetch) {
                recentChapterListCache[cacheKey] = System.currentTimeMillis() to fresh
            }
            fresh
        }
        val getMs = System.currentTimeMillis() - getStart
        logcat(LogPriority.DEBUG) {
            "TADAMI_PERF_NOVEL_TITLE getChapterList-done id=${state.novel.id} count=${sourceChapters.size} took=${getMs}ms manual=$manualFetch"
        }

        // Preview for display only
        val preview = sourceChapters.mapIndexed { idx, s ->
            NovelChapter(
                id = -(1000000000L + idx),
                novelId = state.novel.id,
                read = false,
                bookmark = false,
                lastPageRead = 0L,
                dateFetch = 0L,
                sourceOrder = 0L,
                url = s.url,
                name = s.name,
                dateUpload = s.date_upload,
                chapterNumber = s.chapter_number.toDouble(),
                scanlator = s.scanlator,
                lastModifiedAt = 0L,
                version = 0L,
            )
        }
        updateSuccessState { current ->
            if (current.novel.id == state.novel.id) {
                current.copy(chapterSourcePreview = preview)
            } else {
                current
            }
        }
        logcat(LogPriority.DEBUG) {
            "TADAMI_PERF_NOVEL_TITLE preview-pushed id=${state.novel.id} count=${preview.size}"
        }

        logcat {
            "Fetched chapters for id=${state.novel.id} source=${state.source.name}, " +
                "count=${sourceChapters.size}, manualFetch=$manualFetch"
        }
        if (isLikelyWebViewLoginRequired(state.source, state.novel, sourceChapters.size)) {
            logcat(LogPriority.WARN) {
                "Novel ${state.novel.id} (${state.source.name}) likely requires " +
                    "WebView login after fetch: chapters=0, descriptionBlank=true"
            }
        }

        // Local novel with 0 source chapters: purge cached ghosts (history cascades on chapter delete).
        // SyncNovelChaptersWithSource throws NoChaptersException without deleting existing rows.
        if (
            LocalNovelIntegrity.shouldPurgeChaptersOnEmptyLocalSource(
                isLocalSource = state.novel.isLocal(),
                sourceChapterCount = sourceChapters.size,
                cachedChapterCount = state.chapters.size,
            )
        ) {
            purgeGhostLocalNovelChapters(state)
            return
        }
        if (sourceChapters.isEmpty() && state.novel.isLocal()) {
            // No cached chapters either — still clear previews and mark refresh complete.
            updateSuccessState { current ->
                if (current.novel.id != state.novel.id) {
                    current
                } else {
                    current.copy(
                        chapters = emptyList(),
                        chapterSourcePreview = emptyList(),
                        hasCompletedChapterRefresh = true,
                    )
                }
            }
            return
        }

        val syncStart = System.currentTimeMillis()
        val newChapters = syncNovelChaptersWithSource.await(
            rawSourceChapters = sourceChapters,
            novel = state.novel,
            source = state.source,
            manualFetch = manualFetch,
        )
        val syncMs = System.currentTimeMillis() - syncStart
        logcat(LogPriority.DEBUG) {
            "TADAMI_PERF_NOVEL_TITLE syncNovelChapters-done id=${state.novel.id} new=${newChapters.size} took=${syncMs}ms"
        }
        logcat(LogPriority.DEBUG) {
            "Synced chapters for id=${state.novel.id} source=${state.source.name}, " +
                "newCount=${newChapters.size}, manualFetch=$manualFetch"
        }

        // push real and clear preview
        updateSuccessState { current ->
            if (current.novel.id == state.novel.id) {
                current.copy(
                    chapterSourcePreview = null,
                )
            } else {
                current
            }
        }
        updateNewChapterIds(
            addedIds = newChapters.asSequence()
                .filterNot { it.read }
                .map { it.id }
                .toList(),
        )
    }

    /**
     * Removes DB chapters for a local novel that no longer resolves to supported files.
     * History rows cascade-delete via FK on chapter_id.
     */
    private suspend fun purgeGhostLocalNovelChapters(state: State.Success) {
        val existing = novelChapterRepository.getChapterByNovelId(state.novel.id)
        if (existing.isNotEmpty()) {
            logcat(LogPriority.WARN) {
                "Purging ${existing.size} ghost local-novel chapter(s) for id=${state.novel.id} url=${state.novel.url}"
            }
            novelChapterRepository.removeChaptersWithIds(existing.map { it.id })
        }
        recentChapterListCache.remove(state.novel.id)
        recentNovelDetailsCache.remove(state.novel.id)
        updateSuccessState { current ->
            if (current.novel.id != state.novel.id) {
                current
            } else {
                current.copy(
                    chapters = emptyList(),
                    chapterSourcePreview = emptyList(),
                    hasCompletedChapterRefresh = true,
                    resumeChapterId = null,
                    newChapterIds = emptySet(),
                    selectedChapterIds = emptySet(),
                )
            }
        }
    }

    fun selectChapterPage(page: Int) {
        val state = successState ?: return
        if (!state.chapterPageEnabled) return

        val totalPages = state.chapterPageTotal.coerceAtLeast(1)
        val targetPage = page.coerceIn(1, totalPages)
        if (targetPage == state.chapterPageCurrent && state.chapterPageVisibleUrls.isNotEmpty()) {
            return
        }

        updateSuccessState {
            it.copy(chapterPageLoading = true)
        }

        screenModelScope.launchIO {
            runCatching {
                fetchChapterPageIfNeeded(
                    state = state,
                    page = targetPage,
                    manualFetch = true,
                )
            }.onSuccess { handled ->
                if (!handled) {
                    updateSuccessState { current ->
                        current.copy(chapterPageLoading = false)
                    }
                }
            }.onFailure { error ->
                handleRefreshError(error, successState)
                updateSuccessState { current ->
                    current.copy(chapterPageLoading = false)
                }
            }
        }
    }

    private suspend fun fetchChapterPageIfNeeded(
        state: State.Success,
        page: Int,
        manualFetch: Boolean,
    ): Boolean {
        if (!state.chapterPageEnabled) return false

        val nominalSize = state.chapterPageNominalSize.takeIf { it > 0 }
            ?: state.chapterPageVisibleUrls.size.takeIf { it > 0 }
            ?: return false
        val sortedChapters = state.chapters.sortedWith(Comparator(getNovelChapterSort(state.novel)))
        if (sortedChapters.isEmpty()) return false

        val totalPages = ((sortedChapters.size + nominalSize - 1) / nominalSize).coerceAtLeast(1)
        val targetPage = page.coerceIn(1, totalPages)
        val visibleUrls = sortedChapters
            .drop((targetPage - 1) * nominalSize)
            .take(nominalSize)
            .mapTo(mutableSetOf()) { it.url }

        updateSuccessState { current ->
            if (current.novel.id != state.novel.id) return@updateSuccessState current
            current.copy(
                chapterPageCurrent = targetPage,
                chapterPageTotal = totalPages,
                chapterPageLoading = false,
                chapterPageEstimatedTotal = sortedChapters.size,
                chapterPageNominalSize = nominalSize,
                chapterPageVisibleUrls = visibleUrls,
            )
        }
        return true
    }

    private fun NovelSource.isJaomixPagedSource(): Boolean {
        // Capability interface: sources are registered wrapped in NovelConfigurableJsSource, so a
        // cast to the concrete NovelJsSource never succeeded here.
        return (this as? NovelJaomixPagedSource)?.isJaomixPagedPlugin() == true
    }

    /**
     * Resolves the chapter a list action was performed on.
     *
     * The rendered rows come from `chapterSourcePreview ?: chapters`, and with chapter paging they
     * are a window over the full list, while the actions only ever looked at `chapters`. Whenever an
     * id was missing there the action returned before touching the database, so the button did
     * nothing at all and the card kept its old state - which is what the contents list of a compiled
     * book shows. The rendered rows are consulted first and the database answers for everything else.
     */
    private suspend fun resolveActionableChapter(chapterId: Long): NovelChapter? {
        val state = successState
        return state?.chapters?.firstOrNull { it.id == chapterId }
            ?: state?.chapterSourcePreview?.firstOrNull { it.id == chapterId }
            ?: novelChapterRepository.getChapterById(chapterId)
    }

    fun toggleChapterRead(chapterId: Long) {
        screenModelScope.launchIO {
            val chapter = resolveActionableChapter(chapterId) ?: return@launchIO
            val newRead = !chapter.read
            val shouldEmitReadEvent = !chapter.read && newRead
            val stateSnapshot = successState
            val shouldEmitCompletion = shouldEmitReadEvent &&
                stateSnapshot != null &&
                !stateSnapshot.chapterPageEnabled &&
                stateSnapshot.chapters.isNotEmpty() &&
                stateSnapshot.chapters.all { it.read || it.id == chapterId }
            if (!newRead) {
                val remaining = novelChapterRepository.getChapterByNovelId(novelId, applyScanlatorFilter = true)
                if (remaining.none { it.id != chapterId && (it.read || it.lastPageRead > 0L) }) {
                    runCatching { novelHistoryRepository.resetHistoryByNovelId(novelId) }
                    updateSuccessState { it.copy(resumeChapterId = null) }
                }
            }
            novelChapterRepository.updateChapter(
                NovelChapterUpdate(
                    id = chapterId,
                    read = newRead,
                    lastPageRead = if (!newRead) 0L else null,
                ),
            )
            if (newRead) {
                updateNewChapterIds(clearedIds = listOf(chapterId))
            }
            if (shouldEmitReadEvent) {
                runCatching {
                    if (eu.kanade.domain.easteregg.aurora.AuroraNight.isVeilThin()) {
                        val manager = Injekt.get<eu.kanade.domain.easteregg.aurora.AuroraHeartManager>()
                        manager.registerNightAction()
                    }
                }
                eventBus?.tryEmit(
                    AchievementEvent.NovelChapterRead(
                        novelId = chapter.novelId,
                        chapterNumber = chapter.chapterNumber.toInt(),
                    ),
                )
                if (shouldEmitCompletion) {
                    if (stateSnapshot?.novel?.completedAt == null) {
                        runCatching {
                            novelRepository.updateNovel(
                                tachiyomi.domain.entries.novel.model.NovelUpdate(
                                    id = novelId,
                                    completedAt = System.currentTimeMillis(),
                                ),
                            )
                        }
                    }
                    eventBus?.tryEmit(AchievementEvent.NovelCompleted(chapter.novelId))
                }
                activityDataRepository.recordReading(
                    id = chapter.id,
                    chaptersCount = 1,
                    durationMs = 0L,
                )
            }
            if (newRead) {
                maybeDeleteReadDownloads(listOf(chapter))
                maybeOfferDownloadsCleanup()
                maybeTrackMarkedRead(chapter.chapterNumber)
            }
        }
    }

    fun toggleChapterBookmark(chapterId: Long) {
        screenModelScope.launchIO {
            val chapter = resolveActionableChapter(chapterId) ?: return@launchIO
            novelChapterRepository.updateChapter(
                NovelChapterUpdate(
                    id = chapterId,
                    bookmark = !chapter.bookmark,
                ),
            )
        }
    }

    /**
     * @throws IllegalStateException if the swipe action is [LibraryPreferences.NovelSwipeAction.Disabled]
     */
    fun chapterSwipe(chapterId: Long, swipeAction: LibraryPreferences.NovelSwipeAction) {
        when (swipeAction) {
            LibraryPreferences.NovelSwipeAction.ToggleRead -> toggleChapterRead(chapterId)
            LibraryPreferences.NovelSwipeAction.ToggleBookmark -> toggleChapterBookmark(chapterId)
            LibraryPreferences.NovelSwipeAction.Download -> toggleChapterDownload(chapterId)
            LibraryPreferences.NovelSwipeAction.Disabled -> throw IllegalStateException()
        }
    }

    fun toggleAllChaptersRead() {
        val chapters = successState?.chapters ?: return
        if (chapters.isEmpty()) return
        val markRead = chapters.any { !it.read }
        val chaptersBecomingRead = if (markRead) chapters.filter { !it.read } else emptyList()
        screenModelScope.launchIO {
            novelChapterRepository.updateAllChapters(
                chapters.map {
                    NovelChapterUpdate(
                        id = it.id,
                        read = markRead,
                        lastPageRead = if (markRead) 0L else it.lastPageRead,
                    )
                },
            )
            if (markRead) {
                updateNewChapterIds(clearedIds = chapters.map { it.id })
            }
            if (chaptersBecomingRead.isNotEmpty()) {
                chaptersBecomingRead.forEach { chapter ->
                    eventBus?.tryEmit(
                        AchievementEvent.NovelChapterRead(
                            novelId = chapter.novelId,
                            chapterNumber = chapter.chapterNumber.toInt(),
                        ),
                    )
                    activityDataRepository.recordReading(
                        id = chapter.id,
                        chaptersCount = 1,
                        durationMs = 0L,
                    )
                }
                eventBus?.tryEmit(AchievementEvent.NovelCompleted(chaptersBecomingRead.first().novelId))
            }
            if (markRead && chaptersBecomingRead.isNotEmpty()) {
                val maxChapter = chaptersBecomingRead.maxOf { it.chapterNumber }
                maybeTrackMarkedRead(maxChapter)
            }
            if (chaptersBecomingRead.isNotEmpty()) {
                maybeDeleteReadDownloads(chaptersBecomingRead)
                maybeOfferDownloadsCleanup()
            }
        }
    }

    fun toggleSelection(
        chapterId: Long,
        userSelected: Boolean = false,
        fromLongPress: Boolean = false,
    ) {
        if (successState == null) return
        updateSuccessState { state ->
            val visible = state.processedChapters
            val selectedIndex = visible.indexOfFirst { it.id == chapterId }
            // Only chapters currently rendered in the list are selectable.
            if (selectedIndex < 0) return@updateSuccessState state

            val wasSelected = state.selectedChapterIds.contains(chapterId)
            val result = state.selectedChapterIds.toMutableSet()
            if (wasSelected) {
                result -= chapterId
            } else {
                result += chapterId
                // Long-press selection fills the gap between the tapped chapter and the
                // existing selection range, mirroring the manga/anime chapter lists. The
                // anchors are derived from the current visible selection on every press so
                // filtering and chapter paging can never leave a stale index behind.
                if (userSelected && fromLongPress) {
                    val anchorFirst = visible.indexOfFirst { it.id in state.selectedChapterIds }
                    val anchorLast = visible.indexOfLast { it.id in state.selectedChapterIds }
                    if (anchorFirst >= 0 && anchorLast >= 0) {
                        val range = when {
                            selectedIndex < anchorFirst -> (selectedIndex + 1)..<anchorFirst
                            selectedIndex > anchorLast -> (anchorLast + 1)..<selectedIndex
                            else -> null
                        }
                        range?.forEach { index -> result += visible[index].id }
                    }
                }
            }
            state.copy(selectedChapterIds = result)
        }
    }

    fun toggleAllSelection(selectAll: Boolean) {
        val state = successState ?: return
        updateSuccessState {
            it.copy(
                selectedChapterIds = if (selectAll) {
                    state.processedChapters.mapTo(mutableSetOf()) { c -> c.id }
                } else {
                    emptySet()
                },
            )
        }
    }

    fun invertSelection() {
        val state = successState ?: return
        val allIds = state.processedChapters.mapTo(mutableSetOf()) { it.id }
        val inverted = allIds.apply { removeAll(state.selectedChapterIds) }
        updateSuccessState { it.copy(selectedChapterIds = inverted) }
    }

    fun bookmarkChapters(bookmarked: Boolean) {
        val state = successState ?: return
        val selected = state.selectedChapterIds
        if (selected.isEmpty()) return
        screenModelScope.launchIO {
            novelChapterRepository.updateAllChapters(
                state.chapters
                    .asSequence()
                    .filter { it.id in selected }
                    .filter { it.bookmark != bookmarked }
                    .map { NovelChapterUpdate(id = it.id, bookmark = bookmarked) }
                    .toList(),
            )
            toggleAllSelection(false)
        }
    }

    fun markChaptersRead(markRead: Boolean) {
        val state = successState ?: return
        val selected = state.selectedChapterIds
        if (selected.isEmpty()) return
        val chaptersToMarkRead = if (markRead) {
            state.chapters
                .asSequence()
                .filter { it.id in selected }
                .filter { !it.read }
                .toList()
        } else {
            emptyList()
        }
        val updates = state.chapters
            .asSequence()
            .filter { it.id in selected }
            .filter { it.read != markRead || (!markRead && it.lastPageRead > 0L) }
            .map {
                NovelChapterUpdate(
                    id = it.id,
                    read = markRead,
                    lastPageRead = if (!markRead) 0L else null,
                )
            }
            .toList()
        screenModelScope.launchIO {
            if (!markRead) {
                val clearingIds = updates.mapTo(hashSetOf()) { it.id }
                val remaining = novelChapterRepository.getChapterByNovelId(novelId, applyScanlatorFilter = true)
                if (remaining.none { it.id !in clearingIds && (it.read || it.lastPageRead > 0L) }) {
                    runCatching { novelHistoryRepository.resetHistoryByNovelId(novelId) }
                    updateSuccessState { it.copy(resumeChapterId = null) }
                }
            }
            novelChapterRepository.updateAllChapters(updates)
            if (markRead) {
                updateNewChapterIds(clearedIds = selected.toList())
            }
            if (chaptersToMarkRead.isNotEmpty()) {
                chaptersToMarkRead.forEach { chapter ->
                    eventBus?.tryEmit(
                        AchievementEvent.NovelChapterRead(
                            novelId = chapter.novelId,
                            chapterNumber = chapter.chapterNumber.toInt(),
                        ),
                    )
                    activityDataRepository.recordReading(
                        id = chapter.id,
                        chaptersCount = 1,
                        durationMs = 0L,
                    )
                }
                val markedIds = chaptersToMarkRead.mapTo(hashSetOf()) { it.id }
                val willComplete = !state.chapterPageEnabled &&
                    state.chapters.isNotEmpty() &&
                    state.chapters.all { it.read || it.id in markedIds }
                if (willComplete) {
                    if (state.novel.completedAt == null) {
                        runCatching {
                            novelRepository.updateNovel(
                                tachiyomi.domain.entries.novel.model.NovelUpdate(
                                    id = novelId,
                                    completedAt = System.currentTimeMillis(),
                                ),
                            )
                        }
                    }
                    eventBus?.tryEmit(AchievementEvent.NovelCompleted(chaptersToMarkRead.first().novelId))
                }
                maybeDeleteReadDownloads(chaptersToMarkRead)
                maybeOfferDownloadsCleanup()
            }
            if (!markRead || chaptersToMarkRead.isEmpty()) {
                toggleAllSelection(false)
                return@launchIO
            }
            val maxChapterNumber = chaptersToMarkRead.maxOf { it.chapterNumber }
            maybeTrackMarkedRead(maxChapterNumber, showSuccessToast = true)
            toggleAllSelection(false)
        }
    }

    fun markPreviousChapterRead(pointer: NovelChapter) {
        val state = successState ?: return
        val chapters = state.processedChapters
        val chaptersToMark = resolveNovelChaptersBeforePointer(chapters, pointer)
        if (chaptersToMark.isEmpty()) return
        val chaptersToAchieve = chaptersToMark.filter { !it.read }
        val updates = chaptersToMark
            .asSequence()
            .filter { !it.read }
            .map {
                NovelChapterUpdate(
                    id = it.id,
                    read = true,
                    lastPageRead = null,
                )
            }
            .toList()
        screenModelScope.launchIO {
            novelChapterRepository.updateAllChapters(updates)
            updateNewChapterIds(clearedIds = chaptersToMark.map { it.id })
            if (chaptersToAchieve.isNotEmpty()) {
                chaptersToAchieve.forEach { chapter ->
                    eventBus?.tryEmit(
                        AchievementEvent.NovelChapterRead(
                            novelId = chapter.novelId,
                            chapterNumber = chapter.chapterNumber.toInt(),
                        ),
                    )
                    activityDataRepository.recordReading(
                        id = chapter.id,
                        chaptersCount = 1,
                        durationMs = 0L,
                    )
                }
                val markedIds = chaptersToAchieve.mapTo(hashSetOf()) { it.id }
                val willComplete = state.chapters.all { it.read || it.id in markedIds }
                if (willComplete) {
                    eventBus?.tryEmit(AchievementEvent.NovelCompleted(chaptersToAchieve.first().novelId))
                }
                val maxChapter = chaptersToAchieve.maxOf { it.chapterNumber }
                maybeTrackMarkedRead(maxChapter)
                maybeDeleteReadDownloads(chaptersToAchieve)
                maybeOfferDownloadsCleanup()
            }
            toggleAllSelection(false)
        }
    }

    private fun resolveNovelChaptersBeforePointer(
        chapters: List<NovelChapter>,
        pointer: NovelChapter,
    ): List<NovelChapter> {
        val pointerPos = chapters.indexOfFirst { it.id == pointer.id }
        if (pointerPos == -1) return emptyList()

        if (pointer.isRecognizedNumber) {
            return chapters.filter { chapter ->
                chapter.id != pointer.id &&
                    chapter.isRecognizedNumber &&
                    chapter.chapterNumber < pointer.chapterNumber
            }
        }

        return chapters.take(pointerPos)
    }

    private suspend fun maybeTrackMarkedRead(
        maxChapterNumber: Double,
        showSuccessToast: Boolean = false,
    ) {
        if (successState?.hasLoggedInTrackers != true || autoTrackState == AutoTrackState.NEVER) {
            return
        }

        if (autoTrackState == AutoTrackState.ALWAYS) {
            trackNovelChapter.await(context, novelId, maxChapterNumber)
            if (showSuccessToast) {
                withUIContext {
                    context.toast(
                        context.stringResource(MR.strings.trackers_updated_summary, maxChapterNumber.toInt()),
                    )
                }
            }
            return
        }

        val result = snackbarHostState.showSnackbar(
            message = context.stringResource(MR.strings.confirm_tracker_update, maxChapterNumber.toInt()),
            actionLabel = context.stringResource(MR.strings.action_ok),
            duration = SnackbarDuration.Short,
            withDismissAction = true,
        )
        if (result == SnackbarResult.ActionPerformed) {
            trackNovelChapter.await(context, novelId, maxChapterNumber)
        }
    }

    fun toggleChapterDownload(chapterId: Long) {
        val state = successState ?: return
        val chapter = state.chapters.firstOrNull { it.id == chapterId } ?: return

        if (chapterId in state.downloadedChapterIds) {
            screenModelScope.launchIO {
                novelDownloadManager.deleteChapter(state.novel, chapterId)
                updateSuccessState {
                    it.copy(downloadedChapterIds = it.downloadedChapterIds - chapterId)
                }
            }
            return
        }

        if (chapterId in state.downloadingChapterIds) {
            NovelDownloadQueueManager.cancelTask(
                novelId = state.novel.id,
                chapterId = chapterId,
            )
            return
        }

        screenModelScope.launchIO {
            val added = enqueueOriginal(state.novel, listOf(chapter))
            notifyQueueStarted(added)
            // ponytail: queue state already updates the download icons; avoid an immediate SAF scan.
            syncDownloadedState(deferFilesystemFallback = true)
        }
    }

    fun downloadSelectedChapters() {
        val state = successState ?: return
        val selectedChapters = state.chapters.filter { chapter ->
            chapter.id in state.selectedChapterIds && chapter.id !in state.downloadedChapterIds
        }
        if (selectedChapters.isEmpty()) return

        screenModelScope.launchIO {
            val added = enqueueOriginal(state.novel, selectedChapters)
            notifyQueueStarted(added)
            toggleAllSelection(false)
            // ponytail: queue state already updates the download icons; avoid an immediate SAF scan.
            syncDownloadedState(deferFilesystemFallback = true)
        }
    }

    fun runDownloadAction(
        action: NovelDownloadAction,
        amount: Int = 0,
    ) {
        val state = successState ?: return
        val chaptersToDownload = selectChaptersForDownload(
            action = action,
            novel = state.novel,
            chapters = state.chapters,
            downloadedChapterIds = state.downloadedChapterIds,
            amount = amount,
        )
        if (chaptersToDownload.isEmpty()) return

        screenModelScope.launchIO {
            val added = enqueueOriginal(state.novel, chaptersToDownload)
            notifyQueueStarted(added)
            // ponytail: queue state already updates the download icons; avoid an immediate SAF scan.
            syncDownloadedState(deferFilesystemFallback = true)
        }
    }

    fun getBatchDownloadCandidates(onlyNotDownloaded: Boolean): List<NovelChapter> {
        val state = successState ?: return emptyList()
        val sortedChapters = state.chapters.sortedWith(Comparator(getNovelChapterSort(state.novel)))
        return if (onlyNotDownloaded) {
            sortedChapters.filter { it.id !in state.downloadedChapterIds }
        } else {
            sortedChapters
        }
    }

    fun runDownloadForChapterIds(chapterIds: Set<Long>): Int {
        if (chapterIds.isEmpty()) return 0
        val state = successState ?: return 0
        val chaptersById = state.chapters.associateBy { it.id }
        val chapters = chapterIds
            .asSequence()
            .mapNotNull { chaptersById[it] }
            .filter { it.id !in state.downloadedChapterIds }
            .toList()
        if (chapters.isEmpty()) return 0

        val added = NovelDownloadQueueManager.enqueueOriginal(state.novel, chapters)
        notifyQueueStarted(added)
        // ponytail: queue state already updates the download icons; avoid an immediate SAF scan.
        syncDownloadedState(deferFilesystemFallback = true)
        return added
    }

    fun runTranslatedDownloadAction(
        action: NovelDownloadAction,
        amount: Int = 0,
        format: NovelTranslatedDownloadFormat,
    ): Int {
        val state = successState ?: return 0
        val chaptersWithCache = state.chapters
            .sortedWith(Comparator(getNovelChapterSort(state.novel)))
            .filter { chapter ->
                novelTranslatedDownloadManager.hasTranslationCache(chapter.id)
            }
        if (chaptersWithCache.isEmpty()) return 0

        val downloadedTranslatedChapterIds = chaptersWithCache
            .asSequence()
            .filter { chapter ->
                novelTranslatedDownloadManager.isTranslatedChapterDownloaded(
                    novel = state.novel,
                    chapter = chapter,
                    format = format,
                )
            }
            .map { it.id }
            .toSet()

        val translatedChapters = selectTranslatedChaptersForDownload(
            action = action,
            novel = state.novel,
            chaptersWithCache = chaptersWithCache,
            downloadedTranslatedChapterIds = downloadedTranslatedChapterIds,
            amount = amount,
        )
        if (translatedChapters.isEmpty()) return 0

        val added = enqueueTranslated(
            state.novel,
            translatedChapters,
            format,
        )
        notifyQueueStarted(added)
        return added
    }

    fun getTranslatedDownloadCandidates(
        format: NovelTranslatedDownloadFormat,
        onlyNotDownloaded: Boolean,
    ): List<NovelChapter> {
        val state = successState ?: return emptyList()
        val chaptersWithCache = state.chapters
            .sortedWith(Comparator(getNovelChapterSort(state.novel)))
            .filter { chapter ->
                novelTranslatedDownloadManager.hasTranslationCache(chapter.id)
            }

        if (!onlyNotDownloaded) return chaptersWithCache

        return chaptersWithCache.filterNot { chapter ->
            novelTranslatedDownloadManager.isTranslatedChapterDownloaded(
                novel = state.novel,
                chapter = chapter,
                format = format,
            )
        }
    }

    fun runTranslatedDownloadForChapterIds(
        chapterIds: Set<Long>,
        format: NovelTranslatedDownloadFormat,
    ): Int {
        if (chapterIds.isEmpty()) return 0
        val state = successState ?: return 0
        val downloadedTranslatedChapterIds = state.chapters
            .asSequence()
            .filter { chapter -> chapter.id in chapterIds }
            .filter { chapter ->
                novelTranslatedDownloadManager.isTranslatedChapterDownloaded(
                    novel = state.novel,
                    chapter = chapter,
                    format = format,
                )
            }
            .mapTo(mutableSetOf()) { chapter -> chapter.id }
        val chapters = selectTranslatedChaptersForDownloadByIds(
            chapterIds = chapterIds,
            chapters = state.chapters,
            downloadedTranslatedChapterIds = downloadedTranslatedChapterIds,
            hasTranslationCache = { chapter -> novelTranslatedDownloadManager.hasTranslationCache(chapter.id) },
        )
        if (chapters.isEmpty()) return 0

        val added = enqueueTranslated(
            state.novel,
            chapters,
            format,
        )
        notifyQueueStarted(added)
        return added
    }

    fun setTranslatedDownloadFormat(format: NovelTranslatedDownloadFormat) {
        val state = successState ?: return
        val currentFormat = novelReaderPreferences.translatedDownloadFormat(state.novel.id)
        if (currentFormat == format) return

        novelReaderPreferences.setTranslatedDownloadFormat(state.novel.id, format)
        refreshChapterActionStatesAsync(delayMs = 100L)
    }

    suspend fun resolveChapterForOpen(previewOrReal: NovelChapter): NovelChapter {
        if (previewOrReal.id > 0) return previewOrReal
        // Wait for the sync to populate the real persisted chapter (by url) without
        // busy-polling: the state flow emits on sync progress, so a first{} with a short
        // timeout resolves as soon as the chapter lands in state.
        val resolved = withTimeoutOrNull(3_000L) {
            state.first { current ->
                val success = current as? State.Success
                val real = success?.chapters?.firstOrNull { it.url == previewOrReal.url }
                real != null && real.id > 0
            }
        }
        val success = resolved as? State.Success
        return success?.chapters?.firstOrNull { it.url == previewOrReal.url }
            ?: previewOrReal
    }

    fun openTranslatedFolder(chapterId: Long) {
        val state = successState ?: return
        val chapter = state.chapters.find { it.id == chapterId } ?: return
        val format = novelReaderPreferences.translatedDownloadFormat(state.novel.id)

        val file = novelTranslatedDownloadManager.getTranslatedFile(state.novel, chapter, format)
        if (file == null) {
            screenModelScope.launchIO {
                snackbarHostState.showSnackbar(message = "File not found")
            }
            return
        }

        // Get parent folder URI to open the folder containing the file
        val parentFile = file.getParentFile()
        if (parentFile == null) {
            screenModelScope.launchIO {
                snackbarHostState.showSnackbar(message = "Unable to find folder")
            }
            return
        }

        screenModelScope.launchIO {
            openTranslatedFolderChannel.emit(parentFile.uri)
        }
    }

    fun deleteTranslatedChapter(chapterId: Long) {
        val state = successState ?: return
        val chapter = state.chapters.find { it.id == chapterId } ?: return
        val format = novelReaderPreferences.translatedDownloadFormat(state.novel.id)

        novelTranslatedDownloadManager.deleteTranslatedChapter(state.novel, chapter, format)
        screenModelScope.launchIO {
            snackbarHostState.showSnackbar(message = "Downloaded translation deleted")
        }
        refreshChapterActionStatesAsync(delayMs = 100L)
    }

    fun addToTranslationQueue(chapterId: Long) {
        val state = successState ?: return
        screenModelScope.launchIO {
            try {
                translationQueueManager.addToQueue(listOf(chapterId), state.novel.id)
                val appContext = Injekt.get<Application>()
                TranslationJob.runImmediately(appContext)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                snackbarHostState.showSnackbar(
                    message = "${context.stringResource(MR.strings.snackbar_translation_start_error)} ${e.message}",
                )
                return@launchIO
            }
            snackbarHostState.showSnackbar(message = context.stringResource(MR.strings.snackbar_translation_queued))
        }
    }

    private fun updateChapterTranslateStates(
        chapterIds: Set<Long>,
        isTranslating: Boolean,
    ) {
        val current = successState ?: return
        if (chapterIds.isEmpty()) return

        if (isTranslating) {
            val needsUpdate = chapterIds.any { chapterId ->
                val state = current.chapterActionStates[chapterId]
                state != null && state.translateState != NovelChapterActionIconState.InProgress
            }
            if (!needsUpdate) return
        }

        val translatedCacheChapterIds = if (isTranslating) {
            emptySet()
        } else {
            val requirements = resolveCachedReaderSettings(current.novel.source).toTranslationCacheRequirements(
                replaceRulesFingerprint = replaceRulesFingerprint(novelReaderPreferences.enabledReplaceRules()),
            )
            chapterIds.filterTo(mutableSetOf()) { chapterId ->
                current.chapterActionStates.containsKey(chapterId) &&
                    NovelReaderTranslationDiskCacheStore.has(
                        chapterId = chapterId,
                        requirements = requirements,
                    )
            }
        }

        updateSuccessState { latest ->
            val updatedChapterActionStates = latest.chapterActionStates.toMutableMap()
            var changed = false

            chapterIds.forEach { chapterId ->
                val chapterActionState = updatedChapterActionStates[chapterId] ?: return@forEach
                val translatedState = when {
                    isTranslating -> NovelChapterActionIconState.InProgress
                    chapterId in translatedCacheChapterIds -> NovelChapterActionIconState.Active
                    else -> NovelChapterActionIconState.Neutral
                }
                val updatedState = chapterActionState.copy(translateState = translatedState)
                if (updatedChapterActionStates[chapterId] != updatedState) {
                    updatedChapterActionStates[chapterId] = updatedState
                    changed = true
                }
            }

            if (!changed) latest else latest.copy(chapterActionStates = updatedChapterActionStates)
        }
    }

    fun deleteDownloadedSelectedChapters() {
        deleteDownloadedChapters(NovelDownloadDeletionMode.SELECTED)
    }

    fun deleteDownloadedChapters(mode: NovelDownloadDeletionMode) {
        val state = successState ?: return
        val ids: Set<Long> = when (mode) {
            NovelDownloadDeletionMode.SELECTED -> state.selectedChapterIds.intersect(state.downloadedChapterIds)
            NovelDownloadDeletionMode.ALL -> state.downloadedChapterIds
            NovelDownloadDeletionMode.READ -> state.chapters.asSequence()
                .filter { it.read && it.id in state.downloadedChapterIds }
                .map { it.id }
                .toSet()
        }
        if (ids.isEmpty()) return
        startDownloadedChaptersDeletion(
            ids = ids,
            silent = false,
            clearSelection = mode == NovelDownloadDeletionMode.SELECTED,
        )
    }

    fun hideDeletionProgress() {
        updateSuccessState { it.copy(deletionProgress = null) }
    }

    /**
     * Runs the deletion with NonCancellable so leaving the screen never aborts a batch midway
     * (a half-deleted 2000-chapter batch with a stale cache was the reported production bug).
     * Full cleanup (ids == all downloaded) reuses deleteNovel: one SAF directory delete instead
     * of thousands of per-file operations.
     */
    private fun startDownloadedChaptersDeletion(
        ids: Set<Long>,
        silent: Boolean,
        clearSelection: Boolean,
    ) {
        val state = successState ?: return
        if (ids.isEmpty()) return
        val novel = state.novel
        val isFullCleanup = ids == state.downloadedChapterIds
        screenModelScope.launchIO {
            withContext(NonCancellable) {
                if (!silent) {
                    updateSuccessState {
                        it.copy(deletionProgress = State.Success.ChapterDeletionProgress(0, ids.size))
                    }
                }
                val deleted = if (isFullCleanup) {
                    novelDownloadManager.deleteNovel(novel)
                    ids.size
                } else if (!silent) {
                    novelDownloadManager.deleteChapters(novel, ids) { done, total ->
                        updateSuccessState {
                            it.copy(deletionProgress = State.Success.ChapterDeletionProgress(done, total))
                        }
                    }
                } else {
                    novelDownloadManager.deleteChapters(novel, ids)
                }
                updateSuccessState {
                    it.copy(
                        downloadedChapterIds = it.downloadedChapterIds - ids,
                        deletionProgress = null,
                    )
                }
                if (clearSelection) toggleAllSelection(false)
                if (!silent) {
                    runCatching {
                        snackbarHostState.showSnackbar(
                            message = context.stringResource(AYMR.strings.novel_delete_downloaded_done, deleted),
                        )
                    }
                }
            }
        }
    }

    /**
     * Manga-parity auto-cleanup (cf. SetReadStatus + MangaDownloadManager.getChaptersToDelete):
     * when "Remove when marked as read" is on, delete the downloads of chapters that just became
     * read. Bookmarked chapters are kept unless the user opted in; novels in excluded categories
     * keep their read-chapter downloads. Silent: no dialog, no snackbar — state updates only.
     */
    private suspend fun maybeDeleteReadDownloads(chaptersMarkedRead: List<NovelChapter>) {
        if (chaptersMarkedRead.isEmpty()) return
        if (!downloadPreferences.removeAfterMarkedAsRead().get()) return
        val state = successState ?: return
        val downloadedIds = state.downloadedChapterIds
        if (downloadedIds.isEmpty()) return
        val allowBookmarked = downloadPreferences.removeBookmarkedChapters().get()
        var candidates = chaptersMarkedRead.filter { it.id in downloadedIds && (allowBookmarked || !it.bookmark) }
        val excludedCategories = downloadPreferences.removeExcludeNovelCategories().get()
            .mapNotNull { it.toLongOrNull() }
        if (candidates.isNotEmpty() && excludedCategories.isNotEmpty()) {
            val novelCategoryIds = getNovelCategories.await(state.novel.id).mapTo(mutableSetOf()) { it.id }
            if (novelCategoryIds.intersect(excludedCategories).isNotEmpty()) {
                candidates = emptyList()
            }
        }
        if (candidates.isEmpty()) return
        startDownloadedChaptersDeletion(
            ids = candidates.mapTo(mutableSetOf()) { it.id },
            silent = true,
            clearSelection = false,
        )
    }

    /**
     * One-shot, non-intrusive offer per screen instance: when the novel just became fully read
     * (or already is, on open) and still has downloads, suggest cleaning them up. Skipped when
     * removeAfterMarkedAsRead is on — the auto-cleanup handles that case.
     */
    private suspend fun maybeOfferDownloadsCleanup() {
        if (downloadsCleanupOfferShown) return
        if (downloadPreferences.removeAfterMarkedAsRead().get()) return
        val state = successState ?: return
        val downloadedCount = state.downloadedChapterIds.size
        if (downloadedCount == 0) return
        if (!state.chapters.all { it.read }) return
        downloadsCleanupOfferShown = true
        val result = runCatching {
            snackbarHostState.showSnackbar(
                message = context.stringResource(AYMR.strings.novel_delete_downloaded_offer, downloadedCount),
                actionLabel = context.stringResource(MR.strings.action_delete),
                duration = SnackbarDuration.Long,
                withDismissAction = true,
            )
        }.getOrNull() ?: return
        if (result == SnackbarResult.ActionPerformed) {
            deleteDownloadedChapters(NovelDownloadDeletionMode.ALL)
        }
    }

    fun getEpubExportPreferences(): NovelEpubExportPreferencesState {
        return NovelEpubExportPreferencesState(
            destinationTreeUri = novelReaderPreferences.epubExportLocation().get(),
            applyReaderTheme = novelReaderPreferences.epubExportUseReaderTheme().get(),
            includeCustomCss = novelReaderPreferences.epubExportUseCustomCSS().get(),
            includeCustomJs = novelReaderPreferences.epubExportUseCustomJS().get(),
            includeCover = novelReaderPreferences.epubExportIncludeCover().get(),
        )
    }

    fun saveEpubExportPreferences(
        destinationTreeUri: String,
        applyReaderTheme: Boolean,
        includeCustomCss: Boolean,
        includeCustomJs: Boolean,
        includeCover: Boolean,
    ) {
        novelReaderPreferences.epubExportLocation().set(destinationTreeUri)
        novelReaderPreferences.epubExportUseReaderTheme().set(applyReaderTheme)
        novelReaderPreferences.epubExportUseCustomCSS().set(includeCustomCss)
        novelReaderPreferences.epubExportUseCustomJS().set(includeCustomJs)
        novelReaderPreferences.epubExportIncludeCover().set(includeCover)
    }

    suspend fun exportAsEpub(
        downloadedOnly: Boolean,
        startChapter: Int?,
        endChapter: Int?,
        destinationTreeUri: String,
        applyReaderTheme: Boolean,
        includeCustomCss: Boolean,
        includeCustomJs: Boolean,
        includeCover: Boolean,
        onProgress: (NovelEpubExportProgress) -> Unit = {},
    ): NovelEpubExportResult {
        val state = successState ?: return NovelEpubExportResult.Failure(NovelEpubExportFailure.UNKNOWN)
        val readerSettings = resolveProfileReaderSettings(state.novel.source)
        val stylesheet = NovelEpubStyleBuilder.buildStylesheet(
            settings = readerSettings,
            sourceId = state.novel.source,
            applyReaderTheme = applyReaderTheme,
            includeCustomCss = includeCustomCss,
            linkColor = "#4A90E2",
        )
        val javaScript = NovelEpubStyleBuilder.buildJavaScript(
            settings = readerSettings,
            novel = state.novel,
            includeCustomJs = includeCustomJs,
        )

        return withContext(Dispatchers.IO) {
            novelEpubExporter.exportWithResult(
                novel = state.novel,
                chapters = state.chapters,
                options = NovelEpubExportOptions(
                    downloadedOnly = downloadedOnly,
                    startChapter = startChapter,
                    endChapter = endChapter,
                    destinationTreeUri = destinationTreeUri.trim().ifBlank { null },
                    stylesheet = stylesheet,
                    javaScript = javaScript,
                    includeCover = includeCover,
                    failOnMissingChapters = downloadedOnly,
                ),
                onProgress = onProgress,
            )
        }
    }

    /**
     * Exports the novel as a single FB2 file. Chapter text comes from the compiled book artifact
     * when it exists, so the export also works after the per-chapter files were cleaned up.
     */
    suspend fun exportAsFb2(
        downloadedOnly: Boolean,
        startChapter: Int?,
        endChapter: Int?,
        destinationTreeUri: String,
        onProgress: (NovelEpubExportProgress) -> Unit = {},
    ): NovelEpubExportResult {
        val state = successState ?: return NovelEpubExportResult.Failure(NovelEpubExportFailure.UNKNOWN)
        return withContext(Dispatchers.IO) {
            novelEpubExporter.exportAsFb2(
                novel = state.novel,
                chapters = state.chapters,
                options = NovelEpubExportOptions(
                    downloadedOnly = downloadedOnly,
                    startChapter = startChapter,
                    endChapter = endChapter,
                    destinationTreeUri = destinationTreeUri.trim().ifBlank { null },
                    includeCover = false,
                    failOnMissingChapters = downloadedOnly,
                ),
                onProgress = onProgress,
            )
        }
    }

    fun showSettingsDialog() {
        updateSuccessState { it.copy(dialog = Dialog.SettingsSheet) }
    }

    fun dismissDialog() {
        updateSuccessState { it.copy(dialog = null) }
    }

    fun setUnreadFilter(state: TriState) {
        val novel = successState?.novel ?: return
        val flag = when (state) {
            TriState.DISABLED -> Novel.SHOW_ALL
            TriState.ENABLED_IS -> Novel.CHAPTER_SHOW_UNREAD
            TriState.ENABLED_NOT -> Novel.CHAPTER_SHOW_READ
        }
        screenModelScope.launchIO {
            setNovelChapterFlags.awaitSetUnreadFilter(novel, flag)
        }
    }

    fun setDownloadedFilter(state: TriState) {
        val novel = successState?.novel ?: return
        val flag = when (state) {
            TriState.DISABLED -> Novel.SHOW_ALL
            TriState.ENABLED_IS -> Novel.CHAPTER_SHOW_DOWNLOADED
            TriState.ENABLED_NOT -> Novel.CHAPTER_SHOW_NOT_DOWNLOADED
        }
        screenModelScope.launchIO {
            setNovelChapterFlags.awaitSetDownloadedFilter(novel, flag)
        }
    }

    fun setBookmarkedFilter(state: TriState) {
        val novel = successState?.novel ?: return
        val flag = when (state) {
            TriState.DISABLED -> Novel.SHOW_ALL
            TriState.ENABLED_IS -> Novel.CHAPTER_SHOW_BOOKMARKED
            TriState.ENABLED_NOT -> Novel.CHAPTER_SHOW_NOT_BOOKMARKED
        }
        screenModelScope.launchIO {
            setNovelChapterFlags.awaitSetBookmarkFilter(novel, flag)
        }
    }

    fun selectScanlator(scanlator: String?) {
        val state = successState ?: return
        val availableScanlators = state.availableScanlators
        val excluded = resolveNovelExcludedScanlatorsForSelection(
            selectedScanlator = scanlator,
            availableScanlators = availableScanlators,
        )

        if (excluded == state.excludedScanlators) return
        applyNovelExcludedScanlators(excluded)
    }

    fun setDisplayMode(mode: Long) {
        val novel = successState?.novel ?: return
        screenModelScope.launchIO {
            setNovelChapterFlags.awaitSetDisplayMode(novel, mode)
        }
    }

    fun setSorting(sort: Long) {
        val novel = successState?.novel ?: return
        screenModelScope.launchIO {
            setNovelChapterFlags.awaitSetSortingModeOrFlipOrder(novel, sort)
        }
    }

    fun setCurrentSettingsAsDefault(applyToExisting: Boolean) {
        val novel = successState?.novel ?: return
        screenModelScope.launchNonCancellable {
            libraryPreferences.setNovelChapterSettingsDefault(novel)
            if (applyToExisting) {
                setNovelDefaultChapterFlags.awaitAll()
            }
        }
    }

    fun resetToDefaultSettings() {
        val novel = successState?.novel ?: return
        screenModelScope.launchNonCancellable {
            setNovelDefaultChapterFlags.await(novel)
        }
    }

    private fun observeTrackers() {
        screenModelScope.launchIO {
            combine(
                getTracks.subscribe(novelId).catch { logcat(LogPriority.ERROR, it) },
                trackerManager.loggedInNovelTrackersFlow(),
            ) { novelTracks, loggedInTrackers ->
                val loggedInNovelTrackerIds = loggedInTrackers
                    .asSequence()
                    .map { it.id }
                    .toSet()
                resolveNovelTrackingSummary(
                    tracks = novelTracks,
                    loggedInNovelTrackerIds = loggedInNovelTrackerIds,
                )
            }
                .flowWithLifecycle(lifecycle)
                .distinctUntilChanged()
                .collectLatest { summary ->
                    updateSuccessState {
                        it.copy(
                            trackingCount = summary.trackingCount,
                            hasLoggedInTrackers = summary.hasLoggedInTrackers,
                        )
                    }
                }
        }
    }

    sealed interface Dialog {
        data class ChangeCategory(
            val novel: Novel,
            val initialSelection: ImmutableList<CheckboxState<Category>>,
        ) : Dialog
        data class TranslationBatchSheet(
            val anchorChapterId: Long,
        ) : Dialog
        data object SettingsSheet : Dialog
        data object TrackSheet : Dialog
        data object FullCover : Dialog
    }

    sealed interface State {
        @Immutable
        data object Loading : State

        @Immutable
        data class Success(
            val novel: Novel,
            val source: NovelSource,
            val isSourceConfigurable: Boolean = false,
            val rating: Float? = null,
            val chapters: List<NovelChapter>,
            val availableScanlators: Set<String>,
            val scanlatorChapterCounts: Map<String, Int>,
            val excludedScanlators: Set<String>,
            val downloadedOnly: Boolean = false,
            val geminiEnabled: Boolean = false,
            val translatedDownloadFormat: NovelTranslatedDownloadFormat = NovelTranslatedDownloadFormat.TXT,
            val newChapterIds: Set<Long> = emptySet(),
            val isRefreshingData: Boolean,
            val dialog: Dialog?,
            val trackingCount: Int = 0,
            val hasLoggedInTrackers: Boolean = false,
            val selectedChapterIds: Set<Long> = emptySet(),
            val downloadedChapterIds: Set<Long> = emptySet(),
            val downloadingChapterIds: Set<Long> = emptySet(),
            val chapterActionStates: Map<Long, NovelChapterActionUiState> = emptyMap(),
            val chapterPageEnabled: Boolean = false,
            val chapterPageCurrent: Int = 1,
            val chapterPageTotal: Int = 1,
            val chapterPageLoading: Boolean = false,
            val chapterPageEstimatedTotal: Int = 0,
            val chapterPageNominalSize: Int = 0,
            val chapterPageVisibleUrls: Set<String> = emptySet(),
            val resumeChapterId: Long? = null,
            val hasCompletedChapterRefresh: Boolean = false,
            val scrollIndex: Int = 0,
            val scrollOffset: Int = 0,
            val suggestions: SuggestionState = SuggestionState.Idle,
            /** Display-only preview from source list (after getChapterList, before full sync). */
            val chapterSourcePreview: List<NovelChapter>? = null,
            /** Compiled book state of this title, or null when the title has no book yet. */
            val bookState: tachiyomi.domain.book.novel.model.NovelBookState? = null,
            /** Non-null while a book build is running. */
            val bookBuildProgress: eu.kanade.tachiyomi.data.book.novel.NovelBookBuildProgress? = null,
            /** Set when a build was refused because some chapters are not downloaded yet. */
            val bookMissingChapterCount: Int? = null,
            val deletionProgress: ChapterDeletionProgress? = null,
        ) : State {
            /**
             * True when the compiled book was built from a different chapter set than the title
             * currently has, so the UI can tell the user the book is outdated until it is rebuilt.
             */
            val bookIsStale: Boolean
                get() = bookState
                    ?.takeIf { it.enabled }
                    ?.let { book ->
                        val sourceChapters = chapters
                            .sortedByNovelReadingOrder()
                            .map { chapter ->
                                eu.kanade.tachiyomi.data.book.novel.NovelBookSourceChapter(
                                    id = chapter.id,
                                    name = chapter.name,
                                    url = chapter.url,
                                )
                            }
                        val currentHash = eu.kanade.tachiyomi.data.book.novel.NovelBookArtifact
                            .chapterSetHash(sourceChapters)
                        book.isStale(currentHash)
                    }
                    ?: false

            val scanlatorFilterActive: Boolean
                get() = excludedScanlators.intersect(availableScanlators).isNotEmpty()

            val selectedScanlator: String?
                get() = resolveSelectedNovelScanlator(
                    availableScanlators = availableScanlators,
                    excludedScanlators = excludedScanlators,
                )

            val showScanlatorSelector: Boolean
                get() = availableScanlators.size > 1

            val filterActive: Boolean
                get() = scanlatorFilterActive || novel.chaptersFiltered(downloadedOnly)

            val trackingAvailable: Boolean
                get() = trackingCount > 0

            val processedChapters: List<NovelChapter>
                get() {
                    synchronized(processedMemoLock) {
                        if (processedMemoKey?.matches(this) != true) {
                            recomputeProcessedChaptersMemo()
                        }
                        return processedMemoProcessed
                    }
                }

            val targetChapterIndex: Int
                get() {
                    synchronized(processedMemoLock) {
                        if (processedMemoKey?.matches(this) != true) {
                            recomputeProcessedChaptersMemo()
                        }
                        var index = processedMemoTargetIndex
                        if (index == null) {
                            index = TargetChapterCalculator.calculate(processedMemoProcessed) { it.read }
                            processedMemoTargetIndex = index
                        }
                        return index
                    }
                }

            private fun displayChaptersForProcessing(): List<NovelChapter> =
                chapterSourcePreview ?: chapters

            private fun recomputeProcessedChaptersMemo() {
                processedMemoKey = ProcessedChaptersKey(
                    display = displayChaptersForProcessing(),
                    preview = chapterSourcePreview,
                    unreadFilter = novel.unreadFilter,
                    downloadedFilterRaw = novel.downloadedFilterRaw,
                    downloadedOnly = downloadedOnly,
                    bookmarkedFilter = novel.bookmarkedFilter,
                    sorting = novel.sorting,
                    sortDescending = novel.sortDescending(),
                    chapterPageEnabled = chapterPageEnabled,
                    visibleUrls = chapterPageVisibleUrls,
                    downloadedIds = downloadedChapterIds,
                )
                val displayChapters = displayChaptersForProcessing()
                val chapterSort = Comparator(getNovelChapterSort(novel))
                processedMemoProcessed = displayChapters
                    .asSequence()
                    .filter { chapter ->
                        (
                            !chapterPageEnabled ||
                                chapterPageVisibleUrls.isEmpty() ||
                                chapter.url in chapterPageVisibleUrls
                            ) &&
                            applyFilter(novel.unreadFilter) { !chapter.read } &&
                            applyFilter(novel.effectiveDownloadedFilter(downloadedOnly)) {
                                chapter.id in downloadedChapterIds
                            } &&
                            applyFilter(novel.bookmarkedFilter) { chapter.bookmark }
                    }
                    .sortedWith(chapterSort)
                    .toList()
                processedMemoTargetIndex = null
            }

            @Immutable
            data class ChapterDeletionProgress(val deleted: Int, val total: Int)

            /**
             * PERF: updateSuccessState copies this state object on every unrelated mutation
             * (dialog toggles, progress flags, per-chapter translation updates). Computing the
             * filter+sort eagerly or via `by lazy` would redo an O(n log n) pass after every copy
             * even when none of the inputs changed. The memo below caches the result across copies
             * keyed by the actual inputs, so recomputation happens only when an input really changes.
             */
            companion object {
                private val processedMemoLock = Any()
                private var processedMemoKey: ProcessedChaptersKey? = null
                private var processedMemoProcessed: List<NovelChapter> = emptyList()
                private var processedMemoTargetIndex: Int? = null

                fun clearProcessedMemo() {
                    synchronized(processedMemoLock) {
                        processedMemoKey = null
                        processedMemoProcessed = emptyList()
                        processedMemoTargetIndex = null
                    }
                }
            }

            private class ProcessedChaptersKey(
                @JvmField val display: List<NovelChapter>,
                @JvmField val preview: List<NovelChapter>?,
                @JvmField val unreadFilter: TriState,
                @JvmField val downloadedFilterRaw: Long,
                @JvmField val downloadedOnly: Boolean,
                @JvmField val bookmarkedFilter: TriState,
                @JvmField val sorting: Long,
                @JvmField val sortDescending: Boolean,
                @JvmField val chapterPageEnabled: Boolean,
                @JvmField val visibleUrls: Set<String>,
                @JvmField val downloadedIds: Set<Long>,
            ) {
                fun matches(state: Success): Boolean {
                    return display === state.displayChaptersForProcessing() &&
                        preview === state.chapterSourcePreview &&
                        unreadFilter == state.novel.unreadFilter &&
                        downloadedFilterRaw == state.novel.downloadedFilterRaw &&
                        downloadedOnly == state.downloadedOnly &&
                        bookmarkedFilter == state.novel.bookmarkedFilter &&
                        sorting == state.novel.sorting &&
                        sortDescending == state.novel.sortDescending() &&
                        chapterPageEnabled == state.chapterPageEnabled &&
                        visibleUrls === state.chapterPageVisibleUrls &&
                        downloadedIds === state.downloadedChapterIds
                }
            }
        }
    }

    fun showTrackDialog() {
        updateSuccessState { it.copy(dialog = Dialog.TrackSheet) }
    }

    fun showCoverDialog() {
        updateSuccessState { it.copy(dialog = Dialog.FullCover) }
    }

    fun showTranslationBatchDialog(chapterId: Long) {
        updateSuccessState { it.copy(dialog = Dialog.TranslationBatchSheet(chapterId)) }
    }

    fun enqueueTranslationBatch(
        anchorChapterId: Long,
        scope: TranslationBatchScope,
        limit: Int,
        rangeStart: Int,
        rangeEnd: Int,
        forceRetranslate: Boolean,
    ) {
        val state = successState ?: return
        screenModelScope.launchIO {
            try {
                val selectedChapterIds = state.selectedChapterIds.ifEmpty { setOf(anchorChapterId) }
                val resolvedChapterIds = resolveTranslationBatchChapterIds(
                    scope = scope,
                    limit = limit,
                    chapters = state.processedChapters,
                    selectedChapterIds = selectedChapterIds,
                    downloadedChapterIds = state.downloadedChapterIds,
                    rangeStart = rangeStart,
                    rangeEnd = rangeEnd,
                )
                if (resolvedChapterIds.isEmpty()) {
                    snackbarHostState.showSnackbar(
                        message = "Для выбранного режима не нашлось глав для перевода.",
                    )
                    return@launchIO
                }

                val batchRules = novelReaderPreferences.enabledReplaceRules()
                val readerSettings = resolveProfileReaderSettings(
                    sourceId = state.novel.source,
                    rules = batchRules,
                    fallbackOnError = false,
                )
                val batchReplaceRulesFingerprint = replaceRulesFingerprint(batchRules)
                val translationCacheRequirements = readerSettings.toTranslationCacheRequirements(
                    replaceRulesFingerprint = batchReplaceRulesFingerprint,
                )
                val alreadyTranslatedChapterIds = resolvedChapterIds.filterTo(mutableSetOf()) { chapterId ->
                    NovelReaderTranslationDiskCacheStore.has(
                        chapterId = chapterId,
                        requirements = translationCacheRequirements,
                    )
                }
                val filteredSelection = filterTranslationBatchChapterIds(
                    chapterIds = resolvedChapterIds,
                    alreadyTranslatedChapterIds = alreadyTranslatedChapterIds,
                    forceRetranslate = forceRetranslate,
                )
                if (filteredSelection.chapterIdsToEnqueue.isEmpty()) {
                    snackbarHostState.showSnackbar(
                        message = "Все выбранные главы уже переведены.",
                    )
                    return@launchIO
                }

                val result = translationQueueManager.enqueueTranslationBatch(
                    TranslationBatchRequest(
                        novelId = state.novel.id,
                        batchToken = "",
                        chapterIds = filteredSelection.chapterIdsToEnqueue,
                        profileSnapshot = readerSettings.toTranslationQueueProfileSnapshot(
                            replaceRulesFingerprint = batchReplaceRulesFingerprint,
                            replaceRulesSnapshot = batchRules,
                        ),
                        forceRetranslate = forceRetranslate,
                    ),
                )
                if (result.enqueuedCount > 0) {
                    dismissDialog()
                    snackbarHostState.showSnackbar(
                        message = context.stringResource(
                            AYMR.strings.novel_ai_translation_batch_queued,
                            result.enqueuedCount,
                            filteredSelection.skippedAlreadyTranslatedCount,
                            result.conflictingCount,
                        ),
                    )
                } else {
                    snackbarHostState.showSnackbar(
                        message = context.stringResource(
                            AYMR.strings.novel_ai_translation_batch_queued,
                            result.enqueuedCount,
                            filteredSelection.skippedAlreadyTranslatedCount,
                            result.conflictingCount,
                        ),
                    )
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                snackbarHostState.showSnackbar(
                    message = "Не удалось запустить очередь перевода: ${e.message}",
                )
            }
        }
    }

    fun saveScrollPosition(index: Int, offset: Int) {
        updateSuccessState { it.copy(scrollIndex = index, scrollOffset = offset) }
    }

    companion object {
        private const val FAST_CACHE_MAX_ITEMS = 24
        private const val CACHE_WRITE_THROTTLE_MS = 2_000L
        private val stateCache = object : LinkedHashMap<Long, State.Success>(
            FAST_CACHE_MAX_ITEMS + 1,
            1f,
            true,
        ) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Long, State.Success>?): Boolean {
                return size > FAST_CACHE_MAX_ITEMS
            }
        }
        private val lastCacheWriteMs = HashMap<Long, Long>()

        @Synchronized
        private fun restoreStateFromCache(novelId: Long): State.Success? {
            return stateCache[novelId]
        }

        @Synchronized
        private fun cacheState(state: State.Success?) {
            if (state == null) return
            if (state.chapterSourcePreview != null) return
            val now = System.currentTimeMillis()
            if (now - (lastCacheWriteMs[state.novel.id] ?: 0L) < CACHE_WRITE_THROTTLE_MS) return
            lastCacheWriteMs[state.novel.id] = now
            stateCache[state.novel.id] = state.copy(
                isRefreshingData = false,
                dialog = null,
                selectedChapterIds = emptySet(),
                downloadingChapterIds = emptySet(),
                chapterPageLoading = false,
                scrollIndex = 0,
                scrollOffset = 0,
            )
        }

        @Synchronized
        fun clearMemoryCaches() {
            stateCache.clear()
            lastCacheWriteMs.clear()
            NovelSuggestionsSessionCache.clear()
        }

        internal fun selectChaptersForDownload(
            action: NovelDownloadAction,
            novel: Novel,
            chapters: List<NovelChapter>,
            downloadedChapterIds: Set<Long>,
            amount: Int,
        ): List<NovelChapter> {
            val sortedChapters = chapters.sortedWith(Comparator(getNovelChapterSort(novel)))
            return when (action) {
                NovelDownloadAction.NEXT -> {
                    sortedChapters
                        .asSequence()
                        .filter { !it.read && it.id !in downloadedChapterIds }
                        .let { sequence ->
                            if (amount > 0) sequence.take(amount) else sequence
                        }
                        .toList()
                }
                NovelDownloadAction.UNREAD -> {
                    sortedChapters
                        .filter { !it.read && it.id !in downloadedChapterIds }
                }
                NovelDownloadAction.ALL -> {
                    sortedChapters
                        .filter { it.id !in downloadedChapterIds }
                }
                NovelDownloadAction.NOT_DOWNLOADED -> {
                    sortedChapters
                        .filter { it.id !in downloadedChapterIds }
                }
            }
        }

        internal fun selectTranslatedChaptersForDownload(
            action: NovelDownloadAction,
            novel: Novel,
            chaptersWithCache: List<NovelChapter>,
            downloadedTranslatedChapterIds: Set<Long>,
            amount: Int,
        ): List<NovelChapter> {
            val sortedChapters = chaptersWithCache.sortedWith(Comparator(getNovelChapterSort(novel)))
            val notDownloadedChapters = sortedChapters.filter { it.id !in downloadedTranslatedChapterIds }
            return when (action) {
                NovelDownloadAction.NEXT -> {
                    val sequence = notDownloadedChapters.asSequence()
                    if (amount > 0) sequence.take(amount).toList() else sequence.toList()
                }
                NovelDownloadAction.UNREAD -> {
                    notDownloadedChapters.filter { !it.read }
                }
                NovelDownloadAction.ALL -> {
                    notDownloadedChapters
                }
                NovelDownloadAction.NOT_DOWNLOADED -> {
                    notDownloadedChapters
                }
            }
        }

        internal fun selectTranslatedChaptersForDownloadByIds(
            chapterIds: Set<Long>,
            chapters: List<NovelChapter>,
            downloadedTranslatedChapterIds: Set<Long>,
            hasTranslationCache: (NovelChapter) -> Boolean,
        ): List<NovelChapter> {
            return chapters.filter { chapter ->
                chapter.id in chapterIds &&
                    chapter.id !in downloadedTranslatedChapterIds &&
                    hasTranslationCache(chapter)
            }
        }
    }

    override fun onDispose() {
        super.onDispose()
        State.Success.clearProcessedMemo()
    }
}

@Immutable
internal data class NovelTrackingSummary(
    val trackingCount: Int,
    val hasLoggedInTrackers: Boolean,
)

internal fun resolveNovelTrackingSummary(
    tracks: List<NovelTrack>,
    loggedInNovelTrackerIds: Set<Long>,
): NovelTrackingSummary {
    val trackingCount = tracks.count { it.trackerId in loggedInNovelTrackerIds }
    return NovelTrackingSummary(
        trackingCount = trackingCount,
        hasLoggedInTrackers = loggedInNovelTrackerIds.isNotEmpty(),
    )
}

internal fun resolveDefaultNovelExcludedScanlatorsByChapterCount(
    scanlatorChapterCounts: Map<String, Int>,
    availableScanlators: Set<String>,
    excludedScanlators: Set<String>,
): Set<String>? {
    val normalizedAvailable = availableScanlators
        .asSequence()
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .toSet()
    if (normalizedAvailable.size < 2) return emptySet()

    val normalizedCounts = scanlatorChapterCounts
        .asSequence()
        .mapNotNull { (scanlator, count) ->
            scanlator.trim().takeIf { it.isNotEmpty() }?.let { it to count }
        }
        .filter { (scanlator, _) -> scanlator in normalizedAvailable }
        .toMap()
    if (normalizedCounts.size < 2) return emptySet()

    val currentSelection = resolveSelectedNovelScanlator(
        availableScanlators = normalizedAvailable,
        excludedScanlators = excludedScanlators,
    )
    if (currentSelection != null && currentSelection in normalizedCounts) return null

    val selectedScanlator = normalizedCounts.entries
        .sortedWith(
            compareByDescending<Map.Entry<String, Int>> { it.value }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.key },
        )
        .firstOrNull()
        ?.key
        ?: return emptySet()

    return normalizedAvailable - selectedScanlator
}

internal fun resolveDeferredDefaultNovelExcludedScanlators(
    shouldAttemptAutoSelection: Boolean,
    storedExcludedScanlators: Set<String>,
    availableScanlators: Set<String>,
    scanlatorChapterCounts: Map<String, Int>,
): Set<String>? {
    if (!shouldAttemptAutoSelection) return null
    return resolveDefaultNovelExcludedScanlatorsByChapterCount(
        scanlatorChapterCounts = scanlatorChapterCounts,
        availableScanlators = availableScanlators,
        excludedScanlators = storedExcludedScanlators,
    )
}

internal fun resolveSelectedNovelScanlator(
    availableScanlators: Set<String>,
    excludedScanlators: Set<String>,
): String? {
    if (availableScanlators.isEmpty()) return null
    val effectiveExcluded = excludedScanlators.intersect(availableScanlators)
    val included = availableScanlators - effectiveExcluded
    return included.singleOrNull()
}

internal fun resolveNovelExcludedScanlatorsForSelection(
    selectedScanlator: String?,
    availableScanlators: Set<String>,
): Set<String> {
    val selection = selectedScanlator?.trim().orEmpty()
    if (selection.isEmpty()) return emptySet()
    val normalizedAvailable = availableScanlators
        .asSequence()
        .map { scanlator -> scanlator.trim() }
        .filter { scanlator -> scanlator.isNotEmpty() }
        .toSet()
    if (selection !in normalizedAvailable) return emptySet()
    return normalizedAvailable - selection
}

internal fun resolveNovelRefreshErrorMessage(
    error: Throwable,
    likelyWebViewLoginRequired: Boolean,
): String? {
    val isConnectivityLikeError = error.message?.contains("Could not reach", ignoreCase = true) == true
    if (likelyWebViewLoginRequired && (isConnectivityLikeError || error is NoChaptersException)) {
        return null
    }
    return when (error) {
        is NoChaptersException -> "No chapters found"
        else -> error.message ?: "Failed to refresh"
    }
}

@Immutable
internal sealed interface NovelChapterDisplayRow {
    @Immutable
    data class BranchChapter(
        val chapter: NovelChapter,
        val displayNumber: Int,
    ) : NovelChapterDisplayRow

    @Immutable
    data class ChapterGroup(
        val chapterNumber: Double,
        val displayNumber: Int,
        val chapters: List<NovelChapter>,
    ) : NovelChapterDisplayRow {
        val groupKey: Long = chapterNumber.toBits()
    }

    @Immutable
    data class ChapterVariant(
        val chapter: NovelChapter,
        val displayNumber: Int,
    ) : NovelChapterDisplayRow

    @Immutable
    data class VolumeGroup(
        val title: String,
        val displayNumber: Int,
        val chapters: List<NovelChapter>,
    ) : NovelChapterDisplayRow {
        val groupKey: Long = title.lowercase().hashCode().toLong()
    }

    @Immutable
    data class VolumeChapter(
        val chapter: NovelChapter,
        val displayNumber: Int,
        val title: String,
    ) : NovelChapterDisplayRow
}

@Immutable
internal data class NovelChapterDisplayData(
    val chapterGroups: List<NovelChapterDisplayRow.ChapterGroup>,
    val displayRows: List<NovelChapterDisplayRow>,
    val volumeGroups: List<NovelChapterDisplayRow.VolumeGroup> = emptyList(),
)

internal fun resolveNovelBranchChapterRows(
    chapters: List<NovelChapter>,
): List<NovelChapterDisplayRow.BranchChapter> {
    return chapters.mapIndexed { index, chapter ->
        NovelChapterDisplayRow.BranchChapter(
            chapter = chapter,
            displayNumber = index + 1,
        )
    }
}

private data class NovelVolumeMatch(
    val title: String,
    val childTitle: String,
)

private val lnoriBookVolumePathRegex = Regex(
    pattern = "(?:^|/)book/\\d+/[^#]*-vol-(\\d+)(?:[#/?].*)?",
    option = RegexOption.IGNORE_CASE,
)
private val novelVolumeNameRegex = Regex(
    pattern = "^(.+?\\bVol(?:ume)?\\.?\\s*(\\d+)\\b)\\s*-\\s*(.+)$",
    option = RegexOption.IGNORE_CASE,
)
private val simpleVolumeNameRegex = Regex(
    pattern = "^(Volume\\s+(\\d+)\\b)\\s*-\\s*(.+)$",
    option = RegexOption.IGNORE_CASE,
)

internal fun shouldGroupNovelChaptersByVolume(chapters: List<NovelChapter>): Boolean {
    if (chapters.size < 2) return false
    val matches = chapters.mapNotNull(::matchNovelVolumeChapter)
    if (matches.size < 2) return false
    return matches.size == chapters.size &&
        matches.map { it.title }.distinct().isNotEmpty()
}

internal fun resolveNovelVolumeChapterDisplayData(
    chapters: List<NovelChapter>,
    expandedVolumeKeys: Set<Long>,
): NovelChapterDisplayData {
    val matched = chapters.mapNotNull { chapter ->
        matchNovelVolumeChapter(chapter)?.let { chapter to it }
    }
    if (matched.size != chapters.size || matched.isEmpty()) {
        return NovelChapterDisplayData(
            chapterGroups = emptyList(),
            displayRows = resolveNovelBranchChapterRows(chapters),
            volumeGroups = emptyList(),
        )
    }

    val volumeGroups = matched
        .groupBy { (_, volume) -> volume.title }
        .values
        .mapIndexed { index, entries ->
            NovelChapterDisplayRow.VolumeGroup(
                title = entries.first().second.title,
                displayNumber = index + 1,
                chapters = entries.map { it.first },
            )
        }

    val childTitlesById = matched.associate { (chapter, volume) -> chapter.id to volume.childTitle }
    val displayRows = buildList {
        volumeGroups.forEach { group ->
            add(group)
            if (group.groupKey in expandedVolumeKeys) {
                group.chapters.forEachIndexed { chapterIndex, chapter ->
                    add(
                        NovelChapterDisplayRow.VolumeChapter(
                            chapter = chapter,
                            displayNumber = chapterIndex + 1,
                            title = childTitlesById[chapter.id] ?: chapter.name,
                        ),
                    )
                }
            }
        }
    }

    return NovelChapterDisplayData(
        chapterGroups = emptyList(),
        displayRows = displayRows,
        volumeGroups = volumeGroups,
    )
}

private fun matchNovelVolumeChapter(chapter: NovelChapter): NovelVolumeMatch? {
    val pathVolumeNumber = lnoriBookVolumePathRegex.find(chapter.url)
        ?.groupValues
        ?.getOrNull(1)
        ?.toIntOrNull()

    val simpleNameMatch = simpleVolumeNameRegex.find(chapter.name)
    if (simpleNameMatch != null) {
        val number = simpleNameMatch.groupValues.getOrNull(2)?.toIntOrNull() ?: pathVolumeNumber
        val childTitle = simpleNameMatch.groupValues.getOrNull(3)?.trim().orEmpty()
        if (number != null && childTitle.isNotBlank()) {
            return NovelVolumeMatch(title = "Volume $number", childTitle = childTitle)
        }
    }

    val nameMatch = novelVolumeNameRegex.find(chapter.name)
    if (nameMatch != null) {
        val number = nameMatch.groupValues.getOrNull(2)?.toIntOrNull() ?: pathVolumeNumber
        val childTitle = nameMatch.groupValues.getOrNull(3)?.trim().orEmpty()
        if (number != null && childTitle.isNotBlank()) {
            return NovelVolumeMatch(title = "Volume $number", childTitle = childTitle)
        }
    }

    return null
}

private fun resolveNovelChapterGroups(
    chapters: List<NovelChapter>,
): List<NovelChapterDisplayRow.ChapterGroup> {
    return chapters
        .groupBy { it.chapterNumber }
        .values
        .mapIndexed { index, groupedChapters ->
            val sortedVariants = groupedChapters.sortedWith(
                compareBy<NovelChapter> { it.sourceOrder }
                    .thenBy { it.scanlator.orEmpty() }
                    .thenBy { it.id },
            )
            NovelChapterDisplayRow.ChapterGroup(
                chapterNumber = sortedVariants.first().chapterNumber,
                displayNumber = index + 1,
                chapters = sortedVariants,
            )
        }
}

internal fun resolveNovelChapterDisplayData(
    chapters: List<NovelChapter>,
    groupedByChapter: Boolean,
    expandedGroupKeys: Set<Long>,
): NovelChapterDisplayData {
    if (!groupedByChapter) {
        val displayRows = resolveNovelBranchChapterRows(chapters)
        return NovelChapterDisplayData(
            chapterGroups = emptyList(),
            displayRows = displayRows,
        )
    }

    val chapterGroups = resolveNovelChapterGroups(chapters)
    val displayRows = buildList {
        chapterGroups.forEach { group ->
            add(group)
            if (group.groupKey in expandedGroupKeys) {
                group.chapters.forEach { chapter ->
                    add(
                        NovelChapterDisplayRow.ChapterVariant(
                            chapter = chapter,
                            displayNumber = group.displayNumber,
                        ),
                    )
                }
            }
        }
    }

    return NovelChapterDisplayData(
        chapterGroups = chapterGroups,
        displayRows = displayRows,
    )
}

internal fun resolveNovelGroupedChapterRows(
    chapters: List<NovelChapter>,
    expandedGroupKeys: Set<Long>,
): List<NovelChapterDisplayRow> {
    return resolveNovelChapterDisplayData(
        chapters = chapters,
        groupedByChapter = true,
        expandedGroupKeys = expandedGroupKeys,
    ).displayRows
}

internal fun resolveNovelVisibleChapterRows(
    rows: List<NovelChapterDisplayRow>,
    visibleTopLevelCount: Int,
    groupedByChapter: Boolean,
): List<NovelChapterDisplayRow> {
    if (visibleTopLevelCount <= 0) return emptyList()
    if (!groupedByChapter) {
        return rows.take(visibleTopLevelCount)
    }

    return buildList {
        var visibleGroups = 0
        rows.forEach { row ->
            when (row) {
                is NovelChapterDisplayRow.BranchChapter -> {
                    if (visibleGroups >= visibleTopLevelCount) return@buildList
                    add(row)
                }
                is NovelChapterDisplayRow.ChapterGroup -> {
                    if (visibleGroups >= visibleTopLevelCount) return@buildList
                    visibleGroups++
                    add(row)
                }
                is NovelChapterDisplayRow.ChapterVariant -> {
                    if (visibleGroups in 1..visibleTopLevelCount) {
                        add(row)
                    }
                }
                is NovelChapterDisplayRow.VolumeGroup -> {
                    if (visibleGroups >= visibleTopLevelCount) return@buildList
                    visibleGroups++
                    add(row)
                }
                is NovelChapterDisplayRow.VolumeChapter -> {
                    if (visibleGroups in 1..visibleTopLevelCount) {
                        add(row)
                    }
                }
            }
        }
    }
}

internal fun resolveNovelChapterRowCount(
    chapters: List<NovelChapter>,
    expandedGroupKeys: Set<Long>,
    groupedByChapter: Boolean,
): Int {
    if (!groupedByChapter) return chapters.size
    return resolveNovelGroupedChapterRows(chapters, expandedGroupKeys).size
}

internal fun resolveNovelChapterRowIndex(
    rows: List<NovelChapterDisplayRow>,
    targetChapterId: Long,
): Int {
    val expandedVolumeChapterIndex = rows.indexOfFirst { row ->
        row is NovelChapterDisplayRow.VolumeChapter && row.chapter.id == targetChapterId
    }
    if (expandedVolumeChapterIndex >= 0) return expandedVolumeChapterIndex

    return rows.indexOfFirst { row ->
        when (row) {
            is NovelChapterDisplayRow.BranchChapter -> row.chapter.id == targetChapterId
            is NovelChapterDisplayRow.ChapterGroup -> row.chapters.any { it.id == targetChapterId }
            is NovelChapterDisplayRow.ChapterVariant -> row.chapter.id == targetChapterId
            is NovelChapterDisplayRow.VolumeGroup -> row.chapters.any { it.id == targetChapterId }
            is NovelChapterDisplayRow.VolumeChapter -> row.chapter.id == targetChapterId
        }
    }
}

internal fun resolveNovelChapterRowIndex(
    chapters: List<NovelChapter>,
    expandedGroupKeys: Set<Long>,
    groupedByChapter: Boolean,
    targetChapterId: Long,
): Int {
    val rows = resolveNovelChapterDisplayData(
        chapters = chapters,
        groupedByChapter = groupedByChapter,
        expandedGroupKeys = expandedGroupKeys,
    ).displayRows
    return resolveNovelChapterRowIndex(
        rows = rows,
        targetChapterId = targetChapterId,
    )
}

internal fun resolveNovelChapterGroupKey(chapterNumber: Double): Long {
    return chapterNumber.toBits()
}

/**
 * Merges a batch of [NovelDownloadCacheEvent.ChaptersChanged] events into a single
 * set of downloaded chapter IDs. This eliminates per-chapter recompositions
 * when downloading many chapters at once.
 *
 * For 500 chapters downloaded sequentially, this reduces recompositions from
 * 500 (one per chapter) to ~5 (one per ~200ms batch window).
 */
internal fun mergeDownloadBatchEvents(
    novelId: Long,
    currentIds: Set<Long>,
    events: List<NovelDownloadCacheEvent.ChaptersChanged>,
): Set<Long> {
    var result = currentIds
    for (event in events) {
        if (event.novelId != novelId) continue
        result = if (event.downloaded) {
            result + event.chapterIds
        } else {
            result - event.chapterIds
        }
    }
    return result
}

internal fun shouldApplyDefaultChapterFlags(novel: Novel): Boolean {
    return !novel.favorite && novel.chapterFlags == Novel.SHOW_ALL
}

/**
 * Process-wide cache of resolved "similar titles" so reopening an entry does not re-run
 * the multi-source suggestion pipeline (external APIs + plugin searches) every time.
 */
private object NovelSuggestionsSessionCache {
    private const val TTL_MS = 12 * 60 * 60 * 1000L
    private const val MAX_ENTRIES = 48

    private data class Entry(
        val seed: SuggestionSeed,
        val state: SuggestionState.Success,
        val cachedAt: Long,
    )

    private val entries = object : java.util.LinkedHashMap<Long, Entry>(MAX_ENTRIES + 1, 1f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Long, Entry>?): Boolean {
            return size > MAX_ENTRIES
        }
    }

    @Synchronized
    fun get(novelId: Long, seed: SuggestionSeed? = null): SuggestionState.Success? {
        val entry = entries[novelId] ?: return null
        if (System.currentTimeMillis() - entry.cachedAt > TTL_MS) {
            entries.remove(novelId)
            return null
        }
        if (seed != null && entry.seed != seed) return null
        return entry.state
    }

    @Synchronized
    fun put(novelId: Long, seed: SuggestionSeed, state: SuggestionState.Success) {
        entries[novelId] = Entry(seed, state, System.currentTimeMillis())
    }

    @Synchronized
    fun clear() {
        entries.clear()
    }
}
