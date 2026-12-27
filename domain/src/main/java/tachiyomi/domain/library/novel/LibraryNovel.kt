package tachiyomi.domain.library.novel

import tachiyomi.domain.entries.novel.model.Novel

data class LibraryNovel(
    val novel: Novel,
    val category: Long,
    val totalChapters: Long,
    val readCount: Long,
    val bookmarkCount: Long,
    val latestUpload: Long,
    val chapterFetchedAt: Long,
    val lastRead: Long,
    val inProgressCount: Long = 0L,
    val lastReadChapterId: Long? = null,
    val lastReadChapterNumber: Double? = null,
    val lastReadChapterRead: Boolean = false,
    val lastReadChapterLastPage: Long = 0L,
    val bookEnabled: Boolean = false,
    val bookCharOffset: Long = 0L,
    val bookTotalChars: Long = 0L,
    val bookChapterId: Long? = null,
    val bookChapterNumber: Double? = null,
) {
    val id: Long = novel.id
    val pinned: Boolean = novel.pinned

    val unreadCount
        get() = totalChapters - readCount

    val hasBookmarks
        get() = bookmarkCount > 0

    val bookProgressFraction: Float?
        get() = if (bookEnabled && bookTotalChars > 0L) {
            (bookCharOffset.toFloat() / bookTotalChars.toFloat()).coerceIn(0f, 1f)
        } else {
            null
        }

    val hasStarted: Boolean
        get() = readCount > 0 || inProgressCount > 0 || lastRead > 0 || (bookEnabled && bookCharOffset > 0L)

    val activeChapterNumber: Double?
        get() = when {
            bookEnabled -> bookChapterNumber?.takeIf { it.isFinite() && it >= 0.0 }
                ?: lastReadChapterNumber?.takeIf { !lastReadChapterRead && it.isFinite() && it >= 0.0 }
            else -> lastReadChapterNumber?.takeIf { !lastReadChapterRead && it.isFinite() && it >= 0.0 }
        }
}
