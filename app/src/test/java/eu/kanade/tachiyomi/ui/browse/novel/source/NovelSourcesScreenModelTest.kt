package eu.kanade.tachiyomi.ui.browse.novel.source

import eu.kanade.domain.source.novel.interactor.GetEnabledNovelSources
import eu.kanade.domain.source.novel.interactor.ToggleNovelSource
import eu.kanade.domain.source.novel.interactor.ToggleNovelSourcePin
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.tachiyomi.extension.novel.NovelExtensionManager
import eu.kanade.tachiyomi.novelsource.NovelSource
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.yield
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.domain.extension.novel.model.NovelPlugin
import tachiyomi.domain.source.novel.model.Source
import tachiyomi.domain.source.novel.repository.NovelSourceRepository

class NovelSourcesScreenModelTest {
    private val activeScreenModels = mutableListOf<NovelSourcesScreenModel>()

    @BeforeEach
    fun setup() {
        Dispatchers.setMain(Dispatchers.Unconfined)
    }

    @AfterEach
    fun tearDown() {
        activeScreenModels.forEach { it.onDispose() }
        activeScreenModels.clear()
        runBlocking {
            repeat(5) { yield() }
        }
        Dispatchers.resetMain()
    }

    @Test
    fun `updates state and filters pinned based on search`() {
        runBlocking {
            val enabledLanguages = FakePreference(setOf("en"))
            val disabledSources = FakePreference<Set<String>>(emptySet())
            val pinnedSources = FakePreference(setOf("1"))
            val lastUsedSource = FakePreference(2L)
            val verticalPinnedLayout = FakePreference(false)
            val preferenceStore = mockk<PreferenceStore>().also {
                every { it.getBoolean("vertical_pinned_layout", false) } returns verticalPinnedLayout
            }
            val sourcePreferences = SourcePreferences(preferenceStore)

            val sourcesFlow = MutableStateFlow(
                listOf(
                    source(id = 1, name = "Alpha"),
                    source(id = 2, name = "Beta"),
                ),
            )
            val repository = FakeNovelSourceRepository(sourcesFlow)

            val getEnabledSources = GetEnabledNovelSources(
                repository = repository,
                enabledLanguages = enabledLanguages,
                disabledSources = disabledSources,
                pinnedSources = pinnedSources,
                lastUsedSource = lastUsedSource,
            )
            val toggleSource = ToggleNovelSource(disabledSources)
            val togglePin = ToggleNovelSourcePin(pinnedSources)

            val screenModel = NovelSourcesScreenModel(
                sourcePreferences = sourcePreferences,
                getEnabledSources = getEnabledSources,
                toggleSource = toggleSource,
                togglePin = togglePin,
                // A relaxed NovelSourceManager left in global Injekt by another suite would make
                // isInitialized.first { it } hang; the DI-less contract skips the gate entirely.
                sourceManager = null,
            ).also(activeScreenModels::add)

            withTimeout(1_000) {
                while (screenModel.state.value.pinnedItems.size != 1) {
                    yield()
                }
            }

            val initial = screenModel.state.value
            initial.pinnedItems.size shouldBe 1

            screenModel.search("Beta")

            val searched = screenModel.state.value
            searched.pinnedItems.size shouldBe 0
            searched.items.size shouldBe 4
        }
    }

