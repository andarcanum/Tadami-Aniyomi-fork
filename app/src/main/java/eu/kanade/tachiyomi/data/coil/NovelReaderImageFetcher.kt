package eu.kanade.tachiyomi.data.coil

import coil3.ImageLoader
import coil3.decode.DataSource
import coil3.decode.ImageSource
import coil3.disk.DiskCache
import coil3.fetch.FetchResult
import coil3.fetch.Fetcher
import coil3.fetch.SourceFetchResult
import coil3.key.Keyer
import coil3.request.Options
import eu.kanade.tachiyomi.data.download.novel.NovelChapterImageStore
import eu.kanade.tachiyomi.extension.novel.runtime.resolveUrl
import eu.kanade.tachiyomi.network.await
import okhttp3.Call
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Request
import okio.FileSystem
import okio.Path.Companion.toOkioPath
import java.io.IOException

data class NovelReaderRefererImage(
    val url: String,
    val referer: String? = null,
)

class NovelReaderRefererImageKeyer : Keyer<NovelReaderRefererImage> {
    override fun key(data: NovelReaderRefererImage, options: Options): String {
        return "novel-reader-img;${data.url};${data.referer.orEmpty()}"
    }
}

class NovelReaderRefererImageFetcher(
    private val data: NovelReaderRefererImage,
    private val options: Options,
    private val imageLoader: ImageLoader,
    private val callFactory: Lazy<Call.Factory>,
    private val downloadedImageStore: Lazy<NovelChapterImageStore?> = lazy { null },
) : Fetcher {

    override suspend fun fetch(): FetchResult {
        val referer = data.referer?.trim()?.takeIf { it.isNotBlank() }
        // Sources frequently reference images by relative paths. The referer is the page the image
        // was read from, so resolving against it is exactly what a browser does; without this the
        // relative URL used to hit HttpUrl.get and fail the whole load.
        val resolvedUrl = if (referer != null) {
            resolveUrl(data.url, referer)
        } else {
            data.url.trim()
        }

        val store = downloadedImageStore.value
        val stored = store?.let { it.findByUrl(resolvedUrl) ?: it.findByUrl(data.url) }
        if (stored != null) {
            return SourceFetchResult(
                source = ImageSource(
                    file = stored.file.toOkioPath(),
                    fileSystem = FileSystem.SYSTEM,
                ),
                mimeType = stored.mimeType,
                dataSource = DataSource.DISK,
            )
        }

        val diskCacheKey = options.diskCacheKey ?: "novel-reader-img;$resolvedUrl"
        if (options.diskCachePolicy.readEnabled) {
            readFromDiskCache(diskCacheKey)?.let { snapshot ->
                return SourceFetchResult(
                    source = ImageSource(
                        file = snapshot.data,
                        fileSystem = imageLoader.diskCache!!.fileSystem,
                        diskCacheKey = diskCacheKey,
                        closeable = snapshot,
                    ),
                    mimeType = "image/*",
                    dataSource = DataSource.DISK,
                )
            }
        }

        val httpUrl = resolvedUrl.toHttpUrlOrNull()
            ?: throw IOException("Unsupported image URL: ${data.url}")
        val request = Request.Builder()
            .url(httpUrl)
            .apply {
                if (referer != null) {
                    header("Referer", refererHeaderValue(referer))
                }
            }
            .build()

        val response = callFactory.value.newCall(request).await()
        if (!response.isSuccessful) {
            val code = response.code
            response.close()
            throw IOException("HTTP $code")
        }

        val body = response.body
        val mimeType = body.contentType()?.toString() ?: "image/*"

        if (options.diskCachePolicy.writeEnabled) {
            val diskCache = imageLoader.diskCache
            val editor = runCatching { diskCache?.openEditor(diskCacheKey) }.getOrNull()
            if (diskCache != null && editor != null) {
                val snapshot = try {
                    response.use {
                        diskCache.fileSystem.write(editor.data) {
                            writeAll(body.source())
                        }
                    }
                    editor.commitAndOpenSnapshot() ?: throw IOException("Failed to commit Coil disk cache entry")
                } catch (e: Throwable) {
                    runCatching { editor.abort() }
                    throw e
                }
                return SourceFetchResult(
                    source = ImageSource(
                        file = snapshot.data,
                        fileSystem = diskCache.fileSystem,
                        diskCacheKey = diskCacheKey,
                        closeable = snapshot,
                    ),
                    mimeType = mimeType,
                    dataSource = DataSource.NETWORK,
                )
            }
        }

        return SourceFetchResult(
            source = ImageSource(
                source = body.source(),
                fileSystem = options.fileSystem,
            ),
            mimeType = mimeType,
            dataSource = DataSource.NETWORK,
        )
    }

    private fun readFromDiskCache(key: String): DiskCache.Snapshot? {
        val diskCache = imageLoader.diskCache ?: return null
        return runCatching { diskCache.openSnapshot(key) }.getOrNull()
    }

    /**
     * HTTP header values must be ASCII: a referer with a non-ASCII (IDN) host — e.g. a cyrillic
     * domain — has to be sent in punycode, otherwise okhttp rejects the header outright and the
     * whole image load fails. Parsing through [HttpUrl] canonicalizes the host exactly like the
     * URL above.
     */
    private fun refererHeaderValue(referer: String): String {
        val trimmed = referer.trim().trimEnd('/')
        val ascii = trimmed.toHttpUrlOrNull()?.toString()?.trimEnd('/') ?: trimmed
        return "$ascii/"
    }

    class Factory(
        private val callFactoryLazy: Lazy<Call.Factory>,
        private val downloadedImageStoreLazy: Lazy<NovelChapterImageStore?> = lazy { null },
    ) : Fetcher.Factory<NovelReaderRefererImage> {
        override fun create(
            data: NovelReaderRefererImage,
            options: Options,
            imageLoader: ImageLoader,
        ): Fetcher {
            return NovelReaderRefererImageFetcher(
                data = data,
                options = options,
                imageLoader = imageLoader,
                callFactory = callFactoryLazy,
                downloadedImageStore = downloadedImageStoreLazy,
            )
        }
    }
}
