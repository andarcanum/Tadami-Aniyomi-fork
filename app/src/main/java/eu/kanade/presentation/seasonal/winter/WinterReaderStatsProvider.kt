package eu.kanade.presentation.seasonal.winter

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.domain.ui.UserProfilePreferences
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import tachiyomi.core.common.preference.Preference
import tachiyomi.data.achievement.UserProfileManager
import tachiyomi.domain.achievement.model.DayActivity
import tachiyomi.domain.achievement.repository.ActivityDataRepository
import tachiyomi.domain.entries.anime.repository.AnimeRepository
import tachiyomi.domain.entries.manga.repository.MangaRepository
import tachiyomi.domain.entries.novel.repository.NovelRepository
import tachiyomi.domain.history.anime.repository.AnimeHistoryRepository
import tachiyomi.domain.history.manga.repository.MangaHistoryRepository
import tachiyomi.domain.history.novel.repository.NovelHistoryRepository
import tachiyomi.i18n.aniyomi.AYMR
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Debug profile tokens accepted by [winterDebugProfileStats]. */
const val WINTER_DEBUG_PROFILE_LEGEND = "LEGEND"
const val WINTER_DEBUG_PROFILE_ACTIVE = "ACTIVE"
const val WINTER_DEBUG_PROFILE_CASUAL = "CASUAL"
const val WINTER_DEBUG_PROFILE_NEWBIE = "NEWBIE"

/** An honest all-zero snapshot used while real stats load or if every source fails. */
fun emptyWinterReaderStats(): WinterReaderStats = WinterReaderStats(
    titlesCount = 0,
    chaptersAndEpisodes = 0,
    longestStreak = 0,
    animePct = 0,
    mangaPct = 0,
    novelPct = 0,
    topTitle = "",
    topCoverUrl = null,
    peakHourLabel = "",
    hasAllThreeMedia = false,
)

/**
 * Deterministic simulated statistics for the debug lab. These mirror the four
 * READER_PROFILES of the v7.2 prototype so the legend/epic draws can be tested on
 * any date without touching the real database.
 */
fun winterDebugProfileStats(
    profile: String,
    isRussian: Boolean = isWinterRussianDefaultLocale(),
): WinterReaderStats? = when (profile.trim().uppercase(Locale.ROOT)) {
    WINTER_DEBUG_PROFILE_LEGEND -> WinterReaderStats(
        titlesCount = 64,
        chaptersAndEpisodes = 428,
        longestStreak = 28,
        animePct = 42,
        mangaPct = 31,
        novelPct = 27,
        topTitle = resolveWinterMoko(AYMR.strings.winter_stats_sample_frieren),
        topCoverUrl = null,
        peakHourLabel = "23:45",
        hasAllThreeMedia = true,
        totalHours = 186,
        activeDays = 214,
        achievementsUnlocked = 19,
        marathonDayLabel = resolveWinterMoko(AYMR.strings.winter_stats_sample_aug14),
        marathonDayCount = 31,
        hasMarathonBadge = true,
        peakMonthLabel = monthName(10, isRussian),
        readerArchetype = resolveWinterMoko(AYMR.strings.winter_stats_arch_three_worlds),
    )
    WINTER_DEBUG_PROFILE_ACTIVE -> WinterReaderStats(
        titlesCount = 29,
        chaptersAndEpisodes = 164,
        longestStreak = 16,
        animePct = 18,
        mangaPct = 24,
        novelPct = 58,
        topTitle = "86",
        topCoverUrl = null,
        peakHourLabel = "00:20",
        hasAllThreeMedia = true,
        totalHours = 84,
        activeDays = 112,
        achievementsUnlocked = 9,
        marathonDayLabel = resolveWinterMoko(AYMR.strings.winter_stats_sample_nov3),
        marathonDayCount = 19,
        hasMarathonBadge = true,
        peakMonthLabel = monthName(11, isRussian),
        readerArchetype = resolveWinterMoko(AYMR.strings.winter_stats_arch_novel),
    )
    WINTER_DEBUG_PROFILE_CASUAL -> WinterReaderStats(
        titlesCount = 14,
        chaptersAndEpisodes = 42,
        longestStreak = 5,
        animePct = 54,
        mangaPct = 30,
        novelPct = 16,
        topTitle = resolveWinterMoko(AYMR.strings.winter_stats_sample_frieren),
        topCoverUrl = null,
        peakHourLabel = "23:10",
        hasAllThreeMedia = true,
        totalHours = 22,
        activeDays = 34,
        achievementsUnlocked = 3,
        marathonDayLabel = resolveWinterMoko(AYMR.strings.winter_stats_sample_oct20),
        marathonDayCount = 7,
        peakMonthLabel = monthName(12, isRussian),
        readerArchetype = resolveWinterMoko(AYMR.strings.winter_stats_arch_anime),
    )
    WINTER_DEBUG_PROFILE_NEWBIE -> WinterReaderStats(
        titlesCount = 0,
        chaptersAndEpisodes = 0,
        longestStreak = 0,
        animePct = 0,
        mangaPct = 0,
        novelPct = 0,
        topTitle = "",
        topCoverUrl = null,
        peakHourLabel = "",
        hasAllThreeMedia = false,
    )
    else -> null
}

