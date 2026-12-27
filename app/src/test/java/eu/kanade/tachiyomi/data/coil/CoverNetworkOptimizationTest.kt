package eu.kanade.tachiyomi.data.coil

import coil3.Extras
import coil3.ImageLoader
import coil3.decode.DataSource
import coil3.decode.ImageSource
import coil3.fetch.SourceFetchResult
import coil3.request.CachePolicy
import coil3.request.Options
import coil3.size.Precision
import coil3.size.Scale
import coil3.size.Size
import eu.kanade.tachiyomi.network.interceptor.CoverRecoveryInterceptor
import eu.kanade.tachiyomi.network.interceptor.CoverRequestPolicy
import eu.kanade.tachiyomi.network.withCoverTimeouts
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okio.FileSystem
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import tachiyomi.domain.entries.manga.model.MangaCover
import java.io.File
import java.util.concurrent.TimeUnit

class CoverNetworkOptimizationTest {

    private lateinit var server: MockWebServer
    private val imageLoader = mockk<ImageLoader>(relaxed = true) {
        every { diskCache } returns null
    }

    @BeforeEach
    fun setUp() {
        server = MockWebServer()
        server.start()
        CoverRequestPolicy.resetForTests()
    }

    @AfterEach
    fun tearDown() {
        server.shutdown()
        CoverRequestPolicy.resetForTests()
    }

    private fun coverOptions(): Options = Options(
        context = mockk(relaxed = true),
        size = Size.ORIGINAL,
        scale = Scale.FIT,
        precision = Precision.EXACT,
        diskCacheKey = "cover-opt-test",
        fileSystem = FileSystem.SYSTEM,
        memoryCachePolicy = CachePolicy.ENABLED,
        diskCachePolicy = CachePolicy.ENABLED,
        networkCachePolicy = CachePolicy.ENABLED,
        extras = Extras.EMPTY,
    )

    private fun mangaCoverFetcher(
        options: Options,
        callFactory: Call.Factory,
        url: String,
    ): MangaCoverFetcher = MangaCoverFetcher(
        url = url,
        isLibraryManga = false,
        options = options,
        coverFileProvider = { null },
        customCoverFileLazy = lazy { java.io.File("nonexistent-custom-cover") },
        diskCacheKeyProvider = { effectiveUrl, _ -> "manga;1;$effectiveUrl;0" },
        sourceLazy = lazy { null },
        callFactoryLazy = lazy { callFactory },
        imageLoader = imageLoader,
    )

    private suspend fun fetchMangaCover(callFactory: Call.Factory): SourceFetchResult {
        val result = mangaCoverFetcher(
            options = coverOptions(),
            callFactory = callFactory,
            url = server.url("/cover.png").toString(),
        ).fetch()
        return result as SourceFetchResult
    }

