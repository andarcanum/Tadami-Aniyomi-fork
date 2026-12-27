package eu.kanade.tachiyomi.ui.reader.novel

import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import org.jsoup.nodes.Node
import org.jsoup.nodes.TextNode
import java.util.Locale

internal fun parseNovelRichContent(rawHtml: String): NovelRichContentParseResult {
    val doc = Jsoup.parse(rawHtml)
    val body = doc.body()
    val unsupported = detectUnsupportedRichFeatures(doc)
    val context = parseBlockStyleContext(doc)
    val blocks = mutableListOf<NovelRichContentBlock>()

    // Walk elements and loose text together; separate passes reorder mixed HTML and can
    // parse a text-only body twice through the document-wrapper fallback.
    val pendingInline = mutableListOf<NovelRichTextSegment>()
    fun flushInline() {
        val segments = trimTrailingFormattingWhitespaceFromSegments(mergeAdjacentRichSegments(pendingInline))
        if (hasRenderableParagraphContent(segments)) {
            blocks += NovelRichContentBlock.Paragraph(segments)
        }
        pendingInline.clear()
    }
    body.childNodes().forEach { node ->
        when (node) {
            is TextNode -> parseInlineNode(node, NovelRichTextStyle(), null, pendingInline, context)
            is Element -> {
                val tag = node.tagName().lowercase(Locale.US)
                if (tag in richInlineTextTags || tag == "br") {
                    parseInlineNode(node, NovelRichTextStyle(), null, pendingInline, context)
                } else {
                    flushInline()
                    blocks += parseBlockElement(node, context)
                }
            }
        }
    }
    flushInline()

    if (blocks.isEmpty()) {
        val segments = parseInlineSegments(body, context)
        if (segments.isNotEmpty()) {
            blocks += NovelRichContentBlock.Paragraph(segments)
        }
    }

    return NovelRichContentParseResult(
        blocks = blocks,
        unsupportedFeaturesDetected = unsupported,
    )
}

/**
 * Writes the block address of [chapterId] into [rawHtml] and returns the annotated body markup.
 *
 * Every top-level element that produces at least one block gets `data-an-b="<chapterId>:<index>"`,
 * where the index is the position of its first block in the chapter's block stream - the very number
 * the TTS model reports as `sourceBlockIndex`. An element that expands into several blocks is
 * therefore addressed by the index of its first one, and the anchors stay dense and monotonic.
 *
 * The blocks are parsed here only to count them; the result is discarded. That costs one parse per
 * section, paid once because the annotated markup is what the section cache stores.
 */
internal fun annotateNovelBlockAnchors(rawHtml: String, chapterId: Long): String {
    if (rawHtml.isBlank() || chapterId == BookLocator.NO_CHAPTER_ID) return rawHtml
    return runCatching {
        val document = Jsoup.parseBodyFragment(rawHtml)
        document.outputSettings().prettyPrint(false)
        val context = parseBlockStyleContext(document)
        var blockIndex = 0
        blockAnchorRoots(document.body()).forEach { element ->
            val produced = parseBlockElement(element, context).size
            if (produced > 0) {
                element.attr(
                    NovelBlockAnchor.DOM_ATTRIBUTE,
                    NovelBlockAnchor(chapterId = chapterId, blockIndex = blockIndex).domId,
                )
                blockIndex += produced
            }
        }
        document.body().html()
    }.getOrElse { rawHtml }
}

/**
 * The elements that carry one anchor each.
 *
 * A compiled artifact wraps the whole chapter in a single `section.nb-chapter`; annotating that
 * wrapper would give the entire chapter one anchor and make follow-along jump to the chapter start
 * for every paragraph. A lone container is therefore unwrapped until the real blocks are reached.
 */
private fun blockAnchorRoots(body: Element): List<Element> {
    var current: Element = body
    repeat(BLOCK_ANCHOR_MAX_UNWRAP) {
        val children = current.children()
        val single = children.singleOrNull() ?: return current.children()
        if (single.tagName().lowercase(Locale.US) !in richContainerBlockTags) return current.children()
        current = single
    }
    return current.children()
}

/** How deep a lone wrapper is unwrapped before its children are treated as the blocks. */
private const val BLOCK_ANCHOR_MAX_UNWRAP = 3

internal fun parseNovelRichBlockElement(element: Element): List<NovelRichContentBlock> {
    return parseBlockElement(
        element = element,
        context = NovelRichParseContext(selectors = emptyList()),
    )
}

private fun parseBlockElement(
    element: Element,
    context: NovelRichParseContext,
    listDepth: Int = 0,
    quoteDepth: Int = 0,
): List<NovelRichContentBlock> {
    // A book section carries the chapter address of its blocks in the markup itself (see
    // annotateNovelBlockAnchors). Reading it back here - on any level, not just on the top level -
    // is what lets the native renderer answer "which block is the voice reading" without searching
    // for the spoken text. An element that expands into several blocks is addressed by the index of
    // its first one, so later blocks shift by their offset.
    val anchor = NovelBlockAnchor.parse(element.attr(NovelBlockAnchor.DOM_ATTRIBUTE))
    val charStart = element.attr("data-o").toIntOrNull()
    val charLength = element.attr("data-l").toIntOrNull()
    val bookRange = if (charStart != null && charLength != null && charStart >= 0 && charLength > 0) {
        NovelBookSourceRange(charStart, charLength)
    } else {
        null
    }
    val isTitle = element.hasClass("nb-title")
    val tag = element.tagName().lowercase(Locale.US)
    val parsed = when (tag) {
        "p", "div", "article", "section", "main", "aside" -> {
            parseParagraphLikeOrContainerBlocks(element, tag, context, listDepth, quoteDepth)
        }
        "script", "style", "head", "meta", "link", "noscript" -> emptyList()
        "h1", "h2", "h3", "h4", "h5", "h6" -> {
            val headingStyle = resolveElementInlineStyle(element, NovelRichTextStyle(), context)
            val segments = parseInlineSegments(element, context, headingStyle)
            if (segments.isEmpty()) {
                emptyList()
            } else {
                val level = tag.removePrefix("h").toIntOrNull()?.coerceIn(1, 6) ?: 1
                listOf(
                    NovelRichContentBlock.Heading(
                        level = level,
                        segments = segments,
                        textAlign = parseBlockTextAlign(element.attr("style")),
                        isBookChapterHeading = isTitle,
                    ),
                )
            }
        }
        "blockquote" -> {
            parseBlockQuoteBlocks(
                element = element,
                context = context,
                listDepth = listDepth,
                quoteDepth = (quoteDepth + 1).coerceAtMost(MAX_QUOTE_DEPTH),
            )
        }
        "ul" -> {
            parseListContainerBlocks(
                element = element,
                context = context,
                kind = NovelRichListKind.UNORDERED,
                listDepth = listDepth,
                quoteDepth = quoteDepth,
            )
        }
        "ol" -> {
            parseListContainerBlocks(
                element = element,
                context = context,
                kind = NovelRichListKind.ORDERED,
                listDepth = listDepth,
                quoteDepth = quoteDepth,
            )
        }
        "dl" -> {
            parseDefinitionListBlocks(
                element = element,
                context = context,
                listDepth = listDepth,
                quoteDepth = quoteDepth,
            )
        }
        "li" -> {
            val clampedDepth = listDepth.coerceAtMost(MAX_LIST_DEPTH)
            parseListItemElement(
                element = element,
                context = context,
                kind = NovelRichListKind.UNORDERED,
                listDepth = clampedDepth,
                itemMarker = formatUnorderedListMarker(element, clampedDepth, parentListStyle = null),
                quoteDepth = quoteDepth,
            )
        }
        "dt" -> {
            parseListItemElement(
                element = element,
                context = context,
                kind = NovelRichListKind.DEFINITION_TERM,
                listDepth = listDepth.coerceAtMost(MAX_LIST_DEPTH),
                itemMarker = null,
                quoteDepth = quoteDepth,
            )
        }
        "dd" -> {
            parseListItemElement(
                element = element,
                context = context,
                kind = NovelRichListKind.DEFINITION_DESCRIPTION,
                listDepth = (listDepth + 1).coerceAtMost(MAX_LIST_DEPTH),
                itemMarker = null,
                quoteDepth = quoteDepth,
            )
        }
        "figure" -> parseFigureBlocks(element, context, listDepth, quoteDepth)
        "table" -> parseTableBlocks(element, context)
        "hr" -> listOf(NovelRichContentBlock.HorizontalRule())
        "pre" -> parsePreOrCodeBlocks(element)
        "img", "picture", "source" -> {
            parseImageBlockFromElement(element)?.let(::listOf).orEmpty()
        }
        else -> {
            // Try block-like descendants first (e.g. body/html wrappers), else flatten text.
            val childBlocks = element.children().flatMap {
                parseBlockElement(it, context, listDepth = listDepth, quoteDepth = quoteDepth)
            }
            if (childBlocks.isNotEmpty()) {
                childBlocks
            } else {
                val elementStyle = resolveElementInlineStyle(element, NovelRichTextStyle(), context)
                val segments = parseInlineSegments(element, context, elementStyle)
                if (segments.isEmpty()) emptyList() else listOf(NovelRichContentBlock.Paragraph(segments))
            }
        }
    }
    val withRange = if (bookRange == null) {
        parsed
    } else {
        parsed.map { block ->
            if (block.bookRange == null) block.withBookRange(bookRange) else block
        }
    }
    val withHeadingFlag = if (!isTitle) {
        withRange
    } else {
        withRange.map { block ->
            if (block is NovelRichContentBlock.Heading && !block.isBookChapterHeading) {
                block.copy(isBookChapterHeading = true)
            } else {
                block
            }
        }
    }
    return if (anchor == null) {
        withHeadingFlag
    } else {
        withHeadingFlag.mapIndexed { offset, block ->
            block.withAnchor(anchor.copy(blockIndex = anchor.blockIndex + offset))
        }
    }
}

