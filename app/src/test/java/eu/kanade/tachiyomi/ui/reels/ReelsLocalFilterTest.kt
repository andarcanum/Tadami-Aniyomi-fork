package eu.kanade.tachiyomi.ui.reels

import eu.kanade.tachiyomi.animesource.model.AnimeFilter
import eu.kanade.tachiyomi.animesource.model.AnimeFilterList
import eu.kanade.tachiyomi.animesource.model.FeedCategory
import eu.kanade.tachiyomi.animesource.model.ShortVideoItem
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import kotlinx.collections.immutable.persistentSetOf
import org.junit.jupiter.api.Test

class ReelsLocalFilterTest {

    private fun item(
        id: String,
        title: String? = id,
        author: String? = null,
        videoUrl: String = "https://example.com/$id.mp4",
        durationSec: Float? = null,
        tags: List<String> = emptyList(),
        createdAtEpochSec: Long? = null,
        likesCount: Long? = null,
        viewsCount: Long? = null,
    ) = ShortVideoItem(
        id = id,
        title = title,
        author = author,
        videoUrl = videoUrl,
        posterUrl = "https://example.com/$id.jpg",
        durationSec = durationSec,
        tags = tags,
        createdAtEpochSec = createdAtEpochSec,
        likesCount = likesCount,
        viewsCount = viewsCount,
    )

    @Test
    fun `duration filter thresholds match inclusive lower bounds and drop unknown durations`() {
        val items = listOf(
            item("d20", durationSec = 20f),
            item("d45", durationSec = 45f),
            item("d60", durationSec = 60f),
            item("d200", durationSec = 200f),
            item("d360", durationSec = 360f),
            item("d700", durationSec = 700f),
            item("u", durationSec = null),
            item("z", durationSec = 0f),
        )

        applyReelsLocalFilter(items, ReelsLocalFilterState(duration = ReelsDurationFilter.All))
            .map { it.id } shouldContainExactly listOf("d20", "d45", "d60", "d200", "d360", "d700", "u", "z")
        applyReelsLocalFilter(items, ReelsLocalFilterState(duration = ReelsDurationFilter.Short))
            .map { it.id } shouldContainExactly listOf("d20", "d45")
        applyReelsLocalFilter(items, ReelsLocalFilterState(duration = ReelsDurationFilter.AtLeast30s))
            .map { it.id } shouldContainExactly listOf("d45", "d60", "d200", "d360", "d700")
        applyReelsLocalFilter(items, ReelsLocalFilterState(duration = ReelsDurationFilter.AtLeast1m))
            .map { it.id } shouldContainExactly listOf("d60", "d200", "d360", "d700")
        applyReelsLocalFilter(items, ReelsLocalFilterState(duration = ReelsDurationFilter.AtLeast3m))
            .map { it.id } shouldContainExactly listOf("d200", "d360", "d700")
        applyReelsLocalFilter(items, ReelsLocalFilterState(duration = ReelsDurationFilter.AtLeast5m))
            .map { it.id } shouldContainExactly listOf("d360", "d700")
        applyReelsLocalFilter(items, ReelsLocalFilterState(duration = ReelsDurationFilter.AtLeast10m))
            .map { it.id } shouldContainExactly listOf("d700")
    }

    @Test
    fun `media type filter separates videos and photos including lazy composite ids`() {
        val items = listOf(
            item("alb1:v:_0", videoUrl = ""),
            item("alb1:p:_0", videoUrl = ""),
            item("clip1", videoUrl = "https://cdn.example.com/a.mp4"),
            item("img1", videoUrl = "https://cdn.example.com/b.jpg"),
        )

        applyReelsLocalFilter(items, ReelsLocalFilterState(mediaType = ReelsMediaTypeFilter.VideoOnly))
            .map { it.id } shouldContainExactly listOf("alb1:v:_0", "clip1")
        applyReelsLocalFilter(items, ReelsLocalFilterState(mediaType = ReelsMediaTypeFilter.PhotoOnly))
            .map { it.id } shouldContainExactly listOf("alb1:p:_0", "img1")
    }

