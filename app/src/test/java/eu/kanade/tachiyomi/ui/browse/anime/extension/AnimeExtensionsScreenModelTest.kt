package eu.kanade.tachiyomi.ui.browse.anime.extension

import android.app.Application
import androidx.lifecycle.asFlow
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.workDataOf
import eu.kanade.domain.base.BasePreferences
import eu.kanade.domain.base.ExtensionInstallerPreference
import eu.kanade.domain.extension.anime.interactor.GetAnimeExtensionsByType
import eu.kanade.domain.extension.anime.model.AnimeExtensions
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.tachiyomi.animesource.AnimeSource
import eu.kanade.tachiyomi.data.updater.ExtensionUpdateJob
import eu.kanade.tachiyomi.extension.InstallStep
import eu.kanade.tachiyomi.extension.anime.AnimeExtensionManager
import eu.kanade.tachiyomi.extension.anime.model.AnimeExtension
import eu.kanade.tachiyomi.extension.installer.ApkExtensionKind
import eu.kanade.tachiyomi.util.system.workManager
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.mockkStatic
import io.mockk.unmockkObject
import io.mockk.unmockkStatic
import io.mockk.verify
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
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.fullType
import uy.kohesive.injekt.api.get
import java.util.Collections

class AnimeExtensionsScreenModelTest {

    private val sourcePreferences: SourcePreferences = mockk(relaxed = true)
    private val basePreferences: BasePreferences = mockk(relaxed = true)
    private val enabledLanguages = MutableStateFlow(setOf("en"))
    private val updatesCount = MutableStateFlow(0)
    private val installer = MutableStateFlow(BasePreferences.ExtensionInstaller.PACKAGEINSTALLER)
    private val activeScreenModels = mutableListOf<AnimeExtensionsScreenModel>()

