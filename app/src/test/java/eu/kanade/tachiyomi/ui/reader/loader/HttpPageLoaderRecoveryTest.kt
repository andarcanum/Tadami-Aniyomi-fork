package eu.kanade.tachiyomi.ui.reader.loader

import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.tachiyomi.data.cache.ChapterCache
import eu.kanade.tachiyomi.source.model.Page
import eu.kanade.tachiyomi.source.online.HttpSource
import eu.kanade.tachiyomi.ui.reader.ReaderPreloadManager
import eu.kanade.tachiyomi.ui.reader.model.ReaderChapter
import eu.kanade.tachiyomi.ui.reader.model.ReaderPage
import eu.kanade.tachiyomi.ui.reader.setting.ReaderPreferences
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.justRun
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.unmockkObject
import io.mockk.verify
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import okio.BufferedSource
import okio.Source
import okio.Timeout
import okio.blackholeSink
import okio.buffer
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import tachiyomi.core.common.util.system.ImageUtil
import tachiyomi.domain.items.chapter.model.Chapter
import java.io.ByteArrayInputStream
import java.io.IOException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

class HttpPageLoaderRecoveryTest {

    @BeforeEach
    fun setUpPreloadManager() {
        mockkObject(ReaderPreloadManager)
        every { ReaderPreloadManager.dynamicPreloadPagesAfter } returns 1
    }

    @AfterEach
    fun tearDownPreloadManager() {
        unmockkObject(ReaderPreloadManager)
    }

    private fun createResponse(url: String, payload: ByteArray = ByteArray(16) { 1 }): Response {
        return Response.Builder()
            .request(Request.Builder().url(url).build())
            .protocol(Protocol.HTTP_1_1)
            .code(200)
            .message("OK")
            .body(payload.toResponseBody("image/png".toMediaType()))
            .build()
    }

    private fun createReaderPreferences(): ReaderPreferences {
        return mockk<ReaderPreferences>().also { prefs ->
            every { prefs.preloadPagesBefore() } returns mockk { every { get() } returns 1 }
            every { prefs.webtoonSmartFit() } returns mockk { every { get() } returns false }
            every { prefs.cropBordersWebtoon() } returns mockk { every { get() } returns false }
        }
    }

    private fun createSourcePreferences(): SourcePreferences {
        return mockk<SourcePreferences>().also { prefs ->
            every { prefs.dataSaver() } returns mockk {
                every { get() } returns SourcePreferences.DataSaver.NONE
            }
        }
    }

    @Test
    fun `cancelling one overlapping loadPage keeps page queued for remaining subscriber`(): Unit = runBlocking {
        val blocker = CompletableDeferred<Unit>()
        val source = mockk<HttpSource>()
        every { source.baseUrl } returns "https://example.org"
        coEvery { source.getImage(any()) } coAnswers {
            val p = firstArg<Page>()
            if (p.index < 4) {
                blocker.await()
            }
            createResponse(p.imageUrl!!)
        }

        val chapterCache = mockk<ChapterCache>()
        every { chapterCache.isImageInCache(any()) } returns false
        justRun { chapterCache.putImageToCache(any(), any()) }
        every { chapterCache.openImageStream(any()) } answers { ByteArrayInputStream(ByteArray(16)) }
        every { chapterCache.removeImageFromCache(any()) } returns true
        justRun { chapterCache.putPageListToCache(any(), any()) }

        val chapter = ReaderChapter(
            Chapter.create().copy(id = 10L, mangaId = 1L, url = "https://example.org/ch-10"),
        )
        // Use 12 pages so target page 10 lies outside the preload window of busy pages 0..3.
        val pages = (0..11).map { idx ->
            ReaderPage(idx, "https://example.org/p$idx", "https://example.org/img-$idx.png").also {
                it.chapter = chapter
            }
        }
        chapter.state = ReaderChapter.State.Loaded(pages)

        val loader = HttpPageLoader(
            chapter = chapter,
            source = source,
            chapterCache = chapterCache,
            sourcePreferences = createSourcePreferences(),
            readerPreferences = createReaderPreferences(),
        )

        try {
            // Occupy all 4 worker slots with pages 0..3 so page 10 stays queued in the priority queue.
            val busyJobs = (0..3).map { i -> launch { loader.loadPage(pages[i]) } }
            withTimeout(5_000L) {
                (0..3).forEach { i ->
                    pages[i].statusFlow.first { it == Page.State.DOWNLOAD_IMAGE }
                }
            }

            // Two holders subscribe to page 10 concurrently; cancelling the first must not cancel the second.
            val firstSubscriber = launch { loader.loadPage(pages[10]) }
            val secondSubscriber = launch { loader.loadPage(pages[10]) }
            kotlinx.coroutines.delay(50L)

            firstSubscriber.cancel()
            kotlinx.coroutines.delay(50L)

            // Release workers: page 10 must still be picked up and reach READY.
            blocker.complete(Unit)
            withTimeout(5_000L) {
                pages[10].statusFlow.first { it == Page.State.READY }
            }
            pages[10].status shouldBe Page.State.READY

            secondSubscriber.cancel()
            busyJobs.forEach { it.cancel() }
        } finally {
            blocker.complete(Unit)
            loader.recycle()
        }
    }

