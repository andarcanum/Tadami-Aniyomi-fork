package eu.kanade.tachiyomi.ui.reader.novel

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import eu.kanade.tachiyomi.test.PersistingPreferenceStore
import eu.kanade.tachiyomi.ui.reader.novel.setting.NovelReaderPreferences
import eu.kanade.tachiyomi.ui.reader.novel.tts.NovelReaderTtsUiState
import eu.kanade.tachiyomi.ui.reader.novel.tts.NovelTtsChapterRepository
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import tachiyomi.domain.source.novel.service.NovelSourceManager
import java.io.IOException
import java.net.SocketTimeoutException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], manifest = Config.NONE)
class NovelTtsControllerFailureTest {
    private val chapterId = 9001L
    private lateinit var testScope: CoroutineScope
    private var latestUiState: NovelReaderTtsUiState = NovelReaderTtsUiState()

    @Before
    fun setup() {
        latestUiState = NovelReaderTtsUiState()
        testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
    }

    @After
    fun teardown() {
        testScope.cancel()
    }

    @Test
    fun `resolveTtsChapter catches SocketTimeoutException returns null and records errorMessage`() =
        runBlocking<Unit> {
            val controller = buildController {
                throw IOException("timeout", SocketTimeoutException("timeout"))
            }

            val resolved = controller.resolveTtsChapter(chapterId)

            resolved.shouldBeNull()
            latestUiState.errorMessage shouldBe "timeout"
        }

    @Test
    fun `resolveTtsChapter catches LinkageError returns null and records errorMessage`() =
        runBlocking<Unit> {
            val controller = buildController {
                throw NoSuchMethodError("missing ABI method")
            }

            val resolved = controller.resolveTtsChapter(chapterId)

            resolved.shouldBeNull()
            latestUiState.errorMessage shouldBe "missing ABI method"
        }

    @Test
    fun `resolveTtsChapter catches OutOfMemoryError with blank message and sets non-blank fallback`() =
        runBlocking<Unit> {
            val controller = buildController {
                throw OutOfMemoryError("   ")
            }

            val resolved = controller.resolveTtsChapter(chapterId)

            resolved.shouldBeNull()
            // Under Robolectric Config.NONE resources are absent, so fallback degrades to class name.
            latestUiState.errorMessage shouldBe "OutOfMemoryError"
        }

    @Test
    fun `resolveTtsChapter rethrows CancellationException`() =
        runBlocking<Unit> {
            val controller = buildController {
                throw CancellationException("cancelled")
            }

            var caught = false
            try {
                controller.resolveTtsChapter(chapterId)
            } catch (_: CancellationException) {
                caught = true
            }
            caught shouldBe true
        }

    private fun buildController(onLoad: suspend () -> Nothing): NovelTtsController {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val prefs = NovelReaderPreferences(PersistingPreferenceStore(), Json { encodeDefaults = true })
        val host = mockk<NovelTtsHost>(relaxed = true) {
            every { ttsScope } returns testScope
            every { ttsRefreshTtsUiState(any()) } answers { latestUiState = firstArg() }
            every { ttsSetTtsUiState(any()) } answers { latestUiState = firstArg() }
        }
        val ttsRepo = mockk<NovelTtsChapterRepository> {
            coEvery { loadChapterSnapshot(chapterId) } coAnswers { onLoad() }
        }
        val sourceManager = mockk<NovelSourceManager>(relaxed = true)
        return NovelTtsController(
            host = host,
            application = app,
            novelReaderPreferences = prefs,
            ttsChapterRepository = ttsRepo,
            sourceManager = sourceManager,
            translationQueueManager = null,
        )
    }
}
