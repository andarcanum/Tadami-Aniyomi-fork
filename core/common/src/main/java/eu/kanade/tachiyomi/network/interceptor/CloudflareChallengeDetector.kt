package eu.kanade.tachiyomi.network.interceptor

import java.util.Locale

/**
 * Чистый (без Android/WebView-зависимостей) классификатор ответов Cloudflare.
 *
 * Вынесен отдельно от [CloudflareInterceptor], чтобы:
 *  - логика детектирования покрывалась модульными тестами без эмулятора;
 *  - один и тот же набор маркеров использовался везде (интерцептор + резолвер).
 *
 * Раньше интерцептор ловил всего два маркера (`challenge-error-title` /
 * `challenge-error-text`) — это маркеры СТРАНИЦЫ ОШИБКИ (challenge провален),
 * а не самого интерстишала «Just a moment…». Из-за этого классические
 * JS-челленджи без `cf-mitigated` могли не распознаться. Здесь набор
 * маркеров расширен и разделён по типам challenge.
 */
object CloudflareChallengeDetector {

    private val cloudflareServers = setOf("cloudflare", "cloudflare-nginx")
    private val ddosGuardServers = setOf("ddos-guard")

    /**
     * Интерактивный challenge (Turnstile / managed challenge с виджетом):
     * требует действия человека, автоматически не пройдётся.
     */
    val interactiveMarkers = listOf(
        "cf-turnstile",
        "challenges.cloudflare.com",
        "data-sitekey",
    )

    /**
     * Неинтерактивный интерстишал («Just a moment…», JS-челлендж):
     * проходится автоматически в WebView.
     */
    val interstitialMarkers = listOf(
        "_cf_chl_opt",
        "cf_chl_opt",
        "/cdn-cgi/challenge-platform/",
        "challenge-platform",
        "cf-browser-verification",
        "cf-challenge-running",
        "just a moment",
        "один момент",
        "подождите",
        "секундочку",
        "требуется внимание",
        "подтвердите, что вы человек",
        "un instant",
        "einen moment",
        "un momento",
        "请稍候",
        "しばらくお待ちください",
        "잠시만 기다려",
        "проверки безопасности",
        "проверка безопасности",
        "выполнение проверки",
    )

    /**
     * Страница ошибки challenge (челлендж провален/сломан).
     */
    val errorMarkers = listOf(
        "challenge-error-title",
        "challenge-error-text",
    )

    val ddosGuardMarkers = listOf(
        "ddos-guard",
        "__ddg",
        "check.ddos-guard.net",
        "ddos protection by",
    )

    val genericJsChallengeMarkers = listOf(
        "stormwall",
        "qrator",
        "checking your browser",
        "enable javascript and cookies",
    )

    private val allMarkers = interactiveMarkers + interstitialMarkers + errorMarkers +
        ddosGuardMarkers + genericJsChallengeMarkers

    fun isCloudflareServer(server: String?): Boolean =
        server != null && server.lowercase(Locale.ROOT) in cloudflareServers

    fun isDdosGuardServer(server: String?): Boolean =
        server != null && server.lowercase(Locale.ROOT) in ddosGuardServers

    fun hasDdosGuardMarkers(body: String): Boolean {
        val lower = body.lowercase(Locale.ROOT)
        return ddosGuardMarkers.any { it in lower }
    }

    fun hasGenericJsChallengeMarkers(body: String): Boolean {
        val lower = body.lowercase(Locale.ROOT)
        return genericJsChallengeMarkers.any { it in lower }
    }

    /** `cf-mitigated: challenge` — авторитетный признак managed challenge. */
    fun isManagedChallenge(cfMitigated: String?): Boolean =
        cfMitigated?.trim()?.equals("challenge", ignoreCase = true) == true

    /** Есть ли в теле любой маркер challenge (интерактивный/интерстишал/ошибка). */
    fun hasChallengeMarkers(body: String): Boolean {
        val lower = body.lowercase(Locale.ROOT)
        return allMarkers.any { it in lower }
    }

    /** Есть ли в теле маркер именно интерактивного («человеческого») challenge. */
    fun hasInteractiveMarkers(body: String): Boolean {
        val lower = body.lowercase(Locale.ROOT)
        return interactiveMarkers.any { it in lower }
    }

