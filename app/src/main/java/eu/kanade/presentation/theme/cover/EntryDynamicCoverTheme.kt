package eu.kanade.presentation.theme.cover

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.entries.manga.model.Manga

internal val LocalStrongestHueTheme = staticCompositionLocalOf { false }

@Composable
fun EntryDynamicCoverTheme(
    enabled: Boolean,
    coverData: Any?,
    cacheKey: String?,
    strongestHue: Boolean = false,
    amoled: Boolean = false,
    content: @Composable () -> Unit,
) {
    if (enabled && strongestHue && coverData != null && !cacheKey.isNullOrBlank()) {
        key(cacheKey, coverData) {
            StrongestHueEntryTheme(coverData, cacheKey, amoled, content)
        }
        return
    }
    if (!enabled || coverData == null || cacheKey.isNullOrBlank()) {
        content()
        return
    }

    val context = LocalContext.current
    val isDark = isSystemInDarkTheme()
    val currentScheme = MaterialTheme.colorScheme
    val tokensState = produceState<CoverThemeTokens?>(
        initialValue = null,
        coverData,
        cacheKey,
        isDark,
        enabled,
        context,
    ) {
        value = CoverThemePaletteService.tokensFor(
            context = context,
            data = coverData,
            cacheKey = cacheKey,
            isDark = isDark,
        )
    }

    val themedScheme = remember(currentScheme, tokensState.value) {
        tokensState.value?.applyTo(currentScheme) ?: currentScheme
    }

    MaterialTheme(
        colorScheme = themedScheme,
        typography = MaterialTheme.typography,
        shapes = MaterialTheme.shapes,
    ) {
        content()
    }
}

@Composable
private fun StrongestHueEntryTheme(
    coverData: Any,
    cacheKey: String,
    amoled: Boolean,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val isDark = isSystemInDarkTheme()
    val appScheme = MaterialTheme.colorScheme
    val initialLookup = remember(cacheKey) { CoverThemePaletteService.cachedHue(cacheKey) }
    val hueLookup by produceState(initialValue = initialLookup, coverData, cacheKey, context) {
        if (initialLookup == CoverThemePaletteService.HueLookup.Missing) {
            CoverThemePaletteService.hueFor(context, coverData, cacheKey)
            value = CoverThemePaletteService.cachedHue(cacheKey)
        }
    }
    val hue = (hueLookup as? CoverThemePaletteService.HueLookup.Ready)?.hue
    val themedScheme = remember(appScheme, hue, isDark, amoled) {
        hue?.let { StrongestHuePalette.colorScheme(it, isDark, amoled, appScheme) } ?: appScheme
    }

    CompositionLocalProvider(LocalStrongestHueTheme provides (hue != null)) {
        MaterialTheme(
            colorScheme = themedScheme,
            typography = MaterialTheme.typography,
            shapes = MaterialTheme.shapes,
            content = content,
        )
    }
}

internal fun animeCoverThemeKey(anime: Anime): String =
    "anime;${anime.id};${anime.thumbnailUrl};${anime.coverLastModified}"

internal fun mangaCoverThemeKey(manga: Manga): String =
    "manga;${manga.id};${manga.thumbnailUrl};${manga.coverLastModified}"
