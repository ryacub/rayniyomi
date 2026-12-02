package eu.kanade.tachiyomi.ui.browse

internal enum class BrowsePage {
    ANIME_SOURCES,
    MANGA_SOURCES,
    NOVEL_SOURCES,
    ANIME_EXTENSIONS,
    MANGA_EXTENSIONS,
    ANIME_MIGRATE,
    MANGA_MIGRATE,
}

internal fun browsePageFor(section: BrowseSection, media: BrowseMedia): BrowsePage {
    return when (section) {
        BrowseSection.SOURCES -> when (media) {
            BrowseMedia.ANIME -> BrowsePage.ANIME_SOURCES
            BrowseMedia.MANGA -> BrowsePage.MANGA_SOURCES
            BrowseMedia.NOVELS -> BrowsePage.NOVEL_SOURCES
        }
        BrowseSection.EXTENSIONS -> when (media) {
            BrowseMedia.ANIME -> BrowsePage.ANIME_EXTENSIONS
            BrowseMedia.MANGA -> BrowsePage.MANGA_EXTENSIONS
            BrowseMedia.NOVELS -> throw IllegalArgumentException("Extensions never show Novels")
        }
        BrowseSection.MIGRATE -> when (media) {
            BrowseMedia.ANIME -> BrowsePage.ANIME_MIGRATE
            BrowseMedia.MANGA -> BrowsePage.MANGA_MIGRATE
            BrowseMedia.NOVELS -> throw IllegalArgumentException("Migrate never shows Novels")
        }
    }
}

internal fun BrowseScreenModel.State.pageFor(section: BrowseSection): BrowsePage {
    return browsePageFor(section, shownMedia(section))
}

internal fun extensionsBadgeFor(page: BrowsePage, animeUpdates: Int, mangaUpdates: Int): Int? {
    val updates = if (page == BrowsePage.MANGA_EXTENSIONS) mangaUpdates else animeUpdates
    return updates.takeIf { it > 0 }
}
