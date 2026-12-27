package eu.kanade.tachiyomi.ui.reader.novel

import android.app.Application
import android.net.ConnectivityManager
import eu.kanade.domain.base.BasePreferences
import eu.kanade.domain.entries.novel.interactor.UpdateNovel
import eu.kanade.domain.items.novelchapter.interactor.SyncNovelChaptersWithSource
import eu.kanade.domain.source.novel.interactor.GetNovelIncognitoState
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.domain.track.model.AutoTrackState
import eu.kanade.domain.track.novel.interactor.TrackNovelChapter
import eu.kanade.domain.track.service.TrackPreferences
import eu.kanade.tachiyomi.data.download.novel.NovelDownloadManager
import eu.kanade.tachiyomi.data.translation.TranslationJob
import eu.kanade.tachiyomi.data.translation.TranslationProgressUpdate
import eu.kanade.tachiyomi.data.translation.TranslationQueueItem
import eu.kanade.tachiyomi.data.translation.TranslationQueueManager
import eu.kanade.tachiyomi.data.translation.TranslationStatus
import eu.kanade.tachiyomi.data.translation.profile.withTranslationProfile
import eu.kanade.tachiyomi.extension.novel.NovelExtensionManager
import eu.kanade.tachiyomi.extension.novel.runtime.NovelPluginAssetBindings
import eu.kanade.tachiyomi.network.NetworkHelper
import eu.kanade.tachiyomi.novelsource.NovelSource
import eu.kanade.tachiyomi.novelsource.model.SNovelChapter
import eu.kanade.tachiyomi.source.model.SManga
import eu.kanade.tachiyomi.source.novel.NovelSiteSource
import eu.kanade.tachiyomi.source.novel.NovelWebUrlSource
import eu.kanade.tachiyomi.test.PersistingPreferenceStore
import eu.kanade.tachiyomi.ui.reader.novel.SelectedTextAction
import eu.kanade.tachiyomi.ui.reader.novel.setting.NovelPageTransitionStyle
import eu.kanade.tachiyomi.ui.reader.novel.setting.NovelReaderPreferences
import eu.kanade.tachiyomi.ui.reader.novel.setting.NovelReaderSettings
import eu.kanade.tachiyomi.ui.reader.novel.setting.NovelReaderTheme
import eu.kanade.tachiyomi.ui.reader.novel.setting.NovelTtsHighlightMode
import eu.kanade.tachiyomi.ui.reader.novel.translation.DeepSeekModelsService
import eu.kanade.tachiyomi.ui.reader.novel.translation.DeepSeekTranslationService
import eu.kanade.tachiyomi.ui.reader.novel.translation.GeminiTranslationCacheEntry
import eu.kanade.tachiyomi.ui.reader.novel.translation.GeminiTranslationService
import eu.kanade.tachiyomi.ui.reader.novel.translation.GoogleTranslationService
import eu.kanade.tachiyomi.ui.reader.novel.translation.NOVEL_TRANSLATION_EXTRACTOR_VERSION
import eu.kanade.tachiyomi.ui.reader.novel.translation.NovelReaderTranslationDiskCacheStore
import eu.kanade.tachiyomi.ui.reader.novel.translation.OpenRouterModelsService
import eu.kanade.tachiyomi.ui.reader.novel.translation.OpenRouterTranslationService
import eu.kanade.tachiyomi.ui.reader.novel.translation.translationCacheModelId
import eu.kanade.tachiyomi.ui.reader.setting.ReaderPreferences
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.kotest.matchers.types.shouldBeInstanceOf
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.justRun
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.verify
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.yield
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Isolated
import tachiyomi.core.common.preference.InMemoryPreferenceStore
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.domain.achievement.repository.ActivityDataRepository
import tachiyomi.domain.category.novel.interactor.GetNovelCategories
import tachiyomi.domain.category.novel.repository.NovelCategoryRepository
import tachiyomi.domain.download.service.DownloadPreferences
import tachiyomi.domain.entries.novel.interactor.GetNovel
import tachiyomi.domain.entries.novel.model.Novel
import tachiyomi.domain.entries.novel.model.NovelUpdate
import tachiyomi.domain.entries.novel.repository.NovelRepository
import tachiyomi.domain.history.novel.model.NovelHistory
import tachiyomi.domain.history.novel.model.NovelHistoryUpdate
import tachiyomi.domain.history.novel.model.NovelHistoryWithRelations
import tachiyomi.domain.history.novel.repository.NovelHistoryRepository
import tachiyomi.domain.items.novelchapter.model.NovelChapter
import tachiyomi.domain.items.novelchapter.model.NovelChapterUpdate
import tachiyomi.domain.items.novelchapter.repository.NovelChapterRepository
import tachiyomi.domain.library.novel.LibraryNovel
import tachiyomi.domain.series.novel.interactor.GetNovelSeriesWithEntries
import tachiyomi.domain.source.novel.model.StubNovelSource
import tachiyomi.domain.source.novel.service.NovelSourceManager
import tachiyomi.domain.translation.profile.ConnectionProfile
import tachiyomi.domain.translation.profile.ModelSelection
import tachiyomi.domain.translation.profile.ProfileAuth
import tachiyomi.domain.translation.profile.ProfileCatalog
import tachiyomi.domain.translation.profile.TranslationLanguages
import tachiyomi.domain.translation.profile.TranslationProfile
import tachiyomi.domain.translation.profile.TranslationProfileRepository
import tachiyomi.domain.translation.profile.TranslationProtocol
import tachiyomi.domain.translation.repository.TranslationRunRepository
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.fullType
import uy.kohesive.injekt.api.get
import java.util.Collections

@Isolated
class NovelReaderScreenModelTest {
    private val activeScreenModels = mutableListOf<NovelReaderScreenModel>()
    private val syncNovelChaptersWithSource = mockk<SyncNovelChaptersWithSource>(relaxed = true)
    private val geminiTranslationService = mockk<GeminiTranslationService>(relaxed = true)
    private val openRouterTranslationService = mockk<OpenRouterTranslationService>(relaxed = true)
    private val openRouterModelsService = mockk<OpenRouterModelsService>(relaxed = true)
    private val deepSeekTranslationService = mockk<DeepSeekTranslationService>(relaxed = true)
    private val deepSeekModelsService = mockk<DeepSeekModelsService>(relaxed = true)
    private val getNovelSeriesWithEntries = mockk<GetNovelSeriesWithEntries>(relaxed = true)
    private val googleTranslationService = mockk<GoogleTranslationService>(relaxed = true)
    private val translationQueueUpdates = MutableSharedFlow<TranslationProgressUpdate>(extraBufferCapacity = 16)
    private val translationQueueActiveTranslation = MutableStateFlow<TranslationQueueItem?>(null)
    private val translationQueueItems = MutableStateFlow<List<TranslationQueueItem>>(emptyList())
    private val translationRunRepository = mockk<TranslationRunRepository>(relaxed = true).also {
        coEvery { it.getByChapterId(any()) } returns null
    }
    private val translationQueueManager = mockk<TranslationQueueManager>(relaxed = true).also {
        every { it.progressUpdates } returns translationQueueUpdates
        every { it.observeProgress(any()) } returns translationQueueUpdates
        every { it.repository } returns translationRunRepository
        every { it.activeTranslation } returns translationQueueActiveTranslation
        every { it.queue } returns translationQueueItems
        coEvery { it.hasPendingOrActive(any()) } returns false
    }

    @AfterEach
    fun tearDown() {
        runBlocking {
            activeScreenModels.forEach {
                it.onDispose()
                it.awaitDisposalCleanup()
            }
            yield()
        }
        activeScreenModels.clear()
        NovelReaderChapterPrefetchCache.clear()
        NovelReaderTranslationDiskCacheStore.clear()
        io.mockk.unmockkAll()
        Dispatchers.resetMain()
    }

    @BeforeEach
    fun setupPerTestEnvironment() {
        Dispatchers.setMain(Dispatchers.Unconfined)
        ensureReaderScreenModelDependencies()
    }

    @Test
    fun `loads chapter html from source`() {
        runBlocking {
            val novel = Novel.create().copy(id = 1L, source = 10L, title = "Novel")
            val chapter = NovelChapter.create().copy(
                id = 5L,
                novelId = 1L,
                name = "Chapter 1",
                url = "https://example.org/ch1",
            )

            val screenModel = trackedNovelReaderScreenModel(
                chapterId = chapter.id,
                novelChapterRepository = FakeNovelChapterRepository(chapter),
                getNovel = GetNovel(FakeNovelRepository(novel)),
                sourceManager = FakeNovelSourceManager(sourceId = novel.source, chapterHtml = "<p>Hello</p>"),
                pluginAssetBindings = emptyPluginAssetBindings(),
                novelReaderPreferences = createNovelReaderPreferences(),
                isSystemDark = { false },
            )

            withTimeout(5_000) {
                while (screenModel.state.value is NovelReaderScreenModel.State.Loading) {
                    yield()
                }
            }

            val state = screenModel.state.value
            state.shouldBeInstanceOf<NovelReaderScreenModel.State.Success>()
            state.html.contains("Hello") shouldBe true
            state.lastSavedIndex shouldBe 0
            Unit
        }
    }

    @Test
    fun `webview javascript stays enabled for selected text translation`() {
        runBlocking {
            ensureReaderScreenModelDependencies()
            val novel = Novel.create().copy(id = 1L, source = 10L, title = "Novel")
            val chapter = NovelChapter.create().copy(
                id = 5L,
                novelId = 1L,
                name = "Chapter 1",
                url = "https://example.org/ch1",
            )

            val screenModel = trackedNovelReaderScreenModel(
                chapterId = chapter.id,
                novelChapterRepository = FakeNovelChapterRepository(chapter),
                getNovel = GetNovel(FakeNovelRepository(novel)),
                sourceManager = FakeNovelSourceManager(sourceId = novel.source, chapterHtml = "<p>Hello</p>"),
                pluginAssetBindings = emptyPluginAssetBindings(),
                novelReaderPreferences = createNovelReaderPreferences(
                    selectedTextTranslationEnabled = true,
                ),
                isSystemDark = { false },
            )

            withTimeout(1_000) {
                while (screenModel.state.value is NovelReaderScreenModel.State.Loading) {
                    yield()
                }
            }

            val state = screenModel.state.value.shouldBeInstanceOf<NovelReaderScreenModel.State.Success>()
            state.enableJs shouldBe true
        }
    }

    @Test
    fun `clear chapter transient state resets chapter scoped data`() {
        runBlocking {
            val novel = Novel.create().copy(id = 1L, source = 10L, title = "Novel")
            val chapter = NovelChapter.create().copy(
                id = 5L,
                novelId = 1L,
                name = "Chapter 1",
                url = "https://example.org/ch1",
            )

            val screenModel = trackedNovelReaderScreenModel(
                chapterId = chapter.id,
                novelChapterRepository = FakeNovelChapterRepository(chapter),
                getNovel = GetNovel(FakeNovelRepository(novel)),
                sourceManager = FakeNovelSourceManager(sourceId = novel.source, chapterHtml = "<p>Hello</p>"),
                pluginAssetBindings = emptyPluginAssetBindings(),
                novelReaderPreferences = createNovelReaderPreferences(),
                isSystemDark = { false },
            )

            withTimeout(1_000) {
                while (screenModel.state.value is NovelReaderScreenModel.State.Loading) {
                    yield()
                }
            }

            val successState = screenModel.state.value.shouldBeInstanceOf<NovelReaderScreenModel.State.Success>()
            val sentinelTime = 123L
            val model = NovelReaderContentModel(
                canonicalHtml = "<p>stale</p>",
                chapterWebUrl = "https://example.org/ch1",
                novelUrl = "https://example.org/novel",
                pluginSite = "site",
            )
            model.parsedRichContentResult = NovelRichContentParseResult(
                blocks = emptyList(),
                unsupportedFeaturesDetected = false,
            )
            setPrivateField(screenModel, "contentModel", model)
            val holder = NovelReaderTranslationHolder { emptyList() }
            holder.put("gemini", mapOf(0 to "g"))
            holder.put("google", mapOf(0 to "g"))
            setPrivateField(screenModel, "translationHolder", holder)
            getPrivateField<NovelTranslationController>(screenModel, "translationController")
                .restoreFromReaderState(
                    gemini = NovelReaderScreenModel.State.ReaderGeminiState(
                        isGeminiTranslating = true,
                        geminiTranslationProgress = 77,
                        isGeminiTranslationVisible = true,
                        hasGeminiTranslationCache = true,
                        geminiLogs = listOf("gemini"),
                    ),
                    google = NovelReaderScreenModel.State.ReaderGoogleState(
                        isGoogleTranslating = true,
                        googleTranslationProgress = 88,
                        isGoogleTranslationVisible = true,
                        hasGoogleTranslationCache = true,
                        googleLogs = listOf("google"),
                    ),
                )
            setPrivateField(screenModel, "hasTriggeredNextChapterPrefetch", true)
            setPrivateField(
                getPrivateField<Any>(screenModel, "translationBatchExecutor"),
                "hasTriggeredNextChapterGeminiPrefetch",
                true,
            )
            setPrivateField(
                getPrivateField<Any>(screenModel, "translationController"),
                "hasTriggeredGeminiAutoStart",
                true,
            )
            setPrivateField(screenModel, "attemptedJaomixPages", mutableSetOf(1))
            setPrivateField(
                getPrivateField<Any>(screenModel, "progressPersistenceController"),
                "chapterReadStartTimeMs",
                sentinelTime,
            )

            invokePrivateClearChapterTransientState(screenModel)

            getPrivateFieldOrNull<NovelReaderContentModel>(screenModel, "contentModel") shouldBe null
            getPrivateField<NovelReaderTranslationHolder>(screenModel, "translationHolder").isEmpty("gemini") shouldBe
                true
            getPrivateField<NovelReaderTranslationHolder>(screenModel, "translationHolder").isEmpty("google") shouldBe
                true
            val translationState =
                getPrivateField<NovelTranslationController>(screenModel, "translationController").snapshot()
            translationState.geminiLogs shouldBe emptyList()
            translationState.googleLogs shouldBe emptyList()
            translationState.isGeminiTranslating shouldBe false
            translationState.isGoogleTranslating shouldBe false
            translationState.isGeminiTranslationVisible shouldBe false
            translationState.isGoogleTranslationVisible shouldBe false
            translationState.hasGeminiTranslationCache shouldBe false
            translationState.hasGoogleTranslationCache shouldBe false
            translationState.geminiTranslationProgress shouldBe 0
            translationState.googleTranslationProgress shouldBe 0
            getPrivateField<Boolean>(screenModel, "hasTriggeredNextChapterPrefetch") shouldBe false
            getPrivateField<Boolean>(
                getPrivateField<Any>(screenModel, "translationBatchExecutor"),
                "hasTriggeredNextChapterGeminiPrefetch",
            ) shouldBe false
            getPrivateField<Boolean>(
                getPrivateField<Any>(screenModel, "translationController"),
                "hasTriggeredGeminiAutoStart",
            ) shouldBe false
            getPrivateField<MutableSet<Int>>(screenModel, "attemptedJaomixPages") shouldBe emptySet()
            (
                getPrivateField<Long>(
                    getPrivateField<Any>(screenModel, "progressPersistenceController"),
                    "chapterReadStartTimeMs",
                ) > sentinelTime
                ) shouldBe true
        }
    }

    @Test
    fun `loads chapter text off caller thread to avoid main-thread blocking`() {
        runBlocking {
            val callerThreadId = Thread.currentThread().id
            var sourceCallThreadId: Long? = null

            val novel = Novel.create().copy(id = 1L, source = 10L, title = "Novel")
            val chapter = NovelChapter.create().copy(
                id = 5L,
                novelId = 1L,
                name = "Chapter 1",
                url = "https://example.org/ch1",
            )

            val sourceManager = FakeNovelSourceManager(
                sourceId = novel.source,
                chapterHtml = "<p>Hello</p>",
                onGetChapterText = { sourceCallThreadId = Thread.currentThread().id },
            )

            val screenModel = trackedNovelReaderScreenModel(
                chapterId = chapter.id,
                novelChapterRepository = FakeNovelChapterRepository(chapter),
                getNovel = GetNovel(FakeNovelRepository(novel)),
                sourceManager = sourceManager,
                pluginAssetBindings = emptyPluginAssetBindings(),
                novelReaderPreferences = createNovelReaderPreferences(),
                isSystemDark = { false },
            )

            withTimeout(1_000) {
                while (screenModel.state.value is NovelReaderScreenModel.State.Loading) {
                    yield()
                }
            }

            (sourceCallThreadId == callerThreadId) shouldBe false
        }
    }

    @Test
    fun `gemini log updates do not rebuild translated content`() {
        runBlocking {
            val novel = Novel.create().copy(id = 1L, source = 10L, title = "Novel")
            val chapter = NovelChapter.create().copy(
                id = 5L,
                novelId = 1L,
                name = "Chapter 1",
                url = "https://example.org/ch1",
            )
            val novelReaderPreferences = createNovelReaderPreferences().also {
                it.geminiEnabled().set(true)
            }

            val screenModel = trackedNovelReaderScreenModel(
                chapterId = chapter.id,
                novelChapterRepository = FakeNovelChapterRepository(chapter),
                getNovel = GetNovel(FakeNovelRepository(novel)),
                sourceManager = FakeNovelSourceManager(
                    sourceId = novel.source,
                    chapterHtml = "<p>Hello</p><p>World</p>",
                ),
                pluginAssetBindings = emptyPluginAssetBindings(),
                novelReaderPreferences = novelReaderPreferences,
                isSystemDark = { false },
            )

            withTimeout(1_000) {
                while (screenModel.state.value is NovelReaderScreenModel.State.Loading) {
                    yield()
                }
            }

            // Wait for the actual initial cache restore, which may otherwise clear the manually
            // installed holder below after State.Success has already become visible.
            val initialState = screenModel.state.value.shouldBeInstanceOf<NovelReaderScreenModel.State.Success>()
            getPrivateField<NovelTranslationController>(screenModel, "translationController")
                .restoreGeminiTranslationFromCache(chapter.id, initialState.readerSettings).join()
            val successState = screenModel.state.value.shouldBeInstanceOf<NovelReaderScreenModel.State.Success>()
            val translatedByIndex = (successState.textBlocks.indices).associateWith { index ->
                "Translated $index"
            }
            val holder = NovelReaderTranslationHolder { successState.textBlocks }
            holder.put("gemini", translatedByIndex)
            setPrivateField(screenModel, "translationHolder", holder)
            getPrivateField<NovelTranslationController>(screenModel, "translationController")
                .restoreFromReaderState(
                    gemini = NovelReaderScreenModel.State.ReaderGeminiState(
                        isGeminiTranslating = false,
                        geminiTranslationProgress = 100,
                        isGeminiTranslationVisible = true,
                        hasGeminiTranslationCache = true,
                    ),
                    google = NovelReaderScreenModel.State.ReaderGoogleState(),
                )
            // Republishing identical settings: a changed generation fingerprint clears the holder.
            invokePrivateUpdateContent(screenModel, successState.readerSettings)

            val before = screenModel.state.value.shouldBeInstanceOf<NovelReaderScreenModel.State.Success>()
            val beforeContentBlocks = before.contentBlocks
            before.contentBlocks.any { block ->
                (block as? NovelReaderScreenModel.ContentBlock.Text)?.text?.startsWith("Translated") == true
            } shouldBe true

            screenModel.addAiTranslationLog("Gemini UI log")

            val after = screenModel.state.value.shouldBeInstanceOf<NovelReaderScreenModel.State.Success>()
            after.geminiLogs.firstOrNull() shouldBe "Gemini UI log"
            (after.contentBlocks === beforeContentBlocks) shouldBe true
        }
    }

    @Test
    fun `starting gemini translation queues background work`() {
        runBlocking {
            mockkObject(TranslationJob.Companion)
            every { TranslationJob.isRunning(any()) } returns false
            justRun { TranslationJob.runImmediately(any()) }

            val novel = Novel.create().copy(id = 1L, source = 10L, title = "Novel")
            val chapter = NovelChapter.create().copy(
                id = 5L,
                novelId = 1L,
                name = "Chapter 1",
                url = "https://example.org/ch1",
            )

            val prefs = createNovelReaderPreferences().also {
                it.geminiEnabled().set(true)
                it.geminiApiKey().set("test-key")
            }

            val screenModel = trackedNovelReaderScreenModel(
                chapterId = chapter.id,
                novelChapterRepository = FakeNovelChapterRepository(chapter),
                getNovel = GetNovel(FakeNovelRepository(novel)),
                sourceManager = FakeNovelSourceManager(
                    sourceId = novel.source,
                    chapterHtml = "<p>Hello</p><p>World</p>",
                ),
                pluginAssetBindings = emptyPluginAssetBindings(),
                novelReaderPreferences = prefs,
                isSystemDark = { false },
            )

            withTimeout(1_000) {
                while (screenModel.state.value is NovelReaderScreenModel.State.Loading) {
                    yield()
                }
            }

            screenModel.startGeminiTranslation()

            val state = screenModel.state.value.shouldBeInstanceOf<NovelReaderScreenModel.State.Success>()
            state.isGeminiTranslating shouldBe true
            state.geminiTranslationProgress shouldBe 0
            state.isGeminiTranslationVisible shouldBe false

            coVerify(timeout = 1_000) {
                translationQueueManager.enqueueChapters(listOf(chapter.id), novel.id, any(), any())
            }
        }
    }

