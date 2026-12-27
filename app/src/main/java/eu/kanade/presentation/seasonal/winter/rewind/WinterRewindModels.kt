package eu.kanade.presentation.seasonal.winter.rewind

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable
import tachiyomi.domain.entries.anime.model.AnimeCover
import tachiyomi.domain.entries.manga.model.MangaCover
import tachiyomi.domain.entries.novel.model.NovelCover
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

private val NonGenreMetaTags: Set<String> = setOf(
    "в цвете",
    "полностью в цвете",
    "цветная",
    "официальный цвет",
    "full color",
    "color",
    "official colored",
    "гг мужчина",
    "гг женщина",
    "гг имба",
    "главный герой мужчина",
    "главный герой женщина",
    "male protagonist",
    "female protagonist",
    "манхва",
    "маньхуа",
    "манга",
    "маньхуа / манхва",
    "manhwa",
    "manhua",
    "manga",
    "anime",
    "light novel",
    "novel",
    "ранобэ",
    "новелла",
    "веб",
    "вебтун",
    "web",
    "webtoon",
    "long strip",
    "4-koma",
    "4-кома",
    "сингл",
    "oneshot",
    "one-shot",
    "адаптация",
    "adaptation",
    "18+",
    "без цензуры",
    "uncensored",
    "продолжается",
    "завершён",
    "завершен",
    "ongoing",
    "completed",
    "сборник",
    "ёнкома",
    "anthology",
)

fun isNonGenreMetaTag(raw: String): Boolean {
    val norm = raw.trim().lowercase(Locale.ROOT).replace(Regex("\\s+"), " ")
    return norm.isEmpty() || norm in NonGenreMetaTags
}

fun formatRewindInt(value: Int, isRussian: Boolean): String {
    val symbols = DecimalFormatSymbols(if (isRussian) Locale.forLanguageTag("ru-RU") else Locale.US).apply {
        groupingSeparator = if (isRussian) '\u00A0' else ','
    }
    return DecimalFormat("#,###", symbols).format(value)
}

fun pluralizeRu(count: Int, one: String, few: String, many: String): String {
    val absVal = kotlin.math.abs(count)
    val mod100 = absVal % 100
    val mod10 = absVal % 10
    return when {
        mod100 in 11..14 -> many
        mod10 == 1 -> one
        mod10 in 2..4 -> few
        else -> many
    }
}

fun formatRewindSharePct(
    share: WinterRewindMediaShare,
    hasSubOnePercentSibling: Boolean = false,
): String = when {
    share.count > 0 && share.pct <= 0 -> "<1%"
    share.pct >= 100 && hasSubOnePercentSibling -> "99%"
    else -> "${share.pct}%"
}

@Serializable
enum class WinterRewindMediaKey(val bit: Int, val jpLabel: String) {
    ANIME(bit = 1, jpLabel = "アニメ"),
    MANGA(bit = 2, jpLabel = "漫画"),
    NOVEL(bit = 4, jpLabel = "ラノベ"),
}

@Serializable
enum class WinterRewindRankTier(val code: String, val stars: String) {
    SSS(code = "SSS", stars = "★★★"),
    SS(code = "SS", stars = "★★"),
    S(code = "S", stars = "★"),
    A(code = "A", stars = "A"),
    B(code = "B", stars = "B"),
    STAR(code = "★", stars = "✦"),
}

@Serializable
enum class WinterRewindReadiness {
    NOT_STARTED,
    PREPARING,
    READY,
    ARCHIVED,
}

enum class WinterRewindSlideId {
    COVER,
    SPECIALIZATION,
    CHAMPION,
    TOP5,
    RHYTHM,
    CHARACTER,
    LICENSE,
}

enum class WinterRewindExportMood {
    YORKNEW,
    MANGA,
    EINK,
}

@Immutable
@Serializable
data class WinterRewindMediaShare(
    val key: WinterRewindMediaKey,
    val pct: Int,
    val count: Int,
    val hours: Int,
    val topTitle: String,
    val bannerUrl: String? = null,
    val coverUrl: String? = null,
    val entryId: Long = -1L,
    val sourceId: Long = -1L,
    val isFavorite: Boolean = true,
    val coverLastModified: Long = 0L,
)

