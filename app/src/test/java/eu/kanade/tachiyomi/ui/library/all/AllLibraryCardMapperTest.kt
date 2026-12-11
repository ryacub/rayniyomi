package eu.kanade.tachiyomi.ui.library.all

import eu.kanade.presentation.library.components.CardProgress
import eu.kanade.presentation.library.components.LibraryPillText
import eu.kanade.presentation.library.components.PillMedia
import eu.kanade.presentation.library.components.PillStatus
import eu.kanade.tachiyomi.animesource.model.FetchType
import eu.kanade.tachiyomi.source.model.SManga
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import tachiyomi.domain.entries.anime.model.AnimeCover
import tachiyomi.domain.entries.manga.model.MangaCover

class AllLibraryCardMapperTest {

    private val allOn = CardOptions(
        showUnread = true,
        showDownloads = true,
        showLocal = true,
        showLanguage = true,
        showContinue = true,
    )
    private val allOff = CardOptions(
        showUnread = false,
        showDownloads = false,
        showLocal = false,
        showLanguage = false,
        showContinue = false,
    )

    @Test
    fun `anime progress shows seen of total and the fraction`() {
        val model = animeItem(1, "A", total = 28, seen = 24, lastSeen = 5).toCardModel(allOn, "Source")

        assertEquals(CardProgress.Episodes(seen = 24, total = 28), model.progress)
        assertEquals(24f / 28f, model.progressFraction)
        assertEquals(24L, model.startedCount)
        assertFalse(model.isCompleted)
    }

    @Test
    fun `manga progress shows the chapters read and the fraction`() {
        val model = mangaItem(1, "M", total = 40, read = 18, lastRead = 5).toCardModel(allOn, "Source")

        assertEquals(CardProgress.Chapters(read = 18), model.progress)
        assertEquals(18f / 40f, model.progressFraction)
        assertEquals(18L, model.startedCount)
    }

    @Test
    fun `a completed title with nothing left shows Complete and a full bar`() {
        val model = mangaItem(1, "M", total = 10, read = 10, status = SManga.COMPLETED.toLong())
            .toCardModel(allOn, "Source")

        assertEquals(CardProgress.Complete, model.progress)
        assertEquals(1f, model.progressFraction)
        assertTrue(model.isCompleted)
        assertEquals(LibraryPillText(PillMedia.MANGA, PillStatus.Completed), model.pill)
    }

    @Test
    fun `an ongoing title with nothing left is up to date, not complete`() {
        val model = animeItem(1, "A", total = 10, seen = 10).toCardModel(allOn, "Source")

        assertEquals(LibraryPillText(PillMedia.ANIME, PillStatus.UpToDate), model.pill)
        assertFalse(model.isCompleted)
    }

    @Test
    fun `an empty title has an empty bar and no started count`() {
        val model = animeItem(1, "A", total = 0, seen = 0).toCardModel(allOn, "Source")

        assertEquals(0f, model.progressFraction)
        assertNull(model.startedCount)
    }

    @Test
    fun `the pill uses the raw unviewed count with the media`() {
        val anime = animeItem(1, total = 10, seen = 6, badgeUnseen = 0).toCardModel(allOn, "Source")
        val manga = mangaItem(1, total = 20, read = 8, badgeUnread = 0).toCardModel(allOn, "Source")

        assertEquals(LibraryPillText(PillMedia.ANIME, PillStatus.Unviewed(4)), anime.pill)
        assertEquals(LibraryPillText(PillMedia.MANGA, PillStatus.Unviewed(12)), manga.pill)
    }

    @Test
    fun `the unread option off leaves only the media in the pill`() {
        val model = animeItem(1, total = 10, seen = 6).toCardModel(allOff, "Source")

        assertEquals(LibraryPillText(PillMedia.ANIME, null), model.pill)
    }

    @Test
    fun `badges follow the option flags`() {
        val item = animeItem(1, isLocal = true, downloadCount = 3, sourceLanguage = "EN", total = 5, seen = 1)

        val on = item.toCardModel(allOn, "Source")
        val off = item.toCardModel(allOff, "Source")

        assertTrue(on.isDownloaded)
        assertTrue(on.isLocal)
        assertEquals("EN", on.language)
        assertTrue(on.showContinue)
        assertFalse(off.isDownloaded)
        assertFalse(off.isLocal)
        assertEquals("", off.language)
        assertFalse(off.showContinue)
    }

    @Test
    fun `no downloads means no downloaded mark`() {
        val model = mangaItem(1, downloadCount = 0).toCardModel(allOn, "Source")

        assertFalse(model.isDownloaded)
    }

    @Test
    fun `the continue button needs something left to open`() {
        val finished = animeItem(1, total = 4, seen = 4, lastSeen = 3).toCardModel(allOn, "Source")

        assertFalse(finished.showContinue)
    }

    @Test
    fun `title, source, author and cover come from the entry`() {
        val anime = animeItem(7, "Frieren", author = "Author A").toCardModel(allOn, "Source A")
        val manga = mangaItem(9, "Berserk").toCardModel(allOn, "Source M")

        assertEquals("Frieren", anime.title)
        assertEquals("Source A", anime.source)
        assertEquals("Author A", anime.author)
        assertEquals(7L, (anime.coverData as AnimeCover).animeId)
        assertEquals(PillMedia.ANIME, anime.media)
        assertEquals("Berserk", manga.title)
        assertNull(manga.author)
        assertEquals(9L, (manga.coverData as MangaCover).mangaId)
        assertEquals(PillMedia.MANGA, manga.media)
    }

    @Test
    fun `without the media in the pill a manga still reads as manga`() {
        val model = mangaItem(1, "M", total = 20, read = 8, lastRead = 5)
            .toCardModel(allOn, "Source", showPillMedia = false)

        assertEquals(LibraryPillText(null, PillStatus.Unviewed(12)), model.pill)
        assertEquals(PillMedia.MANGA, model.media)
    }

    @Test
    fun `the media stays in the pill by default`() {
        val model = mangaItem(1, "M", total = 20, read = 8, lastRead = 5).toCardModel(allOn, "Source")

        assertEquals(PillMedia.MANGA, model.pill.media)
    }

    @Test
    fun `a season parent shows the seasons left when the chips ask for it`() {
        val parent = animeItem(1, "A", total = 3, seen = 1, lastSeen = 5, fetchType = FetchType.Seasons)

        assertEquals(
            LibraryPillText(PillMedia.ANIME, PillStatus.SeasonsLeft(2)),
            parent.toCardModel(allOn, "Source", showSeasonsLeft = true).pill,
        )
        assertEquals(
            LibraryPillText(PillMedia.ANIME, PillStatus.Unviewed(2)),
            parent.toCardModel(allOn, "Source").pill,
        )
    }

    @Test
    fun `a title that is not a season parent never shows seasons left`() {
        val series = animeItem(1, "A", total = 12, seen = 4, lastSeen = 5)

        assertEquals(
            LibraryPillText(PillMedia.ANIME, PillStatus.Unviewed(8)),
            series.toCardModel(allOn, "Source", showSeasonsLeft = true).pill,
        )
    }
}
