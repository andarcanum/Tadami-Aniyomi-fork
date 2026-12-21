package eu.kanade.presentation.theme.colorscheme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

/**
 * Deep Nordic blue-spruce, holly cranberry crimson, and candlelight amber palette
 * for the winter seasonal theme.
 *
 * AMOLED variants are derived by [BaseColorScheme.getColorScheme], which replaces
 * background and surface with pure black while keeping the winter accents.
 */
internal object WinterHearthColorScheme : BaseColorScheme() {

    override val darkScheme = darkColorScheme(
        primary = Color(0xFF3E8E72),
        onPrimary = Color(0xFFF3FAF7),
        primaryContainer = Color(0xFF193C2F),
        onPrimaryContainer = Color(0xFFC8EBD9),

        secondary = Color(0xFFD14B5A),
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFF4F1B24),
        onSecondaryContainer = Color(0xFFFFD9DE),

        tertiary = Color(0xFFE5B869),
        onTertiary = Color(0xFF2B1C06),
        tertiaryContainer = Color(0xFF4A3615),
        onTertiaryContainer = Color(0xFFFFEBC7),

        background = Color(0xFF0B100E),
        onBackground = Color(0xFFECEFE9),

        surface = Color(0xFF0B100E),
        onSurface = Color(0xFFECEFE9),
        surfaceVariant = Color(0xFF1C2824),
        onSurfaceVariant = Color(0xFFBAC4BC),

        surfaceContainerLowest = Color(0xFF080C0A),
        surfaceContainerLow = Color(0xFF111916),
        surfaceContainer = Color(0xFF151F1B),
        surfaceContainerHigh = Color(0xFF1C2824),
        surfaceContainerHighest = Color(0xFF24332E),

        outline = Color(0xFF3D4E46),
        outlineVariant = Color(0xFF23302A),

        error = Color(0xFFE5484D),
        onError = Color(0xFFFFFFFF),
        errorContainer = Color(0xFF5C1A1D),
        onErrorContainer = Color(0xFFFFDAD6),

        inverseSurface = Color(0xFFECEFE9),
        inverseOnSurface = Color(0xFF151C18),
        inversePrimary = Color(0xFF1F5E47),

        scrim = Color(0xFF000000),
    )

    override val lightScheme = lightColorScheme(
        primary = Color(0xFF1F5E47),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFD5EDE3),
        onPrimaryContainer = Color(0xFF0A2E21),

        secondary = Color(0xFFA82C3C),
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFFCE0E4),
        onSecondaryContainer = Color(0xFF470D17),

        tertiary = Color(0xFF9E6B1E),
        onTertiary = Color(0xFFFFFFFF),
        tertiaryContainer = Color(0xFFF9E8C8),
        onTertiaryContainer = Color(0xFF362104),

        background = Color(0xFFF4F5F0),
        onBackground = Color(0xFF151C18),

        surface = Color(0xFFF4F5F0),
        onSurface = Color(0xFF151C18),
        surfaceVariant = Color(0xFFE4E8DF),
        onSurfaceVariant = Color(0xFF48544D),

        surfaceContainerLowest = Color(0xFFFFFFFF),
        surfaceContainerLow = Color(0xFFECEEE7),
        surfaceContainer = Color(0xFFE4E8DF),
        surfaceContainerHigh = Color(0xFFDCE1D7),
        surfaceContainerHighest = Color(0xFFD3D9CE),

        outline = Color(0xFF7C8880),
        outlineVariant = Color(0xFFCDD4CB),

        error = Color(0xFFC62828),
        onError = Color(0xFFFFFFFF),
        errorContainer = Color(0xFFFFDAD6),
        onErrorContainer = Color(0xFF93000A),

        inverseSurface = Color(0xFF151C18),
        inverseOnSurface = Color(0xFFECEFE9),
        inversePrimary = Color(0xFF3E8E72),

        scrim = Color(0xFF000000),
    )
}
