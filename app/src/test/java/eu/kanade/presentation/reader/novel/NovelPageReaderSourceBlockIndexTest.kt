package eu.kanade.presentation.reader.novel

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import eu.kanade.tachiyomi.ui.reader.novel.setting.TextAlign
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import org.junit.Test

class NovelPageReaderSourceBlockIndexTest {

    @Test
    fun `plain page pagination preserves original source block index`() {
        val pages = paginatePlainPageBlocks(
            measurement = ReaderTextMeasurement.APPROXIMATE,
            textBlocks = listOf(
                PlainPageReaderTextBlock(
                    sourceBlockIndex = 3,
                    text = "Delta epsilon zeta.",
                ),
            ),
            paragraphSpacingPx = 0,
            widthPx = 1080,
            heightPx = 1920,
            textSizePx = 48f,
            lineHeightMultiplier = 1.3f,
            typeface = null,
            textAlign = TextAlign.LEFT,
            forceParagraphIndent = false,
            chapterTitle = null,
        )

        pages.single().single().blockIndex shouldBe 3

        val renderBlocks = buildPlainPageRenderBlocks(
            page = pages.single(),
            textBlocks = listOf(
                PlainPageReaderTextBlock(
                    sourceBlockIndex = 3,
                    text = "Delta epsilon zeta.",
                ),
            ),
            paragraphSpacingPx = 0,
            forceParagraphIndent = false,
            chapterTitle = null,
        )

        renderBlocks.single().sourceBlockIndex shouldBe 3
    }

    @Test
    fun `plain render block slicing clamps shortened blocks and skips missing blocks`() {
        val shortenedBlockText = "A".repeat(247)
        val tailBlockText = "B".repeat(20)
        val page = listOf(
            PlainPageSlice.Text(blockIndex = 0, range = TextPageRange(0, 17), spacingBeforePx = 0),
            PlainPageSlice.Image(blockIndex = 1, imageUrl = "https://example.com/1.png", contentDescription = "img1"),
            PlainPageSlice.Text(blockIndex = 2, range = TextPageRange(0, 261), spacingBeforePx = 12),
            PlainPageSlice.Text(blockIndex = 3, range = TextPageRange(0, 21), spacingBeforePx = 12),
            PlainPageSlice.Image(blockIndex = 4, imageUrl = "https://example.com/2.png", contentDescription = "img2"),
        )
        val updatedBlocks = listOf(
            PlainPageReaderTextBlock(sourceBlockIndex = 2, text = shortenedBlockText),
            PlainPageReaderTextBlock(sourceBlockIndex = 3, text = tailBlockText),
        )

        val renderBlocks = buildPlainPageRenderBlocks(
            page = page,
            textBlocks = updatedBlocks,
            paragraphSpacingPx = 0,
            forceParagraphIndent = false,
            chapterTitle = null,
        )
        renderBlocks.map { it.sourceBlockIndex to it.text.length } shouldBe listOf(2 to 247, 3 to 20)
        renderBlocks[0].spacingBeforePx shouldBe 0
        renderBlocks[1].spacingBeforePx shouldBe 12

        val normalized = normalizePageReaderContentPages(
            useRichPageReader = false,
            plainPages = listOf(page),
            richPages = emptyList(),
            plainTextBlocks = updatedBlocks,
            richBlockTexts = emptyList(),
            paragraphSpacingPx = 0,
            forceParagraphIndent = false,
            chapterTitle = null,
        )
        val blocks = normalized.single().blocks
        blocks shouldHaveSize 4
        (blocks[0] as NovelPageContentBlock.Image).imageUrl shouldBe "https://example.com/1.png"
        (blocks[1] as NovelPageContentBlock.Plain).sourceBlockIndex shouldBe 2
        (blocks[1] as NovelPageContentBlock.Plain).text shouldBe shortenedBlockText
        (blocks[2] as NovelPageContentBlock.Plain).sourceBlockIndex shouldBe 3
        (blocks[2] as NovelPageContentBlock.Plain).text shouldBe tailBlockText
        (blocks[3] as NovelPageContentBlock.Image).imageUrl shouldBe "https://example.com/2.png"
    }

