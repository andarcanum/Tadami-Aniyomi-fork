package eu.kanade.presentation.series.anime

import tachiyomi.domain.items.episode.model.Episode
import tachiyomi.domain.library.anime.LibraryAnime
import tachiyomi.domain.progress.model.HistoryAnchor
import tachiyomi.domain.progress.model.ProgressUnit
import tachiyomi.domain.progress.model.ResolveMediaProgress
import tachiyomi.domain.progress.model.canonicalReadingOrderComparator
import tachiyomi.domain.series.anime.model.LibraryAnimeSeries

data class AnimeSeriesWatchingTarget(
    val anime: LibraryAnime,
    val episode: Episode,
)

fun resolveAnimeSeriesWatchingTarget(
    series: LibraryAnimeSeries,
    episodes: List<Pair<LibraryAnime, List<Episode>>>,
    resumeEpisodeId: Long? = null,
): AnimeSeriesWatchingTarget? {
    if (resumeEpisodeId != null) {
        val matchIndex = episodes.indexOfFirst { (anime, animeEpisodes) ->
            series.entries.any { it.id == anime.id } && animeEpisodes.any { it.id == resumeEpisodeId }
        }
        if (matchIndex >= 0) {
            val (anime, animeEpisodes) = episodes[matchIndex]
            val sortedVolume = animeEpisodes.sortedWith(animeEpisodeResumeComparator)
            val resumed = resolveAnimeResumeEpisodeFromSorted(sortedVolume, resumeEpisodeId)
            if (resumed != null && !resumed.seen) {
                return AnimeSeriesWatchingTarget(anime, resumed)
            }
            val isAtEndOfVolume = sortedVolume.lastOrNull()?.id == resumeEpisodeId
            if (isAtEndOfVolume) {
                for ((nextAnime, nextEpisodes) in episodes.drop(matchIndex + 1)) {
                    if (nextEpisodes.any { !it.seen }) {
                        val nextEpisode = resolveAnimeResumeEpisode(nextEpisodes) ?: continue
                        return AnimeSeriesWatchingTarget(nextAnime, nextEpisode)
                    }
                }
            }
            if (resumed != null) {
                return AnimeSeriesWatchingTarget(anime, resumed)
            }
        }
    }

    val activeAnime = series.activeAnime ?: return null
    val activeEntryIndex = episodes.indexOfFirst { it.first.anime.id == activeAnime.id }
        .takeIf { it >= 0 }
        ?: 0

    var fallbackTarget: AnimeSeriesWatchingTarget? = null
    for ((anime, animeEpisodes) in episodes.drop(activeEntryIndex)) {
        val episode = resolveAnimeResumeEpisode(animeEpisodes) ?: continue
        val target = AnimeSeriesWatchingTarget(
            anime = anime,
            episode = episode,
        )

        if (fallbackTarget == null) {
            fallbackTarget = target
        }

        if (animeEpisodes.any { !it.seen }) {
            return target
        }
    }

    return fallbackTarget
}

internal val animeEpisodeResumeComparator: Comparator<Episode> =
    canonicalReadingOrderComparator(
        numberSelector = { it.episodeNumber },
        sourceOrderSelector = { it.sourceOrder },
        idSelector = { it.id },
    )

internal fun resolveAnimeResumeEpisode(
    episodes: List<Episode>,
    fromEpisodeId: Long? = null,
): Episode? {
    return resolveAnimeResumeEpisodeFromSorted(
        sortedEpisodes = episodes.sortedWith(animeEpisodeResumeComparator),
        fromEpisodeId = fromEpisodeId,
    )
}

internal fun resolveAnimeResumeEpisodeFromSorted(
    sortedEpisodes: List<Episode>,
    fromEpisodeId: Long? = null,
): Episode? {
    if (sortedEpisodes.isEmpty()) return null
    val units = sortedEpisodes.map { ep ->
        val fraction = when {
            ep.seen -> 1f
            ep.lastSecondSeen > 0L && ep.totalSeconds > 0L ->
                (ep.lastSecondSeen.toFloat() / ep.totalSeconds.toFloat()).coerceIn(0.01f, 0.99f)
            ep.lastSecondSeen > 0L -> 0.01f
            else -> null
        }
        ProgressUnit(
            id = ep.id,
            number = ep.episodeNumber,
            name = ep.name,
            sourceOrder = ep.sourceOrder,
            isCompleted = ep.seen,
            itemFraction = fraction,
        )
    }
    val summary = ResolveMediaProgress.resolve(
        sortedUnits = units,
        lastHistory = fromEpisodeId?.let { HistoryAnchor(itemId = it, readAtMillis = 1L) },
    )
    val targetId = summary.activeItem?.itemId ?: return null
    return sortedEpisodes.firstOrNull { it.id == targetId }
}
