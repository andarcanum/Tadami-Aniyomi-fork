package eu.kanade.presentation.reader.novel

import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.webkit.JavascriptInterface
import android.webkit.WebResourceResponse
import android.webkit.WebView
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.core.content.res.ResourcesCompat
import androidx.webkit.WebViewCompat
import eu.kanade.tachiyomi.data.download.novel.NovelChapterImageStore
import eu.kanade.tachiyomi.ui.reader.novel.NovelSelectedTextAnchor
import eu.kanade.tachiyomi.ui.reader.novel.NovelSelectedTextRenderer
import eu.kanade.tachiyomi.ui.reader.novel.NovelSelectedTextSelection
import eu.kanade.tachiyomi.ui.reader.novel.parseNovelSelectionAnchor
import eu.kanade.tachiyomi.ui.reader.novel.setting.NovelReaderAppearanceMode
import eu.kanade.tachiyomi.ui.reader.novel.setting.NovelReaderBackgroundSource
import eu.kanade.tachiyomi.ui.reader.novel.setting.NovelReaderBackgroundTexture
import kotlinx.serialization.json.JsonPrimitive
import org.json.JSONObject
import org.jsoup.Jsoup
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.io.File
import java.net.URLConnection
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import android.graphics.Color as AndroidColor
import eu.kanade.tachiyomi.ui.reader.novel.setting.TextAlign as ReaderTextAlign

internal const val WEB_READER_STYLE_ELEMENT_ID = "__an_reader_style__"
internal const val WEB_READER_CUSTOM_STYLE_ELEMENT_ID = "tadami-custom-css"
internal const val WEB_READER_BOOTSTRAP_STYLE_ELEMENT_ID = "__an_reader_bootstrap_style__"
internal const val WEB_READER_SELECTION_SCRIPT_ELEMENT_ID = "__an-reader-selection__"
internal const val WEB_READER_SELECTION_BRIDGE_NAME = "__an_reader_selection_bridge__"
internal const val FORCED_PARAGRAPH_FIRST_LINE_INDENT_EM = 2f
internal const val WEB_READER_CASCADE_LAYER_PLUGIN = "an-plugin"
internal const val WEB_READER_CASCADE_LAYER_READER = "an-reader"
private const val MIN_CHROMIUM_VERSION_FOR_CASCADE_LAYERS = 99
private const val EARLY_WEBVIEW_REVEAL_IMAGE_THRESHOLD = 6

private val webViewHtmlImageTagRegex = Regex("<img\\b", RegexOption.IGNORE_CASE)
private val hexNovelsPluginImageUrlRegex = Regex("""(?:novelimg|heximg)://hexnovels\b""", RegexOption.IGNORE_CASE)
private val cssImportantRegex = Regex("""\s*!important\b""", RegexOption.IGNORE_CASE)
private val htmlStyleTagRegex = Regex("""(<style\b[^>]*>)([\s\S]*?)(</style\s*>)""", RegexOption.IGNORE_CASE)
internal val novelWordRegex = Regex("""[\p{L}\p{N}']+""")

internal fun shouldUseCascadeLayersForWebViewVersion(versionName: String?): Boolean {
    if (versionName.isNullOrBlank()) return true
    val major = versionName.substringBefore('.').toIntOrNull() ?: return true
    return major >= MIN_CHROMIUM_VERSION_FOR_CASCADE_LAYERS
}

internal fun resolveUseCascadeLayers(context: Context): Boolean = runCatching {
    val pkg = WebViewCompat.getCurrentWebViewPackage(context)
    shouldUseCascadeLayersForWebViewVersion(pkg?.versionName)
}.getOrDefault(true)

internal fun sanitizePluginHtmlForDisabledJs(rawHtml: String): String {
    if (rawHtml.isBlank()) return rawHtml
    val document = Jsoup.parse(rawHtml)
    document.outputSettings().prettyPrint(false)
    document.select("script").remove()
    val urlAttributes = listOf("href", "src", "action", "xlink:href", "formaction", "data")
    for (element in document.allElements) {
        if (element.tagName().equals("iframe", ignoreCase = true)) {
            element.removeAttr("srcdoc")
        }
        val attrsToRemove = mutableListOf<String>()
        for (attr in element.attributes()) {
            val key = attr.key.lowercase(Locale.ROOT)
            if (key.startsWith("on")) {
                attrsToRemove.add(attr.key)
            }
        }
        for (key in attrsToRemove) {
            element.removeAttr(key)
        }
        for (urlAttr in urlAttributes) {
            if (element.hasAttr(urlAttr)) {
                val value = element.attr(urlAttr).trim()
                val normalized = value.replace(Regex("[\\s\\u0000-\\u001F]+"), "").lowercase(Locale.ROOT)
                if (normalized.startsWith("javascript:") || normalized.startsWith("vbscript:")) {
                    element.removeAttr(urlAttr)
                }
            }
        }
    }
    return document.outerHtml()
}

internal fun isolatePluginStylesInCascadeLayer(
    rawHtml: String,
    useCascadeLayers: Boolean,
): String {
    if (rawHtml.isBlank()) return rawHtml
    return htmlStyleTagRegex.replace(rawHtml) { match ->
        val openTag = match.groupValues[1]
        val content = match.groupValues[2]
        val closeTag = match.groupValues[3]
        if (content.contains("@layer", ignoreCase = true)) {
            match.value
        } else {
            val cleaned = content.replace(cssImportantRegex, "")
            if (useCascadeLayers) {
                "$openTag@layer $WEB_READER_CASCADE_LAYER_PLUGIN {\n$cleaned\n}$closeTag"
            } else {
                "$openTag$cleaned$closeTag"
            }
        }
    }
}

internal fun buildCustomJsRunnerScript(
    customJs: String,
    mode: String,
    bridgeName: String,
    sectionIndex: Int = -1,
    chapterId: Long = -1L,
): String {
    val quotedCode = JsonPrimitive(customJs).toString()
    val quotedMode = JsonPrimitive(mode).toString()
    return """
        (function() {
            const bridge = window['$bridgeName'];
            const ctx = { mode: $quotedMode, section: $sectionIndex, chapterId: $chapterId, element: document.body };
            window.tadami = ctx;
            try {
                const fn = new Function('tadami', $quotedCode);
                fn(ctx);
                if (bridge && typeof bridge.onCustomJsStatus === 'function') {
                    bridge.onCustomJsStatus(true, '');
                }
            } catch (e) {
                const msg = String((e && (e.stack || e.message)) || e);
                if (bridge && typeof bridge.onCustomJsStatus === 'function') {
                    bridge.onCustomJsStatus(false, msg);
                }
                console.error('tadami-custom-js-error: ' + msg);
            }
        })();
    """.trimIndent()
}

internal fun buildInitialWebReaderHtml(
    rawHtml: String,
    readerCss: String,
    hideUntilReveal: Boolean = true,
    customCss: String = "",
    isDarkTheme: Boolean = false,
    mode: String = "chapter",
    useCascadeLayers: Boolean = true,
    sanitizePluginJs: Boolean = false,
): String {
    val sanitizedHtml = if (sanitizePluginJs) {
        sanitizePluginHtmlForDisabledJs(rawHtml)
    } else {
        rawHtml
    }
    val preparedHtml = isolatePluginStylesInCascadeLayer(
        rawHtml = sanitizedHtml,
        useCascadeLayers = useCascadeLayers,
    )
    val htmlWithAttrs = ensureWebReaderRootAttributes(
        rawHtml = preparedHtml,
        mode = mode,
        theme = if (isDarkTheme) "dark" else "light",
    )
    val injection = buildString {
        if (useCascadeLayers) {
            append("<style id=\"__an_reader_layers__\">@layer ")
            append(WEB_READER_CASCADE_LAYER_PLUGIN)
            append(", ")
            append(WEB_READER_CASCADE_LAYER_READER)
            append(";</style>")
        }
        append("<style id=\"")
        append(WEB_READER_STYLE_ELEMENT_ID)
        append("\">")
        append(escapeCssForInlineStyleTag(readerCss))
        append("</style>")
        if (hideUntilReveal) {
            append("<style id=\"")
            append(WEB_READER_BOOTSTRAP_STYLE_ELEMENT_ID)
            append("\">")
            append(buildWebReaderBootstrapCss())
            append("</style>")
        }
        append("<style id=\"")
        append(WEB_READER_CUSTOM_STYLE_ELEMENT_ID)
        append("\">")
        append(escapeCssForInlineStyleTag(customCss))
        append("</style>")
        append("<script id=\"")
        append(WEB_READER_SELECTION_SCRIPT_ELEMENT_ID)
        append("\">")
        append(buildWebReaderSelectionJavascript())
        append("</script>")
        // Highlight tap reporting: the listener resolves the bridge lazily on every click,
        // so binding here before the interface is registered is safe.
        append("<script>")
        append(buildNovelHighlightClickJs(WEB_READER_SELECTION_BRIDGE_NAME))
        append("</script>")
    }
    return injectHtmlFragmentIntoHead(htmlWithAttrs, injection)
}

