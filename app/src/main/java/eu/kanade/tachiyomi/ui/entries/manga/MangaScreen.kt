package eu.kanade.tachiyomi.ui.entries.manga

import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.core.net.toUri
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cafe.adriel.voyager.core.model.rememberScreenModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.Navigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.core.util.ifMangaSourcesLoaded
import eu.kanade.domain.entries.manga.interactor.UpdateManga
import eu.kanade.domain.entries.manga.model.hasCustomCover
import eu.kanade.domain.entries.manga.model.toSManga
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.presentation.category.components.ChangeCategoryDialog
import eu.kanade.presentation.components.NavigatorAdaptiveSheet
import eu.kanade.presentation.entries.EditCoverAction
import eu.kanade.presentation.entries.components.AuthRequiredDialog
import eu.kanade.presentation.entries.components.DeleteItemsDialog
import eu.kanade.presentation.entries.components.DuplicateEntryDialog
import eu.kanade.presentation.entries.components.EditMetadataSheet
import eu.kanade.presentation.entries.components.EntryDeleteProgressDialog
import eu.kanade.presentation.entries.components.SetIntervalDialog
import eu.kanade.presentation.entries.components.aurora.AuroraNoteEditorDialog
import eu.kanade.presentation.entries.manga.ChapterSettingsDialog
import eu.kanade.presentation.entries.manga.MangaScreen
import eu.kanade.presentation.entries.manga.components.MangaCoverDialog
import eu.kanade.presentation.entries.manga.components.ScanlatorFilterDialog
import eu.kanade.presentation.util.AssistContentScreen
import eu.kanade.presentation.util.Screen
import eu.kanade.presentation.util.isTabletUi
import eu.kanade.tachiyomi.source.MangaSource
import eu.kanade.tachiyomi.source.manga.isLocalOrStub
import eu.kanade.tachiyomi.source.online.HttpSource
import eu.kanade.tachiyomi.ui.browse.manga.extension.details.MangaSourcePreferencesScreen
import eu.kanade.tachiyomi.ui.browse.manga.migration.search.MigrateMangaDialog
import eu.kanade.tachiyomi.ui.browse.manga.migration.search.MigrateMangaDialogScreenModel
import eu.kanade.tachiyomi.ui.browse.manga.migration.search.MigrateMangaSearchScreen
import eu.kanade.tachiyomi.ui.browse.manga.source.browse.BrowseMangaSourcePagerScreen
import eu.kanade.tachiyomi.ui.browse.manga.source.browse.BrowseMangaSourceScreen
import eu.kanade.tachiyomi.ui.browse.manga.source.globalsearch.GlobalMangaSearchScreen
import eu.kanade.tachiyomi.ui.category.CategoriesTab
import eu.kanade.tachiyomi.ui.entries.manga.track.MangaTrackInfoDialogHomeScreen
import eu.kanade.tachiyomi.ui.entries.suggestions.toDirectEntryScreenOrNull
import eu.kanade.tachiyomi.ui.entries.suggestions.toGlobalSearchScreen
import eu.kanade.tachiyomi.ui.home.HomeScreen
import eu.kanade.tachiyomi.ui.reader.ReaderActivity
import eu.kanade.tachiyomi.ui.setting.SettingsScreen
import eu.kanade.tachiyomi.ui.webview.WebViewScreen
import eu.kanade.tachiyomi.util.system.copyToClipboard
import eu.kanade.tachiyomi.util.system.toShareIntent
import eu.kanade.tachiyomi.util.system.toast
import kotlinx.coroutines.launch
import logcat.LogPriority
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.core.common.preference.TriState
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.domain.entries.manga.model.MangaUpdate
import tachiyomi.domain.items.chapter.model.Chapter
import tachiyomi.domain.source.manga.model.StubMangaSource
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.LoadingScreen
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import tachiyomi.presentation.core.util.collectAsStateWithLifecycle as collectPreferenceAsState

