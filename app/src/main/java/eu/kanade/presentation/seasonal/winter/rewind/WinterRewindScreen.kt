package eu.kanade.presentation.seasonal.winter.rewind

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import cafe.adriel.voyager.core.model.ScreenModel
import cafe.adriel.voyager.core.model.rememberScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.presentation.seasonal.winter.LocalWinterSeasonState
import eu.kanade.presentation.seasonal.winter.isWinterRussianLocale
import eu.kanade.presentation.seasonal.winter.sanitizeWinterDebugOverride
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.i18n.stringResource
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

@Immutable
data class WinterRewindUiState(
    val snapshot: WinterRewindSnapshot? = null,
    val slideIndex: Int = 0,
    val slideDirection: Int = 1,
    val inStudio: Boolean = false,
    val cardShowBack: Boolean = false,
    val exportMood: WinterRewindExportMood = WinterRewindExportMood.YORKNEW,
    val isSaving: Boolean = false,
)

class WinterRewindScreenModel(
    private val reviewYear: Int,
    private val isRussian: Boolean,
    private val debugProfileOverride: String,
    private val startInStudio: Boolean,
) : ScreenModel {
    private val _state = MutableStateFlow(WinterRewindUiState(inStudio = startInStudio))
    val state: StateFlow<WinterRewindUiState> = _state.asStateFlow()

    fun load(context: android.content.Context) {
        if (_state.value.snapshot != null) return
        screenModelScope.launch {
            val snapshot = WinterRewindPrebuildManager.loadOrBuildSnapshot(
                context = context.applicationContext ?: context,
                reviewYear = reviewYear,
                isRussian = isRussian,
                debugProfileOverride = debugProfileOverride,
            )
            _state.update { it.copy(snapshot = snapshot, slideIndex = 0) }
        }
    }

    fun nextSlide() {
        val current = _state.value
        val snap = current.snapshot ?: return
        val plan = resolveRewindSlidePlan(snap.isNewbie)
        if (current.slideIndex >= plan.lastIndex) {
            if (!snap.isNewbie) _state.update { it.copy(inStudio = true) }
        } else {
            _state.update { it.copy(slideIndex = it.slideIndex + 1, slideDirection = 1) }
        }
    }

    fun prevSlide() {
        _state.update {
            if (it.slideIndex > 0) it.copy(slideIndex = it.slideIndex - 1, slideDirection = -1) else it
        }
    }

    fun setSlideIndex(index: Int) {
        val current = _state.value
        val snap = current.snapshot ?: return
        val plan = resolveRewindSlidePlan(snap.isNewbie)
        val clamped = index.coerceIn(0, plan.lastIndex)
        if (clamped != current.slideIndex) {
            _state.update {
                it.copy(
                    slideIndex = clamped,
                    slideDirection = if (clamped >= current.slideIndex) 1 else -1,
                )
            }
        }
    }

    fun openStudio() {
        _state.update { it.copy(inStudio = true) }
    }

    fun closeStudio() {
        _state.update { it.copy(inStudio = false) }
    }

    fun toggleCardFace() {
        _state.update { it.copy(cardShowBack = !it.cardShowBack) }
    }

    fun setCardFace(showBack: Boolean) {
        _state.update { it.copy(cardShowBack = showBack) }
    }

    fun setExportMood(mood: WinterRewindExportMood) {
        _state.update { it.copy(exportMood = mood) }
    }

    fun setSaving(saving: Boolean) {
        _state.update { it.copy(isSaving = saving) }
    }
}