    @Test
    fun `stopping gemini translation cancels queue work`() {
        runBlocking {
            mockkObject(TranslationJob.Companion)
            every { TranslationJob.isRunning(any()) } returns true
            justRun { TranslationJob.stop(any()) }
            justRun { TranslationJob.runImmediately(any()) }

            val novel = Novel.create().copy(id = 1L, source = 10L, title = "Novel")
            val chapter = NovelChapter.create().copy(
                id = 5L,
                novelId = 1L,
                name = "Chapter 1",
                url = "https://example.org/ch1",
            )

            val prefs = createNovelReaderPreferences().also {
                it.geminiEnabled().set(true)
                it.geminiApiKey().set("test-key")
            }

            coEvery { translationQueueManager.cancelChapter(chapter.id) } returns true
            coEvery { translationQueueManager.hasNext() } returns false

            val screenModel = trackedNovelReaderScreenModel(
                chapterId = chapter.id,
                novelChapterRepository = FakeNovelChapterRepository(chapter),
                getNovel = GetNovel(FakeNovelRepository(novel)),
                sourceManager = FakeNovelSourceManager(
                    sourceId = novel.source,
                    chapterHtml = "<p>Hello</p><p>World</p>",
                ),
                pluginAssetBindings = emptyPluginAssetBindings(),
                novelReaderPreferences = prefs,
                isSystemDark = { false },
            )

            withTimeout(1_000) {
                while (screenModel.state.value is NovelReaderScreenModel.State.Loading) {
                    yield()
                }
            }

            screenModel.startGeminiTranslation()
            screenModel.stopGeminiTranslation()

            coVerify(timeout = 1_000) {
                translationQueueManager.cancelChapter(chapter.id)
            }

            val state = screenModel.state.value.shouldBeInstanceOf<NovelReaderScreenModel.State.Success>()
            state.isGeminiTranslating shouldBe false
            state.geminiTranslationProgress shouldBe 0
        }
    }

    @Test
    fun `re-starting gemini translation after completion processes second completion event`() {
        runBlocking {
            mockkObject(TranslationJob.Companion)
            every { TranslationJob.isRunning(any()) } returns false
            justRun { TranslationJob.runImmediately(any()) }
            justRun { TranslationJob.stop(any()) }

            val novel = Novel.create().copy(id = 1L, source = 10L, title = "Novel")
            val chapter = NovelChapter.create().copy(
                id = 5L,
                novelId = 1L,
                name = "Chapter 1",
                url = "https://example.org/ch1",
            )

            val prefs = createNovelReaderPreferences().also {
                it.geminiEnabled().set(true)
                it.geminiApiKey().set("test-key")
            }

            val screenModel = trackedNovelReaderScreenModel(
                chapterId = chapter.id,
                novelChapterRepository = FakeNovelChapterRepository(chapter),
                getNovel = GetNovel(FakeNovelRepository(novel)),
                sourceManager = FakeNovelSourceManager(
                    sourceId = novel.source,
                    chapterHtml = "<p>Hello</p><p>World</p>",
                ),
                pluginAssetBindings = emptyPluginAssetBindings(),
                novelReaderPreferences = prefs,
                isSystemDark = { false },
            )

            withTimeout(1_000) {
                while (screenModel.state.value is NovelReaderScreenModel.State.Loading) {
                    yield()
                }
            }
            val initialState = screenModel.state.value.shouldBeInstanceOf<NovelReaderScreenModel.State.Success>()

            NovelReaderTranslationDiskCacheStore.put(
                GeminiTranslationCacheEntry(
                    chapterId = chapter.id,
                    translatedByIndex = mapOf(0 to "Translated hello", 1 to "Translated world"),
                    provider = initialState.readerSettings.translationProvider,
                    model = initialState.readerSettings.translationCacheModelId(),
                    sourceLang = initialState.readerSettings.geminiSourceLang,
                    targetLang = initialState.readerSettings.geminiTargetLang,
                    promptMode = initialState.readerSettings.geminiPromptMode,
                    stylePreset = initialState.readerSettings.geminiStylePreset,
                    extractorVersion = NOVEL_TRANSLATION_EXTRACTOR_VERSION,
                ),
            )

            // First translation cycle
            screenModel.startGeminiTranslation()
            withTimeout(1_000) {
                while ((screenModel.state.value as? NovelReaderScreenModel.State.Success)?.isGeminiTranslating !=
                    true
                ) {
                    yield()
                }
            }

            translationQueueUpdates.emit(
                TranslationProgressUpdate(
                    chapterId = chapter.id,
                    novelId = novel.id,
                    status = TranslationStatus.COMPLETED,
                    progress = 100,
                    currentChunk = 0,
                    totalChunks = 0,
                    chapterName = chapter.name,
                    errorMessage = null,
                ),
            )
            withTimeout(1_000) {
                while ((screenModel.state.value as? NovelReaderScreenModel.State.Success)?.isGeminiTranslating !=
                    false
                ) {
                    yield()
                }
            }

            // Second translation cycle — subscription must be alive
            screenModel.startGeminiTranslation()
            withTimeout(1_000) {
                while ((screenModel.state.value as? NovelReaderScreenModel.State.Success)?.isGeminiTranslating !=
                    true
                ) {
                    yield()
                }
            }

            translationQueueUpdates.emit(
                TranslationProgressUpdate(
                    chapterId = chapter.id,
                    novelId = novel.id,
                    status = TranslationStatus.COMPLETED,
                    progress = 100,
                    currentChunk = 0,
                    totalChunks = 0,
                    chapterName = chapter.name,
                    errorMessage = null,
                ),
            )
            withTimeout(1_000) {
                while ((screenModel.state.value as? NovelReaderScreenModel.State.Success)?.isGeminiTranslating !=
                    false
                ) {
                    yield()
                }
            }

            val state = screenModel.state.value.shouldBeInstanceOf<NovelReaderScreenModel.State.Success>()
            state.isGeminiTranslating shouldBe false
        }
    }

    @Test
    fun `completed gemini queue updates restore cached translation into reader`() {
        runBlocking {
            val novel = Novel.create().copy(id = 1L, source = 10L, title = "Novel")
            val chapter = NovelChapter.create().copy(
                id = 5L,
                novelId = 1L,
                name = "Chapter 1",
                url = "https://example.org/ch1",
            )

            val prefs = createNovelReaderPreferences().also {
                it.geminiEnabled().set(true)
                it.geminiApiKey().set("test-key")
            }

            val screenModel = trackedNovelReaderScreenModel(
                chapterId = chapter.id,
                novelChapterRepository = FakeNovelChapterRepository(chapter),
                getNovel = GetNovel(FakeNovelRepository(novel)),
                sourceManager = FakeNovelSourceManager(
                    sourceId = novel.source,
                    chapterHtml = "<p>Hello</p><p>World</p>",
                ),
                pluginAssetBindings = emptyPluginAssetBindings(),
                novelReaderPreferences = prefs,
                isSystemDark = { false },
            )

            withTimeout(5_000) {
                while (screenModel.state.value is NovelReaderScreenModel.State.Loading) {
                    yield()
                }
            }
            yield()

            val initialState = screenModel.state.value.shouldBeInstanceOf<NovelReaderScreenModel.State.Success>()
            // The prepended chapter heading is a text block too: the cache contract demands full
            // source coverage, so the entry must span every parsed block, not just the paragraphs.
            NovelReaderTranslationDiskCacheStore.put(
                GeminiTranslationCacheEntry(
                    chapterId = chapter.id,
                    translatedByIndex = initialState.textBlocks.indices.associateWith { index ->
                        if (index == 1) "Translated hello" else "Translated block $index"
                    },
                    provider = initialState.readerSettings.translationProvider,
                    model = initialState.readerSettings.translationCacheModelId(),
                    sourceLang = initialState.readerSettings.geminiSourceLang,
                    targetLang = initialState.readerSettings.geminiTargetLang,
                    promptMode = initialState.readerSettings.geminiPromptMode,
                    stylePreset = initialState.readerSettings.geminiStylePreset,
                    extractorVersion = NOVEL_TRANSLATION_EXTRACTOR_VERSION,
                ),
            )

            translationQueueUpdates.emit(
                TranslationProgressUpdate(
                    chapterId = chapter.id,
                    novelId = novel.id,
                    status = TranslationStatus.COMPLETED,
                    progress = 100,
                    currentChunk = 0,
                    totalChunks = 0,
                    chapterName = chapter.name,
                    errorMessage = null,
                ),
            )

            withTimeout(1_000) {
                while ((screenModel.state.value as? NovelReaderScreenModel.State.Success)?.hasGeminiTranslationCache !=
                    true
                ) {
                    yield()
                }
            }
            // The cache flag lands before the asynchronous content rebuild publishes translated blocks.
            withTimeout(1_000) {
                while ((screenModel.state.value as? NovelReaderScreenModel.State.Success)?.contentBlocks
                        ?.filterIsInstance<NovelReaderScreenModel.ContentBlock.Text>()
                        ?.any { it.text == "Translated hello" } != true
                ) {
                    yield()
                }
            }

            val state = screenModel.state.value.shouldBeInstanceOf<NovelReaderScreenModel.State.Success>()
            state.isGeminiTranslating shouldBe false
            state.isGeminiTranslationVisible shouldBe true
            state.hasGeminiTranslationCache shouldBe true
            state.contentBlocks.filterIsInstance<NovelReaderScreenModel.ContentBlock.Text>()
                .map { it.text }
                .any { it == "Translated hello" } shouldBe true
        }
    }

    @Test
    fun `tts prefers translated text even when translation is hidden`() {
        runBlocking {
            val novel = Novel.create().copy(id = 1L, source = 10L, title = "Novel")
            val chapter = NovelChapter.create().copy(
                id = 5L,
                novelId = 1L,
                name = "Chapter 1",
                url = "https://example.org/ch1",
            )

            val screenModel = trackedNovelReaderScreenModel(
                chapterId = chapter.id,
                novelChapterRepository = FakeNovelChapterRepository(chapter),
                getNovel = GetNovel(FakeNovelRepository(novel)),
                sourceManager = FakeNovelSourceManager(
                    sourceId = novel.source,
                    chapterHtml = "<h1>Original title</h1><p>Original paragraph</p>",
                ),
                pluginAssetBindings = emptyPluginAssetBindings(),
                novelReaderPreferences = createNovelReaderPreferences(),
                isSystemDark = { false },
            )

            withTimeout(1_000) {
                while (screenModel.state.value is NovelReaderScreenModel.State.Loading) {
                    yield()
                }
            }

            val state = screenModel.state.value.shouldBeInstanceOf<NovelReaderScreenModel.State.Success>()
            val settings = state.readerSettings.copy(
                geminiEnabled = true,
                ttsPreferTranslatedText = true,
                ttsReadChapterTitle = false,
            )
            val originalBlocks = listOf(
                NovelReaderScreenModel.ContentBlock.Text("Original paragraph"),
            )
            val richBlocks = listOf(
                NovelRichContentBlock.Paragraph(
                    segments = listOf(NovelRichTextSegment("Original paragraph")),
                ),
            )

            setPrivateField(screenModel, "currentChapter", chapter)
            val holder = NovelReaderTranslationHolder { emptyList() }
            holder.put("gemini", mapOf(0 to "Переведенный абзац"))
            setPrivateField(screenModel, "translationHolder", holder)
            setPrivateField(screenModel, "translationHolderChapterId", chapter.id)
            // TTS reads the durable artifact, not the resident holder.
            NovelReaderTranslationDiskCacheStore.put(
                GeminiTranslationCacheEntry(
                    chapterId = chapter.id,
                    translatedByIndex = mapOf(0 to "Переведенный абзац"),
                    provider = settings.translationProvider,
                    model = settings.translationCacheModelId(),
                    sourceLang = settings.geminiSourceLang,
                    targetLang = settings.geminiTargetLang,
                    promptMode = settings.geminiPromptMode,
                    stylePreset = settings.geminiStylePreset,
                    extractorVersion = NOVEL_TRANSLATION_EXTRACTOR_VERSION,
                ),
            )
            getPrivateField<NovelTranslationController>(screenModel, "translationController")
                .restoreFromReaderState(
                    gemini = NovelReaderScreenModel.State.ReaderGeminiState(isGeminiTranslationVisible = false),
                    google = NovelReaderScreenModel.State.ReaderGoogleState(),
                )

            val translatedModel = invokePrivateResolveTranslatedTtsChapterModel(
                target = screenModel,
                chapterId = chapter.id,
                chapterTitle = chapter.name,
                originalContentBlocks = originalBlocks,
                richContentBlocks = richBlocks,
                settings = settings,
            )

            val resolvedTranslatedModel = translatedModel ?: error("Expected translated TTS model")
            resolvedTranslatedModel.utterances.map { it.text } shouldBe listOf("Переведенный абзац")
        }
    }

    @Test
    fun `tts prefers google translated text even when rich content exists`() {
        runBlocking {
            val novel = Novel.create().copy(id = 1L, source = 10L, title = "Novel")
            val chapter = NovelChapter.create().copy(
                id = 5L,
                novelId = 1L,
                name = "Chapter 1",
                url = "https://example.org/ch1",
            )

            val screenModel = trackedNovelReaderScreenModel(
                chapterId = chapter.id,
                novelChapterRepository = FakeNovelChapterRepository(chapter),
                getNovel = GetNovel(FakeNovelRepository(novel)),
                sourceManager = FakeNovelSourceManager(
                    sourceId = novel.source,
                    chapterHtml = "<h1>Original title</h1><p>Original paragraph</p>",
                ),
                pluginAssetBindings = emptyPluginAssetBindings(),
                novelReaderPreferences = createNovelReaderPreferences(),
                isSystemDark = { false },
            )

            withTimeout(1_000) {
                while (screenModel.state.value is NovelReaderScreenModel.State.Loading) {
                    yield()
                }
            }

            val state = screenModel.state.value.shouldBeInstanceOf<NovelReaderScreenModel.State.Success>()
            val settings = state.readerSettings.copy(
                googleTranslationEnabled = true,
                ttsPreferTranslatedText = false,
                ttsReadChapterTitle = false,
            )
            val originalBlocks = listOf(
                NovelReaderScreenModel.ContentBlock.Text("Original paragraph"),
            )
            val richBlocks = listOf(
                NovelRichContentBlock.Heading(
                    level = 1,
                    segments = listOf(NovelRichTextSegment("Original title")),
                ),
                NovelRichContentBlock.Paragraph(
                    segments = listOf(NovelRichTextSegment("Original paragraph")),
                ),
            )

            setPrivateField(screenModel, "currentChapter", chapter)
            val holder = NovelReaderTranslationHolder { emptyList() }
            holder.put("google", mapOf(0 to "Переведенный абзац"))
            setPrivateField(screenModel, "translationHolder", holder)
            setPrivateField(screenModel, "translationHolderChapterId", chapter.id)
            getPrivateField<NovelTranslationController>(screenModel, "translationController")
                .restoreFromReaderState(
                    gemini = NovelReaderScreenModel.State.ReaderGeminiState(),
                    google = NovelReaderScreenModel.State.ReaderGoogleState(isGoogleTranslationVisible = true),
                )

            val translatedModel = invokePrivateResolveTranslatedTtsChapterModel(
                target = screenModel,
                chapterId = chapter.id,
                chapterTitle = chapter.name,
                originalContentBlocks = originalBlocks,
                richContentBlocks = richBlocks,
                settings = settings,
            )

            val resolvedTranslatedModel = translatedModel ?: error("Expected translated TTS model")
            resolvedTranslatedModel.utterances.map { it.text } shouldBe listOf("Переведенный абзац")
        }
    }

    @Test
    fun `update content syncs translated preference into tts controller`() {
        runBlocking {
            val novel = Novel.create().copy(id = 1L, source = 10L, title = "Novel")
            val chapter = NovelChapter.create().copy(
                id = 5L,
                novelId = 1L,
                name = "Chapter 1",
                url = "https://example.org/ch1",
            )

            val screenModel = trackedNovelReaderScreenModel(
                chapterId = chapter.id,
                novelChapterRepository = FakeNovelChapterRepository(chapter),
                getNovel = GetNovel(FakeNovelRepository(novel)),
                sourceManager = FakeNovelSourceManager(
                    sourceId = novel.source,
                    chapterHtml = "<p>Original paragraph</p>",
                ),
                pluginAssetBindings = emptyPluginAssetBindings(),
                novelReaderPreferences = createNovelReaderPreferences(),
                isSystemDark = { false },
            )

            withTimeout(1_000) {
                while (screenModel.state.value is NovelReaderScreenModel.State.Loading) {
                    yield()
                }
            }

            val state = screenModel.state.value.shouldBeInstanceOf<NovelReaderScreenModel.State.Success>()
            val holder = NovelReaderTranslationHolder { emptyList() }
            holder.put("google", mapOf(0 to "Переведённый абзац"))
            setPrivateField(screenModel, "translationHolder", holder)
            getPrivateField<NovelTranslationController>(screenModel, "translationController")
                .restoreFromReaderState(
                    gemini = NovelReaderScreenModel.State.ReaderGeminiState(),
                    google = NovelReaderScreenModel.State.ReaderGoogleState(isGoogleTranslationVisible = true),
                )

            invokePrivateUpdateContent(
                target = screenModel,
                settings = state.readerSettings.copy(googleTranslationEnabled = true),
            )

            val ttsController = getPrivateField<Any>(screenModel, "ttsController")
            val ttsSessionController = getPrivateField<Any>(ttsController, "ttsSessionController")
            getPrivateField<Boolean>(ttsSessionController, "preferredTranslatedText") shouldBe true
        }
    }

    @Test
    fun `update content keeps runtime resolved tts engine when preference is blank`() {
        runBlocking {
            val novel = Novel.create().copy(id = 1L, source = 10L, title = "Novel")
            val chapter = NovelChapter.create().copy(
                id = 5L,
                novelId = 1L,
                name = "Chapter 1",
                url = "https://example.org/ch1",
            )

            val screenModel = trackedNovelReaderScreenModel(
                chapterId = chapter.id,
                novelChapterRepository = FakeNovelChapterRepository(chapter),
                getNovel = GetNovel(FakeNovelRepository(novel)),
                sourceManager = FakeNovelSourceManager(
                    sourceId = novel.source,
                    chapterHtml = "<p>Original paragraph</p>",
                ),
                pluginAssetBindings = emptyPluginAssetBindings(),
                novelReaderPreferences = createNovelReaderPreferences(ttsEnabled = true),
                isSystemDark = { false },
            )

            withTimeout(1_000) {
                while (screenModel.state.value is NovelReaderScreenModel.State.Loading) {
                    yield()
                }
            }

            val ttsController = getPrivateField<NovelTtsController>(screenModel, "ttsController")
            // In JVM tests the engine init never completes, so the runtime stays parked after
            // publishing the loading state; waiting for it makes the seeding below race-free.
            withTimeout(1_000) {
                while (!ttsController.snapshot().isLoadingVoices) {
                    yield()
                }
            }

            val state = screenModel.state.value.shouldBeInstanceOf<NovelReaderScreenModel.State.Success>()
            // Model the resolved runtime state (TTS enabled, engine auto-selected, locale picked)
            // that the controller publishes while TTS is active.
            ttsController.setTtsUiStateFromReader(
                state.ttsUiState.copy(
                    enabled = true,
                    selectedEnginePackage = "com.google.android.tts",
                    selectedLocaleTag = "en-GB",
                ),
            )

            invokePrivateUpdateContent(
                target = screenModel,
                settings = state.readerSettings.copy(ttsEnabled = true),
            )

            val updated = screenModel.state.value.shouldBeInstanceOf<NovelReaderScreenModel.State.Success>()
            updated.ttsUiState.enabled shouldBe true
            updated.ttsUiState.selectedEnginePackage shouldBe "com.google.android.tts"
            updated.ttsUiState.selectedLocaleTag shouldBe "en-GB"
        }
    }

    @Test
    fun `disable tts updates preference and reader state`() {
        runBlocking {
            val novelReaderPreferences = createNovelReaderPreferences(
                ttsEnabled = true,
            )
            val novel = Novel.create().copy(id = 1L, source = 10L, title = "Novel")
            val chapter = NovelChapter.create().copy(
                id = 5L,
                novelId = 1L,
                name = "Chapter 1",
                url = "https://example.org/ch1",
            )

            val screenModel = trackedNovelReaderScreenModel(
                chapterId = chapter.id,
                novelChapterRepository = FakeNovelChapterRepository(chapter),
                getNovel = GetNovel(FakeNovelRepository(novel)),
                sourceManager = FakeNovelSourceManager(
                    sourceId = novel.source,
                    chapterHtml = "<p>Original paragraph</p>",
                ),
                pluginAssetBindings = emptyPluginAssetBindings(),
                novelReaderPreferences = novelReaderPreferences,
                isSystemDark = { false },
            )

            withTimeout(1_000) {
                while (screenModel.state.value is NovelReaderScreenModel.State.Loading) {
                    yield()
                }
            }

            screenModel.disableTts()

            withTimeout(1_000) {
                while ((screenModel.state.value as? NovelReaderScreenModel.State.Success)?.readerSettings?.ttsEnabled !=
                    false
                ) {
                    yield()
                }
            }

            novelReaderPreferences.ttsEnabled().get() shouldBe false
            val state = screenModel.state.value.shouldBeInstanceOf<NovelReaderScreenModel.State.Success>()
            state.readerSettings.ttsEnabled shouldBe false
        }
    }

    @Test
    fun `injects chapter title heading when chapter html has no heading`() {
        runBlocking {
            val novel = Novel.create().copy(id = 1L, source = 10L, title = "Novel")
            val chapter = NovelChapter.create().copy(
                id = 5L,
                novelId = 1L,
                name = "Том 1 Глава 0 - Система сил(?)",
                url = "https://example.org/ch1",
            )

            val screenModel = trackedNovelReaderScreenModel(
                chapterId = chapter.id,
                novelChapterRepository = FakeNovelChapterRepository(chapter),
                getNovel = GetNovel(FakeNovelRepository(novel)),
                sourceManager = FakeNovelSourceManager(sourceId = novel.source, chapterHtml = "<p>Hello</p>"),
                pluginAssetBindings = emptyPluginAssetBindings(),
                novelReaderPreferences = createNovelReaderPreferences(),
                isSystemDark = { false },
            )

            withTimeout(1_000) {
                while (screenModel.state.value is NovelReaderScreenModel.State.Loading) {
                    yield()
                }
            }

            val state = screenModel.state.value.shouldBeInstanceOf<NovelReaderScreenModel.State.Success>()
            // state.html carries data-an-b anchors on every block since highlight support, so
            // assert the reader-class heading and its text separately instead of one raw tag.
            state.html.contains("<h1 class=\"an-reader-chapter-title\"") shouldBe true
            state.html.contains(">Том 1 Глава 0 - Система сил(?)</h1>") shouldBe true
            state.textBlocks.firstOrNull() shouldBe "Том 1 Глава 0 - Система сил(?)"
        }
    }

