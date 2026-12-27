package eu.kanade.tachiyomi.ui.entries.anime

import android.content.Context
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Immutable
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.flowWithLifecycle
import aniyomi.core.common.torrent.DisabledTorrServerException
import aniyomi.core.common.torrent.TorrentPreferences
import aniyomi.core.common.torrent.TorrentServerUtils
import aniyomi.domain.anime.SeasonAnime
import aniyomi.domain.anime.SeasonDisplayMode
import cafe.adriel.voyager.core.model.StateScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import eu.kanade.core.util.addOrRemove
import eu.kanade.core.util.insertSeparators
import eu.kanade.domain.base.BasePreferences
import eu.kanade.domain.entries.anime.interactor.AnimeRatingFetcher
import eu.kanade.domain.entries.anime.interactor.SetAnimeViewerFlags
import eu.kanade.domain.entries.anime.interactor.SyncSeasonsWithSource
import eu.kanade.domain.entries.anime.interactor.UpdateAnime
import eu.kanade.domain.entries.anime.model.effectiveDownloadedFilter
import eu.kanade.domain.entries.anime.model.effectiveSeasonDownloadedFilter
import eu.kanade.domain.entries.anime.model.toSAnime
import eu.kanade.domain.entries.metadata.FetchEntryMetadataFromTracker
import eu.kanade.domain.entries.metadata.TrackerMetadataFetchOutcome
import eu.kanade.domain.items.episode.interactor.FetchEpisodePreviews
import eu.kanade.domain.items.episode.interactor.SetSeenStatus
import eu.kanade.domain.items.episode.interactor.SyncEpisodesWithSource
import eu.kanade.domain.metadata.interactor.GetAnimeMetadata
import eu.kanade.domain.metadata.model.MetadataLoadError
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.domain.track.anime.interactor.AddAnimeTracks
import eu.kanade.domain.track.anime.interactor.RefreshAnimeTracks
import eu.kanade.domain.track.anime.interactor.TrackEpisode
import eu.kanade.domain.track.model.AutoTrackState
import eu.kanade.domain.track.service.TrackPreferences
import eu.kanade.presentation.entries.DownloadAction
import eu.kanade.presentation.entries.anime.components.EpisodeDownloadAction
import eu.kanade.presentation.series.anime.resolveAnimeResumeEpisode
import eu.kanade.presentation.util.TargetChapterCalculator
import eu.kanade.presentation.util.formattedMessage
import eu.kanade.tachiyomi.animesource.AnimeCatalogueSource
import eu.kanade.tachiyomi.animesource.AnimeSource
import eu.kanade.tachiyomi.animesource.UnmeteredSource
import eu.kanade.tachiyomi.animesource.model.FetchType
import eu.kanade.tachiyomi.animesource.model.SAnime
import eu.kanade.tachiyomi.animesource.model.Video
import eu.kanade.tachiyomi.data.download.anime.AnimeDownloadCache
import eu.kanade.tachiyomi.data.download.anime.AnimeDownloadManager
import eu.kanade.tachiyomi.data.download.anime.model.AnimeDownload
import eu.kanade.tachiyomi.data.suggestions.SuggestionCoordinator
import eu.kanade.tachiyomi.data.suggestions.SuggestionItem
import eu.kanade.tachiyomi.data.suggestions.SuggestionSeed
import eu.kanade.tachiyomi.data.suggestions.SuggestionSourceWeight
import eu.kanade.tachiyomi.data.suggestions.SuggestionState
import eu.kanade.tachiyomi.data.suggestions.SuggestionTitleResolver
import eu.kanade.tachiyomi.data.suggestions.anime.AnimeFallbackOutcome
import eu.kanade.tachiyomi.data.suggestions.anime.AnimeSearchFallbackEngine
import eu.kanade.tachiyomi.data.suggestions.sources.SuggestionMediaType
import eu.kanade.tachiyomi.data.suggestions.util.bestMatchScoreFor
import eu.kanade.tachiyomi.data.suggestions.util.dedupeByCleanTitle
import eu.kanade.tachiyomi.data.torrent.service.TorrentServerService
import eu.kanade.tachiyomi.data.track.EnhancedAnimeTracker
import eu.kanade.tachiyomi.data.track.TrackerManager
import eu.kanade.tachiyomi.network.HttpException
import eu.kanade.tachiyomi.source.anime.isSourceForTorrents
import eu.kanade.tachiyomi.ui.entries.anime.track.AnimeTrackItem
import eu.kanade.tachiyomi.ui.entries.mergeNewItemIds
import eu.kanade.tachiyomi.ui.player.PlaybackPlayerPreference
import eu.kanade.tachiyomi.ui.player.PlaybackSelectionPreferences
import eu.kanade.tachiyomi.ui.player.settings.GesturePreferences
import eu.kanade.tachiyomi.ui.player.settings.PlayerPreferences
import eu.kanade.tachiyomi.util.AniChartApi
import eu.kanade.tachiyomi.util.TtlCache
import eu.kanade.tachiyomi.util.episode.getNextUnseen
import eu.kanade.tachiyomi.util.removeCovers
import eu.kanade.tachiyomi.util.system.toast
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import logcat.LogPriority
import mihon.domain.items.episode.interactor.FilterEpisodesForDownload
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.core.common.preference.CheckboxState
import tachiyomi.core.common.preference.TriState
import tachiyomi.core.common.preference.mapAsCheckboxState
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.core.common.util.lang.launchNonCancellable
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.core.common.util.lang.withUIContext
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.category.anime.interactor.GetAnimeCategories
import tachiyomi.domain.category.anime.interactor.SetAnimeCategories
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.download.service.DownloadPreferences
import tachiyomi.domain.entries.anime.interactor.GetAnimeWithEpisodesAndSeasons
import tachiyomi.domain.entries.anime.interactor.GetDuplicateLibraryAnime
import tachiyomi.domain.entries.anime.interactor.SetAnimeEpisodeFlags
import tachiyomi.domain.entries.anime.interactor.SetAnimeSeasonFlags
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.entries.anime.model.NoSeasonsException
import tachiyomi.domain.entries.anime.repository.AnimeRepository
import tachiyomi.domain.entries.applyFilter
import tachiyomi.domain.items.episode.interactor.GetEpisodesByAnimeId
import tachiyomi.domain.items.episode.interactor.SetAnimeDefaultEpisodeFlags
import tachiyomi.domain.items.episode.interactor.UpdateEpisode
import tachiyomi.domain.items.episode.model.Episode
import tachiyomi.domain.items.episode.model.EpisodeUpdate
import tachiyomi.domain.items.episode.model.NoEpisodesException
import tachiyomi.domain.items.episode.service.calculateEpisodeGap
import tachiyomi.domain.items.episode.service.getEpisodeSort
import tachiyomi.domain.items.season.interactor.SetAnimeDefaultSeasonFlags
import tachiyomi.domain.items.season.service.getSeasonSortComparator
import tachiyomi.domain.items.season.service.seasonSortAlphabetically
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.metadata.model.ExternalMetadata
import tachiyomi.domain.metadata.model.MetadataSource
import tachiyomi.domain.source.anime.service.AnimeSourceManager
import tachiyomi.domain.track.anime.interactor.GetAnimeTracks
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.source.local.entries.anime.isLocal
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.util.Calendar
import kotlin.math.floor

