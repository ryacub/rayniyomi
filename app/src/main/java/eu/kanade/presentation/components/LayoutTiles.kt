package eu.kanade.presentation.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.compose.AsyncImagePainter
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.i18n.stringResource

private val PictureShape = RoundedCornerShape(12.dp)
internal val LayoutTileVerticalPadding = 4.dp

// White has 3:1 on this band over any cover and over the empty box.
private val TitleBand = Color.Black.copy(alpha = 0.67f)

internal enum class LayoutPicture { COMPACT, COMFORTABLE, COVER_ONLY, LIST, CARD }

internal data class LayoutTile<T>(val value: T, val name: String, val picture: LayoutPicture)

/** One single choice of layout. The row scrolls sideways when the whole names do not fit. */
@Composable
internal fun <T> LayoutTiles(
    label: String,
    tiles: List<LayoutTile<T>>,
    selected: T,
    covers: List<Any?>,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier
            .fillMaxWidth()
            .selectableGroup()
            .semantics { contentDescription = label },
    ) {
        Layout(
            content = {
                tiles.forEach { tile ->
                    Tile(
                        tile = tile,
                        chosen = tile.value == selected,
                        covers = covers,
                        onClick = { if (tile.value != selected) onSelect(tile.value) },
                    )
                }
            },
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        ) { measurables, constraints ->
            val width = maxOf(
                constraints.minWidth / measurables.size,
                measurables.maxOf { it.minIntrinsicWidth(Constraints.Infinity) },
            )
            val placeables = measurables.map { it.measure(Constraints(minWidth = width, maxWidth = width)) }
            layout(width * placeables.size, placeables.maxOf { it.height }) {
                placeables.forEachIndexed { index, placeable -> placeable.placeRelative(index * width, 0) }
            }
        }
    }
}

@Composable
private fun <T> Tile(tile: LayoutTile<T>, chosen: Boolean, covers: List<Any?>, onClick: () -> Unit) {
    val colorScheme = MaterialTheme.colorScheme
    val interactionSource = remember { MutableInteractionSource() }
    val border = focusedBorder(interactionSource)
        ?: if (chosen) BorderStroke(2.dp, colorScheme.primary) else null
    Column(
        modifier = Modifier
            .selectable(
                selected = chosen,
                interactionSource = interactionSource,
                indication = null,
                role = Role.RadioButton,
                onClick = onClick,
            )
            .padding(horizontal = 2.dp, vertical = LayoutTileVerticalPadding),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            modifier = Modifier
                .size(width = 66.dp, height = 58.dp)
                .clip(PictureShape)
                .background(if (chosen) colorScheme.secondaryContainer else Color.Transparent)
                // Before the indication, so that the outline stays above the focus and press layers.
                .then(border?.let { Modifier.border(it, PictureShape) } ?: Modifier)
                .indication(interactionSource, LocalIndication.current),
            contentAlignment = Alignment.Center,
        ) {
            Picture(picture = tile.picture, covers = covers)
        }
        Text(
            text = tile.name,
            color = if (chosen) colorScheme.primary else colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.labelMedium,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun Picture(picture: LayoutPicture, covers: List<Any?>) {
    fun cover(index: Int): Any? = if (covers.isEmpty()) null else covers[index % covers.size]
    val colorScheme = MaterialTheme.colorScheme
    when (picture) {
        LayoutPicture.LIST -> Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            repeat(3) { index ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PlainCover(cover(index), Modifier.size(width = 10.dp, height = 12.dp))
                    Line(width = 28, color = colorScheme.onSurfaceVariant)
                }
            }
        }
        LayoutPicture.CARD -> Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            repeat(2) { index ->
                Column(
                    modifier = Modifier
                        .border(1.dp, colorScheme.outline, RoundedCornerShape(5.dp))
                        .padding(3.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    PlainCover(cover(index), Modifier.size(width = 17.dp, height = 23.dp))
                    Line(width = 17, color = colorScheme.onSurfaceVariant)
                    Line(width = 10, color = colorScheme.onSurfaceVariant)
                }
            }
        }
        LayoutPicture.COMPACT, LayoutPicture.COMFORTABLE, LayoutPicture.COVER_ONLY -> Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            repeat(2) { index ->
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Box(contentAlignment = Alignment.BottomCenter) {
                        PlainCover(cover(index), Modifier.size(width = 22.dp, height = 33.dp))
                        if (picture == LayoutPicture.COMPACT) {
                            Box(
                                modifier = Modifier.size(width = 22.dp, height = 9.dp).background(TitleBand),
                                contentAlignment = Alignment.Center,
                            ) {
                                Line(width = 14, color = Color.White)
                            }
                        }
                    }
                    if (picture == LayoutPicture.COMFORTABLE) {
                        Line(width = 14, color = colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun Line(width: Int, color: Color) {
    Box(Modifier.size(width = width.dp, height = 3.dp).background(color))
}

/** A cover over a neutral box, which stays when there is no picture or the load fails. */
@Composable
internal fun PlainCover(
    data: Any?,
    modifier: Modifier = Modifier,
    onState: ((AsyncImagePainter.State) -> Unit)? = null,
) {
    Box(modifier.background(MaterialTheme.colorScheme.surfaceContainerHighest)) {
        AsyncImage(
            model = data,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            onState = onState,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@PreviewLightDark
@Composable
private fun LayoutTilesPreview() {
    TachiyomiPreviewTheme {
        Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
            LayoutTiles(
                label = stringResource(MR.strings.action_display_mode),
                tiles = listOf(
                    LayoutTile(0, stringResource(AYMR.strings.entry_sheet_layout_compact), LayoutPicture.COMPACT),
                    LayoutTile(
                        1,
                        stringResource(AYMR.strings.entry_sheet_layout_comfortable),
                        LayoutPicture.COMFORTABLE,
                    ),
                    LayoutTile(
                        2,
                        stringResource(AYMR.strings.entry_sheet_layout_cover_only),
                        LayoutPicture.COVER_ONLY,
                    ),
                    LayoutTile(3, stringResource(MR.strings.action_display_list), LayoutPicture.LIST),
                ),
                selected = 0,
                covers = emptyList(),
                onSelect = {},
                modifier = Modifier.padding(12.dp),
            )
        }
    }
}
