package eu.kanade.tachiyomi.ui.reels

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cafe.adriel.voyager.core.model.rememberScreenModel
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.Navigator
import cafe.adriel.voyager.navigator.currentOrThrow
import coil3.compose.AsyncImage
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.presentation.components.AuroraFrostCancel
import eu.kanade.presentation.components.AuroraFrostConfirm
import eu.kanade.presentation.components.AuroraFrostDialog
import eu.kanade.presentation.theme.AuroraColors
import eu.kanade.presentation.theme.AuroraTheme
import eu.kanade.presentation.theme.aurora.adaptive.AuroraDeviceClass
import eu.kanade.presentation.theme.aurora.adaptive.rememberAuroraAdaptiveSpec
import eu.kanade.presentation.theme.auroraHeaderIconSurface
import eu.kanade.presentation.theme.resolveAuroraHeaderIconTint
import eu.kanade.tachiyomi.animesource.model.AlbumSearchOrder
import eu.kanade.tachiyomi.animesource.model.FeedCategory
import eu.kanade.tachiyomi.ui.home.LocalHomeHazeState
import eu.kanade.tachiyomi.ui.reels.components.ReelsAuroraChip
import eu.kanade.tachiyomi.ui.reels.components.ReelsAuroraSearchField
import eu.kanade.tachiyomi.ui.reels.components.ReelsLoginDialog
import kotlinx.collections.immutable.persistentListOf
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.domain.reels.anime.model.ReelsAlbum
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.EmptyScreen
import tachiyomi.presentation.core.screens.EmptyScreenAction
import tachiyomi.presentation.core.util.LocalAppHaptics
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.text.SimpleDateFormat
import java.util.Locale

private const val COLLECTOR_PRESS_SCALE = 0.968f

/**
 * Unified cross-plugin Reels Albums hub styled with Aurora Design:
 * - Saved tab showcases a Tactile Collector Poster Shelf (featured Continue hero banner +
 *   adaptive 3:4 editorial poster grid) backed by `ReelsAlbumRepository.subscribeAll`.
 * - Discover tab fans out browse (`AnimeFeedBrowseSource`), album search (`AnimeAlbumSearchSource`),
 *   and inline search order switching (`AnimeAlbumSearchOrderSource`, contract v32).
 */
data class ReelsAlbumsScreen(
    val sourceId: Long? = null,
    val initialTab: ReelsAlbumsTab = ReelsAlbumsTab.Saved,
) : Screen {

    override val key: String
        get() = "ReelsAlbumsScreen:${sourceId ?: "all"}:${initialTab.name}"

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val context = LocalContext.current
        val screenModel = rememberScreenModel { ReelsAlbumsScreenModel(sourceId) }
        val state by screenModel.state.collectAsStateWithLifecycle()
        val snackbarHostState = remember { SnackbarHostState() }
        val colors = AuroraTheme.colors

        var selectedTab by rememberSaveable { mutableStateOf(initialTab) }
        var showSortMenu by remember { mutableStateOf(false) }
        var confirmCleanup by remember { mutableStateOf(false) }

        LaunchedEffect(state.cleanupDeletedCount) {
            val count = state.cleanupDeletedCount ?: return@LaunchedEffect
            snackbarHostState.showSnackbar(
                context.stringResource(MR.strings.reels_cleanup_missing_done, count),
            )
            screenModel.onCleanupNoticeShown()
        }

        if (confirmCleanup) {
            CleanupMissingSourcesDialog(
                onDismiss = { confirmCleanup = false },
                onConfirm = {
                    confirmCleanup = false
                    screenModel.cleanupMissingSources()
                },
            )
        }

        state.loginPrompt?.let { prompt ->
            ReelsLoginDialog(
                loggedInAccount = null,
                isLoggingIn = prompt.isLoggingIn,
                loginError = prompt.error,
                loginRejected = prompt.rejected,
                onLogin = screenModel::submitLogin,
                onLogout = {},
                onDismiss = screenModel::dismissLoginPrompt,
            )
        }

        Scaffold(
            containerColor = Color.Transparent,
            modifier = Modifier
                .fillMaxSize()
                .albumsBackdrop(colors),
            topBar = {
                ReelsAlbumsHeaderBar(
                    title = stringResource(MR.strings.reels_albums),
                    onNavigateUp = navigator::pop,
                    actions = {
                        if (selectedTab == ReelsAlbumsTab.Saved) {
                            Box {
                                HeaderOpticalIconButton(
                                    icon = Icons.AutoMirrored.Outlined.Sort,
                                    contentDescription = stringResource(MR.strings.action_sort),
                                    onClick = { showSortMenu = true },
                                )
                                SortDropdownMenu(
                                    expanded = showSortMenu,
                                    selectedSort = state.savedSort,
                                    onSelectSort = {
                                        screenModel.setSavedSort(it)
                                        showSortMenu = false
                                    },
                                    onDismiss = { showSortMenu = false },
                                )
                            }
                            if (state.missingSourceIds.isNotEmpty()) {
                                HeaderOpticalIconButton(
                                    icon = Icons.Outlined.DeleteSweep,
                                    contentDescription = stringResource(MR.strings.reels_cleanup_missing),
                                    iconTint = colors.error,
                                    onClick = { confirmCleanup = true },
                                )
                            }
                            HeaderOpticalIconButton(
                                icon = Icons.Filled.Add,
                                contentDescription = stringResource(MR.strings.reels_album_add),
                                onClick = { selectedTab = ReelsAlbumsTab.Discover },
                            )
                        } else {
                            HeaderOpticalIconButton(
                                icon = Icons.Filled.Refresh,
                                contentDescription = stringResource(MR.strings.action_entry_refresh),
                                onClick = screenModel::refreshRemote,
                            )
                        }
                    },
                )
            },
            snackbarHost = { SnackbarHost(snackbarHostState) },
        ) { paddingValues ->
            ReelsAlbumsHubBody(
                state = state,
                selectedTab = selectedTab,
                onSelectTab = { selectedTab = it },
                screenModel = screenModel,
                navigator = navigator,
                contentPadding = paddingValues,
                showInlineHeaderActions = false,
                onRequestCleanup = { confirmCleanup = true },
            )
        }
    }
}

/**
 * Embeddable Albums tab content for `ReelsVaultScreen`, reusing [ReelsAlbumsScreenModel]
 * and Voyager [LocalNavigator] navigation contracts.
 */
