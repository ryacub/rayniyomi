package eu.kanade.tachiyomi.ui.browse

import java.util.concurrent.atomic.AtomicReference

internal enum class BrowseSearchTarget {
    ANIME,
    MANGA,
    UNKNOWN,
}

internal class BrowseReselectTargetResolver(
    initialSearchTarget: BrowseSearchTarget = BrowseSearchTarget.UNKNOWN,
) {
    private val lastKnownSearchTarget = AtomicReference(initialSearchTarget)

    fun updateForPage(page: Int) {
        lastKnownSearchTarget.updateAndGet { current ->
            updateBrowseSearchTarget(current, page)
        }
    }

    fun updateForMedia(media: BrowseMedia) {
        when (media) {
            BrowseMedia.ANIME -> lastKnownSearchTarget.set(BrowseSearchTarget.ANIME)
            BrowseMedia.MANGA -> lastKnownSearchTarget.set(BrowseSearchTarget.MANGA)
            BrowseMedia.NOVELS -> Unit
        }
    }

    fun resolvedTarget(): BrowseSearchTarget {
        return resolveBrowseReselectTarget(lastKnownSearchTarget.get())
    }
}

private const val ANIME_SOURCES_PAGE = 0
private const val MANGA_SOURCES_PAGE = 1
private const val ANIME_EXTENSIONS_PAGE = 2
private const val MANGA_EXTENSIONS_PAGE = 3
private const val ANIME_MIGRATION_PAGE = 4
private const val MANGA_MIGRATION_PAGE = 5

internal fun browseSearchTargetForPage(page: Int): BrowseSearchTarget {
    return when (page) {
        ANIME_SOURCES_PAGE, ANIME_EXTENSIONS_PAGE, ANIME_MIGRATION_PAGE -> BrowseSearchTarget.ANIME
        MANGA_SOURCES_PAGE, MANGA_EXTENSIONS_PAGE, MANGA_MIGRATION_PAGE -> BrowseSearchTarget.MANGA
        else -> BrowseSearchTarget.UNKNOWN
    }
}

internal fun updateBrowseSearchTarget(
    lastKnownSearchTarget: BrowseSearchTarget,
    page: Int,
): BrowseSearchTarget {
    return when (val pageTarget = browseSearchTargetForPage(page)) {
        BrowseSearchTarget.UNKNOWN -> lastKnownSearchTarget
        else -> pageTarget
    }
}

internal fun resolveBrowseReselectTarget(lastKnownSearchTarget: BrowseSearchTarget): BrowseSearchTarget {
    return when (lastKnownSearchTarget) {
        BrowseSearchTarget.UNKNOWN -> BrowseSearchTarget.ANIME
        else -> lastKnownSearchTarget
    }
}

internal fun browseMediaForExtensionsPage(page: Int): BrowseMedia? {
    return when (page) {
        ANIME_EXTENSIONS_PAGE -> BrowseMedia.ANIME
        MANGA_EXTENSIONS_PAGE -> BrowseMedia.MANGA
        else -> null
    }
}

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
