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
            capturedHeaders.first()["Referer"] shouldBe "https://ranobelib.me/ru/book/1/read/v1/c1"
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

    @Test
    fun `prefers real data-src over data-uri lazy-load placeholder in src`() {
        runBlocking<Unit> {
            val store = NovelChapterImageStore(tempDir.resolve("images").toFile())
            val jpegMagic = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 1)
            val realUrl = "https://cdn.example.com/lazy-illus.jpg"
            val downloader = NovelChapterImageDownloader(
                imageStore = store,
                httpImageFetcher = { url, _ ->
                    if (url == realUrl) FetchedChapterImage(jpegMagic, "image/jpeg") else null
                },
            )
            val html = """<img src="data:image/gif;base64,R0lGODlhAQABAAAAACw=" data-src="$realUrl" />"""

            val result = downloader.downloadChapterImages(
                novel = Novel.create().copy(id = 1L, source = 10L),
                chapter = NovelChapter.create().copy(id = 8L, novelId = 1L, url = "/c8"),
                rawText = html,
            )

            result.totalImages shouldBe 1
            result.downloadedImages shouldBe 1
            store.hasUrl(realUrl) shouldBe true
        }
    }

    @Test
    fun `falls back to plain site referer when plugin headers are rejected`() {
        runBlocking<Unit> {
            val store = NovelChapterImageStore(tempDir.resolve("images").toFile())
            val source = FakeImageNovelSource(
                id = 10L,
                siteUrl = "https://ranobelib.me",
                headers = mapOf("Referer" to "https://ranobelib.me/ru/book/1/c1", "X-Custom" to "bad"),
            )
            val sourceManager = mockk<NovelSourceManager>()
            every { sourceManager.get(10L) } returns source

            val jpegMagic = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 2)
            val seenHeaders = mutableListOf<Map<String, String>>()
            val downloader = NovelChapterImageDownloader(
                imageStore = store,
                sourceManager = sourceManager,
                httpImageFetcher = { _, headers ->
                    seenHeaders += headers
                    if (headers == mapOf("Referer" to "https://ranobelib.me/")) {
                        FetchedChapterImage(jpegMagic, "image/jpeg")
                    } else {
                        null
                    }
                },
            )

            val result = downloader.downloadChapterImages(
                novel = Novel.create().copy(id = 1L, source = 10L),
                chapter = NovelChapter.create().copy(id = 9L, novelId = 1L, url = "/c9"),
                rawText = """<img src="https://cdn.ranobelib.me/illus.jpg" />""",
            )

            result.totalImages shouldBe 1
            result.downloadedImages shouldBe 1
            seenHeaders.size shouldBe 2
            seenHeaders[1] shouldBe mapOf("Referer" to "https://ranobelib.me/")
            store.hasUrl("https://cdn.ranobelib.me/illus.jpg") shouldBe true
        }
    }

    @Test
    fun `retries transient null when resolving plugin image`() {
        runBlocking<Unit> {
            val store = NovelChapterImageStore(tempDir.resolve("images").toFile())
            val pluginUrl = "novelimg://hexnovels?ref=retry123"
            val pngMagic = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 5)
            var attempts = 0
            val downloader = NovelChapterImageDownloader(
                imageStore = store,
                pluginImageResolver = {
                    attempts += 1
                    if (attempts == 2) NovelPluginImagePayload(pngMagic, "image/png") else null
                },
            )

            val result = downloader.downloadChapterImages(
                novel = Novel.create().copy(id = 1L, source = 10L),
                chapter = NovelChapter.create().copy(id = 10L, novelId = 1L, url = "/c10"),
                rawText = """<img src="$pluginUrl" />""",
            )

            attempts shouldBe 2
            result.totalImages shouldBe 1
            result.downloadedImages shouldBe 1
            store.hasUrl(pluginUrl) shouldBe true
        }
    }

    @Test
    fun `extracts picture source, svg image, and srcset with commas in url`() {
        runBlocking<Unit> {
            val store = NovelChapterImageStore(tempDir.resolve("images").toFile())
            val downloader = NovelChapterImageDownloader(imageStore = store)
            val html = """
                <picture>
                    <source srcset="https://cdn.example.com/w_800,q_auto/1.webp 1x, https://cdn.example.com/2.webp 2x" />
                    <img src="data:image/gif;base64,R0lGODlhAQABAAAAACw=" />
                </picture>
                <svg><image xlink:href="/illus/01.jpg" /></svg>
                <video><source src="https://cdn.example.com/clip.mp4" /></video>
                <audio><source src="https://cdn.example.com/track.mp3" /></audio>
            """.trimIndent()

            downloader.mightContainImages("""<svg><image href="/a.jpg" /></svg>""") shouldBe true
            val extracted = downloader.extractChapterImages(
                rawText = html,
                chapterWebUrl = "https://site.example.com/book/1/ch1",
                novelUrl = "https://site.example.com/book/1",
                pluginSite = "https://site.example.com",
            )

            extracted.urls shouldBe listOf(
                "https://cdn.example.com/w_800,q_auto/1.webp",
                "https://site.example.com/illus/01.jpg",
            )
            extracted.hasReadableText shouldBe false
        }
    }

    @Test
    fun `rejects http 200 json, xml, and plain text error payloads`() {
        runBlocking<Unit> {
            val store = NovelChapterImageStore(tempDir.resolve("images").toFile())
            val downloader = NovelChapterImageDownloader(
                imageStore = store,
                httpImageFetcher = { url, _ ->
                    when {
                        url.endsWith("json.jpg") -> FetchedChapterImage(
                            """{"error":"forbidden"}""".toByteArray(),
                            "application/json",
                        )
                        url.endsWith("txt.jpg") -> FetchedChapterImage(
                            "Hotlink denied".toByteArray(),
                            "text/plain",
                        )
                        else -> FetchedChapterImage(
                            "<?xml version=\"1.0\"?><Error/>".toByteArray(),
                            "application/xml",
                        )
                    }
                },
            )
            val html = """
                <img src="https://cdn.example.com/json.jpg" />
                <img src="https://cdn.example.com/txt.jpg" />
                <img src="https://cdn.example.com/xml.jpg" />
            """.trimIndent()

            val result = downloader.downloadChapterImages(
                novel = Novel.create().copy(id = 1L, source = 10L),
                chapter = NovelChapter.create().copy(id = 11L, novelId = 1L, url = "/c11"),
                rawText = html,
            )

            result.totalImages shouldBe 3
            result.downloadedImages shouldBe 0
            store.hasUrl("https://cdn.example.com/json.jpg") shouldBe false
            store.hasUrl("https://cdn.example.com/txt.jpg") shouldBe false
            store.hasUrl("https://cdn.example.com/xml.jpg") shouldBe false
        }
    }

    @Test
    fun `deduplicates fragment variants and ignores nbsp or duplicate chapter title`() {
        runBlocking<Unit> {
            val store = NovelChapterImageStore(tempDir.resolve("images").toFile())
            val downloader = NovelChapterImageDownloader(imageStore = store)
            val html = """
                <h2>Иллюстрации</h2>
                <p>&nbsp;</p>
                <img src="https://cdn.example.com/a.jpg#1" />
                <img src="https://cdn.example.com/a.jpg#2" />
            """.trimIndent()

            val extracted = downloader.extractChapterImages(
                rawText = html,
                chapterWebUrl = null,
                novelUrl = "",
                pluginSite = null,
                chapterName = "Иллюстрации",
            )

            extracted.urls.size shouldBe 1
            extracted.hasReadableText shouldBe false
        }
    }

    @Test
    fun `does not append trailing slash to chapter page referer query`() {
        runBlocking<Unit> {
            val store = NovelChapterImageStore(tempDir.resolve("images").toFile())
            val source = FakeImageNovelSource(
                id = 10L,
                siteUrl = "https://site.example.com",
                headers = emptyMap(),
            )
            val sourceManager = mockk<NovelSourceManager>()
            every { sourceManager.get(10L) } returns source
            val jpegMagic = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 7)
            val seenReferers = mutableListOf<String?>()
            val downloader = NovelChapterImageDownloader(
                imageStore = store,
                sourceManager = sourceManager,
                httpImageFetcher = { _, headers ->
                    seenReferers += headers["Referer"]
                    FetchedChapterImage(jpegMagic, "image/jpeg")
                },
            )

            downloader.downloadChapterImages(
                novel = Novel.create().copy(id = 1L, source = 10L, url = "https://site.example.com/b/1"),
                chapter = NovelChapter.create().copy(
                    id = 12L,
                    novelId = 1L,
                    url = "https://site.example.com/b/1/ch1.html?p=2",
                ),
                rawText = """<img src="https://cdn.example.com/p.jpg" />""",
            )

            seenReferers shouldBe listOf("https://site.example.com/b/1/ch1.html?p=2")
        }
    }

    @Test
    fun `downloads single optimal srcset candidate and aliases variants with fallback`() {
        runBlocking<Unit> {
            val store = NovelChapterImageStore(tempDir.resolve("images").toFile())
            val jpegMagic = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 9, 8)
            val requested = java.util.Collections.synchronizedList(mutableListOf<String>())
            val downloader = NovelChapterImageDownloader(
                imageStore = store,
                httpImageFetcher = { url, _ ->
                    requested += url
                    if (url.endsWith("fb2.jpg")) null else FetchedChapterImage(jpegMagic, "image/jpeg")
                },
            )
            val html = """
                <img src="https://cdn.example.com/w-small.jpg"
                     srcset="https://cdn.example.com/w480.jpg 480w, https://cdn.example.com/w1280.jpg 1280w, https://cdn.example.com/w2400.jpg 2400w" />
                <img srcset="https://cdn.example.com/x1.jpg 1x, https://cdn.example.com/x2.jpg 2x, https://cdn.example.com/x3.jpg 3x, https://cdn.example.com/x4.jpg 4x" />
                <img srcset="https://cdn.example.com/fb1.jpg 1x, https://cdn.example.com/fb2.jpg 2x" />
            """.trimIndent()

            val result = downloader.downloadChapterImages(
                novel = Novel.create().copy(id = 1L, source = 10L),
                chapter = NovelChapter.create().copy(id = 20L, novelId = 1L, url = "/c20"),
                rawText = html,
            )

            result.totalImages shouldBe 3
            result.downloadedImages shouldBe 3
            synchronized(requested) { requested.toSet() } shouldBe setOf(
                "https://cdn.example.com/w1280.jpg",
                "https://cdn.example.com/x3.jpg",
                "https://cdn.example.com/fb2.jpg",
                "https://cdn.example.com/fb1.jpg",
            )
            store.hasUrl("https://cdn.example.com/w-small.jpg") shouldBe true
            store.hasUrl("https://cdn.example.com/w480.jpg") shouldBe true
            store.hasUrl("https://cdn.example.com/w2400.jpg") shouldBe true
            store.hasUrl("https://cdn.example.com/x1.jpg") shouldBe true
            store.hasUrl("https://cdn.example.com/x3.jpg") shouldBe true
            store.hasUrl("https://cdn.example.com/x4.jpg") shouldBe true
            store.hasUrl("https://cdn.example.com/fb1.jpg") shouldBe true
            store.hasUrl("https://cdn.example.com/fb2.jpg") shouldBe true
            store.getTotalSize() shouldBe (jpegMagic.size * 3).toLong()
        }
    }

    @Test
    fun `extractChapterImageUrls skips video audio sources and preserves picture blob across chapters`() {
        runBlocking<Unit> {
            val html = """
                <picture>
                    <source srcset="https://cdn.example.com/art.webp" />
                    <img src="https://cdn.example.com/art.jpg" />
                </picture>
                <video><source src="https://cdn.example.com/v.mp4" /></video>
                <audio><source src="https://cdn.example.com/a.mp3" /></audio>
            """.trimIndent()
            extractChapterImageUrls(html, null, "", null) shouldBe listOf(
                "https://cdn.example.com/art.webp",
                "https://cdn.example.com/art.jpg",
            )

            val store = NovelChapterImageStore(tempDir.resolve("images").toFile())
            val jpegMagic = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 5)
            val downloader = NovelChapterImageDownloader(
                imageStore = store,
                httpImageFetcher = { _, _ -> FetchedChapterImage(jpegMagic, "image/jpeg") },
            )
            val novel = Novel.create().copy(id = 1L, source = 10L)
            val ch1 = downloader.downloadChapterImages(novel, NovelChapter.create().copy(id = 30L, novelId = 1L), html)
            val ch2 = downloader.downloadChapterImages(
                novel,
                NovelChapter.create().copy(id = 31L, novelId = 1L),
                """<img src="https://cdn.example.com/art.jpg" />""",
            )
            ch1.totalImages shouldBe 1
            ch1.downloadedImages shouldBe 1
            ch2.totalImages shouldBe 1
            ch2.downloadedImages shouldBe 1

            store.deleteChapters(1L, listOf(30L))
            store.hasUrl("https://cdn.example.com/art.jpg") shouldBe true
        }
    }

    @Test
    fun `prefers standard picture source over avif type and keeps avif as fallback`() {
        runBlocking<Unit> {
            val store = NovelChapterImageStore(tempDir.resolve("images").toFile())
            val jpegMagic = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 4, 2)
            val avifMagic = byteArrayOf(
                0x00, 0x00, 0x00, 0x18, 0x66, 0x74, 0x79, 0x70,
                0x61, 0x76, 0x69, 0x66, 0x00, 0x00, 0x00, 0x00,
            )
            val requested = java.util.Collections.synchronizedList(mutableListOf<String>())
            val downloader = NovelChapterImageDownloader(
                imageStore = store,
                httpImageFetcher = { url, _ ->
                    requested += url
                    when {
                        url.endsWith("ok.jpg") -> FetchedChapterImage(jpegMagic, "image/jpeg")
                        url.endsWith("only.avif") -> FetchedChapterImage(avifMagic, "image/avif")
                        else -> null
                    }
                },
            )
            val html = """
                <picture>
                    <source type="image/avif" srcset="https://cdn.example.com/ok-noext" />
                    <img src="https://cdn.example.com/ok.jpg" />
                </picture>
                <picture>
                    <source type="image/avif" srcset="https://cdn.example.com/only.avif" />
                    <img src="https://cdn.example.com/missing.jpg" />
                </picture>
            """.trimIndent()

            val result = downloader.downloadChapterImages(
                novel = Novel.create().copy(id = 1L, source = 10L),
                chapter = NovelChapter.create().copy(id = 40L, novelId = 1L),
                rawText = html,
            )

            result.totalImages shouldBe 2
            result.downloadedImages shouldBe 2
            synchronized(requested) { requested.toSet() } shouldBe setOf(
                "https://cdn.example.com/ok.jpg",
                "https://cdn.example.com/missing.jpg",
                "https://cdn.example.com/only.avif",
            )
            store.findByUrl("https://cdn.example.com/ok-noext")?.mimeType shouldBe "image/jpeg"
            store.findByUrl("https://cdn.example.com/missing.jpg")?.mimeType shouldBe "image/avif"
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
