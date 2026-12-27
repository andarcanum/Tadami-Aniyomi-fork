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
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
import tachiyomi.domain.reels.anime.model.ReelsFollow
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.LocalAppHaptics

/**
 * Creator follows management (contract v18). Mirrors [ReelsFavoritesScreen]: a grid with
 * swipe-to-unfollow plus an undo snackbar, with a top-bar action that opens the aggregated
 * Following feed of the given source.
 */
data class ReelsFollowsScreen(val sourceId: Long) : Screen {

    // Same Voyager key rule as ReelsFeedScreen: the key must include the payload that
    // distinguishes two instances, so a popped screen disposes its own ScreenModel.
    override val key: String
        get() = "ReelsFollowsScreen:$sourceId"

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val screenModel = rememberScreenModel { ReelsFollowsScreenModel() }
        val state by screenModel.state.collectAsStateWithLifecycle()
        val colors = AuroraTheme.colors
        val snackbarHostState = remember { SnackbarHostState() }

        Scaffold(
            containerColor = Color.Transparent,
            modifier = Modifier
                .fillMaxSize()
                .reelsAuroraBackdrop(colors),
            topBar = {
                ReelsAuroraTopBar(
                    title = stringResource(MR.strings.reels_follows_title),
                    subtitle = if (state.follows.isNotEmpty()) {
                        state.follows.size.toString()
                    } else {
                        null
                    },
                    onNavigateUp = navigator::pop,
                    showGlowDivider = true,
                    actions = {
                        // Play the aggregated feed of the source this screen was opened from.
                        ReelsAuroraIconButton(
                            icon = Icons.Filled.PlayArrow,
                            contentDescription = stringResource(MR.strings.reels_following_feed),
                            active = true,
                            onClick = {
                                navigator.push(ReelsFeedScreen(sourceId = sourceId, followingFeed = true))
                            },
                        )
                    },
                )
            },
            snackbarHost = {
                ReelsVaultAuroraSnackbarHost(hostState = snackbarHostState)
            },
        ) { contentPadding ->
            ReelsFollowsBody(
                sourceId = sourceId,
                state = state,
                contentPadding = contentPadding,
                snackbarHostState = snackbarHostState,
                showInlineControls = false,
                creatorLabelProvider = screenModel::creatorDisplayLabel,
                onRemoveFollow = screenModel::removeFollow,
                onRestoreFollow = screenModel::restoreFollow,
                onOpenCreatorFeed = { follow ->
                    navigator.push(ReelsFeedScreen(sourceId = follow.sourceId, creator = follow.creator))
                },
                onOpenFollowingFeed = { targetSourceId ->
                    navigator.push(ReelsFeedScreen(sourceId = targetSourceId, followingFeed = true))
                },
            )
        }
    }
}

/**
 * Embedded Follows tab for `ReelsVaultScreen`.
 */
@Composable
internal fun Screen.ReelsFollowsVaultTabContent(
    sourceId: Long,
    contentPadding: PaddingValues,
) {
    val navigator = LocalNavigator.currentOrThrow
    val screenModel = rememberScreenModel { ReelsFollowsScreenModel() }
    val state by screenModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    Box(modifier = Modifier.fillMaxSize()) {
        ReelsFollowsBody(
            sourceId = sourceId,
            state = state,
            contentPadding = contentPadding,
            snackbarHostState = snackbarHostState,
            showInlineControls = true,
            creatorLabelProvider = screenModel::creatorDisplayLabel,
            onRemoveFollow = screenModel::removeFollow,
            onRestoreFollow = screenModel::restoreFollow,
            onOpenCreatorFeed = { follow ->
                navigator.push(ReelsFeedScreen(sourceId = follow.sourceId, creator = follow.creator))
            },
            onOpenFollowingFeed = { targetSourceId ->
                navigator.push(ReelsFeedScreen(sourceId = targetSourceId, followingFeed = true))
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
private fun ReelsFollowsBody(
    sourceId: Long,
    state: ReelsFollowsScreenModel.State,
    contentPadding: PaddingValues,
    snackbarHostState: SnackbarHostState,
    showInlineControls: Boolean,
    creatorLabelProvider: (ReelsFollow) -> String,
    onRemoveFollow: (ReelsFollow) -> Unit,
    onRestoreFollow: (ReelsFollow) -> Unit,
    onOpenCreatorFeed: (ReelsFollow) -> Unit,
    onOpenFollowingFeed: (Long) -> Unit,
) {
    val colors = AuroraTheme.colors
    val scope = rememberCoroutineScope()
    val removedMessage = stringResource(MR.strings.reels_follows_removed_snackbar)
    val undoLabel = stringResource(MR.strings.action_undo)

    if (state.follows.isEmpty()) {
        FollowsEmptyState(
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
                val playTargetSourceId = if (sourceId > 0L) {
                    sourceId
                } else {
                    state.follows.firstOrNull()?.sourceId ?: 0L
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = state.follows.size.toString(),
                        color = colors.textSecondary,
                        style = TextStyle(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = "tnum",
                        ),
                    )
                    if (playTargetSourceId > 0L) {
                        ReelsAuroraChip(
                            label = stringResource(MR.strings.reels_following_feed),
                            icon = Icons.Filled.PlayArrow,
                            selected = true,
                            onClick = { onOpenFollowingFeed(playTargetSourceId) },
                        )
                    }
                }
            }

            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 156.dp),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
            ) {
                items(state.follows, key = { it.sourceId.toString() + ":" + it.creator }) { follow ->
                    SwipeToRemoveFollow(
                        sourceName = state.sourceNames[follow.sourceId],
                        creatorLabel = creatorLabelProvider(follow),
                        onRemove = {
                            onRemoveFollow(follow)
                            scope.launch {
                                val result = snackbarHostState.showSnackbar(
                                    message = removedMessage,
                                    actionLabel = undoLabel,
                                )
                                if (result == SnackbarResult.ActionPerformed) {
                                    onRestoreFollow(follow)
                                }
                            }
                        },
                        onClick = { onOpenCreatorFeed(follow) },
                    )
                }
            }
        }
    }
}

