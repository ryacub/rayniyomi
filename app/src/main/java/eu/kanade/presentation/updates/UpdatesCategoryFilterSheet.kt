package eu.kanade.presentation.updates

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.DisabledByDefault
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.category.visualName
import eu.kanade.presentation.components.AdaptiveSheet
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import tachiyomi.core.common.preference.TriState
import tachiyomi.domain.category.model.Category
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource

@Composable
fun UpdatesCategoryFilterSheet(
    categories: List<Category>,
    included: Set<String>,
    excluded: Set<String>,
    detailsText: String,
    onCycleCategory: (Category) -> Unit,
    onDismissRequest: () -> Unit,
) {
    AdaptiveSheet(onDismissRequest = onDismissRequest) {
        UpdatesCategoryFilterContent(
            categories = categories,
            included = included,
            excluded = excluded,
            detailsText = detailsText,
            onCycleCategory = onCycleCategory,
        )
    }
}

@Composable
internal fun UpdatesCategoryFilterContent(
    categories: List<Category>,
    included: Set<String>,
    excluded: Set<String>,
    detailsText: String,
    onCycleCategory: (Category) -> Unit,
) {
    Column(
        modifier = Modifier
            .verticalScroll(rememberScrollState())
            .padding(vertical = 16.dp),
    ) {
        Text(
            text = stringResource(MR.strings.categories),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(horizontal = 24.dp),
        )
        Text(
            text = detailsText,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
        )
        categories.forEach { category ->
            UpdatesCategoryFilterRow(
                label = category.visualName,
                state = when (category.id.toString()) {
                    in included -> TriState.ENABLED_IS
                    in excluded -> TriState.ENABLED_NOT
                    else -> TriState.DISABLED
                },
                onClick = { onCycleCategory(category) },
            )
        }
    }
}

@Composable
private fun UpdatesCategoryFilterRow(
    label: String,
    state: TriState,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Icon(
            imageVector = when (state) {
                TriState.DISABLED -> Icons.Rounded.CheckBoxOutlineBlank
                TriState.ENABLED_IS -> Icons.Rounded.CheckBox
                TriState.ENABLED_NOT -> Icons.Rounded.DisabledByDefault
            },
            contentDescription = null,
            tint = if (state == TriState.ENABLED_IS) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
        )
        Column {
            Text(text = label, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = state.stateLabel(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun TriState.stateLabel(): String = when (this) {
    TriState.ENABLED_IS -> stringResource(MR.strings.updates_filter_state_included)
    TriState.ENABLED_NOT -> stringResource(MR.strings.updates_filter_state_excluded)
    TriState.DISABLED -> stringResource(MR.strings.updates_filter_state_not_filtered)
}

@PreviewLightDark
@Composable
private fun UpdatesCategoryFilterContentPreview() {
    TachiyomiPreviewTheme {
        Surface {
            UpdatesCategoryFilterContent(
                categories = listOf(
                    Category(id = 1, name = "Horror", order = 0, flags = 0, hidden = false),
                    Category(id = 2, name = "Romance", order = 1, flags = 0, hidden = false),
                    Category(id = 3, name = "Action", order = 2, flags = 0, hidden = false),
                ),
                included = setOf("1"),
                excluded = setOf("2"),
                detailsText = "Updates in excluded categories will not be shown " +
                    "even if they are also in any included categories.",
                onCycleCategory = {},
            )
        }
    }
}
