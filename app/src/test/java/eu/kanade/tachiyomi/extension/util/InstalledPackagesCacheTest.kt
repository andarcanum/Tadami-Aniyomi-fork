package eu.kanade.tachiyomi.extension.util

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import io.mockk.unmockkAll
import io.mockk.verify
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

class InstalledPackagesCacheTest {

    private val packageInfo = mockk<PackageInfo>()

    @BeforeEach
    fun setUp() {
        InstalledPackagesCache.resetForTests()
    }

    @AfterEach
    fun tearDown() {
        InstalledPackagesCache.resetForTests()
        unmockkAll()
    }

    @Test
    fun `caches package scan within ttl and rescans after expiry`() {
        val packageManager = mockk<PackageManager>()
        val context = mockk<Context>()
        every { context.packageManager } returns packageManager
        every { packageManager.getInstalledPackages(123) } returns listOf(packageInfo)
        var now = 0L
        InstalledPackagesCache.clockMs = { now }

        val first = InstalledPackagesCache.getInstalledPackages(context, 123)
        val second = InstalledPackagesCache.getInstalledPackages(context, 123)

        first shouldBe second
        verify(exactly = 1) { packageManager.getInstalledPackages(123) }

        now = InstalledPackagesCache.CACHE_TTL_MS
        InstalledPackagesCache.getInstalledPackages(context, 123)
        verify(exactly = 2) { packageManager.getInstalledPackages(123) }
    }

    @Test
    fun `cache entries are keyed by package flags`() {
        val packageManager = mockk<PackageManager>()
        val context = mockk<Context>()
        every { context.packageManager } returns packageManager
        every { packageManager.getInstalledPackages(123) } returns listOf(packageInfo)
        every { packageManager.getInstalledPackages(456) } returns emptyList()

        InstalledPackagesCache.getInstalledPackages(context, 123) shouldBe listOf(packageInfo)
        InstalledPackagesCache.getInstalledPackages(context, 456) shouldBe emptyList()
        InstalledPackagesCache.getInstalledPackages(context, 123) shouldBe listOf(packageInfo)

        verify(exactly = 1) { packageManager.getInstalledPackages(123) }
        verify(exactly = 1) { packageManager.getInstalledPackages(456) }
    }

    @Test
    fun `invalidate forces a fresh package scan before ttl expiry`() {
        val packageManager = mockk<PackageManager>()
        val context = mockk<Context>()
        every { context.packageManager } returns packageManager
        every { packageManager.getInstalledPackages(123) } returns listOf(packageInfo)
        InstalledPackagesCache.clockMs = { 0L }

        InstalledPackagesCache.getInstalledPackages(context, 123)
        InstalledPackagesCache.invalidate()
        InstalledPackagesCache.getInstalledPackages(context, 123)

        verify(exactly = 2) { packageManager.getInstalledPackages(123) }
    }
}
