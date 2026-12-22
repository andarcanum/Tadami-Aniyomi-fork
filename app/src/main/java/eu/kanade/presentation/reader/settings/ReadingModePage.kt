package eu.kanade.presentation.reader.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import eu.kanade.domain.entries.manga.model.readerOrientation
import eu.kanade.domain.entries.manga.model.readingMode
import eu.kanade.tachiyomi.ui.reader.setting.ReaderOrientation
import eu.kanade.tachiyomi.ui.reader.setting.ReaderPreferences
import eu.kanade.tachiyomi.ui.reader.setting.ReaderSettingsScreenModel
import eu.kanade.tachiyomi.ui.reader.setting.ReadingMode
import eu.kanade.tachiyomi.ui.reader.viewer.webtoon.WebtoonViewer
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsStateWithLifecycle
import java.text.NumberFormat

@Composable
internal fun ColumnScope.ReadingModePage(screenModel: ReaderSettingsScreenModel) {
    val manga by screenModel.mangaFlow.collectAsStateWithLifecycle()
    val defaultReadingMode by screenModel.preferences.defaultReadingMode().collectAsStateWithLifecycle()
    val defaultOrientation by screenModel.preferences.defaultOrientationType().collectAsStateWithLifecycle()

    val storedReadingMode = remember(manga) {
        ReadingMode.fromPreference(manga?.readingMode?.toInt())
    }
    val storedOrientation = remember(manga) {
        ReaderOrientation.fromPreference(manga?.readerOrientation?.toInt())
    }
    // Recompute from manga + toggle helper so UI tracks flag writes.
    // Derived from manga flags so UI updates when override is toggled or modes change.
    val seriesOverrideEnabled = remember(storedReadingMode, storedOrientation) {
        storedReadingMode != ReadingMode.DEFAULT || storedOrientation != ReaderOrientation.DEFAULT
    }

    // Active values shown in the grids: series flags, auto-detected webtoon, or global defaults.
    val readingMode = remember(manga, defaultReadingMode, seriesOverrideEnabled) {
        if (seriesOverrideEnabled && storedReadingMode != ReadingMode.DEFAULT) {
            storedReadingMode
        } else {
            screenModel.resolvedReadingMode().takeIf { it != ReadingMode.DEFAULT }
                ?: ReadingMode.fromPreference(defaultReadingMode)
        }
    }
    val orientation = remember(manga, defaultOrientation, seriesOverrideEnabled) {
        if (seriesOverrideEnabled && storedOrientation != ReaderOrientation.DEFAULT) {
            storedOrientation
        } else {
            ReaderOrientation.fromPreference(defaultOrientation)
        }
    }

    // Novel-like scope control: series override vs global defaults.
    // Compact scope control: series title as the switch label, state folded into the subtitle.
    AuroraGlassSection(
        title = stringResource(MR.strings.pref_category_for_this_series),
        helpText = stringResource(AYMR.strings.reader_help_series_scope),
    ) {
        AuroraToggleRow(
            label = manga?.title ?: stringResource(MR.strings.reader_override_series),
            subtitle = if (seriesOverrideEnabled) {
                stringResource(MR.strings.reader_editing_series)
            } else {
                stringResource(MR.strings.reader_override_series_summary)
            },
            checked = seriesOverrideEnabled,
            onClick = { screenModel.onSetSeriesViewerOverride(!seriesOverrideEnabled) },
            helpText = stringResource(AYMR.strings.reader_help_series_scope),
        )
    }

    // Reading mode — exclude DEFAULT tile (scope is controlled by the toggle above).
    val modeOptions = remember {
        ReadingMode.entries.filter { it != ReadingMode.DEFAULT }
    }
    AuroraGlassSection(
        title = stringResource(MR.strings.pref_category_reading_mode),
        helpText = stringResource(AYMR.strings.reader_help_reading_mode),
    ) {
        modeOptions.chunked(2).forEach { rowModes ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 3.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                rowModes.forEach { mode ->
                    AuroraModeCard(
                        selected = mode == readingMode,
                        onClick = { screenModel.onChangeReadingMode(mode) },
                        label = stringResource(mode.stringRes),
                        painter = painterResource(mode.iconRes),
                        modifier = Modifier.weight(1f),
                    )
                }
                if (rowModes.size == 1) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }

    // Orientation — same: no DEFAULT tile; toggle owns scope.
    val orientationOptions = remember {
        ReaderOrientation.entries.filter { it != ReaderOrientation.DEFAULT }
    }
    AuroraGlassSection(
        title = stringResource(MR.strings.rotation_type),
        helpText = stringResource(AYMR.strings.reader_help_orientation),
    ) {
        orientationOptions.chunked(2).forEach { rowItems ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 3.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                rowItems.forEach { item ->
                    AuroraMiniOption(
                        selected = item == orientation,
                        onClick = { screenModel.onChangeOrientation(item) },
                        label = stringResource(item.stringRes),
                        icon = item.icon,
                        modifier = Modifier.weight(1f),
                    )
                }
                if (rowItems.size == 1) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }

    val viewer by screenModel.viewerFlow.collectAsStateWithLifecycle()
    if (viewer is WebtoonViewer) {
        WebtoonViewerSettings(screenModel, hasPageGaps = (viewer as WebtoonViewer).hasPageGaps)
    } else {
        PagerViewerSettings(screenModel)
    }

    AuroraGlassSection {
        AuroraToggleRow(
            label = stringResource(MR.strings.pref_save_long_page_position),
            pref = screenModel.preferences.saveLongPagePosition(),
            helpText = stringResource(AYMR.strings.reader_help_save_long_page_pos),
        )
    }
    Spacer(Modifier.height(8.dp))
}

@Composable
private fun TapZonesSection(
    selected: Int,
    onSelect: (Int) -> Unit,
    invertMode: ReaderPreferences.TappingInvertMode,
    onSelectInvertMode: (ReaderPreferences.TappingInvertMode) -> Unit,
    customZones: String,
    onCustomZonesChange: (String) -> Unit,
) {
    AuroraGlassSection(
        title = stringResource(MR.strings.pref_viewer_nav),
        helpText = stringResource(AYMR.strings.reader_help_tap_zones),
    ) {
        AuroraChipFlow {
            ReaderPreferences.TapZones.forEachIndexed { index, it ->
                AuroraChip(
                    selected = selected == index,
                    onClick = { onSelect(index) },
                    label = stringResource(it),
                )
            }
        }

        if (selected == 6) {
            ReaderTapZonesEditor(
                serializedActions = customZones,
                onSerializedActionsChange = onCustomZonesChange,
                modifier = Modifier.padding(top = 8.dp),
            )
        }

        if (selected != 5) {
            AuroraFieldLabel(
                text = stringResource(MR.strings.pref_read_with_tapping_inverted),
                helpText = stringResource(AYMR.strings.reader_help_tap_invert),
            )
            AuroraChipFlow {
                ReaderPreferences.TappingInvertMode.entries.forEach {
                    AuroraChip(
                        selected = it == invertMode,
                        onClick = { onSelectInvertMode(it) },
                        label = stringResource(it.titleRes),
                    )
                }
            }
        }
    }
}

@Composable
private fun ColumnScope.PagerViewerSettings(screenModel: ReaderSettingsScreenModel) {
    val navigationModePager by screenModel.preferences.navigationModePager().collectAsStateWithLifecycle()
    val pagerNavInverted by screenModel.preferences.pagerNavInverted().collectAsStateWithLifecycle()
    val customTapZonesPager by screenModel.preferences.customTapZoneActions().collectAsStateWithLifecycle()
    TapZonesSection(
        selected = navigationModePager,
        onSelect = screenModel.preferences.navigationModePager()::set,
        invertMode = pagerNavInverted,
        onSelectInvertMode = screenModel.preferences.pagerNavInverted()::set,
        customZones = customTapZonesPager,
        onCustomZonesChange = screenModel.preferences.customTapZoneActions()::set,
    )

    // Section: scaling.
    val imageScaleType by screenModel.preferences.imageScaleType().collectAsStateWithLifecycle()
    val zoomStart by screenModel.preferences.zoomStart().collectAsStateWithLifecycle()
    AuroraGlassSection(
        title = stringResource(MR.strings.pref_image_scale_type),
        helpText = stringResource(AYMR.strings.reader_help_scale_type),
    ) {
        AuroraChipFlow {
            ReaderPreferences.ImageScaleType.forEachIndexed { index, it ->
                AuroraChip(
                    selected = imageScaleType == index + 1,
                    onClick = { screenModel.preferences.imageScaleType().set(index + 1) },
                    label = stringResource(it),
                )
            }
        }
        AuroraFieldLabel(
            text = stringResource(MR.strings.pref_zoom_start),
            helpText = stringResource(AYMR.strings.reader_help_zoom_start),
        )
        AuroraChipFlow {
            ReaderPreferences.ZoomStart.forEachIndexed { index, it ->
                AuroraChip(
                    selected = zoomStart == index + 1,
                    onClick = { screenModel.preferences.zoomStart().set(index + 1) },
                    label = stringResource(it),
                )
            }
        }
    }

    // Section: pager toggles.
    val dualPageSplitPaged by screenModel.preferences.dualPageSplitPaged().collectAsStateWithLifecycle()
    val dualPageRotateToFit by screenModel.preferences.dualPageRotateToFit().collectAsStateWithLifecycle()
    val zoomLockEnabled by screenModel.preferences.zoomLockEnabled().collectAsStateWithLifecycle()
    val guidedPanelMode by screenModel.preferences.guidedPanelMode().collectAsStateWithLifecycle()
    val dualPageSmartGutter by screenModel.preferences.dualPageSmartGutter().collectAsStateWithLifecycle()
    AuroraGlassSection(title = stringResource(MR.strings.pager_viewer)) {
        AuroraToggleRow(
            label = stringResource(MR.strings.pref_crop_borders),
            pref = screenModel.preferences.cropBorders(),
            helpText = stringResource(AYMR.strings.reader_help_crop_borders),
        )
        AuroraToggleRow(
            label = stringResource(MR.strings.pref_zoom_dual_taps),
            pref = screenModel.preferences.enablePinchToZoom(),
            helpText = stringResource(AYMR.strings.reader_help_pinch_zoom),
        )
        val doubleTapZoomPercent by screenModel.preferences.doubleTapZoomScalePercent().collectAsStateWithLifecycle()
        AuroraFieldLabel(
            text = stringResource(AYMR.strings.pref_double_tap_zoom_scale),
            helpText = stringResource(AYMR.strings.reader_help_double_tap_scale),
        )
        AuroraChipFlow {
            listOf(150, 200, 250, 300).forEach { percent ->
                AuroraChip(
                    selected = doubleTapZoomPercent == percent,
                    onClick = { screenModel.preferences.doubleTapZoomScalePercent().set(percent) },
                    label = "${percent / 100}.${(percent % 100) / 10}x",
                )
            }
        }
        AuroraToggleRow(
            label = stringResource(AYMR.strings.pref_zoom_lock),
            subtitle = stringResource(AYMR.strings.pref_zoom_lock_summary),
            checked = zoomLockEnabled,
            onClick = { screenModel.preferences.zoomLockEnabled().set(!zoomLockEnabled) },
            helpText = stringResource(AYMR.strings.reader_help_zoom_lock),
        )
        AuroraToggleRow(
            label = stringResource(AYMR.strings.pref_guided_panel_mode),
            subtitle = stringResource(AYMR.strings.pref_guided_panel_mode_summary),
            checked = guidedPanelMode,
            onClick = { screenModel.preferences.guidedPanelMode().set(!guidedPanelMode) },
            helpText = stringResource(AYMR.strings.reader_help_guided_panel),
        )
        AuroraToggleRow(
            label = stringResource(MR.strings.pref_landscape_zoom),
            pref = screenModel.preferences.landscapeZoom(),
            helpText = stringResource(AYMR.strings.reader_help_landscape_zoom),
        )
        AuroraToggleRow(
            label = stringResource(MR.strings.pref_navigate_pan),
            pref = screenModel.preferences.navigateToPan(),
            helpText = stringResource(AYMR.strings.reader_help_navigate_pan),
        )
        // РЕШ-3 rewiring: the labels were bound to the wrong prefs - "Split wide pages" wrote
        // dualPageInvertPaged(), and the split-gated "Invert" row wrote dualPageRotateToFitInvert()
        // (duplicating the rotate-invert row below). That left dualPageSplitPaged() - the actual
        // split switch that gates the invert row - unreachable from the reader, and toggling
        // "split" silently flipped side inversion. Mirrors the webtoon section and
        // SettingsReaderScreen, including the split<->rotate mutual exclusion.
        AuroraToggleRow(
            label = stringResource(MR.strings.pref_dual_page_split),
            checked = dualPageSplitPaged,
            onClick = {
                val newValue = !dualPageSplitPaged
                screenModel.preferences.dualPageSplitPaged().set(newValue)
                if (newValue) screenModel.preferences.dualPageRotateToFit().set(false)
            },
            helpText = stringResource(AYMR.strings.reader_help_dual_split),
        )
        if (dualPageSplitPaged) {
            AuroraToggleRow(
                label = stringResource(MR.strings.pref_dual_page_invert),
                pref = screenModel.preferences.dualPageInvertPaged(),
                helpText = stringResource(AYMR.strings.reader_help_dual_invert),
            )
            AuroraToggleRow(
                label = stringResource(AYMR.strings.pref_dual_page_smart_gutter),
                subtitle = stringResource(AYMR.strings.pref_dual_page_smart_gutter_summary),
                checked = dualPageSmartGutter,
                onClick = { screenModel.preferences.dualPageSmartGutter().set(!dualPageSmartGutter) },
                helpText = stringResource(AYMR.strings.reader_help_dual_smart_gutter),
            )
        }
        AuroraToggleRow(
            label = stringResource(MR.strings.pref_page_rotate),
            checked = dualPageRotateToFit,
            onClick = {
                val newValue = !dualPageRotateToFit
                screenModel.preferences.dualPageRotateToFit().set(newValue)
                if (newValue) screenModel.preferences.dualPageSplitPaged().set(false)
            },
            helpText = stringResource(AYMR.strings.reader_help_page_rotate),
        )
        if (dualPageRotateToFit) {
            AuroraToggleRow(
                label = stringResource(MR.strings.pref_page_rotate_invert),
                pref = screenModel.preferences.dualPageRotateToFitInvert(),
                helpText = stringResource(AYMR.strings.reader_help_page_rotate_invert),
            )
        }
    }
}

@Composable
private fun ColumnScope.WebtoonViewerSettings(
    screenModel: ReaderSettingsScreenModel,
    hasPageGaps: Boolean,
) {
    val numberFormat = remember { NumberFormat.getPercentInstance() }

    val navigationModeWebtoon by screenModel.preferences.navigationModeWebtoon().collectAsStateWithLifecycle()
    val webtoonNavInverted by screenModel.preferences.webtoonNavInverted().collectAsStateWithLifecycle()
    val customTapZonesWebtoon by screenModel.preferences.customTapZoneActions().collectAsStateWithLifecycle()
    TapZonesSection(
        selected = navigationModeWebtoon,
        onSelect = screenModel.preferences.navigationModeWebtoon()::set,
        invertMode = webtoonNavInverted,
        onSelectInvertMode = screenModel.preferences.webtoonNavInverted()::set,
        customZones = customTapZonesWebtoon,
        onCustomZonesChange = screenModel.preferences.customTapZoneActions()::set,
    )

    // Section: webtoon layout and toggles.
    val webtoonSidePadding by screenModel.preferences.webtoonSidePadding().collectAsStateWithLifecycle()
    val storedPageGapDp by screenModel.preferences.webtoonPageGapDp().collectAsStateWithLifecycle()
    val webtoonPageGapDp = if (storedPageGapDp >= 0) {
        storedPageGapDp
    } else if (hasPageGaps) {
        15
    } else {
        0
    }
    val compactTransition by screenModel.preferences.webtoonCompactChapterTransition().collectAsStateWithLifecycle()
    val dualPageSplitWebtoon by screenModel.preferences.dualPageSplitWebtoon().collectAsStateWithLifecycle()
    val dualPageSmartGutterWebtoon by screenModel.preferences.dualPageSmartGutter().collectAsStateWithLifecycle()
    val dualPageRotateToFitWebtoon by screenModel.preferences.dualPageRotateToFitWebtoon().collectAsStateWithLifecycle()
    AuroraGlassSection(title = stringResource(MR.strings.webtoon_viewer)) {
        AuroraSliderRow(
            label = stringResource(MR.strings.pref_webtoon_side_padding),
            value = webtoonSidePadding,
            valueRange = ReaderPreferences.WEBTOON_PADDING_MIN..ReaderPreferences.WEBTOON_PADDING_MAX,
            valueText = numberFormat.format(webtoonSidePadding / 100f),
            onChange = {
                screenModel.preferences.webtoonSidePadding().set(it)
            },
            helpText = stringResource(AYMR.strings.reader_help_webtoon_side_padding),
        )
        AuroraSliderRow(
            label = stringResource(AYMR.strings.pref_webtoon_page_gap),
            value = webtoonPageGapDp,
            valueRange = 0..48,
            valueText = if (webtoonPageGapDp == 0) {
                stringResource(AYMR.strings.pref_webtoon_page_gap_zero)
            } else {
                "$webtoonPageGapDp dp"
            },
            onChange = {
                screenModel.preferences.webtoonPageGapDp().set(it)
            },
            helpText = stringResource(AYMR.strings.reader_help_webtoon_page_gap),
        )
        AuroraToggleRow(
            label = stringResource(AYMR.strings.pref_webtoon_compact_transition),
            subtitle = stringResource(AYMR.strings.pref_webtoon_compact_transition_summary),
            checked = compactTransition,
            onClick = { screenModel.preferences.webtoonCompactChapterTransition().set(!compactTransition) },
            helpText = stringResource(AYMR.strings.reader_help_webtoon_compact_transition),
        )
        AuroraToggleRow(
            label = stringResource(MR.strings.pref_crop_borders),
            pref = screenModel.preferences.cropBordersWebtoon(),
            helpText = stringResource(AYMR.strings.reader_help_crop_borders),
        )
        AuroraToggleRow(
            label = stringResource(MR.strings.pref_zoom_dual_taps),
            pref = screenModel.preferences.enablePinchToZoom(),
            helpText = stringResource(AYMR.strings.reader_help_pinch_zoom),
        )
        AuroraToggleRow(
            label = stringResource(MR.strings.pref_webtoon_smart_fit),
            pref = screenModel.preferences.webtoonSmartFit(),
            helpText = stringResource(AYMR.strings.reader_help_webtoon_smart_fit),
        )
        AuroraToggleRow(
            label = stringResource(MR.strings.pref_dual_page_split),
            pref = screenModel.preferences.dualPageSplitWebtoon(),
            helpText = stringResource(AYMR.strings.reader_help_dual_split),
        )
        if (dualPageSplitWebtoon) {
            AuroraToggleRow(
                label = stringResource(MR.strings.pref_dual_page_invert),
                pref = screenModel.preferences.dualPageInvertWebtoon(),
                helpText = stringResource(AYMR.strings.reader_help_dual_invert),
            )
            AuroraToggleRow(
                label = stringResource(AYMR.strings.pref_dual_page_smart_gutter),
                subtitle = stringResource(AYMR.strings.pref_dual_page_smart_gutter_summary),
                checked = dualPageSmartGutterWebtoon,
                onClick = { screenModel.preferences.dualPageSmartGutter().set(!dualPageSmartGutterWebtoon) },
                helpText = stringResource(AYMR.strings.reader_help_dual_smart_gutter),
            )
        }
        AuroraToggleRow(
            label = stringResource(MR.strings.pref_page_rotate),
            pref = screenModel.preferences.dualPageRotateToFitWebtoon(),
            helpText = stringResource(AYMR.strings.reader_help_page_rotate),
        )
        if (dualPageRotateToFitWebtoon) {
            AuroraToggleRow(
                label = stringResource(MR.strings.pref_page_rotate_invert),
                pref = screenModel.preferences.dualPageRotateToFitInvertWebtoon(),
                helpText = stringResource(AYMR.strings.reader_help_page_rotate_invert),
            )
        }
        AuroraToggleRow(
            label = stringResource(MR.strings.pref_double_tap_zoom),
            pref = screenModel.preferences.webtoonDoubleTapZoomEnabled(),
            helpText = stringResource(AYMR.strings.reader_help_webtoon_double_tap_zoom),
        )
        AuroraToggleRow(
            label = stringResource(MR.strings.pref_webtoon_disable_zoom_out),
            pref = screenModel.preferences.webtoonDisableZoomOut(),
            helpText = stringResource(AYMR.strings.reader_help_webtoon_disable_zoom_out),
        )
    }
}
