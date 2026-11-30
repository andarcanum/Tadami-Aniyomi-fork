package eu.kanade.tachiyomi.data.backup

import eu.kanade.tachiyomi.data.backup.models.TadamiMediaType
import eu.kanade.tachiyomi.data.backup.models.TadamiSisterManifest
import eu.kanade.tachiyomi.data.track.TrackerManager
import kotlinx.serialization.SerializationException
import kotlinx.serialization.protobuf.ProtoBuf
import tachiyomi.domain.source.anime.service.AnimeSourceManager
import tachiyomi.domain.source.manga.service.MangaSourceManager
import tachiyomi.domain.source.novel.service.NovelSourceManager
import java.io.EOFException
import java.io.InputStream

/**
 * Single-pass wire-level protobuf validator for backup preview UI.
 *
 * Reads only top-level field presence/counts and the lightweight metadata needed for
 * [BackupFileValidator.Results] (source IDs/names, tracker sync IDs, entry (source, url) keys,
 * and [TadamiSisterManifest]). Heavy payloads such as `backupExtensions` (embedded APKs),
 * chapters, episodes, history, and preferences are skipped straight on the stream with zero
 * heap allocation.
 */
internal object StreamingBackupValidator {

    private const val MAX_MANIFEST_BYTES = 16 * 1024 * 1024
    private const val MAX_METADATA_STRING_BYTES = 64 * 1024
    private const val SKIP_BUFFER_SIZE = 16 * 1024

    internal data class MangaEntryMeta(
        val source: Long = 0L,
        val url: String = "",
        val trackerSyncIds: List<Int> = emptyList(),
    )

    internal data class SourceMeta(
        val name: String = "",
        val sourceId: Long = 0L,
    )

    internal data class ValidationScan(
        val payloadScan: BackupDetector.PayloadScan,
        val field1Entries: List<MangaEntryMeta>,
        val anime501TrackerSyncIds: List<Int>,
        val anime3TrackerSyncIds: List<Int>,
        val sources101: List<SourceMeta>,
        val sources103: List<SourceMeta>,
        val sources111: List<SourceMeta>,
        val sources503: List<SourceMeta>,
        val sources510: List<SourceMeta>,
    )

    fun validateProtobufStream(
        input: InputStream,
        policy: BackupImportPolicy,
        expected: BackupContentSummary?,
        mangaSourceManager: MangaSourceManager,
        animeSourceManager: AnimeSourceManager,
        novelSourceManager: NovelSourceManager,
        trackerManager: TrackerManager,
    ): BackupFileValidator.Results {
        val scan = scanProtobufStream(input)
        return buildResults(
            scan = scan,
            policy = policy,
            expected = expected,
            mangaSourceManager = mangaSourceManager,
            animeSourceManager = animeSourceManager,
            novelSourceManager = novelSourceManager,
            trackerManager = trackerManager,
        )
    }

