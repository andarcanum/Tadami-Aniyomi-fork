package eu.kanade.tachiyomi.data.backup.restore

import android.content.Context
import android.net.Uri
import eu.kanade.domain.discovery.service.DiscoveryPreferences
import eu.kanade.tachiyomi.data.backup.BackupDecoder
import eu.kanade.tachiyomi.data.backup.BackupDiagnosticLog
import eu.kanade.tachiyomi.data.backup.BackupImportPolicy
import eu.kanade.tachiyomi.data.backup.BackupNotifier
import eu.kanade.tachiyomi.data.backup.DecodedBackup
import eu.kanade.tachiyomi.data.backup.models.BackupAnime
import eu.kanade.tachiyomi.data.backup.models.BackupCategory
import eu.kanade.tachiyomi.data.backup.models.BackupCustomButtons
import eu.kanade.tachiyomi.data.backup.models.BackupExtension
import eu.kanade.tachiyomi.data.backup.models.BackupExtensionRepos
import eu.kanade.tachiyomi.data.backup.models.BackupExtensionStore
import eu.kanade.tachiyomi.data.backup.models.BackupManga
import eu.kanade.tachiyomi.data.backup.models.BackupNovel
import eu.kanade.tachiyomi.data.backup.models.BackupPreference
import eu.kanade.tachiyomi.data.backup.models.BackupSourcePreferences
import eu.kanade.tachiyomi.data.backup.models.BackupTranslationConfiguration
import eu.kanade.tachiyomi.data.backup.restore.restorers.AchievementRestorer
import eu.kanade.tachiyomi.data.backup.restore.restorers.AnimeCategoriesRestorer
import eu.kanade.tachiyomi.data.backup.restore.restorers.AnimeExtensionRepoRestorer
import eu.kanade.tachiyomi.data.backup.restore.restorers.AnimeExtensionStoreRestorer
import eu.kanade.tachiyomi.data.backup.restore.restorers.AnimeRestorer
import eu.kanade.tachiyomi.data.backup.restore.restorers.AnimeSeriesRestorer
import eu.kanade.tachiyomi.data.backup.restore.restorers.CustomButtonRestorer
import eu.kanade.tachiyomi.data.backup.restore.restorers.DiscoveryRestorer
import eu.kanade.tachiyomi.data.backup.restore.restorers.ExtensionsRestorer
import eu.kanade.tachiyomi.data.backup.restore.restorers.FeedRestorer
import eu.kanade.tachiyomi.data.backup.restore.restorers.MangaCategoriesRestorer
import eu.kanade.tachiyomi.data.backup.restore.restorers.MangaExtensionRepoRestorer
import eu.kanade.tachiyomi.data.backup.restore.restorers.MangaExtensionStoreRestorer
import eu.kanade.tachiyomi.data.backup.restore.restorers.MangaRestorer
import eu.kanade.tachiyomi.data.backup.restore.restorers.MangaSeriesRestorer
import eu.kanade.tachiyomi.data.backup.restore.restorers.NovelCategoriesRestorer
import eu.kanade.tachiyomi.data.backup.restore.restorers.NovelExtensionRepoRestorer
import eu.kanade.tachiyomi.data.backup.restore.restorers.NovelExtensionStoreRestorer
import eu.kanade.tachiyomi.data.backup.restore.restorers.NovelRestorer
import eu.kanade.tachiyomi.data.backup.restore.restorers.NovelSeriesRestorer
import eu.kanade.tachiyomi.data.backup.restore.restorers.PreferenceRestorer
import eu.kanade.tachiyomi.data.backup.restore.restorers.ReelsFavoritesRestorer
import eu.kanade.tachiyomi.data.backup.restore.restorers.ReelsFollowsRestorer
import eu.kanade.tachiyomi.data.backup.restore.restorers.TranslationConfigurationRestorer
import eu.kanade.tachiyomi.data.discovery.DiscoveryUpdateJob
import eu.kanade.tachiyomi.data.discovery.reconcileDiscoverySourcePreferences
import eu.kanade.tachiyomi.data.translation.profile.LegacyMigrationStatus
import eu.kanade.tachiyomi.util.system.createFileInCacheDir
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.domain.discovery.model.DiscoveryMediaType
import tachiyomi.domain.discovery.service.DiscoverySourcePolicyProvider
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.io.File
import java.text.SimpleDateFormat
import java.util.Collections
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

/** Media types tracked while restoring, used for the completeness report. */
private const val TYPE_MANGA = "manga"
private const val TYPE_ANIME = "anime"
private const val TYPE_NOVEL = "novel"

