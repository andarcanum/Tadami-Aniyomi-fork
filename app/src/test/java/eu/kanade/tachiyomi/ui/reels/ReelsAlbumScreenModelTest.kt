package eu.kanade.tachiyomi.ui.reels

import eu.kanade.tachiyomi.animesource.AnimeCatalogueSource
import eu.kanade.tachiyomi.animesource.AnimeFeedBrowseSource
import eu.kanade.tachiyomi.animesource.AnimeFeedItemMetadataResolverSource
import eu.kanade.tachiyomi.animesource.AnimeFeedSource
import eu.kanade.tachiyomi.animesource.AnimeSource
import eu.kanade.tachiyomi.animesource.model.AnimeFilterList
import eu.kanade.tachiyomi.animesource.model.FeedCategoryPage
import eu.kanade.tachiyomi.animesource.model.FeedItemMetadataPatch
import eu.kanade.tachiyomi.animesource.model.FeedPage
import eu.kanade.tachiyomi.animesource.model.ShortVideoItem
import eu.kanade.tachiyomi.animesource.online.AnimeHttpSource
import eu.kanade.tachiyomi.ui.reels.components.computeAlbumWatchTrackMarkers
import eu.kanade.tachiyomi.ui.reels.components.resolveAlbumLastVisitedIndex
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import tachiyomi.domain.reels.anime.model.ReelsAlbum
import tachiyomi.domain.reels.anime.model.ReelsWatchEntry
import tachiyomi.domain.reels.anime.repository.ReelsAlbumRepository
import tachiyomi.domain.reels.anime.repository.ReelsWatchRepository
import tachiyomi.domain.source.anime.model.StubAnimeSource
import tachiyomi.domain.source.anime.service.AnimeSourceManager
import java.util.Date

@OptIn(ExperimentalCoroutinesApi::class)
class ReelsAlbumScreenModelTest {

    private val testDispatcher = StandardTestDispatcher()

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private class RecordingAlbumSource(
        override val id: Long = 5001L,
        private val provider: suspend (page: Int, cursor: String?) -> FeedPage,
    ) : AnimeFeedSource, AnimeFeedBrowseSource {
        override val name: String = "Album Source"
        override val lang: String = "all"
        val requests = mutableListOf<Pair<Int, String?>>()

        override suspend fun getFeed(page: Int, cursor: String?, filters: AnimeFilterList): FeedPage =
            FeedPage(emptyList(), false)

        override suspend fun getBrowseCategories(page: Int, cursor: String?): FeedCategoryPage =
            FeedCategoryPage(emptyList(), hasNextPage = false)

        override suspend fun getCategoryFeed(categoryId: String, page: Int, cursor: String?): FeedPage {
            requests += page to cursor
            return provider(page, cursor)
        }
    }

    private class PlainFeedSource(override val id: Long = 5002L) : AnimeFeedSource {
        override val name: String = "Plain Feed"
        override val lang: String = "all"
        override suspend fun getFeed(page: Int, cursor: String?, filters: AnimeFilterList): FeedPage =
            FeedPage(emptyList(), false)
    }

    private fun sourceManagerOf(vararg sources: AnimeSource): AnimeSourceManager = object : AnimeSourceManager {
        override val isInitialized: StateFlow<Boolean> = MutableStateFlow(true).asStateFlow()
        override val sources: Flow<List<AnimeSource>> = MutableStateFlow(sources.toList())
        override val catalogueSources: Flow<List<AnimeCatalogueSource>> = MutableStateFlow(emptyList())
        override fun get(sourceKey: Long): AnimeSource? = sources.firstOrNull { it.id == sourceKey }
        override fun getOrStub(sourceKey: Long): AnimeSource = get(sourceKey) ?: sources.first()
        override fun getOnlineSources(): List<AnimeHttpSource> = emptyList()
        override fun getCatalogueSources(): List<AnimeCatalogueSource> = emptyList()
        override fun getStubSources(): List<StubAnimeSource> = emptyList()
    }

    private fun buildModel(
        source: AnimeSource,
        albumId: String = "album-1",
        albumRepository: ReelsAlbumRepository = FakeAlbumRepository(),
        watchRepository: ReelsWatchRepository = FakeReelsWatchRepository(),
        sessionCache: ReelsAlbumSessionCache = ReelsAlbumSessionCache(),
        metadataNowMs: () -> Long = System::currentTimeMillis,
    ) = ReelsAlbumScreenModel(
        sourceId = source.id,
        albumId = albumId,
        albumName = "Album One",
        albumRepository = albumRepository,
        watchRepository = watchRepository,
        sourceManager = sourceManagerOf(source),
        ioDispatcher = testDispatcher,
        sessionCache = sessionCache,
        metadataNowMs = metadataNowMs,
    )

    private fun videoItem(id: String) = ShortVideoItem(
        id = id,
        videoUrl = "https://example.com/$id.mp4",
        posterUrl = "https://example.com/$id.jpg",
    )

    @Test
    fun `page-int album keeps page pagination and terminates on hasNextPage false`() = runTest(testDispatcher) {
        val source = RecordingAlbumSource { page, _ ->
            when (page) {
                1 -> FeedPage(listOf(videoItem("a1"), videoItem("a2")), hasNextPage = true)
                else -> FeedPage(listOf(videoItem("a3")), hasNextPage = false)
            }
        }
        val model = buildModel(source)
        testDispatcher.scheduler.advanceUntilIdle()

        model.state.value.items.map { it.id } shouldBe listOf("a1", "a2")
        model.state.value.canLoadMore shouldBe true

        model.loadMore()
        testDispatcher.scheduler.advanceUntilIdle()

        source.requests shouldBe listOf(1 to null, 2 to null)
        model.state.value.items.map { it.id } shouldBe listOf("a1", "a2", "a3")
        model.state.value.canLoadMore shouldBe false
    }

