package eu.kanade.tachiyomi.ui.reader.viewer

import android.content.ComponentCallbacks2
import android.graphics.Bitmap
import eu.kanade.tachiyomi.ui.reader.setting.ReaderOklabMath
import kotlin.math.ceil
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.pow

/**
 * Per-page tonal and chroma statistics produced by [ReaderPageAnalyzer] in sRGB luminance
 * and paper-relative Oklab chroma space.
 */
internal data class PageColorStats(
    val autoBlackPoint: Float = 0f,
    val autoWhitePoint: Float = 1f,
    val medianLuma: Float = 0.5f,
    val p98Crel: Float = 0.05f,
    val fracHighCrel: Float = 0.05f,
    val vibranceScale: Float = 1f,
    val confidence: Float = 0f,
) {
    companion object {
        val NEUTRAL = PageColorStats()
    }
}

/**
 * Bounded LRU cache of [PageColorStats] keyed by `"$chapterId:$pageIndex:${if (cropBorders) 1 else 0}"`.
 */
internal object ReaderPageStatsCache {
    private const val MAX_ENTRIES = 128

    private val lock = Any()
    private val cache = object : LinkedHashMap<String, PageColorStats>(MAX_ENTRIES, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, PageColorStats>?): Boolean {
            return size > MAX_ENTRIES
        }
    }

    fun key(chapterId: Long?, pageIndex: Int, cropBorders: Boolean): String? {
        if (chapterId == null || chapterId < 0L) return null
        return "$chapterId:$pageIndex:${if (cropBorders) 1 else 0}"
    }

    fun get(key: String): PageColorStats? = synchronized(lock) { cache[key] }

    fun put(key: String, stats: PageColorStats) {
        synchronized(lock) {
            cache[key] = stats
        }
    }

    @Suppress("DEPRECATION")
    fun trimMemory(level: Int) {
        if (
            level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN ||
            level == ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL
        ) {
            clear()
        }
    }

    fun clear() {
        synchronized(lock) {
            cache.clear()
        }
    }
}

internal data class EffectiveLevels(
    val blackPoint: Float,
    val whitePoint: Float,
)

/**
 * Pure-Kotlin perceptual page analyzer and Android [Bitmap] sampler.
 *
 * - Histograms use **sRGB luma** (`0.2126R + 0.7152G + 0.0722B`), matching `TONE_COLOR_SHADER`.
 * - Monochrome detection uses **paper-relative Oklab chroma** `C_rel = hypot(a - aPaper, b - bPaper)`
 *   where `(aPaper, bPaper)` is the median chroma of bright pixels in `[p80, p97]` luma, so sepia
 *   and yellowed scans do not falsely trigger color boosting.
 */
internal object ReaderPageAnalyzer {
    private const val TARGET_SAMPLES_PER_AXIS = 64
    private const val MIN_ALPHA = 240
    private const val MIN_PAPER_PIXELS = 16
    private const val MIN_VALID_SAMPLES = 32
    private const val MIN_CONTRAST_SPAN = 0.05f
    private const val NIGHT_MEDIAN_LUMA = 0.25f
    private const val MAX_NIGHT_BP = 0.04f
    private const val MAX_AUTO_BP = 0.09f
    private const val MIN_AUTO_WP = 0.87f
    private const val MAX_AUTO_SHIFT = 0.10f
    private const val MAX_COMBINED_BP = 0.40f
    private const val MIN_LEVELS_SPAN = 0.48f
    private const val CREL_MONO_P98 = 0.030f
    private const val CREL_COLOR_P98 = 0.048f
    private const val CREL_HIGH_THRESHOLD = 0.045f
    private const val CREL_MONO_FRAC = 0.012f
    private const val CREL_COLOR_FRAC = 0.025f
    private const val CREL_HIST_SCALE = 1000f

    private val SRGB_TO_LINEAR = FloatArray(256) { i ->
        val c = i / 255f
        if (c <= 0.04045f) c / 12.92f else ((c + 0.055f) / 1.055f).pow(2.4f)
    }

