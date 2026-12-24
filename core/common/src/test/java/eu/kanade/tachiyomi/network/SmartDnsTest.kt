package eu.kanade.tachiyomi.network

import okhttp3.Dns
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.IOException
import java.net.Inet4Address
import java.net.InetAddress
import java.net.UnknownHostException
import java.util.concurrent.Executor

class SmartDnsTest {

    private fun dnsLookup(block: (String) -> List<InetAddress>): Dns = object : Dns {
        override fun lookup(hostname: String): List<InetAddress> = block(hostname)
    }

    private val ipv4A = InetAddress.getByAddress(byteArrayOf(1, 1, 1, 1))
    private val ipv4B = InetAddress.getByAddress(byteArrayOf(2, 2, 2, 2))
    private val ipv6 = InetAddress.getByAddress(
        ByteArray(15) + byteArrayOf(1),
    )

    @Test
    fun `fresh cache hit returns immediately without querying primary`() {
        var now = 0L
        var primaryCalls = 0
        val primary = dnsLookup { hostname ->
            primaryCalls++
            listOf(ipv4A)
        }
        val dns = SmartDns(
            primary = primary,
            fallback = null,
            ttlMs = 1_000L,
            staleMaxMs = 5_000L,
            nowMs = { now },
            refreshExecutor = Executor { it.run() },
        )

        val first = dns.lookup("example.org")
        now = 999L
        val second = dns.lookup("example.org")

        assertEquals(listOf(ipv4A), first)
        assertSame(first, second)
        assertEquals(1, primaryCalls)
    }

    @Test
    fun `stale hit returns cached addresses and triggers one coalesced background refresh`() {
        var now = 0L
        var primaryCalls = 0
        val tasks = mutableListOf<Runnable>()
        val primary = dnsLookup { hostname ->
            primaryCalls++
            if (primaryCalls == 1) listOf(ipv4A) else listOf(ipv4B)
        }
        val dns = SmartDns(
            primary = primary,
            fallback = null,
            ttlMs = 1_000L,
            staleMaxMs = 5_000L,
            nowMs = { now },
            refreshExecutor = Executor { tasks += it },
        )

        assertEquals(listOf(ipv4A), dns.lookup("example.org"))
        now = 1_500L
        assertEquals(listOf(ipv4A), dns.lookup("example.org"))
        now = 1_600L
        assertEquals(listOf(ipv4A), dns.lookup("example.org"))

        assertEquals(1, primaryCalls)
        assertEquals(1, tasks.size, "stale refresh must coalesce per host")

        tasks.single().run()
        assertEquals(2, primaryCalls)

        now = 1_700L
        assertEquals(listOf(ipv4B), dns.lookup("example.org"))
        assertEquals(2, primaryCalls)
    }

    @Test
    fun `entry older than stale max is refreshed synchronously`() {
        var now = 0L
        var primaryCalls = 0
        val tasks = mutableListOf<Runnable>()
        val primary = dnsLookup {
            primaryCalls++
            if (primaryCalls == 1) listOf(ipv4A) else listOf(ipv4B)
        }
        val dns = SmartDns(
            primary = primary,
            fallback = null,
            ttlMs = 1_000L,
            staleMaxMs = 5_000L,
            nowMs = { now },
            refreshExecutor = Executor { tasks += it },
        )

        assertEquals(listOf(ipv4A), dns.lookup("example.org"))
        now = 5_000L
        assertEquals(listOf(ipv4B), dns.lookup("example.org"))

        assertEquals(2, primaryCalls)
        assertTrue(tasks.isEmpty())
    }

    @Test
    fun `falls back to system resolver when primary fails`() {
        var fallbackCalls = 0
        val failingPrimary = dnsLookup { throw UnknownHostException("blocked.doh") }
        val fallback = dnsLookup {
            fallbackCalls++
            listOf(ipv4A)
        }
        val dns = SmartDns(
            primary = failingPrimary,
            fallback = fallback,
            nowMs = { 0L },
            refreshExecutor = Executor { it.run() },
        )

        assertEquals(listOf(ipv4A), dns.lookup("example.org"))
        assertEquals(listOf(ipv4A), dns.lookup("example.org"))
        assertEquals(1, fallbackCalls, "fallback result is cached")
    }

