package eu.kanade.tachiyomi.ui.reels.components

import android.text.format.Formatter
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.automirrored.outlined.PlaylistAdd
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DataSaverOn
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.outlined.AspectRatio
import androidx.compose.material.icons.outlined.Audiotrack
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.ClosedCaption
import androidx.compose.material.icons.outlined.Collections
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.HighQuality
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.PictureInPictureAlt
import androidx.compose.material.icons.outlined.Subscriptions
import androidx.compose.material.icons.outlined.Tag
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.presentation.browse.components.chromeAccentDetails
import eu.kanade.presentation.components.AuroraFrostCancel
import eu.kanade.presentation.components.AuroraFrostConfirm
import eu.kanade.presentation.components.AuroraFrostDialog
import eu.kanade.presentation.theme.AuroraTheme
import eu.kanade.tachiyomi.animesource.model.AlbumSearchOrder
import eu.kanade.tachiyomi.animesource.model.SearchSuggestion
import eu.kanade.tachiyomi.animesource.model.SearchSuggestions
import eu.kanade.tachiyomi.ui.reels.player.ReelsTracksSnapshot
import eu.kanade.tachiyomi.ui.reels.player.formatTrackLanguageName
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.i18n.stringResource

@Composable
fun ReelsTopBar(
    sourceName: String,
    sourceIcon: ImageBitmap?,
    searchQuery: String,
    isSearchBarOpen: Boolean,
    isAutoAdvance: Boolean,
    isCropMode: Boolean,
    isHdQuality: Boolean,
    qualityModeEnabled: Boolean = false,
    qualityLabel: String? = null,
    onOpenQualityVideo: () -> Unit = {},
    onOpenQualityDefault: () -> Unit = {},
    tracks: ReelsTracksSnapshot = ReelsTracksSnapshot(),
    preferredAudioLanguage: String = SourcePreferences.REELS_TRACK_AUTO,
    preferredSubtitleMode: String = SourcePreferences.REELS_TRACK_AUTO,
    onOpenTracks: ((ReelsTracksDialogTab) -> Unit)? = null,
    dataSaverEnabled: Boolean,
    preloadEnabled: Boolean,
    preloadWifiOnly: Boolean,
    isOffline: Boolean,
    showSearch: Boolean = true,
    // Real tag list from the source (contract v19 addendum); the static popular list below is
    // the fallback while the source offers no hints.
    searchHints: List<String> = emptyList(),
    // Categorized search hits (contract v20): rendered as tabs under the chips while a
    // query is active; null hides the whole block.
    searchSuggestions: SearchSuggestions? = null,
    // Inline album search ordering (contract v32, e.g. Hot / New).
    albumSearchOrders: List<AlbumSearchOrder> = emptyList(),
    selectedAlbumSearchOrderId: String? = null,
    onSelectAlbumSearchOrder: (String) -> Unit = {},
    showFilter: Boolean = true,
    isFilterActive: Boolean = false,
    // Favorites keeps a first-class circle (frequent, one-tap local action) — a hub with a
    // single entry would be pure indirection. Account & personal content (custom feeds,
    // Following) live in the account hub, which always has at least two entries.
    onOpenFavorites: () -> Unit = {},
    onOpenHistory: () -> Unit = {},
    onOpenHidden: () -> Unit = {},
    onOpenAlbums: () -> Unit = {},
    // NICHE mode: save/remove the currently open album in the collection (null hides the row).
    nicheAlbumSaved: Boolean? = null,
    onToggleNicheAlbum: () -> Unit = {},
    showNicheFollowRow: Boolean = false,
    isNicheFollowed: Boolean = false,
    onToggleNicheFollow: () -> Unit = {},
    onOpenHide: (() -> Unit)? = null,
    onOpenFollows: () -> Unit = {},
    isPipEnabled: Boolean = false,
    onTogglePip: () -> Unit = {},
    @Suppress("UNUSED_PARAMETER")
    landscapeBrightnessGestureEnabled: Boolean = true,
    @Suppress("UNUSED_PARAMETER")
    onToggleLandscapeBrightnessGesture: () -> Unit = {},
    @Suppress("UNUSED_PARAMETER")
    landscapeVolumeGestureEnabled: Boolean = true,
    @Suppress("UNUSED_PARAMETER")
    onToggleLandscapeVolumeGesture: () -> Unit = {},
    @Suppress("UNUSED_PARAMETER")
    landscapePullUpSeekEnabled: Boolean = true,
    @Suppress("UNUSED_PARAMETER")
    onToggleLandscapePullUpSeek: () -> Unit = {},
    // Audit H8: offline-copy storage visibility + user-initiated cleanup (More menu).
    offlineUsedBytes: Long = 0L,
    onClearOfflineStorage: () -> Unit = {},
    // B2 sleep timer: preformatted value ("12:34" / "After this video" / "Off") + option
    // callback in MINUTES (-1 = off, 0 = after this video, >0 = countdown).
    sleepTimerValue: String = "",
    onSetSleepTimerMinutes: (Int) -> Unit = {},
    // B3 touch lock: blocks every gesture; unlock is a long-press on the full-screen overlay.
    isTouchLocked: Boolean = false,
    onToggleTouchLock: () -> Unit = {},
    // Reels-only incognito (product decision): the global switch does not apply to the feed.
    isReelsIncognito: Boolean = false,
    onToggleReelsIncognito: () -> Unit = {},
    // For You consumption history: the switch is the "show watched" mode (OFF), and the reset
    // action drops the summary without touching explicit hidden/blacklist entries.
    isUnseenOnly: Boolean = true,
    onToggleUnseenOnly: () -> Unit = {},
    onResetForYouHistory: () -> Unit = {},
    // Device UX: reports the ⋮ settings block visibility so the screen can hold playback
    // and pin the chrome while it is open.
    onMoreMenuOpenChanged: (Boolean) -> Unit = {},
    // Audit H9: incognito must be visible — writes are silently suppressed while it is on.
    isIncognito: Boolean = false,
    // Account hub (contract v19): identity + personal content. The hub shows the login state,
    // the custom-feeds entry (enabled only while logged in), the followed-creators entry
    // (capability-gated) and login/logout.
    showAccount: Boolean = false,
    isLoggedIn: Boolean = false,
    loggedInAccount: String? = null,
    showCustomFeedsAccountRow: Boolean = false,
    showFollowsAccountRow: Boolean = false,
    // Category browser entry (contract v20): public, not login-gated.
    showNichesAccountRow: Boolean = false,
    // Content-preferences entry (contract v20): enabled only while logged in.
    showContentPrefsAccountRow: Boolean = false,
    // Blocked-tags entry (contract v20): enabled only while logged in.
    showBlockedTagsAccountRow: Boolean = false,
    showLoginAccountRow: Boolean = true,
    onLoginRequest: () -> Unit = {},
    onLogout: () -> Unit = {},
    onOpenCustomFeeds: () -> Unit = {},
    onOpenNiches: () -> Unit = {},
    onOpenContentPrefs: () -> Unit = {},
    onOpenBlockedTags: () -> Unit = {},
    // Deprecated top-bar follow params kept for source compatibility; single follow lives next
    // to the author chip in ReelsBottomMeta (and Niche follow lives in More menu).
    @Suppress("UNUSED_PARAMETER")
    showFollowToggle: Boolean = false,
    @Suppress("UNUSED_PARAMETER")
    isFollowingCreator: Boolean = false,
    @Suppress("UNUSED_PARAMETER")
    onToggleFollow: () -> Unit = {},
    showSourcePicker: Boolean,
    onBackClick: () -> Unit,
    onOpenSourcePicker: () -> Unit,
    onToggleAutoAdvance: () -> Unit,
    onToggleCropMode: () -> Unit,
    onToggleQuality: () -> Unit,
    onToggleDataSaver: () -> Unit,
    onTogglePreload: () -> Unit,
    onTogglePreloadWifiOnly: () -> Unit,
    onClearVideoCache: () -> Unit = {},
    onToggleSearchBar: () -> Unit,
    onOpenFilterDialog: () -> Unit,
    onSearch: (String) -> Unit,
    onClearSearch: () -> Unit,
    onSuggestionClick: (SearchSuggestion) -> Unit = {},
    onSuggestionsRequest: (String) -> Unit = {},
    useApertureMinimalBar: Boolean = false,
    @Suppress("UNUSED_PARAMETER")
    onOpenDeck: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val focusManager = LocalFocusManager.current
    var textInput by remember(searchQuery) { mutableStateOf(searchQuery) }

    // Live categorized suggestions while typing (site parity), debounced.
    LaunchedEffect(textInput) {
        if (textInput.isBlank()) {
            onSuggestionsRequest("")
        } else {
            kotlinx.coroutines.delay(400)
            onSuggestionsRequest(textInput)
        }
    }
    // Survives a configuration recreation: an open settings block must not close itself
    // and release the playback hold on rotation.
    var openHub by rememberSaveable { mutableStateOf(HubMenu.NONE) }
    // Device UX: the screen holds playback and pins the chrome while the settings block is
    // open, and resumes both when it closes.
    LaunchedEffect(openHub) { onMoreMenuOpenChanged(openHub == HubMenu.MORE) }
    DisposableEffect(Unit) {
        onDispose { onMoreMenuOpenChanged(false) }
    }
    var confirmLogout by remember { mutableStateOf(false) }
    var sleepDialogOpen by remember { mutableStateOf(false) }

    val auroraColors = AuroraTheme.colors
    val isEInk = auroraColors.isEInk
    val contentTint = if (isEInk) MaterialTheme.colorScheme.onSurface else Color.White
    val textShadow = if (isEInk) {
        null
    } else {
        Shadow(color = Color.Black.copy(alpha = 0.85f), offset = Offset(0f, 1f), blurRadius = 6f)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 8.dp, vertical = 6.dp),
    ) {
        // Main Navigation & Actions Row
        if (useApertureMinimalBar) {
            AuroraApertureMinimalTopRow(
                sourceName = sourceName,
                sourceIcon = sourceIcon,
                isIncognito = isIncognito,
                showSourcePicker = showSourcePicker,
                isOffline = isOffline,
                showSearch = showSearch,
                isSearchBarOpen = isSearchBarOpen,
                showFilter = showFilter,
                isFilterActive = isFilterActive,
                nicheAlbumSaved = nicheAlbumSaved,
                onToggleNicheAlbum = onToggleNicheAlbum,
                onBackClick = onBackClick,
                onOpenSourcePicker = {
                    onOpenSourcePicker()
                    openHub = HubMenu.NONE
                },
                onOpenFilterDialog = {
                    onOpenFilterDialog()
                    openHub = HubMenu.NONE
                },
                onToggleSearchBar = {
                    onToggleSearchBar()
                    openHub = HubMenu.NONE
                },
            )
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                // Left: Bare Back button + Source Title. Weighted (fill=false) so a long title
                // ellipsizes instead of stealing width from the action icons.
                Row(
                    modifier = Modifier.weight(1f, fill = false),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    TopBarChromeIconButton(
                        icon = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(MR.strings.action_bar_up_description),
                        tint = contentTint,
                        iconSize = 24.dp,
                        width = 48.dp,
                        onClick = onBackClick,
                    )

                    // Source identity: keep a light translucent capsule only when the source is
                    // tappable to switch; static titles sit cleanly over the top edge scrim.
                    if (sourceName.isNotBlank()) {
                        if (showSourcePicker) {
                            Box(
                                modifier = Modifier
                                    .weight(1f, fill = false)
                                    .height(34.dp)
                                    .reelsGlassSurface(
                                        shape = RoundedCornerShape(17.dp),
                                        eInk = isEInk,
                                        eInkColor = auroraColors.cardBackground,
                                        subtle = true,
                                    )
                                    .reelsTactileClickable(
                                        isEInk = isEInk,
                                        role = Role.Button,
                                    ) {
                                        onOpenSourcePicker()
                                        openHub = HubMenu.NONE
                                    }
                                    .padding(horizontal = 10.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    if (sourceIcon != null) {
                                        Image(
                                            bitmap = sourceIcon,
                                            contentDescription = null,
                                            modifier = Modifier
                                                .size(18.dp)
                                                .clip(RoundedCornerShape(5.dp)),
                                        )
                                    }
                                    Text(
                                        text = formatTopBarTitle(sourceName),
                                        color = contentTint,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false),
                                    )
                                    if (isIncognito) {
                                        // Audit H9: a visible marker that writes are being suppressed.
                                        Icon(
                                            imageVector = Icons.Filled.PrivacyTip,
                                            contentDescription = stringResource(MR.strings.reels_incognito_active),
                                            tint = auroraColors.accent,
                                            modifier = Modifier.size(14.dp),
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.Filled.ArrowDropDown,
                                        contentDescription = stringResource(MR.strings.reels_switch_source),
                                        tint = contentTint.copy(alpha = 0.85f),
                                        modifier = Modifier.size(17.dp),
                                    )
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier
                                    .weight(1f, fill = false)
                                    .then(
                                        if (isEInk) {
                                            Modifier
                                                .height(34.dp)
                                                .reelsGlassSurface(
                                                    shape = RoundedCornerShape(17.dp),
                                                    eInk = true,
                                                    eInkColor = auroraColors.cardBackground,
                                                )
                                                .padding(horizontal = 10.dp)
                                        } else {
                                            Modifier.padding(horizontal = 4.dp)
                                        },
                                    ),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                if (sourceIcon != null) {
                                    Image(
                                        bitmap = sourceIcon,
                                        contentDescription = null,
                                        modifier = Modifier
                                            .size(18.dp)
                                            .clip(RoundedCornerShape(5.dp)),
                                    )
                                }
                                Text(
                                    text = formatTopBarTitle(sourceName),
                                    color = contentTint.copy(alpha = 0.96f),
                                    style = TextStyle(
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        shadow = textShadow,
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                if (isIncognito) {
                                    ReelsChromeIcon(
                                        imageVector = Icons.Filled.PrivacyTip,
                                        contentDescription = stringResource(MR.strings.reels_incognito_active),
                                        tint = auroraColors.accent,
                                        size = 15.dp,
                                        eInk = isEInk,
                                    )
                                }
                            }
                        }
                    }
                }

                // Guaranteed air before the right action cluster.
                Spacer(Modifier.width(6.dp))

                // Right Actions: Search, Filter (online), Account hub, More.
                // Clean bare 22dp glyphs with optical shadow (e-ink falls back to solid circles).
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(0.dp),
                ) {
                    if (!isOffline && showSearch) {
                        TopBarChromeIconButton(
                            icon = Icons.Filled.Search,
                            contentDescription = stringResource(MR.strings.action_search),
                            tint = if (isSearchBarOpen) auroraColors.accent else contentTint,
                            showActiveDot = isSearchBarOpen,
                            onClick = {
                                onToggleSearchBar()
                                openHub = HubMenu.NONE
                            },
                        )
                    }

                    // Direct Filter button in GLOBAL, CREATOR, and NICHE modes when supported.
                    if (!isOffline && showFilter) {
                        TopBarChromeIconButton(
                            icon = Icons.Filled.FilterList,
                            contentDescription = stringResource(MR.strings.action_filter),
                            tint = if (isFilterActive) auroraColors.accent else contentTint,
                            showActiveDot = isFilterActive,
                            onClick = {
                                onOpenFilterDialog()
                                openHub = HubMenu.NONE
                            },
                        )
                    }

                    // Account hub (contract v19): login state, custom feeds, login/logout.
                    if (!isOffline && showAccount) {
                        Box {
                            TopBarChromeIconButton(
                                icon = Icons.Filled.Person,
                                contentDescription = stringResource(MR.strings.reels_account),
                                tint = if (isLoggedIn) auroraColors.accent else contentTint,
                                onClick = {
                                    openHub = if (openHub == HubMenu.ACCOUNT) {
                                        HubMenu.NONE
                                    } else {
                                        HubMenu.ACCOUNT
                                    }
                                },
                            )
                            if (openHub == HubMenu.ACCOUNT) {
                                ReelsAccountMenu(
                                    isLoggedIn = isLoggedIn,
                                    loggedInAccount = loggedInAccount,
                                    showCustomFeedsRow = showCustomFeedsAccountRow,
                                    showFollowsRow = showFollowsAccountRow,
                                    showNichesRow = showNichesAccountRow,
                                    showContentPrefsRow = showContentPrefsAccountRow,
                                    showBlockedTagsRow = showBlockedTagsAccountRow,
                                    showLoginRow = showLoginAccountRow,
                                    onLoginRequest = onLoginRequest,
                                    onLogout = { confirmLogout = true },
                                    onOpenCustomFeeds = onOpenCustomFeeds,
                                    onOpenNiches = onOpenNiches,
                                    onOpenContentPrefs = onOpenContentPrefs,
                                    onOpenBlockedTags = onOpenBlockedTags,
                                    onOpenFollows = onOpenFollows,
                                    onDismiss = { openHub = HubMenu.NONE },
                                )
                            }
                        }
                    }

                    // More (feed shortcuts, playback settings, quality & cache)
                    Box {
                        TopBarChromeIconButton(
                            icon = Icons.Filled.MoreVert,
                            contentDescription = stringResource(MR.strings.reels_more),
                            tint = if (openHub == HubMenu.MORE) auroraColors.accent else contentTint,
                            onClick = {
                                openHub = if (openHub == HubMenu.MORE) HubMenu.NONE else HubMenu.MORE
                            },
                        )
                        if (openHub == HubMenu.MORE) {
                            ReelsMoreMenu(
                                isAutoAdvance = isAutoAdvance,
                                isCropMode = isCropMode,
                                isHdQuality = isHdQuality,
                                qualityModeEnabled = qualityModeEnabled,
                                qualityLabel = qualityLabel,
                                onOpenQualityVideo = onOpenQualityVideo,
                                onOpenQualityDefault = onOpenQualityDefault,
                                tracks = tracks,
                                preferredAudioLanguage = preferredAudioLanguage,
                                preferredSubtitleMode = preferredSubtitleMode,
                                onOpenTracks = onOpenTracks?.let { openTracks ->
                                    { tab ->
                                        openTracks(tab)
                                        openHub = HubMenu.NONE
                                    }
                                },
                                dataSaverEnabled = dataSaverEnabled,
                                preloadEnabled = preloadEnabled,
                                preloadWifiOnly = preloadWifiOnly,
                                isPipEnabled = isPipEnabled,
                                offlineUsedBytes = offlineUsedBytes,
                                sleepTimerValue = sleepTimerValue,
                                isTouchLocked = isTouchLocked,
                                isReelsIncognito = isReelsIncognito,
                                isUnseenOnly = isUnseenOnly,
                                onToggleUnseenOnly = {
                                    onToggleUnseenOnly()
                                    openHub = HubMenu.NONE
                                },
                                onResetForYouHistory = {
                                    onResetForYouHistory()
                                    openHub = HubMenu.NONE
                                },
                                onOpenFavorites = {
                                    onOpenFavorites()
                                    openHub = HubMenu.NONE
                                },
                                onOpenHistory = {
                                    onOpenHistory()
                                    openHub = HubMenu.NONE
                                },
                                onOpenHidden = {
                                    onOpenHidden()
                                    openHub = HubMenu.NONE
                                },
                                onOpenHide = onOpenHide?.let { openHide ->
                                    {
                                        openHide()
                                        openHub = HubMenu.NONE
                                    }
                                },
                                onOpenAlbums = {
                                    onOpenAlbums()
                                    openHub = HubMenu.NONE
                                },
                                nicheAlbumSaved = nicheAlbumSaved,
                                onToggleNicheAlbum = {
                                    onToggleNicheAlbum()
                                    openHub = HubMenu.NONE
                                },
                                showNicheFollowRow = showNicheFollowRow,
                                isNicheFollowed = isNicheFollowed,
                                onToggleNicheFollow = {
                                    onToggleNicheFollow()
                                    openHub = HubMenu.NONE
                                },
                                onOpenSleepDialog = {
                                    sleepDialogOpen = true
                                    openHub = HubMenu.NONE
                                },
                                onToggleTouchLock = {
                                    onToggleTouchLock()
                                    openHub = HubMenu.NONE
                                },
                                onToggleReelsIncognito = {
                                    onToggleReelsIncognito()
                                    openHub = HubMenu.NONE
                                },
                                onClearOfflineStorage = {
                                    onClearOfflineStorage()
                                    openHub = HubMenu.NONE
                                },
                                onToggleAutoAdvance = onToggleAutoAdvance,
                                onToggleCropMode = onToggleCropMode,
                                onToggleQuality = onToggleQuality,
                                onToggleDataSaver = onToggleDataSaver,
                                onTogglePreload = onTogglePreload,
                                // Audit H11: setting toggles keep the menu OPEN — flipping several
                                // switches in a row must not require reopening the popup each time.
                                onTogglePip = onTogglePip,
                                onTogglePreloadWifiOnly = onTogglePreloadWifiOnly,
                                onClearVideoCache = {
                                    onClearVideoCache()
                                    openHub = HubMenu.NONE
                                },
                                onDismiss = { openHub = HubMenu.NONE },
                            )
                        }
                    }
                }
            }
        }

        val cinema = rememberReelsCinemaPalette(auroraColors)

        // Active Filter / Tag badge (visible when Search Veil is collapsed) + inline order pills
        AnimatedVisibility(
            visible = searchQuery.isNotBlank() && !isSearchBarOpen,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val filterPillShape = RoundedCornerShape(999.dp)
                Row(
                    modifier = Modifier
                        .clip(filterPillShape)
                        .background(
                            if (cinema.isEInk) cinema.sheetBg else Color(0xC70C0F16),
                            filterPillShape,
                        )
                        .border(
                            width = if (cinema.isEInk) 1.5.dp else 1.dp,
                            color = if (cinema.isEInk) cinema.rim else cinema.accentBorder,
                            shape = filterPillShape,
                        )
                        .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = if (searchQuery.startsWith("#") || searchQuery.startsWith("@")) {
                            searchQuery
                        } else {
                            "#$searchQuery"
                        },
                        color = cinema.textPrimary,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(cinema.accentSoft, CircleShape)
                            .clickable(role = Role.Button) { onClearSearch() },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = stringResource(MR.strings.action_clear),
                            tint = if (cinema.isMonochromeEInk) cinema.onAccent else cinema.accent,
                            modifier = Modifier.size(13.dp),
                        )
                    }
                }
                if (albumSearchOrders.isNotEmpty()) {
                    albumSearchOrders.forEach { order ->
                        ReelsAuroraChip(
                            label = order.label,
                            selected = order.id == selectedAlbumSearchOrderId,
                            onClick = { onSelectAlbumSearchOrder(order.id) },
                            forceDarkGlass = true,
                        )
                    }
                }
            }
        }

        // Cinema Whisper Search Veil: borderless dark gradient veil (zero white brick over video)
        AnimatedVisibility(
            visible = isSearchBarOpen && showSearch,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            val veilShape = RoundedCornerShape(18.dp)
            val veilModifier = if (cinema.isEInk) {
                Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
                    .clip(veilShape)
                    .background(cinema.sheetBg, veilShape)
                    .border(1.5.dp, cinema.rim, veilShape)
                    .padding(12.dp)
            } else {
                Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
                    .clip(veilShape)
                    .background(
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.0f to Color(0xF507090E),
                                0.72f to Color(0xE607090E),
                                1.0f to Color(0xB807090E),
                            ),
                        ),
                        veilShape,
                    )
                    .border(0.75.dp, cinema.sheetBorder, veilShape)
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            }

            Column(
                modifier = veilModifier,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ReelsAuroraSearchField(
                    query = textInput,
                    onQueryChange = { textInput = it },
                    placeholder = stringResource(MR.strings.reels_search_hint),
                    onSubmit = {
                        focusManager.clearFocus()
                        onSearch(textInput)
                    },
                    onClear = {
                        textInput = ""
                        onClearSearch()
                    },
                    clearContentDescription = stringResource(MR.strings.action_clear),
                    forceDarkGlass = true,
                )

                // Adaptive order switcher: 2-3 equal segments without redundant "Order" label,
                // or horizontal pill strip for 4+ plugin orders (contract v32).
                if (albumSearchOrders.isNotEmpty()) {
                    if (albumSearchOrders.size in 2..3) {
                        val segShape = RoundedCornerShape(11.dp)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(segShape)
                                .background(
                                    if (cinema.isEInk) cinema.tileBg else Color.White.copy(alpha = 0.07f),
                                    segShape,
                                )
                                .then(
                                    if (cinema.isEInk) {
                                        Modifier.border(1.5.dp, cinema.rim, segShape)
                                    } else {
                                        Modifier
                                    },
                                )
                                .padding(3.dp),
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            albumSearchOrders.forEach { order ->
                                val selected = order.id == selectedAlbumSearchOrderId
                                val btnShape = RoundedCornerShape(8.dp)
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 36.dp)
                                        .clip(btnShape)
                                        .then(
                                            if (selected) {
                                                Modifier
                                                    .background(cinema.accentSoft, btnShape)
                                                    .border(
                                                        width = 1.dp,
                                                        color = cinema.accentBorder,
                                                        shape = btnShape,
                                                    )
                                            } else {
                                                Modifier
                                            },
                                        )
                                        .clickable(role = Role.Tab) {
                                            onSelectAlbumSearchOrder(order.id)
                                        }
                                        .padding(horizontal = 8.dp, vertical = 6.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = order.label,
                                        color = when {
                                            selected && cinema.isMonochromeEInk -> cinema.onAccent
                                            selected -> cinema.accent
                                            else -> cinema.textSecondary
                                        },
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            albumSearchOrders.forEach { order ->
                                ReelsAuroraChip(
                                    label = order.label,
                                    selected = order.id == selectedAlbumSearchOrderId,
                                    onClick = { onSelectAlbumSearchOrder(order.id) },
                                    forceDarkGlass = true,
                                )
                            }
                        }
                    }
                }

                // Quick Popular Tag Chips Scroll
                if (searchHints.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        searchHints.forEach { tag ->
                            val isSelected = searchQuery.equals(tag, ignoreCase = true)
                            ReelsAuroraChip(
                                label = "#$tag",
                                selected = isSelected,
                                onClick = {
                                    textInput = tag
                                    focusManager.clearFocus()
                                    onSearch(tag)
                                },
                                forceDarkGlass = true,
                            )
                        }
                    }
                }

                // Categorized search tabs (contract v20): live while typing.
                if (searchSuggestions != null && textInput.isNotBlank()) {
                    SearchSuggestionTabs(
                        suggestions = searchSuggestions,
                        onSuggestionClick = onSuggestionClick,
                        onAllClick = { onSearch(textInput) },
                    )
                }
            }
        }
    }

    // Audit H11: logout wipes the whole session (tokens + cookies) and reloads the feed —
    // destructive enough to require a confirmation.
    if (confirmLogout) {
        AuroraFrostDialog(
            onDismiss = { confirmLogout = false },
            title = stringResource(MR.strings.reels_logout),
            innerScroll = false,
            footer = {
                AuroraFrostCancel(
                    label = stringResource(MR.strings.action_cancel),
                    onClick = { confirmLogout = false },
                )
                AuroraFrostConfirm(
                    label = stringResource(MR.strings.reels_logout),
                    onClick = {
                        confirmLogout = false
                        onLogout()
                    },
                )
            },
        ) {
            Text(
                text = stringResource(MR.strings.reels_logout_confirm),
                style = MaterialTheme.typography.bodyMedium,
                color = auroraColors.textSecondary,
            )
        }
    }

    // B2 sleep timer picker: countdowns, "after this video" (YouTube pattern) and off.
    if (sleepDialogOpen) {
        AuroraFrostDialog(
            onDismiss = { sleepDialogOpen = false },
            title = stringResource(MR.strings.reels_sleep_timer),
            contentSpacing = 2.dp,
            footer = {
                AuroraFrostCancel(
                    label = stringResource(MR.strings.action_cancel),
                    onClick = { sleepDialogOpen = false },
                )
            },
        ) {
            val sleepOptions = listOf(
                -1 to stringResource(MR.strings.off),
                0 to stringResource(MR.strings.reels_sleep_timer_end_video),
                15 to stringResource(MR.strings.reels_sleep_timer_minutes, 15),
                30 to stringResource(MR.strings.reels_sleep_timer_minutes, 30),
                60 to stringResource(MR.strings.reels_sleep_timer_minutes, 60),
            )
            sleepOptions.forEach { (minutes, label) ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            sleepDialogOpen = false
                            onSetSleepTimerMinutes(minutes)
                        }
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = label,
                        color = auroraColors.textPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        }
    }
}

