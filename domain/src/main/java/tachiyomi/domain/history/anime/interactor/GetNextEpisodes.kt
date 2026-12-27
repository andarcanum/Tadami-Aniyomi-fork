package tachiyomi.domain.history.anime.interactor

import tachiyomi.domain.entries.anime.interactor.GetAnime
import tachiyomi.domain.history.anime.repository.AnimeHistoryRepository
import tachiyomi.domain.items.episode.interactor.GetEpisodesByAnimeId
import tachiyomi.domain.items.episode.model.Episode
import tachiyomi.domain.items.episode.service.getEpisodeSort

class GetNextEpisodes(
    private val getEpisodesByAnimeId: GetEpisodesByAnimeId,
    private val getAnime: GetAnime,
    private val historyRepository: AnimeHistoryRepository,
) {

    suspend fun await(onlyUnseen: Boolean = true): List<Episode> {
        val history = historyRepository.getLastAnimeHistory() ?: return emptyList()
        return await(history.animeId, history.episodeId, onlyUnseen)
    }

    suspend fun await(animeId: Long, onlyUnseen: Boolean = true): List<Episode> {
        val anime = getAnime.await(animeId) ?: return emptyList()
        val episodes = getEpisodesByAnimeId.await(animeId)
            .sortedWith(getEpisodeSort(anime, sortDescending = false))

        return if (onlyUnseen) {
            episodes.filterNot { it.seen }
        } else {
            episodes
        }
    }

    suspend fun await(animeId: Long, fromEpisodeId: Long, onlyUnseen: Boolean = true): List<Episode> {
        // Resolve the anchor against the full sorted list first so a seen `fromEpisodeId`
        // does not drop out and turn `indexOfFirst` into `-1` (rewinding to skipped episode 1).
        val allEpisodes = await(animeId, onlyUnseen = false)
        val currEpisodeIndex = allEpisodes.indexOfFirst { it.id == fromEpisodeId }
        if (currEpisodeIndex < 0) {
            return if (onlyUnseen) allEpisodes.filterNot { it.seen } else allEpisodes
        }

        val fromEpisode = allEpisodes[currEpisodeIndex]
        val tail = if (!fromEpisode.seen) {
            allEpisodes.subList(currEpisodeIndex, allEpisodes.size)
        } else {
            allEpisodes.subList(currEpisodeIndex + 1, allEpisodes.size)
        }
        return if (onlyUnseen) tail.filterNot { it.seen } else tail
    }
}
