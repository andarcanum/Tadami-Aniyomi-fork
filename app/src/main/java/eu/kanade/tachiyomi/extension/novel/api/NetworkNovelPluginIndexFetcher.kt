package eu.kanade.tachiyomi.extension.novel.api

import eu.kanade.tachiyomi.extension.novel.NovelIndexFormatDecoder
import eu.kanade.tachiyomi.network.GET
import eu.kanade.tachiyomi.network.awaitSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import java.util.concurrent.ConcurrentHashMap

class NetworkNovelPluginIndexFetcher(
    private val client: OkHttpClient,
) : NovelPluginIndexFetcher {

    private val lastWorkingCandidateByBaseUrl = ConcurrentHashMap<String, String>()

    override suspend fun fetch(repoUrl: String): String {
        return withContext(Dispatchers.IO) {
            val baseUrl = repoUrl.trimEnd('/')
            val directIndexUrl = baseUrl.endsWith(".json", ignoreCase = true) ||
                baseUrl.endsWith(".pb", ignoreCase = true)
            val defaultCandidates = if (directIndexUrl) {
                listOf(baseUrl)
            } else {
                listOf(
                    "$baseUrl/plugins.min.json",
                    "$baseUrl/plugins.json",
                    "$baseUrl/index.json",
                    "$baseUrl/index.pb",
                    "$baseUrl/index.min.json",
                )
            }
            val cachedCandidate = if (directIndexUrl) null else lastWorkingCandidateByBaseUrl[baseUrl]
            val candidates = buildList {
                if (cachedCandidate != null) add(cachedCandidate)
                addAll(defaultCandidates)
            }.distinct()

            var lastError: Exception? = null

            for (candidate in candidates) {
                try {
                    val pluginJson = client.newCall(GET(candidate)).awaitSuccess().use { response ->
                        NovelIndexFormatDecoder.decodeToPluginJson(response.body.bytes())
                    }
                    if (pluginJson != null) {
                        if (!directIndexUrl) {
                            lastWorkingCandidateByBaseUrl[baseUrl] = candidate
                        }
                        return@withContext pluginJson
                    }
                    if (candidate == cachedCandidate) {
                        lastWorkingCandidateByBaseUrl.remove(baseUrl, candidate)
                    }
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    lastError = error
                    if (candidate == cachedCandidate) {
                        lastWorkingCandidateByBaseUrl.remove(baseUrl, candidate)
                    }
                }
            }

            throw checkNotNull(lastError)
        }
    }
}