/**
 * Categorized search hits (contract v20): site-like tabs (Niches/Creators/Tags) with preview
 * rows; empty sections are hidden. The trailing "All" tab submits the flat gif search (the
 * reel stream itself is the site's All tab). Taps route through [onSuggestionClick].
 */
@Composable
private fun SearchSuggestionTabs(
    suggestions: SearchSuggestions,
    onSuggestionClick: (SearchSuggestion) -> Unit,
    onAllClick: () -> Unit,
) {
    val tabs = listOf(
        Pair(MR.strings.reels_search_tab_niches, suggestions.niches),
        Pair(MR.strings.reels_search_tab_creators, suggestions.creators),
        Pair(MR.strings.reels_search_tab_tags, suggestions.tags),
    ).filter { it.second.isNotEmpty() }
    if (tabs.isEmpty()) return
    var active by remember(tabs.size) { mutableStateOf(0) }
    val activeIndex = active.coerceIn(0, tabs.size - 1)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        tabs.forEachIndexed { index, tab ->
            Box(
                modifier = Modifier
                    .background(
                        if (index == activeIndex) {
                            AuroraTheme.colors.accent.copy(alpha = 0.3f)
                        } else {
                            Color.White.copy(alpha = 0.1f)
                        },
                        RoundedCornerShape(8.dp),
                    )
                    .clickable { active = index }
                    .padding(horizontal = 10.dp, vertical = 5.dp),
            ) {
                Text(
                    text = "${stringResource(tab.first)} (${tab.second.size})",
                    color = if (index == activeIndex) AuroraTheme.colors.accent else Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
        // Site parity: the All tab = the flat gif search (the reel stream below).
        Box(
            modifier = Modifier
                .background(Color.White.copy(alpha = 0.1f), RoundedCornerShape(8.dp))
                .clickable { onAllClick() }
                .padding(horizontal = 10.dp, vertical = 5.dp),
        ) {
            Text(
                text = stringResource(MR.strings.reels_search_tab_all),
                color = Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 220.dp),
    ) {
        items(tabs[activeIndex].second, key = { it.kind.name + ":" + it.id }) { suggestion ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSuggestionClick(suggestion) }
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (suggestion.imageUrl != null) {
                    AsyncImage(
                        model = ImageRequest.Builder(LocalContext.current)
                            .data(suggestion.imageUrl)
                            .crossfade(true)
                            .build(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.White.copy(alpha = 0.08f)),
                    )
                } else {
                    Icon(
                        imageVector = Icons.Outlined.Tag,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.6f),
                        modifier = Modifier
                            .size(40.dp)
                            .padding(8.dp),
                    )
                }
                Column {
                    Text(
                        text = suggestion.label,
                        color = Color.White,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val subtitle = suggestion.subtitle
                    if (subtitle != null) {
                        Text(
                            text = subtitle,
                            color = Color.White.copy(alpha = 0.6f),
                            fontSize = 11.sp,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Compact settings popup anchored under the "more" button. Declutter redesign: also hosts
 * the relocated watch-history and filter/sort entries (former top-bar circles) on top of
 * the playback settings rows.
 */
@Composable
private fun ReelsMoreMenu(
    isAutoAdvance: Boolean,
    isCropMode: Boolean,
    isHdQuality: Boolean,
    qualityModeEnabled: Boolean = false,
    qualityLabel: String? = null,
    onOpenQualityVideo: () -> Unit = {},
    onOpenQualityDefault: () -> Unit = {},
    tracks: ReelsTracksSnapshot = ReelsTracksSnapshot(),
    preferredAudioLanguage: String = SourcePreferences.REELS_TRACK_AUTO,
    preferredSubtitleMode: String = SourcePreferences.REELS_TRACK_AUTO,
    onOpenTracks: ((ReelsTracksDialogTab) -> Unit)? = null,
    dataSaverEnabled: Boolean,
    preloadEnabled: Boolean,
    preloadWifiOnly: Boolean,
    isPipEnabled: Boolean,
    offlineUsedBytes: Long,
    sleepTimerValue: String,
    isTouchLocked: Boolean,
    isReelsIncognito: Boolean,
    isUnseenOnly: Boolean,
    onOpenFavorites: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenHidden: () -> Unit,
    onOpenHide: (() -> Unit)?,
    onOpenAlbums: () -> Unit,
    nicheAlbumSaved: Boolean?,
    onToggleNicheAlbum: () -> Unit,
    showNicheFollowRow: Boolean,
    isNicheFollowed: Boolean,
    onToggleNicheFollow: () -> Unit,
    onOpenSleepDialog: () -> Unit,
    onToggleTouchLock: () -> Unit,
    onToggleReelsIncognito: () -> Unit,
    onToggleUnseenOnly: () -> Unit,
    onResetForYouHistory: () -> Unit,
    onClearOfflineStorage: () -> Unit,
    onToggleAutoAdvance: () -> Unit,
    onToggleCropMode: () -> Unit,
    onToggleQuality: () -> Unit,
    onToggleDataSaver: () -> Unit,
    onTogglePreload: () -> Unit,
    onTogglePreloadWifiOnly: () -> Unit,
    onTogglePip: () -> Unit,
    onClearVideoCache: () -> Unit,
    onDismiss: () -> Unit,
) {
    val iconTint = AuroraTheme.colors.textSecondary
    AuroraFrostDialog(
        onDismiss = onDismiss,
        title = stringResource(MR.strings.reels_more),
        contentSpacing = 2.dp,
    ) {
        // Relocated from the top bar (declutter): favorites & local retrospective actions first.
        MoreMenuSection(stringResource(MR.strings.reels_menu_section_feed))
        MoreMenuRow(
            icon = {
                Icon(
                    Icons.Outlined.FavoriteBorder,
                    null,
                    tint = iconTint,
                    modifier = Modifier.size(18.dp),
                )
            },
            label = stringResource(MR.strings.reels_open_favorites),
            value = null,
            checked = null,
            onClick = onOpenFavorites,
        )
        MoreMenuRow(
            icon = {
                Icon(
                    Icons.Outlined.History,
                    null,
                    tint = iconTint,
                    modifier = Modifier.size(18.dp),
                )
            },
            label = stringResource(MR.strings.reels_history_title),
            value = null,
            checked = null,
            onClick = onOpenHistory,
        )
        MoreMenuRow(
            icon = {
                Icon(
                    Icons.Filled.VisibilityOff,
                    null,
                    tint = iconTint,
                    modifier = Modifier.size(18.dp),
                )
            },
            label = stringResource(MR.strings.reels_hidden_manage),
            value = null,
            checked = null,
            onClick = onOpenHidden,
        )
        if (onOpenHide != null) {
            MoreMenuRow(
                icon = {
                    Icon(
                        Icons.Outlined.Block,
                        null,
                        tint = iconTint,
                        modifier = Modifier.size(18.dp),
                    )
                },
                label = stringResource(MR.strings.reels_hide_dialog_title),
                value = null,
                checked = null,
                onClick = onOpenHide,
            )
        }
        MoreMenuRow(
            icon = {
                Icon(
                    Icons.Outlined.Collections,
                    null,
                    tint = iconTint,
                    modifier = Modifier.size(18.dp),
                )
            },
            label = stringResource(MR.strings.reels_albums),
            value = null,
            checked = null,
            onClick = onOpenAlbums,
        )
        if (nicheAlbumSaved != null) {
            MoreMenuRow(
                icon = {
                    Icon(
                        Icons.AutoMirrored.Outlined.PlaylistAdd,
                        null,
                        tint = iconTint,
                        modifier = Modifier.size(18.dp),
                    )
                },
                label = stringResource(
                    if (nicheAlbumSaved) {
                        MR.strings.reels_album_remove_album
                    } else {
                        MR.strings.reels_album_save
                    },
                ),
                value = null,
                checked = null,
                onClick = onToggleNicheAlbum,
            )
        }
        if (showNicheFollowRow) {
            MoreMenuRow(
                icon = {
                    Icon(
                        if (isNicheFollowed) Icons.Filled.Person else Icons.Filled.PersonAdd,
                        null,
                        tint = iconTint,
                        modifier = Modifier.size(18.dp),
                    )
                },
                label = stringResource(
                    if (isNicheFollowed) MR.strings.reels_following_niche else MR.strings.reels_follow_niche,
                ),
                value = null,
                checked = isNicheFollowed,
                onClick = onToggleNicheFollow,
            )
        }
        MoreMenuSection(stringResource(MR.strings.reels_menu_section_for_you))
        MoreMenuRow(
            icon = {
                Icon(
                    Icons.Filled.Check,
                    null,
                    tint = iconTint,
                    modifier = Modifier.size(18.dp),
                )
            },
            label = stringResource(MR.strings.reels_menu_unseen_only),
            value = null,
            checked = isUnseenOnly,
            onClick = onToggleUnseenOnly,
        )
        MoreMenuRow(
            icon = {
                Icon(
                    Icons.Outlined.DeleteSweep,
                    null,
                    tint = iconTint,
                    modifier = Modifier.size(18.dp),
                )
            },
            label = stringResource(MR.strings.reels_menu_reset_history),
            value = null,
            checked = null,
            onClick = onResetForYouHistory,
        )
        MoreMenuSection(stringResource(MR.strings.reels_menu_section_playback))
        MoreMenuRow(
            icon = {
                Icon(
                    Icons.Filled.Autorenew,
                    null,
                    tint = iconTint,
                    modifier = Modifier.size(18.dp),
                )
            },
            label = stringResource(MR.strings.reels_auto_advance),
            value = null,
            checked = isAutoAdvance,
            onClick = onToggleAutoAdvance,
        )
        MoreMenuRow(
            icon = {
                Icon(
                    Icons.Outlined.AspectRatio,
                    null,
                    tint = iconTint,
                    modifier = Modifier.size(18.dp),
                )
            },
            label = stringResource(MR.strings.reels_aspect),
            value = stringResource(if (isCropMode) MR.strings.reels_aspect_fill else MR.strings.reels_aspect_fit),
            checked = null,
            onClick = onToggleCropMode,
        )
        MoreMenuSection(stringResource(MR.strings.reels_menu_section_quality))
        if (qualityModeEnabled) {
            MoreMenuRow(
                icon = {
                    Icon(
                        Icons.Outlined.HighQuality,
                        null,
                        tint = iconTint,
                        modifier = Modifier.size(18.dp),
                    )
                },
                label = stringResource(AYMR.strings.reels_quality_video),
                value = qualityLabel,
                checked = null,
                onClick = {
                    onOpenQualityVideo()
                    onDismiss()
                },
            )
            MoreMenuRow(
                icon = {
                    Icon(
                        Icons.Outlined.AspectRatio,
                        null,
                        tint = iconTint,
                        modifier = Modifier.size(18.dp),
                    )
                },
                label = stringResource(AYMR.strings.reels_quality_default),
                value = null,
                checked = null,
                onClick = {
                    onOpenQualityDefault()
                    onDismiss()
                },
            )
        } else {
            MoreMenuRow(
                icon = {
                    Icon(
                        Icons.Outlined.HighQuality,
                        null,
                        tint = iconTint,
                        modifier = Modifier.size(18.dp),
                    )
                },
                label = stringResource(MR.strings.reels_quality),
                // Audit H11: show the EFFECTIVE quality — with data saver on, HD silently
                // downgrades to SD on mobile networks and the menu must not lie about it.
                value = stringResource(
                    when {
                        isHdQuality && dataSaverEnabled -> MR.strings.reels_quality_hd_saver
                        isHdQuality -> MR.strings.reels_quality_hd
                        else -> MR.strings.reels_quality_sd
                    },
                ),
                checked = null,
                onClick = onToggleQuality,
            )
        }
        if (onOpenTracks != null &&
            (tracks.hasMultipleAudio || preferredAudioLanguage != SourcePreferences.REELS_TRACK_AUTO)
        ) {
            val audioValue = tracks.selectedAudio?.let { track ->
                if (track.isFallbackLabel) {
                    stringResource(MR.strings.reels_track_fallback, track.label.toIntOrNull() ?: track.fallbackIndex)
                } else {
                    track.label
                }
            }
                ?: formatTrackLanguageName(preferredAudioLanguage)
                    ?.takeIf { preferredAudioLanguage != SourcePreferences.REELS_TRACK_AUTO }
                ?: stringResource(MR.strings.reels_cc_auto_short)
            MoreMenuRow(
                icon = {
                    Icon(
                        Icons.Outlined.Audiotrack,
                        null,
                        tint = iconTint,
                        modifier = Modifier.size(18.dp),
                    )
                },
                label = stringResource(MR.strings.reels_audio_track),
                value = audioValue,
                checked = null,
                onClick = { onOpenTracks(ReelsTracksDialogTab.AUDIO) },
            )
        }
        if (onOpenTracks != null &&
            (tracks.hasSubtitles || preferredSubtitleMode != SourcePreferences.REELS_TRACK_AUTO)
        ) {
            val subValue = if (preferredSubtitleMode == SourcePreferences.REELS_TRACK_OFF || tracks.isTextDisabled) {
                stringResource(MR.strings.reels_off_short)
            } else {
                tracks.selectedText?.let { track ->
                    if (track.isFallbackLabel) {
                        stringResource(
                            MR.strings.reels_track_fallback,
                            track.label.toIntOrNull() ?: track.fallbackIndex,
                        )
                    } else {
                        track.label
                    }
                }
                    ?: formatTrackLanguageName(preferredSubtitleMode)
                        ?.takeIf { preferredSubtitleMode != SourcePreferences.REELS_TRACK_AUTO }
                    ?: stringResource(MR.strings.reels_cc_auto_short)
            }
            MoreMenuRow(
                icon = {
                    Icon(
                        Icons.Outlined.ClosedCaption,
                        null,
                        tint = iconTint,
                        modifier = Modifier.size(18.dp),
                    )
                },
                label = stringResource(MR.strings.reels_subtitles),
                value = subValue,
                checked = null,
                onClick = { onOpenTracks(ReelsTracksDialogTab.SUBTITLES) },
            )
        }
        MoreMenuRow(
            icon = {
                Icon(
                    Icons.Filled.Download,
                    null,
                    tint = iconTint,
                    modifier = Modifier.size(18.dp),
                )
            },
            label = stringResource(MR.strings.reels_preload),
            value = null,
            checked = preloadEnabled,
            onClick = onTogglePreload,
        )
        MoreMenuRow(
            icon = {
                Icon(
                    Icons.Filled.Wifi,
                    null,
                    tint = iconTint,
                    modifier = Modifier.size(18.dp),
                )
            },
            label = stringResource(MR.strings.reels_preload_wifi_only),
            value = null,
            checked = preloadWifiOnly,
            onClick = onTogglePreloadWifiOnly,
        )
        MoreMenuRow(
            icon = {
                Icon(
                    Icons.Filled.DataSaverOn,
                    null,
                    tint = iconTint,
                    modifier = Modifier.size(18.dp),
                )
            },
            label = stringResource(MR.strings.reels_data_saver_metered),
            value = null,
            checked = dataSaverEnabled,
            onClick = onToggleDataSaver,
        )
        MoreMenuSection(stringResource(MR.strings.reels_menu_section_session))
        MoreMenuRow(
            icon = {
                Icon(
                    Icons.Filled.PrivacyTip,
                    null,
                    tint = iconTint,
                    modifier = Modifier.size(18.dp),
                )
            },
            label = stringResource(MR.strings.reels_incognito),
            value = stringResource(
                if (isReelsIncognito) MR.strings.reels_on_short else MR.strings.reels_off_short,
            ),
            checked = null,
            onClick = onToggleReelsIncognito,
        )
        MoreMenuRow(
            icon = {
                Icon(
                    Icons.Outlined.PictureInPictureAlt,
                    null,
                    tint = iconTint,
                    modifier = Modifier.size(18.dp),
                )
            },
            label = stringResource(MR.strings.reels_pip),
            value = stringResource(if (isPipEnabled) MR.strings.reels_on_short else MR.strings.reels_off_short),
            checked = null,
            onClick = onTogglePip,
        )
        MoreMenuRow(
            icon = {
                Icon(
                    Icons.Outlined.Timer,
                    null,
                    tint = iconTint,
                    modifier = Modifier.size(18.dp),
                )
            },
            label = stringResource(MR.strings.reels_sleep_timer),
            value = sleepTimerValue,
            checked = null,
            onClick = onOpenSleepDialog,
        )
        MoreMenuRow(
            icon = {
                Icon(
                    Icons.Filled.Lock,
                    null,
                    tint = iconTint,
                    modifier = Modifier.size(18.dp),
                )
            },
            label = stringResource(MR.strings.reels_touch_lock),
            value = stringResource(if (isTouchLocked) MR.strings.reels_on_short else MR.strings.reels_off_short),
            checked = null,
            onClick = onToggleTouchLock,
        )
        MoreMenuSection(stringResource(MR.strings.reels_menu_section_data))
        MoreMenuRow(
            icon = {
                Icon(
                    Icons.Filled.Download,
                    null,
                    tint = iconTint,
                    modifier = Modifier.size(18.dp),
                )
            },
            label = stringResource(MR.strings.reels_offline_storage),
            // Audit H8: the share of the 1 GB quota in plain sight; the cleanup itself is
            // destructive → the calling screen owns the confirm dialog.
            value = Formatter.formatFileSize(LocalContext.current, offlineUsedBytes),
            checked = null,
            onClick = onClearOfflineStorage,
        )
        MoreMenuRow(
            icon = {
                Icon(
                    Icons.Outlined.DeleteSweep,
                    null,
                    tint = iconTint,
                    modifier = Modifier.size(18.dp),
                )
            },
            label = stringResource(MR.strings.reels_clear_video_cache),
            value = null,
            checked = null,
            onClick = onClearVideoCache,
        )
    }
}

@Composable
private fun MoreMenuRow(
    icon: @Composable () -> Unit,
    label: String,
    value: String?,
    checked: Boolean?,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        icon()
        Text(
            text = label,
            color = AuroraTheme.colors.textPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 2,
            modifier = Modifier.weight(1f),
        )
        if (checked != null) {
            if (checked) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    tint = AuroraTheme.colors.accent,
                    modifier = Modifier.size(18.dp),
                )
            }
        } else if (!value.isNullOrBlank()) {
            Text(
                text = value,
                color = AuroraTheme.colors.accent,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.End,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 120.dp),
            )
        }
    }
}

private fun formatTopBarTitle(raw: String): String {
    val trimmed = raw.trim()
    return if (trimmed.startsWith("@")) {
        val clean = trimmed.trimStart('@')
        if (clean.isEmpty()) trimmed else "@$clean"
    } else {
        raw
    }
}

/** Uppercase group caption inside the More menu (audit UI: sectioned, scannable list). */
@Composable
private fun MoreMenuSection(title: String) {
    Text(
        text = title.uppercase(),
        color = AuroraTheme.colors.textSecondary.copy(alpha = 0.78f),
        fontSize = 10.5.sp,
        fontWeight = FontWeight.ExtraBold,
        letterSpacing = 0.9.sp,
        modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 3.dp),
    )
}

/** Which popup is open in the top bar; only one at a time. */
private enum class HubMenu { NONE, MORE, ACCOUNT }

/**
 * Identity + personal-content popup (contract v19) anchored under the account button:
 * login state, the custom-feeds entry (enabled only while logged in), the followed-creators
 * entry (capability-gated) and the login/logout action. Always at least two rows, so the
 * hub never becomes a one-entry indirection.
 */
@Composable
private fun ReelsAccountMenu(
    isLoggedIn: Boolean,
    loggedInAccount: String?,
    showCustomFeedsRow: Boolean,
    showFollowsRow: Boolean,
    showNichesRow: Boolean,
    showContentPrefsRow: Boolean,
    showBlockedTagsRow: Boolean,
    showLoginRow: Boolean = true,
    onLoginRequest: () -> Unit,
    onLogout: () -> Unit,
    onOpenCustomFeeds: () -> Unit,
    onOpenNiches: () -> Unit,
    onOpenContentPrefs: () -> Unit,
    onOpenBlockedTags: () -> Unit,
    onOpenFollows: () -> Unit,
    onDismiss: () -> Unit,
) {
    AuroraFrostDialog(
        onDismiss = onDismiss,
        title = stringResource(MR.strings.reels_account),
        contentSpacing = 2.dp,
    ) {
        if (isLoggedIn && loggedInAccount != null) {
            Text(
                text = stringResource(MR.strings.reels_logged_in_as, loggedInAccount),
                color = AuroraTheme.colors.textSecondary,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            )
        }
        if (showCustomFeedsRow) {
            HubMenuRow(
                icon = { HubMenuIcon(Icons.AutoMirrored.Filled.List) },
                label = stringResource(MR.strings.reels_custom_feeds),
                enabled = isLoggedIn,
            ) {
                if (isLoggedIn) {
                    onOpenCustomFeeds()
                } else {
                    // Audit H11: a dead disabled tap — route it to the login instead.
                    onLoginRequest()
                }
                onDismiss()
            }
        }
        if (showFollowsRow) {
            HubMenuRow(
                icon = { HubMenuIcon(Icons.Outlined.Subscriptions) },
                label = stringResource(MR.strings.reels_following_feed),
            ) {
                onOpenFollows()
                onDismiss()
            }
        }
        if (showNichesRow) {
            HubMenuRow(
                icon = { HubMenuIcon(Icons.Outlined.GridView) },
                label = stringResource(MR.strings.reels_niches),
            ) {
                onOpenNiches()
                onDismiss()
            }
        }
        if (showContentPrefsRow) {
            HubMenuRow(
                icon = { HubMenuIcon(Icons.Outlined.Tune) },
                label = stringResource(MR.strings.reels_content_prefs),
                enabled = isLoggedIn,
            ) {
                if (isLoggedIn) {
                    onOpenContentPrefs()
                } else {
                    onLoginRequest()
                }
                onDismiss()
            }
        }
        if (showBlockedTagsRow) {
            HubMenuRow(
                icon = { HubMenuIcon(Icons.Outlined.Block) },
                label = stringResource(MR.strings.reels_blocked_tags),
                enabled = isLoggedIn,
            ) {
                if (isLoggedIn) {
                    onOpenBlockedTags()
                } else {
                    onLoginRequest()
                }
                onDismiss()
            }
        }
        if (showLoginRow || isLoggedIn) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp)
                    .height(1.dp)
                    .background(MaterialTheme.colorScheme.outlineVariant),
            )
            if (isLoggedIn) {
                HubMenuRow(
                    icon = { HubMenuIcon(Icons.Filled.Person) },
                    label = stringResource(MR.strings.reels_logout),
                ) {
                    onLogout()
                    onDismiss()
                }
            } else {
                HubMenuRow(
                    icon = { HubMenuIcon(Icons.Filled.Person) },
                    label = stringResource(MR.strings.reels_login),
                ) {
                    onLoginRequest()
                    onDismiss()
                }
            }
        }
    }
}

