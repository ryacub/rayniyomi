package eu.kanade.presentation.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import eu.kanade.presentation.theme.colorscheme.contrastRatio

private const val MIN_TEXT_CONTRAST = 4.5
private const val ACCENT_SHARE_STEP = 0.05f

/** The on-color of a selected fill, or null when the pair is not readable and today's color must stay. */
internal fun pairedColorOrNull(fill: Color, paired: Color): Color? {
    return paired.takeIf { contrastRatio(fill, it) >= MIN_TEXT_CONTRAST }
}

internal fun ColorScheme.accentTextOn(background: Color, primaryShare: Float): Color {
    return readableBlend(primary, background, primaryShare)
}

internal fun ColorScheme.readableBlend(color: Color, background: Color, startShare: Float): Color {
    return generateSequence(startShare) { it - ACCENT_SHARE_STEP }
        .takeWhile { it > 0f }
        .map { color.copy(alpha = it).compositeOver(onSurface) }
        .firstOrNull { contrastRatio(background, it) >= MIN_TEXT_CONTRAST }
        ?: onSurface
}
