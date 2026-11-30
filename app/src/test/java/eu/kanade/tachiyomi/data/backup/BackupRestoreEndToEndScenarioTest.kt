package eu.kanade.tachiyomi.data.backup

import android.app.Application
import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import `data`.Chapters
import `data`.History
import `data`.Mangas
import dataanime.Animehistory
import dataanime.Animes
import dataanime.Episodes
import dataanime.Reels_album_watched
import dataanime.Reels_albums
import dataanime.Reels_favorites
import dataanime.Reels_follows
import dataanime.Reels_hidden
import dataanime.Reels_watch_history
import datanovel.Novel_chapters
import datanovel.Novel_history
import datanovel.Novels
import eu.kanade.domain.entries.anime.interactor.UpdateAnime
import eu.kanade.domain.entries.manga.interactor.UpdateManga
import eu.kanade.domain.entries.novel.interactor.UpdateNovel
import eu.kanade.tachiyomi.core.security.SecurityPreferences
import eu.kanade.tachiyomi.data.backup.create.BackupCreateJob
import eu.kanade.tachiyomi.data.backup.create.BackupCreator
import eu.kanade.tachiyomi.data.backup.create.BackupOptions
import eu.kanade.tachiyomi.data.backup.create.creators.AnimeBackupCreator
import eu.kanade.tachiyomi.data.backup.create.creators.AnimeCategoriesBackupCreator
import eu.kanade.tachiyomi.data.backup.create.creators.MangaBackupCreator
import eu.kanade.tachiyomi.data.backup.create.creators.MangaCategoriesBackupCreator
import eu.kanade.tachiyomi.data.backup.create.creators.NovelBackupCreator
import eu.kanade.tachiyomi.data.backup.create.creators.NovelCategoriesBackupCreator
import eu.kanade.tachiyomi.data.backup.create.creators.PreferenceBackupCreator
import eu.kanade.tachiyomi.data.backup.models.Backup
import eu.kanade.tachiyomi.data.backup.models.BackupAchievement
import eu.kanade.tachiyomi.data.backup.models.BackupAnime
import eu.kanade.tachiyomi.data.backup.models.BackupAnimeHistory
import eu.kanade.tachiyomi.data.backup.models.BackupCategory
import eu.kanade.tachiyomi.data.backup.models.BackupChapter
import eu.kanade.tachiyomi.data.backup.models.BackupDayActivity
import eu.kanade.tachiyomi.data.backup.models.BackupDiscoveryHidden
import eu.kanade.tachiyomi.data.backup.models.BackupDiscoveryTag
import eu.kanade.tachiyomi.data.backup.models.BackupEpisode
import eu.kanade.tachiyomi.data.backup.models.BackupExtensionStore
import eu.kanade.tachiyomi.data.backup.models.BackupHistory
import eu.kanade.tachiyomi.data.backup.models.BackupManga
import eu.kanade.tachiyomi.data.backup.models.BackupNovel
import eu.kanade.tachiyomi.data.backup.models.BackupNovelBookState
import eu.kanade.tachiyomi.data.backup.models.BackupNovelHighlight
import eu.kanade.tachiyomi.data.backup.models.BackupPreference
import eu.kanade.tachiyomi.data.backup.models.BackupReelsFavorite
import eu.kanade.tachiyomi.data.backup.models.BackupReelsFollow
import eu.kanade.tachiyomi.data.backup.models.BackupStats
import eu.kanade.tachiyomi.data.backup.models.BackupUserProfile
import eu.kanade.tachiyomi.data.backup.models.BooleanPreferenceValue
import eu.kanade.tachiyomi.data.backup.restore.BackupRestorer
import eu.kanade.tachiyomi.data.backup.restore.RestoreOptions
import eu.kanade.tachiyomi.data.backup.restore.restorers.AchievementRestorer
import eu.kanade.tachiyomi.data.backup.restore.restorers.AnimeCategoriesRestorer
import eu.kanade.tachiyomi.data.backup.restore.restorers.AnimeExtensionStoreRestorer
import eu.kanade.tachiyomi.data.backup.restore.restorers.AnimeRestorer
import eu.kanade.tachiyomi.data.backup.restore.restorers.DiscoveryRestorer
import eu.kanade.tachiyomi.data.backup.restore.restorers.MangaCategoriesRestorer
import eu.kanade.tachiyomi.data.backup.restore.restorers.MangaExtensionStoreRestorer
import eu.kanade.tachiyomi.data.backup.restore.restorers.MangaRestorer
import eu.kanade.tachiyomi.data.backup.restore.restorers.NovelCategoriesRestorer
import eu.kanade.tachiyomi.data.backup.restore.restorers.NovelExtensionStoreRestorer
import eu.kanade.tachiyomi.data.backup.restore.restorers.NovelRestorer
import eu.kanade.tachiyomi.data.backup.restore.restorers.PreferenceRestorer
import eu.kanade.tachiyomi.data.backup.restore.restorers.ReelsFavoritesRestorer
import eu.kanade.tachiyomi.data.backup.restore.restorers.ReelsFollowsRestorer
import eu.kanade.tachiyomi.data.library.anime.AnimeLibraryUpdateJob
import eu.kanade.tachiyomi.data.library.manga.MangaLibraryUpdateJob
import eu.kanade.tachiyomi.data.library.novel.NovelLibraryUpdateJob
import eu.kanade.tachiyomi.source.model.UpdateStrategy
import eu.kanade.tachiyomi.test.PersistingPreferenceStore
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.mockk.every
import io.mockk.justRun
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.mockkStatic
import io.mockk.unmockkObject
import io.mockk.unmockkStatic
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.protobuf.ProtoBuf
import mihon.data.repository.anime.AnimeExtensionStoreRepositoryImpl
import mihon.data.repository.manga.MangaExtensionStoreRepositoryImpl
import mihon.data.repository.novel.NovelExtensionStoreRepositoryImpl
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import tachiyomi.core.common.i18n.pluralStringResource
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.data.AnimeUpdateStrategyColumnAdapter
import tachiyomi.data.Database
import tachiyomi.data.DateColumnAdapter
import tachiyomi.data.FetchTypeColumnAdapter
import tachiyomi.data.MangaUpdateStrategyColumnAdapter
import tachiyomi.data.MemoColumnAdapter
import tachiyomi.data.StringListColumnAdapter
import tachiyomi.data.achievement.ActivityDataRepositoryImpl
import tachiyomi.data.achievement.UnlockableManager
import tachiyomi.data.achievement.UserProfileManager
import tachiyomi.data.achievement.UserProfileRepositoryImpl
import tachiyomi.data.achievement.database.AchievementsDatabase
import tachiyomi.data.achievement.repository.AchievementRepositoryImpl
import tachiyomi.data.book.novel.NovelBookStateRepositoryImpl
import tachiyomi.data.category.anime.AnimeCategoryRepositoryImpl
import tachiyomi.data.category.manga.MangaCategoryRepositoryImpl
import tachiyomi.data.category.novel.NovelCategoryRepositoryImpl
import tachiyomi.data.discovery.DiscoveryKnownTitlesProviderImpl
import tachiyomi.data.discovery.DiscoveryRepositoryImpl
import tachiyomi.data.easteregg.crystal.CrystalMemorialRepositoryImpl
import tachiyomi.data.entries.anime.AnimeRepositoryImpl
import tachiyomi.data.entries.manga.MangaRepositoryImpl
import tachiyomi.data.entries.novel.NovelRepositoryImpl
import tachiyomi.data.handlers.anime.AndroidAnimeDatabaseHandler
import tachiyomi.data.handlers.manga.AndroidMangaDatabaseHandler
import tachiyomi.data.handlers.novel.AndroidNovelDatabaseHandler
import tachiyomi.data.items.chapter.ChapterRepositoryImpl
import tachiyomi.data.items.episode.EpisodeRepositoryImpl
import tachiyomi.data.items.novelchapter.NovelChapterRepositoryImpl
import tachiyomi.data.reels.anime.ReelsFavoriteRepositoryImpl
import tachiyomi.data.reels.anime.ReelsFollowRepositoryImpl
import tachiyomi.data.track.anime.AnimeTrackRepositoryImpl
import tachiyomi.data.track.manga.MangaTrackRepositoryImpl
import tachiyomi.domain.achievement.model.ActivityType
import tachiyomi.domain.achievement.model.DayActivity
import tachiyomi.domain.backup.service.BackupPreferences
import tachiyomi.domain.book.novel.interactor.GetNovelBookState
import tachiyomi.domain.book.novel.interactor.UpsertNovelBookState
import tachiyomi.domain.category.anime.interactor.GetAnimeCategories
import tachiyomi.domain.category.manga.interactor.GetMangaCategories
import tachiyomi.domain.category.novel.interactor.GetNovelCategories
import tachiyomi.domain.discovery.model.DiscoveryMediaType
import tachiyomi.domain.discovery.model.DiscoverySuggestion
import tachiyomi.domain.discovery.repository.DiscoveryCandidateValidator
import tachiyomi.domain.entries.anime.interactor.AnimeFetchInterval
import tachiyomi.domain.entries.anime.interactor.GetAnimeByUrlAndSourceId
import tachiyomi.domain.entries.anime.interactor.GetAnimeFavorites
import tachiyomi.domain.entries.manga.interactor.GetMangaByUrlAndSourceId
import tachiyomi.domain.entries.manga.interactor.GetMangaFavorites
import tachiyomi.domain.entries.manga.interactor.MangaFetchInterval
import tachiyomi.domain.entries.novel.interactor.GetNovelByUrlAndSourceId
import tachiyomi.domain.entries.novel.interactor.NovelFetchInterval
import tachiyomi.domain.items.chapter.interactor.GetChaptersByMangaId
import tachiyomi.domain.items.episode.interactor.GetEpisodesByAnimeId
import tachiyomi.domain.items.novelchapter.interactor.GetNovelChapters
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.track.anime.interactor.GetAnimeTracks
import tachiyomi.domain.track.anime.interactor.InsertAnimeTrack
import tachiyomi.domain.track.manga.interactor.GetMangaTracks
import tachiyomi.domain.track.manga.interactor.InsertMangaTrack
import tachiyomi.mi.data.AnimeDatabase
import tachiyomi.novel.data.NovelDatabase
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.addSingleton
import uy.kohesive.injekt.api.fullType
import java.io.File
import java.time.LocalDate
import java.util.Date
import java.util.concurrent.atomic.AtomicLong
import tachiyomi.db.achievement.AchievementsDatabase as SqlDelightAchievementsDatabase

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30], application = Application::class)
class BackupRestoreEndToEndScenarioTest {

