package eu.kanade.tachiyomi.ui.reader.viewer

import io.kotest.matchers.floats.shouldBeExactly
import io.kotest.matchers.floats.shouldBeGreaterThan
import io.kotest.matchers.floats.shouldBeLessThan
import io.kotest.matchers.floats.shouldBeLessThanOrEqual
import io.kotest.matchers.ints.shouldBeGreaterThanOrEqual
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class ReaderPageAnalyzerTest {

    private fun argb(r: Int, g: Int, b: Int, a: Int = 255): Int {
        return (a shl 24) or (r shl 16) or (g shl 8) or b
    }

    @Test
    fun `computeAnalysisSampleSize preserves short edge on tall webtoon strips`() {
        val sample = ReaderPageAnalyzer.computeAnalysisSampleSize(width = 720, height = 15_000)
        val outShort = 720 / sample
        outShort shouldBeGreaterThanOrEqual 128
        sample shouldBe 4
    }

    @Test
    fun `blank or solid page returns zero confidence and neutral anchors`() {
        val pixels = IntArray(400) { argb(245, 245, 245) }
        val stats = ReaderPageAnalyzer.analyzeArgbPixels(pixels)
        stats.confidence shouldBeExactly 0f
        stats.autoBlackPoint shouldBeExactly 0f
        stats.autoWhitePoint shouldBeExactly 1f
        stats.vibranceScale shouldBeExactly 1f
    }

    @Test
    fun `black and white page and sepia scan both suppress vibrance`() {
        // Pure B&W scan: 80% off-white paper, 20% ink.
        val bwPixels = IntArray(1000) { i ->
            if (i < 200) argb(24, 24, 24) else argb(236, 236, 236)
        }
        val bw = ReaderPageAnalyzer.analyzeArgbPixels(bwPixels)
        bw.confidence shouldBeExactly 1f
        bw.vibranceScale shouldBeExactly 0f
        bw.autoBlackPoint shouldBeLessThanOrEqual 0.09f
        bw.autoWhitePoint shouldBeGreaterThan 0.87f

        // Yellowed sepia scan: uniform warm tint shifts absolute chroma, but C_rel stays near 0.
        val sepiaPixels = IntArray(1000) { i ->
            if (i < 200) argb(52, 46, 36) else argb(238, 224, 192)
        }
        val sepia = ReaderPageAnalyzer.analyzeArgbPixels(sepiaPixels)
        sepia.confidence shouldBeExactly 1f
        sepia.vibranceScale shouldBeExactly 0f
    }

    @Test
    fun `tiny red stamp on bw page stays monochrome while color page stays full vibrance`() {
        // 0.7% red logo stamp on a B&W page must not flip the page to color.
        val stampedBw = IntArray(1000) { i ->
            when {
                i < 7 -> argb(210, 40, 40)
                i < 207 -> argb(22, 22, 22)
                else -> argb(242, 242, 242)
            }
        }
        val stampedStats = ReaderPageAnalyzer.analyzeArgbPixels(stampedBw)
        stampedStats.vibranceScale shouldBeExactly 0f

        // Color manga page with sky blue and warm accents.
        val colorPixels = IntArray(1000) { i ->
            when {
                i < 350 -> argb(100, 175, 235)
                i < 550 -> argb(235, 190, 155)
                i < 650 -> argb(210, 60, 70)
                else -> argb(245, 242, 236)
            }
        }
        val colorStats = ReaderPageAnalyzer.analyzeArgbPixels(colorPixels)
        colorStats.confidence shouldBeExactly 1f
        colorStats.vibranceScale shouldBeExactly 1f
    }

    @Test
    fun `night scene suppresses white point lift and clamps black point`() {
        val nightPixels = IntArray(1000) { i ->
            when {
                i < 700 -> argb(30, 32, 36)
                i < 950 -> argb(72, 74, 80)
                else -> argb(190, 190, 195)
            }
        }
        val night = ReaderPageAnalyzer.analyzeArgbPixels(nightPixels)
        night.medianLuma shouldBeLessThan 0.25f
        night.autoWhitePoint shouldBeExactly 1f
        night.autoBlackPoint shouldBeLessThanOrEqual 0.04f
    }

    @Test
    fun `transparent pixels with alpha below 240 are ignored`() {
        val pixels = IntArray(1000) { i ->
            when {
                i < 400 -> argb(255, 0, 255, a = 120) // noisy low-alpha fringe
                i < 550 -> argb(25, 25, 25, a = 255)
                else -> argb(240, 240, 240, a = 255)
            }
        }
        val stats = ReaderPageAnalyzer.analyzeArgbPixels(pixels)
        stats.confidence shouldBeExactly 1f
        stats.vibranceScale shouldBeExactly 0f
    }

    @Test
    fun `composeLevels never stretches manual levels backwards`() {
        val stats = PageColorStats(
            autoBlackPoint = 0.09f,
            autoWhitePoint = 0.87f,
            medianLuma = 0.7f,
            vibranceScale = 0f,
            confidence = 1f,
        )

        // Manual gap < 0.48 with strength = 0 must return exact user levels.
        val zeroStrength = ReaderPageAnalyzer.composeLevels(
            userBp = 0.25f,
            userWp = 0.65f,
            stats = stats,
            enabled = true,
            strength = 0f,
        )
        zeroStrength.blackPoint shouldBeExactly 0.25f
        zeroStrength.whitePoint shouldBeExactly 0.65f

        // Manual gap < 0.48 even at strength = 1 must never push wp upward or bp downward.
        val tightManual = ReaderPageAnalyzer.composeLevels(
            userBp = 0.55f,
            userWp = 0.80f,
            stats = stats,
            enabled = true,
            strength = 1f,
        )
        tightManual.blackPoint shouldBeExactly 0.55f
        tightManual.whitePoint shouldBeExactly 0.80f

        // Zero confidence ignores auto-levels completely.
        val zeroConf = ReaderPageAnalyzer.composeLevels(
            userBp = 0.0f,
            userWp = 1.0f,
            stats = stats.copy(confidence = 0f),
            enabled = true,
            strength = 1f,
        )
        zeroConf.blackPoint shouldBeExactly 0.0f
        zeroConf.whitePoint shouldBeExactly 1.0f

        // Normal range blends strictly monotonically within 0.10 shift cap.
        val blended = ReaderPageAnalyzer.composeLevels(
            userBp = 0.0f,
            userWp = 1.0f,
            stats = stats,
            enabled = true,
            strength = 0.5f,
        )
        blended.blackPoint shouldBeGreaterThan 0.0f
        blended.blackPoint shouldBeLessThanOrEqual 0.10f
        blended.whitePoint shouldBeLessThan 1.0f
        (blended.whitePoint - blended.blackPoint) shouldBeGreaterThan 0.48f
    }

    @Test
    fun `webtoon chapter tracker enforces quorum weighted median night guard and drift hysteresis`() {
        WebtoonChapterLevelsTracker.clear()
        try {
            val base = PageColorStats(
                autoBlackPoint = 0.05f,
                autoWhitePoint = 0.95f,
                medianLuma = 0.72f,
                vibranceScale = 0f,
                confidence = 1f,
            )
            // Fewer than 4 valid pages in a long chapter returns null anchor.
            for (p in 0..2) {
                val r = WebtoonChapterLevelsTracker.record(
                    chapterId = 100L,
                    pageIndex = p,
                    stats = base,
                    totalPages = 12,
                )
                r.anchor shouldBe null
                r.changed shouldBe false
            }
            // 4th page locks weighted median anchor.
            val fourth = WebtoonChapterLevelsTracker.record(
                chapterId = 100L,
                pageIndex = 3,
                stats = base.copy(autoBlackPoint = 0.08f, autoWhitePoint = 0.92f),
                totalPages = 12,
            )
            fourth.changed shouldBe true
            fourth.anchor!!.autoBlackPoint shouldBeExactly 0.05f
            fourth.anchor!!.autoWhitePoint shouldBeExactly 0.95f
            fourth.anchor!!.vibranceScale shouldBeExactly 1f

            // Short 2-page chapter lowers quorum to min(4, 2) = 2.
            val short1 = WebtoonChapterLevelsTracker.record(
                chapterId = 200L,
                pageIndex = 0,
                stats = base,
                totalPages = 2,
            )
            short1.anchor shouldBe null
            val short2 = WebtoonChapterLevelsTracker.record(
                chapterId = 200L,
                pageIndex = 1,
                stats = base,
                totalPages = 2,
            )
            short2.changed shouldBe true
            short2.anchor!!.autoBlackPoint shouldBeExactly 0.05f

            // Night chapter keeps white point at 1.0 and clamps black point <= 0.04.
            val night = base.copy(autoBlackPoint = 0.09f, autoWhitePoint = 0.88f, medianLuma = 0.18f)
            for (p in 0..1) {
                WebtoonChapterLevelsTracker.record(chapterId = 300L, pageIndex = p, stats = night, totalPages = 2)
            }
            val nightAnchor = WebtoonChapterLevelsTracker.getAnchor(300L)!!
            nightAnchor.autoWhitePoint shouldBeExactly 1f
            nightAnchor.autoBlackPoint shouldBeLessThanOrEqual 0.04f

            // Drift hysteresis: 3 consecutive drifting pages do not change anchor; non-drifting resets streak.
            val drifted = base.copy(autoBlackPoint = 0.09f, autoWhitePoint = 0.85f)
            for (p in 4..6) {
                val r = WebtoonChapterLevelsTracker.record(
                    chapterId = 100L,
                    pageIndex = p,
                    stats = drifted,
                    totalPages = 12,
                )
                r.changed shouldBe false
            }
            val reset = WebtoonChapterLevelsTracker.record(
                chapterId = 100L,
                pageIndex = 7,
                stats = base,
                totalPages = 12,
            )
            reset.changed shouldBe false
            // 3 more drifted pages still do not trigger recompute because streak reset.
            for (p in 8..10) {
                val r = WebtoonChapterLevelsTracker.record(
                    chapterId = 100L,
                    pageIndex = p,
                    stats = drifted,
                    totalPages = 12,
                )
                r.changed shouldBe false
            }
            // 4th consecutive drifted page triggers recompute toward the new drifted median.
            // Push enough drifted samples so the median actually moves beyond 0.005.
            val heavyDrifted = base.copy(autoBlackPoint = 0.16f, autoWhitePoint = 0.80f)
            var recomputed = false
            for (p in 11..14) {
                val r = WebtoonChapterLevelsTracker.record(
                    chapterId = 100L,
                    pageIndex = p,
                    stats = heavyDrifted,
                    totalPages = 20,
                )
                if (r.changed) recomputed = true
            }
            recomputed shouldBe true
        } finally {
            WebtoonChapterLevelsTracker.clear()
        }
    }
}
