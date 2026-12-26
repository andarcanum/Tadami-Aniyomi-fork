package eu.kanade.presentation.seasonal.winter

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.tadami.aurora.R
import eu.kanade.domain.ui.model.EInkProfile
import eu.kanade.presentation.theme.AuroraTheme
import tachiyomi.i18n.aniyomi.AYMR

/**
 * Edition-coordinated color system for the collectible Nengajō card.
 *
 * Every palette is derived from the v7.2 prototype tokens:
 * - dark / AMOLED / light surfaces,
 * - three E-Ink profiles (monochrome light, monochrome dark, colour),
 * - a brushed metallic foil that always follows the *edition* hue (never a
 *   pink/burgundy clash on Hokkaido or Teahouse),
 * - one solid, high-contrast CTA colour (no gradient buttons, no sparkle glyphs).
 */
@Immutable
data class WinterNengajoPalette(
    val edition: NengajoEdition,
    val isEInk: Boolean,
    val isEInkColor: Boolean,
    val isLight: Boolean,
    val surface: Color,
    val surfaceRaised: Color,
    val title: Color,
    val body: Color,
    val muted: Color,
    val accent: Color,
    val divider: Color,
    val border: Color,
    val frame: Color,
    val ctaSolid: Color,
    val ctaInk: Color,
    val foilStops: List<Color>,
    val foilText: Color,
    val foilSheen: Color,
    val hankoBg: Color,
    val hankoBorder: Color,
    val hankoText: Color,
    val auraAccent: Color,
    val relicRing: Color,
    val scrim: Color,
    val glare: Color,
    val editionName: String,
    val editionBadge: String,
    val admireSubtitle: String,
) {
    /** Rank ink matched to the current surface (dark / light / E-Ink). */
    fun rarityColor(rarity: OmikujiRarity): Color = when {
        isEInk -> accent
        isLight -> when (rarity) {
            OmikujiRarity.SHOKICHI -> Color(0xFF415268)
            OmikujiRarity.KICHI -> Color(0xFF8A5A18)
            OmikujiRarity.CHUKICHI -> Color(0xFF245B42)
            OmikujiRarity.DAIKICHI -> Color(0xFF8B2335)
            OmikujiRarity.DAIDAIKICHI -> Color(0xFF945B0E)
        }
        else -> when (rarity) {
            OmikujiRarity.SHOKICHI -> Color(0xFFC8D6E8)
            OmikujiRarity.KICHI -> Color(0xFFE6C27C)
            OmikujiRarity.CHUKICHI -> Color(0xFF96D6B0)
            OmikujiRarity.DAIKICHI -> Color(0xFFF4C98A)
            OmikujiRarity.DAIDAIKICHI -> Color(0xFFF8DA8C)
        }
    }
}

/** The six Nano Banana artworks shipped in `res/drawable-nodpi`. */
val NengajoEdition.drawableRes: Int
    get() = when (this) {
        NengajoEdition.FUSHIMI -> R.drawable.nengajo_fushimi
        NengajoEdition.HOKKAIDO -> R.drawable.nengajo_hokkaido
        NengajoEdition.TEAHOUSE -> R.drawable.nengajo_teahouse
        NengajoEdition.CRANES -> R.drawable.nengajo_cranes
        NengajoEdition.OBSERVATORY -> R.drawable.nengajo_observatory
        NengajoEdition.KINTSUGI -> R.drawable.nengajo_kintsugi
        NengajoEdition.ONSEN -> R.drawable.nengajo_onsen
        NengajoEdition.BAMBOO_MOON -> R.drawable.nengajo_bamboo_moon
        NengajoEdition.DARUMA_CRAFT -> R.drawable.nengajo_daruma_craft
        NengajoEdition.SHRINE_BELL -> R.drawable.nengajo_shrine_bell
        NengajoEdition.KOTATSU_CAT -> R.drawable.nengajo_kotatsu_cat
        NengajoEdition.PAPER_LANTERN -> R.drawable.nengajo_paper_lantern
        NengajoEdition.LIBRARY_SNOW -> R.drawable.nengajo_library_snow
        NengajoEdition.FUJI_DAWN -> R.drawable.nengajo_fuji_dawn
    }

/** The six matching Nano Banana back-face washi artworks shipped in `res/drawable-nodpi`. */
val NengajoEdition.backDrawableRes: Int
    get() = when (this) {
        NengajoEdition.FUSHIMI -> R.drawable.nengajo_back_fushimi
        NengajoEdition.HOKKAIDO -> R.drawable.nengajo_back_hokkaido
        NengajoEdition.TEAHOUSE -> R.drawable.nengajo_back_teahouse
        NengajoEdition.CRANES -> R.drawable.nengajo_back_cranes
        NengajoEdition.OBSERVATORY -> R.drawable.nengajo_back_observatory
        NengajoEdition.KINTSUGI -> R.drawable.nengajo_back_kintsugi
        NengajoEdition.ONSEN -> R.drawable.nengajo_back_onsen
        NengajoEdition.BAMBOO_MOON -> R.drawable.nengajo_back_bamboo_moon
        NengajoEdition.DARUMA_CRAFT -> R.drawable.nengajo_back_daruma_craft
        NengajoEdition.SHRINE_BELL -> R.drawable.nengajo_back_shrine_bell
        NengajoEdition.KOTATSU_CAT -> R.drawable.nengajo_back_kotatsu_cat
        NengajoEdition.PAPER_LANTERN -> R.drawable.nengajo_back_paper_lantern
        NengajoEdition.LIBRARY_SNOW -> R.drawable.nengajo_back_library_snow
        NengajoEdition.FUJI_DAWN -> R.drawable.nengajo_back_fuji_dawn
    }

/** Ambient aura used by "Чистый арт" (admire mode). */
enum class WinterNengajoAura {
    KINTSUGI,
    AURORA,
    LANTERNS,
    FROST_MIST,
    TEAHOUSE,
    SUNRISE,
}

val NengajoEdition.aura: WinterNengajoAura
    get() = when (this) {
        NengajoEdition.FUSHIMI -> WinterNengajoAura.LANTERNS
        NengajoEdition.HOKKAIDO -> WinterNengajoAura.FROST_MIST
        NengajoEdition.TEAHOUSE -> WinterNengajoAura.TEAHOUSE
        NengajoEdition.CRANES -> WinterNengajoAura.SUNRISE
        NengajoEdition.OBSERVATORY -> WinterNengajoAura.AURORA
        NengajoEdition.KINTSUGI -> WinterNengajoAura.KINTSUGI
        NengajoEdition.ONSEN -> WinterNengajoAura.FROST_MIST
        NengajoEdition.BAMBOO_MOON -> WinterNengajoAura.AURORA
        NengajoEdition.DARUMA_CRAFT -> WinterNengajoAura.KINTSUGI
        NengajoEdition.SHRINE_BELL -> WinterNengajoAura.LANTERNS
        NengajoEdition.KOTATSU_CAT -> WinterNengajoAura.TEAHOUSE
        NengajoEdition.PAPER_LANTERN -> WinterNengajoAura.LANTERNS
        NengajoEdition.LIBRARY_SNOW -> WinterNengajoAura.TEAHOUSE
        NengajoEdition.FUJI_DAWN -> WinterNengajoAura.SUNRISE
    }