    @Test
    fun `sorting orders by newest longest shortest popular with missing metadata last`() {
        val items = listOf(
            item("a", durationSec = 120f, createdAtEpochSec = 100L, likesCount = 50L),
            item("b", durationSec = null, createdAtEpochSec = null, likesCount = null, viewsCount = null),
            item("c", durationSec = 600f, createdAtEpochSec = 300L, likesCount = null, viewsCount = 500L),
            item("d", durationSec = 25f, createdAtEpochSec = 200L, likesCount = 1000L),
        )

        applyReelsLocalFilter(items, ReelsLocalFilterState(sort = ReelsVideoSort.Newest))
            .map { it.id } shouldContainExactly listOf("c", "d", "a", "b")
        applyReelsLocalFilter(items, ReelsLocalFilterState(sort = ReelsVideoSort.Longest))
            .map { it.id } shouldContainExactly listOf("c", "a", "d", "b")
        applyReelsLocalFilter(items, ReelsLocalFilterState(sort = ReelsVideoSort.Shortest))
            .map { it.id } shouldContainExactly listOf("d", "a", "c", "b")
        applyReelsLocalFilter(items, ReelsLocalFilterState(sort = ReelsVideoSort.Popular))
            .map { it.id } shouldContainExactly listOf("d", "c", "a", "b")
    }

    @Test
    fun `extractAvailableTags deduplicates case-insensitively and orders by frequency`() {
        val items = listOf(
            item("1", tags = listOf("#Action", "comedy", "action")),
            item("2", tags = listOf("ACTION", "Drama")),
            item("3", tags = listOf("drama", "  ", "")),
        )

        extractAvailableTags(items) shouldContainExactly listOf("Action", "Drama", "comedy")
    }

    @Test
    fun `tag filter matches any selected tag case-insensitively`() {
        val items = listOf(
            item("1", tags = listOf("Action", "SciFi")),
            item("2", tags = listOf("Comedy")),
            item("3", tags = listOf("#drama")),
        )

        applyReelsLocalFilter(
            items,
            ReelsLocalFilterState(selectedTags = persistentSetOf("action", "Drama")),
        ).map { it.id } shouldContainExactly listOf("1", "3")
    }

    @Test
    fun `watch filter respects manual watched marks and 90 percent progress`() {
        val items = listOf(
            item("manual"),
            item("progressed"),
            item("partial"),
            item("fresh"),
        )
        val watched = setOf("manual")
        val progress = mapOf("progressed" to 0.92f, "partial" to 0.45f)

        applyReelsLocalFilter(
            items = items,
            filter = ReelsLocalFilterState(watchFilter = ReelsWatchFilter.Unwatched),
            watchedIds = watched,
            progressMap = progress,
        ).map { it.id } shouldContainExactly listOf("partial", "fresh")

        applyReelsLocalFilter(
            items = items,
            filter = ReelsLocalFilterState(watchFilter = ReelsWatchFilter.Watched),
            watchedIds = watched,
            progressMap = progress,
        ).map { it.id } shouldContainExactly listOf("manual", "progressed")
    }

    @Test
    fun `niches directory filter supports savedOnly search and sorting`() {
        val categories = listOf(
            FeedCategory(id = "ch_b", name = "Beta", itemCount = 10),
            FeedCategory(id = "ch_a", name = "Alpha", itemCount = 50),
            FeedCategory(id = "ch_c", name = "Gamma", itemCount = null),
        )

        applyNichesFilterAndSort(
            categories = categories,
            searchQuery = "",
            sort = ReelsNichesSort.Name,
            savedOnly = false,
            savedAlbumIds = emptySet(),
        ).map { it.id } shouldContainExactly listOf("ch_a", "ch_b", "ch_c")

        applyNichesFilterAndSort(
            categories = categories,
            searchQuery = "",
            sort = ReelsNichesSort.MostVideos,
            savedOnly = false,
            savedAlbumIds = emptySet(),
        ).map { it.id } shouldContainExactly listOf("ch_a", "ch_b", "ch_c")

        applyNichesFilterAndSort(
            categories = categories,
            searchQuery = "@ch_",
            sort = ReelsNichesSort.Default,
            savedOnly = true,
            savedAlbumIds = setOf("ch_b", "ch_c"),
        ).map { it.id } shouldContainExactly listOf("ch_b", "ch_c")
    }

    @Test
    fun `filter state active count tracks all enabled constraints`() {
        ReelsLocalFilterState().isActive shouldBe false
        ReelsLocalFilterState().activeCount shouldBe 0

        val active = ReelsLocalFilterState(
            mediaType = ReelsMediaTypeFilter.VideoOnly,
            duration = ReelsDurationFilter.AtLeast5m,
            sort = ReelsVideoSort.Newest,
            selectedTags = persistentSetOf("a", "b"),
            watchFilter = ReelsWatchFilter.Unwatched,
        )
        active.isActive shouldBe true
        active.activeCount shouldBe 6
    }

