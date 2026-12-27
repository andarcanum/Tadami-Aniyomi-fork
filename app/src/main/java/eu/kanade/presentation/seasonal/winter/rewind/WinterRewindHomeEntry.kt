package eu.kanade.presentation.seasonal.winter.rewind

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import eu.kanade.presentation.seasonal.winter.LocalWinterSeasonState
import eu.kanade.presentation.seasonal.winter.WINTER_AMULET_VISUAL_HEIGHT_DP
import eu.kanade.presentation.theme.AuroraTheme
import kotlinx.coroutines.launch
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.i18n.stringResource

private const val REWIND_TOUCH_TARGET_DP = 48
private const val REWIND_SEAL_GLYPH = "回"
private val RewindToastShape = RoundedCornerShape(20.dp)
private val RewindCoverShape = RoundedCornerShape(9.dp)

/**
 * Festive New Year Rewind capsule styled as the twin sibling of [eu.kanade.presentation.seasonal.winter.WinterHomeHeaderAmulet]:
 * matches its 30 dp height, lacquer-red/gold (`WARM_HEARTH`) or polar-sapphire (`COOL_AURORA`)
 * palette, top-rim optical border, 20 dp Serif kanji seal (`回` paired with `冬`/`賀`/`吉`),
 * and solid 1.5 dp 0 FPS monochrome E-Ink fallback.
 */
