package eu.kanade.presentation.reader.novel

import android.graphics.Typeface
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import eu.kanade.presentation.theme.AuroraTheme
import eu.kanade.tachiyomi.data.coil.NovelReaderRefererImage
import eu.kanade.tachiyomi.source.novel.NovelPluginImage
import eu.kanade.tachiyomi.ui.reader.novel.NovelRichBlockTextAlign
import eu.kanade.tachiyomi.ui.reader.novel.NovelRichContentBlock
import eu.kanade.tachiyomi.ui.reader.novel.NovelRichListKind
import eu.kanade.tachiyomi.ui.reader.novel.NovelRichTableRow
import eu.kanade.tachiyomi.ui.reader.novel.NovelRichTextSegment
import eu.kanade.tachiyomi.ui.reader.novel.NovelRichTextStyle
import eu.kanade.tachiyomi.ui.reader.novel.NovelSelectedTextRenderer
import eu.kanade.tachiyomi.ui.reader.novel.NovelSelectedTextSelection
import eu.kanade.tachiyomi.ui.reader.novel.setting.NovelReaderSettings
import eu.kanade.tachiyomi.ui.webview.WebViewActivity
import java.util.Locale
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToInt
import android.graphics.Color as AndroidColor

internal data class RichListItemMetricsDp(
    val leadingIndentDp: Int,
    val markerGutterDp: Int,
) {
    val totalStartIndentDp: Int get() = leadingIndentDp + markerGutterDp
}

internal fun resolveRichListItemLayoutMetricsDp(
    kind: NovelRichListKind,
    depth: Int,
    marker: String?,
    fontSizeDp: Int = 18,
): RichListItemMetricsDp {
    val clampedDepth = depth.coerceIn(0, 6)
    val fontScaleFactor = (fontSizeDp.coerceIn(12, 48) / 18f).coerceAtLeast(1f)
    return when (kind) {
        NovelRichListKind.DEFINITION_TERM,
        NovelRichListKind.DEFINITION_DESCRIPTION,
        -> RichListItemMetricsDp(
            leadingIndentDp = 4 + clampedDepth * 16,
            markerGutterDp = 0,
        )
        NovelRichListKind.UNORDERED -> RichListItemMetricsDp(
            leadingIndentDp = 8 + clampedDepth * 16,
            markerGutterDp = (20 * fontScaleFactor).roundToInt(),
        )
        NovelRichListKind.ORDERED -> {
            val markerLength = (marker?.length ?: 2).coerceIn(2, 6)
            val baseGutterDp = when {
                markerLength <= 2 -> 24
                markerLength == 3 -> 30
                markerLength == 4 -> 36
                else -> 42
            }
            RichListItemMetricsDp(
                leadingIndentDp = 8 + clampedDepth * 16,
                markerGutterDp = (baseGutterDp * fontScaleFactor).roundToInt(),
            )
        }
    }
}

internal fun resolveRichBlockQuoteStartIndentDp(depth: Int): Int {
    val clampedDepth = depth.coerceIn(1, 4)
    return 14 + (clampedDepth - 1) * 10
}

/**
 * Prevents small decorative icons and scene dividers from stretching blurry across the full reader
 * width while letting full illustrations span the viewport cleanly.
 */
internal fun resolveRichImageMaxWidthDp(
    declaredWidthPx: Int?,
    intrinsicWidthPx: Int?,
): Int? {
    val declared = declaredWidthPx?.takeIf { it in 1..280 }
    if (declared != null) return declared
    return intrinsicWidthPx?.takeIf { it in 1..280 }
}

/**
 * Computes consistent column widths for horizontally scrollable rich tables (4+ columns) so cells
 * align vertically across rows and horizontal dividers span the exact table width.
 */
internal fun resolveRichTableColumnWidthsDp(
    rows: List<NovelRichTableRow>,
    columnCount: Int,
    fontSizeSp: Float,
): List<Int> {
    val safeCols = columnCount.coerceAtLeast(1)
    val charWidthDp = (fontSizeSp.coerceIn(12f, 32f) * 0.56f)
    return List(safeCols) { colIndex ->
        val maxChars = rows.maxOfOrNull { row ->
            row.cells.getOrNull(colIndex)?.segments?.sumOf { it.text.length } ?: 0
        } ?: 0
        ((maxChars.coerceIn(4, 24) * charWidthDp).roundToInt() + 24).coerceIn(88, 200)
    }
}

internal fun buildNovelRichAnnotatedString(
    segments: List<NovelRichTextSegment>,
    preserveSourceColors: Boolean = false,
    readerTextColor: Color? = null,
    readerBackgroundColor: Color? = null,
    isEInkMode: Boolean = false,
): AnnotatedString {
    if (segments.isEmpty()) return AnnotatedString("")

    return buildAnnotatedString {
        var cursor = 0
        segments.forEach { segment ->
            if (segment.text.isEmpty()) return@forEach
            val start = cursor
            append(segment.text)
            cursor += segment.text.length
            val end = cursor

            buildNovelRichSpanStyle(
                style = segment.style,
                preserveSourceColors = preserveSourceColors && !isEInkMode,
                readerTextColor = if (isEInkMode) null else readerTextColor,
                readerBackgroundColor = if (isEInkMode) null else readerBackgroundColor,
                isEInkMode = isEInkMode,
            )?.let { addStyle(it, start, end) }
            segment.linkUrl?.takeIf { it.isNotBlank() }?.let { url ->
                addStringAnnotation(tag = "URL", annotation = url, start = start, end = end)
            }
        }
    }
}

