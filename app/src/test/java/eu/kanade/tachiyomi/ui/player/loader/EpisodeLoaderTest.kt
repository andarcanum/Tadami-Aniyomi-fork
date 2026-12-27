package eu.kanade.tachiyomi.ui.player.loader

import eu.kanade.tachiyomi.animesource.model.AnimeFilterList
import eu.kanade.tachiyomi.animesource.model.AnimesPage
import eu.kanade.tachiyomi.animesource.model.Hoster
import eu.kanade.tachiyomi.animesource.model.SAnime
import eu.kanade.tachiyomi.animesource.model.SEpisode
import eu.kanade.tachiyomi.animesource.model.Video
import eu.kanade.tachiyomi.animesource.online.AnimeHttpSource
import eu.kanade.tachiyomi.animesource.online.ParsedAnimeHttpSource
import eu.kanade.tachiyomi.ui.player.controls.components.sheets.HosterState
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldNotStartWith
import io.kotest.matchers.string.shouldStartWith
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import okhttp3.Request
import okhttp3.Response
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import tachiyomi.domain.items.episode.model.Episode
import java.util.concurrent.Executors
import kotlin.coroutines.ContinuationInterceptor

@Execution(ExecutionMode.CONCURRENT)
class EpisodeLoaderTest {

    @Test
    fun `loadHosterVideos keeps preloaded legacy videos unresolved until selection`() {
        runBlocking {
            val source = object : AnimeHttpSource() {
                override val name = "Test"
                override val baseUrl = "https://example.com"
                override val lang = "en"
                override val supportsLatest = false

                override fun popularAnimeRequest(page: Int): Request = error("Not used")

                override fun popularAnimeParse(response: Response): AnimesPage = error("Not used")

                override fun latestUpdatesRequest(page: Int): Request = error("Not used")

                override fun latestUpdatesParse(response: Response): AnimesPage = error("Not used")

                override fun searchAnimeRequest(
                    page: Int,
                    query: String,
                    filters: AnimeFilterList,
                ): Request = error("Not used")

                override fun searchAnimeParse(response: Response): AnimesPage = error("Not used")

                override fun animeDetailsParse(response: Response): SAnime = error("Not used")

                override fun episodeListParse(response: Response): List<SEpisode> = error("Not used")

                override fun episodeVideoParse(response: Response): SEpisode = error("Not used")

                override fun seasonListParse(response: Response): List<SAnime> = error("Not used")

                override fun hosterListParse(response: Response): List<Hoster> = error("Not used")

                override fun videoListParse(response: Response, hoster: Hoster): List<Video> = error("Not used")

                override fun videoListParse(response: Response): List<Video> = error("Not used")

                override fun videoUrlParse(response: Response): String = error("Not used")

                override suspend fun getVideoUrl(video: Video): String = error("Should not eagerly resolve")
            }

            val unresolved = Video(
                url = "https://example.com/watch",
                quality = "1080p",
                videoUrl = "null",
            )
            val hoster = Hoster(
                hosterName = "AniStar",
                videoList = listOf(unresolved),
            )

            val state = EpisodeLoader.loadHosterVideos(source, hoster)
                .shouldBeInstanceOf<HosterState.Ready>()

            state.videoList.single().videoUrl shouldBe "null"
            state.videoList.single().url shouldBe "https://example.com/watch"
        }
    }

    @Test
    fun `loadHosterVideos returns HosterState Error when hoster exceeds timeout`() = runTest {
        val slowSource = object : AnimeHttpSource() {
            override val name = "SlowTest"
            override val baseUrl = "https://example.com"
            override val lang = "en"
            override val supportsLatest = false

            override fun popularAnimeRequest(page: Int): Request = error("Not used")

            override fun popularAnimeParse(response: Response): AnimesPage = error("Not used")

            override fun latestUpdatesRequest(page: Int): Request = error("Not used")

            override fun latestUpdatesParse(response: Response): AnimesPage = error("Not used")

            override fun searchAnimeRequest(
                page: Int,
                query: String,
                filters: AnimeFilterList,
            ): Request = error("Not used")

            override fun searchAnimeParse(response: Response): AnimesPage = error("Not used")

            override fun animeDetailsParse(response: Response): SAnime = error("Not used")

            override fun episodeListParse(response: Response): List<SEpisode> = error("Not used")

            override fun episodeVideoParse(response: Response): SEpisode = error("Not used")

            override fun seasonListParse(response: Response): List<SAnime> = error("Not used")

            override fun hosterListParse(response: Response): List<Hoster> = error("Not used")

            override fun videoListParse(response: Response, hoster: Hoster): List<Video> = error("Not used")

            override fun videoListParse(response: Response): List<Video> = error("Not used")

            override fun videoUrlParse(response: Response): String = error("Not used")

            override suspend fun getVideoList(hoster: Hoster): List<Video> {
                delay(5_000L)
                return emptyList()
            }
        }

        val hoster = Hoster(
            hosterName = "StalledHoster",
            videoList = null,
        )

        val state = EpisodeLoader.loadHosterVideos(
            source = slowSource,
            hoster = hoster,
            timeoutMs = 50L,
        )
        state.shouldBeInstanceOf<HosterState.Error>()
        state.name shouldBe "StalledHoster"
    }

