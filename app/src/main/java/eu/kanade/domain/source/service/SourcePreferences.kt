package eu.kanade.domain.source.service

import eu.kanade.domain.source.interactor.SetMigrateSorting
import eu.kanade.domain.source.model.IncognitoPolicy
import eu.kanade.tachiyomi.util.system.LocaleHelper
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.core.common.preference.getEnum
import tachiyomi.domain.library.model.LibraryDisplayMode

class SourcePreferences(
    private val preferenceStore: PreferenceStore,
) {

    enum class MigrationStrategy {
        FIRST_SOURCE,
        MOST_CHAPTERS,
    }

    // Common options

    fun sourceDisplayMode() = preferenceStore.getObject(
        "pref_display_mode_catalogue",
        LibraryDisplayMode.default,
        LibraryDisplayMode.Serializer::serialize,
        LibraryDisplayMode.Serializer::deserialize,
    )

    fun enabledLanguages() = preferenceStore.getStringSet(
        "source_languages",
        LocaleHelper.getDefaultEnabledLanguages(),
    )

    fun showNsfwSource() = preferenceStore.getBoolean("show_nsfw_source", true)

    fun migrationSortingMode() = preferenceStore.getEnum(
        "pref_migration_sorting",
        SetMigrateSorting.Mode.ALPHABETICAL,
    )

    fun migrationSortingDirection() = preferenceStore.getEnum(
        "pref_migration_direction",
        SetMigrateSorting.Direction.ASCENDING,
    )

    fun migrationFlags() = preferenceStore.getInt("migrate_flags", Int.MAX_VALUE)

    fun migrationFlagsAnime() = preferenceStore.getInt("migrate_flags_anime", Int.MAX_VALUE)

    fun migrationFlagsNovel() = preferenceStore.getInt("migrate_flags_novel", Int.MAX_VALUE)

    fun migrationSources() = preferenceStore.getStringSet("migration_sources", emptySet())

    fun migrationSourcesAnime() = preferenceStore.getStringSet("migration_sources_anime", emptySet())

    fun migrationSourcesNovel() = preferenceStore.getStringSet("migration_sources_novel", emptySet())

    fun migrationStrategy() = if (migrationPrioritizeByChapters().get()) {
        MigrationStrategy.MOST_CHAPTERS
    } else {
        MigrationStrategy.FIRST_SOURCE
    }

    fun migrationSearchKeywords() = migrationBooleanPreference(
        key = "migration_search_keywords",
        defaultValue = true,
        legacyKey = "migration_deep_search_mode",
        legacyDefaultValue = false,
    )

    fun migrationExtraSearchParam() = preferenceStore.getBoolean("migration_extra_search_param", true)

    fun migrationSkipNextTime() = preferenceStore.getBoolean("migration_skip_next_time", false)

    fun migrationHideNotFound() = migrationBooleanPreference(
        key = "migration_hide_not_found",
        defaultValue = false,
        legacyKey = "migration_hide_unmatched",
        legacyDefaultValue = false,
    )

    fun migrationOnlyNewChapters() = migrationBooleanPreference(
        key = "migration_only_new_chapters",
        defaultValue = false,
        legacyKey = "migration_hide_without_updates",
        legacyDefaultValue = false,
    )

    // РЕШ-B5: dead aliases migrationHideUnmatched()/migrationHideWithoutUpdates() removed -
    // zero callers, they only obscured which preference a screen actually reads.

    fun migrationDeepSearchMode() = migrationSearchKeywords()

    fun migrationPrioritizeByChapters() = preferenceStore.getBoolean("migration_prioritize_by_chapters", false)

    fun animeExtensionRepos() = preferenceStore.getStringSet("anime_extension_repos", emptySet())

    fun mangaExtensionRepos() = preferenceStore.getStringSet("extension_repos", emptySet())

    fun animeInstalledExtensionRepos() = preferenceStore.getStringSet("anime_installed_extension_repos", emptySet())

    fun mangaInstalledExtensionRepos() = preferenceStore.getStringSet("manga_installed_extension_repos", emptySet())

    fun novelInstalledExtensionRepos() = preferenceStore.getStringSet("novel_installed_extension_repos", emptySet())

    fun trustedExtensions() = preferenceStore.getStringSet(
        Preference.appStateKey("trusted_extensions"),
        emptySet(),
    )

    fun globalSearchFilterState() = preferenceStore.getBoolean(
        Preference.appStateKey("has_filters_toggle_state"),
        false,
    )

    fun searchFilterMangaLanguages() =
        preferenceStore.getStringSet("pref_global_search_manga_languages", emptySet())

    fun searchFilterNovelLanguages() =
        preferenceStore.getStringSet("pref_global_search_novel_languages", emptySet())

    fun searchFilterAnimeLanguages() =
        preferenceStore.getStringSet("pref_global_search_anime_languages", emptySet())

    // Mixture Sources

    fun disabledAnimeSources() = preferenceStore.getStringSet("hidden_anime_catalogues", emptySet())
    fun disabledMangaSources() = preferenceStore.getStringSet("hidden_catalogues", emptySet())
    fun disabledNovelSources() = preferenceStore.getStringSet("hidden_novel_catalogues", emptySet())

    fun incognitoPolicy() = preferenceStore.getEnum("incognito_policy", IncognitoPolicy.MANUAL_ONLY)

    fun incognitoAnimeExtensions() = preferenceStore.getStringSet("incognito_anime_extensions", emptySet())
    fun incognitoMangaExtensions() = preferenceStore.getStringSet("incognito_manga_extensions", emptySet())
    fun incognitoNovelExtensions() = preferenceStore.getStringSet("incognito_novel_extensions", emptySet())

    fun pinnedAnimeSources() = preferenceStore.getStringSet("pinned_anime_catalogues", emptySet())
    fun pinnedMangaSources() = preferenceStore.getStringSet("pinned_catalogues", emptySet())
    fun pinnedNovelSources() = preferenceStore.getStringSet("pinned_novel_catalogues", emptySet())

    fun verticalPinnedLayout() = preferenceStore.getBoolean("vertical_pinned_layout", false)

    fun mangaFeedSources() = preferenceStore.getStringSet(
        Preference.appStateKey("manga_feed_sources"),
        emptySet(),
    )

    fun animeFeedSources() = preferenceStore.getStringSet(
        Preference.appStateKey("anime_feed_sources"),
        emptySet(),
    )

    fun novelFeedSources() = preferenceStore.getStringSet(
        Preference.appStateKey("novel_feed_sources"),
        emptySet(),
    )

    fun lastUsedAnimeSource() = preferenceStore.getLong(
        Preference.appStateKey("last_anime_catalogue_source"),
        -1,
    )
    fun lastUsedMangaSource() = preferenceStore.getLong(
        Preference.appStateKey("last_catalogue_source"),
        -1,
    )
    fun lastUsedNovelSource() = preferenceStore.getLong(
        Preference.appStateKey("last_novel_catalogue_source"),
        -1,
    )
    fun lastUsedReelsSource() = preferenceStore.getLong(
        Preference.appStateKey("last_reels_feed_source"),
        -1L,
    )
    fun lastReelsQuery(sourceId: Long) = preferenceStore.getString(
        Preference.appStateKey("last_reels_query_$sourceId"),
        "",
    )
    fun lastReelsFilter(sourceId: Long) = preferenceStore.getString(
        Preference.appStateKey("last_reels_filter_$sourceId"),
        "",
    )
    fun lastReelsPosition(sourceId: Long, suffix: String = "") = preferenceStore.getInt(
        Preference.appStateKey("last_reels_position_$sourceId${if (suffix.isBlank()) "" else "_$suffix"}"),
        0,
    )
    fun autoAdvanceReels() = preferenceStore.getBoolean("pref_reels_auto_advance", true)
    fun reelsCropMode() = preferenceStore.getBoolean("pref_reels_crop_mode", false)
    fun reelsMuted() = preferenceStore.getBoolean("pref_reels_muted", false)
    fun reelsSingleTapToPause() = preferenceStore.getBoolean("pref_reels_single_tap_pause", false)
    fun reelsHdQuality() = preferenceStore.getBoolean("pref_reels_hd_quality", true)

    // Telegram quality preference (contract v29). Stored per source; Source is the initial
    // value and the global preference is not a ceiling.
    fun reelsVideoQuality(sourceId: Long) = preferenceStore.getString(
        "pref_reels_video_quality_$sourceId",
        "source",
    )
    fun reelsAudioLanguage(sourceId: Long) = preferenceStore.getString(
        "pref_reels_audio_lang_$sourceId",
        REELS_TRACK_AUTO,
    )
    fun reelsSubtitleMode(sourceId: Long) = preferenceStore.getString(
        "pref_reels_subtitle_mode_$sourceId",
        REELS_TRACK_AUTO,
    )
    fun reelsDataSaverMetered() = preferenceStore.getBoolean("pref_reels_data_saver_metered", true)
    fun reelsPreloadEnabled() = preferenceStore.getBoolean("pref_reels_preload", true)
    fun reelsPreloadWifiOnly() = preferenceStore.getBoolean("pref_reels_preload_wifi_only", false)

    // B3.5: explicit picture-in-picture, off by default (no surprise background rendering).
    fun reelsPipEnabled() = preferenceStore.getBoolean("pref_reels_pip", false)

    // Landscape-only Reels gesture toggles (on by default; independently configurable in player settings).
    fun reelsLandscapeBrightnessGesture() = preferenceStore.getBoolean(
        "pref_reels_landscape_brightness_gesture",
        true,
    )
    fun reelsLandscapeVolumeGesture() = preferenceStore.getBoolean(
        "pref_reels_landscape_volume_gesture",
        true,
    )
    fun reelsLandscapePullUpSeek() = preferenceStore.getBoolean(
        "pref_reels_landscape_pull_up_seek",
        true,
    )

    // Persisted local filter/sort preferences for Reels albums, niches, and creator channels
    // (scoped per sourceId + normalized niche/album/creator key so each niche keeps its own choice).
    fun reelsNicheLocalFilter(sourceId: Long = 0L, scopeId: String = ""): Preference<String> {
        val normalized = scopeId.trim()
            .removePrefix("channel:")
            .removePrefix("@")
            .trim()
            .lowercase()
        val key = if (normalized.isEmpty()) {
            "pref_reels_niche_local_filter"
        } else {
            "pref_reels_niche_local_filter_${sourceId}_$normalized"
        }
        return preferenceStore.getString(key, "")
    }
    fun reelsNichesSort() = preferenceStore.getString("pref_reels_niches_sort", "")
    fun reelsNichesSavedOnly() = preferenceStore.getBoolean("pref_reels_niches_saved_only", false)
    fun reelsAlbumGridColumns() = preferenceStore.getInt("pref_reels_album_grid_columns", 3)
    fun reelsLibraryGridColumns() = preferenceStore.getInt("pref_reels_library_grid_columns", 2)
    fun reelsAlbumLastOpenedVideo(sourceId: Long, albumId: String): Preference<String> {
        val normalized = albumId.trim().lowercase()
        return preferenceStore.getString(
            Preference.appStateKey("reels_album_last_opened_${sourceId}_$normalized"),
            "",
        )
    }

    // Reels owns its incognito: the global switch, the NSFW auto policy and the per-extension
    // incognito set deliberately do NOT apply inside the feed (product decision) — this
    // reels-only toggle is the single source of truth for history/position/last-source writes
    // there. Regular (non appState) key: the choice must survive restarts.
    fun reelsIncognitoMode() = preferenceStore.getBoolean("pref_reels_incognito", false)

    /**
     * For You only serves reels without a recorded watch/forward-skip. On by default: the
     * whole point of the durable consumption history. Turning it off is the explicit
     * "show watched" mode — it never clears the history.
     */
    fun reelsUnseenOnly() = preferenceStore.getBoolean("pref_reels_unseen_only", true)

    /**
     * Filters already-watched/skipped clips out of the "All Plugins" Mix feed independently from
     * single-plugin browsing so turning unseen filtering off in one plugin does not disable Mix
     * deduplication.
     */
    fun reelsMixUnseenOnly() = preferenceStore.getBoolean("pref_reels_mix_unseen_only", true)

    /**
     * Source IDs (as decimal strings) opted out of the virtual "All Plugins" shuffle mix.
     */
    fun reelsMixExcludedSources() = preferenceStore.getStringSet("pref_reels_mix_excluded_sources", emptySet())

    /**
     * Maximum consecutive clips pulled from one source per cycle in the multi-plugin shuffle mix (1..3).
     */
    fun reelsMixBurstSize() = preferenceStore.getInt("pref_reels_mix_burst_size", 2)

    fun animeExtensionUpdatesCount() = preferenceStore.getInt("animeext_updates_count", 0)
    fun mangaExtensionUpdatesCount() = preferenceStore.getInt("ext_updates_count", 0)
    fun novelExtensionUpdatesCount() = preferenceStore.getInt("novelext_updates_count", 0)
    fun browseExtensionUpdatesSeenCount() = preferenceStore.getInt(
        Preference.appStateKey("browse_extension_updates_seen_count"),
        0,
    )

    fun hideInAnimeLibraryItems() = preferenceStore.getBoolean(
        "browse_hide_in_anime_library_items",
        false,
    )

    fun hideInMangaLibraryItems() = preferenceStore.getBoolean(
        "browse_hide_in_library_items",
        false,
    )

    fun hideInLibraryFeedItems() = preferenceStore.getBoolean("feed_hide_in_library_items", false)

    fun hideInNovelLibraryItems() = preferenceStore.getBoolean(
        "browse_hide_in_novel_library_items",
        false,
    )

    /** Swipe-left/right title carousel when opening a title from a source browser. */
    fun titleCarouselEnabled() = preferenceStore.getBoolean(
        "browse_title_carousel_enabled",
        true,
    )

    // SY -->

    // fun enableSourceBlacklist() = preferenceStore.getBoolean("eh_enable_source_blacklist", true)

    // fun sourcesTabCategories() = preferenceStore.getStringSet("sources_tab_categories", mutableSetOf())

    // fun sourcesTabCategoriesFilter() = preferenceStore.getBoolean("sources_tab_categories_filter", false)

    // fun sourcesTabSourcesInCategories() = preferenceStore.getStringSet("sources_tab_source_categories", mutableSetOf())

    fun dataSaver() = preferenceStore.getEnum("data_saver", DataSaver.NONE)

    fun dataSaverIgnoreJpeg() = preferenceStore.getBoolean("ignore_jpeg", false)

    fun dataSaverIgnoreGif() = preferenceStore.getBoolean("ignore_gif", true)

    fun dataSaverImageQuality() = preferenceStore.getInt("data_saver_image_quality", 80)

    fun dataSaverImageFormatJpeg() = preferenceStore.getBoolean(
        "data_saver_image_format_jpeg",
        false,
    )

    fun dataSaverServer() = preferenceStore.getString("data_saver_server", "")

    fun dataSaverColorBW() = preferenceStore.getBoolean("data_saver_color_bw", false)

    fun dataSaverExcludedSources() = preferenceStore.getStringSet("data_saver_excluded", emptySet())

    fun dataSaverDownloader() = preferenceStore.getBoolean("data_saver_downloader", true)

    enum class DataSaver {
        NONE,
        BANDWIDTH_HERO,
        WSRV_NL,
        RESMUSH_IT,
    }
    // SY <--

    private fun migrationBooleanPreference(
        key: String,
        defaultValue: Boolean,
        legacyKey: String,
        legacyDefaultValue: Boolean,
    ): Preference<Boolean> {
        val preference = preferenceStore.getBoolean(key, defaultValue)
        if (preference.isSet()) return preference

        val legacyPreference = preferenceStore.getBoolean(legacyKey, legacyDefaultValue)
        if (legacyPreference.isSet()) {
            preference.set(legacyPreference.get())
        }
        return preference
    }

    fun entrySuggestionsEnabled() = preferenceStore.getBoolean("entry_suggestions_enabled", true)

    /**
     * F3.2 — Suggestion source toggles for the "Similar works" pipeline.
     *
     * Each flag independently controls whether the corresponding source
     * participates in recommendation fetching. Turning a flag off excludes
     * that source from the candidate set — the standard user-facing escape
     * hatch for noisy recommendations.
     *
     * NovelUpdates defaults to OFF: the site has no public API, is
     * Cloudflare-protected (live 403 on direct requests) and client-side
     * scraping is a ToS/ban risk. Shikimori covers ranobe similarity via the
     * official /api/ranobe/:id/similar endpoint instead.
     */
    fun suggestionsUseMangaUpdatesNovel() = preferenceStore.getBoolean(
        "suggestions_use_mangaupdates_novel",
        true,
    )

    fun suggestionsUseShikimori() = preferenceStore.getBoolean(
        "suggestions_use_shikimori",
        true,
    )

    fun suggestionsUseNovelUpdates() = preferenceStore.getBoolean(
        "suggestions_use_novelupdates",
        false,
    )

    fun suggestionsPopularBackfillEnabled() = preferenceStore.getBoolean(
        "suggestions_popular_backfill_enabled",
        true,
    )

    fun importEpubAddToLibrary() = preferenceStore.getBoolean("pref_epub_import_add_to_library", true)

    fun autoCompileLocalEpubBook() = preferenceStore.getBoolean("pref_auto_compile_local_epub_book", false)

    companion object {
        /** Virtual source id representing the unified multi-plugin shuffle mix feed. */
        const val REELS_ALL_SOURCES_ID = -2L
        const val REELS_TRACK_AUTO = "auto"
        const val REELS_TRACK_OFF = "off"
    }
}
