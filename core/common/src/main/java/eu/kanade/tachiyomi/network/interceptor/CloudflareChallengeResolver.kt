package eu.kanade.tachiyomi.network.interceptor

import android.annotation.SuppressLint
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.webkit.CookieManager
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import eu.kanade.tachiyomi.network.AndroidCookieJar
import eu.kanade.tachiyomi.util.system.toast
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.Cookie
import okhttp3.Headers
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Request
import tachiyomi.i18n.MR
import java.io.ByteArrayInputStream
import java.util.Locale
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executor
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

interface CloudflareChallengeResolver {
    fun resolve(originalRequest: Request, oldCookie: Cookie?)
}

internal class WebViewCloudflareChallengeResolver(
    private val context: Context,
    private val cookieManager: AndroidCookieJar,
    private val mainExecutor: Executor,
    private val createWebView: (Request) -> WebView,
    private val parseHeaders: (Headers) -> Map<String, String>,
    private val isWebViewOutdated: (WebView) -> Boolean,
) : CloudflareChallengeResolver {

    @SuppressLint("SetJavaScriptEnabled")
    override fun resolve(originalRequest: Request, oldCookie: Cookie?) {
        val latch = CountDownLatch(1)
        val handler = Handler(Looper.getMainLooper())
        // Single timeout source: the waiter's polling clock and the latch backstop share
        // the same constant so they can never drift apart.
        val waiter = CloudflareClearanceWaiter(maxWaitMs = CHALLENGE_RESOLVE_TIMEOUT_MS)

        val webview = AtomicReference<WebView?>(null)
        val hasInteractiveWidget = AtomicBoolean(false)
        val released = AtomicBoolean(false)
        var pollingScheduled = false
        // Fingerprint-mismatch signal: the hidden WebView finished at least one main-frame
        // load. If it shows a clean page (no widget, no challenge markers) yet no clearance
        // appears, OkHttp is fingerprinted but the WebView is trusted - a manual solve cannot
        // help (there is no captcha in the visible WebView either), only the WebView bridge can.
        val pageFinishedOnce = AtomicBoolean(false)
        val cleanPageConfirmed = AtomicBoolean(false)
        val cleanPageCheckPending = AtomicBoolean(false)
        val isFingerprintMismatch = AtomicBoolean(false)
        val isDestroyed = AtomicBoolean(false)
        val capturedHtmlRef = AtomicReference<String?>(null)
        val capturedUrlRef = AtomicReference<String?>(null)

        fun recordCapturedDom(dom: CapturedDom?) {
            capturedHtmlRef.set(dom?.html)
            capturedUrlRef.set(dom?.finalUrl)
        }

        fun captureMismatchDomSyncIfEligible() {
            if (isWebViewDomCaptureEligible(originalRequest)) {
                recordCapturedDom(captureDomSync(webview.get(), isDestroyed))
            }
        }

        val origRequestUrl = originalRequest.url.toString()
        val headers = parseHeaders(originalRequest.headers)
        val oldDdosGuardCookie = runCatching {
            cookieManager.get(originalRequest.url).firstOrNull { isDdosGuardClearanceCookieName(it.name) }
        }.getOrNull()

        fun release() {
            if (!released.compareAndSet(false, true)) return
            handler.removeCallbacksAndMessages(null)
            latch.countDown()
        }

        fun cookiePresent(): Boolean {
            // The solve WebView sets clearance cookies directly in CookieManager; bypass the
            // jar's 3s read cache so fresh __ddg/cf_clearance values are visible instantly.
            runCatching { cookieManager.invalidate(originalRequest.url.host) }
            if (hasNewCloudflareClearance(originalRequest, oldCookie)) return true
            if (hasNewDdosGuardClearance(originalRequest, oldDdosGuardCookie)) return true
            if (cleanPageConfirmed.get() && hasAnyDdosGuardCookie(originalRequest)) return true
            return false
        }

        // Poll for the cf_clearance cookie. Cloudflare solves the challenge asynchronously
        // (after the first onPageFinished) and may set the cookie without a redirect, so a
        // single onPageFinished check is not enough -- we must keep probing.
        val poller = object : Runnable {
            override fun run() {
                if (released.get()) return
                if (waiter.tick(::cookiePresent)) {
                    CookieManager.getInstance().flush()
                    release()
                    return
                }
                if (waiter.shouldRelease) {
                    release()
                    return
                }
                handler.postDelayed(this, waiter.pollIntervalMs)
            }
        }

        fun schedulePolling() {
            if (released.get() || pollingScheduled) return
            pollingScheduled = true
            handler.post(poller)
        }

        mainExecutor.execute {
            val createdWebView = createWebView(originalRequest)
            webview.set(createdWebView)

            createdWebView.webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView, url: String) {
                    pageFinishedOnce.set(true)
                    // Success is signaled only by the presence of the cf_clearance cookie, not by
                    // the page finishing loading. The challenge JS runs after this callback, so
                    // releasing here (the old behaviour) killed the WebView mid-solve and the
                    // bypass failed even though the cookie would have appeared moments later.
                    if (waiter.onPageFinished(::cookiePresent)) {
                        CookieManager.getInstance().flush()
                        release()
                        return
                    }
                    // Do NOT release here on Turnstile/widget detection. The probe only proves
                    // that a turnstile element is present in the DOM, which is also true for
                    // challenges Cloudflare auto-solves asynchronously after onPageFinished --
                    // releasing now would kill the WebView mid-solve (the exact bug this poll
                    // exists to fix). Interactivity is therefore only reported after the polling
                    // window has elapsed, via the sync fallback in the post-latch block below.
                    schedulePolling()

                    // Instant clean-page detection: most fingerprint-mismatched hosts (and
                    // DDoS-Guard pages that already carry __ddg) settle far earlier than the
                    // soft wait limit. Probe once shortly after load instead of sleeping seconds.
                    if (!waiter.bypassed && cleanPageCheckPending.compareAndSet(false, true)) {
                        handler.postDelayed({
                            cleanPageCheckPending.set(false)
                            if (released.get() || waiter.bypassed || isDestroyed.get()) return@postDelayed
                            probeChallengeMarkersAsync(webview.get(), isDestroyed) { hasMarkers ->
                                if (hasMarkers || released.get() || waiter.bypassed || isDestroyed.get()) {
                                    return@probeChallengeMarkersAsync
                                }
                                cleanPageConfirmed.set(true)
                                if (waiter.tick(::cookiePresent)) {
                                    runCatching { CookieManager.getInstance().flush() }
                                    release()
                                } else {
                                    val finishMismatch = {
                                        isFingerprintMismatch.set(true)
                                        release()
                                    }
                                    if (isWebViewDomCaptureEligible(originalRequest)) {
                                        captureDomAsync(webview.get(), isDestroyed) { dom ->
                                            recordCapturedDom(dom)
                                            finishMismatch()
                                        }
                                    } else {
                                        finishMismatch()
                                    }
                                }
                            }
                        }, CLEAN_PAGE_CHECK_DELAY_MS)
                    }
                }

                override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                    if (request.isForMainFrame) {
                        // A main-frame load failure means the challenge cannot complete.
                        release()
                    }
                }

                override fun onReceivedHttpError(
                    view: WebView,
                    request: WebResourceRequest,
                    errorResponse: WebResourceResponse,
                ) {
                    if (request.isForMainFrame) {
                        // Don't release on HTTP errors: CF error codes mark a challenge (keep
                        // polling for the cookie) and other status codes (429/502 "page expired"
                        // mid-challenge) are expected, so releasing here would abort a solve.
                    }
                }

                override fun shouldInterceptRequest(
                    view: WebView,
                    request: WebResourceRequest,
                ): WebResourceResponse? {
                    val requestUrl = request.url?.toString() ?: return null
                    if (!shouldBlockSolveSubresource(requestUrl, originalRequest.url.host)) {
                        return null
                    }
                    return WebResourceResponse(
                        "text/plain",
                        "utf-8",
                        200,
                        "OK",
                        mutableMapOf(),
                        ByteArrayInputStream(ByteArray(0)),
                    )
                }
            }

            createdWebView.loadUrl(origRequestUrl, headers)
        }

        var interrupted = false

        // Stage 1 -- optimistic wait. Most managed challenges self-solve within a couple of
        // seconds, so we first wait only up to the *soft* limit; the poller keeps running in
        // the background and releases the latch as soon as the cookie appears.
        try {
            latch.await(waiter.softLimitMs, TimeUnit.MILLISECONDS)

            // Stage 2 -- fast-fail interactive challenges. If no cookie arrived within the
            // optimistic window and the page shows a human-verification widget (Turnstile), that
            // challenge will never self-solve, so fail it here instead of sitting out the full
            // timeout. Widget-free challenges (or a cookie that appears during the probe) keep
            // their remaining time below, so slow auto-solves are not aborted.
            val shouldCheckWidget = !waiter.bypassed &&
                !isFingerprintMismatch.get() &&
                !released.get() &&
                !hasInteractiveWidget.get()
            if (shouldCheckWidget && detectInteractiveWidgetSync(webview.get(), isDestroyed)) {
                hasInteractiveWidget.set(true)
                release()
            } else if (!waiter.bypassed && !isFingerprintMismatch.get() && !released.get()) {
                // Fast-fail fingerprint mismatches too: the hidden WebView already finished a
                // clean page (no widget, no challenge markers) yet no clearance appeared, so the
                // remaining wait would only burn ~21s for a cookie that is never issued - the
                // caller routes these hosts via the WebView bridge instead.
                if (pageFinishedOnce.get() && !detectChallengeMarkersSync(webview.get(), isDestroyed)) {
                    captureMismatchDomSyncIfEligible()
                    isFingerprintMismatch.set(true)
                    release()
                } else {
                    // Stage 3 -- give a widget-free auto-solve the rest of the window up to the hard cap.
                    latch.await(CHALLENGE_RESOLVE_TIMEOUT_MS - waiter.softLimitMs, TimeUnit.MILLISECONDS)
                    val stillUnbypassed = !waiter.bypassed && !isFingerprintMismatch.get() && !released.get() &&
                        pageFinishedOnce.get()
                    if (stillUnbypassed && !detectChallengeMarkersSync(webview.get(), isDestroyed)) {
                        captureMismatchDomSyncIfEligible()
                        isFingerprintMismatch.set(true)
                    }
                }
            }
        } catch (e: InterruptedException) {
            interrupted = true
            throw e
        } finally {
            // P5: stop the poller the moment the wait ends - with a congested main thread the
            // poller used to outlive the resolve (running sync cookie probes on main) long
            // after the WebView was destroyed.
            release()
            isDestroyed.set(true)
            val interactiveAtTeardown = hasInteractiveWidget.get()
            // Guaranteed teardown: an interrupted worker thread used to unwind before this
            // block ran, leaking the created WebView (an OOM driver on low-heap devices).
            mainExecutor.execute {
                val createdWebView = webview.get()
                try {
                    if (!interrupted && !waiter.bypassed) {
                        runCatching {
                            val outdated = createdWebView?.let(isWebViewOutdated) == true
                            if (outdated) {
                                context.toast(MR.strings.information_webview_outdated, Toast.LENGTH_LONG)
                            } else if (interactiveAtTeardown) {
                                context.toast(
                                    MR.strings.information_cloudflare_interactive_challenge,
                                    Toast.LENGTH_LONG,
                                )
                            }
                        }
                    }
                } finally {
                    createdWebView?.run {
                        stopLoading()
                        // The solve WebView may be attached behind the activity's content in a
                        // HiddenWebViewHost; destroying it while attached leaks the view hierarchy reference.
                        detachWebViewFromWindow(this)
                        destroy()
                    }
                }
            }
        }

        if (!waiter.bypassed) {
            if (hasInteractiveWidget.get()) {
                throw CloudflareInteractiveChallengeException()
            }

            // OkHttp challenged, hidden WebView clean: fingerprint mismatch, not a solvable
            // challenge. The visible WebView shows the same clean logged-in page with no captcha,
            // so registering a manual solve would only show a dead-end button. Route via the
            // WebView bridge instead (caller marks the host).
            if (isFingerprintMismatch.get()) {
                throw CloudflareFingerprintMismatchException(capturedHtmlRef.get(), capturedUrlRef.get())
            }

            throw CloudflareBypassException()
        }
    }

    private fun captureDomAsync(
        webview: WebView?,
        isDestroyed: AtomicBoolean,
        onCaptured: (CapturedDom?) -> Unit,
    ) {
        if (webview == null || isDestroyed.get()) {
            onCaptured(null)
            return
        }
        mainExecutor.execute {
            if (isDestroyed.get()) {
                onCaptured(null)
                return@execute
            }
            try {
                webview.evaluateJavascript(DOM_CAPTURE_PROBE_JS) { result ->
                    onCaptured(parseCapturedDomPayload(result))
                }
            } catch (_: Throwable) {
                onCaptured(null)
            }
        }
    }

    private fun captureDomSync(webview: WebView?, isDestroyed: AtomicBoolean): CapturedDom? {
        if (webview == null || isDestroyed.get()) return null
        val checkLatch = CountDownLatch(1)
        val captured = AtomicReference<CapturedDom?>(null)
        mainExecutor.execute {
            if (isDestroyed.get()) {
                checkLatch.countDown()
                return@execute
            }
            try {
                webview.evaluateJavascript(DOM_CAPTURE_PROBE_JS) { result ->
                    captured.set(parseCapturedDomPayload(result))
                    checkLatch.countDown()
                }
            } catch (_: Throwable) {
                checkLatch.countDown()
            }
        }
        checkLatch.await(2, TimeUnit.SECONDS)
        return captured.get()
    }

    private fun hasNewCloudflareClearance(originalRequest: Request, oldCookie: Cookie?): Boolean {
        return hasNewCloudflareClearance(
            originalUrl = originalRequest.url,
            oldCookie = oldCookie,
            cookieLookup = { url -> cookieManager.get(url) },
        )
    }

    private fun detectInteractiveWidgetSync(webview: WebView?, isDestroyed: AtomicBoolean): Boolean {
        if (webview == null || isDestroyed.get()) return false
        val checkLatch = CountDownLatch(1)
        val detected = AtomicBoolean(false)
        mainExecutor.execute {
            if (isDestroyed.get()) {
                checkLatch.countDown()
                return@execute
            }
            try {
                webview.evaluateJavascript(INTERACTIVE_WIDGET_PROBE) { result ->
                    detected.set(result == "true")
                    checkLatch.countDown()
                }
            } catch (_: Throwable) {
                checkLatch.countDown()
            }
        }
        checkLatch.await(2, TimeUnit.SECONDS)
        return detected.get()
    }

    private fun detectChallengeMarkersSync(webview: WebView?, isDestroyed: AtomicBoolean): Boolean {
        if (webview == null || isDestroyed.get()) return true
        val checkLatch = CountDownLatch(1)
        val detected = AtomicBoolean(true)
        mainExecutor.execute {
            if (isDestroyed.get()) {
                checkLatch.countDown()
                return@execute
            }
            try {
                webview.evaluateJavascript(CHALLENGE_MARKERS_PROBE) { result ->
                    // "true" = challenge markers present, "false" = clean page, null = unknown.
                    detected.set(result != "false")
                    checkLatch.countDown()
                }
            } catch (_: Throwable) {
                checkLatch.countDown()
            }
        }
        checkLatch.await(2, TimeUnit.SECONDS)
        return detected.get()
    }

    private fun probeChallengeMarkersAsync(
        webview: WebView?,
        isDestroyed: AtomicBoolean,
        onResult: (Boolean) -> Unit,
    ) {
        if (webview == null || isDestroyed.get()) {
            onResult(true)
            return
        }
        mainExecutor.execute {
            if (isDestroyed.get()) {
                onResult(true)
                return@execute
            }
            try {
                webview.evaluateJavascript(CHALLENGE_MARKERS_PROBE) { result ->
                    onResult(result != "false")
                }
            } catch (_: Throwable) {
                onResult(true)
            }
        }
    }

    private fun hasNewDdosGuardClearance(originalRequest: Request, oldCookie: Cookie?): Boolean {
        return hasNewDdosGuardClearance(
            originalUrl = originalRequest.url,
            oldCookie = oldCookie,
            cookieLookup = { url -> cookieManager.get(url) },
        )
    }

    private fun hasAnyDdosGuardCookie(originalRequest: Request): Boolean {
        return runCatching { cookieManager.get(originalRequest.url) }
            .getOrNull()
            ?.any { isAnyDdosGuardCookieName(it.name) } == true
    }
}

