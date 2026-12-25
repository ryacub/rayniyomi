package eu.kanade.tachiyomi.ui.download

import android.app.Application
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.test.core.app.ApplicationProvider
import eu.kanade.domain.ui.model.AppTheme
import eu.kanade.presentation.ThemeCase
import eu.kanade.presentation.ThemeCaseHost
import eu.kanade.presentation.theme.accentTextOn
import eu.kanade.tachiyomi.data.download.model.DownloadDisplayStatus
import eu.kanade.tachiyomi.data.download.model.DownloadRecovery
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.i18n.MR

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [34], qualifiers = "w390dp-h1200dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DownloadQueueRowTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context: Application = ApplicationProvider.getApplicationContext()
    private var rows by mutableStateOf(emptyList<Entry>())
    private var isRunning by mutableStateOf(false)
    private lateinit var colors: ColorScheme

    private val quiet: Color get() = colors.onSurfaceVariant
    private val cardText: Color get() = colors.contentColorFor(colors.surfaceContainer)

    private fun start(newUi: Boolean = true, fontScale: Float = 1f) {
        composeRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
                // The default theme gives card text the quiet color already, so it cannot show a color change.
                ThemeCaseHost(ThemeCase(AppTheme.CLOUDFLARE, isDark = false), onColors = { colors = it }) {
                    DownloadQueueScreen(
                        contentPadding = PaddingValues(),
                        screenModel = NoActions,
                        downloadList = listOf(Group(rows)),
                        nestedScrollConnection = object : NestedScrollConnection {},
                        newUi = newUi,
                        isDownloaderRunning = isRunning,
                    )
                }
            }
        }
    }

    private fun show(vararg entries: Entry, running: Boolean) {
        composeRule.runOnIdle {
            rows = entries.toList()
            isRunning = running
        }
        composeRule.waitForIdle()
    }

    private fun barCount() = composeRule
        .onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo), useUnmergedTree = true)
        .fetchSemanticsNodes()
        .size

    private fun bounds(text: String): Rect =
        composeRule.onNodeWithText(text, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot

    private fun textLayout(text: String): TextLayoutResult {
        val results = mutableListOf<TextLayoutResult>()
        composeRule.onNodeWithText(text, useUnmergedTree = true)
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(results) }
        return results.single()
    }

    private fun textColor(text: String): Color = textLayout(text).layoutInput.style.color

    private val activeStatuses = setOf(
        DownloadDisplayStatus.PREPARING,
        DownloadDisplayStatus.CONNECTING,
        DownloadDisplayStatus.DOWNLOADING,
        DownloadDisplayStatus.STALLED,
        DownloadDisplayStatus.RETRYING,
        DownloadDisplayStatus.VERIFYING,
    )

    @Test
    fun `only failed and running items show a bar at 0 percent`() {
        start()
        DownloadDisplayStatus.entries.forEach { status ->
            listOf(false, true).forEach { running ->
                show(Entry("Episode 1", status, 0f), running = running)
                val expected = if (status == DownloadDisplayStatus.FAILED ||
                    (running && status in activeStatuses)
                ) {
                    1
                } else {
                    0
                }
                assertEquals("status $status running $running", expected, barCount())
            }
        }
    }

    @Test
    fun `an item that has not started has quiet text`() {
        start()
        show(Entry("Episode 1", DownloadDisplayStatus.WAITING_FOR_SLOT, 0f), running = true)

        assertEquals(quiet, textColor("Episode 1"))
        assertEquals(quiet, textColor("0%"))
    }

    @Test
    fun `a running item has a readable accent percentage and an unchanged name`() {
        start()
        show(Entry("Episode 1", DownloadDisplayStatus.DOWNLOADING, 0.45f), running = true)

        assertEquals(colors.accentTextOn(colors.surfaceContainer, 1f), textColor("45%"))
        assertNotEquals(colors.primary, textColor("45%"))
        assertEquals(cardText, textColor("Episode 1"))
        assertNotEquals(quiet, textColor("Episode 1"))
    }

    @Test
    fun `a started item that does not run has a bar and quiet text`() {
        start()
        val cases = listOf(
            DownloadDisplayStatus.PAUSED_BY_USER to true,
            DownloadDisplayStatus.PAUSED_BY_USER to false,
            DownloadDisplayStatus.DOWNLOADING to false,
            DownloadDisplayStatus.WAITING_FOR_WIFI to true,
        )
        cases.forEach { (status, running) ->
            show(Entry("Episode 1", status, 0.68f), running = running)
            assertEquals("status $status running $running", 1, barCount())
            assertEquals(quiet, textColor("Episode 1"))
            assertEquals(quiet, textColor("68%"))
        }
    }

    @Test
    fun `a failed item keeps its text colors`() {
        start()
        show(Entry("Episode 1", DownloadDisplayStatus.FAILED, 0.3f), running = true)
        assertEquals(cardText, textColor("Episode 1"))
        assertEquals(cardText, textColor("30%"))

        show(Entry("Episode 1", DownloadDisplayStatus.FAILED, 0f), running = true)
        assertEquals(cardText, textColor("Episode 1"))
        assertEquals(cardText, textColor("0%"))
    }

    @Test
    fun `the message is on the percentage line`() {
        start()
        show(Entry("Episode 1", DownloadDisplayStatus.FAILED, 0.3f), running = true)

        val message = bounds(context.stringResource(MR.strings.download_recovery_check))
        val percentage = bounds("30%")
        assertEquals("message top", percentage.top, message.top, 0f)
        assertTrue("message after percentage", message.left > percentage.right)
    }

    @Test
    fun `rows with a one-line name have the same height in every state`() {
        start()
        show(
            Entry("Episode 1", DownloadDisplayStatus.DOWNLOADING, 0.45f),
            Entry("Episode 2", DownloadDisplayStatus.WAITING_FOR_SLOT, 0f),
            Entry("Episode 3", DownloadDisplayStatus.PAUSED_BY_USER, 0.68f),
            Entry("Episode 4", DownloadDisplayStatus.WAITING_FOR_WIFI, 0f),
            Entry("Episode 5", DownloadDisplayStatus.WAITING_FOR_NETWORK, 0f),
            Entry("Episode 6", DownloadDisplayStatus.FAILED, 0.3f),
            Entry("Episode 7", DownloadDisplayStatus.WAITING_FOR_SLOT, 0f),
            running = true,
        )

        val tops = (1..7).map { bounds("Episode $it").top }
        val pitches = tops.zipWithNext { top, next -> next - top }
        assertEquals("$pitches", 1, pitches.distinct().size)
    }

    @Test
    fun `long messages wrap at 200 percent text and are not cut off`() {
        start(fontScale = 2f)
        show(
            Entry("Episode 1", DownloadDisplayStatus.FAILED, 0.3f, DownloadRecovery.RESTART),
            Entry("Episode 2", DownloadDisplayStatus.WAITING_FOR_NETWORK, 0f),
            running = true,
        )

        val restart = context.stringResource(MR.strings.download_recovery_restart)
        listOf(
            "Episode 1",
            "Episode 2",
            "30%",
            "0%",
            restart,
            context.stringResource(MR.strings.download_notifier_no_network),
        ).forEach { text ->
            val layout = textLayout(text)
            assertFalse("$text height", layout.didOverflowHeight)
            repeat(layout.lineCount) { line ->
                assertFalse("$text line $line", layout.isLineEllipsized(line))
                assertTrue("$text line $line", layout.multiParagraph.getLineWidth(line) <= layout.size.width + 1f)
            }
        }
        assertTrue("restart wraps", textLayout(restart).lineCount > 1)
        assertTrue("restart inside its row", bounds(restart).bottom <= bounds("Episode 2").top)
    }

    @Test
    fun `the old look keeps the bar, the text colors and the message line`() {
        start(newUi = false)
        show(Entry("Episode 1", DownloadDisplayStatus.WAITING_FOR_NETWORK, 0f), running = false)

        assertEquals(1, barCount())
        assertNotEquals(quiet, textColor("Episode 1"))
        assertNotEquals(quiet, textColor("0%"))
        val message = bounds(context.stringResource(MR.strings.download_notifier_no_network))
        assertTrue("message below percentage", message.top >= bounds("0%").bottom)
    }

    private data class Entry(
        override val name: String,
        private val status: DownloadDisplayStatus,
        override val progress: Float,
        private val recoveryHint: DownloadRecovery? = null,
    ) : DownloadQueueEntry {
        override val downloadId = name.hashCode().toLong()
        override val entryId = 1L
        override val key = name
        override val recovery = MutableStateFlow(recoveryHint)
        override val displayStatus = MutableStateFlow(status)
        override val canRetryBlocked = false
    }

    private data class Group(override val downloads: List<Entry>) : DownloadQueueGroup<Entry> {
        override val sourceId = 1L
        override val sourceName = "Source"
        override val isExpanded = true
    }

    private object NoActions : DownloadQueueActions<Entry> {
        override fun reorder(downloadIds: List<Long>) = Unit
        override fun collapseAll() = Unit
        override fun expandHeader(sourceId: Long) = Unit
        override fun snapshotCollapsedSources() = emptySet<Long>()
        override fun restoreCollapsedSources(sourceIds: Set<Long>) = Unit
        override fun toggleExpanded(sourceId: Long) = Unit
        override fun moveToTop(item: Entry) = Unit
        override fun moveToBottom(item: Entry) = Unit
        override fun moveToTopSeries(entryId: Long) = Unit
        override fun moveToBottomSeries(entryId: Long) = Unit
        override fun retryDownload(item: Entry) = Unit
        override fun cancelDownload(item: Entry) = Unit
        override fun cancelSeries(entryId: Long) = Unit
    }
}