private fun parseBlockQuoteBlocks(
    element: Element,
    context: NovelRichParseContext,
    listDepth: Int,
    quoteDepth: Int,
): List<NovelRichContentBlock> {
    val blocks = mutableListOf<NovelRichContentBlock>()
    val pendingSegments = mutableListOf<NovelRichTextSegment>()
    val quoteAlign = parseBlockTextAlign(element.attr("style"))
    val quoteInlineStyle = resolveElementInlineStyle(element, NovelRichTextStyle(), context)

    fun flushQuoteInline() {
        val normalized = normalizeRichBlockSegments(pendingSegments)
        if (normalized.isNotEmpty()) {
            blocks += NovelRichContentBlock.BlockQuote(
                segments = normalized,
                textAlign = quoteAlign,
                depth = quoteDepth,
            )
        }
        pendingSegments.clear()
    }

    element.childNodes().forEach { node ->
        when (node) {
            is TextNode -> parseInlineNode(node, quoteInlineStyle, null, pendingSegments, context)
            is Element -> {
                val childTag = node.tagName().lowercase(Locale.US)
                when {
                    childTag in richIgnoredTags -> Unit
                    childTag in richImageBlockTags -> {
                        flushQuoteInline()
                        parseImageBlockFromElement(node)?.let { blocks += it }
                    }
                    childTag == "blockquote" -> {
                        flushQuoteInline()
                        blocks += parseBlockQuoteBlocks(
                            element = node,
                            context = context,
                            listDepth = listDepth,
                            quoteDepth = (quoteDepth + 1).coerceAtMost(MAX_QUOTE_DEPTH),
                        )
                    }
                    childTag == "ul" || childTag == "ol" || childTag == "dl" ||
                        childTag == "table" || childTag == "figure" -> {
                        flushQuoteInline()
                        blocks += parseBlockElement(node, context, listDepth = listDepth, quoteDepth = quoteDepth)
                    }
                    childTag == "hr" -> {
                        flushQuoteInline()
                        blocks += NovelRichContentBlock.HorizontalRule()
                    }
                    childTag in richHeadingTags -> {
                        flushQuoteInline()
                        blocks += parseBlockElement(node, context, listDepth = listDepth, quoteDepth = quoteDepth)
                    }
                    childTag == "pre" -> {
                        flushQuoteInline()
                        blocks += parsePreBlocks(node).map { paragraph ->
                            NovelRichContentBlock.BlockQuote(
                                segments = paragraph.segments,
                                textAlign = paragraph.textAlign ?: quoteAlign,
                                depth = quoteDepth,
                            )
                        }
                    }
                    childTag in paragraphLikeStyleTags -> {
                        flushQuoteInline()
                        val childBlocks = parseParagraphLikeOrContainerBlocks(
                            element = node,
                            tag = childTag,
                            context = context,
                            listDepth = listDepth,
                            quoteDepth = quoteDepth,
                        )
                        blocks += childBlocks.map { block ->
                            if (block is NovelRichContentBlock.Paragraph) {
                                NovelRichContentBlock.BlockQuote(
                                    segments = block.segments,
                                    textAlign = block.textAlign ?: quoteAlign,
                                    depth = quoteDepth,
                                    anchor = block.anchor,
                                    bookRange = block.bookRange,
                                )
                            } else {
                                block
                            }
                        }
                    }
                    childTag !in richInlineTextTags && node.selectFirst(RICH_IMAGE_DESCENDANT_SELECTOR) != null -> {
                        flushQuoteInline()
                        blocks += parseBlockElement(node, context, listDepth = listDepth, quoteDepth = quoteDepth)
                    }
                    else -> parseInlineNode(node, quoteInlineStyle, null, pendingSegments, context)
                }
            }
        }
    }

    flushQuoteInline()
    return blocks
}

private fun parseListContainerBlocks(
    element: Element,
    context: NovelRichParseContext,
    kind: NovelRichListKind,
    listDepth: Int,
    quoteDepth: Int,
): List<NovelRichContentBlock> {
    val clampedDepth = listDepth.coerceAtMost(MAX_LIST_DEPTH)
    val parentListStyle = resolveListStyleType(element)
    val isReversed = kind == NovelRichListKind.ORDERED && element.hasAttr("reversed")
    val directItemCount = if (isReversed) {
        element.children().count { it.tagName().equals("li", ignoreCase = true) }
    } else {
        0
    }
    var counter = if (kind == NovelRichListKind.ORDERED) {
        element.attr("start").trim().toIntOrNull() ?: if (isReversed) directItemCount.coerceAtLeast(1) else 1
    } else {
        1
    }
    val step = if (isReversed) -1 else 1

    val blocks = mutableListOf<NovelRichContentBlock>()
    val pendingLooseInline = mutableListOf<NovelRichTextSegment>()

    fun flushLooseInline() {
        val normalized = normalizeRichBlockSegments(pendingLooseInline)
        if (normalized.isNotEmpty()) {
            blocks += NovelRichContentBlock.ListItem(
                segments = normalized,
                kind = kind,
                depth = clampedDepth,
                marker = null,
            )
        }
        pendingLooseInline.clear()
    }

    element.childNodes().forEach { node ->
        when (node) {
            is TextNode -> parseInlineNode(node, NovelRichTextStyle(), null, pendingLooseInline, context)
            is Element -> {
                val childTag = node.tagName().lowercase(Locale.US)
                when (childTag) {
                    "li" -> {
                        flushLooseInline()
                        val marker = if (kind == NovelRichListKind.ORDERED) {
                            val explicitValue = node.attr("value").trim().toIntOrNull()
                            if (explicitValue != null) {
                                counter = explicitValue
                            }
                            val formatted = formatOrderedListMarker(counter, node, parentListStyle)
                            counter += step
                            formatted
                        } else {
                            formatUnorderedListMarker(node, clampedDepth, parentListStyle)
                        }
                        blocks += parseListItemElement(
                            element = node,
                            context = context,
                            kind = kind,
                            listDepth = clampedDepth,
                            itemMarker = marker,
                            quoteDepth = quoteDepth,
                        )
                    }
                    "ul" -> {
                        flushLooseInline()
                        blocks += parseListContainerBlocks(
                            element = node,
                            context = context,
                            kind = NovelRichListKind.UNORDERED,
                            listDepth = (clampedDepth + 1).coerceAtMost(MAX_LIST_DEPTH),
                            quoteDepth = quoteDepth,
                        )
                    }
                    "ol" -> {
                        flushLooseInline()
                        blocks += parseListContainerBlocks(
                            element = node,
                            context = context,
                            kind = NovelRichListKind.ORDERED,
                            listDepth = (clampedDepth + 1).coerceAtMost(MAX_LIST_DEPTH),
                            quoteDepth = quoteDepth,
                        )
                    }
                    "dl" -> {
                        flushLooseInline()
                        blocks += parseDefinitionListBlocks(
                            element = node,
                            context = context,
                            listDepth = (clampedDepth + 1).coerceAtMost(MAX_LIST_DEPTH),
                            quoteDepth = quoteDepth,
                        )
                    }
                    in richIgnoredTags -> Unit
                    else -> {
                        if (childTag in richInlineTextTags || childTag == "br") {
                            parseInlineNode(node, NovelRichTextStyle(), null, pendingLooseInline, context)
                        } else {
                            flushLooseInline()
                            blocks += parseBlockElement(
                                element = node,
                                context = context,
                                listDepth = clampedDepth,
                                quoteDepth = quoteDepth,
                            )
                        }
                    }
                }
            }
        }
    }

    flushLooseInline()
    return blocks
}

private fun parseDefinitionListBlocks(
    element: Element,
    context: NovelRichParseContext,
    listDepth: Int,
    quoteDepth: Int,
): List<NovelRichContentBlock> {
    val clampedDepth = listDepth.coerceAtMost(MAX_LIST_DEPTH)
    val blocks = mutableListOf<NovelRichContentBlock>()
    element.children().forEach { child ->
        val childTag = child.tagName().lowercase(Locale.US)
        when (childTag) {
            "dt" -> {
                blocks += parseListItemElement(
                    element = child,
                    context = context,
                    kind = NovelRichListKind.DEFINITION_TERM,
                    listDepth = clampedDepth,
                    itemMarker = null,
                    quoteDepth = quoteDepth,
                )
            }
            "dd" -> {
                blocks += parseListItemElement(
                    element = child,
                    context = context,
                    kind = NovelRichListKind.DEFINITION_DESCRIPTION,
                    listDepth = (clampedDepth + 1).coerceAtMost(MAX_LIST_DEPTH),
                    itemMarker = null,
                    quoteDepth = quoteDepth,
                )
            }
            "div" -> {
                // HTML5 allows <div> wrappers inside <dl> around <dt>/<dd> pairs.
                blocks += parseDefinitionListBlocks(
                    element = child,
                    context = context,
                    listDepth = clampedDepth,
                    quoteDepth = quoteDepth,
                )
            }
            in richIgnoredTags -> Unit
            else -> {
                blocks += parseBlockElement(
                    element = child,
                    context = context,
                    listDepth = clampedDepth,
                    quoteDepth = quoteDepth,
                )
            }
        }
    }
    return blocks
}

private fun parseListItemElement(
    element: Element,
    context: NovelRichParseContext,
    kind: NovelRichListKind,
    listDepth: Int,
    itemMarker: String?,
    quoteDepth: Int,
): List<NovelRichContentBlock> {
    val blocks = mutableListOf<NovelRichContentBlock>()
    val pendingSegments = mutableListOf<NovelRichTextSegment>()
    val itemAlign = parseBlockTextAlign(element.attr("style"))
    val itemInlineStyle = resolveElementInlineStyle(element, NovelRichTextStyle(), context)
    var markerUsed = false

    fun nextMarker(): String? {
        if (markerUsed) return null
        markerUsed = true
        return itemMarker
    }

    fun flushItemInline() {
        val normalized = normalizeRichBlockSegments(pendingSegments)
        if (normalized.isNotEmpty()) {
            blocks += NovelRichContentBlock.ListItem(
                segments = normalized,
                kind = kind,
                depth = listDepth,
                marker = nextMarker(),
                textAlign = itemAlign,
            )
        }
        pendingSegments.clear()
    }

    element.childNodes().forEach { node ->
        when (node) {
            is TextNode -> parseInlineNode(node, itemInlineStyle, null, pendingSegments, context)
            is Element -> {
                val childTag = node.tagName().lowercase(Locale.US)
                when {
                    childTag in richIgnoredTags -> Unit
                    childTag == "ul" -> {
                        flushItemInline()
                        blocks += parseListContainerBlocks(
                            element = node,
                            context = context,
                            kind = NovelRichListKind.UNORDERED,
                            listDepth = (listDepth + 1).coerceAtMost(MAX_LIST_DEPTH),
                            quoteDepth = quoteDepth,
                        )
                    }
                    childTag == "ol" -> {
                        flushItemInline()
                        blocks += parseListContainerBlocks(
                            element = node,
                            context = context,
                            kind = NovelRichListKind.ORDERED,
                            listDepth = (listDepth + 1).coerceAtMost(MAX_LIST_DEPTH),
                            quoteDepth = quoteDepth,
                        )
                    }
                    childTag == "dl" -> {
                        flushItemInline()
                        blocks += parseDefinitionListBlocks(
                            element = node,
                            context = context,
                            listDepth = (listDepth + 1).coerceAtMost(MAX_LIST_DEPTH),
                            quoteDepth = quoteDepth,
                        )
                    }
                    childTag in richImageBlockTags -> {
                        flushItemInline()
                        parseImageBlockFromElement(node)?.let { blocks += it }
                    }
                    childTag == "blockquote" -> {
                        flushItemInline()
                        blocks += parseBlockQuoteBlocks(
                            element = node,
                            context = context,
                            listDepth = listDepth,
                            quoteDepth = (quoteDepth + 1).coerceAtMost(MAX_QUOTE_DEPTH),
                        )
                    }
                    childTag == "hr" -> {
                        flushItemInline()
                        blocks += NovelRichContentBlock.HorizontalRule()
                    }
                    childTag == "table" || childTag == "figure" -> {
                        flushItemInline()
                        blocks += parseBlockElement(node, context, listDepth = listDepth, quoteDepth = quoteDepth)
                    }
                    childTag in richHeadingTags -> {
                        flushItemInline()
                        blocks += parseBlockElement(node, context, listDepth = listDepth, quoteDepth = quoteDepth)
                    }
                    childTag == "pre" -> {
                        flushItemInline()
                        blocks += parsePreBlocks(node).map { paragraph ->
                            NovelRichContentBlock.ListItem(
                                segments = paragraph.segments,
                                kind = kind,
                                depth = listDepth,
                                marker = nextMarker(),
                                textAlign = paragraph.textAlign ?: itemAlign,
                            )
                        }
                    }
                    childTag in paragraphLikeStyleTags -> {
                        flushItemInline()
                        val childBlocks = parseParagraphLikeOrContainerBlocks(
                            element = node,
                            tag = childTag,
                            context = context,
                            listDepth = listDepth,
                            quoteDepth = quoteDepth,
                        )
                        blocks += childBlocks.map { block ->
                            if (block is NovelRichContentBlock.Paragraph) {
                                NovelRichContentBlock.ListItem(
                                    segments = block.segments,
                                    kind = kind,
                                    depth = listDepth,
                                    marker = nextMarker(),
                                    textAlign = block.textAlign ?: itemAlign,
                                    anchor = block.anchor,
                                    bookRange = block.bookRange,
                                )
                            } else {
                                block
                            }
                        }
                    }
                    childTag !in richInlineTextTags && node.selectFirst(RICH_IMAGE_DESCENDANT_SELECTOR) != null -> {
                        flushItemInline()
                        blocks += parseBlockElement(node, context, listDepth = listDepth, quoteDepth = quoteDepth)
                    }
                    else -> parseInlineNode(node, itemInlineStyle, null, pendingSegments, context)
                }
            }
        }
    }

    flushItemInline()
    return blocks
}

