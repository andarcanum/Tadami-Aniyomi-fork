package eu.kanade.tachiyomi.ui.home
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import coil3.compose.AsyncImage
import eu.kanade.domain.ui.model.HomeHeaderLayoutElement
import eu.kanade.domain.ui.model.HomeHeaderLayoutSpec
import eu.kanade.domain.ui.model.HomeStreakCounterStyle
import eu.kanade.presentation.components.AuroraFrostCancel
import eu.kanade.presentation.components.AuroraFrostConfirm
import eu.kanade.presentation.components.AuroraFrostDialog
import eu.kanade.presentation.components.AuroraTabRow
import eu.kanade.presentation.components.TabContent
import eu.kanade.presentation.more.settings.SettingsUiStyle
import eu.kanade.presentation.more.settings.rememberResolvedSettingsUiStyle
import eu.kanade.presentation.seasonal.winter.LocalWinterSeasonState
import eu.kanade.presentation.seasonal.winter.WINTER_AMULET_VISUAL_HEIGHT_DP
import eu.kanade.presentation.seasonal.winter.WinterAct
import eu.kanade.presentation.seasonal.winter.WinterHomeHeaderAmulet
import eu.kanade.presentation.seasonal.winter.WinterSeasonalStreakBadge
import eu.kanade.presentation.seasonal.winter.rewind.WinterRewindHeaderPill
import eu.kanade.presentation.seasonal.winter.winterAvatarRelicRing
import eu.kanade.presentation.seasonal.winter.winterRelicGlowColor
import eu.kanade.presentation.seasonal.winter.winterRelicRingColor
import eu.kanade.presentation.theme.AuroraColors
import eu.kanade.presentation.theme.AuroraTheme
import eu.kanade.presentation.theme.aurora.adaptive.auroraCenteredMaxWidth
import eu.kanade.presentation.theme.aurora.adaptive.rememberAuroraAdaptiveSpec
import eu.kanade.tachiyomi.ui.home.components.AvatarFrameDecorations
import eu.kanade.tachiyomi.ui.home.components.avatarGlitch
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.i18n.stringResource
import kotlin.math.roundToInt

