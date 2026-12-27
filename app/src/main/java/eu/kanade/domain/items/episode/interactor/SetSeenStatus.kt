package eu.kanade.domain.items.episode.interactor

import eu.kanade.domain.download.anime.interactor.DeleteEpisodeDownload
import logcat.LogPriority
import tachiyomi.core.common.util.lang.withNonCancellableContext
import tachiyomi.core.common.util.system.logcat
import tachiyomi.data.achievement.handler.AchievementEventBus
import tachiyomi.domain.achievement.model.AchievementEvent
import tachiyomi.domain.achievement.repository.ActivityDataRepository
import tachiyomi.domain.download.service.DownloadPreferences
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.entries.anime.model.AnimeUpdate
import tachiyomi.domain.entries.anime.repository.AnimeRepository
import tachiyomi.domain.history.anime.repository.AnimeHistoryRepository
import tachiyomi.domain.items.episode.model.Episode
import tachiyomi.domain.items.episode.model.EpisodeUpdate
import tachiyomi.domain.items.episode.repository.EpisodeRepository
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

class SetSeenStatus(
    private val downloadPreferences: DownloadPreferences,
    private val deleteDownload: DeleteEpisodeDownload,
    private val animeRepository: AnimeRepository,
    private val episodeRepository: EpisodeRepository,
    private val eventBus: AchievementEventBus,
    private val activityDataRepository: ActivityDataRepository = Injekt.get(),
    private val animeHistoryRepository: AnimeHistoryRepository = Injekt.get(),
) {

    private val mapper = { episode: Episode, read: Boolean ->
        EpisodeUpdate(
            seen = read,
            lastSecondSeen = if (!read) 0 else null,
            id = episode.id,
        )
    }

    suspend fun await(seen: Boolean, vararg episodes: Episode): Result = withNonCancellableContext {
        val episodesToUpdate = episodes.filter {
            when (seen) {
                true -> !it.seen
                false -> it.seen || it.lastSecondSeen > 0
            }
        }
        if (episodesToUpdate.isEmpty()) {
            return@withNonCancellableContext Result.NoEpisodes
        }

        if (!seen) {
            // Reset history BEFORE updating episodes so subscribers reacting to the episode table
            // mutation observe the cleared history immediately instead of a stale resumeEpisodeId.
            episodesToUpdate.groupBy { it.animeId }.forEach { (animeId, clearingEpisodes) ->
                val clearingIds = clearingEpisodes.mapTo(hashSetOf()) { it.id }
                val remainingEpisodes = episodeRepository.getEpisodeByAnimeId(animeId)
                if (remainingEpisodes.none { it.id !in clearingIds && (it.seen || it.lastSecondSeen > 0L) }) {
                    runCatching { animeHistoryRepository.resetHistoryByAnimeId(animeId) }
                }
            }
        }

        try {
            episodeRepository.updateAllEpisodes(
                episodesToUpdate.map { mapper(it, seen) },
            )
        } catch (e: Exception) {
            logcat(LogPriority.ERROR, e)
            return@withNonCancellableContext Result.InternalError(e)
        }

        if (seen && downloadPreferences.removeAfterMarkedAsRead().get()) {
            episodesToUpdate
                .groupBy { it.animeId }
                .forEach { (animeId, episodes) ->
                    deleteDownload.awaitAll(
                        anime = animeRepository.getAnimeById(animeId),
                        episodes = episodes.toTypedArray(),
                    )
                }
        }

        if (seen) {
            // Emit EpisodeWatched events for achievement tracking
            episodesToUpdate.forEach { episode ->
                eventBus.tryEmit(
                    AchievementEvent.EpisodeWatched(
                        animeId = episode.animeId,
                        episodeNumber = episode.episodeNumber.toInt(),
                    ),
                )
                runCatching {
                    if (eu.kanade.domain.easteregg.aurora.AuroraNight.isVeilThin()) {
                        val manager = Injekt.get<eu.kanade.domain.easteregg.aurora.AuroraHeartManager>()
                        manager.registerNightAction()
                    }
                }
            }

            // Check for anime completion
            episodesToUpdate.map { it.animeId }.distinct().forEach { animeId ->
                val allEpisodes = episodeRepository.getEpisodeByAnimeId(animeId)
                if (allEpisodes.isNotEmpty() && allEpisodes.all { it.seen }) {
                    val anime = animeRepository.getAnimeById(animeId)
                    if (anime.completedAt == null) {
                        runCatching {
                            animeRepository.updateAnime(
                                AnimeUpdate(
                                    id = animeId,
                                    completedAt = System.currentTimeMillis(),
                                ),
                            )
                        }
                    }
                    eventBus.tryEmit(AchievementEvent.AnimeCompleted(animeId))
                }
            }

            // Record watching activity for stats
            episodesToUpdate.forEach { episode ->
                activityDataRepository.recordWatching(
                    id = episode.id,
                    episodesCount = 1,
                    durationMs = 20 * 60 * 1000L, // 20 minutes estimate
                )
            }
        }

        Result.Success
    }

    suspend fun await(animeId: Long, seen: Boolean): Result = withNonCancellableContext {
        await(
            seen = seen,
            episodes = episodeRepository
                .getEpisodeByAnimeId(animeId)
                .toTypedArray(),
        )
    }

    suspend fun await(anime: Anime, seen: Boolean) =
        await(anime.id, seen)

    sealed interface Result {
        data object Success : Result
        data object NoEpisodes : Result
        data class InternalError(val error: Throwable) : Result
    }
}
