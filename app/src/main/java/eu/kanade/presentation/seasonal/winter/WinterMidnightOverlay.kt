package eu.kanade.presentation.seasonal.winter

import android.graphics.Matrix
import android.net.Uri
import android.os.SystemClock
import android.view.TextureView
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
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
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.exoplayer.ExoPlayer
import eu.kanade.presentation.theme.AuroraTheme
import com.tadami.aurora.R
import kotlinx.coroutines.delay
import java.time.ZoneId
import java.util.Locale
import kotlin.math.max

private const val DEFAULT_INTRO_DURATION_SECONDS = 12.03f
private const val INTRO_POLL_INTERVAL_MS = 33L
private val IntroBackdropColor = Color(0xFF060810)
private val ControlSurface = Color(0x660B0E18)
private val ControlBorder = Color(0x44F4D594)
private val TitleGold = Color(0xFFF8E3A6)
private val SubtitleGold = Color(0xFFF2D89A)

/**
 * Full-screen cinematic New Year intro overlay playing the bundled Fire Goat 2027 video
 * via Media3 [ExoPlayer] on a center-cropped [TextureView], with mute/skip controls,
 * smooth fade-in/out and a restrained finale title in the upper dark sky zone.
 *
 * On E-Ink, static/low-power render tiers or a suppressed atmosphere it performs an
 * instant 0 FPS skip (calls [onFinished] immediately and draws nothing). [onFinished]
 * is invoked exactly once, either when playback ends, on player error, or on skip.
 */
