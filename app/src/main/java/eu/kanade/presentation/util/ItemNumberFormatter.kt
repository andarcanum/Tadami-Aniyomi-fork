package eu.kanade.presentation.util

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols

private val formatter = ThreadLocal.withInitial {
    DecimalFormat(
        "#.###",
        DecimalFormatSymbols().apply { decimalSeparator = '.' },
    )
}

fun formatChapterNumber(chapterNumber: Double): String {
    return formatter.get()!!.format(chapterNumber)
}

fun formatEpisodeNumber(episodeNumber: Double): String {
    return formatter.get()!!.format(episodeNumber)
}

fun formatRecognizedChapterNumberOrNull(chapterNumber: Double?): String? {
    if (chapterNumber == null || !chapterNumber.isFinite() || chapterNumber < 0.0) return null
    return formatChapterNumber(chapterNumber)
}

fun formatRecognizedEpisodeNumberOrNull(episodeNumber: Double?): String? {
    if (episodeNumber == null || !episodeNumber.isFinite() || episodeNumber < 0.0) return null
    return formatEpisodeNumber(episodeNumber)
}
