package eu.kanade.presentation.browse.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import eu.kanade.presentation.components.AuroraFrostCancel
import eu.kanade.presentation.components.AuroraFrostConfirm
import eu.kanade.presentation.components.AuroraFrostDialog
import eu.kanade.presentation.theme.AuroraTheme
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.LocalAppHaptics

@Immutable
data class SourceOptionAction(
    val label: String,
    val icon: ImageVector,
    val onClick: () -> Unit,
    val destructive: Boolean = false,
)

@Composable
fun SourceOptionsAuroraDialog(
    title: String,
    actions: List<SourceOptionAction>,
    onDismiss: () -> Unit,
) {
    val colors = AuroraTheme.colors
    val appHaptics = LocalAppHaptics.current
    val itemShape = RoundedCornerShape(14.dp)

    AuroraFrostDialog(
        onDismiss = onDismiss,
        title = title,
        contentSpacing = 8.dp,
    ) {
        actions.forEach { action ->
            val bgColor = when {
                colors.isEInk -> colors.surface
                action.destructive -> colors.error.copy(alpha = if (colors.isDark) 0.12f else 0.08f)
                else -> colors.glass
            }
            val borderColor = when {
                colors.isEInk -> colors.textPrimary.copy(alpha = 0.35f)
                action.destructive -> colors.error.copy(alpha = if (colors.isDark) 0.28f else 0.22f)
                else -> colors.divider
            }
            val iconTint = if (action.destructive) colors.error else colors.accent
            val textColor = if (action.destructive) colors.error else colors.textPrimary

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(itemShape)
                    .background(bgColor, itemShape)
                    .border(1.dp, borderColor, itemShape)
                    .clickable {
                        appHaptics.tap()
                        action.onClick()
                    }
                    .padding(horizontal = 14.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(
                    imageVector = action.icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = action.label,
                    color = textColor,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        }
    }
}

@Composable
fun SourceUninstallConfirmDialog(
    extensionName: String,
    sourceCount: Int,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = AuroraTheme.colors
    AuroraFrostDialog(
        onDismiss = onDismiss,
        title = stringResource(MR.strings.ext_uninstall),
        footer = {
            AuroraFrostCancel(
                label = stringResource(MR.strings.action_cancel),
                onClick = onDismiss,
            )
            AuroraFrostConfirm(
                label = stringResource(MR.strings.ext_uninstall),
                onClick = onConfirm,
            )
        },
    ) {
        Text(
            text = stringResource(MR.strings.ext_uninstall_confirm, extensionName),
            color = colors.textSecondary,
        )
        if (sourceCount > 1) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = stringResource(MR.strings.ext_uninstall_multi_source_warning, sourceCount),
                color = colors.error,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}
