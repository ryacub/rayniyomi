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

    private fun capturingRepository(updates: MutableList<AnimeUpdate>) =
        mockk<AnimeRepository>(relaxed = true) {
            coEvery { getAnimeById(any()) } returns anime
            coEvery { updateAnime(capture(updates)) } returns true
        }
}
