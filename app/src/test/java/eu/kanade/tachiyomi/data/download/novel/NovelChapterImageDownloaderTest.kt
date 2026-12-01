package eu.kanade.tachiyomi.data.download.novel

import eu.kanade.tachiyomi.novelsource.NovelSource
import eu.kanade.tachiyomi.novelsource.model.SNovel
import eu.kanade.tachiyomi.novelsource.model.SNovelChapter
import eu.kanade.tachiyomi.source.novel.NovelImageRequestSource
import eu.kanade.tachiyomi.source.novel.NovelPluginImagePayload
import eu.kanade.tachiyomi.source.novel.NovelSiteSource
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import tachiyomi.domain.entries.novel.model.Novel
import tachiyomi.domain.items.novelchapter.model.NovelChapter
import tachiyomi.domain.source.novel.service.NovelSourceManager
import java.nio.file.Path

class NovelChapterImageDownloaderTest {

    @field:TempDir
    lateinit var tempDir: Path

    @Test
    fun `extracts and downloads html images including data-src, srcset, and relative urls`() {
        runBlocking {
            val store = NovelChapterImageStore(tempDir.resolve("images").toFile())
            val source = FakeImageNovelSource(
                id = 10L,
                siteUrl = "https://ranobelib.me",
                headers = mapOf("Referer" to "https://ranobelib.me/", "Accept" to "image/*"),
            )
            val sourceManager = mockk<NovelSourceManager>()
            every { sourceManager.get(10L) } returns source

            val requestedHeaders = mutableMapOf<String, Map<String, String>>()
            val pngMagic = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 1, 2)
            val jpegMagic = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 3, 4)

            val downloader = NovelChapterImageDownloader(
                imageStore = store,
                sourceManager = sourceManager,
                httpImageFetcher = { url, headers ->
                    requestedHeaders[url] = headers
                    when {
                        url.endsWith("1.png") -> FetchedChapterImage(pngMagic, "application/octet-stream")
                        else -> FetchedChapterImage(jpegMagic, "image/jpeg")
                    }
                },
            )

            val html = """
                <p>Hello world</p>
                <img src="/uploads/1.png" />
                <img data-src="https://cdn.ranobelib.me/2.jpg" />
                <img srcset="https://cdn.ranobelib.me/3.jpg 1x, https://cdn.ranobelib.me/3_2x.jpg 2x" />
            """.trimIndent()

            val result = downloader.downloadChapterImages(
                novel = Novel.create().copy(id = 1L, source = 10L, url = "/ru/book/1--novel"),
                chapter = NovelChapter.create().copy(id = 2L, novelId = 1L, url = "/ru/book/1--novel/read/v1/c1"),
                rawText = html,
            )

            result.totalImages shouldBe 3
            result.downloadedImages shouldBe 3
            result.hasReadableText shouldBe true

