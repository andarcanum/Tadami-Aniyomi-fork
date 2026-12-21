package eu.kanade.presentation.seasonal.winter

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.domain.ui.model.AppTheme
import eu.kanade.presentation.more.settings.SettingsScaffold
import eu.kanade.presentation.more.settings.canScroll
import eu.kanade.presentation.more.settings.rememberResolvedSettingsUiStyle
import eu.kanade.presentation.theme.AuroraTheme
import eu.kanade.presentation.theme.LocalIsEInkMode
import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.util.system.toast
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.util.Locale

private const val OVERRIDE_AUTO = "AUTO"
private const val SIMULATED_HATSUYOMI_TITLE_RU = "Провожающая в последний путь Фрирен · Гл. 1"
private const val SIMULATED_HATSUYOMI_TITLE_EN = "Frieren: Beyond Journey's End · Ch. 1"
private const val SIMULATED_HATSUYOMI_DATE_RU = "1 янв 2027"
private const val SIMULATED_HATSUYOMI_DATE_EN = "Jan 1, 2027"

private fun actOverrides(isRussian: Boolean): List<Pair<String, String>> = if (isRussian) {
    listOf(
        OVERRIDE_AUTO to "Авто",
        "ACT1" to "Акт I (22–30 дек)",
        "ACT2" to "Акт II (31 дек · таймер)",
        "ACT2_MIDNIGHT" to "Акт II (1 янв · 00:00)",
        "ACT3" to "Акт III (3–14 янв)",
        "THAW_50" to "Оттепель 50%",
        "OFF" to "Вне сезона",
    )
} else {
    listOf(
        OVERRIDE_AUTO to "Auto",
        "ACT1" to "Act I (Dec 22–30)",
        "ACT2" to "Act II (Dec 31 · timer)",
        "ACT2_MIDNIGHT" to "Act II (Jan 1 · 00:00)",
        "ACT3" to "Act III (Jan 3–14)",
        "THAW_50" to "Thaw 50%",
        "OFF" to "Off-season",
    )
}

private fun profileOverrides(isRussian: Boolean): List<Pair<String, String>> = if (isRussian) {
    listOf(
        OVERRIDE_AUTO to "Реальные данные",
        "LEGEND" to "Легенда 300+ (Кинцуги)",
        "ACTIVE" to "Активный 100+ (Обсерватория)",
        "CASUAL" to "Обычный (рандом)",
        "NEWBIE" to "Новичок (0 глав)",
    )
} else {
    listOf(
        OVERRIDE_AUTO to "Real data",
        "LEGEND" to "Legend 300+ (Kintsugi)",
        "ACTIVE" to "Active 100+ (Observatory)",
        "CASUAL" to "Casual (random)",
        "NEWBIE" to "Newcomer (0 chapters)",
    )
}

private fun editionOverrides(isRussian: Boolean): List<Pair<String, String>> = buildList {
    add(OVERRIDE_AUTO to if (isRussian) "Авто" else "Auto")
    val order = listOf(
        NengajoEdition.KINTSUGI,
        NengajoEdition.OBSERVATORY,
        NengajoEdition.SHRINE_BELL,
        NengajoEdition.FUJI_DAWN,
        NengajoEdition.KOTATSU_CAT,
        NengajoEdition.PAPER_LANTERN,
        NengajoEdition.LIBRARY_SNOW,
        NengajoEdition.FUSHIMI,
        NengajoEdition.HOKKAIDO,
        NengajoEdition.TEAHOUSE,
        NengajoEdition.CRANES,
        NengajoEdition.ONSEN,
        NengajoEdition.BAMBOO_MOON,
        NengajoEdition.DARUMA_CRAFT,
    )
    order.forEach { ed ->
        add(ed.name to editionName(ed, isRussian))
    }
}

private fun rarityOverrides(isRussian: Boolean): List<Pair<String, String>> = listOf(
    OVERRIDE_AUTO to if (isRussian) "Авто" else "Auto",
    "SHOKICHI" to "小吉",
    "KICHI" to "吉",
    "CHUKICHI" to "中吉",
    "DAIKICHI" to "大吉",
    "DAIDAIKICHI" to "大大吉",
)

/**
 * In-app debug lab for the «Зимний очаг» seasonal UI.
 *
 * Overrides and simulated values are stored in [UiPreferences], so every winter surface
 * (home, reader, dialogs) reacts to them on any date of the year.
 */
