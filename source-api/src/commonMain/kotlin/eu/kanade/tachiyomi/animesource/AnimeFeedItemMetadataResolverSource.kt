package eu.kanade.tachiyomi.animesource

import eu.kanade.tachiyomi.animesource.model.FeedItemMetadataPatch

/**
 * Capability interface (contract v33): viewport-driven lazy metadata enrichment for sources
 * that emit bulk placeholder items (e.g. profile feeds where the listing page only carries a
 * shared album cover and omits per-clip posters or durations).
 *
 * The host detects support with `source is AnimeFeedItemMetadataResolverSource` (instanceof) and
 * calls [resolveItemMetadata] with small batches of currently visible item IDs. Implementations
 * SHOULD group IDs by their backing container (e.g. album page) so one request enriches all
 * sibling items at once, and MAY include patches for sibling IDs from the same fetched container.
 * Throwing on rate limits (HTTP 429) is permitted so the host can back off cleanly.
 */
interface AnimeFeedItemMetadataResolverSource {

    /**
     * Resolves updated metadata patches (per-item poster, duration, views, etc.) for [itemIds].
     * Returned map is keyed by [eu.kanade.tachiyomi.animesource.model.ShortVideoItem.id].
     */
    suspend fun resolveItemMetadata(itemIds: List<String>): Map<String, FeedItemMetadataPatch>
}
