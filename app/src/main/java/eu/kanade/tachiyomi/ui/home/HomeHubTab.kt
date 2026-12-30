package eu.kanade.tachiyomi.ui.home

import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.graphics.res.animatedVectorResource
import androidx.compose.animation.graphics.res.rememberAnimatedVectorPainter
import androidx.compose.animation.graphics.vector.AnimatedImageVector
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cafe.adriel.voyager.core.model.rememberScreenModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.Navigator
import cafe.adriel.voyager.navigator.currentOrThrow
import cafe.adriel.voyager.navigator.tab.LocalTabNavigator
import cafe.adriel.voyager.navigator.tab.TabOptions
import com.tadami.aurora.R
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.HazeColorEffect
import dev.chrisbanes.haze.blur.hazeBlur
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.domain.ui.UserProfilePreferences
import eu.kanade.domain.ui.model.HomeHeaderLayoutElement
import eu.kanade.domain.ui.model.HomeHeaderLayoutSpec
import eu.kanade.domain.ui.model.HomeHeroCtaMode
import eu.kanade.domain.ui.model.HomeHubRecentCardMode
import eu.kanade.domain.ui.model.HomeStreakCounterStyle
import eu.kanade.presentation.components.TabContent
import eu.kanade.presentation.components.TabbedScreenAurora
import eu.kanade.presentation.entries.components.aurora.AuroraGlassCtaSurface
import eu.kanade.presentation.entries.components.aurora.AuroraHeroCtaMode
import eu.kanade.presentation.seasonal.winter.LocalWinterSeasonState
import eu.kanade.presentation.seasonal.winter.WinterAct
import eu.kanade.presentation.seasonal.winter.WinterEventPhase
import eu.kanade.presentation.seasonal.winter.WinterMidnightOverlay
import eu.kanade.presentation.seasonal.winter.WinterNengajoDialogHost
import eu.kanade.presentation.seasonal.winter.resolveWinterYearForSeason
import eu.kanade.presentation.seasonal.winter.rewind.WinterRewindPrebuildManager
import eu.kanade.presentation.seasonal.winter.rewind.WinterRewindScreen
import eu.kanade.presentation.seasonal.winter.rewind.resolveWinterRewindReviewYear
import eu.kanade.presentation.seasonal.winter.treasury.rememberActiveWinterEdition
import eu.kanade.presentation.seasonal.winter.treasury.winterEditionMeta
import eu.kanade.presentation.seasonal.winter.winterRelicRingColor
import eu.kanade.presentation.theme.AuroraColors
import eu.kanade.presentation.theme.AuroraTheme
import eu.kanade.presentation.theme.aurora.adaptive.AuroraDeviceClass
import eu.kanade.presentation.util.Tab
import eu.kanade.tachiyomi.ui.home.components.AnimatedNicknameOverlay
import eu.kanade.tachiyomi.ui.home.components.NicknameBadgeDecorator
import eu.kanade.tachiyomi.ui.home.components.isTreasury
import eu.kanade.tachiyomi.util.system.DeviceUtil
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import tachiyomi.data.achievement.UnlockableManager
import tachiyomi.domain.achievement.model.DayActivity
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.LocalAppHaptics
import tachiyomi.presentation.core.util.collectAsStateWithLifecycle
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import uy.kohesive.injekt.injectLazy
import java.time.LocalDate
import kotlin.math.roundToInt
import android.graphics.Color as AndroidColor

internal enum class HomeHubSection {
    Anime,
    Manga,
    Novel,
    ;

    val key: String
        get() = name.lowercase()

    companion object {
        fun fromKey(key: String): HomeHubSection {
            return entries.firstOrNull { it.key == key } ?: Anime
        }
    }
}

internal data class HomeHubScrollSnapshot(
    val index: Int,
    val offset: Int,
)

internal enum class HomeHubScrollDirection {
    Up,
    Down,
    Idle,
}

internal fun resolveHomeHubScrollDirection(
    previous: HomeHubScrollSnapshot,
    current: HomeHubScrollSnapshot,
): HomeHubScrollDirection {
    return when {
        current.index > previous.index -> HomeHubScrollDirection.Down
        current.index < previous.index -> HomeHubScrollDirection.Up
        current.offset > previous.offset -> HomeHubScrollDirection.Down
        current.offset < previous.offset -> HomeHubScrollDirection.Up
        else -> HomeHubScrollDirection.Idle
    }
}

internal fun resolveHomeHubScrollDirectionFromDelta(deltaY: Float): HomeHubScrollDirection {
    return when {
        deltaY < -0.5f -> HomeHubScrollDirection.Down
        deltaY > 0.5f -> HomeHubScrollDirection.Up
        else -> HomeHubScrollDirection.Idle
    }
}

internal fun resolveHomeHubHeaderOffset(
    currentOffsetPx: Float,
    deltaY: Float,
    maxOffsetPx: Float,
    isAtTop: Boolean,
): Float {
    if (isAtTop || maxOffsetPx <= 0f) return 0f
    return (currentOffsetPx - deltaY).coerceIn(0f, maxOffsetPx)
}

internal fun resolveHomeHubHeaderVisibility(
    currentlyVisible: Boolean,
    direction: HomeHubScrollDirection,
    isAtTop: Boolean,
): Boolean {
    if (isAtTop) return true
    return when (direction) {
        HomeHubScrollDirection.Down -> false
        HomeHubScrollDirection.Up -> true
        HomeHubScrollDirection.Idle -> currentlyVisible
    }
}

internal enum class HomeHubHeroActionIcon {
    Play,
}

internal data class HomeHubHeroActionSpec(
    val labelRes: dev.icerock.moko.resources.StringResource,
    val progressLabelRes: dev.icerock.moko.resources.StringResource,
    val icon: HomeHubHeroActionIcon,
)

internal enum class HomeHubHeroButtonVisualMode {
    AuroraGlass,
    ClassicSolid,
}

internal data class HomeHubHeroButtonSurfaceSpec(
    val containerAlpha: Float,
    val usesGradient: Boolean,
    val borderAlpha: Float,
    val innerGlowAlpha: Float,
    val highlightAlpha: Float,
)

internal fun resolveHomeHubHeroActionSpec(
    section: HomeHubSection,
    progressNumber: Double,
    mode: HomeHeroCtaMode,
): HomeHubHeroActionSpec {
    val progressLabelRes = when (section) {
        HomeHubSection.Anime -> AYMR.strings.aurora_episode_progress
        HomeHubSection.Manga, HomeHubSection.Novel -> AYMR.strings.aurora_chapter_progress
    }
    val hasProgress = progressNumber.isFinite() && progressNumber >= 0.0

    return when (mode) {
        HomeHeroCtaMode.Classic -> {
            val labelRes = if (hasProgress) MR.strings.action_resume else MR.strings.action_start
            HomeHubHeroActionSpec(
                labelRes = labelRes,
                progressLabelRes = progressLabelRes,
                icon = HomeHubHeroActionIcon.Play,
            )
        }
        HomeHeroCtaMode.Aurora -> {
            val labelRes = if (hasProgress) {
                MR.strings.action_resume
            } else {
                when (section) {
                    HomeHubSection.Anime -> AYMR.strings.aurora_play
                    HomeHubSection.Manga, HomeHubSection.Novel -> AYMR.strings.aurora_read
                }
            }
            HomeHubHeroActionSpec(
                labelRes = labelRes,
                progressLabelRes = progressLabelRes,
                icon = HomeHubHeroActionIcon.Play,
            )
        }
    }
}

internal fun resolveHomeHubHeroButtonVisualMode(mode: HomeHeroCtaMode): HomeHubHeroButtonVisualMode {
    return when (mode) {
        HomeHeroCtaMode.Aurora -> HomeHubHeroButtonVisualMode.AuroraGlass
        HomeHeroCtaMode.Classic -> HomeHubHeroButtonVisualMode.ClassicSolid
    }
}

internal fun resolveHomeHubHeroButtonSurfaceSpec(
    mode: HomeHeroCtaMode,
    isDark: Boolean,
): HomeHubHeroButtonSurfaceSpec {
    return when (mode) {
        HomeHeroCtaMode.Aurora -> HomeHubHeroButtonSurfaceSpec(
            containerAlpha = if (isDark) 0.50f else 0.78f,
            usesGradient = false,
            borderAlpha = if (isDark) 0.12f else 0.18f,
            innerGlowAlpha = if (isDark) 0.55f else 0.10f,
            highlightAlpha = if (isDark) 0f else 0.12f,
        )
        HomeHeroCtaMode.Classic -> HomeHubHeroButtonSurfaceSpec(
            containerAlpha = 1f,
            usesGradient = true,
            borderAlpha = 0.12f,
            innerGlowAlpha = 0f,
            highlightAlpha = 0f,
        )
    }
}

internal fun resolveHomeHubHeroButtonGlowEnabled(
    mode: HomeHeroCtaMode,
): Boolean {
    return when (mode) {
        HomeHeroCtaMode.Aurora -> false
        HomeHeroCtaMode.Classic -> false
    }
}

internal enum class HomeHubRecentCardRenderMode {
    AuroraPoster,
    ClassicAuroraCard,
}

internal data class HomeHubRecentPosterCardSpec(
    val posterAspectRatio: Float,
    val titleMaxLines: Int,
    val textHorizontalPaddingDp: Int,
    val textTopSpacingDp: Int,
    val textBlockMinHeightDp: Int,
)

internal data class HomeHubRecentPosterSurfaceSpec(
    val containerAlpha: Float,
    val posterAlpha: Float,
)

internal fun resolveHomeHubRecentCardRenderMode(mode: HomeHubRecentCardMode): HomeHubRecentCardRenderMode {
    return when (mode) {
        HomeHubRecentCardMode.Aurora -> HomeHubRecentCardRenderMode.AuroraPoster
        HomeHubRecentCardMode.Classic -> HomeHubRecentCardRenderMode.ClassicAuroraCard
    }
}

internal fun resolveHomeHubRecentPosterCardSpec(deviceClass: AuroraDeviceClass): HomeHubRecentPosterCardSpec {
    return when (deviceClass) {
        AuroraDeviceClass.Phone -> HomeHubRecentPosterCardSpec(
            posterAspectRatio = 0.9f,
            titleMaxLines = 2,
            textHorizontalPaddingDp = 2,
            textTopSpacingDp = 8,
            textBlockMinHeightDp = 58,
        )
        AuroraDeviceClass.TabletCompact,
        AuroraDeviceClass.TabletExpanded,
        -> HomeHubRecentPosterCardSpec(
            posterAspectRatio = 0.9f,
            titleMaxLines = 2,
            textHorizontalPaddingDp = 2,
            textTopSpacingDp = 8,
            textBlockMinHeightDp = 54,
        )
    }
}

internal fun resolveHomeHubRecentPosterSurfaceSpec(isDark: Boolean): HomeHubRecentPosterSurfaceSpec {
    return if (isDark) {
        HomeHubRecentPosterSurfaceSpec(
            containerAlpha = 0.06f,
            posterAlpha = 0.10f,
        )
    } else {
        HomeHubRecentPosterSurfaceSpec(
            containerAlpha = 0.12f,
            posterAlpha = 0.18f,
        )
    }
}

internal fun shouldResetHomeHubScroll(previousPage: Int, currentPage: Int): Boolean {
    return previousPage != currentPage
}

internal fun resolveHomeHubSectionIndex(
    sections: List<HomeHubSection>,
    section: HomeHubSection,
): Int {
    if (sections.isEmpty()) return 0
    return sections.indexOf(section).takeIf { it >= 0 } ?: 0
}

internal fun shouldSwitchHomeHubSection(
    currentIndex: Int,
    targetIndex: Int,
    lastIndex: Int,
): Boolean {
    return targetIndex in 0..lastIndex && targetIndex != currentIndex
}

internal fun shouldUseHomeHubWrappedSections(deviceClass: AuroraDeviceClass): Boolean {
    return deviceClass != AuroraDeviceClass.Phone
}

internal fun calculateHomeOpenStreak(
    activities: List<DayActivity>,
    today: LocalDate = LocalDate.now(),
): Int {
    if (activities.isEmpty()) return 0

    val activityByDate = activities.associateBy { it.date }
    val hasActivityToday = (activityByDate[today]?.level ?: 0) > 0
    var checkDate = if (hasActivityToday) today else today.minusDays(1)
    var streak = 0

    while (true) {
        val level = activityByDate[checkDate]?.level ?: 0
        if (level <= 0) break
        streak++
        checkDate = checkDate.minusDays(1)
    }

    return streak
}

internal fun shouldShowNicknameEditHint(
    currentName: String,
    isNameEdited: Boolean,
): Boolean {
    return !isNameEdited && currentName.isBlank()
}

internal fun resolveHomeHubProfileSection(
    sections: List<HomeHubSection>,
    selectedSection: HomeHubSection,
): HomeHubSection {
    return selectedSection.takeIf { it in sections } ?: sections.first()
}

