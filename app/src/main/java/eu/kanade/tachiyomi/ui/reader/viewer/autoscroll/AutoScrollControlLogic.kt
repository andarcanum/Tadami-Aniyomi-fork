package eu.kanade.tachiyomi.ui.reader.viewer.autoscroll

import java.util.Locale

/**
 * Pure formatting and step calculation helpers for auto-scroll HUD controls and zoom presets.
 */
object AutoScrollControlLogic {

    const val MIN_SPEED = 1
    const val MAX_SPEED = 200
    const val DEFAULT_STEP = 10

    const val MIN_DOUBLE_TAP_ZOOM_PERCENT = 125
    const val MAX_DOUBLE_TAP_ZOOM_PERCENT = 350

    private const val BASE_MAX_SPEED = 100
    private const val BASE_REFERENCE_DENSITY = 2.75f

    fun clampSpeed(speed: Int): Int = speed.coerceIn(MIN_SPEED, MAX_SPEED)

    /**
     * Adjusts [current] auto-scroll speed by [delta] while staying strictly inside [1..200].
     */
    fun stepSpeed(current: Int, delta: Int): Int {
        return clampSpeed(clampSpeed(current) + delta)
    }

    /**
     * Computes the page-turn delay in milliseconds for pager auto-scroll mode.
     * Speeds 1..100 keep the classic 10.0s -> 2.08s curve; 101..200 extend smoothly down to 0.5s.
     */
    fun pagerDelayMs(speed: Int): Long {
        val clamped = clampSpeed(speed)
        return if (clamped <= BASE_MAX_SPEED) {
            (10_000L - (clamped - 1) * 80L).coerceIn(2_080L, 10_000L)
        } else {
            val turboSteps = clamped - BASE_MAX_SPEED
            (2_080L - (turboSteps * 1_580L) / 100L).coerceIn(500L, 2_080L)
        }
    }

    /**
     * Computes webtoon scroll speed in physical pixels per second, normalized for high-DPI screens.
     * Speeds 1..100 preserve the classic 90..600 px/s baseline; 101..200 extend smoothly up to
     * 1800 px/s baseline (~655 dp/s on 3x screens) for fast manhwa/action reading.
     */
    fun webtoonSpeedPxPerSecond(speed: Int, density: Float = BASE_REFERENCE_DENSITY): Float {
        val clamped = clampSpeed(speed)
        val basePx = if (clamped <= BASE_MAX_SPEED) {
            90f + (clamped - 1) * (510f / 99f)
        } else {
            600f + (clamped - BASE_MAX_SPEED) * 12f
        }
        val densityScale = (density / BASE_REFERENCE_DENSITY).coerceAtLeast(1f)
        return basePx * densityScale
    }

    /**
     * Compact, locale-stable label displayed inside the floating auto-scroll speed pill.
     * Pager mode shows seconds per page (e.g. "6.1s"); webtoon mode shows percentage speed ("50%").
     */
    fun formatCompactBadge(speed: Int, isPagerMode: Boolean): String {
        val clamped = clampSpeed(speed)
        return if (isPagerMode) {
            val seconds = pagerDelayMs(clamped) / 1000.0
            String.format(Locale.US, "%.1fs", seconds)
        } else {
            "$clamped%"
        }
    }

    /**
     * Converts a stored double-tap zoom percentage (e.g. 200 -> 2.0f) to a safe multiplier.
     */
    fun doubleTapZoomMultiplier(percent: Int): Float {
        return percent.coerceIn(MIN_DOUBLE_TAP_ZOOM_PERCENT, MAX_DOUBLE_TAP_ZOOM_PERCENT) / 100f
    }
}
