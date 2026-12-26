package eu.kanade.tachiyomi.ui.reels.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Brightness6
import androidx.compose.material.icons.filled.DataSaverOn
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.outlined.AspectRatio
import androidx.compose.material.icons.outlined.Audiotrack
import androidx.compose.material.icons.outlined.ClosedCaption
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.presentation.components.AuroraCapsuleTabs
import eu.kanade.presentation.components.AuroraFrostDialog
import eu.kanade.presentation.theme.AuroraTheme
import eu.kanade.tachiyomi.animesource.model.ShortVideoItem
import eu.kanade.tachiyomi.ui.reels.player.ReelsTracksSnapshot
import eu.kanade.tachiyomi.ui.reels.player.formatTrackLanguageName
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.i18n.stringResource
import kotlin.math.roundToInt

/**
 * Settings window for native landscape reels (Prototype v2): a centered Aurora frost dialog
 * (system blur + dim, rim-light edge, header close button) with capsule tabs — Player,
 * Network & Offline, Playlist.
 */
@Composable
fun ReelsAuroraFrostDrawer(
    isOpen: Boolean,
    initialTab: Int = 0,
    currentItem: ShortVideoItem? = null,
    playlistItems: List<ShortVideoItem> = emptyList(),
    currentPlaylistIndex: Int = 0,
    isHdQuality: Boolean = true,
    onToggleQuality: () -> Unit = {},
    qualityModeEnabled: Boolean = false,
    qualityLabel: String? = null,
    onOpenQualityVideo: () -> Unit = {},
    onOpenQualityDefault: () -> Unit = {},
    tracks: ReelsTracksSnapshot = ReelsTracksSnapshot(),
    preferredAudioLanguage: String = SourcePreferences.REELS_TRACK_AUTO,
    preferredSubtitleMode: String = SourcePreferences.REELS_TRACK_AUTO,
    onOpenTracks: ((ReelsTracksDialogTab) -> Unit)? = null,
    isCropMode: Boolean = false,
    onToggleCropMode: () -> Unit = {},
    playbackSpeed: Float = 1f,
    onSetPlaybackSpeed: (Float) -> Unit = {},
    isAutoAdvance: Boolean = false,
    onToggleAutoAdvance: () -> Unit = {},
    landscapeBrightnessGestureEnabled: Boolean = true,
    onToggleLandscapeBrightnessGesture: () -> Unit = {},
    landscapeVolumeGestureEnabled: Boolean = true,
    onToggleLandscapeVolumeGesture: () -> Unit = {},
    landscapePullUpSeekEnabled: Boolean = true,
    onToggleLandscapePullUpSeek: () -> Unit = {},
    sleepTimerValue: String = "",
    onCycleSleepTimer: () -> Unit = {},
    isIncognito: Boolean = false,
    onToggleIncognito: () -> Unit = {},
    isDownloaded: Boolean = false,
    isDownloading: Boolean = false,
    isPartial: Boolean = false,
    downloadSizeText: String? = null,
    onDownloadCurrent: (() -> Unit)? = null,
    preloadWifiOnly: Boolean = false,
    onTogglePreloadWifiOnly: () -> Unit = {},
    dataSaverEnabled: Boolean = false,
    onToggleDataSaver: () -> Unit = {},
    offlineUsedText: String = "",
    offlineUsedFraction: Float = 0f,
    canClearOffline: Boolean = false,
    onClearVideoCache: () -> Unit = {},
    onClearOffline: () -> Unit = {},
    onOpenHide: (() -> Unit)? = null,
    currentSourceName: String? = null,
    onOpenSource: (() -> Unit)? = null,
    onExcludeSourceFromMix: (() -> Unit)? = null,
    onSelectClip: (Int) -> Unit = {},
    onDismiss: () -> Unit,
) {
    if (!isOpen) return

    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 2)) }
    val tabTitles = listOf(
        stringResource(MR.strings.reels_drawer_tab_player),
        stringResource(MR.strings.reels_drawer_tab_offline_network),
        stringResource(MR.strings.reels_drawer_tab_playlist),
    )
    val speeds = listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f)

    // Centered frost window (AGENTS canon for settings modals) instead of the side
    // slide-over: the full-screen black scrim read as a dead black block over the video.
    // Tabs 0/1 scroll internally and the playlist is a LazyColumn, so the dialog content
    // must stay a bounded, non-scrolling area (innerScroll would hand it infinite height).
    AuroraFrostDialog(
        onDismiss = onDismiss,
        title = when (selectedTab) {
            0 -> stringResource(MR.strings.reels_drawer_title_player)
            1 -> stringResource(MR.strings.reels_drawer_title_offline_network)
            else -> stringResource(MR.strings.reels_drawer_title_playlist)
        },
        innerScroll = false,
    ) {
        AuroraCapsuleTabs(
            titles = tabTitles,
            selectedIndex = selectedTab,
            onSelect = { selectedTab = it },
            modifier = Modifier.fillMaxWidth(),
        )

        Spacer(Modifier.height(8.dp))

        // Tab Contents
        when (selectedTab) {
            0 -> PlayerTabContent(
                isHdQuality = isHdQuality,
                onToggleQuality = onToggleQuality,
                qualityModeEnabled = qualityModeEnabled,
                qualityLabel = qualityLabel,
                onOpenQualityVideo = onOpenQualityVideo,
                onOpenQualityDefault = onOpenQualityDefault,
                tracks = tracks,
                preferredAudioLanguage = preferredAudioLanguage,
                preferredSubtitleMode = preferredSubtitleMode,
                onOpenTracks = onOpenTracks,
                isCropMode = isCropMode,
                onToggleCropMode = onToggleCropMode,
                playbackSpeed = playbackSpeed,
                speeds = speeds,
                onSetPlaybackSpeed = onSetPlaybackSpeed,
                isAutoAdvance = isAutoAdvance,
                onToggleAutoAdvance = onToggleAutoAdvance,
                landscapeBrightnessGestureEnabled = landscapeBrightnessGestureEnabled,
                onToggleLandscapeBrightnessGesture = onToggleLandscapeBrightnessGesture,
                landscapeVolumeGestureEnabled = landscapeVolumeGestureEnabled,
                onToggleLandscapeVolumeGesture = onToggleLandscapeVolumeGesture,
                landscapePullUpSeekEnabled = landscapePullUpSeekEnabled,
                onToggleLandscapePullUpSeek = onToggleLandscapePullUpSeek,
                sleepTimerValue = sleepTimerValue,
                onCycleSleepTimer = onCycleSleepTimer,
                isIncognito = isIncognito,
                onToggleIncognito = onToggleIncognito,
                onOpenHide = onOpenHide,
                currentSourceName = currentSourceName,
                onOpenSource = onOpenSource?.let { cb ->
                    {
                        cb()
                        onDismiss()
                    }
                },
                onExcludeSourceFromMix = onExcludeSourceFromMix?.let { cb ->
                    {
                        cb()
                        onDismiss()
                    }
                },
            )
            1 -> NetworkOfflineTabContent(
                currentItem = currentItem,
                isDownloaded = isDownloaded,
                isDownloading = isDownloading,
                isPartial = isPartial,
                downloadSizeText = downloadSizeText,
                onDownloadCurrent = onDownloadCurrent,
                preloadWifiOnly = preloadWifiOnly,
                onTogglePreloadWifiOnly = onTogglePreloadWifiOnly,
                dataSaverEnabled = dataSaverEnabled,
                onToggleDataSaver = onToggleDataSaver,
                offlineUsedText = offlineUsedText,
                offlineUsedFraction = offlineUsedFraction,
                canClearOffline = canClearOffline,
                onClearVideoCache = onClearVideoCache,
                onClearOffline = onClearOffline,
            )
            2 -> PlaylistTabContent(
                items = playlistItems,
                currentIndex = currentPlaylistIndex,
                onSelectClip = {
                    onSelectClip(it)
                    onDismiss()
                },
            )
        }
    }
}

