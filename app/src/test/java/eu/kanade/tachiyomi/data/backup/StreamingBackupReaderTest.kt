package eu.kanade.tachiyomi.data.backup

import android.app.Application
import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import eu.kanade.tachiyomi.data.backup.create.BackupPayloadEmitter
import eu.kanade.tachiyomi.data.backup.models.Backup
import eu.kanade.tachiyomi.data.backup.models.BackupAchievement
import eu.kanade.tachiyomi.data.backup.models.BackupAnime
import eu.kanade.tachiyomi.data.backup.models.BackupAnimeSeries
import eu.kanade.tachiyomi.data.backup.models.BackupAnimeSource
import eu.kanade.tachiyomi.data.backup.models.BackupCategory
import eu.kanade.tachiyomi.data.backup.models.BackupChapter
import eu.kanade.tachiyomi.data.backup.models.BackupCustomButtons
import eu.kanade.tachiyomi.data.backup.models.BackupDiscoveryHidden
import eu.kanade.tachiyomi.data.backup.models.BackupEpisode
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
import eu.kanade.tachiyomi.data.backup.models.BackupTranslationConfiguration
import eu.kanade.tachiyomi.data.backup.models.BooleanPreferenceValue
import eu.kanade.tachiyomi.data.backup.models.LegacyBackup
import eu.kanade.tachiyomi.data.backup.models.MihonBackup
import eu.kanade.tachiyomi.data.backup.models.MihonBackupManga
import eu.kanade.tachiyomi.data.backup.models.TadamiMediaType
import eu.kanade.tachiyomi.data.backup.models.TadamiMediaTypeHint
import eu.kanade.tachiyomi.data.backup.models.TadamiSisterManifest
import eu.kanade.tachiyomi.data.backup.restore.BackupRestorer
import eu.kanade.tachiyomi.data.backup.restore.RestoreOptions
import eu.kanade.tachiyomi.data.backup.restore.restorers.AnimeCategoriesRestorer
import eu.kanade.tachiyomi.data.backup.restore.restorers.AnimeRestorer
import eu.kanade.tachiyomi.data.backup.restore.restorers.MangaCategoriesRestorer
import eu.kanade.tachiyomi.data.backup.restore.restorers.NovelCategoriesRestorer
import eu.kanade.tachiyomi.data.backup.restore.restorers.PreferenceRestorer
import eu.kanade.tachiyomi.data.backup.restore.restorers.TranslationConfigurationRestorer
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.justRun
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.mockkStatic
import io.mockk.unmockkObject
import io.mockk.unmockkStatic
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.protobuf.ProtoBuf
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.domain.source.anime.service.AnimeSourceManager
import tachiyomi.domain.source.manga.service.MangaSourceManager
import tachiyomi.domain.source.novel.service.NovelSourceManager
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.addSingleton
import uy.kohesive.injekt.api.fullType
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.GZIPOutputStream
import kotlin.test.assertFailsWith

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30], application = Application::class)
class StreamingBackupReaderTest {

    private lateinit var context: Context
    private lateinit var mangaSourceManager: MangaSourceManager
    private lateinit var animeSourceManager: AnimeSourceManager
    private lateinit var novelSourceManager: NovelSourceManager
    private lateinit var reader: StreamingBackupReader
    private lateinit var decoder: BackupDecoder

    @Before
    fun setup() {
        Injekt.addSingleton(fullType<ProtoBuf>(), ProtoBuf)
        mockkStatic("tachiyomi.core.common.i18n.LocalizeKt")
        every { any<Context>().stringResource(any()) } returns "ok"
        mockkObject(BackupDiagnosticLog)
        justRun { BackupDiagnosticLog.log(any(), any(), any()) }
        context = RuntimeEnvironment.getApplication()

        mangaSourceManager = mockk {
            every { get(any<Long>()) } returns null
            every { get(1L) } returns mockk(relaxed = true)
        }
        animeSourceManager = mockk {
            every { get(any<Long>()) } returns null
            every { get(2L) } returns mockk(relaxed = true)
        }
        novelSourceManager = mockk {
            every { get(any<Long>()) } returns null
            every { get(3L) } returns mockk(relaxed = true)
        }
        Injekt.addSingleton(fullType<MangaSourceManager>(), mangaSourceManager)
        Injekt.addSingleton(fullType<AnimeSourceManager>(), animeSourceManager)
        Injekt.addSingleton(fullType<NovelSourceManager>(), novelSourceManager)

        reader = StreamingBackupReader(
            parser = ProtoBuf,
            mangaSourceManager = mangaSourceManager,
            novelSourceManager = novelSourceManager,
            animeSourceManager = animeSourceManager,
        )
        decoder = BackupDecoder(
            context = context,
            parser = ProtoBuf,
            mangaSourceManager = mangaSourceManager,
            novelSourceManager = novelSourceManager,
            animeSourceManager = animeSourceManager,
        )
    }