    /**
     * Computes `sampleSize` targeting a short-edge floor of `>= 128px` (so tall Webtoon strips
     * like `720x15000` are never squashed to `6x128`).
     */
    fun computeAnalysisSampleSize(width: Int, height: Int, minShortEdge: Int = 128): Int {
        if (width <= 0 || height <= 0) return 1
        val floor = minShortEdge.coerceAtLeast(1)
        val shortEdge = min(width, height)
        var sample = 1
        while (shortEdge / (sample * 2) >= floor) {
            sample *= 2
        }
        return sample
    }

    /**
     * Analyzes an [ARGB_8888] software [Bitmap] via row-shifted bulk `getPixels` sampling.
     * Returns `null` if the bitmap is recycled, hardware-backed, or not `ARGB_8888`
     * (never runs tight chroma thresholds on `RGB_565` or `RGBA_F16` buffers).
     */
    fun analyzeBitmap(bitmap: Bitmap): PageColorStats? {
        if (bitmap.isRecycled) return null
        if (bitmap.config != Bitmap.Config.ARGB_8888) return null
        val w = bitmap.width
        val h = bitmap.height
        if (w <= 0 || h <= 0) return null

        val stepX = (w / TARGET_SAMPLES_PER_AXIS).coerceAtLeast(1)
        val stepY = (h / TARGET_SAMPLES_PER_AXIS).coerceAtLeast(1)
        val maxCols = ceil(w.toDouble() / stepX).toInt()
        val maxRows = ceil(h.toDouble() / stepY).toInt()
        val capacity = (maxCols * maxRows).coerceAtLeast(1)

        val rowBuf = IntArray(w)
        val lumas = FloatArray(capacity)
        val okL = FloatArray(capacity)
        val okA = FloatArray(capacity)
        val okB = FloatArray(capacity)
        var count = 0

        var rowIdx = 0
        var y = 0
        while (y < h) {
            if (bitmap.isRecycled) return null
            bitmap.getPixels(rowBuf, 0, w, 0, y, w, 1)
            val startX = (rowIdx * 7) % stepX
            var x = startX
            while (x < w && count < capacity) {
                val argb = rowBuf[x]
                val a = (argb ushr 24) and 0xFF
                if (a >= MIN_ALPHA) {
                    val r = (argb ushr 16) and 0xFF
                    val g = (argb ushr 8) and 0xFF
                    val b = argb and 0xFF
                    val luma = (0.2126f * r + 0.7152f * g + 0.0722f * b) / 255f
                    val lab = srgbBytesToOklab(r, g, b)
                    lumas[count] = luma
                    okL[count] = lab.l
                    okA[count] = lab.a
                    okB[count] = lab.b
                    count++
                }
                x += stepX
            }
            rowIdx++
            y += stepY
        }

        return analyzeSamples(lumas, okL, okA, okB, count)
    }

    /**
     * Convenience pure-Kotlin entrypoint for unit tests taking packed ARGB ints.
     */
    fun analyzeArgbPixels(pixels: IntArray): PageColorStats {
        val lumas = FloatArray(pixels.size)
        val okL = FloatArray(pixels.size)
        val okA = FloatArray(pixels.size)
        val okB = FloatArray(pixels.size)
        var count = 0
        for (argb in pixels) {
            val a = (argb ushr 24) and 0xFF
            if (a < MIN_ALPHA) continue
            val r = (argb ushr 16) and 0xFF
            val g = (argb ushr 8) and 0xFF
            val b = argb and 0xFF
            lumas[count] = (0.2126f * r + 0.7152f * g + 0.0722f * b) / 255f
            val lab = srgbBytesToOklab(r, g, b)
            okL[count] = lab.l
            okA[count] = lab.a
            okB[count] = lab.b
            count++
        }
        return analyzeSamples(lumas, okL, okA, okB, count)
    }

