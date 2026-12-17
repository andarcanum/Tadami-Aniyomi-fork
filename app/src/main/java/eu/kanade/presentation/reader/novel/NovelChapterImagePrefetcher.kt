package eu.kanade.presentation.reader.novel

import android.content.Context
import coil3.SingletonImageLoader
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import eu.kanade.tachiyomi.data.coil.NovelReaderRefererImage
import eu.kanade.tachiyomi.source.novel.NovelPluginImage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

internal object NovelChapterImagePrefetcher {
    private val limitedDispatcher by lazy { Dispatchers.IO.limitedParallelism(2) }
    private val backgroundDispatcher by lazy { Dispatchers.IO.limitedParallelism(1) }
    internal const val MAX_BACKGROUND_IMAGES = 8
    internal const val BACKGROUND_PREFETCH_TIMEOUT_MS = 30_000L

    suspend fun prefetch(
        context: Context,
        imageModels: List<Any>,
        activeImageIndex: Int = 0,
    ) {
        if (imageModels.isEmpty()) return
        val prioritized = prioritizeChapterImageModels(imageModels, activeImageIndex)

        withContext(limitedDispatcher) {
            prioritized.map { model ->
                async {
                    prefetchSingleModel(context, model)
                }
            }.awaitAll()
        }
    }

    suspend fun prefetchBackground(
        context: Context,
        imageModels: List<Any>,
        maxImages: Int = MAX_BACKGROUND_IMAGES,
        timeoutMillis: Long = BACKGROUND_PREFETCH_TIMEOUT_MS,
    ) {
        val limit = maxImages.coerceAtLeast(0)
        if (limit == 0 || imageModels.isEmpty()) return
        val models = imageModels.distinct().take(limit)
        if (models.isEmpty()) return

        withTimeoutOrNull(timeoutMillis) {
            withContext(backgroundDispatcher) {
                models.forEach { model ->
                    prefetchSingleModel(context, model)
                }
            }
        }
    }

    private suspend fun prefetchSingleModel(
        context: Context,
        model: Any,
    ) {
        try {
            val data: Any? = when (model) {
                is NovelPluginImage -> model
                is NovelReaderRefererImage -> model
                is String -> if (NovelPluginImage.isSupported(model)) NovelPluginImage(model) else model
                else -> null
            }
            if (data != null) {
                val imageLoader = SingletonImageLoader.get(context)
                val request = ImageRequest.Builder(context)
                    .data(data)
                    .memoryCachePolicy(CachePolicy.DISABLED)
                    .build()
                imageLoader.execute(request)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            // Best-effort prefetch must not fail the reader composition.
        }
    }
}
