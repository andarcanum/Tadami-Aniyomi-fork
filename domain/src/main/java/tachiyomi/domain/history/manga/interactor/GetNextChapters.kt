package tachiyomi.domain.history.manga.interactor

import tachiyomi.domain.entries.manga.interactor.GetManga
import tachiyomi.domain.history.manga.repository.MangaHistoryRepository
import tachiyomi.domain.items.chapter.interactor.GetChaptersByMangaId
import tachiyomi.domain.items.chapter.model.Chapter
import tachiyomi.domain.items.chapter.service.getChapterSort

class GetNextChapters(
    private val getChaptersByMangaId: GetChaptersByMangaId,
    private val getManga: GetManga,
    private val historyRepository: MangaHistoryRepository,
) {

    suspend fun await(onlyUnread: Boolean = true): List<Chapter> {
        val history = historyRepository.getLastMangaHistory() ?: return emptyList()
        return await(history.mangaId, history.chapterId, onlyUnread)
    }

    suspend fun await(mangaId: Long, onlyUnread: Boolean = true): List<Chapter> {
        val manga = getManga.await(mangaId) ?: return emptyList()
        val chapters = getChaptersByMangaId.await(mangaId, applyScanlatorFilter = true)
            .sortedWith(getChapterSort(manga, sortDescending = false))

        return if (onlyUnread) {
            chapters.filterNot { it.read }
        } else {
            chapters
        }
    }

    suspend fun await(mangaId: Long, fromChapterId: Long, onlyUnread: Boolean = true): List<Chapter> {
        // Resolve the anchor against the full sorted list first so a read `fromChapterId`
        // does not drop out and turn `indexOfFirst` into `-1` (rewinding to skipped chapter 1).
        val allChapters = await(mangaId, onlyUnread = false)
        val currChapterIndex = allChapters.indexOfFirst { it.id == fromChapterId }
        if (currChapterIndex < 0) {
            return if (onlyUnread) allChapters.filterNot { it.read } else allChapters
        }

        val fromChapter = allChapters[currChapterIndex]
        val tail = if (!fromChapter.read) {
            allChapters.subList(currChapterIndex, allChapters.size)
        } else {
            allChapters.subList(currChapterIndex + 1, allChapters.size)
        }
        return if (onlyUnread) tail.filterNot { it.read } else tail
    }
}
