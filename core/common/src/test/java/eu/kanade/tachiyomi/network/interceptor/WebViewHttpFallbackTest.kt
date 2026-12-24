package eu.kanade.tachiyomi.network.interceptor

import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class WebViewHttpFallbackTest {

    private val cleanHtml = "<html><head><title>Overgeared</title></head><body>" +
        buildString {
            repeat(20) { index ->
                append("<p>Chapter content paragraph $index with enough text for clean page detection.</p>")
            }
        } +
        "</body></html>"

    private val challengeHtml = "<html><head><title>Just a moment...</title></head><body>" +
        "<div>Checking browser</div>" +
        buildString {
            repeat(20) { index ->
                append("<p>Checking browser paragraph $index with filler text.</p>")
            }
        } +
        "</body></html>"

    @Test
    fun `dom capture eligibility accepts html GETs and rejects auth custom headers json post binary`() {
        assertTrue(isWebViewDomCaptureEligible(getRequest()))
        assertTrue(isWebViewDomCaptureEligible(getRequest { header("Accept", "text/html,application/xhtml+xml") }))
        assertTrue(isWebViewDomCaptureEligible(getRequest { header("Accept", "application/json, text/html") }))
        assertTrue(isWebViewDomCaptureEligible(getRequest { header("Accept", "*/*") }))

        assertFalse(isWebViewDomCaptureEligible(getRequest { header("Accept", "application/json") }))
        assertFalse(isWebViewDomCaptureEligible(getRequest { header("Accept", "text/json") }))
        assertFalse(isWebViewDomCaptureEligible(getRequest { header("X-Page-Token", "abc") }))
        assertFalse(isWebViewDomCaptureEligible(getRequest { header("authorization", "Bearer token") }))
        assertFalse(
            isWebViewDomCaptureEligible(
                Request.Builder()
                    .url("https://example.org/page")
                    .post("".toRequestBody())
                    .build(),
            ),
        )
        assertFalse(isWebViewDomCaptureEligible(getRequest("https://example.org/image.jpg")))
    }

    @Test
    fun `buildCapturedHtmlResponse accepts clean html and rejects challenge short and ineligible responses`() {
        val request = getRequest()

        val response = buildCapturedHtmlResponse(request, cleanHtml, request.url.toString())
        assertNotNull(response)
        response!!.use {
            assertEquals(200, it.code)
            assertEquals(cleanHtml, it.body.string())
            assertEquals("text/html; charset=utf-8", it.header("Content-Type"))
        }

        assertNull(buildCapturedHtmlResponse(request, "<html><body>short</body></html>"))
        assertNull(buildCapturedHtmlResponse(request, challengeHtml))
        assertNull(
            buildCapturedHtmlResponse(
                getRequest { header("Accept", "application/json") },
                cleanHtml,
            ),
        )
        assertNull(
            buildCapturedHtmlResponse(
                getRequest { header("X-Page-Token", "abc") },
                cleanHtml,
            ),
        )
    }

    @Test
    fun `sameOriginReferrer keeps same origin referrers and drops cross origin referrers`() {
        assertEquals(
            "https://example.org/other/path",
            sameOriginReferrer(getRequest { header("Referer", "https://example.org/other/path") }),
        )
        assertNull(sameOriginReferrer(getRequest { header("Referer", "https://evil.example/path") }))
        assertNull(sameOriginReferrer(getRequest { header("Referer", "http://example.org/other") }))
        assertNull(sameOriginReferrer(getRequest { header("Referer", "https://example.org:8443/other") }))
        assertNull(sameOriginReferrer(getRequest()))
    }

    @Test
    fun `parseWebViewFetchPayload accepts clean dom fallback payloads and rejects challenge payloads`() {
        val request = getRequest()
        val cleanPayload = """{"ok":true,"mode":"dom","status":200,"url":"https://example.org/page",""" +
            """"headers":{"Content-Type":"text/html; charset=utf-8"},"body":"$cleanHtml"}"""
        val cleanResponse = parseWebViewFetchPayload(request, cleanPayload)
        assertNotNull(cleanResponse)
        cleanResponse!!.use {
            assertEquals(200, it.code)
            assertEquals(cleanHtml, it.body.string())
            assertEquals("text/html; charset=utf-8", it.header("Content-Type"))
        }

        val challengePayload = """{"ok":true,"mode":"dom","status":200,"url":"https://example.org/page",""" +
            """"headers":{"Content-Type":"text/html; charset=utf-8"},"body":"$challengeHtml"}"""
        assertNull(parseWebViewFetchPayload(request, challengePayload))
    }

    private fun getRequest(
        url: String = "https://example.org/page",
        configure: Request.Builder.() -> Unit = {},
    ): Request = Request.Builder()
        .url(url)
        .apply(configure)
        .build()
}