class AnimeScreenModel(
    private val context: Context,
    private val lifecycle: Lifecycle,
    private val animeId: Long,
    private val isFromSource: Boolean,
    private val basePreferences: BasePreferences = Injekt.get(),
    private val uiPreferences: eu.kanade.domain.ui.UiPreferences = Injekt.get(),
    private val downloadPreferences: DownloadPreferences = Injekt.get(),
    private val libraryPreferences: LibraryPreferences = Injekt.get(),
    private val trackPreferences: TrackPreferences = Injekt.get(),
    internal val playerPreferences: PlayerPreferences = Injekt.get(),
    internal val gesturePreferences: GesturePreferences = Injekt.get(),
    private val trackerManager: TrackerManager = Injekt.get(),
    private val trackEpisode: TrackEpisode = Injekt.get(),
    private val sourceManager: AnimeSourceManager = Injekt.get(),
    private val downloadManager: AnimeDownloadManager = Injekt.get(),
    private val downloadCache: AnimeDownloadCache = Injekt.get(),
    private val getAnimeAndEpisodesAndSeasons: GetAnimeWithEpisodesAndSeasons = Injekt.get(),
    private val getDuplicateLibraryAnime: GetDuplicateLibraryAnime = Injekt.get(),
    private val setAnimeEpisodeFlags: SetAnimeEpisodeFlags = Injekt.get(),
    private val setAnimeDefaultEpisodeFlags: SetAnimeDefaultEpisodeFlags = Injekt.get(),
    private val setAnimeSeasonFlags: SetAnimeSeasonFlags = Injekt.get(),
    private val setAnimeDefaultSeasonFlags: SetAnimeDefaultSeasonFlags = Injekt.get(),
    private val setSeenStatus: SetSeenStatus = Injekt.get(),
    private val updateEpisode: UpdateEpisode = Injekt.get(),
    private val updateAnime: UpdateAnime = Injekt.get(),
    private val animeRatingFetcher: AnimeRatingFetcher = Injekt.get(),
    private val syncEpisodesWithSource: SyncEpisodesWithSource = Injekt.get(),
    private val syncSeasonsWithSource: SyncSeasonsWithSource = Injekt.get(),
    private val fetchEpisodePreviews: FetchEpisodePreviews = FetchEpisodePreviews(),
    private val getCategories: GetAnimeCategories = Injekt.get(),
    private val getTracks: GetAnimeTracks = Injekt.get(),
    private val addTracks: AddAnimeTracks = Injekt.get(),
    private val setAnimeCategories: SetAnimeCategories = Injekt.get(),
    private val animeRepository: AnimeRepository = Injekt.get(),
    private val animeHistoryRepository: tachiyomi.domain.history.anime.repository.AnimeHistoryRepository = Injekt.get(),
    private val getEpisodesByAnimeId: GetEpisodesByAnimeId = Injekt.get(),
    private val filterEpisodesForDownload: FilterEpisodesForDownload = Injekt.get(),
    internal val setAnimeViewerFlags: SetAnimeViewerFlags = Injekt.get(),
    private val preferenceStore: tachiyomi.core.common.preference.PreferenceStore = Injekt.get(),
    private val getAnimeMetadata: GetAnimeMetadata = Injekt.get(),
    private val fetchEntryMetadataFromTracker: FetchEntryMetadataFromTracker = Injekt.get(),
    private val suggestionCoordinator: SuggestionCoordinator = Injekt.get(),
    private val sourcePreferences: SourcePreferences = Injekt.get(),
    private val torrentPreferences: TorrentPreferences = Injekt.get(),
    private val torrentServerUtils: TorrentServerUtils = Injekt.get(),
    val snackbarHostState: SnackbarHostState = SnackbarHostState(),
) : StateScreenModel<AnimeScreenModel.State>(State.Loading) {

    private val searchFallbackEngine = AnimeSearchFallbackEngine()

    private val successState: State.Success?
        get() = state.value as? State.Success

    val anime: Anime?
        get() = successState?.anime

    val source: AnimeSource?
        get() = successState?.source

    fun isTorrentEnabled(): Boolean = torrentPreferences.torrServerEnable().get()

    private suspend fun startTorrentServerIfNeeded(source: AnimeSource?) {
        if (!isTorrentEnabled()) return
        if (!source.isSourceForTorrents()) return

        val started = TorrentServerService.startAndWait(timeoutSeconds = 10)
        if (!started) throw DisabledTorrServerException()
        torrentServerUtils.setTrackersList()
    }

    private val isFavorited: Boolean
        get() = anime?.favorite ?: false

    private val processedEpisodes: List<EpisodeList.Item>?
        get() = successState?.processedEpisodes

    val episodeSwipeStartAction = libraryPreferences.swipeEpisodeEndAction().get()
    val episodeSwipeEndAction = libraryPreferences.swipeEpisodeStartAction().get()
    var autoTrackState = trackPreferences.autoUpdateTrackOnMarkRead().get()

    val showNextEpisodeAirTime = trackPreferences.showNextEpisodeAiringTime().get()
    val alwaysUseExternalPlayer = playerPreferences.alwaysUseExternalPlayer().get()
    val alwaysAskOnEpisodeClick = playerPreferences.alwaysAskOnEpisodeClick().get()
    val useExternalDownloader = downloadPreferences.useExternalDownloader().get()

    val isUpdateIntervalEnabled =
        LibraryPreferences.ENTRY_OUTSIDE_RELEASE_PERIOD in libraryPreferences.autoUpdateItemRestrictions().get()

    private val selectedPositions: Array<Int> = arrayOf(-1, -1) // first and last selected index in list
    private val selectedEpisodeIds: HashSet<Long> = HashSet()

    internal var isFromChangeCategory: Boolean = false

    fun getPreferredDubbing(): String {
        return when (getPreferredPlayer()) {
            PlaybackPlayerPreference.KODIK -> getPreferredDubbingKodik()
            PlaybackPlayerPreference.PARLORATE -> getPreferredDubbingParlorate()
            PlaybackPlayerPreference.CDN, PlaybackPlayerPreference.AUTO -> getPreferredDubbingCdn()
        }
    }

    fun setPreferredDubbing(dubbing: String) {
        when (getPreferredPlayer()) {
            PlaybackPlayerPreference.KODIK -> setPreferredDubbingKodik(dubbing)
            PlaybackPlayerPreference.PARLORATE -> setPreferredDubbingParlorate(dubbing)
            PlaybackPlayerPreference.CDN, PlaybackPlayerPreference.AUTO -> setPreferredDubbingCdn(dubbing)
        }
    }

    fun getPreferredQuality(): String {
        return when (getPreferredPlayer()) {
            PlaybackPlayerPreference.KODIK -> getPreferredQualityKodik()
            PlaybackPlayerPreference.PARLORATE -> getPreferredQualityParlorate()
            PlaybackPlayerPreference.CDN, PlaybackPlayerPreference.AUTO -> getPreferredQualityCdn()
        }
    }

    fun setPreferredQuality(quality: String) {
        when (getPreferredPlayer()) {
            PlaybackPlayerPreference.KODIK -> setPreferredQualityKodik(quality)
            PlaybackPlayerPreference.PARLORATE -> setPreferredQualityParlorate(quality)
            PlaybackPlayerPreference.CDN, PlaybackPlayerPreference.AUTO -> setPreferredQualityCdn(quality)
        }
    }

    fun getPreferredPlayer(): PlaybackPlayerPreference {
        return PlaybackPlayerPreference.fromPreference(
            preferenceStore.getString("anime_player_pref_$animeId", PlaybackPlayerPreference.AUTO.name).get(),
        )
    }

    fun setPreferredPlayer(player: PlaybackPlayerPreference) {
        preferenceStore.getString("anime_player_pref_$animeId", PlaybackPlayerPreference.AUTO.name).set(player.name)
    }

    fun getPreferredDubbingCdn(): String {
        return preferenceStore.getString("anime_dubbing_pref_cdn_$animeId", "").get()
    }

    fun setPreferredDubbingCdn(dubbing: String) {
        preferenceStore.getString("anime_dubbing_pref_cdn_$animeId", "").set(dubbing)
    }

    fun getPreferredDubbingKodik(): String {
        return preferenceStore.getString("anime_dubbing_pref_kodik_$animeId", "").get()
    }

    fun setPreferredDubbingKodik(dubbing: String) {
        preferenceStore.getString("anime_dubbing_pref_kodik_$animeId", "").set(dubbing)
    }

    fun getPreferredDubbingParlorate(): String {
        return preferenceStore.getString("anime_dubbing_pref_parlorate_$animeId", "").get()
    }

    fun setPreferredDubbingParlorate(dubbing: String) {
        preferenceStore.getString("anime_dubbing_pref_parlorate_$animeId", "").set(dubbing)
    }

    fun getPreferredQualityCdn(): String {
        return preferenceStore.getString("anime_quality_pref_cdn_$animeId", "best").get()
    }

    fun setPreferredQualityCdn(quality: String) {
        preferenceStore.getString("anime_quality_pref_cdn_$animeId", "best").set(quality)
    }

    fun getPreferredQualityKodik(): String {
        return preferenceStore.getString("anime_quality_pref_kodik_$animeId", "best").get()
    }

    fun setPreferredQualityKodik(quality: String) {
        preferenceStore.getString("anime_quality_pref_kodik_$animeId", "best").set(quality)
    }

    fun getPreferredQualityParlorate(): String {
        return preferenceStore.getString("anime_quality_pref_parlorate_$animeId", "best").get()
    }

    fun setPreferredQualityParlorate(quality: String) {
        preferenceStore.getString("anime_quality_pref_parlorate_$animeId", "best").set(quality)
    }

    fun getPlaybackSelectionPreferences(): PlaybackSelectionPreferences {
        return PlaybackSelectionPreferences(
            preferredPlayer = getPreferredPlayer(),
            preferredDubbingCdn = getPreferredDubbingCdn(),
            preferredDubbingKodik = getPreferredDubbingKodik(),
            preferredDubbingParlorate = getPreferredDubbingParlorate(),
            preferredQualityCdn = getPreferredQualityCdn(),
            preferredQualityKodik = getPreferredQualityKodik(),
            preferredQualityParlorate = getPreferredQualityParlorate(),
        )
    }

    fun setPlaybackSelectionPreferences(preferences: PlaybackSelectionPreferences) {
        setPreferredPlayer(preferences.preferredPlayer)
        setPreferredDubbingCdn(preferences.preferredDubbingCdn)
        setPreferredDubbingKodik(preferences.preferredDubbingKodik)
        setPreferredDubbingParlorate(preferences.preferredDubbingParlorate)
        setPreferredQualityCdn(preferences.preferredQualityCdn)
        setPreferredQualityKodik(preferences.preferredQualityKodik)
        setPreferredQualityParlorate(preferences.preferredQualityParlorate)
    }

    internal val autoOpenTrack: Boolean
        get() = successState?.hasLoggedInTrackers == true && trackPreferences.trackOnAddingToLibrary().get()

    /**
     * Helper function to update the UI state only if it's currently in success state
     */
    private fun buildSuggestionSeed(anime: Anime, metadata: ExternalMetadata?): SuggestionSeed {
        val title = anime.title
        // Collect all available title aliases from metadata:
        // - searchQuery: the winning search query that MetadataResolver resolved
        // - Any additional derived variants are handled inside SuggestionTitleResolver
        val metadataTitles = buildList {
            if (metadata != null &&
                metadata.searchQuery.isNotBlank() &&
                !metadata.searchQuery.startsWith("tracking:", ignoreCase = true)
            ) {
                add(metadata.searchQuery)
            }
        }
        val candidates = eu.kanade.tachiyomi.data.suggestions.SuggestionTitleResolver.resolveCandidates(
            title = title,
            description = anime.description,
            url = anime.url,
            metadataAlternativeTitles = metadataTitles,
        )
        return SuggestionSeed(
            mediaType = SuggestionMediaType.ANIME,
            primaryTitle = title,
            candidateTitles = candidates,
            description = anime.description,
            author = anime.author,
            genres = anime.genre,
        )
    }

    private fun Anime.toCatalogueSource(): AnimeCatalogueSource? =
        Injekt.get<tachiyomi.domain.source.anime.service.AnimeSourceManager>().getOrStub(
            source,
        ) as? AnimeCatalogueSource

    private var suggestionSeedUsed: SuggestionSeed? = null

    fun getSuggestionSeed(): SuggestionSeed? = suggestionSeedUsed
    private var suggestionsJob: Job? = null

    fun retrySuggestions() {
        val success = successState ?: return
        val seed = buildSuggestionSeed(success.anime, success.animeMetadata)
        eu.kanade.tachiyomi.data.suggestions.SuggestionCache.invalidateForSeed(seed, success.anime.url)
        loadSuggestions(
            seed,
            anime = success.anime,
            source = success.anime.toCatalogueSource(),
            force = true,
        )
    }

    private fun emitProgressiveSuggestions(list: List<SuggestionItem>, currentAnime: Anime?) {
        val seed = suggestionSeedUsed ?: return
        val sorted = synchronized(list) {
            list.dedupeByCleanTitle(seed)
                .filter { item ->
                    val isSelf = SuggestionTitleResolver.isSameProviderEntry(item, currentAnime?.url)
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
        anime: Anime? = null,
        source: AnimeCatalogueSource? = null,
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
            AnimeSuggestionsSessionCache.get(animeId, seed)?.let { cached ->
                suggestionSeedUsed = seed
                updateSuccessState { it.copy(suggestions = cached) }
                return
            }
        }
        suggestionSeedUsed = seed

        val currentAnime = anime ?: successState?.anime
        val currentSource = source ?: (
            currentAnime?.let {
                Injekt.get<tachiyomi.domain.source.anime.service.AnimeSourceManager>().getOrStub(it.source)
            } as? AnimeCatalogueSource
            )

        suggestionsJob?.cancel()
        suggestionsJob = screenModelScope.launchIO {
            updateSuccessState { it.copy(suggestions = SuggestionState.Loading) }
            try {
                val suggestionsList = java.util.Collections.synchronizedList(mutableListOf<SuggestionItem>())

                coroutineScope {
                    // Task 1: External Suggestions (AniList/etc)
                    launch {
                        try {
                            val externalResult = suggestionCoordinator.fetchSuggestions(seed, limit = 40)
                            if (externalResult.items.isNotEmpty()) {
                                val externalFiltered = externalResult.items.filter { item ->
                                    val isSelf = SuggestionTitleResolver.isSameProviderEntry(item, currentAnime?.url)
                                    val isFranchise = eu.kanade.tachiyomi.data.suggestions
                                        .SuggestionTitleResolver.isFranchiseDuplicate(
                                            item.title,
                                            seed.primaryTitle,
                                        )
                                    !isSelf && !isFranchise
                                }
                                if (externalFiltered.isNotEmpty()) {
                                    synchronized(suggestionsList) {
                                        suggestionsList.addAll(externalFiltered)
                                    }
                                    emitProgressiveSuggestions(suggestionsList, currentAnime)
                                }
                            }
                        } catch (e: kotlin.coroutines.cancellation.CancellationException) {
                            throw e
                        } catch (e: OutOfMemoryError) {
                            logcat(LogPriority.WARN) {
                                "[AnimeScreenModel] External suggestions aborted (out of memory): ${e.message}"
                            }
                        } catch (e: LinkageError) {
                            logcat {
                                "[AnimeScreenModel] External suggestions failed (incompatible extension): ${e.message}"
                            }
                        } catch (e: Exception) {
                            logcat { "[AnimeScreenModel] External suggestions failed: ${e.message}" }
                        }
                    }

                    // Task 2: Search Fallback suggestions
                    if (currentAnime != null && currentSource != null) {
                        launch {
                            try {
                                val outcome = searchFallbackEngine.fetchSearchFallback(
                                    anime = currentAnime,
                                    source = currentSource,
                                    seed = seed,
                                    maxResults = 40,
                                    onProgress = { progressItems ->
                                        synchronized(suggestionsList) {
                                            val existingUrls = suggestionsList.map { it.providerUrl }.toSet()
                                            val newItems = progressItems.filter { it.providerUrl !in existingUrls }
                                            suggestionsList.addAll(newItems)
                                        }
                                        emitProgressiveSuggestions(suggestionsList, currentAnime)
                                    },
                                )
                                if (outcome is AnimeFallbackOutcome.Success && outcome.items.isNotEmpty()) {
                                    synchronized(suggestionsList) {
                                        val existingUrls = suggestionsList.map { it.providerUrl }.toSet()
                                        val newItems = outcome.items.filter { it.providerUrl !in existingUrls }
                                        suggestionsList.addAll(newItems)
                                    }
                                    emitProgressiveSuggestions(suggestionsList, currentAnime)
                                }
                            } catch (e: kotlin.coroutines.cancellation.CancellationException) {
                                throw e
                            } catch (e: OutOfMemoryError) {
                                logcat(LogPriority.WARN) {
                                    "[AnimeScreenModel] Native search fallback aborted (out of memory): ${e.message}"
                                }
                            } catch (e: LinkageError) {
                                logcat {
                                    "[AnimeScreenModel] Native search fallback failed (incompatible extension): ${e.message}"
                                }
                            } catch (e: Exception) {
                                logcat { "[AnimeScreenModel] Native search fallback failed: ${e.message}" }
                            }
                        }
                    }
                }

                val finalCombined = synchronized(suggestionsList) {
                    suggestionsList.dedupeByCleanTitle(seed)
                        .filter { item ->
                            val isSelf = SuggestionTitleResolver.isSameProviderEntry(item, currentAnime?.url)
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
                    finalCombined.isEmpty() -> SuggestionState.Empty()
                    else -> SuggestionState.Success(finalCombined)
                }
                if (nextState is SuggestionState.Success) {
                    AnimeSuggestionsSessionCache.put(animeId, seed, nextState)
                }
                updateSuccessState {
                    it.copy(suggestions = nextState)
                }
            } catch (e: kotlin.coroutines.cancellation.CancellationException) {
                throw e
            } catch (e: OutOfMemoryError) {
                // Suggestions are decorative: never let a source that exhausted the heap
                // take the whole process down while the user is merely reading an entry.
                logcat(LogPriority.WARN) {
                    "[AnimeScreenModel] Suggestions aborted (out of memory): ${e.message}"
                }
                updateSuccessState { it.copy(suggestions = SuggestionState.Empty()) }
            } catch (e: LinkageError) {
                logcat { "AnimeScreenModel suggestions fetch failed (incompatible extension): ${e.message}" }
                updateSuccessState {
                    it.copy(suggestions = SuggestionState.Error(e.message ?: "Incompatible extension"))
                }
            } catch (e: Exception) {
                logcat { "AnimeScreenModel suggestions fetch failed: ${e.message}" }
                updateSuccessState { it.copy(suggestions = SuggestionState.Error(e.message ?: "Unknown error")) }
            }
        }
    }

    private var metadataLoadJob: Job? = null

    private fun launchMetadataLoad(animeId: Long): Job {
        metadataLoadJob?.cancel()
        return screenModelScope.launchIO { loadAnimeMetadata(animeId) }.also { metadataLoadJob = it }
    }

    private inline fun updateSuccessState(func: (State.Success) -> State.Success) {
        mutableState.update {
            when (it) {
                State.Loading -> {
                    logcat(LogPriority.DEBUG) {
                        "AnimeScreenModel: dropping updateSuccessState mutation before initial state loaded"
                    }
                    it
                }
                is State.Success -> {
                    val updated = func(it)
                    cacheState(updated)
                    updated
                }
            }
        }
    }

    // Declared above `init` on purpose: init launches IO coroutines (fetchAnimeFromSource) that
    // read this field, and Kotlin runs property initializers in declaration order - declaring it
    // after init opens the same constructor-order race fixed in MangaScreenModel.
    // Guarded by ScreenModelInitOrderTest.

    // Lightweight in-memory TTL cache for recent anime details responses from source.
    // Bypasses the network for re-opens within the TTL; manual refresh always bypasses the read
    // but overwrites the entry with the fresh response. Never persists to disk.
    private val recentAnimeDetailsCache =
        TtlCache<Long, eu.kanade.tachiyomi.animesource.model.SAnime>(ttlMs = 90_000L)

    init {
        val restoredState = restoreStateFromCache(animeId)
        restoredState?.let {
            mutableState.value = it
        }

        screenModelScope.launchIO {
            getAnimeAndEpisodesAndSeasons.subscribe(animeId)
                .distinctUntilChanged()
                .flowWithLifecycle(lifecycle)
                .collectLatest { (anime, episodes, seasons) ->
                    val previousAnime = successState?.anime
                    val metadataChanged = previousAnime == null ||
                        previousAnime.initialized != anime.initialized ||
                        previousAnime.author != anime.author ||
                        previousAnime.genre != anime.genre
                    val resumeEpisodeId = animeHistoryRepository.getHistoryByAnimeId(animeId)
                        .filter { (it.seenAt?.time ?: 0L) > 0L }
                        .maxByOrNull { it.seenAt?.time ?: 0L }
                        ?.episodeId

                    updateSuccessState { current ->
                        val mappedEpisodes = mapEpisodesPreservingDownloadState(
                            currentItems = current.episodes,
                            newEpisodes = episodes,
                            anime = anime,
                            selectedIds = selectedEpisodeIds,
                            isEpisodeDownloaded = { episode ->
                                downloadManager.isEpisodeDownloaded(
                                    episode.name,
                                    episode.scanlator,
                                    anime.title,
                                    anime.source,
                                )
                            },
                            getActiveDownload = { id -> downloadManager.getQueuedDownloadOrNull(id) },
                        )
                        current.copy(
                            anime = anime,
                            episodes = mappedEpisodes,
                            seasons = seasons.toAnimeSeasonItems(),
                            resumeEpisodeId = resumeEpisodeId,
                            episodeSourcePreview = null, // real persisted data arrived, clear preview
                        )
                    }
                    if (metadataChanged) {
                        loadSuggestions(
                            buildSuggestionSeed(anime, successState?.animeMetadata),
                            anime = anime,
                            source = anime.toCatalogueSource(),
                        )
                    }
                }
        }

        screenModelScope.launchIO {
            downloadCache.changes
                .flowWithLifecycle(lifecycle)
                .conflate()
                .collectLatest {
                    val state = successState ?: return@collectLatest
                    val rawEpisodes = state.episodes.map { it.episode }
                    val hydrated = rawEpisodes.toEpisodeListItems(state.anime)
                    updateSuccessState { current ->
                        if (current.anime.id != state.anime.id) {
                            current
                        } else {
                            current.copy(episodes = mergeHydrationById(current.episodes, hydrated))
                        }
                    }
                }
        }

        observeDownloads()

        screenModelScope.launchIO {
            // PERF: first frame. All critical-path DB reads run in parallel so the initial
            // State.Success is published as early as possible; default flags and metadata
            // loading are deferred below.
            val animeDeferred = async { getAnimeAndEpisodesAndSeasons.awaitAnime(animeId) }
            val rawEpisodesDeferred = async { getAnimeAndEpisodesAndSeasons.awaitEpisodes(animeId) }
            val anime = animeDeferred.await()
            val source = sourceManager.getOrStub(anime.source)

            val rawEpisodes = if (anime.fetchType == FetchType.Seasons) {
                emptyList()
            } else {
                rawEpisodesDeferred.await()
            }
            // Cheap path: list visible immediately, expensive FS "is downloaded" checks deferred.
            // Real download states arrive via async hydrate below + observeDownloads().
            val episodes = if (anime.fetchType == FetchType.Seasons) {
                emptyList()
            } else {
                rawEpisodes.toEpisodeListItemsCheap(anime)
            }

            val seasons = if (anime.fetchType == FetchType.Episodes) {
                emptyList()
            } else {
                getAnimeAndEpisodesAndSeasons.awaitSeasons(animeId)
                    .toAnimeSeasonItems()
            }

            val needRefreshInfo = !anime.initialized || isFromSource
            val needRefreshEpisode = episodes.isEmpty() && anime.fetchType == FetchType.Episodes
            val needRefreshSeason = seasons.isEmpty() && anime.fetchType == FetchType.Seasons

            // Check if metadata loading will be needed
            val metadataSource = uiPreferences.metadataSource().get()
            val willLoadMetadata = metadataSource != MetadataSource.NONE
            val cachedMetadata = getAnimeMetadata.getCached(animeId)
            val hasCachedMetadata = cachedMetadata != null && !cachedMetadata.isStale()

            // Show what we have earlier
            mutableState.update {
                State.Success(
                    anime = anime,
                    source = source,
                    isFromSource = isFromSource,
                    episodes = episodes,
                    seasons = seasons,
                    downloadedOnly = basePreferences.downloadedOnly().get(),
                    isRefreshingData = needRefreshInfo || needRefreshEpisode || needRefreshSeason,
                    dialog = null,
                    // Start with isMetadataLoading = true if metadata will be loaded and is not cached
                    isMetadataLoading = willLoadMetadata && !hasCachedMetadata,
                    animeMetadata = cachedMetadata,
                    suggestions = if (sourcePreferences.entrySuggestionsEnabled().get()) {
                        AnimeSuggestionsSessionCache.get(animeId) ?: SuggestionState.Loading
                    } else {
                        SuggestionState.Disabled
                    },
                )
            }

            // PERF: apply default episode/season flags off the critical path; the UI already
            // rendered with the parallel snapshot above.
            screenModelScope.launchIO {
                if (shouldApplyDefaultEpisodeFlags(anime)) {
                    setAnimeDefaultEpisodeFlags.await(anime)
                }
                if (shouldApplyDefaultSeasonFlags(anime)) {
                    setAnimeDefaultSeasonFlags.await(anime)
                }
            }

            // Hydrate real download states asynchronously so the episode list appears immediately (cheap path).
            // Individual updates continue to come via observeDownloads().
            if (anime.fetchType != FetchType.Seasons) {
                screenModelScope.launchIO {
                    val hasDownloads = downloadManager.getDownloadCount(anime) > 0 ||
                        downloadManager.queueState.value.any { it.anime.id == anime.id }
                    if (hasDownloads) {
                        val hydrated = rawEpisodes.toEpisodeListItems(anime)
                        updateSuccessState { current ->
                            if (current.anime.id != anime.id) {
                                current
                            } else {
                                // Merge download-state fields by episode id instead of overwriting the list,
                                // so fresher DB rows and selection changes made during hydration survive.
                                current.copy(episodes = mergeHydrationById(current.episodes, hydrated))
                            }
                        }
                    }
                    maybeOfferDownloadsCleanup()
                }
            }

            screenModelScope.launchIO {
                basePreferences.downloadedOnly().changes()
                    .collectLatest { downloadedOnly ->
                        updateSuccessState { it.copy(downloadedOnly = downloadedOnly) }
                    }
            }

            // Defer below-the-fold suggestions until source refresh completes when opening an
            // uninitialized/from-source title so primary info & episodes don't fight for sockets
            // and suggestions get populated genres/metadata on the first attempt.
            val deferSuggestionsUntilSourceRefresh = needRefreshInfo || needRefreshEpisode || needRefreshSeason
            if (!deferSuggestionsUntilSourceRefresh && (!willLoadMetadata || hasCachedMetadata)) {
                loadSuggestions(
                    buildSuggestionSeed(anime, cachedMetadata),
                    anime = anime,
                    source = anime.toCatalogueSource(),
                )
            }
            // Start observe tracking since it only needs animeId
            observeTrackers()

            // Load cached/tracker metadata concurrently with the source refresh so the description
            // appears without waiting for the network fetch. Single-flight via launchMetadataLoad.
            launchMetadataLoad(animeId)

            // Fetch info-episodes when needed
            if (screenModelScope.isActive) {
                val fetchFromSourceTasks = listOf(
                    async { if (needRefreshInfo) fetchAnimeFromSource() },
                    async { if (needRefreshEpisode || needRefreshSeason) fetchEpisodesAndSeasonsFromSource() },
                )
                fetchFromSourceTasks.awaitAll()
            }

            if (deferSuggestionsUntilSourceRefresh && (!willLoadMetadata || hasCachedMetadata)) {
                val refreshedAnime = successState?.anime ?: anime
                val latestMetadata = successState?.animeMetadata ?: cachedMetadata
                loadSuggestions(
                    buildSuggestionSeed(refreshedAnime, latestMetadata),
                    anime = refreshedAnime,
                    source = refreshedAnime.toCatalogueSource(),
                )
            }

            if (successState?.sourceRating == null) {
                restoreAnimeSourceRating()
            }

            metadataLoadJob?.join()

            // Initial loading finished
            updateSuccessState { it.copy(isRefreshingData = false) }
        }
    }

    fun fetchAllFromSource(manualFetch: Boolean = true) {
        screenModelScope.launch {
            updateSuccessState { it.copy(isRefreshingData = true) }
            val fetchFromSourceTasks = listOf(
                async { fetchAnimeFromSource(manualFetch) },
                async { fetchEpisodesAndSeasonsFromSource(manualFetch) },
            )
            fetchFromSourceTasks.awaitAll()
            updateSuccessState { it.copy(isRefreshingData = false) }
            successState?.let { updateAiringTime(it.anime, it.trackItems, manualFetch) }

            // Reload metadata after refreshing from source
            successState?.anime?.id?.let { launchMetadataLoad(it).join() }
        }
    }

    suspend fun fetchMetadataFromTracker(
        trackerId: Long? = null,
    ): TrackerMetadataFetchOutcome {
        val anime = successState?.anime
        val fallbackTitle = anime?.title?.takeIf { it.isNotBlank() }
            ?: anime?.displayTitle
            ?: ""
        return fetchEntryMetadataFromTracker.fetchAnime(
            animeId = animeId,
            trackerId = trackerId,
            fallbackTitle = fallbackTitle,
        )
    }

    fun updateAnimeMetadata(
        customTitle: String?,
        customAuthor: String?,
        customArtist: String?,
        customDescription: String?,
        customGenre: List<String>?,
        customStatus: Long?,
    ) {
        screenModelScope.launchIO {
            if (updateAnime.awaitUpdateMetadata(
                    animeId = animeId,
                    customTitle = customTitle,
                    customAuthor = customAuthor,
                    customArtist = customArtist,
                    customDescription = customDescription,
                    customGenre = customGenre,
                    customStatus = customStatus,
                )
            ) {
                val newAnime = animeRepository.getAnimeById(animeId)
                updateSuccessState { it.copy(anime = newAnime) }
                screenModelScope.launch {
                    snackbarHostState.showSnackbar(
                        message = context.stringResource(MR.strings.metadata_saved_successfully),
                    )
                }
            }
        }
    }

    fun resetAnimeMetadata() {
        screenModelScope.launchIO {
            if (updateAnime.awaitUpdateMetadata(
                    animeId = animeId,
                    customTitle = null,
                    customAuthor = null,
                    customArtist = null,
                    customDescription = null,
                    customGenre = null,
                    customStatus = null,
                )
            ) {
                val newAnime = animeRepository.getAnimeById(animeId)
                updateSuccessState { it.copy(anime = newAnime) }
                screenModelScope.launch {
                    snackbarHostState.showSnackbar(
                        message = context.stringResource(MR.strings.metadata_saved_successfully),
                    )
                }
            }
        }
    }

    // Anime info - start

    /**
     * Fetch anime information from source.
     */
    private suspend fun fetchAnimeFromSource(manualFetch: Boolean = false) {
        val state = successState ?: return
        try {
            withIOContext {
                startTorrentServerIfNeeded(state.source)
                val cacheKey = state.anime.id
                val cached = if (!manualFetch) recentAnimeDetailsCache[cacheKey] else null
                val networkAnime = if (cached != null) {
                    cached
                } else {
                    val fresh = state.source.getAnimeDetails(state.anime.toSAnime())
                    // Only cache responses that actually carried details; failed/empty parses
                    // must not poison the cache.
                    if (fresh.initialized) {
                        recentAnimeDetailsCache.put(cacheKey, fresh)
                    }
                    fresh
                }
                updateAnime.awaitUpdateFromSource(state.anime, networkAnime, manualFetch)
                refreshAnimeSourceRating(
                    state = state,
                    forceRefresh = manualFetch,
                )
            }
        } catch (e: Throwable) {
            if (e is kotlin.coroutines.cancellation.CancellationException) throw e
            // Ignore early hints "errors" that aren't handled by OkHttp
            if (e is HttpException && e.code == 103) return

            logcat(LogPriority.ERROR, e)
            screenModelScope.launch {
                snackbarHostState.showSnackbar(message = e.formattedMessage(context))
            }
        }
    }

    private fun restoreAnimeSourceRating() {
        val state = successState ?: return
        refreshAnimeSourceRating(state, forceRefresh = false)
    }

    private fun refreshAnimeSourceRating(
        state: State.Success,
        forceRefresh: Boolean,
    ) {
        screenModelScope.launchIO {
            val sourceRating = animeRatingFetcher.await(
                source = state.source,
                anime = state.anime,
                forceRefresh = forceRefresh,
            )

            if (sourceRating != null || state.sourceRating != null) {
                updateSuccessState { current ->
                    if (current.anime.id !=
                        state.anime.id
                    ) {
                        current
                    } else {
                        current.copy(sourceRating = sourceRating ?: current.sourceRating)
                    }
                }
            }
        }
    }

    fun toggleFavorite() {
        toggleFavorite(
            onRemoved = {
                screenModelScope.launch {
                    if (!hasDownloads()) return@launch
                    val result = snackbarHostState.showSnackbar(
                        message = context.stringResource(AYMR.strings.delete_downloads_for_anime),
                        actionLabel = context.stringResource(MR.strings.action_delete),
                        withDismissAction = true,
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        deleteDownloads()
                    }
                }
            },
        )
    }

    /**
     * Update favorite status of anime, (removes / adds) anime (to / from) library.
     */
    fun toggleFavorite(
        onRemoved: () -> Unit,
        checkDuplicate: Boolean = true,
    ) {
        val state = successState ?: return
        screenModelScope.launchIO {
            val anime = state.anime

            if (isFavorited) {
                // Remove from library
                if (updateAnime.awaitUpdateFavorite(anime.id, false)) {
                    // Remove covers and update last modified in db
                    if (anime.removeCovers() != anime) {
                        updateAnime.awaitUpdateCoverLastModified(anime.id)
                    }
                    withUIContext { onRemoved() }
                }
            } else {
                // Add to library
                // First, check if duplicate exists if callback is provided
                if (checkDuplicate) {
                    val duplicate = getDuplicateLibraryAnime.await(anime).getOrNull(0)
                    if (duplicate != null) {
                        updateSuccessState {
                            it.copy(
                                dialog = Dialog.DuplicateAnime(anime, duplicate),
                            )
                        }
                        return@launchIO
                    }
                }

                // Now check if user previously set categories, when available
                val categories = getCategories()
                val defaultCategoryId = libraryPreferences.defaultAnimeCategory().get().toLong()
                val defaultCategory = categories.find { it.id == defaultCategoryId }
                when {
                    // Default category set
                    defaultCategory != null -> {
                        val result = updateAnime.awaitUpdateFavorite(anime.id, true)
                        if (!result) return@launchIO
                        moveAnimeToCategory(defaultCategory)
                    }

                    // Automatic 'Default' or no categories
                    defaultCategoryId == 0L || categories.isEmpty() -> {
                        val result = updateAnime.awaitUpdateFavorite(anime.id, true)
                        if (!result) return@launchIO
                        moveAnimeToCategory(null)
                    }

                    // Choose a category
                    else -> {
                        isFromChangeCategory = true
                        showChangeCategoryDialog()
                    }
                }

                // Finally match with enhanced tracking when available
                addTracks.bindEnhancedTrackers(anime, state.source)
                if (autoOpenTrack) {
                    showTrackDialog()
                }
            }
        }
    }

    fun showChangeCategoryDialog() {
        val anime = successState?.anime ?: return
        screenModelScope.launch {
            val categories = getCategories()
            val selection = getAnimeCategoryIds(anime)
            updateSuccessState { successState ->
                successState.copy(
                    dialog = Dialog.ChangeCategory(
                        anime = anime,
                        initialSelection = categories.mapAsCheckboxState { it.id in selection }.toImmutableList(),
                    ),
                )
            }
        }
    }

    fun showSetAnimeFetchIntervalDialog() {
        val anime = successState?.anime ?: return
        updateSuccessState {
            it.copy(dialog = Dialog.SetAnimeFetchInterval(anime))
        }
    }

    fun setFetchInterval(anime: Anime, interval: Int) {
        screenModelScope.launchIO {
            if (
                updateAnime.awaitUpdateFetchInterval(
                    // Custom intervals are negative
                    anime.copy(fetchInterval = -interval),
                )
            ) {
                val updatedAnime = animeRepository.getAnimeById(anime.id)
                updateSuccessState { it.copy(anime = updatedAnime) }
            }
        }
    }

    /**
     * Returns true if the anime has any downloads.
     */
    private fun hasDownloads(): Boolean {
        val anime = successState?.anime ?: return false
        return downloadManager.getDownloadCount(anime) > 0
    }

    /**
     * Deletes all the downloads for the anime.
     */
    private fun deleteDownloads() {
        val state = successState ?: return
        downloadManager.deleteAnime(state.anime, state.source)
    }

    /**
     * Get user categories.
     *
     * @return List of categories, not including the default category
     */
    suspend fun getCategories(): List<Category> {
        return getCategories.await().filterNot { it.isSystemCategory }
    }

    /**
     * Gets the category id's the anime is in, if the anime is not in a category, returns the default id.
     *
     * @param anime the anime to get categories from.
     * @return Array of category ids the anime is in, if none returns default id
     */
    private suspend fun getAnimeCategoryIds(anime: Anime): List<Long> {
        return getCategories.await(anime.id)
            .map { it.id }
    }

    fun moveAnimeToCategoriesAndAddToLibrary(anime: Anime, categories: List<Long>) {
        moveAnimeToCategory(categories)
        if (anime.favorite) return

        screenModelScope.launchIO {
            updateAnime.awaitUpdateFavorite(anime.id, true)
        }
    }

    /**
     * Move the given anime to categories.
     *
     * @param categories the selected categories.
     */
    private fun moveAnimeToCategories(categories: List<Category>) {
        val categoryIds = categories.map { it.id }
        moveAnimeToCategory(categoryIds)
    }

    private fun moveAnimeToCategory(categoryIds: List<Long>) {
        screenModelScope.launchIO {
            setAnimeCategories.await(animeId, categoryIds)
        }
    }

    /**
     * Move the given anime to the category.
     *
     * @param category the selected category, or null for default category.
     */
    private fun moveAnimeToCategory(category: Category?) {
        moveAnimeToCategories(listOfNotNull(category))
    }

    // Anime info - end

    // Episodes list - start

    private fun observeDownloads() {
        screenModelScope.launchIO {
            downloadManager.statusFlow()
                .filter { it.anime.id == successState?.anime?.id }
                .catch { error -> logcat(LogPriority.ERROR, error) }
                .flowWithLifecycle(lifecycle)
                .collect {
                    withUIContext {
                        updateDownloadState(it)
                    }
                }
        }

        screenModelScope.launchIO {
            downloadManager.progressFlow()
                .filter { it.anime.id == successState?.anime?.id }
                .catch { error -> logcat(LogPriority.ERROR, error) }
                .flowWithLifecycle(lifecycle)
                .collect {
                    withUIContext {
                        updateDownloadState(it)
                    }
                }
        }
    }

    private fun updateDownloadState(download: AnimeDownload) {
        updateSuccessState { successState ->
            val modifiedIndex = successState.episodes.indexOfFirst { it.id == download.episode.id }
            if (modifiedIndex < 0) return@updateSuccessState successState

            val newEpisodes = successState.episodes.toMutableList().apply {
                val item = removeAt(modifiedIndex)
                    .copy(downloadState = download.status, downloadProgress = download.progress)
                add(modifiedIndex, item)
            }
            successState.copy(episodes = newEpisodes)
        }
    }

    private fun updateNewEpisodeIds(
        addedIds: Iterable<Long> = emptyList(),
        clearedIds: Iterable<Long> = emptyList(),
    ) {
        updateSuccessState { successState ->
            successState.copy(
                newEpisodeIds = mergeNewItemIds(
                    existingNewItemIds = successState.newEpisodeIds,
                    addedItemIds = addedIds,
                    clearedItemIds = clearedIds,
                ),
            )
        }
    }

    private fun List<Episode>.toEpisodeListItems(anime: Anime): List<EpisodeList.Item> {
        val isLocal = anime.isLocal()
        return map { episode ->
            val activeDownload = if (isLocal) {
                null
            } else {
                downloadManager.getQueuedDownloadOrNull(episode.id)
            }
            val downloaded = if (isLocal) {
                true
            } else {
                downloadManager.isEpisodeDownloaded(
                    episode.name,
                    episode.scanlator,
                    anime.title,
                    anime.source,
                )
            }
            val downloadState = when {
                activeDownload != null -> activeDownload.status
                downloaded -> AnimeDownload.State.DOWNLOADED
                else -> AnimeDownload.State.NOT_DOWNLOADED
            }

            EpisodeList.Item(
                episode = episode,
                downloadState = downloadState,
                downloadProgress = activeDownload?.progress ?: 0,
                selected = episode.id in selectedEpisodeIds,
            )
        }
    }

    /** Cheap version for initial state: defers expensive FS isDownloaded checks so the list appears immediately. */
    private fun List<Episode>.toEpisodeListItemsCheap(anime: Anime): List<EpisodeList.Item> {
        val isLocal = anime.isLocal()
        return map { episode ->
            val activeDownload = if (isLocal) null else downloadManager.getQueuedDownloadOrNull(episode.id)
            val downloadState = when {
                activeDownload != null -> activeDownload.status
                isLocal -> AnimeDownload.State.DOWNLOADED
                else -> AnimeDownload.State.NOT_DOWNLOADED
            }
            EpisodeList.Item(
                episode = episode,
                downloadState = downloadState,
                downloadProgress = activeDownload?.progress ?: 0,
                selected = episode.id in selectedEpisodeIds,
            )
        }
    }

    private fun List<SeasonAnime>.toAnimeSeasonItems(): List<AnimeSeasonItem> {
        return map { seasonAnime ->
            AnimeSeasonItem(
                seasonAnime = seasonAnime,
                downloadCount = downloadManager.getDownloadCount(seasonAnime.anime).toLong(),
                unseenCount = seasonAnime.unseenCount,
                isLocal = seasonAnime.anime.isLocal(),
                sourceLanguage = sourceManager.getOrStub(seasonAnime.anime.source).lang,
                showContinueOverlay = false,
            )
        }
    }

    private suspend fun fetchEpisodesFromSource(manualFetch: Boolean = false) {
        val state = successState ?: return
        try {
            withIOContext {
                updateEpisodesFromSource(state.anime, state.source, manualFetch)
            }
        } catch (e: Throwable) {
            if (e is kotlin.coroutines.cancellation.CancellationException) throw e
            val message = if (e is NoEpisodesException) {
                context.stringResource(AYMR.strings.no_episodes_error)
            } else {
                logcat(LogPriority.ERROR, e)
                e.formattedMessage(context)
            }

            screenModelScope.launch {
                snackbarHostState.showSnackbar(message = message)
            }
            // Do not clear isRefreshingData here: a sibling parallel fetch task may still be
            // running; only the orchestrators (init/fetchAllFromSource) manage the flag.
            val newAnime = animeRepository.getAnimeById(animeId)
            updateSuccessState { it.copy(anime = newAnime) }
        }
    }

    private suspend fun updateEpisodesFromSource(
        anime: Anime,
        source: AnimeSource,
        manualFetch: Boolean = false,
    ) {
        startTorrentServerIfNeeded(source)
        val episodes = source.getEpisodeList(anime.toSAnime())

        // Display-only preview: the list becomes visible right after parse (before full sync cost).
        // Real episodes (with persisted ids) come via the DB flow later.
        // Only for this screen's anime and only while the DB episode list is still empty
        // (mirrors MangaScreenModel DECISION-10 so manual refreshes do not overwrite seen/download states).
        if (anime.id == animeId && successState?.episodes.isNullOrEmpty()) {
            val previewItems = episodes.mapIndexed { idx, sEp ->
                val dummy = Episode(
                    id = -(1000000000L + idx),
                    animeId = anime.id,
                    seen = false,
                    bookmark = false,
                    fillermark = sEp.fillermark,
                    lastSecondSeen = 0L,
                    totalSeconds = 0L,
                    dateFetch = 0L,
                    sourceOrder = idx.toLong(),
                    url = sEp.url,
                    name = sEp.name,
                    dateUpload = sEp.date_upload,
                    episodeNumber = sEp.episode_number.toDouble(),
                    scanlator = sEp.scanlator,
                    summary = sEp.summary,
                    previewUrl = sEp.preview_url,
                    lastModifiedAt = 0L,
                    version = 0L,
                )
                EpisodeList.Item(
                    episode = dummy,
                    downloadState = AnimeDownload.State.NOT_DOWNLOADED,
                    downloadProgress = 0,
                    selected = false,
                )
            }
            updateSuccessState { current ->
                if (current.anime.id == animeId && current.episodes.isEmpty()) {
                    current.copy(episodeSourcePreview = previewItems)
                } else {
                    current
                }
            }
        }

        val newEpisodes = syncEpisodesWithSource.await(
            episodes,
            anime,
            source,
            manualFetch,
        )

        // Clear preview once real synced data is persisted (the DB flow also clears it).
        if (anime.id == animeId) {
            updateSuccessState { current ->
                if (current.anime.id == animeId) {
                    current.copy(episodeSourcePreview = null)
                } else {
                    current
                }
            }
        }

        // Дозаполняем previewUrl из внешних метаданных (TMDB/Kitsu/AniList/Jikan/Simkl/Shikimori)
        screenModelScope.launchIO {
            try {
                fetchEpisodePreviews.await(anime, getEpisodesByAnimeId.await(anime.id))
            } catch (e: Exception) {
                if (e is kotlin.coroutines.cancellation.CancellationException) throw e
                logcat(LogPriority.WARN, e) { "Episode preview enrichment failed" }
            }
        }

        if (manualFetch) {
            downloadNewEpisodes(newEpisodes)
        }

        updateNewEpisodeIds(
            addedIds = newEpisodes.asSequence()
                .filterNot { it.seen }
                .map { it.id }
                .toList(),
        )
    }

    private suspend fun fetchSeasonsFromSource(manualFetch: Boolean = false) {
        val state = successState ?: return
        try {
            withIOContext {
                startTorrentServerIfNeeded(state.source)
                val seasons = state.source.getSeasonList(state.anime.toSAnime())

                val newSeasons = syncSeasonsWithSource.await(
                    seasons,
                    state.anime,
                    state.source,
                )

                if (libraryPreferences.updateSeasonOnRefresh().get()) {
                    fetchEpisodesFromSeasons(newSeasons, manualFetch)
                }
            }
        } catch (e: Throwable) {
            if (e is kotlin.coroutines.cancellation.CancellationException) throw e
            val message = if (e is NoSeasonsException) {
                context.stringResource(AYMR.strings.no_seasons_error)
            } else {
                logcat(LogPriority.ERROR, e)
                e.formattedMessage(context)
            }

            screenModelScope.launch {
                snackbarHostState.showSnackbar(message = message)
            }
            // Do not clear isRefreshingData here: a sibling parallel fetch task may still be
            // running; only the orchestrators (init/fetchAllFromSource) manage the flag.
            val newAnime = animeRepository.getAnimeById(animeId)
            updateSuccessState { it.copy(anime = newAnime) }
        }
    }

    /**
     * Requests an updated list of episodes and seasons from the source.
     */
    private suspend fun fetchEpisodesAndSeasonsFromSource(manualFetch: Boolean = false) {
        val state = successState ?: return

        when (state.anime.fetchType) {
            FetchType.Seasons -> fetchSeasonsFromSource(manualFetch)
            FetchType.Episodes -> fetchEpisodesFromSource(manualFetch)
        }
    }

    /**
     * Fetch episodes from all seasons of an anime.
     */
    private suspend fun CoroutineScope.fetchEpisodesFromSeasons(seasons: List<Anime>, manualFetch: Boolean) {
        val state = successState ?: return

        val fetch: suspend (Anime) -> Unit = { s ->
            // Only fetch seasons with `Episodes` fetch type and only for non completed, unless they
            // haven't been fetched at all.
            if (s.fetchType === FetchType.Episodes && (s.lastUpdate == 0L || s.status.toInt() != SAnime.COMPLETED)) {
                try {
                    updateEpisodesFromSource(s, state.source, manualFetch)
                } catch (e: Throwable) {
                    if (e is kotlin.coroutines.cancellation.CancellationException) throw e
                    logcat(LogPriority.ERROR, e)
                }
            }
        }

        if (state.source is UnmeteredSource) {
            seasons.map { s ->
                async(Dispatchers.IO) {
                    fetch(s)
                }
            }.awaitAll()
        } else {
            seasons.forEach { s ->
                ensureActive()
                fetch(s)
            }
        }
    }

    /**
     * @throws IllegalStateException if the swipe action is [LibraryPreferences.EpisodeSwipeAction.Disabled]
     */
    fun episodeSwipe(episodeItem: EpisodeList.Item, swipeAction: LibraryPreferences.EpisodeSwipeAction) {
        screenModelScope.launch {
            executeEpisodeSwipeAction(episodeItem, swipeAction)
        }
    }

    /**
     * @throws IllegalStateException if the swipe action is [LibraryPreferences.EpisodeSwipeAction.Disabled]
     */
    private fun executeEpisodeSwipeAction(
        episodeItem: EpisodeList.Item,
        swipeAction: LibraryPreferences.EpisodeSwipeAction,
    ) {
        val episode = episodeItem.episode
        when (swipeAction) {
            LibraryPreferences.EpisodeSwipeAction.ToggleSeen -> {
                markEpisodesSeen(listOf(episode), !episode.seen)
            }
            LibraryPreferences.EpisodeSwipeAction.ToggleBookmark -> {
                bookmarkEpisodes(listOf(episode), !episode.bookmark)
            }
            LibraryPreferences.EpisodeSwipeAction.ToggleFillermark -> {
                fillermarkEpisodes(listOf(episode), !episode.fillermark)
            }
            LibraryPreferences.EpisodeSwipeAction.Download -> {
                val downloadAction: EpisodeDownloadAction = when (episodeItem.downloadState) {
                    AnimeDownload.State.ERROR,
                    AnimeDownload.State.NOT_DOWNLOADED,
                    -> EpisodeDownloadAction.START_NOW
                    AnimeDownload.State.QUEUE,
                    AnimeDownload.State.DOWNLOADING,
                    -> EpisodeDownloadAction.CANCEL
                    AnimeDownload.State.DOWNLOADED -> EpisodeDownloadAction.DELETE
                }
                runEpisodeDownloadActions(
                    items = listOf(episodeItem),
                    action = downloadAction,
                )
            }
            LibraryPreferences.EpisodeSwipeAction.Disabled -> throw IllegalStateException()
        }
    }

    suspend fun getNextUnseenEpisode(anime: Anime): Episode? {
        val episodes = getEpisodesByAnimeId.await(anime.id)
        val filteredEpisodes = if (basePreferences.downloadedOnly().get()) {
            episodes.filter { ep ->
                downloadManager.isEpisodeDownloaded(
                    episodeName = ep.name,
                    episodeScanlator = ep.scanlator,
                    animeTitle = anime.title,
                    sourceId = anime.source,
                )
            }
        } else {
            episodes
        }
        val historyEpisodeId = animeHistoryRepository.getHistoryByAnimeId(anime.id)
            .filter { (it.seenAt?.time ?: 0L) > 0L }
            .maxByOrNull { it.seenAt?.time ?: 0L }
            ?.episodeId
        return resolveAnimeResumeEpisode(filteredEpisodes, historyEpisodeId)
    }

    suspend fun getContinueEpisode(): Episode? = withIOContext {
        val successState = successState ?: return@withIOContext null
        val episodes = if (successState.downloadedOnly) {
            successState.episodes.filter { it.isDownloaded }.map { it.episode }
        } else {
            successState.episodes.map { it.episode }
        }
        val historyEpisodeId = animeHistoryRepository.getHistoryByAnimeId(animeId)
            .filter { (it.seenAt?.time ?: 0L) > 0L }
            .maxByOrNull { it.seenAt?.time ?: 0L }
            ?.episodeId
        resolveAnimeResumeEpisode(episodes, historyEpisodeId)
    }

    /**
     * Resolves a preview (dummy-id) episode tapped before the source sync persisted the real
     * rows. Waits event-driven on the state flow (no busy-polling) with a short timeout, then
     * falls back to the preview item so the tap never dead-ends.
     */
    suspend fun resolveEpisodeForOpen(previewOrReal: Episode): Episode {
        if (previewOrReal.id > 0) return previewOrReal
        val resolved = withTimeoutOrNull(3_000L) {
            state.first { current ->
                val success = current as? State.Success
                val real = success?.episodes?.firstOrNull { it.episode.url == previewOrReal.url }
                real != null && real.episode.id > 0
            }
        }
        val success = resolved as? State.Success
        return success?.episodes?.firstOrNull { it.episode.url == previewOrReal.url }?.episode
            ?: previewOrReal
    }

    /**
     * Returns the next unseen episode or null if everything is seen.
     */
    fun getNextUnseenEpisode(): Episode? {
        val successState = successState ?: return null
        return successState.episodes.getNextUnseen(
            anime = successState.anime,
            downloadedOnly = successState.downloadedOnly,
        )
    }

    fun saveScrollPosition(index: Int, offset: Int) {
        updateSuccessState { it.copy(scrollIndex = index, scrollOffset = offset) }
    }

    private fun getUnseenEpisodes(): List<Episode> {
        return successState?.processedEpisodes
            ?.filter { (episode, dlStatus) -> !episode.seen && dlStatus == AnimeDownload.State.NOT_DOWNLOADED }
            ?.map { it.episode }
            ?.toList()
            ?: emptyList()
    }

    private fun getUnseenEpisodesSorted(): List<Episode> {
        val anime = successState?.anime ?: return emptyList()
        val episodes = getUnseenEpisodes().sortedWith(getEpisodeSort(anime))
        return if (anime.sortDescending()) episodes.reversed() else episodes
    }

    private fun startDownload(
        episodes: List<Episode>,
        startNow: Boolean,
        video: Video? = null,
    ) {
        val successState = successState ?: return

        screenModelScope.launchNonCancellable {
            if (startNow) {
                val episodeId = episodes.singleOrNull()?.id ?: return@launchNonCancellable
                downloadManager.startDownloadNow(episodeId)
            } else {
                downloadEpisodes(episodes, false, video)
            }
            if (!isFavorited && !successState.hasPromptedToAddBefore) {
                updateSuccessState { state ->
                    state.copy(hasPromptedToAddBefore = true)
                }
                val result = snackbarHostState.showSnackbar(
                    message = context.stringResource(AYMR.strings.snack_add_to_anime_library),
                    actionLabel = context.stringResource(MR.strings.action_add),
                    withDismissAction = true,
                )
                if (result == SnackbarResult.ActionPerformed && !isFavorited) {
                    toggleFavorite()
                }
            }
        }
    }

    fun runEpisodeDownloadActions(
        items: List<EpisodeList.Item>,
        action: EpisodeDownloadAction,
    ) {
        when (action) {
            EpisodeDownloadAction.START -> {
                startDownload(items.map { it.episode }, false)
                if (items.any { it.downloadState == AnimeDownload.State.ERROR }) {
                    downloadManager.startDownloads()
                }
            }
            EpisodeDownloadAction.START_NOW -> {
                val episode = items.singleOrNull()?.episode ?: return
                startDownload(listOf(episode), true)
            }
            EpisodeDownloadAction.CANCEL -> {
                val episodeId = items.singleOrNull()?.id ?: return
                cancelDownload(episodeId)
            }
            EpisodeDownloadAction.DELETE -> {
                deleteEpisodes(items.map { it.episode })
            }
            EpisodeDownloadAction.SHOW_QUALITIES -> {
                val episode = items.singleOrNull()?.episode ?: return
                showQualitiesDialog(episode)
            }
        }
    }

    fun runDownloadAction(action: DownloadAction) {
        val episodesToDownload = when (action) {
            DownloadAction.NEXT_1_ITEM -> getUnseenEpisodesSorted().take(1)
            DownloadAction.NEXT_5_ITEMS -> getUnseenEpisodesSorted().take(5)
            DownloadAction.NEXT_10_ITEMS -> getUnseenEpisodesSorted().take(10)
            DownloadAction.NEXT_25_ITEMS -> getUnseenEpisodesSorted().take(25)

            DownloadAction.UNVIEWED_ITEMS -> getUnseenEpisodes()
        }
        if (episodesToDownload.isNotEmpty()) {
            startDownload(episodesToDownload, false)
        }
    }

    private fun cancelDownload(episodeId: Long) {
        val activeDownload = downloadManager.getQueuedDownloadOrNull(episodeId) ?: return
        downloadManager.cancelQueuedDownloads(listOf(activeDownload))
        updateDownloadState(activeDownload.apply { status = AnimeDownload.State.NOT_DOWNLOADED })
    }

    fun markPreviousEpisodeSeen(pointer: Episode) {
        val anime = successState?.anime ?: return
        val episodes = processedEpisodes.orEmpty().map { it.episode }.toList()
        val prevEpisodes = if (anime.sortDescending()) episodes.asReversed() else episodes
        val pointerPos = prevEpisodes.indexOf(pointer)
        if (pointerPos != -1) markEpisodesSeen(prevEpisodes.take(pointerPos), true)
    }

    /**
     * Mark the selected episode list as seen/unseen.
     * @param episodes the list of selected episodes.
     * @param seen whether to mark episodes as seen or unseen.
     */
    fun markEpisodesSeen(episodes: List<Episode>, seen: Boolean) {
        toggleAllSelection(false)
        if (episodes.isEmpty()) return
        screenModelScope.launchIO {
            setSeenStatus.await(
                seen = seen,
                episodes = episodes.toTypedArray(),
            )

            if (seen) {
                updateNewEpisodeIds(clearedIds = episodes.map { it.id })
                maybeOfferDownloadsCleanup()
            }

            if (!seen || successState?.hasLoggedInTrackers == false || autoTrackState == AutoTrackState.NEVER) {
                return@launchIO
            }

            refreshTrackers()

            val tracks = getTracks.await(animeId)
            val maxEpisodeNumber = episodes.maxOf { it.episodeNumber }
            val shouldPromptTrackingUpdate = tracks.any { track -> maxEpisodeNumber > track.lastEpisodeSeen }

            if (!shouldPromptTrackingUpdate) return@launchIO

            if (autoTrackState == AutoTrackState.ALWAYS) {
                trackEpisode.await(context, animeId, maxEpisodeNumber)
                withUIContext {
                    context.toast(
                        context.stringResource(AYMR.strings.trackers_updated_summary_anime, maxEpisodeNumber.toInt()),
                    )
                }
                return@launchIO
            }

            val result = snackbarHostState.showSnackbar(
                message = context.stringResource(AYMR.strings.confirm_tracker_update_anime, maxEpisodeNumber.toInt()),
                actionLabel = context.stringResource(MR.strings.action_ok),
                duration = SnackbarDuration.Short,
                withDismissAction = true,
            )

            if (result == SnackbarResult.ActionPerformed) {
                trackEpisode.await(context, animeId, maxEpisodeNumber)
            }
        }
    }

    private suspend fun refreshTrackers(
        refreshTracks: RefreshAnimeTracks = Injekt.get(),
    ) {
        refreshTracks.await(animeId)
            .filter { it.first != null }
            .forEach { (track, e) ->
                logcat(LogPriority.ERROR, e) {
                    "Failed to refresh track data animeId=$animeId for service ${track!!.id}"
                }
                withUIContext {
                    context.toast(
                        context.stringResource(
                            MR.strings.track_error,
                            track!!.name,
                            e.message ?: "",
                        ),
                    )
                }
            }
    }

    /**
     * Downloads the given list of episodes with the manager.
     * @param episodes the list of episodes to download.
     */
    private fun downloadEpisodes(
        episodes: List<Episode>,
        alt: Boolean = false,
        video: Video? = null,
    ) {
        val anime = successState?.anime ?: return
        downloadManager.downloadEpisodes(anime, episodes, true, alt, video)
        toggleAllSelection(false)
    }

    /**
     * Bookmarks the given list of episodes.
     * @param episodes the list of episodes to bookmark.
     */
    fun bookmarkEpisodes(episodes: List<Episode>, bookmarked: Boolean) {
        screenModelScope.launchIO {
            episodes
                .filterNot { it.bookmark == bookmarked }
                .map { EpisodeUpdate(id = it.id, bookmark = bookmarked) }
                .let { updateEpisode.awaitAll(it) }
        }
        toggleAllSelection(false)
    }

    /**
     * Fillermarks the given list of episodes.
     * @param episodes the list of episodes to fillermark.
     */
    fun fillermarkEpisodes(episodes: List<Episode>, fillermarked: Boolean) {
        screenModelScope.launchIO {
            episodes
                .filterNot { it.fillermark == fillermarked }
                .map { EpisodeUpdate(id = it.id, fillermark = fillermarked) }
                .let { updateEpisode.awaitAll(it) }
        }
        toggleAllSelection(false)
    }

    /**
     * Deletes the given list of episode.
     *
     * @param episodes the list of episodes to delete.
     */
    fun deleteEpisodes(episodes: List<Episode>) {
        screenModelScope.launchNonCancellable {
            try {
                successState?.let { state ->
                    updateSuccessState {
                        it.copy(deletionProgress = State.Success.EpisodeDeletionProgress(0, episodes.size))
                    }
                    val deleted = downloadManager.deleteEpisodes(episodes, state.anime, state.source) { done, total ->
                        updateSuccessState {
                            it.copy(deletionProgress = State.Success.EpisodeDeletionProgress(done, total))
                        }
                    }
                    runCatching {
                        snackbarHostState.showSnackbar(
                            message = context.stringResource(AYMR.strings.anime_delete_downloaded_done, deleted),
                        )
                    }
                }
            } catch (e: Throwable) {
                if (e is kotlin.coroutines.cancellation.CancellationException) throw e
                logcat(LogPriority.ERROR, e)
            } finally {
                updateSuccessState { it.copy(deletionProgress = null) }
            }
        }
    }

    fun deleteAllDownloadedEpisodes() {
        val episodes = successState?.episodes
            ?.filter { it.isDownloaded }
            ?.map { it.episode }
            ?: return
        if (episodes.isNotEmpty()) showDeleteEpisodeDialog(episodes)
    }

    fun deleteWatchedDownloadedEpisodes() {
        val episodes = successState?.episodes
            ?.filter { it.isDownloaded && it.episode.seen }
            ?.map { it.episode }
            ?: return
        if (episodes.isNotEmpty()) showDeleteEpisodeDialog(episodes)
    }

    fun hideDeletionProgress() {
        updateSuccessState { it.copy(deletionProgress = null) }
    }

    private var downloadsCleanupOfferShown = false

    /**
     * One-shot, non-intrusive offer per screen instance: when the anime just became fully watched
     * (or already is, on open) and still has downloads, suggest cleaning them up via the existing
     * confirm dialog. Skipped when removeAfterMarkedAsRead is on — the auto-cleanup handles that.
     */
    private suspend fun maybeOfferDownloadsCleanup() {
        if (downloadsCleanupOfferShown) return
        if (downloadPreferences.removeAfterMarkedAsRead().get()) return
        val state = successState ?: return
        val downloadedEpisodes = state.episodes.filter { it.isDownloaded }
        if (downloadedEpisodes.isEmpty()) return
        if (!state.episodes.all { it.episode.seen }) return
        downloadsCleanupOfferShown = true
        val result = runCatching {
            snackbarHostState.showSnackbar(
                message = context.stringResource(AYMR.strings.anime_delete_downloaded_offer, downloadedEpisodes.size),
                actionLabel = context.stringResource(MR.strings.action_delete),
                duration = SnackbarDuration.Long,
                withDismissAction = true,
            )
        }.getOrNull() ?: return
        if (result == SnackbarResult.ActionPerformed) {
            showDeleteEpisodeDialog(downloadedEpisodes.map { it.episode })
        }
    }

    private fun downloadNewEpisodes(episodes: List<Episode>) {
        screenModelScope.launchNonCancellable {
            val anime = successState?.anime ?: return@launchNonCancellable
            val episodesToDownload = filterEpisodesForDownload.await(anime, episodes)

            if (episodesToDownload.isNotEmpty()) {
                downloadEpisodes(episodesToDownload)
            }
        }
    }

    /**
     * Sets the seen filter and requests an UI update.
     * @param state whether to display only unseen episodes or all episodes.
     */
    fun setUnseenFilter(state: TriState) {
        val anime = successState?.anime ?: return

        val flag = when (state) {
            TriState.DISABLED -> Anime.SHOW_ALL
            TriState.ENABLED_IS -> Anime.EPISODE_SHOW_UNSEEN
            TriState.ENABLED_NOT -> Anime.EPISODE_SHOW_SEEN
        }
        screenModelScope.launchNonCancellable {
            setAnimeEpisodeFlags.awaitSetUnseenFilter(anime, flag)
        }
    }

    /**
     * Sets the download filter and requests an UI update.
     * @param state whether to display only downloaded episodes or all episodes.
     */
    fun setDownloadedFilter(state: TriState) {
        val anime = successState?.anime ?: return

        val flag = when (state) {
            TriState.DISABLED -> Anime.SHOW_ALL
            TriState.ENABLED_IS -> Anime.EPISODE_SHOW_DOWNLOADED
            TriState.ENABLED_NOT -> Anime.EPISODE_SHOW_NOT_DOWNLOADED
        }

        screenModelScope.launchNonCancellable {
            setAnimeEpisodeFlags.awaitSetDownloadedFilter(anime, flag)
        }
    }

    /**
     * Sets the bookmark filter and requests an UI update.
     * @param state whether to display only bookmarked episodes or all episodes.
     */
    fun setBookmarkedFilter(state: TriState) {
        val anime = successState?.anime ?: return

        val flag = when (state) {
            TriState.DISABLED -> Anime.SHOW_ALL
            TriState.ENABLED_IS -> Anime.EPISODE_SHOW_BOOKMARKED
            TriState.ENABLED_NOT -> Anime.EPISODE_SHOW_NOT_BOOKMARKED
        }

        screenModelScope.launchNonCancellable {
            setAnimeEpisodeFlags.awaitSetBookmarkFilter(anime, flag)
        }
    }

    /**
     * Sets the fillermark filter and requests an UI update.
     * @param state whether to display only fillermarked episodes or all episodes.
     */
    fun setFillermarkedFilter(state: TriState) {
        val anime = successState?.anime ?: return

        val flag = when (state) {
            TriState.DISABLED -> Anime.SHOW_ALL
            TriState.ENABLED_IS -> Anime.EPISODE_SHOW_FILLERMARKED
            TriState.ENABLED_NOT -> Anime.EPISODE_SHOW_NOT_FILLERMARKED
        }

        screenModelScope.launchNonCancellable {
            setAnimeEpisodeFlags.awaitSetFillermarkFilter(anime, flag)
        }
    }

    /**
     * Sets the active display mode.
     * @param mode the mode to set.
     */
    fun setDisplayMode(mode: Long) {
        val anime = successState?.anime ?: return

        screenModelScope.launchNonCancellable {
            setAnimeEpisodeFlags.awaitSetDisplayMode(anime, mode)
        }
    }

    /**
     * Sets the sorting method and requests an UI update.
     * @param sort the sorting mode.
     */
    fun setSorting(sort: Long) {
        val anime = successState?.anime ?: return

        screenModelScope.launchNonCancellable {
            setAnimeEpisodeFlags.awaitSetSortingModeOrFlipOrder(anime, sort)
        }
    }

    /**
     * Sets whether previews are to be shown or not.
     * @param flag to show previews.
     */
    fun showEpisodePreviews(flag: Long) {
        val anime = successState?.anime ?: return

        screenModelScope.launchNonCancellable {
            setAnimeEpisodeFlags.awaitShowEpisodePreviews(anime, flag)
        }
    }

    /**
     * Sets whether summaries are to be shown or not.
     * @param flag to show summaries.
     */
    fun showEpisodeSummaries(flag: Long) {
        val anime = successState?.anime ?: return

        screenModelScope.launchNonCancellable {
            setAnimeEpisodeFlags.awaitShowEpisodeSummaries(anime, flag)
        }
    }

    fun setCurrentSettingsAsDefault(applyToExisting: Boolean) {
        val anime = successState?.anime ?: return
        screenModelScope.launchNonCancellable {
            libraryPreferences.setEpisodeSettingsDefault(anime)
            if (applyToExisting) {
                setAnimeDefaultEpisodeFlags.awaitAll()
            }
            snackbarHostState.showSnackbar(
                message = context.stringResource(AYMR.strings.episode_settings_updated),
            )
        }
    }

    /**
     * Sets the season download filter and requests an UI update.
     * @param state whether to display only downloaded seasons or all seasons.
     */
    fun setSeasonDownloadedFilter(state: TriState) {
        val anime = successState?.anime ?: return

        val flag = when (state) {
            TriState.DISABLED -> Anime.SHOW_ALL
            TriState.ENABLED_IS -> Anime.SEASON_SHOW_DOWNLOADED
            TriState.ENABLED_NOT -> Anime.SEASON_SHOW_NOT_DOWNLOADED
        }

        screenModelScope.launchNonCancellable {
            setAnimeSeasonFlags.awaitSetDownloadedFilter(anime, flag)
        }
    }

    /**
     * Sets the season seen filter and requests an UI update.
     * @param state whether to display only unseen seasons or all seasons.
     */
    fun setSeasonUnseenFilter(state: TriState) {
        val anime = successState?.anime ?: return

        val flag = when (state) {
            TriState.DISABLED -> Anime.SHOW_ALL
            TriState.ENABLED_IS -> Anime.SEASON_SHOW_UNSEEN
            TriState.ENABLED_NOT -> Anime.SEASON_SHOW_SEEN
        }

        screenModelScope.launchNonCancellable {
            setAnimeSeasonFlags.awaitSetUnseenFilter(anime, flag)
        }
    }

    /**
     * Sets the season started filter and requests an UI update.
     * @param state whether to display only started seasons or all seasons.
     */
    fun setSeasonStartedFilter(state: TriState) {
        val anime = successState?.anime ?: return

        val flag = when (state) {
            TriState.DISABLED -> Anime.SHOW_ALL
            TriState.ENABLED_IS -> Anime.SEASON_SHOW_STARTED
            TriState.ENABLED_NOT -> Anime.SEASON_SHOW_NOT_STARTED
        }

        screenModelScope.launchNonCancellable {
            setAnimeSeasonFlags.awaitSetStartedFilter(anime, flag)
        }
    }

    /**
     * Sets the season bookmarked filter and requests an UI update.
     * @param state whether to display only bookmarked seasons or all seasons.
     */
    fun setSeasonBookmarkedFilter(state: TriState) {
        val anime = successState?.anime ?: return

        val flag = when (state) {
            TriState.DISABLED -> Anime.SHOW_ALL
            TriState.ENABLED_IS -> Anime.SEASON_SHOW_BOOKMARKED
            TriState.ENABLED_NOT -> Anime.SEASON_SHOW_NOT_BOOKMARKED
        }

        screenModelScope.launchNonCancellable {
            setAnimeSeasonFlags.awaitSetBookmarkedFilter(anime, flag)
        }
    }

    /**
     * Sets the season fillermarked filter and requests an UI update.
     * @param state whether to display only fillermarked seasons or all seasons.
     */
    fun setSeasonFillermarkedFilter(state: TriState) {
        val anime = successState?.anime ?: return

        val flag = when (state) {
            TriState.DISABLED -> Anime.SHOW_ALL
            TriState.ENABLED_IS -> Anime.SEASON_SHOW_FILLERMARKED
            TriState.ENABLED_NOT -> Anime.SEASON_SHOW_NOT_FILLERMARKED
        }

        screenModelScope.launchNonCancellable {
            setAnimeSeasonFlags.awaitSetFillermarkedFilter(anime, flag)
        }
    }

    /**
     * Sets the season completed filter and requests an UI update.
     * @param state whether to display only completed seasons or all seasons.
     */
    fun setSeasonCompletedFilter(state: TriState) {
        val anime = successState?.anime ?: return

        val flag = when (state) {
            TriState.DISABLED -> Anime.SHOW_ALL
            TriState.ENABLED_IS -> Anime.SEASON_SHOW_COMPLETED
            TriState.ENABLED_NOT -> Anime.SEASON_SHOW_NOT_COMPLETED
        }

        screenModelScope.launchNonCancellable {
            setAnimeSeasonFlags.awaitSetCompletedFilter(anime, flag)
        }
    }

    /**
     * Sets the season sorting method and requests an UI update.
     * @param sort the sorting mode.
     */
    fun setSeasonSorting(sort: Long) {
        val anime = successState?.anime ?: return

        screenModelScope.launchNonCancellable {
            setAnimeSeasonFlags.awaitSetSortingModeOrFlipOrder(anime, sort)
        }
    }

    /**
     * Sets the season grid display method and requests an UI update.
     * @param mode the display mode.
     */
    fun setSeasonDisplayGridMode(mode: SeasonDisplayMode) {
        val anime = successState?.anime ?: return

        screenModelScope.launchNonCancellable {
            setAnimeSeasonFlags.awaitSetGridMode(anime, mode)
        }
    }

    /**
     * Sets the season grid size and requests an UI update.
     * @param size the size.
     */
    fun setSeasonDisplayGridSize(size: Int) {
        val anime = successState?.anime ?: return

        screenModelScope.launchNonCancellable {
            setAnimeSeasonFlags.awaitSetGridSize(anime, size)
        }
    }

    /**
     * Sets the season download overlay and requests an UI update.
     * @param visible the visibility.
     */
    fun setSeasonDownloadOverlay(visible: Boolean) {
        val anime = successState?.anime ?: return

        screenModelScope.launchNonCancellable {
            setAnimeSeasonFlags.awaitSetDownloadedOverlay(anime, visible)
        }
    }

    /**
     * Sets the season unseen overlay and requests an UI update.
     * @param visible the visibility.
     */
    fun setSeasonUnseenOverlay(visible: Boolean) {
        val anime = successState?.anime ?: return

        screenModelScope.launchNonCancellable {
            setAnimeSeasonFlags.awaitSetUnseenOverlay(anime, visible)
        }
    }

    /**
     * Sets the season local overlay and requests an UI update.
     * @param visible the visibility.
     */
    fun setSeasonLocalOverlay(visible: Boolean) {
        val anime = successState?.anime ?: return

        screenModelScope.launchNonCancellable {
            setAnimeSeasonFlags.awaitSetLocalOverlay(anime, visible)
        }
    }

    /**
     * Sets the season lang overlay and requests an UI update.
     * @param visible the visibility.
     */
    fun setSeasonLangOverlay(visible: Boolean) {
        val anime = successState?.anime ?: return

        screenModelScope.launchNonCancellable {
            setAnimeSeasonFlags.awaitSetLangOverlay(anime, visible)
        }
    }

    /**
     * Sets the season continue overlay and requests an UI update.
     * @param visible the visibility.
     */
    fun setSeasonContinueOverlay(visible: Boolean) {
        val anime = successState?.anime ?: return

        screenModelScope.launchNonCancellable {
            setAnimeSeasonFlags.awaitSetContinueOverlay(anime, visible)
        }
    }

    /**
     * Sets the active season display mode.
     * @param mode the mode to set.
     */
    fun setSeasonDisplayMode(mode: Long) {
        val anime = successState?.anime ?: return

        screenModelScope.launchNonCancellable {
            setAnimeSeasonFlags.awaitSetDisplayMode(anime, mode)
        }
    }

    fun setSeasonCurrentSettingsAsDefault(applyToExisting: Boolean) {
        val anime = successState?.anime ?: return

        screenModelScope.launchNonCancellable {
            libraryPreferences.setSeasonSettingsDefault(anime)
            if (applyToExisting) {
                setAnimeDefaultSeasonFlags.awaitAll()
            }
            snackbarHostState.showSnackbar(
                message = context.stringResource(AYMR.strings.season_settings_updated),
            )
        }
    }

    fun toggleSelection(
        item: EpisodeList.Item,
        selected: Boolean,
        userSelected: Boolean = false,
        fromLongPress: Boolean = false,
    ) {
        updateSuccessState { successState ->
            val newEpisodes = successState.processedEpisodes.toMutableList().apply {
                val selectedIndex = successState.processedEpisodes.indexOfFirst { it.id == item.episode.id }
                if (selectedIndex < 0) return@apply

                val selectedItem = get(selectedIndex)
                if ((selectedItem.selected && selected) || (!selectedItem.selected && !selected)) return@apply

                val firstSelection = none { it.selected }
                set(selectedIndex, selectedItem.copy(selected = selected))
                selectedEpisodeIds.addOrRemove(item.id, selected)

                if (selected && userSelected && fromLongPress) {
                    if (firstSelection) {
                        selectedPositions[0] = selectedIndex
                        selectedPositions[1] = selectedIndex
                    } else {
                        // Try to select the items in-between when possible
                        val range: IntRange
                        if (selectedIndex < selectedPositions[0]) {
                            range = selectedIndex + 1..<selectedPositions[0]
                            selectedPositions[0] = selectedIndex
                        } else if (selectedIndex > selectedPositions[1]) {
                            range = (selectedPositions[1] + 1)..<selectedIndex
                            selectedPositions[1] = selectedIndex
                        } else {
                            // Just select itself
                            range = IntRange.EMPTY
                        }

                        range.forEach {
                            val inbetweenItem = get(it)
                            if (!inbetweenItem.selected) {
                                selectedEpisodeIds.add(inbetweenItem.id)
                                set(it, inbetweenItem.copy(selected = true))
                            }
                        }
                    }
                } else if (userSelected && !fromLongPress) {
                    if (!selected) {
                        if (selectedIndex == selectedPositions[0]) {
                            selectedPositions[0] = indexOfFirst { it.selected }
                        } else if (selectedIndex == selectedPositions[1]) {
                            selectedPositions[1] = indexOfLast { it.selected }
                        }
                    } else {
                        if (selectedIndex < selectedPositions[0]) {
                            selectedPositions[0] = selectedIndex
                        } else if (selectedIndex > selectedPositions[1]) {
                            selectedPositions[1] = selectedIndex
                        }
                    }
                }
            }
            // Map the new selected flags back onto the FULL episodes list by id: processedEpisodes
            // is the filtered/sorted view, and writing that subset into `episodes` would drop the
            // filtered-out items until the next DB emission.
            val selectedFlagsById = newEpisodes.associate { it.id to it.selected }
            successState.copy(
                episodes = successState.episodes.map { item ->
                    val flag = selectedFlagsById[item.id]
                    if (flag != null && item.selected != flag) item.copy(selected = flag) else item
                },
            )
        }
    }

    fun toggleAllSelection(selected: Boolean) {
        updateSuccessState { successState ->
            val newEpisodes = successState.episodes.map {
                selectedEpisodeIds.addOrRemove(it.id, selected)
                it.copy(selected = selected)
            }
            selectedPositions[0] = -1
            selectedPositions[1] = -1
            successState.copy(episodes = newEpisodes)
        }
    }

    fun invertSelection() {
        updateSuccessState { successState ->
            val newEpisodes = successState.episodes.map {
                selectedEpisodeIds.addOrRemove(it.id, !it.selected)
                it.copy(selected = !it.selected)
            }
            selectedPositions[0] = -1
            selectedPositions[1] = -1
            successState.copy(episodes = newEpisodes)
        }
    }

    // Episodes list - end

    // Track sheet - start

    private fun observeTrackers() {
        val anime = successState?.anime ?: return

        screenModelScope.launchIO {
            combine(
                getTracks.subscribe(anime.id).catch { logcat(LogPriority.ERROR, it) },
                trackerManager.loggedInTrackersFlow(),
            ) { animeTracks, loggedInTrackers ->
                // Show only if the service supports this manga's source
                val supportedTrackers = loggedInTrackers.filter {
                    (it as? EnhancedAnimeTracker)?.accept(source!!) ?: true
                }
                val supportedTrackerIds = supportedTrackers.map { it.id }.toHashSet()
                val supportedTrackerTracks = animeTracks.filter { it.trackerId in supportedTrackerIds }
                supportedTrackerTracks.size to supportedTrackers.isNotEmpty()
            }
                .flowWithLifecycle(lifecycle)
                .distinctUntilChanged()
                .collectLatest { (trackingCount, hasLoggedInTrackers) ->
                    updateSuccessState {
                        it.copy(
                            trackingCount = trackingCount,
                            hasLoggedInTrackers = hasLoggedInTrackers,
                        )
                    }
                }
        }

        screenModelScope.launchIO {
            combine(
                getTracks.subscribe(anime.id).catch { logcat(LogPriority.ERROR, it) },
                trackerManager.loggedInTrackersFlow(),
            ) { animeTracks, loggedInTrackers ->
                loggedInTrackers
                    .map { service -> AnimeTrackItem(animeTracks.find { it.trackerId == service.id }, service) }
            }
                .distinctUntilChanged()
                .collectLatest { trackItems ->
                    updateAiringTime(anime, trackItems, manualFetch = false)
                }
        }
    }

    /** Signature of the inputs that determine the airing-time network fetch result. */
    private var lastAiringFetchSignature: String? = null

    private suspend fun updateAiringTime(
        anime: Anime,
        trackItems: List<AnimeTrackItem>,
        manualFetch: Boolean,
    ) {
        // Skip the AniChart/Anilist network round-trip when nothing relevant changed and the
        // feature is disabled; manual refresh always forces a fetch.
        if (!manualFetch) {
            if (!trackPreferences.showNextEpisodeAiringTime().get()) return
            val signature = "${anime.id}:" + trackItems.joinToString("|") {
                "${it.tracker.id}:${it.track?.remoteId}:${it.track?.status}"
            }
            if (signature == lastAiringFetchSignature) return
            lastAiringFetchSignature = signature
        }

        val airingEpisodeData = AniChartApi().loadAiringTime(anime, trackItems, manualFetch)
        setAnimeViewerFlags.awaitSetNextEpisodeAiring(anime.id, airingEpisodeData)
        updateSuccessState { it.copy(nextAiringEpisode = airingEpisodeData) }
    }

    // Track sheet - end

    // Anime metadata integration (Anilist/Shikimori) - start

    /**
     * Unified metadata loading that supports both Anilist and Shikimori.
     * Source is determined by the shared metadata preference.
     */
    private suspend fun loadAnimeMetadata(animeId: Long) {
        val currentState = successState ?: return
        val metadataSource = uiPreferences.metadataSource().get()
        if (metadataSource == MetadataSource.NONE) {
            updateSuccessState {
                it.copy(
                    animeMetadata = null,
                    isMetadataLoading = false,
                    metadataError = MetadataLoadError.Disabled,
                )
            }
            return
        }

        updateSuccessState {
            it.copy(isMetadataLoading = true, metadataError = null)
        }

        try {
            val metadata = getAnimeMetadata.await(currentState.anime)

            updateSuccessState {
                it.copy(
                    animeMetadata = metadata,
                    isMetadataLoading = false,
                    metadataError = if (metadata == null || !metadata.hasData()) {
                        MetadataLoadError.NotFound
                    } else {
                        null
                    },
                )
            }
            loadSuggestions(
                buildSuggestionSeed(currentState.anime, metadata),
                anime = currentState.anime,
                source = currentState.anime.toCatalogueSource(),
            )
        } catch (e: OutOfMemoryError) {
            // Metadata payloads can be large enough to fail on an already tight heap. Stop the
            // spinner and keep source-provided data instead of crashing or offering a retry that
            // would immediately hit the same exhaustion.
            logcat(LogPriority.WARN) { "Out of memory while loading anime metadata for anime $animeId" }
            updateSuccessState {
                it.copy(isMetadataLoading = false)
            }
        } catch (e: Exception) {
            if (e is kotlin.coroutines.cancellation.CancellationException) throw e
            logcat(LogPriority.ERROR, e) { "Failed to load anime metadata for anime $animeId" }

            // Check if error is "Not authenticated"
            val error = when {
                e.isNotAuthenticatedError() -> MetadataLoadError.NotAuthenticated
                else -> MetadataLoadError.NetworkError
            }

            updateSuccessState {
                it.copy(
                    isMetadataLoading = false,
                    metadataError = error,
                )
            }
        }
    }

    fun retryMetadataLoad() {
        val currentState = successState ?: return
        screenModelScope.launchIO {
            loadAnimeMetadata(currentState.anime.id)
        }
    }

    // Anime metadata integration - end

    private fun Throwable.isNotAuthenticatedError(): Boolean {
        var current: Throwable? = this
        while (current != null) {
            val message = current.message.orEmpty()
            if (message.contains("Not authenticated", ignoreCase = true)) {
                return true
            }
            current = current.cause
        }
        return false
    }

    sealed interface Dialog {
        data class ChangeCategory(
            val anime: Anime,
            val initialSelection: ImmutableList<CheckboxState<Category>>,
        ) : Dialog
        data class DeleteEpisodes(val episodes: List<Episode>) : Dialog
        data class DuplicateAnime(val anime: Anime, val duplicate: Anime) : Dialog
        data class Migrate(val newAnime: Anime, val oldAnime: Anime) : Dialog
        data class SetAnimeFetchInterval(val anime: Anime) : Dialog
        data class ShowQualities(val episode: Episode, val anime: Anime, val source: AnimeSource) : Dialog
        data object ChangeAnimeSkipIntro : Dialog
        data object EpisodeSettingsSheet : Dialog
        data object SeasonSettingsSheet : Dialog
        data object TrackSheet : Dialog
        data object FullImages : Dialog
        data class SelectDubbing(
            val availableDubbings: AvailablePlaybackDubbings,
            val currentPreferences: PlaybackSelectionPreferences,
        ) : Dialog
    }

    fun dismissDialog() {
        updateSuccessState { it.copy(dialog = null) }
    }

    fun showDeleteEpisodeDialog(episodes: List<Episode>) {
        updateSuccessState { it.copy(dialog = Dialog.DeleteEpisodes(episodes)) }
    }

    fun showSettingsDialog() {
        updateSuccessState {
            when (it.anime.fetchType) {
                FetchType.Seasons -> it.copy(dialog = Dialog.SeasonSettingsSheet)
                FetchType.Episodes -> it.copy(dialog = Dialog.EpisodeSettingsSheet)
            }
        }
    }

    fun showTrackDialog() {
        updateSuccessState { it.copy(dialog = Dialog.TrackSheet) }
    }

    fun showImagesDialog() {
        updateSuccessState { it.copy(dialog = Dialog.FullImages) }
    }

    fun showMigrateDialog(duplicate: Anime) {
        val anime = successState?.anime ?: return
        updateSuccessState { it.copy(dialog = Dialog.Migrate(newAnime = anime, oldAnime = duplicate)) }
    }

    fun showAnimeSkipIntroDialog() {
        updateSuccessState { it.copy(dialog = Dialog.ChangeAnimeSkipIntro) }
    }

    fun showDubbingDialog() {
        val state = successState ?: return
        val dubbings = state.availablePlaybackDubbings
        if (dubbings.all.isEmpty()) return
        updateSuccessState {
            it.copy(
                dialog = Dialog.SelectDubbing(
                    availableDubbings = dubbings,
                    currentPreferences = getPlaybackSelectionPreferences(),
                ),
            )
        }
    }

    fun showQualitiesDialog(episode: Episode) {
        updateSuccessState { it.copy(dialog = Dialog.ShowQualities(episode, it.anime, it.source)) }
    }

    sealed interface State {
        @Immutable
        data object Loading : State

        @Immutable
        data class Success(
            val anime: Anime,
            val source: AnimeSource,
            val isFromSource: Boolean,
            val episodes: List<EpisodeList.Item>,
            val resumeEpisodeId: Long? = null,
            val seasons: List<AnimeSeasonItem>,
            val downloadedOnly: Boolean = false,
            val newEpisodeIds: Set<Long> = emptySet(),
            val trackingCount: Int = 0,
            val hasLoggedInTrackers: Boolean = false,
            val isRefreshingData: Boolean = false,
            val dialog: Dialog? = null,
            val hasPromptedToAddBefore: Boolean = false,
            val trackItems: List<AnimeTrackItem> = emptyList(),
            val nextAiringEpisode: Pair<Int, Long> = Pair(
                anime.nextEpisodeToAir,
                anime.nextEpisodeAiringAt,
            ),
            val sourceRating: Float? = null,
            val animeMetadata: ExternalMetadata? = null,
            val isMetadataLoading: Boolean = false,
            val metadataError: MetadataLoadError? = null,
            val scrollIndex: Int = 0,
            val scrollOffset: Int = 0,
            val suggestions: SuggestionState = SuggestionState.Idle,
            val deletionProgress: EpisodeDeletionProgress? = null,
            /**
             * Display-only preview from source list (after getEpisodeList, before full sync).
             * Real persisted episodes come via the DB flow.
             */
            val episodeSourcePreview: List<EpisodeList.Item>? = null,
        ) : State {
            @Immutable
            data class EpisodeDeletionProgress(val deleted: Int, val total: Int)

            val processedSeasons by lazy {
                seasons.applySeasonFilters(anime).toList()
            }

            val processedEpisodes by lazy {
                val displayEpisodes = episodeSourcePreview ?: episodes
                displayEpisodes.applyFilters(anime).toList()
            }

            val targetEpisodeIndex by lazy {
                TargetChapterCalculator.calculate(processedEpisodes) { it.episode.seen }
            }

            val episodeListItems by lazy {
                processedEpisodes.insertSeparators { before, after ->
                    val (lowerEpisode, higherEpisode) = if (anime.sortDescending()) {
                        after to before
                    } else {
                        before to after
                    }
                    if (higherEpisode == null) return@insertSeparators null

                    if (lowerEpisode == null) {
                        floor(higherEpisode.episode.episodeNumber)
                            .toInt()
                            .minus(1)
                            .coerceAtLeast(0)
                    } else {
                        calculateEpisodeGap(higherEpisode.episode, lowerEpisode.episode)
                    }
                        .takeIf { it > 0 }
                        ?.let { missingCount ->
                            EpisodeList.MissingCount(
                                id = "${lowerEpisode?.id}-${higherEpisode.id}",
                                count = missingCount,
                            )
                        }
                }
            }

            val trackingAvailable: Boolean
                get() = trackItems.isNotEmpty()

            val airingEpisodeNumber: Double
                get() = nextAiringEpisode.first.toDouble()

            val airingTime: Long
                get() = nextAiringEpisode.second.times(1000L).minus(
                    Calendar.getInstance().timeInMillis,
                )
            val showPreviews: Boolean
                get() = anime.showPreviews()

            val showSummaries: Boolean
                get() = anime.showSummaries()

            val availableDubbings: List<String> by lazy {
                availablePlaybackDubbings.all
            }

            val availablePlaybackDubbings: AvailablePlaybackDubbings by lazy {
                episodes
                    .mapNotNull { it.episode.scanlator }
                    .map(::parseAvailablePlaybackDubbings)
                    .fold(AvailablePlaybackDubbings()) { acc, entry ->
                        AvailablePlaybackDubbings(
                            cdn = (acc.cdn + entry.cdn).distinct().sorted(),
                            kodik = (acc.kodik + entry.kodik).distinct().sorted(),
                            parlorate = (acc.parlorate + entry.parlorate).distinct().sorted(),
                        )
                    }
                    .let { parsed ->
                        if (parsed.cdn.isNotEmpty() || parsed.kodik.isNotEmpty() || parsed.parlorate.isNotEmpty()) {
                            parsed
                        } else {
                            val fallback = episodes
                                .mapNotNull { it.episode.scanlator }
                                .flatMap { it.split(",").map(String::trim) }
                                .filter(String::isNotBlank)
                                .distinct()
                                .sorted()
                            AvailablePlaybackDubbings(cdn = fallback, kodik = fallback, parlorate = fallback)
                        }
                    }
            }

            /**
             * Applies the view filters to the list of episodes obtained from the database.
             * @return an observable of the list of episodes filtered and sorted.
             */
            private fun List<EpisodeList.Item>.applyFilters(anime: Anime): Sequence<EpisodeList.Item> {
                val isLocalAnime = anime.isLocal()
                val unseenFilter = anime.unseenFilter
                val downloadedFilter = anime.effectiveDownloadedFilter(downloadedOnly)
                val bookmarkedFilter = anime.bookmarkedFilter
                val fillermarkedFilter = anime.fillermarkedFilter
                return asSequence()
                    .filter { (episode) -> applyFilter(unseenFilter) { !episode.seen } }
                    .filter { (episode) -> applyFilter(bookmarkedFilter) { episode.bookmark } }
                    .filter { (episode) -> applyFilter(fillermarkedFilter) { episode.fillermark } }
                    .filter { applyFilter(downloadedFilter) { it.isDownloaded || isLocalAnime } }
                    .sortedWith { (episode1), (episode2) ->
                        getEpisodeSort(anime).invoke(
                            episode1,
                            episode2,
                        )
                    }
            }

            private fun List<AnimeSeasonItem>.applySeasonFilters(anime: Anime): Sequence<AnimeSeasonItem> {
                val unseenFilter = anime.seasonUnseenFilter
                val downloadedFilter = anime.effectiveSeasonDownloadedFilter(downloadedOnly)
                val startedFilter = anime.seasonStartedFilter
                val completedFilter = anime.seasonCompletedFilter
                val bookmarkedFilter = anime.seasonBookmarkedFilter
                val fillermarkedFilter = anime.seasonFillermarkedFilter

                val comparator = getSeasonSortComparator(anime)
                    .let { if (anime.seasonSortDescending()) it.reversed() else it }
                    .thenComparator(seasonSortAlphabetically)

                return asSequence()
                    .filter { (season) -> applyFilter(unseenFilter) { !season.seen } }
                    .filter { (season) -> applyFilter(startedFilter) { season.hasStarted } }
                    .filter { (season) ->
                        applyFilter(completedFilter) { season.anime.status.toInt() == SAnime.COMPLETED }
                    }
                    .filter { (season) -> applyFilter(bookmarkedFilter) { season.hasBookmarks } }
                    .filter { (season) -> applyFilter(fillermarkedFilter) { season.hasFillermarks } }
                    .filter { applyFilter(downloadedFilter) { it.downloadCount > 0 || it.seasonAnime.anime.isLocal() } }
                    .sortedWith(compareBy(comparator) { it.seasonAnime })
                    .map {
                        val itemAnime = it.seasonAnime.anime
                        AnimeSeasonItem(
                            seasonAnime = it.seasonAnime,
                            downloadCount = if (anime.seasonDownloadedOverlay) it.downloadCount else -1L,
                            unseenCount = if (anime.seasonUnseenOverlay) it.unseenCount else -1L,
                            isLocal = anime.seasonLocalOverlay && it.isLocal,
                            sourceLanguage = if (anime.seasonLangOverlay) it.sourceLanguage else "",
                            showContinueOverlay =
                            anime.seasonContinueOverlay &&
                                it.unseenCount > 0 &&
                                itemAnime.fetchType == FetchType.Episodes,
                        )
                    }
            }
        }
    }

    companion object {
        private const val FAST_CACHE_MAX_ITEMS = 24
        private const val CACHE_WRITE_THROTTLE_MS = 2_000L
        private val stateCache = object : java.util.LinkedHashMap<Long, State.Success>(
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
        private fun restoreStateFromCache(animeId: Long): State.Success? {
            return stateCache[animeId]
        }

        @Synchronized
        private fun cacheState(state: State.Success?) {
            if (state == null) return
            if (state.episodeSourcePreview != null) return
            val now = System.currentTimeMillis()
            if (now - (lastCacheWriteMs[state.anime.id] ?: 0L) < CACHE_WRITE_THROTTLE_MS) return
            lastCacheWriteMs[state.anime.id] = now
            val unselectedEpisodes = if (state.episodes.any { it.selected }) {
                state.episodes.map { if (it.selected) it.copy(selected = false) else it }
            } else {
                state.episodes
            }
            stateCache[state.anime.id] = state.copy(
                isRefreshingData = false,
                dialog = null,
                episodes = unselectedEpisodes,
            )
        }

        @Synchronized
        fun clearMemoryCaches() {
            stateCache.clear()
            lastCacheWriteMs.clear()
            AnimeSuggestionsSessionCache.clear()
        }

        @Synchronized
        internal fun clearStateCacheForTest() {
            stateCache.clear()
            lastCacheWriteMs.clear()
        }

        @Synchronized
        internal fun cacheStateForTest(state: State.Success) {
            cacheState(state)
        }

        @Synchronized
        internal fun restoreStateFromCacheForTest(animeId: Long): State.Success? {
            return restoreStateFromCache(animeId)
        }
    }
}

data class AvailablePlaybackDubbings(
    val cdn: List<String> = emptyList(),
    val kodik: List<String> = emptyList(),
    val parlorate: List<String> = emptyList(),
) {
    val all: List<String>
        get() = (cdn + kodik + parlorate).distinct().sorted()
}

private fun parseAvailablePlaybackDubbings(scanlator: String): AvailablePlaybackDubbings {
    val normalized = scanlator.trim()
    if (normalized.isBlank()) return AvailablePlaybackDubbings()

    if (!normalized.contains(':')) {
        val fallback = normalized.split(",").map(String::trim).filter(String::isNotBlank)
        return AvailablePlaybackDubbings(cdn = fallback, kodik = fallback, parlorate = fallback)
    }

    val sections = normalized.split("|")
        .map(String::trim)
        .filter(String::isNotBlank)

    var cdn = emptyList<String>()
    var kodik = emptyList<String>()
    var parlorate = emptyList<String>()

    sections.forEach { section ->
        val label = section.substringBefore(':').trim().lowercase()
        val values = section.substringAfter(':', "")
            .split(",")
            .map(String::trim)
            .filter(String::isNotBlank)
        when (label) {
            "cdn" -> cdn = values
            "kodik" -> kodik = values
            "parlorate", "aloha" -> parlorate = values
        }
    }

    if (cdn.isEmpty() && kodik.isEmpty() && parlorate.isEmpty()) {
        val fallback = normalized.split(",").map(String::trim).filter(String::isNotBlank)
        return AvailablePlaybackDubbings(cdn = fallback, kodik = fallback, parlorate = fallback)
    }

    return AvailablePlaybackDubbings(cdn = cdn, kodik = kodik, parlorate = parlorate)
}

@Immutable
sealed class EpisodeList {
    @Immutable
    data class MissingCount(
        val id: String,
        val count: Int,
    ) : EpisodeList()

    @Immutable
    data class Item(
        val episode: Episode,
        val downloadState: AnimeDownload.State,
        val downloadProgress: Int,
        val selected: Boolean = false,
    ) : EpisodeList() {
        val id = episode.id
        val isDownloaded = downloadState == AnimeDownload.State.DOWNLOADED
    }
}

/**
 * Maps incoming database [newEpisodes] into [EpisodeList.Item]s incrementally.
 * Reuses already-resolved download state and progress from [currentItems] to avoid
 * performing expensive O(n) disk checks on every database update.
 */
internal fun mapEpisodesPreservingDownloadState(
    currentItems: List<EpisodeList.Item>,
    newEpisodes: List<Episode>,
    anime: Anime,
    selectedIds: Set<Long>,
    isEpisodeDownloaded: (Episode) -> Boolean,
    getActiveDownload: (Long) -> AnimeDownload?,
): List<EpisodeList.Item> {
    if (currentItems.isEmpty()) {
        val isLocal = anime.isLocal()
        return newEpisodes.map { episode ->
            val activeDownload = if (isLocal) null else getActiveDownload(episode.id)
            val downloaded = if (isLocal) true else isEpisodeDownloaded(episode)
            val downloadState = when {
                activeDownload != null -> activeDownload.status
                downloaded -> AnimeDownload.State.DOWNLOADED
                else -> AnimeDownload.State.NOT_DOWNLOADED
            }
            EpisodeList.Item(
                episode = episode,
                downloadState = downloadState,
                downloadProgress = activeDownload?.progress ?: 0,
                selected = episode.id in selectedIds,
            )
        }
    }

    val currentById = currentItems.associateBy { it.id }
    val isLocal = anime.isLocal()
    return newEpisodes.map { episode ->
        val existing = currentById[episode.id]
        val isSelected = episode.id in selectedIds
        if (existing != null) {
            if (existing.episode == episode && existing.selected == isSelected) {
                existing
            } else {
                existing.copy(
                    episode = episode,
                    selected = isSelected,
                )
            }
        } else {
            val activeDownload = if (isLocal) null else getActiveDownload(episode.id)
            val downloaded = if (isLocal) true else isEpisodeDownloaded(episode)
            val downloadState = when {
                activeDownload != null -> activeDownload.status
                downloaded -> AnimeDownload.State.DOWNLOADED
                else -> AnimeDownload.State.NOT_DOWNLOADED
            }
            EpisodeList.Item(
                episode = episode,
                downloadState = downloadState,
                downloadProgress = activeDownload?.progress ?: 0,
                selected = isSelected,
            )
        }
    }
}

/**
 * Merges hydrated download-state fields onto the current list by episode id.
 * Preserves fresher `episode` rows and `selected` flags of [current]; items absent from
 * [hydrated] are kept as-is.
 */
internal fun mergeHydrationById(
    current: List<EpisodeList.Item>,
    hydrated: List<EpisodeList.Item>,
): List<EpisodeList.Item> {
    val hydratedById = hydrated.associateBy { it.id }
    return current.map { item ->
        hydratedById[item.id]?.let { h ->
            if (item.downloadState == h.downloadState && item.downloadProgress == h.downloadProgress) {
                item
            } else {
                item.copy(downloadState = h.downloadState, downloadProgress = h.downloadProgress)
            }
        } ?: item
    }
}

internal fun shouldApplyDefaultEpisodeFlags(anime: Anime): Boolean {
    return !anime.favorite && anime.episodeFlags == Anime.SHOW_ALL
}

internal fun shouldApplyDefaultSeasonFlags(anime: Anime): Boolean {
    return !anime.favorite && anime.seasonFlags == Anime.SHOW_ALL
}

/**
 * In-memory session cache for suggestions to avoid re-fetching on back navigation or re-open.
 */
private object AnimeSuggestionsSessionCache {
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
    fun get(animeId: Long, seed: SuggestionSeed? = null): SuggestionState.Success? {
        val entry = entries[animeId] ?: return null
        if (System.currentTimeMillis() - entry.cachedAt > TTL_MS) {
            entries.remove(animeId)
            return null
        }
        if (seed != null && entry.seed != seed) return null
        return entry.state
    }

    @Synchronized
    fun put(animeId: Long, seed: SuggestionSeed, state: SuggestionState.Success) {
        entries[animeId] = Entry(seed, state, System.currentTimeMillis())
    }

    @Synchronized
    fun clear() {
        entries.clear()
    }
}
