package eu.kanade.presentation.util

import android.content.Context
import eu.kanade.tachiyomi.network.HttpException
import eu.kanade.tachiyomi.network.interceptor.CloudflareBypassException
import eu.kanade.tachiyomi.network.interceptor.CloudflareInteractiveChallengeException
import eu.kanade.tachiyomi.util.system.isOnline
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.domain.items.chapter.model.NoChaptersException
import tachiyomi.domain.items.episode.model.NoEpisodesException
import tachiyomi.domain.source.anime.model.AnimeSourceNotInstalledException
import tachiyomi.domain.source.manga.model.SourceNotInstalledException
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import java.io.FileNotFoundException
import java.io.IOException
import java.io.InterruptedIOException
import java.net.SocketException
import java.net.UnknownHostException
import javax.net.ssl.SSLException

fun Throwable.formattedMessage(appContext: Context): String {
    when (val root = unwrapNetworkWrapper()) {
        is aniyomi.core.common.torrent.DisabledTorrServerException,
        is eu.kanade.tachiyomi.torrentutils.model.DisabledTorrServerException,
        -> return appContext.stringResource(AYMR.strings.torrserver_disabled)
        is eu.kanade.tachiyomi.torrentutils.model.DeadTorrentException -> {
            return appContext.stringResource(AYMR.strings.dead_torrent)
        }
        is HttpException -> return appContext.stringResource(MR.strings.exception_http, root.code)
        is CloudflareInteractiveChallengeException -> return appContext.stringResource(
            MR.strings.information_cloudflare_interactive_challenge,
        )
        is CloudflareBypassException -> return appContext.stringResource(
            MR.strings.information_cloudflare_bypass_failure,
        )
        is UnknownHostException -> {
            return if (!appContext.isOnline()) {
                appContext.stringResource(MR.strings.exception_offline)
            } else {
                appContext.stringResource(MR.strings.exception_unknown_host, root.message ?: "")
            }
        }
        is NoChaptersException, is NoEpisodesException -> return appContext.stringResource(
            MR.strings.no_results_found,
        )
        is SourceNotInstalledException, is AnimeSourceNotInstalledException -> return appContext.stringResource(
            MR.strings.loader_not_implemented_error,
        )
        is FileNotFoundException -> return appContext.stringResource(MR.strings.exception_source_error)
        is InterruptedIOException -> return appContext.stringResource(MR.strings.exception_timeout)
        is SSLException, is SocketException, is IOException -> {
            return appContext.stringResource(MR.strings.exception_network)
        }
    }
    return appContext.stringResource(MR.strings.exception_source_error)
}

/**
 * Unwraps plain `IOException` wrappers added by `Call.await()` (coroutine stacktrace) and
 * `UncaughtExceptionInterceptor` (wrapping extension crashes like `NullPointerException`),
 * so callers see the real root cause instead of a generic "Check your internet connection".
 */
internal fun Throwable.unwrapNetworkWrapper(): Throwable {
    var current = this
    var depth = 0
    while (current::class == IOException::class && depth < 5) {
        val next = current.cause ?: break
        if (next === current) break
        current = next
        depth++
    }
    return current
}
