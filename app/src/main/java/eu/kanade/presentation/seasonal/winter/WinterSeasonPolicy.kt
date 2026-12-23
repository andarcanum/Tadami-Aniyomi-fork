package eu.kanade.presentation.seasonal.winter

import android.animation.ValueAnimator
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.PowerManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.tadami.aurora.BuildConfig
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.domain.ui.model.AppTheme
import tachiyomi.presentation.core.util.collectAsState
import java.security.SecureRandom
import java.time.LocalDate
import java.time.LocalTime
import java.time.Month
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Calendar acts of the Tadami winter season.
 *
 * Act I covers the anticipation days before New Year's Eve, Act II is the New Year's
 * Eve window, and Act III is the slow thaw of the winter holidays.
 */
enum class WinterAct {
    OFF,
    ACT1_ANTICIPATION,
    ACT2_NEW_YEARS_EVE,
    ACT3_HOLIDAYS,
}

/**
 * High-level lifecycle of the seasonal winter event edition.
 *
 * - [PRE_LAUNCH]: before Dec 22, 2026 (entire feature invisible to users).
 * - [IN_SEASON]: Dec 22 – Jan 14 (active world decor and staged relic unlocks).
 * - [POST_SEASON]: after Jan 14, 2027 (world decor gone; earned relics stay forever).
 */
enum class WinterEventPhase {
    PRE_LAUNCH,
    IN_SEASON,
    POST_SEASON,
}

/**
 * Persistent ownership keys for the five Winter Treasury relics.
 */
enum class WinterRelicKey(val id: String) {
    THEME("theme"),
    WASHI("washi"),
    NENGAJO("nengajo"),
    RING("ring"),
    HATSUYOMI("hatsuyomi"),
}

/**
 * Resolved availability state for a single Winter Treasury relic.
 */
enum class WinterRelicAvailability {
    OWNED,
    CLAIMABLE,
    LOCKED_UNTIL_DEC25,
    LOCKED_UNTIL_JAN1,
    LOCKED_MISSED,
    HIDDEN_PRE_LAUNCH,
}

/**
 * How much of the winter atmosphere may be rendered on the current device.
 */
enum class WinterRenderTier {
    OFF,
    STATIC_EINK,
    STATIC_LOW_POWER,
    FULL_ANIMATED,
}

/**
 * Reason why snowfall animation is currently paused or reduced, surfaced in Appearance settings.
 */
enum class WinterSnowPauseReason {
    NONE,
    EINK,
    POWER_SAVE,
    LOW_BATTERY,
    REDUCED_MOTION,
    SPECIAL_BACKGROUND,
}

/**
 * Thermal accent family used by warm (hearth) or cool (aurora) seasonal chrome.
 */
enum class WinterThermalProfile {
    WARM_HEARTH,
    COOL_AURORA,
}

/**
 * Nengajo postcards. The four base editions are drawn at random; [OBSERVATORY] and
 * [KINTSUGI] are merit awards and are never part of the random base pool.
 */
enum class NengajoEdition(
    val id: String,
    val drawableName: String,
    val hankoTop: String,
    val hankoBottom: String,
    val isMeritOnly: Boolean,
) {
    FUSHIMI(
        id = "fushimi",
        drawableName = "nengajo_fushimi",
        hankoTop = "伏",
        hankoBottom = "見",
        isMeritOnly = false,
    ),
    HOKKAIDO(
        id = "hokkaido",
        drawableName = "nengajo_hokkaido",
        hankoTop = "北",
        hankoBottom = "海",
        isMeritOnly = false,
    ),
    TEAHOUSE(
        id = "teahouse",
        drawableName = "nengajo_teahouse",
        hankoTop = "茶",
        hankoBottom = "屋",
        isMeritOnly = false,
    ),
    CRANES(
        id = "cranes",
        drawableName = "nengajo_cranes",
        hankoTop = "鶴",
        hankoBottom = "羽",
        isMeritOnly = false,
    ),
    OBSERVATORY(
        id = "observatory",
        drawableName = "nengajo_observatory",
        hankoTop = "星",
        hankoBottom = "空",
        isMeritOnly = true,
    ),
    KINTSUGI(
        id = "kintsugi",
        drawableName = "nengajo_kintsugi",
        hankoTop = "金",
        hankoBottom = "継",
        isMeritOnly = true,
    ),
    ONSEN(
        id = "onsen",
        drawableName = "nengajo_onsen",
        hankoTop = "湯",
        hankoBottom = "雪",
        isMeritOnly = false,
    ),
    BAMBOO_MOON(
        id = "bamboo_moon",
        drawableName = "nengajo_bamboo_moon",
        hankoTop = "竹",
        hankoBottom = "月",
        isMeritOnly = false,
    ),
    DARUMA_CRAFT(
        id = "daruma_craft",
        drawableName = "nengajo_daruma_craft",
        hankoTop = "達",
        hankoBottom = "磨",
        isMeritOnly = false,
    ),
    SHRINE_BELL(
        id = "shrine_bell",
        drawableName = "nengajo_shrine_bell",
        hankoTop = "除",
        hankoBottom = "夜",
        isMeritOnly = true,
    ),
    KOTATSU_CAT(
        id = "kotatsu_cat",
        drawableName = "nengajo_kotatsu_cat",
        hankoTop = "炬",
        hankoBottom = "燵",
        isMeritOnly = true,
    ),
    PAPER_LANTERN(
        id = "paper_lantern",
        drawableName = "nengajo_paper_lantern",
        hankoTop = "天",
        hankoBottom = "灯",
        isMeritOnly = true,
    ),
    LIBRARY_SNOW(
        id = "library_snow",
        drawableName = "nengajo_library_snow",
        hankoTop = "書",
        hankoBottom = "雪",
        isMeritOnly = true,
    ),
    FUJI_DAWN(
        id = "fuji_dawn",
        drawableName = "nengajo_fuji_dawn",
        hankoTop = "初",
        hankoBottom = "日",
        isMeritOnly = true,
    ),
}

/**
 * Omikuji luck tiers ordered from the most common to the rarest pull.
 */
enum class OmikujiRarity(
    val id: String,
    val weight: Int,
    val sheenLevel: Int,
) {
    SHOKICHI(id = "shokichi", weight = 35, sheenLevel = 0),
    KICHI(id = "kichi", weight = 30, sheenLevel = 1),
    CHUKICHI(id = "chukichi", weight = 25, sheenLevel = 2),
    DAIKICHI(id = "daikichi", weight = 8, sheenLevel = 3),
    DAIDAIKICHI(id = "daidaikichi", weight = 2, sheenLevel = 4),
}

/**
 * Reader profile used by the recap and by merit edition selection.
 */
enum class WinterReaderProfile {
    LEGEND,
    ACTIVE,
    CASUAL,
    NEWBIE,
}

/**
 * Aggregate reading statistics for the year that just ended.
 */
@Immutable
data class WinterReaderStats(
    val titlesCount: Int,
    val chaptersAndEpisodes: Int,
    val longestStreak: Int,
    val animePct: Int,
    val mangaPct: Int,
    val novelPct: Int,
    val topTitle: String,
    val topCoverUrl: String?,
    val peakHourLabel: String,
    val hasAllThreeMedia: Boolean,
    val totalHours: Int = 0,
    val activeDays: Int = 0,
    val achievementsUnlocked: Int = 0,
    val marathonDayLabel: String = "",
    val marathonDayCount: Int = 0,
    val hasMarathonBadge: Boolean = false,
    val peakMonthLabel: String = "",
    val readerArchetype: String = "",
)

/**
 * Result of a single nengajo draw. [isMeritAward] is true only for profile-based merit
 * editions, not for the random base pool.
 */
@Immutable
data class NengajoDrawResult(
    val edition: NengajoEdition,
    val rarity: OmikujiRarity,
    val fortuneIndex: Int,
    val isMeritAward: Boolean,
)