    private lateinit var context: Context
    private lateinit var preferenceStore: PersistingPreferenceStore

    private lateinit var mangaDriver: JdbcSqliteDriver
    private lateinit var animeDriver: JdbcSqliteDriver
    private lateinit var novelDriver: JdbcSqliteDriver
    private lateinit var achievementsDriver: JdbcSqliteDriver

    private lateinit var mangaDb: Database
    private lateinit var animeDb: AnimeDatabase
    private lateinit var novelDb: NovelDatabase
    private lateinit var achievementsDb: AchievementsDatabase

    private lateinit var mangaHandler: AndroidMangaDatabaseHandler
    private lateinit var animeHandler: AndroidAnimeDatabaseHandler
    private lateinit var novelHandler: AndroidNovelDatabaseHandler

    private lateinit var mangaRepository: MangaRepositoryImpl
    private lateinit var animeRepository: AnimeRepositoryImpl
    private lateinit var novelRepository: NovelRepositoryImpl

    private lateinit var discoveryRepository: DiscoveryRepositoryImpl

    private lateinit var achievementRepository: AchievementRepositoryImpl
    private lateinit var activityDataRepository: ActivityDataRepositoryImpl
    private lateinit var userProfileRepository: UserProfileRepositoryImpl
    private lateinit var userProfileManager: UserProfileManager
    private lateinit var unlockableManager: UnlockableManager
    private lateinit var memorialRepository: CrystalMemorialRepositoryImpl

    private lateinit var reelsFavoriteRepository: ReelsFavoriteRepositoryImpl
    private lateinit var reelsFollowRepository: ReelsFollowRepositoryImpl

    private lateinit var mangaExtensionStoreRepository: MangaExtensionStoreRepositoryImpl
    private lateinit var animeExtensionStoreRepository: AnimeExtensionStoreRepositoryImpl
    private lateinit var novelExtensionStoreRepository: NovelExtensionStoreRepositoryImpl