    @Test
    fun `getHostersOnHttp dispatches hoster-capable source and child coroutineScope off caller thread onto IO`() {
        var callerThreadName: String? = null
        var outerThreadName: String? = null
        var innerThreadName: String? = null
        var outerInterceptor: ContinuationInterceptor? = null
        var innerInterceptor: ContinuationInterceptor? = null

        val source = object : AnimeHttpSource() {
            override val name = "HosterTest"
            override val baseUrl = "https://example.com"
            override val lang = "en"
            override val supportsLatest = false

            override fun popularAnimeRequest(page: Int): Request = error("Not used")

            override fun popularAnimeParse(response: Response): AnimesPage = error("Not used")

            override fun latestUpdatesRequest(page: Int): Request = error("Not used")

            override fun latestUpdatesParse(response: Response): AnimesPage = error("Not used")

            override fun searchAnimeRequest(
                page: Int,
                query: String,
                filters: AnimeFilterList,
            ): Request = error("Not used")

            override fun searchAnimeParse(response: Response): AnimesPage = error("Not used")

            override fun animeDetailsParse(response: Response): SAnime = error("Not used")

            override fun episodeListParse(response: Response): List<SEpisode> = error("Not used")

            override fun episodeVideoParse(response: Response): SEpisode = error("Not used")

            override fun seasonListParse(response: Response): List<SAnime> = error("Not used")

            override fun hosterListParse(response: Response): List<Hoster> = error("Not used")

            override fun videoListParse(response: Response, hoster: Hoster): List<Video> = error("Not used")

            override fun videoListParse(response: Response): List<Video> = error("Not used")

            override fun videoUrlParse(response: Response): String = error("Not used")

            override suspend fun getHosterList(episode: SEpisode): List<Hoster> {
                outerThreadName = Thread.currentThread().name
                outerInterceptor = currentCoroutineContext()[ContinuationInterceptor]
                return coroutineScope {
                    async {
                        innerThreadName = Thread.currentThread().name
                        innerInterceptor = currentCoroutineContext()[ContinuationInterceptor]
                        listOf(
                            Hoster(
                                hosterName = "Default",
                                videoList = listOf(
                                    Video(videoUrl = "https://example.com/v.m3u8", videoTitle = "1080p"),
                                ),
                            ),
                        )
                    }.await()
                }
            }
        }

        val hosters = Executors.newSingleThreadExecutor { Thread(it, "fake-main-thread") }
            .asCoroutineDispatcher()
            .use { fakeMain ->
                runBlocking(fakeMain) {
                    callerThreadName = Thread.currentThread().name
                    EpisodeLoader.getHostersOnHttp(Episode.create(), source)
                }
            }

        callerThreadName!! shouldStartWith "fake-main-thread"
        outerThreadName!! shouldNotStartWith "fake-main-thread"
        innerThreadName!! shouldNotStartWith "fake-main-thread"
        outerInterceptor shouldBe Dispatchers.IO
        innerInterceptor shouldBe Dispatchers.IO
        hosters.size shouldBe 1
    }

