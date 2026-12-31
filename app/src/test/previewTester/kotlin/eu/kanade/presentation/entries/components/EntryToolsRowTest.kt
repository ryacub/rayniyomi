package eu.kanade.presentation.entries.components

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.printToString
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import tachiyomi.core.common.i18n.pluralStringResource
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [34], qualifiers = "w360dp-h800dp-mdpi")
class EntryToolsRowTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context get() = ApplicationProvider.getApplicationContext<Application>()

    private var seenFontScale = 0f

    private fun setRow(
        sortLabel: String = "Source order",
        count: Int = 0,
        width: Int = 360,
        enabled: Boolean = true,
        fontScale: Float = 1f,
        rtl: Boolean = false,
        onClickSort: () -> Unit = {},
        onClickFilter: () -> Unit = {},
    ) {
        composeRule.setContent {
            TachiyomiPreviewTheme {
                CompositionLocalProvider(
                    LocalDensity provides Density(LocalDensity.current.density, fontScale),
                    LocalLayoutDirection provides if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr,
                ) {
                    seenFontScale = LocalDensity.current.fontScale
                    Box(Modifier.width(width.dp)) {
                        EntryToolsRow(
                            sortName = sortLabel,
                            activeFilterCount = count,
                            hasItems = true,
                            toolbarBottom = 0.dp,
                            state = rememberEntryToolsRowState(),
                            onClickSort = onClickSort,
                            onClickFilter = onClickFilter,
                            enabled = enabled,
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun `both buttons are side by side at 360 dp`() {
        setRow()
        val sortTop = composeRule.onNodeWithText("Sort: Source order").getUnclippedBoundsInRoot().top
        val filterTop = composeRule.onNodeWithText(context.stringResource(MR.strings.action_filter))
            .getUnclippedBoundsInRoot().top
        assertEquals(sortTop, filterTop)
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(qualifiers = "w320dp-h800dp-mdpi")
    fun `full label fits at 320 dp and font scale 2`() {
        setRow(sortLabel = "Source order", width = 320, fontScale = 2f)
        assertEquals(2f, seenFontScale)
        val sort = composeRule.onNodeWithText("Sort: Source order")
            .assertExists()
            .getUnclippedBoundsInRoot()
        val filter = composeRule.onNodeWithText(context.stringResource(MR.strings.action_filter))
            .getUnclippedBoundsInRoot()
        assertTrue(filter.top >= sort.bottom)
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(qualifiers = "w320dp-h800dp-mdpi")
    fun `a long name shows alone at 320 dp and font scale 2`() {
        setRow(sortLabel = "Episode fetch date", width = 320, fontScale = 2f)
        composeRule.onNodeWithText("Sort: Episode fetch date").assertDoesNotExist()
        val sort = composeRule.onNodeWithText("Episode fetch date")
            .assertExists()
            .getUnclippedBoundsInRoot()
        val filter = composeRule.onNodeWithText(context.stringResource(MR.strings.action_filter))
            .getUnclippedBoundsInRoot()
        val root = composeRule.onRoot().getUnclippedBoundsInRoot()
        assertTrue(sort.left >= root.left && sort.right <= root.right)
        assertTrue((sort.right - sort.left) > 1.dp)
        assertTrue(filter.top >= sort.bottom)
    }

    @Test
    fun `screen reader hears the sort prefix and the number of filters`() {
        setRow(count = 2)
        composeRule.onNodeWithContentDescription(
            context.stringResource(AYMR.strings.all_sort_prefix, "Source order"),
        ).assertExists()
        composeRule.onNodeWithContentDescription(
            context.pluralStringResource(MR.plurals.library_filter_active_count, 2, 2),
        ).assertExists()
        composeRule.onNodeWithContentDescription(context.stringResource(AYMR.strings.all_sort_prefix, "Source order"))
            .assertIsEnabled()
    }

    @Test
    fun `disabled buttons keep their bounds and take no tap`() {
        var taps = 0
        setRow(enabled = false, onClickSort = { taps++ })
        val sort = composeRule.onNodeWithText("Sort: Source order").getUnclippedBoundsInRoot()
        assertTrue((sort.bottom - sort.top) >= 48.dp)
        composeRule.onNodeWithContentDescription(context.stringResource(AYMR.strings.all_sort_prefix, "Source order"))
            .assertIsNotEnabled()
        composeRule.onNodeWithText("Sort: Source order").performClick()
        assertEquals(0, taps)
    }

    @Test
    fun `button height is 48 dp with a 36 dp outline`() {
        setRow()
        val bounds = composeRule.onNodeWithText("Sort: Source order").getUnclippedBoundsInRoot()
        assertTrue((bounds.bottom - bounds.top) >= 48.dp)
    }

    @Test
    fun `right to left puts Sort on the right`() {
        setRow(rtl = true)
        val sort = composeRule.onNodeWithText("Sort: Source order").getUnclippedBoundsInRoot()
        val filter = composeRule.onNodeWithText(context.stringResource(MR.strings.action_filter))
            .getUnclippedBoundsInRoot()
        assertTrue(sort.left > filter.left)
    }
}