    @Test
    fun `does not prepend chapter title when html already contains heading`() {
        runBlocking {
            val novel = Novel.create().copy(id = 1L, source = 10L, title = "Novel")
            val chapter = NovelChapter.create().copy(
                id = 5L,
                novelId = 1L,
                name = "Chapter 1",
                url = "https://example.org/ch1",
            )

            val screenModel = trackedNovelReaderScreenModel(
                chapterId = chapter.id,
                novelChapterRepository = FakeNovelChapterRepository(chapter),
                getNovel = GetNovel(FakeNovelRepository(novel)),
                sourceManager = FakeNovelSourceManager(
                    sourceId = novel.source,
                    chapterHtml = "<h1>Сайтовый заголовок</h1><p>Hello</p>",
                ),
                pluginAssetBindings = emptyPluginAssetBindings(),
                novelReaderPreferences = createNovelReaderPreferences(),
                isSystemDark = { false },
            )

            withTimeout(1_000) {
                while (screenModel.state.value is NovelReaderScreenModel.State.Loading) {
                    yield()
                }
            }

            val state = screenModel.state.value.shouldBeInstanceOf<NovelReaderScreenModel.State.Success>()
            state.textBlocks.firstOrNull() shouldBe "Сайтовый заголовок"
            state.textBlocks.contains("Chapter 1") shouldBe false
        }
    }

    @Test
    fun `builds mixed content blocks with text and resolved image urls`() {
        runBlocking {
            val novel = Novel.create().copy(
                id = 1L,
                source = 10L,
                title = "Novel",
                url = "https://example.org/book/slug",
            )
            val chapter = NovelChapter.create().copy(
                id = 5L,
                novelId = 1L,
                name = "Chapter 1",
                url = "https://example.org/book/ch1",
            )

            val screenModel = trackedNovelReaderScreenModel(
                chapterId = chapter.id,
                novelChapterRepository = FakeNovelChapterRepository(chapter),
                getNovel = GetNovel(FakeNovelRepository(novel)),
                sourceManager = FakeNovelSourceManager(
                    sourceId = novel.source,
                    chapterHtml = "<p>Intro</p><img src=\"/images/pic.jpg\" /><p>Outro</p>",
                ),
                pluginAssetBindings = emptyPluginAssetBindings(),
                novelReaderPreferences = createNovelReaderPreferences(),
                isSystemDark = { false },
            )

            withTimeout(1_000) {
                while (screenModel.state.value is NovelReaderScreenModel.State.Loading) {
                    yield()
                }
            }

            val state = screenModel.state.value.shouldBeInstanceOf<NovelReaderScreenModel.State.Success>()
            state.contentBlocks.size shouldBe 4
            state.contentBlocks[0].shouldBeInstanceOf<NovelReaderScreenModel.ContentBlock.Text>().text shouldBe
                "Chapter 1"
            state.contentBlocks[1].shouldBeInstanceOf<NovelReaderScreenModel.ContentBlock.Text>().text shouldBe "Intro"
            state.contentBlocks[2].shouldBeInstanceOf<NovelReaderScreenModel.ContentBlock.Image>().url shouldBe
                "https://example.org/images/pic.jpg"
            state.contentBlocks[3].shouldBeInstanceOf<NovelReaderScreenModel.ContentBlock.Text>().text shouldBe "Outro"
        }
    }

    @Test
    fun `builds mixed content blocks from lnori picture images inside paragraph containers`() {
        runBlocking {
            val novel = Novel.create().copy(
                id = 1L,
                source = 10L,
                title = "Novel",
                url = "https://lnori.com/series/3343/re-zero-starting-life-in-another-world",
            )
            val chapter = NovelChapter.create().copy(
                id = 5L,
                novelId = 1L,
                name = "Cover",
                url = "https://lnori.com/book/12040/re-zero-starting-life-in-another-world-vol-1#page01",
            )

            val screenModel = trackedNovelReaderScreenModel(
                chapterId = chapter.id,
                novelChapterRepository = FakeNovelChapterRepository(chapter),
                getNovel = GetNovel(FakeNovelRepository(novel)),
                sourceManager = FakeNovelSourceManager(
                    sourceId = novel.source,
                    chapterHtml = """
                        <p>Intro</p>
                        <p>
                          <picture>
                            <source srcset="https://img.lnori.com/12040-01.jxl" type="image/jxl" />
                            <img src="https://img.lnori.com/12040-01.jpg" alt="Cover" />
                          </picture>
                        </p>
                        <p>Outro</p>
                    """.trimIndent(),
                ),
                pluginAssetBindings = emptyPluginAssetBindings(),
                novelReaderPreferences = createNovelReaderPreferences(),
                isSystemDark = { false },
            )

            withTimeout(1_000) {
                while (screenModel.state.value is NovelReaderScreenModel.State.Loading) {
                    yield()
                }
            }

            val state = screenModel.state.value.shouldBeInstanceOf<NovelReaderScreenModel.State.Success>()
            state.contentBlocks[1].shouldBeInstanceOf<NovelReaderScreenModel.ContentBlock.Text>().text shouldBe "Intro"
            val image = state.contentBlocks[2].shouldBeInstanceOf<NovelReaderScreenModel.ContentBlock.Image>()
            image.url shouldBe "https://img.lnori.com/12040-01.jpg"
            image.alt shouldBe "Cover"
            state.contentBlocks[3].shouldBeInstanceOf<NovelReaderScreenModel.ContentBlock.Text>().text shouldBe "Outro"
        }
    }

    @Test
    fun `html payload keeps normal paragraphs and recovers malformed list fragment`() {
        runBlocking {
            val novel = Novel.create().copy(id = 1L, source = 10L, title = "Novel")
            val chapter = NovelChapter.create().copy(
                id = 5L,
                novelId = 1L,
                name = "Chapter 1",
                url = "https://example.org/ch1",
            )
            val htmlWithMalformedFragment =
                "<div><p>Эта информация не обязательна для понимания.</p><p>{\"type: \"bulletList\", \"content: [{\"type\": \"listItem\", \"content\": [{\"type\": \"paragraph\", \"content\": [{\"type\": \"text\", \"text\": \"Магия в этом мире основана на математике и формулах\"}]}]}]}</p><p>Финальная строка.</p></div>"

            val screenModel = trackedNovelReaderScreenModel(
                chapterId = chapter.id,
                novelChapterRepository = FakeNovelChapterRepository(chapter),
                getNovel = GetNovel(FakeNovelRepository(novel)),
                sourceManager = FakeNovelSourceManager(
                    sourceId = novel.source,
                    chapterHtml = htmlWithMalformedFragment,
                ),
                pluginAssetBindings = emptyPluginAssetBindings(),
                novelReaderPreferences = createNovelReaderPreferences(),
                isSystemDark = { false },
            )

            withTimeout(1_000) {
                while (screenModel.state.value is NovelReaderScreenModel.State.Loading) {
                    yield()
                }
            }

            val state = screenModel.state.value.shouldBeInstanceOf<NovelReaderScreenModel.State.Success>()
            state.textBlocks.size shouldBe 4
            state.textBlocks[0] shouldBe "Chapter 1"
            state.textBlocks[1].isNotBlank() shouldBe true
            state.textBlocks[2].startsWith("\u2022 ") shouldBe true
            state.textBlocks[3].endsWith(".") shouldBe true
        }
    }

    @Test
    fun `loads custom js and css for plugin source`() {
        runBlocking {
            val pluginId = "plugin.test"
            val customJs = "console.log('custom');"
            val customCss = "body { color: red; }"
            val assetBindings = writePluginAssets(
                pluginId = pluginId,
                customJs = customJs,
                customCss = customCss,
            )

            val novel = Novel.create().copy(id = 1L, source = 10L, title = "Novel")
            val chapter = NovelChapter.create().copy(
                id = 5L,
                novelId = 1L,
                name = "Chapter 1",
                url = "https://example.org/ch1",
            )

            val screenModel = trackedNovelReaderScreenModel(
                chapterId = chapter.id,
                novelChapterRepository = FakeNovelChapterRepository(chapter),
                getNovel = GetNovel(FakeNovelRepository(novel)),
                sourceManager = FakeNovelSourceManager(
                    sourceId = novel.source,
                    chapterHtml = "<p>Hello</p>",
                    pluginId = pluginId,
                    siteUrl = "https://example.org",
                ),
                pluginAssetBindings = assetBindings,
                novelReaderPreferences = createNovelReaderPreferences(),
                isSystemDark = { false },
            )

            withTimeout(1_000) {
                while (screenModel.state.value is NovelReaderScreenModel.State.Loading) {
                    yield()
                }
            }

            val state = screenModel.state.value
            state.shouldBeInstanceOf<NovelReaderScreenModel.State.Success>()
            state.enableJs shouldBe true
            state.html.contains(customJs) shouldBe true
            state.html.contains(customCss) shouldBe true
            state.lastSavedIndex shouldBe 0
            state.chapterWebUrl shouldBe "https://example.org/ch1"
            Unit
        }
    }

    @Test
    fun `applies plugin css text indent to rich native blocks`() {
        runBlocking {
            val pluginId = "plugin.indent"
            val assetBindings = writePluginAssets(
                pluginId = pluginId,
                customCss = "p { text-indent: 2em; }",
            )

            val novel = Novel.create().copy(id = 1L, source = 10L, title = "Novel")
            val chapter = NovelChapter.create().copy(
                id = 5L,
                novelId = 1L,
                name = "Chapter 1",
                url = "https://example.org/ch1",
            )

            val screenModel = trackedNovelReaderScreenModel(
                chapterId = chapter.id,
                novelChapterRepository = FakeNovelChapterRepository(chapter),
                getNovel = GetNovel(FakeNovelRepository(novel)),
                sourceManager = FakeNovelSourceManager(
                    sourceId = novel.source,
                    chapterHtml = "<p>Hello</p>",
                    pluginId = pluginId,
                    siteUrl = "https://example.org",
                ),
                pluginAssetBindings = assetBindings,
                novelReaderPreferences = createNovelReaderPreferences(),
                isSystemDark = { false },
            )

            withTimeout(1_000) {
                while (screenModel.state.value is NovelReaderScreenModel.State.Loading) {
                    yield()
                }
            }

            val state = screenModel.state.value.shouldBeInstanceOf<NovelReaderScreenModel.State.Success>()
            val paragraph = state.richContentBlocks
                .filterIsInstance<NovelRichContentBlock.Paragraph>()
                .first { block ->
                    block.segments.any { it.text.contains("Hello") }
                }
            paragraph.firstLineIndentEm shouldBe 2f
        }
    }

    @Test
    fun `applies plugin descendant css text indent and align to rich native blocks`() {
        runBlocking {
            val pluginId = "plugin.indent.descendant"
            val assetBindings = writePluginAssets(
                pluginId = pluginId,
                customCss = ".entry p { text-indent: 2em; text-align: justify; }",
            )

            val novel = Novel.create().copy(id = 1L, source = 10L, title = "Novel")
            val chapter = NovelChapter.create().copy(
                id = 5L,
                novelId = 1L,
                name = "Chapter 1",
                url = "https://example.org/ch1",
            )

            val screenModel = trackedNovelReaderScreenModel(
                chapterId = chapter.id,
                novelChapterRepository = FakeNovelChapterRepository(chapter),
                getNovel = GetNovel(FakeNovelRepository(novel)),
                sourceManager = FakeNovelSourceManager(
                    sourceId = novel.source,
                    chapterHtml = "<div class=\"entry\"><p>Hello</p></div>",
                    pluginId = pluginId,
                    siteUrl = "https://example.org",
                ),
                pluginAssetBindings = assetBindings,
                novelReaderPreferences = createNovelReaderPreferences(),
                isSystemDark = { false },
            )

            withTimeout(5_000) {
                while (screenModel.state.value is NovelReaderScreenModel.State.Loading) {
                    yield()
                }
            }

            val state = screenModel.state.value.shouldBeInstanceOf<NovelReaderScreenModel.State.Success>()
            val paragraph = state.richContentBlocks
                .filterIsInstance<NovelRichContentBlock.Paragraph>()
                .first { block ->
                    block.segments.any { it.text.contains("Hello") }
                }
            paragraph.firstLineIndentEm shouldBe 2f
            paragraph.textAlign shouldBe NovelRichBlockTextAlign.JUSTIFY
        }
    }

    @Test
    fun `resolves chapter web url from plugin site when chapter path is relative`() {
        runBlocking {
            val pluginId = "plugin.relative"
            val assetBindings = emptyPluginAssetBindings()

            val novel = Novel.create().copy(id = 1L, source = 10L, title = "Novel")
            val chapter = NovelChapter.create().copy(
                id = 5L,
                novelId = 1L,
                name = "Chapter 1",
                url = "/book/chapter-1",
            )

            val screenModel = trackedNovelReaderScreenModel(
                chapterId = chapter.id,
                novelChapterRepository = FakeNovelChapterRepository(chapter),
                getNovel = GetNovel(FakeNovelRepository(novel)),
                sourceManager = FakeNovelSourceManager(
                    sourceId = novel.source,
                    chapterHtml = "<p>Hello</p>",
                    pluginId = pluginId,
                    siteUrl = "example.org",
                ),
                pluginAssetBindings = assetBindings,
                novelReaderPreferences = createNovelReaderPreferences(),
                isSystemDark = { false },
            )

            withTimeout(1_000) {
                while (screenModel.state.value is NovelReaderScreenModel.State.Loading) {
                    yield()
                }
            }

            val state = screenModel.state.value
            state.shouldBeInstanceOf<NovelReaderScreenModel.State.Success>()
            state.chapterWebUrl shouldBe "https://example.org/book/chapter-1"
            Unit
        }
    }

    @Test
    fun `uses source chapter web url resolver when available`() {
        runBlocking {
            val novel = Novel.create().copy(id = 1L, source = 10L, title = "Novel")
            val chapter = NovelChapter.create().copy(
                id = 5L,
                novelId = 1L,
                name = "Chapter 1",
                url = "book-slug/1/1/0",
            )

            val screenModel = trackedNovelReaderScreenModel(
                chapterId = chapter.id,
                novelChapterRepository = FakeNovelChapterRepository(chapter),
                getNovel = GetNovel(FakeNovelRepository(novel)),
                sourceManager = FakeNovelSourceManager(
                    sourceId = novel.source,
                    chapterHtml = "<p>Hello</p>",
                    chapterWebUrlResolver = { chapterPath, _ ->
                        if (chapterPath == "book-slug/1/1/0") {
                            "https://ranobelib.me/ru/book-slug/read/v1/c1?bid=0"
                        } else {
                            null
                        }
                    },
                ),
                pluginAssetBindings = emptyPluginAssetBindings(),
                novelReaderPreferences = createNovelReaderPreferences(),
                isSystemDark = { false },
            )

            withTimeout(1_000) {
                while (screenModel.state.value is NovelReaderScreenModel.State.Loading) {
                    yield()
                }
            }

            val state = screenModel.state.value.shouldBeInstanceOf<NovelReaderScreenModel.State.Success>()
            state.chapterWebUrl shouldBe "https://ranobelib.me/ru/book-slug/read/v1/c1?bid=0"
            Unit
        }
    }

    @Test
    fun `applies reader settings to html`() {
        runBlocking {
            val store = InMemoryPreferenceStore(
                sequenceOf(
                    InMemoryPreferenceStore.InMemoryPreference(
                        "novel_reader_font_size",
                        20,
                        NovelReaderPreferences.DEFAULT_FONT_SIZE,
                    ),
                    InMemoryPreferenceStore.InMemoryPreference(
                        "novel_reader_line_height",
                        1.8f,
                        NovelReaderPreferences.DEFAULT_LINE_HEIGHT,
                    ),
                    InMemoryPreferenceStore.InMemoryPreference(
                        "novel_reader_margins",
                        24,
                        NovelReaderPreferences.DEFAULT_MARGIN,
                    ),
                    InMemoryPreferenceStore.InMemoryPreference(
                        "novel_reader_theme",
                        NovelReaderTheme.LIGHT,
                        NovelReaderTheme.SYSTEM,
                    ),
                    InMemoryPreferenceStore.InMemoryPreference(
                        "novel_reader_cache_read_chapters",
                        false,
                        true,
                    ),
                    InMemoryPreferenceStore.InMemoryPreference(
                        "novel_reader_cache_read_chapters_unlimited",
                        false,
                        false,
                    ),
                ),
            )
            val prefs = NovelReaderPreferences(
                preferenceStore = store,
                json = Json { encodeDefaults = true },
            )

            val novel = Novel.create().copy(id = 1L, source = 10L, title = "Novel")
            val chapter = NovelChapter.create().copy(
                id = 5L,
                novelId = 1L,
                name = "Chapter 1",
                url = "https://example.org/ch1",
            )

            val screenModel = trackedNovelReaderScreenModel(
                chapterId = chapter.id,
                novelChapterRepository = FakeNovelChapterRepository(chapter),
                getNovel = GetNovel(FakeNovelRepository(novel)),
                sourceManager = FakeNovelSourceManager(sourceId = novel.source, chapterHtml = "<p>Hello</p>"),
                pluginAssetBindings = emptyPluginAssetBindings(),
                novelReaderPreferences = prefs,
                isSystemDark = { false },
            )

            withTimeout(1_000) {
                while (screenModel.state.value is NovelReaderScreenModel.State.Loading) {
                    yield()
                }
            }

            val state = screenModel.state.value
            state.shouldBeInstanceOf<NovelReaderScreenModel.State.Success>()
            state.html.contains("font-size: 20px") shouldBe true
            state.html.contains("line-height: 1.8") shouldBe true
            state.html.contains("padding: 24px") shouldBe true
            state.readerSettings.fontSize shouldBe 20
            state.readerSettings.lineHeight shouldBe 1.8f
            state.readerSettings.margin shouldBe 24
            state.readerSettings.theme shouldBe NovelReaderTheme.LIGHT
            state.lastSavedIndex shouldBe 0
            Unit
        }
    }

    @Test
    fun `reuses parsed content blocks when settings change`() {
        runBlocking {
            val store = ReactivePreferenceStore()
            val prefs = NovelReaderPreferences(
                preferenceStore = store,
                json = Json { encodeDefaults = true },
            ).also {
                it.cacheReadChapters().set(false)
                it.cacheReadChaptersUnlimited().set(false)
            }
            val novel = Novel.create().copy(id = 1L, source = 10L, title = "Novel")
            val chapter = NovelChapter.create().copy(
                id = 5L,
                novelId = 1L,
                name = "Chapter 1",
                url = "https://example.org/ch1",
            )

            val screenModel = trackedNovelReaderScreenModel(
                chapterId = chapter.id,
                novelChapterRepository = FakeNovelChapterRepository(chapter),
                getNovel = GetNovel(FakeNovelRepository(novel)),
                sourceManager = FakeNovelSourceManager(
                    sourceId = novel.source,
                    chapterHtml = "<p>Intro</p><p>Outro</p>",
                ),
                pluginAssetBindings = emptyPluginAssetBindings(),
                novelReaderPreferences = prefs,
                isSystemDark = { false },
            )

            try {
                withTimeout(1_000) {
                    while (screenModel.state.value is NovelReaderScreenModel.State.Loading) {
                        yield()
                    }
                }

                val initialState = screenModel.state.value.shouldBeInstanceOf<NovelReaderScreenModel.State.Success>()
                val initialBlocks = initialState.contentBlocks

                prefs.fontSize().set(22f)

                withTimeout(1_000) {
                    while (true) {
                        val state = screenModel.state.value
                        if (state is NovelReaderScreenModel.State.Success && state.readerSettings.fontSize == 22f) {
                            break
                        }
                        yield()
                    }
                }

                val updatedState = screenModel.state.value.shouldBeInstanceOf<NovelReaderScreenModel.State.Success>()
                (updatedState.contentBlocks === initialBlocks) shouldBe true
            } finally {
                screenModel.onDispose()
            }
        }
    }

    @Test
    fun `exposes rich parsed content and unsupported flag in success state`() {
        runBlocking {
            val novel = Novel.create().copy(id = 1L, source = 10L, title = "Novel")
            val chapter = NovelChapter.create().copy(
                id = 5L,
                novelId = 1L,
                name = "Chapter 1",
                url = "https://example.org/ch1",
            )

            val screenModel = trackedNovelReaderScreenModel(
                chapterId = chapter.id,
                novelChapterRepository = FakeNovelChapterRepository(chapter),
                getNovel = GetNovel(FakeNovelRepository(novel)),
                sourceManager = FakeNovelSourceManager(
                    sourceId = novel.source,
                    chapterHtml = "<p>Hello <strong>world</strong></p>" +
                        "<table><tr><td colspan=\"2\">x</td></tr><tr><td>a</td><td>b</td></tr></table>",
                ),
                pluginAssetBindings = emptyPluginAssetBindings(),
                novelReaderPreferences = createNovelReaderPreferences(),
                isSystemDark = { false },
            )

            withTimeout(1_000) {
                while (screenModel.state.value is NovelReaderScreenModel.State.Loading) {
                    yield()
                }
            }

            val state = screenModel.state.value.shouldBeInstanceOf<NovelReaderScreenModel.State.Success>()
            state.richContentBlocks.isNotEmpty() shouldBe true
            state.richContentBlocks.any { it is NovelRichContentBlock.Paragraph } shouldBe true
            state.richContentUnsupportedFeaturesDetected shouldBe true
        }
    }