/**
 * Collects real reader statistics from the existing repositories without ever
 * throwing into composition:
 * - title counts and media mix come from the three library repositories,
 * - chapters/episodes come from the current review year's activity stats
 *   (falling back to cumulative library progress when no activity rows exist),
 * - the streak is the longest run of days with reading/watching activity.
 *
 * Hourly telemetry does not exist in Tadami, so [WinterReaderStats.peakHourLabel]
 * stays blank for real readers; the UI omits the peak-time phrase gracefully.
 */
suspend fun loadWinterReaderStats(
    reviewYear: Int,
    isRussian: Boolean = isWinterRussianDefaultLocale(),
): WinterReaderStats = withContext(Dispatchers.IO) {
    try {
        val mangaRepository = winterSafely { Injekt.get<MangaRepository>() }
        val animeRepository = winterSafely { Injekt.get<AnimeRepository>() }
        val novelRepository = winterSafely { Injekt.get<NovelRepository>() }
        val mangaHistoryRepository = winterSafely { Injekt.get<MangaHistoryRepository>() }
        val animeHistoryRepository = winterSafely { Injekt.get<AnimeHistoryRepository>() }
        val novelHistoryRepository = winterSafely { Injekt.get<NovelHistoryRepository>() }
        val activityRepository = winterSafely { Injekt.get<ActivityDataRepository>() }

        val mangas = winterSafely { mangaRepository?.getLibraryManga().orEmpty() }.orEmpty()
        val animes = winterSafely { animeRepository?.getLibraryAnime().orEmpty() }.orEmpty()
        val novels = winterSafely { novelRepository?.getLibraryNovel().orEmpty() }.orEmpty()

        val titlesCount = mangas.size + animes.size + novels.size
        val mangaProgress = mangas.sumOf { it.readCount.coerceAtLeast(0L) }
        val animeProgress = animes.sumOf { it.seenCount.coerceAtLeast(0L) }
        val novelProgress = novels.sumOf { it.readCount.coerceAtLeast(0L) }
        val (animePct, mangaPct, novelPct) = if (mangaProgress + animeProgress + novelProgress > 0L) {
            winterMediaMix(
                anime = animeProgress.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),
                manga = mangaProgress.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),
                novel = novelProgress.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),
            )
        } else {
            winterMediaMix(
                anime = animes.size,
                manga = mangas.size,
                novel = novels.size,
            )
        }

        val activity = winterSafely {
            activityRepository?.getActivityData(365)?.first().orEmpty()
        }.orEmpty()
        val longestStreak = winterLongestStreak(activity)

        val monthlyStats = winterSafely {
            activityRepository?.getLastTwelveMonthsStats().orEmpty()
        }.orEmpty()
        val reviewYearStats = monthlyStats.filter { it.first.year == reviewYear }
        val countedMonths = if (reviewYearStats.isNotEmpty()) reviewYearStats else monthlyStats
        val activityChapters = countedMonths.sumOf {
            (it.second.chaptersRead + it.second.episodesWatched).toLong()
        }
        val libraryProgress = mangas.sumOf { it.readCount } +
            animes.sumOf { it.seenCount } +
            novels.sumOf { it.readCount }
        val chapters = (if (activityChapters > 0L) activityChapters else libraryProgress)
            .coerceIn(0L, Int.MAX_VALUE.toLong())
            .toInt()

        val candidates = buildList {
            mangas.forEach { item ->
                add(
                    WinterTopTitle(
                        read = item.readCount,
                        total = item.totalChapters,
                        title = item.manga.customTitle?.takeIf { it.isNotBlank() } ?: item.manga.title,
                        coverUrl = item.manga.thumbnailUrl,
                    ),
                )
            }
            animes.forEach { item ->
                add(
                    WinterTopTitle(
                        read = item.seenCount,
                        total = item.totalCount,
                        title = item.anime.customTitle?.takeIf { it.isNotBlank() } ?: item.anime.title,
                        coverUrl = item.anime.thumbnailUrl,
                    ),
                )
            }
            novels.forEach { item ->
                add(
                    WinterTopTitle(
                        read = item.readCount,
                        total = item.totalChapters,
                        title = item.novel.customTitle?.takeIf { it.isNotBlank() } ?: item.novel.title,
                        coverUrl = item.novel.thumbnailUrl,
                    ),
                )
            }
        }
        val mangaCoverById = mangas.associate { it.manga.id to (it.manga.thumbnailUrl) }
        val animeCoverById = animes.associate { it.anime.id to (it.anime.thumbnailUrl) }
        val novelCoverById = novels.associate { it.novel.id to (it.novel.thumbnailUrl) }
        val mangaTitleById = mangas.associate {
            it.manga.id to (it.manga.customTitle?.takeIf { t -> t.isNotBlank() } ?: it.manga.title)
        }
        val animeTitleById = animes.associate {
            it.anime.id to (it.anime.customTitle?.takeIf { t -> t.isNotBlank() } ?: it.anime.title)
        }
        val novelTitleById = novels.associate {
            it.novel.id to (it.novel.customTitle?.takeIf { t -> t.isNotBlank() } ?: it.novel.title)
        }

        // Scope topTitle to actual reviewYear activity history first so an old 2023 title
        // never steals "Main Story of 2026"; fall back to cumulative progress only if empty.
        val zone = ZoneId.systemDefault()
        val yearCandidates = buildList {
            val mangaHistory = winterSafely {
                mangaHistoryRepository?.getMangaHistory("")?.first().orEmpty()
            }.orEmpty()
            mangaHistory
                .filter { row ->
                    val d = row.readAt?.time ?: return@filter false
                    Instant.ofEpochMilli(d).atZone(zone).year == reviewYear
                }
                .groupBy { it.mangaId }
                .forEach { (id, rows) ->
                    val title = mangaTitleById[id] ?: rows.firstOrNull()?.title.orEmpty()
                    if (title.isNotBlank()) {
                        add(
                            WinterTopTitle(
                                read = rows.size.toLong(),
                                total = rows.sumOf { it.readDuration.coerceAtLeast(0L) },
                                title = title,
                                coverUrl = mangaCoverById[id] ?: rows.firstOrNull()?.coverData?.url,
                            ),
                        )
                    }
                }

            val animeHistory = winterSafely {
                animeHistoryRepository?.getAnimeHistory("")?.first().orEmpty()
            }.orEmpty()
            animeHistory
                .filter { row ->
                    val d = row.seenAt?.time ?: return@filter false
                    Instant.ofEpochMilli(d).atZone(zone).year == reviewYear
                }
                .groupBy { it.animeId }
                .forEach { (id, rows) ->
                    val title = animeTitleById[id] ?: rows.firstOrNull()?.title.orEmpty()
                    if (title.isNotBlank()) {
                        add(
                            WinterTopTitle(
                                read = rows.size.toLong(),
                                total = rows.size.toLong(),
                                title = title,
                                coverUrl = animeCoverById[id] ?: rows.firstOrNull()?.coverData?.url,
                            ),
                        )
                    }
                }

            val novelHistory = winterSafely {
                novelHistoryRepository?.getNovelHistory("")?.first().orEmpty()
            }.orEmpty()
            novelHistory
                .filter { row ->
                    val d = row.readAt?.time ?: return@filter false
                    Instant.ofEpochMilli(d).atZone(zone).year == reviewYear
                }
                .groupBy { it.novelId }
                .forEach { (id, rows) ->
                    val title = novelTitleById[id] ?: rows.firstOrNull()?.title.orEmpty()
                    if (title.isNotBlank()) {
                        add(
                            WinterTopTitle(
                                read = rows.size.toLong(),
                                total = rows.sumOf { it.readDuration.coerceAtLeast(0L) },
                                title = title,
                                coverUrl = novelCoverById[id] ?: rows.firstOrNull()?.coverData?.url,
                            ),
                        )
                    }
                }
        }

        val top = yearCandidates.maxWithOrNull(
            compareBy<WinterTopTitle> { it.read }.thenBy { it.total },
        ) ?: candidates.maxWithOrNull(
            compareBy<WinterTopTitle> { it.read }.thenBy { it.total },
        )
        val reviewYearActivity = activity.filter { it.date.year == reviewYear }
        val countedDays = if (reviewYearActivity.isNotEmpty()) reviewYearActivity else activity
        val totalHours = (countedMonths.sumOf { it.second.timeInAppMinutes.toLong() } / 60L)
            .coerceIn(0L, Int.MAX_VALUE.toLong())
            .toInt()
        val activeDays = countedDays.count { it.level > 0 }
        val achievementsUnlocked = countedMonths.sumOf { it.second.achievementsUnlocked }
        val peakLevel = countedDays.maxOfOrNull { it.level } ?: 0
        val marathonDay = if (peakLevel > 0) {
            countedDays.lastOrNull { it.level == peakLevel }
        } else {
            null
        }
        val marathonLabel = marathonDay?.date?.format(
            DateTimeFormatter.ofPattern("d MMM", if (isRussian) Locale.forLanguageTag("ru") else Locale.ENGLISH),
        )?.replace(".", "").orEmpty()
        val peakMonth = countedMonths.maxByOrNull { it.second.chaptersRead + it.second.episodesWatched }
        val peakMonthCount = peakMonth?.let { it.second.chaptersRead + it.second.episodesWatched } ?: 0
        val peakMonthLabel = if (peakMonth != null && peakMonthCount > 0) {
            monthName(peakMonth.first.monthValue, isRussian)
        } else {
            ""
        }
        val hasAllThree = mangaProgress > 0L && animeProgress > 0L && novelProgress > 0L
        val hasMarathonBadge = peakLevel >= 4 && activeDays >= 30
        val archetype = resolveWinterReaderArchetype(
            hasAllThreeMedia = hasAllThree,
            chapters = chapters,
            longestStreak = longestStreak,
            marathonCount = if (hasMarathonBadge) 1 else 0,
            animePct = animePct,
            mangaPct = mangaPct,
            novelPct = novelPct,
            isRussian = isRussian,
        )

        WinterReaderStats(
            titlesCount = titlesCount,
            chaptersAndEpisodes = chapters,
            longestStreak = longestStreak,
            animePct = animePct,
            mangaPct = mangaPct,
            novelPct = novelPct,
            topTitle = top?.title.orEmpty(),
            topCoverUrl = top?.coverUrl,
            peakHourLabel = "",
            hasAllThreeMedia = hasAllThree,
            totalHours = totalHours,
            activeDays = activeDays,
            achievementsUnlocked = achievementsUnlocked,
            marathonDayLabel = marathonLabel,
            marathonDayCount = 0,
            hasMarathonBadge = hasMarathonBadge,
            peakMonthLabel = peakMonthLabel,
            readerArchetype = archetype,
        )
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (_: Throwable) {
        emptyWinterReaderStats()
    }
}

