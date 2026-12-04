package eu.kanade.presentation.library.components

import android.util.LruCache
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.HourglassEmpty
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.PathParser
import coil3.compose.AsyncImage
import dev.icerock.moko.resources.StringResource
import eu.kanade.presentation.components.buildAuroraCoverImageRequest
import eu.kanade.presentation.components.rememberAuroraCoverPlaceholderPainter
import eu.kanade.presentation.components.rememberCoverReloadTick
import eu.kanade.presentation.components.resolveActiveAuraPalette
import eu.kanade.presentation.components.resolveAuroraCardOverlaySpec
import eu.kanade.presentation.entries.components.AuroraEntryDropdownMenu
import eu.kanade.presentation.entries.components.aurora.rememberAuroraPosterColorFilter
import eu.kanade.presentation.theme.AuroraTheme
import eu.kanade.presentation.theme.LocalCoverTitleFontFamily
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.LocalAppHaptics
import android.graphics.Matrix as AndroidMatrix

private const val GLOW_CONTOUR_SVG_WIDTH = 256f
private const val GLOW_CONTOUR_SVG_HEIGHT = 269f

private const val GLOW_CONTOUR_SHELL_PATH_DATA =
    "m210 3.43h-166.8c-23.41 0-41.57 20.48-41.57 43.58v176.2c0 23.63 18.43 42.17 42.65 42.17h63.45l0.68-0.12h101.8c23.68 0 43.99-20.54 43.99-42.26v-176.9c0-23.46-18.94-42.71-44.26-42.71z"

private const val GLOW_CONTOUR_ACCENT_PATH_DATA =
    "m254.2 105.9c-1.79 11.11-3.11 27.04-12.48 34.11-4.76 3.73-10.65 4.2-15.45 10.32-4.1 5.21-7.31 10.75-14.18 15.32-9.3 6.12-19.27 7.49-35.5 7.39-18.43-0.12-31.7 4.61-39.89 16.87-9 13.43-8.53 31.31-21.41 46.79-7.6 9.24-17.1 12.01-28.39 9.4-7.76-1.89-11.49-4.66-20.83-3.1-7.18 1.24-11.55 6.85-23.03 8.69-14.68 2.55-29.98-3.98-38.92-16.43-1.13-1.6-1.63-4.02-2.07-5.46 3.94 20.96 20.69 35.62 42.54 35.62h63.6l0.57-0.12h101.4c23.68 0 43.99-20.54 43.99-42.26v-117.1z"

private const val GLOW_CONTOUR_PROGRESS_PATH_DATA =
    "m254.2 105.9c-1.7 9.94-2.11 27.19-11.32 36.03-6.78 6.62-14.13 5.79-18.99 17.11-5.99 14.03-15.9 24-38.26 32.1-18.46 7.18-24.93 13.52-30.64 35.98-6.05 24.08-17.94 35.4-44.73 38.18h99.95c23.68 0 43.99-20.54 43.99-42.26v-117.1z"

internal enum class GlowContourZoneDerivation {
    SHELL_MINUS_ACCENT,
    ACCENT_MINUS_PROGRESS,
    PROGRESS,
}

internal data class GlowContourZoneLayerSpec(
    val svgWidth: Float,
    val svgHeight: Float,
    val shellPathData: String,
    val accentPathData: String,
    val progressPathData: String,
    val posterDerivation: GlowContourZoneDerivation,
    val accentDerivation: GlowContourZoneDerivation,
    val progressDerivation: GlowContourZoneDerivation,
)

internal fun resolveGlowContourZoneLayerSpec(): GlowContourZoneLayerSpec {
    return GlowContourZoneLayerSpec(
        svgWidth = GLOW_CONTOUR_SVG_WIDTH,
        svgHeight = GLOW_CONTOUR_SVG_HEIGHT,
        shellPathData = GLOW_CONTOUR_SHELL_PATH_DATA,
        accentPathData = GLOW_CONTOUR_ACCENT_PATH_DATA,
        progressPathData = GLOW_CONTOUR_PROGRESS_PATH_DATA,
        posterDerivation = GlowContourZoneDerivation.SHELL_MINUS_ACCENT,
        accentDerivation = GlowContourZoneDerivation.ACCENT_MINUS_PROGRESS,
        progressDerivation = GlowContourZoneDerivation.PROGRESS,
    )
}

private val DEFAULT_GLOW_CONTOUR_ZONE_LAYER_SPEC = resolveGlowContourZoneLayerSpec()

// H8: the no-arg constant factories below used to allocate a fresh spec object per card
// recomposition (and per draw-cache rebuild); same pattern as the zone-layer spec above.
private val DEFAULT_GLOW_CONTOUR_DIVIDER_RENDER_SPEC = resolveGlowContourDividerRenderSpec()
private val DEFAULT_GLOW_CONTOUR_TEXT_BLOCK_RENDER_SPEC = resolveGlowContourTextBlockRenderSpec()
private val DEFAULT_GLOW_CONTOUR_PROGRESS_LINE_RENDER_SPEC = resolveGlowContourProgressLineRenderSpec()
private val GLOW_CONTOUR_PROGRESS_PILL_SHAPE = RoundedCornerShape(percent = 50)

// H3: zone geometry depends only on the card size; the 4 drawWithCache blocks rebuilt all 5
// paths (12 SVG parses + 16 Skia boolean ops) on every cache invalidation, and two of them
// only need posterPath. All grid cards share one size, so a tiny LruCache collapses the work
// to a single build per distinct size. Paths are only ever read (drawPath/clipPath/getBounds),
// so sharing instances across blocks is safe. LruCache is internally synchronized.
private val glowContourZonedPathsCache = LruCache<Size, GlowContourZonedPaths>(4)

private fun cachedGlowContourZonedPaths(size: Size): GlowContourZonedPaths {
    return glowContourZonedPathsCache.get(size)
        ?: createGlowContourZonedPaths(size).also { glowContourZonedPathsCache.put(size, it) }
}

// H6: constant draw-phase brushes hoisted out of onDrawWithContent (per-frame allocation).
private val VOID_RED_CHROMATIC_RED_BRUSH = SolidColor(Color(0xFFFF003C))
private val VOID_RED_CHROMATIC_CRIMSON_BRUSH = SolidColor(Color(0xFF8B0000))

private object GlowContourCardShape : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        return Outline.Generic(cachedGlowContourZonedPaths(size).shellPath)
    }
}

