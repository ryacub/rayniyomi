package eu.kanade.tachiyomi.ui.library.anime

import eu.kanade.presentation.entries.components.ShownCount
import eu.kanade.presentation.library.components.SortReason
import eu.kanade.tachiyomi.ui.library.all.AllSettingsPage
import io.mockk.mockk
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.library.anime.LibraryAnime
import tachiyomi.domain.library.anime.model.AnimeLibrarySort
import tachiyomi.domain.source.anime.service.AnimeSourceManager

class AnimeLibrarySheetInfoTest {

    private val entry = LibraryAnime(
        anime = Anime.create().copy(id = 1L, title = "Title 1", lastUpdate = 2L, dateAdded = 5L),
        category = 1L,
        totalCount = 10L,
        seenCount = 3L,
        bookmarkCount = 0L,
        fillermarkCount = 0L,
        latestUpload = 3L,
        episodeFetchedAt = 4L,
        lastSeen = 1L,
    )

    private fun category(type: AnimeLibrarySort.Type) = Category(
        id = 1L,
        name = "First",
        order = 0L,
        flags = AnimeLibrarySort(type, AnimeLibrarySort.Direction.Ascending).flag,
        hidden = false,
    )

    private fun item(id: Long) = AnimeLibraryItem(
        entry.copy(anime = entry.anime.copy(id = id, title = "Title $id")),
        sourceManager = mockk<AnimeSourceManager>(),
    )

    @Test
    fun `each sort type gives its reason`() {
        val expected = mapOf(
            AnimeLibrarySort.Type.Alphabetical to SortReason.None,
            AnimeLibrarySort.Type.LastSeen to SortReason.Date(1L),
            AnimeLibrarySort.Type.LastUpdate to SortReason.Date(2L),
            AnimeLibrarySort.Type.UnseenCount to SortReason.Unseen(7L),
            AnimeLibrarySort.Type.TotalEpisodes to SortReason.Episodes(10L),
            AnimeLibrarySort.Type.LatestEpisode to SortReason.Date(3L),
            AnimeLibrarySort.Type.EpisodeFetchDate to SortReason.Date(4L),
            AnimeLibrarySort.Type.DateAdded to SortReason.Date(5L),
            AnimeLibrarySort.Type.TrackerMean to SortReason.Score(7.5),
            AnimeLibrarySort.Type.AiringTime to SortReason.None,
            AnimeLibrarySort.Type.Random to SortReason.None,
        )

        expected.forEach { (type, reason) ->
            assertEquals(reason, animeSortReason(entry, type, score = 7.5), "$type")
        }
        assertEquals(SortReason.None, animeSortReason(entry, AnimeLibrarySort.Type.TrackerMean, score = null))
    }

    @Test
    fun `the strip has the first five titles of the shown list`() {
        val category = category(AnimeLibrarySort.Type.TotalEpisodes)
        val state = AnimeLibraryScreenModel.State(
            library = mapOf(category to (1L..7L).reversed().map(::item)),
            categoryTotals = mapOf(1L to 20),
        )

        val info = state.sheetInfo(category)

        assertEquals(ShownCount(7, 20), info.count)
        assertEquals(listOf(7L, 6L, 5L, 4L, 3L), info.strip.map { it.id })
        assertEquals("Title 7", info.strip.first().title)
        assertEquals(SortReason.Episodes(10L), info.strip.first().reason)
    }

    @Test
    fun `an empty category has no strip and zero titles`() {
        val category = category(AnimeLibrarySort.Type.Alphabetical)

        val info = AnimeLibraryScreenModel.State(library = mapOf(category to emptyList())).sheetInfo(category)

        assertEquals(ShownCount(0, 0), info.count)
        assertTrue(info.strip.isEmpty())
    }

    @Test
    fun `an emptied default category keeps its own count and sort`() {
        val opened = category(AnimeLibrarySort.Type.Alphabetical)
        val fresh = opened.copy(
            flags = AnimeLibrarySort(AnimeLibrarySort.Type.TotalEpisodes, AnimeLibrarySort.Direction.Descending).flag,
        )
        val second = opened.copy(id = 2L, name = "Second", order = 1L)
        // A filter emptied Default: it is absent from library, but allCategories still holds it fresh.
        val state = AnimeLibraryScreenModel.State(
            library = mapOf(second to listOf(item(2L))),
            categoryTotals = mapOf(1L to 9, 2L to 9),
            allCategories = listOf(fresh, second),
        )

        val found = state.settingsCategory(
            AnimeLibraryScreenModel.Dialog.SettingsSheet(AllSettingsPage.FILTER, categoryId = opened.id),
        )
        assertEquals(fresh.flags, found?.flags)
        assertEquals(ShownCount(0, 9), state.sheetInfo(found!!).count)
    }

    @Test
    fun `settings category falls back to the shown categories while allCategories loads`() {
        val opened = category(AnimeLibrarySort.Type.Alphabetical)
        // allCategories starts empty and loads from its own flow. The shown category is already there.
        val state = AnimeLibraryScreenModel.State(
            library = mapOf(opened to listOf(item(1L))),
        )

        val found = state.settingsCategory(
            AnimeLibraryScreenModel.Dialog.SettingsSheet(AllSettingsPage.FILTER, categoryId = opened.id),
        )

        assertEquals(opened, found)
    }

    @Test
    fun `a search is active only with text`() {
        val category = category(AnimeLibrarySort.Type.Alphabetical)
        val active = listOf(null, "", "road").map { query ->
            AnimeLibraryScreenModel.State(library = mapOf(category to emptyList()), searchQuery = query)
                .sheetInfo(category)
                .searchActive
        }

        assertEquals(listOf(false, false, true), active)
    }
}
