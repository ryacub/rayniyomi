package eu.kanade.tachiyomi.ui.entries.common

import eu.kanade.tachiyomi.data.track.AnimeTracker
import eu.kanade.tachiyomi.data.track.Tracker
import io.mockk.mockk
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import okhttp3.OkHttpClient
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class EntryCommonHelpersTest {

    @Test
    fun `selection controller applies range selection on long press`() {
        val selectedIds = mutableSetOf<Long>()
        val controller = EntrySelectionController(selectedIds)
        val items = (1L..5L).map { TestSelectableItem(id = it, selected = false) }

        val firstSelected = controller.toggleSelection(
            visibleItems = items,
            allItems = items,
            itemId = 1L,
            selected = true,
            userSelected = true,
            fromLongPress = true,
            updateSelection = { item, selected -> item.copy(selected = selected) },
        )

        val rangeSelected = controller.toggleSelection(
            visibleItems = firstSelected,
            allItems = firstSelected,
            itemId = 4L,
            selected = true,
            userSelected = true,
            fromLongPress = true,
            updateSelection = { item, selected -> item.copy(selected = selected) },
        )

        assertTrue(rangeSelected.first { it.id == 1L }.selected)
        assertTrue(rangeSelected.first { it.id == 2L }.selected)
        assertTrue(rangeSelected.first { it.id == 3L }.selected)
        assertTrue(rangeSelected.first { it.id == 4L }.selected)
        assertFalse(rangeSelected.first { it.id == 5L }.selected)
        assertEquals(setOf(1L, 2L, 3L, 4L), selectedIds)
    }

    @Test
    fun `selection controller mutates canonical list when visible list is filtered`() {
        val selectedIds = mutableSetOf<Long>()
        val controller = EntrySelectionController(selectedIds)
        val canonical = listOf(
            TestSelectableItem(id = 1L, selected = false),
            TestSelectableItem(id = 2L, selected = false),
            TestSelectableItem(id = 3L, selected = false),
            TestSelectableItem(id = 4L, selected = false),
            TestSelectableItem(id = 5L, selected = false),
        )
        val visible = listOf(canonical[0], canonical[2], canonical[4]) // ids 1,3,5

        val updated = controller.toggleSelection(
            visibleItems = visible,
            allItems = canonical,
            itemId = 3L,
            selected = true,
            userSelected = true,
            fromLongPress = false,
            updateSelection = { item, selected -> item.copy(selected = selected) },
        )

        assertFalse(updated.first { it.id == 2L }.selected)
        assertTrue(updated.first { it.id == 3L }.selected)
        assertEquals(setOf(3L), selectedIds)
    }

    @Test
    fun `selection controller applies filtered range selection to canonical list`() {
        val selectedIds = mutableSetOf<Long>()
        val controller = EntrySelectionController(selectedIds)
        val canonical = (1L..7L).map { TestSelectableItem(id = it, selected = false) }
        val visible = listOf(canonical[0], canonical[2], canonical[4], canonical[6]) // ids 1,3,5,7

        val firstSelected = controller.toggleSelection(
            visibleItems = visible,
            allItems = canonical,
            itemId = 1L,
            selected = true,
            userSelected = true,
            fromLongPress = true,
            updateSelection = { item, selected -> item.copy(selected = selected) },
        )
        val visibleAfterFirst = firstSelected.filter { it.id in setOf(1L, 3L, 5L, 7L) }

        val rangeSelected = controller.toggleSelection(
            visibleItems = visibleAfterFirst,
            allItems = firstSelected,
            itemId = 7L,
            selected = true,
            userSelected = true,
            fromLongPress = true,
            updateSelection = { item, selected -> item.copy(selected = selected) },
        )

        assertEquals(setOf(1L, 3L, 5L, 7L), selectedIds)
        assertFalse(rangeSelected.first { it.id == 2L }.selected)
        assertTrue(rangeSelected.first { it.id == 3L }.selected)
        assertFalse(rangeSelected.first { it.id == 4L }.selected)
        assertTrue(rangeSelected.first { it.id == 5L }.selected)
    }

    @Test
    fun `selection controller all and invert remain canonical under filtered view`() {
        val selectedIds = mutableSetOf<Long>()
        val controller = EntrySelectionController(selectedIds)
        val canonical = (1L..5L).map { TestSelectableItem(id = it, selected = false) }
        val visible = listOf(canonical[0], canonical[2], canonical[4])

        val selectedFromFiltered = controller.toggleSelection(
            visibleItems = visible,
            allItems = canonical,
            itemId = 3L,
            selected = true,
            userSelected = true,
            fromLongPress = false,
            updateSelection = { item, selected -> item.copy(selected = selected) },
        )
        assertEquals(setOf(3L), selectedIds)

        val allSelected = controller.toggleAllSelection(
            items = selectedFromFiltered,
            selected = true,
            updateSelection = { item, selected -> item.copy(selected = selected) },
        )
        assertEquals(setOf(1L, 2L, 3L, 4L, 5L), selectedIds)
        assertTrue(allSelected.all { it.selected })

        val inverted = controller.invertSelection(
            items = allSelected,
            updateSelection = { item, selected -> item.copy(selected = selected) },
        )
        assertTrue(selectedIds.isEmpty())
        assertTrue(inverted.none { it.selected })
    }

    @Test
    fun `a hidden selection does not start a long press range`() {
        val selectedIds = mutableSetOf(2L)
        val controller = EntrySelectionController(selectedIds)
        val canonical = (1L..5L).map { TestSelectableItem(id = it, selected = it == 2L) }

        controller.longPress(canonical, visibleIds = setOf(1L, 3L, 5L), itemId = 3L)

        assertEquals(setOf(2L, 3L), selectedIds)
    }

    @Test
    fun `a long press starts again after the last visible row is deselected`() {
        val selectedIds = mutableSetOf(2L)
        val controller = EntrySelectionController(selectedIds)
        val visibleIds = setOf(1L, 3L, 5L)
        val canonical = (1L..5L).map { TestSelectableItem(id = it, selected = it == 2L) }

        val selected = controller.longPress(canonical, visibleIds, itemId = 3L)
        val deselected = controller.longPress(selected, visibleIds, itemId = 3L, selected = false)
        controller.longPress(deselected, visibleIds, itemId = 5L)

        assertEquals(setOf(2L, 5L), selectedIds)
    }

    @Test
    fun `a long press range follows a list that changed`() {
        val selectedIds = mutableSetOf<Long>()
        val controller = EntrySelectionController(selectedIds)
        val rows = (1L..60L).map { TestSelectableItem(id = it, selected = false) }

        val selected = controller.longPress(rows, visibleIds = (1L..60L).toSet(), itemId = 50L)
        controller.longPress(selected, visibleIds = (41L..60L).toSet(), itemId = 55L)

        assertEquals((50L..55L).toSet(), selectedIds)
    }

    @Test
    fun `a long press between selected rows selects only that row`() {
        val selectedIds = mutableSetOf<Long>()
        val controller = EntrySelectionController(selectedIds)
        val visibleIds = (1L..5L).toSet()
        val rows = visibleIds.map { TestSelectableItem(id = it, selected = false) }

        val all = controller.toggleAllSelection(rows, selected = true) { item, selected ->
            item.copy(selected = selected)
        }
        val withoutTwo = controller.longPress(all, visibleIds, itemId = 2L, selected = false)
        val withoutFour = controller.longPress(withoutTwo, visibleIds, itemId = 4L, selected = false)
        controller.longPress(withoutFour, visibleIds, itemId = 4L)

        assertEquals(setOf(1L, 3L, 4L, 5L), selectedIds)
    }

    @Test
    fun `restart takes the ids from the list and the anchors from the caller`() {
        val ids = mutableSetOf(9L)
        val controller = EntrySelectionController(ids)
        val items = listOf(
            TestSelectableItem(id = 1L, selected = true),
            TestSelectableItem(id = 2L, selected = false),
        )

        controller.restart(2 to 4, items)

        assertEquals(setOf(1L), ids)
        assertEquals(2 to 4, controller.rangeAnchors)
    }

    @Test
    fun `gap separator inserts missing count for ascending list`() {
        val items = listOf(
            NumberedItem(1L, 1.0),
            NumberedItem(2L, 4.0),
        )

        val results = EntryListGapSeparator.withMissingCount(
            items = items,
            sortDescending = false,
            itemId = { it.id },
            itemNumber = { it.number },
            calculateGap = { higher, lower -> (higher.number - lower.number).toInt() - 1 },
            mapItem = { SeparatorResult.Item(it.id) },
            mapMissing = { id, count -> SeparatorResult.Missing(id, count) },
        )

        assertEquals(3, results.size)
        assertEquals(SeparatorResult.Item(1L), results[0])
        assertEquals(SeparatorResult.Missing("1-2", 2), results[1])
        assertEquals(SeparatorResult.Item(2L), results[2])
    }

    @Test
    fun `gap separator does not insert leading gap for descending list`() {
        val items = listOf(
            NumberedItem(2L, 4.0),
            NumberedItem(1L, 1.0),
        )

        val results = EntryListGapSeparator.withMissingCount(
            items = items,
            sortDescending = true,
            itemId = { it.id },
            itemNumber = { it.number },
            calculateGap = { higher, lower -> (higher.number - lower.number).toInt() - 1 },
            mapItem = { SeparatorResult.Item(it.id) },
            mapMissing = { id, count -> SeparatorResult.Missing(id, count) },
        )

        assertEquals(3, results.size)
        assertEquals(SeparatorResult.Item(2L), results[0])
        assertEquals(SeparatorResult.Missing("1-2", 2), results[1])
        assertEquals(SeparatorResult.Item(1L), results[2])
    }

    @Test
    fun `download state updater replaces only matching item`() {
        val items = listOf(
            DownloadItem(id = 1L, value = 10),
            DownloadItem(id = 2L, value = 20),
        )

        val updated = EntryDownloadStateUpdater.update(
            items = items,
            entryId = 2L,
            idSelector = { it.id },
            updateItem = { it.copy(value = 99) },
        )

        assertEquals(10, updated[0].value)
        assertEquals(99, updated[1].value)
    }

    @Test
    fun `tracking summary counts only supported trackers`() {
        val trackRows = listOf(TrackRow(1L), TrackRow(2L), TrackRow(3L))
        val loggedIn = listOf<Tracker>(
            TestTracker(id = 1L),
            TestTracker(id = 4L),
        )

        val summary = EntryTrackingSummaryObserver.summarize(
            tracks = trackRows,
            loggedInTrackers = loggedIn,
            trackId = { it.trackerId },
            isTrackerSupported = { it.id != 4L },
        )

        assertEquals(1, summary.trackingCount)
        assertTrue(summary.hasLoggedInTrackers)
    }

    private fun EntrySelectionController.longPress(
        items: List<TestSelectableItem>,
        visibleIds: Set<Long>,
        itemId: Long,
        selected: Boolean = true,
    ) = toggleSelection(
        visibleItems = items.filter { it.id in visibleIds },
        allItems = items,
        itemId = itemId,
        selected = selected,
        userSelected = true,
        fromLongPress = true,
        updateSelection = { item, isSelected -> item.copy(selected = isSelected) },
    )

    private data class TestSelectableItem(
        override val id: Long,
        override val selected: Boolean,
    ) : SelectableEntryItem

    private data class NumberedItem(
        val id: Long,
        val number: Double,
    )

    private sealed interface SeparatorResult {
        data class Item(val id: Long) : SeparatorResult
        data class Missing(val id: String, val count: Int) : SeparatorResult
    }

    private data class DownloadItem(
        val id: Long,
        val value: Int,
    )

    private data class TrackRow(
        val trackerId: Long,
    )

    private class TestTracker(
        override val id: Long,
    ) : Tracker {
        override val name: String = "test"
        override val client: OkHttpClient = mockk()
        override val supportsReadingDates: Boolean = false
        override val supportsPrivateTracking: Boolean = false
        override val isLoggedIn: Boolean = true
        override val isLoggedInFlow: Flow<Boolean> = flowOf(true)

        override fun getLogo(): Int = 0

        override fun getLogoColor(): Int = 0

        override fun getCompletionStatus(): Long = 0L

        override fun getScoreList(): ImmutableList<String> {
            throw UnsupportedOperationException("not needed")
        }

        override suspend fun login(username: String, password: String) {
            throw UnsupportedOperationException("not needed")
        }

        override fun logout() {
            // no-op for tests
        }

        override fun getUsername(): String = ""

        override fun getPassword(): String = ""

        override fun saveCredentials(username: String, password: String) {
            // no-op for tests
        }

        override val animeService: AnimeTracker
            get() = throw UnsupportedOperationException("not needed")
    }
}
