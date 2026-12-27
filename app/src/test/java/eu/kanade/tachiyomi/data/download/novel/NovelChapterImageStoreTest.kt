package eu.kanade.tachiyomi.data.download.novel

import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

class NovelChapterImageStoreTest {

    @field:TempDir
    lateinit var tempDir: Path

    @Test
    fun `putImage and findByUrl canonicalize http fragments and return stored file`() {
        val store = NovelChapterImageStore(tempDir.resolve("images").toFile())
        val bytes = byteArrayOf(1, 2, 3, 4)

        val hash = store.putImage("https://cdn.example.com/a/b.jpg#frag", bytes, "image/jpeg; charset=utf-8")

        hash shouldNotBe null
        store.hasUrl("https://cdn.example.com/a/b.jpg") shouldBe true
        val stored = store.findByUrl("https://cdn.example.com/a/b.jpg#other")
        stored shouldNotBe null
        stored!!.mimeType shouldBe "image/jpeg"
        stored.file.readBytes() shouldBe bytes
    }

    @Test
    fun `shared image blob survives deleting one chapter until last referencing chapter is deleted`() {
        val store = NovelChapterImageStore(tempDir.resolve("images").toFile())
        val sharedUrl = "https://cdn.example.com/shared.png"
        val uniqueUrl = "https://cdn.example.com/unique.png"
        val sharedHash = store.putImage(sharedUrl, byteArrayOf(10, 20, 30), "image/png")!!
        val uniqueHash = store.putImage(uniqueUrl, byteArrayOf(40, 50), "image/png")!!

        store.replaceChapterRefs(novelId = 1L, chapterId = 100L, hashes = setOf(sharedHash, uniqueHash))
        store.replaceChapterRefs(novelId = 1L, chapterId = 101L, hashes = setOf(sharedHash))

        store.deleteChapters(novelId = 1L, chapterIds = listOf(100L))

        store.hasUrl(uniqueUrl) shouldBe false
        store.hasUrl(sharedUrl) shouldBe true

        store.deleteChapters(novelId = 1L, chapterIds = listOf(101L))

        store.hasUrl(sharedUrl) shouldBe false
        store.getTotalSize() shouldBe 0L
    }

    @Test
    fun `replaceChapterRefs prunes removed hashes that are no longer referenced`() {
        val store = NovelChapterImageStore(tempDir.resolve("images").toFile())
        val oldUrl = "https://cdn.example.com/old.jpg"
        val newUrl = "https://cdn.example.com/new.jpg"
        val oldHash = store.putImage(oldUrl, byteArrayOf(1, 2, 3), "image/jpeg")!!
        val newHash = store.putImage(newUrl, byteArrayOf(4, 5, 6, 7), "image/jpeg")!!

        store.replaceChapterRefs(novelId = 2L, chapterId = 200L, hashes = setOf(oldHash))
        store.hasUrl(oldUrl) shouldBe true

        store.replaceChapterRefs(novelId = 2L, chapterId = 200L, hashes = setOf(newHash))

        store.hasUrl(oldUrl) shouldBe false
        store.hasUrl(newUrl) shouldBe true
        store.getNovelSize(2L) shouldBe 4L
    }

    @Test
    fun `pinChapterImagesForBook preserves blobs across deleteChapters and deleteNovel until unpinBookImages`() {
        val store = NovelChapterImageStore(tempDir.resolve("images").toFile())
        val url = "https://cdn.example.com/book-img.webp"
        val hash = store.putImage(url, byteArrayOf(7, 8, 9, 10, 11), "image/webp")!!

        store.replaceChapterRefs(novelId = 3L, chapterId = 300L, hashes = setOf(hash))
        store.pinChapterImagesForBook(novelId = 3L, chapterIds = listOf(300L))

        store.deleteChapters(novelId = 3L, chapterIds = listOf(300L))
        store.hasUrl(url) shouldBe true

        store.deleteNovel(novelId = 3L)
        store.hasUrl(url) shouldBe true
        store.getNovelSize(3L) shouldBe 5L

        store.unpinBookImages(novelId = 3L)
        store.hasUrl(url) shouldBe false
        store.getTotalSize() shouldBe 0L
    }

