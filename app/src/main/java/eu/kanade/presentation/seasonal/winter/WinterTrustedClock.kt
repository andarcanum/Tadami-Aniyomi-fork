package eu.kanade.presentation.seasonal.winter

import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import eu.kanade.domain.ui.UiPreferences
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

/**
 * Earliest build floor date for Edition I so rolling the clock offline cannot jump forward
 * from a pre-launch build, while still never regressing below the build day.
 */
val WINTER_BUILD_EPOCH_DAY: Long = LocalDate.of(2026, 12, 20).toEpochDay()

private const val CLOCK_DRIFT_TOLERANCE_MS = 6L * 3_600_000L
private const val SYNC_MIN_INTERVAL_MS = 6L * 3_600_000L
private const val SYNC_TIMEOUT_MS = 2_500

private val TRUSTED_TIME_ENDPOINTS = listOf(
    "https://clients3.google.com/generate_204",
    "https://www.cloudflare.com/cdn-cgi/trace",
    "https://api.github.com/",
)

/**
 * Pure anti-clock-cheat resolver for seasonal event gating.
 *
 * Uses three layers without breaking offline reading:
 * 1. If a network-synced anchor exists for the current boot, uses monotonic
 *    `elapsedRealtime()` delta and rejects device clock jumps > 6 hours in either direction.
 * 2. If `AUTO_TIME` is disabled and there is no valid anchor for the current boot,
 *    caps the date at `max(lastTrustedEpochDay, WINTER_BUILD_EPOCH_DAY)` so changing
 *    the date in airplane mode cannot unlock future stages early.
 * 3. Never moves backward past `lastTrustedEpochDay` when auto-time is enabled.
 */
fun resolveTrustedWinterDate(
    deviceDate: LocalDate,
    deviceUtcMs: Long,
    elapsedRealtimeMs: Long,
    bootCount: Int,
    autoTimeEnabled: Boolean,
    anchorUtcMs: Long,
    anchorElapsedMs: Long,
    anchorBootCount: Int,
    lastTrustedEpochDay: Long,
    zone: ZoneId = ZoneId.systemDefault(),
): LocalDate {
    if (
        anchorUtcMs > 0L &&
        anchorBootCount >= 0 &&
        anchorBootCount == bootCount &&
        elapsedRealtimeMs >= anchorElapsedMs
    ) {
        val estimatedUtcMs = anchorUtcMs + (elapsedRealtimeMs - anchorElapsedMs)
        val estimatedDate = Instant.ofEpochMilli(estimatedUtcMs).atZone(zone).toLocalDate()
        val driftMs = deviceUtcMs - estimatedUtcMs
        if (driftMs > CLOCK_DRIFT_TOLERANCE_MS || driftMs < -CLOCK_DRIFT_TOLERANCE_MS) {
            return estimatedDate
        }
        return deviceDate
    }

    if (!autoTimeEnabled) {
        val floorEpochDay = maxOf(lastTrustedEpochDay, WINTER_BUILD_EPOCH_DAY)
        val ceilingEpochDay = floorEpochDay
        val deviceEpochDay = deviceDate.toEpochDay()
        return when {
            deviceEpochDay > ceilingEpochDay -> LocalDate.ofEpochDay(ceilingEpochDay)
            deviceEpochDay < floorEpochDay -> LocalDate.ofEpochDay(floorEpochDay)
            else -> deviceDate
        }
    }

    val floorEpochDay = if (lastTrustedEpochDay > 0L) lastTrustedEpochDay else 0L
    if (floorEpochDay > 0L && deviceDate.toEpochDay() < floorEpochDay) {
        return LocalDate.ofEpochDay(floorEpochDay)
    }

    return deviceDate
}

/**
 * Returns `true` if `resolveTrustedWinterDate` had to override the device date.
 */
fun isWinterClockTampered(
    deviceDate: LocalDate,
    trustedDate: LocalDate,
): Boolean = deviceDate != trustedDate

fun isDeviceAutoTimeEnabled(context: Context): Boolean = try {
    Settings.Global.getInt(context.contentResolver, Settings.Global.AUTO_TIME, 1) == 1
} catch (_: Throwable) {
    true
}

fun readDeviceBootCount(context: Context): Int = try {
    Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, 0)
} catch (_: Throwable) {
    0
}

/**
 * Refreshes the monotonic trusted-clock anchor from a lightweight HTTP `HEAD` `Date` header
 * at most once every 6 hours per boot. Silently no-ops when offline.
 */
suspend fun syncWinterTrustedClockIfNeeded(
    context: Context,
    uiPreferences: UiPreferences,
) {
    val bootCount = readDeviceBootCount(context)
    val nowElapsed = SystemClock.elapsedRealtime()
    val savedBoot = uiPreferences.winterTrustedBootCount().get()
    val savedElapsed = uiPreferences.winterTrustedElapsedMs().get()
    val savedUtc = uiPreferences.winterTrustedUtcMs().get()

    if (
        savedUtc > 0L &&
        savedBoot == bootCount &&
        nowElapsed >= savedElapsed &&
        (nowElapsed - savedElapsed) < SYNC_MIN_INTERVAL_MS
    ) {
        return
    }

    val networkUtcMs = withContext(Dispatchers.IO) {
        fetchNetworkUtcMillis()
    } ?: return

    val updatedElapsed = SystemClock.elapsedRealtime()
    val networkDate = Instant.ofEpochMilli(networkUtcMs)
        .atZone(ZoneId.systemDefault())
        .toLocalDate()

    runCatching {
        uiPreferences.winterTrustedUtcMs().set(networkUtcMs)
        uiPreferences.winterTrustedElapsedMs().set(updatedElapsed)
        uiPreferences.winterTrustedBootCount().set(bootCount)
        val previousEpochDay = uiPreferences.winterLastTrustedDateEpochDay().get()
        if (networkDate.toEpochDay() > previousEpochDay) {
            uiPreferences.winterLastTrustedDateEpochDay().set(networkDate.toEpochDay())
        }
    }
}

private fun fetchNetworkUtcMillis(): Long? {
    for (endpoint in TRUSTED_TIME_ENDPOINTS) {
        var connection: HttpURLConnection? = null
        try {
            connection = (URL(endpoint).openConnection() as? HttpURLConnection) ?: continue
            connection.requestMethod = "HEAD"
            connection.connectTimeout = SYNC_TIMEOUT_MS
            connection.readTimeout = SYNC_TIMEOUT_MS
            connection.useCaches = false
            connection.instanceFollowRedirects = false
            connection.connect()
            val dateHeader = connection.getHeaderField("Date")
            if (!dateHeader.isNullOrBlank()) {
                return ZonedDateTime.parse(dateHeader, DateTimeFormatter.RFC_1123_DATE_TIME)
                    .toInstant()
                    .toEpochMilli()
            }
            val headerDate = connection.date
            if (headerDate > 0L) return headerDate
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Throwable) {
            // Try the next endpoint or remain offline without blocking the UI.
        } finally {
            runCatching { connection?.disconnect() }
        }
    }
    return null
}
