package eu.kanade.presentation.theme

import androidx.compose.ui.graphics.Color
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class AuroraHeaderIconStyleTest {

    @Test
    fun `inactive state preserves custom inactiveTint across themes`() {
        val customTint = Color(0xFF123456)
        resolveAuroraHeaderIconTint(AuroraColors.Dark, isActive = false, inactiveTint = customTint) shouldBe customTint
        resolveAuroraHeaderIconTint(AuroraColors.Light, isActive = false, inactiveTint = customTint) shouldBe customTint
        resolveAuroraHeaderIconTint(AuroraColors.EInk, isActive = false, inactiveTint = customTint) shouldBe customTint
    }

    @Test
    fun `active state returns white in dark theme`() {
        resolveAuroraHeaderIconTint(AuroraColors.Dark, isActive = true) shouldBe Color.White
    }

    @Test
    fun `active state returns accent in light theme`() {
        resolveAuroraHeaderIconTint(AuroraColors.Light, isActive = true) shouldBe AuroraColors.Light.accent
    }

    @Test
    fun `active state returns inverted background in e-ink monochrome theme`() {
        resolveAuroraHeaderIconTint(AuroraColors.EInk, isActive = true) shouldBe AuroraColors.EInk.background
    }
}
