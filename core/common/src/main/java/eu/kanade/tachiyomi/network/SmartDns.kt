package eu.kanade.tachiyomi.network

import okhttp3.Dns
import java.io.IOException
import java.net.Inet4Address
import java.net.InetAddress
import java.net.UnknownHostException
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executor
import java.util.concurrent.Executors
import java.util.concurrent.RejectedExecutionException
import kotlin.jvm.JvmOverloads

/**
 * Caching DNS resolver with stale-while-revalidate and automatic fallback.
 *
 * - Fresh entries (age < [ttlMs]) return immediately without touching the network.
 * - Stale entries (ttlMs <= age < staleMaxMs) return cached addresses immediately and trigger
 *   a single coalesced background refresh on a daemon executor.
 * - On a miss, [primary] is queried; any IOException (including UnknownHostException) falls back
 *   to [fallback] (usually Dns.SYSTEM), so blocked/throttled DoH providers do not break browsing.
 * - A single transient UnknownHostException gets one delayed retry after [retryDelayMs].
 */
class SmartDns @JvmOverloads constructor(
    private val primary: Dns,
    private val fallback: Dns? = Dns.SYSTEM,
    private val ttlMs: Long = DEFAULT_TTL_MS,
    private val staleMaxMs: Long = DEFAULT_STALE_MAX_MS,
    private val nowMs: () -> Long = System::currentTimeMillis,
    private val refreshExecutor: Executor = DNS_REFRESH_EXECUTOR,
    private val retryDelayMs: Long = DEFAULT_RETRY_DELAY_MS,
    private val sleep: (Long) -> Unit = { Thread.sleep(it) },
) : Dns {

    private data class CacheEntry(
        val addresses: List<InetAddress>,
        val storedAtMs: Long,
    )

    private val cache = ConcurrentHashMap<String, CacheEntry>()
    private val inFlightRefreshes = ConcurrentHashMap.newKeySet<String>()

    override fun lookup(hostname: String): List<InetAddress> {
        val key = hostname.lowercase(Locale.ROOT)
        val entry = cache[key]
        if (entry != null) {
            val age = nowMs() - entry.storedAtMs
            if (age < ttlMs && entry.addresses.isNotEmpty()) {
                return entry.addresses
            }
            if (age < staleMaxMs && entry.addresses.isNotEmpty()) {
                triggerRefresh(key, hostname)
                return entry.addresses
            }
        }
        return lookupAndCache(key, hostname)
    }

    /**
     * Speculatively warms the cache for [hostname] on the background executor. Does nothing when
     * a fresh entry already exists.
     */
    fun preResolveAsync(hostname: String) {
        val trimmed = hostname.trim()
        if (trimmed.isEmpty()) return
        val key = trimmed.lowercase(Locale.ROOT)
        val entry = cache[key]
        if (entry != null && nowMs() - entry.storedAtMs < ttlMs) return
        triggerRefresh(key, trimmed)
    }

    fun clearCache() {
        cache.clear()
    }

    internal fun cacheSize(): Int = cache.size

    private fun triggerRefresh(key: String, hostname: String) {
        if (!inFlightRefreshes.add(key)) return
        val task = Runnable {
            try {
                lookupAndCache(key, hostname)
            } catch (_: IOException) {
                // Keep the stale entry; the next request can retry the refresh.
            } finally {
                inFlightRefreshes.remove(key)
            }
        }
        try {
            refreshExecutor.execute(task)
        } catch (_: RejectedExecutionException) {
            inFlightRefreshes.remove(key)
        }
    }

    private fun lookupAndCache(key: String, hostname: String): List<InetAddress> {
        val addresses = orderAddresses(lookupWithFallback(hostname))
        if (addresses.isNotEmpty()) {
            putEntry(key, CacheEntry(addresses, nowMs()))
        }
        return addresses
    }

    private fun lookupWithFallback(hostname: String): List<InetAddress> {
        val fallbackResolver = fallback?.takeIf { it !== primary }
        if (fallbackResolver == null) {
            return lookupSystemOnly(hostname)
        }
        val primaryResult = try {
            primary.lookup(hostname)
        } catch (primaryError: IOException) {
            return lookupFallbackAfterFailure(fallbackResolver, hostname, primaryError)
        }
        if (primaryResult.isNotEmpty()) return primaryResult
        return lookupFallbackAfterFailure(fallbackResolver, hostname, primaryFailure = null)
    }

    private fun lookupSystemOnly(hostname: String): List<InetAddress> {
        return try {
            primary.lookup(hostname)
        } catch (primaryError: UnknownHostException) {
            if (retryDelayMs < 0) throw primaryError
            sleepBeforeRetry(primaryError)
            try {
                primary.lookup(hostname)
            } catch (retryError: UnknownHostException) {
                retryError.addSuppressed(primaryError)
                throw retryError
            }
        }
    }

    private fun lookupFallbackAfterFailure(
        fallbackResolver: Dns,
        hostname: String,
        primaryFailure: IOException?,
    ): List<InetAddress> {
        return try {
            fallbackResolver.lookup(hostname)
        } catch (fallbackError: IOException) {
            primaryFailure?.let(fallbackError::addSuppressed)
            if (fallbackError is UnknownHostException &&
                primaryFailure is UnknownHostException &&
                retryDelayMs >= 0
            ) {
                sleepBeforeRetry(fallbackError)
                try {
                    return fallbackResolver.lookup(hostname)
                } catch (retryError: IOException) {
                    retryError.addSuppressed(primaryFailure)
                    throw retryError
                }
            }
            throw fallbackError
        }
    }

    private fun sleepBeforeRetry(originalError: UnknownHostException) {
        if (retryDelayMs <= 0) return
        try {
            sleep(retryDelayMs)
        } catch (e: InterruptedException) {
            Thread.currentThread().interrupt()
            originalError.addSuppressed(e)
            throw originalError
        }
    }

    private fun putEntry(key: String, entry: CacheEntry) {
        cache[key] = entry
        while (cache.size > MAX_CACHE_ENTRIES) {
            val oldest = cache.entries.minByOrNull { it.value.storedAtMs } ?: break
            if (oldest.key == key) {
                val nextOldest = cache.entries
                    .filter { it.key != key }
                    .minByOrNull { it.value.storedAtMs }
                    ?: break
                if (!cache.remove(nextOldest.key, nextOldest.value)) break
            } else if (!cache.remove(oldest.key, oldest.value)) {
                break
            }
        }
    }

    private fun orderAddresses(addresses: List<InetAddress>): List<InetAddress> {
        if (addresses.size <= 1) return addresses
        val ipv4 = addresses.filter { it is Inet4Address }
        val ipv6 = addresses.filter { it !is Inet4Address }
        return if (ipv4.isEmpty() || ipv6.isEmpty()) addresses else ipv4 + ipv6
    }

    companion object {
        const val DEFAULT_TTL_MS: Long = 5 * 60_000L
        const val DEFAULT_STALE_MAX_MS: Long = 30 * 60_000L
        const val DEFAULT_RETRY_DELAY_MS: Long = 150L
        internal const val MAX_CACHE_ENTRIES: Int = 512

        private val DNS_REFRESH_EXECUTOR: Executor by lazy {
            Executors.newSingleThreadExecutor { runnable ->
                Thread(runnable, "smart-dns-refresh").apply { isDaemon = true }
            }
        }
    }
}