internal fun ensureWebReaderRootAttributes(
    rawHtml: String,
    mode: String,
    theme: String,
): String {
    val htmlOpenRegex = Regex("<html\\b([^>]*)>", RegexOption.IGNORE_CASE)
    val bodyOpenRegex = Regex("<body\\b([^>]*)>", RegexOption.IGNORE_CASE)

    var result = rawHtml
    val htmlMatch = htmlOpenRegex.find(result)
    if (htmlMatch != null) {
        var attrs = htmlMatch.groupValues[1]
        if (!attrs.contains("data-tadami-mode", ignoreCase = true)) {
            attrs += " data-tadami-mode=\"$mode\""
        }
        if (!attrs.contains("data-tadami-theme", ignoreCase = true)) {
            attrs += " data-tadami-theme=\"$theme\""
        }
        result = result.replaceRange(htmlMatch.range, "<html$attrs>")
    } else {
        result = "<html data-tadami-mode=\"$mode\" data-tadami-theme=\"$theme\">$result</html>"
    }

    val bodyMatch = bodyOpenRegex.find(result)
    if (bodyMatch != null) {
        val attrs = bodyMatch.groupValues[1]
        val classRegex = Regex("""\bclass\s*=\s*(["'])(.*?)\1""", RegexOption.IGNORE_CASE)
        val classMatch = classRegex.find(attrs)
        val updatedAttrs = if (classMatch != null) {
            val quote = classMatch.groupValues[1]
            val classes = classMatch.groupValues[2]
            if (classes.split(Regex("\\s+")).contains("tadami-reader-content")) {
                attrs
            } else {
                val merged = "$classes tadami-reader-content".trim()
                attrs.replaceRange(classMatch.range, "class=$quote$merged$quote")
            }
        } else {
            "$attrs class=\"tadami-reader-content\""
        }
        result = result.replaceRange(bodyMatch.range, "<body$updatedAttrs>")
    }
    return result
}

internal fun escapeCssForInlineStyleTag(css: String): String {
    return css.replace("</style", "<\\\\/style", ignoreCase = true)
}

private fun buildWebReaderBootstrapCss(): String {
    return "html, body { visibility: hidden !important; }"
}

internal fun buildWebReaderSelectionJavascript(
    bridgeName: String = WEB_READER_SELECTION_BRIDGE_NAME,
): String {
    return """
        (function() {
            const bridge = window['$bridgeName'];
            if (!bridge) return;
            let lastPayload = '';

            const clearSelection = () => {
                if (!lastPayload) return;
                lastPayload = '';
                bridge.onSelectionCleared();
            };

            const publishSelection = () => {
                const selection = window.getSelection ? window.getSelection() : null;
                if (!selection || selection.rangeCount === 0) {
                    clearSelection();
                    return;
                }

                const text = selection.toString();
                if (!text || !text.trim()) {
                    clearSelection();
                    return;
                }

                const range = selection.getRangeAt(0);
                const rect = range.getBoundingClientRect();
                if (!rect) {
                    clearSelection();
                    return;
                }

                let domId = null;
                let charStart = -1;
                let charEnd = -1;
                try {
                    let el = range.startContainer;
                    if (el.nodeType !== Node.ELEMENT_NODE) el = el.parentElement;
                    while (el && !el.hasAttribute('data-an-b')) el = el.parentElement;
                    if (el) {
                        let endEl = range.endContainer;
                        if (endEl.nodeType !== Node.ELEMENT_NODE) endEl = endEl.parentElement;
                        while (endEl && endEl !== el && !endEl.hasAttribute('data-an-b')) endEl = endEl.parentElement;
                        // Only single-block selections get a persistent anchor.
                        if (endEl === el) {
                            const pre = range.cloneRange();
                            pre.selectNodeContents(el);
                            pre.setEnd(range.startContainer, range.startOffset);
                            charStart = pre.toString().length;
                            charEnd = charStart + range.toString().length;
                            domId = el.getAttribute('data-an-b');
                        }
                    }
                } catch (e) {}

                const viewport = window.visualViewport;
                const viewportLeft = viewport ? viewport.offsetLeft : 0;
                const viewportTop = viewport ? viewport.offsetTop : 0;
                const payload = JSON.stringify({
                    text: text,
                    left: rect.left - viewportLeft,
                    top: rect.top - viewportTop,
                    right: rect.right - viewportLeft,
                    bottom: rect.bottom - viewportTop,
                    viewportWidth: viewport ? viewport.width : window.innerWidth,
                    domId: domId,
                    charStart: charStart,
                    charEnd: charEnd,
                });
                if (payload === lastPayload) return;
                lastPayload = payload;
                bridge.onSelectionChanged(payload);
            };

            const schedulePublish = () => {
                if (window.requestAnimationFrame) {
                    window.requestAnimationFrame(publishSelection);
                } else {
                    setTimeout(publishSelection, 0);
                }
            };

            document.addEventListener('selectionchange', schedulePublish, true);
            document.addEventListener('pointerup', schedulePublish, true);
            document.addEventListener('mouseup', schedulePublish, true);
            document.addEventListener('keyup', schedulePublish, true);
            document.addEventListener('touchend', schedulePublish, true);
        })();
    """.trimIndent()
}

internal fun WebView.syncTtsApproximatePosition(
    snippet: String,
    progressPercent: Int,
    onComplete: ((String?) -> Unit)? = null,
) {
    evaluateJavascript(
        buildWebReaderTtsSyncJavascript(
            snippet = snippet,
            progressPercent = progressPercent,
        ),
        onComplete,
    )
}

internal class NovelReaderSelectionBridge(
    private val view: WebView,
    private val selectionSessionIdProvider: () -> Long,
    private val onSelectedTextSelectionChanged: (NovelSelectedTextSelection?) -> Unit,
    private val onHighlightClicked: (Long) -> Unit = {},
    private val onCustomJsStatusCallback: (Boolean, String?) -> Unit = { _, _ -> },
) {
    @JavascriptInterface
    fun onSelectionChanged(payloadJson: String) {
        val payload = runCatching { JSONObject(payloadJson) }.getOrNull() ?: run {
            onSelectionCleared()
            return
        }
        val selectedText = payload.optString("text").orEmpty()
        view.post {
            // JavascriptInterface calls arrive off-main: geometry and session state are UI work.
            val selection = if (selectedText.isBlank()) {
                null
            } else {
                val locationOnScreen = IntArray(2)
                view.getLocationOnScreen(locationOnScreen)
                val cssScale = resolveNovelWebSelectionScale(
                    viewWidthPx = view.width,
                    viewportWidthCss = payload.optDouble("viewportWidth"),
                    fallbackDensity = view.resources.displayMetrics.density,
                )
                fun coordinate(name: String, origin: Int): Int {
                    val css = payload.optDouble(name).takeIf { it.isFinite() } ?: 0.0
                    return origin + (css * cssScale).roundToInt()
                }
                NovelSelectedTextSelection(
                    sessionId = selectionSessionIdProvider(),
                    renderer = NovelSelectedTextRenderer.WEBVIEW,
                    text = selectedText,
                    anchor = NovelSelectedTextAnchor(
                        leftPx = coordinate("left", locationOnScreen[0]),
                        topPx = coordinate("top", locationOnScreen[1]),
                        rightPx = coordinate("right", locationOnScreen[0]),
                        bottomPx = coordinate("bottom", locationOnScreen[1]),
                    ),
                    selectionAnchor = parseNovelSelectionAnchor(
                        domId = payload.optString("domId").takeIf { it.isNotBlank() },
                        charStart = payload.optInt("charStart", -1),
                        charEndExclusive = payload.optInt("charEnd", -1),
                    ),
                )
            }
            if (view is NovelReaderWebView) {
                view.localSelection = selection
                if (selection == null) {
                    if (!view.isExecutingAction) {
                        onSelectedTextSelectionChanged(null)
                    }
                    view.isExecutingAction = false
                } else {
                    view.isExecutingAction = false
                }
            } else {
                onSelectedTextSelectionChanged(selection)
            }
        }
    }

    @JavascriptInterface
    fun onSelectionCleared() {
        view.post {
            if (view is NovelReaderWebView) {
                view.localSelection = null
                if (!view.isExecutingAction) {
                    onSelectedTextSelectionChanged(null)
                }
                view.isExecutingAction = false
            } else {
                onSelectedTextSelectionChanged(null)
            }
        }
    }

    @JavascriptInterface
    fun onHighlightClicked(idJson: String) {
        val id = idJson.toLongOrNull() ?: return
        view.post { onHighlightClicked(id) }
    }

    @JavascriptInterface
    fun onCustomJsStatus(ok: Boolean, errorMessage: String?) {
        val cleaned = errorMessage?.takeIf { !ok && it.isNotBlank() }
        view.post { onCustomJsStatusCallback(ok, cleaned) }
    }
}