class WinterRewindScreen(
    private val startInStudio: Boolean = false,
) : Screen {

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val context = LocalContext.current
        val palette = rememberWinterRewindPalette()
        val seasonState = LocalWinterSeasonState.current
        val isRussian = isWinterRussianLocale()
        val reviewYear = remember(seasonState.effectiveDate) {
            resolveWinterRewindReviewYear(seasonState.effectiveDate)
        }
        val uiPrefs = remember { runCatching { Injekt.get<UiPreferences>() }.getOrNull() }
        val debugProfile = sanitizeWinterDebugOverride(uiPrefs?.winterDebugProfileOverride()?.get() ?: "AUTO")

        val model = rememberScreenModel(tag = "winter_rewind_$reviewYear") {
            WinterRewindScreenModel(
                reviewYear = reviewYear,
                isRussian = isRussian,
                debugProfileOverride = debugProfile,
                startInStudio = startInStudio,
            )
        }
        val state by model.state.collectAsState()
        val scope = rememberCoroutineScope()

        LaunchedEffect(context, reviewYear) {
            uiPrefs?.winterRewindSeenYear()?.set(reviewYear)
            uiPrefs?.winterRewindBannerDismissedYear()?.set(reviewYear)
            model.load(context)
        }

        BackHandler(enabled = state.inStudio) {
            model.closeStudio()
        }

        val snapshot = state.snapshot ?: return
        val rank = remember(snapshot) { resolveWinterRewindRank(snapshot) }
        val rankLabels = rememberRankLabels(rank)
        val plan = remember(snapshot.isNewbie) { resolveRewindSlidePlan(snapshot.isNewbie) }
        val reduceMotion = rememberRewindReduceMotion(palette.isEInk)
        val pagerState = rememberPagerState(
            initialPage = state.slideIndex.coerceIn(0, plan.lastIndex),
            pageCount = { plan.size },
        )
        LaunchedEffect(pagerState.currentPage) {
            model.setSlideIndex(pagerState.currentPage)
        }
        val safeIndex = pagerState.currentPage.coerceIn(0, plan.lastIndex)
        val activeSlide = plan[safeIndex]
        val savedToast = stringResource(AYMR.strings.winter_rewind_studio_saved)
        val brandLabel = stringResource(AYMR.strings.winter_rewind_lic_brand)
        val licenseWord = stringResource(AYMR.strings.winter_rewind_lic_license)
        val dominantMedia = snapshot.mediaShares.firstOrNull()?.key
        val backdropCoverModel = remember(activeSlide, snapshot) {
            when (activeSlide) {
                WinterRewindSlideId.CHAMPION, WinterRewindSlideId.TOP5 ->
                    snapshot.top5.firstOrNull()?.toCoilCoverModel()
                WinterRewindSlideId.SPECIALIZATION ->
                    snapshot.mediaShares.firstOrNull()?.toCoilCoverModel()
                        ?: snapshot.top5.firstOrNull()?.toCoilCoverModel()
                WinterRewindSlideId.CHARACTER -> {
                    val choice = resolveDnaBannerChoice(snapshot)
                    val matched = snapshot.top5.firstOrNull { it.title == choice.sourceTitle }
                    matched?.toCoilCoverModel() ?: choice.imageUrl
                }
                else -> snapshot.top5.getOrNull(1)?.toCoilCoverModel()
                    ?: snapshot.top5.firstOrNull()?.toCoilCoverModel()
            }
        }

        val studioColors = remember(state.exportMood, palette) {
            resolveStudioStageColors(state.exportMood, palette)
        }
        val view = LocalView.current
        val useLightStatusBar = if (state.inStudio) {
            studioColors.isPaperManga || studioColors.isMonochromeEInk
        } else {
            palette.isLight || palette.isEInk
        }
        DisposableEffect(view, useLightStatusBar) {
            val window = (view.context as? android.app.Activity)?.window
            val controller = window?.let { WindowCompat.getInsetsController(it, view) }
            val previous = controller?.isAppearanceLightStatusBars
            controller?.isAppearanceLightStatusBars = useLightStatusBar
            onDispose {
                if (previous != null) {
                    controller.isAppearanceLightStatusBars = previous
                }
            }
        }
        val studioBgTop by animateColorAsState(
            studioColors.bgTop,
            if (reduceMotion) tween(0) else tween(320),
            label = "studioBgTop",
        )
        val studioBgMid by animateColorAsState(
            studioColors.bgMid,
            if (reduceMotion) tween(0) else tween(320),
            label = "studioBgMid",
        )
        val studioBgBottom by animateColorAsState(
            studioColors.bgBottom,
            if (reduceMotion) tween(0) else tween(320),
            label = "studioBgBottom",
        )
        val studioGlow by animateColorAsState(
            studioColors.glow,
            if (reduceMotion) tween(0) else tween(320),
            label = "studioGlow",
        )

        Box(modifier = Modifier.fillMaxSize()) {
            if (state.inStudio) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .drawBehind {
                            drawRect(
                                brush = Brush.verticalGradient(
                                    colors = listOf(studioBgTop, studioBgMid, studioBgBottom),
                                ),
                            )
                            if (!studioColors.isMonochromeEInk) {
                                drawCircle(
                                    brush = Brush.radialGradient(
                                        colors = listOf(studioGlow, Color.Transparent),
                                        center = Offset(size.width * 0.5f, size.height * 0.40f),
                                        radius = size.width * 0.85f,
                                    ),
                                    radius = size.width * 0.85f,
                                    center = Offset(size.width * 0.5f, size.height * 0.40f),
                                )
                                val beam = Path().apply {
                                    moveTo(size.width * 0.16f, 0f)
                                    lineTo(size.width * 0.42f, 0f)
                                    lineTo(size.width * 0.10f, size.height)
                                    lineTo(-size.width * 0.16f, size.height)
                                    close()
                                }
                                drawPath(
                                    path = beam,
                                    brush = Brush.verticalGradient(
                                        listOf(studioColors.beamTint, Color.Transparent),
                                    ),
                                )
                            }
                        },
                )
            } else {
                WinterRewindLivingBackdrop(
                    slide = activeSlide,
                    slideNumber = safeIndex + 1,
                    coverModel = backdropCoverModel,
                    dominantMedia = dominantMedia,
                    palette = palette,
                    pageOffsetProvider = { pagerState.currentPageOffsetFraction },
                    isScrolling = pagerState.isScrollInProgress,
                    reduceMotion = reduceMotion,
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding(),
            ) {
                if (state.inStudio) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(studioColors.orbBg, CircleShape)
                                    .border(
                                        if (studioColors.isMonochromeEInk) 1.5.dp else 1.dp,
                                        studioColors.hairline,
                                        CircleShape,
                                    )
                                    .clickable { model.closeStudio() },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                                    contentDescription = stringResource(AYMR.strings.winter_rewind_prev),
                                    tint = studioColors.text,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.weight(1f),
                            ) {
                                Text(
                                    text = stringResource(AYMR.strings.winter_rewind_studio_eyebrow),
                                    color = studioColors.eyebrow,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 1.sp,
                                )
                                Text(
                                    text = rankLabels.editionName,
                                    color = studioColors.text,
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Spacer(Modifier.size(44.dp))
                        }

                        WinterRewindStudioContent(
                            snapshot = snapshot,
                            rank = rank,
                            rankLabels = rankLabels,
                            palette = palette,
                            showBack = state.cardShowBack,
                            mood = state.exportMood,
                            isSaving = state.isSaving,
                            reduceMotion = reduceMotion,
                            onToggleFace = model::toggleCardFace,
                            onSelectFace = model::setCardFace,
                            onSelectMood = model::setExportMood,
                            onSavePng = {
                                if (state.isSaving) return@WinterRewindStudioContent
                                model.setSaving(true)
                                scope.launch {
                                    val effectiveMood = if (palette.isEInk) {
                                        WinterRewindExportMood.EINK
                                    } else {
                                        state.exportMood
                                    }
                                    val ok = WinterRewindLicenseExporter.saveLicensePng(
                                        context = context,
                                        snapshot = snapshot,
                                        rank = rank,
                                        editionName = rankLabels.editionName,
                                        rarityLabel = rankLabels.rarity,
                                        rankTitle = rankLabels.title,
                                        brandLabel = brandLabel,
                                        licenseWord = licenseWord,
                                        mood = effectiveMood,
                                        palette = palette,
                                    )
                                    model.setSaving(false)
                                    if (ok) {
                                        Toast.makeText(context, savedToast, Toast.LENGTH_SHORT).show()
                                    }
                                }
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        // Top progress bars + EP counter + close orb
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(if (palette.isEInk) 6.dp else 3.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                plan.forEachIndexed { idx, _ ->
                                    val filled = idx <= safeIndex
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxSize()
                                            .clip(CircleShape)
                                            .background(if (filled) palette.crimson else palette.progressInactive)
                                            .then(
                                                if (palette.isEInk) {
                                                    Modifier.border(1.dp, palette.cardBorder, CircleShape)
                                                } else {
                                                    Modifier
                                                },
                                            ),
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Spacer(Modifier.size(44.dp))
                                Row(
                                    modifier = Modifier
                                        .height(36.dp)
                                        .clip(CircleShape)
                                        .background(palette.glassBg, CircleShape)
                                        .border(
                                            if (palette.isEInk) 1.5.dp else 1.dp,
                                            if (palette.isEInk) palette.cardBorder else palette.hairline,
                                            CircleShape,
                                        )
                                        .padding(horizontal = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .background(
                                                if (palette.isEInk) palette.text else palette.crimson,
                                                CircleShape,
                                            ),
                                    )
                                    Text(
                                        text = stringResource(
                                            AYMR.strings.winter_rewind_ep_counter,
                                            safeIndex + 1,
                                            plan.size,
                                            snapshot.year,
                                        ),
                                        color = palette.text,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        maxLines = 1,
                                    )
                                }
                                GlassOrbButton(
                                    palette = palette,
                                    contentDescription = stringResource(AYMR.strings.winter_rewind_close),
                                    onClick = { navigator.pop() },
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = null,
                                        tint = palette.text,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }

                        // HorizontalPager for full swipe navigation + 3-layer parallax offset provider
                        HorizontalPager(
                            state = pagerState,
                            key = { plan[it].name },
                            beyondViewportPageCount = 1,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .padding(top = 12.dp, bottom = 14.dp),
                        ) { page ->
                            val slide = plan[page]
                            val isActivePage = pagerState.currentPage == page
                            val pageOffsetProvider: () -> Float = remember(pagerState, page) {
                                { (pagerState.currentPage - page) + pagerState.currentPageOffsetFraction }
                            }
                            when (slide) {
                                WinterRewindSlideId.COVER -> WinterRewindCoverSlide(
                                    snapshot = snapshot,
                                    rank = rank,
                                    rankLabels = rankLabels,
                                    palette = palette,
                                    isActivePage = isActivePage,
                                    pageOffsetProvider = pageOffsetProvider,
                                    reduceMotion = reduceMotion,
                                )
                                WinterRewindSlideId.SPECIALIZATION -> WinterRewindSpecializationSlide(
                                    snapshot = snapshot,
                                    palette = palette,
                                    isActivePage = isActivePage,
                                    pageOffsetProvider = pageOffsetProvider,
                                    reduceMotion = reduceMotion,
                                )
                                WinterRewindSlideId.CHAMPION -> WinterRewindChampionSlide(
                                    snapshot = snapshot,
                                    palette = palette,
                                    isActivePage = isActivePage,
                                    pageOffsetProvider = pageOffsetProvider,
                                    reduceMotion = reduceMotion,
                                )
                                WinterRewindSlideId.TOP5 -> WinterRewindTop5Slide(
                                    snapshot = snapshot,
                                    palette = palette,
                                    isActivePage = isActivePage,
                                    pageOffsetProvider = pageOffsetProvider,
                                    reduceMotion = reduceMotion,
                                )
                                WinterRewindSlideId.RHYTHM -> WinterRewindRhythmSlide(
                                    snapshot = snapshot,
                                    palette = palette,
                                    isActivePage = isActivePage,
                                    pageOffsetProvider = pageOffsetProvider,
                                    reduceMotion = reduceMotion,
                                )
                                WinterRewindSlideId.CHARACTER -> WinterRewindCharacterSlide(
                                    snapshot = snapshot,
                                    rankLabels = rankLabels,
                                    palette = palette,
                                    isActivePage = isActivePage,
                                    pageOffsetProvider = pageOffsetProvider,
                                    reduceMotion = reduceMotion,
                                )
                                WinterRewindSlideId.LICENSE -> WinterRewindLicenseSlide(
                                    snapshot = snapshot,
                                    rank = rank,
                                    rankLabels = rankLabels,
                                    palette = palette,
                                    isActivePage = isActivePage,
                                    pageOffsetProvider = pageOffsetProvider,
                                    reduceMotion = reduceMotion,
                                    onOpenStudio = { model.openStudio() },
                                )
                            }
                        }

                        // Unified single-capsule bottom dock (zero nested pill-in-pill on Slides 01–06)
                        val isHeroCta = activeSlide == WinterRewindSlideId.LICENSE ||
                            (snapshot.isNewbie && safeIndex == plan.lastIndex)
                        val centerLabel = when {
                            snapshot.isNewbie && safeIndex == plan.lastIndex -> stringResource(
                                AYMR.strings.winter_rewind_go_home,
                            )
                            snapshot.isNewbie -> stringResource(AYMR.strings.winter_rewind_next)
                            activeSlide == WinterRewindSlideId.LICENSE -> stringResource(
                                AYMR.strings.winter_rewind_issue_license,
                            )
                            else -> stringResource(AYMR.strings.winter_rewind_share)
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(CircleShape)
                                .background(palette.glassBg, CircleShape)
                                .border(
                                    if (palette.isEInk) 1.5.dp else 1.dp,
                                    Brush.verticalGradient(listOf(palette.rimTop, palette.rimBottom)),
                                    CircleShape,
                                )
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .alpha(if (safeIndex == 0) 0.4f else 1f)
                                    .clickable(enabled = safeIndex > 0) {
                                        val target = (safeIndex - 1).coerceAtLeast(0)
                                        scope.launch {
                                            if (reduceMotion) {
                                                pagerState.scrollToPage(target)
                                            } else {
                                                pagerState.animateScrollToPage(
                                                    target,
                                                    animationSpec = spring(
                                                        dampingRatio = 0.82f,
                                                        stiffness = Spring.StiffnessMediumLow,
                                                    ),
                                                )
                                            }
                                        }
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                                    contentDescription = stringResource(AYMR.strings.winter_rewind_prev),
                                    tint = palette.dockIconFg,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                            if (!isHeroCta) {
                                Box(
                                    modifier = Modifier
                                        .width(1.dp)
                                        .height(20.dp)
                                        .background(palette.dockDivider),
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .padding(horizontal = if (isHeroCta) 4.dp else 0.dp)
                                    .clip(CircleShape)
                                    .then(
                                        if (isHeroCta) {
                                            Modifier
                                                .background(palette.accent, CircleShape)
                                                .then(
                                                    if (palette.isEInk) {
                                                        Modifier.border(
                                                            1.5.dp,
                                                            palette.cardBorder,
                                                            CircleShape,
                                                        )
                                                    } else {
                                                        Modifier
                                                    },
                                                )
                                        } else {
                                            Modifier
                                        },
                                    )
                                    .clickable {
                                        when {
                                            snapshot.isNewbie && safeIndex == plan.lastIndex -> navigator.pop()
                                            snapshot.isNewbie -> {
                                                val target = (safeIndex + 1).coerceAtMost(plan.lastIndex)
                                                scope.launch {
                                                    if (reduceMotion) {
                                                        pagerState.scrollToPage(target)
                                                    } else {
                                                        pagerState.animateScrollToPage(target)
                                                    }
                                                }
                                            }
                                            else -> model.openStudio()
                                        }
                                    },
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                            ) {
                                if (!snapshot.isNewbie) {
                                    Icon(
                                        imageVector = if (activeSlide == WinterRewindSlideId.LICENSE) {
                                            Icons.Outlined.CreditCard
                                        } else {
                                            Icons.Outlined.Share
                                        },
                                        contentDescription = null,
                                        tint = if (isHeroCta) palette.onAccent else palette.dockMutedText,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(Modifier.width(8.dp))
                                }
                                Text(
                                    text = centerLabel,
                                    color = if (isHeroCta) palette.onAccent else palette.dockMutedText,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (!isHeroCta) {
                                Box(
                                    modifier = Modifier
                                        .width(1.dp)
                                        .height(20.dp)
                                        .background(palette.dockDivider),
                                )
                            }
                            val nextDisabled = snapshot.isNewbie && safeIndex == plan.lastIndex
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .alpha(if (nextDisabled) 0.4f else 1f)
                                    .clickable(enabled = !nextDisabled) {
                                        if (safeIndex >= plan.lastIndex) {
                                            if (!snapshot.isNewbie) model.openStudio()
                                        } else {
                                            val target = safeIndex + 1
                                            scope.launch {
                                                if (reduceMotion) {
                                                    pagerState.scrollToPage(target)
                                                } else {
                                                    pagerState.animateScrollToPage(
                                                        target,
                                                        animationSpec = spring(
                                                            dampingRatio = 0.82f,
                                                            stiffness = Spring.StiffnessMediumLow,
                                                        ),
                                                    )
                                                }
                                            }
                                        }
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                    contentDescription = stringResource(AYMR.strings.winter_rewind_next),
                                    tint = palette.dockIconFg,
                                    modifier = Modifier.size(22.dp),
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
private fun GlassOrbButton(
    palette: WinterRewindPalette,
    contentDescription: String,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(palette.glassBg, CircleShape)
            .border(
                if (palette.isEInk) 1.5.dp else 1.dp,
                if (palette.isEInk) palette.cardBorder else palette.hairline,
                CircleShape,
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}
