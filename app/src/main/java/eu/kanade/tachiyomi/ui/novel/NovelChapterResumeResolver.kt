package eu.kanade.tachiyomi.ui.novel

import tachiyomi.domain.book.novel.model.NovelBookState
import tachiyomi.domain.items.novelchapter.model.NovelChapter
import tachiyomi.domain.progress.model.BookAnchor
import tachiyomi.domain.progress.model.HistoryAnchor
import tachiyomi.domain.progress.model.ProgressUnit
import tachiyomi.domain.progress.model.ResolveMediaProgress
import tachiyomi.domain.progress.model.canonicalReadingOrderComparator

internal val novelReadingOrderComparator: Comparator<NovelChapter> =
    canonicalReadingOrderComparator(
        numberSelector = { it.chapterNumber },
        sourceOrderSelector = { it.sourceOrder },
        idSelector = { it.id },
    )

internal fun List<NovelChapter>.sortedByNovelReadingOrder(): List<NovelChapter> {
    return sortedWith(novelReadingOrderComparator)
}

internal fun resolveNovelResumeChapter(
    chapters: List<NovelChapter>,
    fromChapterId: Long? = null,
): NovelChapter? = resolveNovelResumeChapter(chapters, fromChapterId, bookState = null)

/**
 * Resolves the chapter a "continue reading" action should open.
 *
 * When the title is read as a compiled book, the reading position lives in [NovelBookState] as a
 * whole-book character offset and the chapter column only carries the encoded book location. The
 * per-chapter heuristics below cannot read either, so the book's [NovelBookState.lastChapterId] wins
 * and the reader opens the book exactly there. Titles without a book fall back to the per-chapter
 * logic.
 */
internal fun resolveNovelResumeChapter(
    chapters: List<NovelChapter>,
    fromChapterId: Long?,
    bookState: NovelBookState?,
): NovelChapter? {
    val sortedChapters = chapters.sortedByNovelReadingOrder()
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
        bookAnchor = bookState?.let {
            BookAnchor(
                enabled = it.enabled,
                lastChapterId = it.lastChapterId,
                charOffset = it.charOffset,
                totalChars = it.totalChars,
            )
        },
    )
    val targetId = summary.activeItem?.itemId ?: return null
    return sortedChapters.firstOrNull { it.id == targetId }
}
