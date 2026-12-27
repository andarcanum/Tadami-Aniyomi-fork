package eu.kanade.presentation.reader.novel

/**
 * Appends the book renderer's own layout overrides to [baseCss].
 *
 * The stylesheet used to be assembled with an inline `buildString` inside `NovelReaderScreen`, so
 * every line of it counted towards that composable's own bytecode. The method grew past the size ART
 * is willing to JIT-compile, which left the reader running interpreted for its first frames - exactly
 * when the book is being restored and the user is looking at it. The literal lives here instead and
 * is only re-joined when the base stylesheet changes.
 */
internal fun withNovelBookReaderContentOverrides(
    baseCss: String,
    useCascadeLayers: Boolean = true,
): String {
    val overrides = buildNovelBookReaderContentOverridesCss(useCascadeLayers = useCascadeLayers)
    return baseCss + "\n" + overrides
}

internal fun buildNovelBookReaderContentOverridesCss(
    useCascadeLayers: Boolean = true,
): String {
    val core = """
        :where(#an-book-content) {
          padding-top: var(--an-reader-padding-top);
          padding-bottom: var(--an-reader-padding-bottom);
          padding-left: var(--an-reader-padding-left);
          padding-right: var(--an-reader-padding-right);
          background: var(--an-reader-bg);
          color: var(--an-reader-fg);
        }
    """.trimIndent()
    return if (useCascadeLayers) {
        "@layer an-reader {\n$core\n}"
    } else {
        core
    }
}

internal val NOVEL_BOOK_READER_CONTENT_OVERRIDES_CSS = buildNovelBookReaderContentOverridesCss(useCascadeLayers = true)
