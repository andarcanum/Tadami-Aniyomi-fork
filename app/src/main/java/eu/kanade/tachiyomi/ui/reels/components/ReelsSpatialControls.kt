package eu.kanade.tachiyomi.ui.reels.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource

/**
 * Tactile spring press scale (`0.968f`) for primary Reels buttons, disabled in E-ink mode.
 */
@Composable
internal fun Modifier.reelsTactileSpringPress(
    interactionSource: MutableInteractionSource,
    isEInk: Boolean,
): Modifier {
    if (isEInk) return this
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.968f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "reels_tactile_spring_press",
    )
    return this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * Unified Spatial Obsidian circular icon lens shared by Portrait TopBar, Landscape TopBar,
 * Landscape ScrubberDock, and Landscape Center Transport.
 *
 * Uses [Modifier.spatialOpticalSurface] with translucent [ReelsCinemaPalette.hudLensBg]
 * (zero HWUI shadow polygon artifacts), inner press-tint clipped strictly to the lens disc,
 * and full Light / Dark / AMOLED / 3× E-Ink support.
 */
@Composable
internal fun ReelsSpatialIconButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    cinema: ReelsCinemaPalette = rememberReelsCinemaPalette(),
    active: Boolean = false,
    activeColor: Color = cinema.accent,
    tint: Color? = null,
    baseColorOverride: Color? = null,
    touchSize: Dp = 48.dp,
    visualSize: Dp = 36.dp,
    iconSize: Dp = 20.dp,
    showDot: Boolean = false,
    dotAlignment: Alignment = Alignment.TopEnd,
) {
    val isEInk = cinema.isEInk
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val resolvedBg = baseColorOverride ?: when {
        active && cinema.isMonochromeEInk -> cinema.accent
        active -> activeColor.copy(alpha = 0.28f)
        else -> cinema.hudLensBg
    }
    val resolvedTint = tint ?: when {
        active && cinema.isMonochromeEInk -> cinema.onAccent
        active -> activeColor
        else -> cinema.textPrimary
    }

    Box(
        modifier = modifier
            .size(touchSize)
            .then(
                if (contentDescription != null) {
                    Modifier.semantics {
                        role = Role.Button
                        this.contentDescription = contentDescription
                    }
                } else {
                    Modifier
                },
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(visualSize)
                .reelsTactileSpringPress(
                    interactionSource = interactionSource,
                    isEInk = isEInk,
                )
                .spatialOpticalSurface(
                    cinema = cinema,
                    shape = CircleShape,
                    baseColor = resolvedBg,
                    topHighlightColor = if (active) activeColor else Color.White,
                    topHighlightAlpha = if (active) 0.22f else 0.14f,
                    rimTopAlpha = if (active) 0.52f else 0.28f,
                    rimBottomAlpha = if (active) 0.16f else 0.05f,
                    elevation = 0.dp,
                    glowAccent = active,
                )
                .then(
                    if (!isEInk && isPressed) {
                        Modifier.background(Color.White.copy(alpha = 0.08f), CircleShape)
                    } else {
                        Modifier
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = resolvedTint,
                modifier = Modifier.size(iconSize),
            )
            if (showDot && !cinema.isMonochromeEInk) {
                Box(
                    modifier = Modifier
                        .align(dotAlignment)
                        .padding(
                            top = if (dotAlignment == Alignment.TopEnd) 6.dp else 0.dp,
                            end = if (dotAlignment == Alignment.TopEnd) 6.dp else 0.dp,
                            bottom = if (dotAlignment == Alignment.BottomCenter) 4.dp else 0.dp,
                        )
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(activeColor, CircleShape),
                )
            }
        }
    }
}

/**
 * Unified Spatial Obsidian pill button shared by Landscape TopBar and ScrubberDock.
 */
@Composable
internal fun ReelsSpatialPillButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    cinema: ReelsCinemaPalette = rememberReelsCinemaPalette(),
    active: Boolean = false,
    activeColor: Color = cinema.accent,
    visualHeight: Dp = 36.dp,
    horizontalPadding: Dp = 11.dp,
    contentDescription: String? = null,
    content: @Composable RowScope.() -> Unit,
) {
    val isEInk = cinema.isEInk
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val resolvedBg = when {
        active && cinema.isMonochromeEInk -> cinema.accent
        active -> activeColor.copy(alpha = 0.28f)
        else -> cinema.hudLensBg
    }

    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .then(
                if (contentDescription != null) {
                    Modifier.semantics {
                        this.contentDescription = contentDescription
                    }
                } else {
                    Modifier
                },
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier
                .height(visualHeight)
                .reelsTactileSpringPress(
                    interactionSource = interactionSource,
                    isEInk = isEInk,
                )
                .spatialOpticalSurface(
                    cinema = cinema,
                    shape = CircleShape,
                    baseColor = resolvedBg,
                    topHighlightColor = if (active) activeColor else Color.White,
                    topHighlightAlpha = if (active) 0.22f else 0.14f,
                    rimTopAlpha = if (active) 0.52f else 0.28f,
                    rimBottomAlpha = if (active) 0.16f else 0.05f,
                    elevation = 0.dp,
                    glowAccent = active,
                )
                .then(
                    if (!isEInk && isPressed) {
                        Modifier.background(Color.White.copy(alpha = 0.08f), CircleShape)
                    } else {
                        Modifier
                    },
                )
                .padding(horizontal = horizontalPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            content = content,
        )
    }
}

/**
 * Compact Spatial Obsidian micro-chip for unobtrusive unmute cues in Portrait (anchored to the
 * Sound rail item) and Landscape / hidden HUD (anchored to TopEnd).
 */
@Composable
internal fun ReelsSpatialUnmuteChip(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    cinema: ReelsCinemaPalette = rememberReelsCinemaPalette(),
    visualHeight: Dp = 32.dp,
) {
    val isEInk = cinema.isEInk
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val label = stringResource(MR.strings.reels_unmute_short)
    val fullA11y = stringResource(MR.strings.reels_unmute_hint)

    val bgColor = if (cinema.isMonochromeEInk) cinema.capsuleBg else cinema.hudLensBg
    val iconTint = if (cinema.isMonochromeEInk) cinema.textPrimary else cinema.accent
    val textColor = cinema.textPrimary

    Box(
        modifier = modifier
            .heightIn(min = 44.dp)
            .semantics {
                role = Role.Button
                contentDescription = fullA11y
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier
                .height(visualHeight)
                .reelsTactileSpringPress(
                    interactionSource = interactionSource,
                    isEInk = isEInk,
                )
                .spatialOpticalSurface(
                    cinema = cinema,
                    shape = CircleShape,
                    baseColor = bgColor,
                    topHighlightColor = cinema.accent,
                    topHighlightAlpha = 0.20f,
                    rimTopAlpha = 0.50f,
                    rimBottomAlpha = 0.14f,
                    elevation = 0.dp,
                    glowAccent = true,
                )
                .then(
                    if (!isEInk && isPressed) {
                        Modifier.background(Color.White.copy(alpha = 0.08f), CircleShape)
                    } else {
                        Modifier
                    },
                )
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.VolumeOff,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(15.dp),
            )
            Text(
                text = label,
                color = textColor,
                fontSize = 11.5.sp,
                lineHeight = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