    @Test
    fun `retryPage evicts stale cache entry and resets metadata before redownloading`(): Unit = runBlocking {
        val downloads = AtomicInteger(0)
        val source = mockk<HttpSource>()
        every { source.baseUrl } returns "https://example.org"
        coEvery { source.getImage(any()) } answers {
            downloads.incrementAndGet()
            createResponse(firstArg<Page>().imageUrl!!)
        }

        val cachedUrls = mutableSetOf("https://example.org/corrupt.png")
        val chapterCache = mockk<ChapterCache>()
        every { chapterCache.isImageInCache(any()) } answers { firstArg<String>() in cachedUrls }
        every { chapterCache.removeImageFromCache(any()) } answers { cachedUrls.remove(firstArg()) }
        every { chapterCache.putImageToCache(any(), any()) } answers {
            cachedUrls.add(firstArg())
        }
        every { chapterCache.openImageStream(any()) } answers { ByteArrayInputStream(ByteArray(16)) }
        justRun { chapterCache.putPageListToCache(any(), any()) }

        val chapter = ReaderChapter(
            Chapter.create().copy(id = 11L, mangaId = 1L, url = "https://example.org/ch-11"),
        )
        val page = ReaderPage(0, "https://example.org/p0", "https://example.org/corrupt.png").apply {
            this.chapter = chapter
            status = Page.State.READY
            imageDimensions = ImageUtil.ImageDimensions(800, 1200)
            isAnimatedImage = true
        }
        chapter.state = ReaderChapter.State.Loaded(listOf(page))

        val loader = HttpPageLoader(
            chapter = chapter,
            source = source,
            chapterCache = chapterCache,
            sourcePreferences = createSourcePreferences(),
            readerPreferences = createReaderPreferences(),
        )

        try {
            loader.retryPage(page)

            withTimeout(5_000L) {
                page.statusFlow.first { it == Page.State.READY && downloads.get() >= 1 }
            }
            verify(exactly = 1) { chapterCache.removeImageFromCache("https://example.org/corrupt.png") }
            coVerify(exactly = 1) { source.getImage(page) }
            page.isAnimatedImage shouldBe false
        } finally {
            loader.recycle()
        }
    }