    @BeforeEach
    fun setup() {
        Dispatchers.setMain(Dispatchers.Unconfined)
        runCatching { Injekt.get<Application>() }
            .getOrElse {
                Injekt.addSingleton(fullType<Application>(), mockk(relaxed = true))
            }
        val enabledLanguagesPreference = mockk<Preference<Set<String>>>()
        every { enabledLanguagesPreference.changes() } returns enabledLanguages
        every { sourcePreferences.enabledLanguages() } returns enabledLanguagesPreference

        val updatesPreference = mockk<Preference<Int>>()
        every { updatesPreference.changes() } returns updatesCount
        every { sourcePreferences.animeExtensionUpdatesCount() } returns updatesPreference

        val installerPreference = mockk<ExtensionInstallerPreference>()
        every { installerPreference.changes() } returns installer
        every { basePreferences.extensionInstaller() } returns installerPreference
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
    fun `deduplicates available variants by package name and keeps newest`() {
        runBlocking {
            val source = animeSource()
            val lowerVariant = animeAvailable(
                pkgName = "pkg.example-1",
                versionCode = 10,
                repoName = "Alpha Repo",
                repoUrl = "https://alpha.example",
                source = source,
            )
            val newestVariant = animeAvailable(
                pkgName = "pkg.example-1",
                versionCode = 11,
                repoName = "Beta Repo",
                repoUrl = "https://beta.example",
                source = source,
            )

            val screenModel = createScreenModel(
                installed = emptyList<AnimeExtension.Installed>(),
                available = listOf(lowerVariant, newestVariant),
                rawAvailable = emptyList<AnimeExtension.Available>(),
            )

            waitUntilLoaded(screenModel)

            val visibleItems = screenModel.state.value.items.values.flatten()
            visibleItems.size shouldBe 1
            val visibleExtension = visibleItems.single().extension as AnimeExtension.Available
            visibleExtension.versionCode shouldBe 11
            visibleExtension.repoName shouldBe "Beta Repo"
        }
    }

    @Test
    fun `installing duplicated package opens repo picker`() {
        runBlocking {
            val source = animeSource()
            val lowerVariant = animeAvailable(
                pkgName = "pkg.example-1",
                versionCode = 10,
                repoName = "Alpha Repo",
                repoUrl = "https://alpha.example",
                source = source,
            )
            val newestVariant = animeAvailable(
                pkgName = "pkg.example-1",
                versionCode = 11,
                repoName = "Beta Repo",
                repoUrl = "https://beta.example",
                source = source,
            )

            val screenModel = createScreenModel(
                installed = emptyList<AnimeExtension.Installed>(),
                available = listOf(lowerVariant, newestVariant),
                rawAvailable = emptyList<AnimeExtension.Available>(),
            )

            waitUntilLoaded(screenModel)

            screenModel.installExtension(newestVariant)
            waitUntilRepoPickerShown(screenModel)

            screenModel.state.value.repoPickerPluginId shouldBe "pkg.example-1"
            screenModel.state.value.repoPickerOptions.map { it.versionCode } shouldBe listOf(11L, 10L)
        }
    }

    @Test
    fun `update all skips reinstall required extensions`() {
        runBlocking {
            val normalUpdate = animeInstalled(
                pkgName = "pkg.normal",
                versionCode = 10,
            )
            val reinstallRequired = animeInstalled(
                pkgName = "pkg.reinstall",
                versionCode = 11,
                needsReinstall = true,
                repoUrl = "https://alpha.example",
            )
            val extensionManager = mockk<AnimeExtensionManager>(relaxed = true)
            val updateCalls = Collections.synchronizedList(mutableListOf<AnimeExtension.Installed>())
            val screenModel = createScreenModel(
                installed = listOf(normalUpdate, reinstallRequired),
                available = emptyList<AnimeExtension.Available>(),
                rawAvailable = emptyList<AnimeExtension.Available>(),
                extensionManager = extensionManager,
            )
            every { extensionManager.updateExtension(any()) } answers {
                updateCalls += args[0] as AnimeExtension.Installed
                flowOf(InstallStep.Installed)
            }

            waitUntilLoaded(screenModel)
            screenModel.updateAllExtensions()
            withTimeout(1_000) {
                while (updateCalls.isEmpty()) {
                    yield()
                }
            }

            updateCalls shouldBe listOf(normalUpdate)
        }
    }

    @Test
    fun `updateAllExtensions delegates to ExtensionUpdateJob start`() {
        runBlocking {
            mockkObject(ExtensionUpdateJob.Companion)
            every { ExtensionUpdateJob.start(any(), ApkExtensionKind.ANIME) } returns true

            val screenModel = createScreenModel(
                installed = emptyList<AnimeExtension.Installed>(),
                available = emptyList<AnimeExtension.Available>(),
                rawAvailable = emptyList<AnimeExtension.Available>(),
            )
            waitUntilLoaded(screenModel)

            screenModel.updateAllExtensions()

            verify(exactly = 1) {
                ExtensionUpdateJob.start(any(), ApkExtensionKind.ANIME)
            }
            unmockkObject(ExtensionUpdateJob.Companion)
        }
    }

    @Test
    fun `cancelUpdateAll delegates to ExtensionUpdateJob stop`() {
        runBlocking {
            mockkObject(ExtensionUpdateJob.Companion)
            every { ExtensionUpdateJob.stop(any(), ApkExtensionKind.ANIME) } returns Unit

            val screenModel = createScreenModel(
                installed = emptyList<AnimeExtension.Installed>(),
                available = emptyList<AnimeExtension.Available>(),
                rawAvailable = emptyList<AnimeExtension.Available>(),
            )
            waitUntilLoaded(screenModel)

            screenModel.cancelUpdateAll()

            verify(exactly = 1) {
                ExtensionUpdateJob.stop(any(), ApkExtensionKind.ANIME)
            }
            unmockkObject(ExtensionUpdateJob.Companion)
        }
    }

    @Test
    fun `isUpdatingAll and updatingAllProgress reflect WorkManager progress`() {
        runBlocking {
            mockkStatic("eu.kanade.tachiyomi.util.system.WorkManagerExtensionsKt")
            mockkStatic("androidx.lifecycle.FlowLiveDataConversions")
            val workManager = mockk<WorkManager>(relaxed = true)
            every { any<android.content.Context>().workManager } returns workManager

            val runningWorkInfo = mockk<WorkInfo> {
                every { state } returns WorkInfo.State.RUNNING
                every { progress } returns workDataOf(
                    ExtensionUpdateJob.KEY_CURRENT to 2,
                    ExtensionUpdateJob.KEY_TOTAL to 5,
                )
            }
            val liveData = mockk<androidx.lifecycle.LiveData<List<WorkInfo>>>(relaxed = true)
            every { workManager.getWorkInfosForUniqueWorkLiveData(ExtensionUpdateJob.WORK_NAME_ANIME) } returns liveData
            every { liveData.asFlow() } returns flowOf(listOf(runningWorkInfo))

            val screenModel = createScreenModel(
                installed = emptyList<AnimeExtension.Installed>(),
                available = emptyList<AnimeExtension.Available>(),
                rawAvailable = emptyList<AnimeExtension.Available>(),
            )
            waitUntilLoaded(screenModel)

            withTimeout(1_000) {
                while (!screenModel.state.value.isUpdatingAll) {
                    yield()
                }
            }

            screenModel.state.value.isUpdatingAll shouldBe true
            screenModel.state.value.updatingAllProgress shouldBe Pair(2, 5)

            unmockkStatic("androidx.lifecycle.FlowLiveDataConversions")
            unmockkStatic("eu.kanade.tachiyomi.util.system.WorkManagerExtensionsKt")
        }
    }

    @Test
    fun `updateAllExtensions pauses on signature mismatch until dismissed`() {
        runBlocking {
            val first = animeInstalled(pkgName = "pkg.first", versionCode = 1)
            val second = animeInstalled(pkgName = "pkg.second", versionCode = 1)
            val candidate = animeAvailable(
                pkgName = "pkg.first",
                versionCode = 2,
                repoName = "Main",
                repoUrl = "https://example.org/repo",
                source = animeSource(),
            )
            val mismatchEvents = kotlinx.coroutines.flow
                .MutableSharedFlow<AnimeExtensionManager.SignatureMismatchEvent>(
                    extraBufferCapacity = 4,
                )
            val started = mutableListOf<String>()
            val manager = mockk<AnimeExtensionManager>(relaxed = true)
            every { manager.signatureMismatchEvents } returns mismatchEvents

            val screenModel = createScreenModel(
                installed = listOf(first, second),
                available = listOf(candidate),
                rawAvailable = listOf(candidate),
                extensionManager = manager,
            )
            every { manager.updateExtension(first) } answers {
                started += first.pkgName
                mismatchEvents.tryEmit(
                    AnimeExtensionManager.SignatureMismatchEvent(
                        packageName = first.pkgName,
                        displayName = first.name,
                        candidate = candidate,
                    ),
                )
                flowOf(InstallStep.Error)
            }
            every { manager.updateExtension(second) } answers {
                started += second.pkgName
                flowOf(InstallStep.Installed)
            }
            waitUntilLoaded(screenModel)

            screenModel.updateAllExtensions()

            withTimeout(1_000) {
                while (screenModel.state.value.signatureMismatchEvent == null) {
                    yield()
                }
            }
            // Queue must remain paused on the first extension while the dialog is open.
            kotlinx.coroutines.delay(50)
            started shouldBe listOf("pkg.first")
            screenModel.state.value.isUpdatingAll shouldBe true

            screenModel.dismissSignatureMismatch()

            withTimeout(1_000) {
                while (screenModel.state.value.isUpdatingAll) {
                    yield()
                }
            }
            started shouldBe listOf("pkg.first", "pkg.second")
        }
    }

    @Test
    fun `reinstallAfterSignatureMismatch waits for replacement before advancing updateAll queue`() {
        runBlocking {
            val first = animeInstalled(pkgName = "pkg.first", versionCode = 1)
            val second = animeInstalled(pkgName = "pkg.second", versionCode = 1)
            val candidate = animeAvailable(
                pkgName = "pkg.first",
                versionCode = 2,
                repoName = "Main",
                repoUrl = "https://example.org/repo",
                source = animeSource(),
            )
            val mismatchEvents = kotlinx.coroutines.flow
                .MutableSharedFlow<AnimeExtensionManager.SignatureMismatchEvent>(
                    extraBufferCapacity = 4,
                )
            val replaceGate = kotlinx.coroutines.CompletableDeferred<Unit>()
            val started = mutableListOf<String>()
            val manager = mockk<AnimeExtensionManager>(relaxed = true)
            every { manager.signatureMismatchEvents } returns mismatchEvents

            val screenModel = createScreenModel(
                installed = listOf(first, second),
                available = listOf(candidate),
                rawAvailable = listOf(candidate),
                extensionManager = manager,
            )
            every { manager.updateExtension(first) } answers {
                started += first.pkgName
                mismatchEvents.tryEmit(
                    AnimeExtensionManager.SignatureMismatchEvent(
                        packageName = first.pkgName,
                        displayName = first.name,
                        candidate = candidate,
                    ),
                )
                flowOf(InstallStep.Error)
            }
            every { manager.replaceExtensionFromRepo(first, candidate) } returns kotlinx.coroutines.flow.flow {
                emit(InstallStep.Installing)
                replaceGate.await()
                emit(InstallStep.Installed)
            }
            every { manager.updateExtension(second) } answers {
                started += second.pkgName
                flowOf(InstallStep.Installed)
            }
            waitUntilLoaded(screenModel)

            screenModel.updateAllExtensions()

            withTimeout(1_000) {
                while (screenModel.state.value.signatureMismatchEvent == null) {
                    yield()
                }
            }

            screenModel.reinstallAfterSignatureMismatch()
            kotlinx.coroutines.delay(50)
            // Dialog closed, replacement in progress — second extension must NOT start yet.
            screenModel.state.value.signatureMismatchEvent shouldBe null
            started shouldBe listOf("pkg.first")

            replaceGate.complete(Unit)

            withTimeout(1_000) {
                while (screenModel.state.value.isUpdatingAll) {
                    yield()
                }
            }
            started shouldBe listOf("pkg.first", "pkg.second")
        }
    }

    private fun createScreenModel(
        installed: List<AnimeExtension.Installed>,
        available: List<AnimeExtension.Available>,
        rawAvailable: List<AnimeExtension.Available>,
        extensionManager: AnimeExtensionManager = mockk(relaxed = true),
    ): AnimeExtensionsScreenModel {
        val getExtensions = mockk<GetAnimeExtensionsByType>()
        every { getExtensions.subscribe() } returns MutableStateFlow(
            AnimeExtensions(
                updates = installed.filter { it.hasUpdate },
                installed = installed,
                available = available,
                untrusted = emptyList(),
            ),
        )
        every { extensionManager.availableExtensionsFlow } returns MutableStateFlow(rawAvailable)
        every { extensionManager.installedExtensionsFlow } returns MutableStateFlow(installed)
        every { extensionManager.untrustedExtensionsFlow } returns MutableStateFlow(emptyList())
        every { extensionManager.installExtension(any()) } returns flowOf(InstallStep.Installed)
        every { extensionManager.updateExtension(any()) } returns flowOf(InstallStep.Installed)
        coEvery { extensionManager.findAvailableExtensions() } returns Unit

        return AnimeExtensionsScreenModel(
            preferences = sourcePreferences,
            basePreferences = basePreferences,
            extensionManager = extensionManager,
            getExtensions = getExtensions,
        ).also(activeScreenModels::add)
    }

    private suspend fun waitUntilLoaded(screenModel: AnimeExtensionsScreenModel) {
        withTimeout(1_000) {
            while (screenModel.state.value.isLoading) {
                yield()
            }
        }
    }

    private suspend fun waitUntilRepoPickerShown(screenModel: AnimeExtensionsScreenModel) {
        withTimeout(1_000) {
            while (screenModel.state.value.repoPickerPluginId == null) {
                yield()
            }
        }
    }

    private fun animeSource() = AnimeExtension.Available.AnimeSource(
        id = 1,
        lang = "en",
        name = "Source",
        baseUrl = "https://example.org/source",
    )

    private fun animeAvailable(
        pkgName: String,
        versionCode: Long,
        repoName: String,
        repoUrl: String,
        source: AnimeExtension.Available.AnimeSource,
    ) = AnimeExtension.Available(
        name = "Source",
        pkgName = pkgName,
        versionName = versionCode.toString(),
        versionCode = versionCode,
        libVersion = 1.0,
        lang = "en",
        isNsfw = false,
        sources = listOf(source),
        apkName = "pkg.example.apk",
        iconUrl = "https://example.org/icon.png",
        repoUrl = repoUrl,
        repoName = repoName,
    )

    private fun animeInstalled(
        pkgName: String,
        versionCode: Long,
        needsReinstall: Boolean = false,
        repoUrl: String = "https://example.org/repo",
    ) = AnimeExtension.Installed(
        name = "Source",
        pkgName = pkgName,
        versionName = versionCode.toString(),
        versionCode = versionCode,
        libVersion = 1.0,
        lang = "en",
        isNsfw = false,
        pkgFactory = null,
        sources = listOf(mockk<AnimeSource>(relaxed = true)),
        icon = null,
        hasUpdate = true,
        needsReinstall = needsReinstall,
        isObsolete = false,
        isShared = false,
        repoUrl = repoUrl,
    )
}