@Composable
private fun AuroraApertureMinimalTopRow(
    sourceName: String,
    sourceIcon: ImageBitmap?,
    isIncognito: Boolean,
    showSourcePicker: Boolean,
    isOffline: Boolean,
    showSearch: Boolean,
    isSearchBarOpen: Boolean,
    showFilter: Boolean,
    isFilterActive: Boolean,
    nicheAlbumSaved: Boolean?,
    onToggleNicheAlbum: () -> Unit,
    onBackClick: () -> Unit,
    onOpenSourcePicker: () -> Unit,
    onOpenFilterDialog: () -> Unit,
    onToggleSearchBar: () -> Unit,
) {
    val auroraColors = AuroraTheme.colors
    val cinema = rememberReelsCinemaPalette(auroraColors)
    val isEInk = cinema.isEInk
    val contentTint = if (cinema.isMonochromeEInk) cinema.textPrimary else Color.White

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .padding(horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        // Left: Back lens + Source glass island (weighted so long titles ellipsize cleanly)
        Row(
            modifier = Modifier.weight(1f, fill = false),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            SpatialTopLensButton(
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = stringResource(MR.strings.action_bar_up_description),
                active = false,
                onClick = onBackClick,
            )

            if (sourceName.isNotBlank()) {
                val islandShape = RoundedCornerShape(999.dp)
                val islandBg = cinema.hudLensBg
                Row(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .height(40.dp)
                        .spatialOpticalSurface(
                            cinema = cinema,
                            shape = islandShape,
                            baseColor = islandBg,
                            topHighlightAlpha = 0.14f,
                            rimTopAlpha = 0.28f,
                            rimBottomAlpha = 0.05f,
                            elevation = 6.dp,
                        )
                        .then(
                            if (showSourcePicker) {
                                Modifier.reelsTactileClickable(
                                    isEInk = isEInk,
                                    role = Role.Button,
                                    onClick = onOpenSourcePicker,
                                )
                            } else {
                                Modifier
                            },
                        )
                        .padding(start = 8.dp, end = if (showSourcePicker) 10.dp else 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (sourceIcon != null) {
                        Image(
                            bitmap = sourceIcon,
                            contentDescription = null,
                            modifier = Modifier
                                .size(20.dp)
                                .clip(RoundedCornerShape(6.dp)),
                        )
                    }
                    Text(
                        text = formatTopBarTitle(sourceName),
                        color = contentTint,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (isIncognito) {
                        Icon(
                            imageVector = Icons.Filled.PrivacyTip,
                            contentDescription = stringResource(MR.strings.reels_incognito_active),
                            tint = cinema.accent,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                    if (showSourcePicker) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = stringResource(MR.strings.reels_switch_source),
                            tint = contentTint.copy(alpha = 0.75f),
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }

        // Right: Optical Lenses — Save Album (in Niche/Creator) or Search (in Global) + ALWAYS-VISIBLE Filter
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(start = 6.dp),
        ) {
            if (!isOffline && nicheAlbumSaved != null) {
                SpatialTopLensButton(
                    icon = if (nicheAlbumSaved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                    contentDescription = stringResource(
                        if (nicheAlbumSaved) MR.strings.reels_album_remove else MR.strings.reels_album_save,
                    ),
                    active = nicheAlbumSaved,
                    onClick = onToggleNicheAlbum,
                )
            } else if (!isOffline && showSearch) {
                SpatialTopLensButton(
                    icon = Icons.Filled.Search,
                    contentDescription = stringResource(MR.strings.action_search),
                    active = isSearchBarOpen,
                    showDot = isSearchBarOpen,
                    onClick = onToggleSearchBar,
                )
            }

            if (!isOffline && showFilter) {
                SpatialTopLensButton(
                    icon = Icons.Filled.FilterList,
                    contentDescription = stringResource(MR.strings.action_filter),
                    active = isFilterActive,
                    showDot = isFilterActive,
                    onClick = onOpenFilterDialog,
                )
            }
        }
    }
}

@Composable
private fun SpatialTopLensButton(
    icon: ImageVector,
    contentDescription: String?,
    active: Boolean,
    onClick: () -> Unit,
    showDot: Boolean = false,
) {
    ReelsSpatialIconButton(
        icon = icon,
        contentDescription = contentDescription,
        onClick = onClick,
        active = active,
        touchSize = 44.dp,
        visualSize = 40.dp,
        iconSize = 20.dp,
        showDot = showDot,
        dotAlignment = Alignment.TopEnd,
    )
}

@Composable
private fun ApertureMinimalIconButton(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    iconSize: Dp = 22.dp,
    showActiveDot: Boolean = false,
) {
    val auroraColors = AuroraTheme.colors
    val isEInk = auroraColors.isEInk
    Box(
        modifier = modifier
            .size(48.dp)
            .clip(CircleShape)
            .reelsTactileClickable(
                isEInk = isEInk,
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (isEInk) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(auroraColors.surface, CircleShape)
                    .border(1.5.dp, auroraColors.textPrimary, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                    tint = auroraColors.textPrimary,
                    modifier = Modifier.size(18.dp),
                )
            }
        } else {
            // Soft feathered contrast halo + 1dp optical drop-shadow glyph for legibility without a saucer.
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(
                        brush = Brush.radialGradient(
                            colors = listOf(Color.Black.copy(alpha = 0.24f), Color.Transparent),
                        ),
                        shape = CircleShape,
                    ),
            )
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color.Black.copy(alpha = 0.48f),
                modifier = Modifier
                    .offset(y = 1.dp)
                    .size(iconSize),
            )
            ReelsChromeIcon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                size = iconSize,
                eInk = false,
            )
        }
        if (showActiveDot) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 6.dp)
                    .size(4.dp)
                    .clip(CircleShape)
                    .background(if (isEInk) auroraColors.textPrimary else auroraColors.accent),
            )
        }
    }
}

