package eu.kanade.tachiyomi.ui.browse

internal data class BrowseListLoad<T>(
    val rows: List<T>,
    val isLoading: Boolean,
    val failedMedia: Set<BrowseMedia> = emptySet(),
)

internal fun <T> mergeBrowseLists(
    anime: BrowseListLoad<T>,
    manga: BrowseListLoad<T>,
    order: Comparator<T>,
): BrowseListLoad<T> = BrowseListLoad(
    rows = (anime.rows + manga.rows).sortedWith(order),
    isLoading = anime.isLoading || manga.isLoading,
    failedMedia = anime.failedMedia + manga.failedMedia,
)

internal fun browseMediaKey(media: BrowseMedia, id: String): String = "$media-$id"

internal class BrowseLoadErrorTracker {
    private val reported = mutableSetOf<BrowseMedia>()

    fun pending(load: BrowseListLoad<*>): Set<BrowseMedia> {
        return if (load.isLoading) emptySet() else load.failedMedia - reported
    }

    fun markShown(media: Set<BrowseMedia>) {
        reported.addAll(media)
    }
}
