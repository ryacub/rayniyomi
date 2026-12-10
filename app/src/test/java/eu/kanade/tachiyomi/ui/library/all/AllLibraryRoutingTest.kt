package eu.kanade.tachiyomi.ui.library.all

import eu.kanade.presentation.entries.DownloadAction
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.CheckboxState
import tachiyomi.domain.category.model.Category

class AllLibraryRoutingTest {

    @Test
    fun `a mixed selection sends anime titles only to the anime side`() {
        val selection = listOf(animeItem(1), mangaItem(1), animeItem(2), mangaItem(2), mangaItem(3))

        val split = splitByMedia(selection)

        assertEquals(listOf(1L, 2L), split.anime.map { it.id })
        assertEquals(listOf(1L, 2L, 3L), split.manga.map { it.id })
        assertEquals(listOf("anime 1", "anime 2"), split.anime.map { it.title })
        assertEquals(listOf("manga 1", "manga 2", "manga 3"), split.manga.map { it.title })
    }

    @Test
    fun `a one media selection leaves the other side empty`() {
        assertEquals(emptyList<Long>(), splitByMedia(listOf(animeItem(1))).manga.map { it.id })
        assertEquals(emptyList<Long>(), splitByMedia(listOf(mangaItem(1))).anime.map { it.id })
        assertEquals(MediaSplit(emptyList(), emptyList()), splitByMedia(emptyList()))
    }

    @Test
    fun `the download actions map to the legacy amounts`() {
        assertEquals(1, downloadAmount(DownloadAction.NEXT_1_ITEM))
        assertEquals(5, downloadAmount(DownloadAction.NEXT_5_ITEMS))
        assertEquals(10, downloadAmount(DownloadAction.NEXT_10_ITEMS))
        assertEquals(25, downloadAmount(DownloadAction.NEXT_25_ITEMS))
        assertEquals(null, downloadAmount(DownloadAction.UNVIEWED_ITEMS))
    }

    @Test
    fun `preselected categories check the common ones and mark the mixed ones`() {
        val common = category(1, "common")
        val mixed = category(2, "mixed")
        val other = category(3, "other")

        val result = preselectedCategories(
            categories = listOf(category(0, "Default", order = 0), common, mixed, other),
            common = listOf(common),
            mix = listOf(mixed),
        )

        assertEquals(
            listOf(
                CheckboxState.State.Checked(common),
                CheckboxState.TriState.Exclude(mixed),
                CheckboxState.State.None(other),
            ),
            result,
        )
    }

    @Test
    fun `preselected categories skip the system category`() {
        val result =
            preselectedCategories(listOf(category(Category.UNCATEGORIZED_ID, "Default")), emptyList(), emptyList())

        assertEquals(emptyList<CheckboxState<Category>>(), result)
    }
}
