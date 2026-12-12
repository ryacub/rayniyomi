package eu.kanade.presentation.library.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import dev.icerock.moko.resources.StringResource
import eu.kanade.presentation.components.MediaChip
import eu.kanade.presentation.components.MediaChipRow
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
    MediaChipRow(
        chips = medias.map { media ->
            MediaChip(
                value = media,
                label = stringResource(media.titleRes()),
                icon = media.icon(),
                count = counts[media],
            )
        },
        selected = selected,
        onSelect = onSelect,
        modifier = modifier,
    )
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
