package eu.kanade.presentation.browse

import android.content.res.Configuration
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.components.FilterHeader
import eu.kanade.presentation.components.SettingsSectionLabel
import eu.kanade.presentation.components.SettingsSheet
import eu.kanade.presentation.components.SheetChoiceRow
import eu.kanade.presentation.components.SheetFilterRow
import eu.kanade.presentation.components.SheetMarkRow
import eu.kanade.presentation.components.SheetRowGap
import eu.kanade.presentation.components.SheetRowMark
import eu.kanade.presentation.components.SheetRowText
import eu.kanade.presentation.components.SheetToggleRow
import eu.kanade.presentation.components.SortChoice
import eu.kanade.presentation.components.SortChoiceList
import eu.kanade.presentation.components.focusRing
import eu.kanade.presentation.components.isLargeTextSheet
import eu.kanade.presentation.entries.components.rememberCountFormat
import eu.kanade.presentation.more.settings.components.LargeTextPreviewContent
import eu.kanade.presentation.more.settings.components.SheetTitle
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import eu.kanade.tachiyomi.ui.browse.filter.SourceFilterDraft
import eu.kanade.tachiyomi.ui.browse.filter.SourceFilterEdit
import eu.kanade.tachiyomi.ui.browse.filter.SourceFilterValue
import eu.kanade.tachiyomi.ui.browse.filter.at
import eu.kanade.tachiyomi.ui.browse.filter.onCount
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.components.ScrollbarLazyColumn
import tachiyomi.presentation.core.components.material.DISABLED_ALPHA
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

internal data class SourceFilterRow(
    val key: String,
    val path: List<Int>,
    val value: SourceFilterValue,
    val options: Boolean,
)

internal fun sourceFilterRows(
    values: List<SourceFilterValue>,
    open: Set<String>,
): List<SourceFilterRow> {
    val rows = mutableListOf<SourceFilterRow>()
    fun add(items: List<SourceFilterValue>, prefix: String, path: List<Int>) {
        items.forEachIndexed { index, value ->
            val childPath = path + index
            val key = if (prefix.isEmpty()) "$index" else "$prefix.$index"
            rows += SourceFilterRow(key, childPath, value, options = false)
            if (value is SourceFilterValue.Group && key in open) {
                add(value.children, key, childPath)
            }
            if ((value is SourceFilterValue.Select || value is SourceFilterValue.Sort) && key in open) {
                rows += SourceFilterRow("$key/options", childPath, value, options = true)
            }
        }
    }
    add(values, "", emptyList())
    return rows
}

private val OpenRowsSaver = listSaver<Set<String>, String>(
    save = { it.toList() },
    restore = { it.toSet() },
)

@Composable
internal fun SourceFilterSheet(
    draft: SourceFilterDraft,
    onEdit: (List<Int>, SourceFilterEdit) -> Unit,
    onReset: () -> Unit,
    onFilter: () -> Unit,
    onDismissRequest: () -> Unit,
) {
    SettingsSheet(onDismissRequest = onDismissRequest, imeInset = true) {
        SourceFilterSheetContent(
            draft = draft,
            onEdit = onEdit,
            onReset = onReset,
            onFilter = onFilter,
        )
    }
}

@Composable
internal fun SourceFilterSheetContent(
    draft: SourceFilterDraft,
    onEdit: (List<Int>, SourceFilterEdit) -> Unit,
    onReset: () -> Unit,
    onFilter: () -> Unit,
    initiallyOpen: Set<String> = emptySet(),
) {
    var open by rememberSaveable(draft.defaults, stateSaver = OpenRowsSaver) {
        mutableStateOf(initiallyOpen)
    }
    val density = LocalDensity.current
    val listState = rememberLazyListState()
    LaunchedEffect(draft.filtersChanged, draft.defaults) {
        if (draft.filtersChanged) listState.scrollToItem(0)
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val pinned = maxHeight >= 300.dp * density.fontScale
        Column(Modifier.fillMaxWidth()) {
            val top: @Composable () -> Unit = {
                FilterSheetTop(draft = draft, onReset = onReset)
            }
            if (pinned) top()
            val rows = sourceFilterRows(draft.values, open)
            ScrollbarLazyColumn(
                modifier = Modifier.weight(1f, fill = false),
                state = listState,
                contentPadding = PaddingValues(bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(SheetRowGap),
            ) {
                if (!pinned) {
                    item(key = "top") { top() }
                }
                items(rows, key = { it.key }) { row ->
                    SourceFilterRowContent(
                        draft = draft,
                        row = row,
                        open = open,
                        onToggle = { key ->
                            open = if (key in open) open - key else open + key
                        },
                        onEdit = onEdit,
                    )
                }
            }
            Button(
                onClick = onFilter,
                enabled = draft.values.isNotEmpty(),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp)
                    .focusRing(CircleShape)
                    .padding(4.dp)
                    .heightIn(min = 52.dp),
            ) {
                Text(stringResource(MR.strings.action_filter))
            }
        }
    }
}