    /**
     * Monotonic, non-destructive composition of user manual levels with auto-levels anchors.
     *
     * Guaranteed invariant: when `strength == 0` or `confidence == 0`, returns `(userBp, userWp)`
     * verbatim — even when `userWp - userBp < 0.48f`.
     */
    fun composeLevels(
        userBp: Float,
        userWp: Float,
        stats: PageColorStats?,
        enabled: Boolean,
        strength: Float,
    ): EffectiveLevels {
        if (!enabled || stats == null || stats.confidence <= 0f || strength <= 0f) {
            return EffectiveLevels(blackPoint = userBp, whitePoint = userWp)
        }
        val s = (strength * stats.confidence).coerceIn(0f, 1f)
        val maxBpAdd = minOf(
            MAX_AUTO_SHIFT,
            (MAX_COMBINED_BP - userBp).coerceAtLeast(0f),
            (userWp - userBp - MIN_LEVELS_SPAN).coerceAtLeast(0f),
        )
        val bpDelta = (stats.autoBlackPoint - userBp).coerceAtLeast(0f) * s
        val effBp = userBp + bpDelta.coerceAtMost(maxBpAdd)

        val maxWpSub = minOf(
            MAX_AUTO_SHIFT,
            (userWp - effBp - MIN_LEVELS_SPAN).coerceAtLeast(0f),
        )
        val wpDelta = (userWp - stats.autoWhitePoint).coerceAtLeast(0f) * s
        val effWp = userWp - wpDelta.coerceAtMost(maxWpSub)

        return EffectiveLevels(blackPoint = effBp, whitePoint = effWp)
    }

    private fun analyzeSamples(
        lumas: FloatArray,
        okL: FloatArray,
        okA: FloatArray,
        okB: FloatArray,
        count: Int,
    ): PageColorStats {
        if (count < MIN_VALID_SAMPLES) {
            return PageColorStats.NEUTRAL
        }

        val lumaHist = IntArray(256)
        for (i in 0 until count) {
            val bin = (lumas[i] * 255f).toInt().coerceIn(0, 255)
            lumaHist[bin]++
        }

        val p2 = percentileFromHist(lumaHist, count, 0.02f)
        val p50 = percentileFromHist(lumaHist, count, 0.50f)
        val p80Bin = percentileFromHistRaw(lumaHist, count, 0.80f).toInt()
        val p97Bin = percentileFromHistRaw(lumaHist, count, 0.97f).toInt()
        val p98 = percentileFromHist(lumaHist, count, 0.98f)

        // Blank / solid page guard: do not stretch flat tones or classify blank sheets as mono.
        if (p98 - p2 < MIN_CONTRAST_SPAN) {
            return PageColorStats(
                autoBlackPoint = 0f,
                autoWhitePoint = 1f,
                medianLuma = p50,
                p98Crel = 0f,
                fracHighCrel = 0f,
                vibranceScale = 1f,
                confidence = 0f,
            )
        }

        // Paper-relative chroma anchor scaled by pixel luminance L / L_paper (chromaticity constancy):
        // sepia ink has the same hue as yellowed paper at lower L, so subtracting unscaled (a, b)
        // leaves a false residual proportional to paper tint. Compare by histogram bin so uniform
        // digital paper (where p80Bin == p97Bin) always captures every paper pixel.
        var paperCount = 0
        for (i in 0 until count) {
            val bin = (lumas[i] * 255f).toInt().coerceIn(0, 255)
            if (bin in p80Bin..p97Bin) paperCount++
        }
        val paperL: Float
        val paperA: Float
        val paperB: Float
        if (paperCount >= MIN_PAPER_PIXELS) {
            val pl = FloatArray(paperCount)
            val pa = FloatArray(paperCount)
            val pb = FloatArray(paperCount)
            var idx = 0
            for (i in 0 until count) {
                val bin = (lumas[i] * 255f).toInt().coerceIn(0, 255)
                if (bin in p80Bin..p97Bin) {
                    pl[idx] = okL[i]
                    pa[idx] = okA[i]
                    pb[idx] = okB[i]
                    idx++
                }
            }
            pl.sort()
            pa.sort()
            pb.sort()
            val mid = paperCount / 2
            paperL = pl[mid]
            paperA = pa[mid]
            paperB = pb[mid]
        } else {
            paperL = 1f
            paperA = 0f
            paperB = 0f
        }

        val cRelHist = IntArray(256)
        var highCount = 0
        for (i in 0 until count) {
            val scale = if (paperL > 0.05f) (okL[i] / paperL).coerceIn(0f, 1.5f) else 0f
            val cRel = hypot(okA[i] - paperA * scale, okB[i] - paperB * scale)
            val bin = (cRel * CREL_HIST_SCALE).toInt().coerceIn(0, 255)
            cRelHist[bin]++
            if (cRel > CREL_HIGH_THRESHOLD) {
                highCount++
            }
        }
        val p98Crel = percentileFromHistRaw(cRelHist, count, 0.98f) / CREL_HIST_SCALE
        val fracHighCrel = highCount.toFloat() / count.toFloat()

        // Explicit 2D fade: 0 = mono/sepia, 1 = color, smooth transition between thresholds.
        val tP98 = ((p98Crel - CREL_MONO_P98) / (CREL_COLOR_P98 - CREL_MONO_P98)).coerceIn(0f, 1f)
        val tFrac = ((fracHighCrel - CREL_MONO_FRAC) / (CREL_COLOR_FRAC - CREL_MONO_FRAC)).coerceIn(0f, 1f)
        val vibranceScale = maxOf(tP98, tFrac)

        // Night-scene guard: suppress white-point lift on dark pages.
        val autoBp: Float
        val autoWp: Float
        if (p50 < NIGHT_MEDIAN_LUMA) {
            autoBp = p2.coerceIn(0f, MAX_NIGHT_BP)
            autoWp = 1f
        } else {
            autoBp = p2.coerceIn(0f, MAX_AUTO_BP)
            autoWp = p98.coerceIn(MIN_AUTO_WP, 1f)
        }

        return PageColorStats(
            autoBlackPoint = autoBp,
            autoWhitePoint = autoWp,
            medianLuma = p50,
            p98Crel = p98Crel,
            fracHighCrel = fracHighCrel,
            vibranceScale = vibranceScale,
            confidence = 1f,
        )
    }