private fun normalizeRichBlockSegments(
    segments: List<NovelRichTextSegment>,
): List<NovelRichTextSegment> {
    val merged = mergeAdjacentRichSegments(segments)
    if (merged.isEmpty()) return emptyList()
    val trimmed = trimTrailingFormattingWhitespaceFromSegments(
        trimLeadingFormattingWhitespaceFromSegments(merged),
    )
    return if (hasRenderableParagraphContent(trimmed)) trimmed else emptyList()
}

private fun resolveListStyleType(element: Element): String? {
    val css = parseInlineCssMap(element.attr("style"))
    val fromListStyleType = css["list-style-type"]
        ?.lowercase(Locale.US)
        ?.substringBefore("!important")
        ?.trim()
        ?.takeIf { it.isNotBlank() }
    if (fromListStyleType != null) return fromListStyleType

    val fromListStyle = css["list-style"]
        ?.lowercase(Locale.US)
        ?.substringBefore("!important")
        ?.split(WHITESPACE_REGEX)
        ?.firstOrNull { it in recognizedListStyleTypes }
    if (fromListStyle != null) return fromListStyle

    return element.attr("type").trim().takeIf { it.isNotBlank() }
}

private fun formatUnorderedListMarker(
    itemElement: Element,
    depth: Int,
    parentListStyle: String?,
): String? {
    val style = resolveListStyleType(itemElement) ?: parentListStyle
    return when (style) {
        "none" -> null
        "disc" -> "\u2022"
        "circle" -> "\u25E6"
        "square" -> "\u25AA"
        else -> when (depth % 3) {
            0 -> "\u2022"
            1 -> "\u25E6"
            else -> "\u25AA"
        }
    }
}

private fun formatOrderedListMarker(
    index: Int,
    itemElement: Element,
    parentListStyle: String?,
): String? {
    val style = resolveListStyleType(itemElement) ?: parentListStyle
    return when (style) {
        "none" -> null
        "disc" -> "\u2022"
        "circle" -> "\u25E6"
        "square" -> "\u25AA"
        "a", "lower-alpha", "lower-latin" -> "${formatAlphaMarker(index, uppercase = false)}."
        "A", "upper-alpha", "upper-latin" -> "${formatAlphaMarker(index, uppercase = true)}."
        "i", "lower-roman" -> "${formatRomanMarker(index, uppercase = false)}."
        "I", "upper-roman" -> "${formatRomanMarker(index, uppercase = true)}."
        else -> "$index."
    }
}

private fun formatAlphaMarker(index: Int, uppercase: Boolean): String {
    if (index <= 0) return index.toString()
    val baseChar = if (uppercase) 'A' else 'a'
    val out = StringBuilder()
    var n = index
    while (n > 0) {
        n -= 1
        out.append((baseChar.code + (n % 26)).toChar())
        n /= 26
    }
    return out.reverse().toString()
}

private fun formatRomanMarker(index: Int, uppercase: Boolean): String {
    if (index !in 1..3999) return index.toString()
    val numerals = listOf(
        1000 to "M",
        900 to "CM",
        500 to "D",
        400 to "CD",
        100 to "C",
        90 to "XC",
        50 to "L",
        40 to "XL",
        10 to "X",
        9 to "IX",
        5 to "V",
        4 to "IV",
        1 to "I",
    )
    var remaining = index
    val out = StringBuilder()
    for ((value, symbol) in numerals) {
        while (remaining >= value) {
            out.append(symbol)
            remaining -= value
        }
    }
    val result = out.toString()
    return if (uppercase) result else result.lowercase(Locale.US)
}

private const val MAX_LIST_DEPTH = 6
private const val MAX_QUOTE_DEPTH = 4

private val richIgnoredTags = setOf("script", "style", "head", "meta", "link", "noscript")
private val richHeadingTags = setOf("h1", "h2", "h3", "h4", "h5", "h6")
private val recognizedListStyleTypes = setOf(
    "none",
    "disc",
    "circle",
    "square",
    "decimal",
    "lower-alpha",
    "upper-alpha",
    "lower-latin",
    "upper-latin",
    "lower-roman",
    "upper-roman",
)

private fun parseParagraphLikeOrContainerBlocks(
    element: Element,
    tag: String,
    context: NovelRichParseContext,
    listDepth: Int = 0,
    quoteDepth: Int = 0,
): List<NovelRichContentBlock> {
    parseCalloutBlockIfEligible(element, tag, context)?.let { callout ->
        return listOf(callout)
    }
    val blocks = mutableListOf<NovelRichContentBlock>()
    val pendingSegments = mutableListOf<NovelRichTextSegment>()
    val blockStyleFromContext = resolveParagraphLikeStyleFromContext(
        element = element,
        context = context,
        tag = tag,
    )
    val blockTextAlign = parseBlockTextAlign(element.attr("style")) ?: blockStyleFromContext.textAlign
    val blockFirstLineIndentEm =
        parseBlockFirstLineIndentEm(element.attr("style")) ?: blockStyleFromContext.firstLineIndentEm
    val containerInlineStyle = resolveElementInlineStyle(element, NovelRichTextStyle(), context)

    fun flushParagraph() {
        val merged = mergeAdjacentRichSegments(pendingSegments)
        if (merged.isNotEmpty()) {
            val inferredLeadingIndent = if (blockFirstLineIndentEm == null) {
                inferParagraphLeadingIndentFromSegments(merged)
            } else {
                null
            }
            val segmentsWithoutLeadingFormatting = trimLeadingFormattingWhitespaceFromSegments(
                inferredLeadingIndent?.segments ?: merged,
            )
            val normalizedSegments = trimTrailingFormattingWhitespaceFromSegments(
                segmentsWithoutLeadingFormatting,
            )
            if (!hasRenderableParagraphContent(normalizedSegments)) {
                pendingSegments.clear()
                return
            }
            blocks += NovelRichContentBlock.Paragraph(
                segments = normalizedSegments,
                textAlign = blockTextAlign,
                firstLineIndentEm = blockFirstLineIndentEm ?: inferredLeadingIndent?.indentEm,
            )
        }
        pendingSegments.clear()
    }

    element.childNodes().forEach { node ->
        when (node) {
            is Element -> {
                val childTag = node.tagName().lowercase(Locale.US)
                if (childTag in richImageBlockTags) {
                    flushParagraph()
                    parseImageBlockFromElement(node)?.let { image ->
                        blocks += image
                    }
                    return@forEach
                }

                // A pre inside a wrapper (a normalized `<section class="nb-chapter">` does that to
                // an imported plain-text chapter) must keep its line structure just like a pre that
                // is a block root itself - never flatten it through the inline path.
                if (childTag == "pre") {
                    flushParagraph()
                    blocks += parsePreOrCodeBlocks(node)
                    return@forEach
                }

                // Container-like nodes should preserve nested block ordering instead of flattening.
                if (tag != "p" && childTag in richContainerBlockTags) {
                    flushParagraph()
                    blocks += parseBlockElement(node, context, listDepth = listDepth, quoteDepth = quoteDepth)
                    return@forEach
                }

                // Block-level illustration wrappers (figure, div.wp-block-image, ...) are neither
                // image tags nor paragraph containers. Flattening them through the inline path
                // drops their <img> (parseInlineNode skips images), which silently ate every
                // WordPress/webtoepub illustration, so they keep their block structure instead.
                if (childTag !in richInlineTextTags && node.selectFirst(RICH_IMAGE_DESCENDANT_SELECTOR) != null) {
                    flushParagraph()
                    blocks += parseBlockElement(node, context, listDepth = listDepth, quoteDepth = quoteDepth)
                    return@forEach
                }
            }
        }

        when (node) {
            is TextNode -> parseInlineNode(node, containerInlineStyle, null, pendingSegments, context)
            is Element -> parseInlineNode(node, containerInlineStyle, null, pendingSegments, context)
        }
    }

    flushParagraph()
    return blocks
}

private fun parsePreOrCodeBlocks(element: Element): List<NovelRichContentBlock> {
    return if (isCodePreElement(element)) {
        parseCodeBlock(element)
    } else {
        parsePreBlocks(element)
    }
}

private fun isCodePreElement(element: Element): Boolean {
    if (element.selectFirst("code") != null) return true
    val classes = element.className().lowercase(Locale.US)
    if (
        classes.contains("wp-block-code") ||
        classes.contains("hljs") ||
        classes.contains("prettyprint") ||
        classes.contains("sourcecode") ||
        classes.contains("language-") ||
        classes.contains("lang-") ||
        classes.split(WHITESPACE_REGEX).any { it == "code" || it == "code-block" || it == "codeblock" }
    ) {
        return true
    }
    val fontFamily = parseInlineCssMap(element.attr("style"))["font-family"]
        ?.lowercase(Locale.US)
        .orEmpty()
    return fontFamily.contains("mono") ||
        fontFamily.contains("courier") ||
        fontFamily.contains("consolas") ||
        fontFamily.contains("menlo")
}

private fun parseCodeBlock(element: Element): List<NovelRichContentBlock.CodeBlock> {
    val codeChild = element.selectFirst("code")
    val target = codeChild ?: element
    val code = prePlainText(target).trim('\n')
    if (code.isBlank()) return emptyList()
    val language = extractCodeLanguage(codeChild?.className().orEmpty())
        ?: extractCodeLanguage(element.className())
        ?: codeChild?.attr("data-lang")?.trim()?.ifBlank { null }
        ?: element.attr("data-lang").trim().ifBlank { null }
    return listOf(
        NovelRichContentBlock.CodeBlock(
            code = code,
            language = language,
        ),
    )
}

private fun extractCodeLanguage(classAttr: String): String? {
    if (classAttr.isBlank()) return null
    val tokens = classAttr.split(WHITESPACE_REGEX)
    for (token in tokens) {
        val lower = token.lowercase(Locale.US)
        when {
            lower.startsWith("language-") -> return lower.removePrefix("language-").takeIf { it.isNotBlank() }
            lower.startsWith("lang-") -> return lower.removePrefix("lang-").takeIf { it.isNotBlank() }
        }
    }
    return null
}