    @Test
    fun `the first token locks the cursor and later pages pass it verbatim`() = runTest(testDispatcher) {
        val source = RecordingAlbumSource { page, _ ->
            if (page == 1) {
                FeedPage(listOf(videoItem("a1")), hasNextPage = true, nextCursor = "T")
            } else {
                FeedPage(listOf(videoItem("a2")), hasNextPage = false)
            }
        }
        val model = buildModel(source)
        testDispatcher.scheduler.advanceUntilIdle()

        model.loadMore()
        testDispatcher.scheduler.advanceUntilIdle()

        source.requests shouldBe listOf(1 to null, 2 to "T")
        model.state.value.items.map { it.id } shouldBe listOf("a1", "a2")
        model.state.value.canLoadMore shouldBe false
    }

    @Test
    fun `a null continuation after the lock stops pagination instead of replaying the head`() =
        runTest(testDispatcher) {
            val source = RecordingAlbumSource { page, _ ->
                if (page == 1) {
                    FeedPage(listOf(videoItem("a1")), hasNextPage = true, nextCursor = "T")
                } else {
                    // Contract violation: cursor mode is locked, more pages are claimed,
                    // but the token disappeared.
                    FeedPage(listOf(videoItem("a2")), hasNextPage = true, nextCursor = null)
                }
            }
            val model = buildModel(source)
            testDispatcher.scheduler.advanceUntilIdle()

            model.loadMore()
            testDispatcher.scheduler.advanceUntilIdle()

            model.state.value.items.map { it.id } shouldBe listOf("a1", "a2")
            model.state.value.canLoadMore shouldBe false

            // Further scrolling must not restart the head or repeat page 2.
            model.loadMore()
            testDispatcher.scheduler.advanceUntilIdle()
            source.requests shouldBe listOf(1 to null, 2 to "T")
        }

    @Test
    fun `duplicate video ids across pages do not duplicate lazy keys`() = runTest(testDispatcher) {
        val source = RecordingAlbumSource { page, _ ->
            if (page == 1) {
                FeedPage(listOf(videoItem("a1"), videoItem("a2")), hasNextPage = true)
            } else {
                FeedPage(listOf(videoItem("a2"), videoItem("a3")), hasNextPage = false)
            }
        }
        val model = buildModel(source)
        testDispatcher.scheduler.advanceUntilIdle()

        model.loadMore()
        testDispatcher.scheduler.advanceUntilIdle()

        model.state.value.items.map { it.id } shouldBe listOf("a1", "a2", "a3")
    }

    @Test
    fun `first-page failure surfaces the error and retry repeats the same page`() = runTest(testDispatcher) {
        var attempts = 0
        val source = RecordingAlbumSource { page, _ ->
            if (page == 1 && attempts++ == 0) throw IllegalStateException("offline")
            FeedPage(listOf(videoItem("a1")), hasNextPage = false)
        }
        val model = buildModel(source)
        testDispatcher.scheduler.advanceUntilIdle()

        model.state.value.items.shouldBeEmpty()
        model.state.value.error shouldBe "offline"
        model.state.value.isLoading shouldBe false

        model.loadMore()
        testDispatcher.scheduler.advanceUntilIdle()

        source.requests shouldBe listOf(1 to null, 1 to null)
        model.state.value.error shouldBe null
        model.state.value.items.map { it.id } shouldBe listOf("a1")
        model.state.value.canLoadMore shouldBe false
    }

    @Test
    fun `append failure keeps the grid and retry repeats the same page and cursor`() = runTest(testDispatcher) {
        var failed = false
        val source = RecordingAlbumSource { page, _ ->
            if (page == 1) {
                FeedPage(listOf(videoItem("a1")), hasNextPage = true, nextCursor = "T")
            } else {
                if (!failed) {
                    failed = true
                    throw IllegalStateException("timeout")
                }
                FeedPage(listOf(videoItem("a2")), hasNextPage = false)
            }
        }
        val model = buildModel(source)
        testDispatcher.scheduler.advanceUntilIdle()

        model.loadMore()
        testDispatcher.scheduler.advanceUntilIdle()

        model.state.value.items.map { it.id } shouldBe listOf("a1")
        model.state.value.error shouldBe null
        model.state.value.pageError shouldNotBe null
        model.state.value.canLoadMore shouldBe true
        model.state.value.nextPage shouldBe 2
        model.state.value.nextCursor shouldBe "T"

        model.loadMore()
        testDispatcher.scheduler.advanceUntilIdle()

        source.requests shouldBe listOf(1 to null, 2 to "T", 2 to "T")
        model.state.value.pageError shouldBe null
        model.state.value.items.map { it.id } shouldBe listOf("a1", "a2")
        model.state.value.canLoadMore shouldBe false

        model.onPageErrorShown()
        model.state.value.pageError shouldBe null
    }

    @Test
    fun `a source without the browse capability is unsupported, not an empty album`() =
        runTest(testDispatcher) {
            val model = buildModel(PlainFeedSource())
            testDispatcher.scheduler.advanceUntilIdle()

            model.state.value.unsupported shouldBe true
            model.state.value.error shouldBe null
            model.state.value.items.shouldBeEmpty()
            model.state.value.canLoadMore shouldBe false
        }

