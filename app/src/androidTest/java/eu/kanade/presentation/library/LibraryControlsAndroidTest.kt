package eu.kanade.presentation.library

import android.content.res.Configuration
import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import cafe.adriel.voyager.navigator.Navigator
import dev.zacsweers.metrox.viewmodel.LocalMetroViewModelFactory
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.library.all.AllLibrarySettingsDialog
import eu.kanade.presentation.library.components.LibraryToolsRow
import eu.kanade.presentation.library.manga.MangaLibrarySettingsDialog
import eu.kanade.tachiyomi.data.library.manga.MangaLibraryUpdateJob
import eu.kanade.tachiyomi.di.appGraph
import eu.kanade.tachiyomi.ui.library.all.AllSettingsPage
import eu.kanade.tachiyomi.ui.library.manga.MangaLibraryTab
import eu.kanade.tachiyomi.util.system.isRunning
import eu.kanade.tachiyomi.util.system.workManager
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.core.common.preference.Preference
import tachiyomi.domain.library.model.LibraryDisplayMode
import tachiyomi.i18n.MR

@RunWith(AndroidJUnit4::class)
class LibraryControlsAndroidTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun fullLibraryUpdateShowsLibrarySnackbar() {
        setContent { Navigator(MangaLibraryTab) { MangaLibraryTab.Content() } }
        with(composeRule.activity) {
            composeRule.waitUntil(timeoutMillis = 10_000) {
                !workManager.isRunning(MangaLibraryUpdateJob.TAG)
            }
            composeRule.onNodeWithContentDescription(stringResource(MR.strings.action_menu_overflow_description))
                .performSemanticsAction(SemanticsActions.OnClick)
            composeRule.onNodeWithText(stringResource(MR.strings.action_update_library))
                .performSemanticsAction(SemanticsActions.OnClick)
            val snackbarContent = hasAnyAncestor(SemanticsMatcher.keyIsDefined(SemanticsActions.Dismiss))
            val snackbarText = snackbarContent and SemanticsMatcher.keyIsDefined(SemanticsProperties.Text)
            composeRule.waitUntil(timeoutMillis = 5_000) {
                composeRule.onAllNodes(snackbarText).fetchSemanticsNodes().isNotEmpty()
            }
            val message = composeRule.onNode(snackbarText).fetchSemanticsNode()
                .config.getOrNull(SemanticsProperties.Text)?.single()?.text
            assertEquals(stringResource(MR.strings.updating_library), message)
        }
    }

    @Test
    fun libraryToolsRowOpensItsThreeActions() {
        val clicks = mutableListOf<String>()
        setContent {
            LibraryToolsRow(
                sortLabel = "Recent",
                activeFilterCount = 2,
                showsListIcon = true,
                isListScrolled = false,
                onClickSort = { clicks += "sort" },
                onClickFilter = { clicks += "filter" },
                onClickLayout = { clicks += "layout" },
            )
        }
        composeRule.onNodeWithContentDescription("Sort: Recent").performClick()
        composeRule.onNodeWithContentDescription("Filter, 2 active").performClick()
        composeRule.onNodeWithContentDescription("Switch to list view").performClick()
        composeRule.runOnIdle { assertEquals(listOf("sort", "filter", "layout"), clicks) }
    }

    @Test
    fun listSizeSliderChangesRowSizePreferenceAndPreservesGridColumns() {
        val preferences = appGraph.libraryPreferences
        val orientation = composeRule.activity.resources.configuration.orientation
        val columns = if (orientation == Configuration.ORIENTATION_LANDSCAPE) {
            preferences.mangaLandscapeColumns()
        } else {
            preferences.mangaPortraitColumns()
        }
        withPreference(preferences.displayMode(), LibraryDisplayMode.List) {
            withPreference(preferences.libraryListSize(), 4) {
                withPreference(columns, 3) {
                    setContent {
                        MangaLibrarySettingsDialog(
                            onDismissRequest = {},
                            screenModel = metroViewModel(),
                            category = null,
                            shownDisplayMode = LibraryDisplayMode.List,
                        )
                    }
                    val displayTab = composeRule.activity.stringResource(MR.strings.action_display)
                    composeRule.onNodeWithText(displayTab).performSemanticsAction(SemanticsActions.OnClick)
                    composeRule.onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.SetProgress))
                        .performSemanticsAction(SemanticsActions.SetProgress) { it(7f) }
                    composeRule.runOnIdle {
                        assertEquals(
                            "The slider must write the shared list size",
                            7,
                            preferences.libraryListSize().get(),
                        )
                        assertEquals("The slider must preserve the grid columns", 3, columns.get())
                    }
                }
            }
        }
    }

    @Test
    fun listSizeSliderWithNewUiWritesSamePreference() {
        val preferences = appGraph.libraryPreferences
        val orientation = composeRule.activity.resources.configuration.orientation
        val columns = if (orientation == Configuration.ORIENTATION_LANDSCAPE) {
            preferences.mangaLandscapeColumns()
        } else {
            preferences.mangaPortraitColumns()
        }
        withPreference(preferences.displayMode(), LibraryDisplayMode.List) {
            withPreference(preferences.libraryListSize(), 4) {
                withPreference(columns, 3) {
                    setContent {
                        MangaLibrarySettingsDialog(
                            onDismissRequest = {},
                            screenModel = metroViewModel(),
                            category = null,
                            shownDisplayMode = LibraryDisplayMode.List,
                            newUi = true,
                            initialPage = AllSettingsPage.DISPLAY.index,
                        )
                    }
                    composeRule.onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.SetProgress))
                        .performSemanticsAction(SemanticsActions.SetProgress) { it(7f) }
                    composeRule.runOnIdle {
                        assertEquals(
                            "The new sheet slider must write the shared list size",
                            7,
                            preferences.libraryListSize().get(),
                        )
                        assertEquals("The new sheet slider must preserve the grid columns", 3, columns.get())
                    }
                }
            }
        }
    }

    @Test
    fun gridColumnsSliderWithNewUiWritesColumnsOfThisOrientation() {
        val preferences = appGraph.libraryPreferences
        val orientation = composeRule.activity.resources.configuration.orientation
        val columns = if (orientation == Configuration.ORIENTATION_LANDSCAPE) {
            preferences.mangaLandscapeColumns()
        } else {
            preferences.mangaPortraitColumns()
        }
        withPreference(preferences.displayMode(), LibraryDisplayMode.ComfortableGrid) {
            withPreference(columns, 3) {
                withPreference(preferences.libraryListSize(), 4) {
                    setContent {
                        MangaLibrarySettingsDialog(
                            onDismissRequest = {},
                            screenModel = metroViewModel(),
                            category = null,
                            shownDisplayMode = LibraryDisplayMode.ComfortableGrid,
                            newUi = true,
                            initialPage = AllSettingsPage.DISPLAY.index,
                        )
                    }
                    composeRule.onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.SetProgress))
                        .performSemanticsAction(SemanticsActions.SetProgress) { it(7f) }
                    composeRule.runOnIdle {
                        assertEquals(
                            "The new sheet grid slider must write the grid columns of this orientation",
                            7,
                            columns.get(),
                        )
                        assertEquals(
                            "The new sheet grid slider must preserve the list size",
                            4,
                            preferences.libraryListSize().get(),
                        )
                    }
                }
            }
        }
    }

    @Test
    fun allLibraryListSizeSliderWritesListRowsAndPreservesGridColumns() {
        val preferences = appGraph.libraryPreferences
        val uiPreferences = appGraph.uiPreferences
        val orientation = composeRule.activity.resources.configuration.orientation
        val columns = if (orientation == Configuration.ORIENTATION_LANDSCAPE) {
            uiPreferences.allLandscapeColumns()
        } else {
            uiPreferences.allPortraitColumns()
        }
        withPreference(preferences.displayMode(), LibraryDisplayMode.List) {
            withPreference(preferences.libraryListSize(), 4) {
                withPreference(columns, 3) {
                    setContent {
                        AllLibrarySettingsDialog(
                            page = AllSettingsPage.DISPLAY,
                            onDismissRequest = {},
                            screenModel = metroViewModel(),
                        )
                    }
                    composeRule.onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.SetProgress))
                        .performSemanticsAction(SemanticsActions.SetProgress) { it(7f) }
                    composeRule.runOnIdle {
                        assertEquals(
                            "The All sheet must write the shared list size",
                            7,
                            preferences.libraryListSize().get(),
                        )
                        assertEquals("The All sheet must preserve its grid columns", 3, columns.get())
                    }
                }
            }
        }
    }

    @Test
    fun allLibraryGridColumnsSliderWritesColumnsAndPreservesListSize() {
        val preferences = appGraph.libraryPreferences
        val uiPreferences = appGraph.uiPreferences
        val orientation = composeRule.activity.resources.configuration.orientation
        val columns = if (orientation == Configuration.ORIENTATION_LANDSCAPE) {
            uiPreferences.allLandscapeColumns()
        } else {
            uiPreferences.allPortraitColumns()
        }
        withPreference(preferences.displayMode(), LibraryDisplayMode.ComfortableGrid) {
            withPreference(preferences.libraryListSize(), 4) {
                withPreference(columns, 3) {
                    setContent {
                        AllLibrarySettingsDialog(
                            page = AllSettingsPage.DISPLAY,
                            onDismissRequest = {},
                            screenModel = metroViewModel(),
                        )
                    }
                    composeRule.onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.SetProgress))
                        .performSemanticsAction(SemanticsActions.SetProgress) { it(7f) }
                    composeRule.runOnIdle {
                        assertEquals("The All sheet must write its grid columns", 7, columns.get())
                        assertEquals(
                            "The All sheet must preserve the shared list size",
                            4,
                            preferences.libraryListSize().get(),
                        )
                    }
                }
            }
        }
    }

    private fun setContent(content: @Composable () -> Unit) {
        composeRule.setContent {
            MaterialTheme {
                CompositionLocalProvider(LocalMetroViewModelFactory provides appGraph.metroViewModelFactory) {
                    content()
                }
            }
        }
    }

    private inline fun <T> withPreference(preference: Preference<T>, value: T, block: () -> Unit) {
        val previous = preference.get().takeIf { preference.isSet() }
        preference.set(value)
        try {
            block()
        } finally {
            if (previous == null) preference.delete() else preference.set(previous)
        }
    }
}
