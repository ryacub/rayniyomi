package eu.kanade.presentation.browse

import android.app.Application
import android.content.Context
import android.graphics.Rect
import android.view.ContextThemeWrapper
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import androidx.preference.PreferenceCategory
import androidx.preference.SwitchPreferenceCompat
import androidx.test.core.app.ApplicationProvider
import eu.kanade.presentation.DefaultThemeCases
import eu.kanade.presentation.PaletteThemeCases
import eu.kanade.presentation.ThemeCase
import eu.kanade.presentation.ThemeScene
import eu.kanade.presentation.countOf
import eu.kanade.presentation.pixelBounds
import eu.kanade.presentation.textColorsIn
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.extension.InstallStep
import eu.kanade.tachiyomi.extension.manga.model.MangaExtension
import eu.kanade.tachiyomi.ui.browse.BrowseExtensionActions
import eu.kanade.tachiyomi.ui.browse.BrowseExtensionGroups
import eu.kanade.tachiyomi.ui.browse.BrowseExtensionKind
import eu.kanade.tachiyomi.ui.browse.BrowseExtensionRow
import eu.kanade.tachiyomi.ui.browse.BrowseListLoad
import eu.kanade.tachiyomi.ui.browse.BrowseMedia
import eu.kanade.tachiyomi.ui.browse.manga.extension.MangaExtensionUiModel
import eu.kanade.tachiyomi.ui.browse.sourceprefs.SourcePreferencesContent
import eu.kanade.tachiyomi.ui.browse.sourceprefs.buildSourcePreferenceScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [34], qualifiers = "w390dp-h1600dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SmallNoteColorsTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context: Application = ApplicationProvider.getApplicationContext()
    private val scene by lazy { ThemeScene(composeRule) }

    @Test
    fun `small notes use the quiet text color in the default theme`() = assertSmallNotes(DefaultThemeCases)

    @Test
    fun `small notes use the quiet text color in the Doom and Matrix palettes`() =
        assertSmallNotes(PaletteThemeCases)

    private fun assertSmallNotes(cases: List<ThemeCase>) {
        scene.start()
        cases.forEach { case ->
            scene.show(case) { BrowseSectionHeader(title = "Today", count = null) }
            assertQuiet(case, "TODAY")

            scene.show(case) { Extensions(extensionGroups(available = true), repoCount = 1) }
            assertQuiet(case, context.stringResource(AYMR.strings.browse_extensions_hint))
            val tag = context.stringResource(MR.strings.ext_nsfw_short)
            assertQuiet(case, tag)
            assertTagBorder(case, tag)

            scene.show(case) { Extensions(extensionGroups(available = false), repoCount = 0) }
            assertQuiet(case, context.stringResource(AYMR.strings.browse_no_repos_for_media))

            scene.show(case) { Sources() }
            assertQuiet(case, context.stringResource(AYMR.strings.browse_source_actions_hint))

            val themed = ContextThemeWrapper(context, R.style.Theme_Tachiyomi)
            val preferences = themed.getSharedPreferences("small-notes", Context.MODE_PRIVATE)
            val screen = buildSourcePreferenceScreen(themed, preferences) { screen ->
                val category = PreferenceCategory(screen.context).apply { title = "Category" }
                screen.addPreference(category)
                category.addPreference(
                    SwitchPreferenceCompat(screen.context).apply {
                        key = "switch"
                        title = "Switch"
                    },
                )
            }
            scene.show(case) {
                SourcePreferencesContent(
                    preferenceScreen = screen,
                    sourcePreferences = preferences,
                    contentPadding = PaddingValues(),
                    newUi = true,
                )
            }
            assertQuiet(case, "CATEGORY")
        }
    }

    private fun assertQuiet(case: ThemeCase, text: String) {
        val bounds = composeRule.onNodeWithText(text, useUnmergedTree = true).pixelBounds()
        val expected: List<Color> = listOf(scene.colors.onSurfaceVariant)
        assertEquals("$case $text", expected, composeRule.textColorsIn(bounds))
    }

    private fun assertTagBorder(case: ThemeCase, tag: String) {
        val text = composeRule.onNodeWithText(tag, useUnmergedTree = true).pixelBounds()
        val inset = with(composeRule.density) { BORDER_SEARCH_DP.dp.roundToPx() }
        val area = Rect(text.left - inset, text.top - inset, text.right + inset, text.bottom + inset)
        assertTrue("$case tag border", scene.bitmap().countOf(scene.colors.outline, area) > 0)
    }

    private companion object {
        // The tag border is inside the 6 dp horizontal padding around the text.
        const val BORDER_SEARCH_DP = 8
    }
}

@Composable
private fun Extensions(groups: BrowseExtensionGroups, repoCount: Int) {
    BrowseExtensionsContent(
        media = BrowseMedia.MANGA,
        groups = groups,
        query = "",
        showPermissionBanner = false,
        repoCount = repoCount,
        contentPadding = PaddingValues(),
        actions = BrowseExtensionActions(),
    )
}

@Composable
private fun Sources() {
    BrowseSourcesContent(
        media = BrowseMedia.MANGA,
        load = BrowseListLoad(rows = emptyList(), isLoading = false),
        lastUsed = null,
        query = "",
        contentPadding = PaddingValues(),
        dataSaverEnabled = false,
        isCloudStream = { false },
        onGlobalSearch = {},
        onOpen = { _, _ -> },
        onPin = {},
        onOptions = {},
    )
}

private fun extensionGroups(available: Boolean): BrowseExtensionGroups {
    val extension = MangaExtension.Available(
        name = "Available",
        pkgName = "test.available",
        versionName = "1.4.2",
        versionCode = 2,
        libVersion = 1.4,
        lang = "en",
        isNsfw = true,
        sources = emptyList(),
        apkName = "test.apk",
        iconUrl = "",
        repoUrl = "",
        signingKeyFingerprint = "hash",
    )
    val row = BrowseExtensionRow.Manga(
        MangaExtensionUiModel.Item(extension, InstallStep.Idle),
        BrowseExtensionKind.AVAILABLE,
    )
    return BrowseExtensionGroups(
        updates = emptyList(),
        needsAction = emptyList(),
        installed = emptyList(),
        available = if (available) listOf("en" to listOf(row)) else emptyList(),
        isLoading = false,
        isRefreshing = false,
    )
}
