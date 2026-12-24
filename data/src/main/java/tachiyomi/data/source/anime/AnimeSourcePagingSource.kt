package tachiyomi.data.source.anime

import androidx.paging.PagingState
import eu.kanade.tachiyomi.animesource.AnimeCatalogueSource
import eu.kanade.tachiyomi.animesource.model.AnimeFilterList
import eu.kanade.tachiyomi.animesource.model.AnimesPage
import eu.kanade.tachiyomi.animesource.model.SAnime
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import logcat.LogPriority
import tachiyomi.core.common.source.IncompatibleExtensionException
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.entries.anime.interactor.NetworkToLocalAnime
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.items.episode.model.NoEpisodesException
import tachiyomi.domain.source.anime.repository.AnimeSourcePagingSourceType
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import kotlin.coroutines.cancellation.CancellationException

class AnimeSourceSearchPagingSource(
    source: AnimeCatalogueSource,
    val query: String,
    val filters: AnimeFilterList,
    requestTimeoutMillis: Long = ANIME_SOURCE_PAGE_REQUEST_TIMEOUT_MS,
) : AnimeSourcePagingSource(source, requestTimeoutMillis) {
    override suspend fun requestNextPage(currentPage: Int): AnimesPage {
        return source.getSearchAnime(currentPage, query, filters)
    }
}

class AnimeSourcePopularPagingSource(
    source: AnimeCatalogueSource,
    requestTimeoutMillis: Long = ANIME_SOURCE_PAGE_REQUEST_TIMEOUT_MS,
) : AnimeSourcePagingSource(source, requestTimeoutMillis) {
    override suspend fun requestNextPage(currentPage: Int): AnimesPage {
        return source.getPopularAnime(currentPage)
    }
}

class AnimeSourceLatestPagingSource(
    source: AnimeCatalogueSource,
    requestTimeoutMillis: Long = ANIME_SOURCE_PAGE_REQUEST_TIMEOUT_MS,
) : AnimeSourcePagingSource(source, requestTimeoutMillis) {
    override suspend fun requestNextPage(currentPage: Int): AnimesPage {
        return source.getLatestUpdates(currentPage)
    }
}

abstract class AnimeSourcePagingSource(
    protected val source: AnimeCatalogueSource,
    private val requestTimeoutMillis: Long = ANIME_SOURCE_PAGE_REQUEST_TIMEOUT_MS,
) : AnimeSourcePagingSourceType() {

    private val networkToLocalAnime: NetworkToLocalAnime = Injekt.get()

    abstract suspend fun requestNextPage(currentPage: Int): AnimesPage

    override suspend fun load(params: LoadParams<Long>): LoadResult<Long, Anime> {
        val page = params.key ?: 1

        return try {
            withIOContext {
                val animesPage = withTimeout(requestTimeoutMillis) { requestNextPage(page.toInt()) }
                when {
                    animesPage.animes.isNotEmpty() -> {
                        val domainAnimes = animesPage.animes.map { it.toDomainAnime(source.id) }
                        val savedAnimes = networkToLocalAnime.await(domainAnimes)
                        LoadResult.Page(
                            data = savedAnimes,
                            prevKey = null,
                            nextKey = if (animesPage.hasNextPage) page + 1 else null,
                        )
                    }
                    page == 1L -> throw NoEpisodesException()
                    else -> {
                        // Some sources incorrectly report that another page exists,
                        // then return an empty trailing page. Treat that as the end
                        // of pagination instead of surfacing a false "no results" error.
                        LoadResult.Page(
                            data = emptyList(),
                            prevKey = null,
                            nextKey = null,
                        )
                    }
                }
            }
        } catch (e: TimeoutCancellationException) {
            logcat(LogPriority.WARN, e) {
                "Timed out loading page $page from ${source.name} (${source.id})"
            }
            LoadResult.Error(e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: LinkageError) {
            // An extension compiled against different app APIs: contain it as a load error for
            // this source instead of letting the LinkageError kill the process.
            logcat(LogPriority.ERROR, e) {
                "Incompatible extension loading page $page from ${source.name} (${source.id})"
            }
            LoadResult.Error(IncompatibleExtensionException(e))
        } catch (e: Exception) {
            logcat(LogPriority.WARN, e) {
                "Failed to load page $page from ${source.name} (${source.id})"
            }
            LoadResult.Error(e)
        }
    }

    override fun getRefreshKey(state: PagingState<Long, Anime>): Long? {
        return state.anchorPosition?.let { anchorPosition ->
            val anchorPage = state.closestPageToPosition(anchorPosition)
            // BRM-11: upstream formula - adjacent keys, corrected to the anchor page itself.
            anchorPage?.prevKey?.plus(1) ?: anchorPage?.nextKey?.minus(1)
        }
    }
}

private fun SAnime.toDomainAnime(sourceId: Long): Anime {
    return Anime.create().copy(
        url = url.trim(),
        title = title.trim(),
        artist = artist,
        author = author,
        description = description,
        genre = getGenres(),
        status = status.toLong(),
        thumbnailUrl = thumbnail_url,
        backgroundUrl = background_url,
        updateStrategy = update_strategy,
        fetchType = fetch_type,
        seasonNumber = season_number,
        initialized = initialized,
        source = sourceId,
    )
}

internal const val ANIME_SOURCE_PAGE_REQUEST_TIMEOUT_MS = 45_000L
