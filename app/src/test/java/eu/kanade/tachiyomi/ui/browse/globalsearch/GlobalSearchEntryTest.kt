package eu.kanade.tachiyomi.ui.browse.globalsearch

import eu.kanade.tachiyomi.ui.browse.anime.source.globalsearch.GlobalAnimeSearchScreen
import eu.kanade.tachiyomi.ui.browse.manga.source.globalsearch.GlobalMangaSearchScreen
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Test

class GlobalSearchEntryTest {

    @Test
    fun `the switch off opens the old screen of the media`() {
        assertInstanceOf(
            GlobalAnimeSearchScreen::class.java,
            globalSearchScreen(GlobalSearchMedia.ANIME, "q", null, newUi = false),
        )
        assertInstanceOf(
            GlobalMangaSearchScreen::class.java,
            globalSearchScreen(GlobalSearchMedia.MANGA, "q", "pkg", newUi = false),
        )
    }

    @Test
    fun `the switch on opens the merged screen for every media`() {
        GlobalSearchMedia.entries.forEach { media ->
            assertInstanceOf(GlobalSearchScreen::class.java, globalSearchScreen(media, "q", null, newUi = true))
        }
    }
}
