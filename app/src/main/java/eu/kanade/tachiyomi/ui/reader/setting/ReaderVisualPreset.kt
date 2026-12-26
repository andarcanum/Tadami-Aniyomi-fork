package eu.kanade.tachiyomi.ui.reader.setting

/**
 * Curated one-tap visual presets and shared color-inversion matrix helpers for the manga reader.
 */
enum class ReaderVisualPreset(
    val colorFilter: Boolean,
    val colorFilterValue: Int,
    val colorFilterMode: Int,
    val customBrightness: Boolean,
    val customBrightnessValue: Int,
    val grayscale: Boolean,
    val invertedColors: Boolean,
    val smartInvertColors: Boolean,
    val paperWhitePoint: Int,
    val paperGammaContrast: Int,
    val paperBlackPoint: Int,
    val sharpening: Int,
    val denoise: Int,
    val binarization: Int,
    val vibrance: Int = 0,
    val warmth: Int = 0,
    val protect: Boolean = true,
    val dither: Boolean = true,
    val deband: Int = 0,
) {
    ORIGINAL(
        colorFilter = false,
        colorFilterValue = 0,
        colorFilterMode = 0,
        customBrightness = false,
        customBrightnessValue = 0,
        grayscale = false,
        invertedColors = false,
        smartInvertColors = true,
        paperWhitePoint = 0,
        paperGammaContrast = 0,
        paperBlackPoint = 0,
        sharpening = 0,
        denoise = 0,
        binarization = 0,
    ),
    CRISP_SCAN(
        colorFilter = false,
        colorFilterValue = 0,
        colorFilterMode = 0,
        customBrightness = false,
        customBrightnessValue = 0,
        grayscale = false,
        invertedColors = false,
        smartInvertColors = true,
        paperWhitePoint = 18,
        paperGammaContrast = 8,
        paperBlackPoint = 10,
        sharpening = 35,
        denoise = 15,
        binarization = 0,
    ),
    WARM_PAPER(
        colorFilter = true,
        // Full-alpha warm cream tint in Multiply/Modulate mode preserves black ink while warming white paper.
        colorFilterValue = 0xFFF5E8CE.toInt(),
        colorFilterMode = 1,
        customBrightness = false,
        customBrightnessValue = 0,
        grayscale = false,
        invertedColors = false,
        smartInvertColors = true,
        paperWhitePoint = 8,
        paperGammaContrast = 4,
        paperBlackPoint = 4,
        sharpening = 0,
        denoise = 0,
        binarization = 0,
    ),
    OLED_NIGHT(
        colorFilter = false,
        colorFilterValue = 0,
        colorFilterMode = 0,
        customBrightness = true,
        customBrightnessValue = -12,
        grayscale = false,
        invertedColors = true,
        smartInvertColors = true,
        paperWhitePoint = 12,
        paperGammaContrast = 0,
        paperBlackPoint = 8,
        sharpening = 0,
        denoise = 0,
        binarization = 0,
    ),
    AGED_SCAN(
        colorFilter = false,
        colorFilterValue = 0,
        colorFilterMode = 0,
        customBrightness = false,
        customBrightnessValue = 0,
        grayscale = true,
        invertedColors = false,
        smartInvertColors = true,
        paperWhitePoint = 32,
        paperGammaContrast = 12,
        paperBlackPoint = 14,
        sharpening = 30,
        denoise = 30,
        binarization = 0,
    ),
    MANHWA_VIVID(
        colorFilter = false,
        colorFilterValue = 0,
        colorFilterMode = 0,
        customBrightness = false,
        customBrightnessValue = 0,
        grayscale = false,
        invertedColors = false,
        smartInvertColors = true,
        paperWhitePoint = 6,
        paperGammaContrast = 4,
        paperBlackPoint = 4,
        sharpening = 22,
        denoise = 10,
        binarization = 0,
        vibrance = 40,
        warmth = 0,
        protect = true,
        dither = true,
    ),
    BW_INK_MASTER(
        colorFilter = false,
        colorFilterValue = 0,
        colorFilterMode = 0,
        customBrightness = false,
        customBrightnessValue = 0,
        grayscale = false,
        invertedColors = false,
        smartInvertColors = true,
        paperWhitePoint = 16,
        paperGammaContrast = 10,
        paperBlackPoint = 8,
        sharpening = 24,
        denoise = 10,
        binarization = 0,
        vibrance = 0,
        warmth = 0,
        protect = true,
        dither = true,
    ),
    KOTATSU_LIGHT(
        colorFilter = true,
        // Warm amber-cream multiply tint paired with Oklab warmth & ink protection (Winter Edition I secret).
        colorFilterValue = 0xFFEFD7B4.toInt(),
        colorFilterMode = 1,
        customBrightness = false,
        customBrightnessValue = 0,
        grayscale = false,
        invertedColors = false,
        smartInvertColors = true,
        paperWhitePoint = 10,
        paperGammaContrast = 6,
        paperBlackPoint = 6,
        sharpening = 0,
        denoise = 0,
        binarization = 0,
        vibrance = 0,
        warmth = 22,
        protect = true,
        dither = true,
    ),
    ;

    fun applyTo(
        preferences: ReaderPreferences,
        mangaId: Long? = null,
    ) {
        val existingOverride = if (mangaId != null) preferences.getColorOverride(mangaId) else null
        if (existingOverride != null && mangaId != null) {
            preferences.setColorOverride(
                mangaId = mangaId,
                theme = ReaderColorTheme(
                    vibrance = vibrance,
                    warmth = warmth,
                    protect = protect,
                    whitePoint = paperWhitePoint,
                    gamma = paperGammaContrast,
                    blackPoint = paperBlackPoint,
                    sharpening = sharpening,
                    denoise = denoise,
                    deband = deband,
                    binarization = binarization,
                    grayscale = grayscale,
                    invertedColors = invertedColors,
                    smartInvertColors = smartInvertColors,
                    customBrightness = customBrightness,
                    customBrightnessValue = if (customBrightness) customBrightnessValue else 0,
                    colorFilter = colorFilter,
                    colorFilterValue = if (colorFilter) colorFilterValue else existingOverride.colorFilterValue,
                    colorFilterMode = if (colorFilter) colorFilterMode else existingOverride.colorFilterMode,
                    lutId = existingOverride.lutId,
                    lutStrength = existingOverride.lutStrength,
                ),
            )
        } else {
            preferences.colorVibrance().set(vibrance)
            preferences.colorWarmth().set(warmth)
            preferences.colorProtectSkin().set(protect)
            preferences.colorFilter().set(colorFilter)
            if (colorFilter) {
                preferences.colorFilterValue().set(colorFilterValue)
                preferences.colorFilterMode().set(colorFilterMode)
            }
            preferences.customBrightness().set(customBrightness)
            preferences.customBrightnessValue().set(if (customBrightness) customBrightnessValue else 0)
            preferences.grayscale().set(grayscale)
            preferences.invertedColors().set(invertedColors)
            preferences.smartInvertColors().set(smartInvertColors)
            preferences.paperWhitePoint().set(paperWhitePoint)
            preferences.paperGammaContrast().set(paperGammaContrast)
            preferences.paperBlackPoint().set(paperBlackPoint)
            preferences.sharpening().set(sharpening)
            preferences.denoise().set(denoise)
            preferences.deband().set(deband)
            preferences.binarization().set(binarization)
        }
        // Dither remains global across series.
        preferences.colorDither().set(dither)
    }

    companion object {
        private const val LUMA_R = 0.2126f
        private const val LUMA_G = 0.7152f
        private const val LUMA_B = 0.0722f

        /**
         * Builds a 4x5 [android.graphics.ColorMatrix] array for page inversion.
         *
         * When [smartInvert] is true, applies luminance-only inversion (`c' = 1 + c - 2 * luma(c)`):
         * monochrome pages invert cleanly (`white <-> black`), while colored panels and covers
         * invert brightness without flipping hues into unnatural cyan/orange negatives.
         */
        fun invertColorMatrixValues(smartInvert: Boolean): FloatArray {
            return if (smartInvert) {
                floatArrayOf(
                    1f - 2f * LUMA_R, -2f * LUMA_G, -2f * LUMA_B, 0f, 255f,
                    -2f * LUMA_R, 1f - 2f * LUMA_G, -2f * LUMA_B, 0f, 255f,
                    -2f * LUMA_R, -2f * LUMA_G, 1f - 2f * LUMA_B, 0f, 255f,
                    0f, 0f, 0f, 1f, 0f,
                )
            } else {
                floatArrayOf(
                    -1f, 0f, 0f, 0f, 255f,
                    0f, -1f, 0f, 0f, 255f,
                    0f, 0f, -1f, 0f, 255f,
                    0f, 0f, 0f, 1f, 0f,
                )
            }
        }

        fun detectActive(
            colorFilter: Boolean,
            colorFilterValue: Int,
            colorFilterMode: Int,
            customBrightness: Boolean,
            customBrightnessValue: Int,
            grayscale: Boolean,
            invertedColors: Boolean,
            smartInvertColors: Boolean,
            paperWhitePoint: Int,
            paperGammaContrast: Int,
            paperBlackPoint: Int,
            sharpening: Int,
            denoise: Int,
            binarization: Int,
            vibrance: Int = 0,
            warmth: Int = 0,
            protect: Boolean = true,
            deband: Int = 0,
        ): ReaderVisualPreset? {
            return entries.firstOrNull { preset ->
                preset.colorFilter == colorFilter &&
                    (
                        !preset.colorFilter ||
                            (preset.colorFilterValue == colorFilterValue && preset.colorFilterMode == colorFilterMode)
                        ) &&
                    preset.customBrightness == customBrightness &&
                    (!preset.customBrightness || preset.customBrightnessValue == customBrightnessValue) &&
                    preset.grayscale == grayscale &&
                    preset.invertedColors == invertedColors &&
                    (!preset.invertedColors || preset.smartInvertColors == smartInvertColors) &&
                    preset.paperWhitePoint == paperWhitePoint &&
                    preset.paperGammaContrast == paperGammaContrast &&
                    preset.paperBlackPoint == paperBlackPoint &&
                    preset.sharpening == sharpening &&
                    preset.denoise == denoise &&
                    preset.deband == deband &&
                    preset.binarization == binarization &&
                    preset.vibrance == vibrance &&
                    preset.warmth == warmth &&
                    preset.protect == protect
            }
        }
    }
}