internal fun WebView.registerWebReaderSelectionBridge(
    selectionSessionIdProvider: () -> Long,
    onSelectedTextSelectionChanged: (NovelSelectedTextSelection?) -> Unit,
    onHighlightClicked: (Long) -> Unit = {},
    onCustomJsStatus: (Boolean, String?) -> Unit = { _, _ -> },
) {
    if (this is NovelReaderWebView) {
        this.onSelectedTextSelectionChanged = onSelectedTextSelectionChanged
    }
    runCatching {
        removeJavascriptInterface(WEB_READER_SELECTION_BRIDGE_NAME)
    }
    addJavascriptInterface(
        NovelReaderSelectionBridge(
            view = this,
            selectionSessionIdProvider = selectionSessionIdProvider,
            onSelectedTextSelectionChanged = onSelectedTextSelectionChanged,
            onHighlightClicked = onHighlightClicked,
            onCustomJsStatusCallback = onCustomJsStatus,
        ),
        WEB_READER_SELECTION_BRIDGE_NAME,
    )
}

internal fun shouldUseEarlyWebViewReveal(rawHtml: String): Boolean {
    if (rawHtml.isBlank()) return false
    if (hexNovelsPluginImageUrlRegex.containsMatchIn(rawHtml)) return true

    val imageCount = webViewHtmlImageTagRegex
        .findAll(rawHtml)
        .take(EARLY_WEBVIEW_REVEAL_IMAGE_THRESHOLD)
        .count()
    return imageCount >= EARLY_WEBVIEW_REVEAL_IMAGE_THRESHOLD
}

internal fun shouldEnableJavaScriptInReaderWebView(
    pluginRequestsJavaScript: Boolean,
    bookModeEnabled: Boolean = false,
): Boolean {
    return pluginRequestsJavaScript || bookModeEnabled
}

@Suppress("DEPRECATION")
internal fun WebView.resolveWebViewContentHeightPx(): Int {
    val childHeight = getChildAt(0)?.height ?: 0
    val scaledContentHeight = (contentHeight * scale).roundToInt()
    return maxOf(childHeight, scaledContentHeight)
}

internal fun WebView.resolveCurrentWebViewProgressPercent(
    scrollYOverride: Int? = null,
): Int {
    val contentHeight = resolveWebViewContentHeightPx()
    val totalScrollable = resolveWebViewTotalScrollablePx(
        contentHeightPx = contentHeight,
        viewHeightPx = height,
    )
    return resolveWebViewScrollProgressPercent(
        scrollY = scrollYOverride ?: scrollY,
        totalScrollable = totalScrollable,
    )
}

private val novelReaderScrollRestoreRequests = java.util.WeakHashMap<WebView, Any>()

private const val NOVEL_READER_SCROLL_RESTORE_TIMEOUT_MS = 2_000L

/** Invalidates any in-flight restore so its retries and completion cannot outlive this document. */
internal fun WebView.cancelReaderScrollRestore() {
    novelReaderScrollRestoreRequests.remove(this)
    evaluateJavascript(
        """
        (function() {
            const reflow = document.__anReaderCssReflow;
            if (reflow) reflow.release();
        })();
        """.trimIndent(),
        null,
    )
}

internal fun WebView.restoreWebViewScroll(
    progressPercent: Int,
    maxAttempts: Int = 14,
    onComplete: ((restored: Boolean) -> Unit)? = null,
) {
    val request = Any()
    novelReaderScrollRestoreRequests[this] = request
    val documentToken = SystemClock.elapsedRealtimeNanos().toString()
    val deadlineUptimeMs = SystemClock.uptimeMillis() + NOVEL_READER_SCROLL_RESTORE_TIMEOUT_MS
    var finished = false
    var previousHeight = -1
    var stableSamples = 0
    fun isCurrent(): Boolean = novelReaderScrollRestoreRequests[this] === request
    fun finish(restored: Boolean) {
        if (finished || !isCurrent()) return
        finished = true
        novelReaderScrollRestoreRequests.remove(this)
        onComplete?.invoke(restored)
    }
    fun applyRestoredScroll(attempt: Int, scheduleNext: () -> Unit) {
        val totalScrollable = resolveWebViewTotalScrollablePx(
            contentHeightPx = resolveWebViewContentHeightPx(),
            viewHeightPx = height,
        )
        stableSamples = if (totalScrollable == previousHeight && height > 0) stableSamples + 1 else 0
        previousHeight = totalScrollable
        if ((height <= 0 || stableSamples < 2) && attempt < maxAttempts.coerceAtLeast(0)) {
            scheduleNext()
            return
        }
        val targetY = ((progressPercent.coerceIn(0, 100) / 100f) * totalScrollable).roundToInt()
        // Restoring zero must actively return a reused WebView to the top.
        scrollTo(0, targetY.coerceIn(0, totalScrollable.coerceAtLeast(0)))
        finish(height > 0 && (progressPercent <= 0 || totalScrollable > 0))
    }
    fun attemptRestoreNative(attempt: Int) {
        if (!isCurrent() || finished) return
        if (SystemClock.uptimeMillis() >= deadlineUptimeMs) {
            finish(false)
            return
        }
        applyRestoredScroll(attempt) {
            postDelayed({ attemptRestoreNative(attempt + 1) }, 42L)
        }
    }
    fun attemptRestore(attempt: Int) {
        if (!isCurrent() || finished) return
        // The height can stay unstable forever on a still-loading page; the deadline guarantees
        // the reveal callback runs instead of leaving the document hidden.
        if (SystemClock.uptimeMillis() >= deadlineUptimeMs) {
            finish(false)
            return
        }
        evaluateJavascript(
            "document.documentElement && document.documentElement.getAttribute('data-an-reader-restore-id')",
        ) { rawToken ->
            if (!isCurrent() || finished) return@evaluateJavascript
            // A replacement document has a different root even when its base URL is identical.
            if (rawToken != JSONObject.quote(documentToken)) {
                // Do not run a stale completion callback against the replacement chapter.
                finished = true
                novelReaderScrollRestoreRequests.remove(this)
                return@evaluateJavascript
            }
            applyRestoredScroll(attempt) {
                postDelayed({ attemptRestore(attempt + 1) }, 42L)
            }
        }
    }
    postDelayed({ finish(false) }, NOVEL_READER_SCROLL_RESTORE_TIMEOUT_MS)
    if (!settings.javaScriptEnabled) {
        // When JavaScript is disabled, evaluateJavascript returns "null" without running scripts.
        // Fall back to native content-height polling so scroll position still restores cleanly.
        post { attemptRestoreNative(0) }
        return
    }
    evaluateJavascript(
        """
        (function() {
            const root = document.documentElement;
            if (!root) return null;
            root.setAttribute('data-an-reader-restore-id', '$documentToken');
            return '$documentToken';
        })();
        """.trimIndent(),
    ) { rawToken ->
        if (!isCurrent()) return@evaluateJavascript
        if (rawToken == JSONObject.quote(documentToken)) {
            post { attemptRestore(0) }
        } else {
            finish(false)
        }
    }
}

internal fun WebView.revealReaderDocumentAndWebView(hideUntilReveal: Boolean = true) {
    if (!hideUntilReveal) {
        animate().cancel()
        alpha = 1f
        return
    }
    evaluateJavascript(
        """
        (function() {
            const bootstrapStyle = document.getElementById('__an_reader_bootstrap_style__');
            if (bootstrapStyle) {
                bootstrapStyle.remove();
            }
        })();
        """.trimIndent(),
        { _ ->
            val reveal = {
                animate().cancel()
                if (alpha >= 1f) {
                    alpha = 1f
                } else {
                    animate()
                        .alpha(1f)
                        .setDuration(120L)
                        .start()
                }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                postVisualStateCallback(
                    SystemClock.uptimeMillis(),
                    object : WebView.VisualStateCallback() {
                        override fun onComplete(requestId: Long) {
                            post(reveal)
                        }
                    },
                )
            } else {
                post(reveal)
            }
        },
    )
}

