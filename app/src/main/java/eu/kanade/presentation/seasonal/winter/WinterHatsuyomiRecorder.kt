package eu.kanade.presentation.seasonal.winter

import eu.kanade.domain.ui.UiPreferences
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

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
