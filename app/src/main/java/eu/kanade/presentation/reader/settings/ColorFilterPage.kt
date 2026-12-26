package eu.kanade.presentation.reader.settings

import android.os.Build
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.graphics.alpha
import androidx.core.graphics.blue
import androidx.core.graphics.green
import androidx.core.graphics.red
import cafe.adriel.voyager.core.model.screenModelScope
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.presentation.theme.AuroraTheme
import eu.kanade.tachiyomi.ui.reader.setting.ReaderColorOverrides
import eu.kanade.tachiyomi.ui.reader.setting.ReaderColorTheme
import eu.kanade.tachiyomi.ui.reader.setting.ReaderLutBuiltins
import eu.kanade.tachiyomi.ui.reader.setting.ReaderLutCategory
import eu.kanade.tachiyomi.ui.reader.setting.ReaderLutLibrary
import eu.kanade.tachiyomi.ui.reader.setting.ReaderLutStorage
import eu.kanade.tachiyomi.ui.reader.setting.ReaderPreferences.Companion.ColorFilterMode
import eu.kanade.tachiyomi.ui.reader.setting.ReaderSettingsScreenModel
import eu.kanade.tachiyomi.ui.reader.setting.ReaderVisualPreset
import eu.kanade.tachiyomi.ui.reader.setting.ReaderVisualProfile
import eu.kanade.tachiyomi.ui.reader.setting.resolveReaderColorGrade
import eu.kanade.tachiyomi.ui.reader.viewer.webtoon.WebtoonViewer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import tachiyomi.core.common.preference.getAndSet
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import androidx.compose.runtime.collectAsState as collectFlowAsState

