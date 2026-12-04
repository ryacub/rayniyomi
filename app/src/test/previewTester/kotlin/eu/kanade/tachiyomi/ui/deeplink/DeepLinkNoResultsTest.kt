package eu.kanade.tachiyomi.ui.deeplink

import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = android.app.Application::class, sdk = [28])
class DeepLinkNoResultsTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun theNoResultsCallbackRunsOnceAcrossRecompositions() {
        var calls = 0
        var frame by mutableIntStateOf(0)

        composeRule.setContent {
            Text("frame $frame")
            DeepLinkNoResults(
                onNoResults = {
                    calls++
                    frame
                },
            )
        }
        repeat(3) {
            frame++
            composeRule.waitForIdle()
        }

        assertEquals(1, calls)
    }
}
