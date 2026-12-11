package eu.kanade.presentation.library.manga

import android.app.Application
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import eu.kanade.tachiyomi.ui.library.all.CardOptions
import eu.kanade.tachiyomi.ui.library.manga.MangaLibraryItem
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.domain.library.manga.LibraryManga
import tachiyomi.domain.source.manga.service.MangaSourceManager
import java.lang.reflect.Proxy

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [34])
class MangaLibraryBadgesTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val sourceManager = Proxy.newProxyInstance(
        MangaSourceManager::class.java.classLoader,
        arrayOf(MangaSourceManager::class.java),
    ) { _, _, _ -> null } as MangaSourceManager

    private val item = MangaLibraryItem(
        LibraryManga(
            manga = Manga.create().copy(id = 1L, title = "First"),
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
        sourceManager = sourceManager,
    )

    private val allOn = CardOptions(
        showUnread = true,
        showDownloads = true,
        showLocal = true,
        showLanguage = true,
        showContinue = false,
    )

    private fun setGrid(options: CardOptions) {
        composeRule.setContent {
            TachiyomiPreviewTheme {
                MangaLibraryCompactGrid(
                    items = listOf(item),
                    showTitle = true,
                    columns = 2,
                    contentPadding = PaddingValues(),
                    selection = emptyList(),
                    onClick = {},
                    onLongClick = {},
                    onClickContinueReading = null,
                    searchQuery = null,
                    onGlobalSearchClicked = {},
                    cardOptions = options,
                )
            }
        }
    }

    @Test
    fun `the unread badge shows with the unread option on`() {
        setGrid(allOn)

        composeRule.onNodeWithText("5").assertExists()
    }

    @Test
    fun `the unread badge is hidden with the unread option off`() {
        setGrid(allOn.copy(showUnread = false))

        composeRule.onNodeWithText("5").assertDoesNotExist()
    }

    @Test
    fun `the download badge shows with the download option on`() {
        setGrid(allOn)

        composeRule.onNodeWithText("3").assertExists()
    }

    @Test
    fun `the download badge is hidden with the download option off`() {
        setGrid(allOn.copy(showDownloads = false))

        composeRule.onNodeWithText("3").assertDoesNotExist()
    }
}