@Composable
private fun resolveHomeHubDefaultNickname(section: HomeHubSection): String {
    return when (section) {
        HomeHubSection.Anime -> stringResource(AYMR.strings.home_hub_default_nickname_anime)
        HomeHubSection.Manga -> stringResource(AYMR.strings.home_hub_default_nickname_manga)
        HomeHubSection.Novel -> stringResource(AYMR.strings.home_hub_default_nickname_novel)
    }
}

internal fun resolveHomeStreakStylePickerOptions(): List<HomeStreakCounterStyle> {
    return listOf(
        HomeStreakCounterStyle.ClassicBadge,
        HomeStreakCounterStyle.NumberBadgeOnly,
        HomeStreakCounterStyle.NoBadge,
    )
}

internal fun shouldFillNicknameRowSpace(showNameEditHint: Boolean): Boolean {
    // Keep the edit hint visually attached to the nickname instead of pushing it near the avatar.
    return !showNameEditHint
}

private const val HOME_HEADER_CANVAS_HEIGHT_ONE_LINE_DP = 72
private const val HOME_HEADER_CANVAS_HEIGHT_TWO_LINES_DP = 76
private const val HOME_HEADER_CANVAS_HEIGHT_THREE_LINES_DP = 80
private const val HOME_HEADER_CANVAS_HEIGHT_FOUR_LINES_DP = 88
internal const val HOME_HEADER_PROFILE_TITLE_EXTRA_HEIGHT_DP = 22
internal const val HOME_HEADER_NICKNAME_WITH_TITLE_HEIGHT_PX = 52f

internal fun resolveGreetingLineLimit(measuredLineCount: Int): Int {
    return measuredLineCount.coerceIn(1, 4)
}

internal fun resolveHomeHeaderCanvasHeightDp(lineLimit: Int, hasProfileTitle: Boolean = false): Int {
    val baseHeight = when (lineLimit.coerceIn(1, 4)) {
        1 -> HOME_HEADER_CANVAS_HEIGHT_ONE_LINE_DP
        2 -> HOME_HEADER_CANVAS_HEIGHT_TWO_LINES_DP
        3 -> HOME_HEADER_CANVAS_HEIGHT_THREE_LINES_DP
        else -> HOME_HEADER_CANVAS_HEIGHT_FOUR_LINES_DP
    }
    return if (hasProfileTitle) baseHeight + HOME_HEADER_PROFILE_TITLE_EXTRA_HEIGHT_DP else baseHeight
}

internal fun resolveGreetingSlotHeightPx(lineLimit: Int): Float {
    return when (lineLimit.coerceIn(1, 4)) {
        1 -> 24f
        2 -> 36f
        3 -> 48f
        else -> 56f
    }
}

private const val HOME_HEADER_NICKNAME_MIN_GAP_PX = 2f
private const val HOME_HEADER_DEFAULT_NICKNAME_Y_PX = 26f
private const val HOME_HEADER_NICKNAME_ATTACH_TOLERANCE_PX = 6f

internal fun resolveNicknameYForGreetingOverlap(
    nicknameY: Float,
    greetingY: Float,
    greetingHeight: Float,
    minGap: Float = HOME_HEADER_NICKNAME_MIN_GAP_PX,
    nicknameX: Float = 0f,
    nicknameWidth: Float = Float.POSITIVE_INFINITY,
    greetingX: Float = 0f,
    greetingWidth: Float = Float.POSITIVE_INFINITY,
    defaultNicknameY: Float = HOME_HEADER_DEFAULT_NICKNAME_Y_PX,
    attachTolerance: Float = HOME_HEADER_NICKNAME_ATTACH_TOLERANCE_PX,
): Float {
    if (!rangesOverlap(nicknameX, nicknameWidth, greetingX, greetingWidth)) {
        return nicknameY
    }

    val minimumSafeNicknameY = greetingY + greetingHeight + minGap
    val attachThreshold = defaultNicknameY + attachTolerance
    return if (nicknameY <= attachThreshold) {
        minimumSafeNicknameY
    } else {
        maxOf(nicknameY, minimumSafeNicknameY)
    }
}

internal fun resolveHomeHeaderEffectivePoint(
    element: HomeHeaderLayoutElement,
    layoutSpec: HomeHeaderLayoutSpec,
    elementSizes: Map<HomeHeaderLayoutElement, HomeHeaderPixelSize>,
    canvasWidth: Float,
    canvasHeight: Float,
    showGreeting: Boolean,
): HomeHeaderPixelPoint {
    fun pointFor(target: HomeHeaderLayoutElement): HomeHeaderPixelPoint {
        val size = elementSizes.getValue(target)
        return clampHomeHeaderPixelPoint(
            point = HomeHeaderPixelPoint(
                x = layoutSpec.positionOf(target).x,
                y = layoutSpec.positionOf(target).y,
            ),
            elementSize = size,
            canvasWidth = canvasWidth,
            canvasHeight = canvasHeight,
        )
    }

    val point = pointFor(element)
    if (element != HomeHeaderLayoutElement.Nickname || !showGreeting) {
        return point
    }

    val nicknameSize = elementSizes.getValue(HomeHeaderLayoutElement.Nickname)
    val greetingPoint = pointFor(HomeHeaderLayoutElement.Greeting)
    val greetingSize = elementSizes.getValue(HomeHeaderLayoutElement.Greeting)
    return point.copy(
        y = resolveNicknameYForGreetingOverlap(
            nicknameY = point.y,
            greetingY = greetingPoint.y,
            greetingHeight = greetingSize.height,
            nicknameX = point.x,
            nicknameWidth = nicknameSize.width,
            greetingX = greetingPoint.x,
            greetingWidth = greetingSize.width,
        ),
    )
}

private fun rangesOverlap(
    firstX: Float,
    firstWidth: Float,
    secondX: Float,
    secondWidth: Float,
): Boolean {
    if (!firstWidth.isFinite() || !secondWidth.isFinite()) {
        return true
    }

    val safeFirstWidth = firstWidth.coerceAtLeast(0f)
    val safeSecondWidth = secondWidth.coerceAtLeast(0f)
    if (safeFirstWidth == 0f || safeSecondWidth == 0f) {
        return false
    }

    return firstX < secondX + safeSecondWidth &&
        firstX + safeFirstWidth > secondX
}

private val greetingDecorators = listOf("✦", "✧", "◆", "◇")

internal enum class GreetingDecorationPreset(val key: String) {
    Auto("auto"),
    None("none"),
    Sparkle("sparkle"),
    Hearts("hearts"),
    Stars("stars"),
    Flowers("flowers"),
    ;

    companion object {
        fun fromKey(key: String): GreetingDecorationPreset {
            return entries.firstOrNull { it.key == key } ?: Auto
        }
    }
}

internal fun decorateGreetingText(
    text: String,
    decoration: GreetingDecorationPreset = GreetingDecorationPreset.Auto,
): String {
    val trimmed = text.trim()
    if (trimmed.isEmpty()) return text
    return when (decoration) {
        GreetingDecorationPreset.Auto -> {
            val marker = greetingDecorators[Math.floorMod(trimmed.hashCode(), greetingDecorators.size)]
            "$marker $trimmed $marker"
        }
        GreetingDecorationPreset.None -> trimmed
        GreetingDecorationPreset.Sparkle -> "✦ $trimmed ✦"
        GreetingDecorationPreset.Hearts -> "♡ $trimmed ♡"
        GreetingDecorationPreset.Stars -> "★ $trimmed ★"
        GreetingDecorationPreset.Flowers -> "✿ $trimmed ✿"
    }
}

internal enum class NicknameFontPreset(val key: String, val fontRes: Int?) {
    Default("default", null),
    Montserrat("montserrat", R.font.montserrat_bold),
    Lora("lora", R.font.lora),
    Nunito("nunito", R.font.nunito),
    PtSerif("pt_serif", R.font.pt_serif),
    ;

    companion object {
        fun fromKey(key: String): NicknameFontPreset {
            return entries.firstOrNull { it.key == key } ?: Default
        }
    }
}

internal enum class NicknameColorPreset(val key: String) {
    Theme("theme"),
    Accent("accent"),
    Gold("gold"),
    Cyan("cyan"),
    Pink("pink"),
    Custom("custom"),
    ;

    companion object {
        fun fromKey(key: String): NicknameColorPreset {
            return entries.firstOrNull { it.key == key } ?: Theme
        }
    }
}

internal enum class NicknameEffectPreset(val key: String) {
    None("none"),
    Sparkle("sparkle"),
    Hearts("hearts"),
    Stars("stars"),
    Flowers("flowers"),
    Kawaii("kawaii"),
    Cat("cat"),
    Moon("moon"),
    Cloud("cloud"),
    Ribbon("ribbon"),
    Sakura("sakura"),
    AuroraCrown("aurora_crown"),
    GlitchRune("glitch_rune"),
    GlitchRuneRed("glitch_rune_red"),
    Cipher("cipher"),
    TrinityPrism("trinity_prism"),
    ShadowCrown("shadow_crown"),
    RankSigils("rank_sigils"),
    ;

    companion object {
        fun fromKey(key: String): NicknameEffectPreset {
            return entries.firstOrNull { it.key == key } ?: None
        }
    }
}

@Immutable
internal data class NicknameStyle(
    val font: NicknameFontPreset,
    val fontSize: Int,
    val color: NicknameColorPreset,
    val outline: Boolean,
    val outlineWidth: Int,
    val glow: Boolean,
    val effect: NicknameEffectPreset,
    val customColorHex: String,
)

@Immutable
internal data class GreetingStyle(
    val font: NicknameFontPreset,
    val color: NicknameColorPreset,
    val customColorHex: String,
    val fontSize: Int,
    val alpha: Int,
    val decoration: GreetingDecorationPreset,
    val italic: Boolean,
)

internal data class HomeHubUiState(
    val hero: HomeHubHero? = null,
    val history: List<HomeHubHistory> = emptyList(),
    val recommendations: List<HomeHubRecommendation> = emptyList(),
    val discovery: List<HomeHubDiscoveryItem> = emptyList(),
    /**
     * Полный пул подборки (без тизерного окна). Hero-карусель «Кинематографичный фокус» листает его,
     * обычный ряд «Для тебя» по-прежнему берёт окно [discovery].
     */
    val discoveryPool: List<HomeHubDiscoveryItem> = emptyList(),
    val discoveryEnabled: Boolean = false,
    val isDiscoveryLoading: Boolean = false,
    val isDiscoveryRefreshing: Boolean = false,
    val isDiscoveryFailed: Boolean = false,
    val discoveryFailedSourceCount: Int = 0,
    val discoveryLastUpdated: Long? = null,
    val userName: String,
    val userAvatar: String,
    val greeting: dev.icerock.moko.resources.StringResource,
    val greetingReady: Boolean,
    val isLoading: Boolean,
    val showWelcome: Boolean,
    val showFilteredEmpty: Boolean = false,
    val availableSources: List<HomeSourceItem> = emptyList(),
)

internal fun HomeHubUiState.reduceDismissTeaserCard(
    likedCleanTitle: String,
    targetCount: Int = discovery.size,
    dismissedTitles: Set<String> = emptySet(),
): HomeHubUiState {
    val patched = patchAfterLocalLike(
        currentTeaser = discovery,
        persistedPool = discoveryPool,
        likedCleanTitle = likedCleanTitle,
        targetCount = targetCount,
        dismissedTitles = dismissedTitles,
    )
    return copy(discovery = patched)
}

internal data class HomeHubHero(
    val entryId: Long,
    val title: String,
    val progressNumber: Double,
    val coverData: Any?,
)

internal data class HomeHubHistory(
    val entryId: Long,
    val title: String,
    val progressNumber: Double,
    val coverData: Any?,
    val section: HomeHubSection,
)

internal data class HomeHubRecommendation(
    val entryId: Long,
    val title: String,
    val coverData: Any?,
    val subtitle: String? = null,
    val section: HomeHubSection = HomeHubSection.Anime,
    val progressNumerator: Long = 0,
    val progressDenominator: Long = 1,
    val activeNumber: Double? = null,
)

internal data class HomeHubDiscoveryItem(
    val title: String,
    val cleanTitle: String,
    val coverUrl: String?,
    val seedTitle: String?,
    val reasonPayload: String?,
    val provider: String,
    val rowType: tachiyomi.domain.discovery.model.DiscoveryRowType,
    val mediaType: tachiyomi.domain.discovery.model.DiscoveryMediaType,
    // Plugin-binding для direct open (Home-тизеры): полная связка открывает экран тайтла.
    val sourceId: Long? = null,
    val sourceUrl: String? = null,
    // Метка последнего показа (48h-окно): hero-карусель Stage заказывает непоказанное вперёд.
    val shownAt: Long? = null,
    val genres: List<String> = emptyList(),
    val hasPriorityBoost: Boolean = false,
    val trustedAliases: Set<String> = emptySet(),
)

/** Бейдж «откроется напрямую»: только полная привязка (id + непустой url). */
internal fun HomeHubDiscoveryItem.showsDirectOpenBadge(): Boolean =
    sourceId != null && !sourceUrl.isNullOrBlank()

object HomeHubTab : Tab {

