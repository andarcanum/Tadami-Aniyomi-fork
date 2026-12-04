package eu.kanade.presentation.library.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.theme.AuroraTheme

@Immutable
internal data class AuroraLibrarySelectionVisualSpec(
    val showCheckmark: Boolean,
    val showCoverScrim: Boolean,
    val coverScrimAlpha: Float,
    val coverDarkenAlpha: Float,
    val useStrongBorder: Boolean,
    val borderWidthDp: Float,
    val suppressAuraStroke: Boolean,
    val cardScale: Float,
    val itemAlpha: Float,
)

internal fun resolveAuroraLibrarySelectionVisualSpec(
    isSelected: Boolean,
    isSelectionActive: Boolean,
    isEInk: Boolean,
    performanceMode: Boolean = false,
): AuroraLibrarySelectionVisualSpec {
    if (!isSelected) {
        return AuroraLibrarySelectionVisualSpec(
            showCheckmark = false,
            showCoverScrim = false,
            coverScrimAlpha = 0f,
            coverDarkenAlpha = 0f,
            useStrongBorder = false,
            borderWidthDp = 0f,
            suppressAuraStroke = false,
            cardScale = 1f,
            itemAlpha = if (isSelectionActive) {
                if (isEInk) 0.70f else 0.62f
            } else {
                1f
            },
        )
    }

    return AuroraLibrarySelectionVisualSpec(
        showCheckmark = true,
        showCoverScrim = true,
        coverScrimAlpha = if (isEInk) 0.20f else 0.24f,
        coverDarkenAlpha = if (isEInk) 0f else 0.14f,
        useStrongBorder = true,
        borderWidthDp = 3f,
        suppressAuraStroke = true,
        cardScale = if (isEInk || performanceMode) 1f else 0.955f,
        itemAlpha = 1f,
    )
}

@Composable
internal fun AuroraSelectionCheckBadge(
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
    iconSize: Dp = 14.dp,
) {
    val colors = AuroraTheme.colors
    if (colors.isEInk) {
        Box(
            modifier = modifier
                .size(size)
                .border(width = 1.5.dp, color = colors.accent, shape = CircleShape)
                .padding(1.5.dp)
                .background(color = colors.background, shape = CircleShape)
                .padding(1.5.dp)
                .background(color = colors.accent, shape = CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Filled.Check,
                contentDescription = null,
                tint = colors.textOnAccent,
                modifier = Modifier.size(iconSize),
            )
        }
    } else {
        Box(
            modifier = modifier
                .size(size)
                .shadow(elevation = 4.dp, shape = CircleShape)
                .clip(CircleShape)
                .background(colors.accent)
                .border(width = 2.dp, color = colors.background, shape = CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Filled.Check,
                contentDescription = null,
                tint = colors.textOnAccent,
                modifier = Modifier.size(iconSize),
            )
        }
    }
}

@Composable
internal fun AuroraSelectionCoverScrim(
    spec: AuroraLibrarySelectionVisualSpec,
    modifier: Modifier = Modifier,
) {
    if (!spec.showCoverScrim) return
    val colors = AuroraTheme.colors
    val accentColor = colors.accent
    Box(
        modifier = modifier.drawBehind {
            if (spec.coverDarkenAlpha > 0f) {
                drawRect(color = Color.Black.copy(alpha = spec.coverDarkenAlpha))
            }
            if (spec.coverScrimAlpha > 0f) {
                drawRect(color = accentColor.copy(alpha = spec.coverScrimAlpha))
            }
        },
    )
}

@Composable
internal fun Modifier.auroraSelectionTransform(
    spec: AuroraLibrarySelectionVisualSpec,
    isSelectionActive: Boolean,
    isSelected: Boolean,
    animate: Boolean,
): Modifier {
    if (!isSelectionActive && !isSelected) return this

    val scale: Float
    val alpha: Float
    if (animate) {
        val animatedScale by animateFloatAsState(
            targetValue = spec.cardScale,
            animationSpec = tween(durationMillis = 150),
            label = "aurora_selection_scale",
        )
        val animatedAlpha by animateFloatAsState(
            targetValue = spec.itemAlpha,
            animationSpec = tween(durationMillis = 150),
            label = "aurora_selection_alpha",
        )
        scale = animatedScale
        alpha = animatedAlpha
    } else {
        scale = spec.cardScale
        alpha = spec.itemAlpha
    }

    if (scale == 1f && alpha == 1f) return this
    return this.graphicsLayer {
        scaleX = scale
        scaleY = scale
        this.alpha = alpha
    }
}
