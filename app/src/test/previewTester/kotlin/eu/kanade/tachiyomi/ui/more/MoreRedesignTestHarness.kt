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

abstract class MoreRedesignTestHarness {

    @get:Rule
    val composeRule = createComposeRule()

    protected var previousGraph: AppGraph? = null
    private val preferenceStore = InMemoryPreferenceStore()
    protected val basePreferences = BasePreferences(ApplicationProvider.getApplicationContext(), preferenceStore)
    protected val uiPreferences = UiPreferences(InMemoryPreferenceStore())

    private val mangaRunning = MutableStateFlow(false)
    protected val animeRunning = MutableStateFlow(false)
    private val mangaQueue = MutableStateFlow<List<MangaDownload>>(emptyList())
    protected val animeQueue = MutableStateFlow<List<AnimeDownload>>(emptyList())
    protected val pluginState = MutableStateFlow<LightNovelPluginUiState>(LightNovelPluginUiState.Disabled)
    protected val openedUris = mutableListOf<String>()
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
    protected val pluginLauncher = mockk<LightNovelPluginLauncher>(relaxed = true)
    private val pluginStateManager = mockk<LightNovelPluginStateManager>(relaxed = true) {
        every { uiState } returns pluginState
    }

    protected lateinit var rootNavigator: Navigator
    private lateinit var model: MoreScreenModel

    @Before
    fun setUp() {
        previousGraph = AppGraphHolder.graphOrNull
        AppGraphHolder.graph = mockk<AppGraph>(relaxed = true) {
            every { uiPreferences } returns this@MoreRedesignTestHarness.uiPreferences
        }
    }

    @After
    fun tearDown() {
        AppGraphHolder.graphOrNull = previousGraph
    }

    @Composable
    protected fun moreScreenFixture(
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

    protected fun openMore(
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

    protected fun endArrowsOfRow(title: String) = composeRule.onAllNodes(
        hasTestTag(SETTINGS_ROW_END_ARROW_TAG) and hasParent(hasAnyChild(hasText(title))),
        useUnmergedTree = true,
    )

    protected fun textLayout(text: String): TextLayoutResult {
        val results = mutableListOf<TextLayoutResult>()
        composeRule.onNodeWithText(text, useUnmergedTree = true)
            .fetchSemanticsNode()
            .config[SemanticsActions.GetTextLayoutResult]
            .action
            ?.invoke(results)
        return results.single()
    }

    protected fun pluginStatus(state: LightNovelPluginUiState): String? = when (state) {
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

    protected fun label(resource: StringResource) = string(resource)

    protected fun string(resource: StringResource) = context().stringResource(resource)

    protected fun plural(resource: PluralsResource, count: Int) =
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
