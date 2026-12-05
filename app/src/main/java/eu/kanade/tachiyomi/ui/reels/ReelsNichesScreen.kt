package eu.kanade.tachiyomi.ui.reels

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.SortByAlpha
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import coil3.request.ImageRequest
import coil3.request.crossfade
import eu.kanade.presentation.theme.AuroraTheme
import eu.kanade.presentation.theme.auroraHeaderIconSurface
import eu.kanade.presentation.theme.resolveAuroraHeaderIconTint
import eu.kanade.tachiyomi.animesource.model.FeedCategory
import eu.kanade.tachiyomi.ui.home.LocalHomeHazeState
import eu.kanade.tachiyomi.ui.reels.components.ReelsAuroraChip
import eu.kanade.tachiyomi.ui.reels.components.ReelsAuroraGlowDivider
import eu.kanade.tachiyomi.ui.reels.components.ReelsAuroraSearchField
import eu.kanade.tachiyomi.ui.reels.components.ReelsAuroraTopBar
import eu.kanade.tachiyomi.ui.reels.components.ReelsErrorState
import eu.kanade.tachiyomi.ui.reels.components.reelsAuroraBackdrop
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.EmptyScreen
import tachiyomi.presentation.core.screens.LoadingScreen
import tachiyomi.presentation.core.util.LocalAppHaptics

/**
 * Category browser (contract v20) styled with Aurora Design: a 3:4 poster grid of the current
 * source's public category directory (`AnimeFeedBrowseSource.getBrowseCategories`). Tapping a cell
 * opens that category's feed as a NICHE-mode `ReelsFeedScreen`.
 */
