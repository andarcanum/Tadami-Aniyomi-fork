package eu.kanade.tachiyomi.ui.reels

import androidx.compose.runtime.Immutable
import eu.kanade.tachiyomi.animesource.AnimeFeedMediaDescriptorSource
import eu.kanade.tachiyomi.animesource.AnimeSource
import eu.kanade.tachiyomi.animesource.model.AnimeFilter
import eu.kanade.tachiyomi.animesource.model.AnimeFilterList
import eu.kanade.tachiyomi.animesource.model.FeedCategory
import eu.kanade.tachiyomi.animesource.model.FeedMediaKind
import eu.kanade.tachiyomi.animesource.model.ShortVideoItem
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableList

enum class ReelsMediaTypeFilter {
    All,
    VideoOnly,
    PhotoOnly,
}

enum class ReelsDurationFilter {
    All,
    Short,
    AtLeast30s,
    AtLeast1m,
    AtLeast3m,
    AtLeast5m,
    AtLeast10m,
}

enum class ReelsVideoSort {
    Default,
    Newest,
    Longest,
    Shortest,
    Popular,
}

enum class ReelsWatchFilter {
    All,
    Unwatched,
    Watched,
}

enum class ReelsNichesSort {
    Default,
    Name,
    MostVideos,
    ;

    companion object {
        fun fromStored(raw: String): ReelsNichesSort =
            entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) } ?: Default
    }
}

/**
 * Client-side filter & sort state for Reels album grids and niche feeds.
 * Works uniformly across every Reels plugin regardless of server-side filter support.
 */
@Immutable
data class ReelsLocalFilterState(
    val mediaType: ReelsMediaTypeFilter = ReelsMediaTypeFilter.All,
    val duration: ReelsDurationFilter = ReelsDurationFilter.All,
    val sort: ReelsVideoSort = ReelsVideoSort.Default,
    val selectedTags: ImmutableSet<String> = persistentSetOf(),
    val watchFilter: ReelsWatchFilter = ReelsWatchFilter.All,
) {
    val isActive: Boolean
        get() = mediaType != ReelsMediaTypeFilter.All ||
            duration != ReelsDurationFilter.All ||
            sort != ReelsVideoSort.Default ||
            selectedTags.isNotEmpty() ||
            watchFilter != ReelsWatchFilter.All

    val activeCount: Int
        get() = (if (mediaType != ReelsMediaTypeFilter.All) 1 else 0) +
            (if (duration != ReelsDurationFilter.All) 1 else 0) +
            (if (sort != ReelsVideoSort.Default) 1 else 0) +
            selectedTags.size +
            (if (watchFilter != ReelsWatchFilter.All) 1 else 0)

    /**
     * Serializes portable user preferences (`media`, `duration`, `sort`, `watch`) for persistence
     * across albums/niches. Album-specific [selectedTags] are intentionally omitted so opening a
     * different album never filters down to an empty grid because of a stale tag.
     */
    fun serializePersistent(): String {
        if (mediaType == ReelsMediaTypeFilter.All &&
            duration == ReelsDurationFilter.All &&
            sort == ReelsVideoSort.Default &&
            watchFilter == ReelsWatchFilter.All
        ) {
            return ""
        }
        return "media=${mediaType.name}|duration=${duration.name}|sort=${sort.name}|watch=${watchFilter.name}"
    }

    companion object {
        fun deserializePersistent(raw: String): ReelsLocalFilterState {
            if (raw.isBlank()) return ReelsLocalFilterState()
            var media = ReelsMediaTypeFilter.All
            var duration = ReelsDurationFilter.All
            var sort = ReelsVideoSort.Default
            var watch = ReelsWatchFilter.All
            raw.split('|').forEach { token ->
                val idx = token.indexOf('=')
                if (idx <= 0) return@forEach
                val key = token.substring(0, idx).trim()
                val value = token.substring(idx + 1).trim()
                when (key) {
                    "media" ->
                        media = ReelsMediaTypeFilter.entries
                            .firstOrNull { it.name.equals(value, ignoreCase = true) }
                            ?: ReelsMediaTypeFilter.All
                    "duration" ->
                        duration = parseDurationToken(value)
                    "sort" ->
                        sort = ReelsVideoSort.entries
                            .firstOrNull { it.name.equals(value, ignoreCase = true) }
                            ?: ReelsVideoSort.Default
                    "watch" ->
                        watch = ReelsWatchFilter.entries
                            .firstOrNull { it.name.equals(value, ignoreCase = true) }
                            ?: ReelsWatchFilter.All
                }
            }
            return ReelsLocalFilterState(
                mediaType = media,
                duration = duration,
                sort = sort,
                watchFilter = watch,
            )
        }

        private fun parseDurationToken(value: String): ReelsDurationFilter {
            ReelsDurationFilter.entries.firstOrNull { it.name.equals(value, ignoreCase = true) }?.let { return it }
            // Legacy buckets from before threshold-based durations
            return when {
                value.equals("Medium", ignoreCase = true) -> ReelsDurationFilter.AtLeast1m
                value.equals("Long", ignoreCase = true) -> ReelsDurationFilter.AtLeast5m
                else -> ReelsDurationFilter.All
            }
        }
    }
}

