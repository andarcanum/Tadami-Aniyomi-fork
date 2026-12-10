package eu.kanade.presentation.reader.novel

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import eu.kanade.tachiyomi.ui.reader.novel.NovelBlockAnchor
import eu.kanade.tachiyomi.ui.reader.novel.NovelRichBlockTextAlign
import eu.kanade.tachiyomi.ui.reader.novel.NovelRichContentBlock
import eu.kanade.tachiyomi.ui.reader.novel.NovelRichListKind
import eu.kanade.tachiyomi.ui.reader.novel.NovelRichTextSegment
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import eu.kanade.tachiyomi.ui.reader.novel.setting.TextAlign as ReaderTextAlign

class NovelPagePaginationCacheTest {

    private fun layoutKey(
        fontSize: Float = 18f,
        showPageChapterTitle: Boolean = true,
        fontScale: Float = 1f,
    ): PagePaginationLayoutKey {
        return PagePaginationLayoutKey(
            showPageChapterTitle = showPageChapterTitle,
            fontSize = fontSize,
            lineHeight = 1.5f,
            margin = 16,
            textAlign = ReaderTextAlign.LEFT,
            preserveSourceTextAlignInNative = true,
            paragraphSpacing = 8,
            forceParagraphIndent = false,
            bionicReading = false,
            forceBoldText = false,
            forceItalicText = false,
            richNativeRendererExperimental = true,
            hyphenationEnabled = false,
            layoutTextAlign = ReaderTextAlign.LEFT,
            composeTypeface = null,
            chapterTitleTypeface = null,
            viewportSize = IntSize(1080, 2200),
            contentPaddingPx = 8.dp,
            spreadContentPaddingPx = 24,
            statusBarTopPadding = 24.dp,
            navigationBarHeightPx = 48,
            spreadColumns = 1,
            spreadCutoutLeftPx = 0,
            spreadCutoutRightPx = 0,
            densityScale = 3f,
            fontScale = fontScale,
            textSelectable = true,
        )
    }

    @Test
    fun `promotes cached plain pagination when chapter and layout match`() {
        val cache = NovelPagePaginationCache()
        val key = layoutKey()
        val textBlocks = listOf(
            PlainPageReaderTextBlock(sourceBlockIndex = 0, text = "Глава 2"),
            PlainPageReaderTextBlock(sourceBlockIndex = 1, text = "Текст главы."),
        )
        val pages = listOf(
            listOf(PlainPageSlice.Text(blockIndex = 0, range = TextPageRange(0, 7), spacingBeforePx = 0)),
        )
        cache.put(
            CachedChapterPagePagination.Plain(
                chapterId = 20L,
                chapterName = "Глава 2",
                layoutKey = key,
                textBlocks = textBlocks,
                imageBlocks = emptyList(),
                pages = pages,
            ),
        )

        val hit = cache.getPlain(
            chapterId = 20L,
            chapterName = "Глава 2",
            layoutKey = key,
            textBlocks = textBlocks,
            imageBlocks = emptyList(),
        )
        hit.shouldNotBeNull()
        hit.pages shouldBe pages

        // Layout change (fontSize or system fontScale) must invalidate the cached entry.
        cache.getPlain(
            chapterId = 20L,
            chapterName = "Глава 2",
            layoutKey = layoutKey(fontSize = 20f),
            textBlocks = textBlocks,
            imageBlocks = emptyList(),
        ).shouldBeNull()
        cache.getPlain(
            chapterId = 20L,
            chapterName = "Глава 2",
            layoutKey = layoutKey(fontScale = 1.3f),
            textBlocks = textBlocks,
            imageBlocks = emptyList(),
        ).shouldBeNull()

        // Translated text differing from preview must miss safely instead of risking range mismatch.
        val translatedBlocks = listOf(
            PlainPageReaderTextBlock(sourceBlockIndex = 0, text = "Chapter 2"),
            PlainPageReaderTextBlock(sourceBlockIndex = 1, text = "Translated chapter text."),
        )
        cache.getPlain(
            chapterId = 20L,
            chapterName = "Глава 2",
            layoutKey = key,
            textBlocks = translatedBlocks,
            imageBlocks = emptyList(),
        ).shouldBeNull()
    }

