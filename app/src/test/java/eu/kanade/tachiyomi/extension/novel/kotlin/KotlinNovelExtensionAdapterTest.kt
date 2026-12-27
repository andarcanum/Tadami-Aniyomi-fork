package eu.kanade.tachiyomi.extension.novel.kotlin

import eu.kanade.tachiyomi.novelsource.model.SNovelChapter
import eu.kanade.tachiyomi.source.CatalogueSource
import eu.kanade.tachiyomi.source.model.FilterList
import eu.kanade.tachiyomi.source.model.MangasPage
import eu.kanade.tachiyomi.source.model.Page
import eu.kanade.tachiyomi.source.model.SChapter
import eu.kanade.tachiyomi.source.model.SManga
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.io.IOException
import java.util.concurrent.atomic.AtomicInteger

class KotlinNovelExtensionAdapterTest {

    @Test
    fun `getChapterText rethrows CancellationException from getPageList`() {
        runTest {
            val fetchCalls = AtomicInteger(0)
            val source = fakeCatalogueSource(
                onGetPageList = { throw CancellationException("cancelled list") },
                onFetchPageText = {
                    fetchCalls.incrementAndGet()
                    "should not run"
                },
            ).asKotlinNovelCatalogueSource("test.plugin")

            assertThrows<CancellationException> {
                source.getChapterText(chapter("/ch/1"))
            }
            fetchCalls.get() shouldBe 0
        }
    }

    @Test
    fun `getChapterText rethrows CancellationException from fetchPageText on multi-page chapter`() {
        runTest {
            val fetchCalls = AtomicInteger(0)
            val source = fakeCatalogueSource(
                onGetPageList = { listOf(Page(0, "/p/0"), Page(1, "/p/1")) },
                onFetchPageText = {
                    fetchCalls.incrementAndGet()
                    throw CancellationException("cancelled page")
                },
            ).asKotlinNovelCatalogueSource("test.plugin")

            assertThrows<CancellationException> {
                source.getChapterText(chapter("/ch/1"))
            }
            fetchCalls.get() shouldBe 1
        }
    }

    @Test
    fun `getChapterText does not retry fetchPageText twice on single-page chapter failure`() {
        runTest {
            val fetchCalls = AtomicInteger(0)
            val source = fakeCatalogueSource(
                onGetPageList = { listOf(Page(0, "/p/0")) },
                onFetchPageText = {
                    fetchCalls.incrementAndGet()
                    throw IOException("timeout")
                },
            ).asKotlinNovelCatalogueSource("test.plugin")

            assertThrows<IOException> {
                source.getChapterText(chapter("/ch/1"))
            }
            fetchCalls.get() shouldBe 1
        }
    }

    @Test
    fun `getChapterText rethrows first error without refetching first page when all pages fail`() {
        runTest {
            val fetchCalls = AtomicInteger(0)
            val source = fakeCatalogueSource(
                onGetPageList = { listOf(Page(0, "/p/0"), Page(1, "/p/1")) },
                onFetchPageText = { page ->
                    fetchCalls.incrementAndGet()
                    throw IOException("fail-${page.index}")
                },
            ).asKotlinNovelCatalogueSource("test.plugin")

            val thrown = assertThrows<IOException> {
                source.getChapterText(chapter("/ch/1"))
            }
            thrown.message shouldBe "fail-0"
            fetchCalls.get() shouldBe 2
        }
    }

    @Test
    fun `getChapterText returns remaining text when one page fails on multi-page chapter`() {
        runTest {
            val source = fakeCatalogueSource(
                onGetPageList = { listOf(Page(0, "/p/0"), Page(1, "/p/1")) },
                onFetchPageText = { page ->
                    if (page.index == 0) {
                        throw IOException("page 0 failed")
                    } else {
                        "page 1 content"
                    }
                },
            ).asKotlinNovelCatalogueSource("test.plugin")

            source.getChapterText(chapter("/ch/1")) shouldBe "page 1 content"
        }
    }

    @Test
    fun `getChapterText returns empty without refetching when all pages are blank`() {
        runTest {
            val fetchCalls = AtomicInteger(0)
            val source = fakeCatalogueSource(
                onGetPageList = { listOf(Page(0, "/p/0"), Page(1, "/p/1")) },
                onFetchPageText = {
                    fetchCalls.incrementAndGet()
                    "   "
                },
            ).asKotlinNovelCatalogueSource("test.plugin")

            source.getChapterText(chapter("/ch/1")) shouldBe ""
            fetchCalls.get() shouldBe 2
        }
    }

    private fun chapter(url: String): SNovelChapter = SNovelChapter.create().apply {
        this.url = url
        name = "Chapter 1"
    }

    private fun fakeCatalogueSource(
        onGetPageList: suspend (SChapter) -> List<Page>,
        onFetchPageText: suspend (Page) -> String,
    ): CatalogueSource = object : CatalogueSource {
        override val id: Long = 42L
        override val name: String = "Fake"
        override val lang: String = "en"
        override val supportsLatest: Boolean = false

        override suspend fun getPopularManga(page: Int): MangasPage = MangasPage(emptyList(), false)

        override suspend fun getSearchManga(page: Int, query: String, filters: FilterList): MangasPage =
            MangasPage(emptyList(), false)

        override suspend fun getLatestUpdates(page: Int): MangasPage = MangasPage(emptyList(), false)

        override fun getFilterList(): FilterList = FilterList()

        override suspend fun getMangaDetails(manga: SManga): SManga = manga

        override suspend fun getChapterList(manga: SManga): List<SChapter> = emptyList()

        override suspend fun getPageList(chapter: SChapter): List<Page> = onGetPageList(chapter)

        override suspend fun fetchPageText(page: Page): String = onFetchPageText(page)
    }
}
