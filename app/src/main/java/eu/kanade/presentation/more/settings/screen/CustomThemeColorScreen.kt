package eu.kanade.presentation.more.settings.screen

import android.app.Activity
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import dev.icerock.moko.resources.StringResource
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.presentation.util.Screen
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

private const val OPAQUE = -0x1000000

private class NamedPalette(val name: StringResource, val colors: List<Int>)

private fun palette(name: StringResource, vararg rgb: Int) = NamedPalette(name, rgb.map { it or OPAQUE })

private val PALETTES = listOf(
    palette(MR.strings.palette_isolation, 0x3F9DBF, 0xA9EEF2, 0xF2C640, 0xF28C3D, 0xF2704F),
    palette(MR.strings.palette_outrun, 0xFFFF33, 0xFFBB66, 0xFF7F73, 0xFF2DA5, 0x3A5599),
    palette(MR.strings.palette_raspberry, 0x7A0019, 0xF44662, 0x45D3E0, 0x33A1A8, 0x1F7066),
    palette(MR.strings.palette_cathodic, 0xA8246E, 0xF5174F, 0xF57345, 0xF9E066, 0x2E9496),
    palette(MR.strings.palette_bubblegum, 0xF9D387, 0xFA5F7A, 0xFA1F80, 0x22B3C4, 0x0DFFD5),
    palette(MR.strings.palette_springfield, 0x8AD3E0, 0xF59DFA, 0xBF85F2, 0xF0DA85, 0xADF285),
    palette(MR.strings.palette_spectral, 0x4A143D, 0xB03355, 0xFF4D45, 0xFF7345, 0xFF9442),
    palette(MR.strings.palette_beach_night, 0x25243A, 0x4F3A55, 0xA07066, 0xD68E6E, 0xFFBB6E),
    palette(MR.strings.palette_casual, 0x4F6E99, 0x8FA8C4, 0xF2DEB5, 0xEFBC85, 0xD99A7C),
    palette(MR.strings.palette_patagonia, 0x222F31, 0x8A967A, 0x5A6F5E, 0xADB097, 0xE0DEBA),
    palette(MR.strings.palette_lcd, 0x0F380F, 0x306230, 0x8BAC0F, 0x9BBC0F),
    palette(MR.strings.palette_pop, 0x00FF41, 0x33B5FF, 0xFF4DA6, 0xFFFF33),
    palette(
        MR.strings.palette_pico8,
        0x1D2B53, 0x7E2553, 0x008751, 0xAB5236, 0x5F574F, 0xC2C3C7, 0xFF004D,
        0xFFA300, 0xFFEC27, 0x00E436, 0x29ADFF, 0x83769C, 0xFF77A8, 0xFFCCAA,
    ),
)

private val HUE_COLORS = (0..360 step 30).map { Color(hsvArgb(it.toFloat(), 1f, 1f)) }

private fun hsvArgb(hue: Float, saturation: Float, value: Float): Int {
    return android.graphics.Color.HSVToColor(floatArrayOf(hue, saturation, value))
}

private fun hexLabel(argb: Int): String = String.format(java.util.Locale.US, "#%06X", argb and 0xFFFFFF)

object CustomThemeColorScreen : Screen() {

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val context = LocalContext.current
        val colorThemePref = remember { Injekt.get<UiPreferences>().colorTheme() }
        val savedColor = colorThemePref.get()

        val initialHsv = remember {
            FloatArray(3).also { android.graphics.Color.colorToHSV(savedColor, it) }
        }
        var hue by rememberSaveable { mutableFloatStateOf(initialHsv[0]) }
        var saturation by rememberSaveable { mutableFloatStateOf(initialHsv[1]) }
        var brightness by rememberSaveable { mutableFloatStateOf(initialHsv[2]) }
        val selectedArgb = hsvArgb(hue, saturation, brightness)