@Composable
internal fun Screen.ReelsAlbumsVaultTabContent(
    sourceId: Long,
    contentPadding: PaddingValues,
) {
    val navigator = LocalNavigator.currentOrThrow
    val context = LocalContext.current
    val screenModel = rememberScreenModel(tag = "ReelsAlbumsVault:$sourceId") {
        ReelsAlbumsScreenModel(sourceId)
    }
    val state by screenModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var selectedTab by rememberSaveable { mutableStateOf(ReelsAlbumsTab.Saved) }
    var confirmCleanup by remember { mutableStateOf(false) }

    LaunchedEffect(state.cleanupDeletedCount) {
        val count = state.cleanupDeletedCount ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(
            context.stringResource(MR.strings.reels_cleanup_missing_done, count),
        )
        screenModel.onCleanupNoticeShown()
    }

    if (confirmCleanup) {
        CleanupMissingSourcesDialog(
            onDismiss = { confirmCleanup = false },
            onConfirm = {
                confirmCleanup = false
                screenModel.cleanupMissingSources()
            },
        )
    }

    state.loginPrompt?.let { prompt ->
        ReelsLoginDialog(
            loggedInAccount = null,
            isLoggingIn = prompt.isLoggingIn,
            loginError = prompt.error,
            loginRejected = prompt.rejected,
            onLogin = screenModel::submitLogin,
            onLogout = {},
            onDismiss = screenModel::dismissLoginPrompt,
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        ReelsAlbumsHubBody(
            state = state,
            selectedTab = selectedTab,
            onSelectTab = { selectedTab = it },
            screenModel = screenModel,
            navigator = navigator,
            contentPadding = contentPadding,
            showInlineHeaderActions = true,
            onRequestCleanup = { confirmCleanup = true },
        )
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = contentPadding.calculateBottomPadding()),
        )
    }
}

@Composable
private fun ReelsAlbumsHubBody(
    state: ReelsAlbumsScreenModel.State,
    selectedTab: ReelsAlbumsTab,
    onSelectTab: (ReelsAlbumsTab) -> Unit,
    screenModel: ReelsAlbumsScreenModel,
    navigator: Navigator,
    contentPadding: PaddingValues,
    showInlineHeaderActions: Boolean,
    onRequestCleanup: () -> Unit,
) {
    val layoutDirection = LocalLayoutDirection.current
    val topPadding = contentPadding.calculateTopPadding()
    val startPadding = contentPadding.calculateStartPadding(layoutDirection)
    val endPadding = contentPadding.calculateEndPadding(layoutDirection)
    val bottomPadding = contentPadding.calculateBottomPadding()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(
                top = topPadding,
                start = startPadding,
                end = endPadding,
            ),
    ) {
        AlbumsModeTabsRow(
            selectedTab = selectedTab,
            savedCount = state.savedAlbums.size,
            onSelectTab = onSelectTab,
        )

        if (state.filterSources.isNotEmpty()) {
            SourceFilterChipsRow(
                chips = state.filterSources,
                sourceIcons = state.sourceIcons,
                selectedSourceId = state.selectedSourceFilterId,
                onSelectSource = screenModel::selectSourceFilter,
            )
        }

        when (selectedTab) {
            ReelsAlbumsTab.Saved -> SavedAlbumsTabContent(
                state = state,
                bottomContentPadding = bottomPadding,
                showInlineSortControls = showInlineHeaderActions,
                onSelectSort = screenModel::setSavedSort,
                onRequestCleanup = onRequestCleanup,
                onSearchQueryChange = screenModel::setSavedSearchQuery,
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
                onRemoveAlbum = screenModel::removeAlbum,
                onDiscoverClick = { onSelectTab(ReelsAlbumsTab.Discover) },
            )

            ReelsAlbumsTab.Discover -> DiscoverAlbumsTabContent(
                state = state,
                bottomContentPadding = bottomPadding,
                showInlineRefresh = showInlineHeaderActions,
                onRefresh = screenModel::refreshRemote,
                onSearchQueryChange = screenModel::setRemoteSearchQuery,
                onSearchSubmit = screenModel::submitRemoteSearch,
                onSelectSearchOrder = screenModel::setSourceSearchOrder,
                onOpenCategory = { group, category ->
                    navigator.push(
                        ReelsAlbumScreen(
                            sourceId = group.sourceId,
                            albumId = category.id,
                            albumName = category.name,
                        ),
                    )
                },
                onPlayCategory = { group, category ->
                    navigator.push(
                        ReelsFeedScreen(
                            sourceId = group.sourceId,
                            nicheId = category.id,
                            nicheName = category.name,
                        ),
                    )
                },
                onToggleSave = screenModel::toggleSaveAlbum,
                onLoadMore = screenModel::loadCatalogMore,
                onRetrySource = screenModel::retryRemoteSource,
                onSignInSource = { group ->
                    if (group.supportsWebLogin) {
                        navigator.push(ReelsFeedScreen(sourceId = group.sourceId))
                    } else {
                        screenModel.openLoginPrompt(group.sourceId)
                    }
                },
            )
        }
    }
}

private fun Modifier.albumsBackdrop(colors: AuroraColors): Modifier = when {
    colors.isEInk -> background(colors.background)
    colors.isDark && colors.isAmoled -> background(Color.Black)
    else -> background(colors.backgroundGradient)
}

/**
 * Full Aurora surface degradation matrix:
 * - E-Ink: solid `colors.surface` + `1.5.dp` `colors.textPrimary` border, zero shadows.
 * - AMOLED: `colors.surface` + `1.dp` `colors.textPrimary.copy(alpha = 0.10f)` hairline, zero shadows.
 * - Dark / Light: opaque tonal elevation + soft shadow (zero 1.dp gray border cages).
 */
