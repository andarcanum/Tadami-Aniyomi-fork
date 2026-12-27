package eu.kanade.tachiyomi.data.download

import eu.kanade.tachiyomi.network.HttpException
import kotlinx.coroutines.CancellationException
import tachiyomi.domain.download.service.DownloadPreferences

/**
 * Shared retry configuration for Manga, Anime, and Novel downloaders.
 *
 * Uses exponential backoff starting at [baseDelaySeconds] (e.g. 2s -> 4s -> 8s) capped at
 * [MAX_BACKOFF_MS], and refuses to retry cancellation or permanent HTTP 4xx client errors.
 */
data class DownloadRetryPolicy(
    val maxRetries: Int,
    val baseDelaySeconds: Int,
) {
    /**
     * Returns `true` if a failure on zero-based [attempt] (0 = first failure) should be retried.
     */
    fun shouldRetry(attempt: Long, cause: Throwable?): Boolean {
        if (cause is CancellationException) return false
        if (attempt < 0L || attempt >= maxRetries.toLong()) return false
        if (isNonRetryableDownloadError(cause)) return false
        return true
    }

    /**
     * Computes the exponential backoff delay in milliseconds for zero-based [attempt].
     */
    fun backoffDelayMs(attempt: Long): Long {
        val safeBaseSeconds = baseDelaySeconds.coerceIn(MIN_DELAY_SECONDS, MAX_DELAY_SECONDS).toLong()
        val shift = attempt.coerceIn(0L, MAX_BACKOFF_SHIFT).toInt()
        val rawMs = (safeBaseSeconds * 1_000L) shl shift
        return rawMs.coerceAtMost(MAX_BACKOFF_MS)
    }

    companion object {
        const val MIN_RETRIES = 0
        const val MAX_RETRIES = 10
        const val DEFAULT_RETRIES = 3

        const val MIN_DELAY_SECONDS = 2
        const val MAX_DELAY_SECONDS = 30
        const val DEFAULT_DELAY_SECONDS = 2

        const val MAX_BACKOFF_MS = 60_000L
        private const val MAX_BACKOFF_SHIFT = 10L

        val RETRY_COUNT_OPTIONS = listOf(0, 1, 3, 5, 10)
        val RETRY_DELAY_SECONDS_OPTIONS = listOf(2, 5, 10, 15, 30)

        fun from(preferences: DownloadPreferences): DownloadRetryPolicy {
            return DownloadRetryPolicy(
                maxRetries = preferences.downloadRetryCount().get().coerceIn(MIN_RETRIES, MAX_RETRIES),
                baseDelaySeconds = preferences.downloadRetryDelaySeconds().get()
                    .coerceIn(MIN_DELAY_SECONDS, MAX_DELAY_SECONDS),
            )
        }
    }
}

internal fun isNonRetryableDownloadError(throwable: Throwable?): Boolean {
    var cause = throwable
    while (cause != null) {
        if (cause is HttpException && cause.code in 400..499 && cause.code != 408 && cause.code != 429) {
            return true
        }
        cause = cause.cause
    }
    return false
}
