package eu.kanade.presentation.library.components

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class AuroraLibrarySelectionVisualsTest {

    @Test
    fun `idle unselected item keeps full alpha, full scale, and no overlays`() {
        val spec = resolveAuroraLibrarySelectionVisualSpec(
            isSelected = false,
            isSelectionActive = false,
            isEInk = false,
        )

        spec.showCheckmark shouldBe false
        spec.showCoverScrim shouldBe false
        spec.coverScrimAlpha shouldBe 0f
        spec.coverDarkenAlpha shouldBe 0f
        spec.useStrongBorder shouldBe false
        spec.borderWidthDp shouldBe 0f
        spec.suppressAuraStroke shouldBe false
        spec.cardScale shouldBe 1f
        spec.itemAlpha shouldBe 1f
    }

    @Test
    fun `unselected item dims during active selection in standard and eink themes`() {
        val standard = resolveAuroraLibrarySelectionVisualSpec(
            isSelected = false,
            isSelectionActive = true,
            isEInk = false,
        )
        standard.itemAlpha shouldBe 0.62f
        standard.cardScale shouldBe 1f
        standard.showCheckmark shouldBe false
        standard.useStrongBorder shouldBe false
        standard.showCoverScrim shouldBe false

        val eink = resolveAuroraLibrarySelectionVisualSpec(
            isSelected = false,
            isSelectionActive = true,
            isEInk = true,
        )
        eink.itemAlpha shouldBe 0.70f
        eink.cardScale shouldBe 1f
        eink.showCheckmark shouldBe false
    }

    @Test
    fun `selected item in standard mode enables checkmark, scrim, 3dp border, aura suppression, and scale`() {
        val spec = resolveAuroraLibrarySelectionVisualSpec(
            isSelected = true,
            isSelectionActive = true,
            isEInk = false,
            performanceMode = false,
        )

        spec.showCheckmark shouldBe true
        spec.showCoverScrim shouldBe true
        spec.coverScrimAlpha shouldBe 0.24f
        spec.coverDarkenAlpha shouldBe 0.14f
        spec.useStrongBorder shouldBe true
        spec.borderWidthDp shouldBe 3f
        spec.suppressAuraStroke shouldBe true
        spec.cardScale shouldBe 0.955f
        spec.itemAlpha shouldBe 1f
    }

    @Test
    fun `selected item in eink disables scale and darkening while keeping checkmark and 3dp border`() {
        val spec = resolveAuroraLibrarySelectionVisualSpec(
            isSelected = true,
            isSelectionActive = true,
            isEInk = true,
        )

        spec.showCheckmark shouldBe true
        spec.showCoverScrim shouldBe true
        spec.coverScrimAlpha shouldBe 0.20f
        spec.coverDarkenAlpha shouldBe 0f
        spec.useStrongBorder shouldBe true
        spec.borderWidthDp shouldBe 3f
        spec.cardScale shouldBe 1f
        spec.itemAlpha shouldBe 1f
    }

    @Test
    fun `selected item in performance mode disables scale while preserving checkmark, scrim, and border`() {
        val spec = resolveAuroraLibrarySelectionVisualSpec(
            isSelected = true,
            isSelectionActive = true,
            isEInk = false,
            performanceMode = true,
        )

        spec.showCheckmark shouldBe true
        spec.showCoverScrim shouldBe true
        spec.useStrongBorder shouldBe true
        spec.borderWidthDp shouldBe 3f
        spec.cardScale shouldBe 1f
        spec.itemAlpha shouldBe 1f
    }
}
