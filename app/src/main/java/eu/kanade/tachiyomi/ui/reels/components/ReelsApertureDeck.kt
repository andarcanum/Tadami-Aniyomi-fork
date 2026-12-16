package eu.kanade.tachiyomi.ui.reels.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.automirrored.outlined.PlaylistAdd
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DataSaverOn
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.OfflinePin
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.outlined.AspectRatio
import androidx.compose.material.icons.outlined.Audiotrack
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.ClosedCaption
import androidx.compose.material.icons.outlined.Collections
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.PictureInPictureAlt
import androidx.compose.material.icons.outlined.Subscriptions
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.presentation.components.auroraMenuRimLightBrush
import eu.kanade.presentation.theme.AuroraColors
import eu.kanade.presentation.theme.AuroraTheme
import eu.kanade.presentation.theme.LocalAuroraColors
import eu.kanade.tachiyomi.animesource.model.ShortVideoItem
import eu.kanade.tachiyomi.ui.reels.player.ReelsTracksSnapshot
import kotlinx.coroutines.launch
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.LocalAppHaptics
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

enum class ReelsApertureDeckTab {
    NOW,
    STREAM,
    VAULT,
}

private enum class OpticalDockPage {
    DOCK,
    QUEUE,
    STREAM,
    VAULT,
}

@Immutable
data class ReelsApertureDeckState(
    val isLandscape: Boolean = false,
    val initialTab: ReelsApertureDeckTab = ReelsApertureDeckTab.NOW,
    // Now tab
    val isHdQuality: Boolean = true,
    val qualityModeEnabled: Boolean = false,
    val qualityLabel: String? = null,
    val tracks: ReelsTracksSnapshot = ReelsTracksSnapshot(),
    val preferredAudioLanguage: String = SourcePreferences.REELS_TRACK_AUTO,
    val preferredSubtitleMode: String = SourcePreferences.REELS_TRACK_AUTO,
    val playbackSpeed: Float = 1.0f,
    val isCropMode: Boolean = false,
    val isAutoAdvance: Boolean = true,
    val singleTapToPause: Boolean = true,
    val isIncognito: Boolean = false,
    val sleepTimerValue: String = "",
    val isPipEnabled: Boolean = false,
    val isTouchLocked: Boolean = false,
    val isOfflineStored: Boolean = false,
    val offlineSizeText: String? = null,
    val isDownloaded: Boolean = false,
    val isDownloading: Boolean = false,
    val isPartialDownload: Boolean = false,
    val downloadProgress: Float? = null,
    val downloadSizeText: String? = null,
    val nicheAlbumSaved: Boolean? = null,
    val showHideAction: Boolean = true,
    // Stream tab
    val sourceName: String = "",
    val showSourcePicker: Boolean = false,
    val showFilter: Boolean = false,
    val isFilterActive: Boolean = false,
    val showCustomFeedsRow: Boolean = false,
    val showNichesRow: Boolean = false,
    val showFollowsRow: Boolean = false,
    val showNicheFollowRow: Boolean = false,
    val isNicheFollowed: Boolean = false,
    val playlistItems: List<ShortVideoItem> = emptyList(),
    val currentIndex: Int = 0,
    // Vault tab
    val preloadEnabled: Boolean = true,
    val preloadWifiOnly: Boolean = false,
    val dataSaverEnabled: Boolean = false,
    val offlineUsedText: String = "",
    val offlineUsedFraction: Float = 0f,
    val showAccount: Boolean = false,
    val isLoggedIn: Boolean = false,
    val loggedInAccount: String? = null,
    val showLoginRow: Boolean = false,
    val showContentPrefsRow: Boolean = false,
    val showBlockedTagsRow: Boolean = false,
)

@Immutable
class ReelsApertureDeckActions(
    val onDismiss: () -> Unit,
    val onQualityClick: () -> Unit = {},
    val onOpenTracks: ((ReelsTracksDialogTab) -> Unit)? = null,
    val onSelectSpeed: (Float) -> Unit = {},
    val onToggleCrop: () -> Unit = {},
    val onToggleAutoAdvance: () -> Unit = {},
    val onToggleSingleTapToPause: () -> Unit = {},
    val onDownload: (() -> Unit)? = null,
    val onToggleOffline: (() -> Unit)? = null,
    val onShare: () -> Unit = {},
    val onToggleNicheAlbum: () -> Unit = {},
    val onToggleLandscape: () -> Unit = {},
    val onOpenHide: (() -> Unit)? = null,
    val onToggleIncognito: () -> Unit = {},
    val onCycleSleepTimer: () -> Unit = {},
    val onTogglePip: () -> Unit = {},
    val onToggleTouchLock: () -> Unit = {},
    val onOpenSourcePicker: () -> Unit = {},
    val onOpenFilter: () -> Unit = {},
    val onOpenCustomFeeds: () -> Unit = {},
    val onOpenNiches: () -> Unit = {},
    val onOpenFollows: () -> Unit = {},
    val onToggleNicheFollow: () -> Unit = {},
    val onSelectPlaylistItem: (Int) -> Unit = {},
    val onOpenAlbums: () -> Unit = {},
    val onOpenFavorites: () -> Unit = {},
    val onOpenHistory: () -> Unit = {},
    val onOpenHidden: () -> Unit = {},
    val onTogglePreload: () -> Unit = {},
    val onTogglePreloadWifiOnly: () -> Unit = {},
    val onToggleDataSaver: () -> Unit = {},
    val onClearOffline: () -> Unit = {},
    val onClearVideoCache: () -> Unit = {},
    val onLoginRequest: () -> Unit = {},
    val onLogout: () -> Unit = {},
    val onOpenContentPrefs: () -> Unit = {},
    val onOpenBlockedTags: () -> Unit = {},
)

private const val VERNIER_MIN_SPEED = 0.5f
private const val VERNIER_MAX_SPEED = 2.0f
private const val VERNIER_MAJOR_STEP = 0.25f
private const val VERNIER_MINOR_STEP = 0.05f
private const val VERNIER_TOTAL_TICKS = 30
private const val VERNIER_SUBDIVISIONS = 5
private const val TACTILE_PRESS_SCALE = 0.968f

/**
 * Aurora 1-Screen Optical Dock for Reels playback, Leica speed vernier, and in-place portals.
 * Anchored at the bottom in portrait (~42% natural height) and on the right edge in landscape (340.dp).
 */
