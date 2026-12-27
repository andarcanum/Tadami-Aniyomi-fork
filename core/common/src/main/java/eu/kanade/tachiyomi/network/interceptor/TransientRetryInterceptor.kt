package eu.kanade.tachiyomi.network.interceptor

import okhttp3.Interceptor
import okhttp3.Request
import okhttp3.Response
import okhttp3.internal.http2.ErrorCode
import okhttp3.internal.http2.StreamResetException
import java.io.EOFException
import java.io.IOException
import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.Locale
import java.util.concurrent.ThreadLocalRandom
import javax.net.ssl.SSLHandshakeException

/**
 * Retries idempotent requests once on transient mobile-network transport glitches (stale pooled
 * HTTP/2 connections, half-closed NAT sockets, reset handshakes). Never retries unknown-host
 * failures, timeouts, cover recovery attempts or anti-bot failures.
 */
class TransientRetryInterceptor(
    private val baseDelayMs: Long = 150L,
    private val jitterMs: Long = 50L,
    private val sleep: (Long) -> Unit = { ms ->
        try {
            Thread.sleep(ms)
        } catch (e: InterruptedException) {
            Thread.currentThread().interrupt()
            throw IOException("Retry backoff interrupted", e)
        }
    },
) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        if (!isEligible(request)) {
            return chain.proceed(request)
        }
        return try {
            chain.proceed(request)
        } catch (e: IOException) {
            if (!isTransient(e) || chain.call().isCanceled()) throw e
            val delayMs = baseDelayMs + if (jitterMs > 0L) {
                ThreadLocalRandom.current().nextLong(jitterMs + 1L)
            } else {
                0L
            }
            if (delayMs > 0L) {
                sleep(delayMs)
            }
            if (chain.call().isCanceled()) throw e
            chain.proceed(request)
        }
    }

    private fun isEligible(request: Request): Boolean {
        if (!request.method.equals("GET", ignoreCase = true) &&
            !request.method.equals("HEAD", ignoreCase = true)
        ) {
            return false
        }
        if (CoverRequestPolicy.isCoverRequest(request) && CoverRequestPolicy.coverAttempt(request) > 0) {
            return false
        }
        return true
    }

    private fun isTransient(error: IOException): Boolean {
        if (error is UnknownHostException ||
            error is SocketTimeoutException ||
            hasCloudflareBypassCause(error)
        ) {
            return false
        }
        if (error is StreamResetException) {
            return error.errorCode == ErrorCode.CANCEL || error.errorCode == ErrorCode.REFUSED_STREAM
        }
        if (error is EOFException) return true
        if (error is SSLHandshakeException) return true
        if (error is SocketException) {
            val message = error.message?.lowercase(Locale.ROOT).orEmpty()
            return message.contains("connection reset") || message.contains("broken pipe")
        }
        return false
    }

    private fun hasCloudflareBypassCause(error: Throwable): Boolean {
        var current: Throwable? = error
        var depth = 0
        while (current != null && depth < 6) {
            if (current is CloudflareBypassException) return true
            current = current.cause
            depth++
        }
        return false
    }
}
