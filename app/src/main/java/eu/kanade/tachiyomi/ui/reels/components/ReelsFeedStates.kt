package eu.kanade.tachiyomi.ui.reels.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import eu.kanade.presentation.theme.AuroraTheme
import kotlinx.coroutines.delay
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource

/**
 * Clean Apple TV+ / SpaceX-style cold-start preloader:
 * pure dark canvas (or E-Ink background), a 300ms-delayed subtle 28dp progress ring in the
 * center (zero flash on warm cache hits), and a 2dp luminous bottom hairline aligned with
 * [ReelsProgressBar]. No corner viewfinder brackets and no fake HUD silhouettes.
 */
@Composable
fun ReelsFeedSkeletonShimmer(
    modifier: Modifier = Modifier,
) {
    val colors = AuroraTheme.colors
    val cinema = rememberReelsCinemaPalette(colors)
    val isEInk = cinema.isEInk

    var showSpinner by remember { mutableStateOf(isEInk) }
    LaunchedEffect(isEInk) {
        if (!isEInk) {
            delay(300L)
            showSpinner = true
        }
    }

    val pulse = if (isEInk) {
        1f
    } else {
        val transition = rememberInfiniteTransition(label = "reels_loader_breath")
        val animatedPulse by transition.animateFloat(
            initialValue = 0.45f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1350, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "reels_loader_pulse",
        )
        animatedPulse
    }

    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val safeBottom = maxOf(navBottom, 16.dp)
    val backdropColor = if (cinema.isMonochromeEInk) colors.background else Color.Black

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(backdropColor),
    ) {
        if (showSpinner) {
            if (isEInk) {
                Text(
                    text = stringResource(MR.strings.reels_loading_more),
                    color = cinema.textPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.align(Alignment.Center),
                )
            } else {
                CircularProgressIndicator(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(28.dp),
                    color = cinema.accent,
                    trackColor = Color.White.copy(alpha = 0.14f),
                    strokeWidth = 2.2.dp,
                )
            }
        }

        // Subtle 2dp bottom hairline aligned with ReelsProgressBar track
        val hairlineShape = RoundedCornerShape(1.dp)
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, bottom = safeBottom + 4.dp)
                .height(2.dp)
                .clip(hairlineShape)
                .then(
                    if (isEInk) {
                        Modifier.background(cinema.rim)
                    } else {
                        Modifier.background(
                            Brush.horizontalGradient(
                                listOf(
                                    Color.Transparent,
                                    cinema.accent.copy(alpha = 0.35f * pulse),
                                    cinema.accent.copy(alpha = 0.78f * pulse),
                                    cinema.accent.copy(alpha = 0.35f * pulse),
                                    Color.Transparent,
                                ),
                            ),
                        )
                    },
                ),
        )
    }
}

/**
 * Small loading indicator shown at the bottom of the feed while the next page is fetched.
 */
@Composable
fun ReelsNextPageLoader(
    modifier: Modifier = Modifier,
) {
    val colors = AuroraTheme.colors
    val isEInk = colors.isEInk
    val labelTint = if (isEInk) colors.textPrimary else Color.White.copy(alpha = 0.65f)
    Column(
        modifier = modifier.padding(bottom = 56.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        CircularProgressIndicator(
            modifier = Modifier.size(26.dp),
            color = if (isEInk) colors.textPrimary else colors.accent,
            trackColor = if (isEInk) colors.divider else Color.White.copy(alpha = 0.18f),
            strokeWidth = 3.dp,
        )
        Text(
            text = stringResource(MR.strings.reels_loading_more),
            fontSize = 11.sp,
            color = labelTint,
        )
    }
}

/**
 * Empty state for a search that returned no videos, with a hint and a reset action.
 */
@Composable
fun ReelsEmptySearchState(
    onResetSearch: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = AuroraTheme.colors
    val isEInk = colors.isEInk
    val primaryTint = if (isEInk) colors.textPrimary else Color.White.copy(alpha = 0.85f)
    val secondaryTint = if (isEInk) colors.textSecondary else Color.White.copy(alpha = 0.5f)
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = Icons.Outlined.SearchOff,
            contentDescription = null,
            tint = primaryTint,
            modifier = Modifier.size(48.dp),
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = stringResource(MR.strings.reels_empty_search_title),
            color = primaryTint,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = stringResource(MR.strings.reels_empty_search_hint),
            color = secondaryTint,
            fontSize = 12.sp,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(16.dp))
        TextButton(onClick = onResetSearch) {
            Text(
                text = stringResource(MR.strings.action_reset),
                color = if (isEInk) colors.textPrimary else colors.accent,
            )
        }
    }
}
