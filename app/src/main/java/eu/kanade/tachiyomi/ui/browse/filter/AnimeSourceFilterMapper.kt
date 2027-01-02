package eu.kanade.tachiyomi.ui.browse.filter

import eu.kanade.tachiyomi.animesource.model.AnimeFilter
import eu.kanade.tachiyomi.animesource.model.AnimeFilterList
import tachiyomi.core.common.preference.TriState

internal fun AnimeFilterList.toSourceFilterValues(): List<SourceFilterValue> =
    filterIsInstance<AnimeFilter<*>>().map { it.toSourceFilterValue() }

private fun AnimeFilter<*>.toSourceFilterValue(): SourceFilterValue {
    val name = name
    return when (this) {
        is AnimeFilter.Header -> SourceFilterValue.Header(name)
        is AnimeFilter.Separator -> SourceFilterValue.Separator(name)
        is AnimeFilter.Select<*> -> SourceFilterValue.Select(
            name = name,
            options = values.map { it.toString() },
            selected = state,
        )
        is AnimeFilter.Text -> SourceFilterValue.Text(name, state)
        is AnimeFilter.CheckBox -> SourceFilterValue.CheckBox(name, state)
        is AnimeFilter.TriState -> SourceFilterValue.TriState(name, state.toTriState())
        is AnimeFilter.Group<*> -> SourceFilterValue.Group(
            name = name,
            children = state.filterIsInstance<AnimeFilter<*>>().map { it.toSourceFilterValue() },
        )
        is AnimeFilter.Sort -> SourceFilterValue.Sort(
            name = name,
            options = values.toList(),
            selection = state?.let { SourceSortSelection(it.index, it.ascending) },
        )
    }
}

private fun Int.toTriState(): TriState = when (this) {
    AnimeFilter.TriState.STATE_INCLUDE -> TriState.ENABLED_IS
    AnimeFilter.TriState.STATE_EXCLUDE -> TriState.ENABLED_NOT
    else -> TriState.DISABLED
}

internal fun AnimeFilterList.writeSourceFilterValues(values: List<SourceFilterValue>) {
    val filters = filterIsInstance<AnimeFilter<*>>()
    filters.zip(values).forEach { (filter, value) -> filter.writeSourceFilterValue(value) }
}

private fun AnimeFilter<*>.writeSourceFilterValue(value: SourceFilterValue) {
    when {
        this is AnimeFilter.Select<*> && value is SourceFilterValue.Select -> state = value.selected
        this is AnimeFilter.Text && value is SourceFilterValue.Text -> state = value.text
        this is AnimeFilter.CheckBox && value is SourceFilterValue.CheckBox -> state = value.checked
        this is AnimeFilter.TriState && value is SourceFilterValue.TriState -> state = value.state.toSourceNumber()
        this is AnimeFilter.Sort && value is SourceFilterValue.Sort ->
            state = value.selection?.let { AnimeFilter.Sort.Selection(it.index, it.ascending) }
        this is AnimeFilter.Group<*> && value is SourceFilterValue.Group -> {
            val children = state.filterIsInstance<AnimeFilter<*>>()
            children.zip(value.children).forEach { (child, childValue) ->
                child.writeSourceFilterValue(childValue)
            }
        }
    }
}

private fun TriState.toSourceNumber(): Int = when (this) {
    TriState.DISABLED -> AnimeFilter.TriState.STATE_IGNORE
    TriState.ENABLED_IS -> AnimeFilter.TriState.STATE_INCLUDE
    TriState.ENABLED_NOT -> AnimeFilter.TriState.STATE_EXCLUDE
}
