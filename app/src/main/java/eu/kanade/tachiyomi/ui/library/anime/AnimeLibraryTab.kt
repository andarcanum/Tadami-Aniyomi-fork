package eu.kanade.tachiyomi.ui.library.anime

import android.content.res.Configuration
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.graphics.ExperimentalAnimationGraphicsApi
import androidx.compose.animation.graphics.res.animatedVectorResource
import androidx.compose.animation.graphics.res.rememberAnimatedVectorPainter
import androidx.compose.animation.graphics.vector.AnimatedImageVector
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.outlined.FlipToBack
import androidx.compose.material.icons.outlined.RemoveDone
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.fastAll
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.Navigator
import cafe.adriel.voyager.navigator.currentOrThrow
import cafe.adriel.voyager.navigator.tab.LocalTabNavigator
import cafe.adriel.voyager.navigator.tab.TabOptions
import com.tadami.aurora.R
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.domain.ui.UserProfilePreferences
import eu.kanade.domain.ui.model.EInkProfile
import eu.kanade.presentation.category.components.ChangeCategoryDialog
import eu.kanade.presentation.category.visualName
import eu.kanade.presentation.components.AURORA_TAB_LEADING_STIFFNESS
import eu.kanade.presentation.components.AuroraTabRow
import eu.kanade.presentation.components.TabContent
import eu.kanade.presentation.components.TabbedScreenAurora
import eu.kanade.presentation.components.auroraMenuRimLightBrush
import eu.kanade.presentation.components.auroraTabEdgeSpring
import eu.kanade.presentation.components.rememberAsymmetricTabEdgeSprings
import eu.kanade.presentation.components.resolveAsymmetricTabStretchRadiusFactor
import eu.kanade.presentation.components.resolveAuroraTabContainerColor
import eu.kanade.presentation.components.resolveAuroraTabSelectionBorderColor
import eu.kanade.presentation.entries.components.AuroraEntryDropdownMenu
import eu.kanade.presentation.entries.components.AuroraEntryDropdownMenuItem
import eu.kanade.presentation.entries.components.LibraryBottomActionMenu
import eu.kanade.presentation.library.DeleteLibraryEntryDialog
import eu.kanade.presentation.library.DeleteLibraryEntryType
import eu.kanade.presentation.library.anime.AnimeLibraryAuroraContent
import eu.kanade.presentation.library.anime.AnimeLibraryContent
import eu.kanade.presentation.library.anime.AnimeLibrarySettingsDialog
import eu.kanade.presentation.library.components.LibraryToolbar
import eu.kanade.presentation.library.manga.MangaLibraryAuroraContent
import eu.kanade.presentation.library.manga.MangaLibrarySettingsDialog
import eu.kanade.presentation.library.novel.NovelLibraryAuroraContent
import eu.kanade.presentation.library.novel.NovelLibraryItem
import eu.kanade.presentation.library.novel.NovelLibrarySettingsDialog
import eu.kanade.presentation.library.novel.components.AddToSeriesDialog
import eu.kanade.presentation.library.novel.components.CreateSeriesDialog
import eu.kanade.presentation.more.onboarding.GETTING_STARTED_URL
import eu.kanade.presentation.theme.AuroraTheme
import eu.kanade.presentation.theme.LocalLiveBackdropBlurEnabled
import eu.kanade.presentation.theme.auroraHeaderIconSurface
import eu.kanade.presentation.util.LocalBottomNavVisibilityController
import eu.kanade.presentation.util.Tab
import eu.kanade.tachiyomi.animesource.AnimeFeedSource
import eu.kanade.tachiyomi.data.download.novel.NovelTranslatedDownloadFormat
import eu.kanade.tachiyomi.data.library.anime.AnimeLibraryUpdateJob
import eu.kanade.tachiyomi.data.library.manga.MangaLibraryUpdateJob
import eu.kanade.tachiyomi.data.library.novel.NovelLibraryUpdateJob
import eu.kanade.tachiyomi.extension.anime.AnimeExtensionManager
import eu.kanade.tachiyomi.ui.browse.anime.migration.config.AnimeMigrationConfigScreen
import eu.kanade.tachiyomi.ui.browse.anime.source.globalsearch.GlobalAnimeSearchScreen
import eu.kanade.tachiyomi.ui.browse.manga.migration.config.MigrationConfigScreen
import eu.kanade.tachiyomi.ui.browse.manga.source.globalsearch.GlobalMangaSearchScreen
import eu.kanade.tachiyomi.ui.browse.novel.migration.config.NovelMigrationConfigScreen
import eu.kanade.tachiyomi.ui.browse.novel.source.globalsearch.GlobalNovelSearchScreen
import eu.kanade.tachiyomi.ui.category.CategoriesTab
import eu.kanade.tachiyomi.ui.entries.anime.AnimeScreen
import eu.kanade.tachiyomi.ui.entries.manga.MangaScreen
import eu.kanade.tachiyomi.ui.entries.novel.NovelBatchDownloadDialog
import eu.kanade.tachiyomi.ui.entries.novel.NovelDownloadChapterPickerDialog
import eu.kanade.tachiyomi.ui.entries.novel.NovelScreen
import eu.kanade.tachiyomi.ui.entries.novel.NovelTranslatedDownloadDialog
import eu.kanade.tachiyomi.ui.home.HomeScreen
import eu.kanade.tachiyomi.ui.library.LibraryImmersiveChromeState
import eu.kanade.tachiyomi.ui.library.manga.MangaLibraryItem
import eu.kanade.tachiyomi.ui.library.manga.MangaLibraryScreenModel
import eu.kanade.tachiyomi.ui.library.manga.MangaLibrarySettingsScreenModel
import eu.kanade.tachiyomi.ui.library.novel.NovelLibraryScreenModel
import eu.kanade.tachiyomi.ui.library.resolveAnimeBulkUpdateSelection
import eu.kanade.tachiyomi.ui.library.resolveLibraryImmersiveChromeState
import eu.kanade.tachiyomi.ui.library.resolveMangaBulkUpdateSelection
import eu.kanade.tachiyomi.ui.library.resolveNovelBulkUpdateSelection
import eu.kanade.tachiyomi.ui.main.MainActivity
import eu.kanade.tachiyomi.ui.player.settings.PlayerPreferences
import eu.kanade.tachiyomi.ui.reader.ReaderActivity
import eu.kanade.tachiyomi.ui.reader.novel.NovelReaderScreen
import eu.kanade.tachiyomi.ui.reader.novel.setting.NovelReaderPreferences
import eu.kanade.tachiyomi.ui.reels.ReelsAlbumScreen
import eu.kanade.tachiyomi.ui.reels.ReelsAlbumsScreen
import eu.kanade.tachiyomi.ui.reels.ReelsAlbumsSort
import eu.kanade.tachiyomi.ui.reels.ReelsAlbumsTab
import eu.kanade.tachiyomi.ui.reels.ReelsFeedScreen
import eu.kanade.tachiyomi.ui.series.anime.AnimeSeriesScreen
import eu.kanade.tachiyomi.ui.series.manga.MangaSeriesScreen
import eu.kanade.tachiyomi.ui.series.novel.NovelSeriesScreen
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import tachiyomi.core.common.i18n.pluralStringResource
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.domain.items.episode.model.Episode
import tachiyomi.domain.library.anime.LibraryAnime
import tachiyomi.domain.library.manga.LibraryManga
import tachiyomi.domain.library.model.LibraryDisplayMode
import tachiyomi.domain.reels.anime.model.ReelsAlbum
import tachiyomi.domain.reels.anime.repository.ReelsAlbumRepository
import tachiyomi.domain.source.anime.service.AnimeSourceManager
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.EmptyScreen
import tachiyomi.presentation.core.screens.EmptyScreenAction
import tachiyomi.presentation.core.screens.LoadingScreen
import tachiyomi.presentation.core.util.LocalAppHaptics
import tachiyomi.presentation.core.util.collectAsStateWithLifecycle
import tachiyomi.presentation.core.util.showSoftKeyboard
import tachiyomi.source.local.entries.anime.isLocal
import tachiyomi.source.local.entries.manga.isLocal
import tachiyomi.source.local.entries.novel.isLocal
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import uy.kohesive.injekt.injectLazy
import java.text.NumberFormat
import java.util.Locale
import eu.kanade.presentation.library.anime.components.AddToSeriesDialog as AnimeAddToSeriesDialog
import eu.kanade.presentation.library.anime.components.CreateSeriesDialog as AnimeCreateSeriesDialog
import eu.kanade.presentation.library.manga.components.AddToSeriesDialog as MangaAddToSeriesDialog
import tachiyomi.domain.items.novelchapter.model.NovelChapter as DomainNovelChapter

data object AnimeLibraryTab : Tab {

    enum class Section {
        Anime,
        Manga,
        Novel,
        Reels,
    }

    private var lastAuroraSection: Section = Section.Anime

    /** One-shot restore of the persisted section on the first composition after process death. */
    private var lastAuroraSectionRestored = false

    private val userProfilePreferences: UserProfilePreferences by injectLazy()

    private const val AURORA_LIBRARY_IDLE_PRELOAD_DELAY_MS = 2000L

    @OptIn(ExperimentalAnimationGraphicsApi::class)
    override val options: TabOptions
        @Composable
        get() {
            val title = AYMR.strings.label_titles
            val isSelected = LocalTabNavigator.current.current.key == key
            val image = AnimatedImageVector.animatedVectorResource(
                R.drawable.anim_animelibrary_leave,
            )
            return TabOptions(
                index = 0u,
                title = stringResource(title),
                icon = rememberAnimatedVectorPainter(image, isSelected),
            )
        }

    override suspend fun onReselect(navigator: Navigator) {
        requestOpenSettingsSheet()
    }

    // J1: tab-held screen models. The composition-scoped rememberScreenModel died on EVERY
    // navigator push (Voyager disposes the home tab tree when another screen covers it), so
    // returning from an entry screen re-created all section models: a full-screen spinner,
    // three DB pipelines re-run (+300 ms preload), and silent loss of search and selection.
    // Tab objects live for the whole process; the models now survive pushes, and their
    // pipelines are gated by the composition-lifetime DisposableEffect in Content (I21).
    private val sharedAnimeScreenModel: AnimeLibraryScreenModel by lazy { AnimeLibraryScreenModel() }
    private val sharedMangaScreenModel: MangaLibraryScreenModel by lazy {
        MangaLibraryScreenModel(startActive = false)
    }
    private val sharedAnimeSettingsScreenModel: AnimeLibrarySettingsScreenModel by lazy {
        AnimeLibrarySettingsScreenModel()
    }
    private val sharedMangaSettingsScreenModel: MangaLibrarySettingsScreenModel by lazy {
        MangaLibrarySettingsScreenModel()
    }
    private val sharedNovelScreenModel: NovelLibraryScreenModel by lazy {
        NovelLibraryScreenModel(startActive = false)
    }

    // H15: scroll-position retention for the Aurora pagers - section pages beyond ±1 (and
    // category pages beyond ±1 inside them) are disposed; the map survives that AND navigator
    // pushes (composition-level retention died with the content on every push).
    private val auroraScrollPositions =
        mutableMapOf<Triple<Section, Long, LibraryDisplayMode>, Pair<Int, Int>>()

    // Retain the latest emitted AnimeSource list across navigator pushes so returning from
    // ReelsAlbumScreen / ReelsFeedScreen does not see an empty initial emission on Frame 1 and
    // kick the user out of Section.Reels back to Section.Anime.
    private var cachedAnimeSources: List<eu.kanade.tachiyomi.animesource.AnimeSource> = emptyList()
    private var hasCachedAnimeSources: Boolean = false
    private var retainedReelsSelectedSourceId: Long? = null
    private var retainedReelsSort: ReelsAlbumsSort = ReelsAlbumsSort.DateDesc

    // H19-S2: holders for cross-section UI state that used to live in the Content scope as
    // mutableStateOf - every write (continue tap, novel picker dialog open) invalidated the
    // whole screen. Plain/snapshot state in object holders scopes the invalidation to the
    // actual readers.
    private val continueActionGuard = ContinueActionGuard()
    private val novelPickerDialogState = NovelPickerDialogState()

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val context = LocalContext.current
        val scope = rememberCoroutineScope()
        val haptic = LocalHapticFeedback.current

        val screenModel = sharedAnimeScreenModel
        val mangaScreenModel = sharedMangaScreenModel
        val settingsScreenModel = sharedAnimeSettingsScreenModel
        val mangaSettingsScreenModel = sharedMangaSettingsScreenModel
        val animeStateHolder = screenModel.state.collectAsStateWithLifecycle()
        val mangaStateHolder = mangaScreenModel.state.collectAsStateWithLifecycle()
        val novelReaderPreferences = remember { Injekt.get<NovelReaderPreferences>() }
        val isNovelTranslatorEnabled by novelReaderPreferences.geminiEnabled().collectAsStateWithLifecycle()

