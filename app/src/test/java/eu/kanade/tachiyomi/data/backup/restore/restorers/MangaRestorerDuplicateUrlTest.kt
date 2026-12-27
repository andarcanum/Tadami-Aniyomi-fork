package eu.kanade.tachiyomi.data.backup.restore.restorers

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import `data`.Chapters
import `data`.History
import `data`.Mangas
import eu.kanade.domain.entries.manga.interactor.UpdateManga
import eu.kanade.tachiyomi.data.backup.models.BackupHistory
import eu.kanade.tachiyomi.data.backup.models.BackupManga
import eu.kanade.tachiyomi.source.model.UpdateStrategy
import io.kotest.matchers.collections.shouldNotBeEmpty
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import org.junit.jupiter.api.Test
import tachiyomi.data.Database
import tachiyomi.data.DateColumnAdapter
import tachiyomi.data.MangaUpdateStrategyColumnAdapter
import tachiyomi.data.MemoColumnAdapter
import tachiyomi.data.StringListColumnAdapter
import tachiyomi.data.handlers.manga.AndroidMangaDatabaseHandler
import tachiyomi.domain.category.manga.interactor.GetMangaCategories
import tachiyomi.domain.entries.manga.interactor.GetMangaByUrlAndSourceId
import tachiyomi.domain.entries.manga.interactor.MangaFetchInterval
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.domain.items.chapter.interactor.GetChaptersByMangaId
import tachiyomi.domain.track.manga.interactor.GetMangaTracks
import tachiyomi.domain.track.manga.interactor.InsertMangaTrack
import java.util.Date
import java.util.concurrent.Executors

class MangaRestorerDuplicateUrlTest {

    @Test
    fun `restore succeeds when two chapters share the same url and no history exists`(): Unit = runTest {
        Class.forName("org.sqlite.JDBC")
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        Database.Schema.create(driver)
        val database = createDatabase(driver)
        try {
            val mangaId = insertManga(database)
            insertChapter(database, mangaId, url = "/ch/dup", name = "Chapter 1", sourceOrder = 0L)
            insertChapter(database, mangaId, url = "/ch/dup", name = "Chapter 1 (alt)", sourceOrder = 1L)

            val (restorer, dispatcher) = createRestorer(database, driver, mangaId)
            val backupManga = BackupManga(
                source = 1L,
                url = "/manga/1",
                title = "Duplicate Chapter Manga",
                history = listOf(
                    BackupHistory(
                        url = "/ch/dup",
                        lastRead = 1_700_000_000_000L,
                        readDuration = 5_000L,
                    ),
                ),
            )

            try {
                restorer.restore(backupManga, emptyList())
                database.historyQueries.getHistoryByMangaId(mangaId).executeAsList().shouldNotBeEmpty()
            } finally {
                dispatcher.close()
            }
        } finally {
            driver.close()
        }
    }

    @Test
    fun `restore succeeds when two chapters share the same url and both have history`(): Unit = runTest {
        Class.forName("org.sqlite.JDBC")
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        Database.Schema.create(driver)
        val database = createDatabase(driver)
        try {
            val mangaId = insertManga(database)
            val ch1 = insertChapter(database, mangaId, url = "/ch/dup", name = "Chapter 1", sourceOrder = 0L)
            val ch2 = insertChapter(database, mangaId, url = "/ch/dup", name = "Chapter 1 (alt)", sourceOrder = 1L)
            database.historyQueries.upsert(chapterId = ch1, readAt = Date(1_600_000_000_000L), time_read = 1_000L)
            database.historyQueries.upsert(chapterId = ch2, readAt = Date(1_650_000_000_000L), time_read = 2_000L)

            val (restorer, dispatcher) = createRestorer(database, driver, mangaId)
            val backupManga = BackupManga(
                source = 1L,
                url = "/manga/1",
                title = "Duplicate Chapter Manga",
                history = listOf(
                    BackupHistory(
                        url = "/ch/dup",
                        lastRead = 1_700_000_000_000L,
                        readDuration = 5_000L,
                    ),
                ),
            )

            try {
                restorer.restore(backupManga, emptyList())
                database.historyQueries.getHistoryByMangaId(mangaId).executeAsList().shouldNotBeEmpty()
            } finally {
                dispatcher.close()
            }
        } finally {
            driver.close()
        }
    }

