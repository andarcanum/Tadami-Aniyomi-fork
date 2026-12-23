package eu.kanade.presentation.util

import eu.kanade.tachiyomi.network.HttpException
import eu.kanade.tachiyomi.network.interceptor.CloudflareBypassException
import eu.kanade.tachiyomi.network.interceptor.CloudflareFingerprintMismatchException
import eu.kanade.tachiyomi.network.interceptor.CloudflareInteractiveChallengeException
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import org.junit.jupiter.api.Test
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

class ExceptionFormatterUnwrapTest {

    @Test
    fun `unwraps plain IOException wrappers from Call_await and UncaughtExceptionInterceptor`() {
        IOException("timeout", SocketTimeoutException("read timed out"))
            .unwrapNetworkWrapper()
            .shouldBeInstanceOf<SocketTimeoutException>()

        IOException("dns", UnknownHostException("mangafire.to"))
            .unwrapNetworkWrapper()
            .shouldBeInstanceOf<UnknownHostException>()

        IOException("npe", NullPointerException("getClass on null"))
            .unwrapNetworkWrapper()
            .shouldBeInstanceOf<NullPointerException>()

        IOException("http", HttpException(403))
            .unwrapNetworkWrapper()
            .shouldBeInstanceOf<HttpException>()
            .code shouldBe 403

        IOException("outer", IOException("cf", CloudflareInteractiveChallengeException()))
            .unwrapNetworkWrapper()
            .shouldBeInstanceOf<CloudflareInteractiveChallengeException>()

        IOException("cf", CloudflareFingerprintMismatchException())
            .unwrapNetworkWrapper()
            .shouldBeInstanceOf<CloudflareBypassException>()
    }

    @Test
    fun `keeps bare IOException and specialized IOException subclasses intact`() {
        val bare = IOException("connection reset")
        bare.unwrapNetworkWrapper() shouldBe bare

        val timeout = SocketTimeoutException("timed out")
        timeout.unwrapNetworkWrapper() shouldBe timeout
    }

    @Test
    fun `guards against deep wrapper chains`() {
        var current: Throwable = NullPointerException("root")
        repeat(10) { current = IOException("wrap-$it", current) }

        current.unwrapNetworkWrapper().shouldBeInstanceOf<IOException>()
    }
}
