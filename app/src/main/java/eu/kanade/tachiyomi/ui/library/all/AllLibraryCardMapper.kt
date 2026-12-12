package eu.kanade.tachiyomi.ui.library.all

import eu.kanade.presentation.library.components.CardProgress
import eu.kanade.presentation.library.components.LibraryCardModel
import eu.kanade.presentation.library.components.PillMedia
import eu.kanade.presentation.library.components.isCompletedTitle
import eu.kanade.presentation.library.components.libraryPillText
import tachiyomi.domain.entries.EntryCover
import tachiyomi.domain.entries.anime.model.AnimeCover
import tachiyomi.domain.entries.manga.model.MangaCover

data class CardOptions(
    val showUnread: Boolean,
    val showDownloads: Boolean,
    val showLocal: Boolean,
    val showLanguage: Boolean,
    val showContinue: Boolean,
)

fun AllLibraryItem.toCardModel(
    options: CardOptions,
    sourceName: String,
    showPillMedia: Boolean = true,
    showSeasonsLeft: Boolean = false,
): LibraryCardModel {
    val media = if (this is AllLibraryItem.Anime) PillMedia.ANIME else PillMedia.MANGA
    val status = publishingStatus
    val completed = isCompletedTitle(status, unviewedCount)
    val seen = totalCount - unviewedCount
    return LibraryCardModel(
        coverData = cover,
        title = title,
        media = media,
        pill = libraryPillText(
            media = media.takeIf { showPillMedia },
            unseenCount = unviewedCount,
            isCompleted = completed,
            showUnread = options.showUnread,
            isSeasonParent = showSeasonsLeft && isSeasonParent,
        ),
        startedCount = seen.takeIf { it > 0 },
        author = author?.trim()?.takeIf { it.isNotEmpty() },
        source = sourceName,
        progress = when {
            completed -> CardProgress.Complete
            media == PillMedia.ANIME -> CardProgress.Episodes(seen, totalCount)
            else -> CardProgress.Chapters(seen)
        },
        progressFraction = when {
            completed -> 1f
            totalCount > 0 -> (seen.toFloat() / totalCount).coerceIn(0f, 1f)
            else -> 0f
        },
        isDownloaded = options.showDownloads && downloadCount > 0,
        isLocal = options.showLocal && isLocal,
        language = if (options.showLanguage) sourceLanguage else "",
        showContinue = options.showContinue && unviewedCount > 0,
    )
}

internal val AllLibraryItem.cover: EntryCover
    get() = when (this) {
        is AllLibraryItem.Anime -> item.libraryAnime.anime.let {
            AnimeCover(
                animeId = it.id,
                sourceId = it.source,
                isAnimeFavorite = it.favorite,
                url = it.thumbnailUrl,
                lastModified = it.coverLastModified,
            )
        }
        is AllLibraryItem.Manga -> item.libraryManga.manga.let {
            MangaCover(
                mangaId = it.id,
                sourceId = it.source,
                isMangaFavorite = it.favorite,
                url = it.thumbnailUrl,
                lastModified = it.coverLastModified,
            )
        }
    }

internal val AllLibraryItem.title: String
    get() = when (this) {
        is AllLibraryItem.Anime -> item.libraryAnime.anime.title
        is AllLibraryItem.Manga -> item.libraryManga.manga.title
    }

private val AllLibraryItem.author: String?
    get() = when (this) {
        is AllLibraryItem.Anime -> item.libraryAnime.anime.author
        is AllLibraryItem.Manga -> item.libraryManga.manga.author
    }

private val AllLibraryItem.publishingStatus: Long
    get() = when (this) {
        is AllLibraryItem.Anime -> item.libraryAnime.anime.status
        is AllLibraryItem.Manga -> item.libraryManga.manga.status
    }

internal val AllLibraryItem.downloadCount: Long
    get() = when (this) {
        is AllLibraryItem.Anime -> item.downloadCount
        is AllLibraryItem.Manga -> item.downloadCount
    }

internal val AllLibraryItem.isLocal: Boolean
    get() = when (this) {
        is AllLibraryItem.Anime -> item.isLocal
        is AllLibraryItem.Manga -> item.isLocal
    }

internal val AllLibraryItem.sourceLanguage: String
    get() = when (this) {
        is AllLibraryItem.Anime -> item.sourceLanguage
        is AllLibraryItem.Manga -> item.sourceLanguage
    }

internal val AllLibraryItem.sourceName: String
    get() = when (this) {
        is AllLibraryItem.Anime -> item.sourceName
        is AllLibraryItem.Manga -> item.sourceName
    }

internal val AllLibraryItem.badgeUnviewed: Long
    get() = when (this) {
        is AllLibraryItem.Anime -> item.unseenCount
        is AllLibraryItem.Manga -> item.unreadCount
    }