    @Before
    fun setup() {
        Class.forName("org.sqlite.JDBC")
        mockkStatic(BitmapFactory::class)
        every { BitmapFactory.decodeResource(any(), any()) } returns null
        mockkStatic("tachiyomi.core.common.i18n.LocalizeKt")
        every { any<Context>().stringResource(any()) } returns "test"
        every { any<Context>().stringResource(any(), *anyVararg()) } returns "test"
        every { any<Context>().pluralStringResource(any(), any()) } returns "test"
        every { any<Context>().pluralStringResource(any(), any(), *anyVararg()) } returns "test"

        context = ApplicationProvider.getApplicationContext()
        preferenceStore = PersistingPreferenceStore()

        Injekt.addSingleton(fullType<SecurityPreferences>(), SecurityPreferences(preferenceStore))

        mockkObject(
            BackupDiagnosticLog,
            AnimeLibraryUpdateJob.Companion,
            MangaLibraryUpdateJob.Companion,
            NovelLibraryUpdateJob.Companion,
            BackupCreateJob.Companion,
        )
        justRun { BackupDiagnosticLog.log(any(), any(), any()) }
        justRun { BackupDiagnosticLog.logError(any(), any(), any(), any()) }
        justRun { AnimeLibraryUpdateJob.setupTask(any()) }
        justRun { MangaLibraryUpdateJob.setupTask(any()) }
        justRun { NovelLibraryUpdateJob.setupTask(any()) }
        justRun { BackupCreateJob.setupTask(any()) }

        mangaDriver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        Database.Schema.create(mangaDriver)
        mangaDb = Database(
            driver = mangaDriver,
            historyAdapter = History.Adapter(last_readAdapter = DateColumnAdapter),
            chaptersAdapter = Chapters.Adapter(memoAdapter = MemoColumnAdapter),
            mangasAdapter = Mangas.Adapter(
                memoAdapter = MemoColumnAdapter,
                genreAdapter = StringListColumnAdapter,
                custom_genreAdapter = StringListColumnAdapter,
                update_strategyAdapter = MangaUpdateStrategyColumnAdapter,
            ),
        )

        animeDriver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        AnimeDatabase.Schema.create(animeDriver)
        animeDb = AnimeDatabase(
            driver = animeDriver,
            animehistoryAdapter = Animehistory.Adapter(last_seenAdapter = DateColumnAdapter),
            episodesAdapter = Episodes.Adapter(memoAdapter = MemoColumnAdapter),
            animesAdapter = Animes.Adapter(
                memoAdapter = MemoColumnAdapter,
                genreAdapter = StringListColumnAdapter,
                custom_genreAdapter = StringListColumnAdapter,
                update_strategyAdapter = AnimeUpdateStrategyColumnAdapter,
                fetch_typeAdapter = FetchTypeColumnAdapter,
            ),
            reels_favoritesAdapter = Reels_favorites.Adapter(added_atAdapter = DateColumnAdapter),
            reels_followsAdapter = Reels_follows.Adapter(added_atAdapter = DateColumnAdapter),
            reels_watch_historyAdapter = Reels_watch_history.Adapter(watched_atAdapter = DateColumnAdapter),
            reels_hiddenAdapter = Reels_hidden.Adapter(hidden_atAdapter = DateColumnAdapter),
            reels_albumsAdapter = Reels_albums.Adapter(added_atAdapter = DateColumnAdapter),
            reels_album_watchedAdapter = Reels_album_watched.Adapter(marked_atAdapter = DateColumnAdapter),
            reels_consumptionAdapter = dataanime.Reels_consumption.Adapter(
                watched_qualified_atAdapter = DateColumnAdapter,
                skipped_forward_atAdapter = DateColumnAdapter,
                last_action_atAdapter = DateColumnAdapter,
            ),
            reels_candidateAdapter = dataanime.Reels_candidate.Adapter(
                discovered_atAdapter = DateColumnAdapter,
                last_validated_atAdapter = DateColumnAdapter,
                retry_afterAdapter = DateColumnAdapter,
            ),
        )

        novelDriver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        NovelDatabase.Schema.create(novelDriver)
        novelDb = NovelDatabase(
            driver = novelDriver,
            novel_historyAdapter = Novel_history.Adapter(last_readAdapter = DateColumnAdapter),
            novel_chaptersAdapter = Novel_chapters.Adapter(memoAdapter = MemoColumnAdapter),
            novelsAdapter = Novels.Adapter(
                memoAdapter = MemoColumnAdapter,
                genreAdapter = StringListColumnAdapter,
                custom_genreAdapter = StringListColumnAdapter,
                update_strategyAdapter = MangaUpdateStrategyColumnAdapter,
            ),
        )

        achievementsDriver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        SqlDelightAchievementsDatabase.Schema.create(achievementsDriver)
        achievementsDb = AchievementsDatabase(achievementsDriver)

        val txDispatcher = Dispatchers.IO.limitedParallelism(1)
        mangaHandler = AndroidMangaDatabaseHandler(
            db = mangaDb,
            driver = mangaDriver,
            queryDispatcher = Dispatchers.IO,
            transactionDispatcher = txDispatcher,
        )
        animeHandler = AndroidAnimeDatabaseHandler(
            db = animeDb,
            driver = animeDriver,
            queryDispatcher = Dispatchers.IO,
            transactionDispatcher = txDispatcher,
        )
        novelHandler = AndroidNovelDatabaseHandler(
            db = novelDb,
            driver = novelDriver,
            queryDispatcher = Dispatchers.IO,
            transactionDispatcher = txDispatcher,
        )

        mangaRepository = MangaRepositoryImpl(mangaHandler, mockk(relaxed = true))
        animeRepository = AnimeRepositoryImpl(animeHandler, mockk(relaxed = true))
        novelRepository = NovelRepositoryImpl(novelHandler, mockk(relaxed = true))

        val knownTitlesProvider = DiscoveryKnownTitlesProviderImpl(mangaHandler, animeHandler, novelHandler)
        discoveryRepository = DiscoveryRepositoryImpl(
            handler = mangaHandler,
            knownTitlesProvider = knownTitlesProvider,
            candidateValidator = object : DiscoveryCandidateValidator {
                override fun isAllowed(candidate: DiscoverySuggestion, liveBlacklistedTags: Set<String>): Boolean = true
            },
        )

        achievementRepository = AchievementRepositoryImpl(achievementsDb)
        activityDataRepository = ActivityDataRepositoryImpl(achievementsDb)
        userProfileRepository = UserProfileRepositoryImpl(achievementsDb)
        userProfileManager = UserProfileManager(userProfileRepository)
        val treasuryPrefs = context.getSharedPreferences("e2e_treasury_prefs", Context.MODE_PRIVATE)
        treasuryPrefs.edit().clear().commit()
        unlockableManager = UnlockableManager(treasuryPrefs, userProfileManager)
        memorialRepository = CrystalMemorialRepositoryImpl(
            database = achievementsDb,
            synchronizeCosmetics = { granted ->
                tachiyomi.domain.easteregg.crystal.CrystalMemorialIds.REWARDS.forEach { id ->
                    if (granted) unlockableManager.setUnlockableUnlocked(id) else unlockableManager.removeUnlockable(id)
                }
            },
        )

        reelsFavoriteRepository = ReelsFavoriteRepositoryImpl(animeHandler)
        reelsFollowRepository = ReelsFollowRepositoryImpl(animeHandler)

        mangaExtensionStoreRepository =
            MangaExtensionStoreRepositoryImpl(mangaHandler, mockk(relaxed = true), preferenceStore)
        animeExtensionStoreRepository =
            AnimeExtensionStoreRepositoryImpl(animeHandler, mockk(relaxed = true), preferenceStore)
        novelExtensionStoreRepository =
            NovelExtensionStoreRepositoryImpl(novelHandler, mockk(relaxed = true), preferenceStore)
    }

