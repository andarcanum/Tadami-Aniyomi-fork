package eu.kanade.tachiyomi.ui.reels

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Subscriptions
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.outlined.Collections
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Subscriptions
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import dev.icerock.moko.resources.StringResource
import eu.kanade.presentation.components.auroraGlassBar
import eu.kanade.presentation.theme.AuroraColors
import eu.kanade.presentation.theme.AuroraTheme
import eu.kanade.presentation.theme.rememberLiveBackdropBlurEnabled
import eu.kanade.tachiyomi.ui.home.LocalHomeHazeState
import eu.kanade.tachiyomi.ui.reels.components.ReelsAuroraIconButton
import eu.kanade.tachiyomi.ui.reels.components.ReelsAuroraTopBar
import eu.kanade.tachiyomi.ui.reels.components.reelsAuroraBackdrop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import tachiyomi.domain.reels.anime.repository.ReelsHiddenRepository
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.LocalAppHaptics
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

enum class ReelsVaultTab(
    val titleRes: StringResource,
    val labelRes: StringResource,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    ALBUMS(
        titleRes = MR.strings.reels_albums,
        labelRes = MR.strings.reels_albums,
        selectedIcon = Icons.Filled.Collections,
        unselectedIcon = Icons.Outlined.Collections,
    ),
    FAVORITES(
        titleRes = MR.strings.reels_favorites_title,
        labelRes = MR.strings.reels_favorites_title,
        selectedIcon = Icons.Filled.Favorite,
        unselectedIcon = Icons.Outlined.FavoriteBorder,
    ),
    FOLLOWS(
        titleRes = MR.strings.reels_follows_title,
        labelRes = MR.strings.reels_vault_tab_follows,
        selectedIcon = Icons.Filled.Subscriptions,
        unselectedIcon = Icons.Outlined.Subscriptions,
    ),
    HISTORY(
        titleRes = MR.strings.reels_history_title,
        labelRes = MR.strings.history,
        selectedIcon = Icons.Filled.History,
        unselectedIcon = Icons.Outlined.History,
    ),
    HIDDEN(
        titleRes = MR.strings.reels_hidden_manage,
        labelRes = MR.strings.reels_hidden_manage,
        selectedIcon = Icons.Filled.VisibilityOff,
        unselectedIcon = Icons.Outlined.VisibilityOff,
    ),
}

private val PRIMARY_VAULT_TABS = listOf(
    ReelsVaultTab.ALBUMS,
    ReelsVaultTab.FAVORITES,
    ReelsVaultTab.FOLLOWS,
    ReelsVaultTab.HISTORY,
)

/**
 * Unified Reels Vault hub (Variant A):
 * - 4 primary collection tabs (Albums, Favorites, Follows, History) inside a 440.dp-capped
 *   floating Aurora glass capsule synced with a swipeable [HorizontalPager].
 * - Moderation utility (Hidden Content) placed cleanly in the top bar with an auto-hiding count badge.
 */