    @Test
    fun `getNovelSize counts distinct blobs across chapters and getTotalSize sums all blobs`() {
        val store = NovelChapterImageStore(tempDir.resolve("images").toFile())
        val hashA = store.putImage("https://cdn.example.com/a.jpg", ByteArray(100) { 1 }, "image/jpeg")!!
        val hashB = store.putImage("https://cdn.example.com/b.jpg", ByteArray(250) { 2 }, "image/jpeg")!!
        val hashC = store.putImage("https://cdn.example.com/c.jpg", ByteArray(50) { 3 }, "image/jpeg")!!

        store.replaceChapterRefs(novelId = 10L, chapterId = 1L, hashes = setOf(hashA, hashB))
        store.replaceChapterRefs(novelId = 10L, chapterId = 2L, hashes = setOf(hashB))
        store.replaceChapterRefs(novelId = 20L, chapterId = 3L, hashes = setOf(hashC))

        store.getNovelSize(10L) shouldBe 350L
        store.getNovelSize(20L) shouldBe 50L
        store.getTotalSize() shouldBe 400L
    }

    @Test
    fun `deleteChapters does not prune an in-flight pinned blob of another chapter`() {
        val store = NovelChapterImageStore(tempDir.resolve("images").toFile())
        val url = "https://cdn.example.com/shared.jpg"
        val hash = store.putImage(url, byteArrayOf(1, 2, 3, 4), "image/jpeg")!!
        store.replaceChapterRefs(novelId = 1L, chapterId = 2L, hashes = setOf(hash))

        store.pinInFlight(hash)
        store.deleteChapters(novelId = 1L, chapterIds = listOf(2L))
        store.hasUrl(url) shouldBe true

        store.replaceChapterRefs(novelId = 1L, chapterId = 1L, hashes = setOf(hash))
        store.unpinInFlight(listOf(hash))
        store.hasUrl(url) shouldBe true
    }

    @Test
    fun `findByUrl and hasUrl self-heal corrupted blob and keep valid svg with doctype`() {
        val store = NovelChapterImageStore(tempDir.resolve("images").toFile())
        val badUrl = "https://cdn.example.com/poisoned.jpg"
        store.putImage(badUrl, """{"error":"forbidden"}""".toByteArray(), "image/jpeg")
        store.hasUrl(badUrl) shouldBe false
        store.findByUrl(badUrl) shouldBe null

        val svgWithDoctype = """
            <?xml version="1.0" encoding="UTF-8"?>
            <!DOCTYPE svg PUBLIC "-//W3C//DTD SVG 1.1//EN" "http://www.w3.org/Graphics/SVG/1.1/DTD/svg11.dtd">
            <svg xmlns="http://www.w3.org/2000/svg"></svg>
        """.trimIndent()
        val svgUrl = "https://cdn.example.com/ok.svg"
        store.putImage(svgUrl, svgWithDoctype.toByteArray(), "image/svg+xml")
        store.hasUrl(svgUrl) shouldBe true
        store.findByUrl(svgUrl)?.mimeType shouldBe "image/svg+xml"
    }

    @Test
    fun `putAlias resolves through target without doubling size and preserves gc refs`() {
        val store = NovelChapterImageStore(tempDir.resolve("images").toFile())
        val targetUrl = "https://cdn.example.com/art-2x.jpg"
        val aliasUrl = "https://cdn.example.com/art-1x.jpg"
        val bytes = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 1, 2, 3, 4)

        val targetHash = store.putImage(targetUrl, bytes, "image/jpeg")!!
        val aliasHash = store.putAlias(aliasUrl, targetHash)!!
        store.replaceChapterRefs(novelId = 1L, chapterId = 10L, hashes = setOf(targetHash, aliasHash))

