package eu.kanade.tachiyomi.ui.reels.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.outlined.Collections
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.icerock.moko.resources.StringResource
import eu.kanade.presentation.components.auroraMenuRimLightBrush
import eu.kanade.presentation.theme.AuroraTheme
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource

/**
 * Full-screen Smart Recovery Card (Aurora Frost) for the reels feed and album surfaces.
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
    onSwitchSource: (() -> Unit)? = null,
    onOpenVault: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val colors = AuroraTheme.colors
    val isEInk = colors.isEInk
    val isAmoled = colors.isDark && colors.isAmoled
    val titleText = stringResource(MR.strings.reels_feed_load_failed)
    val shown = stringRes?.let { stringResource(it) }
        ?: message.ifBlank { titleText }
    val showSubtitle = shown != titleText

    val cardShape = RoundedCornerShape(26.dp)
    val cardBackground = when {
        isEInk -> colors.surface
        isAmoled -> colors.surface
        colors.isDark -> colors.cardBackground.compositeOver(colors.surface)
        else -> colors.surface.copy(alpha = 0.96f)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 380.dp)
                .clip(cardShape)
                .background(cardBackground, cardShape)
                .then(
                    when {
                        isEInk -> Modifier.border(1.5.dp, colors.textPrimary, cardShape)
                        isAmoled -> Modifier.border(1.dp, colors.textPrimary.copy(alpha = 0.12f), cardShape)
                        else -> Modifier.border(0.75.dp, auroraMenuRimLightBrush(colors), cardShape)
                    },
                ),
        ) {
            if (!isEInk) {
                // Crisp 0.5.dp top specular rim highlight
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .height(0.5.dp)
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    Color.Transparent,
                                    colors.glass.copy(
                                        alpha = when {
                                            isAmoled -> 0.24f
                                            colors.isDark -> 0.42f
                                            else -> 0.85f
                                        },
                                    ),
                                    Color.Transparent,
                                ),
                            ),
                        ),
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(
                            color = if (isEInk) colors.surface else colors.error.copy(alpha = 0.14f),
                            shape = CircleShape,
                        )
                        .then(
                            if (isEInk) {
                                Modifier.border(1.5.dp, colors.textPrimary, CircleShape)
                            } else {
                                Modifier
                            },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ErrorOutline,
                        contentDescription = null,
                        tint = if (isEInk) colors.textPrimary else colors.error,
                        modifier = Modifier.size(24.dp),
                    )
                }

                Spacer(Modifier.height(14.dp))

                Text(
                    text = titleText,
                    color = colors.textPrimary,
                    fontSize = 17.sp,
                    lineHeight = 22.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )

                if (showSubtitle) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = shown,
                        color = if (isEInk) colors.textPrimary else colors.textSecondary,
                        fontSize = 13.5.sp,
                        lineHeight = 19.sp,
                        textAlign = TextAlign.Center,
                        maxLines = 6,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Spacer(Modifier.height(20.dp))

                val retryInteraction = remember { MutableInteractionSource() }
                Button(
                    onClick = onRetry,
                    interactionSource = retryInteraction,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isEInk) colors.textPrimary else colors.accent,
                        contentColor = if (isEInk) colors.background else colors.textOnAccent,
                    ),
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .reelsTactileSpringPress(
                            interactionSource = retryInteraction,
                            isEInk = isEInk,
                        ),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(MR.strings.action_retry),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (primaryActionLabel != null && onPrimaryAction != null) {
                    Spacer(Modifier.height(10.dp))
                    val primaryInteraction = remember { MutableInteractionSource() }
                    OutlinedButton(
                        onClick = onPrimaryAction,
                        interactionSource = primaryInteraction,
                        shape = CircleShape,
                        border = BorderStroke(
                            width = if (isEInk) 1.5.dp else 1.dp,
                            color = if (isEInk) colors.textPrimary else colors.accent.copy(alpha = 0.72f),
                        ),
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .reelsTactileSpringPress(
                                interactionSource = primaryInteraction,
                                isEInk = isEInk,
                            ),
                    ) {
                        Text(
                            text = primaryActionLabel,
                            color = if (isEInk) colors.textPrimary else colors.accent,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                if (onSwitchSource != null || onOpenVault != null) {
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (onSwitchSource != null) {
                            RecoveryTonalButton(
                                label = stringResource(MR.strings.reels_switch_source),
                                icon = Icons.Filled.SwapHoriz,
                                onClick = onSwitchSource,
                                isEInk = isEInk,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (onOpenVault != null) {
                            RecoveryTonalButton(
                                label = stringResource(MR.strings.reels_deck_tab_vault),
                                icon = Icons.Outlined.Collections,
                                onClick = onOpenVault,
                                isEInk = isEInk,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RecoveryTonalButton(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    isEInk: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = AuroraTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val containerColor = if (isEInk) {
        colors.surface
    } else {
        colors.textPrimary.copy(alpha = 0.08f)
    }
    val borderStroke = if (isEInk) {
        BorderStroke(1.5.dp, colors.textPrimary)
    } else {
        BorderStroke(0.75.dp, colors.divider.copy(alpha = 0.55f))
    }

    OutlinedButton(
        onClick = onClick,
        interactionSource = interactionSource,
        shape = CircleShape,
        border = borderStroke,
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = containerColor,
            contentColor = colors.textPrimary,
        ),
        contentPadding = PaddingValues(horizontal = 12.dp),
        modifier = modifier
            .height(42.dp)
            .reelsTactileSpringPress(
                interactionSource = interactionSource,
                isEInk = isEInk,
            ),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