private fun buildNovelRichSpanStyle(
    style: NovelRichTextStyle,
    preserveSourceColors: Boolean,
    readerTextColor: Color?,
    readerBackgroundColor: Color?,
    isEInkMode: Boolean,
): SpanStyle? {
    val decorations = buildList {
        if (style.underline) add(TextDecoration.Underline)
        if (style.strikeThrough) add(TextDecoration.LineThrough)
    }
    val textDecoration = when (decorations.size) {
        0 -> null
        1 -> decorations.first()
        else -> TextDecoration.combine(decorations)
    }
    // Reader ink owns contrast by default, as it does in the WebView renderer.
    // When theme colors are supplied, only chromatic accent colors are preserved with WCAG contrast adjustment.
    val color = when {
        preserveSourceColors -> parseNovelRichCssColor(style.colorCss)
        readerTextColor != null && readerBackgroundColor != null -> resolveContrastSafeRichTextColor(
            cssColor = style.colorCss,
            readerBackground = readerBackgroundColor,
            readerTextColor = readerTextColor,
        )
        else -> null
    }
    val explicitBackground = when {
        preserveSourceColors -> parseNovelRichCssColor(style.backgroundColorCss)
        readerBackgroundColor != null -> resolveContrastSafeRichBackgroundColor(
            cssColor = style.backgroundColorCss,
            readerBackground = readerBackgroundColor,
        )
        else -> null
    }
    val background = explicitBackground ?: when {
        style.mark -> if (isEInkMode) Color.Gray.copy(alpha = 0.22f) else Color(0xFFF5C542).copy(alpha = 0.28f)
        style.monospace && readerTextColor != null -> readerTextColor.copy(alpha = 0.08f)
        else -> null
    }
    val baselineShift = when {
        style.superscript -> BaselineShift.Superscript
        style.subscript -> BaselineShift.Subscript
        else -> null
    }
    val fontSize = when {
        style.superscript || style.subscript -> 0.78.em
        style.small -> 0.85.em
        else -> androidx.compose.ui.unit.TextUnit.Unspecified
    }

    val spanStyle = SpanStyle(
        fontWeight = if (style.bold) FontWeight.Bold else null,
        fontStyle = if (style.italic) FontStyle.Italic else null,
        fontFamily = if (style.monospace) FontFamily.Monospace else null,
        fontSize = fontSize,
        baselineShift = baselineShift,
        textDecoration = textDecoration,
        color = color ?: Color.Unspecified,
        background = background ?: Color.Unspecified,
    )

    return spanStyle.takeUnless { it == SpanStyle() }
}

internal fun resolveContrastSafeRichTextColor(
    cssColor: String?,
    readerBackground: Color,
    readerTextColor: Color,
): Color? {
    val parsed = parseNovelRichCssColor(cssColor) ?: return null
    if (parsed.alpha < 0.1f) return null
    val hsl = rgbToHsl(parsed.red, parsed.green, parsed.blue)
    // Ignore near-achromatic black/white/gray overrides pasted from site body CSS.
    if (hsl[1] < 0.16f) return null

    val opaque = Color(parsed.red, parsed.green, parsed.blue, 1f)
    if (contrastRatio(opaque, readerBackground) >= 4.2f) return opaque

    val targetLight = relativeLuminance(readerTextColor) > relativeLuminance(readerBackground)
    val startL = hsl[2]
    val endL = if (targetLight) 0.92f else 0.16f
    var bestColor: Color? = null
    for (step in 1..16) {
        val t = step / 16f
        val candidateL = startL + (endL - startL) * t
        val candidate = hslToColor(hsl[0], hsl[1], candidateL)
        if (contrastRatio(candidate, readerBackground) >= 4.5f) {
            return candidate
        }
        bestColor = candidate
    }
    return bestColor?.takeIf { contrastRatio(it, readerBackground) >= 3.2f }
}

internal fun resolveContrastSafeRichBackgroundColor(
    cssColor: String?,
    readerBackground: Color,
): Color? {
    val parsed = parseNovelRichCssColor(cssColor) ?: return null
    if (parsed.alpha < 0.1f) return null
    val hsl = rgbToHsl(parsed.red, parsed.green, parsed.blue)
    // Ignore neutral white/black/gray block fills copied from web editors.
    if (hsl[1] < 0.14f) return null
    val darkBg = relativeLuminance(readerBackground) < 0.25f
    val alpha = if (darkBg) 0.26f else 0.20f
    return Color(parsed.red, parsed.green, parsed.blue, alpha)
}

internal fun parseNovelRichCssColor(value: String?): Color? {
    val normalized = value
        ?.substringBefore("!important")
        ?.trim()
        ?.lowercase(Locale.US)
        .orEmpty()
    if (normalized.isBlank() || normalized == "transparent" || normalized == "inherit" || normalized == "initial") {
        return null
    }
    cssNamedColors[normalized]?.let { return Color(it) }

    if (normalized.startsWith("#")) {
        val hex = normalized.removePrefix("#")
        return when (hex.length) {
            3 -> runCatching {
                val r = hex.substring(0, 1).repeat(2).toInt(16)
                val g = hex.substring(1, 2).repeat(2).toInt(16)
                val b = hex.substring(2, 3).repeat(2).toInt(16)
                Color(r, g, b)
            }.getOrNull()
            4 -> runCatching {
                val r = hex.substring(0, 1).repeat(2).toInt(16)
                val g = hex.substring(1, 2).repeat(2).toInt(16)
                val b = hex.substring(2, 3).repeat(2).toInt(16)
                val a = hex.substring(3, 4).repeat(2).toInt(16)
                Color(r, g, b, a)
            }.getOrNull()
            6 -> runCatching {
                val rgb = hex.toLong(16).toInt()
                Color((0xFF shl 24) or rgb)
            }.getOrNull()
            8 -> runCatching {
                val rgba = hex.toLong(16).toInt()
                val rr = (rgba shr 24) and 0xFF
                val gg = (rgba shr 16) and 0xFF
                val bb = (rgba shr 8) and 0xFF
                val aa = rgba and 0xFF
                Color((aa shl 24) or (rr shl 16) or (gg shl 8) or bb)
            }.getOrNull()
            else -> null
        }
    }

    if (normalized.startsWith("rgb(") || normalized.startsWith("rgba(")) {
        val inner = normalized.substringAfter('(').substringBeforeLast(')').trim()
        val parts = inner.replace('/', ' ')
            .split(CSS_RGB_SEPARATOR_REGEX)
            .filter { it.isNotBlank() }
        if (parts.size >= 3) {
            val r = parseCssRgbChannel(parts[0]) ?: return null
            val g = parseCssRgbChannel(parts[1]) ?: return null
            val b = parseCssRgbChannel(parts[2]) ?: return null
            val a = if (parts.size >= 4) {
                parseCssAlphaChannel(parts[3]) ?: return null
            } else {
                255
            }
            return Color(r, g, b, a)
        }
        return null
    }

    return runCatching { Color(AndroidColor.parseColor(normalized)) }.getOrNull()
}

private fun parseCssRgbChannel(token: String): Int? {
    val trimmed = token.trim()
    return if (trimmed.endsWith("%")) {
        val pct = trimmed.removeSuffix("%").trim().toFloatOrNull() ?: return null
        ((pct.coerceIn(0f, 100f) / 100f) * 255f).roundToInt().coerceIn(0, 255)
    } else {
        trimmed.toFloatOrNull()?.roundToInt()?.coerceIn(0, 255)
    }
}

