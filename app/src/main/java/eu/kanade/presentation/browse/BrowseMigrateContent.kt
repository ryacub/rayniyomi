package eu.kanade.presentation.browse

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Sort
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import eu.kanade.domain.source.interactor.SetMigrateSorting.Direction
import eu.kanade.domain.source.interactor.SetMigrateSorting.Mode
import eu.kanade.tachiyomi.ui.browse.BrowseMedia
import eu.kanade.tachiyomi.ui.browse.BrowseMigrateContentState
import eu.kanade.tachiyomi.ui.browse.BrowseMigrateRow
import eu.kanade.tachiyomi.ui.browse.BrowseMigrateSort
import eu.kanade.tachiyomi.util.system.LocaleHelper
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.ScrollbarLazyColumn
import tachiyomi.presentation.core.components.Scroller.STICKY_HEADER_KEY_PREFIX
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.LoadingScreen
import tachiyomi.presentation.core.util.plus

@Composable
internal fun BrowseMigrateContent(
    state: BrowseMigrateContentState,
    contentPadding: PaddingValues,
    onOpen: (BrowseMigrateRow) -> Unit,
    onCopy: (BrowseMigrateRow) -> Unit,
    onSort: ((BrowseMigrateSort) -> BrowseMigrateSort) -> Unit,
) {
    if (state.load.isLoading) {
        LoadingScreen(Modifier.padding(contentPadding))
        return
    }

    val rows = state.load.rows
    ScrollbarLazyColumn(
        contentPadding = contentPadding + PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(browseCardGap),
    ) {
        if (rows.isNotEmpty() || state.query.isNotBlank()) {
            stickyHeader(key = STICKY_HEADER_KEY_PREFIX) {
                MigrateSortBar(state.sort, onSort)
            }
        }
        if (rows.isEmpty()) {
            item(key = "migrate-empty") {
                Text(
                    text = stringResource(state.emptyMessage),
                    modifier = Modifier.fillMaxWidth().padding(top = 96.dp),
                    fontSize = 16.sp,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            items(rows, key = { it.source.key }, contentType = { "migrate-row" }) { row ->
                BrowseGroupCard {
                    MigrateSourceRow(row, state.media == BrowseMedia.ALL, { onOpen(row) }, { onCopy(row) })
                }
            }
            item(key = "migrate-copy-hint") {
                Text(
                    text = stringResource(MR.strings.migration_copy_source_id_hint),
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun MigrateSortBar(sort: BrowseMigrateSort, onSort: ((BrowseMigrateSort) -> BrowseMigrateSort) -> Unit) {
    val ascending = sort.direction == Direction.ASCENDING
    val modeDescription = if (sort.mode == Mode.ALPHABETICAL) {
        stringResource(MR.strings.migration_sorted_alpha_sort_count, stringResource(sort.label))
    } else {
        stringResource(MR.strings.migration_sorted_count_sort_alpha)
    }
    Row(
        modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(MR.strings.migration_selection_prompt),
            modifier = Modifier.weight(1f),
            fontSize = 14.sp,
        )
        TextButton(
            onClick = { onSort(BrowseMigrateSort::switchMode) },
            modifier = Modifier.semantics { contentDescription = modeDescription },
        ) {
            Icon(Icons.Outlined.Sort, contentDescription = null, modifier = Modifier.size(18.dp))
            Text(stringResource(sort.label), modifier = Modifier.padding(start = 4.dp), maxLines = 1)
        }
        IconButton(onClick = { onSort(BrowseMigrateSort::reverse) }, modifier = Modifier.size(48.dp)) {
            Icon(
                if (ascending) Icons.Outlined.ArrowUpward else Icons.Outlined.ArrowDownward,
                contentDescription = stringResource(
                    if (ascending) MR.strings.migration_sort_ascending else MR.strings.migration_sort_descending,
                ),
            )
        }
    }
}

@Composable
private fun MigrateSourceRow(
    row: BrowseMigrateRow,
    showMedia: Boolean,
    onOpen: () -> Unit,
    onCopy: () -> Unit,
) {
    val source = row.source
    val context = LocalContext.current
    val subtitle = buildList {
        if (showMedia) add(source.media.mediaLabel())
        if (source.language.isNotBlank()) add(LocaleHelper.getSourceDisplayName(source.language, context))
        if (row.isStub) add(stringResource(MR.strings.not_installed))
    }.joinToString(" · ")

    val copyDescription = stringResource(MR.strings.migration_copy_source_id)
    Row(
        modifier = Modifier.fillMaxWidth()
            .heightIn(min = 64.dp)
            .combinedClickable(onClick = onOpen, onLongClick = onCopy, onLongClickLabel = copyDescription)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
            if (row.isStub) {
                Icon(
                    Icons.Filled.Warning,
                    contentDescription = null,
                    modifier = Modifier.size(22.dp),
                    tint = MaterialTheme.colorScheme.error,
                )
            } else {
                BrowseSourceIcon(source, Modifier.size(40.dp))
            }
        }
        Column(Modifier.weight(1f)) {
            Text(
                text = source.name.ifBlank { source.id.toString() },
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle.isNotEmpty()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Surface(
            modifier = Modifier.widthIn(min = 32.dp).heightIn(min = 28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHighest,
            shape = RoundedCornerShape(14.dp),
        ) {
            Box(Modifier.padding(horizontal = 7.dp, vertical = 4.dp), contentAlignment = Alignment.Center) {
                Text(row.count.toString(), fontSize = 13.sp)
            }
        }
    }
}
