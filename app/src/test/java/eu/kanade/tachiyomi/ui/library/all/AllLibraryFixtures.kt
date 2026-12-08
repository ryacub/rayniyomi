package eu.kanade.tachiyomi.ui.library.all

import eu.kanade.tachiyomi.animesource.model.FetchType
import eu.kanade.tachiyomi.ui.library.anime.AnimeLibraryItem
import eu.kanade.tachiyomi.ui.library.manga.MangaLibraryItem
import io.mockk.mockk
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.domain.library.anime.LibraryAnime
import tachiyomi.domain.library.manga.LibraryManga

internal fun animeItem(
    id: Long,
    title: String = "anime $id",
    total: Long = 10,
    seen: Long = 0,
    lastSeen: Long = 0,
    fetchType: FetchType = FetchType.Episodes,
    badgeUnseen: Long = -1,
    lastUpdate: Long = 0,
    dateAdded: Long = 0,
    latestUpload: Long = 0,
    fetchedAt: Long = 0,
    categoryId: Long = 0,
    status: Long = 0,
    author: String? = null,
    isLocal: Boolean = false,
    downloadCount: Long = -1,
    sourceLanguage: String = "",
): AllLibraryItem.Anime {
    val anime = Anime.create().copy(
        id = id,
        title = title,
        fetchType = fetchType,
        lastUpdate = lastUpdate,
        dateAdded = dateAdded,
        status = status,
        author = author,
    )
    val library = LibraryAnime(
        anime = anime,
        category = categoryId,
        totalCount = total,
        seenCount = seen,
        bookmarkCount = 0,
        fillermarkCount = 0,
        latestUpload = latestUpload,
        episodeFetchedAt = fetchedAt,
        lastSeen = lastSeen,
    )
    return AllLibraryItem.Anime(
        AnimeLibraryItem(
            library,
            downloadCount = downloadCount,
            unseenCount = badgeUnseen,
            isLocal = isLocal,
            sourceLanguage = sourceLanguage,
            sourceManager = mockk(),
        ),
    )
}

internal fun mangaItem(
    id: Long,
    title: String = "manga $id",
    total: Long = 10,
    read: Long = 0,
    lastRead: Long = 0,
    badgeUnread: Long = -1,
    lastUpdate: Long = 0,
    dateAdded: Long = 0,
    latestUpload: Long = 0,
    fetchedAt: Long = 0,
    categoryId: Long = 0,
    status: Long = 0,
    author: String? = null,
    isLocal: Boolean = false,
    downloadCount: Long = -1,
    sourceLanguage: String = "",
): AllLibraryItem.Manga {
    val manga = Manga.create().copy(
        id = id,
        title = title,
        lastUpdate = lastUpdate,
        dateAdded = dateAdded,
        status = status,
        author = author,
    )
    val library = LibraryManga(
        manga = manga,
        category = categoryId,
        totalChapters = total,
        readCount = read,
        bookmarkCount = 0,
        latestUpload = latestUpload,
        chapterFetchedAt = fetchedAt,
        lastRead = lastRead,
    )
    return AllLibraryItem.Manga(
        MangaLibraryItem(
            library,
            downloadCount = downloadCount,
            unreadCount = badgeUnread,
            isLocal = isLocal,
            sourceLanguage = sourceLanguage,
            sourceManager = mockk(),
        ),
    )
}

internal fun category(
    id: Long,
    name: String,
    order: Long = id,
    parentId: Long? = null,
    flags: Long = 0,
) = Category(id = id, name = name, order = order, flags = flags, hidden = false, parentId = parentId)
