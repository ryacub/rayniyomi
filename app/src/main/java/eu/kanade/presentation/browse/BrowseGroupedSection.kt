package eu.kanade.presentation.browse

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.unit.dp
import eu.kanade.tachiyomi.ui.browse.BrowseMedia
import tachiyomi.i18n.aniyomi.AYMR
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
    row: @Composable (T) -> Unit,
) {
    item(key = "header-$groupKey", contentType = "browse-header") {
        Row(
            modifier = Modifier.padding(start = 4.dp, top = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = header().uppercase(),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.outline,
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

    when (shape) {
        BrowseSectionShape.SEPARATE -> items(rows, key = rowKey, contentType = { "browse-row" }) { item ->
            BrowseGroupCard { row(item) }
        }
        BrowseSectionShape.JOINED -> item(key = "group-$groupKey", contentType = "browse-group") {
            BrowseGroupCard {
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
internal fun BrowseGroupCard(content: @Composable () -> Unit) {
    Surface(
        shape = browseCardShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        content = content,
    )
}

@Composable
internal fun BrowseMedia.mediaLabel(): String = stringResource(
    when (this) {
        BrowseMedia.ANIME -> AYMR.strings.label_anime
        BrowseMedia.MANGA -> AYMR.strings.label_manga
        BrowseMedia.NOVELS -> AYMR.strings.label_novels
        BrowseMedia.ALL -> AYMR.strings.label_all
    },
)
