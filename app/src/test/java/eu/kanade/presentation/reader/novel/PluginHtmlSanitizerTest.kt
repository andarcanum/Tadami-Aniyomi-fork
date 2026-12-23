package eu.kanade.presentation.reader.novel

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class PluginHtmlSanitizerTest {

    @Test
    fun `strips script tags event handlers javascript urls and iframe srcdoc`() {
        val dirty = """
            <html>
            <head><script>window.evil = true;</script></head>
            <body>
                <p onclick="alert(1)" ONMOUSEOVER="x()">Hello <b>world</b></p>
                <a href="javascript:alert(2)">Bad link</a>
                <a href="https://example.com">Good link</a>
                <iframe srcdoc="<script>alert(3)</script>"></iframe>
            </body>
            </html>
        """.trimIndent()

        val clean = sanitizePluginHtmlForDisabledJs(dirty)
        assertFalse(clean.contains("<script", ignoreCase = true))
        assertFalse(clean.contains("onclick", ignoreCase = true))
        assertFalse(clean.contains("ONMOUSEOVER", ignoreCase = true))
        assertFalse(clean.contains("javascript:", ignoreCase = true))
        assertFalse(clean.contains("srcdoc", ignoreCase = true))
        assertTrue(clean.contains("Hello <b>world</b>"))
        assertTrue(clean.contains("https://example.com"))
    }

    @Test
    fun `blank input returns blank unchanged`() {
        assertTrue(sanitizePluginHtmlForDisabledJs("").isEmpty())
    }
}
