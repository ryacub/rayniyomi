package eu.kanade.tachiyomi.ui.reader

import android.content.Context
import android.content.Intent
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkConstructor
import io.mockk.unmockkConstructor
import io.mockk.verify
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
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
    fun `new intent keeps chapter owner and carries filter entry id`() {
        val context = mockk<Context>(relaxed = true)
        val chapterOwnerId = 22L
        val filterEntryId = 11L

        ReaderActivity.newIntent(context, chapterOwnerId, 33L, filterMangaId = filterEntryId)

        verify { anyConstructed<Intent>().putExtra("manga", chapterOwnerId as Serializable) }
        verify { anyConstructed<Intent>().putExtra(ReaderActivity.FILTER_MANGA_ID_EXTRA, filterEntryId) }
    }
}
