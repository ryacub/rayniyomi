package eu.kanade.presentation.library.components

import eu.kanade.tachiyomi.animesource.model.SAnime
import eu.kanade.tachiyomi.source.model.SManga
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import tachiyomi.i18n.MR

class LibraryCardRulesTest {

    @Test
    fun `pill shows the unviewed count when there is something left`() {
        assertEquals(
            LibraryPillText(PillMedia.ANIME, PillStatus.Unviewed(4)),
            libraryPillText(PillMedia.ANIME, 4, isCompleted = false, showUnread = true),
        )
        assertEquals(
            LibraryPillText(PillMedia.MANGA, PillStatus.Unviewed(12)),
            libraryPillText(PillMedia.MANGA, 12, isCompleted = false, showUnread = true),
        )
    }

    @Test
    fun `pill says up to date when nothing is left and the title is not completed`() {
        assertEquals(
            LibraryPillText(PillMedia.MANGA, PillStatus.UpToDate),
            libraryPillText(PillMedia.MANGA, 0, isCompleted = false, showUnread = true),
        )
    }

    @Test
    fun `pill says completed for a completed title`() {
        assertEquals(
            LibraryPillText(PillMedia.ANIME, PillStatus.Completed),
            libraryPillText(PillMedia.ANIME, 0, isCompleted = true, showUnread = true),
        )
    }

    @Test
    fun `pill shows only the media when the unread option is off`() {
        assertEquals(
            LibraryPillText(PillMedia.ANIME, null),
            libraryPillText(PillMedia.ANIME, 4, isCompleted = false, showUnread = false),
        )
        assertEquals(
            LibraryPillText(PillMedia.MANGA, null),
            libraryPillText(PillMedia.MANGA, 0, isCompleted = false, showUnread = false),
        )
    }

    @Test
    fun `pill shows only the media for a completed title when the unread option is off`() {
        assertEquals(
            LibraryPillText(PillMedia.MANGA, null),
            libraryPillText(PillMedia.MANGA, 0, isCompleted = true, showUnread = false),
        )
    }

    @Test
    fun `pill without a media has no prefix`() {
        assertEquals(
            LibraryPillText(null, PillStatus.Unviewed(3)),
            libraryPillText(null, 3, isCompleted = false, showUnread = true),
        )
    }

    @Test
    fun `a title is completed only when nothing is left and the status is completed`() {
        assertTrue(isCompletedTitle(SManga.COMPLETED.toLong(), 0))
        assertFalse(isCompletedTitle(SManga.COMPLETED.toLong(), 2))
        assertFalse(isCompletedTitle(SManga.ONGOING.toLong(), 0))
    }

    @Test
    fun `publishing status text covers every manga constant`() {
        assertEquals(MR.strings.ongoing, publishingStatusText(SManga.ONGOING.toLong(), isAnime = false))
        assertEquals(MR.strings.completed, publishingStatusText(SManga.COMPLETED.toLong(), isAnime = false))
        assertEquals(MR.strings.licensed, publishingStatusText(SManga.LICENSED.toLong(), isAnime = false))
        assertEquals(
            MR.strings.publishing_finished,
            publishingStatusText(SManga.PUBLISHING_FINISHED.toLong(), isAnime = false),
        )
        assertEquals(MR.strings.cancelled, publishingStatusText(SManga.CANCELLED.toLong(), isAnime = false))
        assertEquals(MR.strings.on_hiatus, publishingStatusText(SManga.ON_HIATUS.toLong(), isAnime = false))
        assertNull(publishingStatusText(SManga.UNKNOWN.toLong(), isAnime = false))
    }

    @Test
    fun `publishing status text covers every anime constant`() {
        assertEquals(MR.strings.ongoing, publishingStatusText(SAnime.ONGOING.toLong(), isAnime = true))
        assertEquals(MR.strings.completed, publishingStatusText(SAnime.COMPLETED.toLong(), isAnime = true))
        assertEquals(MR.strings.licensed, publishingStatusText(SAnime.LICENSED.toLong(), isAnime = true))
        assertEquals(
            MR.strings.publishing_finished,
            publishingStatusText(SAnime.PUBLISHING_FINISHED.toLong(), isAnime = true),
        )
        assertEquals(MR.strings.cancelled, publishingStatusText(SAnime.CANCELLED.toLong(), isAnime = true))
        assertEquals(MR.strings.on_hiatus, publishingStatusText(SAnime.ON_HIATUS.toLong(), isAnime = true))
        assertEquals(MR.strings.label_upcoming, publishingStatusText(SAnime.UPCOMING.toLong(), isAnime = true))
        assertNull(publishingStatusText(SAnime.UNKNOWN.toLong(), isAnime = true))
    }

    @Test
    fun `upcoming is an anime only status`() {
        assertNull(publishingStatusText(SAnime.UPCOMING.toLong(), isAnime = false))
    }

    @Test
    fun `auto columns give two on common portrait phones`() {
        assertEquals(2, cardGridColumns(0, widthDp = 360, isLandscape = false))
        assertEquals(2, cardGridColumns(0, widthDp = 412, isLandscape = false))
    }

    @Test
    fun `a chosen number of columns wins`() {
        assertEquals(5, cardGridColumns(5, widthDp = 360, isLandscape = false))
        assertEquals(1, cardGridColumns(1, widthDp = 900, isLandscape = true))
    }

    @Test
    fun `auto columns grow on landscape phones and tablets`() {
        assertEquals(3, cardGridColumns(0, widthDp = 480, isLandscape = true))
        assertEquals(2, cardGridColumns(0, widthDp = 480, isLandscape = false))
        assertEquals(3, cardGridColumns(0, widthDp = 640, isLandscape = true))
        assertEquals(4, cardGridColumns(0, widthDp = 800, isLandscape = true))
        assertEquals(3, cardGridColumns(0, widthDp = 600, isLandscape = false))
        assertEquals(6, cardGridColumns(0, widthDp = 1280, isLandscape = false))
    }
}
