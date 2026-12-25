package eu.kanade.presentation.browse.globalsearch

import android.app.Application
import android.content.Context
import android.os.Looper
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import eu.kanade.tachiyomi.ui.browse.globalsearch.GlobalSearchScreenModel
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.i18n.MR

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [28])
class GlobalSearchFieldLayoutTest {
    // Runs after the Compose rule has closed the screen.
    @get:Rule(order = 0)
    val drainMainLooper = object : ExternalResource() {
        override fun after() = shadowOf(Looper.getMainLooper()).idle()
    }

    @get:Rule(order = 1)
    val composeRule = createComposeRule()

    @Test
    fun emptySearchFieldLeavesRoomForLeadingSearchIcon() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        composeRule.setContent {
            TachiyomiPreviewTheme {
                GlobalSearchRedesignScreen(
                    state = GlobalSearchScreenModel.State(),
                    navigateUp = {},
                    onChangeSearchQuery = {},
                    onSearch = {},
                    onChangeMedia = {},
                    onChangeSourceFilter = {},
                    onToggleResults = {},
                    animeState = { remember(it) { mutableStateOf(it) } },
                    mangaState = { remember(it) { mutableStateOf(it) } },
                    onClickSource = {},
                    onRetrySource = {},
                    onWebViewSource = {},
                    onClickAnime = {},
                    onClickManga = {},
                )
            }
        }

        val back = composeRule.onNodeWithContentDescription(
            context.stringResource(MR.strings.action_bar_up_description),
        ).getUnclippedBoundsInRoot()
        val placeholder = composeRule.onNodeWithText(
            context.stringResource(MR.strings.action_search_hint),
            useUnmergedTree = true,
        ).getUnclippedBoundsInRoot()

        val leadingSpace = placeholder.left - back.right
        assertTrue(
            "Expected at least 52 dp between Back and the placeholder, found $leadingSpace",
            leadingSpace >= 52.dp,
        )
    }
}