    @Test
    fun `refresh prepends new head videos without wiping old items or resetting bottom pagination`() =
        runTest(testDispatcher) {
            var refreshTriggered = false
            val source = RecordingAlbumSource { page, _ ->
                if (!refreshTriggered) {
                    when (page) {
                        1 -> FeedPage(listOf(videoItem("a1"), videoItem("a2")), hasNextPage = true, nextCursor = "C2")
                        else -> FeedPage(listOf(videoItem("a3")), hasNextPage = false)
                    }
                } else {
                    when (page) {
                        1 -> FeedPage(
                            listOf(videoItem("n1"), videoItem("n2"), videoItem("a1")),
                            hasNextPage = true,
                            nextCursor = "C_NEW",
                        )
                        else -> FeedPage(listOf(videoItem("a3")), hasNextPage = false)
                    }
                }
            }
            val model = buildModel(source)
            testDispatcher.scheduler.advanceUntilIdle()

            model.state.value.items.map { it.id } shouldBe listOf("a1", "a2")
            model.state.value.nextPage shouldBe 2
            model.state.value.nextCursor shouldBe "C2"
            model.state.value.canLoadMore shouldBe true

            refreshTriggered = true
            model.refresh()
            testDispatcher.scheduler.advanceUntilIdle()

            model.state.value.items.map { it.id } shouldBe listOf("n1", "n2", "a1", "a2")
            model.state.value.refreshResult?.addedCount shouldBe 2
            model.state.value.refreshError shouldBe null
            model.state.value.isRefreshing shouldBe false
            model.state.value.nextPage shouldBe 2
            model.state.value.nextCursor shouldBe "C2"
            model.state.value.canLoadMore shouldBe true

            // Bottom pagination continues from page 2 / cursor C2 without duplicates.
            model.loadMore()
            testDispatcher.scheduler.advanceUntilIdle()
            model.state.value.items.map { it.id } shouldBe listOf("n1", "n2", "a1", "a2", "a3")
            model.state.value.canLoadMore shouldBe false
        }

    @Test
    fun `refresh walks multiple head pages until hitting a known video and respects the page cap`() =
        runTest(testDispatcher) {
            var headUpdated = false
            val source = RecordingAlbumSource { page, _ ->
                if (!headUpdated) {
                    FeedPage(listOf(videoItem("old1")), hasNextPage = true)
                } else {
                    when (page) {
                        1 -> FeedPage(listOf(videoItem("new1"), videoItem("new2")), hasNextPage = true)
                        2 -> FeedPage(listOf(videoItem("new3"), videoItem("new4")), hasNextPage = true)
                        3 -> FeedPage(listOf(videoItem("new5"), videoItem("new6")), hasNextPage = true)
                        else -> FeedPage(listOf(videoItem("new7")), hasNextPage = false)
                    }
                }
            }
            val model = buildModel(source)
            testDispatcher.scheduler.advanceUntilIdle()

            headUpdated = true
            model.refresh()
            testDispatcher.scheduler.advanceUntilIdle()

            // Capped at 3 head pages; old1 remains at the bottom.
            model.state.value.items.map { it.id } shouldBe
                listOf("new1", "new2", "new3", "new4", "new5", "new6", "old1")
            model.state.value.refreshResult?.addedCount shouldBe 6
        }

    @Test
    fun `refresh with no new videos preserves items and reports zero addedCount`() = runTest(testDispatcher) {
        val source = RecordingAlbumSource { _, _ ->
            FeedPage(listOf(videoItem("a1"), videoItem("a2")), hasNextPage = false)
        }
        val model = buildModel(source)
        testDispatcher.scheduler.advanceUntilIdle()

        model.refresh()
        testDispatcher.scheduler.advanceUntilIdle()

        model.state.value.items.map { it.id } shouldBe listOf("a1", "a2")
        model.state.value.refreshResult?.addedCount shouldBe 0
        model.state.value.isRefreshing shouldBe false
    }

    @Test
    fun `refresh failure keeps existing items intact and surfaces refreshError`() = runTest(testDispatcher) {
        var shouldFail = false
        val source = RecordingAlbumSource { _, _ ->
            if (shouldFail) throw IllegalStateException("refresh failed")
            FeedPage(listOf(videoItem("a1"), videoItem("a2")), hasNextPage = true)
        }
        val model = buildModel(source)
        testDispatcher.scheduler.advanceUntilIdle()

        shouldFail = true
        model.refresh()
        testDispatcher.scheduler.advanceUntilIdle()

        model.state.value.items.map { it.id } shouldBe listOf("a1", "a2")
        model.state.value.refreshError shouldBe "refresh failed"
        model.state.value.isRefreshing shouldBe false
        model.state.value.canLoadMore shouldBe true

        model.onRefreshErrorShown()
        model.state.value.refreshError shouldBe null
    }