fun editionName(edition: NengajoEdition, isRussian: Boolean = isWinterRussianDefaultLocale()): String =
    when (edition) {
        NengajoEdition.FUSHIMI -> resolveWinterMoko(AYMR.strings.winter_ed_name_fushimi)
        NengajoEdition.HOKKAIDO -> resolveWinterMoko(AYMR.strings.winter_ed_name_hokkaido)
        NengajoEdition.TEAHOUSE -> resolveWinterMoko(AYMR.strings.winter_ed_name_teahouse)
        NengajoEdition.CRANES -> resolveWinterMoko(AYMR.strings.winter_ed_name_cranes)
        NengajoEdition.OBSERVATORY -> resolveWinterMoko(AYMR.strings.winter_ed_name_observatory)
        NengajoEdition.KINTSUGI -> resolveWinterMoko(AYMR.strings.winter_ed_name_kintsugi)
        NengajoEdition.ONSEN -> resolveWinterMoko(AYMR.strings.winter_ed_name_onsen)
        NengajoEdition.BAMBOO_MOON -> resolveWinterMoko(AYMR.strings.winter_ed_name_bamboo_moon)
        NengajoEdition.DARUMA_CRAFT -> resolveWinterMoko(AYMR.strings.winter_ed_name_daruma_craft)
        NengajoEdition.SHRINE_BELL -> resolveWinterMoko(AYMR.strings.winter_ed_name_shrine_bell)
        NengajoEdition.KOTATSU_CAT -> resolveWinterMoko(AYMR.strings.winter_ed_name_kotatsu_cat)
        NengajoEdition.PAPER_LANTERN -> resolveWinterMoko(AYMR.strings.winter_ed_name_paper_lantern)
        NengajoEdition.LIBRARY_SNOW -> resolveWinterMoko(AYMR.strings.winter_ed_name_library_snow)
        NengajoEdition.FUJI_DAWN -> resolveWinterMoko(AYMR.strings.winter_ed_name_fuji_dawn)
    }

fun editionBadge(edition: NengajoEdition, isRussian: Boolean = isWinterRussianDefaultLocale()): String =
    when (edition) {
        NengajoEdition.FUSHIMI -> resolveWinterMoko(AYMR.strings.winter_ed_badge_fushimi)
        NengajoEdition.HOKKAIDO -> resolveWinterMoko(AYMR.strings.winter_ed_badge_hokkaido)
        NengajoEdition.TEAHOUSE -> resolveWinterMoko(AYMR.strings.winter_ed_badge_teahouse)
        NengajoEdition.CRANES -> resolveWinterMoko(AYMR.strings.winter_ed_badge_cranes)
        NengajoEdition.OBSERVATORY -> resolveWinterMoko(AYMR.strings.winter_ed_badge_observatory)
        NengajoEdition.KINTSUGI -> resolveWinterMoko(AYMR.strings.winter_ed_badge_kintsugi)
        NengajoEdition.ONSEN -> resolveWinterMoko(AYMR.strings.winter_ed_badge_onsen)
        NengajoEdition.BAMBOO_MOON -> resolveWinterMoko(AYMR.strings.winter_ed_badge_bamboo_moon)
        NengajoEdition.DARUMA_CRAFT -> resolveWinterMoko(AYMR.strings.winter_ed_badge_daruma_craft)
        NengajoEdition.SHRINE_BELL -> resolveWinterMoko(AYMR.strings.winter_ed_badge_shrine_bell)
        NengajoEdition.KOTATSU_CAT -> resolveWinterMoko(AYMR.strings.winter_ed_badge_kotatsu_cat)
        NengajoEdition.PAPER_LANTERN -> resolveWinterMoko(AYMR.strings.winter_ed_badge_paper_lantern)
        NengajoEdition.LIBRARY_SNOW -> resolveWinterMoko(AYMR.strings.winter_ed_badge_library_snow)
        NengajoEdition.FUJI_DAWN -> resolveWinterMoko(AYMR.strings.winter_ed_badge_fuji_dawn)
    }

fun admireSubtitle(edition: NengajoEdition, isRussian: Boolean = isWinterRussianDefaultLocale()): String =
    when (edition) {
        NengajoEdition.FUSHIMI -> resolveWinterMoko(AYMR.strings.winter_ed_admire_fushimi)
        NengajoEdition.HOKKAIDO -> resolveWinterMoko(AYMR.strings.winter_ed_admire_hokkaido)
        NengajoEdition.TEAHOUSE -> resolveWinterMoko(AYMR.strings.winter_ed_admire_teahouse)
        NengajoEdition.CRANES -> resolveWinterMoko(AYMR.strings.winter_ed_admire_cranes)
        NengajoEdition.OBSERVATORY -> resolveWinterMoko(AYMR.strings.winter_ed_admire_observatory)
        NengajoEdition.KINTSUGI -> resolveWinterMoko(AYMR.strings.winter_ed_admire_kintsugi)
        NengajoEdition.ONSEN -> resolveWinterMoko(AYMR.strings.winter_ed_admire_onsen)
        NengajoEdition.BAMBOO_MOON -> resolveWinterMoko(AYMR.strings.winter_ed_admire_bamboo_moon)
        NengajoEdition.DARUMA_CRAFT -> resolveWinterMoko(AYMR.strings.winter_ed_admire_daruma_craft)
        NengajoEdition.SHRINE_BELL -> resolveWinterMoko(AYMR.strings.winter_ed_admire_shrine_bell)
        NengajoEdition.KOTATSU_CAT -> resolveWinterMoko(AYMR.strings.winter_ed_admire_kotatsu_cat)
        NengajoEdition.PAPER_LANTERN -> resolveWinterMoko(AYMR.strings.winter_ed_admire_paper_lantern)
        NengajoEdition.LIBRARY_SNOW -> resolveWinterMoko(AYMR.strings.winter_ed_admire_library_snow)
        NengajoEdition.FUJI_DAWN -> resolveWinterMoko(AYMR.strings.winter_ed_admire_fuji_dawn)
    }

/** Display name, badge and admire-mode subtitle for each edition. */
val NengajoEdition.editionName: String
    get() = editionName(this)

val NengajoEdition.editionBadge: String
    get() = editionBadge(this)

val NengajoEdition.admireSubtitle: String
    get() = admireSubtitle(this)

/** Resolves the full palette for the current Aurora surface. */
@Composable
fun rememberWinterNengajoPalette(edition: NengajoEdition): WinterNengajoPalette {
    val colors = AuroraTheme.colors
    val isRussian = isWinterRussianLocale()
    return remember(
        edition,
        colors.isDark,
        colors.isEInk,
        colors.isAmoled,
        colors.eInkProfile,
        isRussian,
    ) {
        winterNengajoPalette(
            edition = edition,
            isLight = !colors.isDark,
            isEInk = colors.isEInk,
            isEInkColor = colors.eInkProfile == EInkProfile.COLOR,
            isAmoled = colors.isAmoled,
            isRussian = isRussian,
        )
    }
}

/**
 * Non-composable palette resolver (also used by the 1080x1350 PNG exporter and
 * the E-Ink print composition).
 */
