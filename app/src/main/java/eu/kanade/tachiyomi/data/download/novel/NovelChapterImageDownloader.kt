package eu.kanade.tachiyomi.data.download.novel

import eu.kanade.tachiyomi.network.NetworkHelper
import eu.kanade.tachiyomi.network.await
import eu.kanade.tachiyomi.source.novel.NovelImageRequestSource
import eu.kanade.tachiyomi.source.novel.NovelPluginImage
import eu.kanade.tachiyomi.source.novel.NovelPluginImagePayload
import eu.kanade.tachiyomi.source.novel.NovelPluginImageResolver
import eu.kanade.tachiyomi.source.novel.NovelSiteSource
import eu.kanade.tachiyomi.ui.reader.novel.looksLikeStructuredPayload
import eu.kanade.tachiyomi.ui.reader.novel.normalizeStructuredChapterPayload
import eu.kanade.tachiyomi.ui.reader.novel.resolveContentResourceUrl
import eu.kanade.tachiyomi.ui.reader.novel.resolveNovelChapterWebUrl
import eu.kanade.tachiyomi.ui.reader.novel.resolveNovelChapterWebUrlForSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Request
import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import tachiyomi.domain.entries.novel.model.Novel
import tachiyomi.domain.items.novelchapter.model.NovelChapter
import tachiyomi.domain.source.novel.service.NovelSourceManager
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.util.Collections
import java.util.Locale
import kotlin.coroutines.coroutineContext

data class NovelChapterImageDownloadResult(
    val totalImages: Int,
    val downloadedImages: Int,
    val hasReadableText: Boolean,
)

internal data class ExtractedChapterImages(
    val urls: List<String>,
    val hasReadableText: Boolean,
)

data class FetchedChapterImage(
    val bytes: ByteArray,
    val mimeType: String,
)