private fun parseTableBlocks(
    element: Element,
    context: NovelRichParseContext,
): List<NovelRichContentBlock.Table> {
    val caption = element.children()
        .firstOrNull { it.tagName().equals("caption", ignoreCase = true) }
        ?.text()
        ?.trim()
        ?.ifBlank { null }

    val rows = mutableListOf<NovelRichTableRow>()
    fun collectRowsFrom(container: Element, inThead: Boolean) {
        container.children().forEach { child ->
            val childTag = child.tagName().lowercase(Locale.US)
            when (childTag) {
                "thead" -> collectRowsFrom(child, inThead = true)
                "tbody", "tfoot" -> collectRowsFrom(child, inThead = false)
                "tr" -> {
                    val cells = mutableListOf<NovelRichTableCell>()
                    child.children().forEach { cellNode ->
                        val cellTag = cellNode.tagName().lowercase(Locale.US)
                        if (cellTag != "th" && cellTag != "td") return@forEach
                        val isHeaderCell = inThead || cellTag == "th"
                        val cellInlineStyle = resolveElementInlineStyle(cellNode, NovelRichTextStyle(), context)
                        val cellSegments = parseTableCellSegments(cellNode, context, cellInlineStyle)
                        val cellAlign = parseBlockTextAlign(cellNode.attr("style"))
                            ?: parseCssTextAlign(cellNode.attr("align"))
                        cells += NovelRichTableCell(
                            segments = cellSegments,
                            isHeader = isHeaderCell,
                            textAlign = cellAlign,
                        )
                    }
                    if (cells.any { it.segments.isNotEmpty() }) {
                        val isHeaderRow = inThead || cells.all { it.isHeader }
                        rows += NovelRichTableRow(
                            cells = cells,
                            isHeaderRow = isHeaderRow,
                        )
                    }
                }
            }
        }
    }

    collectRowsFrom(element, inThead = false)
    if (rows.isEmpty()) return emptyList()
    return listOf(
        NovelRichContentBlock.Table(
            rows = rows,
            caption = caption,
        ),
    )
}

private fun parseTableCellSegments(
    cellNode: Element,
    context: NovelRichParseContext,
    inheritedStyle: NovelRichTextStyle,
): List<NovelRichTextSegment> {
    val hasBlockChild = cellNode.children().any { child ->
        val tag = child.tagName().lowercase(Locale.US)
        tag in paragraphLikeStyleTags ||
            tag in richHeadingTags ||
            tag == "blockquote" ||
            tag == "ul" ||
            tag == "ol" ||
            tag == "dl" ||
            tag == "li" ||
            tag == "pre"
    }
    if (!hasBlockChild) {
        return normalizeRichBlockSegments(parseInlineSegments(cellNode, context, inheritedStyle))
    }

    val lines = mutableListOf<List<NovelRichTextSegment>>()
    val pending = mutableListOf<NovelRichTextSegment>()

    fun flushPending() {
        val normalized = normalizeRichBlockSegments(pending)
        if (normalized.isNotEmpty()) lines += normalized
        pending.clear()
    }

    fun collectCellNode(container: Element, style: NovelRichTextStyle) {
        container.childNodes().forEach { node ->
            when (node) {
                is TextNode -> parseInlineNode(node, style, null, pending, context)
                is Element -> {
                    val childTag = node.tagName().lowercase(Locale.US)
                    when {
                        childTag in richIgnoredTags -> Unit
                        childTag == "ul" || childTag == "ol" -> {
                            flushPending()
                            parseListContainerBlocks(
                                element = node,
                                context = context,
                                kind = if (childTag == "ol") NovelRichListKind.ORDERED else NovelRichListKind.UNORDERED,
                                listDepth = 0,
                                quoteDepth = 0,
                            ).forEach { block ->
                                if (block is NovelRichContentBlock.ListItem) {
                                    val prefix = buildString {
                                        repeat(block.depth) { append("  ") }
                                        if (!block.marker.isNullOrEmpty()) {
                                            append(block.marker)
                                            append(' ')
                                        }
                                    }
                                    val prefixed = if (prefix.isNotEmpty()) {
                                        listOf(NovelRichTextSegment(text = prefix, style = style)) + block.segments
                                    } else {
                                        block.segments
                                    }
                                    lines += mergeAdjacentRichSegments(prefixed)
                                }
                            }
                        }
                        childTag == "pre" -> {
                            flushPending()
                            val preText = prePlainText(node).trim('\n')
                            if (preText.isNotBlank()) {
                                lines +=
                                    listOf(NovelRichTextSegment(text = preText, style = style.copy(monospace = true)))
                            }
                        }
                        childTag in paragraphLikeStyleTags ||
                            childTag in richHeadingTags ||
                            childTag == "blockquote" ||
                            childTag == "dl" ||
                            childTag == "dt" ||
                            childTag == "dd" ||
                            childTag == "li" -> {
                            flushPending()
                            val childStyle = resolveElementInlineStyle(node, style, context)
                            collectCellNode(node, childStyle)
                            flushPending()
                        }
                        else -> parseInlineNode(node, style, null, pending, context)
                    }
                }
            }
        }
    }

    collectCellNode(cellNode, inheritedStyle)
    flushPending()
    if (lines.isEmpty()) return emptyList()
    val combined = mutableListOf<NovelRichTextSegment>()
    lines.forEachIndexed { index, lineSegments ->
        if (index > 0) combined += NovelRichTextSegment(text = "\n")
        combined += lineSegments
    }
    return mergeAdjacentRichSegments(combined)
}

private fun isComplexUnsupportedTable(table: Element): Boolean {
    if (table.selectFirst("table") != null && table.select("table").size > 1) return true
    if (table.selectFirst("img, picture, svg, iframe") != null) return true
    val spannedCell = table.select("td[rowspan], th[rowspan], td[colspan], th[colspan]").any { cell ->
        val rowSpan = cell.attr("rowspan").trim().toIntOrNull() ?: 1
        val colSpan = cell.attr("colspan").trim().toIntOrNull() ?: 1
        rowSpan > 1 || colSpan > 1
    }
    if (spannedCell) return true
    val rowElements = table.select("tr")
    if (rowElements.size > MAX_NATIVE_TABLE_ROWS) return true
    val maxCols = rowElements.maxOfOrNull { tr ->
        tr.children().count {
            it.tagName().equals("td", ignoreCase = true) ||
                it.tagName().equals("th", ignoreCase = true)
        }
    } ?: 0
    return maxCols > MAX_NATIVE_TABLE_COLS
}

private const val MAX_NATIVE_TABLE_ROWS = 60
private const val MAX_NATIVE_TABLE_COLS = 8

private fun parseFigureBlocks(
    element: Element,
    context: NovelRichParseContext,
    listDepth: Int,
    quoteDepth: Int,
): List<NovelRichContentBlock> {
    val captionElement = element.selectFirst("figcaption")
    val captionSegments = captionElement?.let { figcap ->
        val capStyle = resolveElementInlineStyle(figcap, NovelRichTextStyle(), context)
        normalizeRichBlockSegments(parseInlineSegments(figcap, context, capStyle))
    }.orEmpty()

    val nonCaptionBlocks = mutableListOf<NovelRichContentBlock>()
    element.children().forEach { child ->
        val childTag = child.tagName().lowercase(Locale.US)
        if (childTag == "figcaption" || childTag in richIgnoredTags) return@forEach
        nonCaptionBlocks += parseBlockElement(child, context, listDepth = listDepth, quoteDepth = quoteDepth)
    }

    if (nonCaptionBlocks.isEmpty()) {
        val directImage = element.selectFirst(RICH_IMAGE_DESCENDANT_SELECTOR)
            ?.let(::parseImageBlockFromElement)
        if (directImage != null) {
            return listOf(directImage.copy(caption = captionSegments))
        }
        return if (captionSegments.isNotEmpty()) {
            listOf(
                NovelRichContentBlock.Paragraph(segments = captionSegments, textAlign = NovelRichBlockTextAlign.CENTER),
            )
        } else {
            emptyList()
        }
    }

    val lastImageIndex = nonCaptionBlocks.indexOfLast { it is NovelRichContentBlock.Image }
    if (lastImageIndex >= 0 && captionSegments.isNotEmpty()) {
        val targetImage = nonCaptionBlocks[lastImageIndex] as NovelRichContentBlock.Image
        if (targetImage.caption.isEmpty()) {
            nonCaptionBlocks[lastImageIndex] = targetImage.copy(caption = captionSegments)
            return nonCaptionBlocks
        }
    }

    if (captionSegments.isNotEmpty()) {
        nonCaptionBlocks += NovelRichContentBlock.Paragraph(
            segments = captionSegments.map { seg -> seg.copy(style = seg.style.copy(italic = true, small = true)) },
            textAlign = NovelRichBlockTextAlign.CENTER,
        )
    }
    return nonCaptionBlocks
}

