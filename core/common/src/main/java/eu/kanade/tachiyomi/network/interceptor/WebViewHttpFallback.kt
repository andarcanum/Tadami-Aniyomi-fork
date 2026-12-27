package eu.kanade.tachiyomi.network.interceptor

import android.annotation.SuppressLint
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.webkit.JavascriptInterface
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import eu.kanade.tachiyomi.network.toAsciiUrl
import eu.kanade.tachiyomi.util.system.setDefaultSettings
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import logcat.LogPriority
import logcat.logcat
import okhttp3.Headers
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import java.io.ByteArrayInputStream
import java.util.Locale
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

/**
 * Executes a same-origin GET inside a hidden, window-attached WebView so sources that trust the
 * WebView network stack but reject OkHttp (fingerprint mismatch / bridged hosts) still resolve
 * content. The WebView renders the page, then runs `fetch()` with shared WebView cookies and
 * reports status, headers and body back through a JavascriptInterface. Returns a real OkHttp
 * [Response] only when the result is a valid, non-challenge HTTP response.
 */
class WebViewHttpFallback(
    private val context: Context,
    private val userAgentProvider: () -> String = { "" },
    private val timeoutMs: Long = 15_000L,
) {

    private val fallbackGate = Any()

    @SuppressLint("SetJavaScriptEnabled")
    fun execute(request: Request): Response? {
        if (!isWebViewFallbackEligible(request)) return null
        if (Looper.myLooper() == Looper.getMainLooper()) return null
        return synchronized(fallbackGate) { executeLocked(request) }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun executeLocked(request: Request): Response? {
        val handler = Handler(Looper.getMainLooper())
        val latch = CountDownLatch(1)
        val result = AtomicReference<Response?>(null)
        val completed = AtomicBoolean(false)
        val fetchDispatched = AtomicBoolean(false)
        val webViewRef = AtomicReference<WebView?>(null)
        val tornDown = AtomicBoolean(false)
        var readinessPollingStarted = false

        fun teardownOnMain() {
            if (!tornDown.compareAndSet(false, true)) return
            handler.removeCallbacksAndMessages(null)
            val webView = webViewRef.getAndSet(null) ?: return
            runCatching {
                webView.stopLoading()
                detachWebViewFromWindow(webView)
                webView.destroy()
            }
        }

        fun complete(response: Response?) {
            if (!completed.compareAndSet(false, true)) return
            result.set(response)
            latch.countDown()
        }

        handler.post {
            val webView = runCatching {
                object : WebView(context) {
                    // The hidden fallback WebView must never swallow touches meant for the app.
                    override fun dispatchTouchEvent(event: android.view.MotionEvent): Boolean = false
                }.apply {
                    setDefaultSettings()
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.userAgentString = request.header("User-Agent") ?: userAgentProvider()
                }
            }.getOrNull()
            if (webView == null) {
                logcat(TAG, LogPriority.WARN) { "failed to create WebView for ${request.url}" }
                complete(null)
                return@post
            }
            webViewRef.set(webView)
            runCatching { attachWebViewToWindow(webView) }.onFailure { error ->
                logcat(TAG, LogPriority.WARN) { "failed to attach WebView for ${request.url}: $error" }
            }

            val bridge = Bridge { payload ->
                val response = runCatching { parseWebViewFetchPayload(request, payload) }.getOrNull()
                if (response == null) {
                    logcat(TAG, LogPriority.WARN) {
                        "rejected payload for ${request.url}: ${describeRejectedPayload(payload)}"
                    }
                }
                handler.post { teardownOnMain() }
                complete(response)
            }
            webView.addJavascriptInterface(bridge, BRIDGE_NAME)
            val allowDomFallback = isWebViewDomCaptureEligible(request)

            fun dispatchFetch(view: WebView) {
                if (!fetchDispatched.compareAndSet(false, true)) return
                val script = buildFetchScript(request, allowDomFallback)
                runCatching {
                    view.evaluateJavascript(script, null)
                }.onFailure { error ->
                    logcat(TAG, LogPriority.WARN) { "fetch script failed for ${request.url}: $error" }
                    handler.post { teardownOnMain() }
                    complete(null)
                }
            }

            fun startReadinessPolling(initialDelayMs: Long) {
                if (readinessPollingStarted || tornDown.get() || fetchDispatched.get()) return
                readinessPollingStarted = true
                val poller = object : Runnable {
                    override fun run() {
                        if (tornDown.get() || fetchDispatched.get()) return
                        val activeView = webViewRef.get() ?: return
                        val currentUrl = activeView.url.orEmpty()
                        if (currentUrl.isBlank() || currentUrl.equals("about:blank", ignoreCase = true)) {
                            handler.postDelayed(this, READINESS_POLL_INTERVAL_MS)
                            return
                        }
                        runCatching {
                            activeView.evaluateJavascript(
                                CloudflareChallengeDetector.pageReadyProbeJs,
                            ) { probeResult ->
                                if (tornDown.get() || fetchDispatched.get()) return@evaluateJavascript
                                when (probeResult?.trim()?.trim('"')) {
                                    "ready" -> dispatchFetch(activeView)
                                    "challenge", "waiting" ->
                                        handler.postDelayed(this, READINESS_POLL_INTERVAL_MS)
                                    else -> handler.postDelayed(this, READINESS_POLL_INTERVAL_MS)
                                }
                            }
                        }.onFailure {
                            handler.postDelayed(this, READINESS_POLL_INTERVAL_MS)
                        }
                    }
                }
                handler.postDelayed(poller, initialDelayMs)
            }

            webView.webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView, url: String?) {
                    startReadinessPolling(0L)
                }

                override fun onReceivedError(
                    view: WebView,
                    req: WebResourceRequest,
                    error: WebResourceError,
                ) {
                    if (req.isForMainFrame) {
                        logcat(TAG, LogPriority.WARN) {
                            "main-frame error ${error.errorCode} ${error.description} for ${request.url}"
                        }
                        handler.post { teardownOnMain() }
                        complete(null)
                    }
                }

                override fun shouldInterceptRequest(
                    view: WebView,
                    req: WebResourceRequest,
                ): WebResourceResponse? {
                    val requestUrl = req.url?.toString() ?: return null
                    if (!shouldBlockSolveSubresource(requestUrl, request.url.host)) return null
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
            runCatching { webView.loadUrl(request.url.toString()) }.onFailure { error ->
                logcat(TAG, LogPriority.WARN) { "loadUrl failed for ${request.url}: $error" }
                handler.post { teardownOnMain() }
                complete(null)
            }
            // Start probing even when onPageFinished never fires; repeated onPageFinished calls
            // are guarded by readinessPollingStarted.
            handler.postDelayed({ startReadinessPolling(0L) }, READINESS_START_DELAY_MS)
        }

        val finished = runCatching { latch.await(timeoutMs, TimeUnit.MILLISECONDS) }.getOrDefault(false)
        if (!finished) {
            logcat(TAG, LogPriority.WARN) { "fallback timed out after ${timeoutMs}ms for ${request.url}" }
            handler.post { teardownOnMain() }
            return null
        }
        return runCatching { result.get() }.getOrNull()
    }

    @SuppressLint("JavascriptInterface")
    internal class Bridge(
        private val onMessage: (String) -> Unit,
    ) {
        @JavascriptInterface
        fun postMessage(payload: String) {
            onMessage(payload)
        }
    }

    private fun buildFetchScript(request: Request, allowDomFallback: Boolean): String {
        val urlLiteral = JsonPrimitive(request.url.toString()).toString()
        val headerMap = request.headers.names()
            .filter { name -> shouldForwardFetchHeader(name.lowercase(Locale.ROOT)) }
            .associateWith { name -> request.header(name).orEmpty() }
        val headersLiteral = buildJsonObject {
            headerMap.forEach { (name, value) -> put(name, JsonPrimitive(value)) }
        }.toString()
        val referrer = sameOriginReferrer(request)
        val referrerOption = if (referrer != null) {
            "referrer: ${JsonPrimitive(referrer)},\n"
        } else {
            ""
        }
        val allowDomFallbackLiteral = allowDomFallback.toString()
        return """
            (function() {
                var headers = $headersLiteral;
                var bridge = $BRIDGE_NAME;
                function postDomFallback() {
                    try {
                        var contentType = (document.contentType || '').toLowerCase();
                        if (contentType.indexOf('json') !== -1) {
                            var json = document.body ? (document.body.innerText || document.body.textContent || '') : '';
                            bridge.postMessage(JSON.stringify({
                                ok: true,
                                mode: 'dom',
                                status: 200,
                                url: location.href,
                                headers: { 'Content-Type': 'application/json; charset=utf-8' },
                                body: json
                            }));
                            return;
                        }
                        var html = document.documentElement ? document.documentElement.outerHTML : '';
                        bridge.postMessage(JSON.stringify({
                            ok: true,
                            mode: 'dom',
                            status: 200,
                            url: location.href,
                            headers: { 'Content-Type': 'text/html; charset=utf-8' },
                            body: html
                        }));
                    } catch (e) {
                        bridge.postMessage(JSON.stringify({ ok: false, status: 0, error: String(e) }));
                    }
                }
                fetch($urlLiteral, {
                    method: 'GET',
                    credentials: 'include',
                    headers: headers,
                    redirect: 'follow',
                    $referrerOption
                }).then(function(r) {
                    return r.text().then(function(text) {
                        var outHeaders = {};
                        r.headers.forEach(function(value, key) { outHeaders[key] = value; });
                        if (r.status >= 200 && r.status < 400 && text && text.length > 0) {
                            bridge.postMessage(JSON.stringify({
                                ok: true,
                                mode: 'fetch',
                                status: r.status,
                                url: r.url,
                                headers: outHeaders,
                                body: text
                            }));
                            return;
                        }
                        if ($allowDomFallbackLiteral) {
                            postDomFallback();
                            return;
                        }
                        bridge.postMessage(JSON.stringify({
                            ok: false,
                            status: r.status || 0,
                            error: 'HTTP ' + r.status,
                            url: r.url
                        }));
                    });
                }).catch(function(e) {
                    if ($allowDomFallbackLiteral) {
                        postDomFallback();
                        return;
                    }
                    bridge.postMessage(JSON.stringify({ ok: false, status: 0, error: String(e) }));
                });
            })();
        """.trimIndent()
    }

    private companion object {
        const val BRIDGE_NAME = "AuroraWebViewHttpFallback"
        const val TAG = "WebViewHttpFallback"
        const val READINESS_POLL_INTERVAL_MS = 150L
        const val READINESS_START_DELAY_MS = 200L
    }
}

private val FORBIDDEN_FETCH_HEADERS = setOf(
    "user-agent",
    "referer",
    "origin",
    "cookie",
    "cookie2",
    "host",
    "content-length",
    "connection",
    "accept-encoding",
    "keep-alive",
    "te",
    "trailer",
    "transfer-encoding",
    "upgrade",
    "dnt",
    "via",
)

private fun shouldForwardFetchHeader(lowerName: String): Boolean {
    if (lowerName in FORBIDDEN_FETCH_HEADERS) return false
    if (lowerName.startsWith("sec-") || lowerName.startsWith("proxy-")) return false
    return true
}

internal fun isWebViewFallbackEligible(request: Request): Boolean {
    if (!request.method.equals("GET", ignoreCase = true)) return false
    if (CoverRequestPolicy.isCoverRequest(request)) return false
    if (isBinaryMediaRequest(request)) return false
    return true
}

internal fun isWebViewDomCaptureEligible(request: Request): Boolean {
    if (!isWebViewFallbackEligible(request)) return false
    if (request.header("Authorization") != null) return false
    if (request.headers.names().any { it.startsWith("X-", ignoreCase = true) }) return false
    val accept = request.header("Accept")?.trim()
    if (!accept.isNullOrBlank()) {
        val lower = accept.lowercase(Locale.ROOT)
        val jsonOnly = (lower.contains("application/json") || lower.contains("text/json")) &&
            !lower.contains("text/html") &&
            !lower.contains("*/*")
        if (jsonOnly) return false
    }
    return true
}

internal fun buildCapturedHtmlResponse(
    request: Request,
    capturedHtml: String?,
    finalUrl: String? = null,
): Response? {
    if (!isWebViewDomCaptureEligible(request)) return null
    if (capturedHtml.isNullOrBlank() || capturedHtml.length < 200) return null
    if (CloudflareChallengeDetector.isBlockingChallengePage(capturedHtml)) return null
    return Response.Builder()
        .request(request)
        .protocol(Protocol.HTTP_1_1)
        .code(200)
        .message("OK")
        .header("Content-Type", "text/html; charset=utf-8")
        .body(capturedHtml.toResponseBody("text/html; charset=utf-8".toMediaType()))
        .build()
}

internal fun sameOriginReferrer(request: Request): String? {
    val referrer = request.header("Referer")
        ?.trim()
        ?.takeIf { it.isNotBlank() }
        ?: return null
    val asciiReferrer = referrer.toAsciiUrl()
    val referrerUrl = asciiReferrer.toHttpUrlOrNull() ?: return null
    if (referrerUrl.scheme != request.url.scheme ||
        referrerUrl.host != request.url.host ||
        referrerUrl.port != request.url.port
    ) {
        return null
    }
    return asciiReferrer
}

private val BINARY_MEDIA_EXTENSIONS = setOf(
    "jpg", "jpeg", "png", "webp", "gif", "avif", "bmp", "ico",
    "mp4", "webm", "mkv", "avi", "mov",
    "mp3", "m4a", "ogg", "flac", "wav",
    "zip", "rar", "7z", "apk", "pdf", "epub", "cbz", "cbr",
)

internal fun isBinaryMediaRequest(request: Request): Boolean {
    val path = request.url.encodedPath.lowercase(Locale.ROOT)
    val extension = path.substringAfterLast('/', "").substringAfterLast('.', "")
    if (extension in BINARY_MEDIA_EXTENSIONS) return true

    val accept = request.header("Accept")?.lowercase(Locale.ROOT).orEmpty()
    if (accept.startsWith("image/") ||
        accept.startsWith("video/") ||
        accept.startsWith("audio/") ||
        accept.contains("application/octet-stream")
    ) {
        return true
    }
    return request.header("Range") != null
}

private val WEBVIEW_JSON = Json {
    ignoreUnknownKeys = true
    explicitNulls = false
}

private fun describeRejectedPayload(payload: String): String {
    val obj = runCatching { WEBVIEW_JSON.parseToJsonElement(payload) as? JsonObject }.getOrNull()
        ?: return "invalid-json"
    val mode = obj["mode"]?.let { runCatching { it.jsonPrimitive.contentOrNull }.getOrNull() }
    val status = obj["status"]?.let { runCatching { it.jsonPrimitive.intOrNull }.getOrNull() }
    val error = obj["error"]?.let { runCatching { it.jsonPrimitive.contentOrNull }.getOrNull() }
    if (error != null) {
        return "mode=$mode status=$status reason=$error"
    }
    val body = obj["body"]?.let { runCatching { it.jsonPrimitive.contentOrNull }.getOrNull() }.orEmpty()
    val title = extractPayloadTitle(body)
    return "mode=$mode status=$status reason=null bodyLen=${body.length} title=$title"
}

private fun extractPayloadTitle(body: String): String {
    val match = Regex("<title[^>]*>(.*?)</title>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
        .find(body.take(16_384))
    return match?.groupValues?.getOrNull(1)
        ?.replace(Regex("\\s+"), " ")
        ?.trim()
        .orEmpty()
        .take(60)
}

/**
 * Converts the JSON payload posted by [WebViewHttpFallback] into an OkHttp response.
 * Returns null for transport errors or any anti-bot/challenge page.
 */
internal fun parseWebViewFetchPayload(request: Request, payload: String): Response? {
    val obj = runCatching { WEBVIEW_JSON.parseToJsonElement(payload) as? JsonObject }
        .getOrNull() ?: return null
    val ok = obj["ok"]?.let { runCatching { it.jsonPrimitive.booleanOrNull }.getOrNull() } == true
    if (!ok) return null

    val status = obj["status"]?.let { runCatching { it.jsonPrimitive.intOrNull }.getOrNull() } ?: return null
    val body = obj["body"]?.let { runCatching { it.jsonPrimitive.contentOrNull }.getOrNull() }.orEmpty()

    val headersBuilder = Headers.Builder()
    val headersObj = obj["headers"] as? JsonObject
    headersObj?.forEach { (name, element) ->
        val value = runCatching { element.jsonPrimitive.contentOrNull }.getOrNull() ?: return@forEach
        val lower = name.lowercase(Locale.ROOT)
        // fetch() returns a decoded body; forwarding stale encoding/length headers breaks readers.
        if (lower == "content-encoding" || lower == "content-length") return@forEach
        headersBuilder.add(name, value)
    }
    val headers = headersBuilder.build()

    val server = headers["Server"]
    val cfMitigated = headers["cf-mitigated"]
    val bodyPeek = body.take(16_384)
    if (CloudflareChallengeDetector.isAntiBotChallengeResponse(status, server, cfMitigated, bodyPeek) ||
        CloudflareChallengeDetector.isBlockingChallengePage(body)
    ) {
        return null
    }

    val contentType = headers["Content-Type"]
    val contentTypeLower = contentType?.lowercase(Locale.ROOT).orEmpty()
    val trimmedBody = body.trimStart()
    val looksHtmlOrJson = contentTypeLower.contains("text/html") ||
        contentTypeLower.contains("application/json") ||
        contentTypeLower.contains("text/json") ||
        trimmedBody.startsWith("<") ||
        trimmedBody.startsWith("{") ||
        trimmedBody.startsWith("[")
    if (status !in 200..399 && !looksHtmlOrJson) return null

    val mediaType = contentType?.let { runCatching { it.toMediaTypeOrNull() }.getOrNull() }
    return Response.Builder()
        .request(request)
        .protocol(Protocol.HTTP_1_1)
        .code(status)
        .message(statusMessage(status))
        .headers(headers)
        .body(body.toResponseBody(mediaType))
        .build()
}

private fun statusMessage(status: Int): String = when (status) {
    200 -> "OK"
    201 -> "Created"
    202 -> "Accepted"
    204 -> "No Content"
    301 -> "Moved Permanently"
    302 -> "Found"
    303 -> "See Other"
    304 -> "Not Modified"
    307 -> "Temporary Redirect"
    308 -> "Permanent Redirect"
    400 -> "Bad Request"
    401 -> "Unauthorized"
    403 -> "Forbidden"
    404 -> "Not Found"
    429 -> "Too Many Requests"
    500 -> "Internal Server Error"
    502 -> "Bad Gateway"
    503 -> "Service Unavailable"
    504 -> "Gateway Timeout"
    else -> ""
}