private fun parseCssAlphaChannel(token: String): Int? {
    val trimmed = token.trim()
    return if (trimmed.endsWith("%")) {
        val pct = trimmed.removeSuffix("%").trim().toFloatOrNull() ?: return null
        ((pct.coerceIn(0f, 100f) / 100f) * 255f).roundToInt().coerceIn(0, 255)
    } else {
        val value = trimmed.toFloatOrNull() ?: return null
        val normalized = if (value > 1f) value / 255f else value
        (normalized.coerceIn(0f, 1f) * 255f).roundToInt().coerceIn(0, 255)
    }
}

private fun relativeLuminance(color: Color): Float {
    fun linearize(c: Float): Float = if (c <= 0.03928f) c / 12.92f else ((c + 0.055f) / 1.055f).pow(2.4f)
    return 0.2126f * linearize(color.red) + 0.7152f * linearize(color.green) + 0.0722f * linearize(color.blue)
}

private fun contrastRatio(a: Color, b: Color): Float {
    val l1 = relativeLuminance(a)
    val l2 = relativeLuminance(b)
    val lighter = maxOf(l1, l2)
    val darker = minOf(l1, l2)
    return (lighter + 0.05f) / (darker + 0.05f)
}

private fun rgbToHsl(r: Float, g: Float, b: Float): FloatArray {
    val max = maxOf(r, g, b)
    val min = minOf(r, g, b)
    val delta = max - min
    val l = (max + min) / 2f
    if (delta == 0f) return floatArrayOf(0f, 0f, l)
    val s = delta / (1f - abs(2f * l - 1f))
    val h = when (max) {
        r -> ((g - b) / delta) % 6f
        g -> ((b - r) / delta) + 2f
        else -> ((r - g) / delta) + 4f
    } * 60f
    return floatArrayOf(if (h < 0f) h + 360f else h, s.coerceIn(0f, 1f), l.coerceIn(0f, 1f))
}

private fun hslToColor(h: Float, s: Float, l: Float): Color {
    val c = (1f - abs(2f * l - 1f)) * s
    val x = c * (1f - abs((h / 60f) % 2f - 1f))
    val m = l - c / 2f
    val (r1, g1, b1) = when {
        h < 60f -> Triple(c, x, 0f)
        h < 120f -> Triple(x, c, 0f)
        h < 180f -> Triple(0f, c, x)
        h < 240f -> Triple(0f, x, c)
        h < 300f -> Triple(x, 0f, c)
        else -> Triple(c, 0f, x)
    }
    return Color(
        red = (r1 + m).coerceIn(0f, 1f),
        green = (g1 + m).coerceIn(0f, 1f),
        blue = (b1 + m).coerceIn(0f, 1f),
        alpha = 1f,
    )
}

private val CSS_RGB_SEPARATOR_REGEX = Regex("""[\s,]+""")

private val cssNamedColors: Map<String, Int> = mapOf(
    "black" to 0xFF000000.toInt(),
    "white" to 0xFFFFFFFF.toInt(),
    "gray" to 0xFF808080.toInt(),
    "grey" to 0xFF808080.toInt(),
    "silver" to 0xFFC0C0C0.toInt(),
    "darkgray" to 0xFFA9A9A9.toInt(),
    "darkgrey" to 0xFFA9A9A9.toInt(),
    "lightgray" to 0xFFD3D3D3.toInt(),
    "lightgrey" to 0xFFD3D3D3.toInt(),
    "red" to 0xFFFF0000.toInt(),
    "crimson" to 0xFFDC143C.toInt(),
    "darkred" to 0xFF8B0000.toInt(),
    "firebrick" to 0xFFB22222.toInt(),
    "coral" to 0xFFFF7F50.toInt(),
    "tomato" to 0xFFFF6347.toInt(),
    "maroon" to 0xFF800000.toInt(),
    "orange" to 0xFFFFA500.toInt(),
    "darkorange" to 0xFFFF8C00.toInt(),
    "gold" to 0xFFFFD700.toInt(),
    "yellow" to 0xFFFFFF00.toInt(),
    "olive" to 0xFF808000.toInt(),
    "green" to 0xFF008000.toInt(),
    "darkgreen" to 0xFF006400.toInt(),
    "forestgreen" to 0xFF228B22.toInt(),
    "seagreen" to 0xFF2E8B57.toInt(),
    "lime" to 0xFF00FF00.toInt(),
    "limegreen" to 0xFF32CD32.toInt(),
    "teal" to 0xFF008080.toInt(),
    "cyan" to 0xFF00FFFF.toInt(),
    "aqua" to 0xFF00FFFF.toInt(),
    "darkcyan" to 0xFF008B8B.toInt(),
    "blue" to 0xFF0000FF.toInt(),
    "darkblue" to 0xFF00008B.toInt(),
    "navy" to 0xFF000080.toInt(),
    "royalblue" to 0xFF4169E1.toInt(),
    "dodgerblue" to 0xFF1E90FF.toInt(),
    "deepskyblue" to 0xFF00BFFF.toInt(),
    "skyblue" to 0xFF87CEEB.toInt(),
    "steelblue" to 0xFF4682B4.toInt(),
    "indigo" to 0xFF4B0082.toInt(),
    "purple" to 0xFF800080.toInt(),
    "rebeccapurple" to 0xFF663399.toInt(),
    "violet" to 0xFFEE82EE.toInt(),
    "blueviolet" to 0xFF8A2BE2.toInt(),
    "magenta" to 0xFFFF00FF.toInt(),
    "fuchsia" to 0xFFFF00FF.toInt(),
    "pink" to 0xFFFFC0CB.toInt(),
    "deeppink" to 0xFFFF1493.toInt(),
    "hotpink" to 0xFFFF69B4.toInt(),
    "brown" to 0xFFA52A2A.toInt(),
    "saddlebrown" to 0xFF8B4513.toInt(),
)

