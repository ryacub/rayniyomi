package eu.kanade.presentation.browse

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import eu.kanade.presentation.theme.colorscheme.TachiyomiColorScheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ObsoleteExtensionBannerAndroidTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun bannerFillIsErrorContainerInLightTheme() {
        assertBannerFillIsErrorContainer(isDark = false)
    }

    @Test
    fun bannerFillIsErrorContainerInDarkTheme() {
        assertBannerFillIsErrorContainer(isDark = true)
    }

    private fun assertBannerFillIsErrorContainer(isDark: Boolean) {
        val colorScheme = TachiyomiColorScheme.getColorScheme(isDark = isDark, isAmoled = false)
        composeRule.setContent {
            MaterialTheme(colorScheme = colorScheme) {
                ObsoleteExtensionBanner(modifier = Modifier.testTag(BANNER_TAG))
            }
        }

        val pixels = composeRule.onNodeWithTag(BANNER_TAG).captureToImage().toPixelMap()
        // Horizontal centre, halfway into the 16 dp top padding: above the centred text and
        // far from the 16 dp rounded corners.
        val x = pixels.width / 2
        val y = with(composeRule.density) { SAMPLE_Y.roundToPx() }

        assertEquals(colorScheme.errorContainer, pixels[x, y])
    }

    private companion object {
        const val BANNER_TAG = "obsolete-extension-banner"
        val SAMPLE_Y = 8.dp
    }
}