    @Test
    fun `refresh on empty album populates items and initializes pagination`() = runTest(testDispatcher) {
        var emptyInitial = true
        val source = RecordingAlbumSource { page, _ ->
            if (emptyInitial) {
                FeedPage(emptyList(), hasNextPage = false)
            } else {
                when (page) {
                    1 -> FeedPage(listOf(videoItem("a1")), hasNextPage = true, nextCursor = "C1")
                    else -> FeedPage(listOf(videoItem("a2")), hasNextPage = false)
                }
            }
        }
        val model = buildModel(source)
        testDispatcher.scheduler.advanceUntilIdle()
        model.state.value.items.shouldBeEmpty()

        emptyInitial = false
        model.refresh()
        testDispatcher.scheduler.advanceUntilIdle()

        model.state.value.items.map { it.id } shouldBe listOf("a1")
        model.state.value.refreshResult?.addedCount shouldBe 1
        model.state.value.nextPage shouldBe 2
        model.state.value.nextCursor shouldBe "C1"
        model.state.value.canLoadMore shouldBe true
    }

    @Test
    fun `watch history populates fallback watchDurations for same source only`() = runTest(testDispatcher) {
        val watchRepo = FakeReelsWatchRepository()
        val source = RecordingAlbumSource { _, _ ->
            FeedPage(listOf(videoItem("v1"), videoItem("v2")), hasNextPage = false)
        }
        val model = buildModel(source, watchRepository = watchRepo)
        testDispatcher.scheduler.advanceUntilIdle()

        watchRepo.upsert(
            ReelsWatchEntry(
                videoId = "v1",
                sourceId = source.id,
                title = "V1",
                author = null,
                videoUrl = "https://example.com/v1.mp4",
                posterUrl = null,
                webUrl = null,
                positionMs = 5_000L,
                durationSec = 42.0,
                watchedAt = Date(),
            ),
        )
        watchRepo.upsert(
            ReelsWatchEntry(
                videoId = "v2",
                sourceId = source.id + 1,
                title = "Other Source",
                author = null,
                videoUrl = "https://example.com/v2.mp4",
                posterUrl = null,
                webUrl = null,
                positionMs = 1_000L,
                durationSec = 99.0,
                watchedAt = Date(),
            ),
        )
        testDispatcher.scheduler.advanceUntilIdle()

        model.state.value.watchDurations shouldBe mapOf("v1" to 42.0f)
    }

    @Test
    fun `formatReelsDuration handles null, non-positive, sub-second, mm_ss, and h_mm_ss`() {
        formatReelsDuration(null) shouldBe null
        formatReelsDuration(0f) shouldBe null
        formatReelsDuration(-5f) shouldBe null
        formatReelsDuration(Float.NaN) shouldBe null
        formatReelsDuration(0.4f) shouldBe "0:01"
        formatReelsDuration(15f) shouldBe "0:15"
        formatReelsDuration(75f) shouldBe "1:15"
        formatReelsDuration(3661f) shouldBe "1:01:01"
    }

    @Test
    fun `loadMoreBatch fetches multiple pages up to targetAdditionalItems and highlights newly loaded ids`() =
        runTest(testDispatcher) {
            val source = RecordingAlbumSource { page, _ ->
                when (page) {
                    1 -> FeedPage(listOf(videoItem("p1_1"), videoItem("p1_2")), hasNextPage = true, nextCursor = "C2")
                    2 -> FeedPage(listOf(videoItem("p2_1"), videoItem("p2_2")), hasNextPage = true, nextCursor = "C3")
                    3 -> FeedPage(listOf(videoItem("p3_1"), videoItem("p3_2")), hasNextPage = true, nextCursor = "C4")
                    else -> FeedPage(listOf(videoItem("p4_1")), hasNextPage = false)
                }
            }
            val model = buildModel(source)
            testDispatcher.scheduler.advanceUntilIdle()

            model.state.value.items.map { it.id } shouldBe listOf("p1_1", "p1_2")

            model.loadMoreBatch(
                targetAdditionalItems = 4,
                maxPages = 5,
                silentErrors = false,
                highlightNew = true,
                scrollToNew = true,
            )
            testDispatcher.scheduler.advanceUntilIdle()

            source.requests shouldBe listOf(1 to null, 2 to "C2", 3 to "C3")
            model.state.value.items.map { it.id } shouldBe listOf("p1_1", "p1_2", "p2_1", "p2_2", "p3_1", "p3_2")
            model.state.value.newlyLoadedIds shouldBe setOf("p2_1", "p2_2", "p3_1", "p3_2")
            model.state.value.batchLoadResult?.addedCount shouldBe 4
            model.state.value.batchLoadResult?.scrollToNew shouldBe true
            model.state.value.isBatchLoading shouldBe false
            model.state.value.isLoading shouldBe false
            model.state.value.canLoadMore shouldBe true
        }

    @Test
    fun `loadMoreBatch respects maxPages cap and stops when canLoadMore becomes false`() =
        runTest(testDispatcher) {
            val source = RecordingAlbumSource { page, _ ->
                when (page) {
                    1 -> FeedPage(listOf(videoItem("p1")), hasNextPage = true)
                    2 -> FeedPage(listOf(videoItem("p2")), hasNextPage = true)
                    3 -> FeedPage(listOf(videoItem("p3")), hasNextPage = false)
                    else -> FeedPage(listOf(videoItem("p4")), hasNextPage = false)
                }
            }
            val model = buildModel(source)
            testDispatcher.scheduler.advanceUntilIdle()

            model.loadMoreBatch(targetAdditionalItems = 100, maxPages = 5)
            testDispatcher.scheduler.advanceUntilIdle()

            source.requests shouldBe listOf(1 to null, 2 to null, 3 to null)
            model.state.value.items.map { it.id } shouldBe listOf("p1", "p2", "p3")
            model.state.value.canLoadMore shouldBe false
            model.state.value.batchLoadResult?.addedCount shouldBe 2
        }

