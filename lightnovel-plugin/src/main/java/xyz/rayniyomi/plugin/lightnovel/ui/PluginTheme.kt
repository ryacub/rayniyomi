package xyz.rayniyomi.plugin.lightnovel.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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

@Composable
internal fun accentButtonColors(accent: CoverAccentTokens?): ButtonColors {
    if (accent == null) return ButtonDefaults.buttonColors()
    return ButtonDefaults.buttonColors(
        containerColor = Color(accent.accent),
        contentColor = Color(accent.onAccent),
    )
}