    private val uiPreferences: UiPreferences by injectLazy()
    private val activityDataRepository: tachiyomi.domain.achievement.repository.ActivityDataRepository by injectLazy()
    private val userProfilePreferences: UserProfilePreferences by injectLazy()
    private val discoveryPreferences: eu.kanade.domain.discovery.service.DiscoveryPreferences by injectLazy()
    private val discoveryRepository: tachiyomi.domain.discovery.repository.DiscoveryRepository by injectLazy()
    private val checkedBindingBackfillInProcess = java.util.concurrent.atomic.AtomicBoolean(false)

    override val options: TabOptions
        @Composable
        get() {
            val title = stringResource(AYMR.strings.aurora_home)
            val isSelected = LocalTabNavigator.current.current is HomeHubTab
            val image = AnimatedImageVector.animatedVectorResource(R.drawable.anim_home_enter)
            return TabOptions(
                index = 0u,
                title = title,
                icon = rememberAnimatedVectorPainter(image, isSelected),
            )
        }

    override suspend fun onReselect(navigator: Navigator) {
        navigator.push(uiPreferences.navStyle().get().moreTab)
    }

    @Composable
    override fun Content() {
        var hasReportedDrawn by remember { mutableStateOf(false) }
        val winterState = LocalWinterSeasonState.current

        val showAnimeSection by uiPreferences.showAnimeSection().collectAsStateWithLifecycle()
        val showMangaSection by uiPreferences.showMangaSection().collectAsStateWithLifecycle()
        val showNovelSection by uiPreferences.showNovelSection().collectAsStateWithLifecycle()

        val sections = remember(showAnimeSection, showMangaSection, showNovelSection) {
            buildList {
                if (showAnimeSection) add(HomeHubSection.Anime)
                if (showMangaSection) add(HomeHubSection.Manga)
                if (showNovelSection) add(HomeHubSection.Novel)
            }.ifEmpty { listOf(HomeHubSection.Anime) }
        }

        val homeHubLastSectionPreference = remember { userProfilePreferences.homeHubLastSection() }
        val initialSelectedSection = remember(sections) {
            HomeHubSection.fromKey(homeHubLastSectionPreference.get())
                .takeIf { it in sections }
                ?: sections.first()
        }
        var selectedSection by rememberSaveable { mutableStateOf(initialSelectedSection) }

        LaunchedEffect(sections) {
            if (selectedSection !in sections) {
                selectedSection = HomeHubSection.fromKey(homeHubLastSectionPreference.get())
                    .takeIf { it in sections }
                    ?: sections.first()
            }
        }
        LaunchedEffect(selectedSection) {
            val key = selectedSection.key
            if (homeHubLastSectionPreference.get() != key) {
                homeHubLastSectionPreference.set(key)
            }
        }

        var animeSearchQuery by rememberSaveable { mutableStateOf<String?>(null) }
        var mangaSearchQuery by rememberSaveable { mutableStateOf<String?>(null) }
        var novelSearchQuery by rememberSaveable { mutableStateOf<String?>(null) }
        val scope = rememberCoroutineScope()
        var currentStreak by remember { mutableIntStateOf(userProfilePreferences.lastKnownStreak().get()) }

        val profileSection = resolveHomeHubProfileSection(sections, selectedSection)
        val animeScreenModel = HomeHubTab.rememberScreenModel { HomeHubScreenModel() }
        val mangaScreenModel = HomeHubTab.rememberScreenModel { MangaHomeHubScreenModel() }
        val novelScreenModel = HomeHubTab.rememberScreenModel { NovelHomeHubScreenModel() }

        val profileScreenModel = when (profileSection) {
            HomeHubSection.Anime -> animeScreenModel
            HomeHubSection.Manga -> mangaScreenModel
            HomeHubSection.Novel -> novelScreenModel
        }
        // Narrow header projection: content updates (history/discovery/recent) inside the active
        // ScreenModel must not recompose HomeHubTab, TabbedScreenAurora, or the HorizontalPager.
        val headerSnapshotFlow = remember(profileScreenModel) {
            profileScreenModel.state
                .map { it.toHeaderSnapshot() }
                .distinctUntilChanged()
        }
        val headerState by headerSnapshotFlow.collectAsStateWithLifecycle(
            initialValue = profileScreenModel.state.value.toHeaderSnapshot(),
        )
        val headerUserName = headerState.userName
        val headerDisplayUserName = headerUserName.ifBlank { resolveHomeHubDefaultNickname(profileSection) }
        val headerUserAvatar = headerState.userAvatar
        val headerGreeting = headerState.greeting
        val headerGreetingReady = headerState.greetingReady

        // Note: defer flag log is emitted from the early declaration point in first composition
        // (actual value becomes true on next recompose)

        LaunchedEffect(Unit) {
            userProfilePreferences.migrateGreetingDefaultsV026IfNeeded()
        }
        LaunchedEffect(Unit) {
            activityDataRepository.getActivityData(days = 365)
                .collectLatest { activities ->
                    val calculatedStreak = calculateHomeOpenStreak(activities)
                    if (currentStreak != calculatedStreak) {
                        currentStreak = calculatedStreak
                        userProfilePreferences.lastKnownStreak().set(calculatedStreak)
                    }
                }
        }

        val isNameEdited by userProfilePreferences.nameEdited().collectAsStateWithLifecycle()
        val showHomeGreeting by userProfilePreferences.showHomeGreeting().collectAsStateWithLifecycle()
        val showHomeStreak by userProfilePreferences.showHomeStreak().collectAsStateWithLifecycle()

        val homeStreakCounterStyleKey by userProfilePreferences.homeStreakCounterStyle().collectAsStateWithLifecycle()
        val homeStreakCounterStyle = HomeStreakCounterStyle.fromKey(homeStreakCounterStyleKey)
        val homeHeroCtaModeKey by userProfilePreferences.homeHeroCtaMode().collectAsStateWithLifecycle()
        val homeHeroCtaMode = HomeHeroCtaMode.fromKey(homeHeroCtaModeKey)
        val homeHubRecentCardModeKey by userProfilePreferences.homeHubRecentCardMode().collectAsStateWithLifecycle()
        val homeHubRecentCardMode = HomeHubRecentCardMode.fromKey(homeHubRecentCardModeKey)
        val homeHeroModeKey by discoveryPreferences.homeHeroMode().collectAsStateWithLifecycle()
        val homeHeroMode = eu.kanade.domain.ui.model.HomeHeroMode.fromKey(homeHeroModeKey)

        val homeHeaderGreetingAlignRight by userProfilePreferences
            .homeHeaderGreetingAlignRight()
            .collectAsStateWithLifecycle()
        val homeHeaderNicknameAlignRight by userProfilePreferences
            .homeHeaderNicknameAlignRight()
            .collectAsStateWithLifecycle()

        val homeHeaderLayoutJson by userProfilePreferences.homeHeaderLayoutJson().collectAsStateWithLifecycle()
        val homeHeaderLayout = remember(homeHeaderLayoutJson) {
            userProfilePreferences.getHomeHeaderLayoutOrDefault()
        }

        val nicknameFontKey by userProfilePreferences.nicknameFont().collectAsStateWithLifecycle()
        val nicknameFontSize by userProfilePreferences.nicknameFontSize().collectAsStateWithLifecycle()
        val nicknameColorKey by userProfilePreferences.nicknameColor().collectAsStateWithLifecycle()
        val nicknameCustomColorHex by userProfilePreferences.nicknameCustomColorHex().collectAsStateWithLifecycle()
        val nicknameOutline by userProfilePreferences.nicknameOutline().collectAsStateWithLifecycle()
        val nicknameOutlineWidth by userProfilePreferences.nicknameOutlineWidth().collectAsStateWithLifecycle()
        val nicknameGlow by userProfilePreferences.nicknameGlow().collectAsStateWithLifecycle()
        val nicknameEffectKey by userProfilePreferences.nicknameEffect().collectAsStateWithLifecycle()
        val avatarFrameStyleKey by userProfilePreferences.avatarFrameStyle().collectAsStateWithLifecycle()
        val homeBadgeStyleKey by userProfilePreferences.homeBadgeStyle().collectAsStateWithLifecycle()
        val profileTitleKey by userProfilePreferences.profileTitle().collectAsStateWithLifecycle()

        val nicknameStyle = remember(
            nicknameFontKey,
            nicknameFontSize,
            nicknameColorKey,
            nicknameOutline,
            nicknameOutlineWidth,
            nicknameGlow,
            nicknameEffectKey,
            nicknameCustomColorHex,
        ) {
            NicknameStyle(
                font = NicknameFontPreset.fromKey(nicknameFontKey),
                fontSize = nicknameFontSize.coerceIn(14, 36),
                color = NicknameColorPreset.fromKey(nicknameColorKey),
                outline = nicknameOutline,
                outlineWidth = nicknameOutlineWidth,
                glow = nicknameGlow,
                effect = NicknameEffectPreset.fromKey(nicknameEffectKey),
                customColorHex = nicknameCustomColorHex,
            )
        }

        val greetingFontKey by userProfilePreferences.greetingFont().collectAsStateWithLifecycle()
        val greetingColorKey by userProfilePreferences.greetingColor().collectAsStateWithLifecycle()
        val greetingCustomColorHex by userProfilePreferences.greetingCustomColorHex().collectAsStateWithLifecycle()
        val greetingFontSize by userProfilePreferences.greetingFontSize().collectAsStateWithLifecycle()
        val greetingAlpha by userProfilePreferences.greetingAlpha().collectAsStateWithLifecycle()
        val greetingDecorationKey by userProfilePreferences.greetingDecoration().collectAsStateWithLifecycle()
        val greetingItalic by userProfilePreferences.greetingItalic().collectAsStateWithLifecycle()
        val greetingStyle = remember(
            greetingFontKey,
            greetingColorKey,
            greetingCustomColorHex,
            greetingFontSize,
            greetingAlpha,
            greetingDecorationKey,
            greetingItalic,
        ) {
            GreetingStyle(
                font = NicknameFontPreset.fromKey(greetingFontKey),
                color = NicknameColorPreset.fromKey(greetingColorKey),
                customColorHex = greetingCustomColorHex,
                fontSize = greetingFontSize.coerceIn(10, 26),
                alpha = greetingAlpha.coerceIn(10, 100),
                decoration = GreetingDecorationPreset.fromKey(greetingDecorationKey),
                italic = greetingItalic,
            )
        }

        val disableHomeHeaderScrollHide by uiPreferences.disableHomeHeaderScrollHide().collectAsStateWithLifecycle()

        val showNameEditHint = shouldShowNicknameEditHint(
            currentName = headerUserName,
            isNameEdited = isNameEdited,
        )

        // PERF: report fully drawn when we have cached content on launch for faster perceived startup
        val context = LocalContext.current
        LaunchedEffect(headerState.isLoading) {
            if (!headerState.isLoading && !hasReportedDrawn) {
                try {
                    (context as? ComponentActivity)?.reportFullyDrawn()
                } catch (e: Exception) {
                    // Metrics-only call; some OEM ROMs (e.g. Samsung Android 9) throw
                    // SecurityException from its internal broadcast — must not crash the app.
                    logcat(LogPriority.WARN, e) { "reportFullyDrawn failed" }
                }
                hasReportedDrawn = true
            }
        }

        // Страховка расписания ленты «Для тебя»: идемпотентно (ExistingPeriodicWorkPolicy.UPDATE),
        // покрывает первый запуск, dev-сборки (миграция 208f) и восстановление после очистки данных.
        LaunchedEffect(Unit) {
            eu.kanade.tachiyomi.data.discovery.DiscoveryUpdateJob.setupTask(context)
            // Backfill после апгрейда: кэш старше миграции 58 хранит SOURCE-строки без
            // привязки (source_id NULL) — на них direct open деградировал бы в шторку,
            // пока ленту не обновили вручную. Разовый чек на версию приложения + тихая
            // перегенерация при наличии непривязанных SOURCE-строк.
            if (checkedBindingBackfillInProcess.compareAndSet(false, true)) {
                eu.kanade.tachiyomi.data.discovery.scheduleDiscoveryBindingBackfill(
                    discoveryPreferences,
                    discoveryRepository,
                    eu.kanade.tachiyomi.AppInfo.getVersionCode(),
                ) { eu.kanade.tachiyomi.data.discovery.DiscoveryUpdateJob.backfillRefresh(context) }
            }
            if (discoveryPreferences.retirementResetVersion().get() <
                eu.kanade.domain.discovery.service.DiscoveryPreferences.CURRENT_RETIREMENT_RESET_VERSION
            ) {
                val cleared = discoveryRepository.clearRetirementBlocks()
                logcat { "[DiscoveryReset] cleared $cleared blocked titles" }
                discoveryPreferences.retirementResetVersion().set(
                    eu.kanade.domain.discovery.service.DiscoveryPreferences.CURRENT_RETIREMENT_RESET_VERSION,
                )
            }
        }
        // Per-media bootstrap: если лента активной вкладки никогда не генерировалась —
        // one-shot сразу (фикс дыры: после успеха аниме манга/новеллы ждали бы до 24ч).
        // Анти-шторм: повторная попытка не чаще DISCOVERY_BOOTSTRAP_RETRY_MS — при стойких
        // неудачах (оффлайн, все ряды failed) свайп вкладок не перезапускает генерацию.
        LaunchedEffect(selectedSection, profileSection, profileScreenModel) {
            if (profileSection != selectedSection) return@LaunchedEffect
            val mediaType = when (selectedSection) {
                HomeHubSection.Anime -> tachiyomi.domain.discovery.model.DiscoveryMediaType.ANIME
                HomeHubSection.Manga -> tachiyomi.domain.discovery.model.DiscoveryMediaType.MANGA
                HomeHubSection.Novel -> tachiyomi.domain.discovery.model.DiscoveryMediaType.NOVEL
            }
            profileScreenModel.state
                .map { Triple(it.isDiscoveryLoading, it.isDiscoveryRefreshing, it.discoveryPool.isEmpty()) }
                .distinctUntilChanged()
                .collectLatest { (isDiscoveryLoading, isDiscoveryRefreshing, isPoolEmpty) ->
                    if (!discoveryPreferences.discoveryEnabled().get()) return@collectLatest
                    val lastUpdatedAt = discoveryRepository.lastUpdatedAt(mediaType)
                    val inventorySettledEmpty = !isDiscoveryLoading && !isDiscoveryRefreshing && isPoolEmpty
                    val hasStrictFilters = discoveryPreferences.requiredGenres(mediaType).get().isNotBlank() ||
                        discoveryPreferences.ignoredGenres(mediaType).get().isNotBlank() ||
                        discoveryPreferences.releaseStatusFilter().get().isNotBlank()
                    if (
                        eu.kanade.tachiyomi.data.discovery.shouldBootstrapDiscoveryFeed(
                            lastUpdatedAt = lastUpdatedAt,
                            lastBootstrapAttemptAt = discoveryPreferences.bootstrapAttemptAt(mediaType).get(),
                            hasEligibleVisibleItems = !inventorySettledEmpty,
                            hasStrictUserFilters = hasStrictFilters,
                        )
                    ) {
                        discoveryPreferences.bootstrapAttemptAt(mediaType).set(System.currentTimeMillis())
                        eu.kanade.tachiyomi.data.discovery.DiscoveryUpdateJob.bootstrap(context, mediaType)
                    }
                }
        }
        var hiddenSnackItem by remember { mutableStateOf<HomeHubDiscoveryItem?>(null) }
        // B2: теговый snackbar — (тег, число скрытых карточек, исходный медиатип для undo).
        var tagSnack by remember {
            mutableStateOf<Triple<String, Int, tachiyomi.domain.discovery.model.DiscoveryMediaType>?>(null)
        }
        val discoveryHideScope = rememberCoroutineScope()
        LaunchedEffect(hiddenSnackItem, tagSnack) {
            if (hiddenSnackItem != null || tagSnack != null) {
                delay(4000)
                hiddenSnackItem = null
                tagSnack = null
            }
        }
        val onDiscoveryHide: (HomeHubDiscoveryItem) -> Unit = { item ->
            // mediaType берём из айтема, а не из текущей вкладки: snackbar переживает
            // свайп между вкладками, и undo обязан целиться в исходный медиатип.
            // Оптимистично убираем карточку и показываем snackbar мгновенно; запись в БД и
            // негативный сигнал вкуса выполняются в фоне контроллером.
            when (item.mediaType) {
                tachiyomi.domain.discovery.model.DiscoveryMediaType.NOVEL ->
                    novelScreenModel.hideDiscoveryItem(item)
                tachiyomi.domain.discovery.model.DiscoveryMediaType.MANGA ->
                    mangaScreenModel.hideDiscoveryItem(item)
                tachiyomi.domain.discovery.model.DiscoveryMediaType.ANIME ->
                    animeScreenModel.hideDiscoveryItem(item)
            }
            hiddenSnackItem = item
        }
        val onDiscoveryBlacklistTag: (HomeHubDiscoveryItem, String, Int) -> Unit = { item, tag, count ->
            discoveryHideScope.launch {
                discoveryRepository.blacklistTag(item.mediaType, tag)
                tagSnack = Triple(tag, count, item.mediaType)
            }
        }
        val onUndoHidden: () -> Unit = {
            val snack = tagSnack
            if (snack != null) {
                tagSnack = null
                discoveryHideScope.launch {
                    discoveryRepository.unblacklistTag(snack.third, snack.first)
                }
            } else {
                val item = hiddenSnackItem
                hiddenSnackItem = null
                if (item != null) {
                    when (item.mediaType) {
                        tachiyomi.domain.discovery.model.DiscoveryMediaType.NOVEL ->
                            novelScreenModel.restoreHiddenTeaserItem(item)
                        tachiyomi.domain.discovery.model.DiscoveryMediaType.MANGA ->
                            mangaScreenModel.restoreHiddenTeaserItem(item)
                        tachiyomi.domain.discovery.model.DiscoveryMediaType.ANIME ->
                            animeScreenModel.restoreHiddenTeaserItem(item)
                    }
                }
            }
        }
        val currentTagSnack = tagSnack
        val hiddenSnackText = when {
            currentTagSnack != null -> stringResource(
                AYMR.strings.for_you_tag_blacklist_undo,
                currentTagSnack.second,
                currentTagSnack.first,
            )
            hiddenSnackItem != null -> stringResource(AYMR.strings.for_you_hidden_snackbar)
            else -> null
        }

        val photoPickerLauncher = rememberLauncherForActivityResult(
            ActivityResultContracts.GetContent(),
        ) { uri ->
            uri?.let { profileScreenModel.updateUserAvatar(it.toString()) }
        }

        var showNameDialog by remember { mutableStateOf(false) }
        var showGreetingDialog by remember { mutableStateOf(false) }
        var showStreakStyleDialog by remember { mutableStateOf(false) }
        var showWinterNengajo by remember { mutableStateOf(false) }
        var showMidnightThaw by remember { mutableStateOf(false) }
        if (showStreakStyleDialog) {
            HomeStreakStyleDialog(
                currentStyle = homeStreakCounterStyle,
                onDismiss = { showStreakStyleDialog = false },
                onConfirm = { selectedStyle ->
                    userProfilePreferences.homeStreakCounterStyle().set(selectedStyle.key)
                    showStreakStyleDialog = false
                },
            )
        }

        // Do not persist collapsed header position across app relaunches.
        val headerOffsetPxState = remember { mutableFloatStateOf(0f) }
        val headerHeightPxState = remember { mutableIntStateOf(0) }
        var scrollResetToken by rememberSaveable { mutableIntStateOf(0) }

        val currentDisableHeaderScrollHide by rememberUpdatedState(disableHomeHeaderScrollHide)
        val currentSelectedSection by rememberUpdatedState(selectedSection)
        val onScrollSignal: (HomeHubSection, Float, Boolean) -> Unit = remember {
            { section, deltaY, atTop ->
                if (!currentDisableHeaderScrollHide && section == currentSelectedSection) {
                    headerOffsetPxState.floatValue = resolveHomeHubHeaderOffset(
                        currentOffsetPx = headerOffsetPxState.floatValue,
                        deltaY = deltaY,
                        maxOffsetPx = headerHeightPxState.intValue.toFloat(),
                        isAtTop = atTop,
                    )
                }
            }
        }

        // PERF: Keep a stable bridge state so `tabs` is NOT rebuilt on every section switch,
        // scrollResetToken bump, or search query edit. Rebuilding TabContent lambdas mid-swipe
        // forced TabbedScreenAurora + HorizontalPager to recompose right at the 50% drag mark.
        val pagerBridge = remember {
            HomeHubPagerBridgeState(
                initialSection = selectedSection,
                initialHeroCtaMode = homeHeroCtaMode,
                initialRecentCardMode = homeHubRecentCardMode,
                initialHeroMode = homeHeroMode,
            )
        }
        pagerBridge.activeSection = selectedSection
        pagerBridge.scrollResetToken = scrollResetToken
        pagerBridge.animeSearchQuery = animeSearchQuery
        pagerBridge.mangaSearchQuery = mangaSearchQuery
        pagerBridge.novelSearchQuery = novelSearchQuery
        pagerBridge.heroCtaMode = homeHeroCtaMode
        pagerBridge.recentCardMode = homeHubRecentCardMode
        pagerBridge.heroMode = homeHeroMode
        pagerBridge.hiddenSnackbar = hiddenSnackText
        pagerBridge.onUndoHidden = onUndoHidden
        pagerBridge.onDiscoveryHide = onDiscoveryHide
        pagerBridge.onDiscoveryBlacklistTag = onDiscoveryBlacklistTag
        pagerBridge.onScrollSignal = onScrollSignal

        val tabs = remember(sections, animeScreenModel, mangaScreenModel, novelScreenModel, pagerBridge) {
            sections.map { section ->
                when (section) {
                    HomeHubSection.Anime -> TabContent(
                        titleRes = AYMR.strings.label_anime,
                        searchEnabled = true,
                        content = { contentPadding, _ ->
                            AnimeHomeHub(
                                contentPadding = contentPadding,
                                searchQuery = pagerBridge.animeSearchQuery,
                                heroCtaMode = pagerBridge.heroCtaMode,
                                recentCardMode = pagerBridge.recentCardMode,
                                heroMode = pagerBridge.heroMode,
                                hiddenSnackbar = pagerBridge.hiddenSnackbar,
                                onUndoHidden = { pagerBridge.onUndoHidden() },
                                onDiscoveryLongClick = { pagerBridge.onDiscoveryHide(it) },
                                onDiscoveryBlacklistTag = { item, tag, count ->
                                    pagerBridge.onDiscoveryBlacklistTag(item, tag, count)
                                },
                                onDiscoveryItemFocused = { animeScreenModel.markDiscoveryItemShown(it) },
                                activeSection = pagerBridge.activeSection,
                                scrollResetToken = pagerBridge.scrollResetToken,
                                onScrollSignal = pagerBridge.onScrollSignal,
                                providedScreenModel = animeScreenModel,
                            )
                        },
                    )
                    HomeHubSection.Manga -> TabContent(
                        titleRes = AYMR.strings.label_manga,
                        searchEnabled = true,
                        content = { contentPadding, _ ->
                            MangaHomeHub(
                                contentPadding = contentPadding,
                                searchQuery = pagerBridge.mangaSearchQuery,
                                heroCtaMode = pagerBridge.heroCtaMode,
                                recentCardMode = pagerBridge.recentCardMode,
                                heroMode = pagerBridge.heroMode,
                                hiddenSnackbar = pagerBridge.hiddenSnackbar,
                                onUndoHidden = { pagerBridge.onUndoHidden() },
                                onDiscoveryLongClick = { pagerBridge.onDiscoveryHide(it) },
                                onDiscoveryBlacklistTag = { item, tag, count ->
                                    pagerBridge.onDiscoveryBlacklistTag(item, tag, count)
                                },
                                onDiscoveryItemFocused = { mangaScreenModel.markDiscoveryItemShown(it) },
                                activeSection = pagerBridge.activeSection,
                                scrollResetToken = pagerBridge.scrollResetToken,
                                onScrollSignal = pagerBridge.onScrollSignal,
                                providedScreenModel = mangaScreenModel,
                            )
                        },
                    )
                    HomeHubSection.Novel -> TabContent(
                        titleRes = AYMR.strings.label_novel,
                        searchEnabled = true,
                        content = { contentPadding, _ ->
                            NovelHomeHub(
                                contentPadding = contentPadding,
                                searchQuery = pagerBridge.novelSearchQuery,
                                heroCtaMode = pagerBridge.heroCtaMode,
                                recentCardMode = pagerBridge.recentCardMode,
                                heroMode = pagerBridge.heroMode,
                                hiddenSnackbar = pagerBridge.hiddenSnackbar,
                                onUndoHidden = { pagerBridge.onUndoHidden() },
                                onDiscoveryLongClick = { pagerBridge.onDiscoveryHide(it) },
                                onDiscoveryBlacklistTag = { item, tag, count ->
                                    pagerBridge.onDiscoveryBlacklistTag(item, tag, count)
                                },
                                onDiscoveryItemFocused = { novelScreenModel.markDiscoveryItemShown(it) },
                                activeSection = pagerBridge.activeSection,
                                scrollResetToken = pagerBridge.scrollResetToken,
                                onScrollSignal = pagerBridge.onScrollSignal,
                                providedScreenModel = novelScreenModel,
                            )
                        },
                    )
                }
            }.toPersistentList()
        }

        val initialIndex = resolveHomeHubSectionIndex(sections, selectedSection)
        val pagerState = rememberPagerState(initialPage = initialIndex) { tabs.size }
        val isLowRamDevice = remember(context) {
            DeviceUtil.isLowRamDevice(context.applicationContext ?: context)
        }
        val beyondViewportPageCount = remember(tabs.size, isLowRamDevice) {
            resolveHomeHubBeyondViewportPageCount(
                tabCount = tabs.size,
                isLowRamDevice = isLowRamDevice,
            )
        }
        val tabRibbonSpec = remember { homeHubTabRibbonAnimationSpec() }
        var pendingTabTargetPage by remember { mutableStateOf<Int?>(null) }
        var activeTabScrollJob by remember { mutableStateOf<Job?>(null) }

        // Sync external section list / preference changes to the pager without fighting
        // in-flight user drags or tap-initiated ribbon animations.
        LaunchedEffect(sections, selectedSection, pagerState) {
            val targetIndex = resolveHomeHubSectionIndex(sections, selectedSection)
            if (
                targetIndex in tabs.indices &&
                pagerState.currentPage != targetIndex &&
                pendingTabTargetPage == null &&
                !pagerState.isScrollInProgress
            ) {
                pagerState.scrollToPage(targetIndex)
            }
        }

        // Commit selectedSection, scroll reset, and header expansion ONLY when the pager
        // settles (not mid-swipe at the 50% drag mark) to keep gestures 100% glitch-free.
        var previousPage by rememberSaveable { mutableIntStateOf(initialIndex) }
        LaunchedEffect(pagerState, sections) {
            if (sections.isEmpty()) return@LaunchedEffect
            snapshotFlow {
                Triple(pagerState.settledPage, pagerState.isScrollInProgress, pagerState.currentPage)
            }.collect { (settledPage, isScrollInProgress, _) ->
                if (isScrollInProgress && pendingTabTargetPage != null && activeTabScrollJob?.isActive != true) {
                    // User grabbed the pager manually — hand control back immediately.
                    pendingTabTargetPage = null
                }
                if (
                    shouldCommitSettledHomeHubSection(
                        settledPage = settledPage,
                        isScrollInProgress = isScrollInProgress,
                        pendingTargetPage = pendingTabTargetPage,
                        lastIndex = sections.lastIndex,
                    )
                ) {
                    if (shouldResetHomeHubScroll(previousPage, settledPage)) {
                        scrollResetToken += 1
                        headerOffsetPxState.floatValue = 0f
                    }
                    previousPage = settledPage
                    pendingTabTargetPage = null
                    sections.getOrNull(settledPage)?.let { settledSection ->
                        if (selectedSection != settledSection) {
                            selectedSection = settledSection
                        }
                    }
                }
            }
        }

        val onSectionSelected: (Int) -> Unit = remember(sections, pagerState, scope, tabRibbonSpec) {
            { index ->
                val effectiveCurrent = pendingTabTargetPage ?: pagerState.currentPage
                if (shouldSwitchHomeHubSection(effectiveCurrent, index, sections.lastIndex)) {
                    pendingTabTargetPage = index
                    activeTabScrollJob?.cancel()
                    activeTabScrollJob = scope.launch {
                        try {
                            pagerState.animateScrollToPage(
                                page = index,
                                animationSpec = tabRibbonSpec,
                            )
                        } finally {
                            // Clear even if a user drag cancelled this job while isScrollInProgress
                            // remained true; newer taps already updated pendingTabTargetPage != index.
                            if (pendingTabTargetPage == index) {
                                pendingTabTargetPage = null
                            }
                            if (activeTabScrollJob === coroutineContext[Job]) {
                                activeTabScrollJob = null
                            }
                        }
                    }
                }
            }
        }
        val displayedTabIndex = resolveHomeHubDisplayedTabIndex(
            settledPage = pagerState.settledPage,
            currentPage = pagerState.currentPage,
            pendingTargetPage = pendingTabTargetPage,
            lastIndex = sections.lastIndex,
        )
        val appHaptics = LocalAppHaptics.current
        val headerOffsetPxProvider: () -> Float = remember(headerOffsetPxState) {
            { headerOffsetPxState.floatValue }
        }
        val onHeaderHeightMeasured: (Int) -> Unit = remember(headerHeightPxState, headerOffsetPxState) {
            { measuredHeight ->
                if (measuredHeight > 0 && headerHeightPxState.intValue != measuredHeight) {
                    headerHeightPxState.intValue = measuredHeight
                    val clamped = headerOffsetPxState.floatValue.coerceIn(0f, measuredHeight.toFloat())
                    if (headerOffsetPxState.floatValue != clamped) {
                        headerOffsetPxState.floatValue = clamped
                    }
                }
            }
        }
        val onHeaderAvatarClick: () -> Unit = remember(appHaptics, photoPickerLauncher) {
            {
                appHaptics.tap()
                photoPickerLauncher.launch("image/*")
            }
        }
        val onHeaderNameClick: () -> Unit = remember(appHaptics) {
            {
                appHaptics.tap()
                showNameDialog = true
            }
        }
        val onHeaderGreetingClick: () -> Unit = remember(appHaptics) {
            {
                appHaptics.tap()
                showGreetingDialog = true
            }
        }
        val onHeaderStreakClick: () -> Unit = remember(appHaptics) {
            {
                appHaptics.tap()
                showStreakStyleDialog = true
            }
        }
        val onHeaderWinterAmuletClick: (() -> Unit)? = if (
            winterState.seasonalEnabled && winterState.act != WinterAct.OFF
        ) {
            {
                appHaptics.tap()
                val seasonYear = resolveWinterYearForSeason(winterState.effectiveDate)
                val alreadyUnsealed = uiPreferences.winterEnvelopeUnsealedYear().get() == seasonYear
                if (winterState.canUnsealEnvelope && !alreadyUnsealed) {
                    showMidnightThaw = true
                } else {
                    showWinterNengajo = true
                }
            }
        } else {
            null
        }
        val rootNavigator = LocalNavigator.currentOrThrow
        val rewindReviewYear = remember(winterState.effectiveDate) {
            resolveWinterRewindReviewYear(winterState.effectiveDate)
        }
        val rewindReadyYear by uiPreferences.winterRewindReadyYear().collectAsStateWithLifecycle()
        val rewindSeenYear by uiPreferences.winterRewindSeenYear().collectAsStateWithLifecycle()
        val cachedRewindSnapshot by WinterRewindPrebuildManager.cachedSnapshot.collectAsStateWithLifecycle()
        val showWinterRewindPill = winterState.seasonalEnabled &&
            winterState.eventPhase == WinterEventPhase.IN_SEASON &&
            rewindReadyYear == rewindReviewYear &&
            cachedRewindSnapshot?.year == rewindReviewYear &&
            cachedRewindSnapshot?.hasEnoughData == true
        val onHeaderWinterRewindClick: (() -> Unit)? = if (showWinterRewindPill) {
            {
                appHaptics.tap()
                rootNavigator.push(WinterRewindScreen())
            }
        } else {
            null
        }

        // Stack: home content (render-effect blurred while the nickname editor is open)
        // followed by the nickname editor overlay. The blur is applied directly to the
        // home layer, so everything under the editor window is genuinely blurred.
        Box(modifier = Modifier.fillMaxSize()) {
            val homeContent: @Composable () -> Unit = {
                TabbedScreenAurora(
                    titleRes = null,
                    tabs = tabs,
                    state = pagerState,
                    mangaSearchQuery = mangaSearchQuery,
                    onChangeMangaSearchQuery = { mangaSearchQuery = it },
                    animeSearchQuery = when (sections.getOrNull(displayedTabIndex)) {
                        HomeHubSection.Novel -> novelSearchQuery
                        else -> animeSearchQuery
                    },
                    onChangeAnimeSearchQuery = {
                        when (sections.getOrNull(displayedTabIndex)) {
                            HomeHubSection.Novel -> novelSearchQuery = it
                            else -> animeSearchQuery = it
                        }
                    },
                    isMangaTab = { index -> sections.getOrNull(index) == HomeHubSection.Manga },
                    showCompactHeader = true,
                    showTabs = false,
                    applyStatusBarsPadding = false,
                    instantTabSwitching = false,
                    beyondViewportPageCount = beyondViewportPageCount,
                    backgroundOverlay = {
                        eu.kanade.presentation.easteregg.crystal.CrystalSilkBackdrop(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(340.dp)
                                .align(Alignment.TopCenter),
                            openCanvas = true,
                        )
                    },
                    extraHeaderContent = {
                        val winterRingRes = if (
                            winterState.relicRingEnabled &&
                            winterState.isRingOwned
                        ) {
                            val uiPrefs = remember {
                                runCatching {
                                    uy.kohesive.injekt.Injekt.get<eu.kanade.domain.ui.UiPreferences>()
                                }.getOrNull()
                            }
                            val triptychUnlocked =
                                uiPrefs?.winterTriptychRingUnlocked()?.collectAsStateWithLifecycle()?.value ?: false
                            val triptychEquipped =
                                uiPrefs?.winterTriptychRingEquipped()?.collectAsStateWithLifecycle()?.value ?: false
                            if (triptychUnlocked && triptychEquipped) {
                                com.tadami.aurora.R.drawable.winter_ring_triptych_aurora
                            } else {
                                val activeEdition = rememberActiveWinterEdition()
                                remember(activeEdition) { winterEditionMeta(activeEdition).ringDrawableRes }
                            }
                        } else {
                            null
                        }
                        HomeHubPinnedHeader(
                            headerOffsetPxProvider = headerOffsetPxProvider,
                            onHeightMeasured = onHeaderHeightMeasured,
                            greeting = headerGreeting,
                            userName = headerDisplayUserName,
                            userAvatar = headerUserAvatar,
                            avatarFrameStyleKey = avatarFrameStyleKey,
                            homeBadgeStyleKey = homeBadgeStyleKey,
                            profileTitleKey = profileTitleKey,
                            nicknameStyle = nicknameStyle,
                            greetingStyle = greetingStyle,
                            showGreeting = showHomeGreeting && headerGreetingReady,
                            showNameEditHint = showNameEditHint,
                            currentStreak = currentStreak,
                            showStreak = showHomeStreak,
                            streakStyle = homeStreakCounterStyle,
                            greetingAlignRight = homeHeaderGreetingAlignRight,
                            nicknameAlignRight = homeHeaderNicknameAlignRight,
                            homeHeaderLayout = homeHeaderLayout,
                            tabs = tabs,
                            selectedIndex = displayedTabIndex,
                            onTabSelected = onSectionSelected,
                            onAvatarClick = onHeaderAvatarClick,
                            onNameClick = onHeaderNameClick,
                            onGreetingClick = onHeaderGreetingClick,
                            onStreakClick = onHeaderStreakClick,
                            onWinterAmuletClick = onHeaderWinterAmuletClick,
                            winterAvatarRelicColor = if (
                                winterState.relicRingEnabled && winterState.isRingOwned
                            ) {
                                winterRelicRingColor(winterState.thermalProfile)
                            } else {
                                null
                            },
                            winterRingDrawableRes = winterRingRes,
                            winterRewindYear = if (showWinterRewindPill) rewindReviewYear else null,
                            winterRewindUnseen = rewindSeenYear != rewindReviewYear,
                            onWinterRewindClick = onHeaderWinterRewindClick,
                        )
                    },
                )
            }
            homeContent()

            // Studio editors (nickname + greeting): installed into the Home overlay host,
            // which is rendered OUTSIDE the tabs' hazeSource so haze blur can target only
            // the content under the frosted panel.
            val homeOverlayHost = LocalHomeOverlayHost.current
            val homeHazeState = LocalHomeHazeState.current
            val headerGreetingText = stringResource(headerGreeting)
            val studioOverlay: @Composable () -> Unit = {
                if (showNameDialog) {
                    val currentName = headerUserName.ifBlank { resolveHomeHubDefaultNickname(profileSection) }
                    NameDialog(
                        hazeState = if (homeOverlayHost != null) homeHazeState else null,
                        currentName = currentName,
                        currentStyle = nicknameStyle,
                        onDismiss = { showNameDialog = false },
                        onConfirm = { newName, newStyle ->
                            if (newName != currentName) {
                                profileScreenModel.updateUserName(newName)
                            }
                            userProfilePreferences.nicknameFont().set(newStyle.font.key)
                            userProfilePreferences.nicknameFontSize().set(newStyle.fontSize.coerceIn(14, 36))
                            userProfilePreferences.nicknameColor().set(newStyle.color.key)
                            userProfilePreferences.nicknameCustomColorHex().set(newStyle.customColorHex)
                            userProfilePreferences.nicknameOutline().set(newStyle.outline)
                            userProfilePreferences.nicknameOutlineWidth().set(newStyle.outlineWidth.coerceIn(1, 8))
                            userProfilePreferences.nicknameGlow().set(newStyle.glow)
                            userProfilePreferences.nicknameEffect().set(newStyle.effect.key)
                            showNameDialog = false
                        },
                    )
                }
                if (showGreetingDialog) {
                    GreetingStyleDialog(
                        hazeState = if (homeOverlayHost != null) homeHazeState else null,
                        currentGreeting = headerGreetingText,
                        currentStyle = greetingStyle,
                        onDismiss = { showGreetingDialog = false },
                        onConfirm = { newStyle ->
                            userProfilePreferences.greetingFont().set(newStyle.font.key)
                            userProfilePreferences.greetingColor().set(newStyle.color.key)
                            userProfilePreferences.greetingCustomColorHex().set(newStyle.customColorHex)
                            userProfilePreferences.greetingFontSize().set(newStyle.fontSize.coerceIn(10, 26))
                            userProfilePreferences.greetingAlpha().set(newStyle.alpha.coerceIn(10, 100))
                            userProfilePreferences.greetingDecoration().set(newStyle.decoration.key)
                            userProfilePreferences.greetingItalic().set(newStyle.italic)
                            showGreetingDialog = false
                        },
                    )
                }
                val winterBridgeAlpha by androidx.compose.animation.core.animateFloatAsState(
                    targetValue = if (showMidnightThaw || showWinterNengajo) 1f else 0f,
                    animationSpec = androidx.compose.animation.core.tween(durationMillis = 320),
                    label = "winterTransitionVeil",
                )
                if (winterBridgeAlpha > 0.01f) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer { alpha = winterBridgeAlpha }
                            .background(Color(0xFF060810)),
                    )
                }
                WinterMidnightOverlay(
                    visible = showMidnightThaw,
                    onFinished = {
                        showMidnightThaw = false
                        showWinterNengajo = true
                    },
                )
            }
            val currentStudioOverlay by rememberUpdatedState(studioOverlay)
            if (homeOverlayHost != null) {
                DisposableEffect(homeOverlayHost) {
                    homeOverlayHost.value = { currentStudioOverlay() }
                    onDispose { homeOverlayHost.value = null }
                }
            } else {
                // Fallback: render inline (no backdrop blur, dim scrim only).
                studioOverlay()
            }
        }

        WinterNengajoDialogHost(
            visible = showWinterNengajo,
            onDismiss = { showWinterNengajo = false },
        )
    }
}

