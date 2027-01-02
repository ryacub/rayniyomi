package eu.kanade.presentation.entries.components

import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import dev.icerock.moko.resources.StringResource
import eu.kanade.presentation.components.SortAndFilterButtons
import eu.kanade.presentation.components.toolsRowSoftEdge
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import tachiyomi.i18n.aniyomi.AYMR
import kotlin.math.max
import kotlin.math.roundToInt

internal fun entrySortShortName(kind: EntrySortKind): StringResource = when (kind) {
    EntrySortKind.NUMBER -> AYMR.strings.entry_tools_sort_number
    EntrySortKind.DATE -> AYMR.strings.entry_sheet_sort_upload_date
    EntrySortKind.SOURCE -> AYMR.strings.entry_sheet_sort_source
    EntrySortKind.NAME -> AYMR.strings.entry_sheet_sort_name
}

internal fun seasonSortShortName(kind: SeasonSortKind): StringResource = when (kind) {
    SeasonSortKind.NUMBER -> AYMR.strings.entry_tools_sort_number
    SeasonSortKind.UPLOAD -> AYMR.strings.entry_sheet_sort_upload_date
    SeasonSortKind.SOURCE -> AYMR.strings.entry_sheet_sort_source
    SeasonSortKind.NAME -> AYMR.strings.entry_sheet_sort_name
    SeasonSortKind.UNSEEN -> AYMR.strings.action_display_unseen_badge
    SeasonSortKind.LAST_SEEN -> AYMR.strings.action_sort_last_seen
    SeasonSortKind.FETCHED -> AYMR.strings.action_sort_episode_fetch_date
}

internal fun toolsRowShift(naturalTop: Int, toolbarBottom: Int): Int = max(0, toolbarBottom - naturalTop)

@Stable
internal class EntryToolsRowState(initialRowHeight: Int) {
    var rowTop: Int by mutableIntStateOf(Int.MAX_VALUE)
    var isPinned: Boolean by mutableStateOf(false)
    var rowHeight: Int by mutableIntStateOf(initialRowHeight)
    var hasFocus: Boolean by mutableStateOf(false)
}

@Composable
internal fun rememberEntryToolsRowState(): EntryToolsRowState {
    val initialRowHeight = with(LocalDensity.current) { 48.dp.roundToPx() }
    return remember { EntryToolsRowState(initialRowHeight) }
}

@Composable
internal fun EntryToolsRow(
    sortName: String,
    activeFilterCount: Int,
    enabled: Boolean,
    hasItems: Boolean,
    toolbarBottom: Dp,
    state: EntryToolsRowState,
    onClickSort: () -> Unit,
    onClickFilter: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val toolbarBottomPx = with(density) { toolbarBottom.toPx() }
    DisposableEffect(state) {
        onDispose {
            state.rowTop = Int.MAX_VALUE
            state.isPinned = false
            state.hasFocus = false
        }
    }
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .zIndex(1f)
            .layout { measurable, constraints ->
                val placeable = measurable.measure(constraints)
                layout(placeable.width, placeable.height) {
                    val top = coordinates?.positionInParent()?.y?.roundToInt()
                    val shift = if (top == null) 0 else toolsRowShift(top, toolbarBottomPx.roundToInt())
                    if (top != null) {
                        state.rowTop = top + shift
                        state.isPinned = shift > 0
                    }
                    placeable.place(0, shift)
                }
            }
            .onSizeChanged { state.rowHeight = it.height }
            .onFocusChanged { state.hasFocus = it.hasFocus }
            .toolsRowSoftEdge(MaterialTheme.colorScheme.surface) { state.isPinned && hasItems },
        color = MaterialTheme.colorScheme.surface,
    ) {
        SortAndFilterButtons(
            sortLabel = sortName,
            activeFilterCount = activeFilterCount,
            onClickSort = onClickSort,
            onClickFilter = onClickFilter,
            modifier = Modifier.padding(horizontal = 16.dp),
            enabled = enabled,
        )
    }
}

@Composable
internal fun ToolsRowFocusScroll(
    enabled: Boolean,
    toolbarBottom: Dp,
    state: EntryToolsRowState,
    content: @Composable (outerSpec: BringIntoViewSpec) -> Unit,
) {
    val outerSpec = LocalBringIntoViewSpec.current
    if (!enabled) {
        content(outerSpec)
        return
    }
    val toolbarBottomPx = with(LocalDensity.current) { toolbarBottom.toPx() }
    val inset = toolbarBottomPx + if (state.hasFocus) 0f else state.rowHeight.toFloat()
    val spec = remember(outerSpec, inset) {
        object : BringIntoViewSpec {
            override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float =
                outerSpec.calculateScrollDistance(offset - inset, size, containerSize - inset)
        }
    }
    CompositionLocalProvider(LocalBringIntoViewSpec provides spec) {
        content(outerSpec)
    }
}

@PreviewLightDark
@Composable
private fun EntryToolsRowClearPreview() {
    TachiyomiPreviewTheme {
        Surface {
            EntryToolsRow(
                sortName = "Number",
                activeFilterCount = 0,
                enabled = true,
                hasItems = true,
                toolbarBottom = 0.dp,
                state = rememberEntryToolsRowState(),
                onClickSort = {},
                onClickFilter = {},
            )
        }
    }
}

@PreviewLightDark
@Composable
private fun EntryToolsRowFilteredPreview() {
    TachiyomiPreviewTheme {
        Surface {
            EntryToolsRow(
                sortName = "Upload date",
                activeFilterCount = 2,
                enabled = true,
                hasItems = true,
                toolbarBottom = 0.dp,
                state = rememberEntryToolsRowState(),
                onClickSort = {},
                onClickFilter = {},
            )
        }
    }
}

@PreviewLightDark
@Composable
private fun EntryToolsRowDisabledPreview() {
    TachiyomiPreviewTheme {
        Surface {
            EntryToolsRow(
                sortName = "Number",
                activeFilterCount = 2,
                enabled = false,
                hasItems = true,
                toolbarBottom = 0.dp,
                state = rememberEntryToolsRowState(),
                onClickSort = {},
                onClickFilter = {},
            )
        }
    }
}

@PreviewLightDark
@Composable
private fun EntryToolsRowLargeTextPreview() {
    TachiyomiPreviewTheme {
        Surface {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = 2f)) {
                Box(modifier = Modifier.width(320.dp)) {
                    EntryToolsRow(
                        sortName = "Episode fetch date",
                        activeFilterCount = 2,
                        enabled = true,
                        hasItems = true,
                        toolbarBottom = 0.dp,
                        state = rememberEntryToolsRowState(),
                        onClickSort = {},
                        onClickFilter = {},
                    )
                }
            }
        }
    }
}
