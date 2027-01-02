package eu.kanade.tachiyomi.ui.browse.filter

import eu.kanade.tachiyomi.ui.browse.filter.SourceFilterValue.CheckBox
import eu.kanade.tachiyomi.ui.browse.filter.SourceFilterValue.Group
import eu.kanade.tachiyomi.ui.browse.filter.SourceFilterValue.Header
import eu.kanade.tachiyomi.ui.browse.filter.SourceFilterValue.Select
import eu.kanade.tachiyomi.ui.browse.filter.SourceFilterValue.Separator
import eu.kanade.tachiyomi.ui.browse.filter.SourceFilterValue.Sort
import eu.kanade.tachiyomi.ui.browse.filter.SourceFilterValue.Text
import eu.kanade.tachiyomi.ui.browse.filter.SourceFilterValue.TriState
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.TriState as TriStateValue

class SourceFilterValuesTest {
    @Test
    fun `tri-state cycles include exclude off`() {
        var values = listOf<SourceFilterValue>(TriState("Action", TriStateValue.DISABLED))
        values = values.edited(listOf(0), SourceFilterEdit.CycleTriState)
        assertEquals(TriStateValue.ENABLED_IS, (values[0] as TriState).state)
        values = values.edited(listOf(0), SourceFilterEdit.CycleTriState)
        assertEquals(TriStateValue.ENABLED_NOT, (values[0] as TriState).state)
        values = values.edited(listOf(0), SourceFilterEdit.CycleTriState)
        assertEquals(TriStateValue.DISABLED, (values[0] as TriState).state)
    }

    @Test
    fun `first tap on a sort without a selection selects it descending`() {
        val defaults = listOf(Sort("Order", listOf("A", "B"), null))
        val draft = SourceFilterDraft(defaults, defaults).edited(listOf(0), SourceFilterEdit.TapSort(1))
        assertEquals(SourceSortSelection(1, false), (draft.values[0] as Sort).selection)
        assertEquals(1, draft.count)
    }

    @Test
    fun `tap on the chosen sort reverses and another sort keeps the order`() {
        val defaults = listOf(Sort("Order", listOf("A", "B"), SourceSortSelection(0, false)))
        var draft = SourceFilterDraft(defaults, defaults)
        draft = draft.edited(listOf(0), SourceFilterEdit.TapSort(0))
        assertEquals(SourceSortSelection(0, true), (draft.values[0] as Sort).selection)
        draft = draft.edited(listOf(0), SourceFilterEdit.TapSort(1))
        assertEquals(SourceSortSelection(1, true), (draft.values[0] as Sort).selection)
    }

    @Test
    fun `unchanged default sort counts zero`() {
        val defaults = listOf(Sort("Order", listOf("Popular", "Latest"), SourceSortSelection(0, false)))
        assertEquals(0, defaults.changedCount(defaults))
    }

    @Test
    fun `each changed row in a group counts`() {
        val group = Group(
            "Group",
            listOf(
                CheckBox("One", false),
                CheckBox("Two", false),
                CheckBox("Three", false),
            ),
        )
        var values: List<SourceFilterValue> = listOf(group)
        values = values.edited(listOf(0, 0), SourceFilterEdit.ToggleCheckBox)
        values = values.edited(listOf(0, 2), SourceFilterEdit.ToggleCheckBox)
        assertEquals(2, values.changedCount(listOf(group)))
        val defaultGroup = group as Group
        assertEquals(2, (values[0] as Group).onCount(defaultGroup))
    }

    @Test
    fun `two levels deep counts the same`() {
        val inner = Group("Inner", listOf(CheckBox("One", false), CheckBox("Two", false)))
        val outer = Group("Outer", listOf(inner))
        val defaults = listOf(outer)
        var values = defaults.edited(listOf(0, 0, 0), SourceFilterEdit.ToggleCheckBox)
        values = values.edited(listOf(0, 0, 1), SourceFilterEdit.ToggleCheckBox)
        assertEquals(2, values.changedCount(defaults))
        assertEquals(2, (values[0] as Group).onCount(outer))
    }

