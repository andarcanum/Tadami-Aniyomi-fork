package eu.kanade.tachiyomi.data.book.novel

import eu.kanade.tachiyomi.ui.reader.novel.NovelRichBlockTextAlign
import eu.kanade.tachiyomi.ui.reader.novel.NovelRichContentBlock
import eu.kanade.tachiyomi.ui.reader.novel.NovelRichListKind
import eu.kanade.tachiyomi.ui.reader.novel.NovelRichTextSegment
import eu.kanade.tachiyomi.ui.reader.novel.parseNovelRichBlockElement
import eu.kanade.tachiyomi.ui.reader.novel.parseRichImagePixelDimension
import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import org.jsoup.nodes.Node
import org.jsoup.nodes.TextNode
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Compiles an already normalized book section into pre-parsed native blocks.
 *
 * The input is the exact `<section class="nb-chapter">` HTML that [NovelBookChapterNormalizer]
 * produced and that is stored in `book.body.html`. Compiling from the normalized HTML instead of
 * from the raw chapter HTML is what makes the two representations impossible to drift apart:
 *
 * - offsets are read from `data-o` / `data-l`, they are not recomputed, so the native blocks live in
 *   the same offset domain as the HTML body, the index and every saved reading position;
 * - the chapter heading the normalizer bakes in is kept as a block flagged [isChapterHeading], never
 *   dropped, because dropping it would shift every following offset;
 * - a book that was already built can be migrated offline from its own body file, with no need to
 *   re-download a single chapter.
 */
object NovelBookNativeCompiler {

    /** Compiles one normalized section. Returns an empty list when the section has no blocks. */
    fun compileSection(
        sectionHtml: String,
        chapterId: Long,
        imageReferer: String? = null,
    ): List<NovelBookNativeBlock> {
        if (sectionHtml.isBlank()) return emptyList()
        val document = Jsoup.parseBodyFragment(sectionHtml)
        document.outputSettings().prettyPrint(false)
        val sections = document.body().select("section.${NovelBookChapterNormalizer.CHAPTER_CLASS}")
        val roots = if (sections.isNotEmpty()) sections else listOf(document.body())
        val blocks = mutableListOf<NovelBookNativeBlock>()
        roots.forEach { root ->
            val resolvedChapterId = root
                .attr(NovelBookChapterNormalizer.CHAPTER_ID_ATTR)
                .toLongOrNull()
                ?: chapterId
            root.children().forEach { child ->
                blocks += compileBlocks(child, resolvedChapterId, imageReferer)
            }
        }
        return blocks
    }

    private fun compileBlocks(
        element: Element,
        chapterId: Long,
        imageReferer: String?,
    ): List<NovelBookNativeBlock> {
        val charStart = element.attr(NovelBookChapterNormalizer.OFFSET_ATTR).toIntOrNull() ?: return emptyList()
        val charLength = element.attr(NovelBookChapterNormalizer.LENGTH_ATTR).toIntOrNull()
            ?: element.text().length.coerceAtLeast(1)
        val tag = element.tagName().lowercase(Locale.US)
        if (
            tag == "ul" ||
            tag == "ol" ||
            tag == "dl" ||
            tag == "blockquote" ||
            tag == "figure" ||
            tag == "aside" ||
            tag == "pre" ||
            tag == "table"
        ) {
            val richBlocks = parseNovelRichBlockElement(element)
            if (richBlocks.isNotEmpty()) {
                return mapRichBlocksToNativeBlocks(
                    richBlocks = richBlocks,
                    chapterId = chapterId,
                    parentCharStart = charStart,
                    parentCharLength = charLength.coerceAtLeast(1),
                    imageReferer = imageReferer,
                )
            }
        }
        return listOfNotNull(compileSingleBlock(element, chapterId, charStart, charLength, imageReferer))
    }

