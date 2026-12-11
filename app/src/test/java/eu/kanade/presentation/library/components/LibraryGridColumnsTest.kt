package eu.kanade.presentation.library.components

import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class LibraryGridColumnsTest {

    private fun adaptiveColumns(widthDp: Int): Int {
        val sidePadding = 8 + 8
        val spacing = 4
        return with(GridCells.Adaptive(128.dp)) {
            Density(1f).calculateCrossAxisCellSizes(availableSize = widthDp - sidePadding, spacing = spacing).size
        }
    }

    @Test
    fun `auto columns match the adaptive library grid at 360 dp`() {
        assertEquals(adaptiveColumns(360), libraryGridAutoColumns(360))
        assertEquals(2, libraryGridAutoColumns(360))
    }

    @Test
    fun `auto columns match the adaptive library grid at 411 dp`() {
        assertEquals(adaptiveColumns(411), libraryGridAutoColumns(411))
        assertEquals(3, libraryGridAutoColumns(411))
    }

    @Test
    fun `auto columns match the adaptive library grid across widths`() {
        (100..900 step 7).forEach { assertEquals(adaptiveColumns(it), libraryGridAutoColumns(it), "width $it") }
    }
}