@Composable
private fun PlayerTabContent(
    isHdQuality: Boolean,
    onToggleQuality: () -> Unit,
    qualityModeEnabled: Boolean,
    qualityLabel: String?,
    onOpenQualityVideo: () -> Unit,
    onOpenQualityDefault: () -> Unit,
    tracks: ReelsTracksSnapshot,
    preferredAudioLanguage: String,
    preferredSubtitleMode: String,
    onOpenTracks: ((ReelsTracksDialogTab) -> Unit)?,
    isCropMode: Boolean,
    onToggleCropMode: () -> Unit,
    playbackSpeed: Float,
    speeds: List<Float>,
    onSetPlaybackSpeed: (Float) -> Unit,
    isAutoAdvance: Boolean,
    onToggleAutoAdvance: () -> Unit,
    landscapeBrightnessGestureEnabled: Boolean,
    onToggleLandscapeBrightnessGesture: () -> Unit,
    landscapeVolumeGestureEnabled: Boolean,
    onToggleLandscapeVolumeGesture: () -> Unit,
    landscapePullUpSeekEnabled: Boolean,
    onToggleLandscapePullUpSeek: () -> Unit,
    sleepTimerValue: String,
    onCycleSleepTimer: () -> Unit,
    isIncognito: Boolean,
    onToggleIncognito: () -> Unit,
    onOpenHide: (() -> Unit)? = null,
    currentSourceName: String? = null,
    onOpenSource: (() -> Unit)? = null,
    onExcludeSourceFromMix: (() -> Unit)? = null,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Card: Video & Quality
        FrostCard(title = stringResource(MR.strings.reels_drawer_section_video_quality)) {
            if (qualityModeEnabled) {
                FrostNavRow(
                    icon = Icons.Filled.HighQuality,
                    title = stringResource(AYMR.strings.reels_quality_video),
                    subtitle = qualityLabel ?: stringResource(AYMR.strings.reels_quality_loading),
                    onClick = onOpenQualityVideo,
                )
                FrostNavRow(
                    icon = Icons.Outlined.AspectRatio,
                    title = stringResource(AYMR.strings.reels_quality_default),
                    subtitle = stringResource(AYMR.strings.reels_quality_global_description),
                    onClick = onOpenQualityDefault,
                )
            } else {
                FrostSwitchRow(
                    icon = Icons.Filled.HighQuality,
                    title = stringResource(MR.strings.reels_quality_hd_title),
                    subtitle = if (isHdQuality) {
                        qualityLabel?.takeIf { it.isNotBlank() }
                            ?: stringResource(MR.strings.reels_quality_hd_subtitle)
                    } else {
                        stringResource(MR.strings.reels_quality_sd_subtitle)
                    },
                    checked = isHdQuality,
                    onCheckedChange = onToggleQuality,
                )
            }
            FrostSwitchRow(
                icon = Icons.Outlined.AspectRatio,
                title = stringResource(MR.strings.reels_aspect_mode_title),
                subtitle = stringResource(
                    if (isCropMode) {
                        MR.strings.reels_aspect_mode_fill
                    } else {
                        MR.strings.reels_aspect_mode_fit
                    },
                ),
                checked = isCropMode,
                onCheckedChange = onToggleCropMode,
            )
            if (onOpenTracks != null &&
                (tracks.hasMultipleAudio || preferredAudioLanguage != SourcePreferences.REELS_TRACK_AUTO)
            ) {
                val audioValue = tracks.selectedAudio?.let { track ->
                    if (track.isFallbackLabel) {
                        stringResource(
                            MR.strings.reels_track_fallback,
                            track.label.toIntOrNull() ?: track.fallbackIndex,
                        )
                    } else {
                        track.label
                    }
                }
                    ?: formatTrackLanguageName(preferredAudioLanguage)
                        ?.takeIf { preferredAudioLanguage != SourcePreferences.REELS_TRACK_AUTO }
                    ?: stringResource(MR.strings.reels_cc_auto_short)
                FrostNavRow(
                    icon = Icons.Outlined.Audiotrack,
                    title = stringResource(MR.strings.reels_audio_track),
                    subtitle = audioValue,
                    onClick = { onOpenTracks(ReelsTracksDialogTab.AUDIO) },
                )
            }
            if (onOpenTracks != null &&
                (tracks.hasSubtitles || preferredSubtitleMode != SourcePreferences.REELS_TRACK_AUTO)
            ) {
                val subValue = if (preferredSubtitleMode == SourcePreferences.REELS_TRACK_OFF ||
                    tracks.isTextDisabled
                ) {
                    stringResource(MR.strings.reels_off_short)
                } else {
                    tracks.selectedText?.let { track ->
                        if (track.isFallbackLabel) {
                            stringResource(
                                MR.strings.reels_track_fallback,
                                track.label.toIntOrNull() ?: track.fallbackIndex,
                            )
                        } else {
                            track.label
                        }
                    }
                        ?: formatTrackLanguageName(preferredSubtitleMode)
                            ?.takeIf { preferredSubtitleMode != SourcePreferences.REELS_TRACK_AUTO }
                        ?: stringResource(MR.strings.reels_cc_auto_short)
                }
                FrostNavRow(
                    icon = Icons.Outlined.ClosedCaption,
                    title = stringResource(MR.strings.reels_subtitles),
                    subtitle = subValue,
                    onClick = { onOpenTracks(ReelsTracksDialogTab.SUBTITLES) },
                )
            }
        }

        // Card: Playback Speed
        FrostCard(title = stringResource(MR.strings.reels_drawer_section_playback_speed)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                speeds.forEach { speed ->
                    val isSelected = (playbackSpeed == speed)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(
                                if (isSelected) {
                                    AuroraTheme.colors.accent.copy(
                                        alpha = 0.22f,
                                    )
                                } else {
                                    Color.White.copy(alpha = 0.05f)
                                },
                            )
                            .border(
                                1.dp,
                                if (isSelected) AuroraTheme.colors.accent else Color.White.copy(alpha = 0.10f),
                                RoundedCornerShape(8.dp),
                            )
                            .clickable { onSetPlaybackSpeed(speed) }
                            .padding(vertical = 7.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "${speed}x",
                            color = if (isSelected) AuroraTheme.colors.accent else Color.White.copy(alpha = 0.9f),
                            fontSize = 11.5.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        )
                    }
                }
            }
        }

        // Card: Landscape Gestures
        FrostCard(title = stringResource(MR.strings.reels_landscape_gestures_section)) {
            FrostSwitchRow(
                icon = Icons.Filled.Brightness6,
                title = stringResource(MR.strings.reels_gesture_brightness_title),
                subtitle = stringResource(MR.strings.reels_gesture_brightness_subtitle),
                checked = landscapeBrightnessGestureEnabled,
                onCheckedChange = onToggleLandscapeBrightnessGesture,
            )
            FrostSwitchRow(
                icon = Icons.AutoMirrored.Filled.VolumeUp,
                title = stringResource(MR.strings.reels_gesture_volume_title),
                subtitle = stringResource(MR.strings.reels_gesture_volume_subtitle),
                checked = landscapeVolumeGestureEnabled,
                onCheckedChange = onToggleLandscapeVolumeGesture,
            )
            FrostSwitchRow(
                icon = Icons.Filled.FastForward,
                title = stringResource(MR.strings.reels_gesture_pull_up_seek_title),
                subtitle = stringResource(MR.strings.reels_gesture_pull_up_seek_subtitle),
                checked = landscapePullUpSeekEnabled,
                onCheckedChange = onToggleLandscapePullUpSeek,
            )
        }

        // Card: Automation & Sleep
        FrostCard(title = stringResource(MR.strings.reels_drawer_section_automation_sleep)) {
            FrostSwitchRow(
                icon = Icons.Filled.PlayArrow,
                title = stringResource(MR.strings.reels_auto_advance),
                subtitle = stringResource(MR.strings.reels_auto_advance_subtitle),
                checked = isAutoAdvance,
                onCheckedChange = onToggleAutoAdvance,
            )
            val resolvedSleepTimer = sleepTimerValue.ifBlank { stringResource(MR.strings.reels_off_short) }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onCycleSleepTimer)
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f, fill = false),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Timer,
                        contentDescription = null,
                        tint = AuroraTheme.colors.accent,
                        modifier = Modifier.size(16.dp),
                    )
                    Column {
                        Text(
                            text = stringResource(MR.strings.reels_sleep_timer),
                            color = Color.White,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = stringResource(MR.strings.reels_sleep_timer_current, resolvedSleepTimer),
                            color = Color.White.copy(alpha = 0.55f),
                            fontSize = 11.sp,
                        )
                    }
                }
                Text(
                    text = resolvedSleepTimer,
                    color = AuroraTheme.colors.accent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        // Card: Feed Privacy
        FrostCard(title = stringResource(MR.strings.reels_drawer_section_privacy)) {
            FrostSwitchRow(
                icon = Icons.Filled.VisibilityOff,
                title = stringResource(MR.strings.reels_incognito),
                subtitle = stringResource(MR.strings.reels_incognito_subtitle),
                checked = isIncognito,
                onCheckedChange = onToggleIncognito,
            )
            if (onOpenHide != null) {
                FrostNavRow(
                    icon = Icons.Filled.VisibilityOff,
                    title = stringResource(MR.strings.reels_hide_menu),
                    subtitle = stringResource(MR.strings.reels_hide_dialog_title),
                    onClick = onOpenHide,
                )
            }
        }

        if (!currentSourceName.isNullOrBlank() && (onOpenSource != null || onExcludeSourceFromMix != null)) {
            FrostCard(title = stringResource(MR.strings.reels_mix_source_section)) {
                if (onOpenSource != null) {
                    FrostNavRow(
                        icon = Icons.AutoMirrored.Filled.OpenInNew,
                        title = stringResource(MR.strings.reels_mix_open_plugin, currentSourceName),
                        subtitle = stringResource(MR.strings.reels_mix_open_plugin_desc),
                        onClick = onOpenSource,
                    )
                }
                if (onExcludeSourceFromMix != null) {
                    FrostNavRow(
                        icon = Icons.Filled.VisibilityOff,
                        title = stringResource(MR.strings.reels_mix_exclude_plugin),
                        subtitle = stringResource(MR.strings.reels_mix_exclude_plugin_desc, currentSourceName),
                        onClick = onExcludeSourceFromMix,
                    )
                }
            }
        }

        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun NetworkOfflineTabContent(
    currentItem: ShortVideoItem?,
    isDownloaded: Boolean,
    isDownloading: Boolean,
    isPartial: Boolean,
    downloadSizeText: String?,
    onDownloadCurrent: (() -> Unit)?,
    preloadWifiOnly: Boolean,
    onTogglePreloadWifiOnly: () -> Unit,
    dataSaverEnabled: Boolean,
    onToggleDataSaver: () -> Unit,
    offlineUsedText: String,
    offlineUsedFraction: Float,
    canClearOffline: Boolean,
    onClearVideoCache: () -> Unit,
    onClearOffline: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Card: Current Video
        FrostCard(title = stringResource(MR.strings.reels_download_current)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f, fill = false)) {
                    Text(
                        text =
                        currentItem?.title ?: currentItem?.author
                            ?: stringResource(MR.strings.reels_download_current),
                        color = Color.White,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (!downloadSizeText.isNullOrBlank()) {
                        Text(
                            text = downloadSizeText,
                            color = Color.White.copy(alpha = 0.55f),
                            fontSize = 11.sp,
                        )
                    }
                }
                Button(
                    onClick = { onDownloadCurrent?.invoke() },
                    enabled = onDownloadCurrent != null,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isDownloaded) {
                            AuroraTheme.colors.success.copy(alpha = 0.22f)
                        } else {
                            AuroraTheme.colors.accent
                        },
                        contentColor = if (isDownloaded) {
                            AuroraTheme.colors.success
                        } else {
                            AuroraTheme.colors.textOnAccent
                        },
                    ),
                    modifier = Modifier.height(32.dp),
                ) {
                    Text(
                        text = stringResource(
                            when {
                                isDownloading -> MR.strings.reels_download_cancel
                                isPartial -> MR.strings.reels_download_resume
                                isDownloaded -> MR.strings.reels_download_open
                                else -> MR.strings.reels_download_video
                            },
                        ),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }

        // Card: Preload Policy
        FrostCard(title = stringResource(MR.strings.reels_drawer_section_preload)) {
            FrostSwitchRow(
                icon = Icons.Filled.Wifi,
                title = stringResource(MR.strings.reels_preload_wifi_only),
                subtitle = stringResource(MR.strings.reels_preload_wifi_only_subtitle),
                checked = preloadWifiOnly,
                onCheckedChange = onTogglePreloadWifiOnly,
            )
            FrostSwitchRow(
                icon = Icons.Filled.DataSaverOn,
                title = stringResource(MR.strings.reels_data_saver_title),
                subtitle = stringResource(MR.strings.reels_data_saver_subtitle),
                checked = dataSaverEnabled,
                onCheckedChange = onToggleDataSaver,
            )
        }

        // Card: Offline Storage
        FrostCard(title = stringResource(MR.strings.reels_drawer_section_offline_storage)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(MR.strings.reels_offline_storage),
                    color = Color.White.copy(alpha = 0.6f),
                    fontSize = 12.sp,
                )
                Text(
                    text = offlineUsedText.ifBlank { "0 B" },
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            // Storage Bar Indicator
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.08f)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(offlineUsedFraction.coerceIn(0f, 1f))
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(AuroraTheme.colors.accent),
                )
            }
            Spacer(Modifier.height(2.dp))
            Button(
                onClick = onClearVideoCache,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.White.copy(alpha = 0.08f),
                    contentColor = Color.White,
                ),
                modifier = Modifier.fillMaxWidth().height(36.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.DeleteSweep,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.8f),
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = stringResource(MR.strings.reels_clear_video_cache),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
            if (canClearOffline) {
                Spacer(Modifier.height(4.dp))
                Button(
                    onClick = onClearOffline,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.White.copy(alpha = 0.08f),
                        contentColor = Color.White,
                    ),
                    modifier = Modifier.fillMaxWidth().height(36.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DeleteSweep,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.8f),
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = stringResource(MR.strings.reels_offline_storage),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun PlaylistTabContent(
    items: List<ShortVideoItem>,
    currentIndex: Int,
    onSelectClip: (Int) -> Unit,
) {
    if (items.isEmpty()) {
        Box(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = stringResource(MR.strings.reels_playlist_empty),
                color = Color.White.copy(alpha = 0.5f),
                fontSize = 13.sp,
            )
        }
        return
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        itemsIndexed(items) { index, clip ->
            val isCurrent = (index == currentIndex)
            val cardShape = RoundedCornerShape(12.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(cardShape)
                    .background(
                        if (isCurrent) {
                            AuroraTheme.colors.accent.copy(
                                alpha = 0.14f,
                            )
                        } else {
                            Color.White.copy(alpha = 0.04f)
                        },
                        cardShape,
                    )
                    .border(
                        1.dp,
                        if (isCurrent) AuroraTheme.colors.accent else Color.White.copy(alpha = 0.08f),
                        cardShape,
                    )
                    .clickable { onSelectClip(index) }
                    .padding(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Thumbnail Poster
                val context = LocalContext.current
                val posterUrl = clip.posterUrlVertical ?: clip.posterUrl
                Box(
                    modifier = Modifier
                        .size(width = 68.dp, height = 44.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.Black),
                    contentAlignment = Alignment.Center,
                ) {
                    if (!posterUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = ImageRequest.Builder(context)
                                .data(posterUrl)
                                .crossfade(true)
                                .build(),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Text(
                            text = (clip.author ?: clip.title.orEmpty()).take(1).uppercase(),
                            color = AuroraTheme.colors.accent,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }

                // Info Column
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    val durationSec = clip.durationSec?.roundToInt() ?: 0
                    val authorLabel = clip.author ?: stringResource(MR.strings.reels_unknown_author)
                    val durationLabel = stringResource(MR.strings.reels_duration_seconds, durationSec)
                    Text(
                        text = "@$authorLabel • $durationLabel",
                        color = AuroraTheme.colors.accent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = clip.title ?: stringResource(MR.strings.reels_untitled),
                        color = Color.White,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val views = clip.viewsCount?.let { formatCompactCount(it) }
                    if (views != null) {
                        Text(
                            text = "👁 ${stringResource(MR.strings.reels_views_count, views)}",
                            color = Color.White.copy(alpha = 0.5f),
                            fontSize = 10.5.sp,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FrostCard(
    title: String,
    content: @Composable () -> Unit,
) {
    val cardShape = RoundedCornerShape(14.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(Color.White.copy(alpha = 0.04f), cardShape)
            .border(1.dp, Color.White.copy(alpha = 0.08f), cardShape)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = title,
            color = Color.White.copy(alpha = 0.55f),
            fontSize = 10.5.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 0.5.sp,
        )
        content()
    }
}

@Composable
private fun FrostNavRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = AuroraTheme.colors.accent,
            modifier = Modifier.size(16.dp),
        )
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                color = Color.White,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = subtitle,
                color = Color.White.copy(alpha = 0.55f),
                fontSize = 11.sp,
            )
        }
        Text(
            text = "›",
            color = Color.White.copy(alpha = 0.6f),
            fontSize = 18.sp,
        )
    }
}

@Composable
private fun FrostSwitchRow(
    icon: ImageVector? = null,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onCheckedChange)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f, fill = false),
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = AuroraTheme.colors.accent,
                    modifier = Modifier.size(16.dp),
                )
            }
            Column {
                Text(
                    text = title,
                    color = Color.White,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = subtitle,
                    color = Color.White.copy(alpha = 0.55f),
                    fontSize = 11.sp,
                )
            }
        }
        // Custom Glass Toggle Pill
        Box(
            modifier = Modifier
                .size(width = 38.dp, height = 22.dp)
                .clip(CircleShape)
                .background(
                    if (checked) AuroraTheme.colors.accent else Color.White.copy(alpha = 0.15f),
                    CircleShape,
                )
                .padding(2.dp),
            contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart,
        ) {
            Box(
                modifier = Modifier
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(if (checked) Color.Black else Color.White, CircleShape),
            )
        }
    }
}
