package eu.kanade.tachiyomi.ui.browse

import eu.kanade.domain.source.anime.interactor.GetEnabledAnimeSources
import eu.kanade.domain.source.manga.interactor.GetEnabledMangaSources
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.presentation.browse.anime.AnimeSourceUiModel
import eu.kanade.presentation.browse.manga.MangaSourceUiModel
import eu.kanade.tachiyomi.ui.browse.anime.source.AnimeSourcesScreenModel
import eu.kanade.tachiyomi.ui.browse.manga.source.MangaSourcesScreenModel
import eu.kanade.tachiyomi.ui.updates.InMemoryPreferenceStore
import io.mockk.every
import io.mockk.mockk
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import tachiyomi.domain.source.anime.model.AnimeSource
import tachiyomi.domain.source.manga.model.Source

class BrowseSourcesDataTest {

    @Test
    fun `All groups enabled sources and keeps both Local rows and the last used row`() = runTest {
        val preferences = SourcePreferences(InMemoryPreferenceStore()).apply {
            enabledLanguages().set(setOf("all", "es", "de", ""))
            disabledMangaSources().set(setOf("8"))
            lastUsedAnimeSource().set(2L)
            pinnedAnimeSources().set(setOf("2"))
        }
        val anime = GetEnabledAnimeSources(
            mockk {
                every { getAnimeSources() } returns flowOf(
                    listOf(
                        animeSource(0, "Local anime", "local"),
                        animeSource(2, "A pinned last used anime", "es"),
                        animeSource(3, "Multi anime", "all"),
                        animeSource(4, "Zulu", "de"),
                        animeSource(5, "Hidden language", "fr"),
                    ),
                )
            },
            preferences,
        ).subscribe().first()
        val manga = GetEnabledMangaSources(
            mockk {
                every { getMangaSources() } returns flowOf(
                    listOf(
                        mangaSource(0, "Local manga", "local"),
                        mangaSource(6, "alpha", "de"),
                        mangaSource(7, "Another language", "es"),
                        mangaSource(8, "Disabled source", "de"),
                        mangaSource(9, "No language", ""),
                    ),
                )
            },
            preferences,
        ).subscribe().first()
        val animeState = AnimeSourcesScreenModel.State(
            isLoading = false,
            items = anime.map { AnimeSourceUiModel.Item(it) }.toImmutableList(),
        ).browseSources()
        val mangaState = MangaSourcesScreenModel.State(
            isLoading = false,
            items = manga.map { MangaSourceUiModel.Item(it) }.toImmutableList(),
        ).browseSources()
        val rows = mergeBrowseLists(animeState.list, mangaState.list, sourceNameOrder).rows
        val groups = groupBrowseSources(rows, "") { language ->
            when (language) {
                "es" -> "Castellano"
                "de" -> "Deutsch"
                else -> language
            }
        }

        assertEquals(
            listOf(
                SourceGroup(SourceGroupType.PINNED),
                SourceGroup(SourceGroupType.MULTI, "all"),
                SourceGroup(SourceGroupType.LANGUAGE, "es"),
                SourceGroup(SourceGroupType.LANGUAGE, "de"),
                SourceGroup(SourceGroupType.LOCAL),
                SourceGroup(SourceGroupType.UNSPECIFIED),
            ),
            groups.keys.toList(),
        )
        assertEquals(animeState.lastUsed, groups.getValue(SourceGroup(SourceGroupType.PINNED)).single())
        assertEquals(
            listOf("alpha", "Zulu"),
            groups.getValue(SourceGroup(SourceGroupType.LANGUAGE, "de")).map { it.name },
        )
        assertEquals(
            setOf("ANIME-0", "MANGA-0"),
            groups.getValue(SourceGroup(SourceGroupType.LOCAL)).map { it.key }.toSet(),
        )
        assertEquals(8, rows.size)
        assertEquals(listOf("alpha"), groupBrowseSources(rows, "ALP") { it }.values.flatten().map { it.name })
    }

    @Test
    fun `last used prefers the newest available time and falls back for old app data`() {
        val anime = BrowseSourceRow.Anime(animeSource(1, "Anime", "es"))
        val manga = BrowseSourceRow.Manga(mangaSource(1, "Manga", "es"))

        assertEquals(anime, latestBrowseSource(anime, 0, manga, 0))
        assertEquals(manga, latestBrowseSource(null, 0, manga, 0))
        assertEquals(anime, latestBrowseSource(anime, 5, manga, 0))
        assertEquals(manga, latestBrowseSource(anime, 0, manga, 10))
        assertEquals(manga, latestBrowseSource(anime, 5, manga, 10))
        assertEquals(anime, latestBrowseSource(anime, 10, manga, 5))
    }

    @Test
    fun `All waits for both media and preserves rows from either successful media`() {
        val pending = BrowseListLoad<String>(emptyList(), isLoading = true)
        val animeFailed = BrowseListLoad<String>(emptyList(), isLoading = false, setOf(BrowseMedia.ANIME))
        val mangaFailed = BrowseListLoad<String>(emptyList(), isLoading = false, setOf(BrowseMedia.MANGA))
        val loaded = BrowseListLoad(listOf("source"), isLoading = false)
        val order = naturalOrder<String>()

        val waiting = mergeBrowseLists(animeFailed, pending, order)
        assertTrue(waiting.isLoading)
        assertTrue(mergeBrowseLists(pending, mangaFailed, order).isLoading)
        assertEquals(loaded.copy(failedMedia = setOf(BrowseMedia.ANIME)), mergeBrowseLists(animeFailed, loaded, order))
        assertEquals(loaded.copy(failedMedia = setOf(BrowseMedia.MANGA)), mergeBrowseLists(loaded, mangaFailed, order))

        val tracker = BrowseLoadErrorTracker()
        assertTrue(tracker.pending(waiting).isEmpty())
        val bothFailed = mergeBrowseLists(animeFailed, mangaFailed, order)
        val notice = tracker.pending(bothFailed)
        assertEquals(setOf(BrowseMedia.ANIME, BrowseMedia.MANGA), notice)
        tracker.markShown(notice)
        assertTrue(tracker.pending(bothFailed).isEmpty())
        assertTrue(tracker.pending(animeFailed).isEmpty())
        assertEquals(notice, BrowseLoadErrorTracker().pending(bothFailed))
    }

    @Test
    fun `anime load error maps to failed anime media`() {
        assertEquals(
            setOf(BrowseMedia.ANIME),
            AnimeSourcesScreenModel.State(isLoading = false, hasLoadError = true).browseSources().list.failedMedia,
        )
        assertTrue(
            AnimeSourcesScreenModel.State(isLoading = false, hasLoadError = false)
                .browseSources().list.failedMedia.isEmpty(),
        )
    }

    @Test
    fun `manga load error maps to failed manga media`() {
        assertEquals(
            setOf(BrowseMedia.MANGA),
            MangaSourcesScreenModel.State(isLoading = false, hasLoadError = true).browseSources().list.failedMedia,
        )
        assertTrue(
            MangaSourcesScreenModel.State(isLoading = false, hasLoadError = false)
                .browseSources().list.failedMedia.isEmpty(),
        )
    }

    private fun animeSource(id: Long, name: String, lang: String) = AnimeSource(id, lang, name, true, false)

    private fun mangaSource(id: Long, name: String, lang: String) = Source(id, lang, name, true, false)
}
