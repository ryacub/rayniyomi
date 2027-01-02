package eu.kanade.tachiyomi.ui.browse.filter

import eu.kanade.tachiyomi.source.model.Filter
import eu.kanade.tachiyomi.source.model.FilterList
import tachiyomi.core.common.preference.TriState

internal fun FilterList.toSourceFilterValues(): List<SourceFilterValue> =
    filterIsInstance<Filter<*>>().map { it.toSourceFilterValue() }

private fun Filter<*>.toSourceFilterValue(): SourceFilterValue {
    val name = name
    return when (this) {
        is Filter.Header -> SourceFilterValue.Header(name)
        is Filter.Separator -> SourceFilterValue.Separator(name)
        is Filter.Select<*> -> SourceFilterValue.Select(
            name = name,
            options = values.map { it.toString() },
            selected = state,
        )
        is Filter.Text -> SourceFilterValue.Text(name, state)
        is Filter.CheckBox -> SourceFilterValue.CheckBox(name, state)
        is Filter.TriState -> SourceFilterValue.TriState(name, state.toTriState())
        is Filter.Group<*> -> SourceFilterValue.Group(
            name = name,
            children = state.filterIsInstance<Filter<*>>().map { it.toSourceFilterValue() },
        )
        is Filter.Sort -> SourceFilterValue.Sort(
            name = name,
            options = values.toList(),
            selection = state?.let { SourceSortSelection(it.index, it.ascending) },
        )
    }
}

private fun Int.toTriState(): TriState = when (this) {
    Filter.TriState.STATE_INCLUDE -> TriState.ENABLED_IS
    Filter.TriState.STATE_EXCLUDE -> TriState.ENABLED_NOT
    else -> TriState.DISABLED
}

internal fun FilterList.writeSourceFilterValues(values: List<SourceFilterValue>) {
    val filters = filterIsInstance<Filter<*>>()
    filters.zip(values).forEach { (filter, value) -> filter.writeSourceFilterValue(value) }
}

private fun Filter<*>.writeSourceFilterValue(value: SourceFilterValue) {
    when {
        this is Filter.Select<*> && value is SourceFilterValue.Select -> state = value.selected
        this is Filter.Text && value is SourceFilterValue.Text -> state = value.text
        this is Filter.CheckBox && value is SourceFilterValue.CheckBox -> state = value.checked
        this is Filter.TriState && value is SourceFilterValue.TriState -> state = value.state.toSourceNumber()
        this is Filter.Sort && value is SourceFilterValue.Sort ->
            state = value.selection?.let { Filter.Sort.Selection(it.index, it.ascending) }
        this is Filter.Group<*> && value is SourceFilterValue.Group -> {
            val children = state.filterIsInstance<Filter<*>>()
            children.zip(value.children).forEach { (child, childValue) ->
                child.writeSourceFilterValue(childValue)
            }
        }
    }
}

private fun TriState.toSourceNumber(): Int = when (this) {
    TriState.DISABLED -> Filter.TriState.STATE_IGNORE
    TriState.ENABLED_IS -> Filter.TriState.STATE_INCLUDE
    TriState.ENABLED_NOT -> Filter.TriState.STATE_EXCLUDE
}