    @Test
    fun `gemini translation keeps rich native blocks aligned across lists code and tables`() {
        runBlocking {
            val novel = Novel.create().copy(id = 1L, source = 10L, title = "Novel")
            val chapter = NovelChapter.create().copy(
                id = 5L,
                novelId = 1L,
                name = "Chapter 1",
                url = "https://example.org/ch1",
            )
            val prefs = createNovelReaderPreferences().also {
                it.geminiEnabled().set(true)
                it.geminiApiKey().set("test-key")
            }

            val screenModel = trackedNovelReaderScreenModel(
                chapterId = chapter.id,
                novelChapterRepository = FakeNovelChapterRepository(chapter),
                getNovel = GetNovel(FakeNovelRepository(novel)),
                sourceManager = FakeNovelSourceManager(
                    sourceId = novel.source,
                    chapterHtml = "<p>Intro</p>" +
                        "<ul><li>Item one</li></ul>" +
                        "<pre><code>val x = 1</code></pre>" +
                        "<table><tr><td>Cell A</td><td>Cell B</td></tr></table>" +
                        "<p>Ending</p>",
                ),
                pluginAssetBindings = emptyPluginAssetBindings(),
                novelReaderPreferences = prefs,
                isSystemDark = { false },
            )

            withTimeout(5_000) {
                while (screenModel.state.value is NovelReaderScreenModel.State.Loading) {
                    yield()
                }
            }
            yield()

            val initialState = screenModel.state.value.shouldBeInstanceOf<NovelReaderScreenModel.State.Success>()
            NovelReaderTranslationDiskCacheStore.put(
                GeminiTranslationCacheEntry(
                    chapterId = chapter.id,
                    translatedByIndex = initialState.textBlocks.indices.associateWith { index ->
                        val original = initialState.textBlocks[index]
                        if (original.startsWith("• ")) "• RU: ${original.removePrefix("• ")}" else "RU: $original"
                    },
                    provider = initialState.readerSettings.translationProvider,
                    model = initialState.readerSettings.translationCacheModelId(),
                    sourceLang = initialState.readerSettings.geminiSourceLang,
                    targetLang = initialState.readerSettings.geminiTargetLang,
                    promptMode = initialState.readerSettings.geminiPromptMode,
                    stylePreset = initialState.readerSettings.geminiStylePreset,
                    extractorVersion = NOVEL_TRANSLATION_EXTRACTOR_VERSION,
                ),
            )

            translationQueueUpdates.emit(
                TranslationProgressUpdate(
                    chapterId = chapter.id,
                    novelId = novel.id,
                    status = TranslationStatus.COMPLETED,
                    progress = 100,
                    currentChunk = 0,
                    totalChunks = 0,
                    chapterName = chapter.name,
                    errorMessage = null,
                ),
            )

            withTimeout(5_000) {
                while ((screenModel.state.value as? NovelReaderScreenModel.State.Success)?.richContentBlocks
                        ?.filterIsInstance<NovelRichContentBlock.Paragraph>()
                        ?.lastOrNull()
                        ?.segments
                        ?.joinToString("") { it.text } != "RU: Ending"
                ) {
                    yield()
                }
            }

            val translated = screenModel.state.value.shouldBeInstanceOf<NovelReaderScreenModel.State.Success>()
            val listItem = translated.richContentBlocks
                .filterIsInstance<NovelRichContentBlock.ListItem>()
                .single()
            listItem.segments.joinToString("") { it.text } shouldBe "RU: Item one"
            translated.richContentBlocks.any { it is NovelRichContentBlock.CodeBlock } shouldBe true
            translated.richContentBlocks.any { it is NovelRichContentBlock.Table } shouldBe true
            translated.richContentBlocks
                .filterIsInstance<NovelRichContentBlock.Paragraph>()
                .last()
                .segments
                .joinToString("") { it.text } shouldBe "RU: Ending"

            val beforeBlocks = translated.richContentBlocks
            invokePrivateUpdateContent(
                screenModel,
                translated.readerSettings.copy(fontSize = translated.readerSettings.fontSize + 2),
            )
            val afterFontChange = screenModel.state.value.shouldBeInstanceOf<NovelReaderScreenModel.State.Success>()
            (afterFontChange.richContentBlocks === beforeBlocks) shouldBe true
        }
    }

    @Test
    fun `reuses parsed rich content blocks when settings change`() {
        runBlocking {
            val store = ReactivePreferenceStore()
            val prefs = NovelReaderPreferences(
                preferenceStore = store,
                json = Json { encodeDefaults = true },
            ).also {
                it.cacheReadChapters().set(false)
                it.cacheReadChaptersUnlimited().set(false)
            }
            val novel = Novel.create().copy(id = 1L, source = 10L, title = "Novel")
            val chapter = NovelChapter.create().copy(
                id = 5L,
                novelId = 1L,
                name = "Chapter 1",
                url = "https://example.org/ch1",
            )

            val screenModel = trackedNovelReaderScreenModel(
                chapterId = chapter.id,
                novelChapterRepository = FakeNovelChapterRepository(chapter),
                getNovel = GetNovel(FakeNovelRepository(novel)),
                sourceManager = FakeNovelSourceManager(
                    sourceId = novel.source,
                    chapterHtml = "<p>Hello <em>styled</em> world</p>",
                ),
                pluginAssetBindings = emptyPluginAssetBindings(),
                novelReaderPreferences = prefs,
                isSystemDark = { false },
            )

            try {
                withTimeout(1_000) {
                    while (screenModel.state.value is NovelReaderScreenModel.State.Loading) {
                        yield()
                    }
                }

                val initialState = screenModel.state.value.shouldBeInstanceOf<NovelReaderScreenModel.State.Success>()
                val initialRichBlocks = initialState.richContentBlocks

                prefs.fontSize().set(22f)

                withTimeout(1_000) {
                    while (true) {
                        val state = screenModel.state.value
                        if (state is NovelReaderScreenModel.State.Success && state.readerSettings.fontSize == 22f) {
                            break
                        }
                        yield()
                    }
                }

                val updatedState = screenModel.state.value.shouldBeInstanceOf<NovelReaderScreenModel.State.Success>()
                (updatedState.richContentBlocks === initialRichBlocks) shouldBe true
            } finally {
                screenModel.onDispose()
            }
        }
    }

    @Test
    fun `missing chapter shows error state`() {
        runBlocking {
            val screenModel = trackedNovelReaderScreenModel(
                chapterId = 99L,
                novelChapterRepository = FakeNovelChapterRepository(null),
                getNovel = GetNovel(FakeNovelRepository(Novel.create())),
                sourceManager = FakeNovelSourceManager(sourceId = 10L, chapterHtml = "<p>Hello</p>"),
                pluginAssetBindings = emptyPluginAssetBindings(),
                novelReaderPreferences = createNovelReaderPreferences(),
                isSystemDark = { false },
            )

            withTimeout(1_000) {
                while (screenModel.state.value is NovelReaderScreenModel.State.Loading) {
                    yield()
                }
            }

            screenModel.state.value.shouldBeInstanceOf<NovelReaderScreenModel.State.Error>()
            Unit
        }
    }

    @Test
    fun `update reading progress marks read near end`() {
        runBlocking {
            val novel = Novel.create().copy(id = 1L, source = 10L, title = "Novel")
            val chapter = NovelChapter.create().copy(
                id = 5L,
                novelId = 1L,
                name = "Chapter 1",
                url = "https://example.org/ch1",
            )
            val chapterRepo = FakeNovelChapterRepository(chapter)
            val activityDataRepository = mockk<ActivityDataRepository>(relaxed = true)

            val screenModel = trackedNovelReaderScreenModel(
                chapterId = chapter.id,
                novelChapterRepository = chapterRepo,
                getNovel = GetNovel(FakeNovelRepository(novel)),
                sourceManager = FakeNovelSourceManager(sourceId = novel.source, chapterHtml = "<p>Hello</p>"),
                pluginAssetBindings = emptyPluginAssetBindings(),
                novelReaderPreferences = createNovelReaderPreferences(),
                isSystemDark = { false },
                activityDataRepository = activityDataRepository,
            )

            withTimeout(1_000) {
                while (screenModel.state.value is NovelReaderScreenModel.State.Loading) {
                    yield()
                }
            }

            screenModel.updateReadingProgress(currentIndex = 9, totalItems = 10)
            screenModel.awaitPendingProgressPersistence()
            yield()

            chapterRepo.lastUpdate?.read shouldBe true
            chapterRepo.lastUpdate?.lastPageRead shouldBe 9L
            coVerify(exactly = 1) {
                activityDataRepository.recordReading(
                    id = chapter.id,
                    chaptersCount = 1,
                    durationMs = match { it >= 0L },
                )
            }
        }
    }

    @Test
    fun `re-reading already read chapter records reading duration with zero chapter count`() {
        runBlocking {
            val novel = Novel.create().copy(id = 1L, source = 10L, title = "Novel")
            val chapter = NovelChapter.create().copy(
                id = 5L,
                novelId = 1L,
                name = "Chapter 1",
                url = "https://example.org/ch1",
                read = true,
                lastPageRead = 0L,
            )
            val chapterRepo = FakeNovelChapterRepository(chapter)
            val activityDataRepository = mockk<ActivityDataRepository>(relaxed = true)

            val screenModel = trackedNovelReaderScreenModel(
                chapterId = chapter.id,
                novelChapterRepository = chapterRepo,
                getNovel = GetNovel(FakeNovelRepository(novel)),
                sourceManager = FakeNovelSourceManager(sourceId = novel.source, chapterHtml = "<p>Hello</p>"),
                pluginAssetBindings = emptyPluginAssetBindings(),
                novelReaderPreferences = createNovelReaderPreferences(),
                isSystemDark = { false },
                activityDataRepository = activityDataRepository,
            )

            withTimeout(1_000) {
                while (screenModel.state.value is NovelReaderScreenModel.State.Loading) {
                    yield()
                }
            }

            Thread.sleep(50)
            screenModel.updateReadingProgress(currentIndex = 9, totalItems = 10)
            screenModel.awaitPendingProgressPersistence()
            yield()

            coVerify {
                activityDataRepository.recordReading(
                    id = chapter.id,
                    chaptersCount = 0,
                    durationMs = match { it >= 0L },
                )
            }
        }
    }

    @Test
    fun `incognito mode does not persist completed chapter progress`() {
        runBlocking {
            val basePreferences = Injekt.get<BasePreferences>()
            basePreferences.incognitoMode().set(true)
            try {
                val novel = Novel.create().copy(id = 1L, source = 10L, title = "Novel")
                val chapter = NovelChapter.create().copy(
                    id = 5L,
                    novelId = 1L,
                    name = "Chapter 1",
                    url = "https://example.org/ch1",
                )
                val chapterRepo = FakeNovelChapterRepository(chapter)
                val historyRepository = FakeNovelHistoryRepository()

                val screenModel = trackedNovelReaderScreenModel(
                    chapterId = chapter.id,
                    novelChapterRepository = chapterRepo,
                    getNovel = GetNovel(FakeNovelRepository(novel)),
                    sourceManager = FakeNovelSourceManager(
                        sourceId = novel.source,
                        chapterHtml = "<p>Hello</p>",
                    ),
                    pluginAssetBindings = emptyPluginAssetBindings(),
                    historyRepository = historyRepository,
                    novelReaderPreferences = createNovelReaderPreferences(),
                    isSystemDark = { false },
                )

                withTimeout(1_000) {
                    while (screenModel.state.value is NovelReaderScreenModel.State.Loading) {
                        yield()
                    }
                }

                screenModel.updateReadingProgress(currentIndex = 9, totalItems = 10)
                screenModel.awaitPendingProgressPersistence()
                yield()

                chapterRepo.lastUpdate shouldBe null
                historyRepository.updates shouldBe emptyList()
            } finally {
                basePreferences.incognitoMode().set(false)
            }
        }
    }

    @Test
    fun `update reading progress marks single page chapter as read`() {
        runBlocking {
            val novel = Novel.create().copy(id = 1L, source = 10L, title = "Novel")
            val chapter = NovelChapter.create().copy(
                id = 5L,
                novelId = 1L,
                name = "Chapter 1",
                url = "https://example.org/ch1",
            )
            val chapterRepo = FakeNovelChapterRepository(chapter)

            val screenModel = trackedNovelReaderScreenModel(
                chapterId = chapter.id,
                novelChapterRepository = chapterRepo,
                getNovel = GetNovel(FakeNovelRepository(novel)),
                sourceManager = FakeNovelSourceManager(sourceId = novel.source, chapterHtml = "<p>Hello</p>"),
                pluginAssetBindings = emptyPluginAssetBindings(),
                novelReaderPreferences = createNovelReaderPreferences(),
                isSystemDark = { false },
            )

            withTimeout(1_000) {
                while (screenModel.state.value is NovelReaderScreenModel.State.Loading) {
                    yield()
                }
            }

            screenModel.updateReadingProgress(currentIndex = 0, totalItems = 1)
            yield()

            chapterRepo.lastUpdate?.read shouldBe true
            chapterRepo.lastUpdate?.lastPageRead shouldBe 0L
        }
    }

    @Test
    fun `transient single item report before initial restore does not mark chapter read or reset offset`() {
        runBlocking {
            val novel = Novel.create().copy(id = 1L, source = 10L, title = "Novel")
            val chapter = NovelChapter.create().copy(
                id = 6L,
                novelId = 1L,
                name = "Chapter 2",
                url = "https://example.org/ch2",
                lastPageRead = 25L,
                read = false,
            )
            val chapterRepo = FakeNovelChapterRepository(chapter)

            val screenModel = trackedNovelReaderScreenModel(
                chapterId = chapter.id,
                novelChapterRepository = chapterRepo,
                getNovel = GetNovel(FakeNovelRepository(novel)),
                sourceManager = FakeNovelSourceManager(sourceId = novel.source, chapterHtml = "<p>Hello</p>"),
                pluginAssetBindings = emptyPluginAssetBindings(),
                novelReaderPreferences = createNovelReaderPreferences(),
                isSystemDark = { false },
            )

            withTimeout(1_000) {
                while (screenModel.state.value is NovelReaderScreenModel.State.Loading) {
                    yield()
                }
            }

            screenModel.updateReadingProgress(
                currentIndex = 0,
                totalItems = 1,
                persistedProgress = 0L,
                isInitialPositionRestored = false,
            )
            yield()

            chapterRepo.lastUpdate shouldBe null
        }
    }

    @Test
    fun `percent based tracking does not mark read too early`() {
        runBlocking {
            val novel = Novel.create().copy(id = 1L, source = 10L, title = "Novel")
            val chapter = NovelChapter.create().copy(
                id = 5L,
                novelId = 1L,
                name = "Chapter 1",
                url = "https://example.org/ch1",
            )
            val chapterRepo = FakeNovelChapterRepository(chapter)

            val screenModel = trackedNovelReaderScreenModel(
                chapterId = chapter.id,
                novelChapterRepository = chapterRepo,
                getNovel = GetNovel(FakeNovelRepository(novel)),
                sourceManager = FakeNovelSourceManager(sourceId = novel.source, chapterHtml = "<p>Hello</p>"),
                pluginAssetBindings = emptyPluginAssetBindings(),
                novelReaderPreferences = createNovelReaderPreferences(),
                isSystemDark = { false },
            )

            withTimeout(1_000) {
                while (screenModel.state.value is NovelReaderScreenModel.State.Loading) {
                    yield()
                }
            }

            screenModel.updateReadingProgress(currentIndex = 95, totalItems = 100, persistedProgress = 95L)
            yield()
            chapterRepo.lastUpdate?.read shouldBe false
            chapterRepo.lastUpdate?.lastPageRead shouldBe 95L

            screenModel.updateReadingProgress(currentIndex = 99, totalItems = 100, persistedProgress = 99L)
            yield()
            chapterRepo.lastUpdate?.read shouldBe true
            chapterRepo.lastUpdate?.lastPageRead shouldBe 99L
        }
    }

    @Test
    fun `encoded webview progress is restored as percent without affecting native index`() {
        runBlocking {
            val novel = Novel.create().copy(id = 1L, source = 10L, title = "Novel")
            val chapter = NovelChapter.create().copy(
                id = 5L,
                novelId = 1L,
                name = "Chapter 1",
                url = "https://example.org/ch1",
                lastPageRead = encodeWebScrollProgressPercent(42),
            )

            val screenModel = trackedNovelReaderScreenModel(
                chapterId = chapter.id,
                novelChapterRepository = FakeNovelChapterRepository(chapter),
                getNovel = GetNovel(FakeNovelRepository(novel)),
                sourceManager = FakeNovelSourceManager(sourceId = novel.source, chapterHtml = "<p>Hello</p>"),
                pluginAssetBindings = emptyPluginAssetBindings(),
                novelReaderPreferences = createNovelReaderPreferences(),
                isSystemDark = { false },
            )

            withTimeout(1_000) {
                while (screenModel.state.value is NovelReaderScreenModel.State.Loading) {
                    yield()
                }
            }

            val state = screenModel.state.value.shouldBeInstanceOf<NovelReaderScreenModel.State.Success>()
            state.lastSavedWebProgressPercent shouldBe 42
            state.lastSavedIndex shouldBe 0
            Unit
        }
    }

    @Test
    fun `encoded page reader progress is restored separately from native and web state`() {
        runBlocking {
            val novel = Novel.create().copy(id = 1L, source = 10L, title = "Novel")
            val chapter = NovelChapter.create().copy(
                id = 5L,
                novelId = 1L,
                name = "Chapter 1",
                url = "https://example.org/ch1",
                lastPageRead = encodePageReaderProgress(index = 7, totalItems = 10),
            )

            val screenModel = trackedNovelReaderScreenModel(
                chapterId = chapter.id,
                novelChapterRepository = FakeNovelChapterRepository(chapter),
                getNovel = GetNovel(FakeNovelRepository(novel)),
                sourceManager = FakeNovelSourceManager(sourceId = novel.source, chapterHtml = "<p>Hello</p>"),
                pluginAssetBindings = emptyPluginAssetBindings(),
                novelReaderPreferences = createNovelReaderPreferences(),
                isSystemDark = { false },
            )

            withTimeout(1_000) {
                while (screenModel.state.value is NovelReaderScreenModel.State.Loading) {
                    yield()
                }
            }

            val state = screenModel.state.value.shouldBeInstanceOf<NovelReaderScreenModel.State.Success>()
            state.lastSavedPageReaderProgress shouldBe PageReaderProgress(index = 7, totalItems = 10)
            state.lastSavedIndex shouldBe 0
            state.lastSavedWebProgressPercent shouldBe 0
            Unit
        }
    }

    @Test
    fun `page reader progress restore is independent from selected transition style`() {
        runBlocking {
            val novel = Novel.create().copy(id = 1L, source = 10L, title = "Novel")
            val chapter = NovelChapter.create().copy(
                id = 5L,
                novelId = 1L,
                name = "Chapter 1",
                url = "https://example.org/ch1",
                lastPageRead = encodePageReaderProgress(index = 7, totalItems = 10),
            )

            suspend fun loadStateFor(style: NovelPageTransitionStyle): NovelReaderScreenModel.State.Success {
                val preferences = createNovelReaderPreferences().also {
                    it.pageTransitionStyle().set(style)
                }
                val screenModel = trackedNovelReaderScreenModel(
                    chapterId = chapter.id,
                    novelChapterRepository = FakeNovelChapterRepository(chapter),
                    getNovel = GetNovel(FakeNovelRepository(novel)),
                    sourceManager = FakeNovelSourceManager(sourceId = novel.source, chapterHtml = "<p>Hello</p>"),
                    pluginAssetBindings = emptyPluginAssetBindings(),
                    novelReaderPreferences = preferences,
                    isSystemDark = { false },
                )

                withTimeout(1_000) {
                    while (screenModel.state.value is NovelReaderScreenModel.State.Loading) {
                        yield()
                    }
                }

                return screenModel.state.value.shouldBeInstanceOf<NovelReaderScreenModel.State.Success>()
            }

            val slideState = loadStateFor(NovelPageTransitionStyle.SLIDE)
            val curlState = loadStateFor(NovelPageTransitionStyle.CURL)

            slideState.lastSavedPageReaderProgress shouldBe PageReaderProgress(index = 7, totalItems = 10)
            curlState.lastSavedPageReaderProgress shouldBe slideState.lastSavedPageReaderProgress
            curlState.lastSavedIndex shouldBe slideState.lastSavedIndex
            curlState.lastSavedWebProgressPercent shouldBe slideState.lastSavedWebProgressPercent
            Unit
        }
    }

    @Test
    fun `progress callback after read completion does not reset chapter to unread`() {
        runBlocking {
            val novel = Novel.create().copy(id = 1L, source = 10L, title = "Novel")
            val chapter = NovelChapter.create().copy(
                id = 5L,
                novelId = 1L,
                name = "Chapter 1",
                url = "https://example.org/ch1",
            )
            val chapterRepo = FakeNovelChapterRepository(chapter)

            val screenModel = trackedNovelReaderScreenModel(
                chapterId = chapter.id,
                novelChapterRepository = chapterRepo,
                getNovel = GetNovel(FakeNovelRepository(novel)),
                sourceManager = FakeNovelSourceManager(sourceId = novel.source, chapterHtml = "<p>Hello</p>"),
                pluginAssetBindings = emptyPluginAssetBindings(),
                novelReaderPreferences = createNovelReaderPreferences(),
                isSystemDark = { false },
            )

            withTimeout(1_000) {
                while (screenModel.state.value is NovelReaderScreenModel.State.Loading) {
                    yield()
                }
            }

            // WebView/native can emit low/stale progress on disposal; this must not unread chapter.
            screenModel.updateReadingProgress(currentIndex = 99, totalItems = 100)
            yield()
            chapterRepo.lastUpdate?.read shouldBe true
            chapterRepo.lastUpdate?.lastPageRead shouldBe 99L

            screenModel.updateReadingProgress(currentIndex = 0, totalItems = 100)
            yield()

            chapterRepo.lastUpdate?.read shouldBe true
            chapterRepo.lastUpdate?.lastPageRead shouldBe 99L
        }
    }