    @Test
    fun `manga cover request keeps okhttp cache eligible for conditional gets`() = runTest {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "image/png")
                .setHeader("Cache-Control", "max-age=60")
                .setBody("cover-bytes"),
        )
        val client = OkHttpClient()

        val result = fetchMangaCover(client)

        assertEquals(DataSource.NETWORK, result.dataSource)
        val recorded = server.takeRequest()
        assertFalse(
            recorded.headers.names().contains("Cache-Control"),
            "online cover requests must stay eligible for OkHttp conditional gets",
        )
    }

    @Test
    fun `manga cover fetch does not retry when host is blacklisted`() = runTest {
        val client = OkHttpClient.Builder()
            .addInterceptor(CoverRecoveryInterceptor())
            .build()
        // Four consecutive host-level failures put the host on the blacklist.
        repeat(4) {
            server.enqueue(MockResponse().setResponseCode(503).setBody("unavailable"))
            runCatching { fetchMangaCover(client) }
            server.takeRequest() // consume: keeps per-iteration counts aligned
        }
        assertTrue(CoverRequestPolicy.isBlacklisted(server.hostName))
        server.enqueue(MockResponse().setResponseCode(503).setBody("unavailable"))

        runCatching { fetchMangaCover(client) }

        assertEquals(
            0,
            server.requestCount - 4,
            "blacklisted hosts must be skipped without a network attempt",
        )
    }

    @Test
    fun `repeated 404 cover responses never blacklist healthy covers on the same host`() = runTest {
        val client = OkHttpClient.Builder()
            .addInterceptor(CoverRecoveryInterceptor())
            .build()
        repeat(3) {
            server.enqueue(MockResponse().setResponseCode(404).setBody("missing"))
            runCatching { fetchMangaCover(client) }
            server.takeRequest()
        }
        assertFalse(CoverRequestPolicy.isBlacklisted(server.hostName))

        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "image/png")
                .setBody("healthy-cover"),
        )
        val result = fetchMangaCover(client)
        assertEquals(DataSource.NETWORK, result.dataSource)
        assertEquals(4, server.requestCount)
    }

    @Test
    fun `manga cover fetch awaits source readiness before reading source client on disk miss`() = runTest {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "image/png")
                .setBody("source-authenticated"),
        )
        var ready = false
        val events = mutableListOf<String>()
        val result = MangaCoverFetcher(
            url = server.url("/cover.png").toString(),
            isLibraryManga = false,
            options = coverOptions(),
            coverFileProvider = { null },
            customCoverFileLazy = lazy { File("nonexistent-custom-cover") },
            diskCacheKeyProvider = { effectiveUrl, _ -> "manga;1;$effectiveUrl;0" },
            sourceLazy = lazy {
                events += "source:$ready"
                null
            },
            callFactoryLazy = lazy { OkHttpClient() },
            imageLoader = imageLoader,
            awaitSourceReady = {
                events += "await"
                ready = true
            },
        ).fetch()

        assertTrue(result is SourceFetchResult)
        assertEquals(listOf("await", "source:true"), events)
    }

    @Test
    fun `anime cover fetch retries transient network failures once`() = runTest {
        server.enqueue(
            MockResponse()
                .setSocketPolicy(okhttp3.mockwebserver.SocketPolicy.DISCONNECT_AT_START)
                .setBody("dropped"),
        )
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "image/png")
                .setBody("anime-cover-bytes"),
        )

        val animeCover = tachiyomi.domain.entries.anime.model.AnimeCover(
            animeId = 7L,
            sourceId = 42L,
            isAnimeFavorite = false,
            url = server.url("/anime-cover.png").toString(),
            lastModified = 0L,
        )
        val result = AnimeImageFetcher(
            url = animeCover.url,
            isLibraryAnime = false,
            options = coverOptions(),
            coverFileProvider = { null },
            customCoverFileLazy = lazy { File("nonexistent-anime-custom-cover") },
            diskCacheKeyProvider = { effectiveUrl, _ -> "anime;7;$effectiveUrl;0" },
            sourceLazy = lazy { null },
            callFactoryLazy = lazy { OkHttpClient() },
            imageLoader = imageLoader,
        ).fetch()

        assertTrue(result is SourceFetchResult)
        assertEquals(2, server.requestCount, "transient IO failure must be retried exactly once")
    }

    @Test
    fun `cover client applies short timeouts instead of the default two minute call timeout`() {
        val client = OkHttpClient.Builder()
            .callTimeout(120, TimeUnit.SECONDS)
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build()
            .withCoverTimeouts()
        assertEquals(25_000, client.callTimeoutMillis)
        assertEquals(10_000, client.connectTimeoutMillis)
        assertEquals(20_000, client.readTimeoutMillis)
    }

    @Test
    fun `cover client reuses a cached derived client with the dedicated cover dispatcher`() {
        val base = OkHttpClient.Builder().build()
        val first = base.withCoverTimeouts()
        val second = base.withCoverTimeouts()

        assertTrue(first === second, "cover fetchers should reuse the derived client per source client")
        assertEquals(48, first.dispatcher.maxRequests)
        assertEquals(12, first.dispatcher.maxRequestsPerHost)
    }
}
