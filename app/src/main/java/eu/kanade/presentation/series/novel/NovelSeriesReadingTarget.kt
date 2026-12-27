package eu.kanade.presentation.series.novel

import eu.kanade.tachiyomi.ui.novel.resolveNovelResumeChapter
import eu.kanade.tachiyomi.ui.novel.sortedByNovelReadingOrder
import tachiyomi.domain.book.novel.model.NovelBookState
import tachiyomi.domain.items.novelchapter.model.NovelChapter
import tachiyomi.domain.library.novel.LibraryNovel
import tachiyomi.domain.series.novel.model.LibraryNovelSeries

data class NovelSeriesReadingTarget(
    val novel: LibraryNovel,
    val chapter: NovelChapter,
)

fun resolveNovelSeriesReadingTarget(
    series: LibraryNovelSeries,
    chapters: List<Pair<LibraryNovel, List<NovelChapter>>>,
    resumeChapterId: Long? = null,
    bookStateOf: (Long) -> NovelBookState? = { null },
): NovelSeriesReadingTarget? {
    if (resumeChapterId != null) {
        val matchIndex = chapters.indexOfFirst { (novel, novelChapters) ->
            series.entries.any { it.id == novel.id } && novelChapters.any { it.id == resumeChapterId }
        }
        if (matchIndex >= 0) {
            val (novel, novelChapters) = chapters[matchIndex]
            val bookState = bookStateOf(novel.id)
            val sortedVolume = novelChapters.sortedByNovelReadingOrder()
            val resumed = resolveNovelResumeChapter(sortedVolume, resumeChapterId, bookState)
            val bookStillInProgress = bookState?.enabled == true &&
                (bookState.totalChars <= 0L || bookState.charOffset < bookState.totalChars)
            if (resumed != null && (!resumed.read || bookStillInProgress)) {
                return NovelSeriesReadingTarget(novel, resumed)
            }
            val isAtEndOfVolume = sortedVolume.lastOrNull()?.id == resumeChapterId
            if (isAtEndOfVolume) {
                for ((nextNovel, nextChapters) in chapters.drop(matchIndex + 1)) {
                    if (nextChapters.any { !it.read }) {
                        val nextChapter =
                            resolveNovelResumeChapter(nextChapters, null, bookStateOf(nextNovel.id)) ?: continue
                        return NovelSeriesReadingTarget(nextNovel, nextChapter)
                    }
                }
            }
            if (resumed != null) {
                return NovelSeriesReadingTarget(novel, resumed)
            }
        }
    }

    val activeNovel = series.activeNovel ?: return null
    val activeEntryIndex = chapters.indexOfFirst { it.first.novel.id == activeNovel.id }
        .takeIf { it >= 0 }
        ?: 0

    var fallbackTarget: NovelSeriesReadingTarget? = null
    for ((novel, novelChapters) in chapters.drop(activeEntryIndex)) {
        // Book-mode entries keep their position in the book state; the resolver overload without
        // it fell back to the per-chapter heuristic and targeted the wrong chapter.
        val chapter = resolveNovelResumeChapter(novelChapters, null, bookStateOf(novel.novel.id)) ?: continue
        val target = NovelSeriesReadingTarget(
            novel = novel,
            chapter = chapter,
        )

        if (fallbackTarget == null) {
            fallbackTarget = target
        }

        if (novelChapters.any { !it.read }) {
            return target
        }
    }

    return fallbackTarget
}