    @Test
    fun `retryPage recovers orphaned page stuck in QUEUE`(): Unit = runBlocking {
        val source = mockk<HttpSource>()
        every { source.baseUrl } returns "https://example.org"
        coEvery { source.getImage(any()) } answers { createResponse(firstArg<Page>().imageUrl!!) }

        val chapterCache = mockk<ChapterCache>()
        every { chapterCache.isImageInCache(any()) } returns false
        every { chapterCache.removeImageFromCache(any()) } returns false
        justRun { chapterCache.putImageToCache(any(), any()) }
        every { chapterCache.openImageStream(any()) } answers { ByteArrayInputStream(ByteArray(16)) }
        justRun { chapterCache.putPageListToCache(any(), any()) }

        val chapter = ReaderChapter(
            Chapter.create().copy(id = 12L, mangaId = 1L, url = "https://example.org/ch-12"),
        )
        val orphanedPage = ReaderPage(0, "https://example.org/p0", "https://example.org/orphan.png").apply {
            this.chapter = chapter
            status = Page.State.QUEUE
        }
        chapter.state = ReaderChapter.State.Loaded(listOf(orphanedPage))

        val loader = HttpPageLoader(
            chapter = chapter,
            source = source,
            chapterCache = chapterCache,
            sourcePreferences = createSourcePreferences(),
            readerPreferences = createReaderPreferences(),
        )

        try {
            loader.retryPage(orphanedPage)
            withTimeout(5_000L) {
                orphanedPage.statusFlow.first { it == Page.State.READY }
            }
            orphanedPage.status shouldBe Page.State.READY
        } finally {
            loader.recycle()
        }
    }

    @Test
    fun `stall watchdog fails hung download without killing worker pool`(): Unit = runBlocking {
        val source = mockk<HttpSource>()
        every { source.baseUrl } returns "https://example.org"
        coEvery { source.getImage(any()) } coAnswers {
            val p = firstArg<Page>()
            if (p.index < 4) {
                awaitCancellation()
            }
            createResponse(p.imageUrl!!)
        }

        val chapterCache = mockk<ChapterCache>()
        every { chapterCache.isImageInCache(any()) } returns false
        every { chapterCache.removeImageFromCache(any()) } returns false
        justRun { chapterCache.putImageToCache(any(), any()) }
        every { chapterCache.openImageStream(any()) } answers { ByteArrayInputStream(ByteArray(16)) }
        justRun { chapterCache.putPageListToCache(any(), any()) }

        val chapter = ReaderChapter(
            Chapter.create().copy(id = 13L, mangaId = 1L, url = "https://example.org/ch-13"),
        )
        val pages = (0..10).map { idx ->
            ReaderPage(idx, "https://example.org/p$idx", "https://example.org/img-$idx.png").apply {
                this.chapter = chapter
            }
        }
        chapter.state = ReaderChapter.State.Loaded(pages)

        val loader = HttpPageLoader(
            chapter = chapter,
            source = source,
            chapterCache = chapterCache,
            sourcePreferences = createSourcePreferences(),
            readerPreferences = createReaderPreferences(),
            loadPageTimeoutMs = 200L,
            downloadStallTimeoutMs = 150L,
            stallRetryThresholdMs = 50L,
        )

        try {
            // Stall all 4 workers simultaneously and verify every worker recovers after timeout.
            val stuckJobs = (0..3).map { i -> launch { loader.loadPage(pages[i]) } }
            withTimeout(5_000L) {
                (0..3).forEach { i ->
                    pages[i].statusFlow.first { it == Page.State.ERROR }
                }
            }
            (0..3).forEach { i -> pages[i].status shouldBe Page.State.ERROR }

            val healthyJob = launch { loader.loadPage(pages[10]) }
            withTimeout(5_000L) {
                pages[10].statusFlow.first { it == Page.State.READY }
            }
            pages[10].status shouldBe Page.State.READY

            stuckJobs.forEach { it.cancel() }
            healthyJob.cancel()
        } finally {
            loader.recycle()
        }
    }