internal fun WebView.applyReaderCss(
    fontFaceCss: String,
    paddingTop: Int,
    paddingBottom: Int,
    paddingHorizontal: Int,
    fontSizePx: Float,
    lineHeightMultiplier: Float,
    paragraphSpacingPx: Int,
    textAlignCss: String?,
    firstLineIndentCss: String?,
    textColorHex: String,
    backgroundHex: String,
    appearanceMode: NovelReaderAppearanceMode,
    backgroundTexture: NovelReaderBackgroundTexture,
    oledEdgeGradient: Boolean,
    backgroundImageUrl: String?,
    fontFamilyName: String?,
    customCss: String,
    textShadowCss: String?,
    forceBoldText: Boolean,
    forceItalicText: Boolean,
    bionicReadingEnabled: Boolean,
    preserveScrollFraction: Boolean = false,
    isDarkTheme: Boolean = false,
    mode: String = "chapter",
    useCascadeLayers: Boolean = resolveUseCascadeLayers(context),
    runBionicReading: Boolean = true,
) {
    val css = buildWebReaderCssText(
        fontFaceCss = fontFaceCss,
        paddingTop = paddingTop,
        paddingBottom = paddingBottom,
        paddingHorizontal = paddingHorizontal,
        fontSizePx = fontSizePx,
        lineHeightMultiplier = lineHeightMultiplier,
        paragraphSpacingPx = paragraphSpacingPx,
        textAlignCss = textAlignCss,
        firstLineIndentCss = firstLineIndentCss,
        textColorHex = textColorHex,
        backgroundHex = backgroundHex,
        appearanceMode = appearanceMode,
        backgroundTexture = backgroundTexture,
        oledEdgeGradient = oledEdgeGradient,
        backgroundImageUrl = backgroundImageUrl,
        fontFamilyName = fontFamilyName,
        customCss = "",
        textShadowCss = textShadowCss,
        forceBoldText = forceBoldText,
        forceItalicText = forceItalicText,
        useCascadeLayers = useCascadeLayers,
    )
    val quotedCss = JSONObject.quote(css)
    val quotedCustomCss = JSONObject.quote(customCss)
    val quotedMode = JSONObject.quote(mode)
    val quotedTheme = JSONObject.quote(if (isDarkTheme) "dark" else "light")
    val preserveScrollFlag = if (preserveScrollFraction) "true" else "false"
    evaluateJavascript(
        """
        (function() {
            const docEl = document.documentElement;
            const previousReflow = document.__anReaderCssReflow;
            const activeFraction = previousReflow && previousReflow.isCurrent()
                ? previousReflow.fraction
                : null;
            if (previousReflow) previousReflow.release();
            const prevTotalScrollable = ($preserveScrollFlag && docEl)
                ? Math.max(0, docEl.scrollHeight - window.innerHeight)
                : 0;
            // An overlapping CSS update must not recapture a resize-clamped position.
            const preservedFraction = !$preserveScrollFlag ? null : activeFraction !== null
                ? activeFraction
                : prevTotalScrollable > 0
                    ? Math.min(1, Math.max(0, window.scrollY / prevTotalScrollable))
                    : null;
            if (docEl) {
                docEl.setAttribute('data-tadami-mode', $quotedMode);
                docEl.setAttribute('data-tadami-theme', $quotedTheme);
            }
            const styleId = '$WEB_READER_STYLE_ELEMENT_ID';
            let style = document.getElementById(styleId);
            if (!style) {
                style = document.createElement('style');
                style.id = styleId;
                document.head.appendChild(style);
            }
            style.textContent = $quotedCss;

            const customStyleId = '$WEB_READER_CUSTOM_STYLE_ELEMENT_ID';
            let customStyle = document.getElementById(customStyleId);
            if (!customStyle) {
                customStyle = document.createElement('style');
                customStyle.id = customStyleId;
                document.head.appendChild(customStyle);
            } else if (document.head.lastElementChild !== customStyle) {
                document.head.appendChild(customStyle);
            }
            customStyle.textContent = $quotedCustomCss;

            const emptyBlockTags = new Set(['p', 'div', 'article', 'section', 'li', 'blockquote', 'pre']);
            const invisibleSpaceRegex = /[\u00A0\u1680\u2000-\u200A\u202F\u205F\u3000]/g;
            const mediaContentSelector = 'img,svg,video,canvas,iframe,picture,hr';
            const hostileStyles = ['color', 'background', 'background-color', 'font-family', 'line-height', 'text-align', 'text-indent'];
            const root = document.body;
            if (!root) return;
            root.classList.add('tadami-reader-content');
            const nodes = root.querySelectorAll('*');
            for (const node of nodes) {
                if (!(node instanceof HTMLElement)) continue;
                if (node.getAttribute('data-an-sanitized') === '1') continue;
                node.setAttribute('data-an-sanitized', '1');
                if (node.classList.contains('an-hl') || node.hasAttribute('data-an-tts-highlight')) {
                    continue;
                }
                const tag = node.tagName.toLowerCase();
                if (
                    tag === 'img' || tag === 'svg' || tag === 'video' ||
                    tag === 'canvas' || tag === 'iframe' || tag === 'source' || tag === 'picture'
                ) {
                    continue;
                }
                node.removeAttribute('align');
                node.removeAttribute('bgcolor');
                node.removeAttribute('color');
                if (emptyBlockTags.has(tag)) {
                    const normalizedText = (node.textContent || '')
                        .replace(invisibleSpaceRegex, ' ')
                        .trim();
                    const hasMediaContent = node.querySelector(mediaContentSelector) !== null;
                    if (!hasMediaContent && normalizedText.length === 0) {
                        node.style.setProperty('display', 'none', 'important');
                        node.style.setProperty('margin', '0', 'important');
                        node.style.setProperty('padding', '0', 'important');
                        continue;
                    }
                }
                for (const prop of hostileStyles) {
                    node.style.removeProperty(prop);
                }
            }
            if (preservedFraction !== null && docEl) {
                let frameId = null;
                let expectedScrollY = window.scrollY;
                let expectedTotalScrollable = Math.max(0, docEl.scrollHeight - window.innerHeight);
                const inputEvents = ['pointerdown', 'touchstart', 'wheel', 'keydown'];
                const isCurrent = function() {
                    if (document.documentElement !== docEl || document.body !== root ||
                        document.__anReaderCssReflow !== reflow) return false;
                    const nextTotal = Math.max(0, docEl.scrollHeight - window.innerHeight);
                    const currentY = window.scrollY;
                    // Own scroll events arrive asynchronously and may coalesce with a
                    // resize clamp or the native rotation restore. Neither is navigation.
                    const followsReflow = currentY === expectedScrollY ||
                        currentY === Math.round(preservedFraction * nextTotal) ||
                        (nextTotal !== expectedTotalScrollable && currentY === Math.min(expectedScrollY, nextTotal));
                    if (!followsReflow) return false;
                    // Remember accepted geometry for a rapid resize back, but keep the
                    // original fraction until this request settles or navigation cancels it.
                    expectedScrollY = currentY;
                    expectedTotalScrollable = nextTotal;
                    return true;
                };
                const release = function() {
                    if (document.__anReaderCssReflow === reflow) document.__anReaderCssReflow = null;
                    if (frameId !== null) window.cancelAnimationFrame(frameId);
                    frameId = null;
                    window.removeEventListener('scroll', onViewportChanged, true);
                    window.removeEventListener('resize', onViewportChanged, true);
                    window.removeEventListener('pagehide', release, true);
                    for (const event of inputEvents) window.removeEventListener(event, release, true);
                };
                const onViewportChanged = function() {
                    if (!isCurrent()) release();
                };
                const reflow = { fraction: preservedFraction, isCurrent: isCurrent, release: release };
                document.__anReaderCssReflow = reflow;
                // These passive guards live only for this bounded two-frame request.
                window.addEventListener('scroll', onViewportChanged, { passive: true, capture: true });
                window.addEventListener('resize', onViewportChanged, { passive: true, capture: true });
                window.addEventListener('pagehide', release, true);
                for (const event of inputEvents) {
                    window.addEventListener(event, release, { passive: true, capture: true });
                }
                const applyPreservedScroll = function() {
                    if (!isCurrent()) {
                        release();
                        return;
                    }
                    const nextTotalScrollable = Math.max(0, docEl.scrollHeight - window.innerHeight);
                    window.scrollTo(0, Math.round(preservedFraction * nextTotalScrollable));
                    expectedScrollY = window.scrollY;
                    expectedTotalScrollable = nextTotalScrollable;
                };
                applyPreservedScroll();
                frameId = window.requestAnimationFrame(function() {
                    frameId = null;
                    if (!isCurrent()) {
                        release();
                        return;
                    }
                    frameId = window.requestAnimationFrame(function() {
                        frameId = null;
                        applyPreservedScroll();
                        release();
                    });
                });
            }
        })();
        """.trimIndent(),
        null,
    )
    if (runBionicReading) {
        val bionicJavascript = buildWebReaderBionicJavascript(bionicReadingEnabled)
        evaluateJavascript(
            if (bionicJavascript.isBlank()) buildWebReaderBionicResetJavascript() else bionicJavascript,
            null,
        )
    }
}

private fun injectHtmlFragmentIntoHead(
    rawHtml: String,
    fragment: String,
): String {
    val headCloseRegex = Regex("</head>", RegexOption.IGNORE_CASE)
    val headCloseMatch = headCloseRegex.find(rawHtml)
    if (headCloseMatch != null) {
        return rawHtml.replaceRange(headCloseMatch.range, fragment + headCloseMatch.value)
    }

    val bodyOpenRegex = Regex("<body[^>]*>", RegexOption.IGNORE_CASE)
    val bodyOpenMatch = bodyOpenRegex.find(rawHtml)
    if (bodyOpenMatch != null) {
        val insertIndex = bodyOpenMatch.range.last + 1
        return rawHtml.substring(0, insertIndex) + fragment + rawHtml.substring(insertIndex)
    }

    return fragment + rawHtml
}

