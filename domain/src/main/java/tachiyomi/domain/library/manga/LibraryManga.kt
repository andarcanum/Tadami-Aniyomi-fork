package tachiyomi.domain.library.manga

import tachiyomi.domain.entries.manga.model.Manga

data class LibraryManga(
    val manga: Manga,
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
) {
    val id: Long = manga.id
    val pinned: Boolean = manga.pinned

    val unreadCount
        get() = totalChapters - readCount

    val hasBookmarks
        get() = bookmarkCount > 0

    val hasStarted: Boolean
        get() = readCount > 0 || inProgressCount > 0 || lastRead > 0

    val activeChapterNumber: Double?
        get() = lastReadChapterNumber?.takeIf { !lastReadChapterRead && it.isFinite() && it >= 0.0 }
}
