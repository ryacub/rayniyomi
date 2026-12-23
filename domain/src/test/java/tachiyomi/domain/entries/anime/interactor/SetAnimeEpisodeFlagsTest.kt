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

    private fun capturingRepository(updates: MutableList<AnimeUpdate>) =
        mockk<AnimeRepository>(relaxed = true) {
            coEvery { updateAnime(capture(updates)) } returns true
        }
}