fun winterNengajoPalette(
    edition: NengajoEdition,
    isLight: Boolean,
    isEInk: Boolean = false,
    isEInkColor: Boolean = false,
    isAmoled: Boolean = false,
    isRussian: Boolean = isWinterRussianDefaultLocale(),
): WinterNengajoPalette {
    val spec = winterEditionSpec(edition)
    val locName = editionName(edition, isRussian)
    val locBadge = editionBadge(edition, isRussian)
    val locAdmire = admireSubtitle(edition, isRussian)
    val dark = !isLight

    if (isEInk) {
        if (isEInkColor) {
            val lt = spec.light
            val ink = Color(0xFF141210)
            return WinterNengajoPalette(
                edition = edition,
                isEInk = true,
                isEInkColor = true,
                isLight = true,
                surface = Color(0xFFFAF7F2),
                surfaceRaised = Color(0xFFEFE9E0),
                title = ink,
                body = ink,
                muted = Color(0xFF38322E),
                accent = lt.accent,
                divider = Color(0xFFB8AEA4),
                border = Color(0xFF2B2420),
                frame = Color(0xFF2B2420),
                ctaSolid = lt.accent,
                ctaInk = Color.White,
                foilStops = lt.foil,
                foilText = lt.foilText,
                foilSheen = Color.White,
                hankoBg = lt.accent,
                hankoBorder = ink,
                hankoText = Color.White,
                auraAccent = lt.accent,
                relicRing = lt.accent,
                scrim = Color(0xFFFAF7F2),
                glare = Color.Transparent,
                editionName = locName,
                editionBadge = locBadge,
                admireSubtitle = locAdmire,
            )
        }
        val ink = if (dark) Color.White else Color.Black
        val paper = if (dark) Color.Black else Color.White
        val onInk = if (dark) Color.Black else Color.White
        return WinterNengajoPalette(
            edition = edition,
            isEInk = true,
            isEInkColor = false,
            isLight = !dark,
            surface = paper,
            surfaceRaised = paper,
            title = ink,
            body = ink,
            muted = ink,
            accent = ink,
            divider = ink,
            border = ink,
            frame = ink,
            ctaSolid = ink,
            ctaInk = onInk,
            foilStops = listOf(ink, ink, ink),
            foilText = ink,
            foilSheen = ink,
            hankoBg = ink,
            hankoBorder = ink,
            hankoText = onInk,
            auraAccent = ink,
            relicRing = ink,
            scrim = paper,
            glare = Color.Transparent,
            editionName = locName,
            editionBadge = locBadge,
            admireSubtitle = locAdmire,
        )
    }

    val mode = if (dark) spec.dark else spec.light
    val surface = if (dark && isAmoled) spec.amoledBg else mode.bg
    val scrim = if (dark && isAmoled) spec.amoledBg else mode.bg
    return WinterNengajoPalette(
        edition = edition,
        isEInk = false,
        isEInkColor = false,
        isLight = !dark,
        surface = surface,
        surfaceRaised = lerp(surface, mode.text, if (dark) 0.08f else 0.045f),
        title = mode.text,
        body = mode.text,
        muted = mode.muted,
        accent = mode.accent,
        divider = mode.divider,
        border = mode.border,
        frame = mode.frame,
        ctaSolid = mode.ctaSolid,
        ctaInk = mode.ctaInk,
        foilStops = mode.foil,
        foilText = mode.foilText,
        foilSheen = mode.foilSheen,
        hankoBg = mode.hankoBg,
        hankoBorder = mode.hankoBorder,
        hankoText = mode.hankoText,
        auraAccent = mode.aura,
        relicRing = mode.relicRing,
        scrim = scrim,
        glare = mode.glare,
        editionName = locName,
        editionBadge = locBadge,
        admireSubtitle = locAdmire,
    )
}

private class WinterModeTokens(
    val bg: Color,
    val text: Color,
    val muted: Color,
    val accent: Color,
    val border: Color,
    val frame: Color,
    val divider: Color,
    val ctaSolid: Color,
    val ctaInk: Color,
    val foil: List<Color>,
    val foilText: Color,
    val foilSheen: Color,
    val hankoBg: Color,
    val hankoBorder: Color,
    val hankoText: Color,
    val aura: Color,
    val relicRing: Color,
    val glare: Color,
)

private class WinterEditionSpec(
    val name: String,
    val badge: String,
    val admire: String,
    val amoledBg: Color,
    val dark: WinterModeTokens,
    val light: WinterModeTokens,
)