    /**
     * P7: JS-проба наличия виджета человеческой верификации (Turnstile и т.п.) - общий
     * источник для фонового резолвера и ручного WebView-экрана.
     * Возвращает false для страниц, уже содержащих содержательный текст/статью (где Turnstile
     * может присутствовать лишь как форма для комментариев в подвале).
     */
    val interactiveWidgetProbeJs: String = """
        (function() {
            try {
                var title = (document.title || '').toLowerCase();
                var isChallengeTitle = title.indexOf('just a moment') !== -1 ||
                    title.indexOf('bot verification') !== -1 ||
                    title.indexOf('attention required') !== -1 ||
                    title.indexOf('security verification') !== -1 ||
                    title.indexOf('security check') !== -1 ||
                    title.indexOf('verifying you are human') !== -1 ||
                    title.indexOf('ddos-guard') !== -1 ||
                    title.indexOf('checking your browser') !== -1 ||
                    title.indexOf('проверк') !== -1 ||
                    title.indexOf('один момент') !== -1 ||
                    title.indexOf('подождите') !== -1 ||
                    title.indexOf('секундочку') !== -1 ||
                    title.indexOf('требуется внимание') !== -1 ||
                    title.indexOf('подтвердите, что вы человек') !== -1 ||
                    title.indexOf('un instant') !== -1 ||
                    title.indexOf('einen moment') !== -1 ||
                    title.indexOf('un momento') !== -1 ||
                    title.indexOf('请稍候') !== -1 ||
                    title.indexOf('しばらくお待ちください') !== -1 ||
                    title.indexOf('잠시만 기다려') !== -1;

                var isErrorPage = (location.href || '').indexOf('chrome-error://') === 0 ||
                    title.indexOf('webpage not available') !== -1 ||
                    title.indexOf('веб-страница недоступна') !== -1 ||
                    document.getElementById('main-frame-error') !== null;
                if (isErrorPage) {
                    return false;
                }

                var hasAuthoritativeChallenge =
                    (typeof window._cf_chl_opt !== 'undefined' && window._cf_chl_opt !== null) ||
                    document.querySelector('script[src*="/cdn-cgi/challenge-platform/"]') !== null;

                var textLength = (document.body ? (document.body.innerText || document.body.textContent || '') : '').trim().length;
                var pCount = document.querySelectorAll('p').length;

                // Если страница уже содержит статьи/главы и заголовок не челлендж - это форма комментариев, а не блокирующий Turnstile.
                // Авторитетные сигналы Cloudflare запрещают этот обход.
                if (!isChallengeTitle && !hasAuthoritativeChallenge && (textLength >= 300 || pCount >= 3)) {
                    return false;
                }

                return document.querySelector('.cf-turnstile, [data-sitekey], iframe[src*="challenges.cloudflare.com"]') != null;
            } catch (_) {
                return false;
            }
        })();
    """.trimIndent()

