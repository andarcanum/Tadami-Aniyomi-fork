package eu.kanade.tachiyomi.ui.reader.setting

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import org.junit.Test
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore
import kotlin.math.abs
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ReaderVisualPresetsTest {

    private fun applyColorMatrix(matrix: FloatArray, r: Float, g: Float, b: Float): Triple<Float, Float, Float> {
        val outR = (matrix[0] * r + matrix[1] * g + matrix[2] * b + matrix[4]).coerceIn(0f, 255f)
        val outG = (matrix[5] * r + matrix[6] * g + matrix[7] * b + matrix[9]).coerceIn(0f, 255f)
        val outB = (matrix[10] * r + matrix[11] * g + matrix[12] * b + matrix[14]).coerceIn(0f, 255f)
        return Triple(outR, outG, outB)
    }

    @Test
    fun smartInvertMapsWhiteToBlackAndBlackToWhite() {
        val m = ReaderVisualPreset.invertColorMatrixValues(smartInvert = true)

        val (wr, wg, wb) = applyColorMatrix(m, 255f, 255f, 255f)
        assertTrue(abs(wr) < 1e-2f && abs(wg) < 1e-2f && abs(wb) < 1e-2f, "White must map to black: ($wr,$wg,$wb)")

        val (br, bg, bb) = applyColorMatrix(m, 0f, 0f, 0f)
        assertTrue(
            abs(br - 255f) < 1e-2f && abs(bg - 255f) < 1e-2f && abs(bb - 255f) < 1e-2f,
            "Black must map to white",
        )
    }

    @Test
    fun smartInvertPreservesDominantColorHueWhileInvertingBrightness() {
        val smart = ReaderVisualPreset.invertColorMatrixValues(smartInvert = true)
        val classic = ReaderVisualPreset.invertColorMatrixValues(smartInvert = false)

        // Bright warm red stays red-dominant under smart invert (classic turns it cyan).
        val (sr, sg, sb) = applyColorMatrix(smart, 220f, 60f, 50f)
        assertTrue(sr > sg && sr > sb, "Smart invert must keep red dominant: ($sr,$sg,$sb)")

        val (cr, cg, cb) = applyColorMatrix(classic, 220f, 60f, 50f)
        assertTrue(cg > cr && cb > cr, "Classic invert flips red into cyan")

        // Light sky blue stays blue-dominant under smart invert (classic turns it warm orange).
        val (sbr, sbg, sbb) = applyColorMatrix(smart, 140f, 195f, 250f)
        assertTrue(sbb > sbr && sbb > sbg, "Smart invert must keep blue dominant: ($sbr,$sbg,$sbb)")
    }

    @Test
    fun detectActiveMatchesEveryPresetAndReturnsNullWhenCustomized() {
        for (preset in ReaderVisualPreset.entries) {
            val detected = ReaderVisualPreset.detectActive(
                colorFilter = preset.colorFilter,
                colorFilterValue = preset.colorFilterValue,
                colorFilterMode = preset.colorFilterMode,
                customBrightness = preset.customBrightness,
                customBrightnessValue = preset.customBrightnessValue,
                grayscale = preset.grayscale,
                invertedColors = preset.invertedColors,
                smartInvertColors = preset.smartInvertColors,
                paperWhitePoint = preset.paperWhitePoint,
                paperGammaContrast = preset.paperGammaContrast,
                paperBlackPoint = preset.paperBlackPoint,
                sharpening = preset.sharpening,
                denoise = preset.denoise,
                binarization = preset.binarization,
                vibrance = preset.vibrance,
                warmth = preset.warmth,
                protect = preset.protect,
            )
            assertEquals(preset, detected, "Expected exact match for $preset")
        }

        val custom = ReaderVisualPreset.detectActive(
            colorFilter = false,
            colorFilterValue = 0,
            colorFilterMode = 0,
            customBrightness = false,
            customBrightnessValue = 0,
            grayscale = false,
            invertedColors = false,
            smartInvertColors = true,
            paperWhitePoint = 25,
            paperGammaContrast = 0,
            paperBlackPoint = 0,
            sharpening = 50,
            denoise = 0,
            binarization = 0,
        )
        assertNull(custom)
    }

    private class MutablePreferenceStore : PreferenceStore {
        private val values = mutableMapOf<String, Any?>()

        private fun <T> pref(key: String, defaultValue: T): Preference<T> = object : Preference<T> {
            override fun key(): String = key

            @Suppress("UNCHECKED_CAST")
            override fun get(): T = if (values.containsKey(key)) values[key] as T else defaultValue

            override fun isSet(): Boolean = values.containsKey(key)

            override fun delete() {
                values.remove(key)
            }

            override fun defaultValue(): T = defaultValue

            override fun changes(): Flow<T> = MutableStateFlow(get())

            override fun stateIn(scope: CoroutineScope): StateFlow<T> =
                changes().stateIn(scope, SharingStarted.Eagerly, get())

            override fun set(value: T) {
                values[key] = value
            }
        }

        override fun getString(key: String, defaultValue: String): Preference<String> = pref(key, defaultValue)
        override fun getLong(key: String, defaultValue: Long): Preference<Long> = pref(key, defaultValue)
        override fun getInt(key: String, defaultValue: Int): Preference<Int> = pref(key, defaultValue)
        override fun getFloat(key: String, defaultValue: Float): Preference<Float> = pref(key, defaultValue)
        override fun getBoolean(key: String, defaultValue: Boolean): Preference<Boolean> = pref(key, defaultValue)
        override fun getStringSet(key: String, defaultValue: Set<String>): Preference<Set<String>> =
            pref(key, defaultValue)

        override fun <T> getObject(
            key: String,
            defaultValue: T,
            serializer: (T) -> String,
            deserializer: (String) -> T,
        ): Preference<T> = pref(key, defaultValue)

        override fun getAll(): Map<String, *> = values.toMap()
    }

    @Test
    fun applyToRoutesColorFieldsToSeriesOverrideWhenActive() {
        val prefs = ReaderPreferences(MutablePreferenceStore())
        prefs.colorVibrance().set(10)
        prefs.colorWarmth().set(-5)
        prefs.colorProtectSkin().set(false)
        prefs.sharpening().set(50)
        prefs.deband().set(35)
        prefs.paperWhitePoint().set(25)
        prefs.grayscale().set(true)
        prefs.setColorOverride(
            7L,
            ReaderColorTheme(
                vibrance = 10,
                warmth = -5,
                protect = false,
                sharpening = 50,
                deband = 35,
                whitePoint = 25,
                grayscale = true,
                colorFilterValue = 0x44332211,
                colorFilterMode = 3,
                lutId = "builtin:05_color_manhwa_vivid",
                lutStrength = 72,
            ),
        )

        ReaderVisualPreset.MANHWA_VIVID.applyTo(prefs, mangaId = 7L)

        // All per-series fields route into the override while global prefs stay untouched.
        assertEquals(10, prefs.colorVibrance().get())
        assertEquals(-5, prefs.colorWarmth().get())
        assertEquals(false, prefs.colorProtectSkin().get())
        assertEquals(50, prefs.sharpening().get())
        assertEquals(35, prefs.deband().get())
        assertEquals(25, prefs.paperWhitePoint().get())
        assertEquals(true, prefs.grayscale().get())
        val override = prefs.getColorOverride(7L)!!
        assertEquals(40, override.vibrance)
        assertEquals(0, override.warmth)
        assertEquals(true, override.protect)
        assertEquals(22, override.sharpening)
        assertEquals(10, override.denoise)
        assertEquals(0, override.deband)
        assertEquals(6, override.whitePoint)
        assertEquals(false, override.grayscale)
        assertEquals(0x44332211, override.colorFilterValue)
        assertEquals(3, override.colorFilterMode)
        assertEquals("builtin:05_color_manhwa_vivid", override.lutId)
        assertEquals(72, override.lutStrength)
        // Dither remains global across series.
        assertEquals(true, prefs.colorDither().get())

        val merged = prefs.effectiveVisualProfile(7L)
        val detected = ReaderVisualPreset.detectActive(
            colorFilter = merged.colorFilter,
            colorFilterValue = merged.colorFilterValue,
            colorFilterMode = merged.colorFilterMode,
            customBrightness = merged.customBrightness,
            customBrightnessValue = merged.customBrightnessValue,
            grayscale = merged.grayscale,
            invertedColors = merged.invertedColors,
            smartInvertColors = merged.smartInvertColors,
            paperWhitePoint = merged.whitePoint,
            paperGammaContrast = merged.gamma,
            paperBlackPoint = merged.blackPoint,
            sharpening = merged.sharpening,
            denoise = merged.denoise,
            binarization = merged.binarization,
            vibrance = merged.vibrance,
            warmth = merged.warmth,
            protect = merged.protect,
            deband = merged.deband,
        )
        assertEquals(ReaderVisualPreset.MANHWA_VIVID, detected)

        // Without an active override, global color fields update directly while global LUT stays intact.
        prefs.lutId().set("builtin:01_universal_warm_paper")
        prefs.lutStrength().set(65)
        ReaderVisualPreset.ORIGINAL.applyTo(prefs, mangaId = 99L)
        assertEquals(0, prefs.colorVibrance().get())
        assertEquals(0, prefs.colorWarmth().get())
        assertEquals(true, prefs.colorProtectSkin().get())
        assertEquals(0, prefs.sharpening().get())
        assertEquals(0, prefs.deband().get())
        assertEquals(false, prefs.grayscale().get())
        assertEquals("builtin:01_universal_warm_paper", prefs.lutId().get())
        assertEquals(65, prefs.lutStrength().get())
        assertNull(prefs.getColorOverride(99L))

        // Deband mismatch must prevent preset detection.
        assertNull(
            ReaderVisualPreset.detectActive(
                colorFilter = ReaderVisualPreset.ORIGINAL.colorFilter,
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
                deband = 20,
            ),
        )

        // BW_INK_MASTER preserves warmth capability (grayscale = false) while zeroing vibrance.
        assertEquals(false, ReaderVisualPreset.BW_INK_MASTER.grayscale)
        assertEquals(0, ReaderVisualPreset.BW_INK_MASTER.vibrance)
    }
}