class NovelChapterImageDownloader(
    private val imageStore: NovelChapterImageStore,
    private val sourceManager: NovelSourceManager? = null,
    private val networkHelper: NetworkHelper? = runCatching { Injekt.get<NetworkHelper>() }.getOrNull(),
    private val pluginImageResolver: suspend (String) -> NovelPluginImagePayload? = NovelPluginImageResolver::resolve,
    private val httpImageFetcher: (suspend (url: String, headers: Map<String, String>) -> FetchedChapterImage?)? = null,
    private val maxConcurrentImages: Int = DEFAULT_MAX_CONCURRENT_IMAGES,
    private val perImageTimeoutMillis: Long = DEFAULT_IMAGE_TIMEOUT_MS,
    private val totalImagesTimeoutMillis: Long = DEFAULT_TOTAL_IMAGES_TIMEOUT_MS,
) {

    internal fun mightContainImages(rawText: String): Boolean {
        if (rawText.isBlank()) return false
        return rawText.contains("<img", ignoreCase = true) ||
            rawText.contains("<picture", ignoreCase = true) ||
            rawText.contains("<source", ignoreCase = true) ||
            looksLikeStructuredPayload(rawText)
    }

    internal fun extractChapterImages(
        rawText: String,
        chapterWebUrl: String?,
        novelUrl: String,
        pluginSite: String?,
    ): ExtractedChapterImages {
        val normalizedHtml = rawText.normalizeStructuredChapterPayload()
        val doc = Jsoup.parse(normalizedHtml)
        val urls = LinkedHashSet<String>()

        doc.select("img, picture, source").forEach { element ->
            val tag = element.tagName().lowercase(Locale.US)
            val targetElement = when (tag) {
                "picture" -> element.selectFirst("img") ?: element.selectFirst("source")
                "source" -> if (element.parent()?.tagName()?.equals("picture", ignoreCase = true) ==
                    true
                ) {
                    null
                } else {
                    element
                }
                else -> element
            } ?: return@forEach

            val rawUrl = parseImageUrlFromElement(targetElement) ?: return@forEach
            val resolvedUrl = resolveContentResourceUrl(
                rawUrl = rawUrl,
                chapterWebUrl = chapterWebUrl,
                novelUrl = novelUrl,
                pluginSite = pluginSite,
            ) ?: return@forEach

            val isSupportedScheme = resolvedUrl.startsWith("http://", ignoreCase = true) ||
                resolvedUrl.startsWith("https://", ignoreCase = true) ||
                NovelPluginImage.isSupported(resolvedUrl)
            if (isSupportedScheme) {
                urls.add(resolvedUrl)
            }
        }

        val hasReadableText = doc.body().text().isNotBlank()
        return ExtractedChapterImages(
            urls = urls.toList(),
            hasReadableText = hasReadableText,
        )
    }

    suspend fun downloadChapterImages(
        novel: Novel,
        chapter: NovelChapter,
        rawText: String,
    ): NovelChapterImageDownloadResult {
        if (!mightContainImages(rawText)) {
            imageStore.replaceChapterRefs(novel.id, chapter.id, emptySet())
            return NovelChapterImageDownloadResult(
                totalImages = 0,
                downloadedImages = 0,
                hasReadableText = rawText.isNotBlank(),
            )
        }

        val source = sourceManager?.get(novel.source)
        val pluginSite = (source as? NovelSiteSource)?.siteUrl
        val chapterWebUrl = if (source != null) {
            resolveNovelChapterWebUrlForSource(
                source = source,
                chapterUrl = chapter.url,
                novelUrl = novel.url,
                pluginSite = pluginSite,
            )
        } else {
            resolveNovelChapterWebUrl(
                chapterUrl = chapter.url,
                pluginSite = pluginSite,
                novelUrl = novel.url,
            )
        }

        val extracted = extractChapterImages(
            rawText = rawText,
            chapterWebUrl = chapterWebUrl,
            novelUrl = novel.url,
            pluginSite = pluginSite,
        )
        if (extracted.urls.isEmpty()) {
            imageStore.replaceChapterRefs(novel.id, chapter.id, emptySet())
            return NovelChapterImageDownloadResult(
                totalImages = 0,
                downloadedImages = 0,
                hasReadableText = extracted.hasReadableText,
            )
        }

        val sourceHeaders = runCatching {
            (source as? NovelImageRequestSource)?.getImageRequestHeaders().orEmpty()
        }.getOrDefault(emptyMap())
        val fallbackReferer = chapterWebUrl
            ?.takeIf { it.isNotBlank() }
            ?: pluginSite?.takeIf { it.isNotBlank() }
            ?: novel.url.takeIf { it.isNotBlank() }
        val mergedHeaders = buildMergedHeaders(sourceHeaders, fallbackReferer)

        val storedHashes = Collections.synchronizedSet(linkedSetOf<String>())
        val semaphore = Semaphore(maxConcurrentImages.coerceAtLeast(1))

        withTimeoutOrNull(totalImagesTimeoutMillis) {
            coroutineScope {
                extracted.urls.map { url ->
                    async {
                        semaphore.withPermit {
                            coroutineContext.ensureActive()
                            downloadSingleImage(
                                url = url,
                                headers = mergedHeaders,
                            )?.let { hash ->
                                storedHashes.add(hash)
                            }
                        }
                    }
                }.awaitAll()
            }
        }
        coroutineContext.ensureActive()

        val finalHashes = synchronized(storedHashes) { storedHashes.toSet() }
        imageStore.replaceChapterRefs(novel.id, chapter.id, finalHashes)
        return NovelChapterImageDownloadResult(
            totalImages = extracted.urls.size,
            downloadedImages = finalHashes.size,
            hasReadableText = extracted.hasReadableText,
        )
    }

    private suspend fun downloadSingleImage(
        url: String,
        headers: Map<String, String>,
    ): String? {
        if (imageStore.hasUrl(url)) {
            return imageStore.hashForUrl(url)
        }

        return try {
            if (NovelPluginImage.isSupported(url)) {
                val payload = withTimeout(perImageTimeoutMillis) {
                    pluginImageResolver(url)
                } ?: return null
                if (payload.bytes.isEmpty() || looksLikeHtmlPayload(payload.bytes, payload.mimeType)) {
                    return null
                }
                val mimeType = resolveImageMimeType(
                    bytes = payload.bytes,
                    headerContentType = payload.mimeType,
                    url = url,
                )
                imageStore.putImage(url = url, bytes = payload.bytes, mimeType = mimeType)
            } else {
                val fetched = withTimeout(perImageTimeoutMillis) {
                    fetchHttpImageWithRetry(url = url, headers = headers)
                } ?: return null
                if (fetched.bytes.isEmpty() || looksLikeHtmlPayload(fetched.bytes, fetched.mimeType)) {
                    return null
                }
                val mimeType = resolveImageMimeType(
                    bytes = fetched.bytes,
                    headerContentType = fetched.mimeType,
                    url = url,
                )
                imageStore.putImage(url = url, bytes = fetched.bytes, mimeType = mimeType)
            }
        } catch (e: CancellationException) {
            if (e !is TimeoutCancellationException) throw e
            null
        } catch (_: Throwable) {
            null
        }
    }

    private suspend fun fetchHttpImageWithRetry(
        url: String,
        headers: Map<String, String>,
    ): FetchedChapterImage? {
        repeat(MAX_HTTP_ATTEMPTS) { attempt ->
            coroutineContext.ensureActive()
            try {
                val fetched = if (httpImageFetcher != null) {
                    httpImageFetcher.invoke(url, headers)
                } else {
                    fetchHttpImageDefault(url, headers)
                }
                if (fetched != null) return fetched
                return null
            } catch (e: RetryableHttpStatusException) {
                if (attempt < MAX_HTTP_ATTEMPTS - 1) {
                    delay(HTTP_RETRY_DELAY_MS)
                } else {
                    return null
                }
            } catch (e: IOException) {
                if (attempt < MAX_HTTP_ATTEMPTS - 1) {
                    delay(HTTP_RETRY_DELAY_MS)
                } else {
                    return null
                }
            }
        }
        return null
    }

    private suspend fun fetchHttpImageDefault(
        url: String,
        headers: Map<String, String>,
    ): FetchedChapterImage? {
        val client = networkHelper?.client ?: return null
        val httpUrl = url.toHttpUrlOrNull() ?: return null
        val request = Request.Builder()
            .url(httpUrl)
            .apply {
                headers.forEach { (key, value) ->
                    header(key, value)
                }
            }
            .build()

        client.newCall(request).await().use { response ->
            if (!response.isSuccessful) {
                if (response.code == 429 || response.code in 500..599) {
                    throw RetryableHttpStatusException(response.code)
                }
                return null
            }
            val body = response.body
            val contentLength = body.contentLength()
            if (contentLength > MAX_IMAGE_BYTES) return null
            val bytes = body.byteStream().use { stream ->
                stream.readBytesWithLimit(MAX_IMAGE_BYTES)
            } ?: return null
            if (bytes.isEmpty()) return null
            val headerMime = body.contentType()?.toString().orEmpty()
            if (looksLikeHtmlPayload(bytes, headerMime)) return null
            return FetchedChapterImage(
                bytes = bytes,
                mimeType = headerMime,
            )
        }
    }

    private fun buildMergedHeaders(
        sourceHeaders: Map<String, String>,
        fallbackReferer: String?,
    ): Map<String, String> {
        val merged = LinkedHashMap<String, String>()
        sourceHeaders.forEach { (key, value) ->
            val normalizedKey = key.trim()
            val normalizedValue = value.trim()
            if (normalizedKey.isNotEmpty() && normalizedValue.isNotEmpty()) {
                merged[normalizedKey] = normalizedValue
            }
        }
        val hasReferer = merged.keys.any { it.equals("Referer", ignoreCase = true) }
        if (!hasReferer && !fallbackReferer.isNullOrBlank()) {
            refererHeaderValue(fallbackReferer)?.let { safeReferer ->
                merged["Referer"] = safeReferer
            }
        }
        return merged
    }

    private fun refererHeaderValue(referer: String): String? {
        val trimmed = referer.trim().trimEnd('/')
        if (trimmed.isBlank()) return null
        val ascii = trimmed.toHttpUrlOrNull()?.toString()?.trimEnd('/') ?: return null
        return "$ascii/"
    }

    private fun parseImageUrlFromElement(element: Element): String? {
        val candidates = listOf(
            element.attr("src"),
            element.attr("data-src"),
            element.attr("data-original"),
            element.attr("data-lazy-src"),
            element.attr("data-url"),
        )
        candidates
            .asSequence()
            .map { it.trim() }
            .firstOrNull { it.isNotBlank() }
            ?.let { return it }

        val srcSet = element.attr("srcset")
            .ifBlank { element.attr("data-srcset") }
            .trim()
        if (srcSet.isBlank()) return null
        return srcSet
            .split(',')
            .asSequence()
            .map { it.trim() }
            .firstOrNull { it.isNotBlank() }
            ?.substringBefore(' ')
            ?.trim()
    }

    private fun InputStream.readBytesWithLimit(limit: Long): ByteArray? {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        var total = 0L
        while (true) {
            val read = read(buffer)
            if (read == -1) break
            total += read
            if (total > limit) return null
            output.write(buffer, 0, read)
        }
        return output.toByteArray()
    }

    private fun looksLikeHtmlPayload(bytes: ByteArray, contentType: String?): Boolean {
        val normalizedType = contentType?.substringBefore(';')?.trim()?.lowercase(Locale.US).orEmpty()
        if (normalizedType == "text/html" || normalizedType == "application/xhtml+xml") {
            return true
        }
        val prefixBytes = bytes.copyOfRange(0, bytes.size.coerceAtMost(256))
        val prefix = String(prefixBytes, Charsets.UTF_8)
            .removePrefix("\uFEFF")
            .trimStart()
            .lowercase(Locale.US)
        return prefix.startsWith("<!doctype") || prefix.startsWith("<html")
    }

    private fun resolveImageMimeType(
        bytes: ByteArray,
        headerContentType: String?,
        url: String,
    ): String {
        detectMagicMimeType(bytes)?.let { return it }
        val normalizedHeader = headerContentType?.substringBefore(';')?.trim()?.lowercase(Locale.US)
        if (!normalizedHeader.isNullOrBlank() && normalizedHeader.startsWith("image/")) {
            return normalizedHeader
        }
        return mimeTypeFromUrl(url) ?: DEFAULT_MIME_TYPE
    }

    private fun detectMagicMimeType(bytes: ByteArray): String? {
        if (
            bytes.size >= 8 &&
            bytes[0] == 0x89.toByte() &&
            bytes[1] == 0x50.toByte() &&
            bytes[2] == 0x4E.toByte() &&
            bytes[3] == 0x47.toByte()
        ) {
            return "image/png"
        }
        if (
            bytes.size >= 3 &&
            bytes[0] == 0xFF.toByte() &&
            bytes[1] == 0xD8.toByte() &&
            bytes[2] == 0xFF.toByte()
        ) {
            return "image/jpeg"
        }
        if (
            bytes.size >= 12 &&
            bytes[0] == 0x52.toByte() &&
            bytes[1] == 0x49.toByte() &&
            bytes[2] == 0x46.toByte() &&
            bytes[3] == 0x46.toByte() &&
            bytes[8] == 0x57.toByte() &&
            bytes[9] == 0x45.toByte() &&
            bytes[10] == 0x42.toByte() &&
            bytes[11] == 0x50.toByte()
        ) {
            return "image/webp"
        }
        if (
            bytes.size >= 6 &&
            bytes[0] == 0x47.toByte() &&
            bytes[1] == 0x49.toByte() &&
            bytes[2] == 0x46.toByte()
        ) {
            return "image/gif"
        }
        if (
            bytes.size >= 12 &&
            bytes[4] == 0x66.toByte() &&
            bytes[5] == 0x74.toByte() &&
            bytes[6] == 0x79.toByte() &&
            bytes[7] == 0x70.toByte() &&
            bytes[8] == 0x61.toByte() &&
            bytes[9] == 0x76.toByte() &&
            bytes[10] == 0x69.toByte() &&
            bytes[11] == 0x66.toByte()
        ) {
            return "image/avif"
        }
        if (bytes.size >= 2 && bytes[0] == 0x42.toByte() && bytes[1] == 0x4D.toByte()) {
            return "image/bmp"
        }
        val prefix = String(bytes.copyOfRange(0, bytes.size.coerceAtMost(256)), Charsets.UTF_8)
            .removePrefix("\uFEFF")
            .trimStart()
            .lowercase(Locale.US)
        if (prefix.startsWith("<svg") || (prefix.startsWith("<?xml") && prefix.contains("<svg"))) {
            return "image/svg+xml"
        }
        return null
    }

    private fun mimeTypeFromUrl(url: String): String? {
        val ext = url.substringBefore('?')
            .substringBefore('#')
            .substringAfterLast('.', "")
            .lowercase(Locale.US)
        return when (ext) {
            "png" -> "image/png"
            "jpg", "jpeg" -> "image/jpeg"
            "webp" -> "image/webp"
            "gif" -> "image/gif"
            "avif" -> "image/avif"
            "bmp" -> "image/bmp"
            "svg" -> "image/svg+xml"
            else -> null
        }
    }

    private class RetryableHttpStatusException(val code: Int) : IOException("HTTP $code")

    companion object {
        const val DEFAULT_MAX_CONCURRENT_IMAGES = 3
        const val DEFAULT_IMAGE_TIMEOUT_MS = 20_000L
        const val DEFAULT_TOTAL_IMAGES_TIMEOUT_MS = 180_000L
        private const val MAX_IMAGE_BYTES = 20L * 1024L * 1024L
        private const val MAX_HTTP_ATTEMPTS = 2
        private const val HTTP_RETRY_DELAY_MS = 400L
        private const val DEFAULT_MIME_TYPE = "image/*"
    }
}
