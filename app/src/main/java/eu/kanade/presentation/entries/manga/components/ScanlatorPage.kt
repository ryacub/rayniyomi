package eu.kanade.presentation.entries.manga.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PeopleAlt
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.components.SheetPageTitleRow
import eu.kanade.presentation.components.SheetRowIcon
import eu.kanade.presentation.components.SheetToggleRow
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.i18n.stringResource

@Composable
internal fun ScanlatorPage(
    availableScanlators: Set<String>,
    excludedScanlators: Set<String>,
    onBack: () -> Unit,
    onHiddenChanged: (scanlator: String, hidden: Boolean) -> Unit,
    onShowAll: () -> Unit,
) {
    val sorted = availableScanlators.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it })
    Column(Modifier.fillMaxWidth()) {
        SheetPageTitleRow(
            title = stringResource(MR.strings.scanlator),
            onBack = onBack,
            actionText = stringResource(AYMR.strings.entry_sheet_show_all),
            onAction = onShowAll,
            actionEnabled = excludedScanlators.isNotEmpty(),
        )
        if (sorted.isEmpty()) {
            Text(
                text = stringResource(MR.strings.no_scanlators_found),
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
        } else {
            LazyColumn {
                items(sorted, key = { it }) { scanlator ->
                    val shown = scanlator !in excludedScanlators
                    SheetToggleRow(
                        icon = SheetRowIcon(Icons.Outlined.PeopleAlt),
                        name = scanlator,
                        checked = shown,
                        onToggle = { onHiddenChanged(scanlator, shown) },
                    )
                }
            }
        }
    }
}