    @Test
    fun `falls back on generic IO failure from primary`() {
        val failingPrimary = dnsLookup { throw IOException("doh timeout") }
        val fallback = dnsLookup { listOf(ipv4B) }
        val dns = SmartDns(
            primary = failingPrimary,
            fallback = fallback,
            nowMs = { 0L },
            refreshExecutor = Executor { it.run() },
        )

        assertEquals(listOf(ipv4B), dns.lookup("example.org"))
    }

    @Test
    fun `preResolveAsync warms cache without duplicate lookup`() {
        var primaryCalls = 0
        val primary = dnsLookup {
            primaryCalls++
            listOf(ipv4A)
        }
        val dns = SmartDns(
            primary = primary,
            fallback = null,
            nowMs = { 0L },
            refreshExecutor = Executor { it.run() },
        )

        dns.preResolveAsync("warm.example")
        assertEquals(1, primaryCalls)

        assertEquals(listOf(ipv4A), dns.lookup("warm.example"))
        assertEquals(1, primaryCalls)

        dns.preResolveAsync("warm.example")
        assertEquals(1, primaryCalls)
    }

    @Test
    fun `clearCache forces a fresh primary lookup`() {
        var primaryCalls = 0
        val primary = dnsLookup {
            primaryCalls++
            listOf(ipv4A)
        }
        val dns = SmartDns(
            primary = primary,
            fallback = null,
            nowMs = { 0L },
            refreshExecutor = Executor { it.run() },
        )

        dns.lookup("example.org")
        dns.lookup("example.org")
        assertEquals(1, primaryCalls)

        dns.clearCache()
        dns.lookup("example.org")
        assertEquals(2, primaryCalls)
    }

    @Test
    fun `cache size stays bounded`() {
        val primary = dnsLookup { listOf(ipv4A) }
        val dns = SmartDns(
            primary = primary,
            fallback = null,
            nowMs = { 0L },
            refreshExecutor = Executor { it.run() },
        )

        repeat(600) { index ->
            dns.lookup("host$index.example")
        }

        assertTrue(dns.cacheSize() <= SmartDns.MAX_CACHE_ENTRIES)
    }

    @Test
    fun `orders IPv4 addresses before IPv6`() {
        val dns = SmartDns(
            primary = dnsLookup { listOf(ipv6, ipv4A, ipv4B) },
            fallback = null,
            nowMs = { 0L },
            refreshExecutor = Executor { it.run() },
        )

        val addresses = dns.lookup("dual.example")
        assertEquals(listOf(ipv4A, ipv4B, ipv6), addresses)
        assertTrue(addresses.first() is Inet4Address)
    }

    @Test
    fun `system only retries once after transient unknown host and caches result`() {
        var primaryCalls = 0
        val delays = mutableListOf<Long>()
        val primary = dnsLookup {
            primaryCalls++
            if (primaryCalls == 1) throw UnknownHostException("transient blip")
            listOf(ipv4A)
        }
        val dns = SmartDns(
            primary = primary,
            fallback = null,
            nowMs = { 0L },
            refreshExecutor = Executor { it.run() },
            retryDelayMs = 150L,
            sleep = { delays += it },
        )

        assertEquals(listOf(ipv4A), dns.lookup("wp.youtube-anime.com"))
        assertEquals(listOf(ipv4A), dns.lookup("wp.youtube-anime.com"))
        assertEquals(2, primaryCalls)
        assertEquals(listOf(150L), delays)
    }

    @Test
    fun `system only persistent unknown host throws after single retry`() {
        var primaryCalls = 0
        val delays = mutableListOf<Long>()
        val primary = dnsLookup {
            primaryCalls++
            throw UnknownHostException("persistent blip")
        }
        val dns = SmartDns(
            primary = primary,
            fallback = null,
            nowMs = { 0L },
            refreshExecutor = Executor { it.run() },
            retryDelayMs = 150L,
            sleep = { delays += it },
        )

        assertThrows(UnknownHostException::class.java) {
            dns.lookup("wp.youtube-anime.com")
        }
        assertEquals(2, primaryCalls)
        assertEquals(listOf(150L), delays)
    }
}
