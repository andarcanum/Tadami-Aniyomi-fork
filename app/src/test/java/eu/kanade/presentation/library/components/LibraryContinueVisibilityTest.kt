package eu.kanade.presentation.library.components

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class LibraryContinueVisibilityTest {

    @Test
    fun `continue action remains available with positive remaining count`() {
        shouldShowContinueViewingAction(
            hasContinueAction = true,
            remainingCount = 5L,
        ) shouldBe true
    }

    @Test
    fun `continue action is hidden when remaining count is zero`() {
        shouldShowContinueViewingAction(
            hasContinueAction = true,
            remainingCount = 0L,
        ) shouldBe false
    }

    @Test
    fun `continue action is hidden when callback is absent`() {
        shouldShowContinueViewingAction(
            hasContinueAction = false,
            remainingCount = 5L,
        ) shouldBe false
    }

    @Test
    fun `aurora library badge is hidden when unread badge is disabled and no other badge applies`() {
        hasVisibleAuroraLibraryBadge(
            downloadCount = 0L,
            remainingCount = 8L,
            showUnreadBadge = false,
            isLocal = false,
            sourceLanguage = "",
        ) shouldBe false
    }

    @Test
    fun `aurora library badge remains visible when unread badge is disabled but another badge applies`() {
        hasVisibleAuroraLibraryBadge(
            downloadCount = 2L,
            remainingCount = 8L,
            showUnreadBadge = false,
            isLocal = false,
            sourceLanguage = "",
        ) shouldBe true
        hasVisibleAuroraLibraryBadge(
            downloadCount = 0L,
            remainingCount = 8L,
            showUnreadBadge = false,
            isLocal = true,
            sourceLanguage = "",
        ) shouldBe true
        hasVisibleAuroraLibraryBadge(
            downloadCount = 0L,
            remainingCount = 8L,
            showUnreadBadge = false,
            isLocal = false,
            sourceLanguage = "en",
        ) shouldBe true
    }

    @Test
    fun `aurora library badge is visible when unread badge is enabled and remaining count is positive`() {
        hasVisibleAuroraLibraryBadge(
            downloadCount = 0L,
            remainingCount = 3L,
            showUnreadBadge = true,
            isLocal = false,
            sourceLanguage = "",
        ) shouldBe true
    }
}
