package eu.kanade.tachiyomi.network.interceptor

import okhttp3.Interceptor
import okhttp3.Request
import okhttp3.Response
import java.io.IOException

class CoverRecoveryInterceptor : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = stripLegacyCoverHeaders(chain.request())
        if (!CoverRequestPolicy.isCoverRequest(request)) {
            val response = chain.proceed(request)
            if (response.isSuccessful) {
                val host = request.url.host
                if (CoverRequestPolicy.isBlacklisted(host)) {
                    CoverRequestPolicy.clear(host)
                }
            }
            return response
        }

        val host = request.url.host
        if (CoverRequestPolicy.isBlacklisted(host)) {
            throw IOException("Skipped blacklisted cover host: $host")
        }

        return try {
            val response = chain.proceed(request)
            if (response.isSuccessful) {
                CoverRequestPolicy.clear(host)
            } else if (CoverRequestPolicy.isRecoverableResponseCode(response.code)) {
                CoverRequestPolicy.recordFailure(host)
            }
            response
        } catch (e: IOException) {
            // Keep transient network failures from poisoning the host blacklist.
            throw e
        }
    }

    /**
     * Legacy callers may still attach `X-Aurora-Cover-*` headers. Move them into the typed
     * [CoverRequestPolicy.CoverRequestTag] and remove them from the request so internal
     * routing metadata never leaks to source servers.
     */
    private fun stripLegacyCoverHeaders(request: Request): Request {
        if (!hasLegacyCoverHeader(request)) return request
        val legacyFallback = request.header(CoverRequestPolicy.HEADER_COVER_FALLBACK_URL)
        val legacyAttempt = request.header(CoverRequestPolicy.HEADER_COVER_ATTEMPT)
            ?.trim()
            ?.toIntOrNull()
            ?: 0
        val legacyCover = request.header(CoverRequestPolicy.HEADER_COVER_REQUEST) == "1"
        val builder = request.newBuilder()
            .removeHeader(CoverRequestPolicy.HEADER_COVER_REQUEST)
            .removeHeader(CoverRequestPolicy.HEADER_COVER_FALLBACK_URL)
            .removeHeader(CoverRequestPolicy.HEADER_COVER_ATTEMPT)
        if (legacyCover && request.tag(CoverRequestPolicy.CoverRequestTag::class.java) == null) {
            builder.tag(
                CoverRequestPolicy.CoverRequestTag::class.java,
                CoverRequestPolicy.CoverRequestTag(
                    fallbackUrl = legacyFallback?.trim()?.takeIf { it.isNotBlank() },
                    attempt = legacyAttempt,
                ),
            )
        }
        return builder.build()
    }

    private fun hasLegacyCoverHeader(request: Request): Boolean {
        return request.headers.any { (name, _) ->
            name.equals(CoverRequestPolicy.HEADER_COVER_REQUEST, ignoreCase = true) ||
                name.equals(CoverRequestPolicy.HEADER_COVER_FALLBACK_URL, ignoreCase = true) ||
                name.equals(CoverRequestPolicy.HEADER_COVER_ATTEMPT, ignoreCase = true)
        }
    }
}
