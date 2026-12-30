package eu.kanade.presentation.library.components

import android.app.Application
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import dev.icerock.moko.resources.StringResource
import eu.kanade.domain.base.BasePreferences
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import eu.kanade.tachiyomi.di.AppGraph
import eu.kanade.tachiyomi.di.AppGraphHolder
import eu.kanade.tachiyomi.ui.updates.InMemoryPreferenceStore
import io.mockk.every
import io.mockk.mockk
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [34], qualifiers = "w411dp-h891dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LibraryToolbarTest {

    @get:Rule
    val composeRule = createComposeRule()

    private var previousGraph: AppGraph? = null

    private var taps = 0

    @Before
    fun setUp() {
        previousGraph = AppGraphHolder.graphOrNull
        val basePreferences = BasePreferences(RuntimeEnvironment.getApplication(), InMemoryPreferenceStore())
        AppGraphHolder.graph = mockk<AppGraph>(relaxed = true) {
            every { this@mockk.basePreferences } returns basePreferences
            every { uiPreferences } returns UiPreferences(InMemoryPreferenceStore())
        }
    }

    @After
    fun tearDown() {
        AppGraphHolder.graphOrNull = previousGraph
    }

    private fun setToolbar(selectedCount: Int = 0, onClickDisplayOptions: (() -> Unit)? = { taps++ }) {
        composeRule.setContent {
            TachiyomiPreviewTheme {
                LibraryToolbar(
                    hasActiveFilters = false,
                    selectedCount = selectedCount,
                    title = LibraryToolbarTitle("Library"),
                    onClickUnselectAll = {},
                    onClickSelectAll = {},
                    onClickInvertSelection = {},
                    onClickFilter = {},
                    onClickSearchHelp = {},
                    onClickRefresh = {},
                    onClickGlobalUpdate = {},
                    onClickOpenRandomEntry = {},
                    searchQuery = null,
                    onSearchQueryChange = {},
                    scrollBehavior = null,
                    showFilterAction = false,
                    onClickDisplayOptions = onClickDisplayOptions,
                )
            }
        }
        composeRule.waitForIdle()
    }

    private fun text(resource: StringResource) = RuntimeEnvironment.getApplication().stringResource(resource)

    private val overflow
        get() = composeRule.onNodeWithContentDescription(text(MR.strings.action_menu_overflow_description))

    private val displayOptions
        get() = composeRule.onNodeWithText(text(AYMR.strings.library_sheet_display_options))

    @Test
    fun `displayOptionsIsFirstInTheMenuAndCallsBack`() {
        setToolbar()

        overflow.performClick()
        val update = composeRule.onNodeWithText(text(MR.strings.action_update_library))
        assertTrue(displayOptions.getUnclippedBoundsInRoot().top < update.getUnclippedBoundsInRoot().top)
        displayOptions.performClick()

        assertEquals(1, taps)
    }

    @Test
    fun `displayOptionsIsAbsentWithoutACallback`() {
        setToolbar(onClickDisplayOptions = null)

        overflow.performClick()

        composeRule.onNodeWithText(text(MR.strings.action_update_library)).assertExists()
        displayOptions.assertDoesNotExist()
    }

    @Test
    fun `displayOptionsIsAbsentInSelection`() {
        setToolbar(selectedCount = 1)

        displayOptions.assertDoesNotExist()
        overflow.assertDoesNotExist()
    }
}