    @After
    fun tearDown() {
        unmockkStatic(BitmapFactory::class)
        unmockkStatic("tachiyomi.core.common.i18n.LocalizeKt")
        unmockkObject(
            BackupDiagnosticLog,
            AnimeLibraryUpdateJob.Companion,
            MangaLibraryUpdateJob.Companion,
            NovelLibraryUpdateJob.Companion,
            BackupCreateJob.Companion,
        )
        mangaDriver.close()
        animeDriver.close()
        novelDriver.close()
        achievementsDriver.close()
    }

    private fun createRestorer(
        payload: Backup? = null,
        notifier: BackupNotifier = mockk(relaxed = true),
        origin: BackupOrigin = BackupOrigin.TADAMI,
    ): BackupRestorer {
        val mangaCategoryRepo = MangaCategoryRepositoryImpl(mangaHandler)
        val animeCategoryRepo = AnimeCategoryRepositoryImpl(animeHandler)
        val novelCategoryRepo = NovelCategoryRepositoryImpl(novelHandler)
        val getMangaCategories = GetMangaCategories(mangaCategoryRepo)
        val getAnimeCategories = GetAnimeCategories(animeCategoryRepo)
        val getNovelCategories = GetNovelCategories(novelCategoryRepo)

        val chapterRepo = ChapterRepositoryImpl(mangaHandler)
        val episodeRepo = EpisodeRepositoryImpl(animeHandler)
        val novelChapterRepo = NovelChapterRepositoryImpl(novelHandler)
        val getChaptersByMangaId = GetChaptersByMangaId(chapterRepo)
        val getEpisodesByAnimeId = GetEpisodesByAnimeId(episodeRepo)
        val getNovelChapters = GetNovelChapters(novelChapterRepo)

        val mangaFetchInterval = MangaFetchInterval(getChaptersByMangaId)
        val animeFetchInterval = AnimeFetchInterval(getEpisodesByAnimeId)
        val novelFetchInterval = NovelFetchInterval(getNovelChapters)

        val libraryPrefs = LibraryPreferences(preferenceStore)
        val mangaTrackRepo = MangaTrackRepositoryImpl(mangaHandler)
        val animeTrackRepo = AnimeTrackRepositoryImpl(animeHandler)

        val mangaRestorer = MangaRestorer(
            handler = mangaHandler,
            getCategories = getMangaCategories,
            getMangaByUrlAndSourceId = GetMangaByUrlAndSourceId(mangaRepository),
            getChaptersByMangaId = getChaptersByMangaId,
            updateManga = UpdateManga(mangaRepository, mangaFetchInterval),
            getTracks = GetMangaTracks(mangaTrackRepo),
            insertTrack = InsertMangaTrack(mangaTrackRepo),
            fetchInterval = mangaFetchInterval,
        )
        val animeRestorer = AnimeRestorer(
            handler = animeHandler,
            getCategories = getAnimeCategories,
            getAnimeByUrlAndSourceId = GetAnimeByUrlAndSourceId(animeRepository),
            getEpisodesByAnimeId = getEpisodesByAnimeId,
            updateAnime = UpdateAnime(animeRepository, animeFetchInterval),
            getTracks = GetAnimeTracks(animeTrackRepo),
            insertTrack = InsertAnimeTrack(animeTrackRepo),
            fetchInterval = animeFetchInterval,
        )
        val novelRestorer = NovelRestorer(
            handler = novelHandler,
            getNovelByUrlAndSourceId = GetNovelByUrlAndSourceId(novelRepository),
            getCategories = getNovelCategories,
            chapterRepository = novelChapterRepo,
            upsertNovelBookState = UpsertNovelBookState(NovelBookStateRepositoryImpl(novelHandler)),
            novelFetchInterval = novelFetchInterval,
            updateNovelUseCase = UpdateNovel(novelRepository, novelFetchInterval),
        )

        val decodeLambda: (Uri, BackupImportPolicy) -> DecodedBackup = if (payload != null) {
            { _, policy -> DecodedBackup(payload, origin, policy) }
        } else {
            { uri, policy ->
                BackupDecoder(
                    context = context,
                    parser = ProtoBuf,
                    mangaSourceManager = mockk(relaxed = true),
                    novelSourceManager = mockk(relaxed = true),
                    animeSourceManager = mockk(relaxed = true),
                ).decodeDetailed(uri, policy)
            }
        }

        return BackupRestorer(
            context = context,
            notifier = notifier,
            isSync = false,
            animeCategoriesRestorer = AnimeCategoriesRestorer(animeHandler, getAnimeCategories, libraryPrefs),
            mangaCategoriesRestorer = MangaCategoriesRestorer(mangaHandler, getMangaCategories, libraryPrefs),
            novelCategoriesRestorer = NovelCategoriesRestorer(novelHandler, getNovelCategories, libraryPrefs),
            preferenceRestorer = PreferenceRestorer(
                context = context,
                getMangaCategories = getMangaCategories,
                getAnimeCategories = getAnimeCategories,
                getNovelCategories = getNovelCategories,
                preferenceStore = preferenceStore,
            ),
            animeExtensionRepoRestorer = mockk(relaxed = true),
            mangaExtensionRepoRestorer = mockk(relaxed = true),
            novelExtensionRepoRestorer = mockk(relaxed = true),
            animeExtensionStoreRestorer = AnimeExtensionStoreRestorer(animeHandler, animeExtensionStoreRepository),
            mangaExtensionStoreRestorer = MangaExtensionStoreRestorer(mangaHandler, mangaExtensionStoreRepository),
            novelExtensionStoreRestorer = NovelExtensionStoreRestorer(novelHandler, novelExtensionStoreRepository),
            customButtonRestorer = mockk(relaxed = true),
            animeRestorer = animeRestorer,
            mangaRestorer = mangaRestorer,
            novelRestorer = novelRestorer,
            animeSeriesRestorer = mockk(relaxed = true),
            mangaSeriesRestorer = mockk(relaxed = true),
            novelSeriesRestorer = mockk(relaxed = true),
            feedRestorer = mockk(relaxed = true),
            reelsFavoritesRestorer = ReelsFavoritesRestorer(reelsFavoriteRepository),
            reelsFollowsRestorer = ReelsFollowsRestorer(reelsFollowRepository),
            discoveryRestorer = DiscoveryRestorer(discoveryRepository),
            extensionsRestorer = mockk(relaxed = true),
            achievementRestorer = AchievementRestorer(
                achievementRepository = achievementRepository,
                activityDataRepository = activityDataRepository,
                userProfileRepository = userProfileRepository,
                userProfileManager = userProfileManager,
                unlockableManager = unlockableManager,
                memorialRepository = memorialRepository,
            ),
            translationConfigurationRestorer = mockk(relaxed = true),
            decodeBackup = decodeLambda,
            afterRestoreDiscovery = {},
        )
    }

