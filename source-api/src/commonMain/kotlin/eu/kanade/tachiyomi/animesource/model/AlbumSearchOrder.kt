package eu.kanade.tachiyomi.animesource.model

import androidx.compose.runtime.Immutable
import java.io.Serializable

@Immutable
data class AlbumSearchOrder(
    val id: String,
    val label: String,
) : Serializable
