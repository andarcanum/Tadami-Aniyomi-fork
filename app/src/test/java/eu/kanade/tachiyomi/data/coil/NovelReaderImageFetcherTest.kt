package eu.kanade.tachiyomi.data.coil

import coil3.ImageLoader
import coil3.decode.DataSource
import coil3.fetch.SourceFetchResult
import coil3.request.CachePolicy
import coil3.request.Options
import eu.kanade.tachiyomi.data.download.novel.NovelChapterImageStore
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.runBlocking
import okhttp3.Call
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.FileSystem
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

class NovelReaderImageFetcherTest {

    @field:TempDir
    lateinit var tempDir: Path

    @Test
    fun `serves downloaded image from NovelChapterImageStore with zero network calls even when referer is null`() {
        runBlocking {
            val store = NovelChapterImageStore(tempDir.resolve("images").toFile())
            val url = "https://cdn.ranobelib.me/img/ch1.png"
            val bytes = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 1, 2, 3)
            store.putImage(url, bytes, "image/png")

            var networkCalls = 0
            val callFactory = lazy<Call.Factory> {
                Call.Factory { _ ->
                    networkCalls++
                    error("Network should not be called")
                }
            }
            val imageLoader = mockk<ImageLoader>(relaxed = true)
            val options = Options(
                context = mockk(relaxed = true),
                diskCachePolicy = CachePolicy.DISABLED,
            )

            val withoutReferer = NovelReaderRefererImageFetcher(
                data = NovelReaderRefererImage(url = url, referer = null),
                options = options,
                imageLoader = imageLoader,
                callFactory = callFactory,
                downloadedImageStore = lazy { store },
            ).fetch() as SourceFetchResult

            withoutReferer.dataSource shouldBe DataSource.DISK
            withoutReferer.mimeType shouldBe "image/png"
            withoutReferer.source.file().toFile().readBytes() shouldBe bytes
            networkCalls shouldBe 0

            val withReferer = NovelReaderRefererImageFetcher(
                data = NovelReaderRefererImage(url = url, referer = "https://ranobelib.me/"),
                options = options,
                imageLoader = imageLoader,
                callFactory = callFactory,
                downloadedImageStore = lazy { store },
            ).fetch() as SourceFetchResult

            withReferer.dataSource shouldBe DataSource.DISK
            networkCalls shouldBe 0
        }
    }

    @Test
    fun `falls back to network when absent from store and sends Referer only when present`() {
        runBlocking {
            val store = NovelChapterImageStore(tempDir.resolve("images").toFile())
            val capturedRequests = mutableListOf<Request>()
            val callFactory = lazy<Call.Factory> {
                Call.Factory { request ->
                    capturedRequests.add(request)
                    fakeCall(request, byteArrayOf(1, 2, 3), "image/jpeg")
                }
            }
            val imageLoader = mockk<ImageLoader>(relaxed = true)
            val options = Options(
                context = mockk(relaxed = true),
                diskCachePolicy = CachePolicy.DISABLED,
                fileSystem = FileSystem.SYSTEM,
            )

            val withRefererResult = NovelReaderRefererImageFetcher(
                data = NovelReaderRefererImage(url = "/img/1.jpg", referer = "https://ranobelib.me"),
                options = options,
                imageLoader = imageLoader,
                callFactory = callFactory,
                downloadedImageStore = lazy { store },
            ).fetch() as SourceFetchResult

            withRefererResult.dataSource shouldBe DataSource.NETWORK
            capturedRequests[0].url.toString() shouldBe "https://ranobelib.me/img/1.jpg"
            capturedRequests[0].header("Referer") shouldBe "https://ranobelib.me/"

            val withoutRefererResult = NovelReaderRefererImageFetcher(
                data = NovelReaderRefererImage(url = "https://cdn.example.com/2.jpg", referer = null),
                options = options,
                imageLoader = imageLoader,
                callFactory = callFactory,
                downloadedImageStore = lazy { store },
            ).fetch() as SourceFetchResult

            withoutRefererResult.dataSource shouldBe DataSource.NETWORK
            capturedRequests[1].header("Referer") shouldBe null
        }
    }

    @Test
    fun `returns readable SourceFetchResult when diskCachePolicy is ENABLED and diskCache is null`() {
        runBlocking {
            val store = NovelChapterImageStore(tempDir.resolve("images").toFile())
            val expectedBytes = byteArrayOf(10, 20, 30, 40)
            val callFactory = lazy<Call.Factory> {
                Call.Factory { request ->
                    fakeCall(request, expectedBytes, "image/png")
                }
            }
            val imageLoader = mockk<ImageLoader>(relaxed = true) {
                every { diskCache } returns null
            }
            val options = Options(
                context = mockk(relaxed = true),
                diskCachePolicy = CachePolicy.ENABLED,
                fileSystem = FileSystem.SYSTEM,
            )

            val result = NovelReaderRefererImageFetcher(
                data = NovelReaderRefererImage(url = "https://cdn.example.com/3.png", referer = null),
                options = options,
                imageLoader = imageLoader,
                callFactory = callFactory,
                downloadedImageStore = lazy { store },
            ).fetch() as SourceFetchResult

            result.dataSource shouldBe DataSource.NETWORK
            result.mimeType shouldBe "image/png"
            result.source.source().readByteArray() shouldBe expectedBytes
        }
    }

    private fun fakeCall(request: Request, bytes: ByteArray, contentType: String): Call {
        val response = Response.Builder()
            .request(request)
            .protocol(Protocol.HTTP_1_1)
            .code(200)
            .message("OK")
            .body(bytes.toResponseBody(contentType.toMediaType()))
            .build()
        return mockk<Call>(relaxed = true) {
            every { request() } returns request
            every { execute() } returns response
            every { enqueue(any()) } answers {
                firstArg<okhttp3.Callback>().onResponse(this@mockk, response)
            }
        }
    }
}
