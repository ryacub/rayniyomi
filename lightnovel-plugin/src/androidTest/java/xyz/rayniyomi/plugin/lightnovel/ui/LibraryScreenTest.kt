package xyz.rayniyomi.plugin.lightnovel.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import xyz.rayniyomi.lightnovel.contract.LightNovelTransferDisplayStatus
import xyz.rayniyomi.lightnovel.contract.LightNovelTransferDisplayStatus.COMPLETED
import xyz.rayniyomi.lightnovel.contract.LightNovelTransferDisplayStatus.FAILED
import xyz.rayniyomi.lightnovel.contract.LightNovelTransferDisplayStatus.IMPORTING
import xyz.rayniyomi.lightnovel.contract.LightNovelTransferDisplayStatus.PAUSED_LOW_STORAGE
import xyz.rayniyomi.lightnovel.contract.LightNovelTransferDisplayStatus.PREPARING
import xyz.rayniyomi.lightnovel.contract.LightNovelTransferDisplayStatus.STALLED
import xyz.rayniyomi.lightnovel.contract.LightNovelTransferDisplayStatus.VERIFYING
import xyz.rayniyomi.plugin.lightnovel.R
import xyz.rayniyomi.plugin.lightnovel.data.NovelBook
import xyz.rayniyomi.plugin.lightnovel.data.NovelImportStatus

@RunWith(AndroidJUnit4::class)
class LibraryScreenTest {
    @get:Rule
    val rule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    private val progressBar = SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo)

    private var status by mutableStateOf(NovelImportStatus(displayStatus = COMPLETED, progressPercent = 100))
    private var books by mutableStateOf(emptyList<NovelBook>())
    private var clicked: NovelBook? = null

    private fun showLibrary() {
        rule.setContent {
            LibraryScreen(
                books = books,
                status = status,
                accent = null,
                onImport = {},
                onRetry = {},
                onBookClick = { clicked = it },
            )
        }
    }

    private fun statusFor(displayStatus: LightNovelTransferDisplayStatus, percent: Int? = null) =
        NovelImportStatus(displayStatus = displayStatus, progressPercent = percent)

    private fun statusTextNode(current: NovelImportStatus) =
        rule.onNode(hasText(current.displayReasonText(context)))

    @Test
    fun statusTextHasNoLiveRegionWhileImportingAndPoliteOtherwise() {
        showLibrary()
        val visible = listOf(PREPARING, IMPORTING, VERIFYING, STALLED, FAILED, PAUSED_LOW_STORAGE)
        visible.forEach { displayStatus ->
            status = statusFor(displayStatus, percent = 40)
            rule.waitForIdle()
            val node = statusTextNode(status)
            if (displayStatus == IMPORTING) {
                node.assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.LiveRegion))
            } else {
                node.assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
            }
        }
    }

    @Test
    fun statusTextIsHiddenWhenCompleted() {
        status = statusFor(COMPLETED, percent = 100)
        showLibrary()

        rule.onNode(hasText(status.displayReasonText(context))).assertDoesNotExist()
    }

    @Test
    fun progressStateDescriptionReadsPercentWhenKnown() {
        status = statusFor(IMPORTING, percent = 40)
        showLibrary()

        rule.onNode(progressBar).assert(
            SemanticsMatcher.expectValue(
                SemanticsProperties.StateDescription,
                context.getString(R.string.import_progress_percent, 40),
            ),
        )
    }

    @Test
    fun progressStateDescriptionIsUnknownWhenPercentIsNull() {
        status = statusFor(IMPORTING, percent = null)
        showLibrary()

        rule.onNode(progressBar).assert(
            SemanticsMatcher.expectValue(
                SemanticsProperties.StateDescription,
                context.getString(R.string.import_progress_unknown),
            ),
        )
    }

    @Test
    fun progressStateDescriptionIsUnknownWhenStalled() {
        status = statusFor(STALLED, percent = 40)
        showLibrary()

        rule.onNode(progressBar).assert(
            SemanticsMatcher.expectValue(
                SemanticsProperties.StateDescription,
                context.getString(R.string.import_progress_unknown),
            ),
        )
    }

    @Test
    fun progressShowsOnlyWhilePreparingImportingStalledOrVerifying() {
        showLibrary()
        listOf(PREPARING, IMPORTING, STALLED, VERIFYING).forEach {
            status = statusFor(it, percent = 10)
            rule.waitForIdle()
            rule.onAllNodes(progressBar).assertCountEquals(1)
        }
        listOf(COMPLETED, FAILED, PAUSED_LOW_STORAGE).forEach {
            status = statusFor(it, percent = 10)
            rule.waitForIdle()
            rule.onAllNodes(progressBar).assertCountEquals(0)
        }
    }

    @Test
    fun importButtonIsDisabledOnlyWhileTheStatusShowsARunningImport() {
        showLibrary()
        val importButton = context.getString(R.string.import_epub)
        LightNovelTransferDisplayStatus.entries.forEach { displayStatus ->
            status = statusFor(displayStatus, percent = 10)
            rule.waitForIdle()
            if (displayStatus in listOf(PREPARING, IMPORTING, STALLED, VERIFYING)) {
                rule.onNodeWithText(importButton).assertIsNotEnabled()
            } else {
                rule.onNodeWithText(importButton).assertIsEnabled()
            }
        }
    }

    @Test
    fun retryShowsOnlyForFailedAndPausedLowStorage() {
        showLibrary()
        val retry = context.getString(R.string.retry_import_epub)
        LightNovelTransferDisplayStatus.entries.forEach { displayStatus ->
            status = statusFor(displayStatus, percent = 10)
            rule.waitForIdle()
            if (displayStatus == FAILED || displayStatus == PAUSED_LOW_STORAGE) {
                rule.onNodeWithText(retry).assertIsEnabled()
            } else {
                rule.onNodeWithText(retry).assertDoesNotExist()
            }
        }
    }

    @Test
    fun emptyStateShowsWhenThereAreNoBooks() {
        showLibrary()

        rule.onNodeWithText(context.getString(R.string.no_books)).assertExists()
    }

    @Test
    fun emptyStateIsHiddenWhenBooksExist() {
        books = listOf(NovelBook(id = "a", title = "Alpha", epubFileName = "a.epub"))
        showLibrary()

        rule.onNodeWithText(context.getString(R.string.no_books)).assertDoesNotExist()
    }

    @Test
    fun tappingBookReportsThatBook() {
        val alpha = NovelBook(id = "a", title = "Alpha", epubFileName = "a.epub")
        val beta = NovelBook(id = "b", title = "Beta", epubFileName = "b.epub")
        books = listOf(alpha, beta)
        showLibrary()

        rule.onNodeWithText("Beta").performClick()

        assertEquals(beta, clicked)
    }
}