class BackupRestorer(
    private val context: Context,
    private val notifier: BackupNotifier,
    private val isSync: Boolean,

    private val animeCategoriesRestorer: AnimeCategoriesRestorer = AnimeCategoriesRestorer(),
    private val mangaCategoriesRestorer: MangaCategoriesRestorer = MangaCategoriesRestorer(),
    private val novelCategoriesRestorer: NovelCategoriesRestorer = NovelCategoriesRestorer(),
    private val preferenceRestorer: PreferenceRestorer = PreferenceRestorer(context),
    private val animeExtensionRepoRestorer: AnimeExtensionRepoRestorer = AnimeExtensionRepoRestorer(),
    private val mangaExtensionRepoRestorer: MangaExtensionRepoRestorer = MangaExtensionRepoRestorer(),
    private val novelExtensionRepoRestorer: NovelExtensionRepoRestorer = NovelExtensionRepoRestorer(),
    private val animeExtensionStoreRestorer: AnimeExtensionStoreRestorer = AnimeExtensionStoreRestorer(),
    private val mangaExtensionStoreRestorer: MangaExtensionStoreRestorer = MangaExtensionStoreRestorer(),
    private val novelExtensionStoreRestorer: NovelExtensionStoreRestorer = NovelExtensionStoreRestorer(),
    private val customButtonRestorer: CustomButtonRestorer = CustomButtonRestorer(),
    private val animeRestorer: AnimeRestorer = AnimeRestorer(),
    private val mangaRestorer: MangaRestorer = MangaRestorer(),
    private val novelRestorer: NovelRestorer = NovelRestorer(),
    private val animeSeriesRestorer: AnimeSeriesRestorer = AnimeSeriesRestorer(),
    private val mangaSeriesRestorer: MangaSeriesRestorer = MangaSeriesRestorer(),
    private val novelSeriesRestorer: NovelSeriesRestorer = NovelSeriesRestorer(),
    private val feedRestorer: FeedRestorer = FeedRestorer(),
    private val reelsFavoritesRestorer: ReelsFavoritesRestorer = ReelsFavoritesRestorer(),
    private val reelsFollowsRestorer: ReelsFollowsRestorer = ReelsFollowsRestorer(),
    private val discoveryRestorer: DiscoveryRestorer = DiscoveryRestorer(),
    private val extensionsRestorer: ExtensionsRestorer = ExtensionsRestorer(context),
    private val achievementRestorer: AchievementRestorer = AchievementRestorer(),
    private val translationConfigurationRestorer: TranslationConfigurationRestorer = TranslationConfigurationRestorer(),
    private val decodeBackup: (Uri, BackupImportPolicy) -> DecodedBackup = { uri, policy ->
        BackupDecoder(context).decodeDetailed(uri, policy)
    },
    private val afterRestoreDiscovery: suspend (Set<DiscoveryMediaType>) -> Unit = { media ->
        settleRestoredDiscovery(context, media)
    },
) {

    private var restoreAmount = 0

    // Library entries are restored from several coroutines at once, so progress, errors and the
    // per-type counters must all be safe to touch concurrently.
    private val restoreProgress = AtomicInteger(0)
    private val errors = Collections.synchronizedList(mutableListOf<Pair<Date, String>>())

    private val expectedByType = ConcurrentHashMap<String, AtomicInteger>()
    private val restoredByType = ConcurrentHashMap<String, AtomicInteger>()
    private val failedByType = ConcurrentHashMap<String, AtomicInteger>()

    private fun advanceProgress(): Int = restoreProgress.incrementAndGet()

    private fun notifyRestoreProgressSafely(content: String, progress: Int, maxAmount: Int) {
        try {
            notifier.showRestoreProgress(content, progress, maxAmount, isSync)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Notification failures must not abort an in-progress restore.
        }
    }

    private fun expect(type: String, amount: Int) {
        if (amount <= 0) return
        expectedByType.getOrPut(type) { AtomicInteger(0) }.addAndGet(amount)
    }

    private fun markRestored(type: String) {
        restoredByType.getOrPut(type) { AtomicInteger(0) }.incrementAndGet()
    }

    private fun markFailed(type: String) {
        failedByType.getOrPut(type) { AtomicInteger(0) }.incrementAndGet()
    }

    private fun countOf(map: Map<String, AtomicInteger>, type: String): Int = map[type]?.get() ?: 0

    /**
     * Mapping of source ID to source name from backup data
     */
    private var animeSourceMapping: Map<Long, String> = emptyMap()
    private var mangaSourceMapping: Map<Long, String> = emptyMap()
    private var novelSourceMapping: Map<Long, String> = emptyMap()

    suspend fun restore(uri: Uri, options: RestoreOptions) {
        val monitor = eu.kanade.domain.easteregg.crystal.CrystalRestoreState.monitor
        monitor.begin()
        try {
            val startTime = System.currentTimeMillis()
            restoreFromFile(uri, options)
            verifyCompleteness()
            val time = System.currentTimeMillis() - startTime
            val logFile = writeErrorLog()
            notifier.showRestoreComplete(time, errors.size, logFile.parent, logFile.name, isSync)
        } finally {
            // restoreFromFile awaits its complete coroutineScope, including achievement restore.
            monitor.end()
        }
    }

    /**
     * Every entry the backup declared must end up either restored or reported as failed.
     *
     * Silently dropping entries is the one failure mode a user cannot detect on their own, so a
     * mismatch is surfaced in the restore report instead of being swallowed.
     */
    private fun verifyCompleteness() {
        val summary = expectedByType.keys.sorted().joinToString(" ") { type ->
            val expected = countOf(expectedByType, type)
            val restored = countOf(restoredByType, type)
            val failed = countOf(failedByType, type)

            if (restored + failed != expected) {
                errors.add(
                    Date() to "Partial restore of $type: " +
                        "$restored restored, $failed failed, $expected expected",
                )
            }
            "$type=$restored/$expected(failed=$failed)"
        }
        // Counts only. Titles, urls and quest data never reach the diagnostic log.
        BackupDiagnosticLog.log(context, "restore_summary", summary)
    }

    internal suspend fun restoreFromFile(uri: Uri, options: RestoreOptions) {
        restoreAmount = 0
        restoreProgress.set(0)
        errors.clear()
        expectedByType.clear()
        restoredByType.clear()
        failedByType.clear()

        val decoded = decodeBackup(uri, options.importPolicy())
        val backup = decoded.backup

        BackupDiagnosticLog.log(
            context,
            "restore_source",
            "origin=${decoded.origin} legacySisterFallback=${options.legacySisterFallback} " +
                "ambiguous=${decoded.ambiguousSourceIds} manga=${backup.backupManga.size} " +
                "anime=${backup.backupAnime.size} novel=${backup.backupNovel.size}",
        )

        // Store source mapping for error messages
        val backupAnimeMaps = backup.backupAnimeSources
        animeSourceMapping = backupAnimeMaps.associate { it.sourceId to it.name }
        val backupMangaMaps = backup.backupSources
        mangaSourceMapping = backupMangaMaps.associate { it.sourceId to it.name }
        val backupNovelMaps = backup.backupNovelSources
        novelSourceMapping = backupNovelMaps.associate { it.sourceId to it.name }

        val shouldRestoreManga = options.libraryEntries && options.restoreManga
        val shouldRestoreAnime = options.libraryEntries && options.restoreAnime
        val shouldRestoreNovel = options.libraryEntries && options.restoreNovel
        val includeAllMediaTypes = !options.libraryEntries
        val shouldRestoreMangaCategories = options.categories && (includeAllMediaTypes || options.restoreManga)
        val shouldRestoreAnimeCategories = options.categories && (includeAllMediaTypes || options.restoreAnime)
        val shouldRestoreNovelCategories = options.categories && (includeAllMediaTypes || options.restoreNovel)

        // Stores are written to both the store fields and the legacy repo fields so an older build
        // can still read them; replaying both would insert every store twice.
        val animeExtensionStoreBackups =
            if (includeAllMediaTypes || options.restoreAnime) backup.backupAnimeExtensionStore else emptyList()
        val mangaExtensionStoreBackups =
            if (includeAllMediaTypes || options.restoreManga) backup.backupMangaExtensionStore else emptyList()
        val novelExtensionStoreBackups =
            if (includeAllMediaTypes || options.restoreNovel) backup.backupNovelExtensionStore else emptyList()
        val animeExtensionRepoBackups = if (includeAllMediaTypes || options.restoreAnime) {
            legacyExtensionRepoBackupsToRestore(backup.backupAnimeExtensionRepo, animeExtensionStoreBackups)
        } else {
            emptyList()
        }
        val mangaExtensionRepoBackups = if (includeAllMediaTypes || options.restoreManga) {
            legacyExtensionRepoBackupsToRestore(backup.backupMangaExtensionRepo, mangaExtensionStoreBackups)
        } else {
            emptyList()
        }
        val novelExtensionRepoBackups = if (includeAllMediaTypes || options.restoreNovel) {
            legacyExtensionRepoBackupsToRestore(backup.backupNovelExtensionRepo, novelExtensionStoreBackups)
        } else {
            emptyList()
        }

        if (options.libraryEntries) {
            if (options.restoreManga) {
                restoreAmount += backup.backupManga.size
                expect(TYPE_MANGA, backup.backupManga.size)
            }
            if (options.restoreAnime) {
                restoreAmount += backup.backupAnime.size
                expect(TYPE_ANIME, backup.backupAnime.size)
            }
            if (options.restoreNovel) {
                restoreAmount += backup.backupNovel.size
                expect(TYPE_NOVEL, backup.backupNovel.size)
            }
            if (options.restoreAnime) restoreAmount += backup.backupAnimeSeries.size
            if (options.restoreManga) restoreAmount += backup.backupMangaSeries.size
            if (options.restoreNovel) restoreAmount += backup.backupNovelSeries.size
        }
        if (options.categories) {
            if (shouldRestoreAnimeCategories) restoreAmount += 1
            if (shouldRestoreMangaCategories) restoreAmount += 1
            if (shouldRestoreNovelCategories) restoreAmount += 1
        }
        if (options.appSettings) {
            restoreAmount += 1
            if (backup.backupTranslationConfiguration != null) restoreAmount += 1
        }
        if (options.extensionRepoSettings) {
            restoreAmount += animeExtensionRepoBackups.size + animeExtensionStoreBackups.size
            restoreAmount += mangaExtensionRepoBackups.size + mangaExtensionStoreBackups.size
            restoreAmount += novelExtensionRepoBackups.size + novelExtensionStoreBackups.size
        }
        if (options.customButtons) {
            restoreAmount += 1
        }
        if (options.sourceSettings) {
            restoreAmount += 1
        }
        if (options.extensions) {
            restoreAmount += 1
        }

        coroutineScope {
            if (options.categories) {
                restoreCategories(
                    backupAnimeCategories = if (shouldRestoreAnimeCategories) {
                        backup.backupAnimeCategories
                    } else {
                        emptyList()
                    },
                    backupMangaCategories = if (shouldRestoreMangaCategories) backup.backupCategories else emptyList(),
                    backupNovelCategories = if (shouldRestoreNovelCategories) {
                        backup.backupNovelCategories
                    } else {
                        emptyList()
                    },
                    restoreAnimeCategories = shouldRestoreAnimeCategories,
                    restoreMangaCategories = shouldRestoreMangaCategories,
                    restoreNovelCategories = shouldRestoreNovelCategories,
                )
            }
            if (options.appSettings) {
                restoreAppPreferences(
                    preferences = backup.backupPreferences,
                    mangaCategories = backup.backupCategories.takeIf { shouldRestoreMangaCategories },
                    animeCategories = backup.backupAnimeCategories.takeIf { shouldRestoreAnimeCategories },
                    novelCategories = backup.backupNovelCategories.takeIf { shouldRestoreNovelCategories },
                )
            }
            if (options.sourceSettings) {
                restoreSourcePreferences(backup.backupSourcePreferences)
            }
            if (options.libraryEntries) {
                val libraryRestoreJobs = mutableListOf<kotlinx.coroutines.Job>()
                if (shouldRestoreAnime) {
                    libraryRestoreJobs += restoreAnime(
                        backup.backupAnime,
                        if (shouldRestoreAnimeCategories) backup.backupAnimeCategories else emptyList(),
                    )
                }
                if (shouldRestoreManga) {
                    libraryRestoreJobs += restoreManga(
                        backup.backupManga,
                        if (shouldRestoreMangaCategories) backup.backupCategories else emptyList(),
                    )
                }
                if (shouldRestoreNovel) {
                    libraryRestoreJobs += restoreNovel(
                        backup.backupNovel,
                        if (shouldRestoreNovelCategories) backup.backupNovelCategories else emptyList(),
                    )
                }
                libraryRestoreJobs.joinAll()
                if (shouldRestoreAnime) {
                    restoreAnimeSeries(backup.backupAnimeSeries)
                }
                if (shouldRestoreManga) {
                    restoreMangaSeries(backup.backupMangaSeries)
                }
                if (shouldRestoreNovel) {
                    restoreNovelSeries(backup.backupNovelSeries)
                }
            }
            if (options.extensionRepoSettings) {
                restoreExtensionStores(
                    animeExtensionStoreBackups,
                    mangaExtensionStoreBackups,
                    novelExtensionStoreBackups,
                )
                restoreExtensionRepos(
                    animeExtensionRepoBackups,
                    mangaExtensionRepoBackups,
                    novelExtensionRepoBackups,
                )
            }
            if (options.customButtons) {
                restoreCustomButtons(backup.backupCustomButton)
            }
            if (options.extensions) {
                restoreExtensions(backup.backupExtensions)
            }

            // Restore feeds (always if present in backup)
            if (backup.backupFeeds.isNotEmpty()) {
                feedRestorer.restoreFeeds(backup.backupFeeds)
            }

            // Restore reels favorites + creator follows when the user kept the options enabled
            if (options.reelsFavorites && backup.backupReelsFavorites.isNotEmpty()) {
                reelsFavoritesRestorer.restoreReelsFavorites(backup.backupReelsFavorites)
            }
            if (options.reelsFollows && backup.backupReelsFollows.isNotEmpty()) {
                reelsFollowsRestorer.restoreReelsFollows(backup.backupReelsFollows)
            }

            // Restore discovery «Для тебя» (hidden titles + tag blacklist + taste signals), idempotent merge
            if (
                options.discoveryData &&
                (
                    backup.backupDiscoveryHidden.isNotEmpty() ||
                        backup.backupDiscoveryBlacklistTags.isNotEmpty() ||
                        backup.backupDiscoverySignals.isNotEmpty() ||
                        backup.backupDiscoveryTitleMemory.isNotEmpty() ||
                        backup.backupDiscoveryTasteResetEpochs.isNotEmpty()
                    )
            ) {
                discoveryRestorer.restoreDiscovery(
                    hidden = backup.backupDiscoveryHidden,
                    tags = backup.backupDiscoveryBlacklistTags,
                    signals = backup.backupDiscoverySignals,
                    titleMemory = backup.backupDiscoveryTitleMemory,
                    tasteResetEpochs = backup.backupDiscoveryTasteResetEpochs,
                )
            }

            // Restore achievements if option enabled
            if (options.achievements || options.stats) {
                restoreAchievements(
                    achievements = if (options.achievements) backup.backupAchievements else emptyList(),
                    userProfile = backup.backupUserProfile.takeIf { options.achievements },
                    activityLog = if (options.achievements) backup.backupActivityLog else emptyList(),
                    stats = backup.backupStats.takeIf { options.stats },
                    memorial = backup.backupCrystalMemorial.takeIf { options.achievements },
                )
            }

            // TODO: optionally trigger online library + tracker update
        }
        // Await the entire scope first: restored preferences and stable novel identities must exist.
        if (options.appSettings) {
            restoreTranslationConfiguration(backup.backupTranslationConfiguration, options)
        }
        kotlin.coroutines.coroutineContext.ensureActive()
        val affected = buildSet {
            if (shouldRestoreAnime && backup.backupAnime.isNotEmpty()) add(DiscoveryMediaType.ANIME)
            if (shouldRestoreManga && backup.backupManga.isNotEmpty()) add(DiscoveryMediaType.MANGA)
            if (shouldRestoreNovel && backup.backupNovel.isNotEmpty()) add(DiscoveryMediaType.NOVEL)
            if (options.appSettings) {
                backup.backupPreferences.forEach { preference ->
                    val key = preference.key
                    if (eu.kanade.domain.discovery.service.DiscoveryPreferences.isRuntimeStateKey(key)) {
                        return@forEach
                    }
                    val perMedia = DiscoveryMediaType.entries.firstOrNull { type ->
                        key.endsWith("_" + type.key) && (
                            key.startsWith("discovery_source_") ||
                                key.startsWith("discovery_priority_genres_") ||
                                key.startsWith("discovery_required_genres_") ||
                                key.startsWith("discovery_ignored_genres_")
                            )
                    }
                    when {
                        perMedia != null -> add(perMedia)
                        key == "suggestions_use_mangaupdates_novel" -> {
                            add(DiscoveryMediaType.MANGA)
                            add(DiscoveryMediaType.NOVEL)
                        }
                        key == "suggestions_use_novelupdates" -> add(DiscoveryMediaType.NOVEL)
                        key == "suggestions_use_shikimori" ||
                            eu.kanade.domain.discovery.service.DiscoveryPreferences.isGenerationConfigKey(key) ->
                            addAll(DiscoveryMediaType.entries)
                    }
                }
            }
            if (options.extensions && backup.backupExtensions.isNotEmpty()) {
                addAll(DiscoveryMediaType.entries)
            }
            if (options.discoveryData) {
                backup.backupDiscoveryHidden.forEach { entry ->
                    DiscoveryMediaType.fromKey(entry.mediaType)?.let(::add)
                }
                backup.backupDiscoveryBlacklistTags.forEach { entry ->
                    DiscoveryMediaType.fromKey(entry.mediaType)?.let(::add)
                }
                backup.backupDiscoverySignals.forEach { entry ->
                    DiscoveryMediaType.fromKey(entry.mediaType)?.let(::add)
                }
                backup.backupDiscoveryTitleMemory.forEach { entry ->
                    DiscoveryMediaType.fromKey(entry.mediaType)?.let(::add)
                }
                backup.backupDiscoveryTasteResetEpochs.forEach { entry ->
                    DiscoveryMediaType.fromKey(entry.mediaType)?.let(::add)
                }
            }
        }
        if (affected.isNotEmpty()) afterRestoreDiscovery(affected)
    }

    private suspend fun restoreCategories(
        backupAnimeCategories: List<BackupCategory>,
        backupMangaCategories: List<BackupCategory>,
        backupNovelCategories: List<BackupCategory>,
        restoreAnimeCategories: Boolean,
        restoreMangaCategories: Boolean,
        restoreNovelCategories: Boolean,
    ) {
        kotlin.coroutines.coroutineContext.ensureActive()
        if (restoreAnimeCategories) {
            if (backupAnimeCategories.isNotEmpty()) {
                animeCategoriesRestorer(backupAnimeCategories)
            }
            notifyRestoreProgressSafely(
                context.stringResource(MR.strings.categories),
                advanceProgress(),
                restoreAmount,
            )
        }
        if (restoreMangaCategories) {
            if (backupMangaCategories.isNotEmpty()) {
                mangaCategoriesRestorer(backupMangaCategories)
            }
            notifyRestoreProgressSafely(
                context.stringResource(MR.strings.categories),
                advanceProgress(),
                restoreAmount,
            )
        }
        if (restoreNovelCategories) {
            if (backupNovelCategories.isNotEmpty()) {
                novelCategoriesRestorer(backupNovelCategories)
            }
            notifyRestoreProgressSafely(
                context.stringResource(MR.strings.categories),
                advanceProgress(),
                restoreAmount,
            )
        }
    }

    private fun CoroutineScope.restoreAnime(
        backupAnimes: List<BackupAnime>,
        backupAnimeCategories: List<BackupCategory>,
    ) = launch {
        val seasonsByParentId = backupAnimes
            .filter { it.parentId != null }
            .groupBy { it.parentId!! }
        val orderedAnimes = animeRestorer.sortByNew(backupAnimes)
            .sortedBy { it.parentId != null }
        val restoredIdByBackupId = mutableMapOf<Long, Long>()

        orderedAnimes.forEach {
            ensureActive()

            val seasons = it.id?.let(seasonsByParentId::get).orEmpty()
            val resolvedParentId = it.parentId?.let(restoredIdByBackupId::get)
            try {
                val restoredId = animeRestorer.restore(it, backupAnimeCategories, seasons, resolvedParentId)
                it.id?.let { oldId -> restoredIdByBackupId[oldId] = restoredId }
                markRestored(TYPE_ANIME)
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                markFailed(TYPE_ANIME)
                val sourceName = animeSourceMapping[it.source] ?: it.source.toString()
                errors.add(Date() to "${it.title} [$sourceName]: ${e.message}")
            }

            notifyRestoreProgressSafely(it.title, advanceProgress(), restoreAmount)
        }
    }

    private fun CoroutineScope.restoreManga(
        backupMangas: List<BackupManga>,
        backupMangaCategories: List<BackupCategory>,
    ) = launch {
        mangaRestorer.sortByNew(backupMangas)
            .forEach {
                ensureActive()

                try {
                    mangaRestorer.restore(it, backupMangaCategories)
                    markRestored(TYPE_MANGA)
                } catch (e: Exception) {
                    if (e is CancellationException) throw e
                    markFailed(TYPE_MANGA)
                    val sourceName = mangaSourceMapping[it.source] ?: it.source.toString()
                    errors.add(Date() to "${it.title} [$sourceName]: ${e.message}")
                }

                notifyRestoreProgressSafely(it.title, advanceProgress(), restoreAmount)
            }
    }

    private fun CoroutineScope.restoreNovel(
        backupNovels: List<BackupNovel>,
        backupNovelCategories: List<BackupCategory>,
    ) = launch {
        novelRestorer.sortByNew(backupNovels)
            .forEach {
                ensureActive()

                try {
                    novelRestorer.restore(it, backupNovelCategories)
                    markRestored(TYPE_NOVEL)
                } catch (e: Exception) {
                    if (e is CancellationException) throw e
                    markFailed(TYPE_NOVEL)
                    val sourceName = novelSourceMapping[it.source] ?: it.source.toString()
                    errors.add(Date() to "${it.title} [$sourceName]: ${e.message}")
                }

                notifyRestoreProgressSafely(it.title, advanceProgress(), restoreAmount)
            }
    }

    private suspend fun restoreAnimeSeries(
        backupSeries: List<eu.kanade.tachiyomi.data.backup.models.BackupAnimeSeries>,
    ) {
        backupSeries.forEach {
            kotlin.coroutines.coroutineContext.ensureActive()
            try {
                animeSeriesRestorer.restore(listOf(it))
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                errors.add(
                    Date() to "Anime series '${it.title}': ${e.message}",
                )
            }
            notifyRestoreProgressSafely(it.title, advanceProgress(), restoreAmount)
        }
    }

    private suspend fun restoreMangaSeries(
        backupSeries: List<eu.kanade.tachiyomi.data.backup.models.BackupMangaSeries>,
    ) {
        backupSeries.forEach {
            kotlin.coroutines.coroutineContext.ensureActive()
            try {
                mangaSeriesRestorer.restore(listOf(it))
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                errors.add(
                    Date() to "Manga series '${it.title}': ${e.message}",
                )
            }
            notifyRestoreProgressSafely(it.title, advanceProgress(), restoreAmount)
        }
    }

    private suspend fun restoreNovelSeries(
        backupSeries: List<eu.kanade.tachiyomi.data.backup.models.BackupNovelSeries>,
    ) {
        backupSeries.forEach {
            kotlin.coroutines.coroutineContext.ensureActive()
            try {
                novelSeriesRestorer.restore(listOf(it))
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                errors.add(
                    Date() to "Novel series '${it.title}': ${e.message}",
                )
            }
            notifyRestoreProgressSafely(it.title, advanceProgress(), restoreAmount)
        }
    }

    private suspend fun restoreTranslationConfiguration(
        backup: BackupTranslationConfiguration?,
        options: RestoreOptions,
    ) {
        try {
            val result = translationConfigurationRestorer.restore(backup, options) ?: return
            if (result.configurationFailed) {
                errors.add(Date() to "AI translator: configuration could not be restored")
            }
            if (result.unresolvedNovelAssignments > 0) {
                errors.add(
                    Date() to "AI translator: " + result.unresolvedNovelAssignments +
                        " novel assignment(s) had no matching source and URL",
                )
            }
            if (result.missingCredentials > 0) {
                errors.add(
                    Date() to "AI translator: " + result.missingCredentials +
                        " credential(s) are missing; re-enter keys in Connections",
                )
            }
            val inaccessible = result.unavailableCredentials + result.corruptCredentials
            if (inaccessible > 0) {
                errors.add(Date() to "AI translator: " + inaccessible + " credential(s) are unavailable or corrupt")
            }
            result.legacyMigration?.takeIf { it.status != LegacyMigrationStatus.COMPLETE }?.let {
                errors.add(Date() to "AI translator: restored legacy credentials require attention (" + it.status + ")")
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            // No imported JSON, URL, key value or platform exception is echoed into the user log.
            errors.add(Date() to "AI translator: configuration could not be restored")
        }
        if (backup != null) {
            notifyRestoreProgressSafely(
                context.stringResource(MR.strings.app_settings),
                advanceProgress(),
                restoreAmount,
            )
        }
    }

    private fun CoroutineScope.restoreAppPreferences(
        preferences: List<BackupPreference>,
        mangaCategories: List<BackupCategory>?,
        animeCategories: List<BackupCategory>?,
        novelCategories: List<BackupCategory>?,
    ) = launch {
        ensureActive()
        preferenceRestorer.restoreApp(
            preferences = preferences,
            backupCategories = mangaCategories,
            backupAnimeCategories = animeCategories,
            backupNovelCategories = novelCategories,
        )

        notifyRestoreProgressSafely(
            context.stringResource(MR.strings.app_settings),
            advanceProgress(),
            restoreAmount,
        )
    }

    private fun CoroutineScope.restoreSourcePreferences(preferences: List<BackupSourcePreferences>) = launch {
        ensureActive()
        preferenceRestorer.restoreSource(preferences)

        notifyRestoreProgressSafely(
            context.stringResource(MR.strings.source_settings),
            advanceProgress(),
            restoreAmount,
        )
    }

    private fun CoroutineScope.restoreExtensionRepos(
        backupAnimeExtensionRepo: List<BackupExtensionRepos>,
        backupMangaExtensionRepo: List<BackupExtensionRepos>,
        backupNovelExtensionRepo: List<BackupExtensionRepos>,
    ) = launch {
        backupAnimeExtensionRepo
            .forEach {
                ensureActive()

                try {
                    animeExtensionRepoRestorer(it)
                } catch (e: Exception) {
                    if (e is CancellationException) throw e
                    errors.add(
                        Date() to "Error Adding Anime Repo: ${it.name} : ${e.message}",
                    )
                }

                notifyRestoreProgressSafely(
                    context.stringResource(MR.strings.extensionRepo_settings),
                    advanceProgress(),
                    restoreAmount,
                )
            }

        backupMangaExtensionRepo
            .forEach {
                ensureActive()

                try {
                    mangaExtensionRepoRestorer(it)
                } catch (e: Exception) {
                    if (e is CancellationException) throw e
                    errors.add(
                        Date() to "Error Adding Manga Repo: ${it.name} : ${e.message}",
                    )
                }

                notifyRestoreProgressSafely(
                    context.stringResource(MR.strings.extensionRepo_settings),
                    advanceProgress(),
                    restoreAmount,
                )
            }

        backupNovelExtensionRepo
            .forEach {
                ensureActive()

                try {
                    novelExtensionRepoRestorer(it)
                } catch (e: Exception) {
                    if (e is CancellationException) throw e
                    errors.add(
                        Date() to "Error Adding Novel Repo: ${it.name} : ${e.message}",
                    )
                }

                notifyRestoreProgressSafely(
                    context.stringResource(MR.strings.extensionRepo_settings),
                    advanceProgress(),
                    restoreAmount,
                )
            }
    }

    private fun CoroutineScope.restoreExtensionStores(
        backupAnimeExtensionStore: List<BackupExtensionStore>,
        backupMangaExtensionStore: List<BackupExtensionStore>,
        backupNovelExtensionStore: List<BackupExtensionStore>,
    ) = launch {
        backupAnimeExtensionStore
            .forEach {
                ensureActive()

                try {
                    animeExtensionStoreRestorer(it)
                } catch (e: Exception) {
                    if (e is CancellationException) throw e
                    errors.add(
                        Date() to "Error Adding Anime Store: ${it.name} : ${e.message}",
                    )
                }

                notifyRestoreProgressSafely(
                    context.stringResource(MR.strings.extensionRepo_settings),
                    advanceProgress(),
                    restoreAmount,
                )
            }

        backupMangaExtensionStore
            .forEach {
                ensureActive()

                try {
                    mangaExtensionStoreRestorer(it)
                } catch (e: Exception) {
                    if (e is CancellationException) throw e
                    errors.add(
                        Date() to "Error Adding Manga Store: ${it.name} : ${e.message}",
                    )
                }

                notifyRestoreProgressSafely(
                    context.stringResource(MR.strings.extensionRepo_settings),
                    advanceProgress(),
                    restoreAmount,
                )
            }

        backupNovelExtensionStore
            .forEach {
                ensureActive()

                try {
                    novelExtensionStoreRestorer(it)
                } catch (e: Exception) {
                    if (e is CancellationException) throw e
                    errors.add(
                        Date() to "Error Adding Novel Store: ${it.name} : ${e.message}",
                    )
                }

                notifyRestoreProgressSafely(
                    context.stringResource(MR.strings.extensionRepo_settings),
                    advanceProgress(),
                    restoreAmount,
                )
            }
    }

    private fun CoroutineScope.restoreCustomButtons(customButtons: List<BackupCustomButtons>) = launch {
        ensureActive()
        customButtonRestorer(customButtons)

        notifyRestoreProgressSafely(
            context.stringResource(AYMR.strings.custom_button_settings),
            advanceProgress(),
            restoreAmount,
        )
    }

    private fun CoroutineScope.restoreExtensions(extensions: List<BackupExtension>) = launch {
        ensureActive()
        extensionsRestorer.restoreExtensions(extensions)

        notifyRestoreProgressSafely(
            context.stringResource(MR.strings.source_settings),
            advanceProgress(),
            restoreAmount,
        )
    }

    private fun CoroutineScope.restoreAchievements(
        achievements: List<eu.kanade.tachiyomi.data.backup.models.BackupAchievement>,
        userProfile: eu.kanade.tachiyomi.data.backup.models.BackupUserProfile?,
        activityLog: List<eu.kanade.tachiyomi.data.backup.models.BackupDayActivity>,
        stats: eu.kanade.tachiyomi.data.backup.models.BackupStats?,
        memorial: eu.kanade.tachiyomi.data.backup.models.BackupCrystalMemorial?,
    ) = launch {
        ensureActive()
        try {
            achievementRestorer.restoreAchievements(achievements, userProfile, activityLog, stats, memorial)
        } catch (e: tachiyomi.domain.easteregg.crystal.CrystalMemorialRestoreException) {
            errors.add(Date() to (e.message ?: "Invalid Crystal memorial backup"))
        }
    }

    private fun writeErrorLog(): File {
        try {
            if (errors.isNotEmpty()) {
                val file = context.createFileInCacheDir("aniyomi_restore_error.txt")
                val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.getDefault())

                file.bufferedWriter().use { out ->
                    errors.forEach { (date, message) ->
                        out.write("[${sdf.format(date)}] $message\n")
                    }
                }
                return file
            }
        } catch (e: Exception) {
            // Empty
        }
        return File("")
    }
}