        store.hasUrl(aliasUrl) shouldBe true
        store.findByUrl(aliasUrl)?.mimeType shouldBe "image/jpeg"
        store.resolveStoredHashes(aliasUrl) shouldBe listOf(targetHash, aliasHash)
        store.getNovelSize(1L) shouldBe bytes.size.toLong()
        store.getTotalSize() shouldBe bytes.size.toLong()

        // Chapter 2 also references both hashes from resolveStoredHashes; deleting chapter 1 keeps blob.
        store.replaceChapterRefs(novelId = 1L, chapterId = 11L, hashes = store.resolveStoredHashes(aliasUrl)!!.toSet())
        store.deleteChapters(novelId = 1L, chapterIds = listOf(10L))
        store.findByUrl(aliasUrl)?.mimeType shouldBe "image/jpeg"

        // Deleting chapter 2 prunes both blob and alias.
        store.deleteChapters(novelId = 1L, chapterIds = listOf(11L))
        store.hasUrl(targetUrl) shouldBe false
        store.hasUrl(aliasUrl) shouldBe false
        store.getTotalSize() shouldBe 0L
    }

    @Test
    fun `alias self-heals when target blob is missing or corrupted`() {
        val store = NovelChapterImageStore(tempDir.resolve("images").toFile())
        val targetUrl = "https://cdn.example.com/corrupt-2x.jpg"
        val aliasUrl = "https://cdn.example.com/corrupt-1x.jpg"

        val targetHash = store.putImage(targetUrl, """{"error":"bad"}""".toByteArray(), "image/jpeg")!!
        store.putAlias(aliasUrl, targetHash)

        store.findByUrl(aliasUrl) shouldBe null
        store.hasUrl(aliasUrl) shouldBe false
        store.hasUrl(targetUrl) shouldBe false

        // Missing target blob also cleans up alias.
        store.putAlias("https://cdn.example.com/dangling.jpg", "deadbeef".repeat(8))
        store.hasUrl("https://cdn.example.com/dangling.jpg") shouldBe false
    }

    @Test
    fun `overwritten alias keeps new target alive for older chapter and prunes it once unreferenced`() {
        val store = NovelChapterImageStore(tempDir.resolve("images").toFile())
        val bytes2 = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 2, 2)
        val bytes3 = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 3, 3, 3)

        val h2x = store.putImage("https://cdn.example.com/img-2x.jpg", bytes2, "image/jpeg")!!
        val h1x = store.putAlias("https://cdn.example.com/img-1x.jpg", h2x)!!
        store.replaceChapterRefs(novelId = 1L, chapterId = 1L, hashes = setOf(h2x, h1x))

        // Chapter 2 overwrites img-1x.jpg alias to point at img-3x.jpg.
        val h3x = store.putImage("https://cdn.example.com/img-3x.jpg", bytes3, "image/jpeg")!!
        store.putAlias("https://cdn.example.com/img-1x.jpg", h3x)
        store.replaceChapterRefs(novelId = 1L, chapterId = 2L, hashes = setOf(h3x, h1x))

        // Deleting chapter 2 must keep h3x alive because chapter 1's h1x.alias now targets h3x.
        store.deleteChapters(novelId = 1L, chapterIds = listOf(2L))
        store.findByUrl("https://cdn.example.com/img-1x.jpg")?.file?.readBytes()?.size shouldBe bytes3.size

        // Deleting chapter 1 must prune h2x, h1x.alias, and the now-unreferenced h3x blob.
        store.deleteChapters(novelId = 1L, chapterIds = listOf(1L))
        store.hasUrl("https://cdn.example.com/img-1x.jpg") shouldBe false
        store.hasUrl("https://cdn.example.com/img-2x.jpg") shouldBe false
        store.hasUrl("https://cdn.example.com/img-3x.jpg") shouldBe false
        store.getTotalSize() shouldBe 0L
    }
}
