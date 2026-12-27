package eu.kanade.tachiyomi.ui.reels.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import eu.kanade.domain.ui.model.EInkProfile
import eu.kanade.presentation.theme.AuroraColors
import eu.kanade.presentation.theme.AuroraTheme

/**
 * Isolated Spatial Obsidian palette for Reels player overlays (Search Veil, Touch Lock,
 * expanded caption, Spatial Control Center, and action rail).
 *
 * Uses opaque high-contrast dark surfaces so tiles never turn into muddy grey over bright
 * video frames, even when the global app theme is Light. The accent is dynamically derived
 * from [AuroraColors.accent] with luminance lifted for crisp legibility on dark obsidian.
 *
 * Respects all three Tadami E-Ink profiles:
 * - [EInkProfile.MONOCHROME] light/dark -> high-contrast solid surfaces & borders
 * - [EInkProfile.COLOR] -> opaque tinted cinema surfaces with solid borders and zero blur
 */
@Immutable
data class ReelsCinemaPalette(
    val accent: Color,
    val accentSoft: Color,
    val accentBorder: Color,
    val onAccent: Color,
    val sheetBg: Color,
    val sheetBorder: Color,
    val tileBg: Color,
    val tileElevated: Color,
    val wellBg: Color,
    val capsuleBg: Color,
    val hudLensBg: Color,
    val hudHeroBg: Color,
    val rim: Color,
    val divider: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val danger: Color,
    val dangerSoft: Color,
    val heart: Color,
    val success: Color,
    val isEInk: Boolean,
    val isMonochromeEInk: Boolean,
    val isAmoled: Boolean,
)

@Composable
internal fun rememberReelsCinemaPalette(
    colors: AuroraColors = AuroraTheme.colors,
): ReelsCinemaPalette = remember(colors) {
    resolveReelsCinemaPalette(colors)
}

internal fun resolveReelsCinemaPalette(colors: AuroraColors): ReelsCinemaPalette {
    val liftedAccent = liftAccentForDarkCinema(colors.accent)
    val onLiftedAccent = if (liftedAccent.luminance() > 0.36f) Color(0xFF041220) else Color.White

    return when (colors.eInkProfile) {
        EInkProfile.MONOCHROME -> ReelsCinemaPalette(
            accent = colors.accent,
            accentSoft = colors.accent,
            accentBorder = colors.accent,
            onAccent = colors.textOnAccent,
            sheetBg = colors.background,
            sheetBorder = colors.textPrimary,
            tileBg = colors.surface,
            tileElevated = colors.surface,
            wellBg = colors.background,
            capsuleBg = colors.surface,
            hudLensBg = colors.surface,
            hudHeroBg = colors.surface,
            rim = colors.textPrimary,
            divider = colors.textPrimary.copy(alpha = 0.45f),
            textPrimary = colors.textPrimary,
            textSecondary = colors.textSecondary,
            danger = colors.textPrimary,
            dangerSoft = colors.surface,
            heart = colors.textPrimary,
            success = colors.textPrimary,
            isEInk = true,
            isMonochromeEInk = true,
            isAmoled = false,
        )
        EInkProfile.COLOR -> ReelsCinemaPalette(
            accent = liftedAccent,
            accentSoft = liftedAccent.copy(alpha = 0.24f),
            accentBorder = liftedAccent.copy(alpha = 0.68f),
            onAccent = onLiftedAccent,
            sheetBg = Color(0xFF131822),
            sheetBorder = Color(0xFF7084A3),
            tileBg = Color(0xFF1E2636),
            tileElevated = Color(0xFF273247),
            wellBg = Color(0xFF10151F),
            capsuleBg = Color(0xFF1E2636),
            hudLensBg = Color(0xFF1E2636),
            hudHeroBg = Color(0xFF1E2636),
            rim = Color(0xFF8FA3C0),
            divider = Color(0xFF4B5A73),
            textPrimary = Color(0xFFF6F8FC),
            textSecondary = Color(0xFFC3CFE2),
            danger = Color(0xFFFF6B72),
            dangerSoft = Color(0xFF331D22),
            heart = Color(0xFFFF4F73),
            success = Color(0xFF34D399),
            isEInk = true,
            isMonochromeEInk = false,
            isAmoled = false,
        )
        EInkProfile.OFF -> {
            val isAmoled = colors.isDark && colors.isAmoled
            ReelsCinemaPalette(
                accent = liftedAccent,
                accentSoft = liftedAccent.copy(alpha = 0.20f),
                accentBorder = liftedAccent.copy(alpha = 0.52f),
                onAccent = onLiftedAccent,
                sheetBg = if (isAmoled) Color(0xFA050609) else Color(0xF50D1017),
                sheetBorder = Color.White.copy(alpha = 0.14f),
                tileBg = if (isAmoled) Color(0xFF11141C) else Color(0xFF1C212E),
                tileElevated = if (isAmoled) Color(0xFF181D28) else Color(0xFF262D3E),
                wellBg = if (isAmoled) Color(0xFF07090D) else Color(0xFF0A0D13),
                capsuleBg = if (isAmoled) Color(0xFF11141C) else Color(0xFF1C212E),
                hudLensBg = if (isAmoled) Color(0xAD07090D) else Color(0x99121621),
                hudHeroBg = if (isAmoled) Color(0xC707090D) else Color(0xB8121621),
                rim = Color.White.copy(alpha = 0.14f),
                divider = Color.White.copy(alpha = 0.08f),
                textPrimary = Color(0xFFF6F8FC),
                textSecondary = Color(0xFF94A1B8),
                danger = Color(0xFFFF6B72),
                dangerSoft = Color(0x24FF6B72),
                heart = Color(0xFFFF4F73),
                success = Color(0xFF34D399),
                isEInk = false,
                isMonochromeEInk = false,
                isAmoled = isAmoled,
            )
        }
    }
}

