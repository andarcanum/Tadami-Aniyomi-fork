package eu.kanade.tachiyomi.ui.reels

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cafe.adriel.voyager.core.model.rememberScreenModel
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import eu.kanade.presentation.components.AuroraFrostCancel
import eu.kanade.presentation.components.AuroraFrostConfirm
import eu.kanade.presentation.components.AuroraFrostDialog
import eu.kanade.presentation.entries.components.AuroraEntryDropdownMenu
import eu.kanade.presentation.entries.components.AuroraEntryDropdownMenuItem
import eu.kanade.presentation.theme.AuroraSurfaceLevel
import eu.kanade.presentation.theme.AuroraTheme
import eu.kanade.presentation.theme.auroraFloatingSurface
import eu.kanade.presentation.theme.auroraHeaderIconSurface
import eu.kanade.presentation.theme.resolveAuroraHeaderIconTint
import eu.kanade.presentation.theme.resolveAuroraSurfaceColor
import eu.kanade.tachiyomi.ui.home.LocalHomeHazeState
import eu.kanade.tachiyomi.ui.reels.components.ReelsAuroraChip
import eu.kanade.tachiyomi.ui.reels.components.ReelsAuroraIconButton
import eu.kanade.tachiyomi.ui.reels.components.ReelsAuroraTopBar
import eu.kanade.tachiyomi.ui.reels.components.reelsAuroraBackdrop
import eu.kanade.tachiyomi.ui.reels.components.reelsTactileSpringPress
import kotlinx.coroutines.launch
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.domain.reels.anime.model.ReelsFavorite
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.LocalAppHaptics

enum class FavoritesSort { DateDesc, DateAsc, Source }

class ReelsFavoritesScreen : Screen {

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val screenModel = rememberScreenModel { ReelsFavoritesScreenModel() }
        val state by screenModel.state.collectAsStateWithLifecycle()
        val colors = AuroraTheme.colors
        val snackbarHostState = remember { SnackbarHostState() }
        var sortOrdinal by rememberSaveable { mutableIntStateOf(FavoritesSort.DateDesc.ordinal) }
        val sort = FavoritesSort.entries[sortOrdinal]
        var confirmCleanup by remember { mutableStateOf(false) }

        Scaffold(
            containerColor = Color.Transparent,
            modifier = Modifier
                .fillMaxSize()
                .reelsAuroraBackdrop(colors),
            topBar = {
                ReelsAuroraTopBar(
                    title = stringResource(MR.strings.reels_favorites_title),
                    subtitle = if (state.favorites.isNotEmpty()) {
                        stringResource(MR.strings.reels_albums_items_count, state.favorites.size)
                    } else {
                        null
                    },
                    onNavigateUp = navigator::pop,
                    showGlowDivider = true,
                    actions = {
                        // User-initiated cleanup of rows whose source was uninstalled: user
                        // data is never auto-deleted, so the action is explicit + confirmed.
                        ReelsAuroraIconButton(
                            icon = Icons.Outlined.DeleteSweep,
                            contentDescription = stringResource(MR.strings.reels_cleanup_missing),
                            onClick = { confirmCleanup = true },
                        )
                        Box {
                            var menuOpen by remember { mutableStateOf(false) }
                            ReelsAuroraIconButton(
                                icon = Icons.AutoMirrored.Outlined.Sort,
                                contentDescription = stringResource(MR.strings.action_sort),
                                active = menuOpen,
                                onClick = { menuOpen = true },
                            )
                            FavoritesSortDropdown(
                                expanded = menuOpen,
                                onDismissRequest = { menuOpen = false },
                                onSelectSort = { selected ->
                                    sortOrdinal = selected.ordinal
                                    menuOpen = false
                                },
                            )
                        }
                    },
                )
            },
            snackbarHost = {
                ReelsVaultAuroraSnackbarHost(hostState = snackbarHostState)
            },
        ) { contentPadding ->
            ReelsFavoritesBody(
                state = state,
                sort = sort,
                contentPadding = contentPadding,
                snackbarHostState = snackbarHostState,
                showInlineControls = false,
                confirmCleanup = confirmCleanup,
                onRequestCleanup = { confirmCleanup = true },
                onDismissCleanup = { confirmCleanup = false },
                onSelectSort = { sortOrdinal = it.ordinal },
                onCleanup = { screenModel.cleanupMissingSources() },
                onRemoveFavorite = screenModel::removeFavorite,
                onRestoreFavorite = screenModel::restoreFavorite,
                onOpenFavorite = { fav ->
                    navigator.push(
                        ReelsFeedScreen(
                            sourceId = fav.sourceId,
                            offlinePlaylist = true,
                            playlistSort = sort,
                            initialVideoId = fav.videoId,
                        ),
                    )
                },
            )
        }
    }
}

