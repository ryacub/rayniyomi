package eu.kanade.tachiyomi.ui.more

import android.app.Application
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasAnyChild
import androidx.compose.ui.test.hasParent
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.Navigator
import cafe.adriel.voyager.navigator.NavigatorDisposeBehavior
import cafe.adriel.voyager.navigator.currentOrThrow
import cafe.adriel.voyager.navigator.tab.CurrentTab
import cafe.adriel.voyager.navigator.tab.TabNavigator
import dev.icerock.moko.resources.PluralsResource
import dev.icerock.moko.resources.StringResource
import dev.zacsweers.metrox.viewmodel.LocalMetroViewModelFactory
import eu.kanade.domain.base.BasePreferences
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.domain.ui.model.NavStyle
import eu.kanade.presentation.more.MoreScreen
import eu.kanade.presentation.more.lightNovelInstallErrorMessageRes
import eu.kanade.presentation.more.lightNovelPluginDiagnosticMessage
import eu.kanade.presentation.more.settings.widget.SETTINGS_ROW_END_ARROW_TAG
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.data.download.anime.AnimeDownloadManager
import eu.kanade.tachiyomi.data.download.anime.model.AnimeDownload
import eu.kanade.tachiyomi.data.download.manga.MangaDownloadManager
import eu.kanade.tachiyomi.data.download.manga.model.MangaDownload
import eu.kanade.tachiyomi.di.AppGraph
import eu.kanade.tachiyomi.di.AppGraphHolder
import eu.kanade.tachiyomi.di.AppViewModelFactory
import eu.kanade.tachiyomi.feature.novel.IncompatibleReason
import eu.kanade.tachiyomi.feature.novel.LightNovelPluginCompatibilityCategory
import eu.kanade.tachiyomi.feature.novel.LightNovelPluginDiagnostics
import eu.kanade.tachiyomi.feature.novel.LightNovelPluginLauncher
import eu.kanade.tachiyomi.feature.novel.LightNovelPluginManager
import eu.kanade.tachiyomi.feature.novel.LightNovelPluginStateManager
import eu.kanade.tachiyomi.feature.novel.LightNovelPluginUiState
import eu.kanade.tachiyomi.ui.category.CategoriesTab
import eu.kanade.tachiyomi.ui.download.DownloadsTab
import eu.kanade.tachiyomi.ui.setting.PlayerSettingsScreen
import eu.kanade.tachiyomi.ui.setting.SettingsScreen
import eu.kanade.tachiyomi.ui.stats.StatsTab
import eu.kanade.tachiyomi.ui.updates.InMemoryPreferenceStore
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import tachiyomi.core.common.i18n.pluralStringResource
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [34], qualifiers = "w411dp-h1200dp")
class MoreRedesignTest {

    @get:Rule
    val composeRule = createComposeRule()

    private var previousGraph: AppGraph? = null
    private val preferenceStore = InMemoryPreferenceStore()
    private val basePreferences = BasePreferences(ApplicationProvider.getApplicationContext(), preferenceStore)
    private val uiPreferences = UiPreferences(InMemoryPreferenceStore())

    private val mangaRunning = MutableStateFlow(false)
    private val animeRunning = MutableStateFlow(false)
    private val mangaQueue = MutableStateFlow<List<MangaDownload>>(emptyList())
    private val animeQueue = MutableStateFlow<List<AnimeDownload>>(emptyList())
    private val pluginState = MutableStateFlow<LightNovelPluginUiState>(LightNovelPluginUiState.Disabled)
    private val openedUris = mutableListOf<String>()
    private val uriHandler = object : UriHandler {
        override fun openUri(uri: String) {
            openedUris += uri
        }
    }

    private val sharedMangaDownload = mockk<MangaDownload>(relaxed = true)
    private val mangaDownloadManager = mockk<MangaDownloadManager>(relaxed = true) {
        every { isDownloaderRunning } returns mangaRunning
        every { queueState } returns mangaQueue
    }
    private val animeDownloadManager = mockk<AnimeDownloadManager>(relaxed = true) {
        every { isDownloaderRunning } returns animeRunning
        every { queueState } returns animeQueue
    }
    private val pluginLauncher = mockk<LightNovelPluginLauncher>(relaxed = true)
    private val pluginStateManager = mockk<LightNovelPluginStateManager>(relaxed = true) {
        every { uiState } returns pluginState
    }

