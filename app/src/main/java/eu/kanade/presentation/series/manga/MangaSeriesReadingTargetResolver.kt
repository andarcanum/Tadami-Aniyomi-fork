package eu.kanade.presentation.series.manga

import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.domain.items.chapter.model.Chapter
import tachiyomi.domain.items.chapter.service.getChapterSort
import tachiyomi.domain.library.manga.LibraryManga
import tachiyomi.domain.progress.model.HistoryAnchor
import tachiyomi.domain.progress.model.ProgressUnit
import tachiyomi.domain.progress.model.ResolveMediaProgress
import tachiyomi.domain.series.manga.model.LibraryMangaSeries

data class MangaSeriesReadingTarget(
    val manga: LibraryManga,
    val chapter: Chapter,
)

fun resolveMangaSeriesReadingTarget(
    series: LibraryMangaSeries,
    chapters: List<Pair<LibraryManga, List<Chapter>>>,
    resumeChapterId: Long? = null,
): MangaSeriesReadingTarget? {
    if (resumeChapterId != null) {
        val matchIndex = chapters.indexOfFirst { (manga, mangaChapters) ->
            series.entries.any { it.id == manga.id } && mangaChapters.any { it.id == resumeChapterId }
        }
        if (matchIndex >= 0) {
            val (manga, mangaChapters) = chapters[matchIndex]
            val sortedVolume = mangaChapters.sortedWith(getChapterSort(manga.manga, sortDescending = false))
            val resumed = resolveMangaResumeChapterFromSorted(sortedVolume, resumeChapterId)
            if (resumed != null && !resumed.read) {
                return MangaSeriesReadingTarget(manga, resumed)
            }
            val isAtEndOfVolume = sortedVolume.lastOrNull()?.id == resumeChapterId
            if (isAtEndOfVolume) {
                // Only advance to subsequent volumes when the user finished the last chapter of
                // this volume; rereading an earlier read chapter keeps them on that chapter.
                for ((nextManga, nextChapters) in chapters.drop(matchIndex + 1)) {
                    if (nextChapters.any { !it.read }) {
                        val nextChapter = resolveMangaResumeChapter(nextManga.manga, nextChapters) ?: continue
                        return MangaSeriesReadingTarget(nextManga, nextChapter)
                    }
                }
            }
            if (resumed != null) {
                return MangaSeriesReadingTarget(manga, resumed)
            }
        }
    }

    val activeManga = series.activeManga ?: return null
    val activeEntryIndex = chapters.indexOfFirst { it.first.manga.id == activeManga.id }
        .takeIf { it >= 0 }
        ?: 0

    var fallbackTarget: MangaSeriesReadingTarget? = null
    for ((manga, mangaChapters) in chapters.drop(activeEntryIndex)) {
        val chapter = resolveMangaResumeChapter(manga.manga, mangaChapters) ?: continue
        val target = MangaSeriesReadingTarget(
            manga = manga,
            chapter = chapter,
        )

        if (fallbackTarget == null) {
            fallbackTarget = target
        }

        if (mangaChapters.any { !it.read }) {
            return target
        }
    }

    return fallbackTarget
}

internal fun resolveMangaResumeChapter(
    manga: Manga,
    chapters: List<Chapter>,
    fromChapterId: Long? = null,
): Chapter? {
    return resolveMangaResumeChapterFromSorted(
        sortedChapters = chapters.sortedWith(getChapterSort(manga, sortDescending = false)),
        fromChapterId = fromChapterId,
    )
}

/**
 * Resume resolution over an already-sorted chapter list; skips the sort so hot paths
 * (e.g. the "Continue" CTA) can cache the ordering themselves.
 */
internal fun resolveMangaResumeChapterFromSorted(
    sortedChapters: List<Chapter>,
    fromChapterId: Long? = null,
): Chapter? {
    if (sortedChapters.isEmpty()) return null
    val units = sortedChapters.map { ch ->
        ProgressUnit(
            id = ch.id,
            number = ch.chapterNumber,
            name = ch.name,
            sourceOrder = ch.sourceOrder,
            isCompleted = ch.read,
            itemFraction = if (!ch.read && ch.lastPageRead > 0L) 0.01f else null,
        )
    }
    val summary = ResolveMediaProgress.resolve(
        sortedUnits = units,
        lastHistory = fromChapterId?.let { HistoryAnchor(itemId = it, readAtMillis = 1L) },
    )
    val targetId = summary.activeItem?.itemId ?: return null
    return sortedChapters.firstOrNull { it.id == targetId }
}
