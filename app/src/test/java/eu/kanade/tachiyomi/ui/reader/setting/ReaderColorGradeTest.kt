package eu.kanade.tachiyomi.ui.reader.setting

import io.kotest.matchers.floats.shouldBeGreaterThan
import io.kotest.matchers.floats.shouldBeLessThan
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class ReaderColorGradeTest {

    @Test
    fun `resolveReaderColorGrade enforces gates on API 33 and allows negative warmth`(): Unit {
        val warm = ReaderColorTheme(vibrance = 40, warmth = 15, protect = true)
        val normal = resolveReaderColorGrade(
            theme = warm,
            ditherPref = true,
            binarization = 0,
            grayscale = false,
            invertedColors = false,
            isEInk = false,
            isApi33Plus = true,
        )
        normal.colorGate shouldBe false
        normal.oklabActive shouldBe true
        normal.vibrance shouldBe 40
        normal.warmth shouldBe 15
        normal.ditherEnabled shouldBe true

        val coolingOnly = resolveReaderColorGrade(
            theme = ReaderColorTheme(vibrance = 0, warmth = -35, protect = true),
            ditherPref = true,
            binarization = 0,
            grayscale = false,
            invertedColors = false,
            isEInk = false,
            isApi33Plus = true,
        )
        coolingOnly.oklabActive shouldBe true
        coolingOnly.warmth shouldBe -35

        val binGated = resolveReaderColorGrade(
            theme = warm,
            ditherPref = true,
            binarization = 20,
            grayscale = false,
            invertedColors = false,
            isEInk = false,
            isApi33Plus = true,
        )
        binGated.colorGate shouldBe true
        binGated.oklabActive shouldBe false
        binGated.vibrance shouldBe 0
        binGated.warmth shouldBe 0
        binGated.ditherEnabled shouldBe false

        val grayGated = resolveReaderColorGrade(
            theme = warm,
            ditherPref = true,
            binarization = 0,
            grayscale = true,
            invertedColors = false,
            isEInk = false,
            isApi33Plus = true,
        )
        grayGated.colorGate shouldBe true
        grayGated.oklabActive shouldBe false
        grayGated.ditherEnabled shouldBe true

        val invertGated = resolveReaderColorGrade(
            theme = warm,
            ditherPref = true,
            binarization = 0,
            grayscale = false,
            invertedColors = true,
            isEInk = false,
            isApi33Plus = true,
        )
        invertGated.colorGate shouldBe true
        invertGated.oklabActive shouldBe false

        val einkGated = resolveReaderColorGrade(
            theme = warm,
            ditherPref = true,
            binarization = 0,
            grayscale = false,
            invertedColors = false,
            isEInk = true,
            isApi33Plus = true,
        )
        einkGated.colorGate shouldBe true
        einkGated.oklabActive shouldBe false
        einkGated.ditherEnabled shouldBe false

        val flinging = resolveReaderColorGrade(
            theme = warm,
            ditherPref = true,
            binarization = 0,
            grayscale = false,
            invertedColors = false,
            isEInk = false,
            isApi33Plus = true,
            isFling = true,
        )
        flinging.oklabActive shouldBe true
        flinging.ditherEnabled shouldBe false
    }

    @Test
    fun `resolveReaderColorGrade computes legacy saturation and gates on API below 33`(): Unit {
        val warm = ReaderColorTheme(vibrance = 40, warmth = 25, protect = true)
        val legacy = resolveReaderColorGrade(
            theme = warm,
            ditherPref = true,
            binarization = 30,
            grayscale = false,
            invertedColors = false,
            isEInk = false,
            isApi33Plus = false,
        )
        legacy.oklabActive shouldBe false
        legacy.warmth shouldBe 0
        legacy.ditherEnabled shouldBe false
        legacy.legacySaturation shouldBe 1.3f

        val legacyGray = resolveReaderColorGrade(
            theme = warm,
            ditherPref = true,
            binarization = 0,
            grayscale = true,
            invertedColors = false,
            isEInk = false,
            isApi33Plus = false,
        )
        legacyGray.legacySaturation shouldBe 1f

        val legacyEink = resolveReaderColorGrade(
            theme = warm,
            ditherPref = true,
            binarization = 0,
            grayscale = false,
            invertedColors = false,
            isEInk = true,
            isApi33Plus = false,
        )
        legacyEink.legacySaturation shouldBe 1f
    }

    @Test
    fun `overrides JSON round trips clamps values and handles corrupt input`(): Unit {
        ReaderColorOverrides.decode("") shouldBe emptyMap()
        ReaderColorOverrides.decode("{not-json") shouldBe emptyMap()
        ReaderColorOverrides.decode("""{"abc":{"vibrance":20}}""") shouldBe emptyMap()

        val initial = ReaderColorOverrides.put(
            raw = "",
            mangaId = 42L,
            theme = ReaderColorTheme(vibrance = 150, warmth = -90, protect = false),
        )
        val decoded = ReaderColorOverrides.decode(initial)
        decoded[42L] shouldBe ReaderColorTheme(vibrance = 100, warmth = -50, protect = false)

        val global = ReaderColorTheme(vibrance = 15, warmth = 5, protect = true)
        ReaderColorOverrides.resolveEffective(global, decoded, null) shouldBe global
        ReaderColorOverrides.resolveEffective(global, decoded, 99L) shouldBe global
        ReaderColorOverrides.resolveEffective(global, decoded, 42L) shouldBe
            ReaderColorTheme(vibrance = 100, warmth = -50, protect = false)

        val removed = ReaderColorOverrides.remove(initial, 42L)
        removed shouldBe ""
        ReaderColorOverrides.decode(removed) shouldBe emptyMap()
    }

    @Test
    fun `stage 1 JSON inherits global legacy fields and explicit zero overrides global`(): Unit {
        val global = ReaderVisualProfile(
            vibrance = 15,
            warmth = 5,
            protect = true,
            whitePoint = 20,
            gamma = 10,
            blackPoint = 8,
            sharpening = 35,
            denoise = 15,
            deband = 25,
            binarization = 0,
            grayscale = true,
            invertedColors = true,
            smartInvertColors = false,
            customBrightness = true,
            customBrightnessValue = -20,
            colorFilter = true,
            colorFilterValue = 0x33FF0000,
            colorFilterMode = 2,
        )

        val stage1Decoded = ReaderColorOverrides.decode("""{"1":{"vibrance":80,"warmth":0,"protect":true}}""")
        val inherited = ReaderColorOverrides.resolveEffectiveProfile(global, stage1Decoded, 1L)
        inherited.vibrance shouldBe 80
        inherited.warmth shouldBe 0
        inherited.protect shouldBe true
        inherited.whitePoint shouldBe 20
        inherited.sharpening shouldBe 35
        inherited.deband shouldBe 25
        inherited.grayscale shouldBe true
        inherited.customBrightness shouldBe true
        inherited.customBrightnessValue shouldBe -20
        inherited.colorFilter shouldBe true
        inherited.colorFilterMode shouldBe 2

        val fullOverride = ReaderColorTheme(
            vibrance = 0,
            warmth = -10,
            protect = false,
            whitePoint = 0,
            deband = 0,
            sharpening = 0,
            grayscale = false,
            invertedColors = false,
            customBrightness = false,
            colorFilter = false,
            lutId = "lut-42",
            lutStrength = 65,
        )
        val encoded = ReaderColorOverrides.put("", 7L, fullOverride)
        val redecoded = ReaderColorOverrides.decode(encoded)
        val merged = ReaderColorOverrides.resolveEffectiveProfile(global, redecoded, 7L)
        merged.vibrance shouldBe 0
        merged.warmth shouldBe -10
        merged.whitePoint shouldBe 0
        merged.deband shouldBe 0
        merged.sharpening shouldBe 0
        merged.grayscale shouldBe false
        merged.invertedColors shouldBe false
        merged.customBrightness shouldBe false
        merged.colorFilter shouldBe false
        merged.lutId shouldBe "lut-42"
        merged.lutStrength shouldBe 65
        // Unspecified fields in the partial override still inherit from global.
        merged.gamma shouldBe 10
        merged.denoise shouldBe 15
    }

    @Test
    fun `resolveReaderWindowColorMode enforces HDR over WCG over DEFAULT`(): Unit {
        resolveReaderWindowColorMode(
            isHdr = true,
            wideColorGamutEnabled = true,
            supportsWideColorGamut = true,
            isEInk = false,
        ) shouldBe ReaderWindowColorMode.HDR

        resolveReaderWindowColorMode(
            isHdr = true,
            wideColorGamutEnabled = false,
            supportsWideColorGamut = false,
            isEInk = true,
        ) shouldBe ReaderWindowColorMode.HDR

        resolveReaderWindowColorMode(
            isHdr = false,
            wideColorGamutEnabled = true,
            supportsWideColorGamut = true,
            isEInk = false,
        ) shouldBe ReaderWindowColorMode.WIDE_COLOR_GAMUT

        resolveReaderWindowColorMode(
            isHdr = false,
            wideColorGamutEnabled = true,
            supportsWideColorGamut = true,
            isEInk = true,
        ) shouldBe ReaderWindowColorMode.DEFAULT

        resolveReaderWindowColorMode(
            isHdr = false,
            wideColorGamutEnabled = true,
            supportsWideColorGamut = false,
            isEInk = false,
        ) shouldBe ReaderWindowColorMode.DEFAULT

        resolveReaderWindowColorMode(
            isHdr = false,
            wideColorGamutEnabled = false,
            supportsWideColorGamut = true,
            isEInk = false,
        ) shouldBe ReaderWindowColorMode.DEFAULT
    }

    @Test
    fun `oklab mirror protects skin tones guards neutrals cools negative warmth and clamps gamut`(): Unit {
        val skin = ReaderOklabMath.Rgb(0xE7 / 255f, 0xBF / 255f, 0xA4 / 255f)
        val skinProtected = ReaderOklabMath.gradeRgb(skin, vibrance = 0.4f, warmth = 0f, protectSkin = true)
        val skinFree = ReaderOklabMath.gradeRgb(skin, vibrance = 0.4f, warmth = 0f, protectSkin = false)
        skinProtected.skinWeight shouldBeGreaterThan 0.5f
        val deltaProtected = skinProtected.chromaAfter / skinProtected.chromaBefore - 1f
        val deltaFree = skinFree.chromaAfter / skinFree.chromaBefore - 1f
        deltaProtected shouldBeLessThan deltaFree * 0.5f

        val paper = ReaderOklabMath.Rgb(0xF4 / 255f, 0xF1 / 255f, 0xEA / 255f)
        val paperRes = ReaderOklabMath.gradeRgb(paper, vibrance = 0.4f, warmth = 0f, protectSkin = true)
        val paperDelta = paperRes.chromaAfter / paperRes.chromaBefore - 1f
        paperDelta shouldBeLessThan 0.12f

        val sky = ReaderOklabMath.Rgb(0x7F / 255f, 0xB3 / 255f, 0xD9 / 255f)
        val skyRes = ReaderOklabMath.gradeRgb(sky, vibrance = 0.4f, warmth = 0f, protectSkin = true)
        val skyDelta = skyRes.chromaAfter / skyRes.chromaBefore - 1f
        skyDelta shouldBeGreaterThan 0.18f

        val cooled = ReaderOklabMath.gradeRgb(paper, vibrance = 0f, warmth = -0.7f, protectSkin = true)
        val origLab = ReaderOklabMath.srgbToOklab(paper)
        val cooledLab = ReaderOklabMath.srgbToOklab(cooled.rgb)
        cooledLab.b shouldBeLessThan origLab.b

        val scarlet = ReaderOklabMath.Rgb(0xC7 / 255f, 0x39 / 255f, 0x3B / 255f)
        val clamped = ReaderOklabMath.gradeRgb(scarlet, vibrance = 1f, warmth = 0.8f, protectSkin = false)
        clamped.gamutClamped shouldBe true
        (clamped.rgb.r in 0f..1f && clamped.rgb.g in 0f..1f && clamped.rgb.b in 0f..1f) shouldBe true
    }
}
