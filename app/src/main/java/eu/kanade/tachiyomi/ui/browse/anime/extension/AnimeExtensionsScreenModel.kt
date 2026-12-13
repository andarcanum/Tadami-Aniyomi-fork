package eu.kanade.tachiyomi.ui.browse.anime.extension

import android.app.Application
import androidx.compose.runtime.Immutable
import androidx.lifecycle.asFlow
import androidx.work.WorkInfo
import cafe.adriel.voyager.core.model.StateScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import dev.icerock.moko.resources.StringResource
import eu.kanade.domain.base.BasePreferences
import eu.kanade.domain.extension.anime.interactor.GetAnimeExtensionsByType
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.presentation.components.SEARCH_DEBOUNCE_MILLIS
import eu.kanade.tachiyomi.animesource.online.AnimeHttpSource
import eu.kanade.tachiyomi.data.updater.ExtensionUpdateJob
import eu.kanade.tachiyomi.extension.InstallStep
import eu.kanade.tachiyomi.extension.anime.AnimeExtensionManager
import eu.kanade.tachiyomi.extension.anime.model.AnimeExtension
import eu.kanade.tachiyomi.extension.anime.model.newestByVersion
import eu.kanade.tachiyomi.extension.anime.model.selectAnimeInstalledRepoDisplayName
import eu.kanade.tachiyomi.extension.anime.model.selectAnimeReinstallCandidates
import eu.kanade.tachiyomi.extension.anime.toInstalledAnimeExtensionPkgName
import eu.kanade.tachiyomi.extension.installer.ApkExtensionKind
import eu.kanade.tachiyomi.ui.browse.ExtensionSearchFilter
import eu.kanade.tachiyomi.util.system.LocaleHelper
import eu.kanade.tachiyomi.util.system.workManager
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.i18n.MR
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import kotlin.time.Duration.Companion.seconds