    /**
     * JS-проба наличия маркеров Cloudflare challenge (интерстишал / Turnstile / ошибка)
     * в текущем DOM WebView. Единый источник истины для резолвера и WebView fetch bridge.
     */
    val challengeMarkersProbeJs: String = """
        (function() {
            try {
                var title = (document.title || '').toLowerCase();
                if (title.indexOf('just a moment') !== -1 ||
                    title.indexOf('bot verification') !== -1 ||
                    title.indexOf('attention required') !== -1 ||
                    title.indexOf('security verification') !== -1 ||
                    title.indexOf('security check') !== -1 ||
                    title.indexOf('verifying you are human') !== -1 ||
                    title.indexOf('ddos-guard') !== -1 ||
                    title.indexOf('checking your browser') !== -1 ||
                    title.indexOf('проверк') !== -1 ||
                    title.indexOf('один момент') !== -1 ||
                    title.indexOf('подождите') !== -1 ||
                    title.indexOf('секундочку') !== -1 ||
                    title.indexOf('требуется внимание') !== -1 ||
                    title.indexOf('подтвердите, что вы человек') !== -1 ||
                    title.indexOf('un instant') !== -1 ||
                    title.indexOf('einen moment') !== -1 ||
                    title.indexOf('un momento') !== -1 ||
                    title.indexOf('请稍候') !== -1 ||
                    title.indexOf('しばらくお待ちください') !== -1 ||
                    title.indexOf('잠시만 기다려') !== -1) {
                    return true;
                }
                if ((typeof window._cf_chl_opt !== 'undefined' && window._cf_chl_opt !== null) ||
                    document.querySelector('script[src*="/cdn-cgi/challenge-platform/"], #challenge-running, #challenge-stage, #challenge-form, #cf-please-wait, #turnstile-wrapper, #ddg-l10n-title, .cf-browser-verification') !== null) {
                    return true;
                }
                if ((location.href || '').indexOf('chrome-error://') === 0 ||
                    title.indexOf('webpage not available') !== -1 ||
                    title.indexOf('веб-страница недоступна') !== -1 ||
                    document.getElementById('main-frame-error') !== null) {
                    return true;
                }
                var textLength = (document.body ? (document.body.innerText || document.body.textContent || '') : '').trim().length;
                var pCount = document.querySelectorAll('p').length;
                if (textLength >= 300 || pCount >= 3) {
                    return false;
                }
                var html = document.documentElement ? document.documentElement.outerHTML.slice(0, 8192).toLowerCase() : '';
                var markers = ['cf-turnstile', '_cf_chl_opt', 'cf_chl_opt', '/cdn-cgi/challenge-platform/',
                    'challenge-platform', 'cf-browser-verification', 'cf-challenge-running',
                    'challenge-error-title', 'challenge-error-text', 'just a moment', 'проверк',
                    'один момент', 'подождите', 'секундочку', 'требуется внимание',
                    'подтвердите, что вы человек', 'un instant', 'einen moment', 'un momento',
                    '请稍候', 'しばらくお待ちください', '잠시만 기다려',
                    'ddos-guard', '__ddg', 'check.ddos-guard.net', 'ddos protection by',
                    'checking your browser', 'stormwall', 'qrator', 'enable javascript and cookies'];
                for (var i = 0; i < markers.length; i++) {
                    if (html.indexOf(markers[i]) !== -1) return true;
                }
                return false;
            } catch (_) {
                return true;
            }
        })();
    """.trimIndent()

    /**
     * JS-проба готовности контентной страницы в WebView:
     * - "challenge" если на странице есть активный Cloudflare challenge / Turnstile;
     * - "ready" если документ готов (readyState complete/interactive), body не пустой и нет активного challenge;
     * - "waiting" если документ ещё рендерится/загружается или это ошибка Chromium.
     */
    val pageReadyProbeJs: String = """
        (function() {
            try {
                var title = (document.title || '').toLowerCase();
                var isChallengeTitle = title.indexOf('just a moment') !== -1 ||
                    title.indexOf('bot verification') !== -1 ||
                    title.indexOf('attention required') !== -1 ||
                    title.indexOf('security verification') !== -1 ||
                    title.indexOf('security check') !== -1 ||
                    title.indexOf('verifying you are human') !== -1 ||
                    title.indexOf('ddos-guard') !== -1 ||
                    title.indexOf('checking your browser') !== -1 ||
                    title.indexOf('проверк') !== -1 ||
                    title.indexOf('один момент') !== -1 ||
                    title.indexOf('подождите') !== -1 ||
                    title.indexOf('секундочку') !== -1 ||
                    title.indexOf('требуется внимание') !== -1 ||
                    title.indexOf('подтвердите, что вы человек') !== -1 ||
                    title.indexOf('un instant') !== -1 ||
                    title.indexOf('einen moment') !== -1 ||
                    title.indexOf('un momento') !== -1 ||
                    title.indexOf('请稍候') !== -1 ||
                    title.indexOf('しばらくお待ちください') !== -1 ||
                    title.indexOf('잠시만 기다려') !== -1;

                if (isChallengeTitle) {
                    return 'challenge';
                }

                if ((typeof window._cf_chl_opt !== 'undefined' && window._cf_chl_opt !== null) ||
                    document.querySelector('script[src*="/cdn-cgi/challenge-platform/"], #challenge-running, #challenge-stage, #challenge-form, #cf-please-wait, #turnstile-wrapper, #ddg-l10n-title, .cf-browser-verification') !== null) {
                    return 'challenge';
                }

                if ((location.href || '').indexOf('chrome-error://') === 0 ||
                    title.indexOf('webpage not available') !== -1 ||
                    title.indexOf('веб-страница недоступна') !== -1 ||
                    document.getElementById('main-frame-error') !== null) {
                    return 'waiting';
                }

                var isReady = document.readyState === 'complete' || document.readyState === 'interactive';
                var textLength = (document.body ? (document.body.innerText || document.body.textContent || '') : '').trim().length;
                var pCount = document.querySelectorAll('p').length;

                // Страница со статьёй/главой и параграфами готова, даже если в подвале есть форма с Turnstile
                if (isReady && (textLength >= 300 || pCount >= 3)) {
                    return 'ready';
                }

                // Виджет Turnstile на пустой странице означает активную проверку
                var hasTurnstile = document.querySelector('.cf-turnstile, iframe[src*="challenges.cloudflare.com"]') !== null;
                if (hasTurnstile && textLength < 300 && pCount < 2) {
                    return 'challenge';
                }

                if (isReady && textLength >= 50) {
                    return 'ready';
                }

                return 'waiting';
            } catch (_) {
                return 'waiting';
            }
        })();
    """.trimIndent()

