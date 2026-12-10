package eu.kanade.tachiyomi.ui.browse.anime.source

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.TravelExplore
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cafe.adriel.voyager.core.model.rememberScreenModel
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.presentation.browse.anime.AnimeSourceOptionsDialog
import eu.kanade.presentation.browse.anime.AnimeSourceUiModel
import eu.kanade.presentation.browse.anime.AnimeSourcesScreen
import eu.kanade.presentation.browse.components.SourceUninstallConfirmDialog
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.components.TabContent
import eu.kanade.tachiyomi.ui.browse.anime.source.browse.BrowseAnimeSourcePagerScreen
import eu.kanade.tachiyomi.ui.browse.anime.source.globalsearch.GlobalAnimeSearchScreen
import eu.kanade.tachiyomi.ui.reels.ReelsFeedScreen
import eu.kanade.tachiyomi.util.system.LAST_USED_KEY
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.i18n.stringResource

@Composable
fun Screen.animeSourcesTab(): TabContent {
    val navigator = LocalNavigator.currentOrThrow
    val screenModel = rememberScreenModel { AnimeSourcesScreenModel() }
    val state by screenModel.state.collectAsStateWithLifecycle()

    return TabContent(
        titleRes = AYMR.strings.label_anime_sources,
        actions = persistentListOf(
            AppBar.Action(
                title = stringResource(MR.strings.action_global_search),
                icon = Icons.Filled.TravelExplore,
                onClick = { navigator.push(GlobalAnimeSearchScreen()) },
            ),
            AppBar.Action(
                title = stringResource(MR.strings.action_filter),
                icon = Icons.Filled.FilterList,
                onClick = { navigator.push(AnimeSourcesFilterScreen()) },
            ),
        ),
        content = { contentPadding, snackbarHostState ->
            AnimeSourcesScreen(
                state = state,
                contentPadding = contentPadding,
                onClickItem = { source, listing ->
                    if (source.isFeedSource) {
                        navigator.push(ReelsFeedScreen(source.id))
                    } else {
                        val sourceIds = if (state.pinnedItems.any { it.id == source.id } &&
                            !state.verticalPinnedLayout
                        ) {
                            state.pinnedItems.map { it.id }
                        } else {
                            var currentHeaderLang: String? = null
                            val groups = mutableMapOf<String, MutableList<Long>>()
                            state.items.forEach { uiModel ->
                                when (uiModel) {
                                    is AnimeSourceUiModel.Header -> {
                                        currentHeaderLang = uiModel.language
                                    }
                                    is AnimeSourceUiModel.Item -> {
                                        val lang = currentHeaderLang ?: ""
                                        groups.getOrPut(lang) { mutableListOf() }.add(uiModel.source.id)
                                    }
                                }
                            }
                            // BRM-15: a last-used source lives in the cross-language LAST_USED
                            // group - prefer the source's own LANGUAGE group for pager
                            // neighbors (manga etalon).
                            val foundEntry = groups.entries.firstOrNull { it.value.contains(source.id) }
                            when {
                                foundEntry == null -> listOf(source.id)
                                foundEntry.key == LAST_USED_KEY -> groups[source.lang] ?: listOf(source.id)
                                else -> foundEntry.value
                            }
                        }
                        navigator.push(BrowseAnimeSourcePagerScreen(source.id, sourceIds, listing.query))
                    }
                },
                onClickPin = screenModel::togglePin,
                onLongClickItem = screenModel::showSourceDialog,
                searchQuery = state.searchQuery,
                onChangeSearchQuery = screenModel::search,
                onToggleLanguage = screenModel::toggleLanguage,
            )

            when (val dialog = state.dialog) {
                is AnimeSourcesScreenModel.Dialog.Options -> {
                    val source = dialog.source
                    AnimeSourceOptionsDialog(
                        source = source,
                        onClickPin = {
                            screenModel.togglePin(source)
                            screenModel.closeDialog()
                        },
                        onClickDisable = {
                            screenModel.toggleSource(source)
                            screenModel.closeDialog()
                        },
                        onClickUninstall = {
                            screenModel.requestUninstall(source)
                        }.takeIf { dialog.canUninstall },
                        onDismiss = screenModel::closeDialog,
                    )
                }
                is AnimeSourcesScreenModel.Dialog.UninstallConfirm -> {
                    SourceUninstallConfirmDialog(
                        extensionName = dialog.extensionName,
                        sourceCount = dialog.sourceCount,
                        onConfirm = { screenModel.confirmUninstall(dialog.source) },
                        onDismiss = screenModel::closeDialog,
                    )
                }
                null -> Unit
            }

            val internalErrString = stringResource(MR.strings.internal_error)
            LaunchedEffect(Unit) {
                screenModel.events.collectLatest { event ->
                    when (event) {
                        AnimeSourcesScreenModel.Event.FailedFetchingSources -> {
                            launch { snackbarHostState.showSnackbar(internalErrString) }
                        }
                    }
                }
            }
        },
    )
}
