package eu.kanade.tachiyomi.ui.reader.viewer

import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeSameInstanceAs
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test

class ReaderRenderEffectsTest {

    @AfterEach
    fun tearDown() {
        ReaderRenderEffects.clear()
    }

    @Test
    fun `fling pause keeps levels effect active when full chain includes heavy shaders`() {
        val full = Any()
        val levels = Any()
        ReaderRenderEffects.setEffectsForTest(configured = full, fling = levels)

        ReaderRenderEffects.hasDistinctFlingEffect() shouldBe true
        ReaderRenderEffects.currentEffect shouldBeSameInstanceAs full

        ReaderRenderEffects.setFlingPausedForTest(true)
        ReaderRenderEffects.currentEffect shouldBeSameInstanceAs levels

        ReaderRenderEffects.setFlingPausedForTest(false)
        ReaderRenderEffects.currentEffect shouldBeSameInstanceAs full
    }

    @Test
    fun `levels only configuration has no distinct fling effect and stays active on fling`() {
        val levels = Any()
        ReaderRenderEffects.setEffectsForTest(configured = levels, fling = levels)

        ReaderRenderEffects.hasDistinctFlingEffect() shouldBe false
        ReaderRenderEffects.setFlingPausedForTest(true)
        ReaderRenderEffects.currentEffect shouldBeSameInstanceAs levels
    }

    @Test
    fun `heavy shader only configuration pauses to null on fling and restores afterwards`() {
        val heavy = Any()
        ReaderRenderEffects.setEffectsForTest(configured = heavy, fling = null)

        ReaderRenderEffects.hasDistinctFlingEffect() shouldBe true
        ReaderRenderEffects.setFlingPausedForTest(true)
        ReaderRenderEffects.currentEffect.shouldBeNull()

        ReaderRenderEffects.setFlingPausedForTest(false)
        ReaderRenderEffects.currentEffect shouldBeSameInstanceAs heavy
    }

    @Test
    fun `clear resets configured fling and pause state`() {
        val full = Any()
        val levels = Any()
        ReaderRenderEffects.setEffectsForTest(configured = full, fling = levels)
        ReaderRenderEffects.setFlingPausedForTest(true)

        ReaderRenderEffects.clear()

        ReaderRenderEffects.hasDistinctFlingEffect() shouldBe false
        ReaderRenderEffects.currentEffect.shouldBeNull()
        ReaderRenderEffects.isCompareBypassed shouldBe false
        ReaderRenderEffects.cacheSizeForTest() shouldBe 0
    }

    @Test
    fun `compare bypass returns null and restores active or fling effect`(): Unit {
        val full = Any()
        val fling = Any()
        ReaderRenderEffects.setEffectsForTest(configured = full, fling = fling)

        ReaderRenderEffects.setCompareBypassForTest(true)
        ReaderRenderEffects.currentEffect.shouldBeNull()
        ReaderRenderEffects.resolveEffectFor(null).shouldBeNull()

        ReaderRenderEffects.setCompareBypassForTest(false)
        ReaderRenderEffects.currentEffect shouldBeSameInstanceAs full

        ReaderRenderEffects.setFlingPausedForTest(true)
        ReaderRenderEffects.currentEffect shouldBeSameInstanceAs fling

        ReaderRenderEffects.setCompareBypassForTest(true)
        ReaderRenderEffects.currentEffect.shouldBeNull()

        ReaderRenderEffects.setCompareBypassForTest(false)
        ReaderRenderEffects.currentEffect shouldBeSameInstanceAs fling
    }

    @Test
    fun `effect key respects webtoon eInk and series override gates`(): Unit {
        val stats = PageColorStats(
            autoBlackPoint = 0.09f,
            autoWhitePoint = 0.87f,
            vibranceScale = 0f,
            confidence = 1f,
        )
        val pagerConfig = ReaderRenderEffects.GlobalConfig(
            vibranceVal = 0.4f,
            autoLevelsEnabled = true,
            autoLevelsStrength = 1f,
            autoMonoDetectEnabled = true,
            isWebtoon = false,
            isEInk = false,
            hasSeriesColorOverride = false,
        )
        val pagerKey = ReaderRenderEffects.computeEffectKey(pagerConfig, stats, isHdr = false)
        pagerKey.vibScaleStep shouldBe 0

        // Stage 3a: Webtoon enables chapter-anchor Auto-Levels while keeping autoMonoDetect Pager-only.
        val webtoonConfig = pagerConfig.copy(isWebtoon = true, debandVal = 0.4f)
        webtoonConfig.effectiveAutoLevels shouldBe true
        webtoonConfig.effectiveAutoMono shouldBe false
        webtoonConfig.debandVal shouldBe 0.4f
        val webtoonKey = ReaderRenderEffects.computeEffectKey(webtoonConfig, stats, isHdr = false)
        webtoonKey.vibScaleStep shouldBe 10
        (webtoonKey.bpStep > 0) shouldBe true

        val overrideKey = ReaderRenderEffects.computeEffectKey(
            pagerConfig.copy(hasSeriesColorOverride = true),
            stats,
            isHdr = false,
        )
        overrideKey.vibScaleStep shouldBe 10

        val hdrKey = ReaderRenderEffects.computeEffectKey(pagerConfig, stats, isHdr = true)
        hdrKey.vibScaleStep shouldBe 10
        hdrKey.bpStep shouldBe 0
    }
}
