package eu.kanade.tachiyomi.ui.reels

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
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
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cafe.adriel.voyager.core.model.rememberScreenModel
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import coil3.compose.AsyncImage
import eu.kanade.presentation.browse.components.chromeAccentDetails
import eu.kanade.presentation.components.AuroraFrostCancel
import eu.kanade.presentation.components.AuroraFrostConfirm
import eu.kanade.presentation.components.AuroraFrostDialog
import eu.kanade.presentation.theme.AuroraTheme
import eu.kanade.presentation.theme.auroraHeaderIconSurface
import eu.kanade.presentation.theme.resolveAuroraHeaderIconTint
import eu.kanade.tachiyomi.animesource.model.AlbumSearchOrder
import eu.kanade.tachiyomi.animesource.model.FeedCategory
import eu.kanade.tachiyomi.ui.home.LocalHomeHazeState
import eu.kanade.tachiyomi.ui.reels.components.ReelsAuroraChip
import eu.kanade.tachiyomi.ui.reels.components.ReelsAuroraGlowDivider
import eu.kanade.tachiyomi.ui.reels.components.ReelsAuroraIconButton
import eu.kanade.tachiyomi.ui.reels.components.ReelsAuroraSearchField
import eu.kanade.tachiyomi.ui.reels.components.ReelsAuroraTopBar
import eu.kanade.tachiyomi.ui.reels.components.ReelsLoginDialog
import eu.kanade.tachiyomi.ui.reels.components.reelsAuroraBackdrop
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.domain.reels.anime.model.ReelsAlbum
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.EmptyScreen
import tachiyomi.presentation.core.screens.EmptyScreenAction
import tachiyomi.presentation.core.util.LocalAppHaptics