    internal fun scanProtobufStream(input: InputStream): ValidationScan {
        val reader = ProtoStreamReader(input)
        val payloadScan = BackupDetector.PayloadScan()
        val field1Entries = mutableListOf<MangaEntryMeta>()
        val anime501TrackerSyncIds = mutableListOf<Int>()
        val anime3TrackerSyncIds = mutableListOf<Int>()
        val sources101 = mutableListOf<SourceMeta>()
        val sources103 = mutableListOf<SourceMeta>()
        val sources111 = mutableListOf<SourceMeta>()
        val sources503 = mutableListOf<SourceMeta>()
        val sources510 = mutableListOf<SourceMeta>()

        while (true) {
            val tag = reader.readVarintOrEof() ?: break
            val fieldNumber = (tag ushr 3).toInt()
            val wireType = (tag and 0x7L).toInt()
            if (fieldNumber == 0) {
                throw SerializationException("Invalid protobuf field number 0")
            }
            payloadScan.record(fieldNumber)

            when {
                fieldNumber == 500 && wireType == 0 -> {
                    payloadScan.isLegacyVarint = reader.readVarint() != 0L
                }
                fieldNumber == 1 && wireType == 2 -> {
                    val length = reader.readLength()
                    field1Entries += readMangaEntryMeta(reader, length)
                }
                fieldNumber == 501 && wireType == 2 -> {
                    val length = reader.readLength()
                    readEntryTrackers(reader, length, anime501TrackerSyncIds)
                }
                fieldNumber == 3 && wireType == 2 -> {
                    val length = reader.readLength()
                    readEntryTrackers(reader, length, anime3TrackerSyncIds)
                }
                fieldNumber == 101 && wireType == 2 -> {
                    sources101 += readSourceMeta(reader, reader.readLength())
                }
                fieldNumber == 103 && wireType == 2 -> {
                    sources103 += readSourceMeta(reader, reader.readLength())
                }
                fieldNumber == 111 && wireType == 2 -> {
                    sources111 += readSourceMeta(reader, reader.readLength())
                }
                fieldNumber == 503 && wireType == 2 -> {
                    sources503 += readSourceMeta(reader, reader.readLength())
                }
                fieldNumber == 510 && wireType == 2 -> {
                    sources510 += readSourceMeta(reader, reader.readLength())
                }
                fieldNumber == TadamiSisterManifest.PROTO_FIELD && wireType == 2 -> {
                    val length = reader.readLength()
                    payloadScan.manifestPayload = reader.readBytes(length, MAX_MANIFEST_BYTES)
                }
                else -> reader.skipField(wireType)
            }
        }

        return ValidationScan(
            payloadScan = payloadScan,
            field1Entries = field1Entries,
            anime501TrackerSyncIds = anime501TrackerSyncIds,
            anime3TrackerSyncIds = anime3TrackerSyncIds,
            sources101 = sources101,
            sources103 = sources103,
            sources111 = sources111,
            sources503 = sources503,
            sources510 = sources510,
        )
    }

