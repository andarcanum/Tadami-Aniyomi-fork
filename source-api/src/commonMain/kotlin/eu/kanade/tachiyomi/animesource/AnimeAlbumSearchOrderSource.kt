package eu.kanade.tachiyomi.animesource

import eu.kanade.tachiyomi.animesource.model.AlbumSearchOrder
import eu.kanade.tachiyomi.animesource.model.FeedCategoryPage

/**
 * Capability interface (contract v32): an album-search source whose search/browse results
 * support source-defined ordering (e.g. Erome Hot/New, BAlbums Most Files/Latest).
 *
 * The host detects support with `source is AnimeAlbumSearchOrderSource` (instanceof), renders
 * inline order chips directly below the search bar in Reels Albums Discover, and passes the
 * chosen [orderId] into [searchAlbumsWithOrder]. Older plugins without this interface keep
 * using [AnimeAlbumSearchSource.searchAlbums] untouched.
 */
interface AnimeAlbumSearchOrderSource {

    /** Ordered list of search sort modes offered by this source (first item is the default). */
    fun albumSearchOrders(): List<AlbumSearchOrder>

    /** One page of albums matching [query] (blank = browse) sorted by [orderId] (null = default). */
    suspend fun searchAlbumsWithOrder(
        query: String,
        page: Int,
        cursor: String?,
        orderId: String?,
    ): FeedCategoryPage
}