/**
 * Unified cross-plugin Reels Albums hub styled with Aurora Design:
 * - Saved tab aggregates local saved albums from every plugin (`ReelsAlbumRepository.subscribeAll`),
 *   showing plugin source badges/icons, source filter chips, search, sort, and missing-source cleanup.
 * - Discover tab fans out browse (`AnimeFeedBrowseSource`), album search (`AnimeAlbumSearchSource`),
 *   and inline search order switching (`AnimeAlbumSearchOrderSource`, contract v32) directly below
 *   the search bar without visiting extension settings.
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
            AuroraFrostDialog(
                onDismiss = { confirmCleanup = false },
                title = stringResource(MR.strings.reels_cleanup_missing),
                footer = {
                    AuroraFrostCancel(
                        label = stringResource(MR.strings.action_cancel),
                        onClick = { confirmCleanup = false },
                    )
                    AuroraFrostConfirm(
                        label = stringResource(MR.strings.action_remove),
                        onClick = {
                            confirmCleanup = false
                            screenModel.cleanupMissingSources()
                        },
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
                .reelsAuroraBackdrop(colors),
            topBar = {
                ReelsAuroraTopBar(
                    title = stringResource(MR.strings.reels_albums),
                    onNavigateUp = navigator::pop,
                    actions = {
                        if (selectedTab == ReelsAlbumsTab.Saved) {
                            Box {
                                ReelsAuroraIconButton(
                                    icon = Icons.AutoMirrored.Outlined.Sort,
                                    contentDescription = stringResource(MR.strings.action_sort),
                                    onClick = { showSortMenu = true },
                                )
                                DropdownMenu(
                                    expanded = showSortMenu,
                                    onDismissRequest = { showSortMenu = false },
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
                                            trailingIcon = if (state.savedSort == option) {
                                                { Icon(Icons.Filled.Check, contentDescription = null) }
                                            } else {
                                                null
                                            },
                                            onClick = {
                                                screenModel.setSavedSort(option)
                                                showSortMenu = false
                                            },
                                        )
                                    }
                                }
                            }
                            if (state.missingSourceIds.isNotEmpty()) {
                                ReelsAuroraIconButton(
                                    icon = Icons.Outlined.DeleteSweep,
                                    contentDescription = stringResource(MR.strings.reels_cleanup_missing),
                                    iconTint = colors.error,
                                    onClick = { confirmCleanup = true },
                                )
                            }
                            ReelsAuroraIconButton(
                                icon = Icons.Filled.Add,
                                contentDescription = stringResource(MR.strings.reels_album_add),
                                onClick = { selectedTab = ReelsAlbumsTab.Discover },
                            )
                        } else {
                            ReelsAuroraIconButton(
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
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
            ) {
                AlbumsModeTabsRow(
                    selectedTab = selectedTab,
                    savedCount = state.savedAlbums.size,
                    onSelectTab = { selectedTab = it },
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
                        onDiscoverClick = { selectedTab = ReelsAlbumsTab.Discover },
                    )

                    ReelsAlbumsTab.Discover -> DiscoverAlbumsTabContent(
                        state = state,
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
    }
}

@Composable
private fun AlbumsModeTabsRow(
    selectedTab: ReelsAlbumsTab,
    savedCount: Int,
    onSelectTab: (ReelsAlbumsTab) -> Unit,
) {
    val colors = AuroraTheme.colors
    val chrome = chromeAccentDetails()
    val appHaptics = LocalAppHaptics.current
    val pillShape = RoundedCornerShape(999.dp)
    val containerBg = when {
        colors.isEInk -> colors.surface
        colors.isDark -> Color.White.copy(alpha = 0.05f)
        else -> Color.White.copy(alpha = 0.55f)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 6.dp)
            .clip(pillShape)
            .background(containerBg, pillShape)
            .then(
                if (colors.isEInk) {
                    Modifier.border(1.dp, colors.textPrimary, pillShape)
                } else {
                    Modifier.border(
                        width = 1.dp,
                        brush = Brush.verticalGradient(
                            if (colors.isDark) {
                                listOf(Color.White.copy(alpha = 0.18f), Color.White.copy(alpha = 0.04f))
                            } else {
                                listOf(Color.Black.copy(alpha = 0.10f), Color.Black.copy(alpha = 0.04f))
                            },
                        ),
                        shape = pillShape,
                    )
                },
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
                else -> Color.White
            }
            Box(modifier = Modifier.weight(1f)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(pillShape)
                        .then(
                            when {
                                !selected -> Modifier
                                colors.isEInk -> Modifier.background(colors.textPrimary, pillShape)
                                else -> Modifier
                                    .background(
                                        brush = Brush.linearGradient(
                                            listOf(
                                                colors.accent.copy(alpha = 0.48f),
                                                lerp(colors.accent, Color.Black, 0.45f).copy(alpha = 0.52f),
                                            ),
                                        ),
                                        shape = pillShape,
                                    )
                                    .border(1.dp, colors.accent.copy(alpha = 0.65f), pillShape)
                            },
                        )
                        .clickable {
                            appHaptics.tap()
                            onSelectTab(tab)
                        }
                        .padding(vertical = 9.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = title,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = contentColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (selected && !colors.isEInk) {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .clip(pillShape),
                    ) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .fillMaxWidth()
                                .height(2.dp)
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(
                                            Color.Transparent,
                                            chrome.copy(alpha = 0.65f),
                                            Color.Transparent,
                                        ),
                                    ),
                                ),
                        )
                    }
                }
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
    onSearchQueryChange: (String) -> Unit,
    onOpenAlbum: (ReelsAlbum) -> Unit,
    onPlayAlbum: (ReelsAlbum) -> Unit,
    onRemoveAlbum: (ReelsAlbum) -> Unit,
    onDiscoverClick: () -> Unit,
) {
    val visible = state.visibleSavedAlbums
    Column(modifier = Modifier.fillMaxSize()) {
        if (state.savedAlbums.isNotEmpty() || state.savedSearchQuery.isNotEmpty()) {
            ReelsAuroraSearchField(
                query = state.savedSearchQuery,
                onQueryChange = onSearchQueryChange,
                placeholder = stringResource(MR.strings.reels_albums_search_hint),
                clearContentDescription = stringResource(MR.strings.action_clear),
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
            )
        }
        when {
            state.savedAlbums.isEmpty() -> {
                EmptyScreen(
                    stringRes = MR.strings.reels_albums_empty,
                    modifier = Modifier.weight(1f),
                    actions = kotlinx.collections.immutable.persistentListOf(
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
                    modifier = Modifier.weight(1f),
                )
            }
            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(
                        items = visible,
                        key = { "${it.sourceId}:${it.albumId}" },
                    ) { album ->
                        val sourceName = state.sourceNames[album.sourceId]
                            ?: stringResource(MR.strings.reels_unknown_source)
                        val isMissing = album.sourceId in state.missingSourceIds
                        SavedAlbumRow(
                            album = album,
                            sourceName = sourceName,
                            sourceIcon = state.sourceIcons[album.sourceId],
                            isMissingSource = isMissing,
                            onOpen = { onOpenAlbum(album) },
                            onPlay = { onPlayAlbum(album) },
                            onRemove = { onRemoveAlbum(album) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DiscoverAlbumsTabContent(
    state: ReelsAlbumsScreenModel.State,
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

    // If a single order-capable group is visible (e.g. user selected Erome or BAlbums chip),
    // hoist its order pills directly below the search bar for zero-scroll access.
    val orderCapableGroups = groups.filter { it.searchOrders.isNotEmpty() }
    val hoistedOrderGroup = orderCapableGroups.singleOrNull()

    Column(modifier = Modifier.fillMaxSize()) {
        ReelsAuroraSearchField(
            query = state.remoteSearchQuery,
            onQueryChange = onSearchQueryChange,
            onSubmit = onSearchSubmit,
            placeholder = stringResource(MR.strings.reels_albums_search_hint),
            clearContentDescription = stringResource(MR.strings.action_clear),
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
        )

        if (hoistedOrderGroup != null) {
            InlineSearchOrderBar(
                orders = hoistedOrderGroup.searchOrders,
                selectedOrderId = hoistedOrderGroup.selectedSearchOrderId,
                onSelectOrder = { orderId -> onSelectSearchOrder(hoistedOrderGroup.sourceId, orderId) },
            )
        }

        ReelsAuroraGlowDivider(modifier = Modifier.padding(top = 4.dp, bottom = 4.dp))

        if (groups.isEmpty() && !state.isRemoteRefreshing) {
            EmptyScreen(
                stringRes = MR.strings.reels_albums_no_plugins,
                modifier = Modifier.weight(1f),
            )
            return
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 18.dp),
        ) {
            groups.forEach { group ->
                item(key = "header:${group.sourceId}") {
                    RemoteSourceHeader(
                        group = group,
                        icon = state.sourceIcons[group.sourceId],
                        onRetry = { onRetrySource(group.sourceId) },
                    )
                }

                // When multiple order-capable plugins are shown at once ("All"), render per-source
                // inline order pills directly under each plugin's header.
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
private fun SavedAlbumRow(
    album: ReelsAlbum,
    sourceName: String,
    sourceIcon: ImageBitmap?,
    isMissingSource: Boolean,
    onOpen: () -> Unit,
    onPlay: () -> Unit,
    onRemove: () -> Unit,
) {
    val colors = AuroraTheme.colors
    val chrome = chromeAccentDetails()
    val cardShape = RoundedCornerShape(16.dp)
    val cardBg = when {
        colors.isEInk -> colors.surface
        colors.isDark -> Color.White.copy(alpha = 0.06f)
        else -> Color.White.copy(alpha = 0.72f)
    }

    Box(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(cardShape)
                .background(cardBg, cardShape)
                .then(
                    if (colors.isEInk) {
                        Modifier.border(1.dp, colors.textPrimary, cardShape)
                    } else {
                        Modifier
                    },
                )
                .clickable(onClick = onOpen)
                .padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(width = 54.dp, height = 68.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(colors.cardBackground),
                contentAlignment = Alignment.Center,
            ) {
                AsyncImage(
                    model = album.coverUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 11.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Text(
                    text = album.name,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                SourceBadgePill(
                    sourceName = sourceName,
                    sourceIcon = sourceIcon,
                    isMissing = isMissingSource,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MiniGlassActionButton(
                    icon = Icons.Filled.PlayArrow,
                    contentDescription = stringResource(MR.strings.reels_album_play_as_feed),
                    onClick = onPlay,
                )
                MiniGlassActionButton(
                    icon = Icons.Outlined.DeleteOutline,
                    contentDescription = stringResource(MR.strings.reels_album_remove),
                    onClick = onRemove,
                )
            }
        }
        if (!colors.isEInk) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clip(cardShape),
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .height(2.dp)
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    Color.Transparent,
                                    chrome.copy(alpha = 0.40f),
                                    Color.Transparent,
                                ),
                            ),
                        ),
                )
            }
        }
    }
}

@Composable
private fun MiniGlassActionButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    active: Boolean = false,
) {
    val colors = AuroraTheme.colors
    val appHaptics = LocalAppHaptics.current
    Box(
        modifier = Modifier
            .size(36.dp)
            .auroraHeaderIconSurface(
                colors = colors,
                shape = CircleShape,
                hazeState = LocalHomeHazeState.current,
                isActive = active,
            )
            .clickable {
                appHaptics.tap()
                onClick()
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = resolveAuroraHeaderIconTint(colors = colors, isActive = active),
            modifier = Modifier.size(17.dp),
        )
    }
}

@Composable
private fun SourceBadgePill(
    sourceName: String,
    sourceIcon: ImageBitmap?,
    isMissing: Boolean,
) {
    val colors = AuroraTheme.colors
    val bgColor = when {
        isMissing -> colors.error.copy(alpha = 0.18f)
        colors.isEInk -> colors.cardBackground
        colors.isDark -> Color.White.copy(alpha = 0.08f)
        else -> colors.cardBackground
    }
    val textColor = if (isMissing) colors.error else colors.textSecondary
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(bgColor)
            .then(
                if (colors.isEInk || isMissing) {
                    Modifier.border(
                        0.5.dp,
                        if (isMissing) colors.error.copy(alpha = 0.45f) else colors.divider,
                        RoundedCornerShape(999.dp),
                    )
                } else {
                    Modifier
                },
            )
            .padding(horizontal = 7.dp, vertical = 2.dp),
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
private fun RemoteSourceHeader(
    group: RemoteAlbumSourceGroup,
    icon: ImageBitmap?,
    onRetry: () -> Unit,
) {
    val colors = AuroraTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 12.dp, top = 12.dp, bottom = 6.dp),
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
            fontSize = 13.5.sp,
            fontWeight = FontWeight.ExtraBold,
            color = colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (group.status !is RemoteSourceStatus.Loading) {
            MiniGlassActionButton(
                icon = Icons.Filled.Refresh,
                contentDescription = stringResource(MR.strings.action_entry_refresh),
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
    val bg = when {
        colors.isEInk -> colors.surface
        colors.isDark -> Color.White.copy(alpha = 0.08f)
        else -> Color.White.copy(alpha = 0.84f)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 4.dp)
            .clip(shape)
            .background(bg, shape)
            .border(1.dp, if (colors.isEInk) colors.textPrimary else colors.divider, shape)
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
    val chrome = chromeAccentDetails()
    val cardShape = RoundedCornerShape(16.dp)
    val cardBg = when {
        colors.isEInk -> colors.surface
        colors.isDark -> Color.White.copy(alpha = 0.06f)
        else -> Color.White.copy(alpha = 0.72f)
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 4.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(cardShape)
                .background(cardBg, cardShape)
                .then(
                    if (colors.isEInk) {
                        Modifier.border(1.dp, colors.textPrimary, cardShape)
                    } else {
                        Modifier
                    },
                )
                .clickable(onClick = onOpen)
                .padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(width = 50.dp, height = 64.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.cardBackground),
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
                        tint = colors.textSecondary.copy(alpha = 0.65f),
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
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MiniGlassActionButton(
                    icon = Icons.Filled.PlayArrow,
                    contentDescription = stringResource(MR.strings.reels_album_play_as_feed),
                    onClick = onPlay,
                )
                MiniGlassActionButton(
                    icon = if (isSaved) Icons.Filled.Check else Icons.Filled.Add,
                    contentDescription = stringResource(
                        if (isSaved) MR.strings.reels_album_remove else MR.strings.reels_album_add,
                    ),
                    active = isSaved,
                    onClick = onToggleSave,
                )
            }
        }
        if (!colors.isEInk) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clip(cardShape),
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .height(2.dp)
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    Color.Transparent,
                                    chrome.copy(alpha = 0.40f),
                                    Color.Transparent,
                                ),
                            ),
                        ),
                )
            }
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
