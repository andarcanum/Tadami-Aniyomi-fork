package eu.kanade.tachiyomi.ui.reels.components

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import eu.kanade.presentation.components.AuroraFrostCancel
import eu.kanade.presentation.components.AuroraFrostConfirm
import eu.kanade.presentation.components.AuroraFrostDialog
import eu.kanade.presentation.theme.AuroraTheme
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.LocalAppHaptics

/**
 * Blocked-tags editor (contract v20, AnimeBlockedTagsSource): the account's never-show tag
 * list. Replace-semantics: the saved set is whatever remains when "Save" is pressed.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReelsBlockedTagsSheet(
    initialTags: List<String>,
    isLoading: Boolean,
    error: String?,
    saveFailed: Boolean = false,
    onSave: (List<String>) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = AuroraTheme.colors
    val appHaptics = LocalAppHaptics.current
    var tags by remember(initialTags) { mutableStateOf(initialTags) }
    var input by remember { mutableStateOf("") }
    val title = stringResource(MR.strings.reels_blocked_tags)

    val addCurrentTag = {
        val tag = input.trim().removePrefix("#").lowercase()
        if (tag.isNotBlank() && tag !in tags) {
            tags = tags + tag
            appHaptics.tap()
        }
        input = ""
    }

    AuroraFrostDialog(
        onDismiss = onDismiss,
        title = title,
        closeLabel = stringResource(MR.strings.action_close),
        contentSpacing = 12.dp,
        headerContent = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = title,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (tags.isNotEmpty()) {
                    val countShape = RoundedCornerShape(8.dp)
                    Box(
                        modifier = Modifier
                            .clip(countShape)
                            .background(
                                color = if (colors.isEInk) colors.textPrimary else colors.accent.copy(alpha = 0.14f),
                                shape = countShape,
                            )
                            .padding(horizontal = 7.dp, vertical = 2.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = tags.size.toString(),
                            style = TextStyle(
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum",
                                color = if (colors.isEInk) colors.background else colors.accent,
                            ),
                            maxLines = 1,
                        )
                    }
                }
            }
        },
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
                enabled = !isLoading,
                onClick = {
                    appHaptics.tap()
                    onSave(tags)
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

        // Quiet Aurora tonal input bar
        val inputShape = RoundedCornerShape(16.dp)
        val inputContainerColor = when {
            colors.isEInk -> colors.surface
            colors.isDark -> colors.textPrimary.copy(alpha = 0.06f)
            else -> colors.textPrimary.copy(alpha = 0.045f)
        }
        val normalizedCandidate = input.trim().removePrefix("#").lowercase()
        val canAdd = normalizedCandidate.isNotBlank() && normalizedCandidate !in tags
        val addInteraction = remember { MutableInteractionSource() }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(46.dp)
                .clip(inputShape)
                .background(inputContainerColor, inputShape)
                .then(
                    if (colors.isEInk) {
                        Modifier.border(1.dp, colors.divider, inputShape)
                    } else {
                        Modifier
                    },
                )
                .padding(start = 14.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "#",
                color = colors.textSecondary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
            )
            BasicTextField(
                value = input,
                onValueChange = { input = it },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.textPrimary),
                cursorBrush = SolidColor(if (colors.isEInk) colors.textPrimary else colors.accent),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { addCurrentTag() }),
                modifier = Modifier.weight(1f),
                decorationBox = { innerTextField ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (input.isEmpty()) {
                            Text(
                                text = stringResource(MR.strings.reels_blocked_tags_add),
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        innerTextField()
                    }
                },
            )
            val addShape = RoundedCornerShape(11.dp)
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .reelsTactileSpringPress(addInteraction, colors.isEInk || !canAdd)
                    .clip(addShape)
                    .background(
                        color = when {
                            !canAdd -> colors.textPrimary.copy(alpha = if (colors.isEInk) 0f else 0.04f)
                            colors.isEInk -> colors.textPrimary
                            else -> colors.accent
                        },
                        shape = addShape,
                    )
                    .clickable(
                        enabled = canAdd,
                        interactionSource = addInteraction,
                        indication = if (colors.isEInk) null else LocalIndication.current,
                        onClick = addCurrentTag,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = stringResource(MR.strings.reels_blocked_tags_add),
                    tint = when {
                        !canAdd -> colors.textSecondary.copy(alpha = 0.45f)
                        colors.isEInk -> colors.background
                        else -> colors.textOnAccent
                    },
                    modifier = Modifier.size(18.dp),
                )
            }
        }

        when {
            isLoading -> Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 14.dp),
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

            tags.isEmpty() -> Text(
                text = stringResource(MR.strings.reels_blocked_tags_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
                modifier = Modifier.padding(vertical = 10.dp),
            )

            else -> FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                tags.forEach { tag ->
                    BlockedTagTonalChip(
                        tag = tag,
                        onRemove = {
                            appHaptics.tap()
                            tags = tags - tag
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun BlockedTagTonalChip(
    tag: String,
    onRemove: () -> Unit,
) {
    val colors = AuroraTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val chipShape = CircleShape
    val chipColor = when {
        colors.isEInk -> colors.surface
        colors.isDark -> colors.textPrimary.copy(alpha = 0.08f)
        else -> colors.textPrimary.copy(alpha = 0.055f)
    }

    Row(
        modifier = Modifier
            .reelsTactileSpringPress(interactionSource, colors.isEInk)
            .clip(chipShape)
            .background(chipColor, chipShape)
            .then(
                if (colors.isEInk) {
                    Modifier.border(1.dp, colors.divider, chipShape)
                } else {
                    Modifier
                },
            )
            .clickable(
                interactionSource = interactionSource,
                indication = if (colors.isEInk) null else LocalIndication.current,
                onClick = onRemove,
            )
            .padding(start = 12.dp, end = 9.dp, top = 7.dp, bottom = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = "#$tag",
            color = colors.textPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Icon(
            imageVector = Icons.Rounded.Close,
            contentDescription = stringResource(MR.strings.action_remove),
            tint = colors.textSecondary,
            modifier = Modifier.size(15.dp),
        )
    }
}