    /**
     * Определяет, является ли [body] активной блокирующей страницей Cloudflare challenge,
     * а не легитимной страницей контента со встроенной формой комментариев (где есть data-sitekey / cf-turnstile).
     */
    fun isBlockingChallengePage(body: String, title: String? = null): Boolean {
        if (body.isBlank()) return false
        val lower = body.lowercase(Locale.ROOT)

        val pageTitle = title?.lowercase(Locale.ROOT) ?: extractTitle(lower)
        if (pageTitle != null && isChallengeTitle(pageTitle)) {
            return true
        }

        val hasActiveChallengeContainer = lower.contains("id=\"challenge-running\"") ||
            lower.contains("id=\"challenge-stage\"") ||
            lower.contains("id=\"challenge-form\"") ||
            lower.contains("id=\"ddg-l10n-title\"") ||
            lower.contains("class=\"cf-browser-verification\"") ||
            lower.contains("id=\"challenge-error-title\"") ||
            lower.contains("id=\"challenge-error-text\"") ||
            lower.contains("_cf_chl_opt") ||
            lower.contains("/cdn-cgi/challenge-platform/") ||
            lower.contains("id=\"cf-please-wait\"") ||
            lower.contains("id=\"turnstile-wrapper\"")
        if (hasActiveChallengeContainer) {
            return true
        }

        // Страница с абзацами текста или объёмным контентом без активного контейнера не является экраном блокировки CF
        val pCount = countParagraphTags(lower)
        val hasSubstantialContent = (lower.length >= 1000 && pCount >= 3) || lower.length >= 8192
        if (hasSubstantialContent && (pageTitle == null || !isChallengeTitle(pageTitle))) {
            return false
        }

        return hasChallengeMarkers(body)
    }

    fun countParagraphTags(html: String): Int {
        var count = 0
        var idx = 0
        while (true) {
            idx = html.indexOf("<p", idx)
            if (idx == -1) break
            val next = html.getOrNull(idx + 2)
            if (next == ' ' || next == '>' || next == '/' || next == '\n' || next == '\r' || next == '\t') {
                count++
            }
            idx += 2
        }
        return count
    }

    private fun extractTitle(lowerHtml: String): String? {
        val start = lowerHtml.indexOf("<title")
        if (start == -1) return null
        val tagEnd = lowerHtml.indexOf('>', start)
        if (tagEnd == -1) return null
        val end = lowerHtml.indexOf("</title>", tagEnd)
        if (end == -1) return null
        return lowerHtml.substring(tagEnd + 1, end).trim()
    }

    fun isChallengeTitle(lowerTitle: String): Boolean {
        return lowerTitle.contains("just a moment") ||
            lowerTitle.contains("bot verification") ||
            lowerTitle.contains("attention required") ||
            lowerTitle.contains("security verification") ||
            lowerTitle.contains("security check") ||
            lowerTitle.contains("проверк") ||
            lowerTitle.contains("verifying you are human") ||
            lowerTitle.contains("ddos-guard") ||
            lowerTitle.contains("checking your browser") ||
            lowerTitle.contains("один момент") ||
            lowerTitle.contains("подождите") ||
            lowerTitle.contains("секундочку") ||
            lowerTitle.contains("требуется внимание") ||
            lowerTitle.contains("подтвердите, что вы человек") ||
            lowerTitle.contains("un instant") ||
            lowerTitle.contains("einen moment") ||
            lowerTitle.contains("un momento") ||
            lowerTitle.contains("请稍候") ||
            lowerTitle.contains("しばらくお待ちください") ||
            lowerTitle.contains("잠시만 기다려")
    }