// P7: single source of the widget probe - shared with the manual WebView screen.
internal val INTERACTIVE_WIDGET_PROBE = CloudflareChallengeDetector.interactiveWidgetProbeJs

/**
 * True when the loaded WebView document still looks like a Cloudflare challenge
 * (interstitial / error / widget remnants). False means a clean content page loaded with
 * no challenge - the OkHttp-vs-WebView fingerprint-mismatch signal. Unknown probe results
 * conservatively count as a challenge so genuine failures keep the manual-solve path.
 */
internal val CHALLENGE_MARKERS_PROBE = CloudflareChallengeDetector.challengeMarkersProbeJs

// P4: a clearance counts as new only when it differs from the cookie we entered the solve
// with, and only on the ORIGINAL host. The previous cross-host OR-branch accepted any
// cf_clearance sitting on a different domain (which cannot clear the original host),
// releasing the solve early into a guaranteed failure. CF sets the clearance on the
// registrable domain, so a redirect mid-challenge still lands in the original-host lookup.
internal fun hasNewCloudflareClearance(
    originalUrl: HttpUrl,
    oldCookie: Cookie?,
    cookieLookup: (HttpUrl) -> List<Cookie>,
): Boolean {
    val cookie = cookieLookup(originalUrl).firstOrNull { it.name == "cf_clearance" }
    return cookie != null && cookie != oldCookie
}

