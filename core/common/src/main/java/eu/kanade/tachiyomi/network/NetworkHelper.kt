package eu.kanade.tachiyomi.network

import android.app.ActivityManager
import android.content.Context
import eu.kanade.tachiyomi.network.interceptor.CloudflareInterceptor
import eu.kanade.tachiyomi.network.interceptor.CoverRecoveryInterceptor
import eu.kanade.tachiyomi.network.interceptor.TransientRetryInterceptor
import eu.kanade.tachiyomi.network.interceptor.UncaughtExceptionInterceptor
import eu.kanade.tachiyomi.network.interceptor.UserAgentInterceptor
import eu.kanade.tachiyomi.network.interceptor.WebViewHttpFallback
import okhttp3.Cache
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import java.io.File
import java.util.concurrent.TimeUnit

class NetworkHelper(
    private val context: Context,
    private val preferences: NetworkPreferences,
) {

    val cookieJar = AndroidCookieJar()

    val smartDns: SmartDns = smartDnsForProvider(preferences.dohProvider().get())

    private val isDebug: Boolean by lazy {
        (context.applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0
    }

    private val isLowRamDevice: Boolean by lazy {
        runCatching {
            (context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager)?.isLowRamDevice == true
        }.getOrDefault(false)
    }

    private val clientBuilder: OkHttpClient.Builder = run {
        val lowRam = isLowRamDevice
        val builder = OkHttpClient.Builder()
            .cookieJar(cookieJar)
            .dns(smartDns)
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .callTimeout(90, TimeUnit.SECONDS)
            .fastFallback(true)
            .retryOnConnectionFailure(true)
            .dispatcher(
                okhttp3.Dispatcher().apply {
                    maxRequests = if (lowRam) 48 else 128
                    // Cover grids hammer a single CDN host; a dedicated cover dispatcher is used
                    // for images, while catalogue/details traffic gets headroom here.
                    maxRequestsPerHost = if (lowRam) 12 else 24
                },
            )
            .connectionPool(
                okhttp3.ConnectionPool(
                    maxIdleConnections = if (lowRam) 12 else 24,
                    // Shorter than the old 5m to avoid dead NAT sockets on mobile carriers.
                    keepAliveDuration = 3,
                    timeUnit = TimeUnit.MINUTES,
                ),
            )
            .cache(
                Cache(
                    directory = File(context.cacheDir, "network_cache"),
                    maxSize = preferences.networkCacheSize().get().toLong() * 1024 * 1024,
                ),
            )
            .addInterceptor(UncaughtExceptionInterceptor())
            .addInterceptor(TransientRetryInterceptor())
            .addInterceptor(UserAgentInterceptor(::defaultUserAgentProvider))
            .addInterceptor(CoverRecoveryInterceptor())
        // OkHttp's BridgeInterceptor transparently decodes gzip AFTER all application
        // interceptors, so CloudflareInterceptor and extension interceptors always see
        // decoded text. Keiyoushi 1.6 extensions append their own
        // CompressionInterceptor(Brotli, Gzip, Zstd) after their interceptors; adding one
        // here would set Accept-Encoding early and make downstream decompression skip
        // compressed bodies (MangaFire NPE / AsuraScans fingerprint-mismatch failures).

        if (isDebug && preferences.verboseLogging().get()) {
            val httpLoggingInterceptor = HttpLoggingInterceptor().apply {
                level = HttpLoggingInterceptor.Level.HEADERS
            }
            builder.addNetworkInterceptor(httpLoggingInterceptor)
        }

        builder
    }

    val client = clientBuilder
        .addInterceptor(
            CloudflareInterceptor(
                context = context,
                cookieManager = cookieJar,
                defaultUserAgentProvider = ::defaultUserAgentProvider,
                webViewHttpFallback = WebViewHttpFallback(context, ::defaultUserAgentProvider),
            ),
        )
        .build()

    /**
     * @deprecated Since extension-lib 1.5
     */
    @Deprecated("The regular client handles Cloudflare by default")
    @Suppress("UNUSED")
    val cloudflareClient: OkHttpClient = client

    fun defaultUserAgentProvider(): String {
        val configured = preferences.defaultUserAgent().get().trim()
        if (preferences.defaultUserAgent().isSet() && configured.isNotBlank()) {
            return configured
        }
        // Unset preference: mirror the device WebView fingerprint instead of the hardcoded
        // fallback. Sessions and cf_clearance cookies are bound to the agent that earned them,
        // so every client (plugin fetches, covers, hidden solves, manual WebView) must share
        // one. NovelUpdates kills the login session when the same cookies arrive from two
        // different agents within minutes (plugin fetches used the device agent while covers
        // used the hardcoded one) - LnReader uses a single agent everywhere and holds login.
        return deviceWebViewUserAgent.ifBlank { configured }
    }

    /**
     * User agent for the JS plugin runtime fetches.
     *
     * Same value as [defaultUserAgentProvider]: one agent everywhere keeps cf_clearance cookies
     * (bound to the agent that earned them) valid across WebViews and OkHttp and keeps login
     * sessions alive on hosts that bind them to the agent (NovelUpdates).
     */
    fun pluginUserAgentProvider(): String = defaultUserAgentProvider()

    private val deviceWebViewUserAgent: String by lazy {
        // Genuine device WebView user agent: matches the system WebView and Android Conscrypt TLS stack.
        // Stripping the Version marker to pretend to be standalone desktop Chrome creates a TLS/UA mismatch
        // that triggers bot detection (Cloudflare) and invalidates agent-bound sessions.
        runCatching { android.webkit.WebSettings.getDefaultUserAgent(context) }
            .getOrDefault("")
            .trim()
    }
}
