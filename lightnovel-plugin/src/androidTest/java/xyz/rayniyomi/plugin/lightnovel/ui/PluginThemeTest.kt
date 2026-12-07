package xyz.rayniyomi.plugin.lightnovel.ui

import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PluginThemeTest {
    @get:Rule
    val rule = createComposeRule()

    private fun contentColorIn(darkTheme: Boolean): Color {
        var color = Color.Unspecified
        rule.setContent {
            PluginTheme(darkTheme = darkTheme) {
                color = LocalContentColor.current
            }
        }
        rule.waitForIdle()
        return color
    }

    @Test
    fun darkThemeUsesLightContentColor() {
        assertEquals(darkColorScheme().onBackground, contentColorIn(darkTheme = true))
    }

    @Test
    fun lightThemeUsesDarkContentColor() {
        assertEquals(lightColorScheme().onBackground, contentColorIn(darkTheme = false))
    }
}
