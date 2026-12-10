package eu.kanade.presentation.more.settings.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.util.fastMap
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import eu.kanade.domain.base.BasePreferences
import eu.kanade.presentation.category.visualName
import eu.kanade.presentation.components.AuroraFrostCancel
import eu.kanade.presentation.components.AuroraFrostConfirm
import eu.kanade.presentation.components.AuroraFrostDialog
import eu.kanade.presentation.download.NovelDownloadThrottleSettingsDialog
import eu.kanade.presentation.more.settings.LocalSettingsUiStyle
import eu.kanade.presentation.more.settings.Preference
import eu.kanade.presentation.more.settings.SettingsUiStyle
import eu.kanade.presentation.more.settings.widget.DiscreteSliderPreferenceWidget
import eu.kanade.presentation.more.settings.widget.TriStateListDialog
import eu.kanade.tachiyomi.data.download.DownloadRetryPolicy
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableMap
import kotlinx.collections.immutable.toPersistentMap
import tachiyomi.domain.category.anime.interactor.GetAnimeCategories
import tachiyomi.domain.category.manga.interactor.GetMangaCategories
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.category.novel.interactor.GetNovelCategories
import tachiyomi.domain.category.novel.model.NovelCategory
import tachiyomi.domain.download.service.DownloadPreferences
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.components.OutlinedNumericChooser
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsStateWithLifecycle
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import tachiyomi.core.common.preference.Preference as PreferenceData

object SettingsDownloadScreen : SearchableSettings {

    @ReadOnlyComposable
    @Composable
    override fun getTitleRes() = MR.strings.pref_category_downloads

    @Composable
    override fun getPreferences(): List<Preference> {
        val getMangaCategories = remember { Injekt.get<GetMangaCategories>() }
        val allMangaCategories by getMangaCategories.subscribe().collectAsStateWithLifecycle(initialValue = emptyList())
        val getAnimeCategories = remember { Injekt.get<GetAnimeCategories>() }
        val allAnimeCategories by getAnimeCategories.subscribe().collectAsStateWithLifecycle(initialValue = emptyList())
        val getNovelCategories = remember { Injekt.get<GetNovelCategories>() }
        val allNovelCategories by getNovelCategories.subscribe().collectAsStateWithLifecycle(initialValue = emptyList())
        val downloadPreferences = remember { Injekt.get<DownloadPreferences>() }
        val basePreferences = remember { Injekt.get<BasePreferences>() }
        val speedLimit by downloadPreferences.downloadSpeedLimit().collectAsStateWithLifecycle()
        val downloadSlotsPref = downloadPreferences.numberOfDownloads()
        val downloadSlots by downloadSlotsPref.collectAsStateWithLifecycle()
        val pageConcurrencyPref = downloadPreferences.pageDownloadConcurrency()
        val pageConcurrency by pageConcurrencyPref.collectAsStateWithLifecycle()
        val novelConcurrencyPref = downloadPreferences.novelDownloadConcurrency()
        val novelConcurrency by novelConcurrencyPref.collectAsStateWithLifecycle()
        var currentSpeedLimit by remember { mutableIntStateOf(speedLimit) }
        var showDownloadLimitDialog by rememberSaveable { mutableStateOf(false) }
        var showNovelThrottleDialog by rememberSaveable { mutableStateOf(false) }
        if (showNovelThrottleDialog) {
            NovelDownloadThrottleSettingsDialog(
                onDismissRequest = { showNovelThrottleDialog = false },
                preferences = downloadPreferences,
            )
        }
        if (showDownloadLimitDialog) {
            DownloadLimitDialog(
                initialValue = currentSpeedLimit,
                onDismissRequest = { showDownloadLimitDialog = false },
                onValueChanged = {
                    currentSpeedLimit = it
                },
                onConfirm = {
                    downloadPreferences.downloadSpeedLimit().set(currentSpeedLimit)
                    showDownloadLimitDialog = false
                },
            )
        }
        return listOf(
            Preference.PreferenceItem.SwitchPreference(
                preference = downloadPreferences.downloadOnlyOverWifi(),
                title = stringResource(MR.strings.connected_to_wifi),
            ),
            Preference.PreferenceItem.TextPreference(
                title = stringResource(AYMR.strings.download_speed_limit),
                subtitle = if (speedLimit == 0) {
                    stringResource(MR.strings.off)
                } else {
                    "$speedLimit KiB/s"
                },
                onClick = { showDownloadLimitDialog = true },
            ),
            Preference.PreferenceItem.SwitchPreference(
                preference = downloadPreferences.saveChaptersAsCBZ(),
                title = stringResource(MR.strings.save_chapter_as_cbz),
            ),
            Preference.PreferenceItem.SwitchPreference(
                preference = downloadPreferences.splitTallImages(),
                title = stringResource(MR.strings.split_tall_images),
                subtitle = stringResource(MR.strings.split_tall_images_summary),
            ),
            getDiscreteDownloadSliderPreference(
                preference = downloadSlotsPref,
                value = downloadSlots,
                title = stringResource(AYMR.strings.pref_download_slots),
                helperText = stringResource(AYMR.strings.download_slots_info),
            ),
            getDiscreteDownloadSliderPreference(
                preference = pageConcurrencyPref,
                value = pageConcurrency,
                title = stringResource(AYMR.strings.pref_parallel_page_downloads),
                helperText = stringResource(AYMR.strings.parallel_page_downloads_info),
            ),
            getDiscreteDownloadSliderPreference(
                preference = novelConcurrencyPref,
                value = novelConcurrency,
                title = stringResource(AYMR.strings.pref_novel_parallel_chapter_downloads),
                helperText = stringResource(AYMR.strings.novel_parallel_chapter_downloads_info),
                max = 5,
            ),
            Preference.PreferenceItem.TextPreference(
                title = stringResource(AYMR.strings.novel_download_throttle_title),
                subtitle = stringResource(AYMR.strings.novel_download_throttle_summary),
                onClick = { showNovelThrottleDialog = true },
            ),
            getDeleteChaptersGroup(
                downloadPreferences = downloadPreferences,
                animeCategories = allAnimeCategories.toImmutableList(),
                mangaCategories = allMangaCategories.toImmutableList(),
                novelCategories = allNovelCategories.toCategoryList().toImmutableList(),
            ),
            getAutoDownloadGroup(
                downloadPreferences = downloadPreferences,
                allAnimeCategories = allAnimeCategories.toImmutableList(),
                allMangaCategories = allMangaCategories.toImmutableList(),
                allNovelCategories = allNovelCategories.toCategoryList().toImmutableList(),
            ),
            getDownloadAheadGroup(downloadPreferences = downloadPreferences),
            getDownloadRetryGroup(downloadPreferences = downloadPreferences),
            getExternalDownloaderGroup(
                downloadPreferences = downloadPreferences,
                basePreferences = basePreferences,
            ),
        )
    }

