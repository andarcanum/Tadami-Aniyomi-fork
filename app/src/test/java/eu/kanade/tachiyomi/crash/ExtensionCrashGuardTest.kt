package eu.kanade.tachiyomi.crash

import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

class ExtensionCrashGuardTest {

    private val appClassLoader = this::class.java.classLoader!!
    private val appR8MapId = "r8-map-id-a33e62f7a542284a52d089e319738db0387ce1bde61d02420e277a538c3c797f"
    private val foreignR8MapId = "r8-map-id-e1b790ec09f42b6a982d3c6969dfef8ed398edf47606d27441794aae85372b0b"

    private class DummyClassLoader : ClassLoader(null)

    @BeforeEach
    fun setUp() {
        ExtensionCrashGuard.clearForTesting()
    }

    @AfterEach
    fun tearDown() {
        ExtensionCrashGuard.clearForTesting()
    }

    @Test
    fun `suppresses background exception from registered extension classloader`(): Unit {
        val extLoader = DummyClassLoader()
        val pkgName = "eu.kanade.tachiyomi.extension.pt.wolftoon"
        ExtensionCrashGuard.registerClassLoader(extLoader, pkgName)

        val exception = Exception("URL do script não encontrada no HTML").apply {
            stackTrace = arrayOf(
                StackTraceElement("x", "invoke", null, 208),
                StackTraceElement("kotlin.SynchronizedLazyImpl", "getValue", null, 21),
                StackTraceElement("b0", "invokeSuspend", null, 20),
            )
        }

        val origin = ExtensionCrashGuard.findSuppressibleExtensionOriginInternal(
            exception = exception,
            appClassLoader = appClassLoader,
            isMainThread = false,
            appR8MapId = null,
            classBelongsToLoader = { className, loader ->
                loader === extLoader && className == "x"
            },
            canLoadFromApp = { _, _ -> false },
        )

        assertEquals(pkgName, origin)
    }

    @Test
    fun `suppresses background exception via foreign r8 map id`(): Unit {
        val exception = Exception("URL do script não encontrada no HTML").apply {
            stackTrace = arrayOf(
                StackTraceElement("x", "invoke", foreignR8MapId, 208),
                StackTraceElement("kotlin.SynchronizedLazyImpl", "getValue", appR8MapId, 21),
                StackTraceElement("b0", "invokeSuspend", foreignR8MapId, 20),
                StackTraceElement("kotlinx.coroutines.DispatchedTask", "run", appR8MapId, 108),
            )
        }

        val origin = ExtensionCrashGuard.findSuppressibleExtensionOriginInternal(
            exception = exception,
            appClassLoader = appClassLoader,
            isMainThread = false,
            appR8MapId = appR8MapId,
            classBelongsToLoader = { _, _ -> false },
            canLoadFromApp = { _, _ -> false },
        )

        assertNotNull(origin)
        assertEquals("extension ($foreignR8MapId)", origin)
    }

    @Test
    fun `suppresses background LinkageError from extension`(): Unit {
        val extLoader = DummyClassLoader()
        val pkgName = "eu.kanade.tachiyomi.extension.en.broken"
        ExtensionCrashGuard.registerClassLoader(extLoader, pkgName)

        val error = NoSuchMethodError("Missing ABI method").apply {
            stackTrace = arrayOf(
                StackTraceElement("com.broken.Source", "fetch", "Source.kt", 42),
            )
        }

        val origin = ExtensionCrashGuard.findSuppressibleExtensionOriginInternal(
            exception = error,
            appClassLoader = appClassLoader,
            isMainThread = false,
            appR8MapId = appR8MapId,
            classBelongsToLoader = { className, loader ->
                loader === extLoader && className == "com.broken.Source"
            },
            canLoadFromApp = { _, _ -> false },
        )

        assertEquals(pkgName, origin)
    }

