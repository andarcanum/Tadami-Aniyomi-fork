package eu.kanade.tachiyomi.network

import android.webkit.CookieManager
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.slot
import io.mockk.unmockkAll
import io.mockk.verify
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.util.concurrent.ScheduledExecutorService

/**
 * Constructing [AndroidCookieJar] must not initialize the WebView CookieManager.
 *
 * On Android 16 WebViewFactory.isWebViewSupported() dereferences ActivityThread.currentApplication(),
 * which is null while the app is still starting: any early background-thread construction of the
 * jar (DI graph warmup, resumed workers) crashed with
 * "Application.getPackageManager() on a null object reference".
 * The manager may only be resolved lazily on the first real cookie operation.
 */
class AndroidCookieJarTest {

    @BeforeEach
    fun setUp() {
        mockkStatic(CookieManager::class)
        every { CookieManager.getInstance() } returns mockk(relaxed = true)
    }

    @AfterEach
    fun tearDown() {
        unmockkAll()
    }

    @Test
    fun `construction does not touch the WebView CookieManager`() {
        AndroidCookieJar()

        verify(exactly = 0) { CookieManager.getInstance() }
    }

    @Test
    fun `first cookie operation resolves the manager exactly once`() {
        val jar = AndroidCookieJar()
        val url = "https://example.org/".toHttpUrl()

        jar.saveFromResponse(url, listOf(cookie("a", "1")))
        jar.loadForRequest(url)
        jar.loadForRequest(url)

        // Lazy init on first use, cached afterwards - never re-resolved per operation.
        verify(exactly = 1) { CookieManager.getInstance() }
    }

    @Test
    fun `loadForRequest parses cookies from the manager`() {
        val manager = mockk<CookieManager>()
        every { CookieManager.getInstance() } returns manager
        every { manager.getCookie("https://example.org/") } returns "a=1; b=2"
        val jar = AndroidCookieJar()

        jar.loadForRequest("https://example.org/".toHttpUrl())
            .map { "${it.name}=${it.value}" } shouldBe listOf("a=1", "b=2")
    }

    @Test
    fun `remove trims leading whitespace after semicolon and flushes`() {
        val manager = mockk<CookieManager>(relaxed = true)
        every { CookieManager.getInstance() } returns manager
        every { manager.getCookie("https://example.org/") } returns "__cf_bm=abc; cf_clearance=xyz"
        val jar = AndroidCookieJar()

        val removed = jar.remove("https://example.org/".toHttpUrl(), listOf("cf_clearance"), maxAge = 0)

        removed shouldBe 1
        verify(exactly = 1) { manager.setCookie("https://example.org/", "cf_clearance=;Max-Age=0") }
        verify(exactly = 1) { manager.flush() }
    }

    @Test
    fun `remove skips empty names from blank or trailing semicolon cookie headers`() {
        val manager = mockk<CookieManager>(relaxed = true)
        every { CookieManager.getInstance() } returns manager
        val jar = AndroidCookieJar()
        val url = "https://example.org/".toHttpUrl()

        every { manager.getCookie("https://example.org/") } returns "   "
        jar.remove(url) shouldBe 0
        verify(exactly = 0) { manager.setCookie(any(), any()) }
        verify(exactly = 0) { manager.flush() }

        every { manager.getCookie("https://example.org/") } returns "a=1; "
        jar.remove(url) shouldBe 1
        verify(exactly = 1) { manager.setCookie("https://example.org/", "a=;Max-Age=-1") }
        verify(exactly = 1) { manager.flush() }
    }

    @Test
    fun `read cache serves repeated host lookups within ttl and refreshes after expiry`() {
        val manager = mockk<CookieManager>(relaxed = true)
        every { CookieManager.getInstance() } returns manager
        var now = 0L
        every { manager.getCookie("https://example.org/") } returns "a=1"
        val jar = AndroidCookieJar(nowMs = { now })
        val url = "https://example.org/".toHttpUrl()

        jar.loadForRequest(url).map { "${it.name}=${it.value}" } shouldBe listOf("a=1")
        jar.loadForRequest(url)
        verify(exactly = 1) { manager.getCookie("https://example.org/") }

        now = AndroidCookieJar.CACHE_TTL_MS
        jar.loadForRequest(url)
        verify(exactly = 2) { manager.getCookie("https://example.org/") }
    }