    @Composable
    private fun getDiscreteDownloadSliderPreference(
        preference: PreferenceData<Int>,
        value: Int,
        title: String,
        helperText: String,
        max: Int = 10,
    ): Preference.PreferenceItem.CustomPreference {
        return Preference.PreferenceItem.CustomPreference(
            title = title,
        ) {
            DiscreteSliderPreferenceWidget(
                title = title,
                value = value,
                valueRange = 1..max,
                helperText = helperText,
                onValueChange = { preference.set(it.coerceIn(1, max)) },
            )
        }
    }

    @Composable
    private fun getDeleteChaptersGroup(
        downloadPreferences: DownloadPreferences,
        animeCategories: ImmutableList<Category>,
        mangaCategories: ImmutableList<Category>,
        novelCategories: ImmutableList<Category>,
    ): Preference.PreferenceGroup {
        return Preference.PreferenceGroup(
            title = stringResource(AYMR.strings.pref_category_delete_chapters),
            preferenceItems = persistentListOf(
                Preference.PreferenceItem.SwitchPreference(
                    preference = downloadPreferences.removeAfterMarkedAsRead(),
                    title = stringResource(AYMR.strings.pref_remove_after_marked_as_read),
                ),
                Preference.PreferenceItem.ListPreference(
                    preference = downloadPreferences.removeAfterReadSlots(),
                    entries = persistentMapOf(
                        -1 to stringResource(MR.strings.disabled),
                        0 to stringResource(MR.strings.last_read_chapter),
                        1 to stringResource(MR.strings.second_to_last),
                        2 to stringResource(MR.strings.third_to_last),
                        3 to stringResource(MR.strings.fourth_to_last),
                        4 to stringResource(MR.strings.fifth_to_last),
                    ),
                    title = stringResource(AYMR.strings.pref_remove_after_read),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = downloadPreferences.removeBookmarkedChapters(),
                    title = stringResource(AYMR.strings.pref_remove_bookmarked_chapters),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = downloadPreferences.downloadFillermarkedItems(),
                    title = stringResource(AYMR.strings.pref_download_fillermarked_items),
                ),
                getExcludedAnimeCategoriesPreference(
                    downloadPreferences = downloadPreferences,
                    categories = { animeCategories },
                ),
                getExcludedNovelCategoriesPreference(
                    downloadPreferences = downloadPreferences,
                    categories = { novelCategories },
                ),
                getExcludedCategoriesPreference(
                    downloadPreferences = downloadPreferences,
                    categories = { mangaCategories },
                ),
            ),
        )
    }