        val uiPreferences = remember { Injekt.get<UiPreferences>() }
        val theme by uiPreferences.appTheme().collectAsStateWithLifecycle()
        val isAurora = theme.isAuroraStyle
        val showAnimeSection by uiPreferences.showAnimeSection().collectAsStateWithLifecycle()
        val showMangaSection by uiPreferences.showMangaSection().collectAsStateWithLifecycle()
        val showNovelSection by uiPreferences.showNovelSection().collectAsStateWithLifecycle()
        val animeSourceManager = remember { Injekt.get<AnimeSourceManager>() }
        val isAnimeSourcesInitialized by animeSourceManager.isInitialized.collectAsStateWithLifecycle()
        val animeSourcesState by remember(animeSourceManager) {
            animeSourceManager.sources.map { sources ->
                cachedAnimeSources = sources
                hasCachedAnimeSources = true
                sources to true
            }
        }.collectAsStateWithLifecycle(initialValue = cachedAnimeSources to hasCachedAnimeSources)
        val animeSources = animeSourcesState.first
        val hasEmittedAnimeSources = animeSourcesState.second
        val isReelsSourcesReady = isAnimeSourcesInitialized && hasEmittedAnimeSources
        val hasReelsSources = remember(animeSources) { animeSources.any { it is AnimeFeedSource } }
        val showReelsVideoFeed by uiPreferences.showReelsVideoFeed().collectAsStateWithLifecycle()
        val showReelsInLibrary by uiPreferences.showReelsInLibrary().collectAsStateWithLifecycle()
        val showReelsSection = shouldShowAuroraReelsLibrarySection(
            hasReelsSources = hasReelsSources,
            showReelsVideoFeed = showReelsVideoFeed,
            showReelsInLibrary = showReelsInLibrary,
        )
        val reelsAlbumRepository = remember { Injekt.get<ReelsAlbumRepository>() }
        val animeExtensionManager = remember { Injekt.get<AnimeExtensionManager>() }
        val reelsLoadState by remember(isAurora, showReelsSection) {
            if (isAurora && showReelsSection) {
                reelsAlbumRepository.subscribeAll().map { it to true }
            } else {
                flowOf(emptyList<ReelsAlbum>() to false)
            }
        }.collectAsStateWithLifecycle(initialValue = emptyList<ReelsAlbum>() to false)
        val reelsAlbums = reelsLoadState.first
        val reelsHasLoaded = reelsLoadState.second
        val reelsSourceNames = remember(animeSources) {
            animeSources.associate { it.id to it.name }
        }
        val reelsMissingSourceIds = remember(isAnimeSourcesInitialized, animeSources, reelsAlbums) {
            if (!isAnimeSourcesInitialized) {
                emptySet()
            } else {
                val validIds = animeSources
                    .filterIsInstance<AnimeFeedSource>()
                    .mapTo(HashSet()) { it.id }
                reelsAlbums.asSequence()
                    .map { it.sourceId }
                    .filter { it !in validIds }
                    .toSet()
            }
        }
        val reelsSourceIcons by produceState<Map<Long, ImageBitmap>>(
            initialValue = emptyMap(),
            key1 = isAurora && showReelsSection,
            key2 = animeSources,
            key3 = reelsAlbums,
        ) {
            if (!isAurora || !showReelsSection) {
                value = emptyMap()
                return@produceState
            }
            value = withContext(Dispatchers.IO) {
                val ids = buildSet {
                    animeSources.filterIsInstance<AnimeFeedSource>().forEach { add(it.id) }
                    reelsAlbums.forEach { add(it.sourceId) }
                }
                ids.mapNotNull { sid ->
                    animeExtensionManager.getAppIconForSource(sid)
                        ?.toBitmap()
                        ?.asImageBitmap()
                        ?.let { sid to it }
                }.toMap()
            }
        }
        var reelsSearchQuery by remember { mutableStateOf<String?>(null) }
        var reelsSelectedSourceId by remember { mutableStateOf(retainedReelsSelectedSourceId) }
        var reelsSort by remember { mutableStateOf(retainedReelsSort) }
        var showReelsFilterDialog by remember { mutableStateOf(false) }
        val immersiveModeEnabled by uiPreferences.auroraLibraryImmersiveMode().collectAsStateWithLifecycle()
        val swipeSwitchesCategories by uiPreferences
            .auroraLibrarySwipeSwitchesCategories()
            .collectAsStateWithLifecycle()
        val bottomNavVisibilityController = LocalBottomNavVisibilityController.current
        val useSeparateDisplayModePerMedia by settingsScreenModel
            .libraryPreferences
            .separateDisplayModePerMedia()
            .collectAsStateWithLifecycle()
        val showContinueViewingButton by settingsScreenModel
            .libraryPreferences
            .showContinueViewingButton()
            .collectAsStateWithLifecycle()
        val showCategoryTabs by settingsScreenModel
            .libraryPreferences
            .categoryTabs()
            .collectAsStateWithLifecycle()
        val showCategoryNumberOfItems by settingsScreenModel
            .libraryPreferences
            .categoryNumberOfItems()
            .collectAsStateWithLifecycle()
        val showFullCategoryNumberOfItems by settingsScreenModel
            .libraryPreferences
            .categoryFullNumberOfItems()
            .collectAsStateWithLifecycle()
        val groupCategoryNumberOfItems by settingsScreenModel
            .libraryPreferences
            .categoryGroupedNumberOfItems()
            .collectAsStateWithLifecycle()
        val configuration = LocalConfiguration.current
        val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        val availableSections = listOfNotNull(
            Section.Anime.takeIf { showAnimeSection },
            Section.Manga.takeIf { showMangaSection },
            Section.Novel.takeIf { showNovelSection },
            Section.Reels.takeIf { showReelsSection },
        )
        val auroraPageCount = availableSections.size.coerceAtLeast(1)
        // Restore the section the user actually worked in (survives process death); fall back
        // to the first enabled one when the stored value is missing or now hidden.
        // C9: resolve the restored section WITHOUT writing the tab-level globals during
        // composition - a discarded speculative composition used to consume the one-shot
        // restore flag; the globals are updated in the effect below instead.
        val restoredSection = remember {
            if (!lastAuroraSectionRestored) {
                val stored = userProfilePreferences.libraryLastSection().get()
                Section.entries.firstOrNull { it.name.equals(stored, ignoreCase = true) }
                    ?: lastAuroraSection
            } else {
                lastAuroraSection
            }
        }
        val initialSection = restoredSection.takeIf { it in availableSections }
            ?: resolveFallbackAuroraLibrarySection(availableSections)
        var pendingReelsSectionRestore by remember {
            mutableStateOf(
                restoredSection == Section.Reels &&
                    Section.Reels !in availableSections &&
                    !isReelsSourcesReady,
            )
        }
        LaunchedEffect(Unit) {
            lastAuroraSection = if (pendingReelsSectionRestore) Section.Reels else initialSection
            lastAuroraSectionRestored = true
        }
        val initialAuroraPage = availableSections.indexOf(initialSection)
            .takeIf { it >= 0 }
            ?.coerceIn(0, auroraPageCount - 1)
            ?: 0
        val auroraPagerState = rememberPagerState(initialAuroraPage) { auroraPageCount }
        LaunchedEffect(isReelsSourcesReady, availableSections, showReelsSection) {
            if (!isAurora || !isReelsSourcesReady) return@LaunchedEffect
            if (pendingReelsSectionRestore) {
                if (Section.Reels in availableSections) {
                    val reelsPage = availableSections.indexOf(Section.Reels).coerceIn(0, auroraPageCount - 1)
                    if (auroraPagerState.currentPage == initialAuroraPage &&
                        reelsPage != auroraPagerState.currentPage
                    ) {
                        auroraPagerState.scrollToPage(reelsPage)
                    }
                    lastAuroraSection = Section.Reels
                } else {
                    val fallback = resolveFallbackAuroraLibrarySection(availableSections)
                    lastAuroraSection = fallback
                    userProfilePreferences.libraryLastSection().set(fallback.name.lowercase(Locale.ROOT))
                }
                pendingReelsSectionRestore = false
            }
        }
        val sectionAtPage: (Int) -> Section? = { index ->
            resolveAuroraLibrarySection(availableSections, index)
        }
        // H18-refined: the section UI (pills, category row, search routing) follows currentPage
        // - settledPage only updates once the pager settles, so the header visibly lagged the
        // posters during the switch animation. Settled page stays the source for the two
        // conservative actions: persisting lastAuroraSection and clearing the leaving
        // section's selection (an aborted swipe must not double-write or drop selections).
        val auroraCurrentSection = if (isAurora) {
            sectionAtPage(auroraPagerState.currentPage.coerceAtMost(auroraPageCount - 1))
        } else {
            null
        }
        val novelScreenModel = if (showNovelSection) sharedNovelScreenModel else null
        val emptyNovelState = remember { NovelLibraryScreenModel.State(isLoading = false) }
        val novelStateHolder: State<NovelLibraryScreenModel.State> = if (novelScreenModel != null) {
            novelScreenModel.state.collectAsStateWithLifecycle()
        } else {
            remember { mutableStateOf(emptyNovelState) }
        }
        // I21: with the J1 tab-held models the pipelines outlive composition - STOP everything
        // when the library leaves composition. Before, activation was one-way (there was not a
        // single setLibraryPipelineActive(false) call site repo-wide) and every visited library
        // recomputed its full O(N log N) pipeline on every DB/pref change for the rest of the
        // process. The holders are referenced directly (not the composition-local nullable
        // vals) so toggling section visibility can not leave a pipeline running after dispose.
        DisposableEffect(Unit) {
            onDispose {
                sharedAnimeScreenModel.setLibraryPipelineActive(false)
                sharedMangaScreenModel.setLibraryPipelineActive(false)
                sharedNovelScreenModel.setLibraryPipelineActive(false)
            }
        }
        LaunchedEffect(isAurora, auroraCurrentSection, showMangaSection, showNovelSection, novelScreenModel) {
            screenModel.setLibraryPipelineActive(true)
            if (!isAurora) {
                // H19-S4: classic renders anime only - the manga/novel pipelines fed nothing
                // here yet recomputed their full libraries on every DB/pref change while the
                // user sat on the classic screen.
                return@LaunchedEffect
            }

            if (showMangaSection && auroraCurrentSection == Section.Manga) {
                mangaScreenModel.setLibraryPipelineActive(true)
            }
            if (showNovelSection && auroraCurrentSection == Section.Novel) {
                novelScreenModel?.setLibraryPipelineActive(true)
            }
        }
        // Idle preload of the neighbour sections. Deliberately NOT keyed on auroraCurrentSection:
        // the old single effect restarted on every section change, so a swipe cancelled the
        // pending delay before it could warm anything. The neighbours then stayed on
        // isLoading = true for the whole session and every first visit to a section paid the full
        // pipeline cost (behind a spinner) under the user's finger. Only section visibility
        // restarts it, so a real idle window is finally reachable.
        LaunchedEffect(isAurora, showMangaSection, showNovelSection) {
            if (!isAurora) return@LaunchedEffect
            delay(AURORA_LIBRARY_IDLE_PRELOAD_DELAY_MS)
            if (showMangaSection) mangaScreenModel.setLibraryPipelineActive(true)
            if (showNovelSection) novelScreenModel?.setLibraryPipelineActive(true)
        }
        // G1: PreferenceMutableState registers a permanent preference collector in the screen
        // model scope per creation, and the classic-content lambdas below used to create a
        // fresh one on EVERY pager page recomposition (unbounded coroutine/listener leak).
        // Create them once per tab and hand out the cached instances.
        val animeDisplayModePref = remember(useSeparateDisplayModePerMedia) {
            screenModel.getDisplayMode(useSeparateDisplayModePerMedia)
        }
        val animeDisplayMode by animeDisplayModePref
        val mangaDisplayModePref = remember(useSeparateDisplayModePerMedia) {
            mangaScreenModel.getDisplayMode(useSeparateDisplayModePerMedia)
        }
        // H15: the novel section resolves its display mode inside NovelLibraryAuroraContent;
        // the tab needs the same value to key the retained scroll states.
        val novelDisplayModePref = remember(useSeparateDisplayModePerMedia) {
            if (useSeparateDisplayModePerMedia) {
                screenModel.libraryPreferences.novelDisplayMode()
            } else {
                screenModel.libraryPreferences.displayMode()
            }
        }
        val novelDisplayMode by novelDisplayModePref.changes()
            .collectAsStateWithLifecycle(initialValue = novelDisplayModePref.get())
        val mangaDisplayMode by mangaDisplayModePref
        val animeColumnsPortraitPref = remember {
            screenModel.getColumnsPreferenceForCurrentOrientation(false)
        }
        val animeColumnsLandscapePref = remember {
            screenModel.getColumnsPreferenceForCurrentOrientation(true)
        }
        val animeColumns by if (isLandscape) animeColumnsLandscapePref else animeColumnsPortraitPref
        val mangaColumnsPortraitPref = remember {
            mangaScreenModel.getColumnsPreferenceForCurrentOrientation(false)
        }
        val mangaColumnsLandscapePref = remember {
            mangaScreenModel.getColumnsPreferenceForCurrentOrientation(true)
        }
        val mangaColumns by if (isLandscape) mangaColumnsLandscapePref else mangaColumnsPortraitPref

