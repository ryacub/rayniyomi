package eu.kanade.presentation.browse

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import eu.kanade.presentation.components.TabContent
import eu.kanade.tachiyomi.ui.browse.BrowseMedia
import eu.kanade.tachiyomi.ui.browse.BrowseScreenModel
import eu.kanade.tachiyomi.ui.browse.BrowseSection
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import tachiyomi.core.common.i18n.pluralStringResource
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR

@RunWith(AndroidJUnit4::class)
class BrowseRedesignScreenAndroidTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    private var state by mutableStateOf(BrowseScreenModel.State())
    private var badge by mutableStateOf<Int?>(null)
    private var width by mutableStateOf(1_000.dp)
    private val sections = mutableListOf<BrowseSection>()
    private val media = mutableListOf<BrowseMedia>()
    private val searches = mutableListOf<String?>()

    private fun show() {
        composeRule.setContent {
            MaterialTheme {
                Box(Modifier.width(width)) {
                    BrowseRedesignScreen(
                        state = state,
                        page = { section, selected ->
                            TabContent(
                                titleRes = MR.strings.browse,
                                content = { _, _ -> Text("page-$section-$selected") },
                            )
                        },
                        extensionsBadge = badge,
                        actions = persistentListOf(),
                        onSelectSection = { sections += it },
                        onSelectMedia = { media += it },
                        onSearch = { searches += it },
                        onRemoveRecentSearch = {},
                        onClearRecentSearches = {},
                    )
                }
            }
        }
    }

    private fun badgeDescription(count: Int) = context.pluralStringResource(
        MR.plurals.update_check_notification_ext_updates,
        count,
        count,
    )

    @Test
    fun tabTapReportsTheSection() {
        show()

        composeRule.onNodeWithText(context.stringResource(MR.strings.label_extensions)).performClick()

        assertEquals(listOf(BrowseSection.EXTENSIONS), sections)
    }

    @Test
    fun chipTapReportsTheMedia() {
        show()

        composeRule.onNodeWithText(context.stringResource(AYMR.strings.label_manga)).performClick()

        assertEquals(listOf(BrowseMedia.MANGA), media)
    }

    @Test
    fun badgeShowsTheCountAndIsAbsentWithoutUpdates() {
        badge = 3
        show()

        composeRule.onNodeWithContentDescription(badgeDescription(3)).assertIsDisplayed()

        badge = null
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription(badgeDescription(3)).assertDoesNotExist()
    }

    @Test
    fun searchFieldShowsOnExtensionsOnly() {
        val placeholder = context.stringResource(AYMR.strings.action_search_extensions)
        show()
        composeRule.onNodeWithText(placeholder).assertDoesNotExist()

        state = BrowseScreenModel.State(section = BrowseSection.EXTENSIONS)
        composeRule.waitForIdle()
        composeRule.onNodeWithText(placeholder).assertIsDisplayed()

        state = BrowseScreenModel.State(section = BrowseSection.MIGRATE)
        composeRule.waitForIdle()
        composeRule.onNodeWithText(placeholder).assertDoesNotExist()
    }

    @Test
    fun clearButtonIsAnnouncedAsClearSearchAndEmptiesTheQuery() {
        state = BrowseScreenModel.State(
            section = BrowseSection.EXTENSIONS,
            selectedMedia = BrowseMedia.ANIME,
            queries = mapOf((BrowseSection.EXTENSIONS to BrowseMedia.ANIME) to "abc"),
        )
        show()

        composeRule.onNodeWithContentDescription(context.stringResource(AYMR.strings.action_clear_search))
            .performClick()

        assertEquals(listOf<String?>(null), searches)
    }

    @Test
    fun badgeKeepsItsWidthOnANarrowScreen() {
        badge = 12
        state = BrowseScreenModel.State(section = BrowseSection.EXTENSIONS)
        show()
        val node = composeRule.onNodeWithContentDescription(badgeDescription(12), useUnmergedTree = true)
        val wide = node.getUnclippedBoundsInRoot().let { it.right - it.left }

        width = 320.dp
        composeRule.waitForIdle()
        val narrow = node.getUnclippedBoundsInRoot().let { it.right - it.left }

        assertEquals(wide.value, narrow.value, 0.5f)
    }
}
