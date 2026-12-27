package tachiyomi.data.source.manga

import androidx.paging.PagingState
import eu.kanade.tachiyomi.source.CatalogueSource
import eu.kanade.tachiyomi.source.model.FilterList
import eu.kanade.tachiyomi.source.model.MangasPage
import eu.kanade.tachiyomi.source.model.SManga
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import logcat.LogPriority
import tachiyomi.core.common.source.IncompatibleExtensionException
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.entries.manga.interactor.NetworkToLocalManga
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.domain.items.chapter.model.NoChaptersException
import tachiyomi.domain.source.manga.repository.SourcePagingSourceType
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import kotlin.coroutines.cancellation.CancellationException

class SourceSearchPagingSource(
    source: CatalogueSource,
    val query: String,
    val filters: FilterList,
    requestTimeoutMillis: Long = SOURCE_PAGE_REQUEST_TIMEOUT_MS,
) :
    SourcePagingSource(
        source,
        requestTimeoutMillis,
    ) {
    override suspend fun requestNextPage(currentPage: Int): MangasPage {
        return source.getSearchManga(currentPage, query, filters)
    }
}

class SourcePopularPagingSource(
    source: CatalogueSource,
    requestTimeoutMillis: Long = SOURCE_PAGE_REQUEST_TIMEOUT_MS,
) : SourcePagingSource(source, requestTimeoutMillis) {
    override suspend fun requestNextPage(currentPage: Int): MangasPage {
        return source.getPopularManga(currentPage)
    }
}

class SourceLatestPagingSource(
    source: CatalogueSource,
    requestTimeoutMillis: Long = SOURCE_PAGE_REQUEST_TIMEOUT_MS,
) : SourcePagingSource(source, requestTimeoutMillis) {
    override suspend fun requestNextPage(currentPage: Int): MangasPage {
        return source.getLatestUpdates(currentPage)
    }
}

abstract class SourcePagingSource(
    protected val source: CatalogueSource,
    private val requestTimeoutMillis: Long = SOURCE_PAGE_REQUEST_TIMEOUT_MS,
) : SourcePagingSourceType() {

    private val networkToLocalManga: NetworkToLocalManga = Injekt.get()

    abstract suspend fun requestNextPage(currentPage: Int): MangasPage

    override suspend fun load(params: LoadParams<Long>): LoadResult<Long, Manga> {
        val page = params.key ?: 1

        return try {
            withIOContext {
                val mangasPage = withTimeout(requestTimeoutMillis) { requestNextPage(page.toInt()) }
                when {
                    mangasPage.mangas.isNotEmpty() -> {
                        val domainMangas = mangasPage.mangas.map { it.toDomainManga(source.id) }
                        val savedMangas = networkToLocalManga.await(domainMangas)
                        LoadResult.Page(
                            data = savedMangas,
                            prevKey = null,
                            nextKey = if (mangasPage.hasNextPage) page + 1 else null,
                        )
                    }
                    page == 1L -> throw NoChaptersException()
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

    override fun getRefreshKey(state: PagingState<Long, Manga>): Long? {
        return state.anchorPosition?.let { anchorPosition ->
            val anchorPage = state.closestPageToPosition(anchorPosition)
            // BRM-11: upstream formula - prevKey/nextKey are the ADJACENT pages; returning them
            // verbatim refreshed from the wrong page (off by one in both directions).
            anchorPage?.prevKey?.plus(1) ?: anchorPage?.nextKey?.minus(1)
        }
    }
}

private fun SManga.toDomainManga(sourceId: Long): Manga {
    return Manga.create().copy(
        url = url.trim(),
        title = title.trim(),
        artist = artist,
        author = author,
        description = description,
        genre = getGenres(),
        status = status.toLong(),
        rating = rating.toNormalizedFloat(),
        thumbnailUrl = thumbnail_url,
        updateStrategy = update_strategy,
        initialized = initialized,
        source = sourceId,
        memo = memo,
    )
}

private fun SManga.Rating?.toNormalizedFloat(): Float {
    val rating = this ?: return -1f
    val votes = rating.votes
    if (votes != null && votes <= 0) return -1f
    if (rating.score !in 0..100) return -1f
    if (rating.score == 0 && votes == null) return -1f
    return rating.score / 100f
}

internal const val SOURCE_PAGE_REQUEST_TIMEOUT_MS = 45_000L