@Composable
internal fun NovelRichNativeScrollItem(
    block: NovelRichContentBlock,
    index: Int,
    lastIndex: Int,
    chapterTitle: String,
    novelTitle: String,
    sourceId: Long,
    chapterWebUrl: String?,
    novelUrl: String?,
    statusBarTopPadding: androidx.compose.ui.unit.Dp,
    textColor: Color,
    backgroundColor: Color,
    readerSettings: NovelReaderSettings,
    textTypeface: Typeface?,
    chapterTitleTypeface: Typeface?,
    paragraphSpacing: androidx.compose.ui.unit.Dp,
    availableWidthPx: Int? = null,
    ttsHighlightState: NovelReaderTtsHighlightState? = null,
    ttsHighlightColor: Color = Color.Transparent,
    selectionSessionIdProvider: () -> Long,
    onSelectedTextSelectionChanged: (NovelSelectedTextSelection?) -> Unit,
    onPlainTap: ((Float, Float, Float, Float) -> Unit)? = null,
    onUrlClick: ((String) -> Unit)? = null,
    onImageClick: ((String) -> Unit)? = null,
    onImageLongClick: ((String) -> Unit)? = null,
    isEInkMode: Boolean = AuroraTheme.colors.isEInk,
) {
    val context = LocalContext.current
    val rootView = LocalView.current
    val onLinkClick: (String) -> Unit = { rawUrl ->
        if (onUrlClick != null) {
            onUrlClick(rawUrl)
        } else {
            val resolvedUrl = resolveNovelReaderLinkUrl(
                rawUrl = rawUrl,
                chapterWebUrl = chapterWebUrl,
                novelUrl = novelUrl,
            )
            if (!resolvedUrl.isNullOrBlank()) {
                context.startActivity(
                    WebViewActivity.newIntent(
                        context = context,
                        url = resolvedUrl,
                        sourceId = sourceId,
                        title = novelTitle,
                    ),
                )
            }
        }
    }
    when (block) {
        is NovelRichContentBlock.Paragraph -> {
            val baseText = buildNovelRichAnnotatedString(
                segments = block.segments,
                readerTextColor = textColor,
                readerBackgroundColor = backgroundColor,
                isEInkMode = isEInkMode,
            )
            val text = applyNovelReaderTtsHighlight(
                text = baseText,
                blockText = baseText.text,
                sourceBlockIndex = index,
                highlightState = ttsHighlightState,
                highlightColor = ttsHighlightColor,
                blockAnchor = block.anchor,
            )
            val isChapterTitle = index == 0 && isNativeChapterTitleText(text.text, chapterTitle)
            val resolvedTextAlign = resolveNativeReaderTextAlign(
                globalTextAlign = readerSettings.textAlign,
                preserveSourceTextAlignInNative = readerSettings.preserveSourceTextAlignInNative,
                sourceTextAlign = block.textAlign,
            )
            val resolvedFirstLineIndentEm = resolveNativeFirstLineIndentEm(
                forceParagraphIndent = readerSettings.forceParagraphIndent && !isChapterTitle,
                sourceFirstLineIndentEm = block.firstLineIndentEm,
            )
            if (isChapterTitle) {
                Column(
                    modifier = Modifier.padding(
                        top = statusBarTopPadding + 10.dp,
                        bottom = if (index == lastIndex) 0.dp else 18.dp,
                    ),
                ) {
                    NovelPageReaderTextBlock(
                        text = text,
                        isChapterTitle = true,
                        firstLineIndentEm = null,
                        readerSettings = readerSettings,
                        textColor = textColor,
                        textBackground = backgroundColor,
                        textAlign = resolvedTextAlign,
                        textTypeface = textTypeface,
                        chapterTitleTypeface = chapterTitleTypeface,
                        chapterTitleTextColor = MaterialTheme.colorScheme.primary,
                        textShadowEnabled = readerSettings.textShadow,
                        textShadowColor = readerSettings.textShadowColor,
                        textShadowBlur = readerSettings.textShadowBlur,
                        textShadowX = readerSettings.textShadowX,
                        textShadowY = readerSettings.textShadowY,
                        availableWidthPx = availableWidthPx,
                        layoutMode = NovelPageReaderLayoutMode.SCROLL,
                        selectionRenderer = NovelSelectedTextRenderer.NATIVE_SCROLL,
                        selectionSessionIdProvider = selectionSessionIdProvider,
                        selectionAnchorChapterId = block.anchor?.chapterId,
                        selectionAnchorBlockIndex = block.anchor?.blockIndex ?: index,
                        onSelectedTextSelectionChanged = onSelectedTextSelectionChanged,
                        onPlainTap = onPlainTap,
                        onUrlClick = onLinkClick,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Box(
                        modifier = Modifier
                            .padding(top = 8.dp)
                            .fillMaxWidth(0.72f)
                            .height(1.dp)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                    )
                }
            } else {
                NovelPageReaderTextBlock(
                    text = text,
                    isChapterTitle = false,
                    firstLineIndentEm = resolvedFirstLineIndentEm,
                    readerSettings = readerSettings,
                    textColor = textColor,
                    textBackground = backgroundColor,
                    textAlign = resolvedTextAlign,
                    textTypeface = textTypeface,
                    chapterTitleTypeface = chapterTitleTypeface,
                    chapterTitleTextColor = MaterialTheme.colorScheme.primary,
                    textShadowEnabled = readerSettings.textShadow,
                    textShadowColor = readerSettings.textShadowColor,
                    textShadowBlur = readerSettings.textShadowBlur,
                    textShadowX = readerSettings.textShadowX,
                    textShadowY = readerSettings.textShadowY,
                    availableWidthPx = availableWidthPx,
                    layoutMode = NovelPageReaderLayoutMode.SCROLL,
                    selectionRenderer = NovelSelectedTextRenderer.NATIVE_SCROLL,
                    selectionSessionIdProvider = selectionSessionIdProvider,
                    selectionAnchorChapterId = block.anchor?.chapterId,
                    selectionAnchorBlockIndex = block.anchor?.blockIndex ?: index,
                    onSelectedTextSelectionChanged = onSelectedTextSelectionChanged,
                    onPlainTap = onPlainTap,
                    onUrlClick = onLinkClick,
                    modifier = Modifier.padding(
                        top = if (index == 0) statusBarTopPadding else 0.dp,
                        bottom = if (index == lastIndex) 0.dp else paragraphSpacing,
                    ),
                )
            }
        }
        is NovelRichContentBlock.Heading -> {
            val baseText = buildNovelRichAnnotatedString(
                segments = block.segments,
                readerTextColor = textColor,
                readerBackgroundColor = backgroundColor,
                isEInkMode = isEInkMode,
            )
            val headingScale = when (block.level) {
                1 -> 1.24f
                2 -> 1.18f
                3 -> 1.13f
                else -> 1.08f
            }
            NovelPageReaderTextBlock(
                text = applyNovelReaderTtsHighlight(
                    text = baseText,
                    blockText = baseText.text,
                    sourceBlockIndex = index,
                    highlightState = ttsHighlightState,
                    highlightColor = ttsHighlightColor,
                    blockAnchor = block.anchor,
                ),
                isChapterTitle = false,
                firstLineIndentEm = null,
                readerSettings = readerSettings,
                textColor = textColor,
                textBackground = backgroundColor,
                textAlign = resolveNativeReaderTextAlign(
                    globalTextAlign = readerSettings.textAlign,
                    preserveSourceTextAlignInNative = readerSettings.preserveSourceTextAlignInNative,
                    sourceTextAlign = block.textAlign,
                ),
                textTypeface = textTypeface,
                chapterTitleTypeface = chapterTitleTypeface,
                chapterTitleTextColor = MaterialTheme.colorScheme.primary,
                textShadowEnabled = readerSettings.textShadow,
                textShadowColor = readerSettings.textShadowColor,
                textShadowBlur = readerSettings.textShadowBlur,
                textShadowX = readerSettings.textShadowX,
                textShadowY = readerSettings.textShadowY,
                fontSizeMultiplier = headingScale,
                lineHeightMultiplier = 1.1f,
                baseTypefaceStyle = Typeface.BOLD,
                availableWidthPx = availableWidthPx,
                layoutMode = NovelPageReaderLayoutMode.SCROLL,
                selectionRenderer = NovelSelectedTextRenderer.NATIVE_SCROLL,
                selectionSessionIdProvider = selectionSessionIdProvider,
                selectionAnchorChapterId = block.anchor?.chapterId,
                selectionAnchorBlockIndex = block.anchor?.blockIndex ?: index,
                onSelectedTextSelectionChanged = onSelectedTextSelectionChanged,
                onPlainTap = onPlainTap,
                onUrlClick = onLinkClick,
                modifier = Modifier.padding(
                    top = if (index == 0) statusBarTopPadding else 4.dp,
                    bottom = if (index == lastIndex) 0.dp else paragraphSpacing + 2.dp,
                ),
            )
        }
        is NovelRichContentBlock.BlockQuote -> {
            val baseText = buildNovelRichAnnotatedString(
                segments = block.segments,
                readerTextColor = textColor,
                readerBackgroundColor = backgroundColor,
                isEInkMode = isEInkMode,
            )
            val quoteDepth = block.depth.coerceIn(1, 4)
            val quoteStartIndentDp = resolveRichBlockQuoteStartIndentDp(quoteDepth)
            val quoteEndPaddingDp = 10
            val density = LocalDensity.current
            val quoteHorizontalChromePx = with(density) { (quoteStartIndentDp + quoteEndPaddingDp).dp.roundToPx() }
            val quoteAvailableWidthPx = availableWidthPx?.let { (it - quoteHorizontalChromePx).coerceAtLeast(1) }
            val stripeColor = textColor.copy(alpha = 0.34f)
            val containerTint = textColor.copy(alpha = 0.045f)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        top = if (index == 0) statusBarTopPadding else 0.dp,
                        bottom = if (index == lastIndex) 0.dp else paragraphSpacing,
                    )
                    .drawBehind {
                        val stripeWidthPx = 2.5.dp.toPx()
                        val stripeStepPx = 10.dp.toPx()
                        val cornerRadiusPx = 6.dp.toPx()
                        val firstStripeX = 2.dp.toPx()
                        val bgStartX = firstStripeX + (quoteDepth - 1) * stripeStepPx
                        drawRoundRect(
                            color = containerTint,
                            topLeft = Offset(bgStartX, 0f),
                            size = Size(
                                width = (size.width - bgStartX).coerceAtLeast(0f),
                                height = size.height,
                            ),
                            cornerRadius = CornerRadius(cornerRadiusPx, cornerRadiusPx),
                        )
                        for (levelIndex in 0 until quoteDepth) {
                            val barX = firstStripeX + levelIndex * stripeStepPx
                            drawRoundRect(
                                color = stripeColor,
                                topLeft = Offset(barX, 2.dp.toPx()),
                                size = Size(
                                    width = stripeWidthPx,
                                    height = (size.height - 4.dp.toPx()).coerceAtLeast(0f),
                                ),
                                cornerRadius = CornerRadius(stripeWidthPx / 2f, stripeWidthPx / 2f),
                            )
                        }
                    }
                    .padding(
                        start = quoteStartIndentDp.dp,
                        end = quoteEndPaddingDp.dp,
                        top = 6.dp,
                        bottom = 6.dp,
                    ),
            ) {
                NovelPageReaderTextBlock(
                    text = applyNovelReaderTtsHighlight(
                        text = baseText,
                        blockText = baseText.text,
                        sourceBlockIndex = index,
                        highlightState = ttsHighlightState,
                        highlightColor = ttsHighlightColor,
                        blockAnchor = block.anchor,
                    ),
                    isChapterTitle = false,
                    firstLineIndentEm = null,
                    readerSettings = readerSettings,
                    textColor = textColor,
                    textBackground = backgroundColor,
                    textAlign = resolveNativeReaderTextAlign(
                        globalTextAlign = readerSettings.textAlign,
                        preserveSourceTextAlignInNative = readerSettings.preserveSourceTextAlignInNative,
                        sourceTextAlign = block.textAlign,
                    ),
                    textTypeface = textTypeface,
                    chapterTitleTypeface = chapterTitleTypeface,
                    chapterTitleTextColor = MaterialTheme.colorScheme.primary,
                    textShadowEnabled = readerSettings.textShadow,
                    textShadowColor = readerSettings.textShadowColor,
                    textShadowBlur = readerSettings.textShadowBlur,
                    textShadowX = readerSettings.textShadowX,
                    textShadowY = readerSettings.textShadowY,
                    textColorOverride = textColor.copy(alpha = 0.90f),
                    availableWidthPx = quoteAvailableWidthPx,
                    layoutMode = NovelPageReaderLayoutMode.SCROLL,
                    selectionRenderer = NovelSelectedTextRenderer.NATIVE_SCROLL,
                    selectionSessionIdProvider = selectionSessionIdProvider,
                    selectionAnchorChapterId = block.anchor?.chapterId,
                    selectionAnchorBlockIndex = block.anchor?.blockIndex ?: index,
                    onSelectedTextSelectionChanged = onSelectedTextSelectionChanged,
                    onPlainTap = onPlainTap,
                    onUrlClick = onLinkClick,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        is NovelRichContentBlock.ListItem -> {
            val baseText = buildNovelRichAnnotatedString(
                segments = block.segments,
                readerTextColor = textColor,
                readerBackgroundColor = backgroundColor,
                isEInkMode = isEInkMode,
            )
            val density = LocalDensity.current
            val metrics = resolveRichListItemLayoutMetricsDp(
                kind = block.kind,
                depth = block.depth,
                marker = block.marker,
                fontSizeDp = (readerSettings.fontSize * density.fontScale).roundToInt(),
            )
            val totalStartIndentPx = with(density) { metrics.totalStartIndentDp.dp.roundToPx() }
            val listAvailableWidthPx = availableWidthPx?.let { (it - totalStartIndentPx).coerceAtLeast(1) }
            val itemBottomSpacing = when {
                index == lastIndex -> 0.dp
                block.kind == NovelRichListKind.DEFINITION_TERM -> (paragraphSpacing * 0.35f).coerceAtLeast(2.dp)
                else -> (paragraphSpacing * 0.65f).coerceAtLeast(4.dp)
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        top = if (index == 0) statusBarTopPadding else 0.dp,
                        bottom = itemBottomSpacing,
                        start = metrics.leadingIndentDp.dp,
                    ),
                verticalAlignment = Alignment.Top,
            ) {
                if (metrics.markerGutterDp > 0) {
                    if (!block.marker.isNullOrEmpty()) {
                        Box(
                            modifier = Modifier
                                .width(metrics.markerGutterDp.dp)
                                .padding(end = 6.dp),
                            contentAlignment = Alignment.TopEnd,
                        ) {
                            Text(
                                text = block.marker,
                                color = textColor.copy(alpha = 0.78f),
                                style = TextStyle(
                                    fontSize = readerSettings.fontSize.sp,
                                    lineHeight = (readerSettings.fontSize * readerSettings.lineHeight).sp,
                                    fontFamily = textTypeface?.let(::FontFamily) ?: FontFamily.Default,
                                    fontWeight = if (block.kind == NovelRichListKind.ORDERED) {
                                        FontWeight.Medium
                                    } else {
                                        FontWeight.Normal
                                    },
                                    platformStyle = PlatformTextStyle(includeFontPadding = true),
                                ),
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    } else {
                        Spacer(modifier = Modifier.width(metrics.markerGutterDp.dp))
                    }
                }
                NovelPageReaderTextBlock(
                    text = applyNovelReaderTtsHighlight(
                        text = baseText,
                        blockText = baseText.text,
                        sourceBlockIndex = index,
                        highlightState = ttsHighlightState,
                        highlightColor = ttsHighlightColor,
                        blockAnchor = block.anchor,
                    ),
                    isChapterTitle = false,
                    firstLineIndentEm = null,
                    readerSettings = readerSettings,
                    textColor = textColor,
                    textBackground = backgroundColor,
                    textAlign = resolveNativeReaderTextAlign(
                        globalTextAlign = readerSettings.textAlign,
                        preserveSourceTextAlignInNative = readerSettings.preserveSourceTextAlignInNative,
                        sourceTextAlign = block.textAlign,
                    ),
                    textTypeface = textTypeface,
                    chapterTitleTypeface = chapterTitleTypeface,
                    chapterTitleTextColor = MaterialTheme.colorScheme.primary,
                    textShadowEnabled = readerSettings.textShadow,
                    textShadowColor = readerSettings.textShadowColor,
                    textShadowBlur = readerSettings.textShadowBlur,
                    textShadowX = readerSettings.textShadowX,
                    textShadowY = readerSettings.textShadowY,
                    baseTypefaceStyle = if (block.kind == NovelRichListKind.DEFINITION_TERM) {
                        Typeface.BOLD
                    } else {
                        Typeface.NORMAL
                    },
                    availableWidthPx = listAvailableWidthPx,
                    layoutMode = NovelPageReaderLayoutMode.SCROLL,
                    selectionRenderer = NovelSelectedTextRenderer.NATIVE_SCROLL,
                    selectionSessionIdProvider = selectionSessionIdProvider,
                    selectionAnchorChapterId = block.anchor?.chapterId,
                    selectionAnchorBlockIndex = block.anchor?.blockIndex ?: index,
                    onSelectedTextSelectionChanged = onSelectedTextSelectionChanged,
                    onPlainTap = onPlainTap,
                    onUrlClick = onLinkClick,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        is NovelRichContentBlock.Callout -> {
            val baseText = buildNovelRichAnnotatedString(
                segments = block.segments,
                readerTextColor = textColor,
                readerBackgroundColor = backgroundColor,
                isEInkMode = isEInkMode,
            )
            val cardShape = RoundedCornerShape(10.dp)
            val borderColor = if (isEInkMode) {
                textColor.copy(alpha = 0.55f)
            } else {
                resolveContrastSafeRichTextColor(
                    cssColor = block.borderColorCss,
                    readerBackground = backgroundColor,
                    readerTextColor = textColor,
                )?.copy(alpha = 0.55f) ?: textColor.copy(alpha = 0.28f)
            }
            val surfaceTint = if (isEInkMode) {
                Color.Transparent
            } else {
                resolveContrastSafeRichBackgroundColor(
                    cssColor = block.backgroundColorCss,
                    readerBackground = backgroundColor,
                ) ?: textColor.copy(alpha = 0.055f)
            }
            val cardPaddingHPx = with(LocalDensity.current) { 26.dp.roundToPx() }
            val cardAvailableWidthPx = availableWidthPx?.let { (it - cardPaddingHPx).coerceAtLeast(1) }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        top = if (index == 0) statusBarTopPadding else 2.dp,
                        bottom = if (index == lastIndex) 0.dp else paragraphSpacing + 2.dp,
                    )
                    .clip(cardShape)
                    .background(surfaceTint)
                    .border(width = 1.dp, color = borderColor, shape = cardShape)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                val calloutTitle = block.title?.takeIf { it.isNotBlank() }
                if (calloutTitle != null) {
                    val highlightedTitle = applyNovelReaderTtsHighlight(
                        text = AnnotatedString(calloutTitle),
                        blockText = calloutTitle,
                        sourceBlockIndex = index,
                        highlightState = sliceNovelReaderTtsHighlightStateForSubrange(
                            state = ttsHighlightState,
                            subrangeStart = 0,
                            subrangeEndExclusive = calloutTitle.length,
                        ),
                        highlightColor = ttsHighlightColor,
                        blockAnchor = block.anchor,
                    )
                    Text(
                        text = highlightedTitle,
                        color = borderColor.copy(alpha = 0.95f),
                        style = TextStyle(
                            fontSize = readerSettings.fontSize.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = textTypeface?.let(::FontFamily) ?: FontFamily.Default,
                        ),
                        modifier = Modifier.padding(bottom = 6.dp),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 6.dp)
                            .height(1.dp)
                            .background(borderColor.copy(alpha = 0.35f)),
                    )
                }
                val bodyTtsHighlightState = if (calloutTitle != null) {
                    val bodyStart = calloutTitle.length + 1
                    sliceNovelReaderTtsHighlightStateForSubrange(
                        state = ttsHighlightState,
                        subrangeStart = bodyStart,
                        subrangeEndExclusive = bodyStart + baseText.length,
                    )
                } else {
                    ttsHighlightState
                }
                NovelPageReaderTextBlock(
                    text = applyNovelReaderTtsHighlight(
                        text = baseText,
                        blockText = baseText.text,
                        sourceBlockIndex = index,
                        highlightState = bodyTtsHighlightState,
                        highlightColor = ttsHighlightColor,
                        blockAnchor = block.anchor,
                    ),
                    isChapterTitle = false,
                    firstLineIndentEm = null,
                    readerSettings = readerSettings,
                    textColor = textColor,
                    textBackground = backgroundColor,
                    textAlign = resolveNativeReaderTextAlign(
                        globalTextAlign = readerSettings.textAlign,
                        preserveSourceTextAlignInNative = readerSettings.preserveSourceTextAlignInNative,
                        sourceTextAlign = block.textAlign,
                    ),
                    textTypeface = textTypeface,
                    chapterTitleTypeface = chapterTitleTypeface,
                    chapterTitleTextColor = MaterialTheme.colorScheme.primary,
                    textShadowEnabled = readerSettings.textShadow,
                    textShadowColor = readerSettings.textShadowColor,
                    textShadowBlur = readerSettings.textShadowBlur,
                    textShadowX = readerSettings.textShadowX,
                    textShadowY = readerSettings.textShadowY,
                    availableWidthPx = cardAvailableWidthPx,
                    layoutMode = NovelPageReaderLayoutMode.SCROLL,
                    selectionRenderer = NovelSelectedTextRenderer.NATIVE_SCROLL,
                    selectionSessionIdProvider = selectionSessionIdProvider,
                    selectionAnchorChapterId = block.anchor?.chapterId,
                    selectionAnchorBlockIndex = block.anchor?.blockIndex ?: index,
                    onSelectedTextSelectionChanged = onSelectedTextSelectionChanged,
                    onPlainTap = onPlainTap,
                    onUrlClick = onLinkClick,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        is NovelRichContentBlock.CodeBlock -> {
            val codeShape = RoundedCornerShape(8.dp)
            val codeSurface = if (isEInkMode) Color.Transparent else textColor.copy(alpha = 0.06f)
            val codeBorder = textColor.copy(alpha = if (isEInkMode) 0.45f else 0.16f)
            val codeFontSizeSp = (readerSettings.fontSize * 0.86f).coerceAtLeast(11f).sp
            val codeLineHeightSp = (readerSettings.fontSize * 0.86f * 1.38f).coerceAtLeast(15f).sp
            var codeCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
            val codeTapModifier = if (onPlainTap != null) {
                Modifier
                    .onGloballyPositioned { codeCoords = it }
                    .pointerInput(onPlainTap) {
                        detectTapGestures(
                            onTap = { offset ->
                                val coords = codeCoords
                                val rootOffset = if (coords != null && coords.isAttached) {
                                    coords.localToRoot(offset)
                                } else {
                                    offset
                                }
                                onPlainTap(
                                    rootOffset.x,
                                    rootOffset.y,
                                    rootView.width.toFloat().coerceAtLeast(size.width.toFloat()).coerceAtLeast(1f),
                                    rootView.height.toFloat().coerceAtLeast(size.height.toFloat()).coerceAtLeast(1f),
                                )
                            },
                        )
                    }
            } else {
                Modifier
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        top = if (index == 0) statusBarTopPadding else 2.dp,
                        bottom = if (index == lastIndex) 0.dp else paragraphSpacing + 2.dp,
                    )
                    .clip(codeShape)
                    .background(codeSurface)
                    .border(width = 1.dp, color = codeBorder, shape = codeShape)
                    .then(codeTapModifier)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                if (!block.language.isNullOrBlank()) {
                    Text(
                        text = block.language.uppercase(Locale.US),
                        color = textColor.copy(alpha = 0.60f),
                        style = TextStyle(
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        modifier = Modifier.padding(bottom = 6.dp),
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                ) {
                    Text(
                        text = block.code,
                        color = textColor.copy(alpha = 0.94f),
                        style = TextStyle(
                            fontSize = codeFontSizeSp,
                            lineHeight = codeLineHeightSp,
                            fontFamily = FontFamily.Monospace,
                        ),
                        softWrap = false,
                    )
                }
            }
        }
        is NovelRichContentBlock.Table -> {
            val columnCount = block.rows.maxOfOrNull { it.cells.size }?.coerceAtLeast(1) ?: 1
            val useHorizontalScroll = columnCount >= 4
            val colWidthsDp = if (useHorizontalScroll) {
                resolveRichTableColumnWidthsDp(
                    rows = block.rows,
                    columnCount = columnCount,
                    fontSizeSp = readerSettings.fontSize,
                )
            } else {
                emptyList()
            }
            val totalScrollTableWidthDp = if (useHorizontalScroll) colWidthsDp.sum().dp else 0.dp
            val tableShape = RoundedCornerShape(8.dp)
            val borderColor = textColor.copy(alpha = if (isEInkMode) 0.50f else 0.22f)
            val dividerColor = textColor.copy(alpha = if (isEInkMode) 0.32f else 0.14f)
            val headerTint = if (isEInkMode) textColor.copy(alpha = 0.06f) else textColor.copy(alpha = 0.085f)
            val zebraTint = if (isEInkMode) Color.Transparent else textColor.copy(alpha = 0.03f)
            val cellFontSizeSp = (readerSettings.fontSize * 0.90f).coerceAtLeast(12f).sp
            val cellLineHeightSp = (readerSettings.fontSize * 0.90f * 1.35f).coerceAtLeast(16f).sp
            val fontFamily = textTypeface?.let(::FontFamily) ?: FontFamily.Default
            var tableCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
            val tableTapModifier = if (onPlainTap != null) {
                Modifier
                    .onGloballyPositioned { tableCoords = it }
                    .pointerInput(onPlainTap) {
                        detectTapGestures(
                            onTap = { offset ->
                                val coords = tableCoords
                                val rootOffset = if (coords != null && coords.isAttached) {
                                    coords.localToRoot(offset)
                                } else {
                                    offset
                                }
                                onPlainTap(
                                    rootOffset.x,
                                    rootOffset.y,
                                    rootView.width.toFloat().coerceAtLeast(size.width.toFloat()).coerceAtLeast(1f),
                                    rootView.height.toFloat().coerceAtLeast(size.height.toFloat()).coerceAtLeast(1f),
                                )
                            },
                        )
                    }
            } else {
                Modifier
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        top = if (index == 0) statusBarTopPadding else 2.dp,
                        bottom = if (index == lastIndex) 0.dp else paragraphSpacing + 2.dp,
                    )
                    .then(tableTapModifier),
            ) {
                if (!block.caption.isNullOrBlank()) {
                    Text(
                        text = block.caption,
                        color = textColor.copy(alpha = 0.78f),
                        style = TextStyle(
                            fontSize = cellFontSizeSp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = fontFamily,
                            textAlign = TextAlign.Center,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 6.dp),
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(tableShape)
                        .border(width = 1.dp, color = borderColor, shape = tableShape)
                        .then(if (useHorizontalScroll) Modifier.horizontalScroll(rememberScrollState()) else Modifier),
                ) {
                    val tableWidthModifier = if (useHorizontalScroll) {
                        Modifier.width(totalScrollTableWidthDp)
                    } else {
                        Modifier.fillMaxWidth()
                    }
                    Column(modifier = tableWidthModifier) {
                        block.rows.forEachIndexed { rowIndex, row ->
                            val rowBackground = when {
                                row.isHeaderRow -> headerTint
                                rowIndex % 2 == 1 -> zebraTint
                                else -> Color.Transparent
                            }
                            if (rowIndex > 0) {
                                Box(
                                    modifier = tableWidthModifier
                                        .height(1.dp)
                                        .background(dividerColor),
                                )
                            }
                            Row(
                                modifier = tableWidthModifier.background(rowBackground),
                                verticalAlignment = Alignment.Top,
                            ) {
                                for (colIndex in 0 until columnCount) {
                                    val cell = row.cells.getOrNull(colIndex)
                                    val cellText = if (cell != null && cell.segments.isNotEmpty()) {
                                        buildNovelRichAnnotatedString(
                                            segments = cell.segments,
                                            readerTextColor = textColor,
                                            readerBackgroundColor = backgroundColor,
                                            isEInkMode = isEInkMode,
                                        )
                                    } else {
                                        AnnotatedString("")
                                    }
                                    val composeAlign = when (cell?.textAlign) {
                                        NovelRichBlockTextAlign.CENTER -> TextAlign.Center
                                        NovelRichBlockTextAlign.RIGHT -> TextAlign.End
                                        NovelRichBlockTextAlign.JUSTIFY -> TextAlign.Justify
                                        NovelRichBlockTextAlign.LEFT, null -> TextAlign.Start
                                    }
                                    val cellModifier = if (useHorizontalScroll) {
                                        Modifier
                                            .width(colWidthsDp[colIndex].dp)
                                            .padding(horizontal = 10.dp, vertical = 8.dp)
                                    } else {
                                        Modifier
                                            .weight(1f)
                                            .padding(horizontal = 10.dp, vertical = 8.dp)
                                    }
                                    Text(
                                        text = cellText,
                                        color = textColor.copy(alpha = if (cell?.isHeader == true) 0.98f else 0.92f),
                                        style = TextStyle(
                                            fontSize = cellFontSizeSp,
                                            lineHeight = cellLineHeightSp,
                                            fontFamily = fontFamily,
                                            fontWeight = if (cell?.isHeader == true || row.isHeaderRow) {
                                                FontWeight.SemiBold
                                            } else {
                                                FontWeight.Normal
                                            },
                                            textAlign = composeAlign,
                                        ),
                                        modifier = cellModifier,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        is NovelRichContentBlock.HorizontalRule -> {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        top = if (index == 0) statusBarTopPadding else 4.dp,
                        bottom = if (index == lastIndex) 4.dp else paragraphSpacing + 4.dp,
                    )
                    .height(1.dp)
                    .background(textColor.copy(alpha = 0.22f)),
            )
        }
        is NovelRichContentBlock.Image -> {
            val referer = LocalNovelReaderReferer.current
            val imageModel = resolveChapterImageModel(block.url, referer) ?: block.url
            var intrinsicWidthPx by remember(block.url) { mutableStateOf<Int?>(null) }
            val cappedWidthDp = resolveRichImageMaxWidthDp(
                declaredWidthPx = block.widthPx,
                intrinsicWidthPx = intrinsicWidthPx,
            )
            val imageGestureModifier = if (onImageClick != null || onImageLongClick != null) {
                Modifier.pointerInput(block.url, onImageClick, onImageLongClick) {
                    detectTapGestures(
                        onTap = { onImageClick?.invoke(block.url) },
                        onLongPress = { onImageLongClick?.invoke(block.url) },
                    )
                }
            } else {
                Modifier
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        top = if (index == 0) statusBarTopPadding else 0.dp,
                        bottom = if (index == lastIndex) 0.dp else paragraphSpacing,
                    ),
            ) {
                AsyncImage(
                    model = imageModel,
                    contentDescription = block.alt,
                    contentScale = if (cappedWidthDp != null) ContentScale.Fit else ContentScale.FillWidth,
                    onSuccess = { state ->
                        val w = state.painter.intrinsicSize.width
                        if (w.isFinite() && w > 0f) {
                            intrinsicWidthPx = w.roundToInt()
                        }
                    },
                    modifier = if (cappedWidthDp != null) {
                        Modifier
                            .widthIn(max = cappedWidthDp.dp)
                            .then(imageGestureModifier)
                    } else {
                        Modifier
                            .fillMaxWidth()
                            .then(imageGestureModifier)
                    },
                )
                if (block.caption.isNotEmpty()) {
                    val captionText = buildNovelRichAnnotatedString(
                        segments = block.caption,
                        readerTextColor = textColor,
                        readerBackgroundColor = backgroundColor,
                        isEInkMode = isEInkMode,
                    )
                    Text(
                        text = captionText,
                        color = textColor.copy(alpha = 0.74f),
                        style = TextStyle(
                            fontSize = (readerSettings.fontSize * 0.86f).coerceAtLeast(12f).sp,
                            lineHeight = (readerSettings.fontSize * 0.86f * 1.35f).coerceAtLeast(16f).sp,
                            fontStyle = FontStyle.Italic,
                            fontFamily = textTypeface?.let(::FontFamily) ?: FontFamily.Default,
                            textAlign = TextAlign.Center,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp, start = 12.dp, end = 12.dp),
                    )
                }
            }
        }
    }
}
