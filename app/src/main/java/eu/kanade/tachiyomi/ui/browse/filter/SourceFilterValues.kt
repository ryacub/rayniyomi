package eu.kanade.tachiyomi.ui.browse.filter

import androidx.compose.runtime.Immutable
import tachiyomi.core.common.preference.TriState as TriStateValue

@Immutable
sealed interface SourceFilterValue {
    val name: String

    data class Header(override val name: String) : SourceFilterValue
    data class Separator(override val name: String) : SourceFilterValue
    data class Select(
        override val name: String,
        val options: List<String>,
        val selected: Int,
    ) : SourceFilterValue
    data class Text(override val name: String, val text: String) : SourceFilterValue
    data class CheckBox(override val name: String, val checked: Boolean) : SourceFilterValue
    data class TriState(override val name: String, val state: TriStateValue) : SourceFilterValue
    data class Group(override val name: String, val children: List<SourceFilterValue>) : SourceFilterValue
    data class Sort(
        override val name: String,
        val options: List<String>,
        val selection: SourceSortSelection?,
    ) : SourceFilterValue
}

data class SourceSortSelection(val index: Int, val ascending: Boolean)

sealed interface SourceFilterEdit {
    data object CycleTriState : SourceFilterEdit
    data object ToggleCheckBox : SourceFilterEdit
    data class Choose(val index: Int) : SourceFilterEdit
    data class Type(val text: String) : SourceFilterEdit
    data class TapSort(val index: Int) : SourceFilterEdit
}

@Immutable
data class SourceFilterDraft(
    val values: List<SourceFilterValue>,
    val defaults: List<SourceFilterValue>,
    val filtersChanged: Boolean = false,
) {
    val count: Int get() = values.changedCount(defaults)
}

internal fun SourceFilterDraft.edited(path: List<Int>, edit: SourceFilterEdit): SourceFilterDraft =
    copy(values = values.edited(path, edit), filtersChanged = false)

internal fun SourceFilterDraft.reset(): SourceFilterDraft =
    copy(values = defaults, filtersChanged = false)

internal fun SourceFilterDraft?.reloaded(fresh: List<SourceFilterValue>): SourceFilterDraft =
    if (this != null && defaults.hasSameShape(fresh)) {
        SourceFilterDraft(defaults, defaults)
    } else {
        SourceFilterDraft(fresh, fresh)
    }

internal fun List<SourceFilterValue>.edited(
    path: List<Int>,
    edit: SourceFilterEdit,
): List<SourceFilterValue> {
    if (path.isEmpty()) return this
    val index = path.first()
    if (index !in indices) return this
    val rest = path.drop(1)
    return mapIndexed { i, value ->
        if (i == index) value.edited(rest, edit) else value
    }
}

private fun SourceFilterValue.edited(path: List<Int>, edit: SourceFilterEdit): SourceFilterValue {
    if (path.isNotEmpty()) {
        return if (this is SourceFilterValue.Group) {
            copy(children = children.edited(path, edit))
        } else {
            this
        }
    }
    return when (this) {
        is SourceFilterValue.TriState -> if (edit == SourceFilterEdit.CycleTriState) {
            copy(state = state.next())
        } else {
            this
        }
        is SourceFilterValue.CheckBox -> if (edit == SourceFilterEdit.ToggleCheckBox) {
            copy(checked = !checked)
        } else {
            this
        }
        is SourceFilterValue.Select -> if (edit is SourceFilterEdit.Choose && edit.index in options.indices) {
            copy(selected = edit.index)
        } else {
            this
        }
        is SourceFilterValue.Text -> if (edit is SourceFilterEdit.Type) {
            copy(text = edit.text)
        } else {
            this
        }
        is SourceFilterValue.Sort -> if (edit is SourceFilterEdit.TapSort && edit.index in options.indices) {
            val selection = selection
            val newSelection = when {
                selection == null -> SourceSortSelection(edit.index, ascending = false)
                selection.index == edit.index -> selection.copy(ascending = !selection.ascending)
                else -> SourceSortSelection(edit.index, selection.ascending)
            }
            copy(selection = newSelection)
        } else {
            this
        }
        else -> this
    }
}

internal fun List<SourceFilterValue>.at(path: List<Int>): SourceFilterValue? {
    if (path.isEmpty()) return null
    val value = getOrNull(path.first()) ?: return null
    val rest = path.drop(1)
    if (rest.isEmpty()) return value
    return (value as? SourceFilterValue.Group)?.children?.at(rest)
}

internal fun List<SourceFilterValue>.changedCount(defaults: List<SourceFilterValue>): Int {
    return zip(defaults).sumOf { (value, default) ->
        when (value) {
            is SourceFilterValue.Header, is SourceFilterValue.Separator -> 0
            is SourceFilterValue.Group -> {
                val defaultChildren = (default as? SourceFilterValue.Group)?.children.orEmpty()
                value.children.changedCount(defaultChildren)
            }
            else -> if (value == default) 0 else 1
        }
    }
}

internal fun List<SourceFilterValue>.hasSameShape(other: List<SourceFilterValue>): Boolean {
    if (size != other.size) return false
    return zip(other).all { (a, b) -> a.hasSameShapeAs(b) }
}

private fun SourceFilterValue.hasSameShapeAs(other: SourceFilterValue): Boolean {
    if (this::class != other::class) return false
    if (name != other.name) return false
    return when (this) {
        is SourceFilterValue.Select -> options == (other as SourceFilterValue.Select).options
        is SourceFilterValue.Sort -> options == (other as SourceFilterValue.Sort).options
        is SourceFilterValue.Group -> children.hasSameShape((other as SourceFilterValue.Group).children)
        else -> true
    }
}

internal fun SourceFilterValue.Group.onCount(default: SourceFilterValue.Group): Int {
    return children.withIndex().sumOf { (index, child) ->
        val defaultChild = default.children.getOrNull(index)
        when (child) {
            is SourceFilterValue.Group -> {
                val innerDefault = defaultChild as? SourceFilterValue.Group
                if (innerDefault != null) child.onCount(innerDefault) else 0
            }
            is SourceFilterValue.CheckBox -> if (child.checked) 1 else 0
            is SourceFilterValue.TriState -> if (child.state != TriStateValue.DISABLED) 1 else 0
            is SourceFilterValue.Select ->
                if (defaultChild is SourceFilterValue.Select && child.selected != defaultChild.selected) 1 else 0
            is SourceFilterValue.Text ->
                if (defaultChild is SourceFilterValue.Text && child.text != defaultChild.text) 1 else 0
            is SourceFilterValue.Sort ->
                if (defaultChild is SourceFilterValue.Sort && child.selection != defaultChild.selection) 1 else 0
            is SourceFilterValue.Header, is SourceFilterValue.Separator -> 0
        }
    }
}
