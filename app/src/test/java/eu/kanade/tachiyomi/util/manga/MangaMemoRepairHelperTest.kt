package eu.kanade.tachiyomi.util.manga

import dev.mihon.injekt.patchInjekt
import eu.kanade.domain.entries.manga.interactor.UpdateManga
import eu.kanade.tachiyomi.extension.manga.MangaExtensionManager
import eu.kanade.tachiyomi.source.CatalogueSource
import eu.kanade.tachiyomi.source.model.MangasPage
import eu.kanade.tachiyomi.source.model.SManga
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import tachiyomi.domain.entries.manga.model.Manga
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.InjektScope
import uy.kohesive.injekt.api.addSingleton

class MangaMemoRepairHelperTest {

    private lateinit var source: CatalogueSource
    private lateinit var updateManga: UpdateManga
    private lateinit var previousInjekt: InjektScope

    @BeforeEach
    fun setUp() {
        MangaMemoRepairHelper.resetForTests()
        previousInjekt = Injekt
        patchInjekt()
        source = mockk()
        every { source.id } returns 1L
        every { source.name } returns "Asura Scans"
        val extensionManager = mockk<MangaExtensionManager>()
        every { extensionManager.getLibVersionForSource(1L) } returns 1.6
        Injekt.addSingleton<MangaExtensionManager>(extensionManager)
        updateManga = mockk()
        coEvery { updateManga.await(any()) } returns true
    }

    @AfterEach
    fun tearDown() {
        MangaMemoRepairHelper.resetForTests()
        Injekt = previousInjekt
    }

    @Test
    fun `non-memo source is negative cached across different mangas`() {
        coEvery { source.getSearchManga(any(), any(), any()) } returns MangasPage(
            listOf(
                SManga.create().apply {
                    url = "/other"
                    title = "Other"
                },
            ),
            hasNextPage = false,
        )

        val first = runBlocking {
            MangaMemoRepairHelper.getOrRepairMangaRequest(manga(10L, "First"), source, updateManga)
        }
        val second = runBlocking {
            MangaMemoRepairHelper.getOrRepairMangaRequest(manga(11L, "Second"), source, updateManga)
        }

        first.memo.isEmpty() shouldBe true
        second.memo.isEmpty() shouldBe true
        MangaMemoRepairHelper.sourcesWithoutMemo.contains(1L) shouldBe true
        coVerify(exactly = 1) { source.getSearchManga(any(), any(), any()) }
    }

    @Test
    fun `manga without memo is attempted only once per session`() {
        coEvery { source.getSearchManga(any(), any(), any()) } returns MangasPage(
            emptyList(),
            hasNextPage = false,
        )
        val target = manga(20L, "Target")

        repeat(2) {
            runBlocking {
                MangaMemoRepairHelper.getOrRepairMangaRequest(target, source, updateManga)
            }
        }

        MangaMemoRepairHelper.attemptedMangaKeys.contains("1:20") shouldBe true
        MangaMemoRepairHelper.sourcesWithoutMemo.isEmpty() shouldBe true
        coVerify(exactly = 1) { source.getSearchManga(any(), any(), any()) }
    }

    @Test
    fun `matched memo is persisted and returned on the request`() {
        val repairedMemo = JsonObject(mapOf("slug" to JsonPrimitive("repaired-slug")))
        val candidate = SManga.create().apply {
            url = "/manga/30"
            title = "Target"
            memo = repairedMemo
        }
        coEvery { source.getSearchManga(any(), any(), any()) } returns MangasPage(
            listOf(candidate),
            hasNextPage = false,
        )

        val request = runBlocking {
            MangaMemoRepairHelper.getOrRepairMangaRequest(manga(30L, "Target"), source, updateManga)
        }

        request.memo shouldBe repairedMemo
        coVerify(exactly = 1) {
            updateManga.await(match { it.id == 30L && it.memo == repairedMemo })
        }
    }

    @Test
    fun `CancellationException is rethrown instead of swallowed`() {
        val cancellation = CancellationException("stop repair")
        coEvery { source.getSearchManga(any(), any(), any()) } throws cancellation

        val thrown = assertThrows(CancellationException::class.java) {
            runBlocking {
                MangaMemoRepairHelper.getOrRepairMangaRequest(manga(40L, "Cancel"), source, updateManga)
            }
        }

        assertEquals(cancellation.message, thrown.message)
        coVerify(exactly = 0) { updateManga.await(any()) }
    }

    private fun manga(id: Long, title: String): Manga = Manga.create().copy(
        id = id,
        source = 1L,
        url = "/manga/$id",
        title = title,
        memo = JsonObject(emptyMap()),
    )
}