private fun winterEditionSpec(edition: NengajoEdition): WinterEditionSpec = when (edition) {
    NengajoEdition.FUSHIMI -> WinterEditionSpec(
        name = resolveWinterMoko(AYMR.strings.winter_ed_name_fushimi),
        badge = resolveWinterMoko(AYMR.strings.winter_ed_badge_fushimi),
        admire = resolveWinterMoko(AYMR.strings.winter_ed_admire_fushimi),
        amoledBg = Color(0xFF060304),
        dark = WinterModeTokens(
            bg = Color(0xFF160D0F),
            text = Color(0xFFF6EFE6),
            muted = Color(0xFFC9BEB2),
            accent = Color(0xFFF0CE8C),
            border = Color(0x3DE2BC76),
            frame = Color(0x33E2BC76),
            divider = Color(0x29FFF4E2),
            ctaSolid = Color(0xFFF4E6CF),
            ctaInk = Color(0xFF1D110C),
            foil = listOf(Color(0xFF351B20), Color(0xFF542B30), Color(0xFF231115)),
            foilText = Color(0xFFFCE8CC),
            foilSheen = Color(0xFFFFE7B8),
            hankoBg = Color(0xFFB6202E),
            hankoBorder = Color(0xFFFFC0C6),
            hankoText = Color(0xFFFFF3E4),
            aura = Color(0xFFFFC672),
            relicRing = Color(0xFFF0CE8C),
            glare = Color(0xFFFFE0AA),
        ),
        light = WinterModeTokens(
            bg = Color(0xFFF4E6D2),
            text = Color(0xFF241812),
            muted = Color(0xFF5B4D45),
            accent = Color(0xFF8B2335),
            border = Color(0x5C9A6F26),
            frame = Color(0x429A6F26),
            divider = Color(0x29172214),
            ctaSolid = Color(0xFF281517),
            ctaInk = Color(0xFFFFF9F2),
            foil = listOf(Color(0xFFF3E2D8), Color(0xFFFFF5EE), Color(0xFFE7CEC2)),
            foilText = Color(0xFF5D242C),
            foilSheen = Color.White,
            hankoBg = Color(0xFFB6202E),
            hankoBorder = Color(0xFFFFC0C6),
            hankoText = Color(0xFFFFF3E4),
            aura = Color(0xFFFFB76B),
            relicRing = Color(0xFF8B2335),
            glare = Color(0x70FFFFFF),
        ),
    )

    NengajoEdition.HOKKAIDO -> WinterEditionSpec(
        name = resolveWinterMoko(AYMR.strings.winter_ed_name_hokkaido),
        badge = resolveWinterMoko(AYMR.strings.winter_ed_badge_hokkaido),
        admire = resolveWinterMoko(AYMR.strings.winter_ed_admire_hokkaido),
        amoledBg = Color(0xFF03060B),
        dark = WinterModeTokens(
            bg = Color(0xFF0C1320),
            text = Color(0xFFEFF5FC),
            muted = Color(0xFFB9C7D9),
            accent = Color(0xFFBDDDFB),
            border = Color(0x3DA4D2F6),
            frame = Color(0x33A4D2F6),
            divider = Color(0x29E4F0FF),
            ctaSolid = Color(0xFFE4F0FB),
            ctaInk = Color(0xFF0A1626),
            foil = listOf(Color(0xFF18283E), Color(0xFF2A4364), Color(0xFF111C2D)),
            foilText = Color(0xFFE2F1FF),
            foilSheen = Color(0xFFE8F4FF),
            hankoBg = Color(0xFF204E88),
            hankoBorder = Color(0xFFB6DEFF),
            hankoText = Color(0xFFF4FAFF),
            aura = Color(0xFFC4E6FF),
            relicRing = Color(0xFFBDDDFB),
            glare = Color(0xFFC4E6FF),
        ),
        light = WinterModeTokens(
            bg = Color(0xFFE4EEF8),
            text = Color(0xFF102032),
            muted = Color(0xFF4A5B70),
            accent = Color(0xFF1E528E),
            border = Color(0x572A5C94),
            frame = Color(0x382A5C94),
            divider = Color(0x29142032),
            ctaSolid = Color(0xFF122640),
            ctaInk = Color(0xFFFFF9F2),
            foil = listOf(Color(0xFFDFEBF7), Color(0xFFF4F9FE), Color(0xFFCFE0F2)),
            foilText = Color(0xFF173A64),
            foilSheen = Color.White,
            hankoBg = Color(0xFF204E88),
            hankoBorder = Color(0xFFB6DEFF),
            hankoText = Color(0xFFF4FAFF),
            aura = Color(0xFFAEDBFF),
            relicRing = Color(0xFF1E528E),
            glare = Color(0x70FFFFFF),
        ),
    )

    NengajoEdition.TEAHOUSE -> WinterEditionSpec(
        name = resolveWinterMoko(AYMR.strings.winter_ed_name_teahouse),
        badge = resolveWinterMoko(AYMR.strings.winter_ed_badge_teahouse),
        admire = resolveWinterMoko(AYMR.strings.winter_ed_admire_teahouse),
        amoledBg = Color(0xFF030705),
        dark = WinterModeTokens(
            bg = Color(0xFF0B1612),
            text = Color(0xFFEEF5F0),
            muted = Color(0xFFB7C6BC),
            accent = Color(0xFFE5C68A),
            border = Color(0x3D8AC6A6),
            frame = Color(0x33D8B572),
            divider = Color(0x29EEF5F0),
            ctaSolid = Color(0xFFECE6D6),
            ctaInk = Color(0xFF0F1A14),
            foil = listOf(Color(0xFF162B23), Color(0xFF244537), Color(0xFF0F1F19)),
            foilText = Color(0xFFE6F2DC),
            foilSheen = Color(0xFFEFF8EE),
            hankoBg = Color(0xFF226248),
            hankoBorder = Color(0xFFB2E2C2),
            hankoText = Color(0xFFF1FAF4),
            aura = Color(0xFFFFD08A),
            relicRing = Color(0xFFE5C68A),
            glare = Color(0xFFC4F0D4),
        ),
        light = WinterModeTokens(
            bg = Color(0xFFE4ECE2),
            text = Color(0xFF16241C),
            muted = Color(0xFF536357),
            accent = Color(0xFF275942),
            border = Color(0x572E6248),
            frame = Color(0x3D9A6F26),
            divider = Color(0x2916221C),
            ctaSolid = Color(0xFF172C22),
            ctaInk = Color(0xFFFFF9F2),
            foil = listOf(Color(0xFFDDECE3), Color(0xFFF3FAF5), Color(0xFFCCE0D4)),
            foilText = Color(0xFF1D4936),
            foilSheen = Color.White,
            hankoBg = Color(0xFF226248),
            hankoBorder = Color(0xFFB2E2C2),
            hankoText = Color(0xFFF1FAF4),
            aura = Color(0xFFFFC981),
            relicRing = Color(0xFF275942),
            glare = Color(0x70FFFFFF),
        ),
    )

    NengajoEdition.CRANES -> WinterEditionSpec(
        name = resolveWinterMoko(AYMR.strings.winter_ed_name_cranes),
        badge = resolveWinterMoko(AYMR.strings.winter_ed_badge_cranes),
        admire = resolveWinterMoko(AYMR.strings.winter_ed_admire_cranes),
        amoledBg = Color(0xFF070405),
        dark = WinterModeTokens(
            bg = Color(0xFF1A1015),
            text = Color(0xFFFBF2ED),
            muted = Color(0xFFCDBCB8),
            accent = Color(0xFFF6C9AA),
            border = Color(0x3DF2BC9E),
            frame = Color(0x33F2BC9E),
            divider = Color(0x29FFF4EE),
            ctaSolid = Color(0xFFF8EAE2),
            ctaInk = Color(0xFF221116),
            foil = listOf(Color(0xFF361E26), Color(0xFF512D37), Color(0xFF241319)),
            foilText = Color(0xFFFFE8DC),
            foilSheen = Color(0xFFFFECDD),
            hankoBg = Color(0xFFB83A46),
            hankoBorder = Color(0xFFFFC6CA),
            hankoText = Color(0xFFFFF5EF),
            aura = Color(0xFFFFD8BC),
            relicRing = Color(0xFFF6C9AA),
            glare = Color(0xFFFFD8BC),
        ),
        light = WinterModeTokens(
            bg = Color(0xFFF7E4DC),
            text = Color(0xFF2B1618),
            muted = Color(0xFF6A514F),
            accent = Color(0xFF9E3240),
            border = Color(0x57A64852),
            frame = Color(0x3DA64852),
            divider = Color(0x291E1417),
            ctaSolid = Color(0xFF2E161B),
            ctaInk = Color(0xFFFFF9F2),
            foil = listOf(Color(0xFFF7E3DA), Color(0xFFFFF6F1), Color(0xFFEED3C7)),
            foilText = Color(0xFF7A2A34),
            foilSheen = Color.White,
            hankoBg = Color(0xFFB83A46),
            hankoBorder = Color(0xFFFFC6CA),
            hankoText = Color(0xFFFFF5EF),
            aura = Color(0xFFFFCDAC),
            relicRing = Color(0xFF9E3240),
            glare = Color(0x70FFFFFF),
        ),
    )

    NengajoEdition.OBSERVATORY -> WinterEditionSpec(
        name = resolveWinterMoko(AYMR.strings.winter_ed_name_observatory),
        badge = resolveWinterMoko(AYMR.strings.winter_ed_badge_observatory),
        admire = resolveWinterMoko(AYMR.strings.winter_ed_admire_observatory),
        amoledBg = Color(0xFF04040A),
        dark = WinterModeTokens(
            bg = Color(0xFF101024),
            text = Color(0xFFF2F0FD),
            muted = Color(0xFFB8B6D4),
            accent = Color(0xFFACEEEB),
            border = Color(0x4780E2E4),
            frame = Color(0x38AE9CF8),
            divider = Color(0x29E6E2F8),
            ctaSolid = Color(0xFFE8F6F8),
            ctaInk = Color(0xFF0C1026),
            foil = listOf(Color(0xFF1A1C3C), Color(0xFF29305C), Color(0xFF12132A)),
            foilText = Color(0xFFDCF9FA),
            foilSheen = Color(0xFFD8FFFF),
            hankoBg = Color(0xFF423692),
            hankoBorder = Color(0xFFA4EEF0),
            hankoText = Color(0xFFF2F7FF),
            aura = Color(0xFF8AF6EE),
            relicRing = Color(0xFFACEEEB),
            glare = Color(0xFF9AECF0),
        ),
        light = WinterModeTokens(
            bg = Color(0xFFE6E2F6),
            text = Color(0xFF16142C),
            muted = Color(0xFF565073),
            accent = Color(0xFF3D2E8C),
            border = Color(0x57483698),
            frame = Color(0x42227680),
            divider = Color(0x2916142C),
            ctaSolid = Color(0xFF19173B),
            ctaInk = Color(0xFFFFF9F2),
            foil = listOf(Color(0xFFE4E2F8), Color(0xFFF6F5FE), Color(0xFFD6D4F0)),
            foilText = Color(0xFF2E2672),
            foilSheen = Color.White,
            hankoBg = Color(0xFF423692),
            hankoBorder = Color(0xFFA4EEF0),
            hankoText = Color(0xFFF2F7FF),
            aura = Color(0xFF9AE3FF),
            relicRing = Color(0xFF3D2E8C),
            glare = Color(0x70FFFFFF),
        ),
    )
    NengajoEdition.KINTSUGI -> WinterEditionSpec(
        name = resolveWinterMoko(AYMR.strings.winter_ed_name_kintsugi),
        badge = resolveWinterMoko(AYMR.strings.winter_ed_badge_kintsugi),
        admire = resolveWinterMoko(AYMR.strings.winter_ed_admire_kintsugi),
        amoledBg = Color(0xFF030202),
        dark = WinterModeTokens(
            bg = Color(0xFF100D0B),
            text = Color(0xFFFBF3E6),
            muted = Color(0xFFCFC0AA),
            accent = Color(0xFFF6D282),
            border = Color(0x5CF4CE7A),
            frame = Color(0x42F4CE7A),
            divider = Color(0x29FFF4E2),
            ctaSolid = Color(0xFFF2D28B),
            ctaInk = Color(0xFF1A1106),
            foil = listOf(Color(0xFF1F1912), Color(0xFF3B2D18), Color(0xFF14100B)),
            foilText = Color(0xFFFBE8BC),
            foilSheen = Color(0xFFFFE9B5),
            hankoBg = Color(0xFFB21A2A),
            hankoBorder = Color(0xFFF8DA90),
            hankoText = Color(0xFFFFF6E4),
            aura = Color(0xFFFFE092),
            relicRing = Color(0xFFF6D282),
            glare = Color(0xFFFFE092),
        ),
        light = WinterModeTokens(
            bg = Color(0xFFF4EAD4),
            text = Color(0xFF20160E),
            muted = Color(0xFF665542),
            accent = Color(0xFF946214),
            border = Color(0x7AA4741C),
            frame = Color(0x52A4741C),
            divider = Color(0x291E160E),
            ctaSolid = Color(0xFF22170D),
            ctaInk = Color(0xFFFFF9F2),
            foil = listOf(Color(0xFFEFE1BE), Color(0xFFFFF7E4), Color(0xFFE4CC96)),
            foilText = Color(0xFF7A500C),
            foilSheen = Color.White,
            hankoBg = Color(0xFFB21A2A),
            hankoBorder = Color(0xFFF8DA90),
            hankoText = Color(0xFFFFF6E4),
            aura = Color(0xFFFFD987),
            relicRing = Color(0xFF946214),
            glare = Color(0x70FFFFFF),
        ),
    )
    NengajoEdition.ONSEN -> WinterEditionSpec(
        name = resolveWinterMoko(AYMR.strings.winter_ed_name_onsen),
        badge = resolveWinterMoko(AYMR.strings.winter_ed_badge_onsen),
        admire = resolveWinterMoko(AYMR.strings.winter_ed_admire_onsen),
        amoledBg = Color(0xFF03070A),
        dark = WinterModeTokens(
            bg = Color(0xFF0E1820),
            text = Color(0xFFEFF6FA),
            muted = Color(0xFFAEC3CF),
            accent = Color(0xFFE8BA76),
            border = Color(0x47E8BA76),
            frame = Color(0x389ED0E6),
            divider = Color(0x29DCECF5),
            ctaSolid = Color(0xFFE9F3F8),
            ctaInk = Color(0xFF0D171F),
            foil = listOf(Color(0xFF192834), Color(0xFF2B4354), Color(0xFF111D26)),
            foilText = Color(0xFFF3E2C4),
            foilSheen = Color(0xFFEBF6FC),
            hankoBg = Color(0xFF2F6B84),
            hankoBorder = Color(0xFFE8BA76),
            hankoText = Color(0xFFF4FAFD),
            aura = Color(0xFFA7DCF0),
            relicRing = Color(0xFF9ED0E6),
            glare = Color(0xFFB7E4F5),
        ),
        light = WinterModeTokens(
            bg = Color(0xFFE8F0F4),
            text = Color(0xFF13222C),
            muted = Color(0xFF4F6472),
            accent = Color(0xFF255B73),
            border = Color(0x52255B73),
            frame = Color(0x3D255B73),
            divider = Color(0x2913222C),
            ctaSolid = Color(0xFF152936),
            ctaInk = Color(0xFFFFFBF4),
            foil = listOf(Color(0xFFDCE8EE), Color(0xFFF5FAFC), Color(0xFFCDE0EA)),
            foilText = Color(0xFF1F4E63),
            foilSheen = Color.White,
            hankoBg = Color(0xFF2F6B84),
            hankoBorder = Color(0xFFE8BA76),
            hankoText = Color(0xFFF4FAFD),
            aura = Color(0xFF9FD2E8),
            relicRing = Color(0xFF255B73),
            glare = Color(0x70FFFFFF),
        ),
    )
    NengajoEdition.BAMBOO_MOON -> WinterEditionSpec(
        name = resolveWinterMoko(AYMR.strings.winter_ed_name_bamboo_moon),
        badge = resolveWinterMoko(AYMR.strings.winter_ed_badge_bamboo_moon),
        admire = resolveWinterMoko(AYMR.strings.winter_ed_admire_bamboo_moon),
        amoledBg = Color(0xFF030806),
        dark = WinterModeTokens(
            bg = Color(0xFF0D1B17),
            text = Color(0xFFEEF7F3),
            muted = Color(0xFFA9C5BA),
            accent = Color(0xFF9CE2C8),
            border = Color(0x479CE2C8),
            frame = Color(0x38D5EFE6),
            divider = Color(0x29DEF2EA),
            ctaSolid = Color(0xFFE4F6EE),
            ctaInk = Color(0xFF0C1A15),
            foil = listOf(Color(0xFF162C25), Color(0xFF26493E), Color(0xFF10211B)),
            foilText = Color(0xFFD4F5E8),
            foilSheen = Color(0xFFE4FFF4),
            hankoBg = Color(0xFF256E59),
            hankoBorder = Color(0xFFB5F0DB),
            hankoText = Color(0xFFF2FCF8),
            aura = Color(0xFF9BE6CC),
            relicRing = Color(0xFF9CE2C8),
            glare = Color(0xFFB4F0DB),
        ),
        light = WinterModeTokens(
            bg = Color(0xFFE4F0EB),
            text = Color(0xFF10241D),
            muted = Color(0xFF4A665C),
            accent = Color(0xFF1F634F),
            border = Color(0x521F634F),
            frame = Color(0x3D1F634F),
            divider = Color(0x2910241D),
            ctaSolid = Color(0xFF122C23),
            ctaInk = Color(0xFFF7FCFA),
            foil = listOf(Color(0xFFD8EBE3), Color(0xFFF2FAF6), Color(0xFFC8E0D6)),
            foilText = Color(0xFF1A5442),
            foilSheen = Color.White,
            hankoBg = Color(0xFF256E59),
            hankoBorder = Color(0xFFB5F0DB),
            hankoText = Color(0xFFF2FCF8),
            aura = Color(0xFF97E0C6),
            relicRing = Color(0xFF1F634F),
            glare = Color(0x70FFFFFF),
        ),
    )
    NengajoEdition.DARUMA_CRAFT -> WinterEditionSpec(
        name = resolveWinterMoko(AYMR.strings.winter_ed_name_daruma_craft),
        badge = resolveWinterMoko(AYMR.strings.winter_ed_badge_daruma_craft),
        admire = resolveWinterMoko(AYMR.strings.winter_ed_admire_daruma_craft),
        amoledBg = Color(0xFF060202),
        dark = WinterModeTokens(
            bg = Color(0xFF1C0C0E),
            text = Color(0xFFFDF2EE),
            muted = Color(0xFFD4B2AD),
            accent = Color(0xFFF0C676),
            border = Color(0x52E25A5A),
            frame = Color(0x3CF0C676),
            divider = Color(0x29FFEBE6),
            ctaSolid = Color(0xFFF7DCD4),
            ctaInk = Color(0xFF280D0F),
            foil = listOf(Color(0xFF331518), Color(0xFF512126), Color(0xFF220E10)),
            foilText = Color(0xFFFFE5B8),
            foilSheen = Color(0xFFFFF0D4),
            hankoBg = Color(0xFFB9252B),
            hankoBorder = Color(0xFFF2CD84),
            hankoText = Color(0xFFFFF5EE),
            aura = Color(0xFFF27D72),
            relicRing = Color(0xFFE85C5C),
            glare = Color(0xFFFFC9B8),
        ),
        light = WinterModeTokens(
            bg = Color(0xFFF8E7E3),
            text = Color(0xFF2B1113),
            muted = Color(0xFF6B4847),
            accent = Color(0xFFA62229),
            border = Color(0x57A62229),
            frame = Color(0x42A87924),
            divider = Color(0x292B1113),
            ctaSolid = Color(0xFF2F1215),
            ctaInk = Color(0xFFFFF7F4),
            foil = listOf(Color(0xFFF3DDD6), Color(0xFFFFF4F0), Color(0xFFE6C8BE)),
            foilText = Color(0xFF8C1C22),
            foilSheen = Color.White,
            hankoBg = Color(0xFFB9252B),
            hankoBorder = Color(0xFFF2CD84),
            hankoText = Color(0xFFFFF5EE),
            aura = Color(0xFFF09A8E),
            relicRing = Color(0xFFA62229),
            glare = Color(0x70FFFFFF),
        ),
    )
    NengajoEdition.SHRINE_BELL -> WinterEditionSpec(
        name = resolveWinterMoko(AYMR.strings.winter_ed_name_shrine_bell),
        badge = resolveWinterMoko(AYMR.strings.winter_ed_badge_shrine_bell),
        admire = resolveWinterMoko(AYMR.strings.winter_ed_admire_shrine_bell),
        amoledBg = Color(0xFF040409),
        dark = WinterModeTokens(
            bg = Color(0xFF101220),
            text = Color(0xFFF5F0E4),
            muted = Color(0xFFC2B79E),
            accent = Color(0xFFE2B466),
            border = Color(0x4FE2B466),
            frame = Color(0x3C9AAAD4),
            divider = Color(0x29EFE6D2),
            ctaSolid = Color(0xFFEED29B),
            ctaInk = Color(0xFF1A140B),
            foil = listOf(Color(0xFF1F2032), Color(0xFF36324A), Color(0xFF151624)),
            foilText = Color(0xFFF6DEB0),
            foilSheen = Color(0xFFFFEBC2),
            hankoBg = Color(0xFF8C6226),
            hankoBorder = Color(0xFFF2D08E),
            hankoText = Color(0xFFFFF7E8),
            aura = Color(0xFFE8BC70),
            relicRing = Color(0xFFE2B466),
            glare = Color(0xFFF0CE8C),
        ),
        light = WinterModeTokens(
            bg = Color(0xFFECEAEF),
            text = Color(0xFF191A28),
            muted = Color(0xFF555466),
            accent = Color(0xFF7D541B),
            border = Color(0x527D541B),
            frame = Color(0x3D49567A),
            divider = Color(0x29191A28),
            ctaSolid = Color(0xFF1B1D2E),
            ctaInk = Color(0xFFFFFBF2),
            foil = listOf(Color(0xFFE4E0D8), Color(0xFFF8F4EC), Color(0xFFD6CEC0)),
            foilText = Color(0xFF694514),
            foilSheen = Color.White,
            hankoBg = Color(0xFF8C6226),
            hankoBorder = Color(0xFFF2D08E),
            hankoText = Color(0xFFFFF7E8),
            aura = Color(0xFFD6B274),
            relicRing = Color(0xFF7D541B),
            glare = Color(0x70FFFFFF),
        ),
    )
    NengajoEdition.KOTATSU_CAT -> WinterEditionSpec(
        name = resolveWinterMoko(AYMR.strings.winter_ed_name_kotatsu_cat),
        badge = resolveWinterMoko(AYMR.strings.winter_ed_badge_kotatsu_cat),
        admire = resolveWinterMoko(AYMR.strings.winter_ed_admire_kotatsu_cat),
        amoledBg = Color(0xFF060402),
        dark = WinterModeTokens(
            bg = Color(0xFF1D140E),
            text = Color(0xFFFBF2E8),
            muted = Color(0xFFCDB9A6),
            accent = Color(0xFFF4A856),
            border = Color(0x52F4A856),
            frame = Color(0x3CE0C49A),
            divider = Color(0x29FFEEDD),
            ctaSolid = Color(0xFFF7D4A6),
            ctaInk = Color(0xFF241508),
            foil = listOf(Color(0xFF332217), Color(0xFF4F3420), Color(0xFF22160E)),
            foilText = Color(0xFFFFE4BC),
            foilSheen = Color(0xFFFFF0D6),
            hankoBg = Color(0xFFC46824),
            hankoBorder = Color(0xFFFFD8A6),
            hankoText = Color(0xFFFFF6EB),
            aura = Color(0xFFF7B86C),
            relicRing = Color(0xFFF4A856),
            glare = Color(0xFFFFD69C),
        ),
        light = WinterModeTokens(
            bg = Color(0xFFF9EFE3),
            text = Color(0xFF2A1B10),
            muted = Color(0xFF6B5443),
            accent = Color(0xFFB35618),
            border = Color(0x57B35618),
            frame = Color(0x3D9E6C36),
            divider = Color(0x292A1B10),
            ctaSolid = Color(0xFF2E1C10),
            ctaInk = Color(0xFFFFFAF2),
            foil = listOf(Color(0xFFF5E3CC), Color(0xFFFFF6EB), Color(0xFFE8CDA8)),
            foilText = Color(0xFF8E4312),
            foilSheen = Color.White,
            hankoBg = Color(0xFFC46824),
            hankoBorder = Color(0xFFFFD8A6),
            hankoText = Color(0xFFFFF6EB),
            aura = Color(0xFFF0B46C),
            relicRing = Color(0xFFB35618),
            glare = Color(0x70FFFFFF),
        ),
    )
    NengajoEdition.PAPER_LANTERN -> WinterEditionSpec(
        name = resolveWinterMoko(AYMR.strings.winter_ed_name_paper_lantern),
        badge = resolveWinterMoko(AYMR.strings.winter_ed_badge_paper_lantern),
        admire = resolveWinterMoko(AYMR.strings.winter_ed_admire_paper_lantern),
        amoledBg = Color(0xFF03050B),
        dark = WinterModeTokens(
            bg = Color(0xFF0C1429),
            text = Color(0xFFF4F1E8),
            muted = Color(0xFFB0BBD2),
            accent = Color(0xFFF6C66A),
            border = Color(0x52F6C66A),
            frame = Color(0x3C7EA4E6),
            divider = Color(0x29E8ECF8),
            ctaSolid = Color(0xFFF6D996),
            ctaInk = Color(0xFF14182B),
            foil = listOf(Color(0xFF172244), Color(0xFF28396A), Color(0xFF101830)),
            foilText = Color(0xFFFFEAC0),
            foilSheen = Color(0xFFFFF2D4),
            hankoBg = Color(0xFFB87822),
            hankoBorder = Color(0xFFFFDF9E),
            hankoText = Color(0xFFFFF8EC),
            aura = Color(0xFFFFD27C),
            relicRing = Color(0xFFF6C66A),
            glare = Color(0xFFFFDF9E),
        ),
        light = WinterModeTokens(
            bg = Color(0xFFE7ECF6),
            text = Color(0xFF141B30),
            muted = Color(0xFF4F5972),
            accent = Color(0xFF9C6614),
            border = Color(0x529C6614),
            frame = Color(0x3D466094),
            divider = Color(0x29141B30),
            ctaSolid = Color(0xFF161E38),
            ctaInk = Color(0xFFFFFBF2),
            foil = listOf(Color(0xFFDDE3F2), Color(0xFFF4F6FC), Color(0xFFCFD8EB)),
            foilText = Color(0xFF7D500E),
            foilSheen = Color.White,
            hankoBg = Color(0xFFB87822),
            hankoBorder = Color(0xFFFFDF9E),
            hankoText = Color(0xFFFFF8EC),
            aura = Color(0xFFF0C676),
            relicRing = Color(0xFF9C6614),
            glare = Color(0x70FFFFFF),
        ),
    )
    NengajoEdition.LIBRARY_SNOW -> WinterEditionSpec(
        name = resolveWinterMoko(AYMR.strings.winter_ed_name_library_snow),
        badge = resolveWinterMoko(AYMR.strings.winter_ed_badge_library_snow),
        admire = resolveWinterMoko(AYMR.strings.winter_ed_admire_library_snow),
        amoledBg = Color(0xFF050403),
        dark = WinterModeTokens(
            bg = Color(0xFF17120F),
            text = Color(0xFFF5EEE4),
            muted = Color(0xFFC2B5A8),
            accent = Color(0xFFDDB67E),
            border = Color(0x4FDDB67E),
            frame = Color(0x389E8268),
            divider = Color(0x29F2E8DA),
            ctaSolid = Color(0xFFEEDBC0),
            ctaInk = Color(0xFF1E1610),
            foil = listOf(Color(0xFF2B211A), Color(0xFF423228), Color(0xFF1C1510)),
            foilText = Color(0xFFF3DEC0),
            foilSheen = Color(0xFFFFEED6),
            hankoBg = Color(0xFF7D5232),
            hankoBorder = Color(0xFFE8C89B),
            hankoText = Color(0xFFFFF6EB),
            aura = Color(0xFFE4C08A),
            relicRing = Color(0xFFDDB67E),
            glare = Color(0xFFECD2A8),
        ),
        light = WinterModeTokens(
            bg = Color(0xFFF2ECE2),
            text = Color(0xFF241B15),
            muted = Color(0xFF63564B),
            accent = Color(0xFF7A4E2A),
            border = Color(0x527A4E2A),
            frame = Color(0x3D7A5C44),
            divider = Color(0x29241B15),
            ctaSolid = Color(0xFF261C15),
            ctaInk = Color(0xFFFFFBF4),
            foil = listOf(Color(0xFFEAE0D2), Color(0xFFFAF6F0), Color(0xFFDDD0BE)),
            foilText = Color(0xFF633E20),
            foilSheen = Color.White,
            hankoBg = Color(0xFF7D5232),
            hankoBorder = Color(0xFFE8C89B),
            hankoText = Color(0xFFFFF6EB),
            aura = Color(0xFFD6B484),
            relicRing = Color(0xFF7A4E2A),
            glare = Color(0x70FFFFFF),
        ),
    )
    NengajoEdition.FUJI_DAWN -> WinterEditionSpec(
        name = resolveWinterMoko(AYMR.strings.winter_ed_name_fuji_dawn),
        badge = resolveWinterMoko(AYMR.strings.winter_ed_badge_fuji_dawn),
        admire = resolveWinterMoko(AYMR.strings.winter_ed_admire_fuji_dawn),
        amoledBg = Color(0xFF060306),
        dark = WinterModeTokens(
            bg = Color(0xFF1A101B),
            text = Color(0xFFFDF0EA),
            muted = Color(0xFFD2B4BC),
            accent = Color(0xFFF6A888),
            border = Color(0x54F6A888),
            frame = Color(0x40F4CF86),
            divider = Color(0x29FFEBE4),
            ctaSolid = Color(0xFFF8D6BF),
            ctaInk = Color(0xFF241118),
            foil = listOf(Color(0xFF331C2B), Color(0xFF522D3D), Color(0xFF22121D)),
            foilText = Color(0xFFFFE2CE),
            foilSheen = Color(0xFFFFEFE0),
            hankoBg = Color(0xFFC2434A),
            hankoBorder = Color(0xFFFFD8A8),
            hankoText = Color(0xFFFFF6F0),
            aura = Color(0xFFFFC69E),
            relicRing = Color(0xFFF6A888),
            glare = Color(0xFFFFCEAA),
        ),
        light = WinterModeTokens(
            bg = Color(0xFFF8E7E1),
            text = Color(0xFF2A141D),
            muted = Color(0xFF6B4C56),
            accent = Color(0xFFA8343C),
            border = Color(0x57A8343C),
            frame = Color(0x42A86E2E),
            divider = Color(0x292A141D),
            ctaSolid = Color(0xFF2E1520),
            ctaInk = Color(0xFFFFF8F2),
            foil = listOf(Color(0xFFF4DDD4), Color(0xFFFFF4EF), Color(0xFFEAC8BC)),
            foilText = Color(0xFF8C2A32),
            foilSheen = Color.White,
            hankoBg = Color(0xFFC2434A),
            hankoBorder = Color(0xFFFFD8A8),
            hankoText = Color(0xFFFFF6F0),
            aura = Color(0xFFFFC298),
            relicRing = Color(0xFFA8343C),
            glare = Color(0x70FFFFFF),
        ),
    )
}