@Composable
internal fun HomeHubPinnedHeader(
    headerOffsetPxProvider: () -> Float,
    onHeightMeasured: (Int) -> Unit,
    greeting: dev.icerock.moko.resources.StringResource,
    userName: String,
    userAvatar: String,
    avatarFrameStyleKey: String,
    homeBadgeStyleKey: String,
    profileTitleKey: String,
    nicknameStyle: NicknameStyle,
    greetingStyle: GreetingStyle,
    showGreeting: Boolean,
    showNameEditHint: Boolean,
    currentStreak: Int,
    showStreak: Boolean,
    streakStyle: HomeStreakCounterStyle,
    greetingAlignRight: Boolean,
    nicknameAlignRight: Boolean,
    homeHeaderLayout: HomeHeaderLayoutSpec,
    tabs: kotlinx.collections.immutable.ImmutableList<TabContent>,
    selectedIndex: Int,
    onTabSelected: (Int) -> Unit,
    onAvatarClick: () -> Unit,
    onNameClick: () -> Unit,
    onGreetingClick: () -> Unit,
    onStreakClick: () -> Unit,
    onWinterAmuletClick: (() -> Unit)? = null,
    winterAvatarRelicColor: Color? = null,
    winterRingDrawableRes: Int? = null,
    winterRewindYear: Int? = null,
    winterRewindUnseen: Boolean = false,
    onWinterRewindClick: (() -> Unit)? = null,
) {
    val colors = AuroraTheme.colors
    val winterState = LocalWinterSeasonState.current
    val winterAmuletClick = onWinterAmuletClick.takeIf {
        winterState.seasonalEnabled && winterState.act != WinterAct.OFF
    }
    val rewindClick = onWinterRewindClick.takeIf {
        winterState.seasonalEnabled && winterRewindYear != null
    }
    var winterAmuletWidthPx by remember { mutableIntStateOf(0) }
    var avatarCenterXPx by remember { mutableFloatStateOf(Float.NaN) }
    var avatarBottomYPx by remember { mutableFloatStateOf(Float.NaN) }
    var leftClusterBottomYPx by remember { mutableFloatStateOf(Float.NaN) }
    val density = LocalDensity.current
    val hasWinterWreath = winterState.relicRingEnabled &&
        winterState.isRingOwned &&
        winterRingDrawableRes != null
    val winterVisualGapBelowAvatarPx = with(density) {
        if (hasWinterWreath) {
            (48.dp * 0.19f) + 6.dp
        } else {
            9.dp
        }.toPx()
    }
    val winterCapsuleVisualHeightPx = with(density) { WINTER_AMULET_VISUAL_HEIGHT_DP.dp.toPx() }
    val winterTabTopGapPx = with(density) { 10.dp.toPx() }
    val defaultCanvasBottomGapPx = with(density) { 6.dp.toPx() }
    val auroraAdaptiveSpec = rememberAuroraAdaptiveSpec()
    val contentMaxWidthDp = auroraAdaptiveSpec.updatesMaxWidthDp ?: auroraAdaptiveSpec.entryMaxWidthDp
    Layout(
        content = {
            Column(
                modifier = Modifier
                    .auroraCenteredMaxWidth(contentMaxWidthDp)
                    .padding(horizontal = 16.dp),
            ) {
                Spacer(Modifier.height(statusBarTopInset()))
                Spacer(Modifier.height(3.dp))
                Spacer(Modifier.height(7.dp))
                Layout(
                    modifier = Modifier.fillMaxWidth(),
                    content = {
                        HomeHubProfileHeaderCanvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .layoutId("canvas"),
                            layoutSpec = homeHeaderLayout,
                            greetingText = stringResource(greeting),
                            userName = userName,
                            userAvatar = userAvatar,
                            avatarFrameStyleKey = avatarFrameStyleKey,
                            homeBadgeStyleKey = homeBadgeStyleKey,
                            profileTitleKey = profileTitleKey,
                            nicknameStyle = nicknameStyle,
                            greetingStyle = greetingStyle,
                            showGreeting = showGreeting,
                            showNameEditHint = showNameEditHint,
                            currentStreak = currentStreak,
                            showStreak = showStreak,
                            streakStyle = streakStyle,
                            greetingAlignRight = greetingAlignRight,
                            nicknameAlignRight = nicknameAlignRight,
                            onAvatarClick = onAvatarClick,
                            onNameClick = onNameClick,
                            onGreetingClick = onGreetingClick,
                            onStreakClick = onStreakClick,
                            onWinterAmuletClick = onWinterAmuletClick,
                            winterAvatarRelicColor = winterAvatarRelicColor,
                            winterRingDrawableRes = winterRingDrawableRes,
                            winterAmuletWidthPx = if (winterAmuletClick != null) winterAmuletWidthPx else 0,
                            onAvatarCenterXMeasured = { avatarCenterXPx = it },
                            onAvatarBottomYMeasured = { avatarBottomYPx = it },
                            onLeftClusterBottomYMeasured = { measuredY ->
                                if (leftClusterBottomYPx.isNaN() ||
                                    kotlin.math.abs(leftClusterBottomYPx - measuredY) > 0.5f
                                ) {
                                    leftClusterBottomYPx = measuredY
                                }
                            },
                        )
                        if (winterAmuletClick != null) {
                            WinterHomeHeaderAmulet(
                                winterState = winterState,
                                onClick = winterAmuletClick,
                                modifier = Modifier
                                    .layoutId("amulet")
                                    .onSizeChanged { winterAmuletWidthPx = it.width },
                            )
                        }
                        if (rewindClick != null && winterRewindYear != null) {
                            WinterRewindHeaderPill(
                                year = winterRewindYear,
                                unseen = winterRewindUnseen,
                                onClick = rewindClick,
                                modifier = Modifier.layoutId("rewind"),
                            )
                        }
                    },
                ) { measurables, constraints ->
                    val canvasMeasurable = measurables.first { it.layoutId == "canvas" }
                    val amuletMeasurable = measurables.firstOrNull { it.layoutId == "amulet" }
                    val rewindMeasurable = measurables.firstOrNull { it.layoutId == "rewind" }

                    val canvasPlaceable = canvasMeasurable.measure(constraints)
                    val amuletPlaceable = amuletMeasurable?.measure(constraints.copy(minWidth = 0))

                    val amuletX = if (amuletPlaceable != null) {
                        val maxX = (constraints.maxWidth - amuletPlaceable.width).coerceAtLeast(0)
                        if (!avatarCenterXPx.isNaN()) {
                            (avatarCenterXPx - amuletPlaceable.width / 2f).roundToInt().coerceIn(0, maxX)
                        } else {
                            maxX
                        }
                    } else {
                        constraints.maxWidth
                    }

                    val minRewindWidthPx = 88.dp.roundToPx()
                    val rewindGapPx = 12.dp.roundToPx()
                    val rewindMaxWidthPx = if (amuletPlaceable != null) {
                        (amuletX - rewindGapPx).coerceAtLeast(0)
                    } else {
                        constraints.maxWidth
                    }
                    val rewindPlaceable = if (rewindMeasurable != null && rewindMaxWidthPx >= minRewindWidthPx) {
                        rewindMeasurable.measure(constraints.copy(minWidth = 0, maxWidth = rewindMaxWidthPx))
                    } else {
                        null
                    }

                    if (amuletPlaceable == null && rewindPlaceable == null) {
                        val totalHeight = canvasPlaceable.height + defaultCanvasBottomGapPx.roundToInt()
                        layout(canvasPlaceable.width, totalHeight) {
                            canvasPlaceable.placeRelative(x = 0, y = 0)
                        }
                    } else {
                        val rightAnchorBottomPx = if (!avatarBottomYPx.isNaN()) {
                            avatarBottomYPx
                        } else {
                            canvasPlaceable.height.toFloat()
                        }
                        val rightDesiredTopPx = rightAnchorBottomPx + winterVisualGapBelowAvatarPx
                        val leftDesiredTopPx = if (rewindPlaceable != null && !leftClusterBottomYPx.isNaN()) {
                            leftClusterBottomYPx + 6.dp.toPx()
                        } else {
                            0f
                        }
                        val desiredPillTopPx = maxOf(rightDesiredTopPx, leftDesiredTopPx)

                        val amuletCapsuleHeightPx = if (amuletPlaceable != null) {
                            minOf(winterCapsuleVisualHeightPx, amuletPlaceable.height.toFloat())
                        } else {
                            winterCapsuleVisualHeightPx
                        }
                        val pillCenterYPx = desiredPillTopPx + amuletCapsuleHeightPx / 2f

                        val amuletY = if (amuletPlaceable != null) {
                            (pillCenterYPx - amuletPlaceable.height / 2f).roundToInt().coerceAtLeast(0)
                        } else {
                            0
                        }
                        val rewindY = if (rewindPlaceable != null) {
                            (pillCenterYPx - rewindPlaceable.height / 2f).roundToInt().coerceAtLeast(0)
                        } else {
                            0
                        }
                        val pillBottomPx = desiredPillTopPx + amuletCapsuleHeightPx
                        val totalHeight = maxOf(
                            (canvasPlaceable.height + defaultCanvasBottomGapPx).roundToInt(),
                            (pillBottomPx + winterTabTopGapPx).roundToInt(),
                            if (amuletPlaceable != null) amuletY + amuletPlaceable.height else 0,
                            if (rewindPlaceable != null) rewindY + rewindPlaceable.height else 0,
                        )
                        layout(constraints.maxWidth, totalHeight) {
                            canvasPlaceable.placeRelative(x = 0, y = 0)
                            amuletPlaceable?.placeRelative(x = amuletX, y = amuletY)
                            rewindPlaceable?.placeRelative(x = 0, y = rewindY)
                        }
                    }
                }
                if (tabs.size > 1) {
                    AuroraTabRow(
                        tabs = tabs,
                        selectedIndex = selectedIndex,
                        onTabSelected = onTabSelected,
                        scrollable = false,
                    )
                }
                Spacer(Modifier.height(14.dp))
            }
        },
        modifier = Modifier
            .fillMaxWidth()
            .clipToBounds(),
        measurePolicy = { measurables, constraints ->
            if (measurables.isEmpty()) {
                return@Layout layout(constraints.minWidth, 0) {}
            }
            val placeable = measurables.first().measure(constraints)
            val fullHeight = placeable.height
            if (fullHeight > 0) {
                onHeightMeasured(fullHeight)
            }
            val collapsedHeight = headerOffsetPxProvider().roundToInt().coerceIn(0, fullHeight)
            val visibleHeight = (fullHeight - collapsedHeight).coerceAtLeast(0)
            layout(placeable.width, visibleHeight) {
                placeable.placeRelative(x = 0, y = -collapsedHeight)
            }
        },
    )
}

