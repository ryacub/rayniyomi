package eu.kanade.presentation.browse

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import cafe.adriel.voyager.navigator.Navigator
import dev.icerock.moko.resources.StringResource
import eu.kanade.presentation.browse.anime.AnimeExtensionScreen
import eu.kanade.presentation.browse.manga.MangaExtensionScreen
import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.extension.InstallStep
import eu.kanade.tachiyomi.extension.anime.model.AnimeExtension
import eu.kanade.tachiyomi.extension.manga.model.MangaExtension
import eu.kanade.tachiyomi.ui.browse.anime.extension.AnimeExtensionUiModel
import eu.kanade.tachiyomi.ui.browse.anime.extension.AnimeExtensionsScreenModel
import eu.kanade.tachiyomi.ui.browse.manga.extension.MangaExtensionUiModel
import eu.kanade.tachiyomi.ui.browse.manga.extension.MangaExtensionsScreenModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import kotlin.math.abs

@RunWith(AndroidJUnit4::class)
class ExtensionListUpdateAndroidTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun animeExtensionMovesToInstalledInOneCleanStep() {
        val updating = animeExtension("AnimeToki", "test.anime.toki", hasUpdate = true)
        val other = animeExtension("AnimeKai", "test.anime.kai", hasUpdate = false)
        var state by mutableStateOf(
            animeState(
                MR.strings.ext_updates_pending to listOf(updating to InstallStep.Installing),
                MR.strings.ext_installed to listOf(other to InstallStep.Idle),
            ),
        )
        composeRule.setContent {
            ScreenHost {
                AnimeExtensionScreen(
                    state = state,
                    contentPadding = PaddingValues(),
                    searchQuery = null,
                    onLongClickItem = {},
                    onClickItemCancel = {},
                    onClickItemDismiss = {},
                    onOpenWebView = {},
                    onInstallExtension = {},
                    onUninstallExtension = {},
                    onUpdateExtension = {},
                    onRetryExtension = {},
                    onTrustExtension = {},
                    onOpenExtension = {},
                    onClickUpdateAll = {},
                    onRefresh = {},
                )
            }
        }