internal const val REELS_DURATION_SHORT_MAX_SEC = 60f
internal const val REELS_DURATION_30S_MIN_SEC = 30f
internal const val REELS_DURATION_1M_MIN_SEC = 60f
internal const val REELS_DURATION_3M_MIN_SEC = 180f
internal const val REELS_DURATION_5M_MIN_SEC = 300f
internal const val REELS_DURATION_10M_MIN_SEC = 600f

private val STILL_EXT_REGEX = Regex("""\.(?:jpe?g|png|webp|gif|bmp|heic|heif)(?:[?#]|$)""", RegexOption.IGNORE_CASE)

/**
 * Classifies whether [item] is a still image/photo rather than a video clip.
 * Prefers [AnimeFeedMediaDescriptorSource.mediaDescriptor] when supported by [source] (works
 * accurately for lazy placeholders such as Erome/BAlbums photo slugs), with an extension fallback.
 */
internal fun isReelsStillMedia(
    item: ShortVideoItem,
    source: AnimeSource? = null,
): Boolean {
    if (source is AnimeFeedMediaDescriptorSource) {
        val kind = runCatching { source.mediaDescriptor(item).kind }.getOrNull()
        if (kind != null) return kind == FeedMediaKind.STILL
    }
    return isDefaultStillMediaItem(item)
}

internal fun isDefaultStillMediaItem(item: ShortVideoItem): Boolean {
    if (item.videoUrl.isNotBlank() && STILL_EXT_REGEX.containsMatchIn(item.videoUrl)) return true
    if (item.id.contains(":p:")) return true
    return false
}

/**
 * Normalizes a niche, album, or creator identifier (`"channel:foo"`, `"@foo"`, `"foo"`) into a
 * canonical per-channel key so the same channel shares its filter whether opened from Niches,
 * Saved Albums, or by tapping `@author` in the feed, while different niches stay independent.
 */
internal fun normalizeReelsFilterScopeKey(rawScopeId: String): String =
    rawScopeId.trim()
        .removePrefix("channel:")
        .removePrefix("@")
        .trim()
        .lowercase()

internal fun matchesDurationFilter(durationSec: Float?, filter: ReelsDurationFilter): Boolean {
    if (filter == ReelsDurationFilter.All) return true
    val dur = durationSec?.takeIf { it.isFinite() && it > 0f } ?: return false
    return when (filter) {
        ReelsDurationFilter.All -> true
        ReelsDurationFilter.Short -> dur < REELS_DURATION_SHORT_MAX_SEC
        ReelsDurationFilter.AtLeast30s -> dur >= REELS_DURATION_30S_MIN_SEC
        ReelsDurationFilter.AtLeast1m -> dur >= REELS_DURATION_1M_MIN_SEC
        ReelsDurationFilter.AtLeast3m -> dur >= REELS_DURATION_3M_MIN_SEC
        ReelsDurationFilter.AtLeast5m -> dur >= REELS_DURATION_5M_MIN_SEC
        ReelsDurationFilter.AtLeast10m -> dur >= REELS_DURATION_10M_MIN_SEC
    }
}

/**
 * Collects the most frequent non-blank tags across [items], deduplicated case-insensitively
 * while preserving the first seen display spelling.
 */
internal fun extractAvailableTags(
    items: List<ShortVideoItem>,
    maxTags: Int = 24,
): ImmutableList<String> {
    if (items.isEmpty() || maxTags <= 0) return emptyList<String>().toImmutableList()
    val counts = LinkedHashMap<String, Int>()
    val display = HashMap<String, String>()
    for (item in items) {
        val seenInItem = HashSet<String>()
        for (raw in item.tags) {
            val cleaned = raw.trim().removePrefix("#").trim()
            if (cleaned.isEmpty()) continue
            val key = cleaned.lowercase()
            if (seenInItem.add(key)) {
                counts[key] = (counts[key] ?: 0) + 1
                display.putIfAbsent(key, cleaned)
            }
        }
    }
    return counts.entries
        .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
        .take(maxTags)
        .mapNotNull { display[it.key] }
        .toImmutableList()
}

