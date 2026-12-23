package eu.kanade.presentation.theme.colorscheme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

/**
 * Colors for Doom theme
 * Original color scheme by LuftVerbot
 *
 * Light: primary 0xFF8B0000, tertiary 0xFF732B00, background 0xFFD3D3D3
 * Dark: primary 0xFFFF5F5F, tertiary 0xFFD7BB43, background 0xFF0B0B0B
 */
internal object DoomColorScheme : BaseColorScheme() {

    override val darkScheme = darkColorScheme(
        primary = Color(0xFFFF5F5F),
        onPrimary = Color(0xFF1B1B1B),
        primaryContainer = Color(0xFFD70000),
        onPrimaryContainer = Color(0xFFFFFFFF),
        inversePrimary = Color(0xFF8B0000),
        secondary = Color(0xFFFF5F5F),
        onSecondary = Color(0xFF1B1B1B),
        secondaryContainer = Color(0xFFD70000),
        onSecondaryContainer = Color(0xFFFFFFFF),
        tertiary = Color(0xFFD7BB43),
        onTertiary = Color(0xFF2B230F),
        tertiaryContainer = Color(0xFFD7BB43),
        onTertiaryContainer = Color(0xFF2B230F),
        background = Color(0xFF0B0B0B),
        onBackground = Color(0xFFEFEFEF),
        surface = Color(0xFF0B0B0B),
        onSurface = Color(0xFFEFEFEF),
        surfaceVariant = Color(0xFF1B1B1B),
        onSurfaceVariant = Color(0xFFB7B7B7),
        surfaceTint = Color(0xFFFF5F5F),
        inverseSurface = Color(0xFFE7E7E7),
        inverseOnSurface = Color(0xFF131313),
        error = Color(0xFFFF8F3B),
        onError = Color(0xFF2F1B0B),
        errorContainer = Color(0xFF872300),
        onErrorContainer = Color(0xFFFFEBDB),
        outline = Color(0xFF838383),
        outlineVariant = Color(0xFF434343),
        scrim = Color(0xFF000000),
        surfaceBright = Color(0xFF2B2B2B),
        surfaceDim = Color(0xFF0B0B0B),
        surfaceContainer = Color(0xFF1B1B1B),
        surfaceContainerHigh = Color(0xFF232323),
        surfaceContainerHighest = Color(0xFF2B2B2B),
        surfaceContainerLow = Color(0xFF1B1B1B),
        surfaceContainerLowest = Color(0xFF1B1B1B),
    )

    override val lightScheme = lightColorScheme(
        primary = Color(0xFF8B0000),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFBF0000),
        onPrimaryContainer = Color(0xFFFFFFFF),
        inversePrimary = Color(0xFFFF5F5F),
        secondary = Color(0xFF8B0000),
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFBF0000),
        onSecondaryContainer = Color(0xFFFFFFFF),
        tertiary = Color(0xFF732B00),
        onTertiary = Color(0xFFFFFFFF),
        tertiaryContainer = Color(0xFFD7BB43),
        onTertiaryContainer = Color(0xFF2B230F),
        background = Color(0xFFD3D3D3),
        onBackground = Color(0xFF131313),
        surface = Color(0xFFD3D3D3),
        onSurface = Color(0xFF131313),
        surfaceVariant = Color(0xFFE7E7E7),
        onSurfaceVariant = Color(0xFF3B3B3B),
        surfaceTint = Color(0xFF8B0000),
        inverseSurface = Color(0xFF1B1B1B),
        inverseOnSurface = Color(0xFFEFEFEF),
        error = Color(0xFF8F2F00),
        onError = Color(0xFFFFFFFF),
        errorContainer = Color(0xFFFFB37B),
        onErrorContainer = Color(0xFF2F1B0B),
        outline = Color(0xFF5B5B5B),
        outlineVariant = Color(0xFFA7A7A7),
        scrim = Color(0xFF000000),
        surfaceBright = Color(0xFFE7E7E7),
        surfaceDim = Color(0xFFC7C7C7),
        surfaceContainer = Color(0xFFE7E7E7),
        surfaceContainerHigh = Color(0xFFDBDBDB),
        surfaceContainerHighest = Color(0xFFC7C7C7),
        surfaceContainerLow = Color(0xFFE7E7E7),
        surfaceContainerLowest = Color(0xFFE7E7E7),
    )
}
