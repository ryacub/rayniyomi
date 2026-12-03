package eu.kanade.tachiyomi.ui.browse.globalsearch

import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.ui.browse.anime.source.globalsearch.GlobalAnimeSearchScreen
import eu.kanade.tachiyomi.ui.browse.manga.source.globalsearch.GlobalMangaSearchScreen

internal fun globalSearchScreen(
    media: GlobalSearchMedia,
    query: String = "",
    extensionFilter: String? = null,
    newUi: Boolean,
): Screen = when {
    newUi -> GlobalSearchScreen(query, extensionFilter, media)
    media == GlobalSearchMedia.MANGA -> GlobalMangaSearchScreen(query, extensionFilter)
    else -> GlobalAnimeSearchScreen(query, extensionFilter)
}