    private fun percentileFromHist(hist: IntArray, total: Int, fraction: Float): Float {
        return percentileFromHistRaw(hist, total, fraction) / 255f
    }

    private fun percentileFromHistRaw(hist: IntArray, total: Int, fraction: Float): Float {
        val target = (total * fraction).coerceAtLeast(1f)
        var acc = 0
        for (i in hist.indices) {
            acc += hist[i]
            if (acc >= target) return i.toFloat()
        }
        return (hist.lastIndex).toFloat()
    }

    private fun srgbBytesToOklab(r: Int, g: Int, b: Int): ReaderOklabMath.Oklab {
        val lr = SRGB_TO_LINEAR[r]
        val lg = SRGB_TO_LINEAR[g]
        val lb = SRGB_TO_LINEAR[b]
        val l = kotlin.math.cbrt(0.4122214708 * lr + 0.5363325363 * lg + 0.0514459929 * lb).toFloat()
        val m = kotlin.math.cbrt(0.2119034982 * lr + 0.6806995451 * lg + 0.1073969566 * lb).toFloat()
        val s = kotlin.math.cbrt(0.0883024619 * lr + 0.2817188376 * lg + 0.6299787005 * lb).toFloat()
        return ReaderOklabMath.Oklab(
            l = 0.2104542553f * l + 0.7936177850f * m - 0.0040720468f * s,
            a = 1.9779984951f * l - 2.4285922050f * m + 0.4505937099f * s,
            b = 0.0259040371f * l + 0.7827717662f * m - 0.8086757660f * s,
        )
    }
}

/**
 * Chapter-level Auto-Levels anchor tracker for Webtoon mode.
 *
 * Prevents horizontal brightness seams across split vertical panels and avoids contrast breathing:
 * - Holds identity (`null`) until a quorum of `min(4, totalPages)` valid pages is analyzed.
 * - Computes a confidence-weighted median anchor for `bp`, `wp`, and `medianLuma`.
 * - Locks the anchor per chapter and updates only if `4+` consecutive new pages drift by `> 0.08`.
 */
internal object WebtoonChapterLevelsTracker {
    private const val MAX_CHAPTERS = 16
    private const val DEFAULT_QUORUM = 4
    private const val DRIFT_THRESHOLD = 0.08f
    private const val DRIFT_STREAK_REQUIRED = 4
    private const val DRIFT_WINDOW_SIZE = 8
    private const val NIGHT_MEDIAN_LUMA = 0.25f
    private const val MAX_NIGHT_BP = 0.04f

    data class UpdateResult(
        val anchor: PageColorStats?,
        val changed: Boolean,
    )

    private class ChapterBucket(
        val samples: MutableMap<Int, PageColorStats> = LinkedHashMap(),
        var lockedAnchor: PageColorStats? = null,
        var driftStreak: Int = 0,
    )