@Composable
fun WinterRewindHeaderPill(
    year: Int,
    unseen: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val winterState = LocalWinterSeasonState.current
    val colors = resolveHomeEntryColors(AuroraTheme.colors, winterState.thermalProfile)
    val reduceMotion = rememberRewindReduceMotion(isEInk = colors.isEInk)
    val capsuleShape = CircleShape
    val label = stringResource(AYMR.strings.winter_rewind_home_pill, year)

    val capsuleBrush = remember(colors, unseen) {
        if (unseen) {
            Brush.verticalGradient(listOf(colors.pillBgUnseenTop, colors.pillBgUnseenBottom))
        } else {
            Brush.verticalGradient(listOf(colors.pillBgSeenTop, colors.pillBgSeenBottom))
        }
    }
    val rimBrush = remember(colors, unseen) {
        if (colors.isEInk) {
            Brush.verticalGradient(listOf(colors.pillBorder, colors.pillBorder))
        } else if (unseen) {
            Brush.verticalGradient(
                colorStops = arrayOf(
                    0.0f to colors.pillBorder.copy(alpha = 0.72f),
                    0.45f to colors.pillBorder.copy(alpha = 0.28f),
                    1.0f to colors.pillBorder.copy(alpha = 0.10f),
                ),
            )
        } else {
            Brush.verticalGradient(
                colorStops = arrayOf(
                    0.0f to colors.pillBorder.copy(alpha = 0.55f),
                    0.45f to colors.pillBorder.copy(alpha = 0.20f),
                    1.0f to colors.pillBorder.copy(alpha = 0.08f),
                ),
            )
        }
    }

    Box(
        modifier = modifier
            .heightIn(min = REWIND_TOUCH_TARGET_DP.dp)
            .clip(capsuleShape)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.CenterStart,
    ) {
        Row(
            modifier = Modifier
                .height(WINTER_AMULET_VISUAL_HEIGHT_DP.dp)
                .clip(capsuleShape)
                .background(capsuleBrush, capsuleShape)
                .rewindSpecularSweep(
                    enabled = unseen && !colors.isEInk && !reduceMotion,
                    tint = colors.pillShimmer,
                    periodMs = 4500,
                )
                .border(if (colors.isEInk) 1.5.dp else 1.dp, rimBrush, capsuleShape)
                .padding(start = 3.dp, end = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(colors.pillSealBg, CircleShape)
                    .border(0.75.dp, colors.pillBorder.copy(alpha = 0.55f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = REWIND_SEAL_GLYPH,
                    color = colors.pillSealFg,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Serif,
                    maxLines = 1,
                )
            }
            Spacer(Modifier.width(5.dp))
            Text(
                text = label,
                color = colors.pillText,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = FontFamily.Serif,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
            if (unseen && !colors.isEInk) {
                Spacer(Modifier.width(5.dp))
                Box(
                    modifier = Modifier
                        .size(4.dp)
                        .clip(CircleShape)
                        .background(colors.pillDot),
                )
            }
        }
    }
}

@Composable
fun WinterRewindReadyToast(
    visible: Boolean,
    year: Int,
    topCoverModel: Any?,
    onOpen: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val winterState = LocalWinterSeasonState.current
    val colors = resolveHomeEntryColors(AuroraTheme.colors, winterState.thermalProfile)
    val reduceMotion = rememberRewindReduceMotion(isEInk = colors.isEInk)
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val dragOffsetY = remember(visible) { Animatable(0f) }
    val dismissThresholdPx = with(density) { -28.dp.toPx() }
    val maxDownPullPx = with(density) { 8.dp.toPx() }

    val enterTransition = if (reduceMotion || colors.isEInk) {
        fadeIn(tween(durationMillis = 120))
    } else {
        slideInVertically(
            animationSpec = spring(
                dampingRatio = 0.82f,
                stiffness = Spring.StiffnessMediumLow,
            ),
        ) { fullHeight -> -fullHeight } + fadeIn(tween(durationMillis = 200))
    }
    val exitTransition = if (reduceMotion || colors.isEInk) {
        fadeOut(tween(durationMillis = 80))
    } else {
        slideOutVertically(
            animationSpec = spring(
                dampingRatio = 0.86f,
                stiffness = Spring.StiffnessMedium,
            ),
        ) { fullHeight -> -fullHeight } + fadeOut(tween(durationMillis = 160))
    }

    val bgBrush = remember(colors) {
        Brush.verticalGradient(listOf(colors.toastBgTop, colors.toastBgBottom))
    }
    val rimBrush = remember(colors) {
        Brush.verticalGradient(listOf(colors.toastRimTop, colors.toastRimBottom))
    }
    val borderWidth = if (colors.isEInk) 1.5.dp else 1.dp
    val dismissLabel = stringResource(AYMR.strings.winter_rewind_toast_dismiss)
    val titleText = stringResource(AYMR.strings.winter_rewind_toast_title, year)
    val subtitleText = stringResource(AYMR.strings.winter_rewind_toast_sub)
    val openText = stringResource(AYMR.strings.winter_rewind_toast_open)

    AnimatedVisibility(
        visible = visible,
        enter = enterTransition,
        exit = exitTransition,
        modifier = modifier,
    ) {
        Box(
            modifier = Modifier
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 6.dp)
                .fillMaxWidth()
                .widthIn(max = 460.dp)
                .graphicsLayer {
                    translationY = dragOffsetY.value
                }
                .draggable(
                    orientation = Orientation.Vertical,
                    state = rememberDraggableState { delta ->
                        val next = (dragOffsetY.value + delta).coerceAtMost(maxDownPullPx)
                        scope.launch {
                            dragOffsetY.snapTo(next)
                        }
                    },
                    onDragStopped = { velocity ->
                        if (dragOffsetY.value <= dismissThresholdPx || velocity < -600f) {
                            onDismiss()
                        } else {
                            scope.launch {
                                dragOffsetY.animateTo(
                                    targetValue = 0f,
                                    animationSpec = spring(
                                        dampingRatio = 0.82f,
                                        stiffness = Spring.StiffnessMedium,
                                    ),
                                )
                            }
                        }
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RewindToastShape)
                    .background(bgBrush, RewindToastShape)
                    .border(borderWidth, rimBrush, RewindToastShape)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onOpen,
                    )
                    .padding(start = 8.dp, top = 7.dp, bottom = 7.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RewindCoverShape)
                        .background(colors.coverFallbackBg, RewindCoverShape)
                        .border(0.75.dp, colors.pillBorder.copy(alpha = 0.45f), RewindCoverShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = REWIND_SEAL_GLYPH,
                        color = colors.coverFallbackInk,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Serif,
                        maxLines = 1,
                    )
                    if (topCoverModel != null) {
                        AsyncImage(
                            model = topCoverModel,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(1.dp),
                ) {
                    Text(
                        text = titleText,
                        color = colors.toastTitle,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        lineHeight = 15.sp,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = subtitleText,
                        color = colors.toastSubtitle,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        lineHeight = 13.sp,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Box(
                    modifier = Modifier
                        .height(30.dp)
                        .clip(CircleShape)
                        .background(colors.toastCtaBg, CircleShape)
                        .clickable(role = Role.Button, onClick = onOpen)
                        .padding(horizontal = 11.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = openText,
                        color = colors.toastCtaText,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                    )
                }

                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .semantics { contentDescription = dismissLabel }
                        .clickable(role = Role.Button, onClick = onDismiss),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = null,
                        tint = colors.toastDismiss,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}
