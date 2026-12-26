package eu.kanade.presentation.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import dev.icerock.moko.resources.StringResource
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.presentation.entries.components.AuroraEntryDropdownMenu
import eu.kanade.presentation.entries.components.AuroraEntryDropdownMenuItem
import eu.kanade.presentation.more.settings.AuroraTopBarIconButton
import eu.kanade.presentation.more.settings.AuroraTopBarTitleText
import eu.kanade.presentation.more.settings.auroraCardStyle
import eu.kanade.presentation.seasonal.winter.LocalWinterSeasonState
import eu.kanade.presentation.seasonal.winter.WinterAct
import eu.kanade.presentation.seasonal.winter.WinterRenderTier
import eu.kanade.presentation.seasonal.winter.WinterThermalProfile
import eu.kanade.presentation.seasonal.winter.drawWinterPillGlint
import eu.kanade.presentation.seasonal.winter.winterFrostedCapsule
import eu.kanade.presentation.seasonal.winter.winterSnowCap
import eu.kanade.presentation.seasonal.winter.winterTabSwitchWake
import eu.kanade.presentation.theme.AuroraColors
import eu.kanade.presentation.theme.AuroraTheme
import eu.kanade.presentation.theme.aurora.adaptive.auroraCenteredMaxWidth
import eu.kanade.presentation.theme.aurora.adaptive.rememberAuroraAdaptiveSpec
import eu.kanade.presentation.tutorial.coachAnchor
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import tachiyomi.data.achievement.UnlockableManager
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.LocalAppHaptics
import tachiyomi.presentation.core.util.collectAsState
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import kotlin.math.roundToInt

data class TabState(
    val tabs: ImmutableList<TabContent>,
    val selectedIndex: Int,
    val onTabSelected: (Int) -> Unit,
)
val LocalTabState = compositionLocalOf<TabState?> { null }

/**
 * Surface to propagate the host Scaffold's [PaddingValues] (most importantly its bottom inset that
 * accounts for the in-app NavigationBar height) down to every tab content rendered through
 * [TabbedScreenAurora]. The host (e.g. `HomeScreen`) intentionally extends the body under the
 * bottomBar for an edge-to-edge look, so without this hook every tab's LazyColumn would scroll
 * its last items behind the bar.
 *
 * `null` means there is no host padding (e.g. preview/test) and consumers should fall back to a
 * sensible default.
 */
val LocalHostScaffoldContentPadding = compositionLocalOf<PaddingValues?> { null }

internal fun resolveTabbedScreenAuroraContentPadding(
    hostContentPadding: PaddingValues?,
    layoutDirection: LayoutDirection,
    extraBottom: Dp = 16.dp,
): PaddingValues {
    val hostBottom = hostContentPadding?.calculateBottomPadding() ?: 0.dp
    val hostStart = hostContentPadding?.calculateStartPadding(layoutDirection) ?: 0.dp
    val hostEnd = hostContentPadding?.calculateEndPadding(layoutDirection) ?: 0.dp
    return PaddingValues(
        start = hostStart,
        end = hostEnd,
        bottom = hostBottom + extraBottom,
    )
}

