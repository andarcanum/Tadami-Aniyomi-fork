package eu.kanade.tachiyomi.ui.reels.components

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Verified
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
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import eu.kanade.presentation.theme.AuroraTheme
import eu.kanade.tachiyomi.animesource.model.ShortVideoItem
import eu.kanade.tachiyomi.ui.reels.reelsCreatorLabel
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource
import java.util.Locale

private val MENTION_REGEX = Regex("""@([A-Za-z0-9_]{1,50})""")
private val META_TEXT_SHADOW = Shadow(color = Color.Black.copy(alpha = 0.75f), offset = Offset(0f, 1f), blurRadius = 4f)

@Composable
private fun ReelsAuthorAvatar(
    initial: String,
    size: Dp,
    fontSize: TextUnit,
    isEInk: Boolean,
) {
    val auroraColors = AuroraTheme.colors
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(
                color = if (isEInk) auroraColors.accent else Color.White.copy(alpha = 0.16f),
                shape = CircleShape,
            )
            .then(
                if (isEInk) {
                    Modifier
                } else {
                    Modifier.border(
                        width = 0.75.dp,
                        color = Color.White.copy(alpha = 0.18f),
                        shape = CircleShape,
                    )
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = initial,
            color = if (isEInk) auroraColors.textOnAccent else Color.White,
            fontSize = fontSize,
            fontWeight = if (isEInk) FontWeight.Bold else FontWeight.SemiBold,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReelsBottomMeta(
    item: ShortVideoItem,
    onTagClick: (String) -> Unit,
    // Non-null (capability- and author-gated by the caller) makes the author chip open the
    // creator's page (contract v18).
    onAuthorClick: (() -> Unit)? = null,
    authorDisplayLabel: String? = null,
    onCreatorClick: ((String) -> Unit)? = null,
    showFollowAction: Boolean = false,
    isFollowingCreator: Boolean = false,
    onToggleFollowCreator: () -> Unit = {},
    onMetaStatsClick: (() -> Unit)? = null,
    sourceBadgeName: String? = null,
    sourceBadgeIcon: ImageBitmap? = null,
    onSourceBadgeClick: (() -> Unit)? = null,
    isLandscapeCompact: Boolean = false,
    modifier: Modifier = Modifier,
) {
    var isCaptionExpanded by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }

    if (isLandscapeCompact) {
        ReelsLandscapeCompactMeta(
            item = item,
            isCaptionExpanded = isCaptionExpanded,
            onToggleCaptionExpanded = { isCaptionExpanded = !isCaptionExpanded },
            onTagClick = onTagClick,
            onAuthorClick = onAuthorClick,
            authorDisplayLabel = authorDisplayLabel,
            onCreatorClick = onCreatorClick,
            showFollowAction = showFollowAction,
            isFollowingCreator = isFollowingCreator,
            onToggleFollowCreator = onToggleFollowCreator,
            onMetaStatsClick = onMetaStatsClick,
            sourceBadgeName = sourceBadgeName,
            sourceBadgeIcon = sourceBadgeIcon,
            onSourceBadgeClick = onSourceBadgeClick,
            modifier = modifier,
        )
        return
    }

    val auroraColors = AuroraTheme.colors
    val isEInk = auroraColors.isEInk
    val metaTextShadow = if (isEInk) null else META_TEXT_SHADOW

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        // Author Row (Avatar + Handle + inline · Source + quiet Follow token)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val cleanAuthor = authorDisplayLabel ?: reelsCreatorLabel(null, item.author)
            val initialSource = cleanAuthor?.removePrefix("@") ?: item.title.orEmpty()
            val initial = initialSource.firstOrNull()?.uppercase() ?: "?"
            val authorShape = RoundedCornerShape(999.dp)
            Row(
                modifier = Modifier.weight(1f, fill = false),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .eInkSurfaceChip(
                            isEInk = isEInk,
                            surfaceColor = auroraColors.surface,
                            borderColor = auroraColors.textPrimary,
                            shape = authorShape,
                        )
                        .reelsTactilePress(
                            enabled = onAuthorClick != null,
                            isEInk = isEInk,
                            role = Role.Button,
                            onClick = onAuthorClick,
                        )
                        .then(
                            if (isEInk) {
                                Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            } else {
                                Modifier
                            },
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ReelsAuthorAvatar(
                        initial = initial,
                        size = 28.dp,
                        fontSize = 13.sp,
                        isEInk = isEInk,
                    )
                    Text(
                        text = cleanAuthor ?: (item.title ?: stringResource(MR.strings.reels_default_video_title)),
                        color = if (isEInk) auroraColors.textPrimary else Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = TextStyle(shadow = metaTextShadow),
                        // Weighted children measure last: a long name yields width to the badge
                        // instead of squeezing it into a one-letter-per-line vertical strip.
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (item.isAuthorVerified) {
                        Icon(
                            imageVector = Icons.Filled.Verified,
                            contentDescription = null,
                            tint = auroraColors.accent,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
                if (!sourceBadgeName.isNullOrBlank()) {
                    ReelsInlineSourceToken(
                        sourceBadgeName = sourceBadgeName,
                        sourceBadgeIcon = sourceBadgeIcon,
                        onSourceBadgeClick = onSourceBadgeClick,
                        isEInk = isEInk,
                        compact = false,
                        metaTextShadow = metaTextShadow,
                        modifier = Modifier.widthIn(max = 104.dp),
                    )
                }
            }
            if (showFollowAction) {
                ReelsFollowToken(
                    isFollowingCreator = isFollowingCreator,
                    isEInk = isEInk,
                    compact = false,
                    onToggleFollowCreator = onToggleFollowCreator,
                )
            }
            // "No sound" badge for silent clips
            if (!item.hasAudio) {
                val noSoundShape = RoundedCornerShape(6.dp)
                Row(
                    modifier = Modifier
                        .eInkSurfaceChip(
                            isEInk = isEInk,
                            surfaceColor = auroraColors.surface,
                            borderColor = auroraColors.textPrimary,
                            shape = noSoundShape,
                            nonEInkBackground = Color.White.copy(alpha = 0.12f),
                            nonEInkBorder = Color.White.copy(alpha = 0.15f),
                        )
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.VolumeOff,
                        contentDescription = null,
                        tint = if (isEInk) auroraColors.textPrimary else Color.White.copy(alpha = 0.8f),
                        modifier = Modifier.size(12.dp),
                    )
                    Text(
                        text = stringResource(MR.strings.reels_no_audio),
                        color = if (isEInk) auroraColors.textPrimary else Color.White.copy(alpha = 0.8f),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                    )
                }
            }
        }

        // Title / Description (with expand/collapse on tap — dark cinema glass, never white patch)
        if (!item.title.isNullOrBlank() && item.title != item.author) {
            val cinema = rememberReelsCinemaPalette(auroraColors)
            val titleText = item.title.orEmpty()
            val titleShape = RoundedCornerShape(10.dp)
            val titleModifier = Modifier
                .eInkSurfaceChip(
                    isEInk = isEInk,
                    surfaceColor = cinema.sheetBg,
                    borderColor = cinema.rim,
                    shape = titleShape,
                    nonEInkBackground = if (isCaptionExpanded) Color(0xD10C0F16) else Color.Transparent,
                    nonEInkBorder = if (isCaptionExpanded) cinema.sheetBorder else Color.Transparent,
                )
                .clickable { isCaptionExpanded = !isCaptionExpanded }
                .then(
                    if (isEInk || isCaptionExpanded) {
                        Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    } else {
                        Modifier
                    },
                )
            val titleStyle = if (isEInk) {
                MaterialTheme.typography.bodyMedium
            } else {
                MaterialTheme.typography.bodyMedium.copy(shadow = META_TEXT_SHADOW)
            }
            val titleColor = if (isEInk) auroraColors.textPrimary else Color.White.copy(alpha = 0.85f)
            if (onCreatorClick != null && MENTION_REGEX.containsMatchIn(titleText)) {
                val annotatedTitle = buildAnnotatedString {
                    var lastIndex = 0
                    MENTION_REGEX.findAll(titleText).forEach { match ->
                        if (match.range.first > lastIndex) {
                            append(titleText.substring(lastIndex, match.range.first))
                        }
                        val creator = match.groupValues[1]
                        withLink(
                            LinkAnnotation.Clickable(
                                tag = creator,
                                styles = TextLinkStyles(
                                    style = SpanStyle(
                                        color = auroraColors.accent,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                ),
                                linkInteractionListener = { onCreatorClick(creator) },
                            ),
                        ) {
                            append(match.value)
                        }
                        lastIndex = match.range.last + 1
                    }
                    if (lastIndex < titleText.length) {
                        append(titleText.substring(lastIndex))
                    }
                }
                Text(
                    text = annotatedTitle,
                    color = titleColor,
                    fontSize = 13.sp,
                    maxLines = if (isCaptionExpanded) 12 else 2,
                    overflow = TextOverflow.Ellipsis,
                    style = titleStyle,
                    modifier = titleModifier,
                )
            } else {
                Text(
                    text = titleText,
                    color = titleColor,
                    fontSize = 13.sp,
                    maxLines = if (isCaptionExpanded) 12 else 2,
                    overflow = TextOverflow.Ellipsis,
                    style = titleStyle,
                    modifier = titleModifier,
                )
            }
        }

        // Views count only. The quality/offline pills were dropped (device report): the HD
        // pill always claimed 1080p regardless of the real stream, and the offline state is
        // already reflected by the download action slot.
        item.viewsCount?.let { views ->
            Row(
                modifier = Modifier.reelsTactilePress(
                    enabled = onMetaStatsClick != null,
                    isEInk = isEInk,
                    role = Role.Button,
                    onClick = onMetaStatsClick,
                ),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MetricItem(
                    icon = Icons.Filled.PlayArrow,
                    value = stringResource(MR.strings.reels_views_count, formatCompactCount(views)),
                    isEInk = isEInk,
                )
            }
        }

        // Tag Chips
        if (item.tags.isNotEmpty()) {
            val tagShape = RoundedCornerShape(6.dp)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                item.tags.take(4).forEach { tag ->
                    Box(
                        modifier = Modifier
                            .reelsTactilePress(
                                enabled = true,
                                isEInk = isEInk,
                                role = Role.Button,
                                onClick = { onTagClick(tag) },
                            )
                            .eInkSurfaceChip(
                                isEInk = isEInk,
                                surfaceColor = auroraColors.surface,
                                borderColor = auroraColors.textPrimary,
                                shape = tagShape,
                                nonEInkBackground = Color.White.copy(alpha = 0.12f),
                                nonEInkBorder = Color.White.copy(alpha = 0.15f),
                            )
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = "#$tag",
                            color = if (isEInk) auroraColors.textPrimary else Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReelsLandscapeCompactMeta(
    item: ShortVideoItem,
    isCaptionExpanded: Boolean,
    onToggleCaptionExpanded: () -> Unit,
    onTagClick: (String) -> Unit,
    onAuthorClick: (() -> Unit)?,
    authorDisplayLabel: String?,
    onCreatorClick: ((String) -> Unit)?,
    showFollowAction: Boolean,
    isFollowingCreator: Boolean,
    onToggleFollowCreator: () -> Unit,
    onMetaStatsClick: (() -> Unit)?,
    sourceBadgeName: String?,
    sourceBadgeIcon: ImageBitmap?,
    onSourceBadgeClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val auroraColors = AuroraTheme.colors
    val isEInk = auroraColors.isEInk
    val cleanAuthor = authorDisplayLabel ?: reelsCreatorLabel(null, item.author)
    val initialSource = cleanAuthor?.removePrefix("@") ?: item.title.orEmpty()
    val initial = initialSource.firstOrNull()?.uppercase() ?: "?"
    val authorLabel = cleanAuthor
        ?: (item.title ?: stringResource(MR.strings.reels_default_video_title))

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        // Line 1: Mini avatar (20dp) + @Author · Source + quiet follow token + inline views
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.weight(1f, fill = false),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .eInkSurfaceChip(
                            isEInk = isEInk,
                            surfaceColor = auroraColors.surface,
                            borderColor = auroraColors.textPrimary,
                            shape = CircleShape,
                        )
                        .reelsTactilePress(
                            enabled = onAuthorClick != null,
                            isEInk = isEInk,
                            role = Role.Button,
                            onClick = onAuthorClick,
                        )
                        .then(
                            if (isEInk) {
                                Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            } else {
                                Modifier
                            },
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    ReelsAuthorAvatar(
                        initial = initial,
                        size = 20.dp,
                        fontSize = 10.5.sp,
                        isEInk = isEInk,
                    )
                    Text(
                        text = authorLabel,
                        color = if (isEInk) auroraColors.textPrimary else Color.White,
                        fontSize = 12.5.sp,
                        lineHeight = 15.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = 180.dp),
                    )
                    if (item.isAuthorVerified) {
                        Icon(
                            imageVector = Icons.Filled.Verified,
                            contentDescription = null,
                            tint = auroraColors.accent,
                            modifier = Modifier.size(13.dp),
                        )
                    }
                }
                if (!sourceBadgeName.isNullOrBlank()) {
                    ReelsInlineSourceToken(
                        sourceBadgeName = sourceBadgeName,
                        sourceBadgeIcon = sourceBadgeIcon,
                        onSourceBadgeClick = onSourceBadgeClick,
                        isEInk = isEInk,
                        compact = true,
                        metaTextShadow = null,
                        modifier = Modifier.widthIn(max = 116.dp),
                    )
                }
            }

            if (showFollowAction) {
                ReelsFollowToken(
                    isFollowingCreator = isFollowingCreator,
                    isEInk = isEInk,
                    compact = true,
                    onToggleFollowCreator = onToggleFollowCreator,
                )
            }

            item.viewsCount?.let { views ->
                Text(
                    text = "· ${formatCompactCount(views)}",
                    color = if (isEInk) auroraColors.textPrimary else Color.White.copy(alpha = 0.68f),
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    fontWeight = FontWeight.Medium,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                    maxLines = 1,
                    modifier = Modifier
                        .eInkSurfaceChip(
                            isEInk = isEInk,
                            surfaceColor = auroraColors.surface,
                            borderColor = auroraColors.textPrimary,
                            shape = CircleShape,
                        )
                        .reelsTactilePress(
                            enabled = onMetaStatsClick != null,
                            isEInk = isEInk,
                            role = Role.Button,
                            onClick = onMetaStatsClick,
                        )
                        .then(
                            if (isEInk) {
                                Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                            } else {
                                Modifier
                            },
                        ),
                )
            }

            if (!item.hasAudio) {
                if (isEInk) {
                    Box(
                        modifier = Modifier
                            .eInkSurfaceChip(
                                isEInk = true,
                                surfaceColor = auroraColors.surface,
                                borderColor = auroraColors.textPrimary,
                                shape = CircleShape,
                            )
                            .padding(horizontal = 5.dp, vertical = 2.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.VolumeOff,
                            contentDescription = stringResource(MR.strings.reels_no_audio),
                            tint = auroraColors.textPrimary,
                            modifier = Modifier.size(12.dp),
                        )
                    }
                } else {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.VolumeOff,
                        contentDescription = stringResource(MR.strings.reels_no_audio),
                        tint = Color.White.copy(alpha = 0.75f),
                        modifier = Modifier.size(13.dp),
                    )
                }
            }
        }

        // Line 2: Compact 1-line title/description (expands up to 3 lines on tap)
        if (!item.title.isNullOrBlank() && item.title != item.author) {
            val titleText = item.title.orEmpty()
            val captionShape = RoundedCornerShape(10.dp)
            val captionModifier = if (isEInk || isCaptionExpanded) {
                Modifier
                    .eInkSurfaceChip(
                        isEInk = isEInk,
                        surfaceColor = auroraColors.surface,
                        borderColor = auroraColors.textPrimary,
                        shape = captionShape,
                        nonEInkBackground = Color(0xD60C0F16),
                        nonEInkBorder = Color.White.copy(alpha = 0.13f),
                    )
                    .clickable(onClick = onToggleCaptionExpanded)
                    .padding(
                        horizontal = if (isCaptionExpanded) 10.dp else 8.dp,
                        vertical = if (isCaptionExpanded) 5.dp else 3.dp,
                    )
            } else {
                Modifier.clickable(onClick = onToggleCaptionExpanded)
            }
            val captionColor = if (isEInk) auroraColors.textPrimary else Color.White.copy(alpha = 0.80f)

            if (onCreatorClick != null && MENTION_REGEX.containsMatchIn(titleText)) {
                val annotatedTitle = buildAnnotatedString {
                    var lastIndex = 0
                    MENTION_REGEX.findAll(titleText).forEach { match ->
                        if (match.range.first > lastIndex) {
                            append(titleText.substring(lastIndex, match.range.first))
                        }
                        val creator = match.groupValues[1]
                        withLink(
                            LinkAnnotation.Clickable(
                                tag = creator,
                                styles = TextLinkStyles(
                                    style = SpanStyle(
                                        color = auroraColors.accent,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                ),
                                linkInteractionListener = { onCreatorClick(creator) },
                            ),
                        ) {
                            append(match.value)
                        }
                        lastIndex = match.range.last + 1
                    }
                    if (lastIndex < titleText.length) {
                        append(titleText.substring(lastIndex))
                    }
                }
                Text(
                    text = annotatedTitle,
                    color = captionColor,
                    fontSize = 12.sp,
                    lineHeight = 15.sp,
                    maxLines = if (isCaptionExpanded) 3 else 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = captionModifier,
                )
            } else {
                Text(
                    text = titleText,
                    color = captionColor,
                    fontSize = 12.sp,
                    lineHeight = 15.sp,
                    maxLines = if (isCaptionExpanded) 3 else 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = captionModifier,
                )
            }
        }

        if (isCaptionExpanded && item.tags.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                item.tags.take(4).forEach { tag ->
                    Box(
                        modifier = Modifier
                            .reelsTactilePress(
                                enabled = true,
                                isEInk = isEInk,
                                role = Role.Button,
                                onClick = { onTagClick(tag) },
                            )
                            .eInkSurfaceChip(
                                isEInk = isEInk,
                                surfaceColor = auroraColors.surface,
                                borderColor = auroraColors.textPrimary,
                                shape = CircleShape,
                                nonEInkBackground = Color.White.copy(alpha = 0.12f),
                                nonEInkBorder = Color.White.copy(alpha = 0.16f),
                            )
                            .padding(horizontal = 7.dp, vertical = 1.dp),
                    ) {
                        Text(
                            text = "#$tag",
                            color = if (isEInk) auroraColors.textPrimary else Color.White,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricItem(
    icon: ImageVector,
    value: String,
    isEInk: Boolean,
) {
    val auroraColors = AuroraTheme.colors
    val metricShape = RoundedCornerShape(6.dp)
    Row(
        modifier = Modifier
            .eInkSurfaceChip(
                isEInk = isEInk,
                surfaceColor = auroraColors.surface,
                borderColor = auroraColors.textPrimary,
                shape = metricShape,
            )
            .then(
                if (isEInk) {
                    Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                } else {
                    Modifier
                },
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (isEInk) auroraColors.textPrimary else Color.White.copy(alpha = 0.7f),
            modifier = Modifier.size(14.dp),
        )
        Text(
            text = value,
            color = if (isEInk) auroraColors.textPrimary else Color.White.copy(alpha = 0.85f),
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            style = TextStyle(
                fontFeatureSettings = "tnum",
                shadow = if (isEInk) null else META_TEXT_SHADOW,
            ),
        )
    }
}

@Composable
private fun ReelsInlineSourceToken(
    sourceBadgeName: String,
    sourceBadgeIcon: ImageBitmap?,
    onSourceBadgeClick: (() -> Unit)?,
    isEInk: Boolean,
    compact: Boolean,
    metaTextShadow: Shadow?,
    modifier: Modifier = Modifier,
) {
    val auroraColors = AuroraTheme.colors
    val fontSize = if (compact) 11.sp else 12.sp
    val iconSize = if (compact) 11.dp else 12.dp
    Row(
        modifier = modifier
            .eInkSurfaceChip(
                isEInk = isEInk,
                surfaceColor = auroraColors.surface,
                borderColor = auroraColors.textPrimary,
                shape = CircleShape,
            )
            .reelsTactilePress(
                enabled = onSourceBadgeClick != null,
                isEInk = isEInk,
                role = Role.Button,
                onClick = onSourceBadgeClick,
            )
            .then(
                if (isEInk) {
                    Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                } else {
                    Modifier
                },
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = "·",
            color = if (isEInk) auroraColors.textPrimary else Color.White.copy(alpha = 0.56f),
            fontSize = fontSize,
            lineHeight = if (compact) 14.sp else TextUnit.Unspecified,
            fontWeight = FontWeight.Medium,
            style = TextStyle(shadow = metaTextShadow),
            maxLines = 1,
        )
        if (sourceBadgeIcon != null) {
            Image(
                bitmap = sourceBadgeIcon,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(iconSize)
                    .clip(CircleShape),
            )
        }
        Text(
            text = sourceBadgeName,
            color = if (isEInk) auroraColors.textPrimary else Color.White.copy(alpha = 0.74f),
            fontSize = fontSize,
            lineHeight = if (compact) 14.sp else TextUnit.Unspecified,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = TextStyle(shadow = metaTextShadow),
        )
    }
}

@Composable
private fun ReelsFollowToken(
    isFollowingCreator: Boolean,
    isEInk: Boolean,
    compact: Boolean,
    onToggleFollowCreator: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val auroraColors = AuroraTheme.colors
    val followShape = CircleShape
    val followLabel = stringResource(MR.strings.reels_follow)
    val followingLabel = stringResource(MR.strings.reels_following)
    val a11yDescription = if (isFollowingCreator) followingLabel else followLabel
    val tokenText = when {
        isFollowingCreator -> "✓"
        compact -> "+"
        else -> "+ $followLabel"
    }
    val followBg = when {
        isEInk && isFollowingCreator -> auroraColors.accent
        isEInk -> auroraColors.surface
        isFollowingCreator -> Color.White.copy(alpha = 0.10f)
        else -> Color.White.copy(alpha = 0.14f)
    }
    val followBorderColor = when {
        isEInk -> auroraColors.textPrimary
        isFollowingCreator -> Color.White.copy(alpha = 0.22f)
        else -> Color.White.copy(alpha = 0.18f)
    }
    val followTextColor = when {
        isEInk && isFollowingCreator -> auroraColors.textOnAccent
        isEInk -> auroraColors.textPrimary
        isFollowingCreator -> Color.White.copy(alpha = 0.88f)
        else -> Color.White.copy(alpha = 0.94f)
    }
    val horizontalPadding = when {
        compact && isFollowingCreator -> 7.dp
        compact -> 8.dp
        isFollowingCreator -> 8.dp
        else -> 9.dp
    }
    Box(
        modifier = modifier
            .then(
                if (isEInk) {
                    Modifier
                } else {
                    Modifier.animateContentSize(
                        animationSpec = spring(
                            dampingRatio = 0.82f,
                            stiffness = Spring.StiffnessMediumLow,
                        ),
                    )
                },
            )
            .then(if (compact) Modifier.height(21.dp) else Modifier.height(25.dp))
            .semantics { contentDescription = a11yDescription }
            .reelsTactilePress(
                enabled = true,
                isEInk = isEInk,
                role = Role.Button,
                onClick = onToggleFollowCreator,
            )
            .clip(followShape)
            .background(followBg, followShape)
            .border(
                width = if (isEInk) 1.5.dp else 0.5.dp,
                color = followBorderColor,
                shape = followShape,
            )
            .padding(horizontal = horizontalPadding),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = tokenText,
            color = followTextColor,
            fontSize = if (compact) 11.sp else 11.5.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
        )
    }
}

private fun Modifier.reelsTactilePress(
    enabled: Boolean = true,
    isEInk: Boolean = false,
    role: Role? = null,
    onClick: (() -> Unit)?,
): Modifier {
    if (!enabled || onClick == null) return this
    return composed {
        val interactionSource = remember { MutableInteractionSource() }
        val isPressed by interactionSource.collectIsPressedAsState()
        val scale by animateFloatAsState(
            targetValue = if (isPressed && !isEInk) 0.968f else 1f,
            animationSpec = spring(
                dampingRatio = 0.75f,
                stiffness = Spring.StiffnessMediumLow,
            ),
            label = "reelsTactilePressScale",
        )
        this
            .graphicsLayer {
                if (!isEInk) {
                    scaleX = scale
                    scaleY = scale
                }
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = role,
                onClick = onClick,
            )
    }
}

private fun Modifier.eInkSurfaceChip(
    isEInk: Boolean,
    surfaceColor: Color,
    borderColor: Color,
    shape: Shape,
    nonEInkBackground: Color = Color.Transparent,
    nonEInkBorder: Color = Color.Transparent,
): Modifier = if (isEInk) {
    this
        .clip(shape)
        .background(surfaceColor)
        .border(1.dp, borderColor, shape)
} else if (nonEInkBackground != Color.Transparent || nonEInkBorder != Color.Transparent) {
    this
        .clip(shape)
        .then(if (nonEInkBackground != Color.Transparent) Modifier.background(nonEInkBackground) else Modifier)
        .then(if (nonEInkBorder != Color.Transparent) Modifier.border(1.dp, nonEInkBorder, shape) else Modifier)
} else {
    this
}

/** 1234 -> 1.2K, 1234567 -> 1.2M, etc. */
fun formatCompactCount(value: Long): String {
    // Explicit (default) locale: user-facing compact counts localize the decimal separator
    // intentionally instead of relying on the implicit default.
    val locale = Locale.getDefault()
    return when {
        value >= 1_000_000_000 -> "%.1fB".format(locale, value / 1_000_000_000.0)
        value >= 1_000_000 -> "%.1fM".format(locale, value / 1_000_000.0)
        value >= 1_000 -> "%.1fK".format(locale, value / 1_000.0)
        else -> value.toString()
    }
}
