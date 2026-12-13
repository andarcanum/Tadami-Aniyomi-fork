package eu.kanade.tachiyomi.ui.player.loader

import eu.kanade.domain.items.episode.model.toSEpisode
import eu.kanade.tachiyomi.animesource.AnimeSource
import eu.kanade.tachiyomi.animesource.model.Hoster
import eu.kanade.tachiyomi.animesource.model.Hoster.Companion.toHosterList
import eu.kanade.tachiyomi.animesource.model.Video
import eu.kanade.tachiyomi.animesource.online.AnimeHttpSource
import eu.kanade.tachiyomi.animesource.online.ParsedAnimeHttpSource
import eu.kanade.tachiyomi.data.download.anime.AnimeDownloadManager
import eu.kanade.tachiyomi.ui.player.controls.components.sheets.HosterState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.items.episode.model.Episode
import tachiyomi.source.local.entries.anime.LocalAnimeSource
import tachiyomi.source.local.io.anime.LocalAnimeSourceFileSystem
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

/**
 * Loader used to retrieve the hosters for a given episode.
 */
class EpisodeLoader {
    companion object {

        /**
         * Returns a list of hosters of an [episode] based on the type of [source] used.
         *
         * @param episode the episode being parsed.
         * @param anime the anime of the episode.
         * @param source the source of the anime.
         */
        suspend fun getHosters(episode: Episode, anime: Anime, source: AnimeSource): List<Hoster> {
            return withIOContext {
                val isDownloaded = isDownload(episode, anime)
                when {
                    isDownloaded -> getHostersOnDownloaded(episode, anime, source)
                    source is AnimeHttpSource -> getHostersOnHttp(episode, source)
                    source is LocalAnimeSource -> getHostersOnLocal(episode)
                    else -> getHostersOnGeneric(episode, source)
                }
            }
        }

        /**
         * Returns true if the given [episode] is downloaded.
         *
         * @param episode the episode being parsed.
         * @param anime the anime of the episode.
         */
        fun isDownload(episode: Episode, anime: Anime): Boolean {
            val downloadManager: AnimeDownloadManager = Injekt.get()
            return downloadManager.isEpisodeDownloaded(
                episode.name,
                episode.scanlator,
                anime.title,
                anime.source,
                skipCache = true,
            )
        }

        private fun checkHasHosters(source: AnimeHttpSource): Boolean {
            var current: Class<in AnimeHttpSource> = source.javaClass
            while (true) {
                if (current == ParsedAnimeHttpSource::class.java ||
                    current == AnimeHttpSource::class.java ||
                    current == AnimeSource::class.java
                ) {
                    return false
                }
                if (current.declaredMethods.any {
                        it.name in
                            listOf("getHosterList", "hosterListRequest", "hosterListParse")
                    }
                ) {
                    return true
                }
                current = current.superclass ?: return false
            }
        }

        /**
         * Returns a list of hosters when the [episode] is online.
         *
         * @param episode the episode being parsed.
         * @param source the online source of the episode.
         */
        internal suspend fun getHostersOnHttp(episode: Episode, source: AnimeHttpSource): List<Hoster> {
            // TODO(1.6): Remove else block when dropping support for ext lib <1.6
            val hasHosters = checkHasHosters(source)
            return withIOContext {
                if (hasHosters) {
                    source.getHosterList(episode.toSEpisode())
                        .let { source.run { it.sortHosters() } }
                } else {
                    source.getVideoList(episode.toSEpisode())
                        .let { source.run { it.sortVideos() } }
                        .toHosterList()
                }
            }
        }

        /**
         * Returns a list of hosters for non-[AnimeHttpSource] implementations.
         *
         * This keeps playback resilient for wrapped/delegated sources that only implement
         * the generic [AnimeSource] API.
         */
        internal suspend fun getHostersOnGeneric(episode: Episode, source: AnimeSource): List<Hoster> {
            return withIOContext {
                runCatching {
                    source.getHosterList(episode.toSEpisode()).ifEmpty {
                        source.getVideoList(episode.toSEpisode()).toHosterList()
                    }
                }.onFailure {
                    if (it is CancellationException) throw it
                }.getOrDefault(emptyList())
            }
        }

        /**
         * Returns the hoster when the [episode] is downloaded.
         *
         * @param episode the episode being parsed.
         * @param anime the anime of the episode.
         * @param source the source of the anime.
         */
        private fun getHostersOnDownloaded(
            episode: Episode,
            anime: Anime,
            source: AnimeSource,
        ): List<Hoster> {
            val downloadManager: AnimeDownloadManager = Injekt.get()
            return try {
                val video = downloadManager.buildVideo(source, anime, episode)
                listOf(video).toHosterList()
            } catch (e: Throwable) {
                emptyList()
            }
        }

        /**
         * Returns the hoster when the [episode] is from local source.
         *
         * @param episode the episode being parsed.
         */
        private fun getHostersOnLocal(
            episode: Episode,
        ): List<Hoster> {
            return try {
                val (animeDirName, episodeName) = episode.url.split('/', limit = 2)
                val fileSystem: LocalAnimeSourceFileSystem = Injekt.get()
                val videoFile = fileSystem.getBaseDirectory()
                    ?.findFile(animeDirName)
                    ?.findFile(episodeName)
                val videoUri = videoFile!!.uri

                val video = Video(
                    videoUri.toString(),
                    "Local source: ${episode.url}",
                )
                listOf(video).toHosterList()
            } catch (e: Exception) {
                emptyList()
            }
        }

        /**
         * Returns a list of videos of a [hoster] based on the type of [source] used.
         * Note that for every type of episode except non-downloaded online, `videoList`
         * will be set to null.
         *
         * @param source the source of the anime.
         * @param hoster the hoster.
         */
        private suspend fun getVideos(source: AnimeSource, hoster: Hoster): List<Video> {
            return withIOContext {
                val videos = when {
                    // Legacy ext-lib sources can already provide grouped videos, but some of them
                    // still resolve the final stream lazily. Keep those videos as-is here and resolve
                    // only the actually selected candidate later via HosterLoader.getResolvedVideo().
                    hoster.videoList != null -> hoster.videoList!!
                    source is AnimeHttpSource -> getVideosOnHttp(source, hoster)
                    else -> getVideosOnGeneric(source, hoster)
                }

                if (source is AnimeHttpSource) {
                    source.run { videos.sortVideos() }
                } else {
                    videos
                }
            }
        }

        /**
         * Returns a list of hosters when the [episode] is online.
         *
         * @param source the online source of the episode.
         * @param hoster the hoster.
         */
        private suspend fun getVideosOnHttp(source: AnimeHttpSource, hoster: Hoster): List<Video> {
            return withIOContext {
                source.getVideoList(hoster)
                    .parseVideoUrls(source)
            }
        }

        private suspend fun getVideosOnGeneric(source: AnimeSource, hoster: Hoster): List<Video> {
            return withIOContext {
                runCatching {
                    source.getVideoList(hoster)
                }.onFailure {
                    if (it is CancellationException) throw it
                }.getOrDefault(emptyList())
            }
        }

        // TODO(1.6): Remove after ext lib bump
        private suspend fun List<Video>.parseVideoUrls(source: AnimeHttpSource): List<Video> {
            return this.map { video ->
                if (video.videoUrl != "null") return@map video

                val newVideoUrl = source.getVideoUrl(video)
                Video(
                    videoUrl = newVideoUrl,
                    videoTitle = video.videoTitle,
                    resolution = video.resolution,
                    bitrate = video.bitrate,
                    headers = video.headers,
                    preferred = video.preferred,
                    subtitleTracks = video.subtitleTracks,
                    audioTracks = video.audioTracks,
                    timestamps = video.timestamps,
                    mpvArgs = video.mpvArgs,
                    ffmpegStreamArgs = video.ffmpegStreamArgs,
                    ffmpegVideoArgs = video.ffmpegVideoArgs,
                    internalData = video.internalData,
                    initialized = video.initialized,
                ).also {
                    it.pageUrl = video.url
                    it.status = video.status
                }
            }
        }

        internal const val DEFAULT_HOSTER_TIMEOUT_MS = 15_000L

        suspend fun loadHosterVideos(
            source: AnimeSource,
            hoster: Hoster,
            force: Boolean = false,
            timeoutMs: Long = DEFAULT_HOSTER_TIMEOUT_MS,
        ): HosterState {
            if (!force && hoster.lazy) {
                return HosterState.Idle(
                    name = hoster.hosterName,
                    playerId = hoster.playerId,
                    playerLabel = hoster.playerLabel,
                    dubbingId = hoster.dubbingId,
                    dubbingLabel = hoster.dubbingLabel,
                    sortOrder = hoster.sortOrder,
                )
            }

            return try {
                val videos = withTimeout(timeoutMs) {
                    getVideos(source, hoster)
                }
                HosterState.Ready(
                    name = hoster.hosterName,
                    videoList = videos,
                    videoState = List(videos.size) { Video.State.QUEUE },
                    playerId = hoster.playerId,
                    playerLabel = hoster.playerLabel,
                    dubbingId = hoster.dubbingId,
                    dubbingLabel = hoster.dubbingLabel,
                    sortOrder = hoster.sortOrder,
                )
            } catch (_: TimeoutCancellationException) {
                HosterState.Error(
                    name = hoster.hosterName,
                    playerId = hoster.playerId,
                    playerLabel = hoster.playerLabel,
                    dubbingId = hoster.dubbingId,
                    dubbingLabel = hoster.dubbingLabel,
                    sortOrder = hoster.sortOrder,
                )
            } catch (e: Throwable) {
                if (e is CancellationException) {
                    throw e
                }

                HosterState.Error(
                    name = hoster.hosterName,
                    playerId = hoster.playerId,
                    playerLabel = hoster.playerLabel,
                    dubbingId = hoster.dubbingId,
                    dubbingLabel = hoster.dubbingLabel,
                    sortOrder = hoster.sortOrder,
                )
            }
        }
    }
}
