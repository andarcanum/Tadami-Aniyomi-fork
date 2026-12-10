package eu.kanade.tachiyomi.ui.player.layout

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class PlayerLayoutConfigTest {

    @Test
    fun `portrait defaults keep core controls in the bottom left and optional chrome in the bottom right`() {
        val config = PlayerLayoutConfig()

        config.regionFor(
            orientation = PlayerLayoutOrientation.Portrait,
            slot = PlayerLayoutSlot.PlaybackSpeed,
        ) shouldBe PlayerLayoutRegion.BottomLeft
        config.regionFor(
            orientation = PlayerLayoutOrientation.Portrait,
            slot = PlayerLayoutSlot.SkipIntro,
        ) shouldBe PlayerLayoutRegion.BottomRight
    }

    @Test
    fun `portrait and landscape defaults keep rotate screen in the bottom right region`() {
        val config = PlayerLayoutConfig()

        config.regionFor(
            orientation = PlayerLayoutOrientation.Portrait,
            slot = PlayerLayoutSlot.RotateScreen,
        ) shouldBe PlayerLayoutRegion.BottomRight
        config.regionFor(
            orientation = PlayerLayoutOrientation.Landscape,
            slot = PlayerLayoutSlot.RotateScreen,
        ) shouldBe PlayerLayoutRegion.BottomRight
    }

    @Test
    fun `layout config round trips through the preference string`() {
        val config = PlayerLayoutConfig()
            .withRegion(
                orientation = PlayerLayoutOrientation.Landscape,
                slot = PlayerLayoutSlot.CustomButton,
                region = PlayerLayoutRegion.Hidden,
            )

        val encoded = config.toPreferenceValue()
        PlayerLayoutConfig.fromPreferenceValue(encoded) shouldBe config
    }

    @Test
    fun `summaryFor uses localized empty label for regions with no slots`() {
        val config = PlayerLayoutConfig()
        val summary = config.summaryFor(
            orientation = PlayerLayoutOrientation.Portrait,
            emptyLabel = "Пусто",
        )
        summary.contains("hidden: Пусто") shouldBe true
    }

    @Test
    fun `layout presets apply and match cleanly per orientation`() {
        val minimal = PlayerLayoutPreset.Minimal.applyTo(
            PlayerLayoutConfig(),
            PlayerLayoutOrientation.Landscape,
        )
        PlayerLayoutPreset.Minimal.matches(minimal, PlayerLayoutOrientation.Landscape) shouldBe true
        minimal.regionFor(PlayerLayoutOrientation.Landscape, PlayerLayoutSlot.PictureInPicture) shouldBe
            PlayerLayoutRegion.Hidden
    }
}
