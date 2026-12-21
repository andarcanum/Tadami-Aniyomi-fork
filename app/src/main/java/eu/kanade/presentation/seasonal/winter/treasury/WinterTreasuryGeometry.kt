package eu.kanade.presentation.seasonal.winter.treasury

/**
 * The five winter treasury relics displayed on the diorama tree and in the hub sheet.
 */
enum class WinterTreasuryRelic {
    NENGAJO,
    THEME,
    WASHI,
    RING,
    HATSUYOMI,
}

/** Reference phone dimensions (px/dp) matching the approved winter treasury prototype. */
const val WINTER_TREASURY_REF_WIDTH = 390f
const val WINTER_TREASURY_REF_HEIGHT = 844f

/**
 * Normalized control points of the two garland arcs in the 390×844 reference stage.
 * Shared by both the Canvas curve renderer and ornament pin anchors so pins never float.
 */
const val UPPER_GARLAND_X0 = 6f
const val UPPER_GARLAND_Y0 = 132f
const val UPPER_GARLAND_XC = 195f
const val UPPER_GARLAND_YC = 224f
const val UPPER_GARLAND_X1 = 384f
const val UPPER_GARLAND_Y1 = 132f

const val LOWER_WIRE_X0 = 96f
const val LOWER_WIRE_Y0 = 282f
const val LOWER_WIRE_XC = 195f
const val LOWER_WIRE_YC = 314f
const val LOWER_WIRE_X1 = 294f
const val LOWER_WIRE_Y1 = 288f

/** Anchor point and pendulum physics parameters for a single hanging ornament. */
data class WinterOrnamentAnchor(
    val relic: WinterTreasuryRelic,
    val xPx: Float,
    val yPx: Float,
    val cordLengthDp: Float,
    val mass: Float,
    val showPin: Boolean,
)

/** Clamped screen-space placement for a character speech bubble inside the diorama stage. */
data class WhisperPlacement(
    val leftPx: Float,
    val topPx: Float,
    val pointerOffsetXFraction: Float,
)

/** Five warm, concise bilingual whisper lines spoken by Ded Moroz on tap. */
val DED_WHISPER_BILINGUAL: List<eu.kanade.presentation.seasonal.winter.WinterBilingualLine> = listOf(
    eu.kanade.presentation.seasonal.winter.WinterBilingualLine(
        ru = "С Новым годом, читатель. Пусть зима будет мягкой.",
        en = "Happy New Year, reader. May this winter be gentle.",
    ),
    eu.kanade.presentation.seasonal.winter.WinterBilingualLine(
        ru = "Любимые миры греют лучше любого очага.",
        en = "Favorite worlds warm better than any hearth.",
    ),
    eu.kanade.presentation.seasonal.winter.WinterBilingualLine(
        ru = "Троньте шар — на ёлке хранятся ваши награды.",
        en = "Touch the globe — your rewards hang on the tree.",
    ),
    eu.kanade.presentation.seasonal.winter.WinterBilingualLine(
        ru = "У каждой хорошей книги свой тихий вечер.",
        en = "Every good book has its own quiet evening.",
    ),
    eu.kanade.presentation.seasonal.winter.WinterBilingualLine(
        ru = "Пусть в новом году хватает времени на длинные арки.",
        en = "May the new year leave plenty of time for long arcs.",
    ),
)

/** Five warm, concise bilingual whisper lines spoken by Snegurochka on tap. */
val SNEG_WHISPER_BILINGUAL: List<eu.kanade.presentation.seasonal.winter.WinterBilingualLine> = listOf(
    eu.kanade.presentation.seasonal.winter.WinterBilingualLine(
        ru = "Пусть первая глава 2027-го окажется тёплой.",
        en = "May the first chapter of 2027 feel warm.",
    ),
    eu.kanade.presentation.seasonal.winter.WinterBilingualLine(
        ru = "Проведите по снегу — оживите зимнюю метель.",
        en = "Swipe the snow to wake a winter flurry.",
    ),
    eu.kanade.presentation.seasonal.winter.WinterBilingualLine(
        ru = "Внутри шара собраны все пять ваших реликвий.",
        en = "All five of your relics rest inside the globe.",
    ),
    eu.kanade.presentation.seasonal.winter.WinterBilingualLine(
        ru = "Игрушки на ветвях можно качнуть лёгким движением.",
        en = "Give the ornaments a gentle nudge to swing them.",
    ),
    eu.kanade.presentation.seasonal.winter.WinterBilingualLine(
        ru = "Тёплого чая и спокойных вечеров без спешки.",
        en = "Warm tea and unhurried evenings ahead.",
    ),
)

fun dedWhisperLines(isRussian: Boolean): List<String> = DED_WHISPER_BILINGUAL.map { it.pick(isRussian) }

fun snegWhisperLines(isRussian: Boolean): List<String> = SNEG_WHISPER_BILINGUAL.map { it.pick(isRussian) }

val DED_WHISPER_LINES: List<String>
    get() = dedWhisperLines(eu.kanade.presentation.seasonal.winter.isWinterRussianDefaultLocale())

val SNEG_WHISPER_LINES: List<String>
    get() = snegWhisperLines(eu.kanade.presentation.seasonal.winter.isWinterRussianDefaultLocale())

private fun quadraticBezier(p0: Float, pc: Float, p1: Float, t: Float): Float {
    val u = 1f - t
    return u * u * p0 + 2f * u * t * pc + t * t * p1
}

/**
 * Evaluates the upper garland quadratic Bézier Y coordinate at [xPx] for a stage of
 * size ([widthPx], [heightPx]).
 */
