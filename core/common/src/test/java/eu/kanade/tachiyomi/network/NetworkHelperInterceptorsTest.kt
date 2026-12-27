package eu.kanade.tachiyomi.network

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import tachiyomi.core.common.preference.InMemoryPreferenceStore

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30])
class NetworkHelperInterceptorsTest {

    @Test
    fun `keeps keiyoushi interceptor invariants without compression interceptor`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val helper = NetworkHelper(context, NetworkPreferences(InMemoryPreferenceStore()))

        val interceptorNames = helper.client.interceptors.map { it.javaClass.simpleName }
        assertTrue("UncaughtExceptionInterceptor" in interceptorNames)
        assertTrue("TransientRetryInterceptor" in interceptorNames)
        assertTrue("UserAgentInterceptor" in interceptorNames)
        assertTrue("CoverRecoveryInterceptor" in interceptorNames)
        assertTrue("CloudflareInterceptor" in interceptorNames)
        assertFalse("CompressionInterceptor" in interceptorNames)
        assertFalse("BrotliInterceptor" in interceptorNames)
        assertFalse("IgnoreGzipInterceptor" in interceptorNames)

        val expectedOrder = listOf(
            "UncaughtExceptionInterceptor",
            "TransientRetryInterceptor",
            "UserAgentInterceptor",
            "CoverRecoveryInterceptor",
            "CloudflareInterceptor",
        )
        val indices = expectedOrder.map { interceptorNames.indexOf(it) }
        assertTrue(indices.zipWithNext().all { (left, right) -> left >= 0 && right > left })

        val networkInterceptorNames = helper.client.networkInterceptors.map { it.javaClass.simpleName }
        assertFalse("CompressionInterceptor" in networkInterceptorNames)
        assertFalse("BrotliInterceptor" in networkInterceptorNames)
        assertFalse("IgnoreGzipInterceptor" in networkInterceptorNames)
    }
}