    @Test
    fun `loadMoreBatch with highlightNew false skips newlyLoadedIds and batchLoadResult`() =
        runTest(testDispatcher) {
            val source = RecordingAlbumSource { page, _ ->
                when (page) {
                    1 -> FeedPage(listOf(videoItem("p1")), hasNextPage = true)
                    else -> FeedPage(listOf(videoItem("p2")), hasNextPage = false)
                }
            }
            val model = buildModel(source)
            testDispatcher.scheduler.advanceUntilIdle()

            model.loadMoreBatch(
                targetAdditionalItems = 10,
                maxPages = 2,
                silentErrors = true,
                highlightNew = false,
                scrollToNew = false,
            )
            testDispatcher.scheduler.advanceUntilIdle()

            model.state.value.items.map { it.id } shouldBe listOf("p1", "p2")
            model.state.value.newlyLoadedIds shouldBe emptySet()
            model.state.value.batchLoadResult shouldBe null
        }

    @Test
    fun `loadMoreBatch partial error keeps loaded pages and emits partial batchLoadResult`() =
        runTest(testDispatcher) {
            val source = RecordingAlbumSource { page, _ ->
                when (page) {
                    1 -> FeedPage(listOf(videoItem("p1")), hasNextPage = true)
                    2 -> FeedPage(listOf(videoItem("p2")), hasNextPage = true)
                    else -> throw IllegalStateException("network drop")
                }
            }
            val model = buildModel(source)
            testDispatcher.scheduler.advanceUntilIdle()

            model.loadMoreBatch(targetAdditionalItems = 10, maxPages = 5, silentErrors = false, highlightNew = true)
            testDispatcher.scheduler.advanceUntilIdle()

            model.state.value.items.map { it.id } shouldBe listOf("p1", "p2")
            model.state.value.newlyLoadedIds shouldBe setOf("p2")
            model.state.value.batchLoadResult?.addedCount shouldBe 1
            model.state.value.pageError shouldBe null
            model.state.value.isBatchLoading shouldBe false
        }

    @Test
    fun `loadMoreBatch first-page error surfaces pageError unless silentErrors is true`() =
        runTest(testDispatcher) {
            var failCount = 0
            val source = RecordingAlbumSource { page, _ ->
                if (page == 1) {
                    FeedPage(listOf(videoItem("p1")), hasNextPage = true)
                } else {
                    failCount++
                    throw IllegalStateException("rate limited")
                }
            }
            val model = buildModel(source)
            testDispatcher.scheduler.advanceUntilIdle()

            // Silent error: no pageError surfaced
            model.loadMoreBatch(targetAdditionalItems = 10, maxPages = 5, silentErrors = true)
            testDispatcher.scheduler.advanceUntilIdle()
            model.state.value.pageError shouldBe null
            model.state.value.isBatchLoading shouldBe false

            // Non-silent error: pageError surfaced
            model.loadMoreBatch(targetAdditionalItems = 10, maxPages = 5, silentErrors = false)
            testDispatcher.scheduler.advanceUntilIdle()
            model.state.value.pageError shouldBe "rate limited"
            model.state.value.isBatchLoading shouldBe false
            failCount shouldBe 2
        }

    @Test
    fun `markNewItemSeen clears only the tapped video id from newlyLoadedIds`() =
        runTest(testDispatcher) {
            val source = RecordingAlbumSource { page, _ ->
                when (page) {
                    1 -> FeedPage(listOf(videoItem("p1")), hasNextPage = true)
                    else -> FeedPage(listOf(videoItem("p2"), videoItem("p3")), hasNextPage = false)
                }
            }
            val model = buildModel(source)
            testDispatcher.scheduler.advanceUntilIdle()

            model.loadMoreBatch(targetAdditionalItems = 10, maxPages = 2, highlightNew = true)
            testDispatcher.scheduler.advanceUntilIdle()
            model.state.value.newlyLoadedIds shouldBe setOf("p2", "p3")

            model.markNewItemSeen("p2")
            model.state.value.newlyLoadedIds shouldBe setOf("p3")
        }

    @Test
    fun `refresh with new videos updates newlyLoadedIds with prepended video ids`() =
        runTest(testDispatcher) {
            var updated = false
            val source = RecordingAlbumSource { _, _ ->
                if (!updated) {
                    FeedPage(listOf(videoItem("a1")), hasNextPage = false)
                } else {
                    FeedPage(listOf(videoItem("n1"), videoItem("a1")), hasNextPage = false)
                }
            }
            val model = buildModel(source)
            testDispatcher.scheduler.advanceUntilIdle()

            updated = true
            model.refresh()
            testDispatcher.scheduler.advanceUntilIdle()

            model.state.value.items.map { it.id } shouldBe listOf("n1", "a1")
            model.state.value.newlyLoadedIds shouldBe setOf("n1")
        }