/**
 * Applies text search, media type, duration, tag/category, watch-status filters and stable sorting
 * to [items]. Items missing the sort key (e.g. null timestamp or null duration) are placed at the
 * end in their original relative order.
 */
internal fun applyReelsLocalFilter(
    items: List<ShortVideoItem>,
    filter: ReelsLocalFilterState,
    query: String = "",
    watchedIds: Set<String> = emptySet(),
    progressMap: Map<String, Float> = emptyMap(),
    isStillMedia: (ShortVideoItem) -> Boolean = ::isDefaultStillMediaItem,
): ImmutableList<ShortVideoItem> {
    val needle = query.trim()
    val normalizedTags = filter.selectedTags.map { it.trim().removePrefix("#").lowercase() }.toSet()

    val filtered = if (needle.isEmpty() && !filter.isActive) {
        items
    } else {
        items.filter { item ->
            if (needle.isNotEmpty()) {
                val matchesQuery = item.title.orEmpty().contains(needle, ignoreCase = true) ||
                    item.author.orEmpty().contains(needle, ignoreCase = true) ||
                    item.tags.any { it.contains(needle, ignoreCase = true) }
                if (!matchesQuery) return@filter false
            }
            if (filter.mediaType != ReelsMediaTypeFilter.All) {
                val still = isStillMedia(item)
                when (filter.mediaType) {
                    ReelsMediaTypeFilter.All -> Unit
                    ReelsMediaTypeFilter.VideoOnly -> if (still) return@filter false
                    ReelsMediaTypeFilter.PhotoOnly -> if (!still) return@filter false
                }
            }
            if (!matchesDurationFilter(item.durationSec, filter.duration)) {
                return@filter false
            }
            if (normalizedTags.isNotEmpty()) {
                val matchesTag = item.tags.any { raw ->
                    raw.trim().removePrefix("#").lowercase() in normalizedTags
                }
                if (!matchesTag) return@filter false
            }
            if (filter.watchFilter != ReelsWatchFilter.All) {
                val isWatched = item.id in watchedIds || (progressMap[item.id] ?: 0f) >= 0.9f
                when (filter.watchFilter) {
                    ReelsWatchFilter.All -> Unit
                    ReelsWatchFilter.Unwatched -> if (isWatched) return@filter false
                    ReelsWatchFilter.Watched -> if (!isWatched) return@filter false
                }
            }
            true
        }
    }

    val sorted = when (filter.sort) {
        ReelsVideoSort.Default -> filtered
        ReelsVideoSort.Newest -> filtered.sortedWith(
            compareBy<ShortVideoItem> { it.createdAtEpochSec == null }
                .thenByDescending { it.createdAtEpochSec ?: Long.MIN_VALUE },
        )
        ReelsVideoSort.Longest -> filtered.sortedWith(
            compareBy<ShortVideoItem> { (it.durationSec ?: 0f) <= 0f }
                .thenByDescending { it.durationSec ?: 0f },
        )
        ReelsVideoSort.Shortest -> filtered.sortedWith(
            compareBy<ShortVideoItem> { (it.durationSec ?: 0f) <= 0f }
                .thenBy { it.durationSec ?: Float.MAX_VALUE },
        )
        ReelsVideoSort.Popular -> filtered.sortedWith(
            compareBy<ShortVideoItem> { (it.likesCount ?: it.viewsCount) == null }
                .thenByDescending { it.likesCount ?: it.viewsCount ?: Long.MIN_VALUE },
        )
    }

    return sorted.toImmutableList()
}

/**
 * Local search, saved-only filter, and sort for the Niches category directory.
 */
internal fun applyNichesFilterAndSort(
    categories: List<FeedCategory>,
    searchQuery: String,
    sort: ReelsNichesSort,
    savedOnly: Boolean,
    savedAlbumIds: Set<String>,
): ImmutableList<FeedCategory> {
    val needle = searchQuery.trim().removePrefix("@").trim()
    val filtered = categories.filter { category ->
        if (savedOnly && category.id !in savedAlbumIds) return@filter false
        if (needle.isNotEmpty()) {
            val matches = category.name.contains(needle, ignoreCase = true) ||
                category.id.contains(needle, ignoreCase = true)
            if (!matches) return@filter false
        }
        true
    }
    val sorted = when (sort) {
        ReelsNichesSort.Default -> filtered
        ReelsNichesSort.Name -> filtered.sortedBy { it.name.lowercase() }
        ReelsNichesSort.MostVideos -> filtered.sortedWith(
            compareBy<FeedCategory> { it.itemCount == null }
                .thenByDescending { it.itemCount ?: Long.MIN_VALUE }
                .thenBy { it.name.lowercase() },
        )
    }
    return sorted.toImmutableList()
}