    private fun looksLikeHtmlOrJs(body: String): Boolean {
        val trimmed = body.trimStart()
        if (trimmed.startsWith("{") || trimmed.startsWith("[")) return false
        val lower = body.lowercase(Locale.ROOT)
        return lower.contains("<html") ||
            lower.contains("<!doctype") ||
            lower.contains("<head") ||
            lower.contains("<body") ||
            lower.contains("<script") ||
            lower.contains("<title")
    }

    private fun isDdosGuardChallenge(code: Int, server: String?, bodyPeek: String): Boolean {
        if (code !in setOf(403, 429, 503)) return false
        val hasMarkers = hasDdosGuardMarkers(bodyPeek)
        if (!isDdosGuardServer(server) && !hasMarkers) return false
        if (hasMarkers) return true
        // DDoS-Guard answers JSON API 403s with a short JSON body; only treat short
        // HTML/JS pages as challenges so legitimate API errors keep flowing to callers.
        return bodyPeek.length < 16_384 && looksLikeHtmlOrJs(bodyPeek)
    }

    private fun isGenericJsChallenge(code: Int, bodyPeek: String): Boolean {
        if (code !in setOf(403, 503)) return false
        return looksLikeHtmlOrJs(bodyPeek) && hasGenericJsChallengeMarkers(bodyPeek)
    }

    /**
     * Classifies which anti-bot provider (if any) produced a response.
     */
    fun detectAntiBotProvider(
        code: Int,
        server: String?,
        cfMitigated: String?,
        bodyPeek: String,
    ): AntiBotProvider {
        if (code in ERROR_CODES &&
            isCloudflareServer(server) &&
            (isManagedChallenge(cfMitigated) || hasChallengeMarkers(bodyPeek))
        ) {
            return AntiBotProvider.CLOUDFLARE
        }
        if (isDdosGuardChallenge(code, server, bodyPeek)) {
            return AntiBotProvider.DDOS_GUARD
        }
        if (isGenericJsChallenge(code, bodyPeek)) {
            return AntiBotProvider.GENERIC_JS
        }
        return AntiBotProvider.NONE
    }

    fun isAntiBotChallengeResponse(
        code: Int,
        server: String?,
        cfMitigated: String?,
        bodyPeek: String,
    ): Boolean = detectAntiBotProvider(code, server, cfMitigated, bodyPeek) != AntiBotProvider.NONE

    /**
     * Полная классификация ответа. `bodyPeek` — первые килобайты тела
     * (маркеры challenge всегда вверху документа).
     */
    fun classify(
        code: Int,
        server: String?,
        cfMitigated: String?,
        bodyPeek: String,
    ): CloudflareChallengeType {
        if (code !in ERROR_CODES || !isCloudflareServer(server)) {
            return CloudflareChallengeType.NONE
        }
        val lower = bodyPeek.lowercase(Locale.ROOT)
        if (interactiveMarkers.any { it in lower }) {
            return CloudflareChallengeType.INTERACTIVE
        }
        if (isManagedChallenge(cfMitigated)) {
            return CloudflareChallengeType.MANAGED
        }
        if (interstitialMarkers.any { it in lower }) {
            return CloudflareChallengeType.INTERSTITIAL
        }
        if (errorMarkers.any { it in lower }) {
            return CloudflareChallengeType.ERROR
        }
        return CloudflareChallengeType.NONE
    }
}

enum class AntiBotProvider {
    NONE,
    CLOUDFLARE,
    DDOS_GUARD,
    GENERIC_JS,
}

enum class CloudflareChallengeType {
    /** Не challenge (обычный ответ либо не-Cloudflare). */
    NONE,

    /** JS-интерстишал «Just a moment…» — проходится автоматически. */
    INTERSTITIAL,

    /** Managed challenge (`cf-mitigated: challenge`) без явного виджета. */
    MANAGED,

    /** Turnstile / интерактивный виджет — требует действия человека. */
    INTERACTIVE,

    /** Страница ошибки challenge. */
    ERROR,
}