internal fun isDdosGuardClearanceCookieName(name: String): Boolean {
    val lower = name.lowercase(Locale.ROOT)
    return lower.startsWith("__ddg1") || lower.startsWith("__ddg2")
}

internal fun isAnyDdosGuardCookieName(name: String): Boolean =
    name.lowercase(Locale.ROOT).startsWith("__ddg")

internal fun hasNewDdosGuardClearance(
    originalUrl: HttpUrl,
    oldCookie: Cookie?,
    cookieLookup: (HttpUrl) -> List<Cookie>,
): Boolean {
    val cookie = cookieLookup(originalUrl).firstOrNull { isDdosGuardClearanceCookieName(it.name) }
    return cookie != null && cookie != oldCookie
}

private val SOLVE_BLOAT_DOMAINS = listOf(
    "google-analytics.com",
    "googletagmanager.com",
    "doubleclick.net",
    "facebook.net",
    "connect.facebook.net",
    "mc.yandex.ru",
    "metrika.yandex.ru",
    "an.yandex.ru",
    "googlesyndication.com",
    "adservice.google.com",
    "amazon-adsystem.com",
    "scorecardresearch.com",
    "criteo.com",
    "taboola.com",
    "outbrain.com",
)

private val SOLVE_BLOAT_EXTENSIONS = listOf(".mp4", ".webm", ".woff2")