    private val lock = Any()
    private val chapters = object : LinkedHashMap<Long, ChapterBucket>(MAX_CHAPTERS, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Long, ChapterBucket>?): Boolean {
            return size > MAX_CHAPTERS
        }
    }

    fun getAnchor(chapterId: Long?): PageColorStats? {
        if (chapterId == null || chapterId < 0L) return null
        return synchronized(lock) { chapters[chapterId]?.lockedAnchor }
    }

    fun record(
        chapterId: Long?,
        pageIndex: Int,
        stats: PageColorStats,
        totalPages: Int,
    ): UpdateResult {
        if (chapterId == null || chapterId < 0L || stats.confidence <= 0f) {
            return UpdateResult(anchor = getAnchor(chapterId), changed = false)
        }
        val quorum = minOf(DEFAULT_QUORUM, totalPages.coerceAtLeast(1))
        synchronized(lock) {
            val bucket = chapters.getOrPut(chapterId) { ChapterBucket() }
            val isNewPage = !bucket.samples.containsKey(pageIndex)
            bucket.samples[pageIndex] = stats

            val current = bucket.lockedAnchor
            if (current == null) {
                if (bucket.samples.size < quorum) {
                    return UpdateResult(anchor = null, changed = false)
                }
                val computed = computeWeightedMedianAnchor(bucket.samples.values)
                bucket.lockedAnchor = computed
                bucket.driftStreak = 0
                return UpdateResult(anchor = computed, changed = true)
            }

            if (isNewPage) {
                val drifted =
                    kotlin.math.abs(stats.autoBlackPoint - current.autoBlackPoint) > DRIFT_THRESHOLD ||
                        kotlin.math.abs(stats.autoWhitePoint - current.autoWhitePoint) > DRIFT_THRESHOLD
                if (drifted) {
                    bucket.driftStreak++
                    if (bucket.driftStreak >= DRIFT_STREAK_REQUIRED) {
                        val recentWindow = bucket.samples.values.toList().takeLast(DRIFT_WINDOW_SIZE)
                        val computed = computeWeightedMedianAnchor(recentWindow)
                        bucket.lockedAnchor = computed
                        bucket.driftStreak = 0
                        val anchorChanged =
                            kotlin.math.abs(computed.autoBlackPoint - current.autoBlackPoint) > 0.005f ||
                                kotlin.math.abs(computed.autoWhitePoint - current.autoWhitePoint) > 0.005f
                        return UpdateResult(anchor = computed, changed = anchorChanged)
                    }
                } else {
                    bucket.driftStreak = 0
                }
            }

            return UpdateResult(anchor = current, changed = false)
        }
    }

    @Suppress("DEPRECATION")
    fun trimMemory(level: Int) {
        if (
            level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN ||
            level == ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL
        ) {
            clear()
        }
    }

    fun clear() {
        synchronized(lock) {
            chapters.clear()
        }
    }

    private fun computeWeightedMedianAnchor(samples: Collection<PageColorStats>): PageColorStats {
        val bp = weightedMedian(samples) { it.autoBlackPoint to it.confidence }
        val wp = weightedMedian(samples) { it.autoWhitePoint to it.confidence }
        val p50 = weightedMedian(samples) { it.medianLuma to it.confidence }
        val (safeBp, safeWp) = if (p50 < NIGHT_MEDIAN_LUMA) {
            bp.coerceIn(0f, MAX_NIGHT_BP) to 1f
        } else {
            bp.coerceIn(0f, 0.09f) to wp.coerceIn(0.87f, 1f)
        }
        return PageColorStats(
            autoBlackPoint = safeBp,
            autoWhitePoint = safeWp,
            medianLuma = p50,
            // Webtoon v1 keeps autoMonoDetect disabled; vibranceScale stays 1f.
            vibranceScale = 1f,
            confidence = 1f,
        )
    }

    private fun weightedMedian(
        samples: Collection<PageColorStats>,
        extractor: (PageColorStats) -> Pair<Float, Float>,
    ): Float {
        val pairs = samples.map(extractor).filter { it.second > 0f }.sortedBy { it.first }
        if (pairs.isEmpty()) return 0f
        val totalWeight = pairs.sumOf { it.second.toDouble() }
        val half = totalWeight * 0.5
        var acc = 0.0
        for ((value, weight) in pairs) {
            acc += weight.toDouble()
            if (acc >= half) return value
        }
        return pairs.last().first
    }
}
