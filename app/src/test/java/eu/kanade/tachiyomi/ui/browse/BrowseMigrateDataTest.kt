package eu.kanade.tachiyomi.ui.browse

import eu.kanade.domain.source.interactor.SetMigrateSorting
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.tachiyomi.ui.browse.anime.migration.sources.MigrateAnimeSourceScreenModel
import eu.kanade.tachiyomi.ui.browse.manga.migration.sources.MigrateMangaSourceScreenModel
import eu.kanade.tachiyomi.ui.updates.InMemoryPreferenceStore
import kotlinx.collections.immutable.persistentListOf
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import tachiyomi.domain.source.anime.model.AnimeSource
import tachiyomi.domain.source.manga.model.Source
import tachiyomi.i18n.MR

class BrowseMigrateDataTest {

    private val anime = MigrateAnimeSourceScreenModel.State(
        isLoading = false,
        items = persistentListOf(
            AnimeSource(0, "", "Local", supportsLatest = false, isStub = false) to 10L,
            AnimeSource(1, "en", "Alpha", supportsLatest = false, isStub = false) to 8L,
            AnimeSource(2, "en", "Zulu", supportsLatest = false, isStub = false) to 0L,
        ),
    )
    private val manga = MigrateMangaSourceScreenModel.State(
        isLoading = false,
        items = persistentListOf(
            Source(1, "en", "Beta", supportsLatest = false, isStub = false) to 2L,
            Source(3, "", "Stub", supportsLatest = false, isStub = true) to 5L,
        ),
    )

    @Test
    fun `shared sort labels match their order and mode changes reset direction`() {
        val alphabetical = result()
        assertEquals(MR.strings.migration_sort_a_to_z, alphabetical.sort.label)
        assertEquals(listOf("MANGA-3", "ANIME-1", "MANGA-1"), alphabetical.keys())

        val reverseAlphabetical = result(alphabetical.sort.reverse())
        assertEquals(MR.strings.migration_sort_z_to_a, reverseAlphabetical.sort.label)
        assertEquals(listOf("MANGA-1", "ANIME-1", "MANGA-3"), reverseAlphabetical.keys())

        val most = result(alphabetical.sort.switchMode())
        assertEquals(MR.strings.migration_sort_most_titles, most.sort.label)
        assertEquals(listOf("ANIME-1", "MANGA-1", "MANGA-3"), most.keys())

        val fewest = result(most.sort.reverse())
        assertEquals(MR.strings.migration_sort_fewest_titles, fewest.sort.label)
        assertEquals(listOf("MANGA-3", "MANGA-1", "ANIME-1"), fewest.keys())
        assertEquals(BrowseMigrateSort.A_TO_Z, most.sort.switchMode())

        val mangaOnly = result(most.sort, media = BrowseMedia.MANGA)
        assertEquals(most.sort, mangaOnly.sort)
        assertEquals(listOf("MANGA-1", "MANGA-3"), mangaOnly.keys())
    }

    @Test
    fun `consecutive sort actions read the preceding preference write`() {
        val preferences = SourcePreferences(InMemoryPreferenceStore())
        val onSort = SetMigrateSorting(preferences)::updateBrowseMigrateSort

        onSort(BrowseMigrateSort::switchMode)
        onSort(BrowseMigrateSort::reverse)

        val sort = BrowseMigrateSort.from(
            preferences.migrationSortingMode().get(),
            preferences.migrationSortingDirection().get(),
        )
        assertEquals(BrowseMigrateSort.FEWEST_TITLES, sort)
    }

    @Test
    fun `All filters both media by source name and keeps the search empty state`() {
        assertEquals(listOf("MANGA-1"), result(query = "bEt").keys())
        val noMatch = result(query = "missing")
        assertTrue(noMatch.keys().isEmpty())
        assertEquals(MR.strings.no_results_found, noMatch.emptyMessage)
        assertEquals(MR.strings.information_empty_library, result().emptyMessage)
    }

    @Test
    fun `All keeps the healthy side and reports both failures together when needed`() {
        val animeFailed = anime.copy(hasLoadError = true)
        val mangaFailed = manga.copy(hasLoadError = true)
        val tracker = BrowseLoadErrorTracker()

        val waiting = browseMigrateContent(BrowseMedia.ALL, animeFailed, manga.copy(isLoading = true), "").load
        assertTrue(waiting.isLoading)
        assertTrue(tracker.pending(waiting).isEmpty())

        val mangaOnly = browseMigrateContent(BrowseMedia.ALL, animeFailed, manga, "")
        assertEquals(listOf("MANGA-3", "MANGA-1"), mangaOnly.keys())
        assertFalse(mangaOnly.load.isLoading)
        assertEquals(setOf(BrowseMedia.ANIME), tracker.pending(mangaOnly.load))

        val animeOnly = browseMigrateContent(BrowseMedia.ALL, anime, mangaFailed, "")
        assertEquals(listOf("ANIME-1"), animeOnly.keys())
        assertFalse(animeOnly.load.isLoading)
        assertEquals(setOf(BrowseMedia.MANGA), tracker.pending(animeOnly.load))

        val bothFailed = browseMigrateContent(BrowseMedia.ALL, animeFailed, mangaFailed, "").load
        assertTrue(bothFailed.rows.isEmpty())
        val pending = tracker.pending(bothFailed)
        assertEquals(setOf(BrowseMedia.ANIME, BrowseMedia.MANGA), pending)
        tracker.markShown(pending)
        assertTrue(tracker.pending(bothFailed).isEmpty())
    }

    private fun result(
        sort: BrowseMigrateSort = BrowseMigrateSort.A_TO_Z,
        query: String = "",
        media: BrowseMedia = BrowseMedia.ALL,
    ): BrowseMigrateContentState = browseMigrateContent(
        media,
        anime.copy(sortingMode = sort.mode, sortingDirection = sort.direction),
        manga,
        query,
    )

    private fun BrowseMigrateContentState.keys(): List<String> = load.rows.map { it.source.key }
}
