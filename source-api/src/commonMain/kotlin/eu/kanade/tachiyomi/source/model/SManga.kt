@file:Suppress("PropertyName")

package eu.kanade.tachiyomi.source.model

import kotlinx.serialization.json.JsonObject
import java.io.Serializable

interface SManga : Serializable {

    var url: String

    var title: String

    var artist: String?

    var author: String?

    var description: String?

    var genre: String?

    var status: Int

    /**
     * Source-provided rating of the manga.
     *
     * `null` if the source has no rating for it.
     *
     * Upstream-pure `source-api`: do not add custom Tadami-only fields to `SManga`, `SChapter`,
     * `Page`, or `SAnime` — extensions probe ABI members by name via reflection (`AppSupport.kt`).
     *
     * @see Rating
     * @since tachiyomix 1.7
     */
    var rating: Rating?
        get() = null
        set(value) {}

    var thumbnail_url: String?

    var update_strategy: UpdateStrategy

    var initialized: Boolean

    /**
     * Extra metadata associated with the manga.
     *
     * The JSON object is not visible to users and is intended for internal or source-specific
     * purposes. Apps may define their own namespaced keys (e.g., `"mihon.*"`) for sources to populate.
     *
     * @since tachiyomix 1.6
     */
    var memo: JsonObject
        get() = JsonObject(emptyMap())
        set(value) {}

    fun getGenres(): List<String>? {
        return parseSourceGenres(genre)
    }

    fun copy() = create().also {
        it.url = url
        it.title = title
        it.artist = artist
        it.author = author
        it.description = description
        it.genre = genre
        it.status = status
        it.rating = rating
        it.thumbnail_url = thumbnail_url
        it.update_strategy = update_strategy
        it.initialized = initialized
        it.memo = memo
    }

    /**
     * Rating of a manga on the source.
     *
     * @property score Percentile score, between 0 and 100.
     * @property votes Number of ratings behind [score], `null` if unknown.
     * @since tachiyomix 1.7
     */
    class Rating(
        val score: Int,
        val votes: Int? = null,
    )

    companion object {
        const val UNKNOWN = 0
        const val ONGOING = 1
        const val COMPLETED = 2
        const val LICENSED = 3
        const val PUBLISHING_FINISHED = 4
        const val CANCELLED = 5
        const val ON_HIATUS = 6

        fun create(): SManga {
            return SMangaImpl()
        }
    }
}
