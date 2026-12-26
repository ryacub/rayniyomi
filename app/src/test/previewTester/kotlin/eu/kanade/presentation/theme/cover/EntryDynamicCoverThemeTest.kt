package eu.kanade.presentation.theme.cover

import android.app.Application
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.intercept.Interceptor
import coil3.request.ErrorResult
import eu.kanade.domain.ui.model.AppTheme
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.IOException
import java.util.concurrent.CopyOnWriteArrayList

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class EntryDynamicCoverThemeTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val context: Application = ApplicationProvider.getApplicationContext()

    @Test
    fun `stored hue sets primary in the first composition`() {
        CoverThemePaletteService.clearHueCache()
        CoverThemePaletteService.putHue("stored", 220f)
        val observed = CopyOnWriteArrayList<Color>()
        lateinit var appScheme: ColorScheme

        composeRule.setContent {
            TachiyomiPreviewTheme(appTheme = AppTheme.DEFAULT) {
                appScheme = MaterialTheme.colorScheme
                EntryDynamicCoverTheme(
                    enabled = true,
                    coverData = "cover",
                    cacheKey = "stored",
                    strongestHue = true,
                ) { observed += MaterialTheme.colorScheme.primary }
            }
        }
        composeRule.runOnIdle {
            assertEquals(StrongestHuePalette.colorScheme(220f, false, false, appScheme).primary, observed.first())
        }
    }

    @Test
    fun `new cover key clears the old hue while its image load fails`() {
        CoverThemePaletteService.clearHueCache()
        CoverThemePaletteService.putHue("first", 220f)
        val requests = CopyOnWriteArrayList<Any>()
        SingletonImageLoader.setUnsafe(
            ImageLoader.Builder(context)
                .components {
                    add(
                        Interceptor { chain ->
                            requests += chain.request.data
                            ErrorResult(null, chain.request, IOException("recorded"))
                        },
                    )
                }
                .build(),
        )
        var key by mutableStateOf("first")
        val observed = CopyOnWriteArrayList<Color>()
        lateinit var appScheme: ColorScheme

        composeRule.setContent {
            TachiyomiPreviewTheme(appTheme = AppTheme.DEFAULT) {
                appScheme = MaterialTheme.colorScheme
                EntryDynamicCoverTheme(
                    enabled = true,
                    coverData = key,
                    cacheKey = key,
                    strongestHue = true,
                ) { observed += MaterialTheme.colorScheme.primary }
            }
        }
        composeRule.runOnIdle { assertEquals(StrongestHuePalette.colorScheme(220f, false, false, appScheme).primary, observed.first()) }
        composeRule.runOnIdle { key = "second" }
        composeRule.waitForIdle()
        composeRule.runOnIdle {
            assertEquals(appScheme.primary, observed.last())
            assertEquals(listOf<Any>("second"), requests.toList())
        }
    }
}
