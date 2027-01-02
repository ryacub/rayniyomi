package eu.kanade.presentation.theme.cover

import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.entries.manga.model.Manga

internal fun coverThemeCacheKey(anime: Anime): String =
    "anime;${anime.id};${anime.thumbnailUrl};${anime.coverLastModified}"

internal fun coverThemeCacheKey(manga: Manga): String =
    "manga;${manga.id};${manga.thumbnailUrl};${manga.coverLastModified}"
