package eu.kanade.tachiyomi.ui.reels.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.OfflinePin
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import eu.kanade.presentation.theme.AuroraTheme
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource
import kotlin.math.roundToInt

@Composable
fun ReelsActionsColumn(
    isLiked: Boolean,
    isMuted: Boolean,
    onToggleLike: () -> Unit,
    onToggleMute: () -> Unit,
    onShare: () -> Unit,
    likesCount: Long? = null,
    onOpenHide: (() -> Unit)? = null,
    // B3.3 offline-copy slot (offline playlist only): null hides the slot.
    onToggleOffline: (() -> Unit)? = null,
    isOfflineStored: Boolean = false,
    offlineSizeText: String? = null,
    // Native window orientation toggle (U01): the thumb reaches the action rail, not the top
    // bar, and it sits right after Like so it reads as a view mode, not as a media action.
    landscape: Boolean = false,
    onToggleLandscape: () -> Unit = {},
    // Export-to-Downloads slot (portrait): same four meanings as the landscape rail pod —
    // idle starts, running cancels, partial continues, finished opens. Null hides the slot.
    onDownload: (() -> Unit)? = null,
    isDownloaded: Boolean = false,
    isDownloading: Boolean = false,
    isPartial: Boolean = false,
    downloadSizeText: String? = null,
    downloadProgress: Float? = null,
    onOpenDeck: (() -> Unit)? = null,
    deckBadgeActive: Boolean = false,
    compactApertureMode: Boolean = false,
    showUnmuteCue: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val auroraColors = AuroraTheme.colors
    val cinema = rememberReelsCinemaPalette(auroraColors)
    val isEInk = cinema.isEInk
    val defaultIconTint = if (cinema.isMonochromeEInk) cinema.textPrimary else Color.White.copy(alpha = 0.94f)
    val scaleHeart by animateFloatAsState(
        targetValue = if (isEInk) {
            1.0f
        } else if (isLiked) {
            1.15f
        } else {
            1.0f
        },
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "heart_scale",
    )

    val showLabels = true
    val isCompactAperture = compactApertureMode && onOpenDeck != null

    @Composable
    fun LikeItem() {
        val likeLabel = stringResource(
            if (isLiked) MR.strings.reels_feed_action_liked else MR.strings.reels_feed_action_like,
        )
        val likeStateA11y = stringResource(
            if (isLiked) MR.strings.reels_feed_action_liked_a11y else MR.strings.reels_feed_action_like,
        )
        val hasNumericLikes = likesCount != null && likesCount > 0L
        val visualLabel = likesCount?.takeIf { it > 0L }?.let(::formatCompactCount) ?: likeLabel
        ActionIconItem(
            icon = if (isLiked) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
            label = visualLabel,
            contentDescription = likeStateA11y,
            tint = if (isLiked) cinema.heart else defaultIconTint,
            modifier = Modifier.scale(scaleHeart),
            stateDescription = likeStateA11y,
            showLabel = showLabels,
            fontFeatureSettings = if (hasNumericLikes) "tnum" else null,
            onClick = onToggleLike,
        )
    }

    @Composable
    fun LandscapeItem() {
        ActionIconItem(
            icon = if (landscape) Icons.Filled.FullscreenExit else Icons.Filled.Fullscreen,
            label = stringResource(if (landscape) MR.strings.reels_action_portrait else MR.strings.reels_action_rotate),
            stateDescription = stringResource(
                if (landscape) MR.strings.reels_landscape_exit else MR.strings.reels_landscape_fullscreen,
            ),
            tint = if (landscape) cinema.accent else defaultIconTint,
            showLabel = showLabels,
            onClick = onToggleLandscape,
        )
    }

    @Composable
    fun DownloadItem() {
        val download = onDownload ?: return
        val downloadLabel = stringResource(MR.strings.reels_download_video)
        val runningLabel = stringResource(MR.strings.reels_download_cancel)
        val resumableLabel = stringResource(MR.strings.reels_download_resume)
        val hasPercent =
            isDownloading && downloadProgress != null && downloadProgress.isFinite() && downloadProgress in 0f..1f
        ActionIconItem(
            icon = if (isDownloaded || isPartial) Icons.Filled.DownloadDone else Icons.Outlined.Download,
            label = resolveDownloadActionLabel(
                isDownloading = isDownloading,
                sizeText = downloadSizeText,
                downloadLabel = if (isDownloaded) {
                    stringResource(MR.strings.reels_download_saved_short)
                } else {
                    downloadLabel
                },
                downloadingLabel = stringResource(MR.strings.reels_download_in_progress),
                progress = downloadProgress,
            ),
            stateDescription = when {
                isDownloading -> runningLabel
                isPartial -> resumableLabel
                isDownloaded -> stringResource(MR.strings.reels_download_saved)
                else -> downloadLabel
            },
            tint = when {
                cinema.isMonochromeEInk -> defaultIconTint
                isDownloaded -> cinema.success
                isPartial -> cinema.accent
                else -> defaultIconTint
            },
            showLabel = showLabels,
            isLoading = isDownloading,
            progress = downloadProgress,
            fontFeatureSettings = if (hasPercent) "tnum" else null,
            onClick = download,
        )
    }

    @Composable
    fun SoundItem() {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            AnimatedVisibility(
                visible = showUnmuteCue && isMuted,
                enter = if (isEInk) {
                    EnterTransition.None
                } else {
                    fadeIn(tween(180)) + expandHorizontally(expandFrom = Alignment.End, animationSpec = tween(220))
                },
                exit = if (isEInk) {
                    ExitTransition.None
                } else {
                    fadeOut(tween(160)) + shrinkHorizontally(shrinkTowards = Alignment.End, animationSpec = tween(200))
                },
            ) {
                ReelsSpatialUnmuteChip(
                    onClick = onToggleMute,
                    cinema = cinema,
                    visualHeight = 32.dp,
                )
            }
            ActionIconItem(
                icon = if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                label = stringResource(
                    if (isMuted) MR.strings.reels_feed_action_muted else MR.strings.reels_feed_action_sound,
                ),
                // TalkBack needs the CURRENT state, not only a static label.
                stateDescription = stringResource(
                    if (isMuted) MR.strings.reels_sound_off else MR.strings.reels_sound_on,
                ),
                tint = if (isMuted && !cinema.isMonochromeEInk) {
                    Color.White.copy(alpha = 0.84f)
                } else {
                    defaultIconTint
                },
                showLabel = showLabels,
                onClick = onToggleMute,
            )
        }
    }

    @Composable
    fun ShareItem() {
        ActionIconItem(
            icon = Icons.Filled.Share,
            label = stringResource(MR.strings.reels_feed_action_share),
            tint = defaultIconTint,
            showLabel = showLabels,
            onClick = onShare,
        )
    }

    @Composable
    fun HideItem() {
        if (onOpenHide != null) {
            ActionIconItem(
                icon = Icons.Filled.VisibilityOff,
                label = stringResource(MR.strings.reels_hide_menu),
                tint = defaultIconTint,
                showLabel = showLabels,
                onClick = onOpenHide,
            )
        }
    }

    @Composable
    fun OfflineItem() {
        // Show offline-copy slot only when primary download isn't present so the rail never
        // renders two competing Download icons in the same column.
        if (onToggleOffline != null && onDownload == null) {
            val offlineLabel = offlineSizeText?.takeIf { it.isNotBlank() }
                ?: stringResource(
                    if (isOfflineStored) MR.strings.reels_download_saved_short else MR.strings.reels_offline_short,
                )
            ActionIconItem(
                icon = if (isOfflineStored) Icons.Filled.OfflinePin else Icons.Outlined.Download,
                label = offlineLabel,
                tint = when {
                    cinema.isMonochromeEInk -> defaultIconTint
                    isOfflineStored -> cinema.success
                    else -> defaultIconTint
                },
                stateDescription = stringResource(
                    if (isOfflineStored) MR.strings.reels_offline_saved else MR.strings.reels_offline_save,
                ),
                showLabel = showLabels,
                onClick = onToggleOffline,
            )
        }
    }

    @Composable
    fun DeckItem() {
        val openDeck = onOpenDeck ?: return
        ActionIconItem(
            icon = Icons.Outlined.Tune,
            label = stringResource(MR.strings.reels_rail_action_options),
            contentDescription = stringResource(MR.strings.reels_deck_title),
            tint = defaultIconTint,
            showLabel = showLabels,
            badgeActive = deckBadgeActive,
            useCapsuleContainer = false,
            onClick = openDeck,
        )
    }

    // In compact aperture mode, render Sound/Mute, Like, Rotate, and Options in the thumb zone.
    // Otherwise keep the legacy full rail with destructive Hide separated at the top.
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(if (isCompactAperture) 10.dp else 8.dp),
        horizontalAlignment = Alignment.End,
    ) {
        if (isCompactAperture) {
            SoundItem()
            LikeItem()
            LandscapeItem()
            DeckItem()
        } else {
            if (onOpenHide != null) {
                HideItem()
                Spacer(modifier = Modifier.height(6.dp))
            }
            SoundItem()
            LandscapeItem()
            DownloadItem()
            OfflineItem()
            ShareItem()
            LikeItem()
        }
    }
}

