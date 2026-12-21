package eu.kanade.presentation.seasonal.winter.treasury

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.tadami.aurora.R
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.domain.ui.model.EInkProfile
import eu.kanade.domain.ui.model.ThemeMode
import eu.kanade.presentation.seasonal.winter.LocalWinterSeasonState
import eu.kanade.presentation.seasonal.winter.NengajoEdition
import eu.kanade.presentation.seasonal.winter.WinterReaderStats
import eu.kanade.presentation.seasonal.winter.WinterRelicAvailability
import eu.kanade.presentation.seasonal.winter.WinterRelicKey
import eu.kanade.presentation.seasonal.winter.WinterRenderTier
import eu.kanade.presentation.seasonal.winter.backDrawableRes
import eu.kanade.presentation.seasonal.winter.drawableRes
import eu.kanade.presentation.seasonal.winter.isWinterRussianDefaultLocale
import eu.kanade.presentation.theme.AuroraTheme
import tachiyomi.presentation.core.util.collectAsState
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

/**
 * Approved Pine-Charcoal + Festive Crimson + Deep Spruce palette for the Winter Treasury
 * hub, diorama stage, and relic sheets across Dark, AMOLED, Light, and E-Ink modes.
 */
@Immutable
data class WinterTreasuryPalette(
    val isDark: Boolean,
    val isAmoled: Boolean,
    val isEInk: Boolean,
    val isEInkColor: Boolean,
    val bg: Color,
    val bgTop: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val glass: Color,
    val glassStrong: Color,
    val text: Color,
    val textMuted: Color,
    val textSubtle: Color,
    val divider: Color,
    val crimson: Color,
    val crimsonHi: Color,
    val crimsonLo: Color,
    val onCrimson: Color,
    val spruce: Color,
    val spruceHi: Color,
    val spruceSoft: Color,
    val onSpruce: Color,
    val spruceInk: Color,
    val brassMuted: Color,
    val rimTop: Color,
    val rimMid: Color,
    val rimBot: Color,
    val einkBorder: Color,
)

/**
 * Non-composable palette resolver supporting Dark, AMOLED, Light, and E-Ink variants.
 */
fun winterTreasuryPalette(
    isDark: Boolean,
    isAmoled: Boolean = false,
    isEInk: Boolean = false,
    isEInkColor: Boolean = false,
): WinterTreasuryPalette {
    if (isEInk) {
        val ink = Color(0xFF111111)
        val paper = Color(0xFFF7F7F5)
        return WinterTreasuryPalette(
            isDark = false,
            isAmoled = false,
            isEInk = true,
            isEInkColor = isEInkColor,
            bg = paper,
            bgTop = paper,
            surface = paper,
            surfaceElevated = Color(0xFFEAEAE6),
            glass = paper,
            glassStrong = paper,
            text = ink,
            textMuted = Color(0xFF333333),
            textSubtle = Color(0xFF555555),
            divider = ink,
            crimson = ink,
            crimsonHi = ink,
            crimsonLo = ink,
            onCrimson = paper,
            spruce = ink,
            spruceHi = ink,
            spruceSoft = Color(0xFFEAEAE6),
            onSpruce = paper,
            spruceInk = ink,
            brassMuted = ink,
            rimTop = ink,
            rimMid = ink,
            rimBot = ink,
            einkBorder = ink,
        )
    }

    if (!isDark) {
        val ink = Color(0xFF161B18)
        val spruce = Color(0xFF1D5B3F)
        return WinterTreasuryPalette(
            isDark = false,
            isAmoled = false,
            isEInk = false,
            isEInkColor = false,
            bg = Color(0xFFF4F3EE),
            bgTop = Color(0xFFEBEAE3),
            surface = Color(0xFFFFFFFF),
            surfaceElevated = Color(0xFFECECE5),
            glass = Color(0xDBFFFFFD),
            glassStrong = Color(0xFAFCFCF9),
            text = ink,
            textMuted = ink.copy(alpha = 0.66f),
            textSubtle = ink.copy(alpha = 0.48f),
            divider = ink.copy(alpha = 0.09f),
            crimson = Color(0xFFA62939),
            crimsonHi = Color(0xFFBE3648),
            crimsonLo = Color(0xFF7B1C28),
            onCrimson = Color(0xFFFFF6F5),
            spruce = spruce,
            spruceHi = spruce,
            spruceSoft = spruce.copy(alpha = 0.12f),
            onSpruce = Color(0xFFF2FBF6),
            spruceInk = Color(0xFF13442E),
            brassMuted = Color(0xFF7E6232),
            rimTop = Color.White.copy(alpha = 0.95f),
            rimMid = ink.copy(alpha = 0.12f),
            rimBot = ink.copy(alpha = 0.08f),
            einkBorder = ink,
        )
    }

    val spruce = Color(0xFF2E6F52)
    val darkText = Color(0xFFF4F2EC)
    val mutedBase = Color(0xFFEBE8E0)
    return WinterTreasuryPalette(
        isDark = true,
        isAmoled = isAmoled,
        isEInk = false,
        isEInkColor = false,
        bg = if (isAmoled) Color(0xFF000000) else Color(0xFF0A0E0C),
        bgTop = if (isAmoled) Color(0xFF040706) else Color(0xFF111A16),
        surface = if (isAmoled) Color(0xFF070908) else Color(0xFF121816),
        surfaceElevated = if (isAmoled) Color(0xFF0E1311) else Color(0xFF19221F),
        glass = if (isAmoled) Color(0xD6070908) else Color(0xC7101613),
        glassStrong = if (isAmoled) Color(0xF5050606) else Color(0xF50F1412),
        text = darkText,
        textMuted = mutedBase.copy(alpha = 0.66f),
        textSubtle = mutedBase.copy(alpha = 0.44f),
        divider = darkText.copy(alpha = 0.08f),
        crimson = Color(0xFFB83344),
        crimsonHi = Color(0xFFCF4557),
        crimsonLo = Color(0xFF841E2C),
        onCrimson = Color(0xFFFFF6F5),
        spruce = spruce,
        spruceHi = Color(0xFF4AA17A),
        spruceSoft = spruce.copy(alpha = 0.18f),
        onSpruce = Color(0xFFF2FBF6),
        spruceInk = Color(0xFFBBE6D0),
        brassMuted = Color(0xFFD8B979),
        rimTop = Color.White.copy(alpha = 0.28f),
        rimMid = Color.White.copy(alpha = 0.08f),
        rimBot = Color.White.copy(alpha = 0.02f),
        einkBorder = Color(0xFF111111),
    )
}

