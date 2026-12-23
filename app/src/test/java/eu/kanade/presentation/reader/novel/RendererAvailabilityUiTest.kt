package eu.kanade.presentation.reader.novel

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class RendererAvailabilityUiTest {

    @Test
    fun `custom styles disable rich native renderer with CUSTOM_STYLES reason outside chapter page mode`() {
        val scroll = resolveRendererSettingsAvailability(
            pageReaderEnabled = false,
            showWebView = true,
            bionicReadingEnabled = false,
            bookModeEnabled = false,
            hasCustomStylesOrScripts = true,
        )
        assertFalse(scroll.richNativeEnabled)
        assertEquals(RendererSettingDisableReason.CUSTOM_STYLES, scroll.richNativeReason)

        val book = resolveRendererSettingsAvailability(
            pageReaderEnabled = true,
            showWebView = false,
            bionicReadingEnabled = false,
            bookModeEnabled = true,
            hasCustomStylesOrScripts = true,
        )
        assertFalse(book.richNativeEnabled)
        assertEquals(RendererSettingDisableReason.CUSTOM_STYLES, book.richNativeReason)
    }

    @Test
    fun `chapter page mode stays available and warns instead of forcing CUSTOM_STYLES`() {
        val pageMode = resolveRendererSettingsAvailability(
            pageReaderEnabled = true,
            showWebView = false,
            bionicReadingEnabled = false,
            bookModeEnabled = false,
            hasCustomStylesOrScripts = true,
        )
        assertFalse(pageMode.preferWebViewEnabled)
        assertEquals(RendererSettingDisableReason.PAGE_MODE, pageMode.preferWebViewReason)
        assertTrue(pageMode.richNativeEnabled)
        assertNull(pageMode.richNativeReason)
    }

    @Test
    fun `normalizeSmartQuotes replaces curly quotes with straight ascii quotes`() {
        assertEquals(
            "p[data-x=\"a\"] { content: 'b'; }",
            normalizeSmartQuotes("p[data-x=“a”] { content: ‘b’; }"),
        )
    }

    @Test
    fun `formatCustomCodeSubtitle formats empty active scope and page mode warning`() {
        assertEquals(
            "Empty",
            formatCustomCodeSubtitle("", emptyLabel = "Empty", activeLabel = "Active · 0 chars"),
        )
        assertEquals(
            "Active · 42 chars · This source · Inactive in Page Mode",
            formatCustomCodeSubtitle(
                code = "p { color: red; }",
                emptyLabel = "Empty",
                activeLabel = "Active · 42 chars",
                sourceScopeLabel = "This source",
                inactivePageModeLabel = "Inactive in Page Mode",
            ),
        )
    }
}