        fun select(argb: Int) {
            val out = FloatArray(3)
            android.graphics.Color.colorToHSV(argb, out)
            hue = out[0]
            saturation = out[1]
            brightness = out[2]
        }

        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(text = stringResource(MR.strings.pref_custom_theme_customization)) },
                    navigationIcon = {
                        IconButton(onClick = { navigator.pop() }) {
                            Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                        }
                    },
                )
            },
        ) { contentPadding ->
            LazyColumn(
                modifier = Modifier.fillMaxWidth().padding(contentPadding),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                item {
                    HueSaturationWheel(
                        hue = hue,
                        saturation = saturation,
                        selectedArgb = selectedArgb,
                        onChange = { newHue, newSaturation ->
                            hue = newHue
                            saturation = newSaturation
                        },
                        modifier = Modifier.widthIn(max = 320.dp).padding(horizontal = 24.dp, vertical = 8.dp),
                    )
                }
                item {
                    BrightnessBar(
                        hue = hue,
                        saturation = saturation,
                        brightness = brightness,
                        onChange = { brightness = it },
                        modifier = Modifier.widthIn(max = 320.dp).padding(horizontal = 24.dp, vertical = 12.dp),
                    )
                }
                item {
                    Row(
                        modifier = Modifier.padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ColorPreview(argb = savedColor)
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null,
                            modifier = Modifier.padding(horizontal = 24.dp),
                        )
                        ColorPreview(argb = selectedArgb)
                    }
                }
                item {
                    Button(
                        onClick = {
                            colorThemePref.set(selectedArgb)
                            (context as? Activity)?.let { ActivityCompat.recreate(it) }
                            navigator.pop()
                        },
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    ) {
                        Text(text = stringResource(MR.strings.pref_custom_theme_confirm_color))
                    }
                }
                items(PALETTES, key = { it.name }) { palette ->
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(top = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(text = stringResource(palette.name), style = MaterialTheme.typography.titleSmall)
                        Spacer(modifier = Modifier.height(8.dp))
                        palette.colors.chunked(7).forEach { rowColors ->
                            Row(
                                modifier = Modifier.padding(vertical = 5.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                rowColors.forEach { argb ->
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .background(Color(argb), RoundedCornerShape(10.dp))
                                            .clickable(role = Role.Button, onClickLabel = hexLabel(argb)) {
                                                select(argb)
                                            },
                                    )
                                }
                            }
                        }
                    }
                }
                item { Spacer(modifier = Modifier.height(24.dp)) }
            }
        }
    }
}

@Composable
private fun ColorPreview(argb: Int) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = hexLabel(argb),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .size(60.dp)
                .background(Color(argb), RoundedCornerShape(12.dp))
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp)),
        )
    }
}

@Composable
private fun HueSaturationWheel(
    hue: Float,
    saturation: Float,
    selectedArgb: Int,
    onChange: (Float, Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val currentOnChange by rememberUpdatedState(onChange)

    fun report(offset: Offset, width: Float, height: Float) {
        val radius = minOf(width, height) / 2f
        val dx = offset.x - width / 2f
        val dy = offset.y - height / 2f
        val angle = Math.toDegrees(atan2(dy, dx).toDouble()).toFloat()
        val newHue = (angle + 360f) % 360f
        val newSaturation = (sqrt(dx * dx + dy * dy) / radius).coerceIn(0f, 1f)
        currentOnChange(newHue, newSaturation)
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    report(offset, size.width.toFloat(), size.height.toFloat())
                }
            }
            .pointerInput(Unit) {
                detectDragGestures { change, _ ->
                    report(change.position, size.width.toFloat(), size.height.toFloat())
                }
            },
    ) {
        val radius = size.minDimension / 2f
        drawCircle(
            brush = Brush.sweepGradient(colors = HUE_COLORS, center = center),
            radius = radius,
            center = center,
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color.White, Color.Transparent),
                center = center,
                radius = radius,
            ),
            radius = radius,
            center = center,
        )
        val angle = Math.toRadians(hue.toDouble()).toFloat()
        val distance = radius * saturation
        val position = Offset(center.x + distance * cos(angle), center.y + distance * sin(angle))
        drawCircle(color = Color(selectedArgb), radius = 9.dp.toPx(), center = position)
        drawCircle(
            color = Color.White,
            radius = 11.dp.toPx(),
            center = position,
            style = Stroke(width = 3.dp.toPx()),
        )
    }
}

@Composable
private fun BrightnessBar(
    hue: Float,
    saturation: Float,
    brightness: Float,
    onChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val currentOnChange by rememberUpdatedState(onChange)

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(36.dp)
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    currentOnChange((offset.x / size.width).coerceIn(0f, 1f))
                }
            }
            .pointerInput(Unit) {
                detectDragGestures { change, _ ->
                    currentOnChange((change.position.x / size.width).coerceIn(0f, 1f))
                }
            },
    ) {
        drawRoundRect(
            brush = Brush.horizontalGradient(
                colors = listOf(Color.Black, Color(hsvArgb(hue, saturation, 1f))),
            ),
            cornerRadius = CornerRadius(size.height / 2f),
        )
        val x = (size.width * brightness).coerceIn(size.height / 2f, size.width - size.height / 2f)
        drawCircle(
            color = Color.White,
            radius = size.height / 2f - 2.dp.toPx(),
            center = Offset(x, size.height / 2f),
            style = Stroke(width = 3.dp.toPx()),
        )
    }
}
