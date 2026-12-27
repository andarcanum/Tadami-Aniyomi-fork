package eu.kanade.presentation.util

import androidx.compose.runtime.Composable
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Test
import cafe.adriel.voyager.core.screen.Screen as VoyagerScreen

class BoundedNavigatorSaverTest {

    private class LightScreen(val id: String) : VoyagerScreen {
        override val key: String = id

        @Composable
        override fun Content() = Unit
    }

    private class HeavyScreen(val id: String, val payload: ByteArray) : VoyagerScreen {
        override val key: String = id

        @Composable
        override fun Content() = Unit
    }

    private class BrokenScreen(val id: String) : VoyagerScreen {
        override val key: String = id
        private val nonSerializable = Any()

        @Composable
        override fun Content() = Unit
    }

    @Test
    fun `keeps entire stack untouched when within budget`() {
        val root = LightScreen("root")
        val mid = LightScreen("mid")
        val top = LightScreen("top")
        var trimmed = false

        val result = trimNavigatorSavedScreens(
            screens = listOf(root, mid, top),
            fallbackScreens = listOf(root),
            maxBytes = 10_000,
            onTrimmed = { _, _, _ -> trimmed = true },
        )

        result shouldContainExactly listOf(root, mid, top)
        trimmed shouldBe false
    }

    @Test
    fun `drops oversized intermediate screens while preserving root, recent mid, and top`() {
        val root = LightScreen("root")
        val heavy = HeavyScreen("heavy", ByteArray(300 * 1024))
        val mid = LightScreen("mid")
        val top = LightScreen("top")
        var loggedSummary = ""

        val result = trimNavigatorSavedScreens(
            screens = listOf(root, heavy, mid, top),
            fallbackScreens = listOf(root),
            maxBytes = 4_096,
            onTrimmed = { summary, _, _ -> loggedSummary = summary },
        )

        result shouldContainExactly listOf(root, mid, top)
        loggedSummary shouldContain "HeavyScreen="
    }

    @Test
    fun `drops oversized top screen and keeps root instead of crashing`() {
        val root = LightScreen("root")
        val hugeTop = HeavyScreen("huge", ByteArray(300 * 1024))

        val result = trimNavigatorSavedScreens(
            screens = listOf(root, hugeTop),
            fallbackScreens = listOf(root),
            maxBytes = 4_096,
            onTrimmed = { _, _, _ -> },
        )

        result shouldContainExactly listOf(root)
    }

    @Test
    fun `drops unserializable screen gracefully`() {
        val root = LightScreen("root")
        val broken = BrokenScreen("broken")
        val top = LightScreen("top")
        var loggedSummary = ""

        val result = trimNavigatorSavedScreens(
            screens = listOf(root, broken, top),
            fallbackScreens = listOf(root),
            maxBytes = 10_000,
            onTrimmed = { summary, _, _ -> loggedSummary = summary },
        )

        result shouldContainExactly listOf(root, top)
        loggedSummary shouldContain "BrokenScreen=ERR"
    }
}
