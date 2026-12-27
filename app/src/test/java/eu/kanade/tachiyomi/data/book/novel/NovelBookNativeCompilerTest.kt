package eu.kanade.tachiyomi.data.book.novel

import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

class NovelBookNativeCompilerTest {

    private fun normalized(startOffset: Int = 0): NovelBookNormalizedSection =
        NovelBookChapterNormalizer.normalize(
            rawHtml = """
                <p style="text-align:center">First <b>bold</b> line</p>
                <p>Second line with <a href="https://example.org">a link</a></p>
                <hr>
                <p><img src="https://cdn.example.org/1.jpg" alt="art"></p>
            """.trimIndent(),
            chapterId = 7L,
            chapterName = "Chapter 1",
            startOffset = startOffset,
        )

    @Test
    fun `compiled blocks reuse the offsets stored in the normalized html`() {
        val section = normalized(startOffset = 1_000)
        val blocks = NovelBookNativeCompiler.compileSection(section.html, chapterId = 7L)

        // The chapter heading is a block like any other: dropping it would shift every offset after
        // it and invalidate saved reading positions.
        blocks.first().isChapterHeading shouldBe true
        blocks.first().charStart shouldBe 1_000
        blocks.all { it.chapterId == 7L } shouldBe true

        // Offsets are contiguous and cover exactly the chapter's character range.
        blocks.zipWithNext().forEach { (previous, next) ->
            next.charStart shouldBe previous.charStart + previous.charLength
        }
        val last = blocks.last()
        last.charStart + last.charLength shouldBe 1_000 + section.charCount
    }

    @Test
    fun `block kinds, styling and images survive compilation`() {
        val blocks = NovelBookNativeCompiler.compileSection(
            sectionHtml = normalized().html,
            chapterId = 7L,
            imageReferer = "https://example.org/",
        )

        blocks.map { it.kind } shouldBe listOf(
            NovelBookNativeBlockKind.HEADING,
            NovelBookNativeBlockKind.PARAGRAPH,
            NovelBookNativeBlockKind.PARAGRAPH,
            NovelBookNativeBlockKind.RULE,
            NovelBookNativeBlockKind.IMAGE,
        )
        blocks[1].align shouldBe NovelBookNativeAlign.CENTER
        blocks[1].segments.any { it.b && it.t == "bold" } shouldBe true
        blocks[2].segments.any { it.href == "https://example.org" } shouldBe true
        blocks[4].imageUrl shouldBe "https://cdn.example.org/1.jpg"
        blocks[4].imageAlt shouldBe "art"
        blocks[4].referer shouldBe "https://example.org/"
    }

    @Test
    fun `codec round trips a block through one jsonl line`() {
        val block = NovelBookNativeCompiler.compileSection(normalized().html, chapterId = 7L)[1]
        val line = NovelBookNativeCodec.encodeLine(block)

        line.contains('\n') shouldBe false
        NovelBookNativeCodec.decodeLine(line) shouldBe block
        NovelBookNativeCodec.decodeChunk(NovelBookNativeCodec.encodeLines(listOf(block, block))).size shouldBe 2
        NovelBookNativeCodec.decodeLine("{not json") shouldBe null
    }

    @Test
    fun `building a book writes a native stream that matches the html body`(@TempDir root: File) {
        val directory = NovelBookArtifact.directoryFor(root, sourceId = 1L, novelId = 2L)
        val chapters = listOf(
            NovelBookSourceChapter(id = 1L, name = "Chapter 1", url = "/1"),
            NovelBookSourceChapter(id = 2L, name = "Chapter 2", url = "/2"),
        )
        val result = NovelBookArtifactWriter(directory).build(
            request = NovelBookBuildRequest(
                sourceId = 1L,
                novelId = 2L,
                novelTitle = "Novel",
                chapterSetHash = NovelBookArtifact.chapterSetHash(chapters),
                builtAt = 0L,
            ),
            chapters = chapters,
            loadHtml = { chapter -> "<p>Body of ${chapter.name}</p><p>Second paragraph</p>" },
        )

        result.meta.nativeFormatVersion shouldBe NovelBookNativeCodec.FORMAT_VERSION
        result.meta.nativeComplete shouldBe true
        NovelBookArtifact.hasNativeStream(directory, result.meta) shouldBe true

        result.index.chapters.forEach { entry ->
            entry.nativeByteLength shouldNotBe 0
            val blocks = NovelBookArtifact.readNativeRange(
                directory = directory,
                byteStart = entry.nativeByteStart,
                byteLength = entry.nativeByteLength,
            )
            blocks.first().charStart shouldBe entry.charStart
            val last = blocks.last()
            last.charStart + last.charLength shouldBe entry.charStart + entry.charLength
            blocks.all { it.chapterId == entry.chapterId } shouldBe true
        }
    }

