package eu.kanade.tachiyomi.source.model

import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import java.lang.reflect.Modifier

/**
 * Guards `source-api` against name-only reflection collisions with
 * `keiyoushi/extensions-source`'s `AppSupport.kt` probes.
 *
 * If ANY member checked by `AppSupport` exists on `SManga`, `SChapter`, `Page`, or `SMangaUpdate`,
 * its exact JVM return type, setter parameter type, and nested model constructors MUST match
 * `mihonapp/tachiyomix` 1.7 so Keiyoushi extensions never crash with `NoSuchMethodError`.
 */
class KeiyoushiAppSupportAbiTest {

    @Test
    fun `Source supportsLatest default and RateLimited marker exist`() {
        val method = eu.kanade.tachiyomi.source.Source::class.java.getMethod("getSupportsLatest")
        method.returnType shouldBe Boolean::class.javaPrimitiveType
        method.isDefault.shouldBeTrue()

        val rateLimited = eu.kanade.tachiyomi.source.RateLimited::class.java
        rateLimited.isInterface.shouldBeTrue()
    }

    @Test
    fun `SManga rating matches tachiyomix 1_7 ABI`() {
        val getter = SManga::class.java.getMethod("getRating")
        val setter = SManga::class.java.getMethod("setRating", SManga.Rating::class.java)
        getter.returnType shouldBe SManga.Rating::class.java
        setter.returnType shouldBe Void.TYPE
        getter.isDefault.shouldBeTrue()
        setter.isDefault.shouldBeTrue()

        val ratingClass = SManga.Rating::class.java
        ratingClass.getConstructor(Int::class.javaPrimitiveType, Integer::class.java).shouldNotBeNull()
        ratingClass.getMethod("getScore").returnType shouldBe Int::class.javaPrimitiveType
        ratingClass.getMethod("getVotes").returnType shouldBe Integer::class.java

        // Default constructor overload (for Kotlin `votes: Int? = null`)
        val defaultCtor = ratingClass.constructors.firstOrNull { it.parameterCount == 4 }
        defaultCtor.shouldNotBeNull()
        Modifier.isPublic(defaultCtor.modifiers).shouldBeTrue()
    }

    @Test
    fun `AppSupport reflection probes have exact upstream JVM descriptors when present`() {
        // SManga probes from keiyoushi/extensions-source AppSupport.kt
        assertMatchingPropertyIfPresent(SManga::class.java, "AltTitles", List::class.java)
        assertMatchingPropertyIfPresent(
            SManga::class.java,
            "ReadingMode",
            "eu.kanade.tachiyomi.source.model.SManga\$ReadingMode",
        )
        assertMatchingPropertyIfPresent(SManga::class.java, "Banner", String::class.java)
        assertMatchingPropertyIfPresent(SManga::class.java, "Trackers", Map::class.java)
        assertMatchingPropertyIfPresent(
            SManga::class.java,
            "ContentRating",
            "eu.kanade.tachiyomi.source.model.SManga\$ContentRating",
        )
        assertMatchingPropertyIfPresent(SManga::class.java, "Rating", SManga.Rating::class.java)
        assertMatchingPropertyIfPresent(SManga::class.java, "Stats", "eu.kanade.tachiyomi.source.model.SManga\$Stats")
        assertMatchingPropertyIfPresent(SManga::class.java, "ExternalLinks", List::class.java)
        assertMatchingPropertyIfPresent(SManga::class.java, "ExtraInfo", List::class.java)
        assertMatchingPropertyIfPresent(SManga::class.java, "Language", String::class.java)
        assertMatchingPropertyIfPresent(SManga::class.java, "OriginalLanguage", String::class.java)

        // SChapter probes
        assertMatchingPropertyIfPresent(
            SChapter::class.java,
            "Thumbnail",
            "eu.kanade.tachiyomi.source.model.SChapter\$Thumbnail",
        )
        assertMatchingPropertyIfPresent(SChapter::class.java, "Number", String::class.java)
        assertMatchingPropertyIfPresent(SChapter::class.java, "Volume", String::class.java)
        assertMatchingPropertyIfPresent(SChapter::class.java, "Language", String::class.java)
        assertMatchingPropertyIfPresent(
            SChapter::class.java,
            "ContentAccess",
            "eu.kanade.tachiyomi.source.model.SChapter\$ContentAccess",
        )
        assertMatchingPropertyIfPresent(SChapter::class.java, "Note", String::class.java)
        assertMatchingPropertyIfPresent(
            SChapter::class.java,
            "Stats",
            "eu.kanade.tachiyomi.source.model.SChapter\$Stats",
        )
        assertMatchingPropertyIfPresent(SChapter::class.java, "HasMusic", Boolean::class.javaPrimitiveType!!)

        // Page probe
        assertMatchingPropertyIfPresent(Page::class.java, "MusicKey", String::class.java)

        // Setter-probed properties in AppSupport.kt (pre-1.7 SManga already has a getGenres() helper)
        assertSetterMatchingGetterIfPresent(SManga::class.java, "Genres", List::class.java)
        assertSetterMatchingGetterIfPresent(SChapter::class.java, "Scanlators", List::class.java)

        // SManga status constants checked via getField("DROPPED")
        runCatching { SManga::class.java.getField("DROPPED") }.onSuccess { field ->
            field.type shouldBe Int::class.javaPrimitiveType
            SManga::class.java.getField("UPCOMING").type shouldBe Int::class.javaPrimitiveType
        }
    }

    private fun assertMatchingPropertyIfPresent(clazz: Class<*>, propertySuffix: String, expectedType: Class<*>) {
        val getter = clazz.methods.firstOrNull { it.name == "get$propertySuffix" && it.parameterCount == 0 } ?: return
        getter.returnType shouldBe expectedType
        clazz.getMethod("set$propertySuffix", expectedType).returnType shouldBe Void.TYPE
    }

    private fun assertMatchingPropertyIfPresent(clazz: Class<*>, propertySuffix: String, expectedClassName: String) {
        val getter = clazz.methods.firstOrNull { it.name == "get$propertySuffix" && it.parameterCount == 0 } ?: return
        getter.returnType.name shouldBe expectedClassName
        clazz.getMethod("set$propertySuffix", getter.returnType).returnType shouldBe Void.TYPE
    }

    private fun assertSetterMatchingGetterIfPresent(clazz: Class<*>, propertySuffix: String, expectedType: Class<*>) {
        val setters = clazz.methods.filter { it.name == "set$propertySuffix" }
        if (setters.isEmpty()) return
        setters.size shouldBe 1
        val setter = setters.single()
        setter.parameterTypes.contentEquals(arrayOf(expectedType)).shouldBeTrue()
        setter.returnType shouldBe Void.TYPE
        clazz.getMethod("get$propertySuffix").returnType shouldBe expectedType
    }
}