class WinterSeasonalDebugScreen : Screen() {

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val context = LocalContext.current
        val uiPreferences = remember { Injekt.get<UiPreferences>() }
        val colors = AuroraTheme.colors
        val isRussian = isWinterRussianLocale()
        val scrollState = rememberScrollState()

        val winterState = LocalWinterSeasonState.current
        val isEInk = LocalIsEInkMode.current

        val envelopeUnsealedYear by uiPreferences.winterEnvelopeUnsealedYear().collectAsState()
        val omikujiYearRevealed by uiPreferences.winterOmikujiYearRevealed().collectAsState()
        val hatsuyomiTitle by uiPreferences.winterHatsuyomiTitle().collectAsState()
        val hatsuyomiDate by uiPreferences.winterHatsuyomiDate().collectAsState()
        val actOverride by uiPreferences.winterDebugActOverride().collectAsState()
        val profileOverride by uiPreferences.winterDebugProfileOverride().collectAsState()
        val editionOverride by uiPreferences.winterDebugEditionOverride().collectAsState()
        val rarityOverride by uiPreferences.winterDebugRarityOverride().collectAsState()
        val appTheme by uiPreferences.appTheme().collectAsState()

        var nengajoVisible by rememberSaveable { mutableStateOf(false) }
        var nengajoForceAct1 by rememberSaveable { mutableStateOf(false) }
        var nengajoForceEnvelope by rememberSaveable { mutableStateOf(false) }
        var midnightVisible by rememberSaveable { mutableStateOf(false) }

        fun openNengajo(forceAct1: Boolean, forceEnvelope: Boolean) {
            nengajoForceAct1 = forceAct1
            nengajoForceEnvelope = forceEnvelope
            nengajoVisible = true
        }

