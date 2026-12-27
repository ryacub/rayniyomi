package eu.kanade.presentation.theme.colorscheme

import android.content.Context
import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.compositeOver
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.domain.ui.model.AppTheme
import eu.kanade.presentation.theme.resolveBaseColorScheme
import io.mockk.mockk
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.util.Locale

class SelectedColorContrastTest {

    private val context: Context = mockk(relaxed = true)

    private val staticSchemes: List<Pair<String, BaseColorScheme>> = AppTheme.entries
        .filterNot { it == AppTheme.CUSTOM || it == AppTheme.MONET }
        .map { it.name to resolveBaseColorScheme(it, UiPreferences.CUSTOM_THEME_ACCENT_SEED_UNSET, context) }
        .distinctBy { (_, scheme) -> scheme }

    @Test
    fun `text on the selected color is readable in every static theme and mode`() {
        assertEquals(18, staticSchemes.size)

        val unreadable = staticSchemes.flatMap { (name, scheme) ->
            listOf("$name light" to scheme.lightScheme, "$name dark" to scheme.darkScheme)
        }.mapNotNull { (name, scheme) ->
            "$name ${scheme.ratioText()}".takeIf { scheme.selectedRatio() < 4.5 }
        }

        assertEquals(emptyList<String>(), unreadable)
    }

    @Test
    fun `the default theme keeps its selected color contrast`() {
        assertEquals("13.28", TachiyomiColorScheme.lightScheme.ratioText())
        assertEquals("7.22", TachiyomiColorScheme.darkScheme.ratioText())
    }

    @Test
    fun `unselected chip text is readable on every static theme surface`() {
        val unreadable = staticSchemes.flatMap { (name, scheme) ->
            listOf(
                "light" to scheme.getColorScheme(isDark = false, isAmoled = false),
                "dark" to scheme.getColorScheme(isDark = true, isAmoled = false),
                "amoled" to scheme.getColorScheme(isDark = true, isAmoled = true),
            ).flatMap { (mode, colors) ->
                listOf(
                    "surface" to colors.surface,
                    "background" to colors.background,
                    "surfaceContainerHighest" to colors.surfaceContainerHighest,
                ).mapNotNull { (surface, background) ->
                    val contrast = contrastRatio(background, colors.onSurfaceVariant.compositeOver(background))
                    "$name $mode $surface $contrast".takeIf {
                        contrast < 4.5
                    }
                }
            }
        }

        assertEquals(emptyList<String>(), unreadable)
    }

    @Test
    fun `library tool pill text is readable in every static theme mode`() {
        val unreadable = staticSchemes.flatMap { (name, scheme) ->
            listOf(
                "light" to scheme.getColorScheme(isDark = false, isAmoled = false),
                "dark" to scheme.getColorScheme(isDark = true, isAmoled = false),
                "amoled" to scheme.getColorScheme(isDark = true, isAmoled = true),
            ).flatMap { (mode, colors) ->
                listOf(
                    "sort" to (colors.onSurface to colors.surface),
                    "inactive filter" to (colors.onSurface to colors.surface),
                    "active filter" to (colors.onSecondaryContainer to colors.secondaryContainer),
                ).mapNotNull { (label, pair) ->
                    val (foreground, background) = pair
                    val contrast = contrastRatio(background, foreground.compositeOver(background))
                    "$name $mode $label $contrast".takeIf { contrast < 4.5 }
                }
            }
        }

        assertEquals(emptyList<String>(), unreadable)
    }

    private fun ColorScheme.selectedRatio(): Double = contrastRatio(secondaryContainer, onSecondaryContainer)

    private fun ColorScheme.ratioText(): String = "%.2f".format(Locale.ROOT, selectedRatio())
}
