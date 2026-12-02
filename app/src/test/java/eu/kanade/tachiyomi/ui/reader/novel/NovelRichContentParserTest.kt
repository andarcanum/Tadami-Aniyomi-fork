package eu.kanade.tachiyomi.ui.reader.novel

import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class NovelRichContentParserTest {

    @Test
    fun `rich paragraph model stores text and spans`() {
        val block = NovelRichContentBlock.Paragraph(
            segments = listOf(
                NovelRichTextSegment(
                    text = "Hello",
                    style = NovelRichTextStyle(bold = true),
                ),
            ),
        )

        (block as NovelRichContentBlock.Paragraph).segments.first().style.bold shouldBe true
    }

    @Test
    fun `parser extracts inline tags and links`() {
        val html = """
            <html><body>
            <p><strong>Bold</strong> <em>Italic</em> <a href="https://example.com">Link</a></p>
            </body></html>
        """.trimIndent()

        val result = parseNovelRichContent(html)

        result.blocks shouldHaveSize 1
        assertFalse(result.unsupportedFeaturesDetected)
        val paragraph = result.blocks.first() as NovelRichContentBlock.Paragraph
        val meaningfulSegments = paragraph.segments.filter { it.text.isNotBlank() }
        meaningfulSegments[0].style.bold shouldBe true
        meaningfulSegments[1].style.italic shouldBe true
        meaningfulSegments[2].linkUrl shouldBe "https://example.com"
        paragraph.segments.joinToString(separator = "") { it.text } shouldBe "Bold Italic Link"
    }

    @Test
    fun `parser extracts headings blockquotes and images`() {
        val html = """
            <h2>Chapter Header</h2>
            <blockquote>Quote text</blockquote>
            <img src="https://example.com/image.jpg" alt="preview" />
        """.trimIndent()

        val result = parseNovelRichContent(html)

        result.blocks shouldHaveSize 3
        assertTrue(result.blocks[0] is NovelRichContentBlock.Heading)
        assertTrue(result.blocks[1] is NovelRichContentBlock.BlockQuote)
        assertTrue(result.blocks[2] is NovelRichContentBlock.Image)
    }

    @Test
    fun `parser keeps plugin image inside paragraph container`() {
        val html = """
            <p><img src="heximg://hexnovels?ref=test-image" alt="hex" /></p>
        """.trimIndent()

        val result = parseNovelRichContent(html)

        result.blocks shouldHaveSize 1
        val image = result.blocks.first() as NovelRichContentBlock.Image
        image.url shouldBe "heximg://hexnovels?ref=test-image"
        image.alt shouldBe "hex"
    }

    @Test
    fun `parser reads image url from data-src when src is empty`() {
        val html = """
            <p><img src="" data-src="/images/ch1.webp" alt="lazy" /></p>
        """.trimIndent()

        val result = parseNovelRichContent(html)

        result.blocks shouldHaveSize 1
        val image = result.blocks.first() as NovelRichContentBlock.Image
        image.url shouldBe "/images/ch1.webp"
        image.alt shouldBe "lazy"
    }

    @Test
    fun `parser extracts lnori picture fallback image as rich image block`() {
        val html = """
            <picture>
              <source srcset="https://img.lnori.com/12040-01.jxl" type="image/jxl" />
              <source srcset="https://img.lnori.com/12040-01.avif" type="image/avif" />
              <img src="https://img.lnori.com/12040-01.jpg" alt="Cover" />
            </picture>
        """.trimIndent()

        val result = parseNovelRichContent(html)

        result.blocks shouldHaveSize 1
        val image = result.blocks.first() as NovelRichContentBlock.Image
        image.url shouldBe "https://img.lnori.com/12040-01.jpg"
        image.alt shouldBe "Cover"
    }

    @Test
    fun `parser preserves picture images between surrounding paragraphs`() {
        val html = """
            <p>Before</p>
            <picture><img src="https://img.lnori.com/insert.jpg" alt="Insert" /></picture>
            <p>After</p>
        """.trimIndent()

        val result = parseNovelRichContent(html)

        result.blocks shouldHaveSize 3
        (result.blocks[0] as NovelRichContentBlock.Paragraph).segments.single().text shouldBe "Before"
        (result.blocks[1] as NovelRichContentBlock.Image).url shouldBe "https://img.lnori.com/insert.jpg"
        (result.blocks[2] as NovelRichContentBlock.Paragraph).segments.single().text shouldBe "After"
    }

    @Test
    fun `parser keeps webtoepub illustration wrapped in figure inside image container`() {
        // WordPress/webtoepub chapters wrap illustrations as div.wp-block-image > figure > img.
        // The wrapper is neither an image tag nor a paragraph container, so the inline path used
        // to swallow the img and the rich renderer lost every illustration of such books.
        val html = """
            <p>Before</p>
            <div class="wp-block-image">
            <figure class="aligncenter size-large"><img src="../Images/0004.jpg" alt="" /></figure>
            </div>
            <p>After</p>
        """.trimIndent()

        val result = parseNovelRichContent(html)

        result.blocks shouldHaveSize 3
        (result.blocks[0] as NovelRichContentBlock.Paragraph).segments.single().text shouldBe "Before"
        (result.blocks[1] as NovelRichContentBlock.Image).url shouldBe "../Images/0004.jpg"
        (result.blocks[2] as NovelRichContentBlock.Paragraph).segments.single().text shouldBe "After"
    }

    @Test
    fun `parser falls back to picture source srcset when img is missing`() {
        val html = """
            <picture>
              <source srcset="https://img.lnori.com/12040-01.webp 1x, https://img.lnori.com/12040-01-large.webp 2x" />
            </picture>
        """.trimIndent()

        val result = parseNovelRichContent(html)

        result.blocks shouldHaveSize 1
        val image = result.blocks.first() as NovelRichContentBlock.Image
        image.url shouldBe "https://img.lnori.com/12040-01.webp"
    }

    @Test
    fun `parser preserves block text alignment from inline style`() {
        val html = """
            <p style="text-align: center">Centered text</p>
        """.trimIndent()

        val result = parseNovelRichContent(html)

        val paragraph = result.blocks.first() as NovelRichContentBlock.Paragraph
        paragraph.textAlign shouldBe NovelRichBlockTextAlign.CENTER
    }

    @Test
    fun `parser preserves first-line indent from inline style`() {
        val html = """
            <p style="text-indent: 2em">Indented text</p>
        """.trimIndent()

        val result = parseNovelRichContent(html)

        val paragraph = result.blocks.first() as NovelRichContentBlock.Paragraph
        paragraph.firstLineIndentEm shouldBe 2f
    }

    @Test
    fun `parser applies default paragraph indent from style tag`() {
        val html = """
            <html><head><style>p { text-indent: 1.5em; }</style></head><body><p>Indented by css</p></body></html>
        """.trimIndent()

        val result = parseNovelRichContent(html)

        val paragraph = result.blocks.first() as NovelRichContentBlock.Paragraph
        paragraph.firstLineIndentEm shouldBe 1.5f
    }

    @Test
    fun `parser applies paragraph class indent from style tag`() {
        val html = """
            <html><head><style>p.indent { text-indent: 24px; }</style></head><body><p class="indent">Indented by class css</p></body></html>
        """.trimIndent()

        val result = parseNovelRichContent(html)

        val paragraph = result.blocks.first() as NovelRichContentBlock.Paragraph
        paragraph.firstLineIndentEm shouldBe 1.5f
    }

    @Test
    fun `parser applies descendant paragraph class indent from style tag`() {
        val html = """
            <html><head><style>.entry p { text-indent: 2em; }</style></head><body><div class="entry"><p>Indented by descendant css</p></div></body></html>
        """.trimIndent()

        val result = parseNovelRichContent(html)

        val paragraph = result.blocks.first() as NovelRichContentBlock.Paragraph
        paragraph.firstLineIndentEm shouldBe 2f
    }

    @Test
    fun `parser applies text align from style tag`() {
        val html = """
            <html><head><style>p { text-align: justify; }</style></head><body><p>Aligned by css</p></body></html>
        """.trimIndent()

        val result = parseNovelRichContent(html)

        val paragraph = result.blocks.first() as NovelRichContentBlock.Paragraph
        paragraph.textAlign shouldBe NovelRichBlockTextAlign.JUSTIFY
    }

    @Test
    fun `parser applies default div indent from style tag`() {
        val html = """
            <html><head><style>div { text-indent: 1.5em; }</style></head><body><div>Indented div paragraph</div></body></html>
        """.trimIndent()

        val result = parseNovelRichContent(html)

        val paragraph = result.blocks.first() as NovelRichContentBlock.Paragraph
        paragraph.firstLineIndentEm shouldBe 1.5f
    }

    @Test
    fun `parser prefers inline indent over style tag indent`() {
        val html = """
            <html><head><style>p { text-indent: 1em; }</style></head><body><p style="text-indent: 3em">Inline wins</p></body></html>
        """.trimIndent()

        val result = parseNovelRichContent(html)

        val paragraph = result.blocks.first() as NovelRichContentBlock.Paragraph
        paragraph.firstLineIndentEm shouldBe 3f
    }

    @Test
    fun `parser parses text indent in pt units`() {
        val html = """
            <p style="text-indent: 24pt">Indented by pt</p>
        """.trimIndent()

        val result = parseNovelRichContent(html)

        val paragraph = result.blocks.first() as NovelRichContentBlock.Paragraph
        paragraph.firstLineIndentEm shouldBe 2f
    }

    @Test
    fun `parser infers first-line indent from leading ideographic spaces`() {
        val html = """
            <p>　　Indented by leading spaces</p>
        """.trimIndent()

        val result = parseNovelRichContent(html)

        val paragraph = result.blocks.first() as NovelRichContentBlock.Paragraph
        paragraph.firstLineIndentEm shouldBe 2f
        paragraph.segments.joinToString(separator = "") { it.text } shouldBe "Indented by leading spaces"
    }

    @Test
    fun `parser infers first-line indent from leading em spaces and trims formatting newline`() {
        val html = """
            <p>
                &emsp;&emsp;Indented by em spaces
            </p>
        """.trimIndent()

        val result = parseNovelRichContent(html)

        val paragraph = result.blocks.first() as NovelRichContentBlock.Paragraph
        paragraph.firstLineIndentEm shouldBe 2f
        paragraph.segments.joinToString(separator = "") { it.text }.trim() shouldBe "Indented by em spaces"
    }

    @Test
    fun `parser strips trailing formatting newline after inferred leading indent`() {
        val html = "<p>\n\u3000\u3000Indented by ideographic spaces\n</p>"

        val result = parseNovelRichContent(html)

        val paragraph = result.blocks.first() as NovelRichContentBlock.Paragraph
        paragraph.firstLineIndentEm shouldBe 2f
        paragraph.segments.joinToString(separator = "") { it.text } shouldBe "Indented by ideographic spaces"
    }

    @Test
    fun `parser drops whitespace-only paragraph made of indent markers`() {
        val html = "<p>&emsp;&emsp;</p><p>Visible paragraph</p>"

        val result = parseNovelRichContent(html)

        result.blocks shouldHaveSize 1
        val paragraph = result.blocks.first() as NovelRichContentBlock.Paragraph
        paragraph.segments.joinToString(separator = "") { it.text } shouldBe "Visible paragraph"
    }

    @Test
    fun `parser does not treat single leading regular space as paragraph indent`() {
        val html = """
            <p> Single leading space</p>
        """.trimIndent()

        val result = parseNovelRichContent(html)

        val paragraph = result.blocks.first() as NovelRichContentBlock.Paragraph
        paragraph.firstLineIndentEm shouldBe null
    }

    @Test
    fun `parser splits a plain text pre block into paragraphs on blank lines`() {
        // What LocalNovelSource's escapePlainTextToHtml produces for an imported .txt file:
        // the whole chapter in one <pre> with its original line structure.
        val html = "<html><body><pre style=\"white-space: pre-wrap; font-family: inherit;\">" +
            "Line one of the first paragraph.\n" +
            "Wrapped line of the same paragraph.\n" +
            "\n" +
            "Second paragraph." +
            "</pre></body></html>"

        val result = parseNovelRichContent(html)

        result.blocks shouldHaveSize 2
        val first = result.blocks[0] as NovelRichContentBlock.Paragraph
        first.segments.joinToString(separator = "") { it.text } shouldBe
            "Line one of the first paragraph.\nWrapped line of the same paragraph."
        val second = result.blocks[1] as NovelRichContentBlock.Paragraph
        second.segments.joinToString(separator = "") { it.text } shouldBe "Second paragraph."
    }

    @Test
    fun `parser splits a pre block nested in a chapter section`() {
        val html = "<section class=\"nb-chapter\"><p>Intro</p><pre>First\n\nSecond</pre></section>"

        val result = parseNovelRichContent(html)

        result.blocks shouldHaveSize 3
        (result.blocks[0] as NovelRichContentBlock.Paragraph)
            .segments.joinToString(separator = "") { it.text } shouldBe "Intro"
        (result.blocks[1] as NovelRichContentBlock.Paragraph)
            .segments.joinToString(separator = "") { it.text } shouldBe "First"
        (result.blocks[2] as NovelRichContentBlock.Paragraph)
            .segments.joinToString(separator = "") { it.text } shouldBe "Second"
    }

    @Test
    fun `parser normalizes crlf line endings inside a pre block`() {
        val html = "<pre>a\r\nb\r\n\r\nc</pre>"

        val result = parseNovelRichContent(html)

        result.blocks shouldHaveSize 2
        (result.blocks[0] as NovelRichContentBlock.Paragraph)
            .segments.joinToString(separator = "") { it.text } shouldBe "a\nb"
        (result.blocks[1] as NovelRichContentBlock.Paragraph)
            .segments.joinToString(separator = "") { it.text } shouldBe "c"
    }

    @Test
    fun `parser converts a br inside a pre block into a line break`() {
        val html = "<pre>a<br>b</pre>"

        val result = parseNovelRichContent(html)

        result.blocks shouldHaveSize 1
        (result.blocks.first() as NovelRichContentBlock.Paragraph)
            .segments.joinToString(separator = "") { it.text } shouldBe "a\nb"
    }

    @Test
    fun `parser drops whitespace-only pre content but keeps following blocks`() {
        val html = "<pre>\n \t \n</pre><p>After</p>"

        val result = parseNovelRichContent(html)

        result.blocks shouldHaveSize 1
        (result.blocks.first() as NovelRichContentBlock.Paragraph)
            .segments.joinToString(separator = "") { it.text } shouldBe "After"
    }

    @Test
    fun `parser keeps first line indentation inside a pre paragraph`() {
        val html = "<pre>    Indented opening line.\nPlain next line.</pre>"

        val result = parseNovelRichContent(html)

        result.blocks shouldHaveSize 1
        (result.blocks.first() as NovelRichContentBlock.Paragraph)
            .segments.joinToString(separator = "") { it.text } shouldBe
            "    Indented opening line.\nPlain next line."
    }

    @Test
    fun `parser flags unsupported structures for webview fallback`() {
        val iframeResult = parseNovelRichContent("""<iframe src="https://example.com/embed"></iframe>""")
        assertTrue(iframeResult.unsupportedFeaturesDetected)

        val spannedTableResult = parseNovelRichContent(
            """<table><tr><td colspan="2">Merged header</td></tr><tr><td>A</td><td>B</td></tr></table>""",
        )
        assertTrue(spannedTableResult.unsupportedFeaturesDetected)

        val nestedTableResult = parseNovelRichContent(
            """<table><tr><td><table><tr><td>Inner</td></tr></table></td></tr></table>""",
        )
        assertTrue(nestedTableResult.unsupportedFeaturesDetected)
    }

    @Test
    fun `parser reads data-o data-l and nb-title`() {
        val html = """
            <h2 class="nb-title" data-an-b="1:0" data-o="0" data-l="10">Title</h2>
            <p data-an-b="1:1" data-o="10" data-l="20">Paragraph</p>
            <blockquote data-an-b="1:2" data-o="30" data-l="15">Quote</blockquote>
            <hr data-an-b="1:3" data-o="45" data-l="1" />
            <img src="https://example.com/img.png" data-an-b="1:4" data-o="46" data-l="1" />
        """.trimIndent()

        val blocks = parseNovelRichContent(html).blocks
        blocks shouldHaveSize 5

        val heading = blocks[0] as NovelRichContentBlock.Heading
        heading.isBookChapterHeading shouldBe true
        heading.bookRange shouldBe NovelBookSourceRange(0, 10)

        val paragraph = blocks[1] as NovelRichContentBlock.Paragraph
        paragraph.bookRange shouldBe NovelBookSourceRange(10, 20)

        val quote = blocks[2] as NovelRichContentBlock.BlockQuote
        quote.bookRange shouldBe NovelBookSourceRange(30, 15)

        val hr = blocks[3] as NovelRichContentBlock.HorizontalRule
        hr.bookRange shouldBe NovelBookSourceRange(45, 1)

        val img = blocks[4] as NovelRichContentBlock.Image
        img.bookRange shouldBe NovelBookSourceRange(46, 1)
    }

    @Test
    fun `parser leaves bookRange null for ordinary markup without data attributes`() {
        val html = """
            <h2>Ordinary Title</h2>
            <p>Ordinary Paragraph</p>
        """.trimIndent()

        val blocks = parseNovelRichContent(html).blocks
        blocks shouldHaveSize 2
        val heading = blocks[0] as NovelRichContentBlock.Heading
        heading.isBookChapterHeading shouldBe false
        heading.bookRange shouldBe null
        blocks[1].bookRange shouldBe null
    }

    @Test
    fun `parser collapses raw html formatting newlines inside paragraph with nbsp indent`() {
        val html = "<p>&nbsp;My hour shift,\nconsists of me cutting\nbamboo\n  vertically.</p>"

        val result = parseNovelRichContent(html)

        result.blocks shouldHaveSize 1
        val paragraph = result.blocks.first() as NovelRichContentBlock.Paragraph
        paragraph.firstLineIndentEm shouldBe null
        paragraph.segments.joinToString(separator = "") { it.text } shouldBe
            "\u00A0My hour shift, consists of me cutting bamboo vertically."
    }

    @Test
    fun `parser collapses raw html newlines with inferred ideographic indent while keeping br newlines`() {
        val html = "<p>\u3000\u3000First\nline wraps\nhere<br>Explicit break</p>"

        val result = parseNovelRichContent(html)

        result.blocks shouldHaveSize 1
        val paragraph = result.blocks.first() as NovelRichContentBlock.Paragraph
        paragraph.firstLineIndentEm shouldBe 2f
        paragraph.segments.joinToString(separator = "") { it.text } shouldBe
            "First line wraps here\nExplicit break"
    }

    @Test
    fun `parser trims leading formatting whitespace from paragraph text`() {
        val html = "<p>\n  <span>  </span>Leading formatting spaces</p>"

        val result = parseNovelRichContent(html)

        result.blocks shouldHaveSize 1
        val paragraph = result.blocks.first() as NovelRichContentBlock.Paragraph
        paragraph.firstLineIndentEm shouldBe null
        paragraph.segments.joinToString(separator = "") { it.text } shouldBe "Leading formatting spaces"
    }

    @Test
    fun `parser preserves nested unordered lists with depth-based markers inside containers`() {
        val html = """
            <div class="chapter-body">
              <p>Inventory:</p>
              <ul>
                <li>Sword
                  <ul>
                    <li>Iron blade
                      <ul>
                        <li>Enchanted edge</li>
                      </ul>
                    </li>
                  </ul>
                </li>
                <li>Shield</li>
              </ul>
            </div>
        """.trimIndent()

        val result = parseNovelRichContent(html)

        assertFalse(result.unsupportedFeaturesDetected)
        result.blocks shouldHaveSize 5
        (result.blocks[0] as NovelRichContentBlock.Paragraph).segments.single().text shouldBe "Inventory:"

        val item0 = result.blocks[1] as NovelRichContentBlock.ListItem
        item0.kind shouldBe NovelRichListKind.UNORDERED
        item0.depth shouldBe 0
        item0.marker shouldBe "\u2022"
        item0.segments.joinToString("") { it.text } shouldBe "Sword"

        val item1 = result.blocks[2] as NovelRichContentBlock.ListItem
        item1.kind shouldBe NovelRichListKind.UNORDERED
        item1.depth shouldBe 1
        item1.marker shouldBe "\u25E6"
        item1.segments.joinToString("") { it.text } shouldBe "Iron blade"

        val item2 = result.blocks[3] as NovelRichContentBlock.ListItem
        item2.kind shouldBe NovelRichListKind.UNORDERED
        item2.depth shouldBe 2
        item2.marker shouldBe "\u25AA"
        item2.segments.joinToString("") { it.text } shouldBe "Enchanted edge"

        val item3 = result.blocks[4] as NovelRichContentBlock.ListItem
        item3.kind shouldBe NovelRichListKind.UNORDERED
        item3.depth shouldBe 0
        item3.marker shouldBe "\u2022"
        item3.segments.joinToString("") { it.text } shouldBe "Shield"
    }

    @Test
    fun `parser supports ordered list start reversed value type and list-style-type`() {
        val html = """
            <ol start="3">
              <li>Third</li>
              <li value="10">Tenth</li>
              <li>Eleventh</li>
            </ol>
            <ol type="a">
              <li>Alpha one</li>
              <li>Alpha two</li>
            </ol>
            <ol type="I" reversed>
              <li>Second roman</li>
              <li>First roman</li>
            </ol>
            <ul style="list-style-type: none">
              <li>Plain list row</li>
            </ul>
        """.trimIndent()

        val blocks = parseNovelRichContent(html).blocks
        blocks shouldHaveSize 8
        val items = blocks.map { it as NovelRichContentBlock.ListItem }
        items.map { it.marker } shouldBe listOf("3.", "10.", "11.", "a.", "b.", "II.", "I.", null)
        items.take(7).all { it.kind == NovelRichListKind.ORDERED } shouldBe true
        items.last().kind shouldBe NovelRichListKind.UNORDERED
    }

    @Test
    fun `parser keeps multi-paragraph list items and embedded images in order`() {
        val html = """
            <ul>
              <li>
                <p>Lead paragraph</p>
                <p>Continuation paragraph</p>
                <img src="https://example.com/item.png" alt="Item art" />
              </li>
            </ul>
        """.trimIndent()

        val blocks = parseNovelRichContent(html).blocks
        blocks shouldHaveSize 3

        val lead = blocks[0] as NovelRichContentBlock.ListItem
        lead.marker shouldBe "\u2022"
        lead.depth shouldBe 0
        lead.segments.joinToString("") { it.text } shouldBe "Lead paragraph"

        val cont = blocks[1] as NovelRichContentBlock.ListItem
        cont.marker shouldBe null
        cont.depth shouldBe 0
        cont.segments.joinToString("") { it.text } shouldBe "Continuation paragraph"

        val image = blocks[2] as NovelRichContentBlock.Image
        image.url shouldBe "https://example.com/item.png"
        image.alt shouldBe "Item art"
    }

    @Test
    fun `parser supports definition lists`() {
        val html = """
            <dl>
              <dt>Mana</dt>
              <dd>Arcane energy used to cast spells.</dd>
            </dl>
        """.trimIndent()

        val blocks = parseNovelRichContent(html).blocks
        blocks shouldHaveSize 2

        val term = blocks[0] as NovelRichContentBlock.ListItem
        term.kind shouldBe NovelRichListKind.DEFINITION_TERM
        term.depth shouldBe 0
        term.marker shouldBe null
        term.segments.joinToString("") { it.text } shouldBe "Mana"

        val desc = blocks[1] as NovelRichContentBlock.ListItem
        desc.kind shouldBe NovelRichListKind.DEFINITION_DESCRIPTION
        desc.depth shouldBe 1
        desc.marker shouldBe null
        desc.segments.joinToString("") { it.text } shouldBe "Arcane energy used to cast spells."
    }

    @Test
    fun `parser preserves multi-paragraph and nested blockquotes with depth`() {
        val html = """
            <blockquote>
              <p>First quoted line</p>
              <p>Second quoted line</p>
              <blockquote>
                <p>Deeply quoted line</p>
              </blockquote>
            </blockquote>
        """.trimIndent()

        val blocks = parseNovelRichContent(html).blocks
        blocks shouldHaveSize 3

        val q1 = blocks[0] as NovelRichContentBlock.BlockQuote
        val q2 = blocks[1] as NovelRichContentBlock.BlockQuote
        val q3 = blocks[2] as NovelRichContentBlock.BlockQuote

        q1.depth shouldBe 1
        q1.segments.joinToString("") { it.text } shouldBe "First quoted line"
        q2.depth shouldBe 1
        q2.segments.joinToString("") { it.text } shouldBe "Second quoted line"
        q3.depth shouldBe 2
        q3.segments.joinToString("") { it.text } shouldBe "Deeply quoted line"
    }

    @Test
    fun `annotateNovelBlockAnchors assigns dense monotonic anchors across lists and quotes`() {
        val html = """
            <p>Intro</p>
            <ul>
              <li>Item 1</li>
              <li>Item 2</li>
            </ul>
            <blockquote>
              <p>Quote A</p>
              <p>Quote B</p>
            </blockquote>
            <p>Outro</p>
        """.trimIndent()

        val annotated = annotateNovelBlockAnchors(html, chapterId = 42L)
        val blocks = parseNovelRichContent(annotated).blocks

        blocks shouldHaveSize 6
        blocks.map { it.anchor } shouldBe (0 until 6).map { NovelBlockAnchor(chapterId = 42L, blockIndex = it) }
    }

    @Test
    fun `parser extracts superscript subscript monospace small mark and font color tags`() {
        val html = """
            <p>Word<sup>[1]</sup> H<sub>2</sub>O <code>skill()</code> <small>note</small> <mark>key</mark> <font color="crimson">crit</font></p>
        """.trimIndent()

        val paragraph = parseNovelRichContent(html).blocks.single() as NovelRichContentBlock.Paragraph
        val byText = paragraph.segments.associateBy { it.text.trim() }

        byText["[1]"]!!.style.superscript shouldBe true
        byText["2"]!!.style.subscript shouldBe true
        byText["skill()"]!!.style.monospace shouldBe true
        byText["note"]!!.style.small shouldBe true
        byText["key"]!!.style.mark shouldBe true
        byText["crit"]!!.style.colorCss shouldBe "crimson"
    }

    @Test
    fun `parser formats ruby furigana without duplicating rp parentheses`() {
        val html = """
            <p><ruby>魔法<rp>(</rp><rt>まほう</rt><rp>)</rp></ruby> and <ruby>剣<rt>けん</rt></ruby></p>
        """.trimIndent()

        val paragraph = parseNovelRichContent(html).blocks.single() as NovelRichContentBlock.Paragraph
        paragraph.segments.joinToString("") { it.text } shouldBe "魔法(まほう) and 剣(けん)"
        paragraph.segments.first { it.text == "(まほう)" }.style.small shouldBe true
        paragraph.segments.first { it.text == "(けん)" }.style.small shouldBe true
        paragraph.segments.first { it.text == "魔法" }.style.small shouldBe false
    }

    @Test
    fun `parser resolves inline and paragraph CSS classes from style tag with inline override`() {
        val html = """
            <html>
            <head>
              <style>
                /* system callout style */
                .system { font-weight: bold; color: royalblue; font-family: monospace; }
                p.thought { font-style: italic; color: #3366cc; }
                .reset { font-weight: normal; }
              </style>
            </head>
            <body>
              <p class="thought">Inner voice <span class="system" style="color: crimson">[Alert]</span></p>
              <p><strong class="reset">Not bold</strong></p>
            </body>
            </html>
        """.trimIndent()

        val blocks = parseNovelRichContent(html).blocks
        blocks shouldHaveSize 2

        val first = blocks[0] as NovelRichContentBlock.Paragraph
        val voice = first.segments.first { it.text.startsWith("Inner") }
        voice.style.italic shouldBe true
        voice.style.colorCss shouldBe "#3366cc"

        val alert = first.segments.first { it.text == "[Alert]" }
        alert.style.bold shouldBe true
        alert.style.italic shouldBe true
        alert.style.monospace shouldBe true
        alert.style.colorCss shouldBe "crimson"

        val second = blocks[1] as NovelRichContentBlock.Paragraph
        second.segments.single().style.bold shouldBe false
    }

    @Test
    fun `parser turns bordered system window and aside notes into Callout blocks`() {
        val html = """
            <div style="border: 1px solid #3b82f6; background-color: #eff6ff; padding: 12px;">
              <h4>[Status Window]</h4>
              <p><strong>Name:</strong> Arthur</p>
              <p>Level: 42</p>
            </div>
            <aside>
              <p>TL Note: Sword aura term kept original.</p>
            </aside>
            <div style="border: 0; background-color: #ffffff;">
              <p>Ordinary paragraph</p>
            </div>
        """.trimIndent()

        val blocks = parseNovelRichContent(html).blocks
        blocks shouldHaveSize 3

        val card = blocks[0] as NovelRichContentBlock.Callout
        card.title shouldBe "[Status Window]"
        card.borderColorCss shouldBe "#3b82f6"
        card.backgroundColorCss shouldBe "#eff6ff"
        card.segments.joinToString("") { it.text } shouldBe "Name: Arthur\nLevel: 42"
        card.segments.first().style.bold shouldBe true

        val aside = blocks[1] as NovelRichContentBlock.Callout
        aside.segments.joinToString("") { it.text } shouldBe "TL Note: Sword aura term kept original."

        val plain = blocks[2] as NovelRichContentBlock.Paragraph
        plain.segments.single().text shouldBe "Ordinary paragraph"
    }

    @Test
    fun `parser emits CodeBlock for pre code while keeping plain pre as paragraphs`() {
        val html = """
            <pre><code class="language-kotlin">fun greet() {
    println("hi")
}</code></pre>
            <pre>Plain text chapter line one.

Plain text chapter paragraph two.</pre>
        """.trimIndent()

        val blocks = parseNovelRichContent(html).blocks
        blocks shouldHaveSize 3

        val code = blocks[0] as NovelRichContentBlock.CodeBlock
        code.language shouldBe "kotlin"
        code.code shouldBe "fun greet() {\n    println(\"hi\")\n}"

        (blocks[1] as NovelRichContentBlock.Paragraph).segments.single().text shouldBe "Plain text chapter line one."
        (blocks[2] as NovelRichContentBlock.Paragraph).segments.single().text shouldBe
            "Plain text chapter paragraph two."
    }

    @Test
    fun `parser attaches figcaption to figure image and reads declared pixel dimensions`() {
        val html = """
            <figure>
              <img src="https://example.com/map.jpg" alt="World map" width="120" height="80" />
              <figcaption>Figure 1: <em>Northern Kingdom</em></figcaption>
            </figure>
        """.trimIndent()

        val blocks = parseNovelRichContent(html).blocks
        blocks shouldHaveSize 1

        val image = blocks.single() as NovelRichContentBlock.Image
        image.url shouldBe "https://example.com/map.jpg"
        image.alt shouldBe "World map"
        image.widthPx shouldBe 120
        image.heightPx shouldBe 80
        image.caption.joinToString("") { it.text } shouldBe "Figure 1: Northern Kingdom"
        image.caption.any { it.style.italic && it.text == "Northern Kingdom" } shouldBe true
    }

    @Test
    fun `parser renders simple tables natively without triggering webview fallback`() {
        val html = """
            <table>
              <caption>Character Stats</caption>
              <thead>
                <tr><th>Stat</th><th style="text-align: right">Value</th></tr>
              </thead>
              <tbody>
                <tr><td><strong>STR</strong></td><td align="right">85</td></tr>
                <tr><td>AGI</td><td align="right">62</td></tr>
              </tbody>
            </table>
        """.trimIndent()

        val result = parseNovelRichContent(html)

        assertFalse(result.unsupportedFeaturesDetected)
        result.blocks shouldHaveSize 1
        val table = result.blocks.single() as NovelRichContentBlock.Table
        table.caption shouldBe "Character Stats"
        table.rows shouldHaveSize 3
        table.rows[0].isHeaderRow shouldBe true
        table.rows[0].cells.map { it.segments.joinToString("") { s -> s.text } } shouldBe listOf("Stat", "Value")
        table.rows[0].cells[1].textAlign shouldBe NovelRichBlockTextAlign.RIGHT
        table.rows[1].isHeaderRow shouldBe false
        table.rows[1].cells[0].segments.single().style.bold shouldBe true
        table.rows[1].cells[1].textAlign shouldBe NovelRichBlockTextAlign.RIGHT
        table.rows[2].cells.map { it.segments.joinToString("") { s -> s.text } } shouldBe listOf("AGI", "62")
    }

    @Test
    fun `parser ignores neutral or transparent backgrounds and bottom borders for callout eligibility`() {
        val html = """
            <div style="background-color: rgba(0, 0, 0, 0);"><p>Transparent wrapper</p></div>
            <div style="background-color: #fafafa;"><p>Off-white wrapper</p></div>
            <div style="background-color: #121212;"><p>Dark page wrapper</p></div>
            <p style="border-bottom: 1px solid #cccccc;">Underlined paragraph</p>
        """.trimIndent()

        val blocks = parseNovelRichContent(html).blocks
        blocks shouldHaveSize 4
        blocks.all { it is NovelRichContentBlock.Paragraph } shouldBe true
        blocks.map { (it as NovelRichContentBlock.Paragraph).segments.single().text } shouldBe listOf(
            "Transparent wrapper",
            "Off-white wrapper",
            "Dark page wrapper",
            "Underlined paragraph",
        )
    }

    @Test
    fun `parser preserves nested paragraph breaks inside callouts and table cells`() {
        val html = """
            <div class="system-box">
              <div class="inner">
                <p>HP: 100</p>
                <p>MP: 50</p>
              </div>
            </div>
            <table>
              <tr>
                <td><p>Fireball</p><p>Deals 50 damage</p></td>
                <td>Rank A</td>
              </tr>
            </table>
        """.trimIndent()

        val blocks = parseNovelRichContent(html).blocks
        blocks shouldHaveSize 2

        val callout = blocks[0] as NovelRichContentBlock.Callout
        callout.segments.joinToString("") { it.text } shouldBe "HP: 100\nMP: 50"

        val table = blocks[1] as NovelRichContentBlock.Table
        table.rows.single().cells[0].segments.joinToString("") { it.text } shouldBe "Fireball\nDeals 50 damage"
    }

    @Test
    fun `parser ignores media-scoped CSS rules and preserves tables inside blockquotes and lists`() {
        val html = """
            <style>
              @media print {
                .note { color: crimson; background-color: #eff6ff; }
              }
              .visible { font-weight: bold; }
            </style>
            <div class="note"><p>Not a print callout</p></div>
            <p class="visible">Bold paragraph</p>
            <blockquote>
              <p>Quoted intro</p>
              <table><tr><td>Key</td><td>Val</td></tr></table>
            </blockquote>
            <ul>
              <li>List intro
                <table><tr><td>A</td><td>B</td></tr></table>
              </li>
            </ul>
        """.trimIndent()

        val blocks = parseNovelRichContent(html).blocks
        (blocks[0] as NovelRichContentBlock.Paragraph).segments.single().style.colorCss shouldBe null
        (blocks[1] as NovelRichContentBlock.Paragraph).segments.single().style.bold shouldBe true
        blocks.count { it is NovelRichContentBlock.Table } shouldBe 2
    }
}
