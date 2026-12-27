package eu.kanade.presentation.browse

import kotlinx.coroutines.TimeoutCancellationException

internal enum class GlobalSearchErrorKind {
    TIMEOUT,
    INCOMPATIBLE_EXTENSION,
    EXTENSION_ERROR,
    OTHER,
}

internal data class FormattedGlobalSearchError(
    val kind: GlobalSearchErrorKind,
    val timeoutSeconds: Int? = null,
    val rawMessage: String? = null,
    val details: String,
)

internal object GlobalSearchErrorFormatter {
    private const val DEFAULT_TIMEOUT_SECONDS = 30
    private const val MAX_STACK_FRAMES = 10
    private const val MAX_CAUSE_DEPTH = 3
    private const val MAX_DETAILS_LENGTH = 1_500

    private val timeoutMsRegex = Regex("""waiting for (\d+)\s*ms""", RegexOption.IGNORE_CASE)

    fun format(
        throwable: Throwable,
        sourceName: String? = null,
        sourceId: Long? = null,
    ): FormattedGlobalSearchError {
        val kind = when (throwable) {
            is TimeoutCancellationException -> GlobalSearchErrorKind.TIMEOUT
            is LinkageError -> GlobalSearchErrorKind.INCOMPATIBLE_EXTENSION
            is NullPointerException -> GlobalSearchErrorKind.EXTENSION_ERROR
            is OutOfMemoryError -> GlobalSearchErrorKind.EXTENSION_ERROR
            else -> GlobalSearchErrorKind.OTHER
        }

        val timeoutSeconds = if (kind == GlobalSearchErrorKind.TIMEOUT) {
            timeoutMsRegex.find(throwable.message.orEmpty())
                ?.groupValues
                ?.getOrNull(1)
                ?.toLongOrNull()
                ?.let { (it / 1000L).toInt().coerceAtLeast(1) }
                ?: DEFAULT_TIMEOUT_SECONDS
        } else {
            null
        }

        val rawMessage = throwable.message?.trim()?.takeIf { it.isNotEmpty() }
        val details = buildDetails(
            throwable = throwable,
            sourceName = sourceName?.trim()?.takeIf { it.isNotEmpty() },
            sourceId = sourceId,
        )
        return FormattedGlobalSearchError(
            kind = kind,
            timeoutSeconds = timeoutSeconds,
            rawMessage = rawMessage,
            details = details,
        )
    }

    private fun buildDetails(
        throwable: Throwable,
        sourceName: String? = null,
        sourceId: Long? = null,
    ): String {
        val full = buildString {
            if (sourceName != null && sourceId != null) {
                append("Source: ")
                append(sourceName)
                append(" (")
                append(sourceId)
                append(")\n")
            } else if (sourceName != null) {
                append("Source: ")
                append(sourceName)
                append('\n')
            } else if (sourceId != null) {
                append("Source: ")
                append(sourceId)
                append('\n')
            }
            append(formatHeader(throwable))
            val frames = throwable.stackTrace
                .take(MAX_STACK_FRAMES)
                .joinToString(separator = "\n") { "    at $it" }
            if (frames.isNotEmpty()) {
                append('\n')
                append(frames)
            }

            val visited = java.util.Collections.newSetFromMap(java.util.IdentityHashMap<Throwable, Boolean>())
            visited.add(throwable)
            var cause = throwable.cause
            var depth = 0
            while (cause != null && depth < MAX_CAUSE_DEPTH && visited.add(cause)) {
                append("\nCaused by: ")
                append(formatHeader(cause))
                cause = cause.cause
                depth++
            }
        }
        return if (full.length > MAX_DETAILS_LENGTH) {
            full.take(MAX_DETAILS_LENGTH - 1) + "…"
        } else {
            full
        }
    }

    private fun formatHeader(throwable: Throwable): String = buildString {
        append(throwable::class.java.name)
        throwable.message?.trim()?.takeIf { it.isNotEmpty() }?.let { msg ->
            append(": ")
            append(msg)
        }
    }
}
