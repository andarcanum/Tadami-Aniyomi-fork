package eu.kanade.presentation.seasonal.winter

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import eu.kanade.presentation.theme.AuroraColors
import eu.kanade.presentation.theme.AuroraTheme
import kotlinx.coroutines.delay
import tachiyomi.i18n.aniyomi.AYMR
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit
import java.util.Locale

internal const val WINTER_AMULET_VISUAL_HEIGHT_DP = 30
private const val AMULET_MIN_TOUCH_TARGET_DP = 48

private val WarmRelicRingColor = Color(0xFFE8B95C)
private val WarmRelicGlowColor = Color(0xFFF8E3AE)
private val CoolRelicRingColor = Color(0xFF9FD0FF)
private val CoolRelicGlowColor = Color(0xFFE2F3FF)

/**
 * Serif kanji shown in the seasonal amulet seal: 冬 (winter), 賀 (congratulation) or 吉 (fortune).
 */
internal fun winterAmuletGlyph(act: WinterAct): String = when (act) {
    WinterAct.ACT1_ANTICIPATION -> "冬"
    WinterAct.ACT2_NEW_YEARS_EVE -> "賀"
    WinterAct.ACT3_HOLIDAYS -> "吉"
    WinterAct.OFF -> "冬"
}

/**
 * The New Year that the winter visuals celebrate: in December it is the upcoming year,
 * during the January holidays it is the year that has just begun.
 */
internal fun winterTargetYear(nowMillis: Long, zone: ZoneId = ZoneId.systemDefault()): Int {
    val now = ZonedDateTime.ofInstant(Instant.ofEpochMilli(nowMillis), zone)
    return if (now.monthValue == 1) now.year else now.year + 1
}

/**
 * Honest capsule label for the current act:
 * - Act I: whole days left until New Year's Day ("10 дн." on Dec 22);
 * - Act II: countdown to local midnight ("HH:mm:ss", or "N дн." when more than a day away);
 * - Act III: the New Year year ("2027").
 *
 * Pure and clock-injected so the countdown logic can be unit tested without a real clock.
 */
internal fun winterAmuletLabel(
    act: WinterAct,
    nowMillis: Long,
    zone: ZoneId = ZoneId.systemDefault(),
    canUnsealEnvelope: Boolean = false,
    isRussian: Boolean = isWinterRussianDefaultLocale(),
): String {
    val now = ZonedDateTime.ofInstant(Instant.ofEpochMilli(nowMillis), zone)
    return when (act) {
        WinterAct.ACT1_ANTICIPATION -> {
            val targetYear = winterTargetYear(nowMillis, zone)
            val newYearDay = LocalDate.of(targetYear, 1, 1)
            val days = ChronoUnit.DAYS.between(now.toLocalDate(), newYearDay).coerceAtLeast(0L)
            resolveWinterMoko(AYMR.strings.winter_amulet_days, days.toString())
        }

        WinterAct.ACT2_NEW_YEARS_EVE -> {
            // Act II also covers Jan 1-2 (and ACT2_MIDNIGHT debug override); once unsealable show the arrived year.
            if (canUnsealEnvelope || now.monthValue == 1) {
                winterTargetYear(nowMillis, zone).toString()
            } else {
                val nyeMidnight = ZonedDateTime.of(now.year + 1, 1, 1, 0, 0, 0, 0, zone)
                val targetMidnight = if (ChronoUnit.DAYS.between(now.toLocalDate(), nyeMidnight.toLocalDate()) > 1L) {
                    // Forced Act II debug override outside Dec 31: count down to today's midnight.
                    now.toLocalDate().plusDays(1).atStartOfDay(zone)
                } else {
                    nyeMidnight
                }
                val remainingMillis = (targetMidnight.toInstant().toEpochMilli() - nowMillis).coerceAtLeast(0L)
                // Round up so the capsule never shows 00:00:00 before the actual midnight.
                val totalSeconds = (remainingMillis + 999L) / 1000L
                if (totalSeconds >= 86_400L) {
                    "24:00:00"
                } else {
                    val hours = totalSeconds / 3600L
                    val minutes = (totalSeconds / 60L) % 60L
                    val seconds = totalSeconds % 60L
                    String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
                }
            }
        }

        WinterAct.ACT3_HOLIDAYS -> winterTargetYear(nowMillis, zone).toString()
        WinterAct.OFF -> winterTargetYear(nowMillis, zone).toString()
    }
}

internal fun winterRelicRingColor(profile: WinterThermalProfile): Color = when (profile) {
    WinterThermalProfile.WARM_HEARTH -> WarmRelicRingColor
    WinterThermalProfile.COOL_AURORA -> CoolRelicRingColor
}

internal fun winterRelicGlowColor(profile: WinterThermalProfile): Color = when (profile) {
    WinterThermalProfile.WARM_HEARTH -> WarmRelicGlowColor
    WinterThermalProfile.COOL_AURORA -> CoolRelicGlowColor
}