    @Test
    fun `re-entering album with shared session cache restores items and cursor without network requests`() =
        runTest(testDispatcher) {
            val source = RecordingAlbumSource { page, cursor ->
                when {
                    page == 1 && cursor == null -> FeedPage(
                        videos = listOf(videoItem("p1"), videoItem("p2")),
                        hasNextPage = true,
                        nextCursor = "c2",
                    )
                    cursor == "c2" -> FeedPage(
                        videos = listOf(videoItem("p3"), videoItem("p4")),
                        hasNextPage = true,
                        nextCursor = "c3",
                    )
                    else -> FeedPage(
                        videos = listOf(videoItem("p5")),
                        hasNextPage = false,
                        nextCursor = null,
                    )
                }
            }
            val cache = ReelsAlbumSessionCache()

            val firstVisit = buildModel(source, sessionCache = cache)
            testDispatcher.scheduler.advanceUntilIdle()
            firstVisit.loadMoreBatch(targetAdditionalItems = 2, maxPages = 2)
            testDispatcher.scheduler.advanceUntilIdle()

            source.requests shouldBe listOf(1 to null, 2 to "c2")
            firstVisit.state.value.items.map { it.id } shouldBe listOf("p1", "p2", "p3", "p4")

            // Re-enter the same album with a brand-new ScreenModel sharing the session cache
            val secondVisit = buildModel(source, sessionCache = cache)
            testDispatcher.scheduler.advanceUntilIdle()

            // Zero additional requests on re-entry, exact items + pagination cursor restored
            source.requests shouldBe listOf(1 to null, 2 to "c2")
            secondVisit.state.value.items.map { it.id } shouldBe listOf("p1", "p2", "p3", "p4")
            secondVisit.state.value.nextPage shouldBe 3
            secondVisit.state.value.nextCursor shouldBe "c3"
            secondVisit.state.value.cursorMode shouldBe true
            secondVisit.state.value.canLoadMore shouldBe true

            // Loading more continues seamlessly from the restored cursor
            secondVisit.loadMore()
            testDispatcher.scheduler.advanceUntilIdle()
            source.requests shouldBe listOf(1 to null, 2 to "c2", 3 to "c3")
            secondVisit.state.value.items.map { it.id } shouldBe listOf("p1", "p2", "p3", "p4", "p5")
            secondVisit.state.value.canLoadMore shouldBe false
        }

    @Test
    fun `applySourceFilters invalidates session cache and reloads from start`() =
        runTest(testDispatcher) {
            var generation = 0
            val source = RecordingAlbumSource { _, _ ->
                generation++
                FeedPage(listOf(videoItem("gen-$generation")), hasNextPage = false)
            }
            val cache = ReelsAlbumSessionCache()

            val model = buildModel(source, sessionCache = cache)
            testDispatcher.scheduler.advanceUntilIdle()
            model.state.value.items.map { it.id } shouldBe listOf("gen-1")

            model.applySourceFilters()
            testDispatcher.scheduler.advanceUntilIdle()
            model.state.value.items.map { it.id } shouldBe listOf("gen-2")

            // Next re-entry gets the newly cached gen-2 snapshot, not stale gen-1
            val reopened = buildModel(source, sessionCache = cache)
            testDispatcher.scheduler.advanceUntilIdle()
            reopened.state.value.items.map { it.id } shouldBe listOf("gen-2")
            source.requests.size shouldBe 2
        }

    @Test
    fun `expired session cache entry triggers fresh load on re-entry`() =
        runTest(testDispatcher) {
            var nowMs = 1_000L
            var generation = 0
            val source = RecordingAlbumSource { _, _ ->
                generation++
                FeedPage(listOf(videoItem("v-$generation")), hasNextPage = false)
            }
            val cache = ReelsAlbumSessionCache(
                maxEntries = 4,
                ttlMs = 60_000L,
                nowEpochMs = { nowMs },
            )

            val first = buildModel(source, sessionCache = cache)
            testDispatcher.scheduler.advanceUntilIdle()
            first.state.value.items.map { it.id } shouldBe listOf("v-1")

            // Advance past TTL
            nowMs += 61_000L
            val second = buildModel(source, sessionCache = cache)
            testDispatcher.scheduler.advanceUntilIdle()
            second.state.value.items.map { it.id } shouldBe listOf("v-2")
            source.requests.size shouldBe 2
        }

    @Test
    fun `session cache evicts least recently used album beyond maxEntries`() =
        runTest(testDispatcher) {
            val source = RecordingAlbumSource { _, _ ->
                FeedPage(listOf(videoItem("x1")), hasNextPage = false)
            }
            val cache = ReelsAlbumSessionCache(maxEntries = 2)

            buildModel(source, albumId = "a", sessionCache = cache)
            testDispatcher.scheduler.advanceUntilIdle()
            buildModel(source, albumId = "b", sessionCache = cache)
            testDispatcher.scheduler.advanceUntilIdle()
            // Touch "a" so "b" becomes LRU
            buildModel(source, albumId = "a", sessionCache = cache)
            testDispatcher.scheduler.advanceUntilIdle()
            source.requests.size shouldBe 2

            // Adding "c" evicts "b"
            buildModel(source, albumId = "c", sessionCache = cache)
            testDispatcher.scheduler.advanceUntilIdle()
            source.requests.size shouldBe 3

            // "a" is still cached (0 requests), "b" must re-fetch (+1 request)
            buildModel(source, albumId = "a", sessionCache = cache)
            testDispatcher.scheduler.advanceUntilIdle()
            source.requests.size shouldBe 3

            buildModel(source, albumId = "b", sessionCache = cache)
            testDispatcher.scheduler.advanceUntilIdle()
            source.requests.size shouldBe 4
        }