    @Test
    fun `an old book without a native stream can be migrated from its own body`(@TempDir root: File) {
        val directory = NovelBookArtifact.directoryFor(root, sourceId = 1L, novelId = 3L)
        val chapters = listOf(NovelBookSourceChapter(id = 1L, name = "Chapter 1", url = "/1"))
        val built = NovelBookArtifactWriter(directory).build(
            request = NovelBookBuildRequest(
                sourceId = 1L,
                novelId = 3L,
                novelTitle = "Novel",
                chapterSetHash = "hash",
                builtAt = 0L,
            ),
            chapters = chapters,
            loadHtml = { "<p>Only paragraph</p>" },
        )

        // Simulate a book compiled before the native stream existed.
        NovelBookArtifact.nativeFile(directory).delete()
        NovelBookArtifact.writeIndex(
            directory,
            NovelBookIndex(built.index.chapters.map { it.copy(nativeByteStart = 0L, nativeByteLength = 0) }),
        )
        NovelBookArtifact.writeMeta(
            directory,
            built.meta.copy(nativeFormatVersion = 0, nativeComplete = false),
        )

        NovelBookNativeMigrator.needsMigration(directory) shouldBe true
        NovelBookNativeMigrator.migrate(directory) shouldBe true
        NovelBookNativeMigrator.needsMigration(directory) shouldBe false

        val migrated = NovelBookArtifact.readIndex(directory)!!.chapters.single()
        // Offsets must be byte-for-byte the ones the original build produced, otherwise saved
        // reading positions would jump after the migration.
        migrated.charStart shouldBe built.index.chapters.single().charStart
        migrated.charLength shouldBe built.index.chapters.single().charLength
        NovelBookArtifact.readNativeRange(directory, migrated.nativeByteStart, migrated.nativeByteLength)
            .first().charStart shouldBe migrated.charStart
    }

    @Test
    fun `nested lists and multi-paragraph blockquotes compile with contiguous offsets and round trip`() {
        val section = NovelBookChapterNormalizer.normalize(
            rawHtml = """
                <ul>
                  <li>Outer bullet
                    <ol>
                      <li>Inner step one</li>
                      <li>Inner step two</li>
                    </ol>
                  </li>
                </ul>
                <blockquote>
                  <p>First quote paragraph</p>
                  <blockquote><p>Nested quote paragraph</p></blockquote>
                </blockquote>
            """.trimIndent(),
            chapterId = 9L,
            chapterName = "Chapter 9",
            startOffset = 500,
        )

        val blocks = NovelBookNativeCompiler.compileSection(section.html, chapterId = 9L)

        blocks.map { it.kind } shouldBe listOf(
            NovelBookNativeBlockKind.HEADING,
            NovelBookNativeBlockKind.LIST_ITEM,
            NovelBookNativeBlockKind.LIST_ITEM,
            NovelBookNativeBlockKind.LIST_ITEM,
            NovelBookNativeBlockKind.QUOTE,
            NovelBookNativeBlockKind.QUOTE,
        )

        blocks[1].listKind shouldBe NovelBookNativeListKind.UNORDERED
        blocks[1].depth shouldBe 0
        blocks[1].listMarker shouldBe "\u2022"
        blocks[2].listKind shouldBe NovelBookNativeListKind.ORDERED
        blocks[2].depth shouldBe 1
        blocks[2].listMarker shouldBe "1."
        blocks[3].listMarker shouldBe "2."
        blocks[4].depth shouldBe 1
        blocks[5].depth shouldBe 2

        // Offsets remain strictly contiguous and cover the full normalized chapter range.
        blocks.first().charStart shouldBe 500
        blocks.zipWithNext().forEach { (previous, next) ->
            next.charStart shouldBe previous.charStart + previous.charLength
        }
        val last = blocks.last()
        last.charStart + last.charLength shouldBe 500 + section.charCount

        // JSONL codec round-trip preserves all list and quote metadata.
        val decoded = NovelBookNativeCodec.decodeChunk(NovelBookNativeCodec.encodeLines(blocks))
        decoded shouldBe blocks

        // Legacy v1 QUOTE line without depth/list fields remains decodable.
        val legacyLine = """{"chapterId":9,"charStart":10,"charLength":5,"kind":"QUOTE","segments":[{"t":"Hello"}]}"""
        val legacyBlock = NovelBookNativeCodec.decodeLine(legacyLine)
        legacyBlock shouldNotBe null
        legacyBlock!!.kind shouldBe NovelBookNativeBlockKind.QUOTE
        legacyBlock.depth shouldBe 0
    }

