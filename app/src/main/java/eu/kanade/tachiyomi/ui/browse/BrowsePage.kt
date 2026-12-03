package eu.kanade.tachiyomi.ui.browse

internal enum class BrowsePage {
    ALL_SOURCES,
    ANIME_SOURCES,
    MANGA_SOURCES,
    NOVEL_SOURCES,
    ALL_EXTENSIONS,
    ANIME_EXTENSIONS,
    MANGA_EXTENSIONS,
    ALL_MIGRATE,
    ANIME_MIGRATE,
    MANGA_MIGRATE,
}

internal fun browsePageFor(section: BrowseSection, media: BrowseMedia): BrowsePage {
    return when (section) {
        BrowseSection.SOURCES -> when (media) {
            BrowseMedia.ALL -> BrowsePage.ALL_SOURCES
            BrowseMedia.ANIME -> BrowsePage.ANIME_SOURCES
            BrowseMedia.MANGA -> BrowsePage.MANGA_SOURCES
            BrowseMedia.NOVELS -> BrowsePage.NOVEL_SOURCES
        }
        BrowseSection.EXTENSIONS -> when (media) {
            BrowseMedia.ALL -> BrowsePage.ALL_EXTENSIONS
            BrowseMedia.ANIME -> BrowsePage.ANIME_EXTENSIONS
            BrowseMedia.MANGA -> BrowsePage.MANGA_EXTENSIONS
            BrowseMedia.NOVELS -> throw IllegalArgumentException("Invalid Extensions media: $media")
        }
        BrowseSection.MIGRATE -> when (media) {
            BrowseMedia.ALL -> BrowsePage.ALL_MIGRATE
            BrowseMedia.ANIME -> BrowsePage.ANIME_MIGRATE
            BrowseMedia.MANGA -> BrowsePage.MANGA_MIGRATE
            BrowseMedia.NOVELS -> throw IllegalArgumentException("Invalid Migrate media: $media")
        }
    }
}

internal fun BrowseScreenModel.State.pageFor(section: BrowseSection): BrowsePage {
    return browsePageFor(section, shownMedia(section))
}

internal fun extensionsBadgeFor(page: BrowsePage, animeUpdates: Int, mangaUpdates: Int): Int? {
    val updates = when (page) {
        BrowsePage.MANGA_EXTENSIONS -> mangaUpdates
        BrowsePage.ALL_EXTENSIONS -> animeUpdates + mangaUpdates
        BrowsePage.ALL_MIGRATE -> animeUpdates
        else -> animeUpdates
    }
    return updates.takeIf { it > 0 }
}