data class ReelsNichesScreen(
    val sourceId: Long,
) : Screen {

    override val key: String
        get() = "ReelsNichesScreen:$sourceId"

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val model = rememberScreenModel { ReelsNichesScreenModel(sourceId = sourceId) }
        val state by model.state.collectAsStateWithLifecycle()
        val snackbarHostState = remember { SnackbarHostState() }
        val colors = AuroraTheme.colors

        LaunchedEffect(state.pageError) {
            state.pageError?.let { message ->
                snackbarHostState.showSnackbar(message)
                model.onPageErrorShown()
            }
        }

        Scaffold(
            containerColor = Color.Transparent,
            modifier = Modifier
                .fillMaxSize()
                .reelsAuroraBackdrop(colors),
            topBar = {
                ReelsAuroraTopBar(
                    title = stringResource(MR.strings.reels_niches),
                    onNavigateUp = navigator::pop,
                )
            },
            snackbarHost = { SnackbarHost(snackbarHostState) },
        ) { padding ->
            when {
                state.isLoading -> LoadingScreen()
                state.error != null && state.categories.isEmpty() ->
                    ReelsErrorState(message = state.error.orEmpty(), onRetry = model::retry)
                state.categories.isEmpty() ->
                    EmptyScreen(
                        stringRes = MR.strings.reels_niches_empty,
                        modifier = Modifier.fillMaxSize(),
                    )
                else -> {
                    val gridState = rememberLazyGridState()
                    val visible = state.visibleCategories
                    val nearEnd by remember {
                        derivedStateOf {
                            val last = gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
                            last >= state.visibleCategories.size - 4
                        }
                    }
                    LaunchedEffect(nearEnd, state.canLoadMore) {
                        if (nearEnd && state.canLoadMore) model.loadMore()
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(padding),
                    ) {
                        ReelsAuroraSearchField(
                            query = state.searchQuery,
                            onQueryChange = model::onSearchQueryChange,
                            placeholder = stringResource(MR.strings.reels_niches_search),
                            clearContentDescription = stringResource(MR.strings.action_clear),
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        )
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            item {
                                ReelsAuroraChip(
                                    label = stringResource(MR.strings.reels_niches_sort_default),
                                    icon = Icons.Outlined.Favorite,
                                    selected = state.sort == ReelsNichesSort.Default,
                                    onClick = { model.onSortChange(ReelsNichesSort.Default) },
                                )
                            }
                            item {
                                ReelsAuroraChip(
                                    label = stringResource(MR.strings.reels_niches_sort_name),
                                    icon = Icons.Outlined.SortByAlpha,
                                    selected = state.sort == ReelsNichesSort.Name,
                                    onClick = { model.onSortChange(ReelsNichesSort.Name) },
                                )
                            }
                            if (state.hasItemCounts) {
                                item {
                                    ReelsAuroraChip(
                                        label = stringResource(MR.strings.reels_niches_sort_count),
                                        icon = Icons.Outlined.VideoLibrary,
                                        selected = state.sort == ReelsNichesSort.MostVideos,
                                        onClick = { model.onSortChange(ReelsNichesSort.MostVideos) },
                                    )
                                }
                            }
                            if (state.savedAlbumIds.isNotEmpty() || state.savedOnly) {
                                item {
                                    ReelsAuroraChip(
                                        label = stringResource(MR.strings.reels_niches_filter_saved),
                                        icon = Icons.Outlined.Bookmark,
                                        selected = state.savedOnly,
                                        onClick = model::onToggleSavedOnly,
                                    )
                                }
                            }
                        }
                        ReelsAuroraGlowDivider(modifier = Modifier.padding(bottom = 6.dp))
                        if (visible.isEmpty()) {
                            EmptyScreen(
                                stringRes = MR.strings.reels_niches_search_empty,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                            )
                        } else {
                            LazyVerticalGrid(
                                columns = GridCells.Adaptive(110.dp),
                                state = gridState,
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                            ) {
                                items(visible, key = { it.id }) { category ->
                                    NicheCell(
                                        category = category,
                                        saved = category.id in state.savedAlbumIds,
                                        onToggleSaved = { model.toggleAlbumSaved(category) },
                                        onClick = {
                                            navigator.push(
                                                ReelsFeedScreen(
                                                    sourceId = sourceId,
                                                    nicheId = category.id,
                                                    nicheName = category.name,
                                                ),
                                            )
                                        },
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
private fun NicheCell(
    category: FeedCategory,
    saved: Boolean,
    onToggleSaved: () -> Unit,
    onClick: () -> Unit,
) {
    val colors = AuroraTheme.colors
    val appHaptics = LocalAppHaptics.current
    val shape = RoundedCornerShape(15.dp)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(3f / 4f)
            .clip(shape)
            .background(colors.cardBackground, shape)
            .then(
                if (colors.isEInk) {
                    Modifier.border(1.dp, colors.textPrimary, shape)
                } else {
                    Modifier
                },
            )
            .clickable {
                appHaptics.tap()
                onClick()
            },
    ) {
        AsyncImage(
            model = ImageRequest.Builder(LocalContext.current)
                .data(category.imageUrl)
                .crossfade(true)
                .build(),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )

        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(7.dp)
                .size(30.dp)
                .auroraHeaderIconSurface(
                    colors = colors,
                    shape = CircleShape,
                    hazeState = LocalHomeHazeState.current,
                    isPosterMode = true,
                    isActive = saved,
                )
                .clickable {
                    appHaptics.tap()
                    onToggleSaved()
                },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (saved) Icons.Filled.Check else Icons.Filled.Add,
                contentDescription = stringResource(MR.strings.reels_album_add),
                tint = resolveAuroraHeaderIconTint(colors = colors, isActive = saved),
                modifier = Modifier.size(16.dp),
            )
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .then(
                    if (colors.isEInk) {
                        Modifier
                            .background(colors.surface)
                            .border(0.5.dp, colors.textPrimary)
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    } else {
                        Modifier
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color.Transparent,
                                        Color(0xDE0A0C12),
                                    ),
                                ),
                            )
                            .padding(start = 8.dp, end = 8.dp, top = 22.dp, bottom = 8.dp)
                    },
                ),
        ) {
            Text(
                text = category.name,
                fontSize = 12.sp,
                lineHeight = 14.sp,
                fontWeight = FontWeight.Bold,
                color = if (colors.isEInk) colors.textPrimary else Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            category.itemCount?.let { count ->
                Text(
                    text = count.toString(),
                    fontSize = 10.sp,
                    lineHeight = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (colors.isEInk) colors.textSecondary else colors.accent,
                    maxLines = 1,
                )
            }
        }
    }
}