/**
 * Resolves the [WinterTreasuryPalette] from the active Aurora theme, system dark mode,
 * E-Ink preferences, and winter season state.
 */
@Composable
fun rememberWinterTreasuryPalette(): WinterTreasuryPalette {
    val colors = AuroraTheme.colors
    val systemDark = isSystemInDarkTheme()
    val seasonState = LocalWinterSeasonState.current
    val uiPreferences = remember { runCatching { Injekt.get<UiPreferences>() }.getOrNull() }
    val themeMode = if (uiPreferences != null) {
        uiPreferences.themeMode().collectAsState().value
    } else {
        null
    }
    val amoledPref = if (uiPreferences != null) {
        uiPreferences.themeDarkAmoled().collectAsState().value
    } else {
        false
    }
    val isDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> systemDark || colors.isDark
        null -> colors.isDark
    }
    val isAmoled = isDark && (colors.isAmoled || amoledPref)
    val isEInk = colors.isEInk ||
        colors.eInkProfile != EInkProfile.OFF ||
        seasonState.renderTier == WinterRenderTier.STATIC_EINK
    val isEInkColor = colors.eInkProfile == EInkProfile.COLOR
    return remember(isDark, isAmoled, isEInk, isEInkColor) {
        winterTreasuryPalette(
            isDark = isDark,
            isAmoled = isAmoled,
            isEInk = isEInk,
            isEInkColor = isEInkColor,
        )
    }
}

/**
 * Tadami top-lit specular optical rim surface without blur or drop shadows.
 * Falls back to a flat crisp border on E-Ink displays.
 */
fun Modifier.winterOpticalRim(
    shape: Shape,
    fillBrush: Brush?,
    fillColor: Color = Color.Unspecified,
    rimTop: Color,
    rimMid: Color,
    rimBot: Color,
    isEInk: Boolean,
    einkBorderColor: Color,
    borderWidth: Dp = 1.dp,
): Modifier {
    val clipped = this.clip(shape)
    if (isEInk) {
        val filled = if (fillColor != Color.Unspecified) {
            clipped.background(color = fillColor, shape = shape)
        } else {
            clipped
        }
        return filled.border(width = borderWidth, color = einkBorderColor, shape = shape)
    }
    val filled = when {
        fillBrush != null -> clipped.background(brush = fillBrush, shape = shape)
        fillColor != Color.Unspecified -> clipped.background(color = fillColor, shape = shape)
        else -> clipped
    }
    val rimBrush = Brush.verticalGradient(
        0f to rimTop,
        0.38f to rimMid,
        1f to rimBot,
    )
    return filled.border(width = borderWidth, brush = rimBrush, shape = shape)
}