fun upperGarlandY(xPx: Float, widthPx: Float, heightPx: Float): Float {
    if (widthPx <= 0f || heightPx <= 0f) return 0f
    val x0 = (UPPER_GARLAND_X0 / WINTER_TREASURY_REF_WIDTH) * widthPx
    val x1 = (UPPER_GARLAND_X1 / WINTER_TREASURY_REF_WIDTH) * widthPx
    val y0 = (UPPER_GARLAND_Y0 / WINTER_TREASURY_REF_HEIGHT) * heightPx
    val yc = (UPPER_GARLAND_YC / WINTER_TREASURY_REF_HEIGHT) * heightPx
    val y1 = (UPPER_GARLAND_Y1 / WINTER_TREASURY_REF_HEIGHT) * heightPx
    val t = (xPx - x0) / (x1 - x0)
    return quadraticBezier(y0, yc, y1, t)
}

/**
 * Evaluates the lower branch wire quadratic Bézier Y coordinate at [xPx] for a stage of
 * size ([widthPx], [heightPx]).
 */
fun lowerWireY(xPx: Float, widthPx: Float, heightPx: Float): Float {
    if (widthPx <= 0f || heightPx <= 0f) return 0f
    val x0 = (LOWER_WIRE_X0 / WINTER_TREASURY_REF_WIDTH) * widthPx
    val x1 = (LOWER_WIRE_X1 / WINTER_TREASURY_REF_WIDTH) * widthPx
    val y0 = (LOWER_WIRE_Y0 / WINTER_TREASURY_REF_HEIGHT) * heightPx
    val yc = (LOWER_WIRE_YC / WINTER_TREASURY_REF_HEIGHT) * heightPx
    val y1 = (LOWER_WIRE_Y1 / WINTER_TREASURY_REF_HEIGHT) * heightPx
    val t = (xPx - x0) / (x1 - x0)
    return quadraticBezier(y0, yc, y1, t)
}

/**
 * Computes exact anchor positions for all five ornaments so pinned relics always sit
 * squarely on their corresponding garland arc and Hatsuyomi nestles on the center branch.
 */
fun resolveOrnamentAnchors(widthPx: Float, heightPx: Float): List<WinterOrnamentAnchor> {
    val scaleX = widthPx / WINTER_TREASURY_REF_WIDTH
    val scaleY = heightPx / WINTER_TREASURY_REF_HEIGHT
    val nengajoX = 78f * scaleX
    val themeX = 312f * scaleX
    val washiX = 132f * scaleX
    val ringX = 258f * scaleX
    val hatsuyomiX = 195f * scaleX

    return listOf(
        WinterOrnamentAnchor(
            relic = WinterTreasuryRelic.NENGAJO,
            xPx = nengajoX,
            yPx = upperGarlandY(nengajoX, widthPx, heightPx),
            cordLengthDp = 46f,
            mass = 1.15f,
            showPin = true,
        ),
        WinterOrnamentAnchor(
            relic = WinterTreasuryRelic.THEME,
            xPx = themeX,
            yPx = upperGarlandY(themeX, widthPx, heightPx),
            cordLengthDp = 46f,
            mass = 1.0f,
            showPin = true,
        ),
        WinterOrnamentAnchor(
            relic = WinterTreasuryRelic.WASHI,
            xPx = washiX,
            yPx = lowerWireY(washiX, widthPx, heightPx),
            cordLengthDp = 30f,
            mass = 0.92f,
            showPin = true,
        ),
        WinterOrnamentAnchor(
            relic = WinterTreasuryRelic.RING,
            xPx = ringX,
            yPx = lowerWireY(ringX, widthPx, heightPx),
            cordLengthDp = 30f,
            mass = 0.96f,
            showPin = true,
        ),
        WinterOrnamentAnchor(
            relic = WinterTreasuryRelic.HATSUYOMI,
            xPx = hatsuyomiX,
            yPx = 366f * scaleY,
            cordLengthDp = 22f,
            mass = 0.88f,
            showPin = false,
        ),
    )
}

/**
 * Clamps a whisper speech bubble strictly within horizontal stage margins and below
 * [topSafeInset], while keeping its tail pointer aimed toward [anchorX].
 */
fun resolveWhisperBubbleBounds(
    anchorX: Float,
    anchorTopY: Float,
    bubbleWidth: Float,
    bubbleHeight: Float,
    stageWidth: Float,
    topSafeInset: Float,
    horizontalMarginPx: Float,
): WhisperPlacement {
    val maxLeft = (stageWidth - horizontalMarginPx - bubbleWidth).coerceAtLeast(horizontalMarginPx)
    val leftPx = (anchorX - bubbleWidth * 0.5f).coerceIn(horizontalMarginPx, maxLeft)
    val topPx = (anchorTopY - bubbleHeight).coerceAtLeast(topSafeInset)
    val pointerOffsetXFraction = if (bubbleWidth > 0f) {
        ((anchorX - leftPx) / bubbleWidth).coerceIn(0.15f, 0.85f)
    } else {
        0.5f
    }
    return WhisperPlacement(
        leftPx = leftPx,
        topPx = topPx,
        pointerOffsetXFraction = pointerOffsetXFraction,
    )
}

/**
 * Counts how many of the five winter treasury relics are currently active.
 * Nengajo is always counted (minimum 1, maximum 5).
 */
fun countActiveRelics(
    themeApplied: Boolean,
    washiApplied: Boolean,
    ringEnabled: Boolean,
    hatsuyomiTitle: String,
): Int {
    var count = 1
    if (themeApplied) count++
    if (washiApplied) count++
    if (ringEnabled) count++
    if (hatsuyomiTitle.isNotBlank()) count++
    return count
}
