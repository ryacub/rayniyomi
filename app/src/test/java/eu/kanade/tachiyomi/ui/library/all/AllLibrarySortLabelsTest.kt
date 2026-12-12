package eu.kanade.tachiyomi.ui.library.all

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import tachiyomi.domain.library.anime.model.AnimeLibrarySort
import tachiyomi.domain.library.manga.model.MangaLibrarySort
import tachiyomi.i18n.aniyomi.AYMR

class AllLibrarySortLabelsTest {

    @Test
    fun `every anime sort that the All view knows uses its short label`() {
        AnimeLibrarySort.types.filter { it != AnimeLibrarySort.Type.AiringTime }.forEach {
            assertEquals(AllLibrarySortType.fromAnimeType(it)?.shortLabelRes, animeSortShortLabel(it), "$it")
        }
    }

    @Test
    fun `airing time has no All view label so it keeps its own`() {
        assertEquals(AYMR.strings.action_sort_airing_time, animeSortShortLabel(AnimeLibrarySort.Type.AiringTime))
    }

    @Test
    fun `every manga sort uses its short label`() {
        MangaLibrarySort.types.forEach {
            assertEquals(AllLibrarySortType.fromMangaType(it)?.shortLabelRes, mangaSortShortLabel(it), "$it")
        }
    }
}
