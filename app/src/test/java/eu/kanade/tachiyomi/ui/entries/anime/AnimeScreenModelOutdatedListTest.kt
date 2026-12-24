package eu.kanade.tachiyomi.ui.entries.anime

import eu.kanade.tachiyomi.animesource.model.FetchType
import eu.kanade.tachiyomi.animesource.model.SAnime
import eu.kanade.tachiyomi.data.download.anime.model.AnimeDownload
import eu.kanade.tachiyomi.data.library.EntryUpdateContext
import eu.kanade.tachiyomi.data.library.FetchWindow
import eu.kanade.tachiyomi.di.testAppGraph
import eu.kanade.tachiyomi.ui.entries.common.EntryNumberRange
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.items.episode.model.Episode
import tachiyomi.domain.library.service.LibraryPreferences.Companion.ENTRY_HAS_UNVIEWED

class AnimeScreenModelOutdatedListTest {
    @BeforeEach
    fun setUp() {
        every { testAppGraph.basePreferences.downloadedOnly().get() } returns false
    }

    @Test
    fun `display lists are derived before the UI reads them and recomputed on copy`() {
        val row = EpisodeList.Item(Episode.create().copy(id = 10L, animeId = 1L), AnimeDownload.State.NOT_DOWNLOADED, 0)
        var reads = 0
        val rows = object : AbstractList<EpisodeList.Item>() {
            override val size = 1
            override fun get(index: Int): EpisodeList.Item {
                require(index == 0)
                reads++
                return row
            }
        }
        val state = AnimeScreenModel.State.Success(
            anime = staleAnime(),
            source = mockk(),
            isFromSource = false,
            episodes = rows,
            seasons = emptyList(),
        )
        val readsBeforeDisplay = reads
        state.processedEpisodes.map { it.id } shouldBe listOf(10L)
        state.episodeListItems.filterIsInstance<EpisodeList.Item>().map { it.id } shouldBe listOf(10L)
        reads shouldBe readsBeforeDisplay
        val ranged = state.copy(episodeRange = EntryNumberRange(1, 100))
        val readsBeforeRangedDisplay = reads
        ranged.episodesBeforeRange.map { it.id } shouldBe listOf(10L)
        ranged.processedEpisodes shouldBe emptyList()
        ranged.episodeListItems shouldBe emptyList()
        reads shouldBe readsBeforeRangedDisplay
        val copied = state.copy(episodes = emptyList())
        copied.processedEpisodes shouldBe emptyList()
        copied.episodeListItems shouldBe emptyList()
    }

    @Test
    fun `a caught-up library anime past its fetch window shows the outdated hint`() {
        state().isListOutdated shouldBe true
    }

    @Test
    fun `the hint hides while a refresh runs`() {
        state().copy(isRefreshingData = true).isListOutdated shouldBe false
    }

    @Test
    fun `an anime that lists seasons shows no hint`() {
        state(anime = staleAnime().copy(fetchType = FetchType.Seasons)).isListOutdated shouldBe false
    }

    @Test
    fun `a completed anime shows no hint`() {
        state(anime = staleAnime().copy(status = SAnime.COMPLETED.toLong())).isListOutdated shouldBe false
    }

    @Test
    fun `an anime with unseen episodes shows no hint when smart update skips it`() {
        state(seen = false).isListOutdated shouldBe false
    }

    @Test
    fun `an anime without a loaded update context shows no hint`() {
        state(context = null).isListOutdated shouldBe false
    }

    private fun state(
        anime: Anime = staleAnime(),
        seen: Boolean = true,
        context: EntryUpdateContext? = EntryUpdateContext(
            restrictions = setOf(ENTRY_HAS_UNVIEWED),
            isInUpdateCategories = true,
            fetchWindow = FetchWindow(WINDOW_START, WINDOW_END),
        ),
    ) = AnimeScreenModel.State.Success(
        anime = anime,
        source = mockk(),
        isFromSource = false,
        episodes = listOf(
            EpisodeList.Item(
                episode = Episode.create().copy(id = 10L, animeId = anime.id, seen = seen),
                downloadState = AnimeDownload.State.NOT_DOWNLOADED,
                downloadProgress = 0,
            ),
        ),
        seasons = emptyList(),
        updateContext = context,
    )

    private fun staleAnime() = Anime.create().copy(id = 1L, favorite = true, nextUpdate = WINDOW_START - 1)

    private companion object {
        const val WINDOW_START = 1_000_000L
        const val WINDOW_END = 3_000_000L
    }
}