/**
 * Embedded Favorites Contact Sheet tab for `ReelsVaultScreen`.
 */
@Composable
internal fun Screen.ReelsFavoritesVaultTabContent(contentPadding: PaddingValues) {
    val navigator = LocalNavigator.currentOrThrow
    val screenModel = rememberScreenModel { ReelsFavoritesScreenModel() }
    val state by screenModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var sortOrdinal by rememberSaveable { mutableIntStateOf(FavoritesSort.DateDesc.ordinal) }
    val sort = FavoritesSort.entries[sortOrdinal]
    var confirmCleanup by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize()) {
        ReelsFavoritesBody(
            state = state,
            sort = sort,
            contentPadding = contentPadding,
            snackbarHostState = snackbarHostState,
            showInlineControls = true,
            confirmCleanup = confirmCleanup,
            onRequestCleanup = { confirmCleanup = true },
            onDismissCleanup = { confirmCleanup = false },
            onSelectSort = { sortOrdinal = it.ordinal },
            onCleanup = { screenModel.cleanupMissingSources() },
            onRemoveFavorite = screenModel::removeFavorite,
            onRestoreFavorite = screenModel::restoreFavorite,
            onOpenFavorite = { fav ->
                navigator.push(
                    ReelsFeedScreen(
                        sourceId = fav.sourceId,
                        offlinePlaylist = true,
                        playlistSort = sort,
                        initialVideoId = fav.videoId,
                    ),
                )
            },
        )

        ReelsVaultAuroraSnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = contentPadding.calculateBottomPadding()),
        )
    }
}

@Composable
private fun ReelsFavoritesBody(
    state: ReelsFavoritesScreenModel.State,
    sort: FavoritesSort,
    contentPadding: PaddingValues,
    snackbarHostState: SnackbarHostState,
    showInlineControls: Boolean,
    confirmCleanup: Boolean,
    onRequestCleanup: () -> Unit,
    onDismissCleanup: () -> Unit,
    onSelectSort: (FavoritesSort) -> Unit,
    onCleanup: suspend () -> Int,
    onRemoveFavorite: (ReelsFavorite) -> Unit,
    onRestoreFavorite: (ReelsFavorite) -> Unit,
    onOpenFavorite: (ReelsFavorite) -> Unit,
) {
    val colors = AuroraTheme.colors
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val removedMessage = stringResource(MR.strings.reels_favorites_removed_snackbar)
    val undoLabel = stringResource(MR.strings.action_undo)

    val sorted = remember(state.favorites, sort) {
        when (sort) {
            FavoritesSort.DateDesc -> state.favorites.sortedByDescending { it.addedAt }
            FavoritesSort.DateAsc -> state.favorites.sortedBy { it.addedAt }
            FavoritesSort.Source -> state.favorites.sortedBy { it.sourceId }
        }
    }

    if (confirmCleanup) {
        AuroraFrostDialog(
            onDismiss = onDismissCleanup,
            title = stringResource(MR.strings.reels_cleanup_missing),
            innerScroll = false,
            footer = {
                AuroraFrostCancel(
                    label = stringResource(MR.strings.action_cancel),
                    onClick = onDismissCleanup,
                )
                AuroraFrostConfirm(
                    label = stringResource(MR.strings.action_remove),
                    onClick = {
                        onDismissCleanup()
                        scope.launch {
                            val removed = onCleanup()
                            snackbarHostState.showSnackbar(
                                context.stringResource(MR.strings.reels_cleanup_missing_done, removed),
                            )
                        }
                    },
                )
            },
        ) {
            Text(
                text = stringResource(MR.strings.reels_cleanup_missing_confirm),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
            )
        }
    }

    if (sorted.isEmpty()) {
        FavoritesEmptyState(
            modifier = Modifier
                .fillMaxSize()
                .padding(contentPadding),
        )
    } else {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(contentPadding),
        ) {
            if (showInlineControls) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    TnumCountPill(count = sorted.size)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box {
                            var menuOpen by remember { mutableStateOf(false) }
                            val sortLabel = when (sort) {
                                FavoritesSort.DateDesc -> stringResource(MR.strings.reels_sort_newest)
                                FavoritesSort.DateAsc -> stringResource(MR.strings.reels_sort_oldest)
                                FavoritesSort.Source -> stringResource(MR.strings.reels_sort_source)
                            }
                            ReelsAuroraChip(
                                label = sortLabel,
                                icon = Icons.AutoMirrored.Outlined.Sort,
                                selected = menuOpen,
                                onClick = { menuOpen = true },
                            )
                            FavoritesSortDropdown(
                                expanded = menuOpen,
                                onDismissRequest = { menuOpen = false },
                                onSelectSort = { selected ->
                                    onSelectSort(selected)
                                    menuOpen = false
                                },
                            )
                        }
                        ReelsAuroraIconButton(
                            icon = Icons.Outlined.DeleteSweep,
                            contentDescription = stringResource(MR.strings.reels_cleanup_missing),
                            onClick = onRequestCleanup,
                        )
                    }
                }
            }

            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 112.dp),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(2.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                contentPadding = PaddingValues(2.dp),
            ) {
                items(sorted, key = { it.videoId + ":" + it.sourceId }) { fav ->
                    SwipeToRemoveFavorite(
                        favorite = fav,
                        sourceName = state.sourceNames[fav.sourceId],
                        onRemove = {
                            onRemoveFavorite(fav)
                            scope.launch {
                                val result = snackbarHostState.showSnackbar(
                                    message = removedMessage,
                                    actionLabel = undoLabel,
                                )
                                if (result == SnackbarResult.ActionPerformed) {
                                    onRestoreFavorite(fav)
                                }
                            }
                        },
                        onClick = { onOpenFavorite(fav) },
                    )
                }
            }
        }
    }
}

