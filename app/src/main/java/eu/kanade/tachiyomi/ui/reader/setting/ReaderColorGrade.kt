package eu.kanade.tachiyomi.ui.reader.setting

import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cbrt
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

@Serializable
data class ReaderColorTheme(
    val vibrance: Int = 0,
    val warmth: Int = 0,
    val protect: Boolean = true,
    // Stage 3a: optional per-series overrides for legacy filters (null = inherit global pref).
    // Backward compatible with Stage 1 JSON containing only {vibrance, warmth, protect}.
    val whitePoint: Int? = null,
    val gamma: Int? = null,
    val blackPoint: Int? = null,
    val sharpening: Int? = null,
    val denoise: Int? = null,
    val deband: Int? = null,
    val binarization: Int? = null,
    val grayscale: Boolean? = null,
    val invertedColors: Boolean? = null,
    val smartInvertColors: Boolean? = null,
    val customBrightness: Boolean? = null,
    val customBrightnessValue: Int? = null,
    val colorFilter: Boolean? = null,
    val colorFilterValue: Int? = null,
    val colorFilterMode: Int? = null,
    val lutId: String? = null,
    val lutStrength: Int? = null,
) {
    fun normalized(): ReaderColorTheme = copy(
        vibrance = vibrance.coerceIn(0, 100),
        warmth = warmth.coerceIn(-50, 50),
        whitePoint = whitePoint?.coerceIn(0, 100),
        gamma = gamma?.coerceIn(-50, 50),
        blackPoint = blackPoint?.coerceIn(0, 100),
        sharpening = sharpening?.coerceIn(0, 100),
        denoise = denoise?.coerceIn(0, 100),
        deband = deband?.coerceIn(0, 100),
        binarization = binarization?.coerceIn(0, 100),
        customBrightnessValue = customBrightnessValue?.coerceIn(-75, 100),
        lutStrength = lutStrength?.coerceIn(0, 100),
    )

    fun mergeWith(global: ReaderVisualProfile): ReaderVisualProfile = ReaderVisualProfile(
        vibrance = vibrance.coerceIn(0, 100),
        warmth = warmth.coerceIn(-50, 50),
        protect = protect,
        whitePoint = (whitePoint ?: global.whitePoint).coerceIn(0, 100),
        gamma = (gamma ?: global.gamma).coerceIn(-50, 50),
        blackPoint = (blackPoint ?: global.blackPoint).coerceIn(0, 100),
        sharpening = (sharpening ?: global.sharpening).coerceIn(0, 100),
        denoise = (denoise ?: global.denoise).coerceIn(0, 100),
        deband = (deband ?: global.deband).coerceIn(0, 100),
        binarization = (binarization ?: global.binarization).coerceIn(0, 100),
        grayscale = grayscale ?: global.grayscale,
        invertedColors = invertedColors ?: global.invertedColors,
        smartInvertColors = smartInvertColors ?: global.smartInvertColors,
        customBrightness = customBrightness ?: global.customBrightness,
        customBrightnessValue = (customBrightnessValue ?: global.customBrightnessValue).coerceIn(-75, 100),
        colorFilter = colorFilter ?: global.colorFilter,
        colorFilterValue = colorFilterValue ?: global.colorFilterValue,
        colorFilterMode = colorFilterMode ?: global.colorFilterMode,
        lutId = lutId ?: global.lutId,
        lutStrength = (lutStrength ?: global.lutStrength).coerceIn(0, 100),
    )

    companion object {
        fun fromProfile(profile: ReaderVisualProfile): ReaderColorTheme = ReaderColorTheme(
            vibrance = profile.vibrance,
            warmth = profile.warmth,
            protect = profile.protect,
            whitePoint = profile.whitePoint,
            gamma = profile.gamma,
            blackPoint = profile.blackPoint,
            sharpening = profile.sharpening,
            denoise = profile.denoise,
            deband = profile.deband,
            binarization = profile.binarization,
            grayscale = profile.grayscale,
            invertedColors = profile.invertedColors,
            smartInvertColors = profile.smartInvertColors,
            customBrightness = profile.customBrightness,
            customBrightnessValue = profile.customBrightnessValue,
            colorFilter = profile.colorFilter,
            colorFilterValue = profile.colorFilterValue,
            colorFilterMode = profile.colorFilterMode,
            lutId = profile.lutId,
            lutStrength = profile.lutStrength,
        ).normalized()
    }
}

