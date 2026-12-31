package eu.kanade.presentation.more.settings.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.components.SettingsSheet
import eu.kanade.presentation.components.SheetFilterRow
import eu.kanade.presentation.components.SheetRowGap
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import tachiyomi.core.common.preference.TriState
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.components.ScrollbarLazyColumn
import tachiyomi.presentation.core.i18n.stringResource

@Composable
internal fun <T> ThreeStateSheet(
    title: String,
    message: String?,
    items: List<T>,
    states: List<TriState>,
    itemLabel: @Composable (T) -> String,
    onToggle: (Int) -> Unit,
    onConfirm: () -> Unit,
    onDismissRequest: () -> Unit,
) {
    SettingsSheet(onDismissRequest = onDismissRequest) {
        ThreeStateSheetContent(
            title = title,
            message = message,
            items = items,
            states = states,
            itemLabel = itemLabel,
            onToggle = onToggle,
            onConfirm = onConfirm,
            onCancel = onDismissRequest,
        )
    }
}

@Composable
internal fun <T> ThreeStateSheetContent(
    title: String,
    message: String?,
    items: List<T>,
    states: List<TriState>,
    itemLabel: @Composable (T) -> String,
    onToggle: (Int) -> Unit,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
) {
    Column {
        SheetTitle(title)
        ScrollbarLazyColumn(
            modifier = Modifier.weight(1f, fill = false),
            contentPadding = PaddingValues(bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(SheetRowGap),
        ) {
            if (message != null) {
                item {
                    Text(
                        text = message,
                        modifier = Modifier.padding(horizontal = 24.dp).padding(bottom = 8.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            itemsIndexed(items) { index, item ->
                val label = itemLabel(item)
                SheetFilterRow(
                    icon = null,
                    offName = label,
                    onName = stringResource(AYMR.strings.settings_sheet_include, label),
                    oppositeName = stringResource(AYMR.strings.settings_sheet_exclude, label),
                    state = states.getOrElse(index) { TriState.DISABLED },
                    onClick = { onToggle(index) },
                )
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
private fun ThreeStateSheetPreview() {
    ThreeStatePreviewSample()
}

@Preview(name = "Light", widthDp = 320, heightDp = 640)
@Composable
private fun ThreeStateSheetLargeTextPreview() {
    LargeTextPreviewContent {
        ThreeStatePreviewSample()
    }
}

@Composable
private fun ThreeStatePreviewSample() {
    TachiyomiPreviewTheme {
        Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
            ThreeStateSheetContent(
                title = "Categories",
                message = "Tap to include, tap again to exclude.",
                items = listOf("Watching", "Completed", "Planning"),
                states = listOf(TriState.DISABLED, TriState.ENABLED_IS, TriState.ENABLED_NOT),
                itemLabel = { it },
                onToggle = {},
                onConfirm = {},
                onCancel = {},
            )
        }
    }
}