    @Test
    fun `promotes cached rich pagination even when active blocks carry TTS anchors`() {
        val cache = NovelPagePaginationCache()
        val key = layoutKey()
        val previewBlocks = listOf(
            IndexedValue(
                index = 0,
                value = NovelRichContentBlock.Heading(
                    level = 1,
                    segments = listOf(NovelRichTextSegment(text = "Глава 3")),
                    anchor = null,
                ),
            ),
            IndexedValue(
                index = 1,
                value = NovelRichContentBlock.Paragraph(
                    segments = listOf(NovelRichTextSegment(text = "Абзац текста.")),
                    textAlign = NovelRichBlockTextAlign.JUSTIFY,
                    anchor = null,
                ),
            ),
        )
        val activeAnchoredBlocks = listOf(
            IndexedValue(
                index = 0,
                value = NovelRichContentBlock.Heading(
                    level = 1,
                    segments = listOf(NovelRichTextSegment(text = "Глава 3")),
                    anchor = NovelBlockAnchor(chapterId = 30L, blockIndex = 0),
                ),
            ),
            IndexedValue(
                index = 1,
                value = NovelRichContentBlock.Paragraph(
                    segments = listOf(NovelRichTextSegment(text = "Абзац текста.")),
                    textAlign = NovelRichBlockTextAlign.JUSTIFY,
                    anchor = NovelBlockAnchor(chapterId = 30L, blockIndex = 1),
                ),
            ),
        )
        val pagination = MixedRichPagePagination(
            blockTexts = listOf(
                RichPageBlockText(
                    sourceBlockIndex = 0,
                    text = AnnotatedString("Глава 3"),
                    firstLineIndentEm = null,
                ),
            ),
            pages = listOf(
                listOf(RichPageSlice.Text(blockIndex = 0, range = TextPageRange(0, 7), spacingBeforePx = 0)),
            ),
        )

        cache.put(
            CachedChapterPagePagination.Rich(
                chapterId = 30L,
                chapterName = "Глава 3",
                layoutKey = key,
                richBlocks = previewBlocks,
                pagination = pagination,
            ),
        )

        val hit = cache.getRich(
            chapterId = 30L,
            chapterName = "Глава 3",
            layoutKey = key,
            richBlocks = activeAnchoredBlocks,
        )
        hit.shouldNotBeNull()
        hit.pagination shouldBe pagination
    }

    @Test
    fun `evicts eldest entries beyond cache capacity`() {
        val cache = NovelPagePaginationCache(maxEntries = 2)
        val key = layoutKey()
        fun entry(id: Long) = CachedChapterPagePagination.Plain(
            chapterId = id,
            chapterName = "Глава $id",
            layoutKey = key,
            textBlocks = emptyList(),
            imageBlocks = emptyList(),
            pages = emptyList(),
        )

        cache.put(entry(1L))
        cache.put(entry(2L))
        cache.put(entry(3L))

        cache.getPlain(1L, "Глава 1", key, emptyList(), emptyList()).shouldBeNull()
        cache.getPlain(2L, "Глава 2", key, emptyList(), emptyList()).shouldNotBeNull()
        cache.getPlain(3L, "Глава 3", key, emptyList(), emptyList()).shouldNotBeNull()
    }

    @Test
    fun `page reader auto-scroll stops at final even-page landscape spread`() {
        val target = PageReaderAutoScrollTarget(
            currentPageIndex = { 8 },
            pageCount = { 10 },
            characterCount = { 420 },
            onStepPage = {},
            spreadColumns = { 2 },
        )
        target.canScrollForward() shouldBe false

        val earlierSpread = PageReaderAutoScrollTarget(
            currentPageIndex = { 6 },
            pageCount = { 10 },
            characterCount = { 420 },
            onStepPage = {},
            spreadColumns = { 2 },
        )
        earlierSpread.canScrollForward() shouldBe true
    }

    @Test
    fun `native scroll restore decodes saved WebView progress percent proportionally`() {
        val restored = resolveInitialNativeReaderIndex(
            nativeLastSavedIndex = 0,
            savedPageReaderProgress = null,
            itemCount = 101,
            savedWebProgressPercent = 50,
        )
        restored shouldBe 50
    }

    @Test
    fun `character counts resolve slices by sourceBlockIndex when blocks are filtered`() {
        val plainBlocks = listOf(
            PlainPageReaderTextBlock(sourceBlockIndex = 2, text = "Hello world"),
            PlainPageReaderTextBlock(sourceBlockIndex = 5, text = "Second"),
        )
        val plainPage = listOf(
            PlainPageSlice.Text(blockIndex = 2, range = TextPageRange(0, 11)),
            PlainPageSlice.Text(blockIndex = 5, range = TextPageRange(0, 6)),
        )
        plainPageReaderCharacterCount(plainPage, plainBlocks) shouldBe 17

        val richBlocks = listOf(
            RichPageBlockText(sourceBlockIndex = 3, text = AnnotatedString("Rich block"), firstLineIndentEm = null),
        )
        val richPage = listOf(
            RichPageSlice.Text(blockIndex = 3, range = TextPageRange(0, 10)),
        )
        richPageReaderCharacterCount(richPage, richBlocks) shouldBe 10
    }