/**
 * True for obvious non-challenge subresource bloat that may be skipped while the hidden solve
 * WebView renders a challenge. Challenge infrastructure, the page origin, scripts/XHR/HTML/CSS
 * and images (needed by the Turnstile canvas) are never blocked.
 */
internal fun shouldBlockSolveSubresource(requestUrl: String, mainFrameHost: String): Boolean {
    val url = requestUrl.toHttpUrlOrNull() ?: return false
    val host = url.host.lowercase(Locale.ROOT)
    val mainHost = mainFrameHost.lowercase(Locale.ROOT)
    val path = url.encodedPath.lowercase(Locale.ROOT)

    if (host == mainHost) return false
    if (host == "challenges.cloudflare.com") return false
    if (host == "ddos-guard.net" || host.endsWith(".ddos-guard.net")) return false
    if (path.contains("/cdn-cgi/")) return false

    if (SOLVE_BLOAT_DOMAINS.any { host == it || host.endsWith(".$it") }) return true
    if (SOLVE_BLOAT_EXTENSIONS.any { path.endsWith(it) }) return true
    return false
}

private const val CHALLENGE_RESOLVE_TIMEOUT_MS = 20_000L
private const val CLEAN_PAGE_CHECK_DELAY_MS = 600L

open class CloudflareBypassException : Exception()
class CloudflareInteractiveChallengeException : CloudflareBypassException()