    private fun mapRichBlocksToNativeBlocks(
        richBlocks: List<NovelRichContentBlock>,
        chapterId: Long,
        parentCharStart: Int,
        parentCharLength: Int,
        imageReferer: String?,
    ): List<NovelBookNativeBlock> {
        val weights = richBlocks.map { block ->
            when (block) {
                is NovelRichContentBlock.Paragraph -> block.segments.sumOf { it.text.length }.coerceAtLeast(1)
                is NovelRichContentBlock.Heading -> block.segments.sumOf { it.text.length }.coerceAtLeast(1)
                is NovelRichContentBlock.BlockQuote -> block.segments.sumOf { it.text.length }.coerceAtLeast(1)
                is NovelRichContentBlock.ListItem -> block.segments.sumOf { it.text.length }.coerceAtLeast(1)
                is NovelRichContentBlock.Callout -> block.segments.sumOf { it.text.length }.coerceAtLeast(1)
                is NovelRichContentBlock.CodeBlock -> block.code.length.coerceAtLeast(1)
                is NovelRichContentBlock.Table -> block.rows.sumOf { row ->
                    row.cells.sumOf { cell -> cell.segments.sumOf { it.text.length } }
                }.coerceAtLeast(1)
                is NovelRichContentBlock.HorizontalRule,
                is NovelRichContentBlock.Image,
                -> 1
            }
        }
        val canPartitionContiguously = parentCharLength >= richBlocks.size
        val totalWeight = weights.sum().coerceAtLeast(1)
        var cursor = parentCharStart
        var consumedWeight = 0

        return richBlocks.mapIndexed { index, block ->
            val remainingBlocks = richBlocks.size - index - 1
            val blockCharStart: Int
            val blockCharLength: Int
            if (!canPartitionContiguously) {
                blockCharStart = parentCharStart
                blockCharLength = parentCharLength
            } else if (remainingBlocks == 0) {
                blockCharStart = cursor
                blockCharLength = (parentCharStart + parentCharLength - cursor).coerceAtLeast(1)
            } else {
                consumedWeight += weights[index]
                val targetEnd =
                    parentCharStart +
                        ((consumedWeight.toDouble() / totalWeight.toDouble()) * parentCharLength).roundToInt()
                val maxEnd = parentCharStart + parentCharLength - remainingBlocks
                val clampedEnd = targetEnd.coerceIn(cursor + 1, maxEnd)
                blockCharStart = cursor
                blockCharLength = (clampedEnd - cursor).coerceAtLeast(1)
                cursor = clampedEnd
            }
            block.toNativeBlock(
                chapterId = chapterId,
                charStart = blockCharStart,
                charLength = blockCharLength,
                imageReferer = imageReferer,
            )
        }
    }

    private fun NovelRichContentBlock.toNativeBlock(
        chapterId: Long,
        charStart: Int,
        charLength: Int,
        imageReferer: String?,
    ): NovelBookNativeBlock = when (this) {
        is NovelRichContentBlock.Paragraph -> NovelBookNativeBlock(
            chapterId = chapterId,
            charStart = charStart,
            charLength = charLength,
            kind = NovelBookNativeBlockKind.PARAGRAPH,
            align = textAlign.toNativeAlign(),
            indentEm = firstLineIndentEm,
            segments = segments.map { it.toNativeSegment() },
        )
        is NovelRichContentBlock.Heading -> NovelBookNativeBlock(
            chapterId = chapterId,
            charStart = charStart,
            charLength = charLength,
            kind = NovelBookNativeBlockKind.HEADING,
            level = level.coerceIn(1, 6),
            align = textAlign.toNativeAlign(),
            isChapterHeading = isBookChapterHeading,
            segments = segments.map { it.toNativeSegment() },
        )
        is NovelRichContentBlock.BlockQuote -> NovelBookNativeBlock(
            chapterId = chapterId,
            charStart = charStart,
            charLength = charLength,
            kind = NovelBookNativeBlockKind.QUOTE,
            align = textAlign.toNativeAlign(),
            depth = depth.coerceAtLeast(1),
            segments = segments.map { it.toNativeSegment() },
        )
        is NovelRichContentBlock.ListItem -> NovelBookNativeBlock(
            chapterId = chapterId,
            charStart = charStart,
            charLength = charLength,
            kind = NovelBookNativeBlockKind.LIST_ITEM,
            align = textAlign.toNativeAlign(),
            listKind = kind.toNativeListKind(),
            listMarker = marker,
            depth = depth.coerceAtLeast(0),
            segments = segments.map { it.toNativeSegment() },
        )
        is NovelRichContentBlock.Callout -> NovelBookNativeBlock(
            chapterId = chapterId,
            charStart = charStart,
            charLength = charLength,
            kind = NovelBookNativeBlockKind.CALLOUT,
            align = textAlign.toNativeAlign(),
            calloutTitle = title,
            borderColor = borderColorCss,
            backgroundColor = backgroundColorCss,
            segments = segments.map { it.toNativeSegment() },
        )
        is NovelRichContentBlock.CodeBlock -> NovelBookNativeBlock(
            chapterId = chapterId,
            charStart = charStart,
            charLength = charLength,
            kind = NovelBookNativeBlockKind.CODE_BLOCK,
            codeLanguage = language,
            segments = listOf(NovelBookNativeSegment(t = code, m = true)),
        )
        is NovelRichContentBlock.Table -> NovelBookNativeBlock(
            chapterId = chapterId,
            charStart = charStart,
            charLength = charLength,
            kind = NovelBookNativeBlockKind.TABLE,
            tableCaption = caption,
            tableRows = rows.map { row ->
                NovelBookNativeTableRow(
                    cells = row.cells.map { cell ->
                        NovelBookNativeTableCell(
                            segments = cell.segments.map { it.toNativeSegment() },
                            header = cell.isHeader,
                            align = cell.textAlign.toNativeAlign(),
                        )
                    },
                    header = row.isHeaderRow,
                )
            },
        )
        is NovelRichContentBlock.HorizontalRule -> NovelBookNativeBlock(
            chapterId = chapterId,
            charStart = charStart,
            charLength = charLength,
            kind = NovelBookNativeBlockKind.RULE,
        )
        is NovelRichContentBlock.Image -> NovelBookNativeBlock(
            chapterId = chapterId,
            charStart = charStart,
            charLength = charLength,
            kind = NovelBookNativeBlockKind.IMAGE,
            imageUrl = url,
            imageAlt = alt,
            referer = imageReferer?.takeIf { !url.startsWith("file://") },
            captionSegments = caption.map { it.toNativeSegment() },
            imageWidthPx = widthPx,
            imageHeightPx = heightPx,
        )
    }

