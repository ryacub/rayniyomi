package tachiyomi.domain.entries.anime.interactor

import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.entries.anime.model.AnimeUpdate
import tachiyomi.domain.entries.anime.repository.AnimeRepository

class SetAnimeEpisodeFlagsTest {

    private val sortAndDisplayFlags = Anime.EPISODE_SORTING_NUMBER or
        Anime.EPISODE_SORT_ASC or
        Anime.EPISODE_DISPLAY_NUMBER or
        Anime.EPISODE_SHOW_NOT_PREVIEWS

    private val anime = Anime.create().copy(
        id = 7L,
        episodeFlags = Anime.EPISODE_SHOW_SEEN or
            Anime.EPISODE_SHOW_NOT_DOWNLOADED or
            Anime.EPISODE_SHOW_NOT_BOOKMARKED or
            Anime.EPISODE_SHOW_NOT_FILLERMARKED or
            sortAndDisplayFlags,
    )

    @Test
    fun `reset clears every filter in one update and keeps sort and display`() = runTest {
        val updates = mutableListOf<AnimeUpdate>()
        val repository = capturingRepository(updates)

        val result = SetAnimeEpisodeFlags(repository).awaitResetFilters(anime, keepDownloaded = false)

        result shouldBe true
        updates.size shouldBe 1
        updates.single().id shouldBe anime.id
        updates.single().episodeFlags shouldBe sortAndDisplayFlags
    }

    @Test
    fun `reset with keepDownloaded leaves the stored downloaded bits`() = runTest {
        val updates = mutableListOf<AnimeUpdate>()
        val repository = capturingRepository(updates)

        val result = SetAnimeEpisodeFlags(repository).awaitResetFilters(anime, keepDownloaded = true)

        result shouldBe true
        updates.size shouldBe 1
        updates.single().episodeFlags shouldBe (sortAndDisplayFlags or Anime.EPISODE_SHOW_NOT_DOWNLOADED)
    }

    private var stored = anime
    private val storedRepository = mockk<AnimeRepository>(relaxed = true) {
        coEvery { getAnimeById(any()) } answers { stored }
        coEvery { updateAnime(any()) } answers {
            stored = stored.copy(episodeFlags = firstArg<AnimeUpdate>().episodeFlags!!)
            true
        }
    }

    @Test
    fun `reset keeps a sort that was saved after the title was read`() = runTest {
        val flags = SetAnimeEpisodeFlags(storedRepository)

        flags.awaitSetSortingModeOrFlipOrder(anime, Anime.EPISODE_SORTING_SOURCE)
        flags.awaitResetFilters(anime, keepDownloaded = false)

        (stored.episodeFlags and Anime.EPISODE_SORTING_MASK) shouldBe Anime.EPISODE_SORTING_SOURCE
    }

    @Test
    fun `reset keeps a display mode that was saved after the title was read`() = runTest {
        val flags = SetAnimeEpisodeFlags(storedRepository)

        flags.awaitSetDisplayMode(anime, Anime.EPISODE_DISPLAY_NAME)
        flags.awaitResetFilters(anime, keepDownloaded = false)

        (stored.episodeFlags and Anime.EPISODE_DISPLAY_MASK) shouldBe Anime.EPISODE_DISPLAY_NAME
    }

    @Test
    fun `a filter tap after reset does not bring the old filters back`() = runTest {
        val flags = SetAnimeEpisodeFlags(storedRepository)

        flags.awaitResetFilters(anime, keepDownloaded = false)
        flags.awaitSetBookmarkFilter(anime, Anime.EPISODE_SHOW_BOOKMARKED)

        stored.episodeFlags shouldBe (sortAndDisplayFlags or Anime.EPISODE_SHOW_BOOKMARKED)
    }

    @Test
    fun `awaitSetSortingModeAndOrder changes only the sort and direction bits in one update`() = runTest {
        val stored = anime.copy(episodeFlags = -1L)
        val cases = listOf(
            Anime.EPISODE_SORTING_NUMBER to Anime.EPISODE_SORT_ASC,
            Anime.EPISODE_SORTING_SOURCE to Anime.EPISODE_SORT_DESC,
            Anime.EPISODE_SORTING_ALPHABET to Anime.EPISODE_SORT_DESC,
        )

        cases.forEach { (mode, direction) ->
            val updates = mutableListOf<AnimeUpdate>()
            val repository = capturingRepository(updates, stored)

            val result = SetAnimeEpisodeFlags(repository).awaitSetSortingModeAndOrder(stored, mode, direction)

            result shouldBe true
            updates.size shouldBe 1
            updates.single().episodeFlags shouldBe
                ((-1L and (Anime.EPISODE_SORTING_MASK or Anime.EPISODE_SORT_DIR_MASK).inv()) or mode or direction)
        }
    }

    private fun capturingRepository(updates: MutableList<AnimeUpdate>, item: Anime = anime) =
        mockk<AnimeRepository>(relaxed = true) {
            coEvery { getAnimeById(any()) } returns item
            coEvery { updateAnime(capture(updates)) } returns true
        }
}