    @Test
    fun `requestVisibleMetadataEnrichment updates visible and sibling clip posters and durations and caches them`() =
        runTest(testDispatcher) {
            val enrichCalls = mutableListOf<List<String>>()
            val source = object : AnimeFeedSource, AnimeFeedBrowseSource, AnimeFeedItemMetadataResolverSource {
                override val id: Long = 5099L
                override val name: String = "Lazy Erome Like"
                override val lang: String = "all"

                override suspend fun getFeed(page: Int, cursor: String?, filters: AnimeFilterList): FeedPage =
                    FeedPage(emptyList(), false)

                override suspend fun getBrowseCategories(page: Int, cursor: String?): FeedCategoryPage =
                    FeedCategoryPage(emptyList(), false)

                override suspend fun getCategoryFeed(categoryId: String, page: Int, cursor: String?): FeedPage =
                    FeedPage(
                        videos = listOf(
                            ShortVideoItem(id = "ALB1:v:_0", videoUrl = "", posterUrl = "https://ex/album1.jpg"),
                            ShortVideoItem(id = "ALB1:v:_1", videoUrl = "", posterUrl = "https://ex/album1.jpg"),
                        ),
                        hasNextPage = false,
                    )

                override suspend fun resolveItemMetadata(itemIds: List<String>): Map<String, FeedItemMetadataPatch> {
                    enrichCalls += itemIds
                    // Resolving ALB1:v:_0 enriches BOTH clips from ALB1 at once
                    return mapOf(
                        "ALB1:v:_0" to FeedItemMetadataPatch(
                            posterUrl = "https://ex/clip0.jpg",
                            durationSec = 75f,
                        ),
                        "ALB1:v:_1" to FeedItemMetadataPatch(
                            posterUrl = "https://ex/clip1.jpg",
                            durationSec = 142f,
                        ),
                    )
                }
            }
            val cache = ReelsAlbumSessionCache()
            val model = buildModel(source, sessionCache = cache)
            testDispatcher.scheduler.advanceUntilIdle()

            model.requestVisibleMetadataEnrichment(listOf("ALB1:v:_0"))
            testDispatcher.scheduler.advanceUntilIdle()

            enrichCalls shouldBe listOf(listOf("ALB1:v:_0"))
            model.state.value.items[0].posterUrl shouldBe "https://ex/clip0.jpg"
            model.state.value.items[0].durationSec shouldBe 75f
            model.state.value.items[1].posterUrl shouldBe "https://ex/clip1.jpg"
            model.state.value.items[1].durationSec shouldBe 142f

            // Requesting sibling ALB1:v:_1 triggers zero extra network calls because it was already enriched
            model.requestVisibleMetadataEnrichment(listOf("ALB1:v:_1"))
            testDispatcher.scheduler.advanceUntilIdle()
            enrichCalls.size shouldBe 1

            // Re-entering the album restores enriched posters, durations, and enrichedItemIds
            val reopened = buildModel(source, sessionCache = cache)
            testDispatcher.scheduler.advanceUntilIdle()
            reopened.state.value.items[0].posterUrl shouldBe "https://ex/clip0.jpg"
            reopened.state.value.items[0].durationSec shouldBe 75f
            reopened.requestVisibleMetadataEnrichment(listOf("ALB1:v:_0", "ALB1:v:_1"))
            testDispatcher.scheduler.advanceUntilIdle()
            enrichCalls.size shouldBe 1
        }

    @Test
    fun `requestVisibleMetadataEnrichment backs off on 429 cooldown and retries after cooldown expires`() =
        runTest(testDispatcher) {
            var nowMs = 10_000L
            var attempts = 0
            val source = object : AnimeFeedSource, AnimeFeedBrowseSource, AnimeFeedItemMetadataResolverSource {
                override val id: Long = 5098L
                override val name: String = "RateLimited Enrich"
                override val lang: String = "all"

                override suspend fun getFeed(page: Int, cursor: String?, filters: AnimeFilterList): FeedPage =
                    FeedPage(emptyList(), false)

                override suspend fun getBrowseCategories(page: Int, cursor: String?): FeedCategoryPage =
                    FeedCategoryPage(emptyList(), false)

                override suspend fun getCategoryFeed(categoryId: String, page: Int, cursor: String?): FeedPage =
                    FeedPage(
                        videos = listOf(
                            ShortVideoItem(id = "ALB2:v:_0", videoUrl = "", posterUrl = "https://ex/album2.jpg"),
                        ),
                        hasNextPage = false,
                    )

                override suspend fun resolveItemMetadata(itemIds: List<String>): Map<String, FeedItemMetadataPatch> {
                    attempts++
                    if (attempts == 1) throw IllegalStateException("HTTP 429 Too Many Requests")
                    return mapOf(
                        "ALB2:v:_0" to FeedItemMetadataPatch(
                            posterUrl = "https://ex/real2.jpg",
                            durationSec = 95f,
                        ),
                    )
                }
            }
            val model = buildModel(source, metadataNowMs = { nowMs })
            testDispatcher.scheduler.advanceUntilIdle()

            // First attempt hits 429 -> enters cooldown, keeps placeholder poster without surfacing error
            model.requestVisibleMetadataEnrichment(listOf("ALB2:v:_0"))
            testDispatcher.scheduler.advanceUntilIdle()
            attempts shouldBe 1
            model.state.value.items[0].posterUrl shouldBe "https://ex/album2.jpg"
            model.state.value.error shouldBe null
            model.state.value.pageError shouldBe null

            // During cooldown -> skipped
            nowMs += 5_000L
            model.requestVisibleMetadataEnrichment(listOf("ALB2:v:_0"))
            testDispatcher.scheduler.advanceUntilIdle()
            attempts shouldBe 1

            // After cooldown -> succeeds
            nowMs += ALBUM_ENRICH_RATE_LIMIT_COOLDOWN_MS
            model.requestVisibleMetadataEnrichment(listOf("ALB2:v:_0"))
            testDispatcher.scheduler.advanceUntilIdle()
            attempts shouldBe 2
            model.state.value.items[0].posterUrl shouldBe "https://ex/real2.jpg"
            model.state.value.items[0].durationSec shouldBe 95f
        }

