package eu.kanade.tachiyomi.data.backup

import eu.kanade.tachiyomi.data.backup.models.Backup
import eu.kanade.tachiyomi.data.backup.models.BackupAchievement
import eu.kanade.tachiyomi.data.backup.models.BackupAnime
import eu.kanade.tachiyomi.data.backup.models.BackupAnimeSeries
import eu.kanade.tachiyomi.data.backup.models.BackupAnimeSource
import eu.kanade.tachiyomi.data.backup.models.BackupCategory
import eu.kanade.tachiyomi.data.backup.models.BackupCrystalMemorial
import eu.kanade.tachiyomi.data.backup.models.BackupCustomButtons
import eu.kanade.tachiyomi.data.backup.models.BackupDayActivity
import eu.kanade.tachiyomi.data.backup.models.BackupDiscoveryHidden
import eu.kanade.tachiyomi.data.backup.models.BackupDiscoverySignal
import eu.kanade.tachiyomi.data.backup.models.BackupDiscoveryTag
import eu.kanade.tachiyomi.data.backup.models.BackupDiscoveryTasteResetEpoch
import eu.kanade.tachiyomi.data.backup.models.BackupDiscoveryTitleMemory
import eu.kanade.tachiyomi.data.backup.models.BackupExtension
import eu.kanade.tachiyomi.data.backup.models.BackupExtensionRepos
import eu.kanade.tachiyomi.data.backup.models.BackupExtensionStore
import eu.kanade.tachiyomi.data.backup.models.BackupFeed
import eu.kanade.tachiyomi.data.backup.models.BackupManga
import eu.kanade.tachiyomi.data.backup.models.BackupMangaSeries
import eu.kanade.tachiyomi.data.backup.models.BackupNovel
import eu.kanade.tachiyomi.data.backup.models.BackupNovelSeries
import eu.kanade.tachiyomi.data.backup.models.BackupPreference
import eu.kanade.tachiyomi.data.backup.models.BackupReelsFavorite
import eu.kanade.tachiyomi.data.backup.models.BackupReelsFollow
import eu.kanade.tachiyomi.data.backup.models.BackupSource
import eu.kanade.tachiyomi.data.backup.models.BackupSourcePreferences
import eu.kanade.tachiyomi.data.backup.models.BackupStats
import eu.kanade.tachiyomi.data.backup.models.BackupTranslationConfiguration
import eu.kanade.tachiyomi.data.backup.models.BackupUserProfile
import eu.kanade.tachiyomi.data.backup.models.MihonBackupManga
import eu.kanade.tachiyomi.data.backup.models.TadamiMediaType
import eu.kanade.tachiyomi.data.backup.models.TadamiSisterManifest
import eu.kanade.tachiyomi.data.backup.models.toBackupAnime
import eu.kanade.tachiyomi.data.backup.models.toBackupNovel
import kotlinx.coroutines.ensureActive
import kotlinx.serialization.SerializationException
import kotlinx.serialization.protobuf.ProtoBuf
import tachiyomi.domain.source.anime.service.AnimeSourceManager
import tachiyomi.domain.source.manga.service.MangaSourceManager
import tachiyomi.domain.source.novel.service.NovelSourceManager
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.io.InputStream
import kotlin.coroutines.coroutineContext

internal data class StreamingBackupMetadata(
    val origin: BackupOrigin,
    val ambiguousSourceIds: Int,
    val mangaCount: Int,
    val animeCount: Int,
    val novelCount: Int,
    val extensionsCount: Int,
    val animeFieldNumber: Int,
    val novelFieldNumber: Int,
    val extensionsFieldNumber: Int,
    val useMihonMangaSchema: Boolean,
    val manifestHints: Map<Pair<Long, String>, TadamiMediaType>,
    val policy: BackupImportPolicy,
    val lightweightBackup: Backup,
)

