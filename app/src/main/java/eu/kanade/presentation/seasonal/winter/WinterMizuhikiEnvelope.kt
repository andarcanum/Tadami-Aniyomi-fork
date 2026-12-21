package eu.kanade.presentation.seasonal.winter

import android.graphics.Matrix
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.view.HapticFeedbackConstants
import android.view.TextureView
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.exoplayer.ExoPlayer
import com.tadami.aurora.R
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.max

private const val ENVELOPE_PLAYBACK_SPEED = 1.3f
private const val ENVELOPE_DEFAULT_DURATION_SECONDS = 7.04f
private const val ENVELOPE_POLL_INTERVAL_MS = 33L
private const val ENVELOPE_TAP_TO_SKIP_MIN_SECONDS = 0.8f
private val EnvelopeTitleGold = Color(0xFFF6DFA2)
private val EnvelopeSubtitleCream = Color(0xFFEADBC0)

/**
 * Interactive sealed Nengajō envelope backed by a photorealistic closed-envelope
 * keyframe (`0 FPS` at rest) and a compressed unsealing video played at `1.3x` via
 * Media3 [ExoPlayer] on a center-cropped [TextureView].
 *
 * The player and [TextureView] are pre-warmed (`playWhenReady = false`) while the
 * sealed envelope is visible so tapping the seal starts playback on the very next
 * frame with zero cold-start decoder hitch. On E-Ink or reduced-motion tiers it
 * skips directly to [onUnsealed].
 */