@Composable
fun TabbedScreenAurora(
    titleRes: StringResource?,
    tabs: ImmutableList<TabContent>,
    modifier: Modifier = Modifier,
    state: PagerState = rememberPagerState { tabs.size },
    mangaSearchQuery: String? = null,
    onChangeMangaSearchQuery: (String?) -> Unit = {},
    scrollable: Boolean = false,
    animeSearchQuery: String? = null,
    onChangeAnimeSearchQuery: (String?) -> Unit = {},
    novelSearchQuery: String? = null,
    onChangeNovelSearchQuery: (String?) -> Unit = {},
    isMangaTab: (Int) -> Boolean = { it % 2 == 1 },
    isNovelTab: (Int) -> Boolean = { false },
    showCompactHeader: Boolean = false,
    userName: String? = null,
    userAvatar: String? = null,
    onAvatarClick: (() -> Unit)? = null,
    onNameClick: (() -> Unit)? = null,
    applyStatusBarsPadding: Boolean = true,
    showTabs: Boolean = true,
    showTabRowBorder: Boolean = true,
    instantTabSwitching: Boolean = false,
    highlightSearchAction: Boolean = false,
    highlightedActionTitle: String? = null,
    extraSearchToActionsGap: Dp = 0.dp,
    extraActionGapAfterTitle: String? = null,
    extraHeaderContent: @Composable () -> Unit = {},
    backgroundOverlay: @Composable androidx.compose.foundation.layout.BoxScope.() -> Unit = {},
    disablePagerScroll: Boolean = false,
    beyondViewportPageCount: Int = 0,
) {
    val auroraAdaptiveSpec = rememberAuroraAdaptiveSpec()
    val contentMaxWidthDp = auroraAdaptiveSpec.updatesMaxWidthDp ?: auroraAdaptiveSpec.entryMaxWidthDp
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val density = LocalDensity.current
    val switchThresholdPx = with(density) { 120.dp.toPx() }
    val maxBouncePx = with(density) { 16.dp.toPx() }
    var instantSelectedPage by rememberSaveable { mutableIntStateOf(0) }
    var previousInstantTabSwitching by remember { mutableStateOf(instantTabSwitching) }
    val currentPage = if (tabs.isEmpty()) {
        0
    } else if (instantTabSwitching) {
        instantSelectedPage.coerceIn(0, tabs.lastIndex)
    } else {
        state.currentPage.coerceIn(0, tabs.lastIndex)
    }

    val isMangaPage = isMangaTab(currentPage)
    val isNovelPage = isNovelTab(currentPage)
    val activeSearchQuery = when {
        isNovelPage -> novelSearchQuery
        isMangaPage -> mangaSearchQuery
        else -> animeSearchQuery
    }
    val onChangeSearchQuery = when {
        isNovelPage -> onChangeNovelSearchQuery
        isMangaPage -> onChangeMangaSearchQuery
        else -> onChangeAnimeSearchQuery
    }
    val isSearchActive = activeSearchQuery != null

    val colors = AuroraTheme.colors
    var edgeBounceTargetPx by remember { mutableFloatStateOf(0f) }
    val edgeBounceOffsetPx by animateFloatAsState(
        targetValue = edgeBounceTargetPx,
        label = "auroraEdgeBounce",
    )

    val tabScrollSpec = remember {
        spring<Float>(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = 440f,
        )
    }
    val onTabSelected: (Int) -> Unit = remember(tabs.size, instantTabSwitching, state, scope) {
        { index ->
            if (tabs.isNotEmpty()) {
                val targetIndex = index.coerceIn(0, tabs.lastIndex)
                if (instantTabSwitching) {
                    instantSelectedPage = targetIndex
                } else {
                    scope.launch {
                        state.animateScrollToPage(
                            page = targetIndex,
                            animationSpec = tabScrollSpec,
                        )
                    }
                }
            }
        }
    }

    LaunchedEffect(instantTabSwitching, instantSelectedPage, state.currentPage, tabs.size) {
        if (tabs.isEmpty()) return@LaunchedEffect
        if (!instantTabSwitching && !previousInstantTabSwitching) {
            if (instantSelectedPage != state.currentPage) {
                instantSelectedPage = state.currentPage.coerceIn(0, tabs.lastIndex)
            }
            return@LaunchedEffect
        }

        val decision = resolveAuroraInstantTabSync(
            instantTabSwitching = instantTabSwitching,
            previousInstantTabSwitching = previousInstantTabSwitching,
            stateCurrentPage = state.currentPage,
            instantSelectedPage = instantSelectedPage,
            lastIndex = tabs.lastIndex,
        )

        decision.selectedPage?.let { instantSelectedPage = it }
        decision.pagerPage?.let { targetIndex ->
            if (state.currentPage != targetIndex) {
                state.scrollToPage(targetIndex)
            }
        }

        previousInstantTabSwitching = decision.nextPreviousInstantTabSwitching
    }

    val hostScaffoldContentPadding = LocalHostScaffoldContentPadding.current
    val tabContentPadding = resolveTabbedScreenAuroraContentPadding(
        hostContentPadding = hostScaffoldContentPadding,
        layoutDirection = LocalLayoutDirection.current,
    )

    AuroraBackground(
        modifier = modifier,
    ) {
        backgroundOverlay()
        Column(modifier = Modifier.fillMaxSize()) {
            if (applyStatusBarsPadding) {
                Spacer(modifier = Modifier.statusBarsPadding())
                Spacer(modifier = Modifier.height(5.dp))
            }

            if (!showCompactHeader && titleRes != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .auroraCenteredMaxWidth(contentMaxWidthDp),
                ) {
                    AuroraTabHeader(
                        title = stringResource(titleRes),
                        isSearchActive = isSearchActive,
                        searchQuery = activeSearchQuery ?: "",
                        onSearchClick = { onChangeSearchQuery("") },
                        onSearchClose = { onChangeSearchQuery(null) },
                        onSearchQueryChange = { onChangeSearchQuery(it) },
                        tabs = tabs,
                        currentPage = currentPage,
                        navigateUp = tabs.getOrNull(currentPage)?.navigateUp,
                        highlightSearchAction = highlightSearchAction,
                        highlightedActionTitle = highlightedActionTitle,
                        extraSearchToActionsGap = extraSearchToActionsGap,
                        extraActionGapAfterTitle = extraActionGapAfterTitle,
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .auroraCenteredMaxWidth(contentMaxWidthDp),
            ) {
                extraHeaderContent()
            }

            // Add tabs for Browse
            if (showTabs) {
                Spacer(modifier = Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .auroraCenteredMaxWidth(contentMaxWidthDp),
                ) {
                    AuroraTabRow(
                        tabs = tabs,
                        selectedIndex = currentPage,
                        onTabSelected = onTabSelected,
                        scrollable = scrollable,
                        showBorder = showTabRowBorder,
                    )
                }
            }

            if (instantTabSwitching) {
                val tabState = TabState(
                    tabs = tabs,
                    selectedIndex = currentPage,
                    onTabSelected = onTabSelected,
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .auroraCenteredMaxWidth(contentMaxWidthDp)
                        .pointerInput(currentPage, tabs.size, switchThresholdPx, maxBouncePx) {
                            var totalDragPx = 0f
                            detectHorizontalDragGestures(
                                onDragStart = {
                                    totalDragPx = 0f
                                    edgeBounceTargetPx = 0f
                                },
                                onHorizontalDrag = { change, dragAmount ->
                                    if (!change.isConsumed) {
                                        totalDragPx += dragAmount
                                    }
                                },
                                onDragCancel = {
                                    totalDragPx = 0f
                                    edgeBounceTargetPx = 0f
                                },
                                onDragEnd = {
                                    val decision = resolveInstantTabSwitch(
                                        currentIndex = currentPage,
                                        lastIndex = tabs.lastIndex,
                                        totalDragPx = totalDragPx,
                                        switchThresholdPx = switchThresholdPx,
                                    )

                                    if (decision.shouldBounceEdge) {
                                        val direction = if (totalDragPx > 0f) 1f else -1f
                                        scope.launch {
                                            edgeBounceTargetPx = direction * maxBouncePx
                                            delay(90)
                                            edgeBounceTargetPx = 0f
                                        }
                                    } else {
                                        edgeBounceTargetPx = 0f
                                    }

                                    if (decision.targetIndex != currentPage) {
                                        onTabSelected(decision.targetIndex)
                                    }

                                    totalDragPx = 0f
                                },
                            )
                        }
                        .offset { IntOffset(edgeBounceOffsetPx.roundToInt(), 0) },
                ) {
                    if (tabs.isNotEmpty()) {
                        val page = currentPage
                        key(page) {
                            CompositionLocalProvider(LocalTabState provides tabState) {
                                tabs[page].content(
                                    tabContentPadding,
                                    snackbarHostState,
                                )
                            }
                        }
                    }
                }
            } else {
                Box(modifier = Modifier.fillMaxSize()) {
                    val sharedTabState = remember(tabs, currentPage, onTabSelected) {
                        TabState(
                            tabs = tabs,
                            selectedIndex = currentPage,
                            onTabSelected = onTabSelected,
                        )
                    }
                    HorizontalPager(
                        modifier = Modifier.fillMaxSize(),
                        state = state,
                        beyondViewportPageCount = beyondViewportPageCount.coerceAtLeast(0),
                        key = { it },
                        verticalAlignment = Alignment.Top,
                        userScrollEnabled = !disablePagerScroll,
                    ) { page ->
                        CompositionLocalProvider(LocalTabState provides sharedTabState) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .auroraCenteredMaxWidth(contentMaxWidthDp),
                            ) {
                                tabs[page].content(
                                    tabContentPadding,
                                    snackbarHostState,
                                )
                            }
                        }
                    }
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }
}

@Composable
private fun AuroraTabHeader(
    title: String,
    isSearchActive: Boolean,
    searchQuery: String,
    onSearchClick: () -> Unit,
    onSearchClose: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    tabs: ImmutableList<TabContent>,
    currentPage: Int,
    navigateUp: (() -> Unit)?,
    highlightSearchAction: Boolean,
    highlightedActionTitle: String?,
    extraSearchToActionsGap: Dp,
    extraActionGapAfterTitle: String?,
) {
    val colors = AuroraTheme.colors
    val appHaptics = LocalAppHaptics.current
    val currentTab = tabs.getOrNull(currentPage)
    val actions = currentTab?.actions.orEmpty()
    val iconActions = actions.filterIsInstance<AppBar.Action>()
    val overflowActions = actions.filterIsInstance<AppBar.OverflowAction>()
    var showOverflowMenu by remember { mutableStateOf(false) }
    val searchFocusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current

    LaunchedEffect(isSearchActive) {
        if (isSearchActive) {
            searchFocusRequester.requestFocus()
            keyboardController?.show()
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = if (isSearchActive) 8.dp else 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (navigateUp != null) {
            AuroraTopBarIconButton(
                onClick = navigateUp,
                icon = Icons.AutoMirrored.Outlined.ArrowBack,
                contentDescription = stringResource(MR.strings.action_bar_up_description),
            )
            Spacer(modifier = Modifier.width(12.dp))
        }

        if (isSearchActive) {
            TextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                modifier = Modifier
                    .weight(1f)
                    .focusRequester(searchFocusRequester)
                    .then(
                        if (colors.isDark) {
                            Modifier.border(
                                width = 1.dp,
                                brush = Brush.verticalGradient(
                                    listOf(
                                        Color.White.copy(alpha = 0.20f),
                                        Color.White.copy(alpha = 0.05f),
                                    ),
                                ),
                                shape = CircleShape,
                            )
                        } else {
                            Modifier.border(
                                width = 1.dp,
                                brush = Brush.verticalGradient(
                                    listOf(
                                        Color.Black.copy(alpha = 0.12f),
                                        Color.Black.copy(alpha = 0.04f),
                                    ),
                                ),
                                shape = CircleShape,
                            )
                        },
                    ),
                placeholder = {
                    Text(
                        text = stringResource(MR.strings.action_search),
                        color = colors.textSecondary,
                    )
                },
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = if (colors.isDark) Color.White.copy(alpha = 0.05f) else Color.Transparent,
                    unfocusedContainerColor = if (colors.isDark) Color.White.copy(alpha = 0.05f) else Color.Transparent,
                    focusedTextColor = colors.textPrimary,
                    unfocusedTextColor = colors.textPrimary,
                    cursorColor = colors.accent,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                ),
                shape = CircleShape,
                singleLine = true,
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = null,
                        tint = if (colors.isDark) colors.textSecondary.copy(alpha = 0.70f) else colors.textSecondary,
                    )
                },
                trailingIcon = {
                    IconButton(
                        onClick = {
                            appHaptics.tap()
                            onSearchClose()
                        },
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = null,
                            tint = colors.textSecondary,
                        )
                    }
                },
            )
        } else {
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart,
            ) {
                AuroraTopBarTitleText(title = title)
            }

            // Do not insert Spacer children here: Arrangement.spacedBy already puts 12.dp
            // between siblings, so an extra Spacer would double-count (12 + width + 12).
            // Extra gaps are applied as start padding on the next icon instead.
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (currentTab?.searchEnabled == true) {
                    AuroraTopBarIconButton(
                        onClick = onSearchClick,
                        icon = Icons.Filled.Search,
                        contentDescription = stringResource(MR.strings.action_search),
                        tint = if (highlightSearchAction) colors.accent else colors.textPrimary,
                    )
                }

                iconActions.forEachIndexed { index, appBarAction ->
                    val buttonModifier = if (
                        index == 0 &&
                        currentTab?.searchEnabled == true &&
                        extraSearchToActionsGap > 0.dp
                    ) {
                        Modifier.padding(start = extraSearchToActionsGap)
                    } else {
                        Modifier
                    }
                    AuroraTopBarIconButton(
                        onClick = appBarAction.onClick,
                        icon = appBarAction.icon,
                        contentDescription = appBarAction.title,
                        tint = if (appBarAction.title == highlightedActionTitle) {
                            colors.accent
                        } else {
                            colors.textPrimary
                        },
                        modifier = buttonModifier,
                        iconRotation = appBarAction.iconRotation,
                    )
                }

                if (overflowActions.isNotEmpty()) {
                    Box {
                        AuroraTopBarIconButton(
                            onClick = { showOverflowMenu = true },
                            icon = Icons.Outlined.MoreVert,
                            contentDescription = stringResource(MR.strings.action_menu_overflow_description),
                        )

                        AuroraEntryDropdownMenu(
                            expanded = showOverflowMenu,
                            onDismissRequest = { showOverflowMenu = false },
                        ) {
                            overflowActions.forEach { action ->
                                AuroraEntryDropdownMenuItem(
                                    text = action.title,
                                    leadingIcon = action.icon,
                                    onClick = {
                                        action.onClick()
                                        showOverflowMenu = false
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun AuroraTabRow(
    tabs: ImmutableList<TabContent>,
    selectedIndex: Int,
    onTabSelected: (Int) -> Unit,
    scrollable: Boolean,
    showBorder: Boolean = true,
    compact: Boolean = false,
    horizontalPadding: Dp = 16.dp,
) {
    val colors = AuroraTheme.colors
    val scrollState = rememberScrollState()
    val tabWidths = remember { mutableStateMapOf<Int, Float>() }
    val tabHeights = remember { mutableStateMapOf<Int, Float>() }
    val tabPositionsX = remember { mutableStateMapOf<Int, Float>() }
    val tabPositionsY = remember { mutableStateMapOf<Int, Float>() }
    var containerWidthPx by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current
    val initialFontSizeSp = resolveAuroraTabInitialFontSizeSp(
        tabCount = tabs.size,
        compact = compact,
        scrollable = scrollable,
    )
    var dynamicFontSizeSp by remember(tabs.size, compact, scrollable, containerWidthPx) {
        mutableFloatStateOf(initialFontSizeSp)
    }
    val tabHorizontalPadding = resolveAuroraTabHorizontalPaddingDp(
        tabCount = tabs.size,
        compact = compact,
        scrollable = scrollable,
    )

    // Auto-scroll to center the selected tab when scrollable (except first two).
    LaunchedEffect(selectedIndex, containerWidthPx) {
        if (!scrollable || containerWidthPx <= 0) return@LaunchedEffect

        if (selectedIndex <= 1) {
            if (scrollState.value != 0) {
                scrollState.animateScrollTo(0, animationSpec = tween(durationMillis = 350))
            }
            return@LaunchedEffect
        }

        val leftPaddingPx = with(density) { 6.dp.toPx() }
        val spacingPx = with(density) { 8.dp.toPx() }
        val accumulatedWidth = (0 until selectedIndex).sumOf { (tabWidths[it] ?: 0f).roundToInt() }
        val currentTabWidth = (tabWidths[selectedIndex] ?: 0f).roundToInt()
        if (currentTabWidth == 0) return@LaunchedEffect

        val tabCenter = leftPaddingPx + accumulatedWidth + selectedIndex * spacingPx + currentTabWidth / 2f
        val targetScroll = (tabCenter - containerWidthPx / 2f).coerceAtLeast(0f).toInt()

        if (scrollState.value != targetScroll) {
            scrollState.animateScrollTo(targetScroll, animationSpec = tween(durationMillis = 350))
        }
    }

    val menuBorderBrush = remember(colors) { auroraMenuRimLightBrush(colors) }
    val tabContainerColor = resolveAuroraTabContainerColor(colors)
    val isLightTheme = !colors.isDark && !colors.isEInk
    val showBorderFinal = showBorder && (colors.isDark || colors.isEInk)
    val tabShape = CircleShape

    val selectedTabBrush = remember(colors.accent) {
        Brush.verticalGradient(
            colors = listOf(
                if (colors.isDark) {
                    lerp(colors.accent, Color.White, 0.18f).copy(alpha = 0.32f)
                } else {
                    colors.accent.copy(alpha = 0.20f)
                },
                if (colors.isDark) {
                    colors.accent.copy(alpha = 0.18f)
                } else {
                    Color.White.copy(alpha = 0.40f)
                },
            ),
        )
    }
    val selectedTabBorderColor = remember(colors) { resolveAuroraTabSelectionBorderColor(colors) }
    val winterState = LocalWinterSeasonState.current
    val winterTabEffectsActive = winterState.seasonalEnabled &&
        winterState.act != WinterAct.OFF &&
        !colors.isEInk &&
        !winterState.suppressCapsuleFrost
    val winterPillGlintActive = winterTabEffectsActive &&
        winterState.renderTier == WinterRenderTier.FULL_ANIMATED
    val winterGlintPath = remember { Path() }
    val winterPillGlintAnim = remember { androidx.compose.animation.core.Animatable(1f) }
    var winterPrevTabIdx by remember { mutableIntStateOf(selectedIndex) }
    LaunchedEffect(selectedIndex, winterPillGlintActive) {
        if (!winterPillGlintActive) {
            winterPillGlintAnim.snapTo(1f)
            winterPrevTabIdx = selectedIndex
            return@LaunchedEffect
        }
        if (selectedIndex != winterPrevTabIdx) {
            winterPrevTabIdx = selectedIndex
            winterPillGlintAnim.snapTo(0f)
            winterPillGlintAnim.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = 560,
                    easing = androidx.compose.animation.core.FastOutSlowInEasing,
                ),
            )
        }
    }

    val activeWidth = tabWidths[selectedIndex] ?: 0f
    val activeHeight = tabHeights[selectedIndex] ?: 0f
    val activeX = tabPositionsX[selectedIndex] ?: 0f
    val activeY = tabPositionsY[selectedIndex] ?: 0f

    val activeLeft = activeX
    val activeRight = activeX + activeWidth

    // Asymmetric spring stretch (variant A): sticky leading/trailing for whole travel.
    val (leftSpring, rightSpring) = rememberAsymmetricTabEdgeSprings(selectedIndex)
    val bodySpring = remember {
        auroraTabEdgeSpring(AURORA_TAB_LEADING_STIFFNESS)
    }

    // Read animated pill geometry strictly inside drawBehind {} so 120Hz spring
    // frames never recompose the tab bar or its children.
    val animatedLeftState = animateFloatAsState(
        targetValue = activeLeft,
        animationSpec = leftSpring,
        label = "tabLeft",
    )
    val animatedRightState = animateFloatAsState(
        targetValue = activeRight,
        animationSpec = rightSpring,
        label = "tabRight",
    )
    val animatedHeightState = animateFloatAsState(
        targetValue = activeHeight,
        animationSpec = bodySpring,
        label = "tabHeight",
    )
    val animatedYState = animateFloatAsState(
        targetValue = activeY,
        animationSpec = bodySpring,
        label = "tabY",
    )

    val uiPreferences = remember { Injekt.get<UiPreferences>() }
    val showTabGlowPref by uiPreferences.showTabGlow().collectAsState()
    val debugBypassLocks by uiPreferences.debugBypassTreasuryLocks().collectAsState()
    val unlockableManager = remember { Injekt.get<UnlockableManager>() }
    val showTabGlow =
        showTabGlowPref && (debugBypassLocks || unlockableManager.isUnlockableAvailable("special_tab_glow"))

    val glowCapsulePath = remember { Path() }
    val lightBgBrush = remember {
        Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = 0.78f),
                Color.White.copy(alpha = 0.68f),
                Color.White.copy(alpha = 0.60f),
            ),
        )
    }
    val lightBorderGlowBrush = remember(colors.accent) {
        Brush.verticalGradient(
            listOf(
                colors.accent.copy(alpha = 0.55f),
                colors.accent.copy(alpha = 0.28f),
                colors.accent.copy(alpha = 0.12f),
            ),
        )
    }
    val lightBorderPlainBrush = remember {
        Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = 0.75f),
                Color.White.copy(alpha = 0.28f),
                Color.White.copy(alpha = 0.12f),
            ),
        )
    }
    val darkCombinedBorderBrush = remember(colors.accent) {
        Brush.verticalGradient(
            colorStops = arrayOf(
                0.00f to Color.White.copy(alpha = 0.38f),
                0.35f to Color.White.copy(alpha = 0.15f),
                0.65f to colors.accent.copy(alpha = 0.15f),
                1.00f to colors.accent.copy(alpha = 0.50f),
            ),
        )
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPadding)
            .zIndex(if (winterTabEffectsActive) 2f else 0f)
            .winterTabSwitchWake(
                selectedIndex = selectedIndex,
                tabCount = tabs.size,
                winterState = winterState,
                colors = colors,
                suppress = !winterTabEffectsActive,
                drawGlint = false,
            )
            .winterSnowCap(
                winterState = winterState,
                colors = colors,
                horizontalInset = 24.dp,
                capHeight = 6.dp,
                suppress = !winterTabEffectsActive,
            ),
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (showTabGlow && !colors.isEInk) {
                        val glowColor = colors.accent
                        Modifier
                            .zIndex(1f)
                            .drawBehind {
                                // Cosmetic reward: a soft warm halo around the whole capsule.
                                // The capsule shape is clipped OUT (ClipOp.Difference) so the bloom
                                // is only painted OUTSIDE the bar. This prevents the translucent tab
                                // container from revealing layered "waves" across the tabs, while
                                // still giving an ambient glow that is strongest along the bottom.
                                val radiusPx = size.height / 2f
                                glowCapsulePath.reset()
                                glowCapsulePath.addRoundRect(
                                    RoundRect(
                                        left = 0f,
                                        top = 0f,
                                        right = size.width,
                                        bottom = size.height,
                                        cornerRadius = CornerRadius(radiusPx, radiusPx),
                                    ),
                                )
                                clipPath(glowCapsulePath, clipOp = ClipOp.Difference) {
                                    // Bottom rim light only. Each thin layer is the capsule shape
                                    // pushed DOWNWARD (and barely widened), so once the capsule is
                                    // clipped out only a soft band below the bar remains. Stacking
                                    // many low-alpha layers yields a smooth bottom glow with no ring
                                    // around the top or sides.
                                    val steps = 10
                                    val maxDrop = 5.dp.toPx()
                                    val maxSideSpread = 0.dp.toPx()
                                    val layerAlpha = 0.029f
                                    for (i in steps downTo 1) {
                                        val t = i / steps.toFloat()
                                        val drop = maxDrop * t
                                        val spread = maxSideSpread * t
                                        drawRoundRect(
                                            color = glowColor.copy(alpha = layerAlpha),
                                            topLeft = Offset(-spread, drop),
                                            size = Size(
                                                width = size.width + spread * 2f,
                                                height = size.height,
                                            ),
                                            cornerRadius = CornerRadius(radiusPx, radiusPx),
                                        )
                                    }
                                }
                            }
                    } else {
                        Modifier
                    },
                )
                .then(
                    if (isLightTheme) {
                        Modifier
                            .drawBehind {
                                val radius = size.height / 2f
                                val cornerRadius = CornerRadius(radius, radius)

                                val neutralOffsetY = 3.dp.toPx()
                                val warmOffsetY = 5.dp.toPx()

                                val neutralInset = 1.dp.toPx()
                                val warmInset = 3.dp.toPx()

                                // 1. Neutral shadow
                                drawRoundRect(
                                    color = Color.Black.copy(alpha = 0.035f),
                                    topLeft = Offset(x = neutralInset, y = neutralOffsetY),
                                    size = Size(width = size.width - neutralInset * 2, height = size.height),
                                    cornerRadius = cornerRadius,
                                )

                                // 2. Accent glow
                                drawRoundRect(
                                    color = colors.accent.copy(alpha = 0.025f),
                                    topLeft = Offset(x = warmInset, y = warmOffsetY),
                                    size = Size(width = size.width - warmInset * 2, height = size.height),
                                    cornerRadius = cornerRadius,
                                )
                            }
                            .background(
                                brush = lightBgBrush,
                                shape = tabShape,
                            )
                            .border(
                                width = 1.dp,
                                brush = if (showTabGlow) lightBorderGlowBrush else lightBorderPlainBrush,
                                shape = tabShape,
                            )
                    } else if (colors.isDark && !colors.isEInk) {
                        Modifier
                            .auroraCardStyle(
                                colors = colors,
                                shape = tabShape,
                                applyDarkRimLight = !showTabGlow,
                                applyDarkShadow = false,
                            )
                            .then(
                                if (showTabGlow) {
                                    Modifier.border(
                                        width = 1.dp,
                                        brush = darkCombinedBorderBrush,
                                        shape = tabShape,
                                    )
                                } else {
                                    Modifier
                                },
                            )
                    } else {
                        Modifier
                    },
                )
                .then(
                    if (winterTabEffectsActive) {
                        Modifier.winterFrostedCapsule(
                            winterState = winterState,
                            colors = colors,
                            shape = tabShape,
                        )
                    } else {
                        Modifier
                    },
                ),
            shape = tabShape,
            colors = CardDefaults.cardColors(
                containerColor = if (isLightTheme) Color.Transparent else tabContainerColor,
            ),
            border = if (showBorderFinal) {
                if (colors.isDark) {
                    null
                } else {
                    BorderStroke(0.75.dp, menuBorderBrush)
                }
            } else {
                null
            },
            elevation = CardDefaults.cardElevation(
                defaultElevation = 0.dp,
            ),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .onSizeChanged { containerWidthPx = it.width }
                    .padding(6.dp)
                    .then(if (scrollable) Modifier.horizontalScroll(scrollState) else Modifier)
                    .drawBehind {
                        val animatedLeft = animatedLeftState.value
                        val animatedRight = animatedRightState.value
                        val animatedHeight = animatedHeightState.value
                        val animatedY = animatedYState.value
                        if (animatedRight > animatedLeft && animatedHeight > 0f) {
                            val minWidth = minOf(activeWidth, animatedHeight)
                            val drawWidth = (animatedRight - animatedLeft).coerceAtLeast(minWidth)
                            val drawX = if (animatedRight - animatedLeft < minWidth) {
                                animatedLeft - (minWidth - (animatedRight - animatedLeft)) / 2f
                            } else {
                                animatedLeft
                            }

                            val radiusPx = (animatedHeight / 2f) *
                                resolveAsymmetricTabStretchRadiusFactor(drawWidth, activeWidth.coerceAtLeast(1f))
                            drawRoundRect(
                                brush = selectedTabBrush,
                                topLeft = Offset(drawX, animatedY),
                                size = Size(drawWidth, animatedHeight),
                                cornerRadius = CornerRadius(radiusPx, radiusPx),
                            )
                            drawRoundRect(
                                color = selectedTabBorderColor,
                                topLeft = Offset(drawX, animatedY),
                                size = Size(drawWidth, animatedHeight),
                                cornerRadius = CornerRadius(radiusPx, radiusPx),
                                style = Stroke(width = 1.dp.toPx()),
                            )
                            if (winterPillGlintActive) {
                                drawWinterPillGlint(
                                    left = drawX,
                                    top = animatedY,
                                    width = drawWidth,
                                    height = animatedHeight,
                                    cornerRadiusPx = radiusPx,
                                    progress = winterPillGlintAnim.value,
                                    warm = winterState.thermalProfile == WinterThermalProfile.WARM_HEARTH,
                                    isDark = colors.isDark,
                                    clipPathCache = winterGlintPath,
                                )
                            }
                        }
                    },
                horizontalArrangement = if (scrollable) Arrangement.spacedBy(8.dp) else Arrangement.SpaceEvenly,
            ) {
                tabs.forEachIndexed { index, tab ->
                    val isSelected = index == selectedIndex
                    val isExtensionsTab = tab.titleRes == tachiyomi.i18n.aniyomi.AYMR.strings.label_manga_extensions ||
                        tab.titleRes == tachiyomi.i18n.aniyomi.AYMR.strings.label_anime_extensions ||
                        tab.titleRes == tachiyomi.i18n.aniyomi.AYMR.strings.label_novel_extensions
                    val tabModifier = if (scrollable) {
                        Modifier
                    } else {
                        Modifier.weight(1f)
                    }.then(
                        if (isExtensionsTab) {
                            Modifier.coachAnchor(eu.kanade.presentation.tutorial.TipAnchor.ADD_REPO_BUTTON)
                        } else {
                            Modifier
                        },
                    )
                    AuroraTab(
                        text = stringResource(tab.titleRes),
                        isSelected = isSelected,
                        badgeCount = tab.badgeNumber,
                        onClick = { onTabSelected(index) },
                        fillAvailableWidth = !scrollable,
                        compact = compact,
                        horizontalPadding = tabHorizontalPadding,
                        fontSize = dynamicFontSizeSp.sp,
                        onTextOverflow = if (!scrollable) {
                            {
                                if (dynamicFontSizeSp > 9.5f) {
                                    dynamicFontSizeSp = (dynamicFontSizeSp - 0.5f).coerceAtLeast(9.5f)
                                }
                            }
                        } else {
                            null
                        },
                        modifier = tabModifier
                            .onGloballyPositioned { coords ->
                                val w = coords.size.width.toFloat()
                                val h = coords.size.height.toFloat()
                                val pos = coords.positionInParent()
                                if (tabWidths[index] != w) tabWidths[index] = w
                                if (tabHeights[index] != h) tabHeights[index] = h
                                if (tabPositionsX[index] != pos.x) tabPositionsX[index] = pos.x
                                if (tabPositionsY[index] != pos.y) tabPositionsY[index] = pos.y
                            },
                    )
                }
            }
        }
    }
} // close AuroraTabRow

