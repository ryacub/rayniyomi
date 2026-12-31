package eu.kanade.presentation.more.settings.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.components.SettingsSheet
import eu.kanade.presentation.components.SheetCheckRow
import eu.kanade.presentation.components.SheetChoiceRow
import eu.kanade.presentation.components.SheetRowGap
import eu.kanade.presentation.components.SheetRowText
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.ScrollbarLazyColumn
import tachiyomi.presentation.core.i18n.stringResource

@Composable
internal fun <T> ChoiceSheet(
    title: String,
    entries: Map<out T, String>,
    selected: T,
    onSelect: (T) -> Unit,
    onDismissRequest: () -> Unit,
) {
    SettingsSheet(onDismissRequest = onDismissRequest) {
        ChoiceSheetContent(
            title = title,
            entries = entries,
            selected = selected,
            onChoose = {
                if (it != selected) onSelect(it)
                onDismissRequest()
            },
        )
    }
}

@Composable
internal fun <T> ChoiceSheetContent(
    title: String,
    entries: Map<out T, String>,
    selected: T,
    onChoose: (T) -> Unit,
) {
    val initialIndex = entries.keys.toList().indexOf(selected).coerceAtLeast(0)
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = initialIndex)
    Column {
        SheetTitle(title)
        ScrollbarLazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f, fill = false)
                .selectableGroup()
                .semantics { contentDescription = title },
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
            verticalArrangement = Arrangement.spacedBy(SheetRowGap, androidx.compose.ui.Alignment.Top),
        ) {
            entries.entries.forEach { (key, value) ->
                item {
                    val chosen = key == selected
                    SheetChoiceRow(
                        icon = null,
                        text = SheetRowText(value),
                        chosen = chosen,
                        otherTexts = emptyList(),
                        actionLabel = null,
                        onClick = { onChoose(key) },
                    )
                }
            }
        }
    }
}

@Composable
internal fun MultiChoiceSheet(
    title: String,
    entries: Map<String, String>,
    selected: Collection<String>,
    onToggle: (String) -> Unit,
    onConfirm: () -> Unit,
    onDismissRequest: () -> Unit,
) {
    SettingsSheet(onDismissRequest = onDismissRequest) {
        MultiChoiceSheetContent(
            title = title,
            entries = entries,
            selected = selected,
            onToggle = onToggle,
            onConfirm = onConfirm,
            onCancel = onDismissRequest,
        )
    }
}

@Composable
internal fun MultiChoiceSheetContent(
    title: String,
    entries: Map<String, String>,
    selected: Collection<String>,
    onToggle: (String) -> Unit,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
) {
    Column {
        SheetTitle(title)
        ScrollbarLazyColumn(
            modifier = Modifier.weight(1f, fill = false),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
            verticalArrangement = Arrangement.spacedBy(SheetRowGap, androidx.compose.ui.Alignment.Top),
        ) {
            entries.entries.forEach { (key, value) ->
                item(key = key) {
                    val checked = key in selected
                    SheetCheckRow(
                        icon = null,
                        text = SheetRowText(value),
                        state = if (checked) {
                            androidx.compose.ui.state.ToggleableState.On
                        } else {
                            androidx.compose.ui.state.ToggleableState.Off
                        },
                        otherTexts = emptyList(),
                        onClick = { onToggle(key) },
                    )
                }
            }
        }
        SheetButtons(
            confirmText = stringResource(MR.strings.action_ok),
            onConfirm = onConfirm,
            onCancel = onCancel,
        )
    }
}

@PreviewLightDark
@Composable
private fun ChoiceSheetPreview() {
    ChoiceSheetSample(entries = mapOf("1" to "Chapter 1", "2" to "Chapter 2"), selected = "1")
}

@PreviewLightDark
@Composable
private fun SeveralChoicesSheetPreview() {
    SeveralChoicesSample(selected = listOf("1"), onToggle = {})
}

@Composable
private fun ChoiceSheetSample(entries: Map<String, String>, selected: String) {
    TachiyomiPreviewTheme {
        Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
            ChoiceSheetContent(
                title = "Sort by",
                entries = entries,
                selected = selected,
                onChoose = {},
            )
        }
    }
}

@Composable
private fun SeveralChoicesSample(selected: List<String>, onToggle: (String) -> Unit) {
    TachiyomiPreviewTheme {
        Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
            MultiChoiceSheetContent(
                title = "Categories",
                entries = mapOf("1" to "One", "2" to "Two", "3" to "Three"),
                selected = selected,
                onToggle = onToggle,
                onConfirm = {},
                onCancel = {},
            )
        }
    }
}

@Preview(name = "Light", widthDp = 320, heightDp = 640)
@Composable
private fun ChoiceSheetLargeTextPreview() {
    LargeTextPreviewContent {
        ChoiceSheetSample(
            entries = linkedMapOf("1" to "Chapter 1", "2" to "Chapter 2", "3" to "Chapter 3"),
            selected = "2",
        )
    }
}

@Preview(name = "Light", widthDp = 320, heightDp = 640)
@Composable
private fun SeveralChoicesSheetLargeTextPreview() {
    LargeTextPreviewContent {
        SeveralChoicesSample(selected = listOf("1"), onToggle = {})
    }
}
