package eu.kanade.presentation.entries.components

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import eu.kanade.presentation.theme.colorscheme.contrastRatio
import eu.kanade.presentation.theme.cover.CoverThemeColorUtils
import eu.kanade.presentation.theme.cover.EntryDynamicCoverTheme
import eu.kanade.tachiyomi.di.appGraph
import tachiyomi.presentation.core.util.collectAsStateWithLifecycle

private fun clearOn(box: Color, color: Color): Color {
    if (contrastRatio(box, color) >= 3.0) return color
    val end = CoverThemeColorUtils.bestOnColor(box)
    return (1..10).map { CoverThemeColorUtils.blend(color, end, it / 10f) }
        .first { contrastRatio(box, it) >= 3.0 }
}

/** Moves the badge colors that do not show on the neutral cover box until they reach 3:1. */
internal fun ColorScheme.withClearBadges(): ColorScheme {
    val clearSecondary = clearOn(surfaceContainerHighest, secondary)
    val clearTertiary = clearOn(surfaceContainerHighest, tertiary)
    return copy(
        secondary = clearSecondary,
        onSecondary = if (clearSecondary == secondary) {
            onSecondary
        } else {
            CoverThemeColorUtils.bestOnColor(clearSecondary)
        },
        tertiary = clearTertiary,
        onTertiary = if (clearTertiary == tertiary) {
            onTertiary
        } else {
            CoverThemeColorUtils.bestOnColor(clearTertiary)
        },
    )
}

@Composable
internal fun EntrySheetCoverTheme(
    coverData: Any,
    cacheKey: String,
    content: @Composable () -> Unit,
) {
    val uiPreferences = appGraph.uiPreferences
    val newUi by uiPreferences.newUi().collectAsStateWithLifecycle()
    val coverTheming by uiPreferences.dynamicEntryCoverTheming().collectAsStateWithLifecycle()
    val amoled by uiPreferences.themeDarkAmoled().collectAsStateWithLifecycle()
    EntryDynamicCoverTheme(
        enabled = newUi && coverTheming,
        coverData = coverData,
        cacheKey = cacheKey,
        strongestHue = newUi,
        amoled = amoled,
        content = content,
    )
}