        val snackbarHostState = remember { SnackbarHostState() }
        // H15: scroll positions are retained in the object-level auroraScrollPositions map -
        // they survive both page-slot disposal and navigator pushes.
        val epubImportLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.OpenMultipleDocuments(),
            onResult = { uris ->
                if (!uris.isNullOrEmpty()) {
                    val activeNovelScreenModel = novelScreenModel ?: return@rememberLauncherForActivityResult
                    scope.launchIO {
                        val (succeeded, total) = activeNovelScreenModel.importLocalBooks(uris)
                        snackbarHostState.showSnackbar(
                            context.stringResource(
                                if (succeeded > 0) {
                                    AYMR.strings.novel_library_import_result
                                } else {
                                    AYMR.strings.novel_library_import_failed
                                },
                                succeeded,
                                total,
                            ),
                            duration = SnackbarDuration.Short,
                        )
                    }
                }
            },
        )
        val folderImportLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.OpenDocumentTree(),
            onResult = { uri ->
                if (uri != null) {
                    val activeNovelScreenModel = novelScreenModel ?: return@rememberLauncherForActivityResult
                    scope.launchIO {
                        try {
                            activeNovelScreenModel.importLocalBookFolder(uri)
                            snackbarHostState.showSnackbar(
                                context.stringResource(AYMR.strings.novel_library_import_success),
                                duration = SnackbarDuration.Short,
                            )
                        } catch (e: Exception) {
                            snackbarHostState.showSnackbar(
                                context.stringResource(AYMR.strings.novel_library_import_failed),
                                duration = SnackbarDuration.Short,
                            )
                        }
                    }
                }
            },
        )
        val updatingAnimeMessage = context.stringResource(AYMR.strings.aurora_updating_anime)
        val updatingMangaMessage = context.stringResource(AYMR.strings.aurora_updating_manga)
        val updatingNovelMessage = context.stringResource(MR.strings.updating_library)
        val updateAlreadyRunningMessage = context.stringResource(MR.strings.update_already_running)
        val hideThresholdPx = with(LocalDensity.current) { 56.dp.toPx() }
        var immersiveChromeState by remember { mutableStateOf(LibraryImmersiveChromeState()) }
        // H19-S1: the widest cross-section coupling - reading this in the Content scope
        // subscribed the whole screen to every section's searchQuery/selection. derivedStateOf
        // narrows the subscription to the chrome remember/LE below.
        val forceChromeVisible by remember(animeStateHolder, mangaStateHolder, novelStateHolder) {
            derivedStateOf {
                val state = animeStateHolder.value
                val mangaState = mangaStateHolder.value
                val novelState = novelStateHolder.value
                state.searchQuery != null ||
                    mangaState.searchQuery != null ||
                    novelState.searchQuery != null ||
                    reelsSearchQuery != null ||
                    state.selectionMode ||
                    mangaState.selectionMode ||
                    novelState.selectionMode ||
                    novelPickerDialogState.showBatchDownload ||
                    novelPickerDialogState.showBatchChapterPicker ||
                    novelPickerDialogState.showTranslatedDownload ||
                    novelPickerDialogState.showTranslatedChapterPicker
            }
        }

        val immersiveScrollConnection = remember(immersiveModeEnabled, forceChromeVisible, hideThresholdPx) {
            object : NestedScrollConnection {
                override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                    if (!immersiveModeEnabled || source != NestedScrollSource.UserInput) return Offset.Zero

                    val nextState = resolveLibraryImmersiveChromeState(
                        currentState = immersiveChromeState,
                        scrollDeltaPx = -available.y,
                        enabled = immersiveModeEnabled,
                        forceVisible = forceChromeVisible,
                        hideThresholdPx = hideThresholdPx,
                    )
                    if (nextState != immersiveChromeState) {
                        immersiveChromeState = nextState
                    }

                    return Offset.Zero
                }
            }
        }

        LaunchedEffect(immersiveModeEnabled, forceChromeVisible, immersiveChromeState.isVisible) {
            if (!immersiveModeEnabled || forceChromeVisible) {
                immersiveChromeState = LibraryImmersiveChromeState()
                bottomNavVisibilityController.updateVisible(true)
            } else {
                bottomNavVisibilityController.updateVisible(immersiveChromeState.isVisible)
            }
        }

        DisposableEffect(Unit) {
            onDispose {
                bottomNavVisibilityController.updateVisible(true)
            }
        }

        val liveBlurEnabled = LocalLiveBackdropBlurEnabled.current == true
        val libraryHazeState = remember { HazeState() }

        fun showLibraryUpdateFeedback(started: Boolean, startedMessage: String) {
            if (isAurora) {
                val message = if (started) startedMessage else updateAlreadyRunningMessage
                Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                return
            }
            scope.launch {
                val message = if (started) {
                    startedMessage
                } else {
                    context.stringResource(MR.strings.update_already_running)
                }
                snackbarHostState.showSnackbar(message)
            }
        }

        // I15: startNow is suspend - the enqueue guard queries WorkManager (blocking IPC).
        val onClickRefresh: suspend (Category?) -> Boolean = { category ->
            val started = AnimeLibraryUpdateJob.startNow(context, category)
            showLibraryUpdateFeedback(started, updatingAnimeMessage)
            started
        }

        val onClickRefreshManga: suspend (Category?) -> Boolean = { category ->
            val started = MangaLibraryUpdateJob.startNow(context, category)
            showLibraryUpdateFeedback(started, updatingMangaMessage)
            started
        }
        val onClickRefreshNovel: suspend (Category?) -> Boolean = { category ->
            val started = NovelLibraryUpdateJob.startNow(context, category?.id)
            showLibraryUpdateFeedback(started, updatingNovelMessage)
            started
        }
        val onUpdateSelectedAnime: (LongArray) -> Unit = { entryIds ->
            if (entryIds.isNotEmpty()) {
                scope.launch {
                    val started = AnimeLibraryUpdateJob.startNow(context, entryIds)
                    if (started) screenModel.clearSelection()
                    showLibraryUpdateFeedback(
                        started = started,
                        startedMessage = context.pluralStringResource(
                            AYMR.plurals.updating_selected_entries,
                            entryIds.size,
                            entryIds.size,
                        ),
                    )
                }
            }
        }
        val onUpdateSelectedManga: (LongArray) -> Unit = { entryIds ->
            if (entryIds.isNotEmpty()) {
                scope.launch {
                    val started = MangaLibraryUpdateJob.startNow(context, entryIds)
                    if (started) mangaScreenModel.clearSelection()
                    showLibraryUpdateFeedback(
                        started = started,
                        startedMessage = context.pluralStringResource(
                            AYMR.plurals.updating_selected_entries,
                            entryIds.size,
                            entryIds.size,
                        ),
                    )
                }
            }
        }
        val onUpdateSelectedNovel: (LongArray) -> Unit = { entryIds ->
            if (entryIds.isNotEmpty()) {
                scope.launch {
                    val started = NovelLibraryUpdateJob.startNow(context, entryIds)
                    if (started) novelScreenModel?.clearSelection()
                    showLibraryUpdateFeedback(
                        started = started,
                        startedMessage = context.pluralStringResource(
                            AYMR.plurals.updating_selected_entries,
                            entryIds.size,
                            entryIds.size,
                        ),
                    )
                }
            }
        }

        suspend fun openEpisode(episode: Episode) {
            val playerPreferences: PlayerPreferences by injectLazy()
            val extPlayer = playerPreferences.alwaysUseExternalPlayer().get()
            MainActivity.startPlayerActivity(context, episode.animeId, episode.id, extPlayer)
        }

        val defaultTitle = stringResource(AYMR.strings.label_anime_library)
        val animeCategoryCount by remember(animeStateHolder) {
            derivedStateOf { animeStateHolder.value.categories.size }
        }
        val mangaCategoryCount by remember(mangaStateHolder) {
            derivedStateOf { mangaStateHolder.value.categories.size }
        }
        val novelCategoryCount by remember(novelStateHolder) {
            derivedStateOf { novelStateHolder.value.categories.size }
        }
        val animeCategoryIndex = coerceAuroraLibraryCategoryIndex(
            requestedIndex = screenModel.activeCategoryIndex,
            categoryCount = animeCategoryCount,
        )
        val mangaCategoryIndex = coerceAuroraLibraryCategoryIndex(
            requestedIndex = mangaScreenModel.activeCategoryIndex,
            categoryCount = mangaCategoryCount,
        )
        val novelCategoryIndex = coerceAuroraLibraryCategoryIndex(
            requestedIndex = novelScreenModel?.activeCategoryIndex ?: 0,
            categoryCount = novelCategoryCount,
        )

        LaunchedEffect(animeCategoryCount, animeCategoryIndex) {
            if (shouldSyncAuroraLibraryCategoryIndex(
                    categoryCount = animeCategoryCount,
                    currentIndex = screenModel.activeCategoryIndex,
                    targetIndex = animeCategoryIndex,
                )
            ) {
                screenModel.activeCategoryIndex = animeCategoryIndex
            }
        }
        LaunchedEffect(mangaCategoryCount, mangaCategoryIndex) {
            if (shouldSyncAuroraLibraryCategoryIndex(
                    categoryCount = mangaCategoryCount,
                    currentIndex = mangaScreenModel.activeCategoryIndex,
                    targetIndex = mangaCategoryIndex,
                )
            ) {
                mangaScreenModel.activeCategoryIndex = mangaCategoryIndex
            }
        }
        LaunchedEffect(novelCategoryCount, novelCategoryIndex) {
            val activeNovelScreenModel = novelScreenModel ?: return@LaunchedEffect
            if (shouldSyncAuroraLibraryCategoryIndex(
                    categoryCount = novelCategoryCount,
                    currentIndex = activeNovelScreenModel.activeCategoryIndex,
                    targetIndex = novelCategoryIndex,
                )
            ) {
                activeNovelScreenModel.activeCategoryIndex = novelCategoryIndex
            }
        }

        val animeTab = TabContent(
            titleRes = AYMR.strings.label_anime,
            searchEnabled = true,
            content = { contentPadding, _ ->
                val state by animeStateHolder
                // Per-section-page gate: a section that has never emitted shows its spinner INSIDE
                // the page slot, so the pager, header and category row survive the first visit.
                if (state.isLoading) {
                    return@TabContent LoadingScreen(Modifier.padding(contentPadding))
                }
                val pagerState = rememberPagerState(
                    initialPage = animeCategoryIndex,
                    pageCount = { state.categories.size },
                )
                // Sync pager → model only when the pager has settled: this cannot
                // interleave with programmatic animations and never drops a user
                // swipe performed mid-animation (the old flag-based sync could).
                LaunchedEffect(pagerState) {
                    snapshotFlow { pagerState.currentPage to pagerState.isScrollInProgress }
                        .collect { (page, scrolling) ->
                            // B3: skip transient empty-category settles (pageCount = 0 right after
                            // returning from a pushed screen) and redundant rewrites of the same page.
                            if (!scrolling && pagerState.pageCount > 0 && page != screenModel.activeCategoryIndex) {
                                screenModel.activeCategoryIndex = page
                            }
                        }
                }
                // When model changes from tap → animate pager
                LaunchedEffect(animeCategoryIndex) {
                    if (animeCategoryIndex != pagerState.currentPage) {
                        pagerState.animateScrollToPage(animeCategoryIndex)
                    }
                }
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.Top,
                    userScrollEnabled = swipeSwitchesCategories && state.categories.size > 1,
                ) { page ->
                    val items = state.getAnimelibItemsByPage(page)
                    // H15: retained per-(section, category, display mode) scroll states - the
                    // page slot dies outside the ±1 window and took the scroll position with it.
                    val scrollCategoryId = state.categories.getOrNull(page)?.id ?: -1L
                    val scrollKey = Triple(Section.Anime, scrollCategoryId, animeDisplayMode)
                    val restoredScroll = auroraScrollPositions[scrollKey]
                    val retainedListState = remember(scrollKey) {
                        LazyListState(restoredScroll?.first ?: 0, restoredScroll?.second ?: 0)
                    }
                    val retainedGridState = remember(scrollKey) {
                        LazyGridState(restoredScroll?.first ?: 0, restoredScroll?.second ?: 0)
                    }
                    DisposableEffect(scrollKey) {
                        onDispose {
                            val (index, offset) = if (animeDisplayMode == LibraryDisplayMode.List) {
                                retainedListState.firstVisibleItemIndex to
                                    retainedListState.firstVisibleItemScrollOffset
                            } else {
                                retainedGridState.firstVisibleItemIndex to
                                    retainedGridState.firstVisibleItemScrollOffset
                            }
                            auroraScrollPositions[scrollKey] = index to offset
                        }
                    }
                    AnimeLibraryAuroraContent(
                        items = items,
                        selection = state.selection,
                        selectedIds = state.selectedIds,
                        searchQuery = state.searchQuery,
                        hasActiveFilters = state.hasActiveFilters,
                        displayMode = animeDisplayMode,
                        columns = animeColumns,
                        onAnimeClicked = { navigator.push(AnimeScreen(it)) },
                        onSeriesClicked = { navigator.push(AnimeSeriesScreen(it)) },
                        onToggleSelection = screenModel::toggleSelection,
                        onToggleRangeSelection = {
                            screenModel.toggleRangeSelection(it)
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        },
                        onTogglePinned = screenModel::togglePinned,
                        onContinueWatchingClicked = { item: LibraryAnime ->
                            if (!continueActionGuard.inFlight) {
                                continueActionGuard.inFlight = true
                                scope.launchIO {
                                    try {
                                        val episode = screenModel.getNextUnseenEpisode(item.anime)
                                        if (episode != null) openEpisode(episode)
                                    } finally {
                                        continueActionGuard.inFlight = false
                                    }
                                }
                            }
                            Unit
                        }.takeIf { showContinueViewingButton },
                        onGlobalSearchClicked = {
                            navigator.push(GlobalAnimeSearchScreen(state.searchQuery ?: ""))
                        },
                        contentPadding = contentPadding,
                        libraryPreferences = screenModel.libraryPreferences,
                        listState = retainedListState,
                        gridState = retainedGridState,
                    )
                }
            },
        )
        val mangaTab = TabContent(
            titleRes = AYMR.strings.label_manga,
            searchEnabled = true,
            content = { contentPadding, _ ->
                val mangaState by mangaStateHolder
                // Per-section-page gate: a section that has never emitted shows its spinner INSIDE
                // the page slot, so the pager, header and category row survive the first visit.
                if (mangaState.isLoading) {
                    return@TabContent LoadingScreen(Modifier.padding(contentPadding))
                }
                val pagerState = rememberPagerState(
                    initialPage = mangaCategoryIndex,
                    pageCount = { mangaState.categories.size },
                )
                // Settled-page sync (see anime tab comment): race-free pager → model.
                LaunchedEffect(pagerState) {
                    snapshotFlow { pagerState.currentPage to pagerState.isScrollInProgress }
                        .collect { (page, scrolling) ->
                            // B3: skip transient empty-category settles (pageCount = 0 right after
                            // returning from a pushed screen) and redundant rewrites of the same page.
                            if (!scrolling && pagerState.pageCount > 0 &&
                                page != mangaScreenModel.activeCategoryIndex
                            ) {
                                mangaScreenModel.activeCategoryIndex = page
                            }
                        }
                }
                LaunchedEffect(mangaCategoryIndex) {
                    if (mangaCategoryIndex != pagerState.currentPage) {
                        pagerState.animateScrollToPage(mangaCategoryIndex)
                    }
                }
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.Top,
                    userScrollEnabled = swipeSwitchesCategories && mangaState.categories.size > 1,
                ) { page ->
                    val items = mangaState.getLibraryItemsByPage(page)
                    // H15: retained scroll states (see the anime section page).
                    val scrollCategoryId = mangaState.categories.getOrNull(page)?.id ?: -1L
                    val scrollKey = Triple(Section.Manga, scrollCategoryId, mangaDisplayMode)
                    val restoredScroll = auroraScrollPositions[scrollKey]
                    val retainedListState = remember(scrollKey) {
                        LazyListState(restoredScroll?.first ?: 0, restoredScroll?.second ?: 0)
                    }
                    val retainedGridState = remember(scrollKey) {
                        LazyGridState(restoredScroll?.first ?: 0, restoredScroll?.second ?: 0)
                    }
                    DisposableEffect(scrollKey) {
                        onDispose {
                            val (index, offset) = if (mangaDisplayMode == LibraryDisplayMode.List) {
                                retainedListState.firstVisibleItemIndex to
                                    retainedListState.firstVisibleItemScrollOffset
                            } else {
                                retainedGridState.firstVisibleItemIndex to
                                    retainedGridState.firstVisibleItemScrollOffset
                            }
                            auroraScrollPositions[scrollKey] = index to offset
                        }
                    }
                    MangaLibraryAuroraContent(
                        items = items,
                        selection = mangaState.selection,
                        selectedIds = mangaState.selectedIds,
                        searchQuery = mangaState.searchQuery,
                        hasActiveFilters = mangaState.hasActiveFilters,
                        displayMode = mangaDisplayMode,
                        columns = mangaColumns,
                        onMangaClicked = { navigator.push(MangaScreen(it)) },
                        onSeriesClicked = { navigator.push(MangaSeriesScreen(it)) },
                        onToggleSelection = mangaScreenModel::toggleSelection,
                        onToggleRangeSelection = {
                            mangaScreenModel.toggleRangeSelection(it)
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        },
                        onTogglePinned = mangaScreenModel::togglePinned,
                        onContinueReadingClicked = { item: LibraryManga ->
                            if (!continueActionGuard.inFlight) {
                                continueActionGuard.inFlight = true
                                scope.launchIO {
                                    try {
                                        val chapter = mangaScreenModel.getNextUnreadChapter(item.manga)
                                        if (chapter != null) {
                                            context.startActivity(
                                                ReaderActivity.newIntent(context, chapter.mangaId, chapter.id),
                                            )
                                        } else {
                                            snackbarHostState.showSnackbar(
                                                context.stringResource(MR.strings.no_next_chapter),
                                            )
                                        }
                                    } finally {
                                        continueActionGuard.inFlight = false
                                    }
                                }
                            }
                            Unit
                        }.takeIf { showContinueViewingButton },
                        onGlobalSearchClicked = {
                            navigator.push(GlobalMangaSearchScreen(mangaState.searchQuery ?: ""))
                        },
                        contentPadding = contentPadding,
                        libraryPreferences = mangaScreenModel.libraryPreferences,
                        listState = retainedListState,
                        gridState = retainedGridState,
                    )
                }
            },
        )
        val novelTab = TabContent(
            titleRes = AYMR.strings.label_novel,
            searchEnabled = true,
            content = { contentPadding, _ ->
                val activeNovelScreenModel = novelScreenModel
                    ?: return@TabContent LoadingScreen(Modifier.padding(contentPadding))
                val novelState by novelStateHolder
                // Per-section-page gate: a section that has never emitted shows its spinner INSIDE
                // the page slot, so the pager, header and category row survive the first visit.
                if (novelState.isLoading) {
                    return@TabContent LoadingScreen(Modifier.padding(contentPadding))
                }

                val pagerState = rememberPagerState(
                    initialPage = novelCategoryIndex,
                    pageCount = { novelState.categories.size },
                )
                // Settled-page sync (see anime tab comment): race-free pager → model.
                LaunchedEffect(pagerState) {
                    snapshotFlow { pagerState.currentPage to pagerState.isScrollInProgress }
                        .collect { (page, scrolling) ->
                            // B3: skip transient empty-category settles (pageCount = 0 right after
                            // returning from a pushed screen) and redundant rewrites of the same page.
                            if (!scrolling &&
                                pagerState.pageCount > 0 &&
                                page != activeNovelScreenModel.activeCategoryIndex
                            ) {
                                activeNovelScreenModel.activeCategoryIndex = page
                            }
                        }
                }
                LaunchedEffect(novelCategoryIndex) {
                    if (novelCategoryIndex != pagerState.currentPage) {
                        pagerState.animateScrollToPage(novelCategoryIndex)
                    }
                }
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.Top,
                    userScrollEnabled = swipeSwitchesCategories && novelState.categories.size > 1,
                ) { page ->
                    val items = novelState.getLibraryItemsByPage(page)
                    // H15: retained scroll states (see the anime section page).
                    val scrollCategoryId = novelState.categories.getOrNull(page)?.id ?: -1L
                    val scrollKey = Triple(Section.Novel, scrollCategoryId, novelDisplayMode)
                    val restoredScroll = auroraScrollPositions[scrollKey]
                    val retainedListState = remember(scrollKey) {
                        LazyListState(restoredScroll?.first ?: 0, restoredScroll?.second ?: 0)
                    }
                    val retainedGridState = remember(scrollKey) {
                        LazyGridState(restoredScroll?.first ?: 0, restoredScroll?.second ?: 0)
                    }
                    DisposableEffect(scrollKey) {
                        onDispose {
                            val (index, offset) = if (novelDisplayMode == LibraryDisplayMode.List) {
                                retainedListState.firstVisibleItemIndex to
                                    retainedListState.firstVisibleItemScrollOffset
                            } else {
                                retainedGridState.firstVisibleItemIndex to
                                    retainedGridState.firstVisibleItemScrollOffset
                            }
                            auroraScrollPositions[scrollKey] = index to offset
                        }
                    }
                    NovelLibraryAuroraContent(
                        items = items,
                        selection = novelState.selection,
                        selectedIds = novelState.selectedIds,
                        searchQuery = novelState.searchQuery,
                        onSearchQueryChange = activeNovelScreenModel::search,
                        onNovelClicked = { id ->
                            if (id < 0) {
                                navigator.push(NovelSeriesScreen(-id))
                            } else {
                                navigator.push(NovelScreen(id))
                            }
                        },
                        onToggleSelection = activeNovelScreenModel::toggleSelection,
                        onToggleRangeSelection = { novelItem ->
                            activeNovelScreenModel.toggleRangeSelection(novelItem)
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        },
                        onTogglePinned = activeNovelScreenModel::togglePinned,
                        contentPadding = contentPadding,
                        hasActiveFilters = novelState.hasActiveFilters,
                        onFilterClicked = activeNovelScreenModel::showSettingsDialog,
                        onRefresh = {
                            scope.launch { onClickRefreshNovel(novelState.categories.getOrNull(novelCategoryIndex)) }
                        },
                        onGlobalUpdate = { scope.launch { onClickRefreshNovel(null) } },
                        onOpenRandomEntry = {
                            scope.launch {
                                val currentCategory = novelState.categories.getOrNull(novelCategoryIndex)
                                val items = currentCategory?.let {
                                    novelState.getLibraryItemsByCategoryId(it.id)
                                }.orEmpty()
                                val randomItem = items.randomOrNull()
                                if (randomItem != null) {
                                    when (randomItem) {
                                        is NovelLibraryItem.Single ->
                                            navigator.push(NovelScreen(randomItem.libraryNovel.novel.id))
                                        is NovelLibraryItem.Series ->
                                            navigator.push(NovelSeriesScreen(randomItem.librarySeries.id))
                                    }
                                } else {
                                    snackbarHostState.showSnackbar(
                                        context.stringResource(MR.strings.information_no_entries_found),
                                    )
                                }
                            }
                        },
                        onGlobalSearchClicked = {
                            navigator.push(GlobalNovelSearchScreen(novelState.searchQuery ?: ""))
                        },
                        onContinueReadingClicked = { item: eu.kanade.presentation.library.novel.NovelLibraryItem ->
                            if (!continueActionGuard.inFlight) {
                                continueActionGuard.inFlight = true
                                scope.launch {
                                    try {
                                        val chapter = withContext(Dispatchers.IO) {
                                            activeNovelScreenModel.getNextUnreadChapter(item)
                                        }
                                        if (chapter != null) {
                                            navigator.push(NovelReaderScreen(chapter.id))
                                        } else {
                                            snackbarHostState.showSnackbar(
                                                context.stringResource(MR.strings.no_next_chapter),
                                            )
                                        }
                                    } finally {
                                        continueActionGuard.inFlight = false
                                    }
                                }
                            }
                            Unit
                        }.takeIf { showContinueViewingButton },
                        onImportEpub = {
                            epubImportLauncher.launch(
                                eu.kanade.domain.entries.novel.LocalNovelBookImport.PICKER_MIME_TYPES,
                            )
                        },
                        onImportFolder = {
                            folderImportLauncher.launch(null)
                        },
                        showInlineHeader = false,
                        libraryPreferences = activeNovelScreenModel.libraryPreferences,
                        listState = retainedListState,
                        gridState = retainedGridState,
                    )
                }
            },
        )
        val reelsTab = TabContent(
            titleRes = MR.strings.reels_albums_library_section,
            searchEnabled = true,
            content = { contentPadding, _ ->
                val scrollKey = Triple(
                    Section.Reels,
                    reelsSelectedSourceId ?: -1L,
                    LibraryDisplayMode.CompactGrid,
                )
                val restoredScroll = auroraScrollPositions[scrollKey]
                val retainedGridState = remember(scrollKey) {
                    LazyGridState(restoredScroll?.first ?: 0, restoredScroll?.second ?: 0)
                }
                DisposableEffect(scrollKey) {
                    onDispose {
                        auroraScrollPositions[scrollKey] =
                            retainedGridState.firstVisibleItemIndex to
                            retainedGridState.firstVisibleItemScrollOffset
                    }
                }
                ReelsLibraryAlbumsSection(
                    albums = reelsAlbums,
                    hasLoaded = reelsHasLoaded,
                    searchQuery = reelsSearchQuery,
                    selectedSourceId = reelsSelectedSourceId,
                    onSelectSource = {
                        reelsSelectedSourceId = it
                        retainedReelsSelectedSourceId = it
                    },
                    sort = reelsSort,
                    onSelectSort = {
                        reelsSort = it
                        retainedReelsSort = it
                    },
                    sourceNames = reelsSourceNames,
                    sourceIcons = reelsSourceIcons,
                    missingSourceIds = reelsMissingSourceIds,
                    showFilterDialog = showReelsFilterDialog,
                    onDismissFilterDialog = { showReelsFilterDialog = false },
                    onOpenAlbum = { album ->
                        navigator.push(
                            ReelsAlbumScreen(
                                sourceId = album.sourceId,
                                albumId = album.albumId,
                                albumName = album.name,
                            ),
                        )
                    },
                    onPlayAlbum = { album ->
                        navigator.push(
                            ReelsFeedScreen(
                                sourceId = album.sourceId,
                                nicheId = album.albumId,
                                nicheName = album.name,
                            ),
                        )
                    },
                    onRemoveAlbum = { album ->
                        scope.launchIO {
                            reelsAlbumRepository.delete(album.sourceId, album.albumId)
                        }
                    },
                    onCleanupMissingSources = {
                        scope.launchIO {
                            val count = reelsAlbums.count { it.sourceId in reelsMissingSourceIds }
                            reelsMissingSourceIds.forEach { sid ->
                                reelsAlbumRepository.deleteBySource(sid)
                            }
                            snackbarHostState.showSnackbar(
                                context.stringResource(MR.strings.reels_cleanup_missing_done, count),
                            )
                        }
                    },
                    onDiscoverAlbums = {
                        navigator.push(ReelsAlbumsScreen(null, ReelsAlbumsTab.Discover))
                    },
                    contentPadding = contentPadding,
                    gridState = retainedGridState,
                )
            },
        )

        val sectionTabs = listOfNotNull(
            (Section.Anime to animeTab).takeIf { showAnimeSection },
            (Section.Manga to mangaTab).takeIf { showMangaSection },
            (Section.Novel to novelTab).takeIf { showNovelSection },
            (Section.Reels to reelsTab).takeIf { showReelsSection },
        )
        val auroraSections = sectionTabs.map { it.first }
        val auroraTabs = sectionTabs.map { it.second }.toImmutableList()
        val mangaTabIndex = sectionTabs.indexOfFirst { it.first == Section.Manga }.takeIf { it >= 0 } ?: -1
        val novelTabIndex = sectionTabs.indexOfFirst { it.first == Section.Novel }.takeIf { it >= 0 } ?: -1
        val isMangaTab: (Int) -> Boolean = { index -> index == mangaTabIndex }

        LaunchedEffect(auroraPageCount, availableSections, isReelsSourcesReady, isAurora) {
            if (isAurora &&
                isReelsSourcesReady &&
                lastAuroraSection == Section.Reels &&
                Section.Reels !in availableSections
            ) {
                val fallback = resolveFallbackAuroraLibrarySection(availableSections)
                val targetPage = availableSections.indexOf(fallback).coerceIn(0, auroraPageCount - 1)
                if (auroraPagerState.currentPage != targetPage) {
                    auroraPagerState.scrollToPage(targetPage)
                }
                lastAuroraSection = fallback
                userProfilePreferences.libraryLastSection().set(fallback.name.lowercase(Locale.ROOT))
            } else if (auroraPagerState.currentPage > auroraPageCount - 1) {
                auroraPagerState.scrollToPage(auroraPageCount - 1)
            }
        }

        // H18: persist on SETTLED page - an aborted swipe used to write the section pref twice
        // (flip at 50% + spring-back).
        LaunchedEffect(
            auroraPagerState.settledPage,
            auroraPageCount,
            isAurora,
            isReelsSourcesReady,
            pendingReelsSectionRestore,
        ) {
            if (isAurora) {
                if (pendingReelsSectionRestore &&
                    !isReelsSourcesReady &&
                    auroraPagerState.settledPage == initialAuroraPage
                ) {
                    return@LaunchedEffect
                }
                if (auroraPagerState.settledPage != initialAuroraPage) {
                    pendingReelsSectionRestore = false
                }
                sectionAtPage(auroraPagerState.settledPage.coerceAtMost(auroraPageCount - 1))?.let {
                    lastAuroraSection = it
                    userProfilePreferences.libraryLastSection().set(it.name.lowercase(Locale.ROOT))
                }
            }
        }

        // Treat a section as empty only after its first library emission has arrived;
        // otherwise a faster-loading current section briefly renders the global empty
        // screen while the other sections are still loading.
        // H19-S1: derivedStateOf - these summaries read other sections' states; without the
        // wrapper every manga/novel emission invalidated the whole Content scope.
        val isAnimeLibraryEmptyState = remember(animeStateHolder) {
            derivedStateOf {
                val state = animeStateHolder.value
                state.searchQuery.isNullOrEmpty() &&
                    !state.hasActiveFilters &&
                    !state.isLoading &&
                    state.isLibraryEmpty
            }
        }
        val isAnimeLibraryEmpty by isAnimeLibraryEmptyState
        val isMangaLibraryEmptyState = remember(mangaStateHolder) {
            derivedStateOf {
                val mangaState = mangaStateHolder.value
                mangaState.searchQuery.isNullOrEmpty() &&
                    !mangaState.hasActiveFilters &&
                    !mangaState.isLoading &&
                    mangaState.isLibraryEmpty
            }
        }
        val isMangaLibraryEmpty by isMangaLibraryEmptyState
        val isNovelLibraryEmptyState = remember(showNovelSection, novelStateHolder) {
            derivedStateOf {
                val novelState = novelStateHolder.value
                novelState.searchQuery.isNullOrEmpty() &&
                    (!showNovelSection || (novelState.hasLoaded && novelState.isLibraryEmpty))
            }
        }
        val isNovelLibraryEmpty by isNovelLibraryEmptyState
        val isReelsLibraryEmptyState = remember(showReelsSection, reelsHasLoaded, reelsAlbums) {
            derivedStateOf {
                reelsSearchQuery.isNullOrEmpty() &&
                    (!showReelsSection || (reelsHasLoaded && reelsAlbums.isEmpty()))
            }
        }
        val isReelsLibraryEmpty by isReelsLibraryEmptyState
        val isSectionEmpty: (Section) -> Boolean = { section ->
            when (section) {
                Section.Anime -> isAnimeLibraryEmptyState.value
                Section.Manga -> isMangaLibraryEmptyState.value
                Section.Novel -> isNovelLibraryEmptyState.value
                Section.Reels -> isReelsLibraryEmptyState.value
            }
        }
        val isLibraryEmpty by remember(
            isAurora,
            sectionTabs,
            isAnimeLibraryEmptyState,
            isMangaLibraryEmptyState,
            isNovelLibraryEmptyState,
            isReelsLibraryEmptyState,
        ) {
            derivedStateOf {
                if (isAurora) {
                    sectionTabs.all { (section, _) -> isSectionEmpty(section) }
                } else {
                    isAnimeLibraryEmptyState.value
                }
            }
        }
        val isNovelLoadingState = remember(novelStateHolder) {
            derivedStateOf { novelStateHolder.value.isLoading }
        }
        val isSectionLoading: (Section) -> Boolean = { section ->
            when (section) {
                Section.Anime -> animeStateHolder.value.isLoading
                Section.Manga -> mangaStateHolder.value.isLoading
                Section.Novel -> isNovelLoadingState.value
                Section.Reels -> false
            }
        }
        val isLoading by remember(
            isAurora,
            auroraCurrentSection,
            sectionTabs,
            animeStateHolder,
            mangaStateHolder,
            isNovelLoadingState,
        ) {
            derivedStateOf {
                if (isAurora) {
                    auroraCurrentSection?.let(isSectionLoading)
                        ?: sectionTabs.all { (section, _) -> isSectionLoading(section) }
                } else {
                    animeStateHolder.value.isLoading
                }
            }
        }
        val auroraSearchQuery by remember(
            auroraCurrentSection,
            animeStateHolder,
            mangaStateHolder,
            novelStateHolder,
        ) {
            derivedStateOf {
                when (auroraCurrentSection) {
                    Section.Anime -> animeStateHolder.value.searchQuery
                    Section.Manga -> mangaStateHolder.value.searchQuery
                    Section.Novel -> novelStateHolder.value.searchQuery
                    Section.Reels -> reelsSearchQuery
                    null -> null
                }
            }
        }
        val onAuroraSearchQueryChange: (String?) -> Unit = { query ->
            when (auroraCurrentSection) {
                Section.Anime -> screenModel.search(query)
                Section.Manga -> mangaScreenModel.search(query)
                Section.Novel -> novelScreenModel?.search(query)
                Section.Reels -> reelsSearchQuery = query
                null -> Unit
            }
        }
        val auroraCategories by remember(
            auroraCurrentSection,
            animeStateHolder,
            mangaStateHolder,
            novelStateHolder,
        ) {
            derivedStateOf {
                when (auroraCurrentSection) {
                    Section.Anime -> animeStateHolder.value.categories
                    Section.Manga -> mangaStateHolder.value.categories
                    Section.Novel -> novelStateHolder.value.categories
                    Section.Reels -> emptyList()
                    null -> emptyList()
                }
            }
        }
        val auroraCategoryIndex by remember(
            auroraCurrentSection,
            novelScreenModel,
            animeStateHolder,
            mangaStateHolder,
            novelStateHolder,
        ) {
            derivedStateOf {
                when (auroraCurrentSection) {
                    Section.Anime -> coerceAuroraLibraryCategoryIndex(
                        requestedIndex = screenModel.activeCategoryIndex,
                        categoryCount = animeStateHolder.value.categories.size,
                    )
                    Section.Manga -> coerceAuroraLibraryCategoryIndex(
                        requestedIndex = mangaScreenModel.activeCategoryIndex,
                        categoryCount = mangaStateHolder.value.categories.size,
                    )
                    Section.Novel -> coerceAuroraLibraryCategoryIndex(
                        requestedIndex = novelScreenModel?.activeCategoryIndex ?: 0,
                        categoryCount = novelStateHolder.value.categories.size,
                    )
                    Section.Reels -> 0
                    null -> 0
                }
            }
        }
        val showAuroraCategoryTabs by remember(
            auroraCurrentSection,
            animeStateHolder,
            mangaStateHolder,
            novelStateHolder,
        ) {
            derivedStateOf {
                when (auroraCurrentSection) {
                    Section.Anime -> {
                        val state = animeStateHolder.value
                        shouldShowAuroraLibraryCategoryTabsRow(
                            section = Section.Anime,
                            categoryCount = state.categories.size,
                            showCategoryTabs = state.showCategoryTabs,
                            searchQuery = state.searchQuery,
                        )
                    }
                    Section.Manga -> {
                        val mangaState = mangaStateHolder.value
                        shouldShowAuroraLibraryCategoryTabsRow(
                            section = Section.Manga,
                            categoryCount = mangaState.categories.size,
                            showCategoryTabs = mangaState.showCategoryTabs,
                            searchQuery = mangaState.searchQuery,
                        )
                    }
                    Section.Novel -> {
                        val novelState = novelStateHolder.value
                        shouldShowAuroraLibraryCategoryTabsRow(
                            section = Section.Novel,
                            categoryCount = novelState.categories.size,
                            showCategoryTabs = novelState.showCategoryTabs,
                            searchQuery = novelState.searchQuery,
                        )
                    }
                    Section.Reels -> false
                    null -> false
                }
            }
        }
        val onAuroraCategorySelected: (Int) -> Unit = { index ->
            when (auroraCurrentSection) {
                Section.Anime -> {
                    screenModel.activeCategoryIndex = coerceAuroraLibraryCategoryIndex(
                        requestedIndex = index,
                        categoryCount = animeStateHolder.value.categories.size,
                    )
                }
                Section.Manga -> {
                    mangaScreenModel.activeCategoryIndex = coerceAuroraLibraryCategoryIndex(
                        requestedIndex = index,
                        categoryCount = mangaStateHolder.value.categories.size,
                    )
                }
                Section.Novel -> {
                    novelScreenModel?.activeCategoryIndex = coerceAuroraLibraryCategoryIndex(
                        requestedIndex = index,
                        categoryCount = novelStateHolder.value.categories.size,
                    )
                }
                Section.Reels -> Unit
                null -> Unit
            }
        }
        val onAuroraCategoryLongSelected: (Int) -> Unit = { index ->
            when (auroraCurrentSection) {
                Section.Anime -> {
                    screenModel.selectAll(
                        coerceAuroraLibraryCategoryIndex(
                            requestedIndex = index,
                            categoryCount = animeStateHolder.value.categories.size,
                        ),
                    )
                }
                Section.Manga -> {
                    mangaScreenModel.selectAll(
                        coerceAuroraLibraryCategoryIndex(
                            requestedIndex = index,
                            categoryCount = mangaStateHolder.value.categories.size,
                        ),
                    )
                }
                Section.Novel -> {
                    novelScreenModel?.selectAll(
                        coerceAuroraLibraryCategoryIndex(
                            requestedIndex = index,
                            categoryCount = novelStateHolder.value.categories.size,
                        ),
                    )
                }
                Section.Reels -> Unit
                null -> Unit
            }
        }
        val onAuroraFilterClick: () -> Unit = {
            when (auroraCurrentSection) {
                Section.Anime -> screenModel.showSettingsDialog()
                Section.Manga -> mangaScreenModel.showSettingsDialog()
                Section.Novel -> novelScreenModel?.showSettingsDialog()
                Section.Reels -> showReelsFilterDialog = true
                null -> Unit
            }
        }
        val onAuroraRefreshCurrent: () -> Unit = {
            // I15: refresh lambdas are suspend (blocking WM guard) - launch them off MAIN.
            scope.launch {
                when (auroraCurrentSection) {
                    Section.Anime -> onClickRefresh(animeStateHolder.value.categories.getOrNull(animeCategoryIndex))
                    Section.Manga -> onClickRefreshManga(
                        mangaStateHolder.value.categories.getOrNull(mangaCategoryIndex),
                    )
                    Section.Novel -> onClickRefreshNovel(
                        novelStateHolder.value.categories.getOrNull(novelCategoryIndex),
                    )
                    Section.Reels -> Unit
                    null -> Unit
                }
            }
        }
        val onAuroraRefreshGlobal: () -> Unit = {
            scope.launch {
                when (auroraCurrentSection) {
                    Section.Anime -> onClickRefresh(null)
                    Section.Manga -> onClickRefreshManga(null)
                    Section.Novel -> onClickRefreshNovel(null)
                    Section.Reels -> Unit
                    null -> Unit
                }
            }
        }
        val onAuroraOpenRandom: () -> Unit = {
            when (auroraCurrentSection) {
                Section.Anime -> {
                    scope.launch {
                        val randomItem = screenModel.getRandomAnimelibItemForCurrentCategory()
                        if (randomItem != null) {
                            if (randomItem is AnimeLibraryItem.Series) {
                                navigator.push(AnimeSeriesScreen(randomItem.librarySeries.id))
                            } else {
                                navigator.push(AnimeScreen(randomItem.libraryAnime.anime.id))
                            }
                        } else {
                            snackbarHostState.showSnackbar(
                                context.stringResource(MR.strings.information_no_entries_found),
                            )
                        }
                    }
                }
                Section.Manga -> {
                    scope.launch {
                        val randomItem = mangaScreenModel.getRandomLibraryItemForCurrentCategory()
                        if (randomItem != null) {
                            if (randomItem is MangaLibraryItem.Series) {
                                navigator.push(MangaSeriesScreen(randomItem.librarySeries.id))
                            } else {
                                navigator.push(MangaScreen(randomItem.libraryManga.manga.id))
                            }
                        } else {
                            snackbarHostState.showSnackbar(
                                context.stringResource(MR.strings.information_no_entries_found),
                            )
                        }
                    }
                }
                Section.Novel -> {
                    scope.launch {
                        val novelState = novelStateHolder.value
                        val currentCategory = novelState.categories.getOrNull(novelCategoryIndex)
                        val items = currentCategory?.let { novelState.getLibraryItemsByCategoryId(it.id) }.orEmpty()
                        val randomItem = items.randomOrNull()
                        if (randomItem != null) {
                            when (randomItem) {
                                is NovelLibraryItem.Single ->
                                    navigator.push(NovelScreen(randomItem.libraryNovel.novel.id))
                                is NovelLibraryItem.Series ->
                                    navigator.push(NovelSeriesScreen(randomItem.librarySeries.id))
                            }
                        } else {
                            snackbarHostState.showSnackbar(
                                context.stringResource(MR.strings.information_no_entries_found),
                            )
                        }
                    }
                }
                Section.Reels -> {
                    val visible = filterReelsLibraryAlbums(
                        albums = reelsAlbums,
                        selectedSourceId = reelsSelectedSourceId,
                        searchQuery = reelsSearchQuery,
                        sort = reelsSort,
                        sourceNames = reelsSourceNames,
                    )
                    val randomAlbum = visible.randomOrNull()
                    if (randomAlbum != null) {
                        navigator.push(
                            ReelsAlbumScreen(
                                sourceId = randomAlbum.sourceId,
                                albumId = randomAlbum.albumId,
                                albumName = randomAlbum.name,
                            ),
                        )
                    } else {
                        scope.launch {
                            snackbarHostState.showSnackbar(
                                context.stringResource(MR.strings.information_no_entries_found),
                            )
                        }
                    }
                }
                null -> Unit
            }
        }

        Scaffold(
            topBar = { scrollBehavior ->
                if (isAurora) return@Scaffold

                val state by animeStateHolder
                val title = state.getToolbarTitle(
                    defaultTitle = defaultTitle,
                    defaultCategoryTitle = stringResource(MR.strings.label_default),
                    page = screenModel.activeCategoryIndex,
                )
                val tabVisible = state.showCategoryTabs && state.categories.size > 1
                LibraryToolbar(
                    hasActiveFilters = state.hasActiveFilters,
                    selectedCount = state.selection.size,
                    title = title,
                    onClickUnselectAll = screenModel::clearSelection,
                    onClickSelectAll = { screenModel.selectAll(screenModel.activeCategoryIndex) },
                    onClickInvertSelection = {
                        screenModel.invertSelection(
                            screenModel.activeCategoryIndex,
                        )
                    },
                    onClickFilter = screenModel::showSettingsDialog,
                    onClickRefresh = {
                        // D-M8 (NEW-13): getOrNull - the persistent activeCategoryIndex can go
                        // stale when categories shrink; the manga-side toolbar is guarded, this
                        // anime-side sibling was not. Falls back to the global update.
                        scope.launch {
                            onClickRefresh(
                                state.categories.getOrNull(screenModel.activeCategoryIndex),
                            )
                        }
                    },
                    onClickGlobalUpdate = { scope.launch { onClickRefresh(null) } },
                    onClickOpenRandomEntry = {
                        scope.launch {
                            val randomItem = screenModel.getRandomAnimelibItemForCurrentCategory()
                            if (randomItem != null) {
                                if (randomItem is AnimeLibraryItem.Series) {
                                    navigator.push(AnimeSeriesScreen(randomItem.librarySeries.id))
                                } else {
                                    navigator.push(AnimeScreen(randomItem.libraryAnime.anime.id))
                                }
                            } else {
                                snackbarHostState.showSnackbar(
                                    context.stringResource(MR.strings.information_no_entries_found),
                                )
                            }
                        }
                    },
                    searchQuery = state.searchQuery,
                    onSearchQueryChange = screenModel::search,
                    scrollBehavior = scrollBehavior.takeIf { !tabVisible }, // For scroll overlay when no tab
                )
            },
            bottomBar = {
                val bottomBarHazeState = libraryHazeState.takeIf { isAurora && liveBlurEnabled }
                when {
                    !isAurora || auroraCurrentSection == Section.Anime || auroraCurrentSection == null -> {
                        val state by animeStateHolder
                        val bulkUpdateSelection = remember(state.selection) {
                            resolveAnimeBulkUpdateSelection(state.selection)
                        }
                        LibraryBottomActionMenu(
                            visible = state.selectionMode,
                            onChangeCategoryClicked = screenModel::openChangeCategoryDialog,
                            onTogglePinnedClicked = screenModel::setPinnedSelection,
                            isPinned = state.selection.fastAll { it.pinned },
                            onMarkAsViewedClicked = { screenModel.markSeenSelection(true) },
                            onMarkAsUnviewedClicked = { screenModel.markSeenSelection(false) },
                            onDownloadClicked = screenModel::runDownloadActionSelection
                                .takeIf {
                                    state.selection.fastAll { selected ->
                                        when (selected) {
                                            is AnimeLibraryItem.Single -> !selected.libraryAnime.anime.isLocal()
                                            is AnimeLibraryItem.Series -> selected.librarySeries.entries.fastAll {
                                                !it.anime.isLocal()
                                            }
                                        }
                                    }
                                },
                            onUpdateClicked = if (bulkUpdateSelection.hasUpdatable) {
                                { onUpdateSelectedAnime(bulkUpdateSelection.updatableIds) }
                            } else {
                                null
                            },
                            updatableCount = bulkUpdateSelection.updatableCount,
                            skippedLocalCount = bulkUpdateSelection.skippedLocalCount,
                            onMigrateClicked = {
                                val selectedAnimeIds = state.selection
                                    .flatMap { selected ->
                                        when (selected) {
                                            is AnimeLibraryItem.Single -> listOf(selected.libraryAnime.id)
                                            is AnimeLibraryItem.Series -> selected.librarySeries.entries.map { it.id }
                                        }
                                    }
                                    .distinct()
                                screenModel.clearSelection()
                                if (selectedAnimeIds.isNotEmpty()) {
                                    navigator.push(AnimeMigrationConfigScreen(selectedAnimeIds))
                                }
                            }.takeIf {
                                state.selection.isNotEmpty()
                            },
                            onSeriesClicked = { screenModel.openAddToSeries() },
                            onDeleteClicked = screenModel::openDeleteAnimeDialog,
                            isManga = false,
                            useAuroraGlass = isAurora,
                            hazeState = bottomBarHazeState,
                        )
                    }
                    auroraCurrentSection == Section.Manga -> {
                        val mangaState by mangaStateHolder
                        val bulkUpdateSelection = remember(mangaState.selection) {
                            resolveMangaBulkUpdateSelection(mangaState.selection)
                        }
                        LibraryBottomActionMenu(
                            visible = mangaState.selectionMode,
                            onChangeCategoryClicked = mangaScreenModel::openChangeCategoryDialog,
                            onTogglePinnedClicked = mangaScreenModel::setPinnedSelection,
                            isPinned = mangaState.selection.fastAll { it.pinned },
                            onMarkAsViewedClicked = { mangaScreenModel.markReadSelection(true) },
                            onMarkAsUnviewedClicked = { mangaScreenModel.markReadSelection(false) },
                            onDownloadClicked = mangaScreenModel::runDownloadActionSelection
                                .takeIf {
                                    mangaState.selection.fastAll { selected ->
                                        when (selected) {
                                            is MangaLibraryItem.Single -> !selected.libraryManga.manga.isLocal()
                                            is MangaLibraryItem.Series -> selected.librarySeries.entries.fastAll {
                                                !it.manga.isLocal()
                                            }
                                        }
                                    }
                                },
                            onUpdateClicked = if (bulkUpdateSelection.hasUpdatable) {
                                { onUpdateSelectedManga(bulkUpdateSelection.updatableIds) }
                            } else {
                                null
                            },
                            updatableCount = bulkUpdateSelection.updatableCount,
                            skippedLocalCount = bulkUpdateSelection.skippedLocalCount,
                            onMigrateClicked = {
                                val selectionIds = mangaState.selection
                                    .flatMap { selected ->
                                        when (selected) {
                                            is MangaLibraryItem.Single -> listOf(selected.libraryManga.id)
                                            is MangaLibraryItem.Series -> selected.librarySeries.entries.map { it.id }
                                        }
                                    }
                                    .distinct()
                                mangaScreenModel.clearSelection()
                                if (selectionIds.isNotEmpty()) {
                                    navigator.push(MigrationConfigScreen(selectionIds))
                                }
                            },
                            onSeriesClicked = { mangaScreenModel.openAddToSeries() },
                            onDeleteClicked = mangaScreenModel::openDeleteMangaDialog,
                            isManga = true,
                            useAuroraGlass = isAurora,
                            hazeState = bottomBarHazeState,
                        )
                    }
                    auroraCurrentSection == Section.Novel -> {
                        val novelState by novelStateHolder
                        val bulkUpdateSelection = remember(novelState.selection) {
                            resolveNovelBulkUpdateSelection(novelState.selection)
                        }
                        val hasDownloadableSelection = novelState.selection.any { !it.isLocal() }
                        LibraryBottomActionMenu(
                            visible = novelState.selectionMode,
                            onChangeCategoryClicked = { novelScreenModel?.openChangeCategoryDialog() },
                            onTogglePinnedClicked = { pinned ->
                                novelScreenModel?.setPinnedSelection(pinned)
                            },
                            isPinned = novelState.selection.fastAll { it.pinned },
                            onMarkAsViewedClicked = { novelScreenModel?.markReadSelection(true) },
                            onMarkAsUnviewedClicked = { novelScreenModel?.markReadSelection(false) },
                            onDownloadClicked = null,
                            onOpenDownloadDialog = if (hasDownloadableSelection) {
                                { novelPickerDialogState.showBatchDownload = true }
                            } else {
                                null
                            },
                            onUpdateClicked = if (bulkUpdateSelection.hasUpdatable) {
                                { onUpdateSelectedNovel(bulkUpdateSelection.updatableIds) }
                            } else {
                                null
                            },
                            updatableCount = bulkUpdateSelection.updatableCount,
                            skippedLocalCount = bulkUpdateSelection.skippedLocalCount,
                            onMigrateClicked = {
                                val selectionIds = novelState.selection
                                    .flatMap { selected ->
                                        when (selected) {
                                            is NovelLibraryItem.Single -> listOf(selected.id)
                                            is NovelLibraryItem.Series -> selected.librarySeries.entries.map { it.id }
                                        }
                                    }
                                    .distinct()
                                novelScreenModel?.clearSelection()
                                if (selectionIds.isNotEmpty()) {
                                    navigator.push(NovelMigrationConfigScreen(selectionIds))
                                }
                            }.takeIf { novelState.selection.isNotEmpty() },
                            onTranslatedDownloadClicked = if (hasDownloadableSelection && isNovelTranslatorEnabled) {
                                { novelPickerDialogState.showTranslatedDownload = true }
                            } else {
                                null
                            },
                            onSeriesClicked = { novelScreenModel?.openAddToSeries() },
                            onDeleteClicked = { novelScreenModel?.openDeleteNovelsDialog() },
                            isManga = true,
                            useAuroraGlass = isAurora,
                            hazeState = bottomBarHazeState,
                        )
                    }
                }
            },
            snackbarHost = {
                // The Aurora bottom nav is a floating glass pill drawn over tab
                // content; lift snackbars above it or they render underneath.
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier
                        .navigationBarsPadding()
                        .padding(bottom = 80.dp),
                )
            },
        ) { contentPadding ->
            when {
                // Aurora gates loading per SECTION PAGE (see the content lambdas below): a
                // full-screen spinner here replaced the whole TabbedScreenAurora, and because
                // auroraCurrentSection follows PagerState.currentPage - which flips before a
                // swipe gesture ends - the first visit to any section tore the pager down
                // mid-drag, killed the gesture and flashed background -> spinner -> content.
                // Warm sections never take that path, which is why only the first visit flickered.
                shouldShowAuroraLibraryFullScreenLoading(isAurora, isLoading) ->
                    LoadingScreen(Modifier.padding(contentPadding))
                isLibraryEmpty -> {
                    val handler = LocalUriHandler.current
                    EmptyScreen(
                        stringRes = MR.strings.information_empty_library,
                        modifier = Modifier.padding(contentPadding),
                        actions = persistentListOf(
                            EmptyScreenAction(
                                stringRes = MR.strings.getting_started_guide,
                                icon = Icons.AutoMirrored.Outlined.HelpOutline,
                                onClick = { handler.openUri(GETTING_STARTED_URL) },
                            ),
                        ),
                    )
                }
                else -> {
                    if (isAurora) {
                        TabbedScreenAurora(
                            modifier = (
                                if (immersiveModeEnabled) {
                                    Modifier.nestedScroll(immersiveScrollConnection)
                                } else {
                                    Modifier
                                }
                                ).then(
                                if (liveBlurEnabled) {
                                    Modifier.hazeSource(libraryHazeState)
                                } else {
                                    Modifier
                                },
                            ),
                            titleRes = null,
                            tabs = auroraTabs,
                            state = auroraPagerState,
                            isMangaTab = isMangaTab,
                            showCompactHeader = true,
                            showTabs = false,
                            instantTabSwitching = false,
                            extraHeaderContent = {
                                val activeSelectionHeader = when (auroraCurrentSection) {
                                    Section.Anime -> {
                                        val s = animeStateHolder.value
                                        val activeCat = s.categories.getOrNull(animeCategoryIndex)
                                        val catItems = activeCat?.let {
                                            s.getAnimelibItemsByCategoryId(it.id)
                                        }.orEmpty()
                                        val selInCat = catItems.count { it.id in s.selectedIds }
                                        AuroraLibrarySelectionHeaderState(
                                            selectionCount = s.selection.size,
                                            selectedInCurrentCategoryCount = selInCat,
                                            currentCategoryTotalCount = catItems.size,
                                            currentCategoryName = activeCat?.visualName,
                                        )
                                    }
                                    Section.Manga -> {
                                        val s = mangaStateHolder.value
                                        val activeCat = s.categories.getOrNull(mangaCategoryIndex)
                                        val catItems = activeCat?.let { s.getLibraryItemsByCategoryId(it.id) }
                                            ?.filterIsInstance<MangaLibraryItem.Single>()
                                            .orEmpty()
                                        val selInCat = catItems.count { it.id in s.selectedIds }
                                        AuroraLibrarySelectionHeaderState(
                                            selectionCount = s.selection.size,
                                            selectedInCurrentCategoryCount = selInCat,
                                            currentCategoryTotalCount = catItems.size,
                                            currentCategoryName = activeCat?.visualName,
                                        )
                                    }
                                    Section.Novel -> {
                                        val s = novelStateHolder.value
                                        val activeCat = s.categories.getOrNull(novelCategoryIndex)
                                        val catItems = if (activeCat == null) {
                                            s.items
                                        } else {
                                            s.getLibraryItemsByCategoryId(activeCat.id).orEmpty()
                                        }
                                        val selInCat = catItems.count { it.id in s.selectedIds }
                                        AuroraLibrarySelectionHeaderState(
                                            selectionCount = s.selection.size,
                                            selectedInCurrentCategoryCount = selInCat,
                                            currentCategoryTotalCount = catItems.size,
                                            currentCategoryName = activeCat?.visualName,
                                        )
                                    }
                                    Section.Reels, null -> AuroraLibrarySelectionHeaderState()
                                }
                                AuroraLibraryPinnedHeader(
                                    title = stringResource(AYMR.strings.label_titles),
                                    tabs = auroraTabs,
                                    // H18-refined: currentPage keeps the pill highlight in sync
                                    // with the sliding posters (settledPage lagged them).
                                    selectedSectionIndex = auroraPagerState.currentPage.coerceIn(
                                        0,
                                        (auroraTabs.size - 1).coerceAtLeast(0),
                                    ),
                                    onSectionSelected = { index ->
                                        if (index in auroraTabs.indices && auroraPagerState.currentPage != index) {
                                            scope.launch { auroraPagerState.animateScrollToPage(index) }
                                        }
                                    },
                                    searchQuery = auroraSearchQuery,
                                    onSearchQueryChange = onAuroraSearchQueryChange,
                                    onFilterClick = onAuroraFilterClick,
                                    hasActiveFilters = when (auroraCurrentSection) {
                                        Section.Anime -> animeStateHolder.value.hasActiveFilters
                                        Section.Manga -> mangaStateHolder.value.hasActiveFilters
                                        Section.Novel -> novelStateHolder.value.hasActiveFilters
                                        Section.Reels, null -> false
                                    },
                                    topChromeVisible = immersiveChromeState.isVisible ||
                                        activeSelectionHeader.selectionCount > 0,
                                    onRefreshCurrent = onAuroraRefreshCurrent,
                                    onRefreshGlobal = onAuroraRefreshGlobal,
                                    onOpenRandomEntry = onAuroraOpenRandom,
                                    includeRefresh = auroraCurrentSection != Section.Reels,
                                    onImportEpub = if (shouldShowLibraryBookImport(auroraCurrentSection)) {
                                        {
                                            epubImportLauncher.launch(
                                                eu.kanade.domain.entries.novel.LocalNovelBookImport.PICKER_MIME_TYPES,
                                            )
                                        }
                                    } else {
                                        null
                                    },
                                    onImportFolder = if (shouldShowLibraryBookImport(auroraCurrentSection)) {
                                        {
                                            folderImportLauncher.launch(null)
                                        }
                                    } else {
                                        null
                                    },
                                    categories = auroraCategories,
                                    selectedCategoryIndex = auroraCategoryIndex,
                                    showCategories = showAuroraCategoryTabs,
                                    onCategorySelected = onAuroraCategorySelected,
                                    onCategoryLongSelected = onAuroraCategoryLongSelected,
                                    getCountForCategory = { category ->
                                        when (auroraCurrentSection) {
                                            Section.Anime -> animeStateHolder.value.getAnimeCountForCategory(category)
                                            Section.Manga -> mangaStateHolder.value.getMangaCountForCategory(category)
                                            Section.Novel -> novelStateHolder.value.getNovelCountForCategory(category)
                                            Section.Reels, null -> null
                                        }
                                    },
                                    formatCountForCategory = { count ->
                                        formatAuroraLibraryCategoryBadgeCount(
                                            count = count,
                                            showFullCount = showFullCategoryNumberOfItems,
                                            groupDigits = groupCategoryNumberOfItems,
                                        )
                                    },
                                    selectionHeader = activeSelectionHeader,
                                    onClearSelection = {
                                        when (auroraCurrentSection) {
                                            Section.Anime -> screenModel.clearSelection()
                                            Section.Manga -> mangaScreenModel.clearSelection()
                                            Section.Novel -> novelScreenModel?.clearSelection()
                                            Section.Reels, null -> Unit
                                        }
                                    },
                                    onToggleSelectAllInCategory = {
                                        val allSelected = activeSelectionHeader.allInCurrentCategorySelected
                                        when (auroraCurrentSection) {
                                            Section.Anime -> {
                                                if (allSelected) {
                                                    screenModel.deselectAll(animeCategoryIndex)
                                                } else {
                                                    screenModel.selectAll(animeCategoryIndex)
                                                }
                                            }
                                            Section.Manga -> {
                                                if (allSelected) {
                                                    mangaScreenModel.deselectAll(mangaCategoryIndex)
                                                } else {
                                                    mangaScreenModel.selectAll(mangaCategoryIndex)
                                                }
                                            }
                                            Section.Novel -> {
                                                if (allSelected) {
                                                    novelScreenModel?.deselectAll(novelCategoryIndex)
                                                } else {
                                                    novelScreenModel?.selectAll(novelCategoryIndex)
                                                }
                                            }
                                            Section.Reels, null -> Unit
                                        }
                                    },
                                    onInvertSelectionInCategory = {
                                        when (auroraCurrentSection) {
                                            Section.Anime -> screenModel.invertSelection(animeCategoryIndex)
                                            Section.Manga -> mangaScreenModel.invertSelection(mangaCategoryIndex)
                                            Section.Novel -> novelScreenModel?.invertSelection(novelCategoryIndex)
                                            Section.Reels, null -> Unit
                                        }
                                    },
                                )
                            },
                            disablePagerScroll = swipeSwitchesCategories,
                        )
                    } else {
                        val state by animeStateHolder
                        AnimeLibraryContent(
                            categories = state.categories,
                            searchQuery = state.searchQuery,
                            selection = state.selection,
                            contentPadding = contentPadding,
                            currentPage = { screenModel.activeCategoryIndex },
                            hasActiveFilters = state.hasActiveFilters,
                            showPageTabs = state.showCategoryTabs || !state.searchQuery.isNullOrEmpty(),
                            onChangeCurrentPage = { screenModel.activeCategoryIndex = it },
                            onCategoryLongSelected = screenModel::selectAll,
                            onAnimeClicked = { navigator.push(AnimeScreen(it)) },
                            onSeriesClicked = { navigator.push(AnimeSeriesScreen(it)) },
                            onContinueWatchingClicked = { it: LibraryAnime ->
                                // D7: single-flight guard - a double tap used to launch two players.
                                if (!continueActionGuard.inFlight) {
                                    continueActionGuard.inFlight = true
                                    scope.launchIO {
                                        try {
                                            val episode = screenModel.getNextUnseenEpisode(it.anime)
                                            if (episode != null) openEpisode(episode)
                                        } finally {
                                            continueActionGuard.inFlight = false
                                        }
                                    }
                                }
                                Unit
                            }.takeIf { state.showAnimeContinueButton },
                            onToggleSelection = screenModel::toggleSelection,
                            onToggleRangeSelection = {
                                screenModel.toggleRangeSelection(it)
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            },
                            onTogglePinned = screenModel::togglePinned,
                            onRefresh = onClickRefresh,
                            onGlobalSearchClicked = {
                                navigator.push(
                                    GlobalAnimeSearchScreen(screenModel.state.value.searchQuery ?: ""),
                                )
                            },
                            getNumberOfAnimeForCategory = { state.getAnimeCountForCategory(it) },
                            getDisplayMode = { animeDisplayModePref },
                            getColumnsForOrientation = { landscape ->
                                if (landscape) animeColumnsLandscapePref else animeColumnsPortraitPref
                            },
                        ) { state.getAnimelibItemsByPage(it) }
                    }
                }
            }
        }

        val onDismissRequest = screenModel::closeDialog
        val animeDialog by remember(animeStateHolder) {
            derivedStateOf { animeStateHolder.value.dialog }
        }
        when (val dialog = animeDialog) {
            is AnimeLibraryScreenModel.Dialog.SettingsSheet -> {
                val categories = animeStateHolder.value.categories
                val category = categories.getOrNull(screenModel.activeCategoryIndex)
                    ?: categories.firstOrNull()
                AnimeLibrarySettingsDialog(
                    onDismissRequest = onDismissRequest,
                    screenModel = settingsScreenModel,
                    libraryScreenModel = screenModel,
                    category = category,
                )
            }
            is AnimeLibraryScreenModel.Dialog.ChangeCategory -> {
                ChangeCategoryDialog(
                    initialSelection = dialog.initialSelection,
                    onDismissRequest = onDismissRequest,
                    onEditCategories = {
                        screenModel.clearSelection()
                        navigator.push(CategoriesTab)
                    },
                    onConfirm = { include, exclude ->
                        screenModel.clearSelection()
                        screenModel.setAnimeCategories(dialog.anime, include, exclude)
                    },
                )
            }
            is AnimeLibraryScreenModel.Dialog.DeleteAnime -> {
                DeleteLibraryEntryDialog(
                    containsLocalEntry = dialog.anime.any(Anime::isLocal),
                    onDismissRequest = onDismissRequest,
                    onConfirm = { deleteAnime, deleteEpisode ->
                        screenModel.removeAnimes(dialog.anime, deleteAnime, deleteEpisode, dialog.seriesIds)
                        screenModel.clearSelection()
                    },
                    entryType = DeleteLibraryEntryType.Anime,
                )
            }
            AnimeLibraryScreenModel.Dialog.CreateSeries -> {
                AnimeCreateSeriesDialog(
                    onDismissRequest = onDismissRequest,
                    onCreate = screenModel::createSeries,
                )
            }
            is AnimeLibraryScreenModel.Dialog.AddToSeries -> {
                AnimeAddToSeriesDialog(
                    onDismissRequest = onDismissRequest,
                    series = dialog.series,
                    onSelect = screenModel::addSelectionToSeries,
                    onCreateSeries = screenModel::openCreateSeries,
                )
            }
            null -> {}
        }

        val onDismissMangaRequest = mangaScreenModel::closeDialog
        val mangaDialog by remember(mangaStateHolder) {
            derivedStateOf { mangaStateHolder.value.dialog }
        }
        when (val dialog = mangaDialog) {
            is MangaLibraryScreenModel.Dialog.SettingsSheet -> {
                val categories = mangaStateHolder.value.categories
                val category = categories.getOrNull(mangaScreenModel.activeCategoryIndex)
                    ?: categories.firstOrNull()
                MangaLibrarySettingsDialog(
                    onDismissRequest = onDismissMangaRequest,
                    screenModel = mangaSettingsScreenModel,
                    libraryScreenModel = mangaScreenModel,
                    category = category,
                )
            }
            is MangaLibraryScreenModel.Dialog.ChangeCategory -> {
                ChangeCategoryDialog(
                    initialSelection = dialog.initialSelection,
                    onDismissRequest = onDismissMangaRequest,
                    onEditCategories = {
                        mangaScreenModel.clearSelection()
                        navigator.push(CategoriesTab)
                        CategoriesTab.showMangaCategory()
                    },
                    onConfirm = { include, exclude ->
                        mangaScreenModel.clearSelection()
                        mangaScreenModel.setMangaCategories(dialog.manga, include, exclude)
                    },
                )
            }
            is MangaLibraryScreenModel.Dialog.DeleteManga -> {
                DeleteLibraryEntryDialog(
                    containsLocalEntry = dialog.manga.any(Manga::isLocal),
                    onDismissRequest = onDismissMangaRequest,
                    onConfirm = { deleteManga, deleteChapter ->
                        mangaScreenModel.removeMangas(dialog.manga, deleteManga, deleteChapter, dialog.seriesIds)
                        mangaScreenModel.clearSelection()
                    },
                    entryType = DeleteLibraryEntryType.Manga,
                )
            }
            MangaLibraryScreenModel.Dialog.CreateSeries -> {
                CreateSeriesDialog(
                    onDismissRequest = onDismissMangaRequest,
                    onCreate = mangaScreenModel::createSeries,
                )
            }
            is MangaLibraryScreenModel.Dialog.AddToSeries -> {
                MangaAddToSeriesDialog(
                    onDismissRequest = onDismissMangaRequest,
                    series = dialog.series,
                    onSelect = mangaScreenModel::addSelectionToSeries,
                    onCreateSeries = mangaScreenModel::openCreateSeries,
                )
            }
            null -> {}
        }

        val novelDialog by remember(novelStateHolder) {
            derivedStateOf { novelStateHolder.value.dialog }
        }
        novelScreenModel?.let { activeNovelScreenModel ->
            when (val dialog = novelDialog) {
                NovelLibraryScreenModel.Dialog.Settings -> {
                    NovelLibrarySettingsDialog(
                        onDismissRequest = activeNovelScreenModel::closeDialog,
                        screenModel = activeNovelScreenModel,
                    )
                }
                is NovelLibraryScreenModel.Dialog.ChangeCategory -> {
                    ChangeCategoryDialog(
                        initialSelection = dialog.initialSelection,
                        onDismissRequest = activeNovelScreenModel::closeDialog,
                        onEditCategories = {
                            activeNovelScreenModel.clearSelection()
                            navigator.push(CategoriesTab)
                            CategoriesTab.showNovelCategory()
                        },
                        onConfirm = { include, exclude ->
                            activeNovelScreenModel.clearSelection()
                            activeNovelScreenModel.updateNovelCategories(dialog.novels, include, exclude)
                        },
                    )
                }
                is NovelLibraryScreenModel.Dialog.DeleteNovels -> {
                    DeleteLibraryEntryDialog(
                        // H1: was hardcoded false - imported local EPUB/FB2 novels always offered
                        // the "delete downloaded" checkbox the other two sections suppress for
                        // local entries; the copy was manga-flavored (isManga = true).
                        containsLocalEntry = dialog.novels.any { it.isLocal() },
                        onDismissRequest = activeNovelScreenModel::closeDialog,
                        onConfirm = { deleteFromLibrary, deleteChapters ->
                            activeNovelScreenModel.removeNovels(
                                dialog.novels,
                                deleteFromLibrary,
                                deleteChapters,
                                dialog.seriesIds,
                            )
                            activeNovelScreenModel.clearSelection()
                        },
                        entryType = DeleteLibraryEntryType.Novel,
                    )
                }
                NovelLibraryScreenModel.Dialog.CreateSeries -> {
                    CreateSeriesDialog(
                        onDismissRequest = activeNovelScreenModel::closeDialog,
                        onCreate = activeNovelScreenModel::createSeries,
                    )
                }
                is NovelLibraryScreenModel.Dialog.AddToSeries -> {
                    AddToSeriesDialog(
                        onDismissRequest = activeNovelScreenModel::closeDialog,
                        series = dialog.series,
                        onSelect = activeNovelScreenModel::addSelectionToSeries,
                        onCreateSeries = activeNovelScreenModel::openCreateSeries,
                    )
                }
                null -> {}
            }
        }

        // H19-S2: the four novel picker dialog trees moved into their own composable - their
        // flag reads/writes no longer subscribe (or invalidate) the whole Content scope.
        if (novelScreenModel != null) {
            NovelPickerDialogs(
                novelScreenModel = novelScreenModel,
                dialogs = novelPickerDialogState,
                snackbarHostState = snackbarHostState,
            )
        }

        // H19-S1: cross-section reads wrapped - the BackHandler below is the only consumer and
        // it now subscribes through the derived values instead of the Content scope.
        val hasAnimeSearchQuery by remember(animeStateHolder) {
            derivedStateOf { animeStateHolder.value.searchQuery != null }
        }
        val hasMangaSearchQuery by remember(mangaStateHolder) {
            derivedStateOf { mangaStateHolder.value.searchQuery != null }
        }
        val hasNovelSearchQuery by remember(novelStateHolder) {
            derivedStateOf { novelStateHolder.value.searchQuery != null }
        }
        val currentSection = if (isAurora) auroraCurrentSection else Section.Anime
        val currentSelectionMode by remember(
            isAurora,
            currentSection,
            animeStateHolder,
            mangaStateHolder,
            novelStateHolder,
        ) {
            derivedStateOf {
                resolveAuroraLibrarySelectionMode(
                    isAurora = isAurora,
                    section = currentSection,
                    animeSelectionMode = animeStateHolder.value.selectionMode,
                    mangaSelectionMode = mangaStateHolder.value.selectionMode,
                    novelSelectionMode = novelStateHolder.value.selectionMode,
                )
            }
        }

        // Q8/D6: leaving a section clears its selection - a hidden multi-select used to survive
        // section switches: the bottom nav reappeared and back exited the library while bulk
        // actions were still armed in the other section. Keyed on the SETTLED page so an
        // aborted swipe clears nothing.
        val settledSection = if (isAurora) {
            sectionAtPage(auroraPagerState.settledPage.coerceAtMost(auroraPageCount - 1))
        } else {
            null
        }
        var previousSettledSection by remember { mutableStateOf(settledSection) }
        LaunchedEffect(settledSection) {
            val previous = previousSettledSection
            previousSettledSection = settledSection
            if (previous == null || previous == settledSection) return@LaunchedEffect
            when (previous) {
                Section.Anime -> if (screenModel.state.value.selectionMode) screenModel.clearSelection()
                Section.Manga -> if (mangaScreenModel.state.value.selectionMode) mangaScreenModel.clearSelection()
                Section.Novel -> {
                    val novelModel = novelScreenModel
                    if (novelModel != null && novelModel.state.value.selectionMode) novelModel.clearSelection()
                }
                Section.Reels -> Unit
            }
        }

        // Q10: back acts on the CURRENT section only. The old fallback branches cleared other
        // sections' invisible searches, eating a back press with no visible effect; the C1
        // route-intent makes cross-section invisible queries unreachable anyway.
        val currentSectionHasSearch = when (currentSection) {
            Section.Anime -> hasAnimeSearchQuery
            Section.Manga -> hasMangaSearchQuery
            Section.Novel -> hasNovelSearchQuery
            Section.Reels -> reelsSearchQuery != null
            null -> false
        }
        BackHandler(enabled = currentSelectionMode || currentSectionHasSearch) {
            when {
                currentSelectionMode -> {
                    when (currentSection) {
                        Section.Anime -> screenModel.clearSelection()
                        Section.Manga -> mangaScreenModel.clearSelection()
                        Section.Novel -> novelScreenModel?.clearSelection()
                        Section.Reels, null -> Unit
                    }
                }
                else -> {
                    when (currentSection) {
                        Section.Anime -> screenModel.search(null)
                        Section.Manga -> mangaScreenModel.search(null)
                        Section.Novel -> novelScreenModel?.search(null)
                        Section.Reels -> reelsSearchQuery = null
                        null -> Unit
                    }
                }
            }
        }

        // H19-S1: keyed on the CURRENT section's dialog only - anime/manga dialogs used to
        // re-run this effect (re-posting showBottomNav) while another section was visible.
        val currentSectionDialog: Any? by remember(
            currentSection,
            animeStateHolder,
            mangaStateHolder,
            novelStateHolder,
        ) {
            derivedStateOf {
                when (currentSection) {
                    Section.Anime -> animeStateHolder.value.dialog
                    Section.Manga -> mangaStateHolder.value.dialog
                    Section.Novel -> novelStateHolder.value.dialog
                    Section.Reels, null -> null
                }
            }
        }
        LaunchedEffect(currentSelectionMode, currentSectionDialog, currentSection, isAurora) {
            HomeScreen.showBottomNav(!currentSelectionMode)
        }

        LaunchedEffect(isLoading) {
            if (!isLoading) {
                (context as? MainActivity)?.ready = true
            }
        }

        // C7: read the routing inputs through rememberUpdatedState - the LaunchedEffect(Unit)
        // closure would otherwise capture first-composition values (stale section indices).
        val currentIsAurora by rememberUpdatedState(isAurora)
        val currentSectionTabs by rememberUpdatedState(sectionTabs)
        val currentAuroraPageCount by rememberUpdatedState(auroraPageCount)
        LaunchedEffect(Unit) {
            routeIntent.collect { intent ->
                intent ?: return@collect
                // Stale emission: superseded while an earlier apply was in flight - the newer
                // value gets its own emission.
                if (routeIntent.value !== intent) return@collect
                applyThenConsume(routeIntent, intent) { applied ->
                    val targetSection = applied.section
                    if (targetSection != null && currentIsAurora) {
                        val targetPage = currentSectionTabs.indexOfFirst { it.first == targetSection }
                        if (targetPage in 0 until currentAuroraPageCount) {
                            if (auroraPagerState.currentPage != targetPage) {
                                auroraPagerState.scrollToPage(targetPage)
                            }
                            // Persist the routed section immediately: in the SHORTCUT_MANGA flow
                            // the library is covered by the MangaScreen push right after routing
                            // and the composition can die before the settled-page effect (H18)
                            // runs - the restore path reads lastAuroraSection.
                            lastAuroraSection = targetSection
                            userProfilePreferences.libraryLastSection()
                                .set(targetSection.name.lowercase(Locale.ROOT))
                        }
                    }

                    val query = applied.query
                    if (query != null) {
                        when (targetSection) {
                            Section.Anime -> screenModel.search(query)
                            Section.Manga -> mangaScreenModel.search(query)
                            Section.Novel -> novelScreenModel?.search(query)
                            Section.Reels -> reelsSearchQuery = query
                            null -> Unit
                        }
                    }

                    if (applied.openSettings) {
                        // C4: reselect used to always open the ANIME settings sheet even while a
                        // Manga/Novel section was visible; resolve the section actually on screen.
                        val visibleSection = if (currentIsAurora) {
                            resolveAuroraLibrarySection(
                                currentSectionTabs.map { it.first },
                                auroraPagerState.settledPage,
                            )
                        } else {
                            Section.Anime
                        }
                        when (visibleSection) {
                            Section.Anime -> screenModel.showSettingsDialog()
                            Section.Manga -> mangaScreenModel.showSettingsDialog()
                            Section.Novel -> novelScreenModel?.showSettingsDialog()
                            Section.Reels -> showReelsFilterDialog = true
                            null -> screenModel.showSettingsDialog()
                        }
                    }
                }
            }
        }
    }

    /**
     * One-shot routing intent (C1/C5/C6): section switch + search query + settings request,
     * applied atomically by the collector in [Content]. Replaces the rendezvous/buffered channel
     * zoo whose sends were silently lost when the tab was not composed (rendezvous with no
     * receiver), raced each other (section and query traveled separate channels), or applied
     * twice (pendingNovelSearchQuery + direct search). The StateFlow keeps at most one pending
     * intent (last wins); the collector applies it first and only then consumes it
     * ([applyThenConsume]) so an intent can not be swallowed by a composition killed mid-apply.
     */
    private data class LibraryRouteIntent(
        val section: Section? = null,
        val query: String? = null,
        val openSettings: Boolean = false,
    )

    private val routeIntent = MutableStateFlow<LibraryRouteIntent?>(null)

    // For invoking search from other screens
    suspend fun search(query: String) {
        routeIntent.value = LibraryRouteIntent(section = Section.Anime, query = query)
    }

    suspend fun searchManga(query: String) {
        routeIntent.value = LibraryRouteIntent(section = Section.Manga, query = query)
    }

    suspend fun searchNovel(query: String) {
        routeIntent.value = LibraryRouteIntent(section = Section.Novel, query = query)
    }

    suspend fun requestSection(section: Section) {
        routeIntent.value = LibraryRouteIntent(section = section)
    }

    suspend fun showNovelSection() = requestSection(Section.Novel)
    suspend fun showMangaSection() = requestSection(Section.Manga)

    // For opening settings sheet in LibraryController (onReselect)
    private suspend fun requestOpenSettingsSheet() {
        routeIntent.value = LibraryRouteIntent(openSettings = true)
    }
}

