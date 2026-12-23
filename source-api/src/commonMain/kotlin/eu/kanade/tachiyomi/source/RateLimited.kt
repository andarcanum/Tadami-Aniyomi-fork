package eu.kanade.tachiyomi.source

/**
 * Compatibility marker interface for Kotlin APK extensions that reference
 * `eu.kanade.tachiyomi.source.RateLimited` (e.g. `eu.kanade.tachiyomi.novelextension.en.ranobes`).
 *
 * Matches the compatibility stub pattern of [SourceTracker] to prevent `NoClassDefFoundError`
 * during class loading. Note: if an extension invokes members on this interface at runtime,
 * verify the exact method descriptors from the extension DEX.
 */
interface RateLimited