internal fun buildWebReaderCssText(
    fontFaceCss: String,
    paddingTop: Int,
    paddingBottom: Int,
    paddingHorizontal: Int,
    fontSizePx: Float,
    lineHeightMultiplier: Float,
    paragraphSpacingPx: Int,
    textAlignCss: String?,
    firstLineIndentCss: String?,
    textColorHex: String,
    backgroundHex: String,
    appearanceMode: NovelReaderAppearanceMode,
    backgroundTexture: NovelReaderBackgroundTexture,
    oledEdgeGradient: Boolean,
    backgroundImageUrl: String?,
    fontFamilyName: String?,
    customCss: String,
    textShadowCss: String?,
    forceBoldText: Boolean,
    forceItalicText: Boolean,
    winterNovelLampEnabled: Boolean = resolveWinterNovelLampEnabled(),
    isEInkMode: Boolean = resolveWebReaderEInkEnabled(),
    useCascadeLayers: Boolean = true,
): String {
    val escapedFontFamily = fontFamilyName
        ?.replace("\\", "\\\\")
        ?.replace("'", "\\'")
    val fontVariable = escapedFontFamily?.let { "'$it', sans-serif" }.orEmpty()
    val resolvedParagraphSpacingPx = paragraphSpacingPx.coerceIn(0, 32)

    // customCss is intentionally omitted here; user CSS is emitted exclusively in <style id="tadami-custom-css">.
    @Suppress("UNUSED_VARIABLE")
    val ignoredCustomCss = customCss

    val rules = buildString {
        append(":root {\n")
        append("  --an-reader-bg: $backgroundHex;\n")
        append("  --an-reader-fg: $textColorHex;\n")
        append("  --tadami-bg: var(--an-reader-bg);\n")
        append("  --tadami-fg: var(--an-reader-fg);\n")
        if (!textAlignCss.isNullOrBlank()) {
            append("  --an-reader-align: $textAlignCss;\n")
        }
        if (!firstLineIndentCss.isNullOrBlank()) {
            append("  --an-reader-first-line-indent: $firstLineIndentCss;\n")
        }
        append("  --an-reader-size: ${fontSizePx}px;\n")
        append("  --tadami-font-size: var(--an-reader-size);\n")
        append("  --an-reader-line-height: ${lineHeightMultiplier.coerceAtLeast(1f)};\n")
        append("  --tadami-line-height: var(--an-reader-line-height);\n")
        append("  --an-reader-paragraph-spacing: ${resolvedParagraphSpacingPx}px;\n")
        append("  --tadami-paragraph-spacing: var(--an-reader-paragraph-spacing);\n")
        append("  --an-reader-padding-top: ${paddingTop}px;\n")
        append("  --an-reader-padding-bottom: ${paddingBottom}px;\n")
        append("  --an-reader-padding-left: ${paddingHorizontal}px;\n")
        append("  --an-reader-padding-right: ${paddingHorizontal}px;\n")
        append("  --tadami-padding-top: var(--an-reader-padding-top);\n")
        append("  --tadami-padding-bottom: var(--an-reader-padding-bottom);\n")
        append("  --tadami-padding-left: var(--an-reader-padding-left);\n")
        append("  --tadami-padding-right: var(--an-reader-padding-right);\n")
        if (!textShadowCss.isNullOrBlank()) {
            append("  --an-reader-text-shadow: $textShadowCss;\n")
        }
        if (fontVariable.isNotBlank()) {
            append("  --an-reader-font: $fontVariable;\n")
            append("  --tadami-font: var(--an-reader-font);\n")
        }
        append("  --an-reader-font-weight: ${if (forceBoldText) "700" else "400"};\n")
        append("  --an-reader-font-style: ${if (forceItalicText) "italic" else "normal"};\n")
        append("}\n")
        append(":where(html, body) {\n")
        append("  margin: 0;\n")
        append("  min-height: 0;\n")
        append("  height: auto;\n")
        append("  background: var(--tadami-bg, var(--an-reader-bg));\n")
        append("  color: var(--tadami-fg, var(--an-reader-fg));\n")
        append("}\n")
        append(":where(body) {\n")
        append("  padding-top: var(--tadami-padding-top, var(--an-reader-padding-top));\n")
        append("  padding-bottom: var(--tadami-padding-bottom, var(--an-reader-padding-bottom));\n")
        append("  padding-left: var(--tadami-padding-left, var(--an-reader-padding-left));\n")
        append("  padding-right: var(--tadami-padding-right, var(--an-reader-padding-right));\n")
        append("  font-size: var(--tadami-font-size, var(--an-reader-size));\n")
        append("  line-height: var(--tadami-line-height, var(--an-reader-line-height));\n")
        if (!textAlignCss.isNullOrBlank()) {
            append("  text-align: var(--an-reader-align);\n")
        }
        append("  word-break: break-word;\n")
        append("  overflow-wrap: anywhere;\n")
        append("  -webkit-text-size-adjust: 100%;\n")
        if (!textShadowCss.isNullOrBlank()) {
            append("  text-shadow: var(--an-reader-text-shadow);\n")
        }
        if (fontVariable.isNotBlank()) {
            append("  font-family: var(--an-reader-font);\n")
        }
        append("  font-weight: var(--an-reader-font-weight);\n")
        append("  font-style: var(--an-reader-font-style);\n")
        append("}\n")
        append(":where(body > *) {\n")
        append("  margin-top: 0;\n")
        append("  padding-top: 0;\n")
        append("}\n")
        append(":where(body h1, body h2, body h3, body h4, body h5, body h6) {\n")
        append("  line-height: 1.35;\n")
        append("  font-weight: 600;\n")
        append("}\n")
        append(":where(body h1) {\n")
        append("  font-size: 1.24em;\n")
        append("  margin-top: 0;\n")
        append("  margin-bottom: 0.7em;\n")
        append("}\n")
        append(":where(body p, body div, body article, body section, body blockquote, body pre, body li) {\n")
        append("  margin-bottom: ${resolvedParagraphSpacingPx}px;\n")
        append("}\n")
        append(":where(body span.an-reader-bionic) {\n")
        append("  font-weight: 600;\n")
        append("}\n")
        append(":where(body h2) {\n")
        append("  font-size: 1.12em;\n")
        append("}\n")
        append(":where(body h3) {\n")
        append("  font-size: 1.06em;\n")
        append("}\n")
        append(":where(body .an-reader-chapter-title) {\n")
        append("  font-size: 1.16em;\n")
        append("  font-weight: 600;\n")
        append("  margin-top: 0;\n")
        append("  margin-bottom: 0.85em;\n")
        append("}\n")
        append(":where(body > :first-child) {\n")
        append("  margin-top: 0;\n")
        append("  padding-top: 0;\n")
        append("}\n")
        append(":where(body > :first-child > :first-child,\n")
        append("body > :first-child > :first-child > :first-child) {\n")
        append("  margin-top: 0;\n")
        append("  padding-top: 0;\n")
        append("}\n")
        append(":where(body > :last-child) {\n")
        append("  margin-bottom: 0;\n")
        append("  padding-bottom: 0;\n")
        append("}\n")
        append(":where(body > :last-child > :last-child,\n")
        append("body > :last-child > :last-child > :last-child) {\n")
        append("  margin-bottom: 0;\n")
        append("  padding-bottom: 0;\n")
        append("}\n")
        append(
            ":where(body p:first-child, body h1:first-child, body h2:first-child, body h3:first-child, " +
                "body h4:first-child, body h5:first-child, body h6:first-child, body ul:first-child, " +
                "body ol:first-child, body blockquote:first-child, body pre:first-child) {\n",
        )
        append("  margin-top: 0;\n")
        append("}\n")
        append(
            ":where(body *:not(img):not(svg):not(video):not(canvas):not(iframe)" +
                ":not(.an-hl):not([data-an-tts-highlight]), " +
                "body *::before, body *::after) {\n",
        )
        append("  color: inherit;\n")
        if (!textAlignCss.isNullOrBlank()) {
            append("  text-align: inherit;\n")
        }
        append("  line-height: inherit;\n")
        append("  background-color: transparent;\n")
        if (!textShadowCss.isNullOrBlank()) {
            append("  text-shadow: inherit;\n")
        }
        if (fontVariable.isNotBlank()) {
            append("  font-family: inherit;\n")
        }
        append("}\n")
        append(":where(a) {\n")
        append("  color: inherit;\n")
        if (fontVariable.isNotBlank()) {
            append("  font-family: inherit;\n")
        }
        append("}\n")
        if (!firstLineIndentCss.isNullOrBlank()) {
            append(":where(body p, body div, body article, body section) {\n")
            append("  text-indent: var(--an-reader-first-line-indent);\n")
            append("}\n")
            append(":where(body .an-reader-chapter-title,\n")
            append("body h1, body h2, body h3, body h4, body h5, body h6) {\n")
            append("  text-indent: 0;\n")
            append("}\n")
        }
        append(
            buildWebReaderAtmosphereCss(
                appearanceMode = appearanceMode,
                backgroundTexture = backgroundTexture,
                oledEdgeGradient = oledEdgeGradient,
                backgroundImageUrl = backgroundImageUrl,
                backgroundHex = backgroundHex,
                winterNovelLampEnabled = winterNovelLampEnabled,
                isEInkMode = isEInkMode,
            ),
        )
    }

    return buildString {
        if (fontFaceCss.isNotBlank()) {
            append(fontFaceCss)
            append('\n')
        }
        if (useCascadeLayers) {
            append("@layer $WEB_READER_CASCADE_LAYER_READER {\n")
            append(rules)
            append("}\n")
        } else {
            append(rules)
        }
    }
}