/**
 * Snapshot of the user's five winter treasury relics and profile header metadata.
 */
@Immutable
data class WinterTreasurySnapshot(
    val year: Int = 2027,
    val edition: NengajoEdition = NengajoEdition.FUSHIMI,
    val themeApplied: Boolean = false,
    val washiApplied: Boolean = false,
    val ringEnabled: Boolean = false,
    val hatsuyomiTitle: String = "",
    val hatsuyomiDate: String = "",
    val novelLampEnabled: Boolean = true,
    val stats: WinterReaderStats? = null,
    val profileName: String = "",
    val profileAvatarUrl: String? = null,
    val relicAvailability: Map<WinterTreasuryRelic, WinterRelicAvailability> = emptyMap(),
) {
    val activeCount: Int
        get() {
            var count = 0
            if (!availabilityOf(WinterTreasuryRelic.NENGAJO).isLockedState()) count++
            if (themeApplied && !availabilityOf(WinterTreasuryRelic.THEME).isLockedState()) count++
            if (washiApplied && !availabilityOf(WinterTreasuryRelic.WASHI).isLockedState()) count++
            if (ringEnabled && !availabilityOf(WinterTreasuryRelic.RING).isLockedState()) count++
            if (hatsuyomiTitle.isNotBlank() && !availabilityOf(WinterTreasuryRelic.HATSUYOMI).isLockedState()) count++
            return count
        }

    fun availabilityOf(relic: WinterTreasuryRelic): WinterRelicAvailability =
        relicAvailability[relic] ?: WinterRelicAvailability.LOCKED_MISSED
}

fun WinterTreasuryRelic.toPolicyKey(): WinterRelicKey = when (this) {
    WinterTreasuryRelic.NENGAJO -> WinterRelicKey.NENGAJO
    WinterTreasuryRelic.THEME -> WinterRelicKey.THEME
    WinterTreasuryRelic.WASHI -> WinterRelicKey.WASHI
    WinterTreasuryRelic.RING -> WinterRelicKey.RING
    WinterTreasuryRelic.HATSUYOMI -> WinterRelicKey.HATSUYOMI
}

fun WinterRelicAvailability.isLockedState(): Boolean = when (this) {
    WinterRelicAvailability.LOCKED_UNTIL_DEC25,
    WinterRelicAvailability.LOCKED_UNTIL_JAN1,
    WinterRelicAvailability.LOCKED_MISSED,
    WinterRelicAvailability.HIDDEN_PRE_LAUNCH,
    -> true
    WinterRelicAvailability.OWNED,
    WinterRelicAvailability.CLAIMABLE,
    -> false
}

fun WinterRelicAvailability.shortLockLabel(
    isRussian: Boolean = isWinterRussianDefaultLocale(),
): String? = when (this) {
    WinterRelicAvailability.LOCKED_UNTIL_DEC25 -> if (isRussian) "25 дек" else "Dec 25"
    WinterRelicAvailability.LOCKED_UNTIL_JAN1 -> if (isRussian) "1 янв" else "Jan 1"
    WinterRelicAvailability.LOCKED_MISSED,
    WinterRelicAvailability.HIDDEN_PRE_LAUNCH,
    -> if (isRussian) "Закрыто" else "Locked"
    else -> null
}

fun WinterRelicAvailability.lockToastMessage(
    isRussian: Boolean = isWinterRussianDefaultLocale(),
): String? = when (this) {
    WinterRelicAvailability.LOCKED_UNTIL_DEC25 ->
        if (isRussian) "Откроется 25 декабря" else "Unlocks on December 25"
    WinterRelicAvailability.LOCKED_UNTIL_JAN1 ->
        if (isRussian) "Откроется 1 января в 00:00" else "Unlocks on January 1 at 00:00"
    WinterRelicAvailability.LOCKED_MISSED,
    WinterRelicAvailability.HIDDEN_PRE_LAUNCH,
    -> if (isRussian) {
        "Событие завершено · Вернётся следующей зимой"
    } else {
        "Event ended · Returns next winter"
    }
    else -> null
}

/**
 * Localized metadata and front/back postcard drawables for a [NengajoEdition].
 */
@Immutable
data class WinterEditionMeta(
    val edition: NengajoEdition,
    val nameRu: String,
    val noteRu: String,
    val wishRu: String,
    val frontRes: Int,
    val backRes: Int,
    val ringDrawableRes: Int,
)