    @Composable
    private fun getExcludedCategoriesPreference(
        downloadPreferences: DownloadPreferences,
        categories: () -> List<Category>,
    ): Preference.PreferenceItem.MultiSelectListPreference {
        return Preference.PreferenceItem.MultiSelectListPreference(
            preference = downloadPreferences.removeExcludeCategories(),
            entries = categories()
                .associate { it.id.toString() to it.visualName }
                .toImmutableMap(),
            title = stringResource(AYMR.strings.pref_remove_exclude_categories_manga),
        )
    }

    @Composable
    private fun getExcludedAnimeCategoriesPreference(
        downloadPreferences: DownloadPreferences,
        categories: () -> List<Category>,
    ): Preference.PreferenceItem.MultiSelectListPreference {
        return Preference.PreferenceItem.MultiSelectListPreference(
            preference = downloadPreferences.removeExcludeAnimeCategories(),
            entries = categories()
                .associate { it.id.toString() to it.visualName }
                .toImmutableMap(),
            title = stringResource(AYMR.strings.pref_remove_exclude_categories_anime),
        )
    }

    @Composable
    private fun getExcludedNovelCategoriesPreference(
        downloadPreferences: DownloadPreferences,
        categories: () -> List<Category>,
    ): Preference.PreferenceItem.MultiSelectListPreference {
        return Preference.PreferenceItem.MultiSelectListPreference(
            preference = downloadPreferences.removeExcludeNovelCategories(),
            entries = categories()
                .associate { it.id.toString() to it.visualName }
                .toImmutableMap(),
            title = stringResource(AYMR.strings.pref_remove_exclude_categories_novel),
        )
    }