    @Test
    fun `cycleGridColumns cycles 3 to 4 to 2 to 3 and recordOpenedVideo tracks last visited item`() =
        runTest(testDispatcher) {
            val now = 5_000L
            val source = RecordingAlbumSource { _, _ ->
                FeedPage(listOf(videoItem("v1"), videoItem("v2"), videoItem("v3")), hasNextPage = false)
            }
            val model = buildModel(source, metadataNowMs = { now })
            testDispatcher.scheduler.advanceUntilIdle()

            model.state.value.gridColumns shouldBe 3
            model.cycleGridColumns()
            model.state.value.gridColumns shouldBe 4
            model.cycleGridColumns()
            model.state.value.gridColumns shouldBe 2
            model.cycleGridColumns()
            model.state.value.gridColumns shouldBe 3

            model.recordOpenedVideo("v2")
            model.state.value.lastOpenedVideoId shouldBe "v2"
            model.state.value.lastOpenedAtMs shouldBe 5_000L
        }

    @Test
    fun `resolveAlbumLastVisitedIndex prefers freshest timestamp and computeAlbumWatchTrackMarkers quantizes`() {
        val items = (0 until 100).map { videoItem("v$it") }

        resolveAlbumLastVisitedIndex(
            items = items,
            watchTimestamps = mapOf("v40" to 2_000L, "v5" to 500L),
            lastOpenedVideoId = "v10",
            lastOpenedAtMs = 1_000L,
            watchedIds = setOf("v5", "v40"),
        ) shouldBe 40

        resolveAlbumLastVisitedIndex(
            items = items,
            watchTimestamps = mapOf("v40" to 2_000L),
            lastOpenedVideoId = "v75",
            lastOpenedAtMs = 3_000L,
            watchedIds = setOf("v40"),
        ) shouldBe 75

        resolveAlbumLastVisitedIndex(
            items = items,
            watchTimestamps = emptyMap(),
            lastOpenedVideoId = null,
            lastOpenedAtMs = 0L,
            watchedIds = setOf("v12", "v88"),
        ) shouldBe 88

        val markers = computeAlbumWatchTrackMarkers(
            totalItems = 100,
            watchedIndices = listOf(0, 1, 50, 99),
            lastVisitedIndex = 50,
            maxBuckets = 20,
        )
        markers.watchedFractions.first() shouldBe 0f
        markers.watchedFractions.last() shouldBe 1f
        markers.lastVisitedFraction shouldBe (50f / 99f)
    }

    private class FakeAlbumRepository : ReelsAlbumRepository {
        private val albums = mutableMapOf<Pair<String, Long>, ReelsAlbum>()
        private val bySource = mutableMapOf<Long, MutableStateFlow<List<ReelsAlbum>>>()

        private fun flowOf(sourceId: Long): MutableStateFlow<List<ReelsAlbum>> =
            bySource.getOrPut(sourceId) { MutableStateFlow(albums.values.filter { it.sourceId == sourceId }) }

        private fun publish(sourceId: Long) {
            bySource[sourceId]?.value = albums.values.filter { it.sourceId == sourceId }
        }

        override fun subscribeBySource(sourceId: Long): Flow<List<ReelsAlbum>> = flowOf(sourceId)

        override suspend fun getBySource(sourceId: Long): List<ReelsAlbum> =
            albums.values.filter { it.sourceId == sourceId }

        override suspend fun insert(album: ReelsAlbum) {
            albums[album.albumId to album.sourceId] = album
            publish(album.sourceId)
        }

        override suspend fun delete(sourceId: Long, albumId: String) {
            albums.remove(albumId to sourceId)
            publish(sourceId)
        }

        override suspend fun deleteBySource(sourceId: Long) {
            albums.keys.filter { it.second == sourceId }.forEach { albums.remove(it) }
            publish(sourceId)
        }

        override fun subscribeWatched(sourceId: Long): Flow<Set<String>> = MutableStateFlow(emptySet())

        override suspend fun markWatched(sourceId: Long, videoId: String) = Unit

        override suspend fun unmarkWatched(sourceId: Long, videoId: String) = Unit

        override suspend fun deleteWatchedBySource(sourceId: Long) = Unit
    }

    private class FakeReelsWatchRepository : ReelsWatchRepository {
        private val entries = mutableMapOf<Pair<String, Long>, ReelsWatchEntry>()
        private val flow = MutableStateFlow<List<ReelsWatchEntry>>(emptyList())

        override fun subscribeAll(): Flow<List<ReelsWatchEntry>> = flow

        override suspend fun getByVideo(videoId: String, sourceId: Long): ReelsWatchEntry? =
            entries[videoId to sourceId]

        override suspend fun upsert(entry: ReelsWatchEntry) {
            entries[entry.videoId to entry.sourceId] = entry
            flow.value = entries.values.toList()
        }

        override suspend fun delete(videoId: String, sourceId: Long) {
            entries.remove(videoId to sourceId)
            flow.value = entries.values.toList()
        }

        override suspend fun deleteAll() {
            entries.clear()
            flow.value = emptyList()
        }
    }
}
