package eu.kanade.presentation.reader.settings

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DragHandle
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.theme.AuroraTheme
import eu.kanade.tachiyomi.ui.reader.setting.ReaderPreferences
import eu.kanade.tachiyomi.ui.reader.setting.ReaderSettingsScreenModel
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.LocalAppHaptics
import tachiyomi.presentation.core.util.collectAsState

private val themes = listOf(
    MR.strings.black_background to 1,
    MR.strings.gray_background to 2,
    MR.strings.white_background to 0,
    MR.strings.automatic_background to 3,
)

private val flashColors = listOf(
    MR.strings.pref_flash_style_black to ReaderPreferences.FlashColor.BLACK,
    MR.strings.pref_flash_style_white to ReaderPreferences.FlashColor.WHITE,
    MR.strings.pref_flash_style_white_black to ReaderPreferences.FlashColor.WHITE_BLACK,
)

@Composable
internal fun ColumnScope.GeneralPage(screenModel: ReaderSettingsScreenModel) {
    val readerTheme by screenModel.preferences.readerTheme().collectAsState()

    val flashPageState by screenModel.preferences.flashOnPageChange().collectAsState()

    val flashMillisPref = screenModel.preferences.flashDurationMillis()
    val flashMillis by flashMillisPref.collectAsState()

    val flashIntervalPref = screenModel.preferences.flashPageInterval()
    val flashInterval by flashIntervalPref.collectAsState()

    val flashColorPref = screenModel.preferences.flashColor()
    val flashColor by flashColorPref.collectAsState()

    var showNavigatorSettings by remember { mutableStateOf(false) }

    if (showNavigatorSettings) {
        NavigatorSettingsDialog(
            onDismissRequest = { showNavigatorSettings = false },
            screenModel = screenModel,
        )
    }

    // Section: display.
    AuroraGlassSection(title = stringResource(MR.strings.pref_category_display)) {
        AuroraFieldLabel(
            text = stringResource(MR.strings.pref_reader_theme),
            helpText = stringResource(AYMR.strings.reader_help_theme),
        )
        AuroraSegmentedRow(
            options = themes.map { stringResource(it.first) },
            selectedIndex = themes.indexOfFirst { it.second == readerTheme },
            onSelect = { screenModel.preferences.readerTheme().set(themes[it].second) },
        )
        val fullscreen by screenModel.preferences.fullscreen().collectAsState()
        AuroraToggleRow(
            label = stringResource(MR.strings.pref_fullscreen),
            pref = screenModel.preferences.fullscreen(),
            helpText = stringResource(AYMR.strings.reader_help_fullscreen),
        )
        // B-M5: was a one-shot fullscreen().get() in the condition - the cutout row never
        // appeared/disappeared when the toggle flipped until the dialog was reopened.
        if (screenModel.hasDisplayCutout && fullscreen) {
            AuroraToggleRow(
                label = stringResource(MR.strings.pref_cutout_short),
                pref = screenModel.preferences.cutoutShort(),
                helpText = stringResource(AYMR.strings.reader_help_cutout_short),
            )
        }
        AuroraToggleRow(
            label = stringResource(MR.strings.pref_keep_screen_on),
            pref = screenModel.preferences.keepScreenOn(),
            helpText = stringResource(AYMR.strings.reader_help_keep_screen_on),
        )
        AuroraToggleRow(
            label = stringResource(MR.strings.pref_show_page_number),
            pref = screenModel.preferences.showPageNumber(),
            helpText = stringResource(AYMR.strings.reader_help_show_page_number),
        )
        AuroraToggleRow(
            label = stringResource(MR.strings.pref_show_reading_time_left),
            pref = screenModel.preferences.showReadingTimeLeft(),
            helpText = stringResource(AYMR.strings.reader_help_show_reading_time),
        )
        val showThinProgressBar by screenModel.preferences.showThinProgressBar().collectAsState()
        AuroraToggleRow(
            label = stringResource(AYMR.strings.pref_reader_thin_progress_bar),
            subtitle = stringResource(AYMR.strings.pref_reader_thin_progress_bar_summary),
            checked = showThinProgressBar,
            onClick = { screenModel.preferences.showThinProgressBar().set(!showThinProgressBar) },
            helpText = stringResource(AYMR.strings.reader_help_thin_progress_bar),
        )
    }

    // Section: reading behavior.
    val joinDoublePages by screenModel.preferences.joinDoublePages().collectAsState()
    AuroraGlassSection(title = stringResource(MR.strings.pref_category_reading)) {
        AuroraToggleRow(
            label = stringResource(MR.strings.pref_auto_webtoon_mode),
            pref = screenModel.preferences.useAutoWebtoon(),
            helpText = stringResource(AYMR.strings.reader_help_auto_webtoon),
        )
        AuroraToggleRow(
            label = stringResource(MR.strings.pref_read_with_long_tap),
            pref = screenModel.preferences.readWithLongTap(),
            helpText = stringResource(AYMR.strings.reader_help_long_tap),
        )
        val volumeKeysAdjustAutoScroll by screenModel.preferences.volumeKeysAdjustAutoScroll().collectAsState()
        AuroraToggleRow(
            label = stringResource(AYMR.strings.pref_volume_keys_adjust_auto_scroll),
            subtitle = stringResource(AYMR.strings.pref_volume_keys_adjust_auto_scroll_summary),
            checked = volumeKeysAdjustAutoScroll,
            onClick = {
                screenModel.preferences.volumeKeysAdjustAutoScroll().set(!volumeKeysAdjustAutoScroll)
            },
            helpText = stringResource(AYMR.strings.reader_help_volume_auto_scroll),
        )
        val chapterChangeHaptics by screenModel.preferences.chapterChangeHaptics().collectAsState()
        AuroraToggleRow(
            label = stringResource(AYMR.strings.pref_chapter_change_haptics),
            subtitle = stringResource(AYMR.strings.pref_chapter_change_haptics_summary),
            checked = chapterChangeHaptics,
            onClick = {
                screenModel.preferences.chapterChangeHaptics().set(!chapterChangeHaptics)
            },
            helpText = stringResource(AYMR.strings.reader_help_chapter_haptics),
        )
        val edgeTapGuardDp by screenModel.preferences.edgeTapGuardDp().collectAsState()
        AuroraFieldLabel(
            text = stringResource(AYMR.strings.pref_edge_tap_guard),
            helpText = stringResource(AYMR.strings.reader_help_edge_tap_guard),
        )
        AuroraChipFlow {
            listOf(0, 12, 20, 28).forEach { dp ->
                val chipLabel = if (dp == 0) {
                    stringResource(AYMR.strings.pref_edge_tap_guard_off)
                } else {
                    "$dp dp"
                }
                AuroraChip(
                    selected = edgeTapGuardDp == dp,
                    onClick = { screenModel.preferences.edgeTapGuardDp().set(dp) },
                    label = chipLabel,
                )
            }
        }
        AuroraToggleRow(
            label = stringResource(MR.strings.pref_always_show_chapter_transition),
            pref = screenModel.preferences.alwaysShowChapterTransition(),
            helpText = stringResource(AYMR.strings.reader_help_always_chapter_transition),
        )
        AuroraToggleRow(
            label = stringResource(MR.strings.pref_reader_finale_card),
            pref = screenModel.preferences.showFinaleCard(),
            helpText = stringResource(AYMR.strings.reader_help_finale_card),
        )
        AuroraToggleRow(
            label = stringResource(MR.strings.pref_page_transitions),
            pref = screenModel.preferences.pageTransitions(),
            helpText = stringResource(AYMR.strings.reader_help_page_transitions),
        )
        AuroraToggleRow(
            label = stringResource(MR.strings.pref_join_double_pages),
            pref = screenModel.preferences.joinDoublePages(),
            helpText = stringResource(AYMR.strings.reader_help_join_double_pages),
        )
        if (joinDoublePages) {
            AuroraToggleRow(
                label = stringResource(MR.strings.pref_shift_double_pages),
                pref = screenModel.preferences.shiftDoublePages(),
                helpText = stringResource(AYMR.strings.reader_help_shift_double_pages),
            )
        }
    }

    // Section: top toolbar action buttons only.
    AuroraGlassSection(title = stringResource(AYMR.strings.reader_toolbar_heading)) {
        AuroraToggleRow(
            label = stringResource(AYMR.strings.reader_toolbar_show_webview),
            pref = screenModel.preferences.showToolbarWebViewButton(),
            helpText = stringResource(AYMR.strings.reader_help_toolbar_webview),
        )
        AuroraToggleRow(
            label = stringResource(AYMR.strings.reader_toolbar_show_share),
            pref = screenModel.preferences.showToolbarShareButton(),
            helpText = stringResource(AYMR.strings.reader_help_toolbar_share),
        )
    }

    // Section: page slider / scrollbar — separate from toolbar (own studio panel).
    val navigatorScrubPreview by screenModel.preferences.navigatorScrubPreview().collectAsState()
    AuroraGlassSection(title = stringResource(MR.strings.pref_navigator_settings)) {
        AuroraNavRow(
            label = stringResource(MR.strings.action_settings),
            onClick = { showNavigatorSettings = true },
            helpText = stringResource(AYMR.strings.reader_help_navigator_settings),
        )
        AuroraToggleRow(
            label = stringResource(AYMR.strings.pref_navigator_scrub_preview),
            subtitle = stringResource(AYMR.strings.pref_navigator_scrub_preview_summary),
            checked = navigatorScrubPreview,
            onClick = { screenModel.preferences.navigatorScrubPreview().set(!navigatorScrubPreview) },
            helpText = stringResource(AYMR.strings.reader_help_navigator_scrub_preview),
        )
    }

    val bottomBarButtonsOrder by screenModel.preferences.bottomBarButtonsOrder().collectAsState()

    val defaultOrder = remember {
        listOf("reading_mode", "orientation", "crop_borders", "chapter_list", "settings")
    }

    // B-M6: the order list is built ONCE from the initial pref value. It used to be keyed on
    // bottomBarButtonsOrder while the drag callback wrote the pref on EVERY move - each write
    // recreated the SnapshotStateList under the live reorder gesture (index churn and drag
    // jitter; a stale-index removeAt could land out of bounds). The drag callback's pref write
    // no longer feeds back into list identity.
    val orderListState = remember {
        val list = bottomBarButtonsOrder.split(",").filter { it.isNotBlank() && it in defaultOrder }.toMutableList()
        defaultOrder.forEach { if (it !in list) list.add(it) }
        list.toMutableStateList()
    }

    val updateOrder = { newList: List<String> ->
        screenModel.preferences.bottomBarButtonsOrder().set(newList.joinToString(","))
    }

    // Section: bottom bar actions (reorderable).
    val bottomBarHelp = stringResource(AYMR.strings.reader_help_bottom_bar)
    AuroraGlassSection(
        title = stringResource(MR.strings.pref_bottom_bar),
        helpText = bottomBarHelp,
    ) {
        val chromeAlpha = rememberPeekChromeAlpha()
        val lazyListState = rememberLazyListState()
        val reorderableState = rememberReorderableLazyListState(lazyListState) { from, to ->
            val item = orderListState.removeAt(from.index)
            orderListState.add(to.index, item)
            updateOrder(orderListState)
        }

        LazyColumn(
            state = lazyListState,
            modifier = Modifier
                .fillMaxWidth()
                .height(240.dp)
                .graphicsLayer { alpha = chromeAlpha },
            userScrollEnabled = false,
        ) {
            items(
                items = orderListState,
                key = { it },
            ) { buttonId ->
                ReorderableItem(reorderableState, buttonId) { isDragging ->
                    val label = when (buttonId) {
                        "reading_mode" -> stringResource(MR.strings.pref_bottom_bar_show_reading_mode)
                        "orientation" -> stringResource(MR.strings.pref_bottom_bar_show_orientation)
                        "crop_borders" -> stringResource(MR.strings.pref_bottom_bar_show_crop_borders)
                        "chapter_list" -> stringResource(MR.strings.pref_bottom_bar_show_chapter_list)
                        "settings" -> stringResource(MR.strings.pref_bottom_bar_show_settings)
                        else -> ""
                    }
                    val pref = when (buttonId) {
                        "reading_mode" -> screenModel.preferences.showBottomBarReadingMode()
                        "orientation" -> screenModel.preferences.showBottomBarOrientation()
                        "crop_borders" -> screenModel.preferences.showBottomBarCropBorders()
                        "chapter_list" -> screenModel.preferences.showBottomBarChapterList()
                        "settings" -> screenModel.preferences.showBottomBarSettings()
                        else -> null
                    }
                    if (pref != null) {
                        val checked by pref.collectAsState()
                        BottomBarReorderItem(
                            modifier = Modifier.animateItem(),
                            label = label,
                            checked = checked,
                            onCheckedChange = { pref.set(!checked) },
                            dragHandleModifier = Modifier.draggableHandle(),
                            helpText = bottomBarHelp,
                        )
                    }
                }
            }
        }
    }

    // Section: decoder & tile memory (Phase 5.3).
    val hardwareTiles by screenModel.preferences.hardwareTilesEnabled().collectAsState()
    val rgb565Tiles by screenModel.preferences.rgb565ForGrayscale().collectAsState()
    val pauseShadersOnFling by screenModel.preferences.pauseShadersOnFling().collectAsState()
    val decoderThreads by screenModel.preferences.decoderThreadCount().collectAsState()
    AuroraGlassSection(title = stringResource(AYMR.strings.aurora_reader_decoder_section)) {
        AuroraToggleRow(
            label = stringResource(AYMR.strings.pref_reader_hardware_tiles),
            subtitle = stringResource(AYMR.strings.pref_reader_hardware_tiles_summary),
            checked = hardwareTiles,
            onClick = { screenModel.preferences.hardwareTilesEnabled().set(!hardwareTiles) },
            helpText = stringResource(AYMR.strings.reader_help_hardware_tiles),
        )
        AuroraToggleRow(
            label = stringResource(AYMR.strings.pref_reader_rgb565_tiles),
            subtitle = stringResource(AYMR.strings.pref_reader_rgb565_tiles_summary),
            checked = rgb565Tiles,
            onClick = { screenModel.preferences.rgb565ForGrayscale().set(!rgb565Tiles) },
            helpText = stringResource(AYMR.strings.reader_help_rgb565_tiles),
        )
        AuroraToggleRow(
            label = stringResource(AYMR.strings.pref_reader_pause_shaders_on_fling),
            subtitle = stringResource(AYMR.strings.pref_reader_pause_shaders_on_fling_summary),
            checked = pauseShadersOnFling,
            onClick = { screenModel.preferences.pauseShadersOnFling().set(!pauseShadersOnFling) },
            helpText = stringResource(AYMR.strings.reader_help_pause_shaders_fling),
        )
        AuroraFieldLabel(
            text = stringResource(AYMR.strings.pref_reader_decoder_threads),
            helpText = stringResource(AYMR.strings.reader_help_decoder_threads),
        )
        AuroraChipFlow {
            listOf(0, 2, 4, 6).forEach { count ->
                val chipLabel = if (count == 0) {
                    stringResource(AYMR.strings.pref_reader_decoder_threads_auto)
                } else {
                    stringResource(AYMR.strings.pref_reader_decoder_threads_count, count)
                }
                AuroraChip(
                    selected = decoderThreads == count,
                    onClick = { screenModel.preferences.decoderThreadCount().set(count) },
                    label = chipLabel,
                )
            }
        }
    }

    // Section: E-Ink.
    AuroraGlassSection(title = stringResource(MR.strings.pref_category_eink)) {
        AuroraToggleRow(
            label = stringResource(MR.strings.pref_flash_page),
            pref = screenModel.preferences.flashOnPageChange(),
            helpText = stringResource(AYMR.strings.reader_help_eink_flash),
        )
        if (flashPageState) {
            AuroraSliderRow(
                label = stringResource(MR.strings.pref_flash_duration),
                value = flashMillis / ReaderPreferences.MILLI_CONVERSION,
                valueRange = 1..15,
                valueText = stringResource(MR.strings.pref_flash_duration_summary, flashMillis),
                onChange = { flashMillisPref.set(it * ReaderPreferences.MILLI_CONVERSION) },
                helpText = stringResource(AYMR.strings.reader_help_eink_flash_duration),
            )
            AuroraSliderRow(
                label = stringResource(MR.strings.pref_flash_page_interval),
                value = flashInterval,
                valueRange = 1..10,
                valueText = pluralStringResource(MR.plurals.pref_pages, flashInterval, flashInterval),
                onChange = {
                    flashIntervalPref.set(it)
                },
                helpText = stringResource(AYMR.strings.reader_help_eink_flash_interval),
            )
            AuroraFieldLabel(
                text = stringResource(MR.strings.pref_flash_with),
                helpText = stringResource(AYMR.strings.reader_help_eink_flash_color),
            )
            AuroraChipFlow {
                flashColors.forEach { (labelRes, value) ->
                    AuroraChip(
                        selected = flashColor == value,
                        onClick = { flashColorPref.set(value) },
                        label = stringResource(labelRes),
                    )
                }
            }
        }
    }
    Spacer(Modifier.height(8.dp))
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BottomBarReorderItem(
    label: String,
    checked: Boolean,
    onCheckedChange: () -> Unit,
    dragHandleModifier: Modifier,
    helpText: String? = null,
    modifier: Modifier = Modifier,
) {
    val appHaptics = LocalAppHaptics.current
    val showHelp = LocalReaderSettingHelp.current
    val haptics = LocalHapticFeedback.current
    Row(
        modifier = modifier
            .combinedClickable(
                onClick = {
                    appHaptics.tap()
                    onCheckedChange()
                },
                onLongClick = if (!helpText.isNullOrBlank() && showHelp != null) {
                    {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        showHelp(ReaderSettingHelp(title = label, body = helpText))
                    }
                } else {
                    null
                },
            )
            .fillMaxWidth()
            .padding(
                horizontal = 16.dp,
                vertical = 8.dp,
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.weight(1f),
        ) {
            Checkbox(
                checked = checked,
                onCheckedChange = null,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = AuroraTheme.colors.textPrimary,
            )
        }
        Icon(
            imageVector = Icons.Outlined.DragHandle,
            contentDescription = null,
            tint = AuroraTheme.colors.textSecondary,
            modifier = dragHandleModifier.padding(horizontal = 8.dp),
        )
    }
}