@Immutable
@Serializable
data class WinterRewindTopEntry(
    val title: String,
    val mediaKey: WinterRewindMediaKey,
    val subtitle: String,
    val genres: String,
    val hours: Int,
    val unitCount: Int,
    val coverUrl: String? = null,
    val bannerUrl: String? = null,
    val entryId: Long = -1L,
    val sourceId: Long = -1L,
    val isFavorite: Boolean = true,
    val coverLastModified: Long = 0L,
)

fun resolveRewindCoilCoverModel(
    mediaKey: WinterRewindMediaKey,
    entryId: Long,
    sourceId: Long,
    isFavorite: Boolean,
    coverUrl: String?,
    coverLastModified: Long,
): Any? {
    val cleanUrl = coverUrl?.takeIf { it.isNotBlank() }
    if (entryId > 0L) {
        return when (mediaKey) {
            WinterRewindMediaKey.ANIME -> AnimeCover(
                animeId = entryId,
                sourceId = sourceId,
                isAnimeFavorite = isFavorite,
                url = cleanUrl,
                lastModified = coverLastModified,
            )
            WinterRewindMediaKey.MANGA -> MangaCover(
                mangaId = entryId,
                sourceId = sourceId,
                isMangaFavorite = isFavorite,
                url = cleanUrl,
                lastModified = coverLastModified,
            )
            WinterRewindMediaKey.NOVEL -> NovelCover(
                novelId = entryId,
                sourceId = sourceId,
                isNovelFavorite = isFavorite,
                url = cleanUrl,
                lastModified = coverLastModified,
            )
        }
    }
    return cleanUrl
}

fun WinterRewindTopEntry.toCoilCoverModel(): Any? = resolveRewindCoilCoverModel(
    mediaKey = mediaKey,
    entryId = entryId,
    sourceId = sourceId,
    isFavorite = isFavorite,
    coverUrl = coverUrl,
    coverLastModified = coverLastModified,
)

fun WinterRewindMediaShare.toCoilCoverModel(): Any? = resolveRewindCoilCoverModel(
    mediaKey = key,
    entryId = entryId,
    sourceId = sourceId,
    isFavorite = isFavorite,
    coverUrl = coverUrl,
    coverLastModified = coverLastModified,
)

@Immutable
@Serializable
data class WinterRewindGenreShare(
    val name: String,
    val pct: Int,
)

@Immutable
@Serializable
data class WinterRewindRankInfo(
    val tier: WinterRewindRankTier,
    val serial: String,
    val shortSerial: String,
    val serialSuffix: String,
    val monoKey: WinterRewindMediaKey? = null,
)

@Immutable
data class WinterRewindDnaBannerChoice(
    val imageUrl: String?,
    val sourceTitle: String,
    val sourceKind: WinterRewindDnaSourceKind,
)

enum class WinterRewindDnaSourceKind {
    ACTION_MATCH,
    NUMBER_ONE,
    GENRE_FALLBACK,
}

@Immutable
@Serializable
data class WinterRewindSnapshot(
    val year: Int,
    val nickname: String,
    val isNewbie: Boolean,
    val titlesCount: Int,
    val unitsCount: Int,
    val hoursCount: Int,
    val activeDays: Int,
    val longestStreak: Int,
    val achievementsCount: Int,
    val marathonDateLabel: String,
    val marathonCount: Int,
    val peakMonthName: String,
    val peakMonthIndex: Int,
    val peakHourLabel: String,
    val monthlyCounts: List<Int>,
    val mediaShares: List<WinterRewindMediaShare>,
    val top5: List<WinterRewindTopEntry>,
    val genres: List<WinterRewindGenreShare>,
    val activeMediaMask: Int,
) {
    val isReady: Boolean
        get() = year > 0 && (isNewbie || titlesCount > 0 || unitsCount > 0)

    val hasEnoughData: Boolean
        get() = !isNewbie && unitsCount > 0
}

fun computeActiveMediaMask(shares: List<WinterRewindMediaShare>): Int {
    var mask = 0
    for (share in shares) {
        if (share.count > 0 || share.pct > 0) {
            mask = mask or share.key.bit
        }
    }
    return mask
}

fun resolveRewindSlidePlan(isNewbie: Boolean): List<WinterRewindSlideId> = if (isNewbie) {
    listOf(
        WinterRewindSlideId.COVER,
        WinterRewindSlideId.CHAMPION,
        WinterRewindSlideId.LICENSE,
    )
} else {
    listOf(
        WinterRewindSlideId.COVER,
        WinterRewindSlideId.SPECIALIZATION,
        WinterRewindSlideId.CHAMPION,
        WinterRewindSlideId.TOP5,
        WinterRewindSlideId.RHYTHM,
        WinterRewindSlideId.CHARACTER,
        WinterRewindSlideId.LICENSE,
    )
}