class MangaScreen(
    private val mangaId: Long,
    val fromSource: Boolean = false,
    private val externalScreenModel: MangaScreenModel? = null,
) : Screen(), AssistContentScreen {

    private var assistUrl: String? = null

    override fun onProvideAssistUrl() = assistUrl

    @Composable
    override fun Content() {
        if (!ifMangaSourcesLoaded()) {
            LoadingScreen()
            return
        }

        val navigator = LocalNavigator.currentOrThrow
        val context = LocalContext.current
        val haptic = LocalHapticFeedback.current
        val scope = rememberCoroutineScope()
        val lifecycleOwner = LocalLifecycleOwner.current
        val uiPreferences = remember { Injekt.get<UiPreferences>() }
        val updateManga = remember { Injekt.get<UpdateManga>() }
        val screenModel =
            externalScreenModel
                ?: rememberScreenModel { MangaScreenModel(context, lifecycleOwner.lifecycle, mangaId, fromSource) }

        val state by screenModel.state.collectAsStateWithLifecycle()
        val showMangaScanlatorBranches by uiPreferences.showMangaScanlatorBranches().collectPreferenceAsState()

        if (state is MangaScreenModel.State.Loading) {
            LoadingScreen()
            return
        }

        val successState = state as MangaScreenModel.State.Success
        val isHttpSource = remember { successState.source is HttpSource }
        var showNotesDialog by remember { mutableStateOf(false) }
        var showEditMetadataSheet by remember { mutableStateOf(false) }
        val showScanlatorSelector = successState.showScanlatorSelector &&
            shouldShowMangaScanlatorSelector(
                isPreferenceEnabled = showMangaScanlatorBranches,
                sourceBaseUrl = (successState.source as? HttpSource)?.baseUrl,
            )

        LaunchedEffect(successState.manga, screenModel.source) {
            if (isHttpSource) {
                try {
                    withIOContext {
                        assistUrl = getMangaUrl(screenModel.manga, screenModel.source)
                    }
                } catch (e: kotlin.coroutines.cancellation.CancellationException) {
                    throw e
                } catch (e: Exception) {
                    logcat(LogPriority.ERROR, e) { "Failed to get manga URL" }
                } catch (e: LinkageError) {
                    logcat(LogPriority.ERROR, e) { "Incompatible extension while getting manga URL" }
                }
            }
        }

        MangaScreen(
            state = successState,
            snackbarHostState = screenModel.snackbarHostState,
            nextUpdate = successState.manga.expectedNextUpdate,
            isTabletUi = isTabletUi(),
            chapterSwipeStartAction = screenModel.chapterSwipeStartAction,
            chapterSwipeEndAction = screenModel.chapterSwipeEndAction,
            navigateUp = navigator::pop,
            onChapterClicked = { chapter ->
                scope.launch {
                    val real = screenModel.resolveChapterForOpen(chapter)
                    openChapter(context, real)
                }
            },
            onDownloadChapter = screenModel::runChapterDownloadActions.takeIf { !successState.source.isLocalOrStub() },
            onAddToLibraryClicked = {
                screenModel.toggleFavorite()
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            },
            onWebViewClicked = {
                openMangaInWebView(
                    navigator,
                    screenModel.manga,
                    screenModel.source,
                )
            }.takeIf { isHttpSource },
            onWebViewLongClicked = {
                copyMangaUrl(
                    context,
                    screenModel.manga,
                    screenModel.source,
                )
            }.takeIf { isHttpSource },
            onTrackingClicked = {
                if (!successState.hasLoggedInTrackers) {
                    navigator.push(SettingsScreen(SettingsScreen.Destination.Tracking))
                } else {
                    screenModel.showTrackDialog()
                }
            },
            onTagSearch = { scope.launch { performGenreSearch(navigator, it, screenModel.source!!) } },
            onGenreClick = { genre -> scope.launch { performGenreSearch(navigator, genre, screenModel.source!!) } },
            onGenreLongClick = null, // handled internally in AuroraImpl as state toggle
            onGenresSearch = { genres ->
                scope.launch { performGenresSearch(navigator, genres, screenModel.source!!) }
            },
            onSourceClick = {
                openSource(navigator, successState.source, context)
            },
            onFilterButtonClicked = screenModel::showSettingsDialog,
            onToggleSort = { screenModel.setSorting(successState.manga.sorting) },
            onToggleUnreadFilter = {
                val next = when (successState.manga.unreadFilter) {
                    TriState.DISABLED -> TriState.ENABLED_IS
                    TriState.ENABLED_IS -> TriState.ENABLED_NOT
                    TriState.ENABLED_NOT -> TriState.DISABLED
                }
                screenModel.setUnreadFilter(next)
            },
            showScanlatorSelector = showScanlatorSelector,
            scanlatorChapterCounts = successState.scanlatorChapterCounts,
            selectedScanlator = successState.selectedScanlator,
            onScanlatorSelected = screenModel::selectScanlator,
            onRefresh = screenModel::fetchAllFromSource,
            onContinueReading = {
                scope.launch {
                    screenModel.getContinueChapter()?.let { chapter ->
                        continueReading(context, chapter)
                    }
                }
            },
            onSearch = { query, global -> scope.launch { performSearch(navigator, query, global) } },
            onSuggestionClick = { item ->
                scope.launch {
                    navigator.push(item.toDirectEntryScreenOrNull() ?: item.toGlobalSearchScreen())
                }
            },
            onCoverClicked = screenModel::showCoverDialog,
            onShareClicked = { shareManga(context, screenModel.manga, screenModel.source) }.takeIf { isHttpSource },
            onDownloadActionClicked = screenModel::runDownloadAction.takeIf { !successState.source.isLocalOrStub() },
            onEditCategoryClicked = screenModel::showChangeCategoryDialog.takeIf { successState.manga.favorite },
            onEditFetchIntervalClicked = screenModel::showSetMangaFetchIntervalDialog.takeIf {
                successState.manga.favorite
            },
            onEditNotesClicked = {
                showNotesDialog = true
            },
            onClickEditInfo = {
                showEditMetadataSheet = true
            },
            onDeleteDownloadsClicked = screenModel::deleteAllDownloadedChapters,
            onDeleteReadChaptersClicked = screenModel::deleteReadDownloadedChapters,
            onMigrateClicked = {
                navigator.push(MigrateMangaSearchScreen(successState.manga.id))
            }.takeIf { shouldExposeMangaMigrationAction(successState.manga.id) },
            onMultiBookmarkClicked = screenModel::bookmarkChapters,
            onMultiMarkAsReadClicked = screenModel::markChaptersRead,
            onMarkPreviousAsReadClicked = screenModel::markPreviousChapterRead,
            onMultiDeleteClicked = screenModel::showDeleteChapterDialog,
            onChapterSwipe = screenModel::chapterSwipe,
            onChapterSelected = screenModel::toggleSelection,
            onAllChapterSelected = screenModel::toggleAllSelection,
            onInvertSelection = screenModel::invertSelection,
            onRetrySuggestions = screenModel::retrySuggestions,
            onOpenSuggestions = {
                val seed = screenModel.getSuggestionSeed()
                    ?: eu.kanade.tachiyomi.data.suggestions.SuggestionSeed(
                        mediaType = eu.kanade.tachiyomi.data.suggestions.sources.SuggestionMediaType.MANGA,
                        primaryTitle = successState.manga.title,
                        candidateTitles = emptyList(),
                        description = successState.manga.description,
                        author = successState.manga.author,
                        genres = successState.manga.genre,
                    )
                navigator.push(
                    eu.kanade.tachiyomi.ui.entries.suggestions.EntrySuggestionsScreen(
                        seed = seed,
                        sourceId = successState.source.id,
                        entryUrl = successState.manga.url,
                    ),
                )
            },
        )

        var showScanlatorsDialog by remember { mutableStateOf(false) }

        val onDismissRequest = {
            screenModel.dismissDialog()
            if (screenModel.autoOpenTrack && screenModel.isFromChangeCategory) {
                screenModel.isFromChangeCategory = false
                screenModel.showTrackDialog()
            }
        }
        when (val dialog = successState.dialog) {
            null -> {}
            is MangaScreenModel.Dialog.ChangeCategory -> {
                ChangeCategoryDialog(
                    initialSelection = dialog.initialSelection,
                    onDismissRequest = onDismissRequest,
                    onEditCategories = {
                        navigator.push(CategoriesTab)
                        CategoriesTab.showMangaCategory()
                    },
                    onConfirm = { include, _ ->
                        screenModel.moveMangaToCategoriesAndAddToLibrary(dialog.manga, include)
                    },
                )
            }
            is MangaScreenModel.Dialog.DeleteChapters -> {
                DeleteItemsDialog(
                    onDismissRequest = onDismissRequest,
                    onConfirm = {
                        screenModel.toggleAllSelection(false)
                        screenModel.deleteChapters(dialog.chapters)
                    },
                    isManga = true,
                )
            }

            is MangaScreenModel.Dialog.DuplicateManga -> {
                DuplicateEntryDialog(
                    onDismissRequest = onDismissRequest,
                    onConfirm = { screenModel.toggleFavorite(onRemoved = {}, checkDuplicate = false) },
                    onOpenEntry = { navigator.push(MangaScreen(dialog.duplicate.id)) },
                    onMigrate = {
                        screenModel.showMigrateDialog(dialog.duplicate)
                    },
                    openEntryLabel = stringResource(AYMR.strings.action_show_manga),
                )
            }

            is MangaScreenModel.Dialog.Migrate -> {
                MigrateMangaDialog(
                    oldManga = dialog.oldManga,
                    newManga = dialog.newManga,
                    // BRM-1: inline construction was recreated on every successState emission -
                    // and the migration itself writes this entry's DB row, making the recreation
                    // (isMigrating reset -> second tap -> parallel migration) near-deterministic.
                    screenModel = rememberScreenModel { MigrateMangaDialogScreenModel() },
                    onDismissRequest = onDismissRequest,
                    onClickTitle = { navigator.push(MangaScreen(dialog.oldManga.id)) },
                    onPopScreen = { navigator.replace(MangaScreen(dialog.newManga.id)) },
                )
            }
            is MangaScreenModel.Dialog.AuthRequiredDialog -> {
                AuthRequiredDialog(
                    onDismissRequest = onDismissRequest,
                    onSettingsClicked = {
                        navigator.push(MangaSourcePreferencesScreen(dialog.sourceId))
                    }.takeIf { dialog.isConfigurable },
                    errorMessage = dialog.errorMessage,
                    sourceName = dialog.sourceName,
                    isConfigurable = dialog.isConfigurable,
                )
            }
            MangaScreenModel.Dialog.SettingsSheet -> ChapterSettingsDialog(
                onDismissRequest = onDismissRequest,
                manga = successState.manga,
                downloadedOnly = successState.downloadedOnly,
                onDownloadFilterChanged = screenModel::setDownloadedFilter,
                onUnreadFilterChanged = screenModel::setUnreadFilter,
                onBookmarkedFilterChanged = screenModel::setBookmarkedFilter,
                onSortModeChanged = screenModel::setSorting,
                onDisplayModeChanged = screenModel::setDisplayMode,
                onSetAsDefault = screenModel::setCurrentSettingsAsDefault,
                onResetToDefault = screenModel::resetToDefaultSettings,
                scanlatorFilterActive = successState.scanlatorFilterActive,
                onScanlatorFilterClicked = { showScanlatorsDialog = true },
            )
            MangaScreenModel.Dialog.TrackSheet -> {
                NavigatorAdaptiveSheet(
                    screen = MangaTrackInfoDialogHomeScreen(
                        mangaId = successState.manga.id,
                        mangaTitle = successState.manga.title,
                        sourceId = successState.source.id,
                    ),
                    enableSwipeDismiss = { it.lastItem is MangaTrackInfoDialogHomeScreen },
                    onDismissRequest = onDismissRequest,
                )
            }
            MangaScreenModel.Dialog.FullCover -> {
                val sm = rememberScreenModel { MangaCoverScreenModel(successState.manga.id) }
                val manga by sm.state.collectAsStateWithLifecycle()
                if (manga != null) {
                    val getContent = rememberLauncherForActivityResult(
                        ActivityResultContracts.GetContent(),
                    ) {
                        if (it == null) return@rememberLauncherForActivityResult
                        sm.editCover(context, it)
                    }
                    MangaCoverDialog(
                        manga = manga!!,
                        snackbarHostState = sm.snackbarHostState,
                        isCustomCover = remember(manga) { manga!!.hasCustomCover(sm.coverCache) },
                        onShareClick = { sm.shareCover(context) },
                        onSaveClick = { sm.saveCover(context) },
                        onEditClick = {
                            when (it) {
                                EditCoverAction.EDIT -> getContent.launch("image/*")
                                EditCoverAction.DELETE -> sm.deleteCustomCover(context)
                            }
                        },
                        onDismissRequest = onDismissRequest,
                    )
                } else {
                    LoadingScreen(Modifier.systemBarsPadding())
                }
            }
            is MangaScreenModel.Dialog.SetMangaFetchInterval -> {
                SetIntervalDialog(
                    interval = dialog.manga.fetchInterval,
                    nextUpdate = dialog.manga.expectedNextUpdate,
                    onDismissRequest = onDismissRequest,
                    isManga = true,
                    onValueChanged = { interval: Int -> screenModel.setFetchInterval(dialog.manga, interval) }
                        .takeIf { screenModel.isUpdateIntervalEnabled },
                )
            }
        }

        successState.deletionProgress?.let { progress ->
            EntryDeleteProgressDialog(
                title = stringResource(AYMR.strings.novel_delete_downloaded_title),
                progressText = stringResource(
                    AYMR.strings.novel_delete_downloaded_progress,
                    progress.deleted,
                    progress.total,
                ),
                deleted = progress.deleted,
                total = progress.total,
                onHide = screenModel::hideDeletionProgress,
            )
        }

        if (showScanlatorsDialog) {
            ScanlatorFilterDialog(
                availableScanlators = successState.availableScanlators,
                excludedScanlators = successState.excludedScanlators,
                onDismissRequest = { showScanlatorsDialog = false },
                onConfirm = screenModel::setExcludedScanlators,
            )
        }

        if (showNotesDialog) {
            AuroraNoteEditorDialog(
                initialText = successState.manga.notes,
                onDismissRequest = { showNotesDialog = false },
                onSave = { notes ->
                    scope.launchIO {
                        updateManga.await(
                            MangaUpdate(
                                id = successState.manga.id,
                                notes = notes,
                            ),
                        )
                    }
                },
            )
        }

        if (showEditMetadataSheet) {
            EditMetadataSheet(
                onDismissRequest = { showEditMetadataSheet = false },
                currentTitle = successState.manga.displayTitle,
                currentAuthor = successState.manga.displayAuthor,
                currentArtist = successState.manga.displayArtist,
                currentDescription = successState.manga.displayDescription,
                currentGenre = successState.manga.displayGenre,
                currentStatus = successState.manga.displayStatus,
                hasArtist = true,
                onSave = { title, author, artist, description, tags, status ->
                    screenModel.updateMangaMetadata(title, author, artist, description, tags, status)
                },
                onReset = {
                    screenModel.resetMangaMetadata()
                },
                canFetchFromTracker = successState.trackingCount > 0,
                onFetchFromTracker = { trackerId ->
                    screenModel.fetchMetadataFromTracker(trackerId)
                },
            )
        }
    }

    private fun continueReading(context: Context, unreadChapter: Chapter?) {
        if (unreadChapter != null) openChapter(context, unreadChapter)
    }

    private fun openChapter(context: Context, chapter: Chapter) {
        context.startActivity(ReaderActivity.newIntent(context, chapter.mangaId, chapter.id))
    }

    private fun getMangaUrl(manga_: Manga?, source_: MangaSource?): String? {
        val manga = manga_ ?: return null
        val source = source_ as? HttpSource ?: return null

        return try {
            normalizeMangaWebUrl(source.getMangaUrl(manga.toSManga()))
        } catch (e: Exception) {
            null
        } catch (e: LinkageError) {
            logcat(LogPriority.ERROR, e) { "Incompatible extension in getMangaUrl(${source.name})" }
            null
        }
    }

    private fun openMangaInWebView(navigator: Navigator, manga_: Manga?, source_: MangaSource?) {
        getMangaUrl(manga_, source_)?.let { url ->
            navigator.push(
                WebViewScreen(
                    url = url,
                    initialTitle = manga_?.title,
                    sourceId = source_?.id,
                ),
            )
        }
    }

    private fun shareManga(context: Context, manga_: Manga?, source_: MangaSource?) {
        try {
            getMangaUrl(manga_, source_)?.let { url ->
                val intent = url.toUri().toShareIntent(context, type = "text/plain")
                context.startActivity(
                    Intent.createChooser(
                        intent,
                        context.stringResource(MR.strings.action_share),
                    ),
                )
            }
        } catch (e: Exception) {
            context.toast(e.message)
        }
    }

    /**
     * Perform a search using the provided query.
     *
     * @param query the search query to the parent controller
     */
    private suspend fun performSearch(navigator: Navigator, query: String, global: Boolean) {
        if (global) {
            navigator.push(GlobalMangaSearchScreen(query))
            return
        }

        if (navigator.size < 2) {
            return
        }

        when (val previousController = navigator.items[navigator.size - 2]) {
            is HomeScreen -> {
                // C2: route through HomeScreen - it lands on the library tab hosting manga for
                // the active theme. The old direct MangaLibraryTab.search sent into a rendezvous
                // channel with no receiver whenever that legacy tab was not composed (the
                // RESH-B1 failure mode), dropping the query silently.
                navigator.pop()
                HomeScreen.searchLibrary(HomeScreen.LibrarySearchMedia.Manga, query)
            }
            is BrowseMangaSourceScreen -> {
                // RESH-B1: replace with a fresh instance carrying the query (constructor arg,
                // the novel-screen pattern) - the removed static channel's send() could suspend
                // with no receiver and raced duplicate collectors.
                navigator.pop()
                navigator.replace(BrowseMangaSourceScreen(previousController.sourceId, query))
            }
        }
    }

    /**
     * Performs a genre search using the provided genre name.
     * Always targets the specific source of this title.
     */
    private suspend fun performGenreSearch(
        navigator: Navigator,
        genreName: String,
        source: MangaSource,
    ) {
        val sourceId = source.id
        val existing = navigator.items.firstOrNull { screen ->
            screen is BrowseMangaSourceScreen && screen.sourceId == sourceId
        } as? BrowseMangaSourceScreen

        if (existing != null) {
            // RESH-B1: pop to the existing browse screen and REPLACE it with a fresh instance
            // carrying the genre as a constructor arg (its SM applies searchGenre once) -
            // replaces the static queryEvent channel signal.
            navigator.popUntil { it == existing }
            navigator.replace(BrowseMangaSourceScreen(sourceId, null, genreQuery = genreName))
            return
        }

        navigator.push(BrowseMangaSourceScreen(sourceId, null, genreQuery = genreName))
    }

    private suspend fun performGenresSearch(
        navigator: Navigator,
        genres: List<String>,
        source: MangaSource,
    ) {
        if (genres.isEmpty()) return
        val sourceId = source.id
        val existing = navigator.items.firstOrNull { screen ->
            screen is BrowseMangaSourceScreen && screen.sourceId == sourceId
        } as? BrowseMangaSourceScreen
        if (existing != null) {
            // RESH-B1: see performGenreSearch - constructor args instead of the static channel.
            navigator.popUntil { it == existing }
            navigator.replace(BrowseMangaSourceScreen(sourceId, null, genresQuery = genres))
            return
        }

        navigator.push(BrowseMangaSourceScreen(sourceId, null, genresQuery = genres))
    }

    private fun openSource(
        navigator: Navigator,
        source: MangaSource,
        context: Context,
    ) {
        if (source is StubMangaSource) {
            context.toast(context.stringResource(MR.strings.source_not_installed, source.name))
            return
        }
        val sourceId = source.id
        val existing = navigator.items.firstOrNull { screen ->
            (screen is BrowseMangaSourceScreen && screen.sourceId == sourceId) ||
                (screen is BrowseMangaSourcePagerScreen && screen.initialSourceId == sourceId)
        }
        if (existing != null) {
            navigator.popUntil { it == existing }
            return
        }
        navigator.push(BrowseMangaSourceScreen(sourceId, null))
    }

    /**
     * Copy Manga URL to Clipboard
     */
    private fun copyMangaUrl(context: Context, manga_: Manga?, source_: MangaSource?) {
        getMangaUrl(manga_, source_)?.let { url ->
            context.copyToClipboard(url, url)
        }
    }
}

