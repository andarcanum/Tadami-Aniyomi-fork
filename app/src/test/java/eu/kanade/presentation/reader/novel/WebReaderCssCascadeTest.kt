package eu.kanade.presentation.reader.novel

import eu.kanade.tachiyomi.ui.reader.novel.setting.NovelReaderAppearanceMode
import eu.kanade.tachiyomi.ui.reader.novel.setting.NovelReaderBackgroundTexture
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class WebReaderCssCascadeTest {

    private fun sampleCss(
        customCss: String = "",
        useCascadeLayers: Boolean = true,
    ): String = buildWebReaderCssText(
        fontFaceCss = "",
        paddingTop = 16,
        paddingBottom = 24,
        paddingHorizontal = 20,
        fontSizePx = 18f,
        lineHeightMultiplier = 1.5f,
        paragraphSpacingPx = 12,
        textAlignCss = "left",
        firstLineIndentCss = "2em",
        textColorHex = "#EEEEEE",
        backgroundHex = "#121212",
        appearanceMode = NovelReaderAppearanceMode.THEME,
        backgroundTexture = NovelReaderBackgroundTexture.NONE,
        oledEdgeGradient = false,
        backgroundImageUrl = null,
        fontFamilyName = "Georgia",
        customCss = customCss,
        textShadowCss = null,
        forceBoldText = false,
        forceItalicText = false,
        winterNovelLampEnabled = false,
        isEInkMode = false,
        useCascadeLayers = useCascadeLayers,
    )

    @Test
    fun `cascade layers wrap reader css and expose tadami variables`() {
        val css = sampleCss(customCss = "p { color: red; }", useCascadeLayers = true)
        assertTrue(css.contains("@layer an-reader"))
        assertTrue(css.contains("--tadami-bg: var(--an-reader-bg);"))
        assertTrue(css.contains("--tadami-fg: var(--an-reader-fg);"))
        assertTrue(css.contains("--tadami-padding-bottom: var(--an-reader-padding-bottom);"))
        assertTrue(css.contains(":where(body)"))
        assertFalse(css.contains("!important"))
        assertFalse(css.contains("color: red"))
    }

    @Test
    fun `webview below 99 fallback omits layer wrapper and important`() {
        assertFalse(shouldUseCascadeLayersForWebViewVersion("98.0.4758.101"))
        assertTrue(shouldUseCascadeLayersForWebViewVersion("99.0.4844.58"))
        assertTrue(shouldUseCascadeLayersForWebViewVersion("120.0.0.0"))
        assertTrue(shouldUseCascadeLayersForWebViewVersion(null))

        val css = sampleCss(useCascadeLayers = false)
        assertFalse(css.contains("@layer an-reader"))
        assertTrue(css.contains(":where(body)"))
        assertFalse(css.contains("!important"))
    }

    @Test
    fun `initial html places tadami custom css last in head and escapes closing style tag`() {
        val html = buildInitialWebReaderHtml(
            rawHtml = "<html><head><style>p { color: blue !important; }</style></head><body><p>Text</p></body></html>",
            readerCss = sampleCss(useCascadeLayers = true),
            hideUntilReveal = true,
            customCss = "p { color: green; }</style><script>alert(1)</script>",
            isDarkTheme = true,
            mode = "chapter",
            useCascadeLayers = true,
        )
        assertTrue(html.contains("data-tadami-mode=\"chapter\""))
        assertTrue(html.contains("data-tadami-theme=\"dark\""))
        assertTrue(html.contains("class=\"tadami-reader-content\""))
        assertTrue(html.contains("@layer an-plugin"))
        assertFalse(html.contains("color: blue !important"))

        val readerStyleIdx = html.indexOf("id=\"$WEB_READER_STYLE_ELEMENT_ID\"")
        val customStyleIdx = html.indexOf("id=\"$WEB_READER_CUSTOM_STYLE_ELEMENT_ID\"")
        val headCloseIdx = html.indexOf("</head>")
        assertTrue(readerStyleIdx in 0 until customStyleIdx)
        assertTrue(customStyleIdx < headCloseIdx)
        assertTrue(html.contains("<\\\\/style><script>alert(1)</script>"))
    }

    @Test
    fun `book overrides use cascade layer and where selector without important`() {
        val layered = buildNovelBookReaderContentOverridesCss(useCascadeLayers = true)
        assertTrue(layered.contains("@layer an-reader"))
        assertTrue(layered.contains(":where(#an-book-content)"))
        assertFalse(layered.contains("!important"))

        val flat = buildNovelBookReaderContentOverridesCss(useCascadeLayers = false)
        assertFalse(flat.contains("@layer an-reader"))
        assertTrue(flat.contains(":where(#an-book-content)"))
        assertFalse(flat.contains("!important"))
    }

    @Test
    fun `descendants inherit color and root rules read tadami variables`() {
        val css = buildWebReaderCssText(
            fontFaceCss = "",
            paddingTop = 10,
            paddingBottom = 10,
            paddingHorizontal = 16,
            fontSizePx = 16f,
            lineHeightMultiplier = 1.6f,
            paragraphSpacingPx = 12,
            textAlignCss = "justify",
            firstLineIndentCss = null,
            textColorHex = "#111111",
            backgroundHex = "#FFFFFF",
            appearanceMode = NovelReaderAppearanceMode.THEME,
            backgroundTexture = NovelReaderBackgroundTexture.NONE,
            oledEdgeGradient = false,
            backgroundImageUrl = null,
            fontFamilyName = "Georgia",
            customCss = "",
            textShadowCss = null,
            forceBoldText = false,
            forceItalicText = false,
            useCascadeLayers = true,
        )
        assertTrue(css.contains("background: var(--tadami-bg, var(--an-reader-bg));"))
        assertTrue(css.contains("color: var(--tadami-fg, var(--an-reader-fg));"))
        assertTrue(css.contains("color: inherit;"))
        assertTrue(css.contains("line-height: inherit;"))
        assertTrue(css.contains("font-family: inherit;"))
        assertFalse(css.contains(":where(body, body *:not("))
    }

    @Test
    fun `atmosphere texture css uses interceptable virtual https urls instead of file android asset`() {
        val paper = buildWebReaderAtmosphereCss(
            appearanceMode = NovelReaderAppearanceMode.THEME,
            backgroundTexture = NovelReaderBackgroundTexture.PAPER_GRAIN,
            oledEdgeGradient = false,
            backgroundImageUrl = null,
            isEInkMode = false,
        )
        assertTrue(paper.contains("${READER_TEXTURE_ASSET_URL_PREFIX}texture_paper.webp"))
        assertFalse(paper.contains("file:///android_asset/textures/"))

        val linen = buildWebReaderAtmosphereCss(
            appearanceMode = NovelReaderAppearanceMode.THEME,
            backgroundTexture = NovelReaderBackgroundTexture.LINEN,
            oledEdgeGradient = false,
            backgroundImageUrl = null,
            isEInkMode = false,
        )
        assertTrue(linen.contains("${READER_TEXTURE_ASSET_URL_PREFIX}texture_linen.webp"))
        assertFalse(linen.contains("file:///android_asset/textures/"))

        val winter = buildWebReaderAtmosphereCss(
            appearanceMode = NovelReaderAppearanceMode.THEME,
            backgroundTexture = NovelReaderBackgroundTexture.WINTER_PAPER,
            oledEdgeGradient = false,
            backgroundImageUrl = null,
            backgroundHex = "#F2EBDD",
            winterNovelLampEnabled = false,
            isEInkMode = false,
        )
        assertTrue(winter.contains("${READER_TEXTURE_ASSET_URL_PREFIX}winter_washi_paper_texture.webp"))
        assertTrue(winter.contains("background-repeat: no-repeat;"))
        assertTrue(winter.contains("background-size: cover;"))
        assertTrue(winter.contains("background-position: center center;"))
        assertFalse(winter.contains("file:///android_asset/textures/"))
    }
}
