package eu.kanade.tachiyomi.ui.reels

import eu.kanade.tachiyomi.animesource.model.AnimeFilter
import eu.kanade.tachiyomi.animesource.model.AnimeFilterList
import eu.kanade.tachiyomi.animesource.model.ShortVideoItem
import kotlinx.collections.immutable.ImmutableList

/**
 * In-memory LRU session cache for loaded album grids so navigating out of a large album and
 * re-entering it restores already-loaded items and pagination state immediately without
 * re-fetching pages from the source.
 */
class ReelsAlbumSessionCache(
    private val maxEntries: Int = DEFAULT_MAX_ENTRIES,
    private val ttlMs: Long = DEFAULT_TTL_MS,
    private val nowEpochMs: () -> Long = System::currentTimeMillis,
) {
    data class Key(
        val sourceId: Long,
        val albumId: String,
        val filterSignature: String,
    )

    data class Snapshot(
        val items: ImmutableList<ShortVideoItem>,
        val nextPage: Int,
        val nextCursor: String?,
        val cursorMode: Boolean,
        val canLoadMore: Boolean,
        val cachedAtMs: Long,
        val enrichedItemIds: Set<String> = emptySet(),
    )

    private val entries = object : LinkedHashMap<Key, Snapshot>(maxEntries + 1, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Key, Snapshot>?): Boolean =
            size > maxEntries
    }

    @Synchronized
    fun getIfFresh(key: Key): Snapshot? {
        val snapshot = entries[key] ?: return null
        if (nowEpochMs() - snapshot.cachedAtMs > ttlMs) {
            entries.remove(key)
            return null
        }
        return snapshot
    }

    @Synchronized
    fun put(
        key: Key,
        items: ImmutableList<ShortVideoItem>,
        nextPage: Int,
        nextCursor: String?,
        cursorMode: Boolean,
        canLoadMore: Boolean,
        enrichedItemIds: Set<String> = emptySet(),
    ) {
        if (items.isEmpty()) {
            entries.remove(key)
            return
        }
        entries[key] = Snapshot(
            items = items,
            nextPage = nextPage,
            nextCursor = nextCursor,
            cursorMode = cursorMode,
            canLoadMore = canLoadMore,
            cachedAtMs = nowEpochMs(),
            enrichedItemIds = enrichedItemIds.toSet(),
        )
    }

    @Synchronized
    fun invalidate(sourceId: Long, albumId: String) {
        entries.keys.removeAll { it.sourceId == sourceId && it.albumId == albumId }
    }

    @Synchronized
    fun clear() {
        entries.clear()
    }

    companion object {
        const val DEFAULT_MAX_ENTRIES = 12
        const val DEFAULT_TTL_MS = 30 * 60 * 1000L

        val shared: ReelsAlbumSessionCache = ReelsAlbumSessionCache()

        internal fun filterSignature(filters: AnimeFilterList): String {
            if (filters.isEmpty()) return ""
            return buildString {
                appendFilters(filters.list, this)
            }
        }

        private fun appendFilters(filters: List<AnimeFilter<*>>, out: StringBuilder) {
            filters.forEachIndexed { index, filter ->
                if (index > 0) out.append('|')
                out.append(filter::class.simpleName.orEmpty())
                out.append(':')
                out.append(filter.name)
                out.append('=')
                when (filter) {
                    is AnimeFilter.Group<*> -> {
                        out.append('[')
                        val nested = filter.state.filterIsInstance<AnimeFilter<*>>()
                        if (nested.isNotEmpty()) {
                            appendFilters(nested, out)
                        } else {
                            out.append(filter.state.joinToString(","))
                        }
                        out.append(']')
                    }
                    else -> out.append(filter.state.toString())
                }
            }
        }
    }
}
