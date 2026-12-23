package eu.kanade.presentation.theme.cover

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.entries.manga.model.Manga

@Composable
fun EntryDynamicCoverTheme(
    enabled: Boolean,
    coverData: Any?,
    cacheKey: String?,
    content: @Composable () -> Unit,
) {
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

internal fun animeCoverThemeKey(anime: Anime): String =
    "anime;${anime.id};${anime.thumbnailUrl};${anime.coverLastModified}"

internal fun mangaCoverThemeKey(manga: Manga): String =
    "manga;${manga.id};${manga.thumbnailUrl};${manga.coverLastModified}"