    @After
    fun teardown() {
        unmockkObject(BackupDiagnosticLog)
        unmockkStatic("tachiyomi.core.common.i18n.LocalizeKt")
    }

    @Test
    fun `native TADAMI backup matches BackupDecoder across all sections`() = runTest {
        val backup = Backup(
            backupManga = listOf(
                BackupManga(
                    source = 1L,
                    url = "/m1",
                    title = "Manga 1",
                    chapters = listOf(BackupChapter(url = "/c1", name = "Ch 1")),
                ),
            ),
            backupCategories = listOf(BackupCategory(id = 1L, name = "Reading")),
            backupSources = listOf(BackupSource(name = "MangaSrc", sourceId = 1L)),
            backupPreferences = listOf(BackupPreference("pref_key", BooleanPreferenceValue(true))),
            backupSourcePreferences = listOf(BackupSourcePreferences("1", emptyList())),
            backupMangaExtensionRepo = listOf(BackupExtensionRepos("https://m.repo", "M", "M", "https://m.repo", "fp")),
            isLegacy = false,
            backupAnime = listOf(
                BackupAnime(
                    source = 2L,
                    url = "/a1",
                    title = "Anime 1",
                    episodes = listOf(BackupEpisode(url = "/e1", name = "Ep 1")),
                ),
            ),
            backupAnimeCategories = listOf(BackupCategory(id = 2L, name = "Watching")),
            backupAnimeSources = listOf(BackupAnimeSource(name = "AnimeSrc", sourceId = 2L)),
            backupExtensions = listOf(BackupExtension(pkgName = "eu.ext.one", apk = byteArrayOf(1, 2, 3))),
            backupAnimeExtensionStore = listOf(
                BackupExtensionStore(
                    "https://a.store/index.min.json",
                    "A",
                    "A",
                    "k",
                    "https://a.store",
                    null,
                    false,
                    null,
                ),
            ),
            backupMangaExtensionStore = listOf(
                BackupExtensionStore(
                    "https://m.store/index.min.json",
                    "M",
                    "M",
                    "k",
                    "https://m.store",
                    null,
                    false,
                    null,
                ),
            ),
            backupNovelExtensionStore = listOf(
                BackupExtensionStore(
                    "https://n.store/index.min.json",
                    "N",
                    "N",
                    "k",
                    "https://n.store",
                    null,
                    false,
                    null,
                ),
            ),
            backupNovel = listOf(BackupNovel(source = 3L, url = "/n1", title = "Novel 1")),
            backupNovelCategories = listOf(BackupCategory(id = 3L, name = "Novels")),
            backupNovelSources = listOf(BackupSource(name = "NovelSrc", sourceId = 3L)),
            backupCustomButton = listOf(BackupCustomButtons("Btn", true, 0L, "", "", "x")),
            backupAchievements = listOf(BackupAchievement(id = "ach1", isUnlocked = true)),
            backupMangaSeries = listOf(BackupMangaSeries(title = "MSeries")),
            backupNovelSeries = listOf(BackupNovelSeries(title = "NSeries")),
            backupAnimeSeries = listOf(BackupAnimeSeries(title = "ASeries")),
            backupFeeds = listOf(BackupFeed(source = 1L)),
            backupReelsFavorites = listOf(
                BackupReelsFavorite(videoId = "v1", sourceId = 2L, videoUrl = "https://v", posterUrl = "https://p"),
            ),
            backupReelsFollows = listOf(BackupReelsFollow(sourceId = 2L, creator = "Creator", addedAt = 1000L)),
            backupDiscoveryHidden = listOf(BackupDiscoveryHidden("manga", "k1", 100L)),
            backupTranslationConfiguration = BackupTranslationConfiguration(2, "{}"),
        )
        val payload = ByteArrayOutputStream().also { out ->
            GZIPOutputStream(out).use { gz -> BackupPayloadEmitter.emitNative(backup, ProtoBuf, gz) }
        }.toByteArray()

        val decoded = decoder.decodeBytes(gunzip(payload))
        val metadata = reader.readMetadata({ ByteArrayInputStream(payload) })!!
        val streamedMangas = mutableListOf<BackupManga>()
        val streamedAnimes = mutableListOf<BackupAnime>()
        val streamedNovels = mutableListOf<BackupNovel>()
        val streamedExts = mutableListOf<BackupExtension>()

        reader.streamEntries(
            openStream = { ByteArrayInputStream(payload) },
            metadata = metadata,
            restoreManga = true,
            restoreAnime = true,
            restoreNovel = true,
            restoreExtensions = true,
            onManga = { streamedMangas += it },
            onAnime = { streamedAnimes += it },
            onNovel = { streamedNovels += it },
            onExtension = { streamedExts += it },
        )

        metadata.origin shouldBe decoded.origin
        metadata.mangaCount shouldBe decoded.backup.backupManga.size
        metadata.animeCount shouldBe decoded.backup.backupAnime.size
        metadata.novelCount shouldBe decoded.backup.backupNovel.size
        metadata.extensionsCount shouldBe decoded.backup.backupExtensions.size
        metadata.lightweightBackup.backupCategories.map { Triple(it.id, it.name, it.order) } shouldBe
            decoded.backup.backupCategories.map { Triple(it.id, it.name, it.order) }
        metadata.lightweightBackup.backupAnimeCategories.map { Triple(it.id, it.name, it.order) } shouldBe
            decoded.backup.backupAnimeCategories.map { Triple(it.id, it.name, it.order) }
        metadata.lightweightBackup.backupNovelCategories.map { Triple(it.id, it.name, it.order) } shouldBe
            decoded.backup.backupNovelCategories.map { Triple(it.id, it.name, it.order) }
        metadata.lightweightBackup.backupPreferences shouldBe decoded.backup.backupPreferences
        metadata.lightweightBackup.backupMangaExtensionRepo.map {
            listOf(it.baseUrl, it.name, it.shortName, it.website, it.signingKeyFingerprint)
        } shouldBe decoded.backup.backupMangaExtensionRepo.map {
            listOf(it.baseUrl, it.name, it.shortName, it.website, it.signingKeyFingerprint)
        }
        metadata.lightweightBackup.backupMangaExtensionStore.map {
            listOf(it.indexUrl, it.name, it.badgeLabel, it.signingKey, it.contactWebsite)
        } shouldBe decoded.backup.backupMangaExtensionStore.map {
            listOf(it.indexUrl, it.name, it.badgeLabel, it.signingKey, it.contactWebsite)
        }
        metadata.lightweightBackup.backupAnimeSeries.map { it.title } shouldBe
            decoded.backup.backupAnimeSeries.map { it.title }
        metadata.lightweightBackup.backupTranslationConfiguration shouldBe decoded.backup.backupTranslationConfiguration
        streamedMangas shouldBe decoded.backup.backupManga
        streamedAnimes shouldBe decoded.backup.backupAnime
        streamedNovels shouldBe decoded.backup.backupNovel
        streamedExts shouldBe decoded.backup.backupExtensions
    }