@Composable
private fun FilterSheetTop(
    draft: SourceFilterDraft,
    onReset: () -> Unit,
) {
    Column {
        SheetTitle(stringResource(MR.strings.action_filter))
        val count = draft.count
        val countFormat = rememberCountFormat()
        FilterHeader(
            count = if (count == 0) {
                stringResource(AYMR.strings.filter_sheet_no_filters_on)
            } else {
                pluralStringResource(AYMR.plurals.filter_sheet_filters_on, count, countFormat.format(count))
            },
            line = stringResource(AYMR.strings.source_filter_apply_hint),
            onReset = onReset,
            resetEnabled = draft.values.isNotEmpty(),
            countMaxLines = Int.MAX_VALUE,
        )
        if (draft.filtersChanged) {
            Text(
                text = stringResource(AYMR.strings.source_filter_changed),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .padding(horizontal = 24.dp, vertical = 8.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
    }
}

@Composable
private fun SourceFilterRowContent(
    draft: SourceFilterDraft,
    row: SourceFilterRow,
    open: Set<String>,
    onToggle: (String) -> Unit,
    onEdit: (List<Int>, SourceFilterEdit) -> Unit,
) {
    val start = 12.dp * minOf(row.path.size - 1, 3)
    Box(Modifier.padding(start = start)) {
        if (row.options) {
            SourceFilterOptions(draft, row, onEdit)
            return@Box
        }
        val value = row.value
        when (value) {
            is SourceFilterValue.Header -> Box(Modifier.padding(top = 12.dp, bottom = 4.dp)) {
                SettingsSectionLabel(value.name, spoken = true)
            }
            is SourceFilterValue.Separator -> HorizontalDivider(
                Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
            )
            is SourceFilterValue.TriState -> SheetFilterRow(
                icon = null,
                offName = value.name,
                onName = stringResource(AYMR.strings.filter_sheet_only, value.name),
                oppositeName = stringResource(AYMR.strings.filter_sheet_hide, value.name),
                state = value.state,
                onClick = { onEdit(row.path, SourceFilterEdit.CycleTriState) },
            )
            is SourceFilterValue.CheckBox -> SheetToggleRow(
                icon = null,
                name = value.name,
                checked = value.checked,
                onToggle = { onEdit(row.path, SourceFilterEdit.ToggleCheckBox) },
            )
            is SourceFilterValue.Text -> TextFilterRow(value, onEdit = { onEdit(row.path, SourceFilterEdit.Type(it)) })
            is SourceFilterValue.Select -> if (value.options.isEmpty()) {
                DisabledRow(value.name)
            } else {
                OpeningRow(
                    name = value.name,
                    value = value.options.getOrNull(value.selected).orEmpty(),
                    expanded = row.key in open,
                    onClick = { onToggle(row.key) },
                )
            }
            is SourceFilterValue.Sort -> if (value.options.isEmpty()) {
                DisabledRow(value.name)
            } else {
                OpeningRow(
                    name = value.name,
                    value = value.selection?.index?.let { value.options.getOrNull(it) }.orEmpty(),
                    expanded = row.key in open,
                    onClick = { onToggle(row.key) },
                )
            }
            is SourceFilterValue.Group -> {
                val default = draft.defaults.at(row.path) as? SourceFilterValue.Group
                val onCount = if (default != null) value.onCount(default) else 0
                val countFormat = rememberCountFormat()
                OpeningRow(
                    name = value.name,
                    value = if (onCount > 0) {
                        stringResource(AYMR.strings.source_filter_group_on, countFormat.format(onCount))
                    } else {
                        ""
                    },
                    expanded = row.key in open,
                    onClick = { onToggle(row.key) },
                )
            }
        }
    }
}

@Composable
private fun DisabledRow(name: String) {
    val interactionSource = remember { MutableInteractionSource() }
    Box(Modifier.alpha(DISABLED_ALPHA)) {
        SheetMarkRow(
            text = SheetRowText(name),
            mark = SheetRowMark.Clear(stringResource(AYMR.strings.source_filter_no_options)),
            chosen = false,
            interactionSource = interactionSource,
            action = Modifier.semantics(mergeDescendants = true) { disabled() },
            icon = null,
            enabled = false,
        )
    }
}

@Composable
private fun TextFilterRow(value: SourceFilterValue.Text, onEdit: (String) -> Unit) {
    Column(Modifier.padding(horizontal = 24.dp, vertical = 8.dp)) {
        Text(
            text = value.name,
            modifier = Modifier.clearAndSetSemantics {},
            style = MaterialTheme.typography.bodyMedium,
        )
        OutlinedTextField(
            value = value.text,
            onValueChange = onEdit,
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .semantics { contentDescription = value.name },
        )
    }
}

@Composable
private fun SourceFilterOptions(
    draft: SourceFilterDraft,
    row: SourceFilterRow,
    onEdit: (List<Int>, SourceFilterEdit) -> Unit,
) {
    when (val value = row.value) {
        is SourceFilterValue.Select -> Column(
            modifier = Modifier
                .fillMaxWidth()
                .selectableGroup()
                .semantics { contentDescription = value.name },
            verticalArrangement = Arrangement.spacedBy(SheetRowGap),
        ) {
            value.options.forEachIndexed { index, option ->
                SheetChoiceRow(
                    icon = null,
                    text = SheetRowText(option),
                    chosen = index == value.selected,
                    otherTexts = emptyList(),
                    actionLabel = null,
                    onClick = { onEdit(row.path, SourceFilterEdit.Choose(index)) },
                )
            }
        }
        is SourceFilterValue.Sort -> {
            val ascending = stringResource(MR.strings.action_asc)
            val descending = stringResource(MR.strings.action_desc)
            val reverse = stringResource(AYMR.strings.entry_sheet_reverse_order)
            val choices = value.options.mapIndexed { index, option ->
                SortChoice(
                    value = index,
                    name = option,
                    icon = null,
                    ascendingText = ascending,
                    descendingText = descending,
                    actionLabel = reverse,
                )
            }
            SortChoiceList(
                label = value.name,
                choices = choices,
                selected = value.selection?.index ?: -1,
                descending = value.selection?.ascending == false,
                onSelect = { index -> onEdit(row.path, SourceFilterEdit.TapSort(index)) },
            )
        }
        else -> Unit
    }
}

@Composable
private fun OpeningRow(
    name: String,
    value: String,
    expanded: Boolean,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val description = stringResource(
        if (expanded) AYMR.strings.filter_sheet_expanded else AYMR.strings.filter_sheet_collapsed,
    )
    val large = isLargeTextSheet()
    val text = if (large) SheetRowText(name, detail = value.ifEmpty { null }) else SheetRowText(name)
    val action = Modifier
        .clickable(
            interactionSource = interactionSource,
            indication = null,
            role = Role.Button,
            onClick = onClick,
        )
        .semantics { stateDescription = description }
    SheetMarkRow(
        text = text,
        mark = SheetRowMark.Arrow(if (large) "" else value, expanded),
        chosen = false,
        interactionSource = interactionSource,
        action = action,
        icon = null,
        otherTexts = if (large) listOf(SheetRowText(name, detail = " ")) else emptyList(),
    )
}

@Preview(name = "Light", widthDp = 411, heightDp = 1000)
@Preview(
    name = "Dark",
    widthDp = 411,
    heightDp = 1000,
    uiMode = Configuration.UI_MODE_NIGHT_YES or Configuration.UI_MODE_TYPE_NORMAL,
)
@Composable
fun SourceFilterSheetPreview() {
    TachiyomiPreviewTheme {
        Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
            val values = previewValues()
            SourceFilterSheetContent(
                draft = SourceFilterDraft(values, previewDefaults()),
                onEdit = { _, _ -> },
                onReset = {},
                onFilter = {},
                initiallyOpen = setOf("4", "7"),
            )
        }
    }
}

@Preview(name = "Light", widthDp = 320, heightDp = 640)
@Composable
fun SourceFilterSheetLargeTextPreview() {
    LargeTextPreviewContent {
        TachiyomiPreviewTheme {
            Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
                SourceFilterSheetContent(
                    draft = SourceFilterDraft(
                        listOf(
                            SourceFilterValue.CheckBox(
                                "A very long filter name with sixty letters or so to wrap it".take(60),
                                false,
                            ),
                            SourceFilterValue.Select("Genre", listOf("Drama", "Action"), 0),
                        ),
                        listOf(
                            SourceFilterValue.CheckBox(
                                "A very long filter name with sixty letters or so to wrap it".take(60),
                                false,
                            ),
                            SourceFilterValue.Select("Genre", listOf("Drama", "Action"), 0),
                        ),
                    ),
                    onEdit = { _, _ -> },
                    onReset = {},
                    onFilter = {},
                )
            }
        }
    }
}

private fun previewDefaults(): List<SourceFilterValue> = previewValues().map { value ->
    when (value) {
        is SourceFilterValue.TriState -> value.copy(state = tachiyomi.core.common.preference.TriState.DISABLED)
        is SourceFilterValue.CheckBox -> value.copy(checked = false)
        is SourceFilterValue.Group -> value.copy(
            children = value.children.map {
                it as SourceFilterValue.CheckBox
            }.map { it.copy(checked = false) },
        )
        else -> value
    }
}

private fun previewValues(): List<SourceFilterValue> = listOf(
    SourceFilterValue.Header("Heading"),
    SourceFilterValue.Separator("sep"),
    SourceFilterValue.TriState("Action", tachiyomi.core.common.preference.TriState.ENABLED_IS),
    SourceFilterValue.CheckBox("Box", true),
    SourceFilterValue.Select("Genre", listOf("Drama", "Action"), 1),
    SourceFilterValue.Text("Query", ""),
    SourceFilterValue.Group(
        "Group",
        listOf(
            SourceFilterValue.CheckBox("One", true),
            SourceFilterValue.CheckBox("Two", true),
            SourceFilterValue.CheckBox("Three", false),
        ),
    ),
    SourceFilterValue.Sort("Order", listOf("Popular", "Latest"), null),
    SourceFilterValue.Select("Zero", emptyList(), 0),
)