@Composable
private fun FavoritesSortDropdown(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    onSelectSort: (FavoritesSort) -> Unit,
) {
    AuroraEntryDropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
    ) {
        AuroraEntryDropdownMenuItem(
            text = stringResource(MR.strings.reels_sort_newest),
            onClick = { onSelectSort(FavoritesSort.DateDesc) },
        )
        AuroraEntryDropdownMenuItem(
            text = stringResource(MR.strings.reels_sort_oldest),
            onClick = { onSelectSort(FavoritesSort.DateAsc) },
        )
        AuroraEntryDropdownMenuItem(
            text = stringResource(MR.strings.reels_sort_source),
            onClick = { onSelectSort(FavoritesSort.Source) },
        )
    }
}

@Composable
private fun TnumCountPill(count: Int) {
    val colors = AuroraTheme.colors
    val shape = RoundedCornerShape(999.dp)
    val bgColor = when {
        colors.isEInk -> colors.surface
        colors.isDark && colors.isAmoled -> colors.background
        colors.isDark -> colors.cardBackground
        else -> resolveAuroraSurfaceColor(colors, AuroraSurfaceLevel.Strong)
    }
    Box(
        modifier = Modifier
            .auroraFloatingSurface(colors = colors, level = AuroraSurfaceLevel.Subtle, shape = shape)
            .clip(shape)
            .background(bgColor, shape)
            .then(
                when {
                    colors.isEInk -> Modifier.border(1.5.dp, colors.textPrimary, shape)
                    colors.isDark && colors.isAmoled -> Modifier.border(
                        1.dp,
                        colors.textPrimary.copy(alpha = 0.12f),
                        shape,
                    )
                    else -> Modifier
                },
            )
            .padding(horizontal = 10.dp, vertical = 5.dp),
    ) {
        Text(
            text = stringResource(MR.strings.reels_albums_items_count, count),
            color = colors.textPrimary,
            style = TextStyle(
                fontSize = 12.sp,
                lineHeight = 14.sp,
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum",
            ),
            maxLines = 1,
        )
    }
}

