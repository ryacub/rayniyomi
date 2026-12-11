package eu.kanade.tachiyomi.ui.library.all

import dev.icerock.moko.resources.StringResource
import tachiyomi.domain.library.anime.model.AnimeLibrarySort
import tachiyomi.domain.library.manga.model.MangaLibrarySort
import tachiyomi.i18n.aniyomi.AYMR

fun animeSortShortLabel(type: AnimeLibrarySort.Type): StringResource {
    return AllLibrarySortType.fromAnimeType(type)?.shortLabelRes ?: AYMR.strings.action_sort_airing_time
}

fun mangaSortShortLabel(type: MangaLibrarySort.Type): StringResource {
    return AllLibrarySortType.fromMangaType(type)?.shortLabelRes ?: AllLibrarySortType.ALPHABETICAL.shortLabelRes
}
