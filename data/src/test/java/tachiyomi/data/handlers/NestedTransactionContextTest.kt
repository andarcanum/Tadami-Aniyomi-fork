package tachiyomi.data.handlers

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import `data`.Chapters
import `data`.History
import `data`.Mangas
import dataanime.Animehistory
import dataanime.Animes
import dataanime.Episodes
import dataanime.Reels_album_watched
import dataanime.Reels_albums
import dataanime.Reels_candidate
import dataanime.Reels_consumption
import dataanime.Reels_favorites
import dataanime.Reels_follows
import dataanime.Reels_hidden
import dataanime.Reels_watch_history
import datanovel.Novel_history
import datanovel.Novels
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.jupiter.api.Test
import tachiyomi.data.AnimeUpdateStrategyColumnAdapter
import tachiyomi.data.Database
import tachiyomi.data.DateColumnAdapter
import tachiyomi.data.FetchTypeColumnAdapter
import tachiyomi.data.MangaUpdateStrategyColumnAdapter
import tachiyomi.data.MemoColumnAdapter
import tachiyomi.data.StringListColumnAdapter
import tachiyomi.data.handlers.anime.AndroidAnimeDatabaseHandler
import tachiyomi.data.handlers.manga.AndroidMangaDatabaseHandler
import tachiyomi.data.handlers.novel.AndroidNovelDatabaseHandler
import tachiyomi.mi.data.AnimeDatabase
import tachiyomi.novel.data.NovelDatabase
import java.util.concurrent.Executors
import kotlin.time.Duration.Companion.seconds

class NestedTransactionContextTest {

    @Test
    fun `manga handler completes 3-level nested transaction on single-thread dispatcher without deadlock`(): Unit =
        runTest {
            Class.forName("org.sqlite.JDBC")
            val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
            Database.Schema.create(driver)
            val db = Database(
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
            val singleThread = Executors.newSingleThreadExecutor().asCoroutineDispatcher()
            val handler = AndroidMangaDatabaseHandler(
                db = db,
                driver = driver,
                queryDispatcher = singleThread,
                transactionDispatcher = singleThread,
            )
            try {
                val result = withContext(Dispatchers.Default) {
                    withTimeout(5.seconds) {
                        handler.await(inTransaction = true) {
                            handler.await(inTransaction = true) {
                                handler.await(inTransaction = true) {
                                    42
                                }
                            }
                        }
                    }
                }
                result shouldBe 42
            } finally {
                singleThread.close()
                driver.close()
            }
        }

    @Test
    fun `anime handler completes 3-level nested transaction on single-thread dispatcher without deadlock`(): Unit =
        runTest {
            Class.forName("org.sqlite.JDBC")
            val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
            AnimeDatabase.Schema.create(driver)
            val db = AnimeDatabase(
                driver = driver,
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
                reels_consumptionAdapter = Reels_consumption.Adapter(
                    watched_qualified_atAdapter = DateColumnAdapter,
                    skipped_forward_atAdapter = DateColumnAdapter,
                    last_action_atAdapter = DateColumnAdapter,
                ),
                reels_candidateAdapter = Reels_candidate.Adapter(
                    discovered_atAdapter = DateColumnAdapter,
                    last_validated_atAdapter = DateColumnAdapter,
                    retry_afterAdapter = DateColumnAdapter,
                ),
            )
            val singleThread = Executors.newSingleThreadExecutor().asCoroutineDispatcher()
            val handler = AndroidAnimeDatabaseHandler(
                db = db,
                driver = driver,
                queryDispatcher = singleThread,
                transactionDispatcher = singleThread,
            )
            try {
                val result = withContext(Dispatchers.Default) {
                    withTimeout(5.seconds) {
                        handler.await(inTransaction = true) {
                            handler.await(inTransaction = true) {
                                handler.await(inTransaction = true) {
                                    42
                                }
                            }
                        }
                    }
                }
                result shouldBe 42
            } finally {
                singleThread.close()
                driver.close()
            }
        }

    @Test
    fun `novel handler completes 3-level nested transaction on single-thread dispatcher without deadlock`(): Unit =
        runTest {
            Class.forName("org.sqlite.JDBC")
            val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
            NovelDatabase.Schema.create(driver)
            val db = NovelDatabase(
                driver = driver,
                novel_chaptersAdapter = datanovel.Novel_chapters.Adapter(memoAdapter = MemoColumnAdapter),
                novel_historyAdapter = Novel_history.Adapter(last_readAdapter = DateColumnAdapter),
                novelsAdapter = Novels.Adapter(
                    memoAdapter = MemoColumnAdapter,
                    genreAdapter = StringListColumnAdapter,
                    update_strategyAdapter = MangaUpdateStrategyColumnAdapter,
                    custom_genreAdapter = StringListColumnAdapter,
                ),
            )
            val singleThread = Executors.newSingleThreadExecutor().asCoroutineDispatcher()
            val handler = AndroidNovelDatabaseHandler(
                db = db,
                driver = driver,
                queryDispatcher = singleThread,
                transactionDispatcher = singleThread,
            )
            try {
                val result = withContext(Dispatchers.Default) {
                    withTimeout(5.seconds) {
                        handler.await(inTransaction = true) {
                            handler.await(inTransaction = true) {
                                handler.await(inTransaction = true) {
                                    42
                                }
                            }
                        }
                    }
                }
                result shouldBe 42
            } finally {
                singleThread.close()
                driver.close()
            }
        }
}
