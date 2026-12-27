package eu.kanade.tachiyomi.extension.anime.util

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class AnimeExtensionLoaderVersionTest {
    @Test
    fun `lib33 is accepted without excluding legacy 12 through 32`() {
        AnimeExtensionLoader.LIB_VERSION_MIN shouldBe 12.0
        AnimeExtensionLoader.LIB_VERSION_MAX shouldBe 33.0
        (12..33).forEach { version ->
            (version.toDouble() in AnimeExtensionLoader.SUPPORTED_LIB_VERSIONS) shouldBe true
        }
        (11.0 in AnimeExtensionLoader.SUPPORTED_LIB_VERSIONS) shouldBe false
        (34.0 in AnimeExtensionLoader.SUPPORTED_LIB_VERSIONS) shouldBe false
    }
}
