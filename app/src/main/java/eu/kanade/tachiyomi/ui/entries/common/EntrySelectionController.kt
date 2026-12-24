package eu.kanade.tachiyomi.ui.entries.common

internal interface SelectableEntryItem {
    val id: Long
    val selected: Boolean
}

internal fun List<SelectableEntryItem>.selectedIds(): Set<Long> =
    filter { it.selected }.mapTo(HashSet()) { it.id }

internal class EntrySelectionController(
    private val selectedIds: MutableSet<Long>,
) {
    /** Undoes an earlier try of a state update that runs again. */
    fun restart(items: List<SelectableEntryItem>) {
        selectedIds.clear()
        selectedIds.addAll(items.selectedIds())
    }

    fun <T : SelectableEntryItem> toggleSelection(
        visibleItems: List<T>,
        allItems: List<T>,
        itemId: Long,
        selected: Boolean,
        userSelected: Boolean,
        fromLongPress: Boolean,
        updateSelection: (T, Boolean) -> T,
    ): List<T> {
        val selectedIndex = visibleItems.indexOfFirst { it.id == itemId }
        if (selectedIndex < 0) return allItems

        val allIndexById = allItems.indices.associateBy { allItems[it].id }
        val selectedCanonicalIndex = allIndexById[itemId] ?: return allItems
        val newItems = allItems.toMutableList()

        val selectedItem = newItems[selectedCanonicalIndex]
        if ((selectedItem.selected && selected) || (!selectedItem.selected && !selected)) return allItems

        val firstSelected = visibleItems.indexOfFirst { it.id in selectedIds }
        val lastSelected = visibleItems.indexOfLast { it.id in selectedIds }
        newItems[selectedCanonicalIndex] = updateSelection(selectedItem, selected)
        addOrRemoveSelection(itemId, selected)

        if (selected && userSelected && fromLongPress && firstSelected != -1) {
            val range = when {
                selectedIndex < firstSelected -> selectedIndex + 1..<firstSelected
                selectedIndex > lastSelected -> lastSelected + 1..<selectedIndex
                else -> IntRange.EMPTY
            }

            range.forEach { index ->
                val inbetweenId = visibleItems[index].id
                val inbetweenCanonicalIndex = allIndexById[inbetweenId] ?: return@forEach
                val inbetweenItem = newItems[inbetweenCanonicalIndex]
                if (!inbetweenItem.selected) {
                    addOrRemoveSelection(inbetweenItem.id, true)
                    newItems[inbetweenCanonicalIndex] = updateSelection(inbetweenItem, true)
                }
            }
        }

        return newItems
    }

    fun <T : SelectableEntryItem> toggleAllSelection(
        items: List<T>,
        selected: Boolean,
        updateSelection: (T, Boolean) -> T,
    ): List<T> = items.map {
        addOrRemoveSelection(it.id, selected)
        updateSelection(it, selected)
    }

    fun <T : SelectableEntryItem> invertSelection(
        items: List<T>,
        updateSelection: (T, Boolean) -> T,
    ): List<T> = items.map {
        val newSelected = !it.selected
        addOrRemoveSelection(it.id, newSelected)
        updateSelection(it, newSelected)
    }

    private fun addOrRemoveSelection(id: Long, selected: Boolean) {
        if (selected) {
            selectedIds.add(id)
        } else {
            selectedIds.remove(id)
        }
    }
}