    @Test
    fun `outgoing chapter progress callback cannot mutate the newly active chapter`() {
        runBlocking {
            val novel = Novel.create().copy(id = 1L, source = 10L, title = "Novel")
            val chapter = NovelChapter.create().copy(
                id = 5L,
                novelId = 1L,
                name = "Chapter 2",
                url = "https://example.org/ch2",
            )
            val chapterRepo = FakeNovelChapterRepository(chapter)
            val screenModel = trackedNovelReaderScreenModel(
                chapterId = chapter.id,
                novelChapterRepository = chapterRepo,
                getNovel = GetNovel(FakeNovelRepository(novel)),
                sourceManager = FakeNovelSourceManager(sourceId = novel.source, chapterHtml = "<p>Hello</p>"),
                pluginAssetBindings = emptyPluginAssetBindings(),
                novelReaderPreferences = createNovelReaderPreferences(),
                isSystemDark = { false },
            )
            withTimeout(5_000) {
                while (screenModel.state.value is NovelReaderScreenModel.State.Loading) yield()
            }

            screenModel.updateReadingProgressForChapter(
                chapterId = chapter.id - 1,
                currentIndex = 9,
                totalItems = 10,
            )
            yield()

            chapterRepo.lastUpdate shouldBe null
        }
    }

    @Test
    fun `read chapter keeps saved progress when stale callback arrives`() {
        runBlocking {
            val novel = Novel.create().copy(id = 1L, source = 10L, title = "Novel")
            val chapter = NovelChapter.create().copy(
                id = 5L,
                novelId = 1L,
                name = "Chapter 1",
                url = "https://example.org/ch1",
                read = true,
                lastPageRead = 99L,
            )
            val chapterRepo = FakeNovelChapterRepository(chapter)

            val screenModel = trackedNovelReaderScreenModel(
                chapterId = chapter.id,
                novelChapterRepository = chapterRepo,
                getNovel = GetNovel(FakeNovelRepository(novel)),
                sourceManager = FakeNovelSourceManager(sourceId = novel.source, chapterHtml = "<p>Hello</p>"),
                pluginAssetBindings = emptyPluginAssetBindings(),
                novelReaderPreferences = createNovelReaderPreferences(),
                isSystemDark = { false },
            )

            withTimeout(1_000) {
                while (screenModel.state.value is NovelReaderScreenModel.State.Loading) {
                    yield()
                }
            }

            screenModel.updateReadingProgress(currentIndex = 0, totalItems = 100)
            yield()

            chapterRepo.lastUpdate shouldBe null
        }
    }

    @Test
    fun `re-reading a fully read completed novel does not re-show the finale plate`() {
        runBlocking {
            val novel = Novel.create().copy(
                id = 1L,
                source = 10L,
                title = "Novel",
                status = SManga.COMPLETED.toLong(),
            )
            val chapter = NovelChapter.create().copy(
                id = 5L,
                novelId = 1L,
                name = "Chapter 1",
                url = "https://example.org/ch1",
                read = true,
                lastPageRead = 0L,
            )
            val chapterRepo = FakeNovelChapterRepository(chapter)

            val screenModel = trackedNovelReaderScreenModel(
                chapterId = chapter.id,
                novelChapterRepository = chapterRepo,
                getNovel = GetNovel(FakeNovelRepository(novel)),
                sourceManager = FakeNovelSourceManager(sourceId = novel.source, chapterHtml = "<p>Hello</p>"),
                pluginAssetBindings = emptyPluginAssetBindings(),
                novelReaderPreferences = createNovelReaderPreferences(),
                isSystemDark = { false },
            )

            withTimeout(1_000) {
                while (screenModel.state.value is NovelReaderScreenModel.State.Loading) {
                    yield()
                }
            }

            // First scroll of a re-read session: the position moved but the chapter was already
            // read, so this is not a fresh completion and the plate must stay hidden.
            screenModel.updateReadingProgress(currentIndex = 4, totalItems = 10)
            yield()

            val success = screenModel.state.value.shouldBeInstanceOf<NovelReaderScreenModel.State.Success>()
            success.finaleState shouldBe null
        }
    }

    @Test
    fun `finishing the last unread chapter of a completed novel shows the finale plate`() {
        runBlocking {
            val novel = Novel.create().copy(
                id = 1L,
                source = 10L,
                title = "Novel",
                status = SManga.COMPLETED.toLong(),
            )
            val chapter = NovelChapter.create().copy(
                id = 5L,
                novelId = 1L,
                name = "Chapter 1",
                url = "https://example.org/ch1",
            )
            val chapterRepo = FakeNovelChapterRepository(chapter)

            val screenModel = trackedNovelReaderScreenModel(
                chapterId = chapter.id,
                novelChapterRepository = chapterRepo,
                getNovel = GetNovel(FakeNovelRepository(novel)),
                sourceManager = FakeNovelSourceManager(sourceId = novel.source, chapterHtml = "<p>Hello</p>"),
                pluginAssetBindings = emptyPluginAssetBindings(),
                novelReaderPreferences = createNovelReaderPreferences(),
                isSystemDark = { false },
            )

            withTimeout(1_000) {
                while (screenModel.state.value is NovelReaderScreenModel.State.Loading) {
                    yield()
                }
            }

            // Fresh completion: the last unread chapter crosses the read threshold.
            screenModel.updateReadingProgress(currentIndex = 9, totalItems = 10)
            yield()

            val success = screenModel.state.value.shouldBeInstanceOf<NovelReaderScreenModel.State.Success>()
            success.finaleState shouldNotBe null
        }
    }

    @Test
    fun `google translation setters write the source override when one exists`() {
        runBlocking {
            val novel = Novel.create().copy(id = 1L, source = 10L, title = "Novel")
            val chapter = NovelChapter.create().copy(
                id = 5L,
                novelId = 1L,
                name = "Chapter 1",
                url = "https://example.org/ch1",
            )
            val prefs = createNovelReaderPreferences()
            prefs.setSourceOverride(10L, eu.kanade.tachiyomi.ui.reader.novel.setting.NovelReaderOverride())

            val screenModel = trackedNovelReaderScreenModel(
                chapterId = chapter.id,
                novelChapterRepository = FakeNovelChapterRepository(chapter),
                getNovel = GetNovel(FakeNovelRepository(novel)),
                sourceManager = FakeNovelSourceManager(sourceId = novel.source, chapterHtml = "<p>Hello</p>"),
                pluginAssetBindings = emptyPluginAssetBindings(),
                novelReaderPreferences = prefs,
                isSystemDark = { false },
            )

            withTimeout(1_000) {
                while (screenModel.state.value is NovelReaderScreenModel.State.Loading) {
                    yield()
                }
            }

            screenModel.setGoogleTranslationAutoStart(true)
            screenModel.setGoogleTranslationTargetLang("Japanese")

            // With an active override the dialog edits must land in the override (resolveSettings
            // reads it first), leaving the global defaults for all other sources untouched.
            val override = prefs.getSourceOverride(10L)
            override?.googleTranslationAutoStart shouldBe true
            override?.googleTranslationTargetLang shouldBe "Japanese"
            prefs.googleTranslationAutoStart().get() shouldBe false
            prefs.googleTranslationTargetLang().get() shouldBe "Russian"
        }
    }

    @Test
    fun `read chapter can move saved native progress back from chapter end`() {
        runBlocking {
            val novel = Novel.create().copy(id = 1L, source = 10L, title = "Novel")
            val endProgress = encodeNativeScrollProgress(index = 9, offsetPx = 0)
            val middleProgress = encodeNativeScrollProgress(index = 4, offsetPx = 320)
            val chapter = NovelChapter.create().copy(
                id = 5L,
                novelId = 1L,
                name = "Chapter 1",
                url = "https://example.org/ch1",
                read = true,
                lastPageRead = endProgress,
            )
            val chapterRepo = FakeNovelChapterRepository(chapter)

            val screenModel = trackedNovelReaderScreenModel(
                chapterId = chapter.id,
                novelChapterRepository = chapterRepo,
                getNovel = GetNovel(FakeNovelRepository(novel)),
                sourceManager = FakeNovelSourceManager(sourceId = novel.source, chapterHtml = "<p>Hello</p>"),
                pluginAssetBindings = emptyPluginAssetBindings(),
                novelReaderPreferences = createNovelReaderPreferences(),
                isSystemDark = { false },
            )

            withTimeout(1_000) {
                while (screenModel.state.value is NovelReaderScreenModel.State.Loading) {
                    yield()
                }
            }

            screenModel.updateReadingProgress(
                currentIndex = 4,
                totalItems = 10,
                persistedProgress = middleProgress,
            )
            yield()

            chapterRepo.lastUpdate?.read shouldBe true
            chapterRepo.lastUpdate?.lastPageRead shouldBe middleProgress
        }
    }

    @Test
    fun `persists history writes when exit state is flushed`() {
        runBlocking {
            val novel = Novel.create().copy(id = 1L, source = 10L, title = "Novel")
            val chapter = NovelChapter.create().copy(
                id = 5L,
                novelId = 1L,
                name = "Chapter 1",
                url = "https://example.org/ch1",
            )
            val chapterRepo = FakeNovelChapterRepository(chapter)
            val historyRepository = FakeNovelHistoryRepository()

            val screenModel = trackedNovelReaderScreenModel(
                chapterId = chapter.id,
                novelChapterRepository = chapterRepo,
                getNovel = GetNovel(FakeNovelRepository(novel)),
                sourceManager = FakeNovelSourceManager(sourceId = novel.source, chapterHtml = "<p>Hello</p>"),
                pluginAssetBindings = emptyPluginAssetBindings(),
                historyRepository = historyRepository,
                novelReaderPreferences = createNovelReaderPreferences(),
                isSystemDark = { false },
            )

            withTimeout(1_000) {
                while (screenModel.state.value is NovelReaderScreenModel.State.Loading) {
                    yield()
                }
            }

            historyRepository.lastUpdate?.chapterId shouldBe chapter.id
            historyRepository.updates.size shouldBe 1

            screenModel.updateReadingProgress(currentIndex = 1, totalItems = 10)
            yield()

            historyRepository.lastUpdate?.chapterId shouldBe chapter.id
            historyRepository.updates.size shouldBe 1

            delay(5)
            screenModel.persistCurrentChapterExitState()

            historyRepository.lastUpdate?.chapterId shouldBe chapter.id
            historyRepository.updates.size shouldBe 2
            (historyRepository.lastUpdate?.readAt != null) shouldBe true

            screenModel.onDispose()
        }
    }

    @Test
    fun `initial progress callback at saved index does not update chapter`() {
        runBlocking {
            val novel = Novel.create().copy(id = 1L, source = 10L, title = "Novel")
            val chapter = NovelChapter.create().copy(
                id = 5L,
                novelId = 1L,
                name = "Chapter 1",
                url = "https://example.org/ch1",
                lastPageRead = 3L,
            )
            val chapterRepo = FakeNovelChapterRepository(chapter)

            val screenModel = trackedNovelReaderScreenModel(
                chapterId = chapter.id,
                novelChapterRepository = chapterRepo,
                getNovel = GetNovel(FakeNovelRepository(novel)),
                sourceManager = FakeNovelSourceManager(sourceId = novel.source, chapterHtml = "<p>Hello</p>"),
                pluginAssetBindings = emptyPluginAssetBindings(),
                novelReaderPreferences = createNovelReaderPreferences(),
                isSystemDark = { false },
            )

            withTimeout(1_000) {
                while (screenModel.state.value is NovelReaderScreenModel.State.Loading) {
                    yield()
                }
            }

            screenModel.updateReadingProgress(currentIndex = 3, totalItems = 10)
            yield()

            chapterRepo.lastUpdate shouldBe null
        }
    }

    @Test
    fun `repeated callback at saved index does not mark chapter read`() {
        runBlocking {
            val novel = Novel.create().copy(id = 1L, source = 10L, title = "Novel")
            val chapter = NovelChapter.create().copy(
                id = 5L,
                novelId = 1L,
                name = "Chapter 1",
                url = "https://example.org/ch1",
                lastPageRead = 8L,
            )
            val chapterRepo = FakeNovelChapterRepository(chapter)

            val screenModel = trackedNovelReaderScreenModel(
                chapterId = chapter.id,
                novelChapterRepository = chapterRepo,
                getNovel = GetNovel(FakeNovelRepository(novel)),
                sourceManager = FakeNovelSourceManager(sourceId = novel.source, chapterHtml = "<p>Hello</p>"),
                pluginAssetBindings = emptyPluginAssetBindings(),
                novelReaderPreferences = createNovelReaderPreferences(),
                isSystemDark = { false },
            )

            withTimeout(1_000) {
                while (screenModel.state.value is NovelReaderScreenModel.State.Loading) {
                    yield()
                }
            }

            // Initial callback and dispose callback with unchanged index should not update.
            screenModel.updateReadingProgress(currentIndex = 8, totalItems = 10)
            screenModel.updateReadingProgress(currentIndex = 8, totalItems = 10)
            yield()
            chapterRepo.lastUpdate shouldBe null

            // Actual progress change can mark chapter as read near the end.
            screenModel.updateReadingProgress(currentIndex = 9, totalItems = 10)
            yield()
            chapterRepo.lastUpdate?.read shouldBe true
            chapterRepo.lastUpdate?.lastPageRead shouldBe 9L
        }
    }

    @Test
    fun `native progress update at same index persists changed scroll offset`() {
        runBlocking {
            val novel = Novel.create().copy(id = 1L, source = 10L, title = "Novel")
            val chapter = NovelChapter.create().copy(
                id = 5L,
                novelId = 1L,
                name = "Chapter 1",
                url = "https://example.org/ch1",
                lastPageRead = encodeNativeScrollProgress(index = 0, offsetPx = 0),
            )
            val chapterRepo = FakeNovelChapterRepository(chapter)

            val screenModel = trackedNovelReaderScreenModel(
                chapterId = chapter.id,
                novelChapterRepository = chapterRepo,
                getNovel = GetNovel(FakeNovelRepository(novel)),
                sourceManager = FakeNovelSourceManager(sourceId = novel.source, chapterHtml = "<p>Hello</p>"),
                pluginAssetBindings = emptyPluginAssetBindings(),
                novelReaderPreferences = createNovelReaderPreferences(),
                isSystemDark = { false },
            )

            withTimeout(1_000) {
                while (screenModel.state.value is NovelReaderScreenModel.State.Loading) {
                    yield()
                }
            }

            val updatedProgress = encodeNativeScrollProgress(index = 0, offsetPx = 420)
            screenModel.updateReadingProgress(
                currentIndex = 0,
                totalItems = 10,
                persistedProgress = updatedProgress,
            )
            yield()

            chapterRepo.lastUpdate?.read shouldBe false
            chapterRepo.lastUpdate?.lastPageRead shouldBe updatedProgress
        }
    }

    @Test
    fun `computes previous and next chapter ids from source order`() {
        runBlocking {
            val novel = Novel.create().copy(id = 991001L, source = 991010L, title = "Novel")
            val chapter1 = NovelChapter.create().copy(
                id = 991101L,
                novelId = novel.id,
                name = "Chapter 1",
                url = "https://example.org/ch1-prefetch-threshold",
                sourceOrder = 0L,
            )
            val chapter2 = NovelChapter.create().copy(
                id = 991102L,
                novelId = novel.id,
                name = "Chapter 2",
                url = "https://example.org/ch2-prefetch-threshold",
                sourceOrder = 1L,
            )
            val chapter3 = NovelChapter.create().copy(
                id = 3L,
                novelId = 1L,
                name = "Chapter 3",
                url = "https://example.org/ch3",
                sourceOrder = 2L,
            )
            val chapterRepo = FakeNovelChapterRepository(chapter2, listOf(chapter1, chapter2, chapter3))

            val screenModel = trackedNovelReaderScreenModel(
                chapterId = chapter2.id,
                novelChapterRepository = chapterRepo,
                getNovel = GetNovel(FakeNovelRepository(novel)),
                sourceManager = FakeNovelSourceManager(sourceId = novel.source, chapterHtml = "<p>Hello</p>"),
                pluginAssetBindings = emptyPluginAssetBindings(),
                novelReaderPreferences = createNovelReaderPreferences(),
                isSystemDark = { false },
            )

            withTimeout(1_000) {
                while (screenModel.state.value is NovelReaderScreenModel.State.Loading) {
                    yield()
                }
            }

            val state = screenModel.state.value
            state.shouldBeInstanceOf<NovelReaderScreenModel.State.Success>()
            state.previousChapterId shouldBe chapter1.id
            state.nextChapterId shouldBe chapter3.id
            chapterRepo.lastApplyScanlatorFilter shouldBe true
        }
    }

    @Test
    fun `computes previous and next chapter ids from the active branch subset`() {
        runBlocking {
            val novel = Novel.create().copy(id = 992001L, source = 992010L, title = "Novel")
            val selectedBranchChapter1 = NovelChapter.create().copy(
                id = 992101L,
                novelId = novel.id,
                name = "Chapter 1 - SeRa",
                url = "https://example.org/ch1-sera",
                sourceOrder = 10L,
                chapterNumber = 1.0,
                scanlator = "SeRa",
            )
            val selectedBranchChapter2 = NovelChapter.create().copy(
                id = 992102L,
                novelId = novel.id,
                name = "Chapter 2 - SeRa",
                url = "https://example.org/ch2-sera",
                sourceOrder = 20L,
                chapterNumber = 2.0,
                scanlator = "SeRa",
            )
            val chapterRepo = FakeNovelChapterRepository(
                chapter = selectedBranchChapter1,
                chaptersByNovel = listOf(selectedBranchChapter1, selectedBranchChapter2),
            )

            val screenModel = trackedNovelReaderScreenModel(
                chapterId = selectedBranchChapter1.id,
                novelChapterRepository = chapterRepo,
                getNovel = GetNovel(FakeNovelRepository(novel)),
                sourceManager = FakeNovelSourceManager(sourceId = novel.source, chapterHtml = "<p>Hello</p>"),
                pluginAssetBindings = emptyPluginAssetBindings(),
                novelReaderPreferences = createNovelReaderPreferences(),
                isSystemDark = { false },
            )

            withTimeout(1_000) {
                while (screenModel.state.value is NovelReaderScreenModel.State.Loading) {
                    yield()
                }
            }

            val state = screenModel.state.value
            state.shouldBeInstanceOf<NovelReaderScreenModel.State.Success>()
            state.previousChapterId shouldBe null
            state.nextChapterId shouldBe selectedBranchChapter2.id
            chapterRepo.lastApplyScanlatorFilter shouldBe true
        }
    }

    @Test
    fun `prefetches next chapter after reaching 50 percent progress when enabled`() {
        runBlocking {
            val novel = Novel.create().copy(id = 991001L, source = 991010L, title = "Novel")
            val chapter1 = NovelChapter.create().copy(
                id = 991101L,
                novelId = novel.id,
                name = "Chapter 1",
                url = "https://example.org/ch1-prefetch-threshold",
                sourceOrder = 0L,
            )
            val chapter2 = NovelChapter.create().copy(
                id = 991102L,
                novelId = novel.id,
                name = "Chapter 2",
                url = "https://example.org/ch2-prefetch-threshold",
                sourceOrder = 1L,
            )
            val chapterRepo = FakeNovelChapterRepository(chapter1, listOf(chapter1, chapter2))
            val requestedUrls = Collections.synchronizedList(mutableListOf<String>())
            val prefs = createNovelReaderPreferences().also {
                it.prefetchNextChapter().set(true)
            }
            prefs.prefetchNextChapter().get() shouldBe true

            val screenModel = trackedNovelReaderScreenModel(
                chapterId = chapter1.id,
                novelChapterRepository = chapterRepo,
                getNovel = GetNovel(FakeNovelRepository(novel)),
                sourceManager = FakeNovelSourceManager(
                    sourceId = novel.source,
                    chapterHtml = "<p>fallback</p>",
                    chapterHtmlByUrl = mapOf(
                        chapter1.url to "<p>One</p>",
                        chapter2.url to "<p>Two</p>",
                    ),
                    requestedChapterUrls = requestedUrls,
                ),
                pluginAssetBindings = emptyPluginAssetBindings(),
                novelReaderPreferences = prefs,
                isSystemDark = { false },
            )

            withTimeout(1_000) {
                while (screenModel.state.value is NovelReaderScreenModel.State.Loading) {
                    yield()
                }
            }
            screenModel.state.value
                .shouldBeInstanceOf<NovelReaderScreenModel.State.Success>()
                .readerSettings
                .prefetchNextChapter shouldBe true

            requestedUrls.size shouldBe 1
            requestedUrls.contains(chapter2.url) shouldBe false

            screenModel.updateReadingProgress(currentIndex = 4, totalItems = 10)
            yield()

            // 5s wall-clock: the 1s budget made this a reproducible flake when the class runs in
            // one JVM slice with other heavy suites (prefetch legitimately starts, just later).
            withTimeout(5_000) {
                while (!requestedUrls.contains(chapter2.url)) {
                    yield()
                }
            }
            requestedUrls.contains(chapter1.url) shouldBe true
            requestedUrls.contains(chapter2.url) shouldBe true
        }
    }

    @Test
    fun `toggle chapter bookmark updates repository and state`() {
        runBlocking {
            val novel = Novel.create().copy(id = 1L, source = 10L, title = "Novel")
            val chapter = NovelChapter.create().copy(
                id = 5L,
                novelId = 1L,
                name = "Chapter 1",
                url = "https://example.org/ch1",
                bookmark = false,
            )
            val chapterRepo = FakeNovelChapterRepository(chapter)

            val screenModel = trackedNovelReaderScreenModel(
                chapterId = chapter.id,
                novelChapterRepository = chapterRepo,
                getNovel = GetNovel(FakeNovelRepository(novel)),
                sourceManager = FakeNovelSourceManager(sourceId = novel.source, chapterHtml = "<p>Hello</p>"),
                pluginAssetBindings = emptyPluginAssetBindings(),
                novelReaderPreferences = createNovelReaderPreferences(),
                isSystemDark = { false },
            )

            withTimeout(1_000) {
                while (screenModel.state.value is NovelReaderScreenModel.State.Loading) {
                    yield()
                }
            }

            screenModel.toggleChapterBookmark()

            // Wait for the async repository update to complete
            withTimeout(1_000) {
                while (chapterRepo.lastUpdate == null) {
                    yield()
                }
            }

            withTimeout(1_000) {
                while ((screenModel.state.value as? NovelReaderScreenModel.State.Success)?.chapter?.bookmark != true) {
                    yield()
                }
            }

            chapterRepo.lastUpdate?.bookmark shouldBe true
            val state = screenModel.state.value.shouldBeInstanceOf<NovelReaderScreenModel.State.Success>()
            state.chapter.bookmark shouldBe true
        }
    }

