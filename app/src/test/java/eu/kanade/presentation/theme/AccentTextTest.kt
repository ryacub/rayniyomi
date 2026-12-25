package eu.kanade.presentation.theme

import android.content.Context
import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.domain.ui.model.AppTheme
import eu.kanade.presentation.theme.colorscheme.contrastRatio
import io.mockk.mockk
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class AccentTextTest {

    private val context: Context = mockk(relaxed = true)
    private val staticThemes = AppTheme.entries.filter {
        it.titleRes != null && it != AppTheme.CUSTOM && it != AppTheme.MONET
    }

    @Test
    fun `accent text is readable in every static theme and mode`() {
        assertEquals(18, staticThemes.size)

        assertEquals(emptyList<String>(), unreadable(0.7f) { fill() })
    }

    @Test
    fun `pure accent text is readable on the card in every static theme and mode`() {
        assertEquals(emptyList<String>(), unreadable(1f) { surfaceContainer })
    }

    @Test
    fun `default theme keeps pure primary on the card`() {
        listOf(false, true).forEach { isDark ->
            val scheme = scheme(AppTheme.DEFAULT, isDark)
            assertEquals(scheme.primary, scheme.accentTextOn(scheme.surfaceContainer, 1f))
        }
    }

    private fun unreadable(primaryShare: Float, background: ColorScheme.() -> Color): List<String> =
        staticThemes.flatMap { theme ->
            listOf(
                "$theme light" to scheme(theme, isDark = false),
                "$theme dark" to scheme(theme, isDark = true),
                "$theme amoled" to scheme(theme, isDark = true, isAmoled = true),
            )
        }.mapNotNull { (name, scheme) ->
            val backgroundColor = scheme.background()
            val ratio = contrastRatio(backgroundColor, scheme.accentTextOn(backgroundColor, primaryShare))
            "$name $ratio".takeIf { ratio < 4.5 }
        }

    @Test
    fun `default theme keeps the 70 percent mix`() {
        listOf(false, true).forEach { isDark ->
            val scheme = scheme(AppTheme.DEFAULT, isDark)
            assertEquals(scheme.mix(0.7f), scheme.accentTextOn(scheme.fill(), 0.7f))
        }
    }

    @Test
    fun `doom light keeps the 70 percent mix`() {
        val scheme = scheme(AppTheme.DOOM, isDark = false)
        assertEquals(scheme.mix(0.7f), scheme.accentTextOn(scheme.fill(), 0.7f))
    }

    @Test
    fun `themes that miss at 70 percent use the highest readable share`() {
        val shares = mapOf(AppTheme.CLOUDFLARE to 0.55f, AppTheme.NORD to 0.55f)
        shares.forEach { (theme, share) ->
            val scheme = scheme(theme, isDark = false)
            assertEquals(scheme.mix(share), scheme.accentTextOn(scheme.fill(), 0.7f), theme.name)
        }
    }

    @Test
    fun `accent text is onSurface when no share is readable`() {
        val scheme = scheme(AppTheme.DEFAULT, isDark = false)
        assertEquals(scheme.onSurface, scheme.accentTextOn(scheme.onSurface, 0.7f))
    }

    private fun scheme(theme: AppTheme, isDark: Boolean, isAmoled: Boolean = false): ColorScheme =
        resolveBaseColorScheme(theme, UiPreferences.CUSTOM_THEME_ACCENT_SEED_UNSET, context)
            .getColorScheme(isDark, isAmoled)

    private fun ColorScheme.fill(): Color = primary.copy(alpha = 0.17f).compositeOver(surface)

    private fun ColorScheme.mix(share: Float): Color = primary.copy(alpha = share).compositeOver(onSurface)
}