internal fun buildWebReaderAtmosphereCss(
    appearanceMode: NovelReaderAppearanceMode,
    backgroundTexture: NovelReaderBackgroundTexture,
    oledEdgeGradient: Boolean,
    backgroundImageUrl: String?,
    backgroundHex: String = "",
    winterNovelLampEnabled: Boolean = resolveWinterNovelLampEnabled(),
    isEInkMode: Boolean = resolveWebReaderEInkEnabled(),
): String {
    if (isEInkMode) return ""
    if (appearanceMode == NovelReaderAppearanceMode.BACKGROUND) {
        if (backgroundImageUrl.isNullOrBlank()) return ""
        return buildString {
            append(":where(html) {\n")
            append("  background-color: var(--an-reader-bg);\n")
            append("  background-image: url('$backgroundImageUrl');\n")
            append("  background-repeat: no-repeat;\n")
            append("  background-size: cover;\n")
            append("  background-position: center center;\n")
            append("  background-attachment: fixed;\n")
            append("}\n")
            append(":where(body) {\n")
            append("  background: transparent;\n")
            append("}\n")
        }
    }

    if (backgroundTexture == NovelReaderBackgroundTexture.WINTER_PAPER) {
        val isPureBlack = backgroundHex.equals("#000000", ignoreCase = true) ||
            backgroundHex.equals("#000", ignoreCase = true)
        if (isPureBlack) return ""
        // Static winter washi + optional desk-lamp vignette. Layers list top -> bottom.
        val winterOledLayer = if (oledEdgeGradient) {
            "radial-gradient(circle at center, rgba(0,0,0,0.0) 38%, rgba(0,0,0,0.36) 100%)"
        } else {
            null
        }
        val lampGlowLayer = if (winterNovelLampEnabled) {
            "radial-gradient(circle at 50% 10%, rgba(255,217,160,0.16), transparent 48%)"
        } else {
            null
        }
        val lampVignetteLayer = if (winterNovelLampEnabled) {
            "radial-gradient(circle at 50% 50%, transparent 56%, rgba(28,18,8,0.14) 100%)"
        } else {
            null
        }
        val paperLayer = "url('${READER_TEXTURE_ASSET_URL_PREFIX}winter_washi_paper_texture.webp')"
        return buildString {
            val layers = listOfNotNull(winterOledLayer, lampGlowLayer, lampVignetteLayer, paperLayer)
            val repeatValues = layers.joinToString(", ") { "no-repeat" }
            val sizeValues = buildList {
                if (winterOledLayer != null) add("100% 100%")
                if (lampGlowLayer != null) add("100% 100%")
                if (lampVignetteLayer != null) add("100% 100%")
                add("cover")
            }.joinToString(", ")
            val positionValues = layers.joinToString(", ") { "center center" }
            append(":where(html) {\n")
            append("  background-color: var(--an-reader-bg);\n")
            append("  background-image: ${layers.joinToString(", ")};\n")
            append("  background-repeat: $repeatValues;\n")
            append("  background-size: $sizeValues;\n")
            append("  background-position: $positionValues;\n")
            append("  background-attachment: fixed;\n")
            append("}\n")
            append(":where(body) {\n")
            append("  background: transparent;\n")
            append("}\n")
        }
    }

    val textureLayers = when (backgroundTexture) {
        NovelReaderBackgroundTexture.NONE -> null
        NovelReaderBackgroundTexture.PAPER_GRAIN ->
            "url('${READER_TEXTURE_ASSET_URL_PREFIX}texture_paper.webp')"
        NovelReaderBackgroundTexture.LINEN ->
            "url('${READER_TEXTURE_ASSET_URL_PREFIX}texture_linen.webp')"
        NovelReaderBackgroundTexture.PARCHMENT ->
            "radial-gradient(circle at 20% 20%, rgba(255,255,255,0.14), transparent 45%), " +
                "radial-gradient(circle at 80% 75%, rgba(0,0,0,0.12), transparent 42%)"
        NovelReaderBackgroundTexture.WINTER_PAPER ->
            "url('${READER_TEXTURE_ASSET_URL_PREFIX}winter_washi_paper_texture.webp')"
    }
    val oledLayer = if (oledEdgeGradient) {
        "radial-gradient(circle at center, rgba(0,0,0,0.0) 38%, rgba(0,0,0,0.36) 100%)"
    } else {
        null
    }
    if (textureLayers == null && oledLayer == null) return ""

    return buildString {
        val layers = listOfNotNull(oledLayer, textureLayers)
        if (layers.isNotEmpty()) {
            val repeatValues = buildList {
                if (oledLayer != null) add("no-repeat")
                if (textureLayers != null) {
                    if (backgroundTexture == NovelReaderBackgroundTexture.PARCHMENT) {
                        add("no-repeat")
                    } else {
                        add("repeat")
                    }
                }
            }.joinToString(", ")
            append(":where(html) {\n")
            append("  background-color: var(--an-reader-bg);\n")
            append("  background-image: ${layers.joinToString(", ")};\n")
            append("  background-repeat: $repeatValues;\n")
            append("  background-attachment: fixed;\n")
            append("}\n")
            append(":where(body) {\n")
            append("  background: transparent;\n")
            append("}\n")
        }
    }
}

internal fun buildWebReaderBionicJavascript(enabled: Boolean): String {
    if (!enabled) return ""
    return """
        (function() {
            const root = document.body;
            if (!root) return;
            const existing = Array.from(root.querySelectorAll('span.an-reader-bionic'));
            for (const span of existing) {
                span.replaceWith(document.createTextNode(span.textContent || ''));
            }
            root.normalize();
            const walker = document.createTreeWalker(root, NodeFilter.SHOW_TEXT, {
                acceptNode(node) {
                    if (!node || !node.nodeValue || !node.nodeValue.trim()) return NodeFilter.FILTER_REJECT;
                    const parent = node.parentElement;
                    if (!parent) return NodeFilter.FILTER_REJECT;
                    if (parent.closest('script,style,noscript,textarea,svg,.an-reader-bionic')) {
                        return NodeFilter.FILTER_REJECT;
                    }
                    return NodeFilter.FILTER_ACCEPT;
                }
            });
            const nodes = [];
            while (walker.nextNode()) nodes.push(walker.currentNode);
            for (const textNode of nodes) {
                const text = textNode.nodeValue || '';
                const fragment = document.createDocumentFragment();
                const parts = text.match(/\S+|\s+/g) || [];
                for (const token of parts) {
                    if (/^\s+$/.test(token)) {
                        fragment.appendChild(document.createTextNode(token));
                        continue;
                    }
                    const emphasizeCount = Math.max(1, Math.ceil(token.length * 0.5));
                    const span = document.createElement('span');
                    span.className = 'an-reader-bionic';
                    span.textContent = token.slice(0, emphasizeCount);
                    fragment.appendChild(span);
                    const remainder = token.slice(emphasizeCount);
                    if (remainder) {
                        fragment.appendChild(document.createTextNode(remainder));
                    }
                }
                textNode.replaceWith(fragment);
            }
        })();
    """.trimIndent()
}

internal fun buildWebReaderBionicResetJavascript(): String {
    return """
        (function() {
            const root = document.body;
            if (!root) return;
            const spans = Array.from(root.querySelectorAll('span.an-reader-bionic'));
            for (const span of spans) {
                span.replaceWith(document.createTextNode(span.textContent || ''));
            }
            root.normalize();
        })();
    """.trimIndent()
}

internal data class ReaderBackgroundSelection(
    val source: NovelReaderBackgroundSource,
    val preset: NovelReaderBackgroundPreset,
    val customId: String? = null,
    val customPath: String? = null,
    val customIsDarkHint: Boolean? = null,
)

private const val READER_BACKGROUND_PRESET_URL_PREFIX = "https://reader-background.local/preset/"
private const val READER_BACKGROUND_CUSTOM_URL = "https://reader-background.local/custom"
internal const val READER_TEXTURE_ASSET_URL_PREFIX = "https://reader-background.local/texture/"
private val ALLOWED_READER_TEXTURE_ASSETS = setOf(
    "texture_paper.webp",
    "texture_linen.webp",
    "winter_washi_paper_texture.webp",
)
private const val READER_FONT_USER_URL_PREFIX = "https://reader-font.local/user/"