/**
 * Ensures accents taken from Light AppThemes (e.g. Yotsuba #AE3200, Strawberry #A10833,
 * Aurora Light #0076CB) remain vividly legible on dark Spatial Obsidian surfaces.
 */
internal fun liftAccentForDarkCinema(accent: Color): Color {
    val lum = accent.luminance()
    return when {
        lum >= 0.32f -> accent
        lum >= 0.16f -> lerp(accent, Color.White, 0.34f)
        else -> lerp(accent, Color.White, 0.52f)
    }
}

internal fun shouldApplySpatialElevationShadow(baseColor: Color): Boolean =
    baseColor.alpha >= 0.92f

/**
 * Volumetric Spatial Glass / Obsidian surface matching the iOS 18 / visionOS prototype:
 * - Soft top-down depth gradient (lighter top shoulder -> darker lower body)
 * - Crisp top specular rim light (bright white top edge fading cleanly down the sides)
 * - Subtle elevation shadow or accent glow when [glowAccent] is true.
 * - Clean solid high-contrast 1.5dp border with zero shadow in E-Ink modes.
 */
internal fun Modifier.spatialOpticalSurface(
    cinema: ReelsCinemaPalette,
    shape: Shape,
    baseColor: Color = cinema.tileBg,
    topHighlightColor: Color = Color.White,
    topHighlightAlpha: Float = 0.16f,
    rimTopAlpha: Float = 0.22f,
    rimBottomAlpha: Float = 0.04f,
    elevation: Dp = 0.dp,
    glowAccent: Boolean = false,
): Modifier {
    if (cinema.isEInk) {
        return this
            .clip(shape)
            .background(baseColor, shape)
            .border(1.5.dp, cinema.sheetBorder, shape)
    }

    val isOpaqueSurface = shouldApplySpatialElevationShadow(baseColor)
    // Android HWUI / Skia RenderNode shadows draw a low-poly umbra mesh underneath the entire
    // shape interior (assuming an opaque caster). On translucent circles/pills this bleeds through
    // as a visible polygon/hexagon inside the button, so restrict hardware elevation shadows to
    // opaque surfaces and use an artifact-free radial bloom for translucent accent glow.
    val shadowMod = when {
        !isOpaqueSurface -> Modifier
        glowAccent -> Modifier.shadow(
            elevation = if (elevation > 0.dp) elevation else 12.dp,
            shape = shape,
            ambientColor = cinema.accent.copy(alpha = 0.55f),
            spotColor = cinema.accent.copy(alpha = 0.65f),
            clip = false,
        )
        elevation > 0.dp -> Modifier.shadow(
            elevation = elevation,
            shape = shape,
            ambientColor = Color.Black.copy(alpha = 0.45f),
            spotColor = Color.Black.copy(alpha = 0.65f),
            clip = false,
        )
        else -> Modifier
    }

    val topShade = lerp(baseColor, topHighlightColor, topHighlightAlpha)
    val bottomShade = lerp(baseColor, Color.Black, 0.14f)

    val translucentGlowMod = if (!isOpaqueSurface && glowAccent) {
        Modifier.background(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.0f to topHighlightColor.copy(alpha = 0.24f),
                    0.70f to topHighlightColor.copy(alpha = 0.08f),
                    1.0f to Color.Transparent,
                ),
            ),
            shape = shape,
        )
    } else {
        Modifier
    }

    val rimBrush = Brush.verticalGradient(
        colorStops = arrayOf(
            0.0f to topHighlightColor.copy(alpha = rimTopAlpha),
            0.35f to topHighlightColor.copy(alpha = rimTopAlpha * 0.32f),
            1.0f to topHighlightColor.copy(alpha = rimBottomAlpha),
        ),
    )

    return this
        .then(shadowMod)
        .clip(shape)
        .background(
            brush = Brush.verticalGradient(listOf(topShade, baseColor, bottomShade)),
            shape = shape,
        )
        .then(translucentGlowMod)
        .border(width = 1.dp, brush = rimBrush, shape = shape)
}
