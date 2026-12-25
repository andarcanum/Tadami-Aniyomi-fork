package eu.kanade.tachiyomi.crash

import android.os.Looper
import java.util.Collections
import java.util.IdentityHashMap
import java.util.WeakHashMap

/**
 * Identifies uncaught background exceptions originating from dynamically loaded
 * third-party extension APKs so they can be logged instead of crashing the host app.
 */
object ExtensionCrashGuard {

    private val extensionClassLoaders =
        Collections.synchronizedMap(WeakHashMap<ClassLoader, String>())

    private val SKIPPED_CLASS_PREFIXES = arrayOf(
        "java.",
        "javax.",
        "kotlin.",
        "kotlinx.",
        "android.",
        "androidx.",
        "dalvik.",
        "com.android.",
        "sun.",
        "org.json.",
        "org.jsoup.",
        "okhttp3.",
        "okio.",
        "rx.",
        "tachiyomi.",
        "mihon.",
    )

    private const val R8_MAP_ID_PREFIX = "r8-map-id-"

    private val APP_R8_MAP_ID: String? by lazy {
        runCatching {
            Throwable().stackTrace
                .firstOrNull()
                ?.fileName
                ?.takeIf { it.startsWith(R8_MAP_ID_PREFIX) }
        }.getOrNull()
    }

    fun registerClassLoader(classLoader: ClassLoader, packageName: String) {
        extensionClassLoaders[classLoader] = packageName.ifBlank { "unknown" }
    }

    internal fun clearForTesting() {
        extensionClassLoaders.clear()
    }

    fun findSuppressibleExtensionOrigin(
        thread: Thread,
        exception: Throwable,
        appClassLoader: ClassLoader,
        isMainThread: Boolean = isMainLooperThread(thread),
        appR8MapId: String? = APP_R8_MAP_ID,
    ): String? {
        return findSuppressibleExtensionOriginInternal(
            exception = exception,
            appClassLoader = appClassLoader,
            isMainThread = isMainThread,
            appR8MapId = appR8MapId,
            classBelongsToLoader = ::defaultClassBelongsToLoader,
            canLoadFromApp = ::defaultCanLoadFromApp,
        )
    }

    internal fun findSuppressibleExtensionOriginInternal(
        exception: Throwable,
        appClassLoader: ClassLoader,
        isMainThread: Boolean,
        appR8MapId: String?,
        classBelongsToLoader: (String, ClassLoader) -> Boolean,
        canLoadFromApp: (String, ClassLoader) -> Boolean,
    ): String? {
        return runCatching {
            if (isMainThread) return@runCatching null

            val visited = IdentityHashMap<Throwable, Boolean>()
            val chain = mutableListOf<Throwable>()
            var current: Throwable? = exception
            while (current != null && visited.put(current, true) == null) {
                if (current is Error && current !is LinkageError) {
                    return@runCatching null
                }
                chain.add(current)
                current = current.cause
            }

            val registeredLoaders = synchronized(extensionClassLoaders) {
                extensionClassLoaders.entries.map { it.key to it.value }
            }

            for (throwable in chain) {
                for (frame in throwable.stackTrace) {
                    val className = frame.className
                    if (className.isBlank() || isSkippedClass(className)) continue

                    val fileName = frame.fileName
                    if (appR8MapId != null && fileName == appR8MapId) continue

                    if (registeredLoaders.isNotEmpty() && !canLoadFromApp(className, appClassLoader)) {
                        for ((extLoader, pkgName) in registeredLoaders) {
                            if (classBelongsToLoader(className, extLoader)) {
                                return@runCatching pkgName
                            }
                        }
                    }

                    if (appR8MapId != null &&
                        fileName != null &&
                        fileName.startsWith(R8_MAP_ID_PREFIX) &&
                        fileName != appR8MapId
                    ) {
                        return@runCatching "extension ($fileName)"
                    }
                }
            }

            null
        }.getOrNull()
    }

    private fun isSkippedClass(className: String): Boolean {
        return SKIPPED_CLASS_PREFIXES.any { className.startsWith(it) }
    }

    private fun defaultClassBelongsToLoader(className: String, classLoader: ClassLoader): Boolean {
        return try {
            Class.forName(className, false, classLoader).classLoader === classLoader
        } catch (_: Throwable) {
            false
        }
    }

    private fun defaultCanLoadFromApp(className: String, appClassLoader: ClassLoader): Boolean {
        return try {
            Class.forName(className, false, appClassLoader)
            true
        } catch (_: ClassNotFoundException) {
            false
        } catch (_: Throwable) {
            false
        }
    }

    private fun isMainLooperThread(thread: Thread): Boolean {
        return runCatching {
            Looper.getMainLooper()?.thread === thread
        }.getOrElse {
            thread.name == "main"
        }
    }
}