    @Composable
    private fun getAutoDownloadGroup(
        downloadPreferences: DownloadPreferences,
        allAnimeCategories: ImmutableList<Category>,
        allMangaCategories: ImmutableList<Category>,
        allNovelCategories: ImmutableList<Category>,
    ): Preference.PreferenceGroup {
        val downloadNewEpisodesPref = downloadPreferences.downloadNewEpisodes()
        val downloadNewUnseenEpisodesOnlyPref = downloadPreferences.downloadNewUnseenEpisodesOnly()
        val downloadNewEpisodeCategoriesPref = downloadPreferences.downloadNewEpisodeCategories()
        val downloadNewEpisodeCategoriesExcludePref = downloadPreferences.downloadNewEpisodeCategoriesExclude()

        val downloadNewEpisodes by downloadNewEpisodesPref.collectAsStateWithLifecycle()

        val includedAnime by downloadNewEpisodeCategoriesPref.collectAsStateWithLifecycle()
        val excludedAnime by downloadNewEpisodeCategoriesExcludePref.collectAsStateWithLifecycle()
        var showAnimeDialog by rememberSaveable { mutableStateOf(false) }
        if (showAnimeDialog) {
            TriStateListDialog(
                title = stringResource(AYMR.strings.anime_categories),
                message = stringResource(MR.strings.pref_download_new_categories_details),
                items = allAnimeCategories,
                initialChecked = includedAnime.mapNotNull { id -> allAnimeCategories.find { it.id.toString() == id } },
                initialInversed = excludedAnime.mapNotNull { id -> allAnimeCategories.find { it.id.toString() == id } },
                itemLabel = { it.visualName },
                onDismissRequest = { showAnimeDialog = false },
                onValueChanged = { newIncluded, newExcluded ->
                    downloadNewEpisodeCategoriesPref.set(
                        newIncluded.fastMap { it.id.toString() }.toSet(),
                    )
                    downloadNewEpisodeCategoriesExcludePref.set(
                        newExcluded.fastMap { it.id.toString() }.toSet(),
                    )
                    showAnimeDialog = false
                },
            )
        }

        val downloadNewNovelChaptersPref = downloadPreferences.downloadNewNovelChapters()
        val downloadNewUnreadNovelChaptersOnlyPref = downloadPreferences.downloadNewUnreadNovelChaptersOnly()
        val downloadNewNovelChapterCategoriesPref = downloadPreferences.downloadNewNovelChapterCategories()
        val downloadNewNovelChapterCategoriesExcludePref =
            downloadPreferences.downloadNewNovelChapterCategoriesExclude()

        val downloadNewNovelChapters by downloadNewNovelChaptersPref.collectAsStateWithLifecycle()

        val includedNovel by downloadNewNovelChapterCategoriesPref.collectAsStateWithLifecycle()
        val excludedNovel by downloadNewNovelChapterCategoriesExcludePref.collectAsStateWithLifecycle()
        var showNovelDialog by rememberSaveable { mutableStateOf(false) }
        if (showNovelDialog) {
            TriStateListDialog(
                title = stringResource(AYMR.strings.novel_categories),
                message = stringResource(MR.strings.pref_download_new_categories_details),
                items = allNovelCategories,
                initialChecked = includedNovel.mapNotNull { id -> allNovelCategories.find { it.id.toString() == id } },
                initialInversed = excludedNovel.mapNotNull { id -> allNovelCategories.find { it.id.toString() == id } },
                itemLabel = { it.visualName },
                onDismissRequest = { showNovelDialog = false },
                onValueChanged = { newIncluded, newExcluded ->
                    downloadNewNovelChapterCategoriesPref.set(
                        newIncluded.fastMap { it.id.toString() }.toSet(),
                    )
                    downloadNewNovelChapterCategoriesExcludePref.set(
                        newExcluded.fastMap { it.id.toString() }.toSet(),
                    )
                    showNovelDialog = false
                },
            )
        }

        val downloadNewChaptersPref = downloadPreferences.downloadNewChapters()
        val downloadNewUnreadChaptersOnlyPref = downloadPreferences.downloadNewUnreadChaptersOnly()
        val downloadNewChapterCategoriesPref = downloadPreferences.downloadNewChapterCategories()
        val downloadNewChapterCategoriesExcludePref = downloadPreferences.downloadNewChapterCategoriesExclude()

        val downloadNewChapters by downloadNewChaptersPref.collectAsStateWithLifecycle()

        val included by downloadNewChapterCategoriesPref.collectAsStateWithLifecycle()
        val excluded by downloadNewChapterCategoriesExcludePref.collectAsStateWithLifecycle()
        var showDialog by rememberSaveable { mutableStateOf(false) }
        if (showDialog) {
            TriStateListDialog(
                title = stringResource(AYMR.strings.manga_categories),
                message = stringResource(MR.strings.pref_download_new_categories_details),
                items = allMangaCategories,
                initialChecked = included.mapNotNull { id -> allMangaCategories.find { it.id.toString() == id } },
                initialInversed = excluded.mapNotNull { id -> allMangaCategories.find { it.id.toString() == id } },
                itemLabel = { it.visualName },
                onDismissRequest = { showDialog = false },
                onValueChanged = { newIncluded, newExcluded ->
                    downloadNewChapterCategoriesPref.set(
                        newIncluded.fastMap { it.id.toString() }.toSet(),
                    )
                    downloadNewChapterCategoriesExcludePref.set(
                        newExcluded.fastMap { it.id.toString() }.toSet(),
                    )
                    showDialog = false
                },
            )
        }

        return Preference.PreferenceGroup(
            title = stringResource(MR.strings.pref_category_auto_download),
            preferenceItems = persistentListOf(
                Preference.PreferenceItem.SwitchPreference(
                    preference = downloadNewEpisodesPref,
                    title = stringResource(AYMR.strings.pref_download_new_episodes),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = downloadNewUnseenEpisodesOnlyPref,
                    title = stringResource(AYMR.strings.pref_download_new_unseen_episodes_only),
                    enabled = downloadNewEpisodes,
                ),
                Preference.PreferenceItem.TextPreference(
                    title = stringResource(AYMR.strings.anime_categories),
                    subtitle = getCategoriesLabel(
                        allCategories = allAnimeCategories,
                        included = includedAnime,
                        excluded = excludedAnime,
                    ),
                    enabled = downloadNewEpisodes,
                    onClick = { showAnimeDialog = true },
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = downloadNewNovelChaptersPref,
                    title = stringResource(AYMR.strings.pref_download_new_novel_chapters),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = downloadNewUnreadNovelChaptersOnlyPref,
                    title = stringResource(AYMR.strings.pref_download_new_unread_novel_chapters_only),
                    enabled = downloadNewNovelChapters,
                ),
                Preference.PreferenceItem.TextPreference(
                    title = stringResource(AYMR.strings.novel_categories),
                    subtitle = getCategoriesLabel(
                        allCategories = allNovelCategories,
                        included = includedNovel,
                        excluded = excludedNovel,
                    ),
                    enabled = downloadNewNovelChapters,
                    onClick = { showNovelDialog = true },
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = downloadNewChaptersPref,
                    title = stringResource(MR.strings.pref_download_new),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = downloadNewUnreadChaptersOnlyPref,
                    title = stringResource(MR.strings.pref_download_new_unread_chapters_only),
                    enabled = downloadNewChapters,
                ),
                Preference.PreferenceItem.TextPreference(
                    title = stringResource(AYMR.strings.manga_categories),
                    subtitle = getCategoriesLabel(
                        allCategories = allMangaCategories,
                        included = included,
                        excluded = excluded,
                    ),
                    enabled = downloadNewChapters,
                    onClick = { showDialog = true },
                ),
            ),
        )
    }

