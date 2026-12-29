package eu.kanade.presentation.browse

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import eu.kanade.tachiyomi.ui.browse.BrowseMedia
import tachiyomi.presentation.core.i18n.stringResource

internal enum class BrowseSectionShape { SEPARATE, JOINED }

internal val browseCardShape = RoundedCornerShape(16.dp)
internal val browseCardGap = 10.dp

internal fun <T> LazyListScope.browseGroupedSection(
    groupKey: String,
    header: @Composable () -> String,
    rows: List<T>,
    rowKey: (T) -> String,
    count: Int? = null,
    shape: BrowseSectionShape = BrowseSectionShape.SEPARATE,
    // Gets the rows of the item: all rows for the header and a joined card, one row for a separate card.
    itemModifier: @Composable LazyItemScope.(List<T>) -> Modifier = { Modifier },
    row: @Composable (T) -> Unit,
) {
    item(key = "header-$groupKey", contentType = "browse-header") {
        BrowseSectionHeader(title = header(), count = count, modifier = itemModifier(rows))
    }

    when (shape) {
        BrowseSectionShape.SEPARATE -> items(rows, key = rowKey, contentType = { "browse-row" }) { item ->
            BrowseGroupCard(modifier = itemModifier(listOf(item))) { row(item) }
        }
        BrowseSectionShape.JOINED -> item(key = "group-$groupKey", contentType = "browse-group") {
            BrowseGroupCard(modifier = itemModifier(rows)) {
                Column {
                    rows.forEach { item ->
                        key(rowKey(item)) { row(item) }
                    }
                }
            }
        }
    }
}

@Composable
internal fun BrowseSectionHeader(
    title: String,
    count: Int?,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.padding(start = 4.dp, top = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = title.uppercase(),
            modifier = Modifier.weight(1f, fill = false),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (count != null) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                shape = RoundedCornerShape(50),
            ) {
                Text(
                    text = count.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                )
            }
        }
    }
}

@Composable
internal fun BrowseGroupCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = modifier,
        shape = browseCardShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        content = content,
    )
}

@Composable
internal fun BrowseMedia.mediaLabel(): String = stringResource(labelRes())

@PreviewLightDark
@Composable
private fun BrowseGroupedSectionHeaderPreview() {
    TachiyomiPreviewTheme {
        Surface {
            LazyColumn(
                modifier = Modifier.height(420.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(browseCardGap),
            ) {
                browseGroupedSection(
                    groupKey = "counted",
                    header = { "Installed" },
                    rows = listOf("One", "Two"),
                    rowKey = { it },
                    count = 2,
                ) { Text(text = it, modifier = Modifier.padding(16.dp)) }
                browseGroupedSection(
                    groupKey = "plain",
                    header = { "Today" },
                    rows = listOf("Three"),
                    rowKey = { it },
                ) { Text(text = it, modifier = Modifier.padding(16.dp)) }
            }
        }
    }
}
