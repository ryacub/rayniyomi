package eu.kanade.tachiyomi.ui.library

enum class LibraryMedia { ALL, ANIME, MANGA, NOVELS }

fun shownLibraryMedia(saved: LibraryMedia, novelsReady: Boolean): LibraryMedia {
    return if (saved == LibraryMedia.NOVELS && !novelsReady) LibraryMedia.ALL else saved
}
