package eu.kanade.presentation.seasonal.winter

import android.graphics.Paint
import android.graphics.Typeface
import android.os.Build
import android.os.SystemClock
import android.view.HapticFeedbackConstants
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.max
import kotlin.random.Random

private const val OMIKUJI_COLS = 20
private const val OMIKUJI_ROWS = 8
private const val OMIKUJI_CELL_COUNT = OMIKUJI_COLS * OMIKUJI_ROWS

/** Only auto-finish the remaining foil once the reader manually clears almost all of it. */
private const val OMIKUJI_REVEAL_FRACTION = 0.90f

private fun encodeScratchMask(erased: BooleanArray): String =
    buildString(erased.size) {
        for (cell in erased) append(if (cell) '1' else '0')
    }

private fun decodeScratchMask(mask: String, target: BooleanArray): Int {
    var count = 0
    val len = minOf(mask.length, target.size)
    for (i in 0 until target.size) {
        val hit = i < len && mask[i] == '1'
        target[i] = hit
        if (hit) count++
    }
    return count
}

private data class FoilSpark(
    val x: Float,
    val y: Float,
    val vx: Float,
    val vy: Float,
    val life: Float,
    val maxLife: Float,
    val size: Float,
    val tone: Int,
)

private val foilSparkTones = listOf(
    Color(0xFFF4CE7A),
    Color(0xFFFFF7E4),
    Color(0xFFD6324A),
)

/**
 * Tactile scratch-to-reveal Omikuji slip.
 *
 * - The foil is drawn entirely in Canvas with an edition-coordinated brushed
 *   metallic gradient (no left slop bar, no Canva brackets, no kanji watermark).
 * - Pointer drags call [consume][androidx.compose.ui.input.pointer.PointerInputChange.consume]
 *   so scratching never fights the parent vertical scroll.
 * - Light [HapticFeedbackConstants.TEXT_HANDLE_MOVE] ticks follow the finger,
 *   [HapticFeedbackConstants.CONFIRM] announces the reveal (>= 90 % erased).
 * - E-Ink skips the foil layer entirely and shows the fortune in crisp,
 *   high-contrast typography.
 * - Accessibility: inline "Открыть" button (48 dp), [onClick] semantics on the
 *   foil and a polite live region announcing the revealed fortune.
 */