internal fun shouldExposeMangaMigrationAction(mangaId: Long): Boolean {
    return mangaId > 0L
}

internal fun normalizeMangaWebUrl(url: String): String {
    val parsedUrl = url.toHttpUrlOrNull() ?: return url
    val isInkStoryHost = parsedUrl.host.equals("inkstory.net", ignoreCase = true) ||
        parsedUrl.host.equals("api.inkstory.net", ignoreCase = true)
    if (!isInkStoryHost) return url

    val pathSegments = parsedUrl.pathSegments.filter { it.isNotBlank() }
    if (pathSegments.size < 3) return url
    if (pathSegments[0] != "v2" || pathSegments[1] != "books") return url

    val slug = pathSegments[2].takeIf(String::isNotBlank) ?: return url
    return "https://inkstory.net/content/$slug"
}

internal fun shouldShowMangaScanlatorSelector(
    isPreferenceEnabled: Boolean,
    sourceBaseUrl: String?,
): Boolean {
    return isPreferenceEnabled || isInkStoryBaseUrl(sourceBaseUrl)
}

internal fun isInkStoryBaseUrl(sourceBaseUrl: String?): Boolean {
    val host = sourceBaseUrl
        ?.toHttpUrlOrNull()
        ?.host
        ?: return false
    return host.equals("inkstory.net", ignoreCase = true) ||
        host.equals("api.inkstory.net", ignoreCase = true)
}
