package eu.kanade.presentation.library.components

import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.tachiyomi.animesource.AnimeSource
import eu.kanade.tachiyomi.di.testAppGraph
import eu.kanade.tachiyomi.source.MangaSource
import eu.kanade.tachiyomi.ui.library.anime.AnimeLibraryItem
import eu.kanade.tachiyomi.ui.library.manga.MangaLibraryItem
import eu.kanade.tachiyomi.ui.library.toLibraryHero
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.InMemoryPreferenceStore
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.domain.items.chapter.model.Chapter
import tachiyomi.domain.items.episode.model.Episode
import tachiyomi.domain.library.anime.LibraryAnime
import tachiyomi.domain.library.manga.LibraryManga
import tachiyomi.domain.source.anime.service.AnimeSourceManager
import tachiyomi.domain.source.manga.service.MangaSourceManager

class LibraryHeroModelTest {

    @BeforeEach
    fun setUp() {
        every { testAppGraph.sourcePreferences } returns SourcePreferences(InMemoryPreferenceStore(emptySequence()))
    }

    @Test
    fun `anime progress is the position in the episode when its length is known`() {
        val next = Episode.create().copy(lastSecondSeen = 300, totalSeconds = 1200)

        assertEquals(HeroProgress.InItem(0.25f), animeHeroProgress(next, seen = 4, total = 12))
    }

    @Test
    fun `anime progress falls back to the title when the length is unknown`() {
        val next = Episode.create().copy(lastSecondSeen = 300, totalSeconds = 0)

        assertEquals(HeroProgress.OfTitle(viewed = 4, total = 12), animeHeroProgress(next, seen = 4, total = 12))
    }

    @Test
    fun `anime progress stays between zero and one`() {
        val next = Episode.create().copy(lastSecondSeen = 5000, totalSeconds = 1200)

        assertEquals(HeroProgress.InItem(1f), animeHeroProgress(next, seen = 0, total = 12))
    }

    @Test
    fun `manga progress counts the page being read out of the page total`() {
        val next = Chapter.create().copy(lastPageRead = 2, totalPages = 12)

        assertEquals(HeroProgress.InItem(3f / 12f), mangaHeroProgress(next, read = 5, total = 40))
    }

    @Test
    fun `manga progress falls back to the title when the page total is null or zero`() {
        val unknown = Chapter.create().copy(lastPageRead = 2, totalPages = null)
        val zero = Chapter.create().copy(lastPageRead = 2, totalPages = 0)

        assertEquals(HeroProgress.OfTitle(5, 40), mangaHeroProgress(unknown, read = 5, total = 40))
        assertEquals(HeroProgress.OfTitle(5, 40), mangaHeroProgress(zero, read = 5, total = 40))
    }

    @Test
    fun `manga progress stays between zero and one`() {
        val next = Chapter.create().copy(lastPageRead = 30, totalPages = 12)

        assertEquals(HeroProgress.InItem(1f), mangaHeroProgress(next, read = 5, total = 40))
    }

    @Test
    fun `an anime hero takes its number and name from the next episode and its language from the source`() {
        val item = animeItem()
        val next = Episode.create().copy(id = 9, name = "The Duel", episodeNumber = 7.0)

        val hero = toLibraryHero(item, next)

        assertEquals(1L, hero.id)
        assertEquals("Frieren", hero.title)
        assertEquals(PillMedia.ANIME, hero.media)
        assertEquals(7.0, hero.itemNumber)
        assertEquals("The Duel", hero.itemName)
        assertEquals("en", hero.language)
        assertEquals(item.sourceName, hero.sourceName)
    }

    @Test
    fun `a manga hero takes its number and name from the next chapter and its language from the source`() {
        val item = mangaItem()
        val next = Chapter.create().copy(id = 9, name = "Chapter Twelve", chapterNumber = 12.5)

        val hero = toLibraryHero(item, next)

        assertEquals("Berserk", hero.title)
        assertEquals(PillMedia.MANGA, hero.media)
        assertEquals(12.5, hero.itemNumber)
        assertEquals("Chapter Twelve", hero.itemName)
        assertEquals("ja", hero.language)
    }

    @Test
    fun `the hero shows only without a search and without a selection`() {
        val hero = toLibraryHero(animeItem(), Episode.create())

        assertTrue(heroVisible(hero, searchQuery = null, selectionMode = false))
        assertTrue(heroVisible(hero, searchQuery = "", selectionMode = false))
        assertFalse(heroVisible(hero, searchQuery = "fri", selectionMode = false))
        assertFalse(heroVisible(hero, searchQuery = null, selectionMode = true))
        assertFalse(heroVisible(null, searchQuery = null, selectionMode = false))
    }

    private fun animeItem(): AnimeLibraryItem {
        val source = mockk<AnimeSource> {
            every { name } returns "Source"
            every { lang } returns "en"
        }
        val sourceManager = mockk<AnimeSourceManager> { every { getOrStub(any()) } returns source }
        val library = LibraryAnime(
            anime = Anime.create().copy(id = 1, title = "Frieren"),
            category = 0, totalCount = 12, seenCount = 4, bookmarkCount = 0, fillermarkCount = 0,
            latestUpload = 0, episodeFetchedAt = 0, lastSeen = 5,
        )
        return AnimeLibraryItem(library, sourceLanguage = "", sourceManager = sourceManager)
    }

    private fun mangaItem(): MangaLibraryItem {
        val source = mockk<MangaSource> {
            every { name } returns "Source"
            every { lang } returns "ja"
        }
        val sourceManager = mockk<MangaSourceManager> { every { getOrStub(any()) } returns source }
        val library = LibraryManga(
            manga = Manga.create().copy(id = 2, title = "Berserk"),
            category = 0,
            totalChapters = 40,
            readCount = 5,
            bookmarkCount = 0,
            latestUpload = 0,
            chapterFetchedAt = 0,
            lastRead = 5,
        )
        return MangaLibraryItem(library, sourceLanguage = "", sourceManager = sourceManager)
    }
}