    private lateinit var rootNavigator: Navigator
    private lateinit var model: MoreScreenModel

    @Before
    fun setUp() {
        previousGraph = AppGraphHolder.graphOrNull
        AppGraphHolder.graph = mockk<AppGraph>(relaxed = true) {
            every { uiPreferences } returns this@MoreRedesignTest.uiPreferences
        }
    }

    @After
    fun tearDown() {
        AppGraphHolder.graphOrNull = previousGraph
    }

    @Test
    fun pausedQueueShowsTheTotalAndOpensDownloads() {
        openMore(newUi = true, anime = 3, manga = 5)
        val expected = "${string(MR.strings.paused)} · 8"

        composeRule.onNodeWithText(expected, useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText(label(MR.strings.label_download_queue), useUnmergedTree = true).performClick()
        composeRule.waitForIdle()
        assertTrue(rootNavigator.lastItem is DownloadsTab)
    }

    @Test
    fun pausedCountUsesLocaleGrouping() {
        openMore(newUi = true, manga = 1234)
        val expected = "${string(MR.strings.paused)} · 1,234"

        composeRule.onNodeWithText(expected, useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun pausedQueueIsAnnouncedWithItsDownloads() {
        openMore(newUi = true, anime = 3, manga = 5)
        val expected = "${label(MR.strings.label_download_queue)}, ${string(MR.strings.paused)}, " +
            plural(MR.plurals.download_queue_summary, 8)

        composeRule.onNodeWithContentDescription(expected, useUnmergedTree = true).assertExists()
    }

    @Test
    fun rowsThatOpenPagesHaveAnArrow() {
        openMore(newUi = true)
        val pageRows = listOf(
            label(MR.strings.label_download_queue),
            label(AYMR.strings.general_categories),
            label(MR.strings.label_stats),
            label(MR.strings.label_data_storage),
            label(MR.strings.label_settings),
            label(AYMR.strings.label_player_settings),
            label(MR.strings.pref_category_about),
        )
        pageRows.forEach { title ->
            endArrowsOfRow(title).assertCountEquals(1)
        }
        endArrowsOfRow(label(MR.strings.label_help)).assertCountEquals(0)
        endArrowsOfRow(label(MR.strings.label_downloaded_only)).assertCountEquals(0)
        endArrowsOfRow(label(MR.strings.pref_incognito_mode)).assertCountEquals(0)
    }

    @Test
    fun busyAndBlockedPluginRowsDoNothing() {
        openMore(newUi = true, plugin = LightNovelPluginUiState.Downloading)
        val states = listOf(
            LightNovelPluginUiState.Downloading,
            LightNovelPluginUiState.Installing,
            LightNovelPluginUiState.Blocked("Policy reason"),
            LightNovelPluginUiState.Blocked(""),
        )
        states.forEach { state ->
            pluginState.value = state
            composeRule.waitForIdle()
            val rowTitle = label(AYMR.strings.pref_category_light_novels)
            val status = pluginStatus(state)!!
            composeRule.onNodeWithText(status, useUnmergedTree = true).assertIsDisplayed()
            val row = composeRule.onNodeWithText(rowTitle)
            row.assertIsNotEnabled()
            row.assertHasNoClickAction()
            endArrowsOfRow(rowTitle).assertCountEquals(0)
            composeRule.onNodeWithText(status, useUnmergedTree = true).performTouchInput { click() }
            composeRule.waitForIdle()
            assertEquals(1, rootNavigator.size)
            verify(exactly = 0) { pluginLauncher.launchLibrary() }
        }
    }

    @Test
    fun pluginRowsThatNeedAnInstallOpenSettings() {
        openMore(newUi = true, plugin = LightNovelPluginUiState.Missing)
        val incompatibleData = LightNovelPluginDiagnostics(
            packageName = LightNovelPluginManager.PLUGIN_PACKAGE_NAME,
            installedVersionCode = 42L,
            signedAndTrusted = true,
            compatibility = LightNovelPluginCompatibilityCategory.API_MISMATCH,
            pluginApiVersion = 1,
            expectedPluginApiVersion = 2,
            hostVersionCode = 343L,
        )
        val states = buildList {
            add(LightNovelPluginUiState.Missing)
            add(
                LightNovelPluginUiState.Incompatible(
                    reason = IncompatibleReason.API_MISMATCH,
                    diagnostics = incompatibleData,
                ),
            )
            add(
                LightNovelPluginUiState.Incompatible(
                    reason = IncompatibleReason.UNTRUSTED,
                    diagnostics = incompatibleData.copy(signedAndTrusted = false),
                ),
            )
            LightNovelPluginManager.InstallErrorCode.entries.forEach {
                add(LightNovelPluginUiState.InstallFailed(it))
            }
        }
        states.forEach { state ->
            pluginState.value = state
            composeRule.waitForIdle()
            val rowTitle = label(AYMR.strings.pref_category_light_novels)
            val status = pluginStatus(state)!!
            composeRule.onNodeWithText(status, useUnmergedTree = true).assertIsDisplayed()
            endArrowsOfRow(rowTitle).assertCountEquals(1)
            composeRule.onNodeWithText(rowTitle, useUnmergedTree = true).performClick()
            composeRule.waitForIdle()
            assertTrue(rootNavigator.lastItem is SettingsScreen)
            composeRule.runOnIdle { rootNavigator.popUntilRoot() }
            composeRule.waitForIdle()
        }
    }

    @Test
    @Config(qualifiers = "w320dp-h1200dp")
    fun longPluginStatusWrapsAtLargeText() {
        val diagnostic = LightNovelPluginDiagnostics(
            packageName = LightNovelPluginManager.PLUGIN_PACKAGE_NAME,
            installedVersionCode = 42L,
            signedAndTrusted = true,
            compatibility = LightNovelPluginCompatibilityCategory.API_MISMATCH,
            pluginApiVersion = 1,
            expectedPluginApiVersion = 2,
            hostVersionCode = 343L,
        )
        val incompatible = LightNovelPluginUiState.Incompatible(
            reason = IncompatibleReason.API_MISMATCH,
            diagnostics = diagnostic,
        )
        val blocked = LightNovelPluginUiState.Blocked(List(60) { "reason" }.joinToString(" "))
        openMore(newUi = true, plugin = incompatible, fontScale = 2f)

        listOf(incompatible, blocked).forEach { state ->
            pluginState.value = state
            composeRule.waitForIdle()
            val expected = pluginStatus(state)!!
            composeRule.onNode(hasScrollAction()).performScrollToNode(hasText(expected, substring = true))
            composeRule.waitForIdle()
            val layout = textLayout(expected)
            assertTrue("Expected no clipped plugin status", !layout.hasVisualOverflow)
            assertTrue("Expected the status to wrap", layout.lineCount > 1)
        }
    }

    @Test
    fun changingThePreferenceChangesTheOpenScreen() {
        uiPreferences.newUi().set(false)
        openMore(newUi = false)
        val categories = label(AYMR.strings.general_categories)
        endArrowsOfRow(categories).assertCountEquals(0)

        uiPreferences.newUi().set(true)
        composeRule.waitForIdle()
        endArrowsOfRow(categories).assertCountEquals(1)
    }

    @Test
    fun downloadingAndStoppedKeepTheirText() {
        openMore(newUi = true, anime = 8, running = true)
        composeRule.onNodeWithText(plural(MR.plurals.download_queue_summary, 8)).assertIsDisplayed()
        animeRunning.value = false
        animeQueue.value = emptyList()
        composeRule.waitForIdle()
        composeRule.onNodeWithText(label(MR.strings.label_download_queue)).assertIsDisplayed()
    }

    @Test
    fun readyPluginOpensTheLibrary() {
        openMore(newUi = true, plugin = LightNovelPluginUiState.Ready)
        val rowTitle = label(AYMR.strings.pref_category_light_novels)
        composeRule.onNodeWithText(rowTitle, useUnmergedTree = true).assertIsDisplayed()
        endArrowsOfRow(rowTitle).assertCountEquals(0)
        composeRule.onNodeWithText(label(AYMR.strings.light_novel_plugin_action_install), useUnmergedTree = true)
            .assertDoesNotExist()
        composeRule.onNodeWithText(rowTitle, useUnmergedTree = true).performClick()
        composeRule.waitForIdle()
        verify(exactly = 1) { pluginLauncher.launchLibrary() }
        assertEquals(1, rootNavigator.size)
    }

    @Test
    fun disabledPluginHasNoRowAndOrderStays() {
        openMore(newUi = true, plugin = LightNovelPluginUiState.Disabled)
        composeRule.onNodeWithText(label(AYMR.strings.pref_category_light_novels), useUnmergedTree = true)
            .assertDoesNotExist()
        val titles = listOf(
            label(MR.strings.label_downloaded_only),
            label(MR.strings.pref_incognito_mode),
            label(MR.strings.label_download_queue),
            label(AYMR.strings.general_categories),
            label(MR.strings.label_stats),
            label(MR.strings.label_data_storage),
            label(MR.strings.label_settings),
            label(AYMR.strings.label_player_settings),
            label(MR.strings.pref_category_about),
            label(MR.strings.label_help),
        )
        val tops = titles.map { title ->
            composeRule.onNodeWithText(title, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.top
        }
        tops.zipWithNext().forEach { (first, second) ->
            assertTrue("Expected row order to increase", first < second)
        }
    }

    @Test
    fun switchesWriteTheirPreferences() {
        openMore(newUi = true)
        composeRule.onNodeWithText(label(MR.strings.label_downloaded_only)).performClick()
        composeRule.onNodeWithText(label(MR.strings.pref_incognito_mode)).performClick()
        composeRule.waitForIdle()
        assertTrue(basePreferences.downloadedOnly().get())
        assertTrue(basePreferences.incognitoMode().get())
    }

    @Test
    fun rowsKeepTheirDestinations() {
        openMore(newUi = true)
        val rows = listOf(
            label(AYMR.strings.general_categories) to CategoriesTab::class.java,
            label(MR.strings.label_stats) to StatsTab::class.java,
            label(AYMR.strings.label_player_settings) to PlayerSettingsScreen::class.java,
            label(MR.strings.label_data_storage) to SettingsScreen::class.java,
            label(MR.strings.label_settings) to SettingsScreen::class.java,
            label(MR.strings.pref_category_about) to SettingsScreen::class.java,
        )
        rows.forEach { (title, expected) ->
            composeRule.onNodeWithText(title).performClick()
            composeRule.waitForIdle()
            assertTrue(rootNavigator.lastItem.javaClass == expected)
            composeRule.runOnIdle { rootNavigator.popUntilRoot() }
            composeRule.waitForIdle()
        }
        composeRule.onNodeWithText(label(MR.strings.label_help)).performClick()
        composeRule.waitForIdle()
        assertEquals(listOf(eu.kanade.tachiyomi.core.common.Constants.URL_HELP), openedUris)
        assertEquals(1, rootNavigator.size)
    }

    @Test
    fun reselectOpensSettings() {
        openMore(newUi = true)
        runBlocking { MoreTab.onReselect(rootNavigator) }
        composeRule.waitForIdle()
        assertTrue(rootNavigator.lastItem is SettingsScreen)
    }

    @Test
    fun movedTabRowShowsOnlyWhenConfigured() {
        var showMovedTab by mutableStateOf(true)
        var clicks = 0
        composeRule.setContent {
            TachiyomiPreviewTheme {
                if (showMovedTab) {
                    MoreScreenFixture(
                        newLook = true,
                        navStyle = NavStyle.MOVE_MANGA_TO_MORE,
                        altTitle = "Manga library",
                        onClickAlt = { clicks += 1 },
                    )
                } else {
                    MoreScreenFixture(newLook = true)
                }
            }
        }
        composeRule.waitForIdle()
        val movedTitle = "Manga library"
        composeRule.onNodeWithText(movedTitle, useUnmergedTree = true).assertIsDisplayed()
        endArrowsOfRow(movedTitle).assertCountEquals(1)
        composeRule.onNodeWithText(movedTitle).performClick()
        composeRule.waitForIdle()
        assertEquals(1, clicks)

        showMovedTab = false
        composeRule.waitForIdle()
        composeRule.onNodeWithText(movedTitle, useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun emptyPausedQueueShowsPausedOnly() {
        composeRule.setContent {
            TachiyomiPreviewTheme {
                MoreScreenFixture(newLook = true, queue = DownloadQueueState.Paused(0))
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText(string(MR.strings.paused), useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithContentDescription(label(MR.strings.label_download_queue), substring = true)
            .assertDoesNotExist()
    }

    @Test
    fun moreScreenKeepsTheOldLookByDefault() {
        composeRule.setContent {
            TachiyomiPreviewTheme {
                MoreScreenFixture(
                    newLook = null,
                    queue = DownloadQueueState.Paused(8),
                )
            }
        }
        composeRule.waitForIdle()
        val paused = "${string(MR.strings.paused)} • ${plural(MR.plurals.download_queue_summary, 8)}"
        composeRule.onNodeWithText(paused, useUnmergedTree = true).assertIsDisplayed()
        endArrowsOfRow(label(AYMR.strings.general_categories)).assertCountEquals(0)
    }

    @Test
    fun activeRowsAreTallEnough() {
        composeRule.setContent {
            TachiyomiPreviewTheme {
                MoreScreenFixture(newLook = true)
            }
        }
        composeRule.waitForIdle()
        listOf(
            label(MR.strings.label_downloaded_only),
            label(MR.strings.pref_incognito_mode),
            label(MR.strings.label_download_queue),
            label(AYMR.strings.general_categories),
            label(MR.strings.label_stats),
            label(MR.strings.label_data_storage),
            label(MR.strings.label_settings),
            label(AYMR.strings.label_player_settings),
            label(MR.strings.pref_category_about),
            label(MR.strings.label_help),
        ).forEach { title ->
            val bounds = composeRule.onNodeWithText(title).getBoundsInRoot()
            val height = bounds.bottom - bounds.top
            assertTrue("Expected $title to be at least 48 dp tall", height >= 48.dp)
        }
    }

    @Test
    fun oldLookStaysTheSame() {
        openMore(
            newUi = false,
            anime = 3,
            manga = 5,
            plugin = LightNovelPluginUiState.Downloading,
        )
        val paused = "${string(MR.strings.paused)} • ${plural(MR.plurals.download_queue_summary, 8)}"
        composeRule.onNodeWithText(paused, useUnmergedTree = true).assertIsDisplayed()
        listOf(
            label(MR.strings.label_download_queue),
            label(AYMR.strings.general_categories),
            label(MR.strings.label_stats),
            label(MR.strings.label_data_storage),
            label(MR.strings.label_settings),
            label(AYMR.strings.label_player_settings),
            label(MR.strings.pref_category_about),
        ).forEach { title ->
            endArrowsOfRow(title).assertCountEquals(0)
        }
        val pluginTitle = label(AYMR.strings.pref_category_light_novels)
        composeRule.onNodeWithText(pluginTitle).assertIsEnabled()
        composeRule.onNodeWithText(pluginTitle).assertHasClickAction()
    }

    @Composable
    private fun MoreScreenFixture(
        newLook: Boolean?,
        queue: DownloadQueueState = DownloadQueueState.Stopped,
        navStyle: NavStyle? = null,
        altTitle: String = "",
        onClickAlt: () -> Unit = {},
    ) {
        val common: @Composable (Boolean) -> Unit = { look ->
            MoreScreen(
                downloadQueueStateProvider = { queue },
                downloadedOnly = false,
                onDownloadedOnlyChange = {},
                incognitoMode = false,
                onIncognitoModeChange = {},
                navStyle = navStyle,
                altTitle = altTitle,
                onClickAlt = onClickAlt,
                onClickDownloadQueue = {},
                onClickCategories = {},
                onClickStats = {},
                onClickStorage = {},
                onClickDataAndStorage = {},
                onClickPlayerSettings = {},
                onClickSettings = {},
                onClickAbout = {},
                newLook = look,
            )
        }
        if (newLook == null) {
            MoreScreen(
                downloadQueueStateProvider = { queue },
                downloadedOnly = false,
                onDownloadedOnlyChange = {},
                incognitoMode = false,
                onIncognitoModeChange = {},
                navStyle = navStyle,
                altTitle = altTitle,
                onClickAlt = onClickAlt,
                onClickDownloadQueue = {},
                onClickCategories = {},
                onClickStats = {},
                onClickStorage = {},
                onClickDataAndStorage = {},
                onClickPlayerSettings = {},
                onClickSettings = {},
                onClickAbout = {},
            )
        } else {
            common(newLook)
        }
    }

    private fun openMore(
        newUi: Boolean,
        anime: Int = 0,
        manga: Int = 0,
        running: Boolean = false,
        plugin: LightNovelPluginUiState = LightNovelPluginUiState.Disabled,
        fontScale: Float = 1f,
    ) {
        uiPreferences.newUi().set(newUi)
        mangaRunning.value = running
        animeRunning.value = running
        mangaQueue.value = List(manga) { sharedMangaDownload }
        animeQueue.value = if (anime == 0) emptyList() else List(anime) { sharedAnimeDownload }
        pluginState.value = plugin
        model = MoreScreenModel(
            downloadManager = mangaDownloadManager,
            animeDownloadManager = animeDownloadManager,
            preferences = basePreferences,
            pluginLauncher = pluginLauncher,
            stateManager = pluginStateManager,
        )
        if (anime + manga > 0) {
            runBlocking { model.downloadQueueState.first { it != DownloadQueueState.Stopped } }
        }
        val factory = AppViewModelFactory(
            viewModelProviders = mapOf(MoreScreenModel::class to { model }),
            assistedFactoryProviders = emptyMap(),
            manualAssistedFactoryProviders = emptyMap(),
        )
        composeRule.setContent {
            TachiyomiPreviewTheme {
                CompositionLocalProvider(
                    LocalMetroViewModelFactory provides factory,
                    LocalUriHandler provides uriHandler,
                ) {
                    val density = LocalDensity.current
                    CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                        Navigator(
                            screen = HomeHostScreen,
                            disposeBehavior = NavigatorDisposeBehavior(
                                disposeNestedNavigators = false,
                                disposeSteps = true,
                            ),
                        ) { navigator ->
                            rootNavigator = navigator
                            HomeHostScreen.Content()
                        }
                    }
                }
            }
        }
        composeRule.waitForIdle()
    }

    private val sharedAnimeDownload = mockk<AnimeDownload>(relaxed = true)

    private fun endArrowsOfRow(title: String) = composeRule.onAllNodes(
        hasTestTag(SETTINGS_ROW_END_ARROW_TAG) and hasParent(hasAnyChild(hasText(title))),
        useUnmergedTree = true,
    )

    private fun textLayout(text: String): TextLayoutResult {
        val results = mutableListOf<TextLayoutResult>()
        composeRule.onNodeWithText(text, useUnmergedTree = true)
            .fetchSemanticsNode()
            .config[SemanticsActions.GetTextLayoutResult]
            .action
            ?.invoke(results)
        return results.single()
    }

    private fun pluginStatus(state: LightNovelPluginUiState): String? = when (state) {
        LightNovelPluginUiState.Disabled,
        LightNovelPluginUiState.Ready,
        -> null
        LightNovelPluginUiState.Missing -> string(AYMR.strings.light_novel_plugin_action_install)
        LightNovelPluginUiState.Downloading -> string(AYMR.strings.light_novel_plugin_status_downloading)
        LightNovelPluginUiState.Installing -> string(AYMR.strings.light_novel_plugin_status_waiting_for_install)
        is LightNovelPluginUiState.Incompatible -> {
            val message = lightNovelPluginDiagnosticMessage(state)
            context().stringResource(message.resource, *message.arguments.toTypedArray())
        }
        is LightNovelPluginUiState.InstallFailed ->
            context().stringResource(lightNovelInstallErrorMessageRes(state.errorCode))
        is LightNovelPluginUiState.Blocked -> state.reason.ifEmpty {
            string(AYMR.strings.light_novel_plugin_status_blocked)
        }
    }

    private fun label(resource: StringResource) = string(resource)

    private fun string(resource: StringResource) = context().stringResource(resource)

    private fun plural(resource: PluralsResource, count: Int) =
        context().pluralStringResource(resource, count, count)

    private fun context() = ApplicationProvider.getApplicationContext<Application>()

    private object HomeHostScreen : Screen() {
        @Composable
        override fun Content() {
            val navigator = LocalNavigator.currentOrThrow
            TabNavigator(MoreTab) {
                CompositionLocalProvider(LocalNavigator provides navigator) {
                    CurrentTab()
                }
            }
        }
    }
}