    @Test
    fun `onCount counts boxes that are on by default`() {
        val group = Group("Group", listOf(CheckBox("One", true), CheckBox("Two", true)))
        val defaults = listOf(group)
        var values = defaults.edited(listOf(0, 0), SourceFilterEdit.ToggleCheckBox)
        values = values.edited(listOf(0, 1), SourceFilterEdit.ToggleCheckBox)
        assertEquals(0, (values[0] as Group).onCount(group))
        assertEquals(2, values.changedCount(defaults))
    }

    @Test
    fun `headings and separators never count`() {
        val defaults = listOf(Header("Title"), Separator("Line"))
        assertEquals(0, defaults.changedCount(defaults))
    }

    @Test
    fun `an edit with a bad path kind or index changes nothing`() {
        val defaults = listOf(CheckBox("Box", false), Select("Choice", listOf("A", "B"), 0))
        assertEquals(defaults, defaults.edited(listOf(4), SourceFilterEdit.ToggleCheckBox))
        assertEquals(defaults, defaults.edited(listOf(1), SourceFilterEdit.ToggleCheckBox))
        assertEquals(defaults, defaults.edited(listOf(1), SourceFilterEdit.Choose(9)))
    }

    @Test
    fun `shape differs for name kind order and option order`() {
        val base = listOf(Select("Choice", listOf("A", "B"), 0))
        assertFalse(base.hasSameShape(listOf(Select("Other", listOf("A", "B"), 0))))
        assertFalse(base.hasSameShape(listOf(Text("Choice", "A"))))
        assertFalse(
            listOf(CheckBox("One", false), CheckBox("Two", false)).hasSameShape(
                listOf(CheckBox("Two", false), CheckBox("One", false)),
            ),
        )
        assertFalse(base.hasSameShape(listOf(Select("Choice", listOf("B", "A"), 0))))
        assertFalse(
            listOf(Group("Group", listOf(CheckBox("One", false)))).hasSameShape(
                listOf(Group("Group", listOf(Text("One", "")))),
            ),
        )
    }

    @Test
    fun `shape is the same when only values differ`() {
        val defaults = listOf(Select("Choice", listOf("A", "B"), 0), CheckBox("Box", false))
        val changed = listOf(Select("Choice", listOf("A", "B"), 1), CheckBox("Box", true))
        assertTrue(defaults.hasSameShape(changed))
    }

    @Test
    fun `reloaded keeps the first defaults for the same shape`() {
        val defaults = listOf(CheckBox("Box", false))
        val draft = SourceFilterDraft(defaults, defaults).edited(listOf(0), SourceFilterEdit.ToggleCheckBox)
        val reloaded = draft.reloaded(listOf(CheckBox("Box", true)))
        assertEquals(defaults, reloaded.values)
        assertEquals(defaults, reloaded.defaults)
    }

    @Test
    fun `edited and reset clear the change message`() {
        val defaults = listOf(CheckBox("Box", false))
        val changed = SourceFilterDraft(defaults, defaults, filtersChanged = true)
        assertFalse(changed.edited(listOf(0), SourceFilterEdit.ToggleCheckBox).filtersChanged)
        assertFalse(changed.reset().filtersChanged)
        assertEquals(defaults, changed.reset().values)
    }

    @Test
    fun `headings with different names have a different shape`() {
        assertFalse(listOf(Header("One")).hasSameShape(listOf(Header("Two"))))
    }

    @Test
    fun `reloaded takes a new tree`() {
        val defaults = listOf(CheckBox("Box", false))
        val draft = SourceFilterDraft(defaults, defaults)
        val fresh = listOf(Text("Text", ""))
        val reloaded = draft.reloaded(fresh)
        assertEquals(fresh, reloaded.values)
        assertEquals(fresh, reloaded.defaults)
    }
}