/**
 * Snapshot of all winter-season decisions consumed by the UI slices.
 */
@Immutable
data class WinterSeasonState(
    val act: WinterAct,
    val thawScale: Float,
    val renderTier: WinterRenderTier,
    val thermalProfile: WinterThermalProfile,
    val seasonalEnabled: Boolean,
    val suppressAtmosphere: Boolean,
    val suppressCapsuleFrost: Boolean,
    val relicRingEnabled: Boolean,
    val debugActOverride: String,
    val eventPhase: WinterEventPhase = WinterEventPhase.PRE_LAUNCH,
    val canUnsealEnvelope: Boolean = false,
    val ownedRelics: Set<WinterRelicKey> = emptySet(),
    val effectiveDate: LocalDate = LocalDate.now(),
    val isClockTampered: Boolean = false,
    val softenedSnow: Boolean = false,
    val snowPauseReason: WinterSnowPauseReason = WinterSnowPauseReason.NONE,
    val snowEnabled: Boolean = true,
) {
    val isRingOwned: Boolean
        get() = WinterRelicKey.RING in ownedRelics

    fun relicAvailability(
        relic: WinterRelicKey,
        date: LocalDate = effectiveDate,
    ): WinterRelicAvailability = resolveWinterRelicAvailability(
        relic = relic,
        date = date,
        ownedRelics = ownedRelics,
        debugOverride = debugActOverride,
    )

    fun isThemeAvailable(date: LocalDate = effectiveDate): Boolean =
        when (relicAvailability(WinterRelicKey.THEME, date)) {
            WinterRelicAvailability.OWNED,
            WinterRelicAvailability.CLAIMABLE,
            -> true
            else -> false
        }

    fun isWashiAvailable(date: LocalDate = effectiveDate): Boolean =
        when (relicAvailability(WinterRelicKey.WASHI, date)) {
            WinterRelicAvailability.OWNED,
            WinterRelicAvailability.CLAIMABLE,
            -> true
            else -> false
        }

    companion object {
        val Disabled = WinterSeasonState(
            act = WinterAct.OFF,
            thawScale = 0f,
            renderTier = WinterRenderTier.OFF,
            thermalProfile = WinterThermalProfile.WARM_HEARTH,
            seasonalEnabled = false,
            suppressAtmosphere = true,
            suppressCapsuleFrost = true,
            relicRingEnabled = false,
            debugActOverride = "AUTO",
            eventPhase = WinterEventPhase.PRE_LAUNCH,
            canUnsealEnvelope = false,
            ownedRelics = emptySet(),
            snowEnabled = false,
        )
    }
}

val WINTER_EDITION_1_START: LocalDate = LocalDate.of(2026, 12, 22)
val WINTER_EDITION_1_END: LocalDate = LocalDate.of(2027, 1, 14)

private val winterSeedRandom = SecureRandom()

/** Generates a non-zero cryptographically strong per-user draw seed for Nengajō editions. */
fun generateWinterPinnedSeed(): Int {
    var candidate = winterSeedRandom.nextInt()
    if (candidate == 0) candidate = 0x5A17C9E3
    return candidate
}

/** Strips debug overrides outside debug builds so release/backup prefs can never bypass gates. */
fun sanitizeWinterDebugOverride(
    raw: String,
    isDebugBuild: Boolean = BuildConfig.WINTER_LAB_ENABLED,
): String = if (isDebugBuild) raw else AUTO_OVERRIDE

/** Single source of truth for whether Act I spoiler-free Teahouse view must be shown. */
fun isWinterAct1View(seasonState: WinterSeasonState): Boolean =
    !seasonState.canUnsealEnvelope && WinterRelicKey.NENGAJO !in seasonState.ownedRelics

fun isWithinWinterEdition1Window(date: LocalDate): Boolean =
    !date.isBefore(WINTER_EDITION_1_START) && !date.isAfter(WINTER_EDITION_1_END)

fun parseOwnedWinterRelics(raw: String): Set<WinterRelicKey> {
    if (raw.isBlank()) return emptySet()
    val byId = WinterRelicKey.entries.associateBy { it.id }
    return raw.split(',')
        .mapNotNull { token -> byId[token.trim().lowercase(Locale.ROOT)] }
        .toSet()
}

fun serializeOwnedWinterRelics(relics: Set<WinterRelicKey>): String =
    WinterRelicKey.entries
        .filter { it in relics }
        .joinToString(separator = ",") { it.id }

fun addOwnedWinterRelics(uiPreferences: UiPreferences?, vararg relics: WinterRelicKey) {
    if (uiPreferences == null || relics.isEmpty()) return
    runCatching {
        val pref = uiPreferences.winterOwnedRelics()
        val current = parseOwnedWinterRelics(pref.get())
        val updated = current + relics
        if (updated != current) {
            pref.set(serializeOwnedWinterRelics(updated))
        }
    }
}

/**
 * Resolves the high-level edition phase (stealth pre-launch, live season, or post-season archive).
 */
fun resolveWinterEventPhase(date: LocalDate, debugOverride: String = "AUTO"): WinterEventPhase {
    return when (debugOverride.trim().uppercase(Locale.ROOT)) {
        "ACT1", "ACT2", "ACT2_MIDNIGHT", "ACT3", "THAW_50" -> WinterEventPhase.IN_SEASON
        "OFF" -> if (date.isBefore(WINTER_EDITION_1_START)) {
            WinterEventPhase.PRE_LAUNCH
        } else {
            WinterEventPhase.POST_SEASON
        }
        else -> when {
            date.isBefore(WINTER_EDITION_1_START) -> WinterEventPhase.PRE_LAUNCH
            date.isAfter(WINTER_EDITION_1_END) -> WinterEventPhase.POST_SEASON
            else -> WinterEventPhase.IN_SEASON
        }
    }
}

/**
 * Whether the Mizuhiki envelope and Midnight Thaw can be unsealed.
 * Strictly starting Jan 1 00:00 through Jan 14 of Edition I (2027).
 * Debug override `"ACT2"` simulates Dec 31 (sealed timer); `"ACT2_MIDNIGHT"` simulates Jan 1 00:00.
 */
fun canUnsealWinterEnvelope(date: LocalDate, debugOverride: String = "AUTO"): Boolean {
    return when (debugOverride.trim().uppercase(Locale.ROOT)) {
        "ACT2_MIDNIGHT", "ACT3", "THAW_50" -> true
        "ACT1", "ACT2", "OFF" -> false
        else -> isWithinWinterEdition1Window(date) && date.month == Month.JANUARY && date.dayOfMonth in 1..14
    }
}

/**
 * Whether the Washi paper + desk lamp reward is unlocked by the Edition I calendar (Dec 25 – Jan 14).
 */
fun isWashiDateUnlocked(date: LocalDate, debugOverride: String = "AUTO"): Boolean {
    return when (debugOverride.trim().uppercase(Locale.ROOT)) {
        "ACT2", "ACT2_MIDNIGHT", "ACT3", "THAW_50" -> true
        "ACT1", "OFF" -> false
        else -> isWithinWinterEdition1Window(date) && (
            (date.month == Month.DECEMBER && date.dayOfMonth >= 25) ||
                (date.month == Month.JANUARY && date.dayOfMonth in 1..14)
            )
    }
}

/**
 * Resolves whether a specific Winter Treasury relic is owned, claimable, time-locked, or missed.
 */