private fun parseCalloutBlockIfEligible(
    element: Element,
    tag: String,
    context: NovelRichParseContext,
): NovelRichContentBlock.Callout? {
    if (element.hasClass("nb-chapter")) return null
    if (element.selectFirst(RICH_IMAGE_DESCENDANT_SELECTOR) != null) return null
    if (element.selectFirst("table, iframe, svg") != null) return null

    val rawTextLen = element.text().trim().length
    if (rawTextLen == 0 || rawTextLen > MAX_CALLOUT_TEXT_CHARS) return null

    val cssMap = collectEffectiveElementCss(element, context)
    val isBoxContainer = tag == "div" || tag == "aside" || tag == "section" || tag == "article"
    val fullBorderSpec = cssMap["border"]
    val leftBorderSpec = cssMap["border-left"]
    val borderSpec = fullBorderSpec
        ?: leftBorderSpec
        ?: cssMap["border-top"]
        ?: cssMap["border-bottom"]
        ?: cssMap["border-right"]
    val borderWidthSpec = cssMap["border-width"]
    val hasFullBorder = isVisibleCssBorder(fullBorderSpec) || isVisibleCssBorder(borderWidthSpec)
    val hasLeftAccentBorder = isVisibleCssBorder(leftBorderSpec)
    val hasVisibleBorder = hasFullBorder || (isBoxContainer && hasLeftAccentBorder)
    val bgSpec = cssMap["background-color"] ?: cssMap["background"]
    val hasTintedBackground = isTintedCalloutBackground(bgSpec)
    val hasSemanticClass = tag == "aside" || hasSemanticCalloutClass(element.className())

    val eligible = hasVisibleBorder || (isBoxContainer && (hasTintedBackground || hasSemanticClass))
    if (!eligible) return null

    // Guard against wrapping multi-section chapter bodies when an entire page div has a background class.
    if (isBoxContainer && element.children().size > MAX_CALLOUT_DIRECT_CHILDREN && !hasSemanticClass) {
        return null
    }

    val borderColorCss = cssMap["border-color"]
        ?: cssMap["border-left-color"]
        ?: extractCssColorToken(borderSpec)
    val backgroundColorCss = if (hasTintedBackground) extractCssColorToken(bgSpec) ?: bgSpec else null
    val boxAlign = parseBlockTextAlign(element.attr("style")) ?: parseCssTextAlign(cssMap["text-align"])
    val baseInlineStyle = resolveElementInlineStyle(element, NovelRichTextStyle(), context)
        .copy(backgroundColorCss = null)

    var title: String? = null
    val lines = mutableListOf<List<NovelRichTextSegment>>()

    val children = element.children()
    val firstChildElement = if (children.size >= 2) children.firstOrNull() else null
    var skipFirstChild = false
    if (firstChildElement != null) {
        val firstTag = firstChildElement.tagName().lowercase(Locale.US)
        val firstClass = firstChildElement.className().lowercase(Locale.US)
        if (
            firstTag in richHeadingTags ||
            firstClass.contains("title") ||
            firstClass.contains("header")
        ) {
            val candidateTitle = firstChildElement.text().trim()
            if (candidateTitle.isNotEmpty() && candidateTitle.length <= 120) {
                title = candidateTitle
                skipFirstChild = true
            }
        }
    }

    val pendingInline = mutableListOf<NovelRichTextSegment>()
    fun flushCalloutLine() {
        val normalized = normalizeRichBlockSegments(pendingInline)
        if (normalized.isNotEmpty()) {
            lines += normalized
        }
        pendingInline.clear()
    }

    var skippedHeader = false
    fun collectCalloutNodes(
        container: Element,
        inheritedStyle: NovelRichTextStyle,
        allowSkipTitle: Boolean,
    ) {
        container.childNodes().forEach { node ->
            when (node) {
                is TextNode -> parseInlineNode(node, inheritedStyle, null, pendingInline, context)
                is Element -> {
                    if (allowSkipTitle && skipFirstChild && !skippedHeader && node === firstChildElement) {
                        skippedHeader = true
                        return@forEach
                    }
                    val childTag = node.tagName().lowercase(Locale.US)
                    when {
                        childTag in richIgnoredTags -> Unit
                        childTag == "hr" -> {
                            flushCalloutLine()
                            lines += listOf(NovelRichTextSegment(text = "\u2500\u2500\u2500"))
                        }
                        childTag in richHeadingTags -> {
                            flushCalloutLine()
                            val hStyle = resolveElementInlineStyle(node, inheritedStyle.copy(bold = true), context)
                                .copy(backgroundColorCss = null)
                            val segs = normalizeRichBlockSegments(parseInlineSegments(node, context, hStyle))
                            if (segs.isNotEmpty()) lines += segs
                        }
                        childTag == "ul" || childTag == "ol" -> {
                            flushCalloutLine()
                            val listBlocks = parseListContainerBlocks(
                                element = node,
                                context = context,
                                kind = if (childTag == "ol") NovelRichListKind.ORDERED else NovelRichListKind.UNORDERED,
                                listDepth = 0,
                                quoteDepth = 0,
                            )
                            listBlocks.forEach { block ->
                                if (block is NovelRichContentBlock.ListItem) {
                                    val prefix = buildString {
                                        repeat(block.depth) { append("  ") }
                                        if (!block.marker.isNullOrEmpty()) {
                                            append(block.marker)
                                            append(' ')
                                        }
                                    }
                                    val prefixed = if (prefix.isNotEmpty()) {
                                        listOf(NovelRichTextSegment(text = prefix, style = inheritedStyle)) +
                                            block.segments
                                    } else {
                                        block.segments
                                    }
                                    lines += mergeAdjacentRichSegments(prefixed)
                                }
                            }
                        }
                        childTag == "dl" -> {
                            flushCalloutLine()
                            parseDefinitionListBlocks(
                                element = node,
                                context = context,
                                listDepth = 0,
                                quoteDepth = 0,
                            ).forEach { block ->
                                if (block is NovelRichContentBlock.ListItem) {
                                    val prefix = if (block.kind ==
                                        NovelRichListKind.DEFINITION_DESCRIPTION
                                    ) {
                                        "  "
                                    } else {
                                        ""
                                    }
                                    val itemSegs = if (block.kind == NovelRichListKind.DEFINITION_TERM) {
                                        block.segments.map { it.copy(style = it.style.copy(bold = true)) }
                                    } else {
                                        block.segments
                                    }
                                    val prefixed = if (prefix.isNotEmpty()) {
                                        listOf(NovelRichTextSegment(text = prefix, style = inheritedStyle)) + itemSegs
                                    } else {
                                        itemSegs
                                    }
                                    lines += mergeAdjacentRichSegments(prefixed)
                                }
                            }
                        }
                        childTag == "pre" -> {
                            flushCalloutLine()
                            val preText = prePlainText(node).trim('\n')
                            if (preText.isNotBlank()) {
                                val preStyle = if (isCodePreElement(node)) {
                                    inheritedStyle.copy(monospace = true)
                                } else {
                                    inheritedStyle
                                }
                                lines += listOf(NovelRichTextSegment(text = preText, style = preStyle))
                            }
                        }
                        childTag in paragraphLikeStyleTags || childTag == "blockquote" || childTag == "li" -> {
                            flushCalloutLine()
                            val childStyle = resolveElementInlineStyle(node, inheritedStyle, context)
                                .copy(backgroundColorCss = null)
                            val hasNestedBlocks = node.children().any { grandChild ->
                                val grandTag = grandChild.tagName().lowercase(Locale.US)
                                grandTag in richContainerBlockTags || grandTag == "pre"
                            }
                            if (hasNestedBlocks) {
                                collectCalloutNodes(node, childStyle, allowSkipTitle = false)
                                flushCalloutLine()
                            } else {
                                val segs = normalizeRichBlockSegments(parseInlineSegments(node, context, childStyle))
                                if (segs.isNotEmpty()) lines += segs
                            }
                        }
                        else -> parseInlineNode(node, inheritedStyle, null, pendingInline, context)
                    }
                }
            }
        }
    }

    collectCalloutNodes(element, baseInlineStyle, allowSkipTitle = true)
    flushCalloutLine()

    if (lines.isEmpty()) {
        if (title != null) {
            return NovelRichContentBlock.Callout(
                segments = listOf(NovelRichTextSegment(text = title, style = baseInlineStyle)),
                title = null,
                borderColorCss = borderColorCss,
                backgroundColorCss = backgroundColorCss,
                textAlign = boxAlign,
            )
        }
        return null
    }

    val combinedSegments = mutableListOf<NovelRichTextSegment>()
    lines.forEachIndexed { index, lineSegments ->
        if (index > 0) {
            combinedSegments += NovelRichTextSegment(text = "\n")
        }
        combinedSegments += lineSegments
    }

    return NovelRichContentBlock.Callout(
        segments = mergeAdjacentRichSegments(combinedSegments),
        title = title,
        borderColorCss = borderColorCss,
        backgroundColorCss = backgroundColorCss,
        textAlign = boxAlign,
    )
}

private fun collectEffectiveElementCss(
    element: Element,
    context: NovelRichParseContext,
): Map<String, String> {
    val merged = linkedMapOf<String, String>()
    val tag = element.tagName().lowercase(Locale.US)
    if (context.boxSelectors.isNotEmpty()) {
        context.boxSelectors.forEach { rule ->
            if (rule.tag != null && rule.tag != tag) return@forEach
            if (rule.className != null && !element.hasClass(rule.className)) return@forEach
            val matches = runCatching { element.`is`(rule.selector) }.getOrDefault(false)
            if (matches) {
                merged.putAll(rule.declarations)
            }
        }
    }
    val inlineStyle = element.attr("style")
    if (inlineStyle.isNotBlank()) {
        merged.putAll(parseInlineCssMap(inlineStyle))
    }
    return merged
}

private fun isVisibleCssBorder(raw: String?): Boolean {
    val value = raw?.substringBefore("!important")?.trim()?.lowercase(Locale.US).orEmpty()
    if (value.isBlank()) return false
    if (value == "none" || value == "0" || value == "0px" || value == "hidden") return false
    val tokens = value.split(WHITESPACE_REGEX)
    if ("none" in tokens || "hidden" in tokens) return false
    if (tokens.any { it == "0" || it == "0px" || it == "0em" || it == "0rem" }) return false
    return true
}

private fun isTintedCalloutBackground(raw: String?): Boolean {
    val value = raw?.substringBefore("!important")?.trim()?.lowercase(Locale.US).orEmpty()
    if (value.isBlank()) return false
    if (value in nonTintedBackgroundValues) return false
    if (value.startsWith("url(") || value.startsWith("linear-gradient(")) return false
    val colorToken = extractCssColorToken(value)?.lowercase(Locale.US) ?: value
    if (colorToken in nonTintedBackgroundValues) return false
    val rgba = parseCssColorRgba(colorToken)
    if (rgba != null) {
        if (rgba.alpha < 0.1f) return false
        val max = maxOf(rgba.red, rgba.green, rgba.blue)
        val min = minOf(rgba.red, rgba.green, rgba.blue)
        val delta = max - min
        if (delta < 0.05f) return false
        val l = (max + min) / 2f
        val sat = delta / (1f - kotlin.math.abs(2f * l - 1f)).coerceAtLeast(0.001f)
        return sat >= 0.14f
    }
    return true
}

private data class ParsedCssRgba(
    val red: Float,
    val green: Float,
    val blue: Float,
    val alpha: Float,
)

private fun parseCssColorRgba(token: String): ParsedCssRgba? {
    if (token.startsWith("#")) {
        val hex = token.removePrefix("#")
        if (!hex.all { it in '0'..'9' || it in 'a'..'f' }) return null
        return when (hex.length) {
            3 -> ParsedCssRgba(
                red = hex.substring(0, 1).repeat(2).toInt(16) / 255f,
                green = hex.substring(1, 2).repeat(2).toInt(16) / 255f,
                blue = hex.substring(2, 3).repeat(2).toInt(16) / 255f,
                alpha = 1f,
            )
            4 -> ParsedCssRgba(
                red = hex.substring(0, 1).repeat(2).toInt(16) / 255f,
                green = hex.substring(1, 2).repeat(2).toInt(16) / 255f,
                blue = hex.substring(2, 3).repeat(2).toInt(16) / 255f,
                alpha = hex.substring(3, 4).repeat(2).toInt(16) / 255f,
            )
            6 -> ParsedCssRgba(
                red = hex.substring(0, 2).toInt(16) / 255f,
                green = hex.substring(2, 4).toInt(16) / 255f,
                blue = hex.substring(4, 6).toInt(16) / 255f,
                alpha = 1f,
            )
            8 -> ParsedCssRgba(
                red = hex.substring(0, 2).toInt(16) / 255f,
                green = hex.substring(2, 4).toInt(16) / 255f,
                blue = hex.substring(4, 6).toInt(16) / 255f,
                alpha = hex.substring(6, 8).toInt(16) / 255f,
            )
            else -> null
        }
    }
    if (token.startsWith("rgb(") || token.startsWith("rgba(")) {
        val inner = token.substringAfter('(').substringBeforeLast(')').trim()
        val parts = inner.replace('/', ' ')
            .split(Regex("""[\s,]+"""))
            .filter { it.isNotBlank() }
        if (parts.size < 3) return null
        fun parseChannel(raw: String): Float? = if (raw.endsWith("%")) {
            raw.removeSuffix("%").trim().toFloatOrNull()?.div(100f)?.coerceIn(0f, 1f)
        } else {
            raw.toFloatOrNull()?.div(255f)?.coerceIn(0f, 1f)
        }
        val r = parseChannel(parts[0]) ?: return null
        val g = parseChannel(parts[1]) ?: return null
        val b = parseChannel(parts[2]) ?: return null
        val a = if (parts.size >= 4) {
            val rawA = parts[3]
            if (rawA.endsWith("%")) {
                rawA.removeSuffix("%").trim().toFloatOrNull()?.div(100f)?.coerceIn(0f, 1f) ?: return null
            } else {
                val parsedA = rawA.toFloatOrNull() ?: return null
                (if (parsedA > 1f) parsedA / 255f else parsedA).coerceIn(0f, 1f)
            }
        } else {
            1f
        }
        return ParsedCssRgba(red = r, green = g, blue = b, alpha = a)
    }
    return null
}