/**
 * Complete merged effective visual profile for a manga reader session (global prefs overlaid
 * with any non-null fields from the active series override).
 */
data class ReaderVisualProfile(
    val vibrance: Int = 0,
    val warmth: Int = 0,
    val protect: Boolean = true,
    val whitePoint: Int = 0,
    val gamma: Int = 0,
    val blackPoint: Int = 0,
    val sharpening: Int = 0,
    val denoise: Int = 0,
    val deband: Int = 0,
    val binarization: Int = 0,
    val grayscale: Boolean = false,
    val invertedColors: Boolean = false,
    val smartInvertColors: Boolean = true,
    val customBrightness: Boolean = false,
    val customBrightnessValue: Int = 0,
    val colorFilter: Boolean = false,
    val colorFilterValue: Int = 0,
    val colorFilterMode: Int = 0,
    val lutId: String = "",
    val lutStrength: Int = 100,
) {
    fun toColorTheme(): ReaderColorTheme = ReaderColorTheme(
        vibrance = vibrance,
        warmth = warmth,
        protect = protect,
    )
}

internal enum class ReaderWindowColorMode {
    DEFAULT,
    WIDE_COLOR_GAMUT,
    HDR,
}

/**
 * Resolves window color mode with strict priority: `HDR > WCG > DEFAULT`.
 * Never downgrades a native HDR/gainmap page to Display-P3.
 */
internal fun resolveReaderWindowColorMode(
    isHdr: Boolean,
    wideColorGamutEnabled: Boolean,
    supportsWideColorGamut: Boolean,
    isEInk: Boolean,
): ReaderWindowColorMode = when {
    isHdr -> ReaderWindowColorMode.HDR
    wideColorGamutEnabled && supportsWideColorGamut && !isEInk -> ReaderWindowColorMode.WIDE_COLOR_GAMUT
    else -> ReaderWindowColorMode.DEFAULT
}

internal object ReaderColorOverrides {
    private val json = Json {
        ignoreUnknownKeys = true
    }

    fun decode(raw: String): Map<Long, ReaderColorTheme> {
        if (raw.isBlank()) return emptyMap()
        return runCatching {
            val decoded = json.decodeFromString<Map<String, ReaderColorTheme>>(raw)
            buildMap(decoded.size) {
                for ((key, value) in decoded) {
                    val id = key.toLongOrNull() ?: continue
                    put(id, value.normalized())
                }
            }
        }.getOrDefault(emptyMap())
    }

    fun encode(overrides: Map<Long, ReaderColorTheme>): String {
        if (overrides.isEmpty()) return ""
        val serialized = buildMap(overrides.size) {
            for ((id, theme) in overrides.toSortedMap()) {
                put(id.toString(), theme.normalized())
            }
        }
        return json.encodeToString(serialized)
    }

    fun resolveEffective(
        global: ReaderColorTheme,
        overrides: Map<Long, ReaderColorTheme>,
        mangaId: Long?,
    ): ReaderColorTheme {
        val override = if (mangaId != null) overrides[mangaId] else null
        return (override ?: global).normalized()
    }

    fun resolveEffectiveProfile(
        global: ReaderVisualProfile,
        overrides: Map<Long, ReaderColorTheme>,
        mangaId: Long?,
    ): ReaderVisualProfile {
        val override = if (mangaId != null) overrides[mangaId] else null
        return override?.mergeWith(global) ?: global
    }