fun computeLicenseSerialSuffix(
    nickname: String,
    hours: Int,
    activeDays: Int,
): String {
    var h = 3287
    val seed = "${nickname.ifBlank { "tadami" }}-$hours-$activeDays"
    for (ch in seed) {
        h = (h * 31 + ch.code) % 9000
    }
    return (1000 + Math.abs(h) % 9000).toString()
}

fun resolveWinterRewindRank(snapshot: WinterRewindSnapshot): WinterRewindRankInfo {
    val hrs = snapshot.hoursCount.coerceAtLeast(0).toString().padStart(3, '0')
    val suffix = computeLicenseSerialSuffix(snapshot.nickname, snapshot.hoursCount, snapshot.activeDays)
    val year = snapshot.year
    val mediaCount = snapshot.mediaShares.count { it.count > 0 || it.pct > 0 }
    val singleKey = snapshot.mediaShares.firstOrNull { it.count > 0 || it.pct > 0 }?.key.takeIf { mediaCount == 1 }

    val tier = when {
        snapshot.isNewbie || snapshot.hoursCount < 10 -> WinterRewindRankTier.STAR
        snapshot.hoursCount >= 150 && mediaCount == 3 -> WinterRewindRankTier.SSS
        snapshot.hoursCount >= 100 || snapshot.longestStreak >= 21 -> WinterRewindRankTier.SS
        snapshot.hoursCount >= 60 -> WinterRewindRankTier.S
        snapshot.hoursCount >= 30 -> WinterRewindRankTier.A
        else -> WinterRewindRankTier.B
    }
    val codeTag = if (tier == WinterRewindRankTier.STAR) "ST" else tier.code
    return WinterRewindRankInfo(
        tier = tier,
        serial = "TD-$year-$codeTag-$hrs",
        shortSerial = "TD-$year-$codeTag",
        serialSuffix = suffix,
        monoKey = singleKey,
    )
}

fun resolveDnaBannerChoice(snapshot: WinterRewindSnapshot): WinterRewindDnaBannerChoice {
    val topGenre = snapshot.genres.firstOrNull()?.name.orEmpty().lowercase(Locale.ROOT)
    val isAction = topGenre.contains("экшен") || topGenre.contains("action")
    if (isAction) {
        val actionEntry = snapshot.top5.drop(1).firstOrNull {
            !it.bannerUrl.isNullOrBlank() &&
                (it.genres.contains("экшен", ignoreCase = true) || it.genres.contains("action", ignoreCase = true))
        } ?: snapshot.top5.drop(1).firstOrNull {
            !it.coverUrl.isNullOrBlank() &&
                (it.genres.contains("экшен", ignoreCase = true) || it.genres.contains("action", ignoreCase = true))
        }
        if (actionEntry != null) {
            return WinterRewindDnaBannerChoice(
                imageUrl = actionEntry.bannerUrl ?: actionEntry.coverUrl,
                sourceTitle = actionEntry.title,
                sourceKind = WinterRewindDnaSourceKind.ACTION_MATCH,
            )
        }
    }
    val first = snapshot.top5.firstOrNull()
    if (first != null && (!first.bannerUrl.isNullOrBlank() || !first.coverUrl.isNullOrBlank())) {
        return WinterRewindDnaBannerChoice(
            imageUrl = first.bannerUrl ?: first.coverUrl,
            sourceTitle = first.title,
            sourceKind = WinterRewindDnaSourceKind.NUMBER_ONE,
        )
    }
    return WinterRewindDnaBannerChoice(
        imageUrl = null,
        sourceTitle = snapshot.genres.firstOrNull()?.name ?: if (isAction) "Action" else "Fantasy",
        sourceKind = WinterRewindDnaSourceKind.GENRE_FALLBACK,
    )
}

private const val DBG_COVER_FRIEREN =
    "https://s4.anilist.co/file/anilistcdn/media/anime/cover/medium/bx154587-qQTzQnEJJ3oB.jpg"
private const val DBG_COVER_HXH =
    "https://s4.anilist.co/file/anilistcdn/media/anime/cover/medium/bx11061-y5gsT1hoHuHw.png"
private const val DBG_COVER_BERSERK =
    "https://s4.anilist.co/file/anilistcdn/media/manga/cover/medium/bx30002-Cul4OeN7bYtn.jpg"
