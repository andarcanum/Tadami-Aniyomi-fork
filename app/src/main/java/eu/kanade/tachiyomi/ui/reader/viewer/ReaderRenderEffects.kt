package eu.kanade.tachiyomi.ui.reader.viewer

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import android.view.View
import android.view.ViewGroup
import androidx.annotation.RequiresApi
import androidx.annotation.VisibleForTesting
import eu.kanade.tachiyomi.ui.reader.setting.PackedLutAtlas
import eu.kanade.tachiyomi.ui.reader.setting.ReaderLutAtlasBuilder
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import kotlin.math.roundToInt

/**
 * Shared holder for reader AGSL [RenderEffect]s on Android 13+.
 * Supports both base global settings and bounded per-page variants driven by [PageColorStats]
 * (Auto-Levels + paper-relative monochrome Vibrance suppression in Pager mode), plus instant
 * [compareBypass] for Hold-to-Compare.
 */
internal object ReaderRenderEffects {
    internal data class GlobalConfig(
        val sharpeningVal: Float = 0f,
        val denoiseVal: Float = 0f,
        val debandVal: Float = 0f,
        val binarizationVal: Float = 0f,
        val whitePointVal: Float = 0f,
        val gammaContrastVal: Float = 0f,
        val blackPointVal: Float = 0f,
        val vibranceVal: Float = 0f,
        val warmthVal: Float = 0f,
        val protectSkin: Boolean = true,
        val ditherEnabled: Boolean = false,
        val autoLevelsEnabled: Boolean = false,
        val autoLevelsStrength: Float = 0.5f,
        val autoMonoDetectEnabled: Boolean = false,
        val isWebtoon: Boolean = false,
        val isEInk: Boolean = false,
        val hasSeriesColorOverride: Boolean = false,
        val lutId: String = "",
        val lutStrength: Float = 0f,
    ) {
        val effectiveAutoLevels: Boolean
            get() = autoLevelsEnabled && !isEInk && binarizationVal <= 0f

        // Webtoon v1 keeps autoMonoDetect Pager-only so split color panels never mismatch across strips.
        val effectiveAutoMono: Boolean
            get() = autoMonoDetectEnabled &&
                !isWebtoon &&
                !isEInk &&
                !hasSeriesColorOverride &&
                binarizationVal <= 0f &&
                vibranceVal > 0f

        val shouldAnalyzePages: Boolean
            get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                !isEInk &&
                binarizationVal <= 0f &&
                (autoLevelsEnabled || (!isWebtoon && autoMonoDetectEnabled && !hasSeriesColorOverride))
    }

    internal data class EffectKey(
        val bpStep: Int,
        val wpStep: Int,
        val vibScaleStep: Int,
    )

    private class BuiltEffects(
        val full: RenderEffect?,
        val fling: RenderEffect?,
    )

    private const val EFFECT_CACHE_MAX_SIZE = 24
    private const val LEVEL_QUANT_STEP = 0.025f
    private const val VIBRANCE_QUANT_STEP = 0.10f

