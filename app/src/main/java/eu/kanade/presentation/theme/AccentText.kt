package eu.kanade.presentation.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver

internal fun ColorScheme.accentTextOn(background: Color, primaryShare: Float): Color {
    return primary.copy(alpha = primaryShare).compositeOver(onSurface)
}
