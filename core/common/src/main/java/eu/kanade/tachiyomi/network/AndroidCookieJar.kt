package eu.kanade.tachiyomi.network

import android.webkit.CookieManager
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

class AndroidCookieJar(
    private val enableCache: Boolean = true,
    private val flushExecutor: ScheduledExecutorService? = null,
    private val nowMs: () -> Long = System::currentTimeMillis,
    private val routineFlushDelayMs: Long = ROUTINE_FLUSH_DELAY_MS,
) : CookieJar {

    /**
     * Resolved on first use, not in the constructor. CookieManager.getInstance() initializes
     * the WebView framework; on Android 16 that dereferences ActivityThread.currentApplication()
     * and crashes when the jar is constructed from a background thread before the app is fully
     * attached (early DI warmup, resumed workers). By first-use time a real network request is
     * being served and the application is always attached.
     */
    private val manager by lazy { CookieManager.getInstance() }

    private data class CachedCookieHeader(
        val cookies: List<Cookie>,
        val expiresAtMs: Long,
    )

    private val cache = ConcurrentHashMap<String, CachedCookieHeader>()
    private val routineFlushPending = AtomicBoolean(false)

    private val routineFlushScheduler: ScheduledExecutorService by lazy {
        flushExecutor ?: Executors.newSingleThreadScheduledExecutor { runnable ->
            Thread(runnable, "cookie-flush").apply { isDaemon = true }
        }
    }

    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        if (cookies.isEmpty()) return

        val urlString = url.toString()
        val host = url.host.lowercase(Locale.ROOT)
        invalidate(host)

        cookies.forEach { manager.setCookie(urlString, it.toString()) }
        if (cookies.any { isCriticalCookie(it.name) }) {
            routineFlushPending.set(false)
            manager.flush()
        } else {
            scheduleRoutineFlush()
        }
    }

    override fun loadForRequest(url: HttpUrl): List<Cookie> {
        return get(url)
    }

    fun get(url: HttpUrl): List<Cookie> {
        val key = url.host.lowercase(Locale.ROOT)
        if (enableCache) {
            val cached = cache[key]
            if (cached != null) {
                if (nowMs() < cached.expiresAtMs) {
                    return cached.cookies
                }
                cache.remove(key, cached)
            }
        }

        val cookies = manager.getCookie(url.toString())
        val parsed = if (cookies != null && cookies.isNotEmpty()) {
            cookies.split(";").mapNotNull { Cookie.parse(url, it) }
        } else {
            emptyList()
        }
        if (enableCache) {
            cache[key] = CachedCookieHeader(parsed, nowMs() + CACHE_TTL_MS)
        }
        return parsed
    }

    fun remove(url: HttpUrl, cookieNames: List<String>? = null, maxAge: Int = -1): Int {
        val urlString = url.toString()
        invalidate(url.host)
        val cookies = manager.getCookie(urlString) ?: return 0

        fun List<String>.filterNames(): List<String> {
            return if (cookieNames != null) {
                this.filter { it in cookieNames }
            } else {
                this
            }
        }

        val removed = cookies.split(";")
            .map { it.substringBefore("=").trim() }
            .filter { it.isNotEmpty() }
            .filterNames()
            .onEach { manager.setCookie(urlString, "$it=;Max-Age=$maxAge") }
            .count()
        if (removed > 0) {
            routineFlushPending.set(false)
            manager.flush()
        }
        return removed
    }

    fun removeAll() {
        invalidateAll()
        routineFlushPending.set(false)
        manager.removeAllCookies {}
    }

    fun invalidate(host: String) {
        if (!enableCache) return
        cache.remove(host.lowercase(Locale.ROOT))
    }

    fun invalidateAll() {
        cache.clear()
    }

    private fun scheduleRoutineFlush() {
        if (!routineFlushPending.compareAndSet(false, true)) return
        try {
            routineFlushScheduler.schedule(
                {
                    if (routineFlushPending.compareAndSet(true, false)) {
                        runCatching { manager.flush() }
                    }
                },
                routineFlushDelayMs,
                TimeUnit.MILLISECONDS,
            )
        } catch (_: RejectedExecutionException) {
            routineFlushPending.set(false)
        }
    }

    private fun isCriticalCookie(name: String): Boolean {
        val lower = name.lowercase(Locale.ROOT)
        return lower == "cf_clearance" ||
            lower.startsWith("__ddg1") ||
            lower.startsWith("__ddg2") ||
            lower.startsWith("wordpress_logged_in") ||
            lower == "session" ||
            lower == "token" ||
            lower == "auth"
    }

    companion object {
        internal const val CACHE_TTL_MS: Long = 3_000L
        internal const val ROUTINE_FLUSH_DELAY_MS: Long = 1_000L
    }
}
