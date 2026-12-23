package tachiyomi.domain.library.anime

import tachiyomi.domain.entries.anime.model.Anime

data class LibraryAnime(
    val anime: Anime,
    val category: Long,
    val totalCount: Long,
    val seenCount: Long,
    val bookmarkCount: Long,
    val fillermarkCount: Long,
    val latestUpload: Long,
    val episodeFetchedAt: Long,
    val lastSeen: Long,
    val inProgressCount: Long = 0L,
    val lastSeenEpisodeId: Long? = null,
    val lastSeenEpisodeNumber: Double? = null,
    val lastSeenEpisodeSeen: Boolean = false,
    val lastSeenEpisodeLastSecond: Long = 0L,
    val lastSeenEpisodeTotalSeconds: Long = 0L,
) {
    val id: Long = anime.id
    val pinned: Boolean = anime.pinned

    val unseenCount
        get() = totalCount - seenCount

    val hasBookmarks
        get() = bookmarkCount > 0

    val hasStarted: Boolean
        get() = seenCount > 0 || inProgressCount > 0 || lastSeen > 0

    val activeEpisodeNumber: Double?
        get() = lastSeenEpisodeNumber?.takeIf { !lastSeenEpisodeSeen && it.isFinite() && it >= 0.0 }
}
