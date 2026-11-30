package eu.kanade.tachiyomi.data.backup

import android.app.Application
import android.content.Context
import eu.kanade.tachiyomi.data.backup.create.BackupPayloadEmitter
import eu.kanade.tachiyomi.data.backup.models.Backup
import eu.kanade.tachiyomi.data.backup.models.BackupAchievement
import eu.kanade.tachiyomi.data.backup.models.BackupAnime
import eu.kanade.tachiyomi.data.backup.models.BackupAnimeSource
import eu.kanade.tachiyomi.data.backup.models.BackupAnimeTracking
import eu.kanade.tachiyomi.data.backup.models.BackupCategory
import eu.kanade.tachiyomi.data.backup.models.BackupChapter
import eu.kanade.tachiyomi.data.backup.models.BackupCustomButtons
import eu.kanade.tachiyomi.data.backup.models.BackupDiscoveryHidden
import eu.kanade.tachiyomi.data.backup.models.BackupEpisode
import eu.kanade.tachiyomi.data.backup.models.BackupExtension
import eu.kanade.tachiyomi.data.backup.models.BackupExtensionRepos
import eu.kanade.tachiyomi.data.backup.models.BackupFeed
import eu.kanade.tachiyomi.data.backup.models.BackupManga
import eu.kanade.tachiyomi.data.backup.models.BackupNovel
import eu.kanade.tachiyomi.data.backup.models.BackupPreference
import eu.kanade.tachiyomi.data.backup.models.BackupReelsFavorite
import eu.kanade.tachiyomi.data.backup.models.BackupSource
import eu.kanade.tachiyomi.data.backup.models.BackupTracking
import eu.kanade.tachiyomi.data.backup.models.BooleanPreferenceValue
import eu.kanade.tachiyomi.data.backup.models.LegacyBackup
import eu.kanade.tachiyomi.data.backup.models.MihonBackup
import eu.kanade.tachiyomi.data.backup.models.MihonBackupManga
import eu.kanade.tachiyomi.data.track.BaseTracker
import eu.kanade.tachiyomi.data.track.TrackerManager
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import kotlinx.serialization.Serializable
import kotlinx.serialization.protobuf.ProtoBuf
import kotlinx.serialization.protobuf.ProtoNumber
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30], application = Application::class)
class BackupFileValidatorStreamingTest {

    private lateinit var context: Context
    private lateinit var mangaSourceManager: MangaSourceManager
    private lateinit var animeSourceManager: AnimeSourceManager
    private lateinit var novelSourceManager: NovelSourceManager
    private lateinit var trackerManager: TrackerManager

    @Before
    fun setup() {
        Injekt.addSingleton(fullType<ProtoBuf>(), ProtoBuf)
        mockkStatic("tachiyomi.core.common.i18n.LocalizeKt")
        every { any<Context>().stringResource(any()) } returns "invalid backup"
        context = RuntimeEnvironment.getApplication()

        mangaSourceManager = mockk {
            every { get(any<Long>()) } returns null
            every { get(1L) } returns mockk(relaxed = true)
            every { getOrStub(any()) } returns mockk(relaxed = true)
        }
        animeSourceManager = mockk {
            every { get(any<Long>()) } returns null
            every { get(2L) } returns mockk(relaxed = true)
            every { getOrStub(any()) } returns mockk(relaxed = true)
        }
        novelSourceManager = mockk {
            every { get(any<Long>()) } returns null
            every { get(3L) } returns mockk(relaxed = true)
            every { getOrStub(any()) } returns mockk(relaxed = true)
        }
        val loggedOutTracker = mockk<BaseTracker> {
            every { isLoggedIn } returns false
            every { name } returns "AniList"
        }
        val loggedInTracker = mockk<BaseTracker> {
            every { isLoggedIn } returns true
            every { name } returns "MyAnimeList"
        }
        trackerManager = mockk {
            every { get(any<Long>()) } returns null
            every { get(1L) } returns loggedInTracker
            every { get(2L) } returns loggedOutTracker
        }
    }

    @After
    fun tearDown() {
        unmockkStatic("tachiyomi.core.common.i18n.LocalizeKt")
    }

