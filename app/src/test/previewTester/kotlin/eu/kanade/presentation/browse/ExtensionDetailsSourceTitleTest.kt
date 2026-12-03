package eu.kanade.presentation.browse

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import eu.kanade.domain.extension.anime.interactor.AnimeExtensionSourceItem
import eu.kanade.domain.extension.manga.interactor.MangaExtensionSourceItem
import eu.kanade.presentation.browse.anime.AnimeExtensionDetailsScreen
import eu.kanade.presentation.browse.manga.MangaExtensionDetailsScreen
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import eu.kanade.tachiyomi.animesource.AnimeSource
import eu.kanade.tachiyomi.extension.anime.model.AnimeExtension
import eu.kanade.tachiyomi.extension.manga.model.MangaExtension
import eu.kanade.tachiyomi.source.MangaSource
import eu.kanade.tachiyomi.ui.browse.anime.extension.details.AnimeExtensionDetailsScreenModel
import eu.kanade.tachiyomi.ui.browse.manga.extension.details.MangaExtensionDetailsScreenModel
import io.mockk.every
import io.mockk.mockk
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowToast
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

@RunWith(RobolectricTestRunner::class)
@Config(application = android.app.Application::class, sdk = [28], qualifiers = "w411dp-h891dp")
class ExtensionDetailsSourceTitleTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun mangaSourceTitleUsesNameAndLanguageOnlyWhenNamesDiffer() {
        val extensionName = "Same Extension"
        val incognitoLabel = AtomicReference<String>()
        val differentName = mangaSource("Different Source", "en")
        val sameName = mangaSource(extensionName, "en")
        val state = MangaExtensionDetailsScreenModel.State(
            extension = mangaExtension(extensionName),
            _sources = persistentListOf(
                MangaExtensionSourceItem(differentName, enabled = true, labelAsName = true),
                MangaExtensionSourceItem(sameName, enabled = true, labelAsName = true),
            ),
        )

        composeRule.setContent {
            incognitoLabel.set(stringResource(MR.strings.pref_incognito_mode))
            TachiyomiPreviewTheme {
                MangaExtensionDetailsScreen(
                    navigateUp = {},
                    state = state,
                    onClickSourcePreferences = {},
                    onClickEnableAll = {},
                    onClickDisableAll = {},
                    onClickClearCookies = {},
                    onClickUninstall = {},
                    onClickSource = {},
                    onClickIncognito = {},
                    newUi = true,
                )
            }
        }

        composeRule.onNodeWithText("Different Source (English)").assertExists()
        composeRule.onNodeWithText("English", useUnmergedTree = true).assertExists()
        val incognitoSwitch = composeRule.onNodeWithContentDescription(incognitoLabel.get())
        incognitoSwitch.assertIsOff()
    }

    @Test
    fun animeSourceTitleUsesNameAndLanguageOnlyWhenNamesDiffer() {
        val extensionName = "Same Extension"
        val differentName = animeSource("Different Source", "en")
        val sameName = animeSource(extensionName, "en")
        val state = AnimeExtensionDetailsScreenModel.State(
            extension = animeExtension(extensionName),
            _sources = persistentListOf(
                AnimeExtensionSourceItem(differentName, enabled = true, labelAsName = true),
                AnimeExtensionSourceItem(sameName, enabled = true, labelAsName = true),
            ),
        )

        composeRule.setContent {
            TachiyomiPreviewTheme {
                AnimeExtensionDetailsScreen(
                    navigateUp = {},
                    state = state,
                    onClickSourcePreferences = {},
                    onClickEnableAll = {},
                    onClickDisableAll = {},
                    onClickClearCookies = {},
                    onClickUninstall = {},
                    onClickSource = {},
                    onClickIncognito = {},
                    newUi = true,
                )
            }
        }

        composeRule.onNodeWithText("Different Source (English)").assertExists()
        composeRule.onNodeWithText("English", useUnmergedTree = true).assertExists()
    }

    @Test
    fun mangaClearCookiesOverflowActionShowsConfirmation() {
        val state = MangaExtensionDetailsScreenModel.State(
            extension = mangaExtension("Test Extension"),
            _sources = persistentListOf(),
        )

        assertClearCookiesConfirmation { onClickClearCookies ->
            MangaExtensionDetailsScreen(
                navigateUp = {},
                state = state,
                onClickSourcePreferences = {},
                onClickEnableAll = {},
                onClickDisableAll = {},
                onClickClearCookies = onClickClearCookies,
                onClickUninstall = {},
                onClickSource = {},
                onClickIncognito = {},
            )
        }
    }

    @Test
    fun animeClearCookiesOverflowActionShowsConfirmation() {
        val state = AnimeExtensionDetailsScreenModel.State(
            extension = animeExtension("Test Extension"),
            _sources = persistentListOf(),
        )

        assertClearCookiesConfirmation { onClickClearCookies ->
            AnimeExtensionDetailsScreen(
                navigateUp = {},
                state = state,
                onClickSourcePreferences = {},
                onClickEnableAll = {},
                onClickDisableAll = {},
                onClickClearCookies = onClickClearCookies,
                onClickUninstall = {},
                onClickSource = {},
                onClickIncognito = {},
            )
        }
    }

    private fun assertClearCookiesConfirmation(screen: @Composable (onClickClearCookies: () -> Unit) -> Unit) {
        val clearCookiesCalls = AtomicInteger()
        val overflowLabel = AtomicReference<String>()
        val clearCookiesLabel = AtomicReference<String>()
        val toastLabel = AtomicReference<String>()

        composeRule.setContent {
            overflowLabel.set(stringResource(MR.strings.action_menu_overflow_description))
            clearCookiesLabel.set(stringResource(MR.strings.pref_clear_cookies))
            toastLabel.set(stringResource(MR.strings.cookies_cleared))
            TachiyomiPreviewTheme {
                screen { clearCookiesCalls.incrementAndGet() }
            }
        }

        composeRule.onNodeWithContentDescription(overflowLabel.get()).performClick()
        composeRule.onNodeWithText(clearCookiesLabel.get()).performClick()

        assertEquals(1, clearCookiesCalls.get())
        assertEquals(toastLabel.get(), ShadowToast.getTextOfLatestToast())
    }

    private fun mangaSource(name: String, language: String) = mockk<MangaSource>(relaxed = true).also { source ->
        every { source.id } returns name.hashCode().toLong()
        every { source.name } returns name
        every { source.lang } returns language
        every { source.toString() } returns name
    }

    private fun animeSource(name: String, language: String) = mockk<AnimeSource>(relaxed = true).also { source ->
        every { source.id } returns name.hashCode().toLong()
        every { source.name } returns name
        every { source.lang } returns language
        every { source.toString() } returns name
    }

    private fun mangaExtension(name: String) = MangaExtension.Installed(
        name = name,
        pkgName = "eu.kanade.tachiyomi.extension.test",
        versionName = "1.0",
        versionCode = 1,
        libVersion = 1.0,
        lang = "all",
        isNsfw = false,
        pkgFactory = null,
        sources = emptyList(),
        icon = null,
        isShared = false,
        signatureHash = "",
    )

    private fun animeExtension(name: String) = AnimeExtension.Installed(
        name = name,
        pkgName = "eu.kanade.tachiyomi.animeextension.test",
        versionName = "1.0",
        versionCode = 1,
        libVersion = 1.0,
        lang = "all",
        isNsfw = false,
        pkgFactory = null,
        sources = emptyList(),
        icon = null,
        isShared = false,
        signatureHash = "",
    )
}