/**
 * Compact festive streak pill (`🔥 N`) styled in the winter lacquer-red / cool-aurora
 * capsule palette with gold top-rim light (and monochrome E-Ink fallback). Lives in the
 * normal `HomeHeaderLayoutElement.Streak` slot above the avatar while the countdown
 * amulet sits cleanly below the avatar.
 */
@Composable
fun WinterSeasonalStreakBadge(
    winterState: WinterSeasonState,
    currentStreak: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = AuroraTheme.colors
    val palette = resolveAmuletPalette(winterState = winterState, colors = colors)
    val capsuleShape = RoundedCornerShape(50)
    val rimBrush = if (colors.isEInk) {
        Brush.verticalGradient(listOf(colors.textPrimary, colors.textPrimary))
    } else {
        Brush.verticalGradient(
            colorStops = arrayOf(
                0.0f to palette.border.copy(alpha = 0.78f),
                0.35f to palette.border.copy(alpha = 0.24f),
                1.0f to palette.border.copy(alpha = 0.08f),
            ),
        )
    }

    Row(
        modifier = modifier
            .height(26.dp)
            .clip(capsuleShape)
            .background(palette.capsuleBrush, capsuleShape)
            .border(if (colors.isEInk) 1.5.dp else 1.dp, rimBrush, capsuleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Rounded.LocalFireDepartment,
            contentDescription = null,
            tint = if (colors.isEInk) colors.textPrimary else lerp(colors.accent, Color(0xFFFFB74D), 0.35f),
            modifier = Modifier.size(13.dp),
        )
        Spacer(Modifier.width(2.5.dp))
        Text(
            text = currentStreak.toString(),
            color = palette.content,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false,
        )
    }
}

/**
 * Compact living Seasonal Amulet Seal.
 *
 * Visual body is a 34 dp crimson-gold (warm hearth) or polar-sapphire (cool aurora)
 * capsule with a serif kanji seal and the honest countdown; the clickable wrapper keeps
 * the required 48 dp minimum touch target. On E-Ink the capsule is drawn strictly from
 * [AuroraTheme.colors] — no seasonal palette leaks into monochrome themes.
 */
@Composable
fun WinterHomeHeaderAmulet(
    winterState: WinterSeasonState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    WinterSeasonalStreakCapsule(
        winterState = winterState,
        currentStreak = null,
        onClick = onClick,
        modifier = modifier,
    )
}

/**
 * Unified seasonal header capsule that merges the active reading streak (`🔥 N`) with
 * the winter kanji seal and countdown (`冬 12 дн.` / `賀 HH:mm:ss` / `賀 2027`) in
 * Tadami's top-rim optical surface style. Reverts seamlessly to the normal streak badge
 * when the winter season ends (`WinterAct.OFF`) without touching streak persistence.
 */