// ---------------------------------------------------------------------------
// Copy, 22 fortunes, rarity labels, friend wishes and pluralization helpers.
// All of it is deliberately non-composable so the PNG exporter shares the exact
// same words as the collectible dialog.
// ---------------------------------------------------------------------------

/** Plural forms used by the 3-stat strip and the PNG print. */
@Immutable
data class WinterStatLabels(
    val titles: String,
    val chapters: String,
    val streak: String,
)

/** Russian plural selector; mirrors Intl.PluralRules('ru') used by the prototype. */
fun winterPluralRu(count: Int, one: String, few: String, many: String): String {
    val n = kotlin.math.abs(count)
    val mod10 = n % 10
    val mod100 = n % 100
    return when {
        mod10 == 1 && mod100 != 11 -> one
        mod10 in 2..4 && mod100 !in 12..14 -> few
        else -> many
    }
}

fun winterStatLabels(
    stats: WinterReaderStats,
    isRussian: Boolean = isWinterRussianDefaultLocale(),
): WinterStatLabels = WinterStatLabels(
    titles = winterPluralRu(
        stats.titlesCount,
        resolveWinterMoko(AYMR.strings.winter_pal_title_one),
        resolveWinterMoko(AYMR.strings.winter_pal_title_few),
        resolveWinterMoko(AYMR.strings.winter_pal_title_many),
    ),
    chapters = winterPluralRu(
        stats.chaptersAndEpisodes,
        resolveWinterMoko(AYMR.strings.winter_pal_ch_one),
        resolveWinterMoko(AYMR.strings.winter_pal_ch_few),
        resolveWinterMoko(AYMR.strings.winter_pal_ch_many),
    ),
    streak = winterPluralRu(
        stats.longestStreak,
        resolveWinterMoko(AYMR.strings.winter_pal_str_one),
        resolveWinterMoko(AYMR.strings.winter_pal_str_few),
        resolveWinterMoko(AYMR.strings.winter_pal_str_many),
    ),
)

