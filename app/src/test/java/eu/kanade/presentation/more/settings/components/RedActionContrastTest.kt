package eu.kanade.presentation.more.settings.components

import android.content.Context
import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.domain.ui.model.AppTheme
import eu.kanade.presentation.theme.colorscheme.contrastRatio
import eu.kanade.presentation.theme.resolveBaseColorScheme
import io.mockk.mockk
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import kotlin.math.abs

class RedActionContrastTest {

    private val context: Context = mockk(relaxed = true)
    private val staticThemes = AppTheme.entries.filter {
        it.titleRes != null && it != AppTheme.CUSTOM && it != AppTheme.MONET
    }

    private data class Case(
        val theme: AppTheme,
        val mode: String,
        val background: String,
        val scheme: ColorScheme,
        val backgroundColor: Color,
    ) {
        val name = "$theme $mode $background"
    }

    @Test
    fun `red action text is readable on its fill`() {
        val unreadable = cases().mapNotNull { case ->
            val colors = case.scheme.redActionColors(case.backgroundColor)
            val ratio = contrastRatio(colors.fill, colors.text)
            "${case.name} $ratio".takeIf { ratio < 4.5 }
        }

        assertEquals(emptyList<String>(), unreadable)
    }

    @Test
    fun `red action text keeps its share`() {
        val wrong = cases().mapNotNull { case ->
            val share = case.expectedShare()
            val expected = case.scheme.error.copy(alpha = share).compositeOver(case.scheme.onSurface)
            val actual = case.scheme.redActionColors(case.backgroundColor).text
            "${case.name} $actual".takeIf { !actual.isCloseTo(expected) }
        }

        assertEquals(emptyList<String>(), wrong)
    }

    private fun Case.expectedShare(): Float {
        val nordDarkOnContainer = theme == AppTheme.NORD && mode == "dark" && background == "surfaceContainer"
        return if (nordDarkOnContainer) 0.5f else 0.6f
    }

    private fun cases(): List<Case> = staticThemes.flatMap { theme ->
        listOf(
            "light" to scheme(theme, isDark = false),
            "dark" to scheme(theme, isDark = true),
            "amoled" to scheme(theme, isDark = true, isAmoled = true),
        ).flatMap { (mode, scheme) ->
            listOf(
                Case(theme, mode, "surface", scheme, scheme.surface),
                Case(theme, mode, "surfaceContainer", scheme, scheme.surfaceContainer),
            )
        }
    }

    private fun Color.isCloseTo(other: Color): Boolean {
        val tolerance = 1f / 255f
        return abs(red - other.red) <= tolerance &&
            abs(green - other.green) <= tolerance &&
            abs(blue - other.blue) <= tolerance
    }

    private fun scheme(theme: AppTheme, isDark: Boolean, isAmoled: Boolean = false): ColorScheme =
        resolveBaseColorScheme(theme, UiPreferences.CUSTOM_THEME_ACCENT_SEED_UNSET, context)
            .getColorScheme(isDark, isAmoled)
}
