package eu.kanade.tachiyomi.data.backup.restore.restorers

import eu.kanade.domain.entries.manga.interactor.UpdateManga
import eu.kanade.tachiyomi.data.backup.models.BackupCategory
import eu.kanade.tachiyomi.data.backup.models.BackupChapter
import eu.kanade.tachiyomi.data.backup.models.BackupHistory
import eu.kanade.tachiyomi.data.backup.models.BackupManga
import eu.kanade.tachiyomi.data.backup.models.BackupTracking
import eu.kanade.tachiyomi.data.backup.restore.resolveRestoredText
import tachiyomi.data.handlers.manga.MangaDatabaseHandler
import tachiyomi.domain.category.manga.interactor.GetMangaCategories
import tachiyomi.domain.discovery.model.DiscoveryMediaType
import tachiyomi.domain.discovery.service.DiscoveryMutationFence
import tachiyomi.domain.entries.manga.interactor.GetMangaByUrlAndSourceId
import tachiyomi.domain.entries.manga.interactor.MangaFetchInterval
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.domain.items.chapter.interactor.GetChaptersByMangaId
import tachiyomi.domain.items.chapter.model.Chapter
import tachiyomi.domain.track.manga.interactor.GetMangaTracks
import tachiyomi.domain.track.manga.interactor.InsertMangaTrack
import tachiyomi.domain.track.manga.model.MangaTrack
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.time.ZonedDateTime
import java.util.Date
import kotlin.math.max

