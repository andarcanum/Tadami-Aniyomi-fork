package eu.kanade.tachiyomi.network.interceptor

import android.content.Context
import androidx.core.content.ContextCompat
import eu.kanade.tachiyomi.network.AndroidCookieJar
import eu.kanade.tachiyomi.util.system.isOutdated
import okhttp3.Interceptor
import okhttp3.Request
import okhttp3.Response
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.i18n.MR
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap

class CloudflareInterceptor(
    private val context: Context,
    private val cookieManager: AndroidCookieJar,
    defaultUserAgentProvider: () -> String,
    private val challengeResolver: CloudflareChallengeResolver? = null,
    // P3: injectable clock for the interactive-host negative cache (JVM-testable).
    private val clock: () -> Long = android.os.SystemClock::elapsedRealtime,
    private val webViewHttpFallback: WebViewHttpFallback? = null,
) : WebViewInterceptor(context, defaultUserAgentProvider) {

    private val challengeLockByHost = ConcurrentHashMap<String, Any>()
    private val webViewChallengeResolver = challengeResolver ?: WebViewCloudflareChallengeResolver(
        context = context,
        cookieManager = cookieManager,
        mainExecutor = ContextCompat.getMainExecutor(context),
        createWebView = this::createWebView,
        parseHeaders = this::parseHeaders,
        isWebViewOutdated = { it.isOutdated() },
    )

    override fun shouldIntercept(response: Response): Boolean {
        // Covers must never pay for a 30s hidden WebView solve: a challenged cover grid would
        // serialize dozens of solves on the global gate and ANR the app. Fail fast instead -
        // Coil shows a placeholder and the cover-host blacklist skips repeats.
        if (CoverRequestPolicy.isCoverRequest(response.request)) {
            return false
        }
        if (response.code !in ERROR_CODES) {
            return false
        }
        // Limit body inspection to a small prefix; challenge markup is at the top of the
        // document and full body parsing wastes memory on large pages. The detector covers
        // Cloudflare, DDoS-Guard and generic JS challenges, while ignoring valid JSON API errors.
        val bodyPeek = response.peekBody(CHALLENGE_PEEK_BYTES).string()
        return CloudflareChallengeDetector.isAntiBotChallengeResponse(
            code = response.code,
            server = response.header("Server"),
            cfMitigated = response.header("cf-mitigated"),
            bodyPeek = bodyPeek,
        )
    }

    override fun intercept(chain: Interceptor.Chain, request: Request, response: Response): Response {
        val host = request.url.host
        try {
            response.close()
            // Fingerprint-mismatched hosts (OkHttp challenged, WebView clean) are served via the
            // WebView bridge by the plugin runtime: skip the doomed hidden solve entirely
            // and fail fast so the caller retries through the bridge immediately.
            if (CloudflareBridgeRegistry.isBridged(host)) {
                throw CloudflareFingerprintMismatchException()
            }
            // One lock object per host is kept for the process lifetime so concurrent
            // requests to the same host coalesce onto a single WebView solve and then
            // reuse the resulting clearance. Removing it eagerly (as before) reintroduced
            // a race: a late arrival would create a *fresh* lock and solve in parallel,
            // spinning up duplicate WebViews and racing on the cookie. Hosts are few, so the
            // retained lock objects are negligible.
            val hostLock = challengeLockByHost.getOrPut(host) { Any() }
            val clearanceBeforeLock = cookieManager.get(request.url)
                .firstOrNull { it.name in CLEARANCE_COOKIE_NAMES }
            synchronized(hostLock) {
                val currentClearance = cookieManager.get(request.url)
                    .firstOrNull { it.name in CLEARANCE_COOKIE_NAMES }
                val freshClearance = currentClearance != null && currentClearance != clearanceBeforeLock

                // Coalesced follower / manual solve: a new cookie appeared while we waited for
                // the lock. Clear stale negative-cache entries and retry immediately instead of
                // rejecting it through a stale interactive-challenge record.
                if (freshClearance) {
                    CloudflareInteractiveChallengeTracker.clear(host)
                    CloudflareManualSolveRegistry.clear(host)
                    val immediateRetry = chain.proceed(request)
                    if (!shouldIntercept(immediateRetry)) {
                        CloudflareInteractiveChallengeTracker.clear(host)
                        return immediateRetry
                    }
                    immediateRetry.close()
                }

                // P3: negative cache - an interactive challenge needs a human; retrying the
                // WebView solve every cycle only serializes latency on the global gate.
                if (CloudflareInteractiveChallengeTracker.freshEntry(host, clock) != null) {
                    throw IOException(
                        context.stringResource(MR.strings.information_cloudflare_interactive_challenge),
                        CloudflareInteractiveChallengeException(),
                    )
                }
                val oldCookie = currentClearance

                // Leader whose request JUST failed with this exact clearance: skip a wasted
                // duplicate network call, drop the stale cookie and go straight to WebView solve.
                if (oldCookie != null && !freshClearance) {
                    val namesToRemove = if (oldCookie.name == "cf_clearance") {
                        COOKIE_NAMES
                    } else {
                        listOf(oldCookie.name)
                    }
                    cookieManager.remove(request.url, namesToRemove, 0)
                }

                // Serialize challenge solves globally (across hosts *and* interceptor
                // instances): each solve spins up a heavyweight WebView (~tens of MB,
                // up to 20 s). Per-host locks alone still allowed parallel WebViews for
                // different hosts during a library refresh -- observed as OutOfMemoryError
                // crashes on 512 MB-heap devices (see crash log #bug 0.60 / POCO X6 Pro).
                synchronized(globalChallengeGate) {
                    webViewChallengeResolver.resolve(request, oldCookie)
                }
                // The solve WebView wrote clearance cookies directly into WebView's CookieManager;
                // drop our host cache so the immediate retry sees them without a 3s stale window.
                cookieManager.invalidate(host)

                val firstAttempt = chain.proceed(request)
                if (!shouldIntercept(firstAttempt)) {
                    CloudflareInteractiveChallengeTracker.clear(host)
                    return firstAttempt
                }
                // The cookie set on CookieManager may not have propagated to OkHttp's
                // CookieJar yet for the in-flight connection; close and retry once.
                firstAttempt.close()
                CloudflareInteractiveChallengeTracker.clear(host)
                return chain.proceed(request)
            }
        }
        // Because OkHttp's enqueue only handles IOExceptions, wrap the exception so that
        // we don't crash the entire app
        catch (e: CloudflareInteractiveChallengeException) {
            CloudflareInteractiveChallengeTracker.record(request.url.toString(), clock())
            CloudflareManualSolveRegistry.request(host)
            throw IOException(
                context.stringResource(MR.strings.information_cloudflare_interactive_challenge),
                e,
            )
        } catch (e: CloudflareFingerprintMismatchException) {
            // Hidden WebView loaded clean (no widget, no markers) yet OkHttp stays challenged:
            // a visible manual solve would show the same captcha-free logged-in page, so never
            // register a manual-solve prompt - mark the host for silent WebView-bridge routing.
            CloudflareBridgeRegistry.mark(host)
            buildCapturedHtmlResponse(request, e.capturedHtml, e.finalUrl)?.let { return it }
            executeWebViewFallbackIfPossible(request)?.let { return it }
            throw IOException(context.stringResource(MR.strings.information_cloudflare_bypass_failure), e)
        } catch (e: CloudflareBypassException) {
            CloudflareManualSolveRegistry.request(host)
            throw IOException(context.stringResource(MR.strings.information_cloudflare_bypass_failure), e)
        } catch (e: Exception) {
            throw IOException(e)
        }
    }

    private fun executeWebViewFallbackIfPossible(request: Request): Response? {
        val fallback = webViewHttpFallback ?: return null
        if (!isWebViewFallbackEligible(request)) return null
        return runCatching { fallback.execute(request) }.getOrNull()
    }
}

// P2: CF serves managed/interactive challenges with 401/429 as well as the classic 403/503
// (429 rate-limit-plus-challenge combos, 401 behind managed rules). Non-challenge 401/429
// bodies carry no challenge markers, so the marker gate below still rejects them.
internal val ERROR_CODES = listOf(401, 403, 429, 503)
private val COOKIE_NAMES = listOf("cf_clearance")
private val CLEARANCE_COOKIE_NAMES = setOf("cf_clearance", "__ddg1_", "__ddg2_")

// Global (process-wide) gate for Cloudflare challenge solves: one WebView solve at a time,
// regardless of host or which interceptor instance received the request.
private val globalChallengeGate = Any()

// Just enough to capture the challenge headers/markers; the page body is larger
// but the challenge identifiers always appear near the top.
private const val CHALLENGE_PEEK_BYTES = 8L * 1024L
