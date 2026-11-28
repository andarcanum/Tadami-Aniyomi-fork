package eu.kanade.tachiyomi.ui.reels.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.icerock.moko.resources.StringResource
import eu.kanade.presentation.theme.AuroraTheme
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource

/**
 * Full-screen error state for the reels feed (dark immersive surface) with a retry action.
 * [stringRes] is a static, localizable failure reason; [message] carries raw transport text
 * (blank values fall back to a generic localized message).
 */
@Composable
fun ReelsErrorState(
    message: String,
    stringRes: StringResource? = null,
    onRetry: () -> Unit,
    primaryActionLabel: String? = null,
    onPrimaryAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val shown = stringRes?.let { stringResource(it) }
        ?: message.ifBlank { stringResource(MR.strings.reels_feed_load_failed) }
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = Icons.Outlined.ErrorOutline,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.8f),
            modifier = Modifier.size(48.dp),
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = shown,
            color = Color.White.copy(alpha = 0.85f),
            fontSize = 14.sp,
            textAlign = TextAlign.Center,
            maxLines = 6,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(16.dp))
        if (primaryActionLabel != null && onPrimaryAction != null) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedButton(
                    onClick = onPrimaryAction,
                    border = BorderStroke(1.dp, AuroraTheme.colors.accent),
                ) {
                    Text(
                        text = primaryActionLabel,
                        color = AuroraTheme.colors.accent,
                    )
                }
                TextButton(onClick = onRetry) {
                    Text(
                        text = stringResource(MR.strings.action_retry),
                        color = Color.White.copy(alpha = 0.85f),
                    )
                }
            }
        } else {
            TextButton(onClick = onRetry) {
                Text(
                    text = stringResource(MR.strings.action_retry),
                    color = AuroraTheme.colors.accent,
                )
            }
        }
    }
}
