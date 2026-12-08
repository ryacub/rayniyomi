package eu.kanade.presentation.library.all

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.rememberScrollableState
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import kotlin.math.roundToInt

private class HeaderScrollState {
    var height by mutableFloatStateOf(0f)
    var offset by mutableFloatStateOf(0f)

    fun moveBy(delta: Float): Float {
        val next = (offset + delta).coerceIn(-height, 0f)
        val used = next - offset
        offset = next
        return used
    }

    val connection = object : NestedScrollConnection {
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
            if (available.y >= 0f) return Offset.Zero
            return Offset(0f, moveBy(available.y))
        }

        override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
            if (available.y <= 0f) return Offset.Zero
            return Offset(0f, moveBy(available.y))
        }
    }
}

@Composable
fun CollapsingHeaderColumn(
    header: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val scroll = remember { HeaderScrollState() }
    val headerDrag = rememberScrollableState(scroll::moveBy)
    Column(modifier = modifier.nestedScroll(scroll.connection)) {
        Column(
            modifier = Modifier
                .scrollable(headerDrag, Orientation.Vertical)
                .clipToBounds()
                .layout { measurable, constraints ->
                    val placeable = measurable.measure(constraints.copy(maxHeight = Constraints.Infinity))
                    scroll.height = placeable.height.toFloat()
                    val offset = scroll.offset.coerceIn(-scroll.height, 0f).roundToInt()
                    layout(placeable.width, (placeable.height + offset).coerceAtLeast(0)) {
                        placeable.placeRelative(0, offset)
                    }
                },
        ) {
            header()
        }
        content()
    }
}