    @Test
    fun `scenario 1 - concurrent restore and discovery observation complete without deadlock`(): Unit = runBlocking {
        withTimeout(15_000) {
            val payload = Backup(
                backupManga = (1..20).map { i ->
                    BackupManga(
                        source = 1L,
                        url = "/manga/$i",
                        title = "Manga $i",
                        chapters = listOf(BackupChapter(url = "/manga/$i/c1", name = "Ch 1", chapterNumber = 1f)),
                        history = listOf(
                            BackupHistory(url = "/manga/$i/c1", lastRead = 1_700_000_000_000L + i, readDuration = 60L),
                        ),
                    )
                },
                backupAnime = (1..20).map { i ->
                    BackupAnime(
                        source = 2L,
                        url = "/anime/$i",
                        title = "Anime $i",
                        episodes = listOf(BackupEpisode(url = "/anime/$i/e1", name = "Ep 1", episodeNumber = 1f)),
                        history = listOf(BackupAnimeHistory(url = "/anime/$i/e1", lastRead = 1_700_000_000_000L + i)),
                    )
                },
                backupNovel = (1..20).map { i ->
                    BackupNovel(
                        source = 3L,
                        url = "/novel/$i",
                        title = "Novel $i",
                        chapters = listOf(BackupChapter(url = "/novel/$i/c1", name = "Ch 1", chapterNumber = 1f)),
                        history = listOf(
                            BackupHistory(url = "/novel/$i/c1", lastRead = 1_700_000_000_000L + i, readDuration = 90L),
                        ),
                    )
                },
            )

            val observerJobs = DiscoveryMediaType.entries.map { media ->
                launch(Dispatchers.IO) {
                    discoveryRepository.observePublication(media).collect {}
                }
            }
            val reconcilerJob = launch(Dispatchers.IO) {
                repeat(10) {
                    DiscoveryMediaType.entries.forEach { media ->
                        discoveryRepository.publication(media)
                        discoveryRepository.reconcileHomeBatch(media, 0L, emptyList())
                    }
                    delay(10)
                }
            }

            try {
                val restorer = createRestorer(payload)
                restorer.restoreFromFile(Uri.EMPTY, RestoreOptions())
            } finally {
                reconcilerJob.cancelAndJoin()
                observerJobs.forEach { it.cancelAndJoin() }
            }

            mangaDb.mangasQueries.getFavorites().executeAsList() shouldHaveSize 20
            animeDb.animesQueries.getFavorites().executeAsList() shouldHaveSize 20
            novelDb.novelsQueries.getFavorites().executeAsList() shouldHaveSize 20
            mangaDb.historyQueries.getAllHistoryWithChapter().executeAsList() shouldHaveSize 20
            animeDb.animehistoryQueries.getAllAnimeHistoryWithEpisode().executeAsList() shouldHaveSize 20
            novelDb.novel_historyQueries.getAllHistoryWithChapter().executeAsList() shouldHaveSize 20
        }
    }

    @Test
    fun `scenario 2 - concurrent BackupNotifier during multi-media and preference restore throws zero exceptions`():
        Unit = runBlocking {
        val nowMs = AtomicLong(0L)
        val notifierContext = io.mockk.spyk(context) {
            io.mockk.every { getColor(any()) } returns 0
        }
        val notifier = BackupNotifier(
            context = notifierContext,
            clockMs = { nowMs.addAndGet(50L) },
            minProgressNotifyIntervalMs = 100L,
        )
        val payload = Backup(
            backupManga = (1..10).map { BackupManga(source = 1L, url = "/m/$it", title = "Manga $it") },
            backupAnime = (1..10).map { BackupAnime(source = 2L, url = "/a/$it", title = "Anime $it") },
            backupNovel = (1..10).map { BackupNovel(source = 3L, url = "/n/$it", title = "Novel $it") },
            backupPreferences = listOf(BackupPreference("test_bool_pref", BooleanPreferenceValue(true))),
        )

        val restorer = createRestorer(payload = payload, notifier = notifier)
        restorer.restoreFromFile(Uri.EMPTY, RestoreOptions())

        mangaDb.mangasQueries.getFavorites().executeAsList() shouldHaveSize 10
        animeDb.animesQueries.getFavorites().executeAsList() shouldHaveSize 10
        novelDb.novelsQueries.getFavorites().executeAsList() shouldHaveSize 10
        preferenceStore.getBoolean("test_bool_pref", false).get() shouldBe true
    }