/**
 * Smart context-aware portrait-to-landscape pill rendered over wide clips when auto-rotate is off.
 */
@Composable
fun ReelsSmartRotatePill(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val auroraColors = AuroraTheme.colors
    val isEInk = auroraColors.isEInk
    val label = stringResource(MR.strings.reels_smart_rotate_wide)
    val pillShape = RoundedCornerShape(999.dp)
    val backgroundColor = if (isEInk) {
        auroraColors.surface
    } else {
        Color.White.copy(alpha = 0.12f).compositeOver(Color.Black.copy(alpha = 0.38f))
    }
    val borderColor = if (isEInk) {
        auroraColors.textPrimary
    } else {
        Color.White.copy(alpha = 0.15f)
    }
    val borderWidth = if (isEInk) 1.5.dp else 0.75.dp
    val contentColor = if (isEInk) auroraColors.textPrimary else Color.White.copy(alpha = 0.94f)
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed && !isEInk) 0.968f else 1f,
        animationSpec = if (isEInk) {
            snap()
        } else {
            spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMediumLow,
            )
        },
        label = "smart_rotate_press_scale",
    )

    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .graphicsLayer {
                if (!isEInk) {
                    scaleX = pressScale
                    scaleY = pressScale
                }
            }
            .semantics {
                role = Role.Button
                contentDescription = label
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier
                .height(28.dp)
                .clip(pillShape)
                .background(backgroundColor, pillShape)
                .border(borderWidth, borderColor, pillShape)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = Icons.Filled.Fullscreen,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = label,
                color = contentColor,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun ActionIconItem(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    contentDescription: String = label,
    stateDescription: String? = null,
    showLabel: Boolean = true,
    isLoading: Boolean = false,
    progress: Float? = null,
    badgeActive: Boolean = false,
    useCapsuleContainer: Boolean = false,
    fontFeatureSettings: String? = null,
) {
    val auroraColors = AuroraTheme.colors
    val cinema = rememberReelsCinemaPalette(auroraColors)
    val isEInk = cinema.isEInk
    val resolvedTint = if (cinema.isMonochromeEInk && tint == Color.White) {
        cinema.textPrimary
    } else {
        tint
    }
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed && !isEInk) 0.968f else 1f,
        animationSpec = if (isEInk) {
            snap()
        } else {
            spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMediumLow,
            )
        },
        label = "action_item_press_scale",
    )
    val touchShape = if (useCapsuleContainer) RoundedCornerShape(17.dp) else RoundedCornerShape(12.dp)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
        modifier = modifier
            .defaultMinSize(minWidth = 52.dp, minHeight = 48.dp)
            .widthIn(max = 64.dp)
            .graphicsLayer {
                if (!isEInk) {
                    scaleX = pressScale
                    scaleY = pressScale
                }
            }
            .semantics {
                role = Role.Button
                this.contentDescription = contentDescription
                if (stateDescription != null) this.stateDescription = stateDescription
            }
            .clip(touchShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .padding(vertical = 2.dp),
    ) {
        // Bare 26dp glyph over the right-edge scrim (no glass circle wrapper) inside a cohesive
        // 52..64dp × ≥48dp touch unit. Optical Dock uses a 44dp frosted squircle; E-ink keeps solid
        // high-contrast backplates with 1.5dp borders derived from ReelsCinemaPalette.
        val iconBoxHeight = when {
            useCapsuleContainer -> 44.dp
            isEInk -> 38.dp
            else -> 32.dp
        }
        Box(
            modifier = Modifier
                .defaultMinSize(minWidth = 44.dp)
                .height(iconBoxHeight),
            contentAlignment = Alignment.Center,
        ) {
            val content: @Composable (androidx.compose.ui.unit.Dp) -> Unit = { iconSize ->
                if (isLoading) {
                    val spinnerSize = if (isEInk) 20.dp else 24.dp
                    if (progress == null) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(spinnerSize),
                            color = resolvedTint,
                            strokeWidth = 2.5.dp,
                        )
                    } else {
                        CircularProgressIndicator(
                            progress = { progress.coerceIn(0f, 1f) },
                            modifier = Modifier.size(spinnerSize),
                            color = resolvedTint,
                            strokeWidth = 2.5.dp,
                        )
                    }
                } else {
                    ReelsChromeIcon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = resolvedTint,
                        size = iconSize,
                        eInk = isEInk,
                    )
                }
            }

            if (useCapsuleContainer) {
                val squircleShape = RoundedCornerShape(15.dp)
                val squircleBackground = if (isEInk) {
                    cinema.capsuleBg
                } else {
                    Color.White.copy(alpha = 0.12f).compositeOver(Color.Black.copy(alpha = 0.36f))
                }
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(squircleShape)
                        .background(
                            color = squircleBackground,
                            shape = squircleShape,
                        )
                        .border(
                            width = if (isEInk) 1.5.dp else 0.75.dp,
                            color = if (isEInk) cinema.sheetBorder else Color.White.copy(alpha = 0.14f),
                            shape = squircleShape,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    if (!isEInk) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .fillMaxWidth()
                                .height(0.5.dp)
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(
                                            Color.Transparent,
                                            Color.White.copy(alpha = 0.22f),
                                            Color.Transparent,
                                        ),
                                    ),
                                ),
                        )
                    }
                    content(if (isEInk) 20.dp else 22.dp)
                    if (badgeActive) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 6.dp, end = 6.dp)
                                .size(5.dp)
                                .clip(CircleShape)
                                .background(
                                    color = if (cinema.isMonochromeEInk) cinema.textPrimary else cinema.accent,
                                    shape = CircleShape,
                                ),
                        )
                    }
                }
            } else if (isEInk) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(cinema.capsuleBg, CircleShape)
                        .border(1.5.dp, cinema.sheetBorder, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    content(20.dp)
                }
            } else {
                content(26.dp)
            }

            if (badgeActive && !useCapsuleContainer) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 2.dp, end = 5.dp)
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(cinema.accent, CircleShape)
                        .border(
                            width = 1.5.dp,
                            color = if (cinema.isMonochromeEInk) {
                                cinema.sheetBg
                            } else {
                                Color(0xD9080A0F)
                            },
                            shape = CircleShape,
                        ),
                )
            }
        }
        if (showLabel) {
            Text(
                text = label,
                fontSize = 10.5.sp,
                lineHeight = 13.sp,
                letterSpacing = (-0.1).sp,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center,
                color = if (isEInk) cinema.textPrimary else Color.White.copy(alpha = 0.94f),
                style = if (isEInk) {
                    MaterialTheme.typography.labelSmall.copy(
                        shadow = null,
                        fontFeatureSettings = fontFeatureSettings,
                    )
                } else {
                    MaterialTheme.typography.labelSmall.copy(
                        fontFeatureSettings = fontFeatureSettings,
                        shadow = Shadow(
                            color = Color.Black.copy(alpha = 0.85f),
                            offset = Offset(0f, 1f),
                            blurRadius = 6f,
                        ),
                    )
                },
                modifier = if (isEInk) {
                    Modifier
                        .background(cinema.capsuleBg, RoundedCornerShape(4.dp))
                        .border(1.dp, cinema.sheetBorder, RoundedCornerShape(4.dp))
                        .padding(horizontal = 4.dp, vertical = 1.dp)
                } else {
                    Modifier.padding(horizontal = 2.dp)
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

internal fun resolveDownloadActionLabel(
    isDownloading: Boolean,
    sizeText: String?,
    downloadLabel: String,
    downloadingLabel: String,
    progress: Float? = null,
): String {
    if (isDownloading) {
        val validProgress = progress?.takeIf { it.isFinite() && it in 0f..1f }
        if (validProgress != null) {
            return "${(validProgress * 100f).roundToInt()}%"
        }
        return downloadingLabel
    }
    return sizeText?.takeIf { it.isNotBlank() } ?: downloadLabel
}