private fun createScaledGlowContourPath(
    pathData: String,
    size: Size,
    svgWidth: Float,
    svgHeight: Float,
): Path {
    val androidPath = PathParser.createPathFromPathData(pathData)
    val matrix = AndroidMatrix().apply {
        setScale(size.width / svgWidth, size.height / svgHeight)
    }
    androidPath.transform(matrix)
    return androidPath.asComposePath()
}

private data class GlowContourZonedPaths(
    val shellPath: Path,
    val accentBasePath: Path,
    val posterPath: Path,
    val accentPath: Path,
    val progressPath: Path,
)

private fun deriveGlowContourZonePath(
    derivation: GlowContourZoneDerivation,
    shellPath: Path,
    accentBasePath: Path,
    progressPath: Path,
): Path {
    return when (derivation) {
        GlowContourZoneDerivation.SHELL_MINUS_ACCENT -> Path.combine(
            operation = PathOperation.Difference,
            path1 = shellPath,
            path2 = accentBasePath,
        )
        GlowContourZoneDerivation.ACCENT_MINUS_PROGRESS -> Path.combine(
            operation = PathOperation.Difference,
            path1 = accentBasePath,
            path2 = progressPath,
        )
        GlowContourZoneDerivation.PROGRESS -> progressPath
    }
}

internal sealed interface GlowContourFooterContent {
    data object ContinueAction : GlowContourFooterContent
    data object None : GlowContourFooterContent
}

internal sealed interface GlowContourCornerIndicatorState {
    data object ContinueAction : GlowContourCornerIndicatorState
    data object CompletedJewel : GlowContourCornerIndicatorState
    data object NewContentJewel : GlowContourCornerIndicatorState
    data object NeutralJewel : GlowContourCornerIndicatorState
}

internal fun resolveGlowContourCornerIndicatorState(
    hasContinueAction: Boolean,
    remainingCount: Long,
    isFinished: Boolean,
): GlowContourCornerIndicatorState {
    return when {
        hasContinueAction && remainingCount > 0L -> GlowContourCornerIndicatorState.ContinueAction
        remainingCount > 0L -> GlowContourCornerIndicatorState.NewContentJewel
        isFinished -> GlowContourCornerIndicatorState.CompletedJewel
        else -> GlowContourCornerIndicatorState.NeutralJewel
    }
}

internal fun resolveGlowContourCornerIndicatorContentDescriptionRes(
    state: GlowContourCornerIndicatorState,
): StringResource? {
    return when (state) {
        GlowContourCornerIndicatorState.ContinueAction -> MR.strings.action_resume
        GlowContourCornerIndicatorState.CompletedJewel -> MR.strings.completed
        GlowContourCornerIndicatorState.NewContentJewel -> AYMR.strings.aurora_new_badge
        GlowContourCornerIndicatorState.NeutralJewel -> MR.strings.status
    }
}

internal data class GlowContourUnifiedBlendSpec(
    val topCardBackgroundAlpha: Float,
    val topCarryGlowAlpha: Float,
    val textTopFadeSurfaceAlpha: Float,
    val textBaseSurfaceAlpha: Float,
    val textTopGlowAlpha: Float,
)

internal fun resolveGlowContourUnifiedBlendSpec(isDark: Boolean): GlowContourUnifiedBlendSpec {
    return if (isDark) {
        GlowContourUnifiedBlendSpec(
            topCardBackgroundAlpha = 0f,
            topCarryGlowAlpha = 0.18f,
            textTopFadeSurfaceAlpha = 0.06f,
            textBaseSurfaceAlpha = 0.18f,
            textTopGlowAlpha = 0.2f,
        )
    } else {
        GlowContourUnifiedBlendSpec(
            topCardBackgroundAlpha = 0f,
            topCarryGlowAlpha = 0.12f,
            textTopFadeSurfaceAlpha = 0.04f,
            textBaseSurfaceAlpha = 0.12f,
            textTopGlowAlpha = 0.12f,
        )
    }
}

internal data class GlowContourDividerRenderSpec(
    val glowStrokeWidths: List<androidx.compose.ui.unit.Dp>,
    val coreStrokeWidth: androidx.compose.ui.unit.Dp,
    val glowAlphaBase: Float,
    val coreAlpha: Float,
    val clipBottomToProgressTop: Boolean,
    val showBottomFrameGlow: Boolean,
)

internal fun resolveGlowContourDividerRenderSpec(): GlowContourDividerRenderSpec {
    return GlowContourDividerRenderSpec(
        glowStrokeWidths = listOf(3.dp),
        coreStrokeWidth = 1.25.dp,
        glowAlphaBase = 0.14f,
        coreAlpha = 0.78f,
        clipBottomToProgressTop = true,
        showBottomFrameGlow = false,
    )
}

internal fun resolveGlowContourFooterContent(
    progressPercent: Int?,
    onClickContinueViewing: (() -> Unit)?,
): GlowContourFooterContent {
    return when {
        onClickContinueViewing != null -> GlowContourFooterContent.ContinueAction
        else -> GlowContourFooterContent.None
    }
}

internal data class GlowContourTextBlockRenderSpec(
    val topSpacing: androidx.compose.ui.unit.Dp,
    val titleSubtitleSpacing: androidx.compose.ui.unit.Dp,
    val horizontalPadding: androidx.compose.ui.unit.Dp,
    val verticalPadding: androidx.compose.ui.unit.Dp,
    val useSurfaceBlend: Boolean,
    val titleMinLines: Int,
    val minTextBlockHeight: androidx.compose.ui.unit.Dp,
)

internal fun resolveGlowContourTextBlockRenderSpec(): GlowContourTextBlockRenderSpec {
    return GlowContourTextBlockRenderSpec(
        topSpacing = 8.dp,
        titleSubtitleSpacing = 2.dp,
        horizontalPadding = 6.dp,
        verticalPadding = 0.dp,
        useSurfaceBlend = false,
        titleMinLines = 1,
        minTextBlockHeight = 34.dp,
    )
}

internal data class GlowContourBottomMaskRenderSpec(
    val accentTopAlpha: Float,
    val accentMidAlpha: Float,
    val accentBottomAlpha: Float,
    val pocketTopAlpha: Float,
    val pocketMidAlpha: Float,
    val pocketBottomAlpha: Float,
    val pocketBloomAlpha: Float,
)

