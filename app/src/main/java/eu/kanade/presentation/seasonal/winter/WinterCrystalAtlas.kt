package eu.kanade.presentation.seasonal.winter

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * The three crisp 6-pointed snowflake archetypes packed into the winter atlas.
 *
 * The atlas is a single `128 px`-tall strip of three `128 px` cells stored as white
 * alpha-bearing `ARGB_8888` sprites so callers can tint them per theme with crisp
 * bilinear filtering (`FilterQuality.Medium`).
 */
enum class WinterCrystalArchetype(val cellIndex: Int) {
    /** Feathery six-arm stellar dendrite with three pairs of V-branches. */
    Dendrite(0),

    /** Airy six-arm star-fern snowflake with bisecting ice needles. */
    FacetedPlate(1),

    /** Crisp delicate six-pointed ice-star snowflake with single V-forks. */
    OpticalDiamond(2),
}

/**
 * App-scoped, lazily built snowflake atlas: `384 x 128` [Bitmap.Config.ARGB_8888] (~196 KB).
 *
 * The bitmap is rasterised once per process and reused by every snow overlay and wake
 * emitter, so snow rendering never allocates or uploads a texture per particle or frame.
 */
object WinterCrystalAtlas {
    const val CELL_SIZE_PX = 128
    const val CELL_COUNT = 3
    const val WIDTH_PX = CELL_SIZE_PX * CELL_COUNT
    const val HEIGHT_PX = CELL_SIZE_PX
    const val BYTE_COUNT = WIDTH_PX * HEIGHT_PX * 4

    private const val CELL_CENTER = CELL_SIZE_PX / 2f

    private val atlas: ImageBitmap by lazy(LazyThreadSafetyMode.SYNCHRONIZED) { buildAtlas() }

    fun image(): ImageBitmap = atlas

    private fun buildAtlas(): ImageBitmap {
        val bitmap = Bitmap.createBitmap(WIDTH_PX, HEIGHT_PX, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        WinterCrystalArchetype.entries.forEach { archetype ->
            canvas.save()
            canvas.translate((archetype.cellIndex * CELL_SIZE_PX).toFloat(), 0f)
            when (archetype) {
                WinterCrystalArchetype.Dendrite -> drawDendrite(canvas)
                WinterCrystalArchetype.FacetedPlate -> drawFacetedPlate(canvas)
                WinterCrystalArchetype.OpticalDiamond -> drawOpticalDiamond(canvas)
            }
            canvas.restore()
        }
        return bitmap.asImageBitmap()
    }

    private fun strokePaint(widthPx: Float, alpha: Int): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        style = Paint.Style.STROKE
        strokeWidth = widthPx
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        this.alpha = alpha.coerceIn(0, 255)
    }

    private fun drawHollowHexRing(canvas: Canvas, cx: Float, cy: Float, radius: Float, paint: Paint) {
        val path = Path().apply {
            for (i in 0 until 6) {
                val angle = i * (PI / 3.0) - PI / 2.0
                val x = cx + cos(angle).toFloat() * radius
                val y = cy + sin(angle).toFloat() * radius
                if (i == 0) moveTo(x, y) else lineTo(x, y)
            }
            close()
        }
        canvas.drawPath(path, paint)
    }

    /** Feathery 6-arm stellar dendrite with 3 pairs of angled V-branches and hollow hex core. */
    private fun drawDendrite(canvas: Canvas) {
        val cx = CELL_CENTER
        val cy = CELL_CENTER
        val armLength = 52f
        val six = PI / 3.0
        val mainPaint = strokePaint(widthPx = 3.6f, alpha = 245)
        val branchFractions = floatArrayOf(0.36f, 0.60f, 0.82f)
        val branchLengths = floatArrayOf(20f, 15f, 9f)
        val branchPaints = arrayOf(
            strokePaint(widthPx = 2.6f, alpha = 230),
            strokePaint(widthPx = 2.2f, alpha = 215),
            strokePaint(widthPx = 1.8f, alpha = 200),
        )

        for (i in 0 until 6) {
            val angle = i * six - PI / 2.0
            val dirX = cos(angle).toFloat()
            val dirY = sin(angle).toFloat()
            val startX = cx + dirX * 10f
            val startY = cy + dirY * 10f
            canvas.drawLine(startX, startY, cx + dirX * armLength, cy + dirY * armLength, mainPaint)

            for (b in branchFractions.indices) {
                val bx = cx + dirX * armLength * branchFractions[b]
                val by = cy + dirY * armLength * branchFractions[b]
                for (side in intArrayOf(-1, 1)) {
                    val branchAngle = angle + side * six
                    canvas.drawLine(
                        bx,
                        by,
                        bx + cos(branchAngle).toFloat() * branchLengths[b],
                        by + sin(branchAngle).toFloat() * branchLengths[b],
                        branchPaints[b],
                    )
                }
            }
        }
        drawHollowHexRing(canvas, cx, cy, 10f, strokePaint(widthPx = 2.0f, alpha = 225))
    }

