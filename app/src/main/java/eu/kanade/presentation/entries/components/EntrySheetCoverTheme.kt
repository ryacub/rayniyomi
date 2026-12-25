package eu.kanade.presentation.entries.components

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import eu.kanade.presentation.components.filterTrack
import eu.kanade.presentation.theme.colorscheme.contrastRatio
import eu.kanade.presentation.theme.cover.CoverThemeColorUtils
import eu.kanade.presentation.theme.cover.EntryDynamicCoverTheme

private fun readableOn(candidate: Color, backgrounds: List<Color>): Boolean =
    backgrounds.all { contrastRatio(it, candidate.compositeOver(it)) >= 4.5 }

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

internal fun entrySheetScheme(app: ColorScheme, cover: ColorScheme, isDark: Boolean): ColorScheme {
    val surfaceContainer = CoverThemeColorUtils.blend(app.surfaceContainer, cover.primary, 0.08f)
    val surfaceContainerHigh = CoverThemeColorUtils.blend(app.surfaceContainerHigh, cover.primary, 0.08f)
    val surfaceContainerHighest = app.surfaceContainerHighest
    val tinted = listOf(surfaceContainer, surfaceContainerHigh)

    val primary: Color
    val onPrimary: Color
    when {
        readableOn(cover.primary, tinted) -> {
            primary = cover.primary
            onPrimary = cover.onPrimary
        }
        readableOn(app.primary, tinted) -> {
            primary = app.primary
            onPrimary = app.onPrimary
        }
        else -> {
            primary = CoverThemeColorUtils.bestOnColor(surfaceContainer)
            onPrimary = CoverThemeColorUtils.bestOnColor(primary)
        }
    }

    val onSurface = when {
        readableOn(cover.onSurface, listOf(surfaceContainer, surfaceContainerHigh, surfaceContainerHighest)) ->
            cover.onSurface
        readableOn(app.onSurface, listOf(surfaceContainer, surfaceContainerHigh, surfaceContainerHighest)) ->
            app.onSurface
        else -> CoverThemeColorUtils.bestOnColor(surfaceContainer)
    }

    val track = filterTrack(surfaceContainer, app.copy(onSurface = onSurface), isDark).color
    val onSurfaceVariant = when {
        readableOn(cover.onSurfaceVariant, listOf(surfaceContainer, surfaceContainerHigh, track)) ->
            cover.onSurfaceVariant
        readableOn(app.onSurfaceVariant, listOf(surfaceContainer, surfaceContainerHigh, track)) ->
            app.onSurfaceVariant
        else -> CoverThemeColorUtils.bestOnColor(surfaceContainer)
    }

    val onSecondaryContainer =
        CoverThemeColorUtils.ensureReadable(cover.onSecondaryContainer, cover.secondaryContainer)

    // The badges sit on the neutral cover box, so both of their colors must show on it.
    val badges = if (
        listOf(cover.secondary, cover.tertiary).all { contrastRatio(surfaceContainerHighest, it) >= 3.0 }
    ) {
        cover
    } else {
        app
    }
    return cover.copy(
        primary = primary,
        onPrimary = onPrimary,
        onSurface = onSurface,
        onSurfaceVariant = onSurfaceVariant,
        onSecondaryContainer = onSecondaryContainer,
        surfaceContainer = surfaceContainer,
        surfaceContainerHigh = surfaceContainerHigh,
        surfaceContainerHighest = surfaceContainerHighest,
        outlineVariant = app.outlineVariant,
        secondary = badges.secondary,
        onSecondary = badges.onSecondary,
        tertiary = badges.tertiary,
        onTertiary = badges.onTertiary,
    ).withClearBadges()
}

@Composable
internal fun EntrySheetCoverTheme(
    enabled: Boolean,
    coverData: Any?,
    cacheKey: String?,
    content: @Composable () -> Unit,
) {
    if (!enabled) {
        content()
        return
    }
    val appScheme = MaterialTheme.colorScheme
    EntryDynamicCoverTheme(enabled = true, coverData = coverData, cacheKey = cacheKey) {
        val coverScheme = MaterialTheme.colorScheme
        val scheme = if (coverScheme === appScheme) {
            appScheme
        } else {
            entrySheetScheme(appScheme, coverScheme, isSystemInDarkTheme())
        }
        MaterialTheme(
            colorScheme = scheme,
            typography = MaterialTheme.typography,
            shapes = MaterialTheme.shapes,
        ) {
            content()
        }
    }
}