internal fun resolveReaderBackgroundSelection(
    backgroundSource: NovelReaderBackgroundSource?,
    backgroundPresetId: String?,
    customBackgroundPath: String?,
    customBackgroundExists: Boolean,
    customBackgroundId: String? = "",
    customBackgroundItems: List<NovelReaderCustomBackgroundItem> = emptyList(),
): ReaderBackgroundSelection {
    val source = backgroundSource ?: NovelReaderBackgroundSource.PRESET
    val presetId = backgroundPresetId.orEmpty()
    val path = customBackgroundPath.orEmpty()
    val id = customBackgroundId.orEmpty()

    val fallbackPreset = novelReaderBackgroundPresets.first()
    val preset = novelReaderBackgroundPresets
        .firstOrNull { it.id == presetId }
        ?: fallbackPreset
    val selectedCustomFromCatalog = customBackgroundItems.firstOrNull { item ->
        item.id == id &&
            item.absolutePath.isNotBlank()
    }
    val hasLegacyCustom = source == NovelReaderBackgroundSource.CUSTOM &&
        path.isNotBlank() &&
        customBackgroundExists
    return if (source == NovelReaderBackgroundSource.CUSTOM && selectedCustomFromCatalog != null) {
        ReaderBackgroundSelection(
            source = NovelReaderBackgroundSource.CUSTOM,
            preset = preset,
            customId = selectedCustomFromCatalog.id,
            customPath = selectedCustomFromCatalog.absolutePath,
            customIsDarkHint = selectedCustomFromCatalog.isDarkHint,
        )
    } else if (hasLegacyCustom) {
        ReaderBackgroundSelection(
            source = NovelReaderBackgroundSource.CUSTOM,
            preset = preset,
            customId = id.ifBlank { path },
            customPath = path,
            customIsDarkHint = null,
        )
    } else {
        ReaderBackgroundSelection(
            source = NovelReaderBackgroundSource.PRESET,
            preset = preset,
            customId = null,
            customPath = null,
            customIsDarkHint = null,
        )
    }
}

internal fun resolveReaderTextColorForBackgroundMode(averageLuminance: Float): Color {
    return if (averageLuminance >= 0.55f) {
        Color(0xFF111111)
    } else {
        Color(0xFFEDEDED)
    }
}

internal fun resolveEffectiveReaderTextColor(
    globalTextColor: Color?,
    isBackgroundMode: Boolean,
    backgroundModeTextColor: Color,
    themeModeTextColor: Color,
): Color {
    if (globalTextColor != null) return globalTextColor
    return if (isBackgroundMode) backgroundModeTextColor else themeModeTextColor
}

internal fun resolveReaderWebViewBackgroundColor(
    isBackgroundMode: Boolean,
    backgroundColor: Color,
): Int {
    return backgroundColor.toArgb()
}

internal fun resolveReaderBackgroundWebImageUrl(selection: ReaderBackgroundSelection): String {
    return when (selection.source) {
        NovelReaderBackgroundSource.PRESET -> "$READER_BACKGROUND_PRESET_URL_PREFIX${selection.preset.id}"
        NovelReaderBackgroundSource.CUSTOM -> {
            val selectedId = selection.customId.orEmpty()
            if (selectedId.isBlank()) {
                READER_BACKGROUND_CUSTOM_URL
            } else {
                "$READER_BACKGROUND_CUSTOM_URL?id=${selectedId.encodeUrlParam()}"
            }
        }
    }
}

internal fun resolveReaderBackgroundIdentity(selection: ReaderBackgroundSelection): String {
    return when (selection.source) {
        NovelReaderBackgroundSource.PRESET -> "preset:${selection.preset.id}"
        NovelReaderBackgroundSource.CUSTOM -> "custom:${selection.customId ?: selection.customPath.orEmpty()}"
    }
}

internal fun resolveReaderBackgroundImageModel(selection: ReaderBackgroundSelection): Any? {
    return when (selection.source) {
        NovelReaderBackgroundSource.PRESET -> selection.preset.imageResId
        NovelReaderBackgroundSource.CUSTOM -> selection.customPath?.let(::File)
    }
}

internal fun resolveReaderBackgroundBackdropColor(selection: ReaderBackgroundSelection): Color {
    return when (selection.source) {
        NovelReaderBackgroundSource.PRESET -> {
            parseReaderColor(selection.preset.backdropColorHex)
                ?: if (selection.preset.isDarkPreferred) Color(0xFF121212) else Color(0xFFE8DDBD)
        }
        NovelReaderBackgroundSource.CUSTOM -> {
            selection.customPath?.let(::sampleReaderBackgroundAverageColor)
                ?: when (selection.customIsDarkHint) {
                    true -> Color(0xFF121212)
                    false -> Color(0xFFE8DDBD)
                    null -> {
                        parseReaderColor(selection.preset.backdropColorHex)
                            ?: if (selection.preset.isDarkPreferred) Color(0xFF121212) else Color(0xFFE8DDBD)
                    }
                }
        }
    }
}

internal fun resolveReaderBackgroundWebResourceResponse(
    requestUrl: String,
    context: Context,
    selection: ReaderBackgroundSelection,
): WebResourceResponse? {
    if (requestUrl.startsWith(READER_TEXTURE_ASSET_URL_PREFIX)) {
        val fileName = requestUrl
            .removePrefix(READER_TEXTURE_ASSET_URL_PREFIX)
            .substringBefore('?')
        if (fileName !in ALLOWED_READER_TEXTURE_ASSETS) return null
        return runCatching {
            WebResourceResponse(
                "image/webp",
                null,
                context.assets.open("textures/$fileName"),
            )
        }.getOrNull()
    }
    if (requestUrl.startsWith(READER_BACKGROUND_PRESET_URL_PREFIX)) {
        val requestedPresetId = requestUrl
            .removePrefix(READER_BACKGROUND_PRESET_URL_PREFIX)
            .substringBefore('?')
        val requestedPreset = novelReaderBackgroundPresets
            .firstOrNull { it.id == requestedPresetId }
            ?: selection.preset
        return runCatching {
            WebResourceResponse(
                "image/jpeg",
                null,
                context.resources.openRawResource(requestedPreset.imageResId),
            )
        }.getOrNull()
    }
    if (!requestUrl.startsWith(READER_BACKGROUND_CUSTOM_URL)) return null
    val customPath = selection.customPath ?: return null
    val customFile = File(customPath)
    if (!customFile.exists() || !customFile.isFile) return null
    val mimeType = URLConnection.guessContentTypeFromName(customFile.name) ?: "image/*"
    return runCatching {
        WebResourceResponse(
            mimeType,
            null,
            customFile.inputStream(),
        )
    }.getOrNull()
}

internal fun loadNovelReaderTypeface(
    context: Context,
    font: NovelReaderFontOption,
    forceBoldText: Boolean = false,
    forceItalicText: Boolean = false,
): android.graphics.Typeface? {
    val baseTypeface = runCatching {
        when (font.source) {
            NovelReaderFontSource.BUILT_IN -> font.fontResId?.let { ResourcesCompat.getFont(context, it) }
            NovelReaderFontSource.LOCAL_PRIVATE -> {
                if (font.assetPath.isBlank()) {
                    null
                } else {
                    android.graphics.Typeface.createFromAsset(context.assets, font.assetPath)
                }
            }
            NovelReaderFontSource.USER_IMPORTED ->
                font.filePath
                    ?.takeIf { it.isNotBlank() }
                    ?.let { android.graphics.Typeface.createFromFile(it) }
        }
    }.getOrNull()
    return resolveForcedReaderTypeface(
        typeface = baseTypeface,
        forceBoldText = forceBoldText,
        forceItalicText = forceItalicText,
    )
}

internal fun resolveForcedReaderTypeface(
    typeface: android.graphics.Typeface?,
    forceBoldText: Boolean,
    forceItalicText: Boolean,
): android.graphics.Typeface? {
    if (typeface == null) return null
    val style = resolveForcedReaderTypefaceStyle(forceBoldText, forceItalicText)
    return android.graphics.Typeface.create(typeface, style)
}

internal fun resolveForcedReaderTypefaceStyle(
    forceBoldText: Boolean,
    forceItalicText: Boolean,
): Int {
    return when {
        forceBoldText && forceItalicText -> android.graphics.Typeface.BOLD_ITALIC
        forceBoldText -> android.graphics.Typeface.BOLD
        forceItalicText -> android.graphics.Typeface.ITALIC
        else -> android.graphics.Typeface.NORMAL
    }
}

internal fun resolveNovelReaderComposeFontFamily(
    font: NovelReaderFontOption,
    typeface: android.graphics.Typeface?,
): FontFamily? {
    return when (font.source) {
        NovelReaderFontSource.BUILT_IN -> font.fontResId?.let { FontFamily(Font(it)) }
        NovelReaderFontSource.LOCAL_PRIVATE,
        NovelReaderFontSource.USER_IMPORTED,
        -> typeface?.let { FontFamily(it) }
    }
}

internal fun buildNovelReaderFontFaceCss(font: NovelReaderFontOption): String {
    val fontFamilyName = font.id.takeIf { it.isNotBlank() } ?: return ""
    val fontUrl = when (font.source) {
        NovelReaderFontSource.BUILT_IN,
        NovelReaderFontSource.LOCAL_PRIVATE,
        -> font.assetPath.takeIf {
            it.isNotBlank()
        }?.let { "file:///android_asset/${encodeReaderFontUrlPath(it, preserveSlashes = true)}" }
        NovelReaderFontSource.USER_IMPORTED ->
            font.filePath
                ?.takeIf { it.isNotBlank() }
                ?.let { "$READER_FONT_USER_URL_PREFIX${encodeReaderFontUrlPath(File(it).name)}" }
    } ?: return ""
    return """
        @font-face {
            font-family: '$fontFamilyName';
            src: url('$fontUrl');
        }
    """.trimIndent()
}

