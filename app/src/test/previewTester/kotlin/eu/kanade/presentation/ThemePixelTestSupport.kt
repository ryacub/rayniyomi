package eu.kanade.presentation

import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Rect
import android.view.View
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.text.TextLayoutResult
import eu.kanade.domain.ui.model.AppTheme
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import org.junit.Assert.assertTrue
import kotlin.math.abs
import kotlin.math.roundToInt

internal data class ThemeCase(val theme: AppTheme, val isDark: Boolean)

internal val DefaultThemeCases = listOf(
    ThemeCase(AppTheme.DEFAULT, isDark = false),
    ThemeCase(AppTheme.DEFAULT, isDark = true),
)

internal val PaletteThemeCases = listOf(
    ThemeCase(AppTheme.DOOM, isDark = false),
    ThemeCase(AppTheme.DOOM, isDark = true),
    ThemeCase(AppTheme.MATRIX, isDark = false),
    ThemeCase(AppTheme.MATRIX, isDark = true),
)

@Composable
internal fun ThemeCaseHost(
    case: ThemeCase,
    onColors: (ColorScheme) -> Unit,
    content: @Composable () -> Unit,
) {
    val configuration = Configuration(LocalConfiguration.current).apply {
        val night = if (case.isDark) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO
        uiMode = (uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or night
    }
    CompositionLocalProvider(
        LocalInspectionMode provides true,
        LocalConfiguration provides configuration,
    ) {
        TachiyomiPreviewTheme(appTheme = case.theme) {
            onColors(MaterialTheme.colorScheme)
            Surface(modifier = Modifier.fillMaxSize()) {
                // Surface passes its minimum size to the child; the Box lets the child keep its own size.
                Box { content() }
            }
        }
    }
}

/** `setContent` can run only once per test, so this holder swaps the theme and the subject. */
internal class ThemeScene(private val composeRule: ComposeContentTestRule) {
    private var case by mutableStateOf(ThemeCase(AppTheme.DEFAULT, isDark = false))
    private var subject by mutableStateOf<@Composable () -> Unit>({})
    private var generation by mutableIntStateOf(0)
    private lateinit var view: View

    lateinit var colors: ColorScheme
        private set

    fun start() {
        composeRule.setContent {
            view = LocalView.current
            ThemeCaseHost(case, onColors = { colors = it }) {
                key(generation) { subject() }
            }
        }
    }

    fun show(themeCase: ThemeCase, content: @Composable () -> Unit) {
        composeRule.runOnIdle {
            case = themeCase
            subject = content
            generation++
        }
        composeRule.waitForIdle()
    }

    fun bitmap(): Bitmap = composeRule.runOnIdle { view.toBitmap() }
}

internal fun View.toBitmap(): Bitmap {
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    draw(Canvas(bitmap))
    return bitmap
}

internal fun SemanticsNodeInteraction.pixelBounds(): Rect = fetchSemanticsNode().boundsInRoot.let {
    Rect(it.left.roundToInt(), it.top.roundToInt(), it.right.roundToInt(), it.bottom.roundToInt())
}

private fun Int.matches(color: Color): Boolean {
    val expected = color.toArgb()
    return listOf(16, 8, 0).all { shift -> abs((this shr shift and 0xFF) - (expected shr shift and 0xFF)) <= 2 }
}

internal fun Bitmap.countOf(color: Color, area: Rect): Int {
    var count = 0
    for (x in area.left until area.right) {
        for (y in area.top until area.bottom) {
            if (getPixel(x, y).matches(color)) count++
        }
    }
    return count
}

internal fun Bitmap.assertPixel(expected: Color, x: Int, y: Int, message: String) {
    val pixel = getPixel(x, y)
    assertTrue(
        "$message: expected ${Integer.toHexString(expected.toArgb())} but was ${Integer.toHexString(pixel)}",
        pixel.matches(expected),
    )
}

internal fun ComposeContentTestRule.textColorsIn(area: Rect): List<Color> {
    val hasTextLayout = SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult)
    return onAllNodes(hasTextLayout, useUnmergedTree = true)
        .fetchSemanticsNodes()
        .filter { node ->
            val bounds = node.boundsInRoot
            area.contains(
                bounds.left.roundToInt(),
                bounds.top.roundToInt(),
                bounds.right.roundToInt(),
                bounds.bottom.roundToInt(),
            )
        }
        .map { node ->
            val results = mutableListOf<TextLayoutResult>()
            runOnIdle { node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(results) }
            results.first().layoutInput.style.color
        }
}