    fun put(
        raw: String,
        mangaId: Long,
        theme: ReaderColorTheme,
    ): String {
        val updated = decode(raw).toMutableMap()
        updated[mangaId] = theme.normalized()
        return encode(updated)
    }

    fun remove(
        raw: String,
        mangaId: Long,
    ): String {
        val current = decode(raw)
        if (!current.containsKey(mangaId)) return raw
        val updated = current.toMutableMap()
        updated.remove(mangaId)
        return encode(updated)
    }
}

internal data class ReaderColorGradeState(
    val colorGate: Boolean,
    val legacyGate: Boolean,
    val vibrance: Int,
    val warmth: Int,
    val protect: Boolean,
    val oklabActive: Boolean,
    val legacySaturation: Float,
    val ditherEnabled: Boolean,
)

internal fun resolveReaderColorGrade(
    theme: ReaderColorTheme,
    ditherPref: Boolean,
    binarization: Int,
    grayscale: Boolean,
    invertedColors: Boolean,
    isEInk: Boolean,
    isApi33Plus: Boolean,
    isFling: Boolean = false,
): ReaderColorGradeState {
    val normalized = theme.normalized()
    val colorGate = binarization > 0 || grayscale || invertedColors || isEInk
    val legacyGate = grayscale || invertedColors || isEInk

    val effectiveVibrance = when {
        isApi33Plus && !colorGate -> normalized.vibrance
        !isApi33Plus && !legacyGate -> normalized.vibrance
        else -> 0
    }
    val effectiveWarmth = if (isApi33Plus && !colorGate) normalized.warmth else 0
    val oklabActive = isApi33Plus && (effectiveVibrance > 0 || effectiveWarmth != 0)
    val legacySaturation = if (!isApi33Plus && effectiveVibrance > 0) {
        1f + (effectiveVibrance / 100f) * 0.75f
    } else {
        1f
    }
    val ditherEnabled = isApi33Plus && ditherPref && !isEInk && binarization == 0 && !isFling

    return ReaderColorGradeState(
        colorGate = colorGate,
        legacyGate = legacyGate,
        vibrance = effectiveVibrance,
        warmth = effectiveWarmth,
        protect = normalized.protect,
        oklabActive = oklabActive,
        legacySaturation = legacySaturation,
        ditherEnabled = ditherEnabled,
    )
}

/**
 * Pure-Kotlin mirror of the AGSL Oklab grading stage in [ReaderRenderEffects].
 * Used by JVM unit tests to verify skin protection, neutral guard, negative warmth, and gamut clamp.
 */
internal object ReaderOklabMath {
    data class Rgb(val r: Float, val g: Float, val b: Float)

    data class Oklab(val l: Float, val a: Float, val b: Float)

    data class GradeResult(
        val rgb: Rgb,
        val chromaBefore: Float,
        val chromaAfter: Float,
        val skinWeight: Float,
        val gamutClamped: Boolean,
    )