    @Test
    fun `getHostersOnHttp dispatches legacy videoList source off caller thread onto IO`() {
        var callerThreadName: String? = null
        var sourceThreadName: String? = null
        var sourceInterceptor: ContinuationInterceptor? = null

        val source = object : ParsedAnimeHttpSource() {
            override val name = "LegacyVideoTest"
            override val baseUrl = "https://example.com"
            override val lang = "en"
            override val supportsLatest = false

            override fun popularAnimeRequest(page: Int): Request = error("Not used")

            override fun popularAnimeSelector(): String = error("Not used")

            override fun popularAnimeFromElement(element: Element): SAnime = error("Not used")

            override fun popularAnimeNextPageSelector(): String? = error("Not used")

            override fun latestUpdatesRequest(page: Int): Request = error("Not used")

            override fun latestUpdatesSelector(): String = error("Not used")

            override fun latestUpdatesFromElement(element: Element): SAnime = error("Not used")

            override fun latestUpdatesNextPageSelector(): String? = error("Not used")

            override fun searchAnimeRequest(
                page: Int,
                query: String,
                filters: AnimeFilterList,
            ): Request = error("Not used")

            override fun searchAnimeSelector(): String = error("Not used")

            override fun searchAnimeFromElement(element: Element): SAnime = error("Not used")

            override fun searchAnimeNextPageSelector(): String? = error("Not used")

            override fun animeDetailsParse(document: Document): SAnime = error("Not used")

            override fun episodeListSelector(): String = error("Not used")

            override fun episodeFromElement(element: Element): SEpisode = error("Not used")

            override fun episodeVideoParse(response: Response): SEpisode = error("Not used")

            override fun seasonListSelector(): String = error("Not used")

            override fun seasonFromElement(element: Element): SAnime = error("Not used")

            override fun hosterListSelector(): String = error("Not used")

            override fun hosterFromElement(element: Element): Hoster = error("Not used")

            override fun videoListSelector(): String = error("Not used")

            override fun videoFromElement(element: Element): Video = error("Not used")

            override fun videoListParse(response: Response, hoster: Hoster): List<Video> = error("Not used")

            override fun videoUrlParse(document: Document): String = error("Not used")

            override suspend fun getVideoList(episode: SEpisode): List<Video> {
                sourceThreadName = Thread.currentThread().name
                sourceInterceptor = currentCoroutineContext()[ContinuationInterceptor]
                return listOf(Video(videoUrl = "https://example.com/v.m3u8", videoTitle = "1080p"))
            }
        }

        val hosters = Executors.newSingleThreadExecutor { Thread(it, "fake-main-thread") }
            .asCoroutineDispatcher()
            .use { fakeMain ->
                runBlocking(fakeMain) {
                    callerThreadName = Thread.currentThread().name
                    EpisodeLoader.getHostersOnHttp(Episode.create(), source)
                }
            }

        callerThreadName!! shouldStartWith "fake-main-thread"
        sourceThreadName!! shouldNotStartWith "fake-main-thread"
        sourceInterceptor shouldBe Dispatchers.IO
        hosters.size shouldBe 1
    }

    @Test
    fun `loadHosterVideos dispatches getVideoList off caller thread onto IO`() {
        var callerThreadName: String? = null
        var sourceThreadName: String? = null
        var sourceInterceptor: ContinuationInterceptor? = null

        val source = object : AnimeHttpSource() {
            override val name = "HosterVideoTest"
            override val baseUrl = "https://example.com"
            override val lang = "en"
            override val supportsLatest = false

            override fun popularAnimeRequest(page: Int): Request = error("Not used")

            override fun popularAnimeParse(response: Response): AnimesPage = error("Not used")

            override fun latestUpdatesRequest(page: Int): Request = error("Not used")

            override fun latestUpdatesParse(response: Response): AnimesPage = error("Not used")

            override fun searchAnimeRequest(
                page: Int,
                query: String,
                filters: AnimeFilterList,
            ): Request = error("Not used")

            override fun searchAnimeParse(response: Response): AnimesPage = error("Not used")

            override fun animeDetailsParse(response: Response): SAnime = error("Not used")

            override fun episodeListParse(response: Response): List<SEpisode> = error("Not used")

            override fun episodeVideoParse(response: Response): SEpisode = error("Not used")

            override fun seasonListParse(response: Response): List<SAnime> = error("Not used")

            override fun hosterListParse(response: Response): List<Hoster> = error("Not used")

            override fun videoListParse(response: Response, hoster: Hoster): List<Video> = error("Not used")

            override fun videoListParse(response: Response): List<Video> = error("Not used")

            override fun videoUrlParse(response: Response): String = error("Not used")

            override suspend fun getVideoList(hoster: Hoster): List<Video> {
                sourceThreadName = Thread.currentThread().name
                sourceInterceptor = currentCoroutineContext()[ContinuationInterceptor]
                return listOf(Video(videoUrl = "https://example.com/v.m3u8", videoTitle = "1080p"))
            }
        }

        val state = Executors.newSingleThreadExecutor { Thread(it, "fake-main-thread") }
            .asCoroutineDispatcher()
            .use { fakeMain ->
                runBlocking(fakeMain) {
                    callerThreadName = Thread.currentThread().name
                    EpisodeLoader.loadHosterVideos(
                        source = source,
                        hoster = Hoster(hosterUrl = "https://example.com/h", hosterName = "H", videoList = null),
                    )
                }
            }

        callerThreadName!! shouldStartWith "fake-main-thread"
        sourceThreadName!! shouldNotStartWith "fake-main-thread"
        sourceInterceptor shouldBe Dispatchers.IO
        state.shouldBeInstanceOf<HosterState.Ready>()
    }