internal fun resolveGlowContourBottomMaskRenderSpec(
    isDark: Boolean,
    hasActionPocket: Boolean,
): GlowContourBottomMaskRenderSpec {
    return when {
        isDark && hasActionPocket -> GlowContourBottomMaskRenderSpec(
            accentTopAlpha = 0f,
            accentMidAlpha = 0.08f,
            accentBottomAlpha = 0.24f,
            pocketTopAlpha = 0.04f,
            pocketMidAlpha = 0.12f,
            pocketBottomAlpha = 0.26f,
            pocketBloomAlpha = 0.12f,
        )
        isDark -> GlowContourBottomMaskRenderSpec(
            accentTopAlpha = 0f,
            accentMidAlpha = 0.07f,
            accentBottomAlpha = 0.22f,
            pocketTopAlpha = 0.02f,
            pocketMidAlpha = 0.07f,
            pocketBottomAlpha = 0.16f,
            pocketBloomAlpha = 0.05f,
        )
        hasActionPocket -> GlowContourBottomMaskRenderSpec(
            accentTopAlpha = 0f,
            accentMidAlpha = 0.05f,
            accentBottomAlpha = 0.18f,
            pocketTopAlpha = 0.03f,
            pocketMidAlpha = 0.09f,
            pocketBottomAlpha = 0.2f,
            pocketBloomAlpha = 0.1f,
        )
        else -> GlowContourBottomMaskRenderSpec(
            accentTopAlpha = 0f,
            accentMidAlpha = 0.04f,
            accentBottomAlpha = 0.16f,
            pocketTopAlpha = 0.02f,
            pocketMidAlpha = 0.05f,
            pocketBottomAlpha = 0.12f,
            pocketBloomAlpha = 0.04f,
        )
    }
}

internal data class GlowContourPosterSurfaceSpec(
    val backgroundAlpha: Float,
    val clipBackgroundToShape: Boolean,
)

internal fun resolveGlowContourPosterSurfaceSpec(isDark: Boolean): GlowContourPosterSurfaceSpec {
    return GlowContourPosterSurfaceSpec(
        backgroundAlpha = if (isDark) 0.18f else 0.08f,
        clipBackgroundToShape = true,
    )
}

internal data class GlowContourActionButtonRenderSpec(
    val containerTopAlpha: Float,
    val containerBottomAlpha: Float,
    val borderTopAlpha: Float,
    val borderBottomAlpha: Float,
    val glowAlpha: Float,
    val glowElevation: androidx.compose.ui.unit.Dp,
)

internal fun resolveGlowContourActionButtonRenderSpec(isDark: Boolean): GlowContourActionButtonRenderSpec {
    return if (isDark) {
        GlowContourActionButtonRenderSpec(
            containerTopAlpha = 0.22f,
            containerBottomAlpha = 0.08f,
            borderTopAlpha = 0.42f,
            borderBottomAlpha = 0.14f,
            glowAlpha = 0.58f,
            glowElevation = 18.dp,
        )
    } else {
        GlowContourActionButtonRenderSpec(
            containerTopAlpha = 0.15f,
            containerBottomAlpha = 0.06f,
            borderTopAlpha = 0.35f,
            borderBottomAlpha = 0.12f,
            glowAlpha = 0.4f,
            glowElevation = 14.dp,
        )
    }
}

internal data class GlowContourProgressLineRenderSpec(
    val lineHeight: androidx.compose.ui.unit.Dp,
    val trackAlpha: Float,
    val glowAlpha: Float,
    val glowElevation: androidx.compose.ui.unit.Dp,
)

internal fun resolveGlowContourProgressLineRenderSpec(): GlowContourProgressLineRenderSpec {
    return GlowContourProgressLineRenderSpec(
        lineHeight = 2.5.dp,
        trackAlpha = 0.15f,
        glowAlpha = 0.56f,
        glowElevation = 14.dp,
    )
}

internal data class GlowContourProgressRenderState(
    val showTrack: Boolean,
    val fillFraction: Float?,
    val showGlow: Boolean,
)

internal fun resolveGlowContourProgressRenderState(progressPercent: Int?): GlowContourProgressRenderState {
    val normalized = progressPercent?.coerceIn(0, 100)
    val fillFraction = normalized
        ?.takeIf { it > 0 }
        ?.div(100f)
    return GlowContourProgressRenderState(
        showTrack = normalized != null,
        fillFraction = fillFraction,
        showGlow = fillFraction != null,
    )
}

private fun createGlowContourZonedPaths(
    size: Size,
    spec: GlowContourZoneLayerSpec = DEFAULT_GLOW_CONTOUR_ZONE_LAYER_SPEC,
): GlowContourZonedPaths {
    val shellPath = createScaledGlowContourPath(
        pathData = spec.shellPathData,
        size = size,
        svgWidth = spec.svgWidth,
        svgHeight = spec.svgHeight,
    )
    val accentBasePath = Path.combine(
        operation = PathOperation.Intersect,
        path1 = createScaledGlowContourPath(
            pathData = spec.accentPathData,
            size = size,
            svgWidth = spec.svgWidth,
            svgHeight = spec.svgHeight,
        ),
        path2 = shellPath,
    )
    val progressPath = Path.combine(
        operation = PathOperation.Intersect,
        path1 = createScaledGlowContourPath(
            pathData = spec.progressPathData,
            size = size,
            svgWidth = spec.svgWidth,
            svgHeight = spec.svgHeight,
        ),
        path2 = shellPath,
    )
    val accentPath = deriveGlowContourZonePath(
        derivation = spec.accentDerivation,
        shellPath = shellPath,
        accentBasePath = accentBasePath,
        progressPath = progressPath,
    )
    val posterPath = deriveGlowContourZonePath(
        derivation = spec.posterDerivation,
        shellPath = shellPath,
        accentBasePath = accentBasePath,
        progressPath = progressPath,
    )
    val resolvedProgressPath = deriveGlowContourZonePath(
        derivation = spec.progressDerivation,
        shellPath = shellPath,
        accentBasePath = accentBasePath,
        progressPath = progressPath,
    )

    return GlowContourZonedPaths(
        shellPath = shellPath,
        accentBasePath = accentBasePath,
        posterPath = posterPath,
        accentPath = accentPath,
        progressPath = resolvedProgressPath,
    )
}