    @Test
    fun `scenario 3 - chunked backups restore independently across all option combinations`(): Unit = runTest {
        // Chunk A: libraryEntries = false, appSettings = true, achievements = true, stats = true
        val chunkA = Backup(
            backupPreferences = listOf(BackupPreference("chunk_a_pref", BooleanPreferenceValue(true))),
            backupAchievements = listOf(
                BackupAchievement(id = "ach_1", isUnlocked = true, progress = 5, maxProgress = 5),
            ),
            backupUserProfile = BackupUserProfile(totalXP = 150, level = 2),
            backupStats = BackupStats(mangaLibraryCount = 1),
        )
        createRestorer(chunkA).restoreFromFile(
            Uri.EMPTY,
            RestoreOptions(
                libraryEntries = false,
                categories = false,
                appSettings = true,
                extensionRepoSettings = false,
                customButtons = false,
                sourceSettings = false,
                extensions = false,
                achievements = true,
                stats = true,
                reelsFavorites = false,
                reelsFollows = false,
                discoveryData = false,
            ),
        )
        preferenceStore.getBoolean("chunk_a_pref", false).get() shouldBe true
        userProfileManager.getCurrentProfile().totalXP shouldBe 150

        // Chunk B: libraryEntries = false, categories + discoveryData + reelsFavorites + reelsFollows
        val chunkB = Backup(
            backupCategories = listOf(BackupCategory(id = 1L, name = "ChunkB Manga", order = 0L)),
            backupAnimeCategories = listOf(BackupCategory(id = 1L, name = "ChunkB Anime", order = 0L)),
            backupNovelCategories = listOf(BackupCategory(id = 1L, name = "ChunkB Novel", order = 0L)),
            backupDiscoveryHidden = listOf(
                BackupDiscoveryHidden(mediaType = "manga", cleanTitle = "hidden title", hiddenAt = 1000L),
            ),
            backupDiscoveryBlacklistTags = listOf(
                BackupDiscoveryTag(mediaType = "novel", tag = "harem", addedAt = 1000L),
            ),
            backupReelsFavorites = listOf(
                BackupReelsFavorite(
                    videoId = "v1",
                    sourceId = 10L,
                    videoUrl = "https://v/1",
                    posterUrl = "https://p/1",
                ),
            ),
            backupReelsFollows = listOf(BackupReelsFollow(sourceId = 10L, creator = "creator1", addedAt = 1000L)),
        )
        BackupInspection.of(chunkB, BackupOrigin.TADAMI).isEmpty shouldBe false
        createRestorer(chunkB).restoreFromFile(
            Uri.EMPTY,
            RestoreOptions(
                libraryEntries = false,
                categories = true,
                appSettings = false,
                extensionRepoSettings = false,
                customButtons = false,
                sourceSettings = false,
                extensions = false,
                achievements = false,
                stats = false,
                reelsFavorites = true,
                reelsFollows = true,
                discoveryData = true,
            ),
        )
        mangaDb.categoriesQueries.getCategories().executeAsList().any { it.name == "ChunkB Manga" } shouldBe true
        animeDb.categoriesQueries.getCategories().executeAsList().any { it.name == "ChunkB Anime" } shouldBe true
        novelDb.novel_categoriesQueries.getCategories().executeAsList().any { it.name == "ChunkB Novel" } shouldBe true
        discoveryRepository.getHiddenTitles(DiscoveryMediaType.MANGA) shouldBe setOf("hidden title")
        discoveryRepository.getBlacklistedTags(DiscoveryMediaType.NOVEL) shouldBe setOf("harem")
        reelsFavoriteRepository.getAll() shouldHaveSize 1
        reelsFollowRepository.getAll() shouldHaveSize 1

        // Chunk C: per-media restore independently
        val chunkC = Backup(
            backupManga = listOf(BackupManga(source = 1L, url = "/c/m", title = "ChunkC Manga")),
            backupAnime = listOf(BackupAnime(source = 2L, url = "/c/a", title = "ChunkC Anime")),
            backupNovel = listOf(BackupNovel(source = 3L, url = "/c/n", title = "ChunkC Novel")),
        )
        createRestorer(chunkC).restoreFromFile(
            Uri.EMPTY,
            RestoreOptions(libraryEntries = true, restoreManga = true, restoreAnime = false, restoreNovel = false),
        )
        mangaDb.mangasQueries.getFavorites().executeAsList() shouldHaveSize 1
        animeDb.animesQueries.getFavorites().executeAsList() shouldHaveSize 0
        novelDb.novelsQueries.getFavorites().executeAsList() shouldHaveSize 0

        createRestorer(chunkC).restoreFromFile(
            Uri.EMPTY,
            RestoreOptions(libraryEntries = true, restoreManga = false, restoreAnime = true, restoreNovel = false),
        )
        animeDb.animesQueries.getFavorites().executeAsList() shouldHaveSize 1
        novelDb.novelsQueries.getFavorites().executeAsList() shouldHaveSize 0

        createRestorer(chunkC).restoreFromFile(
            Uri.EMPTY,
            RestoreOptions(libraryEntries = true, restoreManga = false, restoreAnime = false, restoreNovel = true),
        )
        novelDb.novelsQueries.getFavorites().executeAsList() shouldHaveSize 1

        // Chunk D: libraryEntries = false, restoreManga = false, extensionRepoSettings = true
        val chunkD = Backup(
            backupMangaExtensionStore = listOf(
                BackupExtensionStore(
                    indexUrl = "https://store.example/manga/index.min.json",
                    name = "MangaStore",
                    badgeLabel = "MS",
                    signingKey = "key-manga",
                    contactWebsite = "https://example.com",
                    contactDiscord = null,
                    isLegacy = false,
                    extensionListUrl = null,
                ),
            ),
            backupAnimeExtensionStore = listOf(
                BackupExtensionStore(
                    indexUrl = "https://store.example/anime/index.min.json",
                    name = "AnimeStore",
                    badgeLabel = "AS",
                    signingKey = "key-anime",
                    contactWebsite = "https://example.com",
                    contactDiscord = null,
                    isLegacy = false,
                    extensionListUrl = null,
                ),
            ),
            backupNovelExtensionStore = listOf(
                BackupExtensionStore(
                    indexUrl = "https://store.example/novel/index.min.json",
                    name = "NovelStore",
                    badgeLabel = "NS",
                    signingKey = "key-novel",
                    contactWebsite = "https://example.com",
                    contactDiscord = null,
                    isLegacy = false,
                    extensionListUrl = null,
                ),
            ),
        )
        createRestorer(chunkD).restoreFromFile(
            Uri.EMPTY,
            RestoreOptions(
                libraryEntries = false,
                restoreManga = false,
                restoreAnime = false,
                restoreNovel = false,
                categories = false,
                appSettings = false,
                extensionRepoSettings = true,
                customButtons = false,
                sourceSettings = false,
                extensions = false,
                achievements = false,
                stats = false,
                reelsFavorites = false,
                reelsFollows = false,
                discoveryData = false,
            ),
        )
        mangaExtensionStoreRepository.getAll() shouldHaveSize 1
        animeExtensionStoreRepository.getAll() shouldHaveSize 1
        novelExtensionStoreRepository.getAll() shouldHaveSize 1

        // Chunk E: BackupOptions with only extensions = true canCreate
        BackupOptions(
            libraryEntries = false,
            categories = false,
            appSettings = false,
            extensionRepoSettings = false,
            customButton = false,
            sourceSettings = false,
            extensions = true,
            achievements = false,
            stats = false,
            reelsFavorites = false,
            reelsFollows = false,
            discoveryData = false,
        ).canCreate() shouldBe true
    }