private fun extractCssColorToken(raw: String?): String? {
    val value = raw?.substringBefore("!important")?.trim().orEmpty()
    if (value.isBlank()) return null
    val rgbMatch = CSS_RGB_TOKEN_REGEX.find(value)
    if (rgbMatch != null) return rgbMatch.value
    val hexMatch = CSS_HEX_TOKEN_REGEX.find(value)
    if (hexMatch != null) return hexMatch.value
    val tokens = value.split(WHITESPACE_REGEX).filter { it.isNotBlank() }
    return tokens.lastOrNull { token ->
        val lower = token.lowercase(Locale.US)
        lower !in cssBorderKeywordTokens && !lower.first().isDigit()
    }
}

private fun hasSemanticCalloutClass(classAttr: String): Boolean {
    if (classAttr.isBlank()) return false
    val lower = classAttr.lowercase(Locale.US)
    return semanticCalloutClassMarkers.any { lower.contains(it) }
}

private const val MAX_CALLOUT_TEXT_CHARS = 2_000
private const val MAX_CALLOUT_DIRECT_CHILDREN = 14

private val nonTintedBackgroundValues = setOf(
    "none",
    "transparent",
    "inherit",
    "initial",
    "unset",
    "currentcolor",
    "white",
    "black",
    "gray",
    "grey",
    "darkgray",
    "darkgrey",
    "lightgray",
    "lightgrey",
    "silver",
    "dimgray",
    "dimgrey",
    "whitesmoke",
    "gainsboro",
    "#fff",
    "#ffffff",
    "#ffffffff",
    "#000",
    "#000000",
    "#000000ff",
    "rgb(255, 255, 255)",
    "rgb(255,255,255)",
)

private val cssBorderKeywordTokens = setOf(
    "solid",
    "dashed",
    "dotted",
    "double",
    "groove",
    "ridge",
    "inset",
    "outset",
    "thin",
    "medium",
    "thick",
    "none",
    "hidden",
)

private val semanticCalloutClassMarkers = listOf(
    "callout",
    "system-box",
    "status-box",
    "status-window",
    "sys-box",
    "litrpg",
    "tl-note",
    "translator-note",
    "author-note",
    "notice-box",
    "info-box",
    "warning-box",
    "spoiler-box",
    "note-box",
    "game-box",
)

/**
 * Splits a `<pre>` body into paragraphs, reproducing what `white-space: pre-wrap` shows in the
 * WebView renderer: a blank line ends a paragraph, a single newline stays a hard line break
 * inside one. Plain-text chapter files (imported .txt) arrive as a single pre holding the whole
 * file, and the inline path would collapse every newline into a space - the "wall of text".
 */
private fun parsePreBlocks(element: Element): List<NovelRichContentBlock.Paragraph> {
    val textAlign = parseBlockTextAlign(element.attr("style"))
    return prePlainText(element)
        .split(Regex("\n{2,}"))
        .map { paragraph -> paragraph.trim('\n') }
        .filter { paragraph -> paragraph.any(::isRenderableParagraphChar) }
        .map { paragraph ->
            NovelRichContentBlock.Paragraph(
                segments = listOf(NovelRichTextSegment(text = paragraph)),
                textAlign = textAlign,
            )
        }
}

/** The raw text of a pre element with `<br>` markup turned into newlines and CRLF unified. */
private fun prePlainText(element: Element): String {
    val clone = element.clone()
    clone.select("br").forEach { breakElement -> breakElement.replaceWith(TextNode("\n")) }
    return clone.wholeText()
        .replace("\r\n", "\n")
        .replace('\r', '\n')
}

private fun parseInlineSegments(
    root: Element,
    context: NovelRichParseContext = EMPTY_RICH_PARSE_CONTEXT,
    inheritedStyle: NovelRichTextStyle = NovelRichTextStyle(),
): List<NovelRichTextSegment> {
    val out = mutableListOf<NovelRichTextSegment>()
    root.childNodes().forEach { node ->
        parseInlineNode(
            node = node,
            inheritedStyle = inheritedStyle,
            inheritedLink = null,
            out = out,
            context = context,
        )
    }
    return mergeAdjacentRichSegments(out)
}

private fun parseBlockTextAlign(inlineStyle: String): NovelRichBlockTextAlign? {
    if (inlineStyle.isBlank()) return null
    return parseCssTextAlign(parseInlineCssMap(inlineStyle)["text-align"])
}

private fun parseCssTextAlign(raw: String?): NovelRichBlockTextAlign? {
    return when (raw?.trim()?.lowercase(Locale.US)) {
        "left", "start" -> NovelRichBlockTextAlign.LEFT
        "center" -> NovelRichBlockTextAlign.CENTER
        "justify" -> NovelRichBlockTextAlign.JUSTIFY
        "right", "end" -> NovelRichBlockTextAlign.RIGHT
        else -> null
    }
}

private fun parseBlockFirstLineIndentEm(inlineStyle: String): Float? {
    if (inlineStyle.isBlank()) return null
    val raw = parseInlineCssMap(inlineStyle)["text-indent"] ?: return null
    return parseCssLengthAsEm(raw)
}

private fun parseCssLengthAsEm(raw: String): Float? {
    val normalized = raw.trim().lowercase(Locale.US).replace("!important", "").trim()
    if (normalized.isBlank() || normalized == "0" || normalized == "0.0") return 0f
    return when {
        normalized.endsWith("rem") -> normalized.removeSuffix("rem").trim().toFloatOrNull()
        normalized.endsWith("em") -> normalized.removeSuffix("em").trim().toFloatOrNull()
        normalized.endsWith("px") -> normalized.removeSuffix("px").trim().toFloatOrNull()?.div(16f)
        normalized.endsWith("pt") -> normalized.removeSuffix("pt").trim().toFloatOrNull()?.div(12f)
        normalized.endsWith("%") -> normalized.removeSuffix("%").trim().toFloatOrNull()?.div(100f)
        else -> null
    }
}

private fun stripCssAtRuleBlocks(css: String): String {
    if (!css.contains('@')) return css
    val out = StringBuilder(css.length)
    var i = 0
    val len = css.length
    var inQuote: Char? = null
    while (i < len) {
        val ch = css[i]
        if (inQuote != null) {
            out.append(ch)
            if (ch == '\\' && i + 1 < len) {
                i += 1
                out.append(css[i])
            } else if (ch == inQuote) {
                inQuote = null
            }
            i += 1
            continue
        }
        if (ch == '"' || ch == '\'') {
            inQuote = ch
            out.append(ch)
            i += 1
            continue
        }
        if (ch == '@') {
            var j = i + 1
            var quote: Char? = null
            var depth = 0
            var sawBrace = false
            while (j < len) {
                val c = css[j]
                if (quote != null) {
                    if (c == '\\' && j + 1 < len) {
                        j += 2
                        continue
                    }
                    if (c == quote) quote = null
                    j += 1
                    continue
                }
                when (c) {
                    '"', '\'' -> quote = c
                    '{' -> {
                        depth += 1
                        sawBrace = true
                    }
                    '}' -> {
                        if (depth > 0) {
                            depth -= 1
                            if (depth == 0) {
                                j += 1
                                break
                            }
                        } else {
                            break
                        }
                    }
                    ';' -> {
                        if (!sawBrace) {
                            j += 1
                            break
                        }
                    }
                }
                j += 1
            }
            out.append(' ')
            i = j
            continue
        }
        out.append(ch)
        i += 1
    }
    return out.toString()
}

private fun parseBlockStyleContext(doc: Element): NovelRichParseContext {
    val rawCss = doc.select("style").joinToString(separator = "\n") { it.data() + "\n" + it.wholeText() }
        .replace(CSS_COMMENT_REGEX, "")
    val cssText = stripCssAtRuleBlocks(rawCss)
    if (cssText.isBlank()) {
        return EMPTY_RICH_PARSE_CONTEXT
    }
    val selectors = mutableListOf<NovelRichSelectorStyle>()
    val inlineSelectors = mutableListOf<NovelRichInlineSelectorStyle>()
    val boxSelectors = mutableListOf<NovelRichInlineSelectorStyle>()
    val cssRuleRegex = Regex("""(?is)([^{}]+)\{([^}]*)\}""")
    val textIndentRegex = Regex("""(?is)\btext-indent\s*:\s*([^;}]*)""")
    val textAlignRegex = Regex("""(?is)\btext-align\s*:\s*([^;}]*)""")
    cssRuleRegex.findAll(cssText).forEach { rule ->
        val selectorsRaw = rule.groupValues.getOrNull(1).orEmpty().trim()
        if (selectorsRaw.startsWith("@")) return@forEach
        val declarations = rule.groupValues.getOrNull(2).orEmpty()
        val rawIndent = textIndentRegex.find(declarations)?.groupValues?.getOrNull(1)?.trim()
        val rawAlign = textAlignRegex.find(declarations)?.groupValues?.getOrNull(1)?.trim()
        val blockStyle = NovelRichBlockStyle(
            textAlign = parseCssTextAlign(rawAlign),
            firstLineIndentEm = rawIndent?.let(::parseCssLengthAsEm),
        )
        val cssMap = parseInlineCssMap(declarations)
        val hasInlineCss = cssMap.keys.any { it in inlineStyleCssKeys }
        val hasBoxCss = cssMap.keys.any { it in boxStyleCssKeys }

        val selectorList = selectorsRaw.split(',')
            .map { it.trim() }
            .filter { it.isNotBlank() && !it.startsWith("@") }

        if (blockStyle.textAlign != null || blockStyle.firstLineIndentEm != null) {
            selectorList.forEach { selector ->
                parseTrailingBlockSelector(selector)?.let { parsed ->
                    selectors += NovelRichSelectorStyle(
                        selector = selector,
                        tag = parsed.tag,
                        className = parsed.className,
                        style = blockStyle,
                    )
                }
            }
        }

        if (hasInlineCss) {
            selectorList.forEach { selector ->
                parseTrailingAnySelector(selector)?.let { parsed ->
                    inlineSelectors += NovelRichInlineSelectorStyle(
                        selector = selector,
                        tag = parsed.tag,
                        className = parsed.className,
                        declarations = cssMap,
                    )
                }
            }
        }

        if (hasBoxCss) {
            selectorList.forEach { selector ->
                parseTrailingAnySelector(selector)?.let { parsed ->
                    boxSelectors += NovelRichInlineSelectorStyle(
                        selector = selector,
                        tag = parsed.tag,
                        className = parsed.className,
                        declarations = cssMap,
                    )
                }
            }
        }
    }

    return NovelRichParseContext(
        selectors = selectors,
        inlineSelectors = inlineSelectors,
        boxSelectors = boxSelectors,
    )
}