    @Test
    fun `rapid progress updates coalesce while repository write is in flight`() {
        runBlocking {
            val novel = Novel.create().copy(id = 1L, source = 10L, title = "Novel")
            val chapter = NovelChapter.create().copy(
                id = 5L,
                novelId = 1L,
                name = "Chapter 1",
                url = "https://example.org/ch1",
            )
            val chapterRepo = BlockingNovelChapterRepository(chapter)

            val screenModel = trackedNovelReaderScreenModel(
                chapterId = chapter.id,
                novelChapterRepository = chapterRepo,
                getNovel = GetNovel(FakeNovelRepository(novel)),
                sourceManager = FakeNovelSourceManager(sourceId = novel.source, chapterHtml = "<p>Hello</p>"),
                pluginAssetBindings = emptyPluginAssetBindings(),
                novelReaderPreferences = createNovelReaderPreferences(),
                isSystemDark = { false },
            )

            withTimeout(1_000) {
                while (screenModel.state.value is NovelReaderScreenModel.State.Loading) {
                    yield()
                }
            }

            screenModel.updateReadingProgress(currentIndex = 1, totalItems = 10)
            withTimeout(1_000) {
                while (chapterRepo.startedUpdates.isEmpty()) {
                    yield()
                }
            }

            screenModel.updateReadingProgress(currentIndex = 2, totalItems = 10)
            screenModel.updateReadingProgress(currentIndex = 3, totalItems = 10)
            yield()

            chapterRepo.startedUpdates.size shouldBe 1

            chapterRepo.allowNextUpdate()
            withTimeout(1_000) {
                while (chapterRepo.startedUpdates.size < 2) {
                    yield()
                }
            }

            chapterRepo.allowNextUpdate()
            withTimeout(1_000) {
                while (chapterRepo.completedUpdates.size < 2) {
                    yield()
                }
            }

            chapterRepo.completedUpdates.size shouldBe 2
            chapterRepo.completedUpdates[0].lastPageRead shouldBe 1L
            chapterRepo.completedUpdates[1].lastPageRead shouldBe 3L
        }
    }

    @Test
    fun `flush pending progress waits for the in flight chapter update`() {
        runBlocking {
            val novel = Novel.create().copy(id = 1L, source = 10L, title = "Novel")
            val chapter = NovelChapter.create().copy(
                id = 5L,
                novelId = 1L,
                name = "Chapter 1",
                url = "https://example.org/ch1",
            )
            val chapterRepo = BlockingNovelChapterRepository(chapter)

            val screenModel = trackedNovelReaderScreenModel(
                chapterId = chapter.id,
                novelChapterRepository = chapterRepo,
                getNovel = GetNovel(FakeNovelRepository(novel)),
                sourceManager = FakeNovelSourceManager(sourceId = novel.source, chapterHtml = "<p>Hello</p>"),
                pluginAssetBindings = emptyPluginAssetBindings(),
                novelReaderPreferences = createNovelReaderPreferences(),
                isSystemDark = { false },
            )

            withTimeout(1_000) {
                while (screenModel.state.value is NovelReaderScreenModel.State.Loading) {
                    yield()
                }
            }

            screenModel.updateReadingProgress(currentIndex = 1, totalItems = 10)
            withTimeout(1_000) {
                while (chapterRepo.startedUpdates.isEmpty()) {
                    yield()
                }
            }

            val flushJob = async { screenModel.awaitPendingProgressPersistence() }
            yield()
            flushJob.isCompleted shouldBe false

            chapterRepo.allowNextUpdate()
            flushJob.await()

            chapterRepo.completedUpdates.size shouldBe 1
            chapterRepo.completedUpdates.single().lastPageRead shouldBe 1L
        }
    }

    private fun setPrivateField(target: Any, name: String, value: Any?) {
        val field = target.javaClass.getDeclaredField(name)
        field.isAccessible = true
        field.set(target, value)
    }

    private inline fun <reified T> getPrivateField(target: Any, name: String): T {
        val field = target.javaClass.getDeclaredField(name)
        field.isAccessible = true
        @Suppress("UNCHECKED_CAST")
        return field.get(target) as T
    }

    private inline fun <reified T> getPrivateFieldOrNull(target: Any, name: String): T? {
        val field = target.javaClass.getDeclaredField(name)
        field.isAccessible = true
        @Suppress("UNCHECKED_CAST")
        return field.get(target) as T?
    }

    private fun invokePrivateClearChapterTransientState(target: Any) {
        val method = target.javaClass.getDeclaredMethod("clearChapterTransientState")
        method.isAccessible = true
        method.invoke(target)
    }

    private fun invokePrivateUpdateContent(
        target: Any,
        settings: NovelReaderSettings,
    ) {
        val method = target.javaClass.getDeclaredMethod("updateContent", NovelReaderSettings::class.java)
        method.isAccessible = true
        method.invoke(target, settings)
    }

    private fun invokePrivateCurrentParsedTextBlocks(target: Any): List<String> {
        val method = target.javaClass.getDeclaredMethod("currentParsedTextBlocks")
        method.isAccessible = true
        @Suppress("UNCHECKED_CAST")
        return method.invoke(target) as List<String>
    }

    private fun invokePrivateResolveTranslatedTtsChapterModel(
        target: Any,
        chapterId: Long,
        chapterTitle: String,
        originalContentBlocks: List<NovelReaderScreenModel.ContentBlock>,
        richContentBlocks: List<NovelRichContentBlock>,
        settings: NovelReaderSettings,
    ): eu.kanade.tachiyomi.ui.reader.novel.tts.NovelTtsChapterModel? {
        val ttsController = getPrivateField<NovelTtsController>(target, "ttsController")
        return ttsController.resolveTranslatedTtsChapterModel(
            chapterId = chapterId,
            chapterTitle = chapterTitle,
            originalContentBlocks = originalContentBlocks,
            richContentBlocks = richContentBlocks,
            settings = settings,
        )
    }

    private class FakeNovelChapterRepository(
        private val chapter: NovelChapter?,
        private val chaptersByNovel: List<NovelChapter> = emptyList(),
    ) : NovelChapterRepository {
        override suspend fun addAllChapters(chapters: List<NovelChapter>): List<NovelChapter> = chapters
        var lastUpdate: NovelChapterUpdate? = null
        var lastApplyScanlatorFilter: Boolean? = null
        override suspend fun updateChapter(chapterUpdate: NovelChapterUpdate) {
            lastUpdate = chapterUpdate
        }
        override suspend fun updateAllChapters(chapterUpdates: List<NovelChapterUpdate>) = Unit
        override suspend fun removeChaptersWithIds(chapterIds: List<Long>) = Unit
        override suspend fun getChapterByNovelId(novelId: Long, applyScanlatorFilter: Boolean): List<NovelChapter> {
            lastApplyScanlatorFilter = applyScanlatorFilter
            return chaptersByNovel
        }
        override suspend fun getScanlatorsByNovelId(novelId: Long) = chaptersByNovel.mapNotNull { it.scanlator }
        override fun getScanlatorsByNovelIdAsFlow(novelId: Long): Flow<List<String>> = MutableStateFlow(emptyList())
        override suspend fun getBookmarkedChaptersByNovelId(novelId: Long) = emptyList<NovelChapter>()
        override suspend fun getChapterById(id: Long): NovelChapter? =
            chapter?.takeIf { it.id == id } ?: chaptersByNovel.firstOrNull { it.id == id }
        override fun getChapterByNovelIdAsFlow(
            novelId: Long,
            applyScanlatorFilter: Boolean,
        ): Flow<List<NovelChapter>> = MutableStateFlow(emptyList())
        override suspend fun getChapterByUrlAndNovelId(url: String, novelId: Long): NovelChapter? = null
        override suspend fun syncChapters(
            toAdd: List<NovelChapter>,
            toUpdate: List<NovelChapterUpdate>,
            toDelete: List<Long>,
        ): List<NovelChapter> = emptyList()
    }

    private class BlockingNovelChapterRepository(
        private val chapter: NovelChapter?,
    ) : NovelChapterRepository {
        val startedUpdates = mutableListOf<NovelChapterUpdate>()
        val completedUpdates = mutableListOf<NovelChapterUpdate>()
        private val updatePermits = Channel<Unit>(capacity = Channel.UNLIMITED)

        fun allowNextUpdate() {
            updatePermits.trySend(Unit)
        }

        override suspend fun addAllChapters(chapters: List<NovelChapter>): List<NovelChapter> = chapters

        override suspend fun updateChapter(chapterUpdate: NovelChapterUpdate) {
            startedUpdates += chapterUpdate
            updatePermits.receive()
            completedUpdates += chapterUpdate
        }

        override suspend fun updateAllChapters(chapterUpdates: List<NovelChapterUpdate>) = Unit

        override suspend fun removeChaptersWithIds(chapterIds: List<Long>) = Unit

        override suspend fun getChapterByNovelId(
            novelId: Long,
            applyScanlatorFilter: Boolean,
        ): List<NovelChapter> = emptyList()

        override suspend fun getScanlatorsByNovelId(novelId: Long): List<String> = emptyList()

        override fun getScanlatorsByNovelIdAsFlow(novelId: Long): Flow<List<String>> = MutableStateFlow(emptyList())

        override suspend fun getBookmarkedChaptersByNovelId(novelId: Long): List<NovelChapter> = emptyList()

        override suspend fun getChapterById(id: Long): NovelChapter? =
            chapter?.takeIf { it.id == id }

        override fun getChapterByNovelIdAsFlow(
            novelId: Long,
            applyScanlatorFilter: Boolean,
        ): Flow<List<NovelChapter>> = MutableStateFlow(emptyList())

        override suspend fun getChapterByUrlAndNovelId(url: String, novelId: Long): NovelChapter? = null
        override suspend fun syncChapters(
            toAdd: List<NovelChapter>,
            toUpdate: List<NovelChapterUpdate>,
            toDelete: List<Long>,
        ): List<NovelChapter> = emptyList()
    }

    private fun emptyPluginAssetBindings(): NovelPluginAssetBindings {
        val dir = java.nio.file.Files.createTempDirectory("novel-plugin-assets").toFile()
        return NovelPluginAssetBindings(tachiyomi.data.extension.novel.NovelPluginStorage(dir))
    }

    private fun writePluginAssets(
        pluginId: String,
        script: String = "console.log('main');",
        customJs: String? = null,
        customCss: String? = null,
    ): NovelPluginAssetBindings {
        val dir = java.nio.file.Files.createTempDirectory("novel-plugin-assets").toFile()
        val storage = tachiyomi.data.extension.novel.NovelPluginStorage(dir)
        storage.writePluginFiles(
            pluginId = pluginId,
            script = script.toByteArray(),
            customJs = customJs?.toByteArray(),
            customCss = customCss?.toByteArray(),
        )
        return NovelPluginAssetBindings(storage)
    }

    private class FakeNovelHistoryRepository : NovelHistoryRepository {
        val updates = mutableListOf<NovelHistoryUpdate>()
        val lastUpdate: NovelHistoryUpdate?
            get() = updates.lastOrNull()

        override fun getNovelHistory(query: String): Flow<List<NovelHistoryWithRelations>> =
            MutableStateFlow(emptyList())

        override suspend fun getLastNovelHistory(): NovelHistoryWithRelations? = null

        override suspend fun getTotalReadDuration(): Long = 0L

        override suspend fun getHistoryByNovelId(novelId: Long): List<NovelHistory> = emptyList()

        override suspend fun resetNovelHistory(historyId: Long) = Unit

        override suspend fun resetHistoryByNovelId(novelId: Long) = Unit

        override suspend fun deleteAllNovelHistory(): Boolean = true

        override suspend fun upsertNovelHistory(historyUpdate: NovelHistoryUpdate) {
            updates += historyUpdate
        }
    }

    private class FakeNovelHighlightRepository : tachiyomi.domain.book.novel.repository.NovelHighlightRepository {
        val items = mutableListOf<tachiyomi.domain.book.novel.model.NovelHighlight>()
        private val flow = MutableStateFlow<List<tachiyomi.domain.book.novel.model.NovelHighlight>>(emptyList())
        private var nextId = 1L

        override fun subscribeForNovel(
            novelId: Long,
        ): Flow<List<tachiyomi.domain.book.novel.model.NovelHighlight>> = flow

        override fun subscribeForChapter(
            chapterId: Long,
        ): Flow<List<tachiyomi.domain.book.novel.model.NovelHighlight>> = flow

        override fun subscribeAll(): Flow<List<tachiyomi.domain.book.novel.model.NovelHighlightWithChapter>> =
            kotlinx.coroutines.flow.flowOf(emptyList())

        override suspend fun countAll(): Int = items.size

        override suspend fun getForNovel(novelId: Long): List<tachiyomi.domain.book.novel.model.NovelHighlight> =
            items.filter { it.novelId == novelId }

        override suspend fun add(highlight: tachiyomi.domain.book.novel.model.NovelHighlight): Long {
            val stored = highlight.copy(id = nextId++)
            items += stored
            flow.value = items.toList()
            return stored.id
        }

        override suspend fun updateNoteAndColor(
            highlightId: Long,
            note: String,
            colorArgb: Long,
            updatedAt: Long,
        ) = Unit

        override suspend fun reanchor(
            highlightId: Long,
            blockIndex: Int,
            charStart: Int,
            charEndExclusive: Int,
            updatedAt: Long,
        ) = Unit

        override suspend fun delete(highlightId: Long) {
            items.removeAll { it.id == highlightId }
            flow.value = items.toList()
        }
    }

    private fun createNovelReaderPreferences(
        selectedTextTranslationEnabled: Boolean = false,
        ttsEnabled: Boolean = false,
    ): NovelReaderPreferences {
        return NovelReaderPreferences(
            preferenceStore = ReactivePreferenceStore(),
            json = Json { encodeDefaults = true },
        ).also { prefs ->
            // Unit tests run without Android Application in Injekt; avoid touching disk cache store.
            prefs.cacheReadChapters().set(false)
            prefs.cacheReadChaptersUnlimited().set(false)
            prefs.selectedTextTranslationEnabled().set(selectedTextTranslationEnabled)
            prefs.ttsEnabled().set(ttsEnabled)
        }
    }

    @Test
    fun `reader profile catalogue changes refresh frozen cache and TTS settings without a preference write`() =
        runBlocking<Unit> {
            val caller = Thread.currentThread().id
            val threads = java.util.concurrent.ConcurrentLinkedQueue<Long>()
            val novel = Novel.create().copy(id = 1, source = 10, title = "Novel")
            val chapter = NovelChapter.create().copy(id = 5, novelId = 1, name = "Chapter", url = "/chapter")
            val connection =
                ConnectionProfile(
                    "00000000-0000-0000-0000-000000000061",
                    "Custom",
                    TranslationProtocol.OPENAI_CHAT,
                    "https://example.test/first/v1",
                    ProfileAuth.NONE,
                )
            val profile = TranslationProfile(
                "00000000-0000-0000-0000-000000000062",
                "Profile",
                connection.id,
                ModelSelection("first-model"),
                TranslationLanguages("English", "Russian"),
            )
            val catalog = MutableStateFlow(ProfileCatalog(connections = listOf(connection), profiles = listOf(profile)))
            val repo = mockk<TranslationProfileRepository> { every { observeCatalog() } returns catalog }
            val prefs = createNovelReaderPreferences().also { it.geminiEnabled().set(true) }
            val model =
                trackedNovelReaderScreenModel(
                    chapter.id, FakeNovelChapterRepository(chapter), GetNovel(FakeNovelRepository(novel)),
                    FakeNovelSourceManager(novel.source, "<p>Hello</p>"), emptyPluginAssetBindings(), prefs, { false },
                    translationProfiles = repo, prepareTranslationSettings = { base, _ ->
                        threads += Thread.currentThread().id
                        val value = catalog.value
                        base.withTranslationProfile(value.profiles.single(), value.connections.single())
                            .copy(systemPromptSnapshot = "Frozen prompt")
                    },
                )
            withTimeout(5_000) {
                while (
                    (model.state.value as? NovelReaderScreenModel.State.Success)
                        ?.readerSettings?.translationProfile?.exactModelId != "first-model"
                ) {
                    delay(10)
                }
            }
            catalog.value =
                catalog.value.copy(
                    connections = listOf(connection.copy(baseUrl = "https://example.test/second/v1")),
                    profiles = listOf(profile.copy(model = ModelSelection("second-model"))),
                )
            withTimeout(5_000) {
                while (
                    (model.state.value as? NovelReaderScreenModel.State.Success)
                        ?.readerSettings?.translationProfile?.exactModelId != "second-model"
                ) {
                    delay(10)
                }
            }
            val settings = (model.state.value as NovelReaderScreenModel.State.Success).readerSettings
            settings.connectionProfile?.baseUrl shouldBe "https://example.test/second/v1"
            settings.systemPromptSnapshot shouldBe "Frozen prompt"
            settings.geminiApiKey shouldBe ""
            (threads.isNotEmpty() && threads.none { it == caller }) shouldBe true
        }

    @Test
    fun `profile preparation failure keeps original reading without enabling a legacy fallback`() = runBlocking<Unit> {
        val novel = Novel.create().copy(id = 1, source = 10, title = "Novel")
        val chapter = NovelChapter.create().copy(id = 5, novelId = 1, name = "Chapter", url = "/chapter")
        val prefs = createNovelReaderPreferences().also { it.geminiEnabled().set(true) }
        val model =
            trackedNovelReaderScreenModel(
                chapter.id,
                FakeNovelChapterRepository(chapter),
                GetNovel(FakeNovelRepository(novel)),
                FakeNovelSourceManager(novel.source, "<p>Hello</p>"),
                emptyPluginAssetBindings(),
                prefs,
                { false },
                prepareTranslationSettings = { _, _ -> error("Profile unavailable") },
            )
        withTimeout(5_000) { while (model.state.value is NovelReaderScreenModel.State.Loading) delay(10) }
        val state = model.state.value.shouldBeInstanceOf<NovelReaderScreenModel.State.Success>()
        state.readerSettings.geminiEnabled shouldBe false
        prefs.geminiEnabled().get() shouldBe true
        state.contentBlocks.filterIsInstance<NovelReaderScreenModel.ContentBlock.Text>().any {
            it.text.contains("Hello")
        } shouldBe
            true
    }

    private fun trackedNovelReaderScreenModel(
        chapterId: Long,
        novelChapterRepository: NovelChapterRepository,
        getNovel: GetNovel,
        sourceManager: NovelSourceManager,
        pluginAssetBindings: NovelPluginAssetBindings,
        novelReaderPreferences: NovelReaderPreferences,
        isSystemDark: () -> Boolean,
        historyRepository: NovelHistoryRepository = FakeNovelHistoryRepository(),
        googleTranslationService: GoogleTranslationService = this.googleTranslationService,
        translationQueueManager: TranslationQueueManager = this.translationQueueManager,
        novelDownloadManager: NovelDownloadManager? = null,
        activityDataRepository: ActivityDataRepository = mockk(relaxed = true),
        addNovelHighlight: tachiyomi.domain.book.novel.interactor.AddNovelHighlight =
            tachiyomi.domain.book.novel.interactor.AddNovelHighlight(FakeNovelHighlightRepository()),
        novelHighlightRepository: tachiyomi.domain.book.novel.repository.NovelHighlightRepository? = null,
        translationProfiles: TranslationProfileRepository? = null,
        prepareTranslationSettings: suspend (
            NovelReaderSettings,
            Long,
        ) -> NovelReaderSettings = { settings, _ -> settings },
    ): NovelReaderScreenModel {
        ensureReaderScreenModelDependencies()
        val resolvedHighlightRepository = novelHighlightRepository ?: run {
            runCatching { Injekt.get<tachiyomi.domain.book.novel.repository.NovelHighlightRepository>() }
                .getOrNull()
                ?: FakeNovelHighlightRepository().also {
                    Injekt.addSingleton(
                        fullType<tachiyomi.domain.book.novel.repository.NovelHighlightRepository>(),
                        it,
                    )
                }
        }
        return NovelReaderScreenModel(
            chapterId = chapterId,
            novelChapterRepository = novelChapterRepository,
            syncNovelChaptersWithSource = syncNovelChaptersWithSource,
            getNovel = getNovel,
            sourceManager = sourceManager,
            novelDownloadManager = novelDownloadManager ?: NovelDownloadManager(
                application = null,
                sourceManager = sourceManager,
                storageManager = null,
                downloadCache = null,
            ),
            pluginAssetBindings = pluginAssetBindings,
            historyRepository = historyRepository,
            novelReaderPreferences = novelReaderPreferences,
            isSystemDark = isSystemDark,
            geminiTranslationService = geminiTranslationService,
            openRouterTranslationService = openRouterTranslationService,
            openRouterModelsService = openRouterModelsService,
            deepSeekTranslationService = deepSeekTranslationService,
            deepSeekModelsService = deepSeekModelsService,
            googleTranslationService = googleTranslationService,
            translationQueueManager = translationQueueManager,
            activityDataRepository = activityDataRepository,
            addNovelHighlight = addNovelHighlight,
            novelHighlightRepository = resolvedHighlightRepository,
            translationProfiles = translationProfiles,
            prepareTranslationSettings = prepareTranslationSettings,
        ).also(activeScreenModels::add)
    }

