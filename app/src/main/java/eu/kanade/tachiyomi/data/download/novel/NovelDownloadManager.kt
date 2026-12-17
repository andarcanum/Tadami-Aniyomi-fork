package eu.kanade.tachiyomi.data.download.novel

import android.app.Application
import com.hippo.unifile.UniFile
import eu.kanade.domain.items.novelchapter.model.toSNovelChapter
import eu.kanade.tachiyomi.util.storage.DiskUtil
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import logcat.LogPriority
import tachiyomi.core.common.storage.renameToOrCopy
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.entries.novel.model.Novel
import tachiyomi.domain.items.novelchapter.model.NovelChapter
import tachiyomi.domain.source.novel.service.NovelSourceManager
import tachiyomi.domain.storage.service.StorageManager
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.io.File
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.coroutineContext
import kotlin.system.measureTimeMillis

class NovelDownloadManager(
    private val application: Application? = runCatching { Injekt.get<Application>() }.getOrNull(),
    private val sourceManager: NovelSourceManager? = runCatching { Injekt.get<NovelSourceManager>() }.getOrNull(),
    private val storageManager: StorageManager? = runCatching { Injekt.get<StorageManager>() }.getOrNull(),
    private val downloadCache: NovelDownloadCache? = runCatching { Injekt.get<NovelDownloadCache>() }.getOrNull(),
    private val chapterFetchTimeoutMillis: Long = DEFAULT_CHAPTER_FETCH_TIMEOUT_MILLIS,
    internal val clock: () -> Long = System::currentTimeMillis,
    private val fetchChapterText: suspend (Novel, NovelChapter) -> String? = { novel, chapter ->
        sourceManager?.get(novel.source)?.getChapterText(chapter.toSNovelChapter())
    },
    private val imageStore: NovelChapterImageStore? = runCatching { Injekt.get<NovelChapterImageStore>() }.getOrNull(),
    private val chapterImageDownloader: NovelChapterImageDownloader? = null,
) {

    private val resolvedImageDownloader: NovelChapterImageDownloader? by lazy {
        chapterImageDownloader ?: imageStore?.let {
            NovelChapterImageDownloader(
                imageStore = it,
                sourceManager = sourceManager,
            )
        }
    }

    @Volatile
    private var cachedTotalCount: Int? = null

    @Volatile
    private var cachedTotalSize: Long? = null

    // Last known on-disk novel directory per novel id, remembered on write or found by scan.
    // Protects reads against READABLE directory-name drift (stub source name when the source
    // is not registered at read time, renamed novel title, etc.). See issue #143.
    private val resolvedNovelDirCache = ConcurrentHashMap<Long, UniFile>()

    // Negative scan cache: a failed full-tree scan (chapter not found anywhere) is remembered
    // per novel for a short TTL so repeated downloaded-state checks (library refresh, Updates
    // tab, entry screen) do not re-walk the whole downloads tree every time. The tree is
    // walked over SAF/DocumentFile, so each scan allocates heavily -- repeated misses on a
    // large library were an OOM driver on low-heap devices (crash log #bug 0.60).
    private val failedScanAt = ConcurrentHashMap<Long, Long>()

    private val scanCount = AtomicInteger(0)

    /** Number of full downloads-tree scans performed (test observability). */
    internal fun debugScanCount(): Int = scanCount.get()

    fun invalidateCache() {
        cachedTotalCount = null
        cachedTotalSize = null
        failedScanAt.clear()
    }

    private val legacyRootDir: File?
        get() = runCatching { application?.filesDir }.getOrNull()?.let { File(it, ROOT_DIR_NAME) }

    private val rootDir: UniFile?
        get() = storageManager?.getDownloadsDirectory()?.createDirectory(ROOT_DIR_NAME)

    fun getDownloadedChapterIds(
        novel: Novel,
        chapters: List<NovelChapter>,
    ): Set<Long> {
        return chapters.asSequence()
            .map { it.id }
            .filter { isChapterDownloaded(novel, it) }
            .toSet()
    }

    fun getDownloadedChapterIds(novel: Novel): Set<Long> {
        val chapterIds = mutableSetOf<Long>()
        scopedNovelDirectories(novel).forEach { dir ->
            dir.listFiles()?.forEach { file ->
                if (file.isFile && file.name?.endsWith(".html") == true) {
                    file.name?.substringBeforeLast(".html")?.toLongOrNull()?.let {
                        chapterIds.add(it)
                    }
                }
            }
        }
        legacyNovelDirectory(novel)?.listFiles()?.forEach { file ->
            if (file.isFile && file.name.endsWith(".html")) {
                file.name.substringBeforeLast(".html").toLongOrNull()?.let {
                    chapterIds.add(it)
                }
            }
        }
        return chapterIds
    }

    fun isChapterDownloaded(novel: Novel, chapterId: Long): Boolean {
        return resolveChapterFile(novel, chapterId)?.exists() == true ||
            legacyChapterFile(novel, chapterId)?.exists() == true
    }

    fun getDownloadCount(novel: Novel): Int {
        return scopedNovelDirectories(novel).sumOf(::calculateScopedDirectoryCount) +
            calculateLegacyDirectoryCount(legacyNovelDirectory(novel))
    }

    fun getDownloadCount(): Int {
        cachedTotalCount?.let { return it }
        val count = calculateScopedDirectoryCount(rootDir) + calculateLegacyDirectoryCount(legacyRootDir)
        cachedTotalCount = count
        return count
    }

    fun hasAnyDownloadedChapter(novel: Novel): Boolean {
        return getDownloadCount(novel) > 0
    }

    fun getDownloadSize(novel: Novel): Long {
        return scopedNovelDirectories(novel).sumOf(::calculateScopedDirectorySize) +
            calculateLegacyDirectorySize(legacyNovelDirectory(novel)) +
            (imageStore?.getNovelSize(novel.id) ?: 0L)
    }

    fun getDownloadSize(): Long {
        cachedTotalSize?.let { return it }
        val size = calculateScopedDirectorySize(rootDir) +
            calculateLegacyDirectorySize(legacyRootDir) +
            (imageStore?.getTotalSize() ?: 0L)
        cachedTotalSize = size
        return size
    }

    suspend fun downloadChapter(
        novel: Novel,
        chapter: NovelChapter,
        fetchTimeoutMillis: Long = chapterFetchTimeoutMillis,
    ): Boolean {
        var fetchElapsed = 0L
        val text = try {
            var fetchedText: String? = null
            fetchElapsed = measureTimeMillis {
                fetchedText = withTimeout(fetchTimeoutMillis) {
                    fetchChapterText(novel, chapter)
                }
            }
            fetchedText
        } catch (_: TimeoutCancellationException) {
            logcat(LogPriority.WARN) {
                "Novel download fetch timed out: novel=${novel.id}, chapter=${chapter.id}, timeoutMs=$fetchTimeoutMillis"
            }
            return false
        } ?: return false
        coroutineContext.ensureActive()
        val imageDownloader = resolvedImageDownloader
        if (imageDownloader == null) {
            logcat(LogPriority.WARN) {
                "Novel download has no NovelChapterImageDownloader (imageStore unavailable): " +
                    "novel=${novel.id}, chapter=${chapter.id}"
            }
        }
        val imageResult = imageDownloader?.downloadChapterImages(novel, chapter, text)
        if (imageResult != null && !imageResult.hasReadableText && imageResult.totalImages > 0 &&
            imageResult.downloadedImages == 0
        ) {
            logcat(LogPriority.WARN) {
                "Novel download failed: illustration-only chapter downloaded 0/${imageResult.totalImages} images: novel=${novel.id}, chapter=${chapter.id}"
            }
            return false
        }
        if (imageResult != null && imageResult.downloadedImages < imageResult.totalImages) {
            logcat(LogPriority.WARN) {
                "Novel download saved partial images (${imageResult.downloadedImages}/${imageResult.totalImages}): " +
                    "novel=${novel.id}, chapter=${chapter.id}"
            }
        }
        val novelDir = novelDirectory(novel, create = true) ?: run {
            imageStore?.deleteChapters(novel.id, setOf(chapter.id))
            return false
        }
        resolvedNovelDirCache[novel.id] = novelDir
        var writeElapsed = 0L
        writeElapsed = measureTimeMillis {
            val finalName = "${chapter.id}.html"
            val tempFile = novelDir.findFile("${chapter.id}.html.tmp")
                ?: novelDir.createFile("${chapter.id}.html.tmp")
                ?: run {
                    imageStore?.deleteChapters(novel.id, setOf(chapter.id))
                    throw IOException("Failed to create temp file for chapter=${chapter.id}")
                }
            try {
                tempFile.openOutputStream().use { output ->
                    output.bufferedWriter(Charsets.UTF_8).use { writer ->
                        writer.write(text)
                    }
                }
                novelDir.findFile(finalName)?.delete()
                tempFile.renameToOrCopy(finalName)
            } catch (e: Throwable) {
                tempFile.delete()
                imageStore?.deleteChapters(novel.id, setOf(chapter.id))
                throw e
            }
        }
        logcat(LogPriority.DEBUG) {
            "Novel download completed: novel=${novel.id}, chapter=${chapter.id}, fetchMs=$fetchElapsed, writeMs=$writeElapsed, chars=${text.length}, images=${imageResult?.downloadedImages ?: 0}/${imageResult?.totalImages ?: 0}"
        }
        invalidateCache()
        downloadCache?.onChaptersChanged(
            novel = novel,
            chapterIds = setOf(chapter.id),
            downloaded = true,
        )
        return true
    }

    suspend fun downloadChapters(novel: Novel, chapters: List<NovelChapter>): Set<Long> {
        val downloaded = mutableSetOf<Long>()
        chapters.forEach { chapter ->
            runCatching { downloadChapter(novel, chapter) }
                .onSuccess { success ->
                    if (success) downloaded += chapter.id
                }
        }
        return downloaded
    }

    fun deleteChapter(novel: Novel, chapterId: Long) {
        deleteChapters(novel, setOf(chapterId))
    }

    /**
     * Batch-deletes downloaded chapter files.
     *
     * Lists each candidate novel directory ONCE (READABLE / READABLE_LEGACY / STABLE_ID /
     * memoized drift dir, plus the legacy java File dir) instead of running a SAF findFile
     * (a full directory listing) per chapter — the per-chapter walk made deleting ~2000
     * chapters take tens of minutes and look like "nothing happens".
     *
     * A missing file is not an error: the id is still reconciled in the download cache so
     * externally-deleted chapters stop showing as downloaded. One failing delete() does not
     * abort the batch.
     *
     * @return number of chapter files actually deleted on disk.
     */
    fun deleteChapters(
        novel: Novel,
        chapterIds: Collection<Long>,
        onProgress: ((deleted: Int, total: Int) -> Unit)? = null,
    ): Int {
        if (chapterIds.isEmpty()) return 0
        val wanted = chapterIds.toSet()
        var targets = collectChapterFiles(novel, wanted)
        if (targets.isEmpty()) {
            // Directory-name drift: one full-tree scan memoizes the real directory, then the
            // cheap batch listing is repeated once. Bounded to a single tree walk per call.
            findChapterFileByScan(novel, wanted.first())
            targets = collectChapterFiles(novel, wanted)
        }
        val legacyDir = legacyNovelDirectory(novel)
        val legacyTargets = if (legacyDir?.exists() == true) {
            wanted.mapNotNull { id -> File(legacyDir, "$id.html").takeIf { it.isFile } }
        } else {
            emptyList()
        }
        val total = targets.size + legacyTargets.size
        var deleted = 0
        targets.forEach { file ->
            if (runCatching { file.delete() }.getOrDefault(false)) deleted++
            onProgress?.invoke(deleted, total)
        }
        legacyTargets.forEach { file ->
            if (runCatching { file.delete() }.getOrDefault(false)) deleted++
            onProgress?.invoke(deleted, total)
        }
        imageStore?.deleteChapters(novel.id, wanted)
        invalidateCache()
        cleanupDirectories(novel)
        downloadCache?.onChaptersChanged(novel = novel, chapterIds = wanted, downloaded = false)
        return deleted
    }

    private fun collectChapterFiles(novel: Novel, wanted: Set<Long>): List<UniFile> {
        if (wanted.isEmpty()) return emptyList()
        val result = mutableListOf<UniFile>()
        scopedNovelDirectories(novel).forEach { dir ->
            dir.listFiles()?.forEach { file ->
                if (!file.isFile) return@forEach
                val name = file.name ?: return@forEach
                if (!name.endsWith(".html")) return@forEach
                val id = name.substringBeforeLast(".html").toLongOrNull() ?: return@forEach
                if (id in wanted) result.add(file)
            }
        }
        return result
    }

    fun deleteNovel(novel: Novel) {
        NovelDownloadPath.entries.forEach { path ->
            // The legacy title-only directory can be shared by same-title novels of one source;
            // removing it wholesale would delete the other novel's chapters. It is cleaned
            // per-chapter by deleteChapter and removed by cleanupDirectories once empty.
            if (path == NovelDownloadPath.READABLE_LEGACY) return@forEach
            val scopedDir = novelDirectory(novel, path = path)
            if (scopedDir?.exists() == true) {
                scopedDir.delete()
            }
        }

        val legacyDir = legacyNovelDirectory(novel)
        if (legacyDir?.exists() == true) {
            legacyDir.deleteRecursively()
        }

        imageStore?.deleteNovel(novel.id)
        resolvedNovelDirCache.remove(novel.id)
        invalidateCache()
        cleanupDirectories(novel)
        downloadCache?.onNovelRemoved(novel)
    }

    fun pinChapterImagesForBook(novelId: Long, chapterIds: Collection<Long>) {
        imageStore?.pinChapterImagesForBook(novelId, chapterIds)
    }

    fun unpinBookImages(novelId: Long) {
        imageStore?.unpinBookImages(novelId)
        invalidateCache()
    }

    fun getDownloadedChapterText(novel: Novel, chapterId: Long): String? {
        resolveChapterFile(novel, chapterId)
            ?.takeIf { it.exists() }
            ?.let { file ->
                runCatching {
                    val inputStream = file.openInputStream()
                    inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                }.getOrNull()
            }
            ?.let { return it }

        val legacyFile = legacyChapterFile(novel, chapterId) ?: return null
        if (!legacyFile.exists()) return null
        return runCatching { legacyFile.readText(Charsets.UTF_8) }.getOrNull()
    }

    private fun chapterFile(
        novel: Novel,
        chapterId: Long,
        create: Boolean = false,
        path: NovelDownloadPath = NovelDownloadPath.READABLE,
    ): UniFile? {
        val novelDir = novelDirectory(novel, create = create, path = path) ?: return null
        val chapterName = "$chapterId.html"
        return if (create) {
            novelDir.findFile(chapterName) ?: novelDir.createFile(chapterName)
        } else {
            novelDir.findFile(chapterName)
        }
    }

    private fun resolveChapterFile(novel: Novel, chapterId: Long): UniFile? {
        chapterFile(novel, chapterId)?.let { return it }
        // Pre-unique-naming readable directory (title only): still holds downloads from before
        // the folder scheme gained the novel id suffix.
        chapterFile(novel, chapterId, path = NovelDownloadPath.READABLE_LEGACY)?.let { return it }
        val stableFile = chapterFile(novel, chapterId, path = NovelDownloadPath.STABLE_ID)
            ?: return findChapterFileByScan(novel, chapterId)
        val readableFile = chapterFile(novel, chapterId, create = true) ?: return stableFile
        return runCatching {
            stableFile.openInputStream().use { input ->
                readableFile.openOutputStream().use { output ->
                    input.copyTo(output)
                }
            }
            if (!stableFile.delete()) {
                logcat(LogPriority.WARN) {
                    "NovelDownloadManager: migrated chapter=$chapterId but could not remove legacy file"
                }
            }
            readableFile
        }.getOrElse { error ->
            // A partially copied READABLE file would shadow the intact STABLE file on the next
            // lookup (READABLE is checked first), so never leave the truncated copy behind.
            runCatching { readableFile.delete() }
            logcat(LogPriority.WARN, error) {
                "NovelDownloadManager: failed to migrate chapter=$chapterId to the readable dir"
            }
            stableFile
        }
    }

    private fun findChapterFile(novel: Novel, chapterId: Long): UniFile? {
        return chapterFile(novel, chapterId)
            ?: chapterFile(novel, chapterId, path = NovelDownloadPath.READABLE_LEGACY)
            ?: chapterFile(novel, chapterId, path = NovelDownloadPath.STABLE_ID)
            ?: findChapterFileByScan(novel, chapterId)
    }

    /**
     * Name-independent lookup: walks the downloads root
     * ("novels/<source dir>/<novel dir>/<chapterId>.html") looking for the chapter file.
     * Chapter ids are globally unique database ids, so the first match is guaranteed to
     * belong to this chapter even if the parent directory names have drifted (e.g. the
     * source was not registered at read time and getOrStub() produced a stub name, or the
     * novel title changed after the download). Only runs when the regular READABLE and
     * STABLE_ID lookups miss; the found directory is memoized per novel to avoid rescans.
     */
    private fun findChapterFileByScan(novel: Novel, chapterId: Long): UniFile? {
        val chapterName = "$chapterId.html"

        resolvedNovelDirCache[novel.id]?.let { cachedDir ->
            if (cachedDir.exists()) {
                cachedDir.findFile(chapterName)?.takeIf { it.isFile }?.let { return it }
            } else {
                resolvedNovelDirCache.remove(novel.id)
            }
        }

        // A recent full-tree scan already ended without this file; walking the whole SAF
        // tree again within the TTL would just repeat the same heavy IO + allocations.
        val lastFailedScan = failedScanAt[novel.id]
        if (lastFailedScan != null && clock() - lastFailedScan < FAILED_SCAN_TTL_MS) return null

        val baseDir = rootDir ?: return null
        scanCount.incrementAndGet()
        baseDir.listFiles()?.forEach { sourceDir ->
            if (!sourceDir.isDirectory) return@forEach
            sourceDir.listFiles()?.forEach { novelDir ->
                if (!novelDir.isDirectory) return@forEach
                val file = novelDir.findFile(chapterName)
                if (file != null && file.isFile) {
                    resolvedNovelDirCache[novel.id] = novelDir
                    failedScanAt.remove(novel.id)
                    return file
                }
            }
        }
        failedScanAt[novel.id] = clock()
        return null
    }

    private fun legacyChapterFile(novel: Novel, chapterId: Long): File? {
        return legacyNovelDirectory(novel)?.let { File(it, "$chapterId.html") }
    }

    private fun novelDirectory(
        novel: Novel,
        create: Boolean = false,
        path: NovelDownloadPath = NovelDownloadPath.READABLE,
    ): UniFile? {
        val baseDir = rootDir ?: return null
        val sourceDirName = getSourceDirName(novel, path)
        val novelDirName = getNovelDirName(novel, path)
        val sourceDir = if (create) {
            baseDir.createDirectory(sourceDirName)
        } else {
            baseDir.findFile(sourceDirName)
        } ?: return null
        return if (create) {
            sourceDir.createDirectory(novelDirName)
        } else {
            sourceDir.findFile(novelDirName)
        }
    }

    private fun cleanupDirectories(novel: Novel) {
        NovelDownloadPath.entries.forEach { path ->
            val baseDir = rootDir ?: return@forEach
            val sourceDirName = getSourceDirName(novel, path)
            val novelDirName = getNovelDirName(novel, path)
            val sourceDir = baseDir.findFile(sourceDirName)
            val novelDir = sourceDir?.findFile(novelDirName)
            if (novelDir != null && novelDir.isDirectory && novelDir.listFiles()?.isEmpty() == true) {
                novelDir.delete()
            }
            if (sourceDir != null && sourceDir.isDirectory && sourceDir.listFiles()?.isEmpty() == true) {
                sourceDir.delete()
            }
        }

        val legacyBaseDir = legacyRootDir ?: return
        val legacyNovelDir = legacyNovelDirectory(novel)
        if (legacyNovelDir?.exists() == true && legacyNovelDir.listFiles().isNullOrEmpty()) {
            legacyNovelDir.delete()
        }
        val legacySourceDir = File(legacyBaseDir, "${novel.source}")
        if (legacySourceDir.exists() && legacySourceDir.listFiles().isNullOrEmpty()) {
            legacySourceDir.delete()
        }
    }

    private fun scopedNovelDirectories(novel: Novel): List<UniFile> {
        val namedDirectories = NovelDownloadPath.entries
            .mapNotNull { path -> novelDirectory(novel, create = false, path = path) }
        val cachedDirectory = resolvedNovelDirCache[novel.id]?.takeIf { it.exists() }
        return (namedDirectories + listOfNotNull(cachedDirectory))
            .distinctBy { directory -> directory.filePath ?: directory.name }
    }

    private fun calculateScopedDirectoryCount(directory: UniFile?): Int {
        if (directory == null || !directory.exists()) return 0
        if (!directory.isDirectory) return 1
        return directory.listFiles()?.sumOf(::calculateScopedDirectoryCount) ?: 0
    }

    private fun calculateScopedDirectorySize(directory: UniFile?): Long {
        if (directory == null || !directory.exists()) return 0L
        if (!directory.isDirectory) return directory.length().takeIf { it > 0L } ?: 0L
        return directory.listFiles()?.sumOf(::calculateScopedDirectorySize) ?: 0L
    }

    private fun calculateLegacyDirectoryCount(directory: File?): Int {
        if (directory == null || !directory.exists()) return 0
        if (directory.isFile) return 1
        return directory.listFiles()?.sumOf(::calculateLegacyDirectoryCount) ?: 0
    }

    private fun calculateLegacyDirectorySize(directory: File?): Long {
        if (directory == null || !directory.exists()) return 0L
        if (directory.isFile) return directory.length()
        return directory.listFiles()?.sumOf(::calculateLegacyDirectorySize) ?: 0L
    }

    private fun getSourceDirName(novel: Novel, path: NovelDownloadPath): String {
        return when (path) {
            NovelDownloadPath.READABLE,
            NovelDownloadPath.READABLE_LEGACY,
            -> getReadableSourceDirName(novel)
            NovelDownloadPath.STABLE_ID -> DiskUtil.buildValidFilename(novel.source.toString())
        }
    }

    private fun getNovelDirName(novel: Novel, path: NovelDownloadPath): String {
        return when (path) {
            NovelDownloadPath.READABLE -> getReadableNovelDirName(novel)
            NovelDownloadPath.READABLE_LEGACY -> getReadableNovelDirNameLegacy(novel)
            NovelDownloadPath.STABLE_ID -> DiskUtil.buildValidFilename(novel.id.toString())
        }
    }

    private fun getReadableSourceDirName(novel: Novel): String {
        val source = sourceManager?.getOrStub(novel.source)
        // Use the stable, human-readable source name (e.g. "Novel Ninja").
        // NOTE: novel sources do NOT override toString(), so source.toString()
        // returns "ClassName@identityHashCode" (e.g. NovelConfigurableJsSource@19c96ed).
        // identityHashCode changes per instance/app restart, producing a *different*
        // folder name for the same extension every run -> reindex can't match existing
        // downloads and new duplicate folders get created. source.name is stable.
        val sourceName = source?.name?.ifBlank { null } ?: novel.source.toString()
        return DiskUtil.buildValidFilename(sourceName)
    }

    private fun getReadableNovelDirName(novel: Novel): String {
        val title = novel.title.ifBlank { novel.id.toString() }
        // Unique per novel id: two same-title novels of one source used to share the folder, and
        // deleteNovel on one of them wiped the other's chapters.
        return DiskUtil.buildValidFilename("$title [${novel.id}]")
    }

    private fun getReadableNovelDirNameLegacy(novel: Novel): String {
        val title = novel.title.ifBlank { novel.id.toString() }
        return DiskUtil.buildValidFilename(title)
    }

    private fun legacyNovelDirectory(novel: Novel): File? {
        val baseDir = legacyRootDir ?: return null
        return File(baseDir, "${novel.source}/${novel.id}")
    }

    private companion object {
        const val ROOT_DIR_NAME = "novels"
        const val DEFAULT_CHAPTER_FETCH_TIMEOUT_MILLIS = 30_000L

        // How long a failed full-tree scan result stays trusted before rescanning.
        const val FAILED_SCAN_TTL_MS = 60_000L
    }

    private enum class NovelDownloadPath {
        READABLE,
        READABLE_LEGACY,
        STABLE_ID,
    }
}
