package eu.kanade.presentation.seasonal.winter.treasury

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.domain.ui.UserProfilePreferences
import eu.kanade.domain.ui.model.AppTheme
import eu.kanade.domain.ui.model.ThemeMode
import eu.kanade.presentation.seasonal.winter.LocalWinterSeasonState
import eu.kanade.presentation.seasonal.winter.NengajoEdition
import eu.kanade.presentation.seasonal.winter.WinterAct
import eu.kanade.presentation.seasonal.winter.WinterEventPhase
import eu.kanade.presentation.seasonal.winter.WinterLauncherIconManager
import eu.kanade.presentation.seasonal.winter.WinterNengajoDialogHost
import eu.kanade.presentation.seasonal.winter.WinterRelicAvailability
import eu.kanade.presentation.seasonal.winter.WinterRelicKey
import eu.kanade.presentation.seasonal.winter.addOwnedWinterRelics
import eu.kanade.presentation.seasonal.winter.generateWinterPinnedSeed
import eu.kanade.presentation.seasonal.winter.isWashiDateUnlocked
import eu.kanade.presentation.seasonal.winter.isWinterAct1View
import eu.kanade.presentation.seasonal.winter.isWinterFarewellDays
import eu.kanade.presentation.seasonal.winter.isWinterRussianLocale
import eu.kanade.presentation.seasonal.winter.loadWinterReaderName
import eu.kanade.presentation.seasonal.winter.rememberWinterReaderStats
import eu.kanade.presentation.seasonal.winter.resolveNengajoDraw
import eu.kanade.presentation.seasonal.winter.resolveWinterHatsuyomiDisplayDate
import eu.kanade.presentation.seasonal.winter.resolveWinterYearForSeason
import eu.kanade.presentation.seasonal.winter.sanitizeWinterDebugOverride
import eu.kanade.tachiyomi.ui.reader.novel.setting.NovelReaderBackgroundTexture
import eu.kanade.tachiyomi.ui.reader.novel.setting.NovelReaderPreferences
import eu.kanade.tachiyomi.ui.reader.setting.ReaderPreferences
import eu.kanade.tachiyomi.ui.reader.setting.ReaderVisualPreset
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.util.collectAsState
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Resolves the user's active [NengajoEdition] using the exact same rules and overrides
 * as [WinterTreasuryScreen] and [WinterNengajoDialogHost].
 */
@Composable
fun rememberActiveWinterEdition(): NengajoEdition {
    val seasonState = LocalWinterSeasonState.current
    val uiPreferences = remember { runCatching { Injekt.get<UiPreferences>() }.getOrNull() }
    val today = seasonState.effectiveDate
    val year = remember(today) { resolveWinterYearForSeason(today) }
    val stats = rememberWinterReaderStats(year = year)
    val pinnedSeed = uiPreferences?.winterPinnedEditionSeed()?.collectAsState()?.value ?: 0
    val debugEdition = sanitizeWinterDebugOverride(
        uiPreferences?.winterDebugEditionOverride()?.collectAsState()?.value ?: "AUTO",
    )
    val debugRarity = sanitizeWinterDebugOverride(
        uiPreferences?.winterDebugRarityOverride()?.collectAsState()?.value ?: "AUTO",
    )
    val debugProfile = sanitizeWinterDebugOverride(
        uiPreferences?.winterDebugProfileOverride()?.collectAsState()?.value ?: "AUTO",
    )
    val isAct1 = isWinterAct1View(seasonState)
    val fallbackSeed = remember(year) { generateWinterPinnedSeed() }
    val drawSeed = if (pinnedSeed != 0) pinnedSeed else fallbackSeed
    return remember(stats, year, drawSeed, debugEdition, debugRarity, debugProfile, isAct1) {
        if (isAct1) {
            NengajoEdition.TEAHOUSE
        } else {
            resolveNengajoDraw(
                stats = stats,
                year = year,
                userSeed = drawSeed,
                editionOverride = debugEdition,
                rarityOverride = debugRarity,
                profileOverride = debugProfile,
            ).edition
        }
    }
}

/**
 * Full-screen Winter Treasury experience ("Зимний очаг · Выпуск I").
 *
 * Hosts the scrollable Hub screen, the interactive diorama snow-globe Scene,
 * the five-relic modal bottom sheet inspector, and the full Nengajō postcard dialog.
 */