/**
 * OkHttp is challenged but the hidden WebView loads a clean page (no widget, no challenge
 * markers) and earns no clearance: the WebView fingerprint is trusted, OkHttp's is not.
 * A visible manual solve shows the same clean page with no captcha, so it cannot help -
 * the host must be served via the WebView bridge instead. Handled separately from
 * [CloudflareBypassException] so no dead-end manual-solve prompt is registered.
 */
class CloudflareFingerprintMismatchException(
    val capturedHtml: String? = null,
    val finalUrl: String? = null,
) : CloudflareBypassException()

internal data class CapturedDom(
    val html: String?,
    val finalUrl: String?,
)

internal val DOM_CAPTURE_PROBE_JS = """
    (function() {
        try {
            return JSON.stringify({
                url: location.href,
                html: document.documentElement ? document.documentElement.outerHTML : ''
            });
        } catch (_) {
            return null;
        }
    })();
""".trimIndent()

private val DOM_CAPTURE_JSON = Json { ignoreUnknownKeys = true }

internal fun parseCapturedDomPayload(result: String?): CapturedDom? {
    if (result.isNullOrBlank() || result == "null") return null
    val root = runCatching { DOM_CAPTURE_JSON.parseToJsonElement(result) }.getOrNull() ?: return null
    val obj = when (root) {
        is JsonObject -> root
        is JsonPrimitive ->
            root.contentOrNull
                ?.takeIf { root.isString }
                ?.let { inner ->
                    runCatching { DOM_CAPTURE_JSON.parseToJsonElement(inner) as? JsonObject }.getOrNull()
                }
        else -> null
    } ?: return null
    val html = obj["html"]?.let { runCatching { it.jsonPrimitive.contentOrNull }.getOrNull() }
    val finalUrl = obj["url"]?.let { runCatching { it.jsonPrimitive.contentOrNull }.getOrNull() }
    return CapturedDom(html, finalUrl)
}
