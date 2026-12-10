package eu.kanade.presentation.reader.novel

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.BaselineShift
import eu.kanade.tachiyomi.ui.reader.novel.BookLocator
import eu.kanade.tachiyomi.ui.reader.novel.BookSeekReason
import eu.kanade.tachiyomi.ui.reader.novel.BookSeekRequest
import eu.kanade.tachiyomi.ui.reader.novel.NovelBookLocation
import eu.kanade.tachiyomi.ui.reader.novel.NovelRichContentBlock
import eu.kanade.tachiyomi.ui.reader.novel.NovelRichTableCell
import eu.kanade.tachiyomi.ui.reader.novel.NovelRichTableRow
import eu.kanade.tachiyomi.ui.reader.novel.NovelRichTextSegment
import eu.kanade.tachiyomi.ui.reader.novel.NovelRichTextStyle
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class NovelReaderNativeHardeningTest {
    @Test
    fun `reader ink is not overridden by source colors`() {
        val text = buildNovelRichAnnotatedString(
            listOf(
                NovelRichTextSegment(
                    "A",
                    NovelRichTextStyle(bold = true, colorCss = "#121212", backgroundColorCss = "#ffffff"),
                ),
            ),
        )
        assertEquals("A", text.text)
        assertTrue(
            text.spanStyles.all {
                it.item.color == Color.Unspecified && it.item.background == Color.Unspecified
            },
        )
        assertTrue(text.spanStyles.any { it.item.fontWeight == FontWeight.Bold })
    }

    @Test
    fun `source colors can still be explicitly requested by a fidelity caller`() {
        val text = buildNovelRichAnnotatedString(
            listOf(NovelRichTextSegment("A", NovelRichTextStyle(colorCss = "#121212"))),
            preserveSourceColors = true,
        )
        assertTrue(text.spanStyles.any { it.item.color != Color.Unspecified })
    }

    @Test
    fun `contrast-safe resolver ignores neutral body ink and adapts chromatic accents for dark and light themes`() {
        // Neutral black/white/gray pasted from site CSS must not override reader ink.
        assertNull(resolveContrastSafeRichTextColor("#121212", Color.Black, Color.White))
        assertNull(resolveContrastSafeRichTextColor("#ffffff", Color.White, Color.Black))
        assertNull(resolveContrastSafeRichTextColor("gray", Color.Black, Color.White))
        assertNull(resolveContrastSafeRichBackgroundColor("#ffffff", Color.Black))

        // Dark blue on AMOLED black gets lightened so it remains readable.
        val adaptedOnDark = resolveContrastSafeRichTextColor("darkblue", Color.Black, Color.White)
        assertTrue(adaptedOnDark != null && adaptedOnDark.blue > 0.5f && adaptedOnDark.red > 0.2f)

        // Bright yellow on white gets darkened so it remains readable.
        val adaptedOnLight = resolveContrastSafeRichTextColor("yellow", Color.White, Color.Black)
        assertTrue(adaptedOnLight != null && adaptedOnLight.green < 0.7f)

        // RGB and 3-digit hex parsing works purely in Kotlin.
        assertEquals(Color(255, 0, 0), parseNovelRichCssColor("#f00"))
        assertEquals(Color(30, 144, 255), parseNovelRichCssColor("rgb(30, 144, 255)"))
    }

    @Test
    fun `rich annotated string encodes superscript subscript monospace small and mark styles`() {
        val annotated = buildNovelRichAnnotatedString(
            segments = listOf(
                NovelRichTextSegment("fn", NovelRichTextStyle(superscript = true)),
                NovelRichTextSegment("2", NovelRichTextStyle(subscript = true)),
                NovelRichTextSegment("cmd", NovelRichTextStyle(monospace = true)),
                NovelRichTextSegment("hi", NovelRichTextStyle(mark = true)),
            ),
            readerTextColor = Color.White,
            readerBackgroundColor = Color.Black,
        )
        assertTrue(annotated.spanStyles.any { it.item.baselineShift == BaselineShift.Superscript })
        assertTrue(annotated.spanStyles.any { it.item.baselineShift == BaselineShift.Subscript })
        assertTrue(annotated.spanStyles.any { it.item.fontFamily == FontFamily.Monospace })
        assertTrue(annotated.spanStyles.any { it.item.background != Color.Unspecified })
    }

    @Test
    fun `smart image scaling caps small decorative images and leaves full illustrations unconstrained`() {
        assertEquals(64, resolveRichImageMaxWidthDp(declaredWidthPx = 64, intrinsicWidthPx = null))
        assertEquals(140, resolveRichImageMaxWidthDp(declaredWidthPx = null, intrinsicWidthPx = 140))
        assertNull(resolveRichImageMaxWidthDp(declaredWidthPx = 900, intrinsicWidthPx = 1200))
        assertNull(resolveRichImageMaxWidthDp(declaredWidthPx = null, intrinsicWidthPx = 800))
    }

    @Test
    fun `wide table column widths stay bounded and scale with content length`() {
        val rows = listOf(
            NovelRichTableRow(
                cells = listOf(
                    NovelRichTableCell(listOf(NovelRichTextSegment("ID")), isHeader = true),
                    NovelRichTableCell(listOf(NovelRichTextSegment("Very Long Ability Description")), isHeader = true),
                    NovelRichTableCell(listOf(NovelRichTextSegment("Tier")), isHeader = true),
                    NovelRichTableCell(listOf(NovelRichTextSegment("Cost")), isHeader = true),
                ),
                isHeaderRow = true,
            ),
        )
        val widths = resolveRichTableColumnWidthsDp(rows = rows, columnCount = 4, fontSizeSp = 18f)
        assertEquals(4, widths.size)
        assertTrue(widths.all { it in 88..200 })
        assertTrue(widths[1] > widths[0])
    }

    @Test
    fun `e-ink mode strips chromatic source colors and uses neutral monochrome mark tint`() {
        val annotated = buildNovelRichAnnotatedString(
            segments = listOf(
                NovelRichTextSegment("colored", NovelRichTextStyle(colorCss = "#e53935")),
                NovelRichTextSegment("marked", NovelRichTextStyle(mark = true)),
            ),
            readerTextColor = Color.Black,
            readerBackgroundColor = Color.White,
            isEInkMode = true,
        )
        assertTrue(annotated.spanStyles.all { it.item.color == Color.Unspecified })
        val markBg = annotated.spanStyles.first { it.item.background != Color.Unspecified }.item.background
        assertEquals(markBg.red, markBg.green)
        assertEquals(markBg.green, markBg.blue)
    }

    private fun entries(): List<NovelBookNativeEntry> = buildNovelBookNativeEntries(
        sections = listOf(
            NovelBookNativeSection(
                sectionIndex = 0,
                blocks = listOf(NovelRichContentBlock.Paragraph(listOf(NovelRichTextSegment("x".repeat(1000))))),
            ),
        ),
        failedSectionIndices = emptyList(),
    )

    private fun request(offset: Int) = BookSeekRequest(
        id = 1L,
        locator = BookLocator(chapterId = 10L, blockIndex = 0, charOffset = offset),
        location = NovelBookLocation(sectionIndex = 0, charOffset = offset),
        reason = BookSeekReason.TableOfContents,
    )

    @Test
    fun `zero offset means start regardless of current fraction`() {
        val target = resolveNovelBookNativeSeekTarget(entries(), request(0), 0L, 0.7f)
        assertEquals(0f, requireNotNull(target).fraction)
    }

    @Test
    fun `nonzero seek keeps its requested fraction`() {
        val target = resolveNovelBookNativeSeekTarget(entries(), request(250), 0L, 0.7f)
        assertEquals(0.25f, requireNotNull(target).fraction)
    }

    @Test
    fun `applied seek is not repeated`() {
        assertNull(resolveNovelBookNativeSeekTarget(entries(), request(0), 1L, 0.7f))
    }

    @Test
    fun `CSS coordinates scale with visual viewport width`() {
        assertEquals(3.0, resolveNovelWebSelectionScale(1080, 360.0, 1f))
        assertEquals(6.0, resolveNovelWebSelectionScale(1080, 180.0, 1f))
    }

    @Test
    fun `invalid viewport uses a finite density fallback`() {
        assertEquals(2.0, resolveNovelWebSelectionScale(1080, Double.NaN, 2f))
        assertEquals(1.0, resolveNovelWebSelectionScale(0, 0.0, Float.NaN))
    }
}