    @Test
    fun `LEGACY_ANIYOMI backup decodes field 106 as BackupExtension`() = runTest {
        val legacy = LegacyBackup(
            backupManga = listOf(BackupManga(source = 1L, url = "/m", title = "M")),
            backupAnime = listOf(BackupAnime(source = 2L, url = "/a", title = "A")),
            backupNovel = listOf(BackupNovel(source = 3L, url = "/n", title = "N")),
            backupExtensions = listOf(BackupExtension(pkgName = "eu.legacy.ext", apk = byteArrayOf(9, 8, 7))),
        )
        val raw = ProtoBuf.encodeToByteArray(LegacyBackup.serializer(), legacy)
        val payload = gzip(raw)

        val decoded = decoder.decodeBytes(raw)
        val metadata = reader.readMetadata({ ByteArrayInputStream(payload) })!!
        val streamedExts = mutableListOf<BackupExtension>()
        val streamedAnimes = mutableListOf<BackupAnime>()
        val streamedNovels = mutableListOf<BackupNovel>()

        reader.streamEntries(
            openStream = { ByteArrayInputStream(payload) },
            metadata = metadata,
            restoreManga = true,
            restoreAnime = true,
            restoreNovel = true,
            restoreExtensions = true,
            onManga = {},
            onAnime = { streamedAnimes += it },
            onNovel = { streamedNovels += it },
            onExtension = { streamedExts += it },
        )

        metadata.origin shouldBe BackupOrigin.LEGACY_ANIYOMI
        streamedAnimes shouldBe decoded.backup.backupAnime
        streamedNovels shouldBe decoded.backup.backupNovel
        streamedExts shouldBe decoded.backup.backupExtensions
    }