class MangaRestorer(
    private val handler: MangaDatabaseHandler = Injekt.get(),
    private val getCategories: GetMangaCategories = Injekt.get(),
    private val getMangaByUrlAndSourceId: GetMangaByUrlAndSourceId = Injekt.get(),
    private val getChaptersByMangaId: GetChaptersByMangaId = Injekt.get(),
    private val updateManga: UpdateManga = Injekt.get(),
    private val getTracks: GetMangaTracks = Injekt.get(),
    private val insertTrack: InsertMangaTrack = Injekt.get(),
    fetchInterval: MangaFetchInterval = Injekt.get(),
) {

    private var now = ZonedDateTime.now()
    private var currentFetchWindow = fetchInterval.getWindow(now)

    init {
        now = ZonedDateTime.now()
        currentFetchWindow = fetchInterval.getWindow(now)
    }

    suspend fun sortByNew(backupMangas: List<BackupManga>): List<BackupManga> {
        val urlsBySource = handler.awaitList { db -> db.mangasQueries.getAllMangaSourceAndUrl() }
            .groupBy({ it.source }, { it.url })

        return backupMangas
            .sortedWith(
                compareBy<BackupManga> { it.url in urlsBySource[it.source].orEmpty() }
                    .then(compareByDescending { it.lastModifiedAt }),
            )
    }

    suspend fun restore(
        backupManga: BackupManga,
        backupCategories: List<BackupCategory>,
    ) {
        val restoredManga = DiscoveryMutationFence.withMutation(DiscoveryMediaType.MANGA) {
            handler.await(inTransaction = true) { db ->
                val dbManga = findExistingManga(backupManga)
                val manga = backupManga.getMangaImpl()
                val restoredManga = if (dbManga == null) {
                    restoreNewManga(manga)
                } else {
                    restoreExistingManga(backupManga, manga, dbManga)
                }

                restoreMangaDetails(
                    manga = restoredManga,
                    chapters = backupManga.chapters,
                    categories = backupManga.categories,
                    backupCategories = backupCategories,
                    history = backupManga.history,
                    tracks = backupManga.tracking,
                    excludedScanlators = backupManga.excludedScanlators,
                )
            }
        }
        updateManga.awaitUpdateFetchInterval(restoredManga, now, currentFetchWindow)
    }

    private suspend fun findExistingManga(backupManga: BackupManga): Manga? {
        return getMangaByUrlAndSourceId.await(backupManga.url, backupManga.source)
    }

    private suspend fun restoreExistingManga(backupManga: BackupManga, manga: Manga, dbManga: Manga): Manga {
        val notes = resolveRestoredText(backupManga.notes, manga.version, dbManga.notes, dbManga.version)
        return if (manga.version > dbManga.version) {
            updateManga(
                dbManga.copyFrom(manga)
                    .copy(id = dbManga.id, notes = notes)
                    .markForSourceReinit(),
            )
        } else {
            updateManga(
                manga.copyFrom(dbManga)
                    .copy(id = dbManga.id, notes = notes)
                    .markForSourceReinit(),
            )
        }
    }

    private fun Manga.copyFrom(newer: Manga): Manga {
        val rating = if (newer.rating >= 0f) newer.rating else rating
        return this.copy(
            favorite = this.favorite || newer.favorite,
            pinned = this.pinned || newer.pinned,
            author = newer.author,
            artist = newer.artist,
            description = newer.description,
            genre = newer.genre,
            rating = rating,
            thumbnailUrl = newer.thumbnailUrl,
            status = newer.status,
            initialized = this.initialized || newer.initialized,
            version = newer.version,
            customTitle = newer.customTitle ?: this.customTitle,
            customArtist = newer.customArtist ?: this.customArtist,
            customAuthor = newer.customAuthor ?: this.customAuthor,
            customDescription = newer.customDescription ?: this.customDescription,
            customGenre = newer.customGenre ?: this.customGenre,
            customStatus = newer.customStatus ?: this.customStatus,
            completedAt = newer.completedAt ?: this.completedAt,
        )
    }

    private suspend fun updateManga(manga: Manga): Manga {
        handler.await(true) { db ->
            db.mangasQueries.update(
                source = manga.source,
                url = manga.url,
                artist = manga.artist,
                author = manga.author,
                description = manga.description,
                notes = manga.notes,
                genre = manga.genre,
                title = manga.title,
                status = manga.status,
                rating = manga.rating.toDouble(),
                thumbnailUrl = manga.thumbnailUrl,
                favorite = manga.favorite,
                pinned = manga.pinned,
                lastUpdate = manga.lastUpdate,
                nextUpdate = null,
                calculateInterval = null,
                initialized = manga.initialized,
                viewer = manga.viewerFlags,
                chapterFlags = manga.chapterFlags,
                coverLastModified = manga.coverLastModified,
                dateAdded = manga.dateAdded,
                mangaId = manga.id,
                updateStrategy = manga.updateStrategy,
                version = manga.version,
                isSyncing = 1,
                completedAt = manga.completedAt,
            )
            db.mangasQueries.updateMetadata(
                customTitle = manga.customTitle,
                customArtist = manga.customArtist,
                customAuthor = manga.customAuthor,
                customDescription = manga.customDescription,
                customGenre = manga.customGenre,
                customStatus = manga.customStatus,
                mangaId = manga.id,
            )
        }
        return manga
    }

    private suspend fun restoreNewManga(
        manga: Manga,
    ): Manga {
        val restoredManga = manga.markForSourceReinit()
        return restoredManga.copy(
            id = insertManga(restoredManga),
            version = manga.version,
        )
    }

    private fun Manga.markForSourceReinit(): Manga {
        return copy(initialized = false)
    }

    private suspend fun restoreChapters(manga: Manga, backupChapters: List<BackupChapter>) {
        val dbChaptersByUrl = getChaptersByMangaId.await(manga.id)
            .associateBy { it.url }

        val (existingChapters, newChapters) = backupChapters
            .mapNotNull {
                val chapter = it.toChapterImpl().copy(mangaId = manga.id)

                val dbChapter = dbChaptersByUrl[chapter.url]
                    ?: // New chapter
                    return@mapNotNull chapter

                if (chapter.forComparison() == dbChapter.forComparison()) {
                    // Same state; skip
                    return@mapNotNull null
                }

                // Update to an existing chapter
                var updatedChapter = chapter
                    .copyFrom(dbChapter)
                    .copy(
                        id = dbChapter.id,
                        bookmark = chapter.bookmark || dbChapter.bookmark,
                    )
                if (dbChapter.read && !updatedChapter.read) {
                    updatedChapter = updatedChapter.copy(
                        read = true,
                        lastPageRead = dbChapter.lastPageRead,
                    )
                } else if (updatedChapter.lastPageRead == 0L && dbChapter.lastPageRead != 0L) {
                    updatedChapter = updatedChapter.copy(
                        lastPageRead = dbChapter.lastPageRead,
                    )
                }
                updatedChapter
            }
            .partition { it.id > 0 }

        insertNewChapters(newChapters)
        updateExistingChapters(existingChapters)
    }

    private fun Chapter.forComparison() =
        this.copy(id = 0L, mangaId = 0L, dateFetch = 0L, dateUpload = 0L, lastModifiedAt = 0L, version = 0L)

    private suspend fun insertNewChapters(chapters: List<Chapter>) {
        handler.await(true) { db ->
            chapters.forEach { chapter ->
                db.chaptersQueries.insert(
                    chapter.mangaId,
                    chapter.url,
                    chapter.name,
                    chapter.scanlator,
                    chapter.read,
                    chapter.bookmark,
                    chapter.lastPageRead,
                    chapter.chapterNumber,
                    chapter.sourceOrder,
                    chapter.dateFetch,
                    chapter.dateUpload,
                    chapter.version,
                    chapter.memo,
                )
            }
        }
    }

    private suspend fun updateExistingChapters(chapters: List<Chapter>) {
        handler.await(true) { db ->
            chapters.forEach { chapter ->
                db.chaptersQueries.update(
                    mangaId = null,
                    url = null,
                    name = null,
                    scanlator = null,
                    read = chapter.read,
                    bookmark = chapter.bookmark,
                    lastPageRead = chapter.lastPageRead,
                    chapterNumber = null,
                    sourceOrder = null,
                    dateFetch = null,
                    dateUpload = null,
                    chapterId = chapter.id,
                    version = chapter.version,
                    isSyncing = 0,
                )
            }
        }
    }

    /**
     * Inserts manga and returns id
     *
     * @return id of [Manga], null if not found
     */
    private suspend fun insertManga(manga: Manga): Long {
        return handler.await(true) { db ->
            db.mangasQueries.insert(
                source = manga.source,
                url = manga.url,
                artist = manga.artist,
                author = manga.author,
                description = manga.description,
                notes = manga.notes,
                genre = manga.genre,
                title = manga.title,
                status = manga.status,
                rating = manga.rating.toDouble(),
                thumbnailUrl = manga.thumbnailUrl,
                favorite = manga.favorite,
                pinned = manga.pinned,
                lastUpdate = manga.lastUpdate,
                nextUpdate = 0L,
                calculateInterval = 0L,
                initialized = manga.initialized,
                viewerFlags = manga.viewerFlags,
                chapterFlags = manga.chapterFlags,
                coverLastModified = manga.coverLastModified,
                dateAdded = manga.dateAdded,
                updateStrategy = manga.updateStrategy,
                version = manga.version,
                memo = manga.memo,
                completedAt = manga.completedAt,
            )
            val mangaId = db.mangasQueries.selectLastInsertedRowId().executeAsOne()
            db.mangasQueries.updateMetadata(
                customTitle = manga.customTitle,
                customArtist = manga.customArtist,
                customAuthor = manga.customAuthor,
                customDescription = manga.customDescription,
                customGenre = manga.customGenre,
                customStatus = manga.customStatus,
                mangaId = mangaId,
            )
            mangaId
        }
    }

    private suspend fun restoreMangaDetails(
        manga: Manga,
        chapters: List<BackupChapter>,
        categories: List<Long>,
        backupCategories: List<BackupCategory>,
        history: List<BackupHistory>,
        tracks: List<BackupTracking>,
        excludedScanlators: List<String>,
    ): Manga {
        restoreCategories(manga, categories, backupCategories)
        restoreChapters(manga, chapters)
        restoreTracking(manga, tracks)
        restoreHistory(manga.id, history)
        restoreExcludedScanlators(manga, excludedScanlators)
        return manga
    }

    /**
     * Restores the categories a manga is in.
     *
     * @param manga the manga whose categories have to be restored.
     * @param categories the categories to restore.
     */
    private suspend fun restoreCategories(
        manga: Manga,
        categories: List<Long>,
        backupCategories: List<BackupCategory>,
    ) {
        val dbCategories = getCategories.await()
        val dbCategoriesByName = dbCategories.associateBy { it.name }

        val backupCategoriesByOrder = backupCategories.associateBy { it.order }

        val mangaCategoriesToUpdate = categories.mapNotNull { backupCategoryOrder ->
            backupCategoriesByOrder[backupCategoryOrder]?.let { backupCategory ->
                dbCategoriesByName[backupCategory.name]?.let { dbCategory ->
                    Pair(manga.id, dbCategory.id)
                }
            }
        }

        if (mangaCategoriesToUpdate.isNotEmpty()) {
            handler.await(true) { db ->
                db.mangas_categoriesQueries.deleteMangaCategoryByMangaId(manga.id)
                mangaCategoriesToUpdate.forEach { (mangaId, categoryId) ->
                    db.mangas_categoriesQueries.insert(mangaId, categoryId)
                }
            }
        }
    }

    private suspend fun restoreHistory(mangaId: Long, backupHistory: List<BackupHistory>) {
        // E-L: both lookups were scoped by the GLOBAL chapter URL only - identical chapter URLs
        // across different manga (typical for Local or one source) merged readAt/readDuration
        // into a foreign manga's history row. The scoped chapter query existed but was unused.
        val toUpdate = backupHistory.mapNotNull { history ->
            val dbHistory = handler.awaitOneOrNull { db ->
                db.historyQueries.getHistoryByChapterUrlAndMangaId(history.url, mangaId)
            }
            val item = history.getHistoryImpl()

            if (dbHistory == null) {
                val chapter = handler.awaitOneOrNull { db ->
                    db.chaptersQueries.getChapterByUrlAndMangaId(history.url, mangaId)
                }
                return@mapNotNull if (chapter == null) {
                    // Chapter doesn't exist; skip
                    null
                } else {
                    // New history entry
                    item.copy(chapterId = chapter._id)
                }
            }

            // Update history entry
            item.copy(
                id = dbHistory._id,
                chapterId = dbHistory.chapter_id,
                readAt = max(item.readAt?.time ?: 0L, dbHistory.last_read?.time ?: 0L)
                    .takeIf { it > 0L }
                    ?.let { Date(it) },
                readDuration = max(item.readDuration, dbHistory.time_read) - dbHistory.time_read,
            )
        }

        if (toUpdate.isNotEmpty()) {
            handler.await(true) { db ->
                toUpdate.forEach {
                    db.historyQueries.upsert(
                        it.chapterId,
                        it.readAt,
                        it.readDuration,
                    )
                }
            }
        }
    }

    private suspend fun restoreTracking(manga: Manga, backupTracks: List<BackupTracking>) {
        val dbTrackByTrackerId = getTracks.await(manga.id).associateBy { it.trackerId }

        val (existingTracks, newTracks) = backupTracks
            .mapNotNull {
                val track = it.getTrackImpl()
                val dbTrack = dbTrackByTrackerId[track.trackerId]
                    ?: // New track
                    return@mapNotNull track.copy(
                        id = 0, // Let DB assign new ID
                        mangaId = manga.id,
                    )

                if (track.forComparison() == dbTrack.forComparison()) {
                    // Same state; skip
                    return@mapNotNull null
                }

                // Update to an existing track
                dbTrack.copy(
                    remoteId = track.remoteId,
                    libraryId = track.libraryId,
                    lastChapterRead = max(dbTrack.lastChapterRead, track.lastChapterRead),
                )
            }
            .partition { it.id > 0 }

        if (newTracks.isNotEmpty()) {
            insertTrack.awaitAll(newTracks)
        }
        if (existingTracks.isNotEmpty()) {
            handler.await(true) { db ->
                existingTracks.forEach { track ->
                    db.manga_syncQueries.update(
                        track.mangaId,
                        track.trackerId,
                        track.remoteId,
                        track.libraryId,
                        track.title,
                        track.lastChapterRead,
                        track.totalChapters,
                        track.status,
                        track.score,
                        track.remoteUrl,
                        track.startDate,
                        track.finishDate,
                        track.private,
                        track.id,
                    )
                }
            }
        }
    }

    private fun MangaTrack.forComparison() = this.copy(id = 0L, mangaId = 0L)

    /**
     * Restores the excluded scanlators for the manga.
     *
     * @param manga the manga whose excluded scanlators have to be restored.
     * @param excludedScanlators the excluded scanlators to restore.
     */
    private suspend fun restoreExcludedScanlators(manga: Manga, excludedScanlators: List<String>) {
        if (excludedScanlators.isEmpty()) return
        val existingExcludedScanlators = handler.awaitList { db ->
            db.excluded_scanlatorsQueries.getExcludedScanlatorsByMangaId(manga.id)
        }
        val toInsert = excludedScanlators.filter { it !in existingExcludedScanlators }
        if (toInsert.isNotEmpty()) {
            handler.await { db ->
                toInsert.forEach {
                    db.excluded_scanlatorsQueries.insert(manga.id, it)
                }
            }
        }
    }
}
