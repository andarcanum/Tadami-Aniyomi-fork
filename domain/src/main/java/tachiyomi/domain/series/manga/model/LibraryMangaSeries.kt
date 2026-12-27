package tachiyomi.domain.series.manga.model

import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.domain.library.manga.LibraryManga
import tachiyomi.domain.series.model.SeriesCoverMode

data class LibraryMangaSeries(
    val series: MangaSeries,
    val entries: List<LibraryManga>,
) {
    val id: Long = series.id
    val title: String = series.title
    val categoryId: Long = series.categoryId
    val pinned: Boolean = series.pinned

    val totalChapters: Long
        get() = entries.sumOf { it.totalChapters }

    val readCount: Long
        get() = entries.sumOf { it.readCount }

    val unreadCount: Long
        get() = totalChapters - readCount

    val lastRead: Long
        get() = entries.maxOfOrNull { it.lastRead } ?: 0L

    val latestUpload: Long
        get() = entries.maxOfOrNull { it.latestUpload } ?: 0L

    val inProgressCount: Long
        get() = entries.sumOf { it.inProgressCount }

    val hasStarted: Boolean
        get() = entries.any { it.hasStarted }

    val activeManga: Manga?
        get() {
            if (entries.isEmpty()) return null

            val mostRecentIndex = entries.indices
                .filter { entries[it].lastRead > 0L }
                .maxByOrNull { entries[it].lastRead }
            if (mostRecentIndex != null) {
                val activeEntry = entries[mostRecentIndex]
                if (activeEntry.readCount < activeEntry.totalChapters || activeEntry.inProgressCount > 0L) {
                    return activeEntry.manga
                }
                return entries.getOrNull(mostRecentIndex + 1)?.manga ?: activeEntry.manga
            }

            val lastProgressedIndex = entries.indexOfLast { it.hasStarted }
            if (lastProgressedIndex == -1) return entries.first().manga

            val activeEntry = entries[lastProgressedIndex]
            if (activeEntry.readCount < activeEntry.totalChapters || activeEntry.inProgressCount > 0L) {
                return activeEntry.manga
            }

            return entries.getOrNull(lastProgressedIndex + 1)?.manga ?: activeEntry.manga
        }

    val selectedCoverManga: Manga?
        get() {
            if (series.coverMode != SeriesCoverMode.ENTRY) return null
            return entries.firstOrNull { it.id == series.coverEntryId }?.manga
        }

    val coverMangas: List<Manga>
        get() {
            val base = entries.take(5).map { it.manga }
            val selected = selectedCoverManga ?: return base
            return listOf(selected) + base.filterNot { it.id == selected.id }
        }
}

data class LibraryMangaSeriesWithEntryIds(
    val series: LibraryMangaSeries,
    val entryIds: Map<Long, Long>, // mangaId -> entryId
)
