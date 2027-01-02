package eu.kanade.presentation.library.all

import android.app.Application
import android.content.res.Configuration
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.toSize
import androidx.test.core.app.ApplicationProvider
import eu.kanade.domain.base.BasePreferences
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import eu.kanade.tachiyomi.data.track.AnimeTracker
import eu.kanade.tachiyomi.data.track.BaseTracker
import eu.kanade.tachiyomi.data.track.MangaTracker
import eu.kanade.tachiyomi.data.track.TrackerManager
import eu.kanade.tachiyomi.ui.library.all.AllLibrarySettingsScreenModel
import eu.kanade.tachiyomi.ui.library.all.AllSettingsPage
import eu.kanade.tachiyomi.ui.updates.InMemoryPreferenceStore
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import tachiyomi.core.common.preference.TriState
import tachiyomi.domain.library.service.LibraryPreferences

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AllLibrarySheetBoundsTest {

    @get:Rule
    val rule = createComposeRule()

    private val context get() = ApplicationProvider.getApplicationContext<Application>()

    private fun openSheet(page: AllSettingsPage, scale: Float) {
        val config = Configuration(context.resources.configuration).apply { fontScale = scale }
        @Suppress("DEPRECATION")
        context.resources.updateConfiguration(config, context.resources.displayMetrics)
        val store = InMemoryPreferenceStore()
        val ui = UiPreferences(store)
        ui.allFilterTrackedAnime(42).set(TriState.ENABLED_IS)
        val model = AllLibrarySettingsScreenModel(
            preferences = BasePreferences(context, store),
            libraryPreferences = LibraryPreferences(store),
            uiPreferences = ui,
            trackerManager = trackerManager(),
        )
        rule.setContent {
            TachiyomiPreviewTheme {
                AllLibrarySettingsDialog(page, onDismissRequest = {}, screenModel = model)
            }
        }
    }

    private fun trackerManager(): TrackerManager {
        val tracker = mockk<BaseTracker>(moreInterfaces = arrayOf(AnimeTracker::class, MangaTracker::class))
        every { tracker.id } returns 42L
        every { tracker.name } returns "AniList"
        return mockk {
            every { loggedInTrackersFlow() } returns flowOf(listOf(tracker))
            every { loggedInTrackers() } returns listOf(tracker)
        }
    }

    private fun tapWithoutMovingRows(matcher: SemanticsMatcher, index: Int) {
        val rows = rule.onAllNodes(matcher)
        fun bounds() = rows.fetchSemanticsNodes().map { Rect(it.positionInWindow, it.size.toSize()) }
        rows[index].performScrollTo()
        rule.waitForIdle()
        val before = bounds()
        assertTextFits()
        rows[index].performClick()
        rule.waitForIdle()
        assertEquals("Row $index", before, bounds())
        assertTextFits()
    }

    private fun assertTextFits() {
        val hasLayout = SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult)
        val texts = rule.onAllNodes(hasLayout, useUnmergedTree = true).fetchSemanticsNodes()
        assertTrue(texts.isNotEmpty())
        for (node in texts) {
            val results = mutableListOf<TextLayoutResult>()
            node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(results)
            val layout = results.single()
            val text = layout.layoutInput.text
            assertFalse("Clipped text: $text", layout.didOverflowHeight)
            assertTrue("Overflow: $text", layout.multiParagraph.minIntrinsicWidth <= layout.size.width + 1f)
            for (line in 0 until layout.lineCount - 1) {
                assertEquals("Word split: $text", ' ', text[layout.getLineEnd(line) - 1])
            }
        }
    }

    private fun checkMixedTracker(scale: Float) {
        openSheet(AllSettingsPage.FILTER, scale)
        val rows = rule.onAllNodes(isToggleable()).assertCountEquals(7)
        tapWithoutMovingRows(isToggleable(), 6)
        rows[6].assertIsOn()
    }

    private fun checkSortChoices(scale: Float) {
        openSheet(AllSettingsPage.SORT, scale)
        val choices = rule.onAllNodes(isSelectable()).assertCountEquals(10)
        repeat(10) { index ->
            tapWithoutMovingRows(isSelectable(), index)
            choices[index].assertIsSelected()
        }
    }

    @Test
    @Config(qualifiers = "w320dp-h844dp-mdpi")
    fun mixedTrackerKeepsItsPlaceAt320Dp() = checkMixedTracker(1f)

    @Test
    @Config(qualifiers = "w320dp-h844dp-mdpi")
    fun mixedTrackerKeepsItsPlaceAt320DpWithLargeText() = checkMixedTracker(2f)

    @Test
    @Config(qualifiers = "w411dp-h891dp-mdpi")
    fun mixedTrackerKeepsItsPlaceAt411Dp() = checkMixedTracker(1f)

    @Test
    @Config(qualifiers = "w320dp-h844dp-mdpi")
    fun sortChoicesKeepTheirPlaceAt320Dp() = checkSortChoices(1f)

    @Test
    @Config(qualifiers = "w320dp-h844dp-mdpi")
    fun sortChoicesKeepTheirPlaceAt320DpWithLargeText() = checkSortChoices(2f)

    @Test
    @Config(qualifiers = "w411dp-h891dp-mdpi")
    fun sortChoicesKeepTheirPlaceAt411Dp() = checkSortChoices(1f)
}