    private val cacheLock = Any()
    private val effectCache = object : LinkedHashMap<EffectKey, BuiltEffects>(EFFECT_CACHE_MAX_SIZE, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<EffectKey, BuiltEffects>?): Boolean {
            return size > EFFECT_CACHE_MAX_SIZE
        }
    }

    @Volatile
    private var globalConfig: GlobalConfig = GlobalConfig()

    @Volatile
    private var configuredEffect: Any? = null

    @Volatile
    private var flingEffect: Any? = null

    @Volatile
    private var flingPaused: Boolean = false

    @Volatile
    private var compareBypass: Boolean = false

    @Volatile
    private var isFlingDirtyAnchor: Boolean = false

    private class LoadedLut(
        val id: String,
        val size: Int,
        val cols: Int,
        val domainMin: FloatArray,
        val domainMax: FloatArray,
        val bitmap: Bitmap,
        val shader: BitmapShader,
    )

    @Volatile
    private var activeLut: LoadedLut? = null

    @Volatile
    private var webtoonContainerRef: java.lang.ref.WeakReference<View>? = null

    @Volatile
    private var activeWebtoonStats: PageColorStats? = null

    @Volatile
    private var activeWebtoonIsHdr: Boolean = false

    fun setWebtoonContainer(container: View?) {
        webtoonContainerRef = container?.let { java.lang.ref.WeakReference(it) }
    }

    fun updateWebtoonContext(
        stats: PageColorStats?,
        isHdr: Boolean = activeWebtoonIsHdr,
        applyImmediately: Boolean = true,
    ) {
        activeWebtoonStats = stats
        activeWebtoonIsHdr = isHdr
        if (applyImmediately && globalConfig.isWebtoon) {
            applyWebtoonContainerEffect()
        }
    }

    fun updateWebtoonHdr(isHdr: Boolean) {
        if (activeWebtoonIsHdr == isHdr) return
        activeWebtoonIsHdr = isHdr
        if (globalConfig.isWebtoon) {
            applyWebtoonContainerEffect()
        }
    }

    private fun applyWebtoonContainerEffect() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val container = webtoonContainerRef?.get() ?: return
        val effect = resolveEffectFor(
            stats = activeWebtoonStats,
            isHdr = activeWebtoonIsHdr,
        ) as? RenderEffect
        container.setRenderEffect(effect)
    }

    fun setActiveLut(id: String, atlas: PackedLutAtlas?) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        if (id.isBlank() || atlas == null) {
            if (activeLut != null) {
                activeLut = null
                synchronized(cacheLock) { effectCache.clear() }
            }
            return
        }
        if (activeLut?.id == id) return
        val bitmap = ReaderLutAtlasBuilder.toBitmap(atlas)
        val shader = BitmapShader(bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
            filterMode = BitmapShader.FILTER_MODE_LINEAR
        }
        activeLut = LoadedLut(
            id = id,
            size = atlas.size,
            cols = atlas.cols,
            domainMin = atlas.domainMin,
            domainMax = atlas.domainMax,
            bitmap = bitmap,
            shader = shader,
        )
        synchronized(cacheLock) { effectCache.clear() }
    }

    fun getActiveLutId(): String? = activeLut?.id

    internal val isFlingPaused: Boolean
        get() = flingPaused

    val currentEffect: Any?
        get() = if (compareBypass) {
            null
        } else if (flingPaused) {
            flingEffect
        } else {
            configuredEffect
        }

    internal val currentConfig: GlobalConfig
        get() = globalConfig

    internal val isCompareBypassed: Boolean
        get() = compareBypass

    fun update(
        sharpeningVal: Float,
        denoiseVal: Float,
        debandVal: Float = 0f,
        binarizationVal: Float,
        whitePointVal: Float = 0f,
        gammaContrastVal: Float = 0f,
        blackPointVal: Float = 0f,
        vibranceVal: Float = 0f,
        warmthVal: Float = 0f,
        protectSkin: Boolean = true,
        ditherEnabled: Boolean = false,
        autoLevelsEnabled: Boolean = false,
        autoLevelsStrength: Float = 0.5f,
        autoMonoDetectEnabled: Boolean = false,
        isWebtoon: Boolean = false,
        isEInk: Boolean = false,
        hasSeriesColorOverride: Boolean = false,
        lutId: String = "",
        lutStrength: Float = 0f,
    ): Boolean {
        val next = GlobalConfig(
            sharpeningVal = sharpeningVal,
            denoiseVal = denoiseVal,
            debandVal = debandVal,
            binarizationVal = binarizationVal,
            whitePointVal = whitePointVal,
            gammaContrastVal = gammaContrastVal,
            blackPointVal = blackPointVal,
            vibranceVal = vibranceVal,
            warmthVal = warmthVal,
            protectSkin = protectSkin,
            ditherEnabled = ditherEnabled,
            autoLevelsEnabled = autoLevelsEnabled,
            autoLevelsStrength = autoLevelsStrength,
            autoMonoDetectEnabled = autoMonoDetectEnabled,
            isWebtoon = isWebtoon,
            isEInk = isEInk,
            hasSeriesColorOverride = hasSeriesColorOverride,
            lutId = lutId,
            lutStrength = lutStrength,
        )
        val becameAnalysisEnabled = !globalConfig.shouldAnalyzePages && next.shouldAnalyzePages
        val configChanged = globalConfig != next
        globalConfig = next

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (configChanged) {
                synchronized(cacheLock) {
                    effectCache.clear()
                }
            }
            val baseKey = computeEffectKey(next, stats = null, isHdr = false)
            val built = getOrBuildEffects(next, baseKey, stats = null, isHdr = false)
            configuredEffect = built.full
            flingEffect = built.fling
        } else {
            synchronized(cacheLock) {
                effectCache.clear()
            }
            configuredEffect = null
            flingEffect = null
        }
        return becameAnalysisEnabled
    }

    internal fun computeEffectKey(
        config: GlobalConfig,
        stats: PageColorStats?,
        isHdr: Boolean,
    ): EffectKey {
        val userBp = (config.blackPointVal * 0.35f).coerceIn(0f, 0.40f)
        val userWp = (1f - config.whitePointVal * 0.45f).coerceIn(userBp + 0.10f, 1f)
        val effectiveLevels = ReaderPageAnalyzer.composeLevels(
            userBp = userBp,
            userWp = userWp,
            stats = if (isHdr) null else stats,
            enabled = config.effectiveAutoLevels,
            strength = config.autoLevelsStrength,
        )
        val vibScale = if (!isHdr && config.effectiveAutoMono && stats != null) {
            stats.vibranceScale.coerceIn(0f, 1f)
        } else {
            1f
        }
        return EffectKey(
            bpStep = (effectiveLevels.blackPoint / LEVEL_QUANT_STEP).roundToInt(),
            wpStep = (effectiveLevels.whitePoint / LEVEL_QUANT_STEP).roundToInt(),
            vibScaleStep = (vibScale / VIBRANCE_QUANT_STEP).roundToInt().coerceIn(0, 10),
        )
    }

    fun resolveEffectFor(
        stats: PageColorStats?,
        isHdr: Boolean = false,
    ): Any? {
        if (compareBypass) return null
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return currentEffect
        val config = globalConfig
        if (stats == null || isHdr || (!config.effectiveAutoLevels && !config.effectiveAutoMono)) {
            return if (flingPaused) flingEffect else configuredEffect
        }
        val key = computeEffectKey(config, stats, isHdr = false)
        val built = getOrBuildEffects(config, key, stats, isHdr = false)
        return if (flingPaused) built.fling else built.full
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private fun getOrBuildEffects(
        config: GlobalConfig,
        key: EffectKey,
        stats: PageColorStats?,
        isHdr: Boolean,
    ): BuiltEffects {
        synchronized(cacheLock) {
            effectCache[key]?.let { return it }
        }
        val userBp = (config.blackPointVal * 0.35f).coerceIn(0f, 0.40f)
        val userWp = (1f - config.whitePointVal * 0.45f).coerceIn(userBp + 0.10f, 1f)
        val effLevels = ReaderPageAnalyzer.composeLevels(
            userBp = userBp,
            userWp = userWp,
            stats = if (isHdr) null else stats,
            enabled = config.effectiveAutoLevels,
            strength = config.autoLevelsStrength,
        )
        val vibScale = if (!isHdr && config.effectiveAutoMono && stats != null) {
            stats.vibranceScale.coerceIn(0f, 1f)
        } else {
            1f
        }
        val built = runCatching {
            Api33.buildNormalized(
                sharpeningVal = config.sharpeningVal,
                denoiseVal = config.denoiseVal,
                debandVal = config.debandVal,
                binarizationVal = config.binarizationVal,
                blackPoint = effLevels.blackPoint,
                whitePoint = effLevels.whitePoint,
                gammaContrastVal = config.gammaContrastVal,
                vibranceVal = config.vibranceVal * vibScale,
                warmthVal = config.warmthVal,
                protectSkin = config.protectSkin,
                ditherEnabled = config.ditherEnabled,
                lut = activeLut?.takeIf {
                    it.id == config.lutId && config.lutStrength > 0.001f && !config.isEInk
                },
                lutStrength = config.lutStrength,
            )
        }.getOrElse { error ->
            logcat(LogPriority.ERROR, error) { "Failed to build reader AGSL RenderEffect chain" }
            BuiltEffects(full = null, fling = null)
        }
        synchronized(cacheLock) {
            effectCache[key] = built
        }
        return built
    }

    fun markWebtoonAnchorDirty() {
        isFlingDirtyAnchor = true
    }

    fun setFlingPaused(paused: Boolean, root: View) {
        if (flingPaused == paused) return
        flingPaused = paused
        if (!paused && isFlingDirtyAnchor) {
            isFlingDirtyAnchor = false
        }
        if (compareBypass) return
        if (globalConfig.isWebtoon) {
            applyWebtoonContainerEffect()
        } else {
            applyToHierarchy(root, requestAnalysis = false)
        }
    }

    fun setCompareBypass(bypass: Boolean, root: View?) {
        if (compareBypass == bypass) return
        compareBypass = bypass
        if (root != null) {
            applyToHierarchy(root, requestAnalysis = false)
        }
    }

    fun clear() {
        synchronized(cacheLock) {
            effectCache.clear()
        }
        globalConfig = GlobalConfig()
        configuredEffect = null
        flingEffect = null
        flingPaused = false
        compareBypass = false
        isFlingDirtyAnchor = false
        activeLut = null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            webtoonContainerRef?.get()?.setRenderEffect(null)
        }
        webtoonContainerRef = null
        activeWebtoonStats = null
        activeWebtoonIsHdr = false
    }

    @VisibleForTesting
    internal fun setEffectsForTest(configured: Any?, fling: Any?) {
        configuredEffect = configured
        flingEffect = fling
    }

    @VisibleForTesting
    internal fun setFlingPausedForTest(paused: Boolean) {
        flingPaused = paused
    }

    @VisibleForTesting
    internal fun setCompareBypassForTest(bypass: Boolean) {
        compareBypass = bypass
    }

    @VisibleForTesting
    internal fun cacheSizeForTest(): Int = synchronized(cacheLock) { effectCache.size }

    @VisibleForTesting
    internal fun hasDistinctFlingEffect(): Boolean = configuredEffect !== flingEffect

    fun applyToHierarchy(root: View, requestAnalysis: Boolean = false) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        if (globalConfig.isWebtoon) {
            applyWebtoonContainerEffect()
            clearPageEffectsAndRequestAnalysis(root, requestAnalysis = requestAnalysis)
            return
        }
        if (root is ReaderPageImageView) {
            root.refreshPageRenderEffect()
            if (requestAnalysis) {
                root.requestColorAnalysisIfNeeded()
            }
            return
        }
        if (root is ViewGroup) {
            for (i in 0 until root.childCount) {
                applyToHierarchy(root.getChildAt(i), requestAnalysis = requestAnalysis)
            }
        }
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private fun clearPageEffectsAndRequestAnalysis(root: View, requestAnalysis: Boolean) {
        if (root is ReaderPageImageView) {
            root.applyPageRenderEffect(null)
            if (requestAnalysis) {
                root.requestColorAnalysisIfNeeded()
            }
            return
        }
        if (root is ViewGroup) {
            for (i in 0 until root.childCount) {
                clearPageEffectsAndRequestAnalysis(root.getChildAt(i), requestAnalysis = requestAnalysis)
            }
        }
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private object Api33 {
        // Contrast-Adaptive Luma Sharpening (CAS-inspired): sharpens scanned text & soft lineart
        // while suppressing ringing halos on high-contrast panel borders and preserving chroma hues.
        // Optional IGN dithering is fused into this tail shader when Sharpen is the final tonal pass.
        private const val SHARPEN_SHADER = """
            uniform shader inputShader;
            uniform float sharpness;
            uniform float dither;

            float ignNoise(float2 coords) {
                float n = fract(52.9829189 * fract(dot(coords, float2(0.06711056, 0.00583715))));
                return (n - 0.5) / 255.0;
            }

            half4 main(float2 coords) {
                half4 center = inputShader.eval(coords);
                half3 left = inputShader.eval(coords + float2(-1.0, 0.0)).rgb;
                half3 right = inputShader.eval(coords + float2(1.0, 0.0)).rgb;
                half3 top = inputShader.eval(coords + float2(0.0, -1.0)).rgb;
                half3 bottom = inputShader.eval(coords + float2(0.0, 1.0)).rgb;

                const half3 lumaW = half3(0.2126, 0.7152, 0.0722);
                float lC = dot(center.rgb, lumaW);
                float lL = dot(left, lumaW);
                float lR = dot(right, lumaW);
                float lT = dot(top, lumaW);
                float lB = dot(bottom, lumaW);

                float minL = min(lC, min(min(lL, lR), min(lT, lB)));
                float maxL = max(lC, max(max(lL, lR), max(lT, lB)));
                float contrast = maxL - minL;

                float amp = sqrt(clamp(min(minL, 1.0 - maxL) / max(maxL, 0.001), 0.0, 1.0));
                float edgeGate = smoothstep(0.02, 0.08, contrast);
                float weight = -amp * edgeGate * (sharpness * 0.22);

                float sharpenedL = (lC + (lL + lR + lT + lB) * weight) / (1.0 + 4.0 * weight);
                // Tightened automatic anti-ringing margin (no separate dehalo toggle).
                float margin = 0.04 * sharpness;
                float delta = clamp(sharpenedL, minL - margin, maxL + margin) - lC;
                float3 outRgb = clamp(float3(center.rgb) + float3(delta), float3(0.0), float3(1.0));
                if (dither > 0.5 && center.a > 0.0001) {
                    outRgb = clamp(outRgb + float3(ignNoise(coords)), float3(0.0), float3(1.0));
                }
                return half4(outRgb, center.a);
            }
        """

        // Edge-preserving Gaussian bilateral filter with optional soft radial jittered debanding
        // (performed after bilateral smoothing, using per-tap smoothstep weights — never a hard
        // maxDiff cutoff that would draw new contour edges).
        private const val DENOISE_SHADER = """
            uniform shader inputShader;
            uniform float denoise;
            uniform float deband;
            uniform float dither;

            float ignHash(float2 coords) {
                return fract(52.9829189 * fract(dot(coords, float2(0.06711056, 0.00583715))));
            }

            half4 main(float2 coords) {
                half4 center = inputShader.eval(coords);
                float3 baseRgb = float3(center.rgb);

                if (denoise > 0.0) {
                    float sigmaRange = mix(0.06, 0.18, denoise);
                    float invTwoSigmaR2 = 1.0 / (2.0 * sigmaRange * sigmaRange);
                    float3 sum = baseRgb;
                    float weightSum = 1.0;

                    for (int x = -1; x <= 1; x++) {
                        for (int y = -1; y <= 1; y++) {
                            if (x == 0 && y == 0) continue;
                            float3 neighbor = float3(inputShader.eval(coords + float2(float(x), float(y))).rgb);
                            float3 diff = neighbor - baseRgb;
                            float dist2 = dot(diff, diff);
                            float spatialW = (x == 0 || y == 0) ? 0.6065 : 0.3679;
                            float rangeW = exp(-dist2 * invTwoSigmaR2);
                            float w = spatialW * rangeW;
                            sum += neighbor * w;
                            weightSum += w;
                        }
                    }
                    baseRgb = mix(baseRgb, sum / weightSum, denoise);
                }

                if (deband > 0.0 && center.a > 0.0001) {
                    float angle = ignHash(coords) * 6.2831853;
                    float radius = mix(1.5, 4.0, deband);
                    float threshold = mix(0.015, 0.055, deband);
                    float2 dir = float2(cos(angle), sin(angle)) * radius;
                    float2 perp = float2(-dir.y, dir.x);

                    float3 acc = baseRgb;
                    float wSum = 1.0;

                    float3 s0 = float3(inputShader.eval(coords + dir).rgb);
                    float3 d0 = abs(s0 - baseRgb);
                    float w0 = 1.0 - smoothstep(threshold * 0.35, threshold, max(d0.r, max(d0.g, d0.b)));
                    acc += s0 * w0; wSum += w0;

                    float3 s1 = float3(inputShader.eval(coords - dir).rgb);
                    float3 d1 = abs(s1 - baseRgb);
                    float w1 = 1.0 - smoothstep(threshold * 0.35, threshold, max(d1.r, max(d1.g, d1.b)));
                    acc += s1 * w1; wSum += w1;

                    float3 s2 = float3(inputShader.eval(coords + perp).rgb);
                    float3 d2 = abs(s2 - baseRgb);
                    float w2 = 1.0 - smoothstep(threshold * 0.35, threshold, max(d2.r, max(d2.g, d2.b)));
                    acc += s2 * w2; wSum += w2;

                    float3 s3 = float3(inputShader.eval(coords - perp).rgb);
                    float3 d3 = abs(s3 - baseRgb);
                    float w3 = 1.0 - smoothstep(threshold * 0.35, threshold, max(d3.r, max(d3.g, d3.b)));
                    acc += s3 * w3; wSum += w3;

                    baseRgb = mix(baseRgb, acc / wSum, deband);
                }

                if (dither > 0.5 && center.a > 0.0001) {
                    float noise = (ignHash(coords) - 0.5) / 255.0;
                    baseRgb = clamp(baseRgb + float3(noise), float3(0.0), float3(1.0));
                }
                return half4(baseRgb, center.a);
            }
        """

        // Sauvola-inspired local adaptive thresholding with smoothstep anti-aliasing so diagonal
        // ink strokes and small text stay crisp instead of breaking into 1-bit pixel staircases.
        private const val BINARIZATION_SHADER = """
            uniform shader inputShader;
            uniform float binarization;

            half4 main(float2 coords) {
                half4 center = inputShader.eval(coords);
                const half3 lumaW = half3(0.2126, 0.7152, 0.0722);
                float centerLuma = dot(center.rgb, lumaW);

                float sum = centerLuma;
                float sumSq = centerLuma * centerLuma;
                float minVal = centerLuma;
                float maxVal = centerLuma;

                float2 offsets[8];
                offsets[0] = float2(-2.0, -2.0);
                offsets[1] = float2( 0.0, -2.0);
                offsets[2] = float2( 2.0, -2.0);
                offsets[3] = float2(-2.0,  0.0);
                offsets[4] = float2( 2.0,  0.0);
                offsets[5] = float2(-2.0,  2.0);
                offsets[6] = float2( 0.0,  2.0);
                offsets[7] = float2( 2.0,  2.0);

                for (int i = 0; i < 8; i++) {
                    half3 col = inputShader.eval(coords + offsets[i]).rgb;
                    float luma = dot(col, lumaW);
                    sum += luma;
                    sumSq += luma * luma;
                    minVal = min(minVal, luma);
                    maxVal = max(maxVal, luma);
                }

                float mean = sum * 0.111111;
                float variance = max(0.0, sumSq * 0.111111 - mean * mean);
                float stdDev = sqrt(variance);
                float contrast = maxVal - minVal;

                float sauvolaT = mean * (1.0 + 0.18 * (stdDev / 0.5 - 1.0));
                float aaWidth = mix(0.08, 0.03, binarization);
                float adaptiveLuma = smoothstep(sauvolaT - aaWidth, sauvolaT + aaWidth, centerLuma);
                float flatLuma = smoothstep(0.5 - aaWidth, 0.5 + aaWidth, centerLuma);
                float flatWeight = 1.0 - smoothstep(0.08, 0.16, contrast);
                float finalLuma = mix(adaptiveLuma, flatLuma, flatWeight);

                float mixedLuma = mix(centerLuma, finalLuma, binarization);
                return half4(mixedLuma, mixedLuma, mixedLuma, center.a);
            }
        """

        // Color-managed AGSL pass (API 33+): converts working space (sRGB or Display-P3) via
        // toLinearSrgb() -> sign-preserving OETF/levels/EOTF -> Oklab (signedCbrt) -> gamut clamp
        // against working space fromLinearSrgb(lin) in [0,1] -> single fromLinearSrgb() -> premul.
        private const val TONE_COLOR_SHADER = """
            uniform shader inputShader;
            uniform float useLevels;
            uniform float blackPoint;
            uniform float whitePoint;
            uniform float gammaExp;
            uniform float useOklab;
            uniform float vibrance;
            uniform float warmth;
            uniform float protectSkin;
            uniform float dither;

            float ignNoise(float2 coords) {
                float n = fract(52.9829189 * fract(dot(coords, float2(0.06711056, 0.00583715))));
                return (n - 0.5) / 255.0;
            }

            float signedPow(float x, float p) {
                float ax = abs(x);
                if (ax <= 1e-7) return 0.0;
                return x < 0.0 ? -pow(ax, p) : pow(ax, p);
            }

            float srgbToLinSigned(float c) {
                float ac = abs(c);
                float l = ac <= 0.04045 ? ac / 12.92 : pow((ac + 0.055) / 1.055, 2.4);
                return c < 0.0 ? -l : l;
            }

            float linToSrgbSigned(float c) {
                float ac = abs(c);
                float s = ac <= 0.0031308 ? ac * 12.92 : 1.055 * pow(ac, 1.0 / 2.4) - 0.055;
                return c < 0.0 ? -s : s;
            }

            float signedCbrt(float x) {
                float ax = abs(x);
                if (ax <= 1e-7) return 0.0;
                return x < 0.0 ? -pow(ax, 0.33333334) : pow(ax, 0.33333334);
            }

            float3 linToOklab(float3 lin) {
                float l = signedCbrt(0.4122214708 * lin.r + 0.5363325363 * lin.g + 0.0514459929 * lin.b);
                float m = signedCbrt(0.2119034982 * lin.r + 0.6806995451 * lin.g + 0.1073969566 * lin.b);
                float s = signedCbrt(0.0883024619 * lin.r + 0.2817188376 * lin.g + 0.6299787005 * lin.b);
                return float3(
                    0.2104542553 * l + 0.7936177850 * m - 0.0040720468 * s,
                    1.9779984951 * l - 2.4285922050 * m + 0.4505937099 * s,
                    0.0259040371 * l + 0.7827717662 * m - 0.8086757660 * s
                );
            }

            float3 oklabToLin(float L, float A, float B) {
                float l_ = L + 0.3963377774 * A + 0.2158037573 * B;
                float m_ = L - 0.1055613458 * A - 0.0638541728 * B;
                float s_ = L - 0.0894841775 * A - 1.2914855480 * B;
                float l = l_ * l_ * l_;
                float m = m_ * m_ * m_;
                float s = s_ * s_ * s_;
                return float3(
                    4.0767416621 * l - 3.3077115913 * m + 0.2309699292 * s,
                    -1.2684380046 * l + 2.6097574011 * m - 0.3413193965 * s,
                    -0.0041960863 * l - 0.7034186147 * m + 1.7076147010 * s
                );
            }

            bool inWorkingGamut(float3 lin) {
                float3 ws = float3(fromLinearSrgb(half3(lin)));
                float mn = min(ws.r, min(ws.g, ws.b));
                float mx = max(ws.r, max(ws.g, ws.b));
                return mn >= -0.0005 && mx <= 1.0005;
            }

            half4 main(float2 coords) {
                half4 c = inputShader.eval(coords);
                float a = float(c.a);
                if (a <= 0.0001) {
                    return c;
                }
                float3 wsRgb = clamp(float3(c.rgb) / a, float3(0.0), float3(1.0));
                float3 lin = float3(toLinearSrgb(half3(wsRgb)));

                if (useLevels > 0.5) {
                    float3 srgb = float3(
                        linToSrgbSigned(lin.r),
                        linToSrgbSigned(lin.g),
                        linToSrgbSigned(lin.b)
                    );
                    float span = max(0.05, whitePoint - blackPoint);
                    srgb = min((srgb - blackPoint) / span, float3(1.0));
                    if (blackPoint > 0.0001) {
                        srgb = max(srgb, float3(0.0));
                    }
                    srgb = float3(
                        signedPow(srgb.r, gammaExp),
                        signedPow(srgb.g, gammaExp),
                        signedPow(srgb.b, gammaExp)
                    );
                    lin = float3(
                        srgbToLinSigned(srgb.r),
                        srgbToLinSigned(srgb.g),
                        srgbToLinSigned(srgb.b)
                    );
                }

                if (useOklab > 0.5) {
                    float3 lab = linToOklab(lin);
                    float L = lab.x;
                    float A = lab.y;
                    float B = lab.z;
                    float C = length(float2(A, B));
                    float hue = C > 0.00001 ? mod(atan(B, A) * 57.2957795 + 360.0, 360.0) : 0.0;
                    float headroom = 1.0 - smoothstep(0.075, 0.24, C);
                    float neutral = smoothstep(0.004, 0.018, C);
                    float skinHue = smoothstep(28.0, 42.0, hue) * (1.0 - smoothstep(72.0, 88.0, hue));
                    float skinL = smoothstep(0.42, 0.58, L) * (1.0 - smoothstep(0.86, 0.96, L));
                    float skinC = smoothstep(0.020, 0.050, C) * (1.0 - smoothstep(0.135, 0.19, C));
                    float skin = skinHue * skinL * skinC * protectSkin;

                    float boost = vibrance * 0.62 * (0.10 + 0.90 * headroom) * neutral * (1.0 - 0.72 * skin);
                    float scale = C > 0.00001 ? (1.0 + boost) : 0.0;
                    float A2 = A * scale;
                    float wL = smoothstep(0.10, 0.45, L) * (1.0 - 0.35 * smoothstep(0.80, 1.0, L));
                    float B2 = B * scale + warmth * 0.04 * wL;

                    float3 linOut = oklabToLin(L, A2, B2);
                    if (!inWorkingGamut(linOut)) {
                        float lo = 0.0;
                        float hi = 1.0;
                        for (int i = 0; i < 6; i++) {
                            float mid = (lo + hi) * 0.5;
                            if (inWorkingGamut(oklabToLin(L, A2 * mid, B2 * mid))) {
                                lo = mid;
                            } else {
                                hi = mid;
                            }
                        }
                        linOut = oklabToLin(L, A2 * lo, B2 * lo);
                    }
                    lin = linOut;
                }

                float3 outRgb = clamp(float3(fromLinearSrgb(half3(lin))), float3(0.0), float3(1.0));
                if (dither > 0.5) {
                    outRgb = clamp(outRgb + float3(ignNoise(coords)), float3(0.0), float3(1.0));
                }
                return half4(outRgb * a, a);
            }
        """

        // 3D LUT (.cube) AGSL pass (API 33+): samples an opaque ARGB_8888 (A=255) 2D slice atlas
        // via setInputBuffer (bypasses ColorSpace conversion & auto-premul) with explicit
        // FILTER_MODE_LINEAR (2 bilinear slice taps + mix B, 0.5px texel-center inset).
        private const val LUT_3D_SHADER = """
            uniform shader inputShader;
            uniform shader lutAtlas;
            uniform float lutSize;
            uniform float lutCols;
            uniform float3 domainMin;
            uniform float3 domainMax;
            uniform float strength;
            uniform float dither;

            float ignNoise(float2 coords) {
                float n = fract(52.9829189 * fract(dot(coords, float2(0.06711056, 0.00583715))));
                return (n - 0.5) / 255.0;
            }

            float linToSrgbCh(float c) {
                float ac = max(c, 0.0);
                return ac <= 0.0031308 ? ac * 12.92 : 1.055 * pow(ac, 1.0 / 2.4) - 0.055;
            }

            float srgbToLinCh(float c) {
                float ac = max(c, 0.0);
                return ac <= 0.04045 ? ac / 12.92 : pow((ac + 0.055) / 1.055, 2.4);
            }

            half4 main(float2 coords) {
                half4 c = inputShader.eval(coords);
                float a = float(c.a);
                if (a <= 0.0001) {
                    return c;
                }
                float3 wsRgb = clamp(float3(c.rgb) / a, float3(0.0), float3(1.0));
                float3 lin = float3(toLinearSrgb(half3(wsRgb)));
                float3 srgb = clamp(float3(linToSrgbCh(lin.r), linToSrgbCh(lin.g), linToSrgbCh(lin.b)), float3(0.0), float3(1.0));

                float3 span = max(domainMax - domainMin, float3(0.0001));
                float3 u = clamp((srgb - domainMin) / span, float3(0.0), float3(1.0));

                float maxSlice = lutSize - 1.0;
                float z = u.b * maxSlice;
                float z0 = floor(z);
                float z1 = min(z0 + 1.0, maxSlice);
                float fz = z - z0;

                float2 o0 = float2(mod(z0, lutCols) * lutSize, floor(z0 / lutCols) * lutSize);
                float2 o1 = float2(mod(z1, lutCols) * lutSize, floor(z1 / lutCols) * lutSize);
                float2 inner = float2(0.5) + u.rg * maxSlice;

                float3 s0 = float3(lutAtlas.eval(o0 + inner).rgb);
                float3 s1 = float3(lutAtlas.eval(o1 + inner).rgb);
                float3 lutRgb = mix(s0, s1, fz);

                float3 outSrgb = mix(srgb, lutRgb, strength);
                float3 outLin = float3(srgbToLinCh(outSrgb.r), srgbToLinCh(outSrgb.g), srgbToLinCh(outSrgb.b));
                float3 outRgb = clamp(float3(fromLinearSrgb(half3(outLin))), float3(0.0), float3(1.0));
                if (dither > 0.5) {
                    outRgb = clamp(outRgb + float3(ignNoise(coords)), float3(0.0), float3(1.0));
                }
                return half4(outRgb * a, a);
            }
        """

        private fun createLutEffect(
            lut: LoadedLut,
            strength: Float,
            dither: Boolean,
        ): RenderEffect {
            val shader = RuntimeShader(LUT_3D_SHADER)
            shader.setInputBuffer("lutAtlas", lut.shader)
            shader.setFloatUniform("lutSize", lut.size.toFloat())
            shader.setFloatUniform("lutCols", lut.cols.toFloat())
            shader.setFloatUniform("domainMin", lut.domainMin[0], lut.domainMin[1], lut.domainMin[2])
            shader.setFloatUniform("domainMax", lut.domainMax[0], lut.domainMax[1], lut.domainMax[2])
            shader.setFloatUniform("strength", strength.coerceIn(0f, 1f))
            shader.setFloatUniform("dither", if (dither) 1f else 0f)
            return RenderEffect.createRuntimeShaderEffect(shader, "inputShader")
        }

        private fun createToneColorEffect(
            useLevels: Boolean,
            blackPoint: Float,
            whitePoint: Float,
            gammaExp: Float,
            useOklab: Boolean,
            vibrance: Float,
            warmth: Float,
            protectSkin: Boolean,
            dither: Boolean,
        ): RenderEffect {
            val shader = RuntimeShader(TONE_COLOR_SHADER)
            shader.setFloatUniform("useLevels", if (useLevels) 1f else 0f)
            shader.setFloatUniform("blackPoint", blackPoint)
            shader.setFloatUniform("whitePoint", whitePoint)
            shader.setFloatUniform("gammaExp", gammaExp)
            shader.setFloatUniform("useOklab", if (useOklab) 1f else 0f)
            shader.setFloatUniform("vibrance", vibrance)
            shader.setFloatUniform("warmth", warmth)
            shader.setFloatUniform("protectSkin", if (protectSkin) 1f else 0f)
            shader.setFloatUniform("dither", if (dither) 1f else 0f)
            return RenderEffect.createRuntimeShaderEffect(shader, "inputShader")
        }

        fun buildNormalized(
            sharpeningVal: Float,
            denoiseVal: Float,
            debandVal: Float,
            binarizationVal: Float,
            blackPoint: Float,
            whitePoint: Float,
            gammaContrastVal: Float,
            vibranceVal: Float,
            warmthVal: Float,
            protectSkin: Boolean,
            ditherEnabled: Boolean,
            lut: LoadedLut? = null,
            lutStrength: Float = 0f,
        ): BuiltEffects {
            var effect: RenderEffect? = null
            var flingOnlyEffect: RenderEffect? = null

            val denoiseActive = denoiseVal > 0f || (debandVal > 0f && binarizationVal <= 0f)
            val useLevels = blackPoint > 0.001f || whitePoint < 0.999f || gammaContrastVal != 0f
            val useOklab = binarizationVal <= 0f && (vibranceVal > 0f || warmthVal != 0f)
            val toneActive = useLevels || useOklab
            val lutActive = binarizationVal <= 0f && lut != null && lutStrength > 0.001f
            val sharpenActive = sharpeningVal > 0f
            val canDither = ditherEnabled && binarizationVal <= 0f
            val sharpenGetsDither = canDither && sharpenActive
            val lutGetsDither = canDither && !sharpenActive && lutActive
            val toneGetsDither = canDither && !sharpenActive && !lutActive && toneActive
            val denoiseGetsDither = canDither && !sharpenActive && !lutActive && !toneActive && denoiseActive

            // Pipeline order: Denoise(+Deband) -> ToneColor (Levels + Oklab) -> 3D LUT -> Sharpen -> Binarization.
            if (denoiseActive) {
                val denoiseShader = RuntimeShader(DENOISE_SHADER)
                denoiseShader.setFloatUniform("denoise", denoiseVal)
                denoiseShader.setFloatUniform("deband", if (binarizationVal <= 0f) debandVal else 0f)
                denoiseShader.setFloatUniform("dither", if (denoiseGetsDither) 1f else 0f)
                effect = RenderEffect.createRuntimeShaderEffect(denoiseShader, "inputShader")
            }

            if (toneActive) {
                val bp = blackPoint.coerceIn(0f, 0.40f)
                val wp = whitePoint.coerceIn(bp + 0.10f, 1f)
                val gammaExp = (1f + gammaContrastVal * 0.9f).coerceIn(0.45f, 2.2f)

                val toneEffect = runCatching {
                    createToneColorEffect(
                        useLevels = useLevels,
                        blackPoint = bp,
                        whitePoint = wp,
                        gammaExp = gammaExp,
                        useOklab = useOklab,
                        vibrance = vibranceVal,
                        warmth = warmthVal,
                        protectSkin = protectSkin,
                        dither = toneGetsDither,
                    )
                }.getOrElse { error ->
                    logcat(LogPriority.ERROR, error) { "ToneColor AGSL failed; degrading to levels-only" }
                    if (!useLevels) return@getOrElse null
                    createToneColorEffect(
                        useLevels = true,
                        blackPoint = bp,
                        whitePoint = wp,
                        gammaExp = gammaExp,
                        useOklab = false,
                        vibrance = 0f,
                        warmth = 0f,
                        protectSkin = true,
                        dither = toneGetsDither,
                    )
                }

                if (toneEffect != null) {
                    // During fling keep ToneColor (levels + Oklab) without IGN dither.
                    flingOnlyEffect = if (toneGetsDither) {
                        runCatching {
                            createToneColorEffect(
                                useLevels = useLevels,
                                blackPoint = bp,
                                whitePoint = wp,
                                gammaExp = gammaExp,
                                useOklab = useOklab,
                                vibrance = vibranceVal,
                                warmth = warmthVal,
                                protectSkin = protectSkin,
                                dither = false,
                            )
                        }.getOrDefault(toneEffect)
                    } else {
                        toneEffect
                    }

                    effect = if (effect != null) {
                        RenderEffect.createChainEffect(toneEffect, effect)
                    } else {
                        toneEffect
                    }
                }
            }

            if (lutActive) {
                val lutEffect = runCatching {
                    createLutEffect(
                        lut = lut,
                        strength = lutStrength,
                        dither = lutGetsDither,
                    )
                }.getOrElse { error ->
                    logcat(LogPriority.ERROR, error) { "3D LUT AGSL failed; skipping LUT pass" }
                    null
                }
                if (lutEffect != null) {
                    val lutFling = if (lutGetsDither) {
                        runCatching {
                            createLutEffect(lut = lut, strength = lutStrength, dither = false)
                        }.getOrDefault(lutEffect)
                    } else {
                        lutEffect
                    }
                    flingOnlyEffect = if (flingOnlyEffect != null) {
                        RenderEffect.createChainEffect(lutFling, flingOnlyEffect)
                    } else {
                        lutFling
                    }
                    effect = if (effect != null) {
                        RenderEffect.createChainEffect(lutEffect, effect)
                    } else {
                        lutEffect
                    }
                }
            }

            if (sharpenActive) {
                val sharpShader = RuntimeShader(SHARPEN_SHADER)
                sharpShader.setFloatUniform("sharpness", sharpeningVal)
                sharpShader.setFloatUniform("dither", if (sharpenGetsDither) 1f else 0f)
                val sharpEffect = RenderEffect.createRuntimeShaderEffect(sharpShader, "inputShader")
                effect = if (effect != null) {
                    RenderEffect.createChainEffect(sharpEffect, effect)
                } else {
                    sharpEffect
                }
            }

            if (binarizationVal > 0f) {
                val binarizationShader = RuntimeShader(BINARIZATION_SHADER)
                binarizationShader.setFloatUniform("binarization", binarizationVal)
                val binarizationEffect = RenderEffect.createRuntimeShaderEffect(binarizationShader, "inputShader")
                effect = if (effect != null) {
                    RenderEffect.createChainEffect(binarizationEffect, effect)
                } else {
                    binarizationEffect
                }
            }

            return BuiltEffects(full = effect, fling = flingOnlyEffect)
        }
    }
}
