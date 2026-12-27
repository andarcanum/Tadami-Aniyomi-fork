package eu.kanade.presentation.seasonal.winter.rewind

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.compose.ui.graphics.toArgb
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

object WinterRewindLicenseExporter {

    private const val WIDTH = 720
    private const val HEIGHT = 900

    suspend fun saveLicensePng(
        context: Context,
        snapshot: WinterRewindSnapshot,
        rank: WinterRewindRankInfo,
        editionName: String,
        rarityLabel: String,
        rankTitle: String,
        brandLabel: String,
        licenseWord: String,
        mood: WinterRewindExportMood,
        palette: WinterRewindPalette,
    ): Boolean = withContext(Dispatchers.Default) {
        val appContext = context.applicationContext ?: context
        val bitmap = try {
            drawLicenseBitmap(
                snapshot = snapshot,
                rank = rank,
                editionName = editionName,
                rarityLabel = rarityLabel,
                rankTitle = rankTitle,
                brandLabel = brandLabel,
                licenseWord = licenseWord,
                mood = mood,
                palette = palette,
            )
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: OutOfMemoryError) {
            return@withContext false
        } catch (_: Throwable) {
            return@withContext false
        }

        try {
            val fileName = "tadami_license_${snapshot.year}_${rank.tier.name.lowercase()}.png"
            withContext(Dispatchers.IO) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val values = ContentValues().apply {
                        put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                        put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                        put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Tadami")
                        put(MediaStore.Images.Media.IS_PENDING, 1)
                    }
                    val resolver = appContext.contentResolver
                    val uri =
                        resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                            ?: return@withContext false
                    val ok = resolver.openOutputStream(uri)?.use { out ->
                        bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                    } ?: false
                    values.clear()
                    values.put(MediaStore.Images.Media.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                    ok
                } else {
                    val dir = File(appContext.cacheDir, "shared_postcards").apply { mkdirs() }
                    val file = File(dir, fileName)
                    FileOutputStream(file).use { out ->
                        bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                    }
                }
            }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Throwable) {
            false
        } finally {
            if (!bitmap.isRecycled) bitmap.recycle()
        }
    }

    private fun drawLicenseBitmap(
        snapshot: WinterRewindSnapshot,
        rank: WinterRewindRankInfo,
        editionName: String,
        rarityLabel: String,
        rankTitle: String,
        brandLabel: String,
        licenseWord: String,
        mood: WinterRewindExportMood,
        palette: WinterRewindPalette,
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val (bgColor, inkColor, mutedColor) = resolveExportMoodColors(mood)
        val licPal = resolveLicensePalette(rank.tier, palette)
        val isEInk = mood == WinterRewindExportMood.EINK
        val paperColor = palette.licensePaper.toArgb()
        val frameInk = if (isEInk) inkColor else licPal.frameInk.toArgb()

        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.color = bgColor
        canvas.drawRect(0f, 0f, WIDTH.toFloat(), HEIGHT.toFloat(), paint)

        val cardW = 430f
        val cardH = 648f
        val cardX = (WIDTH - cardW) / 2f
        val cardY = 96f

        paint.textAlign = Paint.Align.CENTER
        paint.color = mutedColor
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        paint.textSize = 18f
        canvas.drawText(editionName.uppercase(), WIDTH / 2f, cardY - 24f, paint)

        val outerRect = RectF(cardX, cardY, cardX + cardW, cardY + cardH)
        paint.shader = if (isEInk) {
            null
        } else {
            LinearGradient(
                cardX,
                cardY,
                cardX + cardW,
                cardY + cardH,
                intArrayOf(licPal.rimStart.toArgb(), licPal.rimMid.toArgb(), licPal.rimEnd.toArgb()),
                null,
                Shader.TileMode.CLAMP,
            )
        }
        paint.color = paperColor
        canvas.drawRoundRect(outerRect, 28f, 28f, paint)
        paint.shader = null
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 4f
        paint.color = frameInk
        canvas.drawRoundRect(outerRect, 28f, 28f, paint)
        paint.style = Paint.Style.FILL

        val rim = 14f
        val ix = cardX + rim
        val iy = cardY + rim
        val iw = cardW - rim * 2f
        val ih = cardH - rim * 2f
        val innerRect = RectF(ix, iy, ix + iw, iy + ih)
        val clipPath = Path().apply { addRoundRect(innerRect, 18f, 18f, Path.Direction.CW) }
        canvas.save()
        canvas.clipPath(clipPath)

        val topH = ih * 0.56f
        paint.color = frameInk
        canvas.drawRect(ix, iy, ix + iw, iy + topH, paint)

        val embX = ix + 14f
        val embY = iy + 14f
        val embW = iw - 28f
        val embH = topH - 96f
        paint.color = paperColor
        canvas.drawRect(embX, embY, embX + embW, embY + embH, paint)

        paint.color = frameInk
        paint.textSize = 18f
        paint.textAlign = Paint.Align.LEFT
        canvas.drawText(rank.tier.stars, embX + 14f, embY + 28f, paint)
        paint.textAlign = Paint.Align.RIGHT
        canvas.drawText(snapshot.year.toString(), embX + embW - 14f, embY + 28f, paint)

        // Tadami geometric monogram
        val sx = embX + embW / 2f - 140f
        val sy = embY + embH / 2f - 86f
        canvas.save()
        canvas.translate(sx, sy)
        canvas.scale(2f, 2f)
        paint.color = frameInk
        val pillar = Path().apply {
            moveTo(12f, 12f)
            lineTo(128f, 12f)
            lineTo(128f, 22f)
            lineTo(112f, 22f)
            lineTo(112f, 82f)
            lineTo(99f, 82f)
            lineTo(99f, 22f)
            lineTo(41f, 22f)
            lineTo(41f, 82f)
            lineTo(28f, 82f)
            lineTo(28f, 22f)
            lineTo(12f, 22f)
            close()
        }
        canvas.drawPath(pillar, paint)
        canvas.drawRect(12f, 76f, 46f, 84f, paint)
        canvas.drawRect(94f, 76f, 128f, 84f, paint)
        val gem = Path().apply {
            moveTo(70f, 22f)
            lineTo(92f, 52f)
            lineTo(70f, 84f)
            lineTo(48f, 52f)
            close()
        }
        paint.color = if (isEInk) frameInk else licPal.gem.toArgb()
        canvas.drawPath(gem, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2.5f
        paint.color = frameInk
        canvas.drawPath(gem, paint)
        paint.style = Paint.Style.FILL
        canvas.restore()

        val stY = embY + embH + 10f
        val stH = 58f
        paint.color = paperColor
        canvas.drawRect(embX, stY, embX + embW, stY + stH, paint)
        paint.color = frameInk
        for (k in 0 until 8) {
            val lh = stH * (1f - k * 0.11f)
            val lx = embX + 4f + k * 7f
            val rx = embX + embW - 6f - k * 7f
            canvas.drawRect(lx, stY + stH - lh, lx + 2f, stY + stH, paint)
            canvas.drawRect(rx, stY + stH - lh, rx + 2f, stY + stH, paint)
        }
        paint.textAlign = Paint.Align.CENTER
        paint.textSize = 18f
        canvas.drawText(licenseWord, ix + iw / 2f, stY + 26f, paint)
        canvas.drawText(brandLabel, ix + iw / 2f, stY + 48f, paint)

        val lowY = iy + topH
        val lowH = ih - topH
        paint.shader = if (isEInk) {
            null
        } else {
            LinearGradient(
                ix,
                lowY,
                ix + iw,
                lowY,
                intArrayOf(
                    licPal.metalStart.toArgb(),
                    licPal.metalMid1.toArgb(),
                    licPal.metalMid2.toArgb(),
                    licPal.metalEnd.toArgb(),
                ),
                floatArrayOf(0f, 0.42f, 0.53f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        paint.color = paperColor
        canvas.drawRect(ix, lowY, ix + iw, lowY + lowH, paint)
        paint.shader = null

        val nbX = ix + 16f
        val nbY = lowY + 14f
        val nbW = iw - 32f
        val nbH = 44f
        paint.color = paperColor
        canvas.drawRect(nbX, nbY, nbX + nbW, nbY + nbH, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2.5f
        paint.color = frameInk
        canvas.drawRect(nbX, nbY, nbX + nbW, nbY + nbH, paint)
        paint.style = Paint.Style.FILL
        paint.textAlign = Paint.Align.LEFT
        paint.textSize = 20f
        canvas.drawText(snapshot.nickname.ifBlank { brandLabel }, nbX + 12f, nbY + 29f, paint)

        val rTag = rank.tier.code
        paint.textSize = 16f
        val rw = paint.measureText(rTag) + 16f
        canvas.drawRect(nbX + nbW - rw - 8f, nbY + 8f, nbX + nbW - 8f, nbY + 36f, paint)
        paint.color = paperColor
        paint.textAlign = Paint.Align.CENTER
        canvas.drawText(rTag, nbX + nbW - 8f - rw / 2f, nbY + 28f, paint)

        paint.textAlign = Paint.Align.LEFT
        paint.color = frameInk
        paint.textSize = 22f
        canvas.drawText(rankTitle.take(26), nbX, nbY + 84f, paint)
        paint.typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        paint.textSize = 17f
        val isRu = java.util.Locale.getDefault().language.equals("ru", ignoreCase = true)
        val hoursUnit = if (isRu) "ч" else "h"
        val daysUnit = if (isRu) "дн" else "d"
        val formatUnit = if (isRu) {
            "${snapshot.mediaShares.size} из 3 форматов"
        } else {
            "${snapshot.mediaShares.size} of 3 formats"
        }
        canvas.drawText(
            "${formatRewindInt(snapshot.hoursCount, isRu)} $hoursUnit · " +
                "${formatRewindInt(snapshot.activeDays, isRu)} $daysUnit · ${snapshot.longestStreak} $daysUnit",
            nbX,
            nbY + 118f,
            paint,
        )
        canvas.drawText("#1 · ${snapshot.top5.firstOrNull()?.title.orEmpty().take(24)}", nbX, nbY + 148f, paint)
        canvas.drawText("$formatUnit · ${snapshot.year}", nbX, nbY + 178f, paint)

        canvas.restore()
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 3f
        paint.color = frameInk
        canvas.drawRoundRect(innerRect, 18f, 18f, paint)
        paint.style = Paint.Style.FILL

        val fy = cardY + cardH + 54f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        paint.textAlign = Paint.Align.CENTER
        paint.color = inkColor
        paint.textSize = 20f
        val hrs4 = snapshot.hoursCount.coerceAtLeast(0).toString().padStart(4, '0')
        canvas.drawText("№ ${snapshot.year} $hrs4 ${rank.serialSuffix}", WIDTH / 2f, fy, paint)
        paint.color = mutedColor
        paint.textSize = 17f
        canvas.drawText("$brandLabel · $rarityLabel · ${snapshot.year}", WIDTH / 2f, fy + 30f, paint)
        return bitmap
    }
}