    private fun validator() = BackupFileValidator(
        context = context,
        animeSourceManager = animeSourceManager,
        mangaSourceManager = mangaSourceManager,
        novelSourceManager = novelSourceManager,
        trackerManager = trackerManager,
    )

    private fun fullDecodeResults(
        payloadBytes: ByteArray,
        policy: BackupImportPolicy = BackupImportPolicy.Default,
    ): BackupFileValidator.Results {
        val decoded = BackupDecoder(
            context = context,
            mangaSourceManager = mangaSourceManager,
            novelSourceManager = novelSourceManager,
            animeSourceManager = animeSourceManager,
        ).decodeBytes(payloadBytes, policy)
        val backup = decoded.backup
        val missingSources =
            backup.backupSources.associate { it.sourceId to it.name }
                .filter { mangaSourceManager.get(it.key) == null }
                .values.map { it.toLongOrNull()?.let { id -> mangaSourceManager.getOrStub(id).toString() } ?: it }
                .distinct().sorted() +
                backup.backupAnimeSources.associate { it.sourceId to it.name }
                    .filter { animeSourceManager.get(it.key) == null }
                    .values.map { it.toLongOrNull()?.let { id -> animeSourceManager.getOrStub(id).toString() } ?: it }
                    .distinct().sorted() +
                backup.backupNovelSources.associate { it.sourceId to it.name }
                    .filter { novelSourceManager.get(it.key) == null }
                    .values.map { it.toLongOrNull()?.let { id -> novelSourceManager.getOrStub(id).toString() } ?: it }
                    .distinct().sorted()
        val trackers = (
            backup.backupAnime.flatMap { it.tracking }.map { it.syncId } +
                backup.backupManga.flatMap { it.tracking }.map { it.syncId }
            ).distinct()
        val missingTrackers = trackers
            .mapNotNull { trackerManager.get(it.toLong()) }
            .filter { !it.isLoggedIn }
            .map { it.name }
            .sorted()
        return BackupFileValidator.Results(
            missingSources = missingSources,
            missingTrackers = missingTrackers,
            inspection = BackupInspection.of(decoded),
        )
    }

    private fun gzip(bytes: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        GZIPOutputStream(out).use { it.write(bytes) }
        return out.toByteArray()
    }

    @Test
    fun `streaming validator matches full decode for native tadami backup`() {
        val backup = Backup(
            isLegacy = false,
            backupManga = listOf(
                BackupManga(
                    source = 10L,
                    url = "/m/1",
                    title = "Manga 1",
                    chapters = listOf(BackupChapter(url = "/m/1/c1", name = "Ch 1")),
                    tracking = listOf(BackupTracking(syncId = 2, libraryId = 99L)),
                ),
            ),
            backupAnime = listOf(
                BackupAnime(
                    source = 20L,
                    url = "/a/1",
                    title = "Anime 1",
                    episodes = listOf(BackupEpisode(url = "/a/1/e1", name = "Ep 1")),
                    tracking = listOf(BackupAnimeTracking(syncId = 1, libraryId = 88L)),
                ),
            ),
            backupNovel = listOf(
                BackupNovel(source = 30L, url = "/n/1", title = "Novel 1"),
            ),
            backupCategories = listOf(BackupCategory(id = 1L, name = "M", order = 0L)),
            backupAnimeCategories = listOf(BackupCategory(id = 1L, name = "A", order = 0L)),
            backupNovelCategories = listOf(BackupCategory(id = 1L, name = "N", order = 0L)),
            backupSources = listOf(
                BackupSource(name = "InstalledManga", sourceId = 1L),
                BackupSource(name = "MissingMangaSrc", sourceId = 10L),
            ),
            backupAnimeSources = listOf(
                BackupAnimeSource(name = "MissingAnimeSrc", sourceId = 20L),
            ),
            backupNovelSources = listOf(
                BackupSource(name = "MissingNovelSrc", sourceId = 30L),
            ),
            backupPreferences = listOf(BackupPreference("k", BooleanPreferenceValue(true))),
            backupExtensions = listOf(BackupExtension("pkg.test", ByteArray(1024))),
            backupAchievements = listOf(BackupAchievement(id = "ach1", isUnlocked = true)),
            backupMangaExtensionRepo = listOf(
                BackupExtensionRepos("https://repo", "Repo", "R", "https://repo", "fp"),
            ),
            backupDiscoveryHidden = listOf(BackupDiscoveryHidden("manga", "t", 100L)),
            backupReelsFavorites = listOf(
                BackupReelsFavorite(
                    videoId = "v",
                    sourceId = 20L,
                    videoUrl = "https://v",
                    posterUrl = "https://p",
                ),
            ),
            backupCustomButton = listOf(BackupCustomButtons("B", false, 0L, "", "", "")),
            backupFeeds = listOf(BackupFeed(source = 1L)),
        )
        val raw = ProtoBuf.encodeToByteArray(Backup.serializer(), backup)

        val actual = validator().validateStream(ByteArrayInputStream(gzip(raw)))
        actual shouldBe fullDecodeResults(raw)
    }