    @Test
    fun `loadPageTimeout fails hung getImageUrl without killing worker pool`(): Unit = runBlocking {
        val source = mockk<HttpSource>()
        every { source.baseUrl } returns "https://example.org"
        coEvery { source.getImageUrl(any()) } coAnswers {
            val p = firstArg<Page>()
            if (p.index == 0) {
                awaitCancellation()
            }
            "https://example.org/resolved-${p.index}.png"
        }
        coEvery { source.getImage(any()) } answers { createResponse(firstArg<Page>().imageUrl!!) }

        val chapterCache = mockk<ChapterCache>()
        every { chapterCache.isImageInCache(any()) } returns false
        every { chapterCache.removeImageFromCache(any()) } returns false
        justRun { chapterCache.putImageToCache(any(), any()) }
        every { chapterCache.openImageStream(any()) } answers { ByteArrayInputStream(ByteArray(16)) }
        justRun { chapterCache.putPageListToCache(any(), any()) }

        val chapter = ReaderChapter(
            Chapter.create().copy(id = 14L, mangaId = 1L, url = "https://example.org/ch-14"),
        )
        val hungUrlPage = ReaderPage(0, "https://example.org/p0", null).apply {
            this.chapter = chapter
        }
        val okPage = ReaderPage(1, "https://example.org/p1", null).apply {
            this.chapter = chapter
        }
        chapter.state = ReaderChapter.State.Loaded(listOf(hungUrlPage, okPage))

        val loader = HttpPageLoader(
            chapter = chapter,
            source = source,
            chapterCache = chapterCache,
            sourcePreferences = createSourcePreferences(),
            readerPreferences = createReaderPreferences(),
            loadPageTimeoutMs = 150L,
            downloadStallTimeoutMs = 500L,
        )

        try {
            val job0 = launch { loader.loadPage(hungUrlPage) }
            withTimeout(5_000L) {
                hungUrlPage.statusFlow.first { it == Page.State.ERROR }
            }
            hungUrlPage.status shouldBe Page.State.ERROR

            val job1 = launch { loader.loadPage(okPage) }
            withTimeout(5_000L) {
                okPage.statusFlow.first { it == Page.State.READY }
            }
            okPage.status shouldBe Page.State.READY

            job0.cancel()
            job1.cancel()
        } finally {
            loader.recycle()
        }
    }

    @Test
    fun `retryPage closes blocked response stream immediately and awaits cleanup before redownloading`(): Unit =
        runBlocking {
            val firstReadStarted = CountDownLatch(1)
            val firstResponseClosed = CountDownLatch(1)
            val firstWriteExited = AtomicBoolean(false)
            val secondAttemptSawCleanExit = AtomicBoolean(false)
            val attempts = AtomicInteger(0)

            val blockingBody = object : ResponseBody() {
                override fun contentType() = "image/png".toMediaType()
                override fun contentLength() = -1L
                override fun source(): BufferedSource {
                    return object : Source {
                        override fun read(sink: Buffer, byteCount: Long): Long {
                            firstReadStarted.countDown()
                            firstResponseClosed.await(5, TimeUnit.SECONDS)
                            throw IOException("Socket closed")
                        }

                        override fun timeout() = Timeout.NONE

                        override fun close() {
                            firstResponseClosed.countDown()
                        }
                    }.buffer()
                }
            }

            val source = mockk<HttpSource>()
            every { source.baseUrl } returns "https://example.org"
            coEvery { source.getImage(any()) } answers {
                val p = firstArg<Page>()
                if (attempts.incrementAndGet() == 1) {
                    Response.Builder()
                        .request(Request.Builder().url(p.imageUrl!!).build())
                        .protocol(Protocol.HTTP_1_1)
                        .code(200)
                        .message("OK")
                        .body(blockingBody)
                        .build()
                } else {
                    secondAttemptSawCleanExit.set(firstWriteExited.get())
                    createResponse(p.imageUrl!!)
                }
            }

            val cachedUrls = mutableSetOf<String>()
            val chapterCache = mockk<ChapterCache>()
            every { chapterCache.isImageInCache(any()) } answers { firstArg<String>() in cachedUrls }
            every { chapterCache.removeImageFromCache(any()) } answers { cachedUrls.remove(firstArg()) }
            every { chapterCache.putImageToCache(any(), any()) } answers {
                val url = firstArg<String>()
                val response = secondArg<Response>()
                try {
                    response.body.source().readAll(blackholeSink())
                    cachedUrls.add(url)
                } finally {
                    response.body.close()
                    if (attempts.get() == 1) {
                        firstWriteExited.set(true)
                    }
                }
            }
            every { chapterCache.openImageStream(any()) } answers { ByteArrayInputStream(ByteArray(16)) }
            justRun { chapterCache.putPageListToCache(any(), any()) }

            val chapter = ReaderChapter(
                Chapter.create().copy(id = 15L, mangaId = 1L, url = "https://example.org/ch-15"),
            )
            val page = ReaderPage(0, "https://example.org/p0", "https://example.org/stalled.png").apply {
                this.chapter = chapter
            }
            chapter.state = ReaderChapter.State.Loaded(listOf(page))

            val loader = HttpPageLoader(
                chapter = chapter,
                source = source,
                chapterCache = chapterCache,
                sourcePreferences = createSourcePreferences(),
                readerPreferences = createReaderPreferences(),
                stallRetryThresholdMs = 30L,
            )

            try {
                val loadJob = launch(Dispatchers.IO) { loader.loadPage(page) }
                firstReadStarted.await(5, TimeUnit.SECONDS) shouldBe true
                kotlinx.coroutines.delay(60L)

                loader.retryPage(page)

                firstResponseClosed.await(2, TimeUnit.SECONDS) shouldBe true
                withTimeout(5_000L) {
                    page.statusFlow.first { it == Page.State.READY }
                }
                page.status shouldBe Page.State.READY
                secondAttemptSawCleanExit.get() shouldBe true
                attempts.get() shouldBe 2

                loadJob.cancel()
            } finally {
                firstResponseClosed.countDown()
                loader.recycle()
            }
        }

