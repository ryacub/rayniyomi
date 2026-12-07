package xyz.rayniyomi.plugin.lightnovel.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import xyz.rayniyomi.plugin.lightnovel.theme.CoverAccentTheme

@RunWith(AndroidJUnit4::class)
class AccentColorsTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun tokensMapOntoEveryAccentColor() {
        val tokens = CoverAccentTheme.tokensFor(seed = 0xFF3366CC.toInt(), darkMode = false)
        lateinit var colors: AccentColors
        rule.setContent {
            PluginTheme(darkTheme = false) {
                colors = accentColors(tokens)
            }
        }
        rule.waitForIdle()

        assertEquals(Color(tokens.accent), colors.button.containerColor)
        assertEquals(Color(tokens.onAccent), colors.button.contentColor)
        assertEquals(Color(tokens.accent), colors.progress)
        assertEquals(Color(tokens.track), colors.track)
        assertEquals(Color(tokens.surface), colors.surface)
        assertEquals(Color(tokens.onSurface), colors.onSurface)
        assertEquals(Color(tokens.accent), colors.label)
    }
}