    internal fun buildResults(
        scan: ValidationScan,
        policy: BackupImportPolicy,
        expected: BackupContentSummary?,
        mangaSourceManager: MangaSourceManager,
        animeSourceManager: AnimeSourceManager,
        novelSourceManager: NovelSourceManager,
        trackerManager: TrackerManager,
    ): BackupFileValidator.Results {
        val origin = BackupDetector.originFromScan(scan.payloadScan)
        val fields = scan.payloadScan.fields
        val counts = scan.payloadScan.counts

        var mangaCount = scan.field1Entries.size
        var animeCount = 0
        var novelCount = 0
        var categoriesCount = 0
        var ambiguousSourceIds = 0

        var activeMangaSources: List<SourceMeta> = scan.sources101
        var activeAnimeSources: List<SourceMeta> = emptyList()
        var activeNovelSources: List<SourceMeta> = emptyList()
        val activeTrackerIds = LinkedHashSet<Int>()

        when (origin) {
            BackupOrigin.TADAMI -> {
                val mergeLegacy = scan.payloadScan.sawLegacyMediaField
                val nativeAnime = counts[501] ?: 0
                val legacyAnime = if (mergeLegacy) (counts[3] ?: 0) else 0
                val useLegacyAnime = nativeAnime == 0 && legacyAnime > 0
                animeCount = if (nativeAnime > 0) nativeAnime else legacyAnime

                val nativeNovel = counts[508] ?: 0
                val legacyNovel = if (mergeLegacy) (counts[5] ?: 0) else 0
                novelCount = if (nativeNovel > 0) nativeNovel else legacyNovel

                val animeCatCount = (counts[502] ?: 0).let {
                    if (it > 0 || !mergeLegacy) it else (counts[4] ?: 0)
                }
                val novelCatCount = (counts[509] ?: 0).let {
                    if (it > 0 || !mergeLegacy) it else (counts[6] ?: 0)
                }
                categoriesCount = (counts[2] ?: 0) + animeCatCount + novelCatCount

                activeAnimeSources = if (scan.sources503.isNotEmpty() || !mergeLegacy) {
                    scan.sources503
                } else {
                    scan.sources103
                }
                activeNovelSources = if (scan.sources510.isNotEmpty() || !mergeLegacy) {
                    scan.sources510
                } else {
                    scan.sources111
                }

                scan.field1Entries.forEach { activeTrackerIds.addAll(it.trackerSyncIds) }
                activeTrackerIds.addAll(
                    if (useLegacyAnime) scan.anime3TrackerSyncIds else scan.anime501TrackerSyncIds,
                )
            }

            BackupOrigin.LEGACY_ANIYOMI -> {
                animeCount = counts[3] ?: 0
                novelCount = counts[5] ?: 0
                categoriesCount = (counts[2] ?: 0) + (counts[4] ?: 0) + (counts[6] ?: 0)
                activeAnimeSources = scan.sources103
                activeNovelSources = scan.sources111
                scan.field1Entries.forEach { activeTrackerIds.addAll(it.trackerSyncIds) }
                activeTrackerIds.addAll(scan.anime3TrackerSyncIds)
            }

            BackupOrigin.TADAMI_SISTER -> {
                val manifest = scan.payloadScan.manifestPayload?.let { bytes ->
                    try {
                        ProtoBuf.decodeFromByteArray(TadamiSisterManifest.serializer(), bytes)
                    } catch (_: Exception) {
                        null
                    }
                }
                val hints = manifest?.takeIf { it.isValid }?.hintsByKey().orEmpty()

                val routedNovelSourceIds = LinkedHashSet<Long>()
                val routedAnimeSourceIds = LinkedHashSet<Long>()
                var routedMangas = 0
                var routedNovels = 0
                var routedAnimes = counts[501] ?: 0
                activeTrackerIds.addAll(scan.anime501TrackerSyncIds)

                scan.field1Entries.forEach { entry ->
                    when (hints[entry.source to entry.url]) {
                        TadamiMediaType.NOVEL -> {
                            routedNovels++
                            routedNovelSourceIds += entry.source
                        }
                        TadamiMediaType.ANIME -> {
                            routedAnimes++
                            routedAnimeSourceIds += entry.source
                            activeTrackerIds.addAll(entry.trackerSyncIds)
                        }
                        TadamiMediaType.MANGA -> {
                            routedMangas++
                            activeTrackerIds.addAll(entry.trackerSyncIds)
                        }
                        null -> {
                            routedMangas++
                            ambiguousSourceIds++
                            activeTrackerIds.addAll(entry.trackerSyncIds)
                        }
                    }
                }

                mangaCount = routedMangas
                novelCount = routedNovels
                animeCount = routedAnimes
                val baseCategories = counts[2] ?: 0
                val animeCategories = (counts[502] ?: 0).let {
                    if (it == 0 && routedAnimes > 0) baseCategories else it
                }
                val novelCategories = if (routedNovels > 0) baseCategories else 0
                categoriesCount = baseCategories + animeCategories + novelCategories

                val sourceNameById = scan.sources101.associate { it.sourceId to it.name }
                activeNovelSources = routedNovelSourceIds.map { id ->
                    SourceMeta(name = sourceNameById[id].orEmpty(), sourceId = id)
                }
                activeAnimeSources = scan.sources503 + routedAnimeSourceIds.map { id ->
                    SourceMeta(name = sourceNameById[id].orEmpty(), sourceId = id)
                }
            }

            BackupOrigin.MIHON,
            BackupOrigin.TACHIYOMI_SY,
            BackupOrigin.KOMIKKU,
            -> {
                val baseCategories = counts[2] ?: 0
                val animeCategories = counts[502] ?: 0
                animeCount = counts[501] ?: 0
                activeTrackerIds.addAll(scan.anime501TrackerSyncIds)

                if (policy.legacySisterFallback) {
                    val routedNovelSourceIds = LinkedHashSet<Long>()
                    var routedMangas = 0
                    var routedNovels = 0
                    scan.field1Entries.forEach { entry ->
                        val isNovel = novelSourceManager.get(entry.source) != null
                        val isManga = mangaSourceManager.get(entry.source) != null
                        val isAnime = animeSourceManager.get(entry.source) != null
                        when {
                            isNovel && !isManga && !isAnime -> {
                                routedNovels++
                                routedNovelSourceIds += entry.source
                            }
                            isNovel -> {
                                routedMangas++
                                ambiguousSourceIds++
                                activeTrackerIds.addAll(entry.trackerSyncIds)
                            }
                            else -> {
                                routedMangas++
                                activeTrackerIds.addAll(entry.trackerSyncIds)
                            }
                        }
                    }
                    mangaCount = routedMangas
                    novelCount = routedNovels
                    val novelCategories = if (routedNovels > 0) baseCategories else 0
                    val effectiveAnimeCategories =
                        if (animeCategories == 0 && animeCount > 0) baseCategories else animeCategories
                    categoriesCount = baseCategories + novelCategories + effectiveAnimeCategories
                    val sourceNameById = scan.sources101.associate { it.sourceId to it.name }
                    activeNovelSources = routedNovelSourceIds.map { id ->
                        SourceMeta(name = sourceNameById[id].orEmpty(), sourceId = id)
                    }
                    activeAnimeSources = scan.sources503
                } else {
                    categoriesCount = baseCategories + animeCategories
                    scan.field1Entries.forEach { activeTrackerIds.addAll(it.trackerSyncIds) }
                    ambiguousSourceIds = scan.field1Entries
                        .map { it.source }
                        .distinct()
                        .count {
                            novelSourceManager.get(it) != null || animeSourceManager.get(it) != null
                        }
                    activeAnimeSources = scan.sources503
                }
            }

            BackupOrigin.LNREADER -> {
                error("LNReader containers must be handled by full decode fallback")
            }
        }

        if (expected != null) {
            val actual = BackupContentSummary(
                mangaCount = mangaCount,
                animeCount = animeCount,
                novelCount = novelCount,
                categoriesCount = categoriesCount,
            )
            check(actual == expected) {
                "Backup content mismatch: expected $expected but the stored file contains $actual"
            }
        }

        val inspection = buildInspection(
            origin = origin,
            fields = fields,
            sawLegacyMediaField = scan.payloadScan.sawLegacyMediaField,
            mangaCount = mangaCount,
            animeCount = animeCount,
            novelCount = novelCount,
            categoriesCount = categoriesCount,
            ambiguousSourceIds = ambiguousSourceIds,
        )

        val missingSources = computeMissingSources(
            mangaSources = activeMangaSources,
            animeSources = activeAnimeSources,
            novelSources = activeNovelSources,
            mangaSourceManager = mangaSourceManager,
            animeSourceManager = animeSourceManager,
            novelSourceManager = novelSourceManager,
        )

        val missingTrackers = activeTrackerIds
            .mapNotNull { trackerManager.get(it.toLong()) }
            .filter { !it.isLoggedIn }
            .map { it.name }
            .sorted()

        return BackupFileValidator.Results(
            missingSources = missingSources,
            missingTrackers = missingTrackers,
            inspection = inspection,
        )
    }

