package eu.kanade.tachiyomi.data.download

import eu.kanade.tachiyomi.network.HttpException
import kotlinx.coroutines.CancellationException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class DownloadRetryPolicyTest {

    @Test
    fun defaultBackoffMatchesHistorical2s4s8s() {
        val policy = DownloadRetryPolicy(
            maxRetries = DownloadRetryPolicy.DEFAULT_RETRIES,
            baseDelaySeconds = DownloadRetryPolicy.DEFAULT_DELAY_SECONDS,
        )

        assertEquals(2_000L, policy.backoffDelayMs(0))
        assertEquals(4_000L, policy.backoffDelayMs(1))
        assertEquals(8_000L, policy.backoffDelayMs(2))
    }

    @Test
    fun backoffIsCappedAtMaxBackoffMs() {
        val policy = DownloadRetryPolicy(maxRetries = 10, baseDelaySeconds = 30)

        assertEquals(30_000L, policy.backoffDelayMs(0))
        assertEquals(60_000L, policy.backoffDelayMs(1))
        assertEquals(60_000L, policy.backoffDelayMs(5))
        assertEquals(60_000L, policy.backoffDelayMs(20))
    }

    @Test
    fun zeroRetriesNeverRetries() {
        val policy = DownloadRetryPolicy(maxRetries = 0, baseDelaySeconds = 2)

        assertFalse(policy.shouldRetry(0, IOException("transient")))
    }

    @Test
    fun retriesUpToConfiguredLimitForTransientErrors() {
        val policy = DownloadRetryPolicy(maxRetries = 3, baseDelaySeconds = 5)
        val transient = IOException("connection reset")

        assertTrue(policy.shouldRetry(0, transient))
        assertTrue(policy.shouldRetry(1, transient))
        assertTrue(policy.shouldRetry(2, transient))
        assertFalse(policy.shouldRetry(3, transient))
        assertFalse(policy.shouldRetry(-1, transient))
    }

    @Test
    fun neverRetriesCancellationException() {
        val policy = DownloadRetryPolicy(maxRetries = 5, baseDelaySeconds = 2)

        assertFalse(policy.shouldRetry(0, CancellationException("cancelled")))
    }

    @Test
    fun neverRetriesPermanentHttp4xxButRetries408And429And5xx() {
        val policy = DownloadRetryPolicy(maxRetries = 3, baseDelaySeconds = 2)

        assertFalse(policy.shouldRetry(0, HttpException(403)))
        assertFalse(policy.shouldRetry(0, HttpException(404)))
        assertFalse(policy.shouldRetry(0, RuntimeException(HttpException(401))))

        assertTrue(policy.shouldRetry(0, HttpException(408)))
        assertTrue(policy.shouldRetry(0, HttpException(429)))
        assertTrue(policy.shouldRetry(0, HttpException(502)))
        assertTrue(policy.shouldRetry(0, HttpException(503)))
    }
}