    private fun ensureReaderScreenModelDependencies() {
        val filesDir = java.io.File(System.getProperty("java.io.tmpdir"), "novel-reader-test-files")
            .apply { mkdirs() }
        val cacheDir = java.io.File(System.getProperty("java.io.tmpdir"), "novel-reader-test-cache")
            .apply { mkdirs() }
        val application = mockk<Application>(relaxed = true)
        every { application.filesDir } returns filesDir
        every { application.cacheDir } returns cacheDir
        // A relaxed ConnectivityManager reports no internet capability, which silently disables prefetch.
        every { application.getSystemService(ConnectivityManager::class.java) } returns null
        Injekt.addSingleton(fullType<Application>(), application)

        val networkHelper = mockk<NetworkHelper>()
        every { networkHelper.client } returns OkHttpClient()
        Injekt.addSingleton(fullType<NetworkHelper>(), networkHelper)

        Injekt.addSingleton(fullType<Json>(), Json { encodeDefaults = true })

        val testTranslationQueueManager = mockk<TranslationQueueManager>(relaxed = true)
        every {
            testTranslationQueueManager.activeTranslation
        } returns MutableStateFlow<TranslationQueueItem?>(null)
        // This singleton outlives the class: suites resolving the queue from Injekt must receive
        // completing flows, never relaxed mocks whose collectors suspend forever.
        every { testTranslationQueueManager.queue } returns MutableStateFlow(emptyList())
        every { testTranslationQueueManager.observeProgress(any()) } returns emptyFlow()
        every { testTranslationQueueManager.progressUpdates } returns emptyFlow()
        every { testTranslationQueueManager.repository } returns mockk(relaxed = true) {
            coEvery { getByChapterId(any()) } returns null
            every { observeRuns(any()) } returns flowOf(emptyList())
        }
        Injekt.addSingleton(fullType<TranslationQueueManager>(), testTranslationQueueManager)

        runCatching { Injekt.get<NovelReaderPreferences>() }
            .getOrElse {
                Injekt.addSingleton(
                    fullType<NovelReaderPreferences>(),
                    NovelReaderPreferences(PersistingPreferenceStore()),
                )
            }

        runCatching { Injekt.get<GetNovelIncognitoState>() }
            .getOrElse {
                // Registered in DomainModule for the app; unit tests never run that module. Build the
                // real interactor so incognito preferences behave exactly as they do in production.
                val basePreferences = runCatching { Injekt.get<BasePreferences>() }
                    .getOrElse {
                        // ReactivePreferenceStore, not InMemoryPreferenceStore: the latter hands out a
                        // fresh preference per lookup, so a set() in a test would be invisible here.
                        BasePreferences(mockk(relaxed = true), PersistingPreferenceStore())
                            .also { Injekt.addSingleton(fullType<BasePreferences>(), it) }
                    }
                val sourcePreferences = runCatching { Injekt.get<SourcePreferences>() }
                    .getOrElse {
                        SourcePreferences(PersistingPreferenceStore())
                            .also { Injekt.addSingleton(fullType<SourcePreferences>(), it) }
                    }
                val extensionManager = runCatching { Injekt.get<NovelExtensionManager>() }
                    .getOrElse {
                        mockk<NovelExtensionManager>(relaxed = true).also { manager ->
                            every { manager.getPluginId(any()) } returns null
                            every { manager.getPluginIdAsFlow(any()) } returns flowOf(null)
                            every { manager.isNsfwForSource(any()) } returns false
                            every { manager.isNsfwForSourceAsFlow(any()) } returns flowOf(false)
                            Injekt.addSingleton(fullType<NovelExtensionManager>(), manager)
                        }
                    }
                Injekt.addSingleton(
                    fullType<GetNovelIncognitoState>(),
                    GetNovelIncognitoState(basePreferences, sourcePreferences, extensionManager),
                )
            }

        runCatching { Injekt.get<TrackPreferences>() }
            .getOrElse {
                val trackPreferences = mockk<TrackPreferences>(relaxed = true)
                every { trackPreferences.autoUpdateTrackOnMarkRead() } returns object : Preference<AutoTrackState> {
                    override fun get() = AutoTrackState.ALWAYS
                    override fun set(value: AutoTrackState) {}
                    override fun isSet() = true
                    override fun defaultValue() = AutoTrackState.ALWAYS
                    override fun key() = "pref_auto_update_novel_on_mark_read"
                    override fun changes() = MutableStateFlow(get())
                    override fun stateIn(scope: CoroutineScope) = MutableStateFlow(get())
                    override fun delete() {}
                }
                every { trackPreferences.autoUpdateTrack() } returns object : Preference<Boolean> {
                    override fun get() = true
                    override fun set(value: Boolean) {}
                    override fun isSet() = true
                    override fun defaultValue() = true
                    override fun key() = "pref_auto_update_novel_sync_key"
                    override fun changes() = MutableStateFlow(get())
                    override fun stateIn(scope: CoroutineScope) = MutableStateFlow(get())
                    override fun delete() {}
                }
                Injekt.addSingleton(fullType<TrackPreferences>(), trackPreferences)
            }
        runCatching { Injekt.get<TrackNovelChapter>() }
            .getOrElse {
                Injekt.addSingleton(fullType<TrackNovelChapter>(), mockk<TrackNovelChapter>(relaxed = true))
            }

        // Resolved from Injekt by NovelReaderScreenModel's constructor; register them here so the
        // class also runs in an isolated test slice instead of relying on other test classes in the
        // same JVM having populated the global Injekt scope first.
        runCatching { Injekt.get<UpdateNovel>() }
            .getOrElse {
                Injekt.addSingleton(
                    fullType<UpdateNovel>(),
                    UpdateNovel(
                        mockk<NovelRepository>(relaxed = true),
                        tachiyomi.domain.entries.novel.interactor.NovelFetchInterval(
                            tachiyomi.domain.items.novelchapter.interactor.GetNovelChapters(mockk(relaxed = true)),
                        ),
                    ),
                )
            }
        runCatching { Injekt.get<ReaderPreferences>() }
            .getOrElse {
                Injekt.addSingleton(
                    fullType<ReaderPreferences>(),
                    ReaderPreferences(InMemoryPreferenceStore()),
                )
            }

        runCatching { Injekt.get<tachiyomi.domain.book.novel.interactor.GetNovelBookState>() }
            .getOrElse {
                // Registered in DomainModule with addFactory for the app; unit tests never run that
                // module, so back the interactor with a repository that reports no saved book state.
                val bookStateRepository =
                    mockk<tachiyomi.domain.book.novel.repository.NovelBookStateRepository>(relaxed = true)
                coEvery { bookStateRepository.getBookState(any()) } returns null
                every { bookStateRepository.subscribeBookState(any()) } returns flowOf(null)
                every { bookStateRepository.subscribeEnabledBookStates() } returns flowOf(emptyList())
                coEvery { bookStateRepository.getAllBookStates() } returns emptyList()
                Injekt.addSingleton(
                    fullType<tachiyomi.domain.book.novel.repository.NovelBookStateRepository>(),
                    bookStateRepository,
                )
                Injekt.addSingleton(
                    fullType<tachiyomi.domain.book.novel.interactor.GetNovelBookState>(),
                    tachiyomi.domain.book.novel.interactor.GetNovelBookState(bookStateRepository),
                )
                Injekt.addSingleton(
                    fullType<tachiyomi.domain.book.novel.interactor.SetNovelBookProgress>(),
                    tachiyomi.domain.book.novel.interactor.SetNovelBookProgress(bookStateRepository),
                )
                Injekt.addSingleton(
                    fullType<tachiyomi.domain.book.novel.interactor.SetNovelBookEnabled>(),
                    tachiyomi.domain.book.novel.interactor.SetNovelBookEnabled(bookStateRepository),
                )
                Injekt.addSingleton(
                    fullType<tachiyomi.domain.book.novel.interactor.UpsertNovelBookState>(),
                    tachiyomi.domain.book.novel.interactor.UpsertNovelBookState(bookStateRepository),
                )
                Injekt.addSingleton(
                    fullType<tachiyomi.domain.book.novel.interactor.DeleteNovelBookState>(),
                    tachiyomi.domain.book.novel.interactor.DeleteNovelBookState(bookStateRepository),
                )
            }

        every { getNovelSeriesWithEntries.subscribe(any()) } returns MutableStateFlow(null)
        Injekt.addSingleton(fullType<GetNovelSeriesWithEntries>(), getNovelSeriesWithEntries)

        runCatching { Injekt.get<BasePreferences>() }
            .getOrElse {
                Injekt.addSingleton(
                    fullType<BasePreferences>(),
                    BasePreferences(Injekt.get<Application>(), ReactivePreferenceStore()),
                )
            }

        runCatching { Injekt.get<tachiyomi.domain.book.novel.repository.NovelHighlightRepository>() }
            .getOrElse {
                val highlightRepository = FakeNovelHighlightRepository()
                Injekt.addSingleton(
                    fullType<tachiyomi.domain.book.novel.repository.NovelHighlightRepository>(),
                    highlightRepository,
                )
                Injekt.addSingleton(
                    fullType<tachiyomi.domain.book.novel.interactor.AddNovelHighlight>(),
                    tachiyomi.domain.book.novel.interactor.AddNovelHighlight(highlightRepository),
                )
                Injekt.addSingleton(
                    fullType<tachiyomi.domain.book.novel.interactor.UpdateNovelHighlight>(),
                    tachiyomi.domain.book.novel.interactor.UpdateNovelHighlight(highlightRepository),
                )
                Injekt.addSingleton(
                    fullType<tachiyomi.domain.book.novel.interactor.DeleteNovelHighlight>(),
                    tachiyomi.domain.book.novel.interactor.DeleteNovelHighlight(highlightRepository),
                )
                Injekt.addSingleton(
                    fullType<tachiyomi.domain.book.novel.interactor.GetNovelHighlights>(),
                    tachiyomi.domain.book.novel.interactor.GetNovelHighlights(highlightRepository),
                )
            }

        runCatching { Injekt.get<tachiyomi.domain.discovery.repository.DiscoveryRepository>() }
            .getOrElse {
                Injekt.addSingleton(
                    fullType<tachiyomi.domain.discovery.repository.DiscoveryRepository>(),
                    mockk(relaxed = true),
                )
            }

        runCatching { Injekt.get<DownloadPreferences>() }
            .getOrElse {
                Injekt.addSingleton(
                    fullType<DownloadPreferences>(),
                    DownloadPreferences(PersistingPreferenceStore()),
                )
            }

        val novelCategoryRepository = runCatching { Injekt.get<NovelCategoryRepository>() }
            .getOrElse {
                mockk<NovelCategoryRepository>(relaxed = true).also {
                    Injekt.addSingleton(fullType<NovelCategoryRepository>(), it)
                }
            }

        runCatching { Injekt.get<GetNovelCategories>() }
            .getOrElse {
                Injekt.addSingleton(
                    fullType<GetNovelCategories>(),
                    GetNovelCategories(novelCategoryRepository),
                )
            }
    }

    private class ReactivePreferenceStore : PreferenceStore {
        private val values = mutableMapOf<String, Any?>()
        private val flows = mutableMapOf<String, MutableStateFlow<Any?>>()

        override fun getString(key: String, defaultValue: String): Preference<String> = createPreference(
            key,
            defaultValue,
        )

        override fun getLong(key: String, defaultValue: Long): Preference<Long> = createPreference(key, defaultValue)

        override fun getInt(key: String, defaultValue: Int): Preference<Int> = createPreference(key, defaultValue)

        override fun getFloat(key: String, defaultValue: Float): Preference<Float> = createPreference(key, defaultValue)

        override fun getBoolean(key: String, defaultValue: Boolean): Preference<Boolean> = createPreference(
            key,
            defaultValue,
        )

        override fun getStringSet(key: String, defaultValue: Set<String>): Preference<Set<String>> =
            createPreference(key, defaultValue)

        override fun <T> getObject(
            key: String,
            defaultValue: T,
            serializer: (T) -> String,
            deserializer: (String) -> T,
        ): Preference<T> = createPreference(key, defaultValue)

        override fun getAll(): Map<String, *> = values.toMap()

        @Suppress("UNCHECKED_CAST")
        private fun <T> createPreference(key: String, defaultValue: T): Preference<T> {
            val stateFlow = flows.getOrPut(key) {
                MutableStateFlow(values[key] ?: defaultValue)
            }
            return object : Preference<T> {
                override fun key(): String = key

                override fun get(): T = (values[key] as T?) ?: (stateFlow.value as T?) ?: defaultValue

                override fun set(value: T) {
                    values[key] = value
                    stateFlow.value = value
                }

                override fun isSet(): Boolean = values.containsKey(key)

                override fun delete() {
                    values.remove(key)
                    stateFlow.value = defaultValue
                }

                override fun defaultValue(): T = defaultValue

                override fun changes(): Flow<T> = stateFlow.map { (it as T?) ?: defaultValue }

                override fun stateIn(scope: CoroutineScope) =
                    changes().stateIn(scope, SharingStarted.Eagerly, get())
            }
        }
    }

    private class FakeNovelRepository(
        private val novel: Novel,
    ) : NovelRepository {
        override suspend fun getNovelById(id: Long): Novel = novel
        override fun getNovelByIdAsFlow(id: Long) = MutableStateFlow(novel)
        override suspend fun getNovelByUrlAndSourceId(url: String, sourceId: Long): Novel? = null
        override fun getNovelByUrlAndSourceIdAsFlow(url: String, sourceId: Long) = MutableStateFlow<Novel?>(null)
        override suspend fun getNovelFavorites(): List<Novel> = emptyList()
        override suspend fun getReadNovelNotInLibrary(): List<Novel> = emptyList()

        override fun getUpcomingNovels(statuses: Set<Long>): kotlinx.coroutines.flow.Flow<List<Novel>> =
            kotlinx.coroutines.flow.flowOf(emptyList())
        override suspend fun getLibraryNovel(): List<LibraryNovel> = emptyList()
        override fun getLibraryNovelAsFlow() = MutableStateFlow(emptyList<LibraryNovel>())
        override fun getNovelFavoritesBySourceId(sourceId: Long) = MutableStateFlow(emptyList<Novel>())
        override suspend fun insertNovel(novel: Novel): Long? = null
        override suspend fun updateNovel(update: NovelUpdate): Boolean = true
        override suspend fun updateAllNovel(novelUpdates: List<NovelUpdate>): Boolean = true
        override suspend fun resetNovelViewerFlags(): Boolean = true

        override suspend fun updateNovelMetadata(
            novelId: Long,
            customTitle: String?,
            customAuthor: String?,
            customDescription: String?,
            customGenre: List<String>?,
            customStatus: Long?,
        ): Boolean = true
    }

    private class FakeNovelSourceManager(
        private val sourceId: Long,
        private val chapterHtml: String,
        private val chapterHtmlByUrl: Map<String, String> = emptyMap(),
        private val requestedChapterUrls: MutableList<String>? = null,
        private val chapterWebUrlResolver: ((String, String?) -> String?)? = null,
        private val onGetChapterText: (() -> Unit)? = null,
        private val pluginId: String = "",
        private val siteUrl: String? = null,
    ) : NovelSourceManager {
        override val isInitialized = MutableStateFlow(true)
        override val catalogueSources =
            MutableStateFlow(emptyList<eu.kanade.tachiyomi.novelsource.NovelCatalogueSource>())
        override fun get(sourceKey: Long): NovelSource? =
            if (sourceKey == sourceId) {
                FakeNovelSource(
                    id = sourceId,
                    chapterHtml = chapterHtml,
                    chapterHtmlByUrl = chapterHtmlByUrl,
                    requestedChapterUrls = requestedChapterUrls,
                    chapterWebUrlResolver = chapterWebUrlResolver,
                    onGetChapterText = onGetChapterText,
                    pluginId = pluginId,
                    siteUrl = siteUrl,
                )
            } else {
                null
            }
        override fun getOrStub(sourceKey: Long): NovelSource =
            get(sourceKey) ?: object : NovelSource {
                override val id: Long = sourceKey
                override val name: String = "Stub"
            }
        override fun getOnlineSources() = emptyList<eu.kanade.tachiyomi.novelsource.online.NovelHttpSource>()
        override fun getCatalogueSources() = emptyList<eu.kanade.tachiyomi.novelsource.NovelCatalogueSource>()
        override fun getStubSources() = emptyList<StubNovelSource>()
    }

    private class FakeNovelSource(
        override val id: Long,
        private val chapterHtml: String,
        private val chapterHtmlByUrl: Map<String, String> = emptyMap(),
        private val requestedChapterUrls: MutableList<String>? = null,
        private val chapterWebUrlResolver: ((String, String?) -> String?)? = null,
        private val onGetChapterText: (() -> Unit)? = null,
        override val pluginId: String = "",
        override val siteUrl: String? = null,
    ) : NovelSource,
        NovelWebUrlSource,
        NovelSiteSource,
        eu.kanade.tachiyomi.extension.novel.runtime.NovelPluginIdentitySource {
        override val name: String = "NovelSource"

        override suspend fun getChapterText(chapter: SNovelChapter): String {
            onGetChapterText?.invoke()
            requestedChapterUrls?.add(chapter.url)
            return chapterHtmlByUrl[chapter.url] ?: chapterHtml
        }

        override suspend fun getNovelWebUrl(novelPath: String): String? = null

        override suspend fun getChapterWebUrl(chapterPath: String, novelPath: String?): String? {
            return chapterWebUrlResolver?.invoke(chapterPath, novelPath)
        }
    }

    @Test
    fun `updateSelectedTextSelection triggers dictionary lookup`() {
        runBlocking {
            ensureReaderScreenModelDependencies()
            val novel = Novel.create().copy(id = 1L, source = 10L, title = "Novel")
            val chapter = NovelChapter.create().copy(
                id = 5L,
                novelId = 1L,
                name = "Chapter 1",
                url = "https://example.org/ch1",
            )
            val prefs = createNovelReaderPreferences(selectedTextTranslationEnabled = false).also {
                it.novelDictionaryEnabled().set(true)
            }

            val screenModel = trackedNovelReaderScreenModel(
                chapterId = chapter.id,
                novelChapterRepository = FakeNovelChapterRepository(chapter),
                getNovel = GetNovel(FakeNovelRepository(novel)),
                sourceManager = FakeNovelSourceManager(sourceId = novel.source, chapterHtml = "<p>Hello</p>"),
                pluginAssetBindings = emptyPluginAssetBindings(),
                novelReaderPreferences = prefs,
                isSystemDark = { false },
            )

            withTimeout(5_000) {
                while (screenModel.state.value is NovelReaderScreenModel.State.Loading) {
                    yield()
                }
            }

            val selection = NovelSelectedTextSelection(
                sessionId = 123L,
                renderer = NovelSelectedTextRenderer.PAGE_READER,
                text = "test_term",
                anchor = NovelSelectedTextAnchor(0, 0, 0, 0),
                triggerAction = SelectedTextAction.DICTIONARY,
            )

            screenModel.updateSelectedTextSelection(selection)

            val state = screenModel.state.value.shouldBeInstanceOf<NovelReaderScreenModel.State.Success>()
            state.selectedTextTranslationSelection shouldBe selection
            state.novelDictionaryUiState.shouldBeInstanceOf<NovelDictionaryUiState.Looking>()
        }
    }

    @Test
    fun `updateSelectedTextSelection triggers translation`() {
        runBlocking {
            ensureReaderScreenModelDependencies()
            val novel = Novel.create().copy(id = 1L, source = 10L, title = "Novel")
            val chapter = NovelChapter.create().copy(
                id = 5L,
                novelId = 1L,
                name = "Chapter 1",
                url = "https://example.org/ch1",
            )
            val prefs = createNovelReaderPreferences(selectedTextTranslationEnabled = true)

            val screenModel = trackedNovelReaderScreenModel(
                chapterId = chapter.id,
                novelChapterRepository = FakeNovelChapterRepository(chapter),
                getNovel = GetNovel(FakeNovelRepository(novel)),
                sourceManager = FakeNovelSourceManager(sourceId = novel.source, chapterHtml = "<p>Hello</p>"),
                pluginAssetBindings = emptyPluginAssetBindings(),
                novelReaderPreferences = prefs,
                isSystemDark = { false },
            )

            withTimeout(1_000) {
                while (screenModel.state.value is NovelReaderScreenModel.State.Loading) {
                    yield()
                }
            }

            val selection = NovelSelectedTextSelection(
                sessionId = 123L,
                renderer = NovelSelectedTextRenderer.PAGE_READER,
                text = "test_term",
                anchor = NovelSelectedTextAnchor(0, 0, 0, 0),
                triggerAction = SelectedTextAction.TRANSLATION,
            )

            screenModel.updateSelectedTextSelection(selection)

            val state = screenModel.state.value.shouldBeInstanceOf<NovelReaderScreenModel.State.Success>()
            state.selectedTextTranslationSelection shouldBe selection
            state.selectedTextTranslationUiState.shouldBeInstanceOf<NovelSelectedTextTranslationUiState.Translating>()
        }
    }