    private fun buildInspection(
        origin: BackupOrigin,
        fields: Set<Int>,
        sawLegacyMediaField: Boolean,
        mangaCount: Int,
        animeCount: Int,
        novelCount: Int,
        categoriesCount: Int,
        ambiguousSourceIds: Int,
    ): BackupInspection {
        val hasAppSettings = 104 in fields
        val hasSourceSettings = 105 in fields
        return when (origin) {
            BackupOrigin.TADAMI -> BackupInspection(
                origin = origin,
                mangaCount = mangaCount,
                animeCount = animeCount,
                novelCount = novelCount,
                categoriesCount = categoriesCount,
                hasAppSettings = hasAppSettings,
                hasSourceSettings = hasSourceSettings,
                hasExtensions = (504 in fields) || (sawLegacyMediaField && 106 in fields),
                hasAchievements = (600 in fields) || (603 in fields),
                hasExtensionRepos = (106 in fields) ||
                    (505 in fields) ||
                    (507 in fields) ||
                    (650 in fields) ||
                    (651 in fields) ||
                    (652 in fields) ||
                    (sawLegacyMediaField && ((107 in fields) || (108 in fields) || (110 in fields))),
                hasDiscoveryData = (624 in fields) ||
                    (625 in fields) ||
                    (627 in fields) ||
                    (630 in fields) ||
                    (631 in fields),
                hasReelsData = (623 in fields) || (626 in fields),
                hasCustomButtons = (506 in fields) || (sawLegacyMediaField && 109 in fields),
                hasFeeds = 622 in fields,
                hasTranslationConfig = 629 in fields,
                ambiguousSourceIds = ambiguousSourceIds,
            )

            BackupOrigin.LEGACY_ANIYOMI -> BackupInspection(
                origin = origin,
                mangaCount = mangaCount,
                animeCount = animeCount,
                novelCount = novelCount,
                categoriesCount = categoriesCount,
                hasAppSettings = hasAppSettings,
                hasSourceSettings = hasSourceSettings,
                hasExtensions = 106 in fields,
                hasAchievements = (600 in fields) || (603 in fields),
                hasExtensionRepos = (107 in fields) ||
                    (108 in fields) ||
                    (110 in fields) ||
                    (650 in fields) ||
                    (651 in fields) ||
                    (652 in fields),
                hasCustomButtons = 109 in fields,
                ambiguousSourceIds = ambiguousSourceIds,
            )

            BackupOrigin.TADAMI_SISTER,
            BackupOrigin.MIHON,
            BackupOrigin.TACHIYOMI_SY,
            BackupOrigin.KOMIKKU,
            -> BackupInspection(
                origin = origin,
                mangaCount = mangaCount,
                animeCount = animeCount,
                novelCount = novelCount,
                categoriesCount = categoriesCount,
                hasAppSettings = hasAppSettings,
                hasSourceSettings = hasSourceSettings,
                hasExtensions = false,
                hasAchievements = false,
                hasExtensionRepos = 106 in fields,
                ambiguousSourceIds = ambiguousSourceIds,
            )

            BackupOrigin.LNREADER -> error("LNReader does not use protobuf inspection")
        }
    }

