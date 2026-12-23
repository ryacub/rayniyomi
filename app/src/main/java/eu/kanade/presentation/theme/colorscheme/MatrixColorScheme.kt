package eu.kanade.presentation.theme.colorscheme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

/**
 * Colors for Matrix theme
 * Original color scheme by LuftVerbot
 *
 * Light: primary 0xFF00581C, tertiary 0xFF1F5068, background 0xFFD3DDCF
 * Dark: primary 0xFF00FF41, tertiary 0xFF8FC1D6, background 0xFF050B06
 */
internal object MatrixColorScheme : BaseColorScheme() {

    override val darkScheme = darkColorScheme(
        primary = Color(0xFF00FF41),
        onPrimary = Color(0xFF001A07),
        primaryContainer = Color(0xFF00FF41),
        onPrimaryContainer = Color(0xFF001A07),
        inversePrimary = Color(0xFF00581C),
        secondary = Color(0xFF00FF41),
        onSecondary = Color(0xFF001A07),
        secondaryContainer = Color(0xFF00FF41),
        onSecondaryContainer = Color(0xFF001A07),
        tertiary = Color(0xFF8FC1D6),
        onTertiary = Color(0xFF06222E),
        tertiaryContainer = Color(0xFF8FC1D6),
        onTertiaryContainer = Color(0xFF06222E),
        background = Color(0xFF050B06),
        onBackground = Color(0xFFD9F2DC),
        surface = Color(0xFF050B06),
        onSurface = Color(0xFFD9F2DC),
        surfaceVariant = Color(0xFF0E1910),
        onSurfaceVariant = Color(0xFF8DB596),
        surfaceTint = Color(0xFF00FF41),
        inverseSurface = Color(0xFFE5EDE1),
        inverseOnSurface = Color(0xFF0B140C),
        error = Color(0xFFFF8A7A),
        onError = Color(0xFF3B0703),
        errorContainer = Color(0xFF6B1810),
        onErrorContainer = Color(0xFFFFDAD4),
        outline = Color(0xFF4E8A5C),
        outlineVariant = Color(0xFF25402C),
        scrim = Color(0xFF000000),
        surfaceBright = Color(0xFF1D3022),
        surfaceDim = Color(0xFF050B06),
        surfaceContainer = Color(0xFF0E1910),
        surfaceContainerHigh = Color(0xFF142318),
        surfaceContainerHighest = Color(0xFF1D3022),
        surfaceContainerLow = Color(0xFF0E1910),
        surfaceContainerLowest = Color(0xFF0E1910),
    )

    override val lightScheme = lightColorScheme(
        primary = Color(0xFF00581C),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFF07140A),
        onPrimaryContainer = Color(0xFF00FF41),
        inversePrimary = Color(0xFF00FF41),
        secondary = Color(0xFF00581C),
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFF07140A),
        onSecondaryContainer = Color(0xFF00FF41),
        tertiary = Color(0xFF1F5068),
        onTertiary = Color(0xFFFFFFFF),
        tertiaryContainer = Color(0xFFB9D0DA),
        onTertiaryContainer = Color(0xFF0B2833),
        background = Color(0xFFD3DDCF),
        onBackground = Color(0xFF0B140C),
        surface = Color(0xFFD3DDCF),
        onSurface = Color(0xFF0B140C),
        surfaceVariant = Color(0xFFE5EDE1),
        onSurfaceVariant = Color(0xFF34443A),
        surfaceTint = Color(0xFF00581C),
        inverseSurface = Color(0xFF0E1910),
        inverseOnSurface = Color(0xFFD9F2DC),
        error = Color(0xFF951B12),
        onError = Color(0xFFFFFFFF),
        errorContainer = Color(0xFFF3C4BB),
        onErrorContainer = Color(0xFF410604),
        outline = Color(0xFF53665A),
        outlineVariant = Color(0xFFA3B5A3),
        scrim = Color(0xFF000000),
        surfaceBright = Color(0xFFE5EDE1),
        surfaceDim = Color(0xFFC4D1BF),
        surfaceContainer = Color(0xFFE5EDE1),
        surfaceContainerHigh = Color(0xFFD9E3D5),
        surfaceContainerHighest = Color(0xFFC4D1BF),
        surfaceContainerLow = Color(0xFFE5EDE1),
        surfaceContainerLowest = Color(0xFFE5EDE1),
    )
}