    /** Airy 6-arm star-fern snowflake with 2 pairs of twigs, 6 bisecting needles, and hollow hex core. */
    private fun drawFacetedPlate(canvas: Canvas) {
        val cx = CELL_CENTER
        val cy = CELL_CENTER
        val armLength = 48f
        val six = PI / 3.0
        val mainPaint = strokePaint(widthPx = 3.2f, alpha = 240)
        val twigFractions = floatArrayOf(0.42f, 0.72f)
        val twigLengths = floatArrayOf(14f, 10f)
        val twigPaints = arrayOf(
            strokePaint(widthPx = 2.3f, alpha = 220),
            strokePaint(widthPx = 1.9f, alpha = 205),
        )
        val needlePaint = strokePaint(widthPx = 2.0f, alpha = 195)

        for (i in 0 until 6) {
            val angle = i * six - PI / 2.0
            val dirX = cos(angle).toFloat()
            val dirY = sin(angle).toFloat()
            canvas.drawLine(cx + dirX * 7f, cy + dirY * 7f, cx + dirX * armLength, cy + dirY * armLength, mainPaint)

            for (t in twigFractions.indices) {
                val bx = cx + dirX * armLength * twigFractions[t]
                val by = cy + dirY * armLength * twigFractions[t]
                for (side in intArrayOf(-1, 1)) {
                    val twigAngle = angle + side * (PI / 3.1)
                    canvas.drawLine(
                        bx,
                        by,
                        bx + cos(twigAngle).toFloat() * twigLengths[t],
                        by + sin(twigAngle).toFloat() * twigLengths[t],
                        twigPaints[t],
                    )
                }
            }

            val midAngle = angle + six * 0.5
            val midX = cos(midAngle).toFloat()
            val midY = sin(midAngle).toFloat()
            canvas.drawLine(cx + midX * 6f, cy + midY * 6f, cx + midX * 22f, cy + midY * 22f, needlePaint)
        }
        drawHollowHexRing(canvas, cx, cy, 7f, strokePaint(widthPx = 1.9f, alpha = 220))
    }

    /** Crisp delicate 6-pointed ice-star snowflake with single V-forks and tiny hollow hex core. */
    private fun drawOpticalDiamond(canvas: Canvas) {
        val cx = CELL_CENTER
        val cy = CELL_CENTER
        val armLength = 44f
        val six = PI / 3.0
        val mainPaint = strokePaint(widthPx = 3.0f, alpha = 240)
        val forkPaint = strokePaint(widthPx = 2.2f, alpha = 220)

        for (i in 0 until 6) {
            val angle = i * six - PI / 2.0
            val dirX = cos(angle).toFloat()
            val dirY = sin(angle).toFloat()
            canvas.drawLine(cx + dirX * 5.5f, cy + dirY * 5.5f, cx + dirX * armLength, cy + dirY * armLength, mainPaint)

            val bx = cx + dirX * armLength * 0.58f
            val by = cy + dirY * armLength * 0.58f
            for (side in intArrayOf(-1, 1)) {
                val forkAngle = angle + side * six
                canvas.drawLine(
                    bx,
                    by,
                    bx + cos(forkAngle).toFloat() * 13f,
                    by + sin(forkAngle).toFloat() * 13f,
                    forkPaint,
                )
            }
        }
        drawHollowHexRing(canvas, cx, cy, 5.5f, strokePaint(widthPx = 1.8f, alpha = 220))
    }
}

/**
 * Draws one tinted cell of [WinterCrystalAtlas].
 *
 * @param topLeft top-left corner of the destination square in draw-scope pixels.
 * @param sizePx destination edge length; the 96 px cell is resampled to this size.
 * @param tint colour applied through [ColorFilter.tint] (the atlas stores alpha only).
 */
fun DrawScope.drawCrystalSprite(
    archetype: WinterCrystalArchetype,
    topLeft: Offset,
    sizePx: Float,
    tint: Color,
    alpha: Float = 1f,
    rotationDegrees: Float = 0f,
    tiltScaleY: Float = 1f,
    cachedColorFilter: ColorFilter? = null,
) {
    val safeAlpha = alpha.coerceIn(0f, 1f)
    if (safeAlpha <= 0.001f || sizePx <= 0.5f) return

    val dstSize = sizePx.roundToInt().coerceAtLeast(1)
    val safeTilt = tiltScaleY.coerceIn(0.32f, 1f)
    val dstH = (dstSize * safeTilt).roundToInt().coerceAtLeast(1)
    val half = sizePx / 2f
    val center = Offset(topLeft.x + half, topLeft.y + half)
    val dstOffset = IntOffset(
        (center.x - dstSize / 2f).roundToInt(),
        (center.y - dstH / 2f).roundToInt(),
    )
    val image = WinterCrystalAtlas.image()
    val filter = cachedColorFilter ?: ColorFilter.tint(color = tint, blendMode = BlendMode.SrcIn)

    rotate(degrees = rotationDegrees, pivot = center) {
        drawImage(
            image = image,
            srcOffset = IntOffset(archetype.cellIndex * WinterCrystalAtlas.CELL_SIZE_PX, 0),
            srcSize = IntSize(WinterCrystalAtlas.CELL_SIZE_PX, WinterCrystalAtlas.CELL_SIZE_PX),
            dstOffset = dstOffset,
            dstSize = IntSize(dstSize, dstH),
            alpha = safeAlpha,
            colorFilter = filter,
            filterQuality = FilterQuality.Medium,
        )
    }
}