@Composable
internal fun GlowContourLibraryGridItem(
    title: String,
    subtitle: String?,
    coverData: Any?,
    progressPercent: Int?,
    cardAspectRatio: Float,
    cornerIndicatorState: GlowContourCornerIndicatorState,
    modifier: Modifier = Modifier,
    textSpec: GlowContourLibraryTextSpec,
    seriesHeaderText: String? = null,
    badge: @Composable (() -> Unit)? = null,
    topEndBadge: @Composable (() -> Unit)? = null,
    menuContent: (@Composable ColumnScope.(closeMenu: () -> Unit) -> Unit)? = null,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    onClickContinueViewing: (() -> Unit)? = null,
    isSelected: Boolean = false,
    isSelectionActive: Boolean = false,
    gridColumns: Int? = null,
    customCover: @Composable (() -> Unit)? = null,
    enabledAuras: Set<String> = emptySet(),
    performanceMode: Boolean = false,
) {
    val colors = AuroraTheme.colors
    val selectionSpec = resolveAuroraLibrarySelectionVisualSpec(
        isSelected = isSelected,
        isSelectionActive = isSelectionActive,
        isEInk = colors.isEInk,
        performanceMode = performanceMode,
    )
    // H8: remember keyed on the theme - the spec was reallocated on every card recomposition.
    val blendSpec = remember(colors.isDark) { resolveGlowContourUnifiedBlendSpec(colors.isDark) }
    val itemModifier = modifier
        .auroraSelectionTransform(
            spec = selectionSpec,
            isSelectionActive = isSelectionActive,
            isSelected = isSelected,
            animate = !colors.isEInk && !performanceMode,
        )
        .combinedClickable(
            onClick = onClick,
            onLongClick = onLongClick,
        )

    Column(
        modifier = itemModifier,
        verticalArrangement = Arrangement.spacedBy(0.dp),
    ) {
        GlowContourLibraryCard(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(cardAspectRatio),
            coverData = coverData,
            title = title,
            textSpec = textSpec,
            progressPercent = progressPercent,
            badge = badge,
            topEndBadge = topEndBadge,
            menuContent = menuContent,
            isSelected = isSelected,
            isSelectionActive = isSelectionActive,
            isUnifiedContainerMode = false,
            blendSpec = blendSpec,
            cornerIndicatorState = cornerIndicatorState,
            onClickContinueViewing = onClickContinueViewing,
            gridColumns = gridColumns,
            customCover = customCover,
            enabledAuras = enabledAuras,
            performanceMode = performanceMode,
        )

        if (textSpec.showTextBlock) {
            GlowContourLibraryTextBlock(
                title = title,
                subtitle = subtitle,
                seriesHeaderText = seriesHeaderText,
                textSpec = if (seriesHeaderText.isNullOrBlank()) {
                    textSpec
                } else {
                    textSpec.copy(titleMaxLines = 1)
                },
                blendSpec = blendSpec,
                isUnifiedContainerMode = false,
            )
        }
    }
}