    @Test
    fun `streaming validator matches full decode for legacy aniyomi backup`() {
        val legacy = LegacyBackup(
            backupManga = listOf(
                BackupManga(
                    source = 10L,
                    url = "/lm/1",
                    tracking = listOf(BackupTracking(syncId = 2, libraryId = 1L)),
                ),
            ),
            backupAnime = listOf(BackupAnime(source = 20L, url = "/la/1")),
            backupNovel = listOf(BackupNovel(source = 30L, url = "/ln/1")),
            backupCategories = listOf(BackupCategory(id = 1L, name = "MC", order = 0L)),
            backupAnimeCategories = listOf(BackupCategory(id = 2L, name = "AC", order = 0L)),
            backupSources = listOf(BackupSource("LegacyMangaMissing", 10L)),
            backupAnimeSources = listOf(BackupAnimeSource("LegacyAnimeMissing", 20L)),
            backupNovelSources = listOf(BackupSource("LegacyNovelMissing", 30L)),
            backupExtensions = listOf(BackupExtension("pkg.legacy", ByteArray(256))),
            backupMangaExtensionRepo = listOf(
                BackupExtensionRepos("https://r", "R", null, "https://r", "fp"),
            ),
            backupCustomButton = listOf(BackupCustomButtons("Btn", true, 1L, "", "", "")),
        )
        val raw = ProtoBuf.encodeToByteArray(LegacyBackup.serializer(), legacy)

        val actual = validator().validateStream(ByteArrayInputStream(raw))
        actual shouldBe fullDecodeResults(raw)
    }

    @Test
    fun `streaming validator matches full decode for tadami sister export with novels`() {
        val backup = Backup(
            isLegacy = false,
            backupManga = listOf(
                BackupManga(
                    source = 10L,
                    url = "/sm/1",
                    tracking = listOf(BackupTracking(syncId = 2, libraryId = 1L)),
                ),
            ),
            backupNovel = listOf(BackupNovel(source = 30L, url = "/sn/1")),
            backupAnime = listOf(BackupAnime(source = 20L, url = "/sa/1")),
            backupCategories = listOf(BackupCategory(id = 1L, name = "Shared", order = 0L)),
            backupSources = listOf(
                BackupSource("SisterMangaMissing", 10L),
                BackupSource("SisterNovelMissing", 30L),
            ),
            backupAnimeSources = listOf(BackupAnimeSource("SisterAnimeMissing", 20L)),
        )
        val out = ByteArrayOutputStream()
        BackupPayloadEmitter.emitSister(backup, ProtoBuf, out)
        val raw = out.toByteArray()

        val actual = validator().validateStream(ByteArrayInputStream(gzip(raw)))
        actual shouldBe fullDecodeResults(raw)
        actual.inspection.origin shouldBe BackupOrigin.TADAMI_SISTER
        actual.inspection.mangaCount shouldBe 1
        actual.inspection.novelCount shouldBe 1
        actual.inspection.animeCount shouldBe 1
    }