    @Test
    fun `loadPage immediately after ERROR never strands page in QUEUE`(): Unit = runBlocking {
        val attempts = AtomicInteger(0)
        val source = mockk<HttpSource>()
        every { source.baseUrl } returns "https://example.org"
        coEvery { source.getImage(any()) } answers {
            val attempt = attempts.incrementAndGet()
            if (attempt == 1) {
                throw IOException("Simulated transient TLS reset")
            }
            createResponse(firstArg<Page>().imageUrl!!)
        }

        val chapterCache = mockk<ChapterCache>()
        every { chapterCache.isImageInCache(any()) } returns false
        every { chapterCache.removeImageFromCache(any()) } returns false
        justRun { chapterCache.putImageToCache(any(), any()) }
        every { chapterCache.openImageStream(any()) } answers { ByteArrayInputStream(ByteArray(16)) }
        justRun { chapterCache.putPageListToCache(any(), any()) }

        val chapter = ReaderChapter(
            Chapter.create().copy(id = 16L, mangaId = 1L, url = "https://example.org/ch-16"),
        )
        val page = ReaderPage(0, "https://example.org/p0", "https://example.org/flaky.png").apply {
            this.chapter = chapter
        }
        chapter.state = ReaderChapter.State.Loaded(listOf(page))

        val loader = HttpPageLoader(
            chapter = chapter,
            source = source,
            chapterCache = chapterCache,
            sourcePreferences = createSourcePreferences(),
            readerPreferences = createReaderPreferences(),
        )

        try {
            val firstLoad = launch(Dispatchers.IO) { loader.loadPage(page) }
            withTimeout(5_000L) {
                page.statusFlow.first { it == Page.State.ERROR }
            }
            // Immediately subscribe again right as ERROR is published (the historical dequeued race window).
            val secondLoad = launch(Dispatchers.IO) { loader.loadPage(page) }
            withTimeout(5_000L) {
                page.statusFlow.first { it == Page.State.READY }
            }
            page.status shouldBe Page.State.READY
            attempts.get() shouldBe 2
            firstLoad.cancel()
            secondLoad.cancel()
        } finally {
            loader.recycle()
        }
    }