private val winterStatsCache = java.util.concurrent.ConcurrentHashMap<Pair<Int, Boolean>, WinterReaderStats>()

/**
 * Remembers [WinterReaderStats] for the current composition, returning `null` while the
 * initial DB read is still in flight (unless cached in memory or overridden).
 */
@Composable
fun rememberWinterReaderStatsOrNull(
    overrideStats: WinterReaderStats? = null,
    year: Int = 0,
): WinterReaderStats? {
    val resolvedYear = if (year > 0) {
        year
    } else {
        val today = LocalWinterSeasonState.current.effectiveDate
        remember(today) { resolveWinterYearForSeason(today) }
    }
    val isRussian = isWinterRussianLocale()
    val uiPreferences = remember { winterUiPreferencesOrNull() }
    val profilePreference = remember(uiPreferences) { uiPreferences?.winterDebugProfileOverride() }
    val debugProfile = sanitizeWinterDebugOverride(rememberWinterPreference(profilePreference) ?: "AUTO")

    val simulated = winterDebugProfileStats(debugProfile, isRussian = isRussian)
    val cacheKey = resolvedYear to isRussian
    var realStats by remember(cacheKey) { mutableStateOf(winterStatsCache[cacheKey]) }
    LaunchedEffect(cacheKey, simulated == null) {
        if (simulated == null && realStats == null) {
            val loaded = loadWinterReaderStats(reviewYear = resolvedYear - 1, isRussian = isRussian)
            winterStatsCache[cacheKey] = loaded
            realStats = loaded
        }
    }
    return overrideStats ?: simulated ?: realStats
}

