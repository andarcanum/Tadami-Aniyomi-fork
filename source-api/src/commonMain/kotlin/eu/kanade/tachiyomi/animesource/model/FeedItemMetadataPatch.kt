package eu.kanade.tachiyomi.animesource.model

import androidx.compose.runtime.Immutable
import java.io.Serializable

/**
 * Partial metadata update for a lazily emitted [ShortVideoItem] (contract v33).
 * Non-null fields override placeholder values (such as a shared album cover or missing
 * duration) in album grids and feeds without forcing full stream resolution.
 */
@Immutable
data class FeedItemMetadataPatch(
    val posterUrl: String? = null,
    val posterUrlVertical: String? = null,
    val durationSec: Float? = null,
    val title: String? = null,
    val viewsCount: Long? = null,
) : Serializable