/**
 * Apply-then-consume for the one-shot AnimeLibraryTab.LibraryRouteIntent (fix for the lost
 * "switch to the Manga section" route in the SHORTCUT_MANGA flow: back from the manga page
 * landed on the stale Anime section because the intent was already consumed). The previous
 * consume-first CAS let a composition killed mid-apply (the push covers the library in the
 * same turn) swallow the intent permanently. Cancelling [apply] mid-flight leaves the intent
 * pending for the next composition; an intent superseded during the apply survives because the
 * CAS expects exactly the applied instance. Re-applying after a cancelled partial apply is
 * idempotent (same page scroll, same query, same settings sheet). Contract pinned by
 * LibraryRouteIntentConsumptionTest.
 */
internal suspend fun <T> applyThenConsume(
    pendingIntents: MutableStateFlow<T?>,
    intent: T,
    apply: suspend (T) -> Unit,
) {
    apply(intent)
    pendingIntents.compareAndSet(intent, null)
}

// H19-S2: holder for the D7 single-flight continue guard - shared by all three section
// lambdas and the classic branch; plain field, no composition subscription.
private class ContinueActionGuard {
    var inFlight = false
}

// H19-S2: snapshot-state holder for the novel batch/translated picker dialogs - writes from
// section lambdas and reads inside NovelPickerDialogs stay scoped to their own readers
// instead of invalidating the whole library Content scope.
private class NovelPickerDialogState {
    var showBatchDownload by mutableStateOf(false)
    var showBatchChapterPicker by mutableStateOf(false)
    var batchPickerChapters by mutableStateOf<List<DomainNovelChapter>>(emptyList())
    var showTranslatedDownload by mutableStateOf(false)
    var showTranslatedChapterPicker by mutableStateOf(false)
    var translatedPickerFormat by mutableStateOf(NovelTranslatedDownloadFormat.TXT)
    var translatedPickerChapters by mutableStateOf<List<DomainNovelChapter>>(emptyList())
}