    @Test
    fun `rich render block slicing clamps out-of-bounds ranges and skips missing blocks`() {
        val shortenedBlockText = "R".repeat(20)
        val slices = listOf(
            RichPageSlice.Text(blockIndex = 0, range = TextRangeFallback.of(0, 14), spacingBeforePx = 0),
            RichPageSlice.Image(
                sourceBlockIndex = 1,
                imageUrl = "https://example.com/rich.png",
                contentDescription = "r",
            ),
            RichPageSlice.Text(blockIndex = 2, range = TextRangeFallback.of(0, 21), spacingBeforePx = 8),
        )
        val blockTexts = listOf(
            RichPageBlockText(
                sourceBlockIndex = 2,
                text = AnnotatedString(shortenedBlockText),
                firstLineIndentEm = null,
            ),
        )

        val renderBlocks = buildRichPageRenderBlocks(
            page = slices.filterIsInstance<RichPageSlice.Text>(),
            blockTexts = blockTexts,
            paragraphSpacingPx = 0,
            chapterTitle = null,
        )
        renderBlocks.single().sourceBlockIndex shouldBe 2
        renderBlocks.single().text.text shouldBe shortenedBlockText
        renderBlocks.single().spacingBeforePx shouldBe 0

        val normalized = normalizePageReaderContentPages(
            useRichPageReader = true,
            plainPages = emptyList(),
            richPages = listOf(slices),
            plainTextBlocks = emptyList(),
            richBlockTexts = blockTexts,
            paragraphSpacingPx = 0,
            forceParagraphIndent = false,
            chapterTitle = null,
        )
        val blocks = normalized.single().blocks
        blocks shouldHaveSize 2
        (blocks[0] as NovelPageContentBlock.Image).imageUrl shouldBe "https://example.com/rich.png"
        (blocks[1] as NovelPageContentBlock.Rich).text.text shouldBe shortenedBlockText
    }

    @Test
    fun `resolveActivePlainPagePagination keeps snapshot paired and promotes matching cache`() {
        val oldBlocks = listOf(
            PlainPageReaderTextBlock(sourceBlockIndex = 0, text = "Chapter 1 Heading"),
            PlainPageReaderTextBlock(sourceBlockIndex = 1, text = "First paragraph body."),
        )
        val oldPages = listOf(
            listOf(
                PlainPageSlice.Text(blockIndex = 0, range = TextPageRange(0, 17), spacingBeforePx = 0),
                PlainPageSlice.Text(blockIndex = 1, range = TextPageRange(0, 21), spacingBeforePx = 8),
            ),
        )
        val newBlocks = listOf(
            PlainPageReaderTextBlock(sourceBlockIndex = 1, text = "Updated shorter."),
        )
        val newPages = listOf(
            listOf(PlainPageSlice.Text(blockIndex = 1, range = TextPageRange(0, 16), spacingBeforePx = 0)),
        )
        val state = PlainPagePaginationResult(
            chapterId = 10L,
            textBlocks = oldBlocks,
            pages = oldPages,
            completed = true,
        )

        val matched = resolveActivePlainPagePagination(
            state = state,
            currentChapterId = 10L,
            currentTextBlocks = oldBlocks,
            promotedFromCache = null,
        )
        matched.pages shouldBe oldPages
        matched.textBlocks shouldBe oldBlocks
        matched.completed shouldBe true

        val staleSameChapterNoCache = resolveActivePlainPagePagination(
            state = state,
            currentChapterId = 10L,
            currentTextBlocks = newBlocks,
            promotedFromCache = null,
        )
        staleSameChapterNoCache.pages shouldBe oldPages
        staleSameChapterNoCache.textBlocks shouldBe oldBlocks
        staleSameChapterNoCache.completed shouldBe false
        normalizePageReaderContentPages(
            useRichPageReader = false,
            plainPages = staleSameChapterNoCache.pages,
            richPages = emptyList(),
            plainTextBlocks = staleSameChapterNoCache.textBlocks,
            richBlockTexts = emptyList(),
            paragraphSpacingPx = 0,
            forceParagraphIndent = false,
            chapterTitle = null,
        ).single().blocks shouldHaveSize 2

        val cachedNew = CachedChapterPagePagination.Plain(
            chapterId = 10L,
            chapterName = "Chapter 1",
            layoutKey = sampleLayoutKey(),
            textBlocks = newBlocks,
            imageBlocks = emptyList(),
            pages = newPages,
        )
        val promoted = resolveActivePlainPagePagination(
            state = state,
            currentChapterId = 10L,
            currentTextBlocks = newBlocks,
            promotedFromCache = cachedNew,
        )
        promoted.pages shouldBe newPages
        promoted.textBlocks shouldBe newBlocks
        promoted.completed shouldBe true

        val differentChapterNoCache = resolveActivePlainPagePagination(
            state = state,
            currentChapterId = 11L,
            currentTextBlocks = newBlocks,
            promotedFromCache = null,
        )
        differentChapterNoCache.pages.shouldBeEmpty()
        differentChapterNoCache.textBlocks shouldBe newBlocks
        differentChapterNoCache.completed shouldBe false
    }

    private fun sampleLayoutKey(): PagePaginationLayoutKey {
        return PagePaginationLayoutKey(
            showPageChapterTitle = true,
            fontSize = 18f,
            lineHeight = 1.5f,
            margin = 16,
            textAlign = TextAlign.LEFT,
            preserveSourceTextAlignInNative = true,
            paragraphSpacing = 8,
            forceParagraphIndent = false,
            bionicReading = false,
            forceBoldText = false,
            forceItalicText = false,
            richNativeRendererExperimental = true,
            hyphenationEnabled = false,
            layoutTextAlign = TextAlign.LEFT,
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
            fontScale = 1f,
            textSelectable = true,
        )
    }

    private object TextRangeFallback {
        fun of(start: Int, endExclusive: Int): TextPageRange = TextPageRange(start, endExclusive)
    }
}
