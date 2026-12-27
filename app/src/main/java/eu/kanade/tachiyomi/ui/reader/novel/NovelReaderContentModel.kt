package eu.kanade.tachiyomi.ui.reader.novel

import eu.kanade.tachiyomi.ui.reader.novel.setting.NovelReaderSettings

/**
 * Manages chapter text and translations as a single canonical source.
 *
 * Eliminates the duplication pattern where rawHtml, content blocks,
 * geminiTranslatedByIndex and googleTranslatedByIndex all held
 * separate copies of chapter text in parallel maps.
 *
 * The rawHtml (canonicalHtml) is the canonical source. Text blocks are lazily extracted once.
 */
class NovelReaderContentModel(
    val canonicalHtml: String,
    val chapterWebUrl: String? = null,
    val novelUrl: String = "",
    val pluginSite: String? = null,
) {
    /** Parsed content blocks — extracted once from canonicalHtml. */
    val contentBlocks: List<NovelReaderScreenModel.ContentBlock> by lazy {
        extractContentBlocks(
            rawHtml = canonicalHtml,
            chapterWebUrl = chapterWebUrl,
            novelUrl = novelUrl,
            pluginSite = pluginSite,
        ).ifEmpty {
            extractTextBlocks(canonicalHtml).map(NovelReaderScreenModel.ContentBlock::Text)
        }
    }

    /** Text-only blocks (no images), cached after contentBlocks init. */
    val textBlocks: List<String> by lazy {
        contentBlocks
            .filterIsInstance<NovelReaderScreenModel.ContentBlock.Text>()
            .map { it.text }
    }

    /** Rich content parse result — cached once. */
    internal var parsedRichContentResult: NovelRichContentParseResult? = null

    /** Cached translated template HTML keyed by provider + translation map snapshot. */
    private var cachedTranslatedTemplateProvider: String? = null
    private var cachedTranslatedTemplateMap: Map<Int, String>? = null
    private var cachedTranslatedTemplateHtml: String? = null
    private var hasCachedTranslatedTemplate: Boolean = false

    /** Cached translated rich blocks keyed by provider + translation map + CSS + theme polarity. */
    private var cachedTranslatedRichProvider: String? = null
    private var cachedTranslatedRichMap: Map<Int, String>? = null
    private var cachedTranslatedRichCss: String? = null
    private var cachedTranslatedRichDarkTheme: Boolean = false
    private var cachedTranslatedRichBlocks: List<NovelRichContentBlock>? = null

    internal fun getOrBuildTranslatedTemplateHtml(
        provider: String,
        translatedByIndex: Map<Int, String>,
    ): String? {
        if (hasCachedTranslatedTemplate &&
            cachedTranslatedTemplateProvider == provider &&
            cachedTranslatedTemplateMap == translatedByIndex
        ) {
            return cachedTranslatedTemplateHtml
        }
        val built = NovelContentHtmlMapper.buildTranslatedHtmlFromTemplate(
            templateHtml = canonicalHtml,
            translatedByIndex = translatedByIndex,
        )
        cachedTranslatedTemplateProvider = provider
        cachedTranslatedTemplateMap = translatedByIndex.toMap()
        cachedTranslatedTemplateHtml = built
        hasCachedTranslatedTemplate = true
        return built
    }

    internal fun getOrParseTranslatedRichBlocks(
        provider: String,
        translatedByIndex: Map<Int, String>,
        customCss: String?,
        isDarkTheme: Boolean,
        parseAndResolve: () -> List<NovelRichContentBlock>,
    ): List<NovelRichContentBlock> {
        val cached = cachedTranslatedRichBlocks
        if (cached != null &&
            cachedTranslatedRichProvider == provider &&
            cachedTranslatedRichMap == translatedByIndex &&
            cachedTranslatedRichCss == customCss &&
            cachedTranslatedRichDarkTheme == isDarkTheme
        ) {
            return cached
        }
        val resolved = parseAndResolve()
        cachedTranslatedRichProvider = provider
        cachedTranslatedRichMap = translatedByIndex.toMap()
        cachedTranslatedRichCss = customCss
        cachedTranslatedRichDarkTheme = isDarkTheme
        cachedTranslatedRichBlocks = resolved
        return resolved
    }

    /** Cached normalized HTML by settings key to avoid recalculating */
    private var cachedNormalizedHtml: String? = null
    private var lastSettings: NovelReaderSettings? = null
    private var lastCustomCss: String? = null
    private var lastCustomJs: String? = null

    fun getNormalizedHtml(
        settings: NovelReaderSettings,
        customCss: String?,
        customJs: String?,
    ): String {
        val css = customCss
        val js = customJs
        val cached = cachedNormalizedHtml
        if (cached != null &&
            lastSettings == settings &&
            lastCustomCss == css &&
            lastCustomJs == js
        ) {
            return cached
        }
        val result = normalizeHtml(canonicalHtml, settings, css, js)
        cachedNormalizedHtml = result
        lastSettings = settings
        lastCustomCss = css
        lastCustomJs = js
        return result
    }
}