    private fun createDatabase(driver: JdbcSqliteDriver): Database {
        return Database(
            driver = driver,
            historyAdapter = History.Adapter(last_readAdapter = DateColumnAdapter),
            chaptersAdapter = Chapters.Adapter(memoAdapter = MemoColumnAdapter),
            mangasAdapter = Mangas.Adapter(
                memoAdapter = MemoColumnAdapter,
                genreAdapter = StringListColumnAdapter,
                custom_genreAdapter = StringListColumnAdapter,
                update_strategyAdapter = MangaUpdateStrategyColumnAdapter,
            ),
        )
    }

    private fun insertManga(database: Database): Long {
        database.mangasQueries.insert(
            source = 1L,
            url = "/manga/1",
            artist = null,
            author = null,
            description = null,
            notes = "",
            genre = null,
            title = "Duplicate Chapter Manga",
            status = 0L,
            rating = -1.0,
            thumbnailUrl = null,
            favorite = true,
            lastUpdate = 0L,
            nextUpdate = 0L,
            initialized = false,
            viewerFlags = 0L,
            chapterFlags = 0L,
            coverLastModified = 0L,
            dateAdded = 0L,
            updateStrategy = UpdateStrategy.ALWAYS_UPDATE,
            calculateInterval = 0L,
            pinned = false,
            version = 0L,
            memo = JsonObject(emptyMap()),
            completedAt = null,
        )
        return database.mangasQueries.selectLastInsertedRowId().executeAsOne()
    }

    private fun insertChapter(
        database: Database,
        mangaId: Long,
        url: String,
        name: String,
        sourceOrder: Long,
    ): Long {
        database.chaptersQueries.insert(
            mangaId = mangaId,
            url = url,
            name = name,
            scanlator = null,
            read = false,
            bookmark = false,
            lastPageRead = 0L,
            chapterNumber = 1.0,
            sourceOrder = sourceOrder,
            dateFetch = 0L,
            dateUpload = 0L,
            version = 0L,
            memo = JsonObject(emptyMap()),
        )
        return database.chaptersQueries.selectLastInsertedRowId().executeAsOne()
    }

    private fun createRestorer(
        database: Database,
        driver: JdbcSqliteDriver,
        mangaId: Long,
    ): Pair<MangaRestorer, kotlinx.coroutines.ExecutorCoroutineDispatcher> {
        val dispatcher = Executors.newSingleThreadExecutor().asCoroutineDispatcher()
        val handler = AndroidMangaDatabaseHandler(
            db = database,
            driver = driver,
            queryDispatcher = dispatcher,
            transactionDispatcher = dispatcher,
        )
        val getCategories = mockk<GetMangaCategories>()
        coEvery { getCategories.await() } returns emptyList()

        val getMangaByUrlAndSourceId = mockk<GetMangaByUrlAndSourceId>()
        coEvery { getMangaByUrlAndSourceId.await("/manga/1", 1L) } returns Manga.create().copy(
            id = mangaId,
            source = 1L,
            url = "/manga/1",
            title = "Duplicate Chapter Manga",
            favorite = true,
        )

        val getChaptersByMangaId = mockk<GetChaptersByMangaId>()
        coEvery { getChaptersByMangaId.await(mangaId) } returns emptyList()

        val updateManga = mockk<UpdateManga>()
        coEvery { updateManga.awaitUpdateFetchInterval(any(), any(), any()) } returns true

        val getTracks = mockk<GetMangaTracks>()
        coEvery { getTracks.await(mangaId) } returns emptyList()

        val insertTrack = mockk<InsertMangaTrack>(relaxed = true)

        val fetchInterval = mockk<MangaFetchInterval>()
        every { fetchInterval.getWindow(any()) } returns (0L to 0L)

        return MangaRestorer(
            handler = handler,
            getCategories = getCategories,
            getMangaByUrlAndSourceId = getMangaByUrlAndSourceId,
            getChaptersByMangaId = getChaptersByMangaId,
            updateManga = updateManga,
            getTracks = getTracks,
            insertTrack = insertTrack,
            fetchInterval = fetchInterval,
        ) to dispatcher
    }
}
