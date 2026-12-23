package eu.kanade.tachiyomi.network

import android.webkit.CookieManager
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl

class AndroidCookieJar : CookieJar {

    /**
     * Resolved on first use, not in the constructor. CookieManager.getInstance() initializes
     * the WebView framework; on Android 16 that dereferences ActivityThread.currentApplication()
     * and crashes when the jar is constructed from a background thread before the app is fully
     * attached (early DI warmup, resumed workers). By first-use time a real network request is
     * being served and the application is always attached.
     */
    private val manager by lazy { CookieManager.getInstance() }

    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        val urlString = url.toString()

        cookies.forEach { manager.setCookie(urlString, it.toString()) }
        manager.flush()
    }

    override fun loadForRequest(url: HttpUrl): List<Cookie> {
        return get(url)
    }

    fun get(url: HttpUrl): List<Cookie> {
        val cookies = manager.getCookie(url.toString())

        return if (cookies != null && cookies.isNotEmpty()) {
            cookies.split(";").mapNotNull { Cookie.parse(url, it) }
        } else {
            emptyList()
        }
    }

    fun remove(url: HttpUrl, cookieNames: List<String>? = null, maxAge: Int = -1): Int {
        val urlString = url.toString()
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
            manager.flush()
        }
        return removed
    }

    fun removeAll() {
        manager.removeAllCookies {}
    }
}
