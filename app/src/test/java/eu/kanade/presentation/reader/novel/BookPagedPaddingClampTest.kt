package eu.kanade.presentation.reader.novel

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class BookPagedPaddingClampTest {

    @Test
    fun `normal padding is untouched when usable space meets minimum`() {
        val result = clampPagedPaddingPx(
            width = 400,
            height = 800,
            padTop = 48,
            padBottom = 64,
            padLeft = 24,
            padRight = 24,
        )
        assertFalse(result.clampedVertical)
        assertFalse(result.clampedHorizontal)
        assertEquals(48, result.padTop)
        assertEquals(64, result.padBottom)
        assertEquals(24, result.padLeft)
        assertEquals(24, result.padRight)
    }

    @Test
    fun `excessive vertical padding is clamped to 35 percent of viewport height`() {
        val result = clampPagedPaddingPx(
            width = 400,
            height = 800,
            padTop = 400,
            padBottom = 400,
            padLeft = 20,
            padRight = 20,
        )
        assertTrue(result.clampedVertical)
        assertFalse(result.clampedHorizontal)
        assertEquals(280, result.padTop)
        assertEquals(280, result.padBottom)
        assertTrue(800 - result.padTop - result.padBottom >= 120)
    }

    @Test
    fun `excessive horizontal padding is clamped to 35 percent of viewport width`() {
        val result = clampPagedPaddingPx(
            width = 360,
            height = 720,
            padTop = 20,
            padBottom = 20,
            padLeft = 200,
            padRight = 200,
        )
        assertFalse(result.clampedVertical)
        assertTrue(result.clampedHorizontal)
        assertEquals(126, result.padLeft)
        assertEquals(126, result.padRight)
        assertTrue(360 - result.padLeft - result.padRight >= 108)
    }
}