/**
 * Remembers [WinterReaderStats] for the current composition:
 * 1. an explicit [overrideStats] wins (previews / tests),
 * 2. a debug profile override (LEGEND / ACTIVE / CASUAL / NEWBIE) wins next,
 * 3. otherwise the real repositories are read off the main thread and cached in memory
 *    with an all-zero snapshot as a safe fallback until ready.
 */
@Composable
fun rememberWinterReaderStats(
    overrideStats: WinterReaderStats? = null,
    year: Int = 0,
): WinterReaderStats = rememberWinterReaderStatsOrNull(
    overrideStats = overrideStats,
    year = year,
) ?: emptyWinterReaderStats()

/**
 * Best-effort display name of the current reader (used by "От Алексея · с теплом"
 * on the friend postcard). Returns null when the profile has not been named yet.
 */
suspend fun loadWinterReaderName(): String? = winterSafely {
    Injekt.get<UserProfileManager>().getCurrentProfile().username?.takeIf { it.isNotBlank() }
        ?: runCatching { Injekt.get<UserProfilePreferences>().name().get() }.getOrNull()?.takeIf { it.isNotBlank() }
}

/** Safe access to the app preferences for winter helpers that are not screen models. */
internal fun monthName(
    monthValue: Int,
    isRussian: Boolean = isWinterRussianDefaultLocale(),
): String = if (isRussian) {
    when (monthValue) {
        1 -> resolveWinterMoko(AYMR.strings.winter_stats_month_01)
        2 -> resolveWinterMoko(AYMR.strings.winter_stats_month_02)
        3 -> resolveWinterMoko(AYMR.strings.winter_stats_month_03)
        4 -> resolveWinterMoko(AYMR.strings.winter_stats_month_04)
        5 -> resolveWinterMoko(AYMR.strings.winter_stats_month_05)
        6 -> resolveWinterMoko(AYMR.strings.winter_stats_month_06)
        7 -> resolveWinterMoko(AYMR.strings.winter_stats_month_07)
        8 -> resolveWinterMoko(AYMR.strings.winter_stats_month_08)
        9 -> resolveWinterMoko(AYMR.strings.winter_stats_month_09)
        10 -> resolveWinterMoko(AYMR.strings.winter_stats_month_10)
        11 -> resolveWinterMoko(AYMR.strings.winter_stats_month_11)
        12 -> resolveWinterMoko(AYMR.strings.winter_stats_month_12)
        else -> ""
    }
} else {
    when (monthValue) {
        1 -> "January"
        2 -> "February"
        3 -> "March"
        4 -> "April"
        5 -> "May"
        6 -> "June"
        7 -> "July"
        8 -> "August"
        9 -> "September"
        10 -> "October"
        11 -> "November"
        12 -> "December"
        else -> ""
    }
}

