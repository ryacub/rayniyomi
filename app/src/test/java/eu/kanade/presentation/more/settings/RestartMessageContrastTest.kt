package eu.kanade.presentation.more.settings

import android.content.Context
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.domain.ui.model.AppTheme
import eu.kanade.presentation.theme.colorscheme.contrastRatio
import eu.kanade.presentation.theme.resolveBaseColorScheme
import io.mockk.mockk
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class RestartMessageContrastTest {

    private val context: Context = mockk(relaxed = true)
    private val staticThemes = AppTheme.entries.filter {
        it.titleRes != null && it != AppTheme.CUSTOM && it != AppTheme.MONET
    }

    @Test
    fun `restart message action is readable in every static theme`() {
        val ratios = staticThemes.flatMap { theme ->
            val colors = resolveBaseColorScheme(theme, UiPreferences.CUSTOM_THEME_ACCENT_SEED_UNSET, context)
            listOf(
                "$theme light" to colors.getColorScheme(isDark = false, isAmoled = false),
                "$theme dark" to colors.getColorScheme(isDark = true, isAmoled = false),
                "$theme amoled" to colors.getColorScheme(isDark = true, isAmoled = true),
            )
        }.map { (name, scheme) -> name to contrastRatio(scheme.inverseSurface, scheme.restartActionColor) }

        val (lowestName, lowestRatio) = ratios.minBy { it.second }
        println("Restart message action, lowest contrast: $lowestName $lowestRatio")

        val unreadable = ratios.filter { it.second < 4.5 }.map { (name, ratio) -> "$name $ratio" }
        assertEquals(emptyList<String>(), unreadable)
    }
}