@Composable
private fun NovelPickerDialogs(
    novelScreenModel: NovelLibraryScreenModel,
    dialogs: NovelPickerDialogState,
    snackbarHostState: SnackbarHostState,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    if (dialogs.showBatchDownload) {
        NovelBatchDownloadDialog(
            onDismissRequest = { dialogs.showBatchDownload = false },
            onSelectChapters = {
                scope.launch {
                    val candidates = novelScreenModel.getSingleSelectionDownloadCandidates(
                        onlyNotDownloaded = true,
                    )
                    if (candidates.isEmpty()) {
                        snackbarHostState.showSnackbar(
                            message = context.stringResource(AYMR.strings.novel_download_no_available),
                            duration = SnackbarDuration.Short,
                        )
                        return@launch
                    }
                    dialogs.batchPickerChapters = candidates
                    dialogs.showBatchDownload = false
                    dialogs.showBatchChapterPicker = true
                }
            },
            onActionSelected = { action, amount ->
                scope.launch {
                    val added = novelScreenModel.runDownloadActionSelection(action, amount)
                    val message = if (added > 0) {
                        context.stringResource(AYMR.strings.novel_download_queue_started_count, added)
                    } else {
                        context.stringResource(AYMR.strings.novel_download_no_available)
                    }
                    snackbarHostState.showSnackbar(
                        message = message,
                        duration = SnackbarDuration.Short,
                    )
                }
                dialogs.showBatchDownload = false
            },
        )
    }

    if (dialogs.showBatchChapterPicker) {
        NovelDownloadChapterPickerDialog(
            title = context.stringResource(AYMR.strings.novel_download_select_chapters_title),
            chapters = dialogs.batchPickerChapters,
            onDismissRequest = { dialogs.showBatchChapterPicker = false },
            onConfirm = { chapterIds ->
                scope.launch {
                    val added = novelScreenModel.runDownloadForSingleSelectionChapterIds(chapterIds)
                    val message = if (added > 0) {
                        context.stringResource(AYMR.strings.novel_download_queue_started_count, added)
                    } else {
                        context.stringResource(AYMR.strings.novel_download_no_available)
                    }
                    snackbarHostState.showSnackbar(
                        message = message,
                        duration = SnackbarDuration.Short,
                    )
                }
                dialogs.showBatchChapterPicker = false
            },
        )
    }

    if (dialogs.showTranslatedDownload) {
        NovelTranslatedDownloadDialog(
            onDismissRequest = { dialogs.showTranslatedDownload = false },
            onSelectChapters = { format ->
                scope.launch {
                    dialogs.translatedPickerFormat = format
                    val candidates = novelScreenModel.getSingleSelectionTranslatedCandidates(
                        format = format,
                        onlyNotDownloaded = true,
                    )
                    if (candidates.isEmpty()) {
                        snackbarHostState.showSnackbar(
                            message = context.stringResource(AYMR.strings.novel_translated_download_no_available),
                            duration = SnackbarDuration.Short,
                        )
                        return@launch
                    }
                    dialogs.translatedPickerChapters = candidates
                    dialogs.showTranslatedDownload = false
                    dialogs.showTranslatedChapterPicker = true
                }
            },
            onActionSelected = { action, amount, format ->
                scope.launch {
                    val added = novelScreenModel.runTranslatedDownloadActionSelection(
                        action = action,
                        amount = amount,
                        format = format,
                    )
                    val message = if (added > 0) {
                        context.stringResource(AYMR.strings.novel_download_queue_started_count, added)
                    } else {
                        context.stringResource(AYMR.strings.novel_translated_download_no_available)
                    }
                    snackbarHostState.showSnackbar(
                        message = message,
                        duration = SnackbarDuration.Short,
                    )
                }
                dialogs.showTranslatedDownload = false
            },
        )
    }

    if (dialogs.showTranslatedChapterPicker) {
        NovelDownloadChapterPickerDialog(
            title = context.stringResource(AYMR.strings.novel_translated_download_select_title),
            chapters = dialogs.translatedPickerChapters,
            onDismissRequest = { dialogs.showTranslatedChapterPicker = false },
            onConfirm = { chapterIds ->
                scope.launch {
                    val added = novelScreenModel.runTranslatedDownloadForSingleSelectionChapterIds(
                        chapterIds = chapterIds,
                        format = dialogs.translatedPickerFormat,
                    )
                    val message = if (added > 0) {
                        context.stringResource(AYMR.strings.novel_download_queue_started_count, added)
                    } else {
                        context.stringResource(AYMR.strings.novel_translated_download_no_available)
                    }
                    snackbarHostState.showSnackbar(
                        message = message,
                        duration = SnackbarDuration.Short,
                    )
                }
                dialogs.showTranslatedChapterPicker = false
            },
        )
    }
}