    @Test
    fun `TADAMI_SISTER backup routes entries by manifest and inherits categories`() = runTest {
        val mihon = MihonBackup(
            backupManga = listOf(
                MihonBackupManga(source = 1L, url = "/m", title = "M"),
                MihonBackupManga(source = 3L, url = "/n", title = "N"),
            ),
            backupCategories = listOf(BackupCategory(id = 10L, name = "Shared")),
            backupSources = listOf(
                BackupSource(name = "M", sourceId = 1L),
                BackupSource(name = "N", sourceId = 3L),
            ),
            tadamiManifest = TadamiSisterManifest(
                entries = listOf(
                    TadamiMediaTypeHint(1L, "/m", TadamiMediaType.MANGA),
                    TadamiMediaTypeHint(3L, "/n", TadamiMediaType.NOVEL),
                ),
            ),
        )
        val raw = ProtoBuf.encodeToByteArray(MihonBackup.serializer(), mihon)
        val decoded = decoder.decodeBytes(raw)
        val metadata = reader.readMetadata({ ByteArrayInputStream(raw) })!!
        val streamedMangas = mutableListOf<BackupManga>()
        val streamedNovels = mutableListOf<BackupNovel>()

        reader.streamEntries(
            openStream = { ByteArrayInputStream(raw) },
            metadata = metadata,
            restoreManga = true,
            restoreAnime = true,
            restoreNovel = true,
            restoreExtensions = false,
            onManga = { streamedMangas += it },
            onAnime = {},
            onNovel = { streamedNovels += it },
            onExtension = {},
        )

        metadata.origin shouldBe BackupOrigin.TADAMI_SISTER
        metadata.mangaCount shouldBe decoded.backup.backupManga.size
        metadata.novelCount shouldBe decoded.backup.backupNovel.size
        metadata.lightweightBackup.backupNovelCategories.map { Triple(it.id, it.name, it.order) } shouldBe
            decoded.backup.backupNovelCategories.map { Triple(it.id, it.name, it.order) }
        metadata.lightweightBackup.backupNovelSources shouldBe decoded.backup.backupNovelSources
        streamedMangas shouldBe decoded.backup.backupManga
        streamedNovels shouldBe decoded.backup.backupNovel
    }