    @Test
    fun `source options dialog exposes uninstall and confirms plugin removal`() {
        runBlocking {
            val enabledLanguages = FakePreference(setOf("en"))
            val disabledSources = FakePreference<Set<String>>(emptySet())
            val pinnedSources = FakePreference<Set<String>>(emptySet())
            val lastUsedSource = FakePreference(-1L)
            val verticalPinnedLayout = FakePreference(false)
            val preferenceStore = mockk<PreferenceStore>().also {
                every { it.getBoolean("vertical_pinned_layout", false) } returns verticalPinnedLayout
            }
            val sourcePreferences = SourcePreferences(preferenceStore)

            val alpha = source(id = 10L, name = "Alpha")
            val builtin = source(id = 20L, name = "Local")
            val repository = FakeNovelSourceRepository(MutableStateFlow(listOf(alpha, builtin)))
            val installedPlugin = NovelPlugin.Installed(
                id = "alpha-plugin",
                name = "Alpha Extension",
                site = "https://alpha.example",
                lang = "en",
                versionCode = 1,
                versionName = "1.0",
                url = "https://alpha.example/plugin.js",
                iconUrl = null,
                customJs = null,
                customCss = null,
                hasSettings = false,
                sha256 = "abc",
                repoUrl = "https://repo.example",
            )
            val novelSource1 = mockk<NovelSource> { every { id } returns 10L }
            val novelSource2 = mockk<NovelSource> { every { id } returns 11L }
            val extensionManager = mockk<NovelExtensionManager>().also {
                every { it.getPluginId(10L) } returns "alpha-plugin"
                every { it.getPluginId(11L) } returns "alpha-plugin"
                every { it.getPluginId(20L) } returns null
                every { it.installedPluginsFlow } returns flowOf(listOf(installedPlugin))
                every { it.installedSourcesFlow } returns flowOf(listOf(novelSource1, novelSource2))
                coEvery { it.uninstallPlugin(installedPlugin) } returns Unit
            }

            val screenModel = NovelSourcesScreenModel(
                sourcePreferences = sourcePreferences,
                getEnabledSources = GetEnabledNovelSources(
                    repository = repository,
                    enabledLanguages = enabledLanguages,
                    disabledSources = disabledSources,
                    pinnedSources = pinnedSources,
                    lastUsedSource = lastUsedSource,
                ),
                toggleSource = ToggleNovelSource(disabledSources),
                togglePin = ToggleNovelSourcePin(pinnedSources),
                sourceManager = null,
                extensionManager = extensionManager,
            ).also(activeScreenModels::add)

            // Non-installed/local source hides uninstall
            screenModel.showSourceDialog(builtin)
            screenModel.state.value.dialog shouldBe NovelSourcesScreenModel.Dialog.Options(
                source = builtin,
                canUninstall = false,
            )

            // Installed source enables uninstall and transitions to multi-source confirm
            screenModel.showSourceDialog(alpha)
            screenModel.state.value.dialog shouldBe NovelSourcesScreenModel.Dialog.Options(
                source = alpha,
                canUninstall = true,
            )

            screenModel.requestUninstall(alpha)
            withTimeout(1_000) {
                while (screenModel.state.value.dialog !is NovelSourcesScreenModel.Dialog.UninstallConfirm) {
                    yield()
                }
            }
            screenModel.state.value.dialog shouldBe NovelSourcesScreenModel.Dialog.UninstallConfirm(
                source = alpha,
                extensionName = "Alpha Extension",
                sourceCount = 2,
            )

            screenModel.confirmUninstall(alpha)
            screenModel.state.value.dialog shouldBe null
            withTimeout(1_000) {
                var called = false
                while (!called) {
                    called = runCatching {
                        coVerify(exactly = 1) { extensionManager.uninstallPlugin(installedPlugin) }
                        true
                    }.getOrDefault(false)
                    if (!called) yield()
                }
            }
        }
    }

    private fun source(id: Long, name: String) = Source(
        id = id,
        lang = "en",
        name = name,
        supportsLatest = false,
        isStub = false,
    )

    private class FakeNovelSourceRepository(
        private val sources: MutableStateFlow<List<Source>>,
    ) : NovelSourceRepository {
        override fun getNovelSources() = sources
        override fun getOnlineNovelSources() = sources
        override fun getNovelSourcesWithFavoriteCount() = TODO()
        override fun getNovelSourcesWithNonLibraryNovels() = TODO()
        override fun searchNovels(
            sourceId: Long,
            query: String,
            filterList: eu.kanade.tachiyomi.novelsource.model.NovelFilterList,
        ) = TODO()
        override fun getPopularNovels(
            sourceId: Long,
            filterList: eu.kanade.tachiyomi.novelsource.model.NovelFilterList,
        ) = TODO()
        override fun getLatestNovels(
            sourceId: Long,
            filterList: eu.kanade.tachiyomi.novelsource.model.NovelFilterList,
        ) = TODO()
    }

    private class FakePreference<T>(
        initial: T,
    ) : Preference<T> {
        private val state = MutableStateFlow(initial)

        override fun key(): String = "fake"
        override fun get(): T = state.value
        override fun set(value: T) {
            state.value = value
        }
        override fun isSet(): Boolean = true
        override fun delete() = Unit
        override fun defaultValue(): T = state.value
        override fun changes() = state
        override fun stateIn(scope: kotlinx.coroutines.CoroutineScope) = state
    }
}
