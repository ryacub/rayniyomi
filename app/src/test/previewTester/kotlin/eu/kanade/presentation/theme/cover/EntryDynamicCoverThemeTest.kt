package eu.kanade.presentation.theme.cover

import android.app.Application
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Rect
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.asImage
import coil3.decode.DataSource
import coil3.intercept.Interceptor
import coil3.request.SuccessResult
import eu.kanade.domain.ui.model.AppTheme
import eu.kanade.presentation.entries.components.EntryActionRow
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import eu.kanade.presentation.toBitmap
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource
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
    fun `dark light and AMOLED changes reuse the cached hue`() {
        CoverThemePaletteService.clearHueCache()
        val blue = 0xFF0050FF.toInt()
        val bitmap = Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888).apply { eraseColor(blue) }
        val hue = requireNotNull(StrongestHuePalette.strongestHue(listOf(blue)))
        var isDark by mutableStateOf(false)
        var amoled by mutableStateOf(false)
        val observed = CopyOnWriteArrayList<ColorScheme>()
        lateinit var appScheme: ColorScheme
        val requests = CopyOnWriteArrayList<Any>()
        SingletonImageLoader.setUnsafe(
            ImageLoader.Builder(context)
                .components {
                    add(
                        Interceptor { chain ->
                            requests += chain.request.data
                            SuccessResult(bitmap.asImage(), chain.request, DataSource.MEMORY)
                        },
                    )
                }
                .build(),
        )

        composeRule.setContent {
            val configuration = Configuration(LocalConfiguration.current).apply {
                val night = if (isDark) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO
                uiMode = (uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or night
            }
            CompositionLocalProvider(LocalConfiguration provides configuration) {
                TachiyomiPreviewTheme(appTheme = AppTheme.DEFAULT, isAmoled = amoled) {
                    appScheme = MaterialTheme.colorScheme
                    EntryDynamicCoverTheme(
                        enabled = true,
                        coverData = "cover",
                        cacheKey = "mode-key",
                        strongestHue = true,
                        amoled = amoled,
                    ) { observed += MaterialTheme.colorScheme }
                }
            }
        }
        fun checkMode(dark: Boolean, black: Boolean) {
            composeRule.runOnIdle {
                val expected = StrongestHuePalette.colorScheme(hue, dark, black, appScheme)
                assertEquals(expected.primary, observed.last().primary)
                assertEquals(expected.surface, observed.last().surface)
                assertEquals(listOf("cover"), requests.toList())
            }
        }
        val light = StrongestHuePalette.colorScheme(hue, false, false, appScheme)
        composeRule.waitUntil(5000) { observed.lastOrNull()?.primary == light.primary }
        checkMode(false, false)
        composeRule.runOnIdle { isDark = true }
        checkMode(true, false)
        composeRule.runOnIdle { amoled = true }
        checkMode(true, true)
    }

    @Test
    fun `muted enabled action label uses opaque readable cover soft text`() {
        CoverThemePaletteService.clearHueCache()
        CoverThemePaletteService.putHue("label-key", 220f)
        lateinit var view: android.view.View
        lateinit var expectedLabel: String
        var expectedColor = Color.Unspecified

        composeRule.setContent {
            view = LocalView.current
            TachiyomiPreviewTheme(appTheme = AppTheme.DEFAULT) {
                EntryDynamicCoverTheme(
                    enabled = true,
                    coverData = "cover",
                    cacheKey = "label-key",
                    strongestHue = true,
                ) {
                    expectedLabel = stringResource(MR.strings.not_applicable)
                    expectedColor = MaterialTheme.colorScheme.onSurfaceVariant
                    EntryActionRow(
                        favorite = false,
                        libraryConfirmations = 0,
                        trackingCount = 0,
                        nextUpdate = null,
                        isUserIntervalMode = false,
                        onAddToLibraryClicked = {},
                        onWebViewClicked = null,
                        onWebViewLongClicked = null,
                        onTrackingClicked = null,
                        onEditIntervalClicked = {},
                        onEditCategory = null,
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.runOnIdle {
            val bounds = composeRule.onNodeWithText(expectedLabel).fetchSemanticsNode().boundsInRoot
            val area = Rect(bounds.left.toInt(), bounds.top.toInt(), bounds.right.toInt(), bounds.bottom.toInt())
            assertTrue(countColor(view.toBitmap(), area, expectedColor.toArgb()) > 0)
            assertTrue(expectedColor.alpha == 1f)
        }
    }

    @Test
    fun `new cover key clears the old hue while its image load fails`() {
        CoverThemePaletteService.clearHueCache()
        CoverThemePaletteService.putHue("first", 220f)
        var key by mutableStateOf("first")
        val pageStates = CopyOnWriteArrayList<Any>()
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
                ) {
                    pageStates += remember { Any() }
                    observed += MaterialTheme.colorScheme.primary
                }
            }
        }
        composeRule.runOnIdle {
            assertEquals(StrongestHuePalette.colorScheme(220f, false, false, appScheme).primary, observed.first())
        }
        val beforeCoverChange = observed.size
        composeRule.runOnIdle { key = "second" }
        composeRule.waitForIdle()
        composeRule.runOnIdle {
            assertEquals(appScheme.primary, observed[beforeCoverChange])
            assertSame(pageStates.first(), pageStates.last())
        }
    }
}

private fun countColor(bitmap: Bitmap, area: Rect, color: Int): Int {
    var count = 0
    for (x in area.left.coerceAtLeast(0) until area.right.coerceAtMost(bitmap.width)) {
        for (y in area.top.coerceAtLeast(0) until area.bottom.coerceAtMost(bitmap.height)) {
            if (bitmap.getPixel(x, y) == color) count++
        }
    }
    return count
}