    @Test
    fun `saveHighlight persists anchor and default color`() {
        runBlocking {
            ensureReaderScreenModelDependencies()
            val novel = Novel.create().copy(id = 1L, source = 10L, title = "Novel")
            val chapter = NovelChapter.create().copy(
                id = 5L,
                novelId = 1L,
                name = "Chapter 1",
                url = "https://example.org/ch1",
                lastPageRead = encodePageReaderProgress(index = 7, totalItems = 10),
            )
            val prefs = createNovelReaderPreferences(selectedTextTranslationEnabled = false)
            val highlightRepository = FakeNovelHighlightRepository()

            val screenModel = trackedNovelReaderScreenModel(
                chapterId = chapter.id,
                novelChapterRepository = FakeNovelChapterRepository(chapter),
                getNovel = GetNovel(FakeNovelRepository(novel)),
                sourceManager = FakeNovelSourceManager(sourceId = novel.source, chapterHtml = "<p>Hello</p>"),
                pluginAssetBindings = emptyPluginAssetBindings(),
                novelReaderPreferences = prefs,
                isSystemDark = { false },
                addNovelHighlight = tachiyomi.domain.book.novel.interactor.AddNovelHighlight(highlightRepository),
            )

            withTimeout(1_000) {
                while (screenModel.state.value is NovelReaderScreenModel.State.Loading) {
                    yield()
                }
            }

            val selection = NovelSelectedTextSelection(
                sessionId = 123L,
                renderer = NovelSelectedTextRenderer.PAGE_READER,
                text = "  stored   snippet ",
                anchor = NovelSelectedTextAnchor(0, 0, 0, 0),
                triggerAction = SelectedTextAction.HIGHLIGHT,
                selectionAnchor = NovelSelectionAnchor(
                    chapterId = chapter.id,
                    blockIndex = 3,
                    charStart = 10,
                    charEndExclusive = 25,
                ),
            )

            screenModel.saveHighlight(selection)

            withTimeout(1_000) {
                while (highlightRepository.items.isEmpty()) {
                    yield()
                }
            }

            val stored = highlightRepository.items.single()
            stored.novelId shouldBe 1L
            stored.chapterId shouldBe 5L
            stored.blockIndex shouldBe 3
            stored.charStart shouldBe 10
            stored.charEndExclusive shouldBe 25
            stored.normalizedText shouldBe "stored snippet"
            stored.colorArgb shouldBe eu.kanade.tachiyomi.ui.reader.novel.setting.NovelReaderPreferences
                .Companion.DEFAULT_HIGHLIGHT_COLOR_ARGB
            stored.pageIndex shouldBe 8
            stored.pageCount shouldBe 10
        }
    }

    @Test
    fun `saveHighlight without page reader progress stores zeros`() {
        runBlocking {
            ensureReaderScreenModelDependencies()
            val novel = Novel.create().copy(id = 1L, source = 10L, title = "Novel")
            val chapter = NovelChapter.create().copy(
                id = 5L,
                novelId = 1L,
                name = "Chapter 1",
                url = "https://example.org/ch1",
            )
            val prefs = createNovelReaderPreferences()
            val highlightRepository = FakeNovelHighlightRepository()

            val screenModel = trackedNovelReaderScreenModel(
                chapterId = chapter.id,
                novelChapterRepository = FakeNovelChapterRepository(chapter),
                getNovel = GetNovel(FakeNovelRepository(novel)),
                sourceManager = FakeNovelSourceManager(sourceId = novel.source, chapterHtml = "<p>Hello</p>"),
                pluginAssetBindings = emptyPluginAssetBindings(),
                novelReaderPreferences = prefs,
                isSystemDark = { false },
                addNovelHighlight = tachiyomi.domain.book.novel.interactor.AddNovelHighlight(highlightRepository),
            )

            withTimeout(1_000) {
                while (screenModel.state.value is NovelReaderScreenModel.State.Loading) {
                    yield()
                }
            }

            screenModel.saveHighlight(
                NovelSelectedTextSelection(
                    sessionId = 1L,
                    renderer = NovelSelectedTextRenderer.NATIVE_SCROLL,
                    text = "hello",
                    anchor = NovelSelectedTextAnchor(0, 0, 0, 0),
                    triggerAction = SelectedTextAction.HIGHLIGHT,
                    selectionAnchor = NovelSelectionAnchor(
                        chapterId = 5L,
                        blockIndex = 0,
                        charStart = 0,
                        charEndExclusive = 5,
                    ),
                ),
            )

            withTimeout(1_000) {
                while (highlightRepository.items.isEmpty()) {
                    yield()
                }
            }

            val stored = highlightRepository.items.single()
            stored.pageIndex shouldBe 0
            stored.pageCount shouldBe 0
        }
    }

    @Test
    fun `setDefaultHighlightColor persists pref and subscribeNovelHighlightItems joins chapters`() {
        runBlocking {
            ensureReaderScreenModelDependencies()
            val novel = Novel.create().copy(id = 1L, source = 10L, title = "Novel")
            val first = NovelChapter.create().copy(
                id = 5L,
                novelId = 1L,
                name = "Chapter 1",
                url = "https://example.org/ch1",
                sourceOrder = 0,
            )
            val second = NovelChapter.create().copy(
                id = 6L,
                novelId = 1L,
                name = "Chapter 2",
                url = "https://example.org/ch2",
                sourceOrder = 1,
            )
            val prefs = createNovelReaderPreferences()
            val highlightRepository = FakeNovelHighlightRepository()

            val screenModel = trackedNovelReaderScreenModel(
                chapterId = first.id,
                novelChapterRepository = FakeNovelChapterRepository(
                    chapter = first,
                    chaptersByNovel = listOf(first, second),
                ),
                getNovel = GetNovel(FakeNovelRepository(novel)),
                sourceManager = FakeNovelSourceManager(sourceId = novel.source, chapterHtml = "<p>Hello</p>"),
                pluginAssetBindings = emptyPluginAssetBindings(),
                novelReaderPreferences = prefs,
                isSystemDark = { false },
                addNovelHighlight = tachiyomi.domain.book.novel.interactor.AddNovelHighlight(highlightRepository),
                novelHighlightRepository = highlightRepository,
            )

            withTimeout(1_000) {
                while (screenModel.state.value is NovelReaderScreenModel.State.Loading) {
                    yield()
                }
            }

            // Хайлайт главы 2 вставлен раньше, но порядок чтения должен поставить его после главы 1.
            highlightRepository.add(
                tachiyomi.domain.book.novel.model.NovelHighlight(
                    id = 0L, novelId = 1L, chapterId = 6L, blockIndex = 0, charStart = 0, charEndExclusive = 3,
                    normalizedText = "hel", colorArgb = 1L, note = "", createdAt = 0L, updatedAt = 0L,
                ),
            )
            highlightRepository.add(
                tachiyomi.domain.book.novel.model.NovelHighlight(
                    id = 0L, novelId = 1L, chapterId = 5L, blockIndex = 2, charStart = 0, charEndExclusive = 3,
                    normalizedText = "hel", colorArgb = 1L, note = "", createdAt = 0L, updatedAt = 0L,
                ),
            )

            screenModel.setDefaultHighlightColor(0xFF90CAF9)

            prefs.novelHighlightLastColor().get() shouldBe 0xFF90CAF9
            screenModel.getDefaultHighlightColor() shouldBe 0xFF90CAF9

            val items = screenModel.subscribeNovelHighlightItems().first()
            items.map { it.highlight.blockIndex } shouldBe listOf(2, 0)
            items.map { it.chapterName } shouldBe listOf("Chapter 1", "Chapter 2")

            // Осиротевший хайлайт (глава удалена) в общем списке не показывается.
            highlightRepository.add(
                tachiyomi.domain.book.novel.model.NovelHighlight(
                    id = 0L, novelId = 1L, chapterId = 99L, blockIndex = 0, charStart = 0, charEndExclusive = 3,
                    normalizedText = "orphan", colorArgb = 1L, note = "", createdAt = 0L, updatedAt = 0L,
                ),
            )
            screenModel.subscribeNovelHighlightItems().first().none { it.highlight.normalizedText == "orphan" } shouldBe
                true
        }
    }

    @Test
    fun `downloadChapter downloads chapter outside sliding window`() = runBlocking {
        val novel = Novel.create().copy(id = 1L, source = 10L, title = "Test Novel")
        val chapters = (1L..100L).map { id ->
            NovelChapter.create().copy(
                id = id,
                novelId = 1L,
                name = "Chapter $id",
                url = "https://example.org/ch$id",
                sourceOrder = (id - 1L),
            )
        }
        val first = chapters.first()
        val downloadManager = mockk<NovelDownloadManager>(relaxed = true)
        val chapterRepo = FakeNovelChapterRepository(
            chapter = first,
            chaptersByNovel = chapters,
        )
        val screenModel = trackedNovelReaderScreenModel(
            chapterId = first.id,
            novelChapterRepository = chapterRepo,
            getNovel = GetNovel(FakeNovelRepository(novel)),
            sourceManager = FakeNovelSourceManager(sourceId = novel.source, chapterHtml = "<p>Hello</p>"),
            pluginAssetBindings = emptyPluginAssetBindings(),
            novelReaderPreferences = createNovelReaderPreferences(),
            isSystemDark = { false },
            novelDownloadManager = downloadManager,
        )
        withTimeout(1_000) {
            while (screenModel.state.value is NovelReaderScreenModel.State.Loading) {
                yield()
            }
        }
        // Chapter 90 is outside the default window radius (50) from Chapter 1
        screenModel.downloadChapter(90L)
        coVerify { downloadManager.downloadChapter(match { it.id == novel.id }, match { it.id == 90L }) }
    }

    @Test
    fun `book adopt chapter updates published state and chapter lists without state desynchronization`() = runBlocking {
        val novel = Novel.create().copy(id = 1L, source = 10L, title = "Test Novel")
        val chapterA = NovelChapter.create().copy(
            id = 1L,
            novelId = 1L,
            name = "Chapter 1",
            url = "https://example.org/ch1",
            sourceOrder = 0L,
        )
        val chapterB = NovelChapter.create().copy(
            id = 2L,
            novelId = 1L,
            name = "Chapter 2",
            url = "https://example.org/ch2",
            sourceOrder = 1L,
        )
        val chapters = listOf(chapterA, chapterB)
        val chapterRepo = FakeNovelChapterRepository(
            chapter = chapterA,
            chaptersByNovel = chapters,
        )
        val screenModel = trackedNovelReaderScreenModel(
            chapterId = chapterA.id,
            novelChapterRepository = chapterRepo,
            getNovel = GetNovel(FakeNovelRepository(novel)),
            sourceManager = FakeNovelSourceManager(sourceId = novel.source, chapterHtml = "<p>Hello</p>"),
            pluginAssetBindings = emptyPluginAssetBindings(),
            novelReaderPreferences = createNovelReaderPreferences(),
            isSystemDark = { false },
        )
        withTimeout(1_000) {
            while (screenModel.state.value is NovelReaderScreenModel.State.Loading) {
                yield()
            }
        }
        val initialSuccess = screenModel.state.value.shouldBeInstanceOf<NovelReaderScreenModel.State.Success>()
        initialSuccess.chapter.id shouldBe chapterA.id
        screenModel.bookCurrentChapter()?.id shouldBe chapterA.id

        // Adopt Chapter B
        screenModel.bookAdoptBookModeChapter(chapterB.id)

        val successB = screenModel.state.value.shouldBeInstanceOf<NovelReaderScreenModel.State.Success>()
        successB.chapter.id shouldBe chapterB.id
        screenModel.bookCurrentChapter()?.id shouldBe chapterB.id
        successB.previousChapterId shouldBe chapterA.id
        successB.chapterOrderList.map { it.id }.contains(chapterB.id) shouldBe true
        screenModel.getChapterOrderList().map { it.id }.contains(chapterB.id) shouldBe true

        // Adopt Chapter A again
        screenModel.bookAdoptBookModeChapter(chapterA.id)

        val successA = screenModel.state.value.shouldBeInstanceOf<NovelReaderScreenModel.State.Success>()
        successA.chapter.id shouldBe chapterA.id
        screenModel.bookCurrentChapter()?.id shouldBe chapterA.id
        successA.nextChapterId shouldBe chapterB.id
        successA.chapterOrderList.map { it.id }.contains(chapterA.id) shouldBe true
        screenModel.getChapterOrderList().map { it.id }.contains(chapterA.id) shouldBe true
    }

    @Test
    fun `bookmark toggle round trip updates snapshots and writes false on second click`() =
        runBlocking {
            val novel = Novel.create().copy(id = 1L, source = 10L, title = "Test Novel")
            val chapterA = NovelChapter.create().copy(
                id = 1L,
                novelId = 1L,
                name = "Chapter 1",
                url = "https://example.org/ch1",
                sourceOrder = 0L,
                bookmark = false,
            )
            val chapterB = NovelChapter.create().copy(
                id = 2L,
                novelId = 1L,
                name = "Chapter 2",
                url = "https://example.org/ch2",
                sourceOrder = 1L,
                bookmark = false,
            )
            val chapters = listOf(chapterA, chapterB)
            val chapterRepo = FakeNovelChapterRepository(
                chapter = chapterA,
                chaptersByNovel = chapters,
            )
            val screenModel = trackedNovelReaderScreenModel(
                chapterId = chapterA.id,
                novelChapterRepository = chapterRepo,
                getNovel = GetNovel(FakeNovelRepository(novel)),
                sourceManager = FakeNovelSourceManager(sourceId = novel.source, chapterHtml = "<p>Hello</p>"),
                pluginAssetBindings = emptyPluginAssetBindings(),
                novelReaderPreferences = createNovelReaderPreferences(),
                isSystemDark = { false },
            )
            withTimeout(1_000) {
                while (screenModel.state.value is NovelReaderScreenModel.State.Loading) {
                    yield()
                }
            }
            val initialSuccess = screenModel.state.value.shouldBeInstanceOf<NovelReaderScreenModel.State.Success>()
            initialSuccess.chapter.id shouldBe chapterA.id
            screenModel.bookCurrentChapter()?.bookmark shouldBe false

            // First click: bookmark Chapter A (false -> true)
            screenModel.toggleChapterBookmark()
            yield()

            screenModel.bookCurrentChapter()?.bookmark shouldBe true
            chapterRepo.lastUpdate?.bookmark shouldBe true

            val successAfterFirst = screenModel.state.value.shouldBeInstanceOf<NovelReaderScreenModel.State.Success>()
            successAfterFirst.chapter.bookmark shouldBe true
            successAfterFirst.chapterOrderList.first { it.id == chapterA.id }.bookmark shouldBe true
            successAfterFirst.fullChapterOrderList.first { it.id == chapterA.id }.bookmark shouldBe true
            screenModel.getChapterOrderList().first { it.id == chapterA.id }.bookmark shouldBe true
            screenModel.bookFullChapterOrderList().first { it.id == chapterA.id }.bookmark shouldBe true

            // Adopt Chapter B
            screenModel.bookAdoptBookModeChapter(chapterB.id)
            val successB = screenModel.state.value.shouldBeInstanceOf<NovelReaderScreenModel.State.Success>()
            successB.chapter.id shouldBe chapterB.id
            screenModel.bookCurrentChapter()?.id shouldBe chapterB.id

            // Return to Chapter A (A -> B -> A)
            screenModel.bookAdoptBookModeChapter(chapterA.id)
            val successReturnedA = screenModel.state.value.shouldBeInstanceOf<NovelReaderScreenModel.State.Success>()
            successReturnedA.chapter.id shouldBe chapterA.id
            screenModel.bookCurrentChapter()?.id shouldBe chapterA.id
            screenModel.bookCurrentChapter()?.bookmark shouldBe true
            successReturnedA.chapter.bookmark shouldBe true
            successReturnedA.chapterOrderList.first { it.id == chapterA.id }.bookmark shouldBe true
            successReturnedA.fullChapterOrderList.first { it.id == chapterA.id }.bookmark shouldBe true

            // Second click: unbookmark Chapter A (true -> false)
            screenModel.toggleChapterBookmark()
            yield()

            screenModel.bookCurrentChapter()?.bookmark shouldBe false
            chapterRepo.lastUpdate?.bookmark shouldBe false

            val successAfterSecond = screenModel.state.value.shouldBeInstanceOf<NovelReaderScreenModel.State.Success>()
            successAfterSecond.chapter.bookmark shouldBe false
            successAfterSecond.chapterOrderList.first { it.id == chapterA.id }.bookmark shouldBe false
            successAfterSecond.fullChapterOrderList.first { it.id == chapterA.id }.bookmark shouldBe false
            screenModel.getChapterOrderList().first { it.id == chapterA.id }.bookmark shouldBe false
            screenModel.bookFullChapterOrderList().first { it.id == chapterA.id }.bookmark shouldBe false
        }

    @Test
    fun `tts settings enable webview javascript when follow along or highlight is active`() = runBlocking {
        val novel = Novel.create().copy(id = 1L, source = 10L, title = "Test Novel")
        val chapter = NovelChapter.create().copy(id = 1L, novelId = 1L, name = "Ch 1", url = "/c1")
        val chapterRepo = FakeNovelChapterRepository(chapter)

        suspend fun checkEnableJs(
            ttsEnabled: Boolean,
            followAlong: Boolean,
            highlightMode: NovelTtsHighlightMode,
        ): Boolean {
            val prefs = createNovelReaderPreferences(
                selectedTextTranslationEnabled = false,
                ttsEnabled = ttsEnabled,
            ).also {
                it.ttsFollowAlong().set(followAlong)
                it.ttsHighlightMode().set(highlightMode)
            }
            val screenModel = trackedNovelReaderScreenModel(
                chapterId = chapter.id,
                novelChapterRepository = chapterRepo,
                getNovel = GetNovel(FakeNovelRepository(novel)),
                sourceManager = FakeNovelSourceManager(sourceId = novel.source, chapterHtml = "<p>Hello</p>"),
                pluginAssetBindings = emptyPluginAssetBindings(),
                novelReaderPreferences = prefs,
                isSystemDark = { false },
            )
            withTimeout(1_000) {
                while (screenModel.state.value is NovelReaderScreenModel.State.Loading) {
                    yield()
                }
            }
            val state = screenModel.state.value.shouldBeInstanceOf<NovelReaderScreenModel.State.Success>()
            return state.enableJs
        }

        // Cases: off/off -> false; on/follow -> true; on/highlight -> true; on/noFollow/OFF -> false
        checkEnableJs(ttsEnabled = false, followAlong = false, highlightMode = NovelTtsHighlightMode.OFF) shouldBe false
        checkEnableJs(ttsEnabled = true, followAlong = true, highlightMode = NovelTtsHighlightMode.OFF) shouldBe true
        checkEnableJs(ttsEnabled = true, followAlong = false, highlightMode = NovelTtsHighlightMode.EXACT) shouldBe true
        checkEnableJs(ttsEnabled = true, followAlong = false, highlightMode = NovelTtsHighlightMode.OFF) shouldBe false
    }

    @Test
    fun `retryCurrentChapter recovers from initial load error`() = runBlocking {
        val novel = Novel.create().copy(id = 1L, source = 10L, title = "Retry Novel")
        val chapter = NovelChapter.create().copy(
            id = 5L,
            novelId = 1L,
            name = "Chapter 1",
            url = "https://example.org/ch1",
        )
        var attempts = 0
        val screenModel = trackedNovelReaderScreenModel(
            chapterId = chapter.id,
            novelChapterRepository = FakeNovelChapterRepository(chapter),
            getNovel = GetNovel(FakeNovelRepository(novel)),
            sourceManager = FakeNovelSourceManager(
                sourceId = novel.source,
                chapterHtml = "<p>Recovered body</p>",
                onGetChapterText = {
                    attempts += 1
                    if (attempts == 1) {
                        throw IllegalStateException("Transient network error")
                    }
                },
            ),
            pluginAssetBindings = emptyPluginAssetBindings(),
            novelReaderPreferences = createNovelReaderPreferences(),
            isSystemDark = { false },
        )

        withTimeout(5_000) {
            while (screenModel.state.value is NovelReaderScreenModel.State.Loading) {
                yield()
            }
        }
        screenModel.state.value.shouldBeInstanceOf<NovelReaderScreenModel.State.Error>()

        screenModel.retryCurrentChapter()
        withTimeout(5_000) {
            while (screenModel.state.value !is NovelReaderScreenModel.State.Success) {
                yield()
            }
        }
        val recovered = screenModel.state.value.shouldBeInstanceOf<NovelReaderScreenModel.State.Success>()
        recovered.html.contains("Recovered body") shouldBe true
    }

    @Test
    fun `seamless backtrack uses latest chapter progress instead of stale snapshot index`() = runBlocking {
        val novel = Novel.create().copy(id = 1L, source = 10L, title = "Seamless Novel")
        val chapter1 = NovelChapter.create().copy(
            id = 11L,
            novelId = 1L,
            name = "Chapter 1",
            url = "https://example.org/ch1",
            sourceOrder = 0L,
            lastPageRead = 0L,
        )
        val chapter2 = NovelChapter.create().copy(
            id = 12L,
            novelId = 1L,
            name = "Chapter 2",
            url = "https://example.org/ch2",
            sourceOrder = 1L,
            lastPageRead = 0L,
        )
        val prefs = createNovelReaderPreferences().also {
            it.seamlessChapterTransition().set(true)
        }
        val screenModel = trackedNovelReaderScreenModel(
            chapterId = chapter1.id,
            novelChapterRepository = FakeNovelChapterRepository(
                chapter = chapter1,
                chaptersByNovel = listOf(chapter1, chapter2),
            ),
            getNovel = GetNovel(FakeNovelRepository(novel)),
            sourceManager = FakeNovelSourceManager(
                sourceId = novel.source,
                chapterHtml = "<p>One</p><p>Two</p><p>Three</p><p>Four</p>",
                chapterHtmlByUrl = mapOf(
                    chapter1.url to "<p>Ch1 P0</p><p>Ch1 P1</p><p>Ch1 P2</p><p>Ch1 P3</p>",
                    chapter2.url to "<p>Ch2 P0</p><p>Ch2 P1</p>",
                ),
            ),
            pluginAssetBindings = emptyPluginAssetBindings(),
            novelReaderPreferences = prefs,
            isSystemDark = { false },
        )

        withTimeout(5_000) {
            while (screenModel.state.value is NovelReaderScreenModel.State.Loading) {
                yield()
            }
        }
        screenModel.updateReadingProgress(currentIndex = 2, totalItems = 4)
        screenModel.openChapterInPlace(chapter2.id) shouldBe true
        withTimeout(5_000) {
            while ((screenModel.state.value as? NovelReaderScreenModel.State.Success)?.chapter?.id != chapter2.id) {
                yield()
            }
        }

        screenModel.openChapterInPlace(chapter1.id) shouldBe true
        withTimeout(5_000) {
            while ((screenModel.state.value as? NovelReaderScreenModel.State.Success)?.chapter?.id != chapter1.id) {
                yield()
            }
        }
        val restored = screenModel.state.value.shouldBeInstanceOf<NovelReaderScreenModel.State.Success>()
        restored.lastSavedIndex shouldBe 2
    }
}