    private fun computeMissingSources(
        mangaSources: List<SourceMeta>,
        animeSources: List<SourceMeta>,
        novelSources: List<SourceMeta>,
        mangaSourceManager: MangaSourceManager,
        animeSourceManager: AnimeSourceManager,
        novelSourceManager: NovelSourceManager,
    ): List<String> {
        val missingManga = mangaSources
            .associate { it.sourceId to it.name }
            .filter { mangaSourceManager.get(it.key) == null }
            .values.map { name ->
                val id = name.toLongOrNull()
                if (id == null) name else mangaSourceManager.getOrStub(id).toString()
            }
            .distinct()
            .sorted()

        val missingAnime = animeSources
            .associate { it.sourceId to it.name }
            .filter { animeSourceManager.get(it.key) == null }
            .values.map { name ->
                val id = name.toLongOrNull()
                if (id == null) name else animeSourceManager.getOrStub(id).toString()
            }
            .distinct()
            .sorted()

        val missingNovel = novelSources
            .associate { it.sourceId to it.name }
            .filter { novelSourceManager.get(it.key) == null }
            .values.map { name ->
                val id = name.toLongOrNull()
                if (id == null) name else novelSourceManager.getOrStub(id).toString()
            }
            .distinct()
            .sorted()

        return missingManga + missingAnime + missingNovel
    }

    private fun readMangaEntryMeta(reader: ProtoStreamReader, length: Int): MangaEntryMeta {
        var source = 0L
        var url = ""
        var trackers: MutableList<Int>? = null
        val endOffset = reader.bytesRead + length
        reader.forEachFieldUntil(endOffset) { field, wire ->
            when {
                field == 1 && wire == 0 -> source = reader.readVarint()
                field == 2 && wire == 2 -> {
                    val strLen = reader.readLength()
                    url = reader.readString(strLen, MAX_METADATA_STRING_BYTES)
                }
                field == 18 && wire == 2 -> {
                    val syncId = readTrackerSyncId(reader, reader.readLength())
                    if (syncId != null) {
                        val list = trackers ?: mutableListOf<Int>().also { trackers = it }
                        list += syncId
                    }
                }
                else -> reader.skipField(wire)
            }
        }
        return MangaEntryMeta(
            source = source,
            url = url,
            trackerSyncIds = trackers ?: emptyList(),
        )
    }

    private fun readEntryTrackers(
        reader: ProtoStreamReader,
        length: Int,
        outSyncIds: MutableList<Int>,
    ) {
        val endOffset = reader.bytesRead + length
        reader.forEachFieldUntil(endOffset) { field, wire ->
            if (field == 18 && wire == 2) {
                val syncId = readTrackerSyncId(reader, reader.readLength())
                if (syncId != null) {
                    outSyncIds += syncId
                }
            } else {
                reader.skipField(wire)
            }
        }
    }

