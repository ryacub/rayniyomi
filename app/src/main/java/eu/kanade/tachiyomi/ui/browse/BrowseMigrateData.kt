package eu.kanade.tachiyomi.ui.browse

import eu.kanade.domain.source.interactor.SetMigrateSorting
import eu.kanade.domain.source.interactor.SetMigrateSorting.Direction
import eu.kanade.domain.source.interactor.SetMigrateSorting.Mode
import eu.kanade.tachiyomi.ui.browse.anime.migration.sources.MigrateAnimeSourceScreenModel
import eu.kanade.tachiyomi.ui.browse.manga.migration.sources.MigrateMangaSourceScreenModel
import tachiyomi.core.common.util.lang.compareToWithCollator
import tachiyomi.i18n.MR

internal data class BrowseMigrateRow(val source: BrowseSourceRow, val count: Long) {
    val isStub: Boolean
        get() = when (source) {
            is BrowseSourceRow.Anime -> source.source.isStub
            is BrowseSourceRow.Manga -> source.source.isStub
        }
}

internal enum class BrowseMigrateSort(val mode: Mode, val direction: Direction) {
    A_TO_Z(Mode.ALPHABETICAL, Direction.ASCENDING),
    Z_TO_A(Mode.ALPHABETICAL, Direction.DESCENDING),
    FEWEST_TITLES(Mode.TOTAL, Direction.ASCENDING),
    MOST_TITLES(Mode.TOTAL, Direction.DESCENDING),
    ;

    val label
        get() = when (this) {
            A_TO_Z -> MR.strings.migration_sort_a_to_z
            Z_TO_A -> MR.strings.migration_sort_z_to_a
            FEWEST_TITLES -> MR.strings.migration_sort_fewest_titles
            MOST_TITLES -> MR.strings.migration_sort_most_titles
        }

    fun switchMode(): BrowseMigrateSort = if (mode == Mode.ALPHABETICAL) MOST_TITLES else A_TO_Z

    fun reverse(): BrowseMigrateSort = when (this) {
        A_TO_Z -> Z_TO_A
        Z_TO_A -> A_TO_Z
        FEWEST_TITLES -> MOST_TITLES
        MOST_TITLES -> FEWEST_TITLES
    }

    fun comparator(): Comparator<BrowseMigrateRow> {
        val ascending = compareByDescending<BrowseMigrateRow> { it.isStub }
            .thenComparator { first, second ->
                when (mode) {
                    Mode.ALPHABETICAL -> first.source.name.lowercase()
                        .compareToWithCollator(second.source.name.lowercase())
                    Mode.TOTAL -> first.count.compareTo(second.count)
                }
            }
        return if (direction == Direction.ASCENDING) ascending else ascending.reversed()
    }

    companion object {
        fun from(mode: Mode, direction: Direction): BrowseMigrateSort =
            entries.first { it.mode == mode && it.direction == direction }
    }
}

internal fun SetMigrateSorting.updateBrowseMigrateSort(change: (BrowseMigrateSort) -> BrowseMigrateSort) {
    update { mode, direction ->
        val sort = change(BrowseMigrateSort.from(mode, direction))
        sort.mode to sort.direction
    }
}

internal data class BrowseMigrateContentState(
    val media: BrowseMedia,
    val sort: BrowseMigrateSort,
    val load: BrowseListLoad<BrowseMigrateRow>,
    val query: String,
) {
    val emptyMessage
        get() = if (query.isBlank()) MR.strings.information_empty_library else MR.strings.no_results_found
}

internal fun browseMigrateContent(
    media: BrowseMedia,
    anime: MigrateAnimeSourceScreenModel.State,
    manga: MigrateMangaSourceScreenModel.State,
    query: String,
): BrowseMigrateContentState {
    val sort = BrowseMigrateSort.from(anime.sortingMode, anime.sortingDirection)
    val order = sort.comparator()
    val load = when (media) {
        BrowseMedia.ANIME -> anime.browseLoad(query).let { it.copy(rows = it.rows.sortedWith(order)) }
        BrowseMedia.MANGA -> manga.browseLoad(query).let { it.copy(rows = it.rows.sortedWith(order)) }
        BrowseMedia.ALL -> mergeBrowseLists(anime.browseLoad(query), manga.browseLoad(query), order)
        BrowseMedia.NOVELS -> error("Novels must use the All Migrate page")
    }
    return BrowseMigrateContentState(media, sort, load, query)
}

private fun MigrateAnimeSourceScreenModel.State.browseLoad(query: String): BrowseListLoad<BrowseMigrateRow> =
    BrowseListLoad(
        rows = if (hasLoadError) {
            emptyList()
        } else {
            items.map { (source, count) -> BrowseMigrateRow(BrowseSourceRow.Anime(source), count) }.matching(query)
        },
        isLoading = isLoading,
        failedMedia = if (hasLoadError) setOf(BrowseMedia.ANIME) else emptySet(),
    )

private fun MigrateMangaSourceScreenModel.State.browseLoad(query: String): BrowseListLoad<BrowseMigrateRow> =
    BrowseListLoad(
        rows = if (hasLoadError) {
            emptyList()
        } else {
            items.map { (source, count) -> BrowseMigrateRow(BrowseSourceRow.Manga(source), count) }.matching(query)
        },
        isLoading = isLoading,
        failedMedia = if (hasLoadError) setOf(BrowseMedia.MANGA) else emptySet(),
    )

private fun List<BrowseMigrateRow>.matching(query: String): List<BrowseMigrateRow> =
    filter {
        !it.source.isLocal && it.count > 0 &&
            (query.isBlank() || it.source.name.contains(query, ignoreCase = true))
    }