    @Test
    fun `MIHON backup respects legacySisterFallback policy`() = runTest {
        val mihon = MihonBackup(
            backupManga = listOf(
                MihonBackupManga(source = 1L, url = "/m", title = "M"),
                MihonBackupManga(source = 3L, url = "/n", title = "N"),
            ),
            backupSources = listOf(BackupSource(name = "N", sourceId = 3L)),
        )
        val raw = ProtoBuf.encodeToByteArray(MihonBackup.serializer(), mihon)

        val defaultMeta = reader.readMetadata({ ByteArrayInputStream(raw) }, BackupImportPolicy.Default)!!
        val defaultMangas = mutableListOf<BackupManga>()
        val defaultNovels = mutableListOf<BackupNovel>()
        reader.streamEntries(
            openStream = { ByteArrayInputStream(raw) },
            metadata = defaultMeta,
            restoreManga = true,
            restoreAnime = true,
            restoreNovel = true,
            restoreExtensions = false,
            onManga = { defaultMangas += it },
            onAnime = {},
            onNovel = { defaultNovels += it },
            onExtension = {},
        )
        defaultMeta.mangaCount shouldBe 2
        defaultMeta.novelCount shouldBe 0
        defaultMangas.size shouldBe 2
        defaultNovels.size shouldBe 0

        val legacyPolicy = BackupImportPolicy(legacySisterFallback = true)
        val fallbackMeta = reader.readMetadata({ ByteArrayInputStream(raw) }, legacyPolicy)!!
        val fallbackMangas = mutableListOf<BackupManga>()
        val fallbackNovels = mutableListOf<BackupNovel>()
        reader.streamEntries(
            openStream = { ByteArrayInputStream(raw) },
            metadata = fallbackMeta,
            restoreManga = true,
            restoreAnime = true,
            restoreNovel = true,
            restoreExtensions = false,
            onManga = { fallbackMangas += it },
            onAnime = {},
            onNovel = { fallbackNovels += it },
            onExtension = {},
        )
        fallbackMeta.mangaCount shouldBe 1
        fallbackMeta.novelCount shouldBe 1
        fallbackMangas.map { it.url } shouldBe listOf("/m")
        fallbackNovels.map { it.url } shouldBe listOf("/n")
    }

    @Test
    fun `selective skip skips disabled sections without invoking callbacks`() = runTest {
        val backup = Backup(
            backupManga = listOf(BackupManga(source = 1L, url = "/m", title = "M")),
            backupAnime = listOf(BackupAnime(source = 2L, url = "/a", title = "A")),
            backupNovel = listOf(BackupNovel(source = 3L, url = "/n", title = "N")),
            backupExtensions = listOf(BackupExtension(pkgName = "eu.ext", apk = byteArrayOf(1, 2))),
        )
        val payload = ByteArrayOutputStream().also { out ->
            GZIPOutputStream(out).use { gz -> BackupPayloadEmitter.emitNative(backup, ProtoBuf, gz) }
        }.toByteArray()

        val metadata = reader.readMetadata({ ByteArrayInputStream(payload) })!!
        var mangaCalls = 0
        var animeCalls = 0
        var novelCalls = 0
        var extCalls = 0

        reader.streamEntries(
            openStream = { ByteArrayInputStream(payload) },
            metadata = metadata,
            restoreManga = false,
            restoreAnime = true,
            restoreNovel = false,
            restoreExtensions = false,
            onManga = { mangaCalls++ },
            onAnime = { animeCalls++ },
            onNovel = { novelCalls++ },
            onExtension = { extCalls++ },
        )

        mangaCalls shouldBe 0
        animeCalls shouldBe 1
        novelCalls shouldBe 0
        extCalls shouldBe 0
    }

