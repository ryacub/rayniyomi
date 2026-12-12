package eu.kanade.presentation.library.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import dev.icerock.moko.resources.StringResource
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import eu.kanade.tachiyomi.ui.library.LibraryMedia
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.i18n.stringResource

@Composable
fun LibraryChipRow(
    selected: LibraryMedia,
    onSelect: (LibraryMedia) -> Unit,
    showNovels: Boolean,
    modifier: Modifier = Modifier,
    counts: Map<LibraryMedia, Int> = emptyMap(),
) {
    val medias = if (showNovels) {
        LibraryMedia.entries
    } else {
        LibraryMedia.entries.filter { it != LibraryMedia.NOVELS }
    }
    Row(
        modifier = modifier
            .horizontalScroll(rememberScrollState())
            .padding(PaddingValues(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 12.dp)),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        medias.forEach { media ->
            val isSelected = media == selected
            val name = stringResource(media.titleRes())
            val label = counts[media]?.let { "$name ($it)" } ?: name
            FilterChip(
                selected = isSelected,
                onClick = { onSelect(media) },
                label = { Text(label) },
                leadingIcon = {
                    Icon(
                        imageVector = media.icon(),
                        contentDescription = null,
                        modifier = Modifier.size(FilterChipDefaults.IconSize),
                    )
                },
                modifier = Modifier.height(36.dp),
                shape = CircleShape,
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                ),
                border = null,
            )
        }
    }
}

private fun LibraryMedia.titleRes(): StringResource = when (this) {
    LibraryMedia.ALL -> AYMR.strings.label_all
    LibraryMedia.ANIME -> AYMR.strings.label_anime
    LibraryMedia.MANGA -> AYMR.strings.label_manga
    LibraryMedia.NOVELS -> AYMR.strings.label_novels
}

private fun LibraryMedia.icon(): ImageVector = when (this) {
    LibraryMedia.ALL -> Icons.Outlined.Layers
    LibraryMedia.ANIME -> Icons.Outlined.PlayCircle
    LibraryMedia.MANGA, LibraryMedia.NOVELS -> Icons.Outlined.Book
}

@BoardWidthPreview
@Composable
private fun LibraryChipRowPreview() {
    TachiyomiPreviewTheme {
        Surface {
            LibraryChipRow(
                selected = LibraryMedia.ANIME,
                onSelect = {},
                showNovels = true,
                counts = mapOf(
                    LibraryMedia.ALL to 25,
                    LibraryMedia.ANIME to 12,
                    LibraryMedia.MANGA to 9,
                    LibraryMedia.NOVELS to 4,
                ),
            )
        }
    }
}
