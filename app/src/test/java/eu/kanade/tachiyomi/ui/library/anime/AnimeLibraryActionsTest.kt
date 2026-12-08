package eu.kanade.tachiyomi.ui.library.anime

import eu.kanade.domain.entries.anime.interactor.UpdateAnime
import eu.kanade.domain.items.episode.interactor.SetSeenStatus
import eu.kanade.tachiyomi.animesource.online.AnimeHttpSource
import eu.kanade.tachiyomi.data.cache.AnimeBackgroundCache
import eu.kanade.tachiyomi.data.cache.AnimeCoverCache
import eu.kanade.tachiyomi.data.download.anime.AnimeDownloadManager
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import tachiyomi.domain.category.anime.interactor.GetVisibleAnimeCategories
import tachiyomi.domain.category.anime.interactor.SetAnimeCategories
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.entries.anime.model.AnimeUpdate
import tachiyomi.domain.history.anime.interactor.GetNextEpisodes
import tachiyomi.domain.items.episode.interactor.GetEpisodesByAnimeId
import tachiyomi.domain.items.episode.model.Episode
import tachiyomi.domain.source.anime.service.AnimeSourceManager

class AnimeLibraryActionsTest {

    private val getCategories = mockk<GetVisibleAnimeCategories>()
    private val getNextEpisodes = mockk<GetNextEpisodes>()
    private val setSeenStatus = mockk<SetSeenStatus>(relaxed = true)
    private val updateAnime = mockk<UpdateAnime>(relaxed = true)
    private val setAnimeCategories = mockk<SetAnimeCategories>(relaxed = true)
    private val sourceManager = mockk<AnimeSourceManager>()
    private val downloadManager = mockk<AnimeDownloadManager>(relaxed = true)

    private val actions = AnimeLibraryActions(
        getCategories = getCategories,
        getNextEpisodes = getNextEpisodes,
        getEpisodesByAnimeId = mockk<GetEpisodesByAnimeId>(),
        setSeenStatus = setSeenStatus,
        updateAnime = updateAnime,
        setAnimeCategories = setAnimeCategories,
        coverCache = mockk<AnimeCoverCache>(relaxed = true),
        backgroundCache = mockk<AnimeBackgroundCache>(relaxed = true),
        sourceManager = sourceManager,
        downloadManager = downloadManager,
    )

    private fun anime(id: Long) = Anime.create().copy(id = id, title = "anime $id", source = 100L + id)

    private fun category(id: Long) = Category(id = id, name = "c$id", order = id, flags = 0, hidden = false)

    @Test
    fun `mark seen sets the status of every title`() = runTest {
        actions.markSeen(listOf(anime(1), anime(2)), seen = true)

        coVerify(exactly = 1) { setSeenStatus.await(anime(1), true) }
        coVerify(exactly = 1) { setSeenStatus.await(anime(2), true) }
    }

    @Test
    fun `remove from library unfavorites each title once and keeps the files`() = runTest {
        actions.removeAnimes(listOf(anime(1), anime(1), anime(2)), deleteFromLibrary = true, deleteEpisodes = false)

        coVerify {
            updateAnime.awaitAll(listOf(AnimeUpdate(id = 1, favorite = false), AnimeUpdate(id = 2, favorite = false)))
        }
        verify(exactly = 0) { downloadManager.deleteAnime(any(), any(), any()) }
    }

    @Test
    fun `delete episodes removes the files of titles with an http source`() = runTest {
        val http = mockk<AnimeHttpSource>()
        every { sourceManager.get(101L) } returns http
        every { sourceManager.get(102L) } returns null

        actions.removeAnimes(listOf(anime(1), anime(2)), deleteFromLibrary = false, deleteEpisodes = true)

        verify(exactly = 1) { downloadManager.deleteAnime(anime(1), http, any()) }
        verify(exactly = 0) { downloadManager.deleteAnime(anime(2), any(), any()) }
        coVerify(exactly = 0) { updateAnime.awaitAll(any()) }
    }

    @Test
    fun `download queues the next episodes that are not queued or downloaded`() = runTest {
        val episodes = (1L..4L).map { Episode.create().copy(id = it, name = "ep $it") }
        coEvery { getNextEpisodes.await(1L, true) } returns episodes
        every { downloadManager.getQueuedDownloadOrNull(any()) } returns null
        every { downloadManager.isEpisodeDownloaded("ep 1", any(), any(), any(), any()) } returns true
        every { downloadManager.isEpisodeDownloaded("ep 2", any(), any(), any(), any()) } returns false
        every { downloadManager.isEpisodeDownloaded("ep 3", any(), any(), any(), any()) } returns false
        every { downloadManager.isEpisodeDownloaded("ep 4", any(), any(), any(), any()) } returns false

        actions.downloadUnseenEpisodes(listOf(anime(1)), amount = 2)

        verify(exactly = 1) { downloadManager.downloadEpisodes(anime(1), episodes.subList(1, 3), any(), any(), any()) }
    }

    @Test
    fun `download with no amount queues every unseen episode`() = runTest {
        val episodes = (1L..3L).map { Episode.create().copy(id = it, name = "ep $it") }
        coEvery { getNextEpisodes.await(1L, true) } returns episodes
        every { downloadManager.getQueuedDownloadOrNull(any()) } returns null
        every { downloadManager.isEpisodeDownloaded(any(), any(), any(), any(), any()) } returns false

        actions.downloadUnseenEpisodes(listOf(anime(1)), amount = null)

        verify(exactly = 1) { downloadManager.downloadEpisodes(anime(1), episodes, any(), any(), any()) }
    }

    @Test
    fun `set categories removes then adds ids for each title`() = runTest {
        coEvery { getCategories.await(1L) } returns listOf(category(1), category(2))
        coEvery { getCategories.await(2L) } returns listOf(category(2))

        actions.setCategories(listOf(anime(1), anime(2)), addCategories = listOf(3), removeCategories = listOf(1))

        coVerify { setAnimeCategories.await(1L, listOf(2L, 3L)) }
        coVerify { setAnimeCategories.await(2L, listOf(2L, 3L)) }
    }

    @Test
    fun `common categories are shared by every title and mix categories are the rest`() = runTest {
        coEvery { getCategories.await(1L) } returns listOf(category(1), category(2))
        coEvery { getCategories.await(2L) } returns listOf(category(2), category(3))

        val titles = listOf(anime(1), anime(2))

        assertEquals(setOf(category(2)), actions.getCommonCategories(titles).toSet())
        assertEquals(setOf(category(1), category(3)), actions.getMixCategories(titles).toSet())
        assertEquals(emptyList<Category>(), actions.getCommonCategories(emptyList()).toList())
    }
}
