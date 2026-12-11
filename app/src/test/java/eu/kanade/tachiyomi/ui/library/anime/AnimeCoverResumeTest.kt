package eu.kanade.tachiyomi.ui.library.anime

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import tachiyomi.domain.items.episode.model.Episode

class AnimeCoverResumeTest {

    private val episode = Episode.create().copy(id = 7L, animeId = 3L)

    @Test
    fun `a season parent opens its details even when an episode is next`() {
        assertEquals(CoverResume.OpenSeasons, coverResume(isSeasonParent = true, next = episode))
    }

    @Test
    fun `a season parent without a next episode still opens its details`() {
        assertEquals(CoverResume.OpenSeasons, coverResume(isSeasonParent = true, next = null))
    }

    @Test
    fun `a next episode opens the player`() {
        assertEquals(CoverResume.OpenEpisode(episode), coverResume(isSeasonParent = false, next = episode))
    }

    @Test
    fun `no next episode reports it`() {
        assertEquals(CoverResume.NoNext, coverResume(isSeasonParent = false, next = null))
    }
}
