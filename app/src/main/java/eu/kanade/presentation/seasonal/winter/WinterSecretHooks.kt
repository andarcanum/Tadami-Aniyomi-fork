package eu.kanade.presentation.seasonal.winter

import dev.icerock.moko.resources.StringResource
import eu.kanade.domain.ui.UiPreferences
import tachiyomi.data.achievement.handler.AchievementEventBus
import tachiyomi.data.achievement.handler.AchievementHandler
import tachiyomi.domain.achievement.model.AchievementEvent
import tachiyomi.i18n.aniyomi.AYMR
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.time.LocalTime
import kotlin.math.abs

/**
 * Shared hooks for the Winter Edition I (2026–2027) secret achievements and cosmetic unlocks.
 */
enum class WinterChimeTimbre(val id: String) {
    CRYSTAL("crystal"),
    BELL("bell"),
    HEARTH("hearth"),
    ;

    companion object {
        fun fromId(id: String?): WinterChimeTimbre =
            entries.firstOrNull { it.id == id } ?: CRYSTAL
    }
}

/** Fires an [AchievementEvent.FeatureUsed] via the canonical [AchievementHandler] path with EventBus fallback. */
fun emitWinterSecretFeature(feature: AchievementEvent.Feature) {
    val dispatched = runCatching {
        Injekt.get<AchievementHandler>().trackFeatureUsed(feature)
        true
    }.getOrDefault(false)
    if (!dispatched) {
        runCatching {
            Injekt.get<AchievementEventBus>().tryEmit(AchievementEvent.FeatureUsed(feature))
        }
    }
}

/** Returns true during the quiet night window (00:00..03:59 local time). */
fun isWinterNightHour(hour: Int): Boolean = hour in 0..3

/**
 * Records permanent Winter Night Keeper cosmetic unlocks (Aurora Sky + Kotatsu Light preset)
 * when a chapter or episode is opened between 00:00 and 03:59 local time.
 */
fun recordWinterNightReadingIfNeeded(
    uiPreferences: UiPreferences?,
    nowHour: Int = LocalTime.now().hour,
) {
    if (uiPreferences == null || !isWinterNightHour(nowHour)) return
    if (!uiPreferences.winterAuroraSkyUnlocked().get()) {
        uiPreferences.winterAuroraSkyUnlocked().set(true)
    }
    if (!uiPreferences.winterKotatsuPresetUnlocked().get()) {
        uiPreferences.winterKotatsuPresetUnlocked().set(true)
    }
}

/**
 * Resolves a Moko [StringResource] via the active [android.app.Application] context.
 * Returns an empty string when invoked from pure JVM unit tests without an Android runtime.
 */
internal fun resolveWinterMoko(res: StringResource, vararg args: Any): String = runCatching {
    val ctx = Injekt.get<android.app.Application>()
    if (args.isEmpty()) ctx.getString(res.resourceId) else ctx.getString(res.resourceId, *args)
}.getOrDefault("")

/**
 * Deterministic index (`0..31`) across the 32 unique personal letters for the unfolded Nengajo stationery.
 */
fun resolveWinterLetterIndex(
    edition: NengajoEdition,
    year: Int,
    ownerName: String?,
): Int {
    val cleanOwner = ownerName?.trim()?.lowercase().orEmpty()
    val seed = (edition.ordinal * 31) + year * 17 + cleanOwner.hashCode()
    return abs(seed) % WINTER_LETTER_RESOURCES.size
}

/** Resolves the localized personal letter string resource for [index]. */
fun winterLetterStringResource(index: Int): StringResource {
    val safeIndex = ((index % WINTER_LETTER_RESOURCES.size) + WINTER_LETTER_RESOURCES.size) %
        WINTER_LETTER_RESOURCES.size
    return WINTER_LETTER_RESOURCES[safeIndex]
}

private val WINTER_LETTER_RESOURCES: List<StringResource> = listOf(
    AYMR.strings.winter_letter_01,
    AYMR.strings.winter_letter_02,
    AYMR.strings.winter_letter_03,
    AYMR.strings.winter_letter_04,
    AYMR.strings.winter_letter_05,
    AYMR.strings.winter_letter_06,
    AYMR.strings.winter_letter_07,
    AYMR.strings.winter_letter_08,
    AYMR.strings.winter_letter_09,
    AYMR.strings.winter_letter_10,
    AYMR.strings.winter_letter_11,
    AYMR.strings.winter_letter_12,
    AYMR.strings.winter_letter_13,
    AYMR.strings.winter_letter_14,
    AYMR.strings.winter_letter_15,
    AYMR.strings.winter_letter_16,
    AYMR.strings.winter_letter_17,
    AYMR.strings.winter_letter_18,
    AYMR.strings.winter_letter_19,
    AYMR.strings.winter_letter_20,
    AYMR.strings.winter_letter_21,
    AYMR.strings.winter_letter_22,
    AYMR.strings.winter_letter_23,
    AYMR.strings.winter_letter_24,
    AYMR.strings.winter_letter_25,
    AYMR.strings.winter_letter_26,
    AYMR.strings.winter_letter_27,
    AYMR.strings.winter_letter_28,
    AYMR.strings.winter_letter_29,
    AYMR.strings.winter_letter_30,
    AYMR.strings.winter_letter_31,
    AYMR.strings.winter_letter_32,
)