    @Test
    fun `priority upgrade preserves preload subscriber when promoted load is cancelled`(): Unit = runBlocking {
        val blocker = CompletableDeferred<Unit>()
        val source = mockk<HttpSource>()
        every { source.baseUrl } returns "https://example.org"
        coEvery { source.getImage(any()) } coAnswers {
            val p = firstArg<Page>()
            if (p.index < 4) {
                blocker.await()
            }
            createResponse(p.imageUrl!!)
        }

        val chapterCache = mockk<ChapterCache>()
        every { chapterCache.isImageInCache(any()) } returns false
        every { chapterCache.removeImageFromCache(any()) } returns false
        justRun { chapterCache.putImageToCache(any(), any()) }
        every { chapterCache.openImageStream(any()) } answers { ByteArrayInputStream(ByteArray(16)) }
        justRun { chapterCache.putPageListToCache(any(), any()) }

        val chapter = ReaderChapter(
            Chapter.create().copy(id = 17L, mangaId = 1L, url = "https://example.org/ch-17"),
        )
        val pages = (0..11).map { idx ->
            ReaderPage(idx, "https://example.org/p$idx", "https://example.org/img-$idx.png").apply {
                this.chapter = chapter
            }
        }
        chapter.state = ReaderChapter.State.Loaded(pages)

        val loader = HttpPageLoader(
            chapter = chapter,
            source = source,
            chapterCache = chapterCache,
            sourcePreferences = createSourcePreferences(),
            readerPreferences = createReaderPreferences(),
        )

        try {
            // Occupy all 4 workers so pages 9 and 10 stay in the priority queue.
            val busyJobs = (0..3).map { i -> launch { loader.loadPage(pages[i]) } }
            withTimeout(5_000L) {
                (0..3).forEach { i ->
                    pages[i].statusFlow.first { it == Page.State.DOWNLOAD_IMAGE }
                }
            }

            // Page 9 preloads page 10 at priority 0.
            val neighborPreload = launch { loader.loadPage(pages[9]) }
            kotlinx.coroutines.delay(50L)

            // Page 10 itself binds and upgrades priority 0 -> 1, then gets recycled/cancelled.
            val promotedLoad = launch { loader.loadPage(pages[10]) }
            kotlinx.coroutines.delay(50L)
            promotedLoad.cancel()
            kotlinx.coroutines.delay(50L)

            // Neighbor (page 9) is still active, so page 10 must stay queued and finish READY.
            blocker.complete(Unit)
            withTimeout(5_000L) {
                pages[10].statusFlow.first { it == Page.State.READY }
            }
            pages[10].status shouldBe Page.State.READY

            neighborPreload.cancel()
            busyJobs.forEach { it.cancel() }
        } finally {
            blocker.complete(Unit)
            loader.recycle()
        }
    }

    @Test
    fun `loadPage recovers page stranded in DOWNLOAD_IMAGE without active worker`(): Unit = runBlocking {
        val source = mockk<HttpSource>()
        every { source.baseUrl } returns "https://example.org"
        coEvery { source.getImage(any()) } answers { createResponse(firstArg<Page>().imageUrl!!) }

        val chapterCache = mockk<ChapterCache>()
        every { chapterCache.isImageInCache(any()) } returns false
        every { chapterCache.removeImageFromCache(any()) } returns false
        justRun { chapterCache.putImageToCache(any(), any()) }
        every { chapterCache.openImageStream(any()) } answers { ByteArrayInputStream(ByteArray(16)) }
        justRun { chapterCache.putPageListToCache(any(), any()) }

        val chapter = ReaderChapter(
            Chapter.create().copy(id = 18L, mangaId = 1L, url = "https://example.org/ch-18"),
        )
        val strandedPage = ReaderPage(0, "https://example.org/p0", "https://example.org/stranded.png").apply {
            this.chapter = chapter
            status = Page.State.DOWNLOAD_IMAGE
        }
        chapter.state = ReaderChapter.State.Loaded(listOf(strandedPage))

        val loader = HttpPageLoader(
            chapter = chapter,
            source = source,
            chapterCache = chapterCache,
            sourcePreferences = createSourcePreferences(),
            readerPreferences = createReaderPreferences(),
        )

        try {
            val loadJob = launch(Dispatchers.IO) { loader.loadPage(strandedPage) }
            withTimeout(5_000L) {
                strandedPage.statusFlow.first { it == Page.State.READY }
            }
            strandedPage.status shouldBe Page.State.READY
            loadJob.cancel()
        } finally {
            loader.recycle()
        }
    }
}
