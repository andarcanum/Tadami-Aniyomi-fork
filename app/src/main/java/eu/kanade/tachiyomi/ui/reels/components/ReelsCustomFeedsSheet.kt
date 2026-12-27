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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import eu.kanade.presentation.components.AuroraFrostCancel
import eu.kanade.presentation.components.AuroraFrostConfirm
import eu.kanade.presentation.components.AuroraFrostDialog
import eu.kanade.presentation.theme.AuroraTheme
import eu.kanade.tachiyomi.animesource.model.CustomFeedRef
import kotlinx.collections.immutable.ImmutableList
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.LocalAppHaptics

/**
 * Aurora Frost dialog listing the user's custom feeds (contract v19). Selecting a feed opens it,
 * while each row also exposes edit/delete actions; "New feed" opens the editor in create mode.
 */
@Composable
fun ReelsCustomFeedsSheet(
    feeds: ImmutableList<CustomFeedRef>,
    isLoading: Boolean,
    error: String?,
    onDismissRequest: () -> Unit,
    onSelectFeed: (CustomFeedRef) -> Unit,
    onNewFeed: () -> Unit,
    onEditFeed: (CustomFeedRef) -> Unit,
    onDeleteFeed: (CustomFeedRef) -> Unit,
    onRetry: () -> Unit = {},
) {
    val colors = AuroraTheme.colors
    val appHaptics = LocalAppHaptics.current
    val title = stringResource(MR.strings.reels_custom_feeds)
    val groupShape = RoundedCornerShape(16.dp)
    val groupContainerColor = when {
        colors.isEInk -> colors.surface
        colors.isDark -> colors.textPrimary.copy(alpha = 0.055f)
        else -> colors.textPrimary.copy(alpha = 0.045f)
    }

    AuroraFrostDialog(
        onDismiss = onDismissRequest,
        title = title,
        closeLabel = stringResource(MR.strings.action_close),
        innerScroll = false,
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
                if (feeds.isNotEmpty()) {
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
                            text = feeds.size.toString(),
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
                label = stringResource(MR.strings.action_close),
                onClick = {
                    appHaptics.tap()
                    onDismissRequest()
                },
            )
            AuroraFrostConfirm(
                label = stringResource(MR.strings.reels_custom_feed_new),
                onClick = {
                    appHaptics.tap()
                    onNewFeed()
                },
            )
        },
    ) {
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

            error != null -> {
                val retryInteraction = remember { MutableInteractionSource() }
                Row(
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
                        )
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = error,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.error,
                        modifier = Modifier.weight(1f),
                    )
                    // Audit H11: an error without a retry is a dead end inside the dialog.
                    val retryShape = RoundedCornerShape(10.dp)
                    Box(
                        modifier = Modifier
                            .reelsTactileSpringPress(retryInteraction, colors.isEInk)
                            .clip(retryShape)
                            .background(
                                color = if (colors.isEInk) colors.textPrimary else colors.accent.copy(alpha = 0.14f),
                                shape = retryShape,
                            )
                            .clickable(
                                interactionSource = retryInteraction,
                                indication = if (colors.isEInk) null else LocalIndication.current,
                                onClick = {
                                    appHaptics.tap()
                                    onRetry()
                                },
                            )
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(MR.strings.action_retry),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (colors.isEInk) colors.background else colors.accent,
                        )
                    }
                }
            }

            feeds.isEmpty() -> Text(
                text = stringResource(MR.strings.reels_custom_feeds_empty),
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
                    itemsIndexed(feeds, key = { _, feed -> feed.id }) { index, feed ->
                        CustomFeedTonalRow(
                            feed = feed,
                            onSelect = {
                                appHaptics.tap()
                                onSelectFeed(feed)
                                onDismissRequest()
                            },
                            onEdit = {
                                appHaptics.tap()
                                onEditFeed(feed)
                            },
                            onDelete = {
                                appHaptics.tap()
                                onDeleteFeed(feed)
                            },
                        )
                        if (index < feeds.lastIndex) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp)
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
private fun CustomFeedTonalRow(
    feed: CustomFeedRef,
    onSelect: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val colors = AuroraTheme.colors
    val rowInteraction = remember { MutableInteractionSource() }
    val editInteraction = remember { MutableInteractionSource() }
    val deleteInteraction = remember { MutableInteractionSource() }
    val badgeShape = RoundedCornerShape(11.dp)
    val actionShape = RoundedCornerShape(10.dp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .reelsTactileSpringPress(rowInteraction, colors.isEInk)
            .clickable(
                interactionSource = rowInteraction,
                indication = if (colors.isEInk) null else LocalIndication.current,
                onClick = onSelect,
            )
            .padding(start = 14.dp, top = 10.dp, bottom = 10.dp, end = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(badgeShape)
                .background(
                    color = if (colors.isEInk) colors.textPrimary else colors.accent.copy(alpha = 0.14f),
                    shape = badgeShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = feed.name.firstOrNull()?.uppercaseChar()?.toString() ?: "?",
                color = if (colors.isEInk) colors.background else colors.accent,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
            )
        }
        Text(
            text = feed.name,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.SemiBold,
            color = colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Box(
            modifier = Modifier
                .size(34.dp)
                .reelsTactileSpringPress(editInteraction, colors.isEInk)
                .clip(actionShape)
                .clickable(
                    interactionSource = editInteraction,
                    indication = if (colors.isEInk) null else LocalIndication.current,
                    onClick = onEdit,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Outlined.Edit,
                contentDescription = stringResource(MR.strings.reels_custom_feed_edit),
                tint = colors.textSecondary,
                modifier = Modifier.size(18.dp),
            )
        }
        Box(
            modifier = Modifier
                .size(34.dp)
                .reelsTactileSpringPress(deleteInteraction, colors.isEInk)
                .clip(actionShape)
                .clickable(
                    interactionSource = deleteInteraction,
                    indication = if (colors.isEInk) null else LocalIndication.current,
                    onClick = onDelete,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Outlined.DeleteOutline,
                contentDescription = stringResource(MR.strings.reels_custom_feed_delete),
                tint = colors.error,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}
