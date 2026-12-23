package eu.kanade.presentation.theme

import androidx.compose.ui.graphics.Color
import eu.kanade.presentation.theme.colorscheme.ApprovedPalette
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class PairedColorTest {

    @Test
    fun `a pair at or above the limit gives the paired color`() {
        assertEquals(Color.White, pairedColorOrNull(fill = Color(0xFF767676), paired = Color.White))
    }

    @Test
    fun `a pair under the limit gives null`() {
        assertNull(pairedColorOrNull(fill = Color(0xFF777777), paired = Color.White))
    }

    @Test
    fun `both fills of the approved palettes give the paired color`() {
        ApprovedPalette.entries.forEach { palette ->
            listOf("secondaryContainer", "primaryContainer").forEach { fillRole ->
                val paired = Color(palette.roles.getValue("on${fillRole.replaceFirstChar(Char::uppercase)}"))
                val fill = Color(palette.roles.getValue(fillRole))

                assertEquals(paired, pairedColorOrNull(fill, paired), "${palette.name} $fillRole")
            }
        }
    }

    @Test
    fun `known older pairs give null`() {
        assertNull(pairedColorOrNull(fill = Color(0xFF66183C), paired = Color(0xFFF02475)))
        assertNull(pairedColorOrNull(fill = Color(0xFFF38020), paired = Color(0xFFEFF2F5)))
    }
}