private fun Modifier.collectorSurface(
    colors: AuroraColors,
    shape: Shape,
    elevation: Dp = 8.dp,
    isErrorHighlighted: Boolean = false,
    tonalContainerColor: Color? = null,
): Modifier {
    val isAmoled = colors.isDark && colors.isAmoled
    val resolvedContainer = tonalContainerColor ?: when {
        colors.isEInk -> colors.surface
        isAmoled -> colors.surface
        colors.isDark -> lerp(colors.background, Color.White, 0.08f)
        else -> colors.cardBackground
    }
    return when {
        colors.isEInk ->
            this
                .clip(shape)
                .background(colors.surface, shape)
                .border(1.5.dp, colors.textPrimary, shape)

        isAmoled ->
            this
                .clip(shape)
                .background(resolvedContainer, shape)
                .border(
                    width = 1.dp,
                    color = if (isErrorHighlighted) {
                        colors.error.copy(alpha = 0.55f)
                    } else {
                        colors.textPrimary.copy(alpha = 0.10f)
                    },
                    shape = shape,
                )

        else ->
            this
                .shadow(
                    elevation = elevation,
                    shape = shape,
                    clip = false,
                    ambientColor = Color.Black.copy(alpha = if (colors.isDark) 0.36f else 0.12f),
                    spotColor = Color.Black.copy(alpha = if (colors.isDark) 0.42f else 0.16f),
                )
                .clip(shape)
                .background(resolvedContainer, shape)
                .then(
                    if (isErrorHighlighted) {
                        Modifier.border(1.dp, colors.error.copy(alpha = 0.55f), shape)
                    } else {
                        Modifier
                    },
                )
    }
}

@Composable
private fun ReelsAlbumsHeaderBar(
    title: String,
    onNavigateUp: () -> Unit,
    actions: @Composable RowScope.() -> Unit,
) {
    val colors = AuroraTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        HeaderOpticalIconButton(
            icon = Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = stringResource(MR.strings.action_bar_up_description),
            onClick = onNavigateUp,
        )
        Text(
            text = title,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            color = colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            content = actions,
        )
    }
}

@Composable
private fun HeaderOpticalIconButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    isPosterMode: Boolean = false,
    size: Dp = 42.dp,
    iconSize: Dp = 20.dp,
    iconTint: Color? = null,
) {
    val colors = AuroraTheme.colors
    val appHaptics = LocalAppHaptics.current
    val resolvedTint = iconTint ?: resolveAuroraHeaderIconTint(colors = colors, isActive = active)

    Box(
        modifier = modifier
            .size(size)
            .auroraHeaderIconSurface(
                colors = colors,
                shape = CircleShape,
                hazeState = LocalHomeHazeState.current,
                isPosterMode = isPosterMode,
                isActive = active,
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = if (colors.isEInk) null else LocalIndication.current,
                onClick = {
                    appHaptics.tap()
                    onClick()
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = resolvedTint,
            modifier = Modifier.size(iconSize),
        )
    }
}

@Composable
private fun SortDropdownMenu(
    expanded: Boolean,
    selectedSort: ReelsAlbumsSort,
    onSelectSort: (ReelsAlbumsSort) -> Unit,
    onDismiss: () -> Unit,
) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
    ) {
        ReelsAlbumsSort.entries.forEach { option ->
            val label = when (option) {
                ReelsAlbumsSort.DateDesc -> stringResource(MR.strings.reels_sort_newest)
                ReelsAlbumsSort.DateAsc -> stringResource(MR.strings.reels_sort_oldest)
                ReelsAlbumsSort.Name -> stringResource(MR.strings.action_sort_alpha)
                ReelsAlbumsSort.Source -> stringResource(MR.strings.reels_sort_source)
            }
            DropdownMenuItem(
                text = { Text(label) },
                trailingIcon = if (selectedSort == option) {
                    { Icon(Icons.Filled.Check, contentDescription = null) }
                } else {
                    null
                },
                onClick = { onSelectSort(option) },
            )
        }
    }
}

@Composable
private fun CleanupMissingSourcesDialog(
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val colors = AuroraTheme.colors
    AuroraFrostDialog(
        onDismiss = onDismiss,
        title = stringResource(MR.strings.reels_cleanup_missing),
        footer = {
            AuroraFrostCancel(
                label = stringResource(MR.strings.action_cancel),
                onClick = onDismiss,
            )
            AuroraFrostConfirm(
                label = stringResource(MR.strings.action_remove),
                onClick = onConfirm,
            )
        },
    ) {
        Text(
            text = stringResource(MR.strings.reels_albums_cleanup_confirm),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textPrimary,
        )
    }
}