@Composable
private fun SwipeToRemoveFollow(
    sourceName: String?,
    creatorLabel: String,
    onRemove: () -> Unit,
    onClick: () -> Unit,
) {
    val colors = AuroraTheme.colors
    val cardShape = RoundedCornerShape(16.dp)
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
        // left edge is the navigation gesture and must not delete follows (favorites pattern).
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
                    .clip(cardShape)
                    .background(bgColor, cardShape)
                    .then(
                        when {
                            colors.isEInk -> Modifier.border(1.5.dp, colors.textPrimary, cardShape)
                            colors.isDark && colors.isAmoled -> Modifier.border(
                                1.dp,
                                colors.error.copy(alpha = 0.45f),
                                cardShape,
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
        FollowCell(sourceName = sourceName, creatorLabel = creatorLabel, onClick = onClick)
    }
}

@Composable
private fun FollowCell(
    sourceName: String?,
    creatorLabel: String,
    onClick: () -> Unit,
) {
    val colors = AuroraTheme.colors
    val appHaptics = LocalAppHaptics.current
    val interactionSource = remember { MutableInteractionSource() }
    val cardShape = RoundedCornerShape(16.dp)
    val avatarShape = RoundedCornerShape(12.dp)
    val cardBg = when {
        colors.isEInk -> colors.surface
        colors.isDark && colors.isAmoled -> colors.background
        colors.isDark -> colors.cardBackground
        else -> resolveAuroraSurfaceColor(colors, AuroraSurfaceLevel.Strong)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .reelsTactileSpringPress(interactionSource = interactionSource, isEInk = colors.isEInk)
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
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                onClick = {
                    appHaptics.tap()
                    onClick()
                },
            )
            .padding(horizontal = 12.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val initial = creatorLabel.removePrefix("@").firstOrNull()?.uppercaseChar()?.toString() ?: "?"
        val avatarBg = if (colors.isEInk) colors.textPrimary else colors.accent
        val avatarFg = if (colors.isEInk) colors.background else colors.textOnAccent
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(avatarShape)
                .background(avatarBg, avatarShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = initial,
                color = avatarFg,
                fontSize = 21.sp,
                fontWeight = FontWeight.Bold,
            )
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = creatorLabel,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            // Audit H11: the list mixes sources — show WHICH source this creator belongs to
            // (the names were loaded by the model but never rendered); fall back to the
            // generic "Following" label for uninstalled sources.
            text = sourceName ?: stringResource(MR.strings.reels_following),
            style = MaterialTheme.typography.labelSmall,
            color = when {
                colors.isEInk -> colors.textSecondary
                sourceName != null -> colors.accent
                else -> colors.textSecondary
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun FollowsEmptyState(modifier: Modifier = Modifier) {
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
                    imageVector = Icons.Outlined.PersonAdd,
                    contentDescription = null,
                    tint = resolveAuroraHeaderIconTint(colors = colors, isActive = false),
                    modifier = Modifier.size(26.dp),
                )
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = stringResource(MR.strings.reels_follows_empty),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = colors.textPrimary,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(MR.strings.reels_follows_empty_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
                textAlign = TextAlign.Center,
            )
        }
    }
}
