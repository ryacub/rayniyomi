package eu.kanade.tachiyomi.ui.reader

import android.content.Context
import android.content.Intent
import eu.kanade.tachiyomi.ui.entries.manga.MangaScreen
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkConstructor
import io.mockk.unmockkConstructor
import io.mockk.verify
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import tachiyomi.domain.items.chapter.model.Chapter
import java.io.Serializable

class ReaderActivityIntentTest {

    @BeforeEach
    fun setUp() {
        mockkConstructor(Intent::class)
        val stubIntent = mockk<Intent>(relaxed = true)
        every { anyConstructed<Intent>().putExtra("manga", any<Serializable>()) } returns stubIntent
        every { anyConstructed<Intent>().putExtra(ReaderActivity.FILTER_MANGA_ID_EXTRA, any<Long>()) } returns
            stubIntent
    }

    @AfterEach
    fun tearDown() {
        unmockkConstructor(Intent::class)
    }

    @Test
    fun `manga screen launch keeps chapter owner and carries filter entry id`() {
        val context = mockk<Context>(relaxed = true)
        val chapterOwnerId = 22L
        val filterEntryId = 11L

        MangaScreen(filterEntryId).openChapter(
            context,
            Chapter.create().copy(id = 33L, mangaId = chapterOwnerId),
            cover = null,
        )

        verify { anyConstructed<Intent>().putExtra("manga", chapterOwnerId as Serializable) }
        verify { anyConstructed<Intent>().putExtra(ReaderActivity.FILTER_MANGA_ID_EXTRA, filterEntryId) }
    }
}
