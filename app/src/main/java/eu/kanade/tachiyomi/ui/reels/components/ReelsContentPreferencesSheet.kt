package eu.kanade.tachiyomi.ui.reels.components

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import eu.kanade.presentation.components.AuroraFrostCancel
import eu.kanade.presentation.components.AuroraFrostConfirm
import eu.kanade.presentation.components.AuroraFrostDialog
import eu.kanade.presentation.theme.AuroraTheme
import eu.kanade.tachiyomi.animesource.model.ContentPreferenceOption
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.LocalAppHaptics

/**
 * Content-preferences editor (contract v20, AnimeContentPreferencesSource): the account's
 * content-type toggles ("which content types appear in my feed"). The option list comes
 * from the service at runtime — nothing is hardcoded client-side.
 */
@Composable
fun ReelsContentPreferencesSheet(
    preferences: List<ContentPreferenceOption>?,
    isLoading: Boolean,
    error: String?,
    saveFailed: Boolean = false,
    onSave: (List<String>) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = AuroraTheme.colors
    val appHaptics = LocalAppHaptics.current
    var enabled by remember(preferences) {
        mutableStateOf(preferences?.filter { it.enabled }?.map { it.id }?.toSet() ?: emptySet())
    }
    val groupShape = RoundedCornerShape(16.dp)
    val groupContainerColor = when {
        colors.isEInk -> colors.surface
        colors.isDark -> colors.textPrimary.copy(alpha = 0.055f)
        else -> colors.textPrimary.copy(alpha = 0.045f)
    }

    AuroraFrostDialog(
        onDismiss = onDismiss,
        title = stringResource(MR.strings.reels_content_prefs),
        closeLabel = stringResource(MR.strings.action_close),
        innerScroll = false,
        contentSpacing = 12.dp,
        footer = {
            AuroraFrostCancel(
                label = stringResource(MR.strings.action_cancel),
                onClick = {
                    appHaptics.tap()
                    onDismiss()
                },
            )
            AuroraFrostConfirm(
                label = stringResource(MR.strings.action_save),
                enabled = !isLoading && !preferences.isNullOrEmpty(),
                onClick = {
                    appHaptics.tap()
                    onSave(enabled.toList())
                },
            )
        },
    ) {
        val errorText = error?.takeIf { it.isNotBlank() }
            ?: if (saveFailed) stringResource(MR.strings.reels_save_failed) else null
        if (errorText != null) {
            Text(
                text = errorText,
                color = colors.error,
                fontSize = 12.sp,
            )
        }

        when {
            isLoading -> Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (!colors.isEInk) {
                    CircularProgressIndicator(
                        color = colors.accent,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Text(
                    text = stringResource(MR.strings.loading),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                )
            }

            preferences.isNullOrEmpty() -> Text(
                text = stringResource(MR.strings.reels_content_prefs_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
                modifier = Modifier.padding(vertical = 12.dp),
            )

            else -> Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(groupShape)
                    .background(groupContainerColor, groupShape)
                    .then(
                        if (colors.isEInk) {
                            Modifier.border(1.dp, colors.divider, groupShape)
                        } else {
                            Modifier
                        },
                    ),
            ) {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    itemsIndexed(preferences, key = { _, option -> option.id }) { index, option ->
                        val isChecked = option.id in enabled
                        val toggle = {
                            appHaptics.tap()
                            enabled = if (isChecked) enabled - option.id else enabled + option.id
                        }
                        ContentPreferenceRow(
                            label = option.label,
                            checked = isChecked,
                            onToggle = toggle,
                        )
                        if (index < preferences.lastIndex) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp)
                                    .height(if (colors.isEInk) 1.dp else 0.5.dp)
                                    .background(
                                        colors.divider.copy(alpha = if (colors.isEInk) 1f else 0.35f),
                                    ),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ContentPreferenceRow(
    label: String,
    checked: Boolean,
    onToggle: () -> Unit,
) {
    val colors = AuroraTheme.colors
    val interactionSource = remember { MutableInteractionSource() }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = interactionSource,
                indication = if (colors.isEInk) null else LocalIndication.current,
                onClick = onToggle,
            )
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = colors.textPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp),
        )
        Switch(
            checked = checked,
            onCheckedChange = { onToggle() },
            colors = SwitchDefaults.colors(
                checkedThumbColor = if (colors.isEInk) colors.background else colors.textOnAccent,
                checkedTrackColor = if (colors.isEInk) colors.textPrimary else colors.accent,
                uncheckedThumbColor = colors.textSecondary,
                uncheckedTrackColor = if (colors.isEInk) colors.surface else colors.textPrimary.copy(alpha = 0.12f),
                uncheckedBorderColor = if (colors.isEInk) colors.divider else colors.divider.copy(alpha = 0.5f),
            ),
        )
    }
}
