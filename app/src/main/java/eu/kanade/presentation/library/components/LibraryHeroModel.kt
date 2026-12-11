package eu.kanade.presentation.library.components

import androidx.compose.runtime.Immutable
import eu.kanade.tachiyomi.ui.library.all.AllLibraryItem
import eu.kanade.tachiyomi.ui.library.all.cover
import eu.kanade.tachiyomi.ui.library.anime.AnimeLibraryItem
import eu.kanade.tachiyomi.ui.library.manga.MangaLibraryItem
import tachiyomi.domain.entries.EntryCover
import tachiyomi.domain.items.chapter.model.Chapter
import tachiyomi.domain.items.episode.model.Episode

sealed interface HeroProgress {
    data class InItem(val fraction: Float) : HeroProgress
    data class OfTitle(val viewed: Long, val total: Long) : HeroProgress
}

@Immutable
data class LibraryHero(
    val id: Long,
    val coverData: EntryCover,
    val title: String,
    val sourceName: String,
    val language: String,
    val media: PillMedia,
    val itemNumber: Double,
    val itemName: String,
    val progress: HeroProgress,
)

fun animeHeroProgress(next: Episode, seen: Long, total: Long): HeroProgress {
    return if (next.totalSeconds > 0) {
        HeroProgress.InItem((next.lastSecondSeen.toFloat() / next.totalSeconds).coerceIn(0f, 1f))
    } else {
        HeroProgress.OfTitle(seen, total)
    }
}

fun mangaHeroProgress(next: Chapter, read: Long, total: Long): HeroProgress {
    val pages = next.totalPages
    return if (pages != null && pages > 0) {
        HeroProgress.InItem(((next.lastPageRead + 1).toFloat() / pages).coerceIn(0f, 1f))
    } else {
        HeroProgress.OfTitle(read, total)
    }
}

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

fun heroVisible(hero: LibraryHero?, searchQuery: String?, selectionMode: Boolean): Boolean {
    return hero != null && searchQuery.isNullOrEmpty() && !selectionMode
}