internal fun resolveDownloadedChapterImageWebResourceResponse(
    requestUrl: String,
    imageStore: NovelChapterImageStore? = runCatching { Injekt.get<NovelChapterImageStore>() }.getOrNull(),
): WebResourceResponse? {
    val stored = imageStore?.findByUrl(requestUrl) ?: return null
    return runCatching {
        WebResourceResponse(
            stored.mimeType,
            null,
            stored.file.inputStream(),
        )
    }.getOrNull()
}

internal fun resolveReaderFontWebResourceResponse(
    requestUrl: String,
    selectedFont: NovelReaderFontOption,
): WebResourceResponse? {
    if (!requestUrl.startsWith(READER_FONT_USER_URL_PREFIX)) return null
    if (selectedFont.source != NovelReaderFontSource.USER_IMPORTED) return null
    val filePath = selectedFont.filePath ?: return null
    val fontFile = File(filePath)
    if (!fontFile.exists() || !fontFile.isFile) return null
    val requestedFileName = requestUrl
        .removePrefix(READER_FONT_USER_URL_PREFIX)
        .substringBefore('?')
    if (encodeReaderFontUrlPath(fontFile.name) != requestedFileName) return null
    val mimeType = when {
        fontFile.name.endsWith(".otf", ignoreCase = true) -> "font/otf"
        else -> "font/ttf"
    }
    return runCatching {
        WebResourceResponse(
            mimeType,
            null,
            fontFile.inputStream(),
        )
    }.getOrNull()
}

private fun encodeReaderFontUrlPath(
    value: String,
    preserveSlashes: Boolean = false,
): String {
    return if (!preserveSlashes) {
        URLEncoder.encode(value, StandardCharsets.UTF_8.name()).replace("+", "%20")
    } else {
        value.split('/')
            .joinToString("/") { segment ->
                URLEncoder.encode(segment, StandardCharsets.UTF_8.name()).replace("+", "%20")
            }
    }
}

private fun String.encodeUrlParam(): String {
    return URLEncoder.encode(this, StandardCharsets.UTF_8.name())
}

internal fun buildWebReaderCssFingerprint(
    chapterId: Long,
    paddingTop: Int,
    paddingBottom: Int,
    paddingHorizontal: Int,
    fontSizePx: Float,
    lineHeightMultiplier: Float,
    paragraphSpacingPx: Int,
    textAlignCss: String?,
    firstLineIndentCss: String?,
    textColorHex: String,
    backgroundHex: String,
    appearanceMode: NovelReaderAppearanceMode,
    backgroundTexture: NovelReaderBackgroundTexture,
    oledEdgeGradient: Boolean,
    backgroundImageIdentity: String?,
    fontFamilyName: String?,
    customCss: String,
    textShadowCss: String?,
    forceBoldText: Boolean,
    forceItalicText: Boolean,
    bionicReadingEnabled: Boolean,
): String {
    return buildString {
        append(chapterId)
        append('|').append(paddingTop)
        append('|').append(paddingBottom)
        append('|').append(paddingHorizontal)
        append('|').append(fontSizePx)
        append('|').append(lineHeightMultiplier)
        append('|').append(paragraphSpacingPx)
        append('|').append(textAlignCss ?: "<site>")
        append('|').append(firstLineIndentCss ?: "<site>")
        append('|').append(textColorHex)
        append('|').append(backgroundHex)
        append('|').append(appearanceMode.name)
        append('|').append(backgroundTexture.name)
        append('|').append(oledEdgeGradient)
        if (backgroundTexture == NovelReaderBackgroundTexture.WINTER_PAPER) {
            append("|wl=").append(resolveWinterNovelLampEnabled())
        }
        append('|').append(resolveWebReaderEInkEnabled())
        append('|').append(backgroundImageIdentity ?: "<none>")
        append('|').append(fontFamilyName.orEmpty())
        append('|').append(customCss)
        append('|').append(textShadowCss ?: "<none>")
        append('|').append(forceBoldText)
        append('|').append(forceItalicText)
        append('|').append(bionicReadingEnabled)
    }
}

internal fun resolveWebViewTextAlignCss(
    textAlign: ReaderTextAlign,
): String? {
    return when (textAlign) {
        ReaderTextAlign.SOURCE -> null
        ReaderTextAlign.LEFT -> "left"
        ReaderTextAlign.CENTER -> "center"
        ReaderTextAlign.JUSTIFY -> "justify"
        ReaderTextAlign.RIGHT -> "right"
    }
}

internal fun resolveWebViewFirstLineIndentCss(
    forceParagraphIndent: Boolean,
): String? {
    return if (forceParagraphIndent) {
        "${FORCED_PARAGRAPH_FIRST_LINE_INDENT_EM}em"
    } else {
        null
    }
}

internal fun resolveAutoReaderShadowColor(
    customShadowColor: Color?,
    textColor: Color,
    backgroundColor: Color,
): Color {
    if (customShadowColor != null) return customShadowColor
    val prefersLightShadow = backgroundColor.luminance() < 0.5f || textColor.luminance() > 0.5f
    return if (prefersLightShadow) {
        Color.White.copy(alpha = 0.55f)
    } else {
        Color.Black.copy(alpha = 0.55f)
    }
}

internal fun resolveWebReaderTextShadowCss(
    textShadowEnabled: Boolean,
    textShadowColor: String,
    textShadowBlur: Float,
    textShadowX: Float,
    textShadowY: Float,
    textColor: Color,
    backgroundColor: Color,
): String? {
    if (!textShadowEnabled) return null
    val customColor = parseReaderColor(textShadowColor)
    val shadowColor = resolveAutoReaderShadowColor(
        customShadowColor = customColor,
        textColor = textColor,
        backgroundColor = backgroundColor,
    )
    val blur = textShadowBlur.coerceAtLeast(0f)
    return "${formatCssPixel(
        textShadowX,
    )} ${formatCssPixel(textShadowY)} ${formatCssPixel(blur)} ${colorToCssRgba(shadowColor)}"
}

internal fun resolvePageEdgeShadowColor(
    pageEdgeShadowAlpha: Float,
    backgroundColor: Color,
): Color {
    val alpha = pageEdgeShadowAlpha.coerceIn(0.05f, 1f)
    return if (backgroundColor.luminance() < 0.5f) {
        Color.White.copy(alpha = alpha * 0.35f)
    } else {
        Color.Black.copy(alpha = alpha)
    }
}

private fun formatCssPixel(value: Float): String {
    val rounded = ((value * 10f).roundToInt()) / 10f
    return if (abs(rounded - rounded.roundToInt().toFloat()) < 0.001f) {
        "${rounded.roundToInt()}px"
    } else {
        String.format(Locale.US, "%.1fpx", rounded)
    }
}

private fun colorToCssRgba(color: Color): String {
    val red = (color.red * 255f).roundToInt().coerceIn(0, 255)
    val green = (color.green * 255f).roundToInt().coerceIn(0, 255)
    val blue = (color.blue * 255f).roundToInt().coerceIn(0, 255)
    val alpha = color.alpha.coerceIn(0f, 1f)
    return String.format(Locale.US, "rgba(%d,%d,%d,%.3f)", red, green, blue, alpha)
}

internal fun parseReaderColor(value: String?): Color? {
    val normalized = value?.trim().orEmpty()
    if (normalized.isBlank()) return null
    val hex = normalized.removePrefix("#")
    return when (hex.length) {
        6 -> runCatching {
            val rgb = hex.toLong(16).toInt()
            val argb = (0xFF shl 24) or rgb
            Color(argb)
        }.getOrNull()
        8 -> {
            runCatching {
                val packed = hex.toLong(16).toInt()
                val argbAlpha = (packed ushr 24) and 0xFF
                val rgbaAlpha = packed and 0xFF
                val shouldTreatAsArgb = when {
                    argbAlpha == 0 && rgbaAlpha > 0 -> false
                    rgbaAlpha == 0 && argbAlpha > 0 -> true
                    else -> true
                }
                if (shouldTreatAsArgb) {
                    Color(packed)
                } else {
                    val rr = (packed shr 24) and 0xFF
                    val gg = (packed shr 16) and 0xFF
                    val bb = (packed shr 8) and 0xFF
                    val aa = packed and 0xFF
                    Color((aa shl 24) or (rr shl 16) or (gg shl 8) or bb)
                }
            }.getOrNull()
        }
        else -> runCatching { Color(AndroidColor.parseColor(normalized)) }.getOrNull()
    }
}

internal fun parseReaderColorForTest(value: String?): Color? = parseReaderColor(value)

private fun resolveWinterNovelLampEnabled(): Boolean = runCatching {
    uy.kohesive.injekt.Injekt.get<eu.kanade.domain.ui.UiPreferences>().winterNovelLampEnabled().get()
}.getOrDefault(true)

private fun resolveWebReaderEInkEnabled(): Boolean = runCatching {
    uy.kohesive.injekt.Injekt.get<eu.kanade.domain.ui.UiPreferences>().eInkProfile().get().isEnabled
}.getOrDefault(false)
