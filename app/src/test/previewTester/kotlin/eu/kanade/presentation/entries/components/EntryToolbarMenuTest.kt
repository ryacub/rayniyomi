package eu.kanade.presentation.entries.components

import android.app.Application
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import eu.kanade.presentation.components.LocalSelectionToolbarActive
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import eu.kanade.tachiyomi.animesource.model.FetchType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import tachiyomi.core.common.i18n.pluralStringResource
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [34], qualifiers = "w411dp-h891dp")
class EntryToolbarMenuTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context get() = ApplicationProvider.getApplicationContext<Application>()

    private fun setToolbar(
        selection: Boolean = false,
        onClickFilter: (() -> Unit)? = {},
        onClickDisplayOptions: (() -> Unit)? = {},
        onClickRefresh: () -> Unit = {},
    ) {
        composeRule.setContent {
            TachiyomiPreviewTheme {
                CompositionLocalProvider(LocalSelectionToolbarActive provides selection) {
                    EntryToolbar(
                        title = "Title",
                        hasFilters = false,
                        navigateUp = {},
                        onClickFilter = onClickFilter,
                        onClickShare = null,
                        onClickDownload = null,
                        onClickEditCategory = null,
                        onClickRefresh = onClickRefresh,
                        onClickMigrate = null,
                        onClickSettings = {},
                        changeAnimeSkipIntro = {},
                        actionModeCounter = if (selection) 1 else 0,
                        onCancelActionMode = {},
                        onSelectAll = {},
                        onInvertSelection = {},
                        titleAlphaProvider = { 1f },
                        backgroundAlphaProvider = { 1f },
                        isManga = false,
                        onClickDisplayOptions = onClickDisplayOptions,
                    )
                }
            }
        }
        composeRule.waitForIdle()
        if (selection) {
            composeRule.mainClock.advanceTimeBy(500)
            composeRule.waitForIdle()
        }
    }

    private fun openMenu() {
        composeRule.onNodeWithContentDescription(
            context.stringResource(MR.strings.action_menu_overflow_description),
        ).performClick()
        composeRule.waitForIdle()
    }

    @Test
    fun `display options is the first menu item and the others keep their order`() {
        setToolbar()
        openMenu()
        val display = composeRule.onNodeWithText(context.stringResource(AYMR.strings.library_sheet_display_options))
        val intro = composeRule.onNodeWithText(context.stringResource(AYMR.strings.action_change_intro_length))
        val refresh = composeRule.onNodeWithText(context.stringResource(MR.strings.action_webview_refresh))
        assertTrue(display.getUnclippedBoundsInRoot().top < intro.getUnclippedBoundsInRoot().top)
        assertTrue(intro.getUnclippedBoundsInRoot().top < refresh.getUnclippedBoundsInRoot().top)
    }

    @Test
    fun `null filter click draws no filter icon and keeps download`() {
        setToolbar(onClickFilter = null)
        composeRule.onNodeWithContentDescription(context.stringResource(MR.strings.action_filter))
            .assertDoesNotExist()
    }

    @Test
    fun `filter click draws the filter icon`() {
        setToolbar()
        composeRule.onNodeWithContentDescription(context.stringResource(MR.strings.action_filter))
            .assertIsDisplayed()
    }

    @Test
    fun `selection shows no menu`() {
        setToolbar(selection = true)
        composeRule.onNodeWithContentDescription(
            context.stringResource(MR.strings.action_menu_overflow_description),
        ).assertDoesNotExist()
        composeRule.onNodeWithContentDescription(
            context.stringResource(MR.strings.action_filter),
        ).assertDoesNotExist()
    }

    @Test
    fun `header without a click has no click action`() {
        setHeader(onClick = null)
        composeRule.onNodeWithText(context.pluralStringResource(AYMR.plurals.anime_num_episodes, 3, 3))
            .assert(SemanticsMatcher.keyNotDefined(SemanticsActions.OnClick))
    }

    @Test
    fun `header with a click calls it`() {
        var taps = 0
        setHeader(onClick = { taps++ })
        composeRule.onNodeWithText(context.pluralStringResource(AYMR.plurals.anime_num_episodes, 3, 3))
            .performClick()
        assertEquals(1, taps)
    }

    @Test
    fun `refresh works in a header without a click`() {
        var refreshes = 0
        setHeader(onClick = null, onRefresh = { refreshes++ })
        composeRule.onNodeWithText(context.stringResource(AYMR.strings.action_refresh)).performClick()
        assertEquals(1, refreshes)
    }

    private fun setHeader(onClick: (() -> Unit)?, onRefresh: (() -> Unit)? = null) {
        composeRule.setContent {
            TachiyomiPreviewTheme {
                ItemHeader(
                    enabled = true,
                    itemCount = 3,
                    missingItemsCount = 0,
                    onClick = onClick,
                    isManga = false,
                    fetchType = FetchType.Episodes,
                    onRefreshOutdatedList = onRefresh,
                )
            }
        }
        composeRule.waitForIdle()
    }
}