    private fun readTrackerSyncId(reader: ProtoStreamReader, length: Int): Int? {
        var syncId: Int? = null
        val endOffset = reader.bytesRead + length
        reader.forEachFieldUntil(endOffset) { field, wire ->
            if (field == 1 && wire == 0) {
                syncId = reader.readVarint().toInt()
            } else {
                reader.skipField(wire)
            }
        }
        return syncId
    }

    private fun readSourceMeta(reader: ProtoStreamReader, length: Int): SourceMeta {
        var name = ""
        var sourceId = 0L
        val endOffset = reader.bytesRead + length
        reader.forEachFieldUntil(endOffset) { field, wire ->
            when {
                field == 1 && wire == 2 -> {
                    name = reader.readString(reader.readLength(), MAX_METADATA_STRING_BYTES)
                }
                field == 2 && wire == 0 -> sourceId = reader.readVarint()
                else -> reader.skipField(wire)
            }
        }
        return SourceMeta(name = name, sourceId = sourceId)
    }

    private class ProtoStreamReader(
        private val input: InputStream,
    ) {
        private val skipBuffer = ByteArray(SKIP_BUFFER_SIZE)
        var bytesRead: Long = 0L
            private set

        inline fun forEachFieldUntil(
            endOffset: Long,
            block: (fieldNumber: Int, wireType: Int) -> Unit,
        ) {
            while (bytesRead < endOffset) {
                val tag = readVarintOrEof() ?: throw SerializationException("Truncated submessage")
                val fieldNumber = (tag ushr 3).toInt()
                val wireType = (tag and 0x7L).toInt()
                if (fieldNumber == 0) {
                    throw SerializationException("Invalid protobuf field number 0")
                }
                block(fieldNumber, wireType)
            }
            if (bytesRead != endOffset) {
                throw SerializationException("Protobuf submessage length overrun")
            }
        }

        fun readVarintOrEof(): Long? {
            var result = 0L
            var shift = 0
            while (true) {
                val b = input.read()
                if (b < 0) {
                    if (shift == 0) return null
                    throw SerializationException("Truncated varint")
                }
                bytesRead++
                result = result or ((b.toLong() and 0x7F) shl shift)
                if (b and 0x80 == 0) return result
                shift += 7
                if (shift >= 64) throw SerializationException("Varint too long")
            }
        }

        fun readVarint(): Long = readVarintOrEof() ?: throw SerializationException("Truncated varint")

        fun readLength(): Int {
            val raw = readVarint()
            if (raw < 0 || raw > Int.MAX_VALUE) {
                throw SerializationException("Invalid protobuf length $raw")
            }
            return raw.toInt()
        }

        fun readBytes(length: Int, maxBytes: Int): ByteArray {
            if (length < 0 || length > maxBytes) {
                throw SerializationException("Protobuf field length $length exceeds limit $maxBytes")
            }
            val buffer = ByteArray(length)
            var offset = 0
            while (offset < length) {
                val read = input.read(buffer, offset, length - offset)
                if (read < 0) throw EOFException("Truncated protobuf message")
                offset += read
                bytesRead += read
            }
            return buffer
        }

        fun readString(length: Int, maxBytes: Int): String {
            if (length == 0) return ""
            return String(readBytes(length, maxBytes), Charsets.UTF_8)
        }

        fun skipField(wireType: Int) {
            when (wireType) {
                0 -> readVarint()
                1 -> skip(8L)
                2 -> skip(readLength().toLong())
                5 -> skip(4L)
                else -> throw SerializationException("Unsupported protobuf wire type $wireType")
            }
        }

        fun skip(count: Long) {
            var remaining = count
            while (remaining > 0L) {
                val toRead = minOf(remaining, skipBuffer.size.toLong()).toInt()
                val read = input.read(skipBuffer, 0, toRead)
                if (read < 0) throw EOFException("Truncated protobuf message")
                remaining -= read
                bytesRead += read
            }
        }
    }
}
