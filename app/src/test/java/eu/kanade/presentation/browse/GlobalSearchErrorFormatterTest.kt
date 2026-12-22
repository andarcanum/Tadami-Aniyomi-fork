package eu.kanade.presentation.browse

import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotContain
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.jupiter.api.Test

class GlobalSearchErrorFormatterTest {

    @Test
    fun `format classifies TimeoutCancellationException and extracts seconds`(): Unit = runBlocking {
        val timeout = runCatching {
            withTimeout(10L) {
                kotlinx.coroutines.delay(1_000L)
            }
        }.exceptionOrNull() as TimeoutCancellationException

        val formatted = GlobalSearchErrorFormatter.format(timeout)

        formatted.kind shouldBe GlobalSearchErrorKind.TIMEOUT
        formatted.timeoutSeconds shouldBe 1
        formatted.details shouldContain "TimeoutCancellationException"
    }

    @Test
    fun `format extracts 30 seconds from Voyager coroutine timeout message`() {
        val error = constructTimeoutError(
            "\"Screen#21cc8d71-5db1-433d-8f6e-f5e15c58e103:MigrateMangaSearchScreenModel:default\" timed out waiting for 30000 ms",
        )

        val formatted = GlobalSearchErrorFormatter.format(error)

        formatted.kind shouldBe GlobalSearchErrorKind.TIMEOUT
        formatted.timeoutSeconds shouldBe 30
    }

    @Test
    fun `format classifies LinkageError as incompatible extension`() {
        val error = NoSuchMethodError(
            "No interface method setRating(Leu/kanade/tachiyomi/source/model/SManga\$Rating;)V",
        )

        val formatted = GlobalSearchErrorFormatter.format(error)

        formatted.kind shouldBe GlobalSearchErrorKind.INCOMPATIBLE_EXTENSION
        formatted.details shouldContain "NoSuchMethodError"
        formatted.details shouldContain "setRating"
    }

    @Test
    fun `format classifies NullPointerException as extension error with stack frames`() {
        val error = NullPointerException("Attempt to invoke virtual method getClass() on a null object reference")

        val formatted = GlobalSearchErrorFormatter.format(error)

        formatted.kind shouldBe GlobalSearchErrorKind.EXTENSION_ERROR
        formatted.details shouldContain "NullPointerException"
        formatted.details shouldContain "at "
    }

    @Test
    fun `format includes wrapped cause chain`() {
        val root = IllegalArgumentException("bad JSON field")
        val wrapped = RuntimeException("parser failed", root)

        val formatted = GlobalSearchErrorFormatter.format(wrapped)

        formatted.details shouldContain "RuntimeException: parser failed"
        formatted.details shouldContain "Caused by: java.lang.IllegalArgumentException: bad JSON field"
    }

    @Test
    fun `format caps very long messages and stack traces`() {
        val error = IllegalStateException("x".repeat(5_000))

        val formatted = GlobalSearchErrorFormatter.format(error)

        formatted.kind shouldBe GlobalSearchErrorKind.OTHER
        (formatted.details.length <= 1_500) shouldBe true
        formatted.details shouldNotContain "null"
    }

    private fun constructTimeoutError(message: String): TimeoutCancellationException {
        val ctor = TimeoutCancellationException::class.java.declaredConstructors
            .firstOrNull { it.parameterCount == 2 }
            ?: error("Expected internal TimeoutCancellationException constructor")
        ctor.isAccessible = true
        return ctor.newInstance(message, null) as TimeoutCancellationException
    }
}