@Composable
fun WinterOmikujiScratch(
    rarity: OmikujiRarity,
    fortune: String,
    year: Int,
    palette: WinterNengajoPalette,
    revealed: Boolean,
    onReveal: () -> Unit,
    modifier: Modifier = Modifier,
    motionEnabled: Boolean = true,
    scratchMask: String = "",
    onScratchMaskChange: (String) -> Unit = {},
) {
    val isEInk = palette.isEInk
    val isRussian = isWinterRussianLocale()
    var localRevealed by remember { mutableStateOf(false) }
    val shown = revealed || isEInk || localRevealed

    val erased = remember { BooleanArray(OMIKUJI_CELL_COUNT) }
    var erasedCount by remember { mutableIntStateOf(0) }
    var scratchMaskVersion by remember { mutableIntStateOf(0) }
    val clearPath = remember { Path() }
    val clearPathCache = remember { ClearPathCache() }
    val sparkPath = remember { Path() }
    var sparks by remember { mutableStateOf(emptyList<FoilSpark>()) }
    var sparksActive by remember { mutableStateOf(false) }

    val view = LocalView.current
    val density = LocalDensity.current
    val brushRadiusPx = with(density) { 20.dp.toPx() }
    val sparkSizePx = with(density) { 3.dp.toPx() }
    val sparkJitterX = with(density) { 14.dp.toPx() }
    val sparkJitterY = with(density) { 10.dp.toPx() }
    val sparkGravityPx = with(density) { 60.dp.toPx() }
    val hintTextSizePx = with(density) { 12.sp.toPx() }
    val hintOffsetPx = with(density) { 4.dp.toPx() }
    val lastHapticTick = remember { longArrayOf(0L) }
    val currentOnReveal by rememberUpdatedState(onReveal)
    val currentOnMaskChange by rememberUpdatedState(onScratchMaskChange)
    val currentShown by rememberUpdatedState(shown)

    val hintPaint = remember(palette.foilText, hintTextSizePx) {
        Paint().apply {
            isAntiAlias = true
            color = palette.foilText.toArgb()
            textSize = hintTextSizePx
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
    }

    // Restore persisted manual scratch progress and honour external resets (e.g. Debug panel).
    // Skip re-decoding our own preference write echo so live sparks keep flying on finger lift.
    var lastPersistedMask by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(revealed, isEInk, scratchMask) {
        if (revealed || isEInk) {
            localRevealed = true
            lastPersistedMask = scratchMask
        } else if (scratchMask != lastPersistedMask) {
            lastPersistedMask = scratchMask
            localRevealed = false
            erasedCount = decodeScratchMask(scratchMask, erased)
            scratchMaskVersion++
            sparks = emptyList()
            sparksActive = false
        }
    }

    fun persistMask() {
        val encoded = encodeScratchMask(erased)
        lastPersistedMask = encoded
        currentOnMaskChange(encoded)
    }

    fun revealNow() {
        if (currentShown || localRevealed) return
        localRevealed = true
        persistMask()
        runCatching {
            val feedback = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                HapticFeedbackConstants.CONFIRM
            } else {
                HapticFeedbackConstants.LONG_PRESS
            }
            view.performHapticFeedback(feedback)
        }
        currentOnReveal()
    }

    fun touchHaptic() {
        val now = SystemClock.uptimeMillis()
        if (now - lastHapticTick[0] < 48L) return
        lastHapticTick[0] = now
        runCatching {
            view.performHapticFeedback(HapticFeedbackConstants.TEXT_HANDLE_MOVE)
        }
    }

    fun spawnSparks(position: Offset, width: Float) {
        if (!motionEnabled || isEInk) return
        val count = if (Random.nextFloat() < 0.72f) 2 else 1
        val additions = List(count) { index ->
            val angle = (-Math.PI / 2.0 + (Random.nextFloat() - 0.5f) * 1.5).toFloat()
            val speed = width * (0.10f + Random.nextFloat() * 0.18f)
            FoilSpark(
                x = position.x + (Random.nextFloat() - 0.5f) * sparkJitterX,
                y = position.y + (Random.nextFloat() - 0.5f) * sparkJitterY,
                vx = kotlin.math.cos(angle) * speed,
                vy = kotlin.math.sin(angle) * speed + width * 0.06f,
                life = 0.72f + Random.nextFloat() * 0.18f,
                maxLife = 0.9f,
                size = sparkSizePx * (0.55f + Random.nextFloat() * 0.7f),
                tone = if ((index + erasedCount) % 2 == 0) 0 else 1,
            )
        }
        sparks = sparks + additions
        if (!sparksActive) sparksActive = true
    }

    fun eraseAt(position: Offset, width: Float, height: Float) {
        if (currentShown || width <= 0f || height <= 0f) return
        val cellW = width / OMIKUJI_COLS
        val cellH = height / OMIKUJI_ROWS
        val reachSq = (brushRadiusPx + cellW * 0.35f) * (brushRadiusPx + cellW * 0.35f)
        var changed = false
        var newlyErased = 0
        for (row in 0 until OMIKUJI_ROWS) {
            val cy = (row + 0.5f) * cellH
            for (col in 0 until OMIKUJI_COLS) {
                val index = row * OMIKUJI_COLS + col
                if (erased[index]) continue
                val cx = (col + 0.5f) * cellW
                val dx = cx - position.x
                val dy = cy - position.y
                if (dx * dx + dy * dy <= reachSq) {
                    erased[index] = true
                    newlyErased++
                    changed = true
                }
            }
        }
        if (!changed) return
        erasedCount += newlyErased
        scratchMaskVersion++
        spawnSparks(position, width)
        if (view.isHapticFeedbackEnabled) touchHaptic()
        if (erasedCount.toFloat() / OMIKUJI_CELL_COUNT >= OMIKUJI_REVEAL_FRACTION) {
            revealNow()
        }
    }

    // Metallic foil sparks: user-driven, stops the moment no spark is alive.
    LaunchedEffect(sparksActive, motionEnabled) {
        if (!sparksActive || !motionEnabled) return@LaunchedEffect
        var previous = withFrameNanos { it }
        while (sparks.isNotEmpty()) {
            val now = withFrameNanos { it }
            val dt = ((now - previous) / 1_000_000_000f).coerceIn(0f, 0.05f)
            previous = now
            sparks = sparks.mapNotNull { spark ->
                val life = spark.life - dt * 1.25f
                if (life <= 0f) return@mapNotNull null
                val friction = (1f - dt * 3.6f).coerceAtLeast(0.5f)
                FoilSpark(
                    x = spark.x + spark.vx * dt,
                    y = spark.y + spark.vy * dt,
                    vx = spark.vx * friction,
                    vy = spark.vy * friction + sparkGravityPx * dt,
                    life = life,
                    maxLife = spark.maxLife,
                    size = spark.size,
                    tone = spark.tone,
                )
            }
        }
        sparksActive = false
    }

    // Static card container — never jumps vertically before, during, or after manual scratching.
    val shape = remember(isEInk) { if (isEInk) RoundedCornerShape(10.dp) else CutCornerShape(9.dp) }
    val plaqueBg = remember(isEInk, palette.surface, palette.surfaceRaised, palette.isLight) {
        when {
            isEInk -> palette.surface
            palette.isLight -> Brush.verticalGradient(
                listOf(Color(0xFFFFFFFF).copy(alpha = 0.92f), Color(0xFFF3ECE0).copy(alpha = 0.95f)),
            )
            else -> Brush.verticalGradient(
                listOf(
                    palette.surfaceRaised.copy(alpha = 0.96f),
                    palette.surface.copy(alpha = 0.96f),
                ),
            )
        }
    }
    val plaqueBorderBrush = remember(palette.isLight) {
        if (palette.isLight) {
            Brush.verticalGradient(
                listOf(Color(0xFF000000).copy(alpha = 0.14f), Color(0xFF000000).copy(alpha = 0.24f)),
            )
        } else {
            Brush.verticalGradient(
                listOf(Color(0xFFFFF5E2).copy(alpha = 0.34f), Color(0xFFFFF5E2).copy(alpha = 0.12f)),
            )
        }
    }
    val pillBrush = remember(isEInk, palette.title, rarity) {
        when {
            isEInk -> Brush.horizontalGradient(listOf(palette.title, palette.title))
            rarity == OmikujiRarity.DAIDAIKICHI -> Brush.verticalGradient(
                listOf(Color(0xFFD65A38), Color(0xFF9F2A1F)),
            )
            else -> Brush.verticalGradient(
                listOf(Color(0xFFC8493A), Color(0xFF98281E)),
            )
        }
    }
    val pillTextColor = if (isEInk) palette.surface else Color(0xFFFFF7ED)
    val pillShape = remember { RoundedCornerShape(7.dp) }
    val hintText = remember(isRussian) {
        if (isRussian) "Сотрите иней, чтобы открыть" else "Scratch frost to reveal"
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(128.dp)
            .clip(shape)
            .then(
                when (plaqueBg) {
                    is Brush -> Modifier.background(plaqueBg, shape)
                    is Color -> Modifier.background(plaqueBg, shape)
                    else -> Modifier
                },
            )
            .then(
                if (isEInk) {
                    Modifier.border(1.2.dp, palette.title, shape)
                } else {
                    Modifier
                        .border(1.2.dp, plaqueBorderBrush, shape)
                        .drawWithCache {
                            val topHighlight = Brush.horizontalGradient(
                                listOf(
                                    Color.Transparent,
                                    Color.White.copy(alpha = if (palette.isLight) 0.5f else 0.24f),
                                    Color.Transparent,
                                ),
                            )
                            val y = 1.5.dp.toPx()
                            val inset = 12.dp.toPx()
                            val start = Offset(inset, y)
                            val end = Offset(size.width - inset, y)
                            val sw = 1.dp.toPx()
                            onDrawWithContent {
                                drawContent()
                                drawLine(brush = topHighlight, start = start, end = end, strokeWidth = sw)
                            }
                        }
                },
            ),
    ) {
        // Fortune content lives under the foil so manual scratching reveals it smoothly in place.
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 15.dp, vertical = 11.dp)
                .then(
                    if (shown) {
                        Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                    } else {
                        Modifier.clearAndSetSemantics {}
                    },
                ),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = if (isRussian) "Послание открыто" else "Fortune revealed",
                color = if (isEInk) palette.title else palette.accent,
                fontFamily = if (isEInk) FontFamily.Default else FontFamily.Serif,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.2.sp,
            )
            Box(
                modifier = Modifier
                    .clip(pillShape)
                    .background(pillBrush, pillShape)
                    .then(
                        if (isEInk) {
                            Modifier
                        } else {
                            Modifier.drawWithCache {
                                val highlightColor = Color.White.copy(alpha = 0.30f)
                                val inset = 6.dp.toPx()
                                val y = 1.dp.toPx()
                                val start = Offset(inset, y)
                                val end = Offset(size.width - inset, y)
                                val sw = 1.dp.toPx()
                                onDrawWithContent {
                                    drawContent()
                                    drawLine(color = highlightColor, start = start, end = end, strokeWidth = sw)
                                }
                            }
                        },
                    )
                    .padding(horizontal = 10.dp, vertical = 3.dp),
            ) {
                Text(
                    text = omikujiRarityTitle(rarity, isRussian = isRussian),
                    color = pillTextColor,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    lineHeight = 14.sp,
                    maxLines = 1,
                )
            }
            Text(
                text = fortune,
                color = palette.body,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Normal,
                lineHeight = 16.5.sp,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }

        if (!shown) {
            Spacer(
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer {
                        // Keep Offscreen permanently on this small 128dp foil layer to avoid a 1-frame
                        // strategy-switch flash on the user's first scratch touch.
                        compositingStrategy = CompositingStrategy.Offscreen
                    }
                    .semantics {
                        role = Role.Button
                        contentDescription = if (isRussian) {
                            "Иней на предсказании Омикудзи"
                        } else {
                            "Frost on your Omikuji fortune"
                        }
                        stateDescription = if (isRussian) {
                            "Сотрите иней вручную, чтобы открыть предсказание"
                        } else {
                            "Scratch the frost manually to reveal your fortune"
                        }
                        onClick(label = if (isRussian) "Открыть предсказание" else "Reveal fortune") {
                            revealNow()
                            true
                        }
                    }
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            down.consume()
                            eraseAt(down.position, size.width.toFloat(), size.height.toFloat())
                            drag(down.id) { change ->
                                change.consume()
                                eraseAt(
                                    position = change.position,
                                    width = size.width.toFloat(),
                                    height = size.height.toFloat(),
                                )
                            }
                            if (!currentShown) {
                                persistMask()
                            }
                        }
                    }
                    .drawWithCache {
                        val w = size.width
                        val h = size.height
                        val foilBrush = Brush.linearGradient(
                            colors = palette.foilStops,
                            start = Offset.Zero,
                            end = Offset(w, h),
                        )
                        val sheenAlpha = if (palette.isLight) {
                            0.54f
                        } else {
                            0.14f + rarity.sheenLevel * 0.032f
                        }
                        val sheenBrush = Brush.linearGradient(
                            colors = listOf(
                                Color.Transparent,
                                palette.foilSheen.copy(alpha = sheenAlpha),
                                Color.Transparent,
                            ),
                            start = Offset.Zero,
                            end = Offset(w * 0.9f, h),
                        )
                        val hairColor = palette.foilText.copy(alpha = 0.055f)
                        val hairXStart = w * 0.06f
                        val hairXEnd = w * 0.94f
                        val hairDrop = h * 0.045f
                        val hairLines = Array(9) { idx ->
                            val y = h * (idx + 1) / 10f
                            Offset(hairXStart, y) to Offset(hairXEnd, y - hairDrop)
                        }
                        val showVein = palette.edition == NengajoEdition.KINTSUGI ||
                            rarity == OmikujiRarity.DAIDAIKICHI
                        val veinPath = if (showVein) {
                            Path().apply {
                                moveTo(0f, h * 0.76f)
                                quadraticTo(w * 0.28f, h * 0.42f, w * 0.56f, h * 0.56f)
                                quadraticTo(w * 0.78f, h * 0.66f, w, h * 0.22f)
                            }
                        } else {
                            null
                        }
                        val veinColor = if (palette.isLight) {
                            Color(0xFF9C6A16).copy(alpha = 0.36f)
                        } else {
                            Color(0xFFF8D686).copy(alpha = 0.44f)
                        }
                        val veinStroke = if (showVein) Stroke(width = 1.25.dp.toPx()) else null
                        val cellW = w / OMIKUJI_COLS
                        val cellH = h / OMIKUJI_ROWS
                        val clearRadius = max(cellW, cellH) * 0.74f
                        val hintX = w * 0.5f
                        val hintY = h * 0.5f + hintOffsetPx

                        onDrawBehind {
                            val count = erasedCount
                            val version = scratchMaskVersion
                            val liveSparks = sparks

                            // Edition-harmonised brushed metallic foil.
                            drawRect(brush = foilBrush)
                            drawRect(brush = sheenBrush)

                            // Hairline brushing (subtle, never "grey diagonal stripes").
                            for (line in hairLines) {
                                drawLine(
                                    color = hairColor,
                                    start = line.first,
                                    end = line.second,
                                    strokeWidth = 1f,
                                )
                            }

                            // Kintsugi vein for the legendary edition / highest rarity.
                            if (veinPath != null && veinStroke != null) {
                                drawPath(path = veinPath, color = veinColor, style = veinStroke)
                            }

                            // Hint lettering drawn on the foil, erased together with it.
                            drawIntoCanvas { canvas ->
                                canvas.nativeCanvas.drawText(hintText, hintX, hintY, hintPaint)
                            }

                            // Scratch holes batched into a single cached Path (1 GPU clear vs up to 160).
                            if (count > 0) {
                                if (clearPathCache.version != version || clearPathCache.w != w || clearPathCache.h != h) {
                                    clearPath.rewind()
                                    for (row in 0 until OMIKUJI_ROWS) {
                                        val cy = (row + 0.5f) * cellH
                                        for (col in 0 until OMIKUJI_COLS) {
                                            if (!erased[row * OMIKUJI_COLS + col]) continue
                                            val cx = (col + 0.5f) * cellW
                                            clearPath.addOval(
                                                Rect(
                                                    left = cx - clearRadius,
                                                    top = cy - clearRadius,
                                                    right = cx + clearRadius,
                                                    bottom = cy + clearRadius,
                                                ),
                                            )
                                        }
                                    }
                                    clearPathCache.version = version
                                    clearPathCache.w = w
                                    clearPathCache.h = h
                                }
                                drawPath(
                                    path = clearPath,
                                    color = Color.Transparent,
                                    blendMode = BlendMode.Clear,
                                )
                            }

                            // Metallic foil flakes shed under the finger (reuses a single Path).
                            for (spark in liveSparks) {
                                val alpha = (spark.life / spark.maxLife).coerceIn(0f, 1f)
                                val r = spark.size * (0.55f + 0.45f * alpha)
                                val x = spark.x
                                val y = spark.y
                                sparkPath.rewind()
                                sparkPath.moveTo(x, y - r)
                                sparkPath.lineTo(x + r * 0.34f, y - r * 0.34f)
                                sparkPath.lineTo(x + r, y)
                                sparkPath.lineTo(x + r * 0.34f, y + r * 0.34f)
                                sparkPath.lineTo(x, y + r)
                                sparkPath.lineTo(x - r * 0.34f, y + r * 0.34f)
                                sparkPath.lineTo(x - r, y)
                                sparkPath.lineTo(x - r * 0.34f, y - r * 0.34f)
                                sparkPath.close()
                                drawPath(
                                    path = sparkPath,
                                    color = foilSparkTones[spark.tone % foilSparkTones.size],
                                    alpha = alpha,
                                )
                            }
                        }
                    },
            )
        }
    }
}

private class ClearPathCache(
    var version: Int = -1,
    var w: Float = 0f,
    var h: Float = 0f,
)