/**
 * Returns localized display metadata and drawable resources matching the approved prototype.
 */
fun winterEditionMeta(
    edition: NengajoEdition,
    isRussian: Boolean = isWinterRussianDefaultLocale(),
): WinterEditionMeta = when (edition) {
    NengajoEdition.FUSHIMI -> WinterEditionMeta(
        edition = edition,
        nameRu = if (isRussian) "Фусими" else "Fushimi",
        noteRu = if (isRussian) "Тории на воде и фонари" else "Water torii & lanterns",
        wishRu = if (isRussian) {
            "Пусть свет бумажных фонарей бережёт твой путь весь год."
        } else {
            "May the glow of paper lanterns guide your path all year."
        },
        frontRes = edition.drawableRes,
        backRes = edition.backDrawableRes,
        ringDrawableRes = R.drawable.winter_ring_fushimi,
    )
    NengajoEdition.KINTSUGI -> WinterEditionMeta(
        edition = edition,
        nameRu = if (isRussian) "Кинцуги" else "Kintsugi",
        noteRu = if (isRussian) "Золотые трещины и лак" else "Gold seams & lacquer",
        wishRu = if (isRussian) {
            "Пусть каждый новый поворот года сияет теплее золота."
        } else {
            "May every turn of the new year shine warmer than gold."
        },
        frontRes = edition.drawableRes,
        backRes = edition.backDrawableRes,
        ringDrawableRes = R.drawable.winter_ring_kintsugi,
    )
    NengajoEdition.HOKKAIDO -> WinterEditionMeta(
        edition = edition,
        nameRu = if (isRussian) "Хоккайдо" else "Hokkaido",
        noteRu = if (isRussian) "Полярный экспресс и снег" else "Snow express & frost",
        wishRu = if (isRussian) {
            "Пусть тёплые огни вагона ведут только к добрым историям."
        } else {
            "May warm train lights lead only toward good stories."
        },
        frontRes = edition.drawableRes,
        backRes = edition.backDrawableRes,
        ringDrawableRes = R.drawable.winter_ring_hokkaido,
    )
    NengajoEdition.TEAHOUSE -> WinterEditionMeta(
        edition = edition,
        nameRu = if (isRussian) "Чайный дом" else "Teahouse",
        noteRu = if (isRussian) "Тёплые сёдзи и зимний сад" else "Warm shoji & winter garden",
        wishRu = if (isRussian) {
            "Тихих вечеров, ароматного чая и неспешного чтения у окна."
        } else {
            "Quiet evenings, warm tea, and unhurried reading by the window."
        },
        frontRes = edition.drawableRes,
        backRes = edition.backDrawableRes,
        ringDrawableRes = R.drawable.winter_ring_teahouse,
    )
    NengajoEdition.CRANES -> WinterEditionMeta(
        edition = edition,
        nameRu = if (isRussian) "Журавли" else "Cranes",
        noteRu = if (isRussian) "Первый рассвет и слива" else "First dawn & plum blossom",
        wishRu = if (isRussian) {
            "Высокого полёта и ясного утра в каждой главе 2027 года."
        } else {
            "Clear mornings and soaring hopes in every chapter of 2027."
        },
        frontRes = edition.drawableRes,
        backRes = edition.backDrawableRes,
        ringDrawableRes = R.drawable.winter_ring_cranes,
    )
    NengajoEdition.OBSERVATORY -> WinterEditionMeta(
        edition = edition,
        nameRu = if (isRussian) "Обсерватория" else "Observatory",
        noteRu = if (isRussian) "Северное сияние и пагода" else "Aurora & moonlit pagoda",
        wishRu = if (isRussian) {
            "Большого неба, тихих звёзд и редких находок в библиотеке."
        } else {
            "Wide skies, quiet stars, and rare discoveries in your library."
        },
        frontRes = edition.drawableRes,
        backRes = edition.backDrawableRes,
        ringDrawableRes = R.drawable.winter_ring_observatory,
    )
    NengajoEdition.ONSEN -> WinterEditionMeta(
        edition = edition,
        nameRu = if (isRussian) "Снежный онсэн" else "Snowy Onsen",
        noteRu = if (isRussian) "Горячий пар и фонари" else "Hot steam & lanterns",
        wishRu = if (isRussian) {
            "Тёплого отдыха, тишины и светлых вечеров за чтением."
        } else {
            "Warm rest, stillness, and bright evenings with a good book."
        },
        frontRes = edition.drawableRes,
        backRes = edition.backDrawableRes,
        ringDrawableRes = R.drawable.winter_ring_onsen,
    )
    NengajoEdition.BAMBOO_MOON -> WinterEditionMeta(
        edition = edition,
        nameRu = if (isRussian) "Лунный бамбук" else "Bamboo Moon",
        noteRu = if (isRussian) "Арасияма под луной" else "Moonlit Arashiyama grove",
        wishRu = if (isRussian) {
            "Ясного взгляда, спокойного ритма и красивых историй."
        } else {
            "Clear focus, a steady rhythm, and unforgettable stories."
        },
        frontRes = edition.drawableRes,
        backRes = edition.backDrawableRes,
        ringDrawableRes = R.drawable.winter_ring_bamboo_moon,
    )
    NengajoEdition.DARUMA_CRAFT -> WinterEditionMeta(
        edition = edition,
        nameRu = if (isRussian) "Мастерская Дарумы" else "Daruma Atelier",
        noteRu = if (isRussian) "Алый лак и тушь суми-э" else "Crimson lacquer & sumi-e",
        wishRu = if (isRussian) {
            "Пусть каждая задуманная глава нового года исполнится."
        } else {
            "May every chapter you wish for in the new year come true."
        },
        frontRes = edition.drawableRes,
        backRes = edition.backDrawableRes,
        ringDrawableRes = R.drawable.winter_ring_daruma_craft,
    )
    NengajoEdition.SHRINE_BELL -> WinterEditionMeta(
        edition = edition,
        nameRu = if (isRussian) "Колокол 108" else "Shrine Bell",
        noteRu = if (isRussian) "Дзёя-но-канэ в метели" else "Joya no kane in snowfall",
        wishRu = if (isRussian) {
            "Чистого старта в 2027-м и запоминающихся марафонов."
        } else {
            "A fresh start in 2027 and memorable reading marathons."
        },
        frontRes = edition.drawableRes,
        backRes = edition.backDrawableRes,
        ringDrawableRes = R.drawable.winter_ring_shrine_bell,
    )
    NengajoEdition.KOTATSU_CAT -> WinterEditionMeta(
        edition = edition,
        nameRu = if (isRussian) "Котацу и кот" else "Kotatsu Cat",
        noteRu = if (isRussian) "Мандарины и манга" else "Mandarins & manga",
        wishRu = if (isRussian) {
            "Самых уютных вечеров под пледом с любимыми томами."
        } else {
            "The coziest evenings beneath a blanket with favorite volumes."
        },
        frontRes = edition.drawableRes,
        backRes = edition.backDrawableRes,
        ringDrawableRes = R.drawable.winter_ring_kotatsu_cat,
    )
    NengajoEdition.PAPER_LANTERN -> WinterEditionMeta(
        edition = edition,
        nameRu = if (isRussian) "Небесные фонари" else "Sky Lanterns",
        noteRu = if (isRussian) "Огни над зимним озером" else "Lights over a winter lake",
        wishRu = if (isRussian) {
            "Светлых мечтаний и любимых серий, греющих до самого утра."
        } else {
            "Bright dreams and favorite series that glow until dawn."
        },
        frontRes = edition.drawableRes,
        backRes = edition.backDrawableRes,
        ringDrawableRes = R.drawable.winter_ring_paper_lantern,
    )
    NengajoEdition.LIBRARY_SNOW -> WinterEditionMeta(
        edition = edition,
        nameRu = if (isRussian) "Зимняя библиотека" else "Winter Library",
        noteRu = if (isRussian) "Лампа и снег за окном" else "Desk lamp & falling snow",
        wishRu = if (isRussian) {
            "Бесконечных полок с ранобэ и тишины, где оживают миры."
        } else {
            "Endless shelves of light novels and stillness where worlds wake."
        },
        frontRes = edition.drawableRes,
        backRes = edition.backDrawableRes,
        ringDrawableRes = R.drawable.winter_ring_library_snow,
    )
    NengajoEdition.FUJI_DAWN -> WinterEditionMeta(
        edition = edition,
        nameRu = if (isRussian) "Рассвет на Фудзи" else "Fuji First Dawn",
        noteRu = if (isRussian) "Первый восход года" else "First sunrise of the year",
        wishRu = if (isRussian) {
            "Новых вершин, больших открытий и яркого старта в 2027-м."
        } else {
            "New heights, bold discoveries, and a bright start to 2027."
        },
        frontRes = edition.drawableRes,
        backRes = edition.backDrawableRes,
        ringDrawableRes = R.drawable.winter_ring_fuji_dawn,
    )
}