internal fun resolveAuroraTabHorizontalPaddingDp(
    tabCount: Int,
    compact: Boolean,
    scrollable: Boolean,
): Dp {
    return when {
        !scrollable && tabCount >= 4 -> 6.dp
        compact -> 10.dp
        else -> 16.dp
    }
}

internal fun resolveAuroraTabInitialFontSizeSp(
    tabCount: Int,
    compact: Boolean,
    scrollable: Boolean,
): Float {
    return when {
        compact -> 12f
        !scrollable && tabCount >= 4 -> 12.5f
        else -> 14f
    }
}

@Composable
internal fun AuroraTab(
    text: String,
    isSelected: Boolean,
    badgeCount: Int?,
    onClick: () -> Unit,
    fillAvailableWidth: Boolean = false,
    compact: Boolean = false,
    horizontalPadding: Dp = if (compact) 10.dp else 16.dp,
    fontSize: TextUnit = if (compact) 12.sp else 14.sp,
    onTextOverflow: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val colors = AuroraTheme.colors
    val appHaptics = LocalAppHaptics.current
    val tabShape = CircleShape
    val maxTabTextWidth = if (!fillAvailableWidth) {
        (LocalConfiguration.current.screenWidthDp.dp - 72.dp).coerceAtMost(220.dp)
    } else {
        Dp.Unspecified
    }

    Box(
        modifier = modifier
            .clip(tabShape)
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() },
            ) {
                appHaptics.tap()
                onClick()
            }
            .padding(horizontal = horizontalPadding, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = if (fillAvailableWidth) Modifier.fillMaxWidth() else Modifier,
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Text(
                text = text,
                modifier = if (fillAvailableWidth) {
                    // fill = false: лейбл не растягивается на весь слот, иначе он
                    // центрируется внутри слота, а бейдж прибивается к краю — между
                    // ними «дырка» в полслота. Группа «лейбл+бейдж» центрируется
                    // Arrangement.Center, зазор = только Spacer.
                    Modifier.weight(1f, fill = false)
                } else {
                    Modifier.widthIn(max = maxTabTextWidth)
                },
                color = if (isSelected) {
                    colors.textPrimary
                } else if (colors.isDark) {
                    colors.textPrimary.copy(alpha = 0.65f)
                } else {
                    colors.textSecondary
                },
                style = resolveAuroraTabTextStyle(
                    baseStyle = MaterialTheme.typography.bodyLarge,
                    isSelected = isSelected,
                    fontSize = fontSize,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                softWrap = false,
                textAlign = TextAlign.Center,
                onTextLayout = { result ->
                    if (result.hasVisualOverflow) {
                        onTextOverflow?.invoke()
                    }
                },
            )

            if (badgeCount != null && badgeCount > 0) {
                Spacer(modifier = Modifier.width(if (compact) 4.dp else 6.dp))
                // defaultMinSize вместо size: двух-/трёхзначные счётчики (99, 120)
                // центрируются в «пилюле», а не вылезают из фиксированного круга.
                Box(
                    modifier = Modifier
                        .defaultMinSize(
                            minWidth = if (compact) 16.dp else 18.dp,
                            minHeight = if (compact) 16.dp else 18.dp,
                        )
                        .background(colors.accent, CircleShape)
                        .padding(horizontal = if (compact) 4.dp else 5.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (badgeCount > 99) "99+" else badgeCount.toString(),
                        color = colors.textOnAccent,
                        fontSize = if (compact) 9.sp else 10.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

internal fun resolveAuroraTabTextStyle(
    baseStyle: TextStyle,
    isSelected: Boolean,
    fontSize: TextUnit = 14.sp,
): TextStyle {
    return TextStyle(
        fontFamily = baseStyle.fontFamily,
        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
        fontSize = fontSize,
        hyphens = Hyphens.None,
    )
}

internal fun auroraMenuRimLightAlphaStops(): List<Pair<Float, Float>> {
    return listOf(
        0.00f to 0.24f,
        0.28f to 0.12f,
        0.62f to 0.00f,
        1.00f to 0.00f,
    )
}

internal fun auroraLightTopRimBrush(colors: AuroraColors): Brush {
    val topColor = colors.accent
    return Brush.verticalGradient(
        colorStops = arrayOf(
            0.00f to topColor.copy(alpha = 0.30f),
            0.06f to topColor.copy(alpha = 0.15f),
            0.18f to topColor.copy(alpha = 0.05f),
            0.35f to Color.Transparent,
            1.00f to Color.Transparent,
        ),
    )
}

internal fun auroraMenuRimLightBrush(colors: AuroraColors): Brush {
    if (colors.isEInk) {
        return Brush.verticalGradient(
            colorStops = arrayOf(
                0.00f to Color(0xFFE8E8E8),
                0.28f to Color(0xFFD4D4D4),
                0.62f to Color(0xFFC0C0C0),
                1.00f to Color(0xFFB4B4B4),
            ),
        )
    }
    val stops = auroraMenuRimLightAlphaStops()
        .map { (stop, alpha) ->
            stop to if (colors.isDark) {
                Color.White.copy(alpha = alpha)
            } else {
                colors.accent.copy(alpha = alpha * 0.5f)
            }
        }
        .toTypedArray()
    return Brush.verticalGradient(colorStops = stops)
}

internal fun resolveAuroraTabContainerColor(colors: AuroraColors): Color {
    if (colors.isEInk) {
        return Color(0xFFF6F6F6)
    }
    return if (colors.isDark) {
        Color.White.copy(alpha = 0.05f)
    } else {
        Color.Transparent
    }
}

internal fun resolveAuroraTabSelectionBorderColor(colors: AuroraColors): Color {
    if (colors.isEInk) {
        return Color(0xFF9A9A9A)
    }
    return if (colors.isDark) {
        colors.accent.copy(alpha = 0.25f)
    } else {
        colors.accent.copy(alpha = 0.28f)
    }
}
