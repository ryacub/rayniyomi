package eu.kanade.tachiyomi.ui.download

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertAll
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.isNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import eu.kanade.presentation.browse.BrowseSectionHeader
import eu.kanade.tachiyomi.data.download.model.DownloadDisplayStatus
import eu.kanade.tachiyomi.data.download.model.DownloadRecovery
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR

@RunWith(AndroidJUnit4::class)
class DownloadQueueScreenAndroidTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val activeStatuses = setOf(
        DownloadDisplayStatus.PREPARING,
        DownloadDisplayStatus.CONNECTING,
        DownloadDisplayStatus.DOWNLOADING,
        DownloadDisplayStatus.STALLED,
        DownloadDisplayStatus.RETRYING,
        DownloadDisplayStatus.VERIFYING,
    )

    @Test
    fun draggingCollapsedHeaderMovesItsWholeSourceGroup() {
        val groups = mutableStateOf(
            listOf(
                Group(1, listOf(Entry(11), Entry(12))),
                Group(2, listOf(Entry(21))),
            ),
        )
        var reorderedIds: List<Long>? = null
        val actions = Actions(groups) { ids ->
            reorderedIds = ids
            groups.value = groups.value.sortedBy { group -> ids.indexOf(group.downloads.first().downloadId) }
        }
        val nestedScroll = object : NestedScrollConnection {}
        val dragLabel = InstrumentationRegistry.getInstrumentation().targetContext.stringResource(
            MR.strings.action_sort,
        )
        composeRule.setContent {
            MaterialTheme {
                DownloadQueueScreen(
                    contentPadding = PaddingValues(),
                    screenModel = actions,
                    downloadList = groups.value,
                    nestedScrollConnection = nestedScroll,
                )
            }
        }
        val handles = composeRule.onAllNodesWithContentDescription(dragLabel)
        val from = handles[0].fetchSemanticsNode().boundsInRoot.center
        val destination = handles[1].fetchSemanticsNode().boundsInRoot
        val to = Offset(destination.center.x, destination.bottom - 1f)
        composeRule.onRoot().performTouchInput { swipe(from, to, durationMillis = 400) }

        composeRule.runOnIdle {
            assertEquals("Drag must move the source and keep its download order", listOf(21L, 11L, 12L), reorderedIds)
            assertEquals(
                "Legacy drag must expand only the dragged source",
                listOf(1L),
                groups.value.filter { it.isExpanded }.map { it.sourceId },
            )
        }
    }

    @Test
    fun newUiDragTemporarilyCollapsesGroupsAndRestoresTheFirstHandleSnapshot() {
        val groups = mutableStateOf(
            listOf(
                Group(1, listOf(Entry(11)), isExpanded = true),
                Group(2, listOf(Entry(21)), isExpanded = false),
                Group(3, listOf(Entry(31)), isExpanded = true),
            ),
        )
        val actions = Actions(groups)
        val nestedScroll = object : NestedScrollConnection {}
        val context = InstrumentationRegistry.getInstrumentation().targetContext

        composeRule.setContent {
            MaterialTheme {
                DownloadQueueScreen(
                    contentPadding = PaddingValues(),
                    screenModel = actions,
                    downloadList = groups.value,
                    nestedScrollConnection = nestedScroll,
                    newUi = true,
                )
            }
        }

        val dragLabel = { source: Int -> context.stringResource(MR.strings.action_drag_to_reorder, "Source $source") }
        val collapseLabel = context.stringResource(MR.strings.action_collapse)
        val expandLabel = context.stringResource(MR.strings.action_expand)
        val firstHandleNode = composeRule.onNodeWithContentDescription(dragLabel(1))
        val thirdHandleNode = composeRule.onNodeWithContentDescription(dragLabel(3))
        val firstHandle = firstHandleNode.fetchSemanticsNode().boundsInRoot.center
        val thirdHandle = thirdHandleNode.fetchSemanticsNode().boundsInRoot.center
        firstHandleNode.assertExists()
        val staleChevronClick = requireNotNull(
            composeRule.onAllNodesWithContentDescription(collapseLabel)[0]
                .fetchSemanticsNode().config[SemanticsActions.OnClick].action,
        )

        composeRule.onRoot().performTouchInput {
            down(0, firstHandle)
            down(1, thirdHandle)
            moveTo(0, firstHandle + Offset(48f, 0f), delayMillis = 100)
            moveTo(1, thirdHandle + Offset(-48f, 0f), delayMillis = 100)
        }
        composeRule.waitForIdle()

        composeRule.runOnIdle {
            assertEquals(
                "Every group must collapse while a drag is active",
                emptyList<Long>(),
                groups.value.filter { it.isExpanded }.map { it.sourceId },
            )
        }
        composeRule.onAllNodesWithContentDescription(expandLabel)
            .assertAll(isNotEnabled())
        composeRule.runOnIdle {
            staleChevronClick()
            assertEquals(
                "A stale chevron callback must not expand a group during a drag",
                emptyList<Long>(),
                groups.value.filter { it.isExpanded }.map { it.sourceId },
            )
        }

        composeRule.onRoot().performTouchInput {
            up(1)
        }
        composeRule.waitForIdle()
        composeRule.runOnIdle {
            assertEquals(
                "A non-owner handle stop must keep all groups collapsed",
                emptyList<Long>(),
                groups.value.filter { it.isExpanded }.map { it.sourceId },
            )
        }
        composeRule.onAllNodesWithContentDescription(expandLabel)
            .assertAll(isNotEnabled())

        composeRule.onRoot().performTouchInput {
            up(0)
        }
        composeRule.waitForIdle()
        composeRule.runOnIdle {
            assertEquals(
                "The first drag handle must restore the mixed source-ID expansion snapshot",
                setOf(1L, 3L),
                groups.value.filter { it.isExpanded }.mapTo(mutableSetOf()) { it.sourceId },
            )
        }
        composeRule.onNode(
            SemanticsMatcher.keyNotDefined(SemanticsActions.OnClick)
                .and(
                    SemanticsMatcher.expectValue(
                        SemanticsProperties.ContentDescription,
                        listOf(dragLabel(1)),
                    ),
                ),
        ).assertExists()
    }

    @Test
    fun simultaneousHandleStartsKeepFirstOwnerAndIgnoreOtherStop() {
        val groups = mutableStateOf(
            listOf(
                Group(1, listOf(Entry(11)), isExpanded = true),
                Group(2, listOf(Entry(21)), isExpanded = false),
                Group(3, listOf(Entry(31)), isExpanded = true),
            ),
        )
        val actions = Actions(groups)
        val context = InstrumentationRegistry.getInstrumentation().targetContext

        composeRule.setContent {
            MaterialTheme {
                DownloadQueueScreen(
                    contentPadding = PaddingValues(),
                    screenModel = actions,
                    downloadList = groups.value,
                    nestedScrollConnection = object : NestedScrollConnection {},
                    newUi = true,
                )
            }
        }

        val dragLabel = { source: Int -> context.stringResource(MR.strings.action_drag_to_reorder, "Source $source") }
        val firstHandle = composeRule.onNodeWithContentDescription(dragLabel(1))
            .fetchSemanticsNode().boundsInRoot.center
        val thirdHandle = composeRule.onNodeWithContentDescription(dragLabel(3))
            .fetchSemanticsNode().boundsInRoot.center

        composeRule.mainClock.autoAdvance = false
        try {
            composeRule.onRoot().performTouchInput {
                down(0, firstHandle)
                down(1, thirdHandle)
                updatePointerTo(0, firstHandle + Offset(48f, 0f))
                updatePointerTo(1, thirdHandle + Offset(-48f, 0f))
                move()
            }
            composeRule.runOnIdle {
                assertEquals(
                    "Every group must collapse after the simultaneous drag starts",
                    emptyList<Long>(),
                    groups.value.filter { it.isExpanded }.map { it.sourceId },
                )
            }

            composeRule.onRoot().performTouchInput { up(1) }
            composeRule.runOnIdle {
                assertEquals(
                    "The non-owner stop must keep every group collapsed",
                    emptyList<Long>(),
                    groups.value.filter { it.isExpanded }.map { it.sourceId },
                )
            }

            composeRule.onRoot().performTouchInput { up(0) }
        } finally {
            composeRule.mainClock.autoAdvance = true
        }
        composeRule.waitForIdle()
        composeRule.runOnIdle {
            assertEquals(
                "The first handle must restore the mixed source-ID snapshot",
                setOf(1L, 3L),
                groups.value.filter { it.isExpanded }.mapTo(mutableSetOf()) { it.sourceId },
            )
        }
    }

    @Test
    fun sourceCountStaysVisibleBesideLongTitleAtLargeFontScale() {
        composeRule.setContent {
            MaterialTheme {
                val density = LocalDensity.current
                CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = 2f)) {
                    Box(Modifier.width(180.dp)) {
                        BrowseSectionHeader(
                            title = "AnimeKai (Unoriginal)",
                            count = 2,
                        )
                    }
                }
            }
        }

        val countNode = composeRule.onNodeWithText("2")
        countNode.assertExists()
        assertTrue(
            "The source count pill must keep a visible width",
            countNode.fetchSemanticsNode().boundsInRoot.width > 0f,
        )
    }

    @Test
    fun progressFillUsesStatusAndDownloaderStateColors() {
        val status = MutableStateFlow(DownloadDisplayStatus.WAITING_FOR_SLOT)
        val isRunning = mutableStateOf(false)
        var colors: ColorScheme? = null
        val group = Group(1, listOf(Entry(11, status, progress = 0.68f)), isExpanded = true)
        val progressBar = SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo)
        composeRule.setContent {
            MaterialTheme {
                colors = MaterialTheme.colorScheme
                DownloadQueueScreen(
                    contentPadding = PaddingValues(),
                    screenModel = Actions(),
                    downloadList = listOf(group),
                    nestedScrollConnection = object : NestedScrollConnection {},
                    newUi = true,
                    isDownloaderRunning = isRunning.value,
                )
            }
        }
        composeRule.waitForIdle()
        val scheme = requireNotNull(colors)

        DownloadDisplayStatus.entries.forEach { displayStatus ->
            listOf(false, true).forEach { downloaderRunning ->
                composeRule.runOnIdle {
                    status.value = displayStatus
                    isRunning.value = downloaderRunning
                }
                composeRule.waitForIdle()
                val actual = composeRule.onNode(progressBar, useUnmergedTree = true)
                    .captureToImage()
                    .toPixelMap()
                    .let { pixels -> pixels[pixels.width / 4, pixels.height / 2] }
                val expected = when {
                    displayStatus == DownloadDisplayStatus.FAILED -> scheme.error
                    downloaderRunning && displayStatus in activeStatuses -> scheme.primary
                    else -> scheme.onSurfaceVariant
                }
                assertEquals("$displayStatus while running=$downloaderRunning", expected, actual)
            }
        }
    }

    @Test
    fun emptyProgressBarShowsOnlyForFailedAndRunningItems() {
        val status = MutableStateFlow(DownloadDisplayStatus.WAITING_FOR_SLOT)
        val isRunning = mutableStateOf(false)
        val group = Group(1, listOf(Entry(11, status, progress = 0f)), isExpanded = true)
        val progressBar = SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo)
        composeRule.setContent {
            MaterialTheme {
                DownloadQueueScreen(
                    contentPadding = PaddingValues(),
                    screenModel = Actions(),
                    downloadList = listOf(group),
                    nestedScrollConnection = object : NestedScrollConnection {},
                    newUi = true,
                    isDownloaderRunning = isRunning.value,
                )
            }
        }
        composeRule.waitForIdle()

        DownloadDisplayStatus.entries.forEach { displayStatus ->
            listOf(false, true).forEach { downloaderRunning ->
                composeRule.runOnIdle {
                    status.value = displayStatus
                    isRunning.value = downloaderRunning
                }
                composeRule.waitForIdle()
                val expected = if (
                    displayStatus == DownloadDisplayStatus.FAILED ||
                    (downloaderRunning && displayStatus in activeStatuses)
                ) {
                    1
                } else {
                    0
                }
                val actual = composeRule.onAllNodes(progressBar, useUnmergedTree = true).fetchSemanticsNodes().size
                assertEquals("$displayStatus while running=$downloaderRunning", expected, actual)
            }
        }
    }

    @Test
    fun queueMediaChipsShowCountsOnlyForNonemptyQueues() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val animeCount = mutableIntStateOf(3)
        val mangaCount = mutableIntStateOf(0)
        composeRule.setContent {
            MaterialTheme {
                DownloadQueueMediaChips(
                    selected = 0,
                    animeCount = animeCount.intValue,
                    mangaCount = mangaCount.intValue,
                    onSelect = {},
                )
            }
        }

        val animeLabel = context.stringResource(AYMR.strings.label_anime)
        val mangaLabel = context.stringResource(AYMR.strings.label_manga)
        composeRule.onNodeWithText("$animeLabel (3)").assertExists()
        composeRule.onNodeWithText(mangaLabel).assertExists()

        composeRule.runOnIdle {
            animeCount.intValue = 0
            mangaCount.intValue = 4
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText(animeLabel).assertExists()
        composeRule.onNodeWithText("$mangaLabel (4)").assertExists()
    }

    private data class Group(
        override val sourceId: Long,
        override val downloads: List<Entry>,
        override val isExpanded: Boolean = false,
    ) : DownloadQueueGroup<Entry> {
        override val sourceName = "Source $sourceId"
    }

    private data class Entry(
        override val downloadId: Long,
        override val displayStatus: MutableStateFlow<DownloadDisplayStatus> =
            MutableStateFlow(DownloadDisplayStatus.WAITING_FOR_SLOT),
        override val progress: Float = 0.5f,
    ) : DownloadQueueEntry {
        override val entryId = downloadId
        override val key = downloadId.toString()
        override val name = "Download $downloadId"
        override val recovery = MutableStateFlow<DownloadRecovery?>(null)
        override val canRetryBlocked = false
    }

    private class Actions(
        private val groups: MutableState<List<Group>>? = null,
        private val onReorder: (List<Long>) -> Unit = {},
    ) : DownloadQueueActions<Entry> {
        override fun reorder(downloadIds: List<Long>) = onReorder(downloadIds)
        override fun collapseAll() {
            groups?.value = groups.value.map { group -> group.copy(isExpanded = false) }
        }
        override fun expandHeader(sourceId: Long) {
            groups?.value = groups.value.map { group -> group.copy(isExpanded = group.sourceId == sourceId) }
        }
        override fun snapshotCollapsedSources(): Set<Long> =
            groups?.value.orEmpty().filterNot { it.isExpanded }.mapTo(mutableSetOf()) { it.sourceId }
        override fun restoreCollapsedSources(sourceIds: Set<Long>) {
            groups?.value = groups.value.map { group -> group.copy(isExpanded = group.sourceId !in sourceIds) }
        }
        override fun toggleExpanded(sourceId: Long) {
            groups?.value = groups.value.map { group ->
                if (group.sourceId == sourceId) group.copy(isExpanded = !group.isExpanded) else group
            }
        }
        override fun moveToTop(item: Entry) = Unit
        override fun moveToBottom(item: Entry) = Unit
        override fun moveToTopSeries(entryId: Long) = Unit
        override fun moveToBottomSeries(entryId: Long) = Unit
        override fun retryDownload(item: Entry) = Unit
        override fun cancelDownload(item: Entry) = Unit
        override fun cancelSeries(entryId: Long) = Unit
    }
}
