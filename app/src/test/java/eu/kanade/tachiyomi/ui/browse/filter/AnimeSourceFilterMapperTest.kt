package eu.kanade.tachiyomi.ui.browse.filter

import eu.kanade.tachiyomi.animesource.model.AnimeFilter
import eu.kanade.tachiyomi.animesource.model.AnimeFilterList
import eu.kanade.tachiyomi.ui.browse.filter.SourceFilterValue.CheckBox
import eu.kanade.tachiyomi.ui.browse.filter.SourceFilterValue.Group
import eu.kanade.tachiyomi.ui.browse.filter.SourceFilterValue.Header
import eu.kanade.tachiyomi.ui.browse.filter.SourceFilterValue.Select
import eu.kanade.tachiyomi.ui.browse.filter.SourceFilterValue.Separator
import eu.kanade.tachiyomi.ui.browse.filter.SourceFilterValue.Sort
import eu.kanade.tachiyomi.ui.browse.filter.SourceFilterValue.Text
import eu.kanade.tachiyomi.ui.browse.filter.SourceFilterValue.TriState
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.TriState as TriStateValue

class AnimeSourceFilterMapperTest {
    private class TestSelect(name: String, options: List<String>, state: Int = 0) :
        AnimeFilter.Select<String>(name, options.toTypedArray(), state)
    private class TestText(name: String, state: String = "") : AnimeFilter.Text(name, state)
    private class TestCheckBox(name: String, state: Boolean = false) : AnimeFilter.CheckBox(name, state)
    private class TestTriState(name: String, state: Int = 0) : AnimeFilter.TriState(name, state)
    private class TestGroup(name: String, state: List<AnimeFilter<*>>) : AnimeFilter.Group<AnimeFilter<*>>(name, state)
    private class TestSort(name: String, options: List<String>, state: AnimeFilter.Sort.Selection? = null) :
        AnimeFilter.Sort(name, options.toTypedArray(), state)

    private fun fresh(): AnimeFilterList = AnimeFilterList(
        listOf(
            AnimeFilter.Header("Head"),
            AnimeFilter.Separator("sep"),
            TestSelect("Choice", listOf("A", "B"), 0),
            TestText("Query", ""),
            TestCheckBox("Box", false),
            TestTriState("Action", 0),
            TestGroup(
                "Group",
                listOf(
                    TestSelect("Inner", listOf("X", "Y"), 0),
                    TestCheckBox("Inner box", false),
                    TestGroup("Inner group", listOf(TestCheckBox("Deep", false))),
                ),
            ),
            TestSort("Order", listOf("Popular", "Latest"), null),
        ),
    )

    @Test
    fun `every kind reads and writes back`() {
        val original = fresh()
        var values = original.toSourceFilterValues()
        values = values.edited(listOf(2), SourceFilterEdit.Choose(1))
        values = values.edited(listOf(3), SourceFilterEdit.Type("hello"))
        values = values.edited(listOf(4), SourceFilterEdit.ToggleCheckBox)
        values = values.edited(listOf(5), SourceFilterEdit.CycleTriState)
        values = values.edited(listOf(6, 0), SourceFilterEdit.Choose(1))
        values = values.edited(listOf(6, 1), SourceFilterEdit.ToggleCheckBox)
        values = values.edited(listOf(7), SourceFilterEdit.TapSort(1))

        val target = fresh()
        target.writeSourceFilterValues(values)
        assertEquals(values, target.toSourceFilterValues())
    }

    @Test
    fun `inner values of a nested group reach the source filter`() {
        val target = fresh()
        target.writeSourceFilterValues(
            target.toSourceFilterValues().edited(listOf(6, 2, 0), SourceFilterEdit.ToggleCheckBox),
        )
        val group = target[6] as TestGroup
        val inner = group.state[2] as TestGroup
        assertEquals(true, (inner.state[0] as TestCheckBox).state)
    }

    @Test
    fun `tri-state writes the source numbers`() {
        val target = fresh()
        val values = target.toSourceFilterValues().toMutableList()
        values[5] = TriState("Action", TriStateValue.ENABLED_IS)
        target.writeSourceFilterValues(values)
        assertEquals(1, (target[5] as TestTriState).state)
        values[5] = TriState("Action", TriStateValue.ENABLED_NOT)
        target.writeSourceFilterValues(values)
        assertEquals(2, (target[5] as TestTriState).state)
        values[5] = TriState("Action", TriStateValue.DISABLED)
        target.writeSourceFilterValues(values)
        assertEquals(0, (target[5] as TestTriState).state)
    }

    @Test
    fun `a null sort selection stays null`() {
        val target = fresh()
        target.writeSourceFilterValues(target.toSourceFilterValues())
        assertEquals(null, (target[7] as TestSort).state)
    }

    @Test
    fun `an index outside the options is written back unchanged`() {
        val target = fresh()
        val values = target.toSourceFilterValues().toMutableList()
        values[2] = Select("Choice", listOf("A", "B"), 9)
        target.writeSourceFilterValues(values)
        assertEquals(9, (target[2] as TestSelect).state)
        assertEquals(9, (target.toSourceFilterValues()[2] as Select).selected)
    }

    @Test
    fun `an unknown tri-state number reads as off`() {
        val list = AnimeFilterList(listOf(TestTriState("Action", 7)))
        assertEquals(TriStateValue.DISABLED, (list.toSourceFilterValues()[0] as TriState).state)
    }
}