    @Test
    fun `never suppresses exception on main thread`(): Unit {
        val extLoader = DummyClassLoader()
        ExtensionCrashGuard.registerClassLoader(extLoader, "eu.kanade.tachiyomi.extension.pt.wolftoon")

        val exception = Exception("Main thread boom").apply {
            stackTrace = arrayOf(
                StackTraceElement("x", "invoke", foreignR8MapId, 208),
            )
        }

        val origin = ExtensionCrashGuard.findSuppressibleExtensionOriginInternal(
            exception = exception,
            appClassLoader = appClassLoader,
            isMainThread = true,
            appR8MapId = appR8MapId,
            classBelongsToLoader = { _, _ -> true },
            canLoadFromApp = { _, _ -> false },
        )

        assertNull(origin)
    }

    @Test
    fun `never suppresses fatal errors directly or wrapped in cause`(): Unit {
        val extLoader = DummyClassLoader()
        ExtensionCrashGuard.registerClassLoader(extLoader, "eu.kanade.tachiyomi.extension.pt.wolftoon")

        val extFrame = arrayOf(StackTraceElement("x", "invoke", foreignR8MapId, 208))

        val oom = OutOfMemoryError("OOM").apply { stackTrace = extFrame }
        val stackOverflow = StackOverflowError("SOF").apply { stackTrace = extFrame }
        val wrappedOom = RuntimeException("wrapper", oom).apply { stackTrace = extFrame }

        listOf(oom, stackOverflow, wrappedOom).forEach { throwable ->
            val origin = ExtensionCrashGuard.findSuppressibleExtensionOriginInternal(
                exception = throwable,
                appClassLoader = appClassLoader,
                isMainThread = false,
                appR8MapId = appR8MapId,
                classBelongsToLoader = { _, _ -> true },
                canLoadFromApp = { _, _ -> false },
            )
            assertNull(origin)
        }
    }

    @Test
    fun `never suppresses host app classes`(): Unit {
        val extLoader = DummyClassLoader()
        ExtensionCrashGuard.registerClassLoader(extLoader, "eu.kanade.tachiyomi.extension.pt.wolftoon")

        val appException = IllegalStateException("App bug").apply {
            stackTrace = arrayOf(
                StackTraceElement(
                    "eu.kanade.tachiyomi.crash.GlobalExceptionHandler",
                    "uncaughtException",
                    appR8MapId,
                    33,
                ),
                StackTraceElement(
                    "eu.kanade.tachiyomi.extension.manga.util.MangaExtensionLoader",
                    "loadExtension",
                    "MangaExtensionLoader.kt",
                    440,
                ),
            )
        }

        val origin = ExtensionCrashGuard.findSuppressibleExtensionOriginInternal(
            exception = appException,
            appClassLoader = appClassLoader,
            isMainThread = false,
            appR8MapId = appR8MapId,
            classBelongsToLoader = { className, loader ->
                loader === extLoader && className.startsWith("eu.kanade.tachiyomi.extension.")
            },
            canLoadFromApp = { className, _ ->
                className.startsWith("eu.kanade.tachiyomi.")
            },
        )

        assertNull(origin)
    }

    @Test
    fun `handles cyclic cause chain safely`(): Unit {
        val extLoader = DummyClassLoader()
        val pkgName = "eu.kanade.tachiyomi.extension.pt.wolftoon"
        ExtensionCrashGuard.registerClassLoader(extLoader, pkgName)

        val outer = RuntimeException("outer").apply {
            stackTrace = arrayOf(StackTraceElement("x", "invoke", foreignR8MapId, 1))
        }
        val inner = RuntimeException("inner", outer).apply {
            stackTrace = arrayOf(StackTraceElement("y", "run", foreignR8MapId, 2))
        }
        outer.initCause(inner)

        val origin = ExtensionCrashGuard.findSuppressibleExtensionOriginInternal(
            exception = outer,
            appClassLoader = appClassLoader,
            isMainThread = false,
            appR8MapId = appR8MapId,
            classBelongsToLoader = { className, loader ->
                loader === extLoader && className == "x"
            },
            canLoadFromApp = { _, _ -> false },
        )

        assertEquals(pkgName, origin)
    }
}