    @Test
    fun `rich page block builder maps nested list items and blockquotes with hanging indents`() {
        val listBlock = NovelRichContentBlock.ListItem(
            segments = listOf(NovelRichTextSegment(text = "Nested item text")),
            kind = NovelRichListKind.ORDERED,
            depth = 2,
            marker = "12.",
        )
        val builtList = buildRichPageReaderBlockText(listBlock, sourceBlockIndex = 4)
        builtList.text.text shouldBe "Nested item text"
        builtList.listMarker shouldBe "12."
        builtList.firstLineIndentEm shouldBe null
        builtList.startIndentDp shouldBe (8 + 2 * 16 + 30)

        // Continuation slice on a later page keeps hanging indent but omits repeated marker.
        val continuationRenderBlocks = buildRichPageRenderBlocks(
            page = listOf(
                RichPageSlice.Text(blockIndex = 4, range = TextPageRange(7, 16), spacingBeforePx = 0),
            ),
            blockTexts = listOf(builtList),
            paragraphSpacingPx = 12,
        )
        continuationRenderBlocks.single().listMarker shouldBe null
        continuationRenderBlocks.single().startIndentDp shouldBe builtList.startIndentDp

        val nestedQuote = NovelRichContentBlock.BlockQuote(
            segments = listOf(NovelRichTextSegment(text = "Nested quote")),
            depth = 2,
        )
        val builtQuote = buildRichPageReaderBlockText(nestedQuote, sourceBlockIndex = 5)
        builtQuote.isBlockQuote shouldBe true
        builtQuote.blockQuoteDepth shouldBe 2
        builtQuote.startIndentDp shouldBe 24

        val callout = NovelRichContentBlock.Callout(
            title = "[Notice]",
            segments = listOf(NovelRichTextSegment(text = "Quest accepted")),
        )
        val builtCallout = buildRichPageReaderBlockText(callout, sourceBlockIndex = 6)
        builtCallout.text.text shouldBe "[Notice]\nQuest accepted"
        builtCallout.startIndentDp shouldBe 14

        val code = NovelRichContentBlock.CodeBlock(
            code = "x = 1",
            language = "py",
        )
        val builtCode = buildRichPageReaderBlockText(code, sourceBlockIndex = 7)
        builtCode.text.text shouldBe "[PY]\nx = 1"
        builtCode.fontSizeMultiplier shouldBe 0.86f

        val table = NovelRichContentBlock.Table(
            caption = "Stats",
            rows = listOf(
                eu.kanade.tachiyomi.ui.reader.novel.NovelRichTableRow(
                    cells = listOf(
                        eu.kanade.tachiyomi.ui.reader.novel.NovelRichTableCell(
                            segments = listOf(NovelRichTextSegment("HP")),
                        ),
                        eu.kanade.tachiyomi.ui.reader.novel.NovelRichTableCell(
                            segments = listOf(NovelRichTextSegment("100")),
                        ),
                    ),
                ),
            ),
        )
        val builtTable = buildRichPageReaderBlockText(table, sourceBlockIndex = 8)
        builtTable.text.text shouldBe "Stats\nHP: 100"
        builtTable.fontSizeMultiplier shouldBe 0.90f
    }

    @Test
    fun `rich page block builder scales ordered list gutter for large fonts and uses monochrome mark on e-ink`() {
        val listBlock = NovelRichContentBlock.ListItem(
            segments = listOf(NovelRichTextSegment(text = "Large font item")),
            kind = NovelRichListKind.ORDERED,
            depth = 0,
            marker = "12.",
        )
        val defaultIndent = buildRichPageReaderBlockText(listBlock, fontSizeDp = 18).startIndentDp
        val largeFontIndent = buildRichPageReaderBlockText(listBlock, fontSizeDp = 36).startIndentDp
        (largeFontIndent > defaultIndent) shouldBe true

        val markedParagraph = NovelRichContentBlock.Paragraph(
            segments = listOf(
                NovelRichTextSegment(
                    text = "highlighted",
                    style = eu.kanade.tachiyomi.ui.reader.novel.NovelRichTextStyle(mark = true),
                ),
            ),
        )
        val eInkBlock = buildRichPageReaderBlockText(markedParagraph, isEInkMode = true)
        val bg = eInkBlock.text.spanStyles.single().item.background
        bg.red shouldBe bg.green
        bg.green shouldBe bg.blue
    }
}
