package eu.kanade.presentation.reader.novel

import eu.kanade.tachiyomi.ui.reader.novel.NovelRichContentBlock
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class NovelReaderRoutingTest {

    @Test
    fun `custom styles force WebView in chapter scroll mode`() {
        val result = shouldStartInWebView(
            preferWebViewRenderer = false,
            richNativeRendererExperimentalEnabled = true,
            pageReaderEnabled = false,
            contentBlocksCount = 20,
            richContentUnsupportedFeaturesDetected = false,
            bookModeEnabled = false,
            hasCustomStylesOrScripts = true,
        )
        assertTrue(result)
    }

    @Test
    fun `chapter page mode takes priority over custom styles`() {
        val result = shouldStartInWebView(
            preferWebViewRenderer = true,
            richNativeRendererExperimentalEnabled = false,
            pageReaderEnabled = true,
            contentBlocksCount = 20,
            richContentUnsupportedFeaturesDetected = true,
            bookModeEnabled = false,
            hasCustomStylesOrScripts = true,
        )
        assertFalse(result)
    }

    @Test
    fun `book mode always keeps legacy chapter WebView off`() {
        val result = shouldStartInWebView(
            preferWebViewRenderer = true,
            richNativeRendererExperimentalEnabled = false,
            pageReaderEnabled = false,
            contentBlocksCount = 0,
            richContentUnsupportedFeaturesDetected = true,
            bookModeEnabled = true,
            hasCustomStylesOrScripts = true,
        )
        assertFalse(result)
    }

    @Test
    fun `syncShowWebViewWithReaderSettings switches immediately when custom styles change`() {
        val toWebView = syncShowWebViewWithReaderSettings(
            currentShowWebView = false,
            preferWebViewRenderer = false,
            richNativeRendererExperimentalEnabled = true,
            pageReaderEnabled = false,
            contentBlocksCount = 10,
            richContentUnsupportedFeaturesDetected = false,
            bookModeEnabled = false,
            hasCustomStylesOrScripts = true,
        )
        assertTrue(toWebView)

        val backToNative = syncShowWebViewWithReaderSettings(
            currentShowWebView = true,
            preferWebViewRenderer = false,
            richNativeRendererExperimentalEnabled = true,
            pageReaderEnabled = false,
            contentBlocksCount = 10,
            richContentUnsupportedFeaturesDetected = false,
            bookModeEnabled = false,
            hasCustomStylesOrScripts = false,
        )
        assertFalse(backToNative)
    }

    @Test
    fun `shouldUseRichNativeScrollRenderer returns false when custom styles are active`() {
        val blocks = listOf(NovelRichContentBlock.Paragraph(segments = emptyList()))
        assertFalse(
            shouldUseRichNativeScrollRenderer(
                richNativeRendererExperimentalEnabled = true,
                showWebView = false,
                usePageReader = false,
                bionicReadingEnabled = false,
                richContentBlocks = blocks,
                richContentUnsupportedFeaturesDetected = false,
                hasCustomStylesOrScripts = true,
            ),
        )
        assertTrue(
            shouldUseRichNativeScrollRenderer(
                richNativeRendererExperimentalEnabled = true,
                showWebView = false,
                usePageReader = false,
                bionicReadingEnabled = false,
                richContentBlocks = blocks,
                richContentUnsupportedFeaturesDetected = false,
                hasCustomStylesOrScripts = false,
            ),
        )
    }

    @Test
    fun `empty content blocks always route to WebView outside book mode`() {
        assertEquals(
            true,
            shouldStartInWebView(
                preferWebViewRenderer = false,
                richNativeRendererExperimentalEnabled = true,
                pageReaderEnabled = true,
                contentBlocksCount = 0,
                richContentUnsupportedFeaturesDetected = false,
                bookModeEnabled = false,
                hasCustomStylesOrScripts = false,
            ),
        )
    }
}
