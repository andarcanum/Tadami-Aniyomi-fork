package eu.kanade.presentation.seasonal.winter

import eu.kanade.domain.ui.UiPreferences
import tachiyomi.domain.achievement.model.AchievementEvent
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Three optional media slots for the "Triptych of First Snow" secret reward. */
enum class WinterMediaSlot {
    MANGA,
    ANIME,
    NOVEL,
}

/**
 * Records the first title opened for [slot] in the current winter season year.
 *
 * @return `true` when this call completed all 3 slots (triggering Triptych unlock), `false` otherwise.
 */
fun recordWinterTriptychSlotIfNeeded(
    uiPreferences: UiPreferences,
    slot: WinterMediaSlot,
    title: String,
    date: LocalDate = LocalDate.now(),
    debugOverride: String = sanitizeWinterDebugOverride(uiPreferences.winterDebugActOverride().get()),
): Boolean {
    if (title.isBlank()) return false
    if (!canUnsealWinterEnvelope(date = date, debugOverride = debugOverride)) return false

    val seasonYear = resolveWinterYearForSeason(date)
    val storedYear = uiPreferences.winterTriptychYear().get()
    if (storedYear != 0 && storedYear != seasonYear) {
        uiPreferences.winterTriptychMangaTitle().set("")
        uiPreferences.winterTriptychAnimeTitle().set("")
        uiPreferences.winterTriptychNovelTitle().set("")
    }

    val targetPref = when (slot) {
        WinterMediaSlot.MANGA -> uiPreferences.winterTriptychMangaTitle()
        WinterMediaSlot.ANIME -> uiPreferences.winterTriptychAnimeTitle()
        WinterMediaSlot.NOVEL -> uiPreferences.winterTriptychNovelTitle()
    }
    if (targetPref.get().isBlank()) {
        targetPref.set(title.trim())
        uiPreferences.winterTriptychYear().set(seasonYear)
        // Keep the main Hatsuyomi card in sync when the first media slot of the season is recorded.
        if (uiPreferences.winterHatsuyomiTitle().get().isBlank()) {
            recordWinterHatsuyomiIfNeeded(
                uiPreferences = uiPreferences,
                title = title.trim(),
                act = resolveWinterAct(date, debugOverride),
                date = date,
                debugOverride = debugOverride,
            )
        }
    }

    val allFilled = uiPreferences.winterTriptychMangaTitle().get().isNotBlank() &&
        uiPreferences.winterTriptychAnimeTitle().get().isNotBlank() &&
        uiPreferences.winterTriptychNovelTitle().get().isNotBlank()

    if (allFilled && !uiPreferences.winterTriptychRingUnlocked().get()) {
        uiPreferences.winterTriptychRingUnlocked().set(true)
        emitWinterSecretFeature(AchievementEvent.Feature.WINTER_TRIPTYCH_COMPLETE)
        return true
    }
    return false
}

/**
 * Records the first read of the winter season ("Hatsuyomi", 初読) exactly once per season.
 *
 * The read counts while the New Year window is active (Act II / Act III) or during the
 * January 1–14 holiday window. Once a title has been stored for the current season year,
 * later reads never overwrite it.
 *
 * @return `true` when this call stored the season's first read, `false` otherwise.
 */
fun recordWinterHatsuyomiIfNeeded(
    uiPreferences: UiPreferences,
    title: String,
    act: WinterAct,
    date: LocalDate = LocalDate.now(),
    debugOverride: String = sanitizeWinterDebugOverride(uiPreferences.winterDebugActOverride().get()),
): Boolean {
    if (title.isBlank()) return false

    val isHolidayWindow = canUnsealWinterEnvelope(
        date = date,
        debugOverride = debugOverride,
    )
    if (!isHolidayWindow) return false

    val seasonYear = resolveWinterYearForSeason(date)
    val titlePreference = uiPreferences.winterHatsuyomiTitle()
    val storedYear = uiPreferences.winterHatsuyomiYear().get()
    if (titlePreference.get().isNotBlank() && (storedYear == 0 || storedYear == seasonYear)) {
        return false
    }

    titlePreference.set(title)
    uiPreferences.winterHatsuyomiEpochDay().set(date.toEpochDay())
    uiPreferences.winterHatsuyomiYear().set(seasonYear)
    uiPreferences.winterHatsuyomiDate().set(
        formatWinterHatsuyomiDate(date, isRussian = isWinterRussianDefaultLocale()),
    )
    addOwnedWinterRelics(uiPreferences, WinterRelicKey.HATSUYOMI)
    return true
}

/** Formats a Hatsuyomi date cleanly in the requested language (RU or EN), independent of JVM default. */
fun formatWinterHatsuyomiDate(
    date: LocalDate,
    isRussian: Boolean = isWinterRussianDefaultLocale(),
): String {
    val locale = if (isRussian) Locale.forLanguageTag("ru") else Locale.ENGLISH
    return date.format(DateTimeFormatter.ofPattern("d MMM yyyy", locale))
        .replace(".", "")
}

/** Resolves the display date for Hatsuyomi preferring the locale-independent epoch day. */
fun resolveWinterHatsuyomiDisplayDate(
    epochDay: Long,
    fallbackFormatted: String,
    isRussian: Boolean,
): String {
    if (epochDay > 0L) {
        return formatWinterHatsuyomiDate(LocalDate.ofEpochDay(epochDay), isRussian = isRussian)
    }
    return fallbackFormatted
}
