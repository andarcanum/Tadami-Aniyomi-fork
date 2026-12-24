package eu.kanade.tachiyomi.extension.util

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import java.util.concurrent.ConcurrentHashMap

/**
 * Short-lived cache for full-device `getInstalledPackages(flags)` PackageManager IPC dumps.
 * Manga, anime and Kotlin-novel loaders all perform the same scan at startup; reusing one
 * result avoids triple binder round-trips. Package install/remove broadcasts invalidate it.
 */
internal object InstalledPackagesCache {

    internal const val CACHE_TTL_MS = 5_000L

    private data class Entry(
        val packages: List<PackageInfo>,
        val expiresAtMs: Long,
    )

    private val cache = ConcurrentHashMap<Int, Entry>()

    @Volatile
    internal var clockMs: () -> Long = System::currentTimeMillis

    @Suppress("DEPRECATION")
    fun getInstalledPackages(context: Context, flags: Int): List<PackageInfo> {
        val now = clockMs()
        cache[flags]?.takeIf { now < it.expiresAtMs }?.let { return it.packages }

        val packageManager = context.packageManager
        val packages = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.getInstalledPackages(
                PackageManager.PackageInfoFlags.of(flags.toLong()),
            )
        } else {
            packageManager.getInstalledPackages(flags)
        }
        cache[flags] = Entry(packages, now + CACHE_TTL_MS)
        return packages
    }

    fun invalidate() {
        cache.clear()
    }

    internal fun resetForTests() {
        cache.clear()
        clockMs = System::currentTimeMillis
    }
}