    @Test
    fun `scenario 4 - sister export with novels decodes and restores novels to novels DB`(): Unit = runTest {
        mangaRepository.insertManga(
            tachiyomi.domain.entries.manga.model.Manga.create().copy(
                source = 101L,
                url = "/sister/manga",
                title = "Sister Manga",
                favorite = true,
                initialized = true,
            ),
        )
        animeRepository.insertAnime(
            tachiyomi.domain.entries.anime.model.Anime.create().copy(
                source = 102L,
                url = "/sister/anime",
                title = "Sister Anime",
                favorite = true,
                initialized = true,
            ),
        )
        novelRepository.insertNovel(
            tachiyomi.domain.entries.novel.model.Novel.create().copy(
                source = 103L,
                url = "/sister/novel",
                title = "Sister Novel",
                favorite = true,
                initialized = true,
            ),
        )

        val tempFile = File.createTempFile("sister-e2e", ".tachibk", context.cacheDir)
        try {
            val creator = BackupCreator(
                context = context,
                isAutoBackup = false,
                parser = ProtoBuf,
                getAnimeFavorites = GetAnimeFavorites(animeRepository),
                getMangaFavorites = GetMangaFavorites(mangaRepository),
                backupPreferences = BackupPreferences(preferenceStore),
                mangaRepository = mangaRepository,
                animeRepository = animeRepository,
                novelRepository = novelRepository,
                animeCategoriesBackupCreator = AnimeCategoriesBackupCreator(
                    GetAnimeCategories(AnimeCategoryRepositoryImpl(animeHandler)),
                ),
                mangaCategoriesBackupCreator = MangaCategoriesBackupCreator(
                    GetMangaCategories(MangaCategoryRepositoryImpl(mangaHandler)),
                ),
                novelCategoriesBackupCreator = NovelCategoriesBackupCreator(
                    GetNovelCategories(NovelCategoryRepositoryImpl(novelHandler)),
                ),
                animeBackupCreator = AnimeBackupCreator(animeHandler),
                mangaBackupCreator = MangaBackupCreator(mangaHandler),
                novelBackupCreator = NovelBackupCreator(
                    novelHandler,
                    GetNovelBookState(NovelBookStateRepositoryImpl(novelHandler)),
                ),
                preferenceBackupCreator = mockk(relaxed = true),
                animeExtensionRepoBackupCreator = mockk(relaxed = true),
                mangaExtensionRepoBackupCreator = mockk(relaxed = true),
                novelExtensionRepoBackupCreator = mockk(relaxed = true),
                animeExtensionStoreBackupCreator = mockk(relaxed = true),
                mangaExtensionStoreBackupCreator = mockk(relaxed = true),
                novelExtensionStoreBackupCreator = mockk(relaxed = true),
                customButtonBackupCreator = mockk(relaxed = true),
                animeSourcesBackupCreator = mockk(relaxed = true),
                mangaSourcesBackupCreator = mockk(relaxed = true),
                novelSourcesBackupCreator = mockk(relaxed = true),
                animeSeriesBackupCreator = mockk(relaxed = true),
                mangaSeriesBackupCreator = mockk(relaxed = true),
                novelSeriesBackupCreator = mockk(relaxed = true),
                feedBackupCreator = mockk(relaxed = true),
                reelsFavoritesBackupCreator = mockk(relaxed = true),
                reelsFollowsBackupCreator = mockk(relaxed = true),
                discoveryBackupCreator = mockk(relaxed = true),
                extensionsBackupCreator = mockk(relaxed = true),
                achievementBackupCreator = mockk(relaxed = true),
                achievementHandler = mockk(relaxed = true),
                translationConfigurationBackupCreator = mockk(relaxed = true),
            )
            val uri = Uri.fromFile(tempFile)
            creator.backup(uri, BackupOptions(sisterAppCompatible = true))

            // Clear DBs before restoring from the sister export
            mangaDriver.execute(null, "DELETE FROM mangas", 0)
            animeDriver.execute(null, "DELETE FROM animes", 0)
            novelDriver.execute(null, "DELETE FROM novels", 0)

            val decoded = BackupDecoder(
                context = context,
                parser = ProtoBuf,
                mangaSourceManager = mockk(relaxed = true),
                novelSourceManager = mockk(relaxed = true),
                animeSourceManager = mockk(relaxed = true),
            ).decodeDetailed(uri)
            decoded.origin shouldBe BackupOrigin.TADAMI_SISTER
            decoded.backup.backupNovel.map { it.url } shouldBe listOf("/sister/novel")

            createRestorer(payload = null).restoreFromFile(uri, RestoreOptions())

            mangaDb.mangasQueries.getFavorites().executeAsList().map { it.url } shouldBe listOf("/sister/manga")
            animeDb.animesQueries.getFavorites().executeAsList().map { it.url } shouldBe listOf("/sister/anime")
            novelDb.novelsQueries.getFavorites().executeAsList().map { it.url } shouldBe listOf("/sister/novel")
        } finally {
            tempFile.delete()
        }
    }

    @Test
    fun `scenario 5 - anime seasons restore without N2 duplication and remap parentId cleanly`(): Unit = runTest {
        // (a) Multiple BackupAnime with id = null, parentId = null
        val flatPayload = Backup(
            backupAnime = listOf(
                BackupAnime(source = 2L, url = "/flat/1", title = "Flat 1", id = null, parentId = null),
                BackupAnime(source = 2L, url = "/flat/2", title = "Flat 2", id = null, parentId = null),
                BackupAnime(source = 2L, url = "/flat/3", title = "Flat 3", id = null, parentId = null),
            ),
        )
        createRestorer(flatPayload).restoreFromFile(Uri.EMPTY, RestoreOptions())
        val flatRows = animeDb.animesQueries.getFavorites().executeAsList()
        flatRows shouldHaveSize 3
        flatRows.forEach { it.parent_id shouldBe null }

        // (b) Parent anime (id = 10L) + 2 seasons (parentId = 10L), including re-restore
        val seasonPayload = Backup(
            backupAnime = listOf(
                BackupAnime(source = 2L, url = "/parent", title = "Parent Anime", id = 10L, parentId = null),
                BackupAnime(source = 2L, url = "/season/1", title = "Season 1", id = 11L, parentId = 10L),
                BackupAnime(source = 2L, url = "/season/2", title = "Season 2", id = 12L, parentId = 10L),
            ),
        )
        val restorer = createRestorer(seasonPayload)
        repeat(2) {
            restorer.restoreFromFile(Uri.EMPTY, RestoreOptions())
        }

        val allAnimes = animeDb.animesQueries.getFavorites().executeAsList()
        allAnimes shouldHaveSize 6 // 3 flat + 1 parent + 2 seasons
        val parentRow = allAnimes.single { it.url == "/parent" }
        parentRow.parent_id shouldBe null
        parentRow._id shouldNotBe 10L
        val season1 = allAnimes.single { it.url == "/season/1" }
        val season2 = allAnimes.single { it.url == "/season/2" }
        season1.parent_id shouldBe parentRow._id
        season2.parent_id shouldBe parentRow._id
    }

