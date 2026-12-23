package eu.kanade.presentation.theme.colorscheme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.Locale

private const val MIN_TEXT_CONTRAST = 4.5

class DarkPageLightSchemeContrastTest {

    private data class TextPair(val name: String, val text: Color, val background: Color)

    @Test
    fun `Doom text is readable on the page and on cards in light mode`() {
        assertEquals(emptyList<String>(), unreadablePairs(DoomColorScheme))
    }

    @Test
    fun `Matrix text is readable on the page and on cards in light mode`() {
        assertEquals(emptyList<String>(), unreadablePairs(MatrixColorScheme))
    }

    @Test
    fun `Matrix badge text is readable in light mode`() {
        val scheme = MatrixColorScheme.getColorScheme(isDark = false, isAmoled = false)
        assertTrue(contrastRatio(scheme.tertiary, scheme.onTertiary) >= MIN_TEXT_CONTRAST)
    }

    private fun unreadablePairs(theme: BaseColorScheme): List<String> {
        val scheme = theme.getColorScheme(isDark = false, isAmoled = false)
        return textPairs(scheme).mapNotNull { (name, text, background) ->
            val ratio = contrastRatio(background, text.compositeOver(background))
            "$name ${"%.2f".format(Locale.ROOT, ratio)}".takeIf { ratio < MIN_TEXT_CONTRAST }
        }
    }

    private fun textPairs(scheme: ColorScheme): List<TextPair> {
        val backgrounds = mapOf(
            "surface" to scheme.surface,
            "surfaceContainerLowest" to scheme.surfaceContainerLowest,
            "surfaceContainerLow" to scheme.surfaceContainerLow,
            "surfaceContainer" to scheme.surfaceContainer,
            "surfaceContainerHigh" to scheme.surfaceContainerHigh,
            "surfaceContainerHighest" to scheme.surfaceContainerHighest,
        )
        val bodyText = backgrounds.flatMap { (name, background) ->
            listOf(
                TextPair("onSurface on $name", scheme.onSurface, background),
                TextPair("onSurfaceVariant on $name", scheme.onSurfaceVariant, background),
                TextPair("tertiary on $name", scheme.tertiary, background),
            )
        }
        val errorText = listOf("surface", "surfaceContainer").map { name ->
            TextPair("error on $name", scheme.error, backgrounds.getValue(name))
        }
        return bodyText + errorText
    }
}