@Composable
private fun GlowContourLibraryTextBlock(
    title: String,
    subtitle: String?,
    seriesHeaderText: String?,
    textSpec: GlowContourLibraryTextSpec,
    blendSpec: GlowContourUnifiedBlendSpec,
    isUnifiedContainerMode: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = AuroraTheme.colors
    val coverTitleFontFamily = LocalCoverTitleFontFamily.current
    val renderSpec = DEFAULT_GLOW_CONTOUR_TEXT_BLOCK_RENDER_SPEC
    val drawTextSurfaceModifier = if (renderSpec.useSurfaceBlend && isUnifiedContainerMode) {
        Modifier.drawWithCache {
            val textSurfaceBrush = Brush.verticalGradient(
                colorStops = arrayOf(
                    0f to Color.Transparent,
                    0.34f to colors.surface.copy(alpha = blendSpec.textTopFadeSurfaceAlpha),
                    1f to colors.surface.copy(alpha = blendSpec.textBaseSurfaceAlpha),
                ),
                startY = 0f,
                endY = size.height,
            )
            val textCarryGlowBrush = Brush.verticalGradient(
                colors = listOf(
                    colors.gradientPurple.copy(alpha = blendSpec.textTopGlowAlpha),
                    colors.progressCyan.copy(alpha = blendSpec.textTopGlowAlpha * 0.78f),
                    Color.Transparent,
                ),
                startY = 0f,
                endY = size.height * 0.62f,
            )
            onDrawBehind {
                drawRect(brush = textSurfaceBrush)
                drawRect(brush = textCarryGlowBrush)
            }
        }
    } else {
        Modifier
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = renderSpec.topSpacing)
            .then(drawTextSurfaceModifier)
            .heightIn(min = renderSpec.minTextBlockHeight)
            .padding(
                horizontal = renderSpec.horizontalPadding,
                vertical = renderSpec.verticalPadding,
            ),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(renderSpec.titleSubtitleSpacing),
        ) {
            if (!seriesHeaderText.isNullOrBlank()) {
                Text(
                    text = seriesHeaderText,
                    color = colors.accent,
                    fontSize = 11.sp,
                    lineHeight = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = title,
                color = colors.textPrimary,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                fontWeight = FontWeight.Medium,
                minLines = renderSpec.titleMinLines,
                maxLines = textSpec.titleMaxLines,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(
                    fontFamily = coverTitleFontFamily,
                    lineBreak = LineBreak.Heading,
                    hyphens = Hyphens.None,
                ),
            )
            if (!subtitle.isNullOrBlank() && textSpec.subtitleMaxLines > 0) {
                Text(
                    text = subtitle,
                    color = colors.textSecondary.copy(alpha = 0.8f),
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    maxLines = textSpec.subtitleMaxLines,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(modifier = Modifier.weight(1f, fill = true))
    }
}

@Composable
private fun GlowContourLibraryCard(
    coverData: Any?,
    title: String?,
    textSpec: GlowContourLibraryTextSpec?,
    progressPercent: Int?,
    cornerIndicatorState: GlowContourCornerIndicatorState,
    badge: @Composable (() -> Unit)?,
    topEndBadge: @Composable (() -> Unit)? = null,
    menuContent: (@Composable ColumnScope.(closeMenu: () -> Unit) -> Unit)? = null,
    isSelected: Boolean,
    isSelectionActive: Boolean = false,
    isUnifiedContainerMode: Boolean,
    blendSpec: GlowContourUnifiedBlendSpec,
    onClickContinueViewing: (() -> Unit)?,
    gridColumns: Int?,
    modifier: Modifier = Modifier,
    customCover: @Composable (() -> Unit)? = null,
    enabledAuras: Set<String> = emptySet(),
    performanceMode: Boolean = false,
) {
    val colors = AuroraTheme.colors
    val selectionSpec = resolveAuroraLibrarySelectionVisualSpec(
        isSelected = isSelected,
        isSelectionActive = isSelectionActive,
        isEInk = colors.isEInk,
        performanceMode = performanceMode,
    )
    val context = LocalContext.current
    val appHaptics = LocalAppHaptics.current
    var showMenu by remember { mutableStateOf(false) }
    val placeholderPainter = rememberAuroraCoverPlaceholderPainter()
    // H8: remember keyed on the theme/params - these specs were reallocated on every card
    // recomposition (the no-arg constant factories are hoisted to top-level vals).
    val posterSurfaceSpec = remember(colors.isDark) { resolveGlowContourPosterSurfaceSpec(colors.isDark) }
    val footerContent = resolveGlowContourFooterContent(
        progressPercent = progressPercent,
        onClickContinueViewing = onClickContinueViewing,
    )
    val progressState = remember(progressPercent) { resolveGlowContourProgressRenderState(progressPercent) }
    val coverTitleFontFamily = LocalCoverTitleFontFamily.current

    // enabledAuras is hoisted to the Aurora content level (one collection per screen instead of per card)
    val auraColors = remember(enabledAuras) {
        resolveActiveAuraPalette(enabledAuras)?.gradientColors
    }
    val isVoidRedAura = remember(enabledAuras) { enabledAuras.contains("aura_void_broadcast_red") }
    // H4: the transition used to be created unconditionally per card even with the void-red
    // aura off - one wasted frame tick, one wasted card recomposition and ~6 allocations per
    // item bind. Conditional composable calls are legal; burstState re-keys on isVoidRedAura.
    val timeState: androidx.compose.runtime.State<Float> = if (isVoidRedAura) {
        rememberInfiniteTransition(label = "void_red_aura").animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(6000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "void_red_time",
        )
    } else {
        remember { mutableStateOf(0f) }
    }

    val burstState = remember(isVoidRedAura) {
        derivedStateOf {
            if (!isVoidRedAura) {
                Triple(false, 0f, 1f)
            } else {
                val time = timeState.value
                val (isBurst, intensity) = when {
                    time in 0.20f..0.23f -> {
                        val progress = (time - 0.20f) / 0.03f
                        true to (1f - kotlin.math.abs(progress - 0.5f) * 2f)
                    }
                    time in 0.65f..0.68f -> {
                        val progress = (time - 0.65f) / 0.03f
                        true to (1f - kotlin.math.abs(progress - 0.5f) * 2f)
                    }
                    time in 0.92f..0.97f -> {
                        val progress = (time - 0.92f) / 0.05f
                        true to (1f - kotlin.math.abs(progress - 0.5f) * 2f)
                    }
                    else -> false to 0f
                }
                val flicker = if (isBurst && (time * 100f).toInt() % 4 == 0) 0.15f else 1.0f
                Triple(isBurst, intensity, flicker)
            }
        }
    }

    // H7-full: the only reason this card needed BoxWithConstraints (a SubcomposeLayout pass per
    // card) was maxWidth for the overlay spec; in grid mode the resolver takes the tier from
    // gridColumns and never consults cardWidthDp - so there we use a plain Box and skip the
    // subcomposition entirely.
    val surfaceModifier = modifier
        .fillMaxWidth()
        .padding(4.dp)
        .drawWithCache {
            val zones = cachedGlowContourZonedPaths(size)
            val auraGlowAlpha = if (performanceMode) 0.14f else 0.28f
            val auraGlowStrokeWidth = if (performanceMode) 2.5.dp.toPx() else 4.dp.toPx()
            // H6: strokes are cache-stable - constructing them inside onDrawWithContent
            // allocated per frame (the void-red aura invalidates the draw every frame).
            val auraGlowStroke = Stroke(width = auraGlowStrokeWidth)
            val coreStroke = Stroke(width = 1.5.dp.toPx())
            val selectedStroke = Stroke(width = selectionSpec.borderWidthDp.dp.toPx())
            val shellBoundsLeft = zones.shellPath.getBounds().left
            // H5: was built inside onDrawWithContent (per frame, including a getBounds
            // call) while its selected-stroke sibling was already hoisted here.
            val auraStrokeBrush = auraColors?.let { auraPalette ->
                Brush.horizontalGradient(
                    colors = auraPalette,
                    startX = shellBoundsLeft,
                    endX = size.width,
                )
            }

            onDrawWithContent {
                drawContent()

                if (auraStrokeBrush != null && !selectionSpec.suppressAuraStroke) {
                    val (isBurst, intensity, flicker) = burstState.value
                    // H6: timeState was read (and a Random allocated) twice per frame.
                    val burstFrame = (timeState.value * 100f).toInt()
                    val flickerAlpha = if (isVoidRedAura) {
                        auraGlowAlpha * flicker
                    } else {
                        auraGlowAlpha
                    }

                    if (isVoidRedAura && isBurst) {
                        val rng = kotlin.random.Random(burstFrame.toLong())
                        val dxRed = (-2f - rng.nextFloat() * 2f).dp.toPx() * intensity
                        val dxCrimson = (2f + rng.nextFloat() * 2f).dp.toPx() * intensity
                        val dy = (rng.nextFloat() * 1.5f - 0.75f).dp.toPx() * intensity

                        // Left chromatic aberration copy (Red)
                        drawContext.canvas.save()
                        drawContext.canvas.translate(dxRed, dy)
                        drawPath(
                            path = zones.shellPath,
                            brush = VOID_RED_CHROMATIC_RED_BRUSH,
                            alpha = flickerAlpha * 0.5f,
                            style = auraGlowStroke,
                        )
                        drawPath(
                            path = zones.shellPath,
                            brush = VOID_RED_CHROMATIC_RED_BRUSH,
                            alpha = 0.45f,
                            style = coreStroke,
                        )
                        drawContext.canvas.restore()

                        // Right chromatic aberration copy (Crimson)
                        drawContext.canvas.save()
                        drawContext.canvas.translate(dxCrimson, -dy)
                        drawPath(
                            path = zones.shellPath,
                            brush = VOID_RED_CHROMATIC_CRIMSON_BRUSH,
                            alpha = flickerAlpha * 0.5f,
                            style = auraGlowStroke,
                        )
                        drawPath(
                            path = zones.shellPath,
                            brush = VOID_RED_CHROMATIC_CRIMSON_BRUSH,
                            alpha = 0.45f,
                            style = coreStroke,
                        )
                        drawContext.canvas.restore()
                    }

                    // Main outline copy (always drawn, but with horizontal offset during burst)
                    if (isVoidRedAura && isBurst) {
                        val rng = kotlin.random.Random(burstFrame.toLong() + 555L)
                        val dx = (rng.nextFloat() * 1.5f - 0.75f).dp.toPx() * intensity
                        val dy = (rng.nextFloat() * 1f - 0.5f).dp.toPx() * intensity
                        drawContext.canvas.save()
                        drawContext.canvas.translate(dx, dy)
                    }

                    // Diffused glow pass
                    drawPath(
                        path = zones.shellPath,
                        brush = auraStrokeBrush,
                        alpha = flickerAlpha,
                        style = auraGlowStroke,
                    )
                    // Core outline pass
                    drawPath(
                        path = zones.shellPath,
                        brush = auraStrokeBrush,
                        alpha = 0.85f,
                        style = coreStroke,
                    )

                    if (isVoidRedAura && isBurst) {
                        drawContext.canvas.restore()
                    }
                }

                if (selectionSpec.useStrongBorder) {
                    drawPath(
                        path = zones.shellPath,
                        color = colors.accent,
                        style = selectedStroke,
                    )
                }
            }
        }
        .clip(GlowContourCardShape)
        .then(
            if (posterSurfaceSpec.clipBackgroundToShape) {
                Modifier.background(
                    colors.surface.copy(alpha = posterSurfaceSpec.backgroundAlpha),
                )
            } else {
                Modifier
            },
        )
    val cardBody: @Composable androidx.compose.foundation.layout.BoxScope.(
        androidx.compose.ui.unit.Dp?,
    ) -> Unit = { maxWidthOrNull ->
        // H7 (partial→full): memoized overlay spec; cardWidthDp only matters in list mode.
        val cardMaxWidth = maxWidthOrNull
        val overlaySpec = remember(gridColumns, cardMaxWidth) {
            resolveAuroraCardOverlaySpec(
                gridColumns = gridColumns,
                cardWidthDp = cardMaxWidth?.value ?: -1f,
            )
        }

        Box(
            modifier = Modifier
                .matchParentSize()
                .drawWithCache {
                    val posterClipPath = cachedGlowContourZonedPaths(size).posterPath
                    onDrawWithContent {
                        clipPath(posterClipPath) {
                            this@onDrawWithContent.drawContent()
                            if (selectionSpec.showCoverScrim) {
                                if (selectionSpec.coverDarkenAlpha > 0f) {
                                    drawRect(color = Color.Black.copy(alpha = selectionSpec.coverDarkenAlpha))
                                }
                                if (selectionSpec.coverScrimAlpha > 0f) {
                                    drawRect(color = colors.accent.copy(alpha = selectionSpec.coverScrimAlpha))
                                }
                            }
                        }
                    }
                },
        ) {
            if (customCover != null) {
                customCover()
            } else {
                val coverReloadTick = rememberCoverReloadTick()
                val coverRequest = remember(context, coverData, coverReloadTick) {
                    buildAuroraCoverImageRequest(context, coverData)
                }

                AsyncImage(
                    model = coverRequest,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    colorFilter = rememberAuroraPosterColorFilter(),
                    modifier = Modifier.fillMaxSize(),
                    error = placeholderPainter,
                    fallback = placeholderPainter,
                )
            }
        }

        if (textSpec?.showTextOverlay == true && title != null) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .drawWithCache {
                        val zones = cachedGlowContourZonedPaths(size)
                        val posterClipPath = zones.posterPath
                        onDrawWithContent {
                            clipPath(posterClipPath) {
                                this@onDrawWithContent.drawContent()
                            }
                        }
                    },
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .height(64.dp)
                        .background(
                            Brush.verticalGradient(
                                colorStops = arrayOf(
                                    0f to Color.Transparent,
                                    1f to Color.Black.copy(alpha = 0.8f),
                                ),
                            ),
                        ),
                )

                Text(
                    text = title,
                    color = Color.White,
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    fontWeight = FontWeight.Medium,
                    minLines = 1,
                    maxLines = textSpec.titleMaxLines.takeIf { it > 0 } ?: 2,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(
                        fontFamily = coverTitleFontFamily,
                        lineBreak = LineBreak.Heading,
                        hyphens = Hyphens.None,
                        shadow = androidx.compose.ui.graphics.Shadow(
                            color = Color.Black,
                            blurRadius = 4f,
                        ),
                    ),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        // Make sure it doesn't overlap with the jewel / action button
                        .fillMaxWidth(if (footerContent == GlowContourFooterContent.ContinueAction) 0.5f else 0.55f)
                        .padding(start = 8.dp, bottom = 12.dp),
                )
            }
        }

        Box(
            modifier = Modifier
                .matchParentSize()
                .drawWithCache {
                    val zones = cachedGlowContourZonedPaths(size)
                    val accentBounds = zones.accentPath.getBounds()
                    val progressBounds = zones.progressPath.getBounds()
                    val dividerSpec = DEFAULT_GLOW_CONTOUR_DIVIDER_RENDER_SPEC
                    val hasActionPocket = footerContent == GlowContourFooterContent.ContinueAction
                    val bottomMaskSpec = resolveGlowContourBottomMaskRenderSpec(
                        isDark = colors.isDark,
                        hasActionPocket = hasActionPocket,
                    )
                    val accentGlassBrush = Brush.verticalGradient(
                        colors = listOf(
                            colors.surface.copy(alpha = bottomMaskSpec.accentTopAlpha),
                            colors.glass.copy(alpha = bottomMaskSpec.accentMidAlpha),
                            colors.surface.copy(alpha = bottomMaskSpec.accentBottomAlpha),
                        ),
                        startY = accentBounds.top,
                        endY = accentBounds.bottom,
                    )
                    val progressGlassBrush = Brush.verticalGradient(
                        colors = listOf(
                            colors.surface.copy(alpha = bottomMaskSpec.pocketTopAlpha),
                            colors.glass.copy(alpha = bottomMaskSpec.pocketMidAlpha),
                            colors.surface.copy(alpha = bottomMaskSpec.pocketBottomAlpha),
                        ),
                        startY = progressBounds.top,
                        endY = progressBounds.bottom,
                    )
                    val dividerGlowBrush = if (auraColors != null) {
                        Brush.horizontalGradient(
                            colors = auraColors,
                            startX = accentBounds.left,
                            endX = accentBounds.right,
                        )
                    } else {
                        Brush.horizontalGradient(
                            colors = listOf(
                                colors.gradientPurple.copy(alpha = 0.92f),
                                colors.glowEffect.copy(alpha = 1f),
                                colors.progressCyan.copy(alpha = 0.92f),
                            ),
                            startX = accentBounds.left,
                            endX = accentBounds.right,
                        )
                    }
                    val dividerGlowStrokeWidths = dividerSpec.glowStrokeWidths.map { it.toPx() }
                    val dividerClipBottom = if (dividerSpec.clipBottomToProgressTop) {
                        progressBounds.top + 1.dp.toPx()
                    } else {
                        size.height
                    }
                    val progressPocketBrush = Brush.radialGradient(
                        colors = listOf(
                            colors.progressCyan.copy(alpha = bottomMaskSpec.pocketBloomAlpha),
                            Color.Transparent,
                        ),
                        center = Offset(
                            x = progressBounds.left + progressBounds.width * 0.7f,
                            y = progressBounds.top + progressBounds.height * 0.35f,
                        ),
                        radius = progressBounds.width * 0.9f,
                    )

                    onDrawBehind {
                        drawPath(
                            path = zones.accentPath,
                            brush = accentGlassBrush,
                        )
                        if (hasActionPocket) {
                            drawPath(
                                path = zones.progressPath,
                                brush = progressGlassBrush,
                            )
                            drawPath(
                                path = zones.progressPath,
                                brush = progressPocketBrush,
                            )
                        }
                        clipRect(bottom = dividerClipBottom) {
                            dividerGlowStrokeWidths.forEachIndexed { index, strokeWidth ->
                                drawPath(
                                    path = zones.accentBasePath,
                                    brush = dividerGlowBrush,
                                    alpha = dividerSpec.glowAlphaBase / (index + 1),
                                    style = Stroke(width = strokeWidth),
                                )
                            }
                            drawPath(
                                path = zones.accentBasePath,
                                brush = dividerGlowBrush,
                                alpha = dividerSpec.coreAlpha,
                                style = Stroke(width = dividerSpec.coreStrokeWidth.toPx()),
                            )
                        }
                        if (dividerSpec.showBottomFrameGlow) {
                            clipRect(top = size.height * 0.52f) {
                                drawPath(
                                    path = zones.shellPath,
                                    brush = dividerGlowBrush,
                                    alpha = 0.14f,
                                    style = Stroke(width = 2.4.dp.toPx()),
                                )
                            }
                        }
                    }
                },
        )

        Box(
            modifier = Modifier
                .matchParentSize()
                .drawWithCache {
                    val carryGlowBrush = Brush.verticalGradient(
                        colorStops = arrayOf(
                            0f to Color.Transparent,
                            0.78f to Color.Transparent,
                            1f to colors.accent.copy(alpha = blendSpec.topCarryGlowAlpha * 0.7f),
                        ),
                        startY = 0f,
                        endY = size.height,
                    )
                    onDrawBehind {
                        drawRect(brush = carryGlowBrush)
                    }
                },
        )

        if (progressState.showTrack) {
            val progressSpec = DEFAULT_GLOW_CONTOUR_PROGRESS_LINE_RENDER_SPEC
            val progressShape = GLOW_CONTOUR_PROGRESS_PILL_SHAPE
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(progressSpec.lineHeight),
            ) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .clip(progressShape)
                        .background(
                            if (colors.isDark) {
                                Color.White.copy(alpha = progressSpec.trackAlpha)
                            } else {
                                Color.Black.copy(alpha = 0.12f)
                            },
                        ),
                )
                progressState.fillFraction?.let { fillFraction ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(fillFraction)
                            .height(progressSpec.lineHeight)
                            .then(
                                if (progressState.showGlow) {
                                    Modifier.shadow(
                                        elevation = progressSpec.glowElevation,
                                        shape = progressShape,
                                        ambientColor = colors.progressCyan.copy(alpha = progressSpec.glowAlpha),
                                        spotColor = colors.progressCyan.copy(alpha = progressSpec.glowAlpha),
                                    )
                                } else {
                                    Modifier
                                },
                            )
                            .clip(progressShape)
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        colors.progressCyan.copy(alpha = 0.72f),
                                        colors.progressCyan.copy(alpha = 1f),
                                        colors.progressCyan.copy(alpha = 0.82f),
                                    ),
                                ),
                            ),
                    )
                }
            }
        }

        val buttonSpec = remember(colors.isDark) { resolveGlowContourActionButtonRenderSpec(colors.isDark) }
        if (footerContent == GlowContourFooterContent.ContinueAction) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .fillMaxWidth(0.4f)
                    .padding(
                        horizontal = overlaySpec.footerHorizontalPaddingDp,
                        vertical = overlaySpec.footerVerticalPaddingDp,
                    ),
            ) {
                IconButton(
                    onClick = { onClickContinueViewing?.invoke() },
                    colors = IconButtonDefaults.iconButtonColors(
                        containerColor = Color.Transparent,
                        contentColor = if (colors.isDark) {
                            Color.White.copy(alpha = 0.98f)
                        } else {
                            colors.accent.copy(alpha = 0.98f)
                        },
                    ),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(bottom = 1.dp)
                        .requiredSize(overlaySpec.buttonSizeDp)
                        .shadow(
                            elevation = buttonSpec.glowElevation,
                            shape = CircleShape,
                            ambientColor = colors.accent.copy(alpha = buttonSpec.glowAlpha),
                            spotColor = colors.accent.copy(alpha = buttonSpec.glowAlpha),
                        )
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                colors = if (colors.isDark) {
                                    listOf(
                                        Color.White.copy(alpha = buttonSpec.containerTopAlpha),
                                        Color.White.copy(alpha = buttonSpec.containerBottomAlpha),
                                    )
                                } else {
                                    listOf(
                                        colors.accent.copy(alpha = buttonSpec.containerTopAlpha),
                                        colors.accent.copy(alpha = buttonSpec.containerBottomAlpha),
                                    )
                                },
                            ),
                        )
                        .border(
                            width = 1.dp,
                            brush = Brush.linearGradient(
                                colors = if (colors.isDark) {
                                    listOf(
                                        Color.White.copy(alpha = buttonSpec.borderTopAlpha),
                                        Color.White.copy(alpha = buttonSpec.borderBottomAlpha),
                                    )
                                } else {
                                    listOf(
                                        colors.accent.copy(alpha = buttonSpec.borderTopAlpha),
                                        colors.accent.copy(alpha = buttonSpec.borderBottomAlpha),
                                    )
                                },
                            ),
                            shape = CircleShape,
                        ),
                ) {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = stringResource(MR.strings.action_resume),
                        modifier = Modifier.requiredSize(overlaySpec.buttonIconSizeDp),
                    )
                }
            }
        } else {
            GlowContourStatusJewel(
                state = cornerIndicatorState,
                buttonSpec = buttonSpec,
                overlaySpec = overlaySpec,
                modifier = Modifier.align(Alignment.BottomEnd),
            )
        }

        if (badge != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(6.dp),
            ) {
                badge()
            }
        }

        if (selectionSpec.showCheckmark || topEndBadge != null || menuContent != null) {
            Column(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (selectionSpec.showCheckmark) {
                    AuroraSelectionCheckBadge()
                } else {
                    topEndBadge?.invoke()
                }

                if (menuContent != null) {
                    Box {
                        FilledIconButton(
                            onClick = {
                                appHaptics.tap()
                                showMenu = true
                            },
                            modifier = Modifier.size(28.dp),
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = colors.surface.copy(alpha = 0.9f),
                                contentColor = colors.textPrimary,
                            ),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.MoreVert,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        }

                        AuroraEntryDropdownMenu(
                            expanded = showMenu,
                            onDismissRequest = { showMenu = false },
                        ) {
                            menuContent { showMenu = false }
                        }
                    }
                }
            }
        }
    }
    if (gridColumns != null) {
        Box(modifier = surfaceModifier) { cardBody(null) }
    } else {
        BoxWithConstraints(modifier = surfaceModifier) { cardBody(maxWidth) }
    }
}

