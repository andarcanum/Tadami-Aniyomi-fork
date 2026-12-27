package eu.kanade.presentation.reader.novel

import eu.kanade.tachiyomi.ui.reader.novel.NovelBookDocument
import eu.kanade.tachiyomi.ui.reader.novel.NovelBookEngineFlow
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class CustomJsLifecycleTest {

    @Test
    fun `buildCustomJsRunnerScript wraps code with try catch and status callback`() {
        val script = buildCustomJsRunnerScript(
            customJs = "console.log(tadami.mode);",
            mode = "chapter",
            bridgeName = WEB_READER_SELECTION_BRIDGE_NAME,
            sectionIndex = 2,
            chapterId = 42L,
        )
        assertTrue(script.contains("new Function('tadami'"))
        assertTrue(script.contains("onCustomJsStatus(true, '')"))
        assertTrue(script.contains("onCustomJsStatus(false, msg)"))
        assertTrue(script.contains("mode: \"chapter\""))
        assertTrue(script.contains("section: 2"))
        assertTrue(script.contains("chapterId: 42"))
        assertTrue(script.contains("element: document.body"))
    }

    @Test
    fun `book engine html escapes closing script tag and html comment inside customJs`() {
        val doc = NovelBookDocument(
            sectionIndex = 0,
            chapterId = 10L,
            html = "<p>Text</p>",
            baseUrl = "https://example.com/",
        )
        val html = buildNovelBookEngineDocumentHtml(
            document = doc,
            flow = NovelBookEngineFlow.SCROLLED,
            customJs = "const s = '</script><!--'; console.log(s);",
        )
        val scriptStart = html.indexOf("const CUSTOM_JS_CODE = ")
        val scriptEnd = html.indexOf(";", scriptStart)
        val line = html.substring(scriptStart, scriptEnd)
        assertTrue(!line.contains("</script>"))
        assertTrue(line.contains("<\\/script>"))
        assertTrue(line.contains("<\\!--"))
    }

    @Test
    fun `book engine html exposes tadami attributes custom css last and section hook`() {
        val doc = NovelBookDocument(
            sectionIndex = 1,
            chapterId = 99L,
            html = "<p>Body</p>",
            baseUrl = "https://example.com/",
        )
        val html = buildNovelBookEngineDocumentHtml(
            document = doc,
            flow = NovelBookEngineFlow.SCROLLED,
            documentGeneration = 7L,
            readerCss = ":where(body) { font-size: 16px; }",
            customCss = ".tadami-reader-content { padding-bottom: 80px; }</style>",
            customJs = "console.log(tadami.section);",
            isDarkTheme = true,
            useCascadeLayers = true,
        )
        assertTrue(html.contains("data-tadami-mode=\"book-scrolled\""))
        assertTrue(html.contains("data-tadami-theme=\"dark\""))
        assertTrue(html.contains("id=\"an-book-viewport\" class=\"tadami-reader-viewport\""))
        assertTrue(html.contains("id=\"an-book-content\" class=\"tadami-reader-content\""))
        assertTrue(html.contains("class=\"an-book-section tadami-chapter\""))
        assertTrue(html.contains("tadami:section-mounted"))
        assertTrue(html.contains("onCustomJsStatus"))
        assertTrue(html.contains("<\\\\/style>"))

        val customCssIdx = html.indexOf("id=\"$WEB_READER_CUSTOM_STYLE_ELEMENT_ID\"")
        val headCloseIdx = html.indexOf("</head>")
        assertTrue(customCssIdx in 0 until headCloseIdx)
    }

    @Test
    fun `isStorageSecurityError detects localStorage and sessionStorage errors`() {
        assertTrue(isStorageSecurityError("SecurityError: Failed to read the 'localStorage' property"))
        assertTrue(isStorageSecurityError("Cannot access sessionStorage"))
        assertTrue(isStorageSecurityError("TypeError: foo is not a function").not())
        assertTrue(isStorageSecurityError(null).not())
    }
}
