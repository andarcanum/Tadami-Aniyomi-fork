package eu.kanade.presentation.theme.colorscheme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import com.materialkolor.dynamicColorScheme
import eu.kanade.domain.ui.UiPreferences
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

internal class CustomColorScheme : BaseColorScheme() {

    private val uiPreferences = Injekt.get<UiPreferences>()

    override val lightScheme: ColorScheme
        get() = generateScheme(isDark = false)

    override val darkScheme: ColorScheme
        get() = generateScheme(isDark = true)

    private fun generateScheme(isDark: Boolean): ColorScheme {
        val seedInt = uiPreferences.colorTheme().get()
        val paletteStyle = uiPreferences.customThemeStyle().get()
        val seedColor = Color(seedInt)
        return dynamicColorScheme(
            seedColor = seedColor,
            isDark = isDark,
            style = paletteStyle,
        )
    }
}