    private fun NovelRichTextSegment.toNativeSegment(): NovelBookNativeSegment = NovelBookNativeSegment(
        t = text,
        b = style.bold,
        i = style.italic,
        u = style.underline,
        s = style.strikeThrough,
        m = style.monospace,
        sup = style.superscript,
        sub = style.subscript,
        sm = style.small,
        mk = style.mark,
        color = style.colorCss,
        background = style.backgroundColorCss,
        href = linkUrl,
    )

    private fun NovelRichBlockTextAlign?.toNativeAlign(): NovelBookNativeAlign? = when (this) {
        null -> null
        NovelRichBlockTextAlign.LEFT -> NovelBookNativeAlign.LEFT
        NovelRichBlockTextAlign.CENTER -> NovelBookNativeAlign.CENTER
        NovelRichBlockTextAlign.JUSTIFY -> NovelBookNativeAlign.JUSTIFY
        NovelRichBlockTextAlign.RIGHT -> NovelBookNativeAlign.RIGHT
    }

    private fun NovelRichListKind.toNativeListKind(): NovelBookNativeListKind = when (this) {
        NovelRichListKind.UNORDERED -> NovelBookNativeListKind.UNORDERED
        NovelRichListKind.ORDERED -> NovelBookNativeListKind.ORDERED
        NovelRichListKind.DEFINITION_TERM -> NovelBookNativeListKind.DEFINITION_TERM
        NovelRichListKind.DEFINITION_DESCRIPTION -> NovelBookNativeListKind.DEFINITION_DESCRIPTION
    }

