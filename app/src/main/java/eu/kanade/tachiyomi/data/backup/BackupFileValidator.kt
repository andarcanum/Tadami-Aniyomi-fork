package eu.kanade.tachiyomi.data.backup

import android.content.Context
import android.net.Uri
import eu.kanade.tachiyomi.data.backup.lnreader.LNReaderBackup
import eu.kanade.tachiyomi.data.track.TrackerManager
import tachiyomi.domain.source.anime.service.AnimeSourceManager
import tachiyomi.domain.source.manga.service.MangaSourceManager
import tachiyomi.domain.source.novel.service.NovelSourceManager
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.io.BufferedInputStream
import java.io.InputStream
import java.util.zip.GZIPInputStream

class BackupFileValidator(
    private val context: Context,
    private val animeSourceManager: AnimeSourceManager = Injekt.get(),
    private val mangaSourceManager: MangaSourceManager = Injekt.get(),
    private val novelSourceManager: NovelSourceManager = Injekt.get(),
    private val trackerManager: TrackerManager = Injekt.get(),
) {

    /**
     * Checks for critical backup file data.
     *
     * @param policy import rules chosen by the user; affects how entries are split.
     * @param expected when set, the content the caller believes the file holds. Used right after
     * writing a backup to prove nothing was lost or truncated on the way to storage.
     * @return Missing sources/trackers plus a content summary for preview UI.
     */
    fun validate(
        uri: Uri,
        policy: BackupImportPolicy = BackupImportPolicy.Default,
        expected: BackupContentSummary? = null,
    ): Results {
        val isLNReader = try {
            context.contentResolver.openInputStream(uri)!!.use { rawStream ->
                openPayloadStream(rawStream).use { payloadStream ->
                    val isLn = isLNReaderPayload(payloadStream)
                    if (isLn) {
                        true
                    } else {
                        return StreamingBackupValidator.validateProtobufStream(
                            input = payloadStream,
                            policy = policy,
                            expected = expected,
                            mangaSourceManager = mangaSourceManager,
                            animeSourceManager = animeSourceManager,
                            novelSourceManager = novelSourceManager,
                            trackerManager = trackerManager,
                        )
                    }
                }
            }
        } catch (e: IllegalStateException) {
            throw e
        } catch (e: Exception) {
            throw IllegalStateException(e)
        }

        if (isLNReader) {
            return validateViaFullDecode(uri, policy, expected)
        }

        error("Unreachable")
    }

    internal fun validateStream(
        input: InputStream,
        policy: BackupImportPolicy = BackupImportPolicy.Default,
        expected: BackupContentSummary? = null,
    ): Results {
        return try {
            openPayloadStream(input).use { payloadStream ->
                if (isLNReaderPayload(payloadStream)) {
                    val bytes = payloadStream.readBytes()
                    val decoded = BackupDecoder(
                        context = context,
                        mangaSourceManager = mangaSourceManager,
                        novelSourceManager = novelSourceManager,
                        animeSourceManager = animeSourceManager,
                    ).decodeBytes(bytes, policy)
                    resultsFromDecoded(decoded, expected)
                } else {
                    StreamingBackupValidator.validateProtobufStream(
                        input = payloadStream,
                        policy = policy,
                        expected = expected,
                        mangaSourceManager = mangaSourceManager,
                        animeSourceManager = animeSourceManager,
                        novelSourceManager = novelSourceManager,
                        trackerManager = trackerManager,
                    )
                }
            }
        } catch (e: IllegalStateException) {
            throw e
        } catch (e: Exception) {
            throw IllegalStateException(e)
        }
    }

    private fun validateViaFullDecode(
        uri: Uri,
        policy: BackupImportPolicy,
        expected: BackupContentSummary?,
    ): Results {
        val decoded = try {
            BackupDecoder(
                context = context,
                mangaSourceManager = mangaSourceManager,
                novelSourceManager = novelSourceManager,
                animeSourceManager = animeSourceManager,
            ).decodeDetailed(uri, policy)
        } catch (e: Exception) {
            throw IllegalStateException(e)
        }
        return resultsFromDecoded(decoded, expected)
    }

    private fun resultsFromDecoded(
        decoded: DecodedBackup,
        expected: BackupContentSummary?,
    ): Results {
        if (expected != null) {
            val actual = decoded.backup.contentSummary()
            check(actual == expected) {
                "Backup content mismatch: expected $expected but the stored file contains $actual"
            }
        }
        val backup = decoded.backup

        val sources = backup.backupSources.associate { it.sourceId to it.name }
        val animeSources = backup.backupAnimeSources.associate { it.sourceId to it.name }
        val novelSources = backup.backupNovelSources.associate { it.sourceId to it.name }
        val missingSources = sources
            .filter { mangaSourceManager.get(it.key) == null }
            .values.map {
                val id = it.toLongOrNull()
                if (id == null) {
                    it
                } else {
                    mangaSourceManager.getOrStub(id).toString()
                }
            }
            .distinct()
            .sorted() +
            animeSources
                .filter { animeSourceManager.get(it.key) == null }
                .values.map {
                    val id = it.toLongOrNull()
                    if (id == null) {
                        it
                    } else {
                        animeSourceManager.getOrStub(id).toString()
                    }
                }
                .distinct()
                .sorted() +
            novelSources
                .filter { novelSourceManager.get(it.key) == null }
                .values.map {
                    val id = it.toLongOrNull()
                    if (id == null) {
                        it
                    } else {
                        novelSourceManager.getOrStub(id).toString()
                    }
                }
                .distinct()
                .sorted()

        val animeTrackers = backup.backupAnime
            .flatMap { it.tracking }
            .map { it.syncId }
        val mangaTrackers = backup.backupManga
            .flatMap { it.tracking }
            .map { it.syncId }
        val trackers = (animeTrackers + mangaTrackers).distinct()
        val missingTrackers = trackers
            .mapNotNull { trackerManager.get(it.toLong()) }
            .filter { !it.isLoggedIn }
            .map { it.name }
            .sorted()

        return Results(
            missingSources = missingSources,
            missingTrackers = missingTrackers,
            inspection = BackupInspection.of(decoded),
        )
    }

    private fun openPayloadStream(rawStream: InputStream): BufferedInputStream {
        val buffered = BufferedInputStream(rawStream, STREAM_BUFFER_SIZE)
        buffered.mark(4)
        val b0 = buffered.read()
        val b1 = buffered.read()
        buffered.reset()
        return if (b0 == 0x1F && b1 == 0x8B) {
            BufferedInputStream(GZIPInputStream(buffered, STREAM_BUFFER_SIZE), STREAM_BUFFER_SIZE)
        } else {
            buffered
        }
    }

    private fun isLNReaderPayload(payloadStream: BufferedInputStream): Boolean {
        payloadStream.mark(LNREADER_PEEK_BYTES)
        val probe = ByteArray(LNREADER_PEEK_BYTES)
        val read = payloadStream.read(probe)
        payloadStream.reset()
        if (read <= 0) return false
        val header = if (read == probe.size) probe else probe.copyOf(read)
        return LNReaderBackup.isLNReaderContainer(header)
    }

    data class Results(
        val missingSources: List<String>,
        val missingTrackers: List<String>,
        val inspection: BackupInspection,
    )

    private companion object {
        const val STREAM_BUFFER_SIZE = 64 * 1024
        const val LNREADER_PEEK_BYTES = 64
    }
}
