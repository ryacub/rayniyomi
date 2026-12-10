package eu.kanade.domain.ui.model

import dev.icerock.moko.resources.StringResource
import eu.kanade.presentation.util.Tab
import eu.kanade.tachiyomi.ui.browse.BrowseTab
import eu.kanade.tachiyomi.ui.history.HistoriesTab
import eu.kanade.tachiyomi.ui.library.LibraryTab
import eu.kanade.tachiyomi.ui.library.anime.AnimeLibraryTab
import eu.kanade.tachiyomi.ui.library.manga.MangaLibraryTab
import eu.kanade.tachiyomi.ui.updates.UpdatesTab
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR

enum class StartScreen(val titleRes: StringResource) {
    ANIME(AYMR.strings.label_anime),
    MANGA(AYMR.strings.manga),
    LIBRARY(MR.strings.label_library),
    UPDATES(MR.strings.label_recent_updates),
    HISTORY(MR.strings.label_recent_manga),
    BROWSE(MR.strings.browse),
}

fun startTab(startScreen: StartScreen, newUi: Boolean): Tab {
    return when (startScreen) {
        StartScreen.ANIME -> if (newUi) LibraryTab else AnimeLibraryTab
        StartScreen.MANGA -> if (newUi) LibraryTab else MangaLibraryTab
        StartScreen.LIBRARY -> if (newUi) LibraryTab else AnimeLibraryTab
        StartScreen.UPDATES -> UpdatesTab
        StartScreen.HISTORY -> HistoriesTab
        StartScreen.BROWSE -> BrowseTab
    }
}

fun startScreenEntries(newUi: Boolean): List<StartScreen> {
    return if (newUi) {
        listOf(StartScreen.LIBRARY, StartScreen.UPDATES, StartScreen.HISTORY, StartScreen.BROWSE)
    } else {
        listOf(
            StartScreen.ANIME,
            StartScreen.MANGA,
            StartScreen.UPDATES,
            StartScreen.HISTORY,
            StartScreen.BROWSE,
        )
    }
}

fun shownStartScreen(saved: StartScreen, newUi: Boolean): StartScreen {
    return when {
        newUi && (saved == StartScreen.ANIME || saved == StartScreen.MANGA) -> StartScreen.LIBRARY
        !newUi && saved == StartScreen.LIBRARY -> StartScreen.ANIME
        else -> saved
    }
}
