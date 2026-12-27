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
import dev.icerock.moko.resources.StringResource
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.domain.ui.model.AppTheme
import tachiyomi.i18n.aniyomi.AYMR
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
        "ACT2_MIDNIGHT", "ACT3", "THAW_50", "FAREWELL" -> true
        "ACT1", "ACT2", "OFF" -> false
        else -> isWithinWinterEdition1Window(date) && date.month == Month.JANUARY && date.dayOfMonth in 1..14
    }
}

/**
 * Whether the Washi paper + desk lamp reward is unlocked by the Edition I calendar (Dec 25 – Jan 14).
 */
fun isWashiDateUnlocked(date: LocalDate, debugOverride: String = "AUTO"): Boolean {
    return when (debugOverride.trim().uppercase(Locale.ROOT)) {
        "ACT2", "ACT2_MIDNIGHT", "ACT3", "THAW_50", "FAREWELL" -> true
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
        "ACT3", "THAW_50", "FAREWELL" -> return WinterAct.ACT3_HOLIDAYS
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
 * Returns true during the farewell nights of Winter Edition I (Jan 13–14)
 * when Ded Moroz & Snegurochka depart and only the Last Ember brazier remains.
 */
fun isWinterFarewellDays(date: LocalDate, debugOverride: String = "AUTO"): Boolean {
    when (debugOverride.trim().uppercase(Locale.ROOT)) {
        "FAREWELL" -> return true
        "ACT1", "ACT2", "ACT2_MIDNIGHT", "ACT3", "THAW_50", "OFF" -> return false
    }
    return isWithinWinterEdition1Window(date) &&
        date.month == Month.JANUARY &&
        date.dayOfMonth in 13..14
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
        stats.chaptersAndEpisodes >= 30 && stats.animePct >= 60 ->
            NengajoEdition.PAPER_LANTERN to
                OmikujiRarity.CHUKICHI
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
                    Intent.ACTION_TIME_TICK,
                    -> {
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

    private val omikujiFortuneResByRarity: Map<OmikujiRarity, List<StringResource>> = mapOf(
        OmikujiRarity.SHOKICHI to listOf(
            AYMR.strings.winter_omikuji_shokichi_01,
            AYMR.strings.winter_omikuji_shokichi_02,
            AYMR.strings.winter_omikuji_shokichi_03,
            AYMR.strings.winter_omikuji_shokichi_04,
            AYMR.strings.winter_omikuji_shokichi_05,
            AYMR.strings.winter_omikuji_shokichi_06,
            AYMR.strings.winter_omikuji_shokichi_07,
            AYMR.strings.winter_omikuji_shokichi_08,
            AYMR.strings.winter_omikuji_shokichi_09,
            AYMR.strings.winter_omikuji_shokichi_10,
            AYMR.strings.winter_omikuji_shokichi_11,
            AYMR.strings.winter_omikuji_shokichi_12,
            AYMR.strings.winter_omikuji_shokichi_13,
            AYMR.strings.winter_omikuji_shokichi_14,
            AYMR.strings.winter_omikuji_shokichi_15,
            AYMR.strings.winter_omikuji_shokichi_16,
            AYMR.strings.winter_omikuji_shokichi_17,
            AYMR.strings.winter_omikuji_shokichi_18,
            AYMR.strings.winter_omikuji_shokichi_19,
            AYMR.strings.winter_omikuji_shokichi_20,
        ),
        OmikujiRarity.KICHI to listOf(
            AYMR.strings.winter_omikuji_kichi_01,
            AYMR.strings.winter_omikuji_kichi_02,
            AYMR.strings.winter_omikuji_kichi_03,
            AYMR.strings.winter_omikuji_kichi_04,
            AYMR.strings.winter_omikuji_kichi_05,
            AYMR.strings.winter_omikuji_kichi_06,
            AYMR.strings.winter_omikuji_kichi_07,
            AYMR.strings.winter_omikuji_kichi_08,
            AYMR.strings.winter_omikuji_kichi_09,
            AYMR.strings.winter_omikuji_kichi_10,
            AYMR.strings.winter_omikuji_kichi_11,
            AYMR.strings.winter_omikuji_kichi_12,
            AYMR.strings.winter_omikuji_kichi_13,
            AYMR.strings.winter_omikuji_kichi_14,
            AYMR.strings.winter_omikuji_kichi_15,
            AYMR.strings.winter_omikuji_kichi_16,
            AYMR.strings.winter_omikuji_kichi_17,
            AYMR.strings.winter_omikuji_kichi_18,
            AYMR.strings.winter_omikuji_kichi_19,
            AYMR.strings.winter_omikuji_kichi_20,
        ),
        OmikujiRarity.CHUKICHI to listOf(
            AYMR.strings.winter_omikuji_chukichi_01,
            AYMR.strings.winter_omikuji_chukichi_02,
            AYMR.strings.winter_omikuji_chukichi_03,
            AYMR.strings.winter_omikuji_chukichi_04,
            AYMR.strings.winter_omikuji_chukichi_05,
            AYMR.strings.winter_omikuji_chukichi_06,
            AYMR.strings.winter_omikuji_chukichi_07,
            AYMR.strings.winter_omikuji_chukichi_08,
            AYMR.strings.winter_omikuji_chukichi_09,
            AYMR.strings.winter_omikuji_chukichi_10,
            AYMR.strings.winter_omikuji_chukichi_11,
            AYMR.strings.winter_omikuji_chukichi_12,
            AYMR.strings.winter_omikuji_chukichi_13,
            AYMR.strings.winter_omikuji_chukichi_14,
            AYMR.strings.winter_omikuji_chukichi_15,
            AYMR.strings.winter_omikuji_chukichi_16,
            AYMR.strings.winter_omikuji_chukichi_17,
            AYMR.strings.winter_omikuji_chukichi_18,
            AYMR.strings.winter_omikuji_chukichi_19,
            AYMR.strings.winter_omikuji_chukichi_20,
        ),
        OmikujiRarity.DAIKICHI to listOf(
            AYMR.strings.winter_omikuji_daikichi_01,
            AYMR.strings.winter_omikuji_daikichi_02,
            AYMR.strings.winter_omikuji_daikichi_03,
            AYMR.strings.winter_omikuji_daikichi_04,
            AYMR.strings.winter_omikuji_daikichi_05,
            AYMR.strings.winter_omikuji_daikichi_06,
            AYMR.strings.winter_omikuji_daikichi_07,
            AYMR.strings.winter_omikuji_daikichi_08,
            AYMR.strings.winter_omikuji_daikichi_09,
            AYMR.strings.winter_omikuji_daikichi_10,
            AYMR.strings.winter_omikuji_daikichi_11,
            AYMR.strings.winter_omikuji_daikichi_12,
            AYMR.strings.winter_omikuji_daikichi_13,
            AYMR.strings.winter_omikuji_daikichi_14,
            AYMR.strings.winter_omikuji_daikichi_15,
            AYMR.strings.winter_omikuji_daikichi_16,
            AYMR.strings.winter_omikuji_daikichi_17,
            AYMR.strings.winter_omikuji_daikichi_18,
            AYMR.strings.winter_omikuji_daikichi_19,
            AYMR.strings.winter_omikuji_daikichi_20,
        ),
        OmikujiRarity.DAIDAIKICHI to listOf(
            AYMR.strings.winter_omikuji_daidaikichi_01,
            AYMR.strings.winter_omikuji_daidaikichi_02,
            AYMR.strings.winter_omikuji_daidaikichi_03,
            AYMR.strings.winter_omikuji_daidaikichi_04,
            AYMR.strings.winter_omikuji_daidaikichi_05,
            AYMR.strings.winter_omikuji_daidaikichi_06,
            AYMR.strings.winter_omikuji_daidaikichi_07,
            AYMR.strings.winter_omikuji_daidaikichi_08,
            AYMR.strings.winter_omikuji_daidaikichi_09,
            AYMR.strings.winter_omikuji_daidaikichi_10,
            AYMR.strings.winter_omikuji_daidaikichi_11,
            AYMR.strings.winter_omikuji_daidaikichi_12,
            AYMR.strings.winter_omikuji_daidaikichi_13,
            AYMR.strings.winter_omikuji_daidaikichi_14,
            AYMR.strings.winter_omikuji_daidaikichi_15,
            AYMR.strings.winter_omikuji_daidaikichi_16,
            AYMR.strings.winter_omikuji_daidaikichi_17,
            AYMR.strings.winter_omikuji_daidaikichi_18,
            AYMR.strings.winter_omikuji_daidaikichi_19,
            AYMR.strings.winter_omikuji_daidaikichi_20,
        ),
    )

    val omikujiFortuneRes: List<StringResource> = OmikujiRarity.entries.flatMap {
        omikujiFortuneResByRarity[it].orEmpty()
    }

    val greetFriendWishRes: List<StringResource> = listOf(
        AYMR.strings.winter_greet_wish_01,
        AYMR.strings.winter_greet_wish_02,
        AYMR.strings.winter_greet_wish_03,
        AYMR.strings.winter_greet_wish_04,
    )

    fun omikujiFortunesFor(rarity: OmikujiRarity): List<StringResource> =
        omikujiFortuneResByRarity[rarity].orEmpty()

    /** Picks the localized resource for [rarity]; [index] may be any integer. */
    fun omikujiFortuneRes(rarity: OmikujiRarity, index: Int): StringResource {
        val pool = omikujiFortunesFor(rarity)
        if (pool.isEmpty()) return AYMR.strings.winter_omikuji_shokichi_01
        return pool[safeIndex(index, pool.size)]
    }

    /** Picks a localized fortune resource from the flat 100-line catalogue. */
    fun omikujiFortuneRes(index: Int): StringResource {
        if (omikujiFortuneRes.isEmpty()) return AYMR.strings.winter_omikuji_shokichi_01
        return omikujiFortuneRes[safeIndex(index, omikujiFortuneRes.size)]
    }

    fun greetFriendWishRes(index: Int): StringResource {
        if (greetFriendWishRes.isEmpty()) return AYMR.strings.winter_greet_wish_01
        return greetFriendWishRes[safeIndex(index, greetFriendWishRes.size)]
    }

    fun localizeYears(text: String, year: Int?): String {
        if (year == null) return text
        return text.replace("2027", year.toString()).replace("2026", (year - 1).toString())
    }

    private fun safeIndex(index: Int, size: Int): Int {
        if (size == 0) return 0
        return ((index % size) + size) % size
    }
}