fun resolveWinterRelicAvailability(
    relic: WinterRelicKey,
    date: LocalDate,
    ownedRelics: Set<WinterRelicKey>,
    debugOverride: String = "AUTO",
): WinterRelicAvailability {
    if (relic in ownedRelics) return WinterRelicAvailability.OWNED
    return when (resolveWinterEventPhase(date, debugOverride)) {
        WinterEventPhase.PRE_LAUNCH -> WinterRelicAvailability.HIDDEN_PRE_LAUNCH
        WinterEventPhase.POST_SEASON -> WinterRelicAvailability.LOCKED_MISSED
        WinterEventPhase.IN_SEASON -> when (relic) {
            WinterRelicKey.THEME -> WinterRelicAvailability.CLAIMABLE
            WinterRelicKey.WASHI -> if (isWashiDateUnlocked(date, debugOverride)) {
                WinterRelicAvailability.CLAIMABLE
            } else {
                WinterRelicAvailability.LOCKED_UNTIL_DEC25
            }
            WinterRelicKey.NENGAJO,
            WinterRelicKey.RING,
            WinterRelicKey.HATSUYOMI,
            -> if (canUnsealWinterEnvelope(date, debugOverride)) {
                WinterRelicAvailability.CLAIMABLE
            } else {
                WinterRelicAvailability.LOCKED_UNTIL_JAN1
            }
        }
    }
}

val LocalWinterSeasonState = staticCompositionLocalOf { WinterSeasonState.Disabled }

/** Returns `true` when the JVM default locale language is Russian. */
fun isWinterRussianDefaultLocale(): Boolean =
    Locale.getDefault().language.equals("ru", ignoreCase = true)

/** Returns `true` when the active Compose configuration locale language is Russian. */
@Composable
fun isWinterRussianLocale(): Boolean {
    val configuration = LocalConfiguration.current
    val language = configuration.locales[0]?.language ?: Locale.getDefault().language
    return language.equals("ru", ignoreCase = true)
}

private const val WINTER_HUE_WARM_MAX = 70f
private const val WINTER_HUE_WARM_WRAP_MIN = 320f
private const val WINTER_THAW_START_SCALE = 1f
private const val WINTER_THAW_END_SCALE = 0.08f
private const val WINTER_THAW_LAST_HOUR_INDEX = 47
private const val LOW_BATTERY_THRESHOLD = 20
private const val AUTO_OVERRIDE = "AUTO"

private val baseNengajoEditions: List<NengajoEdition> = NengajoEdition.entries.filter { !it.isMeritOnly }

/**
 * Resolves the active winter act from the calendar, unless a debug override is set.
 *
 * Calendar windows: Dec 22-30 Act I, Dec 31-Jan 2 Act II, Jan 3-14 Act III.
 */
fun resolveWinterAct(date: LocalDate, debugOverride: String = "AUTO"): WinterAct {
    when (debugOverride.trim().uppercase(Locale.ROOT)) {
        "ACT1" -> return WinterAct.ACT1_ANTICIPATION
        "ACT2", "ACT2_MIDNIGHT" -> return WinterAct.ACT2_NEW_YEARS_EVE
        "ACT3", "THAW_50" -> return WinterAct.ACT3_HOLIDAYS
        "OFF" -> return WinterAct.OFF
    }
    if (!isWithinWinterEdition1Window(date)) return WinterAct.OFF
    val day = date.dayOfMonth
    return when {
        date.month == Month.DECEMBER && day in 22..30 -> WinterAct.ACT1_ANTICIPATION
        (date.month == Month.DECEMBER && day == 31) ||
            (date.month == Month.JANUARY && day in 1..2) -> WinterAct.ACT2_NEW_YEARS_EVE
        date.month == Month.JANUARY && day in 3..14 -> WinterAct.ACT3_HOLIDAYS
        else -> WinterAct.OFF
    }
}

/**
 * Snow/frost intensity: full until Jan 12, then a linear 48-hour thaw across
 * Jan 13 00:00..Jan 14 23:59 (1.0 -> 0.08), and off once the season ends.
 */
fun resolveThawScale(date: LocalDate, hourOfDay: Int, debugOverride: String = "AUTO"): Float {
    when (debugOverride.trim().uppercase(Locale.ROOT)) {
        "OFF" -> return 0f
        "THAW_50" -> return 0.5f
    }
    if (resolveWinterAct(date, debugOverride) == WinterAct.OFF) return 0f
    if (date.month == Month.JANUARY && date.dayOfMonth >= 13) {
        val hourIndex = (((date.dayOfMonth - 13) * 24) + hourOfDay.coerceIn(0, 23))
            .coerceIn(0, WINTER_THAW_LAST_HOUR_INDEX)
        val progress = hourIndex.toFloat() / WINTER_THAW_LAST_HOUR_INDEX.toFloat()
        return WINTER_THAW_START_SCALE + (WINTER_THAW_END_SCALE - WINTER_THAW_START_SCALE) * progress
    }
    return WINTER_THAW_START_SCALE
}

/**
 * Picks the render tier for the current device state. E-ink always wins over power
 * saving, and any reduced-motion / low-power signal drops the atmosphere to static.
 * The Aurora animated background toggle no longer freezes seasonal snowfall.
 */
fun resolveWinterRenderTier(
    act: WinterAct,
    seasonalEnabled: Boolean,
    animatedBgEnabled: Boolean = true,
    isEInk: Boolean,
    isPowerSave: Boolean,
    isLowBattery: Boolean,
    animatorsEnabled: Boolean,
): WinterRenderTier {
    return when {
        act == WinterAct.OFF || !seasonalEnabled -> WinterRenderTier.OFF
        isEInk -> WinterRenderTier.STATIC_EINK
        isPowerSave || isLowBattery || !animatorsEnabled ->
            WinterRenderTier.STATIC_LOW_POWER
        else -> WinterRenderTier.FULL_ANIMATED
    }
}

internal const val SPECIAL_BG_PETAL_STORM = "petal_storm"

fun resolveWinterSnowPauseReason(
    renderTier: WinterRenderTier,
    isEInk: Boolean,
    isPowerSave: Boolean,
    isLowBattery: Boolean,
    animatorsEnabled: Boolean,
    suppressAtmosphere: Boolean,
): WinterSnowPauseReason {
    if (renderTier == WinterRenderTier.OFF) return WinterSnowPauseReason.NONE
    return when {
        isEInk -> WinterSnowPauseReason.EINK
        suppressAtmosphere -> WinterSnowPauseReason.SPECIAL_BACKGROUND
        isPowerSave -> WinterSnowPauseReason.POWER_SAVE
        isLowBattery -> WinterSnowPauseReason.LOW_BATTERY
        !animatorsEnabled -> WinterSnowPauseReason.REDUCED_MOTION
        else -> WinterSnowPauseReason.NONE
    }
}

/**
 * Classifies the active theme by warmth. Red, rose, amber and yellow hues use the
 * warm hearth chrome; blues, cyans, greens, teals and purples use the cool aurora one.
 */
fun resolveThermalProfile(appTheme: AppTheme, primaryColor: Color): WinterThermalProfile {
    if (appTheme == AppTheme.WINTER_HEARTH) return WinterThermalProfile.WARM_HEARTH
    val hue = hueDegrees(primaryColor)
    return if (hue < WINTER_HUE_WARM_MAX || hue >= WINTER_HUE_WARM_WRAP_MIN) {
        WinterThermalProfile.WARM_HEARTH
    } else {
        WinterThermalProfile.COOL_AURORA
    }
}

private fun hueDegrees(color: Color): Float {
    val r = color.red
    val g = color.green
    val b = color.blue
    val max = maxOf(r, g, b)
    val min = minOf(r, g, b)
    val delta = max - min
    if (delta == 0f) return 0f
    val hue = if (max == r) {
        60f * (((g - b) / delta) % 6f)
    } else if (max == g) {
        60f * (((b - r) / delta) + 2f)
    } else {
        60f * (((r - g) / delta) + 4f)
    }
    return (hue + 360f) % 360f
}

/**
 * Resolves the reader profile. The debug override lets the seasonal lab preview any
 * profile regardless of the actual statistics.
 */