/**
 * Synchronizes server-side category filters ([AnimeCategoryFeedOrderSource.categoryFilters]) with
 * the user's [ReelsLocalFilterState] duration and sort selection so order-capable plugins (such as
 * Telegram Reels) filter directly inside their backend scan instead of returning unfiltered batches.
 *
 * Returns `true` when at least one [AnimeFilter.Select] state was changed.
 */
internal fun syncCategoryFiltersWithLocalFilter(
    filters: AnimeFilterList,
    localFilter: ReelsLocalFilterState,
): Boolean {
    if (filters.isEmpty()) return false
    var changed = false
    for (filter in filters) {
        if (filter !is AnimeFilter.Select<*>) continue
        val nameLower = filter.name.lowercase()
        val labels = filter.values.map { it.toString().lowercase() }
        if (labels.isEmpty()) continue

        val isDuration = nameLower.contains("длительн") || nameLower.contains("duration")
        val isOrder = nameLower.contains("сортиров") ||
            nameLower.contains("режим") ||
            nameLower.contains("sort") ||
            nameLower.contains("order")

        if (isDuration) {
            val unboundedIdx = labels.indexOfFirst {
                it.contains("без огранич") || it.contains("любая") || it == "все" ||
                    it.contains("unbounded") || it.contains("all") || it.contains("any")
            }
            val targetIndex = when (localFilter.duration) {
                ReelsDurationFilter.All -> unboundedIdx
                ReelsDurationFilter.Short -> labels.indexOfFirst {
                    it.contains("до 1 мин") || it.contains("< 1") || it.contains("short")
                }
                // Lower-bound thresholds (>= 30s / >= 1m / >= 3m) must NOT narrow to a capped
                // upper-bound bucket like "1-5 min" (would drop >5 min videos); prefer unbounded
                // unless the source explicitly offers an open-ended lower bound.
                ReelsDurationFilter.AtLeast30s -> labels.indexOfFirst {
                    it.contains("от 30") || it.contains("30+") || it.contains("≥ 30")
                }.takeIf { it >= 0 } ?: unboundedIdx
                ReelsDurationFilter.AtLeast1m -> labels.indexOfFirst {
                    (it.contains("от 1 мин") && !it.contains("до 5")) || it.contains("1+") || it.contains("≥ 1")
                }.takeIf { it >= 0 } ?: unboundedIdx
                ReelsDurationFilter.AtLeast3m -> labels.indexOfFirst {
                    it.contains("от 3 мин") || it.contains("3+") || it.contains("≥ 3")
                }.takeIf { it >= 0 } ?: unboundedIdx
                ReelsDurationFilter.AtLeast5m -> labels.indexOfFirst {
                    it.contains("от 5 мин") || it.contains("> 5") || it.contains("5+") || it.contains("≥ 5") ||
                        it.contains("long")
                }.takeIf { it >= 0 } ?: unboundedIdx
                ReelsDurationFilter.AtLeast10m -> labels.indexOfFirst {
                    it.contains("от 10 мин") || it.contains("> 10") || it.contains("10+") || it.contains("≥ 10")
                }.takeIf { it >= 0 }
                    ?: labels.indexOfFirst { it.contains("от 5 мин") || it.contains("> 5") || it.contains("long") }
                        .takeIf { it >= 0 }
                    ?: unboundedIdx
            }
            if (targetIndex >= 0 && filter.state != targetIndex) {
                filter.state = targetIndex
                changed = true
            }
        } else if (isOrder) {
            val targetIndex = when (localFilter.sort) {
                ReelsVideoSort.Popular -> labels.indexOfFirst {
                    it.contains("популяр") || it.contains("топ") || it.contains("просмотр") ||
                        it.contains("popular") || it.contains("top") || it.contains("views")
                }
                ReelsVideoSort.Default,
                ReelsVideoSort.Newest,
                ReelsVideoSort.Longest,
                ReelsVideoSort.Shortest,
                -> labels.indexOfFirst {
                    it.contains("свеж") || it.contains("нов") || it.contains("хронолог") ||
                        it.contains("new") || it.contains("latest") || it.contains("date")
                }.takeIf { it >= 0 } ?: 0
            }
            if (targetIndex >= 0 && filter.state != targetIndex) {
                filter.state = targetIndex
                changed = true
            }
        }
    }
    return changed
}
