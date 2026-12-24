package eu.kanade.tachiyomi.ui.player.controls.components

import android.app.Application
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.test.junit4.createComposeRule
import eu.kanade.domain.ui.model.AppTheme
import eu.kanade.presentation.ThemeCase
import eu.kanade.presentation.ThemeScene
import eu.kanade.presentation.assertPixel
import kotlinx.collections.immutable.persistentListOf
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [34], qualifiers = "w390dp-h800dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SeekBarReadAheadTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `loaded part of the bar is primary at 65 percent over the background`() {
        val scene = ThemeScene(composeRule)
        scene.start()
        scene.show(ThemeCase(AppTheme.DEFAULT, isDark = false)) {
            SeekbarWithTimers(
                position = 5f,
                duration = 20f,
                readAheadValue = 12f,
                onValueChange = {},
                onValueChangeFinished = {},
                timersInverted = Pair(false, true),
                positionTimerOnClick = {},
                durationTimerOnCLick = {},
                chapters = persistentListOf(),
            )
        }

        val colors = scene.colors
        val expected = colors.primary.copy(alpha = 0.65f).compositeOver(colors.background)
        // mdpi: 1 dp is 1 px. x = 185 is between the thumb and the end of the loaded part.
        scene.bitmap().assertPixel(expected, 185, 24, "loaded part")
    }
}
