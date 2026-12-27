package eu.kanade.tachiyomi.ui.reels.components

import android.text.format.Formatter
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
import androidx.compose.material.icons.outlined.HighQuality
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import eu.kanade.presentation.components.AuroraFrostCancel
import eu.kanade.presentation.components.AuroraFrostDialog
import eu.kanade.presentation.theme.AuroraTheme
import eu.kanade.tachiyomi.animesource.model.FeedVideoQualityVariant
import eu.kanade.tachiyomi.ui.reels.ReelsQualityCatalogStatus
import eu.kanade.tachiyomi.ui.reels.ReelsQualityFailure
import eu.kanade.tachiyomi.ui.reels.ReelsQualityItemState
import tachiyomi.domain.reels.anime.model.ReelsQualityPreference
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.LocalAppHaptics

enum class ReelsQualityDialogMode { VIDEO, GLOBAL }

/**
 * Approved UX A: one frost surface for both the current reel and the Telegram-wide default.
 * The dialog only renders available variants; it never invents a resolution or a codec.
 */
@Composable
fun ReelsVideoQualityDialog(
    mode: ReelsQualityDialogMode,
    itemState: ReelsQualityItemState?,
    global: ReelsQualityPreference,
    onSelect: (ReelsQualityPreference) -> Unit,
    onUseDefault: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = AuroraTheme.colors
    val title = when (mode) {
        ReelsQualityDialogMode.VIDEO -> stringResource(AYMR.strings.reels_quality_video)
        ReelsQualityDialogMode.GLOBAL -> stringResource(AYMR.strings.reels_quality_default)
    }
    AuroraFrostDialog(
        onDismiss = onDismiss,
        title = title,
        footer = {
            AuroraFrostCancel(
                label = stringResource(AYMR.strings.reels_quality_cancel),
                onClick = onDismiss,
            )
        },
    ) {
        if (mode == ReelsQualityDialogMode.GLOBAL) {
            Text(
                text = stringResource(AYMR.strings.reels_quality_global_description),
                color = colors.textSecondary,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                modifier = Modifier.padding(bottom = 10.dp),
            )
            QualitySurfaceGroup {
                GLOBAL_PREFERENCES.forEachIndexed { index, preference ->
                    if (index > 0) QualityHairlineDivider()
                    QualityRow(
                        label = globalLabel(preference),
                        badgeText = globalBadgeText(preference),
                        badgeIcon = if (preference is ReelsQualityPreference.Source) {
                            Icons.Outlined.HighQuality
                        } else {
                            null
                        },
                        selected = preference == global,
                        onClick = { onSelect(preference) },
                    )
                }
            }
            return@AuroraFrostDialog
        }

        when {
            itemState == null ||
                itemState.catalogStatus == ReelsQualityCatalogStatus.LOADING -> {
                QualitySurfaceGroup {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (colors.isEInk) {
                            Icon(
                                imageVector = Icons.Outlined.HighQuality,
                                contentDescription = null,
                                tint = colors.textPrimary,
                                modifier = Modifier.size(18.dp),
                            )
                        } else {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = colors.accent,
                            )
                        }
                        Text(
                            text = stringResource(AYMR.strings.reels_quality_loading),
                            color = colors.textSecondary,
                            fontSize = 13.sp,
                        )
                    }
                }
            }
            itemState.options.isEmpty() -> {
                QualitySurfaceGroup {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.HighQuality,
                            contentDescription = null,
                            tint = colors.textSecondary,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = stringResource(AYMR.strings.reels_quality_switch_failed),
                            color = colors.textSecondary,
                            fontSize = 13.sp,
                        )
                    }
                }
            }
            else -> {
                val actual = itemState.actual?.decision?.variant?.id
                val seen = mutableSetOf<String>()
                val rows = buildList {
                    itemState.options
                        .sortedWith(
                            compareBy<FeedVideoQualityVariant> { if (it.isSource) 1 else 0 }
                                .thenByDescending { it.shortEdge() ?: 0 },
                        )
                        .forEach { variant ->
                            val key = if (variant.isSource) "source" else "res:${variant.shortEdge()}"
                            if (!seen.add(key)) return@forEach
                            val preference = if (variant.isSource) {
                                ReelsQualityPreference.Source
                            } else {
                                variant.shortEdge()?.let { ReelsQualityPreference.Resolution(it) }
                                    ?: return@forEach
                            }
                            add(variant to preference)
                        }
                }

                if (rows.isNotEmpty()) {
                    QualitySurfaceGroup {
                        rows.forEachIndexed { index, (variant, preference) ->
                            if (index > 0) QualityHairlineDivider()
                            QualityRow(
                                label = variantLabel(variant),
                                subtitle = variantSubtitle(variant),
                                badgeText = if (variant.isSource) {
                                    null
                                } else if ((variant.shortEdge() ?: 0) >= 720) {
                                    "HD"
                                } else {
                                    "SD"
                                },
                                badgeIcon = if (variant.isSource) Icons.Outlined.HighQuality else null,
                                selected = variant.id == actual,
                                onClick = { onSelect(preference) },
                            )
                        }
                    }
                }

                if (itemState.usingGlobal.not()) {
                    Spacer(Modifier.height(10.dp))
                    QualitySurfaceGroup {
                        QualityRow(
                            label = stringResource(AYMR.strings.reels_quality_use_default),
                            badgeIcon = Icons.Outlined.Tune,
                            selected = false,
                            onClick = onUseDefault,
                        )
                    }
                }

                if (itemState.catalogStatus == ReelsQualityCatalogStatus.SOURCE_ONLY) {
                    Text(
                        text = stringResource(AYMR.strings.reels_quality_source_only),
                        color = colors.textSecondary,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(top = 10.dp, start = 4.dp),
                    )
                }
                failureText(itemState.failure)?.let { text ->
                    Text(
                        text = text,
                        color = colors.textSecondary,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(top = 8.dp, start = 4.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun QualitySurfaceGroup(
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
private fun QualityHairlineDivider() {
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
private fun QualityRow(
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

@Composable
private fun variantLabel(variant: FeedVideoQualityVariant): String {
    if (variant.isSource) {
        val shortEdge = variant.shortEdge()
        return if (shortEdge != null) {
            stringResource(AYMR.strings.reels_quality_source_resolution, "${shortEdge}p")
        } else {
            stringResource(AYMR.strings.reels_quality_missing_source)
        }
    }
    return "${variant.shortEdge() ?: "?"}p"
}

@Composable
private fun variantSubtitle(variant: FeedVideoQualityVariant): String? {
    val context = LocalContext.current
    val parts = buildList {
        val w = variant.width
        val h = variant.height
        if (w != null && h != null && w > 0 && h > 0) {
            add("$w×$h")
        }
        variant.codec?.trim()?.takeIf { it.isNotEmpty() }?.let { add(it.uppercase()) }
        variant.sizeBytes?.takeIf { it > 0L }?.let { add(Formatter.formatFileSize(context, it)) }
    }
    return parts.takeIf { it.isNotEmpty() }?.joinToString(" · ")
}

@Composable
private fun globalLabel(preference: ReelsQualityPreference): String = when (preference) {
    ReelsQualityPreference.Source -> stringResource(AYMR.strings.reels_quality_source)
    is ReelsQualityPreference.Resolution -> "${preference.shortEdge}p"
}

private fun globalBadgeText(preference: ReelsQualityPreference): String? = when (preference) {
    ReelsQualityPreference.Source -> null
    is ReelsQualityPreference.Resolution -> if (preference.shortEdge >= 720) "HD" else "SD"
}

@Composable
private fun failureText(failure: ReelsQualityFailure?): String? = when (failure) {
    is ReelsQualityFailure.Retry,
    ReelsQualityFailure.NeedsAuth,
    ReelsQualityFailure.ContextChanged,
    -> stringResource(AYMR.strings.reels_quality_switch_failed)
    ReelsQualityFailure.Unavailable -> stringResource(AYMR.strings.reels_quality_unavailable)
    ReelsQualityFailure.Unsupported -> null
    null -> null
}

private fun FeedVideoQualityVariant.shortEdge(): Int? {
    val width = width ?: return null
    val height = height ?: return null
    if (width <= 0 || height <= 0) return null
    return minOf(width, height)
}

private val GLOBAL_PREFERENCES = listOf(
    ReelsQualityPreference.Resolution(1080),
    ReelsQualityPreference.Resolution(720),
    ReelsQualityPreference.Resolution(480),
    ReelsQualityPreference.Source,
)
