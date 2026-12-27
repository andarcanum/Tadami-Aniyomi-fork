package eu.kanade.tachiyomi.ui.reels.components

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Audiotrack
import androidx.compose.material.icons.outlined.ClosedCaption
import androidx.compose.material.icons.outlined.ClosedCaptionDisabled
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.presentation.components.AuroraCapsuleTabs
import eu.kanade.presentation.components.AuroraFrostCancel
import eu.kanade.presentation.components.AuroraFrostDialog
import eu.kanade.presentation.theme.AuroraTheme
import eu.kanade.tachiyomi.ui.reels.player.ReelsMediaTrackOption
import eu.kanade.tachiyomi.ui.reels.player.ReelsTracksSnapshot
import eu.kanade.tachiyomi.ui.reels.player.formatTrackLanguageName
import eu.kanade.tachiyomi.ui.reels.player.normalizeTrackLanguage
import eu.kanade.tachiyomi.ui.reels.player.trackLanguageMatches
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.LocalAppHaptics

enum class ReelsTracksDialogTab { AUDIO, SUBTITLES }

/**
 * Aurora Frost dialog for selecting live ExoPlayer audio and subtitle tracks (`:source-api` v33)
 * alongside per-source language/visibility defaults.
 */
@Composable
fun ReelsTrackSelectionDialog(
    initialTab: ReelsTracksDialogTab,
    tracks: ReelsTracksSnapshot,
    preferredAudioLanguage: String,
    preferredSubtitleMode: String,
    onSelectAudioAuto: () -> Unit,
    onSelectAudioTrack: (ReelsMediaTrackOption) -> Unit,
    onSelectSubtitleAuto: () -> Unit,
    onDisableSubtitles: () -> Unit,
    onSelectSubtitleTrack: (ReelsMediaTrackOption) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = AuroraTheme.colors
    var selectedTab by remember(initialTab) {
        mutableIntStateOf(if (initialTab == ReelsTracksDialogTab.AUDIO) 0 else 1)
    }
    val tabTitles = listOf(
        stringResource(MR.strings.reels_audio_track),
        stringResource(MR.strings.reels_subtitles),
    )

    AuroraFrostDialog(
        onDismiss = onDismiss,
        title = stringResource(MR.strings.reels_tracks_dialog_title),
        footer = {
            AuroraFrostCancel(
                label = stringResource(AYMR.strings.reels_quality_cancel),
                onClick = onDismiss,
            )
        },
    ) {
        AuroraCapsuleTabs(
            titles = tabTitles,
            selectedIndex = selectedTab,
            onSelect = { selectedTab = it },
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(12.dp))

        if (selectedTab == 0) {
            val isAuto = preferredAudioLanguage == SourcePreferences.REELS_TRACK_AUTO &&
                !tracks.hasManualAudioOverride
            TrackSurfaceGroup {
                TrackRow(
                    label = stringResource(MR.strings.reels_track_auto),
                    subtitle = tracks.selectedAudio?.let { trackLabel(it) }
                        ?.takeIf { isAuto }
                        ?: stringResource(MR.strings.reels_track_default_desc),
                    badgeIcon = Icons.Outlined.Tune,
                    selected = isAuto,
                    onClick = {
                        onSelectAudioAuto()
                        onDismiss()
                    },
                )
                tracks.audioTracks.forEach { track ->
                    TrackHairlineDivider()
                    val codeBadge = track.compactBadgeCode()
                    TrackRow(
                        label = trackLabel(track),
                        subtitle = trackSubtitleMeta(track),
                        badgeText = codeBadge,
                        badgeIcon = if (track.language == null &&
                            !track.isAudioDescription
                        ) {
                            Icons.Outlined.Audiotrack
                        } else {
                            null
                        },
                        selected = !isAuto && track.isSelected,
                        onClick = {
                            onSelectAudioTrack(track)
                            onDismiss()
                        },
                    )
                }
            }
            val normalizedPreferredAudio = normalizeTrackLanguage(preferredAudioLanguage)
            val missingAudioHint = if (
                !isAuto &&
                !tracks.hasManualAudioOverride &&
                normalizedPreferredAudio != null &&
                tracks.audioTracks.isNotEmpty() &&
                tracks.audioTracks.none { trackLanguageMatches(it.language, normalizedPreferredAudio) }
            ) {
                formatTrackLanguageName(preferredAudioLanguage)?.let { langName ->
                    stringResource(MR.strings.reels_track_lang_unavailable, langName)
                }
            } else {
                null
            }
            val audioFooter = missingAudioHint
                ?: stringResource(MR.strings.reels_audio_single_available).takeIf { tracks.audioTracks.size <= 1 }
            if (!audioFooter.isNullOrBlank()) {
                Text(
                    text = audioFooter,
                    color = colors.textSecondary,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(top = 10.dp, start = 4.dp),
                )
            }
        } else {
            val isSubOff = preferredSubtitleMode == SourcePreferences.REELS_TRACK_OFF || tracks.isTextDisabled
            val isSubAuto = !isSubOff &&
                preferredSubtitleMode == SourcePreferences.REELS_TRACK_AUTO &&
                !tracks.hasManualTextOverride
            TrackSurfaceGroup {
                TrackRow(
                    label = stringResource(MR.strings.reels_off_short),
                    badgeIcon = Icons.Outlined.ClosedCaptionDisabled,
                    selected = isSubOff,
                    onClick = {
                        onDisableSubtitles()
                        onDismiss()
                    },
                )
                TrackHairlineDivider()
                TrackRow(
                    label = stringResource(MR.strings.reels_track_auto),
                    subtitle = tracks.selectedText?.let { trackLabel(it) }
                        ?.takeIf { isSubAuto }
                        ?: stringResource(MR.strings.reels_track_default_desc),
                    badgeIcon = Icons.Outlined.Tune,
                    selected = isSubAuto,
                    onClick = {
                        onSelectSubtitleAuto()
                        onDismiss()
                    },
                )
                tracks.textTracks.forEach { track ->
                    TrackHairlineDivider()
                    val codeBadge = track.compactBadgeCode()
                    TrackRow(
                        label = trackLabel(track),
                        subtitle = trackSubtitleMeta(track),
                        badgeText = codeBadge,
                        badgeIcon = if (track.language == null && !track.isSdh) Icons.Outlined.ClosedCaption else null,
                        selected = !isSubOff && !isSubAuto && track.isSelected,
                        onClick = {
                            onSelectSubtitleTrack(track)
                            onDismiss()
                        },
                    )
                }
            }
            val normalizedPreferredSub = normalizeTrackLanguage(preferredSubtitleMode)
            val missingSubHint = if (
                !isSubOff &&
                !isSubAuto &&
                !tracks.hasManualTextOverride &&
                normalizedPreferredSub != null &&
                tracks.textTracks.isNotEmpty() &&
                tracks.textTracks.none { trackLanguageMatches(it.language, normalizedPreferredSub) }
            ) {
                formatTrackLanguageName(preferredSubtitleMode)?.let { langName ->
                    stringResource(MR.strings.reels_track_lang_unavailable, langName)
                }
            } else {
                null
            }
            val subFooter = when {
                tracks.textTracks.isEmpty() -> stringResource(MR.strings.reels_subtitles_none_available)
                else -> missingSubHint
            }
            if (!subFooter.isNullOrBlank()) {
                Text(
                    text = subFooter,
                    color = colors.textSecondary,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(top = 10.dp, start = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun trackLabel(track: ReelsMediaTrackOption): String = if (track.isFallbackLabel) {
    stringResource(MR.strings.reels_track_fallback, track.label.toIntOrNull() ?: track.fallbackIndex)
} else {
    track.label
}

@Composable
private fun trackSubtitleMeta(track: ReelsMediaTrackOption): String? {
    val parts = buildList {
        if (track.isDefault) add(stringResource(MR.strings.reels_track_default_desc))
        if (track.isAudioDescription) add(stringResource(MR.strings.reels_track_accessibility_desc))
        if (track.isSdh) add(stringResource(MR.strings.reels_track_sdh_desc))
    }
    return parts.takeIf { it.isNotEmpty() }?.joinToString(" · ")
}

@Composable
private fun TrackSurfaceGroup(
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = AuroraTheme.colors
    val shape = RoundedCornerShape(16.dp)
    val borderColor = if (colors.isEInk) {
        colors.textPrimary
    } else {
        colors.divider.copy(alpha = if (colors.isDark) 0.45f else 0.7f)
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (colors.isEInk) colors.surface else colors.cardBackground, shape)
            .border(
                width = if (colors.isEInk) 1.5.dp else 1.dp,
                color = borderColor,
                shape = shape,
            ),
        content = content,
    )
}

@Composable
private fun TrackHairlineDivider() {
    val colors = AuroraTheme.colors
    HorizontalDivider(
        thickness = 1.dp,
        color = if (colors.isEInk) {
            colors.textPrimary
        } else {
            colors.divider.copy(alpha = if (colors.isDark) 0.55f else 0.75f)
        },
    )
}

@Composable
private fun TrackRow(
    label: String,
    subtitle: String? = null,
    badgeText: String? = null,
    badgeIcon: ImageVector? = null,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = AuroraTheme.colors
    val isEInk = colors.isEInk
    val appHaptics = LocalAppHaptics.current
    val interactionSource = remember { MutableInteractionSource() }
    val badgeShape = RoundedCornerShape(10.dp)

    val rowBackground = when {
        isEInk -> Color.Transparent
        selected -> colors.accent.copy(alpha = if (colors.isDark) 0.12f else 0.09f)
        else -> Color.Transparent
    }
    val badgeBackground = when {
        isEInk && selected -> colors.accent
        isEInk -> colors.cardBackground
        selected -> colors.accent.copy(alpha = 0.22f)
        else -> colors.textSecondary.copy(alpha = 0.12f)
    }
    val badgeContentColor = when {
        isEInk && selected -> colors.textOnAccent
        isEInk -> colors.textPrimary
        selected -> colors.accent
        else -> colors.textPrimary
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .reelsTactileSpringPress(
                interactionSource = interactionSource,
                isEInk = isEInk,
            )
            .background(rowBackground)
            .clickable(
                interactionSource = interactionSource,
                indication = if (isEInk) null else LocalIndication.current,
            ) {
                appHaptics.tap()
                onClick()
            }
            .heightIn(min = 52.dp)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(badgeShape)
                .background(badgeBackground, badgeShape)
                .then(
                    if (isEInk) {
                        Modifier.border(1.dp, colors.textPrimary, badgeShape)
                    } else {
                        Modifier
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            when {
                badgeIcon != null -> {
                    Icon(
                        imageVector = badgeIcon,
                        contentDescription = null,
                        tint = badgeContentColor,
                        modifier = Modifier.size(18.dp),
                    )
                }
                badgeText != null -> {
                    Text(
                        text = badgeText,
                        color = badgeContentColor,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.3.sp,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                    )
                }
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = label,
                color = colors.textPrimary,
                fontSize = 14.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                style = TextStyle(fontFeatureSettings = "tnum"),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    color = colors.textSecondary,
                    fontSize = 12.sp,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        if (selected) {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(colors.accent, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    tint = colors.textOnAccent,
                    modifier = Modifier.size(14.dp),
                )
            }
        }
    }
}
