package eu.kanade.presentation.library.components

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ViewList
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import eu.kanade.domain.ui.model.AppTheme
import eu.kanade.presentation.components.SortAndFilterButtons
import eu.kanade.presentation.components.toolsRowSoftEdge
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.i18n.stringResource

@Composable
fun LibraryToolsRow(
    sortLabel: String,
    activeFilterCount: Int,
    showsListIcon: Boolean,
    isListScrolled: Boolean,
    onClickSort: () -> Unit,
    onClickFilter: () -> Unit,
    onClickLayout: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .zIndex(1f)
            .toolsRowSoftEdge(colors.surface) { isListScrolled },
        color = colors.surface,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SortAndFilterButtons(
                sortLabel = sortLabel,
                activeFilterCount = activeFilterCount,
                onClickSort = onClickSort,
                onClickFilter = onClickFilter,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onClickLayout, modifier = Modifier.size(48.dp)) {
                Icon(
                    imageVector = if (showsListIcon) Icons.AutoMirrored.Outlined.ViewList else Icons.Outlined.GridView,
                    contentDescription = stringResource(
                        if (showsListIcon) AYMR.strings.all_switch_to_list else AYMR.strings.all_switch_to_grid,
                    ),
                )
            }
        }
    }
}

@BoardWidthPreview
@Composable
private fun LibraryToolsRowClearPreview() {
    TachiyomiPreviewTheme {
        Surface {
            Column {
                LibraryToolsRow("Recent", 0, true, false, {}, {}, {})
                LibraryPreviewContent()
            }
        }
    }
}

@BoardWidthPreview
@Composable
private fun LibraryToolsRowFilteredPreview() {
    TachiyomiPreviewTheme {
        Surface {
            Column {
                LibraryToolsRow("Recent", 2, true, true, {}, {}, {})
                LibraryPreviewContent()
            }
        }
    }
}

@Preview(
    name = "Library tools AMOLED",
    widthDp = 390,
    heightDp = 800,
    uiMode = Configuration.UI_MODE_NIGHT_YES or Configuration.UI_MODE_TYPE_NORMAL,
)
@Composable
private fun LibraryToolsRowAmoledPreview() {
    TachiyomiPreviewTheme(appTheme = AppTheme.DEFAULT, isAmoled = true) {
        Surface {
            Column {
                LibraryToolsRow("Recent", 2, false, true, {}, {}, {})
                LibraryPreviewContent()
                LibraryToolsRow("Recent", 0, false, false, {}, {}, {})
                LibraryPreviewContent()
            }
        }
    }
}

@Preview(name = "Library tools large text", widthDp = 360, heightDp = 800, fontScale = 2f)
@Composable
private fun LibraryToolsRowLargeTextPreview() {
    TachiyomiPreviewTheme {
        Surface {
            Column {
                LibraryToolsRow("Recently added", 12, true, true, {}, {}, {})
                LibraryPreviewContent()
            }
        }
    }
}

@Composable
private fun LibraryPreviewContent() {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerHighest) {
        Text(
            text = "A contrasting library item below the pinned tools row",
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