        Box(Modifier.fillMaxSize()) {
            SettingsScaffold(
                title = stringResource(AYMR.strings.winter_debug_title),
                uiStyle = rememberResolvedSettingsUiStyle(),
                onBackPressed = { navigator.pop() },
                topBarCanScroll = { scrollState.canScroll() },
            ) { padding ->
                Column(
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(scrollState)
                        .padding(padding)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    WinterTelemetryCard(
                        state = winterState,
                        isEInk = isEInk,
                        envelopeUnsealedYear = envelopeUnsealedYear,
                        omikujiYearRevealed = omikujiYearRevealed,
                        hatsuyomiTitle = hatsuyomiTitle,
                        hatsuyomiDate = hatsuyomiDate,
                    )
                    Text(
                        text = if (isRussian) {
                            "Ручной стенд для проверки зимних сценариев «Зимнего очага» в любую дату."
                        } else {
                            "Manual lab to test Winter Hearth seasonal scenarios on any date."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                    )
                    WinterOverrideGroup(
                        title = if (isRussian) "Сезонный акт" else "Seasonal act",
                        options = remember(isRussian) { actOverrides(isRussian) },
                        selected = actOverride,
                        onSelect = { uiPreferences.winterDebugActOverride().set(it) },
                    )
                    WinterOverrideGroup(
                        title = if (isRussian) "Профиль читателя" else "Reader profile",
                        options = remember(isRussian) { profileOverrides(isRussian) },
                        selected = profileOverride,
                        onSelect = { uiPreferences.winterDebugProfileOverride().set(it) },
                    )
                    WinterOverrideGroup(
                        title = if (isRussian) "Издание нэнгадзё" else "Nengajō edition",
                        options = remember(isRussian) { editionOverrides(isRussian) },
                        selected = editionOverride,
                        onSelect = { uiPreferences.winterDebugEditionOverride().set(it) },
                    )
                    WinterOverrideGroup(
                        title = if (isRussian) "Редкость омикудзи" else "Omikuji rarity",
                        options = remember(isRussian) { rarityOverrides(isRussian) },
                        selected = rarityOverride,
                        onSelect = { uiPreferences.winterDebugRarityOverride().set(it) },
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = if (isRussian) "Мгновенные запуски" else "Instant triggers",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.textPrimary,
                        )
                        WinterActionButton(
                            if (isRussian) "Открыть конверт Мидзухики" else "Open Mizuhiki envelope",
                        ) {
                            uiPreferences.winterEnvelopeUnsealedYear().set(0)
                            openNengajo(forceAct1 = false, forceEnvelope = true)
                        }
                        WinterActionButton(
                            if (isRussian) "Запустить «Полуночную разморозку»" else "Play Midnight Thaw intro",
                        ) {
                            midnightVisible = true
                        }
                        WinterActionButton(
                            if (isRussian) {
                                "Открыть Акт I («Успеть до курантов»)"
                            } else {
                                "Open Act I (Before midnight chimes)"
                            },
                        ) {
                            openNengajo(forceAct1 = true, forceEnvelope = false)
                        }
                        WinterActionButton(
                            if (isRussian) "Открыть Нэнгадзё (без конверта)" else "Open Nengajō (skip envelope)",
                        ) {
                            openNengajo(forceAct1 = false, forceEnvelope = false)
                        }
                        WinterActionButton(
                            if (isRussian) "Сбросить скретч Омикудзи" else "Reset Omikuji scratch foil",
                        ) {
                            uiPreferences.winterOmikujiYearRevealed().set(0)
                            uiPreferences.winterOmikujiScratchMask().set("")
                            context.toast(if (isRussian) "Скретч Омикудзи сброшен" else "Omikuji scratch reset")
                        }
                        WinterActionButton(
                            if (isRussian) "Симулировать Хатсуёми (初読)" else "Simulate First Read (初読)",
                        ) {
                            val title = if (isRussian) SIMULATED_HATSUYOMI_TITLE_RU else SIMULATED_HATSUYOMI_TITLE_EN
                            val date = if (isRussian) SIMULATED_HATSUYOMI_DATE_RU else SIMULATED_HATSUYOMI_DATE_EN
                            uiPreferences.winterHatsuyomiTitle().set(title)
                            uiPreferences.winterHatsuyomiDate().set(date)
                            context.toast(if (isRussian) "Хатсуёми симулирована" else "First Read simulated")
                        }
                        WinterActionButton(
                            if (isRussian) "Переключить тему «Зимний очаг»" else "Toggle Winter Hearth theme",
                        ) {
                            val next = if (appTheme == AppTheme.WINTER_HEARTH) {
                                AppTheme.AURORA
                            } else {
                                AppTheme.WINTER_HEARTH
                            }
                            uiPreferences.appTheme().set(next)
                            context.toast(if (isRussian) "Тема: ${next.name}" else "Theme: ${next.name}")
                        }
                        WinterActionButton(
                            if (isRussian) "Выдать все 5 реликвий (QA)" else "Grant all 5 relics (QA)",
                        ) {
                            uiPreferences.winterOwnedRelics().set(
                                serializeOwnedWinterRelics(WinterRelicKey.entries.toSet()),
                            )
                            context.toast(if (isRussian) "Выданы все 5 реликвий" else "All 5 relics granted")
                        }
                        WinterActionButton(
                            if (isRussian) "Сбросить владение реликвиями" else "Clear owned relics",
                        ) {
                            uiPreferences.winterOwnedRelics().set("")
                            uiPreferences.winterEnvelopeUnsealedYear().set(0)
                            uiPreferences.winterOmikujiYearRevealed().set(0)
                            uiPreferences.winterOmikujiScratchMask().set("")
                            context.toast(if (isRussian) "Владение реликвиями очищено" else "Owned relics cleared")
                        }
                        WinterActionButton(
                            if (isRussian) "Сбросить все debug-оверрайды" else "Reset all debug overrides",
                        ) {
                            uiPreferences.winterDebugActOverride().set(OVERRIDE_AUTO)
                            uiPreferences.winterDebugProfileOverride().set(OVERRIDE_AUTO)
                            uiPreferences.winterDebugEditionOverride().set(OVERRIDE_AUTO)
                            uiPreferences.winterDebugRarityOverride().set(OVERRIDE_AUTO)
                            val isSimulated = (
                                hatsuyomiTitle == SIMULATED_HATSUYOMI_TITLE_RU ||
                                    hatsuyomiTitle == SIMULATED_HATSUYOMI_TITLE_EN
                                ) && (
                                hatsuyomiDate == SIMULATED_HATSUYOMI_DATE_RU ||
                                    hatsuyomiDate == SIMULATED_HATSUYOMI_DATE_EN
                                )
                            if (isSimulated) {
                                uiPreferences.winterHatsuyomiTitle().set("")
                                uiPreferences.winterHatsuyomiDate().set("")
                            }
                            context.toast(if (isRussian) "Debug-оверрайды сброшены" else "Debug overrides reset")
                        }
                    }
                }
            }
            WinterNengajoDialogHost(
                visible = nengajoVisible,
                onDismiss = {
                    nengajoVisible = false
                    nengajoForceAct1 = false
                    nengajoForceEnvelope = false
                },
                forceAct1 = nengajoForceAct1,
                forceEnvelope = nengajoForceEnvelope,
            )
            WinterMidnightOverlay(
                visible = midnightVisible,
                onFinished = {
                    if (midnightVisible) {
                        midnightVisible = false
                        openNengajo(forceAct1 = false, forceEnvelope = false)
                    }
                },
            )
        }
    }
}