    private fun compileSingleBlock(
        element: Element,
        chapterId: Long,
        charStart: Int,
        charLength: Int,
        imageReferer: String?,
    ): NovelBookNativeBlock? {
        val tag = element.tagName().lowercase(Locale.US)
        val inlineStyle = element.attr("style")
        val align = parseAlign(inlineStyle)
        val isChapterHeading = element.hasClass(NovelBookChapterNormalizer.TITLE_CLASS)

        val imageElement = resolveImageElement(element)
        if (imageElement != null) {
            val url = resolveImageUrl(imageElement) ?: return null
            val widthPx = parseRichImagePixelDimension(imageElement, "width")
                ?: parseRichImagePixelDimension(element, "width")
            val heightPx = parseRichImagePixelDimension(imageElement, "height")
                ?: parseRichImagePixelDimension(element, "height")
            return NovelBookNativeBlock(
                chapterId = chapterId,
                charStart = charStart,
                charLength = charLength,
                kind = NovelBookNativeBlockKind.IMAGE,
                align = align,
                imageUrl = url,
                imageAlt = imageElement.attr("alt").trim().ifBlank { null },
                referer = imageReferer?.takeIf { !url.startsWith("file://") },
                imageWidthPx = widthPx,
                imageHeightPx = heightPx,
            )
        }

        if (tag == "hr") {
            return NovelBookNativeBlock(
                chapterId = chapterId,
                charStart = charStart,
                charLength = charLength,
                kind = NovelBookNativeBlockKind.RULE,
            )
        }

        val segments = collectSegments(element)
        if (segments.isEmpty()) return null

        val headingLevel = when {
            tag.length == 2 && tag[0] == 'h' && tag[1].isDigit() -> tag[1].digitToInt()
            else -> 0
        }
        val kind = when {
            headingLevel in 1..6 -> NovelBookNativeBlockKind.HEADING
            tag == "blockquote" -> NovelBookNativeBlockKind.QUOTE
            else -> NovelBookNativeBlockKind.PARAGRAPH
        }

        return NovelBookNativeBlock(
            chapterId = chapterId,
            charStart = charStart,
            charLength = charLength,
            kind = kind,
            level = if (kind == NovelBookNativeBlockKind.HEADING) headingLevel else 0,
            align = align,
            indentEm = if (kind == NovelBookNativeBlockKind.PARAGRAPH) parseIndentEm(inlineStyle) else null,
            isChapterHeading = isChapterHeading,
            segments = segments,
        )
    }

    private fun resolveImageElement(element: Element): Element? {
        val tag = element.tagName().lowercase(Locale.US)
        if (tag == "img") return element
        val image = element.selectFirst("img") ?: return null
        // A paragraph that mixes text and an image keeps its text; only image-only blocks become
        // image blocks, which is what the WebView renderer shows too.
        return if (element.text().isBlank()) image else null
    }

    private fun resolveImageUrl(element: Element): String? {
        listOf("src", "data-src", "data-original", "data-lazy-src", "data-url")
            .asSequence()
            .map { element.attr(it).trim() }
            .firstOrNull { it.isNotBlank() }
            ?.let { return it }
        val srcSet = element.attr("srcset").ifBlank { element.attr("data-srcset") }.trim()
        if (srcSet.isBlank()) return null
        return srcSet.split(',').firstOrNull()?.trim()?.substringBefore(' ')?.takeIf { it.isNotBlank() }
    }

    private fun collectSegments(element: Element): List<NovelBookNativeSegment> {
        val out = mutableListOf<NovelBookNativeSegment>()
        element.childNodes().forEach { node ->
            walkInline(node, NovelBookNativeSegment(t = ""), null, out)
        }
        return mergeAdjacent(out).filter { it.t.isNotEmpty() }
    }

    private fun walkInline(
        node: Node,
        inherited: NovelBookNativeSegment,
        href: String?,
        out: MutableList<NovelBookNativeSegment>,
    ) {
        when (node) {
            is TextNode -> {
                val text = node.wholeText
                if (text.isEmpty()) return
                out += inherited.copy(t = text, href = href)
            }
            is Element -> {
                val tag = node.tagName().lowercase(Locale.US)
                if (tag == "br") {
                    out += inherited.copy(t = "\n", href = href)
                    return
                }
                if (tag == "img" || tag == "picture" || tag == "source") return
                if (tag == "rp") return
                if (tag == "rt") {
                    val rtText = node.text().trim()
                    if (rtText.isNotEmpty()) {
                        val wrapped = if (rtText.startsWith("(") || rtText.startsWith("\uFF08")) {
                            rtText
                        } else {
                            "($rtText)"
                        }
                        out += inherited.copy(t = wrapped, sm = true, href = href)
                    }
                    return
                }
                val styled = applyStyle(inherited, tag, node.attr("style"), node.attr("color"))
                val link = node.attr("href").trim().takeIf { tag == "a" && it.isNotBlank() } ?: href
                node.childNodes().forEach { child -> walkInline(child, styled, link, out) }
            }
            else -> Unit
        }
    }