@Composable
private fun AlbumsModeTabsRow(
    selectedTab: ReelsAlbumsTab,
    savedCount: Int,
    onSelectTab: (ReelsAlbumsTab) -> Unit,
) {
    val colors = AuroraTheme.colors
    val appHaptics = LocalAppHaptics.current
    val pillShape = RoundedCornerShape(999.dp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 6.dp)
            .collectorSurface(
                colors = colors,
                shape = pillShape,
                elevation = 4.dp,
            )
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        ReelsAlbumsTab.entries.forEach { tab ->
            val selected = tab == selectedTab
            val title = when (tab) {
                ReelsAlbumsTab.Saved -> {
                    val base = stringResource(MR.strings.reels_albums_tab_saved)
                    if (savedCount > 0) "$base ($savedCount)" else base
                }
                ReelsAlbumsTab.Discover -> stringResource(MR.strings.reels_albums_tab_discover)
            }
            val contentColor = when {
                !selected -> colors.textSecondary
                colors.isEInk -> colors.background
                else -> colors.textOnAccent
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(pillShape)
                    .then(
                        when {
                            !selected -> Modifier
                            colors.isEInk -> Modifier.background(colors.textPrimary, pillShape)
                            else -> Modifier.background(colors.accent, pillShape)
                        },
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = if (colors.isEInk) null else LocalIndication.current,
                        onClick = {
                            appHaptics.tap()
                            onSelectTab(tab)
                        },
                    )
                    .padding(vertical = 9.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = title,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = contentColor,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun SourceFilterChipsRow(
    chips: List<AlbumFilterSourceChip>,
    sourceIcons: Map<Long, ImageBitmap>,
    selectedSourceId: Long?,
    onSelectSource: (Long?) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        ReelsAuroraChip(
            label = stringResource(MR.strings.reels_search_tab_all),
            selected = selectedSourceId == null,
            onClick = { onSelectSource(null) },
        )
        chips.forEach { chip ->
            val icon = sourceIcons[chip.sourceId]
            ReelsAuroraChip(
                label = chip.name,
                selected = selectedSourceId == chip.sourceId,
                onClick = {
                    val next = if (selectedSourceId == chip.sourceId) null else chip.sourceId
                    onSelectSource(next)
                },
                leadingContent = if (icon != null) {
                    {
                        Image(
                            bitmap = icon,
                            contentDescription = null,
                            modifier = Modifier
                                .size(16.dp)
                                .clip(CircleShape),
                            contentScale = ContentScale.Crop,
                        )
                    }
                } else {
                    null
                },
            )
        }
    }
}

@Composable
private fun InlineSearchOrderBar(
    orders: List<AlbumSearchOrder>,
    selectedOrderId: String?,
    onSelectOrder: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = AuroraTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = stringResource(MR.strings.reels_albums_search_order),
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = colors.textSecondary,
            maxLines = 1,
            softWrap = false,
        )
        orders.forEach { order ->
            val selected = order.id == selectedOrderId
            ReelsAuroraChip(
                label = order.label,
                selected = selected,
                onClick = { onSelectOrder(order.id) },
            )
        }
    }
}

@Composable
private fun SavedAlbumsTabContent(
    state: ReelsAlbumsScreenModel.State,
    bottomContentPadding: Dp,
    showInlineSortControls: Boolean,
    onSelectSort: (ReelsAlbumsSort) -> Unit,
    onRequestCleanup: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onOpenAlbum: (ReelsAlbum) -> Unit,
    onPlayAlbum: (ReelsAlbum) -> Unit,
    onRemoveAlbum: (ReelsAlbum) -> Unit,
    onDiscoverClick: () -> Unit,
) {
    val colors = AuroraTheme.colors
    val adaptiveSpec = rememberAuroraAdaptiveSpec()
    val visible = state.visibleSavedAlbums
    val sourcePreferences = remember { runCatching { Injekt.get<SourcePreferences>() }.getOrNull() }
    val remoteItemCounts = remember(state.remoteGroups) {
        buildMap {
            state.remoteGroups.forEach { group ->
                group.categories.forEach { category ->
                    val count = category.itemCount
                    if (count != null && count > 0L) {
                        put(group.sourceId to category.id, count)
                    }
                }
            }
        }
    }

    var actionTargetAlbum by remember { mutableStateOf<ReelsAlbum?>(null) }
    var showSortMenu by remember { mutableStateOf(false) }

    actionTargetAlbum?.let { album ->
        val sourceName = state.sourceNames[album.sourceId] ?: stringResource(MR.strings.reels_unknown_source)
        AlbumPosterActionDialog(
            album = album,
            sourceName = sourceName,
            onDismiss = { actionTargetAlbum = null },
            onOpen = {
                actionTargetAlbum = null
                onOpenAlbum(album)
            },
            onPlay = {
                actionTargetAlbum = null
                onPlayAlbum(album)
            },
            onRemove = {
                actionTargetAlbum = null
                onRemoveAlbum(album)
            },
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        if (state.savedAlbums.isNotEmpty() || state.savedSearchQuery.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ReelsAuroraSearchField(
                    query = state.savedSearchQuery,
                    onQueryChange = onSearchQueryChange,
                    placeholder = stringResource(MR.strings.reels_albums_search_hint),
                    clearContentDescription = stringResource(MR.strings.action_clear),
                    modifier = Modifier.weight(1f),
                )
                if (showInlineSortControls) {
                    Box {
                        HeaderOpticalIconButton(
                            icon = Icons.AutoMirrored.Outlined.Sort,
                            contentDescription = stringResource(MR.strings.action_sort),
                            onClick = { showSortMenu = true },
                        )
                        SortDropdownMenu(
                            expanded = showSortMenu,
                            selectedSort = state.savedSort,
                            onSelectSort = {
                                onSelectSort(it)
                                showSortMenu = false
                            },
                            onDismiss = { showSortMenu = false },
                        )
                    }
                    if (state.missingSourceIds.isNotEmpty()) {
                        HeaderOpticalIconButton(
                            icon = Icons.Outlined.DeleteSweep,
                            contentDescription = stringResource(MR.strings.reels_cleanup_missing),
                            iconTint = colors.error,
                            onClick = onRequestCleanup,
                        )
                    }
                }
            }
        }

        when {
            state.savedAlbums.isEmpty() -> {
                EmptyScreen(
                    stringRes = MR.strings.reels_albums_empty,
                    modifier = Modifier
                        .weight(1f)
                        .padding(bottom = bottomContentPadding),
                    actions = persistentListOf(
                        EmptyScreenAction(
                            stringRes = MR.strings.reels_albums_discover_action,
                            icon = Icons.Outlined.PhotoLibrary,
                            onClick = onDiscoverClick,
                        ),
                    ),
                )
            }

            visible.isEmpty() -> {
                EmptyScreen(
                    stringRes = MR.strings.no_results_found,
                    modifier = Modifier
                        .weight(1f)
                        .padding(bottom = bottomContentPadding),
                )
            }

            else -> {
                val featuredAlbum = visible.first()
                val shelfAlbums = visible.drop(1)
                val gridColumns = if (adaptiveSpec.deviceClass == AuroraDeviceClass.Phone) {
                    GridCells.Fixed(2)
                } else {
                    GridCells.Adaptive(minSize = 156.dp)
                }

                LazyVerticalGrid(
                    columns = gridColumns,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 14.dp,
                        end = 14.dp,
                        top = 6.dp,
                        bottom = 18.dp + bottomContentPadding,
                    ),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    item(
                        key = "featured:${featuredAlbum.sourceId}:${featuredAlbum.albumId}",
                        span = { GridItemSpan(maxLineSpan) },
                    ) {
                        val featuredSourceName = state.sourceNames[featuredAlbum.sourceId]
                            ?: stringResource(MR.strings.reels_unknown_source)
                        val featuredCount = resolveAlbumProgressMeta(
                            album = featuredAlbum,
                            remoteItemCounts = remoteItemCounts,
                            sourcePreferences = sourcePreferences,
                        )
                        FeaturedContinueHeroCard(
                            album = featuredAlbum,
                            sourceName = featuredSourceName,
                            sourceIcon = state.sourceIcons[featuredAlbum.sourceId],
                            isMissingSource = featuredAlbum.sourceId in state.missingSourceIds,
                            progressMeta = featuredCount,
                            onOpen = { onOpenAlbum(featuredAlbum) },
                            onPlay = { onPlayAlbum(featuredAlbum) },
                            onLongClick = { actionTargetAlbum = featuredAlbum },
                        )
                    }

                    items(
                        items = shelfAlbums,
                        key = { "poster:${it.sourceId}:${it.albumId}" },
                    ) { album ->
                        val sourceName = state.sourceNames[album.sourceId]
                            ?: stringResource(MR.strings.reels_unknown_source)
                        val countMeta = resolveAlbumProgressMeta(
                            album = album,
                            remoteItemCounts = remoteItemCounts,
                            sourcePreferences = sourcePreferences,
                        )
                        EditorialPosterCard(
                            album = album,
                            sourceName = sourceName,
                            sourceIcon = state.sourceIcons[album.sourceId],
                            isMissingSource = album.sourceId in state.missingSourceIds,
                            countMeta = countMeta,
                            onOpen = { onOpenAlbum(album) },
                            onPlay = { onPlayAlbum(album) },
                            onLongClick = { actionTargetAlbum = album },
                        )
                    }
                }
            }
        }
    }
}