fun resolveWinterProfile(
    stats: WinterReaderStats,
    profileOverride: String = "AUTO",
): WinterReaderProfile {
    when (profileOverride.trim().uppercase(Locale.ROOT)) {
        "LEGEND" -> return WinterReaderProfile.LEGEND
        "ACTIVE" -> return WinterReaderProfile.ACTIVE
        "CASUAL" -> return WinterReaderProfile.CASUAL
        "NEWBIE" -> return WinterReaderProfile.NEWBIE
    }
    return when {
        stats.chaptersAndEpisodes >= 300 && stats.hasAllThreeMedia -> WinterReaderProfile.LEGEND
        stats.chaptersAndEpisodes >= 100 && stats.longestStreak >= 7 -> WinterReaderProfile.ACTIVE
        stats.chaptersAndEpisodes <= 0 -> WinterReaderProfile.NEWBIE
        else -> WinterReaderProfile.CASUAL
    }
}

/**
 * Draws the yearly nengajo.
 *
 * Legend readers (300+ chapters/episodes and all three media) receive the Kintsugi merit
 * edition with Daidaikichi. Active readers (100+ chapters/episodes and a 7-day streak)
 * receive the Observatory merit edition with Daikichi. Everyone else gets a deterministic
 * draw from the four base editions, the weighted rarity table and one of the 22 fortunes
 * belonging to the selected rarity.
 *
 * The optional [profileOverride] is the debug-lab counterpart of [resolveWinterProfile]
 * and keeps the five-argument call shape source-compatible for downstream slices.
 *
 * [NengajoDrawResult.fortuneIndex] is an index into [WinterCopyCatalog.omikujiFortunesFor]
 * for the resulting rarity, not a flat index across all 22 lines.
 */
fun resolveNengajoDraw(
    stats: WinterReaderStats,
    year: Int,
    userSeed: Int,
    editionOverride: String = "AUTO",
    rarityOverride: String = "AUTO",
    profileOverride: String = "AUTO",
): NengajoDrawResult {
    val profile = resolveWinterProfile(stats, profileOverride)
    val random = WinterRng(winterDrawSeed(year, userSeed))

    // Always advance the generator in the same order so a base draw stays deterministic
    // independently of the profile used for the merit check.
    val baseEdition = baseNengajoEditions[random.nextInt(baseNengajoEditions.size)]
    val rolledRarity = rollRarity(random)

    val merit = when {
        profile == WinterReaderProfile.LEGEND -> NengajoEdition.KINTSUGI to OmikujiRarity.DAIDAIKICHI
        profile == WinterReaderProfile.ACTIVE -> NengajoEdition.OBSERVATORY to OmikujiRarity.DAIKICHI
        stats.hasMarathonBadge || stats.marathonDayCount >= 15 -> NengajoEdition.SHRINE_BELL to OmikujiRarity.DAIKICHI
        stats.titlesCount >= 50 -> NengajoEdition.FUJI_DAWN to OmikujiRarity.DAIKICHI
        stats.chaptersAndEpisodes >= 30 && stats.mangaPct >= 60 -> NengajoEdition.KOTATSU_CAT to OmikujiRarity.CHUKICHI
        stats.chaptersAndEpisodes >= 30 && stats.animePct >= 60 -> NengajoEdition.PAPER_LANTERN to OmikujiRarity.CHUKICHI
        stats.chaptersAndEpisodes >= 30 && stats.novelPct >= 60 -> NengajoEdition.LIBRARY_SNOW to OmikujiRarity.CHUKICHI
        else -> null
    }

    val edition = parseNengajoEdition(editionOverride) ?: merit?.first ?: baseEdition
    val rarity = parseOmikujiRarity(rarityOverride) ?: merit?.second ?: rolledRarity
    val fortunePool = WinterCopyCatalog.omikujiFortunesFor(rarity)
    val fortuneIndex = if (fortunePool.isEmpty()) 0 else random.nextInt(fortunePool.size)

    return NengajoDrawResult(
        edition = edition,
        rarity = rarity,
        fortuneIndex = fortuneIndex,
        isMeritAward = merit != null,
    )
}

private fun rollRarity(random: WinterRng): OmikujiRarity {
    var roll = random.nextInt(100)
    for (rarity in OmikujiRarity.entries) {
        if (roll < rarity.weight) return rarity
        roll -= rarity.weight
    }
    return OmikujiRarity.SHOKICHI
}

private fun parseNengajoEdition(raw: String): NengajoEdition? {
    val token = raw.trim()
    if (token.isEmpty() || token.equals(AUTO_OVERRIDE, ignoreCase = true)) return null
    return NengajoEdition.entries.firstOrNull {
        it.name.equals(token, ignoreCase = true) || it.id.equals(token, ignoreCase = true)
    }
}

private fun parseOmikujiRarity(raw: String): OmikujiRarity? {
    val token = raw.trim()
    if (token.isEmpty() || token.equals(AUTO_OVERRIDE, ignoreCase = true)) return null
    return OmikujiRarity.entries.firstOrNull {
        it.name.equals(token, ignoreCase = true) || it.id.equals(token, ignoreCase = true)
    }
}

/**
 * December dates belong to the upcoming year's season; January dates belong to the
 * current year. December 2026 -> 2027, January 2027 -> 2027.
 */
fun resolveWinterYearForSeason(date: LocalDate): Int {
    return if (date.month == Month.DECEMBER) date.year + 1 else date.year
}

/**
 * Observes preferences, power state, battery level, system animations and the current
 * date/time, then resolves the immutable winter snapshot.
 */