private const val DBG_COVER_86 =
    "https://s4.anilist.co/file/anilistcdn/media/manga/cover/medium/bx98610-TIf7R1gkU0vc.jpg"
private const val DBG_COVER_APOTHECARY =
    "https://s4.anilist.co/file/anilistcdn/media/anime/cover/medium/bx161645-QLbzHXiYRgV2.jpg"
private const val DBG_COVER_CSM =
    "https://s4.anilist.co/file/anilistcdn/media/manga/cover/medium/bx105778-euxXZEIfDY2u.png"
private const val DBG_COVER_SOLO =
    "https://s4.anilist.co/file/anilistcdn/media/anime/cover/medium/bx151807-it355ZgzquUd.png"
private const val DBG_COVER_REZERO =
    "https://s4.anilist.co/file/anilistcdn/media/manga/cover/medium/bx85737-WkWOr5EgwPyo.jpg"
private const val DBG_COVER_MUSHOKU =
    "https://s4.anilist.co/file/anilistcdn/media/manga/cover/medium/nx85470-jt6BF9tDWB2X.jpg"

fun debugWinterRewindSnapshot(
    profile: String,
    year: Int = 2026,
    isRussian: Boolean = true,
): WinterRewindSnapshot {
    val key = profile.trim().uppercase(Locale.ROOT)
    val monthsLegend = listOf(22, 18, 29, 34, 27, 36, 38, 49, 41, 58, 42, 34)
    val monthsActive = listOf(10, 8, 12, 14, 13, 15, 16, 18, 20, 22, 28, 16)
    val monthsCasual = listOf(2, 2, 3, 4, 3, 4, 4, 5, 6, 6, 7, 8)
    return when (key) {
        "NEWBIE" -> WinterRewindSnapshot(
            year = year,
            nickname = "@NewReader",
            isNewbie = true,
            titlesCount = 2,
            unitsCount = 0,
            hoursCount = 0,
            activeDays = 0,
            longestStreak = 0,
            achievementsCount = 0,
            marathonDateLabel = "",
            marathonCount = 0,
            peakMonthName = "",
            peakMonthIndex = 0,
            peakHourLabel = "",
            monthlyCounts = List(12) { 0 },
            mediaShares = emptyList(),
            top5 = listOf(
                WinterRewindTopEntry(
                    "Sousou no Frieren",
                    WinterRewindMediaKey.ANIME,
                    "Madhouse",
                    "Fantasy",
                    0,
                    0,
                    coverUrl = DBG_COVER_FRIEREN,
                ),
                WinterRewindTopEntry(
                    "Hunter × Hunter (2011)",
                    WinterRewindMediaKey.ANIME,
                    "Madhouse",
                    "Action",
                    0,
                    0,
                    coverUrl = DBG_COVER_HXH,
                ),
                WinterRewindTopEntry(
                    "Berserk",
                    WinterRewindMediaKey.MANGA,
                    "K. Miura",
                    "Dark Fantasy",
                    0,
                    0,
                    coverUrl = DBG_COVER_BERSERK,
                ),
            ),
            genres = emptyList(),
            activeMediaMask = 0,
        )
        "CASUAL" -> {
            val shares = listOf(
                WinterRewindMediaShare(
                    WinterRewindMediaKey.ANIME,
                    62,
                    34,
                    14,
                    "Hunter × Hunter",
                    coverUrl = DBG_COVER_HXH,
                ),
                WinterRewindMediaShare(
                    WinterRewindMediaKey.MANGA,
                    38,
                    20,
                    8,
                    "Chainsaw Man",
                    coverUrl = DBG_COVER_CSM,
                ),
            )
            WinterRewindSnapshot(
                year = year,
                nickname = "@EveningWatch",
                isNewbie = false,
                titlesCount = 7,
                unitsCount = 54,
                hoursCount = 22,
                activeDays = 34,
                longestStreak = 5,
                achievementsCount = 4,
                marathonDateLabel = if (isRussian) "15 дек" else "Dec 15",
                marathonCount = 7,
                peakMonthName = if (isRussian) "Декабрь" else "December",
                peakMonthIndex = 11,
                peakHourLabel = "22:15",
                monthlyCounts = monthsCasual,
                mediaShares = shares,
                top5 = listOf(
                    WinterRewindTopEntry(
                        "Hunter × Hunter (2011)",
                        WinterRewindMediaKey.ANIME,
                        "Madhouse",
                        if (isRussian) "Экшен" else "Action",
                        8,
                        20,
                        coverUrl = DBG_COVER_HXH,
                    ),
                    WinterRewindTopEntry(
                        "Chainsaw Man",
                        WinterRewindMediaKey.MANGA,
                        if (isRussian) "Т. Фудзимото" else "T. Fujimoto",
                        if (isRussian) "Экшен" else "Action",
                        5,
                        14,
                        coverUrl = DBG_COVER_CSM,
                    ),
                    WinterRewindTopEntry(
                        "Sousou no Frieren",
                        WinterRewindMediaKey.ANIME,
                        "Madhouse",
                        if (isRussian) "Фэнтези" else "Fantasy",
                        4,
                        10,
                        coverUrl = DBG_COVER_FRIEREN,
                    ),
                    WinterRewindTopEntry(
                        "Solo Leveling",
                        WinterRewindMediaKey.ANIME,
                        "A-1 Pictures",
                        if (isRussian) "Экшен" else "Action",
                        3,
                        6,
                        coverUrl = DBG_COVER_SOLO,
                    ),
                    WinterRewindTopEntry(
                        "Kusuriya no Hitorigoto",
                        WinterRewindMediaKey.ANIME,
                        "OLM / TOHO",
                        if (isRussian) "Детектив" else "Mystery",
                        2,
                        4,
                        coverUrl = DBG_COVER_APOTHECARY,
                    ),
                ),
                genres = listOf(
                    WinterRewindGenreShare(if (isRussian) "Экшен" else "Action", 48),
                    WinterRewindGenreShare(if (isRussian) "Фэнтези" else "Fantasy", 28),
                    WinterRewindGenreShare(if (isRussian) "Детектив" else "Mystery", 14),
                    WinterRewindGenreShare(if (isRussian) "Драма" else "Drama", 10),
                ),
                activeMediaMask = computeActiveMediaMask(shares),
            )
        }
        "ACTIVE" -> {
            val shares = listOf(
                WinterRewindMediaShare(
                    WinterRewindMediaKey.ANIME,
                    52,
                    98,
                    46,
                    "Kusuriya no Hitorigoto",
                    coverUrl = DBG_COVER_APOTHECARY,
                ),
                WinterRewindMediaShare(
                    WinterRewindMediaKey.NOVEL,
                    48,
                    94,
                    42,
                    "86: Eighty Six",
                    coverUrl = DBG_COVER_86,
                ),
            )
            WinterRewindSnapshot(
                year = year,
                nickname = "@MinaNovels",
                isNewbie = false,
                titlesCount = 29,
                unitsCount = 192,
                hoursCount = 88,
                activeDays = 118,
                longestStreak = 14,
                achievementsCount = 9,
                marathonDateLabel = if (isRussian) "19 ноя" else "Nov 19",
                marathonCount = 22,
                peakMonthName = if (isRussian) "Ноябрь" else "November",
                peakMonthIndex = 10,
                peakHourLabel = "00:15",
                monthlyCounts = monthsActive,
                mediaShares = shares,
                top5 = listOf(
                    WinterRewindTopEntry(
                        "86: Eighty Six",
                        WinterRewindMediaKey.NOVEL,
                        if (isRussian) "А. Асато" else "A. Asato",
                        if (isRussian) "Драма · Фантастика" else "Drama · Sci-Fi",
                        26,
                        44,
                        coverUrl = DBG_COVER_86,
                    ),
                    WinterRewindTopEntry(
                        "Kusuriya no Hitorigoto",
                        WinterRewindMediaKey.ANIME,
                        "OLM / TOHO",
                        if (isRussian) "Детектив · История" else "Mystery · Historical",
                        22,
                        24,
                        coverUrl = DBG_COVER_APOTHECARY,
                    ),
                    WinterRewindTopEntry(
                        "Sousou no Frieren",
                        WinterRewindMediaKey.ANIME,
                        "Madhouse",
                        if (isRussian) "Фэнтези" else "Fantasy",
                        19,
                        28,
                        coverUrl = DBG_COVER_FRIEREN,
                    ),
                    WinterRewindTopEntry(
                        "Re:Zero",
                        WinterRewindMediaKey.NOVEL,
                        if (isRussian) "Т. Нагацуки" else "T. Nagatsuki",
                        if (isRussian) "Фэнтези · Драма" else "Fantasy · Drama",
                        12,
                        28,
                        coverUrl = DBG_COVER_REZERO,
                    ),
                    WinterRewindTopEntry(
                        "Mushoku Tensei",
                        WinterRewindMediaKey.NOVEL,
                        "Rifujin na Magonote",
                        if (isRussian) "Фэнтези" else "Fantasy",
                        9,
                        22,
                        coverUrl = DBG_COVER_MUSHOKU,
                    ),
                ),
                genres = listOf(
                    WinterRewindGenreShare(if (isRussian) "Детектив и мистика" else "Mystery", 36),
                    WinterRewindGenreShare(if (isRussian) "Драма" else "Drama", 30),
                    WinterRewindGenreShare(if (isRussian) "Фэнтези" else "Fantasy", 24),
                    WinterRewindGenreShare(if (isRussian) "Фантастика" else "Sci-Fi", 10),
                ),
                activeMediaMask = computeActiveMediaMask(shares),
            )
        }
        else -> {
            val shares = listOf(
                WinterRewindMediaShare(
                    WinterRewindMediaKey.ANIME,
                    42,
                    180,
                    78,
                    "Sousou no Frieren",
                    coverUrl = DBG_COVER_FRIEREN,
                ),
                WinterRewindMediaShare(
                    WinterRewindMediaKey.MANGA,
                    31,
                    133,
                    54,
                    "Berserk",
                    coverUrl = DBG_COVER_BERSERK,
                ),
                WinterRewindMediaShare(
                    WinterRewindMediaKey.NOVEL,
                    27,
                    115,
                    54,
                    "86: Eighty Six",
                    coverUrl = DBG_COVER_86,
                ),
            )
            WinterRewindSnapshot(
                year = year,
                nickname = "@KuroReader",
                isNewbie = false,
                titlesCount = 64,
                unitsCount = 428,
                hoursCount = 186,
                activeDays = 214,
                longestStreak = 28,
                achievementsCount = 19,
                marathonDateLabel = if (isRussian) "14 авг" else "Aug 14",
                marathonCount = 31,
                peakMonthName = if (isRussian) "Октябрь" else "October",
                peakMonthIndex = 9,
                peakHourLabel = "23:45",
                monthlyCounts = monthsLegend,
                mediaShares = shares,
                top5 = listOf(
                    WinterRewindTopEntry(
                        "Sousou no Frieren",
                        WinterRewindMediaKey.ANIME,
                        "Madhouse",
                        if (isRussian) "Фэнтези · Приключения" else "Fantasy · Adventure",
                        34,
                        28,
                        coverUrl = DBG_COVER_FRIEREN,
                    ),
                    WinterRewindTopEntry(
                        "Hunter × Hunter (2011)",
                        WinterRewindMediaKey.ANIME,
                        "Madhouse",
                        if (isRussian) "Экшен · Приключения" else "Action · Adventure",
                        28,
                        42,
                        coverUrl = DBG_COVER_HXH,
                    ),
                    WinterRewindTopEntry(
                        "Berserk",
                        WinterRewindMediaKey.MANGA,
                        if (isRussian) "К. Миура" else "K. Miura",
                        if (isRussian) "Тёмное фэнтези" else "Dark Fantasy",
                        24,
                        64,
                        coverUrl = DBG_COVER_BERSERK,
                    ),
                    WinterRewindTopEntry(
                        "86: Eighty Six",
                        WinterRewindMediaKey.NOVEL,
                        if (isRussian) "А. Асато" else "A. Asato",
                        if (isRussian) "Драма · Фантастика" else "Drama · Sci-Fi",
                        21,
                        36,
                        coverUrl = DBG_COVER_86,
                    ),
                    WinterRewindTopEntry(
                        "Kusuriya no Hitorigoto",
                        WinterRewindMediaKey.ANIME,
                        "OLM / TOHO",
                        if (isRussian) "Детектив · История" else "Mystery · Historical",
                        18,
                        24,
                        coverUrl = DBG_COVER_APOTHECARY,
                    ),
                ),
                genres = listOf(
                    WinterRewindGenreShare(if (isRussian) "Экшен и приключения" else "Action & Adventure", 38),
                    WinterRewindGenreShare(if (isRussian) "Фэнтези" else "Fantasy", 27),
                    WinterRewindGenreShare(if (isRussian) "Драма" else "Drama", 21),
                    WinterRewindGenreShare(if (isRussian) "Детектив" else "Mystery", 14),
                ),
                activeMediaMask = computeActiveMediaMask(shares),
            )
        }
    }
}
