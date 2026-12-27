package eu.kanade.presentation.seasonal.winter.treasury

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class WinterTreasuryGeometryTest {

    private fun evalQuadBezierY(
        x: Float,
        x0Ref: Float,
        x1Ref: Float,
        y0Ref: Float,
        ycRef: Float,
        y1Ref: Float,
        widthPx: Float,
        heightPx: Float,
    ): Float {
        val sx = widthPx / WINTER_TREASURY_REF_WIDTH
        val sy = heightPx / WINTER_TREASURY_REF_HEIGHT
        val x0 = x0Ref * sx
        val x1 = x1Ref * sx
        val t = (x - x0) / (x1 - x0)
        val u = 1f - t
        return (u * u * y0Ref + 2f * u * t * ycRef + t * t * y1Ref) * sy
    }

    @Test
    fun `ornament pins match quadratic bezier curves across widths`() {
        val widths = listOf(360f, 390f, 412f, 800f)
        for (width in widths) {
            val height = width * (WINTER_TREASURY_REF_HEIGHT / WINTER_TREASURY_REF_WIDTH)
            val anchors = resolveOrnamentAnchors(width, height).associateBy { it.relic }

            val nengajo = anchors.getValue(WinterTreasuryRelic.NENGAJO)
            val theme = anchors.getValue(WinterTreasuryRelic.THEME)
            val washi = anchors.getValue(WinterTreasuryRelic.WASHI)
            val ring = anchors.getValue(WinterTreasuryRelic.RING)

            val expectedNengajoY = evalQuadBezierY(
                nengajo.xPx,
                UPPER_GARLAND_X0,
                UPPER_GARLAND_X1,
                UPPER_GARLAND_Y0,
                UPPER_GARLAND_YC,
                UPPER_GARLAND_Y1,
                width,
                height,
            )
            val expectedThemeY = evalQuadBezierY(
                theme.xPx,
                UPPER_GARLAND_X0,
                UPPER_GARLAND_X1,
                UPPER_GARLAND_Y0,
                UPPER_GARLAND_YC,
                UPPER_GARLAND_Y1,
                width,
                height,
            )
            val expectedWashiY = evalQuadBezierY(
                washi.xPx,
                LOWER_WIRE_X0,
                LOWER_WIRE_X1,
                LOWER_WIRE_Y0,
                LOWER_WIRE_YC,
                LOWER_WIRE_Y1,
                width,
                height,
            )
            val expectedRingY = evalQuadBezierY(
                ring.xPx,
                LOWER_WIRE_X0,
                LOWER_WIRE_X1,
                LOWER_WIRE_Y0,
                LOWER_WIRE_YC,
                LOWER_WIRE_Y1,
                width,
                height,
            )

            assertEquals(expectedNengajoY, nengajo.yPx, 0.01f)
            assertEquals(expectedThemeY, theme.yPx, 0.01f)
            assertEquals(expectedWashiY, washi.yPx, 0.01f)
            assertEquals(expectedRingY, ring.yPx, 0.01f)
            assertTrue(nengajo.showPin)
            assertTrue(theme.showPin)
            assertTrue(washi.showPin)
            assertTrue(ring.showPin)
        }
    }

    @Test
    fun `hatsuyomi ornament sits without pin`() {
        val anchors = resolveOrnamentAnchors(390f, 844f).associateBy { it.relic }
        val hatsuyomi = anchors.getValue(WinterTreasuryRelic.HATSUYOMI)

        assertFalse(hatsuyomi.showPin)
        assertEquals(195f, hatsuyomi.xPx, 0.01f)
        assertEquals(366f, hatsuyomi.yPx, 0.01f)
    }

    @Test
    fun `whisper bubble clamps cleanly on 360px stage for both characters`() {
        val stageWidth = 360f
        val bubbleWidth = 220f
        val bubbleHeight = 64f
        val topSafeInset = 88f
        val margin = 12f

        val dedPlacement = resolveWhisperBubbleBounds(
            anchorX = 48f,
            anchorTopY = 120f,
            bubbleWidth = bubbleWidth,
            bubbleHeight = bubbleHeight,
            stageWidth = stageWidth,
            topSafeInset = topSafeInset,
            horizontalMarginPx = margin,
        )
        assertEquals(margin, dedPlacement.leftPx, 0.01f)
        assertTrue(dedPlacement.topPx >= topSafeInset)
        assertTrue(dedPlacement.pointerOffsetXFraction in 0.15f..0.85f)

        val snegPlacement = resolveWhisperBubbleBounds(
            anchorX = 324f,
            anchorTopY = 130f,
            bubbleWidth = bubbleWidth,
            bubbleHeight = bubbleHeight,
            stageWidth = stageWidth,
            topSafeInset = topSafeInset,
            horizontalMarginPx = margin,
        )
        assertEquals(stageWidth - margin - bubbleWidth, snegPlacement.leftPx, 0.01f)
        assertTrue(snegPlacement.topPx >= topSafeInset)
        assertTrue(snegPlacement.pointerOffsetXFraction in 0.15f..0.85f)
    }

    @Test
    fun `countActiveRelics spans one through five accurately`() {
        assertEquals(
            1,
            countActiveRelics(
                themeApplied = false,
                washiApplied = false,
                ringEnabled = false,
                hatsuyomiTitle = "",
            ),
        )
        assertEquals(
            1,
            countActiveRelics(
                themeApplied = false,
                washiApplied = false,
                ringEnabled = false,
                hatsuyomiTitle = "   ",
            ),
        )
        assertEquals(
            3,
            countActiveRelics(
                themeApplied = true,
                washiApplied = false,
                ringEnabled = true,
                hatsuyomiTitle = "",
            ),
        )
        assertEquals(
            5,
            countActiveRelics(
                themeApplied = true,
                washiApplied = true,
                ringEnabled = true,
                hatsuyomiTitle = "Волшебник на полную ставку",
            ),
        )
    }
}