class AnimeExtensionsScreenModel(
    preferences: SourcePreferences = Injekt.get(),
    basePreferences: BasePreferences = Injekt.get(),
    private val extensionManager: AnimeExtensionManager = Injekt.get(),
    private val getExtensions: GetAnimeExtensionsByType = Injekt.get(),
    private val context: Application = Injekt.get(),
) : StateScreenModel<AnimeExtensionsScreenModel.State>(State()) {

    private val currentDownloads = MutableStateFlow<Map<String, InstallStep>>(hashMapOf())
    private val collapsedLanguages = MutableStateFlow<Set<String>>(emptySet())
    private val availableExtensionVariants = MutableStateFlow<Map<String, List<AnimeExtension.Available>>>(emptyMap())
    private val updateExtensionVariants = MutableStateFlow<Map<String, List<AnimeExtension.Available>>>(emptyMap())

    init {
        val extensionMapper: (
            Map<String, InstallStep>,
            Map<String, Int>,
            Map<String, List<AnimeExtension.Available>>,
        ) -> ((AnimeExtension) -> AnimeExtensionUiModel.Item) = { map, repoCounts, variantsByPkgName ->
            { extension ->
                AnimeExtensionUiModel.Item(
                    extension = extension,
                    installStep = map[extension.pkgName] ?: InstallStep.Idle,
                    repoSourceCount = repoCounts[extension.pkgName] ?: 1,
                    repoDisplayName = (extension as? AnimeExtension.Installed)
                        ?.fallbackRepoDisplayName(variantsByPkgName[extension.pkgName].orEmpty()),
                )
            }
        }
        val queryFilter: (String) -> ((AnimeExtension) -> Boolean) = { query ->
            if (query.isEmpty()) {
                { true }
            } else {
                val terms = ExtensionSearchFilter.parseTerms(query)
                if (terms.isEmpty()) {
                    { false }
                } else {
                    { extension ->
                        terms.any { (input, sourceId) ->
                            when (extension) {
                                is AnimeExtension.Available -> {
                                    extension.name.contains(input, ignoreCase = true) ||
                                        extension.sources.any {
                                            it.name.contains(input, ignoreCase = true) ||
                                                it.baseUrl.contains(input, ignoreCase = true) ||
                                                (sourceId != null && it.id == sourceId)
                                        }
                                }
                                is AnimeExtension.Installed -> {
                                    extension.name.contains(input, ignoreCase = true) ||
                                        extension.sources.any {
                                            it.name.contains(input, ignoreCase = true) ||
                                                (sourceId != null && it.id == sourceId) ||
                                                if (it is AnimeHttpSource) {
                                                    it.baseUrl.contains(
                                                        input,
                                                        ignoreCase = true,
                                                    )
                                                } else {
                                                    false
                                                }
                                        }
                                }
                                is AnimeExtension.Untrusted -> extension.name.contains(
                                    input,
                                    ignoreCase = true,
                                )
                            }
                        }
                    }
                }
            }
        }

        screenModelScope.launchIO {
            combine(
                state.map { it.searchQuery }.distinctUntilChanged().debounce(SEARCH_DEBOUNCE_MILLIS),
                currentDownloads,
                getExtensions.subscribe(),
                extensionManager.availableExtensionsFlow,
                collapsedLanguages,
            ) { query, downloads, (_updates, _installed, _available, _untrusted), rawAvailable, _collapsedLanguages ->
                val searchQuery = query ?: ""
                val filterPredicate = queryFilter(searchQuery)

                val itemsGroups: ItemGroups = mutableMapOf()
                val availableByPkg = _available.groupBy { it.pkgName }
                availableExtensionVariants.value = availableByPkg
                // Installed names are normalized (suffix stripped at install time): the update
                // variants map must use the same key or lookups by extension.pkgName miss.
                val updateVariantsByPkg = rawAvailable.groupBy {
                    it.pkgName.toInstalledAnimeExtensionPkgName()
                }
                updateExtensionVariants.value = updateVariantsByPkg
                val availableRepoCounts = availableByPkg.mapValues { (_, variants) ->
                    ExtensionSearchFilter.distinctRepoCount(variants) { it.repoUrl }
                }
                val updateRepoCounts = rawAvailable
                    .groupBy { it.pkgName }
                    .mapValues { (_, variants) ->
                        ExtensionSearchFilter.distinctRepoCount(variants) { it.repoUrl }
                    }
                val repoCounts = availableRepoCounts + updateRepoCounts
                val displayAvailable = if (searchQuery.isEmpty()) {
                    availableByPkg.values
                        .mapNotNull { variants -> variants.newestByVersion() }
                        .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
                } else {
                    _available
                        .filter(filterPredicate)
                        .groupBy { it.pkgName }
                        .mapNotNull { (_, variants) -> variants.newestByVersion() }
                        .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
                }

                val updateMapper = extensionMapper(downloads, repoCounts, updateVariantsByPkg)
                val updates = (if (searchQuery.isEmpty()) _updates else _updates.filter(filterPredicate))
                    .map(updateMapper)
                if (updates.isNotEmpty()) {
                    itemsGroups[AnimeExtensionUiModel.Header.Resource(MR.strings.ext_updates_pending)] = updates
                }

                val installed = (if (searchQuery.isEmpty()) _installed else _installed.filter(filterPredicate))
                    .map(updateMapper)
                val untrusted = (if (searchQuery.isEmpty()) _untrusted else _untrusted.filter(filterPredicate))
                    .map(extensionMapper(downloads, repoCounts, emptyMap()))
                if (installed.isNotEmpty() || untrusted.isNotEmpty()) {
                    itemsGroups[AnimeExtensionUiModel.Header.Resource(MR.strings.ext_installed)] = installed + untrusted
                }

                val languagesWithExtensions = displayAvailable
                    .filter { it.lang.isNotBlank() }
                    .groupBy { it.lang }
                    .toSortedMap(LocaleHelper.comparator)
                    .map { (lang, exts) ->
                        val header = AnimeExtensionUiModel.Header.Text(
                            LocaleHelper.getSourceDisplayName(lang, context),
                        )
                        // If key is in collapsedLanguages, return empty list for items
                        // We use the header text as the key for simplicity here, assuming headers are unique enough or mapped 1:1 with lang
                        val items = if (header.text in _collapsedLanguages && searchQuery.isEmpty()) {
                            emptyList()
                        } else {
                            exts.map(extensionMapper(downloads, repoCounts, availableExtensionVariants.value))
                        }
                        header to items
                    }

                if (languagesWithExtensions.isNotEmpty()) {
                    itemsGroups.putAll(languagesWithExtensions)
                }

                itemsGroups
            }
                .conflate()
                .collectLatest {
                    mutableState.update { state ->
                        state.copy(
                            isLoading = false,
                            items = it,
                            collapsedLanguages = collapsedLanguages.value,
                        )
                    }
                }
        }
        screenModelScope.launchIO { findAvailableExtensions() }

        preferences.animeExtensionUpdatesCount().changes()
            .onEach { mutableState.update { state -> state.copy(updates = it) } }
            .launchIn(screenModelScope)

        basePreferences.extensionInstaller().changes()
            .onEach { mutableState.update { state -> state.copy(installer = it) } }
            .launchIn(screenModelScope)

        extensionManager.signatureMismatchEvents
            .onEach { event ->
                signatureResolutionSignal.complete(Unit)
                signatureResolutionSignal = CompletableDeferred()
                mutableState.update { state ->
                    state.copy(signatureMismatchEvent = event)
                }
            }
            .launchIn(screenModelScope)

        runCatching {
            context.workManager.getWorkInfosForUniqueWorkLiveData(
                ExtensionUpdateJob.getWorkName(ApkExtensionKind.ANIME),
            ).asFlow()
        }.getOrNull()
            ?.onEach { list ->
                val workInfo = list.firstOrNull()
                if (workInfo?.state == WorkInfo.State.CANCELLED && updateAllJob?.isActive == true) {
                    cancelUpdateAll()
                    return@onEach
                }
                if (updateAllJob?.isActive == true) {
                    return@onEach
                }
                val isRunning = workInfo != null && (
                    workInfo.state == WorkInfo.State.RUNNING ||
                        workInfo.state == WorkInfo.State.ENQUEUED
                    )
                val current = workInfo?.progress?.getInt(ExtensionUpdateJob.KEY_CURRENT, 0) ?: 0
                val total = workInfo?.progress?.getInt(ExtensionUpdateJob.KEY_TOTAL, 0) ?: 0
                mutableState.update { state ->
                    state.copy(
                        isUpdatingAll = isRunning,
                        updatingAllProgress = if (isRunning && total > 0) current to total else null,
                    )
                }
            }
            ?.launchIn(screenModelScope)
    }

    fun reinstallAfterSignatureMismatch() {
        val event = state.value.signatureMismatchEvent ?: return
        val candidate = event.candidate
        val installed = extensionManager.installedExtensionsFlow.value
            .firstOrNull { it.pkgName == event.packageName }
        val signal = signatureResolutionSignal
        mutableState.update { state -> state.copy(signatureMismatchEvent = null) }
        if (installed == null || candidate == null) {
            signal.complete(Unit)
            return
        }
        dismissRepoPicker()
        screenModelScope.launchIO {
            try {
                extensionManager
                    .replaceExtensionFromRepo(installed, candidate)
                    .collectToInstallUpdate(installed)
            } finally {
                signal.complete(Unit)
            }
        }
    }

    fun dismissSignatureMismatch() {
        mutableState.update { state -> state.copy(signatureMismatchEvent = null) }
        signatureResolutionSignal.complete(Unit)
    }

    fun toggleSection(header: AnimeExtensionUiModel.Header.Text) {
        collapsedLanguages.update {
            if (it.contains(header.text)) {
                it - header.text
            } else {
                it + header.text
            }
        }
    }

    fun search(query: String?) {
        mutableState.update {
            it.copy(searchQuery = query)
        }
    }

    private var updateAllJob: Job? = null

    @Volatile
    private var currentUpdatingExtension: AnimeExtension.Installed? = null

    fun updateAllExtensions() {
        if (updateAllJob?.isActive == true) return
        val extensionsToUpdate = extensionManager.installedExtensionsFlow.value
            .filter { it.hasUpdate }
        val total = extensionsToUpdate.size
        mutableState.update {
            it.copy(
                isUpdatingAll = true,
                updatingAllProgress = if (total > 0) 0 to total else null,
            )
        }
        ExtensionUpdateJob.onBatchStarted(ApkExtensionKind.ANIME, total) {
            cancelUpdateAll()
        }
        ExtensionUpdateJob.start(context, ApkExtensionKind.ANIME)
        updateAllJob = screenModelScope.launchIO {
            try {
                // Source candidates from the manager flow, not the rendered list: search filters
                // and collapsed language sections hide items whose updates still must be applied.
                for ((index, extension) in extensionsToUpdate.withIndex()) {
                    mutableState.update {
                        it.copy(
                            isUpdatingAll = true,
                            updatingAllProgress = index to total,
                        )
                    }
                    ExtensionUpdateJob.onBatchProgress(ApkExtensionKind.ANIME, index, total)
                    currentUpdatingExtension = extension
                    try {
                        if (extension.needsReinstall) {
                            // Never skip silently (B5): pause the queue until the user resolves
                            // the reinstall dialog for this extension; null = dismissed → skip.
                            resolveQueuedReinstall(extension)
                        } else {
                            updateExtensionNow(extension)
                            kotlinx.coroutines.yield()
                            awaitSignatureResolution()
                        }
                    } finally {
                        currentUpdatingExtension = null
                    }
                    val completed = index + 1
                    mutableState.update {
                        it.copy(
                            isUpdatingAll = true,
                            updatingAllProgress = completed to total,
                        )
                    }
                    ExtensionUpdateJob.onBatchProgress(ApkExtensionKind.ANIME, completed, total)
                }
            } finally {
                currentUpdatingExtension = null
                ExtensionUpdateJob.onBatchFinished(context, ApkExtensionKind.ANIME)
                mutableState.update {
                    it.copy(
                        isUpdatingAll = false,
                        updatingAllProgress = null,
                    )
                }
            }
        }
    }

    fun cancelUpdateAll() {
        val job = updateAllJob
        updateAllJob = null
        job?.cancel()
        currentUpdatingExtension?.let { ext ->
            currentUpdatingExtension = null
            extensionManager.cancelInstallUpdateExtension(ext)
            removeDownloadState(ext)
        }
        queuedReinstallResolution?.complete(null)
        queuedReinstallResolution = null
        signatureResolutionSignal.complete(Unit)
        mutableState.update {
            it.copy(
                isUpdatingAll = false,
                updatingAllProgress = null,
                queuedReinstallExtension = null,
                queuedReinstallCandidates = emptyList(),
                signatureMismatchEvent = null,
            )
        }
        ExtensionUpdateJob.stop(context, ApkExtensionKind.ANIME)
    }

    /** Set while the update-all queue waits for a reinstall decision on this extension. */
    // BEXT-3: @Volatile + slot published BEFORE the dialog state (novel etalon :360-379) -
    // a tap landing between the state update and the slot assignment used to complete() into
    // null: decision lost, dialog never dismissed, update-all queue stalled.
    @Volatile
    private var queuedReinstallResolution: CompletableDeferred<AnimeExtension.Available?>? = null

    @Volatile
    private var signatureResolutionSignal = CompletableDeferred<Unit>().apply { complete(Unit) }

    private suspend fun awaitSignatureResolution() {
        while (state.value.signatureMismatchEvent != null || !signatureResolutionSignal.isCompleted) {
            signatureResolutionSignal.await()
        }
    }

    private suspend fun resolveQueuedReinstall(extension: AnimeExtension.Installed) {
        val resolution = CompletableDeferred<AnimeExtension.Available?>()
        queuedReinstallResolution = resolution
        mutableState.update {
            it.copy(
                queuedReinstallExtension = extension,
                queuedReinstallCandidates = getReinstallCandidates(extension),
            )
        }
        val chosen = resolution.await()
        mutableState.update {
            it.copy(queuedReinstallExtension = null, queuedReinstallCandidates = emptyList())
        }
        if (chosen != null) {
            extensionManager
                .replaceExtensionFromRepo(extension, chosen)
                .collectToInstallUpdate(extension)
        }
    }

    fun resolveQueuedReinstall(replacement: AnimeExtension.Available?) {
        queuedReinstallResolution?.complete(replacement)
        queuedReinstallResolution = null
    }

    fun installExtension(extension: AnimeExtension.Available) {
        screenModelScope.launchIO {
            val variants = availableExtensionVariants.value[extension.pkgName].orEmpty()
            if (variants.size > 1) {
                showRepoPicker(extension.pkgName, variants)
            } else {
                installExtensionNow(extension)
            }
        }
    }

    fun updateExtension(extension: AnimeExtension.Installed) {
        screenModelScope.launchIO {
            if (extension.needsReinstall) {
                // Reinstall-from-repo owns this case; the row already offers its dialog.
                return@launchIO
            }
            // No silent miss here: the manager refreshes the repo list once and emits
            // InstallStep.Error when no installable variant remains, surfacing in the UI
            // through collectToInstallUpdate.
            updateExtensionNow(extension)
        }
    }

    fun installFromRepo(extension: AnimeExtension.Available) {
        dismissRepoPicker()
        screenModelScope.launchIO { installExtensionNow(extension) }
    }

    fun getReinstallCandidates(extension: AnimeExtension.Installed): List<AnimeExtension.Available> {
        return selectAnimeReinstallCandidates(
            extension = extension,
            variants = updateExtensionVariants.value[extension.pkgName].orEmpty(),
        )
    }

    fun reinstallFromRepo(
        installedExtension: AnimeExtension.Installed,
        replacementExtension: AnimeExtension.Available,
    ) {
        dismissRepoPicker()
        screenModelScope.launchIO {
            extensionManager
                .replaceExtensionFromRepo(installedExtension, replacementExtension)
                .collectToInstallUpdate(installedExtension)
        }
    }

    fun dismissRepoPicker() {
        mutableState.update {
            it.copy(
                repoPickerPluginId = null,
                repoPickerOptions = emptyList(),
            )
        }
    }

    fun cancelInstallUpdateExtension(extension: AnimeExtension) {
        extensionManager.cancelInstallUpdateExtension(extension)
    }

    private fun addDownloadState(extension: AnimeExtension, installStep: InstallStep) {
        currentDownloads.update { it + Pair(extension.pkgName, installStep) }
    }

    private fun removeDownloadState(extension: AnimeExtension) {
        currentDownloads.update { it - extension.pkgName }
    }

    private suspend fun installExtensionNow(extension: AnimeExtension.Available) {
        extensionManager.installExtension(extension).collectToInstallUpdate(extension)
    }

    private suspend fun updateExtensionNow(extension: AnimeExtension.Installed) {
        extensionManager.updateExtension(extension).collectToInstallUpdate(extension)
    }

    private suspend fun Flow<InstallStep>.collectToInstallUpdate(extension: AnimeExtension) {
        // BEXT-4: hold a terminal Error until the next action for this extension overwrites or
        // removes the entry - see the manga SM comment (conflated StateFlow never rendered the
        // transient Error; failed updates were silent, Retry unreachable).
        var sawError = false
        this
            .onEach { installStep ->
                if (installStep == InstallStep.Error) sawError = true
                addDownloadState(extension, installStep)
            }
            .onCompletion { if (!sawError) removeDownloadState(extension) }
            .collect()
    }

    private fun showRepoPicker(
        pkgName: String,
        options: List<AnimeExtension.Available>,
    ) {
        mutableState.update {
            it.copy(
                repoPickerPluginId = pkgName,
                repoPickerOptions = options.sortedWith(
                    compareByDescending<AnimeExtension.Available> { it.versionCode }
                        .thenByDescending { it.libVersion },
                ),
            )
        }
    }

    fun uninstallExtension(extension: AnimeExtension) {
        extensionManager.uninstallExtension(extension)
    }

    fun findAvailableExtensions() {
        screenModelScope.launchIO {
            mutableState.update { it.copy(isRefreshing = true) }
            try {
                extensionManager.findAvailableExtensions()

                // Fake slower refresh so it doesn't seem like it's not doing anything
                delay(1.seconds)
            } finally {
                mutableState.update { it.copy(isRefreshing = false) }
            }
        }
    }

    fun trustExtension(extension: AnimeExtension.Untrusted) {
        screenModelScope.launch {
            extensionManager.trust(extension)
        }
    }

    @Immutable
    data class State(
        val isLoading: Boolean = true,
        val isRefreshing: Boolean = false,
        val items: ItemGroups = mutableMapOf(),
        val updates: Int = 0,
        val installer: BasePreferences.ExtensionInstaller? = null,
        val searchQuery: String? = null,
        val collapsedLanguages: Set<String> = emptySet(),
        val repoPickerPluginId: String? = null,
        val repoPickerOptions: List<AnimeExtension.Available> = emptyList(),
        val signatureMismatchEvent: AnimeExtensionManager.SignatureMismatchEvent? = null,
        /** Set while the update-all queue is paused on an extension needing reinstall (B5). */
        val queuedReinstallExtension: AnimeExtension.Installed? = null,
        val queuedReinstallCandidates: List<AnimeExtension.Available> = emptyList(),
        val isUpdatingAll: Boolean = false,
        val updatingAllProgress: Pair<Int, Int>? = null, // Pair(current, total)
    ) {
        val isEmpty = items.isEmpty()
    }

    fun installerCompatibilityDiagnostic(): String {
        val app = uy.kohesive.injekt.Injekt.get<android.app.Application>()
        return eu.kanade.tachiyomi.extension.installer.ExtensionInstallDiagnostic.getInstallerDiagnosticString(
            app,
            uy.kohesive.injekt.Injekt.get(),
        )
    }
}

typealias ItemGroups = MutableMap<AnimeExtensionUiModel.Header, List<AnimeExtensionUiModel.Item>>

object AnimeExtensionUiModel {
    sealed interface Header {
        data class Resource(val textRes: StringResource) : Header
        data class Text(val text: String) : Header
    }
    data class Item(
        val extension: AnimeExtension,
        val installStep: InstallStep,
        val repoSourceCount: Int = 1,
        val repoDisplayName: String? = null,
    )
}

private fun AnimeExtension.Installed.fallbackRepoDisplayName(
    variants: List<AnimeExtension.Available>,
): String? {
    return selectAnimeInstalledRepoDisplayName(this, variants)
}