private fun parseTrailingAnySelector(selector: String): ParsedRichBlockSelector? {
    val trailing = selector
        .split(CSS_SELECTOR_COMBINATOR_REGEX)
        .lastOrNull()
        ?.trim()
        ?.lowercase(Locale.US)
        ?: return null
    if (trailing.isBlank()) return null

    val cleaned = trailing
        .replace(CSS_ATTRIBUTE_SELECTOR_REGEX, "")
        .substringBefore(':')
        .trim()
    if (cleaned.isBlank()) return null

    val classOnlyMatch = CSS_CLASS_ONLY_SELECTOR_REGEX.matchEntire(cleaned)
    if (classOnlyMatch != null) {
        return ParsedRichBlockSelector(
            tag = null,
            className = classOnlyMatch.groupValues[1],
        )
    }

    val tagAndClassMatch = CSS_TAG_AND_CLASS_SELECTOR_REGEX.matchEntire(cleaned)
    if (tagAndClassMatch != null) {
        val tag = tagAndClassMatch.groupValues[1]
        val className = tagAndClassMatch.groupValues.getOrNull(2)?.ifBlank { null }
        return ParsedRichBlockSelector(
            tag = tag,
            className = className,
        )
    }

    return null
}

private fun resolveElementInlineStyle(
    element: Element,
    base: NovelRichTextStyle,
    context: NovelRichParseContext,
): NovelRichTextStyle {
    val tag = element.tagName().lowercase(Locale.US)
    var style = applyRichStyleTag(
        base = base,
        tag = tag,
        colorAttr = if (tag == "font") element.attr("color") else "",
    )
    if (context.inlineSelectors.isNotEmpty()) {
        context.inlineSelectors.forEach { rule ->
            if (rule.tag != null && rule.tag != tag) return@forEach
            if (rule.className != null && !element.hasClass(rule.className)) return@forEach
            val matches = runCatching { element.`is`(rule.selector) }.getOrDefault(false)
            if (!matches) return@forEach
            style = applyRichCssDeclarations(style, rule.declarations)
        }
    }
    val inlineStyle = element.attr("style")
    if (inlineStyle.isNotBlank()) {
        style = applyRichCssDeclarations(style, parseInlineCssMap(inlineStyle))
    }
    return style
}

private fun resolveParagraphLikeStyleFromContext(
    element: Element,
    context: NovelRichParseContext,
    tag: String,
): NovelRichBlockStyle {
    if (tag !in paragraphLikeStyleTags) return NovelRichBlockStyle()

    var resolved = NovelRichBlockStyle()
    context.selectors.forEach { selector ->
        // Matching only the trailing tag/class leaks descendant rules into unrelated blocks.
        val matches = runCatching { element.`is`(selector.selector) }.getOrDefault(false)
        if (!matches) return@forEach
        resolved = resolved.merge(selector.style)
    }
    return resolved
}

private fun parseTrailingBlockSelector(selector: String): ParsedRichBlockSelector? {
    val trailing = selector
        .split(Regex("""\s*[>+~]\s*|\s+"""))
        .lastOrNull()
        ?.trim()
        ?.lowercase(Locale.US)
        ?: return null
    if (trailing.isBlank()) return null

    val cleaned = trailing
        .replace(Regex("""\[[^\]]*]"""), "")
        .substringBefore(':')
        .trim()
    if (cleaned.isBlank()) return null

    val classOnlyMatch = Regex("""^\.([a-z0-9_-]+)$""").matchEntire(cleaned)
    if (classOnlyMatch != null) {
        return ParsedRichBlockSelector(
            tag = null,
            className = classOnlyMatch.groupValues[1],
        )
    }

    val tagAndClassMatch = Regex("""^([a-z0-9_-]+)(?:\.([a-z0-9_-]+))?$""").matchEntire(cleaned)
    if (tagAndClassMatch != null) {
        val tag = tagAndClassMatch.groupValues[1]
        if (tag !in paragraphLikeStyleTags) return null
        val className = tagAndClassMatch.groupValues.getOrNull(2)?.ifBlank { null }
        return ParsedRichBlockSelector(
            tag = tag,
            className = className,
        )
    }

    return null
}

private fun NovelRichBlockStyle.merge(other: NovelRichBlockStyle): NovelRichBlockStyle {
    return copy(
        textAlign = other.textAlign ?: textAlign,
        firstLineIndentEm = other.firstLineIndentEm ?: firstLineIndentEm,
    )
}

private fun parseInlineNode(
    node: Node,
    inheritedStyle: NovelRichTextStyle,
    inheritedLink: String?,
    out: MutableList<NovelRichTextSegment>,
    context: NovelRichParseContext = EMPTY_RICH_PARSE_CONTEXT,
) {
    when (node) {
        is TextNode -> {
            val text = resolveTextNodeText(node)
            if (text.isEmpty()) return
            // A standalone space between inline elements is a word separator, not an empty block.
            out += NovelRichTextSegment(
                text = text,
                style = inheritedStyle,
                linkUrl = inheritedLink,
            )
        }
        is Element -> {
            val tag = node.tagName().lowercase(Locale.US)
            if (tag == "br") {
                out += NovelRichTextSegment(text = "\n", style = inheritedStyle, linkUrl = inheritedLink)
                return
            }
            if (tag == "img" || tag == "rp") return
            if (tag == "rt") {
                val rtText = node.text().trim()
                if (rtText.isNotEmpty()) {
                    val wrapped = if (rtText.startsWith("(") || rtText.startsWith("\uFF08")) {
                        rtText
                    } else {
                        "($rtText)"
                    }
                    val rtStyle = resolveElementInlineStyle(
                        element = node,
                        base = inheritedStyle.copy(small = true),
                        context = context,
                    )
                    out += NovelRichTextSegment(
                        text = wrapped,
                        style = rtStyle,
                        linkUrl = inheritedLink,
                    )
                }
                return
            }

            val styled = resolveElementInlineStyle(
                element = node,
                base = inheritedStyle,
                context = context,
            )
            val link = node.attr("href").trim().takeIf { tag == "a" && it.isNotBlank() } ?: inheritedLink
            node.childNodes().forEach { child ->
                parseInlineNode(child, styled, link, out, context)
            }
        }
    }
}

private fun resolveTextNodeText(node: TextNode): String {
    val whole = node.wholeText
    if (whole.any(::isRichIndentSpaceChar)) {
        return collapseHtmlFormattingWhitespacePreservingIndent(whole)
    }
    return node.text()
}

private fun collapseHtmlFormattingWhitespacePreservingIndent(text: String): String {
    if (text.isEmpty()) return text
    val out = StringBuilder(text.length)
    var pendingHtmlSpace = false
    for (ch in text) {
        if (isHtmlFormattingWhitespace(ch)) {
            pendingHtmlSpace = true
        } else {
            if (pendingHtmlSpace) {
                out.append(' ')
                pendingHtmlSpace = false
            }
            out.append(ch)
        }
    }
    if (pendingHtmlSpace) {
        out.append(' ')
    }
    return out.toString()
}

private fun parseImageBlockFromElement(element: Element): NovelRichContentBlock.Image? {
    val tag = element.tagName().lowercase(Locale.US)
    val imageElement = when (tag) {
        "picture" -> element.selectFirst("img") ?: element.selectFirst("source")
        else -> element
    } ?: return null

    val imageUrl = parseImageUrlFromElement(imageElement) ?: return null
    val widthPx = parseRichImagePixelDimension(imageElement, "width")
        ?: parseRichImagePixelDimension(element, "width")
    val heightPx = parseRichImagePixelDimension(imageElement, "height")
        ?: parseRichImagePixelDimension(element, "height")
    return NovelRichContentBlock.Image(
        url = imageUrl,
        alt = imageElement.attr("alt")
            .ifBlank { element.attr("alt") }
            .ifBlank { null },
        widthPx = widthPx,
        heightPx = heightPx,
    )
}

internal fun parseRichImagePixelDimension(element: Element, name: String): Int? {
    val attrRaw = element.attr(name).trim().lowercase(Locale.US)
    parsePositivePixelInt(attrRaw)?.let { return it }
    val css = parseInlineCssMap(element.attr("style"))
    val cssRaw = (css[name] ?: css["max-$name"])?.substringBefore("!important")?.trim()?.lowercase(Locale.US)
    return parsePositivePixelInt(cssRaw)
}

private fun parsePositivePixelInt(raw: String?): Int? {
    if (raw.isNullOrBlank()) return null
    if (raw.endsWith("%") || raw.endsWith("em") || raw.endsWith("rem") || raw.endsWith("vw") || raw.endsWith("vh")) {
        return null
    }
    val numeric = raw.removeSuffix("px").trim()
    val value = numeric.toFloatOrNull()?.toInt() ?: return null
    return value.takeIf { it > 0 }
}

private fun parseImageUrlFromElement(element: Element): String? {
    val candidates = listOf(
        element.attr("src"),
        element.attr("data-src"),
        element.attr("data-original"),
        element.attr("data-lazy-src"),
        element.attr("data-url"),
    )
    candidates
        .asSequence()
        .map { it.trim() }
        .firstOrNull { it.isNotBlank() }
        ?.let { return it }

    val srcSet = element.attr("srcset")
        .ifBlank { element.attr("data-srcset") }
        .trim()
    if (srcSet.isBlank()) return null
    return srcSet
        .split(',')
        .asSequence()
        .map { it.trim() }
        .firstOrNull { it.isNotBlank() }
        ?.substringBefore(' ')
        ?.trim()
}

private fun applyRichStyleTag(
    base: NovelRichTextStyle,
    tag: String,
    colorAttr: String = "",
): NovelRichTextStyle {
    return when (tag) {
        "b", "strong" -> base.copy(bold = true)
        "i", "em" -> base.copy(italic = true)
        "u", "ins" -> base.copy(underline = true)
        "s", "strike", "del" -> base.copy(strikeThrough = true)
        "code", "kbd", "samp", "tt", "var" -> base.copy(monospace = true)
        "sup" -> base.copy(superscript = true, subscript = false)
        "sub" -> base.copy(subscript = true, superscript = false)
        "small" -> base.copy(small = true)
        "mark" -> base.copy(mark = true)
        "font" -> colorAttr.trim().takeIf { it.isNotBlank() }?.let { base.copy(colorCss = it) } ?: base
        else -> base
    }
}