@Composable
private fun GlowContourStatusJewel(
    state: GlowContourCornerIndicatorState,
    buttonSpec: GlowContourActionButtonRenderSpec,
    overlaySpec: eu.kanade.presentation.components.AuroraCardOverlaySpec,
    modifier: Modifier = Modifier,
) {
    val colors = AuroraTheme.colors
    val contentDescription = resolveGlowContourCornerIndicatorContentDescriptionRes(state)
        ?.let { stringResource(it) }
    val (icon, alphaMultiplier, iconAlpha, iconSize) = when (state) {
        GlowContourCornerIndicatorState.ContinueAction -> return
        GlowContourCornerIndicatorState.CompletedJewel ->
            JewelVisualSpec(
                icon = Icons.Filled.Check,
                alphaMultiplier = 0.9f,
                iconAlpha = 0.96f,
                iconSize = overlaySpec.buttonIconSizeDp,
            )
        GlowContourCornerIndicatorState.NewContentJewel ->
            JewelVisualSpec(
                icon = Icons.AutoMirrored.Filled.MenuBook,
                alphaMultiplier = 0.88f,
                iconAlpha = 0.96f,
                iconSize = (overlaySpec.buttonIconSizeDp.value * 0.72f).dp,
            )
        GlowContourCornerIndicatorState.NeutralJewel ->
            JewelVisualSpec(
                icon = Icons.Filled.HourglassEmpty,
                alphaMultiplier = 0.45f,
                iconAlpha = 0.75f,
                iconSize = (overlaySpec.buttonIconSizeDp.value * 0.72f).dp,
            )
    }

    val jewelBgColors = if (colors.isDark) {
        listOf(
            Color.White.copy(alpha = buttonSpec.containerTopAlpha * alphaMultiplier),
            Color.White.copy(alpha = buttonSpec.containerBottomAlpha * alphaMultiplier),
        )
    } else {
        listOf(
            colors.accent.copy(alpha = buttonSpec.containerTopAlpha * alphaMultiplier),
            colors.accent.copy(alpha = buttonSpec.containerBottomAlpha * alphaMultiplier),
        )
    }
    val jewelBorderColors = if (colors.isDark) {
        listOf(
            Color.White.copy(alpha = buttonSpec.borderTopAlpha * alphaMultiplier),
            Color.White.copy(alpha = buttonSpec.borderBottomAlpha * alphaMultiplier),
        )
    } else {
        listOf(
            colors.accent.copy(alpha = buttonSpec.borderTopAlpha * alphaMultiplier),
            colors.accent.copy(alpha = buttonSpec.borderBottomAlpha * alphaMultiplier),
        )
    }
    val jewelIconTint = if (colors.isDark) {
        Color.White.copy(alpha = iconAlpha)
    } else {
        colors.accent.copy(alpha = iconAlpha)
    }

    Box(
        modifier = modifier
            .fillMaxWidth(0.4f)
            .padding(
                horizontal = overlaySpec.footerHorizontalPaddingDp,
                vertical = overlaySpec.footerVerticalPaddingDp,
            ),
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(bottom = 1.dp)
                .requiredSize(overlaySpec.buttonSizeDp)
                .shadow(
                    elevation = buttonSpec.glowElevation,
                    shape = CircleShape,
                    ambientColor = colors.accent.copy(alpha = buttonSpec.glowAlpha * alphaMultiplier),
                    spotColor = colors.accent.copy(alpha = buttonSpec.glowAlpha * alphaMultiplier),
                )
                .clip(CircleShape)
                .background(Brush.linearGradient(colors = jewelBgColors))
                .border(
                    width = 1.dp,
                    brush = Brush.linearGradient(colors = jewelBorderColors),
                    shape = CircleShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = jewelIconTint,
                modifier = Modifier.requiredSize(iconSize),
            )
        }
    }
}

private data class JewelVisualSpec(
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val alphaMultiplier: Float,
    val iconAlpha: Float,
    val iconSize: androidx.compose.ui.unit.Dp,
)
