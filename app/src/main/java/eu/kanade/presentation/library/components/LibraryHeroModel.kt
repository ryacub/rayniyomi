package eu.kanade.presentation.library.components

import androidx.compose.runtime.Immutable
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

fun heroVisible(hero: LibraryHero?, searchQuery: String?, selectionMode: Boolean): Boolean {
    return hero != null && searchQuery.isNullOrEmpty() && !selectionMode
}