@Composable
internal fun ColumnScope.ColorFilterPage(screenModel: ReaderSettingsScreenModel) {
    val manga by screenModel.mangaFlow.collectFlowAsState()
    val viewer by screenModel.viewerFlow.collectFlowAsState()
    val mangaId = manga?.id
    val isWebtoon = viewer is WebtoonViewer
    val isEInk = AuroraTheme.colors.eInkProfile.isEnabled
    val chromeAlpha = rememberPeekChromeAlpha()

    val customBrightness by screenModel.preferences.customBrightness().collectAsState()
    val customBrightnessValue by screenModel.preferences.customBrightnessValue().collectAsState()
    val colorFilter by screenModel.preferences.colorFilter().collectAsState()
    val colorFilterValue by screenModel.preferences.colorFilterValue().collectAsState()
    val colorFilterMode by screenModel.preferences.colorFilterMode().collectAsState()
    val grayscale by screenModel.preferences.grayscale().collectAsState()
    val invertedColors by screenModel.preferences.invertedColors().collectAsState()
    val smartInvertColors by screenModel.preferences.smartInvertColors().collectAsState()
    val sharpening by screenModel.preferences.sharpening().collectAsState()
    val denoise by screenModel.preferences.denoise().collectAsState()
    val deband by screenModel.preferences.deband().collectAsState()
    val binarization by screenModel.preferences.binarization().collectAsState()
    val paperWhitePoint by screenModel.preferences.paperWhitePoint().collectAsState()
    val paperGammaContrast by screenModel.preferences.paperGammaContrast().collectAsState()
    val paperBlackPoint by screenModel.preferences.paperBlackPoint().collectAsState()
    val globalVibrance by screenModel.preferences.colorVibrance().collectAsState()
    val globalWarmth by screenModel.preferences.colorWarmth().collectAsState()
    val globalProtect by screenModel.preferences.colorProtectSkin().collectAsState()
    val colorDither by screenModel.preferences.colorDither().collectAsState()
    val wideColorGamut by screenModel.preferences.wideColorGamut().collectAsState()
    val colorOverridesRaw by screenModel.preferences.colorOverrides().collectAsState()
    val autoLevelsEnabled by screenModel.preferences.autoLevelsEnabled().collectAsState()
    val autoLevelsStrength by screenModel.preferences.autoLevelsStrength().collectAsState()
    val autoMonoDetect by screenModel.preferences.autoMonoDetect().collectAsState()
    val lutLibraryRaw by screenModel.preferences.lutLibrary().collectAsState()
    val globalLutId by screenModel.preferences.lutId().collectAsState()
    val globalLutStrength by screenModel.preferences.lutStrength().collectAsState()
    val supportsRenderEffects = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
    val context = LocalContext.current
    var lutErrorText by remember { mutableStateOf<String?>(null) }

    val customLutEntries = remember(lutLibraryRaw) { ReaderLutLibrary.decode(lutLibraryRaw) }
    val allLutEntries = remember(customLutEntries) { ReaderLutBuiltins.entries + customLutEntries }

    val overridesMap = remember(colorOverridesRaw) { ReaderColorOverrides.decode(colorOverridesRaw) }
    val hasSeriesOverride = mangaId != null && overridesMap.containsKey(mangaId)
    val globalProfile = remember(
        globalVibrance,
        globalWarmth,
        globalProtect,
        paperWhitePoint,
        paperGammaContrast,
        paperBlackPoint,
        sharpening,
        denoise,
        deband,
        binarization,
        grayscale,
        invertedColors,
        smartInvertColors,
        customBrightness,
        customBrightnessValue,
        colorFilter,
        colorFilterValue,
        colorFilterMode,
        globalLutId,
        globalLutStrength,
    ) {
        ReaderVisualProfile(
            vibrance = globalVibrance,
            warmth = globalWarmth,
            protect = globalProtect,
            whitePoint = paperWhitePoint,
            gamma = paperGammaContrast,
            blackPoint = paperBlackPoint,
            sharpening = sharpening,
            denoise = denoise,
            deband = deband,
            binarization = binarization,
            grayscale = grayscale,
            invertedColors = invertedColors,
            smartInvertColors = smartInvertColors,
            customBrightness = customBrightness,
            customBrightnessValue = customBrightnessValue,
            colorFilter = colorFilter,
            colorFilterValue = colorFilterValue,
            colorFilterMode = colorFilterMode,
            lutId = globalLutId,
            lutStrength = globalLutStrength,
        )
    }
    val effectiveProfile = remember(globalProfile, overridesMap, mangaId) {
        ReaderColorOverrides.resolveEffectiveProfile(globalProfile, overridesMap, mangaId)
    }
    val effectiveColor = remember(effectiveProfile) {
        effectiveProfile.toColorTheme()
    }
    val colorGrade = remember(
        effectiveColor,
        colorDither,
        effectiveProfile.binarization,
        effectiveProfile.grayscale,
        effectiveProfile.invertedColors,
        isEInk,
        supportsRenderEffects,
    ) {
        resolveReaderColorGrade(
            theme = effectiveColor,
            ditherPref = colorDither,
            binarization = effectiveProfile.binarization,
            grayscale = effectiveProfile.grayscale,
            invertedColors = effectiveProfile.invertedColors,
            isEInk = isEInk,
            isApi33Plus = supportsRenderEffects,
        )
    }
    val writeVisualProfile: (ReaderVisualProfile) -> Unit = { updated ->
        val activeOverrideId = mangaId?.takeIf { hasSeriesOverride }
        if (activeOverrideId != null) {
            screenModel.preferences.setColorOverride(activeOverrideId, ReaderColorTheme.fromProfile(updated))
        } else {
            val prefs = screenModel.preferences
            if (updated.vibrance != globalProfile.vibrance) prefs.colorVibrance().set(updated.vibrance)
            if (updated.warmth != globalProfile.warmth) prefs.colorWarmth().set(updated.warmth)
            if (updated.protect != globalProfile.protect) prefs.colorProtectSkin().set(updated.protect)
            if (updated.whitePoint != globalProfile.whitePoint) prefs.paperWhitePoint().set(updated.whitePoint)
            if (updated.gamma != globalProfile.gamma) prefs.paperGammaContrast().set(updated.gamma)
            if (updated.blackPoint != globalProfile.blackPoint) prefs.paperBlackPoint().set(updated.blackPoint)
            if (updated.sharpening != globalProfile.sharpening) prefs.sharpening().set(updated.sharpening)
            if (updated.denoise != globalProfile.denoise) prefs.denoise().set(updated.denoise)
            if (updated.deband != globalProfile.deband) prefs.deband().set(updated.deband)
            if (updated.binarization != globalProfile.binarization) prefs.binarization().set(updated.binarization)
            if (updated.grayscale != globalProfile.grayscale) prefs.grayscale().set(updated.grayscale)
            if (updated.invertedColors != globalProfile.invertedColors) {
                prefs.invertedColors().set(updated.invertedColors)
            }
            if (updated.smartInvertColors != globalProfile.smartInvertColors) {
                prefs.smartInvertColors().set(updated.smartInvertColors)
            }
            if (updated.customBrightness != globalProfile.customBrightness) {
                prefs.customBrightness().set(updated.customBrightness)
            }
            if (updated.customBrightnessValue != globalProfile.customBrightnessValue) {
                prefs.customBrightnessValue().set(updated.customBrightnessValue)
            }
            if (updated.colorFilter != globalProfile.colorFilter) prefs.colorFilter().set(updated.colorFilter)
            if (updated.colorFilterValue != globalProfile.colorFilterValue) {
                prefs.colorFilterValue().set(updated.colorFilterValue)
            }
            if (updated.colorFilterMode != globalProfile.colorFilterMode) {
                prefs.colorFilterMode().set(updated.colorFilterMode)
            }
            if (updated.lutId != globalProfile.lutId) {
                prefs.lutId().set(updated.lutId)
            }
            if (updated.lutStrength != globalProfile.lutStrength) {
                prefs.lutStrength().set(updated.lutStrength)
            }
        }
    }

    val lutPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val appContext = context.applicationContext
        screenModel.screenModelScope.launch {
            lutErrorText = null
            val displayName = withContext(Dispatchers.IO) {
                runCatching {
                    appContext.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                        ?.use { cursor ->
                            if (cursor.moveToFirst()) cursor.getString(0) else null
                        }
                }.getOrNull()
            } ?: "LUT"
            val result = withContext(Dispatchers.IO) {
                ReaderLutStorage.importFromUri(appContext, uri, displayName)
            }
            result.onSuccess { entry ->
                screenModel.preferences.lutLibrary().getAndSet { raw ->
                    ReaderLutLibrary.encode(ReaderLutLibrary.decode(raw) + entry)
                }
                val activeId = mangaId?.takeIf { screenModel.preferences.getColorOverride(it) != null }
                if (activeId != null) {
                    val fresh = screenModel.preferences.effectiveVisualProfile(activeId)
                    screenModel.preferences.setColorOverride(
                        activeId,
                        ReaderColorTheme.fromProfile(fresh.copy(lutId = entry.id)),
                    )
                } else {
                    screenModel.preferences.lutId().set(entry.id)
                }
            }.onFailure { err ->
                lutErrorText = err.message ?: "Invalid .cube file"
            }
        }
    }

    val activePreset = ReaderVisualPreset.detectActive(
        colorFilter = effectiveProfile.colorFilter,
        colorFilterValue = effectiveProfile.colorFilterValue,
        colorFilterMode = effectiveProfile.colorFilterMode,
        customBrightness = effectiveProfile.customBrightness,
        customBrightnessValue = effectiveProfile.customBrightnessValue,
        grayscale = effectiveProfile.grayscale,
        invertedColors = effectiveProfile.invertedColors,
        smartInvertColors = effectiveProfile.smartInvertColors,
        paperWhitePoint = effectiveProfile.whitePoint,
        paperGammaContrast = effectiveProfile.gamma,
        paperBlackPoint = effectiveProfile.blackPoint,
        sharpening = effectiveProfile.sharpening,
        denoise = effectiveProfile.denoise,
        binarization = effectiveProfile.binarization,
        vibrance = effectiveProfile.vibrance,
        warmth = effectiveProfile.warmth,
        protect = effectiveProfile.protect,
        deband = effectiveProfile.deband,
    )

    // Presets live at the top; dragging any slider reveals the real open page (Variant A).
    AuroraGlassSection(
        title = stringResource(AYMR.strings.aurora_reader_visual_presets),
        helpText = stringResource(AYMR.strings.reader_help_presets),
    ) {
        AuroraChipFlow {
            val kotatsuUnlocked = remember {
                runCatching { Injekt.get<UiPreferences>().winterKotatsuPresetUnlocked().get() }.getOrDefault(false)
            }
            ReaderVisualPreset.entries.forEach { preset ->
                if (preset == ReaderVisualPreset.KOTATSU_LIGHT && !kotatsuUnlocked) {
                    return@forEach
                }
                val labelRes = when (preset) {
                    ReaderVisualPreset.ORIGINAL -> AYMR.strings.aurora_reader_preset_original
                    ReaderVisualPreset.CRISP_SCAN -> AYMR.strings.aurora_reader_preset_crisp_scan
                    ReaderVisualPreset.WARM_PAPER -> AYMR.strings.aurora_reader_preset_warm_paper
                    ReaderVisualPreset.OLED_NIGHT -> AYMR.strings.aurora_reader_preset_oled_night
                    ReaderVisualPreset.AGED_SCAN -> AYMR.strings.aurora_reader_preset_aged_scan
                    ReaderVisualPreset.MANHWA_VIVID -> AYMR.strings.aurora_reader_preset_manhwa_vivid
                    ReaderVisualPreset.BW_INK_MASTER -> AYMR.strings.aurora_reader_preset_bw_ink_master
                    ReaderVisualPreset.KOTATSU_LIGHT -> AYMR.strings.winter_kotatsu_preset_title
                }
                AuroraChip(
                    selected = activePreset == preset,
                    onClick = { preset.applyTo(screenModel.preferences, mangaId = mangaId) },
                    label = stringResource(labelRes),
                )
            }
        }
    }

    AuroraGlassSection(
        title = stringResource(AYMR.strings.aurora_reader_color_title),
        helpText = stringResource(AYMR.strings.reader_help_vibrance),
    ) {
        if (mangaId != null) {
            AuroraToggleRow(
                label = stringResource(AYMR.strings.aurora_reader_color_series_override),
                checked = hasSeriesOverride,
                onClick = {
                    if (hasSeriesOverride) {
                        screenModel.preferences.removeColorOverride(mangaId)
                    } else {
                        screenModel.preferences.setColorOverride(
                            mangaId,
                            ReaderColorTheme.fromProfile(globalProfile),
                        )
                    }
                },
                subtitle = stringResource(
                    if (hasSeriesOverride) {
                        AYMR.strings.aurora_reader_color_series_override_on
                    } else {
                        AYMR.strings.aurora_reader_color_series_override_off
                    },
                ),
                helpText = stringResource(AYMR.strings.reader_help_color_override),
            )
        }

        if (!supportsRenderEffects) {
            Text(
                text = stringResource(AYMR.strings.aurora_reader_color_legacy_note),
                style = MaterialTheme.typography.bodySmall,
                color = AuroraTheme.colors.textSecondary,
                modifier = Modifier
                    .graphicsLayer { alpha = chromeAlpha }
                    .padding(horizontal = 16.dp, vertical = 4.dp),
            )
        } else if (colorGrade.colorGate) {
            Text(
                text = stringResource(
                    if (isEInk) {
                        AYMR.strings.aurora_reader_color_gate_eink
                    } else {
                        AYMR.strings.aurora_reader_color_gate_mode
                    },
                ),
                style = MaterialTheme.typography.bodySmall,
                color = AuroraTheme.colors.textSecondary,
                modifier = Modifier
                    .graphicsLayer { alpha = chromeAlpha }
                    .padding(horizontal = 16.dp, vertical = 4.dp),
            )
        }

        val colorControlsEnabled = if (supportsRenderEffects) !colorGrade.colorGate else !colorGrade.legacyGate
        AuroraSliderRow(
            label = stringResource(AYMR.strings.aurora_reader_color_vibrance),
            value = effectiveProfile.vibrance,
            valueRange = 0..100,
            enabled = colorControlsEnabled,
            onChange = { writeVisualProfile(effectiveProfile.copy(vibrance = it)) },
            helpText = stringResource(AYMR.strings.reader_help_vibrance),
        )

        if (supportsRenderEffects) {
            AuroraSliderRow(
                label = stringResource(AYMR.strings.aurora_reader_color_warmth),
                value = effectiveProfile.warmth,
                valueRange = -50..50,
                valueText = if (effectiveProfile.warmth >
                    0
                ) {
                    "+${effectiveProfile.warmth}"
                } else {
                    effectiveProfile.warmth.toString()
                },
                enabled = colorControlsEnabled,
                onChange = { writeVisualProfile(effectiveProfile.copy(warmth = it)) },
                helpText = stringResource(AYMR.strings.reader_help_warmth),
            )
            AuroraToggleRow(
                label = stringResource(AYMR.strings.aurora_reader_color_protect_skin),
                checked = effectiveProfile.protect,
                enabled = colorControlsEnabled,
                onClick = { writeVisualProfile(effectiveProfile.copy(protect = !effectiveProfile.protect)) },
                subtitle = stringResource(AYMR.strings.aurora_reader_color_protect_skin_summary),
                helpText = stringResource(AYMR.strings.reader_help_protect_skin),
            )
            AuroraToggleRow(
                label = stringResource(AYMR.strings.aurora_reader_color_dither),
                checked = colorDither,
                enabled = !isEInk && effectiveProfile.binarization == 0,
                onClick = { screenModel.preferences.colorDither().set(!colorDither) },
                subtitle = stringResource(AYMR.strings.aurora_reader_color_dither_summary),
                helpText = stringResource(AYMR.strings.reader_help_dither),
            )
            AuroraToggleRow(
                label = stringResource(AYMR.strings.aurora_reader_color_wcg),
                checked = wideColorGamut,
                enabled = !isEInk,
                onClick = { screenModel.preferences.wideColorGamut().set(!wideColorGamut) },
                subtitle = stringResource(AYMR.strings.aurora_reader_color_wcg_summary),
                helpText = stringResource(AYMR.strings.reader_help_wcg),
            )
            if (isWebtoon) {
                Text(
                    text = stringResource(AYMR.strings.aurora_reader_color_auto_webtoon_chapter_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = AuroraTheme.colors.textSecondary,
                    modifier = Modifier
                        .graphicsLayer { alpha = chromeAlpha }
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                )
            }
            val autoLevelsControlsEnabled = !isEInk && effectiveProfile.binarization == 0
            val autoMonoControlsEnabled = !isWebtoon && autoLevelsControlsEnabled
            AuroraToggleRow(
                label = stringResource(AYMR.strings.aurora_reader_color_auto_levels),
                checked = autoLevelsEnabled,
                enabled = autoLevelsControlsEnabled,
                onClick = { screenModel.preferences.autoLevelsEnabled().set(!autoLevelsEnabled) },
                subtitle = stringResource(AYMR.strings.aurora_reader_color_auto_levels_summary),
                helpText = stringResource(AYMR.strings.reader_help_auto_levels),
            )
            if (autoLevelsEnabled) {
                AuroraSliderRow(
                    label = stringResource(AYMR.strings.aurora_reader_color_auto_levels_strength),
                    value = autoLevelsStrength,
                    valueRange = 0..100,
                    valueText = "$autoLevelsStrength%",
                    enabled = autoLevelsControlsEnabled,
                    onChange = { screenModel.preferences.autoLevelsStrength().set(it) },
                    helpText = stringResource(AYMR.strings.reader_help_auto_levels_strength),
                )
            }
            AuroraToggleRow(
                label = stringResource(AYMR.strings.aurora_reader_color_auto_mono),
                checked = autoMonoDetect,
                enabled = autoMonoControlsEnabled && !hasSeriesOverride,
                onClick = { screenModel.preferences.autoMonoDetect().set(!autoMonoDetect) },
                subtitle = stringResource(
                    if (hasSeriesOverride) {
                        AYMR.strings.aurora_reader_color_auto_mono_override_note
                    } else {
                        AYMR.strings.aurora_reader_color_auto_mono_summary
                    },
                ),
                helpText = stringResource(AYMR.strings.reader_help_auto_mono),
            )
        }
    }

    if (supportsRenderEffects) {
        val selectedLut = allLutEntries.firstOrNull { it.id == effectiveProfile.lutId }
        val lutEnabled = !colorGrade.colorGate
        val universalLuts = remember { ReaderLutBuiltins.entries.filter { it.category == ReaderLutCategory.UNIVERSAL } }
        val colorLuts = remember { ReaderLutBuiltins.entries.filter { it.category == ReaderLutCategory.COLOR } }
        val bwLuts = remember { ReaderLutBuiltins.entries.filter { it.category == ReaderLutCategory.BW } }
        AuroraGlassSection(
            title = stringResource(AYMR.strings.reader_lut_section_title),
            helpText = stringResource(AYMR.strings.reader_help_lut_section),
        ) {
            if (!lutEnabled) {
                Text(
                    text = stringResource(
                        if (isEInk) {
                            AYMR.strings.aurora_reader_color_gate_eink
                        } else {
                            AYMR.strings.aurora_reader_color_gate_mode
                        },
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = AuroraTheme.colors.textSecondary,
                    modifier = Modifier
                        .graphicsLayer { alpha = chromeAlpha }
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                )
            }
            if (mangaId != null) {
                AuroraToggleRow(
                    label = stringResource(AYMR.strings.aurora_reader_color_series_override),
                    checked = hasSeriesOverride,
                    onClick = {
                        if (hasSeriesOverride) {
                            screenModel.preferences.removeColorOverride(mangaId)
                        } else {
                            screenModel.preferences.setColorOverride(
                                mangaId,
                                ReaderColorTheme.fromProfile(globalProfile),
                            )
                        }
                    },
                    subtitle = stringResource(
                        if (hasSeriesOverride) {
                            AYMR.strings.reader_lut_scope_series
                        } else {
                            AYMR.strings.reader_lut_scope_global
                        },
                    ),
                    helpText = stringResource(AYMR.strings.reader_help_color_override),
                )
            }
            AuroraChipFlow {
                AuroraChip(
                    selected = selectedLut == null,
                    onClick = { writeVisualProfile(effectiveProfile.copy(lutId = "")) },
                    label = stringResource(AYMR.strings.reader_lut_none),
                )
            }
            Text(
                text = stringResource(AYMR.strings.reader_lut_category_universal),
                style = MaterialTheme.typography.labelSmall,
                color = AuroraTheme.colors.textSecondary,
                modifier = Modifier
                    .graphicsLayer { alpha = chromeAlpha }
                    .padding(horizontal = 16.dp, vertical = 2.dp),
            )
            AuroraChipFlow {
                universalLuts.forEach { entry ->
                    AuroraChip(
                        selected = selectedLut?.id == entry.id,
                        onClick = { writeVisualProfile(effectiveProfile.copy(lutId = entry.id)) },
                        label = entry.name,
                    )
                }
            }
            Text(
                text = stringResource(AYMR.strings.reader_lut_category_color),
                style = MaterialTheme.typography.labelSmall,
                color = AuroraTheme.colors.textSecondary,
                modifier = Modifier
                    .graphicsLayer { alpha = chromeAlpha }
                    .padding(horizontal = 16.dp, vertical = 2.dp),
            )
            AuroraChipFlow {
                colorLuts.forEach { entry ->
                    AuroraChip(
                        selected = selectedLut?.id == entry.id,
                        onClick = { writeVisualProfile(effectiveProfile.copy(lutId = entry.id)) },
                        label = entry.name,
                    )
                }
            }
            Text(
                text = stringResource(AYMR.strings.reader_lut_category_bw),
                style = MaterialTheme.typography.labelSmall,
                color = AuroraTheme.colors.textSecondary,
                modifier = Modifier
                    .graphicsLayer { alpha = chromeAlpha }
                    .padding(horizontal = 16.dp, vertical = 2.dp),
            )
            AuroraChipFlow {
                bwLuts.forEach { entry ->
                    AuroraChip(
                        selected = selectedLut?.id == entry.id,
                        onClick = { writeVisualProfile(effectiveProfile.copy(lutId = entry.id)) },
                        label = entry.name,
                    )
                }
            }
            if (customLutEntries.isNotEmpty()) {
                Text(
                    text = stringResource(AYMR.strings.reader_lut_category_custom),
                    style = MaterialTheme.typography.labelSmall,
                    color = AuroraTheme.colors.textSecondary,
                    modifier = Modifier
                        .graphicsLayer { alpha = chromeAlpha }
                        .padding(horizontal = 16.dp, vertical = 2.dp),
                )
                AuroraChipFlow {
                    customLutEntries.forEach { entry ->
                        AuroraChip(
                            selected = selectedLut?.id == entry.id,
                            onClick = { writeVisualProfile(effectiveProfile.copy(lutId = entry.id)) },
                            label = "${entry.name} (${entry.size}³)",
                        )
                    }
                }
            }
            if (selectedLut != null) {
                AuroraSliderRow(
                    label = stringResource(AYMR.strings.reader_lut_strength),
                    value = effectiveProfile.lutStrength,
                    valueRange = 0..100,
                    valueText = "${effectiveProfile.lutStrength}%",
                    enabled = lutEnabled,
                    onChange = { writeVisualProfile(effectiveProfile.copy(lutStrength = it)) },
                    helpText = stringResource(AYMR.strings.reader_help_lut_strength),
                )
            }
            AuroraNavRow(
                label = stringResource(AYMR.strings.reader_lut_import),
                onClick = { lutPickerLauncher.launch(arrayOf("*/*")) },
                helpText = stringResource(AYMR.strings.reader_help_lut_import),
            )
            if (selectedLut != null && !selectedLut.isBuiltIn) {
                AuroraNavRow(
                    label = stringResource(AYMR.strings.reader_lut_delete),
                    onClick = {
                        val toDelete = selectedLut
                        screenModel.preferences.lutLibrary().getAndSet { raw ->
                            ReaderLutLibrary.encode(ReaderLutLibrary.decode(raw).filterNot { it.id == toDelete.id })
                        }
                        if (screenModel.preferences.lutId().get() == toDelete.id) {
                            screenModel.preferences.lutId().set("")
                        }
                        screenModel.preferences.colorOverrides().getAndSet { raw ->
                            val currentOverrides = ReaderColorOverrides.decode(raw)
                            if (currentOverrides.values.any { it.lutId == toDelete.id }) {
                                val cleaned = currentOverrides.mapValues { (_, theme) ->
                                    if (theme.lutId == toDelete.id) theme.copy(lutId = "") else theme
                                }
                                ReaderColorOverrides.encode(cleaned)
                            } else {
                                raw
                            }
                        }
                        val appContext = context.applicationContext
                        screenModel.screenModelScope.launch(Dispatchers.IO) {
                            ReaderLutStorage.delete(appContext, toDelete)
                        }
                    },
                    helpText = stringResource(AYMR.strings.reader_help_lut_delete),
                )
            }
            if (lutErrorText != null) {
                Text(
                    text = stringResource(AYMR.strings.reader_lut_import_error, lutErrorText.orEmpty()),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier
                        .graphicsLayer { alpha = chromeAlpha }
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                )
            }
        }
    }

    AuroraGlassSection(
        title = stringResource(MR.strings.custom_filter),
        helpText = stringResource(AYMR.strings.reader_help_color_filter),
    ) {
        AuroraToggleRow(
            label = stringResource(MR.strings.pref_custom_brightness),
            checked = effectiveProfile.customBrightness,
            onClick = {
                writeVisualProfile(effectiveProfile.copy(customBrightness = !effectiveProfile.customBrightness))
            },
            helpText = stringResource(AYMR.strings.reader_help_custom_brightness),
        )
        if (effectiveProfile.customBrightness) {
            AuroraSliderRow(
                label = stringResource(MR.strings.pref_custom_brightness),
                value = effectiveProfile.customBrightnessValue,
                valueRange = -75..100,
                onChange = { writeVisualProfile(effectiveProfile.copy(customBrightnessValue = it)) },
                helpText = stringResource(AYMR.strings.reader_help_custom_brightness),
            )
        }

        AuroraToggleRow(
            label = stringResource(MR.strings.pref_custom_color_filter),
            checked = effectiveProfile.colorFilter,
            onClick = {
                writeVisualProfile(effectiveProfile.copy(colorFilter = !effectiveProfile.colorFilter))
            },
            helpText = stringResource(AYMR.strings.reader_help_color_filter),
        )
        if (effectiveProfile.colorFilter) {
            val filterHelp = stringResource(AYMR.strings.reader_help_color_filter)
            AuroraSliderRow(
                label = stringResource(MR.strings.color_filter_r_value),
                value = effectiveProfile.colorFilterValue.red,
                valueRange = 0..255,
                onChange = { newRValue ->
                    writeVisualProfile(
                        effectiveProfile.copy(
                            colorFilterValue = getColorValue(
                                effectiveProfile.colorFilterValue,
                                newRValue,
                                RED_MASK,
                                16,
                            ),
                        ),
                    )
                },
                helpText = filterHelp,
            )
            AuroraSliderRow(
                label = stringResource(MR.strings.color_filter_g_value),
                value = effectiveProfile.colorFilterValue.green,
                valueRange = 0..255,
                onChange = { newGValue ->
                    writeVisualProfile(
                        effectiveProfile.copy(
                            colorFilterValue = getColorValue(
                                effectiveProfile.colorFilterValue,
                                newGValue,
                                GREEN_MASK,
                                8,
                            ),
                        ),
                    )
                },
                helpText = filterHelp,
            )
            AuroraSliderRow(
                label = stringResource(MR.strings.color_filter_b_value),
                value = effectiveProfile.colorFilterValue.blue,
                valueRange = 0..255,
                onChange = { newBValue ->
                    writeVisualProfile(
                        effectiveProfile.copy(
                            colorFilterValue = getColorValue(
                                effectiveProfile.colorFilterValue,
                                newBValue,
                                BLUE_MASK,
                                0,
                            ),
                        ),
                    )
                },
                helpText = filterHelp,
            )
            AuroraSliderRow(
                label = stringResource(MR.strings.color_filter_a_value),
                value = effectiveProfile.colorFilterValue.alpha,
                valueRange = 0..255,
                onChange = { newAValue ->
                    writeVisualProfile(
                        effectiveProfile.copy(
                            colorFilterValue = getColorValue(
                                effectiveProfile.colorFilterValue,
                                newAValue,
                                ALPHA_MASK,
                                24,
                            ),
                        ),
                    )
                },
                helpText = filterHelp,
            )

            AuroraFieldLabel(
                text = stringResource(MR.strings.pref_color_filter_mode),
                helpText = stringResource(AYMR.strings.reader_help_color_filter_mode),
            )
            AuroraChipFlow {
                ColorFilterMode.forEachIndexed { index, it ->
                    AuroraChip(
                        selected = effectiveProfile.colorFilterMode == index,
                        onClick = { writeVisualProfile(effectiveProfile.copy(colorFilterMode = index)) },
                        label = stringResource(it.first),
                    )
                }
            }
        }

        AuroraToggleRow(
            label = stringResource(MR.strings.pref_grayscale),
            checked = effectiveProfile.grayscale,
            onClick = { writeVisualProfile(effectiveProfile.copy(grayscale = !effectiveProfile.grayscale)) },
            helpText = stringResource(AYMR.strings.reader_help_grayscale),
        )
        AuroraToggleRow(
            label = stringResource(MR.strings.pref_inverted_colors),
            checked = effectiveProfile.invertedColors,
            onClick = { writeVisualProfile(effectiveProfile.copy(invertedColors = !effectiveProfile.invertedColors)) },
            helpText = stringResource(AYMR.strings.reader_help_inverted_colors),
        )
        if (effectiveProfile.invertedColors) {
            AuroraToggleRow(
                label = stringResource(AYMR.strings.pref_smart_invert_colors),
                checked = effectiveProfile.smartInvertColors,
                onClick = {
                    writeVisualProfile(effectiveProfile.copy(smartInvertColors = !effectiveProfile.smartInvertColors))
                },
                subtitle = stringResource(AYMR.strings.pref_smart_invert_colors_summary),
                helpText = stringResource(AYMR.strings.reader_help_smart_invert),
            )
        }
    }

    AuroraGlassSection(
        title = stringResource(AYMR.strings.aurora_reader_levels_title),
        helpText = stringResource(AYMR.strings.reader_help_white_point),
    ) {
        AuroraSliderRow(
            label = stringResource(AYMR.strings.pref_paper_white_point),
            value = effectiveProfile.whitePoint,
            valueRange = 0..100,
            valueText = "${effectiveProfile.whitePoint}%",
            onChange = { writeVisualProfile(effectiveProfile.copy(whitePoint = it)) },
            helpText = stringResource(AYMR.strings.reader_help_white_point),
        )
        AuroraSliderRow(
            label = stringResource(AYMR.strings.pref_paper_gamma_contrast),
            value = effectiveProfile.gamma,
            valueRange = -50..50,
            valueText = if (effectiveProfile.gamma >
                0
            ) {
                "+${effectiveProfile.gamma}"
            } else {
                effectiveProfile.gamma.toString()
            },
            onChange = { writeVisualProfile(effectiveProfile.copy(gamma = it)) },
            helpText = stringResource(AYMR.strings.reader_help_gamma),
        )
        AuroraSliderRow(
            label = stringResource(AYMR.strings.pref_paper_black_point),
            value = effectiveProfile.blackPoint,
            valueRange = 0..100,
            valueText = "${effectiveProfile.blackPoint}%",
            onChange = { writeVisualProfile(effectiveProfile.copy(blackPoint = it)) },
            helpText = stringResource(AYMR.strings.reader_help_black_point),
        )
    }

    if (supportsRenderEffects) {
        AuroraGlassSection(
            title = stringResource(AYMR.strings.aurora_reader_processing),
            helpText = stringResource(AYMR.strings.reader_help_sharpening),
        ) {
            AuroraSliderRow(
                label = stringResource(MR.strings.pref_sharpening),
                value = effectiveProfile.sharpening,
                valueRange = 0..100,
                onChange = { writeVisualProfile(effectiveProfile.copy(sharpening = it)) },
                helpText = stringResource(AYMR.strings.reader_help_sharpening),
            )
            AuroraSliderRow(
                label = stringResource(MR.strings.pref_denoise),
                value = effectiveProfile.denoise,
                valueRange = 0..100,
                onChange = { writeVisualProfile(effectiveProfile.copy(denoise = it)) },
                helpText = stringResource(AYMR.strings.reader_help_denoise),
            )
            AuroraSliderRow(
                label = stringResource(AYMR.strings.aurora_reader_color_deband),
                value = effectiveProfile.deband,
                valueRange = 0..100,
                enabled = !isEInk && effectiveProfile.binarization == 0,
                onChange = { writeVisualProfile(effectiveProfile.copy(deband = it)) },
                helpText = stringResource(AYMR.strings.reader_help_deband),
            )
            Text(
                text = stringResource(AYMR.strings.aurora_reader_color_deband_summary),
                style = MaterialTheme.typography.bodySmall,
                color = AuroraTheme.colors.textSecondary,
                modifier = Modifier
                    .graphicsLayer { alpha = chromeAlpha }
                    .padding(horizontal = 16.dp, vertical = 2.dp),
            )
            AuroraSliderRow(
                label = stringResource(MR.strings.pref_binarization),
                value = effectiveProfile.binarization,
                valueRange = 0..100,
                onChange = { writeVisualProfile(effectiveProfile.copy(binarization = it)) },
                helpText = stringResource(AYMR.strings.reader_help_binarization),
            )
        }
    }
    Spacer(Modifier.height(8.dp))
}

private fun getColorValue(currentColor: Int, color: Int, mask: Long, bitShift: Int): Int {
    return (color shl bitShift) or (currentColor and mask.inv().toInt())
}

private const val ALPHA_MASK: Long = 0xFF000000
private const val RED_MASK: Long = 0x00FF0000
private const val GREEN_MASK: Long = 0x0000FF00
private const val BLUE_MASK: Long = 0x000000FF
