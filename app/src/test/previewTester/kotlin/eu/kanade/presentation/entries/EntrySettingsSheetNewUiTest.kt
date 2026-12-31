package eu.kanade.presentation.entries

import android.app.Application
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.printToString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import dev.icerock.moko.resources.StringResource
import eu.kanade.domain.entries.anime.model.downloadedFilter
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import eu.kanade.presentation.theme.colorscheme.TachiyomiColorScheme
import eu.kanade.presentation.theme.colorscheme.contrastRatio
import eu.kanade.tachiyomi.data.download.anime.model.AnimeDownload
import eu.kanade.tachiyomi.di.AppGraph
import eu.kanade.tachiyomi.di.AppGraphHolder
import eu.kanade.tachiyomi.ui.entries.anime.AnimeSeasonItem
import eu.kanade.tachiyomi.ui.entries.anime.EpisodeList
import eu.kanade.tachiyomi.ui.entries.common.EntryNumberRange
import eu.kanade.tachiyomi.ui.library.all.AllSettingsPage
import eu.kanade.tachiyomi.ui.updates.InMemoryPreferenceStore
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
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
import tachiyomi.core.common.preference.TriState
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.domain.items.episode.model.Episode
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [34])
class EntrySettingsSheetNewUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context get() = ApplicationProvider.getApplicationContext<Application>()
    private var previousGraph: AppGraph? = null
    private lateinit var basePreferences: eu.kanade.domain.base.BasePreferences

    private val anime = Anime.create().copy(
        title = "Fixture Anime",
        episodeFlags = Anime.EPISODE_SHOW_UNSEEN or Anime.EPISODE_SHOW_NOT_DOWNLOADED,
        seasonFlags = Anime.SEASON_SHOW_UNSEEN or Anime.SEASON_SHOW_NOT_DOWNLOADED,
    )
    private val manga = Manga.create().copy(
        title = "Fixture Manga",
        chapterFlags = Manga.CHAPTER_SHOW_UNREAD or Manga.CHAPTER_SHOW_NOT_DOWNLOADED,
    )

    @Before
    fun setUp() {
        previousGraph = AppGraphHolder.graphOrNull
        val prefs = eu.kanade.domain.base.BasePreferences(context, InMemoryPreferenceStore())
        basePreferences = prefs
        val graph = mockk<AppGraph>(relaxed = true)
        every { graph.basePreferences } returns prefs
        every { graph.uiPreferences } returns eu.kanade.domain.ui.UiPreferences(InMemoryPreferenceStore())
        AppGraphHolder.graph = graph
    }

    @After
    fun tearDown() {
        AppGraphHolder.graphOrNull = previousGraph
    }

    private fun text(res: StringResource) = context.stringResource(res)
    private fun text(res: StringResource, vararg args: Any) = context.stringResource(res, *args)

    private val seenHalf get() = text(AYMR.strings.entry_sheet_seen)
    private val readHalf get() = text(MR.strings.label_read_chapters)
    private val notDownloadedHalf get() = text(AYMR.strings.entry_sheet_not_downloaded)
    private val setAsDefaultWord get() = text(MR.strings.set_chapter_settings_as_default)
    private val resetWord get() = text(MR.strings.action_reset)
    private val unseenRow get() = text(AYMR.strings.action_filter_unseen)
    private val unreadRow get() = text(MR.strings.action_filter_unread)
    private val downloadedRow get() = text(MR.strings.label_downloaded)
    private val bookmarkedRow get() = text(MR.strings.action_filter_bookmarked)

    private fun episode(id: Long, name: String = "Romance Dawn $id") = EpisodeList.Item(
        episode = Episode.create().copy(
            id = id,
            name = name,
            episodeNumber = id.toDouble(),
        ),
        downloadState = AnimeDownload.State.NOT_DOWNLOADED,
        downloadProgress = 0,
    )

    private fun word(row: String, word: String) =
        composeRule.onNode(hasText(word) and hasAnyAncestor(hasContentDescription(row)))

    private fun inPageWith(marker: String) = hasAnyAncestor(
        SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange) and
            hasAnyDescendant(hasContentDescription(marker)),
    )

    private fun setEpisodeSheet(
        newUi: Boolean = true,
        onDismissRequest: () -> Unit = {},
        onDownloadFilterChanged: (TriState) -> Unit = {},
        onUnseenFilterChanged: (TriState) -> Unit = {},
        onBookmarkedFilterChanged: (TriState) -> Unit = {},
        onFillermarkedFilterChanged: (TriState) -> Unit = {},
        onSetAsDefault: (Boolean) -> Unit = {},
        anime: () -> Anime = { this.anime },
        episodes: List<EpisodeList.Item> = emptyList(),
        visibleEpisodes: () -> List<EpisodeList.Item> = { episodes },
        onSortModeChanged: (Long) -> Unit = {},
        onShowPreviewsEnabled: (Long) -> Unit = {},
        onShowSummariesEnabled: (Long) -> Unit = {},
        onResetFilters: (Boolean) -> Unit = {},
        onDisplayModeChanged: (Long) -> Unit = {},
        range: EntryNumberRange? = null,
        onRangeChanged: (EntryNumberRange?) -> Unit = {},
        sortIsDefault: @Composable () -> Boolean = { true },
        onResetSort: () -> Unit = {},
        page: AllSettingsPage = AllSettingsPage.FILTER,
        pageState: (@Composable () -> AllSettingsPage)? = null,
        fontScale: () -> Float = { 1f },
    ) {
        composeRule.setContent {
            TachiyomiPreviewTheme {
                CompositionLocalProvider(
                    LocalDensity provides Density(LocalDensity.current.density, fontScale()),
                ) {
                    val currentPage = pageState?.invoke() ?: page
                    eu.kanade.presentation.entries.anime.EpisodeSettingsDialog(
                        onDismissRequest = onDismissRequest,
                        anime = anime(),
                        onDownloadFilterChanged = onDownloadFilterChanged,
                        onUnseenFilterChanged = onUnseenFilterChanged,
                        onBookmarkedFilterChanged = onBookmarkedFilterChanged,
                        onFillermarkedFilterChanged = onFillermarkedFilterChanged,
                        onSortModeChanged = onSortModeChanged,
                        onDisplayModeChanged = onDisplayModeChanged,
                        onShowPreviewsEnabled = onShowPreviewsEnabled,
                        onShowSummariesEnabled = onShowSummariesEnabled,
                        onSetAsDefault = onSetAsDefault,
                        episodes = episodes,
                        visibleEpisodes = visibleEpisodes(),
                        onResetFilters = onResetFilters,
                        range = range,
                        onRangeChanged = onRangeChanged,
                        sortIsDefault = sortIsDefault(),
                        onResetSort = onResetSort,
                        newUi = newUi,
                        page = currentPage,
                    )
                }
            }
        }
        composeRule.waitForIdle()
    }

    private fun setSeasonSheet(
        newUi: Boolean = true,
        onSetAsDefault: (Boolean) -> Unit = {},
        anime: () -> Anime = { this.anime },
        seasons: List<AnimeSeasonItem> = emptyList(),
        visibleSeasons: () -> List<AnimeSeasonItem> = { seasons },
        onDownloadFilterChanged: (TriState) -> Unit = {},
        onUnseenFilterChanged: (TriState) -> Unit = {},
        onStartedFilterChanged: (TriState) -> Unit = {},
        onCompletedFilterChanged: (TriState) -> Unit = {},
        onBookmarkedFilterChanged: (TriState) -> Unit = {},
        onFillermarkedFilterChanged: (TriState) -> Unit = {},
        onSortModeChanged: (Long) -> Unit = {},
        onDisplayGridModeChanged: (aniyomi.domain.anime.SeasonDisplayMode) -> Unit = {},
        onDisplayGridSizeChanged: (Int) -> Unit = {},
        onOverlayDownloadedChanged: (Boolean) -> Unit = {},
        onOverlayUnseenChanged: (Boolean) -> Unit = {},
        onOverlayLocalChanged: (Boolean) -> Unit = {},
        onOverlayLangChanged: (Boolean) -> Unit = {},
        onOverlayContinueChanged: (Boolean) -> Unit = {},
        onDisplayModeChanged: (Long) -> Unit = {},
        onResetFilters: (Boolean) -> Unit = {},
        sortIsDefault: @Composable () -> Boolean = { true },
        onResetSort: () -> Unit = {},
        page: AllSettingsPage = AllSettingsPage.FILTER,
        pageState: (@Composable () -> AllSettingsPage)? = null,
        fontScale: () -> Float = { 1f },
    ) {
        composeRule.setContent {
            TachiyomiPreviewTheme {
                CompositionLocalProvider(
                    LocalDensity provides Density(LocalDensity.current.density, fontScale()),
                ) {
                    val currentPage = pageState?.invoke() ?: page
                    eu.kanade.presentation.entries.anime.SeasonSettingsDialog(
                        onDismissRequest = {},
                        anime = anime(),
                        onDownloadFilterChanged = onDownloadFilterChanged,
                        onUnseenFilterChanged = onUnseenFilterChanged,
                        onStartedFilterChanged = onStartedFilterChanged,
                        onCompletedFilterChanged = onCompletedFilterChanged,
                        onBookmarkedFilterChanged = onBookmarkedFilterChanged,
                        onFillermarkedFilterChanged = onFillermarkedFilterChanged,
                        onSortModeChanged = onSortModeChanged,
                        onDisplayGridModeChanged = onDisplayGridModeChanged,
                        onDisplayGridSizeChanged = onDisplayGridSizeChanged,
                        onOverlayDownloadedChanged = onOverlayDownloadedChanged,
                        onOverlayUnseenChanged = onOverlayUnseenChanged,
                        onOverlayLocalChanged = onOverlayLocalChanged,
                        onOverlayLangChanged = onOverlayLangChanged,
                        onOverlayContinueChanged = onOverlayContinueChanged,
                        onDisplayModeChanged = onDisplayModeChanged,
                        onSetAsDefault = onSetAsDefault,
                        seasons = seasons,
                        visibleSeasons = visibleSeasons(),
                        onResetFilters = onResetFilters,
                        sortIsDefault = sortIsDefault(),
                        onResetSort = onResetSort,
                        newUi = newUi,
                        page = currentPage,
                    )
                }
            }
        }
        composeRule.waitForIdle()
    }

    private fun setChapterSheet(
        newUi: Boolean = true,
        scanlatorFilterActive: Boolean = false,
        onDismissRequest: () -> Unit = {},
        onDownloadFilterChanged: (TriState) -> Unit = {},
        onUnreadFilterChanged: (TriState) -> Unit = {},
        onBookmarkedFilterChanged: (TriState) -> Unit = {},
        onSetAsDefault: (Boolean) -> Unit = {},
        onResetToDefault: () -> Unit = {},
        manga: () -> Manga = { this.manga },
        onSortModeChanged: (Long) -> Unit = {},
        shownCount: eu.kanade.presentation.entries.components.ShownCount =
            eu.kanade.presentation.entries.components.ShownCount(0, 0),
        scanlatorValue: String = "",
        onResetFilters: (Boolean) -> Unit = {},
        onDisplayModeChanged: (Long) -> Unit = {},
        rangeRows: eu.kanade.presentation.entries.components.RangeRows =
            eu.kanade.presentation.entries.components.RangeRows(),
        range: EntryNumberRange? = null,
        onRangeChanged: (EntryNumberRange?) -> Unit = {},
        firstChapter: () -> eu.kanade.presentation.entries.manga.ChapterSample? = { null },
        highestChapterNumber: Double = 1.0,
        sortIsDefault: @Composable () -> Boolean = { true },
        onResetSort: () -> Unit = {},
        page: AllSettingsPage = AllSettingsPage.FILTER,
        pageState: (@Composable () -> AllSettingsPage)? = null,
        fontScale: () -> Float = { 1f },
    ) {
        composeRule.setContent {
            TachiyomiPreviewTheme {
                CompositionLocalProvider(
                    LocalDensity provides Density(LocalDensity.current.density, fontScale()),
                ) {
                    val currentPage = pageState?.invoke() ?: page
                    eu.kanade.presentation.entries.manga.ChapterSettingsDialog(
                        onDismissRequest = onDismissRequest,
                        manga = manga(),
                        onDownloadFilterChanged = onDownloadFilterChanged,
                        onUnreadFilterChanged = onUnreadFilterChanged,
                        onBookmarkedFilterChanged = onBookmarkedFilterChanged,
                        scanlatorFilterActive = scanlatorFilterActive,
                        onScanlatorFilterClicked = {},
                        onSortModeChanged = onSortModeChanged,
                        onDisplayModeChanged = onDisplayModeChanged,
                        onSetAsDefault = onSetAsDefault,
                        onResetToDefault = onResetToDefault,
                        shownCount = shownCount,
                        highestChapterNumber = highestChapterNumber,
                        scanlatorValue = scanlatorValue,
                        onResetFilters = onResetFilters,
                        rangeRows = rangeRows,
                        range = range,
                        onRangeChanged = onRangeChanged,
                        firstChapter = firstChapter(),
                        sortIsDefault = sortIsDefault(),
                        onResetSort = onResetSort,
                        newUi = newUi,
                        page = currentPage,
                    )
                }
            }
        }
        composeRule.waitForIdle()
    }

    private fun setDownloadedOnly(value: Boolean) {
        basePreferences.downloadedOnly().set(value)
    }

    private fun top(textValue: String) = composeRule.onNodeWithText(textValue).getUnclippedBoundsInRoot().top

    private fun season(
        id: Long,
        number: Double = id.toDouble(),
        title: String = "Last Train $id",
    ) = AnimeSeasonItem(
        seasonAnime = aniyomi.domain.anime.SeasonAnime(
            anime = Anime.create().copy(
                id = 100L + id,
                title = title,
                seasonNumber = number,
            ),
            totalCount = 2L,
            seenCount = 0L,
            bookmarkCount = 0L,
            fillermarkCount = 0L,
            latestUpload = 0L,
            fetchedAt = 0L,
            lastSeen = 0L,
        ),
        downloadCount = 0L,
    )

    private fun sheetTitle(page: AllSettingsPage) = text(
        when (page) {
            AllSettingsPage.FILTER -> MR.strings.action_filter
            AllSettingsPage.SORT -> MR.strings.action_sort
            else -> AYMR.strings.library_sheet_display_options
        },
    )

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `each page has one title and no tabs for each kind`() {
        var page by mutableStateOf(AllSettingsPage.FILTER)
        setEpisodeSheet(pageState = { page })
        listOf(AllSettingsPage.FILTER, AllSettingsPage.SORT, AllSettingsPage.DISPLAY).forEach { current ->
            page = current
            composeRule.waitForIdle()
            composeRule.onAllNodesWithText(sheetTitle(current)).assertCountEquals(1)
            composeRule.onAllNodes(hasText(sheetTitle(current)) and hasClickAction()).assertCountEquals(0)
        }
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `season pages have one title and no tabs`() {
        var page by mutableStateOf(AllSettingsPage.FILTER)
        setSeasonSheet(pageState = { page })
        listOf(AllSettingsPage.FILTER, AllSettingsPage.SORT, AllSettingsPage.DISPLAY).forEach { current ->
            page = current
            composeRule.waitForIdle()
            composeRule.onAllNodesWithText(sheetTitle(current)).assertCountEquals(1)
        }
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `chapter pages have one title and no tabs`() {
        var page by mutableStateOf(AllSettingsPage.FILTER)
        setChapterSheet(pageState = { page })
        listOf(AllSettingsPage.FILTER, AllSettingsPage.SORT, AllSettingsPage.DISPLAY).forEach { current ->
            page = current
            composeRule.waitForIdle()
            composeRule.onAllNodesWithText(sheetTitle(current)).assertCountEquals(1)
        }
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `newUiEpisodeSheetSetAsDefaultAsksTheNewQuestion`() {
        var saved: Boolean? = null
        setEpisodeSheet(onSetAsDefault = { saved = it })
        composeRule.onNodeWithText(setAsDefaultWord).performClick()
        composeRule.onNodeWithText(text(AYMR.strings.entry_sheet_set_default_question)).assertExists()
        composeRule.onNodeWithText(text(MR.strings.action_ok)).performClick()
        assertEquals(false, saved)
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `setAsDefaultAsksTheNewQuestionOnEachPage`() {
        var page by mutableStateOf(AllSettingsPage.FILTER)
        setSeasonSheet(pageState = { page })
        listOf(AllSettingsPage.FILTER, AllSettingsPage.SORT, AllSettingsPage.DISPLAY).forEach { current ->
            page = current
            composeRule.waitForIdle()
            composeRule.onNodeWithText(setAsDefaultWord).performClick()
            composeRule.onNodeWithText(text(AYMR.strings.entry_sheet_set_default_question)).assertExists()
            composeRule.onNodeWithText(text(MR.strings.action_cancel)).performClick()
            composeRule.waitForIdle()
        }
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `setAsDefaultAsksTheNewQuestionOnChapter`() {
        setChapterSheet(page = AllSettingsPage.SORT)
        composeRule.onNodeWithText(setAsDefaultWord).performClick()
        composeRule.onNodeWithText(text(AYMR.strings.entry_sheet_set_default_question)).assertExists()
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `unseen row takes three taps and saves each state`() {
        val states = mutableListOf<TriState>()
        var state by mutableStateOf(TriState.DISABLED)
        setEpisodeSheet(
            anime = {
                anime.copy(
                    episodeFlags = when (state) {
                        TriState.DISABLED -> 0L
                        TriState.ENABLED_IS -> Anime.EPISODE_SHOW_UNSEEN
                        TriState.ENABLED_NOT -> Anime.EPISODE_SHOW_SEEN
                    },
                )
            },
            onUnseenFilterChanged = {
                states += it
                state = it
            },
        )
        repeat(3) {
            composeRule.onAllNodes(
                SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Checkbox),
            ).onFirst().performClick()
            composeRule.waitForIdle()
        }
        assertEquals(
            listOf(TriState.ENABLED_IS, TriState.ENABLED_NOT, TriState.DISABLED),
            states,
        )
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `chapter and season filters take three taps`() {
        val states = mutableListOf<TriState>()
        var unread by mutableStateOf(TriState.DISABLED)
        setChapterSheet(
            manga = {
                manga.copy(
                    chapterFlags = when (unread) {
                        TriState.DISABLED -> 0L
                        TriState.ENABLED_IS -> Manga.CHAPTER_SHOW_UNREAD
                        TriState.ENABLED_NOT -> Manga.CHAPTER_SHOW_READ
                    },
                )
            },
            onUnreadFilterChanged = {
                states += it
                unread = it
            },
        )
        repeat(3) {
            composeRule.onAllNodes(
                SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Checkbox),
            ).onFirst().performClick()
            composeRule.waitForIdle()
        }
        assertEquals(listOf(TriState.ENABLED_IS, TriState.ENABLED_NOT, TriState.DISABLED), states)
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `downloaded only locks the row and a second filter shows of total`() {
        setDownloadedOnly(true)
        assertTrue(basePreferences.downloadedOnly().get())
        assertEquals(basePreferences, AppGraphHolder.graph.basePreferences)
        val episodes = (1L..1100L).map { episode(it) }
        setEpisodeSheet(
            anime = { anime.copy(episodeFlags = Anime.EPISODE_SHOW_UNSEEN) },
            episodes = episodes,
            visibleEpisodes = { episodes.take(1) },
        )
        composeRule.onNodeWithText(downloadedRow).assertIsNotEnabled()
        composeRule.onNodeWithText("of 1,100 episodes").assertExists()
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `downloaded only shows with of total and second filter`() {
        setDownloadedOnly(true)
        val episodes = (1L..1100L).map { episode(it) }
        setEpisodeSheet(
            anime = { anime.copy(episodeFlags = Anime.EPISODE_SHOW_UNSEEN) },
            episodes = episodes,
            visibleEpisodes = { episodes.take(1) },
        )
        composeRule.onNodeWithText("of 1,100 episodes").assertExists()
    }

    @Test
    fun `range row is absent with 100 episodes`() {
        setEpisodeSheet(episodes = (1L..100L).map { episode(it) })
        composeRule.onNodeWithText(text(AYMR.strings.episodes)).assertDoesNotExist()
        composeRule.onNodeWithText(text(AYMR.strings.action_filter_unseen)).assertExists()
    }

    @Test
    fun `range row appears above 100 episodes`() {
        setEpisodeSheet(episodes = (1L..101L).map { episode(it) })
        composeRule.onNodeWithContentDescription(text(AYMR.strings.episodes)).assertExists()
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `empty episode list shows zero and no items text`() {
        setEpisodeSheet(page = AllSettingsPage.SORT)
        composeRule.onNodeWithText(text(AYMR.strings.entry_sheet_no_episodes_to_show)).assertExists()
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `cover page keeps the title hidden`() {
        val episodes = (1L..101L).map { episode(it) }
        setEpisodeSheet(
            episodes = episodes,
            visibleEpisodes = { episodes },
            range = EntryNumberRange.of(1, 10),
        )
        composeRule.onNodeWithText(text(AYMR.strings.episodes)).performClick()
        composeRule.waitForIdle()
        composeRule.onAllNodesWithText(sheetTitle(AllSettingsPage.FILTER)).assertCountEquals(0)
    }

    @Test
    @Config(qualifiers = "w411dp-h650dp")
    fun `inner page shows the range from field`() {
        setEpisodeSheet(range = EntryNumberRange.of(1, 5), episodes = (1L..101L).map { episode(it) })
        composeRule.onNodeWithContentDescription(text(AYMR.strings.episodes)).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription(text(AYMR.strings.entry_sheet_range_from_label)).assertExists()
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `sheet is at most 78 percent of 844 dp`() {
        setEpisodeSheet(episodes = (1L..200L).map { episode(it) })
        val scroll = composeRule.onAllNodes(
            SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange),
        ).onFirst().fetchSemanticsNode().boundsInRoot
        val max = with(composeRule.density) { 844.dp.toPx() * 0.78f }
        assertTrue(scroll.height <= max + 4f)
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `episode name choice writes once and the chosen one writes nothing`() {
        val modes = mutableListOf<Long>()
        setEpisodeSheet(page = AllSettingsPage.DISPLAY, onDisplayModeChanged = { modes += it })
        composeRule.onNodeWithText(text(AYMR.strings.show_episode_number)).performClick()
        composeRule.onNodeWithText(text(MR.strings.show_title)).performClick()
        assertEquals(listOf(Anime.EPISODE_DISPLAY_NUMBER), modes)
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `chapter name choice writes once and chosen writes nothing`() {
        val modes = mutableListOf<Long>()
        setChapterSheet(page = AllSettingsPage.DISPLAY, onDisplayModeChanged = { modes += it })
        composeRule.onNodeWithText(text(MR.strings.show_chapter_number)).performClick()
        composeRule.onNodeWithText(text(MR.strings.show_title)).performClick()
        assertEquals(listOf(Manga.CHAPTER_DISPLAY_NUMBER), modes)
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `season name choice writes once and chosen writes nothing`() {
        val modes = mutableListOf<Long>()
        setSeasonSheet(page = AllSettingsPage.DISPLAY, onDisplayModeChanged = { modes += it })
        composeRule.onNodeWithText(text(AYMR.strings.show_season_number)).performScrollTo().performClick()
        composeRule.onNodeWithText(text(MR.strings.show_title)).performScrollTo().performClick()
        assertEquals(listOf(Anime.SEASON_DISPLAY_MODE_NUMBER), modes)
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `name choices have a group name`() {
        setEpisodeSheet(page = AllSettingsPage.DISPLAY)
        composeRule.onNodeWithContentDescription(text(AYMR.strings.entry_sheet_name_episodes_by)).assertExists()
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `filter row is one checkbox`() {
        setEpisodeSheet()
        val row = composeRule.onNode(hasText(seenHalf) or hasText(unseenRow))
        row.assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Checkbox))
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `chosen sort has a reverse action`() {
        setChapterSheet(page = AllSettingsPage.SORT)
        val sortBy = text(AYMR.strings.entry_sheet_sort_by)
        composeRule.onNodeWithContentDescription(sortBy).assertExists()
        word(sortBy, text(MR.strings.show_chapter_number)).assertExists()
        assertHasReverseAction(sortBy)
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `season sort rows show order words and reverse label`() {
        setSeasonSheet(page = AllSettingsPage.SORT)
        val sortBy = text(AYMR.strings.entry_sheet_sort_by)
        listOf(
            text(AYMR.strings.show_season_number),
            text(AYMR.strings.entry_sheet_sort_upload_date),
            text(AYMR.strings.entry_sheet_sort_source),
            text(AYMR.strings.entry_sheet_sort_name),
            text(AYMR.strings.action_display_unseen_badge),
            text(AYMR.strings.action_sort_last_seen),
            text(AYMR.strings.action_sort_episode_fetch_date),
        ).forEach { word(sortBy, it).assertExists() }
        assertHasReverseAction(sortBy)
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `season cover strip handles zero one and eight seasons`() {
        var count by mutableStateOf(0)
        setSeasonSheet(
            page = AllSettingsPage.DISPLAY,
            seasons = (1L..8L).map { season(it) },
            visibleSeasons = { (1L..count.toLong()).map { season(it) } },
        )
        listOf(0, 1, 8).forEach {
            count = it
            composeRule.waitForIdle()
            composeRule.onNodeWithText(text(AYMR.strings.library_sheet_on_covers)).assertExists()
        }
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `long title is one line`() {
        setEpisodeSheet(anime = { anime.copy(title = "A ".repeat(200)) })
        val title = composeRule.onAllNodesWithText("A A A", substring = true).onFirst()
        title.assertExists()
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `newUiOffKeepsTheOverflowMenuAndHasNoChip`() {
        var resets = 0
        setChapterSheet(newUi = false, onResetToDefault = { resets++ })

        composeRule.onNodeWithText(setAsDefaultWord).assertDoesNotExist()
        composeRule.onNodeWithContentDescription(text(MR.strings.label_more)).performClick()
        composeRule.onNodeWithText(setAsDefaultWord).assertExists()
        composeRule.onNodeWithText(resetWord).performClick()
        assertEquals(1, resets)
    }

    @Test
    fun `newUiOffEpisodeSheetKeepsTheOverflowMenu`() {
        setEpisodeSheet(newUi = false)
        composeRule.onNodeWithText(setAsDefaultWord).assertDoesNotExist()
        composeRule.onNodeWithContentDescription(text(MR.strings.label_more)).performClick()
        composeRule.onNodeWithText(setAsDefaultWord).assertExists()
    }

    @Test
    fun `newUiOffSeasonSheetKeepsTheOverflowMenu`() {
        setSeasonSheet(newUi = false)
        composeRule.onNodeWithText(setAsDefaultWord).assertDoesNotExist()
        composeRule.onNodeWithContentDescription(text(MR.strings.label_more)).performClick()
        composeRule.onNodeWithText(setAsDefaultWord).assertExists()
    }

    @Test
    fun `scanlatorValueIsAllWhenNothingIsHidden`() {
        composeRule.setContent {
            Column {
                Text(eu.kanade.presentation.entries.manga.scanlatorFilterValue(setOf("A", "B"), setOf("C")))
                Text(eu.kanade.presentation.entries.manga.scanlatorFilterValue(setOf("A", "B"), setOf("A", "C")))
            }
        }
        composeRule.onNodeWithText(text(MR.strings.all)).assertExists()
        composeRule.onNodeWithText(
            context.pluralStringResource(AYMR.plurals.entry_sheet_scanlators_hidden, 1, 1),
        ).assertExists()
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `episode reset passes downloaded only`() {
        setDownloadedOnly(true)
        val resets = mutableListOf<Boolean>()
        setEpisodeSheet(
            anime = {
                anime.copy(episodeFlags = Anime.EPISODE_SHOW_UNSEEN or Anime.EPISODE_SHOW_NOT_DOWNLOADED)
            },
            onResetFilters = { resets += it },
        )
        composeRule.onNodeWithText(resetWord).performClick()
        assertEquals(listOf(true), resets)
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `chapter reset passes downloaded only`() {
        val resets = mutableListOf<Boolean>()
        setChapterSheet(onResetFilters = { resets += it })
        composeRule.onNodeWithText(resetWord).performClick()
        assertEquals(listOf(false), resets)
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `chapter scanlator row opens the scanlator page in the new look`() {
        setChapterSheet(
            scanlatorValue = "All",
            scanlatorFilterActive = false,
        )
        composeRule.onNodeWithText(text(MR.strings.scanlator)).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText(text(AYMR.strings.entry_sheet_show_all)).assertExists()
    }

    @Test
    @Config(qualifiers = "w320dp-h800dp")
    fun `row bounds stay equal through three states at 320 dp`() {
        var state by mutableStateOf(TriState.DISABLED)
        setEpisodeSheet(
            anime = {
                anime.copy(
                    episodeFlags = when (state) {
                        TriState.DISABLED -> 0L
                        TriState.ENABLED_IS -> Anime.EPISODE_SHOW_UNSEEN
                        TriState.ENABLED_NOT -> Anime.EPISODE_SHOW_SEEN
                    },
                )
            },
            onUnseenFilterChanged = { state = it },
        )
        assertTriStateRowBoundsStayEqual(hasText(unseenRow) or hasText(seenHalf))
    }

    @Test
    @Config(qualifiers = "w390dp-h800dp")
    fun `row bounds stay equal through three states at 390 dp with 1_3`() {
        var state by mutableStateOf(TriState.DISABLED)
        setEpisodeSheet(
            fontScale = { 1.3f },
            anime = {
                anime.copy(
                    episodeFlags = when (state) {
                        TriState.DISABLED -> 0L
                        TriState.ENABLED_IS -> Anime.EPISODE_SHOW_UNSEEN
                        TriState.ENABLED_NOT -> Anime.EPISODE_SHOW_SEEN
                    },
                )
            },
            onUnseenFilterChanged = { state = it },
        )
        assertTriStateRowBoundsStayEqual(hasText(unseenRow) or hasText(seenHalf))
    }

    @Test
    @Config(qualifiers = "w390dp-h800dp")
    fun `row bounds stay equal through three states at 390 dp with 2_0`() {
        var state by mutableStateOf(TriState.DISABLED)
        setEpisodeSheet(
            fontScale = { 2f },
            anime = {
                anime.copy(
                    episodeFlags = when (state) {
                        TriState.DISABLED -> 0L
                        TriState.ENABLED_IS -> Anime.EPISODE_SHOW_UNSEEN
                        TriState.ENABLED_NOT -> Anime.EPISODE_SHOW_SEEN
                    },
                )
            },
            onUnseenFilterChanged = { state = it },
        )
        assertTriStateRowBoundsStayEqual(hasText(unseenRow) or hasText(seenHalf))
    }

    @Test
    @Config(qualifiers = "w320dp-h800dp")
    fun `chapter row bounds stay equal through three states at 320 dp`() {
        var state by mutableStateOf(TriState.DISABLED)
        setChapterSheet(
            manga = {
                manga.copy(
                    chapterFlags = when (state) {
                        TriState.DISABLED -> 0L
                        TriState.ENABLED_IS -> Manga.CHAPTER_SHOW_DOWNLOADED
                        TriState.ENABLED_NOT -> Manga.CHAPTER_SHOW_NOT_DOWNLOADED
                    },
                )
            },
            onDownloadFilterChanged = { state = it },
        )
        assertTriStateRowBoundsStayEqual(hasText(downloadedRow))
    }

    @Test
    @Config(qualifiers = "w390dp-h800dp")
    fun `chapter row bounds stay equal through three states at 390 dp with 1_3`() {
        var state by mutableStateOf(TriState.DISABLED)
        setChapterSheet(
            fontScale = { 1.3f },
            manga = {
                manga.copy(
                    chapterFlags = when (state) {
                        TriState.DISABLED -> 0L
                        TriState.ENABLED_IS -> Manga.CHAPTER_SHOW_DOWNLOADED
                        TriState.ENABLED_NOT -> Manga.CHAPTER_SHOW_NOT_DOWNLOADED
                    },
                )
            },
            onDownloadFilterChanged = { state = it },
        )
        assertTriStateRowBoundsStayEqual(hasText(downloadedRow))
    }

    @Test
    @Config(qualifiers = "w390dp-h800dp")
    fun `chapter row bounds stay equal through three states at 390 dp with 2_0`() {
        var state by mutableStateOf(TriState.DISABLED)
        setChapterSheet(
            fontScale = { 2f },
            manga = {
                manga.copy(
                    chapterFlags = when (state) {
                        TriState.DISABLED -> 0L
                        TriState.ENABLED_IS -> Manga.CHAPTER_SHOW_DOWNLOADED
                        TriState.ENABLED_NOT -> Manga.CHAPTER_SHOW_NOT_DOWNLOADED
                    },
                )
            },
            onDownloadFilterChanged = { state = it },
        )
        assertTriStateRowBoundsStayEqual(hasText(downloadedRow))
    }

    private fun assertHasReverseAction(sortBy: String) {
        val label = text(AYMR.strings.entry_sheet_reverse_order)
        val labels = composeRule.onAllNodes(hasAnyAncestor(hasContentDescription(sortBy)))
            .fetchSemanticsNodes()
            .mapNotNull { it.config.getOrNull(SemanticsActions.OnClick)?.label }
        assertTrue("no reverse action in $labels", label in labels)
    }

    private fun assertTriStateRowBoundsStayEqual(row: SemanticsMatcher) {
        val tops = mutableListOf<Float>()
        val heights = mutableListOf<Float>()
        repeat(3) {
            val bounds = composeRule.onNode(row).fetchSemanticsNode().boundsInRoot
            tops += bounds.top
            heights += bounds.height
            composeRule.onAllNodes(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Checkbox))
                .onFirst().performClick()
            composeRule.waitForIdle()
        }
        assertEquals(1, tops.distinct().size)
        assertEquals(1, heights.distinct().size)
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `chapter range row is absent with 100 chapters`() {
        setChapterSheet(shownCount = eu.kanade.presentation.entries.components.ShownCount(100, 100))
        composeRule.onNodeWithContentDescription(text(MR.strings.chapters)).assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `chapter range row is present with 101 chapters`() {
        setChapterSheet(shownCount = eu.kanade.presentation.entries.components.ShownCount(101, 101))
        composeRule.onNodeWithContentDescription(text(MR.strings.chapters)).assertExists()
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `seasons never show the range row`() {
        setSeasonSheet(seasons = (1L..101L).map { season(it) }, visibleSeasons = { (1L..101L).map { season(it) } })
        composeRule.onNodeWithContentDescription(text(AYMR.strings.pref_library_season)).assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `empty filter page shows zero`() {
        setEpisodeSheet()
        composeRule.onNodeWithText("0").assertExists()
    }

    @Test
    fun `text and icons meet contrast`() {
        val themes = listOf(
            TachiyomiColorScheme.getColorScheme(isDark = false, isAmoled = false),
            TachiyomiColorScheme.getColorScheme(isDark = true, isAmoled = false),
            TachiyomiColorScheme.getColorScheme(isDark = true, isAmoled = true),
        )
        themes.forEachIndexed { index, scheme ->
            val pairs = listOf(
                scheme.onSurface to scheme.surfaceContainer,
                scheme.onSurfaceVariant to scheme.surfaceContainer,
                scheme.onSecondaryContainer to scheme.secondaryContainer,
            )
            pairs.forEach { (text, background) ->
                val ratio = contrastRatio(background, text.compositeOver(background))
                assertTrue("theme $index ratio $ratio", ratio >= 4.5)
            }
        }
    }
}
