package eu.kanade.tachiyomi.ui.browse.sourceprefs

import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import eu.kanade.presentation.more.settings.components.MultiChoiceSheet
import eu.kanade.presentation.more.settings.widget.TextPreferenceWidget
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.LabeledCheckbox
import tachiyomi.presentation.core.components.ScrollbarLazyColumn
import tachiyomi.presentation.core.i18n.stringResource

internal data class SourcePreferenceMultiSelectUiModel(
    val title: String,
    val subtitle: String?,
    val entries: Map<String, String>,
    val selectedValues: Set<String>,
    val enabled: Boolean,
)

@Composable
internal fun SourcePreferenceMultiSelectDialog(
    model: SourcePreferenceMultiSelectUiModel,
    onValuesConfirmed: (Set<String>) -> Unit,
    newUi: Boolean = false,
) {
    var draft by rememberSaveable { mutableStateOf<List<String>?>(null) }

    val currentSummary = model.subtitle
        ?: model.selectedValues
            .mapNotNull { model.entries[it] }
            .joinToString()
            .takeUnless { it.isBlank() }
        ?: stringResource(MR.strings.none)

    TextPreferenceWidget(
        modifier = Modifier.semantics {
            role = Role.Button
            contentDescription = "${model.title}, $currentSummary"
        },
        title = model.title,
        subtitle = currentSummary,
        onPreferenceClick = { draft = model.selectedValues.toList() },
        enabled = model.enabled,
    )

    val selected = draft ?: return

    if (newUi) {
        MultiChoiceSheet(
            title = model.title,
            entries = model.entries,
            selected = selected,
            onToggle = { key ->
                val others = selected - key
                draft = if (key in selected) others else others + key
            },
            onConfirm = {
                onValuesConfirmed(selected.toSet())
                draft = null
            },
            onDismissRequest = { draft = null },
        )
        return
    }

    AlertDialog(
        onDismissRequest = { draft = null },
        title = { Text(text = model.title) },
        text = {
            ScrollbarLazyColumn {
                items(model.entries.entries.toList(), key = { it.key }) { (key, value) ->
                    val checked = key in selected
                    LabeledCheckbox(
                        modifier = Modifier.semantics { toggleableState = ToggleableState(checked) },
                        label = value,
                        checked = checked,
                        onCheckedChange = { nowChecked ->
                            val others = selected - key
                            draft = if (nowChecked) others + key else others
                        },
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onValuesConfirmed(selected.toSet())
                    draft = null
                },
            ) {
                Text(text = stringResource(MR.strings.action_ok))
            }
        },
        dismissButton = {
            TextButton(onClick = { draft = null }) {
                Text(text = stringResource(MR.strings.action_cancel))
            }
        },
    )
}
