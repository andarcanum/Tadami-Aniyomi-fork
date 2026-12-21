package eu.kanade.presentation.seasonal.winter

import android.app.Activity
import android.content.ClipData
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.FileProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate

/** Two postcard moods: your own recap or a warm greeting for a friend. */
enum class PostcardExportMode {
    /** "Мои итоги" — stats, rarity, fortune, 2026 recap. */
    MY_YEAR,

    /** "Поздравить друга" — a New Year greeting with one of four wishes. */
    GREET_FRIEND,
}

/**
 * All data needed to paint a 1080x1350 Nengajō postcard. Build it once and reuse
 * it for the preview and for saving / sharing, so the previewed PNG is exactly
 * the exported PNG.
 */
@Immutable
data class PostcardExportRequest(
    val edition: NengajoEdition,
    val rarity: OmikujiRarity,
    val stats: WinterReaderStats,
    val fortuneIndex: Int,
    val mode: PostcardExportMode = PostcardExportMode.MY_YEAR,
    val friendWishIndex: Int = 0,
    val year: Int = resolveWinterYearForSeason(LocalDate.now()),
    val isLight: Boolean = false,
    val isAmoled: Boolean = false,
    val isEInk: Boolean = false,
    val isEInkColor: Boolean = false,
    val ownerName: String? = null,
    val isRussian: Boolean = isWinterRussianDefaultLocale(),
)

/** Result of a save/share operation; nothing throws out to the UI. */
sealed interface WinterPostcardResult {
    /** API 29+: PNG written to the Gallery through MediaStore. */
    data class Saved(val uri: Uri) : WinterPostcardResult

    /**
     * The PNG is ready in the FileProvider cache. On API 26-28 this is also what
     * "Сохранить" returns (use the chooser to send the card to the Gallery).
     */
    data class ShareRequired(val intent: Intent, val uri: Uri) : WinterPostcardResult

    /** Rendering or writing failed; [message] is ready for a toast. */
    data class Failed(val message: String) : WinterPostcardResult
}

/**
 * Collector "Gallery Print" postcard exporter (1080x1350 PNG).
 *
 * Composition mirrors the v7.2 prototype:
 * - full-bleed 4:5 artwork with a clean upper 52 % breathing window,
 * - an edition-tinted lower scrim that keeps typography crisp,
 * - a vermilion rotated Hanko seal,
 * - 26-68 px legible typography with StaticLayout wrapping / ellipsis,
 * - CJK fallback for 賀正 / 大吉 (and the enum's own hanko glyphs),
 * - proper Russian pluralisation (or the warm newcomer ribbon at 0 chapters),
 * - a crisp 2-zone B&W / Colour print on E-Ink (no gradients, no banding).
 */
object WinterPostcardExporter {

    const val WIDTH = 1080
    const val HEIGHT = 1350

    /** Cache folder granted to the existing FileProvider (`provider_paths.xml` cache-path "."). */
    const val SHARE_DIR = "shared_postcards"

    fun fileName(year: Int): String = "tadami_nengajo_$year.png"

    /** Renders the PNG bitmap on [Dispatchers.Default]; never throws. */
    suspend fun renderBitmap(context: Context, request: PostcardExportRequest): Bitmap? =
        withContext(Dispatchers.Default) {
            try {
                drawPostcard(context.applicationContext ?: context, request)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: OutOfMemoryError) {
                null
            } catch (_: Throwable) {
                null
            }
        }

