package eu.kanade.tachiyomi.ui.player.controls.components

import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import eu.kanade.presentation.theme.colorscheme.ApprovedPalette
import eu.kanade.presentation.theme.colorscheme.contrastRatio
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ReadAheadColorTest {

    @Test
    fun `the loaded part is 65 percent primary over the track`() {
        val colors = lightColorScheme(primary = Color.Black, background = Color.White)

        assertEquals(Color(0xFF595959), colors.readAheadColor())
    }

    @Test
    fun `the loaded part is visible in the approved palettes`() {
        ApprovedPalette.entries.forEach { palette ->
            val background = Color(palette.roles.getValue("background"))
            val colors = lightColorScheme(
                primary = Color(palette.roles.getValue("primary")),
                background = background,
            )

            val ratio = contrastRatio(background, colors.readAheadColor())

            assertTrue(ratio >= 3, "${palette.name} $ratio")
        }
    }
}