    fun gradeRgb(
        rgb: Rgb,
        vibrance: Float,
        warmth: Float,
        protectSkin: Boolean,
    ): GradeResult {
        val lab = srgbToOklab(rgb)
        val c = hypot(lab.a, lab.b)
        val hueDeg = ((atan2(lab.b, lab.a) * 180.0 / PI) + 360.0).toFloat() % 360f
        val headroom = 1f - smoothstep(0.075f, 0.24f, c)
        val neutral = smoothstep(0.004f, 0.018f, c)
        val skinHue = smoothstep(28f, 42f, hueDeg) * (1f - smoothstep(72f, 88f, hueDeg))
        val skinL = smoothstep(0.42f, 0.58f, lab.l) * (1f - smoothstep(0.86f, 0.96f, lab.l))
        val skinC = smoothstep(0.020f, 0.050f, c) * (1f - smoothstep(0.135f, 0.19f, c))
        val skin = skinHue * skinL * skinC * if (protectSkin) 1f else 0f

        val boost = vibrance * 0.62f * (0.10f + 0.90f * headroom) * neutral * (1f - 0.72f * skin)
        val c2 = c * (1f + boost)
        val scale = if (c > 1e-5f) c2 / c else 0f
        val a2 = lab.a * scale
        val wL = smoothstep(0.10f, 0.45f, lab.l) * (1f - 0.35f * smoothstep(0.80f, 1.0f, lab.l))
        val b2 = lab.b * scale + warmth * 0.04f * wL

        var outLin = oklabToLinear(lab.l, a2, b2)
        var clamped = false
        if (!inGamut(outLin)) {
            clamped = true
            var lo = 0f
            var hi = 1f
            repeat(6) {
                val mid = (lo + hi) * 0.5f
                if (inGamut(oklabToLinear(lab.l, a2 * mid, b2 * mid))) {
                    lo = mid
                } else {
                    hi = mid
                }
            }
            outLin = oklabToLinear(lab.l, a2 * lo, b2 * lo)
        }

        val outSrgb = Rgb(
            r = linearToSrgb(outLin.r.coerceIn(0f, 1f)).coerceIn(0f, 1f),
            g = linearToSrgb(outLin.g.coerceIn(0f, 1f)).coerceIn(0f, 1f),
            b = linearToSrgb(outLin.b.coerceIn(0f, 1f)).coerceIn(0f, 1f),
        )
        return GradeResult(
            rgb = outSrgb,
            chromaBefore = c,
            chromaAfter = hypot(a2, b2),
            skinWeight = skin,
            gamutClamped = clamped,
        )
    }

    fun srgbToOklab(rgb: Rgb): Oklab {
        val lr = srgbToLinear(rgb.r)
        val lg = srgbToLinear(rgb.g)
        val lb = srgbToLinear(rgb.b)
        val l = cbrt(0.4122214708 * lr + 0.5363325363 * lg + 0.0514459929 * lb).toFloat()
        val m = cbrt(0.2119034982 * lr + 0.6806995451 * lg + 0.1073969566 * lb).toFloat()
        val s = cbrt(0.0883024619 * lr + 0.2817188376 * lg + 0.6299787005 * lb).toFloat()
        return Oklab(
            l = 0.2104542553f * l + 0.7936177850f * m - 0.0040720468f * s,
            a = 1.9779984951f * l - 2.4285922050f * m + 0.4505937099f * s,
            b = 0.0259040371f * l + 0.7827717662f * m - 0.8086757660f * s,
        )
    }

    private fun oklabToLinear(l: Float, a: Float, b: Float): Rgb {
        val lPrime = l + 0.3963377774f * a + 0.2158037573f * b
        val mPrime = l - 0.1055613458f * a - 0.0638541728f * b
        val sPrime = l - 0.0894841775f * a - 1.2914855480f * b
        val ll = lPrime * lPrime * lPrime
        val mm = mPrime * mPrime * mPrime
        val ss = sPrime * sPrime * sPrime
        return Rgb(
            r = 4.0767416621f * ll - 3.3077115913f * mm + 0.2309699292f * ss,
            g = -1.2684380046f * ll + 2.6097574011f * mm - 0.3413193965f * ss,
            b = -0.0041960863f * ll - 0.7034186147f * mm + 1.7076147010f * ss,
        )
    }

    private fun inGamut(lin: Rgb): Boolean {
        val mn = min(lin.r, min(lin.g, lin.b))
        val mx = max(lin.r, max(lin.g, lin.b))
        return mn >= -0.0005f && mx <= 1.0005f
    }

    private fun srgbToLinear(c: Float): Float {
        return if (c <= 0.04045f) c / 12.92f else ((c + 0.055f) / 1.055f).pow(2.4f)
    }

    private fun linearToSrgb(c: Float): Float {
        return if (c <= 0.0031308f) c * 12.92f else 1.055f * c.pow(1f / 2.4f) - 0.055f
    }

    private fun smoothstep(edge0: Float, edge1: Float, x: Float): Float {
        val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }
}