@Composable
private fun SwipeToRemoveFavorite(
    favorite: ReelsFavorite,
    sourceName: String?,
    onRemove: () -> Unit,
    onClick: () -> Unit,
) {
    val colors = AuroraTheme.colors
    val cellShape = RoundedCornerShape(4.dp)
    // material3 1.4: confirmValueChange is deprecated without replacement — handle the swipe
    // outcome by observing currentValue (same pattern as NovelDictionaryHistoryScreen).
    val dismissState = rememberSwipeToDismissBoxState()
    LaunchedEffect(dismissState.currentValue) {
        if (dismissState.currentValue == SwipeToDismissBoxValue.EndToStart) {
            onRemove()
        }
    }
    SwipeToDismissBox(
        state = dismissState,
        // One-directional removal (end-to-start only): the accidental edge-swipe from the
        // left edge is the navigation gesture and must not delete favorites.
        enableDismissFromStartToEnd = false,
        enableDismissFromEndToStart = true,
        backgroundContent = {
            val bgColor = when {
                colors.isEInk -> colors.surface
                colors.isDark && colors.isAmoled -> colors.background
                else -> colors.error.copy(alpha = 0.18f)
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(cellShape)
                    .background(bgColor, cellShape)
                    .then(
                        when {
                            colors.isEInk -> Modifier.border(1.5.dp, colors.textPrimary, cellShape)
                            colors.isDark && colors.isAmoled -> Modifier.border(
                                1.dp,
                                colors.error.copy(alpha = 0.45f),
                                cellShape,
                            )
                            else -> Modifier
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.Delete,
                    contentDescription = null,
                    tint = if (colors.isEInk) colors.textPrimary else colors.error,
                )
            }
        },
    ) {
        FavoriteCell(favorite = favorite, sourceName = sourceName, onClick = onClick)
    }
}

@Composable
private fun FavoriteCell(
    favorite: ReelsFavorite,
    sourceName: String?,
    onClick: () -> Unit,
) {
    val colors = AuroraTheme.colors
    val appHaptics = LocalAppHaptics.current
    val cellShape = RoundedCornerShape(4.dp)
    val interactionSource = remember { MutableInteractionSource() }
    val durationLabel = remember(favorite.durationSec) {
        formatReelsDuration(favorite.durationSec?.toFloat())
    }
    val cellBg = when {
        colors.isEInk -> colors.surface
        colors.isDark && colors.isAmoled -> colors.background
        colors.isDark -> colors.cardBackground
        else -> resolveAuroraSurfaceColor(colors, AuroraSurfaceLevel.Strong)
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(3f / 4f)
            .reelsTactileSpringPress(interactionSource = interactionSource, isEInk = colors.isEInk)
            .auroraFloatingSurface(colors = colors, level = AuroraSurfaceLevel.Subtle, shape = cellShape)
            .clip(cellShape)
            .background(cellBg, cellShape)
            .then(
                when {
                    colors.isEInk -> Modifier.border(1.5.dp, colors.textPrimary, cellShape)
                    colors.isDark && colors.isAmoled -> Modifier.border(
                        1.dp,
                        colors.textPrimary.copy(alpha = 0.12f),
                        cellShape,
                    )
                    else -> Modifier
                },
            )
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                onClick = {
                    appHaptics.tap()
                    onClick()
                },
            ),
    ) {
        val poster = favorite.posterUrlVertical ?: favorite.posterUrl
        AsyncImage(
            model = ImageRequest.Builder(LocalContext.current)
                .data(poster)
                .crossfade(!colors.isEInk)
                .build(),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )

        if (durationLabel != null) {
            val badgeShape = RoundedCornerShape(4.dp)
            val badgeBg = if (colors.isEInk) colors.surface else colors.background.copy(alpha = 0.78f)
            val badgeText = if (colors.isEInk) colors.textPrimary else colors.textPrimary
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp)
                    .clip(badgeShape)
                    .background(badgeBg, badgeShape)
                    .then(
                        if (colors.isEInk) {
                            Modifier.border(1.dp, colors.textPrimary, badgeShape)
                        } else {
                            Modifier
                        },
                    )
                    .padding(horizontal = 4.dp, vertical = 2.dp),
            ) {
                Text(
                    text = durationLabel,
                    color = badgeText,
                    style = TextStyle(
                        fontSize = 10.sp,
                        lineHeight = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum",
                    ),
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .then(
                    if (colors.isEInk) {
                        Modifier
                            .background(colors.surface)
                            .border(1.dp, colors.textPrimary)
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                    } else {
                        Modifier
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color.Transparent,
                                        Color.Black.copy(alpha = 0.80f),
                                    ),
                                ),
                            )
                            .padding(start = 6.dp, end = 6.dp, top = 16.dp, bottom = 5.dp)
                    },
                ),
        ) {
            Text(
                text = favorite.author?.let { "@$it" }
                    ?: favorite.title
                    ?: stringResource(MR.strings.reels_default_video_title),
                color = if (colors.isEInk) colors.textPrimary else Color.White,
                fontSize = 11.sp,
                lineHeight = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            // The source plugin was uninstalled: show an explicit fallback instead of
            // silently dropping the line (approved design).
            Text(
                text = sourceName ?: stringResource(MR.strings.reels_unknown_source),
                color = when {
                    colors.isEInk -> colors.textSecondary
                    sourceName != null -> colors.accent
                    else -> colors.warning
                },
                fontSize = 10.sp,
                lineHeight = 12.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun FavoritesEmptyState(modifier: Modifier = Modifier) {
    val colors = AuroraTheme.colors
    val cardShape = RoundedCornerShape(22.dp)
    val cardBg = when {
        colors.isEInk -> colors.surface
        colors.isDark && colors.isAmoled -> colors.background
        colors.isDark -> colors.cardBackground
        else -> resolveAuroraSurfaceColor(colors, AuroraSurfaceLevel.Strong)
    }

    Box(
        modifier = modifier.padding(horizontal = 24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 360.dp)
                .auroraFloatingSurface(colors = colors, level = AuroraSurfaceLevel.Glass, shape = cardShape)
                .clip(cardShape)
                .background(cardBg, cardShape)
                .then(
                    when {
                        colors.isEInk -> Modifier.border(1.5.dp, colors.textPrimary, cardShape)
                        colors.isDark && colors.isAmoled -> Modifier.border(
                            1.dp,
                            colors.textPrimary.copy(alpha = 0.12f),
                            cardShape,
                        )
                        else -> Modifier
                    },
                )
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .auroraHeaderIconSurface(
                        colors = colors,
                        shape = CircleShape,
                        hazeState = LocalHomeHazeState.current,
                        isActive = false,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.FavoriteBorder,
                    contentDescription = null,
                    tint = resolveAuroraHeaderIconTint(colors = colors, isActive = false),
                    modifier = Modifier.size(26.dp),
                )
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = stringResource(MR.strings.reels_favorites_empty),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = colors.textPrimary,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(MR.strings.reels_favorites_empty_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
internal fun ReelsVaultAuroraSnackbarHost(
    hostState: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    val colors = AuroraTheme.colors
    val shape = RoundedCornerShape(14.dp)
    val containerColor = when {
        colors.isEInk -> colors.surface
        colors.isDark && colors.isAmoled -> colors.background
        colors.isDark -> colors.surface
        else -> resolveAuroraSurfaceColor(colors, AuroraSurfaceLevel.Strong)
    }

    SnackbarHost(
        hostState = hostState,
        modifier = modifier,
    ) { data ->
        Snackbar(
            shape = shape,
            containerColor = containerColor,
            contentColor = colors.textPrimary,
            modifier = Modifier
                .padding(horizontal = 14.dp, vertical = 10.dp)
                .auroraFloatingSurface(colors = colors, level = AuroraSurfaceLevel.Strong, shape = shape)
                .then(
                    when {
                        colors.isEInk -> Modifier.border(
                            BorderStroke(1.5.dp, colors.textPrimary),
                            shape,
                        )
                        colors.isDark && colors.isAmoled -> Modifier.border(
                            BorderStroke(1.dp, colors.textPrimary.copy(alpha = 0.14f)),
                            shape,
                        )
                        else -> Modifier
                    },
                ),
            action = data.visuals.actionLabel?.let { label ->
                {
                    TextButton(onClick = { data.performAction() }) {
                        Text(
                            text = label,
                            color = if (colors.isEInk) colors.textPrimary else colors.accent,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            },
        ) {
            Text(
                text = data.visuals.message,
                color = colors.textPrimary,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}