data class ReelsVaultScreen(
    val initialTab: ReelsVaultTab = ReelsVaultTab.ALBUMS,
    val sourceId: Long = 0L,
) : Screen {

    override val key: String
        get() = "ReelsVaultScreen:$sourceId:${initialTab.name}"

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val colors = AuroraTheme.colors
        val isEInk = colors.isEInk
        val liveBlurEnabled = rememberLiveBackdropBlurEnabled(isEInkMode = isEInk)
        val hazeState = remember { HazeState() }
        val activeHazeState = hazeState.takeIf { liveBlurEnabled }
        val scope = rememberCoroutineScope()

        val hiddenRepo = remember { Injekt.get<ReelsHiddenRepository>() }
        val hiddenCount by remember(hiddenRepo) {
            hiddenRepo.subscribeAll().map { it.size }
        }.collectAsState(initial = 0)

        var showHiddenPane by rememberSaveable { mutableStateOf(initialTab == ReelsVaultTab.HIDDEN) }
        val initialPrimaryIdx = PRIMARY_VAULT_TABS.indexOf(initialTab).coerceAtLeast(0)
        val pagerState = rememberPagerState(
            initialPage = initialPrimaryIdx,
            pageCount = { PRIMARY_VAULT_TABS.size },
        )

        val currentPrimaryTab = PRIMARY_VAULT_TABS[pagerState.currentPage.coerceIn(0, PRIMARY_VAULT_TABS.lastIndex)]
        val activeTab = if (showHiddenPane) ReelsVaultTab.HIDDEN else currentPrimaryTab

        LaunchedEffect(initialTab) {
            if (initialTab == ReelsVaultTab.HIDDEN) {
                showHiddenPane = true
            }
        }

        CompositionLocalProvider(LocalHomeHazeState provides activeHazeState) {
            Scaffold(
                containerColor = Color.Transparent,
                modifier = Modifier
                    .fillMaxSize()
                    .reelsAuroraBackdrop(colors),
                topBar = {
                    val topBackdrop = when {
                        isEInk -> Modifier.background(colors.background)
                        colors.isDark && colors.isAmoled -> Modifier.background(
                            Brush.verticalGradient(
                                listOf(
                                    colors.background.copy(alpha = 0.94f),
                                    colors.background.copy(alpha = 0.72f),
                                    Color.Transparent,
                                ),
                            ),
                        )
                        else -> Modifier.background(
                            Brush.verticalGradient(
                                listOf(
                                    colors.background.copy(alpha = 0.86f),
                                    colors.background.copy(alpha = 0.45f),
                                    Color.Transparent,
                                ),
                            ),
                        )
                    }
                    ReelsAuroraTopBar(
                        title = stringResource(activeTab.titleRes),
                        onNavigateUp = {
                            if (showHiddenPane && initialTab != ReelsVaultTab.HIDDEN) {
                                showHiddenPane = false
                            } else {
                                navigator.pop()
                            }
                        },
                        showGlowDivider = isEInk,
                        modifier = topBackdrop,
                        actions = {
                            ReelsAuroraIconButton(
                                icon = if (showHiddenPane) {
                                    Icons.Filled.VisibilityOff
                                } else {
                                    Icons.Outlined.VisibilityOff
                                },
                                contentDescription = stringResource(MR.strings.reels_hidden_manage),
                                active = showHiddenPane,
                                badgeCount = hiddenCount,
                                onClick = { showHiddenPane = !showHiddenPane },
                            )

                            val feedActionDescription = stringResource(
                                if (activeTab == ReelsVaultTab.FOLLOWS) {
                                    MR.strings.reels_following_feed
                                } else {
                                    MR.strings.reels_menu_section_feed
                                },
                            )
                            ReelsAuroraIconButton(
                                icon = Icons.Filled.PlayArrow,
                                contentDescription = feedActionDescription,
                                onClick = {
                                    if (activeTab == ReelsVaultTab.FOLLOWS) {
                                        navigator.push(ReelsFeedScreen(sourceId = sourceId, followingFeed = true))
                                    } else {
                                        val previous = navigator.items.dropLast(1).lastOrNull() as? ReelsFeedScreen
                                        if (previous != null && (sourceId == 0L || previous.sourceId == sourceId)) {
                                            navigator.pop()
                                        } else {
                                            navigator.push(ReelsFeedScreen(sourceId = sourceId))
                                        }
                                    }
                                },
                            )
                        },
                    )
                },
                bottomBar = {
                    ReelsVaultFloatingPillBar(
                        selectedPrimaryTab = if (showHiddenPane) null else currentPrimaryTab,
                        pagerFraction = if (showHiddenPane) {
                            null
                        } else {
                            (pagerState.currentPage + pagerState.currentPageOffsetFraction)
                                .coerceIn(0f, (PRIMARY_VAULT_TABS.size - 1).toFloat())
                        },
                        onSelectTab = { tab ->
                            showHiddenPane = false
                            val targetIdx = PRIMARY_VAULT_TABS.indexOf(tab)
                            if (targetIdx >= 0) {
                                scope.launch {
                                    if (isEInk) {
                                        pagerState.scrollToPage(targetIdx)
                                    } else {
                                        pagerState.animateScrollToPage(targetIdx)
                                    }
                                }
                            }
                        },
                        colors = colors,
                        hazeState = activeHazeState,
                    )
                },
            ) { contentPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(
                            if (activeHazeState != null) {
                                Modifier.hazeSource(activeHazeState)
                            } else {
                                Modifier
                            },
                        ),
                ) {
                    if (showHiddenPane) {
                        ReelsHiddenVaultTabContent(contentPadding = contentPadding)
                    } else {
                        HorizontalPager(
                            state = pagerState,
                            modifier = Modifier.fillMaxSize(),
                            beyondViewportPageCount = 1,
                        ) { page ->
                            when (PRIMARY_VAULT_TABS[page]) {
                                ReelsVaultTab.ALBUMS -> ReelsAlbumsVaultTabContent(
                                    sourceId = sourceId,
                                    contentPadding = contentPadding,
                                )
                                ReelsVaultTab.FAVORITES -> ReelsFavoritesVaultTabContent(
                                    contentPadding = contentPadding,
                                )
                                ReelsVaultTab.FOLLOWS -> ReelsFollowsVaultTabContent(
                                    sourceId = sourceId,
                                    contentPadding = contentPadding,
                                )
                                ReelsVaultTab.HISTORY -> ReelsHistoryVaultTabContent(
                                    contentPadding = contentPadding,
                                )
                                ReelsVaultTab.HIDDEN -> ReelsHiddenVaultTabContent(
                                    contentPadding = contentPadding,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReelsVaultFloatingPillBar(
    selectedPrimaryTab: ReelsVaultTab?,
    pagerFraction: Float?,
    onSelectTab: (ReelsVaultTab) -> Unit,
    colors: AuroraColors,
    hazeState: HazeState?,
) {
    val isEInk = colors.isEInk
    val isAmoled = colors.isDark && colors.isAmoled
    val capsuleShape = RoundedCornerShape(999.dp)
    val tabs = PRIMARY_VAULT_TABS
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val appHaptics = LocalAppHaptics.current

    var containerWidthPx by remember { mutableFloatStateOf(0f) }
    val pillAlpha by animateFloatAsState(
        targetValue = if (pagerFraction != null) 1f else 0f,
        animationSpec = if (isEInk) snap() else spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMedium),
        label = "reelsVaultPillAlpha",
    )

    val capsuleSurfaceModifier = when {
        isEInk ->
            Modifier
                .clip(capsuleShape)
                .background(colors.surface, capsuleShape)
                .border(BorderStroke(1.5.dp, colors.textPrimary), capsuleShape)
        isAmoled ->
            Modifier
                .clip(capsuleShape)
                .background(colors.surface, capsuleShape)
                .border(BorderStroke(1.dp, colors.textPrimary.copy(alpha = 0.14f)), capsuleShape)
        else -> Modifier.auroraGlassBar(
            colors = colors,
            shape = capsuleShape,
            hazeState = hazeState,
        )
    }

    val apronModifier = if (isEInk) {
        Modifier
            .background(colors.background)
            .border(BorderStroke(1.5.dp, colors.textPrimary), RoundedCornerShape(0.dp))
    } else {
        Modifier.background(
            Brush.verticalGradient(
                colorStops = arrayOf(
                    0.0f to Color.Transparent,
                    0.58f to colors.background.copy(alpha = 0.88f),
                    1.0f to colors.background,
                ),
            ),
        )
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .then(apronModifier)
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 440.dp)
                .height(60.dp)
                .then(capsuleSurfaceModifier),
        ) {
            if (!isEInk && !isAmoled) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .height(0.5.dp)
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    Color.Transparent,
                                    colors.glass.copy(alpha = if (colors.isDark) 0.55f else 0.90f),
                                    Color.Transparent,
                                ),
                            ),
                        ),
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(4.dp)
                    .onSizeChanged { containerWidthPx = it.width.toFloat() },
            ) {
                if (containerWidthPx > 0f && pagerFraction != null) {
                    val tabCount = tabs.size
                    val slotWidthPx = containerWidthPx / tabCount
                    val slotWidthDp = with(density) { slotWidthPx.toDp() }
                    val pillShape = RoundedCornerShape(999.dp)

                    val activePillModifier = when {
                        isEInk ->
                            Modifier
                                .background(colors.textPrimary, pillShape)
                        isAmoled ->
                            Modifier
                                .background(colors.accent.copy(alpha = 0.22f), pillShape)
                                .border(1.dp, colors.accent.copy(alpha = 0.48f), pillShape)
                        colors.isDark ->
                            Modifier
                                .background(
                                    Brush.verticalGradient(
                                        listOf(
                                            colors.accent.copy(alpha = 0.30f),
                                            colors.accentVariant.copy(alpha = 0.16f),
                                        ),
                                    ),
                                    pillShape,
                                )
                                .border(0.75.dp, colors.accent.copy(alpha = 0.45f), pillShape)
                        else ->
                            Modifier
                                .background(
                                    Brush.verticalGradient(
                                        listOf(
                                            colors.accent.copy(alpha = 0.18f),
                                            colors.surface.copy(alpha = 0.88f),
                                        ),
                                    ),
                                    pillShape,
                                )
                                .border(0.75.dp, colors.accent.copy(alpha = 0.32f), pillShape)
                    }

                    Box(
                        modifier = Modifier
                            .width(slotWidthDp)
                            .fillMaxHeight()
                            .graphicsLayer {
                                val sign = if (layoutDirection == LayoutDirection.Rtl) -1f else 1f
                                translationX = sign * pagerFraction * slotWidthPx
                                alpha = pillAlpha
                            }
                            .clip(pillShape)
                            .then(activePillModifier),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    tabs.forEach { tab ->
                        val selected = tab == selectedPrimaryTab
                        val label = stringResource(tab.labelRes)
                        val title = stringResource(tab.titleRes)
                        val interactionSource = remember { MutableInteractionSource() }
                        val isPressed by interactionSource.collectIsPressedAsState()
                        val pressScale by animateFloatAsState(
                            targetValue = if (!isEInk && isPressed) 0.94f else 1f,
                            animationSpec = if (isEInk) {
                                snap()
                            } else {
                                spring(
                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                    stiffness = Spring.StiffnessMedium,
                                )
                            },
                            label = "reelsVaultTabPress",
                        )

                        val contentTint = when {
                            isEInk && selected -> colors.background
                            isEInk -> colors.textPrimary
                            selected -> colors.accent
                            else -> colors.textSecondary.copy(alpha = if (colors.isDark) 0.78f else 0.85f)
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .graphicsLayer {
                                    scaleX = pressScale
                                    scaleY = pressScale
                                }
                                .clip(RoundedCornerShape(999.dp))
                                .selectable(
                                    selected = selected,
                                    role = Role.Tab,
                                    interactionSource = interactionSource,
                                    indication = null,
                                    onClick = {
                                        appHaptics.tap()
                                        onSelectTab(tab)
                                    },
                                )
                                .semantics(mergeDescendants = true) {
                                    contentDescription = title
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                                modifier = Modifier.padding(horizontal = 4.dp),
                            ) {
                                Icon(
                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                    contentDescription = null,
                                    tint = contentTint,
                                    modifier = Modifier.size(19.dp),
                                )
                                Text(
                                    text = label,
                                    color = contentTint,
                                    fontSize = 11.5.sp,
                                    lineHeight = 13.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    softWrap = false,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
