package eu.kanade.tachiyomi.ui.library

import eu.kanade.presentation.library.components.LibraryHero
import eu.kanade.presentation.library.components.PillMedia
import eu.kanade.presentation.library.components.animeHeroProgress
import eu.kanade.presentation.library.components.mangaHeroProgress
import eu.kanade.tachiyomi.ui.library.all.AllLibraryItem
import eu.kanade.tachiyomi.ui.library.all.cover
import eu.kanade.tachiyomi.ui.library.anime.AnimeLibraryItem
import eu.kanade.tachiyomi.ui.library.manga.MangaLibraryItem
import tachiyomi.domain.items.chapter.model.Chapter
import tachiyomi.domain.items.episode.model.Episode

fun toLibraryHero(item: AnimeLibraryItem, next: Episode): LibraryHero {
    val library = item.libraryAnime
    val entry = AllLibraryItem.Anime(item)
    return LibraryHero(
        id = library.id,
        coverData = entry.cover,
        title = library.anime.title,
        sourceName = item.sourceName,
        language = item.resolvedSourceLang,
        media = PillMedia.ANIME,
        itemNumber = next.episodeNumber,
        itemName = next.name,
        progress = animeHeroProgress(next, library.seenCount, library.totalCount),
    )
}

fun toLibraryHero(item: MangaLibraryItem, next: Chapter): LibraryHero {
    val library = item.libraryManga
    val entry = AllLibraryItem.Manga(item)
    return LibraryHero(
        id = library.id,
        coverData = entry.cover,
        title = library.manga.title,
        sourceName = item.sourceName,
        language = item.resolvedSourceLang,
        media = PillMedia.MANGA,
        itemNumber = next.chapterNumber,
        itemName = next.name,
        progress = mangaHeroProgress(next, library.readCount, library.totalChapters),
    )
}
