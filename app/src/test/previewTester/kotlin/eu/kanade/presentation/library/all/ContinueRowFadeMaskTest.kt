package eu.kanade.presentation.library.all

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.library.components.PillMedia
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import tachiyomi.domain.entries.manga.model.MangaCover

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [34], qualifiers = "w390dp-h800dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ContinueRowFadeMaskTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var view: View
    private lateinit var focusManager: FocusManager
    private val opened = mutableListOf<String>()

    @Test
    fun `cards fade at the end side only when the row is not scrolled`() {
        setRow()

        assertShade(x = 389, expected = 1f)
        assertShade(x = 367, expected = 0.5f)
        assertShade(x = 340, expected = 0f)
        assertShade(x = 22, expected = 0f)
    }

    @Test
    fun `cards fade at both sides when the row is scrolled to the middle`() {
        setRow()

        scrollBy(91f)

        assertShade(x = 0, expected = 1f)
        assertShade(x = 22, expected = 0.5f)
        assertShade(x = 60, expected = 0f)
        assertShade(x = 340, expected = 0f)
        assertShade(x = 389, expected = 1f)
    }

    @Test
    fun `the end fade goes away at the end of the row`() {
        setRow()
        assertShade(x = 389, expected = 1f)

        scrollBy(1000f)

        assertShade(x = 368, expected = 0f)
    }

    @Test
    fun `the fade is on the left side of a right-to-left row that is not scrolled`() {
        setRow(layoutDirection = LayoutDirection.Rtl)

        assertShade(x = 0, expected = 1f)
        assertShade(x = 22, expected = 0.5f)
        assertShade(x = 60, expected = 0f)
        assertShade(x = 368, expected = 0f)
    }

    @Test
    fun `the fade goes away while a card has focus`() {
        setRow(inputModeManager = KeyboardInput)
        assertShade(x = 389, expected = 1f)

        focus("First card")

        assertShade(x = 389, expected = 0f)

        composeRule.runOnIdle { focusManager.clearFocus() }

        assertShade(x = 389, expected = 1f)
    }

    @Test
    fun `focus shows the whole card`() {
        setRow(inputModeManager = KeyboardInput)

        focus("Second card")

        val start = composeRule.onNodeWithText("Second card").getUnclippedBoundsInRoot().left - 10.dp
        val end = start + 264.dp
        assertTrue("the card spans $start to $end", start >= (-0.5).dp && end <= 390.5.dp)
    }

    @Test
    fun `a tap on the faded part of a card opens it`() {
        setRow()
        val y = cardPaddingY() + 20f

        composeRule.onRoot().performTouchInput { click(Offset(380f, y)) }

        composeRule.runOnIdle { assertEquals(listOf("Second card"), opened) }
    }

    private fun setRow(
        layoutDirection: LayoutDirection = LayoutDirection.Ltr,
        inputModeManager: InputModeManager? = null,
    ) {
        composeRule.setContent {
            view = LocalView.current
            focusManager = LocalFocusManager.current
            CompositionLocalProvider(
                LocalInspectionMode provides true,
                LocalLayoutDirection provides layoutDirection,
                LocalInputModeManager provides (inputModeManager ?: LocalInputModeManager.current),
            ) {
                MaterialTheme(colorScheme = lightColorScheme(surfaceContainer = Color.Black)) {
                    Box(Modifier.fillMaxWidth().background(Color.White)) {
                        ContinueRow(
                            items = listOf(card(1, "First card"), card(2, "Second card")),
                            onOpen = { opened += it.title },
                            onResume = {},
                            onOpenHistory = {},
                        )
                    }
                }
            }
        }
    }

    private fun card(id: Long, title: String) = ContinueCardModel(
        key = "MANGA:$id",
        coverData = MangaCover(mangaId = id, sourceId = 1, isMangaFavorite = true, url = null, lastModified = 0),
        title = title,
        media = PillMedia.MANGA,
        seen = 1,
        fraction = 0.5f,
    )

    private fun scrollBy(distance: Float) {
        composeRule.onNode(hasScrollAction()).performSemanticsAction(SemanticsActions.ScrollBy) { it(distance, 0f) }
    }

    private fun focus(title: String) {
        composeRule.onNodeWithText(title).performSemanticsAction(SemanticsActions.RequestFocus)
    }

    private fun assertShade(x: Int, expected: Float) {
        val y = cardPaddingY()
        val shade = composeRule.runOnIdle {
            val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            view.draw(Canvas(bitmap))
            bitmap.getColor(x, y).red()
        }
        assertEquals("shade at x=$x", expected, shade, 0.1f)
    }

    private fun cardPaddingY(): Int =
        (composeRule.onNodeWithText("First card").getUnclippedBoundsInRoot().top - 5.dp).value.toInt()

    private object KeyboardInput : InputModeManager {
        override val inputMode = InputMode.Keyboard

        override fun requestInputMode(inputMode: InputMode) = inputMode == InputMode.Keyboard
    }
}