    @Test
    fun `streaming validator matches full decode for tachiyomiSY and legacySisterFallback`() {
        @Serializable
        data class SyPayload(
            @ProtoNumber(1) val manga: List<MihonBackupManga> = emptyList(),
            @ProtoNumber(2) val categories: List<BackupCategory> = emptyList(),
            @ProtoNumber(101) val sources: List<BackupSource> = emptyList(),
            @ProtoNumber(600) val savedSearches: List<String> = emptyList(),
        )
        val syBytes = ProtoBuf.encodeToByteArray(
            SyPayload.serializer(),
            SyPayload(
                manga = listOf(
                    MihonBackupManga(source = 3L, url = "/novel-by-source"),
                    MihonBackupManga(source = 1L, url = "/real-manga"),
                ),
                categories = listOf(BackupCategory(id = 1L, name = "Cat", order = 0L)),
                sources = listOf(
                    BackupSource("MangaInstalled", 1L),
                    BackupSource("NovelInstalled", 3L),
                ),
                savedSearches = listOf("isekai"),
            ),
        )

        val defaultResults = validator().validateStream(
            ByteArrayInputStream(syBytes),
            BackupImportPolicy.Default,
        )
        defaultResults shouldBe fullDecodeResults(syBytes, BackupImportPolicy.Default)
        defaultResults.inspection.origin shouldBe BackupOrigin.TACHIYOMI_SY
        defaultResults.inspection.hasAchievements shouldBe false
        defaultResults.inspection.ambiguousSourceIds shouldBe 1

        val fallbackPolicy = BackupImportPolicy(legacySisterFallback = true)
        val fallbackResults = validator().validateStream(
            ByteArrayInputStream(syBytes),
            fallbackPolicy,
        )
        fallbackResults shouldBe fullDecodeResults(syBytes, fallbackPolicy)
        fallbackResults.inspection.mangaCount shouldBe 1
        fallbackResults.inspection.novelCount shouldBe 1
    }

    @Test
    fun `streaming validator handles LNReader JSON container via fallback`() {
        val json = """[{"novelName":"Test Novel","novelUrl":"/n/1","sourceId":3}]"""
        val bytes = json.toByteArray()
        val actual = validator().validateStream(ByteArrayInputStream(bytes))
        actual shouldBe fullDecodeResults(bytes)
        actual.inspection.origin shouldBe BackupOrigin.LNREADER
        actual.inspection.novelCount shouldBe 1
    }

    @Test
    fun `streaming validator skips 25MB of embedded extension APKs without materializing them`() {
        val largeApk = ByteArray(5 * 1024 * 1024) { (it % 251).toByte() }
        val backup = Backup(
            isLegacy = false,
            backupManga = listOf(
                BackupManga(
                    source = 10L,
                    url = "/big/m",
                    tracking = listOf(BackupTracking(syncId = 2, libraryId = 5L)),
                ),
            ),
            backupSources = listOf(BackupSource("MissingExtManga", 10L)),
            backupExtensions = (1..5).map { BackupExtension("pkg.$it", largeApk) },
        )
        val raw = ProtoBuf.encodeToByteArray(Backup.serializer(), backup)
        val gz = gzip(raw)

        val res = validator().validateStream(
            ByteArrayInputStream(gz),
            expected = BackupContentSummary(mangaCount = 1, animeCount = 0, novelCount = 0, categoriesCount = 0),
        )
        res.inspection.mangaCount shouldBe 1
        res.inspection.hasExtensions shouldBe true
        res.missingSources shouldBe listOf("MissingExtManga")
        res.missingTrackers shouldBe listOf("AniList")
    }

    @Test
    fun `streaming validator rejects truncated gzip and expected mismatch`() {
        val backup = Backup(
            isLegacy = false,
            backupManga = listOf(BackupManga(source = 1L, url = "/m/1")),
        )
        val gz = gzip(ProtoBuf.encodeToByteArray(Backup.serializer(), backup))
        val truncated = gz.copyOf(gz.size / 2)

        shouldThrow<IllegalStateException> {
            validator().validateStream(ByteArrayInputStream(truncated))
        }
        shouldThrow<IllegalStateException> {
            validator().validateStream(
                ByteArrayInputStream(gz),
                expected = BackupContentSummary(mangaCount = 99, animeCount = 0, novelCount = 0, categoriesCount = 0),
            )
        }
        shouldThrow<IllegalStateException> {
            validator().validateStream(ByteArrayInputStream("not a protobuf".toByteArray()))
        }
    }
}