@Composable
fun WinterSeasonalStreakCapsule(
    winterState: WinterSeasonState,
    currentStreak: Int?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = AuroraTheme.colors
    val shouldTick = when (winterState.act) {
        WinterAct.ACT2_NEW_YEARS_EVE ->
            !winterState.canUnsealEnvelope &&
                winterState.effectiveDate.monthValue != 1
        WinterAct.ACT1_ANTICIPATION -> true
        else -> false
    }
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    val nowMillis by produceState(
        initialValue = System.currentTimeMillis(),
        key1 = winterState.act,
        key2 = shouldTick,
    ) {
        if (!shouldTick) return@produceState
        val interval = when (winterState.act) {
            WinterAct.ACT2_NEW_YEARS_EVE -> 1_000L
            WinterAct.ACT1_ANTICIPATION -> 60_000L
            else -> return@produceState
        }
        while (true) {
            delay(interval)
            if (lifecycleOwner.lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)) {
                value = System.currentTimeMillis()
            }
        }
    }
    val isRussian = isWinterRussianLocale()
    val glyph = winterAmuletGlyph(winterState.act)
    val label = winterAmuletLabel(
        act = winterState.act,
        nowMillis = nowMillis,
        canUnsealEnvelope = winterState.canUnsealEnvelope,
        isRussian = isRussian,
    )
    val palette = resolveAmuletPalette(winterState = winterState, colors = colors)
    val capsuleShape = RoundedCornerShape(50)
    val rimBrush = if (colors.isEInk) {
        Brush.verticalGradient(listOf(colors.textPrimary, colors.textPrimary))
    } else {
        Brush.verticalGradient(
            colorStops = arrayOf(
                0.0f to palette.border.copy(alpha = 0.78f),
                0.35f to palette.border.copy(alpha = 0.24f),
                1.0f to palette.border.copy(alpha = 0.08f),
            ),
        )
    }

    Box(
        modifier = modifier
            .widthIn(min = AMULET_MIN_TOUCH_TARGET_DP.dp)
            .heightIn(min = AMULET_MIN_TOUCH_TARGET_DP.dp)
            .clip(capsuleShape)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.CenterEnd,
    ) {
        Row(
            modifier = Modifier
                .height(WINTER_AMULET_VISUAL_HEIGHT_DP.dp)
                .clip(capsuleShape)
                .background(palette.capsuleBrush, capsuleShape)
                .border(if (colors.isEInk) 1.5.dp else 1.dp, rimBrush, capsuleShape)
                .padding(start = if (currentStreak != null) 7.dp else 3.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (currentStreak != null) {
                Icon(
                    imageVector = Icons.Rounded.LocalFireDepartment,
                    contentDescription = null,
                    tint = if (colors.isEInk) colors.textPrimary else lerp(colors.accent, Color(0xFFFFB74D), 0.35f),
                    modifier = Modifier.size(13.dp),
                )
                Spacer(Modifier.width(2.dp))
                Text(
                    text = currentStreak.toString(),
                    color = palette.content,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false,
                )
                Box(
                    modifier = Modifier
                        .padding(horizontal = 6.dp)
                        .width(1.dp)
                        .height(14.dp)
                        .background(palette.border.copy(alpha = if (colors.isEInk) 0.8f else 0.35f)),
                )
            }
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(palette.sealBackground, CircleShape)
                    .border(0.75.dp, palette.border.copy(alpha = 0.55f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = glyph,
                    color = palette.sealContent,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Serif,
                    maxLines = 1,
                )
            }
            Spacer(Modifier.width(5.dp))
            Text(
                text = label,
                color = palette.content,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = if (winterState.act == WinterAct.ACT2_NEW_YEARS_EVE) {
                    FontFamily.Monospace
                } else {
                    FontFamily.Serif
                },
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

/**
 * Subtle avatar relic ring: a warm-gold or polar-sapphire halo with a soft layered glow
 * and two small relic studs. Static by design (no infinite animation) so the home header
 * keeps the same 0 FPS idle discipline as the snow layer; E-Ink is always skipped.
 */
fun Modifier.winterAvatarRelicRing(
    enabled: Boolean,
    isEInk: Boolean,
    ringColor: Color,
    glowColor: Color,
): Modifier {
    if (!enabled || isEInk) return this

    return this.drawWithContent {
        drawContent()

        val strokeWidth = 1.6.dp.toPx()
        val radius = (size.minDimension - strokeWidth) / 2f
        if (radius <= 0f) return@drawWithContent
        val center = Offset(size.width / 2f, size.height / 2f)
        val ringBrush = Brush.sweepGradient(
            colors = listOf(
                ringColor.copy(alpha = 0.95f),
                glowColor.copy(alpha = 0.55f),
                ringColor.copy(alpha = 0.95f),
                ringColor.copy(alpha = 0.35f),
                ringColor.copy(alpha = 0.95f),
            ),
            center = center,
        )

        // Layered wide strokes fake a soft glow without a blur pass.
        drawCircle(
            color = glowColor.copy(alpha = 0.10f),
            radius = radius + strokeWidth * 1.5f,
            center = center,
            style = Stroke(width = strokeWidth * 3.0f),
        )
        drawCircle(
            color = glowColor.copy(alpha = 0.18f),
            radius = radius + strokeWidth * 0.7f,
            center = center,
            style = Stroke(width = strokeWidth * 1.8f),
        )
        drawCircle(
            brush = ringBrush,
            radius = radius,
            center = center,
            style = Stroke(width = strokeWidth),
        )

        val studRadius = strokeWidth * 0.95f
        drawCircle(
            color = glowColor,
            radius = studRadius,
            center = Offset(center.x, center.y - radius),
        )
        drawCircle(
            color = glowColor.copy(alpha = 0.65f),
            radius = studRadius * 0.8f,
            center = Offset(center.x + radius, center.y),
        )
    }
}

private data class WinterAmuletPalette(
    val capsuleBrush: Brush,
    val border: Color,
    val content: Color,
    val sealBackground: Color,
    val sealContent: Color,
)

private fun resolveAmuletPalette(
    winterState: WinterSeasonState,
    colors: AuroraColors,
): WinterAmuletPalette {
    if (colors.isEInk) {
        return WinterAmuletPalette(
            capsuleBrush = Brush.verticalGradient(listOf(colors.surface, colors.surface)),
            border = colors.textPrimary,
            content = colors.textPrimary,
            sealBackground = colors.textPrimary,
            sealContent = colors.surface,
        )
    }

    return if (winterState.thermalProfile == WinterThermalProfile.WARM_HEARTH) {
        WinterAmuletPalette(
            capsuleBrush = Brush.verticalGradient(
                listOf(Color(0xFF7E1526), Color(0xFF4A0B16)),
            ),
            border = Color(0xFFE7BE74),
            content = Color(0xFFFCEBC7),
            sealBackground = Color(0xFFE7BE74),
            sealContent = Color(0xFF5A0F1D),
        )
    } else {
        WinterAmuletPalette(
            capsuleBrush = Brush.verticalGradient(
                listOf(Color(0xFF173B5C), Color(0xFF0B1F35)),
            ),
            border = Color(0xFF9FCDF5),
            content = Color(0xFFE1F2FF),
            sealBackground = Color(0xFFBFE3FF),
            sealContent = Color(0xFF0B1F35),
        )
    }
}