@Composable
fun WinterMizuhikiEnvelope(
    palette: WinterNengajoPalette,
    year: Int,
    onUnsealed: () -> Unit,
    modifier: Modifier = Modifier,
    motionEnabled: Boolean = true,
    onRevealCard: () -> Unit = {},
    onOpeningChange: (Boolean) -> Unit = {},
) {
    val shouldSkip = palette.isEInk || !motionEnabled
    val currentOnUnsealed by rememberUpdatedState(onUnsealed)
    val currentOnRevealCard by rememberUpdatedState(onRevealCard)
    var opening by remember { mutableStateOf(false) }
    var dismissed by remember { mutableStateOf(false) }
    var revealTriggered by remember { mutableStateOf(false) }
    val view = LocalView.current

    // E-Ink / low power: no envelope at all — reveal the card immediately.
    if (shouldSkip) {
        LaunchedEffect(Unit) {
            if (!dismissed) {
                dismissed = true
                revealTriggered = true
                currentOnRevealCard()
                currentOnUnsealed()
            }
        }
        return
    }

    if (dismissed) return

    val finishNow: () -> Unit = {
        if (!dismissed) {
            dismissed = true
            if (!revealTriggered) {
                revealTriggered = true
                currentOnRevealCard()
            }
            currentOnUnsealed()
        }
    }

    val isRussian = isWinterRussianLocale()
    val interactionSource = remember { MutableInteractionSource() }

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var firstFrameRendered by remember { mutableStateOf(false) }
    val openingStartMs = remember { mutableLongStateOf(0L) }
    val elapsedSec = remember { mutableFloatStateOf(0f) }
    val durationSec = remember { mutableFloatStateOf(ENVELOPE_DEFAULT_DURATION_SECONDS) }
    var isMuted by rememberSaveable { mutableStateOf(false) }
    var videoWidth by remember { mutableIntStateOf(0) }
    var videoHeight by remember { mutableIntStateOf(0) }
    var textureViewRef by remember { mutableStateOf<TextureView?>(null) }
    val currentOnOpeningChange by rememberUpdatedState(onOpeningChange)

    LaunchedEffect(opening) {
        currentOnOpeningChange(opening)
    }

    // Pre-warm ExoPlayer while the sealed envelope is shown so tap-to-open has zero codec hitch.
    val player = remember(context) {
        runCatching {
            val rawUri = Uri.parse("android.resource://${context.packageName}/${R.raw.winter_mizuhiki_unseal}")
            val audioAttributes = AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                .build()
            ExoPlayer.Builder(context)
                .setAudioAttributes(audioAttributes, true)
                .build()
                .apply {
                    repeatMode = Player.REPEAT_MODE_OFF
                    volume = 0.72f
                    playbackParameters = PlaybackParameters(ENVELOPE_PLAYBACK_SPEED)
                    setMediaItem(MediaItem.fromUri(rawUri))
                    playWhenReady = false
                    prepare()
                }
        }.getOrNull()
    }

    LaunchedEffect(player, isMuted) {
        player?.volume = if (isMuted) 0f else 0.72f
    }

    LaunchedEffect(opening, player) {
        if (opening) {
            if (player == null) {
                finishNow()
            } else {
                player.volume = if (isMuted) 0f else 0.72f
                player.playWhenReady = true
                player.play()
            }
        }
    }

    if (player != null) {
        // Release player strictly when player identity leaves composition (never on lifecycleOwner swaps).
        DisposableEffect(player) {
            onDispose {
                textureViewRef?.let { tv ->
                    player.clearVideoTextureView(tv)
                }
                player.release()
            }
        }
        DisposableEffect(player, lifecycleOwner) {
            val listener = object : Player.Listener {
                override fun onRenderedFirstFrame() {
                    firstFrameRendered = true
                }

                override fun onPlaybackStateChanged(playbackState: Int) {
                    if (playbackState == Player.STATE_ENDED && opening) {
                        finishNow()
                    }
                }

                override fun onPlayerError(error: PlaybackException) {
                    if (opening) {
                        finishNow()
                    }
                }

                override fun onVideoSizeChanged(videoSize: VideoSize) {
                    videoWidth = videoSize.width
                    videoHeight = videoSize.height
                    textureViewRef?.let { tv ->
                        applyEnvelopeCenterCrop(tv, videoSize.width, videoSize.height)
                    }
                }
            }
            val lifecycleObserver = LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_PAUSE -> player.pause()
                    Lifecycle.Event.ON_RESUME -> if (opening && !dismissed) player.play()
                    else -> Unit
                }
            }
            player.addListener(listener)
            lifecycleOwner.lifecycle.addObserver(lifecycleObserver)
            onDispose {
                lifecycleOwner.lifecycle.removeObserver(lifecycleObserver)
                player.removeListener(listener)
            }
        }

        LaunchedEffect(player, opening) {
            if (!opening) return@LaunchedEffect
            while (!dismissed) {
                val dur = player.duration
                if (dur != C.TIME_UNSET && dur > 0L) {
                    durationSec.floatValue = dur / 1000f
                }
                val posSec = (player.currentPosition.coerceAtLeast(0L)) / 1000f
                elapsedSec.floatValue = posSec
                if (!revealTriggered && posSec >= (durationSec.floatValue - 0.95f).coerceAtLeast(0.5f)) {
                    revealTriggered = true
                    currentOnRevealCard()
                }
                delay(ENVELOPE_POLL_INTERVAL_MS)
            }
        }
    }

    val videoAlphaState = animateFloatAsState(
        targetValue = if (opening && firstFrameRendered) 1f else 0f,
        animationSpec = tween(durationMillis = 140, easing = FastOutSlowInEasing),
        label = "envelopeVideoAlpha",
    )
    val tapPulseScaleState = animateFloatAsState(
        targetValue = if (opening && !firstFrameRendered) 0.988f else 1f,
        animationSpec = tween(durationMillis = 110, easing = FastOutSlowInEasing),
        label = "envelopeTapPulse",
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer {
                alpha = if (opening) {
                    val dur = durationSec.floatValue
                    1f - envelopeSmoothstep((dur - 0.85f).coerceAtLeast(0.5f), dur, elapsedSec.floatValue)
                } else {
                    1f
                }
            }
            .semantics {
                contentDescription = if (isRussian) {
                    "Новогодний конверт Нэнгадзё"
                } else {
                    "New Year Nengajō envelope"
                }
                role = Role.Button
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
            ) {
                if (!opening) {
                    val haptic = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        HapticFeedbackConstants.CONFIRM
                    } else {
                        HapticFeedbackConstants.CONTEXT_CLICK
                    }
                    view.performHapticFeedback(haptic)
                    openingStartMs.longValue = SystemClock.uptimeMillis()
                    opening = true
                } else {
                    val wallSec = (SystemClock.uptimeMillis() - openingStartMs.longValue) / 1000f
                    if (elapsedSec.floatValue >= ENVELOPE_TAP_TO_SKIP_MIN_SECONDS ||
                        wallSec >= ENVELOPE_TAP_TO_SKIP_MIN_SECONDS + 0.4f
                    ) {
                        finishNow()
                    }
                }
            },
    ) {
        // Closed envelope artwork stays crisp at 100% alpha until the pre-warmed video fades in.
        Image(
            painter = painterResource(R.drawable.winter_mizuhiki_envelope_closed),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val s = tapPulseScaleState.value
                    scaleX = s
                    scaleY = s
                },
        )

        if (player != null) {
            AndroidView(
                factory = { ctx ->
                    TextureView(ctx).also { tv ->
                        textureViewRef = tv
                        tv.isOpaque = false
                        player.setVideoTextureView(tv)
                        tv.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
                            applyEnvelopeCenterCrop(tv, videoWidth, videoHeight)
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = videoAlphaState.value },
            )
        }

        // Restrained bottom vignette and ceremonial seal prompt at rest (always mounted to avoid churn).
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    alpha = if (opening) 1f - envelopeSmoothstep(0f, 0.35f, elapsedSec.floatValue) else 1f
                }
                .background(
                    Brush.verticalGradient(
                        0.00f to Color.Transparent,
                        0.68f to Color.Transparent,
                        1.00f to Color(0xBB08070B),
                    ),
                ),
        ) {
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .padding(horizontal = 24.dp, vertical = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Text(
                        text = if (isRussian) "Нэнгадзё · $year" else "Nengajō · $year",
                        style = TextStyle(
                            color = EnvelopeTitleGold,
                            fontFamily = FontFamily.Serif,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 18.sp,
                            letterSpacing = 1.2.sp,
                            shadow = Shadow(color = Color(0xCC060508), blurRadius = 12f),
                        ),
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = if (isRussian) {
                            "Нажмите на печать, чтобы распечатать"
                        } else {
                            "Tap the seal to unseal"
                        },
                        style = TextStyle(
                            color = EnvelopeSubtitleCream.copy(alpha = 0.88f),
                            fontFamily = FontFamily.Serif,
                            fontStyle = FontStyle.Italic,
                            fontSize = 13.sp,
                            letterSpacing = 0.4.sp,
                            shadow = Shadow(color = Color(0xAA060508), blurRadius = 10f),
                        ),
                        textAlign = TextAlign.Center,
                    )
                }
            }
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(14.dp)
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(Color(0x6608070B), CircleShape)
                    .clickable(role = Role.Button) { isMuted = !isMuted }
                    .semantics {
                        contentDescription = if (isMuted) {
                            if (isRussian) "Включить звук" else "Unmute"
                        } else {
                            if (isRussian) "Выключить звук" else "Mute"
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (isMuted) {
                        Icons.AutoMirrored.Rounded.VolumeOff
                    } else {
                        Icons.AutoMirrored.Rounded.VolumeUp
                    },
                    contentDescription = null,
                    tint = Color(0xFFFFF4E0),
                    modifier = Modifier.size(20.dp),
                )
            }
        }
}

private fun applyEnvelopeCenterCrop(view: TextureView, videoWidth: Int, videoHeight: Int) {
    val viewW = view.width.toFloat()
    val viewH = view.height.toFloat()
    if (viewW <= 0f || viewH <= 0f || videoWidth <= 0 || videoHeight <= 0) return

    val vidW = videoWidth.toFloat()
    val vidH = videoHeight.toFloat()
    val scale = max(viewW / vidW, viewH / vidH)
    val sx = (vidW * scale) / viewW
    val sy = (vidH * scale) / viewH

    val matrix = Matrix().apply {
        setScale(sx, sy, viewW / 2f, viewH / 2f)
    }
    view.setTransform(matrix)
}

private fun envelopeSmoothstep(edge0: Float, edge1: Float, value: Float): Float {
    if (edge0 == edge1) return if (value < edge0) 0f else 1f
    val t = ((value - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}