    @Composable
    private fun getDownloadAheadGroup(
        downloadPreferences: DownloadPreferences,
    ): Preference.PreferenceGroup {
        return Preference.PreferenceGroup(
            title = stringResource(MR.strings.download_ahead),
            preferenceItems = persistentListOf(
                Preference.PreferenceItem.ListPreference(
                    preference = downloadPreferences.autoDownloadWhileWatching(),
                    entries = listOf(0, 2, 3, 5, 10)
                        .associateWith {
                            if (it == 0) {
                                stringResource(MR.strings.disabled)
                            } else {
                                pluralStringResource(AYMR.plurals.next_unseen_episodes, count = it, it)
                            }
                        }
                        .toImmutableMap(),
                    title = stringResource(AYMR.strings.auto_download_while_watching),
                ),
                Preference.PreferenceItem.ListPreference(
                    preference = downloadPreferences.autoDownloadWhileReading(),
                    entries = listOf(0, 2, 3, 5, 10)
                        .associateWith {
                            if (it == 0) {
                                stringResource(MR.strings.disabled)
                            } else {
                                pluralStringResource(MR.plurals.next_unread_chapters, count = it, it)
                            }
                        }
                        .toImmutableMap(),
                    title = stringResource(MR.strings.auto_download_while_reading),
                ),
                Preference.PreferenceItem.InfoPreference(
                    stringResource(AYMR.strings.download_ahead_info),
                ),
            ),
        )
    }

    @Composable
    private fun getDownloadRetryGroup(
        downloadPreferences: DownloadPreferences,
    ): Preference.PreferenceGroup {
        val retryCount by downloadPreferences.downloadRetryCount().collectAsStateWithLifecycle()
        val offLabel = stringResource(MR.strings.off)
        return Preference.PreferenceGroup(
            title = stringResource(AYMR.strings.pref_download_retry_category),
            preferenceItems = persistentListOf(
                Preference.PreferenceItem.ListPreference(
                    preference = downloadPreferences.downloadRetryCount(),
                    entries = DownloadRetryPolicy.RETRY_COUNT_OPTIONS
                        .associateWith { count ->
                            if (count == 0) offLabel else count.toString()
                        }
                        .toImmutableMap(),
                    title = stringResource(AYMR.strings.pref_download_retry_count),
                ),
                Preference.PreferenceItem.ListPreference(
                    preference = downloadPreferences.downloadRetryDelaySeconds(),
                    entries = DownloadRetryPolicy.RETRY_DELAY_SECONDS_OPTIONS
                        .associateWith { seconds ->
                            stringResource(AYMR.strings.pref_download_retry_delay_seconds, seconds)
                        }
                        .toImmutableMap(),
                    title = stringResource(AYMR.strings.pref_download_retry_delay),
                    enabled = retryCount > 0,
                ),
                Preference.PreferenceItem.InfoPreference(
                    stringResource(AYMR.strings.pref_download_retry_info),
                ),
            ),
        )
    }

