package eu.kanade.tachiyomi.network.interceptor

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class CloudflareChallengeDetectorTest {

    @Test
    fun `cloudflare server check is case insensitive and rejects others`() {
        assertTrue(CloudflareChallengeDetector.isCloudflareServer("cloudflare"))
        assertTrue(CloudflareChallengeDetector.isCloudflareServer("Cloudflare"))
        assertTrue(CloudflareChallengeDetector.isCloudflareServer("cloudflare-nginx"))
        assertFalse(CloudflareChallengeDetector.isCloudflareServer("nginx"))
        assertFalse(CloudflareChallengeDetector.isCloudflareServer(null))
    }

    @Test
    fun `managed challenge is detected from cf-mitigated header`() {
        assertTrue(CloudflareChallengeDetector.isManagedChallenge("challenge"))
        assertTrue(CloudflareChallengeDetector.isManagedChallenge("Challenge"))
        assertTrue(CloudflareChallengeDetector.isManagedChallenge(" challenge "))
        assertFalse(CloudflareChallengeDetector.isManagedChallenge(null))
        assertFalse(CloudflareChallengeDetector.isManagedChallenge(""))
    }

    @Test
    fun `classic just a moment interstitial is now detected`() {
        // Раньше этот кейс без cf-mitigated НЕ ловился.
        val body = """
            <!DOCTYPE html><html><head><title>Just a moment...</title></head>
            <body><div class="cf-browser-verification"></div>
            <script>window._cf_chl_opt={cvId:'3'};</script>
            <script src="/cdn-cgi/challenge-platform/h/b/orchestrate/chl_page"></script>
            </body></html>
        """.trimIndent()
        assertTrue(CloudflareChallengeDetector.hasChallengeMarkers(body))
        assertFalse(CloudflareChallengeDetector.hasInteractiveMarkers(body))
        assertEquals(
            CloudflareChallengeType.INTERSTITIAL,
            CloudflareChallengeDetector.classify(503, "cloudflare", null, body),
        )
    }

    @Test
    fun `turnstile widget is detected as interactive`() {
        val body = """
            <div class="cf-turnstile" data-sitekey="0x4AAA"></div>
            <iframe src="https://challenges.cloudflare.com/cdn-cgi/challenge-platform"></iframe>
        """.trimIndent()
        assertTrue(CloudflareChallengeDetector.hasInteractiveMarkers(body))
        assertEquals(
            CloudflareChallengeType.INTERACTIVE,
            CloudflareChallengeDetector.classify(403, "cloudflare", "challenge", body),
        )
    }

    @Test
    fun `error page markers are still detected`() {
        val body = "<div id=\"challenge-error-title\">Error</div>"
        assertTrue(CloudflareChallengeDetector.hasChallengeMarkers(body))
        assertEquals(
            CloudflareChallengeType.ERROR,
            CloudflareChallengeDetector.classify(403, "cloudflare", null, body),
        )
    }

    @Test
    fun `managed challenge classified when no body markers present`() {
        assertEquals(
            CloudflareChallengeType.MANAGED,
            CloudflareChallengeDetector.classify(403, "cloudflare", "challenge", ""),
        )
    }

    @Test
    fun `normal cloudflare page is not a challenge`() {
        val body = "<html><body>Regular content served via Cloudflare CDN</body></html>"
        assertFalse(CloudflareChallengeDetector.hasChallengeMarkers(body))
        assertEquals(
            CloudflareChallengeType.NONE,
            CloudflareChallengeDetector.classify(403, "cloudflare", null, body),
        )
    }

    @Test
    fun `non error code or non cloudflare server is never a challenge`() {
        val body = "window._cf_chl_opt"
        assertEquals(
            CloudflareChallengeType.NONE,
            CloudflareChallengeDetector.classify(200, "cloudflare", "challenge", body),
        )
        assertEquals(
            CloudflareChallengeType.NONE,
            CloudflareChallengeDetector.classify(403, "nginx", "challenge", body),
        )
    }

    @Test
    fun `managed challenge on 429 and 401 is classified (P2)`() {
        assertEquals(
            CloudflareChallengeType.MANAGED,
            CloudflareChallengeDetector.classify(429, "cloudflare", "challenge", ""),
        )
        assertEquals(
            CloudflareChallengeType.MANAGED,
            CloudflareChallengeDetector.classify(401, "cloudflare", "challenge", ""),
        )
    }

    @Test
    fun `429 rate limit without challenge markers is not a challenge (P2)`() {
        val body = "<html><body>error code: 1015</body></html>"
        assertEquals(
            CloudflareChallengeType.NONE,
            CloudflareChallengeDetector.classify(429, "cloudflare", null, body),
        )
    }

    @Test
    fun `429 with interstitial markers is a challenge (P2)`() {
        val body = "<script>window._cf_chl_opt={cvId:'3'};</script>"
        assertEquals(
            CloudflareChallengeType.INTERSTITIAL,
            CloudflareChallengeDetector.classify(429, "cloudflare", null, body),
        )
    }

    @Test
    fun `isBlockingChallengePage detects challenge titles and active containers`() {
        val justAMoment = "<html><head><title>Just a moment...</title></head><body>Checking...</body></html>"
        val botVerification = "<html><head><title>Bot Verification</title></head><body>Checking...</body></html>"
        val activeContainer = "<html><body><div id=\"challenge-stage\"></div></body></html>"
        val errorTitle = "<html><body><span id=\"challenge-error-title\">Failed</span></body></html>"

        assertTrue(CloudflareChallengeDetector.isBlockingChallengePage(justAMoment))
        assertTrue(CloudflareChallengeDetector.isBlockingChallengePage(botVerification))
        assertTrue(CloudflareChallengeDetector.isBlockingChallengePage(activeContainer))
        assertTrue(CloudflareChallengeDetector.isBlockingChallengePage(errorTitle))
    }

    @Test
    fun `isBlockingChallengePage does not falsely flag substantive chapter pages with turnstile comments`() {
        val paragraphs = (1..50).joinToString("\n") { "<p>This is paragraph $it of a long chapter in the novel.</p>" }
        val chapterWithTurnstileCommentForm = """
            <!DOCTYPE html>
            <html>
            <head><title>Chapter 105 - The Dungeon Boss</title></head>
            <body>
            <h1>Chapter 105</h1>
            $paragraphs
            <form id="commentform">
                <h3>Leave a comment</h3>
                <div class="cf-turnstile" data-sitekey="0x4AAAAAA"></div>
            </form>
            </body>
            </html>
        """.trimIndent()

        // Substantive content (paragraphs) with comment widget must NOT be flagged as blocking challenge
        assertTrue(chapterWithTurnstileCommentForm.length > 1000)
        assertFalse(CloudflareChallengeDetector.isBlockingChallengePage(chapterWithTurnstileCommentForm))
    }

    @Test
    fun `isBlockingChallengePage flags short pages dominated by turnstile challenge`() {
        val shortTurnstilePage = """
            <!DOCTYPE html>
            <html>
            <head><title>Verify</title></head>
            <body>
            <div class="cf-turnstile" data-sitekey="0x4AAAAAA"></div>
            </body>
            </html>
        """.trimIndent()

        assertTrue(CloudflareChallengeDetector.isBlockingChallengePage(shortTurnstilePage))
    }

    @Test
    fun `ddos guard server and markers are detected`() {
        assertTrue(CloudflareChallengeDetector.isDdosGuardServer("ddos-guard"))
        assertTrue(CloudflareChallengeDetector.isDdosGuardServer("DDoS-Guard"))
        assertFalse(CloudflareChallengeDetector.isDdosGuardServer("cloudflare"))
        assertFalse(CloudflareChallengeDetector.isDdosGuardServer(null))

        val html = "<!DOCTYPE html><html><head><title>DDoS-Guard</title></head><body>Checking...</body></html>"
        assertTrue(CloudflareChallengeDetector.hasDdosGuardMarkers(html))
        assertEquals(
            AntiBotProvider.DDOS_GUARD,
            CloudflareChallengeDetector.detectAntiBotProvider(403, "ddos-guard", null, html),
        )
        assertTrue(CloudflareChallengeDetector.isAntiBotChallengeResponse(403, "ddos-guard", null, html))
        // Markers alone (no server header) are enough on a short HTML challenge page.
        assertTrue(
            CloudflareChallengeDetector.isAntiBotChallengeResponse(
                503,
                null,
                null,
                "<html><body>__ddg2_ check.ddos-guard.net</body></html>",
            ),
        )
        assertTrue(
            CloudflareChallengeDetector.isAntiBotChallengeResponse(
                429,
                "ddos-guard",
                null,
                "<html><body><div id=\"ddg-l10n-title\">DDoS protection by DDoS-Guard</div></body></html>",
            ),
        )
    }

    @Test
    fun `ddos guard json api 403 errors are not intercepted`() {
        val jsonError = """{"error":"forbidden","status":403}"""
        assertFalse(
            CloudflareChallengeDetector.isAntiBotChallengeResponse(403, "ddos-guard", null, jsonError),
        )
        assertFalse(
            CloudflareChallengeDetector.isAntiBotChallengeResponse(403, null, null, jsonError),
        )
        assertEquals(
            AntiBotProvider.NONE,
            CloudflareChallengeDetector.detectAntiBotProvider(403, "ddos-guard", null, jsonError),
        )
    }

    @Test
    fun `generic js challenges are detected on 403 and 503 html pages`() {
        val checking = "<html><head><title>Checking your browser</title></head>" +
            "<body>Enable JavaScript and cookies to continue</body></html>"
        assertEquals(
            AntiBotProvider.GENERIC_JS,
            CloudflareChallengeDetector.detectAntiBotProvider(403, "nginx", null, checking),
        )
        assertTrue(
            CloudflareChallengeDetector.isAntiBotChallengeResponse(
                503,
                null,
                null,
                "<html><script>stormwall</script></html>",
            ),
        )
        assertTrue(
            CloudflareChallengeDetector.isAntiBotChallengeResponse(
                403,
                null,
                null,
                "<html><body>qrator protection</body></html>",
            ),
        )
        // Generic JS challenge only applies to 403/503, not 429 or 200.
        assertFalse(
            CloudflareChallengeDetector.isAntiBotChallengeResponse(429, null, null, checking),
        )
        assertFalse(
            CloudflareChallengeDetector.isAntiBotChallengeResponse(200, null, null, checking),
        )
    }

    @Test
    fun `cloudflare classification still wins via anti bot provider helper`() {
        val managedBody = ""
        assertEquals(
            AntiBotProvider.CLOUDFLARE,
            CloudflareChallengeDetector.detectAntiBotProvider(403, "cloudflare", "challenge", managedBody),
        )
        val interstitial = "<script>window._cf_chl_opt={cvId:'3'};</script>"
        assertTrue(CloudflareChallengeDetector.isAntiBotChallengeResponse(503, "cloudflare", null, interstitial))
        assertEquals(
            AntiBotProvider.NONE,
            CloudflareChallengeDetector.detectAntiBotProvider(403, "nginx", null, "<html>ok</html>"),
        )
    }

    @Test
    fun `probes recognize ddos guard challenge markers and dom`() {
        assertTrue(CloudflareChallengeDetector.challengeMarkersProbeJs.contains("ddos-guard"))
        assertTrue(CloudflareChallengeDetector.challengeMarkersProbeJs.contains("ddg-l10n-title"))
        assertTrue(CloudflareChallengeDetector.challengeMarkersProbeJs.contains("checking your browser"))
        assertTrue(CloudflareChallengeDetector.pageReadyProbeJs.contains("ddos-guard"))
        assertTrue(CloudflareChallengeDetector.pageReadyProbeJs.contains("ddg-l10n-title"))
        assertTrue(CloudflareChallengeDetector.pageReadyProbeJs.contains("checking your browser"))
    }

    @Test
    fun `localized russian interstitial with paragraphs and challenge platform is blocking`() {
        val paragraphs = (1..3).joinToString("\n") {
            "<p>Подтвердите, что вы человек: проверка безопасности $it. ${"x".repeat(120)}</p>"
        }
        val body = """<!DOCTYPE html><html><head><title>Один момент…</title></head><body>""" +
            paragraphs +
            """<script src="/cdn-cgi/challenge-platform/h/b/orchestrate/chl_page"></script></body></html>"""
        assertTrue(body.length >= 300)
        assertTrue(CloudflareChallengeDetector.isBlockingChallengePage(body))
        assertTrue(CloudflareChallengeDetector.isChallengeTitle("один момент…"))
    }

    @Test
    fun `probes include authoritative cloudflare signals localized titles and chromium error pages`() {
        listOf(
            CloudflareChallengeDetector.challengeMarkersProbeJs,
            CloudflareChallengeDetector.pageReadyProbeJs,
            CloudflareChallengeDetector.interactiveWidgetProbeJs,
        ).forEach { probe ->
            assertTrue(probe.contains("_cf_chl_opt"), "missing _cf_chl_opt")
            assertTrue(probe.contains("/cdn-cgi/challenge-platform/"), "missing challenge platform")
            assertTrue(probe.contains("один момент"), "missing localized russian title")
            assertTrue(probe.contains("chrome-error://"), "missing chromium error page")
        }
    }

    @Test
    fun `content page with footer turnstile and no authoritative markers stays non blocking`() {
        val paragraphs = (1..20).joinToString("\n") {
            "<p>Chapter content paragraph $it with enough extra text to make this a substantive page.</p>"
        }
        val body = """<!DOCTYPE html><html><head><title>Chapter 12</title></head><body>""" +
            paragraphs +
            """<div class="cf-turnstile" data-sitekey="0x4AAA"></div></body></html>"""
        assertFalse(CloudflareChallengeDetector.isBlockingChallengePage(body))
    }
}
