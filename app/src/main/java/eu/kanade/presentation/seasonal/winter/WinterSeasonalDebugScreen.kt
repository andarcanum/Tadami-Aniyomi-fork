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
import androidx.compose.runtime.rememberCoroutineScope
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
import eu.kanade.presentation.seasonal.winter.treasury.WinterTreasuryScreen
import eu.kanade.presentation.theme.AuroraTheme
import eu.kanade.presentation.theme.LocalIsEInkMode
import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.util.system.toast
import kotlinx.coroutines.launch
import tachiyomi.domain.achievement.model.AchievementEvent
import tachiyomi.domain.achievement.model.AchievementProgress
import tachiyomi.domain.achievement.repository.AchievementRepository
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.util.Locale

private const val OVERRIDE_AUTO = "AUTO"

private fun actOverrides(context: android.content.Context): List<Pair<String, String>> = listOf(
    OVERRIDE_AUTO to context.getString(AYMR.strings.winter_dbg_act_auto.resourceId),
    "ACT1" to context.getString(AYMR.strings.winter_dbg_act_1.resourceId),
    "ACT2" to context.getString(AYMR.strings.winter_dbg_act_2.resourceId),
    "ACT2_MIDNIGHT" to context.getString(AYMR.strings.winter_dbg_act_2m.resourceId),
    "ACT3" to context.getString(AYMR.strings.winter_dbg_act_3.resourceId),
    "THAW_50" to context.getString(AYMR.strings.winter_dbg_act_thaw.resourceId),
    "FAREWELL" to context.getString(AYMR.strings.winter_dbg_act_farewell.resourceId),
    "OFF" to context.getString(AYMR.strings.winter_dbg_act_off.resourceId),
)

private fun profileOverrides(context: android.content.Context): List<Pair<String, String>> = listOf(
    OVERRIDE_AUTO to context.getString(AYMR.strings.winter_dbg_prof_auto.resourceId),
    "LEGEND" to context.getString(AYMR.strings.winter_dbg_prof_legend.resourceId),
    "ACTIVE" to context.getString(AYMR.strings.winter_dbg_prof_active.resourceId),
    "CASUAL" to context.getString(AYMR.strings.winter_dbg_prof_casual.resourceId),
    "NEWBIE" to context.getString(AYMR.strings.winter_dbg_prof_newbie.resourceId),
)

