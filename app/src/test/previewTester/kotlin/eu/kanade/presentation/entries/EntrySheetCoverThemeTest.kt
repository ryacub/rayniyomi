package eu.kanade.presentation.entries

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import cafe.adriel.voyager.core.screen.Screen
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.intercept.Interceptor
import coil3.request.ErrorResult
import coil3.request.ImageRequest
import coil3.request.ImageResult
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.domain.ui.model.AppTheme
import eu.kanade.presentation.components.NavigatorAdaptiveSheet
import eu.kanade.presentation.entries.components.EntrySheetCoverTheme
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import eu.kanade.presentation.theme.cover.CoverThemePaletteService
import eu.kanade.presentation.theme.cover.StrongestHuePalette
import eu.kanade.presentation.theme.cover.coverThemeCacheKey
import eu.kanade.tachiyomi.data.download.anime.model.AnimeDownload
import eu.kanade.tachiyomi.di.AppGraph
import eu.kanade.tachiyomi.di.AppGraphHolder
import eu.kanade.tachiyomi.ui.entries.anime.EpisodeList
import eu.kanade.tachiyomi.ui.entries.common.EntryNumberRange
import eu.kanade.tachiyomi.ui.library.all.AllSettingsPage
import eu.kanade.tachiyomi.ui.updates.InMemoryPreferenceStore
import io.mockk.every
import io.mockk.mockk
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
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.domain.items.episode.model.Episode
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import java.io.IOException
import java.util.concurrent.CopyOnWriteArrayList

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [34], qualifiers = "w411dp-h891dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class EntrySheetCoverThemeTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val context get() = ApplicationProvider.getApplicationContext<Application>()
    private var previousGraph: AppGraph? = null
    private lateinit var ui: UiPreferences
    private lateinit var appScheme: ColorScheme

    private val anime = Anime.create().copy(
        id = 7L,
        thumbnailUrl = "https://example.org/a.jpg",
        coverLastModified = 3L,
        title = "Fixture Anime",
        episodeFlags = Anime.EPISODE_SHOW_UNSEEN,
        seasonFlags = Anime.SEASON_SHOW_UNSEEN,
    )
    private val manga = Manga.create().copy(
        id = 8L,
        thumbnailUrl = "https://example.org/m.jpg",
        coverLastModified = 4L,
        title = "Fixture Manga",
        chapterFlags = Manga.CHAPTER_SHOW_UNREAD,
    )

    @Before
    fun setUp() {
        composeRule.activity.setTheme(eu.kanade.tachiyomi.R.style.Theme_Tachiyomi)
        previousGraph = AppGraphHolder.graphOrNull
        val store = InMemoryPreferenceStore()
        val basePreferences = eu.kanade.domain.base.BasePreferences(context, store)
        ui = UiPreferences(InMemoryPreferenceStore())
        val graph = mockk<AppGraph>(relaxed = true)
        every { graph.basePreferences } returns basePreferences
        every { graph.uiPreferences } returns ui
        AppGraphHolder.graph = graph
        ui.newUi().set(true)
        ui.dynamicEntryCoverTheming().set(true)
        CoverThemePaletteService.clearHueCache()
        observed.clear()
        answerCovers { ErrorResult(null, it, IOException("no cover")) }
    }

    @After
    fun tearDown() {
        AppGraphHolder.graphOrNull = previousGraph
    }

    private fun text(res: dev.icerock.moko.resources.StringResource) = context.stringResource(res)

    private fun episode(id: Long) = EpisodeList.Item(
        episode = Episode.create().copy(id = id, name = "Episode $id", episodeNumber = id.toDouble()),
        downloadState = AnimeDownload.State.NOT_DOWNLOADED,
        downloadProgress = 0,
    )

    @Composable
    private fun EpisodeDialog(
        episodes: List<EpisodeList.Item>,
        range: EntryNumberRange?,
        page: AllSettingsPage,
    ) {
        eu.kanade.presentation.entries.anime.EpisodeSettingsDialog(
            onDismissRequest = {},
            anime = anime,
            onDownloadFilterChanged = {},
            onUnseenFilterChanged = {},
            onBookmarkedFilterChanged = {},
            onFillermarkedFilterChanged = {},
            onSortModeChanged = {},
            onDisplayModeChanged = {},
            onShowPreviewsEnabled = {},
            onShowSummariesEnabled = {},
            onSetAsDefault = {},
            episodes = episodes,
            visibleEpisodes = episodes,
            range = range,
            newUi = true,
            page = page,
        )
    }

    @Composable
    private fun ChapterDialog(scanlators: Set<String>) {
        eu.kanade.presentation.entries.manga.ChapterSettingsDialog(
            onDismissRequest = {},
            manga = manga,
            onDownloadFilterChanged = {},
            onUnreadFilterChanged = {},
            onBookmarkedFilterChanged = {},
            scanlatorFilterActive = false,
            onScanlatorFilterClicked = {},
            onSortModeChanged = {},
            onDisplayModeChanged = {},
            onSetAsDefault = {},
            onResetToDefault = {},
            availableScanlators = scanlators,
            excludedScanlators = emptySet(),
            newUi = true,
            page = AllSettingsPage.FILTER,
        )
    }

    @Composable
    private fun SeasonDialog() {
        eu.kanade.presentation.entries.anime.SeasonSettingsDialog(
            onDismissRequest = {},
            anime = anime,
            onDownloadFilterChanged = {},
            onUnseenFilterChanged = {},
            onStartedFilterChanged = {},
            onCompletedFilterChanged = {},
            onBookmarkedFilterChanged = {},
            onFillermarkedFilterChanged = {},
            onSortModeChanged = {},
            onDisplayGridModeChanged = {},
            onDisplayGridSizeChanged = {},
            onOverlayDownloadedChanged = {},
            onOverlayUnseenChanged = {},
            onOverlayLocalChanged = {},
            onOverlayLangChanged = {},
            onOverlayContinueChanged = {},
            onDisplayModeChanged = {},
            onSetAsDefault = {},
            newUi = true,
            page = AllSettingsPage.FILTER,
        )
    }

    @Composable
    private fun Probe() {
        observed += MaterialTheme.colorScheme
    }

    private inner class ProbeScreen : Screen {
        @Composable
        override fun Content() {
            Probe()
            Box(Modifier.padding(32.dp)) {
                Text(PROBE)
            }
        }
    }

    @Composable
    private fun AnimeSheetTheme(anime: Anime, content: @Composable () -> Unit) {
        EntrySheetCoverTheme(
            coverData = anime,
            cacheKey = coverThemeCacheKey(anime),
            content = {
                Probe()
                content()
            },
        )
    }

    @Composable
    private fun MangaSheetTheme(manga: Manga, content: @Composable () -> Unit) {
        EntrySheetCoverTheme(
            coverData = manga,
            cacheKey = coverThemeCacheKey(manga),
            content = {
                Probe()
                content()
            },
        )
    }

    private fun answerCovers(answer: (ImageRequest) -> ImageResult): List<Any> {
        val requests = CopyOnWriteArrayList<Any>()
        SingletonImageLoader.setUnsafe(
            ImageLoader.Builder(context)
                .components {
                    add(
                        Interceptor { chain ->
                            requests += chain.request.data
                            answer(chain.request)
                        },
                    )
                }
                .build(),
        )
        return requests
    }

    private fun show(isAmoled: Boolean = false, sheet: @Composable () -> Unit) {
        composeRule.setContent {
            TachiyomiPreviewTheme(appTheme = AppTheme.DEFAULT, isAmoled = isAmoled) {
                appScheme = MaterialTheme.colorScheme
                sheet()
            }
        }
        composeRule.waitForIdle()
    }

    private fun palette(isDark: Boolean = false, amoled: Boolean = false) =
        StrongestHuePalette.colorScheme(HUE, isDark, amoled, appScheme)

    private fun assertColors(expected: ColorScheme, actual: ColorScheme = observed.last()) {
        assertEquals(expected.primary, actual.primary)
        assertEquals(expected.secondaryContainer, actual.secondaryContainer)
        assertEquals(expected.surfaceContainer, actual.surfaceContainer)
        assertEquals(expected.surfaceContainerHigh, actual.surfaceContainerHigh)
    }

    private fun assertBackground(expected: Color, node: SemanticsNodeInteraction) {
        val pixels = node.captureToImage().toPixelMap()
        val actual = pixels[0, 0].toArgb()
        val center = pixels[pixels.width / 2, pixels.height / 2].toArgb()
        assertTrue(
            "expected=${expected.toArgb()} actual=$actual center=$center size=${pixels.width}x${pixels.height}",
            actual == expected.toArgb(),
        )
    }

    private fun assertPill(expected: Color, name: String) {
        val pixels = composeRule.onNode(hasText(name) and hasClickAction()).captureToImage().toPixelMap()
        val found = (0 until pixels.width).any { x ->
            (0 until pixels.height).any { y -> pixels[x, y].toArgb() == expected.toArgb() }
        }
        assertTrue("$name has the pill color", found)
    }

    @Test
    fun `episode settings sheet has the page colors`() {
        CoverThemePaletteService.putHue(ANIME_KEY, HUE)
        show { AnimeSheetTheme(anime) { EpisodeDialog(emptyList(), null, AllSettingsPage.FILTER) } }
        assertColors(palette())
        assertBackground(palette().surfaceContainer, composeRule.onNodeWithText(text(MR.strings.action_filter)))
        assertPill(palette().secondaryContainer, text(AYMR.strings.action_filter_unseen))
    }

    @Test
    fun `season settings sheet has the page colors`() {
        CoverThemePaletteService.putHue(ANIME_KEY, HUE)
        show { AnimeSheetTheme(anime) { SeasonDialog() } }
        assertColors(palette())
        assertBackground(palette().surfaceContainer, composeRule.onNodeWithText(text(MR.strings.action_filter)))
        assertPill(palette().secondaryContainer, text(AYMR.strings.action_filter_unseen))
    }

    @Test
    fun `chapter settings sheet has the page colors`() {
        CoverThemePaletteService.putHue(MANGA_KEY, HUE)
        show { MangaSheetTheme(manga) { ChapterDialog(emptySet()) } }
        assertColors(palette())
        assertBackground(palette().surfaceContainer, composeRule.onNodeWithText(text(MR.strings.action_filter)))
        assertPill(palette().secondaryContainer, text(MR.strings.action_filter_unread))
    }

    @Test
    fun `anime tracking sheet has the page colors`() {
        CoverThemePaletteService.putHue(ANIME_KEY, HUE)
        show {
            AnimeSheetTheme(anime) {
                NavigatorAdaptiveSheet(screen = ProbeScreen(), enableSwipeDismiss = { true }, onDismissRequest = {})
            }
        }
        assertColors(palette())
        assertBackground(palette().surfaceContainerHigh, composeRule.onNodeWithText(PROBE, useUnmergedTree = true))
    }

    @Test
    fun `manga tracking sheet has the page colors`() {
        CoverThemePaletteService.putHue(MANGA_KEY, HUE)
        show {
            MangaSheetTheme(manga) {
                NavigatorAdaptiveSheet(screen = ProbeScreen(), enableSwipeDismiss = { true }, onDismissRequest = {})
            }
        }
        assertColors(palette())
        assertBackground(palette().surfaceContainerHigh, composeRule.onNodeWithText(PROBE, useUnmergedTree = true))
    }

    @Test
    fun `episode options sheet has the page colors`() {
        CoverThemePaletteService.putHue(ANIME_KEY, HUE)
        show {
            AnimeSheetTheme(anime) {
                NavigatorAdaptiveSheet(screen = ProbeScreen(), onDismissRequest = {})
            }
        }
        assertColors(palette())
        assertBackground(palette().surfaceContainerHigh, composeRule.onNodeWithText(PROBE, useUnmergedTree = true))
    }

    @Test
    fun `range page has the page colors`() {
        CoverThemePaletteService.putHue(ANIME_KEY, HUE)
        show {
            AnimeSheetTheme(anime) {
                EpisodeDialog((1L..101L).map(::episode), null, AllSettingsPage.FILTER)
            }
        }
        composeRule.onNodeWithContentDescription(text(AYMR.strings.episodes)).performClick()
        composeRule.waitForIdle()
        assertBackground(
            palette().surfaceContainer,
            composeRule.onNodeWithContentDescription(text(AYMR.strings.entry_sheet_range_from_label)),
        )
    }

    @Test
    fun `scanlator page has the page colors`() {
        CoverThemePaletteService.putHue(MANGA_KEY, HUE)
        show { MangaSheetTheme(manga) { ChapterDialog(setOf("Alpha", "Beta")) } }
        composeRule.onNodeWithText(text(MR.strings.scanlator)).performClick()
        composeRule.waitForIdle()
        assertBackground(
            palette().surfaceContainer,
            composeRule.onNodeWithText(text(AYMR.strings.entry_sheet_show_all)),
        )
    }

    @Test
    fun `stored hue gives the cover colors from the first composition`() {
        CoverThemePaletteService.putHue(ANIME_KEY, HUE)
        CoverThemePaletteService.putHue(MANGA_KEY, HUE)
        show {
            AnimeSheetTheme(anime) { Probe() }
            MangaSheetTheme(manga) { Probe() }
        }
        assertEquals(setOf(palette().primary), observed.map { it.primary }.toSet())
    }

    @Test
    fun `cover with no strong color gives the app colors`() {
        CoverThemePaletteService.putHue(ANIME_KEY, null)
        CoverThemePaletteService.putHue(MANGA_KEY, null)
        show {
            AnimeSheetTheme(anime) { Probe() }
            MangaSheetTheme(manga) { Probe() }
        }
        observed.forEach { assertColors(appScheme, it) }
    }

    @Test
    fun `failed cover gives the app colors`() {
        val requests = answerCovers { ErrorResult(null, it, IOException("no cover")) }
        show { AnimeSheetTheme(anime.copy(id = 99L)) { Probe() } }
        composeRule.waitUntil(5_000) { requests.isNotEmpty() }
        composeRule.waitForIdle()
        assertColors(appScheme)
    }

    @Test
    fun `cover setting off gives the app colors`() {
        ui.dynamicEntryCoverTheming().set(false)
        CoverThemePaletteService.putHue(ANIME_KEY, HUE)
        CoverThemePaletteService.putHue(MANGA_KEY, HUE)
        show {
            AnimeSheetTheme(anime) { Probe() }
            MangaSheetTheme(manga) { Probe() }
        }
        observed.forEach { assertColors(appScheme, it) }
    }

    @Test
    fun `old interface gives the app colors`() {
        ui.newUi().set(false)
        CoverThemePaletteService.putHue(ANIME_KEY, HUE)
        CoverThemePaletteService.putHue(MANGA_KEY, HUE)
        val requests = answerCovers { ErrorResult(null, it, IOException("no cover")) }
        show {
            AnimeSheetTheme(anime) { Probe() }
            MangaSheetTheme(manga) { Probe() }
        }
        observed.forEach { assertColors(appScheme, it) }
        assertTrue(requests.isEmpty())
    }

    @Test
    fun `cover setting changes an open sheet`() {
        CoverThemePaletteService.putHue(ANIME_KEY, HUE)
        show { AnimeSheetTheme(anime) { Probe() } }
        composeRule.runOnIdle { ui.dynamicEntryCoverTheming().set(false) }
        composeRule.waitUntil(5_000) { observed.last().primary == appScheme.primary }
        composeRule.runOnIdle { ui.dynamicEntryCoverTheming().set(true) }
        composeRule.waitUntil(5_000) { observed.last().primary == palette().primary }
    }

    @Test
    fun `new interface switch uses the current default of the cover setting`() {
        ui.dynamicEntryCoverTheming().delete()
        ui.newUi().set(false)
        CoverThemePaletteService.putHue(ANIME_KEY, HUE)
        show { AnimeSheetTheme(anime) { Probe() } }
        composeRule.runOnIdle { ui.newUi().set(true) }
        composeRule.waitUntil(5_000) { observed.last().primary == palette().primary }
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-night")
    fun `dark theme gives the dark cover colors`() {
        CoverThemePaletteService.putHue(ANIME_KEY, HUE)
        CoverThemePaletteService.putHue(MANGA_KEY, HUE)
        show {
            AnimeSheetTheme(anime) { Probe() }
            MangaSheetTheme(manga) { Probe() }
        }
        observed.forEach { assertColors(palette(isDark = true), it) }
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-night")
    fun `AMOLED gives the black cover colors`() {
        ui.themeDarkAmoled().set(true)
        CoverThemePaletteService.putHue(ANIME_KEY, HUE)
        CoverThemePaletteService.putHue(MANGA_KEY, HUE)
        show(isAmoled = true) {
            AnimeSheetTheme(anime) { Probe() }
            MangaSheetTheme(manga) { Probe() }
        }
        observed.forEach { assertColors(palette(isDark = true, amoled = true), it) }
    }

    private companion object {
        private const val HUE = 220f
        private const val PROBE = "probe"
        private const val ANIME_KEY = "anime;7;https://example.org/a.jpg;3"
        private const val MANGA_KEY = "manga;8;https://example.org/m.jpg;4"
        private val observed = CopyOnWriteArrayList<ColorScheme>()
    }
}
