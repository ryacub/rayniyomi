package eu.kanade.presentation.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImagePainter
import eu.kanade.presentation.entries.components.withClearBadges
import eu.kanade.presentation.library.components.DownloadsBadge
import eu.kanade.presentation.library.components.UnviewedBadge
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.components.BadgeGroup
import tachiyomi.presentation.core.i18n.stringResource

private const val STACK_FONT_SCALE = 1.3f

/** A cover as the library shows it, with the given badges. It takes no taps. */
@Composable
internal fun CoverCard(
    cover: Any?,
    modifier: Modifier = Modifier,
    width: Dp = 104.dp,
    height: Dp = 140.dp,
    shape: Shape = MaterialTheme.shapes.medium,
    startBadges: (@Composable RowScope.() -> Unit)? = null,
    endBadges: (@Composable RowScope.() -> Unit)? = null,
    action: (@Composable () -> Unit)? = null,
) {
    val colorScheme = MaterialTheme.colorScheme
    var coverMissing by remember { mutableStateOf(false) }
    Box(
        modifier
            .size(width = width, height = height)
            .clip(shape)
            .semantics(mergeDescendants = true) {},
    ) {
        PlainCover(
            data = cover,
            modifier = Modifier.fillMaxSize(),
            onState = { state ->
                coverMissing = state is AsyncImagePainter.State.Error
            },
        )
        // Only the empty box changes the badge colors. On a real cover they match the library.
        MaterialTheme(colorScheme = if (coverMissing) colorScheme.withClearBadges() else colorScheme) {
            TopBadges(startBadges, endBadges)
        }
        action?.let {
            Box(Modifier.align(Alignment.BottomEnd).padding(6.dp)) { it() }
        }
    }
}

/** Puts the end badges below the start badges when one line cannot hold both. */
@Composable
private fun TopBadges(
    startBadges: (@Composable RowScope.() -> Unit)?,
    endBadges: (@Composable RowScope.() -> Unit)?,
) {
    Layout(
        content = {
            Box { startBadges?.let { BadgeGroup(content = it) } }
            Box { endBadges?.let { BadgeGroup(content = it) } }
        },
        modifier = Modifier.fillMaxWidth().padding(4.dp),
    ) { (start, end), constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val startPlaceable = start.measure(loose)
        val endPlaceable = end.measure(loose)
        val endY = if (startPlaceable.width + endPlaceable.width > constraints.maxWidth) {
            startPlaceable.height + 2.dp.roundToPx()
        } else {
            0
        }
        layout(constraints.maxWidth, maxOf(startPlaceable.height, endY + endPlaceable.height)) {
            startPlaceable.placeRelative(0, 0)
            endPlaceable.placeRelative(constraints.maxWidth - endPlaceable.width, endY)
        }
    }
}

/** Gives a badge on the card a name for screen readers. */
@Composable
internal fun CoverCardMark(name: String, content: @Composable () -> Unit) {
    Box(Modifier.semantics { contentDescription = name }) { content() }
}

/** Puts the rows beside the card, or below it when the text is large or a word does not fit. */
@Composable
internal fun CoverCardRow(
    modifier: Modifier = Modifier,
    card: @Composable () -> Unit,
    rows: @Composable ColumnScope.() -> Unit,
) {
    Layout(
        content = {
            Box { card() }
            Column(content = rows)
        },
        modifier = modifier.fillMaxWidth(),
    ) { (cardMeasurable, rowsMeasurable), constraints ->
        val gap = 12.dp.roundToPx()
        val width = constraints.maxWidth
        val cardPlaceable = cardMeasurable.measure(Constraints(maxWidth = width))
        val free = (width - cardPlaceable.width - gap).coerceAtLeast(0)
        val below = fontScale >= STACK_FONT_SCALE ||
            rowsMeasurable.minIntrinsicWidth(Constraints.Infinity) > free
        val rowsWidth = if (below) width else free
        val rowsPlaceable = rowsMeasurable.measure(Constraints(minWidth = rowsWidth, maxWidth = rowsWidth))
        if (below) {
            val rowsY = cardPlaceable.height + gap
            layout(width, rowsY + rowsPlaceable.height) {
                cardPlaceable.placeRelative((width - cardPlaceable.width) / 2, 0)
                rowsPlaceable.placeRelative(0, rowsY)
            }
        } else {
            val height = maxOf(cardPlaceable.height, rowsPlaceable.height)
            layout(width, height) {
                cardPlaceable.placeRelative(0, (height - cardPlaceable.height) / 2)
                rowsPlaceable.placeRelative(cardPlaceable.width + gap, (height - rowsPlaceable.height) / 2)
            }
        }
    }
}

@PreviewLightDark
@Composable
private fun CoverCardPreview() {
    TachiyomiPreviewTheme {
        Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
            CoverCardRow(
                modifier = Modifier.padding(12.dp),
                card = {
                    CoverCard(
                        cover = null,
                        startBadges = {
                            DownloadsBadge(3)
                            UnviewedBadge(12)
                        },
                    )
                },
            ) {
                listOf(
                    stringResource(MR.strings.label_downloaded),
                    stringResource(AYMR.strings.action_filter_unseen),
                    stringResource(MR.strings.action_display_local_badge),
                    stringResource(MR.strings.action_display_language_badge),
                    stringResource(AYMR.strings.entry_sheet_continue_button),
                ).forEach { name ->
                    SheetSwitchRow(
                        name = name,
                        icon = null,
                        checked = true,
                        onToggle = {},
                        modifier = Modifier.fillMaxWidth(),
                        minHeight = 48.dp,
                    )
                }
            }
        }
    }
}