@Composable
fun rememberWinterSeasonState(
    appTheme: AppTheme,
    primaryColor: Color,
    isEInk: Boolean,
    uiPreferences: UiPreferences,
): WinterSeasonState {
    val seasonalEnabled = uiPreferences.seasonalWinterEnabled().collectAsState().value
    val snowEnabled = uiPreferences.seasonalWinterSnowEnabled().collectAsState().value
    val specialBackgroundStyle = uiPreferences.specialBackgroundStyle().collectAsState().value
    val relicRingEnabled = uiPreferences.winterRelicRingEnabled().collectAsState().value
    val rawDebugActOverride = uiPreferences.winterDebugActOverride().collectAsState().value
    val debugActOverride = sanitizeWinterDebugOverride(rawDebugActOverride)
    val ownedRelicsRaw = uiPreferences.winterOwnedRelics().collectAsState().value
    val ownedRelics = remember(ownedRelicsRaw) { parseOwnedWinterRelics(ownedRelicsRaw) }
    val trustedUtcMs = uiPreferences.winterTrustedUtcMs().collectAsState().value
    val trustedElapsedMs = uiPreferences.winterTrustedElapsedMs().collectAsState().value
    val trustedBootCount = uiPreferences.winterTrustedBootCount().collectAsState().value
    val lastTrustedEpochDay = uiPreferences.winterLastTrustedDateEpochDay().collectAsState().value

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val powerManager = remember(context) {
        context.getSystemService(Context.POWER_SERVICE) as? PowerManager
    }

    LaunchedEffect(context, uiPreferences) {
        syncWinterTrustedClockIfNeeded(context, uiPreferences)
    }

    var today by remember { mutableStateOf(LocalDate.now()) }
    var hourOfDay by remember { mutableIntStateOf(LocalTime.now().hour) }
    var bootCount by remember(context) { mutableIntStateOf(readDeviceBootCount(context)) }
    var autoTimeEnabled by remember(context) { mutableStateOf(isDeviceAutoTimeEnabled(context)) }
    var isPowerSaveMode by remember(powerManager) {
        mutableStateOf(powerManager?.isPowerSaveMode == true)
    }
    var batteryPercent by remember { mutableIntStateOf(readBatteryPercent(context)) }
    var animatorsEnabled by remember { mutableStateOf(ValueAnimator.areAnimatorsEnabled()) }

    DisposableEffect(lifecycleOwner.lifecycle, context, powerManager) {
        val observer = LifecycleEventObserver { _, _ ->
            if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                isPowerSaveMode = powerManager?.isPowerSaveMode == true
                batteryPercent = readBatteryPercent(context)
                animatorsEnabled = ValueAnimator.areAnimatorsEnabled()
                bootCount = readDeviceBootCount(context)
                autoTimeEnabled = isDeviceAutoTimeEnabled(context)
                today = LocalDate.now()
                hourOfDay = LocalTime.now().hour
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    DisposableEffect(context, powerManager) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                when (intent?.action) {
                    Intent.ACTION_BATTERY_CHANGED -> {
                        batteryPercent = readBatteryPercentFromIntent(intent)
                    }
                    PowerManager.ACTION_POWER_SAVE_MODE_CHANGED -> {
                        isPowerSaveMode = powerManager?.isPowerSaveMode == true
                    }
                    Intent.ACTION_DATE_CHANGED,
                    Intent.ACTION_TIME_CHANGED,
                    Intent.ACTION_TIMEZONE_CHANGED,
                    Intent.ACTION_TIME_TICK -> {
                        autoTimeEnabled = isDeviceAutoTimeEnabled(context)
                        today = LocalDate.now()
                        hourOfDay = LocalTime.now().hour
                    }
                }
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_BATTERY_CHANGED)
            addAction(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
            addAction(Intent.ACTION_DATE_CHANGED)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
            addAction(Intent.ACTION_TIME_TICK)
        }
        ContextCompat.registerReceiver(
            context,
            receiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        onDispose {
            runCatching { context.unregisterReceiver(receiver) }
        }
    }

    val isAutoOverride = debugActOverride.trim().equals(AUTO_OVERRIDE, ignoreCase = true)
    val effectiveDate = if (isAutoOverride) {
        resolveTrustedWinterDate(
            deviceDate = today,
            deviceUtcMs = System.currentTimeMillis(),
            elapsedRealtimeMs = android.os.SystemClock.elapsedRealtime(),
            bootCount = bootCount,
            autoTimeEnabled = autoTimeEnabled,
            anchorUtcMs = trustedUtcMs,
            anchorElapsedMs = trustedElapsedMs,
            anchorBootCount = trustedBootCount,
            lastTrustedEpochDay = lastTrustedEpochDay,
        )
    } else {
        today
    }
    val isClockTampered = isAutoOverride && isWinterClockTampered(today, effectiveDate)

    val act = resolveWinterAct(effectiveDate, debugActOverride)
    val thawScale = resolveThawScale(effectiveDate, hourOfDay, debugActOverride)
    val renderTier = resolveWinterRenderTier(
        act = act,
        seasonalEnabled = seasonalEnabled,
        isEInk = isEInk,
        isPowerSave = isPowerSaveMode,
        isLowBattery = batteryPercent < LOW_BATTERY_THRESHOLD,
        animatorsEnabled = animatorsEnabled,
    )
    val suppressAtmosphere = specialBackgroundStyle == SPECIAL_BG_PETAL_STORM
    val softenedSnow = !suppressAtmosphere && (appTheme.isHidden || specialBackgroundStyle != "none")
    val snowPauseReason = resolveWinterSnowPauseReason(
        renderTier = renderTier,
        isEInk = isEInk,
        isPowerSave = isPowerSaveMode,
        isLowBattery = batteryPercent < LOW_BATTERY_THRESHOLD,
        animatorsEnabled = animatorsEnabled,
        suppressAtmosphere = suppressAtmosphere,
    )

    return WinterSeasonState(
        act = act,
        thawScale = thawScale,
        renderTier = renderTier,
        thermalProfile = resolveThermalProfile(appTheme, primaryColor),
        seasonalEnabled = seasonalEnabled,
        suppressAtmosphere = suppressAtmosphere,
        suppressCapsuleFrost = isEInk || appTheme.isHidden,
        relicRingEnabled = relicRingEnabled,
        debugActOverride = debugActOverride,
        eventPhase = resolveWinterEventPhase(effectiveDate, debugActOverride),
        canUnsealEnvelope = canUnsealWinterEnvelope(effectiveDate, debugActOverride),
        ownedRelics = ownedRelics,
        effectiveDate = effectiveDate,
        isClockTampered = isClockTampered,
        softenedSnow = softenedSnow,
        snowPauseReason = snowPauseReason,
        snowEnabled = snowEnabled,
    )
}

private fun readBatteryPercent(context: Context): Int {
    val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    return readBatteryPercentFromIntent(batteryIntent)
}

private fun readBatteryPercentFromIntent(intent: Intent?): Int {
    if (intent == null) return 100
    val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
    val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
    if (level < 0 || scale <= 0) return 100
    return ((level * 100f) / scale).roundToInt().coerceIn(0, 100)
}

private class WinterRng(seed: Long) {
    private var state: Long = if (seed == 0L) 0x9E3779B97F4A7C15uL.toLong() else seed

    fun nextInt(bound: Int): Int {
        require(bound > 0) { "bound must be positive" }
        state = state xor (state shl 13)
        state = state xor (state ushr 7)
        state = state xor (state shl 17)
        return ((state ushr 1) % bound).toInt()
    }
}

private fun winterDrawSeed(year: Int, userSeed: Int): Long {
    var hash = 0x9E3779B97F4A7C15uL.toLong()
    hash = hash xor (year.toLong() * 0xBF58476D1CE4E5B9uL.toLong())
    hash = hash xor (userSeed.toLong() * 0x94D049BB133111EBuL.toLong())
    hash = hash xor (hash ushr 30)
    hash *= 0xBF58476D1CE4E5B9uL.toLong()
    hash = hash xor (hash ushr 27)
    hash *= 0x94D049BB133111EBuL.toLong()
    hash = hash xor (hash ushr 31)
    return if (hash == 0L) 0x9E3779B97F4A7C15uL.toLong() else hash
}

/**
 * A short bilingual line used by the winter screens that live outside the resource
 * catalogue (Omikuji fortunes and Greet a Friend wishes).
 */
@Immutable
data class WinterBilingualLine(
    val ru: String,
    val en: String,
) {
    fun pick(isRussian: Boolean): String = if (isRussian) ru else en
}

/**
 * Warm, human-written winter copy shared by the recap, Omikuji and nengajo screens.
 *
 * Contains 100 distinct bilingual (RU + EN) Omikuji fortunes grouped evenly by
 * [OmikujiRarity] (20 + 20 + 20 + 20 + 20) plus four Greet a Friend wishes.
 */
object WinterCopyCatalog {

    private val omikujiFortunesByRarity: Map<OmikujiRarity, List<WinterBilingualLine>> = mapOf(
        OmikujiRarity.SHOKICHI to listOf(
            WinterBilingualLine(
                ru = "Короткая глава перед сном неожиданно подарит лучшее настроение за всю неделю.",
                en = "A short chapter before bed will unexpectedly lift your mood more than anything else this week.",
            ),
            WinterBilingualLine(
                ru = "Старая закладка из «На потом» наконец дождётся своего вечера — и не разочарует.",
                en = "An old bookmark from your later pile will finally get its evening — and it won't disappoint.",
            ),
            WinterBilingualLine(
                ru = "В январе найдётся редкий спокойный вечер, " +
                    "когда никуда не надо спешить и можно читать до полуночи.",
                en = "January will bring a rare quiet evening when there is nowhere to rush " +
                    "and you can read until midnight.",
            ),
            WinterBilingualLine(
                ru = "Случайная обложка в ленте откроет автора, к которому захочется возвращаться.",
                en = "A random cover in your feed will introduce an author you will want to return to.",
            ),
            WinterBilingualLine(
                ru = "Одна неспешная серия за кружкой чая восстановит силы лучше длинных выходных.",
                en = "One unhurried episode over a cup of tea will restore you better than a long weekend.",
            ),
            WinterBilingualLine(
                ru = "В холодный день случайно найдётся короткий ваншот, который согреет до самого вечера.",
                en = "On a cold day a short one-shot will turn up and keep you warm until evening.",
            ),
            WinterBilingualLine(
                ru = "Даже десять минут чтения в дороге сегодня подарят неожиданно яркую сцену.",
                en = "Even ten minutes of reading on the commute today will give you an unexpectedly vivid scene.",
            ),
            WinterBilingualLine(
                ru = "Любимый второстепенный герой наконец получит свою лучшую реплику.",
                en = "A favorite side character will finally get their best line.",
            ),
            WinterBilingualLine(
                ru = "Тихий саундтрек из одной серии останется с вами на весь следующий день.",
                en = "A quiet soundtrack from one episode will stay with you through all of tomorrow.",
            ),
            WinterBilingualLine(
                ru = "Утреннее кофе и две главы без уведомлений зададут самый правильный ритм дня.",
                en = "Morning coffee and two chapters without notifications will set the right rhythm for the day.",
            ),
            WinterBilingualLine(
                ru = "Случайная пауза в дороге подарит именно ту сцену, о которой думаешь весь вечер.",
                en = "A quiet pause on the road will hand you the scene you keep thinking about all evening.",
            ),
            WinterBilingualLine(
                ru = "Длинная арка покажется короткой, если читать её по одной главе с горячим чаем.",
                en = "A long arc feels short when you savor it one chapter at a time with hot tea.",
            ),
            WinterBilingualLine(
                ru = "Снегопад за окном и выключенный звук превратят обычный вторник в уютный праздник.",
                en = "Snow at the window and muted pings will turn an ordinary Tuesday into a cozy holiday.",
            ),
            WinterBilingualLine(
                ru = "Забытая OVA в списке напомнит, почему ты когда-то полюбил этот мир.",
                en = "A forgotten OVA on your list will remind you why you fell for that world in the first place.",
            ),
            WinterBilingualLine(
                ru = "Неожиданный кадр без диалогов скажет больше целого монолога.",
                en = "An unexpected wordless frame will say more than an entire monologue.",
            ),
            WinterBilingualLine(
                ru = "Тёплый свет лампы и тихая глава помогут отпустить усталость тяжёлой недели.",
                en = "Warm lamplight and one quiet chapter will help you set down a heavy week.",
            ),
            WinterBilingualLine(
                ru = "Первые пять страниц новой книги мгновенно решат, чем занять субботний вечер.",
                en = "The first five pages of a new book will instantly decide your Saturday evening.",
            ),
            WinterBilingualLine(
                ru = "В плейлисте вдруг всплывёт опенинг, который поднимет настроение с первых нот.",
                en = "An old opening theme will shuffle up and lift your mood from its very first notes.",
            ),
            WinterBilingualLine(
                ru = "Сегодня идеально перечитать любимый том с самого первого разворота.",
                en = "Today is made for reopening a favorite volume from its very first spread.",
            ),
            WinterBilingualLine(
                ru = "Тихий финал арки оставит после себя лёгкую улыбку и покой.",
                en = "A gentle arc finale will leave behind a soft smile and a sense of calm.",
            ),
        ),
        OmikujiRarity.KICHI to listOf(
            WinterBilingualLine(
                ru = "Долгожданное продолжение выйдет быстрее, чем закончится ваш зимний чай.",
                en = "A long-awaited continuation will arrive sooner than your winter tea runs out.",
            ),
            WinterBilingualLine(
                ru = "Арки, которые вы начнёте этой зимой, сложатся цельно — без клиффхэнгера на полуслове.",
                en = "The arcs you begin this winter will come together whole — no cliffhangers cut off mid-sentence.",
            ),
            WinterBilingualLine(
                ru = "Очередь отложенных томов поредеет с настоящим удовольствием, а не из чувства долга.",
                en = "Your pile of postponed volumes will shrink with real pleasure, not out of duty.",
            ),
            WinterBilingualLine(
                ru = "В ближайшем обновлении ленты попадётся именно тот жанр, которого не хватало.",
                en = "The next feed refresh will bring the exact genre you have been missing.",
            ),
            WinterBilingualLine(
                ru = "Идеальный вечер для марафона сложится сам — достаточно открыть первую главу.",
                en = "The perfect binge evening will come together by itself — just open the first chapter.",
            ),
            WinterBilingualLine(
                ru = "Начав первую серию «просто глянуть», вы незаметно пролетите три подряд.",
                en = "Starting episode one just to take a peek will smoothly carry you through three in a row.",
            ),
            WinterBilingualLine(
                ru = "Переводчик поймает тон автора настолько точно, что каждую фразу захочется перечитать.",
                en = "The translator will catch the author's tone so well you will want to reread every line.",
            ),
            WinterBilingualLine(
                ru = "Случайный совет из комментариев приведёт к уютному тайтлу на всю неделю.",
                en = "A stray comment recommendation will lead you to a cozy title for the whole week.",
            ),
            WinterBilingualLine(
                ru = "Старый любимый роман раскроется по-новому, если вернуться к его первым страницам.",
                en = "An old favorite novel will reveal a new layer when you revisit its opening pages.",
            ),
            WinterBilingualLine(
                ru = "За окном задержится снег — идеальный повод не вылезать из-под пледа ещё пару глав.",
                en = "The snow outside will linger — a fine excuse to stay under the blanket for two more chapters.",
            ),
            WinterBilingualLine(
                ru = "Новый сезон принесёт историю с живыми героями, которых сразу хочется понять.",
                en = "The new season will bring living, flawed characters you instantly want to understand.",
            ),
            WinterBilingualLine(
                ru = "Иногда лучший план на выходной — не спешить, заварить какао и дочитать том.",
                en = "Sometimes the best weekend plan is simple: slow down, make cocoa, and finish the volume.",
            ),
            WinterBilingualLine(
                ru = "Уютная манга про будни внезапно окажется глубже громких экшен-новинок.",
                en = "A quiet slice-of-life manga will turn out deeper than the loudest action premiere.",
            ),
            WinterBilingualLine(
                ru = "Две истории из разных жанров неожиданно идеально дополнят друг друга.",
                en = "Two titles from opposite genres will unexpectedly balance each other like tea and sweets.",
            ),
            WinterBilingualLine(
                ru = "Прочтение на одном дыхании вернёт то самое детское чувство чуда от историй.",
                en = "One breathless reading session will bring back that childhood sense of wonder.",
            ),
            WinterBilingualLine(
                ru = "Вторая половина романа разгонится так, что закладка перестанет успевать за тобой.",
                en = "The second half of the novel will pick up so fast your bookmark can barely keep pace.",
            ),
            WinterBilingualLine(
                ru = "Лёгкая комедийная глава вовремя спасёт даже самый пасмурный зимний день.",
                en = "A sharp comedy chapter will arrive just in time to save a gray winter afternoon.",
            ),
            WinterBilingualLine(
                ru = "Первая прочитанная глава января задаст тёплое настроение до самой весны.",
                en = "Your first chapter of January will keep a warm tone all the way until spring.",
            ),
            WinterBilingualLine(
                ru = "В старой библиотеке найдётся недооценённая жемчужина, о которой редко говорят.",
                en = "An underrated gem nobody talks about is waiting quietly in your backlog.",
            ),
            WinterBilingualLine(
                ru = "Каждая отложенная серия дождётся момента, когда она зазвучит идеально.",
                en = "Every paused episode is waiting for the exact evening when it will hit just right.",
            ),
        ),
        OmikujiRarity.CHUKICHI to listOf(
            WinterBilingualLine(
                ru = "Тот самый толстый том из «На потом» пролетит на одном дыхании — смело беритесь за него.",
                en = "That thick volume from your later pile will fly by in one breath — go ahead and start it.",
            ),
            WinterBilingualLine(
                ru = "В 2027-м встретится дуэт героев, ради диалогов которых захочется перечитать арку дважды.",
                en = "In 2027 you will meet a duo of heroes whose dialogue makes you reread the arc twice.",
            ),
            WinterBilingualLine(
                ru = "Любимая студия и переводчики порадуют релизами точно в срок, без внезапных хиатусов.",
                en = "Your favorite studio and translators will deliver right on time, without sudden hiatuses.",
            ),
            WinterBilingualLine(
                ru = "Тайтл, который казался лёгким онгоингом на вечер, окажется главной находкой этой зимы.",
                en = "A title that looked like a light evening ongoing will turn out to be this winter's best find.",
            ),
            WinterBilingualLine(
                ru = "За один зимний марафон соберётся личная тройка историй, которую захочется советовать друзьям.",
                en = "One winter binge will leave you with a personal top three you will want to recommend to friends.",
            ),
            WinterBilingualLine(
                ru = "В этом году вы впервые откроете для себя жанр, который раньше спокойно обходили стороной.",
                en = "This year you will discover a genre you used to walk right past without a glance.",
            ),
            WinterBilingualLine(
                ru = "Одну из зимних сцен вы сохраните в закладках и будете пересматривать ради самой атмосферы.",
                en = "You will bookmark one winter scene just to replay it for the atmosphere alone.",
            ),
            WinterBilingualLine(
                ru = "Книга и экранизация наконец совпадут так удачно, что не захочется спорить, что лучше.",
                en = "Book and adaptation will finally align so well you will not care to argue which is better.",
            ),
            WinterBilingualLine(
                ru = "Ваша серия дней чтения вырастет легко и естественно — просто потому, что истории будут тянуть.",
                en = "Your reading streak will grow effortlessly simply because the stories keep pulling you back.",
            ),
            WinterBilingualLine(
                ru = "В середине зимы найдётся автор, чья полка займёт целый вечер и не отпустит до рассвета.",
                en = "Midwinter will bring an author whose shelf steals an entire evening right up to dawn.",
            ),
            WinterBilingualLine(
                ru = "Одинокая ночная глава станет началом большой саги, которая протянется на весь год.",
                en = "A single late-night chapter will spark a sweeping saga that carries you all year.",
            ),
            WinterBilingualLine(
                ru = "Один кадр под дождём или снегом запомнится надолго сильнее длинных битв.",
                en = "One quiet shot in rain or snow will stay with you longer than a dozen grand battles.",
            ),
            WinterBilingualLine(
                ru = "В этом году ты поймаешь момент, когда финал и начало идеально замыкаются в круг.",
                en = "This year you will catch that rare story whose ending echoes its very first page.",
            ),
            WinterBilingualLine(
                ru = "Уютный онгоинг раз в неделю станет самым приятным ритуалом этого сезона.",
                en = "One cozy weekly airing will become the calmest ritual on your calendar.",
            ),
            WinterBilingualLine(
                ru = "Давний автор, которого ты любил, выпустит главу в своей лучшей форме.",
                en = "A favorite author will drop a new chapter clearly written at the peak of their craft.",
            ),
            WinterBilingualLine(
                ru = "Случайная цитата из ранобэ попадёт точно в твоё настроение и останется в заметках.",
                en = "A stray line from a light novel will match your mood and earn a permanent note.",
            ),
            WinterBilingualLine(
                ru = "Сборка из трёх коротких серий заменит большой фильм в самый спокойный вечер.",
                en = "Three tightly written episodes will feel richer than a full feature film tonight.",
            ),
            WinterBilingualLine(
                ru = "Мир, казавшийся слишком большим, вдруг раскроется и станет по-настоящему родным.",
                en = "A world that looked intimidatingly vast will open up and suddenly feel like home.",
            ),
            WinterBilingualLine(
                ru = "Надёжный вкус не подведёт: первая же наугад открытая обложка окажется удачей.",
                en = "Trust your instincts: even a blind cover pick will turn out to be a lucky find.",
            ),
            WinterBilingualLine(
                ru = "После этой зимы список «любимое на все времена» точно пополнится.",
                en = "By the end of winter, your all-time favorites shelf will gain a new resident.",
            ),
        ),
        OmikujiRarity.DAIKICHI to listOf(
            WinterBilingualLine(
                ru = "В 2027-м найдётся история, после финала которой захочется пять минут просто смотреть в потолок.",
                en = "In 2027 you will find a story that leaves you staring at the ceiling " +
                    "for five minutes after the ending.",
            ),
            WinterBilingualLine(
                ru = "Незавершённые саги, которых вы ждали годами, получат достойную развязку без спешки.",
                en = "Unfinished sagas you have awaited for years will receive a worthy, unhurried conclusion.",
            ),
            WinterBilingualLine(
                ru = "Вас ждёт книга или сериал, после которых неделю не захочется открывать ничего другого.",
                en = "A book or series awaits that will make you want to open nothing else for a week.",
            ),
            WinterBilingualLine(
                ru = "Счастливый ритм года: вдохновение читать и смотреть не угаснет ни в будни, ни в зимнюю полночь.",
                en = "A happy rhythm for the year: the urge to read and watch will not fade " +
                    "on weekdays or at winter midnight.",
            ),
            WinterBilingualLine(
                ru = "Вам достанется та самая редкая арка, где каждая мелочь из первой главы выстрелит в финале.",
                en = "You are in for that rare arc where every small detail from chapter one pays off at the end.",
            ),
            WinterBilingualLine(
                ru = "Случайное открытие этой весны станет вашим главным советом на весь следующий год.",
                en = "A chance discovery this spring will become your signature recommendation all year long.",
            ),
            WinterBilingualLine(
                ru = "Три вечера подряд окажутся настолько уютными, что зима запомнится как лучший сезон года.",
                en = "Three evenings in a row will feel so warm that winter will linger as the best season of the year.",
            ),
            WinterBilingualLine(
                ru = "На вашем пути встретится история с тем самым миром, из которого не хочется уезжать.",
                en = "A story waits ahead with the kind of world you never want to pack up and leave.",
            ),
            WinterBilingualLine(
                ru = "Даже давний недочитанный тайтл вернётся в нужный момент и окажется настоящим сокровищем.",
                en = "Even a long-paused title will return at the right moment and prove to be a real treasure.",
            ),
            WinterBilingualLine(
                ru = "Ожидание новых глав станет не испытанием, а приятным еженедельным праздником.",
                en = "Waiting for new chapters will stop feeling like a test and become a warm weekly ritual.",
            ),
            WinterBilingualLine(
                ru = "Этой зимой случится та редкая история, о которой хочется молча думать на прогулке.",
                en = "This winter holds a rare story you will keep replaying silently on evening walks.",
            ),
            WinterBilingualLine(
                ru = "Большой сюжет без лишней воды подарит чистый восторг от первой до последней страницы.",
                en = "A tightly crafted epic with zero filler will thrill you from first page to last.",
            ),
            WinterBilingualLine(
                ru = "Сразу два любимых тайтла получат яркое продолжение, достойное оригинала.",
                en = "Two longtime favorites will receive continuations that honor every page of the source.",
            ),
            WinterBilingualLine(
                ru = "В тихий вечер откроется история, которая тонко попадёт в то, что ты искал весь год.",
                en = "On a quiet night, a story will speak directly to what you have been seeking all year.",
            ),
            WinterBilingualLine(
                ru = "Герои, с которыми ты познакомишься в этом году, будут ощущаться как старые друзья.",
                en = "The characters you meet this year will linger like old friends long after the credits.",
            ),
            WinterBilingualLine(
                ru = "Один смелый поворот в середине арки заставит улыбнуться и аплодировать автору.",
                en = "One fearless mid-arc twist will make you grin and tip your hat to the writer.",
            ),
            WinterBilingualLine(
                ru = "Ночь перед выходным сложится идеально: тихий дом, любимый тайтл и ноль спешки.",
                en = "A weekend eve will align perfectly: quiet room, favorite series, zero hurry.",
            ),
            WinterBilingualLine(
                ru = "То, что давно пылилось в «Планирую», внезапно окажется лучшим открытием квартала.",
                en = "Something dusty in your plan-to-read list will turn into the discovery of the quarter.",
            ),
            WinterBilingualLine(
                ru = "Режиссёрская работа в одном сериале заставит ставить на паузу ради красоты кадров.",
                en = "One series' direction will have you pausing just to admire the framing.",
            ),
            WinterBilingualLine(
                ru = "Этот год щедр на живые диалоги, тонкий юмор и по-настоящему тёплые финалы.",
                en = "This year will be generous with sharp dialogue, dry wit, and genuinely warm endings.",
            ),
        ),
        OmikujiRarity.DAIDAIKICHI to listOf(
            WinterBilingualLine(
                ru = "Редкий год без проходных историй: почти каждый выбранный тайтл попадёт точно в настроение.",
                en = "A rare year without filler stories: nearly every title you pick will hit the right mood.",
            ),
            WinterBilingualLine(
                ru = "Вас ждёт финал, после которого не останется ни одного «а вот если бы» — только тихий восторг.",
                en = "An ending awaits that leaves no what-ifs behind — only quiet delight.",
            ),
            WinterBilingualLine(
                ru = "Старые любимые миры и неожиданные новинки сложатся в самую сильную коллекцию за всё время.",
                en = "Old favorite worlds and unexpected new releases will add up to your strongest collection yet.",
            ),
            WinterBilingualLine(
                ru = "Год, когда и манга, и аниме, и ранобэ подарят по одной истории на всю жизнь.",
                en = "A year where manga, anime, and light novels each hand you a story worth keeping for life.",
            ),
            WinterBilingualLine(
                ru = "Редкая удача коллекционера: вы найдёте шедевр ещё до того, как о нём заговорят все вокруг.",
                en = "A collector's rare luck: you will uncover a masterpiece before everyone else hears of it.",
            ),
            WinterBilingualLine(
                ru = "Каждая большая экранизация, которой вы ждали, оправдает веру с первых же кадров.",
                en = "Every major adaptation you waited for will earn your trust from its very first frames.",
            ),
            WinterBilingualLine(
                ru = "В вашей библиотеке появится та самая «главная книга года», к которой хочется вести друзей.",
                en = "Your library will gain that one defining book of the year you want every friend to read.",
            ),
            WinterBilingualLine(
                ru = "Идеальный баланс: достаточно тишины для длинных глав и достаточно искры для новых открытий.",
                en = "Ideal balance: enough quiet for long chapters and enough spark for fresh discoveries.",
            ),
            WinterBilingualLine(
                ru = "То, что вы начнёте в январе, через двенадцать месяцев станет вашим самым тёплым воспоминанием.",
                en = "What you begin in January will become your warmest memory twelve months from now.",
            ),
            WinterBilingualLine(
                ru = "Золотая полоса читателя: ни одного разочарования в закладках и сплошное удовольствие от пути.",
                en = "A golden run for any reader: zero disappointments in your bookmarks and pure joy along the way.",
            ),
            WinterBilingualLine(
                ru = "Год Огненной Козы откроет дверь к истории, которую ты будешь помнить через десять лет.",
                en = "The Year of the Fire Goat will open a story you still remember vividly ten years from now.",
            ),
            WinterBilingualLine(
                ru = "Каждая большая арка сложится как симфония: ни одной фальшивой ноты до самых титров.",
                en = "Every grand arc will play like a symphony — not a single false note before the credits.",
            ),
            WinterBilingualLine(
                ru = "В твой список попадёт редкий бриллиант, ради которого захочется выучить имя автора.",
                en = "A rare diamond is heading to your list — the kind that makes you memorize the author.",
            ),
            WinterBilingualLine(
                ru = "Весь 2027-й будет наполнен тем самым чувством «ещё одну главу — и точно спать».",
                en = "All of 2027 will glow with that sweetest promise: just one more chapter, then sleep.",
            ),
            WinterBilingualLine(
                ru = "Даже самые смелые ожидания от новинок этого года окажутся ниже настоящей планки.",
                en = "Even your highest hopes for this year's premieres will fall short of how good they are.",
            ),
            WinterBilingualLine(
                ru = "Ты застанешь рождение новой классики вживую — от самой первой серии и главы.",
                en = "You will witness the birth of a new classic in real time, from episode one.",
            ),
            WinterBilingualLine(
                ru = "На каждой полке найдётся своя жемчужина: для смеха, для тишины и для больших чувств.",
                en = "Every shelf will hold a gem: one for laughter, one for quiet, one for big feelings.",
            ),
            WinterBilingualLine(
                ru = "Вдохновение от прочитанного перельётся в реальную жизнь и принесёт яркие перемены.",
                en = "The spark from what you read will spill into real life and brighten your year.",
            ),
            WinterBilingualLine(
                ru = "Самая светлая открытка года: все главные финалы принесут тепло и чувство полноты.",
                en = "Brightest card of the year: every major finale will leave warmth and quiet closure.",
            ),
            WinterBilingualLine(
                ru = "Двенадцать месяцев невероятных миров, честных историй и безупречного времени на них.",
                en = "Twelve months of unforgettable worlds, honest stories, and unhurried time for them.",
            ),
        ),
    )

    /**
     * All 100 fortunes, grouped in [OmikujiRarity] order. A draw's
     * [NengajoDrawResult.fortuneIndex] belongs to [omikujiFortunesFor] of its rarity.
     */
    val omikujiFortunes: List<WinterBilingualLine> =
        OmikujiRarity.entries.flatMap { omikujiFortunesByRarity.getValue(it) }

    /** Four Greet a Friend wishes. */
    val greetFriendWishes: List<WinterBilingualLine> = listOf(
        WinterBilingualLine(
            ru = "Пусть в 2027-м любимые истории не уходят в долгий хиатус, а зимние вечера будут тёплыми.",
            en = "May your favorite stories avoid long hiatuses in 2027, and may your winter evenings stay warm.",
        ),
        WinterBilingualLine(
            ru = "Желаю в новом году найти тайтл, ради которого захочется не спать до рассвета.",
            en = "Wishing you a title this year that makes you want to stay up until dawn.",
        ),
        WinterBilingualLine(
            ru = "Пусть каждый финал складывается цельно, чай не остывает, а впереди ждут сильные арки.",
            en = "May every ending come together whole, your tea stay warm, and strong arcs lie ahead.",
        ),
        WinterBilingualLine(
            ru = "С Новым 2027 годом! Побольше уютных марафонов, хороших переводов и тихих вечеров.",
            en = "Happy New Year 2027! More cozy binges, good translations, and quiet evenings.",
        ),
    )

    fun omikujiFortunesFor(rarity: OmikujiRarity): List<WinterBilingualLine> =
        omikujiFortunesByRarity[rarity].orEmpty()

    /** Picks a fortune from the pool of [rarity]; [index] may be any integer. */
    fun omikujiFortune(
        rarity: OmikujiRarity,
        index: Int,
        isRussian: Boolean,
        year: Int? = null,
    ): String {
        val fortunes = omikujiFortunesFor(rarity)
        if (fortunes.isEmpty()) return ""
        return localizeYears(fortunes[safeIndex(index, fortunes.size)].pick(isRussian), year)
    }

    /** Picks a fortune from the flat 22-line catalogue; useful for previews. */
    fun omikujiFortune(index: Int, isRussian: Boolean, year: Int? = null): String {
        if (omikujiFortunes.isEmpty()) return ""
        return localizeYears(omikujiFortunes[safeIndex(index, omikujiFortunes.size)].pick(isRussian), year)
    }

    fun greetFriendWish(index: Int, isRussian: Boolean, year: Int? = null): String {
        if (greetFriendWishes.isEmpty()) return ""
        return localizeYears(
            greetFriendWishes[safeIndex(index, greetFriendWishes.size)].pick(isRussian),
            year,
        )
    }

    private fun localizeYears(text: String, year: Int?): String {
        if (year == null) return text
        return text.replace("2027", year.toString()).replace("2026", (year - 1).toString())
    }

    private fun safeIndex(index: Int, size: Int): Int {
        if (size == 0) return 0
        return ((index % size) + size) % size
    }
}