        assertRowMovesCleanly(row = "AnimeToki", otherRow = "AnimeKai") {
            state = animeState(
                MR.strings.ext_installed to listOf(
                    other to InstallStep.Idle,
                    updating.copy(versionCode = 3, hasUpdate = false) to InstallStep.Installing,
                ),
            )
        }
    }

    @Test
    fun mangaExtensionMovesToInstalledInOneCleanStep() {
        val updating = mangaExtension("MangaToki", "test.manga.toki", hasUpdate = true)
        val other = mangaExtension("MangaKai", "test.manga.kai", hasUpdate = false)
        var state by mutableStateOf(
            mangaState(
                MR.strings.ext_updates_pending to listOf(updating to InstallStep.Installing),
                MR.strings.ext_installed to listOf(other to InstallStep.Idle),
            ),
        )
        composeRule.setContent {
            ScreenHost {
                MangaExtensionScreen(
                    state = state,
                    contentPadding = PaddingValues(),
                    searchQuery = null,
                    onLongClickItem = {},
                    onClickItemCancel = {},
                    onClickItemDismiss = {},
                    onOpenWebView = {},
                    onInstallExtension = {},
                    onUninstallExtension = {},
                    onUpdateExtension = {},
                    onRetryExtension = {},
                    onTrustExtension = {},
                    onOpenExtension = {},
                    onClickUpdateAll = {},
                    onRefresh = {},
                )
            }
        }

        assertRowMovesCleanly(row = "MangaToki", otherRow = "MangaKai") {
            state = mangaState(
                MR.strings.ext_installed to listOf(
                    other to InstallStep.Idle,
                    updating.copy(versionCode = 3, hasUpdate = false) to InstallStep.Installing,
                ),
            )
        }
    }

    @Test
    fun animeFailedInstallShowsInstallFailedWithRetryAndDismiss() {
        val failed = animeAvailable("AnimeToki", "test.anime.toki")
        assertFailureRow(
            text = AYMR.strings.ext_install_failed,
            expectInstall = true,
            show = { actions ->
                AnimeExtensionScreen(
                    state = animeState("x" to listOf(failed to InstallStep.Error)),
                    contentPadding = PaddingValues(),
                    searchQuery = null,
                    onLongClickItem = {},
                    onClickItemCancel = {},
                    onClickItemDismiss = { actions.dismiss() },
                    onOpenWebView = {},
                    onInstallExtension = { actions.install() },
                    onUninstallExtension = {},
                    onUpdateExtension = {},
                    onRetryExtension = { actions.retry() },
                    onTrustExtension = {},
                    onOpenExtension = {},
                    onClickUpdateAll = {},
                    onRefresh = {},
                )
            },
        )
    }

    @Test
    fun animeFailedUpdateShowsUpdateFailedWithRetryAndDismiss() {
        val failed = animeExtension("AnimeToki", "test.anime.toki", hasUpdate = true)
        assertFailureRow(
            text = AYMR.strings.ext_update_failed,
            expectInstall = false,
            show = { actions ->
                AnimeExtensionScreen(
                    state = animeState(MR.strings.ext_updates_pending to listOf(failed to InstallStep.Error)),
                    contentPadding = PaddingValues(),
                    searchQuery = null,
                    onLongClickItem = {},
                    onClickItemCancel = {},
                    onClickItemDismiss = { actions.dismiss() },
                    onOpenWebView = {},
                    onInstallExtension = {},
                    onUninstallExtension = {},
                    onUpdateExtension = {},
                    onRetryExtension = { actions.retry() },
                    onTrustExtension = {},
                    onOpenExtension = {},
                    onClickUpdateAll = {},
                    onRefresh = {},
                )
            },
        )
    }

    @Test
    fun mangaFailedInstallShowsInstallFailedWithRetryAndDismiss() {
        val failed = mangaAvailable("MangaToki", "test.manga.toki")
        assertFailureRow(
            text = AYMR.strings.ext_install_failed,
            expectInstall = true,
            show = { actions ->
                MangaExtensionScreen(
                    state = mangaState("x" to listOf(failed to InstallStep.Error)),
                    contentPadding = PaddingValues(),
                    searchQuery = null,
                    onLongClickItem = {},
                    onClickItemCancel = {},
                    onClickItemDismiss = { actions.dismiss() },
                    onOpenWebView = {},
                    onInstallExtension = { actions.install() },
                    onUninstallExtension = {},
                    onUpdateExtension = {},
                    onRetryExtension = { actions.retry() },
                    onTrustExtension = {},
                    onOpenExtension = {},
                    onClickUpdateAll = {},
                    onRefresh = {},
                )
            },
        )
    }

    @Test
    fun mangaFailedUpdateShowsUpdateFailedWithRetryAndDismiss() {
        val failed = mangaExtension("MangaToki", "test.manga.toki", hasUpdate = true)
        assertFailureRow(
            text = AYMR.strings.ext_update_failed,
            expectInstall = false,
            show = { actions ->
                MangaExtensionScreen(
                    state = mangaState(MR.strings.ext_updates_pending to listOf(failed to InstallStep.Error)),
                    contentPadding = PaddingValues(),
                    searchQuery = null,
                    onLongClickItem = {},
                    onClickItemCancel = {},
                    onClickItemDismiss = { actions.dismiss() },
                    onOpenWebView = {},
                    onInstallExtension = {},
                    onUninstallExtension = {},
                    onUpdateExtension = {},
                    onRetryExtension = { actions.retry() },
                    onTrustExtension = {},
                    onOpenExtension = {},
                    onClickUpdateAll = {},
                    onRefresh = {},
                )
            },
        )
    }

    private class FailureActions {
        var retried = 0
        var installed = 0
        var dismissed = 0

        fun retry() {
            retried++
        }

        fun install() {
            installed++
        }

        fun dismiss() {
            dismissed++
        }
    }

    private fun assertFailureRow(
        text: StringResource,
        expectInstall: Boolean,
        show: @Composable (FailureActions) -> Unit,
    ) {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val actions = FailureActions()
        composeRule.setContent {
            ScreenHost { show(actions) }
        }

        composeRule.onNodeWithText(context.stringResource(text)).assertIsDisplayed()
        composeRule.onNodeWithContentDescription(context.stringResource(MR.strings.action_retry)).performClick()
        composeRule.onNodeWithContentDescription(context.stringResource(MR.strings.action_close)).performClick()
        assertEquals(if (expectInstall) 1 else 0, actions.installed)
        assertEquals(if (expectInstall) 0 else 1, actions.retried)
        assertEquals(1, actions.dismissed)
    }

    private fun assertRowMovesCleanly(row: String, otherRow: String, completeUpdate: () -> Unit) {
        val installedHeader = InstrumentationRegistry.getInstrumentation().targetContext
            .stringResource(MR.strings.ext_installed)
        composeRule.waitForIdle()
        val pendingTop = bounds(row).top
        assertTrue("$row must show its icon before the update completes", iconIsDrawn(row))

        composeRule.mainClock.autoAdvance = false
        completeUpdate()
        repeat(FRAMES_TO_CHECK) { frame ->
            composeRule.mainClock.advanceTimeByFrame()
            if (frame == 0) {
                assertTrue("Frame 0: $row must keep its icon while it moves", iconIsDrawn(row))
            }
            val rowBounds = bounds(row)
            listOf(installedHeader, otherRow).forEach { neighbour ->
                val neighbourBounds = bounds(neighbour)
                assertTrue(
                    "Frame $frame: $row at $rowBounds overlaps $neighbour at $neighbourBounds",
                    !overlapVertically(rowBounds, neighbourBounds),
                )
            }
        }

        assertTrue(
            "$row must move to the Installed section, not stay at $pendingTop",
            abs(bounds(row).top.value - pendingTop.value) > 1f,
        )
    }

    private fun bounds(text: String): DpRect = composeRule.onNodeWithText(text).getBoundsInRoot()

    private fun iconIsDrawn(row: String): Boolean {
        val pixels = composeRule.onNodeWithText(row).captureToImage().toPixelMap()
        val centerX = with(composeRule.density) { ICON_CENTER_X.roundToPx() }
        val centerY = pixels.height / 2
        val halfSide = with(composeRule.density) { ICON_SAMPLE_HALF_SIDE.roundToPx() }
        val colors = buildSet {
            for (x in centerX - halfSide..centerX + halfSide) {
                for (y in centerY - halfSide..centerY + halfSide) add(pixels[x, y])
            }
        }
        return colors.size > 1
    }

    private fun overlapVertically(first: DpRect, second: DpRect): Boolean =
        first.top.value < second.bottom.value - EDGE_TOLERANCE_DP &&
            second.top.value < first.bottom.value - EDGE_TOLERANCE_DP

    private fun animeExtension(name: String, pkgName: String, hasUpdate: Boolean) = AnimeExtension.Installed(
        name = name,
        pkgName = pkgName,
        versionName = "16.2",
        versionCode = 2,
        libVersion = 16.0,
        lang = "en",
        isNsfw = false,
        pkgFactory = null,
        sources = emptyList(),
        icon = null,
        hasUpdate = hasUpdate,
        isShared = true,
        signatureHash = "hash",
    )

    private fun mangaExtension(name: String, pkgName: String, hasUpdate: Boolean) = MangaExtension.Installed(
        name = name,
        pkgName = pkgName,
        versionName = "1.4.2",
        versionCode = 2,
        libVersion = 1.4,
        lang = "en",
        isNsfw = false,
        pkgFactory = null,
        sources = emptyList(),
        icon = null,
        hasUpdate = hasUpdate,
        isShared = true,
        signatureHash = "hash",
    )

    private fun animeHeader(header: Any): AnimeExtensionUiModel.Header = when (header) {
        is StringResource -> AnimeExtensionUiModel.Header.Resource(header)
        else -> AnimeExtensionUiModel.Header.Text(header.toString())
    }

    private fun mangaHeader(header: Any): MangaExtensionUiModel.Header = when (header) {
        is StringResource -> MangaExtensionUiModel.Header.Resource(header)
        else -> MangaExtensionUiModel.Header.Text(header.toString())
    }

    private fun animeAvailable(name: String, pkgName: String) = AnimeExtension.Available(
        name = name,
        pkgName = pkgName,
        versionName = "16.2",
        versionCode = 2,
        libVersion = 16.0,
        lang = "en",
        isNsfw = false,
        sources = emptyList(),
        apkName = "$pkgName.apk",
        iconUrl = "",
        repoUrl = "https://example.test/repo",
        signingKeyFingerprint = "hash",
    )

    private fun mangaAvailable(name: String, pkgName: String) = MangaExtension.Available(
        name = name,
        pkgName = pkgName,
        versionName = "1.4.2",
        versionCode = 2,
        libVersion = 1.4,
        lang = "en",
        isNsfw = false,
        sources = emptyList(),
        apkName = "$pkgName.apk",
        iconUrl = "",
        repoUrl = "https://example.test/repo",
        signingKeyFingerprint = "hash",
    )

    private fun animeState(
        vararg sections: Pair<Any, List<Pair<AnimeExtension, InstallStep>>>,
    ) = AnimeExtensionsScreenModel.State(
        isLoading = false,
        items = sections.associateTo(linkedMapOf()) { (header, items) ->
            animeHeader(header) to
                items.map { (extension, step) -> AnimeExtensionUiModel.Item(extension, step) }
        },
    )

    private fun mangaState(
        vararg sections: Pair<Any, List<Pair<MangaExtension, InstallStep>>>,
    ) = MangaExtensionsScreenModel.State(
        isLoading = false,
        items = sections.associateTo(linkedMapOf()) { (header, items) ->
            mangaHeader(header) to
                items.map { (extension, step) -> MangaExtensionUiModel.Item(extension, step) }
        },
    )

    @Composable
    private fun ScreenHost(content: @Composable () -> Unit) {
        MaterialTheme {
            Navigator(HostScreen) { content() }
        }
    }

    private object HostScreen : Screen() {
        @Composable
        override fun Content() {
            Text(text = "Host")
        }
    }

    private companion object {
        const val FRAMES_TO_CHECK = 60
        const val EDGE_TOLERANCE_DP = 0.5f

        // Row start padding (16 dp) plus half of the 40 dp icon box. The install spinner draws only the box edge.
        val ICON_CENTER_X = 36.dp
        val ICON_SAMPLE_HALF_SIDE = 6.dp
    }
}