internal fun resolveWinterReaderArchetype(
    hasAllThreeMedia: Boolean,
    chapters: Int,
    longestStreak: Int,
    marathonCount: Int,
    animePct: Int,
    mangaPct: Int,
    novelPct: Int,
    isRussian: Boolean = isWinterRussianDefaultLocale(),
): String = if (isRussian) {
    when {
        chapters <= 0 -> resolveWinterMoko(AYMR.strings.winter_stats_arch_start)
        hasAllThreeMedia && chapters >= 300 -> resolveWinterMoko(AYMR.strings.winter_stats_arch_three_worlds)
        marathonCount >= 15 -> resolveWinterMoko(AYMR.strings.winter_stats_arch_marathon)
        novelPct >= 55 -> resolveWinterMoko(AYMR.strings.winter_stats_arch_novel)
        animePct >= 55 -> resolveWinterMoko(AYMR.strings.winter_stats_arch_anime)
        mangaPct >= 55 -> resolveWinterMoko(AYMR.strings.winter_stats_arch_manga)
        longestStreak >= 14 -> resolveWinterMoko(AYMR.strings.winter_stats_arch_streak)
        else -> resolveWinterMoko(AYMR.strings.winter_stats_arch_default)
    }
} else {
    when {
        chapters <= 0 -> "First Chapter"
        hasAllThreeMedia && chapters >= 300 -> "Keeper of Three Worlds"
        marathonCount >= 15 -> "Chapter Marathoner"
        novelPct >= 55 -> "Novel Archivist"
        animePct >= 55 -> "Season Viewer"
        mangaPct >= 55 -> "Manga Master"
        longestStreak >= 14 -> "Steady Reader"
        else -> "Reader of the Year"
    }
}