    @Test
    fun `inline typography tags and ruby compile and round trip through jsonl`() {
        val section = NovelBookChapterNormalizer.normalize(
            rawHtml = """
                <p>Note<sup>1</sup> H<sub>2</sub>O <code>run()</code> <mark>vital</mark> <ruby>剣<rp>(</rp><rt>けん</rt><rp>)</rp></ruby></p>
            """.trimIndent(),
            chapterId = 11L,
            chapterName = "Chapter 11",
            startOffset = 0,
        )

        val blocks = NovelBookNativeCompiler.compileSection(section.html, chapterId = 11L)
        val paragraph = blocks[1]
        paragraph.segments.any { it.sup && it.t == "1" } shouldBe true
        paragraph.segments.any { it.sub && it.t == "2" } shouldBe true
        paragraph.segments.any { it.m && it.t == "run()" } shouldBe true
        paragraph.segments.any { it.mk && it.t == "vital" } shouldBe true
        paragraph.segments.any { it.sm && it.t == "(けん)" } shouldBe true

        val roundTripped = NovelBookNativeCodec.decodeLine(NovelBookNativeCodec.encodeLine(paragraph))
        roundTripped shouldBe paragraph
    }

    @Test
    fun `figure captions image dimensions and code blocks compile and round trip through jsonl`() {
        val section = NovelBookChapterNormalizer.normalize(
            rawHtml = """
                <figure>
                  <img src="https://cdn.example.org/icon.png" alt="Crest" width="96" height="96" />
                  <figcaption>Royal Crest</figcaption>
                </figure>
                <pre><code class="language-python">print(42)</code></pre>
            """.trimIndent(),
            chapterId = 12L,
            chapterName = "Chapter 12",
            startOffset = 0,
        )

        val blocks = NovelBookNativeCompiler.compileSection(section.html, chapterId = 12L)
        blocks.map { it.kind } shouldBe listOf(
            NovelBookNativeBlockKind.HEADING,
            NovelBookNativeBlockKind.IMAGE,
            NovelBookNativeBlockKind.CODE_BLOCK,
        )

        val image = blocks[1]
        image.imageWidthPx shouldBe 96
        image.imageHeightPx shouldBe 96
        image.captionSegments.joinToString("") { it.t } shouldBe "Royal Crest"

        val code = blocks[2]
        code.codeLanguage shouldBe "python"
        code.segments.single().t shouldBe "print(42)"

        val decoded = NovelBookNativeCodec.decodeChunk(NovelBookNativeCodec.encodeLines(blocks))
        decoded shouldBe blocks
    }

    @Test
    fun `simple html tables compile to native table blocks and round trip through jsonl`() {
        val section = NovelBookChapterNormalizer.normalize(
            rawHtml = """
                <table>
                  <caption>Skills</caption>
                  <thead><tr><th>Skill</th><th>Rank</th></tr></thead>
                  <tbody><tr><td>Fireball</td><td>A</td></tr></tbody>
                </table>
            """.trimIndent(),
            chapterId = 13L,
            chapterName = "Chapter 13",
            startOffset = 0,
        )

        val blocks = NovelBookNativeCompiler.compileSection(section.html, chapterId = 13L)
        blocks.map { it.kind } shouldBe listOf(
            NovelBookNativeBlockKind.HEADING,
            NovelBookNativeBlockKind.TABLE,
        )
        val table = blocks[1]
        table.tableCaption shouldBe "Skills"
        table.tableRows.size shouldBe 2
        table.tableRows[0].header shouldBe true
        table.tableRows[1].cells.map { it.segments.joinToString("") { s -> s.t } } shouldBe listOf("Fireball", "A")

        val roundTripped = NovelBookNativeCodec.decodeLine(NovelBookNativeCodec.encodeLine(table))
        roundTripped shouldBe table
    }

    @Test
    fun `preserves aside elements as callout blocks through normalizer and compiler`() {
        val section = NovelBookChapterNormalizer.normalize(
            rawHtml = "<aside><p>System notice</p></aside><p>After note</p>",
            chapterId = 14L,
            chapterName = "Chapter 14",
            startOffset = 0,
        )

        val blocks = NovelBookNativeCompiler.compileSection(section.html, chapterId = 14L)
        blocks.map { it.kind } shouldBe listOf(
            NovelBookNativeBlockKind.HEADING,
            NovelBookNativeBlockKind.CALLOUT,
            NovelBookNativeBlockKind.PARAGRAPH,
        )
        blocks[1].segments.joinToString("") { it.t } shouldBe "System notice"
    }

    @Test
    fun `extracts declared pixel dimensions for standalone image blocks`() {
        val section = NovelBookChapterNormalizer.normalize(
            rawHtml = """<p><img src="https://example.com/icon.png" alt="Divider" width="48" height="24" /></p>""",
            chapterId = 15L,
            chapterName = "Chapter 15",
            startOffset = 0,
        )

        val blocks = NovelBookNativeCompiler.compileSection(section.html, chapterId = 15L)
        val image = blocks.first { it.kind == NovelBookNativeBlockKind.IMAGE }
        image.imageWidthPx shouldBe 48
        image.imageHeightPx shouldBe 24
    }
}
