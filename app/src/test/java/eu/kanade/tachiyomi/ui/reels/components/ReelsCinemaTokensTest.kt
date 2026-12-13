package eu.kanade.tachiyomi.ui.reels.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import eu.kanade.presentation.theme.AuroraColors
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.floats.shouldBeGreaterThanOrEqual
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class ReelsCinemaTokensTest {

    @Test
    fun `light app theme resolves dark cinema glass with lifted accent`() {
        val lightWithDarkAccent = AuroraColors.Light.copy(accent = Color(0xFFAE3200))
        val cinema = resolveReelsCinemaPalette(lightWithDarkAccent)

        cinema.isEInk.shouldBeFalse()
        cinema.isMonochromeEInk.shouldBeFalse()
        cinema.sheetBg shouldBe Color(0xF50D1017)
        cinema.accent.luminance() shouldBeGreaterThanOrEqual 0.28f
    }

    @Test
    fun `amoled dark theme resolves near-black cinema glass`() {
        val amoled = AuroraColors.Dark.copy(isAmoled = true)
        val cinema = resolveReelsCinemaPalette(amoled)

        cinema.isAmoled.shouldBeTrue()
        cinema.isEInk.shouldBeFalse()
        cinema.sheetBg shouldBe Color(0xFA050609)
    }

    @Test
    fun `monochrome e-ink light and dark preserve host polarity`() {
        val einkLight = resolveReelsCinemaPalette(AuroraColors.EInk)
        einkLight.isEInk.shouldBeTrue()
        einkLight.isMonochromeEInk.shouldBeTrue()
        einkLight.sheetBg shouldBe AuroraColors.EInk.background
        einkLight.textPrimary shouldBe AuroraColors.EInk.textPrimary

        val einkDark = resolveReelsCinemaPalette(AuroraColors.EInkDark)
        einkDark.isEInk.shouldBeTrue()
        einkDark.isMonochromeEInk.shouldBeTrue()
        einkDark.sheetBg shouldBe AuroraColors.EInkDark.background
        einkDark.textPrimary shouldBe AuroraColors.EInkDark.textPrimary
    }

    @Test
    fun `translucent lens backgrounds disable hardware elevation shadow while opaque sheets keep it`() {
        val cinema = resolveReelsCinemaPalette(AuroraColors.Dark)
        val amoled = resolveReelsCinemaPalette(AuroraColors.Dark.copy(isAmoled = true))

        shouldApplySpatialElevationShadow(cinema.accent.copy(alpha = 0.30f)).shouldBeFalse()
        shouldApplySpatialElevationShadow(cinema.hudLensBg).shouldBeFalse()
        shouldApplySpatialElevationShadow(cinema.hudHeroBg).shouldBeFalse()
        shouldApplySpatialElevationShadow(amoled.hudLensBg).shouldBeFalse()
        shouldApplySpatialElevationShadow(amoled.hudHeroBg).shouldBeFalse()
        shouldApplySpatialElevationShadow(cinema.tileBg).shouldBeTrue()
        shouldApplySpatialElevationShadow(cinema.sheetBg).shouldBeTrue()
    }
}