internal fun winterUiPreferencesOrNull(): UiPreferences? = winterSafelySync { Injekt.get<UiPreferences>() }

private inline fun <T> winterSafelySync(block: () -> T): T? = try {
    block()
} catch (cancellation: CancellationException) {
    throw cancellation
} catch (_: Throwable) {
    null
}

private suspend fun <T> winterSafely(block: suspend () -> T): T? = try {
    block()
} catch (cancellation: CancellationException) {
    throw cancellation
} catch (_: Throwable) {
    null
}

private data class WinterTopTitle(
    val read: Long,
    val total: Long,
    val title: String,
    val coverUrl: String?,
)

private fun winterLongestStreak(activities: List<DayActivity>): Int {
    if (activities.isEmpty()) return 0
    val dates = activities.asSequence()
        .filter { it.level > 0 }
        .map { it.date }
        .distinct()
        .sorted()
        .toList()
    if (dates.isEmpty()) return 0
    var best = 1
    var current = 1
    for (index in 1 until dates.size) {
        current = if (dates[index] == dates[index - 1].plusDays(1)) current + 1 else 1
        if (current > best) best = current
    }
    return best
}

/** Percentage split that always sums to exactly 100 (or 0/0/0 when empty). */
private fun winterMediaMix(anime: Int, manga: Int, novel: Int): Triple<Int, Int, Int> {
    val total = anime + manga + novel
    if (total <= 0) return Triple(0, 0, 0)
    val raw = doubleArrayOf(
        anime * 100.0 / total,
        manga * 100.0 / total,
        novel * 100.0 / total,
    )
    val parts = IntArray(3) { kotlin.math.floor(raw[it]).toInt() }
    var remaining = 100 - parts.sum()
    val order = raw.indices.sortedByDescending { raw[it] - parts[it] }
    var cursor = 0
    while (remaining > 0) {
        parts[order[cursor % 3]] += 1
        remaining -= 1
        cursor += 1
    }
    return Triple(parts[0], parts[1], parts[2])
}

/**
 * Observes a [Preference] and returns its current value. Safe to call with a
 * null preference (returns null) so hosts never crash when Injekt is unavailable.
 */
@Composable
internal fun <T> rememberWinterPreference(preference: Preference<T>?): T? {
    var value by remember(preference) { mutableStateOf(preference?.get()) }
    LaunchedEffect(preference) {
        val active = preference ?: return@LaunchedEffect
        active.changes().collect { value = it }
    }
    return value
}