    @Test
    fun `cache invalidation on save remove and removeAll re-reads cookies`() {
        val manager = mockk<CookieManager>(relaxed = true)
        every { CookieManager.getInstance() } returns manager
        every { manager.getCookie("https://example.org/") } returns "a=1"
        val executor = mockk<ScheduledExecutorService>(relaxed = true)
        val jar = AndroidCookieJar(flushExecutor = executor)
        val url = "https://example.org/".toHttpUrl()

        jar.get(url)
        jar.saveFromResponse(url, listOf(cookie("a", "1")))
        jar.get(url)
        jar.remove(url, listOf("missing"))
        jar.get(url)
        jar.removeAll()
        jar.get(url)

        // get x4 + direct remove lookup = 5 CookieManager reads.
        verify(exactly = 5) { manager.getCookie("https://example.org/") }
        verify(exactly = 1) { manager.removeAllCookies(any()) }
    }

    @Test
    fun `explicit invalidate and invalidateAll drop cached headers`() {
        val manager = mockk<CookieManager>(relaxed = true)
        every { CookieManager.getInstance() } returns manager
        every { manager.getCookie("https://example.org/") } returns "a=1"
        val jar = AndroidCookieJar(enableCache = true)
        val url = "https://example.org/".toHttpUrl()

        jar.get(url)
        jar.invalidate("Example.Org")
        jar.get(url)
        verify(exactly = 2) { manager.getCookie("https://example.org/") }

        jar.invalidateAll()
        jar.get(url)
        verify(exactly = 3) { manager.getCookie("https://example.org/") }
    }

    @Test
    fun `enableCache false reads the manager on every lookup`() {
        val manager = mockk<CookieManager>(relaxed = true)
        every { CookieManager.getInstance() } returns manager
        every { manager.getCookie("https://example.org/") } returns "a=1"
        val jar = AndroidCookieJar(enableCache = false)
        val url = "https://example.org/".toHttpUrl()

        jar.loadForRequest(url)
        jar.loadForRequest(url)
        verify(exactly = 2) { manager.getCookie("https://example.org/") }
    }

    @Test
    fun `critical cookies flush immediately`() {
        val manager = mockk<CookieManager>(relaxed = true)
        every { CookieManager.getInstance() } returns manager
        val executor = mockk<ScheduledExecutorService>(relaxed = true)
        val jar = AndroidCookieJar(flushExecutor = executor)
        val url = "https://example.org/".toHttpUrl()

        jar.saveFromResponse(url, listOf(cookie("cf_clearance", "solved")))

        verify(exactly = 1) { manager.flush() }
        verify(exactly = 0) { executor.schedule(any(), any(), any()) }
    }

    @Test
    fun `routine cookies schedule one coalesced debounced flush`() {
        val manager = mockk<CookieManager>(relaxed = true)
        every { CookieManager.getInstance() } returns manager
        val taskSlot = slot<Runnable>()
        val executor = mockk<ScheduledExecutorService>()
        val future = mockk<java.util.concurrent.ScheduledFuture<Any>>(relaxed = true)
        every { executor.schedule(capture(taskSlot), any(), any()) } returns future
        val jar = AndroidCookieJar(flushExecutor = executor)
        val url = "https://example.org/".toHttpUrl()

        jar.saveFromResponse(url, listOf(cookie("_ga", "a")))
        jar.saveFromResponse(url, listOf(cookie("_ga", "b")))

        verify(exactly = 0) { manager.flush() }
        verify(exactly = 1) { executor.schedule(any(), any(), any()) }

        taskSlot.captured.run()
        verify(exactly = 1) { manager.flush() }
    }

    @Test
    fun `empty cookie list is ignored in saveFromResponse`() {
        val manager = mockk<CookieManager>(relaxed = true)
        every { CookieManager.getInstance() } returns manager
        val executor = mockk<ScheduledExecutorService>(relaxed = true)
        val jar = AndroidCookieJar(flushExecutor = executor)
        val url = "https://example.org/".toHttpUrl()

        jar.saveFromResponse(url, emptyList())

        verify(exactly = 0) { manager.setCookie(any(), any()) }
        verify(exactly = 0) { manager.flush() }
        verify(exactly = 0) { executor.schedule(any(), any(), any()) }
    }

    private fun cookie(name: String, value: String): okhttp3.Cookie =
        okhttp3.Cookie.Builder().name(name).value(value).domain("example.org").build()
}
