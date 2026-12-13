package eu.kanade.tachiyomi.ui.reader.novel

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class NovelTtsTranslationGateAndAutoStartTest {

    @Test
    fun `tts does not block when preferTranslated is on but chapter was never translated`() {
        shouldBlockTtsForMissingTranslation(
            preferTranslated = true,
            hasTranslatedModel = false,
            isTranslating = false,
            isTranslationVisible = false,
            hasPartialTranslation = false,
        ) shouldBe false
    }

    @Test
    fun `tts does not block when translation flag leaked visible but chapter has no partial translation`() {
        shouldBlockTtsForMissingTranslation(
            preferTranslated = true,
            hasTranslatedModel = false,
            isTranslating = false,
            isTranslationVisible = true,
            hasPartialTranslation = false,
        ) shouldBe false
    }

    @Test
    fun `tts blocks when translation is actively running and translated model is not ready`() {
        shouldBlockTtsForMissingTranslation(
            preferTranslated = true,
            hasTranslatedModel = false,
            isTranslating = true,
            isTranslationVisible = false,
            hasPartialTranslation = false,
        ) shouldBe true
    }

    @Test
    fun `tts blocks when user is viewing a partial translation`() {
        shouldBlockTtsForMissingTranslation(
            preferTranslated = true,
            hasTranslatedModel = false,
            isTranslating = false,
            isTranslationVisible = true,
            hasPartialTranslation = true,
        ) shouldBe true
    }

    @Test
    fun `tts does not block when translated model is ready`() {
        shouldBlockTtsForMissingTranslation(
            preferTranslated = true,
            hasTranslatedModel = true,
            isTranslating = true,
            isTranslationVisible = true,
            hasPartialTranslation = true,
        ) shouldBe false
    }

    @Test
    fun `english auto-translate rejects russian source such as RanobeLib even with English profile`() {
        shouldAutoTranslateEnglishChapter(
            sourceLang = "ru",
            targetLang = "Russian",
            profileSourceLang = "English",
            sampleTextBlocks = listOf("Глава 38. Он открыл дверь и шагнул внутрь тёмного коридора."),
        ) shouldBe false
    }

    @Test
    fun `english auto-translate rejects russian source even when chapter has English intro words`() {
        shouldAutoTranslateEnglishChapter(
            sourceLang = "ru",
            targetLang = "Russian",
            profileSourceLang = "English",
            sampleTextBlocks = listOf("Status Window: Level 42, HP 1000. System notification."),
        ) shouldBe false
    }

    @Test
    fun `english auto-translate triggers for English source with English text`() {
        shouldAutoTranslateEnglishChapter(
            sourceLang = "en",
            targetLang = "Russian",
            profileSourceLang = "English",
            sampleTextBlocks = listOf("Chapter 38. He opened the door and stepped into the dark corridor."),
        ) shouldBe true
    }

    @Test
    fun `english auto-translate rejects English source when chapter text is actually Russian`() {
        shouldAutoTranslateEnglishChapter(
            sourceLang = "en",
            targetLang = "Russian",
            profileSourceLang = "English",
            sampleTextBlocks = listOf("Глава 38. Он открыл дверь и шагнул внутрь тёмного коридора."),
        ) shouldBe false
    }

    @Test
    fun `english auto-translate handles multi-language sources by inspecting chapter text`() {
        shouldAutoTranslateEnglishChapter(
            sourceLang = "all",
            targetLang = "Russian",
            profileSourceLang = "English",
            sampleTextBlocks = listOf("Глава 38. Он открыл дверь и шагнул внутрь тёмного коридора."),
        ) shouldBe false

        shouldAutoTranslateEnglishChapter(
            sourceLang = "all",
            targetLang = "Russian",
            profileSourceLang = "English",
            sampleTextBlocks = listOf("Chapter 38. He opened the door and stepped into the dark corridor."),
        ) shouldBe true
    }

    @Test
    fun `english auto-translate skips when target language is also English`() {
        shouldAutoTranslateEnglishChapter(
            sourceLang = "en",
            targetLang = "English",
            profileSourceLang = "English",
            sampleTextBlocks = listOf("Chapter 38. He opened the door and stepped into the dark corridor."),
        ) shouldBe false
    }
}