/** Helper for one-off copy such as "До Нового года осталось 4 дня". */
fun winterPluralDaysRu(days: Int): String = winterPluralRu(
    days,
    resolveWinterMoko(AYMR.strings.winter_pal_day_one),
    resolveWinterMoko(AYMR.strings.winter_pal_day_few),
    resolveWinterMoko(AYMR.strings.winter_pal_day_many),
)

fun winterYearTitle(
    stats: WinterReaderStats,
    isRussian: Boolean = isWinterRussianDefaultLocale(),
): String = resolveWinterMoko(
    when {
        stats.chaptersAndEpisodes <= 0 -> AYMR.strings.winter_pal_yr_new
        stats.hasAllThreeMedia -> AYMR.strings.winter_pal_yr_three
        stats.titlesCount <= 0 -> AYMR.strings.winter_pal_yr_warm
        stats.titlesCount == 1 -> AYMR.strings.winter_pal_yr_one
        else -> AYMR.strings.winter_pal_yr_fav
    },
)

fun winterYearSubtitle(
    stats: WinterReaderStats,
    isRussian: Boolean = isWinterRussianDefaultLocale(),
): String {
    if (stats.chaptersAndEpisodes <= 0) {
        return resolveWinterMoko(AYMR.strings.winter_pal_sub_new)
    }
    val parts = buildList {
        stats.topTitle.takeIf { it.isNotBlank() }?.let {
            add(resolveWinterMoko(AYMR.strings.winter_pal_sub_top, it))
        }
        stats.peakHourLabel.takeIf { it.isNotBlank() }?.let {
            add(resolveWinterMoko(AYMR.strings.winter_pal_sub_peak, it))
        }
    }
    return if (parts.isEmpty()) {
        resolveWinterMoko(AYMR.strings.winter_pal_sub_empty)
    } else {
        parts.joinToString(" · ")
    }
}

