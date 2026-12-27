package eu.kanade.tachiyomi.network.interceptor

import okhttp3.Call
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okhttp3.internal.http2.ErrorCode
import okhttp3.internal.http2.StreamResetException
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import java.io.EOFException
import java.io.IOException
import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.atomic.AtomicInteger
import javax.net.ssl.SSLHandshakeException

class TransientRetryInterceptorTest {

    private fun getRequest(): Request = Request.Builder().url("https://example.org/page").build()

    private fun buildClient(attemptHandler: (Int, Call) -> Unit): Pair<OkHttpClient, AtomicInteger> {
        val attempts = AtomicInteger(0)
        val client = OkHttpClient.Builder()
            .retryOnConnectionFailure(false)
            .addInterceptor(TransientRetryInterceptor(baseDelayMs = 0L, jitterMs = 0L))
            .addInterceptor { chain ->
                val attempt = attempts.incrementAndGet()
                attemptHandler(attempt, chain.call())
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body("ok".toResponseBody("text/plain".toMediaType()))
                    .build()
            }
            .build()
        return client to attempts
    }

    @Test
    fun `retries once on transient transport failures`() {
        val transientFailures = listOf<() -> IOException>(
            { SocketException("Connection reset") },
            { SocketException("Broken pipe") },
            { EOFException("unexpected end of stream") },
            { SSLHandshakeException("handshake reset") },
            { StreamResetException(ErrorCode.CANCEL) },
            { StreamResetException(ErrorCode.REFUSED_STREAM) },
        )
        for (failure in transientFailures) {
            val (client, attempts) = buildClient { attempt, _ ->
                if (attempt == 1) throw failure()
            }
            client.newCall(getRequest()).execute().use { response ->
                assertEquals(200, response.code)
            }
            assertEquals(2, attempts.get(), "expected exactly one retry for $failure")
        }
    }

    @Test
    fun `retries HEAD requests too`() {
        val request = Request.Builder().url("https://example.org/page").head().build()
        val (client, attempts) = buildClient { attempt, _ ->
            if (attempt == 1) throw SocketException("Connection reset")
        }
        client.newCall(request).execute().use { response ->
            assertEquals(200, response.code)
        }
        assertEquals(2, attempts.get())
    }

    @Test
    fun `never retries POST PUT or DELETE requests`() {
        for (method in listOf("POST", "PUT", "DELETE")) {
            val request = Request.Builder()
                .url("https://example.org/page")
                .method(method, "body".toRequestBody("text/plain".toMediaType()))
                .build()
            val (client, attempts) = buildClient { attempt, _ ->
                if (attempt == 1) throw SocketException("Connection reset")
            }
            assertThrows(IOException::class.java) {
                client.newCall(request).execute().use { }
            }
            assertEquals(1, attempts.get(), "$method must not be retried")
        }
    }

    @Test
    fun `never retries unknown host timeout protocol-error stream reset or cloudflare failures`() {
        val nonRetryable = listOf<() -> Throwable>(
            { UnknownHostException("blocked.invalid") },
            { SocketTimeoutException("read timed out") },
            { StreamResetException(ErrorCode.PROTOCOL_ERROR) },
            { IOException("cf", CloudflareFingerprintMismatchException()) },
        )
        for (failure in nonRetryable) {
            val (client, attempts) = buildClient { attempt, _ ->
                if (attempt == 1) throw failure()
            }
            assertThrows(IOException::class.java) {
                client.newCall(getRequest()).execute().use { }
            }
            assertEquals(1, attempts.get(), "must not retry $failure")
        }
    }

    @Test
    fun `only retries a single time before surfacing the failure`() {
        val (client, attempts) = buildClient { _, _ ->
            throw SocketException("Connection reset")
        }
        assertThrows(IOException::class.java) {
            client.newCall(getRequest()).execute().use { }
        }
        assertEquals(2, attempts.get())
    }

    @Test
    fun `never retries already canceled calls`() {
        val (client, attempts) = buildClient { attempt, call ->
            if (attempt == 1) {
                call.cancel()
                throw SocketException("Connection reset")
            }
        }
        assertThrows(IOException::class.java) {
            client.newCall(getRequest()).execute().use { }
        }
        assertEquals(1, attempts.get())
    }

    @Test
    fun `cover requests with attempt greater than zero are not retried`() {
        val retryableCover = CoverRequestPolicy.markCoverRequest(
            Request.Builder().url("https://example.org/cover.jpg"),
            attempt = 0,
        ).build()
        val (retryClient, retryAttempts) = buildClient { attempt, _ ->
            if (attempt == 1) throw SocketException("Broken pipe")
        }
        retryClient.newCall(retryableCover).execute().use { response ->
            assertEquals(200, response.code)
        }
        assertEquals(2, retryAttempts.get())

        val retriedCover = CoverRequestPolicy.markCoverRequest(
            Request.Builder().url("https://example.org/cover.jpg"),
            attempt = 1,
        ).build()
        val (client, attempts) = buildClient { attempt, _ ->
            if (attempt == 1) throw SocketException("Broken pipe")
        }
        assertThrows(IOException::class.java) {
            client.newCall(retriedCover).execute().use { }
        }
        assertEquals(1, attempts.get())
    }

    @Test
    fun `uses configured backoff delay before the retry`() {
        val delays = mutableListOf<Long>()
        val attempts = AtomicInteger(0)
        val client = OkHttpClient.Builder()
            .retryOnConnectionFailure(false)
            .addInterceptor(
                TransientRetryInterceptor(
                    baseDelayMs = 150L,
                    jitterMs = 0L,
                    sleep = { delays += it },
                ),
            )
            .addInterceptor { chain ->
                if (attempts.incrementAndGet() == 1) throw SocketException("Broken pipe")
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body("ok".toResponseBody("text/plain".toMediaType()))
                    .build()
            }
            .build()

        client.newCall(getRequest()).execute().use { response ->
            assertEquals(200, response.code)
        }
        assertEquals(listOf(150L), delays)
        assertEquals(2, attempts.get())
    }
}
