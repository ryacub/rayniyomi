package eu.kanade.tachiyomi.ui.library.all

import dev.icerock.moko.resources.StringResource
import tachiyomi.domain.library.anime.model.AnimeLibrarySort
import tachiyomi.domain.library.manga.model.MangaLibrarySort
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR

fun animeSortShortLabel(type: AnimeLibrarySort.Type): StringResource {
    return when (type) {
        AnimeLibrarySort.Type.LastSeen -> AYMR.strings.action_sort_last_seen
        else -> AllLibrarySortType.fromAnimeType(type)?.shortLabelRes ?: AYMR.strings.action_sort_airing_time
    }
}

fun mangaSortShortLabel(type: MangaLibrarySort.Type): StringResource {
    return when (type) {
        MangaLibrarySort.Type.LastRead -> MR.strings.action_sort_last_read
        else -> AllLibrarySortType.fromMangaType(type)?.shortLabelRes ?: AllLibrarySortType.ALPHABETICAL.shortLabelRes
    }
}