fun winterYearKicker(year: Int, isRussian: Boolean = isWinterRussianDefaultLocale()): String =
    resolveWinterMoko(AYMR.strings.winter_pal_kicker, (year - 1).toString())

fun winterIssueLine(year: Int, isRussian: Boolean = isWinterRussianDefaultLocale()): String {
    val start = year - 1
    val end = (start + 1) % 100
    return resolveWinterMoko(AYMR.strings.winter_pal_issue, start.toString(), end.toString().padStart(2, '0'))
}

fun winterFooterLine(year: Int, isRussian: Boolean = isWinterRussianDefaultLocale()): String =
    "Tadami · ${winterIssueLine(year, isRussian)}"

fun winterNewYearGreeting(year: Int, isRussian: Boolean = isWinterRussianDefaultLocale()): String =
    resolveWinterMoko(AYMR.strings.winter_pal_greet, year.toString())

const val WINTER_ANTICIPATION_DAYS = 10

fun winterDaysUntilNewYear(date: java.time.LocalDate, year: Int): Int {
    val target = java.time.LocalDate.of(year, 1, 1)
    return java.time.temporal.ChronoUnit.DAYS.between(date, target).coerceAtLeast(0).toInt()
}

fun winterNewYearCountdownProgress(date: java.time.LocalDate, year: Int): Float {
    val remaining = winterDaysUntilNewYear(date, year).coerceIn(0, WINTER_ANTICIPATION_DAYS)
    return ((WINTER_ANTICIPATION_DAYS - remaining) / WINTER_ANTICIPATION_DAYS.toFloat()).coerceIn(0f, 1f)
}