/**
 * Which legacy repo entries of a backup still have to be replayed.
 *
 * A backup carries the same stores twice: under the store fields, and under the legacy repo fields
 * so an older build can still read them. Replaying both inserts every store a second time under a
 * fabricated `<base>/repo.json` index url, and makes both restorers report a signing-key clash.
 */
internal fun legacyExtensionRepoBackupsToRestore(
    repoBackups: List<BackupExtensionRepos>,
    storeBackups: List<BackupExtensionStore>,
): List<BackupExtensionRepos> {
    return if (storeBackups.isEmpty()) repoBackups else emptyList()
}

/** Settles current ownership after the entire restore scope, without pretending an Android installer has finished. */
internal suspend fun settleRestoredDiscovery(
    context: Context,
    mediaTypes: Set<DiscoveryMediaType>,
    preferences: DiscoveryPreferences = Injekt.get(),
    sourcePolicies: DiscoverySourcePolicyProvider = Injekt.get(),
    reschedule: () -> Unit = { DiscoveryUpdateJob.setupTask(context) },
    refresh: (DiscoveryMediaType) -> Unit = { DiscoveryUpdateJob.refreshConfiguration(context, it) },
) {
    if (mediaTypes.isEmpty()) return
    kotlin.coroutines.coroutineContext.ensureActive()
    reschedule()
    for (media in mediaTypes) {
        kotlin.coroutines.coroutineContext.ensureActive()
        val policy = sourcePolicies.current(media)
        if (policy.inventoryComplete) reconcileDiscoverySourcePreferences(preferences, media, policy.pluginMembers.keys)
        refresh(media)
    }
}
