package eu.kanade.tachiyomi.ui.updates

import android.app.Application
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.FlipToBack
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.components.MediaChip
import eu.kanade.presentation.components.TabContent
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import kotlinx.collections.immutable.persistentListOf
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [34])
class UpdatesMediaScaffoldTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun setScaffold(numberTitle: Int) {
        composeRule.setContent {
            TachiyomiPreviewTheme {
                UpdatesMediaScaffold(
                    chips = listOf(
                        MediaChip(UpdatesMedia.ANIME, "Anime", Icons.Outlined.PlayCircle),
                        MediaChip(UpdatesMedia.MANGA, "Manga", Icons.Outlined.Book),
                    ),
                    selected = UpdatesMedia.ANIME,
                    onSelect = {},
                    tab = TabContent(
                        titleRes = MR.strings.label_recent_updates,
                        actions = persistentListOf(
                            AppBar.Action(
                                title = stringResource(MR.strings.action_select_all),
                                icon = Icons.Outlined.SelectAll,
                                onClick = {},
                            ),
                            AppBar.Action(
                                title = stringResource(MR.strings.action_select_inverse),
                                icon = Icons.Outlined.FlipToBack,
                                onClick = {},
                            ),
                        ),
                        content = { _, _ -> },
                        numberTitle = numberTitle,
                    ),
                )
            }
        }
    }

    @Test
    fun `selection mode shows select all and select inverse and hides the chips`() {
        setScaffold(numberTitle = 1)

        composeRule.onNodeWithContentDescription("Select all").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Select inverse").assertIsDisplayed()
        composeRule.onNodeWithText("Anime").assertDoesNotExist()
        composeRule.onNodeWithText("Manga").assertDoesNotExist()
    }

    @Test
    fun `without a selection the chips and the actions show`() {
        setScaffold(numberTitle = 0)

        composeRule.onNodeWithText("Anime").assertIsDisplayed()
        composeRule.onNodeWithText("Manga").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Select all").assertIsDisplayed()
    }
}
