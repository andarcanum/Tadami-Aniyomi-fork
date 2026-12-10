package eu.kanade.tachiyomi.ui.reels.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.theme.AuroraTheme
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource

/** Minimum Material / WCAG touch target size for landscape controls. */
internal const val REELS_LANDSCAPE_TOUCH_TARGET_DP = 48f

/**
 * YouTube/Netflix-style center transport cluster (`-10s` / `Play|Pause` / `+10s`) for
 * landscape Reels playback.
 */
@Composable
fun ReelsLandscapeCenterTransport(
    isPlaying: Boolean,
    onSeekBack: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekForward: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val auroraColors = AuroraTheme.colors
    val contentTint = if (auroraColors.isEInk) MaterialTheme.colorScheme.onSurface else Color.White

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(28.dp),
    ) {
        CenterSeekButton(
            icon = Icons.Filled.Replay10,
            contentDescription = stringResource(MR.strings.reels_a11y_seek_back),
            tint = contentTint,
            onClick = onSeekBack,
        )

        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(
                    if (auroraColors.isEInk) {
                        auroraColors.cardBackground
                    } else {
                        Color.Black.copy(alpha = 0.56f)
                    },
                    CircleShape,
                )
                .border(
                    1.dp,
                    if (auroraColors.isEInk) {
                        contentTint.copy(alpha = 0.35f)
                    } else {
                        Color.White.copy(alpha = 0.24f)
                    },
                    CircleShape,
                )
                .clickable(role = Role.Button, onClick = onTogglePlayPause),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (!isPlaying) Icons.Filled.PlayArrow else Icons.Filled.Pause,
                contentDescription = stringResource(
                    if (!isPlaying) MR.strings.action_play else MR.strings.action_pause,
                ),
                tint = contentTint,
                modifier = Modifier.size(34.dp),
            )
        }

        CenterSeekButton(
            icon = Icons.Filled.Forward10,
            contentDescription = stringResource(MR.strings.reels_a11y_seek_forward),
            tint = contentTint,
            onClick = onSeekForward,
        )
    }
}

@Composable
private fun CenterSeekButton(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    onClick: () -> Unit,
) {
    val auroraColors = AuroraTheme.colors
    Box(
        modifier = Modifier
            .size(REELS_LANDSCAPE_TOUCH_TARGET_DP.dp)
            .clip(CircleShape)
            .background(
                if (auroraColors.isEInk) {
                    auroraColors.cardBackground
                } else {
                    Color.Black.copy(alpha = 0.44f)
                },
                CircleShape,
            )
            .border(
                1.dp,
                if (auroraColors.isEInk) {
                    tint.copy(alpha = 0.3f)
                } else {
                    Color.White.copy(alpha = 0.20f)
                },
                CircleShape,
            )
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(24.dp),
        )
    }
}
