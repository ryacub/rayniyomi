package eu.kanade.presentation.browse

import android.app.Application
import android.content.Context
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import dev.icerock.moko.resources.StringResource
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import eu.kanade.tachiyomi.extension.InstallStep
import eu.kanade.tachiyomi.extension.anime.model.AnimeExtension
import eu.kanade.tachiyomi.extension.manga.model.MangaExtension
import eu.kanade.tachiyomi.ui.browse.BrowseExtensionActions
import eu.kanade.tachiyomi.ui.browse.BrowseExtensionGroups
import eu.kanade.tachiyomi.ui.browse.BrowseExtensionKind
import eu.kanade.tachiyomi.ui.browse.BrowseExtensionRow
import eu.kanade.tachiyomi.ui.browse.BrowseMedia
import eu.kanade.tachiyomi.ui.browse.anime.extension.AnimeExtensionUiModel
import eu.kanade.tachiyomi.ui.browse.manga.extension.MangaExtensionUiModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.i18n.MR

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [34], qualifiers = "w320dp-h891dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class BrowseExtensionButtonsTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val opened = mutableListOf<String>()
    private val acted = mutableListOf<String>()
    private var installStep by mutableStateOf(InstallStep.Idle)
    private lateinit var colors: ColorScheme

    @Test
    fun `update and install have a 48 dp high touch area`() {
        show()

        button(MR.strings.ext_update).assertHeightIsEqualTo(48.dp)
        button(MR.strings.ext_install).assertHeightIsEqualTo(48.dp)
    }

    @Test
    fun `update and install text mixes 70 percent primary with onSurface`() {
        show()

        val expected = colors.primary.copy(alpha = 0.7f).compositeOver(colors.onSurface)
        assertEquals(expected, textLayout(MR.strings.ext_update).layoutInput.style.color)
        assertEquals(expected, textLayout(MR.strings.ext_install).layoutInput.style.color)
    }

    @Test
    fun `a tap on each corner and edge of the touch area acts and does not open the row`() {
        show()

        assertEquals(emptyList<Offset>(), missedTouchPoints(MR.strings.ext_update, UPDATABLE))
        assertEquals(emptyList<Offset>(), missedTouchPoints(MR.strings.ext_install, INSTALLABLE))
        assertEquals(emptyList<String>(), opened)
    }

    @Test
    fun `a tap 4 dp above the visible top edge acts and does not open the row`() {
        show()

        button(MR.strings.ext_update).performTouchInput { click(Offset(centerX, 2.dp.toPx())) }
        button(MR.strings.ext_install).performTouchInput { click(Offset(centerX, 2.dp.toPx())) }

        assertEquals(listOf(UPDATABLE, INSTALLABLE), acted)
        assertEquals(emptyList<String>(), opened)
    }

    @Test
    fun `a tap on the row outside the touch area opens the row`() {
        show()

        listOf(MR.strings.ext_update, MR.strings.ext_install).forEach { label ->
            button(label).performTouchInput { click(Offset(-6.dp.toPx(), centerY)) }
            button(label).performTouchInput { click(Offset(centerX, -4.dp.toPx())) }
        }

        assertEquals(listOf(UPDATABLE, UPDATABLE, INSTALLABLE, INSTALLABLE), opened)
        assertEquals(emptyList<String>(), acted)
    }

    @Test
    fun `cancel replaces the button and keeps the 48 dp action area`() {
        show()
        val expected = with(composeRule.density) { 48.dp.toPx() }
        composeRule.onNodeWithText(UPDATABLE).assertHeightIsEqualTo(64.dp)
        composeRule.onNodeWithText(INSTALLABLE).assertHeightIsEqualTo(64.dp)
        assertEquals(expected, touchHeight(MR.strings.ext_update), 0.5f)
        assertEquals(expected, touchHeight(MR.strings.ext_install), 0.5f)

        composeRule.runOnIdle { installStep = InstallStep.Downloading }

        button(MR.strings.ext_update).assertDoesNotExist()
        button(MR.strings.ext_install).assertDoesNotExist()
        val cancel = composeRule.onAllNodesWithContentDescription(context.stringResource(MR.strings.action_cancel))
        cancel.assertCountEquals(2)
        cancel.fetchSemanticsNodes().forEach { assertEquals(expected, it.touchBoundsInRoot.height, 0.5f) }
    }

    @Test
    @Config(qualifiers = "de-w320dp-h891dp")
    fun `long labels at 200 percent text are not cut off`() {
        show(fontScale = 2f)

        listOf(MR.strings.ext_update, MR.strings.ext_install).forEach { label ->
            val layout = textLayout(label)
            val buttonSize = button(label).fetchSemanticsNode().size
            assertFalse("text height", layout.didOverflowHeight)
            repeat(layout.lineCount) { line ->
                assertTrue("width of line $line", layout.multiParagraph.getLineWidth(line) <= layout.size.width + 1f)
            }
            assertTrue("text is wider than the button", layout.size.width <= buttonSize.width)
            assertTrue("text is higher than the button", layout.size.height <= buttonSize.height)
        }
    }

    private fun show(fontScale: Float = 1f) {
        composeRule.setContent {
            val density = LocalDensity.current.density
            CompositionLocalProvider(LocalDensity provides Density(density, fontScale)) {
                TachiyomiPreviewTheme {
                    colors = MaterialTheme.colorScheme
                    BrowseExtensionsContent(
                        media = BrowseMedia.ALL,
                        groups = groups(),
                        query = "",
                        showPermissionBanner = false,
                        repoCount = 1,
                        contentPadding = PaddingValues(),
                        actions = BrowseExtensionActions(
                            onOpen = { opened += it.name },
                            onUpdate = { acted += it.name },
                            onInstall = { acted += it.name },
                        ),
                    )
                }
            }
        }
        composeRule.waitForIdle()
    }

    private fun button(label: StringResource) = composeRule.onNodeWithText(context.stringResource(label))

    private fun touchHeight(label: StringResource) = button(label).fetchSemanticsNode().touchBoundsInRoot.height

    private fun textLayout(label: StringResource): TextLayoutResult {
        val results = mutableListOf<TextLayoutResult>()
        val action = button(label).fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action!!
        check(action(results)) { "No text layout" }
        return results.single()
    }

    private fun missedTouchPoints(label: StringResource, name: String): List<Offset> {
        val size = button(label).fetchSemanticsNode().size
        val xs = listOf(1f, size.width / 2f, size.width - 2f)
        val ys = listOf(1f, size.height / 2f, size.height - 2f)
        return xs.flatMap { x -> ys.map { y -> Offset(x, y) } }.filter { point ->
            acted.clear()
            button(label).performTouchInput { click(point) }
            composeRule.waitForIdle()
            acted != listOf(name)
        }
    }

    private fun groups() = BrowseExtensionGroups(
        updates = listOf(updatable()),
        needsAction = emptyList(),
        installed = emptyList(),
        available = listOf("en" to listOf(installable())),
        isLoading = false,
        isRefreshing = false,
    )

    private fun updatable() = BrowseExtensionRow.Manga(
        MangaExtensionUiModel.Item(
            MangaExtension.Installed(
                name = UPDATABLE,
                pkgName = "m.updatable",
                versionName = "1.0",
                versionCode = 1,
                libVersion = 1.0,
                lang = "en",
                isNsfw = false,
                pkgFactory = null,
                sources = emptyList(),
                icon = null,
                hasUpdate = true,
                isShared = false,
                signatureHash = "hash",
            ),
            installStep,
        ),
        BrowseExtensionKind.UPDATE,
    )

    private fun installable() = BrowseExtensionRow.Anime(
        AnimeExtensionUiModel.Item(
            AnimeExtension.Available(
                name = INSTALLABLE,
                pkgName = "a.installable",
                versionName = "1.0",
                versionCode = 1,
                libVersion = 1.0,
                lang = "en",
                isNsfw = false,
                sources = emptyList(),
                apkName = "a.installable.apk",
                iconUrl = "",
                repoUrl = "https://example.test",
                signingKeyFingerprint = "hash",
            ),
            installStep,
        ),
        BrowseExtensionKind.AVAILABLE,
    )

    private companion object {
        const val UPDATABLE = "Updatable"
        const val INSTALLABLE = "Installable"
    }
}
