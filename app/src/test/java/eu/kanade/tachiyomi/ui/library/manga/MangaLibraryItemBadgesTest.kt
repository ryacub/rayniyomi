package eu.kanade.tachiyomi.ui.library.manga

import eu.kanade.presentation.library.components.LibraryItemBadges
import eu.kanade.tachiyomi.ui.library.all.CardOptions
import io.mockk.mockk
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.domain.library.manga.LibraryManga
import tachiyomi.domain.source.manga.service.MangaSourceManager

class MangaLibraryItemBadgesTest {

    private val item = MangaLibraryItem(
        LibraryManga(
            manga = Manga.create().copy(id = 1L),
            category = 0L,
            totalChapters = 10L,
            readCount = 0L,
            bookmarkCount = 0L,
            latestUpload = 0L,
            chapterFetchedAt = 0L,
            lastRead = 0L,
        ),
        downloadCount = 3L,
        unreadCount = 5L,
        isLocal = true,
        sourceLanguage = "en",
        sourceManager = mockk<MangaSourceManager>(),
    )

    private val allOn = CardOptions(
        showUnread = true,
        showDownloads = true,
        showLocal = true,
        showLanguage = true,
        showContinue = false,
    )

    @Test
    fun `every badge shows when every option is on`() {
        assertEquals(LibraryItemBadges(3L, 5L, true, "en"), item.badges(allOn))
    }

    @Test
    fun `download option off hides only the download count`() {
        assertEquals(
            LibraryItemBadges(0L, 5L, true, "en"),
            item.badges(allOn.copy(showDownloads = false)),
        )
    }

    @Test
    fun `unread option off hides only the unviewed count`() {
        assertEquals(
            LibraryItemBadges(3L, 0L, true, "en"),
            item.badges(allOn.copy(showUnread = false)),
        )
    }

    @Test
    fun `local option off hides only the local flag`() {
        assertEquals(
            LibraryItemBadges(3L, 5L, false, "en"),
            item.badges(allOn.copy(showLocal = false)),
        )
    }

    @Test
    fun `language option off hides only the language`() {
        assertEquals(
            LibraryItemBadges(3L, 5L, true, ""),
            item.badges(allOn.copy(showLanguage = false)),
        )
    }
}
