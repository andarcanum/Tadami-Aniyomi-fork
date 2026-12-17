package eu.kanade.tachiyomi.ui.reader.novel

import eu.kanade.presentation.reader.novel.NovelReaderTtsChapterHandoffPolicy
import eu.kanade.tachiyomi.ui.reader.novel.tts.NovelTtsChapterModel
import eu.kanade.tachiyomi.ui.reader.novel.tts.NovelTtsChapterSource
import eu.kanade.tachiyomi.ui.reader.novel.tts.NovelTtsPlaybackSpeaker
import eu.kanade.tachiyomi.ui.reader.novel.tts.NovelTtsPlaybackState
import eu.kanade.tachiyomi.ui.reader.novel.tts.NovelTtsResolvedChapter
import eu.kanade.tachiyomi.ui.reader.novel.tts.NovelTtsSegment
import eu.kanade.tachiyomi.ui.reader.novel.tts.NovelTtsSessionCheckpoint
import eu.kanade.tachiyomi.ui.reader.novel.tts.NovelTtsSessionController
import eu.kanade.tachiyomi.ui.reader.novel.tts.NovelTtsTextSource
import eu.kanade.tachiyomi.ui.reader.novel.tts.NovelTtsUtterance
import eu.kanade.tachiyomi.ui.reader.novel.tts.NovelTtsWordTokenizer
import eu.kanade.tachiyomi.ui.reader.novel.tts.SharedNovelTtsSessionStore
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test

class NovelTtsControllerHandoffTest {

    @AfterEach
    fun tearDown() {
        NovelReaderTtsChapterHandoffPolicy.clear()
        SharedNovelTtsSessionStore.clearCheckpointSync()
    }

    @Test
    fun `shutdown clears shared session only when no chapter handoff is pending`() {
        shouldClearTtsSessionOnShutdown(preserveHandoffSession = true).shouldBeFalse()
        shouldClearTtsSessionOnShutdown(preserveHandoffSession = false).shouldBeTrue()
    }

    @Test
    fun `restore requests audio focus only for non-paused checkpoint`() {
        shouldRequestAudioFocusForTtsRestore(null).shouldBeFalse()
        shouldRequestAudioFocusForTtsRestore(checkpoint(paused = true)).shouldBeFalse()
        shouldRequestAudioFocusForTtsRestore(checkpoint(paused = false)).shouldBeTrue()
    }

    @Test
    fun `pending handoff preserves shared checkpoint across controller replacement for paused session`() {
        runBlocking<Unit> {
            val source = chapterSource(
                resolvedChapter(1L, nextChapterId = 2L),
                resolvedChapter(2L),
            )
            val outgoing = NovelTtsSessionController(
                chapterSource = source,
                speaker = NoOpSpeaker(),
                sessionStore = SharedNovelTtsSessionStore,
            )
            outgoing.startFromCurrentPosition(
                chapterId = 1L,
                utteranceId = "c1-u0",
                preferTranslatedText = false,
                autoAdvanceChapter = true,
            )
            outgoing.onUtteranceCompleted("c1-u0")
            outgoing.pause()

            NovelReaderTtsChapterHandoffPolicy.markPendingRestore(2L)
            val preserve = NovelReaderTtsChapterHandoffPolicy.hasAnyPendingRestore()
            preserve.shouldBeTrue()
            if (shouldClearTtsSessionOnShutdown(preserve)) {
                outgoing.stopSyncWithoutSpeaker()
            }

            outgoing.state.value.playbackState shouldBe NovelTtsPlaybackState.PAUSED
            val saved = SharedNovelTtsSessionStore.loadCheckpoint()
            shouldRequestAudioFocusForTtsRestore(saved).shouldBeFalse()

            val incoming = NovelTtsSessionController(
                chapterSource = source,
                speaker = NoOpSpeaker(),
                sessionStore = SharedNovelTtsSessionStore,
            )
            incoming.restoreFromCheckpoint()
            incoming.state.value.playbackState shouldBe NovelTtsPlaybackState.PAUSED
            incoming.state.value.session?.chapterId shouldBe 2L
        }
    }

    @Test
    fun `real exit shutdown without pending handoff clears shared checkpoint synchronously`() {
        runBlocking<Unit> {
            val controller = NovelTtsSessionController(
                chapterSource = chapterSource(resolvedChapter(1L)),
                speaker = NoOpSpeaker(),
                sessionStore = SharedNovelTtsSessionStore,
            )
            controller.startFromCurrentPosition(
                chapterId = 1L,
                utteranceId = "c1-u0",
                preferTranslatedText = false,
                autoAdvanceChapter = true,
            )

            val preserve = NovelReaderTtsChapterHandoffPolicy.hasAnyPendingRestore()
            preserve.shouldBeFalse()
            if (shouldClearTtsSessionOnShutdown(preserve)) {
                controller.stopSyncWithoutSpeaker()
            }

            controller.state.value.playbackState shouldBe NovelTtsPlaybackState.IDLE
            SharedNovelTtsSessionStore.loadCheckpoint() shouldBe null
        }
    }

    private fun checkpoint(paused: Boolean) = NovelTtsSessionCheckpoint(
        chapterId = 2L,
        utteranceId = "c2-u0",
        segmentId = "c2-s0",
        wordIndex = 0,
        textSource = NovelTtsTextSource.ORIGINAL,
        autoAdvanceChapter = true,
        paused = paused,
    )

    private fun chapterSource(vararg chapters: NovelTtsResolvedChapter): NovelTtsChapterSource {
        val byId = chapters.associateBy { it.chapterId }
        return object : NovelTtsChapterSource {
            override suspend fun loadChapter(chapterId: Long): NovelTtsResolvedChapter? = byId[chapterId]
        }
    }

    private fun resolvedChapter(chapterId: Long, nextChapterId: Long? = null): NovelTtsResolvedChapter {
        val text = "Chapter $chapterId text"
        val utterance = NovelTtsUtterance(
            id = "c$chapterId-u0",
            segmentId = "c$chapterId-s0",
            text = text,
            sourceBlockIndex = 0,
            wordRanges = NovelTtsWordTokenizer.tokenize(text),
        )
        val model = NovelTtsChapterModel(
            chapterId = chapterId,
            chapterTitle = "Chapter $chapterId",
            segments = listOf(
                NovelTtsSegment(
                    id = "c$chapterId-s0",
                    chapterId = chapterId,
                    text = text,
                    sourceBlockIndex = 0,
                    firstUtteranceIndex = 0,
                    lastUtteranceIndex = 0,
                    wordRangeCount = utterance.wordRanges.size,
                ),
            ),
            utterances = listOf(utterance),
        )
        return NovelTtsResolvedChapter(
            chapterId = chapterId,
            nextChapterId = nextChapterId,
            originalModel = model,
            translatedModel = null,
        )
    }

    private class NoOpSpeaker : NovelTtsPlaybackSpeaker {
        override suspend fun speak(utterance: NovelTtsUtterance, flushQueue: Boolean, startWordIndex: Int) = Unit
        override fun stop() = Unit
    }
}
