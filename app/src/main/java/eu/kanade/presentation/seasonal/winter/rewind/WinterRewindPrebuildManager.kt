package eu.kanade.presentation.seasonal.winter.rewind

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.PowerManager
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.presentation.seasonal.winter.loadWinterReaderName
import eu.kanade.presentation.seasonal.winter.loadWinterReaderStats
import eu.kanade.presentation.seasonal.winter.monthName
import eu.kanade.presentation.seasonal.winter.resolveWinterYearForSeason
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import tachiyomi.domain.achievement.repository.ActivityDataRepository
import tachiyomi.domain.entries.anime.repository.AnimeRepository
import tachiyomi.domain.entries.manga.repository.MangaRepository
import tachiyomi.domain.entries.novel.repository.NovelRepository
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.io.File
import java.time.LocalDate
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

private const val REWIND_CACHE_DIR = "winter_rewind"
private const val MIN_BATTERY_PCT_FOR_PREBUILD = 15
private const val SILENT_PREBUILD_DELAY_MS = 2_500L

fun resolveWinterRewindReviewYear(effectiveDate: LocalDate): Int =
    (resolveWinterYearForSeason(effectiveDate) - 1).coerceAtLeast(2026)

object WinterRewindPrebuildManager {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }
    private val prebuildInFlight = AtomicBoolean(false)
    private val prebuildMutex = Mutex()
    private val _cachedSnapshot = MutableStateFlow<WinterRewindSnapshot?>(null)
    val cachedSnapshot: StateFlow<WinterRewindSnapshot?> = _cachedSnapshot.asStateFlow()

    private fun cacheFile(context: Context, year: Int): File {
        val dir = File(context.filesDir, REWIND_CACHE_DIR).apply { mkdirs() }
        return File(dir, "snapshot_v3_$year.json")
    }

    fun readCachedSnapshot(context: Context, year: Int): WinterRewindSnapshot? = try {
        val file = cacheFile(context, year)
        if (!file.isFile || file.length() <= 0L) {
            null
        } else {
            json.decodeFromString<WinterRewindSnapshot>(file.readText())
        }
    } catch (_: Throwable) {
        null
    }

    fun hasReadySnapshot(context: Context, year: Int): Boolean {
        val file = cacheFile(context, year)
        return file.isFile && file.length() > 0L
    }

    fun canRunHeavyPrebuild(context: Context): Boolean {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        if (pm?.isPowerSaveMode == true) return false
        val batteryIntent = runCatching {
            context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        }.getOrNull()
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        if (level >= 0 && scale > 0) {
            val pct = (level * 100) / scale
            if (pct < MIN_BATTERY_PCT_FOR_PREBUILD) return false
        }
        return true
    }

    suspend fun loadCachedSnapshotIfPresent(
        context: Context,
        reviewYear: Int,
    ): WinterRewindSnapshot? = withContext(Dispatchers.IO) {
        val cached = readCachedSnapshot(context, reviewYear)
        if (cached != null) {
            _cachedSnapshot.value = cached
        }
        cached
    }

    suspend fun scheduleSilentPrebuildIfNeeded(
        context: Context,
        reviewYear: Int,
        isRussian: Boolean,
        isInSeason: Boolean,
    ) {
        if (!isInSeason) return
        val appContext = context.applicationContext ?: context
        val readyYear = runCatching { Injekt.get<UiPreferences>().winterRewindReadyYear().get() }.getOrDefault(0)
        if (readyYear == reviewYear && hasReadySnapshot(appContext, reviewYear)) {
            val cached = loadCachedSnapshotIfPresent(appContext, reviewYear)
            if (cached != null) return
        }
        if (!prebuildInFlight.compareAndSet(false, true)) return
        try {
            prebuildMutex.withLock {
                delay(SILENT_PREBUILD_DELAY_MS)
                val recheckedReady = runCatching {
                    Injekt.get<UiPreferences>().winterRewindReadyYear().get()
                }.getOrDefault(0)
                if (recheckedReady == reviewYear && hasReadySnapshot(appContext, reviewYear)) {
                    val existing = loadCachedSnapshotIfPresent(appContext, reviewYear)
                    if (existing != null) return@withLock
                }
                if (!canRunHeavyPrebuild(appContext)) return@withLock
                loadOrBuildSnapshot(
                    context = appContext,
                    reviewYear = reviewYear,
                    isRussian = isRussian,
                    forceRefresh = false,
                )
            }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: OutOfMemoryError) {
            // Silent guard: skip prebuild cleanly under severe memory pressure.
        } catch (_: Throwable) {
            // Silent guard: never crash Home on background recap prebuild.
        } finally {
            prebuildInFlight.set(false)
        }
    }

    suspend fun loadOrBuildSnapshot(
        context: Context,
        reviewYear: Int,
        isRussian: Boolean,
        forceRefresh: Boolean = false,
        debugProfileOverride: String = "AUTO",
    ): WinterRewindSnapshot = withContext(Dispatchers.IO) {
        val overrideKey = debugProfileOverride.trim().uppercase(Locale.ROOT)
        if (overrideKey != "AUTO" && overrideKey.isNotBlank()) {
            return@withContext debugWinterRewindSnapshot(overrideKey, year = reviewYear, isRussian = isRussian)
        }
        if (!forceRefresh) {
            readCachedSnapshot(context, reviewYear)?.let { cached ->
                _cachedSnapshot.value = cached
                if (cached.hasEnoughData) {
                    runCatching { Injekt.get<UiPreferences>().winterRewindReadyYear().set(reviewYear) }
                }
                return@withContext cached
            }
        }
        val built = buildSnapshotFromRepositories(reviewYear = reviewYear, isRussian = isRussian)
        persistAtomic(context, built)
        _cachedSnapshot.value = built
        if (built.hasEnoughData) {
            runCatching { Injekt.get<UiPreferences>().winterRewindReadyYear().set(reviewYear) }
        }
        built
    }

    private fun persistAtomic(context: Context, snapshot: WinterRewindSnapshot) {
        val target = cacheFile(context, snapshot.year)
        val tmp = File(target.parentFile, "${target.name}.tmp")
        try {
            val payload = json.encodeToString(snapshot)
            tmp.writeText(payload)
            if (tmp.length() > 0L) {
                if (target.exists()) target.delete()
                tmp.renameTo(target)
            }
        } catch (cancellation: CancellationException) {
            tmp.delete()
            throw cancellation
        } catch (_: OutOfMemoryError) {
            tmp.delete()
        } catch (_: Throwable) {
            tmp.delete()
        }
    }

    private suspend fun buildSnapshotFromRepositories(
        reviewYear: Int,
        isRussian: Boolean,
    ): WinterRewindSnapshot {
        val baseStats = loadWinterReaderStats(reviewYear = reviewYear, isRussian = isRussian)
        val rawName = loadWinterReaderName().orEmpty().trim()
        val nickname = when {
            rawName.isBlank() -> ""
            rawName.startsWith("@") -> rawName
            else -> "@$rawName"
        }

        val mangaRepo = runCatching { Injekt.get<MangaRepository>() }.getOrNull()
        val animeRepo = runCatching { Injekt.get<AnimeRepository>() }.getOrNull()
        val novelRepo = runCatching { Injekt.get<NovelRepository>() }.getOrNull()
        val activityRepo = runCatching { Injekt.get<ActivityDataRepository>() }.getOrNull()

        val mangas = safeSuspend { mangaRepo?.getLibraryManga().orEmpty() }.orEmpty()
        val animes = safeSuspend { animeRepo?.getLibraryAnime().orEmpty() }.orEmpty()
        val novels = safeSuspend { novelRepo?.getLibraryNovel().orEmpty() }.orEmpty()

        val animeUnits = animes.sumOf { it.seenCount.coerceAtLeast(0L) }.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        val mangaUnits = mangas.sumOf { it.readCount.coerceAtLeast(0L) }.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        val novelUnits = novels.sumOf { it.readCount.coerceAtLeast(0L) }.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        val animeHours = ((animeUnits * 22L) / 60L).toInt().coerceAtLeast(if (animeUnits > 0) 1 else 0)
        val mangaHours = ((mangaUnits * 8L) / 60L).toInt().coerceAtLeast(if (mangaUnits > 0) 1 else 0)
        val novelHours = ((novelUnits * 15L) / 60L).toInt().coerceAtLeast(if (novelUnits > 0) 1 else 0)
        val totalHours = baseStats.totalHours.coerceAtLeast(animeHours + mangaHours + novelHours)

        fun cleanGenres(raw: List<String>?): String {
            val all = raw.orEmpty().map { it.trim() }.filter { it.isNotEmpty() }
            val filtered = all.filterNot { isNonGenreMetaTag(it) }
            return (filtered.ifEmpty { all }).take(2).joinToString(" · ")
        }

        val topAnime = animes.maxByOrNull { it.seenCount }
        val topManga = mangas.maxByOrNull { it.readCount }
        val topNovel = novels.maxByOrNull { it.readCount }

        val top5 = buildList {
            animes.sortedByDescending { it.seenCount }.take(3).forEach { item ->
                if (item.seenCount > 0L) {
                    val title = item.anime.customTitle?.takeIf { it.isNotBlank() } ?: item.anime.title
                    add(
                        WinterRewindTopEntry(
                            title = title,
                            mediaKey = WinterRewindMediaKey.ANIME,
                            subtitle = item.anime.author?.trim().orEmpty(),
                            genres = cleanGenres(item.anime.genre),
                            hours = ((item.seenCount * 22L) / 60L).toInt().coerceAtLeast(1),
                            unitCount = item.seenCount.toInt(),
                            coverUrl = item.anime.thumbnailUrl,
                            entryId = item.anime.id,
                            sourceId = item.anime.source,
                            isFavorite = item.anime.favorite,
                            coverLastModified = item.anime.coverLastModified,
                        ),
                    )
                }
            }
            mangas.sortedByDescending { it.readCount }.take(3).forEach { item ->
                if (item.readCount > 0L) {
                    val title = item.manga.customTitle?.takeIf { it.isNotBlank() } ?: item.manga.title
                    add(
                        WinterRewindTopEntry(
                            title = title,
                            mediaKey = WinterRewindMediaKey.MANGA,
                            subtitle = item.manga.author?.trim().orEmpty(),
                            genres = cleanGenres(item.manga.genre),
                            hours = ((item.readCount * 8L) / 60L).toInt().coerceAtLeast(1),
                            unitCount = item.readCount.toInt(),
                            coverUrl = item.manga.thumbnailUrl,
                            entryId = item.manga.id,
                            sourceId = item.manga.source,
                            isFavorite = item.manga.favorite,
                            coverLastModified = item.manga.coverLastModified,
                        ),
                    )
                }
            }
            novels.sortedByDescending { it.readCount }.take(3).forEach { item ->
                if (item.readCount > 0L) {
                    val title = item.novel.customTitle?.takeIf { it.isNotBlank() } ?: item.novel.title
                    add(
                        WinterRewindTopEntry(
                            title = title,
                            mediaKey = WinterRewindMediaKey.NOVEL,
                            subtitle = item.novel.author?.trim().orEmpty(),
                            genres = cleanGenres(item.novel.genre),
                            hours = ((item.readCount * 15L) / 60L).toInt().coerceAtLeast(1),
                            unitCount = item.readCount.toInt(),
                            coverUrl = item.novel.thumbnailUrl,
                            entryId = item.novel.id,
                            sourceId = item.novel.source,
                            isFavorite = item.novel.favorite,
                            coverLastModified = item.novel.coverLastModified,
                        ),
                    )
                }
            }
        }.sortedByDescending { it.hours }.take(5).let { initial ->
            if (initial.size >= 3) {
                initial
            } else {
                val seenIds = initial.map { it.mediaKey to it.entryId }.toMutableSet()
                val backfill = buildList {
                    animes.filter { it.anime.favorite }.sortedByDescending { it.anime.lastUpdate }.take(3)
                        .forEach { item ->
                            val title = item.anime.customTitle?.takeIf { it.isNotBlank() } ?: item.anime.title
                            add(
                                WinterRewindTopEntry(
                                    title = title,
                                    mediaKey = WinterRewindMediaKey.ANIME,
                                    subtitle = item.anime.author?.trim().orEmpty(),
                                    genres = cleanGenres(item.anime.genre),
                                    hours = 0,
                                    unitCount = 0,
                                    coverUrl = item.anime.thumbnailUrl,
                                    entryId = item.anime.id,
                                    sourceId = item.anime.source,
                                    isFavorite = item.anime.favorite,
                                    coverLastModified = item.anime.coverLastModified,
                                ),
                            )
                        }
                    mangas.filter { it.manga.favorite }.sortedByDescending { it.manga.lastUpdate }.take(3)
                        .forEach { item ->
                            val title = item.manga.customTitle?.takeIf { it.isNotBlank() } ?: item.manga.title
                            add(
                                WinterRewindTopEntry(
                                    title = title,
                                    mediaKey = WinterRewindMediaKey.MANGA,
                                    subtitle = item.manga.author?.trim().orEmpty(),
                                    genres = cleanGenres(item.manga.genre),
                                    hours = 0,
                                    unitCount = 0,
                                    coverUrl = item.manga.thumbnailUrl,
                                    entryId = item.manga.id,
                                    sourceId = item.manga.source,
                                    isFavorite = item.manga.favorite,
                                    coverLastModified = item.manga.coverLastModified,
                                ),
                            )
                        }
                    novels.filter { it.novel.favorite }.sortedByDescending { it.novel.lastUpdate }.take(3)
                        .forEach { item ->
                            val title = item.novel.customTitle?.takeIf { it.isNotBlank() } ?: item.novel.title
                            add(
                                WinterRewindTopEntry(
                                    title = title,
                                    mediaKey = WinterRewindMediaKey.NOVEL,
                                    subtitle = item.novel.author?.trim().orEmpty(),
                                    genres = cleanGenres(item.novel.genre),
                                    hours = 0,
                                    unitCount = 0,
                                    coverUrl = item.novel.thumbnailUrl,
                                    entryId = item.novel.id,
                                    sourceId = item.novel.source,
                                    isFavorite = item.novel.favorite,
                                    coverLastModified = item.novel.coverLastModified,
                                ),
                            )
                        }
                }.filter { seenIds.add(it.mediaKey to it.entryId) }
                (initial + backfill).take(5)
            }
        }

        val rawShares = listOf(
            WinterRewindMediaShare(
                key = WinterRewindMediaKey.ANIME,
                pct = baseStats.animePct,
                count = animeUnits,
                hours = animeHours,
                topTitle = topAnime?.let {
                    it.anime.customTitle?.takeIf(String::isNotBlank) ?: it.anime.title
                }.orEmpty(),
                coverUrl = topAnime?.anime?.thumbnailUrl,
                entryId = topAnime?.anime?.id ?: -1L,
                sourceId = topAnime?.anime?.source ?: -1L,
                isFavorite = topAnime?.anime?.favorite ?: true,
                coverLastModified = topAnime?.anime?.coverLastModified ?: 0L,
            ),
            WinterRewindMediaShare(
                key = WinterRewindMediaKey.MANGA,
                pct = baseStats.mangaPct,
                count = mangaUnits,
                hours = mangaHours,
                topTitle = topManga?.let {
                    it.manga.customTitle?.takeIf(String::isNotBlank) ?: it.manga.title
                }.orEmpty(),
                coverUrl = topManga?.manga?.thumbnailUrl,
                entryId = topManga?.manga?.id ?: -1L,
                sourceId = topManga?.manga?.source ?: -1L,
                isFavorite = topManga?.manga?.favorite ?: true,
                coverLastModified = topManga?.manga?.coverLastModified ?: 0L,
            ),
            WinterRewindMediaShare(
                key = WinterRewindMediaKey.NOVEL,
                pct = baseStats.novelPct,
                count = novelUnits,
                hours = novelHours,
                topTitle = topNovel?.let {
                    it.novel.customTitle?.takeIf(String::isNotBlank) ?: it.novel.title
                }.orEmpty(),
                coverUrl = topNovel?.novel?.thumbnailUrl,
                entryId = topNovel?.novel?.id ?: -1L,
                sourceId = topNovel?.novel?.source ?: -1L,
                isFavorite = topNovel?.novel?.favorite ?: true,
                coverLastModified = topNovel?.novel?.coverLastModified ?: 0L,
            ),
        ).filter { it.count > 0 || it.pct > 0 }
            .sortedByDescending { it.pct }

        val monthlyRaw = safeSuspend { activityRepo?.getLastTwelveMonthsStats().orEmpty() }.orEmpty()
        val monthlyCounts = IntArray(12)
        monthlyRaw.forEach { (ym, stat) ->
            val idx = (ym.monthValue - 1).coerceIn(0, 11)
            monthlyCounts[idx] = monthlyCounts[idx] + stat.chaptersRead + stat.episodesWatched
        }
        val peakIdx = monthlyCounts.indices.maxByOrNull { monthlyCounts[it] } ?: 0
        val peakMonth = baseStats.peakMonthLabel.ifBlank { monthName(peakIdx + 1, isRussian) }

        val genreFreq = mutableMapOf<String, Int>()
        animes.filter { it.seenCount > 0L }.forEach { item ->
            item.anime.genre.orEmpty().forEach { g ->
                val clean = g.trim()
                if (clean.isNotEmpty() && !isNonGenreMetaTag(clean)) {
                    genreFreq[clean] = (genreFreq[clean] ?: 0) + 1
                }
            }
        }
        mangas.filter { it.readCount > 0L }.forEach { item ->
            item.manga.genre.orEmpty().forEach { g ->
                val clean = g.trim()
                if (clean.isNotEmpty() && !isNonGenreMetaTag(clean)) {
                    genreFreq[clean] = (genreFreq[clean] ?: 0) + 1
                }
            }
        }
        novels.filter { it.readCount > 0L }.forEach { item ->
            item.novel.genre.orEmpty().forEach { g ->
                val clean = g.trim()
                if (clean.isNotEmpty() && !isNonGenreMetaTag(clean)) {
                    genreFreq[clean] = (genreFreq[clean] ?: 0) + 1
                }
            }
        }
        val topGenresRaw = genreFreq.entries.sortedByDescending { it.value }.take(4)
        val genreTotal = topGenresRaw.sumOf { it.value }.coerceAtLeast(1)
        val genres = if (topGenresRaw.isNotEmpty()) {
            val pcts = IntArray(topGenresRaw.size) { topGenresRaw[it].value * 100 / genreTotal }
            val rem = 100 - pcts.sum()
            if (rem > 0) pcts[0] += rem
            topGenresRaw.mapIndexed { idx, entry -> WinterRewindGenreShare(entry.key, pcts[idx]) }
        } else {
            emptyList()
        }

        val isNewbie = (animeUnits + mangaUnits + novelUnits) <= 0
        return WinterRewindSnapshot(
            year = reviewYear,
            nickname = nickname,
            isNewbie = isNewbie,
            titlesCount = baseStats.titlesCount,
            unitsCount = baseStats.chaptersAndEpisodes.coerceAtLeast(animeUnits + mangaUnits + novelUnits),
            hoursCount = totalHours,
            activeDays = baseStats.activeDays,
            longestStreak = baseStats.longestStreak,
            achievementsCount = baseStats.achievementsUnlocked,
            marathonDateLabel = baseStats.marathonDayLabel,
            marathonCount = baseStats.marathonDayCount,
            peakMonthName = peakMonth,
            peakMonthIndex = peakIdx,
            peakHourLabel = baseStats.peakHourLabel.ifBlank { "23:30" },
            monthlyCounts = monthlyCounts.toList(),
            mediaShares = rawShares,
            top5 = top5,
            genres = genres,
            activeMediaMask = computeActiveMediaMask(rawShares),
        )
    }

    private suspend fun <T> safeSuspend(block: suspend () -> T): T? = try {
        block()
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (_: Throwable) {
        null
    }
}
