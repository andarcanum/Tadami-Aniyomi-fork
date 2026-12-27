package eu.kanade.tachiyomi.ui.browse

import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.ObjectInputStream
import java.io.ObjectOutputStream

/**
 * Regression tests for Voyager saved-state serialization of [TitleCarouselScreen]:
 * - `TitleCarouselType` must stay Java-serializable (`NotSerializableException` on `onStop`).
 * - Unbounded `initialTitleIds` and `filtersJson` must live in [TitleCarouselLaunchStore] /
 *   `TitleCarouselState` instead of the [TitleCarouselScreen] constructor (`TransactionTooLargeException`).
 */
class TitleCarouselScreenTest {

    @BeforeEach
    fun clearLaunchStore() {
        TitleCarouselLaunchStore.clear()
    }

    @Test
    fun `title carousel screen survives java serialization`() {
        val screen = TitleCarouselScreen.create(
            type = TitleCarouselType.Novel,
            sourceId = 123L,
            initialTitleIds = listOf(1L, 2L, 3L),
            initialIndex = 1,
            listingQuery = "popular",
            filtersJson = """[{"type":"Select","state":2}]""",
        )

        roundTrip(screen).shouldNotBeNull()
    }

    @Test
    fun `every carousel type survives java serialization`() {
        for (type in TitleCarouselType.entries) {
            roundTrip(type) shouldBe type
        }
    }

    @Test
    fun `large snapshot and filter tree stay out of serialized screen payload`() {
        val hugeIds = List(50_000) { it.toLong() + 1L }
        val hugeFilters = "[" + "\"tag_entry\",".repeat(20_000) + "\"end\"]"

        val screen = TitleCarouselScreen.create(
            type = TitleCarouselType.Manga,
            sourceId = 456L,
            initialTitleIds = hugeIds,
            initialIndex = 25_000,
            listingQuery = "__POPULAR__",
            filtersJson = hugeFilters,
        )

        val serializedBytes = ByteArrayOutputStream().use { buffer ->
            ObjectOutputStream(buffer).use { it.writeObject(screen) }
            buffer.toByteArray()
        }

        (serializedBytes.size < 1024) shouldBe true
    }

    @Test
    fun `carousel screen constructor carries no collection payloads`() {
        val hasCollectionParameter = TitleCarouselScreen::class.java.constructors
            .flatMap { constructor -> constructor.parameterTypes.toList() }
            .any { type -> Collection::class.java.isAssignableFrom(type) }

        hasCollectionParameter shouldBe false
    }

    @Test
    fun `launch store hands off payload once and evicts oldest entries past capacity`() {
        val tokens = (1..20).map { i ->
            TitleCarouselLaunchStore.put(
                TitleCarouselLaunchPayload(
                    initialTitleIds = listOf(i.toLong()),
                    initialIndex = 0,
                    filtersJson = "f-$i",
                ),
            )
        }

        // First 4 entries were evicted (capacity = 16).
        TitleCarouselLaunchStore.consume(tokens.first()).shouldBeNull()

        // Latest entry is returned once, then removed.
        val latest = TitleCarouselLaunchStore.consume(tokens.last())
        latest.shouldNotBeNull()
        latest.initialTitleIds shouldBe listOf(20L)
        latest.filtersJson shouldBe "f-20"
        TitleCarouselLaunchStore.consume(tokens.last()).shouldBeNull()
    }

    private fun <T> roundTrip(value: T): T =
        ObjectInputStream(
            ByteArrayInputStream(
                ByteArrayOutputStream().use { bytes ->
                    ObjectOutputStream(bytes).use { it.writeObject(value) }
                    bytes.toByteArray()
                },
            ),
        ).use { input ->
            @Suppress("UNCHECKED_CAST")
            input.readObject() as T
        }
}