    @Test
    fun `scenario 6 - manga with duplicate chapter URLs and history restores without IllegalStateException`():
        Unit = runTest {
        val payload = Backup(
            backupManga = listOf(
                BackupManga(
                    source = 1L,
                    url = "/dup/manga",
                    title = "Dup Chapters Manga",
                    chapters = listOf(
                        BackupChapter(
                            url = "/dup/c1",
                            name = "Ch 1 (Scan A)",
                            scanlator = "Group A",
                            chapterNumber = 1f,
                        ),
                        BackupChapter(
                            url = "/dup/c1",
                            name = "Ch 1 (Scan B)",
                            scanlator = "Group B",
                            chapterNumber = 1f,
                        ),
                    ),
                    history = listOf(
                        BackupHistory(url = "/dup/c1", lastRead = 1_700_000_000_000L, readDuration = 120L),
                    ),
                ),
            ),
        )

        createRestorer(payload).restoreFromFile(Uri.EMPTY, RestoreOptions())

        val manga = mangaDb.mangasQueries.getFavorites().executeAsList().single()
        val chapters = mangaDb.chaptersQueries.getChaptersByMangaId(manga._id, 0L).executeAsList()
        chapters shouldHaveSize 2
        mangaDb.historyQueries.getAllHistoryWithChapter().executeAsList() shouldHaveSize 1
    }

    @Test
    fun `scenario 7 - repeated restore is idempotent and activity_log retains higher local counts`(): Unit = runTest {
        val today = LocalDate.now()
        activityDataRepository.upsertActivityData(
            date = today,
            chaptersRead = 10,
            episodesWatched = 8,
            appOpens = 5,
            achievementsUnlocked = 2,
            durationMs = 50_000L,
        )

        val payload = Backup(
            backupManga = listOf(
                BackupManga(
                    source = 1L,
                    url = "/idem/m",
                    title = "Idem Manga",
                    chapters = listOf(
                        BackupChapter(url = "/idem/m/c1", name = "Ch 1", chapterNumber = 1f),
                        BackupChapter(url = "/idem/m/c2", name = "Ch 2", chapterNumber = 2f),
                    ),
                    history = listOf(
                        BackupHistory(url = "/idem/m/c1", lastRead = 1_700_000_000_000L, readDuration = 60L),
                    ),
                ),
            ),
            backupAnime = listOf(
                BackupAnime(
                    source = 2L,
                    url = "/idem/a",
                    title = "Idem Anime",
                    episodes = listOf(
                        BackupEpisode(url = "/idem/a/e1", name = "Ep 1", episodeNumber = 1f),
                        BackupEpisode(url = "/idem/a/e2", name = "Ep 2", episodeNumber = 2f),
                    ),
                    history = listOf(BackupAnimeHistory(url = "/idem/a/e1", lastRead = 1_700_000_000_000L)),
                ),
            ),
            backupNovel = listOf(
                BackupNovel(
                    source = 3L,
                    url = "/idem/n",
                    title = "Idem Novel",
                    chapters = listOf(
                        BackupChapter(url = "/idem/n/c1", name = "Ch 1", chapterNumber = 1f),
                        BackupChapter(url = "/idem/n/c2", name = "Ch 2", chapterNumber = 2f),
                    ),
                    history = listOf(
                        BackupHistory(url = "/idem/n/c1", lastRead = 1_700_000_000_000L, readDuration = 45L),
                    ),
                    bookState = BackupNovelBookState(
                        enabled = true,
                        bookVersion = 1L,
                        sourceId = 3L,
                        chapterSetHash = "hash-1",
                        totalChars = 100L,
                        chapterCount = 2,
                        charOffset = 10L,
                        lastChapterUrl = "/idem/n/c1",
                        complete = true,
                        builtAt = 1000L,
                        updatedAt = 1000L,
                        blockIndex = 2,
                        chapterCharOffset = 5,
                        progressMigrated = true,
                    ),
                    highlights = listOf(
                        BackupNovelHighlight(
                            chapterUrl = "/idem/n/c1",
                            blockIndex = 1,
                            charStart = 0,
                            charEndExclusive = 10,
                            normalizedText = "hello",
                            colorArgb = 0xFFFFFF00L,
                            note = "note",
                            createdAt = 1000L,
                            updatedAt = 1000L,
                        ),
                    ),
                ),
            ),
            backupActivityLog = listOf(
                BackupDayActivity(
                    date = today.toString(),
                    level = 1,
                    type = ActivityType.READING.ordinal,
                    chaptersRead = 2,
                    episodesWatched = 1,
                    appOpens = 1,
                    achievementsUnlocked = 0,
                    durationMs = 1_000L,
                ),
            ),
        )

        val restorer = createRestorer(payload)
        repeat(2) {
            restorer.restoreFromFile(Uri.EMPTY, RestoreOptions())
        }

        val manga = mangaDb.mangasQueries.getFavorites().executeAsList().single()
        mangaDb.chaptersQueries.getChaptersByMangaId(manga._id, 0L).executeAsList() shouldHaveSize 2
        mangaDb.historyQueries.getAllHistoryWithChapter().executeAsList() shouldHaveSize 1

        val anime = animeDb.animesQueries.getFavorites().executeAsList().single()
        animeDb.episodesQueries.getEpisodesByAnimeId(anime._id).executeAsList() shouldHaveSize 2
        animeDb.animehistoryQueries.getAllAnimeHistoryWithEpisode().executeAsList() shouldHaveSize 1

        val novel = novelDb.novelsQueries.getFavorites().executeAsList().single()
        novelDb.novel_chaptersQueries.getChaptersByNovelId(novel._id, 0L).executeAsList() shouldHaveSize 2
        novelDb.novel_historyQueries.getAllHistoryWithChapter().executeAsList() shouldHaveSize 1
        novelDb.novel_highlightsQueries.getForNovel(novel._id).executeAsList() shouldHaveSize 1

        val dayActivity = achievementsDb.activityLogQueries.getActivityForDate(today.toString()).executeAsOne()
        dayActivity.chapters_read shouldBe 10L
        dayActivity.episodes_watched shouldBe 8L
        dayActivity.app_opens shouldBe 5L
        dayActivity.duration_ms shouldBe 50_000L
    }
}