class WinterTreasuryScreen(
    private val startInScene: Boolean = false,
) : Screen {

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val context = LocalContext.current
        val palette = rememberWinterTreasuryPalette()
        val seasonState = LocalWinterSeasonState.current

        val uiPreferences = remember { runCatching { Injekt.get<UiPreferences>() }.getOrNull() }
        val novelPreferences = remember { runCatching { Injekt.get<NovelReaderPreferences>() }.getOrNull() }
        val readerPreferences = remember { runCatching { Injekt.get<ReaderPreferences>() }.getOrNull() }
        val profilePreferences = remember { runCatching { Injekt.get<UserProfilePreferences>() }.getOrNull() }

        eu.kanade.presentation.seasonal.winter.RememberWinterAmbientSuppression()
        val today = seasonState.effectiveDate
        val year = remember(today) { resolveWinterYearForSeason(today) }
        val stats = rememberWinterReaderStats(year = year)

        val appTheme = uiPreferences?.appTheme()?.collectAsState()?.value ?: AppTheme.DEFAULT
        val themeMode = uiPreferences?.themeMode()?.collectAsState()?.value ?: ThemeMode.SYSTEM
        val isAmoledPref = uiPreferences?.themeDarkAmoled()?.collectAsState()?.value ?: false
        val pinnedSeed = uiPreferences?.winterPinnedEditionSeed()?.collectAsState()?.value ?: 0
        val debugEdition = sanitizeWinterDebugOverride(
            uiPreferences?.winterDebugEditionOverride()?.collectAsState()?.value ?: "AUTO",
        )
        val debugRarity = sanitizeWinterDebugOverride(
            uiPreferences?.winterDebugRarityOverride()?.collectAsState()?.value ?: "AUTO",
        )
        val debugProfile = sanitizeWinterDebugOverride(
            uiPreferences?.winterDebugProfileOverride()?.collectAsState()?.value ?: "AUTO",
        )
        val ringEnabled = uiPreferences?.winterRelicRingEnabled()?.collectAsState()?.value ?: true
        val novelLampEnabled = uiPreferences?.winterNovelLampEnabled()?.collectAsState()?.value ?: true
        val secretChimeUnlocked = uiPreferences?.winterSecretChimeUnlocked()?.collectAsState()?.value ?: false
        val secretChimeTimbre = uiPreferences?.winterSecretChimeTimbre()?.collectAsState()?.value ?: "crystal"
        val auroraSkyUnlocked = uiPreferences?.winterAuroraSkyUnlocked()?.collectAsState()?.value ?: false
        val auroraSkyEnabled = uiPreferences?.winterAuroraSkyEnabled()?.collectAsState()?.value ?: false
        val triptychMangaTitle = uiPreferences?.winterTriptychMangaTitle()?.collectAsState()?.value.orEmpty()
        val triptychAnimeTitle = uiPreferences?.winterTriptychAnimeTitle()?.collectAsState()?.value.orEmpty()
        val triptychNovelTitle = uiPreferences?.winterTriptychNovelTitle()?.collectAsState()?.value.orEmpty()
        val triptychRingUnlocked = uiPreferences?.winterTriptychRingUnlocked()?.collectAsState()?.value ?: false
        val triptychRingEquipped = uiPreferences?.winterTriptychRingEquipped()?.collectAsState()?.value ?: false
        val hearthPreserved = uiPreferences?.winterHearthPreserved()?.collectAsState()?.value ?: false
        val launcherIconEnabled = uiPreferences?.winterLauncherIconEnabled()?.collectAsState()?.value ?: false
        val kotatsuPresetUnlocked = uiPreferences?.winterKotatsuPresetUnlocked()?.collectAsState()?.value ?: false
        val readerColorFilter = readerPreferences?.colorFilter()?.collectAsState()?.value ?: false
        val readerColorFilterValue = readerPreferences?.colorFilterValue()?.collectAsState()?.value ?: 0
        val readerColorFilterMode = readerPreferences?.colorFilterMode()?.collectAsState()?.value ?: 0
        val kotatsuPresetEnabled = readerColorFilter &&
            readerColorFilterValue == ReaderVisualPreset.KOTATSU_LIGHT.colorFilterValue &&
            readerColorFilterMode == ReaderVisualPreset.KOTATSU_LIGHT.colorFilterMode
        val isFarewell = isWinterFarewellDays(today, seasonState.debugActOverride)
        val hatsuyomiTitle = uiPreferences?.winterHatsuyomiTitle()?.collectAsState()?.value.orEmpty()
        val hatsuyomiDateRaw = uiPreferences?.winterHatsuyomiDate()?.collectAsState()?.value.orEmpty()
        val hatsuyomiEpochDay = uiPreferences?.winterHatsuyomiEpochDay()?.collectAsState()?.value ?: 0L
        val hatsuyomiYear = uiPreferences?.winterHatsuyomiYear()?.collectAsState()?.value ?: 0
        val isRussian = isWinterRussianLocale()
        val scope = rememberCoroutineScope()
        val activeHatsuyomiTitle = if (hatsuyomiYear == 0 || hatsuyomiYear == year) hatsuyomiTitle else ""
        val hatsuyomiDate = if (activeHatsuyomiTitle.isNotBlank()) {
            resolveWinterHatsuyomiDisplayDate(hatsuyomiEpochDay, hatsuyomiDateRaw, isRussian)
        } else {
            ""
        }

        val novelTexture = novelPreferences?.backgroundTexture()?.collectAsState()?.value
            ?: NovelReaderBackgroundTexture.PAPER_GRAIN
        val profileAvatarUrl = profilePreferences?.avatarUrl()?.collectAsState()?.value?.takeIf { it.isNotBlank() }

        var profileName by remember { mutableStateOf("") }
        LaunchedEffect(Unit) {
            profileName = loadWinterReaderName().orEmpty()
        }

        // Keep edition resolution identical to WinterNengajoDialogHost so every surface agrees.
        val isAct1 = isWinterAct1View(seasonState)
        val fallbackSeed = remember(year) { generateWinterPinnedSeed() }
        val drawSeed = if (pinnedSeed != 0) pinnedSeed else fallbackSeed
        LaunchedEffect(uiPreferences, drawSeed, pinnedSeed) {
            if (pinnedSeed == 0) {
                runCatching { uiPreferences?.winterPinnedEditionSeed()?.set(drawSeed) }
            }
        }
        LaunchedEffect(uiPreferences, seasonState.eventPhase, seasonState.debugActOverride, today) {
            if (seasonState.eventPhase == WinterEventPhase.IN_SEASON) {
                addOwnedWinterRelics(uiPreferences, WinterRelicKey.THEME)
                if (isWashiDateUnlocked(today, seasonState.debugActOverride)) {
                    addOwnedWinterRelics(uiPreferences, WinterRelicKey.WASHI)
                }
            }
        }
        val relicAvailability = remember(seasonState, today) {
            WinterTreasuryRelic.entries.associateWith { relic ->
                seasonState.relicAvailability(relic.toPolicyKey(), today)
            }
        }
        val activeEdition = remember(stats, year, drawSeed, debugEdition, debugRarity, debugProfile, isAct1) {
            if (isAct1) {
                NengajoEdition.TEAHOUSE
            } else {
                resolveNengajoDraw(
                    stats = stats,
                    year = year,
                    userSeed = drawSeed,
                    editionOverride = debugEdition,
                    rarityOverride = debugRarity,
                    profileOverride = debugProfile,
                ).edition
            }
        }
        val editionMeta = remember(activeEdition, isRussian) { winterEditionMeta(activeEdition, isRussian) }

        val snapshot = remember(
            year,
            activeEdition,
            appTheme,
            novelTexture,
            ringEnabled,
            activeHatsuyomiTitle,
            hatsuyomiDate,
            novelLampEnabled,
            stats,
            profileName,
            profileAvatarUrl,
            relicAvailability,
            secretChimeUnlocked,
            secretChimeTimbre,
            auroraSkyUnlocked,
            auroraSkyEnabled,
            triptychMangaTitle,
            triptychAnimeTitle,
            triptychNovelTitle,
            triptychRingUnlocked,
            triptychRingEquipped,
            hearthPreserved,
            launcherIconEnabled,
            kotatsuPresetUnlocked,
            kotatsuPresetEnabled,
            isFarewell,
        ) {
            WinterTreasurySnapshot(
                year = year,
                edition = activeEdition,
                themeApplied = appTheme == AppTheme.WINTER_HEARTH,
                washiApplied = novelTexture == NovelReaderBackgroundTexture.WINTER_PAPER,
                ringEnabled = ringEnabled && seasonState.isRingOwned,
                hatsuyomiTitle = activeHatsuyomiTitle,
                hatsuyomiDate = hatsuyomiDate,
                novelLampEnabled = novelLampEnabled,
                stats = stats,
                profileName = profileName,
                profileAvatarUrl = profileAvatarUrl,
                relicAvailability = relicAvailability,
                secretChimeUnlocked = secretChimeUnlocked,
                secretChimeTimbre = secretChimeTimbre,
                auroraSkyUnlocked = auroraSkyUnlocked,
                auroraSkyEnabled = auroraSkyEnabled,
                triptychMangaTitle = triptychMangaTitle,
                triptychAnimeTitle = triptychAnimeTitle,
                triptychNovelTitle = triptychNovelTitle,
                triptychRingUnlocked = triptychRingUnlocked,
                triptychRingEquipped = triptychRingEquipped,
                hearthPreserved = hearthPreserved,
                launcherIconEnabled = launcherIconEnabled,
                kotatsuPresetUnlocked = kotatsuPresetUnlocked,
                kotatsuPresetEnabled = kotatsuPresetEnabled,
                isFarewell = isFarewell,
            )
        }

        var showScene by remember { mutableStateOf(startInScene) }
        var trayOpen by remember { mutableStateOf(false) }
        var activeSheet by remember { mutableStateOf<WinterTreasuryRelic?>(null) }
        var activeTrophy by remember { mutableStateOf<WinterSecretTrophy?>(null) }
        var showFullNengajo by remember { mutableStateOf(false) }

        // Remember prior non-winter preferences so disabling restores cleanly during the session.
        var previousTheme by remember {
            mutableStateOf(if (appTheme != AppTheme.WINTER_HEARTH) appTheme else AppTheme.DEFAULT)
        }
        var previousThemeMode by remember { mutableStateOf(themeMode) }
        var previousAmoled by remember { mutableStateOf(isAmoledPref) }
        var previousTexture by remember {
            mutableStateOf(
                if (novelTexture != NovelReaderBackgroundTexture.WINTER_PAPER) {
                    novelTexture
                } else {
                    NovelReaderBackgroundTexture.PAPER_GRAIN
                },
            )
        }

        val handleOpenRelic: (WinterTreasuryRelic) -> Unit = { relic ->
            val availability = snapshot.availabilityOf(relic)
            val lockMessage = availability.lockToastMessage(isRussian)
            when {
                lockMessage != null -> {
                    Toast.makeText(context, lockMessage, Toast.LENGTH_SHORT).show()
                }
                relic == WinterTreasuryRelic.NENGAJO -> {
                    trayOpen = false
                    showFullNengajo = true
                }
                relic == WinterTreasuryRelic.RING && availability == WinterRelicAvailability.CLAIMABLE -> {
                    Toast.makeText(
                        context,
                        context.stringResource(AYMR.strings.winter_ring_unseal_toast),
                        Toast.LENGTH_SHORT,
                    ).show()
                    trayOpen = false
                    showFullNengajo = true
                }
                else -> {
                    trayOpen = false
                    activeSheet = relic
                }
            }
        }

        // Strict BackHandler priority: active sheet -> gifts tray -> scene to hub -> pop screen.
        BackHandler(enabled = !showFullNengajo) {
            when {
                activeSheet != null -> activeSheet = null
                trayOpen -> trayOpen = false
                showScene -> showScene = false
                else -> navigator.pop()
            }
        }

        val overlayOpen = activeSheet != null || activeTrophy != null || showFullNengajo

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.bg),
        ) {
            AnimatedContent(
                targetState = showScene,
                transitionSpec = {
                    if (palette.isEInk) {
                        fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                    } else if (targetState) {
                        (fadeIn(tween(300)) + scaleIn(initialScale = 0.90f, animationSpec = tween(320))) togetherWith
                            (fadeOut(tween(220)) + scaleOut(targetScale = 1.06f, animationSpec = tween(240)))
                    } else {
                        (fadeIn(tween(260)) + scaleIn(initialScale = 1.04f, animationSpec = tween(280))) togetherWith
                            (fadeOut(tween(220)) + scaleOut(targetScale = 0.90f, animationSpec = tween(240)))
                    }
                },
                label = "winterTreasuryHubSceneTransition",
                modifier = Modifier.fillMaxSize(),
            ) { inScene ->
                if (inScene) {
                    WinterTreasurySceneContent(
                        snapshot = snapshot,
                        palette = palette,
                        editionMeta = editionMeta,
                        activeSheet = if (showFullNengajo) WinterTreasuryRelic.NENGAJO else activeSheet,
                        trayOpen = trayOpen,
                        onTrayOpenChange = { trayOpen = it },
                        onBackToHub = {
                            trayOpen = false
                            showScene = false
                        },
                        onOpenRelic = handleOpenRelic,
                    )
                } else {
                    val reviewYear = (year - 1).coerceAtLeast(2026)
                    val rewindReadyYear = uiPreferences?.winterRewindReadyYear()?.collectAsState()?.value ?: 0
                    val showRewindEntry = rewindReadyYear == reviewYear ||
                        seasonState.eventPhase == WinterEventPhase.IN_SEASON ||
                        debugProfile != "AUTO"
                    WinterTreasuryHubContent(
                        snapshot = snapshot,
                        palette = palette,
                        onBack = { navigator.pop() },
                        onOpenScene = {
                            trayOpen = false
                            showScene = true
                        },
                        onOpenRelic = handleOpenRelic,
                        onOpenTrophy = { trophy ->
                            trayOpen = false
                            activeSheet = null
                            activeTrophy = trophy
                        },
                        isPaused = overlayOpen,
                        onOpenRewind = if (showRewindEntry) {
                            {
                                navigator.push(
                                    eu.kanade.presentation.seasonal.winter.rewind.WinterRewindScreen(),
                                )
                            }
                        } else {
                            null
                        },
                    )
                }
            }

            WinterTreasurySheets(
                activeRelic = activeSheet,
                activeTrophy = activeTrophy,
                snapshot = snapshot,
                palette = palette,
                onDismiss = { activeSheet = null },
                onDismissTrophy = { activeTrophy = null },
                onOpenFullNengajo = {
                    activeSheet = null
                    showFullNengajo = true
                },
                onApplyTheme = { targetMode, targetAmoled ->
                    uiPreferences?.let { prefs ->
                        val currentTheme = prefs.appTheme().get()
                        if (currentTheme != AppTheme.WINTER_HEARTH) {
                            previousTheme = currentTheme
                            previousThemeMode = prefs.themeMode().get()
                            previousAmoled = prefs.themeDarkAmoled().get()
                            prefs.winterPreviousAppTheme().set(currentTheme.name)
                            prefs.winterPreviousThemeMode().set(previousThemeMode.name)
                            prefs.winterPreviousAmoled().set(previousAmoled)
                        }
                        prefs.appTheme().set(AppTheme.WINTER_HEARTH)
                        prefs.themeMode().set(targetMode)
                        prefs.themeDarkAmoled().set(targetAmoled)
                    }
                },
                onDisableTheme = {
                    uiPreferences?.let { prefs ->
                        val savedTheme = prefs.winterPreviousAppTheme().get()
                            .takeIf { it.isNotBlank() }
                            ?.let { name -> runCatching { AppTheme.valueOf(name) }.getOrNull() }
                            ?.takeIf { it != AppTheme.WINTER_HEARTH }
                            ?: previousTheme
                        val savedMode = prefs.winterPreviousThemeMode().get()
                            .takeIf { it.isNotBlank() }
                            ?.let { name -> runCatching { ThemeMode.valueOf(name) }.getOrNull() }
                            ?: previousThemeMode
                        val savedAmoled = if (prefs.winterPreviousAppTheme().get().isNotBlank()) {
                            prefs.winterPreviousAmoled().get()
                        } else {
                            previousAmoled
                        }
                        prefs.appTheme().set(savedTheme)
                        prefs.themeMode().set(savedMode)
                        prefs.themeDarkAmoled().set(savedAmoled)
                    }
                },
                onToggleWashi = { enable ->
                    novelPreferences?.let { prefs ->
                        if (enable) {
                            val current = prefs.backgroundTexture().get()
                            if (current != NovelReaderBackgroundTexture.WINTER_PAPER) {
                                previousTexture = current
                                uiPreferences?.winterPreviousNovelTexture()?.set(current.name)
                            }
                            prefs.backgroundTexture().set(NovelReaderBackgroundTexture.WINTER_PAPER)
                        } else {
                            val savedTexture = uiPreferences?.winterPreviousNovelTexture()?.get()
                                ?.takeIf { it.isNotBlank() }
                                ?.let { name ->
                                    runCatching { NovelReaderBackgroundTexture.valueOf(name) }.getOrNull()
                                }
                                ?.takeIf { it != NovelReaderBackgroundTexture.WINTER_PAPER }
                                ?: previousTexture
                            prefs.backgroundTexture().set(savedTexture)
                        }
                    }
                },
                onToggleNovelLamp = { enable ->
                    uiPreferences?.winterNovelLampEnabled()?.set(enable)
                },
                onToggleRing = { enable ->
                    uiPreferences?.winterRelicRingEnabled()?.set(enable)
                },
                onPinHatsuyomiDemo = {
                    uiPreferences?.let { prefs ->
                        val title = stats.topTitle.takeIf { it.isNotBlank() }
                            ?: triptychMangaTitle.takeIf { it.isNotBlank() }
                            ?: triptychAnimeTitle.takeIf { it.isNotBlank() }
                            ?: triptychNovelTitle.takeIf { it.isNotBlank() }
                            ?: return@let
                        eu.kanade.presentation.seasonal.winter.recordWinterHatsuyomiIfNeeded(
                            uiPreferences = prefs,
                            title = title,
                            act = seasonState.act,
                            date = today,
                            debugOverride = seasonState.debugActOverride,
                        )
                    }
                },
                onPinHatsuyomiTitle = { chosenTitle ->
                    uiPreferences?.let { prefs ->
                        val clean = chosenTitle.trim()
                        if (clean.isBlank()) return@let
                        val seasonYear = resolveWinterYearForSeason(today)
                        prefs.winterHatsuyomiTitle().set(clean)
                        prefs.winterHatsuyomiEpochDay().set(today.toEpochDay())
                        prefs.winterHatsuyomiYear().set(seasonYear)
                        prefs.winterHatsuyomiDate().set(
                            eu.kanade.presentation.seasonal.winter.formatWinterHatsuyomiDate(
                                today,
                                isRussian = eu.kanade.presentation.seasonal.winter.isWinterRussianDefaultLocale(),
                            ),
                        )
                        addOwnedWinterRelics(prefs, WinterRelicKey.HATSUYOMI)
                    }
                },
                onResetHatsuyomi = {
                    uiPreferences?.let { prefs ->
                        prefs.winterHatsuyomiTitle().set("")
                        prefs.winterHatsuyomiDate().set("")
                        prefs.winterHatsuyomiEpochDay().set(0L)
                        prefs.winterHatsuyomiYear().set(0)
                    }
                },
                onSelectChimeTimbre = { timbreId ->
                    uiPreferences?.winterSecretChimeTimbre()?.set(timbreId)
                },
                onToggleAuroraSky = { enabled ->
                    uiPreferences?.winterAuroraSkyEnabled()?.set(enabled)
                },
                onToggleTriptychRing = { equipped ->
                    uiPreferences?.winterTriptychRingEquipped()?.set(equipped)
                },
                onToggleLauncherIcon = { enabled ->
                    scope.launch {
                        delay(180)
                        runCatching {
                            WinterLauncherIconManager.setWinterIconEnabled(context, enabled)
                            uiPreferences?.winterLauncherIconEnabled()?.set(enabled)
                        }
                    }
                },
                onToggleKotatsuPreset = { enabled ->
                    readerPreferences?.let { prefs ->
                        if (enabled) {
                            ReaderVisualPreset.KOTATSU_LIGHT.applyTo(prefs)
                        } else {
                            ReaderVisualPreset.ORIGINAL.applyTo(prefs)
                        }
                    }
                },
            )

            WinterNengajoDialogHost(
                visible = showFullNengajo,
                onDismiss = { showFullNengajo = false },
                overrideStats = stats,
            )
        }
    }
}