internal fun mapNovelHomeHubCoverData(coverData: tachiyomi.domain.entries.novel.model.NovelCover): Any? {
    return coverData
}

internal fun resolveHomeHubHeaderTintAlpha(isDarkTheme: Boolean): Float {
    return 0f
}

internal fun resolveHomeHubHeaderTintSecondaryAlpha(primaryAlpha: Float): Float {
    return (primaryAlpha * 0.5f).coerceIn(0f, 1f)
}

internal fun homeHubRimLightAlphaStops(): List<Pair<Float, Float>> {
    return listOf(
        0.00f to 0.15f,
        0.28f to 0.05f,
        0.62f to 0.00f,
        1.00f to 0.00f,
    )
}

internal fun homeHubRimLightBrush(colors: AuroraColors): Brush {
    val stops = homeHubRimLightAlphaStops()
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

private fun parseNicknameHexColor(rawHex: String): Color? {
    val normalized = rawHex.trim()
    if (normalized.isEmpty()) return null
    val argbInt = runCatching {
        val prefixed = if (normalized.startsWith("#")) normalized else "#$normalized"
        AndroidColor.parseColor(prefixed)
    }.getOrNull() ?: return null
    return Color(argbInt)
}

internal fun resolveNicknameColor(
    preset: NicknameColorPreset,
    customHex: String,
    colors: AuroraColors,
): Color {
    return when (preset) {
        NicknameColorPreset.Theme -> colors.textPrimary
        NicknameColorPreset.Accent -> colors.accent
        NicknameColorPreset.Gold -> colors.achievementGold
        NicknameColorPreset.Cyan -> Color(0xFF66D9EF)
        NicknameColorPreset.Pink -> Color(0xFFFF7BC0)
        NicknameColorPreset.Custom -> parseNicknameHexColor(customHex) ?: colors.textPrimary
    }
}

private fun applyNicknameEffect(text: String, effect: NicknameEffectPreset): String {
    return when (effect) {
        NicknameEffectPreset.None -> text
        NicknameEffectPreset.Sparkle -> "✦ $text ✦"
        NicknameEffectPreset.Hearts -> "♡ $text ♡"
        NicknameEffectPreset.Stars -> "★ $text ★"
        NicknameEffectPreset.Flowers -> "✿ $text ✿"
        NicknameEffectPreset.Kawaii -> "(≧◡≦) $text"
        NicknameEffectPreset.Cat -> "ฅ^•ﻌ•^ฅ $text"
        NicknameEffectPreset.Moon -> "☾ $text ☽"
        NicknameEffectPreset.Cloud -> "☁ $text ☁"
        NicknameEffectPreset.Ribbon -> "୨୧ $text ୨୧"
        NicknameEffectPreset.Sakura -> "❀ $text ❀"
        NicknameEffectPreset.AuroraCrown -> text
        NicknameEffectPreset.GlitchRune -> text
        NicknameEffectPreset.GlitchRuneRed -> text
        NicknameEffectPreset.Cipher -> text
        NicknameEffectPreset.TrinityPrism -> text
        NicknameEffectPreset.ShadowCrown -> text
        NicknameEffectPreset.RankSigils -> text
    }
}

@Composable
private fun NicknameFontPreset.label(): String {
    return when (this) {
        NicknameFontPreset.Default -> stringResource(AYMR.strings.aurora_nickname_font_default)
        NicknameFontPreset.Montserrat -> stringResource(AYMR.strings.aurora_nickname_font_montserrat)
        NicknameFontPreset.Lora -> stringResource(AYMR.strings.aurora_nickname_font_lora)
        NicknameFontPreset.Nunito -> stringResource(AYMR.strings.aurora_nickname_font_nunito)
        NicknameFontPreset.PtSerif -> stringResource(AYMR.strings.aurora_nickname_font_pt_serif)
    }
}

@Composable
private fun NicknameColorPreset.label(): String {
    return when (this) {
        NicknameColorPreset.Theme -> stringResource(AYMR.strings.aurora_nickname_color_theme)
        NicknameColorPreset.Accent -> stringResource(AYMR.strings.aurora_nickname_color_accent)
        NicknameColorPreset.Gold -> stringResource(AYMR.strings.aurora_nickname_color_gold)
        NicknameColorPreset.Cyan -> stringResource(AYMR.strings.aurora_nickname_color_cyan)
        NicknameColorPreset.Pink -> stringResource(AYMR.strings.aurora_nickname_color_pink)
        NicknameColorPreset.Custom -> stringResource(AYMR.strings.aurora_nickname_color_custom)
    }
}

@Composable
private fun NicknameEffectPreset.label(): String {
    return when (this) {
        NicknameEffectPreset.None -> stringResource(AYMR.strings.aurora_nickname_effect_none)
        NicknameEffectPreset.Sparkle -> stringResource(AYMR.strings.aurora_nickname_effect_sparkle)
        NicknameEffectPreset.Hearts -> stringResource(AYMR.strings.aurora_nickname_effect_hearts)
        NicknameEffectPreset.Stars -> stringResource(AYMR.strings.aurora_nickname_effect_stars)
        NicknameEffectPreset.Flowers -> stringResource(AYMR.strings.aurora_nickname_effect_flowers)
        NicknameEffectPreset.Kawaii -> stringResource(AYMR.strings.aurora_nickname_effect_kawaii)
        NicknameEffectPreset.Cat -> stringResource(AYMR.strings.aurora_nickname_effect_cat)
        NicknameEffectPreset.Moon -> stringResource(AYMR.strings.aurora_nickname_effect_moon)
        NicknameEffectPreset.Cloud -> stringResource(AYMR.strings.aurora_nickname_effect_cloud)
        NicknameEffectPreset.Ribbon -> stringResource(AYMR.strings.aurora_nickname_effect_ribbon)
        NicknameEffectPreset.Sakura -> stringResource(AYMR.strings.aurora_nickname_effect_sakura)
        NicknameEffectPreset.AuroraCrown -> stringResource(AYMR.strings.aurora_nickname_effect_aurora_crown)
        NicknameEffectPreset.GlitchRune -> stringResource(AYMR.strings.aurora_nickname_effect_glitch_rune)
        NicknameEffectPreset.GlitchRuneRed -> stringResource(AYMR.strings.aurora_nickname_effect_glitch_rune_red)
        NicknameEffectPreset.Cipher -> stringResource(AYMR.strings.aurora_nickname_effect_cipher)
        NicknameEffectPreset.TrinityPrism -> stringResource(AYMR.strings.aurora_nickname_effect_trinity_prism)
        NicknameEffectPreset.ShadowCrown -> stringResource(AYMR.strings.aurora_nickname_effect_shadow_crown)
        NicknameEffectPreset.RankSigils -> stringResource(AYMR.strings.aurora_nickname_effect_rank_sigils)
    }
}

private fun nicknameEffectPickerPresets(): List<NicknameEffectPreset> {
    return listOf(
        NicknameEffectPreset.None,
        NicknameEffectPreset.Sparkle,
        NicknameEffectPreset.Hearts,
        NicknameEffectPreset.Stars,
        NicknameEffectPreset.Flowers,
        NicknameEffectPreset.Kawaii,
        NicknameEffectPreset.Cat,
        NicknameEffectPreset.Moon,
        NicknameEffectPreset.Cloud,
        NicknameEffectPreset.Ribbon,
        NicknameEffectPreset.Sakura,
        NicknameEffectPreset.AuroraCrown,
        NicknameEffectPreset.GlitchRune,
        NicknameEffectPreset.GlitchRuneRed,
        NicknameEffectPreset.Cipher,
        NicknameEffectPreset.TrinityPrism,
        NicknameEffectPreset.ShadowCrown,
        NicknameEffectPreset.RankSigils,
    )
}

@Composable
private fun GreetingDecorationPreset.label(): String {
    return when (this) {
        GreetingDecorationPreset.Auto -> stringResource(AYMR.strings.aurora_greeting_decoration_auto)
        GreetingDecorationPreset.None -> stringResource(AYMR.strings.aurora_greeting_decoration_none)
        GreetingDecorationPreset.Sparkle -> stringResource(AYMR.strings.aurora_greeting_decoration_sparkle)
        GreetingDecorationPreset.Hearts -> stringResource(AYMR.strings.aurora_greeting_decoration_hearts)
        GreetingDecorationPreset.Stars -> stringResource(AYMR.strings.aurora_greeting_decoration_stars)
        GreetingDecorationPreset.Flowers -> stringResource(AYMR.strings.aurora_greeting_decoration_flowers)
    }
}

@Composable
internal fun StyledNicknameText(
    text: String,
    nicknameStyle: NicknameStyle,
    modifier: Modifier = Modifier,
    badgeStyleKey: String = "none",
) {
    NicknameBadgeDecorator(
        badgeStyleKey = badgeStyleKey,
        modifier = modifier,
    ) {
        if (nicknameStyle.effect.isTreasury()) {
            AnimatedNicknameOverlay(
                text = text,
                nicknameStyle = nicknameStyle,
            )
        } else {
            val colors = AuroraTheme.colors
            val displayText = applyNicknameEffect(text, nicknameStyle.effect)
            val textColor = resolveNicknameColor(nicknameStyle.color, nicknameStyle.customColorHex, colors)
            val outlineColor = if (textColor.luminance() > 0.5f) {
                Color.Black.copy(alpha = 0.85f)
            } else {
                Color.White.copy(alpha = 0.8f)
            }
            val outlineOffset = nicknameStyle.outlineWidth.coerceIn(1, 8).dp
            val fontFamily = nicknameStyle.font.fontRes?.let { FontFamily(Font(it)) }
            val baseStyle = MaterialTheme.typography.headlineSmall.copy(
                fontFamily = fontFamily,
                fontWeight = FontWeight.Black,
                fontSize = nicknameStyle.fontSize.coerceIn(14, 36).sp,
                lineHeight = (nicknameStyle.fontSize.coerceIn(14, 36) + 2).sp,
            )
            val shadow = if (nicknameStyle.glow) {
                Shadow(
                    color = if (colors.isDark) {
                        textColor.copy(alpha = 0.85f)
                    } else {
                        if (textColor.luminance() > 0.6f) {
                            colors.accent.copy(alpha = 0.45f)
                        } else {
                            textColor.copy(alpha = 0.55f)
                        }
                    },
                    blurRadius = if (colors.isDark) 20f else 12f,
                )
            } else {
                null
            }

            Box {
                if (nicknameStyle.outline) {
                    listOf(
                        -outlineOffset to 0.dp,
                        outlineOffset to 0.dp,
                        0.dp to -outlineOffset,
                        0.dp to outlineOffset,
                        -outlineOffset to -outlineOffset,
                        -outlineOffset to outlineOffset,
                        outlineOffset to -outlineOffset,
                        outlineOffset to outlineOffset,
                    ).forEach { (x, y) ->
                        Text(
                            text = displayText,
                            modifier = Modifier.offset(x = x, y = y),
                            style = baseStyle.copy(color = outlineColor),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                val textStyle = if (badgeStyleKey == "crown") {
                    baseStyle.copy(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color(0xFFFFEFA7), // Bright golden sheen
                                Color(0xFFD4AF37), // Metallic gold
                                Color(0xFF8A640F), // Bronze-gold shadow
                            ),
                        ),
                        shadow = shadow,
                    )
                } else {
                    baseStyle.copy(
                        color = textColor,
                        shadow = shadow,
                    )
                }
                Text(
                    text = displayText,
                    style = textStyle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
internal fun NameStyleChip(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = AuroraTheme.colors
    val appHaptics = LocalAppHaptics.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(
                if (selected) colors.accent.copy(alpha = 0.2f) else colors.glass,
                RoundedCornerShape(999.dp),
            )
            .border(
                width = 1.dp,
                color = if (selected) colors.accent.copy(alpha = 0.5f) else colors.divider,
                shape = RoundedCornerShape(999.dp),
            )
            .clickable {
                appHaptics.tap()
                onClick()
            }
            .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        Text(
            text = title,
            color = if (selected) colors.accent else colors.textSecondary,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
        )
    }
}

/**
 * Neutral studio preview stage for nickname / greeting editors.
 * Soft glass fill + thin rim — no blue cast, so text/color effects read true.
 */
@Composable
internal fun StudioPreviewStage(
    shape: RoundedCornerShape,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val colors = AuroraTheme.colors
    val fill = when {
        colors.isEInk -> colors.surface
        colors.isDark -> Color.White.copy(alpha = 0.06f)
        else -> Color.Black.copy(alpha = 0.04f)
    }
    val rim = if (colors.isDark) {
        Color.White.copy(alpha = 0.10f)
    } else {
        Color.Black.copy(alpha = 0.08f)
    }
    Box(
        modifier = modifier
            .clip(shape)
            .background(fill)
            .border(1.dp, rim, shape)
            .padding(horizontal = 16.dp, vertical = 20.dp),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

/**
 * Nickname studio editor as an **in-composition** overlay (not a separate Dialog window),
 * hosted in the Home overlay slot outside the tabs' hazeSource so [hazeState] can blur
 * just the backdrop of the frosted glass card — not the whole screen.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NameDialog(
    hazeState: HazeState?,
    currentName: String,
    currentStyle: NicknameStyle,
    onDismiss: () -> Unit,
    onConfirm: (String, NicknameStyle) -> Unit,
) {
    var text by remember(currentName) { mutableStateOf(currentName) }
    var selectedFont by remember(currentStyle) { mutableStateOf(currentStyle.font) }
    var fontSize by remember(currentStyle) { mutableIntStateOf(currentStyle.fontSize.coerceIn(14, 36)) }
    var selectedColor by remember(currentStyle) { mutableStateOf(currentStyle.color) }
    var customColorHex by remember(currentStyle) {
        mutableStateOf(currentStyle.customColorHex.ifBlank { "#" })
    }
    var outlineEnabled by remember(currentStyle) { mutableStateOf(currentStyle.outline) }
    var outlineWidth by remember(currentStyle) { mutableIntStateOf(currentStyle.outlineWidth.coerceIn(1, 8)) }
    var glowEnabled by remember(currentStyle) { mutableStateOf(currentStyle.glow) }
    var selectedEffect by remember(currentStyle) { mutableStateOf(currentStyle.effect) }
    var isFontDropdownOpen by remember { mutableStateOf(false) }

    val unlockableManager = remember { Injekt.get<UnlockableManager>() }
    val unlockedUnlockables by remember(unlockableManager) { unlockableManager.observeUnlockedUnlockables() }
        .collectAsStateWithLifecycle(initialValue = unlockableManager.getUnlockedUnlockables())
    val appHaptics = LocalAppHaptics.current
    val colors = AuroraTheme.colors
    val cardShape = RoundedCornerShape(28.dp)
    val previewShape = RoundedCornerShape(18.dp)

    val previewStyle = NicknameStyle(
        font = selectedFont,
        fontSize = fontSize.coerceIn(14, 36),
        color = selectedColor,
        outline = outlineEnabled,
        outlineWidth = outlineWidth,
        glow = glowEnabled,
        effect = selectedEffect,
        customColorHex = customColorHex,
    )

    fun confirm() {
        appHaptics.tap()
        val normalizedCustomColor = customColorHex.trim().let { raw ->
            if (raw.startsWith("#")) raw else "#$raw"
        }.uppercase()
        val safeCustomColor = normalizedCustomColor.takeIf {
            parseNicknameHexColor(it) != null
        } ?: currentStyle.customColorHex
        onConfirm(
            text.trim().ifEmpty { currentName },
            previewStyle.copy(customColorHex = safeCustomColor),
        )
    }

    BackHandler(onBack = onDismiss)

    // Backdrop blur is applied ONLY under this panel via haze blur: the overlay is
    // hosted outside the home hazeSource, so haze capture works, and the rest of the
    // screen stays sharp (dimmed by the scrim, never blurred).
    val hasBackdropBlur = hazeState != null && !colors.isEInk
    val cardFrostBase = when {
        hasBackdropBlur && colors.isDark ->
            Color.White.copy(alpha = 0.06f).compositeOver(colors.background.copy(alpha = 0.40f))
        hasBackdropBlur -> Color.White.copy(alpha = 0.55f)
        colors.isDark ->
            Color.White.copy(alpha = 0.10f).compositeOver(colors.background.copy(alpha = 0.90f))
        else -> Color.White.copy(alpha = 0.92f)
    }
    val fieldFill = if (colors.isDark) {
        Color.White.copy(alpha = 0.07f)
    } else {
        Color.Black.copy(alpha = 0.04f)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(20f),
        contentAlignment = Alignment.Center,
    ) {
        // Dim scrim — the screen outside the panel stays sharp, only dimmed.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Color.Black.copy(
                        alpha = when {
                            colors.isEInk -> 0.55f
                            colors.isDark -> 0.45f
                            else -> 0.30f
                        },
                    ),
                )
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                ),
        )

        Column(
            modifier = Modifier
                .padding(horizontal = 18.dp, vertical = 24.dp)
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .heightIn(max = 680.dp)
                .shadow(
                    elevation = 18.dp,
                    shape = cardShape,
                    ambientColor = Color.Black.copy(alpha = 0.40f),
                    spotColor = Color.Black.copy(alpha = 0.28f),
                )
                .clip(cardShape)
                .then(
                    if (hazeState != null && hasBackdropBlur) {
                        Modifier.hazeBlur(
                            input = HazeInput.Sources(hazeState),
                            style = HazeBlurStyle {
                                backgroundColor(colors.background)
                                colorEffects(listOf(HazeColorEffect.tint(colors.surface.copy(alpha = 0.55f))))
                                blurRadius(24.dp)
                                noiseFactor(0.12f)
                            },
                        )
                    } else {
                        Modifier
                    },
                )
                .background(cardFrostBase)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}, // absorb scrim dismiss
                )
                .padding(horizontal = 18.dp, vertical = 18.dp),
        ) {
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = stringResource(AYMR.strings.aurora_change_nickname),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textPrimary,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = stringResource(AYMR.strings.aurora_nickname_preview),
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.textSecondary,
                    modifier = Modifier.padding(top = 4.dp, bottom = 12.dp),
                )

                // Neutral preview stage — no tinted blue panel so nickname color stays true.
                StudioPreviewStage(
                    shape = previewShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 108.dp),
                ) {
                    StyledNicknameText(
                        text = text.trim().ifEmpty { currentName },
                        nicknameStyle = previewStyle,
                    )
                }

                Spacer(Modifier.height(14.dp))

                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(AYMR.strings.aurora_nickname_field_label)) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = colors.accent.copy(alpha = 0.45f),
                        unfocusedBorderColor = Color.Transparent,
                        focusedLabelColor = colors.accent,
                        unfocusedLabelColor = colors.textSecondary,
                        cursorColor = colors.accent,
                        focusedTextColor = colors.textPrimary,
                        unfocusedTextColor = colors.textPrimary,
                        focusedContainerColor = fieldFill,
                        unfocusedContainerColor = fieldFill,
                    ),
                    shape = RoundedCornerShape(14.dp),
                )

                Spacer(Modifier.height(14.dp))

                // Font dropdown + size steppers
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = stringResource(AYMR.strings.aurora_nickname_font),
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.textSecondary,
                    )
                    Box(modifier = Modifier.weight(1f)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(999.dp))
                                .background(
                                    if (colors.isDark) {
                                        Color.White.copy(alpha = 0.10f)
                                    } else {
                                        Color.Black.copy(alpha = 0.05f)
                                    },
                                )
                                .clickable {
                                    appHaptics.tap()
                                    isFontDropdownOpen = true
                                }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = selectedFont.label(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textPrimary,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Icon(
                                imageVector = Icons.Filled.KeyboardArrowDown,
                                contentDescription = null,
                                tint = colors.textSecondary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        DropdownMenu(
                            expanded = isFontDropdownOpen,
                            onDismissRequest = { isFontDropdownOpen = false },
                        ) {
                            NicknameFontPreset.entries.forEach { preset ->
                                DropdownMenuItem(
                                    text = { Text(preset.label()) },
                                    onClick = {
                                        appHaptics.tap()
                                        selectedFont = preset
                                        isFontDropdownOpen = false
                                    },
                                )
                            }
                        }
                    }
                    NicknameSizeStepper(
                        value = fontSize,
                        onDecrement = {
                            appHaptics.tap()
                            fontSize = (fontSize - 1).coerceIn(14, 36)
                        },
                        onIncrement = {
                            appHaptics.tap()
                            fontSize = (fontSize + 1).coerceIn(14, 36)
                        },
                    )
                }

                Spacer(Modifier.height(16.dp))

                // Color swatches (no text-chip overflow)
                Text(
                    text = stringResource(AYMR.strings.aurora_nickname_color),
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.textSecondary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    NicknameColorPreset.entries.forEach { preset ->
                        NicknameColorSwatch(
                            preset = preset,
                            selected = selectedColor == preset,
                            customHex = customColorHex,
                            onClick = {
                                appHaptics.tap()
                                selectedColor = preset
                            },
                        )
                    }
                }

                if (selectedColor == NicknameColorPreset.Custom) {
                    val customColorValid = parseNicknameHexColor(customColorHex) != null
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = customColorHex,
                        onValueChange = { value ->
                            val compact = value.replace(" ", "")
                            customColorHex = when {
                                compact.isEmpty() -> "#"
                                compact.startsWith("#") -> compact
                                else -> "#$compact"
                            }
                        },
                        singleLine = true,
                        label = { Text(stringResource(AYMR.strings.aurora_nickname_custom_color)) },
                        supportingText = {
                            Text(stringResource(AYMR.strings.aurora_nickname_custom_color_hint))
                        },
                        isError = !customColorValid,
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = colors.accent.copy(alpha = 0.45f),
                            unfocusedBorderColor = Color.Transparent,
                            focusedLabelColor = colors.accent,
                            unfocusedLabelColor = colors.textSecondary,
                            cursorColor = colors.accent,
                            focusedTextColor = colors.textPrimary,
                            unfocusedTextColor = colors.textPrimary,
                            focusedContainerColor = fieldFill,
                            unfocusedContainerColor = fieldFill,
                            errorContainerColor = fieldFill,
                            errorBorderColor = colors.error,
                        ),
                        shape = RoundedCornerShape(14.dp),
                    )
                }

                Spacer(Modifier.height(14.dp))

                // Flat toggle rows — no solid dark container.
                NicknameToggleRow(
                    label = stringResource(AYMR.strings.aurora_nickname_outline),
                    checked = outlineEnabled,
                    onCheckedChange = {
                        appHaptics.tap()
                        outlineEnabled = it
                    },
                )
                if (outlineEnabled) {
                    Text(
                        text = stringResource(
                            AYMR.strings.aurora_nickname_outline_thickness,
                            outlineWidth.toString(),
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 2.dp),
                    )
                    Slider(
                        value = outlineWidth.toFloat(),
                        onValueChange = { outlineWidth = it.roundToInt().coerceIn(1, 8) },
                        valueRange = 1f..8f,
                        steps = 6,
                    )
                }
                NicknameToggleRow(
                    label = stringResource(AYMR.strings.aurora_nickname_glow),
                    checked = glowEnabled,
                    onCheckedChange = {
                        appHaptics.tap()
                        glowEnabled = it
                    },
                )

                Spacer(Modifier.height(10.dp))

                // Effect picker: inline chips instead of a popup menu (the popup
                // could open clipped / overflow the card). Treasury effects show up
                // only after they are actually unlocked.
                Text(
                    text = stringResource(AYMR.strings.aurora_nickname_effect),
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.textSecondary,
                )
                Spacer(Modifier.height(8.dp))
                val availableEffects = remember(unlockedUnlockables, selectedEffect) {
                    nicknameEffectPickerPresets().filter { preset ->
                        !preset.isTreasury() ||
                            preset == selectedEffect ||
                            "profile_nickname_effect_${preset.key}" in unlockedUnlockables
                    }
                }
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    availableEffects.forEach { preset ->
                        val chipSelected = selectedEffect == preset
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(
                                    when {
                                        chipSelected -> colors.accent.copy(alpha = 0.22f)
                                        colors.isDark -> Color.White.copy(alpha = 0.08f)
                                        else -> Color.Black.copy(alpha = 0.05f)
                                    },
                                )
                                .clickable {
                                    appHaptics.tap()
                                    selectedEffect = preset
                                }
                                .padding(horizontal = 12.dp, vertical = 7.dp),
                        ) {
                            Text(
                                text = preset.label(),
                                style = MaterialTheme.typography.labelMedium,
                                color = if (chipSelected) colors.accent else colors.textPrimary,
                                maxLines = 1,
                            )
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))
            }

            // Sticky actions
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(999.dp))
                        .background(
                            if (colors.isDark) {
                                Color.White.copy(alpha = 0.08f)
                            } else {
                                Color.Black.copy(alpha = 0.05f)
                            },
                        )
                        .clickable {
                            appHaptics.tap()
                            onDismiss()
                        }
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(AYMR.strings.aurora_nickname_cancel),
                        color = colors.textSecondary,
                        fontWeight = FontWeight.SemiBold,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
                val applyInteraction = remember { MutableInteractionSource() }
                AuroraGlassCtaSurface(
                    mode = AuroraHeroCtaMode.Aurora,
                    onClick = ::confirm,
                    shape = RoundedCornerShape(999.dp),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                    interactionSource = applyInteraction,
                    modifier = Modifier.fillMaxWidth(),
                ) { contentColor ->
                    Text(
                        text = stringResource(AYMR.strings.aurora_nickname_apply),
                        color = contentColor,
                        fontWeight = FontWeight.SemiBold,
                        style = MaterialTheme.typography.labelLarge,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

@Composable
private fun NicknameToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val colors = AuroraTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textPrimary,
            modifier = Modifier.weight(1f),
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
        )
    }
}

@Composable
private fun NicknameSizeStepper(
    value: Int,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
) {
    val colors = AuroraTheme.colors
    val shape = RoundedCornerShape(999.dp)
    Row(
        modifier = Modifier
            .clip(shape)
            .background(
                if (colors.isDark) {
                    Color.White.copy(alpha = 0.10f)
                } else {
                    Color.Black.copy(alpha = 0.05f)
                },
            )
            .padding(horizontal = 4.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Filled.Remove,
            contentDescription = null,
            tint = colors.textSecondary,
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .clickable(onClick = onDecrement)
                .padding(4.dp),
        )
        Text(
            text = value.toString(),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = colors.textPrimary,
            modifier = Modifier.padding(horizontal = 6.dp),
        )
        Icon(
            imageVector = Icons.Filled.Add,
            contentDescription = null,
            tint = colors.accent,
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .clickable(onClick = onIncrement)
                .padding(4.dp),
        )
    }
}

@Composable
private fun NicknameColorSwatch(
    preset: NicknameColorPreset,
    selected: Boolean,
    customHex: String,
    onClick: () -> Unit,
) {
    val colors = AuroraTheme.colors
    val parsedCustom = parseNicknameHexColor(customHex)
    val useRainbow = preset == NicknameColorPreset.Custom && parsedCustom == null
    val solidColor = when (preset) {
        NicknameColorPreset.Theme -> colors.textPrimary
        NicknameColorPreset.Accent -> colors.accent
        NicknameColorPreset.Gold -> colors.achievementGold
        NicknameColorPreset.Cyan -> Color(0xFF66D9EF)
        NicknameColorPreset.Pink -> Color(0xFFFF7BC0)
        NicknameColorPreset.Custom -> parsedCustom ?: colors.textPrimary
    }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(48.dp)
            .clickable(onClick = onClick),
    ) {
        val haloColor = if (useRainbow) colors.accent else solidColor
        Box(
            modifier = Modifier.size(36.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) {
                // Soft halo instead of a selection stroke.
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    haloColor.copy(alpha = 0.45f),
                                    Color.Transparent,
                                ),
                            ),
                            CircleShape,
                        ),
                )
            }
            Box(
                modifier = Modifier
                    .size(if (selected) 28.dp else 24.dp)
                    .clip(CircleShape)
                    .then(
                        if (useRainbow) {
                            Modifier.background(
                                Brush.sweepGradient(
                                    listOf(
                                        Color(0xFFFF6B6B),
                                        Color(0xFFFFE66D),
                                        Color(0xFF4ECDC4),
                                        Color(0xFF5B8CFF),
                                        Color(0xFFFF6B6B),
                                    ),
                                ),
                            )
                        } else {
                            Modifier.background(solidColor)
                        },
                    ),
            )
        }
        Text(
            text = preset.label(),
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) colors.accent else colors.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GreetingStyleDialog(
    hazeState: HazeState?,
    currentGreeting: String,
    currentStyle: GreetingStyle,
    onDismiss: () -> Unit,
    onConfirm: (GreetingStyle) -> Unit,
) {
    var selectedFont by remember(currentStyle) { mutableStateOf(currentStyle.font) }
    var selectedColor by remember(currentStyle) { mutableStateOf(currentStyle.color) }
    var customColorHex by remember(currentStyle) {
        mutableStateOf(currentStyle.customColorHex.ifBlank { "#" })
    }
    var selectedDecoration by remember(currentStyle) { mutableStateOf(currentStyle.decoration) }
    var italicEnabled by remember(currentStyle) { mutableStateOf(currentStyle.italic) }
    var fontSize by remember(currentStyle) { mutableIntStateOf(currentStyle.fontSize.coerceIn(10, 26)) }
    var alpha by remember(currentStyle) { mutableIntStateOf(currentStyle.alpha.coerceIn(10, 100)) }
    val appHaptics = LocalAppHaptics.current
    val colors = AuroraTheme.colors
    val cardShape = RoundedCornerShape(28.dp)
    val previewShape = RoundedCornerShape(18.dp)

    val previewStyle = GreetingStyle(
        font = selectedFont,
        color = selectedColor,
        customColorHex = customColorHex,
        fontSize = fontSize.coerceIn(10, 26),
        alpha = alpha.coerceIn(10, 100),
        decoration = selectedDecoration,
        italic = italicEnabled,
    )

    fun confirm() {
        appHaptics.tap()
        val normalizedCustomColor = customColorHex.trim().let { raw ->
            if (raw.startsWith("#")) raw else "#$raw"
        }.uppercase()
        val safeCustomColor = normalizedCustomColor.takeIf {
            parseNicknameHexColor(it) != null
        } ?: currentStyle.customColorHex
        onConfirm(
            previewStyle.copy(
                customColorHex = safeCustomColor,
                fontSize = previewStyle.fontSize.coerceIn(10, 26),
            ),
        )
    }

    BackHandler(onBack = onDismiss)

    val hasBackdropBlur = hazeState != null && !colors.isEInk
    val cardFrostBase = when {
        hasBackdropBlur && colors.isDark ->
            Color.White.copy(alpha = 0.06f).compositeOver(colors.background.copy(alpha = 0.40f))
        hasBackdropBlur -> Color.White.copy(alpha = 0.55f)
        colors.isDark ->
            Color.White.copy(alpha = 0.10f).compositeOver(colors.background.copy(alpha = 0.90f))
        else -> Color.White.copy(alpha = 0.92f)
    }
    val fieldFill = if (colors.isDark) {
        Color.White.copy(alpha = 0.07f)
    } else {
        Color.Black.copy(alpha = 0.04f)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(20f),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Color.Black.copy(
                        alpha = when {
                            colors.isEInk -> 0.55f
                            colors.isDark -> 0.45f
                            else -> 0.30f
                        },
                    ),
                )
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                ),
        )

        Column(
            modifier = Modifier
                .padding(horizontal = 18.dp, vertical = 24.dp)
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .heightIn(max = 680.dp)
                .shadow(
                    elevation = 18.dp,
                    shape = cardShape,
                    ambientColor = Color.Black.copy(alpha = 0.40f),
                    spotColor = Color.Black.copy(alpha = 0.28f),
                )
                .clip(cardShape)
                .then(
                    if (hazeState != null && hasBackdropBlur) {
                        Modifier.hazeBlur(
                            input = HazeInput.Sources(hazeState),
                            style = HazeBlurStyle {
                                backgroundColor(colors.background)
                                colorEffects(listOf(HazeColorEffect.tint(colors.surface.copy(alpha = 0.55f))))
                                blurRadius(24.dp)
                                noiseFactor(0.12f)
                            },
                        )
                    } else {
                        Modifier
                    },
                )
                .background(cardFrostBase)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                )
                .padding(horizontal = 18.dp, vertical = 18.dp),
        ) {
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = stringResource(AYMR.strings.aurora_change_greeting_style),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textPrimary,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = stringResource(AYMR.strings.aurora_greeting_preview),
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.textSecondary,
                    modifier = Modifier.padding(top = 4.dp, bottom = 12.dp),
                )

                StudioPreviewStage(
                    shape = previewShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 88.dp),
                ) {
                    val greetingFontFamily = previewStyle.font.fontRes?.let { FontFamily(Font(it)) }
                    val greetingColor = resolveNicknameColor(
                        previewStyle.color,
                        previewStyle.customColorHex,
                        colors,
                    )
                    Text(
                        text = decorateGreetingText(currentGreeting, previewStyle.decoration),
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontSize = previewStyle.fontSize.sp,
                            lineHeight = (previewStyle.fontSize + 4).sp,
                            fontStyle = if (previewStyle.italic) FontStyle.Italic else FontStyle.Normal,
                            fontFamily = greetingFontFamily,
                        ),
                        color = greetingColor.copy(alpha = previewStyle.alpha.coerceIn(10, 100) / 100f),
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center,
                    )
                }

                Spacer(Modifier.height(16.dp))

                Text(
                    text = stringResource(AYMR.strings.aurora_greeting_font),
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.textSecondary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    NicknameFontPreset.entries.forEach { preset ->
                        NameStyleChip(
                            title = preset.label(),
                            selected = selectedFont == preset,
                            onClick = { selectedFont = preset },
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))
                Text(
                    text = stringResource(AYMR.strings.aurora_greeting_font_size, fontSize.toString()),
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.textSecondary,
                    modifier = Modifier.fillMaxWidth(),
                )
                Slider(
                    value = fontSize.toFloat(),
                    onValueChange = { fontSize = it.roundToInt().coerceIn(10, 26) },
                    valueRange = 10f..26f,
                    steps = 15,
                )

                Text(
                    text = stringResource(AYMR.strings.aurora_greeting_alpha, "$alpha%"),
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.textSecondary,
                    modifier = Modifier.fillMaxWidth(),
                )
                Slider(
                    value = alpha.toFloat(),
                    onValueChange = { alpha = it.roundToInt().coerceIn(10, 100) },
                    valueRange = 10f..100f,
                    steps = 89,
                )

                Spacer(Modifier.height(6.dp))
                Text(
                    text = stringResource(AYMR.strings.aurora_greeting_color),
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.textSecondary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    NicknameColorPreset.entries.forEach { preset ->
                        NicknameColorSwatch(
                            preset = preset,
                            selected = selectedColor == preset,
                            customHex = customColorHex,
                            onClick = {
                                appHaptics.tap()
                                selectedColor = preset
                            },
                        )
                    }
                }

                if (selectedColor == NicknameColorPreset.Custom) {
                    val customColorValid = parseNicknameHexColor(customColorHex) != null
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = customColorHex,
                        onValueChange = { value ->
                            val compact = value.replace(" ", "")
                            customColorHex = when {
                                compact.isEmpty() -> "#"
                                compact.startsWith("#") -> compact
                                else -> "#$compact"
                            }
                        },
                        singleLine = true,
                        label = { Text(stringResource(AYMR.strings.aurora_greeting_custom_color)) },
                        supportingText = {
                            Text(stringResource(AYMR.strings.aurora_greeting_custom_color_hint))
                        },
                        isError = !customColorValid,
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = colors.accent.copy(alpha = 0.45f),
                            unfocusedBorderColor = Color.Transparent,
                            focusedLabelColor = colors.accent,
                            unfocusedLabelColor = colors.textSecondary,
                            cursorColor = colors.accent,
                            focusedTextColor = colors.textPrimary,
                            unfocusedTextColor = colors.textPrimary,
                            focusedContainerColor = fieldFill,
                            unfocusedContainerColor = fieldFill,
                            errorContainerColor = fieldFill,
                            errorBorderColor = colors.error,
                        ),
                        shape = RoundedCornerShape(14.dp),
                    )
                }

                Spacer(Modifier.height(14.dp))
                Text(
                    text = stringResource(AYMR.strings.aurora_greeting_decoration),
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.textSecondary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    GreetingDecorationPreset.entries.forEach { preset ->
                        NameStyleChip(
                            title = preset.label(),
                            selected = selectedDecoration == preset,
                            onClick = { selectedDecoration = preset },
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))
                NicknameToggleRow(
                    label = stringResource(AYMR.strings.aurora_greeting_italic),
                    checked = italicEnabled,
                    onCheckedChange = {
                        appHaptics.tap()
                        italicEnabled = it
                    },
                )

                Spacer(Modifier.height(16.dp))
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(999.dp))
                        .background(
                            if (colors.isDark) {
                                Color.White.copy(alpha = 0.08f)
                            } else {
                                Color.Black.copy(alpha = 0.05f)
                            },
                        )
                        .clickable {
                            appHaptics.tap()
                            onDismiss()
                        }
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(AYMR.strings.aurora_nickname_cancel),
                        color = colors.textSecondary,
                        fontWeight = FontWeight.SemiBold,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
                val applyInteraction = remember { MutableInteractionSource() }
                AuroraGlassCtaSurface(
                    mode = AuroraHeroCtaMode.Aurora,
                    onClick = ::confirm,
                    shape = RoundedCornerShape(999.dp),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                    interactionSource = applyInteraction,
                    modifier = Modifier.fillMaxWidth(),
                ) { contentColor ->
                    Text(
                        text = stringResource(AYMR.strings.aurora_nickname_apply),
                        color = contentColor,
                        fontWeight = FontWeight.SemiBold,
                        style = MaterialTheme.typography.labelLarge,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}