private fun editionOverrides(
    context: android.content.Context,
    isRussian: Boolean,
): List<Pair<String, String>> = buildList {
    add(OVERRIDE_AUTO to context.getString(AYMR.strings.winter_debug_auto.resourceId))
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

private fun rarityOverrides(context: android.content.Context): List<Pair<String, String>> = listOf(
    OVERRIDE_AUTO to context.getString(AYMR.strings.winter_debug_auto.resourceId),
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
        val debugScope = rememberCoroutineScope()

        fun resetWinterAchievementsInDb() {
            debugScope.launch {
                val repo = runCatching { Injekt.get<AchievementRepository>() }.getOrNull() ?: return@launch
                val ids = listOf(
                    "winter_warm_breath",
                    "winter_bell_ringer",
                    "winter_night_keeper",
                    "winter_triptych",
                    "winter_hearth_keeper",
                )
                val now = System.currentTimeMillis()
                ids.forEach { id ->
                    runCatching {
                        repo.insertOrUpdateProgress(
                            AchievementProgress(
                                achievementId = id,
                                progress = 0,
                                maxProgress = 1,
                                isUnlocked = false,
                                unlockedAt = null,
                                lastUpdated = now,
                            ),
                        )
                    }
                }
            }
        }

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

        val frostPeekUnlocked by uiPreferences.winterFrostPeekUnlocked().collectAsState()
        val secretChimeUnlocked by uiPreferences.winterSecretChimeUnlocked().collectAsState()
        val secretChimeTimbre by uiPreferences.winterSecretChimeTimbre().collectAsState()
        val auroraSkyUnlocked by uiPreferences.winterAuroraSkyUnlocked().collectAsState()
        val auroraSkyEnabled by uiPreferences.winterAuroraSkyEnabled().collectAsState()
        val kotatsuPresetUnlocked by uiPreferences.winterKotatsuPresetUnlocked().collectAsState()
        val triptychMangaTitle by uiPreferences.winterTriptychMangaTitle().collectAsState()
        val triptychAnimeTitle by uiPreferences.winterTriptychAnimeTitle().collectAsState()
        val triptychNovelTitle by uiPreferences.winterTriptychNovelTitle().collectAsState()
        val triptychRingUnlocked by uiPreferences.winterTriptychRingUnlocked().collectAsState()
        val triptychRingEquipped by uiPreferences.winterTriptychRingEquipped().collectAsState()
        val hearthPreserved by uiPreferences.winterHearthPreserved().collectAsState()
        val launcherIconEnabled by uiPreferences.winterLauncherIconEnabled().collectAsState()
        val isFarewell = isWinterFarewellDays(winterState.effectiveDate, winterState.debugActOverride)
        val triptychCount = listOf(triptychMangaTitle, triptychAnimeTitle, triptychNovelTitle)
            .count { it.isNotBlank() }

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
                        isFarewell = isFarewell,
                        frostPeekUnlocked = frostPeekUnlocked,
                        secretChimeUnlocked = secretChimeUnlocked,
                        secretChimeTimbre = secretChimeTimbre,
                        auroraSkyUnlocked = auroraSkyUnlocked,
                        auroraSkyEnabled = auroraSkyEnabled,
                        kotatsuPresetUnlocked = kotatsuPresetUnlocked,
                        triptychCount = triptychCount,
                        triptychRingUnlocked = triptychRingUnlocked,
                        triptychRingEquipped = triptychRingEquipped,
                        hearthPreserved = hearthPreserved,
                        launcherIconEnabled = launcherIconEnabled,
                    )
                    Text(
                        text = stringResource(AYMR.strings.winter_m_debug_001),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                    )
                    WinterOverrideGroup(
                        title = stringResource(AYMR.strings.winter_m_debug_002),
                        options = remember(isRussian, context) { actOverrides(context) },
                        selected = actOverride,
                        onSelect = { uiPreferences.winterDebugActOverride().set(it) },
                    )
                    WinterOverrideGroup(
                        title = stringResource(AYMR.strings.winter_debug_section_profile),
                        options = remember(isRussian, context) { profileOverrides(context) },
                        selected = profileOverride,
                        onSelect = { uiPreferences.winterDebugProfileOverride().set(it) },
                    )
                    WinterOverrideGroup(
                        title = stringResource(AYMR.strings.winter_m_debug_003),
                        options = remember(isRussian, context) { editionOverrides(context, isRussian) },
                        selected = editionOverride,
                        onSelect = { uiPreferences.winterDebugEditionOverride().set(it) },
                    )
                    WinterOverrideGroup(
                        title = stringResource(AYMR.strings.winter_debug_section_rarity),
                        options = remember(isRussian, context) { rarityOverrides(context) },
                        selected = rarityOverride,
                        onSelect = { uiPreferences.winterDebugRarityOverride().set(it) },
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = stringResource(AYMR.strings.winter_m_debug_004),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.textPrimary,
                        )
                        WinterActionButton(
                            stringResource(AYMR.strings.winter_m_debug_005),
                        ) {
                            uiPreferences.winterEnvelopeUnsealedYear().set(0)
                            openNengajo(forceAct1 = false, forceEnvelope = true)
                        }
                        WinterActionButton(
                            stringResource(AYMR.strings.winter_m_debug_006),
                        ) {
                            midnightVisible = true
                        }
                        WinterActionButton(
                            stringResource(AYMR.strings.winter_m_debug_007),
                        ) {
                            openNengajo(forceAct1 = true, forceEnvelope = false)
                        }
                        WinterActionButton(
                            stringResource(AYMR.strings.winter_m_debug_008),
                        ) {
                            openNengajo(forceAct1 = false, forceEnvelope = false)
                        }
                        WinterActionButton(
                            stringResource(AYMR.strings.winter_m_debug_009),
                        ) {
                            uiPreferences.winterOmikujiYearRevealed().set(0)
                            uiPreferences.winterOmikujiScratchMask().set("")
                            context.toast(context.getString(AYMR.strings.winter_m_debug_010.resourceId))
                        }
                        WinterActionButton(
                            stringResource(AYMR.strings.winter_m_debug_011),
                        ) {
                            val title = context.getString(AYMR.strings.winter_dbg_sim_title.resourceId)
                            val date = context.getString(AYMR.strings.winter_dbg_sim_date.resourceId)
                            uiPreferences.winterHatsuyomiTitle().set(title)
                            uiPreferences.winterHatsuyomiDate().set(date)
                            context.toast(context.getString(AYMR.strings.winter_m_debug_012.resourceId))
                        }
                        WinterActionButton(
                            stringResource(AYMR.strings.winter_m_debug_013),
                        ) {
                            val next = if (appTheme == AppTheme.WINTER_HEARTH) {
                                AppTheme.AURORA
                            } else {
                                AppTheme.WINTER_HEARTH
                            }
                            uiPreferences.appTheme().set(next)
                            context.toast(context.getString(AYMR.strings.winter_m_debug_014.resourceId, next.name))
                        }
                        WinterActionButton(
                            stringResource(AYMR.strings.winter_m_debug_015),
                        ) {
                            uiPreferences.winterOwnedRelics().set(
                                serializeOwnedWinterRelics(WinterRelicKey.entries.toSet()),
                            )
                            context.toast(context.getString(AYMR.strings.winter_m_debug_016.resourceId))
                        }
                        WinterActionButton(
                            stringResource(AYMR.strings.winter_m_debug_017),
                        ) {
                            uiPreferences.winterOwnedRelics().set("")
                            uiPreferences.winterEnvelopeUnsealedYear().set(0)
                            uiPreferences.winterOmikujiYearRevealed().set(0)
                            uiPreferences.winterOmikujiScratchMask().set("")
                            context.toast(context.getString(AYMR.strings.winter_m_debug_018.resourceId))
                        }
                        WinterActionButton(
                            stringResource(AYMR.strings.winter_m_debug_019),
                        ) {
                            uiPreferences.winterDebugActOverride().set(OVERRIDE_AUTO)
                            uiPreferences.winterDebugProfileOverride().set(OVERRIDE_AUTO)
                            uiPreferences.winterDebugEditionOverride().set(OVERRIDE_AUTO)
                            uiPreferences.winterDebugRarityOverride().set(OVERRIDE_AUTO)
                            val isSimulated =
                                hatsuyomiTitle == context.getString(AYMR.strings.winter_dbg_sim_title.resourceId) &&
                                    hatsuyomiDate == context.getString(AYMR.strings.winter_dbg_sim_date.resourceId)
                            if (isSimulated) {
                                uiPreferences.winterHatsuyomiTitle().set("")
                                uiPreferences.winterHatsuyomiDate().set("")
                            }
                            context.toast(context.getString(AYMR.strings.winter_m_debug_020.resourceId))
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = stringResource(AYMR.strings.winter_m_debug_021),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.textPrimary,
                        )
                        WinterActionButton(
                            stringResource(AYMR.strings.winter_m_debug_022),
                        ) {
                            uiPreferences.winterFrostPeekUnlocked().set(true)
                            uiPreferences.winterSecretChimeUnlocked().set(true)
                            uiPreferences.winterAuroraSkyUnlocked().set(true)
                            uiPreferences.winterAuroraSkyEnabled().set(true)
                            uiPreferences.winterKotatsuPresetUnlocked().set(true)
                            uiPreferences.winterTriptychMangaTitle().set(
                                context.getString(AYMR.strings.winter_m_debug_023.resourceId),
                            )
                            uiPreferences.winterTriptychAnimeTitle().set(
                                context.getString(AYMR.strings.winter_m_debug_024.resourceId),
                            )
                            uiPreferences.winterTriptychNovelTitle().set(
                                context.getString(AYMR.strings.winter_m_debug_025.resourceId),
                            )
                            uiPreferences.winterTriptychYear().set(
                                resolveWinterYearForSeason(winterState.effectiveDate),
                            )
                            uiPreferences.winterTriptychRingUnlocked().set(true)
                            uiPreferences.winterTriptychRingEquipped().set(true)
                            uiPreferences.winterHearthPreserved().set(true)
                            emitWinterSecretFeature(AchievementEvent.Feature.WINTER_FROST_PEEK)
                            emitWinterSecretFeature(AchievementEvent.Feature.WINTER_GLOBE_CHIME)
                            emitWinterSecretFeature(AchievementEvent.Feature.WINTER_TRIPTYCH_COMPLETE)
                            emitWinterSecretFeature(AchievementEvent.Feature.WINTER_HEARTH_PRESERVED)
                            runCatching {
                                val nightTs = java.time.LocalDateTime.of(
                                    winterState.effectiveDate,
                                    java.time.LocalTime.of(1, 0),
                                ).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
                                Injekt.get<tachiyomi.data.achievement.handler.AchievementEventBus>().tryEmit(
                                    AchievementEvent.ChapterRead(
                                        mangaId = 1L,
                                        chapterNumber = 1,
                                        timestamp = nightTs,
                                    ),
                                )
                            }
                            context.toast(
                                context.getString(AYMR.strings.winter_m_debug_026.resourceId),
                            )
                        }
                        WinterActionButton(
                            stringResource(AYMR.strings.winter_m_debug_027),
                        ) {
                            uiPreferences.winterDebugActOverride().set("FAREWELL")
                            navigator.push(WinterTreasuryScreen(startInScene = true))
                        }
                        WinterActionButton(
                            stringResource(AYMR.strings.winter_rewind_dbg_open),
                        ) {
                            navigator.push(
                                eu.kanade.presentation.seasonal.winter.rewind.WinterRewindScreen(),
                            )
                        }
                        WinterActionButton(
                            stringResource(AYMR.strings.winter_rewind_dbg_reset_home),
                        ) {
                            val reviewYear =
                                eu.kanade.presentation.seasonal.winter.rewind.resolveWinterRewindReviewYear(
                                    winterState.effectiveDate,
                                )
                            uiPreferences.winterRewindBannerDismissedYear().set(0)
                            uiPreferences.winterRewindSeenYear().set(0)
                            val hasSnapshot =
                                eu.kanade.presentation.seasonal.winter.rewind.WinterRewindPrebuildManager
                                    .hasReadySnapshot(context, reviewYear)
                            if (hasSnapshot) {
                                uiPreferences.winterRewindReadyYear().set(reviewYear)
                            }
                        }
                        WinterActionButton(
                            stringResource(AYMR.strings.winter_m_debug_028),
                        ) {
                            uiPreferences.winterTriptychMangaTitle().set(
                                context.getString(AYMR.strings.winter_m_debug_023.resourceId),
                            )
                            uiPreferences.winterTriptychAnimeTitle().set(
                                context.getString(AYMR.strings.winter_m_debug_024.resourceId),
                            )
                            uiPreferences.winterTriptychNovelTitle().set(
                                context.getString(AYMR.strings.winter_m_debug_025.resourceId),
                            )
                            uiPreferences.winterTriptychYear().set(
                                resolveWinterYearForSeason(winterState.effectiveDate),
                            )
                            uiPreferences.winterTriptychRingUnlocked().set(true)
                            uiPreferences.winterTriptychRingEquipped().set(true)
                            emitWinterSecretFeature(AchievementEvent.Feature.WINTER_TRIPTYCH_COMPLETE)
                            context.toast(
                                context.getString(AYMR.strings.winter_m_debug_029.resourceId),
                            )
                        }
                        WinterActionButton(
                            stringResource(AYMR.strings.winter_m_debug_030),
                        ) {
                            uiPreferences.winterAuroraSkyUnlocked().set(true)
                            uiPreferences.winterAuroraSkyEnabled().set(true)
                            uiPreferences.winterKotatsuPresetUnlocked().set(true)
                            runCatching {
                                val nightTs = java.time.LocalDateTime.of(
                                    winterState.effectiveDate,
                                    java.time.LocalTime.of(1, 0),
                                ).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
                                Injekt.get<tachiyomi.data.achievement.handler.AchievementEventBus>().tryEmit(
                                    AchievementEvent.ChapterRead(
                                        mangaId = 1L,
                                        chapterNumber = 1,
                                        timestamp = nightTs,
                                    ),
                                )
                            }
                            context.toast(
                                context.getString(AYMR.strings.winter_m_debug_031.resourceId),
                            )
                        }
                        WinterActionButton(
                            stringResource(AYMR.strings.winter_m_debug_032),
                        ) {
                            val next = !launcherIconEnabled
                            runCatching {
                                WinterLauncherIconManager.setWinterIconEnabled(context, next)
                                uiPreferences.winterLauncherIconEnabled().set(next)
                            }
                            val msgRes = if (next) {
                                AYMR.strings.winter_dbg_icon_on
                            } else {
                                AYMR.strings.winter_dbg_icon_off
                            }
                            context.toast(context.getString(msgRes.resourceId))
                        }
                        WinterActionButton(
                            stringResource(AYMR.strings.winter_m_debug_033),
                        ) {
                            resetWinterAchievementsInDb()
                            context.toast(
                                context.getString(AYMR.strings.winter_m_debug_034.resourceId),
                            )
                        }
                        WinterActionButton(
                            stringResource(AYMR.strings.winter_m_debug_035),
                        ) {
                            uiPreferences.winterFrostPeekUnlocked().set(false)
                            uiPreferences.winterSecretChimeUnlocked().set(false)
                            uiPreferences.winterSecretChimeTimbre().set("crystal")
                            uiPreferences.winterAuroraSkyUnlocked().set(false)
                            uiPreferences.winterAuroraSkyEnabled().set(false)
                            uiPreferences.winterKotatsuPresetUnlocked().set(false)
                            uiPreferences.winterTriptychMangaTitle().set("")
                            uiPreferences.winterTriptychAnimeTitle().set("")
                            uiPreferences.winterTriptychNovelTitle().set("")
                            uiPreferences.winterTriptychYear().set(0)
                            uiPreferences.winterTriptychRingUnlocked().set(false)
                            uiPreferences.winterTriptychRingEquipped().set(false)
                            uiPreferences.winterHearthPreserved().set(false)
                            uiPreferences.winterLauncherIconEnabled().set(false)
                            resetWinterAchievementsInDb()
                            runCatching {
                                WinterLauncherIconManager.setWinterIconEnabled(context, false)
                            }
                            context.toast(
                                context.getString(AYMR.strings.winter_m_debug_036.resourceId),
                            )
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
    isFarewell: Boolean,
    frostPeekUnlocked: Boolean,
    secretChimeUnlocked: Boolean,
    secretChimeTimbre: String,
    auroraSkyUnlocked: Boolean,
    auroraSkyEnabled: Boolean,
    kotatsuPresetUnlocked: Boolean,
    triptychCount: Int,
    triptychRingUnlocked: Boolean,
    triptychRingEquipped: Boolean,
    hearthPreserved: Boolean,
    launcherIconEnabled: Boolean,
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
                text = stringResource(AYMR.strings.winter_m_debug_037),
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
            WinterTelemetryRow("isFarewell", isFarewell.toString())
            WinterTelemetryRow("frostPeek", frostPeekUnlocked.toString())
            WinterTelemetryRow("chime", "$secretChimeUnlocked ($secretChimeTimbre)")
            WinterTelemetryRow("auroraSky", "$auroraSkyUnlocked / on=$auroraSkyEnabled")
            WinterTelemetryRow("kotatsuLight", kotatsuPresetUnlocked.toString())
            WinterTelemetryRow("triptych", "$triptychCount/3")
            WinterTelemetryRow("triptychRing", "$triptychRingUnlocked / eq=$triptychRingEquipped")
            WinterTelemetryRow("hearthPreserved", hearthPreserved.toString())
            WinterTelemetryRow("winterIcon", launcherIconEnabled.toString())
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