@Composable
fun WinterMidnightOverlay(
    visible: Boolean,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier,
    winterState: WinterSeasonState = LocalWinterSeasonState.current,
) {
    if (!visible) return

    val colors = AuroraTheme.colors
    val staticTier = winterState.renderTier == WinterRenderTier.STATIC_EINK ||
        winterState.renderTier == WinterRenderTier.STATIC_LOW_POWER
    val instantSkip = colors.isEInk || staticTier || winterState.suppressAtmosphere

    val currentOnFinished by rememberUpdatedState(onFinished)
    var finished by remember { mutableStateOf(false) }

    LaunchedEffect(instantSkip) {
        if (instantSkip && !finished) {
            finished = true
            currentOnFinished()
        }
    }
    if (instantSkip) return

    RememberWinterAmbientSuppression()

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val finishNow: () -> Unit = {
        if (!finished) {
            finished = true
            currentOnFinished()
        }
    }
    BackHandler(enabled = !finished, onBack = finishNow)

    var isMuted by rememberSaveable { mutableStateOf(false) }
    val elapsedSec = remember { mutableFloatStateOf(0f) }
    val durationSec = remember { mutableFloatStateOf(DEFAULT_INTRO_DURATION_SECONDS) }
    val startUptimeMs = remember { mutableLongStateOf(SystemClock.uptimeMillis()) }
    var forceSkipVisible by remember { mutableStateOf(false) }
    var videoWidth by remember { mutableIntStateOf(0) }
    var videoHeight by remember { mutableIntStateOf(0) }
    var textureViewRef by remember { mutableStateOf<TextureView?>(null) }

    val player = remember(visible) {
        runCatching {
            val rawUri = Uri.parse("android.resource://${context.packageName}/${R.raw.winter_midnight_thaw}")
            val audioAttributes = AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                .build()
            ExoPlayer.Builder(context)
                .setAudioAttributes(audioAttributes, true)
                .build()
                .apply {
                    repeatMode = Player.REPEAT_MODE_OFF
                    volume = if (isMuted) 0f else 0.72f
                    setMediaItem(MediaItem.fromUri(rawUri))
                    playWhenReady = true
                    prepare()
                }
        }.getOrNull()
    }

    LaunchedEffect(player) {
        if (player == null && !finished) {
            finished = true
            currentOnFinished()
        }
    }
    if (player == null) return

    LaunchedEffect(player, isMuted) {
        player.volume = if (isMuted) 0f else 0.72f
    }

    var isHostPaused by remember { mutableStateOf(false) }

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
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) {
                    finishNow()
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                finishNow()
            }

            override fun onVideoSizeChanged(videoSize: VideoSize) {
                videoWidth = videoSize.width
                videoHeight = videoSize.height
                textureViewRef?.let { tv ->
                    applyCenterCropTransform(tv, videoSize.width, videoSize.height)
                }
            }
        }
        val lifecycleObserver = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> {
                    isHostPaused = true
                    player.pause()
                }
                Lifecycle.Event.ON_RESUME -> {
                    isHostPaused = false
                    if (!finished) player.play()
                }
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

    LaunchedEffect(player, isHostPaused) {
        while (!finished && !isHostPaused) {
            val dur = player.duration
            if (dur != C.TIME_UNSET && dur > 0L) {
                durationSec.floatValue = dur / 1000f
            }
            elapsedSec.floatValue = (player.currentPosition.coerceAtLeast(0L)) / 1000f
            val wallElapsedMs = SystemClock.uptimeMillis() - startUptimeMs.longValue
            if (!forceSkipVisible && wallElapsedMs >= 1_800L) {
                forceSkipVisible = true
            }
            delay(INTRO_POLL_INTERVAL_MS)
        }
    }

    val isRussian = isWinterRussianLocale()
    val yearText = remember(winterState.effectiveDate) {
        resolveWinterYearForSeason(winterState.effectiveDate).toString()
    }
    val subtitleText = remember(yearText, isRussian) {
        when {
            yearText == "2027" && isRussian -> "Зимний очаг · Год Огненной Козы"
            yearText == "2027" -> "Winter Hearth · Year of the Fire Goat"
            isRussian -> "Зимний очаг · Три мира"
            else -> "Winter Hearth · Three Worlds"
        }
    }
    val skipLabel = if (isRussian) "Пропустить" else "Skip"

    val interactionSource = remember { MutableInteractionSource() }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(IntroBackdropColor)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = {},
            ),
    ) {
        AndroidView(
            factory = { ctx ->
                TextureView(ctx).also { tv ->
                    textureViewRef = tv
                    tv.isOpaque = false
                    player.setVideoTextureView(tv)
                    tv.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
                        applyCenterCropTransform(tv, videoWidth, videoHeight)
                    }
                }
            },
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val elapsed = elapsedSec.floatValue
                    val dur = durationSec.floatValue
                    val fadeIn = midnightSmoothstep(0f, 0.45f, elapsed)
                    val fadeOut = 1f - midnightSmoothstep((dur - 0.85f).coerceAtLeast(1f), dur, elapsed)
                    alpha = (fadeIn * fadeOut).coerceIn(0f, 1f)
                },
        )

        // Subtle top sky vignette keeps controls & finale typography crisp against the starry sky.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.00f to Color(0x66060810),
                        0.28f to Color.Transparent,
                        0.85f to Color.Transparent,
                        1.00f to Color(0x44060810),
                    ),
                ),
        )

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(top = 86.dp, start = 24.dp, end = 24.dp)
                .graphicsLayer {
                    val elapsed = elapsedSec.floatValue
                    val dur = durationSec.floatValue
                    val fadeOut = 1f - midnightSmoothstep((dur - 0.85f).coerceAtLeast(1f), dur, elapsed)
                    val titleRevealStart = (dur - 3.6f).coerceAtLeast(5f)
                    val titleRevealEnd = (dur - 1.4f).coerceAtLeast(titleRevealStart + 0.5f)
                    val titleReveal = midnightSmoothstep(titleRevealStart, titleRevealEnd, elapsed)
                    alpha = (titleReveal * fadeOut).coerceIn(0f, 1f)
                    val scale = 0.90f + 0.10f * titleReveal
                    scaleX = scale
                    scaleY = scale
                },
        ) {
            Text(
                text = yearText,
                style = TextStyle(
                    color = TitleGold,
                    fontSize = 60.sp,
                    fontWeight = FontWeight.Black,
                    fontFamily = FontFamily.Serif,
                    letterSpacing = 6.sp,
                    shadow = Shadow(color = Color(0xCCF0A93E), blurRadius = 26f),
                ),
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = subtitleText,
                style = TextStyle(
                    color = SubtitleGold,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    fontFamily = FontFamily.Serif,
                    fontStyle = FontStyle.Italic,
                    letterSpacing = 1.6.sp,
                    shadow = Shadow(color = Color(0xAA060810), blurRadius = 12f),
                ),
            )
        }

        // Top-start mute/unmute button.
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .align(Alignment.TopStart)
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(start = 16.dp, top = 12.dp)
                .size(40.dp)
                .clip(CircleShape)
                .background(ControlSurface)
                .border(0.75.dp, ControlBorder, CircleShape)
                .clickable(onClick = { isMuted = !isMuted }),
        ) {
            Icon(
                imageVector = if (isMuted) {
                    Icons.AutoMirrored.Outlined.VolumeOff
                } else {
                    Icons.AutoMirrored.Outlined.VolumeUp
                },
                contentDescription = if (isMuted) {
                    if (isRussian) "Включить звук" else "Unmute"
                } else {
                    if (isRussian) "Выключить звук" else "Mute"
                },
                tint = TitleGold,
                modifier = Modifier.size(20.dp),
            )
        }

        // Top-end skip button (always mounted so alpha reads stay in graphicsLayer).
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(end = 16.dp, top = 12.dp)
                .graphicsLayer {
                    alpha = if (forceSkipVisible) 1f else midnightSmoothstep(1.1f, 1.8f, elapsedSec.floatValue)
                }
                .clip(RoundedCornerShape(20.dp))
                .background(ControlSurface)
                .border(0.75.dp, ControlBorder, RoundedCornerShape(20.dp))
                .clickable(onClick = finishNow)
                .padding(horizontal = 14.dp, vertical = 9.dp),
        ) {
            Text(
                text = skipLabel,
                color = TitleGold,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.4.sp,
            )
        }
    }
}

private fun applyCenterCropTransform(view: TextureView, videoWidth: Int, videoHeight: Int) {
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

private fun midnightSmoothstep(edge0: Float, edge1: Float, value: Float): Float {
    if (edge0 == edge1) return if (value < edge0) 0f else 1f
    val t = ((value - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}
