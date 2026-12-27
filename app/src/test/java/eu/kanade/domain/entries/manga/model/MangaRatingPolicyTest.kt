package eu.kanade.domain.entries.manga.model

import eu.kanade.tachiyomi.source.model.SManga
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import tachiyomi.domain.entries.manga.model.Manga

class MangaRatingPolicyTest {

    @Test
    fun `toDomainManga keeps unknown rating sentinel when remote rating is null`() {
        val remote = remoteManga(rating = null)

        remote.toDomainManga(sourceId = 1L).rating shouldBe -1f
    }

    @Test
    fun `toDomainManga normalizes structured percentile rating`() {
        val remote = remoteManga(rating = SManga.Rating(score = 85, votes = 1200))

        remote.toDomainManga(sourceId = 1L).rating shouldBe 0.85f
    }

    @Test
    fun `toDomainManga keeps explicit zero percentile rating only when votes are positive`() {
        remoteManga(rating = SManga.Rating(score = 0, votes = 5)).toDomainManga(sourceId = 1L).rating shouldBe 0f
        remoteManga(rating = SManga.Rating(score = 0, votes = 0)).toDomainManga(sourceId = 1L).rating shouldBe -1f
        remoteManga(rating = SManga.Rating(score = 0, votes = null)).toDomainManga(sourceId = 1L).rating shouldBe -1f
        remoteManga(rating = SManga.Rating(score = 85, votes = 0)).toDomainManga(sourceId = 1L).rating shouldBe -1f
    }

    @Test
    fun `toDomainManga rejects out of range percentile rating`() {
        remoteManga(rating = SManga.Rating(score = -1)).toDomainManga(sourceId = 1L).rating shouldBe -1f
        remoteManga(rating = SManga.Rating(score = 101)).toDomainManga(sourceId = 1L).rating shouldBe -1f
    }

    @Test
    fun `toSManga leaves rating null so local float is never quantized`() {
        val local = Manga.create().copy(
            id = 1L,
            source = 1L,
            url = "/manga",
            title = "Title",
            rating = 0.86f,
        )

        local.toSManga().rating.shouldBeNull()
    }

    @Test
    fun `copyFrom keeps the best known rating between local and remote`() {
        val local = Manga.create().copy(
            id = 1L,
            source = 1L,
            url = "/manga",
            title = "Title",
            rating = 0.82f,
        )

        val remote = remoteManga(rating = SManga.Rating(score = 75))

        local.copyFrom(remote).rating shouldBe 0.82f
    }

    @Test
    fun `copyFrom takes remote rating when local is unknown`() {
        val local = Manga.create().copy(
            id = 1L,
            source = 1L,
            url = "/manga",
            title = "Title",
            rating = -1f,
        )

        val remote = remoteManga(rating = SManga.Rating(score = 86, votes = 42))

        local.copyFrom(remote).rating shouldBe 0.86f
    }

    @Test
    fun `SManga copy preserves rating`() {
        val original = remoteManga(rating = SManga.Rating(score = 91, votes = 500))

        val copied = original.copy()

        copied.rating?.score shouldBe 91
        copied.rating?.votes shouldBe 500
    }

    private fun remoteManga(rating: SManga.Rating?): SManga {
        return SManga.create().apply {
            url = "/manga"
            title = "Title"
            this.rating = rating
        }
    }
}