/** Rarity labels (rank title with kanji, short pill, weight is in OmikujiRarity). */
fun omikujiRarityTitle(
    rarity: OmikujiRarity,
    isRussian: Boolean = isWinterRussianDefaultLocale(),
): String = resolveWinterMoko(
    when (rarity) {
        OmikujiRarity.SHOKICHI -> AYMR.strings.winter_rar_t_shokichi
        OmikujiRarity.KICHI -> AYMR.strings.winter_rar_t_kichi
        OmikujiRarity.CHUKICHI -> AYMR.strings.winter_rar_t_chukichi
        OmikujiRarity.DAIKICHI -> AYMR.strings.winter_rar_t_daikichi
        OmikujiRarity.DAIDAIKICHI -> AYMR.strings.winter_rar_t_daidaikichi
    },
)

fun omikujiRarityPill(
    rarity: OmikujiRarity,
    isRussian: Boolean = isWinterRussianDefaultLocale(),
): String = resolveWinterMoko(
    when (rarity) {
        OmikujiRarity.SHOKICHI -> AYMR.strings.winter_rar_p_shokichi
        OmikujiRarity.KICHI -> AYMR.strings.winter_rar_p_kichi
        OmikujiRarity.CHUKICHI -> AYMR.strings.winter_rar_p_chukichi
        OmikujiRarity.DAIKICHI -> AYMR.strings.winter_rar_p_daikichi
        OmikujiRarity.DAIDAIKICHI -> AYMR.strings.winter_rar_p_daidaikichi
    },
)

fun omikujiRarityKanji(rarity: OmikujiRarity): String = when (rarity) {
    OmikujiRarity.SHOKICHI -> "小吉"
    OmikujiRarity.KICHI -> "吉"
    OmikujiRarity.CHUKICHI -> "中吉"
    OmikujiRarity.DAIKICHI -> "大吉"
    OmikujiRarity.DAIDAIKICHI -> "大大吉"
}

/** Returns the fortune for a rarity and draw index, with years localised to [year]. */
fun omikujiFortune(
    rarity: OmikujiRarity,
    fortuneIndex: Int,
    year: Int,
    isRussian: Boolean = isWinterRussianDefaultLocale(),
): String = WinterCopyCatalog.localizeYears(
    resolveWinterMoko(WinterCopyCatalog.omikujiFortuneRes(rarity, fortuneIndex)),
    year,
)

fun winterFortuneCount(rarity: OmikujiRarity): Int =
    WinterCopyCatalog.omikujiFortunesFor(rarity).size

/** Four warm friend wishes used by the "Greet a friend" postcard mode. */
val winterFriendWishes: List<String>
    get() = WinterCopyCatalog.greetFriendWishRes.map { resolveWinterMoko(it) }

fun winterFriendWish(
    index: Int,
    year: Int,
    isRussian: Boolean = isWinterRussianDefaultLocale(),
): String = WinterCopyCatalog.localizeYears(
    resolveWinterMoko(WinterCopyCatalog.greetFriendWishRes(index)),
    year,
)