    @Composable
    private fun getExternalDownloaderGroup(
        downloadPreferences: DownloadPreferences,
        basePreferences: BasePreferences,
    ): Preference.PreferenceGroup {
        val useExternalDownloader = downloadPreferences.useExternalDownloader()
        val externalDownloaderPreference = downloadPreferences.externalDownloaderSelection()

        val pm = basePreferences.context.packageManager
        val installedPackages = pm.getInstalledPackages(0)
        val supportedDownloaders = installedPackages.filter {
            when (it.packageName) {
                "idm.internet.download.manager" -> true
                "idm.internet.download.manager.plus" -> true
                "idm.internet.download.manager.adm.lite" -> true
                "com.dv.adm" -> true
                else -> false
            }
        }
        val packageNames = supportedDownloaders.map { it.packageName }
        val packageNamesReadable = supportedDownloaders
            .map { pm.getApplicationLabel(it.applicationInfo!!).toString() }

        val packageNamesMap: Map<String, String> =
            mapOf("" to "None") + packageNames.zip(packageNamesReadable).toMap()

        return Preference.PreferenceGroup(
            title = stringResource(AYMR.strings.pref_category_external_downloader),
            preferenceItems = persistentListOf(
                Preference.PreferenceItem.SwitchPreference(
                    preference = useExternalDownloader,
                    title = stringResource(AYMR.strings.pref_use_external_downloader),
                ),
                Preference.PreferenceItem.ListPreference(
                    preference = externalDownloaderPreference,
                    entries = packageNamesMap.toPersistentMap(),
                    title = stringResource(AYMR.strings.pref_external_downloader_selection),
                ),
            ),
        )
    }

    @Composable
    private fun DownloadLimitDialog(
        initialValue: Int,
        onDismissRequest: () -> Unit,
        onValueChanged: (newValue: Int) -> Unit,
        onConfirm: () -> Unit,
    ) {
        val dialogContent: @Composable () -> Unit = {
            Column {
                Row(
                    modifier = Modifier
                        .padding(bottom = MaterialTheme.padding.medium)
                        .fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    OutlinedNumericChooser(
                        label = stringResource(AYMR.strings.download_speed_limit),
                        placeholder = "0",
                        suffix = "KiB/s",
                        value = initialValue,
                        step = 100,
                        min = 0,
                        onValueChanged = onValueChanged,
                    )
                }
                Text(text = stringResource(AYMR.strings.download_speed_limit_hint))
            }
        }

        if (LocalSettingsUiStyle.current == SettingsUiStyle.Aurora) {
            AuroraFrostDialog(
                onDismiss = onDismissRequest,
                title = stringResource(AYMR.strings.download_speed_limit),
                footer = {
                    AuroraFrostCancel(
                        label = stringResource(MR.strings.action_cancel),
                        onClick = onDismissRequest,
                    )
                    AuroraFrostConfirm(
                        label = stringResource(MR.strings.action_ok),
                        onClick = onConfirm,
                    )
                },
            ) {
                dialogContent()
            }
        } else {
            AlertDialog(
                onDismissRequest = onDismissRequest,
                title = { Text(stringResource(AYMR.strings.download_speed_limit)) },
                text = { dialogContent() },
                dismissButton = {
                    TextButton(onClick = onDismissRequest) {
                        Text(text = stringResource(MR.strings.action_cancel))
                    }
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            onConfirm()
                        },
                    ) {
                        Text(text = stringResource(MR.strings.action_ok))
                    }
                },
            )
        }
    }
}

private fun List<NovelCategory>.toCategoryList(): List<Category> {
    return map {
        Category(
            id = it.id,
            name = it.name,
            order = it.order,
            flags = it.flags,
            hidden = it.hidden,
            hiddenFromHomeHub = false,
        )
    }
}