@Composable
private fun statusBarTopInset(): androidx.compose.ui.unit.Dp {
    val view = LocalView.current
    val density = androidx.compose.ui.platform.LocalDensity.current
    val rootInsets = ViewCompat.getRootWindowInsets(view)
    val statusBarHeight = rootInsets
        ?.getInsetsIgnoringVisibility(WindowInsetsCompat.Type.statusBars())
        ?.top
        ?: rootInsets?.getInsets(WindowInsetsCompat.Type.statusBars())?.top
        ?: 0
    return with(density) { statusBarHeight.toDp() }
}

@Composable
private fun HomeHubProfileHeaderCanvas(
    modifier: Modifier,
    layoutSpec: HomeHeaderLayoutSpec,
    greetingText: String,
    userName: String,
    userAvatar: String,
    avatarFrameStyleKey: String,
    homeBadgeStyleKey: String,
    profileTitleKey: String,
    nicknameStyle: NicknameStyle,
    greetingStyle: GreetingStyle,
    showGreeting: Boolean,
    showNameEditHint: Boolean,
    currentStreak: Int,
    showStreak: Boolean,
    streakStyle: HomeStreakCounterStyle,
    greetingAlignRight: Boolean,
    nicknameAlignRight: Boolean,
    onAvatarClick: () -> Unit,
    onNameClick: () -> Unit,
    onGreetingClick: () -> Unit,
    onStreakClick: () -> Unit,
    onWinterAmuletClick: (() -> Unit)? = null,
    winterAvatarRelicColor: Color? = null,
    winterRingDrawableRes: Int? = null,
    winterAmuletWidthPx: Int = 0,
    onAvatarCenterXMeasured: (Float) -> Unit = {},
    onAvatarBottomYMeasured: (Float) -> Unit = {},
    onLeftClusterBottomYMeasured: (Float) -> Unit = {},
) {
    val colors = AuroraTheme.colors
    val winterState = LocalWinterSeasonState.current
    val relicRingEnabled = winterState.relicRingEnabled && winterState.isRingOwned
    val relicRingColor = winterAvatarRelicColor ?: winterRelicRingColor(winterState.thermalProfile)
    val relicGlowColor = if (winterAvatarRelicColor != null) {
        lerp(winterAvatarRelicColor, Color.White, 0.55f)
    } else {
        winterRelicGlowColor(winterState.thermalProfile)
    }
    val density = LocalDensity.current
    val fontScale = density.fontScale.coerceIn(1f, 1.6f)
    // Use the classic (phone) header layout on tablets too.
    val isTabletHeaderLayout = false
    val elementSizes = remember { defaultHomeHeaderElementPixelSizes() }
    val greetingFontFamily = remember(greetingStyle.font.fontRes) {
        greetingStyle.font.fontRes?.let { FontFamily(Font(it)) }
    }
    val decoratedGreetingText = remember(greetingText, greetingStyle.decoration) {
        decorateGreetingText(greetingText, greetingStyle.decoration)
    }
    val greetingBaseTextStyle = MaterialTheme.typography.labelMedium
    val greetingTextStyle = remember(
        greetingBaseTextStyle,
        greetingStyle.fontSize,
        greetingStyle.italic,
        greetingFontFamily,
    ) {
        greetingBaseTextStyle.copy(
            fontSize = greetingStyle.fontSize.sp,
            lineHeight = (greetingStyle.fontSize + 3).sp,
            fontStyle = if (greetingStyle.italic) FontStyle.Italic else FontStyle.Normal,
            fontFamily = greetingFontFamily,
            lineBreak = LineBreak.Heading,
        )
    }
    val textMeasurer = rememberTextMeasurer()

    val hasProfileTitle = profileTitleKey != "none"

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val preMeasureWidthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
        val preMeasureScaleX = preMeasureWidthPx / layoutSpec.canvas.width.coerceAtLeast(1f)
        val greetingBaseWidthPx = elementSizes.getValue(HomeHeaderLayoutElement.Greeting).width
        val greetingMeasureWidthPx = (greetingBaseWidthPx * preMeasureScaleX).toInt().coerceAtLeast(1)
        val preMeasuredGreetingLayout = remember(
            decoratedGreetingText,
            greetingTextStyle,
            greetingMeasureWidthPx,
        ) {
            textMeasurer.measure(
                text = AnnotatedString(decoratedGreetingText),
                style = greetingTextStyle,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
                constraints = Constraints(maxWidth = greetingMeasureWidthPx),
            )
        }
        val measuredGreetingLineCount = if (showGreeting) {
            if (preMeasuredGreetingLayout.hasVisualOverflow) {
                4
            } else {
                preMeasuredGreetingLayout.lineCount.coerceAtLeast(1)
            }
        } else {
            1
        }
        val greetingLineLimit = resolveGreetingLineLimit(measuredGreetingLineCount)
        val headerCanvasHeightDp = resolveHomeHeaderCanvasHeightDp(greetingLineLimit, hasProfileTitle).dp

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(headerCanvasHeightDp),
        ) {
            val containerWidthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
            val containerHeightPx = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)
            val designWidthPx = layoutSpec.canvas.width.coerceAtLeast(1f)
            val designHeightPx = resolveHomeHeaderCanvasHeightDp(greetingLineLimit, hasProfileTitle).toFloat()
                .coerceAtLeast(1f)
            val scaleX = containerWidthPx / designWidthPx
            val scaleY = containerHeightPx / designHeightPx
            val defaultLayoutSpec = remember(layoutSpec.canvas) { HomeHeaderLayoutSpec.default(layoutSpec.canvas) }

            fun elementSizeFor(element: HomeHeaderLayoutElement): HomeHeaderPixelSize {
                val baseSize = elementSizes.getValue(element)
                return when (element) {
                    HomeHeaderLayoutElement.Greeting -> baseSize.copy(
                        height = resolveGreetingSlotHeightPx(greetingLineLimit),
                    )
                    HomeHeaderLayoutElement.Nickname -> if (hasProfileTitle) {
                        baseSize.copy(height = maxOf(baseSize.height, HOME_HEADER_NICKNAME_WITH_TITLE_HEIGHT_PX))
                    } else {
                        baseSize
                    }
                    else -> baseSize
                }
            }

            val effectiveElementSizes = HomeHeaderLayoutElement.entries.associateWith(::elementSizeFor)

            fun pointFor(spec: HomeHeaderLayoutSpec, element: HomeHeaderLayoutElement): HomeHeaderPixelPoint {
                val size = effectiveElementSizes.getValue(element)
                return clampHomeHeaderPixelPoint(
                    point = HomeHeaderPixelPoint(
                        x = spec.positionOf(element).x,
                        y = spec.positionOf(element).y,
                    ),
                    elementSize = size,
                    canvasWidth = designWidthPx,
                    canvasHeight = designHeightPx,
                )
            }

            fun tabletCustomDeltaFor(
                element: HomeHeaderLayoutElement,
            ): Pair<androidx.compose.ui.unit.Dp, androidx.compose.ui.unit.Dp> {
                val current = pointFor(layoutSpec, element)
                val default = pointFor(defaultLayoutSpec, element)
                return (current.x - default.x).dp to (current.y - default.y).dp
            }

            fun clampDpFramePosition(
                x: androidx.compose.ui.unit.Dp,
                y: androidx.compose.ui.unit.Dp,
                width: androidx.compose.ui.unit.Dp,
                height: androidx.compose.ui.unit.Dp,
            ): Pair<androidx.compose.ui.unit.Dp, androidx.compose.ui.unit.Dp> {
                val maxX = (maxWidth - width).coerceAtLeast(0.dp)
                val maxY = (maxHeight - height).coerceAtLeast(0.dp)
                return x.coerceIn(0.dp, maxX) to y.coerceIn(0.dp, maxY)
            }

            val avatarNaturalPoint = resolveHomeHeaderEffectivePoint(
                element = HomeHeaderLayoutElement.Avatar,
                layoutSpec = layoutSpec,
                elementSizes = effectiveElementSizes,
                canvasWidth = designWidthPx,
                canvasHeight = designHeightPx,
                showGreeting = showGreeting,
            )
            val avatarPixelSize = effectiveElementSizes.getValue(HomeHeaderLayoutElement.Avatar)
            val avatarNaturalWidthPx = avatarPixelSize.width * scaleX
            val avatarNaturalHeightPx = avatarPixelSize.height * scaleY
            val avatarNaturalCenterXPx = avatarNaturalPoint.x * scaleX + avatarNaturalWidthPx / 2f
            val avatarClampedYPx = (avatarNaturalPoint.y * scaleY).coerceIn(
                0f,
                (containerHeightPx - avatarNaturalHeightPx).coerceAtLeast(0f),
            )
            val effectiveAvatarBottomYPx = avatarClampedYPx + avatarNaturalHeightPx
            val winterShiftLeftPx = if (winterAmuletWidthPx > 0) {
                val amuletRightAlignedCenterXPx = containerWidthPx - winterAmuletWidthPx / 2f
                val maxSafeShiftPx = with(density) { 24.dp.toPx() }
                (avatarNaturalCenterXPx - amuletRightAlignedCenterXPx).coerceIn(0f, maxSafeShiftPx)
            } else {
                0f
            }
            val effectiveAvatarCenterXPx = (avatarNaturalCenterXPx - winterShiftLeftPx).coerceAtLeast(0f)
            val nicknameNaturalPoint = resolveHomeHeaderEffectivePoint(
                element = HomeHeaderLayoutElement.Nickname,
                layoutSpec = layoutSpec,
                elementSizes = effectiveElementSizes,
                canvasWidth = designWidthPx,
                canvasHeight = designHeightPx,
                showGreeting = showGreeting,
            )
            val nicknamePixelSize = effectiveElementSizes.getValue(HomeHeaderLayoutElement.Nickname)
            val nicknameMinHeightPx = nicknamePixelSize.height * scaleY
            val nicknameClampedYPx = (nicknameNaturalPoint.y * scaleY).coerceIn(
                0f,
                (containerHeightPx - nicknameMinHeightPx).coerceAtLeast(0f),
            )
            var measuredNicknameHeightPx by remember { mutableIntStateOf(0) }
            val effectiveLeftClusterBottomYPx = nicknameClampedYPx + maxOf(
                measuredNicknameHeightPx.toFloat(),
                nicknameMinHeightPx,
            )
            SideEffect {
                onAvatarCenterXMeasured(effectiveAvatarCenterXPx)
                onAvatarBottomYMeasured(effectiveAvatarBottomYPx)
                onLeftClusterBottomYMeasured(effectiveLeftClusterBottomYPx)
            }

            fun frameFor(element: HomeHeaderLayoutElement): Pair<Modifier, Modifier> {
                val size = elementSizeFor(element)
                if (isTabletHeaderLayout) {
                    val greetingSize = elementSizeFor(HomeHeaderLayoutElement.Greeting)
                    val nicknameSize = elementSizeFor(HomeHeaderLayoutElement.Nickname)
                    val avatarSize = elementSizeFor(HomeHeaderLayoutElement.Avatar)
                    val streakSize = elementSizeFor(HomeHeaderLayoutElement.Streak)

                    val horizontalPadding = 8.dp
                    // Tablet preset tuned from the visual editor payload (720x72 baseline),
                    // while still allowing user layout deltas on top.
                    val tabletGreetingRightPadding = 102.5.dp
                    val tabletGreetingHeightBase = 39.5.dp
                    val tabletGreetingYBase = 30.6.dp
                    val tabletNicknameXBase = 0.dp
                    val tabletNicknameYBase = 37.6.dp
                    val tabletNicknameWidthBase = 270.5.dp
                    val tabletStreakXAdjust = (-2).dp
                    val avatarWidthDp = avatarSize.width.dp
                    val avatarHeightDp = avatarSize.height.dp
                    val streakWidthDp = streakSize.width.dp
                    val streakHeightDp = streakSize.height.dp
                    val nicknameHeightDp = if (isTabletHeaderLayout) {
                        (nicknameSize.height.dp * fontScale.coerceIn(1f, 1.25f))
                            .coerceAtLeast(nicknameSize.height.dp)
                            .coerceAtMost(40.dp)
                    } else {
                        nicknameSize.height.dp
                    }
                    val greetingHeightDp = if (isTabletHeaderLayout) {
                        (tabletGreetingHeightBase * fontScale.coerceIn(1f, 1.4f))
                            .coerceAtLeast(tabletGreetingHeightBase)
                            .coerceAtMost(56.dp)
                    } else {
                        greetingSize.height.dp
                    }

                    val baseAvatarXDp = (maxWidth - avatarWidthDp - horizontalPadding).coerceAtLeast(0.dp)
                    // Lift avatar slightly on tablets so it aligns better with nickname/greeting row.
                    val baseAvatarYDp = (maxHeight - avatarHeightDp - 4.dp).coerceAtLeast(0.dp)
                    val baseStreakXDp = ((baseAvatarXDp + (avatarWidthDp - streakWidthDp) / 2f) + tabletStreakXAdjust)
                        .coerceAtLeast(0.dp)
                    // Keep the streak chip as high as possible on tablets to add separation from avatar.
                    val baseStreakYDp = 0.dp

                    val (avatarDeltaX, avatarDeltaY) = tabletCustomDeltaFor(HomeHeaderLayoutElement.Avatar)
                    val (streakDeltaX, streakDeltaY) = tabletCustomDeltaFor(HomeHeaderLayoutElement.Streak)
                    val (nicknameDeltaX, nicknameDeltaY) = tabletCustomDeltaFor(HomeHeaderLayoutElement.Nickname)
                    val (greetingDeltaX, greetingDeltaY) = tabletCustomDeltaFor(HomeHeaderLayoutElement.Greeting)

                    val (avatarXDp, avatarYDp) = clampDpFramePosition(
                        x = baseAvatarXDp + avatarDeltaX,
                        y = baseAvatarYDp + avatarDeltaY,
                        width = avatarWidthDp,
                        height = avatarHeightDp,
                    )
                    val (streakXDp, streakYDp) = clampDpFramePosition(
                        x = baseStreakXDp + streakDeltaX,
                        y = baseStreakYDp + streakDeltaY,
                        width = streakWidthDp,
                        height = streakHeightDp,
                    )

                    val baseNicknameXDp = if (isTabletHeaderLayout) tabletNicknameXBase else horizontalPadding
                    val baseNicknameYDp = if (isTabletHeaderLayout) tabletNicknameYBase else 28.dp
                    val greetingWidthDp = if (isTabletHeaderLayout) {
                        320.dp.coerceAtMost((maxWidth - horizontalPadding).coerceAtLeast(220.dp))
                    } else {
                        (maxWidth - (horizontalPadding * 2)).coerceIn(220.dp, 520.dp)
                    }
                    val nicknameXDpRaw = baseNicknameXDp + nicknameDeltaX
                    val nicknameYDpRaw = baseNicknameYDp + nicknameDeltaY
                    val nicknameXDp = nicknameXDpRaw.coerceAtLeast(0.dp)
                    val nicknameYDp = nicknameYDpRaw.coerceIn(0.dp, (maxHeight - nicknameHeightDp).coerceAtLeast(0.dp))
                    val nicknameWidthDp = if (isTabletHeaderLayout) {
                        tabletNicknameWidthBase
                            .coerceAtMost((maxWidth - nicknameXDp).coerceAtLeast(160.dp))
                            .coerceAtMost((avatarXDp - nicknameXDp - 12.dp).coerceAtLeast(160.dp))
                            .coerceAtMost(greetingWidthDp)
                            .coerceAtLeast(160.dp)
                    } else {
                        (avatarXDp - nicknameXDp - 12.dp)
                            .coerceIn(160.dp, 520.dp)
                            .coerceAtMost((maxWidth - nicknameXDp).coerceAtLeast(160.dp))
                            .coerceAtMost(520.dp)
                    }
                    val baseGreetingXDp = if (isTabletHeaderLayout) {
                        (maxWidth - greetingWidthDp - tabletGreetingRightPadding).coerceAtLeast(0.dp)
                    } else {
                        ((maxWidth - greetingWidthDp) / 2f).coerceAtLeast(0.dp)
                    }
                    val baseGreetingYDp = if (isTabletHeaderLayout) {
                        tabletGreetingYBase.coerceIn(0.dp, (maxHeight - greetingHeightDp).coerceAtLeast(0.dp))
                    } else {
                        (baseNicknameYDp + (nicknameHeightDp - greetingHeightDp) / 2f).coerceAtLeast(0.dp)
                    }
                    val (greetingXDp, greetingYDp) = clampDpFramePosition(
                        x = baseGreetingXDp + greetingDeltaX,
                        y = baseGreetingYDp + greetingDeltaY,
                        width = greetingWidthDp,
                        height = greetingHeightDp,
                    )

                    val xDp: androidx.compose.ui.unit.Dp
                    val yDp: androidx.compose.ui.unit.Dp
                    val widthDp: androidx.compose.ui.unit.Dp
                    val heightDp: androidx.compose.ui.unit.Dp
                    when (element) {
                        HomeHeaderLayoutElement.Greeting -> {
                            xDp = greetingXDp
                            yDp = greetingYDp
                            widthDp = greetingWidthDp
                            heightDp = greetingHeightDp
                        }
                        HomeHeaderLayoutElement.Nickname -> {
                            xDp = nicknameXDp
                            yDp = nicknameYDp
                            widthDp = nicknameWidthDp
                            heightDp = nicknameHeightDp
                        }
                        HomeHeaderLayoutElement.Avatar -> {
                            xDp = avatarXDp
                            yDp = avatarYDp
                            widthDp = avatarWidthDp
                            heightDp = avatarHeightDp
                        }
                        HomeHeaderLayoutElement.Streak -> {
                            xDp = streakXDp
                            yDp = streakYDp
                            widthDp = streakWidthDp
                            heightDp = streakHeightDp
                        }
                    }

                    val slotModifier = Modifier
                        .offset(x = xDp, y = yDp)
                        .width(widthDp)
                        .height(heightDp)
                    val contentModifier = Modifier.fillMaxSize()
                    return slotModifier to contentModifier
                }

                val point = resolveHomeHeaderEffectivePoint(
                    element = element,
                    layoutSpec = layoutSpec,
                    elementSizes = effectiveElementSizes,
                    canvasWidth = designWidthPx,
                    canvasHeight = designHeightPx,
                    showGreeting = showGreeting,
                )
                val xPxRaw = point.x * scaleX
                val xPx = if (
                    element == HomeHeaderLayoutElement.Avatar ||
                    element == HomeHeaderLayoutElement.Streak
                ) {
                    (xPxRaw - winterShiftLeftPx).coerceAtLeast(0f)
                } else {
                    xPxRaw
                }
                val yPxRaw = point.y * scaleY
                val widthDp = with(density) { (size.width * scaleX).toDp() }
                val heightDp = with(density) { (size.height * scaleY).toDp() }
                val elementHeightPx = size.height * scaleY
                val yPx = yPxRaw.coerceIn(
                    0f,
                    (containerHeightPx - elementHeightPx).coerceAtLeast(0f),
                )

                val slotModifier = if (element == HomeHeaderLayoutElement.Nickname) {
                    Modifier
                        .offset { IntOffset(xPx.roundToInt(), yPx.roundToInt()) }
                        .width(widthDp)
                        .heightIn(min = heightDp)
                } else {
                    Modifier
                        .offset { IntOffset(xPx.roundToInt(), yPx.roundToInt()) }
                        .width(widthDp)
                        .height(heightDp)
                }
                val contentModifier = if (element == HomeHeaderLayoutElement.Nickname) {
                    Modifier.fillMaxWidth()
                } else {
                    Modifier.fillMaxSize()
                }
                return slotModifier to contentModifier
            }

            if (showGreeting) {
                val (slotModifier, _) = frameFor(HomeHeaderLayoutElement.Greeting)
                val greetingColor = resolveNicknameColor(greetingStyle.color, greetingStyle.customColorHex, colors)
                Box(
                    modifier = slotModifier.clickable(onClick = onGreetingClick),
                    contentAlignment = when {
                        isTabletHeaderLayout -> Alignment.Center
                        else -> Alignment.BottomCenter
                    },
                ) {
                    Text(
                        text = decoratedGreetingText,
                        modifier = Modifier.fillMaxWidth(),
                        style = greetingTextStyle,
                        color = greetingColor.copy(alpha = greetingStyle.alpha.coerceIn(10, 100) / 100f),
                        fontWeight = FontWeight.Medium,
                        maxLines = if (isTabletHeaderLayout) 2 else greetingLineLimit,
                        textAlign = when {
                            isTabletHeaderLayout -> TextAlign.Center
                            greetingAlignRight -> TextAlign.End
                            else -> TextAlign.Start
                        },
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            run {
                val (slotModifier, contentModifier) = frameFor(HomeHeaderLayoutElement.Nickname)
                Box(slotModifier.onSizeChanged { measuredNicknameHeightPx = it.height }) {
                    Row(
                        modifier = contentModifier.clickable(onClick = onNameClick),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val decoratedUserName = remember(userName, homeBadgeStyleKey) {
                            decorateHomeHubNicknameWithBadge(
                                nickname = userName,
                                badgeStyleKey = homeBadgeStyleKey,
                            )
                        }

                        Column(
                            modifier = Modifier.weight(
                                1f,
                                fill = if (nicknameAlignRight) {
                                    true
                                } else {
                                    shouldFillNicknameRowSpace(showNameEditHint)
                                },
                            ),
                            horizontalAlignment = if (nicknameAlignRight) {
                                Alignment.End
                            } else {
                                Alignment.Start
                            },
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            StyledNicknameText(
                                text = decoratedUserName,
                                nicknameStyle = nicknameStyle,
                                badgeStyleKey = homeBadgeStyleKey,
                            )
                            if (profileTitleKey == tachiyomi.domain.easteregg.crystal.CrystalMemorialIds.TITLE) {
                                eu.kanade.presentation.easteregg.crystal.CrystalProfileTitle()
                            } else if (profileTitleKey != "none") {
                                Text(
                                    text = homeProfileTitleDisplayName(profileTitleKey),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Black,
                                    color = colors.accent,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = if (nicknameAlignRight) TextAlign.End else TextAlign.Start,
                                )
                            }
                        }
                        if (showNameEditHint) {
                            if (isTabletHeaderLayout) {
                                Spacer(Modifier.width(0.dp))
                                Box(
                                    modifier = Modifier
                                        .offset(x = 0.dp, y = 9.dp)
                                        .size(18.dp)
                                        .clickable(onClick = onNameClick),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Edit,
                                        contentDescription = null,
                                        tint = colors.accent,
                                        modifier = Modifier.size(14.dp),
                                    )
                                }
                            } else {
                                Spacer(Modifier.width(6.dp))
                                Box(
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .background(colors.accent.copy(alpha = 0.2f))
                                        .border(
                                            width = 1.dp,
                                            color = colors.accent.copy(alpha = 0.45f),
                                            shape = CircleShape,
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Edit,
                                        contentDescription = null,
                                        tint = colors.accent,
                                        modifier = Modifier.size(12.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            val attachStreakToAvatarOnTablet = false

            if (showStreak && !attachStreakToAvatarOnTablet) {
                val (slotModifier, contentModifier) = frameFor(HomeHeaderLayoutElement.Streak)
                Box(slotModifier) {
                    Box(contentModifier, contentAlignment = Alignment.Center) {
                        if (winterState.seasonalEnabled && winterState.act != WinterAct.OFF) {
                            WinterSeasonalStreakBadge(
                                winterState = winterState,
                                currentStreak = currentStreak,
                                onClick = onStreakClick,
                            )
                        } else {
                            HomeStreakCounterContent(
                                currentStreak = currentStreak,
                                style = streakStyle,
                                isTabletHeaderLayout = isTabletHeaderLayout,
                                colors = colors,
                                onClick = onStreakClick,
                            )
                        }
                    }
                }
            }

            run {
                val (slotModifier, contentModifier) = frameFor(HomeHeaderLayoutElement.Avatar)
                Box(slotModifier) {
                    Box(contentModifier, contentAlignment = Alignment.Center) {
                        if (attachStreakToAvatarOnTablet) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .offset(x = (-42).dp),
                            ) {
                                HomeStreakCounterContent(
                                    currentStreak = currentStreak,
                                    style = streakStyle,
                                    isTabletHeaderLayout = isTabletHeaderLayout,
                                    colors = colors,
                                    onClick = onStreakClick,
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clickable(onClick = onAvatarClick)
                                .winterAvatarRelicRing(
                                    enabled = relicRingEnabled && winterRingDrawableRes == null,
                                    isEInk = colors.isEInk,
                                    ringColor = relicRingColor,
                                    glowColor = relicGlowColor,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            val avatarModifier = Modifier
                                .fillMaxSize()
                                .then(
                                    if (avatarFrameStyleKey != "none") {
                                        Modifier.padding(3.dp)
                                    } else {
                                        Modifier
                                    },
                                )
                                .clip(CircleShape)
                                .avatarGlitch(avatarFrameStyleKey)

                            if (userAvatar.isNotEmpty()) {
                                AsyncImage(
                                    model = userAvatar,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = avatarModifier,
                                )
                            } else {
                                Icon(
                                    Icons.Filled.AccountCircle,
                                    null,
                                    tint = colors.accent,
                                    modifier = avatarModifier,
                                )
                            }

                            if (userAvatar.isEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .size(16.dp)
                                        .background(colors.accent, CircleShape),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        Icons.Filled.CameraAlt,
                                        null,
                                        tint = colors.textOnAccent,
                                        modifier = Modifier.size(10.dp),
                                    )
                                }
                            }

                            AvatarFrameDecorations(
                                styleKey = avatarFrameStyleKey,
                                accentColor = colors.accent,
                            )

                            if (relicRingEnabled && winterRingDrawableRes != null) {
                                val wreathFilter = remember(colors.isEInk) {
                                    if (colors.isEInk) {
                                        ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })
                                    } else {
                                        null
                                    }
                                }
                                Image(
                                    painter = painterResource(winterRingDrawableRes),
                                    contentDescription = null,
                                    contentScale = ContentScale.Fit,
                                    colorFilter = wreathFilter,
                                    modifier = Modifier.requiredSize(48.dp * 1.38f),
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
private fun HomeStreakCounterContent(
    currentStreak: Int,
    style: HomeStreakCounterStyle,
    isTabletHeaderLayout: Boolean,
    colors: AuroraColors,
    onClick: (() -> Unit)? = null,
) {
    val contentModifier = Modifier.offset(y = if (isTabletHeaderLayout) (-3).dp else 0.dp)
    val clickModifier = if (onClick != null) {
        Modifier.clickable(onClick = onClick)
    } else {
        Modifier
    }
    val labelText = currentStreak.toString()
    when (style) {
        HomeStreakCounterStyle.ClassicBadge -> {
            Row(
                modifier = contentModifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(colors.surface.copy(alpha = 0.28f))
                    .border(
                        width = 1.dp,
                        color = colors.accent.copy(alpha = 0.35f),
                        shape = RoundedCornerShape(999.dp),
                    )
                    .then(clickModifier)
                    .padding(horizontal = 8.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Filled.LocalFireDepartment,
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier.size(12.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = labelText,
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.textPrimary,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
        HomeStreakCounterStyle.NumberBadgeOnly -> {
            Row(
                modifier = contentModifier.then(clickModifier),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Filled.LocalFireDepartment,
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier.size(12.dp),
                )
                Spacer(Modifier.width(4.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(colors.surface.copy(alpha = 0.28f))
                        .border(
                            width = 1.dp,
                            color = colors.accent.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(999.dp),
                        )
                        .padding(horizontal = 7.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = labelText,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textPrimary,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
        HomeStreakCounterStyle.NoBadge -> {
            Row(
                modifier = contentModifier.then(clickModifier),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Filled.LocalFireDepartment,
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier.size(12.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = labelText,
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.textPrimary,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
internal fun HomeHeaderLayoutLivePreview(
    modifier: Modifier = Modifier,
    layoutSpec: HomeHeaderLayoutSpec,
    showGreeting: Boolean = true,
    showStreak: Boolean = true,
    streakStyle: HomeStreakCounterStyle = HomeStreakCounterStyle.NoBadge,
    greetingAlignRight: Boolean = false,
    nicknameAlignRight: Boolean = false,
) {
    val nicknameStyle = remember {
        NicknameStyle(
            font = NicknameFontPreset.Default,
            fontSize = 24,
            color = NicknameColorPreset.Theme,
            outline = false,
            outlineWidth = 2,
            glow = false,
            effect = NicknameEffectPreset.None,
            customColorHex = "#FFFFFF",
        )
    }
    val greetingStyle = remember {
        GreetingStyle(
            font = NicknameFontPreset.Default,
            color = NicknameColorPreset.Theme,
            customColorHex = "#FFFFFF",
            fontSize = 12,
            alpha = 60,
            decoration = GreetingDecorationPreset.Auto,
            italic = false,
        )
    }

    HomeHubProfileHeaderCanvas(
        modifier = modifier,
        layoutSpec = layoutSpec,
        greetingText = stringResource(AYMR.strings.home_header_layout_editor_preview_greeting),
        userName = stringResource(AYMR.strings.home_header_layout_editor_preview_nickname),
        userAvatar = "",
        avatarFrameStyleKey = "none",
        homeBadgeStyleKey = "none",
        profileTitleKey = "none",
        nicknameStyle = nicknameStyle,
        greetingStyle = greetingStyle,
        showGreeting = showGreeting,
        showNameEditHint = false,
        currentStreak = 7,
        showStreak = showStreak,
        streakStyle = streakStyle,
        greetingAlignRight = greetingAlignRight,
        nicknameAlignRight = nicknameAlignRight,
        onAvatarClick = {},
        onNameClick = {},
        onGreetingClick = {},
        onStreakClick = {},
    )
}

@Composable
private fun homeProfileTitleDisplayName(titleId: String): String {
    return when (titleId) {
        "title_trinity_initiate" -> stringResource(AYMR.strings.treasury_title_trinity_initiate_title)
        "title_finisher" -> stringResource(AYMR.strings.treasury_title_finisher_title)
        "title_closer" -> stringResource(AYMR.strings.treasury_title_closer_title)
        "title_deep_reader" -> stringResource(AYMR.strings.treasury_title_deep_reader_title)
        "title_rank_4" -> stringResource(AYMR.strings.treasury_title_rank_4_title)
        else -> titleId.removePrefix("title_").replace("_", " ").replaceFirstChar {
            if (it.isLowerCase()) it.titlecase() else it.toString()
        }
    }
}

private fun decorateHomeHubNicknameWithBadge(
    nickname: String,
    badgeStyleKey: String,
): String {
    return nickname
}

@Composable
internal fun homeStreakCounterStyleLabel(style: HomeStreakCounterStyle): String {
    return when (style) {
        HomeStreakCounterStyle.ClassicBadge -> {
            stringResource(AYMR.strings.home_header_layout_editor_streak_style_classic_badge)
        }
        HomeStreakCounterStyle.NumberBadgeOnly -> {
            stringResource(AYMR.strings.home_header_layout_editor_streak_style_number_badge_only)
        }
        HomeStreakCounterStyle.NoBadge -> {
            stringResource(AYMR.strings.home_header_layout_editor_streak_style_no_badge)
        }
    }
}

@Composable
internal fun HomeStreakStyleDialog(
    currentStyle: HomeStreakCounterStyle,
    onDismiss: () -> Unit,
    onConfirm: (HomeStreakCounterStyle) -> Unit,
) {
    var selectedStyle by remember(currentStyle) { mutableStateOf(currentStyle) }
    val dialogContent: @Composable () -> Unit = {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 320.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            resolveHomeStreakStylePickerOptions().forEach { style ->
                NameStyleChip(
                    title = homeStreakCounterStyleLabel(style),
                    selected = selectedStyle == style,
                    onClick = { selectedStyle = style },
                )
            }
        }
    }

    if (rememberResolvedSettingsUiStyle() == SettingsUiStyle.Aurora) {
        AuroraFrostDialog(
            onDismiss = onDismiss,
            title = stringResource(AYMR.strings.home_header_layout_editor_streak_style_title),
            innerScroll = false,
            footer = {
                AuroraFrostCancel(
                    label = stringResource(AYMR.strings.aurora_nickname_cancel),
                    onClick = onDismiss,
                )
                AuroraFrostConfirm(
                    label = stringResource(AYMR.strings.aurora_nickname_apply),
                    onClick = { onConfirm(selectedStyle) },
                )
            },
        ) {
            dialogContent()
        }
    } else {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = {
                Text(stringResource(AYMR.strings.home_header_layout_editor_streak_style_title))
            },
            text = { dialogContent() },
            confirmButton = {
                TextButton(
                    onClick = { onConfirm(selectedStyle) },
                ) {
                    Text(stringResource(AYMR.strings.aurora_nickname_apply))
                }
            },
            dismissButton = {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(AYMR.strings.aurora_nickname_cancel))
                }
            },
        )
    }
}