/**
 * Two-pass streaming protobuf reader for backup restore.
 *
 * Pass 1 ([readMetadata]) skips heavy entry payloads (`BackupManga`, `BackupAnime`, `BackupNovel`,
 * `BackupExtension`) while decoding lightweight metadata (categories, sources, preferences, repos,
 * series, feeds, discovery, achievements).
 *
 * Pass 2 ([streamEntries]) streams each requested entry one by one so the full uncompressed
 * backup graph never resides in heap simultaneously.
 */
internal class StreamingBackupReader(
    private val parser: ProtoBuf = Injekt.get(),
    private val mangaSourceManager: MangaSourceManager = Injekt.get(),
    private val novelSourceManager: NovelSourceManager = Injekt.get(),
    private val animeSourceManager: AnimeSourceManager = Injekt.get(),
) {

    fun readMetadata(
        openStream: () -> InputStream,
        policy: BackupImportPolicy = BackupImportPolicy.Default,
    ): StreamingBackupMetadata? {
        openStream().use { rawStream ->
            openBackupPayloadStream(rawStream).use { payloadStream ->
                if (isLNReaderPayload(payloadStream)) {
                    return null
                }
                return scanMetadataStream(payloadStream, policy)
            }
        }
    }

    suspend fun streamEntries(
        openStream: () -> InputStream,
        metadata: StreamingBackupMetadata,
        restoreManga: Boolean,
        restoreAnime: Boolean,
        restoreNovel: Boolean,
        restoreExtensions: Boolean,
        onManga: suspend (BackupManga) -> Unit,
        onAnime: suspend (BackupAnime) -> Unit,
        onNovel: suspend (BackupNovel) -> Unit,
        onExtension: suspend (BackupExtension) -> Unit,
    ) {
        openStream().use { rawStream ->
            openBackupPayloadStream(rawStream).use { payloadStream ->
                val reader = ProtoStreamReader(payloadStream)
                while (true) {
                    coroutineContext.ensureActive()
                    val tag = reader.readVarintOrEof() ?: break
                    val fieldNumber = (tag ushr 3).toInt()
                    val wireType = (tag and 0x7L).toInt()
                    if (fieldNumber == 0) {
                        throw SerializationException("Invalid protobuf field number 0")
                    }

                    when {
                        fieldNumber == 1 && wireType == 2 -> {
                            if (!metadata.useMihonMangaSchema) {
                                if (!restoreManga) {
                                    reader.skipField(wireType)
                                } else {
                                    val bytes = reader.readBytes(reader.readLength(), MAX_ENTRY_BYTES)
                                    val manga = parser.decodeFromByteArray(BackupManga.serializer(), bytes)
                                    onManga(manga)
                                }
                            } else if (!restoreManga && !restoreAnime && !restoreNovel) {
                                reader.skipField(wireType)
                            } else {
                                val bytes = reader.readBytes(reader.readLength(), MAX_ENTRY_BYTES)
                                val entry = parser.decodeFromByteArray(MihonBackupManga.serializer(), bytes)
                                    .toBackupManga()
                                dispatchRoutedEntry(
                                    entry = entry,
                                    metadata = metadata,
                                    restoreManga = restoreManga,
                                    restoreAnime = restoreAnime,
                                    restoreNovel = restoreNovel,
                                    onManga = onManga,
                                    onAnime = onAnime,
                                    onNovel = onNovel,
                                )
                            }
                        }

                        fieldNumber == metadata.animeFieldNumber && wireType == 2 -> {
                            if (!restoreAnime) {
                                reader.skipField(wireType)
                            } else {
                                val bytes = reader.readBytes(reader.readLength(), MAX_ENTRY_BYTES)
                                val anime = parser.decodeFromByteArray(BackupAnime.serializer(), bytes)
                                onAnime(anime)
                            }
                        }

                        fieldNumber == metadata.novelFieldNumber && wireType == 2 -> {
                            if (!restoreNovel) {
                                reader.skipField(wireType)
                            } else {
                                val bytes = reader.readBytes(reader.readLength(), MAX_ENTRY_BYTES)
                                val novel = parser.decodeFromByteArray(BackupNovel.serializer(), bytes)
                                onNovel(novel)
                            }
                        }

                        fieldNumber == metadata.extensionsFieldNumber && wireType == 2 -> {
                            if (!restoreExtensions) {
                                reader.skipField(wireType)
                            } else {
                                val bytes = reader.readBytes(reader.readLength(), MAX_ENTRY_BYTES)
                                val extension = parser.decodeFromByteArray(BackupExtension.serializer(), bytes)
                                onExtension(extension)
                            }
                        }

                        else -> reader.skipField(wireType)
                    }
                }
            }
        }
    }

    private suspend fun dispatchRoutedEntry(
        entry: BackupManga,
        metadata: StreamingBackupMetadata,
        restoreManga: Boolean,
        restoreAnime: Boolean,
        restoreNovel: Boolean,
        onManga: suspend (BackupManga) -> Unit,
        onAnime: suspend (BackupAnime) -> Unit,
        onNovel: suspend (BackupNovel) -> Unit,
    ) {
        when (metadata.origin) {
            BackupOrigin.TADAMI_SISTER -> {
                when (metadata.manifestHints[entry.source to entry.url]) {
                    TadamiMediaType.NOVEL -> if (restoreNovel) onNovel(entry.toBackupNovel())
                    TadamiMediaType.ANIME -> if (restoreAnime) onAnime(entry.toBackupAnime())
                    TadamiMediaType.MANGA, null -> if (restoreManga) onManga(entry)
                }
            }

            BackupOrigin.MIHON,
            BackupOrigin.TACHIYOMI_SY,
            BackupOrigin.KOMIKKU,
            -> {
                if (metadata.policy.legacySisterFallback) {
                    val sourceId = entry.source
                    val isNovel = novelSourceManager.get(sourceId) != null
                    val isManga = mangaSourceManager.get(sourceId) != null
                    val isAnime = animeSourceManager.get(sourceId) != null
                    if (isNovel && !isManga && !isAnime) {
                        if (restoreNovel) onNovel(entry.toBackupNovel())
                    } else {
                        if (restoreManga) onManga(entry)
                    }
                } else {
                    if (restoreManga) onManga(entry)
                }
            }

            BackupOrigin.TADAMI,
            BackupOrigin.LEGACY_ANIYOMI,
            BackupOrigin.LNREADER,
            -> {
                if (restoreManga) onManga(entry)
            }
        }
    }

    private fun scanMetadataStream(
        input: InputStream,
        policy: BackupImportPolicy,
    ): StreamingBackupMetadata {
        val reader = ProtoStreamReader(input)
        val payloadScan = BackupDetector.PayloadScan()

        val field1Keys = mutableListOf<Pair<Long, String>>()
        val mangaCategories = mutableListOf<BackupCategory>()
        val legacyAnimeCategories = mutableListOf<BackupCategory>()
        val legacyNovelCategories = mutableListOf<BackupCategory>()
        val animeCategories = mutableListOf<BackupCategory>()
        val novelCategories = mutableListOf<BackupCategory>()

        val mangaSources = mutableListOf<BackupSource>()
        val legacyAnimeSources = mutableListOf<BackupAnimeSource>()
        val legacyNovelSources = mutableListOf<BackupSource>()
        val animeSources = mutableListOf<BackupAnimeSource>()
        val novelSources = mutableListOf<BackupSource>()

        val preferences = mutableListOf<BackupPreference>()
        val sourcePreferences = mutableListOf<BackupSourcePreferences>()

        val raw106 = mutableListOf<ByteArray>()
        var field106LooksLikeExtensions = false

        val legacyAnimeRepo = mutableListOf<BackupExtensionRepos>()
        val legacyMangaRepo = mutableListOf<BackupExtensionRepos>()
        val legacyNovelRepo = mutableListOf<BackupExtensionRepos>()
        val animeRepo = mutableListOf<BackupExtensionRepos>()
        val novelRepo = mutableListOf<BackupExtensionRepos>()

        val animeStore = mutableListOf<BackupExtensionStore>()
        val mangaStore = mutableListOf<BackupExtensionStore>()
        val novelStore = mutableListOf<BackupExtensionStore>()

        val legacyCustomButtons = mutableListOf<BackupCustomButtons>()
        val customButtons = mutableListOf<BackupCustomButtons>()

        val achievements = mutableListOf<BackupAchievement>()
        var userProfile: BackupUserProfile? = null
        val activityLog = mutableListOf<BackupDayActivity>()
        var stats: BackupStats? = null
        var crystalMemorial: BackupCrystalMemorial? = null
        val mangaSeries = mutableListOf<BackupMangaSeries>()
        val novelSeries = mutableListOf<BackupNovelSeries>()
        val animeSeries = mutableListOf<BackupAnimeSeries>()
        val feeds = mutableListOf<BackupFeed>()
        val reelsFavorites = mutableListOf<BackupReelsFavorite>()
        val reelsFollows = mutableListOf<BackupReelsFollow>()
        val discoveryHidden = mutableListOf<BackupDiscoveryHidden>()
        val discoveryBlacklistTags = mutableListOf<BackupDiscoveryTag>()
        val discoverySignals = mutableListOf<BackupDiscoverySignal>()
        var translationConfiguration: BackupTranslationConfiguration? = null
        val discoveryTitleMemory = mutableListOf<BackupDiscoveryTitleMemory>()
        val discoveryTasteResetEpochs = mutableListOf<BackupDiscoveryTasteResetEpoch>()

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
                    field1Keys += readEntrySourceAndUrl(reader, reader.readLength())
                }

                fieldNumber in SKIPPED_ENTRY_FIELDS && wireType == 2 -> {
                    reader.skipField(wireType)
                }

                fieldNumber == 106 && wireType == 2 -> {
                    val length = reader.readLength()
                    if (length > MAX_REPO_ITEM_BYTES || field106LooksLikeExtensions) {
                        field106LooksLikeExtensions = true
                        raw106.clear()
                        reader.skip(length.toLong())
                    } else {
                        raw106 += reader.readBytes(length, MAX_REPO_ITEM_BYTES)
                    }
                }

                fieldNumber == TadamiSisterManifest.PROTO_FIELD && wireType == 2 -> {
                    payloadScan.manifestPayload = reader.readBytes(reader.readLength(), MAX_MANIFEST_BYTES)
                }

                wireType == 2 -> {
                    val bytes = reader.readBytes(reader.readLength(), MAX_METADATA_BYTES)
                    when (fieldNumber) {
                        2 -> mangaCategories += parser.decodeFromByteArray(BackupCategory.serializer(), bytes)
                        4 -> legacyAnimeCategories += parser.decodeFromByteArray(BackupCategory.serializer(), bytes)
                        6 -> legacyNovelCategories += parser.decodeFromByteArray(BackupCategory.serializer(), bytes)
                        502 -> animeCategories += parser.decodeFromByteArray(BackupCategory.serializer(), bytes)
                        509 -> novelCategories += parser.decodeFromByteArray(BackupCategory.serializer(), bytes)

                        101 -> mangaSources += parser.decodeFromByteArray(BackupSource.serializer(), bytes)
                        103 -> legacyAnimeSources += parser.decodeFromByteArray(BackupAnimeSource.serializer(), bytes)
                        111 -> legacyNovelSources += parser.decodeFromByteArray(BackupSource.serializer(), bytes)
                        503 -> animeSources += parser.decodeFromByteArray(BackupAnimeSource.serializer(), bytes)
                        510 -> novelSources += parser.decodeFromByteArray(BackupSource.serializer(), bytes)

                        104 -> preferences += parser.decodeFromByteArray(BackupPreference.serializer(), bytes)
                        105 ->
                            sourcePreferences +=
                                parser.decodeFromByteArray(BackupSourcePreferences.serializer(), bytes)

                        107 -> legacyAnimeRepo += parser.decodeFromByteArray(BackupExtensionRepos.serializer(), bytes)
                        108 -> legacyMangaRepo += parser.decodeFromByteArray(BackupExtensionRepos.serializer(), bytes)
                        110 -> legacyNovelRepo += parser.decodeFromByteArray(BackupExtensionRepos.serializer(), bytes)
                        505 -> animeRepo += parser.decodeFromByteArray(BackupExtensionRepos.serializer(), bytes)
                        507 -> novelRepo += parser.decodeFromByteArray(BackupExtensionRepos.serializer(), bytes)

                        650 -> animeStore += parser.decodeFromByteArray(BackupExtensionStore.serializer(), bytes)
                        651 -> mangaStore += parser.decodeFromByteArray(BackupExtensionStore.serializer(), bytes)
                        652 -> novelStore += parser.decodeFromByteArray(BackupExtensionStore.serializer(), bytes)

                        109 ->
                            legacyCustomButtons +=
                                parser.decodeFromByteArray(BackupCustomButtons.serializer(), bytes)
                        506 -> customButtons += parser.decodeFromByteArray(BackupCustomButtons.serializer(), bytes)

                        600 -> achievements += parser.decodeFromByteArray(BackupAchievement.serializer(), bytes)
                        601 -> userProfile = parser.decodeFromByteArray(BackupUserProfile.serializer(), bytes)
                        602 -> activityLog += parser.decodeFromByteArray(BackupDayActivity.serializer(), bytes)
                        603 -> stats = parser.decodeFromByteArray(BackupStats.serializer(), bytes)
                        604 -> crystalMemorial = parser.decodeFromByteArray(BackupCrystalMemorial.serializer(), bytes)
                        620 -> mangaSeries += parser.decodeFromByteArray(BackupMangaSeries.serializer(), bytes)
                        621 -> novelSeries += parser.decodeFromByteArray(BackupNovelSeries.serializer(), bytes)
                        622 -> feeds += parser.decodeFromByteArray(BackupFeed.serializer(), bytes)
                        623 -> reelsFavorites += parser.decodeFromByteArray(BackupReelsFavorite.serializer(), bytes)
                        624 -> discoveryHidden += parser.decodeFromByteArray(BackupDiscoveryHidden.serializer(), bytes)
                        625 ->
                            discoveryBlacklistTags +=
                                parser.decodeFromByteArray(BackupDiscoveryTag.serializer(), bytes)
                        626 -> reelsFollows += parser.decodeFromByteArray(BackupReelsFollow.serializer(), bytes)
                        627 -> discoverySignals += parser.decodeFromByteArray(BackupDiscoverySignal.serializer(), bytes)
                        628 -> animeSeries += parser.decodeFromByteArray(BackupAnimeSeries.serializer(), bytes)
                        629 ->
                            translationConfiguration =
                                parser.decodeFromByteArray(BackupTranslationConfiguration.serializer(), bytes)
                        630 ->
                            discoveryTitleMemory +=
                                parser.decodeFromByteArray(BackupDiscoveryTitleMemory.serializer(), bytes)
                        631 ->
                            discoveryTasteResetEpochs +=
                                parser.decodeFromByteArray(BackupDiscoveryTasteResetEpoch.serializer(), bytes)
                    }
                }

                else -> reader.skipField(wireType)
            }
        }

        val origin = BackupDetector.originFromScan(payloadScan)
        val counts = payloadScan.counts
        val mergeLegacy = origin == BackupOrigin.TADAMI && payloadScan.sawLegacyMediaField

        val nativeAnimeCount = counts[501] ?: 0
        val legacyAnimeCount = counts[3] ?: 0
        val useLegacyAnime = origin == BackupOrigin.LEGACY_ANIYOMI ||
            (mergeLegacy && nativeAnimeCount == 0 && legacyAnimeCount > 0)

        val nativeNovelCount = counts[508] ?: 0
        val legacyNovelCount = counts[5] ?: 0
        val useLegacyNovel = origin == BackupOrigin.LEGACY_ANIYOMI ||
            (mergeLegacy && nativeNovelCount == 0 && legacyNovelCount > 0)

        val nativeExtensionsCount = counts[504] ?: 0
        val legacyExtensionsCount = counts[106] ?: 0
        val useLegacyExtensions = origin == BackupOrigin.LEGACY_ANIYOMI ||
            (mergeLegacy && nativeExtensionsCount == 0 && field106LooksLikeExtensions && legacyExtensionsCount > 0)

        val mangaExtensionRepo = if (!useLegacyExtensions && origin != BackupOrigin.LEGACY_ANIYOMI) {
            val decodedRepos = raw106.mapNotNull { bytes ->
                try {
                    parser.decodeFromByteArray(BackupExtensionRepos.serializer(), bytes)
                } catch (_: Exception) {
                    null
                }
            }
            if (origin == BackupOrigin.TADAMI && mergeLegacy) {
                decodedRepos.ifEmpty { legacyMangaRepo }
            } else {
                decodedRepos
            }
        } else {
            emptyList()
        }

        val effectiveAnimeCategories = when {
            origin == BackupOrigin.LEGACY_ANIYOMI -> legacyAnimeCategories
            mergeLegacy -> animeCategories.ifEmpty { legacyAnimeCategories }
            else -> animeCategories
        }
        val effectiveNovelCategories = when {
            origin == BackupOrigin.LEGACY_ANIYOMI -> legacyNovelCategories
            mergeLegacy -> novelCategories.ifEmpty { legacyNovelCategories }
            else -> novelCategories
        }
        val effectiveAnimeSources = when {
            origin == BackupOrigin.LEGACY_ANIYOMI -> legacyAnimeSources
            mergeLegacy -> animeSources.ifEmpty { legacyAnimeSources }
            else -> animeSources
        }
        val effectiveNovelSources = when {
            origin == BackupOrigin.LEGACY_ANIYOMI -> legacyNovelSources
            mergeLegacy -> novelSources.ifEmpty { legacyNovelSources }
            else -> novelSources
        }

        val useMihonMangaSchema = origin == BackupOrigin.TADAMI_SISTER ||
            origin == BackupOrigin.MIHON ||
            origin == BackupOrigin.TACHIYOMI_SY ||
            origin == BackupOrigin.KOMIKKU

        var mangaCount = field1Keys.size
        var animeCount = if (useLegacyAnime) legacyAnimeCount else nativeAnimeCount
        var novelCount = if (useLegacyNovel) legacyNovelCount else nativeNovelCount
        val extensionsCount = if (useLegacyExtensions) legacyExtensionsCount else nativeExtensionsCount
        var ambiguousSourceIds = 0
        var manifestHints: Map<Pair<Long, String>, TadamiMediaType> = emptyMap()

        var finalAnimeCategories: List<BackupCategory> = effectiveAnimeCategories
        var finalNovelCategories: List<BackupCategory> = effectiveNovelCategories
        var finalAnimeSources: List<BackupAnimeSource> = effectiveAnimeSources
        var finalNovelSources: List<BackupSource> = effectiveNovelSources

        when (origin) {
            BackupOrigin.TADAMI_SISTER -> {
                val manifest = payloadScan.manifestPayload?.let { bytes ->
                    try {
                        parser.decodeFromByteArray(TadamiSisterManifest.serializer(), bytes)
                    } catch (_: Exception) {
                        null
                    }
                }
                manifestHints = manifest?.takeIf { it.isValid }?.hintsByKey().orEmpty()
                val routedNovels = mutableListOf<Long>()
                val routedAnimes = mutableListOf<Long>()
                var routedMangaCount = 0
                var routedNovelCount = 0
                var routedAnimeCount = nativeAnimeCount
                var ambiguous = 0

                field1Keys.forEach { (sourceId, url) ->
                    when (manifestHints[sourceId to url]) {
                        TadamiMediaType.NOVEL -> {
                            routedNovelCount++
                            routedNovels += sourceId
                        }
                        TadamiMediaType.ANIME -> {
                            routedAnimeCount++
                            routedAnimes += sourceId
                        }
                        TadamiMediaType.MANGA -> routedMangaCount++
                        null -> {
                            routedMangaCount++
                            ambiguous++
                        }
                    }
                }

                mangaCount = routedMangaCount
                novelCount = routedNovelCount
                animeCount = routedAnimeCount
                ambiguousSourceIds = ambiguous

                if (routedNovelCount > 0 && finalNovelCategories.isEmpty()) {
                    finalNovelCategories = mangaCategories
                }
                if (routedAnimeCount > 0 && finalAnimeCategories.isEmpty()) {
                    finalAnimeCategories = mangaCategories
                }
                if (routedNovels.isNotEmpty()) {
                    val extra = routedNovels.distinct().map { sourceId ->
                        mangaSources.firstOrNull { it.sourceId == sourceId }
                            ?: BackupSource(name = "", sourceId = sourceId)
                    }
                    finalNovelSources = (finalNovelSources + extra).distinctBy { it.sourceId }
                }
                if (routedAnimes.isNotEmpty()) {
                    val extra = routedAnimes.distinct().map { sourceId ->
                        val source = mangaSources.firstOrNull { it.sourceId == sourceId }
                        BackupAnimeSource(name = source?.name.orEmpty(), sourceId = sourceId)
                    }
                    finalAnimeSources = (finalAnimeSources + extra).distinctBy { it.sourceId }
                }
            }

            BackupOrigin.MIHON,
            BackupOrigin.TACHIYOMI_SY,
            BackupOrigin.KOMIKKU,
            -> {
                if (policy.legacySisterFallback) {
                    val routedNovels = mutableListOf<Long>()
                    var routedMangaCount = 0
                    var routedNovelCount = 0
                    var ambiguous = 0
                    field1Keys.forEach { (sourceId, _) ->
                        val isNovel = novelSourceManager.get(sourceId) != null
                        val isManga = mangaSourceManager.get(sourceId) != null
                        val isAnime = animeSourceManager.get(sourceId) != null
                        when {
                            isNovel && !isManga && !isAnime -> {
                                routedNovelCount++
                                routedNovels += sourceId
                            }
                            isNovel -> {
                                routedMangaCount++
                                ambiguous++
                            }
                            else -> routedMangaCount++
                        }
                    }
                    mangaCount = routedMangaCount
                    novelCount = routedNovelCount
                    ambiguousSourceIds = ambiguous
                    if (routedNovelCount > 0 && finalNovelCategories.isEmpty()) {
                        finalNovelCategories = mangaCategories
                    }
                    if (routedNovels.isNotEmpty()) {
                        val extra = routedNovels.distinct().map { sourceId ->
                            mangaSources.firstOrNull { it.sourceId == sourceId }
                                ?: BackupSource(name = "", sourceId = sourceId)
                        }
                        finalNovelSources = (finalNovelSources + extra).distinctBy { it.sourceId }
                    }
                } else {
                    ambiguousSourceIds = field1Keys
                        .map { it.first }
                        .distinct()
                        .count { novelSourceManager.get(it) != null || animeSourceManager.get(it) != null }
                }
            }

            BackupOrigin.TADAMI,
            BackupOrigin.LEGACY_ANIYOMI,
            BackupOrigin.LNREADER,
            -> Unit
        }

        val lightweightBackup = Backup(
            backupCategories = mangaCategories,
            backupSources = mangaSources,
            backupPreferences = preferences,
            backupSourcePreferences = sourcePreferences,
            backupMangaExtensionRepo = mangaExtensionRepo,
            isLegacy = false,
            backupAnimeCategories = finalAnimeCategories,
            backupAnimeSources = finalAnimeSources,
            backupAnimeExtensionRepo = when {
                origin == BackupOrigin.LEGACY_ANIYOMI -> legacyAnimeRepo
                mergeLegacy -> animeRepo.ifEmpty { legacyAnimeRepo }
                else -> animeRepo
            },
            backupCustomButton = when {
                origin == BackupOrigin.LEGACY_ANIYOMI -> legacyCustomButtons
                mergeLegacy -> customButtons.ifEmpty { legacyCustomButtons }
                else -> customButtons
            },
            backupNovelExtensionRepo = when {
                origin == BackupOrigin.LEGACY_ANIYOMI -> legacyNovelRepo
                mergeLegacy -> novelRepo.ifEmpty { legacyNovelRepo }
                else -> novelRepo
            },
            backupAnimeExtensionStore = animeStore,
            backupMangaExtensionStore = mangaStore,
            backupNovelExtensionStore = novelStore,
            backupNovelCategories = finalNovelCategories,
            backupNovelSources = finalNovelSources,
            backupAchievements = achievements,
            backupUserProfile = userProfile,
            backupActivityLog = activityLog,
            backupStats = stats,
            backupCrystalMemorial = crystalMemorial,
            backupMangaSeries = mangaSeries,
            backupNovelSeries = novelSeries,
            backupFeeds = feeds,
            backupReelsFavorites = reelsFavorites,
            backupReelsFollows = reelsFollows,
            backupDiscoveryHidden = discoveryHidden,
            backupDiscoveryBlacklistTags = discoveryBlacklistTags,
            backupDiscoverySignals = discoverySignals,
            backupAnimeSeries = animeSeries,
            backupTranslationConfiguration = translationConfiguration,
            backupDiscoveryTitleMemory = discoveryTitleMemory,
            backupDiscoveryTasteResetEpochs = discoveryTasteResetEpochs,
        )

        return StreamingBackupMetadata(
            origin = origin,
            ambiguousSourceIds = ambiguousSourceIds,
            mangaCount = mangaCount,
            animeCount = animeCount,
            novelCount = novelCount,
            extensionsCount = extensionsCount,
            animeFieldNumber = if (useLegacyAnime) 3 else 501,
            novelFieldNumber = if (useLegacyNovel) 5 else 508,
            extensionsFieldNumber = if (useLegacyExtensions) 106 else 504,
            useMihonMangaSchema = useMihonMangaSchema,
            manifestHints = manifestHints,
            policy = policy,
            lightweightBackup = lightweightBackup,
        )
    }

    private fun readEntrySourceAndUrl(reader: ProtoStreamReader, length: Int): Pair<Long, String> {
        var source = 0L
        var url = ""
        val endOffset = reader.bytesRead + length
        reader.forEachFieldUntil(endOffset) { field, wire ->
            when {
                field == 1 && wire == 0 -> source = reader.readVarint()
                field == 2 && wire == 2 -> url = reader.readString(reader.readLength(), MAX_METADATA_STRING_BYTES)
                else -> reader.skipField(wire)
            }
        }
        return source to url
    }

    private companion object {
        val SKIPPED_ENTRY_FIELDS = setOf(3, 5, 501, 504, 508)
        const val MAX_REPO_ITEM_BYTES = 4 * 1024
        const val MAX_METADATA_STRING_BYTES = 64 * 1024
        const val MAX_METADATA_BYTES = 16 * 1024 * 1024
        const val MAX_MANIFEST_BYTES = 16 * 1024 * 1024
        const val MAX_ENTRY_BYTES = 64 * 1024 * 1024
    }
}