private fun applyRichCssDeclarations(
    base: NovelRichTextStyle,
    declarations: Map<String, String>,
): NovelRichTextStyle {
    var style = base
    declarations.forEach { (key, rawValue) ->
        val value = rawValue.substringBefore("!important").trim()
        if (value.isBlank()) return@forEach
        val lower = value.lowercase(Locale.US)
        when (key) {
            "color" -> style = style.copy(colorCss = value)
            "background", "background-color" -> style = style.copy(backgroundColorCss = value)
            "font-weight" -> when {
                lower == "bold" || lower == "bolder" || lower.toIntOrNull()?.let { it >= 600 } == true -> {
                    style = style.copy(bold = true)
                }
                lower == "normal" || lower.toIntOrNull()?.let { it < 500 } == true -> {
                    style = style.copy(bold = false)
                }
            }
            "font-style" -> when (lower) {
                "italic", "oblique" -> style = style.copy(italic = true)
                "normal" -> style = style.copy(italic = false)
            }
            "font-family" -> if (
                lower.contains("mono") ||
                lower.contains("courier") ||
                lower.contains("consolas") ||
                lower.contains("menlo")
            ) {
                style = style.copy(monospace = true)
            }
            "vertical-align" -> when (lower) {
                "super" -> style = style.copy(superscript = true, subscript = false)
                "sub" -> style = style.copy(subscript = true, superscript = false)
                "baseline" -> style = style.copy(superscript = false, subscript = false)
            }
            "font-size" -> if (
                lower == "smaller" ||
                lower == "x-small" ||
                lower == "xx-small" ||
                (lower.endsWith("em") && (lower.removeSuffix("em").trim().toFloatOrNull() ?: 1f) < 0.9f) ||
                (lower.endsWith("%") && (lower.removeSuffix("%").trim().toFloatOrNull() ?: 100f) < 90f)
            ) {
                style = style.copy(small = true)
            }
            "text-decoration", "text-decoration-line" -> {
                val decorations = lower.split(WHITESPACE_REGEX).map { it.trim() }
                if ("none" in decorations) {
                    style = style.copy(underline = false, strikeThrough = false)
                } else {
                    if ("underline" in decorations) style = style.copy(underline = true)
                    if ("line-through" in decorations) style = style.copy(strikeThrough = true)
                }
            }
        }
    }
    return style
}

private fun parseInlineCssMap(raw: String): Map<String, String> {
    return raw.split(';')
        .mapNotNull { entry ->
            val idx = entry.indexOf(':')
            if (idx <= 0) return@mapNotNull null
            val key = entry.substring(0, idx).trim().lowercase(Locale.US)
            val value = entry.substring(idx + 1).trim()
            if (key.isBlank() || value.isBlank()) null else key to value
        }
        .toMap()
}

private fun mergeAdjacentRichSegments(segments: List<NovelRichTextSegment>): List<NovelRichTextSegment> {
    if (segments.isEmpty()) return emptyList()
    val merged = ArrayList<NovelRichTextSegment>(segments.size)
    segments.forEach { segment ->
        val last = merged.lastOrNull()
        if (last != null && last.style == segment.style && last.linkUrl == segment.linkUrl) {
            merged[merged.lastIndex] = last.copy(text = last.text + segment.text)
        } else {
            merged += segment
        }
    }
    return merged
}

// Android's ICU regex engine rejects a literal '}' that is not escaped (a PatternSyntaxException
// at pattern compile time), unlike the desktop JVM used by unit tests. Both braces stay escaped.
internal val richCssRuleBodyRegex = Regex("""\{([^{}]*)\}""")

private fun detectUnsupportedRichFeatures(doc: Element): Boolean {
    if (doc.select("iframe, svg").isNotEmpty()) return true
    if (doc.select("table").any(::isComplexUnsupportedTable)) return true

    fun hasUnsupportedLayout(css: String): Boolean {
        val declarations = parseInlineCssMap(css).mapValues { (_, value) ->
            value.lowercase(Locale.US).substringBefore("!important").trim()
        }
        val display = declarations["display"]
        return declarations.containsKey("position") ||
            declarations.containsKey("float") ||
            display in setOf("flex", "inline-flex", "grid", "inline-grid")
    }
    if (doc.select("[style]").any { hasUnsupportedLayout(it.attr("style")) }) return true
    return doc.select("style").any { style ->
        richCssRuleBodyRegex.findAll(style.data() + "\n" + style.wholeText()).any { match ->
            hasUnsupportedLayout(match.groupValues[1])
        }
    }
}

private val richContainerBlockTags = setOf(
    "p",
    "div",
    "article",
    "section",
    "main",
    "aside",
    "figure",
    "table",
    "h1",
    "h2",
    "h3",
    "h4",
    "h5",
    "h6",
    "blockquote",
    "ul",
    "ol",
    "li",
    "dl",
    "dt",
    "dd",
    "hr",
    "picture",
)

private val richImageBlockTags = setOf(
    "img",
    "picture",
    "source",
)

private const val RICH_IMAGE_DESCENDANT_SELECTOR = "img, picture, source"

/**
 * Inline text tags: a wrapper of these around an image stays in the inline flow, so an img inside
 * a running sentence is not torn out into its own block. Any other tag holding an image descendant
 * is an illustration wrapper and keeps its block structure.
 */
private val richInlineTextTags = setOf(
    "a",
    "abbr",
    "b",
    "bdi",
    "bdo",
    "cite",
    "code",
    "data",
    "dfn",
    "em",
    "font",
    "i",
    "kbd",
    "label",
    "mark",
    "q",
    "rp",
    "rt",
    "ruby",
    "s",
    "samp",
    "small",
    "span",
    "strike",
    "strong",
    "sub",
    "sup",
    "time",
    "u",
    "var",
)

private val paragraphLikeStyleTags = setOf(
    "p",
    "div",
    "article",
    "section",
    "main",
    "aside",
)

private fun inferParagraphLeadingIndentFromSegments(
    segments: List<NovelRichTextSegment>,
): InferredParagraphIndent? {
    if (segments.isEmpty()) return null
    val first = segments.first()
    val (indentEm, consumedChars) = parseLeadingWhitespaceIndentEm(first.text) ?: return null
    val strippedFirstText = first.text.drop(consumedChars)
    val updatedSegments = segments.toMutableList()
    if (strippedFirstText.isEmpty()) {
        updatedSegments.removeAt(0)
    } else {
        updatedSegments[0] = first.copy(text = strippedFirstText)
    }
    if (updatedSegments.isEmpty()) return null
    return InferredParagraphIndent(
        indentEm = indentEm,
        segments = updatedSegments,
    )
}

private fun parseLeadingWhitespaceIndentEm(text: String): Pair<Float, Int>? {
    if (text.isEmpty()) return null
    var index = 0
    while (index < text.length && isHtmlFormattingWhitespace(text[index])) {
        index++
    }
    val markerStart = index
    var indentEm = 0f
    while (index < text.length) {
        val char = text[index]
        val charIndent = richIndentSpaceEm(char) ?: break
        indentEm += charIndent
        index++
    }
    if (index == markerStart || indentEm < 0.5f) return null
    return indentEm to index
}

private fun trimLeadingFormattingWhitespaceFromSegments(
    segments: List<NovelRichTextSegment>,
): List<NovelRichTextSegment> {
    if (segments.isEmpty()) return segments
    val mutable = segments.toMutableList()
    while (mutable.isNotEmpty()) {
        val segment = mutable.first()
        val trimmedText = segment.text.trimStart(::isHtmlFormattingWhitespace)
        if (trimmedText.isNotEmpty()) {
            mutable[0] = segment.copy(text = trimmedText)
            break
        }
        mutable.removeAt(0)
    }
    return mutable
}

private fun trimTrailingFormattingWhitespaceFromSegments(
    segments: List<NovelRichTextSegment>,
): List<NovelRichTextSegment> {
    if (segments.isEmpty()) return segments
    val mutable = segments.toMutableList()
    var index = mutable.lastIndex
    while (index >= 0) {
        val segment = mutable[index]
        val trimmedText = segment.text.trimEnd(::isHtmlFormattingWhitespace)
        if (trimmedText.isNotEmpty()) {
            mutable[index] = segment.copy(text = trimmedText)
            break
        }
        mutable.removeAt(index)
        index--
    }
    return mutable
}

private fun hasRenderableParagraphContent(
    segments: List<NovelRichTextSegment>,
): Boolean {
    return segments.any { segment ->
        segment.text.any(::isRenderableParagraphChar)
    }
}

private fun isRenderableParagraphChar(char: Char): Boolean {
    return !isHtmlFormattingWhitespace(char) && !isRichIndentSpaceChar(char)
}

private fun isHtmlFormattingWhitespace(char: Char): Boolean {
    return char == ' ' || char == '\t' || char == '\n' || char == '\r'
}

private fun isRichIndentSpaceChar(char: Char): Boolean {
    return richIndentSpaceEm(char) != null
}

private fun richIndentSpaceEm(char: Char): Float? {
    return when (char) {
        '\u3000' -> 1f // Ideographic space.
        '\u2001', '\u2003' -> 1f // Em quad / em space.
        '\u2000', '\u2002' -> 0.5f // En quad / en space.
        '\u2004' -> 0.333f // Three-per-em space.
        '\u2005', '\u2008', '\u00A0' -> 0.25f // Four-per-em / punctuation / nbsp.
        '\u2006' -> 0.167f // Six-per-em space.
        '\u2007' -> 0.5f // Figure space (digit width; approximate as half-em).
        '\u2009' -> 0.2f // Thin space.
        '\u200A' -> 0.1f // Hair space.
        '\u205F' -> 0.222f // Medium mathematical space.
        else -> null
    }
}

private val EMPTY_RICH_PARSE_CONTEXT = NovelRichParseContext(
    selectors = emptyList(),
    inlineSelectors = emptyList(),
)

private val CSS_COMMENT_REGEX = Regex("""/\*.*?\*/""", setOf(RegexOption.DOT_MATCHES_ALL))
private val WHITESPACE_REGEX = Regex("""\s+""")
private val CSS_RGB_TOKEN_REGEX = Regex("""(?i)rgba?\([^)]+\)""")
private val CSS_HEX_TOKEN_REGEX = Regex("""#[0-9a-fA-F]{3,8}\b""")
private val CSS_SELECTOR_COMBINATOR_REGEX = Regex("""\s*[>+~]\s*|\s+""")
private val CSS_ATTRIBUTE_SELECTOR_REGEX = Regex("""\[[^\]]*\]""")
private val CSS_CLASS_ONLY_SELECTOR_REGEX = Regex("""^\.([a-z0-9_-]+)$""")
private val CSS_TAG_AND_CLASS_SELECTOR_REGEX = Regex("""^([a-z0-9_-]+)(?:\.([a-z0-9_-]+))?$""")

private val inlineStyleCssKeys = setOf(
    "color",
    "background",
    "background-color",
    "font-weight",
    "font-style",
    "font-family",
    "font-size",
    "text-decoration",
    "text-decoration-line",
    "vertical-align",
)

private val boxStyleCssKeys = setOf(
    "border",
    "border-left",
    "border-right",
    "border-top",
    "border-bottom",
    "border-width",
    "border-color",
    "border-left-color",
    "background",
    "background-color",
    "text-align",
)

private data class NovelRichParseContext(
    val selectors: List<NovelRichSelectorStyle>,
    val inlineSelectors: List<NovelRichInlineSelectorStyle> = emptyList(),
    val boxSelectors: List<NovelRichInlineSelectorStyle> = emptyList(),
)

private data class NovelRichInlineSelectorStyle(
    val selector: String,
    val tag: String?,
    val className: String?,
    val declarations: Map<String, String>,
)

private data class NovelRichSelectorStyle(
    val selector: String,
    val tag: String?,
    val className: String?,
    val style: NovelRichBlockStyle,
)

private data class NovelRichBlockStyle(
    val textAlign: NovelRichBlockTextAlign? = null,
    val firstLineIndentEm: Float? = null,
)

private data class ParsedRichBlockSelector(
    val tag: String?,
    val className: String?,
)

private data class InferredParagraphIndent(
    val indentEm: Float,
    val segments: List<NovelRichTextSegment>,
)
