package eu.kanade.presentation.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState
import eu.kanade.domain.ui.model.EInkProfile

/**
 * Single source of truth for Aurora header / top bar icon button surfaces.
 *
 * "Lens" style: clean frosted glass fill with a top specular highlight rim,
 * so the button reads as a raised optical glass lens in both dark and light themes
 * with 100% artifact-free, uniform surface rendering.
 *
 * Used by Titles (library), Updates, Browse, Settings/More scaffolds,
 * History and Dictionary top bars, plus shared [AuroraAppBarActions].
 */
fun Modifier.auroraHeaderIconSurface(
    colors: AuroraColors,
    shape: Shape = CircleShape,
    @Suppress("UNUSED_PARAMETER") hazeState: HazeState? = null,
    scrollProgress: Float = 0f,
    isPosterMode: Boolean = false,
    isActive: Boolean = false,
): Modifier {
    if (isActive) {
        if (colors.eInkProfile != EInkProfile.OFF) {
            return this
                .clip(shape)
                .background(colors.textPrimary, shape)
                .border(width = 1.5.dp, color = colors.textPrimary, shape = shape)
        }

        if (colors.isDark) {
            val base = if (isPosterMode) {
                this.clip(shape).background(Color(0xFF161922).copy(alpha = 0.55f), shape)
            } else {
                this.clip(shape)
            }
            return base
                .background(
                    brush = Brush.linearGradient(
                        listOf(
                            colors.accent.copy(alpha = 0.34f),
                            lerp(colors.accent, Color.Black, 0.45f).copy(alpha = 0.44f),
                        ),
                    ),
                    shape = shape,
                )
                .border(
                    width = 1.dp,
                    color = colors.accent.copy(alpha = 0.60f),
                    shape = shape,
                )
        }

        return this
            .clip(shape)
            .background(
                brush = Brush.linearGradient(
                    listOf(
                        lerp(Color.White, colors.accent, 0.22f),
                        lerp(Color.White, colors.accent, 0.12f),
                    ),
                ),
                shape = shape,
            )
            .border(
                width = 1.dp,
                color = colors.accent.copy(alpha = 0.55f),
                shape = shape,
            )
    }

    if (colors.eInkProfile != EInkProfile.OFF) {
        return background(resolveAuroraIconSurfaceColor(colors), shape)
    }

    val density = scrollProgress.coerceIn(0f, 1f)
    val useDarkLens = colors.isDark

    // Glass fill color with scroll densification
    val glassColor = if (useDarkLens) {
        if (isPosterMode) {
            Color(0xFF161922).copy(alpha = 0.85f)
        } else {
            Color(0xFF161922).copy(alpha = 0.70f + 0.18f * density)
        }
    } else {
        if (isPosterMode) {
            Color.White.copy(alpha = 0.85f)
        } else {
            Color.White.copy(alpha = 0.68f + 0.17f * density)
        }
    }

    val bgModifier = this
        .clip(shape)
        .background(color = glassColor, shape = shape)

    return if (useDarkLens) {
        bgModifier.border(
            width = 1.dp,
            brush = Brush.verticalGradient(
                0f to Color.White.copy(alpha = if (isPosterMode) 0.35f else 0.28f),
                0.50f to Color.White.copy(alpha = 0.10f),
                1f to Color.White.copy(alpha = 0.04f),
            ),
            shape = shape,
        )
    } else {
        bgModifier.border(
            width = 1.dp,
            brush = Brush.verticalGradient(
                0f to Color.White.copy(alpha = 0.90f),
                0.50f to Color.White.copy(alpha = 0.40f),
                1f to Color.White.copy(alpha = 0.18f),
            ),
            shape = shape,
        )
    }
}

/**
 * Resolves the icon tint for an Aurora header button so active states remain
 * high-contrast across Dark, AMOLED, Light, and E-Ink themes.
 */
fun resolveAuroraHeaderIconTint(
    colors: AuroraColors,
    isActive: Boolean,
    inactiveTint: Color = colors.textPrimary,
): Color {
    if (!isActive) return inactiveTint
    return when {
        colors.eInkProfile != EInkProfile.OFF -> colors.background
        colors.isDark -> Color.White
        else -> colors.accent
    }
}
