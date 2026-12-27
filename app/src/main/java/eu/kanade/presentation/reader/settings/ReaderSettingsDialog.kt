package eu.kanade.presentation.reader.settings

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import eu.kanade.presentation.components.AuroraFrostDialog
import eu.kanade.presentation.reader.components.AuroraReaderSheet
import eu.kanade.presentation.theme.AuroraTheme
import eu.kanade.tachiyomi.ui.reader.setting.ReaderSettingsScreenModel
import kotlinx.coroutines.launch
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.i18n.stringResource

/**
 * Aurora glass sheet for manga reader quick settings.
 */
@Composable
fun ReaderSettingsDialog(
    onDismissRequest: () -> Unit,
    onShowMenus: () -> Unit,
    onHideMenus: () -> Unit,
    screenModel: ReaderSettingsScreenModel,
) {
    val tabTitles = listOf(
        stringResource(MR.strings.pref_category_reading_mode),
        stringResource(MR.strings.pref_category_general),
        stringResource(MR.strings.reader_settings_tab_color),
    )
    val pagerState = rememberPagerState { tabTitles.size }
    val scope = rememberCoroutineScope()
    val pageMaxHeight = (LocalConfiguration.current.screenHeightDp * 0.62f).dp
    val peekController = remember(scope) { ReaderSliderPeekController(scope) }
    var activeHelp by remember { mutableStateOf<ReaderSettingHelp?>(null) }

    // Hide reader menus behind the settings sheet and restore them when it closes.
    DisposableEffect(Unit) {
        onHideMenus()
        onDispose {
            peekController.clear()
            onShowMenus()
        }
    }

    if (activeHelp != null) {
        val help = activeHelp!!
        AuroraFrostDialog(
            onDismiss = { activeHelp = null },
            title = help.title,
        ) {
            Text(
                text = help.body,
                style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 21.sp),
                color = AuroraTheme.colors.textPrimary,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }

    val chromeAlpha by animateFloatAsState(
        targetValue = if (peekController.isPeeking) 0f else 1f,
        animationSpec = tween(durationMillis = 150),
        label = "readerDialogChromeAlpha",
    )

    AuroraReaderSheet(
        onDismissRequest = {
            peekController.clear()
            onDismissRequest()
        },
        suppressGlassFx = peekController.isPeeking,
    ) {
        CompositionLocalProvider(
            LocalReaderSliderPeek provides peekController,
            LocalReaderSettingHelp provides { help -> activeHelp = help },
        ) {
            Column {
                Box(modifier = Modifier.graphicsLayer { alpha = chromeAlpha }) {
                    AuroraTabRow(
                        titles = tabTitles,
                        selectedIndex = pagerState.currentPage,
                        onSelect = {
                            if (!peekController.isPeeking) {
                                scope.launch { pagerState.animateScrollToPage(it) }
                            }
                        },
                    )
                }

                Text(
                    text = stringResource(AYMR.strings.reader_setting_help_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = AuroraTheme.colors.textSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer { alpha = chromeAlpha }
                        .padding(horizontal = 16.dp, vertical = 2.dp),
                )

                HorizontalPager(
                    modifier = Modifier.heightIn(max = pageMaxHeight),
                    state = pagerState,
                    userScrollEnabled = !peekController.isPeeking,
                    verticalAlignment = Alignment.Top,
                    beyondViewportPageCount = 0,
                ) { page ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = pageMaxHeight)
                            .padding(vertical = 8.dp)
                            .verticalScroll(
                                state = rememberScrollState(),
                                enabled = !peekController.isPeeking,
                            ),
                    ) {
                        when (page) {
                            0 -> ReadingModePage(screenModel)
                            1 -> GeneralPage(screenModel)
                            2 -> ColorFilterPage(screenModel)
                        }
                    }
                }
            }
        }
    }
}
