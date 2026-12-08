package xyz.rayniyomi.plugin.lightnovel.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProgressIndicatorDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import xyz.rayniyomi.plugin.lightnovel.theme.CoverAccentTokens

@Composable
internal fun PluginTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) darkColorScheme() else lightColorScheme()
    MaterialTheme(colorScheme = colorScheme) {
        Surface(
            color = colorScheme.background,
            contentColor = colorScheme.onBackground,
            modifier = Modifier.fillMaxSize(),
            content = content,
        )
    }
}

@Immutable
internal class AccentColors(
    val button: ButtonColors,
    val label: Color,
    val progress: Color,
    val track: Color,
    val surface: Color,
    val onSurface: Color,
    val surfaceElevation: Dp,
)

@Composable
internal fun accentColors(tokens: CoverAccentTokens?): AccentColors {
    val scheme = MaterialTheme.colorScheme
    if (tokens == null) {
        return AccentColors(
            button = ButtonDefaults.buttonColors(),
            label = scheme.onSurface,
            progress = ProgressIndicatorDefaults.linearColor,
            track = ProgressIndicatorDefaults.linearTrackColor,
            surface = Color.Transparent,
            onSurface = scheme.onSurfaceVariant,
            surfaceElevation = 0.dp,
        )
    }
    return AccentColors(
        button = ButtonDefaults.buttonColors(
            containerColor = Color(tokens.accent),
            contentColor = Color(tokens.onAccent),
        ),
        label = Color(tokens.accent),
        progress = Color(tokens.accent),
        track = Color(tokens.track),
        surface = Color(tokens.surface),
        onSurface = Color(tokens.onSurface),
        surfaceElevation = 2.dp,
    )
}
