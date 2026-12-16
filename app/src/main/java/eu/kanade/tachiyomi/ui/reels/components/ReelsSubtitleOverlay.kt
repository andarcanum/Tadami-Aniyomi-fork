package eu.kanade.tachiyomi.ui.reels.components

import androidx.annotation.OptIn
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.text.Cue
import androidx.media3.common.util.UnstableApi
import eu.kanade.presentation.theme.AuroraTheme
import eu.kanade.tachiyomi.ui.reels.player.spannedToSubtitleAnnotatedString

/**
 * Spatial Compose overlay rendering active [Cue] lines independently of `TextureView`'s
 * crop/zoom matrix, keeping bottom padding animations isolated from the parent player node.
 */
@OptIn(UnstableApi::class)
@Composable
internal fun ReelsSubtitleOverlay(
    cues: List<Cue>,
    isLandscape: Boolean,
    bottomPadding: Dp,
    endPadding: Dp,
    modifier: Modifier = Modifier,
) {
    if (cues.isEmpty()) return
    val colors = AuroraTheme.colors
    val isEInk = colors.isEInk
    val animatedBottomPadding by animateDpAsState(
        targetValue = bottomPadding,
        animationSpec = if (isEInk) snap() else tween(160),
        label = "reelsSubtitleBottomPadding",
    )
    val shape = RoundedCornerShape(10.dp)
    val bgColor = if (isEInk) colors.surface else Color.Black.copy(alpha = 0.72f)
    val textColor = if (isEInk) colors.textPrimary else Color.White
    val borderColor = if (isEInk) colors.textPrimary else Color.White.copy(alpha = 0.14f)

    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(
                start = if (isLandscape) 56.dp else 16.dp,
                end = endPadding,
                bottom = animatedBottomPadding,
            ),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            modifier = Modifier.widthIn(max = if (isLandscape) 620.dp else 440.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            cues.forEach { cue ->
                val bmp = cue.bitmap
                if (bmp != null && bmp.width > 0 && bmp.height > 0) {
                    val img = remember(bmp) { bmp.asImageBitmap() }
                    val ratio = (bmp.width.toFloat() / bmp.height.toFloat()).coerceIn(0.2f, 20f)
                    Image(
                        bitmap = img,
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .widthIn(max = if (isLandscape) 420.dp else 300.dp)
                            .aspectRatio(ratio),
                    )
                } else {
                    val styled = remember(cue.text) {
                        cue.text?.let(::spannedToSubtitleAnnotatedString)
                    }
                    if (styled != null && styled.text.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .clip(shape)
                                .background(bgColor, shape)
                                .border(if (isEInk) 1.dp else 0.5.dp, borderColor, shape)
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            Text(
                                text = styled,
                                color = textColor,
                                fontSize = if (isLandscape) 16.sp else 14.sp,
                                lineHeight = if (isLandscape) 21.sp else 19.sp,
                                fontWeight = FontWeight.Medium,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            }
        }
    }
}
