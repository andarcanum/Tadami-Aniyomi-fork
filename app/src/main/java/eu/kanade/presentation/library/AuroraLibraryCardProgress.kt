package eu.kanade.presentation.library

import eu.kanade.tachiyomi.ui.reader.decodePagedChapterProgress
import eu.kanade.tachiyomi.ui.reader.decodeWebtoonScrollProgress
import eu.kanade.tachiyomi.ui.reader.novel.decodeNativeScrollProgress
import eu.kanade.tachiyomi.ui.reader.novel.decodePageReaderProgress
import eu.kanade.tachiyomi.ui.reader.novel.decodeWebScrollProgressPercent
import kotlin.math.roundToInt

private fun resolveLibraryCardProgressPercent(
    completedCount: Long,
    totalCount: Long,
    activeFraction: Float? = null,
): Int? {
    if (totalCount <= 0L) return null

    val effective = (completedCount.toDouble() + (activeFraction?.coerceIn(0f, 0.99f)?.toDouble() ?: 0.0))
        .coerceIn(0.0, totalCount.toDouble())
    return ((effective / totalCount.toDouble()) * 100.0)
        .roundToInt()
        .coerceIn(0, 100)
}

internal fun decodeMangaChapterFraction(lastPageRead: Long): Float? {
    if (lastPageRead <= 0L) return null
    decodePagedChapterProgress(lastPageRead)?.let { progress ->
        val total = progress.totalPages.coerceAtLeast(1)
        if (progress.index <= 0) return if (total == 1) 0.1f else 0f
        return ((progress.index + 1).toFloat() / total.toFloat()).coerceIn(0.01f, 0.99f)
    }
    decodeWebtoonScrollProgress(lastPageRead)?.let { progress ->
        val total = progress.totalPages?.takeIf { it > 0 } ?: return 0.25f
        val ratio = (progress.offsetRatioPpm ?: 0).toFloat() / 1_000_000f
        return ((progress.index.toFloat() + ratio.coerceIn(0f, 1f)) / total.toFloat()).coerceIn(0.01f, 0.99f)
    }
    return 0.25f
}

internal fun decodeNovelChapterFraction(lastPageRead: Long): Float? {
    if (lastPageRead <= 0L) return null
    decodePageReaderProgress(lastPageRead)?.let { progress ->
        val total = progress.totalItems.coerceAtLeast(1)
        if (progress.index <= 0) return if (total == 1) 0.1f else 0f
        return ((progress.index + 1).toFloat() / total.toFloat()).coerceIn(0.01f, 0.99f)
    }
    decodeWebScrollProgressPercent(lastPageRead)?.let { percent ->
        return if (percent <= 0) null else (percent.toFloat() / 100f).coerceIn(0.01f, 0.99f)
    }
    decodeNativeScrollProgress(lastPageRead)?.let { progress ->
        val total = progress.totalItems?.takeIf { it > 0 } ?: return 0.25f
        return ((progress.index + 1).toFloat() / total.toFloat()).coerceIn(0.01f, 0.99f)
    }
    return 0.25f
}

internal fun resolveAnimeLibraryCardProgressPercent(
    seenCount: Long,
    totalCount: Long,
    lastSecondSeen: Long = 0L,
    totalSeconds: Long = 0L,
    isActiveUnseen: Boolean = false,
): Int? {
    val activeFraction = when {
        !isActiveUnseen -> null
        lastSecondSeen > 0L && totalSeconds > 0L -> (lastSecondSeen.toFloat() / totalSeconds.toFloat()).coerceIn(
            0.01f,
            0.99f,
        )
        lastSecondSeen > 0L -> 0.25f
        else -> null
    }
    return resolveLibraryCardProgressPercent(
        completedCount = seenCount,
        totalCount = totalCount,
        activeFraction = activeFraction,
    )
}

internal fun resolveMangaLibraryCardProgressPercent(
    readCount: Long,
    totalCount: Long,
    lastPageRead: Long = 0L,
    isActiveUnread: Boolean = false,
): Int? {
    val activeFraction = if (isActiveUnread) decodeMangaChapterFraction(lastPageRead) else null
    return resolveLibraryCardProgressPercent(
        completedCount = readCount,
        totalCount = totalCount,
        activeFraction = activeFraction,
    )
}

internal fun resolveNovelLibraryCardProgressPercent(
    readCount: Long,
    totalCount: Long,
    bookFraction: Float? = null,
    lastPageRead: Long = 0L,
    isActiveUnread: Boolean = false,
): Int? {
    if (bookFraction != null) {
        return (bookFraction.coerceIn(0f, 1f) * 100f).roundToInt().coerceIn(0, 100)
    }
    val activeFraction = if (isActiveUnread) decodeNovelChapterFraction(lastPageRead) else null
    return resolveLibraryCardProgressPercent(
        completedCount = readCount,
        totalCount = totalCount,
        activeFraction = activeFraction,
    )
}
