package eu.kanade.tachiyomi.data.download.novel

import eu.kanade.tachiyomi.data.coil.resolveNovelPluginImagePayload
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
import logcat.LogPriority
import logcat.logcat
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
import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.coroutineContext

data class NovelChapterImageDownloadResult(
    val totalImages: Int,
    val downloadedImages: Int,
    val hasReadableText: Boolean,
)

internal data class ExtractedChapterImages(
    val urls: List<String>,
    val hasReadableText: Boolean,
    val groups: List<List<String>> = urls.map { listOf(it) },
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

    private val downloadSemaphore = Semaphore(maxConcurrentImages.coerceAtLeast(1))

    internal fun mightContainImages(rawText: String): Boolean = mightContainNovelImages(rawText)

    internal fun extractChapterImages(
        rawText: String,
        chapterWebUrl: String?,
        novelUrl: String,
        pluginSite: String?,
        chapterName: String? = null,
    ): ExtractedChapterImages {
        val normalizedHtml = rawText.normalizeStructuredChapterPayload()
        val doc = Jsoup.parse(normalizedHtml)
        val primaryUrls = mutableListOf<String>()
        val groups = mutableListOf<List<String>>()
        val seenPrimaryCanonicals = linkedSetOf<String>()

        doc.select("picture, img, source, image").forEach { element ->
            val tag = element.tagName().lowercase(Locale.US)
            if ((tag == "img" || tag == "source") &&
                element.parents().any { it.tagName().equals("picture", ignoreCase = true) }
            ) {
                return@forEach
            }
            if (tag == "source") {
                val parentTag = element.parent()?.tagName()?.lowercase(Locale.US)
                if (parentTag == "video" || parentTag == "audio") return@forEach
            }

            val rawCandidates = if (tag == "picture") {
                collectPictureCandidates(element)
            } else {
                collectElementImageCandidates(element)
            }
            val resolvedByCanonical = LinkedHashMap<String, ImageUrlCandidate>()
            rawCandidates.forEach { candidate ->
                val resolvedUrl = resolveContentResourceUrl(
                    rawUrl = candidate.url,
                    chapterWebUrl = chapterWebUrl,
                    novelUrl = novelUrl,
                    pluginSite = pluginSite,
                ) ?: return@forEach
                val isSupportedScheme = resolvedUrl.startsWith("http://", ignoreCase = true) ||
                    resolvedUrl.startsWith("https://", ignoreCase = true) ||
                    NovelPluginImage.isSupported(resolvedUrl)
                if (!isSupportedScheme) return@forEach
                val canonical = NovelChapterImageStore.canonicalizeImageUrl(resolvedUrl)
                if (canonical.isEmpty()) return@forEach
                val resolvedCandidate = candidate.copy(url = resolvedUrl)
                val existing = resolvedByCanonical[canonical]
                if (existing == null ||
                    (
                        existing.width == null && existing.density == null &&
                            (candidate.width != null || candidate.density != null)
                        )
                ) {
                    resolvedByCanonical[canonical] = resolvedCandidate
                }
            }
            if (resolvedByCanonical.isEmpty()) return@forEach

            val primaryCanonical = resolvedByCanonical.keys.first()
            if (!seenPrimaryCanonicals.add(primaryCanonical)) return@forEach
            primaryUrls += resolvedByCanonical.getValue(primaryCanonical).url
            groups += orderGroupCandidatesForDownload(resolvedByCanonical.values.toList())
        }

        val cleanedText = stripInvisibleWhitespace(doc.body().text())
        val cleanedTitle = chapterName?.let(::stripInvisibleWhitespace).orEmpty()
        val hasReadableText = cleanedText.isNotEmpty() &&
            !(cleanedTitle.isNotEmpty() && cleanedText.equals(cleanedTitle, ignoreCase = true))
        return ExtractedChapterImages(
            urls = primaryUrls,
            hasReadableText = hasReadableText,
            groups = groups,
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
            chapterName = chapter.name,
        )
        if (extracted.groups.isEmpty()) {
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
        val siteRefererHeaders = pluginSite
            ?.let(::originRefererValue)
            ?.let { mapOf("Referer" to it) }
            .orEmpty()

        val storedHashes = Collections.synchronizedSet(linkedSetOf<String>())
        val pinnedHashes = Collections.synchronizedList(mutableListOf<String>())
        val downloadedGroupCount = AtomicInteger(0)
        fun pinHash(hash: String) {
            if (hash.isNotBlank()) {
                imageStore.pinInFlight(hash)
                pinnedHashes.add(hash)
            }
        }
        fun recordGroupSuccess(group: List<String>, targetHash: String) {
            pinHash(targetHash)
            storedHashes.add(targetHash)
            group.forEach { url ->
                val urlHash = imageStore.hashForUrl(url)
                if (urlHash != targetHash) {
                    pinHash(urlHash)
                    imageStore.putAlias(url, targetHash)?.let { storedHashes.add(it) }
                }
            }
            downloadedGroupCount.incrementAndGet()
        }
        try {
            val completed = withTimeoutOrNull(totalImagesTimeoutMillis) {
                coroutineScope {
                    extracted.groups.map { group ->
                        async {
                            downloadSemaphore.withPermit {
                                coroutineContext.ensureActive()
                                val cachedHashes = group.firstNotNullOfOrNull { url ->
                                    imageStore.pinStoredHashes(url)
                                }
                                if (cachedHashes != null) {
                                    pinnedHashes.addAll(cachedHashes)
                                    storedHashes.addAll(cachedHashes)
                                    recordGroupSuccess(group, cachedHashes.first())
                                    return@withPermit
                                }
                                for (url in group) {
                                    coroutineContext.ensureActive()
                                    pinHash(imageStore.hashForUrl(url))
                                    val targetHash = downloadSingleImage(
                                        url = url,
                                        headers = mergedHeaders,
                                        fallbackHeaders = siteRefererHeaders,
                                        onPinned = { hashes -> pinnedHashes.addAll(hashes) },
                                    )
                                    if (targetHash != null) {
                                        recordGroupSuccess(group, targetHash)
                                        break
                                    }
                                }
                            }
                        }
                    }.awaitAll()
                }
            }
            val downloadedImages = downloadedGroupCount.get()
            if (completed == null) {
                logcat(LogPriority.WARN) {
                    "Novel chapter images timed out after ${totalImagesTimeoutMillis}ms: " +
                        "novel=${novel.id}, chapter=${chapter.id}, " +
                        "downloaded=$downloadedImages/${extracted.groups.size}"
                }
            }
            coroutineContext.ensureActive()

            val finalHashes = synchronized(storedHashes) { storedHashes.toSet() }
            imageStore.replaceChapterRefs(novel.id, chapter.id, finalHashes)
            return NovelChapterImageDownloadResult(
                totalImages = extracted.groups.size,
                downloadedImages = downloadedImages,
                hasReadableText = extracted.hasReadableText,
            )
        } finally {
            imageStore.unpinInFlight(synchronized(pinnedHashes) { pinnedHashes.toList() })
        }
    }

    private suspend fun downloadSingleImage(
        url: String,
        headers: Map<String, String>,
        fallbackHeaders: Map<String, String> = emptyMap(),
        onPinned: (List<String>) -> Unit = {},
    ): String? {
        imageStore.pinStoredHashes(url)?.let { hashes ->
            onPinned(hashes)
            return hashes.first()
        }

        return try {
            if (NovelPluginImage.isSupported(url)) {
                val payload = withTimeout(perImageTimeoutMillis) {
                    resolveNovelPluginImagePayload(
                        url = url,
                        resolver = pluginImageResolver,
                    )
                }
                if (payload == null) {
                    logcat(LogPriority.WARN) { "Novel plugin image resolve returned null: $url" }
                    return null
                }
                if (payload.bytes.isEmpty() || !isValidImagePayload(payload.bytes, payload.mimeType)) {
                    logcat(LogPriority.WARN) { "Novel plugin image returned invalid payload: $url" }
                    return null
                }
                val mimeType = resolveImageMimeType(
                    bytes = payload.bytes,
                    headerContentType = payload.mimeType,
                    url = url,
                )
                imageStore.putImage(url = url, bytes = payload.bytes, mimeType = mimeType)
            } else {
                val headerAttempts = linkedSetOf(headers)
                if (fallbackHeaders.isNotEmpty() || headers.isNotEmpty()) {
                    headerAttempts.add(fallbackHeaders)
                }
                if (headers.isNotEmpty() && fallbackHeaders.isNotEmpty()) {
                    headerAttempts.add(emptyMap())
                }
                val fetched = withTimeout(perImageTimeoutMillis) {
                    var resolved: FetchedChapterImage? = null
                    for (attemptHeaders in headerAttempts) {
                        when (val outcome = fetchHttpImageWithRetry(url = url, headers = attemptHeaders)) {
                            is HttpFetchOutcome.Success -> {
                                resolved = outcome.image
                                break
                            }
                            HttpFetchOutcome.TryFallbackHeaders -> continue
                            HttpFetchOutcome.GiveUp -> break
                        }
                    }
                    resolved
                }
                if (fetched == null) {
                    logcat(LogPriority.WARN) { "Novel chapter image download failed: $url" }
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
            logcat(LogPriority.WARN) { "Novel chapter image download timed out: $url" }
            null
        } catch (e: Throwable) {
            logcat(LogPriority.WARN) { "Novel chapter image download threw for $url: $e" }
            null
        }
    }

    private suspend fun fetchHttpImageWithRetry(
        url: String,
        headers: Map<String, String>,
    ): HttpFetchOutcome {
        repeat(MAX_HTTP_ATTEMPTS) { attempt ->
            coroutineContext.ensureActive()
            try {
                if (httpImageFetcher != null) {
                    val fetched = httpImageFetcher.invoke(url, headers)
                    return if (fetched != null && isValidImagePayload(fetched.bytes, fetched.mimeType)) {
                        HttpFetchOutcome.Success(fetched)
                    } else {
                        HttpFetchOutcome.TryFallbackHeaders
                    }
                }
                return fetchHttpImageDefault(url, headers)
            } catch (e: RetryableHttpStatusException) {
                if (attempt < MAX_HTTP_ATTEMPTS - 1) {
                    delay(HTTP_RETRY_DELAY_MS * (attempt + 1) * (attempt + 1))
                } else {
                    return HttpFetchOutcome.GiveUp
                }
            } catch (e: IOException) {
                if (attempt < MAX_HTTP_ATTEMPTS - 1) {
                    delay(HTTP_RETRY_DELAY_MS * (attempt + 1) * (attempt + 1))
                } else {
                    return HttpFetchOutcome.GiveUp
                }
            }
        }
        return HttpFetchOutcome.GiveUp
    }

    private suspend fun fetchHttpImageDefault(
        url: String,
        headers: Map<String, String>,
    ): HttpFetchOutcome {
        val client = networkHelper?.client ?: return HttpFetchOutcome.GiveUp
        val httpUrl = url.toHttpUrlOrNull() ?: return HttpFetchOutcome.GiveUp
        val request = Request.Builder()
            .url(httpUrl)
            .apply {
                headers.forEach { (key, value) ->
                    runCatching { header(key, value) }
                }
            }
            .build()

        client.newCall(request).await().use { response ->
            if (!response.isSuccessful) {
                logcat(LogPriority.DEBUG) { "Novel image HTTP ${response.code} for $url" }
                if (response.code == 429 || response.code in 500..599) {
                    throw RetryableHttpStatusException(response.code)
                }
                return if (response.code == 401 || response.code == 403) {
                    HttpFetchOutcome.TryFallbackHeaders
                } else {
                    HttpFetchOutcome.GiveUp
                }
            }
            val body = response.body
            val contentLength = body.contentLength()
            if (contentLength > MAX_IMAGE_BYTES) return HttpFetchOutcome.GiveUp
            val bytes = body.byteStream().use { stream ->
                stream.readBytesWithLimit(MAX_IMAGE_BYTES)
            } ?: return HttpFetchOutcome.GiveUp
            if (bytes.isEmpty()) return HttpFetchOutcome.TryFallbackHeaders
            val headerMime = body.contentType()?.toString().orEmpty()
            if (!isValidImagePayload(bytes, headerMime)) {
                logcat(LogPriority.WARN) {
                    "Novel image rejected non-image payload (contentType=$headerMime): $url"
                }
                return HttpFetchOutcome.TryFallbackHeaders
            }
            return HttpFetchOutcome.Success(
                FetchedChapterImage(
                    bytes = bytes,
                    mimeType = headerMime,
                ),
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
                val safeValue = if (normalizedKey.equals("Referer", ignoreCase = true)) {
                    pageRefererValue(normalizedValue) ?: return@forEach
                } else {
                    normalizedValue
                }
                merged[normalizedKey] = safeValue
            }
        }
        val hasReferer = merged.keys.any { it.equals("Referer", ignoreCase = true) }
        if (!hasReferer && !fallbackReferer.isNullOrBlank()) {
            pageRefererValue(fallbackReferer)?.let { safeReferer ->
                merged["Referer"] = safeReferer
            }
        }
        return merged
    }

    private fun pageRefererValue(referer: String): String? {
        val trimmed = referer.trim()
        if (trimmed.isBlank()) return null
        return trimmed.toHttpUrlOrNull()
            ?.newBuilder()
            ?.fragment(null)
            ?.build()
            ?.toString()
    }

    private fun originRefererValue(referer: String): String? {
        val trimmed = referer.trim().trimEnd('/')
        if (trimmed.isBlank()) return null
        val parsed = trimmed.toHttpUrlOrNull() ?: return null
        return parsed.newBuilder()
            .encodedPath("/")
            .query(null)
            .fragment(null)
            .build()
            .toString()
    }

    private data class ImageUrlCandidate(
        val url: String,
        val width: Int? = null,
        val density: Double? = null,
        val exotic: Boolean = false,
        val order: Int = 0,
    )

    private fun collectPictureCandidates(picture: Element): List<ImageUrlCandidate> {
        val result = mutableListOf<ImageUrlCandidate>()
        var order = 0
        picture.select("source, img").forEach { child ->
            if (child.tagName().equals("source", ignoreCase = true)) {
                val parentTag = child.parent()?.tagName()?.lowercase(Locale.US)
                if (parentTag == "video" || parentTag == "audio") return@forEach
            }
            collectElementImageCandidates(child, startOrder = order).forEach { candidate ->
                result += candidate
                order = candidate.order + 1
            }
        }
        return result
    }

    private fun collectElementImageCandidates(
        element: Element,
        startOrder: Int = 0,
    ): List<ImageUrlCandidate> {
        val result = mutableListOf<ImageUrlCandidate>()
        var order = startOrder
        val directCandidates = listOf(
            element.attr("src"),
            element.attr("data-src"),
            element.attr("data-original"),
            element.attr("data-lazy-src"),
            element.attr("data-url"),
            element.attr("href"),
            element.attr("xlink:href"),
        )
            .asSequence()
            .map { it.trim() }
            .filter { it.isNotBlank() && !isPlaceholderImageUrl(it) }
            .toList()
        val elementTypeExotic = element.tagName().equals("source", ignoreCase = true) &&
            isExoticImageMimeType(element.attr("type"))
        directCandidates.firstOrNull()?.let { url ->
            result += ImageUrlCandidate(
                url = url,
                exotic = elementTypeExotic || isExoticImageUrl(url),
                order = order++,
            )
        }

        val srcSet = element.attr("srcset")
            .ifBlank { element.attr("data-srcset") }
            .trim()
        if (srcSet.isNotBlank()) {
            parseSrcSetCandidates(srcSet).forEach { (url, descriptor) ->
                val trimmed = url.trim()
                if (trimmed.isNotEmpty() && !isPlaceholderImageUrl(trimmed)) {
                    val width = parseWidthDescriptor(descriptor)
                    val density = if (width == null) parseDensityDescriptor(descriptor) else null
                    result += ImageUrlCandidate(
                        url = trimmed,
                        width = width,
                        density = density,
                        exotic = elementTypeExotic || isExoticImageUrl(trimmed),
                        order = order++,
                    )
                }
            }
        }
        return result
    }

    private fun orderGroupCandidatesForDownload(candidates: List<ImageUrlCandidate>): List<String> {
        if (candidates.size <= 1) return candidates.map { it.url }
        val (exotic, standard) = candidates.partition { it.exotic }
        val ordered = mutableListOf<ImageUrlCandidate>()
        if (standard.isNotEmpty()) {
            val withWidth = standard.filter { it.width != null }
            val withDensity = standard.filter { it.density != null }
            val optimal = when {
                withWidth.isNotEmpty() -> {
                    withWidth.filter { it.width!! >= TARGET_SRCSET_WIDTH_PX }
                        .minByOrNull { it.width!! }
                        ?: withWidth.maxByOrNull { it.width!! }
                }
                withDensity.isNotEmpty() -> {
                    withDensity.filter { it.density!! <= MAX_PREFERRED_DENSITY }
                        .maxByOrNull { it.density!! }
                        ?: withDensity.maxByOrNull { it.density!! }
                }
                else -> standard.first()
            }
            if (optimal != null) ordered += optimal
            val remaining = standard.filterNot { it === optimal }
            val sortedDescriptors = remaining
                .filter { it.width != null || it.density != null }
                .sortedWith(
                    compareByDescending<ImageUrlCandidate> { it.width ?: Int.MIN_VALUE }
                        .thenByDescending { it.density ?: Double.NEGATIVE_INFINITY }
                        .thenBy { it.order },
                )
            ordered += sortedDescriptors
            ordered += remaining.filter { it.width == null && it.density == null }.sortedBy { it.order }
        }
        ordered += exotic.sortedBy { it.order }
        return ordered.map { it.url }
    }

    private fun parseWidthDescriptor(descriptor: String): Int? {
        val trimmed = descriptor.trim().lowercase(Locale.US)
        if (!trimmed.endsWith("w")) return null
        return trimmed.dropLast(1).toIntOrNull()?.takeIf { it > 0 }
    }

    private fun parseDensityDescriptor(descriptor: String): Double? {
        val trimmed = descriptor.trim().lowercase(Locale.US)
        if (!trimmed.endsWith("x")) return null
        return trimmed.dropLast(1).toDoubleOrNull()?.takeIf { it > 0.0 && it.isFinite() }
    }

    private fun isExoticImageUrl(url: String): Boolean {
        val path = url.substringBefore('?').substringBefore('#').lowercase(Locale.US)
        return path.endsWith(".jxl") ||
            path.endsWith(".avif") ||
            path.endsWith(".heic") ||
            path.endsWith(".heif")
    }

    private fun isExoticImageMimeType(type: String): Boolean {
        val normalized = type.substringBefore(';').trim().lowercase(Locale.US)
        return normalized == "image/avif" ||
            normalized == "image/heic" ||
            normalized == "image/heif" ||
            normalized == "image/jxl"
    }

    private fun isPlaceholderImageUrl(url: String): Boolean {
        return url.startsWith("data:", ignoreCase = true) ||
            url.startsWith("blob:", ignoreCase = true) ||
            url.startsWith("about:", ignoreCase = true) ||
            url.startsWith("javascript:", ignoreCase = true)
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

    private fun stripInvisibleWhitespace(text: String): String {
        return text.replace(INVISIBLE_WHITESPACE_REGEX, " ").trim()
    }

    private fun isValidImagePayload(bytes: ByteArray, contentType: String?): Boolean {
        if (bytes.isEmpty()) return false
        if (detectMagicMimeType(bytes) != null) return true
        val normalizedType = contentType?.substringBefore(';')?.trim()?.lowercase(Locale.US).orEmpty()
        if (!normalizedType.startsWith("image/")) return false
        return !looksLikeTextErrorPayload(bytes)
    }

    private fun looksLikeTextErrorPayload(bytes: ByteArray): Boolean {
        val prefixBytes = bytes.copyOfRange(0, bytes.size.coerceAtMost(256))
        val prefix = String(prefixBytes, Charsets.UTF_8)
            .removePrefix("\uFEFF")
            .trimStart()
            .lowercase(Locale.US)
        return prefix.startsWith("<!doctype") ||
            prefix.startsWith("<html") ||
            prefix.startsWith("<?xml") ||
            prefix.startsWith("{") ||
            prefix.startsWith("[")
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
        if (bytes.size >= 4 &&
            bytes[0] == 0x00.toByte() &&
            bytes[1] == 0x00.toByte() &&
            bytes[2] == 0x01.toByte() &&
            bytes[3] == 0x00.toByte()
        ) {
            return "image/x-icon"
        }
        if (bytes.size >= 12 &&
            bytes[4] == 0x66.toByte() &&
            bytes[5] == 0x74.toByte() &&
            bytes[6] == 0x79.toByte() &&
            bytes[7] == 0x70.toByte()
        ) {
            val brand = String(bytes.copyOfRange(8, 12), Charsets.US_ASCII)
            if (brand == "heic" || brand == "heix" || brand == "mif1" || brand == "msf1") {
                return "image/heic"
            }
        }
        if (bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0x0A.toByte()) {
            return "image/jxl"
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

    private sealed interface HttpFetchOutcome {
        data class Success(val image: FetchedChapterImage) : HttpFetchOutcome
        data object TryFallbackHeaders : HttpFetchOutcome
        data object GiveUp : HttpFetchOutcome
    }

    private class RetryableHttpStatusException(val code: Int) : IOException("HTTP $code")

    companion object {
        const val DEFAULT_MAX_CONCURRENT_IMAGES = 3
        const val DEFAULT_IMAGE_TIMEOUT_MS = 20_000L
        const val DEFAULT_TOTAL_IMAGES_TIMEOUT_MS = 180_000L
        private const val MAX_IMAGE_BYTES = 20L * 1024L * 1024L
        private const val MAX_HTTP_ATTEMPTS = 3
        private const val HTTP_RETRY_DELAY_MS = 400L
        private const val DEFAULT_MIME_TYPE = "image/*"
        private const val TARGET_SRCSET_WIDTH_PX = 1080
        private const val MAX_PREFERRED_DENSITY = 3.0
        private val INVISIBLE_WHITESPACE_REGEX = Regex("[\\s\\u00A0\\u200B\\uFEFF]+")
    }
}

internal fun mightContainNovelImages(rawText: String): Boolean {
    if (rawText.isBlank()) return false
    return rawText.contains("<img", ignoreCase = true) ||
        rawText.contains("<picture", ignoreCase = true) ||
        rawText.contains("<source", ignoreCase = true) ||
        rawText.contains("<image", ignoreCase = true) ||
        looksLikeStructuredPayload(rawText)
}

internal fun extractChapterImageUrls(
    rawText: String,
    chapterWebUrl: String?,
    novelUrl: String,
    pluginSite: String?,
): List<String> {
    if (!mightContainNovelImages(rawText)) return emptyList()
    val normalizedHtml = rawText.normalizeStructuredChapterPayload()
    val doc = Jsoup.parse(normalizedHtml)
    val urlsByCanonical = LinkedHashMap<String, String>()
    doc.select("img, source, image").forEach { element ->
        if (element.tagName().equals("source", ignoreCase = true)) {
            val parentTag = element.parent()?.tagName()?.lowercase(Locale.US)
            if (parentTag == "video" || parentTag == "audio") return@forEach
        }
        val direct = listOf(
            element.attr("src"),
            element.attr("data-src"),
            element.attr("data-original"),
            element.attr("data-lazy-src"),
            element.attr("data-url"),
            element.attr("href"),
            element.attr("xlink:href"),
        )
            .asSequence()
            .map { it.trim() }
            .firstOrNull { it.isNotBlank() && !isPlaceholderNovelImageUrl(it) }
        val rawUrl = direct ?: run {
            val srcSet = element.attr("srcset").ifBlank { element.attr("data-srcset") }.trim()
            if (srcSet.isBlank()) {
                null
            } else {
                parseSrcSetCandidates(srcSet)
                    .asSequence()
                    .map { it.first.trim() }
                    .firstOrNull { it.isNotEmpty() && !isPlaceholderNovelImageUrl(it) }
            }
        } ?: return@forEach
        val resolvedUrl = resolveContentResourceUrl(
            rawUrl = rawUrl,
            chapterWebUrl = chapterWebUrl,
            novelUrl = novelUrl,
            pluginSite = pluginSite,
        ) ?: return@forEach
        val isSupported = resolvedUrl.startsWith("http://", ignoreCase = true) ||
            resolvedUrl.startsWith("https://", ignoreCase = true) ||
            NovelPluginImage.isSupported(resolvedUrl)
        if (isSupported) {
            val canonical = NovelChapterImageStore.canonicalizeImageUrl(resolvedUrl)
            if (canonical.isNotEmpty() && !urlsByCanonical.containsKey(canonical)) {
                urlsByCanonical[canonical] = resolvedUrl
            }
        }
    }
    return urlsByCanonical.values.toList()
}

private fun isPlaceholderNovelImageUrl(url: String): Boolean {
    return url.startsWith("data:", ignoreCase = true) ||
        url.startsWith("blob:", ignoreCase = true) ||
        url.startsWith("about:", ignoreCase = true) ||
        url.startsWith("javascript:", ignoreCase = true)
}

/**
 * Splits an HTML `srcset` attribute into `(url, descriptor)` pairs without breaking URLs that
 * contain commas in their path or query (e.g. Cloudinary/imgix `w_800,q_auto`).
 */
internal fun parseSrcSetCandidates(raw: String): List<Pair<String, String>> {
    val result = mutableListOf<Pair<String, String>>()
    var i = 0
    val n = raw.length
    while (i < n) {
        while (i < n && (raw[i].isWhitespace() || raw[i] == ',')) i++
        if (i >= n) break
        val urlStart = i
        while (i < n && !raw[i].isWhitespace()) i++
        var url = raw.substring(urlStart, i)
        while (url.endsWith(',')) {
            url = url.dropLast(1)
            i--
        }
        if (url.isEmpty()) continue
        if (i < n && raw[i] == ',') {
            i++
            result.add(url to "")
            continue
        }
        val descStart = i
        var inParens = false
        while (i < n) {
            val c = raw[i]
            if (c == '(') {
                inParens = true
            } else if (c == ')') {
                inParens = false
            } else if (c == ',' && !inParens) {
                break
            }
            i++
        }
        val descriptor = raw.substring(descStart, i).trim()
        result.add(url to descriptor)
        if (i < n && raw[i] == ',') i++
    }
    return result
}