    private fun applyStyle(
        base: NovelBookNativeSegment,
        tag: String,
        inlineStyle: String,
        colorAttr: String = "",
    ): NovelBookNativeSegment {
        var style = when (tag) {
            "b", "strong" -> base.copy(b = true)
            "i", "em" -> base.copy(i = true)
            "u", "ins" -> base.copy(u = true)
            "s", "strike", "del" -> base.copy(s = true)
            "code", "kbd", "samp", "tt", "var" -> base.copy(m = true)
            "sup" -> base.copy(sup = true, sub = false)
            "sub" -> base.copy(sub = true, sup = false)
            "small" -> base.copy(sm = true)
            "mark" -> base.copy(mk = true)
            "font" -> colorAttr.trim().takeIf { it.isNotBlank() }?.let { base.copy(color = it) } ?: base
            else -> base
        }
        if (inlineStyle.isBlank()) return style
        parseCssMap(inlineStyle).forEach { (key, value) ->
            when (key) {
                "color" -> style = style.copy(color = value)
                "background", "background-color" -> style = style.copy(background = value)
                "font-weight" -> when {
                    value == "bold" || (value.toIntOrNull() ?: 0) >= 600 -> style = style.copy(b = true)
                    value == "normal" || value.toIntOrNull()?.let { it < 500 } == true -> style = style.copy(b = false)
                }
                "font-style" -> when (value) {
                    "italic", "oblique" -> style = style.copy(i = true)
                    "normal" -> style = style.copy(i = false)
                }
                "font-family" -> if (
                    value.contains("mono") ||
                    value.contains("courier") ||
                    value.contains("consolas") ||
                    value.contains("menlo")
                ) {
                    style = style.copy(m = true)
                }
                "vertical-align" -> when (value) {
                    "super" -> style = style.copy(sup = true, sub = false)
                    "sub" -> style = style.copy(sub = true, sup = false)
                }
                "font-size" -> if (
                    value == "smaller" ||
                    value == "x-small" ||
                    value == "xx-small" ||
                    (value.endsWith("em") && (value.removeSuffix("em").trim().toFloatOrNull() ?: 1f) < 0.9f) ||
                    (value.endsWith("%") && (value.removeSuffix("%").trim().toFloatOrNull() ?: 100f) < 90f)
                ) {
                    style = style.copy(sm = true)
                }
                "text-decoration", "text-decoration-line" -> {
                    if (value == "none") {
                        style = style.copy(u = false, s = false)
                    } else {
                        if (value.contains("underline")) style = style.copy(u = true)
                        if (value.contains("line-through")) style = style.copy(s = true)
                    }
                }
            }
        }
        return style
    }

    private fun mergeAdjacent(
        segments: List<NovelBookNativeSegment>,
    ): List<NovelBookNativeSegment> {
        if (segments.isEmpty()) return emptyList()
        val merged = ArrayList<NovelBookNativeSegment>(segments.size)
        segments.forEach { segment ->
            val last = merged.lastOrNull()
            if (last != null && last.copy(t = "") == segment.copy(t = "")) {
                merged[merged.lastIndex] = last.copy(t = last.t + segment.t)
            } else {
                merged += segment
            }
        }
        return merged
    }

    private fun parseAlign(inlineStyle: String): NovelBookNativeAlign? {
        if (inlineStyle.isBlank()) return null
        return when (parseCssMap(inlineStyle)["text-align"]) {
            "left", "start" -> NovelBookNativeAlign.LEFT
            "center" -> NovelBookNativeAlign.CENTER
            "justify" -> NovelBookNativeAlign.JUSTIFY
            "right", "end" -> NovelBookNativeAlign.RIGHT
            else -> null
        }
    }

    private fun parseIndentEm(inlineStyle: String): Float? {
        if (inlineStyle.isBlank()) return null
        val raw = parseCssMap(inlineStyle)["text-indent"] ?: return null
        return when {
            raw.endsWith("em") -> raw.removeSuffix("em").trim().toFloatOrNull()
            raw.endsWith("rem") -> raw.removeSuffix("rem").trim().toFloatOrNull()
            raw.endsWith("px") -> raw.removeSuffix("px").trim().toFloatOrNull()?.div(16f)
            raw.endsWith("pt") -> raw.removeSuffix("pt").trim().toFloatOrNull()?.div(12f)
            raw.endsWith("%") -> raw.removeSuffix("%").trim().toFloatOrNull()?.div(100f)
            else -> null
        }
    }

    private fun parseCssMap(raw: String): Map<String, String> = raw.split(';')
        .mapNotNull { entry ->
            val index = entry.indexOf(':')
            if (index <= 0) return@mapNotNull null
            val key = entry.substring(0, index).trim().lowercase(Locale.US)
            val value = entry.substring(index + 1).trim().lowercase(Locale.US)
            if (key.isBlank() || value.isBlank()) null else key to value
        }
        .toMap()
}