    @Test
    fun `BackupRestorer streaming resolves parentId when child precedes parent and propagates cancellation`() =
        runTest {
            val backup = Backup(
                backupAnime = listOf(
                    BackupAnime(id = 20L, parentId = 10L, source = 2L, url = "/s2", title = "Season 2"),
                    BackupAnime(id = 10L, parentId = null, source = 2L, url = "/s1", title = "Parent"),
                ),
            )
            val payload = ByteArrayOutputStream().also { out ->
                GZIPOutputStream(out).use { gz -> BackupPayloadEmitter.emitNative(backup, ProtoBuf, gz) }
            }.toByteArray()

            val uri = mockk<Uri>()
            val contentResolver = mockk<ContentResolver> {
                every { openInputStream(uri) } answers { ByteArrayInputStream(payload) }
            }
            val mockContext = mockk<Context>(relaxed = true) {
                every { this@mockk.contentResolver } returns contentResolver
                every { stringResource(any()) } returns "ok"
            }

            val animeRestorer = mockk<AnimeRestorer>()
            coEvery { animeRestorer.restore(match { it.url == "/s1" }, any(), any(), null) } returns 99L
            coEvery { animeRestorer.restore(match { it.url == "/s2" }, any(), any(), 99L) } returns 100L

            val restorer = BackupRestorer(
                context = mockContext,
                notifier = mockk(relaxed = true),
                isSync = false,
                animeCategoriesRestorer = mockk<AnimeCategoriesRestorer>(relaxed = true),
                mangaCategoriesRestorer = mockk<MangaCategoriesRestorer>(relaxed = true),
                novelCategoriesRestorer = mockk<NovelCategoriesRestorer>(relaxed = true),
                preferenceRestorer = mockk<PreferenceRestorer>(relaxed = true),
                animeExtensionRepoRestorer = mockk(relaxed = true),
                mangaExtensionRepoRestorer = mockk(relaxed = true),
                novelExtensionRepoRestorer = mockk(relaxed = true),
                animeExtensionStoreRestorer = mockk(relaxed = true),
                mangaExtensionStoreRestorer = mockk(relaxed = true),
                novelExtensionStoreRestorer = mockk(relaxed = true),
                customButtonRestorer = mockk(relaxed = true),
                animeRestorer = animeRestorer,
                mangaRestorer = mockk(relaxed = true),
                novelRestorer = mockk(relaxed = true),
                animeSeriesRestorer = mockk(relaxed = true),
                mangaSeriesRestorer = mockk(relaxed = true),
                novelSeriesRestorer = mockk(relaxed = true),
                feedRestorer = mockk(relaxed = true),
                reelsFavoritesRestorer = mockk(relaxed = true),
                reelsFollowsRestorer = mockk(relaxed = true),
                discoveryRestorer = mockk(relaxed = true),
                extensionsRestorer = mockk(relaxed = true),
                achievementRestorer = mockk(relaxed = true),
                translationConfigurationRestorer = mockk<TranslationConfigurationRestorer>(relaxed = true),
                afterRestoreDiscovery = {},
            )

            restorer.restoreFromFile(uri, RestoreOptions())

            coVerify(exactly = 1) { animeRestorer.restore(match { it.url == "/s1" }, any(), emptyList(), null) }
            coVerify(exactly = 1) { animeRestorer.restore(match { it.url == "/s2" }, any(), emptyList(), 99L) }

            val cancellingRestorer = BackupRestorer(
                context = mockContext,
                notifier = mockk(relaxed = true),
                isSync = false,
                animeCategoriesRestorer = mockk<AnimeCategoriesRestorer>(relaxed = true),
                mangaCategoriesRestorer = mockk<MangaCategoriesRestorer>(relaxed = true),
                novelCategoriesRestorer = mockk<NovelCategoriesRestorer>(relaxed = true),
                preferenceRestorer = mockk<PreferenceRestorer>(relaxed = true),
                animeExtensionRepoRestorer = mockk(relaxed = true),
                mangaExtensionRepoRestorer = mockk(relaxed = true),
                novelExtensionRepoRestorer = mockk(relaxed = true),
                animeExtensionStoreRestorer = mockk(relaxed = true),
                mangaExtensionStoreRestorer = mockk(relaxed = true),
                novelExtensionStoreRestorer = mockk(relaxed = true),
                customButtonRestorer = mockk(relaxed = true),
                animeRestorer = mockk<AnimeRestorer>().also {
                    coEvery { it.restore(any(), any(), any(), any()) } throws CancellationException("cancelled")
                },
                mangaRestorer = mockk(relaxed = true),
                novelRestorer = mockk(relaxed = true),
                animeSeriesRestorer = mockk(relaxed = true),
                mangaSeriesRestorer = mockk(relaxed = true),
                novelSeriesRestorer = mockk(relaxed = true),
                feedRestorer = mockk(relaxed = true),
                reelsFavoritesRestorer = mockk(relaxed = true),
                reelsFollowsRestorer = mockk(relaxed = true),
                discoveryRestorer = mockk(relaxed = true),
                extensionsRestorer = mockk(relaxed = true),
                achievementRestorer = mockk(relaxed = true),
                translationConfigurationRestorer = mockk<TranslationConfigurationRestorer>(relaxed = true),
                afterRestoreDiscovery = {},
            )

            assertFailsWith<CancellationException> {
                cancellingRestorer.restoreFromFile(uri, RestoreOptions())
            }
        }

    private fun gzip(raw: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        GZIPOutputStream(out).use { it.write(raw) }
        return out.toByteArray()
    }

    private fun gunzip(gz: ByteArray): ByteArray {
        return java.util.zip.GZIPInputStream(ByteArrayInputStream(gz)).use { it.readBytes() }
    }
}
