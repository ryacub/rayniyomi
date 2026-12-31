package eu.kanade.presentation.entries.manga.components

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [34], qualifiers = "w411dp-h891dp")
class ScanlatorPageTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context get() = ApplicationProvider.getApplicationContext<Application>()
    private val showAll get() = context.stringResource(AYMR.strings.entry_sheet_show_all)

    private fun setPage(
        available: Set<String>,
        excluded: Set<String> = emptySet(),
        onHiddenChanged: (String, Boolean) -> Unit = { _, _ -> },
        onShowAll: () -> Unit = {},
    ) {
        composeRule.setContent {
            TachiyomiPreviewTheme {
                ScanlatorPage(
                    availableScanlators = available,
                    excludedScanlators = excluded,
                    onBack = {},
                    onHiddenChanged = onHiddenChanged,
                    onShowAll = onShowAll,
                )
            }
        }
        composeRule.waitForIdle()
    }

    private fun row(name: String) = composeRule.onNode(hasText(name) and isToggleable())

    @Test
    fun `rows are sorted and on means shown`() {
        setPage(available = setOf("Beta", "alpha", "Gamma"), excluded = setOf("Beta"))
        val tops = listOf("alpha", "Beta", "Gamma").map { row(it).getUnclippedBoundsInRoot().top }
        assertEquals(tops.sorted(), tops)
        row("alpha").assert(SemanticsMatcher.expectValue(SemanticsProperties.ToggleableState, ToggleableState.On))
        row("Beta").assert(SemanticsMatcher.expectValue(SemanticsProperties.ToggleableState, ToggleableState.Off))
    }

    @Test
    fun `tap on a switch reports the name and hidden`() {
        val calls = mutableListOf<Pair<String, Boolean>>()
        setPage(available = setOf("Alpha"), onHiddenChanged = { name, hidden -> calls += name to hidden })
        row("Alpha").performClick()
        assertEquals(listOf("Alpha" to true), calls)
    }

    @Test
    fun `two taps on two switches report two names`() {
        val calls = mutableListOf<Pair<String, Boolean>>()
        setPage(available = setOf("Alpha", "Beta"), onHiddenChanged = { name, hidden -> calls += name to hidden })
        row("Alpha").performClick()
        row("Beta").performClick()
        assertEquals(listOf("Alpha" to true, "Beta" to true), calls)
    }

    @Test
    fun `show all is disabled with nothing hidden`() {
        setPage(available = setOf("Alpha"), excluded = emptySet())
        composeRule.onNodeWithText(showAll).assertIsNotEnabled()
    }

    @Test
    fun `show all is enabled with only an unknown saved name`() {
        setPage(available = setOf("Alpha"), excluded = setOf("Unknown"))
        composeRule.onNodeWithText(showAll).assertIsEnabled()
    }

    @Test
    fun `no scanlator shows the message`() {
        setPage(available = emptySet())
        composeRule.onNodeWithText(context.stringResource(MR.strings.no_scanlators_found)).assertExists()
    }
}
