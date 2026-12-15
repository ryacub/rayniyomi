package eu.kanade.tachiyomi.ui.home

import cafe.adriel.voyager.navigator.tab.Tab
import eu.kanade.domain.ui.model.NavStyle
import eu.kanade.domain.ui.model.StartScreen
import eu.kanade.domain.ui.model.startTab
import eu.kanade.tachiyomi.analytics.HomeTabName
import eu.kanade.tachiyomi.ui.browse.BrowseTab
import eu.kanade.tachiyomi.ui.history.HistoriesTab
import eu.kanade.tachiyomi.ui.library.LibraryMedia
import eu.kanade.tachiyomi.ui.library.LibraryTab
import eu.kanade.tachiyomi.ui.library.anime.AnimeLibraryTab
import eu.kanade.tachiyomi.ui.library.manga.MangaLibraryTab
import eu.kanade.tachiyomi.ui.more.MoreTab
import eu.kanade.tachiyomi.ui.updates.UpdatesTab

fun openTabTarget(tab: HomeScreen.Tab, newUi: Boolean): Pair<Tab, LibraryMedia?> {
    return when (tab) {
        is HomeScreen.Tab.AnimeLib -> if (newUi) LibraryTab to LibraryMedia.ANIME else AnimeLibraryTab to null
        is HomeScreen.Tab.Library -> if (newUi) LibraryTab to LibraryMedia.MANGA else MangaLibraryTab to null
        is HomeScreen.Tab.Updates -> UpdatesTab to null
        is HomeScreen.Tab.History -> HistoriesTab to null
        is HomeScreen.Tab.Browse -> BrowseTab to null
        is HomeScreen.Tab.More -> MoreTab to null
    }
}

fun tabForLayout(current: Tab, newUi: Boolean): Pair<Tab, LibraryMedia?> {
    return when {
        newUi -> when (current) {
            AnimeLibraryTab -> LibraryTab to LibraryMedia.ANIME
            MangaLibraryTab -> LibraryTab to LibraryMedia.MANGA
            else -> current to null
        }
        current == LibraryTab -> AnimeLibraryTab to null
        else -> current to null
    }
}

fun tabAfterSwitchOff(current: Tab, navStyle: NavStyle, startScreen: StartScreen): Tab {
    if (current != navStyle.moreTab) return current
    val start = startTab(startScreen, newUi = false)
    return if (start == navStyle.moreTab) AnimeLibraryTab else start
}

fun homeTabAnalyticsName(tab: Tab): String? = when (tab) {
    AnimeLibraryTab -> HomeTabName.ANIME_LIBRARY
    MangaLibraryTab -> HomeTabName.MANGA_LIBRARY
    LibraryTab -> HomeTabName.LIBRARY
    UpdatesTab -> HomeTabName.UPDATES
    HistoriesTab -> HomeTabName.HISTORY
    BrowseTab -> HomeTabName.BROWSE
    MoreTab -> HomeTabName.MORE
    else -> null
}

fun homeTabToLog(shown: Tab, lastLogged: String?): String? = homeTabAnalyticsName(shown)?.takeIf { it != lastLogged }