@Composable
private fun TopBarChromeIconButton(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    onClick: () -> Unit,
    iconSize: Dp = 22.dp,
    width: Dp = 44.dp,
    showActiveDot: Boolean = false,
) {
    val auroraColors = AuroraTheme.colors
    val isEInk = auroraColors.isEInk
    Box(
        modifier = Modifier
            .width(width)
            .height(48.dp)
            .clip(CircleShape)
            .reelsTactileClickable(
                isEInk = isEInk,
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (isEInk) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .reelsGlassSurface(
                        active = showActiveDot,
                        eInk = true,
                        eInkColor = auroraColors.cardBackground,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                    tint = tint,
                    modifier = Modifier.size(18.dp),
                )
            }
        } else {
            ReelsChromeIcon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                size = iconSize,
                eInk = false,
            )
            if (showActiveDot) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 7.dp)
                        .size(4.dp)
                        .clip(CircleShape)
                        .background(auroraColors.accent),
                )
            }
        }
    }
}

@Composable
private fun HubMenuIcon(imageVector: ImageVector) {
    Icon(
        imageVector = imageVector,
        contentDescription = null,
        tint = AuroraTheme.colors.textSecondary,
        modifier = Modifier.size(18.dp),
    )
}

@Composable
private fun HubMenuRow(
    icon: @Composable () -> Unit,
    label: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.45f)
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        icon()
        Text(
            text = label,
            color = AuroraTheme.colors.textPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f),
        )
    }
}

private fun Modifier.reelsTactileClickable(
    isEInk: Boolean,
    enabled: Boolean = true,
    role: Role? = null,
    onClick: () -> Unit,
): Modifier = composed {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled && !isEInk) 0.968f else 1f,
        animationSpec = if (isEInk) {
            snap()
        } else {
            spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMediumLow,
            )
        },
        label = "reels_topbar_tactile_scale",
    )
    this
        .graphicsLayer {
            if (!isEInk) {
                scaleX = scale
                scaleY = scale
            }
        }
        .clickable(
            interactionSource = interactionSource,
            indication = null,
            enabled = enabled,
            role = role,
            onClick = onClick,
        )
}