    @Test
    fun `getResolvedVideo dispatches resolveVideo off caller thread onto IO`() {
        var callerThreadName: String? = null
        var resolveThreadName: String? = null
        var resolveInterceptor: ContinuationInterceptor? = null

        val source = object : AnimeHttpSource() {
            override val name = "ResolveIoTest"
            override val baseUrl = "https://example.com"
            override val lang = "en"
            override val supportsLatest = false

            override fun popularAnimeRequest(page: Int): Request = error("Not used")

            override fun popularAnimeParse(response: Response): AnimesPage = error("Not used")

            override fun latestUpdatesRequest(page: Int): Request = error("Not used")

            override fun latestUpdatesParse(response: Response): AnimesPage = error("Not used")

            override fun searchAnimeRequest(
                page: Int,
                query: String,
                filters: AnimeFilterList,
            ): Request = error("Not used")

            override fun searchAnimeParse(response: Response): AnimesPage = error("Not used")

            override fun animeDetailsParse(response: Response): SAnime = error("Not used")

            override fun episodeListParse(response: Response): List<SEpisode> = error("Not used")

            override fun episodeVideoParse(response: Response): SEpisode = error("Not used")

            override fun seasonListParse(response: Response): List<SAnime> = error("Not used")

            override fun hosterListParse(response: Response): List<Hoster> = error("Not used")

            override fun videoListParse(response: Response, hoster: Hoster): List<Video> = error("Not used")

            override fun videoListParse(response: Response): List<Video> = error("Not used")

            override fun videoUrlParse(response: Response): String = error("Not used")

            override suspend fun resolveVideo(video: Video): Video {
                resolveThreadName = Thread.currentThread().name
                resolveInterceptor = currentCoroutineContext()[ContinuationInterceptor]
                return video.copy(videoUrl = "https://example.com/resolved.m3u8", initialized = true)
            }
        }

        val resolved = Executors.newSingleThreadExecutor { Thread(it, "fake-main-thread") }
            .asCoroutineDispatcher()
            .use { fakeMain ->
                runBlocking(fakeMain) {
                    callerThreadName = Thread.currentThread().name
                    HosterLoader.getResolvedVideo(
                        source = source,
                        video = Video(
                            url = "https://example.com/watch",
                            quality = "1080p",
                            videoUrl = "null",
                        ),
                    )
                }
            }

        callerThreadName!! shouldStartWith "fake-main-thread"
        resolveThreadName!! shouldNotStartWith "fake-main-thread"
        resolveInterceptor shouldBe Dispatchers.IO
        resolved?.videoUrl shouldBe "https://example.com/resolved.m3u8"
    }

    @Test
    fun `loadHosterVideos dispatches sortVideos off caller thread onto IO even for preloaded videos`() {
        var callerThreadName: String? = null
        var sortThreadName: String? = null

        val source = object : AnimeHttpSource() {
            override val name = "SortIoTest"
            override val baseUrl = "https://example.com"
            override val lang = "en"
            override val supportsLatest = false

            override fun popularAnimeRequest(page: Int): Request = error("Not used")

            override fun popularAnimeParse(response: Response): AnimesPage = error("Not used")

            override fun latestUpdatesRequest(page: Int): Request = error("Not used")

            override fun latestUpdatesParse(response: Response): AnimesPage = error("Not used")

            override fun searchAnimeRequest(
                page: Int,
                query: String,
                filters: AnimeFilterList,
            ): Request = error("Not used")

            override fun searchAnimeParse(response: Response): AnimesPage = error("Not used")

            override fun animeDetailsParse(response: Response): SAnime = error("Not used")

            override fun episodeListParse(response: Response): List<SEpisode> = error("Not used")

            override fun episodeVideoParse(response: Response): SEpisode = error("Not used")

            override fun seasonListParse(response: Response): List<SAnime> = error("Not used")

            override fun hosterListParse(response: Response): List<Hoster> = error("Not used")

            override fun videoListParse(response: Response, hoster: Hoster): List<Video> = error("Not used")

            override fun videoListParse(response: Response): List<Video> = error("Not used")

            override fun videoUrlParse(response: Response): String = error("Not used")

            override fun List<Video>.sortVideos(): List<Video> {
                sortThreadName = Thread.currentThread().name
                return this
            }
        }

        val state = Executors.newSingleThreadExecutor { Thread(it, "fake-main-thread") }
            .asCoroutineDispatcher()
            .use { fakeMain ->
                runBlocking(fakeMain) {
                    callerThreadName = Thread.currentThread().name
                    EpisodeLoader.loadHosterVideos(
                        source = source,
                        hoster = Hoster(
                            hosterName = "Preloaded",
                            videoList = listOf(Video(videoUrl = "https://example.com/v.m3u8", videoTitle = "1080p")),
                        ),
                    )
                }
            }

        callerThreadName!! shouldStartWith "fake-main-thread"
        sortThreadName!! shouldNotStartWith "fake-main-thread"
        state.shouldBeInstanceOf<HosterState.Ready>()
    }
}
