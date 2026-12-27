package eu.kanade.domain.items.chapter.interactor

import eu.kanade.domain.download.manga.interactor.DeleteChapterDownload
import eu.kanade.tachiyomi.ui.reader.setting.ReaderPreferences
import logcat.LogPriority
import tachiyomi.core.common.util.lang.withNonCancellableContext
import tachiyomi.core.common.util.system.logcat
import tachiyomi.data.achievement.handler.AchievementEventBus
import tachiyomi.domain.achievement.model.AchievementEvent
import tachiyomi.domain.achievement.repository.ActivityDataRepository
import tachiyomi.domain.download.service.DownloadPreferences
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.domain.entries.manga.model.MangaUpdate
import tachiyomi.domain.entries.manga.repository.MangaRepository
import tachiyomi.domain.history.manga.repository.MangaHistoryRepository
import tachiyomi.domain.items.chapter.model.Chapter
import tachiyomi.domain.items.chapter.model.ChapterUpdate
import tachiyomi.domain.items.chapter.repository.ChapterRepository
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

class SetReadStatus(
    private val downloadPreferences: DownloadPreferences,
    private val deleteDownload: DeleteChapterDownload,
    private val mangaRepository: MangaRepository,
    private val chapterRepository: ChapterRepository,
    private val eventBus: AchievementEventBus,
    private val activityDataRepository: ActivityDataRepository = Injekt.get(),
    private val readerPreferences: ReaderPreferences = Injekt.get(),
    private val mangaHistoryRepository: MangaHistoryRepository = Injekt.get(),
) {

    private val mapper = { chapter: Chapter, read: Boolean ->
        ChapterUpdate(
            read = read,
            lastPageRead = if (!read) 0 else null,
            id = chapter.id,
        )
    }

    suspend fun await(read: Boolean, vararg chapters: Chapter): Result = withNonCancellableContext {
        val chaptersToUpdate = chapters.filter {
            when (read) {
                true -> !it.read
                false -> it.read || it.lastPageRead > 0
            }
        }
        if (chaptersToUpdate.isEmpty()) {
            return@withNonCancellableContext Result.NoChapters
        }

        if (!read) {
            // Reset history BEFORE updating chapters so subscribers reacting to the chapter table
            // mutation observe the cleared history immediately instead of a stale resumeChapterId.
            chaptersToUpdate.groupBy { it.mangaId }.forEach { (mangaId, clearingChapters) ->
                val clearingIds = clearingChapters.mapTo(hashSetOf()) { it.id }
                val remainingChapters = chapterRepository.getChapterByMangaId(mangaId, applyScanlatorFilter = true)
                if (remainingChapters.none { it.id !in clearingIds && (it.read || it.lastPageRead > 0L) }) {
                    runCatching { mangaHistoryRepository.resetHistoryByMangaId(mangaId) }
                }
            }
        }

        try {
            chapterRepository.updateAllChapters(
                chaptersToUpdate.map { mapper(it, read) },
            )
        } catch (e: Exception) {
            logcat(LogPriority.ERROR, e)
            return@withNonCancellableContext Result.InternalError(e)
        }

        if (!read) {
            // РЕШ-8/A-M4: the webtoon long-page px cache lives outside the DB and takes priority
            // when a chapter is reopened; after mark-unread the reader used to resurrect the old
            // mid-chapter position. removeLongPageProgressForChapter had zero production callers.
            chaptersToUpdate.forEach { chapter ->
                readerPreferences.removeLongPageProgressForChapter(chapter.id)
            }
        }

        if (read && downloadPreferences.removeAfterMarkedAsRead().get()) {
            chaptersToUpdate
                .groupBy { it.mangaId }
                .forEach { (mangaId, chapters) ->
                    deleteDownload.awaitAll(
                        manga = mangaRepository.getMangaById(mangaId),
                        chapters = chapters.toTypedArray(),
                    )
                }
        }

        if (read) {
            runCatching {
                if (eu.kanade.domain.easteregg.aurora.AuroraNight.isVeilThin()) {
                    val manager = Injekt.get<eu.kanade.domain.easteregg.aurora.AuroraHeartManager>()
                    manager.registerNightAction()
                }
            }
            // Emit ChapterRead events for achievement tracking
            chaptersToUpdate.forEach { chapter ->
                eventBus.tryEmit(
                    AchievementEvent.ChapterRead(
                        mangaId = chapter.mangaId,
                        chapterNumber = chapter.chapterNumber.toInt(),
                    ),
                )
            }

            // Check for manga completion
            chaptersToUpdate.map { it.mangaId }.distinct().forEach { mangaId ->
                val allChapters = chapterRepository.getChapterByMangaId(mangaId, applyScanlatorFilter = true)
                if (allChapters.isNotEmpty() && allChapters.all { it.read }) {
                    val manga = mangaRepository.getMangaById(mangaId)
                    if (manga.completedAt == null) {
                        runCatching {
                            mangaRepository.updateManga(
                                MangaUpdate(
                                    id = mangaId,
                                    completedAt = System.currentTimeMillis(),
                                ),
                            )
                        }
                    }
                    eventBus.tryEmit(AchievementEvent.MangaCompleted(mangaId))
                }
            }

            // Record reading activity for stats
            chaptersToUpdate.forEach { chapter ->
                activityDataRepository.recordReading(
                    id = chapter.id,
                    chaptersCount = 1,
                    durationMs = 0L, // Duration is tracked separately
                )
            }
        }

        Result.Success
    }

    suspend fun await(mangaId: Long, read: Boolean): Result = withNonCancellableContext {
        await(
            read = read,
            chapters = chapterRepository
                .getChapterByMangaId(mangaId)
                .toTypedArray(),
        )
    }

    suspend fun await(manga: Manga, read: Boolean) =
        await(manga.id, read)

    sealed interface Result {
        data object Success : Result
        data object NoChapters : Result
        data class InternalError(val error: Throwable) : Result
    }
}