private data class AlbumProgressMeta(
    val lastIndexOneBased: Int?,
    val totalCount: Int?,
    val fallbackDateLabel: String,
)

@Composable
private fun rememberAlbumDateLabel(album: ReelsAlbum): String {
    return remember(album.addedAt.time) {
        SimpleDateFormat("dd.MM.yyyy", Locale.getDefault()).format(album.addedAt)
    }
}

private fun resolveAlbumProgressMeta(
    album: ReelsAlbum,
    remoteItemCounts: Map<Pair<Long, String>, Long>,
    sourcePreferences: SourcePreferences?,
): AlbumProgressMeta {
    val snapshot = ReelsAlbumSessionCache.shared.getIfFresh(
        ReelsAlbumSessionCache.Key(
            sourceId = album.sourceId,
            albumId = album.albumId,
            filterSignature = "",
        ),
    )
    val remoteCount = remoteItemCounts[album.sourceId to album.albumId]?.toInt()
    val cachedCount = snapshot?.items?.size?.takeIf { it > 0 }
    val totalCount = remoteCount ?: cachedCount

    val lastOpenedRaw = sourcePreferences?.reelsAlbumLastOpenedVideo(album.sourceId, album.albumId)?.get()
    val lastOpenedVideoId = lastOpenedRaw?.substringAfter('|', "")?.takeIf { it.isNotBlank() }
    val lastIndexOneBased = if (lastOpenedVideoId != null && snapshot != null) {
        snapshot.items.indexOfFirst { it.id == lastOpenedVideoId }.takeIf { it >= 0 }?.plus(1)
    } else {
        null
    }

    val dateLabel = SimpleDateFormat("dd.MM.yy", Locale.getDefault()).format(album.addedAt)
    return AlbumProgressMeta(
        lastIndexOneBased = lastIndexOneBased,
        totalCount = totalCount,
        fallbackDateLabel = dateLabel,
    )
}

@Composable
private fun AlbumProgressMeta.formatHeroLabel(): String {
    val last = lastIndexOneBased
    val total = totalCount
    return when {
        last != null && total != null -> "#$last / $total"
        last != null -> stringResource(MR.strings.reels_album_jump_last, last)
        total != null && total > 0 -> stringResource(MR.strings.reels_albums_items_count, total)
        else -> fallbackDateLabel
    }
}

