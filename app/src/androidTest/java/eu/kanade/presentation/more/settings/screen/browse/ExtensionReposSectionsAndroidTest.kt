package eu.kanade.presentation.more.settings.screen.browse

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import cafe.adriel.voyager.navigator.Navigator
import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.ui.browse.BrowseMedia
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import mihon.domain.extensionrepo.model.ExtensionRepo
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.i18n.MR

@RunWith(AndroidJUnit4::class)
class ExtensionReposSectionsAndroidTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun conflictDialogOfTheHiddenSectionStillShows() {
        val animeModel = model()
        val mangaModel = model()
        composeRule.setContent {
            Host { ExtensionReposSectionsContent(BrowseMedia.ANIME, null, animeModel, mangaModel) }
        }
        composeRule.waitUntil(WAIT_MILLIS) { mangaModel.state.value is RepoScreenState.Success }

        mangaModel.showDialog(RepoDialog.Conflict(repo("old"), repo("new")))

        composeRule.onNodeWithText(context.stringResource(MR.strings.action_replace_repo_title)).assertIsDisplayed()
    }

    @Test
    fun addRepoButtonHasAName() {
        val animeModel = model()
        val mangaModel = model()
        composeRule.setContent {
            Host { ExtensionReposSectionsContent(BrowseMedia.ALL, null, animeModel, mangaModel) }
        }

        composeRule.onNodeWithContentDescription(context.stringResource(MR.strings.action_add_repo)).assertIsDisplayed()
    }

    @Test
    fun aDismissedAddRepoConfirmationDoesNotReturnAfterRestoration() {
        val url = "https://example.com/index.min.json"
        val animeModel = model()
        val mangaModel = model()
        val restoration = StateRestorationTester(composeRule)
        restoration.setContent {
            Host { ExtensionReposSectionsContent(BrowseMedia.MANGA, url, animeModel, mangaModel) }
        }
        val message = context.stringResource(MR.strings.add_repo_confirmation, url)
        composeRule.waitUntil(WAIT_MILLIS) {
            composeRule.onAllNodesWithText(message).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText(context.stringResource(MR.strings.action_cancel)).performClick()

        restoration.emulateSavedInstanceStateRestore()

        composeRule.waitForIdle()
        assertTrue(composeRule.onAllNodesWithText(message).fetchSemanticsNodes().isEmpty())
    }

    private fun model() = ExtensionReposScreenModel(FakeDependencies())

    private fun repo(name: String) = ExtensionRepo(
        baseUrl = "https://$name.example.com",
        name = name,
        shortName = name,
        website = "https://$name.example.com",
        signingKeyFingerprint = "fingerprint",
    )

    @Composable
    private fun Host(content: @Composable () -> Unit) {
        hostContent = content
        MaterialTheme { Navigator(HostScreen) }
    }

    private object HostScreen : Screen() {
        @Composable
        override fun Content() {
            hostContent()
        }
    }

    private class FakeDependencies : ExtensionReposScreenModel.Dependencies {
        private val repos = MutableStateFlow<List<ExtensionRepo>>(emptyList())

        override fun subscribeAll(): Flow<List<ExtensionRepo>> = repos

        override suspend fun createRepo(baseUrl: String) = ExtensionReposScreenModel.CreateResult.Success

        override suspend fun replaceRepo(newRepo: ExtensionRepo) = Unit

        override suspend fun updateAll() = Unit

        override suspend fun deleteRepo(baseUrl: String) = Unit
    }

    private companion object {
        const val WAIT_MILLIS = 5_000L
        var hostContent: @Composable () -> Unit = {}
    }
}
