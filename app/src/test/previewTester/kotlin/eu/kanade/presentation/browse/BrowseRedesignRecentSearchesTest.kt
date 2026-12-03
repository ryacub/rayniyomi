package eu.kanade.presentation.browse

import android.content.Context
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import eu.kanade.domain.source.model.RecentSearch
import eu.kanade.presentation.components.TabContent
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import eu.kanade.tachiyomi.ui.browse.BrowseMedia
import eu.kanade.tachiyomi.ui.browse.BrowseScreenModel
import eu.kanade.tachiyomi.ui.browse.BrowseSection
import kotlinx.collections.immutable.persistentListOf
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR

@RunWith(RobolectricTestRunner::class)
@Config(application = android.app.Application::class, sdk = [28])
class BrowseRedesignRecentSearchesTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val recent = listOf(RecentSearch("bleach", 2, 2L), RecentSearch("naruto", 1, 1L))
    private var state by mutableStateOf(
        BrowseScreenModel.State(
            queries = mapOf((BrowseSection.SOURCES to BrowseMedia.ALL) to "Naruto"),
            recentSearches = recent,
        ),
    )

    private fun show() {
        composeRule.setContent {
            TachiyomiPreviewTheme {
                BrowseRedesignScreen(
                    state = state,
                    page = { _, _ ->
                        TabContent(titleRes = MR.strings.browse, content = { _, _ -> Text("page") })
                    },
                    extensionsBadge = null,
                    actions = persistentListOf(),
                    onSelectSection = {},
                    onSelectMedia = {},
                    onSearch = { query ->
                        state = state.copy(
                            queries = if (query.isNullOrEmpty()) {
                                emptyMap()
                            } else {
                                mapOf((BrowseSection.SOURCES to BrowseMedia.ALL) to query)
                            },
                        )
                    },
                    onRemoveRecentSearch = {},
                    onClearRecentSearches = {},
                )
            }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun tappingTheEmptySourcesFieldAfterClearingItOpensRecentSearches() {
        show()

        composeRule.onNodeWithContentDescription(
            context.stringResource(AYMR.strings.action_clear_search),
        ).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText(context.stringResource(AYMR.strings.action_search_sources)).performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("bleach").assertIsDisplayed()
    }

    @Test
    fun clearingAFieldTappedWhileFilledDoesNotOpenRecentSearches() {
        show()

        composeRule.onNodeWithText("Naruto").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription(
            context.stringResource(AYMR.strings.action_clear_search),
        ).performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("bleach").assertDoesNotExist()
    }
}