    /**
     * Saves to the Gallery on API 29+ (MediaStore + IS_PENDING), or returns a
     * ready chooser intent on API 26-28 (where saving without a storage permission
     * is not possible). The caller must recycle the bitmap - this method does.
     */
    suspend fun saveToGallery(context: Context, request: PostcardExportRequest): WinterPostcardResult {
        val appContext = context.applicationContext ?: context
        val name = fileName(request.year)
        val isRussian = request.isRussian
        val bitmap = renderBitmap(appContext, request)
            ?: return WinterPostcardResult.Failed(
                if (isRussian) "Не удалось нарисовать открытку" else "Could not render postcard",
            )
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                return withContext(Dispatchers.IO) {
                    saveToMediaStore(appContext, bitmap, name, isRussian)
                }
            }
            val file = withContext(Dispatchers.IO) {
                writeBitmapToCache(appContext, bitmap, name)
            } ?: return WinterPostcardResult.Failed(
                if (isRussian) "Не удалось сохранить файл открытки" else "Could not save postcard file",
            )
            val uri = shareUri(appContext, file)
            return WinterPostcardResult.ShareRequired(
                intent = buildShareIntent(appContext, uri, isRussian),
                uri = uri,
            )
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: OutOfMemoryError) {
            return WinterPostcardResult.Failed(
                if (isRussian) "Недостаточно памяти для открытки" else "Not enough memory for postcard",
            )
        } catch (_: Throwable) {
            return WinterPostcardResult.Failed(
                if (isRussian) "Не удалось сохранить открытку" else "Could not save postcard",
            )
        } finally {
            if (!bitmap.isRecycled) bitmap.recycle()
        }
    }

    /**
     * Writes the PNG into `cacheDir/shared_postcards/<name>` and returns a chooser
     * intent backed by the existing `${packageName}.provider` FileProvider.
     */
    suspend fun prepareShare(context: Context, request: PostcardExportRequest): WinterPostcardResult {
        val appContext = context.applicationContext ?: context
        val name = fileName(request.year)
        val isRussian = request.isRussian
        val bitmap = renderBitmap(appContext, request)
            ?: return WinterPostcardResult.Failed(
                if (isRussian) "Не удалось нарисовать открытку" else "Could not render postcard",
            )
        try {
            val file = withContext(Dispatchers.IO) {
                writeBitmapToCache(appContext, bitmap, name)
            } ?: return WinterPostcardResult.Failed(
                if (isRussian) "Не удалось сохранить файл открытки" else "Could not save postcard file",
            )
            val uri = shareUri(appContext, file)
            return WinterPostcardResult.ShareRequired(
                intent = buildShareIntent(appContext, uri, isRussian),
                uri = uri,
            )
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: OutOfMemoryError) {
            return WinterPostcardResult.Failed(
                if (isRussian) "Недостаточно памяти для открытки" else "Not enough memory for postcard",
            )
        } catch (_: Throwable) {
            return WinterPostcardResult.Failed(
                if (isRussian) "Не удалось подготовить открытку" else "Could not prepare postcard",
            )
        } finally {
            if (!bitmap.isRecycled) bitmap.recycle()
        }
    }

    /** Best-effort launch of the chooser returned by [prepareShare]/[saveToGallery]. */
    fun launchShare(context: Context, intent: Intent): Boolean = try {
        context.startActivity(intent)
        true
    } catch (_: Throwable) {
        false
    }

    private fun shareUri(context: Context, file: File): Uri = FileProvider.getUriForFile(
        context,
        "${context.packageName}.provider",
        file,
    )

    private fun buildShareIntent(context: Context, uri: Uri, isRussian: Boolean): Intent {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newRawUri("nengajo", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val title = if (isRussian) "Поделиться открыткой" else "Share postcard"
        return Intent.createChooser(send, title).apply {
            if (context !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun saveToMediaStore(
        context: Context,
        bitmap: Bitmap,
        name: String,
        isRussian: Boolean,
    ): WinterPostcardResult {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, name)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Tadami")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val collection = MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val uri = resolver.insert(collection, values)
            ?: return WinterPostcardResult.Failed(
                if (isRussian) "Галерея недоступна" else "Gallery unavailable",
            )
        return try {
            val stream = resolver.openOutputStream(uri)
                ?: throw IllegalStateException(
                    if (isRussian) "Нет потока для записи" else "No output stream",
                )
            stream.use { out ->
                if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) {
                    throw IllegalStateException(
                        if (isRussian) "Не удалось закодировать PNG" else "Could not encode PNG",
                    )
                }
            }
            val finished = ContentValues().apply {
                put(MediaStore.Images.Media.IS_PENDING, 0)
            }
            resolver.update(uri, finished, null, null)
            WinterPostcardResult.Saved(uri)
        } catch (_: Throwable) {
            runCatching { resolver.delete(uri, null, null) }
            WinterPostcardResult.Failed(
                if (isRussian) "Не удалось сохранить в галерею" else "Could not save to gallery",
            )
        }
    }

    private fun writeBitmapToCache(context: Context, bitmap: Bitmap, name: String): File? = try {
        val directory = File(context.cacheDir, SHARE_DIR).apply { mkdirs() }
        val file = File(directory, name)
        FileOutputStream(file).use { out ->
            if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) {
                return null
            }
        }
        file
    } catch (_: Throwable) {
        null
    }

    // ---------------------------------------------------------------------
    // Drawing
    // ---------------------------------------------------------------------

    private fun drawPostcard(context: Context, request: PostcardExportRequest): Bitmap {
        val isRussian = request.isRussian
        val palette = winterNengajoPalette(
            edition = request.edition,
            isLight = request.isLight,
            isEInk = request.isEInk,
            isEInkColor = request.isEInkColor,
            isAmoled = request.isAmoled,
            isRussian = isRussian,
        )
        val year = request.year
        var art: Bitmap? = null
        val bitmap = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
        try {
            val canvas = Canvas(bitmap)
            canvas.drawColor(palette.surface.toArgb())
            art = decodeEditionArt(context, request.edition)

            val artPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            if (request.isEInk) {
                artPaint.colorFilter = ColorMatrixColorFilter(inkColorMatrix(request.isEInkColor))
            }

            if (art != null) {
                if (request.isEInk) {
                    // Two-zone print: artwork sits in a crisp framed window.
                    drawCover(canvas, art, 44f, 44f, 992f, 620f, alignY = 0f, paint = artPaint)
                } else {
                    drawCover(canvas, art, 0f, 0f, WIDTH.toFloat(), HEIGHT.toFloat(), alignY = 0f, paint = artPaint)
                }
            } else if (!request.isEInk) {
                drawFallbackGradient(canvas, palette, request.isLight)
            }

            if (request.isEInk) {
                val frame = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = palette.title.toArgb()
                    style = Paint.Style.STROKE
                    strokeWidth = 3f
                }
                canvas.drawRect(44f, 44f, 1036f, 1306f, frame)
                canvas.drawLine(44f, 664f, 1036f, 664f, frame)
            } else if (art != null) {
                drawArtworkScrim(canvas, palette)
            }

            drawHanko(canvas, request.edition, palette)

            if (request.mode == PostcardExportMode.GREET_FRIEND) {
                drawGreetFriend(canvas, request, palette, year)
            } else {
                drawMyYear(canvas, request, palette, year)
            }
            return bitmap
        } catch (throwable: Throwable) {
            if (!bitmap.isRecycled) bitmap.recycle()
            throw throwable
        } finally {
            val importedArt = art
            if (importedArt != null && !importedArt.isRecycled) importedArt.recycle()
        }
    }

    private fun decodeEditionArt(context: Context, edition: NengajoEdition): Bitmap? = try {
        val options = BitmapFactory.Options().apply {
            inScaled = false
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        BitmapFactory.decodeResource(context.resources, edition.drawableRes, options)
    } catch (_: Throwable) {
        null
    }

    private fun inkColorMatrix(isEInkColor: Boolean): ColorMatrix {
        val matrix = ColorMatrix()
        if (isEInkColor) {
            matrix.setSaturation(0.86f)
            val contrast = ColorMatrix(
                floatArrayOf(
                    1.06f, 0f, 0f, 0f, 0f,
                    0f, 1.06f, 0f, 0f, 0f,
                    0f, 0f, 1.06f, 0f, 0f,
                    0f, 0f, 0f, 1f, 0f,
                ),
            )
            matrix.postConcat(contrast)
        } else {
            // Black-and-white e-ink: grayscale with slightly lifted mid-tones.
            matrix.setSaturation(0f)
            val contrast = ColorMatrix(
                floatArrayOf(
                    1.22f, 0f, 0f, 0f, 6f,
                    0f, 1.22f, 0f, 0f, 6f,
                    0f, 0f, 1.22f, 0f, 6f,
                    0f, 0f, 0f, 1f, 0f,
                ),
            )
            matrix.postConcat(contrast)
        }
        return matrix
    }

    private fun drawFallbackGradient(canvas: Canvas, palette: WinterNengajoPalette, isLight: Boolean) {
        val top = palette.scrim
        val middle = if (isLight) {
            Color(
                red = (top.red * 0.88f + 0.12f),
                green = (top.green * 0.88f + 0.12f),
                blue = (top.blue * 0.88f + 0.12f),
            )
        } else {
            Color(red = top.red * 0.72f, green = top.green * 0.72f, blue = top.blue * 0.72f)
        }
        val bottom = Color(
            red = middle.red * 0.78f,
            green = middle.green * 0.78f,
            blue = middle.blue * 0.78f,
        )
        val paint = Paint().apply {
            shader = LinearGradient(
                0f,
                0f,
                0f,
                HEIGHT.toFloat(),
                intArrayOf(top.toArgb(), middle.toArgb(), bottom.toArgb()),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, WIDTH.toFloat(), HEIGHT.toFloat(), paint)
    }

    private fun drawArtworkScrim(canvas: Canvas, palette: WinterNengajoPalette) {
        val base = palette.scrim
        val colors = intArrayOf(
            base.copy(alpha = 0.06f).toArgb(),
            base.copy(alpha = 0f).toArgb(),
            base.copy(alpha = 0.72f).toArgb(),
            base.copy(alpha = 0.94f).toArgb(),
            base.copy(alpha = 0.99f).toArgb(),
        )
        val positions = floatArrayOf(0f, 0.42f, 0.53f, 0.63f, 1f)
        val paint = Paint().apply {
            shader = LinearGradient(
                0f,
                0f,
                0f,
                HEIGHT.toFloat(),
                colors,
                positions,
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, WIDTH.toFloat(), HEIGHT.toFloat(), paint)
    }

    private fun drawCover(
        canvas: Canvas,
        bitmap: Bitmap,
        dx: Float,
        dy: Float,
        dw: Float,
        dh: Float,
        alignY: Float,
        paint: Paint,
    ) {
        val iw = bitmap.width
        val ih = bitmap.height
        if (iw <= 0 || ih <= 0) return
        val srcAspect = iw.toFloat() / ih.toFloat()
        val dstAspect = dw / dh
        var sx = 0f
        var sy = 0f
        var sw = iw.toFloat()
        var sh = ih.toFloat()
        if (srcAspect > dstAspect) {
            sw = ih * dstAspect
            sx = (iw - sw) * 0.5f
        } else {
            sh = iw / dstAspect
            sy = (ih - sh) * alignY
        }
        val source = Rect(
            sx.toInt(),
            sy.toInt(),
            (sx + sw).toInt().coerceAtMost(iw),
            (sy + sh).toInt().coerceAtMost(ih),
        )
        val destination = Rect(
            dx.toInt(),
            dy.toInt(),
            (dx + dw).toInt(),
            (dy + dh).toInt(),
        )
        canvas.drawBitmap(bitmap, source, destination, paint)
    }

    private fun drawHanko(canvas: Canvas, edition: NengajoEdition, palette: WinterNengajoPalette) {
        canvas.save()
        canvas.translate(972f, 616f)
        canvas.rotate(-4f)
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.hankoBg.toArgb()
            style = Paint.Style.FILL
        }
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.hankoBorder.toArgb()
            style = Paint.Style.STROKE
            strokeWidth = 3f
        }
        canvas.drawRect(-30f, -52f, 30f, 52f, fill)
        canvas.drawRect(-30f, -52f, 30f, 52f, stroke)

        val glyph = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.hankoText.toArgb()
            textSize = 34f
            textAlign = Paint.Align.CENTER
        }
        applyWinterTypeface(glyph, edition.hankoTop + edition.hankoBottom, serif = true, bold = true)
        drawGlyphCentered(canvas, edition.hankoTop, 0f, -21f, glyph)
        drawGlyphCentered(canvas, edition.hankoBottom, 0f, 21f, glyph)
        canvas.restore()
    }

    private fun drawMyYear(
        canvas: Canvas,
        request: PostcardExportRequest,
        palette: WinterNengajoPalette,
        year: Int,
    ) {
        val stats = request.stats
        val serif = !palette.isEInk
        val muted = palette.muted
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = (if (palette.isEInk) palette.title else palette.divider).toArgb()
            style = Paint.Style.STROKE
            strokeWidth = 2f
        }

        val isRussian = request.isRussian
        drawCenteredLayout(
            canvas = canvas,
            text = if (isRussian) {
                "Итоги ${year - 1} · ${palette.editionName}"
            } else {
                "${year - 1} Recap · ${palette.editionName}"
            },
            top = 716f,
            width = 940f,
            paint = winterTextPaint(28f, palette.accent, serif = false, bold = true),
            maxLines = 1,
        )

        drawCenteredLayout(
            canvas = canvas,
            text = winterYearTitle(stats, isRussian = isRussian),
            top = 752f,
            width = 900f,
            paint = winterTextPaint(58f, palette.title, serif = serif, bold = true),
            maxLines = 2,
            extraLineSpacing = 2f,
        )

        drawCenteredLayout(
            canvas = canvas,
            text = winterYearSubtitle(stats, isRussian = isRussian),
            top = 900f,
            width = 900f,
            paint = winterTextPaint(27f, muted, serif = false, bold = false),
            maxLines = 1,
        )
        val highlightParts = buildList {
            if (stats.readerArchetype.isNotBlank()) add(stats.readerArchetype)
            if (stats.totalHours > 0) add(if (isRussian) "${stats.totalHours} ч" else "${stats.totalHours}h")
            if (stats.marathonDayLabel.isNotBlank()) {
                val peakWord = if (isRussian) "пик" else "peak"
                val marathonText = if (stats.marathonDayCount > 0) {
                    "$peakWord ${stats.marathonDayLabel}: ${stats.marathonDayCount}"
                } else {
                    "$peakWord ${stats.marathonDayLabel}"
                }
                add(marathonText)
            }
        }
        var cursorY = 1082f
        if (highlightParts.isNotEmpty()) {
            val h = drawCenteredLayout(
                canvas = canvas,
                text = highlightParts.joinToString(" · "),
                top = cursorY,
                width = 920f,
                paint = winterTextPaint(22f, palette.muted, serif = false, bold = true),
                maxLines = 1,
            )
            cursorY += h + 14f
        } else {
            cursorY = 1094f
        }

        canvas.drawLine(96f, 948f, 984f, 948f, linePaint)
        canvas.drawLine(96f, 1072f, 984f, 1072f, linePaint)

        if (stats.chaptersAndEpisodes > 0) {
            val labels = winterStatLabels(stats, isRussian = isRussian)
            val numberPaint = winterTextPaint(66f, palette.accent, serif = false, bold = true).apply {
                textAlign = Paint.Align.CENTER
            }
            val labelPaint = winterTextPaint(26f, muted, serif = false, bold = false).apply {
                textAlign = Paint.Align.CENTER
            }
            val statsRows = listOf(
                stats.titlesCount.toString() to labels.titles,
                stats.chaptersAndEpisodes.toString() to labels.chapters,
                stats.longestStreak.toString() to labels.streak,
            )
            statsRows.forEachIndexed { index, (value, label) ->
                val centerX = 244f + index * 296f
                canvas.drawText(value, centerX, 1014f, numberPaint)
                canvas.drawText(label, centerX, 1050f, labelPaint)
            }
            canvas.drawLine(392f, 962f, 392f, 1054f, linePaint)
            canvas.drawLine(688f, 962f, 688f, 1054f, linePaint)
        } else {
            drawCenteredLayout(
                canvas = canvas,
                text = if (isRussian) {
                    "Первая глава $year года ждёт"
                } else {
                    "The first chapter of $year awaits"
                },
                top = 966f,
                width = 900f,
                paint = winterTextPaint(38f, palette.accent, serif = serif, bold = true),
                maxLines = 1,
            )
            drawCenteredLayout(
                canvas = canvas,
                text = if (isRussian) {
                    "Откройте любую историю — зимний сезон только начинается"
                } else {
                    "Open any story — the winter season is just beginning"
                },
                top = 1016f,
                width = 900f,
                paint = winterTextPaint(26f, muted, serif = false, bold = false),
                maxLines = 1,
            )
        }

        val rankText = omikujiRarityTitle(request.rarity, isRussian = isRussian)
        val rankPaint = winterTextPaint(
            sizePx = 27f,
            color = palette.rarityColor(request.rarity),
            serif = false,
            bold = true,
        )
        // 大吉 / 大大吉 come from the CJK fallback chain when the sans family lacks them.
        applyWinterTypeface(rankPaint, rankText, serif = false, bold = true)
        val rankHeight = drawCenteredLayout(
            canvas = canvas,
            text = rankText,
            top = cursorY,
            width = 940f,
            paint = rankPaint,
            maxLines = 1,
        )
        cursorY += rankHeight + 10f

        val fortune = omikujiFortune(request.rarity, request.fortuneIndex, year, isRussian = isRussian)
        if (fortune.isNotBlank()) {
            val fortuneHeight = drawCenteredLayout(
                canvas = canvas,
                text = if (isRussian) "«$fortune»" else "“$fortune”",
                top = cursorY,
                width = 890f,
                paint = winterTextPaint(26f, palette.body, serif = false, bold = false),
                maxLines = 3,
                extraLineSpacing = 3f,
            )
            cursorY += fortuneHeight + 18f
        } else {
            cursorY += 18f
        }

        val footerTop = maxOf(1276f, cursorY).coerceAtMost(1302f)
        drawCenteredLayout(
            canvas = canvas,
            text = winterFooterLine(year, isRussian = isRussian),
            top = footerTop,
            width = 940f,
            paint = winterTextPaint(25f, muted, serif = false, bold = false),
            maxLines = 1,
        )
    }

    private fun drawGreetFriend(
        canvas: Canvas,
        request: PostcardExportRequest,
        palette: WinterNengajoPalette,
        year: Int,
    ) {
        val isRussian = request.isRussian
        val serif = !palette.isEInk
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = (if (palette.isEInk) palette.title else palette.divider).toArgb()
            style = Paint.Style.STROKE
            strokeWidth = 2f
        }

        drawCenteredLayout(
            canvas = canvas,
            text = if (isRussian) {
                "Нэнгадзё $year · ${palette.editionName}"
            } else {
                "Nengajō $year · ${palette.editionName}"
            },
            top = 716f,
            width = 940f,
            paint = winterTextPaint(28f, palette.accent, serif = false, bold = true),
            maxLines = 1,
        )

        drawCenteredLayout(
            canvas = canvas,
            text = winterNewYearGreeting(year, isRussian = isRussian),
            top = 760f,
            width = 940f,
            paint = winterTextPaint(68f, palette.title, serif = serif, bold = true),
            maxLines = 2,
            extraLineSpacing = 2f,
        )

        canvas.drawLine(300f, 948f, 780f, 948f, linePaint)

        val wish = winterFriendWish(request.friendWishIndex, year, isRussian = isRussian)
        drawCenteredLayout(
            canvas = canvas,
            text = if (isRussian) "«$wish»" else "“$wish”",
            top = 978f,
            width = 860f,
            paint = winterTextPaint(34f, palette.body, serif = false, bold = false),
            maxLines = 4,
            extraLineSpacing = 10f,
        )

        val owner = request.ownerName?.trim().orEmpty()
        val signature = if (isRussian) {
            if (owner.isNotEmpty()) "С теплом, $owner" else "С теплом · Tadami"
        } else {
            if (owner.isNotEmpty()) "Warmly, $owner" else "Warmly · Tadami"
        }
        drawCenteredLayout(
            canvas = canvas,
            text = signature,
            top = 1200f,
            width = 900f,
            paint = winterTextPaint(30f, palette.accent, serif = serif, bold = true),
            maxLines = 1,
        )

        drawCenteredLayout(
            canvas = canvas,
            text = winterFooterLine(year, isRussian = isRussian),
            top = 1264f,
            width = 940f,
            paint = winterTextPaint(26f, palette.muted, serif = false, bold = false),
            maxLines = 1,
        )
    }

    // ---------------------------------------------------------------------
    // Text helpers
    // ---------------------------------------------------------------------

    private fun winterTextPaint(sizePx: Float, color: Color, serif: Boolean, bold: Boolean): TextPaint =
        TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = sizePx
            this.color = color.toArgb()
            typeface =
                Typeface.create(if (serif) "serif" else "sans-serif", if (bold) Typeface.BOLD else Typeface.NORMAL)
        }

    /**
     * Android's font fallback chain covers Cyrillic, Latin and CJK. As an extra
     * guard for 賀正 / 大吉 on vendor ROMs, switch to sans-serif if the chosen
     * serif family has no glyph for the first CJK code point.
     */
    private fun applyWinterTypeface(paint: Paint, text: String, serif: Boolean, bold: Boolean) {
        val style = if (bold) Typeface.BOLD else Typeface.NORMAL
        val primary = Typeface.create(if (serif) "serif" else "sans-serif", style)
        paint.typeface = primary
        val cjk = text.firstOrNull { it.code >= 0x2E80 }?.toString() ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !paint.hasGlyph(cjk)) {
            paint.typeface = Typeface.create("sans-serif", style)
        }
    }

    /** Draws a glyph centred both horizontally and vertically around (cx, cy). */
    private fun drawGlyphCentered(canvas: Canvas, text: String, cx: Float, cy: Float, paint: Paint) {
        val metrics = paint.fontMetrics
        val baseline = cy - (metrics.ascent + metrics.descent) / 2f
        canvas.drawText(text, cx, baseline, paint)
    }

    private fun drawCenteredLayout(
        canvas: Canvas,
        text: String,
        top: Float,
        width: Float,
        paint: TextPaint,
        maxLines: Int,
        extraLineSpacing: Float = 0f,
    ): Int {
        if (text.isEmpty()) return 0
        val builder = StaticLayout.Builder
            .obtain(text, 0, text.length, paint, width.toInt())
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setIncludePad(false)
            .setLineSpacing(extraLineSpacing, 1f)
            .setMaxLines(maxLines.coerceAtLeast(1))
            .setEllipsize(TextUtils.TruncateAt.END)
            .setEllipsizedWidth(width.toInt())
        val layout = builder.build()
        canvas.save()
        canvas.translate((WIDTH - width) / 2f, top)
        layout.draw(canvas)
        canvas.restore()
        return layout.height
    }
}