    @Test
    fun `persistent filter serialization round-trips media duration sort watch and supports legacy tokens`() {
        val original = ReelsLocalFilterState(
            mediaType = ReelsMediaTypeFilter.VideoOnly,
            duration = ReelsDurationFilter.AtLeast3m,
            sort = ReelsVideoSort.Newest,
            selectedTags = persistentSetOf("ephemeral-tag"),
            watchFilter = ReelsWatchFilter.Unwatched,
        )
        val encoded = original.serializePersistent()
        val decoded = ReelsLocalFilterState.deserializePersistent(encoded)

        decoded.mediaType shouldBe ReelsMediaTypeFilter.VideoOnly
        decoded.duration shouldBe ReelsDurationFilter.AtLeast3m
        decoded.sort shouldBe ReelsVideoSort.Newest
        decoded.watchFilter shouldBe ReelsWatchFilter.Unwatched
        decoded.selectedTags shouldBe persistentSetOf()

        // Legacy tokens Medium/Long map to >= 1m / >= 5m without breaking saved user preferences.
        ReelsLocalFilterState.deserializePersistent("duration=Medium").duration shouldBe ReelsDurationFilter.AtLeast1m
        ReelsLocalFilterState.deserializePersistent("duration=Long").duration shouldBe ReelsDurationFilter.AtLeast5m
        ReelsLocalFilterState().serializePersistent() shouldBe ""
        ReelsLocalFilterState.deserializePersistent("garbage|duration=invalid") shouldBe ReelsLocalFilterState()
        ReelsNichesSort.fromStored("MostVideos") shouldBe ReelsNichesSort.MostVideos
        ReelsNichesSort.fromStored("unknown") shouldBe ReelsNichesSort.Default
    }

    private class TestSelectFilter(
        name: String,
        values: Array<String>,
        defaultIndex: Int = 0,
    ) : AnimeFilter.Select<String>(name, values, defaultIndex)

    @Test
    fun `syncCategoryFiltersWithLocalFilter maps duration thresholds and sort into plugin category filters`() {
        val orderFilter = TestSelectFilter(
            "Сортировка",
            arrayOf("Свежие (как в Telegram)", "Популярное (Топ просмотров)", "В разнобой (Shuffle)"),
            defaultIndex = 0,
        )
        val durationFilter = TestSelectFilter(
            "Длительность",
            arrayOf(
                "До 1 мин (Shorts)",
                "До 3 мин (Стандарт)",
                "До 5 мин",
                "От 1 до 5 мин",
                "От 5 мин",
                "Без ограничений",
            ),
            defaultIndex = 5,
        )
        val filters = AnimeFilterList(orderFilter, durationFilter)

        val changedToLongPopular = syncCategoryFiltersWithLocalFilter(
            filters,
            ReelsLocalFilterState(
                duration = ReelsDurationFilter.AtLeast5m,
                sort = ReelsVideoSort.Popular,
            ),
        )
        changedToLongPopular shouldBe true
        durationFilter.state shouldBe 4 // "От 5 мин"
        orderFilter.state shouldBe 1 // "Популярное (Топ просмотров)"

        // Calling again with the same state is a no-op.
        syncCategoryFiltersWithLocalFilter(
            filters,
            ReelsLocalFilterState(
                duration = ReelsDurationFilter.AtLeast5m,
                sort = ReelsVideoSort.Popular,
            ),
        ) shouldBe false

        // AtLeast1m uses "Без ограничений" (so > 5 min videos are NOT excluded by backend scan).
        syncCategoryFiltersWithLocalFilter(
            filters,
            ReelsLocalFilterState(duration = ReelsDurationFilter.AtLeast1m, sort = ReelsVideoSort.Newest),
        ) shouldBe true
        durationFilter.state shouldBe 5
        orderFilter.state shouldBe 0

        // Short maps to "До 1 мин".
        syncCategoryFiltersWithLocalFilter(
            filters,
            ReelsLocalFilterState(duration = ReelsDurationFilter.Short, sort = ReelsVideoSort.Newest),
        ) shouldBe true
        durationFilter.state shouldBe 0
    }
}
