package eu.kanade.presentation.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import coil3.ColorImage
import coil3.compose.AsyncImagePreviewHandler
import coil3.compose.LocalAsyncImagePreviewHandler
import eu.kanade.presentation.theme.TachiyomiPreviewTheme

internal data class CoverStripItem(val id: Long, val cover: Any?, val title: String, val reason: String)

/** The first titles of the list, each with the reason for its place. The row scrolls sideways. */
@Composable
internal fun CoverStrip(items: List<CoverStripItem>) {
    val colorScheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(start = 24.dp, end = 24.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        items.forEach { item ->
            key(item.id) {
                Column(Modifier.width(72.dp).semantics(mergeDescendants = true) {}) {
                    PlainCover(item.cover, Modifier.size(width = 72.dp, height = 97.dp).clip(RoundedCornerShape(8.dp)))
                    Text(
                        text = item.title,
                        modifier = Modifier.padding(top = 4.dp),
                        color = colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelMedium,
                    )
                    // An empty reason keeps its line, so the choices below do not move.
                    Text(
                        text = item.reason,
                        color = colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }
        }
    }
}

private const val PREVIEW_COVER = "preview-cover"

private val previewItems = listOf(
    CoverStripItem(1, PREVIEW_COVER, "Last Train", "3 unread"),
    CoverStripItem(2, PREVIEW_COVER, "A very long title of an entry that keeps going ".repeat(3).take(120), "today"),
    CoverStripItem(3, PREVIEW_COVER, "Night Shift", ""),
    CoverStripItem(4, PREVIEW_COVER, "North Road", "yesterday"),
    CoverStripItem(5, PREVIEW_COVER, "Salt", "7.5"),
)

@PreviewLightDark
@Composable
private fun CoverStripPreview() {
    TachiyomiPreviewTheme {
        // A flat color stands for the cover, so a preview makes no network call.
        val coverColor = MaterialTheme.colorScheme.tertiaryContainer.toArgb()
        CompositionLocalProvider(
            LocalInspectionMode provides true,
            LocalAsyncImagePreviewHandler provides AsyncImagePreviewHandler { ColorImage(coverColor) },
        ) {
            Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
                CoverStrip(previewItems)
            }
        }
    }
}