@Composable
private fun WinterTelemetryCard(
    state: WinterSeasonState,
    isEInk: Boolean,
    envelopeUnsealedYear: Int,
    omikujiYearRevealed: Int,
    hatsuyomiTitle: String,
    hatsuyomiDate: String,
) {
    val colors = AuroraTheme.colors
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = colors.cardBackground,
        contentColor = colors.textPrimary,
        border = BorderStroke(1.dp, if (colors.isEInk) colors.textPrimary else colors.divider),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = if (isWinterRussianLocale()) "Live-телеметрия" else "Live telemetry",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = colors.textPrimary,
            )
            WinterTelemetryRow("act", state.act.name)
            WinterTelemetryRow("effectiveDate", state.effectiveDate.toString())
            WinterTelemetryRow("clockTampered", state.isClockTampered.toString())
            WinterTelemetryRow("eventPhase", state.eventPhase.name)
            WinterTelemetryRow("canUnsealEnvelope", state.canUnsealEnvelope.toString())
            WinterTelemetryRow(
                "ownedRelics",
                serializeOwnedWinterRelics(state.ownedRelics).ifEmpty { "—" },
            )
            WinterTelemetryRow("thawScale", String.format(Locale.US, "%.2f", state.thawScale))
            WinterTelemetryRow("renderTier", state.renderTier.name)
            WinterTelemetryRow("thermalProfile", state.thermalProfile.name)
            WinterTelemetryRow("isEInk", isEInk.toString())
            WinterTelemetryRow("seasonalEnabled", state.seasonalEnabled.toString())
            WinterTelemetryRow("suppressAtmosphere", state.suppressAtmosphere.toString())
            WinterTelemetryRow("suppressCapsuleFrost", state.suppressCapsuleFrost.toString())
            WinterTelemetryRow("relicRingEnabled", state.relicRingEnabled.toString())
            WinterTelemetryRow("envelopeUnsealedYear", envelopeUnsealedYear.toString())
            WinterTelemetryRow("omikujiYearRevealed", omikujiYearRevealed.toString())
            WinterTelemetryRow("hatsuyomiTitle", hatsuyomiTitle.ifEmpty { "—" })
            WinterTelemetryRow("hatsuyomiDate", hatsuyomiDate.ifEmpty { "—" })
        }
    }
}

@Composable
private fun WinterTelemetryRow(label: String, value: String) {
    val colors = AuroraTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = label,
            modifier = Modifier.weight(0.42f),
            style = MaterialTheme.typography.bodySmall,
            color = colors.textSecondary,
        )
        Text(
            text = value,
            modifier = Modifier.weight(0.58f),
            style = MaterialTheme.typography.bodySmall,
            fontFamily = FontFamily.Monospace,
            color = colors.textPrimary,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WinterOverrideGroup(
    title: String,
    options: List<Pair<String, String>>,
    selected: String,
    onSelect: (String) -> Unit,
) {
    val colors = AuroraTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = colors.textPrimary,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            options.forEach { (value, label) ->
                WinterOverrideChip(
                    label = label,
                    selected = selected == value,
                    onClick = { onSelect(value) },
                )
            }
        }
    }
}

@Composable
private fun WinterOverrideChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = AuroraTheme.colors
    val shape = RoundedCornerShape(50)
    Surface(
        modifier = Modifier
            .clip(shape)
            .selectable(selected = selected, onClick = onClick, role = Role.RadioButton),
        shape = shape,
        color = if (selected) colors.accent else colors.cardBackground,
        contentColor = if (selected) colors.textOnAccent else colors.textPrimary,
        border = BorderStroke(
            1.dp,
            if (selected) {
                colors.accent
            } else if (colors.isEInk) {
                colors.textPrimary
            } else {
                colors.divider
            },
        ),
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            style = MaterialTheme.typography.labelMedium,
        )
    }
}

@Composable
private fun WinterActionButton(
    label: String,
    onClick: () -> Unit,
) {
    val colors = AuroraTheme.colors
    OutlinedButton(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        border = BorderStroke(1.dp, if (colors.isEInk) colors.textPrimary else colors.divider),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.textPrimary),
    ) {
        Text(text = label)
    }
}