internal data class AuroraLibrarySelectionHeaderState(
    val selectionCount: Int = 0,
    val selectedInCurrentCategoryCount: Int = 0,
    val currentCategoryTotalCount: Int = 0,
    val currentCategoryName: String? = null,
) {
    val isSelectionMode: Boolean get() = selectionCount > 0
    val allInCurrentCategorySelected: Boolean
        get() = currentCategoryTotalCount > 0 && selectedInCurrentCategoryCount >= currentCategoryTotalCount
}

@Composable
private fun AuroraLibraryPinnedHeader(
    title: String,
    tabs: List<TabContent>,
    selectedSectionIndex: Int,
    onSectionSelected: (Int) -> Unit,
    searchQuery: String?,
    onSearchQueryChange: (String?) -> Unit,
    onFilterClick: () -> Unit,
    hasActiveFilters: Boolean = false,
    topChromeVisible: Boolean,
    onRefreshCurrent: () -> Unit,
    onRefreshGlobal: () -> Unit,
    onOpenRandomEntry: () -> Unit,
    onImportEpub: (() -> Unit)?,
    onImportFolder: (() -> Unit)?,
    includeRefresh: Boolean = true,
    categories: List<Category>,
    selectedCategoryIndex: Int,
    showCategories: Boolean,
    onCategorySelected: (Int) -> Unit,
    onCategoryLongSelected: ((Int) -> Unit)? = null,
    getCountForCategory: (Category) -> Int?,
    formatCountForCategory: (Int) -> String,
    selectionHeader: AuroraLibrarySelectionHeaderState = AuroraLibrarySelectionHeaderState(),
    onClearSelection: () -> Unit = {},
    onToggleSelectAllInCategory: () -> Unit = {},
    onInvertSelectionInCategory: () -> Unit = {},
) {
    val colors = AuroraTheme.colors
    val appHaptics = LocalAppHaptics.current
    var isSearchExpanded by remember(selectedSectionIndex) { mutableStateOf(searchQuery != null) }
    var previousSearchQuery by remember(selectedSectionIndex) { mutableStateOf(searchQuery) }
    val isSearchActive = !selectionHeader.isSelectionMode && shouldShowAuroraSearchField(
        isSearchExpanded = isSearchExpanded,
        searchQuery = searchQuery,
    )
    var showMenu by remember { mutableStateOf(false) }

    LaunchedEffect(searchQuery, selectedSectionIndex) {
        when {
            previousSearchQuery == null && searchQuery != null -> isSearchExpanded = true
            previousSearchQuery != null && searchQuery == null -> isSearchExpanded = false
        }
        previousSearchQuery = searchQuery
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        AnimatedVisibility(
            visible = topChromeVisible,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically(),
        ) {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (selectionHeader.isSelectionMode) {
                        val homeHazeState = eu.kanade.tachiyomi.ui.home.LocalHomeHazeState.current
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            eu.kanade.presentation.more.settings.AuroraTopBarIconButton(
                                onClick = onClearSelection,
                                icon = Icons.Filled.Close,
                                contentDescription = stringResource(MR.strings.action_cancel),
                                hazeState = homeHazeState,
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(
                                        AYMR.strings.library_selection_count,
                                        selectionHeader.selectionCount,
                                    ),
                                    color = colors.textPrimary,
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                val categoryName = selectionHeader.currentCategoryName
                                if (selectionHeader.currentCategoryTotalCount > 0 && !categoryName.isNullOrBlank()) {
                                    Text(
                                        text = stringResource(
                                            AYMR.strings.library_selection_category_progress,
                                            categoryName,
                                            selectionHeader.selectedInCurrentCategoryCount,
                                            selectionHeader.currentCategoryTotalCount,
                                        ),
                                        color = colors.textSecondary,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            val allSelected = selectionHeader.allInCurrentCategorySelected
                            val pillBackground = when {
                                colors.isEInk && allSelected -> colors.textPrimary
                                colors.isEInk -> colors.surface
                                allSelected -> colors.accent.copy(alpha = if (colors.isDark) 0.22f else 0.14f)
                                else -> colors.cardBackground
                            }
                            val pillBorderColor = when {
                                colors.isEInk -> colors.textPrimary
                                allSelected -> colors.accent.copy(alpha = 0.56f)
                                else -> colors.divider
                            }
                            val pillContentColor = when {
                                colors.isEInk && allSelected -> colors.background
                                colors.isEInk -> colors.textPrimary
                                allSelected -> colors.accent
                                else -> colors.textPrimary
                            }
                            Row(
                                modifier = Modifier
                                    .height(44.dp)
                                    .clip(CircleShape)
                                    .background(pillBackground, CircleShape)
                                    .border(BorderStroke(1.dp, pillBorderColor), CircleShape)
                                    .clickable {
                                        appHaptics.tap()
                                        onToggleSelectAllInCategory()
                                    }
                                    .padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Icon(
                                    imageVector = if (allSelected) {
                                        Icons.Outlined.RemoveDone
                                    } else {
                                        Icons.Outlined.SelectAll
                                    },
                                    contentDescription = stringResource(MR.strings.action_select_all),
                                    tint = pillContentColor,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = stringResource(
                                        if (allSelected) {
                                            AYMR.strings.library_selection_clear_short
                                        } else {
                                            AYMR.strings.library_selection_all_short
                                        },
                                    ),
                                    color = pillContentColor,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                )
                            }

                            eu.kanade.presentation.more.settings.AuroraTopBarIconButton(
                                onClick = onInvertSelectionInCategory,
                                icon = Icons.Outlined.FlipToBack,
                                contentDescription = stringResource(MR.strings.action_select_inverse),
                                hazeState = homeHazeState,
                            )
                        }
                    } else if (isSearchActive) {
                        TextField(
                            value = searchQuery.orEmpty(),
                            onValueChange = { onSearchQueryChange(it.ifBlank { null }) },
                            placeholder = {
                                Text(
                                    text = stringResource(MR.strings.action_search),
                                    color = colors.textSecondary,
                                )
                            },
                            singleLine = true,
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.Search,
                                    contentDescription = null,
                                    tint = colors.textSecondary,
                                )
                            },
                            trailingIcon = {
                                IconButton(
                                    onClick = {
                                        appHaptics.tap()
                                        isSearchExpanded = false
                                        onSearchQueryChange(null)
                                    },
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = null,
                                        tint = colors.textSecondary,
                                    )
                                }
                            },
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = colors.cardBackground,
                                unfocusedContainerColor = colors.cardBackground,
                                focusedTextColor = colors.textPrimary,
                                unfocusedTextColor = colors.textPrimary,
                                focusedIndicatorColor = Color.Transparent,
                                unfocusedIndicatorColor = Color.Transparent,
                            ),
                            shape = RoundedCornerShape(22.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .showSoftKeyboard(true),
                        )
                    } else {
                        Text(
                            text = title,
                            color = colors.textPrimary,
                            fontSize = 22.sp,
                            fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                        )

                        val homeHazeState = eu.kanade.tachiyomi.ui.home.LocalHomeHazeState.current
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            eu.kanade.presentation.more.settings.AuroraTopBarIconButton(
                                onClick = {
                                    isSearchExpanded = true
                                },
                                icon = Icons.Filled.Search,
                                contentDescription = stringResource(MR.strings.action_search),
                                hazeState = homeHazeState,
                            )
                            eu.kanade.presentation.more.settings.AuroraTopBarIconButton(
                                onClick = onFilterClick,
                                icon = Icons.Filled.FilterList,
                                contentDescription = null,
                                isActive = hasActiveFilters,
                                hazeState = homeHazeState,
                            )
                            androidx.compose.foundation.layout.Box {
                                eu.kanade.presentation.more.settings.AuroraTopBarIconButton(
                                    onClick = {
                                        showMenu = true
                                    },
                                    icon = Icons.Filled.MoreVert,
                                    contentDescription = null,
                                    hazeState = homeHazeState,
                                )
                                AuroraEntryDropdownMenu(
                                    expanded = showMenu,
                                    onDismissRequest = { showMenu = false },
                                ) {
                                    auroraLibraryPinnedHeaderMenuItems(
                                        includeImportEpub = onImportEpub != null,
                                        includeImportFolder = onImportFolder != null,
                                        includeRefresh = includeRefresh,
                                    ).forEach { item ->
                                        AuroraEntryDropdownMenuItem(
                                            text = when (item) {
                                                AuroraLibraryPinnedHeaderMenuItem.RefreshCurrent ->
                                                    stringResource(MR.strings.action_update_library)
                                                AuroraLibraryPinnedHeaderMenuItem.RefreshGlobal ->
                                                    stringResource(MR.strings.pref_category_library_update)
                                                AuroraLibraryPinnedHeaderMenuItem.OpenRandomEntry ->
                                                    stringResource(MR.strings.action_open_random_manga)
                                                AuroraLibraryPinnedHeaderMenuItem.ImportEpub ->
                                                    stringResource(AYMR.strings.novel_library_import_epub)
                                                AuroraLibraryPinnedHeaderMenuItem.ImportFolder ->
                                                    stringResource(AYMR.strings.novel_library_import_folder)
                                            },
                                            leadingIcon = when (item) {
                                                AuroraLibraryPinnedHeaderMenuItem.RefreshCurrent,
                                                AuroraLibraryPinnedHeaderMenuItem.RefreshGlobal,
                                                -> Icons.Filled.Refresh
                                                AuroraLibraryPinnedHeaderMenuItem.OpenRandomEntry -> {
                                                    Icons.Filled.Shuffle
                                                }
                                                AuroraLibraryPinnedHeaderMenuItem.ImportEpub -> {
                                                    Icons.Filled.Add
                                                }
                                                AuroraLibraryPinnedHeaderMenuItem.ImportFolder -> {
                                                    Icons.Filled.Add
                                                }
                                            },
                                            onClick = {
                                                when (item) {
                                                    AuroraLibraryPinnedHeaderMenuItem.RefreshCurrent -> {
                                                        onRefreshCurrent()
                                                    }
                                                    AuroraLibraryPinnedHeaderMenuItem.RefreshGlobal -> {
                                                        onRefreshGlobal()
                                                    }
                                                    AuroraLibraryPinnedHeaderMenuItem.OpenRandomEntry -> {
                                                        onOpenRandomEntry()
                                                    }
                                                    AuroraLibraryPinnedHeaderMenuItem.ImportEpub -> {
                                                        onImportEpub?.invoke()
                                                    }
                                                    AuroraLibraryPinnedHeaderMenuItem.ImportFolder -> {
                                                        onImportFolder?.invoke()
                                                    }
                                                }
                                                showMenu = false
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (tabs.size > 1 && !selectionHeader.isSelectionMode) {
                    Spacer(modifier = Modifier.height(12.dp))
                    AuroraTabRow(
                        tabs = tabs.toImmutableList(),
                        selectedIndex = selectedSectionIndex,
                        onTabSelected = onSectionSelected,
                        scrollable = false,
                        horizontalPadding = 0.dp,
                    )
                }
            }
        }

        if (showCategories && categories.isNotEmpty()) {
            Spacer(modifier = Modifier.height(8.dp))
            AuroraLibraryCategoryTabs(
                categories = categories,
                selectedIndex = selectedCategoryIndex,
                onCategorySelected = onCategorySelected,
                onCategoryLongSelected = onCategoryLongSelected,
                getCountForCategory = getCountForCategory,
                formatCountForCategory = formatCountForCategory,
            )
        }
    }
}

internal enum class AuroraLibraryPinnedHeaderMenuItem {
    RefreshCurrent,
    RefreshGlobal,
    OpenRandomEntry,
    ImportEpub,
    ImportFolder,
}

internal fun auroraLibraryPinnedHeaderMenuItems(
    includeImportEpub: Boolean,
    includeImportFolder: Boolean,
    includeRefresh: Boolean = true,
): List<AuroraLibraryPinnedHeaderMenuItem> {
    return buildList {
        if (includeRefresh) {
            add(AuroraLibraryPinnedHeaderMenuItem.RefreshCurrent)
            add(AuroraLibraryPinnedHeaderMenuItem.RefreshGlobal)
        }
        add(AuroraLibraryPinnedHeaderMenuItem.OpenRandomEntry)
        if (includeImportEpub) {
            add(AuroraLibraryPinnedHeaderMenuItem.ImportEpub)
        }
        if (includeImportFolder) {
            add(AuroraLibraryPinnedHeaderMenuItem.ImportFolder)
        }
    }
}

/** Import book is a local-novel action; never expose it on anime/manga library sections. */
internal fun shouldShowLibraryBookImport(section: AnimeLibraryTab.Section?): Boolean {
    return section == AnimeLibraryTab.Section.Novel
}

@Composable
private fun AuroraLibraryCategoryTabs(
    categories: List<Category>,
    selectedIndex: Int,
    onCategorySelected: (Int) -> Unit,
    onCategoryLongSelected: ((Int) -> Unit)? = null,
    getCountForCategory: (Category) -> Int?,
    formatCountForCategory: (Int) -> String,
) {
    val colors = AuroraTheme.colors
    val appHaptics = LocalAppHaptics.current
    val coercedSelected = coerceAuroraLibraryCategoryIndex(selectedIndex, categories.size)
    val rowShape = CircleShape
    val tabShape = CircleShape
    val isLightTheme = !colors.isDark && !colors.isEInk
    val rowContainerColor = remember(colors) { resolveAuroraLibraryCategoryTabRowContainerColor(colors) }
    val selectedTabBrush = remember(colors) { resolveAuroraLibraryCategorySelectedTabBrush(colors) }
    val selectedTabBorderColor = remember(colors) { resolveAuroraTabSelectionBorderColor(colors) }
    val menuBorderBrush = remember(colors) { auroraMenuRimLightBrush(colors) }

    val scrollState = rememberScrollState()
    val tabWidths = remember(categories) { mutableMapOf<Int, Int>() }
    var containerWidthPx by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current

    // NOT keyed on `categories`: this row is shared by every library section, and the maps are
    // re-measured in the same layout pass that composes the new section's tabs. Keying them on the
    // list re-created them empty on every section switch, so the indicator targets fell back to
    // 0f and the pill visibly collapsed into the left corner before flying back out.
    val animTabWidths = remember { mutableStateMapOf<Int, Float>() }
    val animTabHeights = remember { mutableStateMapOf<Int, Float>() }
    val animTabPositionsX = remember { mutableStateMapOf<Int, Float>() }
    val animTabPositionsY = remember { mutableStateMapOf<Int, Float>() }

    val activeWidth = animTabWidths[coercedSelected] ?: 0f
    val activeHeight = animTabHeights[coercedSelected] ?: 0f
    val activeX = animTabPositionsX[coercedSelected] ?: 0f
    val activeY = animTabPositionsY[coercedSelected] ?: 0f
    // Only meaningful once the selected tab has been laid out at least once; before that the
    // targets above are all 0f and drawing would animate the pill into the row origin.
    val selectionMeasured = activeWidth > 0f && activeHeight > 0f

    val activeLeft = activeX
    val activeRight = activeX + activeWidth

    // Asymmetric spring stretch (variant A): sticky leading/trailing for whole travel.
    val (leftSpring, rightSpring) = rememberAsymmetricTabEdgeSprings(coercedSelected)
    val bodySpring = remember {
        auroraTabEdgeSpring(AURORA_TAB_LEADING_STIFFNESS)
    }

    val animatedLeft by animateFloatAsState(
        targetValue = activeLeft,
        animationSpec = leftSpring,
        label = "tabLeft",
    )
    val animatedRight by animateFloatAsState(
        targetValue = activeRight,
        animationSpec = rightSpring,
        label = "tabRight",
    )
    val animatedHeight by animateFloatAsState(
        targetValue = activeHeight,
        animationSpec = bodySpring,
        label = "tabHeight",
    )
    val animatedY by animateFloatAsState(
        targetValue = activeY,
        animationSpec = bodySpring,
        label = "tabY",
    )

    // Auto-scroll to center the selected category (except first two which stay at start).
    // Keys: selection change, categories change, or container laid out (first time / resize).
    LaunchedEffect(coercedSelected, categories.size, containerWidthPx) {
        if (containerWidthPx <= 0) return@LaunchedEffect

        if (coercedSelected <= 1) {
            if (scrollState.value != 0) {
                scrollState.animateScrollTo(0, animationSpec = tween(durationMillis = 350))
            }
            return@LaunchedEffect
        }

        val spacingPx = with(density) { 6.dp.toPx() }
        val leftPaddingPx = with(density) { 6.dp.toPx() }
        val tabContentWidth = tabWidths[coercedSelected] ?: 0
        if (tabContentWidth == 0) return@LaunchedEffect

        // tabWidths from onGloballyPositioned measure content only (no padding).
        // Each tab occupies contentWidth + 14dp left + 14dp right (= 28dp total).
        val tabPaddingTotalPx = with(density) { 14.dp.toPx() * 2 }
        val accumulatedWidth = (0 until coercedSelected).sumOf {
            (tabWidths[it] ?: 0) + tabPaddingTotalPx.toInt()
        }
        val currentTabFullWidth = tabContentWidth + tabPaddingTotalPx.toInt()
        val numSpacers = coercedSelected

        val tabCenter =
            leftPaddingPx + accumulatedWidth + numSpacers * spacingPx + currentTabFullWidth / 2f
        val targetScroll =
            (tabCenter - containerWidthPx / 2f).coerceAtLeast(0f).toInt()

        if (scrollState.value != targetScroll) {
            scrollState.animateScrollTo(targetScroll, animationSpec = tween(durationMillis = 350))
        }
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (isLightTheme) {
                    Modifier
                        .shadow(
                            elevation = 16.dp,
                            shape = rowShape,
                        )
                        .background(
                            brush = Brush.verticalGradient(
                                listOf(
                                    Color.White.copy(alpha = 0.70f),
                                    Color.White.copy(alpha = 0.60f),
                                ),
                            ),
                            shape = rowShape,
                        )
                } else {
                    Modifier
                },
            ),
        shape = rowShape,
        colors = CardDefaults.cardColors(
            containerColor = if (isLightTheme) Color.Transparent else rowContainerColor,
        ),
        border = if (colors.isDark || colors.isEInk) {
            BorderStroke(0.75.dp, menuBorderBrush)
        } else {
            null
        },
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .onSizeChanged { containerWidthPx = it.width }
                .horizontalScroll(scrollState)
                .padding(6.dp)
                .drawBehind {
                    if (selectionMeasured &&
                        animatedRight > animatedLeft &&
                        animatedHeight > 0f &&
                        colors.eInkProfile != EInkProfile.MONOCHROME
                    ) {
                        val minWidth = minOf(activeWidth, animatedHeight)
                        val drawWidth = (animatedRight - animatedLeft).coerceAtLeast(minWidth)
                        val drawX = if (animatedRight - animatedLeft < minWidth) {
                            animatedLeft - (minWidth - (animatedRight - animatedLeft)) / 2f
                        } else {
                            animatedLeft
                        }

                        val radiusPx = (animatedHeight / 2f) *
                            resolveAsymmetricTabStretchRadiusFactor(drawWidth, activeWidth.coerceAtLeast(1f))
                        drawRoundRect(
                            brush = selectedTabBrush,
                            topLeft = Offset(drawX, animatedY),
                            size = Size(drawWidth, animatedHeight),
                            cornerRadius = CornerRadius(radiusPx, radiusPx),
                        )
                        drawRoundRect(
                            color = selectedTabBorderColor,
                            topLeft = Offset(drawX, animatedY),
                            size = Size(drawWidth, animatedHeight),
                            cornerRadius = CornerRadius(radiusPx, radiusPx),
                            style = Stroke(width = 1.dp.toPx()),
                        )
                    }
                },
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            categories.forEachIndexed { index, category ->
                val isSelected = index == coercedSelected
                val badgeCount = getCountForCategory(category)
                val tabColors = auroraLibraryCategoryTabColors(
                    isSelected = isSelected,
                    eInkProfile = colors.eInkProfile,
                    accent = colors.accent,
                    accentVariant = colors.accentVariant,
                    textPrimary = colors.textPrimary,
                    textSecondary = colors.textSecondary,
                    textOnAccent = colors.textOnAccent,
                    background = colors.background,
                )

                key(category.id) {
                    Row(
                        modifier = Modifier
                            .clip(tabShape)
                            .background(
                                brush = if (colors.eInkProfile == EInkProfile.MONOCHROME) {
                                    Brush.linearGradient(
                                        colors = listOf(tabColors.tabBackground, tabColors.tabBackground),
                                    )
                                } else {
                                    Brush.linearGradient(
                                        colors = listOf(Color.Transparent, Color.Transparent),
                                    )
                                },
                                shape = tabShape,
                            )
                            .then(
                                if (colors.eInkProfile == EInkProfile.MONOCHROME && isSelected) {
                                    Modifier.border(1.dp, selectedTabBorderColor, tabShape)
                                } else {
                                    Modifier
                                },
                            )
                            .combinedClickable(
                                onClick = {
                                    appHaptics.tap()
                                    onCategorySelected(index)
                                },
                                onLongClick = if (onCategoryLongSelected != null) {
                                    {
                                        appHaptics.tap()
                                        onCategoryLongSelected(index)
                                    }
                                } else {
                                    null
                                },
                            )
                            .onGloballyPositioned { coordinates ->
                                animTabWidths[index] = coordinates.size.width.toFloat()
                                animTabHeights[index] = coordinates.size.height.toFloat()
                                val pos = coordinates.positionInParent()
                                animTabPositionsX[index] = pos.x
                                animTabPositionsY[index] = pos.y
                            }
                            .padding(horizontal = 14.dp, vertical = 9.dp)
                            .onGloballyPositioned { coordinates ->
                                tabWidths[index] = coordinates.size.width
                            },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = category.visualName,
                            color = tabColors.tabTextColor,
                            fontSize = 13.sp,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )

                        if (badgeCount != null) {
                            Box(
                                modifier = Modifier
                                    .defaultMinSize(minWidth = 18.dp, minHeight = 18.dp)
                                    .background(
                                        color = tabColors.badgeBackground,
                                        shape = CircleShape,
                                    )
                                    .padding(horizontal = 5.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = formatCountForCategory(badgeCount),
                                    color = tabColors.badgeTextColor,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

internal fun resolveAuroraLibrarySection(
    sections: List<AnimeLibraryTab.Section>,
    page: Int,
): AnimeLibraryTab.Section? {
    return sections.getOrNull(page)
}

internal fun resolveAuroraLibrarySelectionMode(
    isAurora: Boolean,
    section: AnimeLibraryTab.Section?,
    animeSelectionMode: Boolean,
    mangaSelectionMode: Boolean,
    novelSelectionMode: Boolean,
): Boolean {
    if (!isAurora) return animeSelectionMode
    return when (section) {
        AnimeLibraryTab.Section.Anime -> animeSelectionMode
        AnimeLibraryTab.Section.Manga -> mangaSelectionMode
        AnimeLibraryTab.Section.Novel -> novelSelectionMode
        AnimeLibraryTab.Section.Reels, null -> false
    }
}

/**
 * Where the "section is still loading" spinner belongs.
 *
 * Classic (non-Aurora) mode has a single section, so a full-screen spinner above the content is
 * correct and cheap. Aurora composes one pager page per section and tracks the current section by
 * [androidx.compose.foundation.pager.PagerState.currentPage] - a value that flips while a swipe is
 * still in flight. Gating the WHOLE [eu.kanade.presentation.components.TabbedScreenAurora] on it
 * therefore tore down the pager, header and background mid-gesture on the first visit to any
 * section (background -> spinner -> content flash, gesture killed). The Aurora spinner is rendered
 * inside the section page instead, so the surrounding chrome survives the first visit.
 */
internal fun shouldShowAuroraLibraryFullScreenLoading(
    isAurora: Boolean,
    isCurrentSectionLoading: Boolean,
): Boolean {
    return !isAurora && isCurrentSectionLoading
}

internal fun shouldShowAuroraLibraryCategoryTabs(section: AnimeLibraryTab.Section?): Boolean {
    return section == AnimeLibraryTab.Section.Anime ||
        section == AnimeLibraryTab.Section.Manga ||
        section == AnimeLibraryTab.Section.Novel
}

internal fun shouldShowAuroraLibraryCategoryTabsRow(
    section: AnimeLibraryTab.Section?,
    categoryCount: Int,
    showCategoryTabs: Boolean,
    searchQuery: String?,
): Boolean {
    if (!shouldShowAuroraLibraryCategoryTabs(section)) return false
    if (categoryCount <= 1) return false
    return showCategoryTabs || !searchQuery.isNullOrEmpty()
}

internal fun shouldShowAuroraSearchField(
    isSearchExpanded: Boolean,
    searchQuery: String?,
): Boolean {
    return isSearchExpanded || searchQuery != null
}

internal fun coerceAuroraLibraryCategoryIndex(requestedIndex: Int, categoryCount: Int): Int {
    if (categoryCount <= 0) return 0
    return requestedIndex.coerceIn(0, categoryCount - 1)
}

/**
 * Pure colour computation for a single Aurora library category tab + its count badge.
 *
 * Goals:
 *  - Selected tab carries a clear accent presence in BOTH themes (so the selection is obvious in
 *    dark mode, where it used to fall back to a flat translucent-white pill with no accent).
 *  - Unselected badges stay available as category counts, but use a quieter accent surface so they
 *    do not compete with the selected category.
 *  - Monochrome e-ink avoids translucent accent blends and relies on flat, high-contrast fills.
 */
internal data class AuroraLibraryCategoryTabColors(
    val tabBackground: Color,
    val badgeBackground: Color,
    val tabTextColor: Color,
    val badgeTextColor: Color,
)

internal fun resolveAuroraLibraryCategoryTabRowContainerColor(
    colors: eu.kanade.presentation.theme.AuroraColors,
): Color {
    return resolveAuroraTabContainerColor(colors)
}

internal fun resolveAuroraLibraryCategorySelectedTabBrush(colors: eu.kanade.presentation.theme.AuroraColors): Brush {
    return Brush.linearGradient(
        colors = when (colors.eInkProfile) {
            EInkProfile.MONOCHROME -> listOf(colors.accentVariant, colors.accentVariant)
            EInkProfile.COLOR,
            EInkProfile.OFF,
            -> listOf(
                if (colors.isDark) {
                    lerp(colors.accent, Color.White, 0.18f).copy(alpha = 0.32f)
                } else {
                    colors.accent.copy(alpha = 0.20f)
                },
                if (colors.isDark) {
                    colors.accent.copy(alpha = 0.18f)
                } else {
                    Color.White.copy(alpha = 0.40f)
                },
            )
        },
        start = Offset.Zero,
        end = Offset(0f, 240f),
    )
}

internal fun auroraLibraryCategoryTabColors(
    isSelected: Boolean,
    eInkProfile: EInkProfile,
    accent: Color,
    accentVariant: Color,
    textPrimary: Color,
    textSecondary: Color,
    textOnAccent: Color,
    background: Color,
): AuroraLibraryCategoryTabColors {
    val tabBackground = when {
        eInkProfile == EInkProfile.MONOCHROME && isSelected -> accentVariant
        eInkProfile == EInkProfile.MONOCHROME -> Color.White
        else -> Color.Transparent
    }
    val badgeBackground = when {
        eInkProfile == EInkProfile.MONOCHROME && isSelected -> background
        eInkProfile == EInkProfile.MONOCHROME -> accentVariant
        isSelected -> accent
        else -> accent.copy(alpha = 0.56f)
    }
    val tabTextColor = when {
        eInkProfile == EInkProfile.MONOCHROME && isSelected -> textOnAccent
        eInkProfile == EInkProfile.MONOCHROME -> textPrimary
        isSelected -> textPrimary
        else -> textSecondary
    }
    val badgeTextColor = when {
        eInkProfile == EInkProfile.MONOCHROME -> resolveAuroraMonochromeBadgeTextColor(badgeBackground)
        else -> textOnAccent
    }
    return AuroraLibraryCategoryTabColors(
        tabBackground = tabBackground,
        badgeBackground = badgeBackground,
        tabTextColor = tabTextColor,
        badgeTextColor = badgeTextColor,
    )
}

internal fun resolveAuroraMonochromeBadgeTextColor(background: Color): Color {
    return if (background.luminance() < 0.5f) Color.White else Color.Black
}

internal fun formatAuroraLibraryCategoryBadgeCount(
    count: Int,
    showFullCount: Boolean,
    groupDigits: Boolean,
    locale: Locale = Locale.getDefault(),
): String {
    if (!showFullCount && count > AURORA_LIBRARY_CATEGORY_BADGE_LIMIT) {
        return "$AURORA_LIBRARY_CATEGORY_BADGE_LIMIT+"
    }
    if (!groupDigits) return count.toString()
    return auroraBadgeNumberFormat(locale).format(count)
}

private const val AURORA_LIBRARY_CATEGORY_BADGE_LIMIT = 99

// H16: NumberFormat.getIntegerInstance is an expensive java.text factory; the badge formatter
// ran it per category tab on every header recomposition. Main-thread (composition) access only.
private val auroraBadgeNumberFormatsByLocale = HashMap<Locale, NumberFormat>()

private fun auroraBadgeNumberFormat(locale: Locale): NumberFormat {
    return auroraBadgeNumberFormatsByLocale.getOrPut(locale) { NumberFormat.getIntegerInstance(locale) }
}

/**
 * Decides whether the Aurora library should propagate a category index back to the section's
 * screen model. We must skip the sync while the category list has not been loaded yet (e.g. right
 * after returning from a pushed entry screen, when category flows briefly emit an empty initial
 * value), otherwise the screen model would be permanently reset to the first category.
 */
internal fun shouldSyncAuroraLibraryCategoryIndex(
    categoryCount: Int,
    currentIndex: Int,
    targetIndex: Int,
): Boolean {
    if (categoryCount <= 0) return false
    return currentIndex != targetIndex
}

private fun NovelLibraryItem.isLocal(): Boolean {
    return when (this) {
        is NovelLibraryItem.Single -> libraryNovel.novel.isLocal()
        is NovelLibraryItem.Series -> librarySeries.entries.all { it.novel.isLocal() }
    }
}
