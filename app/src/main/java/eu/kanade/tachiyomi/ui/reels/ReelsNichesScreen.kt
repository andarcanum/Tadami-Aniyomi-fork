package eu.kanade.tachiyomi.ui.reels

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
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material.icons.outlined.SortByAlpha
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.graphics.vector.ImageVector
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
import eu.kanade.presentation.theme.AuroraSurfaceLevel
import eu.kanade.presentation.theme.AuroraTheme
import eu.kanade.presentation.theme.auroraFloatingSurface
import eu.kanade.presentation.theme.auroraHeaderIconSurface
import eu.kanade.presentation.theme.resolveAuroraHeaderIconTint
import eu.kanade.presentation.theme.resolveAuroraSurfaceColor
import eu.kanade.tachiyomi.animesource.model.FeedCategory
import eu.kanade.tachiyomi.ui.home.LocalHomeHazeState
import eu.kanade.tachiyomi.ui.reels.components.ReelsAuroraChip
import eu.kanade.tachiyomi.ui.reels.components.ReelsAuroraGlowDivider
import eu.kanade.tachiyomi.ui.reels.components.ReelsAuroraSearchField
import eu.kanade.tachiyomi.ui.reels.components.ReelsAuroraTopBar
import eu.kanade.tachiyomi.ui.reels.components.ReelsErrorState
import eu.kanade.tachiyomi.ui.reels.components.reelsAuroraBackdrop
import eu.kanade.tachiyomi.ui.reels.components.reelsTactileSpringPress
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.LocalAppHaptics