            store.findByUrl("https://ranobelib.me/uploads/1.png")?.mimeType shouldBe "image/png"
            store.findByUrl("https://cdn.ranobelib.me/2.jpg")?.mimeType shouldBe "image/jpeg"
            store.findByUrl("https://cdn.ranobelib.me/3.jpg")?.mimeType shouldBe "image/jpeg"
            requestedHeaders["https://ranobelib.me/uploads/1.png"]?.get("Referer") shouldBe "https://ranobelib.me/"
            requestedHeaders["https://ranobelib.me/uploads/1.png"]?.get("Accept") shouldBe "image/*"
        }
    }

    @Test
    fun `extracts and downloads RanobeLib ProseMirror JSON attachments and detects illustration-only chapter`() {
        runBlocking {
            val store = NovelChapterImageStore(tempDir.resolve("images").toFile())
            val source = FakeImageNovelSource(id = 10L, siteUrl = "https://ranobelib.me", headers = emptyMap())
            val sourceManager = mockk<NovelSourceManager>()
            every { sourceManager.get(10L) } returns source

            val capturedHeaders = mutableListOf<Map<String, String>>()
            val jpegMagic = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 1, 2)
            val downloader = NovelChapterImageDownloader(
                imageStore = store,
                sourceManager = sourceManager,
                httpImageFetcher = { _, headers ->
                    capturedHeaders.add(headers)
                    FetchedChapterImage(jpegMagic, "image/jpeg")
                },
            )

            val prosemirrorJson = """
                {
                  "type": "doc",
                  "content": [
                    {
                      "type": "image",
                      "attrs": {
                        "images": [
                          { "image": "att-1" }
                        ]
                      }
                    }
                  ],
                  "attachments": [
                    { "id": "att-1", "url": "https://img.ranobelib.me/illustrations/ch1_01.jpg" }
                  ]
                }
            """.trimIndent()

            val result = downloader.downloadChapterImages(
                novel = Novel.create().copy(id = 1L, source = 10L, url = "https://ranobelib.me/ru/book/1"),
                chapter = NovelChapter.create().copy(
                    id = 5L,
                    novelId = 1L,
                    url = "https://ranobelib.me/ru/book/1/read/v1/c1",
                ),
                rawText = prosemirrorJson,
            )

            result.totalImages shouldBe 1
            result.downloadedImages shouldBe 1
            result.hasReadableText shouldBe false
            store.hasUrl("https://img.ranobelib.me/illustrations/ch1_01.jpg") shouldBe true
            capturedHeaders.first()["Referer"] shouldBe "https://ranobelib.me/ru/book/1/read/v1/c1/"
        }
    }

    @Test
    fun `downloads novelimg plugin images via pluginImageResolver`() {
        runBlocking {
            val store = NovelChapterImageStore(tempDir.resolve("images").toFile())
            val pluginUrl = "novelimg://hexnovels?ref=abc"
            val pngMagic = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 9)
            val downloader = NovelChapterImageDownloader(
                imageStore = store,
                pluginImageResolver = { url ->
                    if (url == pluginUrl) NovelPluginImagePayload(pngMagic, "image/png") else null
                },
            )

            val result = downloader.downloadChapterImages(
                novel = Novel.create().copy(id = 1L, source = 10L),
                chapter = NovelChapter.create().copy(id = 3L, novelId = 1L, url = "/c3"),
                rawText = """<img src="$pluginUrl" />""",
            )

            result.totalImages shouldBe 1
            result.downloadedImages shouldBe 1
            result.hasReadableText shouldBe false
            store.findByUrl(pluginUrl)?.mimeType shouldBe "image/png"
        }
    }

    @Test
    fun `rejects html error or challenge responses disguised as 200 OK`() {
        runBlocking {
            val store = NovelChapterImageStore(tempDir.resolve("images").toFile())
            val downloader = NovelChapterImageDownloader(
                imageStore = store,
                httpImageFetcher = { _, _ ->
                    FetchedChapterImage(
                        "<!DOCTYPE html><html><body>Cloudflare</body></html>".toByteArray(),
                        "text/html",
                    )
                },
            )

            val result = downloader.downloadChapterImages(
                novel = Novel.create().copy(id = 1L, source = 10L),
                chapter = NovelChapter.create().copy(id = 4L, novelId = 1L, url = "/c4"),
                rawText = """<img src="https://cdn.example.com/blocked.jpg" />""",
            )

            result.totalImages shouldBe 1
            result.downloadedImages shouldBe 0
            store.hasUrl("https://cdn.example.com/blocked.jpg") shouldBe false
        }
    }

    @Test
    fun `skips already-stored urls and fast-path skips text-only chapters`() {
        runBlocking {
            val store = NovelChapterImageStore(tempDir.resolve("images").toFile())
            val cachedUrl = "https://cdn.example.com/already.jpg"
            store.putImage(cachedUrl, byteArrayOf(1, 2, 3), "image/jpeg")

            var fetchCalls = 0
            val downloader = NovelChapterImageDownloader(
                imageStore = store,
                httpImageFetcher = { _, _ ->
                    fetchCalls++
                    null
                },
            )

            val cachedResult = downloader.downloadChapterImages(
                novel = Novel.create().copy(id = 1L, source = 10L),
                chapter = NovelChapter.create().copy(id = 6L, novelId = 1L, url = "/c6"),
                rawText = """<p>Text</p><img src="$cachedUrl" />""",
            )
            cachedResult.totalImages shouldBe 1
            cachedResult.downloadedImages shouldBe 1
            fetchCalls shouldBe 0

            val textOnlyResult = downloader.downloadChapterImages(
                novel = Novel.create().copy(id = 1L, source = 10L),
                chapter = NovelChapter.create().copy(id = 7L, novelId = 1L, url = "/c7"),
                rawText = "<p>Plain text chapter without illustrations.</p>",
            )
            textOnlyResult.totalImages shouldBe 0
            textOnlyResult.downloadedImages shouldBe 0
            textOnlyResult.hasReadableText shouldBe true
            fetchCalls shouldBe 0
        }
    }

    private class FakeImageNovelSource(
        override val id: Long,
        override val siteUrl: String?,
        private val headers: Map<String, String>,
    ) : NovelSource, NovelSiteSource, NovelImageRequestSource {
        override val name: String = "RanobeLib"
        override val lang: String = "ru"
        override suspend fun getNovelDetails(novel: SNovel) = novel
        override suspend fun getChapterList(novel: SNovel) = emptyList<SNovelChapter>()
        override suspend fun getChapterText(chapter: SNovelChapter) = ""
        override suspend fun getImageRequestHeaders(): Map<String, String> = headers
    }
}
