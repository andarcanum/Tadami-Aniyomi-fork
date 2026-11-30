package eu.kanade.presentation.util

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import cafe.adriel.voyager.core.annotation.ExperimentalVoyagerApi
import cafe.adriel.voyager.core.annotation.InternalVoyagerApi
import cafe.adriel.voyager.navigator.LocalNavigatorSaver
import cafe.adriel.voyager.navigator.Navigator
import cafe.adriel.voyager.navigator.NavigatorSaver
import logcat.LogPriority
import logcat.logcat
import java.io.ObjectOutputStream
import java.io.OutputStream
import cafe.adriel.voyager.core.screen.Screen as VoyagerScreen

/**
 * Hard safety budget for Voyager's serialized navigation stack inside the Activity saved-state
 * Bundle. Android's Binder transaction limit is ~1 MiB shared across all concurrent transactions,
 * and `activityStopped` crashes with `TransactionTooLargeException` around ~500-750 KiB.
 */
internal const val DEFAULT_MAX_NAVIGATOR_SAVED_STATE_BYTES = 200 * 1024

@Composable
@OptIn(ExperimentalVoyagerApi::class)
fun ProvideBoundedNavigatorSaver(
    maxBytes: Int = DEFAULT_MAX_NAVIGATOR_SAVED_STATE_BYTES,
    content: @Composable () -> Unit,
) {
    val navigatorSaver = remember(maxBytes) { boundedNavigatorSaver(maxBytes) }
    CompositionLocalProvider(
        LocalNavigatorSaver provides navigatorSaver,
        content = content,
    )
}

/**
 * Drop-in replacement for Voyager's `defaultNavigatorSaver` that caps the serialized size of
 * `navigator.items` before writing to the Activity saved-state Bundle.
 */
@OptIn(ExperimentalVoyagerApi::class, InternalVoyagerApi::class)
fun boundedNavigatorSaver(
    maxBytes: Int = DEFAULT_MAX_NAVIGATOR_SAVED_STATE_BYTES,
): NavigatorSaver<Any> = NavigatorSaver { initialScreens, key, stateHolder, disposeBehavior, parent ->
    listSaver(
        save = { navigator ->
            trimNavigatorSavedScreens(
                screens = navigator.items,
                fallbackScreens = initialScreens,
                maxBytes = maxBytes,
            )
        },
        restore = { items ->
            Navigator(
                screens = items.ifEmpty { initialScreens },
                key = key,
                stateHolder = stateHolder,
                disposeBehavior = disposeBehavior,
                parent = parent,
            )
        },
    )
}

internal fun trimNavigatorSavedScreens(
    screens: List<VoyagerScreen>,
    fallbackScreens: List<VoyagerScreen>,
    maxBytes: Int = DEFAULT_MAX_NAVIGATOR_SAVED_STATE_BYTES,
    measureBytes: (VoyagerScreen) -> Int = ::measureSerializableScreenBytes,
    onTrimmed: (summary: String, totalBytes: Long, keptCount: Int) -> Unit = { summary, totalBytes, keptCount ->
        logcat("BoundedNavigatorSaver", LogPriority.WARN) {
            "Trimmed Voyager saved stack (${screens.size} -> $keptCount screens, " +
                "raw=${totalBytes}B, budget=${maxBytes}B): $summary"
        }
    },
): List<VoyagerScreen> {
    if (screens.isEmpty()) return fallbackScreens

    val sizes = IntArray(screens.size)
    var totalBytes = 0L
    var hasUnserializable = false
    for (i in screens.indices) {
        val size = measureBytes(screens[i])
        sizes[i] = size
        if (size < 0) {
            hasUnserializable = true
        } else {
            totalBytes += size
        }
    }

    if (!hasUnserializable && totalBytes <= maxBytes) {
        return screens
    }

    val keep = BooleanArray(screens.size)
    var usedBytes = 0L

    val rootSize = sizes[0]
    if (rootSize in 0..maxBytes) {
        keep[0] = true
        usedBytes += rootSize
    }

    if (screens.size > 1) {
        val topIndex = screens.lastIndex
        val topSize = sizes[topIndex]
        if (topSize >= 0 && usedBytes + topSize <= maxBytes) {
            keep[topIndex] = true
            usedBytes += topSize
        }

        for (i in (topIndex - 1) downTo 1) {
            val midSize = sizes[i]
            if (midSize >= 0 && usedBytes + midSize <= maxBytes) {
                keep[i] = true
                usedBytes += midSize
            }
        }
    }

    val trimmed = buildList(screens.size) {
        for (i in screens.indices) {
            if (keep[i]) add(screens[i])
        }
    }
    val result = trimmed.ifEmpty { fallbackScreens }

    val summary = screens.indices.joinToString(", ") { i ->
        val name = screens[i]::class.simpleName ?: screens[i]::class.java.name
        val sizeLabel = if (sizes[i] < 0) "ERR" else "${sizes[i]}B"
        "$name=$sizeLabel"
    }
    onTrimmed(summary, totalBytes, result.size)

    return result
}

internal fun measureSerializableScreenBytes(screen: VoyagerScreen): Int {
    return try {
        val counter = CountingOutputStream()
        ObjectOutputStream(counter).use { it.writeObject(screen) }
        counter.count
    } catch (_: Throwable) {
        -1
    }
}

private class CountingOutputStream : OutputStream() {
    var count: Int = 0
        private set

    override fun write(b: Int) {
        count += 1
    }

    override fun write(b: ByteArray, off: Int, len: Int) {
        count += len
    }
}