/**
 * Category browser (contract v20) styled with Aurora Editorial Magazine Grid:
 * adaptive 4:5 poster cards of the current source's public category directory
 * (`AnimeFeedBrowseSource.getBrowseCategories`). Tapping a cell opens that category's
 * feed as a NICHE-mode `ReelsFeedScreen`.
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
                    subtitle = if (state.categories.isNotEmpty()) {
                        state.visibleCategories.size.toString()
                    } else {
                        null
                    },
                    onNavigateUp = navigator::pop,
                )
            },
            snackbarHost = { ReelsVaultAuroraSnackbarHost(hostState = snackbarHostState) },
        ) { padding ->
            when {
                state.isLoading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(padding),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(
                            color = if (colors.isEInk) colors.textPrimary else colors.accent,
                        )
                    }
                }
                state.error != null && state.categories.isEmpty() ->
                    ReelsErrorState(
                        message = state.error.orEmpty(),
                        onRetry = model::retry,
                        modifier = Modifier.padding(padding),
                    )
                state.categories.isEmpty() ->
                    NichesEmptyState(
                        icon = Icons.Outlined.Explore,
                        message = stringResource(MR.strings.reels_niches_empty),
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(padding),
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

                        NichesSegmentedToggle(
                            savedOnly = state.savedOnly,
                            savedCount = state.savedAlbumIds.size,
                            totalCount = state.categories.size,
                            onSelectSavedOnly = { targetSavedOnly ->
                                if (state.savedOnly != targetSavedOnly) {
                                    model.onToggleSavedOnly()
                                }
                            },
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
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
                        }

                        ReelsAuroraGlowDivider(modifier = Modifier.padding(bottom = 6.dp))

                        if (visible.isEmpty()) {
                            NichesEmptyState(
                                icon = Icons.Outlined.SearchOff,
                                message = stringResource(MR.strings.reels_niches_search_empty),
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                            )
                        } else {
                            LazyVerticalGrid(
                                columns = GridCells.Adaptive(minSize = 152.dp),
                                state = gridState,
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                            ) {
                                items(visible, key = { it.id }) { category ->
                                    NichePosterCard(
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
private fun NichesSegmentedToggle(
    savedOnly: Boolean,
    savedCount: Int,
    totalCount: Int,
    onSelectSavedOnly: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = AuroraTheme.colors
    val containerShape = RoundedCornerShape(14.dp)
    val segmentShape = RoundedCornerShape(11.dp)
    val containerColor = when {
        colors.isEInk -> colors.surface
        colors.isDark && colors.isAmoled -> colors.surface
        colors.isDark -> colors.textPrimary.copy(alpha = 0.06f)
        else -> resolveAuroraSurfaceColor(colors, AuroraSurfaceLevel.Subtle)
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(containerShape)
            .background(containerColor, containerShape)
            .then(
                when {
                    colors.isEInk -> Modifier.border(1.5.dp, colors.textPrimary, containerShape)
                    colors.isDark && colors.isAmoled -> Modifier.border(
                        1.dp,
                        colors.textPrimary.copy(alpha = 0.12f),
                        containerShape,
                    )
                    else -> Modifier
                },
            )
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        NichesSegmentedOption(
            label = stringResource(MR.strings.all),
            count = totalCount,
            selected = !savedOnly,
            shape = segmentShape,
            onClick = { onSelectSavedOnly(false) },
            modifier = Modifier.weight(1f),
        )
        NichesSegmentedOption(
            label = stringResource(MR.strings.reels_following),
            count = savedCount,
            selected = savedOnly,
            shape = segmentShape,
            onClick = { onSelectSavedOnly(true) },
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun NichesSegmentedOption(
    label: String,
    count: Int,
    selected: Boolean,
    shape: RoundedCornerShape,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = AuroraTheme.colors
    val appHaptics = LocalAppHaptics.current
    val interactionSource = remember { MutableInteractionSource() }

    val backgroundColor = when {
        colors.isEInk && selected -> colors.textPrimary
        colors.isEInk -> Color.Transparent
        selected && colors.isDark -> colors.accent.copy(alpha = 0.22f)
        selected -> colors.accent.copy(alpha = 0.14f)
        else -> Color.Transparent
    }
    val labelColor = when {
        colors.isEInk && selected -> colors.background
        colors.isEInk -> colors.textPrimary
        selected && colors.isDark -> colors.textPrimary
        selected -> colors.accent
        else -> colors.textSecondary
    }
    val countColor = when {
        colors.isEInk && selected -> colors.background.copy(alpha = 0.85f)
        colors.isEInk -> colors.textSecondary
        selected -> colors.accent
        else -> colors.textSecondary.copy(alpha = 0.80f)
    }

    Row(
        modifier = modifier
            .height(34.dp)
            .reelsTactileSpringPress(interactionSource = interactionSource, isEInk = colors.isEInk)
            .clip(shape)
            .background(backgroundColor, shape)
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                onClick = {
                    appHaptics.tap()
                    onClick()
                },
            )
            .padding(horizontal = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
            color = labelColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (count > 0) {
            Text(
                text = count.toString(),
                style = TextStyle(
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum",
                ),
                color = countColor,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun NichePosterCard(
    category: FeedCategory,
    saved: Boolean,
    onToggleSaved: () -> Unit,
    onClick: () -> Unit,
) {
    val colors = AuroraTheme.colors
    val appHaptics = LocalAppHaptics.current
    val interactionSource = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(16.dp)
    val baseFill = when {
        colors.isEInk -> colors.surface
        colors.isDark && colors.isAmoled -> colors.background
        else -> colors.cardBackground
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(4f / 5f)
            .reelsTactileSpringPress(interactionSource = interactionSource, isEInk = colors.isEInk)
            .auroraFloatingSurface(colors = colors, level = AuroraSurfaceLevel.Glass, shape = shape)
            .clip(shape)
            .background(baseFill, shape)
            .then(
                when {
                    colors.isEInk -> Modifier.border(1.5.dp, colors.textPrimary, shape)
                    colors.isDark && colors.isAmoled -> Modifier.border(
                        1.dp,
                        colors.textPrimary.copy(alpha = 0.12f),
                        shape,
                    )
                    colors.isDark -> Modifier.border(
                        0.75.dp,
                        colors.glass.copy(alpha = 0.14f),
                        shape,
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
        if (category.imageUrl.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        if (colors.isEInk) colors.surface else colors.accent.copy(alpha = 0.14f),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = category.name.firstOrNull()?.uppercaseChar()?.toString() ?: "#",
                    fontSize = 36.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (colors.isEInk) colors.textPrimary else colors.accent,
                )
            }
        } else {
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(category.imageUrl)
                    .crossfade(!colors.isEInk)
                    .build(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }

        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(8.dp)
                .size(28.dp)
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
                modifier = Modifier.size(15.dp),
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
                            .border(0.75.dp, colors.textPrimary)
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                    } else {
                        Modifier
                            .background(
                                Brush.verticalGradient(
                                    0f to Color.Transparent,
                                    0.42f to Color.Black.copy(alpha = 0.30f),
                                    1f to Color.Black.copy(alpha = 0.86f),
                                ),
                            )
                            .padding(start = 10.dp, end = 10.dp, top = 28.dp, bottom = 10.dp)
                    },
                ),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = category.name,
                fontSize = 14.sp,
                lineHeight = 17.sp,
                fontWeight = FontWeight.Bold,
                color = if (colors.isEInk) colors.textPrimary else Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (saved || category.itemCount != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (saved) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(
                                    if (colors.isEInk) colors.textPrimary else colors.accent,
                                    CircleShape,
                                ),
                        )
                    }
                    category.itemCount?.let { count ->
                        Text(
                            text = count.toString(),
                            style = TextStyle(
                                fontSize = 11.sp,
                                lineHeight = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum",
                            ),
                            color = if (colors.isEInk) {
                                colors.textSecondary
                            } else {
                                Color.White.copy(alpha = 0.82f)
                            },
                            maxLines = 1,
                        )
                    } ?: Text(
                        text = stringResource(MR.strings.reels_following),
                        fontSize = 11.sp,
                        lineHeight = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (colors.isEInk) colors.textSecondary else colors.accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun NichesEmptyState(
    icon: ImageVector,
    message: String,
    modifier: Modifier = Modifier,
) {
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
                    imageVector = icon,
                    contentDescription = null,
                    tint = resolveAuroraHeaderIconTint(colors = colors, isActive = false),
                    modifier = Modifier.size(26.dp),
                )
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = colors.textPrimary,
                textAlign = TextAlign.Center,
            )
        }
    }
}
