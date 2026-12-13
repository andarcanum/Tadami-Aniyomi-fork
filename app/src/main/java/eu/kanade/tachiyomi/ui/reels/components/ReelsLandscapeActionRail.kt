package eu.kanade.tachiyomi.ui.reels.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource

/** Minimum Material / WCAG touch target size for landscape controls. */
internal const val REELS_LANDSCAPE_TOUCH_TARGET_DP = 48f

/**
 * Spatial Obsidian center transport cluster (`-10s` / `Play|Pause` / `+10s`) for
 * landscape Reels playback, unified with Portrait TopBar and Aperture Deck tokens.
 */
@Composable
fun ReelsLandscapeCenterTransport(
    isPlaying: Boolean,
    onSeekBack: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekForward: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cinema = rememberReelsCinemaPalette()

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(28.dp),
    ) {
        ReelsSpatialIconButton(
            icon = Icons.Filled.Replay10,
            contentDescription = stringResource(MR.strings.reels_a11y_seek_back),
            onClick = onSeekBack,
            cinema = cinema,
            baseColorOverride = cinema.hudHeroBg,
            touchSize = REELS_LANDSCAPE_TOUCH_TARGET_DP.dp,
            visualSize = 46.dp,
            iconSize = 24.dp,
        )

        ReelsSpatialIconButton(
            icon = if (!isPlaying) Icons.Filled.PlayArrow else Icons.Filled.Pause,
            contentDescription = stringResource(
                if (!isPlaying) MR.strings.action_play else MR.strings.action_pause,
            ),
            onClick = onTogglePlayPause,
            cinema = cinema,
            baseColorOverride = cinema.hudHeroBg,
            touchSize = 64.dp,
            visualSize = 60.dp,
            iconSize = 32.dp,
        )

        ReelsSpatialIconButton(
            icon = Icons.Filled.Forward10,
            contentDescription = stringResource(MR.strings.reels_a11y_seek_forward),
            onClick = onSeekForward,
            cinema = cinema,
            baseColorOverride = cinema.hudHeroBg,
            touchSize = REELS_LANDSCAPE_TOUCH_TARGET_DP.dp,
            visualSize = 46.dp,
            iconSize = 24.dp,
        )
    }
}
