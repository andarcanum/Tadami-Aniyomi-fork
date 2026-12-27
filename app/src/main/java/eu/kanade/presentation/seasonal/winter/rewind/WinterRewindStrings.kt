package eu.kanade.presentation.seasonal.winter.rewind

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import eu.kanade.presentation.seasonal.winter.isWinterRussianLocale
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.i18n.stringResource

@Immutable
data class WinterRewindRankLabels(
    val badge: String,
    val editionName: String,
    val rarity: String,
    val title: String,
)

@Composable
fun rememberRankLabels(rank: WinterRewindRankInfo): WinterRewindRankLabels = when (rank.tier) {
    WinterRewindRankTier.SSS -> WinterRewindRankLabels(
        badge = stringResource(AYMR.strings.winter_rewind_rank_sss_label),
        editionName = stringResource(AYMR.strings.winter_rewind_rank_sss_edition),
        rarity = stringResource(AYMR.strings.winter_rewind_rank_sss_rarity),
        title = stringResource(AYMR.strings.winter_rewind_rank_sss_title),
    )
    WinterRewindRankTier.SS -> WinterRewindRankLabels(
        badge = stringResource(AYMR.strings.winter_rewind_rank_ss_label),
        editionName = stringResource(AYMR.strings.winter_rewind_rank_ss_edition),
        rarity = stringResource(AYMR.strings.winter_rewind_rank_ss_rarity),
        title = stringResource(AYMR.strings.winter_rewind_rank_ss_title),
    )
    WinterRewindRankTier.S -> WinterRewindRankLabels(
        badge = stringResource(AYMR.strings.winter_rewind_rank_s_label),
        editionName = stringResource(AYMR.strings.winter_rewind_rank_s_edition),
        rarity = stringResource(AYMR.strings.winter_rewind_rank_s_rarity),
        title = stringResource(AYMR.strings.winter_rewind_rank_s_title),
    )
    WinterRewindRankTier.A -> WinterRewindRankLabels(
        badge = stringResource(AYMR.strings.winter_rewind_rank_a_label),
        editionName = stringResource(AYMR.strings.winter_rewind_rank_a_edition),
        rarity = stringResource(AYMR.strings.winter_rewind_rank_a_rarity),
        title = when (rank.monoKey) {
            WinterRewindMediaKey.MANGA -> stringResource(AYMR.strings.winter_rewind_rank_a_title_page)
            WinterRewindMediaKey.NOVEL -> stringResource(AYMR.strings.winter_rewind_rank_a_title_line)
            else -> stringResource(AYMR.strings.winter_rewind_rank_a_title_screen)
        },
    )
    WinterRewindRankTier.B -> WinterRewindRankLabels(
        badge = stringResource(AYMR.strings.winter_rewind_rank_b_label),
        editionName = stringResource(AYMR.strings.winter_rewind_rank_b_edition),
        rarity = stringResource(AYMR.strings.winter_rewind_rank_b_rarity),
        title = stringResource(AYMR.strings.winter_rewind_rank_b_title),
    )
    WinterRewindRankTier.STAR -> WinterRewindRankLabels(
        badge = stringResource(AYMR.strings.winter_rewind_rank_star_label),
        editionName = stringResource(AYMR.strings.winter_rewind_rank_star_edition),
        rarity = stringResource(AYMR.strings.winter_rewind_rank_star_rarity),
        title = stringResource(AYMR.strings.winter_rewind_rank_star_title),
    )
}

@Composable
fun mediaLabel(key: WinterRewindMediaKey): String = when (key) {
    WinterRewindMediaKey.ANIME -> stringResource(AYMR.strings.winter_rewind_spec_media_anime)
    WinterRewindMediaKey.MANGA -> stringResource(AYMR.strings.winter_rewind_spec_media_manga)
    WinterRewindMediaKey.NOVEL -> stringResource(AYMR.strings.winter_rewind_spec_media_novel)
}

@Composable
fun mediaUnitLabel(key: WinterRewindMediaKey, count: Int): String {
    val isRu = isWinterRussianLocale()
    val formatted = formatRewindInt(count, isRu)
    return if (isRu) {
        val word = when (key) {
            WinterRewindMediaKey.ANIME -> pluralizeRu(count, "серия", "серии", "серий")
            else -> pluralizeRu(count, "глава", "главы", "глав")
        }
        "$formatted $word"
    } else {
        when (key) {
            WinterRewindMediaKey.ANIME -> "$formatted ep."
            else -> "$formatted ch."
        }
    }
}

@Composable
fun specializationCopy(snapshot: WinterRewindSnapshot): Pair<String, String> {
    val mask = snapshot.activeMediaMask
    return when {
        snapshot.mediaShares.size >= 3 || mask == 7 ->
            stringResource(AYMR.strings.winter_rewind_spec_title_3) to
                stringResource(AYMR.strings.winter_rewind_spec_note_3)
        mask == (WinterRewindMediaKey.ANIME.bit or WinterRewindMediaKey.MANGA.bit) ->
            stringResource(AYMR.strings.winter_rewind_spec_title_duo_am) to
                stringResource(AYMR.strings.winter_rewind_spec_note_duo_am)
        mask == (WinterRewindMediaKey.ANIME.bit or WinterRewindMediaKey.NOVEL.bit) ->
            stringResource(AYMR.strings.winter_rewind_spec_title_duo_an) to
                stringResource(AYMR.strings.winter_rewind_spec_note_duo_an)
        mask == (WinterRewindMediaKey.MANGA.bit or WinterRewindMediaKey.NOVEL.bit) ->
            stringResource(AYMR.strings.winter_rewind_spec_title_duo_mn) to
                stringResource(AYMR.strings.winter_rewind_spec_note_duo_mn)
        mask == WinterRewindMediaKey.MANGA.bit ->
            stringResource(AYMR.strings.winter_rewind_spec_title_solo_manga) to
                stringResource(AYMR.strings.winter_rewind_spec_note_solo)
        mask == WinterRewindMediaKey.NOVEL.bit ->
            stringResource(AYMR.strings.winter_rewind_spec_title_solo_novel) to
                stringResource(AYMR.strings.winter_rewind_spec_note_solo)
        else ->
            stringResource(AYMR.strings.winter_rewind_spec_title_solo_anime) to
                stringResource(AYMR.strings.winter_rewind_spec_note_solo)
    }
}

@Composable
fun rewindMonthLetters(): List<String> = if (isWinterRussianLocale()) {
    listOf("Я", "Ф", "М", "А", "М", "Ин", "Ил", "А", "С", "О", "Н", "Д")
} else {
    listOf("J", "F", "M", "A", "M", "J", "J", "A", "S", "O", "N", "D")
}