@Composable
private fun AlbumProgressMeta.formatPosterLabel(): String {
    val total = totalCount
    return if (total != null && total > 0) {
        stringResource(MR.strings.reels_albums_items_count, total)
    } else {
        fallbackDateLabel
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FeaturedContinueHeroCard(
    album: ReelsAlbum,
    sourceName: String,
    sourceIcon: ImageBitmap?,
    isMissingSource: Boolean,
    progressMeta: AlbumProgressMeta,
    onOpen: () -> Unit,
    onPlay: () -> Unit,
    onLongClick: () -> Unit,
) {
    val colors = AuroraTheme.colors
    val appHaptics = LocalAppHaptics.current
    val heroShape = RoundedCornerShape(22.dp)
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed && !colors.isEInk) COLLECTOR_PRESS_SCALE else 1f,
        animationSpec = if (colors.isEInk) {
            snap()
        } else {
            spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMediumLow,
            )
        },
        label = "featured_album_press_scale",
    )

    val progressText = progressMeta.formatHeroLabel()

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(124.dp)
            .graphicsLayer {
                if (!colors.isEInk) {
                    scaleX = pressScale
                    scaleY = pressScale
                }
            }
            .collectorSurface(
                colors = colors,
                shape = heroShape,
                elevation = 10.dp,
                isErrorHighlighted = isMissingSource,
            )
            .combinedClickable(
                interactionSource = interactionSource,
                indication = if (colors.isEInk) null else LocalIndication.current,
                onClick = {
                    appHaptics.tap()
                    onOpen()
                },
                onLongClick = onLongClick,
            ),
    ) {
        if (colors.isEInk) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(colors.textPrimary, CircleShape)
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                        ) {
                            Text(
                                text = stringResource(AYMR.strings.aurora_continue_watching_header),
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.6.sp,
                                color = colors.background,
                                maxLines = 1,
                            )
                        }
                        Text(
                            text = sourceName,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        text = album.name,
                        fontSize = 16.sp,
                        lineHeight = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = progressText,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textSecondary,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                        maxLines = 1,
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .aspectRatio(3f / 4f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.surface)
                        .border(1.5.dp, colors.textPrimary, RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    if (!album.coverUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = album.coverUrl,
                            contentDescription = album.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.PhotoLibrary,
                            contentDescription = null,
                            tint = colors.textSecondary,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }

                HeaderOpticalIconButton(
                    icon = Icons.Filled.PlayArrow,
                    contentDescription = stringResource(MR.strings.reels_album_play_as_feed),
                    size = 38.dp,
                    iconSize = 18.dp,
                    onClick = onPlay,
                )
            }
        } else {
            // Full-bleed cover backdrop
            if (!album.coverUrl.isNullOrBlank()) {
                AsyncImage(
                    model = album.coverUrl,
                    contentDescription = album.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    colors.surface,
                                    colors.accent.copy(alpha = 0.22f),
                                ),
                            ),
                        ),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.PhotoLibrary,
                        contentDescription = null,
                        tint = colors.textSecondary.copy(alpha = 0.35f),
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(end = 64.dp)
                            .size(44.dp),
                    )
                }
            }

            // Horizontal dark scrim for effortless editorial legibility
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            0.0f to Color.Black.copy(alpha = 0.90f),
                            0.58f to Color.Black.copy(alpha = 0.70f),
                            1.0f to Color.Black.copy(alpha = 0.28f),
                        ),
                    ),
            )

            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(colors.accent, CircleShape)
                                .padding(horizontal = 8.dp, vertical = 2.5.dp),
                        ) {
                            Text(
                                text = stringResource(AYMR.strings.aurora_continue_watching_header),
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.6.sp,
                                color = colors.textOnAccent,
                                maxLines = 1,
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            if (sourceIcon != null) {
                                Image(
                                    bitmap = sourceIcon,
                                    contentDescription = null,
                                    modifier = Modifier
                                        .size(13.dp)
                                        .clip(CircleShape),
                                    contentScale = ContentScale.Crop,
                                )
                            }
                            Text(
                                text = sourceName,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isMissingSource) colors.error else Color.White.copy(alpha = 0.84f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    Text(
                        text = album.name,
                        fontSize = 16.5.sp,
                        lineHeight = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )

                    Text(
                        text = progressText,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White.copy(alpha = 0.84f),
                        style = TextStyle(fontFeatureSettings = "tnum"),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                HeaderOpticalIconButton(
                    icon = Icons.Filled.PlayArrow,
                    contentDescription = stringResource(MR.strings.reels_album_play_as_feed),
                    isPosterMode = true,
                    size = 40.dp,
                    iconSize = 19.dp,
                    onClick = onPlay,
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun EditorialPosterCard(
    album: ReelsAlbum,
    sourceName: String,
    sourceIcon: ImageBitmap?,
    isMissingSource: Boolean,
    countMeta: AlbumProgressMeta,
    onOpen: () -> Unit,
    onPlay: () -> Unit,
    onLongClick: () -> Unit,
) {
    val colors = AuroraTheme.colors
    val appHaptics = LocalAppHaptics.current
    val cardShape = RoundedCornerShape(16.dp)
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed && !colors.isEInk) COLLECTOR_PRESS_SCALE else 1f,
        animationSpec = if (colors.isEInk) {
            snap()
        } else {
            spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMediumLow,
            )
        },
        label = "poster_album_press_scale",
    )

    val countLabel = countMeta.formatPosterLabel()

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(3f / 4f)
            .graphicsLayer {
                if (!colors.isEInk) {
                    scaleX = pressScale
                    scaleY = pressScale
                }
            }
            .collectorSurface(
                colors = colors,
                shape = cardShape,
                elevation = 6.dp,
                isErrorHighlighted = isMissingSource,
            )
            .combinedClickable(
                interactionSource = interactionSource,
                indication = if (colors.isEInk) null else LocalIndication.current,
                onClick = {
                    appHaptics.tap()
                    onOpen()
                },
                onLongClick = onLongClick,
            ),
    ) {
        if (!album.coverUrl.isNullOrBlank()) {
            AsyncImage(
                model = album.coverUrl,
                contentDescription = album.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Icon(
                imageVector = Icons.Outlined.PhotoLibrary,
                contentDescription = null,
                tint = if (colors.isEInk) colors.textSecondary else colors.textSecondary.copy(alpha = 0.55f),
                modifier = Modifier
                    .size(34.dp)
                    .align(Alignment.Center),
            )
        }

        // Top-start source badge + top-end compact Play lens
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopStart)
                .padding(8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PosterSourceBadge(
                sourceName = sourceName,
                sourceIcon = sourceIcon,
                isMissing = isMissingSource,
                modifier = Modifier.weight(1f, fill = false),
            )

            Spacer(modifier = Modifier.width(6.dp))

            HeaderOpticalIconButton(
                icon = Icons.Filled.PlayArrow,
                contentDescription = stringResource(MR.strings.reels_album_play_as_feed),
                isPosterMode = true,
                size = 30.dp,
                iconSize = 15.dp,
                onClick = onPlay,
            )
        }

        // Bottom caption: solid bar on E-Ink, dark gradient scrim on Dark/Light/AMOLED
        if (colors.isEInk) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomStart)
                    .background(colors.surface)
                    .border(1.dp, colors.textPrimary)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = album.name,
                    fontSize = 13.5.sp,
                    lineHeight = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = countLabel,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = colors.textSecondary,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomStart)
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color.Transparent,
                            0.35f to Color.Black.copy(alpha = 0.44f),
                            1.0f to Color.Black.copy(alpha = 0.88f),
                        ),
                    )
                    .padding(start = 11.dp, end = 11.dp, top = 26.dp, bottom = 10.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = album.name,
                    fontSize = 13.5.sp,
                    lineHeight = 17.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = countLabel,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color.White.copy(alpha = 0.82f),
                    style = TextStyle(fontFeatureSettings = "tnum"),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun PosterSourceBadge(
    sourceName: String,
    sourceIcon: ImageBitmap?,
    isMissing: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = AuroraTheme.colors
    val pillShape = CircleShape
    val bgColor = when {
        colors.isEInk -> colors.surface
        isMissing -> colors.error.copy(alpha = 0.88f)
        else -> Color.Black.copy(alpha = 0.56f)
    }
    val textColor = when {
        colors.isEInk -> colors.textPrimary
        isMissing -> colors.textOnAccent
        else -> Color.White
    }

    Row(
        modifier = modifier
            .clip(pillShape)
            .background(bgColor, pillShape)
            .then(
                if (colors.isEInk) {
                    Modifier.border(1.dp, colors.textPrimary, pillShape)
                } else {
                    Modifier
                },
            )
            .padding(horizontal = 7.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (sourceIcon != null) {
            Image(
                bitmap = sourceIcon,
                contentDescription = null,
                modifier = Modifier
                    .size(13.dp)
                    .clip(CircleShape),
                contentScale = ContentScale.Crop,
            )
        }
        Text(
            text = sourceName,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun AlbumPosterActionDialog(
    album: ReelsAlbum,
    sourceName: String,
    onDismiss: () -> Unit,
    onOpen: () -> Unit,
    onPlay: () -> Unit,
    onRemove: () -> Unit,
) {
    val colors = AuroraTheme.colors
    AuroraFrostDialog(
        onDismiss = onDismiss,
        title = album.name,
        contentSpacing = 8.dp,
        footer = {
            AuroraFrostCancel(
                label = stringResource(MR.strings.action_cancel),
                onClick = onDismiss,
            )
        },
    ) {
        Text(
            text = "$sourceName · ${rememberAlbumDateLabel(album)}",
            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
            color = colors.textSecondary,
            modifier = Modifier.padding(bottom = 2.dp),
        )
        AlbumActionDialogRow(
            icon = Icons.AutoMirrored.Outlined.OpenInNew,
            label = stringResource(MR.strings.reels_album_open),
            onClick = onOpen,
        )
        AlbumActionDialogRow(
            icon = Icons.Filled.PlayArrow,
            label = stringResource(MR.strings.reels_album_play_as_feed),
            onClick = onPlay,
        )
        AlbumActionDialogRow(
            icon = Icons.Outlined.DeleteOutline,
            label = stringResource(MR.strings.reels_album_remove),
            isDestructive = true,
            onClick = onRemove,
        )
    }
}

@Composable
private fun AlbumActionDialogRow(
    icon: ImageVector,
    label: String,
    isDestructive: Boolean = false,
    onClick: () -> Unit,
) {
    val colors = AuroraTheme.colors
    val tint = if (isDestructive) colors.error else colors.textPrimary
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(20.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = tint,
        )
    }
}

@Composable
private fun DiscoverAlbumsTabContent(
    state: ReelsAlbumsScreenModel.State,
    bottomContentPadding: Dp,
    showInlineRefresh: Boolean,
    onRefresh: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSearchSubmit: () -> Unit,
    onSelectSearchOrder: (Long, String) -> Unit,
    onOpenCategory: (RemoteAlbumSourceGroup, FeedCategory) -> Unit,
    onPlayCategory: (RemoteAlbumSourceGroup, FeedCategory) -> Unit,
    onToggleSave: (Long, FeedCategory) -> Unit,
    onLoadMore: (Long) -> Unit,
    onRetrySource: (Long) -> Unit,
    onSignInSource: (RemoteAlbumSourceGroup) -> Unit,
) {
    val groups = state.visibleRemoteGroups
    val savedKeys = state.savedKeys
    val colors = AuroraTheme.colors

    val orderCapableGroups = groups.filter { it.searchOrders.isNotEmpty() }
    val hoistedOrderGroup = orderCapableGroups.singleOrNull()

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ReelsAuroraSearchField(
                query = state.remoteSearchQuery,
                onQueryChange = onSearchQueryChange,
                onSubmit = onSearchSubmit,
                placeholder = stringResource(MR.strings.reels_albums_search_hint),
                clearContentDescription = stringResource(MR.strings.action_clear),
                modifier = Modifier.weight(1f),
            )
            if (showInlineRefresh) {
                HeaderOpticalIconButton(
                    icon = Icons.Filled.Refresh,
                    contentDescription = stringResource(MR.strings.action_entry_refresh),
                    onClick = onRefresh,
                )
            }
        }

        if (hoistedOrderGroup != null) {
            InlineSearchOrderBar(
                orders = hoistedOrderGroup.searchOrders,
                selectedOrderId = hoistedOrderGroup.selectedSearchOrderId,
                onSelectOrder = { orderId -> onSelectSearchOrder(hoistedOrderGroup.sourceId, orderId) },
            )
        }

        Spacer(modifier = Modifier.height(4.dp))

        if (groups.isEmpty() && !state.isRemoteRefreshing) {
            EmptyScreen(
                stringRes = MR.strings.reels_albums_no_plugins,
                modifier = Modifier
                    .weight(1f)
                    .padding(bottom = bottomContentPadding),
            )
            return
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 18.dp + bottomContentPadding),
        ) {
            groups.forEach { group ->
                item(key = "header:${group.sourceId}") {
                    RemoteSourceHeader(
                        group = group,
                        icon = state.sourceIcons[group.sourceId],
                        onRetry = { onRetrySource(group.sourceId) },
                    )
                }

                if (hoistedOrderGroup == null && group.searchOrders.isNotEmpty()) {
                    item(key = "orders:${group.sourceId}") {
                        InlineSearchOrderBar(
                            orders = group.searchOrders,
                            selectedOrderId = group.selectedSearchOrderId,
                            onSelectOrder = { orderId -> onSelectSearchOrder(group.sourceId, orderId) },
                        )
                    }
                }

                when (val status = group.status) {
                    RemoteSourceStatus.Idle,
                    RemoteSourceStatus.Loading,
                    -> {
                        item(key = "loading:${group.sourceId}") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 18.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(24.dp),
                                    strokeWidth = 2.5.dp,
                                    color = if (colors.isEInk) colors.textPrimary else colors.accent,
                                )
                            }
                        }
                    }

                    RemoteSourceStatus.NeedsAuth -> {
                        item(key = "auth:${group.sourceId}") {
                            RemoteSourceStatusBanner(
                                icon = Icons.Filled.Lock,
                                message = stringResource(MR.strings.reels_albums_login_required),
                                primaryLabel = stringResource(MR.strings.reels_login),
                                onPrimaryClick = { onSignInSource(group) },
                                secondaryLabel = stringResource(MR.strings.action_retry),
                                onSecondaryClick = { onRetrySource(group.sourceId) },
                            )
                        }
                    }

                    is RemoteSourceStatus.RateLimited -> {
                        item(key = "ratelimit:${group.sourceId}") {
                            RemoteSourceStatusBanner(
                                icon = Icons.Outlined.WarningAmber,
                                message = stringResource(MR.strings.reels_albums_rate_limited_short),
                                primaryLabel = stringResource(MR.strings.action_retry),
                                onPrimaryClick = { onRetrySource(group.sourceId) },
                            )
                        }
                    }

                    is RemoteSourceStatus.Error -> {
                        item(key = "error:${group.sourceId}") {
                            RemoteSourceStatusBanner(
                                icon = Icons.Outlined.WarningAmber,
                                message = status.message,
                                primaryLabel = if (status.canRetry) stringResource(MR.strings.action_retry) else null,
                                onPrimaryClick = { onRetrySource(group.sourceId) },
                            )
                        }
                    }

                    RemoteSourceStatus.Ready -> {
                        if (group.categories.isEmpty()) {
                            item(key = "empty:${group.sourceId}") {
                                Text(
                                    text = stringResource(
                                        if (state.remoteSearchQuery.isNotBlank()) {
                                            MR.strings.reels_niches_search_empty
                                        } else {
                                            MR.strings.reels_feed_empty
                                        },
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textSecondary,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                )
                            }
                        } else {
                            items(
                                items = group.categories,
                                key = { "cat:${group.sourceId}:${it.id}" },
                            ) { category ->
                                val isSaved = (group.sourceId to category.id) in savedKeys
                                RemoteCategoryRow(
                                    category = category,
                                    isSaved = isSaved,
                                    onOpen = { onOpenCategory(group, category) },
                                    onPlay = { onPlayCategory(group, category) },
                                    onToggleSave = { onToggleSave(group.sourceId, category) },
                                )
                            }

                            if (group.pagination.canLoadMore || group.isPageLoading || group.pageError != null) {
                                item(key = "footer:${group.sourceId}") {
                                    RemoteGroupFooter(
                                        group = group,
                                        onLoadMore = { onLoadMore(group.sourceId) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RemoteSourceHeader(
    group: RemoteAlbumSourceGroup,
    icon: ImageBitmap?,
    onRetry: () -> Unit,
) {
    val colors = AuroraTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 14.dp, top = 12.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Image(
                bitmap = icon,
                contentDescription = null,
                modifier = Modifier
                    .size(20.dp)
                    .clip(RoundedCornerShape(6.dp)),
                contentScale = ContentScale.Crop,
            )
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text(
            text = group.sourceName,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (group.status !is RemoteSourceStatus.Loading) {
            HeaderOpticalIconButton(
                icon = Icons.Filled.Refresh,
                contentDescription = stringResource(MR.strings.action_entry_refresh),
                size = 34.dp,
                iconSize = 17.dp,
                onClick = onRetry,
            )
        }
    }
}

@Composable
private fun RemoteSourceStatusBanner(
    icon: ImageVector,
    message: String,
    primaryLabel: String?,
    onPrimaryClick: () -> Unit,
    secondaryLabel: String? = null,
    onSecondaryClick: (() -> Unit)? = null,
) {
    val colors = AuroraTheme.colors
    val shape = RoundedCornerShape(14.dp)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 4.dp)
            .collectorSurface(
                colors = colors,
                shape = shape,
                elevation = 4.dp,
            )
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = colors.textSecondary,
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
            )
        }
        if (primaryLabel != null || secondaryLabel != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (primaryLabel != null) {
                    ReelsAuroraChip(
                        label = primaryLabel,
                        selected = true,
                        onClick = onPrimaryClick,
                    )
                }
                if (secondaryLabel != null && onSecondaryClick != null) {
                    ReelsAuroraChip(
                        label = secondaryLabel,
                        selected = false,
                        onClick = onSecondaryClick,
                    )
                }
            }
        }
    }
}

@Composable
private fun RemoteCategoryRow(
    category: FeedCategory,
    isSaved: Boolean,
    onOpen: () -> Unit,
    onPlay: () -> Unit,
    onToggleSave: () -> Unit,
) {
    val colors = AuroraTheme.colors
    val cardShape = RoundedCornerShape(16.dp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 4.dp)
            .collectorSurface(
                colors = colors,
                shape = cardShape,
                elevation = 4.dp,
            )
            .clickable(onClick = onOpen)
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val coverShape = RoundedCornerShape(10.dp)
        Box(
            modifier = Modifier
                .width(50.dp)
                .aspectRatio(3f / 4f)
                .clip(coverShape)
                .background(if (colors.isEInk) colors.surface else colors.cardBackground)
                .then(
                    if (colors.isEInk) {
                        Modifier.border(1.5.dp, colors.textPrimary, coverShape)
                    } else if (colors.isDark && colors.isAmoled) {
                        Modifier.border(1.dp, colors.textPrimary.copy(alpha = 0.10f), coverShape)
                    } else {
                        Modifier
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (!category.imageUrl.isNullOrBlank()) {
                AsyncImage(
                    model = category.imageUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Icon(
                    imageVector = Icons.Outlined.PhotoLibrary,
                    contentDescription = null,
                    tint = if (colors.isEInk) colors.textSecondary else colors.textSecondary.copy(alpha = 0.65f),
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 11.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(
                text = category.name,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Bold,
                color = colors.textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            category.itemCount?.let { count ->
                Text(
                    text = stringResource(MR.strings.reels_albums_items_count, count.toInt()),
                    fontSize = 11.sp,
                    color = colors.textSecondary,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            HeaderOpticalIconButton(
                icon = Icons.Filled.PlayArrow,
                contentDescription = stringResource(MR.strings.reels_album_play_as_feed),
                size = 36.dp,
                iconSize = 17.dp,
                onClick = onPlay,
            )
            HeaderOpticalIconButton(
                icon = if (isSaved) Icons.Filled.Check else Icons.Filled.Add,
                contentDescription = stringResource(
                    if (isSaved) MR.strings.reels_album_remove else MR.strings.reels_album_add,
                ),
                active = isSaved,
                size = 36.dp,
                iconSize = 17.dp,
                onClick = onToggleSave,
            )
        }
    }
}

@Composable
private fun RemoteGroupFooter(
    group: RemoteAlbumSourceGroup,
    onLoadMore: () -> Unit,
) {
    val colors = AuroraTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        when {
            group.isPageLoading -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = if (colors.isEInk) colors.textPrimary else colors.accent,
                    )
                    Text(
                        text = stringResource(MR.strings.reels_loading_more),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                    )
                }
            }
            group.pageError != null -> {
                Text(
                    text = if (group.pageRateLimitedUntil != null) {
                        stringResource(MR.strings.reels_albums_rate_limited_short)
                    } else {
                        group.pageError
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.error,
                )
                Spacer(modifier = Modifier.height(6.dp))
                ReelsAuroraChip(
                    label = stringResource(MR.strings.action_retry),
                    selected = true,
                    onClick = onLoadMore,
                )
            }
            group.pagination.canLoadMore -> {
                ReelsAuroraChip(
                    label = stringResource(MR.strings.reels_albums_load_more),
                    selected = false,
                    onClick = onLoadMore,
                )
            }
        }
    }
}