@Composable
fun ReelsApertureDeck(
    isOpen: Boolean,
    state: ReelsApertureDeckState,
    actions: ReelsApertureDeckActions,
    modifier: Modifier = Modifier,
) {
    val hostColors = AuroraTheme.colors
    val cinema = rememberReelsCinemaPalette(hostColors)
    val colors = remember(hostColors, cinema) {
        if (cinema.isMonochromeEInk) {
            hostColors
        } else {
            hostColors.copy(
                accent = cinema.accent,
                accentVariant = cinema.accent,
                background = if (cinema.isAmoled) Color.Black else Color(0xFF0A0D14),
                surface = cinema.sheetBg,
                cardBackground = cinema.tileBg,
                divider = cinema.divider,
                textPrimary = cinema.textPrimary,
                textSecondary = cinema.textSecondary,
                textOnAccent = cinema.onAccent,
                error = cinema.danger,
                isDark = true,
            )
        }
    }
    val isEInk = cinema.isEInk
    val isAmoled = cinema.isAmoled

    CompositionLocalProvider(LocalAuroraColors provides colors) {
        var activePage by remember(isOpen, state.initialTab) {
            mutableStateOf(
                when (state.initialTab) {
                    ReelsApertureDeckTab.NOW -> OpticalDockPage.DOCK
                    ReelsApertureDeckTab.STREAM -> OpticalDockPage.QUEUE
                    ReelsApertureDeckTab.VAULT -> OpticalDockPage.VAULT
                },
            )
        }

        BackHandler(enabled = isOpen) {
            if (activePage != OpticalDockPage.DOCK) {
                activePage = OpticalDockPage.DOCK
            } else {
                actions.onDismiss()
            }
        }

        val panelSpring = spring<IntOffset>(
            dampingRatio = 0.82f,
            stiffness = Spring.StiffnessMedium,
        )
        val fadeSpring = spring<Float>(
            dampingRatio = 0.82f,
            stiffness = Spring.StiffnessMedium,
        )

        val scrimEnter = if (isEInk) EnterTransition.None else fadeIn(fadeSpring)
        val scrimExit = if (isEInk) ExitTransition.None else fadeOut(tween(150))
        val panelEnter = when {
            isEInk -> EnterTransition.None
            state.isLandscape -> fadeIn(fadeSpring) + slideInHorizontally(panelSpring) { it / 2 }
            else -> fadeIn(fadeSpring) + slideInVertically(panelSpring) { it / 2 }
        }
        val panelExit = when {
            isEInk -> ExitTransition.None
            state.isLandscape -> fadeOut(tween(150)) + slideOutHorizontally(tween(180)) { it / 2 }
            else -> fadeOut(tween(150)) + slideOutVertically(tween(180)) { it / 2 }
        }

        BoxWithConstraints(modifier = modifier.fillMaxSize()) {
            val portraitMaxHeight = (maxHeight * 0.78f).coerceAtLeast(420.dp)

            AnimatedVisibility(
                visible = isOpen,
                enter = scrimEnter,
                exit = scrimExit,
                modifier = Modifier.fillMaxSize(),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            when {
                                cinema.isMonochromeEInk -> Color.Transparent
                                cinema.isAmoled -> Color.Black.copy(alpha = 0.72f)
                                else -> Color.Black.copy(alpha = 0.54f)
                            },
                        )
                        .clickable(
                            indication = null,
                            interactionSource = remember { MutableInteractionSource() },
                            onClick = actions.onDismiss,
                        ),
                )
            }

            AnimatedVisibility(
                visible = isOpen,
                enter = panelEnter,
                exit = panelExit,
                modifier = Modifier
                    .align(if (state.isLandscape) Alignment.CenterEnd else Alignment.BottomCenter),
            ) {
                // Floating Spatial Control Center: 30dp rounded floating card in portrait
                val panelShape = if (state.isLandscape) {
                    RoundedCornerShape(topStart = 28.dp, bottomStart = 28.dp)
                } else {
                    RoundedCornerShape(30.dp)
                }

                val density = LocalDensity.current
                val dismissThresholdPx = with(density) { 68.dp.toPx() }
                var dragOffsetPx by remember(isOpen, state.isLandscape) { mutableFloatStateOf(0f) }
                val animatedDragPx by animateFloatAsState(
                    targetValue = dragOffsetPx,
                    animationSpec = if (isEInk) {
                        tween(durationMillis = 0)
                    } else {
                        spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMedium)
                    },
                    label = "deckSwipeOffset",
                )
                val resolvedDragPx = if (isEInk) dragOffsetPx else animatedDragPx

                val containerModifier = if (state.isLandscape) {
                    Modifier
                        .width(360.dp)
                        .fillMaxHeight()
                } else {
                    Modifier
                        .navigationBarsPadding()
                        .padding(horizontal = 8.dp, vertical = 10.dp)
                        .widthIn(max = 460.dp)
                        .fillMaxWidth()
                        .heightIn(max = portraitMaxHeight)
                        .offset { IntOffset(0, resolvedDragPx.roundToInt().coerceAtLeast(0)) }
                }

                Column(
                    modifier = containerModifier
                        .spatialOpticalSurface(
                            cinema = cinema,
                            shape = panelShape,
                            baseColor = cinema.sheetBg,
                            topHighlightAlpha = 0.06f,
                            rimTopAlpha = 0.24f,
                            rimBottomAlpha = 0.05f,
                            elevation = 24.dp,
                        )
                        .clickable(
                            indication = null,
                            interactionSource = remember { MutableInteractionSource() },
                            onClick = {},
                        )
                        .then(
                            if (state.isLandscape) {
                                Modifier.statusBarsPadding().navigationBarsPadding()
                            } else {
                                Modifier
                            },
                        ),
                ) {
                    if (!state.isLandscape) {
                        OpticalDragHandle(
                            colors = colors,
                            modifier = Modifier.draggable(
                                orientation = Orientation.Vertical,
                                state = rememberDraggableState { delta ->
                                    dragOffsetPx = (dragOffsetPx + delta).coerceAtLeast(0f)
                                },
                                onDragStopped = { velocity ->
                                    if (dragOffsetPx > dismissThresholdPx || velocity > 900f) {
                                        dragOffsetPx = 0f
                                        actions.onDismiss()
                                    } else {
                                        dragOffsetPx = 0f
                                    }
                                },
                            ),
                        )
                    } else {
                        Spacer(Modifier.height(8.dp))
                    }

                    // Unified Spatial Control Center Header: [ Плеер | Лента ] + [ ≡ 36/72 ] + [ × ]
                    SpatialControlCenterHeader(
                        activePage = activePage,
                        playlistCount = state.playlistItems.size,
                        currentIndex = state.currentIndex,
                        cinema = cinema,
                        onSelectPlayer = { activePage = OpticalDockPage.DOCK },
                        onSelectFeed = { activePage = OpticalDockPage.STREAM },
                        onSelectQueue = { activePage = OpticalDockPage.QUEUE },
                        onDismiss = actions.onDismiss,
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = state.isLandscape),
                    ) {
                        AnimatedContent(
                            targetState = activePage,
                            transitionSpec = {
                                if (isEInk) {
                                    EnterTransition.None togetherWith ExitTransition.None
                                } else {
                                    val morphFade = spring<Float>(
                                        dampingRatio = 0.84f,
                                        stiffness = Spring.StiffnessMedium,
                                    )
                                    fadeIn(morphFade) togetherWith fadeOut(tween(100)) using
                                        SizeTransform(clip = false) { _, _ ->
                                            spring(dampingRatio = 0.84f, stiffness = Spring.StiffnessMedium)
                                        }
                                }
                            },
                            label = "spatialControlCenterTab",
                        ) { page ->
                            when (page) {
                                OpticalDockPage.DOCK -> SpatialPlayerBentoTab(
                                    state = state,
                                    actions = actions,
                                    cinema = cinema,
                                )
                                OpticalDockPage.STREAM, OpticalDockPage.VAULT -> SpatialFeedBentoTab(
                                    state = state,
                                    actions = actions,
                                    cinema = cinema,
                                )
                                OpticalDockPage.QUEUE -> QueueMorphView(
                                    state = state,
                                    actions = actions,
                                    onBack = { activePage = OpticalDockPage.DOCK },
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
private fun OpticalDragHandle(
    colors: AuroraColors,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 7.dp, bottom = 5.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(width = 36.dp, height = 3.5.dp)
                .clip(CircleShape)
                .background(
                    when {
                        colors.isEInk -> colors.textPrimary
                        colors.isAmoled -> colors.textPrimary.copy(alpha = 0.24f)
                        else -> colors.divider
                    },
                ),
        )
    }
}

@Composable
private fun SpatialControlCenterHeader(
    activePage: OpticalDockPage,
    playlistCount: Int,
    currentIndex: Int,
    cinema: ReelsCinemaPalette,
    onSelectPlayer: () -> Unit,
    onSelectFeed: () -> Unit,
    onSelectQueue: () -> Unit,
    onDismiss: () -> Unit,
) {
    val haptics = LocalAppHaptics.current
    val isPlayer = activePage == OpticalDockPage.DOCK
    val isFeed = activePage == OpticalDockPage.STREAM || activePage == OpticalDockPage.VAULT
    val isQueue = activePage == OpticalDockPage.QUEUE

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 12.dp, end = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        // Segmented Pill: [ Плеер | Лента ]
        val segShape = RoundedCornerShape(999.dp)
        Row(
            modifier = Modifier
                .clip(segShape)
                .background(cinema.wellBg, segShape)
                .then(
                    if (cinema.isEInk) {
                        Modifier.border(1.5.dp, cinema.sheetBorder, segShape)
                    } else {
                        Modifier
                    },
                )
                .padding(3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            SpatialSegTab(
                label = stringResource(MR.strings.reels_deck_tab_now),
                selected = isPlayer,
                cinema = cinema,
                onClick = {
                    haptics.tap()
                    onSelectPlayer()
                },
            )
            SpatialSegTab(
                label = stringResource(MR.strings.reels_deck_tab_stream),
                selected = isFeed,
                cinema = cinema,
                onClick = {
                    haptics.tap()
                    onSelectFeed()
                },
            )
        }

        // Right cluster: explicit Queue chip + Close button
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (playlistCount > 0) {
                val safeCurrent = (currentIndex + 1).coerceIn(1, playlistCount)
                val queueShape = RoundedCornerShape(999.dp)
                Row(
                    modifier = Modifier
                        .height(36.dp)
                        .spatialOpticalSurface(
                            cinema = cinema,
                            shape = queueShape,
                            baseColor = if (isQueue) cinema.accent else cinema.tileBg,
                            topHighlightAlpha = if (isQueue) 0.24f else 0.14f,
                            rimTopAlpha = if (isQueue) 0.45f else 0.22f,
                            elevation = if (isQueue) 8.dp else 2.dp,
                            glowAccent = isQueue,
                        )
                        .clickable(role = Role.Button) {
                            haptics.tap()
                            onSelectQueue()
                        }
                        .padding(horizontal = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.List,
                        contentDescription = stringResource(MR.strings.reels_drawer_tab_playlist),
                        tint = if (isQueue) cinema.onAccent else cinema.textPrimary,
                        modifier = Modifier.size(15.dp),
                    )
                    Text(
                        text = "$safeCurrent/$playlistCount",
                        color = if (isQueue) cinema.onAccent else cinema.textPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                        maxLines = 1,
                    )
                }
            }

            Box(
                modifier = Modifier
                    .size(36.dp)
                    .spatialOpticalSurface(
                        cinema = cinema,
                        shape = CircleShape,
                        baseColor = cinema.tileBg,
                        topHighlightAlpha = 0.14f,
                        rimTopAlpha = 0.22f,
                        elevation = 2.dp,
                    )
                    .clickable(role = Role.Button) {
                        haptics.tap()
                        onDismiss()
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = stringResource(MR.strings.action_close),
                    tint = cinema.textSecondary,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@Composable
private fun SpatialSegTab(
    label: String,
    selected: Boolean,
    cinema: ReelsCinemaPalette,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(999.dp)
    val bg = when {
        selected && cinema.isMonochromeEInk -> cinema.accent
        selected -> cinema.tileElevated
        else -> Color.Transparent
    }
    val fg = when {
        selected && cinema.isMonochromeEInk -> cinema.onAccent
        selected -> cinema.textPrimary
        else -> cinema.textSecondary
    }
    Box(
        modifier = Modifier
            .height(32.dp)
            .then(
                if (selected) {
                    Modifier.spatialOpticalSurface(
                        cinema = cinema,
                        shape = shape,
                        baseColor = bg,
                        topHighlightAlpha = 0.18f,
                        rimTopAlpha = 0.26f,
                        elevation = 4.dp,
                    )
                } else {
                    Modifier.clip(shape)
                },
            )
            .clickable(role = Role.Tab, onClick = onClick)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = fg,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
        )
    }
}

@Composable
private fun SpatialPlayerBentoTab(
    state: ReelsApertureDeckState,
    actions: ReelsApertureDeckActions,
    cinema: ReelsCinemaPalette,
) {
    val haptics = LocalAppHaptics.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp)
            .padding(bottom = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Context Album Save Banner (only when inside a Niche / Creator feed!)
        if (state.nicheAlbumSaved != null) {
            val saved = state.nicheAlbumSaved
            val bannerShape = RoundedCornerShape(18.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(bannerShape)
                    .background(
                        if (cinema.isEInk) {
                            cinema.tileBg
                        } else {
                            cinema.accent.copy(alpha = 0.14f)
                        },
                        bannerShape,
                    )
                    .then(
                        if (cinema.isEInk) {
                            Modifier.border(1.5.dp, cinema.sheetBorder, bannerShape)
                        } else {
                            Modifier
                        },
                    )
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = state.sourceName.ifBlank { stringResource(MR.strings.reels_albums) },
                        color = cinema.textPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = stringResource(
                            if (saved) MR.strings.reels_album_remove else MR.strings.reels_album_save,
                        ),
                        color = cinema.textSecondary,
                        fontSize = 11.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                val ctaShape = RoundedCornerShape(999.dp)
                Box(
                    modifier = Modifier
                        .height(34.dp)
                        .clip(ctaShape)
                        .background(
                            if (saved) cinema.tileElevated else cinema.accent,
                            ctaShape,
                        )
                        .clickable(role = Role.Button) {
                            haptics.tap()
                            actions.onToggleNicheAlbum()
                        }
                        .padding(horizontal = 13.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(
                            if (saved) MR.strings.reels_cc_album_saved_short else MR.strings.reels_cc_album_save_short,
                        ),
                        color = if (saved) cinema.accent else cinema.onAccent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                    )
                }
            }
        }

        // HERO: Leica Optical Speed Instrument (large tnum readout + 1-tap presets + live Vernier)
        SpatialHeroSpeedDeck(
            playbackSpeed = state.playbackSpeed,
            cinema = cinema,
            onSelectSpeed = actions.onSelectSpeed,
        )

        // ASYMMETRIC BENTO: Left (Quality + Frame/Rotate) | Right (2x2 Glowing iOS 18 Orbs)
        val qualityValue = if (state.qualityModeEnabled) {
            state.qualityLabel?.takeIf { it.isNotBlank() }
                ?: stringResource(AYMR.strings.reels_quality_loading)
        } else {
            state.qualityLabel?.takeIf { it.isNotBlank() }
                ?: stringResource(if (state.isHdQuality) MR.strings.reels_quality_hd else MR.strings.reels_quality_sd)
        }
        val qualityAnomaly = if (state.qualityModeEnabled) state.dataSaverEnabled else !state.isHdQuality

        val offLabel = stringResource(MR.strings.reels_off_short)
        val sleepActive = state.sleepTimerValue.isNotBlank() && state.sleepTimerValue != offLabel
        val sleepOrbLabel = if (sleepActive) {
            state.sleepTimerValue
        } else {
            stringResource(MR.strings.reels_cc_sleep_short)
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top,
        ) {
            // Left Column: 2 Expressive Status Modules
            Column(
                modifier = Modifier.weight(1.06f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SpatialStatCard(
                    label = stringResource(MR.strings.reels_quality),
                    value = qualityValue,
                    active = qualityAnomaly,
                    cinema = cinema,
                    onClick = {
                        haptics.tap()
                        actions.onQualityClick()
                    },
                    trailing = {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = if (qualityAnomaly) cinema.accent else cinema.textSecondary,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                )

                SpatialStatCard(
                    label = stringResource(MR.strings.reels_aspect),
                    value = stringResource(
                        if (state.isCropMode) MR.strings.reels_aspect_fill else MR.strings.reels_aspect_fit,
                    ),
                    active = state.isCropMode,
                    cinema = cinema,
                    onClick = {
                        haptics.tap()
                        actions.onToggleCrop()
                    },
                    trailing = {
                        val rotShape = RoundedCornerShape(11.dp)
                        val rotBg = when {
                            state.isLandscape -> cinema.accent
                            cinema.isEInk -> cinema.tileElevated
                            else -> Color.White.copy(alpha = 0.08f)
                        }
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(rotShape)
                                .background(rotBg, rotShape)
                                .then(
                                    if (!state.isLandscape) {
                                        Modifier.border(
                                            width = if (cinema.isEInk) 1.dp else 0.75.dp,
                                            color = if (cinema.isEInk) {
                                                cinema.sheetBorder
                                            } else {
                                                Color.White.copy(
                                                    alpha = 0.14f,
                                                )
                                            },
                                            shape = rotShape,
                                        )
                                    } else {
                                        Modifier
                                    },
                                )
                                .clickable(role = Role.Button) {
                                    haptics.tap()
                                    actions.onToggleLandscape()
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (state.isLandscape) {
                                    Icons.Filled.FullscreenExit
                                } else {
                                    Icons.Filled.Fullscreen
                                },
                                contentDescription = stringResource(
                                    if (state.isLandscape) {
                                        MR.strings.reels_action_portrait
                                    } else {
                                        MR.strings.reels_action_rotate
                                    },
                                ),
                                tint = if (state.isLandscape) cinema.onAccent else cinema.textPrimary,
                                modifier = Modifier.size(17.dp),
                            )
                        }
                    },
                )
            }

            // Right Column: 2x2 iOS 18 Glowing Control Orbs (ZERO "Off" noise!)
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SpatialOrbTile(
                        icon = Icons.Filled.Autorenew,
                        label = stringResource(MR.strings.reels_cc_auto_short),
                        active = state.isAutoAdvance,
                        cinema = cinema,
                        onClick = {
                            haptics.tap()
                            actions.onToggleAutoAdvance()
                        },
                        modifier = Modifier.weight(1f),
                    )
                    SpatialOrbTile(
                        icon = if (state.isLandscape) Icons.Filled.FullscreenExit else Icons.Filled.Fullscreen,
                        label = stringResource(
                            if (state.isLandscape) {
                                MR.strings.reels_action_portrait
                            } else {
                                MR.strings.reels_action_rotate
                            },
                        ),
                        active = state.isLandscape,
                        cinema = cinema,
                        onClick = {
                            haptics.tap()
                            actions.onToggleLandscape()
                            actions.onDismiss()
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SpatialOrbTile(
                        icon = Icons.Filled.PrivacyTip,
                        label = stringResource(MR.strings.reels_cc_incognito_short),
                        active = state.isIncognito,
                        cinema = cinema,
                        onClick = {
                            haptics.tap()
                            actions.onToggleIncognito()
                        },
                        modifier = Modifier.weight(1f),
                    )
                    SpatialOrbTile(
                        icon = Icons.Outlined.Timer,
                        label = sleepOrbLabel,
                        active = sleepActive,
                        cinema = cinema,
                        onClick = {
                            haptics.tap()
                            actions.onCycleSleepTimer()
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        // Utility Pair: Screen Lock + Window (PiP)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SpatialUtilPill(
                icon = Icons.Filled.Lock,
                label = stringResource(MR.strings.reels_cc_lock_short),
                active = state.isTouchLocked,
                cinema = cinema,
                onClick = {
                    haptics.tap()
                    actions.onToggleTouchLock()
                    actions.onDismiss()
                },
                modifier = Modifier.weight(1f),
            )
            SpatialUtilPill(
                icon = Icons.Outlined.PictureInPictureAlt,
                label = stringResource(MR.strings.reels_cc_pip_short),
                active = state.isPipEnabled,
                cinema = cinema,
                onClick = {
                    haptics.tap()
                    actions.onTogglePip()
                },
                modifier = Modifier.weight(1f),
            )
        }

        // Audio & Subtitles pair (only surfaced when stream exposes multi-audio or subtitle tracks)
        val openTracks = actions.onOpenTracks
        val showAudioPill = openTracks != null && (
            state.tracks.hasMultipleAudio ||
                state.preferredAudioLanguage != SourcePreferences.REELS_TRACK_AUTO
            )
        val showSubPill = openTracks != null && (
            state.tracks.hasSubtitles ||
                state.preferredSubtitleMode != SourcePreferences.REELS_TRACK_AUTO
            )
        if (openTracks != null && (showAudioPill || showSubPill)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (showAudioPill) {
                    val audioActive = state.preferredAudioLanguage != SourcePreferences.REELS_TRACK_AUTO ||
                        state.tracks.hasManualAudioOverride
                    val audioCode = state.tracks.selectedAudio?.compactBadgeCode()
                        ?: state.preferredAudioLanguage
                            .takeIf { it != SourcePreferences.REELS_TRACK_AUTO }
                            ?.substringBefore('-')
                            ?.take(3)
                            ?.uppercase(Locale.ROOT)
                        ?: stringResource(MR.strings.reels_cc_auto_short)
                    SpatialUtilPill(
                        icon = Icons.Outlined.Audiotrack,
                        label = "${stringResource(MR.strings.reels_audio_short)} · $audioCode",
                        active = audioActive,
                        cinema = cinema,
                        onClick = {
                            haptics.tap()
                            openTracks(ReelsTracksDialogTab.AUDIO)
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
                if (showSubPill) {
                    val isSubOff = state.preferredSubtitleMode == SourcePreferences.REELS_TRACK_OFF ||
                        state.tracks.isTextDisabled
                    val subActive = !isSubOff && (
                        state.tracks.selectedText != null ||
                            state.preferredSubtitleMode != SourcePreferences.REELS_TRACK_AUTO ||
                            state.tracks.hasManualTextOverride
                        )
                    val subCode = when {
                        isSubOff -> stringResource(MR.strings.reels_off_short)
                        else -> state.tracks.selectedText?.compactBadgeCode()
                            ?: state.preferredSubtitleMode
                                .takeIf { it != SourcePreferences.REELS_TRACK_AUTO }
                                ?.substringBefore('-')
                                ?.take(3)
                                ?.uppercase(Locale.ROOT)
                            ?: stringResource(MR.strings.reels_cc_auto_short)
                    }
                    SpatialUtilPill(
                        icon = Icons.Outlined.ClosedCaption,
                        label = "${stringResource(MR.strings.reels_subtitles_short)} · $subCode",
                        active = subActive,
                        cinema = cinema,
                        onClick = {
                            haptics.tap()
                            openTracks(ReelsTracksDialogTab.SUBTITLES)
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        // Bottom Thumb Action Dock: Download / Share / Hide
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (actions.onDownload != null) {
                val dlActive = state.isDownloaded || state.isPartialDownload || state.isDownloading
                val dlLabel = when {
                    state.isDownloading -> state.downloadSizeText?.takeIf { it.isNotBlank() }
                        ?: stringResource(MR.strings.reels_download_in_progress)
                    state.isDownloaded -> state.downloadSizeText?.takeIf { it.isNotBlank() }
                        ?: stringResource(MR.strings.reels_download_saved_short)
                    else -> stringResource(MR.strings.reels_download_video)
                }
                SpatialBottomActionBtn(
                    icon = if (state.isDownloaded || state.isPartialDownload) {
                        Icons.Filled.DownloadDone
                    } else {
                        Icons.Outlined.Download
                    },
                    label = dlLabel,
                    active = dlActive,
                    isDanger = false,
                    isLoading = state.isDownloading,
                    progress = state.downloadProgress,
                    cinema = cinema,
                    onClick = {
                        haptics.tap()
                        actions.onDownload.invoke()
                    },
                    modifier = Modifier.weight(0.96f),
                )
            } else if (actions.onToggleOffline != null) {
                val offlineLabel = state.offlineSizeText?.takeIf { it.isNotBlank() }
                    ?: stringResource(
                        if (state.isOfflineStored) {
                            MR.strings.reels_download_saved_short
                        } else {
                            MR.strings.reels_offline_save
                        },
                    )
                SpatialBottomActionBtn(
                    icon = if (state.isOfflineStored) Icons.Filled.OfflinePin else Icons.Outlined.Download,
                    label = offlineLabel,
                    active = state.isOfflineStored,
                    isDanger = false,
                    cinema = cinema,
                    onClick = {
                        haptics.tap()
                        actions.onToggleOffline.invoke()
                    },
                    modifier = Modifier.weight(0.96f),
                )
            }

            SpatialBottomActionBtn(
                icon = Icons.Filled.Share,
                label = stringResource(MR.strings.reels_feed_action_share),
                active = false,
                isDanger = false,
                cinema = cinema,
                onClick = {
                    haptics.tap()
                    actions.onShare()
                    actions.onDismiss()
                },
                modifier = Modifier.weight(1.16f),
            )

            if (state.showHideAction && actions.onOpenHide != null) {
                SpatialBottomActionBtn(
                    icon = Icons.Filled.VisibilityOff,
                    label = stringResource(MR.strings.reels_hide_menu),
                    active = false,
                    isDanger = true,
                    cinema = cinema,
                    onClick = {
                        haptics.tap()
                        actions.onOpenHide.invoke()
                        actions.onDismiss()
                    },
                    modifier = Modifier.weight(0.88f),
                )
            }
        }
    }
}

@Composable
private fun SpatialHeroSpeedDeck(
    playbackSpeed: Float,
    cinema: ReelsCinemaPalette,
    onSelectSpeed: (Float) -> Unit,
) {
    val haptics = LocalAppHaptics.current
    val isModified = abs(playbackSpeed - 1.0f) > 0.01f
    val deckShape = RoundedCornerShape(22.dp)
    val presets = remember { listOf(0.75f, 1.0f, 1.5f, 2.0f) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .spatialOpticalSurface(
                cinema = cinema,
                shape = deckShape,
                baseColor = cinema.tileBg,
                topHighlightAlpha = 0.16f,
                rimTopAlpha = 0.24f,
                rimBottomAlpha = 0.04f,
                elevation = 6.dp,
            )
            .padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = formatSpeedBadge(playbackSpeed),
                color = if (isModified) cinema.accent else cinema.textPrimary,
                fontSize = 22.sp,
                fontWeight = FontWeight.ExtraBold,
                style = TextStyle(fontFeatureSettings = "tnum"),
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(role = Role.Button) {
                        haptics.tap()
                        onSelectSpeed(1.0f)
                    }
                    .padding(horizontal = 2.dp, vertical = 2.dp),
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                presets.forEach { preset ->
                    val selected = abs(playbackSpeed - preset) < 0.02f
                    val pillShape = RoundedCornerShape(999.dp)
                    Box(
                        modifier = Modifier
                            .height(28.dp)
                            .clip(pillShape)
                            .background(
                                if (selected) cinema.accent else cinema.wellBg,
                                pillShape,
                            )
                            .then(
                                if (cinema.isEInk) {
                                    Modifier.border(1.dp, cinema.sheetBorder, pillShape)
                                } else {
                                    Modifier
                                },
                            )
                            .clickable(role = Role.Button) {
                                haptics.tap()
                                onSelectSpeed(preset)
                            }
                            .padding(horizontal = 9.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = formatVernierTickLabel(preset).let {
                                if (it.endsWith("×")) it else "$it×"
                            },
                            color = if (selected) cinema.onAccent else cinema.textSecondary,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            style = TextStyle(fontFeatureSettings = "tnum"),
                            maxLines = 1,
                        )
                    }
                }
            }
        }

        // Embedded Live Leica Vernier Dial (with soft edge feathering)
        val vernierWellShape = RoundedCornerShape(13.dp)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(vernierWellShape)
                .background(cinema.wellBg, vernierWellShape),
        ) {
            SpeedVernierDial(
                playbackSpeed = playbackSpeed,
                onSelectSpeed = onSelectSpeed,
                showHeader = false,
            )
        }
    }
}

@Composable
private fun SpatialStatCard(
    label: String,
    value: String,
    active: Boolean,
    cinema: ReelsCinemaPalette,
    onClick: () -> Unit,
    trailing: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(20.dp)
    val bg = when {
        active && cinema.isMonochromeEInk -> cinema.accent
        active -> cinema.accentSoft
        else -> cinema.tileBg
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(62.dp)
            .spatialOpticalSurface(
                cinema = cinema,
                shape = shape,
                baseColor = bg,
                topHighlightColor = if (active) cinema.accent else Color.White,
                topHighlightAlpha = if (active) 0.20f else 0.14f,
                rimTopAlpha = if (active) 0.45f else 0.22f,
                elevation = 4.dp,
                glowAccent = active,
            )
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 6.dp)) {
            Text(
                text = label,
                color = if (active && cinema.isMonochromeEInk) cinema.onAccent else cinema.textSecondary,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = value,
                color = when {
                    active && cinema.isMonochromeEInk -> cinema.onAccent
                    active -> cinema.accent
                    else -> cinema.textPrimary
                },
                fontSize = 14.sp,
                fontWeight = FontWeight.ExtraBold,
                style = TextStyle(fontFeatureSettings = "tnum"),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        trailing()
    }
}

@Composable
private fun SpatialOrbTile(
    icon: ImageVector,
    label: String,
    active: Boolean,
    cinema: ReelsCinemaPalette,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(20.dp)
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && !cinema.isEInk) 0.94f else 1f,
        animationSpec = if (cinema.isEInk) {
            tween(0)
        } else {
            spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium)
        },
        label = "orbPress",
    )
    val bg = if (active) cinema.accent else cinema.tileBg
    val fg = if (active) cinema.onAccent else cinema.textSecondary

    Column(
        modifier = modifier
            .height(62.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .spatialOpticalSurface(
                cinema = cinema,
                shape = shape,
                baseColor = bg,
                topHighlightAlpha = if (active) 0.28f else 0.14f,
                rimTopAlpha = if (active) 0.50f else 0.22f,
                elevation = if (active) 10.dp else 4.dp,
                glowAccent = active,
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Switch,
                onClick = onClick,
            )
            .padding(horizontal = 4.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = fg,
            modifier = Modifier.size(19.dp),
        )
        Text(
            text = label,
            color = fg,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            style = TextStyle(fontFeatureSettings = "tnum"),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun SpatialUtilPill(
    icon: ImageVector,
    label: String,
    active: Boolean,
    cinema: ReelsCinemaPalette,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(15.dp)
    val bg = when {
        active && cinema.isMonochromeEInk -> cinema.accent
        active -> cinema.accentSoft
        else -> cinema.tileBg
    }
    val fg = when {
        active && cinema.isMonochromeEInk -> cinema.onAccent
        active -> cinema.accent
        else -> cinema.textPrimary
    }
    Row(
        modifier = modifier
            .height(44.dp)
            .spatialOpticalSurface(
                cinema = cinema,
                shape = shape,
                baseColor = bg,
                topHighlightColor = if (active) cinema.accent else Color.White,
                topHighlightAlpha = if (active) 0.20f else 0.14f,
                rimTopAlpha = if (active) 0.42f else 0.22f,
                elevation = 3.dp,
                glowAccent = active,
            )
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterHorizontally),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (active) fg else cinema.textSecondary,
            modifier = Modifier.size(16.dp),
        )
        Text(
            text = label,
            color = fg,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun SpatialBottomActionBtn(
    icon: ImageVector,
    label: String,
    active: Boolean,
    isDanger: Boolean,
    cinema: ReelsCinemaPalette,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isLoading: Boolean = false,
    progress: Float? = null,
) {
    val shape = RoundedCornerShape(16.dp)
    val bg = when {
        isDanger && cinema.isEInk -> cinema.tileBg
        isDanger -> cinema.dangerSoft
        active -> cinema.accent
        else -> cinema.tileElevated
    }
    val fg = when {
        isDanger -> cinema.danger
        active -> cinema.onAccent
        else -> cinema.textPrimary
    }
    Row(
        modifier = modifier
            .height(48.dp)
            .spatialOpticalSurface(
                cinema = cinema,
                shape = shape,
                baseColor = bg,
                topHighlightColor = when {
                    isDanger -> cinema.danger
                    active -> Color.White
                    else -> Color.White
                },
                topHighlightAlpha = if (active) 0.26f else 0.16f,
                rimTopAlpha = if (isDanger) 0.34f else 0.26f,
                elevation = if (active) 8.dp else 4.dp,
                glowAccent = active,
            )
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
    ) {
        if (isLoading) {
            if (progress != null) {
                CircularProgressIndicator(
                    progress = { progress.coerceIn(0f, 1f) },
                    modifier = Modifier.size(16.dp),
                    color = fg,
                    strokeWidth = 2.dp,
                )
            } else {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    color = fg,
                    strokeWidth = 2.dp,
                )
            }
        } else {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(16.dp),
            )
        }
        Text(
            text = label,
            color = fg,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Bold,
            style = TextStyle(fontFeatureSettings = "tnum"),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun SpatialFeedBentoTab(
    state: ReelsApertureDeckState,
    actions: ReelsApertureDeckActions,
    cinema: ReelsCinemaPalette,
) {
    val haptics = LocalAppHaptics.current
    val colors = AuroraTheme.colors

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp)
            .padding(bottom = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // 1. Source Hero Card (Source switcher + Filters + Niches/Custom Feeds)
        val heroShape = RoundedCornerShape(20.dp)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .spatialOpticalSurface(
                    cinema = cinema,
                    shape = heroShape,
                    baseColor = cinema.tileBg,
                    topHighlightAlpha = 0.16f,
                    rimTopAlpha = 0.24f,
                    elevation = 6.dp,
                )
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = state.sourceName.ifBlank { stringResource(MR.strings.reels_switch_source) },
                        color = cinema.textPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val sub = state.loggedInAccount?.let {
                        stringResource(MR.strings.reels_logged_in_as, it)
                    } ?: stringResource(MR.strings.reels_menu_section_feed)
                    Text(
                        text = sub,
                        color = cinema.textSecondary,
                        fontSize = 11.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (state.showSourcePicker) {
                    val btnShape = RoundedCornerShape(10.dp)
                    Box(
                        modifier = Modifier
                            .height(32.dp)
                            .clip(btnShape)
                            .background(cinema.accentSoft, btnShape)
                            .clickable(role = Role.Button) {
                                haptics.tap()
                                actions.onOpenSourcePicker()
                                actions.onDismiss()
                            }
                            .padding(horizontal = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(MR.strings.reels_switch_source),
                            color = if (cinema.isMonochromeEInk) cinema.onAccent else cinema.accent,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                    }
                }
            }

            if (state.showFilter || state.showNichesRow || state.showCustomFeedsRow) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (state.showFilter) {
                        SpatialHeroSubPill(
                            icon = Icons.Filled.FilterList,
                            label = stringResource(MR.strings.action_filter),
                            active = state.isFilterActive,
                            cinema = cinema,
                            onClick = {
                                haptics.tap()
                                actions.onOpenFilter()
                                actions.onDismiss()
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (state.showNichesRow) {
                        SpatialHeroSubPill(
                            icon = Icons.Outlined.GridView,
                            label = stringResource(MR.strings.reels_niches),
                            active = false,
                            cinema = cinema,
                            onClick = {
                                haptics.tap()
                                actions.onOpenNiches()
                                actions.onDismiss()
                            },
                            modifier = Modifier.weight(1f),
                        )
                    } else if (state.showCustomFeedsRow) {
                        SpatialHeroSubPill(
                            icon = Icons.AutoMirrored.Filled.List,
                            label = stringResource(MR.strings.reels_custom_feeds),
                            active = false,
                            cinema = cinema,
                            onClick = {
                                haptics.tap()
                                actions.onOpenCustomFeeds()
                                actions.onDismiss()
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            if (state.showNicheFollowRow) {
                SpatialHeroSubPill(
                    icon = if (state.isNicheFollowed) Icons.Filled.Person else Icons.Filled.PersonAdd,
                    label = stringResource(
                        if (state.isNicheFollowed) {
                            MR.strings.reels_following_niche
                        } else {
                            MR.strings.reels_follow_niche
                        },
                    ),
                    active = state.isNicheFollowed,
                    cinema = cinema,
                    onClick = {
                        haptics.tap()
                        actions.onToggleNicheFollow()
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        // 2. Stationary Visual Vault Bento 2x2 (Always in the same place!)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SpatialVaultBentoCard(
                    icon = Icons.Outlined.Collections,
                    title = stringResource(MR.strings.reels_albums),
                    iconTint = cinema.accent,
                    cinema = cinema,
                    onClick = {
                        haptics.tap()
                        actions.onOpenAlbums()
                        actions.onDismiss()
                    },
                    modifier = Modifier.weight(1f),
                )
                SpatialVaultBentoCard(
                    icon = Icons.Outlined.FavoriteBorder,
                    title = stringResource(MR.strings.reels_favorites_title),
                    iconTint = cinema.heart,
                    cinema = cinema,
                    onClick = {
                        haptics.tap()
                        actions.onOpenFavorites()
                        actions.onDismiss()
                    },
                    modifier = Modifier.weight(1f),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SpatialVaultBentoCard(
                    icon = Icons.Outlined.History,
                    title = stringResource(MR.strings.reels_history_title),
                    iconTint = cinema.accent,
                    cinema = cinema,
                    onClick = {
                        haptics.tap()
                        actions.onOpenHistory()
                        actions.onDismiss()
                    },
                    modifier = Modifier.weight(1f),
                )
                SpatialVaultBentoCard(
                    icon = Icons.Filled.VisibilityOff,
                    title = stringResource(MR.strings.reels_hidden_manage),
                    iconTint = cinema.textSecondary,
                    cinema = cinema,
                    onClick = {
                        haptics.tap()
                        actions.onOpenHidden()
                        actions.onDismiss()
                    },
                    modifier = Modifier.weight(1f),
                )
            }
            if (state.showFollowsRow) {
                SpatialVaultBentoCard(
                    icon = Icons.Outlined.Subscriptions,
                    title = stringResource(MR.strings.reels_following_feed),
                    iconTint = cinema.accent,
                    cinema = cinema,
                    onClick = {
                        haptics.tap()
                        actions.onOpenFollows()
                        actions.onDismiss()
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        // 3. Compact Network, Storage & Account Module
        DeckSectionCard(title = stringResource(MR.strings.reels_drawer_tab_offline_network)) {
            DeckSwitchRow(
                icon = Icons.Filled.Download,
                title = stringResource(MR.strings.reels_preload),
                checked = state.preloadEnabled,
                onCheckedChange = {
                    haptics.tap()
                    actions.onTogglePreload()
                },
            )
            DeckSwitchRow(
                icon = Icons.Filled.Wifi,
                title = stringResource(MR.strings.reels_preload_wifi_only),
                checked = state.preloadWifiOnly,
                onCheckedChange = {
                    haptics.tap()
                    actions.onTogglePreloadWifiOnly()
                },
            )
            DeckSwitchRow(
                icon = Icons.Filled.DataSaverOn,
                title = stringResource(MR.strings.reels_data_saver_title),
                checked = state.dataSaverEnabled,
                onCheckedChange = {
                    haptics.tap()
                    actions.onToggleDataSaver()
                },
            )

            HorizontalHairline(colors = colors)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(MR.strings.reels_offline_storage),
                    color = cinema.textSecondary,
                    fontSize = 12.sp,
                )
                Text(
                    text = state.offlineUsedText.ifBlank { "0 B" },
                    color = cinema.textPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                )
            }

            LinearProgressIndicator(
                progress = { state.offlineUsedFraction.coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(CircleShape),
                color = cinema.accent,
                trackColor = cinema.wellBg,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                DeckActionButton(
                    icon = Icons.Outlined.DeleteSweep,
                    label = stringResource(MR.strings.reels_offline_storage),
                    onClick = {
                        haptics.tap()
                        actions.onClearOffline()
                    },
                    modifier = Modifier.weight(1f),
                )
                DeckActionButton(
                    icon = Icons.Filled.DeleteSweep,
                    label = stringResource(MR.strings.reels_clear_video_cache),
                    onClick = {
                        haptics.tap()
                        actions.onClearVideoCache()
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        if (state.showAccount) {
            DeckSectionCard(title = stringResource(MR.strings.reels_account)) {
                if (state.showLoginRow) {
                    if (state.isLoggedIn) {
                        DeckNavRow(
                            icon = Icons.Filled.Person,
                            title = stringResource(MR.strings.reels_logout),
                            subtitle = state.loggedInAccount?.let {
                                stringResource(MR.strings.reels_logged_in_as, it)
                            },
                            onClick = {
                                haptics.tap()
                                actions.onLogout()
                                actions.onDismiss()
                            },
                        )
                    } else {
                        DeckNavRow(
                            icon = Icons.Filled.Person,
                            title = stringResource(MR.strings.reels_login),
                            onClick = {
                                haptics.tap()
                                actions.onLoginRequest()
                                actions.onDismiss()
                            },
                        )
                    }
                }
                if (state.showContentPrefsRow) {
                    DeckNavRow(
                        icon = Icons.Outlined.Tune,
                        title = stringResource(MR.strings.reels_content_prefs),
                        onClick = {
                            haptics.tap()
                            actions.onOpenContentPrefs()
                            actions.onDismiss()
                        },
                    )
                }
                if (state.showBlockedTagsRow) {
                    DeckNavRow(
                        icon = Icons.Outlined.Block,
                        title = stringResource(MR.strings.reels_blocked_tags),
                        onClick = {
                            haptics.tap()
                            actions.onOpenBlockedTags()
                            actions.onDismiss()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun SpatialHeroSubPill(
    icon: ImageVector,
    label: String,
    active: Boolean,
    cinema: ReelsCinemaPalette,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(12.dp)
    val bg = when {
        active -> cinema.accent
        cinema.isEInk -> cinema.tileElevated
        else -> Color.White.copy(alpha = 0.08f)
    }
    val fg = if (active) cinema.onAccent else cinema.textPrimary
    Row(
        modifier = modifier
            .height(38.dp)
            .clip(shape)
            .background(bg, shape)
            .then(
                if (!active) {
                    Modifier.border(
                        width = if (cinema.isEInk) 1.dp else 0.75.dp,
                        color = if (cinema.isEInk) cinema.sheetBorder else Color.White.copy(alpha = 0.14f),
                        shape = shape,
                    )
                } else {
                    Modifier
                },
            )
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = fg,
            modifier = Modifier.size(15.dp),
        )
        Text(
            text = label,
            color = fg,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun SpatialVaultBentoCard(
    icon: ImageVector,
    title: String,
    iconTint: Color,
    cinema: ReelsCinemaPalette,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(18.dp)
    Row(
        modifier = modifier
            .height(58.dp)
            .spatialOpticalSurface(
                cinema = cinema,
                shape = shape,
                baseColor = cinema.tileBg,
                topHighlightAlpha = 0.15f,
                rimTopAlpha = 0.22f,
                elevation = 4.dp,
            )
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        val iconShape = RoundedCornerShape(11.dp)
        val iconBadgeBg = if (cinema.isEInk) cinema.tileElevated else iconTint.copy(alpha = 0.14f)
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(iconShape)
                .background(iconBadgeBg, iconShape)
                .then(
                    if (cinema.isEInk) {
                        Modifier.border(1.dp, cinema.sheetBorder, iconShape)
                    } else {
                        Modifier
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(17.dp),
            )
        }
        Text(
            text = title,
            color = cinema.textPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun SpeedVernierDial(
    playbackSpeed: Float,
    onSelectSpeed: (Float) -> Unit,
    showHeader: Boolean = true,
) {
    val colors = AuroraTheme.colors
    val isEInk = colors.isEInk
    val haptics = LocalAppHaptics.current
    val hapticFeedback = LocalHapticFeedback.current
    val density = LocalDensity.current
    val coroutineScope = rememberCoroutineScope()
    val textMeasurer = rememberTextMeasurer()

    val currentSpeed = playbackSpeed.coerceIn(VERNIER_MIN_SPEED, VERNIER_MAX_SPEED)
    val latestSpeed by rememberUpdatedState(currentSpeed)
    val latestOnSelectSpeed by rememberUpdatedState(onSelectSpeed)

    var isDragging by remember { mutableStateOf(false) }
    var dragVisualSpeed by remember { mutableFloatStateOf(currentSpeed) }
    val dialAnim = remember { Animatable(currentSpeed) }
    var lastSnappedStep by remember { mutableFloatStateOf(snapToVernierStep(currentSpeed)) }

    LaunchedEffect(currentSpeed, isDragging) {
        if (!isDragging) {
            lastSnappedStep = snapToVernierStep(currentSpeed)
            if (isEInk) {
                dialAnim.snapTo(currentSpeed)
            } else {
                dialAnim.animateTo(
                    targetValue = currentSpeed,
                    animationSpec = spring(
                        dampingRatio = 0.82f,
                        stiffness = Spring.StiffnessMedium,
                    ),
                )
            }
        }
    }

    // Pulse animation for the readout badge on speed change
    val badgeScale = remember { Animatable(1f) }
    var badgeInitialized by remember { mutableStateOf(false) }
    LaunchedEffect(currentSpeed) {
        if (!badgeInitialized) {
            badgeInitialized = true
            return@LaunchedEffect
        }
        if (!isEInk) {
            badgeScale.snapTo(1.12f)
            badgeScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = 0.68f,
                    stiffness = Spring.StiffnessMedium,
                ),
            )
        }
    }

    val containerShape = RoundedCornerShape(14.dp)
    val containerBg = if (isEInk) colors.surface else colors.cardBackground
    val isDefaultSpeed = abs(currentSpeed - 1.0f) < 0.01f
    val badgeBg = when {
        !isDefaultSpeed && isEInk -> colors.accent
        !isDefaultSpeed -> colors.accent.copy(alpha = 0.16f)
        isEInk -> colors.surface
        else -> colors.surface.copy(alpha = 0.65f)
    }
    val badgeTextColor = when {
        !isDefaultSpeed && isEInk -> colors.textOnAccent
        !isDefaultSpeed -> colors.accent
        else -> colors.textPrimary
    }

    val majorStepPx = with(density) { 46.dp.toPx() }
    val pxPerUnit = majorStepPx / VERNIER_MAJOR_STEP

    val majorTextStyle = remember(colors) {
        TextStyle(
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Medium,
            fontFeatureSettings = "tnum",
        )
    }
    val activeTextStyle = remember(colors) {
        TextStyle(
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            fontFeatureSettings = "tnum",
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (showHeader) {
                    Modifier
                        .clip(containerShape)
                        .background(containerBg, containerShape)
                        .eInkBorder(colors, containerShape)
                        .padding(top = 8.dp, bottom = 6.dp)
                } else {
                    Modifier.padding(vertical = 2.dp)
                },
            ),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (showHeader) {
            // Header row: label on left, pulsing tnum badge on right (tap to reset to 1.0x)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(MR.strings.reels_drawer_section_playback_speed),
                    color = colors.textSecondary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.7.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                Box(
                    modifier = Modifier
                        .graphicsLayer {
                            val s = badgeScale.value
                            scaleX = s
                            scaleY = s
                        }
                        .clip(RoundedCornerShape(8.dp))
                        .background(badgeBg, RoundedCornerShape(8.dp))
                        .eInkBorder(colors, RoundedCornerShape(8.dp))
                        .clickable(role = Role.Button) {
                            if (!isDefaultSpeed) {
                                if (!isEInk) {
                                    hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                onSelectSpeed(1.0f)
                            } else {
                                haptics.tap()
                            }
                        }
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = formatSpeedBadge(currentSpeed),
                        color = badgeTextColor,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }

        // Interactive Leica Vernier Ruler
        val edgeFadeBrush = remember {
            Brush.horizontalGradient(
                0.00f to Color.Transparent,
                0.10f to Color.Black,
                0.90f to Color.Black,
                1.00f to Color.Transparent,
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(46.dp)
                .pointerInput(pxPerUnit, isEInk) {
                    detectTapGestures { offset ->
                        val centerX = size.width / 2f
                        val rawSpeed = dialAnim.value + (offset.x - centerX) / pxPerUnit
                        val target = snapToVernierStep(rawSpeed)
                        if (!isEInk) {
                            hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        latestOnSelectSpeed(target)
                    }
                }
                .pointerInput(pxPerUnit, isEInk) {
                    detectHorizontalDragGestures(
                        onDragStart = {
                            isDragging = true
                            dragVisualSpeed = dialAnim.value
                            lastSnappedStep = snapToVernierStep(dragVisualSpeed)
                        },
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            dragVisualSpeed = (dragVisualSpeed - dragAmount / pxPerUnit)
                                .coerceIn(VERNIER_MIN_SPEED, VERNIER_MAX_SPEED)
                            coroutineScope.launch {
                                dialAnim.snapTo(dragVisualSpeed)
                            }
                            val newStep = snapToVernierStep(dragVisualSpeed)
                            if (abs(newStep - lastSnappedStep) > 0.01f) {
                                lastSnappedStep = newStep
                                if (!isEInk) {
                                    hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                latestOnSelectSpeed(newStep)
                            }
                        },
                        onDragEnd = {
                            val finalStep = snapToVernierStep(dragVisualSpeed)
                            isDragging = false
                            if (abs(finalStep - latestSpeed) > 0.01f) {
                                latestOnSelectSpeed(finalStep)
                            }
                        },
                        onDragCancel = {
                            val finalStep = snapToVernierStep(dragVisualSpeed)
                            isDragging = false
                            if (abs(finalStep - latestSpeed) > 0.01f) {
                                latestOnSelectSpeed(finalStep)
                            }
                        },
                    )
                },
        ) {
            val rulerVisualModifier = if (isEInk) {
                Modifier.fillMaxSize()
            } else {
                Modifier
                    .fillMaxSize()
                    .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                    .drawWithContent {
                        drawContent()
                        drawRect(
                            brush = edgeFadeBrush,
                            blendMode = BlendMode.DstIn,
                        )
                    }
            }

            Canvas(modifier = rulerVisualModifier) {
                val centerX = size.width / 2f
                val visualSpeed = dialAnim.value

                val triangleHalfW = 3.5.dp.toPx()
                val triangleH = 4.dp.toPx()
                val needleTopY = triangleH + 1.dp.toPx()
                val needleBottomY = 21.dp.toPx() // Stops cleanly ABOVE tick labels
                val tickMajorTopY = 7.dp.toPx()
                val tickMajorBottomY = 20.dp.toPx()
                val tickMinorTopY = 12.dp.toPx()
                val tickMinorBottomY = 19.dp.toPx()
                val labelTopY = 24.5.dp.toPx()

                val minorTickColor = colors.textSecondary.copy(alpha = if (isEInk) 0.72f else 0.32f)
                val majorTickColor = colors.textSecondary.copy(alpha = if (isEInk) 1f else 0.76f)
                val inactiveLabelColor = colors.textSecondary.copy(alpha = if (isEInk) 1f else 0.82f)

                for (i in 0..VERNIER_TOTAL_TICKS) {
                    val tickSpeed = VERNIER_MIN_SPEED + i * VERNIER_MINOR_STEP
                    val x = centerX + (tickSpeed - visualSpeed) * pxPerUnit
                    if (x < -36.dp.toPx() || x > size.width + 36.dp.toPx()) continue

                    val isMajor = i % VERNIER_SUBDIVISIONS == 0
                    val dist = abs(tickSpeed - visualSpeed)
                    val isNearCenter = dist < (VERNIER_MAJOR_STEP * 0.5f)

                    if (isMajor) {
                        drawLine(
                            color = if (isNearCenter) colors.accent else majorTickColor,
                            start = Offset(x, tickMajorTopY),
                            end = Offset(x, tickMajorBottomY),
                            strokeWidth = if (isNearCenter) 1.75.dp.toPx() else 1.25.dp.toPx(),
                            cap = StrokeCap.Round,
                        )

                        val label = formatVernierTickLabel(tickSpeed)
                        val measured = textMeasurer.measure(
                            text = label,
                            style = (if (isNearCenter) activeTextStyle else majorTextStyle).copy(
                                color = if (isNearCenter) colors.accent else inactiveLabelColor,
                            ),
                        )
                        val textX = x - measured.size.width / 2f
                        if (textX + measured.size.width >= 0f && textX <= size.width) {
                            drawText(
                                textLayoutResult = measured,
                                topLeft = Offset(textX, labelTopY),
                            )
                        }
                    } else {
                        drawLine(
                            color = minorTickColor,
                            start = Offset(x, tickMinorTopY),
                            end = Offset(x, tickMinorBottomY),
                            strokeWidth = 1.dp.toPx(),
                            cap = StrokeCap.Round,
                        )
                    }
                }

                // Fixed Center Accent Needle (stops above tick labels so numbers never get overlapped)
                val pointerPath = Path().apply {
                    moveTo(centerX - triangleHalfW, 0f)
                    lineTo(centerX + triangleHalfW, 0f)
                    lineTo(centerX, triangleH)
                    close()
                }
                drawPath(path = pointerPath, color = colors.accent)
                drawLine(
                    color = colors.accent,
                    start = Offset(centerX, needleTopY),
                    end = Offset(centerX, needleBottomY),
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }
        }
    }
}

@Composable
private fun TonalActionTile(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isLoading: Boolean = false,
    progress: Float? = null,
    isDanger: Boolean = false,
) {
    val colors = AuroraTheme.colors
    val shape = RoundedCornerShape(12.dp)
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed && !colors.isEInk) TACTILE_PRESS_SCALE else 1f,
        animationSpec = if (colors.isEInk) {
            tween(durationMillis = 0)
        } else {
            spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMedium)
        },
        label = "actionTilePress",
    )

    val bgColor = when {
        isDanger && colors.isEInk -> colors.surface
        isDanger -> colors.error.copy(alpha = 0.08f)
        active && colors.isEInk -> colors.accent
        active -> colors.accent.copy(alpha = 0.14f)
        colors.isEInk -> colors.surface
        else -> colors.cardBackground.copy(alpha = 0.65f)
    }
    val iconTint = when {
        isDanger && colors.isEInk -> colors.textPrimary
        isDanger -> colors.error.copy(alpha = 0.88f)
        active && colors.isEInk -> colors.textOnAccent
        active -> colors.accent
        else -> colors.textPrimary
    }
    val labelColor = when {
        isDanger && colors.isEInk -> colors.textPrimary
        isDanger -> colors.error.copy(alpha = 0.85f)
        active && colors.isEInk -> colors.textOnAccent
        active -> colors.accent
        colors.isEInk -> colors.textPrimary
        else -> colors.textSecondary
    }

    Column(
        modifier = modifier
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .heightIn(min = 50.dp)
            .clip(shape)
            .background(bgColor, shape)
            .then(
                if (colors.isEInk && (active || isDanger)) {
                    Modifier.border(1.5.dp, colors.textPrimary, shape)
                } else {
                    Modifier
                },
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = 3.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        if (isLoading) {
            if (progress != null) {
                CircularProgressIndicator(
                    progress = { progress.coerceIn(0f, 1f) },
                    modifier = Modifier.size(18.dp),
                    color = iconTint,
                    strokeWidth = 2.dp,
                )
            } else {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    color = iconTint,
                    strokeWidth = 2.dp,
                )
            }
        } else {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(18.dp),
            )
        }
        Spacer(Modifier.height(3.dp))
        Text(
            text = label,
            color = labelColor,
            fontSize = 10.sp,
            fontWeight = if (active && !isDanger) FontWeight.SemiBold else FontWeight.Medium,
            style = TextStyle(fontFeatureSettings = "tnum"),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun CompactPlayerToggleTile(
    icon: ImageVector,
    title: String,
    value: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = AuroraTheme.colors
    val shape = RoundedCornerShape(12.dp)
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed && !colors.isEInk) TACTILE_PRESS_SCALE else 1f,
        animationSpec = if (colors.isEInk) {
            tween(durationMillis = 0)
        } else {
            spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMedium)
        },
        label = "toggleTilePress",
    )

    val bgColor = when {
        active && colors.isEInk -> colors.accent
        active -> colors.accent.copy(alpha = 0.13f)
        colors.isEInk -> colors.surface
        else -> colors.cardBackground
    }
    val iconTint = when {
        active && colors.isEInk -> colors.textOnAccent
        active -> colors.accent
        colors.isEInk -> colors.textPrimary
        else -> colors.textSecondary
    }
    val valueColor = when {
        active && colors.isEInk -> colors.textOnAccent
        active -> colors.accent
        else -> colors.textSecondary
    }

    Row(
        modifier = modifier
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .heightIn(min = 44.dp)
            .clip(shape)
            .background(bgColor, shape)
            .eInkBorder(colors, shape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = 9.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(16.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = tileTextColor(colors, active),
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = value,
                color = valueColor,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                style = TextStyle(fontFeatureSettings = "tnum"),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun DockHeaderCircleButton(
    icon: ImageVector,
    contentDescription: String?,
    active: Boolean,
    onClick: () -> Unit,
) {
    val colors = AuroraTheme.colors
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(
                    color = when {
                        active && colors.isEInk -> colors.accent
                        active -> colors.accent.copy(alpha = 0.18f)
                        colors.isEInk -> colors.surface
                        else -> colors.cardBackground
                    },
                    shape = CircleShape,
                )
                .eInkBorder(colors, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = when {
                    active && colors.isEInk -> colors.textOnAccent
                    active -> colors.accent
                    else -> colors.textPrimary
                },
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
private fun InstrumentCell(
    label: String,
    value: String,
    anomaly: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = AuroraTheme.colors
    val bgColor = when {
        anomaly && colors.isEInk -> colors.accent
        anomaly -> colors.accent.copy(alpha = 0.18f)
        else -> Color.Transparent
    }
    val labelColor = when {
        anomaly && colors.isEInk -> colors.textOnAccent
        anomaly -> colors.accent
        else -> colors.textSecondary
    }
    val valueColor = when {
        anomaly && colors.isEInk -> colors.textOnAccent
        anomaly -> colors.accent
        else -> colors.textPrimary
    }

    Column(
        modifier = modifier
            .heightIn(min = 54.dp)
            .background(bgColor)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
    ) {
        Text(
            text = label,
            color = labelColor,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = value,
            color = valueColor,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Bold,
            style = TextStyle(fontFeatureSettings = "tnum"),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun InstrumentVerticalDivider(colors: AuroraColors) {
    Box(
        modifier = Modifier
            .width(1.dp)
            .height(28.dp)
            .background(colors.divider),
    )
}

@Composable
private fun DualPortalCard(
    title: String,
    subtitle: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = AuroraTheme.colors
    val shape = RoundedCornerShape(13.dp)
    Row(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(shape)
            .background(tileContainerColor(colors, selected = false), shape)
            .eInkBorder(colors, shape)
            .then(
                if (enabled) {
                    Modifier.clickable(role = Role.Button, onClick = onClick)
                } else {
                    Modifier
                },
            )
            .padding(horizontal = 11.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = colors.textPrimary,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                color = colors.textSecondary,
                fontSize = 11.sp,
                style = TextStyle(fontFeatureSettings = "tnum"),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (enabled) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = colors.textSecondary,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
private fun SessionChip(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = AuroraTheme.colors
    val shape = RoundedCornerShape(11.dp)
    val containerColor = when {
        selected && colors.isEInk -> colors.accent
        selected -> colors.accent.copy(alpha = 0.18f)
        colors.isEInk -> colors.surface
        else -> colors.cardBackground
    }
    val contentColor = when {
        selected && colors.isEInk -> colors.textOnAccent
        selected -> colors.accent
        colors.isEInk -> colors.textPrimary
        else -> colors.textSecondary
    }

    Row(
        modifier = Modifier
            .heightIn(min = 38.dp)
            .clip(shape)
            .background(containerColor, shape)
            .then(
                when {
                    colors.isEInk -> Modifier.border(1.5.dp, colors.textPrimary, shape)
                    selected -> Modifier.border(1.dp, colors.accent.copy(alpha = 0.48f), shape)
                    else -> Modifier
                },
            )
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(14.dp),
        )
        Text(
            text = label,
            color = contentColor,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
            style = TextStyle(fontFeatureSettings = "tnum"),
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun DockPortalRow(
    icon: ImageVector,
    title: String,
    onClick: () -> Unit,
    trailingBadge: String? = null,
    badgeAccent: Boolean = false,
    enabled: Boolean = true,
) {
    val colors = AuroraTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 38.dp)
            .then(
                if (enabled) {
                    Modifier.clickable(role = Role.Button, onClick = onClick)
                } else {
                    Modifier
                },
            )
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (enabled) colors.accent else colors.textSecondary,
            modifier = Modifier.size(17.dp),
        )
        Text(
            text = title,
            color = colors.textPrimary,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (!trailingBadge.isNullOrBlank()) {
            Text(
                text = trailingBadge,
                color = if (badgeAccent) colors.accent else colors.textSecondary,
                fontSize = 11.sp,
                fontWeight = if (badgeAccent) FontWeight.Bold else FontWeight.Medium,
                style = TextStyle(fontFeatureSettings = "tnum"),
                maxLines = 1,
                softWrap = false,
            )
        }
        if (enabled) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = colors.textSecondary,
                modifier = Modifier.size(17.dp),
            )
        }
    }
}

@Composable
private fun SubpageHeader(
    title: String,
    onBack: () -> Unit,
    onDismiss: () -> Unit,
    trailingBadge: String? = null,
) {
    val colors = AuroraTheme.colors
    val haptics = LocalAppHaptics.current

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier
                    .heightIn(min = 36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(tileContainerColor(colors, selected = false), RoundedCornerShape(10.dp))
                    .eInkBorder(colors, RoundedCornerShape(10.dp))
                    .clickable(role = Role.Button) {
                        haptics.tap()
                        onBack()
                    }
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = null,
                    tint = colors.textPrimary,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = stringResource(MR.strings.omnibuilder_action_back),
                    color = colors.textPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false,
                )
            }

            Text(
                text = title,
                color = colors.textPrimary,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )

            if (!trailingBadge.isNullOrBlank()) {
                Text(
                    text = trailingBadge,
                    color = colors.accent,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                    maxLines = 1,
                    softWrap = false,
                )
            }

            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(tileContainerColor(colors, selected = false), CircleShape)
                    .eInkBorder(colors, CircleShape)
                    .clickable(role = Role.Button) {
                        haptics.tap()
                        onDismiss()
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = stringResource(MR.strings.action_close),
                    tint = colors.textPrimary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        HorizontalHairline(colors = colors)
    }
}

@Composable
private fun QueueMorphView(
    state: ReelsApertureDeckState,
    actions: ReelsApertureDeckActions,
    onBack: () -> Unit,
) {
    val colors = AuroraTheme.colors
    val haptics = LocalAppHaptics.current
    val listState = rememberLazyListState(
        initialFirstVisibleItemIndex = state.currentIndex.coerceAtLeast(0),
    )
    val counterBadge = if (state.playlistItems.isNotEmpty()) {
        val safeCurrent = (state.currentIndex + 1).coerceIn(1, state.playlistItems.size)
        "$safeCurrent / ${state.playlistItems.size}"
    } else {
        null
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        SubpageHeader(
            title = stringResource(MR.strings.reels_drawer_tab_playlist),
            trailingBadge = counterBadge,
            onBack = onBack,
            onDismiss = actions.onDismiss,
        )

        if (state.playlistItems.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 28.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(MR.strings.reels_playlist_empty),
                    color = colors.textSecondary,
                    fontSize = 13.sp,
                )
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                itemsIndexed(
                    items = state.playlistItems,
                    key = { index, item -> "${index}_${item.id}" },
                ) { index, item ->
                    val isCurrent = index == state.currentIndex
                    PlaylistQueueRow(
                        item = item,
                        index = index,
                        isCurrent = isCurrent,
                        onClick = {
                            haptics.tap()
                            actions.onSelectPlaylistItem(index)
                            actions.onDismiss()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun StreamMorphView(
    state: ReelsApertureDeckState,
    actions: ReelsApertureDeckActions,
    onBack: () -> Unit,
) {
    val haptics = LocalAppHaptics.current

    Column(modifier = Modifier.fillMaxWidth()) {
        SubpageHeader(
            title = state.sourceName.ifBlank { stringResource(MR.strings.reels_deck_tab_stream) },
            onBack = onBack,
            onDismiss = actions.onDismiss,
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (state.sourceName.isNotBlank() || state.showSourcePicker) {
                DeckNavCard(
                    icon = Icons.Filled.PlayArrow,
                    title = state.sourceName.ifBlank { stringResource(MR.strings.reels_switch_source) },
                    subtitle = if (state.showSourcePicker) {
                        stringResource(MR.strings.reels_switch_source)
                    } else {
                        null
                    },
                    enabled = state.showSourcePicker,
                    onClick = {
                        haptics.tap()
                        actions.onOpenSourcePicker()
                        actions.onDismiss()
                    },
                )
            }

            if (state.showFilter) {
                DeckNavCard(
                    icon = Icons.Filled.FilterList,
                    title = stringResource(MR.strings.reels_filter_title),
                    subtitle = if (state.isFilterActive) {
                        stringResource(MR.strings.reels_selected)
                    } else {
                        null
                    },
                    active = state.isFilterActive,
                    onClick = {
                        haptics.tap()
                        actions.onOpenFilter()
                        actions.onDismiss()
                    },
                )
            }

            if (state.showCustomFeedsRow) {
                DeckNavCard(
                    icon = Icons.AutoMirrored.Filled.List,
                    title = stringResource(MR.strings.reels_custom_feeds),
                    onClick = {
                        haptics.tap()
                        actions.onOpenCustomFeeds()
                        actions.onDismiss()
                    },
                )
            }

            if (state.showNichesRow) {
                DeckNavCard(
                    icon = Icons.Outlined.GridView,
                    title = stringResource(MR.strings.reels_niches),
                    onClick = {
                        haptics.tap()
                        actions.onOpenNiches()
                        actions.onDismiss()
                    },
                )
            }

            if (state.showFollowsRow) {
                DeckNavCard(
                    icon = Icons.Outlined.Subscriptions,
                    title = stringResource(MR.strings.reels_following_feed),
                    onClick = {
                        haptics.tap()
                        actions.onOpenFollows()
                        actions.onDismiss()
                    },
                )
            }

            if (state.showNicheFollowRow) {
                DeckNavCard(
                    icon = if (state.isNicheFollowed) Icons.Filled.Person else Icons.Filled.PersonAdd,
                    title = stringResource(
                        if (state.isNicheFollowed) {
                            MR.strings.reels_following_niche
                        } else {
                            MR.strings.reels_follow_niche
                        },
                    ),
                    active = state.isNicheFollowed,
                    onClick = {
                        haptics.tap()
                        actions.onToggleNicheFollow()
                    },
                )
            }
        }
    }
}

@Composable
private fun VaultMorphView(
    state: ReelsApertureDeckState,
    actions: ReelsApertureDeckActions,
    onBack: () -> Unit,
) {
    val colors = AuroraTheme.colors
    val haptics = LocalAppHaptics.current

    Column(modifier = Modifier.fillMaxWidth()) {
        SubpageHeader(
            title = stringResource(MR.strings.reels_deck_tab_vault),
            onBack = onBack,
            onDismiss = actions.onDismiss,
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // 5 Vault Shortcuts: Albums, Favorites, Follows, History, Hidden
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    VaultShortcutTile(
                        icon = Icons.Outlined.Collections,
                        label = stringResource(MR.strings.reels_albums),
                        onClick = {
                            haptics.tap()
                            actions.onOpenAlbums()
                            actions.onDismiss()
                        },
                        modifier = Modifier.weight(1f),
                    )
                    VaultShortcutTile(
                        icon = Icons.Outlined.FavoriteBorder,
                        label = stringResource(MR.strings.reels_favorites_title),
                        onClick = {
                            haptics.tap()
                            actions.onOpenFavorites()
                            actions.onDismiss()
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    VaultShortcutTile(
                        icon = Icons.Outlined.History,
                        label = stringResource(MR.strings.reels_history_title),
                        onClick = {
                            haptics.tap()
                            actions.onOpenHistory()
                            actions.onDismiss()
                        },
                        modifier = Modifier.weight(1f),
                    )
                    VaultShortcutTile(
                        icon = Icons.Filled.VisibilityOff,
                        label = stringResource(MR.strings.reels_hidden_manage),
                        onClick = {
                            haptics.tap()
                            actions.onOpenHidden()
                            actions.onDismiss()
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
                if (state.showFollowsRow) {
                    VaultShortcutTile(
                        icon = Icons.Outlined.Subscriptions,
                        label = stringResource(MR.strings.reels_following_feed),
                        onClick = {
                            haptics.tap()
                            actions.onOpenFollows()
                            actions.onDismiss()
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            // Network & Offline section
            DeckSectionCard(title = stringResource(MR.strings.reels_drawer_tab_offline_network)) {
                DeckSwitchRow(
                    icon = Icons.Filled.Download,
                    title = stringResource(MR.strings.reels_preload),
                    checked = state.preloadEnabled,
                    onCheckedChange = {
                        haptics.tap()
                        actions.onTogglePreload()
                    },
                )
                DeckSwitchRow(
                    icon = Icons.Filled.Wifi,
                    title = stringResource(MR.strings.reels_preload_wifi_only),
                    subtitle = stringResource(MR.strings.reels_preload_wifi_only_subtitle),
                    checked = state.preloadWifiOnly,
                    onCheckedChange = {
                        haptics.tap()
                        actions.onTogglePreloadWifiOnly()
                    },
                )
                DeckSwitchRow(
                    icon = Icons.Filled.DataSaverOn,
                    title = stringResource(MR.strings.reels_data_saver_title),
                    subtitle = stringResource(MR.strings.reels_data_saver_subtitle),
                    checked = state.dataSaverEnabled,
                    onCheckedChange = {
                        haptics.tap()
                        actions.onToggleDataSaver()
                    },
                )

                HorizontalHairline(colors = colors)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(MR.strings.reels_offline_storage),
                        color = colors.textSecondary,
                        fontSize = 12.sp,
                    )
                    Text(
                        text = state.offlineUsedText.ifBlank { "0 B" },
                        color = colors.textPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                    )
                }

                LinearProgressIndicator(
                    progress = { state.offlineUsedFraction.coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(CircleShape),
                    color = if (colors.isEInk) colors.textPrimary else colors.accent,
                    trackColor = if (colors.isEInk) colors.surface else colors.divider,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    DeckActionButton(
                        icon = Icons.Outlined.DeleteSweep,
                        label = stringResource(MR.strings.reels_offline_storage),
                        onClick = {
                            haptics.tap()
                            actions.onClearOffline()
                        },
                        modifier = Modifier.weight(1f),
                    )
                    DeckActionButton(
                        icon = Icons.Filled.DeleteSweep,
                        label = stringResource(MR.strings.reels_clear_video_cache),
                        onClick = {
                            haptics.tap()
                            actions.onClearVideoCache()
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // Account section
            if (state.showAccount) {
                DeckSectionCard(title = stringResource(MR.strings.reels_account)) {
                    if (state.showLoginRow) {
                        if (state.isLoggedIn) {
                            DeckNavRow(
                                icon = Icons.Filled.Person,
                                title = stringResource(MR.strings.reels_logout),
                                subtitle = state.loggedInAccount?.let {
                                    stringResource(MR.strings.reels_logged_in_as, it)
                                },
                                onClick = {
                                    haptics.tap()
                                    actions.onLogout()
                                    actions.onDismiss()
                                },
                            )
                        } else {
                            DeckNavRow(
                                icon = Icons.Filled.Person,
                                title = stringResource(MR.strings.reels_login),
                                onClick = {
                                    haptics.tap()
                                    actions.onLoginRequest()
                                    actions.onDismiss()
                                },
                            )
                        }
                    }
                    if (state.showContentPrefsRow) {
                        DeckNavRow(
                            icon = Icons.Outlined.Tune,
                            title = stringResource(MR.strings.reels_content_prefs),
                            onClick = {
                                haptics.tap()
                                actions.onOpenContentPrefs()
                                actions.onDismiss()
                            },
                        )
                    }
                    if (state.showBlockedTagsRow) {
                        DeckNavRow(
                            icon = Icons.Outlined.Block,
                            title = stringResource(MR.strings.reels_blocked_tags),
                            onClick = {
                                haptics.tap()
                                actions.onOpenBlockedTags()
                                actions.onDismiss()
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PlaylistQueueRow(
    item: ShortVideoItem,
    index: Int,
    isCurrent: Boolean,
    onClick: () -> Unit,
) {
    val colors = AuroraTheme.colors
    val cardShape = RoundedCornerShape(14.dp)
    val thumbShape = RoundedCornerShape(10.dp)
    val context = LocalContext.current
    val posterUrl = item.posterUrlVertical ?: item.posterUrl

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(cardShape)
            .background(tileContainerColor(colors, isCurrent), cardShape)
            .eInkBorder(colors, cardShape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(width = 64.dp, height = 42.dp)
                .clip(thumbShape)
                .background(colors.background)
                .eInkBorder(colors, thumbShape),
            contentAlignment = Alignment.Center,
        ) {
            if (posterUrl.isNotBlank()) {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(posterUrl)
                        .crossfade(!colors.isEInk)
                        .build(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Text(
                    text = (item.author ?: item.title.orEmpty()).take(1).uppercase(),
                    color = if (isCurrent && colors.isEInk) colors.textOnAccent else colors.accent,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = item.title ?: stringResource(MR.strings.reels_untitled),
                color = tileTextColor(colors, isCurrent),
                fontSize = 12.5.sp,
                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            val authorLabel = item.author ?: stringResource(MR.strings.reels_unknown_author)
            val durationSec = item.durationSec?.roundToInt()
            val metaText = if (durationSec != null && durationSec > 0) {
                "@$authorLabel · ${stringResource(MR.strings.reels_duration_seconds, durationSec)}"
            } else {
                "@$authorLabel"
            }
            Text(
                text = metaText,
                color = if (isCurrent && colors.isEInk) {
                    colors.textOnAccent
                } else {
                    colors.textSecondary
                },
                fontSize = 11.sp,
                style = TextStyle(fontFeatureSettings = "tnum"),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        if (isCurrent) {
            Icon(
                imageVector = Icons.Filled.PlayArrow,
                contentDescription = stringResource(MR.strings.reels_selected),
                tint = if (colors.isEInk) colors.textOnAccent else colors.accent,
                modifier = Modifier.size(18.dp),
            )
        } else {
            Text(
                text = "#${index + 1}",
                color = colors.textSecondary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                style = TextStyle(fontFeatureSettings = "tnum"),
            )
        }
    }
}

@Composable
private fun VaultShortcutTile(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = AuroraTheme.colors
    val shape = RoundedCornerShape(14.dp)

    Row(
        modifier = modifier
            .heightIn(min = 52.dp)
            .clip(shape)
            .background(tileContainerColor(colors, selected = false), shape)
            .eInkBorder(colors, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.accent,
            modifier = Modifier.size(19.dp),
        )
        Text(
            text = label,
            color = colors.textPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun DeckSectionCard(
    title: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = AuroraTheme.colors
    val shape = RoundedCornerShape(14.dp)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(tileContainerColor(colors, selected = false), shape)
            .eInkBorder(colors, shape)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = title,
            color = colors.textSecondary,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.6.sp,
        )
        content()
    }
}

@Composable
private fun DeckNavCard(
    icon: ImageVector,
    title: String,
    onClick: () -> Unit,
    subtitle: String? = null,
    active: Boolean = false,
    enabled: Boolean = true,
) {
    val colors = AuroraTheme.colors
    val shape = RoundedCornerShape(14.dp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(shape)
            .background(tileContainerColor(colors, active), shape)
            .eInkBorder(colors, shape)
            .then(
                if (enabled) {
                    Modifier.clickable(role = Role.Button, onClick = onClick)
                } else {
                    Modifier
                },
            )
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (active && colors.isEInk) colors.textOnAccent else colors.accent,
            modifier = Modifier.size(18.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = tileTextColor(colors, active),
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    color = if (active && colors.isEInk) {
                        colors.textOnAccent
                    } else {
                        colors.textSecondary
                    },
                    fontSize = 11.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (enabled) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = if (active && colors.isEInk) colors.textOnAccent else colors.textSecondary,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun DeckNavRow(
    icon: ImageVector,
    title: String,
    onClick: () -> Unit,
    subtitle: String? = null,
) {
    val colors = AuroraTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.accent,
            modifier = Modifier.size(18.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = colors.textPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    color = colors.textSecondary,
                    fontSize = 11.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = colors.textSecondary,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun DeckSwitchRow(
    icon: ImageVector,
    title: String,
    checked: Boolean,
    onCheckedChange: () -> Unit,
    subtitle: String? = null,
) {
    val colors = AuroraTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(role = Role.Switch, onClick = onCheckedChange)
            .padding(horizontal = 4.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.accent,
            modifier = Modifier.size(18.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = colors.textPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    color = colors.textSecondary,
                    fontSize = 11.5.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Box(
            modifier = Modifier
                .size(width = 40.dp, height = 24.dp)
                .clip(CircleShape)
                .background(
                    color = when {
                        checked -> colors.accent
                        colors.isEInk -> colors.surface
                        else -> colors.divider
                    },
                    shape = CircleShape,
                )
                .eInkBorder(colors, CircleShape)
                .padding(3.dp),
            contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart,
        ) {
            Box(
                modifier = Modifier
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(
                        color = if (checked) colors.textOnAccent else colors.textSecondary,
                        shape = CircleShape,
                    ),
            )
        }
    }
}

@Composable
private fun DeckActionButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = AuroraTheme.colors
    val shape = RoundedCornerShape(10.dp)

    Row(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(shape)
            .background(colors.surface, shape)
            .eInkBorder(colors, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.textPrimary,
            modifier = Modifier.size(16.dp),
        )
        Text(
            text = label,
            color = colors.textPrimary,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun PortalDivider(colors: AuroraColors) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .height(if (colors.isEInk) 1.dp else 0.5.dp)
            .background(
                if (colors.isEInk) {
                    colors.textPrimary.copy(alpha = 0.35f)
                } else {
                    colors.divider.copy(alpha = 0.55f)
                },
            ),
    )
}

@Composable
private fun HorizontalHairline(colors: AuroraColors) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(if (colors.isEInk) 1.5.dp else 0.75.dp)
            .background(if (colors.isEInk) colors.textPrimary else colors.divider),
    )
}

private fun Modifier.eInkBorder(colors: AuroraColors, shape: Shape): Modifier {
    return if (colors.isEInk) border(1.5.dp, colors.textPrimary, shape) else this
}

private fun tileContainerColor(colors: AuroraColors, selected: Boolean): Color {
    return when {
        selected && colors.isEInk -> colors.accent
        selected -> colors.accent.copy(alpha = 0.14f)
        colors.isEInk -> colors.surface
        else -> colors.cardBackground
    }
}

private fun tileTextColor(colors: AuroraColors, selected: Boolean): Color {
    return when {
        selected && colors.isEInk -> colors.textOnAccent
        else -> colors.textPrimary
    }
}

private fun snapToVernierStep(speed: Float): Float {
    val clamped = speed.coerceIn(VERNIER_MIN_SPEED, VERNIER_MAX_SPEED)
    val steps = ((clamped - VERNIER_MIN_SPEED) / VERNIER_MAJOR_STEP).roundToInt()
    return (VERNIER_MIN_SPEED + steps * VERNIER_MAJOR_STEP)
        .coerceIn(VERNIER_MIN_SPEED, VERNIER_MAX_SPEED)
}

private fun formatSpeedBadge(speed: Float): String {
    val snapped = ((speed * 100f).roundToInt() / 100f).coerceIn(VERNIER_MIN_SPEED, VERNIER_MAX_SPEED)
    return String.format(Locale.US, "%.2f×", snapped)
}

private fun formatVernierTickLabel(speed: Float): String {
    return when {
        abs(speed - 0.5f) < 0.01f -> "0.5"
        abs(speed - 0.75f) < 0.01f -> "0.75"
        abs(speed - 1.0f) < 0.01f -> "1×"
        abs(speed - 1.25f) < 0.01f -> "1.25"
        abs(speed - 1.5f) < 0.01f -> "1.5"
        abs(speed - 1.75f) < 0.01f -> "1.75"
        abs(speed - 2.0f) < 0.01f -> "2×"
        else -> String.format(Locale.US, "%.2f", speed)
    }
}
