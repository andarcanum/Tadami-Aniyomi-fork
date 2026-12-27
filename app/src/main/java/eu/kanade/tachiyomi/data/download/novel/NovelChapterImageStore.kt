package eu.kanade.tachiyomi.data.download.novel

import android.app.Application
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.io.File
import java.security.MessageDigest

data class StoredNovelChapterImage(
    val file: File,
    val mimeType: String,
)

/**
 * Persistent content-addressed store for illustrations belonging to downloaded novel chapters.
 *
 * Layout under [rootDir]:
 * - `blobs/<sha256>.img` — raw image bytes
 * - `blobs/<sha256>.meta` — UTF-8 MIME type
 * - `blobs/<sha256>.alias` — UTF-8 `<sha256>` target blob hash (1 hop, for `srcset`/`<picture>` variants)
 * - `chapters/<novelId>/<chapterId>.refs` — newline-separated `<sha256>` hashes referenced by that chapter
 * - `chapters/<novelId>/book.refs` — newline-separated `<sha256>` hashes pinned for a compiled book
 */
class NovelChapterImageStore internal constructor(
    private val rootDir: File,
) {
    constructor(application: Application) : this(File(application.filesDir, ROOT_DIR_NAME))

    private val blobsDir: File
        get() = File(rootDir, BLOBS_DIR_NAME)

    private val chaptersDir: File
        get() = File(rootDir, CHAPTERS_DIR_NAME)

    private val refsLock = Any()
    private val inFlightPins = mutableMapOf<String, Int>()

    fun canonicalizeUrl(url: String): String = canonicalizeImageUrl(url)

    fun hashForUrl(url: String): String {
        val canonical = canonicalizeUrl(url)
        val digest = MessageDigest.getInstance("SHA-256").digest(canonical.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { byte -> "%02x".format(byte) }
    }

    fun resolveStoredHashes(url: String): List<String>? {
        val trimmed = url.trim()
        if (trimmed.isEmpty()) return null
        val hash = hashForUrl(trimmed)
        val resolvedHash = resolveBlobHash(hash) ?: return null
        return if (resolvedHash == hash) listOf(hash) else listOf(resolvedHash, hash)
    }

    fun pinStoredHashes(url: String): List<String>? {
        val trimmed = url.trim()
        if (trimmed.isEmpty()) return null
        val hash = hashForUrl(trimmed)
        synchronized(refsLock) {
            val resolvedHash = resolveBlobHash(hash) ?: return null
            val hashes = if (resolvedHash == hash) listOf(hash) else listOf(resolvedHash, hash)
            hashes.forEach { h ->
                inFlightPins[h] = (inFlightPins[h] ?: 0) + 1
            }
            return hashes
        }
    }

    fun findByUrl(url: String): StoredNovelChapterImage? {
        val trimmed = url.trim()
        if (trimmed.isEmpty()) return null
        val hash = hashForUrl(trimmed)
        val resolvedHash = resolveBlobHash(hash) ?: return null
        val blobFile = blobFile(resolvedHash)
        val mimeType = runCatching {
            metaFile(resolvedHash).takeIf { it.isFile }?.readText(Charsets.UTF_8)?.trim()
        }.getOrNull()
            ?.takeIf { it.isNotBlank() }
            ?: DEFAULT_MIME_TYPE
        return StoredNovelChapterImage(file = blobFile, mimeType = mimeType)
    }

    fun hasUrl(url: String): Boolean = findByUrl(url) != null

    fun putImage(url: String, bytes: ByteArray, mimeType: String): String? {
        if (bytes.isEmpty()) return null
        val trimmed = url.trim()
        if (trimmed.isEmpty()) return null
        val hash = hashForUrl(trimmed)
        val normalizedMime = mimeType.substringBefore(';').trim().ifBlank { DEFAULT_MIME_TYPE }
        // Write metadata before the blob so concurrent readers never observe .img without .meta.
        writeTextAtomically(metaFile(hash), normalizedMime)
        writeBytesAtomically(blobFile(hash), bytes)
        aliasFile(hash).delete()
        return hash
    }

    fun putAlias(aliasUrl: String, targetHash: String): String? {
        val trimmed = aliasUrl.trim()
        val cleanTarget = targetHash.trim()
        if (trimmed.isEmpty() || cleanTarget.isEmpty()) return null
        val aliasHash = hashForUrl(trimmed)
        if (aliasHash == cleanTarget) return aliasHash
        val existingBlob = blobFile(aliasHash)
        if (existingBlob.isFile && existingBlob.length() > 0L && !isCorruptedTextBlob(existingBlob)) {
            return aliasHash
        }
        writeTextAtomically(aliasFile(aliasHash), cleanTarget)
        return aliasHash
    }

    fun pinInFlight(hash: String) {
        if (hash.isBlank()) return
        synchronized(refsLock) {
            inFlightPins[hash] = (inFlightPins[hash] ?: 0) + 1
        }
    }

    fun unpinInFlight(hashes: Collection<String>) {
        if (hashes.isEmpty()) return
        synchronized(refsLock) {
            hashes.forEach { hash ->
                val count = (inFlightPins[hash] ?: 0) - 1
                if (count <= 0) {
                    inFlightPins.remove(hash)
                } else {
                    inFlightPins[hash] = count
                }
            }
        }
    }

    fun replaceChapterRefs(novelId: Long, chapterId: Long, hashes: Set<String>) {
        val normalizedHashes = hashes.map { it.trim() }.filter { it.isNotEmpty() }.toSet()
        synchronized(refsLock) {
            val refsFile = chapterRefsFile(novelId, chapterId)
            if (!refsFile.exists() && normalizedHashes.isEmpty()) return
            val oldHashes = readRefsFile(refsFile)
            if (normalizedHashes.isEmpty()) {
                refsFile.delete()
                cleanupEmptyNovelRefsDir(novelId)
            } else {
                writeTextAtomically(refsFile, normalizedHashes.joinToString("\n"))
            }
            val removed = oldHashes - normalizedHashes
            if (removed.isNotEmpty()) {
                pruneUnreferencedBlobsLocked(removed)
            }
        }
    }

    fun deleteChapters(novelId: Long, chapterIds: Collection<Long>) {
        if (chapterIds.isEmpty()) return
        synchronized(refsLock) {
            val removedHashes = mutableSetOf<String>()
            chapterIds.forEach { chapterId ->
                val refsFile = chapterRefsFile(novelId, chapterId)
                if (refsFile.exists()) {
                    removedHashes += readRefsFile(refsFile)
                    refsFile.delete()
                }
            }
            cleanupEmptyNovelRefsDir(novelId)
            if (removedHashes.isNotEmpty()) {
                pruneUnreferencedBlobsLocked(removedHashes)
            }
        }
    }

    fun deleteNovel(novelId: Long) {
        synchronized(refsLock) {
            val novelDir = novelRefsDir(novelId)
            if (!novelDir.exists()) return
            val removedHashes = mutableSetOf<String>()
            novelDir.listFiles()?.forEach { file ->
                if (file.isFile && file.name != BOOK_REFS_FILE_NAME && file.name.endsWith(REFS_EXTENSION)) {
                    removedHashes += readRefsFile(file)
                    file.delete()
                }
            }
            cleanupEmptyNovelRefsDir(novelId)
            if (removedHashes.isNotEmpty()) {
                pruneUnreferencedBlobsLocked(removedHashes)
            }
        }
    }

    fun pinChapterImagesForBook(novelId: Long, chapterIds: Collection<Long>) {
        if (chapterIds.isEmpty()) return
        synchronized(refsLock) {
            val bookFile = bookRefsFile(novelId)
            val pinned = readRefsFile(bookFile).toMutableSet()
            var added = false
            chapterIds.forEach { chapterId ->
                val chapterHashes = readRefsFile(chapterRefsFile(novelId, chapterId))
                if (chapterHashes.isNotEmpty()) {
                    pinned += chapterHashes
                    added = true
                }
            }
            if (added || (bookFile.exists() && pinned.isNotEmpty())) {
                writeTextAtomically(bookFile, pinned.joinToString("\n"))
            }
        }
    }

    fun unpinBookImages(novelId: Long) {
        synchronized(refsLock) {
            val bookFile = bookRefsFile(novelId)
            if (!bookFile.exists()) return
            val removedHashes = readRefsFile(bookFile)
            bookFile.delete()
            cleanupEmptyNovelRefsDir(novelId)
            if (removedHashes.isNotEmpty()) {
                pruneUnreferencedBlobsLocked(removedHashes)
            }
        }
    }

    fun getNovelSize(novelId: Long): Long {
        synchronized(refsLock) {
            val novelDir = novelRefsDir(novelId)
            if (!novelDir.exists()) return 0L
            val hashes = mutableSetOf<String>()
            novelDir.listFiles()?.forEach { file ->
                if (file.isFile && file.name.endsWith(REFS_EXTENSION)) {
                    hashes += readRefsFile(file)
                }
            }
            return hashes.sumOf { hash ->
                blobFile(hash).takeIf { it.isFile }?.length()?.coerceAtLeast(0L) ?: 0L
            }
        }
    }

    fun getTotalSize(): Long {
        val dir = blobsDir
        if (!dir.exists()) return 0L
        return dir.listFiles()
            ?.asSequence()
            ?.filter { it.isFile && it.name.endsWith(IMG_EXTENSION) }
            ?.sumOf { it.length().coerceAtLeast(0L) }
            ?: 0L
    }

    private fun blobFile(hash: String): File = File(blobsDir, "$hash$IMG_EXTENSION")

    private fun metaFile(hash: String): File = File(blobsDir, "$hash$META_EXTENSION")

    private fun aliasFile(hash: String): File = File(blobsDir, "$hash$ALIAS_EXTENSION")

    private fun readAliasTarget(hash: String): String? {
        val alias = aliasFile(hash)
        if (!alias.isFile) return null
        return runCatching { alias.readText(Charsets.UTF_8).trim() }
            .getOrNull()
            ?.takeIf { it.isNotEmpty() && it != hash }
    }

    private fun resolveBlobHash(hash: String): String? {
        val directBlob = blobFile(hash)
        if (directBlob.isFile && directBlob.length() > 0L) {
            if (isCorruptedTextBlob(directBlob)) {
                directBlob.delete()
                metaFile(hash).delete()
                return null
            }
            return hash
        }
        val alias = aliasFile(hash)
        if (!alias.isFile) return null
        val targetHash = runCatching { alias.readText(Charsets.UTF_8).trim() }.getOrNull()
        if (targetHash.isNullOrEmpty() || targetHash == hash) {
            alias.delete()
            return null
        }
        val targetBlob = blobFile(targetHash)
        if (!targetBlob.isFile || targetBlob.length() <= 0L) {
            alias.delete()
            return null
        }
        if (isCorruptedTextBlob(targetBlob)) {
            targetBlob.delete()
            metaFile(targetHash).delete()
            alias.delete()
            return null
        }
        return targetHash
    }

    private fun novelRefsDir(novelId: Long): File = File(chaptersDir, novelId.toString())

    private fun chapterRefsFile(novelId: Long, chapterId: Long): File =
        File(novelRefsDir(novelId), "$chapterId$REFS_EXTENSION")

    private fun bookRefsFile(novelId: Long): File = File(novelRefsDir(novelId), BOOK_REFS_FILE_NAME)

    private fun readRefsFile(file: File): Set<String> {
        if (!file.isFile) return emptySet()
        return runCatching {
            file.readLines(Charsets.UTF_8)
                .asSequence()
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .toSet()
        }.getOrDefault(emptySet())
    }

    private fun cleanupEmptyNovelRefsDir(novelId: Long) {
        val novelDir = novelRefsDir(novelId)
        if (novelDir.isDirectory && novelDir.listFiles().isNullOrEmpty()) {
            novelDir.delete()
        }
    }

    private fun pruneUnreferencedBlobsLocked(candidates: Set<String>) {
        if (candidates.isEmpty()) return
        val referenced = collectAllReferencedHashesLocked()
        val extraTargets = mutableSetOf<String>()
        candidates.forEach { hash ->
            if (hash !in referenced) {
                readAliasTarget(hash)?.let { extraTargets += it }
                blobFile(hash).delete()
                metaFile(hash).delete()
                aliasFile(hash).delete()
            }
        }
        extraTargets.forEach { target ->
            if (target !in referenced && target !in candidates) {
                blobFile(target).delete()
                metaFile(target).delete()
            }
        }
    }

    private fun collectAllReferencedHashesLocked(): Set<String> {
        val referenced = mutableSetOf<String>()
        referenced += inFlightPins.keys
        val root = chaptersDir
        if (root.exists()) {
            root.listFiles()?.forEach { novelDir ->
                if (!novelDir.isDirectory) return@forEach
                novelDir.listFiles()?.forEach { refsFile ->
                    if (refsFile.isFile && refsFile.name.endsWith(REFS_EXTENSION)) {
                        referenced += readRefsFile(refsFile)
                    }
                }
            }
        }
        val directSnapshot = referenced.toList()
        directSnapshot.forEach { hash ->
            readAliasTarget(hash)?.let { referenced += it }
        }
        return referenced
    }

    private fun writeBytesAtomically(target: File, bytes: ByteArray) {
        val parent = target.parentFile
        parent?.mkdirs()
        val temp = File.createTempFile("${target.name}.", ".tmp", parent)
        try {
            temp.writeBytes(bytes)
            if (!temp.renameTo(target)) {
                temp.copyTo(target, overwrite = true)
                temp.delete()
            }
        } catch (e: Throwable) {
            temp.delete()
            throw e
        }
    }

    private fun writeTextAtomically(target: File, text: String) {
        writeBytesAtomically(target, text.toByteArray(Charsets.UTF_8))
    }

    private fun isCorruptedTextBlob(file: File): Boolean {
        val prefix = runCatching {
            val buffer = ByteArray(512)
            val read = file.inputStream().use { it.read(buffer) }
            if (read <= 0) return true
            String(buffer, 0, read, Charsets.UTF_8)
                .removePrefix("\uFEFF")
                .trimStart()
                .lowercase(java.util.Locale.US)
        }.getOrNull() ?: return false
        if (prefix.startsWith("<svg") ||
            prefix.contains("<!doctype svg") ||
            (prefix.startsWith("<?xml") && prefix.contains("<svg"))
        ) {
            return false
        }
        return prefix.startsWith("<!doctype") ||
            prefix.startsWith("<html") ||
            prefix.startsWith("<?xml") ||
            prefix.startsWith("{") ||
            prefix.startsWith("[")
    }

    companion object {
        private const val ROOT_DIR_NAME = "novel_chapter_images"
        private const val BLOBS_DIR_NAME = "blobs"
        private const val CHAPTERS_DIR_NAME = "chapters"
        private const val IMG_EXTENSION = ".img"
        private const val META_EXTENSION = ".meta"
        private const val ALIAS_EXTENSION = ".alias"
        private const val REFS_EXTENSION = ".refs"
        private const val BOOK_REFS_FILE_NAME = "book.refs"
        private const val DEFAULT_MIME_TYPE = "image/*"

        internal fun canonicalizeImageUrl(url: String): String {
            val trimmed = url.trim()
            if (trimmed.isEmpty()) return ""
            val isHttp = trimmed.startsWith("http://", ignoreCase = true) ||
                trimmed.startsWith("https://", ignoreCase = true)
            if (!isHttp) return trimmed
            return trimmed.toHttpUrlOrNull()
                ?.newBuilder()
                ?.fragment(null)
                ?.build()
                ?.toString()
                ?: trimmed
        }
    }
}
